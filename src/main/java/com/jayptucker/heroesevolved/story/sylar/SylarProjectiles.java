package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.effects.AbilityEffects;
import com.jayptucker.heroesevolved.network.AbilityEffectPayload.Kind;
import com.jayptucker.heroesevolved.network.TemporalProjectilePayload;
import com.jayptucker.heroesevolved.weapons.PowerWeapons;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import java.util.HashMap;
import java.util.Map;

/**
 * No gun gets past his hand (the user, December 23, 2026: "Make sure in all of sylar's fights he can block bullets even
 * nullifier rounds"). In every fight of his a bullet stops in the air in front of him, hangs there a moment, and the same
 * round goes back at whoever fired it: a Nullifier's and a Longshot's too, from any distance, however many come at once
 * (past {@link #MAX_HELD} he knocks them out of the air). A round that reaches him while he reels in his Collection still
 * switches his gifts off, but never this. The End has its own rules for what is shot at him ({@code endgame/InheritanceGifts}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class SylarProjectiles {
    public static final int HOLD_TICKS = 12, MAX_HELD = 32;
    private record Caught(SylarEntity boss, Entity shooter, Vec3 velocity, boolean gravity, long until) {}
    private static final Map<Projectile, Caught> HELD = new HashMap<>();
    private SylarProjectiles() {}
    /** How near his body the path of a round fired from inside his reach must pass, to have been meant for him. */
    private static final double MEANT = .4;
    /**
     * Whether his hand is up. Reeling, down or dying in his Collection it isn't, nor inside an Ability Dampener's field or
     * while a power silences him. The duel and the frozen city give him no such moment: there it always is.
     */
    private static boolean ready(SylarEntity boss) {
        return boss.isAlive() && !boss.isRemoved() && !boss.inheritance() && (boss.fighting() || boss.actor() || boss.dueling())
                && boss.stagger <= 0 && boss.downed < 0 && boss.dying < 0 && !Dampening.dampenedPastRounds(boss);
    }
    public static boolean intercept(ServerLevel level, Entity entity, Vec3 from, Vec3 to) {
        if (!(entity instanceof Projectile shot) || shot.isRemoved()) return false;
        // The End's Sylar gathers a handful of whatever was shot at him, and marks the way back (endgame/InheritanceGifts).
        if (com.jayptucker.heroesevolved.endgame.InheritanceGifts.meets(level, shot, from, to)) return true;
        if (!PowerWeapons.isBullet(shot)) return false;
        if (HELD.containsKey(shot)) return true;
        if (shot.getDeltaMovement().lengthSqr() < .001) return false;
        for (SylarEntity boss : level.getEntitiesOfClass(SylarEntity.class, new AABB(from, to).inflate(3), SylarProjectiles::ready)) {
            if (his(boss, shot)) continue;
            AABB reach = boss.getBoundingBox().inflate(1.8);
            Vec3 at = reach.clip(from, to).orElse(null);
            if (at == null) {
                // Fired from inside his reach: there is no edge to cross, so it stops where it is, if it is going to hit him.
                if (!reach.contains(from) || boss.getBoundingBox().inflate(MEANT).clip(from, to).isEmpty()) continue;
                at = from;
            } else if (PowerWeapons.bulletObstructed(shot, from, at)) continue;
            take(level, shot, boss, at, at.subtract(from).lengthSqr() < 1.0E-6 ? to.subtract(from) : at.subtract(from));
            return true;
        }
        return false;
    }
    /**
     * TaCZ says {@code shot} strikes {@code struck} now: true if that is him with his hand up, and it does nothing to him.
     * The sweep above has already stopped nearly all of them; whatever its geometry let by is knocked aside here (TaCZ
     * throws a round away once it has struck something, so there is nothing left to hold).
     */
    public static boolean stops(ServerLevel level, Entity shot, Entity struck) {
        if (!(struck instanceof SylarEntity boss) || !(shot instanceof Projectile round)) return false;
        if (boss.inheritance()) return com.jayptucker.heroesevolved.endgame.InheritanceGifts.turnsAside(level, round, boss);
        if (HELD.containsKey(round)) return true;
        if (!ready(boss) || his(boss, round)) return false;
        aside(level, round, boss, round.position(), round.getDeltaMovement());
        return true;
    }
    /** One he threw himself, or an ally's of his. */
    private static boolean his(SylarEntity boss, Projectile shot) {
        return shot.getOwner() == boss || shot.getOwner() != null && shot.getOwner().isAlliedTo(boss);
    }
    /** He takes it out of the air at {@code at}; with his hands full already, it is only knocked aside. */
    private static void take(ServerLevel level, Projectile shot, SylarEntity boss, Vec3 at, Vec3 way) {
        if (HELD.values().stream().filter(other -> other.boss == boss).count() >= MAX_HELD) { aside(level, shot, boss, at, way); return; }
        HELD.put(shot, new Caught(boss, shot.getOwner(), shot.getDeltaMovement(), com.jayptucker.heroesevolved.newpower.Lent.WEIGHT.without(shot), level.getGameTime() + HOLD_TICKS));
        boss.catching(true);
        shot.setPos(at); shot.setNoGravity(true); shot.setDeltaMovement(Vec3.ZERO);
        sync(level, shot, 0, way.normalize());
        AbilityEffects.send(level, Kind.TK_GRIP, boss.getEyePosition(), shot.position(), .7);
        boss.stopped(shot.getOwner());
    }
    /** Out of the air and gone. A stream of them draws one knock every other tick, not one each. */
    private static void aside(ServerLevel level, Projectile shot, SylarEntity boss, Vec3 at, Vec3 way) {
        if (boss.tickCount % 2 == 0) AbilityEffects.send(level, Kind.TK_WAVE, at, at.subtract(way.normalize()), .5);
        boss.stopped(shot.getOwner());
        shot.discard();
    }
    /** A shot he threw back is about to strike {@code struck}: true if his own fight deals with it. */
    public static boolean strikes(Entity shot, @org.jetbrains.annotations.Nullable Entity struck) {
        return shot instanceof Projectile round && com.jayptucker.heroesevolved.endgame.InheritanceGifts.strikes(round, struck);
    }
    private static void sync(ServerLevel level, Projectile shot, int interval, Vec3 direction) {
        PacketDistributor.sendToPlayersTrackingEntity(shot, new TemporalProjectilePayload(shot.getId(), interval,
                shot.position(), shot.getDeltaMovement(), direction, interval == 0));
    }
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void tick(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof Projectile shot) || !(shot.level() instanceof ServerLevel level)) return;
        if (com.jayptucker.heroesevolved.endgame.InheritanceGifts.holds(level, shot)) { event.setCanceled(true); return; }
        Caught caught = HELD.get(shot);
        if (caught != null) {
            if (ready(caught.boss) && level.getGameTime() < caught.until) { event.setCanceled(true); return; }
            HELD.remove(shot);
            caught.boss.catching(HELD.values().stream().anyMatch(other -> other.boss == caught.boss));
            Vec3 velocity = caught.velocity;
            if (ready(caught.boss)) {
                Vec3 aim = caught.shooter != null && caught.shooter.isAlive() && caught.shooter.level() == level
                        ? caught.shooter.getEyePosition().subtract(shot.position()).normalize() : velocity.normalize().scale(-1);
                velocity = aim.scale(Math.max(.5, velocity.length()));
                shot.setOwner(caught.boss);
                AbilityEffects.send(level, Kind.TK_LAUNCH, shot.position(), shot.position().add(aim.scale(4)), .8);
            }
            shot.setNoGravity(caught.gravity); shot.setDeltaMovement(velocity); shot.hurtMarked = true; shot.hasImpulse = true;
            sync(level, shot, 1, velocity.normalize());
            return;
        }
        if (intercept(level, shot, shot.position(), shot.position().add(shot.getDeltaMovement()))) event.setCanceled(true);
    }
    @SubscribeEvent public static void impact(ProjectileImpactEvent event) {
        if (event.getProjectile().level() instanceof ServerLevel level && intercept(level, event.getProjectile(),
                event.getProjectile().position(), event.getRayTraceResult().getLocation())) event.setCanceled(true);
    }
    /** One he threw back meets something: last of all, after every power that would turn or stop it has had its say. */
    @SubscribeEvent(priority = EventPriority.LOW) public static void thrownBack(ProjectileImpactEvent event) {
        if (!(event.getRayTraceResult() instanceof net.minecraft.world.phys.EntityHitResult hit)) com.jayptucker.heroesevolved.endgame.InheritanceGifts.lands(event.getProjectile());
        else if (strikes(event.getProjectile(), hit.getEntity())) event.setCanceled(true);
    }
    @SubscribeEvent public static void cleanup(net.neoforged.neoforge.event.tick.ServerTickEvent.Post event) {
        if (HELD.isEmpty()) return; // no copy a tick for nothing
        for (var entry : java.util.List.copyOf(HELD.entrySet())) if (entry.getKey().isRemoved()) {
            Caught caught = HELD.remove(entry.getKey());
            caught.boss.catching(HELD.values().stream().anyMatch(other -> other.boss == caught.boss));
        }
    }
    @SubscribeEvent public static void stop(ServerStoppingEvent event) {
        HELD.values().forEach(caught -> caught.boss.catching(false)); HELD.clear();
    }
}
