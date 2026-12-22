package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.intro.Danger;
import com.jayptucker.heroesevolved.network.ScreenTintPayload;
import com.jayptucker.heroesevolved.newpower.Casts;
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
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.*;
import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingService.*;

/**
 * How Worldwalking wakes: the bearer's heart stops. Whoever once held time still with their hands has it stop round them
 * again, and this time nobody chose to. One beat, then nothing: no sound, everything near hung where it was. The nine
 * pieces of the blade come up out of the chest one at a time and stand together as the sword for the first time since it
 * broke; it goes round them once by itself, and the cut it makes opens on the last bed they slept in before the old world
 * was taken from them. Then the heart goes on, half a beat behind, and everything that was cut in between finds out.
 *
 * <p>{@code intro/PowerIntroService} runs it as it does every awakening (its charge, release and aftermath); what starts
 * it is {@link Bearer} (a dawn) or {@code events/AwakeningService} (something about to kill them). The drawing is one
 * piece, {@code Piece.WW_WAKE}, on the same ticks of {@link WorldwalkingGeometry}.
 */
public final class Waking {
    /** What the seed of a {@code Piece.WW_WAKE} says: a beat of the thing that sleeps, or all of the scene. */
    public static final int STIR = 1, STOP = 2;

    /** How far ahead is open enough to look into, and the least a cut in a wall stands before them. */
    private static final double OPEN = 4.5, LEAST = 1;

    private Waking() {}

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
    /** How far ahead of them the cut stands: in the open, or in a tight place just this side of the wall. */
    public static double stands(ServerPlayer p) { return Math.clamp(room(p, StyleHits.level(p)) - .3, LEAST, WAKE_STANDS); }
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
        OldLand.home(p, WalkerData.get(p.getServer()).of(p.getUUID()).home, StyleHits.level(p));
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
        // Each one rings as it takes its place, a step up from the one before.
        if (in >= 0 && in % WAKE_EACH == 0 && in / WAKE_EACH < 9)
            sound(p, Shards.heart(p), SoundEvents.AMETHYST_BLOCK_CHIME, 1.3F, .6F + .11F * in / WAKE_EACH);
        if (age == WAKE_CUT - 5) sound(p, Shards.heart(p), SoundEvents.AMETHYST_BLOCK_RESONATE, 1.2F, 1.5F);
    }

    /** The sword goes round them once, and past the last of the cut is home. */
    public static void release(ServerPlayer p) {
        Vec3 way = StyleHits.level(p), at = p.getEyePosition().add(way.scale(stands(p))).add(0, -.2, 0);
        Shards.SHARDS.fill(p);
        pose(p, ArmPose.WW_AWAKEN, WAKE_ON + WAKE_SETTLES);
        Seams.whole(p, at, upright(p), WAKE_LENGTH, WAKE_WIDE, WAKE_LASTS);
        sound(p, at, SoundEvents.GLASS_BREAK, 1.4F, .5F);
        sound(p, at, SoundEvents.TRIDENT_RIPTIDE_3.value(), .8F, 1.2F);
        shake(p, p.position(), 14, .5F, 10);
        p.playNotifySound(ModSounds.NEW_BEGINNING.get(), SoundSource.MUSIC, .4F, 1);
        // The cut has been made in every one of them. Nothing falls while there is no time for it to fall in.
        for (LivingEntity t : StyleHits.foes(p, p.position().add(0, 1, 0), WAKE_CUTS)) {
            Vec3 middle = Casts.centre(t), across = StyleHits.right(middle.subtract(p.position()).multiply(1, 0, 1).normalize()).add(0, .35, 0);
            show(p, Piece.WW_PLAN, middle, middle.add(across), Math.clamp(t.getBbWidth() * 2.2, .9, 3), null, WAKE_ON);
        }
    }

    /** One tick of it after the cut; {@code peril}: what was about to kill them, or null at a dawn. */
    public static void after(ServerPlayer p, int tick, @Nullable Danger.Peril peril) {
        if (tick < WAKE_ON) { if (tick > 0) stop(p, WAKE_CUT + tick); return; }
        if (tick == WAKE_ON) goesOn(p, peril);
        if (tick == WAKE_ON + 5) p.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1, .75F);
        if (tick == WAKE_ON + WAKE_SETTLES - 1) p.sendSystemMessage(Component.translatable(
                Bearer.hadTime(p.getServer(), p.getUUID()) ? "worldwalking.heroesevolved.woke_time" : "worldwalking.heroesevolved.woke").withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
    }

    /** Cut short: what was hung goes on. */
    public static void cancel(ServerPlayer p) { Heartbeat.thaw(p); PowerCombos.hover(p, false); }

    /** Nobody moves, the bearer least of all: one who was falling hangs in the air. */
    private static void stop(ServerPlayer p, int age) {
        StyleMotion.push(p, new Vec3(0, p.onGround() ? Math.min(0, p.getDeltaMovement().y) : 0, 0));
        p.resetFallDistance();
        if (age % 4 == 0) Heartbeat.stop(p, WAKE_REACH, Reserve.now(p) + WAKE_CUT + WAKE_ON - age);
    }

    /** The beat after: it lands everywhere at once. */
    private static void goesOn(ServerPlayer p, @Nullable Danger.Peril peril) {
        Heartbeat.thaw(p);
        PowerCombos.hover(p, false);
        p.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.PLAYERS, 1.4F, .6F);
        ScreenTintPayload.send(p, 0x70C9B4FF, 14, ScreenTintPayload.Style.FLASH);
        shake(p, p.position(), 14, .5F, 10);
        Vec3 middle = p.position().add(0, 1, 0);
        for (LivingEntity t : StyleHits.foes(p, middle, WAKE_CUTS)) {
            Vec3 at = Casts.centre(t), away = at.subtract(middle).multiply(1, 0, 1);
            away = away.lengthSqr() < 1e-4 ? StyleHits.level(p) : away.normalize();
            answer(p, at.subtract(away.scale(t.getBbWidth() * .5)), away.scale(-1), Math.clamp(t.getBbWidth(), .7, 2));
            Casts.move(t, away.scale(1.1).add(0, .35, 0));
            Danger.strike(p, t, p.damageSources().playerAttack(p), (float) damage(p, 9));
        }
        // The blade is theirs now: what is left of it at this Level comes to the hand.
        draw(p);
        out(p, peril);
    }

    /** What a blade that opens the air is for: a drop, a fire or deep water is left by a cut, and they come out of another on dry ground. */
    private static void out(ServerPlayer p, @Nullable Danger.Peril peril) {
        boolean fall = peril == Danger.Peril.FALL || peril != null && !p.onGround() && !p.isInWater() && !p.isInLava();
        if (!fall && peril != Danger.Peril.FIRE && peril != Danger.Peril.DROWNING) return;
        Vec3 to = fall ? under(p) : ashore(p);
        if (to == null) {
            // Nowhere near: they are let down gently, and what they are in lets go of them for a while.
            p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100));
            p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 300));
            p.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 300));
            if (p.isInLava() || p.isInWater()) StyleMotion.push(p, new Vec3(0, .9, 0));
            return;
        }
        if (to.distanceToSqr(p.position()) < 2.25) return;
        Vec3 way = StyleHits.level(p);
        Seams.Seam in = Seams.whole(p, p.position().add(0, 1, 0), upright(p), 2.6, WIDEST, 30),
                out = Seams.whole(p, to.add(0, 1.1, 0).subtract(way.scale(.5)), upright(p), 2.6, WIDEST, 30);
        StyleHits.blink(p, to);
        StyleMotion.push(p, Vec3.ZERO);
        p.clearFire();
        p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100));
        rang(in, out);
    }

    /** The ground under a fall, if there is any the length of one below. */
    private static @Nullable Vec3 under(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        for (BlockPos.MutableBlockPos at = p.blockPosition().mutable(); p.getBlockY() - at.getY() < 96 && level.hasChunkAt(at) && !level.isOutsideBuildHeight(at); at.move(0, -1, 0))
            if (!level.getFluidState(at).isEmpty()) return level.getFluidState(at).is(net.minecraft.tags.FluidTags.LAVA) ? ashore(p) : Vec3.atBottomCenterOf(at.above());
            else if (stands(level, at)) return Vec3.atBottomCenterOf(at);
        return null;
    }

    /** The nearest dry ground with room to stand. */
    private static @Nullable Vec3 ashore(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        BlockPos here = p.blockPosition(), best = null;
        double least = Double.MAX_VALUE;
        for (int r = 1; r <= WAKE_ASHORE && r * r < least; r++) for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            if (Math.max(Math.abs(x), Math.abs(z)) != r) continue;
            for (int y = -6; y <= 14; y++) {
                BlockPos at = here.offset(x, y, z);
                double far = at.distSqr(here);
                if (far < least && level.hasChunkAt(at) && stands(level, at)) { least = far; best = at; }
            }
        }
        return best == null ? null : Vec3.atBottomCenterOf(best);
    }
    private static boolean stands(ServerLevel level, BlockPos at) {
        BlockState under = level.getBlockState(at.below());
        return under.isFaceSturdy(level, at.below(), net.minecraft.core.Direction.UP) && !under.is(net.minecraft.world.level.block.Blocks.MAGMA_BLOCK) && open(level, at) && open(level, at.above());
    }
    private static boolean open(ServerLevel level, BlockPos at) {
        BlockState s = level.getBlockState(at);
        return s.getCollisionShape(level, at).isEmpty() && s.getFluidState().isEmpty() && !s.is(net.minecraft.tags.BlockTags.FIRE);
    }
}
