package com.jayptucker.heroesevolved.redshift;

import com.jayptucker.heroesevolved.heavyweight.WaitForIt;
import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.network.RoadPayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.redshift.RedshiftGeometry.*;
import static com.jayptucker.heroesevolved.redshift.RedshiftService.*;

/**
 * Roads left open: a way for friends. Whoever of theirs steps on is run along it to its end, over the same ground and
 * through the same jumps its runner made, and let go still running. A crouch steps off. One stands per runner.
 */
public final class OpenRoads extends Casts.Cast {
    /** {@code late}: a Heavyweight who is outrunning what they carry ({@code heavyweight/WaitForIt}). */
    private static final class Rider { double s; int way = 1; LivingEntity body; WaitForIt late; }
    /** Who has just come off which road, so they aren't taken straight back. */
    private static final Map<UUID, Long> OFF = new HashMap<>();

    final Road road;
    private final int life;
    private final boolean both;
    private final Map<UUID, Rider> riders = new HashMap<>();

    private OpenRoads(ServerPlayer p, Road road, int life) { super(p, NewPowers.REDSHIFT); this.road = road; this.life = life; both = has(p, "open_road"); }

    static void open(ServerPlayer p, Road road, int life) {
        for (OpenRoads o : Casts.all(OpenRoads.class)) if (o.p == p) o.stop();
        road.dark();
        OpenRoads o = Casts.start(new OpenRoads(p, road, life));
        road.sync(RoadPayload.OPEN, life);
        OFF.put(p.getUUID(), Reserve.now(p) + 40);
        show(p, Piece.RS_OPEN, road.at(road.tail()), road.at(road.length()), 1, null, life);
    }
    static void clear() { OFF.clear(); }

    @Override protected boolean loose() { return true; }

    @Override protected boolean tick() {
        long now = Reserve.now(p);
        if (age % 30 == 0) road.sync(RoadPayload.OPEN, life - age);
        for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, road.bounds(), t -> t.isAlive() && !t.isPassenger() && !riders.containsKey(t.getUUID()) && (t == p || Allies.allied(p, t)))) {
            if (t.isShiftKeyDown() || now < OFF.getOrDefault(t.getUUID(), 0L)) continue;
            double[] off = new double[1];
            double s = road.near(t.position(), road.tail(), off);
            if (off[0] > .95 || Math.abs(road.at(s).y - t.getY()) > 1.6) continue;
            int way = both && t.getLookAngle().multiply(1, 0, 1).dot(road.way(s)) < 0 ? -1 : 1;
            if (way > 0 && s > road.length() - 3 || way < 0 && s < road.tail() + 3) continue;
            Rider r = new Rider();
            r.body = t; r.s = s; r.way = way;
            riders.put(t.getUUID(), r);
            if (t instanceof ServerPlayer friend && friend != p) r.late = WaitForIt.on(friend, way > 0 ? road.length() - s : s - road.tail(), p);
            sound(p, t.position(), RedshiftSounds.PASS, .8F, 1.2F);
            if (t instanceof ServerPlayer friend && friend != p) say(friend, "redshift.heroesevolved.carried");
        }
        for (Rider r : List.copyOf(riders.values())) {
            LivingEntity t = r.body;
            double next = Math.clamp(r.s + r.way * CARRIES, road.tail(), road.length());
            Vec3 a = road.at(r.s), b = road.at(next);
            boolean done = next >= road.length() - .05 && r.way > 0 || next <= road.tail() + .05 && r.way < 0;
            if (!t.isAlive() || t.level() != level || t.isShiftKeyDown() || t.position().distanceToSqr(a) > 20 || done) {
                riders.remove(t.getUUID());
                if (r.late != null) r.late.off();
                OFF.put(t.getUUID(), now + 30);
                Vec3 out = road.way(r.s).scale(r.way);
                StyleMotion.push(t, out.multiply(1, 0, 1).scale(.75).add(0, Math.max(.12, out.y * .8), 0));
                t.resetFallDistance();
                if (t instanceof ServerPlayer friend) StyleMotion.cushion(friend, 60);
                if (done) RedshiftNodes.delivered(p, t);
                continue;
            }
            if (t instanceof ServerPlayer friend) { PowerCombos.glide(friend, a, b); StyleMotion.cushion(friend, 20); }
            else StyleMotion.push(t, b.subtract(t.position()));
            t.resetFallDistance();
            if (r.late != null) r.late.ride(b, road.way(next).scale(r.way));
            r.s = next;
        }
        return age < life;
    }
    @Override protected void end() { road.gone(); }

    /** The open road of whoever {@code p} runs with that something at {@code at} would be on, or null (Sunborn's shots are carried along it). */
    public static OpenRoads at(ServerPlayer by, Vec3 at) {
        for (OpenRoads o : Casts.all(OpenRoads.class)) {
            if (o.level != by.level() || o.p != by && !Allies.allied(o.p, by)) continue;
            double[] off = new double[1];
            o.road.near(at, o.road.tail(), off);
            if (off[0] < 2) return o;
        }
        return null;
    }
}
