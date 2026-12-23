package com.jayptucker.heroesevolved.worldwalking;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Comparator;
import java.util.List;

import static com.jayptucker.heroesevolved.worldwalking.Shards.SHARDS;
import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.*;
import static com.jayptucker.heroesevolved.worldwalking.WorldwalkingService.*;

/**
 * Step Aside: the bearer breaks into shards as the key goes down, so a blow passes between them, and comes back together
 * somewhere else as it comes up: a step off, out of a seam they look at, behind a foe, through a gap only a shard fits.
 * Held, they don't come back together here at all: they walk in the old land ({@link Walk}).
 */
public final class StepAside {
    private StepAside() {}

    static boolean press(ServerPlayer p, Press how) {
        if (Casts.running(p, Scatter.class) != null) return false;
        WorldwalkingNodes.slip(p);
        Casts.start(new Scatter(p, how));
        return true;
    }

    /** In pieces: from the press until the body is back together. */
    static final class Scatter extends Casts.Cast {
        private final Press how;
        private final Vec3 from = p.position();
        private final List<ServerPlayer> with = WorldwalkingNodes.hand(p);
        private int formed;
        private boolean walked;

        Scatter(ServerPlayer p, Press how) {
            super(p, NewPowers.WORLDWALKING);
            this.how = how;
            pose(p, ArmPose.WW_STEP, 12);
            flag(p, PIECES, true);
            // Longer if it is taken toward the blow.
            StyleMotion.evade(p, WorldwalkingNodes.into(p) ? 16 : 9);
            show(p, Piece.WW_SCATTER, from, from, 1, p, 0);
            sound(p, from, SoundEvents.GLASS_BREAK, .55F, 1.7F);
            sound(p, from, SoundEvents.AMETHYST_CLUSTER_BREAK, .7F, 1.5F);
            Press.dodge(p, null);
        }

        @Override protected boolean tick() {
            if (formed > 0) return age < formed;
            if (age < 2) return true;
            if (Press.held(p, Move.STEP.key)) {
                if (age < Press.HOLD) return true;
                if (Walk.start(p, with)) { walked = true; return false; }
                if (age < Press.HOLD + 2) return true;
            }
            Vec3 to = where();
            form(p, from, to, how);
            for (ServerPlayer friend : with) form(friend, friend.position(), stand(friend, to.add(StyleHits.right(StyleHits.level(p)).scale(1.1)), StyleHits.level(p), to), how);
            formed = age + 4;
            return true;
        }

        private Vec3 where() {
            Vec3 look = p.getLookAngle(), level = StyleHits.level(p);
            if (how != Press.SPRINT && how != Press.SNEAK) {
                Seams.Seam seam = Seams.looked(p, STEP_SEAM, null);
                Vec3 out = seam == null ? null : stand(p, seam.at(), look);
                if (out != null) { show(p, Piece.WW_PASS, seam.at(), seam.at().add(seam.along), seam.length, null, 1); counted(p); return out; }
            }
            return switch (how) {
                case AIR -> { p.addEffect(new net.minecraft.world.effect.MobEffectInstance(MobEffects.SLOW_FALLING, 40, 0, false, false, true)); yield step(p, new Vec3(0, STEP, 0).add(moving(p).scale(1.2))); }
                case SPRINT -> stream(p, level);
                case SNEAK -> {
                    LivingEntity foe = StyleHits.aimed(p, BEHIND, .8);
                    Vec3 behind = foe == null ? null : behind(p, foe);
                    yield behind != null ? behind : step(p, level.scale(-STEP));
                }
                default -> step(p, moving(p).scale(STEP));
            };
        }
        @Override protected void end() { flag(p, PIECES, false); if (walked) return; }
    }

    /** As far {@code way} as is open, over any gap, but not to be left over the void ({@link Footing}). */
    static Vec3 step(ServerPlayer p, Vec3 way) { return Footing.along(p, p.position(), SpeedService.swept(p, way, at -> true, true)); }

    /** The way the keys are pushing the body, or ahead if none is. */
    private static Vec3 moving(ServerPlayer p) {
        Vec3 level = StyleHits.level(p), side = StyleHits.right(level), way = level.scale(p.zza).add(side.scale(-p.xxa));
        if (way.lengthSqr() > .01) return way.normalize();
        Vec3 v = p.position().subtract(p.xo, p.yo, p.zo).multiply(1, 0, 1);
        return v.lengthSqr() > .003 ? v.normalize() : level;
    }

    private static void form(ServerPlayer p, Vec3 from, @Nullable Vec3 to, Press how) {
        if (to == null) to = from;
        show(p, Piece.WW_SCATTER, from, to, 1, p, 5);
        StyleHits.blink(p, to);
        Vec3 way = to.subtract(from);
        if (how != Press.AIR && way.lengthSqr() > .5) StyleMotion.push(p, way.multiply(1, 0, 1).normalize().scale(.16).add(0, p.onGround() ? 0 : .05, 0));
        WorldwalkingNodes.splinters(p, from, to);
        sound(p, to, SoundEvents.AMETHYST_CLUSTER_PLACE, .9F, 1.4F);
    }

    /** Behind {@code foe}, facing it; null if there is no room. */
    static @Nullable Vec3 behind(ServerPlayer p, LivingEntity foe) {
        Vec3 back = Vec3.directionFromRotation(0, foe.getYRot()).scale(-(foe.getBbWidth() * .5 + 1));
        for (Vec3 off : new Vec3[]{back, back.scale(1.6), new Vec3(-back.z, 0, back.x), new Vec3(back.z, 0, -back.x)}) {
            Vec3 at = foe.position().add(off);
            for (double up : new double[]{0, .5, 1}) if (Footing.good(p, at.add(0, up, 0))) {
                Vec3 to = Casts.centre(foe).subtract(at.add(0, p.getEyeHeight(), 0));
                p.setYRot((float) Math.toDegrees(Math.atan2(-to.x, to.z)));
                return at.add(0, up, 0);
            }
        }
        return null;
    }

    static @Nullable Vec3 stand(ServerPlayer p, Vec3 at, Vec3 way) { return stand(p, at, way, null); }
    /** A good place for a body coming out at {@code at}, going {@code way}: past the seam if it can, else this side of it. */
    static @Nullable Vec3 stand(ServerPlayer p, Vec3 at, Vec3 way, @Nullable Vec3 or) {
        Vec3 level = way.multiply(1, 0, 1);
        level = level.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : level.normalize();
        for (double along : new double[]{.4, 0, -.7, -1.2, 1}) for (double down : new double[]{.9, 1.4, .4, 1.9, 0, -.5}) {
            Vec3 feet = at.add(level.scale(along)).add(0, -down, 0);
            if (Footing.good(p, feet)) return feet;
        }
        return or;
    }

    /** Sprinting: a stream of shards goes where a body can't, through any gap, and re-forms at the farthest place there is room. */
    private static Vec3 stream(ServerPlayer p, Vec3 way) {
        ServerLevel level = p.serverLevel();
        Vec3 from = p.position(), best = from;
        double feet = from.y;
        for (double d = .25; d <= STREAM; d += .25) {
            Vec3 at = new Vec3(from.x + way.x * d, feet, from.z + way.z * d);
            boolean gap = false;
            for (double h : new double[]{.15, .5, .9, 1.3, 1.65}) {
                AABB shard = AABB.ofSize(at.add(0, h, 0), .1, .1, .1);
                if (level.noBlockCollision(p, shard)) { gap = true; break; }
                // Off to a side as well: an arrow slit isn't always dead ahead.
                Vec3 side = new Vec3(-way.z, 0, way.x).scale(.32);
                if (level.noBlockCollision(p, shard.move(side)) || level.noBlockCollision(p, shard.move(side.scale(-1)))) { gap = true; break; }
            }
            if (!gap) break;
            for (double up : new double[]{0, .5, 1}) if (SpeedService.safe(p, at.add(0, up, 0))) { best = at.add(0, up, 0); feet = best.y; break; }
        }
        return Footing.along(p, from, best);
    }

    /** The pieces left behind go through whoever struck at them, and on to the bearer. */
    static void pieces(ServerPlayer p, LivingEntity foe, double damage) {
        show(p, Piece.WW_LEFT, Casts.centre(foe), p.position().add(0, 1.1, 0), 1, p, 7);
        Casts.start(later(p, 3, () -> { if (foe.isAlive()) { strike(p, foe, damage(p, damage), p.getEyePosition()); SHARDS.mend(p); } }));
    }
}
