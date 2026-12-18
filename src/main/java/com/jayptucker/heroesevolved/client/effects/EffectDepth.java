package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.Arrays;

/**
 * Depth for our blended and glowing effects, so clouds drawn after them know what is nearer (Barry's report, December
 * 2026). Soft and glow passes draw without writing depth, as blended shapes must, or they would cut holes in each other.
 * But clouds are drawn after them: vanilla's straight after the particles, Create: Sky's in the same slot on Fabulous (and
 * on top of the finished picture under a shader pack), and Fabulous sorts its cloud layer against ours by depth alone.
 * With no depth there, a cloud behind an effect was drawn over it, so meteors and bolts in front of a cloud vanished.
 * <p>
 * So a pass hands its finished mesh here ({@link #keep}) before it draws, and at the end of the particle stage
 * ({@link #flush}, lowest priority, after every effect of ours and other mods') the parts at least {@link #SOLID}
 * opaque are drawn once more into depth only, colour masked off. Each triangle is cut where its alpha crosses that line
 * (alpha runs straight across a triangle, so the cut matches what was drawn), so a soft glow's faint fringe stays out of
 * depth and never cuts a hard edge out of the cloud behind it.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class EffectDepth {
    /** How opaque a part must be to hide a cloud behind it. Create: Sky writes its own depth past 0.3. */
    public static final float SOLID = 0.25F;
    /** POSITION_COLOR: three floats, then four colour bytes. */
    private static final int STRIDE = 16, ALPHA = 15;
    /** A frame's kept triangles, camera-relative, three floats a corner. Grows as needed; most frames keep nothing. */
    private static float[] kept = new float[3 * 3 * 256];
    private static int size;
    /** Scratch for one triangle and its cut, reused (the render thread only): this runs for every triangle drawn. */
    private static final float[] X = new float[3], Y = new float[3], Z = new float[3], A = new float[3],
            PX = new float[4], PY = new float[4], PZ = new float[4];

    private EffectDepth() {}

    /** Keeps the parts of {@code mesh} (triangles, POSITION_COLOR) at least {@link #SOLID} opaque, to write depth for. */
    public static void keep(MeshData mesh) {
        MeshData.DrawState state = mesh.drawState();
        if (state.mode() != VertexFormat.Mode.TRIANGLES || !state.format().equals(DefaultVertexFormat.POSITION_COLOR)) return;
        ByteBuffer data = mesh.vertexBuffer().duplicate().order(ByteOrder.nativeOrder());
        int corners = state.vertexCount() - state.vertexCount() % 3;
        for (int t = 0; t < corners; t += 3) {
            for (int i = 0; i < 3; i++) {
                int at = data.position() + (t + i) * STRIDE;
                X[i] = data.getFloat(at);
                Y[i] = data.getFloat(at + 4);
                Z[i] = data.getFloat(at + 8);
                A[i] = (data.get(at + ALPHA) & 255) / 255F;
            }
            clip(X, Y, Z, A);
        }
    }

    /** The part of one triangle where alpha is at least {@link #SOLID}: nothing, the whole of it, a corner or a quad. */
    public static void clip(float[] x, float[] y, float[] z, float[] a) {
        float[] px = PX, py = PY, pz = PZ;
        int n = 0;
        for (int i = 0; i < 3; i++) {
            int j = (i + 1) % 3;
            boolean in = a[i] >= SOLID;
            if (in) { px[n] = x[i]; py[n] = y[i]; pz[n] = z[i]; n++; }
            if (in != a[j] >= SOLID) {
                float k = (SOLID - a[i]) / (a[j] - a[i]);
                px[n] = x[i] + (x[j] - x[i]) * k; py[n] = y[i] + (y[j] - y[i]) * k; pz[n] = z[i] + (z[j] - z[i]) * k;
                n++;
            }
        }
        for (int i = 1; i + 1 < n; i++) {
            corner(px[0], py[0], pz[0]);
            corner(px[i], py[i], pz[i]);
            corner(px[i + 1], py[i + 1], pz[i + 1]);
        }
    }

    private static void corner(float x, float y, float z) {
        if (size + 3 > kept.length) kept = Arrays.copyOf(kept, kept.length * 2);
        kept[size++] = x; kept[size++] = y; kept[size++] = z;
    }

    /** How many corners are kept for this frame (the preview checks the cut). */
    public static int kept() { return size / 3; }

    public static void forget() { size = 0; }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void flush(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES || size == 0) return;
        try {
            // On Fabulous this stage draws into the particle layer, which a lightning draw before us may have unbound.
            RenderTarget particles = event.getLevelRenderer().getParticlesTarget();
            if (particles != null) particles.bindWrite(false);
            BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
            for (int i = 0; i < size; i += 3) out.addVertex(kept[i], kept[i + 1], kept[i + 2]).setColor(255, 255, 255, 255);
            RenderSystem.setShader(EffectShaders::positionColor);
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(true);
            RenderSystem.disableBlend();
            RenderSystem.disableCull();
            RenderSystem.colorMask(false, false, false, false);
            BufferUploader.drawWithShader(out.buildOrThrow());
        } catch (RuntimeException broken) {
            HeroesEvolved.LOGGER.warn("Effect depth failed to draw", broken);
        } finally {
            RenderSystem.colorMask(true, true, true, true);
            RenderSystem.enableCull();
            size = 0;
        }
    }
}
