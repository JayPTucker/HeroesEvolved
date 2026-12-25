package com.jayptucker.heroesevolved.electro;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.electro.ElectroMoves.Move;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.entity.EntityCarryService;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.electro.ElectroGeometry.*;

/**
 * Ride the Lightning, held: there is no body, only a bolt as thick as one, and it goes where they look for as long as the key
 * is down: along a street, over a ravine, up the face of a cliff. Nothing can touch it, and whoever it goes through is struck
 * and joins the line. Let go, or run out of time or stamina, and it re-forms where it is: most of the pace comes off, what is
 * left carries them on a step or two, and the fall after it costs nothing.
 *
 * <p>The rider's own client steers it ({@code client/LivingBoltClient}: the look and {@link ElectroGeometry#BOLT_SPEED} set
 * their velocity every tick, so the turn is on the same frame as the mouse). The velocity sent from here is the same one.
 */
final class LivingBolt extends ElectroMoves.Busy {
    /** Ticks held against something solid before it gives up, and before the same body can be struck again. */
    private static final int BLOCKED = 4, AGAIN = 12;
    private static final double DRAIN = .5, WIDE = 1.5;

    private final int most;
    private final boolean hid;
    private final Map<UUID, Integer> struck = new HashMap<>();
    private Vec3 was;
    private int blocked;

    LivingBolt(ServerPlayer p) {
        super(p);
        most = boltTicks(ElectroMoves.level(p));
        was = p.position();
        // Mobs lose sight of them, and nothing of the body is left to draw. One they had already is theirs to keep.
        hid = !p.hasEffect(MobEffects.INVISIBILITY);
        if (hid) p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, most + 5, 0, false, false, false));
        ElectroMoves.flag(p, ElectroMoves.RIDING, true);
        ElectroMoves.sound(p, p.position(), ModSounds.ELECTRO_BOLT.get(), 1, .8F);
        ElectroMoves.sound(p, p.position(), SoundEvents.TRIDENT_RIPTIDE_2.value(), .7F, 1.6F);
        ElectroService.flashLight(level, p.position().add(0, 1, 0), 5);
        StyleMotion.push(p, p.getLookAngle().scale(BOLT_SPEED));
    }

    @Override protected boolean tick() {
        Vec3 now = p.position(), way = p.getLookAngle();
        pass(was, now);
        // Standing still with nothing in the way is only their client's word running late, and never ends it.
        blocked = now.distanceToSqr(was) < .09 && !level.noCollision(p, p.getBoundingBox().move(way.scale(.7))) ? blocked + 1 : 0;
        was = now;
        if (!Press.held(p, Move.RIDE.key) || age > most || blocked > BLOCKED || p.isPassenger() || p.isInWater() && !ElectroMoves.has(p, "insulated")
                || !EntityCarryService.canTravelTo(p, now.add(way.scale(BOLT_SPEED))) || !OverexertionService.drain(p, DRAIN)) return false;
        StyleMotion.evade(p, 3);
        StyleMotion.push(p, way.scale(BOLT_SPEED));
        p.resetFallDistance();
        if (age % 4 == 0) ElectroMoves.sound(p, now, ModSounds.ELECTRO_ZAP.get(), .4F, .8F + .5F * age / most);
        if (age % 6 == 0) ElectroService.flashLight(level, now.add(0, 1, 0), 4);
        return true;
    }

    /** Whoever it went through on the way: struck, and on the line. */
    private void pass(Vec3 from, Vec3 to) {
        if (from.distanceToSqr(to) > 36) return;
        Vec3 up = new Vec3(0, p.getBbHeight() * .5, 0), a = from.add(up), b = to.add(up);
        for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, new AABB(a, b).inflate(WIDE + 1), t -> StyleHits.hostile(p, t))) {
            if (struck.getOrDefault(t.getUUID(), -100) > age - AGAIN) continue;
            AABB box = t.getBoundingBox().inflate(WIDE * .5);
            if (!box.contains(a) && !box.contains(b) && box.clip(a, b).isEmpty()) continue;
            struck.put(t.getUUID(), age);
            ElectroService.shock(p, t, ElectroMoves.damage(p, BOLT), true);
            Circuit.link(p, t, 1, false);
            ElectroMoves.show(p, Piece.ELECTRO_PULSE, Casts.centre(t), Casts.centre(t), .8, null);
        }
    }

    /** It re-forms: from the chest out, a limb at a time, still sliding. */
    @Override protected void end() {
        ElectroMoves.flag(p, ElectroMoves.RIDING, false);
        if (hid) p.removeEffect(MobEffects.INVISIBILITY);
        if (!p.isAlive()) return;
        Vec3 way = p.getLookAngle();
        // Fast enough to clear the lip of whatever they were climbing, slow enough to land on it.
        StyleMotion.push(p, new Vec3(way.x * .42, Math.clamp(way.y * .7, -.3, .42), way.z * .42));
        StyleMotion.evade(p, REFORMED);
        StyleMotion.cushion(p, 140);
        p.resetFallDistance();
        ElectroMoves.pose(p, ArmPose.ELECTRO_REFORM, 22);
        ElectroMoves.show(p, Piece.ELECTRO_REFORM, p.position(), p.position().subtract(way.scale(4)), 1, p);
        ElectroMoves.sound(p, p.position(), ModSounds.ELECTRO_BOLT.get(), .9F, 1.15F);
        ElectroMoves.sound(p, p.position(), SoundEvents.LIGHTNING_BOLT_IMPACT, .5F, 1.5F);
        ElectroService.flashLight(level, p.position().add(0, 1, 0), 5);
    }
}
