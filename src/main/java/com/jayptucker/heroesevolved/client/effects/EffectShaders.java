package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.compat.iris.IrisLink;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import org.lwjgl.opengl.GL30C;

/**
 * The shader our vertex-coloured effects draw with (set pieces, lightning strokes, the cold dome, coats, the intro's
 * blast): vanilla's own {@code position_color}, unless a shader pack is on.
 * <p>
 * Under a shader pack Iris swaps vanilla's world shaders for the pack's programs. {@code position_color} becomes the
 * pack's {@code gbuffers_basic} (meant for block outlines and leads), which in Complementary lights every shape like a
 * wall (glows dim at night and wash white at noon) and colours each triangle with one vertex's colour, so a soft ring,
 * whose edges are transparent, breaks into dashes and a fading tail into steps. Vanilla's lightning shader takes the
 * same vertices (position and colour) and becomes the pack's {@code gbuffers_lightning}: full bright, smooth colour, no
 * alpha cut, written straight into the scene, which is how the pack draws dragon beams and modded glows. So while a
 * pack is on our effects draw with that: they look as they do without shaders, and the pack's bloom and grade still
 * apply. A shader of our own does not work: Iris skips every draw with a shader it doesn't know unless the player has
 * turned on "allow unknown shaders" in its config. Without a pack (and with Iris's shaders off) every getter here
 * returns vanilla's own, so nothing changes.
 * <p>
 * Not in Iris's shadow pass, where vanilla's {@code position_color} is the pack's shadow program as before. Effects drawn
 * at events that fire in that pass skip it ({@link IrisLink#shadowPass()}).
 */
public final class EffectShaders {
    private EffectShaders() {}

    /** Whether effects draw with the pack's lightning program now: a shader pack is on, outside its shadow pass. */
    public static boolean pack() {
        return IrisLink.shadersOn() && !IrisLink.shadowPass();
    }

    /**
     * How much brighter blended and glowing effects draw under a pack. The pack's sky is brighter than vanilla's and its
     * tonemap pulls whites down, so a soft white vapour (a contrail, a shockwave) matched the haze behind it and read
     * grey, and a faint ring vanished. Iris passes {@code ColorModulator} on to the pack's program, so
     * {@code RenderSystem.setShaderColor(lift, lift, lift, 1)} lifts them without touching any art's colours.
     */
    public static final float PACK_LIFT = 1.35F;

    /** The colour factor for blended and glowing passes now: {@link #PACK_LIFT} under a pack, 1 without. */
    public static float lift() {
        return pack() ? PACK_LIFT : 1F;
    }

    /**
     * Whether what is drawn next goes into the picture alone, under Complementary. Its lightning program also writes down what each pixel is
     * made of (which way it faces, how it reflects, how much sky it sees), and light laid over a wall wrote over the wall's: the whole disc
     * of a candle's glow, out to where there is no light left in it, stood on the wall as a hard, bluish round. Only that pack, because its
     * first buffer is the picture; in another the picture could be one of those left out. Give it back after.
     */
    public static void light(boolean only) {
        if (only == lightOnly || only && !(pack() && IrisLink.complementary())) return;
        lightOnly = only;
        for (int buffer = 1; buffer < 4; buffer++) GL30C.glColorMaski(buffer, !only, !only, !only, !only);
    }
    private static boolean lightOnly;

    /** For {@code RenderSystem.setShader}: vanilla's {@code position_color}, or the lightning shader under a pack. */
    public static ShaderInstance positionColor() {
        return pack() ? GameRenderer.getRendertypeLightningShader() : GameRenderer.getPositionColorShader();
    }

    /** {@link RenderType#debugQuads()} (blended, both sides), drawn with the lightning shader under a pack. */
    public static RenderType debugQuads() {
        return pack() ? Types.QUADS : RenderType.debugQuads();
    }

    /** Vanilla's debug quads with the lightning shader in place of {@code position_color}; every other state is vanilla's. */
    private static final class Types extends RenderType {
        static final RenderType QUADS = create(HeroesEvolved.MOD_ID + "_effect_quads", DefaultVertexFormat.POSITION_COLOR,
                VertexFormat.Mode.QUADS, 1536, false, true, CompositeState.builder()
                        .setShaderState(RENDERTYPE_LIGHTNING_SHADER)
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .createCompositeState(false));

        private Types(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling, boolean sort,
                      Runnable setup, Runnable clear) {
            super(name, format, mode, size, crumbling, sort, setup, clear);
        }
    }
}
