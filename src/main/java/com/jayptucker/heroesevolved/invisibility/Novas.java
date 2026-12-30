package com.jayptucker.heroesevolved.invisibility;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.PanePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import static com.jayptucker.heroesevolved.invisibility.ForceMoves.*;

/** Force Nova: all of it at once. The more there is standing, and the less of it they've found, the worse it is. */
final class Novas {
    private static final int FLOATS = 200, ROUND = 100;
    private static final double PIECE = 10;
    private Novas() {}

    static boolean again(ServerPlayer p) { return Casts.stop(p, Floating.class); }
    static boolean press(ServerPlayer p, Press how) {
        return switch (how) {
            case AIR -> { Casts.start(new Floating(p)); yield true; }
            case SPRINT -> round(p);
            case SNEAK -> clear(p);
            case DODGE -> face(p);
            default -> { Casts.start(new Gather(p)); yield true; }
        };
    }
    /** Let go early and it all goes off; keep hold, and they come up one after another. */
    private static final class Gather extends Hands {
        final Vec3 at = spot(p, 20);
        final int ring = p.getRandom().nextInt(1 << 20);
        int up;
        Gather(ServerPlayer p) { super(p); pose(p, ArmPose.FORCE_GATHER, 14); sound(p, p.position(), SoundEvents.BEACON_POWER_SELECT, .7F, .7F); }
        @Override protected boolean tick() {
            if (up == 0 && !held(Move.NOVA)) { off(p); return false; }
            if (age < Press.HOLD) return true;
            if (at == null) { off(p); return false; }
            if ((age - Press.HOLD) % ForceGeometry.CAGE_EVERY != 0) return true;
            if (up == 0) pose(p, ArmPose.FORCE_WEAVE, ForceGeometry.CAGE_PANES * ForceGeometry.CAGE_EVERY + 6);
            double g = up * Math.PI * 2 / ForceGeometry.CAGE_PANES + Math.toRadians(p.getYRot());
            Vec3 out = new Vec3(Math.cos(g), 0, Math.sin(g));
            Pane pane = new Pane(p, Pane.Kind.CAGE, at.add(out.scale(ForceGeometry.CAGE)).add(0, 1.6, 0), out, ForceGeometry.CAGE * 1.2, 3.2, most(p), ForceGeometry.CAGE_TICKS);
            pane.ring = ring;
            Panes.put(pane);
            sound(p, pane.at, SoundEvents.AMETHYST_BLOCK_PLACE, 1, 1 + up * .1F);
            return ++up < ForceGeometry.CAGE_PANES;
        }
    }

    // ---- Everything goes
    static void off(ServerPlayer p) {
        pose(p, ArmPose.FORCE_GOES, 18);
        InvisibilityService.gives(p);
        if (!has(p, InvisibilitySkills.IMPLOSION)) { after(p, 5, () -> goes(p)); return; }
        // First it pulls them all in, and onto the panes.
        show(p, Piece.FORCE_PULL, p.position().add(0, 1, 0), p.position(), ForceGeometry.PULL, null);
        sound(p, p.position(), SoundEvents.BEACON_DEACTIVATE, 1.4F, .6F);
        Casts.start(new Out(p) {
            final Vec3 mid = p.position().add(0, .9, 0);
            @Override protected boolean tick() {
                for (LivingEntity t : foes(p, mid, ForceGeometry.PULL)) {
                    if (Casts.boss(t)) continue;
                    Vec3 to = Panes.theirs(p).stream().filter(q -> q.kind.upright()).map(Pane::at).filter(q -> q.distanceTo(mid) < ForceGeometry.PULL).min(Comparator.comparingDouble(q -> q.distanceToSqr(middle(t)))).orElse(mid);
                    Vec3 pull = to.subtract(middle(t));
                    if (pull.length() > 1.8) StyleHits.shove(t, pull.normalize().scale(.6).add(0, .05, 0));
                }
                if (age < ForceGeometry.PULL_TICKS) return true;
                goes(p);
                return false;
            }
        });
    }
    private record Goes(Vec3 at, double k, double radius) {}
    static void goes(ServerPlayer p) {
        List<Goes> all = new ArrayList<>();
        for (Pane q : Panes.theirs(p)) {
            if (q.kind == Pane.Kind.UMBRELLA) continue;
            all.add(new Goes(q.kind == Pane.Kind.BRIDGE ? q.at.lerp(q.end, .5) : q.at(), q.clear() ? 1.5 : 1, ForceGeometry.BURST));
            Panes.end(q, PanePayload.BURST);
        }
        for (Vec3 at : ForceFieldService.burstAll(p)) all.add(new Goes(at, 1.5, ForceGeometry.BURST));
        if (all.isEmpty()) all.add(new Goes(p.position().add(0, 1, 0), Panes.shining(p) ? 1 : 1.5, ForceGeometry.ALONE));
        Map<LivingEntity, Integer> times = new LinkedHashMap<>();
        double base = ForceGeometry.nova(tier(p));
        for (Goes g : all) {
            show(p, Piece.FORCE_GOES, g.at, g.at.add(0, 1, 0), g.radius, null);
            for (LivingEntity t : foes(p, g.at, g.radius)) {
                if (!StyleHits.exposed(p, g.at, middle(t))) continue;
                // One they've had already is worth half, and half that again.
                int n = times.merge(t, 1, Integer::sum);
                if (n > 3) continue;
                ForceFieldService.hurt(p, t, (float) (base * g.k * Math.pow(.5, n - 1) * (1 - .35 * middle(t).distanceTo(g.at) / g.radius)));
                if (!Casts.boss(t)) StyleHits.away(t, g.at, forward(p), 1.1, .4);
            }
            if (has(p, InvisibilitySkills.SHRAPNEL)) shrapnel(p, g.at, times.keySet());
        }
        for (Goes g : all) sound(p, g.at, SoundEvents.GLASS_BREAK, 1.4F, .6F);
        sound(p, p.position(), SoundEvents.WIND_CHARGE_BURST.value(), 2, .5F);
        CameraShakePayload.sendAround(p.serverLevel(), all.getFirst().at, 28, .7F, 10);
        if (times.keySet().size() >= 1) Panes.nowhere(p, false);
    }
    /** Five pieces off each, and each of them finds somebody else. */
    private static void shrapnel(ServerPlayer p, Vec3 at, Set<LivingEntity> had) {
        foes(p, at, PIECE).stream().filter(t -> !had.contains(t) && StyleHits.exposed(p, at, middle(t))).sorted(Comparator.comparingDouble(t -> t.distanceToSqr(at))).limit(5).forEach(t -> {
            show(p, Piece.FORCE_SPLINTER, at, middle(t), 1, null);
            after(p, 3, () -> { if (t.isAlive()) ForceFieldService.hurt(p, t, 3 + tier(p)); });
        });
    }

    // ---- The other ways
    /** It opens over them like a parachute. */
    static final class Floating extends Out {
        Floating(ServerPlayer p) { super(p); pose(p, ArmPose.FORCE_PARASOL, 20); show(p, Piece.FORCE_CHUTE, p.position(), p.position(), 1, p); sound(p, p.position(), SoundEvents.PHANTOM_FLAP, 1, .8F); Vec3 v = p.getDeltaMovement(); StyleMotion.push(p, new Vec3(v.x, Math.max(v.y, .35), v.z)); }
        @Override protected boolean tick() {
            p.resetFallDistance();
            if (p.onGround() && age > 4 || p.isInWater() || age > FLOATS || p.isShiftKeyDown() && age > 10) return false;
            if (age % 10 == 0) { pose(p, ArmPose.FORCE_PARASOL, 14); show(p, Piece.FORCE_CHUTE, p.position(), p.position(), 1, p); }
            Vec3 v = p.getDeltaMovement(), l = p.getLookAngle();
            // Down slowly, and wherever they lean.
            if (v.y < -.14) StyleMotion.push(p, new Vec3(v.x * .9 + l.x * .045, -.14, v.z * .9 + l.z * .045));
            return true;
        }
        @Override protected void end() { StyleMotion.cushion(p, 30); show(p, Piece.FORCE_SMACK, p.position().add(0, 2.4, 0), p.position().add(0, 3.4, 0), 1, null); }
    }
    /** It goes with them, all the way round. */
    private static boolean round(ServerPlayer p) {
        ForceFieldService.shelter(p, p, ROUND);
        pose(p, ArmPose.FORCE_ROUND, 18);
        show(p, Piece.FORCE_ORBIT, p.position(), p.position(), ROUND / 20.0, p);
        InvisibilityService.gives(p);
        Casts.start(new Out(p) {
            final Map<UUID, Integer> last = new HashMap<>();
            @Override protected boolean tick() {
                if (!ForceFieldService.sheltered(p)) return false;
                for (LivingEntity t : foes(p, p.position().add(0, 1, 0), 2.6)) {
                    if (age - last.getOrDefault(t.getUUID(), -100) < 20) continue;
                    double k = last.isEmpty() ? Panes.nowhere(p, !Panes.shining(p)) : 1;
                    last.put(t.getUUID(), age);
                    ForceFieldService.hurt(p, t, (float) ((4 + tier(p)) * k));
                    if (!Casts.boss(t)) StyleHits.away(t, p.position(), forward(p), 1, .3);
                    show(p, Piece.FORCE_SMACK, middle(t).lerp(p.position().add(0, 1, 0), .3), middle(t), .7, null);
                }
                return age < ROUND;
            }
            @Override protected void end() { ForceFieldService.popShelter(p); }
        });
        return true;
    }
    /** Good as new, the lot of them. */
    private static boolean clear(ServerPlayer p) {
        for (Pane q : Panes.theirs(p)) { q.found.forget(); q.until = Math.max(q.until, Reserve.now(p) + 60); }
        ForceFieldService.forgetFound(p);
        InvisibilityService.forgetFound(p);
        pose(p, ArmPose.FORCE_CLEAR, 18);
        ForceFieldService.show(p, Piece.FORCE_PULL, p.position().add(0, 1, 0), p.position(), 6, p, true);
        sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1, .6F);
        return true;
    }
    /** Only the one they touched. In their face. */
    private static boolean face(ServerPlayer p) {
        LivingEntity t = attacker(p, 6);
        if (t == null) return refuse(p, "invisibility.heroesevolved.nobody");
        Pane near = Panes.theirs(p).stream().filter(q -> q.kind.upright() && q.at().distanceTo(middle(t)) < 5).min(Comparator.comparingDouble(q -> q.at().distanceToSqr(middle(t)))).orElse(null);
        Vec3 way = middle(t).subtract(p.getEyePosition()).normalize(), at = middle(t).add(0, t.getBbHeight() * .25, 0).subtract(way.scale(.6));
        double k = Panes.nowhere(p, near == null ? !Panes.shining(p) : near.clear());
        if (near != null) Panes.end(near, PanePayload.BURST);
        pose(p, ArmPose.FORCE_GOES, 14);
        InvisibilityService.gives(p);
        ForceFieldService.hurt(p, t, (float) ((ForceGeometry.nova(tier(p)) + 3) * k));
        if (!Casts.boss(t)) ForceFieldService.throwAway(t, way.multiply(1, 0, 1).normalize().scale(1.5).add(0, .5, 0));
        t.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 30, 0, false, false));
        show(p, Piece.FORCE_GOES, at, at.add(way), 2, null);
        sound(p, at, SoundEvents.GLASS_BREAK, 1.6F, .8F);
        return true;
    }
}
