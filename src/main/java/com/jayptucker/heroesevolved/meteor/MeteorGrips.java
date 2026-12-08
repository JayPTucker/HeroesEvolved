package com.jayptucker.heroesevolved.meteor;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.PowerBalance;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.energy.StaminaDrain;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A telekinetic's far hand on a meteor (December 2026, the user: "someone with Telekinesis having to hold it back somehow
 * or move it to go a different direction"). Grip with a meteor in the crosshair, up to {@link MeteorGeometry#GRIP_REACH}
 * off, takes hold of it (an empath channeling Telekinesis too: {@link FightingStyles#wields}). While it is held a great one falls at {@link MeteorGeometry#GRIP_PACE} of its pace for each hand
 * on it (a falling star hangs still), and its landing spot slides toward where the telekinetic aims, no further than
 * {@link MeteorGeometry#steerMost} from where it was going. The hold pays the Grip's table drain every second (a great
 * one more for more rock left), and lets go when the bar runs dry, when the holder can't act or goes out of reach, or on
 * Shift + Grip. Grip again flings the landing spot on toward the aim and lets go.
 *
 * <p>Held things tick on the server tick and keep their {@link ServerPlayer}: the meteor's own tick runs every hold on it
 * ({@link #tick(Meteor)}).
 */
public final class MeteorGrips {
    static final String DRAIN = "meteor_grip";
    /** What the Grip's table drain is when the table has none. */
    static final double DRAIN_FALLBACK = 6;
    /** The hand is shown again this often. */
    static final int POSE_EVERY = 20;

    private static final Map<ServerPlayer, Meteor> HELD = new HashMap<>();

    private MeteorGrips() {}

    /** Whether {@code p} holds a meteor. */
    public static boolean holding(ServerPlayer p) { return HELD.containsKey(p); }

    /** The meteor {@code p} holds, or null. */
    public static Meteor held(ServerPlayer p) { return HELD.get(p); }

    /** The meteor whose body is in {@code p}'s crosshair within {@code reach}, in clear sight; null if none. */
    public static Meteor inSights(ServerPlayer p, double reach) {
        ServerLevel level = p.serverLevel();
        Vec3 eye = p.getEyePosition(), end = eye.add(p.getLookAngle().scale(reach));
        Meteor best = null;
        double nearest = Double.MAX_VALUE;
        for (Meteor m : Meteors.all()) {
            if (m.level != level || m.body == null || m.body.isRemoved()) continue;
            AABB box = m.body.getBoundingBox().inflate(1);
            var hit = box.clip(eye, end);
            if (hit.isEmpty() && !box.contains(eye)) continue;
            double d = hit.map(eye::distanceTo).orElse(0.0);
            if (d < nearest && clear(level, eye, m)) { nearest = d; best = m; }
        }
        return best;
    }

    /** What Grip would take: a meteor in the crosshair, if this player is a telekinetic who can act. */
    public static Meteor target(ServerPlayer p) {
        if (!FightingStyles.wields(p, ModAbilities.TELEKINESIS_ID) || !PowerRules.canAct(p) || holding(p)) return null;
        return inSights(p, MeteorGeometry.GRIP_REACH);
    }

    /** The far hand closes on the meteor in the crosshair. Returns whether it did. */
    public static boolean take(ServerPlayer p) {
        Meteor m = target(p);
        if (m == null) return false;
        HELD.put(p, m);
        m.grips.add(p);
        StaminaDrain.start(p, DRAIN, PowerBalance.drain("telekinesis_grip", DRAIN_FALLBACK) * MeteorGeometry.gripCost(m.great, m.mass()),
                false, () -> let(p, true));
        ArmPosePayload.show(p, ArmPose.KINETIC_HOLD, POSE_EVERY + 6);
        Vec3 sky = m.sky();
        p.serverLevel().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BREEZE_CHARGE, SoundSource.PLAYERS, 1.0F, 0.5F);
        m.level.playSound(null, sky.x, sky.y, sky.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.WEATHER, m.great ? 4 : 2, 0.5F);
        m.level.playSound(null, sky.x, sky.y, sky.z, SoundEvents.ANVIL_LAND, SoundSource.WEATHER, m.great ? 2 : 1, 0.5F);
        Meteors.sync(m, false);
        return true;
    }

    /** Grip again: the landing spot is flung on toward the aim, and the hand lets go. */
    public static boolean fling(ServerPlayer p) {
        Meteor m = HELD.get(p);
        if (m == null) return false;
        Vec3 aim = aim(p, m);
        if (aim != null) steer(m, aim, MeteorGeometry.fling(m.great));
        ArmPosePayload.show(p, ArmPose.KINETIC_FLING, 12);
        p.serverLevel().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1.2F, 0.5F);
        Vec3 sky = m.sky();
        m.level.playSound(null, sky.x, sky.y, sky.z, SoundEvents.BREEZE_SHOOT, SoundSource.WEATHER, m.great ? 4 : 2, 0.4F);
        let(p, false);
        return true;
    }

    /** Shift + Grip: the hand lets go. */
    public static boolean release(ServerPlayer p) {
        if (!holding(p)) return false;
        let(p, false);
        ArmPosePayload.clear(p);
        return true;
    }

    /** Every hand on {@code m} for one tick: a holder who can't hold it lets go; the rest steer it toward their aim. */
    static void tick(Meteor m) {
        if (m.grips.isEmpty()) return;
        long now = m.level.getGameTime();
        for (ServerPlayer p : List.copyOf(m.grips)) {
            if (!holds(p, m)) { let(p, true); continue; }
            Vec3 aim = aim(p, m);
            if (aim != null) steer(m, aim, MeteorGeometry.steer(m.great));
            if (now % POSE_EVERY == 0) ArmPosePayload.show(p, ArmPose.KINETIC_HOLD, POSE_EVERY + 6);
        }
    }

    /** How fast {@code m} falls under the hands on it. */
    static float pace(Meteor m) { return MeteorGeometry.gripPace(m.great, m.grips.size()); }

    /** Every hand on {@code m} lets go (it landed, broke, burned up). */
    static void forget(Meteor m) {
        for (ServerPlayer p : List.copyOf(m.grips)) {
            HELD.remove(p);
            StaminaDrain.stop(p, DRAIN);
            ArmPosePayload.clear(p);
        }
        m.grips.clear();
    }

    public static void clear() { HELD.clear(); }

    // ------------------------------------------------------------------

    private static boolean holds(ServerPlayer p, Meteor m) {
        if (p.isRemoved() || !p.isAlive() || p.isSpectator() || p.level() != m.level || HELD.get(p) != m) return false;
        if (!PowerRules.canAct(p) || !FightingStyles.wields(p, ModAbilities.TELEKINESIS_ID)) return false;
        Vec3 middle = m.body != null && !m.body.isRemoved() ? m.body.getBoundingBox().getCenter() : m.sky();
        return p.getEyePosition().distanceTo(middle) <= MeteorGeometry.GRIP_REACH * 1.25;
    }

    private static void let(ServerPlayer p, boolean slipped) {
        Meteor m = HELD.remove(p);
        StaminaDrain.stop(p, DRAIN);
        if (m == null) return;
        m.grips.remove(p);
        if (slipped) {
            ArmPosePayload.clear(p);
            p.serverLevel().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.BREEZE_DEFLECT, SoundSource.PLAYERS, 1.0F, 0.5F);
        }
        Meteors.sync(m, false);
    }

    /**
     * Where {@code p} aims on the ground: where their look meets the ground, or else where it crosses the height the
     * meteor will land at; null if they look up past it.
     */
    static Vec3 aim(ServerPlayer p, Meteor m) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        var hit = p.serverLevel().clip(new ClipContext(eye, eye.add(look.scale(256)), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY,
                CollisionContext.empty()));
        if (hit.getType() == HitResult.Type.BLOCK) return hit.getLocation();
        if (look.y >= -1.0E-3) {
            // Looking level or up: the aim is the flat way they face, a long way out.
            Vec3 flat = new Vec3(look.x, 0, look.z);
            return flat.lengthSqr() < 1.0E-4 ? null : new Vec3(eye.x, m.land.y, eye.z).add(flat.normalize().scale(256));
        }
        double t = (m.land.y - eye.y) / look.y;
        return eye.add(look.scale(Math.max(0, t)));
    }

    /** Slides the landing spot up to {@code step} blocks toward {@code toward}, no further than its reach from where it was going. */
    static void steer(Meteor m, Vec3 toward, double step) {
        Vec3 flat = new Vec3(toward.x - m.land.x, 0, toward.z - m.land.z);
        double d = flat.length();
        if (d < 0.05) return;
        Vec3 next = m.land.add(flat.scale(Math.min(step, d) / d));
        Vec3 off = new Vec3(next.x - m.aimed.x, 0, next.z - m.aimed.z);
        double most = MeteorGeometry.steerMost(m.great);
        if (off.length() > most) next = new Vec3(m.aimed.x, next.y, m.aimed.z).add(off.normalize().scale(most));
        double y = m.land.y;
        // The ground is looked for again once the spot has moved a block, and only over loaded ground.
        if (Math.abs(Math.floor(next.x) - Math.floor(m.land.x)) + Math.abs(Math.floor(next.z) - Math.floor(m.land.z)) > 0)
            y = Meteors.ground(m.level, next).y;
        m.land = new Vec3(next.x, y, next.z);
    }

    private static boolean clear(ServerLevel level, Vec3 eye, Meteor m) {
        Vec3 to = m.body.getBoundingBox().getCenter();
        var hit = level.clip(new ClipContext(eye, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, CollisionContext.empty()));
        return hit.getType() == HitResult.Type.MISS || m.body.getBoundingBox().inflate(1).contains(hit.getLocation())
                || hit.getLocation().distanceToSqr(to) < 4;
    }
}
