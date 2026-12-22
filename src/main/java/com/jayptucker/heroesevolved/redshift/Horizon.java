package com.jayptucker.heroesevolved.redshift;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.redshift.RedshiftGeometry.*;
import static com.jayptucker.heroesevolved.redshift.RedshiftService.*;

/**
 * Horizon (Level 20): ground they can see, up to a hundred and sixty blocks off, and they are there. The road stays open
 * behind them, and friends who step on are run along it to them.
 */
final class Horizon extends Casts.Cast {
    /** The most ground covered in a tick: inside what a glide may move a body. */
    private static final double PACE = 5.4;
    private final List<Vec3> way;
    private final Vec3 to;

    private Horizon(ServerPlayer p, List<Vec3> way, Vec3 to) { super(p, NewPowers.REDSHIFT); this.way = way; this.to = to; }

    /** Ground looked at, too far to be a thing to swing round, that a body can stand on; or null. */
    static Vec3 spot(ServerPlayer p) {
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = p.serverLevel().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(HORIZON)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (hit.getType() == HitResult.Type.MISS || hit.getLocation().distanceTo(eye) < 12) return null;
        Vec3 at = hit.getLocation().subtract(p.getLookAngle().scale(.4));
        for (double up = 0; up < 2.6; up += .5) {
            Vec3 stand = new Vec3(at.x, Math.floor(at.y) + up, at.z);
            if (SpeedService.safe(p, stand)) return stand;
        }
        return null;
    }

    /** A point every 1.5 blocks from one to the other, along the ground and over what stands on it, within what the straight way allows. */
    static List<Vec3> over(ServerPlayer p, Vec3 from, Vec3 to) {
        Vec3 d = to.subtract(from);
        int n = Math.max(2, (int) Math.ceil(d.length() / 1.5));
        List<Vec3> way = new ArrayList<>();
        for (int i = 0; i <= n; i++) {
            Vec3 at = from.add(d.scale(i / (double) n));
            if (i > 0 && i < n && p.serverLevel().hasChunkAt(net.minecraft.core.BlockPos.containing(at))) {
                double top = p.serverLevel().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(at.x), (int) Math.floor(at.z));
                if (Math.abs(top - at.y) < 14) at = new Vec3(at.x, top, at.z);
            }
            way.add(at);
        }
        for (int i = 1; i + 1 < way.size(); i++) way.set(i, new Vec3(way.get(i).x, Math.max(way.get(i).y, (way.get(i - 1).y + way.get(i + 1).y) / 2), way.get(i).z));
        return way;
    }

    static void go(ServerPlayer p, Vec3 to) {
        Vec3 from = p.position(), d = to.subtract(from);
        List<Vec3> way = over(p, from, to);
        Run.drop(p);
        Horizon h = Casts.start(new Horizon(p, way, to));
        pose(p, ArmPose.RS_LINE, h.ticks() + 6);
        sound(p, from, RedshiftSounds.PASS, 1.6F, .7F);
        show(p, Piece.RS_STOP, from, from.add(d.normalize()), 1.6, p);
        PowerCombos.hover(p, true);
    }
    private int ticks() { return Math.max(4, (int) Math.ceil(way.size() * 1.5 / PACE)); }
    private Vec3 at(double k) {
        double x = Math.clamp(k, 0, 1) * (way.size() - 1);
        int i = Math.min(way.size() - 2, (int) x);
        return way.get(i).lerp(way.get(i + 1), x - i);
    }

    @Override protected boolean tick() {
        int n = ticks();
        Vec3 a = at((age - 1) / (double) n), b = at(age / (double) n);
        PowerCombos.glide(p, a, b);
        Road road = Run.of(p).road;
        if (road.points.isEmpty()) road.step(a, RedshiftGeometry.yaw(b.subtract(a)), 0, 1, false);
        for (int i = 1; i <= 3; i++) road.step(a.lerp(b, i / 3.0), RedshiftGeometry.yaw(b.subtract(a)), (float) (road.length() * .72), 1, false);
        Run.laid(p, b, b.subtract(a).normalize());
        if (age % 2 == 0) road.leave(0, 1);
        if (age < n) return true;
        if (p.position().distanceToSqr(to) > 2.2) StyleHits.blink(p, to);
        return false;
    }
    @Override protected void end() {
        PowerCombos.hover(p, false);
        Run.of(p).last = p.position();
        Road road = Run.take(p);
        DeadStop.still(p);
        if (road.empty()) return;
        // It is a way for others now, not a blow: what light is on it stands there and shows them.
        OpenRoads.open(p, road, OPEN_TICKS);
        com.jayptucker.heroesevolved.combat.StyleMotion.cushion(p, 60);
    }
}
