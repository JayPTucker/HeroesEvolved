package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.compat.iris.IrisLink;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.sword.KatanaMotion;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.function.Function;

/**
 * The air a cut of Hiro's sword leaves behind it: one thin pale sheet where the blade has just been, brightest at the edge
 * and along the point's own line, gone a tick and a half after it. It is worked out from the cut itself, not from the
 * frames drawn, so it is as smooth at thirty frames a second as at two hundred.
 */
public final class KatanaTrail {
    /** How long it lasts behind the blade, in ticks, and how finely it is cut up. */
    private static final float LASTS = 1.4F, STEP = .04F;
    /** Up the blade, in the sword model's sixteenths: where the sheet fades out toward the guard, its body, and the point. */
    private static final float INNER = 15.5F, OUTER = 23.4F, POINT = 25.4F;

    private KatanaTrail() {}

    /**
     * {@code at} gives the sword's matrix (from its model's sixteenths) at any age of the cut, in {@code pose}'s space.
     * {@code line} is half the width of a line drawn along the point's path, turned to face an eye at the origin of that
     * space: in first person the sheet is seen edge on and all but vanishes. 0 for none.
     */
    public static void draw(PoseStack pose, MultiBufferSource buffers, ArmPose cut, float age, Function<Float, Matrix4f> at, float strength, float line) {
        if (IrisLink.shadowPass() || strength <= 0) return;
        // The thrust turns the blade over to point it before it goes: only its going leaves a line.
        float begin = KatanaMotion.SWING + (cut == ArmPose.KATANA_TSUKI ? 1.2F : .25F);
        float end = KatanaMotion.THROUGH + .5F, from = Math.max(begin, age - LASTS), to = Math.min(age, end);
        if (to - from < .02F) return;
        VertexConsumer out = buffers.getBuffer(Air.SHEET);
        Matrix4f m = pose.last().pose();
        int n = Math.max(2, (int) Math.ceil((to - from) / STEP));
        Vector3f[] before = null;
        Vector3f edge = null;
        float beforeA = 0;
        for (int i = 0; i <= n; i++) {
            float t = from + (to - from) * i / n;
            Matrix4f sword = at.apply(t);
            Vector3f[] now = {point(sword, INNER), point(sword, OUTER), point(sword, POINT)};
            float a = (1 - Beats.between(age - t, 0, LASTS)) * strength;
            a *= a;
            if (before != null) {
                quad(out, m, before[0], before[1], now[1], now[0], 0, .24F * beforeA, .24F * a, 0);
                quad(out, m, before[1], before[2], now[2], now[1], .24F * beforeA, .85F * beforeA, .85F * a, .24F * a);
                Vector3f across = new Vector3f(now[2]).sub(before[2]).cross(now[2]);
                if (line > 0 && across.lengthSquared() > 1e-8F) {
                    across.normalize(line * (float) Math.sqrt(a));
                    Vector3f last = edge == null ? across : edge;
                    for (int side = -1; side <= 1; side += 2)
                        quad(out, m, new Vector3f(before[2]).fma(side, last), before[2], now[2], new Vector3f(now[2]).fma(side, across), 0, .6F * beforeA, .6F * a, 0);
                    edge = across;
                }
            }
            before = now;
            beforeA = a;
        }
    }

    private static Vector3f point(Matrix4f sword, float up) {
        float t = (up - 8.6F) / 17;
        return sword.transformPosition(new Vector3f(8, up, 8.2F - .6F * t * t));
    }

    private static void quad(VertexConsumer out, Matrix4f m, Vector3f a, Vector3f b, Vector3f c, Vector3f d, float ka, float kb, float kc, float kd) {
        vertex(out, m, a, ka); vertex(out, m, b, kb); vertex(out, m, c, kc); vertex(out, m, d, kd);
    }

    private static void vertex(VertexConsumer out, Matrix4f m, Vector3f p, float a) {
        out.addVertex(m, p.x, p.y, p.z).setColor(.86F, .93F, 1F, a);
    }

    /** Pale, blended, seen from both sides, and never in the depth buffer, or it would hide the blade drawn after it. */
    private static final class Air extends RenderType {
        static final RenderType SHEET = create(HeroesEvolved.MOD_ID + "_katana_air", DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS, 1536, false, true,
                CompositeState.builder().setShaderState(new RenderStateShard.ShaderStateShard(EffectShaders::positionColor))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY).setCullState(NO_CULL).setWriteMaskState(COLOR_WRITE).createCompositeState(false));

        private Air(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling, boolean sort, Runnable setup, Runnable clear) {
            super(name, format, mode, size, crumbling, sort, setup, clear);
        }
    }
}
