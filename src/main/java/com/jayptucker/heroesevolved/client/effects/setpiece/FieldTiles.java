package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.EffectShaders;
import com.jayptucker.heroesevolved.client.effects.setpiece.Radiance.Skin;
import com.jayptucker.heroesevolved.compat.iris.IrisLink;
import com.jayptucker.heroesevolved.forcefield.FieldGeometry.Shape;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * A force field's wall under a shader pack, where Iris skips a shader of ours in the world ({@link RadianceTiles} is the same for
 * everything else). Its net of lines is drawn into a tile that repeats every way, before the world is; the wall's mesh wears that
 * from three sides at once, each fading into the next where it turns, so it has no seam and no pole. The light at its edge, round
 * the beam and in its openings is worked out at each corner; where it meets the ground is found from the height of the land.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
final class FieldTiles {
    private static final int SIZE = 1024;
    /** How far across one tile is, in blocks. */
    private static final float TILE = 15;
    private record Key(int tint, int skins) {}
    private static final class Tile { TextureTarget light, cover; float[] tint; long used; boolean baked; }
    private static final Map<Key, Tile> TILES = new HashMap<>();

    /** Where a wall meets the land, found again now and then. */
    private record Foot(long at, Vec3[] line) {}
    private static final Map<Shape, Foot> FEET = new HashMap<>();

    private FieldTiles() {}

    @SubscribeEvent
    public static void bake(RenderFrameEvent.Pre event) {
        if (TILES.isEmpty() || Radiance.shader == null || Radiance.broken) return;
        Minecraft mc = Minecraft.getInstance();
        long now = System.currentTimeMillis();
        TILES.values().removeIf(t -> { if (now - t.used < 10_000 && IrisLink.shadersOn()) return false; if (t.light != null) { t.light.destroyBuffers(); t.cover.destroyBuffers(); } return true; });
        if (TILES.isEmpty() || mc.level == null) return;
        float clock = mc.level.getGameTime() % 24000 + event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Matrix4f projection = RenderSystem.getProjectionMatrix();
        VertexSorting sorting = RenderSystem.getVertexSorting();
        RenderSystem.getModelViewStack().pushMatrix().identity();
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(new Matrix4f(), VertexSorting.ORTHOGRAPHIC_Z);
        try {
            RenderSystem.disableBlend(); RenderSystem.disableDepthTest(); RenderSystem.disableCull(); RenderSystem.depthMask(false);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            for (var e : TILES.entrySet()) {
                Tile t = e.getValue();
                if (now - t.used > 400 && t.baked) continue;
                if (t.light == null) { t.light = target(); t.cover = target(); }
                for (int half = 0; half < 2; half++) {
                    TextureTarget into = half == 0 ? t.light : t.cover;
                    into.bindWrite(true);
                    RenderSystem.setShader(() -> Radiance.shader);
                    var shader = Radiance.shader;
                    shader.safeGetUniform("Cloth").set(Radiance.Cloth.SKIN.ordinal());
                    shader.safeGetUniform("Clock").set(clock);
                    shader.safeGetUniform("Day").set(1F);
                    shader.safeGetUniform("Flat").set(1);
                    shader.safeGetUniform("Half").set(half);
                    shader.safeGetUniform("ScreenSize").set((float) SIZE, (float) SIZE);
                    BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, Radiance.FORMAT);
                    float[][] at = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
                    for (float[] p : at) out.addVertex(p[0], p[1], 0).setUv(p[0], p[1]).setUv1(e.getKey().skins * 256, 0).setUv2(0, 0).setColor(t.tint[0], t.tint[1], t.tint[2], 1).setNormal(0, 1, 0);
                    BufferUploader.drawWithShader(out.buildOrThrow());
                    GlStateManager._bindTexture(into.getColorTextureId());
                    GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
                }
                t.baked = true;
            }
        } catch (RuntimeException failure) {
            Radiance.broken = true;
            HeroesEvolved.LOGGER.warn("A force field's tile could not be baked, and Radiance is now off", failure);
        } finally {
            RenderSystem.setProjectionMatrix(projection, sorting);
            RenderSystem.getModelViewStack().popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.depthMask(true); RenderSystem.enableDepthTest(); RenderSystem.enableCull();
            mc.getMainRenderTarget().bindWrite(true);
        }
    }
    private static TextureTarget target() {
        TextureTarget t = new TextureTarget(SIZE, SIZE, false, Minecraft.ON_OSX);
        GlStateManager._bindTexture(t.getColorTextureId());
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_REPEAT);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL11.GL_REPEAT);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL12.GL_TEXTURE_MAX_LEVEL, 6);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        return t;
    }

    // ------------------------------------------------------------------

    /** One corner of the wall as it is this frame: where, which way out, how much of its net is there, and light of its own. */
    private static final class Corners {
        float[] v = new float[8 * 1024];
        int n;
        void add(float x, float y, float z, float nx, float ny, float nz, float net, float light) {
            if (n + 8 > v.length) v = java.util.Arrays.copyOf(v, v.length * 2);
            v[n++] = x; v[n++] = y; v[n++] = z; v[n++] = nx; v[n++] = ny; v[n++] = nz; v[n++] = net; v[n++] = light;
        }
    }
    private static final Corners CORNERS = new Corners();

    static void draw(Canvas c, List<Skin> skins) {
        if (skins.isEmpty()) return;
        float lift = EffectShaders.lift(), sun = SunbornShapes.under(c), day = .30F + .55F * sun;
        for (Skin s : skins) {
            Key key = new Key(Math.round(s.tint()[0] * 255) << 16 | Math.round(s.tint()[1] * 255) << 8 | Math.round(s.tint()[2] * 255), left(s));
            Tile tile = TILES.computeIfAbsent(key, k -> { Tile t = new Tile(); t.tint = s.tint(); return t; });
            tile.used = System.currentTimeMillis();
            // (The one it wore until a skin went, for the frame its new one takes: or all of it blinks.)
            for (int n = key.skins + 1; !tile.baked && n <= s.skins(); n++) { Tile old = TILES.get(new Key(key.tint, n)); if (old != null && old.baked) tile = old; }
            if (!tile.baked) continue;
            measure(c, s);
            if (CORNERS.n == 0) continue;
            RenderSystem.enableBlend();
            // What it holds back, then its light.
            RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.setShaderTexture(0, tile.cover.getColorTextureId());
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            net(c, s, day);
            // (By day its edge is painted on, not lit: light added to a bright sky is only white, whatever its colour.)
            if (sun > .02F) edge(s, true, .75F * sun);
            RenderSystem.setShaderColor(lift, lift, lift, 1);
            RenderSystem.setShaderTexture(0, tile.light.getColorTextureId());
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE);
            net(c, s, 1);
            edge(s, false, 1 - .8F * sun);
            RenderSystem.setShader(EffectShaders::positionColor);
            foot(c, s);
        }
        RenderSystem.setShaderColor(lift, lift, lift, 1);
    }
    /**
     * White, from nothing at its left to solid at its right. A pack may give each triangle one flat colour (Complementary does, to all
     * that wears a texture) but never one flat place on it, so paint that fades looks its strength up here. (This wide, because the
     * same pack takes anything smaller than 1100 for a particle, and guesses from its colour which.)
     */
    private static DynamicTexture fade;
    private static int fade() {
        if (fade == null) {
            NativeImage image = new NativeImage(2048, 1, false);
            for (int x = 0; x < 2048; x++) image.setPixelRGBA(x, 0, x * 255 / 2047 << 24 | 0xFFFFFF);
            fade = new DynamicTexture(image);
            fade.setFilter(true, false);
        }
        return fade.getId();
    }
    /** The light of its own at each corner; or that same shape painted in its colour. */
    private static void edge(Skin s, boolean paint, float strength) {
        // (Not the lightning shader for paint: a pack makes whatever wears that shine.)
        if (paint) { RenderSystem.setShader(GameRenderer::getPositionTexColorShader); RenderSystem.setShaderTexture(0, fade()); }
        else RenderSystem.setShader(EffectShaders::positionColor);
        BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, paint ? DefaultVertexFormat.POSITION_TEX_COLOR : DefaultVertexFormat.POSITION_COLOR);
        float[] v = CORNERS.v, tint = s.tint();
        for (int i = 0; i < CORNERS.n; i += 32) {
            if (v[i + 7] + v[i + 15] + v[i + 23] + v[i + 31] < .01F) continue;
            for (int k = 0; k < 32; k += 8) {
                // (The beam's heat and a ring's crest shine at any hour.)
                float lit = v[i + k + 7], a = Math.min(1, lit) * (paint ? strength : Math.max(strength, .7F * Canvas.smooth(.5F, .8F, lit))), white = Math.max(0, lit - .55F) * .9F;
                VertexConsumer at = out.addVertex(v[i + k], v[i + k + 1], v[i + k + 2]);
                if (paint) at.setUv(Mth.clamp(a, .001F, .999F), .5F).setColor(tint[0], tint[1], tint[2], 1);
                else at.setColor(Math.min(1, tint[0] + white), Math.min(1, tint[1] + white), Math.min(1, tint[2] + white), a);
            }
        }
        MeshData mesh = out.build();
        if (mesh != null) BufferUploader.drawWithShader(mesh);
    }
    /** Skins that still stand. */
    private static int left(Skin s) { int n = s.skins(); for (float t : s.torn()) if (t > 1e3F) n--; return Math.max(1, n); }

    /** Works out this frame's corners. */
    private static void measure(Canvas c, Skin s) {
        CORNERS.n = 0;
        Vec3 core = s.shape().centre().subtract(c.camera()), hit = s.hit().subtract(c.camera()), gap = s.gapAt().subtract(c.camera());
        float inside = s.within() ? .45F : 1, cell = Math.clamp((float) s.shape().r() / 9, 1.1F, 4);
        FieldArt.fine(s.shape(), core, cell, (x, y, z, nx, ny, nz) -> {
            float d = Mth.sqrt(x * x + y * y + z * z), facing = Math.abs((x * nx + y * ny + z * nz) / Math.max(d, .01F)), turn = 1 - facing;
            float fade = s.power() * inside * (1 - Canvas.smooth(s.far() * .66F, s.far() * .92F, d)) * Canvas.smooth(.12F, .9F, d), net = 1, light = .42F * turn * turn * turn + .05F * turn;
            if (s.gap() >= 0) {
                float past = dist(x, y, z, gap) - s.gap();
                net *= Canvas.smooth(-cell, 0, past);
                light = light * net + (past < -cell ? 0 : .95F * (float) Math.exp(-Math.abs(past) * .55F));
            }
            float hot = dist(x, y, z, hit);
            if (s.burning() > 0) { light += .85F * (float) Math.exp(-hot * .3F); net *= Canvas.smooth(s.burning() * .4F, s.burning() + .5F, hot); }
            for (float t : s.torn()) if (t >= 0 && t < 1e3F) light += .8F * (float) Math.exp(-Math.abs(hot - t) * .5F);
            for (int i = 0; i < 4; i++) if (s.rung()[i] > 0) {
                float off = dist(x, y, z, s.rings()[i].subtract(c.camera())), age = s.ages()[i], reach = .4F + age * .42F, k = s.rung()[i];
                light += k * AuroraShapes.unit((34 - age) / 28) * AuroraShapes.unit(1 - off / (9 + 9 * k)) * .7F * (float) Math.exp(-(off - reach) * (off - reach) * .9F);
            }
            CORNERS.add(x, y, z, nx, ny, nz, net * fade * (.8F + .7F * (float) Math.exp(-d * .11F)), light * fade);
        });
    }
    private static float dist(float x, float y, float z, Vec3 to) { float a = x - (float) to.x, b = y - (float) to.y, c = z - (float) to.z; return Mth.sqrt(a * a + b * b + c * c); }

    /** Its net, from three sides. */
    private static void net(Canvas c, Skin s, float strength) {
        BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        float[] v = CORNERS.v;
        // (Counted from its own middle, not from the eye.)
        float ox = (float) (c.camera().x - s.shape().centre().x), oy = (float) (c.camera().y - s.shape().centre().y), oz = (float) (c.camera().z - s.shape().centre().z);
        for (int axis = 0; axis < 3; axis++) for (int i = 0; i < CORNERS.n; i += 32) {
            float most = 0;
            for (int k = 0; k < 32; k += 8) most = Math.max(most, share(v, i + k, axis) * v[i + k + 6]);
            if (most < .02F) continue;
            for (int k = 0; k < 32; k += 8) {
                int o = i + k;
                float x = v[o] + ox, y = v[o + 1] + oy, z = v[o + 2] + oz, a = Math.min(1, share(v, o, axis) * v[o + 6] * strength);
                float u = axis == 0 ? z : x, w = axis == 1 ? z : y;
                out.addVertex(v[o], v[o + 1], v[o + 2]).setUv(u / TILE, w / TILE).setColor(1, 1, 1, a);
            }
        }
        MeshData mesh = out.build();
        if (mesh != null) BufferUploader.drawWithShader(mesh);
    }
    /** How much of a corner is seen from along {@code axis}. */
    private static float share(float[] v, int o, int axis) {
        float x = v[o + 3] * v[o + 3], y = v[o + 4] * v[o + 4], z = v[o + 5] * v[o + 5];
        x *= x; y *= y; z *= z;
        return (axis == 0 ? x : axis == 1 ? y : z) / Math.max(1e-6F, x + y + z);
    }

    /** A bright line where it stands on the land. */
    private static void foot(Canvas c, Skin s) {
        long now = c.level.getGameTime();
        Foot f = FEET.get(s.shape());
        if (f == null || now - f.at > 100 || now < f.at) {
            if (FEET.size() > 16) FEET.clear();
            FEET.put(s.shape(), f = new Foot(now, line(c, s.shape())));
        }
        BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < f.line.length; i++) {
            Vec3 a = f.line[i], b = f.line[(i + 1) % f.line.length];
            if (a == null || b == null || Math.abs(a.y - b.y) > 3) continue;
            float d = (float) a.distanceTo(c.camera()), strong = s.power() * .75F * (1 - Canvas.smooth(s.far() * .5F, s.far() * .8F, d));
            if (s.gap() >= 0 && a.distanceTo(s.gapAt()) < s.gap() || strong < .02F) continue;
            float tall = .10F + d * .004F;
            for (int up = -1; up <= 1; up += 2) {
                Vec3 p = a.subtract(c.camera()), q = b.subtract(c.camera());
                float h = tall * up * (up > 0 ? 3 : 1);
                out.addVertex((float) p.x, (float) p.y, (float) p.z).setColor(s.tint()[0] * .5F + .5F, s.tint()[1] * .5F + .5F, s.tint()[2] * .5F + .5F, strong);
                out.addVertex((float) q.x, (float) q.y, (float) q.z).setColor(s.tint()[0] * .5F + .5F, s.tint()[1] * .5F + .5F, s.tint()[2] * .5F + .5F, strong);
                out.addVertex((float) q.x, (float) q.y + h, (float) q.z).setColor(s.tint()[0], s.tint()[1], s.tint()[2], 0F);
                out.addVertex((float) p.x, (float) p.y + h, (float) p.z).setColor(s.tint()[0], s.tint()[1], s.tint()[2], 0F);
            }
        }
        MeshData mesh = out.build();
        if (mesh != null) BufferUploader.drawWithShader(mesh);
    }
    /** Where the wall and the top of the land meet, all the way round; null where they don't. */
    private static Vec3[] line(Canvas c, Shape s) {
        List<Vec3> out = new ArrayList<>();
        int each = Math.clamp((int) (s.r() * 1.3), 12, 40);
        for (int side = 0; side < 4; side++) {
            double from = side * Mth.HALF_PI, sx = side == 0 || side == 3 ? 1 : -1, sz = side < 2 ? 1 : -1;
            for (int i = 0; i <= each; i++) out.add(foot(c, s, from + i * Mth.HALF_PI / each, sx * s.half().x, sz * s.half().z));
            // The straight side after that corner.
            double ex = side == 0 || side == 2 ? -sx * s.half().x * 2 : 0, ez = side == 1 || side == 3 ? -sz * s.half().z * 2 : 0;
            int steps = (int) ((Math.abs(ex) + Math.abs(ez)) / 2);
            for (int i = 1; i < steps; i++) out.add(foot(c, s, from + Mth.HALF_PI, sx * s.half().x + ex * i / steps, sz * s.half().z + ez * i / steps));
        }
        return out.toArray(Vec3[]::new);
    }
    private static Vec3 foot(Canvas c, Shape s, double turn, double hx, double hz) {
        double far = s.r(), x = 0, y = 0, z = 0;
        for (int k = 0; k < 5; k++) {
            x = s.centre().x + hx + Math.cos(turn) * far; z = s.centre().z + hz + Math.sin(turn) * far;
            if (!c.level.hasChunk(Mth.floor(x) >> 4, Mth.floor(z) >> 4)) return null;
            y = c.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
            double up = Math.max(0, Math.abs(y - s.centre().y) - s.half().y);
            if (up >= s.r()) return null;
            far = Math.sqrt(s.r() * s.r() - up * up);
        }
        return new Vec3(x, y + .03, z);
    }
}
