package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.flight.FlightVisualGeometry;
import com.jayptucker.heroesevolved.network.ClientFlightVisualState;
import com.jayptucker.heroesevolved.render.FlightPoseRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/**
 * A flyer's contrails: one unbroken ribbon of condensation off each boot, thin where it leaves the boot, swelling, then
 * spreading and thinning away over {@link #LIFE} ticks while billows of cloud lift off its older half.
 *
 * <p>The trail used to be a separate particle streak laid down each client tick between that tick's two boot positions
 * (December 2026, the user: "the contrail breaks apart as you're flying"). Each streak tapered on its own, so the joins
 * showed, and the newest ended where the boots were at the last tick while the body was drawn up to a tick further on,
 * a gap of four blocks at the top speed. Now the boots are sampled where they are <em>drawn</em>, every frame, from the
 * same body frame the renderer uses ({@link FlightPoseRenderer#frame}), and a sample is kept every half tick or block
 * and a quarter of travel. The ribbon runs from the boots as drawn this frame back through those samples, smoothed
 * between them (Catmull-Rom), so it is joined to the body at every speed and frame rate and never resets when the speed
 * changes. Drawn in the soft pass (vapour over a faint shadow, so it reads against a bright sky) with a hot core in glow
 * near the boots.
 */
public final class FlightContrails {
    /** Ticks a stretch of contrail lasts. */
    static final float LIFE = 34;
    /** A sample is kept once the boots have moved this far, or this many ticks have passed, since the last. */
    private static final double SPACING = 1.25, INTERVAL = .5;
    /** Farther than this between frames is a teleport: the strand is cut there. */
    private static final double CUT = 48;
    private static final int MOST = 160;

    private static final float[] SHADOW = Canvas.rgb(0x535A5A);
    private static final float[] VAPOR = Canvas.rgb(0xD2D4CE);
    private static final float[] CORE = Canvas.rgb(0xF6F4EC);
    private static final float[] CONDENSATION = Canvas.rgb(0xDCDDD5);

    /** Where both boots were drawn, when, how fast the flyer went, and whether the strand breaks behind this point. */
    private record Point(Vec3 left, Vec3 right, double time, int id, float speed, float swift, boolean cut) {}
    /** The ribbons come in pairs: the boots, then (Level 10) the hands, then (Level 20) the shoulders. How high, and how far out. */
    private static final double[][] PAIRS = {{.05, .18}, {.8, .42}, {1.42, .3}};

    private static final class Trail {
        final ArrayDeque<Point> points = new ArrayDeque<>();
        int next;
        boolean flying;
        Vec3 left, right;
        float speed, swift;
        /** Which pair these are. */
        int pair;
    }

    private static final Map<Integer, Trail> TRAILS = new HashMap<>();
    private static ClientLevel world;
    private static double sampled = Double.NaN;

    private FlightContrails() {}

    /** Whether any contrail is still drawn (a flyer who has landed leaves theirs to fade). */
    static boolean visible() { return !TRAILS.isEmpty(); }

    public static void clear() { TRAILS.clear(); world = null; sampled = Double.NaN; }

    private static float swift(int id) { return Mth.clamp(ClientFlightVisualState.momentum(id) / (float) com.jayptucker.heroesevolved.flight.FlightGeometry.FULL, 0, 1); }
    /** How many pairs somebody's Level gives them, read back out of how much height they can hold. */
    private static int pairs(int id) {
        var held = com.jayptucker.heroesevolved.client.ClientReserves.get(id, "flight");
        if (held == null) return 1;
        int level = Math.round((held.capacity / (float) com.jayptucker.heroesevolved.flight.FlightGeometry.PER - 4) * 2);
        return com.jayptucker.heroesevolved.flight.FlightGeometry.ribbons(level) / 2;
    }

    private static boolean flying(Player player) {
        int id = player.getId();
        return player.isAlive() && !player.onGround() && !ClientFlightVisualState.isPyroFlight(id) && !ClientFlightVisualState.isSunflight(id)
                && (ClientFlightVisualState.isFlightActive(id) || ClientFlightVisualState.isCycloneActive(id));
    }

    /** Once a frame: where each flyer's boots are drawn now, kept as a sample when they have moved on far enough. */
    static void sample(Canvas c) {
        double now = c.now();
        if (now == sampled) return;
        sampled = now;
        if (world != c.level) { TRAILS.clear(); world = c.level; }
        for (Player player : c.level.players()) {
            int id = player.getId(), pairs = pairs(id);
            for (int pair = 0; pair < PAIRS.length; pair++) {
            Trail trail = TRAILS.get(id * 4 + pair);
            Vec3 at = player.getPosition(c.partial);
            float speed = (float) FlightVisualGeometry.travel(player).length();
            if (pair >= pairs || !flying(player) || speed < .3F || at.distanceToSqr(c.camera()) > 192 * 192) {
                if (trail != null) trail.flying = false;
                continue;
            }
            if (trail == null) { TRAILS.put(id * 4 + pair, trail = new Trail()); trail.pair = pair; }
            float swift = swift(id);
            boolean cyclone = ClientFlightVisualState.isCycloneActive(id);
            // Yaw supplies a steady sideways axis even in a vertical climb; the body frame tips it with the pitch and bank.
            double yaw = Math.toRadians(FlightVisualGeometry.yaw(player, cyclone, c.partial));
            Vec3 side = new Vec3(Math.cos(yaw), 0, Math.sin(yaw));
            Vec3 left = new Vec3(0, PAIRS[pair][0], 0).subtract(side.scale(PAIRS[pair][1])), right = new Vec3(0, PAIRS[pair][0], 0).add(side.scale(PAIRS[pair][1]));
            var frame = FlightPoseRenderer.frame(player, c.partial);
            if (frame != null) {
                left = frame.carryPosition(left, frame.yaw());
                right = frame.carryPosition(right, frame.yaw());
            }
            left = at.add(left);
            right = at.add(right);
            Point last = trail.points.peekFirst();
            boolean cut = last == null || !trail.flying || last.left.distanceToSqr(left) > CUT * CUT;
            if (cut || now - last.time >= INTERVAL || last.left.distanceToSqr(left) >= SPACING * SPACING)
                trail.points.addFirst(new Point(left, right, now, trail.next++, speed, swift, cut));
            trail.flying = true;
            trail.left = left;
            trail.right = right;
            trail.speed = speed;
            trail.swift = swift;
            while (trail.points.size() > MOST) trail.points.removeLast();
            }
        }
        for (Iterator<Map.Entry<Integer, Trail>> it = TRAILS.entrySet().iterator(); it.hasNext(); ) {
            Trail trail = it.next().getValue();
            while (!trail.points.isEmpty() && now - trail.points.peekLast().time > LIFE) trail.points.removeLast();
            if (trail.points.isEmpty() && !trail.flying) it.remove();
        }
    }

    /** One stretch of trail, newest first: positions on each side, age and speed. */
    private record Node(Vec3 left, Vec3 right, float age, float speed, float swift, int id) {}

    /** The strand being gathered: one at a time, reused (it was a fresh list per trail and per cut, every pass). */
    private static final List<Node> STRAND = new ArrayList<>();

    static void draw(Canvas c) {
        if (c.solid() || TRAILS.isEmpty()) return;
        ParticleStatus setting = Minecraft.getInstance().options.particles().get();
        boolean minimal = setting == ParticleStatus.MINIMAL, detail = setting == ParticleStatus.ALL;
        double now = c.now();
        List<Node> strand = STRAND;
        for (Trail trail : TRAILS.values()) {
            strand.clear();
            if (trail.flying) strand.add(new Node(trail.left, trail.right, 0, trail.speed, trail.swift, -1));
            for (Point p : trail.points) {
                strand.add(new Node(p.left, p.right, (float) (now - p.time), p.speed, p.swift, p.id));
                if (p.cut) {
                    strand(c, strand, minimal || trail.pair > 0, detail, trail.pair);
                    strand.clear();
                }
            }
            strand(c, strand, minimal || trail.pair > 0, detail, trail.pair);
        }
        strand.clear();
    }

    // Scratch for strand(): one strand at a time on the render thread. These were lists of fresh vectors and boxed floats
    // and new arrays per side, built in two passes every frame (December 2026 performance audit).
    private static double[] leftX = new double[0], leftY = leftX, leftZ = leftX, rightX = leftX, rightY = leftX, rightZ = leftX;
    private static float[] ageAt = new float[0], speedAt = ageAt, widthAt = ageAt, alphaAt = ageAt, alongAt = ageAt,
            bandWidth = ageAt, bandAlpha = ageAt;

    /** Room for {@code n} points in every scratch array. */
    private static void fit(int n) {
        if (leftX.length >= n) return;
        int size = Math.max(n, leftX.length * 2);
        leftX = new double[size]; leftY = new double[size]; leftZ = new double[size];
        rightX = new double[size]; rightY = new double[size]; rightZ = new double[size];
        ageAt = new float[size]; speedAt = new float[size]; widthAt = new float[size]; alphaAt = new float[size];
        alongAt = new float[size]; bandWidth = new float[size]; bandAlpha = new float[size];
    }

    /** {@code Vec3.distanceTo} from point {@code i} to point {@code j} (the same sums in the same order). */
    private static double distance(double[] x, double[] y, double[] z, int i, int j) {
        double dx = x[j] - x[i], dy = y[j] - y[i], dz = z[j] - z[i];
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }

    private static void strand(Canvas c, List<Node> nodes, boolean minimal, boolean detail, int pair) {
        if (nodes.size() < 2) return;
        // Slate when it's slow and gold when it's fast: what they've got, for everybody to read. It's the newest of it that says so.
        float swift = nodes.get(Math.min(nodes.size() - 1, 2)).swift, thin = pair == 0 ? 1 : .55F, wet = c.level.isRaining() ? 1.35F : 1;
        float[] tint = Canvas.mix(VAPOR, WindArt.pace(swift), pair == 0 ? .72F : .85F), core = Canvas.mix(CORE, WindArt.SUN, .75F * swift);
        // At most six points between each pair of samples, and the last.
        fit((nodes.size() - 1) * 6 + 1);
        double[] lx = leftX, ly = leftY, lz = leftZ, rx = rightX, ry = rightY, rz = rightZ;
        float[] ages = ageAt, speeds = speedAt;
        int n = 0;
        // Smooth between the samples: at the top speed they can be a few blocks apart in a turn.
        for (int i = 0; i + 1 < nodes.size(); i++) {
            Node a = nodes.get(Math.max(0, i - 1)), b = nodes.get(i), d = nodes.get(i + 1), e = nodes.get(Math.min(nodes.size() - 1, i + 2));
            int steps = Mth.clamp((int) Math.ceil(b.left.distanceTo(d.left) / 1.1), 1, 6);
            for (int k = 0; k < steps; k++) {
                float u = k / (float) steps, u2 = u * u, u3 = u2 * u;
                lx[n] = cr(a.left.x, b.left.x, d.left.x, e.left.x, u, u2, u3);
                ly[n] = cr(a.left.y, b.left.y, d.left.y, e.left.y, u, u2, u3);
                lz[n] = cr(a.left.z, b.left.z, d.left.z, e.left.z, u, u2, u3);
                rx[n] = cr(a.right.x, b.right.x, d.right.x, e.right.x, u, u2, u3);
                ry[n] = cr(a.right.y, b.right.y, d.right.y, e.right.y, u, u2, u3);
                rz[n] = cr(a.right.z, b.right.z, d.right.z, e.right.z, u, u2, u3);
                ages[n] = Mth.lerp(u, b.age, d.age);
                speeds[n] = Mth.lerp(u, b.speed, d.speed);
                n++;
            }
        }
        Node end = nodes.getLast();
        lx[n] = end.left.x; ly[n] = end.left.y; lz[n] = end.left.z;
        rx[n] = end.right.x; ry[n] = end.right.y; rz[n] = end.right.z;
        ages[n] = end.age; speeds[n] = end.speed;
        n++;
        float[] width = widthAt, alpha = alphaAt, along = alongAt;
        along[0] = 0;
        for (int i = 1; i < n; i++) along[i] = along[i - 1] + (float) distance(lx, ly, lz, i, i - 1);
        Vec3 camera = c.camera();
        for (int i = 0; i < n; i++) {
            float age = ages[i], f = Mth.clamp(age / LIFE, 0, 1);
            float strength = Mth.clamp((speeds[i] - .3F) / 1.7F, .15F, 1) * thin;
            // Thin at the boot, swelling over a few ticks, then spreading steadily as it thins away (a contrail widens
            // all along its length; the first squared spread left a hairline for most of it).
            width[i] = (.06F + .07F * strength) * (.35F + .65F * Canvas.smooth(0, 3, age)) + f * (.4F + .6F * f) * .85F * strength;
            float fade = (float) Math.pow(1 - f, 1.3);
            // Kept off the camera when it rides inside its own trail (first person, or a camera close behind).
            float clear = Canvas.smooth(1.1F, 3.6F, (float) camera(lx, ly, lz, i, camera));
            alpha[i] = strength * (.3F + .7F * Canvas.smooth(0, 2, age)) * fade * clear;
        }
        for (int side = 0; side < 2; side++) {
            double[] x = side == 0 ? lx : rx, y = side == 0 ? ly : ry, z = side == 0 ? lz : rz;
            float[] w = bandWidth, a = bandAlpha;
            if (c.soft()) {
                for (int i = 0; i < n; i++) { w[i] = width[i] * 2.4F; a[i] = alpha[i] * .11F; }
                c.ribbon(x, y, z, n, a, w, SHADOW);
                for (int i = 0; i < n; i++) { w[i] = width[i]; a[i] = Math.min(1, alpha[i] * .78F * wet); }
                c.ribbon(x, y, z, n, a, w, tint);
            } else if (c.glow()) {
                float light = Mth.lerp(c.daylight, .6F, .35F);
                // The bright core is only the fresh vapour at the boot: it fades within a few blocks of it. Fading
                // it by age alone drew a hard white line a hundred blocks long behind a Skyburst.
                for (int i = 0; i < n; i++) {
                    w[i] = width[i] * .34F;
                    a[i] = alpha[i] * light * (1 - Canvas.smooth(2, 12, ages[i])) * (1 - Canvas.smooth(1.5F, 9, along[i]));
                }
                c.ribbon(x, y, z, n, a, w, core);
            }
        }
        // Its older half breaks into billows of cloud that lift and spread off the line.
        if (!c.soft() || minimal) return;
        int every = detail ? 3 : 5;
        for (Node node : nodes) {
            if (node.id < 0 || node.id % every != 0) continue;
            float f = node.age / LIFE;
            if (f < .3F || f >= 1) continue;
            float strength = Mth.clamp((node.speed - .3F) / 1.7F, .15F, 1);
            boolean left = (node.id / every) % 2 == 0;
            Vec3 at = left ? node.left : node.right;
            float drift = Canvas.hash(node.id, 3) - .5F, grow = Canvas.smooth(.3F, 1, f);
            Vec3 spot = at.add(drift * grow * .7, grow * .35 + Canvas.hash(node.id, 5) * .2 * grow, (Canvas.hash(node.id, 7) - .5) * grow * .7);
            float r = (.14F + .48F * grow) * (.6F + .4F * strength);
            float a = .2F * strength * Canvas.smooth(.3F, .42F, f) * (float) Math.pow(1 - f, 1.3)
                    * Canvas.smooth(1.5F, 4, (float) spot.distanceTo(camera));
            c.cloud(spot, r, r * .7F, r, node.id, Canvas.hash(node.id, 11) * Mth.TWO_PI, a, Shades.smoke(c, CONDENSATION, 0));
        }
    }

    /** {@code Vec3.distanceTo} from point {@code i} to the camera. */
    private static double camera(double[] x, double[] y, double[] z, int i, Vec3 camera) {
        double dx = camera.x - x[i], dy = camera.y - y[i], dz = camera.z - z[i];
        return Math.sqrt(dx * dx + dy * dy + dz * dz);
    }


    private static double cr(double a, double b, double d, double e, float u, float u2, float u3) {
        return .5 * (2 * b + (d - a) * u + (2 * a - 5 * b + 4 * d - e) * u2 + (3 * b - a - 3 * d + e) * u3);
    }
}
