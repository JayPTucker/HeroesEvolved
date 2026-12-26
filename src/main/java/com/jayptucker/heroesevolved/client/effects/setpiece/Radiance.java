package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.EffectShaders;
import com.jayptucker.heroesevolved.client.effects.SceneCopy;
import com.jayptucker.heroesevolved.client.effects.SceneDepth;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Light worked out pixel by pixel, for what {@link Canvas}'s plain-coloured triangles can never be: a star with a boiling
 * face and a streaming corona, plasma braided along a field line, glass that bends the world behind it, caustics that
 * crawl over the real ground, and light that falls on every surface near it and throws bodies' shadows.
 *
 * <p>Pieces call these in every pass and they answer in the SOFT one, so a piece just calls them; nothing needs an
 * {@code if (c.glow())}. {@link #flush} draws the frame's queue between the soft and glow passes with one shader
 * ({@code shaders/core/heroes_radiance}, which holds every look), in the order that lets glass bend what is behind it:
 * marks and light on the ground, stars and iron, glass, then everything that only glows. Its blend is premultiplied, so light has
 * a body at noon and only adds by night.</p>
 *
 * <p>Under a shader pack Iris skips every shader that is not the pack's, so {@link RadianceTiles} bakes each look to a
 * small texture before the world is drawn and the same shapes are drawn with those.</p>
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class Radiance {
    /** The looks, in the shader's own numbering ({@code Cloth}). */
    enum Cloth { GLOW, STAR, CORONA, PLASMA, RAYS, COLUMN, HALO, ECLIPSE, SPECTRUM, GLASS, LAMP, CAUSTIC, SCAR, DRAIN, VEIL, FIELD, IRON, RIFT, SKIN, DUSK, DUST }
    /** Drawn over the ground through a box round it, not on a shape of their own. */
    private static final Cloth[] LAID = {Cloth.DUSK, Cloth.DRAIN, Cloth.SCAR, Cloth.RIFT, Cloth.FIELD, Cloth.CAUSTIC, Cloth.LAMP};
    private static final Cloth[] SHINING = {Cloth.VEIL, Cloth.RAYS, Cloth.GLOW, Cloth.CORONA, Cloth.COLUMN, Cloth.HALO, Cloth.SPECTRUM, Cloth.PLASMA, Cloth.ECLIPSE};

    public static final ResourceLocation PATTERNS = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/effects/radiance.png");
    /** Position, uv, four numbers for the look (UV1 and UV2, in 256ths), colour, normal. Its own order, so Iris never widens it. */
    static final VertexFormat FORMAT = VertexFormat.builder().add("Position", VertexFormatElement.POSITION).add("UV0", VertexFormatElement.UV0)
            .add("UV1", VertexFormatElement.UV1).add("UV2", VertexFormatElement.UV2).add("Color", VertexFormatElement.COLOR)
            .add("Normal", VertexFormatElement.NORMAL).padding(1).build();
    /** Floats a corner in the queue: position 3, uv 2, how 4, colour 4, normal 3. */
    static final int STRIDE = 16;
    private static final int MOST_CORNERS = 120_000, MOST_LAMPS = 8;

    static ShaderInstance shader;
    static boolean broken;
    private static boolean patterned;
    private static int framesLit;

    /** One look's corners this frame, all on one clock (a piece held in stopped time has its own). */
    static final class Batch {
        final Cloth cloth;
        float clock;
        float[] v = new float[STRIDE * 64];
        int corners;
        Batch(Cloth cloth) { this.cloth = cloth; }
    }
    private record Lamp(Vec3 at, float r, float[] tint, float power, float shadows, float web, float seed, float clock) {}

    @SuppressWarnings("unchecked")
    private static final List<Batch>[] QUEUE = new List[Cloth.values().length];
    private static final List<Lamp> LAMPS = new ArrayList<>();
    private static final List<Batch> SPARE = new ArrayList<>();
    static { for (int i = 0; i < QUEUE.length; i++) QUEUE[i] = new ArrayList<>(2); }

    private Radiance() {}

    @SubscribeEvent
    public static void shaders(RegisterShadersEvent event) {
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "heroes_radiance"), FORMAT),
                    s -> { shader = s; broken = false; });
        } catch (IOException | RuntimeException failed) {
            broken = true;
            HeroesEvolved.LOGGER.warn("Radiance is off: its shader did not load", failed);
        }
    }

    /** How many frames it has drawn in (previews check it really ran). */
    public static int framesLit() { return framesLit; }
    /** Its shader never loaded: the plainest shapes stand in, so no move is ever invisible. */
    private static boolean crude() { return broken || shader == null; }

    // =====================================================================================================
    // Shapes
    // =====================================================================================================

    /** A soft light at a point. {@code heart} is how much of it burns white, {@code uneven} how far from round it is. */
    static void glow(Canvas c, Vec3 at, float r, float[] tint, float a, float heart, float uneven, float seed) {
        if (skip(c, a, r)) { if (crude() && c.glow()) c.glow(at, r * .6F, tint, a * .7F); return; }
        a *= near(c, at, r);
        card(c, Cloth.GLOW, at, null, r, 0, tint, a, heart, uneven, seed, Math.min(1.5F, r * .3F));
    }
    /**
     * A billow of dust or smoke: one card where a {@link Canvas#cloud} of its size is a thousand corners or more, and softer.
     * {@code under} (0 to 1) is how much teal fire shows on its underside. Tell {@code tint} for noon: night darkens it here.
     */
    static void dust(Canvas c, Vec3 at, float r, float[] tint, float a, float under, float ragged, float seed) {
        if (skip(c, a, r)) { if (crude() && c.soft()) c.cloud(at, r * .7F, r * .55F, r * .7F, (int) (seed * 7), 0, a * .6F, Shades.smoke(c, tint, 0)); return; }
        float day = .16F + .84F * AuroraShapes.unit((c.daylight - .2F) / .8F);
        card(c, Cloth.DUST, at, null, r, 0, new float[] {tint[0] * day, tint[1] * day, tint[2] * day}, a * near(c, at, r), seed, under, ragged, Math.min(3, r * .4F));
    }
    /** A star: a ball of boiling gold. {@code heat} from an ember (0) to white-gold (1); {@code spots} its sunspots. */
    static void star(Canvas c, Vec3 at, float r, float a, float heat, float spots, float seed) {
        if (skip(c, a, r)) { if (crude() && c.glow()) { c.glow(at, r * 1.2F, Canvas.rgb(0xFFE9B0), a); } return; }
        card(c, Cloth.STAR, at, null, r, 0, WARM, a * near(c, at, r), seed, heat, spots, 1);
    }
    /**
     * What streams off a star whose edge is at {@code limb}, out to {@code reach}: facing the camera, or lying across
     * {@code axis}. {@code open} (0 to 1) is how far it has streamed yet.
     */
    static void corona(Canvas c, Vec3 at, Vec3 axis, float limb, float reach, float[] tint, float a, float streams, float open, float seed) {
        if (skip(c, a, reach)) { if (crude() && c.glow()) c.glow(at, reach * .6F, tint, a * .5F); return; }
        card(c, Cloth.CORONA, at, axis, reach, 0, tint, a * near(c, at, reach), seed, limb / reach, streams, open);
    }
    /** The moon's black face of radius {@code r} with light creeping round it, and a bead of sun ({@code gem}) at {@code turn}. */
    static void eclipse(Canvas c, Vec3 at, Vec3 axis, float r, float a, float turn, float gem, float[] tint, float seed) {
        if (skip(c, a, r)) { if (crude() && c.glow()) c.ring(at, axis == null ? c.camera().subtract(at) : axis, r, r * .1F, 0, Mth.TWO_PI, tint, a); return; }
        card(c, Cloth.ECLIPSE, at, axis, r * 2.2F, 0, tint, a * near(c, at, r), seed, 1 / 2.2F, Mth.positiveModulo(turn, 1), gem);
    }

    /** Plasma along {@code line}, {@code w} half as wide as its haze at each point. {@code ragged} is how far its strands stray. */
    static void plasma(Canvas c, Vec3[] line, float[] w, float[] a, float[] tint, float ragged, float heat, float seed) {
        if (skip(c, 1, 1)) { if (crude() && c.glow()) c.ribbon(line, w, tint, a); return; }
        ribbon(c, Cloth.PLASMA, line, w, a, tint, ragged, seed, heat, false);
    }
    /** Once round and a seventh over: a {@link #hoop} that long has no seam, for its ends lie over one another and one fades in as the other fades out. */
    static final float ROUND = Mth.TWO_PI * 8 / 7;
    /** The same closed into a ring across {@code axis}, from {@code from} round to {@code to}. It has a body from every side. */
    static void hoop(Canvas c, Vec3 at, Vec3 axis, float r, float w, float from, float to, float[] tint, float a, float ragged, float heat, float seed) {
        if (a < .004F || r < .01F || c.solid()) return;
        int n = Math.clamp((int) (r * 10 * (to - from) / Mth.TWO_PI) + 18, 18, 72);
        Vec3[] b = AuroraShapes.across(axis), line = new Vec3[n + 1];
        float[] wide = new float[n + 1], al = new float[n + 1];
        boolean whole = Math.abs(to - from - Mth.TWO_PI) < .01F;
        for (int i = 0; i <= n; i++) {
            float k = i / (float) n;
            line[i] = AuroraShapes.on(at, b, from + (to - from) * k, r);
            wide[i] = w; al[i] = whole ? a : a * Math.min(1, Math.min(k, 1 - k) * 8);
        }
        plasma(c, line, wide, al, tint, ragged, heat, seed);
    }
    /** A pillar or shaft of light from {@code from} to {@code to}, soft where it meets anything. */
    static void column(Canvas c, Vec3 from, Vec3 to, float w0, float w1, float a0, float a1, float[] tint, float streaming, float seed) {
        if (skip(c, Math.max(a0, a1), 1)) { if (crude() && c.glow()) c.ribbon(new Vec3[] {from, to}, new float[] {w0, w1}, tint, new float[] {a0, a1}); return; }
        int n = 8;
        Vec3[] line = AuroraShapes.line(from, to, n);
        float[] w = new float[n + 1], a = new float[n + 1];
        for (int i = 0; i <= n; i++) { float k = i / (float) n; w[i] = Mth.lerp(k, w0, w1); a[i] = Mth.lerp(k, a0, a1); }
        column(c, line, w, a, tint, streaming, seed);
    }
    static void column(Canvas c, Vec3[] line, float[] w, float[] a, float[] tint, float streaming, float seed) {
        if (skip(c, 1, 1)) { if (crude() && c.glow()) c.ribbon(line, w, tint, a); return; }
        ribbon(c, Cloth.COLUMN, line, w, a, tint, streaming, seed, .5F, true);
    }

    /**
     * Shafts of light through the air, out of {@code from} along {@code aim} to {@code reach}, opening {@code spread}
     * radians either side: a fan that always turns its face to the camera, so it is a volume and never a sheet.
     */
    static void rays(Canvas c, Vec3 from, Vec3 aim, float start, float reach, float spread, float[] tint, float a, float many, float fade, float seed) {
        if (skip(c, a, reach)) { if (crude() && c.glow()) c.ribbon(new Vec3[] {from, from.add(aim.scale(reach))}, new float[] {.05F, reach * spread * .5F}, tint, new float[] {a * .4F, 0}); return; }
        Vec3 f = AuroraShapes.norm(aim), s = f.cross(c.camera().subtract(from));
        s = s.lengthSqr() < 1e-6 ? AuroraShapes.across(f)[0] : s.normalize();
        int n = Math.clamp((int) (spread * 14), 6, 40);
        Batch q = batch(c, Cloth.RAYS);
        for (int i = 0; i < n; i++) {
            float x0 = i * 2F / n - 1, x1 = (i + 1) * 2F / n - 1;
            Vec3 d0 = f.scale(Math.cos(x0 * spread)).add(s.scale(Math.sin(x0 * spread))), d1 = f.scale(Math.cos(x1 * spread)).add(s.scale(Math.sin(x1 * spread)));
            quad(c, q, from.add(d0.scale(start)), from.add(d1.scale(start)), from.add(d1.scale(reach)), from.add(d0.scale(reach)), x0, 0, x1, 0, x1, 1, x0, 1,
                    many, fade, seed, 1.2F, tint, a, a, a, a);
        }
    }
    /** One soft shaft with parallel or leaning sides, from {@code from} to {@code to}. */
    static void shaft(Canvas c, Vec3 from, Vec3 to, float w0, float w1, float[] tint, float a, float many, float fade, float seed) {
        if (skip(c, a, 1)) { if (crude() && c.glow()) c.ribbon(new Vec3[] {from, to}, new float[] {w0 * 2, w1 * 2}, tint, new float[] {a * .3F, 0}); return; }
        Vec3 side = side(c, from.lerp(to, .5), to.subtract(from));
        Batch q = batch(c, Cloth.RAYS);
        int n = 6;
        for (int i = 0; i < n; i++) {
            float k0 = i / (float) n, k1 = (i + 1F) / n, h0 = Mth.lerp(k0, w0, w1), h1 = Mth.lerp(k1, w0, w1);
            Vec3 p0 = from.lerp(to, k0), p1 = from.lerp(to, k1);
            quad(c, q, p0.subtract(side.scale(h0)), p0.add(side.scale(h0)), p1.add(side.scale(h1)), p1.subtract(side.scale(h1)), -1, k0, 1, k0, 1, k1, -1, k1, many, fade, seed, 1.2F, tint, a, a, a, a);
        }
    }
    /** One hung sheet of shafts, from {@code top} to {@code foot}, {@code w0} and {@code w1} either side along {@code along}: part of a veil that has a place of its own and does not turn to the eye. */
    static void panel(Canvas c, Vec3 top, Vec3 foot, Vec3 along, float w0, float w1, float[] tint, float a, float many, float fade, float seed) {
        if (skip(c, a, 1)) return;
        Batch q = batch(c, Cloth.RAYS);
        quad(c, q, top.subtract(along.scale(w0)), top.add(along.scale(w0)), foot.add(along.scale(w1)), foot.subtract(along.scale(w1)), -1, 0, 1, 0, 1, 1, -1, 1, many, fade, seed, .6F, tint, a, a, a, a);
    }
    /** White light split into its colours, fanning from {@code from}: red on the {@code red} side, violet away from it. */
    static void spectrum(Canvas c, Vec3 from, Vec3 aim, Vec3 red, float reach, float spread, float a, float seed) {
        if (skip(c, a, reach)) return;
        Vec3 f = AuroraShapes.norm(aim), s = AuroraShapes.norm(red);
        int n = 12;
        Batch q = batch(c, Cloth.SPECTRUM);
        for (int i = 0; i < n; i++) {
            float x0 = i / (float) n, x1 = (i + 1F) / n;
            double t0 = (.5 - x0) * 2 * spread, t1 = (.5 - x1) * 2 * spread;
            Vec3 d0 = f.scale(Math.cos(t0)).add(s.scale(Math.sin(t0))), d1 = f.scale(Math.cos(t1)).add(s.scale(Math.sin(t1)));
            Vec3 n0 = from.add(s.scale((.5 - x0) * .14)), n1 = from.add(s.scale((.5 - x1) * .14));
            quad(c, q, n0, n1, n1.add(d1.scale(reach)), n0.add(d0.scale(reach)), x0, 0, x1, 0, x1, 1, x0, 1, seed, 1, 0, .5F, WARM, a, a, a, a);
        }
    }
    /**
     * A halo like the one that stands round the sun in cold air, across {@code axis}: sharp inside at {@code r}, melting
     * outward over {@code w}. {@code colour} (0 to 1) is how much of the spectrum it shows.
     */
    static void halo(Canvas c, Vec3 at, Vec3 axis, float r, float w, float[] tint, float a, float colour, float uneven, float seed) { halo(c, at, axis, r, w, 0, Mth.TWO_PI, tint, a, colour, uneven, seed); }
    static void halo(Canvas c, Vec3 at, Vec3 axis, float r, float w, float from, float to, float[] tint, float a, float colour, float uneven, float seed) {
        if (skip(c, a, r)) { if (crude() && c.glow()) c.ring(at, axis == null ? c.camera().subtract(at) : axis, r, w * .4F, from, to, tint, a * .7F); return; }
        Vec3[] b = AuroraShapes.across(axis == null ? c.camera().subtract(at) : axis);
        // The bright line sits a seventh of the way out from the inner edge, so the shape starts a little inside r.
        float in = r - w * .16F, out = r + w * .84F;
        int n = Math.clamp((int) (r * 12) + 24, 28, 96);
        boolean whole = to - from > Mth.TWO_PI - .01F;
        Batch q = batch(c, Cloth.HALO);
        for (int i = 0; i < n; i++) {
            float k0 = i / (float) n, k1 = (i + 1F) / n, t0 = from + (to - from) * k0, t1 = from + (to - from) * k1;
            float a0 = whole ? a : a * Math.min(1, Math.min(k0, 1 - k0) * 5), a1 = whole ? a : a * Math.min(1, Math.min(k1, 1 - k1) * 5);
            quad(c, q, AuroraShapes.on(at, b, t0, in), AuroraShapes.on(at, b, t1, in), AuroraShapes.on(at, b, t1, out), AuroraShapes.on(at, b, t0, out),
                    k0, -1, k1, -1, k1, 1, k0, 1, colour, uneven, seed, 0, tint, a0, a1, a1, a0);
        }
    }

    // ---- Glass

    /** A lens of real glass across {@code axis}: two bulged faces that magnify whatever is behind them. */
    static void lens(Canvas c, Vec3 at, Vec3 axis, float r, float thick, float a, float bend, float[] tint) {
        if (skip(c, a, r)) { if (crude() && c.glow()) c.ring(at, axis, r, r * .08F, 0, Mth.TWO_PI, tint, a); return; }
        Vec3 n = AuroraShapes.norm(axis);
        Vec3[] b = AuroraShapes.across(n);
        int turns = Math.clamp((int) (r * 14) + 16, 18, 48), rows = 5;
        Batch q = batch(c, Cloth.GLASS);
        for (int face = -1; face <= 1; face += 2) {
            Vec3 out = n.scale(face);
            for (int j = 0; j < turns; j++) {
                double a0 = j * Math.PI * 2 / turns, a1 = (j + 1) * Math.PI * 2 / turns;
                Vec3 d0 = b[0].scale(Math.cos(a0)).add(b[1].scale(Math.sin(a0))), d1 = b[0].scale(Math.cos(a1)).add(b[1].scale(Math.sin(a1)));
                for (int i = 0; i < rows; i++) {
                    // Rows crowd toward the edge, where the face turns fastest.
                    float k0 = Mth.sin(i / (float) rows * Mth.HALF_PI), k1 = Mth.sin((i + 1F) / rows * Mth.HALF_PI);
                    Vec3 m0 = d0.add(d1).scale(.5);
                    if (out.add(m0.scale((k0 + k1) * .75)).dot(c.camera().subtract(at.add(m0.scale(r * k1)))) < 0) continue;
                    Vec3 p0 = at.add(d0.scale(r * k0)).add(out.scale(thick * (1 - k0 * k0))), p1 = at.add(d1.scale(r * k0)).add(out.scale(thick * (1 - k0 * k0))),
                            p2 = at.add(d1.scale(r * k1)).add(out.scale(thick * (1 - k1 * k1))), p3 = at.add(d0.scale(r * k1)).add(out.scale(thick * (1 - k1 * k1)));
                    pane(c, q, p0, p1, p2, p3, AuroraShapes.norm(out.add(d0.scale(1.5 * k0))), AuroraShapes.norm(out.add(d1.scale(1.5 * k0))), AuroraShapes.norm(out.add(d1.scale(1.5 * k1))), AuroraShapes.norm(out.add(d0.scale(1.5 * k1))),
                            k0, k0, k1, k1, bend, .9F, 1, tint, a);
                }
            }
        }
    }
    /** One flat face of cut glass, its corners in order; {@code e0..e3} are 1 where a corner lies on a cut edge. */
    static void facet(Canvas c, Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, Vec3 normal, float e0, float e1, float e2, float e3, float bend, float lit, float[] tint, float a) {
        if (skip(c, a, 1) || normal.dot(c.camera().subtract(p0)) < 0) return;
        pane(c, batch(c, Cloth.GLASS), p0, p1, p2, p3, normal, normal, normal, normal, e0, e1, e2, e3, bend, 1, lit, tint, a);
    }

    // ---- Laid over real ground

    /**
     * Light that falls on whatever is within {@code r}: brighter on faces turned to it, with bodies' shadows thrown away
     * from it. {@code web} (0 to 1) breaks it into caustics, as if it came through glass.
     */
    static void lamp(Canvas c, Vec3 at, float r, float[] tint, float power, boolean shadows, float web, float seed) {
        if (skip(c, power, r) || at.distanceToSqr(c.camera()) > (r + 90) * (r + 90)) return;
        LAMPS.add(new Lamp(at, r, tint, power, shadows ? 1 : 0, web, seed, AuroraShapes.clock(c)));
    }
    /** Sunlight thrown on the ground through moving glass. {@code gathered} (0 to 1) draws its net together and burns it brighter. */
    static void caustic(Canvas c, Vec3 at, float r, float high, float gathered, float[] tint, float a, float rim, float seed) {
        if (skip(c, a, r)) { if (crude() && c.glow()) c.disc(at.add(0, .05, 0), Canvas.UP, r, tint, a * (.2F + .5F * gathered), a * .2F); return; }
        volume(c, Cloth.CAUSTIC, at, r, high, tint, 1, gathered, a, seed, rim, AuroraShapes.clock(c));
    }
    /** A sunspot burned into the ground, {@code heat} from fresh (1) to cold (0). */
    static void scar(Canvas c, Vec3 at, float r, float heat, float dark, float a, float seed) {
        if (skip(c, a, r)) return;
        volume(c, Cloth.SCAR, at, r, 1.4F, GOLDEN, a, heat, dark, seed, 0, AuroraShapes.clock(c));
    }
    /** The ground round a star that is drinking: dark, its light dragged in along curved streaks. */
    static void drain(Canvas c, Vec3 at, float r, float pull, float dark, float a, float[] tint, float seed) {
        if (skip(c, a, r)) return;
        volume(c, Cloth.DRAIN, at, r, 3, tint, a, pull, dark, seed, 0, AuroraShapes.clock(c));
    }
    /**
     * The moon's shadow, {@code r} blocks every way from {@code at}, somebody's feet: twilight on everything in it, the light left near
     * its edge falling as crescents, and a sunset all the way round the rim ({@link TotalityArt}).
     */
    static void dusk(Canvas c, Vec3 at, float r, float dark, float rim, float a, float[] tint, float seed) {
        if (skip(c, a, r)) { if (crude() && c.glow()) c.ring(at.add(0, .1, 0), Canvas.UP, r, .12F, 0, Mth.TWO_PI, tint, a); return; }
        volume(c, Cloth.DUSK, at, r, r, tint, a, dark, rim, seed, 0, AuroraShapes.clock(c));
    }

    // ---- A force field

    /**
     * A force field's wall as it stands this frame ({@link FieldArt}).
     *
     * @param power    how much of it is there to be seen, and {@code far} how far off nothing of it is
     * @param within   whether the eye is inside it
     * @param hit      where the beam is, or last was, on it; {@code burning} how far across the hole is that it has burnt there
     * @param torn     how far each of its first four skins has torn from there
     * @param gapAt    the middle of the opening in all of it, and {@code gap} how far that reaches (under 0: none)
     * @param rings    four touches on it: where, and how old in ticks; {@code rung} how hard each was
     */
    record Skin(com.jayptucker.heroesevolved.forcefield.FieldGeometry.Shape shape, int skins, float[] tint, float power, float far, boolean within, Vec3 hit, float burning, float[] torn, Vec3 gapAt, float gap,
                Vec3[] rings, float[] ages, float[] rung, float clock) {}
    private static final List<Skin> SKINS = new ArrayList<>();
    static void skin(Canvas c, Skin s) { if (!skip(c, s.power, 1)) SKINS.add(s); }

    // ---- Aurora

    /** Whether curtains are drawn pixel by pixel this frame; if not, {@link AuroraShapes#sheet} draws its plain-coloured ones. */
    static boolean weaves() { return !crude(); }

    /**
     * A sheet of aurora: {@code at[j][i]} is column j's point from the hem (i = 0) to the top, {@code a} how much of it
     * is there and {@code lit} how struck it is. {@code tall} is its height in blocks (its rays keep to its scale),
     * {@code red} how far a storm has turned it, {@code even} how alike its rays are, {@code hue} how far up the colours
     * run and {@code climb} how fast light climbs it.
     */
    static void veil(Canvas c, Vec3[][] at, float[][] a, float[][] lit, float tall, float red, float even, float hue, float climb, float seed) {
        if (skip(c, 1, 1)) return;
        int n = at.length, rows = at[0].length - 1;
        Batch q = batch(c, Cloth.VEIL);
        float[] tint = {red, even, hue * .5F};
        float[][][] face = new float[n][rows + 1][];
        float[] run = new float[n];
        for (int j = 1; j < n; j++) run[j] = run[j - 1] + (float) at[j][0].distanceTo(at[j - 1][0]);
        for (int j = 0; j < n; j++) for (int i = 0; i <= rows; i++) {
            Vec3 l = at[Math.max(0, j - 1)][i], r = at[Math.min(n - 1, j + 1)][i], d = at[j][Math.max(0, i - 1)], u = at[j][Math.min(rows, i + 1)];
            double ax = r.x - l.x, ay = r.y - l.y, az = r.z - l.z, bx = u.x - d.x, by = u.y - d.y, bz = u.z - d.z;
            double x = ay * bz - az * by, y = az * bx - ax * bz, z = ax * by - ay * bx, size = Math.sqrt(x * x + y * y + z * z);
            face[j][i] = size < 1e-9 ? new float[] {0, 0, 1} : new float[] {(float) (x / size), (float) (y / size), (float) (z / size)};
        }
        for (int j = 0; j + 1 < n; j++) for (int i = 0; i < rows; i++) {
            if (a[j][i] + a[j + 1][i] + a[j][i + 1] + a[j + 1][i + 1] < .012F) continue;
            for (int k = 0; k < 4; k++) {
                int x = k == 1 || k == 2 ? j + 1 : j, y = k > 1 ? i + 1 : i;
                float[] f = face[x][y];
                corner(c, q, at[x][y], run[x], y / (float) rows, seed, Math.min(4, lit[x][y]), tall, climb, tint, a[x][y], f[0], f[1], f[2]);
            }
        }
    }
    /**
     * Aurora lying on the ground: a patch of night with a bright rippling hem at {@code r}, whose rays reach further in as
     * {@code full} goes from 0 to 1. It tells where something is about to land, and fills as it does.
     */
    static void field(Canvas c, Vec3 at, float r, float high, float full, float a, float bright, float dark, float red, float seed) {
        if (skip(c, a, r)) { if (crude() && c.glow()) c.ring(at.add(0, .06, 0), Canvas.UP, r, .12F, 0, Mth.TWO_PI, AuroraShapes.GREEN, a); return; }
        volume(c, Cloth.FIELD, at, r + .1F, high, new float[] {red, dark, bright * .5F}, a, full, 0, seed, 0, AuroraShapes.clock(c));
    }
    /** The same down a lane from {@code from} to {@code to}, {@code half} blocks either side: it runs along it as it fills. */
    static void lane(Canvas c, Vec3 from, Vec3 to, float half, float high, float full, float a, float bright, float dark, float red, float seed) {
        if (skip(c, a, half)) { if (crude() && c.glow()) c.ribbon(new Vec3[] {from, to}, new float[] {half, half}, AuroraShapes.GREEN, new float[] {a * .2F, a * .2F}); return; }
        Vec3 way = to.subtract(from);
        volume(c, Cloth.FIELD, from.lerp(to, .5), (float) way.length() * .5F, high, new float[] {red, dark, bright * .5F}, a, full, half, seed, (float) (Mth.positiveModulo(Math.atan2(way.z, way.x) / (Math.PI * 2), 1) * 16), AuroraShapes.clock(c));
    }
    /**
     * The ground split open over a place where something is about to land, light in the dark below it. {@code full} (0 to 1)
     * is how far it has opened, and past 1 how far it has cooled again (2 is cold). A circle, with nothing inside
     * {@code hollow}.
     */
    static void rift(Canvas c, Vec3 at, float r, float hollow, float full, float[] tint, float a, float seed) { rift(c, at, r, hollow, 0, 0, full, tint, a, seed); }
    /** The same over a slice {@code half} radians either side of {@code way}. */
    static void rift(Canvas c, Vec3 at, Vec3 way, float half, float r, float hollow, float full, float[] tint, float a, float seed) {
        rift(c, at, r, hollow, half > 3 ? 0 : -half, turn(way), full, tint, a, seed);
    }
    /** The same down a lane from {@code from} to {@code to}, {@code half} blocks either side: it opens along it as it fills. */
    static void rift(Canvas c, Vec3 from, Vec3 to, float half, float full, float[] tint, float a, float seed) {
        if (skip(c, a, half)) { if (crude() && c.glow()) c.ribbon(new Vec3[] {from, to}, new float[] {half, half}, tint, new float[] {a * .2F, a * .2F}); return; }
        Vec3 way = to.subtract(from);
        volume(c, Cloth.RIFT, from.lerp(to, .5), (float) way.horizontalDistance() * .5F + .4F, 2.4F + (float) Math.abs(way.y) * .5F, tint, a, full, half, fraction(seed), turn(way), AuroraShapes.clock(c));
    }
    private static void rift(Canvas c, Vec3 at, float r, float hollow, float shape, float turn, float full, float[] tint, float a, float seed) {
        if (skip(c, a, r)) { if (crude() && c.glow()) c.ring(at.add(0, .06, 0), Canvas.UP, r, .12F, 0, Mth.TWO_PI, tint, a); return; }
        volume(c, Cloth.RIFT, at, r + .4F, 2.4F + .4F * Math.max(0, r - 7), tint, a, full, shape, Math.min(120, Math.round(hollow * 4)) + fraction(seed), turn, AuroraShapes.clock(c));
    }
    private static float fraction(float seed) { return .02F + .9F * Mth.positiveModulo(seed, 1); }
    /** Which way {@code way} points, in sixteenths of a turn. */
    private static float turn(Vec3 way) { return (float) (Mth.positiveModulo(Math.atan2(way.z, way.x) / (Math.PI * 2), 1) * 16); }
    /**
     * A piece of polished iron turned on a lathe from {@code from} to {@code to}: {@code r} is its thickness at each step.
     * The aurora round it shows in its face; {@code charge} is how strongly, {@code hot} how much it glows itself.
     */
    static void iron(Canvas c, Vec3 from, Vec3 to, float[] r, int sides, float charge, float hot, float red, float seed) {
        if (crude() || EffectShaders.pack()) {
            if (c.solid()) { Vec3 d = to.subtract(from); AuroraShapes.bar(c, from.lerp(to, .5), d, (float) d.length() * .42F, max(r) * .7F, AuroraShapes.STEEL); }
            return;
        }
        if (skip(c, 1, 1)) return;
        Vec3 way = to.subtract(from);
        double length = way.length();
        if (length < 1e-4) return;
        Vec3[] b = AuroraShapes.across(way);
        Vec3 d = way.scale(1 / length);
        int rows = r.length - 1;
        Batch q = batch(c, Cloth.IRON);
        float[] tint = {red, 0, 0};
        float day = Math.clamp(c.daylight, .06F, 1);
        Vec3[][] at = new Vec3[rows + 1][sides + 1], face = new Vec3[rows + 1][sides + 1];
        for (int i = 0; i <= rows; i++) {
            float lean = (r[Math.max(0, i - 1)] - r[Math.min(rows, i + 1)]) / (float) (length * (Math.min(rows, i + 1) - Math.max(0, i - 1)) / rows);
            Vec3 mid = from.lerp(to, i / (double) rows);
            for (int j = 0; j <= sides; j++) {
                double turn = j * Math.PI * 2 / sides;
                Vec3 out = b[0].scale(Math.cos(turn)).add(b[1].scale(Math.sin(turn)));
                at[i][j] = mid.add(out.scale(r[i])); face[i][j] = out.add(d.scale(lean)).normalize();
            }
        }
        for (int i = 0; i < rows; i++) for (int j = 0; j < sides; j++) for (int k = 0; k < 4; k++) {
            int y = k == 1 || k == 2 ? i + 1 : i, x = k > 1 ? j + 1 : j;
            Vec3 f = face[y][x];
            corner(c, q, at[y][x], y / (float) rows, x / (float) sides, charge, day, seed, hot, tint, 1, (float) f.x, (float) f.y, (float) f.z);
        }
    }
    private static float max(float[] v) { float m = 0; for (float x : v) m = Math.max(m, x); return m; }

    private static final float[] WARM = {1, .78F, .34F}, GOLDEN = {1, .62F, .22F};

    // =====================================================================================================
    // The queue
    // =====================================================================================================

    private static boolean skip(Canvas c, float a, float size) { return !c.soft() || crude() || !(a > .004F) || !(size > .004F); }
    /** Never filling the view of whoever stands in it. */
    private static float near(Canvas c, Vec3 at, float r) { return AuroraShapes.unit(((float) at.distanceTo(c.camera()) - r * .22F) / (r * .6F)); }

    private static Batch batch(Canvas c, Cloth cloth) { return batch(cloth, AuroraShapes.clock(c)); }
    private static Batch batch(Cloth cloth, float clock) {
        List<Batch> of = QUEUE[cloth.ordinal()];
        for (int i = 0; i < of.size(); i++) if (of.get(i).clock == clock) return of.get(i);
        Batch b = null;
        for (int i = 0; i < SPARE.size(); i++) if (SPARE.get(i).cloth == cloth) { b = SPARE.remove(i); break; }
        if (b == null) b = new Batch(cloth);
        b.clock = clock; b.corners = 0;
        of.add(b);
        return b;
    }

    private static void corner(Canvas c, Batch q, Vec3 p, float u, float v, float h0, float h1, float h2, float h3, float[] tint, float a, float nx, float ny, float nz) {
        if (q.corners >= MOST_CORNERS) return;
        int i = q.corners++ * STRIDE;
        if (i + STRIDE > q.v.length) q.v = Arrays.copyOf(q.v, q.v.length * 2);
        float[] o = q.v;
        o[i] = (float) (p.x - c.cx); o[i + 1] = (float) (p.y - c.cy); o[i + 2] = (float) (p.z - c.cz); o[i + 3] = u; o[i + 4] = v;
        o[i + 5] = h0; o[i + 6] = h1; o[i + 7] = h2; o[i + 8] = h3; o[i + 9] = tint[0]; o[i + 10] = tint[1]; o[i + 11] = tint[2]; o[i + 12] = AuroraShapes.unit(a);
        o[i + 13] = nx; o[i + 14] = ny; o[i + 15] = nz;
    }
    private static void quad(Canvas c, Batch q, Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, float u0, float v0, float u1, float v1, float u2, float v2, float u3, float v3,
                             float h0, float h1, float h2, float h3, float[] tint, float a0, float a1, float a2, float a3) {
        corner(c, q, p0, u0, v0, h0, h1, h2, h3, tint, a0, 0, 1, 0); corner(c, q, p1, u1, v1, h0, h1, h2, h3, tint, a1, 0, 1, 0);
        corner(c, q, p2, u2, v2, h0, h1, h2, h3, tint, a2, 0, 1, 0); corner(c, q, p3, u3, v3, h0, h1, h2, h3, tint, a3, 0, 1, 0);
    }
    private static void pane(Canvas c, Batch q, Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, Vec3 n0, Vec3 n1, Vec3 n2, Vec3 n3, float e0, float e1, float e2, float e3, float bend, float split, float lit, float[] tint, float a) {
        corner(c, q, p0, e0, 0, bend, split, lit, 0, tint, a, (float) n0.x, (float) n0.y, (float) n0.z); corner(c, q, p1, e1, 0, bend, split, lit, 0, tint, a, (float) n1.x, (float) n1.y, (float) n1.z);
        corner(c, q, p2, e2, 0, bend, split, lit, 0, tint, a, (float) n2.x, (float) n2.y, (float) n2.z); corner(c, q, p3, e3, 0, bend, split, lit, 0, tint, a, (float) n3.x, (float) n3.y, (float) n3.z);
    }
    private static void card(Canvas c, Cloth cloth, Vec3 at, Vec3 axis, float r, float turn, float[] tint, float a, float h0, float h1, float h2, float h3) {
        if (a < .004F) return;
        Vec3[] b = AuroraShapes.across(axis == null ? c.camera().subtract(at) : axis);
        Vec3 u = b[0].scale(r), v = b[1].scale(r);
        quad(c, batch(c, cloth), at.subtract(u).subtract(v), at.add(u).subtract(v), at.add(u).add(v), at.subtract(u).add(v), -1, -1, 1, -1, 1, 1, -1, 1, h0, h1, h2, h3, tint, a, a, a, a);
    }

    private static Vec3 side(Canvas c, Vec3 at, Vec3 along) {
        Vec3 s = along.cross(c.camera().subtract(at));
        if (s.lengthSqr() < 1e-8) s = along.cross(Canvas.UP);
        return s.lengthSqr() < 1e-8 ? new Vec3(1, 0, 0) : s.normalize();
    }
    /** A strip along {@code line} that faces the camera, its corners mitred so it never pinches on a bend. */
    private static void ribbon(Canvas c, Cloth cloth, Vec3[] line, float[] w, float[] a, float[] tint, float rough, float seed, float heat, boolean column) {
        int n = line.length;
        if (n < 2) return;
        Batch q = batch(c, cloth);
        // A strip can only turn to the eye where it crosses the view. Where it runs along it, or swings round between one
        // point and the next, its quads fold into bare triangles: there it fades instead, before that can be seen.
        Vec3[] side = new Vec3[n];
        float[] seen = new float[n];
        for (int i = 0; i < n; i++) {
            Vec3 along = line[Math.min(n - 1, i + 1)].subtract(line[Math.max(0, i - 1)]), eye = line[i].subtract(c.camera()), flat = along.cross(eye);
            double size = along.length() * eye.length();
            seen[i] = size < 1e-7 ? 0 : Canvas.smooth(.08F, .34F, (float) (flat.length() / size));
            side[i] = flat.lengthSqr() < 1e-10 ? (i > 0 ? side[i - 1] : AuroraShapes.across(along)[0]) : flat.normalize();
            if (i > 0) {
                double turn = side[i].dot(side[i - 1]);
                if (turn < 0) { side[i] = side[i].scale(-1); turn = -turn; }
                float straight = Canvas.smooth(.45F, .85F, (float) turn);
                seen[i] *= straight; seen[i - 1] *= straight;
            }
        }
        double run = 0;
        for (int i = 1; i < n; i++) {
            double step = line[i].distanceTo(line[i - 1]);
            float s0 = (float) run, s1 = (float) (run + step), a0 = a[i - 1] * seen[i - 1], a1 = a[i] * seen[i];
            run += step;
            if (a0 <= .003F && a1 <= .003F) continue;
            Vec3 l0 = line[i - 1].subtract(side[i - 1].scale(w[i - 1])), r0 = line[i - 1].add(side[i - 1].scale(w[i - 1])), l1 = line[i].subtract(side[i].scale(w[i])), r1 = line[i].add(side[i].scale(w[i]));
            if (column) quad(c, q, l0, r0, r1, l1, -1, s0, 1, s0, 1, s1, -1, s1, (i - 1F) / (n - 1), rough, seed, heat, tint, a0, a0, a1, a1);
            else quad(c, q, l0, r0, r1, l1, s0, -1, s0, 1, s1, 1, s1, -1, i / (n - 1F), rough, seed, heat, tint, a0, a0, a1, a1);
        }
    }

    /** Each face's corners, seen from outside, so that only the far side is drawn and it works from within. */
    private static final int[][] FACES = {{0, 1, 3, 2}, {5, 4, 6, 7}, {4, 0, 2, 6}, {1, 5, 7, 3}, {2, 3, 7, 6}, {4, 5, 1, 0}};
    private static void volume(Canvas c, Cloth cloth, Vec3 at, float r, float high, float[] tint, float a, float h0, float h1, float h2, float h3, float clock) {
        Batch q = batch(cloth, clock);
        for (int[] face : FACES) for (int k : face) {
            // Corner k: bit 0 is east, bit 1 up, bit 2 north (faces as seen from outside, looking in).
            float x = (k & 1) == 0 ? -1 : 1, y = (k & 2) == 0 ? -1 : 1, z = (k & 4) == 0 ? 1 : -1;
            corner(c, q, at.add(x * r, y * high, z * r), r, high, h0, h1, h2, h3, tint, a, x, y, z);
        }
    }

    // =====================================================================================================
    // Drawing
    // =====================================================================================================

    /** Draws and forgets everything queued this frame. Called with the level's matrices current, between the soft and glow passes. */
    static void flush(Canvas c) {
        LAMPS.sort((a, b) -> Float.compare(b.power * b.r, a.power * a.r));
        for (int i = 0; i < Math.min(MOST_LAMPS, LAMPS.size()); i++) {
            Lamp l = LAMPS.get(i);
            volume(c, Cloth.LAMP, l.at, l.r, l.r, l.tint, 1, l.power, l.shadows, l.web, l.seed, l.clock);
        }
        boolean any = !SKINS.isEmpty();
        for (List<Batch> of : QUEUE) any |= !of.isEmpty();
        try {
            if (!any || crude()) return;
            if (EffectShaders.pack()) { FieldTiles.draw(c, SKINS); RadianceTiles.draw(c, QUEUE); }
            else light(c);
            framesLit++;
        } catch (RuntimeException failure) {
            broken = true;
            HeroesEvolved.LOGGER.warn("Radiance failed to draw and is now off", failure);
        } finally {
            for (List<Batch> of : QUEUE) { SPARE.addAll(of); of.clear(); }
            LAMPS.clear();
            SKINS.clear();
            RenderSystem.setShader(EffectShaders::positionColor);
        }
    }

    private static void light(Canvas c) {
        int depth = SceneDepth.take(), frame = SceneCopy.take();
        if (depth < 0 || frame < 0) return;
        patterns();
        RenderSystem.setShader(() -> shader);
        RenderSystem.setShaderTexture(0, PATTERNS);
        RenderSystem.setShaderTexture(1, frame);
        RenderSystem.setShaderTexture(2, depth);
        shader.safeGetUniform("ScreenSize").set((float) SceneCopy.width(), (float) SceneCopy.height());
        shader.safeGetUniform("Unproject").set(new Matrix4f(RenderSystem.getProjectionMatrix()).mul(RenderSystem.getModelViewMatrix()).invert());
        shader.safeGetUniform("Day").set(SunbornShapes.under(c));
        shader.safeGetUniform("Flat").set(0);
        float turn = c.level.getSunAngle(c.partial);
        shader.safeGetUniform("SunWay").set(-Mth.sin(turn), Mth.cos(turn), 0);
        bodies(c);
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
        // On the ground: through the far side of each box, whatever is in front of it, so it works with the eye inside.
        RenderSystem.disableDepthTest();
        RenderSystem.enableCull();
        GL11.glCullFace(GL11.GL_FRONT);
        boolean changed = false;
        try { for (Cloth cloth : LAID) changed |= put(cloth); }
        finally { GL11.glCullFace(GL11.GL_BACK); RenderSystem.disableCull(); RenderSystem.enableDepthTest(); }
        // Dust is matter: under every light, so what burns in it shines through.
        changed |= put(Cloth.DUST);
        // A star hides what is behind it, its own loops included.
        RenderSystem.depthMask(true);
        changed |= put(Cloth.STAR) | put(Cloth.IRON);
        RenderSystem.depthMask(false);
        if (!QUEUE[Cloth.GLASS.ordinal()].isEmpty()) {
            if (changed) RenderSystem.setShaderTexture(1, SceneCopy.take());
            put(Cloth.GLASS);
        }
        for (Skin s : SKINS) wall(c, s);
        for (Cloth cloth : SHINING) put(cloth);
    }

    /** One force field: its far side first, then the near one over it. */
    private static void wall(Canvas c, Skin s) {
        Vec3 core = s.shape.centre().subtract(c.camera()), hit = s.hit.subtract(c.camera()), gap = s.gapAt.subtract(c.camera());
        shader.safeGetUniform("Cloth").set(Cloth.SKIN.ordinal());
        shader.safeGetUniform("Clock").set(s.clock);
        shader.safeGetUniform("Core").set((float) core.x, (float) core.y, (float) core.z, (float) s.shape.r());
        shader.safeGetUniform("Span").set((float) s.shape.half().x, (float) s.shape.half().y, (float) s.shape.half().z);
        shader.safeGetUniform("Wall").set(s.skins, s.power, s.far, s.within ? 1 : 0);
        shader.safeGetUniform("Struck").set((float) hit.x, (float) hit.y, (float) hit.z, s.burning);
        shader.safeGetUniform("Torn").set(s.torn[0], s.torn[1], s.torn[2], s.torn[3]);
        shader.safeGetUniform("Gap").set((float) gap.x, (float) gap.y, (float) gap.z, s.gap);
        Matrix4f rings = new Matrix4f().zero();
        for (int i = 0; i < 4; i++) if (s.rung[i] > 0) { Vec3 at = s.rings[i].subtract(c.camera()); rings.set(i, 0, (float) at.x).set(i, 1, (float) at.y).set(i, 2, (float) at.z).set(i, 3, s.ages[i]); }
        shader.safeGetUniform("Rings").set(rings);
        shader.safeGetUniform("Rung").set(s.rung[0], s.rung[1], s.rung[2], s.rung[3]);
        RenderSystem.enableCull();
        try {
            for (int side : new int[] {GL11.GL_FRONT, GL11.GL_BACK}) {
                GL11.glCullFace(side);
                BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, FORMAT);
                FieldArt.shell(s.shape, core, (x, y, z, nx, ny, nz) -> out.addVertex(x, y, z).setUv(0, 0).setUv1(0, 0).setUv2(0, 0).setColor(s.tint[0], s.tint[1], s.tint[2], 1).setNormal(nx, ny, nz));
                BufferUploader.drawWithShader(out.buildOrThrow());
            }
        } finally { GL11.glCullFace(GL11.GL_BACK); RenderSystem.disableCull(); }
    }

    private static boolean put(Cloth cloth) {
        boolean drew = false;
        for (Batch b : QUEUE[cloth.ordinal()]) {
            if (b.corners < 4) continue;
            shader.safeGetUniform("Cloth").set(cloth.ordinal());
            shader.safeGetUniform("Clock").set(b.clock);
            BufferUploader.drawWithShader(mesh(b));
            drew = true;
        }
        return drew;
    }
    static MeshData mesh(Batch b) {
        BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, FORMAT);
        float[] v = b.v;
        for (int k = 0, i = 0; k < b.corners - b.corners % 4; k++, i += STRIDE)
            out.addVertex(v[i], v[i + 1], v[i + 2]).setUv(v[i + 3], v[i + 4]).setUv1(fixed(v[i + 5]), fixed(v[i + 6])).setUv2(fixed(v[i + 7]), fixed(v[i + 8]))
                    .setColor(v[i + 9], v[i + 10], v[i + 11], v[i + 12]).setNormal(v[i + 13], v[i + 14], v[i + 15]);
        return out.buildOrThrow();
    }
    private static int fixed(float v) { return Math.clamp(Math.round(v * 256), -32768, 32767); }

    /** The bodies that can stand in a light's way this frame: the nearest eight to any lamp, each a little thinner than its box. */
    private static void bodies(Canvas c) {
        Matrix4f[] out = {new Matrix4f().zero(), new Matrix4f().zero(), new Matrix4f().zero(), new Matrix4f().zero()};
        int n = 0;
        for (Lamp l : LAMPS) {
            if (l.shadows < .5F || n >= 8) continue;
            float reach = Math.min(l.r, 24);
            for (LivingEntity body : c.level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(l.at, reach * 2, reach * 2, reach * 2), e -> e.isAlive() && !e.isInvisible() && !e.isSpectator())) {
                Vec3 feet = body.getPosition(c.partial);
                double half = body.getBbWidth() * .34, tall = body.getBbHeight() * .96;
                // A light held inside a body's own outline casts nothing of it.
                if (Math.abs(l.at.x - feet.x) < half + .06 && Math.abs(l.at.z - feet.z) < half + .06 && l.at.y > feet.y && l.at.y < feet.y + tall) continue;
                boolean had = false;
                float x = (float) (feet.x - c.cx), y = (float) (feet.y - c.cy), z = (float) (feet.z - c.cz), h = (float) half;
                for (int i = 0; i < n && !had; i++) { Matrix4f m = out[i / 2]; int col = i % 2 * 2; had = Math.abs(m.get(col, 0) - (x - h)) < .001F && Math.abs(m.get(col, 2) - (z - h)) < .001F; }
                if (had) continue;
                Matrix4f m = out[n / 2];
                int col = n % 2 * 2;
                m.set(col, 0, x - h); m.set(col, 1, y); m.set(col, 2, z - h); m.set(col, 3, 1);
                m.set(col + 1, 0, x + h); m.set(col + 1, 1, y + (float) tall); m.set(col + 1, 2, z + h); m.set(col + 1, 3, 1);
                if (++n >= 8) break;
            }
        }
        for (int i = 0; i < 4; i++) shader.safeGetUniform("Bodies" + i).set(out[i]);
    }

    /** Loads the patterns as a texture that repeats and blurs with distance (vanilla's own loader does neither). */
    public static void patterns() {
        if (patterned && Minecraft.getInstance().getTextureManager().getTexture(PATTERNS, null) instanceof Patterns) return;
        Minecraft.getInstance().getTextureManager().register(PATTERNS, new Patterns(null));
        patterned = true;
    }
    /** Reads the patterns on the thread that asks and hands them to the card on the game's own, so the first light in a film doesn't wait for them. */
    public static void ahead(Minecraft mc) {
        try (var in = mc.getResourceManager().open(PATTERNS)) {
            NativeImage image = NativeImage.read(in);
            mc.execute(() -> {
                if (patterned) { image.close(); return; }
                mc.getTextureManager().register(PATTERNS, new Patterns(image));
                patterned = true;
            });
        } catch (IOException e) {
            com.jayptucker.heroesevolved.HeroesEvolved.LOGGER.warn("The light's patterns could not be read early", e);
        }
    }
    private static final class Patterns extends AbstractTexture {
        /** Already read, for the first load. */
        private NativeImage read;
        Patterns(NativeImage read) { this.read = read; }
        private NativeImage take(ResourceManager manager) throws IOException {
            NativeImage mine = read;
            read = null;
            if (mine != null) return mine;
            try (var in = manager.open(PATTERNS)) { return NativeImage.read(in); }
        }
        @Override public void load(ResourceManager manager) throws IOException {
            try (NativeImage image = take(manager)) {
                int levels = 6;
                TextureUtil.prepareImage(NativeImage.InternalGlFormat.RGBA, getId(), levels, image.getWidth(), image.getHeight());
                bind();
                image.upload(0, 0, 0, 0, 0, image.getWidth(), image.getHeight(), true, false, true, false);
                GL30.glGenerateMipmap(GL11.GL_TEXTURE_2D);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR_MIPMAP_LINEAR);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_REPEAT);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL11.GL_REPEAT);
            }
        }
    }
}
