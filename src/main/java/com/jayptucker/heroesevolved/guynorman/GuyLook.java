package com.jayptucker.heroesevolved.guynorman;

import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.guynorman.GuyGeometry.hash;
import static com.jayptucker.heroesevolved.guynorman.GuyGeometry.smooth;

/**
 * Where the things that stand about ({@link GuyThing}) are in the frame being drawn, for the two that draw them: {@code GuyRenderer}, which has the
 * pieces of him among them (a fist, a blade), and {@code GuyArt}, which has the light, the marks and the broken ground.
 */
public final class GuyLook {
    private GuyLook() {}

    /** His fist by itself. */
    public record Fist(Vec3 at, double size, float alpha) {}
    /** One of his blades by itself, from its foot along {@code up}. */
    public record Stands(GuyBlade kind, Vec3 foot, Vec3 up, double lit, double spin, double size) {}

    /** How far down a hanging fist has come, 0 to 1, in the three ticks before it lands again. */
    public static double falls(GuyThing t, double now) { double k = t.again() == 0 ? 0 : Mth.clamp((now - t.again() + 3) / 3, 0, 1); return k * k * k; }
    /** How much of a hanging blow there is to see. */
    public static double hangs(GuyThing t, double now) {
        if (t.kind() != GuyThing.Kind.BLOW || t.seed() != 0 || now < t.lands() || t.again() != 0 && now >= t.again()) return 0;
        return smooth(t.lands() + 1, t.lands() + 7, now) * (t.over() == 0 ? 1 : 1 - smooth(t.over(), t.over() + 16, now));
    }
    /** How high over the ground the fist hangs, for an arm of that size. */
    public static double high(double size, double falls) { return 1.7 * size * (1 - falls) + .55 * size; }

    /** How far along the way back the sweep's fist is, 0 to 1, or less than none. */
    public static double back(GuyThing t, double now) { return t.again() == 0 || now < t.again() || now > t.again() + GuyGeometry.SWEEP_BACK + 2 ? -1 : Math.min(1, (now - t.again()) / GuyGeometry.SWEEP_BACK); }
    /** Where the sweep's cut stands, {@code q} from its beginning to its end. */
    public static Vec3 cut(GuyThing t, double q) {
        double a = GuyGeometry.SWEEP_FROM + .1 + (GuyGeometry.SWEEP_TO - GuyGeometry.SWEEP_FROM - .1) * q;
        return GuyGeometry.ahead(t.at(), t.yaw(), Math.cos(a) * GuyGeometry.SWEEP_MID, Math.sin(a) * GuyGeometry.SWEEP_MID);
    }
    /** A fist that is thrown: how far on its way. */
    public static double thrown(GuyThing t, double now) { return Mth.clamp((now - t.lands() + 9) / 9, 0, 1); }

    public static List<Fist> fists(GuyEntity him, GuyThing t, double now) {
        double size = him.size();
        switch (t.kind()) {
            case BLOW -> {
                double on = hangs(t, now);
                if (on > .35) return List.of(new Fist(t.at().add(0, high(size, falls(t, now)), 0), size, (float) (.88 * on)));
            }
            case SWEEP -> { double back = back(t, now); if (back >= 0) return List.of(new Fist(cut(t, 1 - back).add(0, 1.5, 0), size, .88F)); }
            case FIST -> {
                double k = thrown(t, now);
                if (k > 0 && k < 1 && t.over() == 0) return List.of(new Fist(t.spots().get(0).lerp(t.at(), k * k).add(0, 1.4 * Math.sin(k * Math.PI) + .7, 0), size, .88F));
            }
            default -> {}
        }
        return List.of();
    }

    /** When the {@code i}th blade of them leaves his arm. */
    public static double leaves(GuyThing t, int i) { return t.born() + t.spots().get(1).x + i * GuyGeometry.ROD_EVERY; }
    /** How far over a blade in the ground is, 0 standing to 1 lying: knocked down, or burnt out once the circuit has closed. */
    public static double toppled(GuyThing t, int i, double now) {
        boolean kicked = (t.seed() & 1 << i) != 0;
        double from = t.over() != 0 ? t.over() + i * 2 : kicked ? Math.min(t.again(), t.lands()) : t.lands() + 20 + i * 2, k = Mth.clamp((now - from) / (kicked ? 9 : 12), 0, 1);
        return kicked ? 1 - Math.pow(1 - k, 3) : k * k * k;
    }
    /** How bright the circuit is, 1 as it closes. */
    public static double closed(GuyThing t, double now) { return t.seed() != 0 || t.over() != 0 || now < t.lands() || now > t.lands() + GuyGeometry.CIRCUIT_ON ? 0 : 1 - smooth(t.lands() + 10, t.lands() + GuyGeometry.CIRCUIT_ON, now); }

    public static List<Stands> blades(GuyEntity him, GuyThing t, double now) {
        if (t.kind() != GuyThing.Kind.RODS) return List.of();
        List<Stands> out = new ArrayList<>();
        for (int i = 0; i < GuyGeometry.RODS; i++) {
            double in = now - leaves(t, i);
            if (in < 0 || t.over() != 0 && now > t.over() + 20) continue;
            Vec3 foot = GuyGeometry.rod(t.at(), t.yaw(), i);
            double k = Math.min(1, in / GuyGeometry.ROD_FLIES), size = 1.5;
            if (k < 1) {
                Vec3 from = t.spots().get(0), at = from.lerp(foot, k).add(0, 2.4 * Math.sin(k * Math.PI), 0);
                out.add(new Stands(GuyBlade.VOLT, at, at.subtract(foot.add(0, -1, 0)), .7, i + now, size));
                continue;
            }
            double down = toppled(t, i, now);
            Vec3 up = new Vec3(.18 * Math.cos(i * 2), 1, .18 * Math.sin(i * 2)).lerp(new Vec3(Math.cos(i + .6), .05, Math.sin(i + .6)), down);
            double hum = smooth(leaves(t, 3) + 9, leaves(t, 3) + 15, now) * (now < t.lands() ? 1 : 0);
            out.add(new Stands(GuyBlade.VOLT, foot.add(0, -.35 + .42 * down, 0), up, down > .5 ? 0 : Math.min(.92, .35 + .25 * Math.sin(now % 24000 * .8 + i) * hum + closed(t, now)), i, size));
        }
        return out;
    }

    /** Where the {@code i}th piece of the yard is: over whoever it follows, coming down, or lying where it fell. */
    public static Vec3 slab(GuyThing t, double now, Vec3 over) {
        int i = t.seed();
        double up = 1 - Math.pow(1 - Mth.clamp((now - t.born() - i * 1.6) / 22, 0, 1), 3), drop = Mth.clamp((now - t.lands() + GuyGeometry.SLAB_DROPS) / GuyGeometry.SLAB_DROPS, 0, 1);
        return over.add(0, Math.max(.2, up * (GuyGeometry.held(i) + .12 * Math.sin(now % 24000 * .13 + i)) * (1 - drop * drop * drop)), 0);
    }
    /** Dice for whatever {@code t} breaks: the same in every frame, another for each of its kind. */
    public static int dice(GuyThing t) { return t.id() * 7 + (int) (hash(t.id(), 3) * 50); }
}
