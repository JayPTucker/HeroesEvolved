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
    private record Point(Vec3 left, Vec3 right, double time, int id, float speed, boolean cut) {}

    private static final class Trail {
        final ArrayDeque<Point> points = new ArrayDeque<>();
        int next;
        boolean flying;
        Vec3 left, right;
        float speed;
    }

    private static final Map<Integer, Trail> TRAILS = new HashMap<>();
    private static ClientLevel world;
    private static double sampled = Double.NaN;

    private FlightContrails() {}

    /** Whether any contrail is still drawn (a flyer who has landed leaves theirs to fade). */
    static boolean visible() { return !TRAILS.isEmpty(); }

    public static void clear() { TRAILS.clear(); world = null; sampled = Double.NaN; }

    private static boolean flying(Player player) {
        int id = player.getId();
        return player.isAlive() && !player.onGround() && !ClientFlightVisualState.isPyroFlight(id)
                && (ClientFlightVisualState.isFlightActive(id) || ClientFlightVisualState.isCycloneActive(id));
    }

    /** Once a frame: where each flyer's boots are drawn now, kept as a sample when they have moved on far enough. */
    static void sample(Canvas c) {
        double now = c.level.getGameTime() + c.partial;
        if (now == sampled) return;
        sampled = now;
        if (world != c.level) { TRAILS.clear(); world = c.level; }
        for (Player player : c.level.players()) {
            int id = player.getId();
            Trail trail = TRAILS.get(id);
            Vec3 at = player.getPosition(c.partial);
            float speed = (float) FlightVisualGeometry.travel(player).length();
            if (!flying(player) || speed < .3F || at.distanceToSqr(c.camera()) > 192 * 192) {
                if (trail != null) trail.flying = false;
                continue;
            }
            if (trail == null) TRAILS.put(id, trail = new Trail());
            boolean cyclone = ClientFlightVisualState.isCycloneActive(id);
            // Yaw supplies a steady sideways axis even in a vertical climb; the body frame tips it with the pitch and bank.
            double yaw = Math.toRadians(FlightVisualGeometry.yaw(player, cyclone, c.partial));
            Vec3 side = new Vec3(Math.cos(yaw), 0, Math.sin(yaw));
            Vec3 left = new Vec3(0, .05, 0).subtract(side.scale(.18)), right = new Vec3(0, .05, 0).add(side.scale(.18));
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
                trail.points.addFirst(new Point(left, right, now, trail.next++, speed, cut));
            trail.flying = true;
            trail.left = left;
            trail.right = right;
            trail.speed = speed;
            while (trail.points.size() > MOST) trail.points.removeLast();
        }
        for (Iterator<Map.Entry<Integer, Trail>> it = TRAILS.entrySet().iterator(); it.hasNext(); ) {
            Trail trail = it.next().getValue();
            while (!trail.points.isEmpty() && now - trail.points.peekLast().time > LIFE) trail.points.removeLast();
            if (trail.points.isEmpty() && !trail.flying) it.remove();
        }
    }

    /** One stretch of trail, newest first: positions on each side, age and speed. */
    private record Node(Vec3 left, Vec3 right, float age, float speed, int id) {}

    static void draw(Canvas c) {
        if (c.solid() || TRAILS.isEmpty()) return;
        ParticleStatus setting = Minecraft.getInstance().options.particles().get();
        boolean minimal = setting == ParticleStatus.MINIMAL, detail = setting == ParticleStatus.ALL;
        double now = c.level.getGameTime() + c.partial;
        for (Trail trail : TRAILS.values()) {
            List<Node> strand = new ArrayList<>();
            if (trail.flying) strand.add(new Node(trail.left, trail.right, 0, trail.speed, -1));
            for (Point p : trail.points) {
                strand.add(new Node(p.left, p.right, (float) (now - p.time), p.speed, p.id));
                if (p.cut) {
                    strand(c, strand, minimal, detail);
                    strand = new ArrayList<>();
                }
            }
            strand(c, strand, minimal, detail);
        }
    }

    private static void strand(Canvas c, List<Node> nodes, boolean minimal, boolean detail) {
        if (nodes.size() < 2) return;
        // Smooth between the samples: at the top speed they can be a few blocks apart in a turn.
        List<Vec3> lefts = new ArrayList<>(), rights = new ArrayList<>();
        List<Float> ages = new ArrayList<>(), speeds = new ArrayList<>();
        for (int i = 0; i + 1 < nodes.size(); i++) {
            Node a = nodes.get(Math.max(0, i - 1)), b = nodes.get(i), d = nodes.get(i + 1), e = nodes.get(Math.min(nodes.size() - 1, i + 2));
            int steps = Mth.clamp((int) Math.ceil(b.left.distanceTo(d.left) / 1.1), 1, 6);
            for (int k = 0; k < steps; k++) {
                float u = k / (float) steps;
                lefts.add(spline(a.left, b.left, d.left, e.left, u));
                rights.add(spline(a.right, b.right, d.right, e.right, u));
                ages.add(Mth.lerp(u, b.age, d.age));
                speeds.add(Mth.lerp(u, b.speed, d.speed));
            }
        }
        Node end = nodes.getLast();
        lefts.add(end.left); rights.add(end.right); ages.add(end.age); speeds.add(end.speed);
        int n = lefts.size();
        float[] width = new float[n], alpha = new float[n], along = new float[n];
        for (int i = 1; i < n; i++) along[i] = along[i - 1] + (float) lefts.get(i).distanceTo(lefts.get(i - 1));
        Vec3 camera = c.camera();
        for (int i = 0; i < n; i++) {
            float age = ages.get(i), f = Mth.clamp(age / LIFE, 0, 1);
            float strength = Mth.clamp((speeds.get(i) - .3F) / 1.7F, .15F, 1);
            // Thin at the boot, swelling over a few ticks, then spreading steadily as it thins away (a contrail widens
            // all along its length; the first squared spread left a hairline for most of it).
            width[i] = (.06F + .07F * strength) * (.35F + .65F * Canvas.smooth(0, 3, age)) + f * (.4F + .6F * f) * .85F * strength;
            float fade = (float) Math.pow(1 - f, 1.3);
            // Kept off the camera when it rides inside its own trail (first person, or a camera close behind).
            float clear = Canvas.smooth(1.1F, 3.6F, (float) lefts.get(i).distanceTo(camera));
            alpha[i] = strength * (.3F + .7F * Canvas.smooth(0, 2, age)) * fade * clear;
        }
        for (int side = 0; side < 2; side++) {
            List<Vec3> line = side == 0 ? lefts : rights;
            double[] x = new double[n], y = new double[n], z = new double[n];
            for (int i = 0; i < n; i++) { x[i] = line.get(i).x; y[i] = line.get(i).y; z[i] = line.get(i).z; }
            float[] w = new float[n], a = new float[n];
            if (c.soft()) {
                for (int i = 0; i < n; i++) { w[i] = width[i] * 2.4F; a[i] = alpha[i] * .11F; }
                c.ribbon(x, y, z, a, w, SHADOW);
                for (int i = 0; i < n; i++) { w[i] = width[i]; a[i] = alpha[i] * .78F; }
                c.ribbon(x, y, z, a, w, VAPOR);
            } else if (c.glow()) {
                float light = Mth.lerp(c.daylight, .6F, .35F);
                // The bright core is only the fresh vapour at the boot: it fades within a few blocks of it. Fading
                // it by age alone drew a hard white line a hundred blocks long behind a Skyburst.
                for (int i = 0; i < n; i++) {
                    w[i] = width[i] * .34F;
                    a[i] = alpha[i] * light * (1 - Canvas.smooth(2, 12, ages.get(i))) * (1 - Canvas.smooth(1.5F, 9, along[i]));
                }
                c.ribbon(x, y, z, a, w, CORE);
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

    /** Catmull-Rom through {@code b} to {@code d}, {@code u} of the way. */
    private static Vec3 spline(Vec3 a, Vec3 b, Vec3 d, Vec3 e, float u) {
        float u2 = u * u, u3 = u2 * u;
        return new Vec3(cr(a.x, b.x, d.x, e.x, u, u2, u3), cr(a.y, b.y, d.y, e.y, u, u2, u3), cr(a.z, b.z, d.z, e.z, u, u2, u3));
    }

    private static double cr(double a, double b, double d, double e, float u, float u2, float u3) {
        return .5 * (2 * b + (d - a) * u + (2 * a - 5 * b + 4 * d - e) * u2 + (3 * b - a - 3 * d + e) * u3);
    }
}
