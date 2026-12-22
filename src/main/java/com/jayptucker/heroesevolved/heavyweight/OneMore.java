package com.jayptucker.heroesevolved.heavyweight;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.sounds.PowerCue;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry.*;
import static com.jayptucker.heroesevolved.heavyweight.HeavyweightService.*;

/** One More, and what it costs: all the weight you ignored, one slab after another, and everyone near brought down with you. */
final class OneMore {
    /** The most they weighed while it lasted: what comes down at the end. */
    private static final Map<UUID, Integer> MOST = new HashMap<>();
    private OneMore() {}

    static void started(ServerPlayer p) {
        MOST.put(p.getUUID(), 2 * Load.lifted(p));
        pose(p, ArmPose.HEAVY_ONE_MORE, 22);
        show(p, Piece.HEAVY_ONE_MORE, p.position(), p.position().add(StyleHits.level(p)), 1, p, Load.lifted(p));
        sound(p, p.position(), cue(PowerCue.HEAVY), 1.4F, 1);
        shake(p, p.position(), 12, .5F, 8);
        say(p, "heavyweight.heroesevolved.one_more");
    }
    static void tick(ServerPlayer p, int over) {
        MOST.merge(p.getUUID(), Load.weight(p), Math::max);
        if (over == 1) say(p, "heavyweight.heroesevolved.too_long");
        // Past the safe time it is half a heart a second, and it never kills by itself.
        if (over > 0 && over % 20 == 0) {
            if (p.getHealth() <= 1.5F) { Weights.WEIGHTS.endSurge(p); return; }
            p.hurt(p.damageSources().magic(), 1);
            shake(p, p.position(), 4, .3F, 5);
        }
    }
    static void ended(ServerPlayer p, int held, int now, Reserve.Pool pool) {
        int weight = Math.max(4, MOST.getOrDefault(p.getUUID(), now));
        MOST.remove(p.getUUID());
        if (!p.isAlive()) return;
        if (has(p, "shrug")) { shrug(p, weight); return; }
        buckle(p, (int) (pool.spentUntil - Reserve.now(p)), weight);
    }
    /** Down on one knee under all of it, for {@code ticks}. */
    static void buckle(ServerPlayer p, int ticks, int weight) {
        Load.dropAll(p);
        flag(p, LIGHT, false);
        Casts.start(new Buckled(p, ticks, Math.max(2, weight)));
    }

    /** The capstone: it all comes down round you, on everyone else. */
    private static void shrug(ServerPlayer p, int weight) {
        pose(p, ArmPose.HEAVY_SHRUG, 26);
        show(p, Piece.HEAVY_SHRUG, p.position(), p.position().add(StyleHits.level(p)), 5, null, weight);
        sound(p, p.position(), cue(PowerCue.HEAVY), 1.3F, 1.15F);
        Casts.start(new Casts.Cast(p, NewPowers.HEAVYWEIGHT) {
            final Set<UUID> hit = new HashSet<>();
            @Override protected boolean loose() { return true; }
            @Override protected boolean tick() {
                if (age < 8 || age % 2 != 0) return age < 20;
                double r = 2 + (age - 8) * .3;
                for (LivingEntity t : foes(p, p.position(), r)) if (hit.add(t.getUUID())) {
                    Vec3 out = t.position().subtract(p.position()).multiply(1, 0, 1).normalize();
                    strike(p, t, damage(p, 7, weight), new Vec3(0, -1, 0), weight);
                    down(p, t, 50);
                    Casts.move(t, out.scale(.5));
                }
                if (age == 10) { dent(p, p.position(), 5, weight); }
                return age < 20;
            }
        });
    }

    /** Off their feet and staying there a moment: slowed to nothing, sunk to a crouch. */
    static void down(ServerPlayer by, LivingEntity t, int ticks) {
        if (Casts.boss(t)) { t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40, 1, false, false, true), by); return; }
        com.jayptucker.heroesevolved.newpower.Captives.hold(by, t, com.jayptucker.heroesevolved.newpower.Captives.How.HELD, ticks);
        StyleMotion.push(t, new Vec3(0, -.6, 0));
        show(by, Piece.HEAVY_FLAT, t.position(), t.position(), 1, t, ticks);
    }

    /** On one knee under it, hands on the ground. Whoever crouches beside you takes half of what is left. */
    static final class Buckled extends Casts.Cast {
        private final int weight;
        private long until;
        private final Set<UUID> shared = new HashSet<>();
        Buckled(ServerPlayer p, int ticks, int weight) { super(p, NewPowers.HEAVYWEIGHT); this.weight = weight; until = Reserve.now(p) + ticks; }
        @Override protected boolean loose() { return true; }
        @Override protected boolean tick() {
            if (age == 1) {
                flag(p, HeavyweightService.BUCKLED, true);
                pose(p, ArmPose.HEAVY_BUCKLED, (int) (until - Reserve.now(p)));
                show(p, Piece.HEAVY_BUCKLE, p.position(), p.position().add(StyleHits.level(p)), BUCKLE_RADIUS, p, weight);
                sound(p, p.position(), cue(PowerCue.HEAVY), 1.5F, 1);
                say(p, "heavyweight.heroesevolved.buckled");
            }
            // The slabs land one by one; on the last, everyone near goes down too.
            if (age <= 13 && age % 3 == 1) shake(p, p.position(), 10, .5F, 4);
            if (age == 13) {
                dent(p, p.position(), BUCKLE_RADIUS, weight);
                for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, new AABB(p.position(), p.position()).inflate(BUCKLE_RADIUS, 2, BUCKLE_RADIUS), t -> t != p && t.isAlive() && !t.isSpectator())) {
                    if (t.distanceTo(p) > BUCKLE_RADIUS) continue;
                    boolean foe = Casts.foe(p, t);
                    if (!foe && !Allies.allied(p, t)) continue;
                    if (foe) { strike(p, t, damage(p, 4, weight / 2.0), new Vec3(0, -1, 0), weight / 2.0); down(p, t, 40); }
                    else if (!t.isCrouching()) StyleMotion.push(t, new Vec3(0, -.5, 0));
                }
            }
            p.setDeltaMovement(p.getDeltaMovement().multiply(0, 1, 0));
            for (ServerPlayer friend : level.getPlayers(f -> f != p && f.isCrouching() && f.distanceTo(p) < 2.4 && Allies.allied(p, f))) {
                if (!shared.add(friend.getUUID())) continue;
                long left = until - Reserve.now(p);
                until = Reserve.now(p) + left / 2;
                Weights.WEIGHTS.lift(p, until);
                friend.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, (int) Math.max(20, left / 2), 2, false, false, true));
                show(p, Piece.HEAVY_CATCH, friend.position().add(0, 1, 0), p.position().add(0, .8, 0), 1, friend, 2);
                sound(p, friend.position(), cue(PowerCue.IMPACT), .8F, 1.1F);
                say(friend, "heavyweight.heroesevolved.shared"); say(p, "heavyweight.heroesevolved.shared_you");
            }
            return Reserve.now(p) < until;
        }
        @Override protected void end() {
            flag(p, HeavyweightService.BUCKLED, false);
            com.jayptucker.heroesevolved.network.ArmPosePayload.clearIf(p, ArmPose.HEAVY_BUCKLED);
        }
    }
}
