package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.sound.SkimSound;
import com.jayptucker.heroesevolved.flight.FlightVisualGeometry;
import com.jayptucker.heroesevolved.network.ClientFlightVisualState;
import com.jayptucker.heroesevolved.speed.SpeedMovement;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * What a flyer low over a surface, or a speedster running on water, does to it (December 2026, the user: spray thrown up
 * behind, "like a jet flying across the water does", larger the faster you go). All of it is drawn on each client from
 * where they are drawn and what lies under them; the server knows nothing of it, and nothing here moves or hurts anyone.
 *
 * <ul>
 *   <li><b>The wake:</b> two walls of water peel off either side of the path, curl outward and fall back, with a rooster
 *   tail down the middle, drops flung off their torn lips, mist that hangs after them and a V of foam left on the water.
 *   Height goes by the square of the launch speed, so it grows steeply with the wheel: about a block at the first cruise
 *   speed, over four at the top, twice that behind a Skyburst. Lower is bigger, and a hard turn throws the outside wall
 *   higher.</li>
 *   <li><b>A hover</b> presses rings out across the water.</li>
 *   <li><b>Going in</b> at speed throws up a crown of water where the flyer broke the surface ({@link Splash}).</li>
 *   <li><b>A sonic boom or a Skyburst</b> low over water drives a ring of spray out across it ({@link #front}).</li>
 *   <li><b>A runner on the water</b> (Superspeed) throws the tail up tall and narrow off their heels instead, with a small
 *   splash at every footfall and their own lightning caught in the surface ({@link #runWake}); stopping dead heaves a wave
 *   on ahead of them ({@link #plough}).</li>
 *   <li><b>Lava</b> answers the same way, heavier and glowing; <b>sand and snow</b> are blown up in a trail of dust.</li>
 * </ul>
 *
 * A point of the wake is a sample of the path, laid where the surface was, and everything about it is worked out from its
 * age by one throw ({@code lift * age - G * age * age / 2}), so the walls rise and fall as water does whatever the frame
 * rate.
 */
public final class SurfaceWake {
    private static final float[] TEAL = rgb(0x3CC2D6), SHALLOW = rgb(0x9EE8F2), FOAM = rgb(0xF2FBFF);
    /** A speedster's lightning (SpeedArt's), as the water catches it. */
    private static final float[] GOLD = rgb(0xFFC640);
    private static final float[] MOLTEN = rgb(0xD63C06), HOT = rgb(0xFF8A1E), WHITE_HOT = rgb(0xFFE08A);

    /** How fast thrown water falls back, in blocks a tick a tick. */
    static final float G = .08F;
    /** Ticks a sample is kept: as long as its foam shows. */
    private static final float LIFE = 60;
    /** A sample is kept this often (ticks), or once the flyer has gone this far. */
    private static final double INTERVAL = .45, SPACING = 1.6;
    /** A flyer who skims again within this many ticks carries the same wake on. */
    private static final double REJOIN = 4;
    /** Farther than this between frames is a teleport. */
    private static final double CUT = 48;
    private static final int MOST = 180;
    /** Slowest travel across the surface that raises a wake; below it (and close above) the water is pressed instead. */
    static final float SLOWEST = .45F;
    /** The slowest run on water that raises spray: a little under a sprint with Accelerate at its lowest. */
    private static final float WALK = .3F;
    /** Ticks a footfall's splash lasts. */
    private static final float STEP_LIFE = 13;
    /** The speed the wake's size is measured against: the top cruise. */
    private static final float TOP = 3.2F;
    /** How high a hover still presses the water. */
    private static final float HOVER = 5.5F;
    /** The deepest a look for the surface goes. */
    private static final int DEEPEST = 13;

    enum Kind { WATER, LAVA, DUST }

    /** The surface under a point: how high it is, what it is, and (for dust) its colour. */
    private record Surface(double y, Kind kind, float[] color) {}

    /**
     * One point of a wake, on the surface: which way they went, how fast and how low, how hard they turned, and whether
     * they ran there on their feet.
     */
    private record Sample(double x, double y, double z, double time, float dx, float dz, float power, float near, float turn,
                          Kind kind, float[] color, boolean run, int id, boolean cut) {}

    /** Where a runner's foot struck the water: left (-1) or right (1), and how fast they were going. */
    private record Step(double x, double y, double z, double time, float power, int seed) {}

    private static final class Trail {
        final ArrayDeque<Sample> samples = new ArrayDeque<>();
        /** A runner's footfalls, newest first: where they were last counted from, how far since the last, and which foot. */
        final ArrayDeque<Step> steps = new ArrayDeque<>();
        Vec3 footing;
        double walked, pattered = -1000;
        int foot = 1;
        boolean ran;
        int next;
        /** The sample at the flyer as drawn this frame, or null when they are not skimming. */
        Sample live;
        /** Whether the last frame had them skimming, and when they last were: what lets this frame carry the same wake on. */
        boolean skimming;
        double skimmed = -1000;
        /** Whether the last frame had them flying in the air. */
        boolean flew;
        /** Their hover's hold on the water, eased, and where. */
        float hover;
        Vec3 pressed;
        double seen;
        /** The last place they were flying in the air, how fast, and when: what they hit the water with. */
        Vec3 air;
        double airTime = -1000;
        float airSpeed;
        SkimSound sound;
    }

    /** Where a flyer went into the water: a crown thrown up from the spot. */
    private record Splash(Vec3 at, double time, float size, int seed) {}

    private static final Map<Integer, Trail> TRAILS = new HashMap<>();
    private static final List<Splash> SPLASHES = new ArrayList<>();
    private static ClientLevel world;
    private static double sampled = Double.NaN;
    /** One strand of samples being drawn, newest first; reused. */
    private static final List<Sample> STRAND = new ArrayList<>();

    private SurfaceWake() {}

    /** Whether anything is drawn, or someone is flying or running on water who might raise something next. */
    static boolean live(ClientLevel level) {
        if (!SPLASHES.isEmpty() || !TRAILS.isEmpty()) return true;
        for (Player player : level.players()) if (flying(player) || SpeedMovement.onWaterRun(player)) return true;
        return false;
    }

    public static void clear() { TRAILS.clear(); SPLASHES.clear(); world = null; sampled = Double.NaN; }

    /** How loud a flyer's spray is now, 0 (none, or dust) to a little over 1. */
    public static float loudness(int id) {
        Trail trail = TRAILS.get(id);
        return trail == null || trail.live == null || trail.live.kind != Kind.WATER ? 0 : trail.live.power * trail.live.near;
    }

    /** How high the spray behind this flyer is thrown now, in blocks, over any liquid (for the preview's checks). */
    public static float sprayHeight(int id) {
        Trail trail = TRAILS.get(id);
        return trail == null || trail.live == null || trail.live.kind == Kind.DUST ? 0 : height(lift(trail.live.power, trail.live.near));
    }

    /** How many times this flyer's wake was cut in the last {@code ticks} (for the preview's checks). */
    public static int breaks(int id, double ticks) {
        Trail trail = TRAILS.get(id);
        int cuts = 0;
        if (trail != null) for (Sample s : trail.samples) if (s.cut && sampled - s.time < ticks) cuts++;
        return cuts;
    }

    /** How many of this runner's footfalls still show on the water (for the preview's checks). */
    public static int footfalls(int id) {
        Trail trail = TRAILS.get(id);
        return trail == null ? 0 : trail.steps.size();
    }

    /** How many crowns of water stand where flyers went in (for the preview's checks). */
    public static int splashes() { return SPLASHES.size(); }

    // ------------------------------------------------------------------ the numbers

    /** How far above a surface a flyer at this speed (blocks a tick) still raises it. */
    static float reach(float speed) { return 2.5F + 2 * Math.min(speed, 4); }

    /** A speed as a share of the top cruise, to 1.6 (a Skyburst). */
    static float power(float speed) { return clamp(speed / TOP, 0, 1.6F); }

    /** How fast water is thrown up, in blocks a tick; its height goes by the square of this ({@link #height}). */
    static float lift(float power, float near) { return (.2F + .62F * power) * sqrt(Math.max(0, near)); }

    /** The most a throw at {@code lift} rises, in blocks. */
    static float height(float lift) { return lift * lift / (2 * G); }

    /** The surface under a point, looking down at most {@code depth} blocks, or null (dry land, or too high). */
    private static Surface under(ClientLevel level, double x, double y, double z, float depth) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(floor(x), floor(y + .3), floor(z));
        for (int i = 0; i <= Math.min(DEEPEST, ceil(depth) + 1); i++, at.move(Direction.DOWN)) {
            var state = level.getBlockState(at);
            if (state.isAir()) continue;
            FluidState fluid = state.getFluidState();
            if (!fluid.isEmpty()) {
                Kind kind = fluid.is(FluidTags.WATER) ? Kind.WATER : fluid.is(FluidTags.LAVA) ? Kind.LAVA : null;
                double top = at.getY() + fluid.getHeight(level, at);
                return kind == null || y - top > depth ? null : new Surface(top, kind, null);
            }
            if (state.is(BlockTags.SAND) || state.is(BlockTags.SNOW) || state.is(BlockTags.CONCRETE_POWDER)) {
                var shape = state.getShape(level, at);
                double top = at.getY() + (shape.isEmpty() ? 0 : shape.max(Direction.Axis.Y));
                return y - top > depth ? null : new Surface(top, Kind.DUST, mix(rgb(state.getMapColor(level, at).col), FOAM, .22F));
            }
            // Grass, flowers and the like are looked through; anything solid is dry land.
            if (!state.getCollisionShape(level, at).isEmpty()) return null;
        }
        return null;
    }

    private static boolean flying(Player player) {
        int id = player.getId();
        return (ClientFlightVisualState.isFlightEnabled(id) || ClientFlightVisualState.isFlightActive(id))
                && player.isAlive() && !player.isSpectator() && !player.onGround() && !player.isInWater()
                && !ClientFlightVisualState.isPyroFlight(id) && !ClientFlightVisualState.isSunflight(id) && !ClientFlightVisualState.isCycloneActive(id);
    }

    // ------------------------------------------------------------------ following the flyers

    /** Once a frame: what each flyer is over now, kept as a sample when they have moved on far enough. */
    static void sample(Canvas c) {
        double now = c.tick() + c.tickPartial();
        if (now == sampled) return;
        sampled = now;
        if (world != c.level) { TRAILS.clear(); SPLASHES.clear(); world = c.level; }
        // Whoever has gone (logged out, unloaded) or stopped flying leaves only what is already on the water.
        for (Trail trail : TRAILS.values()) trail.live = null;
        for (Player player : c.level.players()) {
            Trail trail = TRAILS.get(player.getId());
            Vec3 at = player.getPosition(c.partial);
            boolean near = at.distanceToSqr(c.camera()) <= 192 * 192;
            boolean flies = near && flying(player);
            if (flies || near && SpeedMovement.onWaterRun(player)) {
                if (trail == null) TRAILS.put(player.getId(), trail = new Trail());
                if (flies) follow(c, player, trail, at, now);
                else run(c, player, trail, at, now);
            } else if (trail != null) {
                trail.hover = 0;
                trail.skimming = false;
                if (near && (trail.flew || now - trail.airTime < 5) && player.isInWater()) splash(c, player, trail, now);
                trail.flew = false;
            }
        }
        TRAILS.values().removeIf(trail -> {
            while (!trail.samples.isEmpty() && now - trail.samples.peekLast().time > LIFE) trail.samples.removeLast();
            while (!trail.steps.isEmpty() && now - trail.steps.peekLast().time > STEP_LIFE) trail.steps.removeLast();
            return trail.samples.isEmpty() && trail.steps.isEmpty() && now - trail.airTime > 40;
        });
        SPLASHES.removeIf(s -> now - s.time > 44 || now < s.time - 1);
    }

    private static void follow(Canvas c, Player player, Trail trail, Vec3 at, double now) {
        Vec3 travel = FlightVisualGeometry.travel(player);
        float speed = (float) travel.length(), across = (float) travel.horizontalDistance();
        boolean carriesOn = carriesOn(trail, now);
        trail.skimming = trail.ran = false;
        trail.air = at;
        trail.flew = true;
        trail.airTime = now;
        trail.airSpeed = speed;
        float reach = reach(speed);
        Surface under = under(c.level, at.x, at.y, at.z, Math.max(reach, HOVER));
        float above = under == null ? 100 : (float) (at.y - under.y);

        // Hanging close over a liquid: the air that holds the flyer up presses it down.
        boolean presses = under != null && under.kind == Kind.WATER && across < SLOWEST;
        float hold = presses ? 1 - smooth(1, HOVER, above) : 0;
        trail.hover += (hold - trail.hover) * Math.min(1, (float) (now - trail.seen) * .18F);
        trail.seen = now;
        if (presses) trail.pressed = new Vec3(at.x, under.y, at.z);

        float near = under == null ? 0 : 1 - smooth(1.2F, under.kind == Kind.WATER ? reach : reach * .75F, above);
        if (across < SLOWEST || near < .02F) return;
        // It eases in from the slowest speed, so slowing to a hover lets the walls down rather than cutting them.
        near *= smooth(SLOWEST, SLOWEST + .4F, across);
        float dx = (float) (travel.x / across), dz = (float) (travel.z / across);
        // The water starts to part a little ahead of the body.
        lay(player, trail, at.x + dx * .9, at.z + dz * .9, dx, dz, power(across), near, under, false, carriesOn, now);
    }

    /**
     * Whether this frame carries the last one's wake on. However long the last frame took: a stall must not break the
     * wake, nor a frame or two in which they did not count as skimming. Only a real gap in it does.
     */
    private static boolean carriesOn(Trail trail, double now) {
        return (trail.skimming || now - trail.skimmed < REJOIN) && !trail.samples.isEmpty();
    }

    /** Someone running on the water: the wake off their heels, and each foot as it strikes. */
    private static void run(Canvas c, Player player, Trail trail, Vec3 at, double now) {
        // The step just taken, not the velocity: by the time a frame is drawn the ground's drag has nearly halved that.
        double sx = player.getX() - player.xo, sz = player.getZ() - player.zo;
        float across = (float) Math.sqrt(sx * sx + sz * sz);
        boolean carriesOn = carriesOn(trail, now);
        // What they go in with if they stop and sink: the run's pace, easing off, since a runner stops in a tick or two.
        trail.airSpeed = trail.ran ? Math.max(across, trail.airSpeed - .05F * (float) Math.min(20, now - trail.airTime)) : across;
        trail.hover = 0;
        trail.skimming = false;
        trail.ran = trail.flew = true;
        trail.air = at;
        trail.airTime = now;
        Surface under = under(c.level, at.x, at.y, at.z, 1);
        if (under == null || under.kind != Kind.WATER || across < WALK) return;
        float dx = (float) (sx / across), dz = (float) (sz / across), power = Math.min(1.1F, power(across));
        // Onto the water at a run, off the shore or down from a jump: the first foot throws up a crown.
        if (!carriesOn) SPLASHES.add(new Splash(new Vec3(at.x, under.y + .05, at.z), now, clamp(.3F + across * .5F, .5F, 1.8F),
                player.getId() * 31 + (int) c.tick()));

        double moved = trail.footing == null || !carriesOn ? 0 : Math.sqrt(sq(at.x - trail.footing.x) + sq(at.z - trail.footing.z));
        trail.footing = at;
        trail.walked = moved > CUT || !carriesOn ? 0 : trail.walked + moved;
        float stride = 1.1F + .9F * across;
        for (int i = 0; i < 8 && trail.walked >= stride; i++) {
            trail.walked -= stride;
            trail.foot = -trail.foot;
            // Where along this frame's way it fell, and when.
            double back = trail.walked, out = trail.foot * .2;
            trail.steps.addFirst(new Step(at.x - dx * back - dz * out, under.y + .05, at.z - dz * back + dx * out, now - back / across, power, trail.next++));
            if (now - trail.pattered < 4) continue;
            trail.pattered = now;
            c.level.playLocalSound(at.x, at.y, at.z, SoundEvents.PLAYER_SPLASH, SoundSource.PLAYERS, .08F + .1F * power,
                    1.45F + .3F * hash(trail.next, 61), false);
        }
        trail.walked = Math.min(trail.walked, stride);
        lay(player, trail, at.x - dx * .2, at.z - dz * .2, dx, dz, power, smooth(WALK, WALK + .35F, across), under, true, carriesOn, now);
    }

    /** Keeps this frame's point of the wake, and what lies between it and the last. */
    private static void lay(Player player, Trail trail, double x, double z, float dx, float dz, float power, float near, Surface under,
                            boolean run, boolean carriesOn, double now) {
        // How hard they are turning, over the last few ticks: positive to the right, up to 1.
        float turn = 0;
        for (Sample s : trail.samples) if (now - s.time > 2.5) {
            if (now - s.time < 8) turn = clamp((dx * -s.dz + dz * s.dx) / (float) (now - s.time) * 7, -1, 1);
            break;
        }
        Sample last = trail.samples.peekFirst();
        boolean cut = !carriesOn || last.run != run || last.kind != under.kind || sq(last.x - x) + sq(last.z - z) > CUT * CUT || Math.abs(last.y - .05 - under.y) > 1.5;
        Sample here = new Sample(x, under.y + .05, z, now, dx, dz, power, near, turn, under.kind, under.color, run, trail.next, cut);
        double gap = cut ? 0 : Math.sqrt(sq(last.x - x) + sq(last.z - z));
        if (cut || now - last.time >= INTERVAL || gap >= SPACING) {
            // A slow frame covers many blocks: fill in the path between, or the walls span it in one long facet.
            int between = Math.min(24, (int) (gap / SPACING) - 1);
            for (int i = 1; i <= between; i++) {
                float k = i / (float) (between + 1);
                trail.samples.addFirst(new Sample(lerp(k, last.x, x), lerp(k, last.y, here.y), lerp(k, last.z, z), lerp(k, last.time, now),
                        lerp(k, last.dx, dx), lerp(k, last.dz, dz), lerp(k, last.power, here.power), lerp(k, last.near, near),
                        lerp(k, last.turn, turn), here.kind, here.color, run, trail.next++, false));
            }
            here = new Sample(x, here.y, z, now, dx, dz, here.power, near, turn, here.kind, here.color, run, trail.next++, cut);
            trail.samples.addFirst(here);
        }
        trail.live = here;
        trail.skimming = true;
        trail.skimmed = now;
        while (trail.samples.size() > MOST) trail.samples.removeLast();
        if (loudness(player.getId()) > .04F && (trail.sound == null || trail.sound.isStopped())) {
            trail.sound = new SkimSound(player);
            Minecraft.getInstance().getSoundManager().play(trail.sound);
        }
    }

    /** They were flying and now they are in the water: a crown where they broke it, as big as they were fast. */
    private static void splash(Canvas c, Player player, Trail trail, double now) {
        trail.airTime = -1000;
        // Where the tick put them, in the water: as drawn they are still a block or two over it in a fast dive.
        Vec3 at = player.position();
        double top = Double.NaN;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(floor(at.x), floor(at.y), floor(at.z));
        for (int i = 0; i < DEEPEST; i++, p.move(Direction.UP)) {
            FluidState fluid = c.level.getFluidState(p);
            if (fluid.is(FluidTags.WATER)) top = p.getY() + fluid.getHeight(c.level, p);
            else if (i > 1 || !Double.isNaN(top)) break;
        }
        if (Double.isNaN(top)) return;
        // Where the line from the last spot in the air to here met the water.
        double k = Math.abs(trail.air.y - at.y) < .01 ? 1 : clamp((trail.air.y - top) / (trail.air.y - at.y), 0D, 1D);
        Vec3 spot = new Vec3(lerp(k, trail.air.x, at.x), top + .05, lerp(k, trail.air.z, at.z));
        // A runner only sinks through the surface they stood on: far less water than a dive throws.
        float size = trail.ran ? clamp(.35F + trail.airSpeed * .7F, .5F, 2.4F) : clamp(.5F + trail.airSpeed * 1.1F, .6F, 6);
        SPLASHES.add(new Splash(spot, now, size, player.getId() * 31 + (int) c.tick()));
        if (size > 1.6F) c.level.playLocalSound(spot.x, spot.y, spot.z, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.PLAYERS,
                Math.min(1.6F, .3F + size * .2F), 1.05F - size * .09F, false);
    }

    // ------------------------------------------------------------------ drawing

    private static boolean minimal() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }
    private static boolean detail() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.ALL; }

    /** Fades a point near the camera, so spray passing the eye (a third-person view rides in the wake) never fills it. */
    private static float clear(Canvas c, double x, double y, double z, float near) {
        double dx = x - c.cx, dy = y - c.cy, dz = z - c.cz;
        return smooth(near * .5F, near * 1.7F, (float) Math.sqrt(dx * dx + dy * dy + dz * dz));
    }

    /** How close to the camera the walls being drawn fade out ({@link #clear}). */
    private static float room = 1.1F;

    /** Samples where everyone is once a frame, in the soft pass that comes first, then draws both passes. */
    static void drawLive(Canvas c) {
        if (c.soft()) sample(c);
        draw(c);
    }

    private static void draw(Canvas c) {
        if (c.solid() || SPLASHES.isEmpty() && TRAILS.isEmpty()) return;
        double now = c.tick() + c.tickPartial();
        float time = (float) (now % 2400);
        boolean minimal = minimal(), detail = detail();
        for (Splash s : SPLASHES) crown(c, s.at, s.size, (float) (now - s.time), s.seed, minimal, detail);
        for (Map.Entry<Integer, Trail> entry : TRAILS.entrySet()) {
            Trail trail = entry.getValue();
            if (trail.hover > .02F && trail.pressed != null) press(c, trail.pressed, trail.hover, time, entry.getKey(), minimal);
            for (Step s : trail.steps) footfall(c, s, (float) (now - s.time), minimal);
            // The view behind your own back hangs a few blocks off your heels, where the tail stands: it has to thin there.
            Player viewer = Minecraft.getInstance().player;
            room = trail.ran && viewer != null && viewer.getId() == entry.getKey() ? 2.6F : 1.1F;
            STRAND.clear();
            if (trail.live != null) STRAND.add(trail.live);
            for (Sample s : trail.samples) {
                // The live one may just have been kept as the newest: once is enough.
                if (s != trail.live) STRAND.add(s);
                if (s.cut) { strand(c, now, trail.live, minimal, detail); STRAND.clear(); }
            }
            strand(c, now, trail.live, minimal, detail);
            if (trail.live != null && trail.live.kind == Kind.WATER && !minimal) spindrift(c, entry.getKey(), trail.live, time);
        }
        STRAND.clear();
    }

    /** How far the wake being drawn fades in at each of its ends, in samples; its head only once the flyer has left it. */
    private static boolean headless;

    private static float ends(int index, int size) {
        return Math.min(1, Math.min(headless ? index / 4F : 1, (size - 1 - index) / 4F));
    }

    private static void strand(Canvas c, double now, Sample live, boolean minimal, boolean detail) {
        List<Sample> path = STRAND;
        if (path.size() < 2) return;
        headless = path.getFirst() != live;
        Kind kind = path.getFirst().kind;
        if (kind == Kind.DUST) { dust(c, path, now, minimal, detail); return; }
        foam(c, path, now, kind);
        if (path.getFirst().run) { runWake(c, path, now, live, minimal, detail); return; }
        // Water is matter, not light: none of it is drawn in the glow (it photographed as neon). Lava glows.
        if (kind == Kind.WATER && c.glow()) return;
        // The rooster tail: a fan straight up off the middle of the path, a moment behind the flyer.
        if (!minimal) wall(c, path, now, kind, 0, 1.12F, 0, .42F, 80, true);
        for (int side = -1; side <= 1; side += 2) {
            wall(c, path, now, kind, side, 1, 1, .5F, 0, !minimal);
            // A second, lower and whiter wall inside the first gives the sheet a thickness.
            if (!minimal) wall(c, path, now, kind, side, .62F, .72F, .42F, 40, false);
        }
        if (!c.soft() || minimal) return;
        drops(c, path, now, kind, detail ? 5 : 2);
        if (kind == Kind.WATER) mist(c, path, now, detail ? 2 : 4);
    }

    /**
     * A runner's wake: the rooster tail their heels kick up, two sheets standing almost shut so it is tall and narrow from
     * any side (one flat sheet vanishes from behind), a low curl off either foot, drops and mist.
     */
    private static void runWake(Canvas c, List<Sample> path, double now, Sample live, boolean minimal, boolean detail) {
        if (c.glow()) {
            if (headless) return;
            // Their lightning, caught in the water under them and a little way back.
            Vec3 feet = new Vec3(live.x, live.y, live.z);
            float bright = live.near * (.4F + .6F * Math.min(1, live.power)) * clear(c, live.x, live.y, live.z, 1.1F);
            c.disc(feet, UP, 1 + 1.1F * live.power, GOLD, .2F * bright, 0);
            Vec3 behind = feet.subtract(live.dx * (1.5 + 5 * live.power), 0, live.dz * (1.5 + 5 * live.power));
            c.line(behind, feet, .3F, GOLD, 0, .22F * bright);
            return;
        }
        if (!minimal) wall(c, path, now, Kind.WATER, 0, .8F, 0, .34F, 80, false);
        for (int side = -1; side <= 1; side += 2) {
            wall(c, path, now, Kind.WATER, side, 1.1F, .16F, .42F, 0, !minimal);
            if (!minimal) wall(c, path, now, Kind.WATER, side, .26F, .9F, .26F, 40, false);
        }
        if (minimal) return;
        drops(c, path, now, Kind.WATER, detail ? 4 : 2);
        mist(c, path, now, detail ? 2 : 4);
    }

    /** One foot striking the water: a little crown flung up round it and a ring opening on the surface. */
    private static void footfall(Canvas c, Step s, float age, boolean minimal) {
        if (!c.soft() || age < 0 || age >= STEP_LIFE) return;
        Vec3 at = new Vec3(s.x, s.y, s.z);
        float f = age / STEP_LIFE, near = clear(c, s.x, s.y, s.z, .8F);
        float[] foam = c.lit(0, 1, 0, FOAM, new float[3]);
        c.ring(at, UP, .16F + sqrt(age) * (.16F + .12F * s.power), .05F + .008F * age, 0, TWO_PI, foam, .6F * (1 - f) * near);
        if (minimal) return;
        float top = .14F + (.05F + .05F * s.power) * age;
        ringWall(c, at, top * .6F, top, .19F + .16F * s.power, age, .8F, s.seed, 14);
    }

    private static final int ROWS = 5;
    // Scratch for wall(): the column before and this one.
    private static double[] lastX = new double[ROWS + 1], lastY = new double[ROWS + 1], lastZ = new double[ROWS + 1];
    private static double[] hereX = new double[ROWS + 1], hereY = new double[ROWS + 1], hereZ = new double[ROWS + 1];
    private static float[] lastA = new float[ROWS + 1], hereA = new float[ROWS + 1];

    /**
     * One wall of thrown water, {@code side} -1 to the flyer's left, 1 right, 0 the fan down the middle. Its foot runs
     * outward from the path and its lip is thrown {@code tall} times the height and curls over; each column is one
     * sample at its own age, so the wall climbs, hangs and falls as it trails back.
     */
    private static void wall(Canvas c, List<Sample> path, double now, Kind kind, int side, float tall, float wide, float weight, int salt, boolean jets) {
        float[][] colors = new float[ROWS + 1][];
        // A runner's sheets stand almost on each other, and the same teal foot added up to a solid cyan stripe.
        float white = path.getFirst().run ? .8F : .55F;
        for (int j = 0; j <= ROWS; j++) {
            float k = j / (float) ROWS;
            if (kind == Kind.LAVA) colors[j] = k < .5F ? mix(MOLTEN, HOT, k * 2) : mix(HOT, WHITE_HOT, k * 2 - 1);
            // Beaten water: a breath of teal at the foot, white from there up.
            else colors[j] = c.lit(.35F, .75F, .3F, mix(mix(TEAL, SHALLOW, .6F), FOAM, white + (1 - white) * smooth(0, .5F, k)), new float[3]);
        }
        float[] jet = kind == Kind.LAVA ? WHITE_HOT : c.lit(.3F, .85F, .3F, FOAM, new float[3]);
        boolean has = false;
        for (int n = 0; n < path.size(); n++) {
            Sample s = path.get(n);
            float age = (float) (now - s.time) - (side != 0 ? 0 : s.run ? .4F : 1.6F);
            float lift = lift(s.power, s.near) * sqrt(tall * thrown(s, side)) * (kind == Kind.LAVA ? .72F : 1);
            float life = 2 * lift / G, a = clamp(age, 0, life);
            float up = Math.max(0, lift * a - G * a * a / 2);
            float out = side == 0 ? 0 : (s.run ? .1F : .3F) + (.09F + .1F * s.power) * a * wide;
            float ragged = .6F + .7F * hash(s.id + salt, 3 + side), column = .45F + .55F * hash(s.id + salt, 7 + side);
            // Whole out of the water, tearing into drops as it falls. Thinner where the throw was weak.
            float body = weight * smooth(0, .35F, s.near * (.35F + s.power)) * smooth(-.3F, 1.2F, age) * (1 - smooth(life * .5F, life, age));
            body *= ends(n, path.size()) * (c.glow() ? .2F : 1);
            // Heels kick the water back as well as up, so a runner's tail curves away behind them.
            float kick = s.run ? (.03F + .07F * s.power) * a : 0;
            for (int j = 0; j <= ROWS; j++) {
                float k = j / (float) ROWS;
                float spread = side * (out * (.55F + .45F * k) + k * k * up * .38F * wide);
                // Right of the path is (-dz, dx).
                hereX[j] = s.x - s.dz * spread - s.dx * kick * k;
                hereY[j] = s.y + up * k * lerp(k, 1, ragged);
                hereZ[j] = s.z + s.dx * spread - s.dz * kick * k;
                float streak = column * (.5F + .5F * hash(s.id * 7 + j + salt, 11 + side));
                hereA[j] = body * lerp(k, .9F, streak) * (j == ROWS ? 0 : j == ROWS - 1 ? .5F : 1) * clear(c, hereX[j], hereY[j], hereZ[j], room);
            }
            if (has) for (int j = 0; j < ROWS; j++) {
                if (lastA[j] + lastA[j + 1] + hereA[j] + hereA[j + 1] < .008F) continue;
                float[] low = colors[j], high = colors[j + 1];
                c.v(lastX[j], lastY[j], lastZ[j], low, lastA[j]);
                c.v(hereX[j], hereY[j], hereZ[j], low, hereA[j]);
                c.v(hereX[j + 1], hereY[j + 1], hereZ[j + 1], high, hereA[j + 1]);
                c.v(lastX[j], lastY[j], lastZ[j], low, lastA[j]);
                c.v(hereX[j + 1], hereY[j + 1], hereZ[j + 1], high, hereA[j + 1]);
                c.v(lastX[j + 1], lastY[j + 1], lastZ[j + 1], high, lastA[j + 1]);
            }
            has = true;
            // Jets torn up through the sheet, which break its face into streaks as real spray is.
            float r = hash(s.id + salt, 50 + side);
            if (jets && r > .35F && body > .03F && c.soft()) {
                int top = r < .7F ? ROWS - 1 : ROWS, middle = 2;
                // Thrown forward with the flyer, so each leans along the path rather than standing straight.
                double drag = up * .22 * s.power;
                float broad = (.05F + .13F * r) * Math.min(1, .3F + up * .3F), near = clear(c, hereX[middle], hereY[middle], hereZ[middle], room * 1.27F);
                c.ribbon(new Vec3[] {new Vec3(hereX[0], hereY[0], hereZ[0]),
                                new Vec3(hereX[middle] + s.dx * drag * .3, hereY[middle], hereZ[middle] + s.dz * drag * .3),
                                new Vec3(hereX[top] + s.dx * drag, hereY[top], hereZ[top] + s.dz * drag)},
                        new float[] {broad, broad * .8F, broad * .25F}, jet, new float[] {body * .3F * near, body * near, 0});
            }
            double[] swap = lastX; lastX = hereX; hereX = swap;
            swap = lastY; lastY = hereY; hereY = swap;
            swap = lastZ; lastZ = hereZ; hereZ = swap;
            float[] alphas = lastA; lastA = hereA; hereA = alphas;
        }
    }

    /** A turn piles the water up on its outside: how much of the height this side is thrown. */
    private static float thrown(Sample s, int side) {
        return side == 0 ? 1 - Math.abs(s.turn) * .4F : clamp(1 - side * s.turn * .75F, .4F, 1.6F);
    }

    /** What is left lying on the surface: a V of foam opening from the path and churned water down its middle. */
    private static void foam(Canvas c, List<Sample> path, double now, Kind kind) {
        if (kind == Kind.WATER ? !c.soft() : !c.glow()) return;
        float[] white = kind == Kind.LAVA ? HOT : c.lit(0, 1, 0, FOAM, new float[3]);
        float[] pale = kind == Kind.LAVA ? MOLTEN : c.lit(0, 1, 0, SHALLOW, new float[3]);
        float life = kind == Kind.LAVA ? 26 : LIFE;
        for (int lane = -1; lane <= 1; lane++) {
            float[] col = lane == 0 ? pale : white;
            Sample was = null;
            float wasIn = 0, wasOut = 0, wasA = 0;
            for (int n = 0; n < path.size(); n++) {
                Sample s = path.get(n);
                float age = (float) (now - s.time), f = clamp(age / life, 0, 1);
                float strong = smooth(0, .5F, s.near * (.4F + s.power)), rough = hash(s.id, 21 + lane);
                // A runner's feet open a much narrower V than a flyer's bow of air.
                float middle = lane == 0 ? 0 : (.28F + (.045F + .05F * s.power) * Math.min(age, 22) + age * .012F) * (s.run ? .55F : 1);
                float half = lane == 0 ? .22F + .02F * age * (.5F + s.power) : .1F + .02F * age * (.4F + rough);
                float in = lane * middle - half, out = lane * middle + half;
                float alpha = strong * (lane == 0 ? .42F : .62F) * (.35F + .65F * rough) * smooth(-.2F, 1.5F, age) * (float) Math.pow(1 - f, 1.4)
                        * ends(n, path.size()) * clear(c, s.x, s.y, s.z, .9F);
                if (was != null && alpha + wasA > .006F) {
                    // Solid along the lane's middle and thinning to nothing at both edges.
                    strip(c, was, wasIn, (wasIn + wasOut) / 2, wasA, s, in, (in + out) / 2, alpha, col, true);
                    strip(c, was, (wasIn + wasOut) / 2, wasOut, wasA, s, (in + out) / 2, out, alpha, col, false);
                }
                was = s; wasIn = in; wasOut = out; wasA = alpha;
            }
        }
    }

    /** Half a lane's width between two samples, from {@code a} to {@code b} blocks right of the path at each. */
    private static void strip(Canvas c, Sample p, float pa, float pb, float pAlpha, Sample q, float qa, float qb, float qAlpha, float[] col, boolean rising) {
        double x0 = p.x - p.dz * pa, z0 = p.z + p.dx * pa, x1 = p.x - p.dz * pb, z1 = p.z + p.dx * pb;
        double x2 = q.x - q.dz * qb, z2 = q.z + q.dx * qb, x3 = q.x - q.dz * qa, z3 = q.z + q.dx * qa;
        float a0 = rising ? 0 : pAlpha, a1 = rising ? pAlpha : 0, a2 = rising ? qAlpha : 0, a3 = rising ? 0 : qAlpha;
        c.v(x0, p.y, z0, col, a0); c.v(x1, p.y, z1, col, a1); c.v(x2, q.y, z2, col, a2);
        c.v(x0, p.y, z0, col, a0); c.v(x2, q.y, z2, col, a2); c.v(x3, q.y, z3, col, a3);
    }

    /** Drops flung off the lips: each a short streak along its own flight, higher and wider than the wall that threw it. */
    private static void drops(Canvas c, List<Sample> path, double now, Kind kind, int each) {
        float[] col = kind == Kind.LAVA ? WHITE_HOT : c.lit(.2F, .9F, .2F, FOAM, new float[3]);
        for (Sample s : path) {
            float age = (float) (now - s.time);
            for (int i = 0; i < each; i++) {
                int side = hash(s.id, 60 + i) < .5F ? -1 : 1;
                float lift = lift(s.power, s.near) * (.75F + .5F * hash(s.id, 70 + i)) * (kind == Kind.LAVA ? .75F : 1) * sqrt(thrown(s, side));
                float life = 2 * lift / G;
                if (age >= life || lift < .12F) continue;
                float push = (.05F + (.08F + .11F * s.power) * hash(s.id, 80 + i)) * side, drag = .18F * s.power * hash(s.id, 90 + i);
                double y = s.y + lift * age - G * age * age / 2, across = side * .3 + push * age;
                double x = s.x - s.dz * across + s.dx * drag * age, z = s.z + s.dx * across + s.dz * drag * age;
                float vy = lift - G * age, back = 1.1F;
                float alpha = .85F * Math.min(1, .3F + s.power) * (1 - smooth(life * .55F, life, age)) * clear(c, x, y, z, 1);
                c.line(new Vec3(x - (-s.dz * push + s.dx * drag) * back, y - vy * back, z - (s.dx * push + s.dz * drag) * back),
                        new Vec3(x, y, z), .018F + .022F * hash(s.id, 95 + i), col, alpha * .15F, alpha);
            }
        }
    }

    /** Fine mist left hanging over the path once the walls have fallen, spreading and thinning as it drifts. */
    private static void mist(Canvas c, List<Sample> path, double now, int every) {
        float[] col = c.lit(.1F, .9F, .1F, FOAM, new float[3]);
        for (Sample s : path) {
            if (s.id % every != 0) continue;
            float age = (float) (now - s.time), life = 26 + 14 * s.power, f = age / life;
            if (age < 2 || f >= 1) continue;
            float tall = height(lift(s.power, s.near)), size = (.5F + .5F * tall) * (.45F + .75F * f);
            double off = (hash(s.id, 31) - .5) * (1 + tall * .8) * (.4 + f);
            double x = s.x - s.dz * off, z = s.z + s.dx * off, y = s.y + size * .7 + tall * (.15 + .35 * hash(s.id, 33)) * smooth(0, 9, age);
            // A billow of the mod's smoke here photographed as a grey stone: thin mist has no faces to light.
            float alpha = .2F * smooth(2, 7, age) * (1 - f) * smooth(.12F, .5F, s.near * s.power) * clear(c, x, y, z, 2.6F + size);
            c.glow(new Vec3(x, y, z), size, col, alpha);
        }
    }

    /** Sand or snow blown off the ground in billows either side of the path, in the ground's own colour. */
    private static void dust(Canvas c, List<Sample> path, double now, boolean minimal, boolean detail) {
        if (!c.soft()) return;
        int puffs = minimal ? 1 : detail ? 4 : 2;
        float[] bright = new float[3], dark = new float[3];
        for (Sample s : path) {
            float age = (float) (now - s.time), life = 20 + 22 * s.power, f = age / life;
            if (age < .3F || f >= 1) continue;
            float strong = s.near * smooth(.15F, .8F, s.power), rise = 1 - (1 - f) * (1 - f);
            // Paler than the ground it came off, over a browner foot, or it vanishes against it.
            c.lit(0, 1, 0, mix(s.color, FOAM, .5F), bright);
            c.lit(0, 1, 0, new float[] {s.color[0] * .72F, s.color[1] * .7F, s.color[2] * .66F}, dark);
            for (int i = 0; i < puffs; i++) {
                int seed = s.id * 5 + i;
                int side = seed % 2 == 0 ? -1 : 1;
                float high = hash(seed, 43), size = (.4F + 1.3F * strong * (.4F + s.power)) * (.3F + .9F * rise) * (.6F + .6F * hash(seed, 47));
                double off = side * (.2 + (.8 + 1.5 * s.power) * rise * hash(seed, 41)), along = (hash(seed, 49) - .5) * 1.6;
                double x = s.x - s.dz * off + s.dx * along, z = s.z + s.dx * off + s.dz * along;
                double y = s.y + size * .55 + strong * (.8 + 2.6 * s.power) * rise * high;
                float alpha = .55F * strong * smooth(.3F, 2, age) * (float) Math.pow(1 - f, 1.3) * clear(c, x, y, z, 1.8F + size);
                c.glow(new Vec3(x, y, z), size, high < .4F ? dark : bright, alpha);
            }
            // Grains flung up out of it.
            if (minimal) continue;
            float lift = lift(s.power, s.near) * (.5F + .5F * hash(s.id, 53)), fall = 2 * lift / G;
            if (age >= fall) continue;
            float push = (hash(s.id, 55) - .5F) * .3F;
            double y = s.y + lift * age - G * age * age / 2, across = push * age;
            Vec3 grain = new Vec3(s.x - s.dz * across, y, s.z + s.dx * across);
            c.line(grain.subtract(-s.dz * push, lift - G * age, s.dx * push), grain, .02F, bright, 0,
                    .8F * strong * (1 - age / fall) * clear(c, grain.x, grain.y, grain.z, 1));
        }
    }

    /** A hover's downwash: rings pressed out across the water from under the flyer, a little spray jumping off the inner one. */
    private static void press(Canvas c, Vec3 at, float hold, float time, int seed, boolean minimal) {
        if (!c.soft()) return;
        float[] foam = c.lit(0, 1, 0, FOAM, new float[3]);
        Vec3 surface = at.add(0, .05, 0);
        int rings = minimal ? 2 : 4;
        for (int i = 0; i < rings; i++) {
            float p = (time * .045F + i / (float) rings) % 1, r = .55F + 3.1F * p * (.6F + .4F * hold);
            float alpha = hold * sin(p * PI) * (1 - p * .5F);
            c.ring(surface, UP, r, .05F + .13F * p, 0, TWO_PI, foam, alpha * .5F);
            c.ring(surface, UP, Math.max(.1F, r - .16F), .1F + .1F * p, 0, TWO_PI, SHALLOW, alpha * .22F);
        }
        c.disc(surface, UP, .75F, SHALLOW, .16F * hold, 0);
        if (minimal) return;
        for (int i = 0; i < 14; i++) {
            float turn = time * .09F + hash(seed, i), p = turn % 1;
            int again = (int) turn;
            float angle = hash(seed + again * 13, i + 20) * TWO_PI, lift = .13F + .1F * hash(seed + again, i + 40), age = p * 11;
            float r = .5F + age * .1F, y = lift * age - .02F * age * age;
            if (y < 0) continue;
            Vec3 drop = surface.add(cos(angle) * r, y, sin(angle) * r), step = new Vec3(cos(angle) * .1, lift - .04 * age, sin(angle) * .1);
            c.line(drop.subtract(step), drop, .018F, foam, 0, .6F * hold * (1 - p));
        }
    }

    /** Someone went in: a crown thrown up and out, a column rebounding from its middle, drops, mist and rings of foam. */
    private static void crown(Canvas c, Vec3 at, float size, float age, int seed, boolean minimal, boolean detail) {
        if (!c.soft() || age < 0) return;
        float lift = sqrt(2 * G * size * .95F);
        float open = (.05F + .035F * size) * age, inner = (.03F + .02F * size) * age;
        ringWall(c, at, .25F + size * .1F + open * .45F, .25F + size * .1F + open, lift, age, 1, seed, minimal ? 16 : 30);
        if (!minimal) ringWall(c, at, .12F + size * .06F + inner * .45F, .12F + size * .06F + inner, lift * .8F, age, .8F, seed + 9, 22);
        // The rebound: the water closing over jumps back up in one column.
        float t = age - 5, jet = lift * 1.12F, high = jet * t - G * t * t / 2;
        float[] foam = c.lit(.2F, .9F, .2F, FOAM, new float[3]), pale = c.lit(.2F, .8F, .2F, SHALLOW, new float[3]);
        if (t > 0 && high > 0) {
            float fade = smooth(0, 2, t) * (1 - smooth(jet / G, 2 * jet / G, t)), wide = .09F + .07F * size;
            Vec3[] column = {at, at.add(0, high * .4, 0), at.add(0, high * .8, 0), at.add(0, high, 0)};
            c.ribbon(column, new float[] {wide * 1.7F, wide, wide * .8F, wide * .2F}, pale, new float[] {.4F * fade, .6F * fade, .6F * fade, .1F * fade});
            c.ribbon(column, new float[] {wide * .9F, wide * .5F, wide * .45F, wide * .15F}, foam, new float[] {.5F * fade, .8F * fade, .85F * fade, .3F * fade});
        }
        int drops = minimal ? 6 : detail ? 40 : 22;
        for (int i = 0; i < drops; i++) {
            float v = lift * (.7F + .65F * hash(seed, i)), end = 2 * v / G, out = (.05F + .06F * size) * (.3F + hash(seed, i + 100)), angle = hash(seed, i + 200) * TWO_PI;
            if (age >= end) continue;
            Vec3 drop = at.add(cos(angle) * (.3 + out * age), v * age - G * age * age / 2, sin(angle) * (.3 + out * age));
            Vec3 step = new Vec3(cos(angle) * out, v - G * age, sin(angle) * out);
            float alpha = .9F * (1 - smooth(end * .6F, end, age)) * clear(c, drop.x, drop.y, drop.z, 1);
            c.line(drop.subtract(step), drop, .02F + .025F * hash(seed, i + 300), foam, alpha * .15F, alpha);
        }
        float f = clamp(age / 42, 0, 1);
        for (int i = 0; i < (minimal ? 1 : 3); i++) {
            float ta = age - i * 4;
            if (ta <= 0) continue;
            float r = .3F + size * .16F + sqrt(ta) * (.35F + .2F * size) * (1 - i * .2F);
            c.ring(at, UP, r, .07F + .012F * ta, 0, TWO_PI, foam, .6F * (1 - f) * (1 - i * .25F) * smooth(0, 3, ta));
        }
        c.disc(at, UP, .4F + size * .45F * smooth(0, 10, age), foam, .5F * (1 - f), 0);
        if (minimal) return;
        for (int i = 0; i < 10; i++) {
            float angle = (i + hash(seed, i + 400)) * TWO_PI / 10, r = size * .3F * (.4F + smooth(0, 14, age)), s = size * (.25F + .4F * smooth(0, 24, age));
            Vec3 puff = at.add(cos(angle) * r, size * (.15 + .35 * hash(seed, i + 410)) * smooth(0, 10, age) + s * .7, sin(angle) * r);
            c.glow(puff, s, foam, .2F * Math.min(1, .3F + size * .18F) * smooth(0, 4, age) * (1 - f) * clear(c, puff.x, puff.y, puff.z, 1.6F + s));
        }
    }

    /** A wall of water standing in a ring round {@code at}, from {@code foot} blocks out at the surface to {@code top} at its lip. */
    private static void ringWall(Canvas c, Vec3 at, float foot, float top, float lift, float age, float weight, int seed, int around) {
        ringWall(c, at, foot, top, lift, age, weight, seed, around, 0, TWO_PI);
    }

    /** The same over only part of the way round, {@code sweep} from the angle {@code start} (0 along +X, to +Z), falling away at both ends. */
    private static void ringWall(Canvas c, Vec3 at, float foot, float top, float lift, float age, float weight, int seed, int around,
                                 float start, float sweep) {
        boolean whole = sweep >= TWO_PI;
        int spans = whole ? around : around - 1;
        float life = 2 * lift / G;
        if (age < 0 || age >= life) return;
        float up = lift * age - G * age * age / 2, body = .68F * weight * smooth(-.4F, 1, age) * (1 - smooth(life * .5F, life, age));
        float[] base = c.lit(.3F, .8F, .3F, mix(mix(TEAL, SHALLOW, .6F), FOAM, .5F), new float[3]), lip = c.lit(.3F, .8F, .3F, FOAM, new float[3]);
        int rows = 4;
        Vec3[] below = new Vec3[around], here = new Vec3[around];
        float[] belowA = new float[around], hereA = new float[around];
        float[] belowC = base;
        for (int j = 0; j <= rows; j++) {
            float k = j / (float) rows, r = lerp(k, foot, top) + k * k * up * .3F;
            float[] col = mix(base, lip, smooth(0, .8F, k));
            for (int i = 0; i < around; i++) {
                float angle = start + i * sweep / spans, end = whole ? 1 : sqrt(Math.max(0, sin(i * PI / spans)));
                float ragged = ragged(seed, i, around) * end;
                here[i] = at.add(cos(angle) * r, up * k * lerp(k, 1, ragged), sin(angle) * r);
                hereA[i] = j == rows ? 0 : body * end * (j == rows - 1 ? .6F : 1) * (j == 0 ? .9F : .45F + .55F * hash(seed + j, i)) * clear(c, here[i].x, here[i].y, here[i].z, 1.1F);
            }
            if (j > 0) for (int i = 0; i < spans; i++) {
                int n = (i + 1) % around;
                c.v(below[i].x, below[i].y, below[i].z, belowC, belowA[i]);
                c.v(below[n].x, below[n].y, below[n].z, belowC, belowA[n]);
                c.v(here[n].x, here[n].y, here[n].z, col, hereA[n]);
                c.v(below[i].x, below[i].y, below[i].z, belowC, belowA[i]);
                c.v(here[n].x, here[n].y, here[n].z, col, hereA[n]);
                c.v(here[i].x, here[i].y, here[i].z, col, hereA[i]);
            }
            Vec3[] swap = below; below = here; here = swap;
            float[] alphas = belowA; belowA = hereA; hereA = alphas;
            belowC = col;
        }
        // Tongues of foam up it, as up the wake's walls: a smooth ring reads as glass.
        for (int i = 0; i < spans; i++) {
            float strong = hash(seed + 31, i);
            if (strong < .55F) continue;
            float along = i + hash(seed + 32, i), edge = whole ? 1 : sqrt(Math.max(0, sin(along * PI / spans)));
            float angle = start + along * sweep / spans, tall = up * ragged(seed, i, around) * (.7F + .4F * strong) * edge;
            float half = lerp(.5F, foot, top) + up * .075F, end = top + up * .3F, broad = (.05F + .1F * strong) * Math.min(1, .3F + up * .3F);
            Vec3 middle = at.add(cos(angle) * half, tall * .5F, sin(angle) * half);
            float alpha = body * edge * clear(c, middle.x, middle.y, middle.z, 1.4F);
            c.ribbon(new Vec3[] {at.add(cos(angle) * foot, 0, sin(angle) * foot), middle, at.add(cos(angle) * end, tall, sin(angle) * end)},
                    new float[] {broad, broad * .8F, broad * .25F}, lip, new float[] {alpha * .3F, alpha, 0});
        }
    }

    /** How high the lip stands at one point of a ring: uneven, but rolling, since a new height at every point is a row of shards. */
    private static float ragged(int seed, int i, int around) {
        return .7F + .5F * (hash(seed, (i + around - 1) % around) + 2 * hash(seed, i) + hash(seed, (i + 1) % around)) / 4;
    }

    /**
     * A pressure front (the sound barrier breaking, a Skyburst's release) reaching water below it: a low ring of spray
     * racing out from under it, lower the higher it broke.
     */
    static void front(Canvas c, Vec3 from, float reach, float t, int seed) {
        if (!c.soft() || c.level == null) return;
        Surface under = under(c.level, from.x, from.y, from.z, 9);
        if (under == null || under.kind != Kind.WATER) return;
        float above = (float) (from.y - under.y), near = 1 - smooth(1.5F, 9, above);
        // The front has to come down to the water first.
        float age = t - above * .3F;
        if (near < .03F || age < 0) return;
        Vec3 at = new Vec3(from.x, under.y + .05, from.z);
        boolean minimal = minimal();
        float open = 1 - (float) Math.pow(1 - clamp(age / 16, 0, 1), 3), f = smooth(6, 24, age);
        // The whole wall runs outward, foot and all: with only its lip moving it lay down flat like a dish.
        float r = 1 + reach * open;
        ringWall(c, at, r * .9F, r, (.26F + .035F * reach) * sqrt(near), age, .85F, seed, minimal ? 24 : 96);
        float[] foam = c.lit(0, 1, 0, FOAM, new float[3]);
        for (int i = 0; i < (minimal ? 1 : 2); i++)
            c.ring(at, UP, (1 + reach * open) * (1 - i * .28F), .16F + .2F * open, 0, TWO_PI, foam, near * .6F * (1 - f) * (1 - i * .4F));
    }

    /** Whether a point stands on water, or just over it. */
    static boolean wet(ClientLevel level, Vec3 at) {
        Surface under = level == null ? null : under(level, at.x, at.y, at.z, 1);
        return under != null && under.kind == Kind.WATER;
    }

    /**
     * A runner stopping dead on the water: what was going with them goes on without them. A wave heaved up across the way
     * they ran rolls on ahead and falls, with spray blown off it (drawn by the stop's gust, instead of its dust and skid
     * marks).
     */
    static void plough(Canvas c, Vec3 from, Vec3 dir, float strength, float t, int seed) {
        Surface under = !c.soft() || c.level == null ? null : under(c.level, from.x, from.y, from.z, 1);
        if (under == null || under.kind != Kind.WATER || t < 0) return;
        boolean minimal = minimal();
        Vec3 at = new Vec3(from.x, under.y + .05, from.z);
        float ahead = (float) Math.atan2(dir.z, dir.x), go = .5F + (2 + 3.4F * strength) * (1 - (float) Math.exp(-t / 6)), wide = 1.15F;
        ringWall(c, at, go * .82F, go, .26F + .26F * strength, t, .9F, seed, minimal ? 12 : 40, ahead - wide, 2 * wide);
        if (!minimal) ringWall(c, at, go * .5F, go * .62F, .2F + .2F * strength, t - 1.5F, .7F, seed + 7, 26, ahead - wide * .8F, 1.6F * wide);
        float[] foam = c.lit(.1F, .9F, .1F, FOAM, new float[3]);
        float f = clamp(t / 26, 0, 1);
        // The line it leaves on the water, thinning to nothing at both ends (a ring's arc stops square).
        int points = 21;
        Vec3[] line = new Vec3[points];
        float[] width = new float[points], alpha = new float[points];
        for (int i = 0; i < points; i++) {
            float angle = ahead + (i / (points - 1F) - .5F) * 2 * wide, along = sin(i * PI / (points - 1));
            line[i] = at.add(cos(angle) * go, 0, sin(angle) * go);
            width[i] = (.12F + .02F * t) * (.4F + .6F * along);
            alpha[i] = .6F * (1 - f) * along;
        }
        c.ribbon(line, width, foam, alpha);
        if (minimal) return;
        for (int i = 0; i < 26; i++) {
            float v = (.3F + .3F * strength) * (.6F + .7F * hash(seed, i)), end = 2 * v / G, angle = ahead + (hash(seed, i + 100) - .5F) * 2 * wide;
            if (t >= end) continue;
            float out = (.16F + .3F * strength) * (.5F + .6F * hash(seed, i + 200)), away = .4F + out * t;
            Vec3 drop = at.add(cos(angle) * away, v * t - G * t * t / 2, sin(angle) * away), step = new Vec3(cos(angle) * out, v - G * t, sin(angle) * out);
            float shown = .9F * (1 - smooth(end * .6F, end, t)) * clear(c, drop.x, drop.y, drop.z, 1);
            c.line(drop.subtract(step), drop, .02F + .022F * hash(seed, i + 300), foam, shown * .15F, shown);
        }
        for (int i = 0; i < 9; i++) {
            float angle = ahead + ((i + hash(seed, i + 400)) / 9 - .5F) * 2 * wide, size = (.4F + .5F * strength) * (.5F + .05F * t);
            Vec3 puff = at.add(cos(angle) * go * .8, size * .7 + .5 * strength * smooth(0, 8, t), sin(angle) * go * .8);
            c.glow(puff, size, foam, .2F * smooth(0, 3, t) * (1 - f) * clear(c, puff.x, puff.y, puff.z, 1.6F + size));
        }
    }

    /** In your own first person the wake is all behind you: a few drops streak past under the view to say it is there. */
    private static void spindrift(Canvas c, int id, Sample live, float time) {
        Minecraft mc = Minecraft.getInstance();
        if (!c.soft() || mc.player == null || mc.player.getId() != id || !mc.options.getCameraType().isFirstPerson()) return;
        float strong = smooth(.3F, .9F, live.power * live.near);
        if (strong < .02F) return;
        float[] foam = c.lit(.2F, .9F, .2F, FOAM, new float[3]);
        Vec3 dir = new Vec3(live.dx, 0, live.dz), right = new Vec3(-live.dz, 0, live.dx);
        for (int i = 0; i < 18; i++) {
            float turn = time * (.07F + .05F * hash(id, i)) + hash(id, i + 20), p = turn % 1;
            int again = (int) turn;
            float side = hash(id + again, i + 40) * 2 - 1;
            Vec3 at = c.camera().add(dir.scale(lerp(p, 8, -2))).add(right.scale(Math.signum(side) * (.9 + 2.2 * Math.abs(side))))
                    .add(0, -1.5 + 1.1 * hash(id + again, i + 60) + .5 * p, 0);
            c.line(at, at.add(dir.scale(.25 + .3 * live.power)).add(0, -.03, 0), .012F, foam, 0, .55F * strong * sin(p * PI));
        }
    }

    private static double sq(double v) { return v * v; }
}
