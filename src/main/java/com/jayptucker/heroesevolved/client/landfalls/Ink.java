package com.jayptucker.heroesevolved.client.landfalls;

/**
 * A sheet to draw on in memory, one ARGB number to a pixel: smooth lines, patches, and other sheets stamped on it turned and with a
 * shadow. {@link ChartPainter} paints the Navigator's wall with it, away from the game's own thread, and only the finished picture is
 * handed to the graphics card.
 */
final class Ink {
    final int w, h;
    final int[] px;

    Ink(int w, int h) { this.w = w; this.h = h; px = new int[w * h]; }

    static int rgb(int r, int g, int b) { return 0xFF000000 | clamp(r) << 16 | clamp(g) << 8 | clamp(b); }
    static int clamp(int v) { return v < 0 ? 0 : Math.min(v, 255); }
    static int mix(int a, int b, float k) {
        int ar = a >> 16 & 255, ag = a >> 8 & 255, ab = a & 255;
        return a & 0xFF000000 | (int) (ar + ((b >> 16 & 255) - ar) * k) << 16 | (int) (ag + ((b >> 8 & 255) - ag) * k) << 8 | (int) (ab + ((b & 255) - ab) * k);
    }
    static int times(int c, float k) { return c & 0xFF000000 | clamp((int) ((c >> 16 & 255) * k)) << 16 | clamp((int) ((c >> 8 & 255) * k)) << 8 | clamp((int) ((c & 255) * k)); }

    /** {@code color} (its own alpha counts) laid over a pixel with {@code k} of its strength. */
    void over(int x, int y, int color, float k) {
        if (x < 0 || y < 0 || x >= w || y >= h || k <= 0) return;
        float a = Math.min(1, k) * (color >>> 24) / 255F;
        if (a <= 0) return;
        int i = y * w + x, was = px[i], wa = was >>> 24;
        if (wa == 0) { px[i] = (int) (a * 255) << 24 | color & 0xFFFFFF; return; }
        float oa = a + wa / 255F * (1 - a), t = a / oa;
        px[i] = (int) (oa * 255 + .5F) << 24 | mix(was, color, t) & 0xFFFFFF;
    }

    void fill(int color) { java.util.Arrays.fill(px, color); }

    void rect(float x0, float y0, float x1, float y1, int color, float k) {
        for (int y = (int) Math.floor(y0); y < Math.ceil(y1); y++) {
            float cy = Math.min(y + 1, y1) - Math.max(y, y0);
            for (int x = (int) Math.floor(x0); x < Math.ceil(x1); x++) over(x, y, color, k * cy * (Math.min(x + 1, x1) - Math.max(x, x0)));
        }
    }

    /** A line with round ends. */
    void line(float x0, float y0, float x1, float y1, float wide, int color, float k) {
        float r = wide / 2, dx = x1 - x0, dy = y1 - y0, len = dx * dx + dy * dy;
        for (int y = (int) Math.floor(Math.min(y0, y1) - r - 1); y <= Math.max(y0, y1) + r + 1; y++)
            for (int x = (int) Math.floor(Math.min(x0, x1) - r - 1); x <= Math.max(x0, x1) + r + 1; x++) {
                float cx = x + .5F, cy = y + .5F, t = len == 0 ? 0 : Math.clamp(((cx - x0) * dx + (cy - y0) * dy) / len, 0F, 1F);
                float d = (float) Math.hypot(cx - x0 - t * dx, cy - y0 - t * dy);
                over(x, y, color, k * Math.clamp(r + .5F - d, 0F, 1F));
            }
    }

    void disc(float cx, float cy, float r, int color, float k) {
        for (int y = (int) Math.floor(cy - r - 1); y <= cy + r + 1; y++) for (int x = (int) Math.floor(cx - r - 1); x <= cx + r + 1; x++)
            over(x, y, color, k * Math.clamp(r + .5F - (float) Math.hypot(x + .5F - cx, y + .5F - cy), 0F, 1F));
    }
    void ring(float cx, float cy, float r, float wide, int color, float k) {
        for (int y = (int) Math.floor(cy - r - wide - 1); y <= cy + r + wide + 1; y++) for (int x = (int) Math.floor(cx - r - wide - 1); x <= cx + r + wide + 1; x++)
            over(x, y, color, k * Math.clamp(wide / 2 + .5F - Math.abs((float) Math.hypot(x + .5F - cx, y + .5F - cy) - r), 0F, 1F));
    }

    /** A ring as a hand draws one with a pencil: round one and a half times, never quite closing. */
    void circled(float cx, float cy, float rx, float ry, float wide, int color, float k, int seed) {
        float px = 0, py = 0;
        int steps = 54;
        for (int i = 0; i <= steps; i++) {
            float a = (float) (i * Math.PI * 2 * 1.55 / steps - 1.1), off = 1 + .05F * (float) Math.sin(a * 1.7 + seed) + .05F * i / steps;
            float x = cx + (float) Math.cos(a) * rx * off, y = cy + (float) Math.sin(a) * ry * off;
            if (i > 0) line(px, py, x, y, wide, color, k);
            px = x; py = y;
        }
    }

    /**
     * {@code sheet} (drawn at twice the size it is shown at) stamped with its middle at {@code cx, cy}, turned by {@code turn}, and
     * {@code size} times as large; {@code shadow} is how dark it is behind it.
     */
    void stamp(Ink sheet, float cx, float cy, float turn, float size, float shadow) {
        float cos = (float) Math.cos(turn), sin = (float) Math.sin(turn), half = 2 / size;
        float reach = (float) Math.hypot(sheet.w, sheet.h) / 2 / half + 10;
        if (shadow > 0) for (int y = (int) (cy - reach); y <= cy + reach; y++) for (int x = (int) (cx - reach); x <= cx + reach; x++) {
            // Its edge, softened, a little down and to the right of it: the lamp hangs up on the left.
            float dx = x + .5F - cx - 5, dy = y + .5F - cy - 7, u = Math.abs(dx * cos + dy * sin) - sheet.w / 2F / half, v = Math.abs(dy * cos - dx * sin) - sheet.h / 2F / half;
            float d = Math.max(u, v);
            if (d < 7) over(x, y, 0xFF140C06, shadow * Math.clamp((7 - d) / 13, 0F, 1F));
        }
        for (int y = (int) (cy - reach); y <= cy + reach; y++) for (int x = (int) (cx - reach); x <= cx + reach; x++) {
            // Four looks at each pixel, so that a turned edge and small letters stay smooth.
            float r = 0, g = 0, b = 0, a = 0;
            for (int s = 0; s < 4; s++) {
                float dx = x + .25F + .5F * (s & 1) - cx, dy = y + .25F + .5F * (s >> 1) - cy;
                float u = (dx * cos + dy * sin) * half + sheet.w / 2F, v = (dy * cos - dx * sin) * half + sheet.h / 2F;
                int c = sheet.at(u, v), ca = c >>> 24;
                r += (c >> 16 & 255) * ca; g += (c >> 8 & 255) * ca; b += (c & 255) * ca; a += ca;
            }
            if (a > 0) over(x, y, 0xFF000000 | (int) (r / a) << 16 | (int) (g / a) << 8 | (int) (b / a), a / 1020F);
        }
    }
    /** The pixel under a point, smoothly between its neighbours; nothing outside. */
    private int at(float u, float v) {
        int x = (int) Math.floor(u - .5F), y = (int) Math.floor(v - .5F);
        float fx = u - .5F - x, fy = v - .5F - y, r = 0, g = 0, b = 0, a = 0;
        for (int k = 0; k < 4; k++) {
            int xx = x + (k & 1), yy = y + (k >> 1);
            if (xx < 0 || yy < 0 || xx >= w || yy >= h) continue;
            int c = px[yy * w + xx];
            float m = ((k & 1) == 0 ? 1 - fx : fx) * (k >> 1 == 0 ? 1 - fy : fy) * (c >>> 24);
            r += (c >> 16 & 255) * m; g += (c >> 8 & 255) * m; b += (c & 255) * m; a += m;
        }
        return a <= 0 ? 0 : (int) a << 24 | (int) (r / a) << 16 | (int) (g / a) << 8 | (int) (b / a);
    }

    // ------------------------------------------------------------------ paper

    static float hash(int x, int y, int seed) { return com.jayptucker.heroesevolved.landfalls.ChartLayout.hash(x + 7919 * seed, y - 104729 * seed); }
    /** Soft noise from 0 to 1, a bump every {@code size} pixels or so. */
    static float noise(float x, float y, float size, int seed) {
        x /= size; y /= size;
        int ix = (int) Math.floor(x), iy = (int) Math.floor(y);
        float fx = x - ix, fy = y - iy;
        fx = fx * fx * (3 - 2 * fx); fy = fy * fy * (3 - 2 * fy);
        float a = hash(ix, iy, seed), b = hash(ix + 1, iy, seed), c = hash(ix, iy + 1, seed), d = hash(ix + 1, iy + 1, seed);
        return a + (b - a) * fx + (c - a + (a - b - c + d) * fx) * fy;
    }
    /** The same in three sizes at once. */
    static float cloud(float x, float y, float size, int seed) {
        return noise(x, y, size, seed) * .55F + noise(x, y, size / 2.3F, seed + 1) * .3F + noise(x, y, size / 5.1F, seed + 2) * .15F;
    }
}
