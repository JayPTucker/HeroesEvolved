package com.jayptucker.heroesevolved.heavyweight;

import com.jayptucker.heroesevolved.newpower.Together;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.network.RoadPayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.redshift.RedshiftGeometry;
import com.jayptucker.heroesevolved.redshift.Road;
import com.jayptucker.heroesevolved.sounds.PowerCue;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.heavyweight.HeavyweightService.*;

/**
 * Wait for It (with a Redshift, {@code redshift/OpenRoads}): a Heavyweight carried down a road left open outruns their own
 * weight. On it they weigh nothing. Each weight stays behind as a late image of theirs with a slab over its head, and a
 * second after they stop they come home one at a time, through everybody on the road and down onto the spot where it
 * ends. Until then the least knock puts them on the floor.
 *
 * <p>The images are a {@link Road} of the Heavyweight's own, so clients draw them as they draw anybody's
 * ({@code client/ClientRoads}): one let go of with nobody calling it runs home over {@link RedshiftGeometry#SOFT} ticks,
 * and that is the same sweep that strikes here.
 */
public final class WaitForIt extends Casts.Cast {
    /** Ticks from stopping to the first weight setting off, from each to the next, and the most there are of them. */
    public static final int AFTER = 20, EVERY = 10, MOST = 8;
    /** What one weight does on its way through somebody, and to whoever is where it lands; how wide that is, and how much wider each time. */
    private static final double THROUGH = 2, LANDS = 3.2, WIDE = 2.2, WIDER = .22;

    private static final class Coming {
        final double from; final int since; final Set<UUID> hit = new HashSet<>();
        Coming(double from, int since) { this.from = from; this.since = since; }
        double at(int age, double length) { double k = Math.clamp((age - since) / (double) RedshiftGeometry.SOFT, 0, 1); return from + (length - from) * k * k; }
    }

    private final Road road;
    private final int weights, n;
    private final double each;
    private final List<Coming> coming = new ArrayList<>();
    private double phase;
    private int late, touched, off = -1, sent, landed, felled = -1000;

    private final ServerPlayer opener;

    private WaitForIt(ServerPlayer p, int weights, double whole, ServerPlayer opener) {
        super(p, NewPowers.HEAVYWEIGHT);
        this.opener = opener;
        this.weights = late = weights;
        n = Math.min(MOST, weights);
        each = Math.max(1.2, whole * .88 / n);
        road = new Road(p);
        road.step(p.position(), p.yBodyRot, 0, 1, false);
    }

    /** {@code p} has stepped onto {@code opener}'s open road with {@code whole} blocks of it still to go; null when it is nothing to them. */
    public static WaitForIt on(ServerPlayer p, double whole, ServerPlayer opener) {
        if (!NewPowers.wields(p, NewPowers.HEAVYWEIGHT) || Load.lifted(p) < 1) return null;
        Casts.stop(p, WaitForIt.class);
        return Casts.start(new WaitForIt(p, Load.lifted(p), whole, opener));
    }
    /** The road has taken them this far. */
    public void ride(Vec3 at, Vec3 way) {
        if (off >= 0 || over()) return;
        touched = age;
        double was = road.length();
        road.step(at, RedshiftGeometry.yaw(way), (float) phase, 1, false);
        phase += RedshiftGeometry.stride(road.length() - was);
        while (road.images.size() < n && road.length() >= each * (road.images.size() + .6)) road.leave(0, Road.LADEN);
        if (age % 2 == 0) road.sync(RoadPayload.LIVE, 0);
    }
    /** And let them go. */
    public void off() {
        if (off >= 0 || over()) return;
        if (road.length() < 4) { stop(); return; }
        off = age;
        while (road.images.size() < n) road.leave(Math.min(road.length() - .5, 1.4 * (n - road.images.size())), Road.LADEN);
        road.images.sort(java.util.Comparator.comparingDouble(i -> i.s));
        road.sync(RoadPayload.LEFT, 0);
        say(p, "heavyweight.heroesevolved.wait_for_it");
        Together.found(p, NewPowers.HEAVYWEIGHT, "wait_for_it");
        if (opener != null) Together.found(opener, NewPowers.REDSHIFT, "wait_for_it");
    }

    /** How many weights of theirs have yet to catch up. */
    static int late(ServerPlayer p) { WaitForIt w = Casts.running(p, WaitForIt.class); return w == null ? 0 : w.late; }

    @Override protected boolean loose() { return true; }

    @Override protected boolean tick() {
        Load.lighten(p);
        if (off < 0) { if (age - touched > 4) off(); return !over(); }
        int e = age - off;
        if (e % 20 == 0) road.sync(RoadPayload.LEFT, 0);
        if (sent < n && e >= AFTER + sent * EVERY) {
            // The nearest first: it has the least way to come.
            Road.Image i = road.images.removeLast();
            road.sync(RoadPayload.LEFT, 0);
            coming.add(new Coming(i.s, age));
            if (sent++ == 0) {
                Vec3 floor = Ground.floor(level, road.end(), 3);
                show(p, Piece.TG_WEIGHTS, floor, floor.add(road.way(road.length())), WIDE + WIDER * n, null, n);
            }
            sound(p, road.at(i.s), cue(PowerCue.STRIKE), .8F, .7F);
        }
        double length = road.length();
        for (Coming c : List.copyOf(coming)) {
            double a = c.at(age - 1, length), b = c.at(age, length);
            for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, road.bounds(), t -> Casts.foe(p, t) && !Load.holds(p, t) && !c.hit.contains(t.getUUID()))) {
                for (double s = a; s < b + .45; s += .45) if (road.touches(Math.min(s, b), t.getBoundingBox())) {
                    c.hit.add(t.getUUID());
                    Vec3 way = road.way(Math.min(s, b));
                    strike(p, t, damage(p, THROUGH, 1), way, 1);
                    Casts.move(t, way.multiply(1, 0, 1).scale(.42).add(0, .16, 0));
                    break;
                }
            }
            if (age - c.since >= RedshiftGeometry.SOFT) { coming.remove(c); land(); }
        }
        if (landed < n) return true;
        road.gone();
        return false;
    }

    /** One more of them comes down where the road ends, and the ground gives a step further. */
    private void land() {
        landed++;
        late = landed == n ? 0 : Math.max(0, weights - Math.round(weights * landed / (float) n));
        Vec3 at = Ground.floor(level, road.end(), 3);
        double r = WIDE + WIDER * landed;
        for (LivingEntity t : foes(p, at.add(0, .5, 0), r)) {
            strike(p, t, damage(p, LANDS, 1), new Vec3(0, -1, 0), landed);
            Vec3 out = t.position().subtract(at).multiply(1, 0, 1);
            if (landed == n) Casts.hurl(p, t, (out.lengthSqr() < .01 ? road.way(road.length()) : out.normalize()).scale(.6).add(0, .45, 0), damage(p, 1.5, 1));
            else Casts.move(t, new Vec3(0, .2, 0));
        }
        thud(p, at, 1 + landed);
        shake(p, at, r + 14, .3F + .08F * landed, 6);
        // It is theirs again as it lands, if they are still there to feel it.
        if (landed == n) Load.unlighten(p);
        Weights.WEIGHTS.refresh(p);
    }

    /** Struck before it has caught up: there is nothing to them, and down they go. The road is no longer at their feet. */
    static void struck(ServerPlayer p, Vec3 from) {
        WaitForIt w = Casts.running(p, WaitForIt.class);
        if (w == null || w.off < 0 || w.late <= 0 || w.age - w.felled < 30) return;
        w.felled = w.age;
        Vec3 out = from == null ? Vec3.ZERO : p.position().subtract(from).multiply(1, 0, 1);
        pose(p, ArmPose.HEAVY_BUCKLED, 24);
        StyleMotion.push(p, (out.lengthSqr() < 1e-4 ? Vec3.ZERO : out.normalize().scale(.95)).add(0, .38, 0));
        p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 24, 6, false, false, true));
        sound(p, p.position(), SoundEvents.PLAYER_BIG_FALL, .8F, 1.2F);
        say(p, "heavyweight.heroesevolved.knocked_over");
    }

    /** As enemies: a Heavyweight nothing moves stops a Redshift's light where they stand in it ({@code redshift/Arrival}). */
    public static boolean stands(LivingEntity t) {
        return t instanceof ServerPlayer h && NewPowers.wields(h, NewPowers.HEAVYWEIGHT) && Load.weight(h) >= HeavyweightGeometry.ROOTED && !Weights.WEIGHTS.spent(h);
    }
    /** What that looks like, from the side it came from. */
    public static void stopped(LivingEntity t, Vec3 from) {
        if (!(t instanceof ServerPlayer h)) return;
        show(h, Piece.HEAVY_KNOCK, Casts.centre(t), from, 1.6, null, Load.weight(h));
        thud(h, h.position(), 4);
    }

    @Override protected void end() { if (landed < n) road.gone(); late = 0; }
}
