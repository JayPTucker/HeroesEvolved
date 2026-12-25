package com.jayptucker.heroesevolved.landfalls;

import net.minecraft.core.BlockPos;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/**
 * Where everything on the Navigator's wall goes: how much country the sheet shows, and the ring of photographs and papers
 * pinned round the middle of it, for one of you or for two dozen. Both sides read it (the server to know what country to ask for,
 * the client to paint), and {@code LandfallGameTests} checks that nobody's face is covered.
 */
public final class ChartLayout {
    private ChartLayout() {}

    /** The board, in blocks; the sheet on it, in its own pixels; and the squares of country asked for. */
    public static final int WIDE = 5, TALL = 3, W = 1280, H = 768, COLS = 160, ROWS = 96;
    /** Everything worth finding is kept within this much of the sheet's middle, so that no photograph hides a landing. */
    static final double OPEN_X = .5, OPEN_Z = .42;
    /** Blocks to a pixel: never fewer, so that somebody alone still has country round them; and only round numbers. */
    private static final int[] SCALES = {2, 3, 4, 5, 6, 8, 10, 12, 15, 20, 25, 30, 40, 60, 80, 120, 200, 400, 800};
    private static final int ROUND = 80;

    /** The sheet's middle and scale for {@code places}: x, z, blocks to a pixel. */
    public static int[] frame(Collection<BlockPos> places) {
        if (places.isEmpty()) return new int[]{0, 0, 8};
        int x0 = Integer.MAX_VALUE, x1 = Integer.MIN_VALUE, z0 = Integer.MAX_VALUE, z1 = Integer.MIN_VALUE;
        for (BlockPos p : places) { x0 = Math.min(x0, p.getX()); x1 = Math.max(x1, p.getX()); z0 = Math.min(z0, p.getZ()); z1 = Math.max(z1, p.getZ()); }
        double need = Math.max(((double) x1 - x0 + 2 * ROUND) / (W * OPEN_X), ((double) z1 - z0 + 2 * ROUND) / (H * OPEN_Z));
        int scale = SCALES[SCALES.length - 1];
        for (int s : SCALES) if (s >= need) { scale = s; break; }
        return new int[]{round((x0 + (long) x1) / 2.0), round((z0 + (long) z1) / 2.0), scale};
    }
    private static int round(double v) { return (int) Math.round(v / ROUND) * ROUND; }

    // ------------------------------------------------------------------ what is pinned round it

    public enum Kind {
        /** Somebody's photograph. */
        FACE(158, 188),
        /** The one who hasn't come down yet. */
        UNKNOWN(158, 188),
        /** The girl who came asking. */
        LILY(158, 188),
        /** The cut sun, on a yellow note. */
        SUN(112, 108),
        /** A clock with both its hands up, on squared paper. */
        CLOCK(130, 146),
        /** Out of a newspaper: the day the sun went dark. */
        DARK(142, 118),
        /** Out of a very old one: a man in a wheat field. */
        FIELD(142, 118);

        public final int w, h;
        Kind(int w, int h) { this.w = w; this.h = h; }
    }

    /** One thing pinned up: whose it is ({@code -1}: nobody's), its middle on the sheet, how far it is turned (radians) and how large it is. */
    public record Pinned(Kind kind, int who, float x, float y, float turn, float size) {
        public float halfW() { return kind.w * size / 2; }
        public float halfH() { return kind.h * size / 2; }
        /** Whether they lie over each other by more than {@code slack} of the sheet's pixels both ways, turned or not. */
        public boolean covers(Pinned o, float slack) {
            return Math.abs(x - o.x) < halfW() + o.halfW() - slack && Math.abs(y - o.y) < halfH() + o.halfH() - slack;
        }
    }

    /** One thing still to be pinned, and where in the round of them it comes (0 to 1). */
    private record Item(Kind kind, int who, double place) {}

    public static List<Pinned> pinned(Chart chart) {
        List<Integer> faces = new ArrayList<>();
        for (int i = 0; i < Math.min(Chart.MOST, chart.fallen().size()); i++) faces.add(i);
        faces.sort(Comparator.comparingDouble(i -> angle(chart, chart.fallen().get(i))));
        List<Kind> others = new ArrayList<>(List.of(Kind.UNKNOWN, Kind.SUN, Kind.CLOCK, Kind.DARK));
        if (chart.field() != null) others.add(3, Kind.FIELD);
        if (chart.lily()) others.add(2, Kind.LILY);

        // Everybody's face in the order they lie round the middle, with her papers spread evenly between them.
        List<Item> items = new ArrayList<>();
        for (int i = 0; i < faces.size(); i++) items.add(new Item(Kind.FACE, faces.get(i), (i + .5) / faces.size()));
        for (int i = 0; i < others.size(); i++) items.add(new Item(others.get(i), -1, (i + .49) / others.size()));
        items.sort(Comparator.comparingDouble(Item::place));

        // As large as fits with nothing lying over anything else.
        List<Pinned> out = List.of();
        for (float size = 1; size > .3F; size -= .04F) {
            out = round(chart, items, size);
            boolean clear = true;
            for (int i = 0; i < out.size() && clear; i++) for (int j = 0; j < i; j++) if (out.get(i).covers(out.get(j), 5)) { clear = false; break; }
            if (clear) break;
        }
        return out;
    }

    /** They all go round the edge at one size, turned round the ring to where the threads are shortest. */
    private static List<Pinned> round(Chart chart, List<Item> items, float size) {
        // The middle line of the ring: the larger they are, the further in.
        float left = 25 + 79 * size, right = W - left, top = 24 + 94 * size, foot = H - 74 - 94 * size;
        double way = 2.0 * (right - left + foot - top), sum = 0;
        for (Item it : items) sum += (it.kind.w + it.kind.h) / 2.0 * size;
        double gap = (way - sum) / items.size(), least = Double.MAX_VALUE;
        List<Pinned> best = List.of();
        for (int start = 0; start < 96; start++) {
            double at = start * way / 96, cost = 0;
            List<Pinned> out = new ArrayList<>();
            for (Item it : items) {
                double len = (it.kind.w + it.kind.h) / 2.0 * size + gap;
                float[] p = along((at + len / 2) % way, left, right, top, foot);
                at += len;
                Pinned pin = new Pinned(it.kind, it.who, p[0], p[1], (hash(it.who + 31 * it.kind.ordinal(), chart.fallen().size()) - .5F) * .2F, size);
                for (Pinned o : out) if (pin.covers(o, 5)) cost += 4000;
                out.add(pin);
                if (it.who >= 0) {
                    Chart.Fallen f = chart.fallen().get(it.who);
                    cost += Math.hypot(chart.px(f.x()) - p[0], chart.pz(f.z()) - p[1]);
                }
            }
            if (cost < least) { least = cost; best = out; }
        }
        return best;
    }
    private static double angle(Chart chart, Chart.Fallen f) { return Math.atan2(chart.pz(f.z()) - H / 2.0, chart.px(f.x()) - W / 2.0); }

    /** The point {@code s} along the ring, clockwise from its left end of the top. (The same way round as the angle above.) */
    private static float[] along(double s, float left, float right, float top, float foot) {
        float wide = right - left, tall = foot - top;
        if (s < wide) return new float[]{left + (float) s, top};
        s -= wide;
        if (s < tall) return new float[]{right, top + (float) s};
        s -= tall;
        if (s < wide) return new float[]{right - (float) s, foot};
        s -= wide;
        return new float[]{left, foot - (float) s};
    }

    /** A number from 0 to 1 that is always the same for the same two. */
    public static float hash(int a, int b) {
        int h = a * 374761393 + b * 668265263;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0x7FFFFFFF) / (float) 0x7FFFFFFF;
    }

    /**
     * Where something is shown that the sheet isn't drawn wide enough for ({@code at}): its own place, or, if that is off the sheet or
     * behind what is pinned up, as far that way from the middle as can be seen. The third number is 1 where it lies further on, else 0.
     */
    public static float[] toward(Chart chart, List<Pinned> pinned, BlockPos at) {
        float mx = W / 2F, my = H / 2F, dx = chart.px(at.getX()) - mx, dy = chart.pz(at.getZ()) - my, far = Math.max(1, (float) Math.hypot(dx, dy)), seen = 0;
        for (float d = 0; d <= far; d = d < far ? Math.min(far, d + 4) : d + 4) {
            float x = mx + dx / far * d, y = my + dy / far * d;
            if (x < 70 || x > W - 70 || y < 70 || y > H - 110 || pinned.stream().anyMatch(p -> Math.abs(p.x - x) < p.halfW() + 22 && Math.abs(p.y - y) < p.halfH() + 22)) break;
            seen = d;
        }
        return new float[]{mx + dx / far * seen, my + dy / far * seen, seen < far ? 1 : 0};
    }

    /** Whether {@code at} is on the sheet at all, clear of its border. */
    public static boolean shows(Chart chart, @Nullable BlockPos at) {
        if (at == null) return false;
        float x = chart.px(at.getX()), y = chart.pz(at.getZ());
        return x > 60 && x < W - 60 && y > 60 && y < H - 90;
    }
}
