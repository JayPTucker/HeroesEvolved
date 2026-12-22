import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Arrays;
import java.util.Random;

/**
 * Makes textures/effects/radiance.png, the one tiling texture the light shader (shaders/core/heroes_radiance) builds
 * everything from. Four unrelated patterns, one to a channel, every one of them seamless both ways:
 *
 *   red    granulation: the sun's boiling cells, bright in the middle with dark lanes between them
 *   green  soft cloud noise (six octaves)
 *   blue   caustics: a million rays really bent through a rippled surface and gathered on a floor, not drawn
 *   alpha  filaments: ridged, folded threads
 *
 * Run from the repository root: java tools/GenerateRadianceTexture.java
 */
public class GenerateRadianceTexture {
    static final int N = 512;

    public static void main(String[] args) throws Exception {
        float[] cells = granules(), cloud = cloud(4, 6, 11), web = caustics(), threads = threads();
        level(cells, .01, .995); level(cloud, .005, .995); level(web, 0, .996); level(threads, .02, .995);
        BufferedImage out = new BufferedImage(N, N, BufferedImage.TYPE_INT_ARGB);
        for (int i = 0; i < N * N; i++)
            out.setRGB(i % N, i / N, b(threads[i]) << 24 | b(cells[i]) << 16 | b(cloud[i]) << 8 | b(web[i]));
        File to = new File(args.length > 0 ? args[0] : "src/main/resources/assets/heroesevolved/textures/effects/radiance.png");
        ImageIO.write(out, "png", to);
        System.out.println("wrote " + to + " " + to.length() / 1024 + " KB");
    }

    static int b(float v) { return Math.max(0, Math.min(255, Math.round(v * 255))); }

    /** Stretches a channel so the given share of it lies below 0 and above 1. */
    static void level(float[] v, double low, double high) {
        float[] s = v.clone();
        Arrays.sort(s);
        float a = s[(int) (low * (s.length - 1))], z = s[(int) (high * (s.length - 1))];
        for (int i = 0; i < v.length; i++) v[i] = Math.max(0, Math.min(1, (v[i] - a) / (z - a)));
    }

    // ---- noise

    static double hash(int x, int y, int seed) {
        long h = x * 374761393L + y * 668265263L + seed * 2147483647L * 31 + seed * 144269L;
        h = (h ^ (h >>> 13)) * 1274126177L;
        h ^= h >>> 16;
        return (h & 0xFFFFFF) / (double) 0x1000000;
    }

    /** Gradient noise with {@code period} cells across the tile, about -0.7 to 0.7. */
    static double noise(double x, double y, int period, int seed) {
        double px = x * period, py = y * period;
        int ix = (int) Math.floor(px), iy = (int) Math.floor(py);
        double fx = px - ix, fy = py - iy, u = fx * fx * fx * (fx * (fx * 6 - 15) + 10), v = fy * fy * fy * (fy * (fy * 6 - 15) + 10);
        double a = grad(ix, iy, fx, fy, period, seed), b = grad(ix + 1, iy, fx - 1, fy, period, seed),
                c = grad(ix, iy + 1, fx, fy - 1, period, seed), d = grad(ix + 1, iy + 1, fx - 1, fy - 1, period, seed);
        return a + (b - a) * u + (c - a) * v + (a - b - c + d) * u * v;
    }
    static double grad(int ix, int iy, double fx, double fy, int period, int seed) {
        double t = hash(Math.floorMod(ix, period), Math.floorMod(iy, period), seed) * Math.PI * 2;
        return Math.cos(t) * fx + Math.sin(t) * fy;
    }
    static double fbm(double x, double y, int period, int octaves, int seed) {
        double sum = 0, amp = .5;
        for (int o = 0; o < octaves; o++) { sum += amp * noise(x, y, period << o, seed + o * 17); amp *= .52; }
        return sum;
    }
    static float[] cloud(int period, int octaves, int seed) {
        float[] v = new float[N * N];
        for (int i = 0; i < v.length; i++) v[i] = (float) fbm((i % N) / (double) N, (i / N) / (double) N, period, octaves, seed);
        return v;
    }

    // ---- red: granulation

    static float[] granules() {
        int cells = 18;
        float[] v = new float[N * N];
        for (int i = 0; i < v.length; i++) {
            double x = (i % N) / (double) N, y = (i / N) / (double) N;
            // Real granules are lumpy, not round: the plane is folded a little before it is cut into cells.
            double wx = x + .012 * noise(x, y, 14, 3), wy = y + .012 * noise(x, y, 14, 4);
            double px = wx * cells, py = wy * cells;
            int cx = (int) Math.floor(px), cy = (int) Math.floor(py);
            double f1 = 9, f2 = 9, bright = 0;
            for (int oy = -2; oy <= 2; oy++) for (int ox = -2; ox <= 2; ox++) {
                int gx = cx + ox, gy = cy + oy, mx = Math.floorMod(gx, cells), my = Math.floorMod(gy, cells);
                double dx = gx + .12 + .76 * hash(mx, my, 1) - px, dy = gy + .12 + .76 * hash(mx, my, 2) - py, d = Math.sqrt(dx * dx + dy * dy);
                if (d < f1) { f2 = f1; f1 = d; bright = hash(mx, my, 5); } else if (d < f2) f2 = d;
            }
            double lane = smooth(0, .42, f2 - f1), body = .62 + .38 * bright;
            v[i] = (float) (lane * body * (1 - .22 * f1) + .16 * noise(x, y, 40, 6) * lane + .05 * noise(x, y, 90, 7));
        }
        return v;
    }
    static double smooth(double a, double b, double x) { x = Math.max(0, Math.min(1, (x - a) / (b - a))); return x * x * (3 - 2 * x); }

    // ---- blue: caustics

    /** Rays falling straight down through a rippled surface, each bent by the slope where it goes in, added up where it lands. */
    static float[] caustics() {
        Random random = new Random(20261222);
        int waves = 46;
        double[] kx = new double[waves], ky = new double[waves], amp = new double[waves], phase = new double[waves];
        for (int w = 0; w < waves; w++) {
            double turn = random.nextDouble() * Math.PI * 2, k = 2.2 + 8 * Math.pow(random.nextDouble(), 1.4);
            kx[w] = Math.round(Math.cos(turn) * k); ky[w] = Math.round(Math.sin(turn) * k);
            double len = Math.max(1, Math.hypot(kx[w], ky[w]));
            amp[w] = Math.pow(len, -1.75); phase[w] = random.nextDouble() * Math.PI * 2;
        }
        int rays = 2600;
        double deep = .0115;
        float[] v = new float[N * N];
        for (int j = 0; j < rays; j++) for (int i = 0; i < rays; i++) {
            double x = (i + .5) / rays, y = (j + .5) / rays, sx = 0, sy = 0;
            for (int w = 0; w < waves; w++) {
                double s = Math.cos(2 * Math.PI * (kx[w] * x + ky[w] * y) + phase[w]) * amp[w];
                sx += s * kx[w]; sy += s * ky[w];
            }
            double px = (x + deep * sx) * N - .5, py = (y + deep * sy) * N - .5;
            int ix = (int) Math.floor(px), iy = (int) Math.floor(py);
            float fx = (float) (px - ix), fy = (float) (py - iy);
            add(v, ix, iy, (1 - fx) * (1 - fy)); add(v, ix + 1, iy, fx * (1 - fy)); add(v, ix, iy + 1, (1 - fx) * fy); add(v, ix + 1, iy + 1, fx * fy);
        }
        float even = rays * (float) rays / (N * N);
        for (int i = 0; i < v.length; i++) v[i] = (float) Math.pow(v[i] / even, .8);
        return v;
    }
    static void add(float[] v, int x, int y, float a) { v[Math.floorMod(y, N) * N + Math.floorMod(x, N)] += a; }

    // ---- alpha: filaments

    static float[] threads() {
        float[] v = new float[N * N];
        for (int i = 0; i < v.length; i++) {
            double x = (i % N) / (double) N, y = (i / N) / (double) N;
            double wx = x + .05 * fbm(x, y, 3, 3, 31), wy = y + .05 * fbm(x, y, 3, 3, 37), sum = 0, amp = .55, keep = 1;
            for (int o = 0; o < 5; o++) {
                double r = 1 - Math.min(1, Math.abs(noise(wx, wy, 5 << o, 41 + o)) * 2.4);
                r *= r * keep;
                sum += r * amp; keep = Math.min(1, r * 1.8); amp *= .56;
            }
            v[i] = (float) sum;
        }
        return v;
    }
}
