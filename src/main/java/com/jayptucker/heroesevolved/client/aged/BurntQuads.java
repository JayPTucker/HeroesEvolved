package com.jayptucker.heroesevolved.client.aged;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.Nowhere;
import com.jayptucker.heroesevolved.client.effects.Through;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * Armour that another mod draws itself (Mekanism's MekaSuit: a model of its own, on the blocks' textures, by a layer of its
 * own), burnt like any other. It has no texture that could be painted again ({@link SearedArmor}, {@link BurntBodies}), so
 * what it draws is taken on its way to be drawn, a face at a time: each corner is put back where it is on a body standing at
 * rest, the face is cut into squares as large as a pixel, and each square is left out or covered as the {@link Burn} says of
 * that spot. It knows nothing of any mod. If anything about a face is odd, that armour is drawn whole.
 */
public final class BurntQuads extends Through {
    /** What becomes of a spot on the body. */
    interface Burn {
        void at(Spot spot, Now to);
        /** How many squares to a block a face is cut into whose farthest corner is {@code r} from there: {@link #FINE} at the edge of a hole, {@link #COARSE} where the colour only changes slowly. */
        int per(float x, float y, float z, float r);
        /** The inside of it (argb), which nobody could see before there were holes in it; 0 while there are none. */
        int inside();
    }
    /** It isn't there at all; or what is over it (argb), in the light there is and in its own. */
    static final class Now {
        boolean gone; int over, lit;
        Now clear() { gone = false; over = lit = 0; return this; }
    }
    /** A spot on a body at rest, out to their left, up from the feet and behind them (blocks), and everything about it that never changes, so it is only worked out once. */
    static final class Spot {
        final float x, y, z, deep, mottle, h1, h2, h3;
        Spot(float x, float y, float z) {
            this.x = x; this.y = y; this.z = z;
            deep = SearedArmor.deep(x, y, z, Ageing.ragged(x + 7, y, z)); mottle = Ageing.mottle(x + 7, y, z);
            int i = Mth.floor(x * FINE) + Mth.floor(y * FINE) * 211 + Mth.floor(z * FINE) * 44521;
            h1 = Ageing.hash(301, i); h2 = Ageing.hash(302, i); h3 = Ageing.hash(303, i);
        }
    }
    static final int FINE = 32, PIXEL = 16, COARSE = 8;
    /** A baked face cut up: the middle of each square, and where it is coarse its corners too, for the colours to run into each other. */
    private record Face(int per, int wide, int high, Spot[] middles, Spot @Nullable [] corners) {}
    private static final Map<BakedQuad, Face> FACES = new IdentityHashMap<>();
    private static int idle;
    /** Every tick, from {@link SearedArmor}: lets them go once nobody burns. */
    static void tick() { if (++idle > 60 && !FACES.isEmpty()) FACES.clear(); }

    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    private static boolean broken;

    private final Burn burn;
    /** Whether what isn't armour at all (sparks, light) goes with it. */
    private final boolean all;
    private final Matrix4f[] on = new Matrix4f[6], back = new Matrix4f[6];
    private final List<Pen> pens = new ArrayList<>();
    private final Now now = new Now();
    /** What is over it, kept until the last of it has been drawn: another kind of buffer would end the one it is being drawn in. */
    private static float[] at = new float[15 << 8];
    private static int[] look = new int[5 << 8];
    private int covers;

    private BurntQuads(MultiBufferSource inner, Burn burn, boolean all, PoseStack pose, HumanoidModel<?> body) {
        super(inner);
        this.burn = burn; this.all = all;
        ModelPart[] limbs = {body.head, body.body, body.rightArm, body.leftArm, body.rightLeg, body.leftLeg};
        for (int i = 0; i < limbs.length; i++) {
            PoseStack to = new PoseStack();
            to.last().pose().set(pose.last().pose());
            limbs[i].translateAndRotate(to);
            on[i] = new Matrix4f(to.last().pose());
            var rest = limbs[i].getInitialPose();
            back[i] = new Matrix4f().translation(rest.x / 16, rest.y / 16, rest.z / 16).mul(new Matrix4f(on[i]).invert());
        }
    }

    /** What {@code layer} is to draw through while {@code e} burns ({@code mixin/BurntLayerMixin}, which calls {@link #finish} after it), or null as almost always. */
    public static @Nullable BurntQuads of(RenderLayer<?, ?> layer, LivingEntity e, PoseStack pose, MultiBufferSource buffers) {
        if (!(layer instanceof HumanoidArmorLayer<?, ?, ?>) || broken) return null;
        boolean burning = BurntBodies.busy();
        // (The game's own layer is burnt by its textures; only where one can't be read is a hole cut in it here.)
        if (burning ? layer.getClass() == HumanoidArmorLayer.class : !SearedArmor.on(e)) return null;
        if (!(layer.getParentModel() instanceof HumanoidModel<?> body)) return null;
        idle = 0;
        return burning ? new BurntQuads(BurntBodies.under(buffers), BurntBodies.BURN, true, pose, body) : new BurntQuads(buffers, SearedArmor.burn(e), false, pose, body);
    }

    @Override public VertexConsumer getBuffer(RenderType type) {
        flush();
        if (AgedSkin.ours(type)) return inner.getBuffer(type);
        boolean glint = type == RenderType.entityGlintDirect();
        if (!glint && type.format() != DefaultVertexFormat.NEW_ENTITY) return all ? new Nowhere() : inner.getBuffer(type);
        Pen pen = new Pen(inner.getBuffer(type), glint);
        pens.add(pen);
        return pen;
    }

    /** Draws the last of it, and what is over it. */
    public void finish() {
        flush();
        if (covers == 0) return;
        VertexConsumer out = inner.getBuffer(RenderType.entityTranslucentCull(WHITE));
        for (int c = 0; c < covers; c++) {
            int p = c * 15, l = c * 5;
            for (int i = 0; i < 4; i++) out.addVertex(at[p + i * 3], at[p + i * 3 + 1], at[p + i * 3 + 2], look[l + i], .5F, .5F, OverlayTexture.NO_OVERLAY, look[l + 4], at[p + 12], at[p + 13], at[p + 14]);
        }
        covers = 0;
    }

    private void flush() {
        for (Pen pen : pens) pen.end();
        // (Glint is asked for before what it is on, and written along with it, in a buffer of its own.)
        pens.removeIf(pen -> !pen.glint);
    }

    /** Which limb a face at {@code x, y, z} is on, when nothing says: the one it is nearest to. */
    private int nearest(float x, float y, float z) {
        int found = 1; float best = 1e9F;
        Vector3f v = new Vector3f();
        for (int i = 0; i < 6; i++) {
            back[i].transformPosition(x, y, z, v);
            float[] box = BOXES[i];
            float dx = Math.max(0, Math.max(box[0] - v.x * 16, v.x * 16 - box[3])), dy = Math.max(0, Math.max(box[1] - v.y * 16, v.y * 16 - box[4])), dz = Math.max(0, Math.max(box[2] - v.z * 16, v.z * 16 - box[5]));
            float d = dx * dx + dy * dy + dz * dz;
            if (d < best) { best = d; found = i; }
        }
        return found;
    }
    /** Head, body, right arm, left arm, right leg, left leg, on a body at rest (in pixels, y down from the neck). */
    private static final float[][] BOXES = {{-4, -8, -4, 4, 0, 4}, {-4, 0, -2, 4, 12, 2}, {-8, 0, -2, -4, 12, 2}, {4, 0, -2, 8, 12, 2}, {-4, 12, -2, 0, 24, 2}, {0, 12, -2, 4, 24, 2}};
    /** Which limb is being drawn: the one that stands as {@code pose} does. */
    private int limb(Matrix4fc pose) {
        int found = 1; float best = 1e9F;
        float[] a = pose.get(new float[16]), b = new float[16];
        for (int i = 0; i < 6; i++) {
            on[i].get(b);
            float d = 0;
            for (int k = 0; k < 16; k++) d += Math.abs(a[k] - b[k]);
            if (d < best) { best = d; found = i; }
        }
        return found;
    }

    private void cover(float[] corners, float nx, float ny, float nz, int a, int b, int c, int d, int light) {
        if ((a | b | c | d) >>> 24 == 0) return;
        if ((covers + 1) * 15 > at.length) { at = Arrays.copyOf(at, at.length * 2); look = Arrays.copyOf(look, look.length * 2); }
        int p = covers * 15, l = covers * 5;
        // (A hair in front of what it is over.)
        for (int i = 0; i < 4; i++) { at[p + i * 3] = corners[i * 3] + nx * .0015F; at[p + i * 3 + 1] = corners[i * 3 + 1] + ny * .0015F; at[p + i * 3 + 2] = corners[i * 3 + 2] + nz * .0015F; }
        at[p + 12] = nx; at[p + 13] = ny; at[p + 14] = nz;
        look[l] = a; look[l + 1] = b; look[l + 2] = c; look[l + 3] = d; look[l + 4] = light;
        covers++;
    }

    /** Takes a face's four corners, and draws what is left of it. */
    private final class Pen implements VertexConsumer {
        private static final int WIDE = 8;
        private final VertexConsumer out;
        private final boolean glint;
        /** x, y, z, u, v, and the normal, of each corner; the last three the same for all of a flat face, or near enough. */
        private final float[] v = new float[4 * WIDE], rest = new float[12], cell = new float[12];
        private final int[] colour = new int[4], overlay = new int[4], light = new int[4];
        private final Vector3f to = new Vector3f();
        private int n, limb = -1;
        private @Nullable BakedQuad baked;
        Pen(VertexConsumer out, boolean glint) { this.out = out; this.glint = glint; Arrays.fill(colour, -1); }

        void end() {
            if (n == 4) {
                try { if (broken) whole(); else quad(); }
                catch (RuntimeException odd) {
                    broken = true;
                    HeroesEvolved.LOGGER.warn("Armour drawn by another mod can't be burnt here, and is left whole", odd);
                    whole();
                }
            }
            n = 0;
        }
        private void whole() { for (int i = 0; i < 4; i++) vertex(v[i * WIDE], v[i * WIDE + 1], v[i * WIDE + 2], i, v[i * WIDE + 3], v[i * WIDE + 4]); }
        private void vertex(float x, float y, float z, int i, float tu, float tv) { out.addVertex(x, y, z, colour[i], tu, tv, overlay[i], light[i], v[i * WIDE + 5], v[i * WIDE + 6], v[i * WIDE + 7]); }

        private void quad() {
            float cx = 0, cy = 0, cz = 0;
            for (int i = 0; i < 4; i++) { cx += v[i * WIDE] / 4; cy += v[i * WIDE + 1] / 4; cz += v[i * WIDE + 2] / 4; }
            Matrix4f back = BurntQuads.this.back[limb >= 0 ? limb : nearest(cx, cy, cz)];
            for (int i = 0; i < 4; i++) {
                back.transformPosition(v[i * WIDE], v[i * WIDE + 1], v[i * WIDE + 2], to);
                rest[i * 3] = to.x; rest[i * 3 + 1] = 1.5F - to.y; rest[i * 3 + 2] = to.z;
            }
            float mx = mid(rest, 0), my = mid(rest, 1), mz = mid(rest, 2), r = 0;
            for (int i = 0; i < 4; i++) r = Math.max(r, Mth.sqrt(Mth.square(rest[i * 3] - mx) + Mth.square(rest[i * 3 + 1] - my) + Mth.square(rest[i * 3 + 2] - mz)));
            Face face = face(burn.per(mx, my, mz, r));
            // (Everything is drawn from where the camera is, so only one side of it can be seen: what is over the other needn't be drawn.)
            boolean front = cx * v[5] + cy * v[6] + cz * v[7] <= 0;
            int wide = face.wide, high = face.high, inside = glint || front ? 0 : burn.inside();
            for (int j = 0; j < high; j++) {
                float t0 = (float) j / high, t1 = (j + 1F) / high;
                // (What is left of a row is drawn in as few pieces as there are holes in it.)
                int from = -1;
                for (int i = 0; i <= wide; i++) {
                    boolean gone = i == wide;
                    if (!gone) { burn.at(face.middles[j * wide + i], now.clear()); gone = now.gone; }
                    if (gone) {
                        if (from >= 0) piece((float) from / wide, (float) i / wide, t0, t1, inside);
                        from = -1;
                        continue;
                    }
                    if (from < 0) from = i;
                    int over = now.over, lit = now.lit;
                    if (glint || !front || (over | lit) >>> 24 == 0 && face.corners == null) continue;
                    cut((float) i / wide, (i + 1F) / wide, t0, t1);
                    if (face.corners == null) cover(cell, v[5], v[6], v[7], over, over, over, over, light[0]);
                    else {
                        int at = j * (wide + 1) + i;
                        cover(cell, v[5], v[6], v[7], over(face, at), over(face, at + 1), over(face, at + wide + 2), over(face, at + wide + 1), light[0]);
                    }
                    if (lit != 0) cover(cell, v[5] * 2, v[6] * 2, v[7] * 2, lit, lit, lit, lit, LightTexture.FULL_BRIGHT);
                }
            }
        }
        private int over(Face face, int corner) { burn.at(face.corners[corner], now.clear()); return now.over; }
        private Face face(int per) {
            Face known = baked == null ? null : FACES.get(baked);
            if (known != null && known.per == per) return known;
            int wide = Mth.clamp(Mth.ceil(Math.max(apart(0, 1), apart(3, 2)) * per - .05F), 1, 64), high = Mth.clamp(Mth.ceil(Math.max(apart(0, 3), apart(1, 2)) * per - .05F), 1, 64);
            Spot[] middles = new Spot[wide * high], corners = per == COARSE ? new Spot[(wide + 1) * (high + 1)] : null;
            for (int i = 0; i < middles.length; i++) middles[i] = spot((i % wide + .5F) / wide, (i / wide + .5F) / high);
            if (corners != null) for (int i = 0; i < corners.length; i++) corners[i] = spot((float) (i % (wide + 1)) / wide, (float) (i / (wide + 1)) / high);
            Face made = new Face(per, wide, high, middles, corners);
            if (baked != null) { if (FACES.size() > 40_000) FACES.clear(); FACES.put(baked, made); }
            return made;
        }
        private Spot spot(float s, float t) { return new Spot(blend(rest, 3, 0, s, t), blend(rest, 3, 1, s, t), blend(rest, 3, 2, s, t)); }
        private void cut(float s0, float s1, float t0, float t1) {
            for (int k = 0; k < 4; k++) for (int c = 0; c < 3; c++) cell[k * 3 + c] = blend(v, WIDE, c, k == 0 || k == 3 ? s0 : s1, k < 2 ? t0 : t1);
        }
        /** A piece of the face itself, and its back: a model like this has none, and what is left of it would be gone from behind. */
        private void piece(float s0, float s1, float t0, float t1, int inside) {
            cut(s0, s1, t0, t1);
            for (int k = 0; k < 4; k++) {
                float s = k == 0 || k == 3 ? s0 : s1, t = k < 2 ? t0 : t1;
                vertex(cell[k * 3], cell[k * 3 + 1], cell[k * 3 + 2], k, blend(v, WIDE, 3, s, t), blend(v, WIDE, 4, s, t));
            }
            if (inside == 0) return;
            for (int k = 0; k < 3; k++) { float was = cell[3 + k]; cell[3 + k] = cell[9 + k]; cell[9 + k] = was; }
            cover(cell, -v[5], -v[6], -v[7], inside, inside, inside, inside, light[0]);
        }
        private static float mid(float[] of, int c) { return (of[c] + of[c + 3] + of[c + 6] + of[c + 9]) / 4; }
        private float apart(int a, int b) { return Mth.sqrt(Mth.square(rest[a * 3] - rest[b * 3]) + Mth.square(rest[a * 3 + 1] - rest[b * 3 + 1]) + Mth.square(rest[a * 3 + 2] - rest[b * 3 + 2])); }
        private static float blend(float[] of, int wide, int c, float s, float t) { return (of[c] * (1 - s) + of[wide + c] * s) * (1 - t) + (of[wide * 3 + c] * (1 - s) + of[wide * 2 + c] * s) * t; }

        @Override public VertexConsumer addVertex(float x, float y, float z) {
            if (n == 4) end();
            v[n * WIDE] = x; v[n * WIDE + 1] = y; v[n * WIDE + 2] = z;
            n++;
            return this;
        }
        private int i() { return Math.max(0, n - 1); }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { colour[i()] = FastColor.ARGB32.color(a, r, g, b); return this; }
        @Override public VertexConsumer setUv(float tu, float tv) { v[i() * WIDE + 3] = tu; v[i() * WIDE + 4] = tv; return this; }
        @Override public VertexConsumer setUv1(int a, int b) { overlay[i()] = a & 0xFFFF | b << 16; return this; }
        @Override public VertexConsumer setUv2(int a, int b) { light[i()] = a & 0xFFFF | b << 16; return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { v[i() * WIDE + 5] = x; v[i() * WIDE + 6] = y; v[i() * WIDE + 7] = z; return this; }
        /** A baked face says which limb it is on. */
        @Override public void putBulkData(PoseStack.Pose pose, BakedQuad quad, float[] bright, float r, float g, float b, float a, int[] lights, int over, boolean read) {
            end();
            limb = limb(pose.pose());
            baked = quad;
            VertexConsumer.super.putBulkData(pose, quad, bright, r, g, b, a, lights, over, read);
            end();
            limb = -1;
            baked = null;
        }
    }
}
