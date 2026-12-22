package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.worldwalking.Shards.SHARDS;
import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.*;
import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingService.*;

/**
 * Drawing Cut: the blade is drawn, cuts, and leaves one of its pieces in the air to hold the cut open. The slash is on the
 * key press; the shard is only spent as the seam opens, so holding on throws it where you look instead.
 */
public final class DrawingCut {
    public static final double DAMAGE = 5;

    private DrawingCut() {}

    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case AIR -> { return under(p); }
            case SPRINT -> { Casts.stop(p, Dash.class); Casts.start(new Dash(p)); }
            case SNEAK -> { return pit(p); }
            default -> {
                LivingEntity foe = how == Press.DODGE ? Press.evaded(p) : null;
                if (foe != null) StepAside.pieces(p, foe, 3);
                if (has(p, "one_cut") && how == Press.TAP) { if (Casts.running(p, OneCut.class) == null) Casts.start(new OneCut(p)); return true; }
                Casts.stop(p, Cut.class);
                Casts.start(new Cut(p));
            }
        }
        return true;
    }

    /** The blade passes: everyone in reach before the bearer, and what Clean Cut lets it split. */
    static void slash(ServerPlayer p, int style, double damage, double reach) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        boolean edge = WorldwalkingNodes.sharp(p);
        for (LivingEntity t : StyleHits.foes(p, eye.add(look.scale(reach * .5)), reach * .72)) {
            Vec3 to = Casts.centre(t).subtract(eye);
            if (to.length() > 1.4 && to.normalize().dot(look) < .35 || !StyleHits.exposed(p, eye, Casts.centre(t))) continue;
            if (edge) critical(p, t);
            strike(p, t, damage(p, damage) * (edge ? 1.5 : 1), eye);
        }
        WorldwalkingNodes.split(p, eye.add(look.scale(1.4)), reach * .8);
    }
    static void critical(ServerPlayer p, LivingEntity t) {
        p.crit(t);
        sound(p, t.position(), SoundEvents.PLAYER_ATTACK_CRIT, 1, 1.1F);
    }
    static ArmPose cut(int style) { return switch (style) { case 0 -> ArmPose.WW_CUT_UP; case 1 -> ArmPose.WW_CUT_DOWN; default -> ArmPose.WW_CUT_ACROSS; }; }

    /** Sends a shard to hold a cut open; {@code false} if there was none to send. */
    static boolean open(ServerPlayer p, Vec3 at, Vec3 along, double length, double widest, boolean flat) {
        int shard = SHARDS.send(p);
        if (shard == Shards.BROKE) return false;
        int life = SEAM_TICKS;
        if (flat) Seams.lay(p, at, along, length, widest, shard, life); else Seams.open(p, at, along, length, widest, false, shard, life);
        sound(p, at, SoundEvents.AMETHYST_CLUSTER_BREAK, .9F, .8F);
        sound(p, at, SoundEvents.TRIDENT_RETURN, .5F, 1.6F);
        return true;
    }

    /** Where a cut made before you hangs: clear of a wall you are facing. */
    static Vec3 before(ServerPlayer p, double reach) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle(), hit = StyleHits.reach(p, eye, look, reach + .3);
        double d = Math.max(.7, Math.min(reach, hit.distanceTo(eye) - .3));
        return eye.add(look.scale(d)).add(0, -.12, 0);
    }

    /** Where there is room for another seam near {@code at}: cuts made one after another on the same spot fan out instead of lying over each other. */
    static Vec3 apart(ServerPlayer p, Vec3 at) {
        Vec3 look = StyleHits.level(p), side = StyleHits.right(look);
        for (double[] o : new double[][]{{0, 0, 0}, {1.3, 0, .1}, {-1.3, 0, .1}, {.7, .1, 1.5}, {-.7, .1, 1.5}, {2.3, 0, .9}, {-2.3, 0, .9}}) {
            Vec3 there = at.add(side.scale(o[0])).add(0, o[1], 0).add(look.scale(o[2]));
            if (Seams.of(p).stream().anyMatch(s -> !s.flat && s.at().distanceToSqr(there) < 1.2 * 1.2)) continue;
            if (o[0] == 0 && o[2] == 0 || StyleHits.exposed(p, p.getEyePosition(), there)) return there;
        }
        return at;
    }

    /** Tap: the slash and its seam. Still held as the seam would open, the shard flies on to where you look. */
    static final class Cut extends Casts.Cast {
        private final int style = nextCut(p);
        private final double slant = slanted(p, SLANTS[style]);
        private Vec3 at, along, to;
        private int flies;
        private double damage = DAMAGE;

        Cut(ServerPlayer p) {
            super(p, NewPowers.WORLDWALKING);
            draw(p);
            pose(p, cut(style), 13);
            along = slant(p.getLookAngle(), slant); at = apart(p, before(p, CUT_STANDS));
            boolean ready = WorldwalkingNodes.iaido(p);
            show(p, Piece.WW_CUT, p.getEyePosition(), p.getEyePosition().add(p.getLookAngle()), ready ? CUT_REACH * 2 : CUT_REACH, p, style);
            sound(p, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, .8F, 1.35F + .12F * style);
            sound(p, p.position(), SoundEvents.TRIDENT_THROW.value(), .4F, 1.8F);
            if (ready) { p.crit(p); slash(p, style, damage * 1.5, CUT_REACH * 2); damage = 0; sound(p, p.position(), SoundEvents.TRIDENT_THUNDER.value(), .25F, 2); }
        }
        @Override protected boolean loose() { return flies > 0; }
        @Override protected boolean tick() {
            if (age == CUT_AT && damage > 0) slash(p, style, damage, CUT_REACH);
            if (flies > 0) return fly();
            if (age < CUT_OPENS) { if (age == 2) show(p, Piece.WW_PLAN, at, at.add(along), CUT_LENGTH, null, CUT_OPENS); return true; }
            if (Press.held(p, Move.CUT.key) && age < Press.HOLD) return true;
            if (Press.held(p, Move.CUT.key)) {
                // Thrown: the same shard flies on.
                int shard = SHARDS.home(p) > 0 || SHARDS.surging(p) ? 0 : 1;
                Vec3 from = hand(p, true);
                to = aim(p, THROW_REACH);
                Vec3 look = p.getLookAngle();
                double d = to.distanceTo(p.getEyePosition());
                to = p.getEyePosition().add(look.scale(Math.max(1.2, d - .55)));
                // The first foe in the way is where it lands.
                LivingEntity foe = StyleHits.aimed(p, Math.min(THROW_REACH, d + 1), .9);
                if (foe != null) to = Casts.centre(foe).subtract(look.scale(foe.getBbWidth() * .5));
                along = slant(look, slant);
                flies = age + Math.max(3, (int) Math.ceil(from.distanceTo(to) / THROW_SPEED));
                pose(p, ArmPose.WW_THROW, 12);
                show(p, Piece.WW_THROW, from, to, 1, null, flies - age);
                sound(p, from, SoundEvents.TRIDENT_THROW.value(), .9F, 1.5F);
                return shard >= 0;
            }
            leave(p, at, along, CUT_LENGTH);
            return false;
        }
        private boolean fly() {
            if (age < flies) return true;
            Vec3 way = to.subtract(p.getEyePosition()).normalize();
            LivingEntity foe = StyleHits.foes(p, to, 1.6).stream().findFirst().orElse(null);
            if (foe != null) strike(p, foe, damage(p, DAMAGE * .8), to.subtract(way));
            leave(p, to, along, THROWN_LENGTH);
            return false;
        }
    }

    /** One seam, or with Thousand Cuts three small ones for the same shard. */
    static void leave(ServerPlayer p, Vec3 at, Vec3 along, double length) {
        if (!has(p, "thousand_cuts")) { open(p, at, along, length, HAND_WIDE, false); return; }
        int shard = SHARDS.send(p);
        if (shard == Shards.BROKE) return;
        Vec3 look = p.getLookAngle(), side = StyleHits.right(StyleHits.level(p));
        for (int i = -1; i <= 1; i++) Seams.open(p, at.add(side.scale(i * 1.15)).add(look.scale(.25 * Math.abs(i))).add(0, i * .12, 0), slant(look, 60 * i + 8), length * .72, HAND_WIDE * .8, false, i == 0 ? shard : -1, SEAM_TICKS);
        sound(p, at, SoundEvents.AMETHYST_CLUSTER_BREAK, 1, 1);
    }

    /** In the air: a cut under your feet, and out of the one you look at with all your speed. With no other, one is cut there first. */
    private static boolean under(ServerPlayer p) {
        Seams.Seam out = Seams.exit(p, null);
        Vec3 look = p.getLookAngle(), level = StyleHits.level(p);
        draw(p);
        pose(p, ArmPose.WW_CUT_UNDER, 12);
        show(p, Piece.WW_CUT, p.getEyePosition(), p.getEyePosition().add(0, -1, 0).add(level.scale(.3)), CUT_REACH * .8, p, 2);
        sound(p, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, .8F, 1.2F);
        for (LivingEntity t : StyleHits.foes(p, p.position().add(0, -1, 0), 2.6)) strike(p, t, damage(p, DAMAGE), p.position());
        if (out == null) {
            Vec3 there = p.getEyePosition().add(look.scale(Math.max(1.5, aim(p, 16).distanceTo(p.getEyePosition()) - .9)));
            int shard = SHARDS.send(p);
            if (shard == Shards.BROKE) return true;
            show(p, Piece.WW_THROW, hand(p, true), there, 1, null, 3);
            out = Seams.open(p, there, upright(p), THROWN_LENGTH, HAND_WIDE, false, shard, SEAM_TICKS);
        }
        Vec3 speed = p.getDeltaMovement();
        double v = Math.clamp(Math.max(speed.length(), p.fallDistance * .12), .55, 2.4);
        int shard = SHARDS.send(p);
        if (shard == Shards.BROKE) return true;
        Seams.Seam in = Seams.lay(p, p.position().add(0, -.6, 0), level, FLAT_LENGTH * .8, FLAT_WIDTH * .8, shard, SEAM_TICKS / 2), to = out;
        Casts.start(later(p, 3, () -> {
            Vec3 body = StepAside.stand(p, to.at(), look);
            if (body == null) return;
            StyleHits.blink(p, body);
            Casts.launch(p, look.scale(v));
            passed(in, to);
            StyleMotion.evade(p, 6);
        }));
        return true;
    }

    /** Sneaking: a seam flat on the ground. Whoever steps on it falls into the old land's sky. */
    private static boolean pit(ServerPlayer p) {
        Vec3 aimed = aim(p, 7), on = StyleOps.ground(p.serverLevel(), aimed.add(0, .4, 0));
        draw(p);
        pose(p, ArmPose.WW_CUT_LOW, 14);
        Vec3 level = StyleHits.level(p), at = on.y > p.getY() + 3 || on.y < p.getY() - 6 ? StyleOps.ground(p.serverLevel(), p.position().add(level.scale(2.2)).add(0, .4, 0)) : on;
        show(p, Piece.WW_CUT, p.position().add(0, .9, 0), p.position().add(0, .55, 0).add(level), CUT_REACH, p, 2);
        show(p, Piece.WW_PLAN, at.add(0, .06, 0), at.add(0, .06, 0).add(StyleHits.right(level)), FLAT_LENGTH, null, CUT_OPENS + 1);
        sound(p, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, .8F, 1.1F);
        Casts.start(later(p, CUT_OPENS, () -> open(p, at, StyleHits.right(level), FLAT_LENGTH, FLAT_WIDTH, true)));
        return true;
    }

    /** Sprinting: a dash through a line of foes, one long seam left behind it. */
    private static final class Dash extends Casts.Cast {
        private final Vec3 from = p.position(), way = StyleHits.level(p);
        private final Set<UUID> struck = new HashSet<>();
        private Vec3 was = from;
        Dash(ServerPlayer p) {
            super(p, NewPowers.WORLDWALKING);
            draw(p);
            pose(p, ArmPose.WW_DASH, 14);
            StyleMotion.dash(p, way.scale(DASH / DASH_TICKS), 0, DASH_TICKS, DASH_TICKS + 2, false, false);
            StyleMotion.evade(p, DASH_TICKS);
            sound(p, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1, .9F);
            sound(p, p.position(), SoundEvents.TRIDENT_RIPTIDE_1.value(), .5F, 1.6F);
        }
        @Override protected boolean tick() {
            Vec3 now = p.position();
            AABB path = new AABB(was, now.add(0, 1.8, 0)).inflate(1.1, .2, 1.1);
            for (LivingEntity t : StyleHits.foes(p, was.lerp(now, .5).add(0, 1, 0), was.distanceTo(now) * .5 + 2.2))
                if (t.getBoundingBox().intersects(path) && struck.add(t.getUUID())) strike(p, t, damage(p, DAMAGE * 1.2), was.add(0, 1, 0));
            was = now;
            if (age < DASH_TICKS + 1) return true;
            Vec3 line = now.subtract(from).multiply(1, 0, 1);
            double length = Math.clamp(line.length() * .95, 1.6, DASH);
            Vec3 dir = line.lengthSqr() < .5 ? way : line.normalize();
            // Behind you, along the way you came, a little off the ground so its rim clears a step.
            open(p, from.lerp(now, .46).add(0, 1.05, 0), dir.add(0, .06, 0).normalize(), length, HAND_WIDE, false);
            return false;
        }
    }

    /** One Cut: a slow draw, then everything along twenty blocks is cut at once, through armour, and one seam lies the whole way. */
    private static final class OneCut extends Casts.Cast {
        OneCut(ServerPlayer p) {
            super(p, NewPowers.WORLDWALKING);
            draw(p); flag(p, LOADED, true);
            pose(p, ArmPose.WW_ONE_CUT, ONE_CUT_AT + 16);
            sound(p, p.position(), SoundEvents.BEACON_POWER_SELECT, .6F, 1.9F);
        }
        @Override protected boolean tick() {
            Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
            if (age < ONE_CUT_AT) { if (age % 3 == 1) show(p, Piece.WW_PLAN, eye.add(look.scale(ONE_CUT_REACH / 2)).add(0, -.35, 0), eye.add(look.scale(ONE_CUT_REACH / 2 + 1)).add(0, -.35, 0), ONE_CUT_REACH, null, 4); return true; }
            Vec3 end = aim(p, ONE_CUT_REACH);
            double length = Math.max(2, end.distanceTo(eye) - .4);
            show(p, Piece.WW_ONE_CUT, eye.add(look.scale(.6)).add(0, -.3, 0), end, 1, p);
            for (LivingEntity t : StyleHits.foes(p, eye.add(look.scale(length / 2)), length / 2 + 1.5)) {
                Vec3 to = Casts.centre(t).subtract(eye);
                double along = to.dot(look);
                if (along < 0 || along > length + 1 || to.subtract(look.scale(along)).length() > 1 + t.getBbWidth() * .5) continue;
                // Through armour: a blade that is time isn't stopped by steel.
                StyleHits.hurt(t, com.jayptucker.heroesevolved.ability.PowerDamage.of(p), (float) damage(p, DAMAGE * 2.2));
                answer(p, Casts.centre(t), look.scale(-1), Math.clamp(t.getBbWidth(), .6, 1.8));
            }
            sound(p, p.position(), SoundEvents.TRIDENT_THUNDER.value(), .35F, 1.9F);
            sound(p, p.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.2F, .7F);
            shake(p, p.position(), 18, .3F, 6);
            open(p, eye.add(look.scale(length / 2 + .8)).add(0, -.3, 0), look, length, HAND_WIDE, false);
            return false;
        }
        @Override protected void end() { flag(p, LOADED, false); }
    }
}
