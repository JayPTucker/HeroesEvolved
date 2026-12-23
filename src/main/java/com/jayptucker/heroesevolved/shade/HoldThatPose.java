package com.jayptucker.heroesevolved.shade;

import com.jayptucker.heroesevolved.newpower.Together;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.redshift.Reactions;
import com.jayptucker.heroesevolved.redshift.Road;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.shade.ShadeGeometry.*;
import static com.jayptucker.heroesevolved.shade.ShadeService.*;

/**
 * Hold That Pose (with a Redshift, {@code redshift/Reactions}): late images can't fight, but their shadows can. Underhand
 * on a friend's image, or on a foe beside one, goes hand to hand down the whole road. In the sun each image's shadow
 * swings round, winds up and hits whoever stands beside it from behind. Where there is no sun the image is the light, and
 * it is the foe's own shadow, thrown away from it, that has the hands in it.
 */
public final class HoldThatPose extends Casts.Cast {
    /** Ticks the touch takes from one image to the next, and from there to the blow. */
    public static final int EACH = 6, WINDS = 11;
    /** How near an image the hand has to touch, how near one a foe has to stand, and how many are struck at most. */
    private static final double TOUCH = 2.5, BESIDE = 3;
    private static final int MOST = 5;

    private record Pose(Vec3 at, int when) {}
    private final ServerPlayer runner;
    private final List<Pose> poses = new ArrayList<>();
    private final Set<UUID> struck = new HashSet<>();
    private final double damage;

    private HoldThatPose(ServerPlayer p, Road road, Road.Image first, double damage, @Nullable LivingEntity had) {
        super(p, NewPowers.SHADE);
        runner = road.runner; this.damage = damage;
        if (had != null) struck.add(had.getUUID());
        List<Road.Image> line = new ArrayList<>(road.images);
        line.sort(Comparator.comparingDouble(i -> Math.abs(i.s - first.s)));
        for (int i = 0; i < line.size(); i++) poses.add(new Pose(road.at(line.get(i).s), i * EACH));
    }

    private record Found(Road road, Road.Image image) {}
    private static @Nullable Found near(ServerPlayer p, Vec3 at, double radius, boolean friend) {
        Found best = null;
        double least = radius * radius;
        for (Road road : Reactions.roads(p.serverLevel())) {
            boolean ours = road.runner == p || Allies.allied(p, road.runner);
            if (ours != friend || !friend && !Casts.foe(p, road.runner)) continue;
            for (Road.Image i : road.images) { double d = road.at(i.s).distanceToSqr(at); if (d < least) { least = d; best = new Found(road, i); } }
        }
        return best;
    }
    /** The image looked at: near the line of the look, before anything solid. */
    private static @Nullable Found looked(ServerPlayer p, double range, boolean friend) {
        Vec3 eye = p.getEyePosition(), end = aim(p, range), look = p.getLookAngle();
        double far = end.distanceTo(eye);
        for (double d = 1; d <= far + 1; d += .75) { Found f = near(p, eye.add(look.scale(d)).subtract(0, 1, 0), 1.15, friend); if (f != null) return f; }
        return near(p, aimedGround(p, range), 1.6, friend);
    }

    /** Underhand with nobody to hit but a friend's image to touch; false when there is none in reach. */
    static boolean press(ServerPlayer p) {
        Found f = looked(p, DARK, true);
        if (f == null) return false;
        Vec3 at = f.road.at(f.image.s);
        Shadows.Way way = Shadows.walk(p.level(), Shadows.fall(p).foot(), at, level(p), weight(p), DARK);
        if (!way.got() || way.lit() > stretch(p)) { short_(p, at); return true; }
        Umbra.Away shadow = Umbra.UMBRA.take(p, at);
        double bare = shadow == null && !Umbra.UMBRA.surging(p) ? Umbra.BARE : 1;
        int touch = touch(way.total());
        pose(p, ArmPose.SHADE_REACH, touch + 6);
        show(p, Piece.SHADE_HAND, way.points().getFirst(), way.end(), 1, p, p.getId());
        Casts.start(later(p, touch, () -> { touched(p, at, damage(p, 5) * bare, null); Umbra.UMBRA.done(p, shadow, at); }));
        return true;
    }
    /** The hand has touched {@code at}: if a friend's image stands there, it goes on down their road. */
    static void touched(ServerPlayer p, Vec3 at, double damage, @Nullable LivingEntity had) {
        Found f = near(p, at, TOUCH, true);
        if (f == null || Casts.running(p, HoldThatPose.class) != null) return;
        Casts.start(new HoldThatPose(p, f.road, f.image, damage, had));
        Together.found(p, NewPowers.SHADE, "hold_that_pose");
        Together.found(f.road.runner, NewPowers.REDSHIFT, "hold_that_pose");
    }

    @Override protected boolean loose() { return true; }

    @Override protected boolean tick() {
        // They hold still for it.
        Reactions.hold(runner);
        int last = 0;
        for (int i = 0; i < poses.size(); i++) {
            Pose at = poses.get(i);
            last = at.when;
            if (age != at.when + 1) continue;
            if (i + 1 < poses.size()) show(p, Piece.SHADE_HAND, at.at, poses.get(i + 1).at, .6, null, p.getId());
            sound(p, at.at, SoundEvents.WOOL_STEP, .5F, .5F);
            if (struck.size() < MOST) winds(at);
        }
        return age < last + WINDS + 4;
    }

    private void winds(Pose at) {
        Shadows.Fall fall = Shadows.drop(level, at.at, 1.8, true);
        boolean sun = fall.light().kind() == Shadows.Kind.SUN;
        LivingEntity foe = StyleHits.foes(p, at.at, BESIDE + 1).stream().filter(t -> !struck.contains(t.getUUID()) && t.position().distanceTo(at.at) < BESIDE + t.getBbWidth() * .5)
                // On an image's sunny side its shadow is behind it.
                .filter(t -> !sun || t.position().subtract(at.at).multiply(1, 0, 1).normalize().dot(fall.along()) > -.5)
                .min(Comparator.comparingDouble(t -> t.position().distanceToSqr(at.at))).orElse(null);
        if (foe == null) return;
        struck.add(foe.getUUID());
        show(p, Piece.TG_POSE, at.at, foe.position(), 1, sun ? runner : foe, sun ? runner.getId() * 2 : foe.getId() * 2 + 1);
        Casts.start(later(p, WINDS, () -> {
            if (!foe.isAlive() || foe.level() != level) return;
            Vec3 back = sun ? behind(foe.position(), foe.getYHeadRot(), .8) : foe.position().add(foe.position().subtract(at.at).multiply(1, 0, 1).normalize().scale(.8));
            blow(p, foe, damage, back);
            Casts.move(foe, foe.position().subtract(back).multiply(1, 0, 1).normalize().scale(.3).add(0, .16, 0));
        }));
    }

    // ---- As enemies

    /** An enemy's image looked at from under the ground: its shadow leads down their road to where they stop. Null when there is none in reach. */
    static @Nullable Shadows.Way leads(ServerPlayer p) {
        Found f = looked(p, STEP, false);
        if (f == null) return null;
        Vec3 at = f.road.at(f.image.s);
        Shadows.Way to = Shadows.walk(p.level(), Shadows.fall(p).foot(), at, level(p), weight(p), DARK);
        if (!to.got() || to.lit() > stretch(p)) return null;
        List<Vec3> points = new ArrayList<>(to.points());
        for (double s = f.image.s + 1; s < f.road.length(); s++) points.add(f.road.at(s));
        points.add(f.road.end());
        return new Shadows.Way(points, to.lit(), to.total() + f.road.length() - f.image.s, true);
    }
    /** Whose road that was. */
    static @Nullable ServerPlayer runner(ServerPlayer p) { Found f = looked(p, STEP, false); return f == null ? null : f.road.runner; }

    /** The light is going home, and it takes the images' shadows with it: a Shade lying in one is left with nothing over them. */
    public static void home(Road road) {
        for (ServerPlayer q : road.level.players()) {
            if (!Under.lying(q) || q == road.runner || Allies.allied(road.runner, q)) continue;
            for (Road.Image i : road.images) {
                Vec3 at = road.at(i.s);
                if (at.distanceToSqr(q.position()) > 9 || Shadows.drop(road.level, at, 1.8, true).off(q.position()) > 1.3) continue;
                Under.up(q, at);
                say(q, "shade.heroesevolved.light_went_home");
                break;
            }
        }
    }
}
