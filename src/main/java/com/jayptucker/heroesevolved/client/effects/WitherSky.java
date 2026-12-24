package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.wither.RiftWitherEntity;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.DimensionSpecialEffects;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterDimensionSpecialEffectsEvent;
import org.joml.Matrix4f;

/**
 * The Ossuary's sky: the inside of the breach the Wither was dragged through. Not a night sky: the violet-black depth
 * of the tunnel, the torn mouth it all fell in by far overhead, the tunnel's jagged walls sliding down past the room
 * into the dark below, specks of star light falling the same way, and shards of broken space wheeling round. It turns
 * with the fight: mint, then violet when the vessel breaks, then ember at Critical Mass. Seen through the tears in the
 * vault's hide from the start, and all round once the wall falls and the hide is shed.
 *
 * <p>Drawn with vanilla's position-colour shader in the sky pass (a shader pack paints its own sky over it:
 * docs/agents/shaders.md). The Ossuary's dimension type names these effects.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class WitherSky {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "wither_cage");
    private static final float FAR = 100;
    private static final float[] MINT = {.43F, .91F, .81F}, WHITE = {.91F, 1, .96F}, VIOLET = {.63F, .54F, .89F}, EMBER = {1, .58F, .5F};
    /** The phase the sky is turning toward, and how far it has turned (eased a little every frame). */
    private static float turned = 1;
    private static long phaseRead = -1000;
    private static int phase = 1;

    private WitherSky() {}

    @SubscribeEvent public static void register(RegisterDimensionSpecialEffectsEvent event) {
        event.register(ID, new Effects());
    }

    private static final class Effects extends DimensionSpecialEffects {
        Effects() { super(Float.NaN, false, SkyType.NONE, false, false); }

        @Override public Vec3 getBrightnessDependentFogColor(Vec3 color, float brightness) {
            float[] glow = tint(turned);
            return new Vec3(.02 + glow[0] * .03, .016 + glow[1] * .025, .04 + glow[2] * .035);
        }
        @Override public boolean isFoggyAt(int x, int y) { return false; }

        @Override public boolean renderSky(ClientLevel level, int ticks, float partialTick, Matrix4f modelViewMatrix, Camera camera,
                                           Matrix4f projectionMatrix, boolean isFoggy, Runnable setupFog) {
            draw(level, level.getGameTime() % 72000 + partialTick, modelViewMatrix);
            return true;
        }
    }

    /** Mint at 1, violet at 2, ember at 3, blended between. */
    private static float[] tint(float turn) {
        float[] a = turn < 2 ? MINT : VIOLET, b = turn < 2 ? VIOLET : EMBER;
        float k = Mth.clamp(turn < 2 ? turn - 1 : turn - 2, 0, 1);
        return new float[]{Mth.lerp(k, a[0], b[0]), Mth.lerp(k, a[1], b[1]), Mth.lerp(k, a[2], b[2])};
    }

    private static void readPhase(ClientLevel level) {
        long now = level.getGameTime();
        if (now - phaseRead < 10) return;
        phaseRead = now;
        int found = 1;
        for (var entity : level.entitiesForRendering()) if (entity instanceof RiftWitherEntity wither && wither.isAlive()) found = Math.max(found, wither.phase());
        phase = found;
    }

    private static float hash(int seed, int i) {
        int h = seed * 374761393 + i * 668265263;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFFFF) / (float) 0xFFFFFF;
    }
    /** A point on the sky: {@code azimuth} round the room, {@code elevation} up from the horizon (radians), at the sky's distance. */
    private static float[] dir(float azimuth, float elevation) {
        float c = Mth.cos(elevation);
        return new float[]{Mth.cos(azimuth) * c * FAR, Mth.sin(elevation) * FAR, Mth.sin(azimuth) * c * FAR};
    }

    private static void draw(ClientLevel level, float time, Matrix4f pose) {
        readPhase(level);
        turned += (phase - turned) * .02F;
        float[] glow = tint(turned);

        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        Tesselator tess = Tesselator.getInstance();

        // The depth itself: near black overhead and all round, a faint breath of the star's colour far below.
        BufferBuilder buf = tess.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int bands = 10, slices = 24;
        for (int b = 0; b < bands; b++) {
            float e0 = -Mth.HALF_PI + Mth.PI * b / bands, e1 = -Mth.HALF_PI + Mth.PI * (b + 1) / bands;
            for (int s = 0; s < slices; s++) {
                float a0 = Mth.TWO_PI * s / slices, a1 = Mth.TWO_PI * (s + 1) / slices;
                depth(buf, pose, a0, e0, glow); depth(buf, pose, a1, e0, glow); depth(buf, pose, a1, e1, glow); depth(buf, pose, a0, e1, glow);
            }
        }
        BufferUploader.drawWithShader(buf.buildOrThrow());

        // Everything else is light: added, never darkening what is behind it.
        RenderSystem.blendFunc(com.mojang.blaze3d.platform.GlStateManager.SourceFactor.SRC_ALPHA, com.mojang.blaze3d.platform.GlStateManager.DestFactor.ONE);
        buf = tess.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        // The tunnel's walls: jagged rings sliding down past the room, brightest at eye level, gone into the dark below.
        int rings = 7;
        for (int i = 0; i < rings; i++) {
            float travel = (time * .0016F + i / (float) rings) % 1;
            float elevation = Mth.lerp(travel, 1.25F, -1.25F);
            float seen = Mth.sin(travel * Mth.PI);
            int n = 40;
            for (int s = 0; s < n; s++) {
                float a0 = Mth.TWO_PI * s / n + i * .7F, a1 = Mth.TWO_PI * (s + 1) / n + i * .7F;
                float j0 = (hash(i * 31 + 7, s) - .5F) * .13F, j1 = (hash(i * 31 + 7, (s + 1) % n) - .5F) * .13F;
                band(buf, pose, a0, elevation + j0, a1, elevation + j1, .012F + .01F * seen, glow, .16F * seen + .03F);
                // A fainter, wider wash under each ring: the wall catching the light.
                band(buf, pose, a0, elevation + j0 - .05F, a1, elevation + j1 - .05F, .05F, glow, .035F * seen);
            }
        }

        // Specks of star light falling down the tunnel, each a short streak along its own line.
        for (int i = 0; i < 320; i++) {
            float speed = .0025F + hash(11, i) * .006F;
            float travel = (time * speed + hash(12, i)) % 1;
            float elevation = Mth.lerp(travel, 1.45F, -1.45F), azimuth = hash(13, i) * Mth.TWO_PI;
            float seen = Mth.sin(travel * Mth.PI), length = .012F + speed * 6, width = .0035F + hash(14, i) * .004F;
            float[] colour = i % 5 == 0 ? WHITE : glow;
            float[] p0 = dir(azimuth - width, elevation), p1 = dir(azimuth + width, elevation), p2 = dir(azimuth + width, elevation + length), p3 = dir(azimuth - width, elevation + length);
            float alpha = (.35F + .5F * hash(15, i)) * seen;
            buf.addVertex(pose, p0[0], p0[1], p0[2]).setColor(colour[0], colour[1], colour[2], alpha);
            buf.addVertex(pose, p1[0], p1[1], p1[2]).setColor(colour[0], colour[1], colour[2], alpha);
            buf.addVertex(pose, p2[0], p2[1], p2[2]).setColor(colour[0], colour[1], colour[2], 0);
            buf.addVertex(pose, p3[0], p3[1], p3[2]).setColor(colour[0], colour[1], colour[2], 0);
        }

        // The mouth of the breach, far overhead: the tear everything fell in by. A ragged rim of light round nothing.
        int teeth = 36;
        for (int s = 0; s < teeth; s++) {
            float a0 = Mth.TWO_PI * s / teeth, a1 = Mth.TWO_PI * (s + 1) / teeth;
            float r0 = mouth(s, time), r1 = mouth((s + 1) % teeth, time);
            float e0 = Mth.HALF_PI - r0, e1 = Mth.HALF_PI - r1;
            band(buf, pose, a0, e0, a1, e1, .012F, WHITE, .75F);
            band(buf, pose, a0, e0 - .03F, a1, e1 - .03F, .045F, glow, .28F);
            band(buf, pose, a0, e0 - .11F, a1, e1 - .11F, .12F, glow, .07F);
        }
        BufferUploader.drawWithShader(buf.buildOrThrow());

        // Shards of broken space wheeling round the room: dark slivers with one lit edge.
        buf = tess.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        for (int i = 0; i < 16; i++) {
            float azimuth = hash(21, i) * Mth.TWO_PI + time * (.0009F + hash(22, i) * .0012F) * (i % 2 == 0 ? 1 : -1);
            float elevation = (hash(23, i) - .35F) * 1.7F, size = .03F + hash(24, i) * .07F, spin = time * .004F * (hash(25, i) - .5F) + i;
            float[][] corner = new float[3][];
            for (int k = 0; k < 3; k++) {
                float around = spin + k * 2.1F + hash(26 + k, i);
                float reach = size * (.5F + hash(29 + k, i));
                corner[k] = dir(azimuth + Mth.cos(around) * reach / Math.max(.3F, Mth.cos(elevation)), elevation + Mth.sin(around) * reach);
            }
            float lit = .1F + .1F * Mth.sin(time * .02F + i);
            buf.addVertex(pose, corner[0][0], corner[0][1], corner[0][2]).setColor(glow[0], glow[1], glow[2], lit + .35F);
            buf.addVertex(pose, corner[1][0], corner[1][1], corner[1][2]).setColor(glow[0], glow[1], glow[2], lit * .2F);
            buf.addVertex(pose, corner[2][0], corner[2][1], corner[2][2]).setColor(glow[0] * .4F, glow[1] * .4F, glow[2] * .6F, 0);
        }
        BufferUploader.drawWithShader(buf.buildOrThrow());

        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
    }
    /** The mouth's ragged radius at tooth {@code s} (radians from straight up), breathing slowly. */
    private static float mouth(int s, float time) {
        return .2F + (hash(41, s) - .5F) * .09F + Mth.sin(time * .01F + s * 1.3F) * .008F;
    }
    private static void depth(BufferBuilder buf, Matrix4f pose, float azimuth, float elevation, float[] glow) {
        float[] p = dir(azimuth, elevation);
        // Straight down, the faintest breath of the star's colour; level and up, the violet-black of the breach.
        float below = Mth.clamp(-elevation / Mth.HALF_PI, 0, 1), above = Mth.clamp(elevation / Mth.HALF_PI, 0, 1);
        float r = .016F + .02F * above + glow[0] * .07F * below * below;
        float g = .012F + .008F * above + glow[1] * .07F * below * below;
        float b = .034F + .05F * above + glow[2] * .08F * below * below;
        buf.addVertex(pose, p[0], p[1], p[2]).setColor(r, g, b, 1);
    }
    /** A thin strip of light between two points on the sky, {@code width} radians tall, fading upward and downward from its middle. */
    private static void band(BufferBuilder buf, Matrix4f pose, float a0, float e0, float a1, float e1, float width, float[] colour, float alpha) {
        if (alpha <= .003F) return;
        float[] l0 = dir(a0, e0 - width), l1 = dir(a1, e1 - width), m0 = dir(a0, e0), m1 = dir(a1, e1), h0 = dir(a0, e0 + width), h1 = dir(a1, e1 + width);
        buf.addVertex(pose, l0[0], l0[1], l0[2]).setColor(colour[0], colour[1], colour[2], 0);
        buf.addVertex(pose, l1[0], l1[1], l1[2]).setColor(colour[0], colour[1], colour[2], 0);
        buf.addVertex(pose, m1[0], m1[1], m1[2]).setColor(colour[0], colour[1], colour[2], alpha);
        buf.addVertex(pose, m0[0], m0[1], m0[2]).setColor(colour[0], colour[1], colour[2], alpha);
        buf.addVertex(pose, m0[0], m0[1], m0[2]).setColor(colour[0], colour[1], colour[2], alpha);
        buf.addVertex(pose, m1[0], m1[1], m1[2]).setColor(colour[0], colour[1], colour[2], alpha);
        buf.addVertex(pose, h1[0], h1[1], h1[2]).setColor(colour[0], colour[1], colour[2], 0);
        buf.addVertex(pose, h0[0], h0[1], h0[2]).setColor(colour[0], colour[1], colour[2], 0);
    }
}
