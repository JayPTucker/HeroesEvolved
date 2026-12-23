package com.jayptucker.heroesevolved.cutscene;

import com.jayptucker.heroesevolved.newworld.VolumeGeometry;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * The move a chapter's title is filmed with, as both sides read it: VOLUME ONE lying on the ground, and one slow glide that
 * never stops, over it, past everyone, and up to what they are about to fight, with the chapter's card hung before it.
 * Where it goes and when is each chapter's own ({@code time/wayback/ChapterThreeGeometry}, {@code wither/ChapterFourGeometry});
 * the drawing of it is {@code client/effects/ChapterFilm}'s, and who is watching is {@link ChapterTitles}'.
 *
 * <p>The lens goes along a smooth curve through {@code way} (its x and z; how high it is is {@link #high}), gathering way
 * over the lettering, steady, and slower and slower to where it rests. How high it is, which way it looks and how long the
 * lens is are {@link Track}s: a value, and the turns that take it to the next, each starting and ending gently.</p>
 */
public final class TitleMove {
    /** Ticks: how long it is, when the lens sets off, and when it rests. */
    public final int end, from, rests;
    /** Black at the start for this long, and up from it by then; and down to black over the last of it. */
    private static final int IN = 26, OUT = 12;
    private final int black;
    private final Vec3[] way;
    private final double[] along;
    private final Track high, yaw, pitch, lens;
    /** What it looks at for a while on its way, and how squarely. */
    private final @Nullable Vec3 focus;
    private final Track held;
    /** The lettering on the ground: its middle (on the ground), the way up it, and its size (1: {@link VolumeGeometry#WIDTH} wide). */
    public final Vec3 letters;
    public final float lettersYaw;
    public final double size;
    /** The card: when it comes, is there, goes and is gone; how far under the middle of the resting lens; how wide it is (half, for 1 block off). */
    private final int comes, there, goes, gone;
    private final float under;
    private final double half;

    /** How long it gathers way (a share of its time: longer lingers over the lettering), and how long it slows. */
    private final double gather;
    private static final double SLOW = .34;

    private TitleMove(Builder b) {
        end = b.end; from = b.from; rests = b.rests; black = b.black;
        way = curve(b.way);
        along = lengths(way);
        high = b.high; yaw = b.yaw; pitch = b.pitch; lens = b.lens; focus = b.focus; held = b.held; gather = b.gather;
        letters = b.letters; lettersYaw = b.lettersYaw; size = b.size;
        comes = b.comes; there = b.comes + b.over; gone = b.gone; goes = b.gone - b.over;
        under = b.under; half = b.half;
    }

    // ------------------------------------------------------------------ the lens

    public Vec3 at(float t) {
        Vec3 p = way(glide(Mth.clamp((t - from) / (double) (rests - from), 0, 1)));
        return new Vec3(p.x, high.at(t), p.z);
    }
    public float yaw(float t) {
        double k = focus == null ? 0 : held.at(t), y = yaw.at(t);
        if (k <= 0) return (float) y;
        Vec3 d = focus.subtract(at(t));
        return (float) (y + k * Mth.wrapDegrees(Math.toDegrees(Math.atan2(-d.x, d.z)) - y));
    }
    /** Degrees down. */
    public float pitch(float t) {
        double k = focus == null ? 0 : held.at(t), p = pitch.at(t);
        if (k <= 0) return (float) p;
        Vec3 d = focus.subtract(at(t));
        return (float) Mth.lerp(k, p, -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance())));
    }
    /** Its field of view, top to bottom (degrees). */
    public float lens(float t) { return (float) lens.at(t); }
    public float black(float t) {
        return Math.max(1 - VolumeGeometry.soft((t - black) / IN), VolumeGeometry.soft((t - (end - OUT)) / (OUT - 2)));
    }

    // ------------------------------------------------------------------ the card

    /** How much of it is there. */
    public float shown(float t) {
        return VolumeGeometry.soft((t - comes) / (float) (there - comes)) * (1 - VolumeGeometry.soft((t - goes) / (float) (gone - goes)));
    }
    /** From when until when it is all there. */
    public int[] read() { return new int[]{there, goes}; }
    /** The way to its middle from the resting lens. */
    public Vec3 cardWay() { return Vec3.directionFromRotation(pitch(end) + under, yaw(end)); }
    /** Half its width at {@code off} blocks. */
    public double half(double off) { return half * off; }

    // ------------------------------------------------------------------ the way

    /** The point {@code k} (0 to 1) of the whole length along. */
    private Vec3 way(double k) {
        double want = k * along[along.length - 1];
        int i = 1;
        while (i < along.length - 1 && along[i] < want) i++;
        double span = along[i] - along[i - 1];
        return way[i - 1].lerp(way[i], span < 1e-9 ? 0 : (want - along[i - 1]) / span);
    }

    private double glide(double k) {
        double full = 1 / (1 - gather / 2 - SLOW / 2);
        return k < gather ? full * k * k / (2 * gather) : k > 1 - SLOW ? 1 - full * (1 - k) * (1 - k) / (2 * SLOW) : full * (k - gather / 2);
    }

    /** A smooth curve through the points (centripetal: it never loops or swings wide where they are uneven), finely stepped. */
    private static Vec3[] curve(List<Vec3> p) {
        if (p.size() == 2) return new Vec3[]{p.get(0), p.get(1)};
        List<Vec3> q = new ArrayList<>(p);
        q.addFirst(p.get(0).scale(2).subtract(p.get(1)));
        q.addLast(p.getLast().scale(2).subtract(p.get(p.size() - 2)));
        List<Vec3> out = new ArrayList<>();
        for (int i = 1; i < q.size() - 2; i++) {
            Vec3 a = q.get(i - 1), b = q.get(i), c = q.get(i + 1), d = q.get(i + 2);
            double t1 = Math.sqrt(a.distanceTo(b)), t2 = t1 + Math.sqrt(b.distanceTo(c)), t3 = t2 + Math.sqrt(c.distanceTo(d));
            for (int s = 0; s < 64; s++) {
                double t = t1 + (t2 - t1) * s / 64;
                Vec3 a1 = a.lerp(b, t / t1), a2 = b.lerp(c, (t - t1) / (t2 - t1)), a3 = c.lerp(d, (t - t2) / (t3 - t2));
                out.add(a1.lerp(a2, t / t2).lerp(a2.lerp(a3, (t - t1) / (t3 - t1)), (t - t1) / (t2 - t1)));
            }
        }
        out.add(p.getLast());
        return out.toArray(Vec3[]::new);
    }

    private static double[] lengths(Vec3[] p) {
        double[] out = new double[p.length];
        for (int i = 1; i < p.length; i++) out[i] = out[i - 1] + p[i].distanceTo(p[i - 1]);
        return out;
    }

    /** A turn that starts and ends gently, and is never quick in the middle. */
    static double ease(double at) {
        double k = Mth.clamp(at, 0, 1), e = .4, full = 1 / (1 - e);
        return k < e ? full * k * k / (2 * e) : k > 1 - e ? 1 - full * (1 - k) * (1 - k) / (2 * e) : full * (k - e / 2);
    }

    /** A value, and the turns that take it to the next. They may overlap: then one runs into the other without a stop. */
    public record Track(double start, double[]... turns) {
        /** @param turns each {from tick, over ticks, to} */
        public static Track of(double start, double[]... turns) { return new Track(start, turns); }
        double at(float t) {
            double v = start, was = start;
            for (double[] turn : turns) { v += (turn[2] - was) * ease((t - turn[0]) / turn[1]); was = turn[2]; }
            return v;
        }
    }

    public static Builder of(int end) { return new Builder(end); }

    public static final class Builder {
        private final int end;
        private int from = 10, rests, black = 4, comes, gone, over = 16;
        private List<Vec3> way = List.of();
        private Track high, yaw, pitch, lens = Track.of(VolumeGeometry.LENS), held = Track.of(0);
        private @Nullable Vec3 focus;
        private Vec3 letters = Vec3.ZERO;
        private float lettersYaw, under;
        private double size = 1, half = .466, gather = .3;
        private Builder(int end) { this.end = end; rests = end; }
        /** Black for this long before it is faded up from. */
        public Builder black(int ticks) { black = ticks; return this; }
        /** The way over the ground: only x and z count (one point given at its own height once made the pace jump). */
        public Builder way(int from, int rests, Vec3... points) { this.from = from; this.rests = rests; way = Stream.of(points).map(p -> p.multiply(1, 0, 1)).toList(); return this; }
        /** How long it gathers way: a share of its time. */
        public Builder gather(double share) { gather = share; return this; }
        /** How high the lens is (the world's y), which way it faces and how far down it looks. */
        public Builder look(Track high, Track yaw, Track pitch) { this.high = high; this.yaw = yaw; this.pitch = pitch; return this; }
        /** It looks at {@code focus} instead, as squarely as {@code held} (0 to 1). */
        public Builder focus(Vec3 focus, Track held) { this.focus = focus; this.held = held; return this; }
        public Builder lens(Track lens) { this.lens = lens; return this; }
        public Builder letters(Vec3 middle, float yaw, double size) { letters = middle; lettersYaw = yaw; this.size = size; return this; }
        /** The card is there from {@code comes} (faded in over {@code over}) to {@code gone}, {@code under} degrees under the resting lens's middle. */
        public Builder card(int comes, int gone, int over, float under, double half) {
            this.comes = comes; this.gone = gone; this.over = over; this.under = under; this.half = half; return this;
        }
        public TitleMove build() { return new TitleMove(this); }
    }
}
