package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.builds.BuildGeometry;
import com.jayptucker.heroesevolved.builds.BuildSpread;
import com.jayptucker.heroesevolved.network.BuildFallPayload;
import com.jayptucker.heroesevolved.network.BuildModelPayload;
import com.jayptucker.heroesevolved.network.BuildSkyPayload;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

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
 * clock; {@link BuildGeometry#at} the way), then its blocks thrown out over the ground where it strikes. A great one stands
 * there burning in its own dust until its wreck is set down in its place, and comes apart.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class BuildArt {
    static final float[] FIRE = rgb(0xFF7A2A), HOT = rgb(0xFFE2A8), SMOKE = rgb(0x4A4340), ASH = rgb(0x8A8078), DARK = rgb(0x3A1A10);
    /** Past this it is drawn nearer and smaller in proportion, inside the far plane. */
    private static final double FAR = 300;
    /** Its blocks are in the air this long after it strikes, and the model stays this long, under the flash. */
    private static final int THROWN = 60, STAYS = 3;
    /** A great one's dust hangs this long once its wreck is there; its model stays this long after that, for the wreck to be drawn; and it is given up on after this. */
    private static final int DUST = 110, OVER = 8, LOST = 20 * 90;
    /** A model nothing has drawn for this long is let go. */
    private static final int KEPT = 20 * 60 * 5;
    /** How long models may be given to the graphics card in a tick, in nanoseconds. */
    private static final long GIVEN = 4_000_000;

    /** Those adrift, by their place, and coming down, by their fall's id below 0. */
    private static final Map<Integer, BuildModel> MODELS = new HashMap<>();
    /** Where each of those adrift hangs, and how big they are. */
    private static List<BuildSpread.Spot> spots = List.of();
    private static List<Vec3i> sizes = List.of();
    private static final Map<Integer, BuildFallPayload> FALLS = new HashMap<>();
    /** When a great one's wreck stood. */
    private static final Map<Integer, Long> DOWN = new HashMap<>();
    /** How far under a great one's foot the ground lay when it struck, at each puff of its dust: over a bay, its underside hangs high above the water. */
    private static final Map<Integer, float[]> UNDER = new HashMap<>();

    private BuildArt() {}

    /** Another sky is on its way: the last one's go. */
    public static void accept(BuildSkyPayload p) {
        MODELS.entrySet().removeIf(e -> { if (e.getKey() < 0) return false; e.getValue().close(); return true; });
        sizes = p.sizes();
        spots = BuildSpread.spread(sizes);
    }

    public static void accept(BuildModelPayload p) {
        if (Minecraft.getInstance().level == null) return;
        MODELS.computeIfAbsent(p.place(), i -> new BuildModel(p.of())).slice(p.slice(), p.of(), p.bytes());
    }

    public static void accept(BuildFallPayload p) {
        var level = Minecraft.getInstance().level;
        if (p.isGone()) over(p.id());
        else if (p.isDown()) { if (level != null && FALLS.containsKey(p.id())) DOWN.put(p.id(), level.getGameTime()); }
        else FALLS.put(p.id(), p);
    }

    private static void over(int id) {
        FALLS.remove(id);
        DOWN.remove(id);
        UNDER.remove(id);
        BuildModel m = MODELS.remove(-id);
        if (m != null) m.close();
    }

    /** How many are ready to be seen adrift, and falling (previews). */
    public static int adrift() { return (int) MODELS.entrySet().stream().filter(e -> e.getKey() >= 0 && e.getValue().ready()).count(); }
    public static int falling() { return FALLS.size(); }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (MODELS.isEmpty() && FALLS.isEmpty()) return;
        var level = Minecraft.getInstance().level;
        if (level == null) { FALLS.clear(); DOWN.clear(); UNDER.clear(); return; }
        long until = System.nanoTime() + GIVEN;
        for (BuildModel m : MODELS.values()) {
            m.upload(level, until);
            // (One adrift waits until it has been seen, however long the hole hangs there before it takes them.)
            if (m.shown >= 0) { m.shown++; m.unused++; }
        }
        MODELS.values().removeIf(m -> { if (m.unused < KEPT) return false; m.close(); return true; });
        long now = level.getGameTime();
        for (BuildFallPayload f : List.copyOf(FALLS.values())) {
            long struck = f.start() + f.ticks(), last = !f.great() ? struck + THROWN : DOWN.containsKey(f.id()) ? DOWN.get(f.id()) + DUST : struck + LOST;
            if (now > last || now < f.start() - 1200) over(f.id());
        }
    }

    private static void clear() {
        for (int id : List.copyOf(FALLS.keySet())) over(id);
        DOWN.clear();
    }

    @SubscribeEvent public static void left(ClientPlayerNetworkEvent.LoggingOut event) {
        MODELS.values().forEach(BuildModel::close);
        MODELS.clear();
        FALLS.clear();
        DOWN.clear();
        UNDER.clear();
        spots = List.of();
        sizes = List.of();
    }

    @SubscribeEvent public static void moved(ClientPlayerNetworkEvent.Clone event) { clear(); }

    private static boolean few() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }

    // ------------------------------------------------------------------
    // Adrift
    // ------------------------------------------------------------------

    /** Whether something {@code r} blocks round, {@code at} on the stage, would hide a build that hangs there. Small bits may pass before one. */
    static boolean hidden(Vec3 at, double r) {
        double off = at.length(), round = Math.toDegrees(Math.atan(r / off));
        if (round < 3) return false;
        for (BuildSpread.Spot spot : spots) if (at.dot(spot.at()) / off / spot.at().length() > Math.cos(Math.toRadians(round + spot.round() * .7))) return true;
        return false;
    }

    /** How one is turned about at first. A long one, a wall or a ship, shows them its side through most of the film. */
    private static float faces(int i, Vec3 at, float pace) {
        Vec3i size = sizes.get(i);
        float any = hash(307, i);
        if (Math.max(size.getX(), size.getZ()) < 1.8 * Math.min(size.getX(), size.getZ())) return TWO_PI * any;
        double side = size.getX() > size.getZ() ? Math.atan2(at.x, at.z) : Math.atan2(-at.z, at.x);
        return (float) side + (any < .5F ? 0 : Mth.PI) + .5F * (hash(308, i) - .5F) - 90 * pace;
    }

    /** Everyone's builds, {@code t} ticks into the drift, on its stage: turning slowly, blocks coming loose, then into the rift with the rest. */
    static void adrift(Canvas c, float t) {
        if (!c.solid()) return;
        Minecraft mc = Minecraft.getInstance();
        float pull = pulled(t), sun = smooth(HIT - 1, HIT + 6, t) * (1 - .6F * smooth(HIT + 10, HIT + 50, t)), rift = Math.min(1, open(t));
        boolean drawn = false;
        float[] look = look(t);
        Vec3 eyes = Vec3.directionFromRotation(look[1], look[0]);
        for (int i = 0; i < spots.size(); i++) {
            BuildModel m = MODELS.get(i);
            if (m == null || !m.ready()) continue;
            m.unused = 0;
            if (m.shown < 0) m.shown = 0;
            float gone = Mth.clamp(pull / (.72F + .2F * hash(301, i)), 0, 1), small = 1 - gone * gone;
            if (small <= .02F) continue;
            BuildSpread.Spot spot = spots.get(i);
            // (It drifts as far for its distance as any other, so never into the next one.)
            double off = spot.at().length();
            Vec3 at = spot.at().add(off * .00004 * t * (hash(303, i) - .5), off * (.00004 * t * (hash(305, i) - .5) + .004 * Mth.sin(t * .02F + i)), 0).lerp(RIFT, Math.pow(gone, 2.2)), from = at.subtract(c.camera());
            // Out of sight behind them.
            if (from.normalize().dot(eyes) < Math.cos(Math.toRadians(Math.min(180, 78 + spot.round())))) continue;
            float scale = small * spot.scale();
            float pace = (.0022F + .002F * hash(309, i)) * (i % 2 == 0 ? 1 : -1);
            Quaternionf turn = new Quaternionf().rotationY(faces(i, spot.at(), pace) + t * pace)
                    .rotateX(.18F + .34F * (hash(311, i) - .3F) + .0011F * t).rotateZ(.5F * (hash(313, i) - .5F) + .0008F * t);
            // Cold and dim out here, then the sun flaring over them, then the white of the rift; and out of the dark as it is first seen.
            float in = smooth(0, 14, m.shown + c.partial);
            float[] tint = mix(mix(new float[]{.72F, .76F, .92F}, new float[]{1, .86F, .66F}, sun), new float[]{1, 1, 1}, rift);
            for (int k = 0; k < 3; k++) tint[k] *= in;
            m.draw(mc, new Matrix4f().translation((float) from.x, (float) from.y, (float) from.z).rotate(turn).scale(scale), tint);
            drawn = true;
            // What has come off it hangs round it, in lumps as big for it as a house's blocks are for a house.
            for (int k = 0; k < 12; k++) {
                BlockState chip = m.chip(i * 31 + k);
                if (chip == null) break;
                float a = hash(321, i * 40 + k) * TWO_PI, r = m.reach * (.95F + .5F * hash(323, i * 40 + k));
                Vector3f o = turn.transform(new Vector3f(Mth.cos(a) * r, m.size * (hash(325, i * 40 + k) - .6F) * .6F, Mth.sin(a) * r)).mul(scale);
                float s = (.24F + .26F * hash(327, i * 40 + k)) * lump(m) * scale, spin = t * (.01F + .02F * hash(329, k));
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

    /** How big what comes off it is, for one of its size. */
    private static float lump(BuildModel m) { return Mth.clamp(m.size / 30F, 1, 7); }

    // ------------------------------------------------------------------
    // Coming down
    // ------------------------------------------------------------------

    static boolean live() { return !FALLS.isEmpty(); }

    /** How far down {@code f} is, 0 to 1 (over 1 once it has struck; below 0 before it starts). */
    private static float fallen(BuildFallPayload f, float partial) { return (Minecraft.getInstance().level.getGameTime() - f.start() + partial) / f.ticks(); }

    /** Where it strikes: a great one's middle is still over the ground then. */
    private static Vec3 strikes(BuildFallPayload f) { return f.land().add(0, f.lift(), 0); }

    /** Where it is, drawn nearer the eye by {@code k} if it is far off: {x, y, z, k}. */
    private static double[] seen(BuildFallPayload f, BuildModel m, float fallen, Vec3 eye) {
        Vec3 at = BuildGeometry.at(f.from(), strikes(f), fallen);
        double away = at.distanceTo(eye), k = away > FAR ? FAR / away : 1;
        // (A great one is drawn where it is as long as all of it is this side of the far plane.)
        if (f.great()) k = Math.min(1, Minecraft.getInstance().options.getEffectiveRenderDistance() * 64 * .9 / (away + m.reach * 1.5));
        at = eye.add(at.subtract(eye).scale(k));
        return new double[]{at.x, at.y, at.z, k};
    }

    /** How it hangs as it falls: over on its side at first, turning, and nearly level by the ground. The bigger, the less it is thrown about. */
    private static Quaternionf turn(BuildFallPayload f, BuildModel m, float fallen) {
        float left = 1 - Mth.clamp(fallen, 0, 1), side = hash(331, f.id()) < .5F ? 1 : -1, heavy = f.great() ? Math.min(1, 36 / m.reach) : 1;
        Vec3 way = f.land().subtract(f.from()).normalize();
        return new Quaternionf().rotationAxis(side * heavy * (.14F * heavy + .75F * left), (float) way.z, 0, (float) -way.x).rotateY(side * 1.5F * left);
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
                BuildModel m = MODELS.get(-f.id());
                float down = fallen(f, partial);
                if (m == null || !m.ready() || down < 0 || !stands(mc.level, f, down)) continue;
                m.unused = 0;
                if (m.shown < 0) m.shown = 0;
                double[] at = seen(f, m, Math.min(1, down), eye);
                float heat = smooth(0, .12F, down), struck = Math.max(0, down - 1) * f.ticks();
                // One that stands shudders on, less and less.
                double shake = struck > 0 ? .5 * Math.exp(-struck / 14) + .05 : 0, beat = mc.level.getGameTime() % 24000 + partial;
                m.draw(mc, new Matrix4f().translation((float) (at[0] - eye.x + shake * Math.sin(beat * 2.3)), (float) (at[1] - eye.y - shake), (float) (at[2] - eye.z + shake * Math.sin(beat * 2.9 + 1)))
                        .rotate(turn(f, m, down)).scale((float) at[3]), new float[]{1, 1 - .1F * heat, 1 - .2F * heat});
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

    /** Whether its model is still to be seen, {@code down} of its way. */
    private static boolean stands(net.minecraft.world.level.Level level, BuildFallPayload f, float down) {
        if (!f.great()) return down <= 1 + STAYS / (float) f.ticks();
        Long gone = DOWN.get(f.id());
        return gone == null || level.getGameTime() < gone + OVER;
    }

    static void drawLive(Canvas c) {
        for (BuildFallPayload f : FALLS.values()) {
            BuildModel m = MODELS.get(-f.id());
            float down = fallen(f, c.partial());
            if (m == null || m.size == 0 || down < 0) continue;
            if (down <= 1) { fall(c, f, m, down); continue; }
            float t = (down - 1) * f.ticks();
            thrown(c, f, m, t);
            if (!f.great()) continue;
            Long gone = DOWN.get(f.id());
            float since = gone == null ? -1 : c.level.getGameTime() - gone + c.partial();
            dust(c, f, m, t, since);
            if (since >= 0) apart(c, f, m, since);
        }
    }

    /** The fire round it, the smoke and the blocks it leaves behind, and its ring on the ground, filling exactly as it falls. */
    private static void fall(Canvas c, BuildFallPayload f, BuildModel m, float down) {
        Vec3 eye = c.camera();
        burning(c, new Burning(to -> seen(f, m, to, eye), strikes(f).subtract(f.from()).normalize(), m.reach, m.size, .17F, f.id() * 977, f.great() ? .5F * lump(m) : .5F, m::chip), down);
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
        if (f.great()) { draped(c, f, down, dark); return; }
        if (o.distanceToSqr(c.camera()) > 200 * 200) return;
        float in = smooth(0, .05F, down), late = smooth(.7F, 1, down), from = -Mth.HALF_PI, to = from + TWO_PI * Mth.clamp(down, 0, 1);
        if (dark) { c.ring(o, UP, f.blast(), .9F, from, to, DARK, in * .7F); c.ring(o, UP, f.blast(), .5F, 0, TWO_PI, DARK, in * .4F); return; }
        c.ring(o, UP, f.blast(), .16F, 0, TWO_PI, FIRE, in * .4F);
        c.ring(o, UP, f.blast(), .34F, from, to, HOT, in * .9F);
        c.glow(o.add(0, .4, 0), f.blast() * .5F * late, FIRE, late * .4F);
    }

    /** A great one's ring lies over hills and hollows. */
    private static void draped(Canvas c, BuildFallPayload f, float down, boolean dark) {
        Vec3 o = f.land();
        if (o.distanceTo(c.camera()) > 240 + f.blast()) return;
        int n = Mth.clamp((int) (f.blast() * TWO_PI / 4), 48, 200);
        float in = smooth(0, .05F, down);
        Vec3[] way = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) {
            double a = -Mth.HALF_PI + TWO_PI * i / n, x = o.x + Math.cos(a) * f.blast(), z = o.z + Math.sin(a) * f.blast();
            BlockPos at = BlockPos.containing(x, o.y, z);
            way[i] = new Vec3(x, (c.level.hasChunkAt(at) ? c.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()) : o.y) + .35, z);
        }
        if (dark) { c.ribbon(way, 1.6F, DARK, in * .6F, in * .6F); return; }
        c.ribbon(way, .5F, FIRE, in * .45F, in * .45F);
        int filled = Mth.clamp((int) (n * down), 1, n);
        c.ribbon(java.util.Arrays.copyOf(way, filled + 1), 1.1F, HOT, in * .9F, in * .9F);
    }

    /** Struck: a flash, and its blocks thrown out over the ground, most of them on, the way it was going. */
    private static void thrown(Canvas c, BuildFallPayload f, BuildModel m, float t) {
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
            // (Out from under the whole of a great one, further and higher.)
            double big = f.great() ? 1.5 : 1, speed = big * (.18 + .62 * hash(seed, i + 640)), lift = big * (.45 + .85 * hash(seed, i + 650)), far = m.reach * (f.great() ? .8 + .3 * hash(seed, i + 645) : .4) + speed * t;
            double y = .5 + lift * t - .5 * .055 * t * t;
            if (y < -1) continue;
            float s = (.26F + .22F * hash(seed, i + 660)) * (f.great() ? Math.min(3, lump(m)) : 1), spin = t * (.12F + .25F * hash(seed, i + 670));
            c.block(m.chip(i), o.add(Math.cos(a) * far, y, Math.sin(a) * far), s, s, s, spin, spin * .8F, i);
        }
    }

    /** What a great one raises where it strikes: a bank of dust rolling out from under it, over its foot, until its wreck has stood a while ({@code since}, below 0 before). */
    private static void dust(Canvas c, BuildFallPayload f, BuildModel m, float t, float since) {
        if (!c.soft()) return;
        int seed = f.id() * 977, n = few() ? 26 : 72;
        boolean first = !UNDER.containsKey(f.id());
        float[] under = UNDER.computeIfAbsent(f.id(), id -> new float[n * 2]);
        float left = since < 0 ? 1 : 1 - smooth(DUST * .25F, DUST, since), out = 1 - (float) Math.exp(-t / 16), high = Math.min(m.size, m.reach * 2);
        for (int i = 0; i < n * 2; i++) {
            float a = (i + hash(seed, i + 700)) * TWO_PI * 2.618F, q = Mth.sqrt((i % n + .5F) / n), far = m.reach * (.25F + 1.05F * q), r = far * (.55F + .5F * out);
            // (As it was: the land it is given rises under it while it hangs there.)
            if (first) under[i] = under(c, f.land().add(Mth.cos(a) * far, 0, Mth.sin(a) * far));
            // Where there is a gap under it, as much dust again hangs down to whatever is there.
            if (i >= n && under[i] > -6) continue;
            float s = m.reach * (.2F + .16F * hash(seed, i + 720)) * (.45F + .6F * out) * (1.15F - .3F * q), rise = high * (.06F + .3F * hash(seed, i + 740) * (1.2F - q)) * out + .004F * t * s;
            Vec3 at = f.land().add(Mth.cos(a) * r, i < n ? rise : under[i] * (.35F + .65F * hash(seed, i % n + 750)), Mth.sin(a) * r);
            float alpha = left * smooth(0, 7, t) * (.5F + .3F * hash(seed, i + 760));
            // (Never in their eyes.)
            alpha *= smooth(s * .7F, s * 1.7F, (float) at.distanceTo(c.camera()));
            if (alpha < .01F) continue;
            c.cloud(at, s, s * .7F, s, i % 7, a + c.time() * .004F, alpha, Shades.smoke(c, mix(SMOKE, ASH, .35F + .5F * hash(seed, i + 780)), .5F * (float) Math.exp(-t / 30)));
        }
    }

    /** How far below {@code at} the ground or the water is: 0 or less. */
    private static float under(Canvas c, Vec3 at) {
        BlockPos p = BlockPos.containing(at);
        return c.level.hasChunkAt(p) ? Mth.clamp(c.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()) - (float) at.y, -80, 0) : 0;
    }

    /** It comes apart as its wreck takes its place: lumps of it drop from all over it. */
    private static void apart(Canvas c, BuildFallPayload f, BuildModel m, float t) {
        if (!c.solid() || t > THROWN) return;
        int seed = f.id() * 977 + 31;
        for (int i = 0; i < (few() ? 60 : 320); i++) {
            double x = (hash(seed, i) - .5) * 1.8 * m.reach, z = (hash(seed, i + 400) - .5) * 1.8 * m.reach, out = .08 + .2 * hash(seed, i + 800);
            double y = 2 + hash(seed, i + 1600) * Math.min(m.size, f.lift() * 1.7 + 4) - .5 * .05 * t * t;
            if (y < -1) continue;
            float s = (.3F + .4F * hash(seed, i + 1200)) * Math.min(3, lump(m)), spin = t * (.05F + .12F * hash(seed, i + 2000));
            double d = Math.max(1, Math.hypot(x, z));
            c.block(m.chip(i), f.land().add(x + x / d * out * t, y, z + z / d * out * t), s, s, s, spin, spin * .8F, i);
        }
    }
}
