package com.jayptucker.heroesevolved.combo;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.PowerBalance;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.entropy.Surfaces;
import com.jayptucker.heroesevolved.forcefield.Fields;
import com.jayptucker.heroesevolved.journal.Objectives;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.HandsPayload;
import com.jayptucker.heroesevolved.network.TrueBluePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Soaring;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.sky.CloudHoles;
import com.jayptucker.heroesevolved.sounds.PowerCue;
import com.jayptucker.heroesevolved.sounds.PowerSounds;
import com.jayptucker.heroesevolved.story.LastSignalService;
import com.jayptucker.heroesevolved.time.FixedInTime;
import com.jayptucker.heroesevolved.time.TimeVeil;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.combo.TrueBlueGeometry.*;

/**
 * True Blue: the one thing Aurora and Sunborn do together, and only when both of them choose it. Standing close, one
 * holds out a hand (the Combo key) and the other takes it (the same key); one press alone does nothing. Then they stand
 * side by side with their inside hands together while green and gold run down their arms and turn blue, and it goes: a
 * beam that burns every foe in its way and bores through what stands there. The Aurora steers it. Either lets go by
 * pressing the key again. Nothing else about the two powers touches the other ({@code sunborn/Light} goes straight
 * through an Aurora's Field Lens and Curtain).
 *
 * <p>It is no {@link PowerCombos.Combo}: those play on a foe, and this needs none. It shares their switch (Shift + the
 * key), their cooldown and their rules for who is ready. Its numbers are {@link TrueBlueGeometry}'s and its cost is
 * {@code combo_true_blue} in the balance table.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class TrueBlue {
    public static final String ID = "true_blue", ACTION = "combo_" + ID;
    /** The Power Level both need. */
    public static final int LEVEL = 10;
    /** How long a hand is held out. */
    public static final int OFFERED = 160;
    /** What it breaks in one tick, in plain stone's worth ({@link #cost}); and how many of those are heard and seen breaking. */
    static final int BORES = 30, SHOWN = 5;
    /** Let go of before it fires, it is only this long until they can try again. */
    private static final int UNSPENT = 200;

    /** The two who can: whose light is green and whose is gold. */
    public record Pair(ServerPlayer aurora, ServerPlayer sunborn) {}

    /** A hand held out. */
    private record Offer(ServerPlayer by, long until) {}

    /** The two of them at it. */
    public static final class Run {
        private static int ids;
        final int id = ++ids;
        public final ServerPlayer aurora, sunborn;
        final ServerLevel level;
        /** The ground between them, and where each stood when they took hands. */
        final Vec3 middle, auroraFrom, sunbornFrom;
        /** Which side of the middle the Aurora stands on: 1 the right, -1 the left. */
        final int side;
        /** Which way they stand, and which way it points. */
        float stands, yaw, pitch;
        int age, spent = SPENT;
        double reach;
        boolean stopped;
        /** What it may not break, asked once. */
        final Set<BlockPos> refused = new HashSet<>();

        Run(Pair pair) {
            aurora = pair.aurora; sunborn = pair.sunborn; level = aurora.serverLevel();
            auroraFrom = aurora.position(); sunbornFrom = sunborn.position();
            middle = auroraFrom.lerp(sunbornFrom, .5);
            stands = yaw = aurora.getYRot();
            pitch = Mth.clamp(aurora.getXRot(), -UP, DOWN);
            side = auroraFrom.subtract(middle).dot(right(stands)) >= 0 ? 1 : -1;
        }

        public int age() { return age; }
        public boolean fires() { return age >= FIRE && age < spent; }
        public double reach() { return reach; }
        public Vec3 from() { return hands(middle, stands); }
        public Vec3 way() { return TrueBlueGeometry.way(yaw, pitch); }
        public List<ServerPlayer> players() { return List.of(aurora, sunborn); }

        /** Where one of them should be at {@code t}: in from where they stood, then turning with the aim. */
        Vec3 place(ServerPlayer p, double t, float facing) {
            Vec3 from = p == aurora ? auroraFrom : sunbornFrom, to = spot(middle, facing, p == aurora ? side : -side);
            double k = Mth.clamp(t / JOIN, 0, 1);
            return onGround(from.lerp(to, k * k * (3 - 2 * k)));
        }

        private Vec3 onGround(Vec3 at) {
            var hit = level.clip(new ClipContext(at.add(0, 1.1, 0), at.add(0, -1.1, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
            return hit.getType() == HitResult.Type.MISS ? at : hit.getLocation();
        }
    }

    private static final Map<UUID, Offer> OFFERS = new LinkedHashMap<>();
    private static final Map<UUID, Run> RUNS = new HashMap<>();
    private static final Map<UUID, HandsPayload> SENT = new HashMap<>();

    private TrueBlue() {}

    // ------------------------------------------------------------------
    // Who with whom
    // ------------------------------------------------------------------

    private static boolean wields(ServerPlayer p, net.minecraft.resources.ResourceLocation power) {
        return (PlayerProgressionService.getPowerLevel(p) >= LEVEL || com.jayptucker.heroesevolved.reborn.ColdRoom.teaches(p)) && PowerCombos.holds(p, power);
    }

    /** Whether the beam is one of the things {@code p} will come to do with a friend, whatever their Power Level is now: an Aurora or a Sunborn. */
    public static boolean theirs(ServerPlayer p) { return PowerCombos.holds(p, NewPowers.AURORA) || PowerCombos.holds(p, NewPowers.SUNBORN); }

    /** What it does more to than burn: a creature that answers to it in its own way. Told each {@link TrueBlueGeometry#BEAT} it stands in it, before it is hurt. */
    public interface Struck { void trueBlue(ServerPlayer aurora, ServerPlayer sunborn); }

    /** These two as an Aurora and a Sunborn of Level {@link #LEVEL} (or taught it by the story before that), or null. */
    public static Pair match(ServerPlayer a, ServerPlayer b) {
        if (a == b) return null;
        if (wields(a, NewPowers.AURORA) && wields(b, NewPowers.SUNBORN)) return new Pair(a, b);
        return wields(b, NewPowers.AURORA) && wields(a, NewPowers.SUNBORN) ? new Pair(b, a) : null;
    }

    /** Whether these two could take hands now, {@code slack} further apart than it takes. */
    private static boolean could(ServerPlayer a, ServerPlayer b, double slack) {
        return joined(a, b) && a.distanceToSqr(b) <= (NEAR + slack) * (NEAR + slack) && PowerCombos.ready(a) && PowerCombos.ready(b)
                && match(a, b) != null && a.hasLineOfSight(b);
    }

    /**
     * Whether these two may do it with each other: a combo's own rule, or the story asking it of them both. The walls and the
     * Navigator's hold are everybody's, and only this opens them: four with PvP on and no team between them were told
     * to press the key there, and it did nothing and said nothing (December 25, 2026).
     */
    private static boolean joined(ServerPlayer a, ServerPlayer b) {
        return PowerCombos.partners(a, b) || com.jayptucker.heroesevolved.reborn.ColdRoom.asks(a) && com.jayptucker.heroesevolved.reborn.ColdRoom.asks(b);
    }

    /** The nearest who could take this player's hand, or null. */
    public static ServerPlayer partner(ServerPlayer p, double slack) {
        if (!wields(p, NewPowers.AURORA) && !wields(p, NewPowers.SUNBORN)) return null;
        ServerPlayer best = null;
        for (ServerPlayer other : p.serverLevel().players())
            if (other != p && could(p, other, slack) && (best == null || other.distanceToSqr(p) < best.distanceToSqr(p))) best = other;
        return best;
    }

    public static Run run(ServerPlayer p) { return RUNS.get(p.getUUID()); }
    public static boolean running(ServerPlayer p) { return RUNS.containsKey(p.getUUID()); }
    public static List<Run> live() { return RUNS.values().stream().distinct().toList(); }
    /** Whether this player is holding out a hand. */
    public static boolean offering(ServerPlayer p) { return OFFERS.containsKey(p.getUUID()); }

    /** The hand held out that {@code p} could take: the nearest, where more than one has the same power. */
    private static Offer held(ServerPlayer p) {
        Offer best = null;
        for (Offer offer : List.copyOf(OFFERS.values()))
            if (offer.by != p && standing(offer) && could(offer.by, p, 1) && (best == null || offer.by.distanceToSqr(p) < best.by.distanceToSqr(p))) best = offer;
        return best;
    }

    private static boolean standing(Offer offer) {
        return offer.by.isAlive() && !offer.by.isRemoved() && now(offer.by) <= offer.until && partner(offer.by, 1.5) != null;
    }

    // ------------------------------------------------------------------
    // The key
    // ------------------------------------------------------------------

    /**
     * The Combo key with no foe in it: takes the hand held out to this player, or holds out theirs, or takes it back; while
     * it plays, lets go. Returns whether anything happened.
     */
    public static boolean press(ServerPlayer p) {
        Run run = run(p);
        if (run != null) return letGo(run);
        if (!PowerCombos.ready(p)) return false;
        Offer out = held(p);
        if (out != null) return take(out, p);
        if (offering(p)) { withdraw(p); return true; }
        ServerPlayer other = partner(p, 0);
        if (other == null || !footed(p, p)) return false;
        OFFERS.put(p.getUUID(), new Offer(p, now(p) + OFFERED));
        ArmPosePayload.show(p, ArmPose.BLUE_OFFER, OFFERED);
        PowerCombos.sound(p.serverLevel(), p.position().add(0, 1.2, 0), SoundEvents.AMETHYST_BLOCK_RESONATE, 1, 1.2F);
        other.playNotifySound(SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.PLAYERS, .8F, 1.2F);
        tell(p); tell(other);
        return true;
    }

    /** Both feet on the ground, or {@code told} hears why not. */
    private static boolean footed(ServerPlayer p, ServerPlayer told) {
        if (p.onGround() && Soaring.ride(p) == null) return true;
        told.displayClientMessage(Component.translatable("combo.heroesevolved.true_blue.ground").withStyle(ChatFormatting.GRAY), true);
        return false;
    }

    /** Takes a hand back in. */
    private static void withdraw(ServerPlayer p) {
        if (OFFERS.remove(p.getUUID()) == null) return;
        ArmPosePayload.show(p, ArmPose.BLUE_OFFER, -1);
        tell(p);
    }

    /** Every hand held out is taken back in (the admin console); how many there were. */
    public static int withdrawAll() {
        int n = OFFERS.size();
        for (Offer offer : List.copyOf(OFFERS.values())) withdraw(offer.by);
        return n;
    }

    /** The second press: both pay, and it begins. */
    private static boolean take(Offer offer, ServerPlayer taker) {
        Pair pair = match(offer.by, taker);
        List<ServerPlayer> both = List.of(taker, offer.by);
        for (ServerPlayer p : both) if (!footed(p, taker)) return false;
        if (!room(pair)) {
            for (ServerPlayer p : both) p.displayClientMessage(Component.translatable("combo.heroesevolved.true_blue.room").withStyle(ChatFormatting.GRAY), true);
            return false;
        }
        int cost = cost();
        for (ServerPlayer p : both) if (cost > 0 && PlayerEnergyService.getStamina(p) < cost) {
            PlayerEnergyService.refused(p);
            for (ServerPlayer q : both) q.displayClientMessage(Component.translatable("combo.heroesevolved.tired", p.getDisplayName()), true);
            return false;
        }
        for (ServerPlayer p : both) if (cost > 0 && PlayerEnergyService.tryConsume(p, cost)) MasteryService.awardEnergySpent(p, cost);
        start(pair);
        return true;
    }

    /** Whether they fit side by side where they are. */
    private static boolean room(Pair pair) {
        Run run = new Run(pair);
        for (ServerPlayer p : run.players())
            if (run.place(p, JOIN, run.stands).y > p.getY() + .6 || !run.level.noCollision(p, p.getDimensions(Pose.STANDING).makeBoundingBox(run.place(p, JOIN, run.stands).add(0, .05, 0)).deflate(.05))) return false;
        return true;
    }

    public static int cost() { return PowerBalance.energy(ACTION, PowerCombos.BASE_ENERGY); }
    public static int cooldown() { return PowerBalance.cooldown(ACTION, PowerCombos.BASE_COOLDOWN); }

    /** What each of the two does to a foe each {@link TrueBlueGeometry#BEAT} it stands in it. */
    public static double damage(ServerPlayer a, ServerPlayer b) {
        return 2.6 + .065 * (PlayerProgressionService.getPowerLevel(a) + PlayerProgressionService.getPowerLevel(b));
    }

    // ------------------------------------------------------------------
    // It plays
    // ------------------------------------------------------------------

    /** Starts it without the presses' checks or cost (tests, previews, the admin console). */
    public static Run start(Pair pair) {
        for (ServerPlayer p : List.of(pair.aurora, pair.sunborn)) {
            Run old = run(p);
            if (old != null) end(old, true);
            OFFERS.remove(p.getUUID());
            // Both hands are busy: a beam, a held field or a coat of theirs is let go.
            Casts.forget(p, NewPowers.AURORA);
            Casts.forget(p, NewPowers.SUNBORN);
        }
        Run run = new Run(pair);
        PowerCombos.face(run.sunborn, run.sunborn.getEyePosition().add(run.way().scale(8)));
        for (ServerPlayer p : run.players()) {
            RUNS.put(p.getUUID(), run);
            PowerCombos.rest(p, cooldown());
            // The Aurora on the right reaches in with the left hand, and the other way round.
            HumanoidArm inside = (p == run.aurora) == (run.side == 1) ? HumanoidArm.LEFT : HumanoidArm.RIGHT;
            ArmPosePayload.show(p, p.getMainArm() == inside ? ArmPose.BLUE_CLASP : ArmPose.BLUE_CLASP_OFF, SPENT + 2);
            p.displayClientMessage(Component.translatable("combo.heroesevolved." + ID).withStyle(ChatFormatting.BOLD).withColor(0x7FC4FF), true);
            tell(p);
        }
        PowerSounds.play(run.aurora, "aurora", PowerCue.CHARGE, 1, false);
        PowerSounds.play(run.sunborn, "sunborn", PowerCue.CHARGE, 1, false);
        send(run, false);
        return run;
    }

    /** One of them lets go: before it fires nothing comes of it; after, it is spent there and then. */
    private static boolean letGo(Run run) {
        if (run.age < JOIN) return false;
        if (run.age < FIRE) {
            for (ServerPlayer p : run.players()) PowerCombos.rest(p, UNSPENT);
            end(run, true);
        } else if (run.age < run.spent) spend(run);
        return true;
    }

    private static void spend(Run run) {
        run.spent = run.age;
        run.stopped = false;
        for (ServerPlayer p : run.players()) {
            ArmPosePayload.Playing now = ArmPosePayload.gesture(p);
            ArmPosePayload.show(p, now != null && now.pose() == ArmPose.BLUE_CLASP_OFF ? ArmPose.BLUE_PART_OFF : ArmPose.BLUE_PART, PARTS);
        }
        PowerCombos.sound(run.level, run.from(), SoundEvents.BEACON_DEACTIVATE, 1.6F, 1.1F);
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        for (Offer offer : List.copyOf(OFFERS.values())) if (!standing(offer)) withdraw(offer.by);
        for (Run run : live()) {
            try { step(run); }
            catch (RuntimeException broken) { HeroesEvolved.LOGGER.error("True Blue failed", broken); end(run, true); }
        }
        if (server.getTickCount() % 5 == 0) for (ServerPlayer p : server.getPlayerList().getPlayers()) tell(p);
    }

    private static void step(Run run) {
        for (ServerPlayer p : run.players()) {
            if (p.isRemoved() || !p.isAlive() || p.isSpectator() || p.serverLevel() != run.level) { end(run, true); return; }
            // A dampener, a stun, being thrown a way off: their hands are apart, whatever they meant.
            if (run.age < run.spent && (!PowerRules.canAct(p) || p.isPassenger()
                    || run.age > JOIN + 8 && p.position().distanceToSqr(run.place(p, run.age, run.stands)) > 2.5 * 2.5)) {
                for (ServerPlayer q : run.players()) q.displayClientMessage(Component.translatable("combo.heroesevolved.true_blue.broken").withStyle(ChatFormatting.RED), true);
                end(run, true);
                return;
            }
        }
        run.age++;
        aim(run);
        for (ServerPlayer p : run.players()) {
            // A real player's own client walks them in and holds them there (client/ComboClient.stand): told where to be a
            // tick at a time, one drawing few frames ran past it and then further past it back.
            if (p instanceof FakePlayer) p.setPos(run.place(p, run.age, run.stands));
        }
        if (run.age == FIRE) goes(run);
        if (run.fires()) {
            Fields.Met wall = Fields.met(run, RANGE);
            run.reach = bore(run, wall);
            // (A force field: nothing else in either world does anything to one.)
            if (wall != null && !run.stopped && run.reach >= wall.reach() - .8) { run.reach = wall.reach(); run.stopped = true; Fields.burn(run, wall); }
            if ((run.age - FIRE) % BEAT == 0) burn(run);
            sounds(run);
        } else if (run.age < FIRE) {
            // The thin line of where it will go.
            Vec3 from = run.from();
            run.reach = run.level.clip(new ClipContext(from, from.add(run.way().scale(RANGE)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty())).getLocation().distanceTo(from);
            Fields.Met wall = Fields.met(run, run.reach);
            if (wall != null) run.reach = wall.reach();
            if (run.age >= BLUE - 8 && run.age % 6 == 0)
                PowerCombos.sound(run.level, from, SoundEvents.AMETHYST_BLOCK_RESONATE, .9F, .7F + .9F * (run.age - BLUE + 8) / (FIRE - BLUE + 8));
        }
        if (run.age == run.spent) spend(run);
        if (run.age >= run.spent + PARTS) end(run, false);
        else send(run, false);
    }

    /** The Aurora aims: the two of them turn with their look until it fires, and then only the beam does. */
    private static void aim(Run run) {
        if (run.age >= run.spent) return;
        float yaw = run.aurora.getYRot(), pitch = Mth.clamp(run.aurora.getXRot(), -UP, DOWN);
        if (run.age < FIRE) {
            run.stands = run.yaw = toward(run.yaw, yaw, TURN);
            run.pitch = toward(run.pitch, pitch, TURN);
            return;
        }
        float out = Mth.clamp(Mth.wrapDegrees(yaw - run.stands), -CONE, CONE);
        run.yaw = toward(run.yaw, run.stands + out, SWING);
        run.pitch = toward(run.pitch, pitch, SWING);
    }

    private static void goes(Run run) {
        Vec3 from = run.from();
        PowerSounds.play(run.aurora, "aurora", PowerCue.HEAVY, 1, false);
        PowerSounds.play(run.sunborn, "sunborn", PowerCue.HEAVY, 1, false);
        PowerCombos.sound(run.level, from, SoundEvents.WARDEN_SONIC_BOOM, 2.4F, .7F);
        PowerCombos.sound(run.level, from, SoundEvents.BEACON_POWER_SELECT, 2, 1.5F);
        CameraShakePayload.sendAround(run.level, from, 40, .5F, 14);
        if (run.way().y > CloudHoles.STEEP && CloudHoles.hasSky(run.level)) CloudHoles.shot(run.level, from, from.add(run.way().scale(RANGE)), 6, 14);
        for (ServerPlayer p : run.players()) Objectives.complete(p, Objectives.COMBO);
    }

    private static void sounds(Run run) {
        int since = run.age - FIRE;
        Vec3 from = run.from(), end = from.add(run.way().scale(run.reach));
        if (since % 8 == 0) {
            PowerCombos.sound(run.level, from, SoundEvents.BEACON_AMBIENT, 2, 1.7F);
            PowerCombos.sound(run.level, from.lerp(end, .5), SoundEvents.CONDUIT_AMBIENT, 1.6F, 1.6F);
            CameraShakePayload.sendAround(run.level, from, 24, .14F, 9);
        }
        if (since % 5 == 0 && run.stopped) PowerCombos.sound(run.level, end, SoundEvents.LAVA_EXTINGUISH, .9F, .6F);
    }

    /** Every foe of them both that stands in it. A boss takes it standing; anyone else is driven back along it. */
    private static void burn(Run run) {
        Vec3 from = run.from(), way = run.way(), end = from.add(way.scale(run.reach));
        double damage = damage(run.aurora, run.sunborn);
        for (LivingEntity t : StyleHits.foes(run.aurora, from.lerp(end, .5), run.reach * .5 + 2)) {
            if (t == run.sunborn || !StyleHits.hostile(run.sunborn, t)) continue;
            var box = t.getBoundingBox();
            double out = Mth.clamp(box.getCenter().subtract(from).dot(way), 0, run.reach);
            var wide = box.inflate(wide(out) * .85);
            if (!wide.contains(from) && wide.clip(from, end).isEmpty()) continue;
            if (t instanceof Struck s) s.trueBlue(run.aurora, run.sunborn);
            Casts.hurt(run.aurora, t, damage);
            Casts.hurt(run.sunborn, t, damage);
            Casts.move(t, way.scale(.5).add(0, .08, 0));
        }
    }

    // ------------------------------------------------------------------
    // What it goes through
    // ------------------------------------------------------------------

    /**
     * Burns its way out as far as it can this tick, to {@code wall} at most, and says how far that is. Nothing the wall holds is in the
     * way of its skins: nobody may break it while the wall stands, so a bank of earth or a stone set just behind the first skin
     * stopped the beam there for good, and no one could tear the wall from that side.
     */
    private static double bore(Run run, Fields.@Nullable Met wall) {
        ServerLevel level = run.level;
        double range = wall == null ? RANGE : wall.reach();
        Vec3 from = run.from(), way = run.way();
        boolean breaks = HeroesEvolvedConfig.COMMON.trueBlueBreaksBlocks.get() && !FixedInTime.scene(level.dimension());
        int left = BORES, shown = 0;
        run.stopped = false;
        Set<BlockPos> seen = new HashSet<>();
        for (double d = .5; d <= range; d += .75) {
            Vec3 at = from.add(way.scale(d));
            if (!level.hasChunkAt(BlockPos.containing(at))) return d;
            double r = wide(d) + .5;
            for (BlockPos near : BlockPos.betweenClosed(BlockPos.containing(at.x - r, at.y - r, at.z - r), BlockPos.containing(at.x + r, at.y + r, at.z + r))) {
                BlockState state = level.getBlockState(near);
                if (state.isAir()) continue;
                BlockPos cell = near.immutable();
                if (!seen.add(cell) || wall != null && wall.field().shape().holds(Vec3.atCenterOf(cell))) continue;
                Vec3 off = Vec3.atCenterOf(cell).subtract(from);
                double along = off.dot(way), aside = Math.sqrt(Math.max(0, off.lengthSqr() - along * along));
                boolean core = aside < .6;
                if (along < -.2 || along > range || !core && aside > wide(along)) continue;
                boolean solid = !state.getCollisionShape(level, cell).isEmpty();
                if (!solid && !state.getFluidState().isEmpty()) continue;
                if (breaks && !run.refused.contains(cell)) {
                    if (left <= 0) { run.stopped = true; return Math.max(.5, along - .5); }
                    if (may(run, cell, state)) {
                        left -= cost(state, level, cell);
                        burnt(run, cell, state, shown++ < SHOWN);
                        continue;
                    }
                    run.refused.add(cell);
                }
                if (core && solid) { run.stopped = true; return Math.max(.5, along - .5); }
            }
        }
        return range;
    }

    /**
     * Whether it may burn this block away: the rules every power that breaks blocks keeps (build rights, spawn protection,
     * claims, sealed and story places, what nothing can break), and it leaves alone whatever keeps something (a chest, a
     * machine) and what somebody else built. The server's config can turn it all off ({@code trueBlueBreaksBlocks}).
     */
    static boolean may(Run run, BlockPos at, BlockState state) {
        ServerLevel level = run.level;
        return state.getDestroySpeed(level, at) >= 0 && !state.is(BlockTags.WITHER_IMMUNE) && level.getBlockEntity(at) == null
                && !FixedInTime.ground(level, at) && !LastSignalService.protectedBlock(level, at)
                && (Surfaces.theirs(run.aurora, level, at) || Surfaces.theirs(run.sunborn, level, at))
                && WorldMutationPolicy.canEdit(run.aurora, level, at);
    }

    /** How much of a tick's work one block is: harder ones take longer. */
    private static int cost(BlockState state, ServerLevel level, BlockPos at) { return 1 + (int) (state.getDestroySpeed(level, at) * .4F); }

    /** Gone: an ore leaves what is in it, everything else is burnt to nothing. */
    private static void burnt(Run run, BlockPos at, BlockState state, boolean shown) {
        if (state.is(Tags.Blocks.ORES)) { run.level.destroyBlock(at, true, run.aurora); return; }
        run.level.setBlock(at, state.getFluidState().createLegacyBlock(), 3);
        if (shown) run.level.levelEvent(2001, at, Block.getId(state));
    }

    // ------------------------------------------------------------------
    // Ending it
    // ------------------------------------------------------------------

    /** It is over, and both are let go. {@code broken}: cut short, and nothing more of it is drawn. */
    public static void end(Run run, boolean broken) {
        boolean live = false;
        for (ServerPlayer p : run.players()) live |= RUNS.remove(p.getUUID(), run);
        if (!live) return;
        for (ServerPlayer p : run.players()) {
            if (broken) ArmPosePayload.clear(p);
            PowerCombos.still(p);
            p.resetFallDistance();
            tell(p);
        }
        if (broken && run.age >= FIRE && run.age < run.spent) PowerCombos.sound(run.level, run.from(), SoundEvents.BEACON_DEACTIVATE, 1.6F, 1.1F);
        send(run, true);
    }

    /** This player's part in anything is over (death, logout, another world, the admin console); false if there was none. */
    public static boolean stop(ServerPlayer p) {
        boolean offered = offering(p);
        withdraw(p);
        Run run = run(p);
        if (run != null) end(run, true);
        return offered || run != null;
    }

    /** While it plays they can't step aside, so what hits either of them does half. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void incoming(LivingIncomingDamageEvent event) {
        if (RUNS.isEmpty() || !(event.getEntity() instanceof ServerPlayer p) || !running(p) || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        event.setAmount(event.getAmount() * .5F);
    }

    @SubscribeEvent public static void logout(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) { stop(p); SENT.remove(p.getUUID()); }
    }
    @SubscribeEvent public static void stopping(ServerStoppingEvent event) { OFFERS.clear(); RUNS.clear(); SENT.clear(); }

    // ------------------------------------------------------------------
    // What the clients need
    // ------------------------------------------------------------------

    /** Everyone near sees where they are with it this tick. */
    private static void send(Run run, boolean over) {
        Vec3 from = run.from(), end = from.add(run.way().scale(run.reach));
        TrueBluePayload payload = new TrueBluePayload(run.id, run.aurora.getId(), run.sunborn.getId(), over ? -1 : run.age, run.spent, run.side, from, run.stands, run.yaw, run.pitch, (float) run.reach, run.stopped);
        for (ServerPlayer viewer : run.level.players())
            if ((viewer.position().distanceToSqr(from) < 160 * 160 || viewer.position().distanceToSqr(end) < 160 * 160) && !TimeVeil.masks(viewer, from))
                PacketDistributor.sendToPlayer(viewer, payload);
    }

    /** Tells a player's client whose hand they could take, or offer theirs to, when that has changed. */
    private static void tell(ServerPlayer p) {
        if (p.connection == null) return;
        HandsPayload now = HandsPayload.NONE;
        if (!running(p) && PowerCombos.ready(p)) {
            Offer mine = OFFERS.get(p.getUUID()), theirs = held(p);
            ServerPlayer other = theirs != null ? theirs.by : partner(p, mine != null ? 1.5 : 0);
            if (other != null) now = new HandsPayload(other.getId(), theirs != null ? HandsPayload.THEIRS : mine != null ? HandsPayload.MINE : HandsPayload.NEAR,
                    theirs != null ? (int) (theirs.until - now(p)) : mine != null ? (int) (mine.until - now(p)) : 0);
        }
        HandsPayload was = SENT.getOrDefault(p.getUUID(), HandsPayload.NONE);
        if (was.partner() == now.partner() && was.kind() == now.kind()) return;
        SENT.put(p.getUUID(), now);
        PacketDistributor.sendToPlayer(p, now);
    }

    private static long now(ServerPlayer p) { return p.serverLevel().getGameTime(); }
}
