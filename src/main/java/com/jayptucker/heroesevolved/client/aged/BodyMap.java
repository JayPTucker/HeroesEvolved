package com.jayptucker.heroesevolved.client.aged;

import com.jayptucker.heroesevolved.entropy.Place;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Where on a body each pixel of its texture is, for any model at all (vanilla's, this mod's, another mod's): the model is
 * drawn once, standing at rest, into a {@link Capture} that keeps its corners, and every pixel of the texture is given its
 * place on the body (hand, head, body, legs), where that is, and its own noise. {@link AgeLayer} then ages the pixels by
 * how far each is from where the edge began, which is why rust can creep up any mob from the spot it was touched.
 */
public final class BodyMap {
    private static final byte NONE = -1;
    /** Four corners as x (out to its left), y (up from the feet), z (behind it), u, v. */
    private record Quad(int place, float[] at) {}

    private static final Map<Model, List<Quad>> QUADS = new WeakHashMap<>();
    private static final Map<Model, Map<Integer, BodyMap>> MAPS = new WeakHashMap<>();

    public final int w, h;
    /** For each pixel its {@link Place}'s ordinal, or -1 where the texture isn't used. */
    final byte[] place;
    /** Its spot in blocks: out to the body's left, up from the feet, and behind it. */
    final float[] x, y, z;
    final float[] wob, mottle, h1, h2, h3;
    /** The body's height, half width and half depth. */
    float tall, half, deep, foot;
    private final float[][] middle = new float[4][];
    private final Map<Integer, float[]> sources = new HashMap<>();
    private final Map<Integer, Float> reaches = new HashMap<>();
    private final Map<Integer, int[]> prints = new HashMap<>();

    /** The map of {@code model} for a texture {@code w} by {@code h}; null if nothing could be read from it. */
    public static BodyMap of(Model model, int w, int h) {
        Map<Integer, BodyMap> sizes = MAPS.computeIfAbsent(model, m -> new HashMap<>());
        if (sizes.containsKey(w << 16 | h)) return sizes.get(w << 16 | h);
        BodyMap map = null;
        try {
            List<Quad> quads = QUADS.computeIfAbsent(model, BodyMap::read);
            if (!quads.isEmpty()) map = new BodyMap(quads, w, h);
        } catch (RuntimeException odd) {
            com.jayptucker.heroesevolved.HeroesEvolved.LOGGER.debug("No body map for {}", model.getClass(), odd);
        }
        sizes.put(w << 16 | h, map);
        return map;
    }

    private BodyMap(List<Quad> quads, int w, int h) {
        this.w = w; this.h = h;
        int n = w * h;
        place = new byte[n]; java.util.Arrays.fill(place, NONE);
        x = new float[n]; y = new float[n]; z = new float[n]; wob = new float[n]; mottle = new float[n]; h1 = new float[n]; h2 = new float[n]; h3 = new float[n];
        float top = -99, low = 99;
        for (Quad q : quads) for (int i = 0; i < 4; i++) {
            top = Math.max(top, q.at[i * 5 + 1]); low = Math.min(low, q.at[i * 5 + 1]);
            half = Math.max(half, Math.abs(q.at[i * 5])); deep = Math.max(deep, Math.abs(q.at[i * 5 + 2]));
        }
        tall = Math.max(.1F, top - low); foot = low;
        for (Quad q : quads) fill(q);
        for (int i = 0; i < n; i++) if (place[i] >= 0) {
            float[] c = middle[place[i]] == null ? middle[place[i]] = new float[4] : middle[place[i]];
            c[0] += x[i]; c[1] += y[i]; c[2] += z[i]; c[3]++;
        }
        for (float[] c : middle) if (c != null) { c[0] /= c[3]; c[1] /= c[3]; c[2] /= c[3]; }
    }

    private void fill(Quad q) {
        float[] a = q.at;
        float u0 = a[3] * w, v0 = a[4] * h, du1 = a[8] * w - u0, dv1 = a[9] * h - v0, du3 = a[18] * w - u0, dv3 = a[19] * h - v0, det = du1 * dv3 - du3 * dv1;
        if (Math.abs(det) < 1e-4F) return;
        float lowU = Math.min(Math.min(a[3], a[8]), Math.min(a[13], a[18])) * w, highU = Math.max(Math.max(a[3], a[8]), Math.max(a[13], a[18])) * w;
        float lowV = Math.min(Math.min(a[4], a[9]), Math.min(a[14], a[19])) * h, highV = Math.max(Math.max(a[4], a[9]), Math.max(a[14], a[19])) * h;
        for (int ty = Math.max(0, Mth.floor(lowV + .01F)); ty < Math.min(h, Mth.ceil(highV - .01F)); ty++)
            for (int tx = Math.max(0, Mth.floor(lowU + .01F)); tx < Math.min(w, Mth.ceil(highU - .01F)); tx++) {
                int i = ty * w + tx;
                if (place[i] >= 0) continue;
                float du = tx + .5F - u0, dv = ty + .5F - v0, s = (du * dv3 - du3 * dv) / det, t = (du1 * dv - du * dv1) / det;
                if (s < -.01F || s > 1.01F || t < -.01F || t > 1.01F) continue;
                place[i] = (byte) q.place;
                x[i] = a[0] + s * (a[5] - a[0]) + t * (a[15] - a[0]);
                y[i] = a[1] + s * (a[6] - a[1]) + t * (a[16] - a[1]) - foot;
                z[i] = a[2] + s * (a[7] - a[2]) + t * (a[17] - a[2]);
                wob[i] = Ageing.ragged(x[i] + 7, y[i], z[i]); mottle[i] = Ageing.mottle(x[i] + 7, y[i], z[i]);
                h1[i] = Ageing.hash(301, i); h2[i] = Ageing.hash(302, i); h3[i] = Ageing.hash(303, i);
            }
    }

    // ---- Where an edge begins, and how far it has to go

    /**
     * Where the edge starts on {@code at}: the print itself ({@code from} under 0; {@code back}: laid on its back;
     * {@code left}: on its left hand), or the nearest spot to the place it came from. {@code all}: the whole texture is
     * this one place (a piece of armour).
     */
    float[] source(int at, int from, boolean back, boolean left, boolean all) {
        int key = at | from + 1 << 3 | (back ? 64 : 0) | (left ? 128 : 0) | (all ? 256 : 0);
        return sources.computeIfAbsent(key, k -> {
            float[] want = from >= 0 && middle[from] != null ? middle[from] : switch (Place.ALL[at]) {
                case HOLDS -> new float[]{(left ? .75F : -.75F) * half, .42F * tall, -deep};
                case HEAD -> new float[]{.06F * half, .9F * tall, -deep};
                case CHEST -> new float[]{0, .63F * tall, back ? deep : -deep};
                case LEGS -> new float[]{-.25F * half, .2F * tall, -deep};
            };
            float best = 1e9F; float[] found = want.clone();
            for (int i = 0; i < place.length; i++) if (place[i] >= 0 && (all || place[i] == at)) {
                float d = sq(x[i] - want[0]) + sq(y[i] - want[1]) + sq(z[i] - want[2]);
                if (d < best) { best = d; found = new float[]{x[i], y[i], z[i]}; }
            }
            return found;
        });
    }
    /** How far off pixel {@code i} is from {@code from}; {@code both}: counted on both sides of the body alike. */
    float far(int i, float[] from, boolean both) {
        float dx = both ? Math.abs(x[i]) - Math.abs(from[0]) : x[i] - from[0];
        return Mth.sqrt(dx * dx + sq(y[i] - from[1]) + sq(z[i] - from[2]));
    }
    /** The farthest pixel of the place from there. */
    float reach(int at, int from, boolean back, boolean left, boolean all) {
        int key = at | from + 1 << 3 | (back ? 64 : 0) | (left ? 128 : 0) | (all ? 256 : 0);
        Float known = reaches.get(key);
        if (known != null) return known;
        float[] source = source(at, from, back, left, all);
        float most = .1F;
        for (int i = 0; i < place.length; i++) if (place[i] >= 0 && (all || place[i] == at)) most = Math.max(most, far(i, source, both(at, from)));
        reaches.put(key, most);
        return most;
    }
    static boolean both(int at, int from) { return from >= 0 || at == Place.LEGS.ordinal(); }

    /** The pixels (of this map, best made at twice the texture's size) the print itself covers. */
    int[] print(int at, boolean back, boolean left) {
        return prints.computeIfAbsent(at | (back ? 64 : 0) | (left ? 128 : 0), k -> {
            float[] on = source(at, -1, back, left, false);
            List<Integer> out = new ArrayList<>();
            for (int i = 0; i < place.length; i++) if (place[i] == at && Math.abs(z[i] - on[2]) < .035F && Ageing.inHand((x[i] - on[0]) * 32 * (left ? -1 : 1), (y[i] - on[1]) * 32)) out.add(i);
            return out.stream().mapToInt(Integer::intValue).toArray();
        });
    }
    boolean has(Place at) { return middle[at.ordinal()] != null; }
    private static float sq(float v) { return v * v; }

    // ---- Reading a model

    private static List<Quad> read(Model model) {
        List<Quad> out = new ArrayList<>();
        Capture pen = new Capture(out);
        if (model instanceof HumanoidModel<?> m) {
            Map<ModelPart, Place> parts = new LinkedHashMap<>();
            parts.put(m.head, Place.HEAD); parts.put(m.body, Place.CHEST);
            parts.put(m.rightArm, Place.HOLDS); parts.put(m.leftArm, Place.HOLDS); parts.put(m.rightLeg, Place.LEGS); parts.put(m.leftLeg, Place.LEGS);
            parts.put(m.hat, Place.HEAD);
            if (model instanceof PlayerModel<?> p) {
                parts.put(p.rightSleeve, Place.HOLDS); parts.put(p.leftSleeve, Place.HOLDS); parts.put(p.rightPants, Place.LEGS); parts.put(p.leftPants, Place.LEGS); parts.put(p.jacket, Place.CHEST);
            }
            for (var e : parts.entrySet()) {
                PartPose was = rest(e.getKey(), e.getValue() == Place.HOLDS || e.getValue() == Place.LEGS);
                try { e.getKey().visit(new PoseStack(), (pose, path, index, cube) -> cube.compile(pose, pen.of(e.getValue().ordinal()), 0, 0, -1)); }
                finally { e.getKey().loadPose(was); }
            }
        } else if (model instanceof HierarchicalModel<?> m) {
            Map<ModelPart, PartPose> was = new LinkedHashMap<>();
            m.root().getAllParts().forEach(part -> was.put(part, rest(part, true)));
            try { m.root().visit(new PoseStack(), (pose, path, index, cube) -> cube.compile(pose, pen.of(named(path)), 0, 0, -1)); }
            finally { was.forEach(ModelPart::loadPose); }
        } else model.renderToBuffer(new PoseStack(), pen.of(-1), 0, 0, -1);
        return placed(out);
    }
    /** Sets a part standing as it was made; a part made with no pose of its own ({@code or}) keeps the one it has. */
    private static PartPose rest(ModelPart part, boolean or) {
        PartPose was = part.storePose(), made = part.getInitialPose();
        if (!or || made.x != 0 || made.y != 0 || made.z != 0) part.resetPose();
        return was;
    }
    private static int named(String path) {
        String id = path.toLowerCase(Locale.ROOT);
        for (String s : new String[]{"arm", "hand", "wing", "claw", "pincer"}) if (id.contains(s)) return Place.HOLDS.ordinal();
        for (String s : new String[]{"leg", "foot", "feet"}) if (id.contains(s)) return Place.LEGS.ordinal();
        for (String s : new String[]{"head", "hat", "nose", "beak", "jaw", "skull", "mouth"}) if (id.contains(s)) return Place.HEAD.ordinal();
        return id.contains("body") || id.contains("chest") || id.contains("torso") ? Place.CHEST.ordinal() : -1;
    }
    /** What nothing named is sorted by where it is; a body with no arms uses its front legs. */
    private static List<Quad> placed(List<Quad> in) {
        float top = -99, low = 99, half = .01F, front = -.01F;
        for (Quad q : in) for (int i = 0; i < 4; i++) { top = Math.max(top, q.at[i * 5 + 1]); low = Math.min(low, q.at[i * 5 + 1]); half = Math.max(half, Math.abs(q.at[i * 5])); front = Math.min(front, q.at[i * 5 + 2]); }
        List<Quad> out = new ArrayList<>();
        boolean arms = false;
        for (Quad q : in) {
            int at = q.place;
            if (at < 0) {
                float[] c = centre(q);
                float up = (c[1] - low) / Math.max(.1F, top - low), wide = Math.abs(c[0]) / half, ahead = c[2] / front;
                at = (up > .8F || ahead > .55F && up > .4F ? Place.HEAD : up < .36F ? Place.LEGS : wide > .6F ? Place.HOLDS : Place.CHEST).ordinal();
            }
            arms |= at == Place.HOLDS.ordinal();
            out.add(at == q.place ? q : new Quad(at, q.at));
        }
        if (!arms) out.replaceAll(q -> q.place == Place.LEGS.ordinal() && centre(q)[2] < -.05F ? new Quad(Place.HOLDS.ordinal(), q.at) : q);
        return out;
    }
    private static float[] centre(Quad q) {
        float[] c = new float[3];
        for (int i = 0; i < 4; i++) for (int k = 0; k < 3; k++) c[k] += q.at[i * 5 + k] / 4;
        return c;
    }

    /** Keeps corners instead of drawing them. A model stands on y 1.5 with y down; here up is up. */
    private static final class Capture implements VertexConsumer {
        private final List<Quad> out;
        private int place, n;
        private float[] at = new float[20];
        Capture(List<Quad> out) { this.out = out; }
        Capture of(int place) { this.place = place; return this; }
        @Override public VertexConsumer addVertex(float x, float y, float z) { at[n * 5] = x; at[n * 5 + 1] = 1.5F - y; at[n * 5 + 2] = z; return this; }
        @Override public VertexConsumer setUv(float u, float v) {
            at[n * 5 + 3] = u; at[n * 5 + 4] = v;
            if (++n == 4) { out.add(new Quad(place, at)); at = new float[20]; n = 0; }
            return this;
        }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    }
}
