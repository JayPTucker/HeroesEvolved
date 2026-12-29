package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.ClientShade;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The real outline of a body: it is drawn once more into nothing, with its own renderer, pose, armour and held things, and
 * the corners of every box are kept. Any light can then throw them flat ({@link Cast#thrown}). So a shadow is always its
 * owner's: a raised hand is raised, a sword is a sword, a phantom has wings, and a mob from another mod is itself.
 *
 * <p>Taken once a frame before anything is drawn ({@link #begin}, {@link #take}); a renderer that throws is left out for good.
 */
final class ShadeOutline {
    /** The boxes and flat pieces of one body, corners relative to its feet: {@code x, y, z} a corner. */
    static final class Cast {
        private final List<double[]> pieces = new ArrayList<>();
        /** The highest corner of any of them. */
        double top;
        boolean empty() { return pieces.isEmpty(); }
        /** For what gives one a body again ({@link ShadeFlesh#figure}). */
        List<double[]> pieces() { return pieces; }

        /**
         * The shape light lays on the ground: u across the way it falls, v along it, from the feet. {@code cot}: how far a
         * point falls for each block it is high; {@code spread}: how much wider it gets a block further out, by a lamp.
         */
        List<double[]> thrown(Vec3 along, double cot, double spread, double most) {
            List<double[]> out = new ArrayList<>(pieces.size());
            for (double[] p : pieces) {
                int n = p.length / 3;
                double[] flat = new double[n * 2];
                for (int i = 0; i < n; i++) {
                    double x = p[i * 3], y = Math.max(0, p[i * 3 + 1]), z = p[i * 3 + 2], v = Math.min(most, x * along.x + z * along.z + y * cot);
                    flat[i * 2] = (z * along.x - x * along.z) * (1 + spread * Math.max(0, v)); flat[i * 2 + 1] = v;
                }
                out.add(ShadeShapes.hull(flat, n));
            }
            return out;
        }
        /** The shape seen flat on, standing: u to the side of {@code facing}, v up. {@code high} stretches it. */
        List<double[]> standing(Vec3 facing, double high) {
            List<double[]> out = new ArrayList<>(pieces.size());
            for (double[] p : pieces) {
                int n = p.length / 3;
                double[] flat = new double[n * 2];
                for (int i = 0; i < n; i++) { flat[i * 2] = p[i * 3 + 2] * facing.x - p[i * 3] * facing.z; flat[i * 2 + 1] = p[i * 3 + 1] * high; }
                out.add(ShadeShapes.hull(flat, n));
            }
            return out;
        }
    }

    private static final int MOST = 520;
    private static final Map<Long, Cast> TAKEN = new HashMap<>();
    private static final Set<EntityType<?>> BROKEN = new HashSet<>();
    private static boolean taking;

    private ShadeOutline() {}

    /** A new frame: nothing taken yet. */
    static void begin() { TAKEN.clear(); }
    /** Whether a body is being drawn for its outline now: nothing else should learn from that where it is. */
    static boolean taking() { return taking; }

    /** The outline of {@code body} now, or null when it has none. Outside a drawing pass only: renderers may draw at once. */
    static Cast take(LivingEntity body, float partial) { return take(body, partial, 0); }
    /** The same with its gesture {@code ahead} ticks further on than it is: a Shade's shadow moves first. */
    static Cast take(LivingEntity body, float partial, float ahead) {
        long key = (long) body.getId() << 1 | (ahead > 0 ? 1 : 0);
        Cast known = TAKEN.get(key);
        if (known != null) return known;
        Cast cast = new Cast();
        if (!BROKEN.contains(body.getType())) try {
            taking = true;
            Runnable draw = () -> ClientShade.shown(() -> draw(body, partial, cast));
            if (ahead > 0) ClientArmPoseState.ahead(body.getId(), ahead, draw); else draw.run();
        } catch (RuntimeException broken) {
            BROKEN.add(body.getType());
            HeroesEvolved.LOGGER.warn("No outline can be taken of {}: it throws a plain shadow", body.getType(), broken);
        } finally { taking = false; }
        TAKEN.put(key, cast);
        return cast;
    }
    /** The outline {@code body} would have {@code age} ticks into {@code pose} (none: just standing there). Kept by whoever asks: {@link MimicFigures}. */
    static Cast as(LivingEntity body, float partial, com.jayptucker.heroesevolved.ability.ArmPose pose, float age) {
        Cast cast = new Cast();
        if (!BROKEN.contains(body.getType())) try {
            taking = true;
            ClientArmPoseState.as(body.getId(), pose, age, () -> ClientShade.shown(() -> draw(body, partial, cast)));
        } catch (RuntimeException broken) {
            BROKEN.add(body.getType());
            HeroesEvolved.LOGGER.warn("No outline can be taken of {}", body.getType(), broken);
        } finally { taking = false; }
        return cast;
    }
    /** What was taken this frame. */
    static Cast taken(int body, boolean ahead) { return TAKEN.get((long) body << 1 | (ahead ? 1 : 0)); }

    private static void draw(LivingEntity body, float partial, Cast into) {
        Taker taker = new Taker();
        Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(body).render(body, Mth.lerp(partial, body.yRotO, body.getYRot()), partial, new PoseStack(),
                type -> type.format() == DefaultVertexFormat.NEW_ENTITY ? taker : new Nothing(), LightTexture.FULL_BRIGHT);
        taker.into(into);
    }

    /** A place for whatever has no outline: glints, name tags, glows. */
    private static class Nothing implements VertexConsumer {
        @Override public VertexConsumer addVertex(float x, float y, float z) { return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setUv(float u, float v) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
    }

    private static final class Taker extends Nothing {
        private float[] at = new float[3 * 256];
        private int n;

        @Override public VertexConsumer addVertex(float x, float y, float z) {
            if (n >= MOST * 4) return this;
            if (n * 3 + 3 > at.length) at = java.util.Arrays.copyOf(at, at.length * 2);
            at[n * 3] = x; at[n * 3 + 1] = y; at[n++ * 3 + 2] = z;
            return this;
        }
        @Override public void addVertex(float x, float y, float z, int color, float u, float v, int overlay, int light, float nx, float ny, float nz) { addVertex(x, y, z); }

        /** A held thing: a flat picture is cut out along its pixels, or a sword's shadow would be a square card. */
        @Override public void putBulkData(PoseStack.Pose pose, BakedQuad quad, float[] brightness, float r, float g, float b, float a, int[] light, int overlay, boolean readAlpha) {
            int[] d = quad.getVertices();
            int stride = d.length / 4;
            Matrix4f m = pose.pose();
            Vector3f[] p = new Vector3f[4];
            float[] u = new float[4], v = new float[4];
            for (int i = 0; i < 4; i++) {
                p[i] = m.transformPosition(Float.intBitsToFloat(d[i * stride]), Float.intBitsToFloat(d[i * stride + 1]), Float.intBitsToFloat(d[i * stride + 2]), new Vector3f());
                u[i] = Float.intBitsToFloat(d[i * stride + 4]); v[i] = Float.intBitsToFloat(d[i * stride + 5]);
            }
            int[] runs = runs(quad.getSprite());
            if (runs == null) { for (Vector3f c : p) addVertex(c.x, c.y, c.z); return; }
            TextureAtlasSprite s = quad.getSprite();
            float wide = s.getU1() - s.getU0(), high = s.getV1() - s.getV0();
            float du1 = (u[1] - u[0]) / wide, dv1 = (v[1] - v[0]) / high, du2 = (u[3] - u[0]) / wide, dv2 = (v[3] - v[0]) / high, det = du1 * dv2 - du2 * dv1;
            // Its thin sides are inside the outline of its face.
            if (Math.abs(det) < .1F) return;
            float u0 = (u[0] - s.getU0()) / wide, v0 = (v[0] - s.getV0()) / high;
            for (int i = 0; i < runs.length; i += 3) for (int k = 0; k < 4; k++) {
                float x = runs[i + (k == 1 || k == 2 ? 2 : 1)] / (float) GRID - u0, y = (runs[i] + (k > 1 ? 1 : 0)) / (float) GRID - v0;
                float on = (x * dv2 - y * du2) / det, up = (y * du1 - x * dv1) / det;
                addVertex(p[0].x + (p[1].x - p[0].x) * on + (p[3].x - p[0].x) * up, p[0].y + (p[1].y - p[0].y) * on + (p[3].y - p[0].y) * up, p[0].z + (p[1].z - p[0].z) * on + (p[3].z - p[0].z) * up);
            }
        }

        private boolean same(int a, int b) { return Math.abs(at[a * 3] - at[b * 3]) + Math.abs(at[a * 3 + 1] - at[b * 3 + 1]) + Math.abs(at[a * 3 + 2] - at[b * 3 + 2]) < 2e-4F; }

        /** Six faces in a row with eight corners between them are a box; anything else goes in face by face. */
        void into(Cast cast) {
            int quads = n / 4;
            int[] own = new int[24];
            for (int q = 0; q < quads; ) {
                int took = 1, corners = 0;
                if (q + 6 <= quads) {
                    for (int i = 0; i < 24 && corners <= 8; i++) {
                        int c = q * 4 + i;
                        boolean seen = false;
                        for (int j = 0; j < corners && !seen; j++) seen = same(own[j], c);
                        if (!seen) { if (corners < 24) own[corners] = c; corners++; }
                    }
                    if (corners <= 8) took = 6;
                }
                if (took == 1) { corners = 4; for (int i = 0; i < 4; i++) own[i] = q * 4 + i; }
                double[] p = new double[corners * 3];
                for (int i = 0; i < corners; i++) for (int k = 0; k < 3; k++) p[i * 3 + k] = at[own[i] * 3 + k];
                for (int i = 0; i < corners; i++) cast.top = Math.max(cast.top, p[i * 3 + 1]);
                cast.pieces.add(p);
                q += took;
            }
        }
    }

    // ---- Flat pictures

    private static final int GRID = 16;
    private static final Map<SpriteContents, int[]> RUNS = new WeakHashMap<>();
    /** Where a picture has something in it: row, from, to, on a grid of sixteen. Null when all of it does. */
    private static int[] runs(TextureAtlasSprite sprite) {
        SpriteContents c = sprite.contents();
        int[] known = RUNS.get(c);
        if (known != null) return known.length == 0 ? null : known;
        List<Integer> out = new ArrayList<>();
        boolean whole = true;
        for (int y = 0; y < GRID; y++) {
            int from = -1;
            for (int x = 0; x <= GRID; x++) {
                boolean on = x < GRID && !c.isTransparent(0, x * c.width() / GRID, y * c.height() / GRID);
                whole &= on || x == GRID;
                if (on && from < 0) from = x;
                if (!on && from >= 0) { out.add(y); out.add(from); out.add(x); from = -1; }
            }
        }
        int[] runs = whole ? new int[0] : out.isEmpty() ? new int[]{0, 0, 0} : out.stream().mapToInt(i -> i).toArray();
        RUNS.put(c, runs);
        return runs.length == 0 ? null : runs;
    }
}
