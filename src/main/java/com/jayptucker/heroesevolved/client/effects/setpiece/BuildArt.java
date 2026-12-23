package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.builds.BuildGeometry;
import com.jayptucker.heroesevolved.network.BuildFallPayload;
import com.jayptucker.heroesevolved.network.BuildModelPayload;
import com.jayptucker.heroesevolved.vibe.BreachSnapshot;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.UP;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.mix;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.endgame.hole.DriftGeometry.*;
import static net.minecraft.util.Mth.TWO_PI;

/**
 * Builds from the old world (docs/falling-builds.md), each a model of its own real blocks on the land torn out with it:
 * adrift in space round whoever floats there ({@link #adrift}, part of {@link DriftArt}), theirs in front of them as their
 * eyes open; and coming down in the new world, burning and shedding blocks along its way (builds/BuildFalls keeps the
 * clock; {@link BuildGeometry#at} the way), then its blocks thrown out over the ground where it strikes.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class BuildArt {
    static final float[] FIRE = rgb(0xFF7A2A), HOT = rgb(0xFFE2A8), SMOKE = rgb(0x4A4340), ASH = rgb(0x8A8078), DARK = rgb(0x3A1A10);
    /** Past this it is drawn nearer and smaller in proportion, inside the far plane. */
    private static final double FAR = 300;
    /** Its blocks are in the air this long after it strikes, and the model stays this long, under the flash. */
    private static final int THROWN = 60, STAYS = 3;
    /** A model nothing has drawn for this long is let go. */
    private static final int KEPT = 20 * 60 * 5;

    /**
     * Where each hangs: the way to it (yaw and pitch as someone looks) and how wide it looks, in degrees. The first ones
     * lie across what they see before they turn to the sun; then on the way round; then beside the sun, never before it or
     * Earth; then behind them, by the rift.
     */
    private static final float[][] PLACES = {
            {52, -3, 27}, {86, -15, 17}, {27, 13, 16}, {101, 11, 15}, {70, 24, 13}, {128, -10, 15}, {141, 17, 12}, {45, -29, 12}, {112, 32, 10}, {186, -24, 11},
            {146, -22, 10}, {8, -14, 11}, {193, 18, 9}, {77, 3, 6}, {118, -30, 8}, {94, -34, 8}, {-22, 6, 14}, {-38, -16, 11}, {155, 27, 7}, {36, 34, 8},
            {171, -29, 6}, {134, 2, 5}, {-55, 14, 10}, {61, 41, 7}};

    private static final class Model {
        final OldLandView.Piece piece;
        final int size;
        final float reach;
        /** Some of its own whole blocks, to come off it. */
        final List<BlockState> chips = new ArrayList<>();
        int unused, shown = -1;

        Model(BreachSnapshot blocks) {
            piece = OldLandView.model(blocks, Minecraft.getInstance().level);
            size = Math.max(blocks.sizeX(), Math.max(blocks.sizeY(), blocks.sizeZ()));
            reach = Math.max(blocks.sizeX(), blocks.sizeZ()) * .5F;
            int n = blocks.states().length;
            for (int i = 0; i < 4000 && chips.size() < 40; i++) {
                BlockState s = net.minecraft.world.level.block.Block.stateById(blocks.states()[(int) (hash(17, i) * (n - 1))]);
                if (!s.isAir() && s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO)) chips.add(s);
            }
        }

        boolean ready() { return piece.layers != null; }
        @Nullable BlockState chip(int i) { return chips.isEmpty() ? null : chips.get(Math.floorMod(i * 7, chips.size())); }
    }

    private static final Map<Integer, Model> MODELS = new HashMap<>();
    private static final Map<Integer, BuildFallPayload> FALLS = new HashMap<>();

    private BuildArt() {}

    public static void accept(BuildModelPayload p) {
        if (Minecraft.getInstance().level == null) return;
        // The first of a new sky: the last one's go.
        if (p.place() == 0) MODELS.entrySet().removeIf(e -> { if (e.getKey() < 0) return false; e.getValue().piece.close(); return true; });
        Model old = MODELS.put(p.place(), new Model(p.blocks()));
        if (old != null) old.piece.close();
    }

    public static void accept(BuildFallPayload p) { if (p.ticks() <= 0) FALLS.remove(p.id()); else FALLS.put(p.id(), p); }

    /** How many are ready to be seen adrift, and falling (previews). */
    public static int adrift() { return (int) MODELS.entrySet().stream().filter(e -> e.getKey() >= 0 && e.getValue().ready()).count(); }
    public static int falling() { return FALLS.size(); }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (MODELS.isEmpty() && FALLS.isEmpty()) return;
        var level = Minecraft.getInstance().level;
        for (Model m : MODELS.values()) { OldLandView.upload(m.piece); m.unused++; if (m.shown >= 0) m.shown++; }
        MODELS.values().removeIf(m -> { if (m.unused < KEPT) return false; m.piece.close(); return true; });
        if (level == null) { FALLS.clear(); return; }
        long now = level.getGameTime();
        FALLS.values().removeIf(f -> now > f.start() + f.ticks() + THROWN || now < f.start() - 1200);
    }

    @SubscribeEvent public static void left(ClientPlayerNetworkEvent.LoggingOut event) {
        MODELS.values().forEach(m -> m.piece.close());
        MODELS.clear();
        FALLS.clear();
    }

    @SubscribeEvent public static void moved(ClientPlayerNetworkEvent.Clone event) { FALLS.clear(); }

    private static boolean few() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }

    // ------------------------------------------------------------------
    // Adrift
    // ------------------------------------------------------------------

    /** Everyone's builds, {@code t} ticks into the drift, on its stage: turning slowly, blocks coming loose, then into the rift with the rest. */
    static void adrift(Canvas c, float t) {
        if (!c.solid()) return;
        Minecraft mc = Minecraft.getInstance();
        float pull = pulled(t), sun = smooth(HIT - 1, HIT + 6, t) * (1 - .6F * smooth(HIT + 10, HIT + 50, t)), rift = Math.min(1, open(t));
        boolean drawn = false;
        for (int i = 0; i < PLACES.length; i++) {
            Model m = MODELS.get(i);
            if (m == null || !m.ready()) continue;
            m.unused = 0;
            if (m.shown < 0) m.shown = 0;
            float gone = Mth.clamp(pull / (.72F + .2F * hash(301, i)), 0, 1), scale = 1 - gone * gone;
            if (scale <= .02F) continue;
            Vec3 way = Vec3.directionFromRotation(PLACES[i][1], PLACES[i][0]);
            double off = Math.max(m.size * .62, m.size * .5 / Math.tan(Math.toRadians(PLACES[i][2]) / 2));
            Vec3 at = way.scale(off).add(.02 * t * (hash(303, i) - .5), .02 * t * (hash(305, i) - .5) + .4 * Mth.sin(t * .02F + i), 0).lerp(RIFT, Math.pow(gone, 2.2));
            Quaternionf turn = new Quaternionf().rotationY(TWO_PI * hash(307, i) + t * (.0022F + .002F * hash(309, i)) * (i % 2 == 0 ? 1 : -1))
                    .rotateX(.18F + .34F * (hash(311, i) - .3F) + .0011F * t).rotateZ(.5F * (hash(313, i) - .5F) + .0008F * t);
            // Cold and dim out here, then the sun flaring over them, then the white of the rift; and out of the dark as it is first seen.
            float in = smooth(0, 14, m.shown + c.partial);
            float[] tint = mix(mix(new float[]{.72F, .76F, .92F}, new float[]{1, .86F, .66F}, sun), new float[]{1, 1, 1}, rift);
            for (int k = 0; k < 3; k++) tint[k] *= in;
            Vec3 from = at.subtract(c.camera());
            OldLandView.model(mc, m.piece, new Matrix4f().translation((float) from.x, (float) from.y, (float) from.z).rotate(turn).scale(scale), tint);
            drawn = true;
            // What has come off it hangs round it.
            for (int k = 0; k < 12; k++) {
                BlockState chip = m.chip(i * 31 + k);
                if (chip == null) break;
                float a = hash(321, i * 40 + k) * TWO_PI, r = m.reach * (.95F + .75F * hash(323, i * 40 + k)) + .004F * t;
                Vector3f o = turn.transform(new Vector3f(Mth.cos(a) * r, m.size * (hash(325, i * 40 + k) - .6F) * .8F, Mth.sin(a) * r)).mul(scale);
                float s = (.24F + .26F * hash(327, i * 40 + k)) * scale, spin = t * (.01F + .02F * hash(329, k));
                c.block(chip, at.add(o.x, o.y, o.z), s, s, s, spin + k, spin * .7F, k);
            }
        }
        if (!drawn) return;
        // The stage's own state again: the rest of its solid pass is drawn after this.
        RenderSystem.setShader(com.jayptucker.heroesevolved.client.effects.EffectShaders::positionColor);
        RenderSystem.enableDepthTest();
        RenderSystem.disableCull();
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
    }

    // ------------------------------------------------------------------
    // Coming down
    // ------------------------------------------------------------------

    static boolean live() { return !FALLS.isEmpty(); }

    /** How far down {@code f} is, 0 to 1 (over 1 once it has struck; below 0 before it starts). */
    private static float fallen(BuildFallPayload f, float partial) { return (Minecraft.getInstance().level.getGameTime() - f.start() + partial) / f.ticks(); }

    /** Where it is, drawn nearer the eye by {@code k} if it is far off: {x, y, z, k}. */
    private static double[] seen(BuildFallPayload f, float fallen, Vec3 eye) {
        Vec3 at = BuildGeometry.at(f.from(), f.land(), fallen);
        double away = at.distanceTo(eye), k = away > FAR ? FAR / away : 1;
        at = eye.add(at.subtract(eye).scale(k));
        return new double[]{at.x, at.y, at.z, k};
    }

    /** How it hangs as it falls: over on its side at first, turning, and nearly level by the ground. */
    private static Quaternionf turn(BuildFallPayload f, float fallen) {
        float left = 1 - Mth.clamp(fallen, 0, 1), side = hash(331, f.id()) < .5F ? 1 : -1;
        Vec3 way = f.land().subtract(f.from()).normalize();
        return new Quaternionf().rotationAxis(side * (.14F + .75F * left), (float) way.z, 0, (float) -way.x).rotateY(side * 1.5F * left);
    }

    @SubscribeEvent public static void falling(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || FALLS.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Vec3 eye = event.getCamera().getPosition();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false), fogStart = RenderSystem.getShaderFogStart(), fogEnd = RenderSystem.getShaderFogEnd();
        try {
            // It burns: no fog hides it.
            RenderSystem.setShaderFogStart(Float.MAX_VALUE);
            RenderSystem.setShaderFogEnd(Float.MAX_VALUE);
            for (BuildFallPayload f : FALLS.values()) {
                Model m = MODELS.get(-f.id());
                float down = fallen(f, partial);
                if (m == null || !m.ready() || down < 0 || down > 1 + STAYS / (float) f.ticks()) continue;
                m.unused = 0;
                double[] at = seen(f, Math.min(1, down), eye);
                float heat = smooth(0, .12F, down);
                OldLandView.model(mc, m.piece, new Matrix4f().translation((float) (at[0] - eye.x), (float) (at[1] - eye.y), (float) (at[2] - eye.z))
                        .rotate(turn(f, down)).scale((float) at[3]), new float[]{1, 1 - .1F * heat, 1 - .2F * heat});
            }
        } finally {
            RenderSystem.setShaderFogStart(fogStart);
            RenderSystem.setShaderFogEnd(fogEnd);
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(true);
            RenderSystem.blendFunc(GlStateManager.SourceFactor.SRC_ALPHA, GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA);
            RenderSystem.disableBlend();
            RenderSystem.enableCull();
        }
    }

    static void drawLive(Canvas c) {
        for (BuildFallPayload f : FALLS.values()) {
            Model m = MODELS.get(-f.id());
            float down = fallen(f, c.partial());
            if (m == null || down < 0) continue;
            if (down <= 1) fall(c, f, m, down); else thrown(c, f, m, (down - 1) * f.ticks());
        }
    }

    /** The fire round it, the smoke and the blocks it leaves behind, and its ring on the ground, filling exactly as it falls. */
    private static void fall(Canvas c, BuildFallPayload f, Model m, float down) {
        Vec3 eye = c.camera();
        burning(c, new Burning(to -> seen(f, to, eye), f.land().subtract(f.from()).normalize(), m.reach, m.size, .17F, f.id() * 977, .5F, m::chip), down);
        if (!c.solid()) ring(c, f, down, c.soft());
    }

    /**
     * Something on fire on its way down out of the sky: where it is at any part of that way ({x, y, z, scale}) and the way it goes,
     * how far it reaches from its middle and how big it is in blocks, how much of its way still burns behind it, and how big the blocks are that come off it, and which.
     */
    record Burning(it.unimi.dsi.fastutil.floats.Float2ObjectFunction<double[]> was, Vec3 way, float reach, float size, float back, int seed, float piece, java.util.function.IntFunction<BlockState> chips) {}

    /** The fire round it, and the smoke and the blocks it leaves behind, {@code down} (0 to 1) of its way. ({@link SkyRiftArt} has somebody come down like this too.) */
    static void burning(Canvas c, Burning f, float down) {
        double[] seen = f.was.get(down);
        float k = (float) seen[3], r = f.reach * 1.15F * k, in = smooth(0, .06F, down), back = f.back;
        Vec3 at = new Vec3(seen[0], seen[1], seen[2]), way = f.way;
        int seed = f.seed;
        if (c.solid()) {
            // Blocks coming off it, each left behind and burning out.
            for (int i = 0; i < (few() ? 14 : 44); i++) {
                float life = .1F + .1F * hash(seed, i), age = ((down / life + hash(seed, i + 100)) % 1), off = down - age * life;
                if (off <= .01F) continue;
                double[] was = f.was.get(off);
                float a = hash(seed, i + 200) * TWO_PI, wide = f.reach * (.5F + 1.3F * age) * k;
                Vec3 p = new Vec3(was[0], was[1], was[2]).lerp(at, .35 * (1 - age)).add(Mth.cos(a) * wide, (hash(seed, i + 300) - .5F) * f.size * .7F * k, Mth.sin(a) * wide);
                float s = f.piece * (1 - .68F * age) * k, spin = c.time() * (.1F + .2F * hash(seed, i + 400));
                c.block(f.chips.apply(i), p, s, s, s, spin, spin * .8F, i);
            }
            return;
        }
        int n = few() ? 8 : 18;
        Vec3[] trail = new Vec3[n + 1];
        float[] width = new float[n + 1], alpha = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            float q = i / (float) n;
            double[] was = f.was.get(Math.max(0, down - back * q));
            trail[i] = new Vec3(was[0], was[1], was[2]);
            width[i] = r * (1.1F - .85F * q);
            // (It starts behind the build, never over it.)
            alpha[i] = in * (1 - q) * (1 - q) * .4F * smooth(.04F, .2F, q);
        }
        if (c.soft()) {
            // Smoke rolling off it, widening and paling as it is left.
            for (int i = 0; i < n * 2; i++) {
                float q = .12F + .88F * (i + .5F + hash(seed, i + 500)) / (n * 2 + 1);
                double[] was = f.was.get(Math.max(0, down - back * 1.5F * q));
                float a = hash(seed, i + 520) * TWO_PI, s = r * (.22F + .5F * q) * (.75F + .5F * hash(seed, i + 540));
                Vec3 p = new Vec3(was[0], was[1], was[2]).add(Mth.cos(a) * r * .5F, r * (.15F + .8F * hash(seed, i + 560) + q), Mth.sin(a) * r * .5F);
                c.cloud(p, s, s * .85F, s, i % 7, a + c.time() * .01F, in * .5F * (1 - q) * smooth(.12F, .25F, q), Shades.smoke(c, mix(SMOKE, ASH, q), .55F * (1 - q) * (1 - q)));
            }
            return;
        }
        c.ribbon(trail, width, FIRE, alpha);
        for (int i = 0; i <= n; i++) { width[i] *= .45F; alpha[i] *= 1.5F; }
        c.ribbon(trail, width, HOT, alpha);
        // The air burning against its underside, the way it goes.
        for (int i = 0; i < 9; i++) {
            float a = i * TWO_PI / 9 + c.time() * .05F, flick = .75F + .25F * Mth.sin(c.time() * .9F + i * 2);
            Vec3 side = way.cross(UP).normalize(), up = side.cross(way).normalize();
            Vec3 p = at.add(way.scale(r * .62)).add(side.scale(Mth.cos(a) * r * .7)).add(up.scale(Mth.sin(a) * r * .7));
            c.glow(p, r * .5F * flick, FIRE, in * .22F);
        }
        c.glow(at.add(way.scale(r * .8)), r * .8F, HOT, in * .2F);
        c.glow(at, r * 2.6F, FIRE, in * .1F);
    }

    private static void ring(Canvas c, BuildFallPayload f, float down, boolean dark) {
        Vec3 o = f.land().add(0, .1, 0);
        if (o.distanceToSqr(c.camera()) > 200 * 200) return;
        float in = smooth(0, .05F, down), late = smooth(.7F, 1, down), from = -Mth.HALF_PI, to = from + TWO_PI * Mth.clamp(down, 0, 1);
        if (dark) { c.ring(o, UP, f.blast(), .9F, from, to, DARK, in * .7F); c.ring(o, UP, f.blast(), .5F, 0, TWO_PI, DARK, in * .4F); return; }
        c.ring(o, UP, f.blast(), .16F, 0, TWO_PI, FIRE, in * .4F);
        c.ring(o, UP, f.blast(), .34F, from, to, HOT, in * .9F);
        c.glow(o.add(0, .4, 0), f.blast() * .5F * late, FIRE, late * .4F);
    }

    /** Struck: a flash, and its blocks thrown out over the ground, most of them on, the way it was going. */
    private static void thrown(Canvas c, BuildFallPayload f, Model m, float t) {
        if (t > THROWN) return;
        Vec3 o = f.land();
        int seed = f.id() * 977;
        if (c.glow()) {
            float flash = Mth.clamp(1 - t / 9, 0, 1);
            c.glow(o.add(0, 2, 0), f.blast() * 1.4F, FIRE, flash * .5F);
            return;
        }
        if (!c.solid()) return;
        double on = Math.atan2(o.z - f.from().z, o.x - f.from().x);
        for (int i = 0; i < (few() ? 40 : 150); i++) {
            double a = hash(seed, i + 600) < .25F ? hash(seed, i + 610) * TWO_PI : on + (hash(seed, i + 620) + hash(seed, i + 630) - 1) * 1.9;
            double speed = .18 + .62 * hash(seed, i + 640), lift = .45 + .85 * hash(seed, i + 650), far = m.reach * .4 + speed * t;
            double y = .5 + lift * t - .5 * .055 * t * t;
            if (y < -1) continue;
            float s = .26F + .22F * hash(seed, i + 660), spin = t * (.12F + .25F * hash(seed, i + 670));
            c.block(m.chip(i), o.add(Math.cos(a) * far, y, Math.sin(a) * far), s, s, s, spin, spin * .8F, i);
        }
    }
}
