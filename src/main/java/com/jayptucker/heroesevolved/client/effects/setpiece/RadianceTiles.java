package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.EffectShaders;
import com.jayptucker.heroesevolved.client.effects.setpiece.Radiance.Batch;
import com.jayptucker.heroesevolved.client.effects.setpiece.Radiance.Cloth;
import com.jayptucker.heroesevolved.compat.iris.IrisLink;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * {@link Radiance} under a shader pack. Iris skips any shader of ours while it draws the world, so each look in use is
 * drawn with our shader into a small texture of its own before the world is (once a frame, so it still boils and
 * streams), and the frame's shapes are then drawn with those through vanilla's {@code position_tex_color}, which the
 * pack keeps. A tile's lower half is the light and its upper half how much it covers: the cover is laid first, in black,
 * and the light added over it, which comes to the same thing as the shader's own blend. Dust is laid card by card instead.
 *
 * <p>There is no copy of the frame or its depth here, so glass keeps its lit rim and glints but bends nothing, marks on
 * the ground lie flat on it, and lamps are left to the pack's own bloom.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
final class RadianceTiles {
    private static final int SIZE = 256;
    /** One look in one colour. */
    private record Key(Cloth cloth, int tint, int how) {}
    private static final class Tile { TextureTarget target; float[] tint, how; long used; boolean baked; }
    private static final Map<Key, Tile> TILES = new HashMap<>();
    /** How far a strip runs before its tile turns back on itself, in blocks. */
    private static final float RUN = 6;

    private RadianceTiles() {}

    /** Draws what is in use into its tiles, before anything of the world. */
    @SubscribeEvent
    public static void bake(RenderFrameEvent.Pre event) {
        if (TILES.isEmpty() || Radiance.shader == null || Radiance.broken) return;
        Minecraft mc = Minecraft.getInstance();
        long now = System.currentTimeMillis();
        TILES.values().removeIf(t -> { if (now - t.used < 10_000 && IrisLink.shadersOn()) return false; if (t.target != null) t.target.destroyBuffers(); return true; });
        if (TILES.isEmpty() || mc.level == null) return;
        float clock = mc.level.getGameTime() % 24000 + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Matrix4f projection = RenderSystem.getProjectionMatrix();
        VertexSorting sorting = RenderSystem.getVertexSorting();
        RenderSystem.getModelViewStack().pushMatrix().identity();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(new Matrix4f(), VertexSorting.ORTHOGRAPHIC_Z);
        try {
            Radiance.patterns();
            RenderSystem.disableBlend(); RenderSystem.disableDepthTest(); RenderSystem.disableCull(); RenderSystem.depthMask(false);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            for (var e : TILES.entrySet()) {
                Tile t = e.getValue();
                if (now - t.used > 400 && t.baked) continue;
                if (t.target == null) {
                    t.target = new TextureTarget(SIZE, SIZE * 2, false, Minecraft.ON_OSX);
                    t.target.setFilterMode(GL11.GL_LINEAR);
                    GlStateManager._bindTexture(t.target.getColorTextureId());
                    GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL14.GL_MIRRORED_REPEAT);
                }
                // What a look leaves out is never written, so last frame's edge would stay there.
                t.target.setClearColor(0, 0, 0, 0);
                t.target.clear(Minecraft.ON_OSX);
                t.target.bindWrite(true);
                RenderSystem.setShader(() -> Radiance.shader);
                RenderSystem.setShaderTexture(0, Radiance.PATTERNS);
                var shader = Radiance.shader;
                shader.safeGetUniform("Cloth").set(e.getKey().cloth.ordinal());
                shader.safeGetUniform("Clock").set(clock);
                shader.safeGetUniform("Day").set(1F);
                shader.safeGetUniform("Flat").set(1);
                shader.safeGetUniform("ScreenSize").set((float) SIZE, (float) SIZE);
                for (int half = 0; half < 2; half++) {
                    shader.safeGetUniform("Half").set(half);
                    BufferUploader.drawWithShader(face(e.getKey().cloth, t, half));
                }
                t.baked = true;
            }
        } catch (RuntimeException failure) {
            Radiance.broken = true;
            HeroesEvolved.LOGGER.warn("Radiance could not bake its tiles and is now off", failure);
        } finally {
            RenderSystem.setProjectionMatrix(projection, sorting);
            RenderSystem.getModelViewStack().popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.depthMask(true); RenderSystem.enableDepthTest(); RenderSystem.enableCull();
            mc.getMainRenderTarget().bindWrite(true);
        }
    }

    /** The tile's quad for one half: x across, y up, with the look's own uv laid over it. */
    private static MeshData face(Cloth cloth, Tile t, int half) {
        BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, Radiance.FORMAT);
        float[][] at = {{-1, half - 1}, {1, half - 1}, {1, half}, {-1, half}}, uv = {{0, 0}, {1, 0}, {1, 1}, {0, 1}};
        for (int i = 0; i < 4; i++) {
            float x = uv[i][0], y = uv[i][1], u, v;
            switch (cloth) {
                case PLASMA -> { u = x * RUN; v = y * 2 - 1; }
                case COLUMN -> { u = y * 2 - 1; v = x * RUN; }
                case HALO -> { u = x; v = y * 2 - 1; }
                case VEIL -> { u = x * RUN; v = y; }
                case RAYS -> { u = x * 2 - 1; v = y; }
                case SPECTRUM -> { u = x; v = y; }
                default -> { u = x * 2 - 1; v = y * 2 - 1; }
            }
            out.addVertex(at[i][0], at[i][1], 0).setUv(u, v).setUv1(Math.round(t.how[0] * 256), Math.round(t.how[1] * 256))
                    .setUv2(Math.round(t.how[2] * 256), Math.round(t.how[3] * 256)).setColor(t.tint[0], t.tint[1], t.tint[2], 1).setNormal(0, 1, 0);
        }
        return out.buildOrThrow();
    }

    /** The frame's shapes with their tiles, in {@link Radiance}'s order. Whatever is new this frame is drawn from the next. */
    static void draw(Canvas c, List<Batch>[] queue) {
        float day = .12F + .8F * SunbornShapes.under(c), lift = EffectShaders.lift();
        for (Cloth cloth : new Cloth[] {Cloth.DUSK, Cloth.DRAIN, Cloth.SCAR, Cloth.RIFT, Cloth.FIELD, Cloth.CAUSTIC, Cloth.DUST, Cloth.STAR, Cloth.GLASS, Cloth.VEIL, Cloth.RAYS, Cloth.GLOW, Cloth.CORONA, Cloth.COLUMN, Cloth.HALO, Cloth.SPECTRUM, Cloth.PLASMA, Cloth.ECLIPSE}) {
            List<Batch> of = queue[cloth.ordinal()];
            if (of.isEmpty()) continue;
            if (cloth == Cloth.GLASS) { glass(c, of); continue; }
            boolean laid = cloth == Cloth.DUSK || cloth == Cloth.DRAIN || cloth == Cloth.SCAR || cloth == Cloth.RIFT || cloth == Cloth.FIELD || cloth == Cloth.CAUSTIC;
            boolean covers = laid || cloth == Cloth.STAR || cloth == Cloth.ECLIPSE;
            Map<Key, java.util.ArrayList<int[]>> groups = new LinkedHashMap<>();
            for (int b = 0; b < of.size(); b++) {
                Batch q = of.get(b);
                for (int k = 0; k + 3 < q.corners; k += laid ? 24 : 4) groups.computeIfAbsent(key(cloth, q.v, k * Radiance.STRIDE), x -> new java.util.ArrayList<>()).add(new int[] {b, k});
            }
            for (var g : groups.entrySet()) {
                Tile tile = TILES.get(g.getKey());
                if (tile == null) {
                    tile = new Tile();
                    int[] first = g.getValue().getFirst();
                    float[] v = of.get(first[0]).v;
                    int i = first[1] * Radiance.STRIDE;
                    tile.tint = paint(cloth, v, i);
                    tile.how = canon(cloth, v, i);
                    TILES.put(g.getKey(), tile);
                }
                tile.used = System.currentTimeMillis();
                if (!tile.baked) continue;
                RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
                RenderSystem.setShaderTexture(0, tile.target.getColorTextureId());
                RenderSystem.enableBlend();
                RenderSystem.setShaderColor(1, 1, 1, 1);
                RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
                if (cloth == Cloth.DUST) {
                    // Matter, many cards deep: each covers the last. All the cover and then all the light would add up to white.
                    RenderSystem.setShaderColor(lift, lift, lift, 1);
                    shapes(c, cloth, false, of, g.getValue(), false, 1);
                    continue;
                }
                shapes(c, cloth, laid, of, g.getValue(), true, covers || cloth == Cloth.VEIL ? 1 : day / .92F);
                // A pack blooms whatever is bright, and a curtain is many sheets deep.
                float held = lift * (cloth == Cloth.VEIL ? .40F : cloth == Cloth.FIELD ? .50F : 1);
                RenderSystem.setShaderColor(held, held, held, 1);
                RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
                shapes(c, cloth, laid, of, g.getValue(), false, 1);
                if (cloth == Cloth.VEIL) struck(of, g.getValue());
            }
        }
        RenderSystem.setShaderColor(lift, lift, lift, 1);
    }

    private static Key key(Cloth cloth, float[] v, int i) {
        float[] how = canon(cloth, v, i), tint = paint(cloth, v, i);
        return new Key(cloth, Math.round(tint[0] * 31) << 10 | Math.round(tint[1] * 31) << 5 | Math.round(tint[2] * 31),
                Math.round(how[0] * 4) * 31 * 31 * 31 + Math.round(how[1] * 12) * 31 * 31 + Math.round(how[2] * 4) * 31 + Math.round(how[3] * 4));
    }
    /** Its colour; for aurora, whose three numbers say how it hangs, only a few of each, so that a sky of it shares its tiles. */
    private static float[] paint(Cloth cloth, float[] v, int i) {
        float a = v[i + 9], b = v[i + 10], c = v[i + 11];
        return cloth == Cloth.VEIL ? new float[] {step(a, 4), step(b, 3), step(c, 6)} : cloth == Cloth.FIELD ? new float[] {step(a, 4), step(b, 6), step(c, 6)} : new float[] {a, b, c};
    }
    /** The look's four numbers, stepped so that a changing one does not ask for a new tile every frame. */
    private static float[] canon(Cloth cloth, float[] v, int i) {
        float a = v[i + 5], b = v[i + 6], c = v[i + 7], d = v[i + 8];
        return switch (cloth) {
            case GLOW -> new float[] {step(a, 2), .4F, 0, 0};
            case DUST -> new float[] {Math.floorMod((int) a, 4) + .3F, step(b, 3), 1, 0};
            case STAR -> new float[] {.3F, step(b, 4), step(c, 2), 1};
            case CORONA -> new float[] {.3F, step(b, 12), 1, 1};
            case PLASMA -> new float[] {.5F, step(b, 2), .3F, step(d, 2)};
            case RAYS -> new float[] {step(a, .5F), step(b, 2), 0, 0};
            case COLUMN -> new float[] {.5F, 1, .3F, 0};
            case HALO -> new float[] {step(a, 2), step(b, 2), 0, 0};
            case ECLIPSE -> new float[] {.3F, b, step(c, 12), step(d, 4)};
            case SPECTRUM -> new float[] {0, 1, 0, 0};
            case CAUSTIC -> new float[] {step(a, 5), 1, .3F, d};
            case SCAR -> new float[] {step(a, 5), 1, .3F, 0};
            case DRAIN -> new float[] {step(a, 2), step(b, 4), .3F, 0};
            case DUSK -> new float[] {step(a, 5), step(b, 3), .3F, 0};
            // A lane is baked lying along its tile, as wide for its length as it is.
            case FIELD -> new float[] {step(a, 10), b <= 0 ? 0 : 4 * Math.max(1, Math.round(12 * b / v[i + 3])) / 12F, .3F, 0};
            // The same; and a slice is baked pointing along it.
            case RIFT -> new float[] {step(a, 10), b == 0 ? 0 : b > 0 ? 4 * Math.max(1, Math.round(12 * b / v[i + 3])) / 12F : step(b, 12), Math.round(c < 1 ? 0 : Math.floor(c) * 4 / v[i + 3]) + .3F, 0};
            case VEIL -> new float[] {.3F, 0, 1, 0};
            default -> new float[4];
        };
    }
    private static float step(float v, float n) { return Math.round(v * n) / n; }

    private static void shapes(Canvas c, Cloth cloth, boolean laid, List<Batch> of, List<int[]> quads, boolean cover, float strength) {
        BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        float base = cover ? .5F : 0;
        for (int[] at : quads) {
            float[] v = of.get(at[0]).v;
            for (int k = 0; k < 4; k++) {
                int i = (at[1] + k) * Radiance.STRIDE;
                float x = v[i], y = v[i + 1], z = v[i + 2], u = v[i + 3], w = v[i + 4], a = v[i + 12];
                if (laid) {
                    // The box's middle, from its first corner; the mark lies flat there.
                    int o = at[1] * Radiance.STRIDE;
                    float r = v[o + 3], sx = k == 0 || k == 3 ? -1 : 1, sz = k < 2 ? -1 : 1;
                    x = v[o] - Math.signum(v[o + 13]) * r + sx * r; y = v[o + 1] - Math.signum(v[o + 14]) * v[o + 4] + .06F; z = v[o + 2] - Math.signum(v[o + 15]) * r + sz * r;
                    if (cloth == Cloth.FIELD && v[o + 6] > 0 || cloth == Cloth.RIFT) {
                        double turn = v[o + 8] / 16 * Math.PI * 2;
                        float mx = x - sx * r, mz = z - sz * r, cos = (float) Math.cos(turn), sin = (float) Math.sin(turn);
                        x = mx + r * (sx * cos - sz * sin); z = mz + r * (sx * sin + sz * cos);
                    }
                    u = sx; w = sz; a = v[o + 12] * (cloth == Cloth.CAUSTIC ? Math.min(1, v[o + 6]) : 1);
                }
                float s, t;
                switch (cloth) {
                    case PLASMA -> { s = u / RUN; t = w * .5F + .5F; }
                    case COLUMN -> { s = w / RUN; t = u * .5F + .5F; }
                    case HALO -> { s = u; t = w * .5F + .5F; }
                    case VEIL -> { s = (u / (float) Math.sqrt(Math.max(.12F, v[i + 7])) + v[i + 5] * 3.7F) / RUN; t = w; }
                    case RAYS -> { s = u * .5F + .5F; t = w; }
                    case SPECTRUM -> { s = u; t = w; }
                    default -> { s = u * .5F + .5F; t = w * .5F + .5F; }
                }
                t = base + .5F * Math.clamp(t, .004F, .996F);
                boolean whole = cover || cloth == Cloth.DUST;
                float lit = whole ? 1 : a;
                out.addVertex(x, y, z).setUv(s, t).setColor(lit, lit, lit, whole ? a * strength : 1);
            }
        }
        MeshData mesh = out.build();
        if (mesh != null) BufferUploader.drawWithShader(mesh);
    }

    /** Where a curtain has been struck, or light runs through it: pale from the hem up, over its tile. */
    private static void struck(List<Batch> of, List<int[]> quads) {
        BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int[] at : quads) {
            float[] v = of.get(at[0]).v;
            int o = at[1] * Radiance.STRIDE, s = Radiance.STRIDE;
            if (v[o + 6] + v[o + s + 6] + v[o + 2 * s + 6] + v[o + 3 * s + 6] < .05F) continue;
            for (int k = 0; k < 4; k++) {
                int i = o + k * s;
                float h = v[i + 4], lit = Math.min(1, v[i + 6] * .55F) * (float) Math.exp(-h * 3) * v[i + 12];
                out.addVertex(v[i], v[i + 1], v[i + 2]).setColor(AuroraShapes.SEAM[0], AuroraShapes.SEAM[1], AuroraShapes.SEAM[2], lit);
            }
        }
        MeshData mesh = out.build();
        if (mesh == null) return;
        RenderSystem.setShader(EffectShaders::positionColor);
        BufferUploader.drawWithShader(mesh);
    }

    /** Glass with nothing to bend: its lit rim and the sun in its face, worked out at each corner. */
    private static void glass(Canvas c, List<Batch> of) {
        RenderSystem.setShader(EffectShaders::positionColor);
        RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
        BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (Batch q : of) for (int k = 0; k < q.corners; k++) {
            int i = k * Radiance.STRIDE;
            float[] v = q.v;
            float d = (float) Math.sqrt(v[i] * v[i] + v[i + 1] * v[i + 1] + v[i + 2] * v[i + 2]) + 1e-4F, facing = Math.abs((v[i] * v[i + 13] + v[i + 1] * v[i + 14] + v[i + 2] * v[i + 15]) / d);
            float rim = Math.max((float) Math.pow(1 - facing, 2.6), .95F * (float) Math.pow(v[i + 3], 8)), a = v[i + 12] * (.1F + .9F * rim);
            out.addVertex(v[i], v[i + 1], v[i + 2]).setColor(v[i + 9], v[i + 10], v[i + 11], a);
        }
        MeshData mesh = out.build();
        if (mesh != null) BufferUploader.drawWithShader(mesh);
    }
}
