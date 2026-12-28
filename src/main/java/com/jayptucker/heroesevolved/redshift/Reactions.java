package com.jayptucker.heroesevolved.redshift;

import net.minecraft.server.level.ServerLevel;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.newpower.Together;
import com.jayptucker.heroesevolved.team.Allies;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.redshift.RedshiftGeometry.*;
import static com.jayptucker.heroesevolved.redshift.RedshiftService.*;

/**
 * What other powers do with a Redshift's speed. Each of them asks here from its own code ({@code aurora/AuroraNodes.Rail},
 * {@code sunborn/Light}, {@code worldwalking/Seams}); nothing here looks for them.
 */
public final class Reactions {
    /** A shot carried down a road: where it is taken up, the way it goes from there, and whose road it is. */
    public record Ride(Vec3 at, List<Vec3> line, ServerPlayer runner) {}
    /** How long a rail stands for a runner after its Aurora has ridden it. */
    public static final int RAIL_STANDS = 60;

    private Reactions() {}

    private static boolean with(ServerPlayer by, ServerPlayer runner) { return by == runner || Allies.allied(by, runner); }

    // ---- Aurora: a rail

    /** Whether a friend who could run it is anywhere near, so the rail is worth leaving up. */
    public static boolean near(ServerPlayer by, Vec3 at) {
        return by.serverLevel().players().stream().anyMatch(p -> p != by && p.distanceToSqr(at) < 48 * 48 && NewPowers.wields(p, NewPowers.REDSHIFT) && with(by, p));
    }
    /** Friends running where the rail is are taken up by it and thrown off its far end. */
    public static void rail(ServerPlayer by, List<Vec3> line) {
        for (ServerPlayer p : by.serverLevel().players()) {
            if (p == by || !Run.running(p) || !NewPowers.wields(p, NewPowers.REDSHIFT) || !with(by, p) || Casts.running(p, Pass.class) != null) continue;
            int at = -1;
            double near = 2.2 * 2.2;
            for (int i = 0; i + 3 < line.size(); i++) { double d = line.get(i).distanceToSqr(p.position()); if (d < near) { near = d; at = i; } }
            if (at < 0) continue;
            Together.did(by, NewPowers.AURORA, p, NewPowers.REDSHIFT, "express_line");
            Casts.start(new Railed(p, line.subList(at + 1, line.size())));
        }
    }
    private static final class Railed extends Pass {
        Railed(ServerPlayer p, List<Vec3> line) {
            super(p);
            Paths.Path path = Paths.walk(p, line, true, .6);
            if (path.length() < 1) path = Paths.walk(p, List.of(p.position().add(0, .02, 0)), true, .6);
            run(path, Math.max(2.2, Run.speed(p) * 1.25), false);
            pose(p, ArmPose.RS_LINE, ticks + 6);
            sound(p, p.position(), RedshiftSounds.PASS, 1.2F, 1.3F);
        }
        @Override protected boolean arrived() {
            Vec3 way = out();
            Run.gain(p, 1);
            Run.extra(p);
            StyleMotion.push(p, way.scale(2.1).add(0, .62, 0));
            StyleMotion.cushion(p, 100);
            show(p, Piece.RS_STOP, here(), here().add(way), 1.3, null);
            sound(p, here(), RedshiftSounds.FRONT, 1, 1.3F);
            return false;
        }
    }

    // ---- Sunborn: a shot into a wake

    /** The first road of a friend's that a shot from {@code from} to {@code end} meets with something of it still to run, or null. */
    public static Ride carries(ServerPlayer by, Vec3 from, Vec3 end) {
        List<Road> roads = new ArrayList<>();
        for (Reserve.Pool pool : LateImages.IMAGES.pools()) if (pool.player.level() == by.level() && with(by, pool.player) && Run.road(pool.player) != null) roads.add(Run.road(pool.player));
        for (OpenRoads o : Casts.all(OpenRoads.class)) if (o.level == by.level() && with(by, o.p)) roads.add(o.road);
        Vec3 d = end.subtract(from);
        int n = (int) Math.ceil(d.length() / .6);
        Road best = null;
        double first = n + 1, at = 0;
        for (Road road : roads) {
            if (road.length() - road.tail() < 5 || road.bounds().inflate(1).clip(from, end).isEmpty() && !road.bounds().contains(from)) continue;
            for (int i = 1; i <= n && i < first; i++) {
                double[] off = new double[1];
                double s = road.near(from.add(d.scale(i / (double) n)).subtract(0, 1, 0), road.tail(), off);
                if (off[0] > 1.1 || road.length() - s < 3) continue;
                best = road; first = i; at = s;
            }
        }
        if (best == null) return null;
        List<Vec3> line = new ArrayList<>();
        for (double s = at; s < best.length() - .5; s += 3) line.add(best.at(s).add(0, 1.1, 0));
        line.add(best.at(best.length()).add(0, 1.1, 0));
        return new Ride(line.getFirst(), line, best.runner);
    }

    // ---- Whoever has something to do with a late image (Shade, Overgrowth, Entropy)

    /** Every road in {@code level} with late images standing on it. */
    public static List<Road> roads(ServerLevel level) {
        List<Road> out = new ArrayList<>();
        for (Road road : Run.roads()) if (road.level == level && !road.images.isEmpty()) out.add(road);
        return out;
    }
    /** The road {@code runner} is on, or null. */
    public static Road road(ServerPlayer runner) { return Run.road(runner); }
    /** Their images stay where they are a little longer: nobody has let them go yet. */
    public static void hold(ServerPlayer runner) { Run.linger(runner); }

    /** An Entropy's hand is on them, or off ({@code entropy/Stripped}); a foe's is only on what is late. */
    public static void printed(ServerPlayer runner, boolean on, boolean against) {
        RedshiftService.flag(runner, RedshiftService.PRINTED, on && !against);
        RedshiftService.flag(runner, RedshiftService.STAINED, on && against);
    }

    // ---- Duplication: one of them on the road

    /** How long somebody's copy runs late after stepping on a friend's road, in ticks. */
    private static final int LATE = 60;
    /** One of {@code by}'s bodies on a friend's road has light of its own that comes late, and what is meant for it lands on that. Whose road it is, or null. */
    public static ServerPlayer late(ServerPlayer by, LivingEntity body) {
        List<Road> roads = new ArrayList<>(Run.roads());
        for (OpenRoads o : Casts.all(OpenRoads.class)) roads.add(o.road);
        for (Road road : roads) {
            if (road.level != body.level() || !with(by, road.runner) || road.length() - road.tail() < 2 || !road.bounds().inflate(2).contains(body.position())) continue;
            double[] off = new double[1];
            road.near(body.position(), road.tail(), off);
            if (off[0] > 1.7) continue;
            if (!LateLight.Late.is(body)) {
                LateLight.Late.put(road.runner, body, LATE, null);
                show(road.runner, Piece.RS_LATE_FRIEND, body.position(), body.position().add(body.getLookAngle()), 1, body, LATE);
            }
            return road.runner;
        }
        return null;
    }

    // ---- Worldwalking: through a seam

    /** At a run, a friend's seam lets a Redshift through whether or not it is anybody else's door. */
    public static boolean runs(ServerPlayer p) { return NewPowers.wields(p, NewPowers.REDSHIFT) && Run.running(p); }
    /** They went in at {@code in} and stand at {@code out}: their road goes through with them, and so will their light. */
    public static Vec3 through(ServerPlayer p, Vec3 in, Vec3 out, Vec3 way) {
        Run.Runner r = Run.of(p);
        Vec3 flat = way.multiply(1, 0, 1).normalize();
        r.road.step(in, r.p.yBodyRot, (float) r.phase, 1, false);
        r.road.step(out, RedshiftGeometry.yaw(flat), (float) r.phase, 1, true);
        Run.laid(p, out, flat);
        Run.gain(p, .3);
        return flat.scale(Math.clamp(r.speed * 1.5, 1, 2.8)).add(0, .32, 0);
    }
}
