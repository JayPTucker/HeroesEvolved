package com.jayptucker.heroesevolved.pyro;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.expansion.Signatures;
import com.jayptucker.heroesevolved.flight.FlightService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Wingbeat (Phoenix): wings of flame burst
 * from the back and beat once. The beat throws you up ({@link PyroGeometry#WING_LIFT}, more with Pillar of Flame) and
 * you drift down on Slow Falling with the landing cushioned. The downbeat drives fire into the ground where you stood:
 * that ring ({@link PyroGeometry#WING_RADIUS}) is fixed and marked at once and bursts {@link PyroGeometry#WING_WARNING}
 * ticks later ({@link PyroGeometry#wingDamage}, three seconds of burning, thrown out; never a boss; whoever was dark opens). A free second press
 * in the air within {@link PyroGeometry#WING_DRIFT} ticks beats again, lifting you and carrying you along your aim.
 *
 * <p>Held state keeps its {@code ServerPlayer} and ticks from {@code PyroNodes.tick}.
 */
public final class Wingbeat {
    private static final class Beat {
        final ServerPlayer owner;
        final ServerLevel level;
        final Vec3 spot;
        final float damage;
        final boolean blue;
        final long burstAt, driftUntil;
        boolean burst, again;

        Beat(ServerPlayer owner, Vec3 spot, float damage, boolean blue, long now) {
            this.owner = owner;
            this.level = owner.serverLevel();
            this.spot = spot;
            this.damage = damage;
            this.blue = blue;
            this.burstAt = now + PyroGeometry.WING_WARNING;
            this.driftUntil = now + PyroGeometry.WING_DRIFT;
            this.burst = spot == null;
        }
    }
    private static final Map<UUID, Beat> BEATS = new HashMap<>();

    private Wingbeat() {}

    /** Not while Flame Flight carries you (its jets steer every tick), nor in water. */
    public static boolean canUse(ServerPlayer p) {
        return !PyroFlightService.isFlying(p) && !p.isInWaterOrBubble() && PyroMoves.free(p);
    }

    static boolean cast(ServerPlayer p, int tier) {
        if (PyroFlightService.isFlying(p)) return false;
        ServerLevel level = p.serverLevel();
        long now = now(p);
        boolean blue = PyroService.isBlue(p);
        Vec3 spot = FlightService.ground(level, p.position(), 1, PyroGeometry.WING_GROUND);
        Beat beat = new Beat(p, spot, PyroMoves.damage(p, PyroGeometry.wingDamage(tier)), blue, now);
        BEATS.put(p.getUUID(), beat);
        double lift = PyroGeometry.WING_LIFT * (SkillTreeService.has(p, "pyrokinesis_pillar_of_flame") ? PyroGeometry.WING_PILLAR : 1);
        beat(p, PyroGeometry.WING_PUSH, lift);
        // The wings and the downdraft follow the body; the ring is marked on the ground at once and fills until it bursts.
        Vec3 at = spot != null ? spot : p.position();
        PyroGeometry.show(level, Piece.PYRO_WINGBEAT, at, at.add(PyroGeometry.level(p.getLookAngle(), p.getYRot())),
                spot != null ? PyroGeometry.WING_RADIUS : 0, blue, p);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, .8F, 1.4F);
        level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, .9F, .8F);
        return true;
    }

    /** The second beat, a free press in the air during the drift: false once it is spent, so the key casts anew. */
    static boolean again(ServerPlayer p) {
        Beat beat = BEATS.get(p.getUUID());
        if (beat == null || beat.again || p.onGround() || now(p) > beat.driftUntil || beat.level != p.level()
                || !PyroService.canMaintain(p, beat.level)) return false;
        beat.again = true;
        beat(p, PyroGeometry.WING_AGAIN_PUSH, PyroGeometry.WING_AGAIN_LIFT);
        // The wings alone (no ring): scale 0.
        PyroGeometry.show(beat.level, Piece.PYRO_WINGBEAT, p.position(), p.position().add(PyroGeometry.level(p.getLookAngle(), p.getYRot())),
                0, beat.blue, p);
        beat.level.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ENDER_DRAGON_FLAP, SoundSource.PLAYERS, .7F, 1.6F);
        return true;
    }

    /** One beat: thrown up and along the aim, the drift and the cushion begun again, and the arms flung up with it. */
    private static void beat(ServerPlayer p, double push, double lift) {
        // One push that flies on its own momentum (a flip's impulse), not a dash: the fighting style's dodges stay free.
        Vec3 along = PyroGeometry.level(p.getLookAngle(), p.getYRot()).scale(push);
        StyleMotion.push(p, along.add(0, lift, 0));
        p.resetFallDistance();
        StyleMotion.cushion(p, PyroGeometry.WING_DRIFT + 60);
        p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, PyroGeometry.WING_DRIFT + 10, 0, false, false));
        ArmPosePayload.show(p, ArmPose.FIRE_RISE, (int) PyroMotion.RISE_DOWN);
    }

    static void tick(long now) {
        if (BEATS.isEmpty()) return;
        for (Beat beat : List.copyOf(BEATS.values())) {
            UUID id = beat.owner.getUUID();
            if (BEATS.get(id) != beat) continue;
            if (!beat.burst && now >= beat.burstAt) {
                beat.burst = true;
                if (PyroService.canMaintain(beat.owner, beat.level)) burst(beat);
            }
            if (beat.burst && now > beat.driftUntil) BEATS.remove(id, beat);
        }
    }

    /** The downbeat reaches the ground: everything still in the marked ring is burned and thrown out. */
    private static void burst(Beat beat) {
        ServerPlayer p = beat.owner;
        Vec3 spot = beat.spot;
        if (!beat.level.hasChunkAt(BlockPos.containing(spot))) return;
        double radius = PyroGeometry.WING_RADIUS;
        // What was under them opens: those already dark go together, as one chain.
        List<LivingEntity> dark = new java.util.ArrayList<>();
        for (LivingEntity t : beat.level.getEntitiesOfClass(LivingEntity.class, new AABB(spot, spot).inflate(radius, 2.5, radius),
                t -> t != p && PyroService.hostile(p, t)).stream().limit(24).toList()) {
            Vec3 out = t.position().subtract(spot).multiply(1, 0, 1);
            if (out.lengthSqr() > radius * radius || !PyroService.visibleFrom(beat.level, spot, t)) continue;
            if (Embers.dark(p, t)) dark.add(t); else PyroService.burn(p, t, beat.damage, PyroGeometry.WING_BURN);
            if (!Signatures.boss(t) && t.isAlive()) {
                Vec3 away = out.lengthSqr() < 1e-4 ? PyroGeometry.level(p.getLookAngle(), p.getYRot()) : out.normalize();
                PyroService.push(t, away.scale(.85).add(0, .38, 0));
            }
        }
        Embers.open(p, dark);
        PyroGeometry.show(beat.level, Piece.PYRO_BURST, spot, spot, radius, beat.blue, null);
        beat.level.playSound(null, spot.x, spot.y, spot.z, SoundEvents.WIND_CHARGE_BURST.value(), SoundSource.PLAYERS, 1, .7F);
        CameraShakePayload.sendAround(beat.level, spot, radius * 3, .25F, 7);
    }

    /** Whether a beat's drift is running (tests and the HUD). */
    public static boolean drifting(ServerPlayer p) { return BEATS.containsKey(p.getUUID()); }

    static void forget(ServerPlayer p) { BEATS.remove(p.getUUID()); }

    static void clear() { BEATS.clear(); }

    private static long now(ServerPlayer p) { return p.getServer().overworld().getGameTime(); }
}
