package com.jayptucker.heroesevolved.render;

import com.jayptucker.heroesevolved.client.effects.EffectShaders;
import com.jayptucker.heroesevolved.flare.StrikeGeometry;
import com.jayptucker.heroesevolved.mimicry.MimicColors;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * The light that strikes the new world's sun, seen from the ground ({@link StrikeGeometry}): the beam of the crossing's film
 * ({@code client/effects/setpiece/DriftSunArt}), twenty powers' colours wound round a white heart, coming over from behind and
 * narrowing away until all of it goes in at the one place. It is a straight line through the sky with the eye beside it, so it is
 * as wide as the sky overhead and a thread at the sun, with nothing made up about either.
 *
 * <p>Drawn by {@link FlareSkyRenderer} in the sun's own frame: the sun along y, the top of the sky toward {@code side} of z.</p>
 */
final class StrikeSky {
    private static final int GIFTS = 20, STEPS = 72;
    /** How thick it is, its heart, and one of its strands, in heights; and how far round it a strand goes for each doubling of the way. */
    private static final float THICK = .24F, HEART = .085F, STRAND = .05F, WINDS = 1.9F;
    /** How far over to the wound's side it passes: straight down the middle of the sky, it only looked like a pole. */
    private static final float LEAN = -34 * Mth.DEG_TO_RAD;
    /** Sparks torn off it on the way. */
    private static final int SPARKS = 90;
    private static final float[] WHITE = {1, 1, .97F}, WARM = {1, .93F, .74F}, DARK = {.05F, .06F, .16F};

    private StrikeSky() {}

    /**
     * All of it at {@code t}. {@code wx}, {@code wz}: where on the sky it goes in, from the sun's middle; {@code side}: which way the top of
     * the sky lies; {@code seen}: how much of the sky shows; {@code light}: how many times brighter than plain it is laid (a shader pack).
     */
    static void draw(Matrix4f m, float t, float wx, float wz, float side, float seen, boolean pack) {
        if (!StrikeGeometry.flies(t) || seen <= .01F) return;
        float from = StrikeGeometry.tail(t), to = StrikeGeometry.front(t);
        if (to - from < .02F) return;
        Vector3f over = new Vector3f(Mth.sin(LEAN), 0, Mth.cos(LEAN) * (side < 0 ? -1 : 1)), across = new Vector3f(over).cross(0, 1, 0);
        // It ends in the wound, not the sun's middle: the line is turned that little.
        Vector3f way = new Vector3f(wx / FlareSkyRenderer.SKY_DISTANCE, 1, wz / FlareSkyRenderer.SKY_DISTANCE);
        Line line = new Line(m, over, across, way, t);
        RenderSystem.setShader(EffectShaders::positionColor);
        RenderSystem.defaultBlendFunc();
        BufferBuilder buf = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        line.buf = buf;
        // The sky goes dark along it first: on plain blue every colour in it came out pastel.
        line.ribbon(from, to, 0, 0, THICK * 3.1F, DARK, .5F * seen, false);
        for (int i = 0; i < GIFTS; i++) line.strand(from, to, i, true, seen);
        line.ribbon(from, to, 0, 0, HEART * 3.4F, WARM, .6F * seen, false);
        line.ribbon(from, to, 0, 0, HEART, WHITE, seen, true);
        for (int i = 0; i < GIFTS; i++) line.strand(from, to, i, false, seen);
        for (int i = 0; i < SPARKS; i++) line.spark(from, to, i, seen);
        flush(buf);
        // Its light on the air, added.
        FlareSkyRenderer.additive();
        buf = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        line.buf = buf;
        line.ribbon(from, to, 0, 0, THICK * 2.6F, WARM, (pack ? .3F : .24F) * seen, false);
        line.ribbon(from, to, 0, 0, HEART * 2, WHITE, .5F * seen, false);
        line.head(to, seen);
        flush(buf);
        RenderSystem.defaultBlendFunc();
    }

    private static void flush(BufferBuilder buf) {
        MeshData mesh = buf.build();
        if (mesh != null) BufferUploader.drawWithShader(mesh);
    }

    private static float hash(int i, int of) { float x = Mth.sin(i * 127.1F + of * 311.7F) * 43758.547F; return x - Mth.floor(x); }

    /** The line it lies on, one height from the eye at its nearest. */
    private static final class Line {
        final Matrix4f m;
        final Vector3f over, across, way;
        final float t;
        BufferBuilder buf;

        Line(Matrix4f m, Vector3f over, Vector3f across, Vector3f way, float t) { this.m = m; this.over = over; this.across = across; this.way = way; this.t = t; }

        /** The {@code k}th of the points it is drawn through, closer together where it is nearest. */
        private static float along(float from, float to, float k) {
            // (By what the eye sees of it: even steps of the angle to it, not of its length.)
            return (float) Math.tan(Mth.lerp(k, Math.atan(from), Math.atan(to)));
        }
        /** Where on the sky what is {@code u} along it, and {@code up} and {@code out} from its middle, is seen; and in w how big a height is there. */
        private float[] at(float u, float up, float out) {
            // How far on it is toward the sun, it has come round onto the way to the wound.
            float x = over.x * (1 + up) + across.x * out + way.x * Math.max(0, u), y = u, z = over.z * (1 + up) + across.z * out + way.z * Math.max(0, u);
            float far = Mth.sqrt(x * x + y * y + z * z), s = FlareSkyRenderer.SKY_DISTANCE / far;
            return new float[] {x * s, y * s, z * s, s};
        }
        private void v(float[] p, float[] n, float w, float[] c, float a) { buf.addVertex(m, p[0] + n[0] * w, p[1] + n[1] * w, p[2] + n[2] * w).setColor(c[0], c[1], c[2], Mth.clamp(a, 0, 1)); }

        /** A band of it, soft at both sides ({@code hard}: only just), through the points {@code path} gives. */
        private void band(Path path, int steps, float[] c) {
            float[] p = null, n = null;
            float w = 0, a = 0;
            for (int k = 0; k <= steps; k++) {
                float[] q = path.at(k / (float) steps), next = path.at(Math.min(1, (k + 1) / (float) steps)), last = path.at(Math.max(0, (k - 1) / (float) steps));
                Vector3f go = new Vector3f(next[0] - last[0], next[1] - last[1], next[2] - last[2]), to = new Vector3f(q[0], q[1], q[2]);
                Vector3f side = go.cross(to);
                if (side.lengthSquared() < 1.0E-8F) continue;
                side.normalize();
                float[] m = {side.x, side.y, side.z};
                float qw = q[3], qa = q[4], in = q[5];
                if (p != null) {
                    // Out from the middle: all of it as far as {@code in} of the way, then away to nothing.
                    for (int s = -1; s <= 1; s += 2) {
                        v(p, n, 0, c, a); v(p, n, s * w * in, c, a); v(q, m, s * qw * in, c, qa);
                        v(p, n, 0, c, a); v(q, m, s * qw * in, c, qa); v(q, m, 0, c, qa);
                        v(p, n, s * w * in, c, a); v(p, n, s * w, c, 0); v(q, m, s * qw, c, 0);
                        v(p, n, s * w * in, c, a); v(q, m, s * qw, c, 0); v(q, m, s * qw * in, c, qa);
                    }
                }
                p = q; n = m; w = qw; a = qa;
            }
        }
        private interface Path { float[] at(float k); }

        /** How much of it there is by its ends: it comes to a point at the front, and thins away behind. */
        private float ends(float u, float from, float to) {
            float lead = Mth.clamp((to - u) / (.25F + .12F * Math.max(0, to)), 0, 1), rear = Mth.clamp((u - from) / (.3F + .3F * Math.max(0, from)), 0, 1);
            return Mth.sqrt(lead) * rear;
        }

        void ribbon(float from, float to, float up, float out, float wide, float[] c, float alpha, boolean hard) {
            band(k -> {
                float u = along(from, to, k), end = ends(u, from, to);
                float[] p = at(u, up, out);
                // Never under a pixel or two of the sky, however far off: it is seen all the way in.
                return new float[] {p[0], p[1], p[2], Math.max(hard ? .22F : .4F, wide * p[3] * (.4F + .6F * end)), alpha * end, hard ? .7F : .12F};
            }, STEPS, c);
        }

        /** One power's colour, wound round the heart: the half of it on the far side, or the near. */
        void strand(float from, float to, int i, boolean far, float seen) {
            int col = MimicColors.color(i);
            float[] c = {(col >> 16 & 255) / 255F, (col >> 8 & 255) / 255F, (col & 255) / 255F};
            float own = .55F + .45F * hash(i, 1), first = Mth.TWO_PI * i / GIFTS, spin = (i % 3 == 0 ? -1 : 1) * WINDS * (.7F + .6F * hash(i, 2));
            band(k -> {
                float u = along(from, to, k), end = ends(u, from, to), turn = first + spin * (float) Math.log1p(Math.abs(u) * 1.7F) * Math.signum(u) - t * .21F * Math.signum(spin);
                float r = THICK * own * (1 + .16F * Mth.sin(u * 2.3F + i * 1.7F - t * .5F));
                float up = r * Mth.sin(turn), out = r * Mth.cos(turn);
                float[] p = at(u, up, out);
                // Which side of the heart it is on, from the eye under it.
                boolean behind = up > 0;
                float a = behind == far ? Mth.clamp(Math.abs(Mth.sin(turn)) * 5, 0, 1) : 0;
                return new float[] {p[0], p[1], p[2], Math.max(.16F, STRAND * own * p[3] * (.5F + .5F * end)), (far ? .75F : 1) * a * end * seen, .45F};
            }, STEPS * 2, c);
        }

        /** A spark thrown off it, falling behind. */
        void spark(float from, float to, int i, float seen) {
            float life = frac(t * (.016F + .014F * hash(i, 3)) + hash(i, 4)), u = Mth.lerp((float) Math.pow(hash(i, 5), 1.6), -1.5F, Math.min(to, 14)) + life * 1.4F;
            if (u < from || u > to) return;
            float angle = Mth.TWO_PI * hash(i, 6), r = THICK * (.9F + 2.6F * life * (.4F + hash(i, 7))), a = Mth.sin(Mth.PI * life) * seen;
            int col = MimicColors.color(i % GIFTS);
            float[] c = {Mth.lerp(.45F, (col >> 16 & 255) / 255F, 1), Mth.lerp(.45F, (col >> 8 & 255) / 255F, 1), Mth.lerp(.45F, (col & 255) / 255F, 1)};
            float up = r * Mth.sin(angle), out = r * Mth.cos(angle), length = .1F + .25F * hash(i, 8);
            band(k -> {
                float[] p = at(u + length * k, up, out);
                return new float[] {p[0], p[1], p[2], Math.max(.1F, .008F * p[3]) * (.3F + .7F * k), a * k, .4F};
            }, 4, c);
        }

        /** Its front: a white point that whatever it passes over is lit by. */
        void head(float to, float seen) {
            float[] p = at(to, 0, 0);
            float size = Math.max(1.6F, .5F * p[3]);
            Vector3f o = new Vector3f(p[0], p[1], p[2]), a = new Vector3f(o).cross(0, 0, 1).normalize(), b = new Vector3f(o).cross(a).normalize();
            int round = 28;
            for (int ring = 0; ring < 5; ring++) {
                float r0 = size * ring / 5, r1 = size * (ring + 1) / 5, f0 = (float) Math.pow(1 - ring / 5F, 2.4) * seen, f1 = (float) Math.pow(1 - (ring + 1) / 5F, 2.4) * seen;
                for (int i = 0; i < round; i++) {
                    float x0 = Mth.TWO_PI * i / round, x1 = Mth.TWO_PI * (i + 1) / round;
                    q(o, a, b, x0, r0, f0); q(o, a, b, x0, r1, f1); q(o, a, b, x1, r1, f1);
                    q(o, a, b, x0, r0, f0); q(o, a, b, x1, r1, f1); q(o, a, b, x1, r0, f0);
                }
            }
        }
        private void q(Vector3f o, Vector3f a, Vector3f b, float turn, float r, float alpha) {
            float x = Mth.cos(turn) * r, y = Mth.sin(turn) * r;
            buf.addVertex(m, o.x + a.x * x + b.x * y, o.y + a.y * x + b.y * y, o.z + a.z * x + b.z * y).setColor(1, .97F, .86F, Mth.clamp(alpha, 0, 1));
        }
    }

    private static float frac(float x) { return x - Mth.floor(x); }
}
