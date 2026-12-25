package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.company.CompanyAgentEntity;
import com.jayptucker.heroesevolved.company.CompanyDrone;
import com.jayptucker.heroesevolved.intro.Danger;
import com.jayptucker.heroesevolved.network.PowerIntroPayload;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.*;
import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingService.*;

/**
 * How Worldwalking wakes: the bearer's heart stops. Whoever once held time still with their hands has it stop round them
 * again, and this time nobody chose to. One beat, then nothing: no sound, everything near hung where it was. The nine
 * pieces of the blade come up out of the chest one at a time and hang in the air where the sword would be, each apart from
 * the next. They pull together and can't join: it is broken for good (the user, December 25, 2026: never whole again).
 * They go round once by themselves, still apart, and the cut they make opens on the last bed the bearer slept in before
 * the old world was taken from them. They go to it with a hand out. It slams shut before they get there, and the shards that held it
 * open split on it and go out through every monster near, which stand there with the steel in them. Then the heart goes
 * on, half a beat behind, and all of them fall at once.
 *
 * <p>{@code intro/PowerIntroService} runs it as it does every awakening (its charge, release and aftermath); what starts
 * it is {@code events/AwakeningService} (a foe about to kill them, {@link #can}) or {@link Bearer} (a dawn). A fall, a fire
 * or deep water doesn't: there is nobody there for the shards to go through. The drawing is one
 * piece, {@code Piece.WW_WAKE}, on the same ticks of {@link WorldwalkingGeometry}.
 */
public final class Waking {
    /** What the seed of a {@code Piece.WW_WAKE} says: a beat of the thing that sleeps, or all of the scene. */
    public static final int STIR = 1, STOP = 2;

    /** How far ahead is open enough to look into, and the least a cut in a wall stands before them. */
    private static final double OPEN = 4.5, LEAST = 1;

    /** One of those the splinters are for, and when it gets to them, in ticks from the slam. */
    private record Struck(Mob body, int at) {}
    /** What is left of it from the cut on: the way they go, how far, the seam before them, and who its shards went through. */
    private static final class Scene {
        final ServerPlayer p;
        final Vec3 from, way;
        final double goes;
        final Seams.Seam seam;
        final List<Struck> struck = new ArrayList<>();
        Scene(ServerPlayer p, Vec3 way, double goes, Seams.Seam seam) { this.p = p; from = p.position(); this.way = way; this.goes = goes; this.seam = seam; }
        /** Where they are {@code cut} ticks after it, and never thrown back further than they had come. */
        Vec3 at(double cut) { return from.add(way.scale(goes * wakeGone(cut) - Math.min(goes, WAKE_THROWN) * wakeThrown(cut))); }
    }
    private static final Map<UUID, Scene> SCENES = new HashMap<>();

    private Waking() {}

    /**
     * Whether it may wake for {@code p} here and now: somebody near for the shards to go through, or the sword's cut, and
     * ground under them to go to it over. Never as they fall, sink or burn in lava, whoever put them there.
     */
    public static boolean can(ServerPlayer p) {
        if (p.isInLava() || p.isUnderWater() || !ground(p)) return false;
        return !p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(WAKE_REACH), t -> t != p && t.isAlive()
                && (falls(t) || after(p, t)) && Casts.foe(p, t) && t.distanceToSqr(p) <= WAKE_REACH * WAKE_REACH).isEmpty();
    }
    /** Something to stand on, no further down than a jump or a blow takes them off it. */
    private static boolean ground(ServerPlayer p) {
        if (grounded(p)) return true;
        BlockPos at = p.blockPosition();
        for (int down = 0; down < 3; down++) {
            at = at.below();
            BlockState s = p.level().getBlockState(at);
            if (burns(p.serverLevel(), at)) return false;
            if (!s.getCollisionShape(p.level(), at).isEmpty()) return true;
        }
        return false;
    }

    /**
     * Before anything of it is seen: they hang exactly where the server has them (somebody who was falling has gone on
     * falling on their own screen, out of a shot framed where they were), facing the most open way round them, because
     * that is the way it cuts. A look into the nearest wall is no way to see home.
     */
    public static void settle(ServerPlayer p) {
        Vec3 way = StyleHits.level(p);
        double most = room(p, way);
        for (int i = 1; i < 16 && most < OPEN; i++) {
            Vec3 other = StyleHits.level(p).yRot((float) (Math.PI / 8 * (i % 2 == 0 ? i / 2 : -(i + 1) / 2)));
            double open = room(p, other);
            if (open > most + .25) { most = open; way = other; }
        }
        p.stopRiding();
        PowerCombos.hover(p, true);
        PowerCombos.face(p, p.getEyePosition().add(way));
        StyleMotion.push(p, Vec3.ZERO);
    }
    /** How far it is open from their eyes along {@code way}, up to {@link #OPEN}. */
    private static double room(ServerPlayer p, Vec3 way) {
        Vec3 eye = p.getEyePosition();
        double least = OPEN;
        for (double y : new double[]{0, -.9}) {
            var hit = p.level().clip(new ClipContext(eye.add(0, y, 0), eye.add(0, y, 0).add(way.scale(OPEN)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            if (hit.getType() != HitResult.Type.MISS) least = Math.min(least, hit.getLocation().subtract(eye).horizontalDistance());
        }
        return least;
    }
    /** How far ahead of them the cut stands: a few steps in the open, nearer with no ground to go over, and in a tight place just this side of the wall. */
    public static double stands(ServerPlayer p) {
        Vec3 way = StyleHits.level(p);
        return Math.clamp(Math.min(room(p, way) - .3, Math.max(WAKE_NEAR, footing(p, way) + WAKE_SHORT)), LEAST, WAKE_STANDS);
    }
    /** How far they go toward it before it shuts. */
    public static double goes(ServerPlayer p) { return Math.max(0, Math.min(stands(p) - WAKE_SHORT, footing(p, StyleHits.level(p)))); }
    /** How far there is level ground to go over, along {@code way}. One who hangs in the air has nothing to step off. */
    private static double footing(ServerPlayer p, Vec3 way) {
        if (!grounded(p)) return WAKE_STANDS;
        double far = 0;
        for (double d = .25; d <= WAKE_STANDS; d += .25) {
            AABB there = p.getBoundingBox().deflate(.02).move(way.scale(d));
            BlockPos at = BlockPos.containing(p.position().add(way.scale(d)).add(0, .1, 0));
            if (!p.level().noCollision(p, there) || p.level().noCollision(p, there.move(0, -.6, 0)) || burns(p.serverLevel(), at) || burns(p.serverLevel(), at.below())) break;
            far = d;
        }
        return far;
    }
    private static boolean burns(ServerLevel level, BlockPos at) {
        BlockState s = level.getBlockState(at);
        return s.getFluidState().is(net.minecraft.tags.FluidTags.LAVA) || s.is(net.minecraft.tags.BlockTags.FIRE) || s.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK);
    }
    /** Held up as they are, their own game no longer says whether they stand on anything. */
    private static boolean grounded(ServerPlayer p) { return p.onGround() || !p.level().noCollision(p, p.getBoundingBox().deflate(.02).move(0, -.3, 0)); }
    /** How far ahead the view may look without looking out of the inside of a wall. */
    public static double looks(ServerPlayer p) { return Math.clamp(room(p, StyleHits.level(p)) - .5, .5, 4); }

    /** The last beat, and then none. */
    public static void begin(ServerPlayer p) {
        // Every sound stops with it. What follows is heard in silence.
        if (p.connection != null) p.connection.send(new ClientboundStopSoundPacket(null, null));
        p.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.4F, .5F);
        shake(p, p.position(), 8, .55F, 8);
        ScreenTintPayload.send(p, 0xA0E8E4F4, 9, ScreenTintPayload.Style.FLASH);
        ScreenTintPayload.send(p, 0x3C6E7484, WAKE_CUT + WAKE_ON, ScreenTintPayload.Style.HOLD);
        ScreenTintPayload.send(p, 0xB0090610, WAKE_CUT + WAKE_ON, ScreenTintPayload.Style.EDGE);
        p.displayClientMessage(Component.translatable("awakening.heroesevolved.self.heart").withStyle(ChatFormatting.WHITE, ChatFormatting.ITALIC), true);
        // (Its target is where the cut will stand.)
        show(p, Piece.WW_WAKE, Shards.heart(p), Shards.heart(p).add(StyleHits.level(p).scale(stands(p))), 1, p, STOP);
        // The place they will see is found, and its ground fetched, while the pieces are still coming out.
        OldLand.home(p, WalkerData.get(p.getServer()).of(p.getUUID()).home, StyleHits.level(p), stands(p));
        stop(p, 0);
    }

    /** One tick of it before the cut. */
    public static void charge(ServerPlayer p, int age) {
        stop(p, age);
        int out = age - WAKE_OUT;
        if (out >= 0 && out % WAKE_EACH == 0 && out / WAKE_EACH < 9) {
            sound(p, Shards.heart(p), SoundEvents.GLASS_HIT, .8F, .55F + .05F * out / WAKE_EACH);
            shake(p, p.position(), 6, .12F, 4);
        }
        int in = out - WAKE_FLY;
        // Each one rings as it is stopped short of the one before, a step up from it.
        if (in >= 0 && in % WAKE_EACH == 0 && in / WAKE_EACH < 9)
            sound(p, Shards.heart(p), SoundEvents.AMETHYST_BLOCK_CHIME, 1.3F, .6F + .11F * in / WAKE_EACH);
        // All nine pull together, and nothing closes.
        if (age == WAKE_PULLS) sound(p, Shards.heart(p), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2F, 1.5F);
        if (age == WAKE_PARTS) {
            sound(p, Shards.heart(p), SoundEvents.TRIDENT_HIT, 1.1F, 1.5F);
            sound(p, Shards.heart(p), SoundEvents.GLASS_HIT, 1.2F, .5F);
            shake(p, p.position(), 8, .2F, 5);
        }
    }

    /** The pieces go round them once, and past the last of the cut is home. */
    public static void release(ServerPlayer p) {
        Vec3 way = StyleHits.level(p), at = p.getEyePosition().add(way.scale(stands(p))).add(0, -.2, 0);
        Shards.SHARDS.fill(p);
        pose(p, ArmPose.WW_AWAKEN, WAKE_ON + WAKE_SETTLES);
        Seams.Seam seam = Seams.shardless(p, at, upright(p), WAKE_LENGTH, WAKE_WIDE, WAKE_SHUTS + 20);
        // Nobody gets through this one.
        seam.still = true;
        SCENES.put(p.getUUID(), new Scene(p, way, goes(p), seam));
        sound(p, at, SoundEvents.GLASS_BREAK, 1.4F, .5F);
        sound(p, at, SoundEvents.TRIDENT_RIPTIDE_3.value(), .8F, 1.2F);
        shake(p, p.position(), 14, .5F, 10);
        p.playNotifySound(ModSounds.NEW_BEGINNING.get(), SoundSource.MUSIC, .4F, 1);
        // The cut has been made in every one of them. Nothing falls while there is no time for it to fall in.
        for (LivingEntity t : StyleHits.foes(p, p.position().add(0, 1, 0), WAKE_CUTS)) {
            if (!falls(t) && !after(p, t)) continue;
            Vec3 middle = Casts.centre(t), across = StyleHits.right(middle.subtract(p.position()).multiply(1, 0, 1).normalize()).add(0, .35, 0);
            show(p, Piece.WW_PLAN, middle, middle.add(across), Math.clamp(t.getBbWidth() * 2.2, .9, 3), null, WAKE_ON);
        }
    }

    /** One tick of it after the cut. */
    public static void after(ServerPlayer p, int tick) {
        if (tick < WAKE_ON) {
            Scene s = SCENES.get(p.getUUID());
            if (tick > 0) stop(p, WAKE_CUT + tick);
            if (s != null && s.p == p) reach(p, s, tick);
            return;
        }
        if (tick == WAKE_ON) goesOn(p);
        if (tick == WAKE_ON + 5) p.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1, .75F);
        if (tick == WAKE_ON + WAKE_SETTLES - 1) p.sendSystemMessage(Component.translatable(
                Bearer.hadTime(p.getServer(), p.getUUID()) ? "worldwalking.heroesevolved.woke_time" : "worldwalking.heroesevolved.woke").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }

    /** Cut short: what was hung goes on. */
    public static void cancel(ServerPlayer p) {
        Heartbeat.thaw(p);
        PowerCombos.hover(p, false);
        Scene s = SCENES.remove(p.getUUID());
        if (s != null) Seams.shut(s.seam, false);
    }
    static void forget(ServerPlayer p) { SCENES.remove(p.getUUID()); }
    static void clear() { SCENES.clear(); }

    /** Whether the splinters are for this one: a monster, one of the Company's, or a beast with its blood up. People, their guards and quiet animals are let be. (The drawing asks it too.) */
    public static boolean falls(Entity e) {
        return e instanceof Mob m && (e instanceof Enemy || e instanceof CompanyAgentEntity || e instanceof CompanyDrone || e instanceof NeutralMob && !(e instanceof AbstractGolem) && m.isAggressive());
    }
    /** One the splinters let be, who was coming for them all the same: the sword's own cut is theirs. */
    private static boolean after(ServerPlayer p, LivingEntity t) { return t instanceof Player || t instanceof Mob m && m.getTarget() == p; }

    /** They go to it; it shuts in front of them; what held it open splits and goes through everything. */
    private static void reach(ServerPlayer p, Scene s, int cut) {
        if (s.goes > .05 && cut >= WAKE_GOES && cut < WAKE_SHUTS + WAKE_REELS) PowerCombos.glide(p, s.at(cut), s.at(cut + 1));
        else if (s.goes > .05 && cut == WAKE_SHUTS + WAKE_REELS) PowerCombos.still(p);
        // It draws in on itself before it goes, for whoever is looking.
        if (cut == WAKE_SHUTS - 5) sound(p, s.seam.at(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.4F, .5F);
        if (cut == WAKE_SHUTS) shuts(p, s);
        if (cut == WAKE_SHUTS + WAKE_SPLITS) {
            sound(p, s.seam.at(), SoundEvents.GLASS_BREAK, 2, 1.1F);
            sound(p, s.seam.at(), SoundEvents.TRIDENT_RIPTIDE_1.value(), 1, 1.7F);
            shake(p, s.seam.at(), 20, .4F, 7);
        }
        int heard = 0;
        for (Struck t : s.struck) if (t.at == cut - WAKE_SHUTS && heard++ < 5) sound(p, Casts.centre(t.body), SoundEvents.GLASS_BREAK, .7F, 1.5F + p.getRandom().nextFloat() * .3F);
    }
    private static void shuts(ServerPlayer p, Scene s) {
        Seams.shut(s.seam, true);
        Vec3 at = s.seam.at();
        // Even the music goes with it.
        if (p.connection != null) p.connection.send(new ClientboundStopSoundPacket(ModSounds.NEW_BEGINNING.get().getLocation(), SoundSource.MUSIC));
        sound(p, at, SoundEvents.GLASS_BREAK, 2, .5F);
        sound(p, at, SoundEvents.AMETHYST_CLUSTER_BREAK, 1.6F, .5F);
        sound(p, at, SoundEvents.TRIDENT_THUNDER.value(), .5F, 1.6F);
        shake(p, at, 20, .8F, 10);
        PacketDistributor.sendToPlayer(p, new PowerIntroPayload(NewPowers.WORLDWALKING, PowerIntroPayload.SHUT));
        for (Mob t : p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(WAKE_REACH), t -> falls(t) && !t.isInvulnerable() && Casts.foe(p, t) && t.distanceToSqr(p) <= WAKE_REACH * WAKE_REACH))
            s.struck.add(new Struck(t, wakeStrikes(at.distanceTo(Casts.centre(t)))));
    }

    /** Nothing moves by itself: one who was falling hangs in the air. */
    private static void stop(ServerPlayer p, int age) {
        StyleMotion.push(p, new Vec3(0, p.onGround() ? Math.min(0, p.getDeltaMovement().y) : 0, 0));
        p.resetFallDistance();
        if (age % 4 == 0) Heartbeat.stop(p, WAKE_REACH, Reserve.now(p) + WAKE_CUT + WAKE_ON - age);
    }

    /** The beat after: it lands everywhere at once. */
    private static void goesOn(ServerPlayer p) {
        Heartbeat.thaw(p);
        PowerCombos.hover(p, false);
        p.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.4F, .6F);
        ScreenTintPayload.send(p, 0x70C9B4FF, 14, ScreenTintPayload.Style.FLASH);
        shake(p, p.position(), 14, .5F, 10);
        Scene s = SCENES.remove(p.getUUID());
        // The cut, for whoever the splinters let be and was coming for them.
        Vec3 middle = s == null ? p.position().add(0, 1, 0) : s.from.add(0, 1, 0);
        for (LivingEntity t : StyleHits.foes(p, middle, WAKE_CUTS)) {
            if (falls(t) || !after(p, t)) continue;
            Vec3 at = Casts.centre(t), away = away(p, middle, at);
            answer(p, at.subtract(away.scale(t.getBbWidth() * .5)), away.scale(-1), Math.clamp(t.getBbWidth(), .7, 2));
            Casts.move(t, away.scale(1.1).add(0, .35, 0));
            t.hurt(p.damageSources().playerAttack(p), (float) damage(p, 9));
        }
        // And everything with steel in it falls, all of it at once.
        if (s != null) for (Struck hit : s.struck) {
            Mob t = hit.body;
            if (!t.isAlive() || t.level() != p.level()) continue;
            Casts.move(t, away(p, s.seam.at(), Casts.centre(t)).scale(.9).add(0, .32, 0));
            if (Casts.boss(t)) Danger.strike(p, t, p.damageSources().playerAttack(p), (float) damage(p, 18));
            else Danger.fell(p, t, p.damageSources().playerAttack(p));
        }
        // The blade is theirs now: what is left of it at this Level comes to the hand.
        draw(p);
        // (A blaze's fire is as dead as the blaze.)
        p.clearFire();
    }

    private static Vec3 away(ServerPlayer p, Vec3 from, Vec3 to) {
        Vec3 away = to.subtract(from).multiply(1, 0, 1);
        return away.lengthSqr() < 1e-4 ? StyleHits.level(p) : away.normalize();
    }
}
