package com.jayptucker.heroesevolved.client.sky;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.ClientMeteors;
import com.jayptucker.heroesevolved.compat.createsky.CreateSkyHoles;
import com.jayptucker.heroesevolved.config.ClientVisualSettings;
import com.jayptucker.heroesevolved.network.CloudHolePayload;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The holes in this client's clouds ({@code sky/CloudHoles} on the server says where shots, blasts and storms tore
 * them), plus the tunnels this client sees fast flyers and falling meteors leave as they pass through its own clouds.
 * Each hole is a capsule (a line with a radius) that opens, keeps widening, drifts with the wind and fills back in.
 * <p>
 * Two renderers cut them: {@link VanillaCloudHoles} (vanilla's flat layer, by whole cloud cells) and
 * {@code compat/createsky/CreateSkyHoles} (Create: Sky's 3D clouds of blocks, block by block as it marches them, with lit
 * walls and heaped rings). Each asks {@link #packVanilla} or {@link #packSky} for the nearest holes in its own coordinates.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ClientCloudHoles {
    private ClientCloudHoles() {}

    /** Holes kept at once, and how many each renderer cuts per frame (the nearest). */
    public static final int MAX = 96, SLOTS = 32;
    /** How fast something must move to tear a cloud it passes through, in blocks a tick (15 blocks a second). */
    public static final double FAST = .75;
    /** A trail turns into a new segment past this bend (cosine of 25 degrees) or this length in blocks. */
    static final double BEND = .906, SEGMENT = 48;
    /** Vanilla's cloud drift: its clouds slide 0.03 blocks a tick along X ({@code LevelRenderer.renderClouds}). */
    static final float VANILLA_DRIFT = .03F;

    /** A flyer's tunnel: starts at {@code r0}, widens to {@code r1}. */
    record Size(float r0, float r1, int grow, int life) {}
    static final Size FLYER = new Size(3, 16, 300, 1200), METEOR = new Size(8, 26, 200, 1600), GREAT_METEOR = new Size(14, 42, 200, 2000);

    public static final class Hole {
        public final Vec3 a;
        public Vec3 b;
        public final float r0, r1;
        public final int grow, life;
        public final boolean ring;
        final long born;
        /** Vanilla's drift (in blocks along X) when it was torn, so the hole rides with the clouds that were there. */
        final float vanillaShift;
        /** Create: Sky's wind offset when it was torn (NaN until known), so the hole rides with its cloud. */
        public double skyX = Double.NaN, skyZ = Double.NaN;

        Hole(Vec3 a, Vec3 b, float r0, float r1, int grow, int life, boolean ring) {
            this.a = a; this.b = b; this.r0 = r0; this.r1 = r1;
            this.grow = Math.max(1, grow); this.life = Math.max(this.grow + 1, life); this.ring = ring;
            this.born = clock;
            this.vanillaShift = VanillaCloudHoles.drift();
            double[] offset = CreateSkyHoles.offset();
            if (offset != null) { skyX = offset[0]; skyZ = offset[1]; }
        }

        /**
         * The radius {@code age} ticks after it was torn: snaps open to r0 and eases out to r1 over {@code grow}, keeps
         * widening slowly (another sixth) until two thirds of its life, then closes to nothing as the cloud fills back in.
         */
        public float radius(float age) {
            if (age < 0 || age >= life) return 0;
            float k = Math.min(1, age / grow);
            float r = r0 + (r1 - r0) * (1 - (1 - k) * (1 - k));
            float close = life * 2F / 3F;
            if (age > grow) r *= 1 + Mth.clamp((age - grow) / Math.max(1, close - grow), 0, 1) / 6F;
            if (age > close) {
                float c = 1 - (age - close) / (life - close);
                r *= c * c * (3 - 2 * c);
            }
            return r;
        }

        public float age(float partial) { return clock - born + partial; }
    }

    private static final class Trail {
        Hole hole;
        long seen;
    }

    private static final List<Hole> HOLES = new ArrayList<>();
    private static final Map<Integer, Trail> TRAILS = new HashMap<>();
    /** Where each falling meteor was last tick. */
    private static final Map<Integer, Vec3> METEORS = new HashMap<>();
    private static long clock;
    /** The world these holes belong to: a new world or dimension starts with a clear sky. */
    private static ClientLevel world;

    // ---------------------------------------------------------------- arriving

    public static void receive(CloudHolePayload p) {
        if (p.style() == CloudHolePayload.Style.WIPE.ordinal()) { HOLES.clear(); TRAILS.clear(); return; }
        add(new Hole(p.a(), p.b(), p.r0(), p.r1(), p.grow(), p.life(), p.style() == CloudHolePayload.Style.RING.ordinal()));
    }

    /** Tears a hole on this client only (a scripted scene's blast, whose film the server does not draw). */
    public static void local(Vec3 a, Vec3 b, float r0, float r1, int grow, int life, boolean ring) {
        add(new Hole(a, b, r0, r1, grow, life, ring));
    }

    private static void add(Hole hole) {
        if (HOLES.size() >= MAX) HOLES.stream().min(Comparator.comparingDouble(h -> h.life - h.age(0))).ifPresent(HOLES::remove);
        HOLES.add(hole);
    }

    public static List<Hole> all() { return List.copyOf(HOLES); }

    /** Whether holes are drawn at all (the Effects settings' switch). */
    public static boolean shown() {
        try { return ClientVisualSettings.CLOUD_HOLES.get(); } catch (RuntimeException notLoaded) { return true; }
    }

    // ---------------------------------------------------------------- flyers and meteors

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || Minecraft.getInstance().isPaused()) return;
        if (level != world) { reset(); world = level; }
        clock++;
        HOLES.removeIf(h -> h.age(0) >= h.life);
        if (!level.dimensionType().hasSkyLight() || level.dimensionType().hasCeiling()) { TRAILS.clear(); return; }
        for (AbstractClientPlayer p : level.players()) {
            double mid = p.getBbHeight() / 2;
            Vec3 now = p.position().add(0, mid, 0);
            Vec3 then = new Vec3(p.xo, p.yo + mid, p.zo);
            boolean flying = !p.onGround() && !p.isPassenger() && !p.isSpectator();
            track(p.getId(), flying ? then : null, now, FLYER, level);
        }
        java.util.Set<Integer> falling = new java.util.HashSet<>();
        for (ClientMeteors.View m : ClientMeteors.views()) {
            int key = -1_000_000 - m.id;
            falling.add(key);
            Vec3 now = m.sky(0);
            track(key, METEORS.put(key, now), now, m.great ? GREAT_METEOR : METEOR, level);
        }
        METEORS.keySet().retainAll(falling);
        TRAILS.values().removeIf(t -> clock - t.seen > 40);
    }

    /** Something moved from {@code then} to {@code now} this tick: if fast and in the clouds, its tunnel grows. */
    private static void track(int key, Vec3 then, Vec3 now, Size size, ClientLevel level) {
        Trail t = TRAILS.get(key);
        if (then == null || now.distanceTo(then) < FAST || !inClouds(level, now.y)) {
            if (t != null) t.hole = null;
            return;
        }
        if (t == null) { t = new Trail(); TRAILS.put(key, t); }
        Hole h = t.hole;
        Vec3 step = now.subtract(then).normalize();
        boolean extend = h != null && t.seen == clock - 1 && h.b.distanceTo(h.a) < SEGMENT
                && (h.b.distanceToSqr(h.a) < 1e-4 || h.b.subtract(h.a).normalize().dot(step) > BEND);
        if (extend) h.b = now;
        else add(t.hole = new Hole(then, now, size.r0, size.r1, size.grow, size.life, false));
        t.seen = clock;
    }

    /** Whether height {@code y} is in this client's clouds: vanilla's layer, or Create: Sky's volume when it draws them. */
    static boolean inClouds(ClientLevel level, double y) {
        float[] band = CreateSkyHoles.band();
        if (band != null) return y >= band[0] && y <= band[1];
        float h = level.effects().getCloudHeight();
        return !Float.isNaN(h) && y >= h - 10 && y <= h + 14;
    }

    // ---------------------------------------------------------------- packing for the renderers

    /** The holes worth cutting now, nearest the camera first, at most {@link #SLOTS}. */
    private static List<Hole> nearest(Vec3 camera, double reach, float partial, double low, double high) {
        List<Hole> out = new ArrayList<>();
        for (Hole h : HOLES) {
            float r = h.radius(h.age(partial));
            if (r <= 0 || Math.max(h.a.y, h.b.y) + r < low || Math.min(h.a.y, h.b.y) - r > high) continue;
            if (horizontal(h, camera) - r > reach) continue;
            out.add(h);
        }
        out.sort(Comparator.comparingDouble(h -> horizontal(h, camera)));
        return out.size() > SLOTS ? out.subList(0, SLOTS) : out;
    }

    /** Horizontal distance from {@code p} to the hole's line. */
    private static double horizontal(Hole h, Vec3 p) {
        double dx = h.b.x - h.a.x, dz = h.b.z - h.a.z, len = dx * dx + dz * dz;
        double t = len < 1e-6 ? 0 : Mth.clamp(((p.x - h.a.x) * dx + (p.z - h.a.z) * dz) / len, 0, 1);
        return Math.hypot(p.x - (h.a.x + dx * t), p.z - (h.a.z + dz * t));
    }

    /**
     * Vanilla's holes into {@code out} (8 floats each: a.xyz, radius, b.xyz, 0) in its cloud texture's cells: one cell
     * is 12 blocks, X shifted by the clouds' drift since the hole was torn and Z by vanilla's 0.33, wrapped near 0..256
     * so the shader's wrap-around stays exact. {@code layer} is the cloud layer's height; returns how many.
     */
    static int packVanilla(float[] out, Vec3 camera, float layer, float partial) {
        if (!shown()) return 0;
        List<Hole> holes = nearest(camera, 480, partial, layer - 4, layer + 8);
        int n = 0;
        for (Hole h : holes) {
            float r = h.radius(h.age(partial));
            double ax = (h.a.x + h.vanillaShift) / 12, az = h.a.z / 12 + .33, bx = (h.b.x + h.vanillaShift) / 12, bz = h.b.z / 12 + .33;
            double wx = Math.floor(ax / 256) * 256, wz = Math.floor(az / 256) * 256;
            int o = n * 8;
            out[o] = (float) (ax - wx); out[o + 1] = (float) (h.a.y / 12); out[o + 2] = (float) (az - wz); out[o + 3] = r / 12;
            out[o + 4] = (float) (bx - wx); out[o + 5] = (float) (h.b.y / 12); out[o + 6] = (float) (bz - wz); out[o + 7] = 0;
            n++;
        }
        return n;
    }

    /**
     * Create: Sky's holes for one frame, camera-relative in blocks in its clouds' own frame (moved with the wind since
     * each hole was torn, as its clouds are): {@code a} gets a.xyz and the radius, {@code b} gets b.xyz and the ring's
     * tube (0 for none), {@code ring} the ring's centre and radius. The camera is at {@code camera}, its clouds' wind
     * offset is {@code offsetX, offsetZ}, their base {@code base} and they reach {@code thickness} above it. A ring sits
     * a quarter of the way up the clouds where the hole's line crosses that height (a short hole's ring at its middle),
     * a fifth again wider than the hole, with a tube a fifth of its radius. Returns how many.
     */
    public static int packSky(float[] a, float[] b, float[] ring, Vec3 camera, double offsetX, double offsetZ,
                              float base, float thickness, float partial) {
        if (!shown()) return 0;
        List<Hole> holes = nearest(camera, 2048, partial, base - 32, base + thickness + 32);
        double ringY = base + Math.min(48, thickness * .25);
        int n = 0;
        for (Hole h : holes) {
            if (Double.isNaN(h.skyX)) { h.skyX = offsetX; h.skyZ = offsetZ; }
            float r = h.radius(h.age(partial));
            double dx = h.skyX - offsetX - camera.x, dy = -camera.y, dz = h.skyZ - offsetZ - camera.z;
            int o = n * 4;
            a[o] = (float) (h.a.x + dx); a[o + 1] = (float) (h.a.y + dy); a[o + 2] = (float) (h.a.z + dz); a[o + 3] = r;
            b[o] = (float) (h.b.x + dx); b[o + 1] = (float) (h.b.y + dy); b[o + 2] = (float) (h.b.z + dz);
            b[o + 3] = h.ring ? r * .2F + 4 * Math.min(1, r / 20) : 0;
            Vec3 mid = h.a.add(h.b).scale(.5);
            if (h.ring && h.a.distanceTo(h.b) > 16 && Math.abs(h.b.y - h.a.y) > 1)
                mid = h.a.add(h.b.subtract(h.a).scale(Mth.clamp((ringY - h.a.y) / (h.b.y - h.a.y), 0, 1)));
            ring[o] = (float) (mid.x + dx); ring[o + 1] = (float) (mid.y + dy); ring[o + 2] = (float) (mid.z + dz);
            ring[o + 3] = r * 1.2F + 6 * Math.min(1, r / 20);
            n++;
        }
        return n;
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        reset();
        world = null;
    }

    /** Clears every hole (a new world or dimension). */
    public static void reset() {
        HOLES.clear();
        TRAILS.clear();
        METEORS.clear();
    }
}
