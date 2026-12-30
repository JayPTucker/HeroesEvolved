package com.jayptucker.heroesevolved.time;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Stopped Clock (Stillness, December 2026): you step out of time for up to three seconds. Nothing can hurt, push or
 * touch you and you can't act; shots that reach the shell hang in it, and whoever strikes it is stopped for a second
 * (their blow is stored like any blow on a creature held in stopped time). Press again, or wait, and time catches up:
 * the hanging shots fly back the way they came, yours now (with Return to Sender they fly half again as fast and curve
 * onto the foe nearest your aim).
 *
 * <p>The clock keeps its {@code ServerPlayer} and ticks on the server tick, so game-test players run it too. Numbers are
 * {@link TimeGeometry}'s {@code CLOCK_*}, which {@code TimeArt} reads.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class StoppedClock {
    private static final class Clock {
        final ServerPlayer owner; final ServerLevel level; final Vec3 at; final float yaw, pitch; final long until;
        /** Each caught shot, the motion it came in with, and whether it already ignored gravity (given back as it was). */
        final Map<Projectile, Caught> shots = new LinkedHashMap<>();
        Clock(ServerPlayer owner, long until) {
            this.owner = owner; this.level = owner.serverLevel(); this.at = owner.position();
            this.yaw = owner.getYRot(); this.pitch = owner.getXRot(); this.until = until;
        }
    }
    private record Caught(Vec3 came, boolean floated) {}
    private static final Map<UUID, Clock> CLOCKS = new HashMap<>();

    private StoppedClock() {}

    /** Whether this body stands outside time now: asked by {@code PowerRules.canActHeldInTime}, so cheap when no one does. */
    public static boolean outside(Entity entity) { return !CLOCKS.isEmpty() && CLOCKS.containsKey(entity.getUUID()); }

    public static boolean canUse(ServerPlayer p) { return !outside(p) && !p.isPassenger(); }

    static boolean start(ServerPlayer p) {
        if (!canUse(p)) return false;
        Clock clock = new Clock(p, now(p) + TimeGeometry.CLOCK_TICKS);
        CLOCKS.put(p.getUUID(), clock);
        p.setDeltaMovement(Vec3.ZERO);
        p.hurtMarked = true;
        // Drawn in and clenched, then locked dead still: Freeze's own stillness, held for as long as it lasts.
        ArmPosePayload.show(p, ArmPose.TIME_STILL, TimeGeometry.CLOCK_TICKS);
        TimeGeometry.show(clock.level, Piece.TIME_CLOCK, p.position(), p.position(), (float) TimeGeometry.CLOCK_RADIUS + TimeGeometry.CLOCK_FIRST, p);
        TimeVeil.aloud(() -> {
            clock.level.playSound(null, p.blockPosition(), ModSounds.TIME_SLOW_STOP.get(), SoundSource.PLAYERS, .8F, 1.5F);
            clock.level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1, .5F);
        });
        return true;
    }

    /**
     * Any power key pressed outside time lets it catch up (asked by {@code AbilityUseService} before every refusal, since
     * {@code PowerRules} says no to everything else while you stand outside time).
     */
    public static void pressed(ServerPlayer p) { resume(p); }

    /** The second press: time catches up now. Free (a follow-up); false when no clock stands. */
    static boolean resume(ServerPlayer p) {
        Clock clock = CLOCKS.remove(p.getUUID());
        if (clock == null) return false;
        catchUp(clock);
        return true;
    }

    /** Time catches up: every shot that hung in the shell flies back the way it came, yours now. */
    private static void catchUp(Clock clock) {
        ServerPlayer p = clock.owner;
        boolean sender = p.isAlive() && SpaceTimeSkills.has(p, SpaceTimeSkills.RETURN_TO_SENDER);
        LivingEntity mark = sender ? Targeting.livingEntityInSight(p, 48, t -> SpaceTimeSkills.hostileTo(p, t)) : null;
        int given = 0;
        for (var entry : clock.shots.entrySet()) {
            Projectile shot = entry.getKey();
            if (shot.isRemoved()) continue;
            Vec3 came = entry.getValue().came();
            Vec3 heading = came.lengthSqr() < 1e-4 ? p.getLookAngle() : came.normalize().scale(-1);
            if (mark != null) heading = mark.getBoundingBox().getCenter().subtract(shot.position()).normalize();
            double speed = Math.max(.8, came.length()) * (sender ? 1.5 : 1);
            shot.setNoGravity(entry.getValue().floated());
            shot.setOwner(p);
            shot.setDeltaMovement(heading.scale(speed));
            shot.hurtMarked = true;
            if (mark != null) SpaceTimeSkills.home(p, shot, mark);
            given++;
        }
        ArmPosePayload.show(p, ArmPose.TIME_THROW, 12);
        TimeGeometry.show(clock.level, Piece.TIME_CLOCK_BREAK, p.position(), p.position(), Math.max(1, given), p);
        TimeVeil.aloud(() -> {
            clock.level.playSound(null, p.blockPosition(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 1, .8F);
            clock.level.playSound(null, p.blockPosition(), ModSounds.TIME_BLINK.get(), SoundSource.PLAYERS, .6F, 1.5F);
        });
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) { tick(event.getServer()); }

    public static void tick(MinecraftServer server) {
        if (CLOCKS.isEmpty()) return;
        long now = server.overworld().getGameTime();
        for (var entry : List.copyOf(CLOCKS.entrySet())) {
            Clock clock = entry.getValue();
            if (CLOCKS.get(entry.getKey()) != clock) continue;
            ServerPlayer p = clock.owner;
            if (!p.isAlive() || p.isRemoved() || p.serverLevel() != clock.level || now >= clock.until) {
                CLOCKS.remove(entry.getKey(), clock);
                catchUp(clock);
                continue;
            }
            // Held where time let go of you: re-anchored every tick, as a held creature is.
            if (p.position().distanceToSqr(clock.at) > 1e-4) p.teleportTo(clock.level, clock.at.x, clock.at.y, clock.at.z, p.getYRot(), p.getXRot());
            p.setDeltaMovement(Vec3.ZERO);
            p.resetFallDistance();
            // Shots that reach the shell hang there (your own pass through).
            Vec3 middle = p.getBoundingBox().getCenter();
            double r = TimeGeometry.CLOCK_RADIUS + .4;
            for (Projectile shot : clock.level.getEntitiesOfClass(Projectile.class, new AABB(middle, middle).inflate(r),
                    s -> s.getOwner() != p && s.position().distanceToSqr(middle) <= r * r)) {
                if (clock.shots.containsKey(shot) || clock.shots.size() >= TimeGeometry.SEAL_SHOTS) continue;
                clock.shots.put(shot, new Caught(shot.getDeltaMovement(), com.jayptucker.heroesevolved.newpower.Lent.WEIGHT.without(shot)));
                shot.setDeltaMovement(Vec3.ZERO); shot.setNoGravity(true); shot.hurtMarked = true;
                clock.level.playSound(null, shot.blockPosition(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, .7F, 1.6F);
            }
            for (Projectile shot : clock.shots.keySet()) if (!shot.isRemoved()) { shot.setDeltaMovement(Vec3.ZERO); shot.hurtMarked = true; }
            // Re-sent each second after the first (which plays the build), for anyone who walks into sight of it.
            long left = clock.until - now;
            if (left % 20 == 0 && left >= 20 && left < TimeGeometry.CLOCK_TICKS)
                TimeGeometry.show(clock.level, Piece.TIME_CLOCK, clock.at, clock.at, (float) TimeGeometry.CLOCK_RADIUS, p);
        }
    }

    /**
     * Nothing touches you outside time. Runs ahead of everything else, so stopped time stores no blow on you either; only
     * what ignores invulnerability (the void, /kill) still lands. A creature that strikes the shell is stopped for a
     * second, its blow stored like any blow on a held creature.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void hurt(LivingIncomingDamageEvent event) {
        if (CLOCKS.isEmpty() || !(event.getEntity() instanceof ServerPlayer p)) return;
        Clock clock = CLOCKS.get(p.getUUID());
        if (clock == null || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        event.setCanceled(true);
        if (event.getSource().getDirectEntity() instanceof LivingEntity striker && striker != p
                && SpaceTimeSkills.hostileTo(p, striker) && SpaceTimeService.holder(striker) == null) {
            int ticks = OwnClock.hold(striker, TimeGeometry.CLOCK_HOLD);
            if (ticks > 0) SpaceTimeSkills.holdFor(p, striker, ticks); else OwnClock.slips(striker);
            clock.level.playSound(null, striker.blockPosition(), SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.PLAYERS, .9F, .5F);
        }
    }

    /** Outside time you can't strike, use or break anything. */
    @SubscribeEvent
    public static void attack(AttackEntityEvent event) { if (outside(event.getEntity())) event.setCanceled(true); }
    @SubscribeEvent
    public static void use(PlayerInteractEvent.RightClickItem event) { if (outside(event.getEntity())) event.setCanceled(true); }
    @SubscribeEvent
    public static void useBlock(PlayerInteractEvent.RightClickBlock event) { if (outside(event.getEntity())) event.setCanceled(true); }
    @SubscribeEvent
    public static void dig(PlayerInteractEvent.LeftClickBlock event) { if (outside(event.getEntity())) event.setCanceled(true); }

    /** Death, logout or the power taken: time catches up at once. */
    public static void forget(ServerPlayer p) {
        Clock clock = CLOCKS.remove(p.getUUID());
        if (clock != null) catchUp(clock);
    }

    @SubscribeEvent
    public static void stopping(ServerStoppingEvent event) { CLOCKS.clear(); }

    private static long now(ServerPlayer p) { return p.getServer().overworld().getGameTime(); }
}
