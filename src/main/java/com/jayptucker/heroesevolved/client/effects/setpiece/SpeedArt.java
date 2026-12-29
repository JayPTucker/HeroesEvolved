package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.client.effects.SpeedCyclone;
import com.jayptucker.heroesevolved.client.effects.SpeedOverrunClient;
import com.jayptucker.heroesevolved.client.effects.intro.CloudMesh;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.motion.BodyAnchors;
import com.jayptucker.heroesevolved.speed.SpeedOverrun;
import com.jayptucker.heroesevolved.speed.SpeedUltimates;
import com.jayptucker.heroesevolved.speed.TornadoShape;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.UP;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.mix;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;
import static net.minecraft.util.Mth.PI;
import static net.minecraft.util.Mth.TWO_PI;
import static net.minecraft.util.Mth.cos;
import static net.minecraft.util.Mth.sin;

/**
 * Superspeed drawn as geometry: Cyclone's wind round the runner's ring and the tornado it rises into, the gust
 * a sudden stop throws ahead, the hidden techniques, the ultimates, and outrunning the last minute (the wake, the breach, leaving and
 * arriving). In {@link TowArt}'s colours, which mean the same here: gold is them, pale is air, red is where it's going.
 */
public final class SpeedArt {
    private static final float[] GOLD = TowArt.GOLD, HOT = TowArt.HOT, AMBER = TowArt.EMBER,
            WIND = TowArt.AIR, DUST = {0.84F, 0.79F, 0.7F}, DUST_DARK = {0.66F, 0.63F, 0.6F},
            CLOUD = {0.86F, 0.86F, 0.89F}, FUNNEL = {0.8F, 0.8F, 0.84F}, STORM = {0.52F, 0.53F, 0.58F}, SOOT = {0.1F, 0.08F, 0.07F},
            STORM_LIT = {0.7F, 0.71F, 0.76F}, VIOLET = {0.6F, 0.49F, 1}, DEEP = {0.36F, 0.25F, 0.82F},
            PALE = {0.96F, 0.92F, 1}, CYAN = {0.55F, 0.85F, 1},
            TEMPEST_CLOUD = rgb(0xDBDBD2), TEMPEST_WIND = rgb(0xEEEDE3),
            SPOUT_WATER = rgb(0x3C9CC4), SPOUT_SPRAY = rgb(0xE4F6FA),
            // An overload's supercell: a storm's dark, green-grey funnel over a brown dust skirt.
            SUPERCELL_FUNNEL = rgb(0x5E6A66), SUPERCELL_DUST = rgb(0x7A6A58), SUPERCELL_WIND = rgb(0xC9D3CE);
    private static final float[][] DEBRIS = {{0.42F, 0.3F, 0.2F}, {0.5F, 0.5F, 0.5F}, {0.36F, 0.52F, 0.2F}, {0.55F, 0.4F, 0.25F}, {0.3F, 0.28F, 0.26F}};

    private SpeedArt() {}

    /** A reservoir-like orbit at the guest's waist: amber halo, gold lightning and a moving white-hot head. */
    static void sharedTime(Canvas c, Active a, float t) {
        if (SetPieceClient.superseded(a, a.piece(), c.level.getGameTime())) return;
        float fade = smooth(0, 2, t) * (1 - smooth(8, 12, t));
        Entity guest = a.bound(c);
        Vec3 waist = a.at(c).add(0, guest != null && guest.isCrouching() ? .72 : 1.0, 0);
        boolean minimal = net.minecraft.client.Minecraft.getInstance().options.particles().get()
                == net.minecraft.client.ParticleStatus.MINIMAL;
        float now = c.time(), head = now * .18F + a.seed();
        int count = minimal ? 32 : 56;
        for (int band = 0; band < (minimal ? 1 : 2); band++) {
            double[] x = new double[count + 1], y = new double[count + 1], z = new double[count + 1];
            float[] alpha = new float[count + 1], widths = new float[count + 1];
            for (int i = 0; i <= count; i++) {
                float k = i / (float) count, angle = head + band * PI - (1 - k) * PI * 1.55F;
                float jitter = (hash(a.seed() + (int) (now / 2), i + band * 70) - .5F) * .085F;
                float radius = .77F + .05F * sin(angle * 3 + now * .04F) + jitter;
                x[i] = waist.x + cos(angle) * radius;
                y[i] = waist.y + sin(angle * 2 + now * .07F) * .12F + band * .09F + jitter;
                z[i] = waist.z + sin(angle) * radius;
                alpha[i] = fade * k * k; widths[i] = .035F * (.25F + .75F * k);
            }
            if (c.soft()) c.ribbon(x, y, z, alpha, widths, SOOT);
            if (c.glow()) {
                for (int layer = 0; layer < 3; layer++) {
                    float width = layer == 0 ? 3.6F : layer == 1 ? 1.3F : .34F;
                    float opacity = layer == 0 ? .18F : layer == 1 ? .8F : 1;
                    float[] w = widths.clone(), al = alpha.clone();
                    for (int i = 0; i <= count; i++) { w[i] *= width; al[i] *= opacity; }
                    c.ribbon(x, y, z, al, w, layer == 0 ? AMBER : layer == 1 ? GOLD : HOT);
                }
            }
        }
    }

    /** Is anything of Superspeed's with no fixed length (a cyclone, a wake) to be drawn? */
    static boolean live() {
        return !SpeedCyclone.views().isEmpty() || !SpeedOverrunClient.states().isEmpty();
    }

    /** Draws the cyclones and wakes playing now, in the canvas's current pass. */
    static void drawLive(Canvas c) {
        long now = c.level.getGameTime();
        Vec3 eye = c.camera();
        for (SpeedCyclone.View v : SpeedCyclone.views()) {
            if (v.center.distanceToSqr(eye) > 200 * 200) continue;
            if (v.rose()) tornado(c, v, now);
            else if (v.style == com.jayptucker.heroesevolved.network.SpeedCyclonePayload.FLIGHT) tempestForming(c, v, now);
            ring(c, v, now);
            if (v.style == com.jayptucker.heroesevolved.network.SpeedCyclonePayload.CONTAIN && !v.ended()) containment(c, v, now);
        }
        for (SpeedOverrunClient.State s : SpeedOverrunClient.states()) overrun(c, s, now);
    }

    // ------------------------------------------------------------------
    // Shared strokes
    // ------------------------------------------------------------------

    /** A band along the ring behind angle {@code theta}, {@code len} radians long (the other way round if it's below nothing), brightest at its head. */
    private static void trail(Canvas c, Vec3 o, float r, float theta, double h, float len, float width, float[] col, float alpha) {
        int n = Math.max(20, (int) (Math.abs(len) * 8));
        double[] x = new double[n + 1], y = new double[n + 1], z = new double[n + 1];
        float[] a = new float[n + 1], w = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            float k = i / (float) n, ang = theta - len * (1 - k);
            x[i] = o.x + cos(ang) * r; y[i] = o.y + h; z[i] = o.z + sin(ang) * r;
            a[i] = alpha * k * k; w[i] = width * (0.35F + 0.65F * k);
        }
        c.ribbon(x, y, z, a, w, col);
    }

    /** A band round part of a circle at height {@code h}, faded at both ends. */
    private static void arc(Canvas c, Vec3 o, float r, double h, float from, float to, float width, float[] col, float alpha) {
        int n = 16;
        double[] x = new double[n + 1], y = new double[n + 1], z = new double[n + 1];
        float[] a = new float[n + 1], w = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            float k = i / (float) n, ang = from + (to - from) * k;
            x[i] = o.x + cos(ang) * r; y[i] = o.y + h; z[i] = o.z + sin(ang) * r;
            a[i] = alpha * sin(k * PI); w[i] = width;
        }
        c.ribbon(x, y, z, a, w, col);
    }

    /** Two directions across a plane whose normal is {@code n}, as {@link Canvas#ring} uses them. */
    private static Vec3[] across(Vec3 n) {
        Vec3 u = Math.abs(n.y) > 0.9 ? new Vec3(1, 0, 0).cross(n) : UP.cross(n);
        u = u.normalize();
        return new Vec3[] {u, n.cross(u).normalize()};
    }

    private static Vec3 on(Vec3 at, Vec3[] b, float angle, float r) {
        return at.add(b[0].scale(cos(angle) * r)).add(b[1].scale(sin(angle) * r));
    }

    // ------------------------------------------------------------------
    // Cyclone
    // ------------------------------------------------------------------

    /**
     * A Tempest still forming from its flyer's laps, or breaking up because a lap was blocked (or it was cancelled
     * before it formed). Drawn by Flight's own art; the funnel itself is {@link #tornado} once it has formed.
     */
    private static void tempestForming(Canvas c, SpeedCyclone.View v, long now) {
        float gone = v.gone(now, c.partial), broke = v.ended() ? Mth.clamp(gone / SpeedCyclone.RING_FADE, 0, 1) : -1;
        if (broke >= 1) return;
        float age = v.age(now, c.partial), progress = Math.max(0, v.forming(now, c.partial));
        Entity flyer = v.formStart == Long.MIN_VALUE || v.ended() ? null : c.level.getEntity(v.entity);
        FlightArt.forming(c, v.at(c.partial), flyer == null ? null : flyer.getPosition(c.partial), progress, age,
                smooth(0, 10, age), broke, v.radius);
    }

    /** Is the player's particle setting Minimal (so only the main cues are drawn)? */
    private static boolean minimal() {
        return net.minecraft.client.Minecraft.getInstance().options.particles().get() == net.minecraft.client.ParticleStatus.MINIMAL;
    }

    /**
     * The ring: a gold trail behind the runner, wind bands dragged round after them, dust and grit. It goes whichever way they do,
     * and all of it follows how fast they are running. At the slowest settings it is a short trail;
     * faster, the trail reaches further round and fills a body's height with pulled air, torn streaks of it whip past, and
     * a bow of pressed air rides ahead of the runner; at the top settings the trail all but closes into a ring of
     * light, lightning crawls over the runner and the track under them glows hot and scorches. Each step up in pace
     * leaves a boom ring hanging in the air where it broke; each step down, a skid of dust.
     */
    private static void ring(Canvas c, SpeedCyclone.View v, long now) {
        // No one on the ring: a tornado left standing alone, or a Tempest (its flyer is seen as they are).
        if (v.free) return;
        float age = v.age(now, c.partial), gone = v.gone(now, c.partial);
        float fade = gone < 0 ? 1 : 1 - gone / (v.rose() ? SpeedCyclone.TORNADO_FADE : SpeedCyclone.RING_FADE);
        float f = Mth.clamp(age / 6, 0, 1) * Mth.clamp(fade, 0, 1);
        // A beaten runner's trail fades as they slow to a stop.
        f *= 1 - 0.8F * v.stillness(now, c.partial);
        if (f <= 0.003F) return;
        Vec3 o = v.center;
        float r = v.radius, theta = v.angle(age);
        boolean running = !v.ended(), minimal = minimal();
        int seed = v.entity * 31;
        // How fast: 0 at the slowest setting, 1 at the fastest; stretch is the lap speed against the old fixed pace.
        int turns = v.turns(age);
        float pace = v.pace(age), stretch = Math.abs(v.omega(age)) / com.jayptucker.heroesevolved.speed.CycloneGeometry.LAP_SPEED;
        float fast = smooth(0.3F, 1, pace), blazing = smooth(0.62F, 1, pace);
        Vec3 at = v.scheduled() ? v.runner(age) : o.add(cos(theta) * r, 0, sin(theta) * r);
        // The trail streams behind the runner at the runner's own height, up or down a step from the ring's.
        Vec3 behind = o.add(0, at.y - o.y, 0);
        Vec3 fwd = new Vec3(-sin(theta) * turns, 0, cos(theta) * turns), out = new Vec3(cos(theta), 0, sin(theta));
        if (c.glow()) {
            if (running) {
                trail(c, behind, r, theta, 0.95, turns * Math.min(5.9F, 2.6F * stretch), 0.34F * (0.85F + 0.35F * pace), GOLD, 0.85F * f);
                trail(c, behind, r, theta, 0.95, turns * Math.min(5.2F, 1.2F * stretch), 0.1F + 0.04F * pace, HOT, 0.9F * f);
                trail(c, behind, r, theta, 1.55, turns * Math.min(5.0F, 1.7F * stretch), 0.08F, WIND, 0.6F * f);
                trail(c, behind, r, theta, 0.25, turns * Math.min(5.0F, 1.4F * stretch), 0.12F, GOLD, 0.5F * f);
                // Faster, what they're pulling fills a body's height: a wall of air round the ring.
                if (fast > 0) for (int k = 0; k < (minimal ? 1 : 3); k++)
                    trail(c, behind, r + (k - 1) * 0.14F, theta - 0.06F * k * turns, 0.5 + k * 0.5, turns * Math.min(5.5F, (1.6F + 0.45F * k) * stretch),
                            0.15F, k == 1 ? GOLD : WIND, 0.45F * fast * f);
                int flick = (int) (age / 2), bolts = (minimal ? 1 : 2) + Math.round(2 * pace);
                float spread = Math.min(5F, 1.9F * stretch);
                for (int k = 0; k < bolts; k++) {
                    int h0 = k * 7;
                    float a0 = theta - turns * (0.3F + hash(seed + flick, h0) * spread);
                    Vec3 p0 = behind.add(cos(a0) * r, 0.5 + hash(seed + flick, h0 + 1) * 1.1, sin(a0) * r);
                    Vec3 p1 = p0.add((hash(seed + flick, h0 + 2) - 0.5) * 1.8, (hash(seed + flick, h0 + 3) - 0.3) * 1.2, (hash(seed + flick, h0 + 4) - 0.5) * 1.8);
                    c.bolt(p0, p1, seed + flick * 7 + k, 0.25F, 0.035F + 0.015F * pace, HOT, 0.8F * f);
                }
                // Torn air: thin pale streaks whipping round the ring, more and longer the faster it runs.
                if (!minimal) {
                    int lines = 3 + Math.round(9 * pace), beat = (int) (age / 2);
                    float drift = v.omega(age) * 0.8F * (age - beat * 2);
                    for (int k = 0; k < lines; k++) {
                        int h0 = 60 + k * 3;
                        float rr = r + (hash(seed + beat, h0 + 1) - 0.5F) * 2.6F;
                        float a0 = theta - turns * (0.2F + hash(seed + beat, h0) * Math.min(5.5F, 2.2F * stretch)) + drift;
                        float len = (0.9F + 1.3F * pace) * stretch / Math.max(3, rr);
                        trail(c, o, rr, a0, 0.2 + hash(seed + beat, h0 + 2) * 2.3, turns * len, 0.035F, WIND, (0.22F + 0.3F * pace) * f);
                    }
                }
                // Heat at the top settings: the runner glows and lightning crawls over them.
                if (blazing > 0) {
                    c.glow(at.add(0, 0.95, 0), 1.0F + 0.8F * blazing, AMBER, 0.22F * blazing * f);
                    int tick = (int) age;
                    for (int k = 0; k < (minimal ? 1 : 3); k++) {
                        int h0 = 40 + k * 5;
                        Vec3 p0 = at.add((hash(seed + tick, h0) - 0.5) * 0.5, 0.2 + hash(seed + tick, h0 + 1) * 1.5, (hash(seed + tick, h0 + 2) - 0.5) * 0.5);
                        Vec3 p1 = p0.add(fwd.scale(-0.5 - hash(seed + tick, h0 + 3) * 0.9)).add(0, (hash(seed + tick, h0 + 4) - 0.5) * 0.6, 0);
                        c.bolt(p0, p1, seed + tick * 11 + k, 0.12F, 0.025F, HOT, 0.85F * blazing * f);
                    }
                    c.ring(o.add(0, 0.05, 0), r, 0.08F, HOT, 0.55F * blazing * f);
                }
                // The bow of pressed air ahead of the runner: its lip burns white at the top settings.
                if (fast > 0) bow(c, at, fwd, out, fast, blazing, minimal, f, false);
            } else if (!v.rose()) {
                // The ring breaks: a shock of wind runs out from it.
                float k = Mth.clamp(gone / SpeedCyclone.RING_FADE, 0, 1);
                c.ring(o.add(0, 0.4, 0), r + k * 5, 0.5F, WIND, 0.5F * (1 - k));
            }
            c.ring(o.add(0, 0.06, 0), r, 0.45F, GOLD, (0.22F + 0.3F * pace) * f);
            surge(c, v, now, f, true);
        }
        if (c.soft()) {
            for (int b = 0; b < 6; b++) {
                float h = 0.35F + b * 0.48F, head = theta * 0.75F + b * 1.1F;
                float len = Math.min(4.5F, (1.4F + hash(seed, b) * 0.9F) * (0.75F + 0.45F * stretch));
                float rr = r + (b % 2 == 0 ? 0.45F : -0.35F);
                arc(c, o, rr, h, head - turns * len, head, 0.24F, WIND, (0.3F + 0.12F * pace) * f);
            }
            CloudMesh.Shade dust = Shades.smoke(c, DUST, 0);
            for (int j = 0; j < 12; j++) {
                // The dust is dragged round after the runner, as fast as they go.
                float a = j * TWO_PI / 12 + theta * 0.5F + hash(seed, j + 30);
                float rr = r + (hash(seed, j + 40) - 0.5F) * 1.2F, s = (0.45F + hash(seed, j + 50) * 0.4F) * (1 + 0.4F * pace);
                c.cloud(o.add(cos(a) * rr, 0.15 + s * 0.2, sin(a) * rr), s * 1.5F, s * 0.32F, s * 1.5F, j, a, (0.15F + 0.1F * pace) * f, dust);
            }
            // The track scorched by the friction at the top settings (dark, so drawn with ordinary blending).
            if (blazing > 0) c.ring(o.add(0, 0.03, 0), r, 0.5F, SOOT, 0.35F * blazing * f);
            if (running && fast > 0) bow(c, at, fwd, out, fast, blazing, minimal, f, true);
            surge(c, v, now, f, false);
        }
        if (c.solid() && running) {
            for (int i = 0; i < 12; i++) {
                float a = hash(seed, i + 60) * TWO_PI + theta * (0.7F + hash(seed, i + 70) * 0.5F);
                float h = 0.3F + ((age * (0.03F + 0.03F * pace) + hash(seed, i + 80)) % 1) * 2.6F, rr = r + (hash(seed, i + 90) - 0.5F) * 1.4F;
                c.box(o.add(cos(a) * rr, h, sin(a) * rr), 0.07F, 0.02F, 0.06F, a * 2, age * 0.4F + i, i, DEBRIS[i % DEBRIS.length], 1);
            }
        }
    }

    /**
     * A bow of pressed air riding ahead of a fast runner: curved bands round the front of the body at three heights,
     * swept back at their ends. Pale wind in the soft pass; in the glow pass only its lip, burning white at the top.
     */
    private static void bow(Canvas c, Vec3 at, Vec3 fwd, Vec3 out, float fast, float blazing, boolean minimal, float f, boolean soft) {
        if (!soft && blazing <= 0) return;
        int n = 9;
        for (int layer = 0; layer < (minimal ? 1 : 3); layer++) {
            double h = minimal ? 1.0 : 0.45 + layer * 0.55;
            Vec3[] p = new Vec3[n];
            float[] w = new float[n], al = new float[n];
            for (int i = 0; i < n; i++) {
                float u = i / (float) (n - 1) * 2 - 1, nose = 1 - u * u;
                p[i] = at.add(fwd.scale((0.55 + 0.35 * fast) * nose + 0.25 - 0.4 * u * u)).add(out.scale(u * 0.8)).add(0, h, 0);
                w[i] = soft ? 0.14F : 0.04F;
                al[i] = (soft ? 0.32F * fast : 0.7F * blazing) * nose * f;
            }
            c.ribbon(p, w, soft ? WIND : HOT, al);
        }
    }

    /**
     * A step up in pace leaves a boom ring hanging in the air where the runner broke into it, opening across their
     * path; a step down leaves a skid of dust thrown ahead of their feet.
     */
    private static void surge(Canvas c, SpeedCyclone.View v, long now, float f, boolean glow) {
        float since = v.surgeAt == Long.MIN_VALUE ? -1 : now - v.surgeAt + c.partial;
        if (since >= 0 && since < 12) {
            float k = since / 12, open = 1 - (1 - k) * (1 - k) * (1 - k), al = (1 - k) * (1 - k) * f;
            float a = v.angle(v.surgeAge);
            Vec3 at = v.runner(v.surgeAge).add(0, 0.95, 0), path = new Vec3(-sin(a), 0, cos(a));
            float rad = 0.5F + 2.2F * open;
            if (glow) {
                c.ring(at, path, rad, 0.35F, 0, TWO_PI, AMBER, 0.35F * al);
                c.ring(at, path, rad, 0.12F, 0, TWO_PI, GOLD, 0.8F * al);
                c.ring(at, path, rad, 0.04F, 0, TWO_PI, HOT, al);
                c.glow(at, 0.4F + 1.1F * (1 - k), HOT, 0.5F * al);
            } else c.ring(at, path, rad * 1.45F, 0.3F, 0, TWO_PI, WIND, 0.4F * al);
        }
        float braked = v.brakeAt == Long.MIN_VALUE ? -1 : now - v.brakeAt + c.partial;
        if (!glow && braked >= 0 && braked < 16) {
            float k = braked / 16, a = v.angle(v.brakeAge);
            Vec3 at = v.runner(v.brakeAge), path = new Vec3(-sin(a), 0, cos(a)), side = new Vec3(cos(a), 0, sin(a));
            CloudMesh.Shade dust = Shades.smoke(c, DUST, 0);
            int seed = v.entity * 13 + (int) v.brakeAt;
            for (int j = 0; j < 5; j++) {
                float s = 0.35F + hash(seed, j) * 0.3F + k * 0.5F;
                Vec3 p = at.add(path.scale(0.3 + k * 1.8 + j * 0.35)).add(side.scale((hash(seed, j + 5) - 0.5) * 0.9)).add(0, 0.12 + k * 0.45, 0);
                c.cloud(p, s, s * 0.55F, s, j, a, 0.38F * (1 - k) * f, dust);
            }
        }
    }

    /**
     * The tornado: a funnel of billowing dust and cloud standing on the ring, pinched to a neck and flaring to a
     * lid of storm cloud, turning faster near the ground; the runner's lightning wound up inside it; debris
     * carried up its wall. When it comes down it lifts off the ground and thins away from the bottom up.
     */
    private static void tornado(Canvas c, SpeedCyclone.View v, long now) {
        float built = v.built(now, c.partial), gone = v.gone(now, c.partial);
        float collapse = gone < 0 ? 0 : Mth.clamp(gone / SpeedCyclone.TORNADO_FADE, 0, 1);
        // An overload's supercell is the same funnel drawn bigger: its radius is the ring times its scale.
        boolean storm = v.style == com.jayptucker.heroesevolved.network.SpeedCyclonePayload.STORM;
        // A wingtip vortex is the same funnel drawn small (flight/Tempests), all vapour, with no lid.
        boolean wake = v.style == com.jayptucker.heroesevolved.network.SpeedCyclonePayload.WAKE;
        float s = storm ? Math.max(1, v.radius / com.jayptucker.heroesevolved.village.overload.OverloadGeometry.RING)
                : wake ? v.radius / com.jayptucker.heroesevolved.flight.FlightGeometry.RING : 1;
        float ring = storm ? com.jayptucker.heroesevolved.village.overload.OverloadGeometry.RING
                : wake ? com.jayptucker.heroesevolved.flight.FlightGeometry.RING : v.radius;
        float height = TornadoShape.height(built) * s, grow = Mth.clamp(built / TornadoShape.GROW, 0, 1);
        float f = Mth.clamp(built / 8, 0, 1) * (1 - collapse * collapse);
        if (f <= 0.003F) return;
        Vec3 o = v.at(c.partial);
        int seed = v.entity * 17;
        // A speedster winds lightning through the funnel. A flyer winds strips of condensation.
        boolean tempest = v.style == com.jayptucker.heroesevolved.network.SpeedCyclonePayload.FLIGHT, sky = tempest || wake;
        // A Tempest has formed from its flyer's laps: a seam runs round its foot and its plan fades as it rises.
        if (tempest) FlightArt.formed(c, o, ring, built, 1 - collapse);
        // A vortex shows the reach it will draw foes from while it forms, and the wind it draws them in on after.
        if (wake) FlightArt.vortex(c, o, built, f, v.radius);
        // A hydrokinetic's Maelstrom is a waterspout: a funnel of spinning water and spray over its whirlpool.
        boolean water = v.style == com.jayptucker.heroesevolved.network.SpeedCyclonePayload.HYDRO;
        float[] strand = sky ? TEMPEST_WIND : water ? SPOUT_SPRAY : storm ? SUPERCELL_WIND : GOLD;
        float[] skin = sky ? TEMPEST_CLOUD : water ? SPOUT_WATER : storm ? SUPERCELL_FUNNEL : FUNNEL;
        if (tempest) FlightArt.tempest(c, o, built, f, 1 - smooth(0, 8, built));
        if (water) HydroArt.waterspout(c, o, built, f, ring, height, collapse);
        if (c.soft()) {
            // The funnel's skin: see-through, streaked in spirals that wind up it as it turns.
            final float h0 = height, cut = collapse;
            float twist = built * 0.35F;
            c.revolve(o, height, u -> wall(u * h0, h0, ring, s), skin,
                    (sky ? .38F : water ? .5F : storm ? .7F : .55F) * f,
                    (theta, u) -> smooth(cut * 1.15F - 0.1F, cut * 1.15F + 0.05F, u)
                            * (0.45F + 0.55F * Mth.abs(sin(theta * 3 - u * 9 + twist))) * (0.6F + 0.4F * u));
            int layers = storm ? 20 : wake ? 10 : 16;
            for (int i = 0; i < layers; i++) {
                float u = (i + 0.5F) / layers, h = u * height;
                float gate = smooth(collapse * 1.15F - 0.1F, collapse * 1.15F + 0.05F, u);
                float alpha = (storm ? 0.46F : 0.36F) * f * gate;
                if (alpha < 0.01F) continue;
                float wall = wall(h, height, ring, s);
                int n = 6 + (int) (wall * (storm ? 1.1F : 1.4F));
                float spin = built * (0.5F - 0.32F * u) + i * 0.7F;
                CloudMesh.Shade shade = Shades.smoke(c, water ? mix(SPOUT_WATER, SPOUT_SPRAY, Mth.clamp(u * 1.6F, 0, 1))
                        : storm ? mix(SUPERCELL_DUST, SUPERCELL_FUNNEL, Mth.clamp(u * 1.4F, 0, 1))
                        : mix(DUST_DARK, sky ? TEMPEST_CLOUD : CLOUD, Mth.clamp(u * 1.3F, 0, 1)), 0);
                for (int j = 0; j < n; j++) {
                    float ang = j * TWO_PI / n + spin + hash(seed + i, j) * 0.5F;
                    float sz = (0.5F + wall * 0.2F) * (0.8F + hash(seed + i, j + 20) * 0.45F) * (wake ? 0.55F : 1);
                    float rr = wall + (hash(seed + i, j + 40) - 0.3F) * sz * 0.6F;
                    float y = h + (hash(seed + i, j + 60) - 0.5F) * height / layers * 1.1F;
                    c.cloud(o.add(cos(ang) * rr, y, sin(ang) * rr), sz * 1.15F, sz * 0.6F, sz * 1.15F, i * 7 + j, ang,
                            sky || water ? alpha * .72F : alpha, shade);
                }
            }
            for (int k = 0; k < (storm ? 22 : wake ? 8 : 16); k++)
                wallStreak(c, o, height, ring, s, built, seed, k, 0.3F * f, collapse, Math.min(1, s * 1.5F));
            if (collapse < 0.5F) {
                // The dust skirt where it feeds at the ground: a storm's is wide and brown.
                CloudMesh.Shade dust = Shades.smoke(c, water ? SPOUT_SPRAY : storm ? SUPERCELL_DUST : DUST, 0);
                int skirt = storm ? 22 : 14;
                for (int j = 0; j < skirt; j++) {
                    float ang = j * TWO_PI / skirt + built * 0.35F + hash(seed, j + 300);
                    float rr = ring * s * (0.7F + hash(seed, j + 320) * (storm ? 0.9F : 0.5F));
                    float sz = (0.9F + hash(seed, j + 340) * 0.6F) * (0.5F + 0.5F * grow) * s;
                    c.cloud(o.add(cos(ang) * rr, sz * 0.25, sin(ang) * rr), sz * 1.4F, sz * 0.38F, sz * 1.4F, j + 3, ang,
                            (storm ? 0.32F : 0.22F) * f * (1 - collapse * 2), dust);
                }
            }
            CloudMesh.Shade lid = Shades.smoke(c, sky ? TEMPEST_CLOUD : water ? SPOUT_SPRAY : storm ? SUPERCELL_FUNNEL : STORM_LIT, 0);
            for (int j = 0; j < (wake ? 0 : 14); j++) {
                float ang = j * TWO_PI / 14 + built * 0.08F + hash(seed, j + 400);
                float rr = TornadoShape.TOP * s * (0.5F + hash(seed, j + 420) * 0.55F) * grow, sz = (1.8F + hash(seed, j + 440) * 1.2F) * s;
                c.cloud(o.add(cos(ang) * rr, height + 0.2 + hash(seed, j + 460) * 1.0, sin(ang) * rr), sz * 1.3F, sz * 0.38F, sz * 1.3F,
                        j + 5, ang, 0.36F * f * grow, lid);
            }
        }
        if (c.glow()) {
            for (int k = 0; k < 3; k++) innerHelix(c, o, height, ring, s, built, k, !sky && !water && !storm && k == 0 ? HOT : strand,
                    (sky ? .22F : water ? .3F : storm ? .16F : .55F) * f, collapse);
            int flick = (int) (built / 3);
            if (!sky && !water && !storm && hash(seed, flick) < 0.45F && collapse < 0.6F) {
                float h0 = hash(seed, flick + 1) * height * 0.75F, h1 = h0 + 2 + hash(seed, flick + 2) * 5;
                float a0 = hash(seed, flick + 3) * TWO_PI, a1 = a0 + 0.8F + hash(seed, flick + 4) * 1.5F;
                float r0 = wall(h0, height, ring, s) * 0.75F, r1 = wall(h1, height, ring, s) * 0.75F;
                c.bolt(o.add(cos(a0) * r0, h0, sin(a0) * r0), o.add(cos(a1) * r1, h1, sin(a1) * r1), seed + flick, 0.6F, 0.06F, HOT, 0.9F * f);
            }
            if (!storm && !wake) c.glow(o.add(0, height * 0.5, 0), height * 0.35F, strand, 0.05F * f);
        }
        if (c.solid() && !water && !sky) {
            int pieces = storm ? 60 : 34;
            for (int d = 0; d < pieces; d++) {
                float u = (hash(seed, d + 100) + built * 0.004F * (1 + hash(seed, d + 130))) % 1;
                if (u < collapse) continue;
                float h = u * height * 0.92F, wall = wall(h, height, ring, s) * (0.85F + hash(seed, d + 160) * 0.25F);
                float ang = hash(seed, d + 190) * TWO_PI + built * (0.55F - 0.35F * u);
                float sz = (0.12F + hash(seed, d + 220) * 0.28F) * (storm ? 1.6F : 1);
                c.box(o.add(cos(ang) * wall, h, sin(ang) * wall), sz, sz * 0.6F, sz * 0.8F, ang * 1.7F, built * 0.2F + d, d, DEBRIS[d % DEBRIS.length], 1);
            }
        }
    }

    /** The funnel's wall {@code h} up, for the shared shape drawn {@code s} times its size. */
    private static float wall(float h, float height, float ring, float s) {
        return TornadoShape.radius(h / s, height / s, ring) * s;
    }

    /** A pale streak spiralling up the funnel wall. */
    private static void wallStreak(Canvas c, Vec3 o, float height, float ring, float s, float built, int seed, int k, float alpha, float collapse,
                                   float width) {
        float u0 = hash(seed, k + 500) * 0.6F, a0 = hash(seed, k + 520) * TWO_PI;
        int n = 16;
        double[] x = new double[n + 1], y = new double[n + 1], z = new double[n + 1];
        float[] a = new float[n + 1], w = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            float q = i / (float) n, u = u0 + q * 0.4F, h = u * height;
            float wall = wall(h, height, ring, s) * 0.96F, ang = a0 + q * 2.5F + built * (0.5F - 0.3F * u);
            x[i] = o.x + cos(ang) * wall; y[i] = o.y + h; z[i] = o.z + sin(ang) * wall;
            a[i] = u < collapse ? 0 : alpha * sin(q * PI); w[i] = (0.35F + wall * 0.04F) * width;
        }
        c.ribbon(x, y, z, a, w, WIND);
    }

    /** A strand of the runner's lightning wound up the inside of the funnel. */
    private static void innerHelix(Canvas c, Vec3 o, float height, float ring, float s, float built, int k, float[] col, float alpha, float collapse) {
        int n = 40;
        double[] x = new double[n + 1], y = new double[n + 1], z = new double[n + 1];
        float[] a = new float[n + 1], w = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            float u = i / (float) n, h = u * height * 0.95F;
            float wall = wall(h, height, ring, s) * 0.55F, ang = k * TWO_PI / 3 + h * 0.35F / s + built * 0.4F;
            x[i] = o.x + cos(ang) * wall; y[i] = o.y + h; z[i] = o.z + sin(ang) * wall;
            a[i] = u < collapse ? 0 : alpha * sin(u * PI); w[i] = 0.1F * s;
        }
        c.ribbon(x, y, z, a, w, col);
    }

    // ------------------------------------------------------------------
    // A sudden stop
    // ------------------------------------------------------------------

    /**
     * The gust a sudden stop throws: the air you were dragging rushes on past in streaks and spreads, a bow
     * wave of pressed air rolls ahead, skid dust billows forward off your feet, grit is flung on, and two
     * scorched skid marks lie behind you, glowing for a moment.
     */
    static void gust(Canvas c, Active a, float t) {
        float life = a.piece().ticks, s = Mth.clamp(a.scale(), 0.2F, 1), f = Mth.clamp(1 - t / life, 0, 1);
        Vec3 o = a.origin(), dir = a.facing(), side = new Vec3(-dir.z, 0, dir.x);
        int seed = a.seed();
        float facing = (float) Math.atan2(dir.x, dir.z);
        // On the water there is no dust to raise, no grit, and nothing to scorch: the water itself is heaved on ahead.
        boolean wet = SurfaceWake.wet(c.level, o);
        if (wet) SurfaceWake.plough(c, o, dir, s, t, seed);
        if (c.soft()) {
            CloudMesh.Shade dust = Shades.smoke(c, DUST, 0);
            for (int k = 0; k < 8 && !wet; k++) {
                float start = k * 0.4F;
                if (t < start) continue;
                float go = (3F + 3F * s) * (1 - (float) Math.exp(-(t - start) / 7F));
                float lat = (hash(seed, k) - 0.5F) * 1.8F * (1 + go * 0.15F), size = 0.45F + go * 0.12F + hash(seed, k + 10) * 0.3F;
                Vec3 at = o.add(dir.scale(go + 0.3)).add(side.scale(lat)).add(0, 0.2 + size * 0.4, 0);
                c.cloud(at, size * 1.3F, size * 0.7F, size * 1.3F, k, hash(seed, k + 20) * TWO_PI + t * 0.05F,
                        0.42F * f * Mth.clamp(t / 3, 0, 1), dust);
            }
            for (int i = 0; i < 16; i++) streak(c, o, dir, side, seed, i, t, s, life, WIND, 0.5F * f);
            float bow = 0.8F + t * 0.5F * (1 - t / 80F), fb = Mth.clamp(1 - t / 18F, 0, 1);
            for (int b = 0; b < 3; b++)
                c.ring(o.add(0, 0.35 + b * 0.65, 0), UP, bow + b * 0.15F, 0.28F, facing - 1.1F, facing + 1.1F, WIND, 0.5F * fb * (0.5F + 0.5F * s));
            for (int foot = -1; foot <= 1 && !wet; foot += 2) {
                Vec3 heel = o.add(side.scale(foot * 0.16)).add(0, 0.03, 0);
                c.line(heel.subtract(dir.scale(2.4 * s + 0.6)), heel, 0.1F, SOOT, 0, 0.55F * f);
            }
        }
        if (c.glow()) {
            float hot = Mth.clamp(1 - t / 10, 0, 1);
            for (int foot = -1; foot <= 1 && !wet; foot += 2) {
                Vec3 heel = o.add(side.scale(foot * 0.16)).add(0, 0.04, 0);
                c.line(heel.subtract(dir.scale(2.4 * s + 0.6)), heel, 0.06F, AMBER, 0, 0.8F * hot);
            }
            for (int i = 0; i < 4; i++) streak(c, o, dir, side, seed + 77, i, t, s, life, GOLD, 0.6F * f);
            c.ring(o.add(0, 0.05, 0), 0.4F + t * 0.3F, 0.2F, WIND, 0.5F * Mth.clamp(1 - t / 12, 0, 1));
            c.glow(o.add(0, 0.9, 0).add(dir.scale(0.6)), 1.4F * hot, HOT, 0.3F * hot);
        }
        if (c.solid() && !wet) {
            for (int i = 0; i < 9; i++) {
                float pace = 0.35F + hash(seed, i + 40) * 0.4F, d = pace * t * (1 - t / 70);
                float y = Math.max(0.05F, 0.3F + t * 0.07F * (0.5F + hash(seed, i + 50)) - t * t * 0.0035F);
                Vec3 at = o.add(dir.scale(0.6 + d)).add(side.scale((hash(seed, i + 60) - 0.5F) * 2 * (1 + d * 0.2))).add(0, y, 0);
                c.box(at, 0.06F, 0.02F, 0.05F, i, t * 0.5F + i, i * 2, DEBRIS[i % DEBRIS.length], f > 0.05F ? 1 : 0);
            }
        }
    }

    /**
     * Wind Arms: a blurred disc at each hand where it circles too fast to see, and off each palm a funnel of wind
     * spiralling out along the look (or down into the ground, lifting). It follows the player; the server sends
     * a fresh one every ten ticks, each fading in and out over two, so they hand over without a seam.
     */
    static void arms(Canvas c, Active a, float t) {
        Entity e = a.bound(c);
        if (e == null) return;
        float life = a.piece().ticks, f = Mth.clamp(Math.min(t / 2F, (life - t) / 2F), 0, 1);
        if (f <= 0) return;
        float now = c.level == null ? t : (c.tick() % 24000L) + c.tickPartial();
        Vec3 pos = e.getPosition(c.partial), look = e.getViewVector(c.partial);
        // The arms hang off the body, which turns with the body's yaw, not the head's.
        float bodyYaw = (e instanceof net.minecraft.world.entity.LivingEntity l ? Mth.rotLerp(c.partial, l.yBodyRotO, l.yBodyRot) : e.getViewYRot(c.partial)) * Mth.DEG_TO_RAD;
        Vec3 side = new Vec3(-cos(bodyYaw), 0, -sin(bodyYaw));
        boolean down = look.y < -0.7;
        Vec3 dir = look;
        float length = down ? 3.5F : 8;
        Vec3[] basis = basis(dir);
        // In your own first-person view the palms sit just under the lens: the hand blur is left to the first-person
        // arms, and the funnels fade in with distance from the camera, so they frame the aim instead of covering it.
        var mc = net.minecraft.client.Minecraft.getInstance();
        boolean own = e == mc.getCameraEntity() && mc.options.getCameraType().isFirstPerson();
        Vec3 cam = c.camera();
        for (int hand = -1; hand <= 1; hand += 2) {
            // Shoulder joints sit five pixels out from the middle; an arm is twelve pixels long.
            Vec3 shoulder = e instanceof net.minecraft.world.entity.LivingEntity body ? BodyAnchors.shoulder(body, c.partial, hand > 0)
                    : pos.add(0, BodyAnchors.UP, 0).add(side.scale(hand * BodyAnchors.OUT));
            Vec3 palm = shoulder.add(dir.scale(0.72));
            float turn = now * 0.9F * hand;
            if (c.soft()) {
                // The hand circling too fast to see: a pale blurred disc across the arm's end.
                if (!own) c.disc(palm.subtract(dir.scale(0.1)), dir, 0.34F, WIND, 0.38F * f, 0.05F * f);
                for (int s = 0; s < 4; s++) {
                    int n = 22;
                    Vec3[] p = new Vec3[n + 1];
                    float[] width = new float[n + 1], alpha = new float[n + 1];
                    for (int k = 0; k <= n; k++) {
                        float d = length * k / n, r = 0.16F + d * 0.26F, ang = turn + s * TWO_PI / 4 + d * 1.4F;
                        p[k] = palm.add(dir.scale(d)).add(basis[0].scale(cos(ang) * r)).add(basis[1].scale(sin(ang) * r));
                        width[k] = 0.09F;
                        alpha[k] = Mth.lerp(k / (float) n, 0.7F, 0.05F) * f * (own ? clear(p[k], cam) : 1);
                    }
                    c.ribbon(p, width, WIND, alpha);
                }
                for (int i = 0; i < 5; i++) {
                    float d = (now * 0.8F + i * length / 5F) % length, r = 0.16F + d * 0.26F, fade = 1 - d / length;
                    float gap = turn + i * 1.7F;
                    Vec3 at = palm.add(dir.scale(d));
                    c.ring(at, dir, r, 0.07F + d * 0.015F, gap, gap + 4.8F, WIND, 0.6F * f * fade * (own ? clear(at, cam) : 1));
                }
            }
            if (c.glow()) {
                for (int s = 0; s < 2; s++) {
                    int n = 10;
                    Vec3[] p = new Vec3[n + 1];
                    float[] width = new float[n + 1], alpha = new float[n + 1];
                    for (int k = 0; k <= n; k++) {
                        float d = length * 0.6F * k / n, r = 0.1F + d * 0.22F, ang = turn * 1.3F + s * PI + d * 1.8F;
                        p[k] = palm.add(dir.scale(d)).add(basis[0].scale(cos(ang) * r)).add(basis[1].scale(sin(ang) * r));
                        width[k] = 0.03F;
                        alpha[k] = Mth.lerp(k / (float) n, 0.5F, 0) * f * (own ? clear(p[k], cam) : 1);
                    }
                    c.ribbon(p, width, GOLD, alpha);
                }
            }
        }
        if (down && c.soft()) {
            // Dust kicked out in a ring where the funnels hit the ground.
            Vec3 foot = pos.add(0, -Math.min(com.jayptucker.heroesevolved.speed.SpeedWindArms.heightAboveGround(e), 8) + 0.1, 0);
            for (int i = 0; i < 8; i++) {
                float ang = now * 0.3F + i * TWO_PI / 8, r = 0.6F + ((now * 0.08F + i * 0.13F) % 1) * 1.8F;
                c.cloud(foot.add(cos(ang) * r, 0.15, sin(ang) * r), 0.4F, 0.2F, 0.4F, i, ang, 0.3F * f * (1 - r / 2.6F), Shades.smoke(c, DUST, 0));
            }
        }
    }

    /**
     * A shot caught in the Wind Arms and blown back: a ring of pressed air snaps open where it turned, two wind
     * strands twist off along its new path like a small copy of the funnel, and a gold streak shows the way it went.
     */
    static void deflect(Canvas c, Active a, float t) {
        float life = a.piece().ticks, f = Mth.clamp(1 - t / life, 0, 1), s = Math.min(1, a.scale());
        Vec3 o = a.origin(), dir = a.target().subtract(o);
        dir = dir.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : dir.normalize();
        Vec3[] basis = basis(dir);
        float open = 1 - (1 - Math.min(1, t / 4)) * (1 - Math.min(1, t / 4)) * (1 - Math.min(1, t / 4));
        if (c.soft()) {
            c.ring(o, dir, (0.25F + 0.7F * open) * s, 0.12F * s, 0, TWO_PI, WIND, 0.6F * f);
            c.ring(o.add(dir.scale(0.5 * open)), dir, (0.15F + 0.45F * open) * s, 0.08F * s, 0, TWO_PI, WIND, 0.4F * f);
            float length = 2.6F * s * (0.4F + 0.6F * open);
            for (int k = 0; k < 2; k++) {
                int n = 14;
                Vec3[] p = new Vec3[n + 1];
                for (int i = 0; i <= n; i++) {
                    float d = length * i / n, r = (0.35F - d * 0.08F) * s, ang = k * PI + d * 2.6F + t * 0.9F;
                    p[i] = o.add(dir.scale(d)).add(basis[0].scale(cos(ang) * r)).add(basis[1].scale(sin(ang) * r));
                }
                c.ribbon(p, 0.07F * s, WIND, 0.6F * f, 0);
            }
        }
        if (c.glow()) {
            float head = 3.2F * s * open;
            c.ribbon(new Vec3[] {o, o.add(dir.scale(head * 0.5)), o.add(dir.scale(head))}, 0.035F, GOLD, 0.7F * f, 0);
            c.glow(o, 0.35F * s, HOT, 0.5F * f * (1 - open * 0.6F));
        }
    }

    /** How much of a first-person funnel shows at {@code p}: nothing within a block of the lens, all of it by four. */
    private static float clear(Vec3 p, Vec3 cam) { return Mth.clamp(((float) p.distanceTo(cam) - 1) / 3, 0, 1); }

    private static Vec3[] basis(Vec3 axis) {
        Vec3 ref = Math.abs(axis.y) > 0.9 ? new Vec3(1, 0, 0) : UP;
        Vec3 u = axis.cross(ref).normalize();
        return new Vec3[] {u, axis.cross(u).normalize()};
    }

    // ------------------------------------------------------------------
    // Running the heat out of a radioactive player
    // ------------------------------------------------------------------

    private static final float[] RAD_GREEN = rgb(0xC4F23C), EMBER = rgb(0xFF4A0C), ASH = {0.36F, 0.34F, 0.33F};

    /**
     * A containment run: the runner's trail is wound into a spinning wall of light round the radioactive player, and
     * their heat is dragged out of them on the wind: orange streams spiralling out to the wall, green motes pulled
     * after them.
     */
    private static void containment(Canvas c, SpeedCyclone.View v, long now) {
        float age = v.age(now, c.partial), f = Mth.clamp(age / 8, 0, 1);
        Vec3 o = v.center;
        float r = v.radius, theta = v.angle(age);
        int seed = v.entity * 17;
        // Holding a blast in builds over ten seconds: everything grows denser, taller and brighter, and in the last
        // quarter it comes to a head: lightning everywhere, a white-hot core and a pillar of light.
        float hold = v.held == Long.MIN_VALUE ? 0 : Mth.clamp((now - v.held + c.partial) / (float) com.jayptucker.heroesevolved.speed.SpeedContainment.DEFUSE_TICKS, 0, 1);
        float climax = Canvas.smooth(0.75F, 1, hold);
        if (c.glow()) {
            // The wall: the runner's light laid down lap over lap at every height, more of it the longer it holds.
            int layers = 4 + (int) (hold * 4);
            for (int k = 0; k < layers; k++) {
                float h = 0.4F + k * (0.62F + hold * 0.1F);
                trail(c, o, r, theta - k * 0.35F, h, 4.2F + hold * 1.5F, 0.16F + hold * 0.08F, k % 2 == 0 ? GOLD : HOT, (0.55F + 0.3F * hold) * f);
            }
            c.ring(o.add(0, 2.6 + hold * 2.6, 0), UP, r, 0.12F + hold * 0.1F, 0, TWO_PI, GOLD, (0.35F + 0.4F * hold) * f);
            if (hold > 0) {
                Vec3 core = o.add(0, 1.6, 0);
                // Rings of pressure closing in on them, faster and faster.
                for (int k = 0; k < 3; k++) {
                    float phase = (age * (0.03F + 0.09F * hold) + k / 3F) % 1;
                    c.ring(core, UP, (r - 0.6F) * (1 - phase) + 0.6F, 0.1F + 0.1F * hold, 0, TWO_PI, k == 0 ? HOT : GOLD,
                            0.75F * phase * (0.4F + 0.6F * hold) * f);
                }
                // Gold lightning leaping from the wall to the one being held, more often as it comes.
                int bolts = (int) (1 + hold * 5 + climax * 6);
                for (int k = 0; k < bolts; k++) {
                    int flick = (int) (age / 2) + k * 13;
                    if (hash(seed + flick, k) > 0.35F + 0.5F * hold) continue;
                    float a0 = theta - hash(seed + flick, k + 3) * TWO_PI;
                    Vec3 wall = o.add(cos(a0) * r, 0.5 + hash(seed + flick, k + 7) * 2.2, sin(a0) * r);
                    c.bolt(wall, core.add(0, (hash(seed + flick, k + 9) - 0.5) * 0.8, 0), seed + flick, 0.35F, 0.04F + 0.03F * hold, HOT, 0.85F * f);
                }
                c.glow(core, 1.2F + 2.5F * hold, AMBER, 0.15F + 0.35F * hold);
                if (climax > 0) {
                    c.glow(core, 1.5F + 2.5F * climax, HOT, 0.6F * climax);
                    c.line(o, o.add(0, 4 + 14 * climax, 0), 0.5F + 0.6F * climax, AMBER, 0.45F * climax, 0);
                    c.line(o, o.add(0, 4 + 14 * climax, 0), 0.15F + 0.2F * climax, HOT, 0.9F * climax, 0);
                }
            }
            // The heat dragged out: streams spiralling from the body out to the wall, behind the runner.
            for (int s = 0; s < 5; s++) {
                int n = 14;
                Vec3[] p = new Vec3[n + 1];
                float base = theta - 0.6F - s * TWO_PI / 5, h0 = 0.8F + hash(seed, s) * 1.2F;
                for (int k = 0; k <= n; k++) {
                    float u = k / (float) n, a = base - u * 1.6F, rr = 0.35F + u * (r - 0.35F);
                    p[k] = o.add(cos(a) * rr, h0 + Mth.sin(u * Mth.PI) * 0.4F, sin(a) * rr);
                }
                c.ribbon(p, 0.12F, s % 2 == 0 ? EMBER : AMBER, 0.75F * f, 0.1F * f);
            }
            // Motes of radiation pulled out after the heat.
            for (int m = 0; m < 10; m++) {
                float cycle = (age * 0.09F + hash(seed, m + 20)) % 1;
                float a = theta - 0.4F - cycle * 2.2F - m * 0.63F, rr = 0.3F + cycle * (r - 0.3F);
                c.glow(o.add(cos(a) * rr, 0.9 + hash(seed, m + 30) * 1.3, sin(a) * rr), 0.14F, RAD_GREEN, 0.8F * f * Mth.sin(cycle * Mth.PI));
            }
        }
        if (c.soft()) {
            for (int b = 0; b < 3; b++)
                arc(c, o, r * 0.94F, 0.6 + b * 0.8, theta - 2.6F + b, theta + b * 0.2F, 0.3F, WIND, 0.35F * f);
        }
    }

    // ------------------------------------------------------------------
    // Burning away
    // ------------------------------------------------------------------

    private static final java.util.Map<Integer, Long> DISSOLVING = new java.util.HashMap<>();

    /** Is this player burning away right now (so their body, or their corpse, is not drawn)? */
    public static boolean disintegrating(int entity) {
        Long until = DISSOLVING.get(entity);
        var level = net.minecraft.client.Minecraft.getInstance().level;
        if (until == null || level == null) return false;
        if (level.getGameTime() > until) { DISSOLVING.remove(entity); return false; }
        return true;
    }

    /** The body's parts, in blocks (width, height, depth, and the centre's x and y), facing +z. */
    private static final float[][] PARTS = {
            {0.5F, 0.5F, 0.5F, 0, 1.75F},           // head
            {0.5F, 0.75F, 0.25F, 0, 1.125F},        // body
            {0.25F, 0.75F, 0.25F, 0.375F, 1.125F},  // arms
            {0.25F, 0.75F, 0.25F, -0.375F, 1.125F},
            {0.25F, 0.75F, 0.25F, 0.125F, 0.375F},  // legs
            {0.25F, 0.75F, 0.25F, -0.125F, 0.375F}};
    private static final float CUBE = 0.125F;

    /** When the burning has eaten enough of a runner that their running body is gone and only cubes are left. */
    static final float CONSUMED = 50;

    /** Is this runner's running body burnt up (so only the cubes of them are drawn, not the body)? */
    public static boolean consumed(int entity) {
        Long at = CONSUMED_AT.get(entity);
        var level = net.minecraft.client.Minecraft.getInstance().level;
        return at != null && level != null && level.getGameTime() >= at && disintegrating(entity);
    }
    private static final java.util.Map<Integer, Long> CONSUMED_AT = new java.util.HashMap<>();

    /**
     * A runner burning away, still running. Their body glows white-hot and cracks with gold light while their legs keep
     * going round the ring; then it comes apart from the head down, each glowing cube left behind on the ring where it
     * broke off, drifting up on the heat and cooling to ash. The runner slows as they burn, and the last of them, their
     * legs, crumbles where they come to a stop.
     */
    static void disintegrate(Canvas c, Active a, float t) {
        if (a.entity() >= 0 && c.level != null) {
            DISSOLVING.put(a.entity(), Math.max(DISSOLVING.getOrDefault(a.entity(), 0L), a.start() + a.piece().ticks + 40));
            CONSUMED_AT.putIfAbsent(a.entity(), a.start() + (long) CONSUMED);
            if (CONSUMED_AT.size() > 64) CONSUMED_AT.clear();
        }
        // The runner on the ring at any moment of the burning (or, if the ring is gone, where the server last saw them).
        SpeedCyclone.View view = null;
        for (SpeedCyclone.View v : SpeedCyclone.views())
            if (v.entity == a.entity() && v.failAt != Long.MIN_VALUE) { view = v; break; }
        final SpeedCyclone.View ring = view;
        Vec3 fallback = a.origin(), fallbackDir = a.facing();
        java.util.function.Function<Float, Vec3[]> runnerAt = u -> {
            if (ring == null) return new Vec3[] {fallback, fallbackDir};
            float age = a.start() - ring.start + u;
            float angle = ring.angle(age);
            return new Vec3[] {ring.runner(age), new Vec3(-sin(angle), 0, cos(angle))};
        };
        Vec3[] now = runnerAt.apply(t);
        Vec3 o = now[0], dir = now[1], side = new Vec3(dir.z, 0, -dir.x);
        int seed = a.seed();
        float life = a.piece().ticks;
        int i = 0;
        for (float[] part : PARTS) {
            int nx = Math.round(part[0] / CUBE), ny = Math.round(part[1] / CUBE), nz = Math.round(part[2] / CUBE);
            for (int x = 0; x < nx; x++) for (int y = 0; y < ny; y++) for (int z = 0; z < nz; z++, i++) {
                float lx = part[3] - part[0] / 2 + (x + 0.5F) * CUBE, ly = part[4] - part[1] / 2 + (y + 0.5F) * CUBE, lz = -part[2] / 2 + (z + 0.5F) * CUBE;
                // Top first: the head goes, then the body, the legs last of all.
                float release = 20 + (2.0F - ly) * 22 + hash(seed, i) * 10;
                float flown = t - release;
                Vec3 at;
                float heat, size;
                if (flown < 0) {
                    // Still part of them. While their body still runs, the body itself is drawn; after, these cubes are.
                    if (t < CONSUMED) continue;
                    at = o.add(side.scale(lx)).add(0, ly, 0).add(dir.scale(lz));
                    heat = 1;
                    size = CUBE;
                } else {
                    // Left behind on the ring where it broke off, drifting up and cooling.
                    Vec3[] then = runnerAt.apply(release);
                    Vec3 d0 = then[1], s0 = new Vec3(d0.z, 0, -d0.x);
                    Vec3 home = then[0].add(s0.scale(lx)).add(0, ly, 0).add(d0.scale(lz));
                    Vec3 out = new Vec3(lx, 0, lz).lengthSqr() < 1e-4 ? s0 : s0.scale(lx).add(d0.scale(lz)).normalize();
                    float swirl = flown * 0.08F + hash(seed, i + 300) * TWO_PI;
                    at = home.add(out.scale(flown * (0.02 + 0.02 * hash(seed, i + 100))))
                            .add(cos(swirl) * flown * 0.009, flown * (0.03 + 0.03 * hash(seed, i + 200)), sin(swirl) * flown * 0.009);
                    heat = 1 - Mth.clamp(flown / 34, 0, 1);
                    size = CUBE * (1 - Mth.clamp(flown / 44, 0, 1)) * 0.9F;
                }
                if (size <= 0.004F) continue;
                if (c.solid()) {
                    float[] col = Canvas.mix(ASH, mix(EMBER, HOT, heat), heat);
                    c.box(at, size, size, size, Math.max(0, flown) * 0.2F + i, Math.max(0, flown) * 0.15F, i, col, 1);
                }
                if (c.glow() && heat > 0.05F && (i % 2 == 0 || flown < 0))
                    c.glow(at, size * 2.4F, flown > 0 ? AMBER : HOT, 0.5F * heat);
            }
        }
        Vec3 body = o.add(0, 1.1, 0);
        if (c.glow()) {
            // The running body burning: a halo that follows them, gold cracks over them, a flash as they start to go.
            float burning = Mth.clamp(t / 10, 0, 1) * (1 - Canvas.smooth(CONSUMED, CONSUMED + 30, t));
            c.glow(body, 1.3F, AMBER, 0.45F * burning);
            float crack = 1 - Canvas.smooth(CONSUMED - 10, CONSUMED + 10, t);
            for (int k = 0; k < 6 && crack > 0; k++) {
                if (t < k * 3) continue;
                Vec3 p0 = o.add(side.scale((hash(seed, k + 400) - 0.5) * 0.5)).add(0, 0.2 + hash(seed, k + 410) * 1.7, 0);
                Vec3 p1 = p0.add(side.scale((hash(seed, k + 420) - 0.5) * 0.6)).add(0, (hash(seed, k + 430) - 0.5) * 0.8, 0);
                c.bolt(p0, p1, seed + k + (int) (t / 2), 0.2F, 0.03F, GOLD, 0.9F * crack * Mth.clamp((t - k * 3) / 4, 0, 1));
            }
            float flash = Canvas.smooth(16, 22, t) * (1 - Canvas.smooth(22, 32, t));
            if (flash > 0) c.glow(body, 2.5F, HOT, 0.8F * flash);
        }
        if (c.soft()) {
            // Ash smoke left hanging along the ring behind them.
            CloudMesh.Shade ash = Shades.smoke(c, ASH, 0);
            for (int k = 0; k < 9; k++) {
                float start = 24 + k * 6;
                if (t < start) continue;
                float age = t - start, k2 = Mth.clamp(age / 30, 0, 1);
                Vec3 left = runnerAt.apply(start)[0].add(0, 1.1, 0);
                Vec3 at = left.add((hash(seed, k + 500) - 0.5) * 0.8, age * 0.06 + hash(seed, k + 510) * 0.6, (hash(seed, k + 520) - 0.5) * 0.8);
                c.cloud(at, 0.3F + k2 * 0.7F, 0.25F + k2 * 0.5F, 0.3F + k2 * 0.7F, k, age * 0.03F, 0.45F * (1 - k2) * Mth.clamp((life - t) / 10, 0, 1), ash);
            }
        }
    }

    /**
     * One hop of a Lightning Round ({@code speed/LightningRound}): a gold afterimage of the runner left standing where they were (a body of
     * light with a hot outline, fading), and a jagged streak of lightning along the ground-hugging path to where they
     * arrive, burning out from the tail. Origin where they left, target where they arrived; the seed is the hop's index
     * (-1 for the run home).
     */
    static void round(Canvas c, Active a, float t) {
        Vec3 from = a.origin(), to = a.target();
        float life = a.piece().ticks, f = Mth.clamp((life - t) / 8, 0, 1);
        int seed = a.seed() * 31 + 7;
        Vec3 dir = to.subtract(from);
        double length = dir.length();
        // The afterimage: a figure of light where they stood.
        float ghost = (1 - smooth(0, life, t)) * (a.seed() == -1 ? .5F : 1);
        if (ghost > .01F && from.distanceToSqr(to) > .5) {
            // A figure, not a capsule: legs, torso and head, filled faintly gold with a hot rim, smeared back along the run.
            Vec3 back = to.subtract(from).multiply(1, 0, 1);
            back = back.lengthSqr() < 1e-4 ? Vec3.ZERO : back.normalize().scale(-.18 * (1 - ghost));
            Vec3 legs = from.add(0, .4, 0).add(back), torso = from.add(0, 1.12, 0).add(back.scale(.6)), head = from.add(0, 1.68, 0).add(back.scale(.3));
            if (c.soft()) {
                c.shell(legs, .2F, .4F, .14F, PI, GOLD, .3F * ghost, .55F, Canvas.PLAIN, 0);
                c.shell(torso, .27F, .36F, .16F, PI, GOLD, .32F * ghost, .55F, Canvas.PLAIN, 0);
                c.shell(head, .19F, .2F, .19F, PI, GOLD, .32F * ghost, .55F, Canvas.PLAIN, 0);
            }
            if (c.glow()) {
                c.shell(torso, .29F, .38F, .18F, PI, HOT, .45F * ghost, 0, Canvas.PLAIN, 0);
                c.shell(legs, .22F, .42F, .16F, PI, HOT, .35F * ghost, 0, Canvas.PLAIN, 0);
                c.shell(head, .21F, .22F, .21F, PI, HOT, .45F * ghost, 0, Canvas.PLAIN, 0);
            }
        }
        if (length < .2) return;
        // The streak: jagged lightning along the path, burning out from where they left.
        float burn = smooth(0, life * .8F, t);
        Vec3 a0 = from.add(0, 1, 0).lerp(to.add(0, 1, 0), burn);
        if (c.glow()) {
            c.bolt(a0, to.add(0, 1, 0), seed, .35F, .09F, AMBER, f * .6F);
            c.bolt(a0, to.add(0, 1, 0), seed, .35F, .035F, HOT, f);
            c.bolt(from.add(0, .4, 0).lerp(to.add(0, .4, 0), burn), to.add(0, .4, 0), seed + 3, .25F, .03F, GOLD, f * .7F);
        }
        if (c.soft()) {
            Vec3 side = new Vec3(-dir.z, 0, dir.x).normalize();
            for (int i = 0; i < 6; i++) streak(c, from, dir.normalize(), side, seed, i, t + 2, .3F, life + 2, WIND, f * .5F);
        }
    }

    /** A Lightning Round strike landing: a flash on the struck body and a ring across the blow, sparks thrown off it. */
    static void roundHit(Canvas c, Active a, float t) {
        Vec3 at = a.origin(), from = a.target();
        float life = a.piece().ticks, h = Math.max(.6F, a.scale()), f = Mth.clamp((life - t) / 5, 0, 1);
        Vec3 axis = at.subtract(from);
        axis = axis.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : axis.normalize();
        float k = smooth(0, 6, t);
        if (c.glow()) {
            if (t < 3) c.glow(at, .7F * h, HOT, .9F * (1 - t / 3));
            c.ring(at, axis, .2F + .9F * k * h, .06F, 0, TWO_PI, GOLD, f * (1 - k));
            c.ring(at, axis, .15F + .7F * k * h, .025F, 0, TWO_PI, HOT, f * (1 - k));
            for (int i = 0; i < 8; i++) {
                float ang = hash(a.seed() + 50, i) * TWO_PI;
                Vec3 up = Math.abs(axis.y) > .9 ? new Vec3(1, 0, 0) : new Vec3(0, 1, 0);
                Vec3 u = axis.cross(up).normalize(), v = axis.cross(u).normalize();
                Vec3 d = u.scale(cos(ang)).add(v.scale(sin(ang))).add(axis.scale(.6)).normalize();
                Vec3 p = at.add(d.scale(.3 + 1.2 * k));
                c.line(p, p.add(d.scale(.35)), .03F, i % 2 == 0 ? HOT : GOLD, 0, f * (1 - k));
            }
        }
    }

    /** One streak of the air rushing on: it runs ahead, spreads and fades. */
    private static void streak(Canvas c, Vec3 o, Vec3 dir, Vec3 side, int seed, int i, float t, float s, float life, float[] col, float alpha) {
        float lat = (hash(seed, i + 200) - 0.5F) * 2.4F, h = 0.2F + hash(seed, i + 220) * 1.9F, pace = 0.8F + hash(seed, i + 240) * 0.5F;
        float head = (2 + 6 * s) * pace * (1 - (float) Math.exp(-t / 6)) + 0.5F, tail = Math.max(0, head - 2.6F * (1 - t / life) - 0.3F);
        int n = 8;
        Vec3[] p = new Vec3[n + 1];
        for (int k = 0; k <= n; k++) {
            float d = tail + (head - tail) * k / n;
            p[k] = o.add(dir.scale(d)).add(side.scale(lat * (1 + d * 0.12))).add(0, h + d * 0.03, 0);
        }
        c.ribbon(p, 0.05F, col, 0, alpha);
    }

    // ------------------------------------------------------------------
    // Outrunning the last minute
    // ------------------------------------------------------------------

    private static Vec3 heading(SpeedOverrunClient.State s, Entity e) {
        if (s.path.size() >= 2) {
            List<Vec3> path = new ArrayList<>(s.path);
            Vec3 d = path.getLast().subtract(path.get(Math.max(0, path.size() - 4))).multiply(1, 0, 1);
            if (d.lengthSqr() > 1e-4) return d.normalize();
        }
        Vec3 look = e.getLookAngle().multiply(1, 0, 1);
        return look.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : look.normalize();
    }

    /**
     * The wake and the breach. The wake: time smearing round the runner, violet and gold streams along the path
     * just run, a clock face at their feet turning backward faster and faster, and (when it is strong) rings in
     * the air ahead rushing at them. The breach: a ring of light opening in the air ahead with the clock's marks
     * on it, hands spinning backward, a tunnel of rings going down into it and the air streaming in; it comes on
     * toward the runner until they pass through it.
     */
    private static void overrun(Canvas c, SpeedOverrunClient.State s, long now) {
        if (!c.glow() && !c.soft()) return;
        Entity e = c.level.getEntity(s.entity);
        if (e == null) return;
        float w = s.wake(c.partial), b = s.breach(now, c.partial);
        float k = smooth(0.25F, 0.85F, w);
        if (k <= 0.01F && b < 0) return;
        Vec3 at = e.getPosition(c.partial), dir = heading(s, e), side = new Vec3(-dir.z, 0, dir.x);
        float time = now % 24000 + c.partial;
        if (c.glow()) {
            List<Vec3> path = new ArrayList<>(s.path);
            path.add(at);
            int n = path.size();
            if (n >= 3) for (int strand = 0; strand < 3; strand++) {
                double[] x = new double[n], y = new double[n], z = new double[n];
                float[] a = new float[n], wd = new float[n];
                for (int i = 0; i < n; i++) {
                    float q = i / (float) (n - 1), twist = i * 0.6F + time * 0.5F + strand * 2.1F;
                    Vec3 p = path.get(i);
                    Vec3 next = path.get(Math.min(n - 1, i + 1)), prev = path.get(Math.max(0, i - 1));
                    Vec3 d = next.subtract(prev).multiply(1, 0, 1);
                    Vec3 sd = d.lengthSqr() < 1e-6 ? side : new Vec3(-d.z, 0, d.x).normalize();
                    x[i] = p.x + sd.x * sin(twist) * 0.45; y[i] = p.y + 0.5 + strand * 0.5 + cos(twist) * 0.2; z[i] = p.z + sd.z * sin(twist) * 0.45;
                    // Faded where it passes the camera, so the runner's own view is not striped by it.
                    double dx = x[i] - c.cx, dy = y[i] - c.cy, dz = z[i] - c.cz;
                    float clear = Mth.clamp(((float) Math.sqrt(dx * dx + dy * dy + dz * dz) - 1.2F) / 2.5F, 0, 1);
                    a[i] = 0.85F * k * q * q * clear; wd[i] = 0.08F + 0.12F * q;
                }
                c.ribbon(x, y, z, a, wd, strand == 1 ? GOLD : strand == 0 ? VIOLET : PALE);
            }
            // The clock at their feet, turning backward.
            Vec3 foot = at.add(0, 0.08, 0);
            float turn = -time * (0.05F + 0.25F * k);
            c.ring(foot, 1.3F, 0.08F, VIOLET, 0.5F * k);
            c.ring(foot, 1.6F, 0.25F, DEEP, 0.25F * k);
            for (int m = 0; m < 12; m++) c.spoke(foot, UP, turn + m * TWO_PI / 12, 1.12F, 1.42F, 0.04F, PALE, 0.6F * k);
            c.spoke(foot, UP, turn * 12, 0, 1.0F, 0.05F, GOLD, 0.7F * k);
            c.spoke(foot, UP, turn, 0, 0.7F, 0.07F, GOLD, 0.7F * k);
            // Glints shed behind, drifting back the way they came.
            for (int g = 0; g < 10 && n > 2; g++) {
                int idx = (int) (hash(s.entity, g) * (n - 1));
                Vec3 p = path.get(idx).add((hash(s.entity, g + 20) - 0.5) * 1.2, 0.3 + hash(s.entity, g + 40) * 1.6, (hash(s.entity, g + 60) - 0.5) * 1.2);
                c.glow(p, 0.16F, g % 2 == 0 ? PALE : GOLD, 0.6F * k);
            }
            // Strong enough, and the air ahead starts to ring.
            float ahead = Mth.clamp((k - 0.55F) / 0.45F, 0, 1);
            if (ahead > 0 && b < 0) for (int j = 0; j < 3; j++) {
                float ph = ((time * 0.06F + j / 3F) % 1);
                Vec3 p = at.add(0, 1.2, 0).add(dir.scale(1 + 7 * (1 - ph)));
                c.ring(p, dir, 1.4F + 1.4F * ph, 0.12F, 0, TWO_PI, j % 2 == 0 ? CYAN : VIOLET, 0.35F * ahead * sin(ph * PI));
            }
        }
        if (b >= 0) breach(c, s, at, dir, side, b, time);
    }

    private static void breach(Canvas c, SpeedOverrunClient.State s, Vec3 at, Vec3 dir, Vec3 side, float b, float time) {
        float q = Mth.clamp(b / SpeedOverrun.BREACH_TICKS, 0, 1);
        float open = smooth(0, 8, b), radius = 2.6F * open * (1 + 0.08F * sin(b * 0.3F));
        Vec3 p = at.add(0, 1.1, 0).add(dir.scale(13 * (1 - q) + 1.2));
        Vec3[] basis = across(dir);
        if (c.soft()) {
            c.disc(p, dir, radius * 1.05F, DEEP, 0.7F * open, 0.1F * open);
            // The air streaming in from round the runner.
            for (int i = 0; i < 14; i++) {
                float lat = (hash(s.entity, i + 600) - 0.5F) * 9, up = hash(s.entity, i + 620) * 3.2F, back = hash(s.entity, i + 640) * 4;
                Vec3 from = at.add(side.scale(lat)).add(0, up, 0).subtract(dir.scale(back));
                Vec3 bend = from.lerp(p, 0.5).add(dir.scale(2));
                Vec3[] pts = new Vec3[10];
                for (int j = 0; j < 10; j++) {
                    float u = j / 9F;
                    pts[j] = from.scale((1 - u) * (1 - u)).add(bend.scale(2 * u * (1 - u))).add(p.scale(u * u));
                }
                c.ribbon(pts, 0.07F, WIND, 0, 0.35F * open);
            }
        }
        if (!c.glow()) return;
        c.glow(p, radius * 1.7F, PALE, 0.2F * open);
        c.glow(p, radius * 0.6F, HOT, 0.3F * q * open);
        c.ring(p, dir, radius, 0.25F, 0, TWO_PI, GOLD, 0.9F * open);
        c.ring(p, dir, radius * 0.78F, 0.1F, 0, TWO_PI, PALE, 0.7F * open);
        c.ring(p, dir, radius * 1.18F, 0.45F, 0, TWO_PI, VIOLET, 0.35F * open);
        float turn = -b * 0.05F;
        for (int m = 0; m < 12; m++) c.spoke(p, dir, turn + m * TWO_PI / 12, radius * 0.84F, radius * 0.98F, 0.06F, HOT, 0.8F * open);
        c.spoke(p, dir, -b * 0.5F, 0, radius * 0.62F, 0.06F, GOLD, 0.85F * open);
        c.spoke(p, dir, -b * 0.04F, 0, radius * 0.42F, 0.09F, GOLD, 0.85F * open);
        // The tunnel down into it, its rings coming up toward you.
        float slide = (b * 0.15F) % 1;
        for (int j = 0; j < 9; j++) {
            float ph = j + 1 - slide;
            c.ring(p.add(dir.scale(ph * 1.6)), dir, radius * (float) Math.pow(0.84, ph), 0.12F, 0, TWO_PI, j % 2 == 0 ? VIOLET : CYAN,
                    0.5F * open * (1 - ph / 10));
        }
        int flick = (int) (b / 2);
        for (int j = 0; j < 2; j++) {
            float a0 = hash(s.entity + flick, j) * TWO_PI, a1 = a0 + 0.5F + hash(s.entity + flick, j + 3) * 0.9F;
            c.bolt(on(p, basis, a0, radius), on(p, basis, a1, radius), s.entity + flick * 5 + j, 0.25F, 0.04F, HOT, 0.8F * open);
        }
    }

    /** Leaving: the runner smeared into the breach, the breach slamming shut in a flash, a ripple of time spreading out. */
    static void depart(Canvas c, Active a, float t) {
        Vec3 o = a.origin(), dir = a.facing(), p = o.add(0, 1.1, 0).add(dir.scale(1.2));
        if (c.glow()) {
            float smear = Mth.clamp(1 - t / 10, 0, 1);
            c.line(o.add(0, 1, 0), o.add(0, 1, 0).add(dir.scale(2 + t * 3)), 0.5F * smear, GOLD, 0.8F * smear, 0);
            c.line(o.add(0, 1, 0), o.add(0, 1, 0).add(dir.scale(1 + t * 2)), 0.15F * smear, HOT, 0.9F * smear, 0);
            float shut = 1 - smooth(0, 9, t), radius = 2.6F * shut;
            if (shut > 0.01F) {
                c.ring(p, dir, radius, 0.25F, 0, TWO_PI, GOLD, 0.9F);
                c.ring(p, dir, radius * 1.18F, 0.45F, 0, TWO_PI, VIOLET, 0.4F);
                for (int m = 0; m < 12; m++) c.spoke(p, dir, -t * 0.3F + m * TWO_PI / 12, radius * 0.84F, radius * 0.98F, 0.06F, HOT, 0.8F);
            }
            float flash = t < 7 ? 0 : Math.max(0, 1 - Math.abs(t - 10) / 4);
            c.glow(p, 6 * flash, HOT, 0.8F * flash);
            if (t >= 8 && t < 18) for (int i = 0; i < 6; i++) {
                float ang = i * TWO_PI / 6 + a.seed();
                c.bolt(p, p.add(cos(ang) * 4, (hash(a.seed(), i) - 0.5) * 3, sin(ang) * 4), a.seed() + i + (int) t, 0.5F, 0.05F, PALE, 0.8F * (1 - (t - 8) / 10));
            }
        }
        if (c.soft() && t > 8) {
            float k = smooth(8, 42, t), r = 1 + k * 9;
            c.shell(p, r, r * 0.7F, r, PI, VIOLET, 0.35F * (1 - k), 0.05F, Canvas.PLAIN, 0);
        }
    }

    /**
     * Arriving a minute ago: a column of light, a flash, a ring of wind on the ground and ripples of time
     * spreading, lightning across the ground, light drawn in, and a clock face under the runner whose hands
     * spin backward and wind down to rest before it fades.
     */
    static void arrive(Canvas c, Active a, float t) {
        float life = a.piece().ticks;
        Vec3 o = a.origin();
        int seed = a.seed();
        if (c.glow()) {
            float beam = Mth.clamp(1 - t / 12, 0, 1);
            c.line(o, o.add(0, 14, 0), 1.2F * beam, PALE, 0.9F * beam, 0);
            c.line(o, o.add(0, 10, 0), 0.35F * beam, GOLD, beam, 0);
            c.glow(o.add(0, 1, 0), 4 * Mth.clamp(1 - t / 8, 0, 1), HOT, 0.8F * Mth.clamp(1 - t / 8, 0, 1));
            float shock = Mth.clamp(1 - t / 16, 0, 1);
            c.ring(o.add(0, 0.1, 0), 1 + t * 0.9F, 0.5F, WIND, 0.6F * shock);
            if (t < 14) for (int i = 0; i < 8; i++) {
                float ang = i * TWO_PI / 8 + hash(seed, i), reach = 3 + hash(seed, i + 10) * 2.5F;
                c.bolt(o.add(0, 0.12, 0), o.add(sin(ang) * reach, 0.12, cos(ang) * reach), seed + i + (int) (t / 2) * 9, 0.4F, 0.045F, GOLD, 0.9F * (1 - t / 14));
            }
            float dial = Mth.clamp(t / 6, 0, 1) * Mth.clamp((life - t) / 30, 0, 1);
            if (dial > 0.01F) {
                Vec3 face = o.add(0, 0.07, 0);
                c.ring(face, 2.4F, 0.1F, GOLD, 0.75F * dial);
                c.ring(face, 2.0F, 0.05F, PALE, 0.45F * dial);
                c.ring(face, 2.8F, 0.35F, VIOLET, 0.25F * dial);
                for (int m = 0; m < 12; m++) c.spoke(face, UP, m * TWO_PI / 12, 2.05F, 2.35F, m % 3 == 0 ? 0.07F : 0.04F, PALE, 0.8F * dial);
                // Spun back hard, winding down to rest.
                float wound = 1 - (float) Math.exp(-t / 16);
                float hour = 1.3F - wound * TWO_PI, minute = 0.4F - wound * TWO_PI * 12;
                c.spoke(face, UP, minute, 0, 1.75F, 0.07F, GOLD, 0.9F * dial);
                c.spoke(face, UP, hour, 0, 1.1F, 0.11F, GOLD, 0.9F * dial);
                c.glow(face.add(0, 0.05, 0), 0.4F, HOT, 0.6F * dial);
            }
            float coil = Mth.clamp(1 - t / 60, 0, 1);
            for (int k = 0; k < 2; k++) c.helix(o, 3.2F, 1.5F, 0.4F, 2.2F, t * 0.3F + k * PI, 0.08F, k == 0 ? VIOLET : GOLD, 0.7F * coil, 32);
            for (int m = 0; m < 18; m++) {
                float start = hash(seed, m + 30) * 10, q = Mth.clamp((t - start) / 30, 0, 1);
                if (q <= 0 || q >= 1) continue;
                float ang = hash(seed, m + 50) * TWO_PI + q * 2.5F, rr = 6 * (1 - q * q);
                Vec3 mote = o.add(sin(ang) * rr, 1 + (hash(seed, m + 70) * 3 - 1) * (1 - q), cos(ang) * rr);
                c.glow(mote, 0.2F, m % 2 == 0 ? PALE : GOLD, 0.8F * sin(q * PI));
            }
        }
        if (c.soft()) {
            for (int k = 0; k < 2; k++) {
                float q = smooth(k * 6, k * 6 + 34, t), r = 0.5F + q * 8;
                if (q > 0 && q < 1) c.shell(o.add(0, 1, 0), r, r * 0.6F, r, PI, k == 0 ? VIOLET : CYAN, 0.3F * (1 - q), 0.05F, Canvas.PLAIN, 0);
            }
        }
    }

    // ------------------------------------------------------------------
    // Ultimates (speed/SpeedUltimates)
    // ------------------------------------------------------------------

    /** A line of light in three layers: a wide amber halo, the gold body and a hot core. */
    private static void triple(Canvas c, Vec3[] points, float width, float alpha) {
        if (!c.glow() || alpha <= .01F) return;
        c.ribbon(points, width * 2.6F, AMBER, alpha * .3F, alpha * .3F);
        c.ribbon(points, width, GOLD, alpha * .85F, alpha * .85F);
        c.ribbon(points, width * .32F, HOT, alpha, alpha);
    }

    /**
     * Around the World, the whole sequence ({@code speed/SpeedUltimates.AroundTheWorld}'s beats): the dash and the jab,
     * the foe hanging in slowed time with sand standing still round it, a bolt out to the horizon, a ring of gold
     * lightning racing once round the whole horizon, the sonic boom of the return, lightning crawling up the arm as the
     * fist winds, the uppercut's column, the spiral run up the air, and the slam's crater.
     */
    static void world(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a)) return;
        Entity runner = a.bound(c), foe = UltArt.foe(c, a);
        Vec3 base = a.target(), facing = a.facing(), side = UltArt.side(facing);
        int seed = a.seed() * 31 + 5;
        float fh = foe != null ? foe.getBbHeight() : 1.8F;
        Vec3 foeAt = foe != null ? foe.getPosition(c.partial) : base.add(0, SpeedUltimates.AroundTheWorld.height(t), 0);
        Vec3 chest = foeAt.add(0, fh * .62, 0);
        Vec3 front = base.subtract(facing.scale(1.4));
        // The dash in: a low gold streak from where they stood.
        float dash = UltArt.window(t, 0, SpeedUltimates.AroundTheWorld.JAB + 8, 1, 6);
        if (dash > 0) triple(c, new Vec3[]{a.origin().add(0, .9, 0), front.add(0, .9, 0)}, .12F, dash);
        // The jab: a flash on the face and a ring across the blow.
        int jab = SpeedUltimates.AroundTheWorld.JAB;
        if (t >= jab && t < jab + 8 && c.glow()) {
            float k = smooth(jab, jab + 6, t), f = 1 - k;
            Vec3 face = foeAt.add(0, fh * .85, 0);
            c.glow(face, .8F * f, HOT, f);
            c.ring(face, facing, .2F + 1.1F * k, .06F, 0, TWO_PI, GOLD, f);
            c.ring(face, facing, .15F + .8F * k, .025F, 0, TWO_PI, HOT, f);
        }
        // Slowed time round the foe: a faint amber bubble and sand that hangs in the air, barely falling.
        float slow = UltArt.window(t, jab, SpeedUltimates.AroundTheWorld.UPPER + 2, 4, 6);
        if (slow > 0) {
            if (c.soft()) c.shell(chest, 2.6F, 2.2F, 2.6F, PI, AMBER, .045F * slow, .15F, Canvas.PLAIN, 0);
            if (c.glow()) {
                int motes = UltArt.minimal() ? 10 : 30;
                for (int i = 0; i < motes; i++) {
                    float ang = hash(seed, i) * TWO_PI, r = .6F + hash(seed, i + 40) * 2.2F;
                    float drift = (t - jab) * .004F * (hash(seed, i + 80) + .3F);
                    Vec3 p = base.add(cos(ang) * r, .2 + hash(seed, i + 120) * 2.6 - drift, sin(ang) * r);
                    c.glow(p, .05F + .04F * hash(seed, i + 160), i % 3 == 0 ? HOT : GOLD, .7F * slow);
                }
            }
        }
        // Gone: a bolt out to the horizon.
        int leave = SpeedUltimates.AroundTheWorld.LEAVE;
        float out = UltArt.window(t, leave, leave + 14, 1, 10);
        if (out > 0 && c.glow()) {
            Vec3 from = front.add(0, 1, 0), to = base.add(facing.scale(-SpeedUltimates.AroundTheWorld.LAP_RADIUS)).add(0, 4, 0);
            Vec3 head = from.lerp(to, smooth(leave, leave + 4, t));
            c.bolt(from, head, seed + 1, 1.2F, .18F, AMBER, out * .5F);
            c.bolt(from, head, seed + 1, 1.2F, .06F, HOT, out);
            c.glow(from, 1.4F * (1 - smooth(leave, leave + 4, t)), HOT, out);
        }
        lap(c, a, t, base, facing, seed);
        // The return: a sonic boom where they arrive, and dust thrown out in a ring.
        int arrive = SpeedUltimates.AroundTheWorld.ARRIVE;
        float boom = UltArt.window(t, arrive, arrive + 14, 1, 10);
        if (boom > 0) {
            float k = smooth(arrive, arrive + 10, t);
            if (c.glow()) for (int i = 0; i < 4; i++)
                c.ring(front.add(0, 1, 0).subtract(facing.scale(i * .8 * k)), facing, (.6F + i * .5F) * (.4F + k), .05F, 0, TWO_PI, i < 2 ? HOT : WIND, boom * (.9F - i * .15F));
            if (c.soft()) for (int i = 0; i < 8; i++) {
                float ang = i * TWO_PI / 8 + hash(seed, i + 300);
                Vec3 p = front.add(cos(ang) * (.6 + 2.4 * k), .3 + .2 * k, sin(ang) * (.6 + 2.4 * k));
                c.cloud(p, .5F + .4F * k, .35F, .5F + .4F * k, i, ang, .45F * boom, Shades.smoke(c, DUST, 0));
            }
        }
        // The wind-up: lightning crawling up the striking arm, a ball of it gathering in the fist.
        int upper = SpeedUltimates.AroundTheWorld.UPPER;
        float wind = UltArt.window(t, arrive + 2, upper + 2, 4, 2);
        if (wind > 0 && runner != null && c.glow()) {
            Vec3 fist = UltArt.hand(runner, c.partial, 1, .55);
            Vec3 shoulder = runner.getPosition(c.partial).add(0, 1.4, 0);
            float grow = smooth(arrive + 2, upper, t);
            for (int i = 0; i < 4; i++) {
                int s = seed + (int) t * 7 + i;
                c.bolt(shoulder.add(side.scale(.2)), fist, s, .2F, .025F, GOLD, wind * .9F);
                Vec3 off = new Vec3(hash(s, 1) - .5, hash(s, 2) - .5, hash(s, 3) - .5).scale(.9 * grow);
                c.bolt(fist, fist.add(off), s + 9, .15F, .02F, HOT, wind);
            }
            c.glow(fist, .25F + .45F * grow, GOLD, wind * .8F);
            c.glow(fist, .1F + .2F * grow, HOT, wind);
        }
        // The uppercut: a flash under the chin, a ring, and a column of gold where the foe went up.
        float up = UltArt.window(t, upper, upper + 16, 1, 10);
        if (up > 0 && c.glow()) {
            float k = smooth(upper, upper + 6, t);
            Vec3 chin = base.add(0, fh * .8 + SpeedUltimates.AroundTheWorld.height(Math.min(t, upper + 1)), 0);
            c.glow(chin, 1.2F * (1 - k), HOT, up);
            c.ring(chin, UP, .3F + 1.6F * k, .07F, 0, TWO_PI, GOLD, up * (1 - k));
            triple(c, new Vec3[]{base.add(0, .2, 0), foeAt.add(0, fh * .5, 0)}, .16F, up * .8F);
        }
        // The climb: a spiral trail of lightning run up the air round the foe's column, after the runner.
        int climbEnd = SpeedUltimates.AroundTheWorld.CLIMB_END;
        float climb = UltArt.window(t, upper, climbEnd + 12, 1, 10);
        if (climb > 0) {
            float k = smooth(upper, climbEnd, t);
            int n = 32;
            Vec3[] p = new Vec3[n + 1];
            for (int i = 0; i <= n; i++) p[i] = SpeedUltimates.AroundTheWorld.climb(base, facing, k * i / n).add(0, .9, 0);
            triple(c, p, .09F, climb);
            if (c.glow() && k < 1) c.bolt(p[Math.max(0, n - 4)], p[n], seed + (int) t, .3F, .04F, HOT, climb);
        }
        // The slam: a streak down to the ground, then the crater.
        int slam = SpeedUltimates.AroundTheWorld.SLAM, landed = SpeedUltimates.AroundTheWorld.LANDED;
        float drop = UltArt.window(t, slam, landed + 6, 1, 5);
        if (drop > 0 && c.glow()) {
            Vec3 top = base.add(0, SpeedUltimates.AroundTheWorld.THROW + 2, 0);
            c.bolt(top, foeAt.add(0, fh * .5, 0), seed + 7, .5F, .12F, AMBER, drop * .5F);
            c.bolt(top, foeAt.add(0, fh * .5, 0), seed + 7, .5F, .04F, HOT, drop);
        }
        crater(c, base, facing, t - landed, a.piece().ticks - landed, seed);
    }

    /** The lap: a ring of gold lightning racing once round the whole horizon, then fading where it ran. */
    private static void lap(Canvas c, Active a, float t, Vec3 base, Vec3 facing, int seed) {
        int lap = SpeedUltimates.AroundTheWorld.LAP, end = SpeedUltimates.AroundTheWorld.LAP_END;
        if (t < lap || t > end + 12) return;
        float k = Mth.clamp((t - lap) / (end - lap), 0, 1), after = 1 - smooth(end, end + 12, t);
        double r = SpeedUltimates.AroundTheWorld.LAP_RADIUS, start = Math.atan2(-facing.z, -facing.x);
        // The head runs once round; the trail behind it is a third of the way round, all of it once the lap closes.
        // The whole way it has run stays lit, so the lap closes into a burning ring round the world.
        double head = start + k * Math.PI * 2, tail = start;
        int n = UltArt.minimal() ? 24 : 64;
        Vec3[] p = new Vec3[n + 1];
        float[] alpha = new float[n + 1], width = new float[n + 1];
        for (int i = 0; i <= n; i++) {
            double ang = tail + (head - tail) * i / n;
            double rise = 4 + 5 * Math.sin(ang * 3 + seed % 7) + 3 * Math.sin(ang * 7 + 1.3);
            p[i] = base.add(Math.cos(ang) * r, rise, Math.sin(ang) * r);
            float along = i / (float) n;
            float near = (float) Math.min(1, (head - (tail + (head - tail) * i / n)) / 1.2);
            alpha[i] = after * (t > end ? .85F : .55F + .45F * (1 - near));
            width[i] = 1.4F + 1.2F * (1 - near);
        }
        if (c.glow()) {
            float[] halo = new float[n + 1], body = new float[n + 1], core = new float[n + 1];
            for (int i = 0; i <= n; i++) { halo[i] = width[i] * 3; body[i] = width[i]; core[i] = width[i] * .3F; }
            float[] a1 = alpha.clone(), a2 = alpha.clone();
            for (int i = 0; i <= n; i++) a1[i] *= .3F;
            c.ribbon(p, halo, AMBER, a1);
            c.ribbon(p, body, GOLD, alpha);
            c.ribbon(p, core, HOT, a2);
            if (t <= end) {
                Vec3 h = p[n];
                c.glow(h, 11, GOLD, .7F);
                c.glow(h, 4.5F, HOT, 1);
                for (int i = 0; i < 4; i++) c.bolt(p[Math.max(0, n - 6)], h.add((hash(seed, i + (int) t) - .5) * 10, hash(seed, i + 9) * 8, (hash(seed, i + 17) - .5) * 10),
                        seed + (int) t * 3 + i, 2.6F, .45F, HOT, .9F);
                // Lightning thrown down to the ground where the head passes.
                for (int i = 0; i < 2; i++) c.bolt(h, h.add((hash(seed, i + 30 + (int) t) - .5) * 6, -9, (hash(seed, i + 40 + (int) t) - .5) * 6),
                        seed + (int) t * 5 + i, 1.8F, .3F, GOLD, .8F);
            }
        }
        // Dust thrown up where the head passes.
        if (c.soft() && t <= end && !UltArt.minimal()) {
            Vec3 h = p[n];
            for (int i = 0; i < 4; i++)
                c.cloud(h.add(0, -3 - i, 0).subtract(new Vec3(Math.cos(head + Math.PI / 2), 0, Math.sin(head + Math.PI / 2)).scale(i * 3)),
                        4 + i, 2.5F, 4 + i, i, (float) head, .4F * (1 - i / 4F), Shades.smoke(c, DUST, 0));
        }
    }

    /** The slam's crater, {@code age} ticks after it lands: a scorched floor, dark cracks, gold rings and a ring of dust. */
    private static void crater(Canvas c, Vec3 at, Vec3 facing, float age, float life, int seed) {
        if (age < 0) return;
        float f = Canvas.fade(age, life, 0, 12), k = smooth(0, 8, age);
        Vec3 floor = at.add(0, .04, 0);
        if (c.soft()) {
            c.disc(floor, UP, 1.2F + 1.6F * k, SOOT, .6F * f, .0F);
            for (int i = 0; i < 9; i++) {
                float ang = i * TWO_PI / 9 + hash(seed, i + 500) * .6F, len = (1.6F + 2.2F * hash(seed, i + 520)) * k;
                Vec3[] p = new Vec3[5];
                for (int j = 0; j < 5; j++) {
                    float d = len * j / 4, wob = (hash(seed, i * 5 + j + 540) - .5F) * .5F;
                    p[j] = floor.add(cos(ang + wob * j * .3F) * d, .01, sin(ang + wob * j * .3F) * d);
                }
                c.ribbon(p, .06F, SOOT, .8F * f, .1F * f);
            }
            for (int i = 0; i < (UltArt.minimal() ? 4 : 10); i++) {
                float ang = i * TWO_PI / 10 + hash(seed, i + 600);
                double d = 1 + 3.8 * (1 - Math.exp(-age / 7));
                c.cloud(floor.add(cos(ang) * d, .4 + age * .02, sin(ang) * d), .9F + age * .03F, .55F, .9F + age * .03F, i, ang,
                        .5F * f * (1 - smooth(10, life, age) * .6F), Shades.smoke(c, DUST, 0));
            }
        }
        if (c.glow()) {
            float ring = smooth(0, 10, age), gone = 1 - smooth(4, 16, age);
            c.ring(floor.add(0, .1, 0), UP, .5F + 6F * ring, .25F, 0, TWO_PI, AMBER, gone * .35F);
            c.ring(floor.add(0, .1, 0), UP, .5F + 6F * ring, .08F, 0, TWO_PI, HOT, gone);
            c.glow(at.add(0, .6, 0), 2.5F * (1 - smooth(0, 5, age)), HOT, 1 - smooth(0, 5, age));
            // Two scorched skid marks where the runner came down.
            Vec3 s = UltArt.side(facing).scale(.18);
            Vec3 a0 = at.subtract(facing.scale(2.2)).add(0, .03, 0), a1 = at.subtract(facing.scale(.9)).add(0, .03, 0);
            c.line(a0.add(s), a1.add(s), .05F, AMBER, .5F * f, .2F * f);
            c.line(a0.subtract(s), a1.subtract(s), .05F, AMBER, .5F * f, .2F * f);
        }
    }

    /**
     * Between Heartbeats, one second of it (re-sent each second; the second in the seed, 0 the start): a heartbeat ring
     * across the ground and sand hanging round the speedster. The first second is the vibration and the split: a tight
     * gold shimmer round the body that trembles faster and faster (the body itself blurs into real afterimages side to
     * side, {@code SpeedIllusions}), then at {@code SPLIT} a flash at the chest, three gold streaks tearing outward and a
     * ring thrown across the ground as the illusions come loose. The illusions themselves are the speedster's own body
     * (a {@code ShapeDecoy}), never figures of light.
     */
    static void heart(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a)) return;
        Entity body = a.bound(c);
        Vec3 feet = body != null ? body.getPosition(c.partial) : a.origin();
        int second = a.seed();
        boolean last = second >= SpeedUltimates.BetweenHeartbeats.TICKS / 20 - 1;
        float f = Mth.clamp(t / 2, 0, 1) * (last ? 1 - smooth(10, 22, t) : Mth.clamp((a.piece().ticks - t) / 2 + .3F, 0, 1));
        float beat = smooth(0, 10, t);
        if (c.glow()) {
            c.ring(feet.add(0, .06, 0), UP, .4F + 3.4F * beat, .14F, 0, TWO_PI, AMBER, f * .3F * (1 - beat));
            c.ring(feet.add(0, .06, 0), UP, .4F + 3.4F * beat, .04F, 0, TWO_PI, HOT, f * (1 - beat));
            int motes = UltArt.minimal() ? 6 : 18;
            for (int i = 0; i < motes; i++) {
                float ang = hash(second * 7 + 3, i) * TWO_PI, r = .8F + hash(i, 40) * 1.8F;
                Vec3 p = feet.add(cos(ang) * r, .3 + hash(i, 60) * 2.2 - t * .003, sin(ang) * r);
                c.glow(p, .05F, i % 3 == 0 ? HOT : GOLD, .65F * f);
            }
        }
        if (second != 0) return;
        int split = SpeedUltimates.BetweenHeartbeats.SPLIT;
        // The vibration: a shimmer hugging the body, trembling faster as it builds, gone at the split.
        float shiver = smooth(0, split - 4, t) * (1 - smooth(split - 1, split + 2, t));
        if (shiver > 0 && c.glow()) {
            float clock = c.time();
            for (int k = 0; k < 3; k++) {
                double y = .35 + k * .6;
                float wob = (float) Math.sin(clock * (2.4F + t * .25F) + k * 2.1F) * .07F * shiver;
                Vec3 at = feet.add(wob, y, -wob * .6);
                float r = .42F + .04F * k + Math.abs(wob);
                c.ring(at, UP, r, .09F, 0, TWO_PI, AMBER, .25F * shiver * f);
                c.ring(at, UP, r, .025F, 0, TWO_PI, HOT, .7F * shiver * f);
            }
            c.glow(feet.add(0, 1.1, 0), .9F + .3F * shiver, GOLD, .25F * shiver);
        }
        // The split: a flash at the chest, three streaks tearing outward, and a ring thrown across the ground.
        float burst = t - split;
        if (burst >= 0 && burst < 12) {
            float k = smooth(0, 6, burst), gone = 1 - smooth(3, 12, burst);
            float yaw = body instanceof net.minecraft.world.entity.LivingEntity living ? living.yBodyRot * Mth.DEG_TO_RAD : 0;
            if (c.glow()) {
                c.glow(feet.add(0, 1.1, 0), 1.6F * (1 - smooth(0, 4, burst)), HOT, 1 - smooth(0, 4, burst));
                c.ring(feet.add(0, .08, 0), UP, .5F + 4.5F * k, .18F, 0, TWO_PI, AMBER, .35F * gone);
                c.ring(feet.add(0, .08, 0), UP, .5F + 4.5F * k, .05F, 0, TWO_PI, HOT, gone);
            }
            for (int i = 0; i < SpeedUltimates.BetweenHeartbeats.ILLUSIONS; i++) {
                float ang = yaw + PI / 2 + i * TWO_PI / SpeedUltimates.BetweenHeartbeats.ILLUSIONS;
                Vec3 out = new Vec3(cos(ang), 0, sin(ang));
                Vec3 from = feet.add(0, .9, 0), to = from.add(out.scale(.4 + 3.2 * k));
                triple(c, new Vec3[]{from.add(out.scale(.4 * k)), from.lerp(to, .5).add(0, .25 * (1 - k), 0), to}, .08F, gone);
            }
        }
        if (c.glow()) {
            float k = smooth(0, 8, t);
            c.shell(feet.add(0, 1, 0), .5F + 3 * k, .5F + 2.4F * k, .5F + 3 * k, PI, AMBER, .3F * (1 - k), 0, Canvas.PLAIN, 0);
        }
    }

    /**
     * One beat of a speedster's Ultimate: a sidestep (seed 0) is a low streak to where they went (the afterimage left
     * standing is their own body, from {@code SPEED_DODGE}); a shot plucked out of the air (seed 1) is a quick flick of
     * gold to the hand; a blow (seed 2) is a streak from the striker (an illusion, an afterimage) into the one it hits,
     * with a ring where it lands.
     */
    static void dodge(Canvas c, Active a, float t) {
        Vec3 from = a.origin(), to = a.target();
        float life = a.piece().ticks, f = Canvas.fade(t, life, 0, 8);
        switch (a.seed()) {
            case 0 -> {
                triple(c, new Vec3[]{from.add(0, .5, 0), to.add(0, .5, 0)}, .06F, f * (1 - smooth(0, 8, t)));
            }
            case 1 -> {
                if (!c.glow()) return;
                Vec3 head = from.lerp(to, smooth(0, 4, t));
                c.line(from, head, .03F, GOLD, f * .4F, f);
                c.glow(from, .3F * (1 - smooth(0, 4, t)), HOT, f);
            }
            default -> {
                if (!c.glow()) return;
                float k = smooth(0, 3, t);
                Vec3 head = from.add(0, 1, 0).lerp(to, k);
                c.bolt(from.add(0, 1, 0), head, (int) (from.x * 13 + to.z * 7), .3F, .05F, GOLD, f);
                c.bolt(from.add(0, 1, 0), head, (int) (from.x * 13 + to.z * 7), .3F, .02F, HOT, f);
                if (t >= 3) {
                    float r = smooth(3, 10, t);
                    Vec3 axis = to.subtract(from).normalize();
                    c.ring(to, axis, .2F + .8F * r, .04F, 0, TWO_PI, HOT, f * (1 - r));
                }
            }
        }
    }

    /**
     * Rescue Run, one friend (seed their place on the route): a gold lane out to where they stood and back, burning in
     * and cooling, and a glint where they were picked up.
     */
    static void rescue(Canvas c, Active a, float t) {
        if (UltArt.cut(c, a)) return;
        Vec3 home = a.origin().add(0, .6, 0), there = a.target().add(0, .6, 0);
        float life = a.piece().ticks, f = Canvas.fade(t, life, 0, 18);
        Vec3 d = there.subtract(home);
        Vec3 lateral = UltArt.side(d.multiply(1, 0, 1).lengthSqr() < 1e-4 ? new Vec3(0, 0, 1) : d.multiply(1, 0, 1).normalize()).scale(.9);
        int n = 16;
        Vec3[] p = new Vec3[n + 1];
        float run = smooth(0, 5, t);
        for (int i = 0; i <= n; i++) {
            float k = i / (float) n * run, loop = Mth.sin(k * PI);
            float along = k < .5F ? k * 2 : 2 - k * 2;
            p[i] = home.add(d.scale(along)).add(lateral.scale(loop * (k < .5F ? 1 : -1)));
        }
        triple(c, p, .07F, f);
        if (c.glow() && t < 8) c.glow(there, .7F * (1 - t / 8), HOT, f);
    }

    // ------------------------------------------------------------------
    // The tree actives of December 2026 (speed/SpeedActives)
    // ------------------------------------------------------------------

    private static final java.util.Set<com.jayptucker.heroesevolved.styles.Piece> WATCH_ENDS = java.util.EnumSet.of(
            com.jayptucker.heroesevolved.styles.Piece.SPEED_WATCH, com.jayptucker.heroesevolved.styles.Piece.SPEED_CLOSE_CALL);

    /**
     * Special Delivery's carry: a gold lane along the ground from where the foe was seized to where it was dropped,
     * burning out from the tail, a pale wake at its body's height and a brief grey afterimage of it left behind. At
     * the drop, a wall (seed 1) answers with a flash, a ring on the wall's face, cracks and chips thrown back; open
     * ground with a flash, a ring on the ground and skid lines.
     */
    static void delivery(Canvas c, Active a, float t) {
        Vec3 from = a.origin(), to = a.target();
        float life = a.piece().ticks, h = Math.max(.5F, a.scale()), f = Canvas.fade(t, life, 0, 10);
        boolean walled = a.seed() == 1;
        Vec3 run = to.subtract(from).multiply(1, 0, 1);
        Vec3 dir = run.lengthSqr() < 1e-4 ? a.facing() : run.normalize(), side = new Vec3(-dir.z, 0, dir.x);
        int seed = (int) (from.x * 31 + from.z * 17);
        // The lane, eaten from the tail; the wake of a body dragged at a run.
        float burn = smooth(0, life * .7F, t);
        if (run.lengthSqr() > .04) {
            Vec3 tail = from.lerp(to, burn);
            triple(c, new Vec3[] {tail.add(0, .3, 0), to.add(0, .3, 0)}, .07F, f);
            if (c.glow()) c.bolt(tail.add(0, h * .55, 0), to.add(0, h * .55, 0), seed, .25F, .025F, HOT, f * (1 - burn));
            if (c.soft()) {
                c.ribbon(new Vec3[] {tail.add(0, h * .6, 0), to.add(0, h * .6, 0)}, .3F * h, WIND, 0, .35F * f * (1 - burn));
                for (int i = 0; i < 5; i++) streak(c, from, dir, side, seed, i, t + 2, .25F, life + 2, WIND, f * .4F);
            }
            // Where it was seized: its outline, grey, gone in a few ticks.
            float ghost = 1 - smooth(0, 8, t);
            if (ghost > .01F) {
                Vec3 body = from.add(0, h * .5, 0).add(dir.scale(.25 * (1 - ghost)));
                if (c.soft()) c.shell(body, .32F, h * .5F, .32F, PI, WIND, .22F * ghost, .5F, Canvas.PLAIN, 0);
                if (c.glow()) c.shell(body, .34F, h * .52F, .34F, PI, GOLD, .25F * ghost, 0, Canvas.PLAIN, 0);
            }
        }
        float k = smooth(0, 7, t);
        if (walled) {
            Vec3 face = to.add(0, h * .5, 0).add(dir.scale(.4)), back = dir.reverse();
            if (c.glow()) {
                if (t < 4) c.glow(face, .9F * h, HOT, .9F * (1 - t / 4));
                c.ring(face, back, .2F + 1.1F * k * h, .07F, 0, TWO_PI, GOLD, f * (1 - k));
                c.ring(face, back, .15F + .8F * k * h, .03F, 0, TWO_PI, HOT, f * (1 - k));
            }
            if (c.soft())
                for (int i = 0; i < 7; i++) {
                    float ang = (i + hash(seed, i) * .6F) / 7 * TWO_PI;
                    c.spoke(face.add(dir.scale(.02)), back, ang, .15F, .45F + .5F * hash(seed, i + 9) * h, .035F, DUST_DARK, .8F * f);
                }
            if (c.solid())
                for (int i = 0; i < 9; i++) {
                    float ang = hash(seed, i + 20) * TWO_PI, s = .5F + hash(seed, i + 40);
                    Vec3 out = back.scale(.8 + .6 * hash(seed, i + 60)).add(side.scale(cos(ang) * .9)).add(0, .6 + sin(ang) * .5, 0);
                    float u = Math.min(t, 14) / 14F;
                    Vec3 p = face.add(out.scale(u * 1.6 * s)).add(0, -1.4 * u * u, 0);
                    float size = .05F + .04F * hash(seed, i + 80);
                    c.box(p, size, size * .7F, size, ang * 2 + t * .3F, t * .2F + i, i, i % 2 == 0 ? DUST : DUST_DARK, Mth.clamp((life - t) / 6, 0, 1));
                }
        } else {
            if (c.glow()) {
                if (t < 3) c.glow(to.add(0, h * .5, 0), .7F * h, HOT, .8F * (1 - t / 3));
                c.ring(to.add(0, .06, 0), UP, .3F + 1.6F * k, .08F, 0, TWO_PI, GOLD, .8F * f * (1 - k));
            }
            if (c.soft())
                for (int i = 0; i < 4; i++) {
                    Vec3 s0 = to.add(side.scale((i - 1.5) * .22)).add(0, .04, 0);
                    c.line(s0.subtract(dir.scale(1.2)), s0.add(dir.scale(.2 + .3 * k)), .05F, DUST, 0, .6F * f);
                }
        }
    }

    /**
     * One of Delayed Reaction's marks: a small gold ring on the struck face with a hot centre, pulsing and tightening
     * while the blow waits to land, and a flash as it is struck. It rides the foe, and goes when the landing comes.
     */
    static void tag(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        if (SetPieceClient.superseded(a, com.jayptucker.heroesevolved.styles.Piece.SPEED_TAG_LAND, c.level.getGameTime())) return;
        float life = a.piece().ticks, h = Math.max(.5F, a.scale()), f = Canvas.fade(t, life, 1, 6);
        Vec3 offset = a.target().subtract(a.origin()), mark = a.at(c).add(offset);
        Vec3 normal = offset.subtract(0, h * .5, 0).multiply(1, 0, 1);
        normal = normal.lengthSqr() < 1e-4 ? new Vec3(0, 0, -1) : normal.normalize();
        if (t < 3) c.glow(mark, .45F, HOT, .9F * (1 - t / 3));
        float pulse = .7F + .3F * sin(c.time() * .7F + a.seed() * 2.1F), tight = smooth(0, 30, t);
        float r = .2F + .04F * a.seed() - .07F * tight;
        Vec3 face = mark.add(normal.scale(.02));
        c.ring(face, normal, r, .035F, 0, TWO_PI, GOLD, f * pulse);
        c.ring(face, normal, r * .55F, .02F, 0, TWO_PI, HOT, f * pulse * (.5F + .5F * tight));
        c.glow(face, .16F, HOT, f * (.4F + .4F * tight));
        // A tick round the ring for each blow it carries.
        for (int i = 0; i < a.seed(); i++)
            c.spoke(face, normal, c.time() * .15F + i * TWO_PI / Math.max(1, a.seed()), r + .03F, r + .11F, .025F, HOT, f * pulse);
    }

    /**
     * Delayed Reaction landing on one foe: a flash on the body, as many rings as blows rippling across the line they
     * came along (one after another, a beat apart), and sparks and chips thrown out the far side.
     */
    static void tagLand(Canvas c, Active a, float t) {
        float life = a.piece().ticks, h = Math.max(.6F, a.scale()), f = Mth.clamp((life - t) / 5, 0, 1);
        int n = Math.max(1, Math.min(3, a.seed()));
        Vec3 at = a.at(c).add(0, h * .5, 0), from = a.target();
        Vec3 axis = at.subtract(from);
        axis = axis.lengthSqr() < 1e-4 ? new Vec3(1, 0, 0) : axis.normalize();
        Vec3 up = Math.abs(axis.y) > .9 ? new Vec3(1, 0, 0) : UP;
        Vec3 u = axis.cross(up).normalize(), v = axis.cross(u).normalize();
        if (c.glow()) {
            if (t < 3) c.glow(at, (.6F + .2F * n) * h, HOT, .95F * (1 - t / 3));
            for (int i = 0; i < n; i++) {
                float k = smooth(i * 1.5F, i * 1.5F + 6, t);
                if (k <= 0 || k >= 1) continue;
                Vec3 o = at.add(axis.scale(.15 * i));
                c.ring(o, axis, .2F + (.8F + .25F * i) * k * h, .06F, 0, TWO_PI, GOLD, f * (1 - k));
                c.ring(o, axis, .15F + (.6F + .2F * i) * k * h, .025F, 0, TWO_PI, HOT, f * (1 - k));
            }
            float k = smooth(0, 6, t);
            for (int i = 0; i < 6 + 3 * n; i++) {
                float ang = hash(a.seed() * 7 + 50, i) * TWO_PI;
                Vec3 d = u.scale(cos(ang)).add(v.scale(sin(ang))).add(axis.scale(.7)).normalize();
                Vec3 p = at.add(d.scale(.3 + 1.3 * k));
                c.line(p, p.add(d.scale(.35)), .03F, i % 2 == 0 ? HOT : GOLD, 0, f * (1 - k));
            }
        }
        if (c.solid() && t < 12)
            for (int i = 0; i < 2 + 2 * n; i++) {
                float ang = hash(a.seed() * 7 + 90, i) * TWO_PI, u2 = t / 12;
                Vec3 d = u.scale(cos(ang) * .8).add(v.scale(sin(ang) * .8)).add(axis);
                Vec3 p = at.add(d.scale(u2 * 1.4)).add(0, -u2 * u2, 0);
                c.box(p, .04F, .03F, .04F, ang + t * .4F, t * .3F, i, AMBER, 1 - u2);
            }
    }

    /**
     * Close Call keeping watch: a thin gold ring at the ward's feet with a watch face's ticks, a bright hand sweeping
     * round it, and (when it is cast on a friend, seed 0) a lane drawn out to them from the speedster. Re-sent each
     * second, each sending replacing the last; gone at once when the save comes.
     */
    static void watch(Canvas c, Active a, float t) {
        if (!c.glow()) return;
        if (SetPieceClient.superseded(a, WATCH_ENDS, c.level.getGameTime())) return;
        float life = a.piece().ticks, h = Math.max(.6F, a.scale()), f = Canvas.fade(t, life, a.seed() <= 1 ? 4 : 0, 6);
        Vec3 feet = a.at(c).add(0, .06, 0);
        float r = Math.max(.65F, h * .45F), now = c.time();
        c.ring(feet, UP, r, .03F, 0, TWO_PI, GOLD, .55F * f);
        for (int i = 0; i < 12; i++)
            c.spoke(feet, UP, i * TWO_PI / 12, r + .04F, r + (i % 3 == 0 ? .2F : .1F), .025F, GOLD, .5F * f);
        float hand = now * .12F;
        c.ring(feet, UP, r, .06F, hand, hand + .7F, HOT, .85F * f);
        c.ring(feet, UP, r, .12F, hand - .4F, hand + .7F, AMBER, .25F * f);
        if (a.seed() == 0 && t < 12) {
            Vec3 o = a.origin().add(0, .9, 0), w = feet.add(0, .85, 0);
            float head = smooth(0, 4, t), gone = smooth(4, 12, t);
            triple(c, new Vec3[] {o.lerp(w, gone), o.lerp(w, head)}, .05F, f * (1 - gone));
        }
    }

    /**
     * Close Call's save: the ward's pale afterimage left where the blow was aimed, the blow slashing through it from the
     * threat's side (seed its yaw), the gold lane they were pulled along, bowed outward, and a ring where they land.
     */
    static void closeCall(Canvas c, Active a, float t) {
        Vec3 from = a.origin(), to = a.target();
        float life = a.piece().ticks, h = Math.max(.6F, a.scale()), f = Canvas.fade(t, life, 0, 8);
        float yaw = a.seed() * Mth.DEG_TO_RAD;
        Vec3 threat = new Vec3(cos(yaw), 0, sin(yaw));
        float ghost = 1 - smooth(0, 12, t);
        Vec3 body = from.add(0, h * .5, 0);
        if (ghost > .01F) {
            if (c.soft()) c.shell(body, .33F, h * .5F, .33F, PI, WIND, .3F * ghost, .5F, Canvas.PLAIN, 0);
            if (c.glow()) c.shell(body, .35F, h * .52F, .35F, PI, GOLD, .4F * ghost, 0, Canvas.PLAIN, 0);
        }
        if (c.glow() && t < 7) {
            // The blow that missed: through where they stood, from the threat's side.
            float k = smooth(0, 3, t), gone = smooth(3, 7, t);
            Vec3 s0 = body.add(threat.scale(1.6)).add(0, h * .15, 0), s1 = body.subtract(threat.scale(1.3)).add(0, -h * .1, 0);
            c.line(s0.lerp(s1, gone), s0.lerp(s1, k), .06F, AMBER, .2F * (1 - gone), .7F * (1 - gone));
            c.line(s0.lerp(s1, gone), s0.lerp(s1, k), .02F, HOT, .3F * (1 - gone), 1 - gone);
        }
        Vec3 d = to.subtract(from).multiply(1, 0, 1);
        if (d.lengthSqr() > .25) {
            Vec3 bow = d.normalize().cross(UP).scale(-.35);
            if (bow.dot(threat) > 0) bow = bow.reverse();
            int n = 10;
            Vec3[] p = new Vec3[n + 1];
            float burn = smooth(2, life * .8F, t);
            for (int i = 0; i <= n; i++) {
                float k = burn + (1 - burn) * i / n;
                p[i] = from.lerp(to, k).add(bow.scale(sin(k * PI))).add(0, h * .45, 0);
            }
            triple(c, p, .06F, f);
            if (c.glow()) {
                float k = smooth(0, 8, t);
                if (t < 4) c.glow(to.add(0, h * .5, 0), .6F * h, HOT, .7F * (1 - t / 4));
                c.ring(to.add(0, .06, 0), UP, .3F + 1.2F * k, .06F, 0, TWO_PI, GOLD, .8F * f * (1 - k));
            }
        }
    }

    // ------------------------------------------------------------------
    // Many Doors (combo/ManyDoors)
    // ------------------------------------------------------------------

    /**
     * Many Doors, the speedster's half: a streak of gold as they run into their own door; then from every door round the
     * foe a gold streak to it as the speedsters burst out, a flash and a ring of gold on the face each strikes, and the
     * streak back in; the last time all six land together and a ring of gold runs out along the ground; a streak as
     * they step back out of their own door. Origin the foe's feet when it began, target the speedster's, scale the foe's
     * height, seed its id; the paths are {@code ManyDoors}'.
     */
    static void doorsTrails(Canvas c, Active a, float t) {
        if (c.solid() || !c.glow()) return;
        Vec3 foe = a.origin(), from = a.target();
        Entity body = c.level.getEntity(a.seed());
        float h = Math.max(.6F, a.scale()), width = body != null ? PowerCombos.width(body) : .6F;
        int run = com.jayptucker.heroesevolved.combo.ManyDoors.RUN, in = com.jayptucker.heroesevolved.combo.ManyDoors.IN,
                out = com.jayptucker.heroesevolved.combo.ManyDoors.OUT, back = com.jayptucker.heroesevolved.combo.ManyDoors.BACK,
                land = com.jayptucker.heroesevolved.combo.ManyDoors.LAND;
        float life = a.piece().ticks, f = Math.clamp((life - t) / 6, 0, 1);
        Vec3 chest = foe.add(0, h * .55, 0), door = com.jayptucker.heroesevolved.combo.ManyDoors.mouth(com.jayptucker.heroesevolved.combo.ManyDoors.own(foe, from));
        // Into their own door, and back out of it.
        if (t >= run && t < in + 4) {
            float k = smooth(run, in, t), gone = 1 - smooth(in, in + 4, t);
            Vec3 head = from.add(0, 1, 0).lerp(door, k);
            triple(c, new Vec3[]{from.add(0, 1, 0).lerp(head, .2), from.add(0, 1, 0).lerp(head, .6), head}, .09F, gone * f);
        }
        if (t >= out && t < back + 4) {
            float k = smooth(out, back, t), gone = 1 - smooth(back, back + 4, t);
            Vec3 head = door.lerp(from.add(0, 1, 0), k);
            triple(c, new Vec3[]{door.lerp(head, .2), door.lerp(head, .6), head}, .08F, gone * f);
        }
        for (int i = 0; i < com.jayptucker.heroesevolved.combo.ManyDoors.DOORS; i++) {
            Vec3 spot = com.jayptucker.heroesevolved.combo.ManyDoors.spot(foe, from, i), mouth = com.jayptucker.heroesevolved.combo.ManyDoors.mouth(spot);
            Vec3 dir = foe.subtract(spot).multiply(1, 0, 1).normalize();
            for (int k = 0; k < com.jayptucker.heroesevolved.combo.ManyDoors.STRIKES.length; k++) {
                int strike = com.jayptucker.heroesevolved.combo.ManyDoors.STRIKES[k];
                float since = t - strike;
                if (since < -2 || since > 7) continue;
                Vec3 self = com.jayptucker.heroesevolved.combo.ManyDoors.self(foe, from, width, i, t);
                // The streak behind the speedster out of this door, from the mouth to where they are (or were).
                if (self != null) {
                    Vec3 head = self.add(0, 1, 0);
                    float a0 = since <= 0 ? 1 : 1 - smooth(0, 3, since);
                    triple(c, new Vec3[]{mouth, mouth.lerp(head, .55).add(0, .12, 0), head}, .07F, a0 * f);
                }
                // The strike: a flash and a ring of gold on the struck face.
                if (since >= 0 && since < 6) {
                    float g = smooth(0, 6, since);
                    Vec3 face = chest.subtract(dir.scale(width * .5 + .05));
                    c.ring(face, dir, .2F + .7F * g, .05F, 0, TWO_PI, GOLD, (1 - g) * f);
                    c.ring(face, dir, .15F + .55F * g, .02F, 0, TWO_PI, HOT, (1 - g) * f);
                    if (since < 2) c.glow(face, .3F + .1F * k, HOT, (1 - since / 2) * f);
                }
            }
        }
        // All six at once: a ring of gold out along the ground, and a flash.
        if (t >= land && t < land + 14) {
            float g = smooth(0, 12, t - land);
            c.ring(foe.add(0, .06, 0), UP, .6F + 4F * g, .1F * (1 - g) + .02F, 0, TWO_PI, GOLD, (1 - g) * f);
            c.ring(foe.add(0, .07, 0), UP, .5F + 3.4F * g, .03F, 0, TWO_PI, HOT, (1 - g) * f);
            if (t < land + 3) c.glow(chest, 1.2F * (1 - (t - land) / 3) + .2F, HOT, f * (1 - (t - land) / 3));
            int n = 10;
            for (int s = 0; s < n; s++) {
                float ang = s * TWO_PI / n + hash(a.seed(), s) * .4F, len = 1.2F + 1.6F * g;
                Vec3 p0 = chest.add(cos(ang) * (.4 + g * 1.4), -.2 + hash(a.seed(), s + 9) * .5, sin(ang) * (.4 + g * 1.4));
                Vec3 p1 = p0.add(cos(ang) * len * .4, .05, sin(ang) * len * .4);
                c.line(p0, p1, .05F, GOLD, 0, (1 - g) * f);
            }
        }
    }

    private static final float[] WHIRL_AIR = rgb(0xE6ECF0), WHIRL_DUST = rgb(0xB8A88C);

    /** A ribbon that fades out along its length: full at the first point, nothing at the last. */
    private static void ribbonFading(Canvas c, Vec3[] pts, float width, float[] col, float alpha) {
        int half = pts.length / 2;
        c.ribbon(java.util.Arrays.copyOfRange(pts, 0, half + 1), width, col, alpha, alpha * .7F);
        c.ribbon(java.util.Arrays.copyOfRange(pts, half, pts.length), width, col, alpha * .7F, 0);
    }

    /**
     * Firewhirl, the speedster's half ({@code combo/Firewhirl}): gold trails round the ring behind the speedster (who is
     * drawn running it by BodyCopies), growing longer as they speed up; the wind standing up off the ring into a funnel
     * of pale streaks on the shared tornado's shape, dust dragged round its foot; then it unwinds after the fling.
     * Origin the foe's feet, target where the speedster stood, seed the foe's id.
     */
    static void whirlWind(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Vec3 feet = a.origin(), from = a.target();
        Entity body = c.level.getEntity(a.seed());
        float width = body != null ? PowerCombos.width(body) : .6F;
        double ring = com.jayptucker.heroesevolved.combo.Firewhirl.ring(width);
        int run = com.jayptucker.heroesevolved.combo.Firewhirl.RUN, onRing = com.jayptucker.heroesevolved.combo.Firewhirl.ON_RING,
                wind = com.jayptucker.heroesevolved.combo.Firewhirl.WIND, feed = com.jayptucker.heroesevolved.combo.Firewhirl.FEED,
                land = com.jayptucker.heroesevolved.combo.Firewhirl.LAND, back = com.jayptucker.heroesevolved.combo.Firewhirl.BACK;
        float life = a.piece().ticks, f = Math.clamp((life - t) / 8, 0, 1);
        // The trails behind the runner: the last stretch of their path, a third of a turn at full speed.
        if (t >= run && t < back + 3) {
            int n = 16;
            float span = t < onRing ? 1.5F : 2.4F, gone = 1 - smooth(back, back + 3, t);
            for (int lane = 0; lane < 3; lane++) {
                Vec3[] pts = new Vec3[n];
                for (int i = 0; i < n; i++) {
                    float at = Math.max(run, t - span * (n - 1 - i) / (n - 1));
                    pts[i] = com.jayptucker.heroesevolved.combo.Firewhirl.runner(feet, from, ring, at).add(0, .35 + lane * .55, 0);
                }
                triple(c, pts, .07F - lane * .012F, gone * f);
            }
        }
        // The funnel: pale streaks climbing its wall, turning with the run; it stands up from WIND and unwinds after LAND.
        if (t >= wind && t < life) {
            float stood = smooth(wind, feed, t), unwound = smooth(land, land + 12, t);
            double height = com.jayptucker.heroesevolved.combo.Firewhirl.HEIGHT * stood * (1 - .6 * unwound);
            // Once Firewhirl's fire has it, the wind is only a pale sheen over the flame (Bottled Sun's stays bright).
            float alpha = f * (1 - unwound) * (.8F - (a.piece() == com.jayptucker.heroesevolved.styles.Piece.COMBO_WHIRL_WIND ? .68F : 0) * smooth(feed, feed + 6, t));
            float turn = (float) (com.jayptucker.heroesevolved.combo.Firewhirl.laps(Math.min(t, land)) * TWO_PI);
            int streaks = c.glow() ? 7 : 4;
            for (int i = 0; i < streaks && alpha > .01F; i++) {
                int n = 12;
                Vec3[] pts = new Vec3[n];
                float phase = turn * .8F + i * TWO_PI / streaks + hash(a.seed(), i) * .5F;
                for (int k = 0; k < n; k++) {
                    double hgt = height * (.05 + .95 * k / (n - 1));
                    double r = com.jayptucker.heroesevolved.combo.Firewhirl.wall(hgt, ring) * (.92 + .1 * hash(a.seed(), i + 30));
                    float ang = phase + (float) hgt * .55F;
                    pts[k] = feet.add(Mth.cos(ang) * r, hgt, Mth.sin(ang) * r);
                }
                // Brightest low down, gone at the top: the wind thins out up there, it doesn't end in a point.
                if (c.soft()) ribbonFading(c, pts, .16F, WHIRL_AIR, alpha * .25F);
                if (c.glow()) ribbonFading(c, pts, .05F, WHIRL_AIR, alpha * .55F);
            }
            // Dust dragged round the foot: low sheets of it turning with the run.
            if (c.soft())
                for (int i = 0; i < 3; i++) {
                    float arc = turn * .7F + i * TWO_PI / 3;
                    c.ring(feet.add(0, .12 + i * .1, 0), UP, (float) ring * (.95F + .08F * i), .35F, arc, arc + 1.8F, WHIRL_DUST, alpha * .35F);
                }
        }
    }

    /**
     * Overclock, the speedster's half: the path they run between blows, three streaks from each blow's spot to the next,
     * and a flash with a ring on the foe's side at every blow; the last blow a ring on the ground. Origin the
     * foe's feet, target the speedster's, scale the foe's height, seed its id; the blows' spots and times are Overclock's.
     */
    static void clockRun(Canvas c, Active a, float t) {
        if (c.solid()) return;
        int vanish = com.jayptucker.heroesevolved.combo.Overclock.VANISH, land = com.jayptucker.heroesevolved.combo.Overclock.LAND;
        if (t < vanish - 1 || t > land + 10) return;
        Vec3 feet = a.origin();
        Entity body = c.level.getEntity(a.seed());
        float width = body != null ? com.jayptucker.heroesevolved.combat.PowerCombos.width(body) : .6F, height = Math.max(.6F, a.scale());
        Vec3 chest = feet.add(0, Math.min(height * .6, 2.2), 0);
        int strikes = com.jayptucker.heroesevolved.combo.Overclock.STRIKES;
        for (int i = 0; i < strikes; i++) {
            float since = t - com.jayptucker.heroesevolved.combo.Overclock.time(i);
            if (since < 0) break;
            if (since > 4) continue;
            Vec3 at = com.jayptucker.heroesevolved.combo.Overclock.strike(feet, width, height, i).add(0, 1, 0);
            float k = since / 4;
            // The streak in from the last spot.
            if (i > 0) {
                Vec3 from = com.jayptucker.heroesevolved.combo.Overclock.strike(feet, width, height, i - 1).add(0, 1, 0);
                Vec3 mid = from.lerp(at, .5).add(at.subtract(feet).multiply(1, 0, 1).normalize().scale(.4));
                triple(c, new Vec3[]{from, mid, at}, .05F, (1 - k) * .8F);
            }
            // The blow: a flash and a ring where it meets the foe.
            if (c.glow() && since < 2) {
                Vec3 hit = chest.lerp(at, .35);
                Vec3 n = at.subtract(chest).normalize();
                c.glow(hit, .35F, WHIRL_AIR, .7F * (1 - since / 2));
                c.ring(hit, n, .2F + .5F * since / 2, .04F, 0, TWO_PI, WHIRL_AIR, .8F * (1 - since / 2));
            }
        }
        // The last blow: a ring on the ground.
        if (t >= land && c.glow()) {
            float k = Math.min(1, (t - land) / 10);
            c.ring(feet.add(0, .06, 0), UP, .5F + 2.4F * k, .12F, 0, TWO_PI, WHIRL_AIR, .9F * (1 - k));
            if (k < .4F) c.glow(chest, 1.2F, WHIRL_AIR, .6F * (1 - k / .4F));
        }
    }
}
