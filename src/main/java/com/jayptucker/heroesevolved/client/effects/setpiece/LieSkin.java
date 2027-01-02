package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.Through;
import com.jayptucker.heroesevolved.client.effects.setpiece.MirageShapes.Box;
import com.jayptucker.heroesevolved.client.effects.setpiece.MirageShapes.Cut;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.animal.WolfVariants;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Matrix3f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Real models and real blocks as lies: the game's own wolf in its own coat, a wall of the very stone it stands beside, a
 * player in their own skin. Whatever is drawn goes through a {@link Knife}, which cuts every face at level heights and
 * slides each slice as {@link MirageShapes#stand} says; it can also keep the faces as see-through {@link Pane}s, for
 * the side that knows it's a lie, and lay them upside down in the pool at its feet ({@link Pool}).
 */
public final class LieSkin {
    private LieSkin() {}

    // ---- Panes: textured and see-through, drawn when the soft pass is down

    private static final class Pane {
        final ResourceLocation sheet;
        final float[] at, uv, alpha;
        final float r, g, b;
        final double far;
        Pane(ResourceLocation sheet, float[] at, float[] uv, float r, float g, float b, float[] alpha, double far) { this.sheet = sheet; this.at = at; this.uv = uv; this.r = r; this.g = g; this.b = b; this.alpha = alpha; this.far = far; }
    }
    private static final int MOST = 9000;
    /** What lies on the ground, and what stands on it: the first is always behind the second. */
    private static final List<Pane> LAID = new ArrayList<>(), STANDING = new ArrayList<>();

    static void laid(ResourceLocation sheet, float[] at, float[] uv, float r, float g, float b, float[] alpha, double far) { if (LAID.size() < MOST) LAID.add(new Pane(sheet, at, uv, r, g, b, alpha, far)); }

    /** Draws what this frame kept, back to front. Called once the soft pass's mesh is down, in its blend. */
    static void panes() {
        if (LAID.isEmpty() && STANDING.isEmpty()) return;
        try {
            RenderSystem.setShader(net.minecraft.client.renderer.GameRenderer::getPositionTexColorShader);
            for (List<Pane> all : List.of(LAID, STANDING)) {
                all.sort(Comparator.comparingDouble((Pane p) -> p.far).reversed());
                int i = 0;
                while (i < all.size()) {
                    ResourceLocation sheet = all.get(i).sheet;
                    RenderSystem.setShaderTexture(0, sheet);
                    var out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                    for (; i < all.size() && all.get(i).sheet.equals(sheet); i++) {
                        Pane p = all.get(i);
                        for (int k = 0; k < 4; k++) out.addVertex(p.at[k * 3], p.at[k * 3 + 1], p.at[k * 3 + 2]).setUv(p.uv[k * 2], p.uv[k * 2 + 1]).setColor(p.r, p.g, p.b, p.alpha[k]);
                    }
                    MeshData mesh = out.build();
                    if (mesh != null) BufferUploader.drawWithShader(mesh);
                }
            }
        } catch (RuntimeException broken) {
            HeroesEvolved.LOGGER.warn("A Mirage's panes failed to draw", broken);
        } finally {
            LAID.clear(); STANDING.clear();
            RenderSystem.setShader(com.jayptucker.heroesevolved.client.effects.EffectShaders::positionColor);
        }
    }

    // ---- The knife

    /** Still water at somebody's feet, for {@link Knife#pool}. Everything from the camera. */
    record Pool(double x, double y, double z, double wide, double deep, double fx, double fz, float alpha, float t) {
        static Pool of(Canvas c, Vec3 at, double wide, double deep, float lay, float alpha, float t) {
            if (alpha <= .01F || c.cy - at.y < .3 || at.distanceToSqr(c.camera()) > 30 * 30) return null;
            Vec3 f = MirageShapes.ahead(lay);
            return new Pool(at.x - c.cx, at.y + .036 - c.cy, at.z - c.cz, wide, deep, f.x, f.z, alpha, t);
        }
    }

    private static final int X = 0, Y = 1, Z = 2, U = 3, V = 4, R = 5, G = 6, B = 7, A = 8, BLOCK = 9, SKY = 10, SIZE = 11;

    /** Takes a model's or a block's faces, four corners at a time, and hands them on in slices. */
    static final class Knife implements VertexConsumer {
        private final VertexConsumer out;
        private final ResourceLocation sheet;
        /** Its foot, from the camera; how high a slice is; and how each stands. */
        double low, high = 1;
        Cut[] cuts;
        /** More than none, and it is kept as panes this strong instead of being drawn. */
        float glass;
        /** Its colours have the light on each side in them already, as a block's have. */
        boolean shaded;
        /** Only follows the slices, with no colour to change: an enchantment's shine. */
        boolean foil;
        float daylight = 1;
        Pool pool;
        private final float[][] v = new float[4][SIZE];
        private int n, overlay = OverlayTexture.NO_OVERLAY;
        private float nx, ny = 1, nz;

        Knife(VertexConsumer out, ResourceLocation sheet) { this.out = out; this.sheet = sheet; }

        @Override public VertexConsumer addVertex(float x, float y, float z) { float[] c = v[n]; c[X] = x; c[Y] = y; c[Z] = z; c[R] = c[G] = c[B] = c[A] = 1; return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { float[] c = v[n]; c[R] = r / 255F; c[G] = g / 255F; c[B] = b / 255F; c[A] = a / 255F; return this; }
        @Override public VertexConsumer setUv(float u, float w) { v[n][U] = u; v[n][V] = w; return this; }
        @Override public VertexConsumer setUv1(int u, int w) { overlay = u & 0xFFFF | w << 16; return this; }
        @Override public VertexConsumer setUv2(int u, int w) { v[n][BLOCK] = u; v[n][SKY] = w; return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) {
            nx = x; ny = y; nz = z;
            if (++n == 4) { n = 0; face(); }
            return this;
        }

        private void face() {
            if (pool != null) lay();
            if (cuts == null) { hand(v, 4, null); return; }
            float lo = Math.min(Math.min(v[0][Y], v[1][Y]), Math.min(v[2][Y], v[3][Y])), hi = Math.max(Math.max(v[0][Y], v[1][Y]), Math.max(v[2][Y], v[3][Y]));
            int last = cuts.length - 1, i0 = Math.clamp(Mth.floor((lo - low) / high + 1e-3), 0, last), i1 = Math.clamp(Mth.floor((hi - low) / high - 1e-3), i0, last);
            for (int i = i0; i <= i1; i++) {
                Cut s = cuts[i];
                if (!s.there) continue;
                float[][] poly = v;
                int count = 4;
                if (i > i0) { count = clip(poly, count, (float) (low + i * high), 1, ONE); poly = ONE; }
                if (i < i1) { float[][] into = poly == ONE ? TWO : ONE; count = clip(poly, count, (float) (low + (i + 1) * high), -1, into); poly = into; }
                if (count >= 3) hand(poly, count, s);
            }
        }
        private static final float[][] ONE = new float[8][SIZE], TWO = new float[8][SIZE];
        private static int clip(float[][] in, int n, float y, int keep, float[][] out) {
            int m = 0;
            for (int i = 0; i < n; i++) {
                float[] a = in[i], b = in[(i + 1) % n];
                float da = keep * (a[Y] - y), db = keep * (b[Y] - y);
                if (da >= 0) System.arraycopy(a, 0, out[m++], 0, SIZE);
                if (da >= 0 != db >= 0) { float k = da / (da - db); float[] o = out[m++]; for (int q = 0; q < SIZE; q++) o[q] = a[q] + (b[q] - a[q]) * k; }
            }
            return m;
        }

        private float bright(float[] c) { return .16F + .84F * (float) Math.pow(Math.max(c[BLOCK] / 240F, c[SKY] / 240F * daylight), 1.4); }
        private float shade() { return shaded ? 1 : ny > .5F ? 1 : ny < -.5F ? .55F : .62F + .2F * Math.abs(nz); }

        /** One polygon on, as four-cornered faces. */
        private void hand(float[][] p, int count, Cut s) {
            float dx = s == null ? 0 : (float) s.x, dy = s == null ? 0 : (float) s.y, dz = s == null ? 0 : (float) s.z, k = s == null || foil ? 0 : s.share;
            float tr = 1, tg = 1, tb = 1;
            // Tint only ever darkens what it isn't, so it is lifted first: sand on grey fur is warm fur, not mud.
            if (k > 0) { tr = Mth.lerp(k, 1, s.tint[0] * 1.35F); tg = Mth.lerp(k, 1, s.tint[1] * 1.35F); tb = Mth.lerp(k, 1, s.tint[2] * 1.35F); }
            if (glass > 0) {
                if (nx * (p[0][X] + dx) + ny * (p[0][Y] + dy) + nz * (p[0][Z] + dz) >= 0 || STANDING.size() >= MOST) return;
                float light = bright(p[0]) * shade(), a = glass * (s == null ? 1 : s.alpha);
                for (int j = 1; j + 1 < count; j += 2) {
                    int[] q = {0, j, j + 1, Math.min(j + 2, count - 1)};
                    float[] at = new float[12], uv = new float[8];
                    double far = 0;
                    for (int i = 0; i < 4; i++) { float[] c = p[q[i]]; at[i * 3] = c[X] + dx; at[i * 3 + 1] = c[Y] + dy; at[i * 3 + 2] = c[Z] + dz; uv[i * 2] = c[U]; uv[i * 2 + 1] = c[V]; far += c[X] * c[X] + c[Y] * c[Y] + c[Z] * c[Z]; }
                    STANDING.add(new Pane(sheet, at, uv, Math.min(1, p[0][R] * light * tr), Math.min(1, p[0][G] * light * tg), Math.min(1, p[0][B] * light * tb), new float[]{a, a, a, a}, far));
                }
                return;
            }
            if (out == null) return;
            for (int j = 1; j + 1 < count; j += 2) for (int i : new int[]{0, j, j + 1, Math.min(j + 2, count - 1)}) {
                float[] c = p[i];
                out.addVertex(c[X] + dx, c[Y] + dy, c[Z] + dz).setColor(Math.min(1, c[R] * tr), Math.min(1, c[G] * tg), Math.min(1, c[B] * tb), c[A]).setUv(c[U], c[V]).setOverlay(overlay)
                        .setUv2((int) c[BLOCK], (int) c[SKY]).setNormal(nx, ny, nz);
            }
        }

        /** The same face as the eye would see it in the water at its feet. */
        private void lay() {
            if (sheet == null || foil || LAID.size() >= MOST) return;
            float[] mid = {(v[0][X] + v[2][X]) * .5F, (v[0][Y] + v[2][Y]) * .5F, (v[0][Z] + v[2][Z]) * .5F};
            // The eye, seen from under the water.
            if (nx * -mid[0] + ny * (2 * pool.y - mid[1]) + nz * -mid[2] <= 0) return;
            float[] at = new float[12], uv = new float[8], show = new float[4];
            float most = 0;
            for (int i = 0; i < 4; i++) {
                double up = Math.max(0, v[i][Y] - pool.y), k = -pool.y / (-pool.y + up);
                double x = v[i][X] * k + .05 * Math.sin(up * 5 + pool.t * .22) * Math.min(1, up), z = v[i][Z] * k;
                at[i * 3] = (float) x; at[i * 3 + 1] = (float) pool.y; at[i * 3 + 2] = (float) z;
                uv[i * 2] = v[i][U]; uv[i * 2 + 1] = v[i][V];
                double px = x - pool.x, pz = z - pool.z, r = Math.hypot((px * pool.fx + pz * pool.fz) / pool.deep, (pz * pool.fx - px * pool.fz) / pool.wide);
                most = Math.max(most, show[i] = pool.alpha * .74F * (1 - Canvas.smooth(.55F, .98F, (float) r)));
            }
            if (most < .02F) return;
            float light = bright(v[0]) * shade();
            double dy = mid[1] - 2 * pool.y;
            LAID.add(new Pane(sheet, at, uv, .16F + .84F * v[0][R] * light, .16F + .84F * v[0][G] * light, .18F + .82F * v[0][B] * light, show, mid[0] * mid[0] + dy * dy + mid[2] * mid[2]));
        }
    }

    private static final Map<RenderType, ResourceLocation> SHEETS = new HashMap<>();
    private static final Pattern SHEET = Pattern.compile("Optional\\[([a-z0-9_.-]+:[^\\]]+)\\]");
    /** Which texture a render type draws with: only its own words say so. Null when it has none. */
    static ResourceLocation sheet(RenderType type) {
        if (SHEETS.size() > 2000) SHEETS.clear();
        return SHEETS.computeIfAbsent(type, t -> { Matcher m = SHEET.matcher(t.toString()); return m.find() ? ResourceLocation.tryParse(m.group(1)) : null; });
    }

    /**
     * A body's own drawing, cut: its skin, armour, held things and their shine all follow the same slices. Its name, its
     * shadow and anything that isn't made of faces go through untouched. {@code pool} may be null.
     */
    static MultiBufferSource body(MultiBufferSource buffers, Cut[] cuts, double low, double high, Pool pool, float daylight) {
        return new Through(buffers) { @Override public VertexConsumer getBuffer(RenderType type) {
            VertexConsumer out = inner.getBuffer(type);
            boolean foil = type.format() == DefaultVertexFormat.POSITION_TEX;
            if (type.mode() != VertexFormat.Mode.QUADS || !foil && type.format() != DefaultVertexFormat.NEW_ENTITY) return out;
            ResourceLocation sheet = sheet(type);
            if (sheet != null && sheet.getPath().contains("misc/shadow")) return out;
            Knife k = new Knife(out, sheet);
            k.foil = foil; k.cuts = cuts; k.low = low; k.high = high; k.pool = pool; k.daylight = daylight;
            return k;
        } };
    }

    // ---- Beasts

    /** How one stands: {@code run} a phase and {@code gait} how much of a run, {@code crouch} head low and hackles up, {@code tip} nose up, {@code shake} its head. */
    record Beast(boolean cow, Vec3 at, float yaw, float size, float run, float gait, float crouch, float tip, float shake) {}

    private static ModelPart wolf, cow;
    private static final float[] GREY = Canvas.rgb(0x8D8A89), PALE = Canvas.rgb(0xC4BEB6), BROWN = Canvas.rgb(0x46382B), WHITE = Canvas.rgb(0xB9B2A8);

    /** The coat a wolf would wear here, with its teeth out. */
    static ResourceLocation coat(Level level, Vec3 at) {
        try { return WolfVariants.getSpawnVariant(level.registryAccess(), level.getBiome(BlockPos.containing(at))).value().angryTexture(); }
        catch (RuntimeException none) { return ResourceLocation.withDefaultNamespace("textures/entity/wolf/wolf_angry.png"); }
    }
    static final ResourceLocation HIDE = ResourceLocation.withDefaultNamespace("textures/entity/cow/cow.png");

    /** The model, posed. The next call poses the same one again. */
    private static ModelPart pose(Beast b) {
        var models = Minecraft.getInstance().getEntityModels();
        if (wolf == null) { wolf = models.bakeLayer(ModelLayers.WOLF); cow = models.bakeLayer(ModelLayers.COW); }
        ModelPart root = b.cow ? cow : wolf;
        root.getAllParts().forEach(ModelPart::resetPose);
        ModelPart head = root.getChild("head"), rh = root.getChild("right_hind_leg"), lh = root.getChild("left_hind_leg"), rf = root.getChild("right_front_leg"), lf = root.getChild("left_front_leg");
        float p = Mth.sin(b.run), q = Mth.sin(b.run + 2.1F), g = b.gait, c = b.crouch;
        if (b.cow) {
            head.xRot = .25F + .6F * c + .12F * p * g; head.y += 3 * c; head.zRot = b.shake;
            rf.xRot = .95F * p * g; lf.xRot = .8F * p * g; rh.xRot = -.95F * q * g; lh.xRot = -.8F * q * g;
        } else {
            head.y += 3.2F * c; head.xRot = .16F * c; head.zRot = b.shake;
            ModelPart mane = root.getChild("upper_body"), body = root.getChild("body"), tail = root.getChild("tail");
            mane.y += 1.5F * c; mane.xRot += .1F * c; body.y += .6F * c; body.xRot += .06F * c;
            tail.xRot = Mth.lerp(g, 1.35F, 1.72F); tail.y += .4F * c;
            rf.xRot = Mth.lerp(g, -.42F * c, 1.05F * p); lf.xRot = Mth.lerp(g, -.2F * c, .9F * p); rf.y += 1.1F * c * (1 - g); lf.y += .7F * c * (1 - g);
            rh.xRot = Mth.lerp(g, .22F * c, -1.05F * q); lh.xRot = Mth.lerp(g, .1F * c, -.9F * q);
        }
        return root;
    }
    private static void place(PoseStack pose, Vec3 eye, Beast b) {
        pose.translate(b.at.x - eye.x, b.at.y - eye.y, b.at.z - eye.z);
        pose.mulPose(Axis.YP.rotationDegrees(180 - b.yaw));
        if (b.tip != 0) { pose.translate(0, .55F * b.size, 0); pose.mulPose(Axis.XP.rotation(b.tip)); pose.translate(0, -.55F * b.size, 0); }
        pose.scale(-b.size, -b.size, b.size);
        pose.translate(0, -1.501F, 0);
    }
    /** Draws it, cut. */
    static void beast(Canvas c, Beast b, ResourceLocation coat, Cut[] cuts, double high, Pool pool, PoseStack pose, MultiBufferSource buffers) {
        ModelPart root = pose(b);
        Knife k = new Knife(buffers.getBuffer(RenderType.entityCutoutNoCull(coat)), coat);
        k.cuts = cuts; k.low = b.at.y - c.cy; k.high = high; k.pool = pool; k.daylight = c.daylight;
        pose.pushPose();
        place(pose, c.camera(), b);
        root.render(pose, k, LevelRenderer.getLightColor(c.level, BlockPos.containing(b.at.x, b.at.y + .6, b.at.z)), OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
    /** The same beast as plain boxes: what shows at its cut edges, and what rose runs up. */
    static List<Box> boxes(Beast b) {
        ModelPart root = pose(b);
        PoseStack pose = new PoseStack();
        place(pose, Vec3.ZERO, b);
        List<Box> out = new ArrayList<>();
        Vector3f mid = new Vector3f();
        root.visit(pose, (at, path, i, cube) -> {
            at.pose().transformPosition((cube.minX + cube.maxX) / 32F, (cube.minY + cube.maxY) / 32F, (cube.minZ + cube.maxZ) / 32F, mid);
            Matrix3f m = new Matrix3f(at.pose());
            double[] turn = {m.m00 / b.size, m.m10 / b.size, m.m20 / b.size, m.m01 / b.size, m.m11 / b.size, m.m21 / b.size, m.m02 / b.size, m.m12 / b.size, m.m22 / b.size};
            float[] col = b.cow ? path.contains("leg") || i > 0 ? WHITE : BROWN : path.contains("upper") || path.contains("leg") ? PALE : GREY;
            double s = b.size / 32;
            out.add(new Box(mid.x, mid.y, mid.z, (cube.maxX - cube.minX) * s, (cube.maxY - cube.minY) * s, (cube.maxZ - cube.minZ) * s, turn, col));
        });
        return out;
    }

    // ---- Blocks

    /** The world with some blocks in it that aren't there, so each is drawn just as a real one beside its neighbours would be. */
    static final class Shown implements BlockAndTintGetter {
        final Level level;
        final Map<BlockPos, BlockState> blocks;
        /** The lowest and highest of them. */
        final int low, high;
        Shown(Level level, Map<BlockPos, BlockState> blocks) {
            this.level = level; this.blocks = blocks;
            low = blocks.keySet().stream().mapToInt(BlockPos::getY).min().orElse(0); high = blocks.keySet().stream().mapToInt(BlockPos::getY).max().orElse(0) + 1;
        }
        @Override public float getShade(Direction side, boolean shade) { return level.getShade(side, shade); }
        @Override public LevelLightEngine getLightEngine() { return level.getLightEngine(); }
        @Override public int getBlockTint(BlockPos at, ColorResolver of) { return level.getBlockTint(at, of); }
        @Override public BlockEntity getBlockEntity(BlockPos at) { return null; }
        @Override public BlockState getBlockState(BlockPos at) { BlockState s = blocks.get(at); return s != null ? s : level.getBlockState(at); }
        @Override public FluidState getFluidState(BlockPos at) { return getBlockState(at).getFluidState(); }
        @Override public int getHeight() { return level.getHeight(); }
        @Override public int getMinBuildHeight() { return level.getMinBuildHeight(); }
    }

    /** How it is to be drawn: cut or whole ({@code cuts} null), see-through if {@code glass} is more than none, laid in a pool or not. */
    static void blocks(Canvas c, Shown shown, Cut[] cuts, double high, float glass, Pool pool, PoseStack pose, MultiBufferSource buffers) {
        var renderer = Minecraft.getInstance().getBlockRenderer();
        RandomSource random = RandomSource.create();
        Knife k = new Knife(glass > 0 ? null : buffers.getBuffer(RenderType.cutoutMipped()), TextureAtlas.LOCATION_BLOCKS);
        k.cuts = cuts; k.low = shown.low - c.cy; k.high = high; k.glass = glass; k.pool = pool; k.shaded = true; k.daylight = c.daylight;
        for (var e : shown.blocks.entrySet()) {
            BlockState state = e.getValue();
            if (state.getRenderShape() != RenderShape.MODEL) continue;
            BlockPos at = e.getKey();
            pose.pushPose();
            // Over a real block, a hair above it.
            pose.translate(at.getX() - c.cx, at.getY() - c.cy + (shown.level.getBlockState(at).canBeReplaced() ? 0 : .012), at.getZ() - c.cz);
            var model = renderer.getBlockModel(state);
            for (RenderType type : model.getRenderTypes(state, random, ModelData.EMPTY))
                renderer.renderBatched(state, at, shown, pose, k, true, random, ModelData.EMPTY, type);
            pose.popPose();
        }
    }
}
