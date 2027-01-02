package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.compat.iris.IrisLink;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.dimension.BuiltinDimensionTypes;
import org.lwjgl.opengl.GL11C;
import org.lwjgl.opengl.GL14C;
import org.lwjgl.opengl.GL30C;
import org.lwjgl.system.MemoryUtil;
import org.jetbrains.annotations.Nullable;

import java.util.function.Consumer;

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

    /** For {@code RenderSystem.setShader}: vanilla's {@code position_color}, or the lightning shader under a pack (or, in the End, the eyes': {@link #holed}). */
    public static ShaderInstance positionColor() {
        return !pack() ? GameRenderer.getPositionColorShader() : holed() ? GameRenderer.getRendertypeEyesShader() : GameRenderer.getRendertypeLightningShader();
    }

    // ------------------------------------------------------------------ the End, under Complementary

    /**
     * Whether the pack's lightning program is full of holes here. In the End, Complementary keeps it for the light a dying Ender Dragon
     * gives off: it throws away four pixels of every five and draws the fifth fifteen times as bright. Everything of ours was drawn so,
     * all through the End's fights: rock, plates and shells could be seen through, and the user's pack is this one. Its program for a
     * creature's glowing eyes draws a colour whole, full bright, into the picture alone, so there ours goes through that one. (Iris has
     * that one always add to what is behind it: {@link #mixes}.)
     *
     * <p>"Here" is wherever Iris gives the pack's End: the End itself, and any place with the End's sky, which the new world's End and the
     * Asylum have.
     */
    public static boolean holed() {
        var level = Minecraft.getInstance().level;
        return level != null && (level.dimension() == Level.END || BuiltinDimensionTypes.END_EFFECTS.equals(level.dimensionType().effectsLocation()))
                && pack() && IrisLink.complementary();
    }

    /**
     * A creature's corner, exactly as vanilla has it ({@code NEW_ENTITY}), but ours: Iris reads that very object with a longer step (it adds
     * to every corner of it in a {@code BufferBuilder}, which these don't come from), and everything drawn so was gone.
     */
    private static final VertexFormat CORNER = VertexFormat.builder().add("Position", VertexFormatElement.POSITION).add("Color", VertexFormatElement.COLOR).add("UV0", VertexFormatElement.UV0)
            .add("UV1", VertexFormatElement.UV1).add("UV2", VertexFormatElement.UV2).add("Normal", VertexFormatElement.NORMAL).padding(1).build();
    private static final ResourceLocation WHITE = ResourceLocation.withDefaultNamespace("textures/misc/white.png");
    /** The eyes program raises every colour to the power of 1.5: this undoes it, for each of the 256 a corner can have. */
    private static final double UNDOES = 2 / 3D;
    private static final byte[] TONES = new byte[256];
    static { for (int i = 0; i < 256; i++) TONES[i] = (byte) Math.round(255 * Math.pow(i / 255D, UNDOES)); }
    private static ByteBufferBuilder corners, order;

    /** Whether {@code mesh} is one of ours, on its way to the eyes program, which takes a creature's corners and not only a place and a colour. */
    public static boolean asks(MeshData mesh) {
        return mesh.drawState().format() == DefaultVertexFormat.POSITION_COLOR && RenderSystem.getShader() == GameRenderer.getRendertypeEyesShader();
    }

    /** {@code mesh} drawn by {@code draw} as {@link #asks} has it: the same shapes and colours, with all a creature's corner has besides (mixin/WholeEffectsMixin). {@code again}: it can be drawn twice ({@link #under}). */
    public static void whole(MeshData mesh, boolean again, Consumer<MeshData> draw) {
        if (corners == null) { corners = new ByteBufferBuilder(1 << 18); order = new ByteBufferBuilder(1 << 12); }
        var state = mesh.drawState();
        MeshData all;
        try (mesh) {
            int n = state.vertexCount(), step = CORNER.getVertexSize();
            long from = MemoryUtil.memAddress(mesh.vertexBuffer()), to = corners.reserve(n * step);
            for (int i = 0; i < n; i++, from += 16, to += step) {
                MemoryUtil.memCopy(from, to, 12);
                for (int k = 12; k < 15; k++) MemoryUtil.memPutByte(to + k, TONES[MemoryUtil.memGetByte(from + k) & 255]);
                MemoryUtil.memPutByte(to + 15, MemoryUtil.memGetByte(from + 15));
                MemoryUtil.memPutFloat(to + 16, .5F);
                MemoryUtil.memPutFloat(to + 20, .5F);
                MemoryUtil.memPutInt(to + 24, OverlayTexture.NO_OVERLAY);
                MemoryUtil.memPutInt(to + 28, LightTexture.FULL_BRIGHT);
                MemoryUtil.memPutInt(to + 32, 127 << 8);
            }
            all = new MeshData(corners.build(), new MeshData.DrawState(CORNER, n, state.indexCount(), state.mode(), state.indexType()));
            if (mesh.indexBuffer() != null) all.sortQuads(order, RenderSystem.getVertexSorting());
            if (again && !GL11C.glIsEnabled(GL11C.GL_BLEND)) under(mesh, draw);
        }
        int texture = RenderSystem.getShaderTexture(0);
        float[] tint = RenderSystem.getShaderColor().clone();
        RenderSystem.setShaderTexture(0, WHITE);
        mix = mixing();
        RenderSystem.setShaderColor((float) Math.pow(tint[0], UNDOES), (float) Math.pow(tint[1], UNDOES), (float) Math.pow(tint[2], UNDOES), tint[3]);
        try { draw.accept(all); }
        finally {
            mix = null;
            RenderSystem.setShaderTexture(0, texture);
            RenderSystem.setShaderColor(tint[0], tint[1], tint[2], tint[3]);
        }
    }

    /**
     * What is solid goes on once first, just behind itself, through the pack's program for plain shapes: the eyes' own writes the picture and
     * nothing of what a pixel is made of, so a pillar's shine and grain, from behind, stood on the front of a shell.
     */
    private static void under(MeshData mesh, Consumer<MeshData> draw) {
        ShaderInstance eyes = RenderSystem.getShader();
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        RenderSystem.enablePolygonOffset();
        RenderSystem.polygonOffset(1, 1);
        try { draw.accept(mesh); }
        finally {
            RenderSystem.polygonOffset(0, 0);
            RenderSystem.disablePolygonOffset();
            RenderSystem.setShader(() -> eyes);
        }
    }

    /** How what is being drawn goes over what is behind it, while {@link #whole} draws: empty for not at all, it covers it. */
    private static int @Nullable [] mix;
    private static int[] mixing() {
        return GL11C.glIsEnabled(GL11C.GL_BLEND) ? new int[]{GL11C.glGetInteger(GL14C.GL_BLEND_SRC_RGB), GL11C.glGetInteger(GL14C.GL_BLEND_DST_RGB),
                GL11C.glGetInteger(GL14C.GL_BLEND_SRC_ALPHA), GL11C.glGetInteger(GL14C.GL_BLEND_DST_ALPHA)} : new int[0];
    }
    private static void mix(int[] how) {
        if (how.length == 0) { GL11C.glDisable(GL11C.GL_BLEND); return; }
        GL11C.glEnable(GL11C.GL_BLEND);
        GL14C.glBlendFuncSeparate(how[0], how[1], how[2], how[3]);
    }
    /**
     * {@code draw}, once the pack's program is on, with the blending that was asked for and not the program's own. Straight to OpenGL, and put
     * back after: Iris holds the game's own switches still while the program is on. False if nothing of ours is being drawn.
     */
    public static boolean mixes(Runnable draw) {
        if (mix == null) return false;
        int[] theirs = mixing();
        mix(mix);
        try { draw.run(); }
        finally { mix(theirs); }
        return true;
    }

    /** {@link RenderType#lightning()}, whole in the End too ({@link #holed}). */
    public static RenderType lightning() {
        return holed() ? Types.LIGHT : RenderType.lightning();
    }

    /** {@link RenderType#debugQuads()} (blended, both sides), drawn with the lightning shader under a pack. */
    public static RenderType debugQuads() {
        return pack() ? Types.QUADS : RenderType.debugQuads();
    }

    /** Vanilla's debug quads and lightning with {@link #positionColor} in place of their own shaders; every other state is vanilla's. */
    private static final class Types extends RenderType {
        static final RenderType QUADS = create(HeroesEvolved.MOD_ID + "_effect_quads", DefaultVertexFormat.POSITION_COLOR,
                VertexFormat.Mode.QUADS, 1536, false, true, CompositeState.builder()
                        .setShaderState(new RenderStateShard.ShaderStateShard(EffectShaders::positionColor))
                        .setTransparencyState(TRANSLUCENT_TRANSPARENCY)
                        .setCullState(NO_CULL)
                        .createCompositeState(false));
        static final RenderType LIGHT = create(HeroesEvolved.MOD_ID + "_effect_light", DefaultVertexFormat.POSITION_COLOR,
                VertexFormat.Mode.QUADS, 1536, false, true, CompositeState.builder()
                        .setShaderState(new RenderStateShard.ShaderStateShard(EffectShaders::positionColor))
                        .setWriteMaskState(COLOR_DEPTH_WRITE)
                        .setTransparencyState(LIGHTNING_TRANSPARENCY)
                        .setOutputState(WEATHER_TARGET)
                        .createCompositeState(false));

        private Types(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling, boolean sort,
                      Runnable setup, Runnable clear) {
            super(name, format, mode, size, crumbling, sort, setup, clear);
        }
    }
}
