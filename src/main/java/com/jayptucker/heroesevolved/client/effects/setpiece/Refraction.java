package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.SceneCopy;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

import java.io.IOException;
import java.util.Arrays;

/**
 * Air that bends: bands of pressure that refract whatever is behind them, the way a blast's shock front or the shimmer
 * over a hot road does on film. This is how a sonic's cry looks like force and not just light.
 *
 * <p>A piece queues bands while it draws its SOFT pass ({@link #band}, {@link #halo}, {@link #streak}). Once that pass
 * is done and before the GLOW pass ({@code SetPieceClient.render}), {@link #flush} copies the frame drawn so far
 * ({@code SceneCopy}) and draws every band with {@code shaders/core/heroes_refract}: each band redraws the pixels under
 * it shifted across itself, its red and blue channels a little further and a little less far than its green, so its
 * rims split into a thin spectrum. Light drawn in the GLOW pass sits on top of the air it bends.
 *
 * <p>Each band carries {@code u} from -1 on one rim to +1 on the other and packs its settings into its colour: red
 * {@code bend} (how hard, 0 to 1), green {@code split} (how far the colours part), blue {@code catches} (how much light
 * the squeezed side catches), alpha how much of it there is. The shader reads which way "across" is from the band's own
 * screen-space slope of {@code u}, so a band's push grows with how big it looks and is capped at a twentieth of the
 * screen. Bands fade to nothing near the camera, so a cry from your own mouth never smears your whole view.
 *
 * <p>It is off under an Iris shader pack, if its shader fails to load, or if the frame can't be copied; pieces that use
 * it keep their light, so they still read. Its strength follows vanilla's Distortion Effects slider.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class Refraction {
    /** Floats per vertex: position (3), u and v, bend, split, catches, alpha. */
    private static final int STRIDE = 9, MAX_FLOATS = STRIDE * 60_000;
    private static ShaderInstance shader;
    private static boolean broken;
    private static float[] queue = new float[STRIDE * 4096];
    private static int used;
    private static Canvas canvas;
    /** How many frames have bent the air since the game started (previews check it really ran). */
    private static int framesBent;

    private Refraction() {}

    @SubscribeEvent
    public static void shaders(RegisterShadersEvent event) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(),
                    ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "heroes_refract"),
                    DefaultVertexFormat.POSITION_TEX_COLOR), s -> { shader = s; broken = false; });
        } catch (IOException | RuntimeException failed) {
            broken = true;
            HeroesEvolved.LOGGER.warn("Refraction is off: its shader did not load", failed);
        }
    }

    /** Whether bands drawn now will bend anything (pieces may draw more light when they won't). */
    public static boolean on() {
        return shader != null && !broken && SceneCopy.available() && strength() > 0.01F;
    }

    /** How many frames have drawn bent air. */
    public static int framesBent() { return framesBent; }

    private static float strength() {
        var options = Minecraft.getInstance().options;
        return options == null ? 1 : options.screenEffectScale().get().floatValue();
    }

    // ------------------------------------------------------------------
    // Shapes (queued in the SOFT pass)
    // ------------------------------------------------------------------

    /**
     * A band round {@code axis}: a cup from radius {@code r0} at {@code depth / 2} behind {@code at} to {@code r1} as far
     * in front (a flat ring when {@code depth} is 0 and the radii differ). Seen end on it is a ring of bent air; seen from
     * the side, a curved front leaning the way it travels.
     */
    public static void band(Canvas c, Vec3 at, Vec3 axis, float r0, float r1, float depth, float bend, float split, float catches, float alpha) {
        if (!c.soft() || alpha < 0.01F || bend < 0.01F || Math.max(r0, r1) < 0.05F) return;
        canvas = c;
        Vec3 n = axis.normalize();
        Vec3 u = Math.abs(n.y) > 0.9 ? new Vec3(1, 0, 0).cross(n).normalize() : new Vec3(0, 1, 0).cross(n).normalize();
        Vec3 w = n.cross(u).normalize();
        Vec3 back = at.subtract(n.scale(depth / 2)), front = at.add(n.scale(depth / 2));
        int sides = Mth.clamp((int) (Math.max(r0, r1) * 14), 24, 72);
        for (int i = 0; i < sides; i++) {
            float a0 = i * Mth.TWO_PI / sides, a1 = (i + 1) * Mth.TWO_PI / sides;
            Vec3 d0 = u.scale(Mth.cos(a0)).add(w.scale(Mth.sin(a0))), d1 = u.scale(Mth.cos(a1)).add(w.scale(Mth.sin(a1)));
            Vec3 b0 = back.add(d0.scale(r0)), b1 = back.add(d1.scale(r0)), f0 = front.add(d0.scale(r1)), f1 = front.add(d1.scale(r1));
            quad(c, b0, b1, f1, f0, -1, -1, 1, 1, bend, split, catches, alpha);
        }
    }

    /** A ring of bent air facing the camera, {@code width} either side of {@code radius}: a sphere of pressure swelling out. */
    public static void halo(Canvas c, Vec3 at, float radius, float width, float bend, float split, float catches, float alpha) {
        if (!c.soft() || alpha < 0.01F || bend < 0.01F || radius + width < 0.05F) return;
        canvas = c;
        Vec3 view = c.camera().subtract(at);
        if (view.lengthSqr() < 1e-6) return;
        Vec3 n = view.normalize();
        Vec3 u = Math.abs(n.y) > 0.95 ? new Vec3(1, 0, 0).cross(n).normalize() : new Vec3(0, 1, 0).cross(n).normalize();
        Vec3 w = n.cross(u).normalize();
        float inner = Math.max(0, radius - width), outer = radius + width;
        int sides = Mth.clamp((int) (outer * 14), 24, 72);
        for (int i = 0; i < sides; i++) {
            float a0 = i * Mth.TWO_PI / sides, a1 = (i + 1) * Mth.TWO_PI / sides;
            Vec3 d0 = u.scale(Mth.cos(a0)).add(w.scale(Mth.sin(a0))), d1 = u.scale(Mth.cos(a1)).add(w.scale(Mth.sin(a1)));
            quad(c, at.add(d0.scale(inner)), at.add(d1.scale(inner)), at.add(d1.scale(outer)), at.add(d0.scale(outer)),
                    -1, -1, 1, 1, bend, split, catches, alpha);
        }
    }

    /** A streak of bent air from {@code a} to {@code b}, {@code w0} to {@code w1} wide, turned to face the camera. */
    public static void streak(Canvas c, Vec3 a, Vec3 b, float w0, float w1, float bend, float split, float catches, float alpha) {
        if (!c.soft() || alpha < 0.01F || bend < 0.01F) return;
        canvas = c;
        Vec3 along = b.subtract(a);
        double length = along.length();
        if (length < 0.05) return;
        int steps = Mth.clamp((int) (length / 1.5), 1, 32);
        for (int i = 0; i < steps; i++) {
            Vec3 p0 = a.add(along.scale(i / (double) steps)), p1 = a.add(along.scale((i + 1) / (double) steps));
            float k0 = i / (float) steps, k1 = (i + 1) / (float) steps;
            Vec3 s0 = side(c, p0, along).scale(Mth.lerp(k0, w0, w1)), s1 = side(c, p1, along).scale(Mth.lerp(k1, w0, w1));
            float a0 = alpha * (i == 0 ? 0.2F : 1), a1 = alpha * (i == steps - 1 ? 0.2F : 1);
            vertex(c, p0.subtract(s0), -1, k0, bend, split, catches, a0);
            vertex(c, p1.subtract(s1), -1, k1, bend, split, catches, a1);
            vertex(c, p1.add(s1), 1, k1, bend, split, catches, a1);
            vertex(c, p0.subtract(s0), -1, k0, bend, split, catches, a0);
            vertex(c, p1.add(s1), 1, k1, bend, split, catches, a1);
            vertex(c, p0.add(s0), 1, k0, bend, split, catches, a0);
        }
    }

    private static Vec3 side(Canvas c, Vec3 at, Vec3 along) {
        Vec3 s = along.cross(c.camera().subtract(at));
        if (s.lengthSqr() < 1e-8) s = along.cross(new Vec3(0, 1, 0));
        return s.lengthSqr() < 1e-8 ? new Vec3(1, 0, 0) : s.normalize();
    }

    private static void quad(Canvas c, Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, float u0, float u1, float u2, float u3,
                             float bend, float split, float catches, float alpha) {
        vertex(c, p0, u0, 0, bend, split, catches, alpha);
        vertex(c, p1, u1, 0, bend, split, catches, alpha);
        vertex(c, p2, u2, 1, bend, split, catches, alpha);
        vertex(c, p0, u0, 0, bend, split, catches, alpha);
        vertex(c, p2, u2, 1, bend, split, catches, alpha);
        vertex(c, p3, u3, 1, bend, split, catches, alpha);
    }

    private static void vertex(Canvas c, Vec3 p, float u, float v, float bend, float split, float catches, float alpha) {
        if (used + STRIDE > queue.length) {
            if (queue.length >= MAX_FLOATS) return;
            queue = Arrays.copyOf(queue, Math.min(MAX_FLOATS, queue.length * 2));
        }
        double dx = p.x - c.cx, dy = p.y - c.cy, dz = p.z - c.cz;
        // Nothing bends within half a block of the eye, and it comes in fully by two.
        float near = Mth.clamp((float) (Math.sqrt(dx * dx + dy * dy + dz * dz) - 0.5) / 1.5F, 0, 1);
        float[] q = queue;
        int i = used;
        q[i] = (float) dx; q[i + 1] = (float) dy; q[i + 2] = (float) dz;
        q[i + 3] = u; q[i + 4] = v;
        q[i + 5] = Mth.clamp(bend, 0, 1); q[i + 6] = Mth.clamp(split, 0, 1); q[i + 7] = Mth.clamp(catches, 0, 1);
        q[i + 8] = Mth.clamp(alpha * near, 0, 1);
        used += STRIDE;
    }

    // ------------------------------------------------------------------
    // Drawing (between the SOFT and GLOW passes)
    // ------------------------------------------------------------------

    /** Draws and forgets every band queued this frame. Called with the level's matrices current. */
    static void flush() {
        int count = used / STRIDE;
        used = 0;
        if (count < 3 || !on()) return;
        count -= count % 3;
        int texture = SceneCopy.take();
        if (texture < 0) return;
        try {
            RenderSystem.setShader(() -> shader);
            RenderSystem.setShaderTexture(0, texture);
            shader.safeGetUniform("ScreenSize").set((float) SceneCopy.width(), (float) SceneCopy.height());
            shader.safeGetUniform("HeroesBend").set(strength());
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.depthMask(false);
            BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_TEX_COLOR);
            float[] q = queue;
            for (int v = 0; v < count; v++) {
                int i = v * STRIDE;
                out.addVertex(canvas.m, q[i], q[i + 1], q[i + 2]).setUv(q[i + 3], q[i + 4])
                        .setColor(q[i + 5], q[i + 6], q[i + 7], q[i + 8]);
            }
            MeshData mesh = out.build();
            if (mesh != null) BufferUploader.drawWithShader(mesh);
            framesBent++;
        } catch (RuntimeException failure) {
            broken = true;
            HeroesEvolved.LOGGER.warn("Refraction failed to draw and is now off", failure);
        } finally {
            RenderSystem.setShader(net.minecraft.client.renderer.GameRenderer::getPositionColorShader);
        }
    }
}
