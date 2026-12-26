package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.ClientMeteors;
import com.jayptucker.heroesevolved.client.FilmClock;
import com.jayptucker.heroesevolved.client.effects.intro.CloudMesh;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.meteor.MeteorGeometry;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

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
 * Starfall ({@code meteor/}), in Helixite's colours: teal light with a white-hot core and violet deep in it, over a
 * black fused crust. Drawn live from {@link ClientMeteors}:
 * <ul>
 *   <li>the night's streaks, crossing the sky far off;</li>
 *   <li>each meteor: a burning rock on the shared path ({@link MeteorGeometry#position}), a long tapering trail of light
 *   (and smoke, for a great one), and on the ground its blast's ring, filling exactly as it falls;</li>
 *   <li>as it is struck it cracks, white-hot seams spreading through it, and it shrinks by what has broken off;</li>
 *   <li>held in stopped time, a violet clock round it.</li>
 * </ul>
 * Past {@link #FAR} blocks the whole meteor is drawn nearer the camera and smaller in proportion (as distress flares
 * are), so the far plane never clips it. A blow landing on it, its breaking apart and its landing are set pieces.
 */
final class MeteorArt {
    private static final float[] TEAL = rgb(0x3CE0C8), CRYSTAL = rgb(0x60DED0), PALE = rgb(0xB8FFF0), WHITE = rgb(0xF4FFFC),
            VIOLET = rgb(0x7854C8), DEEP = rgb(0x1E4E58), ROCK = rgb(0x2A2526), CRUST = rgb(0x3E3836), DUST = rgb(0x8A7E70),
            SMOKE = rgb(0x45403E);
    /** Stopped time's violet, for the clock round a held meteor. */
    private static final float[] CLOCK = rgb(0x9A7CFF);
    /** The heart of a white-hot rock, under its orange lumps. */
    private static final float[] MOLTEN = rgb(0x6E1C0C);
    /** Water, for a landing in the sea: Hydrokinesis's sea, thin water and foam, and steam boiled off it. */
    private static final float[] SEA = rgb(0x1F78B4), THIN = rgb(0x3CC2D6), FOAM = rgb(0xF2FBFF), STEAM = rgb(0xF6FAFB),
            STEAM_LOW = rgb(0xD4DDE1);
    private static final double FAR = 300;
    /**
     * The End's light, for a piece of the End coming down and for someone striking the ground out of the sky
     * (newworld/Landfall): the hole's violet round a pearl body, and End stone for the rock. Aerolite's colours.
     */
    private static final float[] END_GLOW = rgb(0x9C78FF), END_BODY = rgb(0xE4D8FF), END_WHITE = rgb(0xFFF8FF), END_PALE = rgb(0xCDB8FF),
            END_STONE = rgb(0xCFCB92), END_CRUST = rgb(0x8C8660), OBSIDIAN = rgb(0x1E1630), END_DUST = rgb(0xB8A8D8);
    /** A falling piece of the End's size: a chunk of island (as big as a great meteor's rock). */
    private static final float END_ROCK = 3.6F;

    /** A landing's colours: its glow, its crystal, its pale light, its white core, its rock. */
    private record Tint(float[] glow, float[] body, float[] pale, float[] white, float[] rock) {}

    private static final Tint HELIXITE = new Tint(TEAL, CRYSTAL, PALE, WHITE, ROCK), END = new Tint(END_GLOW, END_BODY, END_PALE, END_WHITE, END_STONE);

    private MeteorArt() {}

    static boolean live() { return ClientMeteors.any(); }

    private static boolean minimal() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }

    static void drawLive(Canvas c) {
        if (ClientMeteors.starfall()) streaks(c);
        for (ClientMeteors.View v : ClientMeteors.views()) { if (v.end) island(c, v); else meteor(c, v); }
    }

    // ------------------------------------------------------------------
    // The night sky
    // ------------------------------------------------------------------

    /** How far off the shower is drawn, how long a bright one's train hangs after it, and how often new ones are rolled (ticks). */
    private static final double SKY = 260;
    private static final int TRAIN = 60, WINDOW = 5;

    /**
     * The shower. Every star runs out from one point high in the sky, as a real shower's do: short near it, longer the
     * further off. Most are quick and thin; one in twelve is a fireball, brighter as it goes until it bursts, and its
     * train hangs in the air after it, widening and drifting as it fades.
     */
    private static void streaks(Canvas c) {
        if (!c.glow()) return;
        // Only against a dark sky.
        float night = 1 - smooth(0.25F, 0.6F, c.daylight);
        if (night <= 0.01F) return;
        // Never the level's own time: the server sets that once a second, and every star in the sky hopped with it.
        double now = FilmClock.now(c.partial());
        // Half a pixel and a bit, that far off.
        float thin = (float) (1.3 * SKY / (RenderSystem.getProjectionMatrix().m11() * Math.max(1, Minecraft.getInstance().getMainRenderTarget().height)));
        int tonight = (int) (c.level.getDayTime() / 24_000L), slots = minimal() ? 4 : 13;
        float az = hash(tonight, 71) * TWO_PI, el = 0.85F + 0.3F * hash(tonight, 72);
        Vec3 from = new Vec3(cos(az) * cos(el), sin(el), sin(az) * cos(el));
        Vec3 u = from.cross(UP).normalize(), w = u.cross(from);
        long window = (long) Math.floor(now / WINDOW);
        for (long i = window - 21; i <= window; i++)
            for (int s = 0; s < slots; s++) {
                int seed = (int) (i * 31 + s * 7);
                if (hash(seed, 1) < 0.3F) continue;
                boolean bright = hash(seed, 8) < 0.08F;
                float age = (float) (now - i * WINDOW) - hash(seed, 2) * WINDOW, life = (bright ? 26 : 11) + (bright ? 14 : 11) * hash(seed, 3);
                if (age < 0 || age > (bright ? life + TRAIN : life)) continue;
                star(c, from, u, w, seed, age, life, bright, night, thin);
            }
    }

    /**
     * One of them: out from {@code from} along its own great circle ({@code u} and {@code w} are across the sky there).
     * No line of it is narrower than {@code thin}, or it breaks into dots that crawl as it moves; it is fainter instead.
     */
    private static void star(Canvas c, Vec3 from, Vec3 u, Vec3 w, int seed, float age, float life, boolean bright, float night, float thin) {
        float roll = hash(seed, 4) * TWO_PI, off = 0.14F + 1.5F * (float) Math.sqrt(hash(seed, 5));
        Vec3 way = u.scale(cos(roll)).add(w.scale(sin(roll)));
        float run = (bright ? 0.5F + 0.35F * hash(seed, 7) : 0.16F + 0.24F * hash(seed, 7)) * (0.35F + 0.65F * sin(Math.min(off, PI / 2)));
        float k = Math.min(1, age / life), head = 1 - (1 - k) * (float) Math.sqrt(1 - k), size = bright ? 1.5F : 0.6F + 0.6F * hash(seed, 9);
        int n = bright ? 16 : 8;
        Vec3[] p = new Vec3[n + 1];
        float[] wide = new float[n + 1], faint = new float[n + 1], lit = new float[n + 1], far = new float[n + 1];
        if (k < 1) {
            // Its light: up as it bites into the air, brightest late, gone at the end (a fireball bursts there instead).
            float f = night * smooth(0, 0.15F, k) * (bright ? 0.45F + 0.55F * k : 1 - smooth(0.7F, 1, k));
            float tail = Math.max(0, head - (bright ? 0.55F : 0.7F));
            for (int i = 0; i <= n; i++) {
                float q = i / (float) n;
                p[i] = sky(c, from, way, off + run * Mth.lerp(q, tail, head));
                float low = horizon(c, p[i]);
                wide[i] = size * (0.12F + 0.88F * q * q);
                lit[i] = f * q * q * low;
                faint[i] = f * 0.45F * q * low;
                far[i] = f * 0.5F * sin(q * PI) * (1 - q) * low;
            }
            c.ribbon(p, scale(wide, 2.6F), TEAL, scale(faint, 0.6F));
            if (bright) c.ribbon(p, scale(wide, 1.9F), VIOLET, far);
            fine(c, p, wide, CRYSTAL, faint, thin);
            fine(c, p, scale(wide, 0.4F), WHITE, lit, thin);
            float low = horizon(c, p[n]);
            c.glow(p[n], size * 4.2F, TEAL, f * 0.4F * low);
            c.glow(p[n], size * 1.5F, WHITE, f * low);
        }
        if (!bright) return;
        // The train: what it burned off, hanging along the way it came.
        float hang = night * 0.34F * (1 - smooth(0, TRAIN, age - life)) * smooth(life * 0.3F, life, age), old = Math.max(0, age - life * 0.5F);
        if (hang > 0.004F) {
            for (int i = 0; i <= n; i++) {
                float q = i / (float) n * head;
                p[i] = sky(c, from, way, off + run * q).add(u.scale(old * 0.03 * sin(q * 5 + seed)));
                wide[i] = 0.5F + old * 0.035F;
                faint[i] = hang * sin(i * PI / n) * horizon(c, p[i]);
            }
            c.ribbon(p, scale(wide, 2), DEEP, faint);
            c.ribbon(p, wide, TEAL, scale(faint, 0.7F));
        }
        // The burst at its end, and three pieces going on out of it.
        float after = age - life + 2;
        if (after > 0 && after < 16) {
            Vec3 at = sky(c, from, way, off + run);
            float low = horizon(c, at) * night, flash = 1 - smooth(0, 9, after);
            c.glow(at, 7 + 5 * flash, TEAL, flash * 0.6F * low);
            c.glow(at, 3.2F, WHITE, flash * low);
            for (int i = 0; i < 3; i++) {
                Vec3 lean = way.add(from.cross(way).scale((i - 1) * 0.35 + 0.2 * (hash(seed, 30 + i) - 0.5))).normalize();
                float a = off + run, out = 0.075F * (0.6F + 0.4F * hash(seed, 34 + i)) * (1 - (1 - after / 16) * (1 - after / 16));
                Vec3 ahead = sky(c, from, lean, a + out).add(at).subtract(sky(c, from, lean, a)), behind = at.lerp(ahead, 0.45);
                c.line(behind, ahead, 0.5F, PALE, 0, (1 - after / 16) * low);
            }
        }
    }

    /** A line no narrower than {@code thin}: what is thinner is drawn that wide and as much fainter. */
    private static void fine(Canvas c, Vec3[] p, float[] wide, float[] tint, float[] alpha, float thin) {
        float[] w = wide.clone(), a = alpha.clone();
        for (int i = 0; i < w.length; i++) if (w[i] < thin) { a[i] *= w[i] / thin; w[i] = thin; }
        c.ribbon(p, w, tint, a);
    }

    /** The point of the sky {@code angle} from {@code from} along {@code way}. */
    private static Vec3 sky(Canvas c, Vec3 from, Vec3 way, float angle) {
        return c.camera().add(from.scale(Math.cos(angle) * SKY)).add(way.scale(Math.sin(angle) * SKY));
    }

    /** Stars go out before they reach the land. */
    private static float horizon(Canvas c, Vec3 at) { return smooth(0.03F, 0.2F, (float) ((at.y - c.camera().y) / SKY)); }

    // ------------------------------------------------------------------
    // A meteor
    // ------------------------------------------------------------------

    /** Its light by what has been done to it: teal, or fire once a firebender has struck it (MeteorAnswerArt's palette). */
    private static void meteor(Canvas c, ClientMeteors.View v) {
        float partial = c.partial(), fallen = v.fallen(partial), time = c.time();
        Vec3 cam = c.camera(), head = v.sky(partial);
        double dist = head.distanceTo(cam);
        // Far off, drawn nearer and smaller in proportion.
        double k = dist > FAR ? FAR / dist : 1;
        boolean big = v.great, few = minimal();
        Vec3 at = cam.add(head.subtract(cam).scale(k));
        // Never smaller than a bright point: far off its light is drawn at least a set share of its distance across.
        float rock = Math.max(v.rock() * (float) k, (float) (Math.min(dist, FAR) * (big ? 0.012 : 0.006)));
        float in = smooth(0, 0.04F, fallen);
        int seed = v.id * 13;
        float[] halo = v.hot ? MeteorAnswerArt.FIRE : TEAL, body = v.hot ? MeteorAnswerArt.GOLD : CRYSTAL, core = v.hot ? MeteorAnswerArt.WHITE_HOT : WHITE,
                deep = v.hot ? MeteorAnswerArt.EMBER : VIOLET;
        // Held back by far hands it burns less brightly, and the hands read against it.
        float lit = in * (v.grips.isEmpty() ? 1 : 0.45F);
        // The trail: back along its path, its points crowded near the rock where it is brightest.
        int n = few ? 10 : 24;
        Vec3[] trail = new Vec3[n + 1];
        float[] width = new float[n + 1], alpha = new float[n + 1], late = new float[n + 1];
        float back = Math.min(fallen, big ? 0.42F : 0.26F);
        for (int i = 0; i <= n; i++) {
            float q = i / (float) n;
            trail[i] = cam.add(v.behind(partial, back * q * (0.35F + 0.65F * q)).subtract(cam).scale(k));
            // Swelling out behind the rock, then drawn to a point.
            width[i] = rock * (0.95F + 1.5F * smooth(0, 0.16F, q)) * (1 - q) + 0.02F;
            alpha[i] = lit * (1 - q) * (1 - q);
            late[i] = lit * sin(q * PI) * (1 - q);
        }
        Vec3 way = at.subtract(trail[Math.min(2, n)]);
        way = way.lengthSqr() < 1e-6 ? new Vec3(0, -1, 0) : way.normalize();
        Vec3 behind = at.subtract(way.scale(rock * 0.9));
        if (c.soft()) {
            // Dark vapour under the light, so it has a body by day.
            c.ribbon(trail, scale(width, 1.3F), v.hot ? MeteorAnswerArt.EMBER : DEEP, scale(alpha, 0.3F * c.daylight));
            // Flame dragged back off it, braided and torn, and the white line down its middle.
            Radiance.plasma(c, trail, scale(width, 1.25F), scale(alpha, 0.85F), halo, 0.9F, 0.8F, seed * 0.13F % 1);
            Radiance.column(c, trail, scale(width, 0.6F), scale(alpha, 0.75F), body, 1, seed * 0.29F % 1);
            // The blaze stands behind the rock, so the rock is seen dark against its own fire.
            Radiance.glow(c, behind, rock * 4.6F, halo, lit * 0.95F, 0.35F, 0.8F, seed * 0.17F % 1);
            // Near the ground it lights everything under it.
            float reach = big ? 64 : 24, high = (float) (head.y - v.landing(partial).y);
            if (!few && k == 1 && high < reach) Radiance.lamp(c, head, reach, halo, (big ? 2.6F : 1.8F) * lit * (1 - smooth(reach * 0.3F, reach, high)), true, 0, 0);
        }
        if (c.glow()) {
            c.ribbon(trail, scale(width, 2.4F), halo, scale(alpha, 0.24F));
            c.ribbon(trail, scale(width, 1.7F), deep, scale(late, 0.5F));
            c.glow(behind, rock * 7, halo, lit * 0.26F);
            // Air crushed white-hot ahead of it.
            c.glow(at.add(way.scale(rock * 0.75)), rock * 1.25F, core, lit * 0.4F);
            if (v.held) {
                // Held in stopped time: a violet clock round it.
                float spin = time * 0.02F;
                c.ring(at, UP, rock * 2.6F, rock * 0.12F, spin, spin + TWO_PI * 0.85F, CLOCK, in * 0.8F);
            }
        }
        shed(c, v, partial, rock / v.rock(), k, lit, body, core, few);
        // What powers have done to it: white-hot, ringing, held in far hands (MeteorAnswerArt).
        MeteorAnswerArt.live(c, v, at, rock, in, seed);
        if (c.solid()) {
            float hot = v.hot ? 0.75F + 0.25F * sin(time * 0.3F) : 0;
            rock(c, at, rock, way, time * (big ? 0.022F : 0.06F) + seed, seed, v.cracked(), hot, halo, core, rock / Math.max(1, (float) at.distanceTo(cam)) > 0.012F);
            // Pieces of its crust keep it company, tumbling in its wake.
            for (int i = 0; big && !few && i < 6; i++) {
                float a = i * 2.4F + time * 0.012F, r = rock * (1.15F + 0.5F * hash(seed, i + 30));
                Vec3[] b = AuroraShapes.across(way);
                Vec3 p = AuroraShapes.on(at, b, a, r).subtract(way.scale(rock * (0.5 + 2.2 * hash(seed, i + 40))));
                rock(c, p, rock * (0.1F + 0.12F * hash(seed, i + 50)), way, time * 0.09F + i, seed + i, 0.4F, hot, halo, core, false);
            }
        }
        ring(c, v, fallen);
    }

    /**
     * What it leaves in the air: sparks shaken off it, and a great one's smoke. Each is let go at its own moment of the
     * fall and stays where it was let go, so the meteor is seen to leave it behind (smoke hung at set places along the trail
     * slid down the sky with the rock). {@code size} is how much bigger than life it is drawn.
     */
    private static void shed(Canvas c, ClientMeteors.View v, float partial, float size, double k, float lit, float[] body, float[] core, boolean few) {
        float now = v.ticks(partial), rock = v.rock() * size;
        Vec3 cam = c.camera();
        Vec3 land = v.landing(partial);
        if (c.glow()) {
            float every = (v.great ? 1.1F : 1.7F) * (few ? 3 : 1), most = v.great ? 64 : 42;
            for (int j = Math.max(0, (int) ((now - most) / every)); j * every < now; j++) {
                int seed = v.id * 131 + j;
                float age = now - j * every, life = most * (0.45F + 0.55F * hash(seed, 1));
                if (age >= life) continue;
                float a = hash(seed, 2) * TWO_PI, b = (hash(seed, 3) - 0.5F) * PI, q = age / life, out = rock * (0.5F + 2.3F * (1 - (1 - q) * (1 - q)) * hash(seed, 4));
                Vec3 p = MeteorGeometry.position(v.start, land, j * every / v.fall, false)
                        .add(cos(a) * cos(b) * out / k, sin(b) * out / k - 0.0012 * age * age, sin(a) * cos(b) * out / k);
                p = cam.add(p.subtract(cam).scale(k));
                float f = lit * (1 - q) * smooth(0, 4, age) * (0.7F + 0.3F * sin(age * 0.9F + seed));
                float s = rock * (v.great ? 0.09F : 0.16F) * (0.5F + hash(seed, 5)) * (1 - 0.5F * q);
                c.glow(p, s * 2.6F, body, f * 0.55F);
                c.glow(p, s, core, f);
            }
        }
        if (c.soft() && v.great && !few) {
            float every = 7, most = 170;
            for (int j = Math.max(0, (int) ((now - most) / every)); j * every < now; j++) {
                float age = now - j * every, q = age / most;
                if (q >= 1) continue;
                Vec3 p = MeteorGeometry.position(v.start, land, j * every / v.fall, false).add(0, age * 0.02, 0);
                float s = rock * (1.1F + 2.6F * (float) Math.sqrt(q)) * (0.8F + 0.4F * hash(v.id, j));
                // Let go behind the rock, never over it.
                Radiance.dust(c, cam.add(p.subtract(cam).scale(k)), s, SMOKE, lit * 0.5F * (1 - q) * smooth(10, 34, age), 0.5F * (1 - smooth(20, 70, age)), 1, j % 97 + 0.3F);
            }
        }
    }

    /** Scratch for {@link #rock}: each corner's place, and how brightly the fire in it shows there. */
    private static final double[] RX = new double[162], RY = new double[162], RZ = new double[162];
    private static final float[] HEAT = new float[162];

    /**
     * The rock: a broken lump of black crust in flat facets, turning over as it falls. Its leading face glows where the
     * air burns it, and light shows in its hollows: a little when it is whole, and from more of it the more it is
     * {@code cracked}. {@code hot} (0 to 1) is how molten a firebender has left it.
     */
    private static void rock(Canvas c, Vec3 at, float r, Vec3 way, float turn, int seed, float cracked, float hot, float[] halo, float[] core, boolean fine) {
        CloudMesh.Sphere ball = fine ? CloudMesh.FINE : CloudMesh.COARSE;
        float[] v = ball.v(), bump = ball.bumps()[Math.floorMod(seed, CloudMesh.VARIANTS)];
        float cs = cos(turn), sn = sin(turn), lean = 0.5F + hash(seed, 3), cl = cos(lean), sl = sin(lean);
        for (int i = 0; i < bump.length; i++) {
            float x = v[i * 3], y = v[i * 3 + 1], z = v[i * 3 + 2], d = r * (1 + 1.5F * bump[i] + 0.12F * (hash(seed, i + 200) - 0.5F));
            // Turned about its own axis, and that leaned over.
            float x1 = x * cs - z * sn, z1 = x * sn + z * cs, y1 = y * cl - x1 * sl, x2 = y * sl + x1 * cl;
            RX[i] = at.x + x2 * d; RY[i] = at.y + y1 * d; RZ[i] = at.z + z1 * d;
            float front = (float) (x2 * way.x + y1 * way.y + z1 * way.z), hollow = -bump[i] - 0.11F + 0.2F * cracked;
            HEAT[i] = Mth.clamp(0.75F * smooth(0.25F, 1.05F, front) + (0.7F + 0.5F * cracked) * smooth(0, 0.12F, hollow) + 0.75F * hot, 0, 1);
        }
        int[] tris = ball.tris();
        float[] col = new float[3];
        for (int t = 0; t < tris.length; t += 3) {
            int i = tris[t], j = tris[t + 1], l = tris[t + 2];
            double ux = RX[j] - RX[i], uy = RY[j] - RY[i], uz = RZ[j] - RZ[i], wx = RX[l] - RX[i], wy = RY[l] - RY[i], wz = RZ[l] - RZ[i];
            double nx = uy * wz - uz * wy, ny = uz * wx - ux * wz, nz = ux * wy - uy * wx, size = Math.sqrt(nx * nx + ny * ny + nz * nz) + 1e-12;
            // Outward, whichever way its corners run.
            if (nx * (RX[i] - at.x) + ny * (RY[i] - at.y) + nz * (RZ[i] - at.z) < 0) size = -size;
            c.lit((float) (nx / size), (float) (ny / size), (float) (nz / size), mix(ROCK, CRUST, hash(seed, t + 7)), col);
            corner(c, i, col, halo, core); corner(c, j, col, halo, core); corner(c, l, col, halo, core);
        }
    }

    private static void corner(Canvas c, int i, float[] crust, float[] halo, float[] core) {
        float h = HEAT[i], g = smooth(0, 0.6F, h), w = smooth(0.55F, 1, h);
        c.v(RX[i], RY[i], RZ[i], Mth.lerp(w, Mth.lerp(g, crust[0], halo[0]), core[0]), Mth.lerp(w, Mth.lerp(g, crust[1], halo[1]), core[1]),
                Mth.lerp(w, Mth.lerp(g, crust[2], halo[2]), core[2]), 1);
    }

    /**
     * The dust of a landing on dry ground: a skirt of it rolling out under the ring and settling where that stops, a thick
     * rim while the crater is dug, and a column climbing out of it and spreading, lit teal from below while what lies at the
     * bottom is hot. In cards ({@link Radiance#dust}): as solid billows it read as boulders and cost every frame up to a
     * tenth of a million corners.
     */
    private static void dust(Canvas c, Vec3 o, boolean great, float crater, float front, float shock, float spread, float settle, float gone,
                             float life, float t, int seed, boolean few) {
        float hot = 1 - smooth(life * 0.1F, life * 0.5F, t);
        int puffs = few ? (great ? 14 : 8) : great ? 56 : 22;
        for (int row = 0; row < (few ? 1 : 2); row++)
            for (int i = 0; i < puffs; i++) {
                int k = row * 97 + i;
                float ang = (i + hash(seed, k) + row * 0.5F) * TWO_PI / puffs, reach = shock * (0.86F + 0.14F * hash(seed, k + 20));
                float r = Math.min(front, reach) * (row == 0 ? 0.95F + 0.05F * hash(seed, k + 40) : 0.76F + 0.1F * hash(seed, k + 40));
                float size = (great ? 5 : 1.9F) * (0.7F + 0.6F * hash(seed, k + 60)) * (0.45F + 0.55F * spread + 0.7F * settle);
                double x = o.x + cos(ang) * r, z = o.z + sin(ang) * r;
                Radiance.dust(c, new Vec3(x, ground(x, z, o.y) + size * 0.32F, z), size, DUST, (row == 0 ? 0.5F : 0.36F) * gone * (1 - 0.55F * settle),
                        0.5F * (1 - spread), 1, k % 89 + hash(seed, k));
            }
        int rim = few ? 6 : great ? 18 : 10;
        for (int i = 0; i < rim; i++) {
            float ang = (i + hash(seed, i + 80)) * TWO_PI / rim, r = crater * (1 + 0.3F * hash(seed, i + 90)) * (0.6F + 0.4F * spread);
            float size = crater * (great ? 0.62F : 0.85F) * (0.8F + 0.4F * hash(seed, i + 100)) * (0.7F + 0.3F * spread + 0.4F * settle);
            double x = o.x + cos(ang) * r, z = o.z + sin(ang) * r;
            Radiance.dust(c, new Vec3(x, ground(x, z, o.y) + size * 0.45F, z), size, mix(SMOKE, DUST, 0.6F), 0.7F * gone, 0.55F * hot, 1, i + 0.5F);
        }
        float height = MeteorGeometry.column(great) * Math.max(0.5F, crater / MeteorGeometry.crater(great));
        float rise = 1 - (float) Math.pow(1 - Mth.clamp(t / (great ? 70 : 30), 0, 1), 2), wide = 1 + 0.7F * t / life;
        int levels = few ? 5 : great ? 13 : 8, round = few ? 2 : 4;
        for (int i = 0; i < levels; i++) {
            float q = (i + 0.5F) / levels, w = crater * (0.5F + 0.25F * q + 0.85F * smooth(0.6F, 1, q)) * wide;
            double y = height * q * rise - crater * 0.25F;
            float alpha = 0.62F * gone * (1 - 0.45F * q) * smooth(0, 0.15F, rise - q * 0.6F + 0.15F);
            for (int j = 0; j <= round; j++) {
                float ang = j * TWO_PI / round + i * 0.9F + t * 0.006F, r = j == 0 ? 0 : w * 0.5F, s = w * (j == 0 ? 0.95F : 0.75F) * (0.85F + 0.3F * hash(seed, i * 7 + j + 200));
                Radiance.dust(c, o.add(cos(ang) * r, y + (hash(seed, i * 7 + j + 220) - 0.3F) * w * 0.35F, sin(ang) * r), s, mix(SMOKE, DUST, 0.25F + 0.75F * q), alpha,
                        0.8F * hot * (1 - smooth(0, 0.55F, q)), 1, i * 5 + j + 0.7F);
            }
        }
    }

    /**
     * The fire of a landing, over its dust: a burst that lights the country round it with every shadow thrown away from
     * it, a wall of plasma running out behind the ring, and burning pieces thrown up in arcs, each with its own tail.
     */
    private static void blaze(Canvas c, Vec3 o, boolean great, float blast, float crater, float t, int seed, boolean few, boolean wet) {
        float life = great ? 70 : 34;
        if (t > life) return;
        float flash = 1 - smooth(0, great ? 14 : 8, t), glow = 1 - smooth(0, life, t);
        Radiance.glow(c, o.add(0, 1 + crater * 0.3, 0), blast * (0.9F + 0.5F * (1 - flash)), TEAL, flash * 0.6F, 0.5F, 0.6F, seed * 0.11F % 1);
        if (!few) Radiance.lamp(c, o.add(0, 2 + crater * 0.5, 0), Math.min(64, blast * 2.6F), CRYSTAL, 3.2F * flash + 1.1F * glow, true, 0, 0);
        if (!c.glow() || wet) return;
        int pieces = few ? 8 : great ? 44 : 16;
        float g = great ? 0.035F : 0.04F;
        for (int i = 0; i < pieces; i++) {
            float a = (i + hash(seed, i + 700)) * TWO_PI / pieces, out = (great ? 0.85F : 0.36F) * (0.35F + 0.75F * hash(seed, i + 720)),
                    up = (great ? 1.25F : 0.65F) * (0.45F + 0.65F * hash(seed, i + 740)), most = life * (0.55F + 0.45F * hash(seed, i + 760));
            if (t >= most) continue;
            Vec3[] arc = new Vec3[5];
            float[] w = new float[5], al = new float[5];
            boolean down = up * t - g * t * t / 2 < 0;
            if (down) continue;
            float s = (great ? 0.4F : 0.15F) * (0.5F + hash(seed, i + 780)), f = 1 - smooth(most * 0.4F, most, t);
            for (int j = 0; j < 5; j++) {
                float at = Math.max(0, t - j * (great ? 1.6F : 1.1F)), q = 1 - j / 4F;
                arc[j] = o.add(cos(a) * (crater * 0.3 + out * at), 0.3 + up * at - g * at * at / 2, sin(a) * (crater * 0.3 + out * at));
                w[j] = s * (0.2F + 0.8F * q); al[j] = f * q * q;
            }
            c.ribbon(arc, scale(w, 2.2F), TEAL, scale(al, 0.5F));
            c.ribbon(arc, w, PALE, al);
            c.glow(arc[0], s * 1.3F, WHITE, f * 0.8F);
        }
    }

    /** A piece of the End coming down: a chunk of island in its own light, shedding pale dust. */
    private static void island(Canvas c, ClientMeteors.View v) {
        float partial = c.partial(), fallen = v.fallen(partial), time = c.time();
        Vec3 cam = c.camera();
        Vec3 head = v.sky(partial);
        double dist = head.distanceTo(cam);
        // Far off, drawn nearer and smaller in proportion.
        double k = dist > FAR ? FAR / dist : 1;
        // A piece of the End is a chunk of island, not a stone: as big as a great one, so it reads from where they landed.
        boolean big = v.great || v.end;
        float rock = (v.end ? END_ROCK : v.rock()) * (float) k;
        Vec3 at = cam.add(head.subtract(cam).scale(k));
        // Never smaller than a bright point: far off its light is drawn at least a set share of its distance across.
        float seen = (float) (Math.min(dist, FAR) * (big ? 0.012 : 0.006));
        rock = Math.max(rock, seen);
        float in = smooth(0, 0.04F, fallen);
        int seed = v.id * 13;
        // The trail: back along its path, stretching as it speeds up.
        int n = minimal() ? 10 : 22;
        Vec3[] trail = new Vec3[n + 1];
        float[] width = new float[n + 1], alpha = new float[n + 1];
        float back = big ? 0.16F : 0.12F;
        for (int i = 0; i <= n; i++) {
            float q = i / (float) n;
            trail[i] = cam.add(v.behind(partial, back * q).subtract(cam).scale(k));
            width[i] = rock * (big ? 2.2F : 1.8F) * (1 - q) + 0.02F;
            alpha[i] = in * (1 - q) * (1 - q);
        }
        // White-hot from a firebender's blow, its light turns from teal to fire (MeteorAnswerArt's palette).
        float[] halo = v.hot ? MeteorAnswerArt.FIRE : v.end ? END_GLOW : TEAL, body = v.hot ? MeteorAnswerArt.GOLD : v.end ? END_BODY : CRYSTAL,
                core = v.hot ? MeteorAnswerArt.WHITE_HOT : v.end ? END_WHITE : WHITE;
        if (c.glow()) {
            c.ribbon(trail, scale(width, 2.2F), halo, scale(alpha, 0.35F));
            c.ribbon(trail, width, body, scale(alpha, 0.7F));
            c.ribbon(trail, scale(width, 0.35F), core, alpha);
            // Held back by far hands it slows and burns less brightly, and the hands read against it.
            float lit = v.grips.isEmpty() ? 1 : 0.45F;
            c.glow(at, rock * 4.5F, halo, in * 0.45F * lit);
            c.glow(at, rock * (v.hot ? 1.3F : 1.8F), core, in * (v.hot ? 0.6F : 0.9F) * lit);
            if (v.held) {
                // Held in stopped time: a violet clock round it.
                float spin = time * 0.02F;
                c.ring(at, UP, rock * 2.6F, rock * 0.12F, spin, spin + TWO_PI * 0.85F, CLOCK, in * 0.8F);
            }
            float cracked = v.cracked();
            if (cracked > 0.02F) {
                // Struck, it cracks: white-hot seams through the crust, more and longer the less is left of it.
                int cracks = 2 + Math.round(8 * cracked);
                for (int i = 0; i < cracks; i++) {
                    float a = hash(seed, i + 40) * TWO_PI, b = hash(seed, i + 60) * PI - PI / 2;
                    Vec3 dir = new Vec3(cos(a) * cos(b), sin(b), sin(a) * cos(b));
                    c.bolt(at, at.add(dir.scale(rock * (1.1 + cracked))), seed + i + (int) (time / 2), 0.3F * rock, 0.03F + 0.02F * rock,
                            WHITE, in * (0.4F + 0.6F * cracked));
                }
            }
        }
        // What powers have done to it: white-hot, ringing, held in far hands (MeteorAnswerArt).
        MeteorAnswerArt.live(c, v, at, rock, in, seed);
        if (c.soft() && big && !minimal()) {
            // A great one smokes: dark billows left along its trail, thinning behind it. A piece of the End sheds pale
            // violet dust instead.
            CloudMesh.Shade smoke = Shades.smoke(c, v.end ? END_DUST : SMOKE, 0.35F);
            for (int i = 2; i <= n; i += 2) {
                float q = i / (float) n, s = rock * (1.2F + 1.8F * q);
                c.cloud(trail[i], s, s * 0.8F, s, i + seed, time * 0.02F + i, in * 0.5F * (1 - q), smoke);
            }
        }
        if (c.solid()) {
            // The rock: a lump of black crust tumbling as it falls; white-hot, molten red and orange, breathing.
            int lumps = v.end ? 7 : v.great ? 5 : 3;
            float breathe = 0.5F + 0.5F * sin(time * 0.3F);
            for (int i = 0; i < lumps; i++) {
                Vec3 o = i == 0 ? at : at.add((hash(seed, i) - 0.5) * rock, (hash(seed, i + 10) - 0.5) * rock, (hash(seed, i + 20) - 0.5) * rock);
                float s = rock * (i == 0 ? 0.9F : 0.55F);
                float[] shade = !v.hot ? (v.end ? (i == 0 || i > 3 ? END_STONE : i == 1 ? OBSIDIAN : END_CRUST) : i == 0 ? ROCK : CRUST)
                        : i == 0 ? mix(MOLTEN, MeteorAnswerArt.EMBER, breathe) : mix(MeteorAnswerArt.FIRE, MeteorAnswerArt.GOLD, breathe * 0.6F);
                c.box(o, s, s * 0.85F, s * 0.95F, time * 0.05F + i, time * 0.04F + i * 2, i, shade, 1);
            }
        }
        ring(c, v, fallen);
    }

    private static float[] scale(float[] a, float k) {
        float[] out = new float[a.length];
        for (int i = 0; i < a.length; i++) out[i] = a[i] * k;
        return out;
    }

    /** Its blast's ring on the ground, filling exactly as it falls, brighter at its middle as it nears. */
    private static void ring(Canvas c, ClientMeteors.View v, float fallen) {
        if (!c.glow() && !c.soft()) return;
        Vec3 o = v.landing(c.partial()).add(0, 0.08, 0);
        if (o.distanceToSqr(c.camera()) > 192 * 192) return;
        float r = v.blast(), in = smooth(0, 0.02F, fallen);
        if (c.soft()) {
            // A dark body under the light, so it reads at noon on grass.
            c.ring(o, UP, r, 0.45F, 0, TWO_PI, DEEP, in * 0.45F);
            c.ring(o, UP, r, 0.8F, -PI / 2, -PI / 2 + TWO_PI * fallen, DEEP, in * 0.75F);
            return;
        }
        c.ring(o, UP, r, 0.12F, 0, TWO_PI, TEAL, in * 0.4F);
        c.ring(o, UP, r, 0.25F, -PI / 2, -PI / 2 + TWO_PI * fallen, CRYSTAL, in * 0.9F);
        float late = smooth(0.7F, 1, fallen);
        if (late > 0) {
            c.glow(o.add(0, 0.3, 0), r * 0.5F * late, TEAL, late * 0.35F);
            float pulse = (c.time() * 0.15F) % 1;
            c.ring(o, UP, r * (1 - pulse), 0.1F, 0, TWO_PI, PALE, late * 0.6F * pulse);
        }
    }

    // ------------------------------------------------------------------
    // Set pieces
    // ------------------------------------------------------------------

    static void draw(Canvas c, Active a, float t) {
        switch (a.piece()) {
            case METEOR_IMPACT, LANDFALL_IMPACT, END_CHUNK_IMPACT -> impact(c, a, t);
            case METEOR_SHATTER -> shatter(c, a, t);
            case METEOR_HIT -> hit(c, a, t);
            default -> {}
        }
    }

    /**
     * A landing, on the landing's own clock ({@link MeteorGeometry#front}, the ring the server's {@code meteor/Impact} runs
     * on, so windows break and trees fall as the drawn ring reaches them): a white-teal flash; a dome of shocked air and a
     * ring of light running out over the ground to the edge of the shock, with a skirt of dust rolling under it that
     * settles where it stops; a thick ring of dust round the rim while the crater is dug, and a column of dust rising out
     * of it, lit teal from below while its meteorite still glows, spreading and thinning as it hangs; and a few shards of
     * crystal and rock thrown up (the real rubble is the server's falling blocks). In water there is no crater: spray rolls
     * out under the ring instead of dust, a crown of water and then a jet are thrown up ({@link #splash}), and the column
     * is steam.
     */
    private static void impact(Canvas c, Active a, float t) {
        Vec3 o = a.origin();
        float blast = Math.max(2, a.scale());
        boolean great = MeteorGeometry.greatBlast(blast), few = minimal();
        float left = Mth.clamp(blast / MeteorGeometry.blast(great), 0, 1), dust = MeteorGeometry.dustTicks(great);
        if (t > dust) return;
        float crater = Math.max(1, MeteorGeometry.crater(great) * left), shock = MeteorGeometry.shock(great) * left;
        int ticks = MeteorGeometry.shockTicks(great), dig = MeteorGeometry.digTicks(great);
        // The piece arrives as the server's ring has run its first tick.
        float front = MeteorGeometry.front(great, left, t + 1), spread = Mth.clamp((t + 1) / ticks, 0, 1);
        float settle = smooth(ticks, dust * 0.5F, t), gone = 1 - smooth(dust * 0.55F, dust, t);
        int seed = a.seed();
        boolean wet = wet(o);
        // In the End's light: someone come down out of the sky, or a piece of the End (only the End's leaves a heap glowing).
        Tint tint = a.piece() == com.jayptucker.heroesevolved.styles.Piece.METEOR_IMPACT ? HELIXITE : END;
        boolean seatless = a.piece() == com.jayptucker.heroesevolved.styles.Piece.LANDFALL_IMPACT;
        // The volume's title is a cut to a little later, looking straight down where the column would stand: it has settled.
        if (seatless && com.jayptucker.heroesevolved.client.newworld.VolumeTitle.on()) return;
        if (c.glow()) {
            float flash = Mth.clamp(1 - t / 8, 0, 1);
            // (Its own light ends at the ground: a glow sliced by it is a hard line.)
            double floor = tint == HELIXITE ? o.y : -1e9;
            c.glow(o.add(0, 1, 0), blast * (0.5F + flash), tint.white(), flash * (tint == HELIXITE ? 0.5F : 0.9F), floor);
            c.glow(o.add(0, 1, 0), blast * 2, tint.glow(), flash * 0.5F, floor);
            // The air shocked into a dome, seen at its rim, gone before the ring stops.
            float dome = 1 - smooth(0, 0.55F, spread);
            if (dome > 0 && tint != HELIXITE) c.shell(o, front * 0.95F, front * 0.42F, front * 0.95F, PI / 2, tint.pale(), dome * 0.32F, 0, Canvas.PLAIN, 0);
            shockRing(c, o, front, 1 - smooth(0.72F, 1, spread), great, few, tint);
            // Its light from inside the dust while the crater is fresh, then the meteorite glowing at the bottom.
            float inside = 1 - smooth(4, dust * 0.3F, t);
            c.glow(o.add(0, crater * 0.4, 0), crater * 1.4F, tint.glow(), inside * 0.3F);
            float seated = seatless ? 0 : smooth(dig * 0.5F, dig + 4, t) * (1 - smooth(0.45F, 1, t / dust));
            // In water the meteorite sinks out of sight, lighting the sea teal from under the foam while it is hot.
            // (A flat disc on the surface: a camera-facing glow under it was cut in two by the water seen from above.)
            if (wet) c.disc(o.add(0, 0.1, 0), UP, crater * 1.1F, tint.glow(), seated * 0.4F, 0);
            else c.glow(o.add(0, 0.6 - crater * 0.55, 0), great ? 5 : 1.6F, tint.body(), seated * 0.65F);
        }
        if (c.soft() && tint == HELIXITE && !wet) dust(c, o, great, crater, front, shock, spread, settle, gone, dust, t, seed, few);
        else if (c.soft()) {
            CloudMesh.Shade plain = Shades.smoke(c, wet ? FOAM : DUST, 0);
            // The skirt: dust thrown up where the ring passes, a low bank of it rolling out with it and settling where it
            // stops: wide, flat and thin enough to see through (round and thick, a row of it read as boulders), a thinner
            // row trailing behind the front.
            // Over water there is none: even thin flat puffs read as lumps floating on the sea, and the foam rings running
            // out are the surge.
            int puffs = wet ? 0 : few ? (great ? 14 : 6) : great ? 52 : 16, rows = few ? 1 : 2;
            for (int row = 0; row < rows; row++)
                for (int i = 0; i < puffs; i++) {
                    int k = row * 97 + i;
                    float ang = (i + hash(seed, k) + row * 0.5F) * TWO_PI / puffs, reach = shock * (0.86F + 0.14F * hash(seed, k + 20));
                    float r = Math.min(front, reach) * (row == 0 ? 0.95F + 0.05F * hash(seed, k + 40) : 0.8F + 0.06F * hash(seed, k + 40));
                    float size = (great ? 2.3F : 0.85F) * (0.7F + 0.6F * hash(seed, k + 60)) * (0.6F + 0.4F * spread + 0.8F * settle)
                            * (row == 0 ? 0.85F : 1.15F);
                    double x = o.x + cos(ang) * r, z = o.z + sin(ang) * r;
                    double y = ground(x, z, o.y) + size * (0.15F + 0.2F * settle);
                    float alpha = (row == 0 ? 0.42F : 0.28F) * gone * (1 - 0.5F * settle);
                    c.cloud(new Vec3(x, y, z), size * 1.35F, size * 0.5F, size * 1.35F, k, ang + t * 0.01F, alpha, plain, CloudMesh.FINE);
                }
            // The rim: a thick ring of dust while the crater is dug under it (in water, the crown instead).
            int rim = wet ? 0 : few ? (great ? 6 : 4) : great ? 16 : 8;
            for (int i = 0; i < rim; i++) {
                float ang = (i + hash(seed, i + 80)) * TWO_PI / rim, r = crater * (1 + 0.3F * hash(seed, i + 90)) * (0.6F + 0.4F * spread);
                float size = crater * (great ? 0.42F : 0.7F) * (0.8F + 0.4F * hash(seed, i + 100)) * (1 + 0.5F * settle);
                double x = o.x + cos(ang) * r, z = o.z + sin(ang) * r;
                c.cloud(new Vec3(x, ground(x, z, o.y) + size * 0.5F, z), size, size * 0.75F, size, i + 7, ang, 0.8F * gone, plain, CloudMesh.FINE);
            }
            column(c, o, great, crater, t, dust, gone, seed, few, wet);
        }
        if (tint == HELIXITE) blaze(c, o, great, blast, crater, t, seed, few, wet);
        if (wet) {
            splash(c, o, great, crater, t, dust, gone, seed, few);
            return;
        }
        if (c.solid()) {
            // Shards thrown up and falling back: crystal, and a little rock (the rest of the rubble is real).
            int pieces = few ? (great ? 6 : 3) : great ? 16 : 6;
            float g = 0.04F;
            for (int i = 0; i < pieces; i++) {
                float ang = hash(seed, i + 100) * TWO_PI, speed = (great ? 0.9F : 0.5F) * (0.5F + hash(seed, i + 120));
                float vy = (great ? 1.0F : 0.6F) * (0.5F + hash(seed, i + 140));
                double y = vy * t - g * t * t;
                if (y < -0.5 && t > 2) continue;
                Vec3 p = o.add(cos(ang) * speed * t, Math.max(0, y) + 0.3, sin(ang) * speed * t);
                float s = (great ? 0.45F : 0.2F) * (0.5F + hash(seed, i + 160));
                if (tint == HELIXITE) rock(c, p, s * 1.3F, UP, t * 0.3F + i, seed + i, i % 2 == 0 ? 1 : 0.2F, 0, TEAL, PALE, false);
                else c.box(p, s, s * 0.8F, s, t * 0.3F + i, t * 0.2F, i, i % 2 == 0 ? tint.body() : tint.rock(), 1);
            }
        }
    }

    /**
     * The shock ring at {@code radius}: a line of light in three layers (halo, body, white core) laid over the ground
     * under it, so it climbs hills and dips into hollows instead of cutting through them.
     */
    private static void shockRing(Canvas c, Vec3 o, float radius, float alpha, boolean great, boolean few, Tint tint) {
        if (alpha <= 0.01F || radius < 0.5F) return;
        int n = Mth.clamp(Math.round(radius * 2.2F), 16, few ? 48 : great ? 120 : 56);
        Vec3[] ring = new Vec3[n + 1];
        for (int i = 0; i <= n; i++) {
            float ang = i * TWO_PI / n;
            double x = o.x + cos(ang) * radius, z = o.z + sin(ang) * radius;
            ring[i] = new Vec3(x, ground(x, z, o.y) + 0.3, z);
        }
        c.ribbon(ring, 1.2F + radius * 0.025F, tint.glow(), alpha * 0.3F, alpha * 0.3F);
        c.ribbon(ring, 0.45F, tint.pale(), alpha * 0.75F, alpha * 0.75F);
        c.ribbon(ring, 0.14F, tint.white(), alpha, alpha);
    }

    /**
     * The dust column: billows stacked out of the crater, rising to {@link MeteorGeometry#column} over its first seconds,
     * darker low and paler high, its top spreading into a cap, the whole of it widening and thinning as it hangs.
     */
    private static void column(Canvas c, Vec3 o, boolean great, float crater, float t, float dust, float gone, int seed, boolean few,
                               boolean wet) {
        // Steam is a smaller, thinner plume than dust (at dust's size and shading it read as a mushroom cloud).
        float height = MeteorGeometry.column(great) * Math.max(0.5F, crater / MeteorGeometry.crater(great)) * (wet ? 0.6F : 1);
        float rise = 1 - (float) Math.pow(1 - Mth.clamp(t / (great ? 70 : 30), 0, 1), 2);
        float wide = 1 + 0.7F * t / dust;
        int levels = few ? (great ? 5 : 3) : great ? 9 : 5, round = few ? 2 : 3;
        for (int i = 0; i < levels; i++) {
            float q = (i + 0.5F) / levels;
            float w = crater * (0.45F + 0.3F * q + 0.85F * smooth(0.65F, 1, q)) * wide * (wet ? 0.6F : 1);
            double y = o.y - crater * 0.35F + height * q * rise;
            float[] tint = wet ? mix(STEAM_LOW, STEAM, q) : mix(SMOKE, DUST, q);
            // Molten rock glows through the bottom of it at first (steam has nothing burning in it).
            float heat = i == 0 && !wet ? 0.3F * (1 - smooth(0, great ? 60 : 25, t)) : 0;
            CloudMesh.Shade shade = wet ? mist(c, tint) : Shades.smoke(c, tint, heat);
            float alpha = 0.72F * gone * (1 - 0.4F * q) * smooth(0, 0.15F, rise - q * 0.6F + 0.15F) * (wet ? 0.4F : 1);
            for (int j = 0; j <= round; j++) {
                float ang = j * TWO_PI / round + i * 0.9F + t * 0.004F, r = j == 0 ? 0 : w * 0.55F;
                float s = w * (j == 0 ? 0.8F : 0.62F) * (0.85F + 0.3F * hash(seed, i * 7 + j + 200));
                c.cloud(o.add(cos(ang) * r, y - o.y + hash(seed, i * 7 + j + 220) * w * 0.2F, sin(ang) * r), s, s * 0.8F, s,
                        i * 5 + j, ang, alpha, shade, CloudMesh.ULTRA);
            }
        }
    }

    /**
     * Steam and spray: white all over, a little brighter on top and in its bulges, never darker than three quarters (smoke's
     * shading, dark on its sides and underneath, made white steam read as grey smoke).
     */
    private static CloudMesh.Shade mist(Canvas c, float[] base) {
        float day = 0.55F + 0.45F * c.daylight;
        return (nx, ny, nz, bump, wx, wy, wz, rgb) -> {
            float light = day * Mth.clamp(0.9F + 0.12F * ny + 0.25F * bump, 0.75F, 1.08F);
            rgb[0] = Mth.clamp(base[0] * light, 0, 1);
            rgb[1] = Mth.clamp(base[1] * light, 0, 1);
            rgb[2] = Mth.clamp(base[2] * light, 0, 1);
        };
    }

    /** Whether a landing at {@code o} came down in water, as this client has it (the server asks {@code Meteors.wet}). */
    private static boolean wet(Vec3 o) {
        var level = Minecraft.getInstance().level;
        if (level == null) return false;
        // The server's own question, so a frozen lake splashes in the drawing as it does in the world.
        return com.jayptucker.heroesevolved.meteor.Meteors.wet(level, BlockPos.containing(o));
    }

    /**
     * A landing in water: a crown of water thrown up round the hole, a flared curtain with a ragged white lip and fingers
     * of water off its highest points, rising and falling back under gravity; then, as the hole closes, a jet climbing
     * out of the middle with a cap of foam; drops thrown from both in arcs; rings of foam running out over the surface, a
     * slick of foam left where it struck, boiling in the middle while the meteorite under it is still hot. Its size is the
     * crater it would have dug.
     */
    private static void splash(Canvas c, Vec3 o, boolean great, float crater, float t, float dust, float gone, int seed, boolean few) {
        Vec3 sea = o.add(0, -0.4, 0);
        // The crown: up and back down in about the time a throw that high takes.
        float crownTicks = great ? 80 : 30, u = t / crownTicks;
        if (u < 1) {
            float h = crater * 1.5F * sin(PI * u), base = crater * (0.4F + 0.6F * smooth(0, 0.5F, u)), k = 1 - smooth(0.75F, 1, u);
            Canvas.Pattern lip = (theta, phi) -> 0.72F + 0.16F * sin(theta * 7 + seed) + 0.12F * sin(theta * 17 + seed * 0.37F);
            if (h > 0.3F) {
                water(c, sea, h, v -> base * (1 + 0.5F * v * v), lip, 0.8F * k, 0.3F, few);
                if (c.soft()) {
                    // Fingers of water off the lip, arcing out and over, breaking into drops at their ends.
                    int fingers = few ? 6 : great ? 18 : 10;
                    for (int i = 0; i < fingers; i++) {
                        float theta = (i + hash(seed, i + 300) * 0.6F) * TWO_PI / fingers, edge = lip.at(theta, 0);
                        float r0 = base * (1 + 0.5F * edge * edge), up = h * (0.25F + 0.35F * hash(seed, i + 320)) * (1 - u * 0.5F);
                        Vec3 out = new Vec3(cos(theta), 0, sin(theta));
                        Vec3 from = sea.add(out.scale(r0)).add(0, h * edge, 0);
                        Vec3[] spine = new Vec3[5];
                        float[] width = new float[5], alpha = new float[5];
                        float w = crater * (great ? 0.06F : 0.08F) + 0.06F;
                        for (int j = 0; j < 5; j++) {
                            float q = j / 4F;
                            // Up and out, the end curling over as it starts to fall.
                            spine[j] = from.add(out.scale(up * 0.6 * q)).add(0, up * (1.6 * q - 0.75 * q * q), 0);
                            width[j] = w * (1 - 0.8F * q);
                            alpha[j] = k * (0.85F - 0.35F * q);
                        }
                        c.ribbon(spine, width, FOAM, alpha);
                        for (int d = 0; d < 3; d++) {
                            Vec3 drop = spine[4].add(out.scale(up * (0.08 + 0.07 * d))).add(0, -up * (0.05 + 0.09 * d), 0);
                            c.line(drop.add(0, up * 0.06, 0), drop, w * 0.35F, FOAM, 0, 0.75F * k);
                        }
                    }
                }
            }
        }
        // The jet, out of the middle as the hole closes, falling back into its own foam.
        float jetFrom = crownTicks * 0.55F, jetTicks = great ? 100 : 40, w = (t - jetFrom) / jetTicks;
        if (w > 0 && w < 1) {
            float h = crater * (great ? 2.3F : 2) * sin(PI * w), k = 1 - smooth(0.7F, 1, w), thick = crater * (great ? 0.24F : 0.3F);
            if (h > 0.3F) {
                // Closed in a dome: a column that opens at the top shows its unlit inside from below, a dark hole.
                water(c, sea, h, v -> thick * (v < 0.8F ? 1.15F - 0.45F * v : 0.79F * (float) Math.sqrt(Math.max(0, 1 - Mth.square((v - 0.8F) / 0.2F)))),
                        Canvas.PLAIN, 0.6F * k, 0.8F, few);
                if (c.soft()) {
                    // Its sheath: white water churning up it, puffs of spray narrowing toward the top (the smooth core alone
                    // read as a grey rod).
                    int sheath = few ? 3 : 7;
                    CloudMesh.Shade froth = mist(c, FOAM);
                    for (int i = 0; i < sheath; i++) {
                        float q = (i + 0.5F) / sheath, r = thick * (1.25F - 0.55F * q) * (0.9F + 0.25F * hash(seed, i + 640));
                        c.cloud(sea.add(0, h * q * 0.92F, 0), r, r * 1.3F, r, seed + i * 11, t * 0.03F + i, 0.42F * k, froth);
                    }
                    // Its head breaks into spray: a white puff on the dome and broad sheets falling outward all round.
                    Vec3 top = sea.add(0, h * 0.97, 0);
                    c.cloud(top, thick * 1.5F, thick * 1.1F, thick * 1.5F, seed + 3, t * 0.02F, 0.5F * k, froth);
                    int plume = few ? 5 : 9;
                    float fall = thick * 2.2F + h * 0.16F;
                    for (int i = 0; i < plume; i++) {
                        float theta = (i + hash(seed, i + 600) * 0.5F) * TWO_PI / plume;
                        Vec3 out = new Vec3(cos(theta), 0, sin(theta));
                        Vec3[] spine = new Vec3[4];
                        for (int j = 0; j < 4; j++) {
                            float q = j / 3F;
                            spine[j] = top.add(out.scale(thick * 0.5 + fall * 0.7 * q)).add(0, fall * (0.3 * q - 0.9 * q * q), 0);
                        }
                        float pw = thick * 1.1F;
                        c.ribbon(spine, new float[] {pw, pw * 0.9F, pw * 0.6F, pw * 0.2F}, FOAM, new float[] {0.65F * k, 0.55F * k, 0.4F * k, 0.15F * k});
                    }
                }
            }
        }
        if (!c.soft()) return;
        // Drops thrown off the crown and the jet in arcs, streaks along their flight.
        int drops = few ? 10 : great ? 48 : 18;
        float g = great ? 0.03F : 0.04F;
        for (int i = 0; i < drops; i++) {
            float theta = hash(seed, i + 400) * TWO_PI, start = hash(seed, i + 420) * crownTicks * 0.5F, tt = t - start;
            if (tt <= 0) continue;
            float out = (great ? 0.35F : 0.16F) * (0.4F + hash(seed, i + 440)), up = (great ? 0.9F : 0.4F) * (0.5F + 0.7F * hash(seed, i + 460));
            double y = up * tt - g * tt * tt / 2;
            if (y < 0) continue;
            float r = crater * 0.5F + out * tt;
            Vec3 p = o.add(cos(theta) * r, y, sin(theta) * r), vel = new Vec3(cos(theta) * out, up - g * tt, sin(theta) * out);
            float size = (great ? 0.16F : 0.07F) * (0.6F + hash(seed, i + 480));
            c.line(p.subtract(vel.scale(1.6)), p, size, FOAM, 0, 0.8F);
        }
        // Rings of foam running out over the water, one after another.
        float speed = great ? 0.35F : 0.2F, life = great ? 160 : 60;
        for (int i = 0; i < 3; i++) {
            float tt = t - i * (great ? 14 : 6);
            if (tt <= 0 || tt > life) continue;
            float k = (1 - smooth(life * 0.4F, life, tt)) * gone;
            c.ring(o.add(0, 0.06, 0), UP, crater * 0.8F + speed * tt, crater * 0.05F + 0.15F, 0, TWO_PI, FOAM, 0.55F * k);
            c.ring(o.add(0, 0.05, 0), UP, crater * 0.8F + speed * tt, crater * 0.14F + 0.4F, 0, TWO_PI, THIN, 0.2F * k);
        }
        // The slick left where it struck, and the water boiling over the meteorite while it is hot.
        float slick = smooth(crownTicks * 0.4F, crownTicks, t) * gone;
        c.disc(o.add(0, 0.04, 0), UP, crater * (1.2F + 0.6F * smooth(0, dust * 0.4F, t)), FOAM, 0.45F * slick, 0);
        float hot = 1 - smooth(dust * 0.2F, dust * 0.6F, t);
        int bubbles = few ? 4 : great ? 14 : 6;
        for (int i = 0; i < bubbles && hot > 0.01F; i++) {
            float period = 14 + 10 * hash(seed, i + 500), phase = (t + hash(seed, i + 510) * period) / period;
            int round = (int) phase;
            float k = phase - round, theta = hash(seed, i * 31 + round) * TWO_PI;
            float r = crater * 0.7F * (float) Math.sqrt(hash(seed, i * 37 + round + 7));
            c.ring(o.add(cos(theta) * r, 0.07, sin(theta) * r), UP, (great ? 0.6F : 0.25F) + (great ? 1.6F : 0.7F) * k,
                    great ? 0.12F : 0.06F, 0, TWO_PI, FOAM, 0.7F * (1 - k) * hot);
        }
    }

    /**
     * Water turned round an upright axis from {@code base}: {@code height} tall, its radius from {@code radius} (by height
     * fraction), its top edge at {@code top} (a fraction of the height, by the angle round), sea-blue low, paler up to a white
     * lip ({@code pale} more white throughout: thrown water is mostly spray), and lit by the sun on whichever side faces the
     * camera. Drawn with normal blending, so it reads as water and not
     * as light (Hydrokinesis's rule).
     */
    private static void water(Canvas c, Vec3 base, float height, Canvas.Profile radius, Canvas.Pattern top, float alpha, float pale,
                              boolean few) {
        if (!c.soft() || alpha < 0.01F) return;
        int rows = few ? 5 : 14, cols = few ? 20 : 40;
        Vec3 cam = c.camera();
        Vec3[][] p = new Vec3[cols + 1][rows + 1];
        for (int j = 0; j <= cols; j++) {
            float theta = j * TWO_PI / cols, edge = Mth.clamp(top.at(theta, 0), 0.05F, 1);
            for (int i = 0; i <= rows; i++) {
                float v = i / (float) rows * edge, r = radius.at(v);
                p[j][i] = base.add(cos(theta) * r, v * height, sin(theta) * r);
            }
        }
        float[] lit = new float[3];
        for (int j = 0; j < cols; j++)
            for (int i = 0; i < rows; i++) {
                Vec3 a = p[j][i], b = p[j + 1][i], d = p[j + 1][i + 1], e = p[j][i + 1];
                Vec3 n = b.subtract(a).cross(e.subtract(a));
                if (n.lengthSqr() < 1e-8) continue;
                n = n.normalize();
                if (n.dot(cam.subtract(a.add(d).scale(0.5))) < 0) n = n.scale(-1);
                float v = (i + 0.5F) / rows;
                float[] tint = v < 0.6F ? mix(SEA, THIN, v / 0.6F) : mix(THIN, FOAM, (v - 0.6F) / 0.4F);
                float[] col = c.lit((float) n.x, (float) n.y, (float) n.z, mix(tint, FOAM, pale), lit);
                float a0 = alpha * (0.55F + 0.35F * i / rows), a1 = alpha * (0.55F + 0.35F * (i + 1) / rows);
                c.tri(a, b, d, col, a0, a0, a1);
                c.tri(a, d, e, col, a0, a1, a1);
            }
    }

    /**
     * The ground's height under {@code x, z} as this client has it, under any tree standing there (a ring laid over the
     * heightmap climbed every crown it passed), or {@code near} where it can't tell (not loaded, or far off it). The server
     * sends the client only the heightmaps that count leaves, so it looks down past leaves and logs itself.
     */
    private static double ground(double x, double z, double near) {
        var level = Minecraft.getInstance().level;
        if (level == null) return near;
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
        if (y <= level.getMinBuildHeight() + 1 || Math.abs(y - near) > 24) return near;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(Mth.floor(x), y - 1, Mth.floor(z));
        for (int i = 0; i < 32; i++) {
            BlockState s = level.getBlockState(p);
            if (!s.is(BlockTags.LEAVES) && !s.is(BlockTags.LOGS) && !(s.isAir() && i > 0)) break;
            p.move(0, -1, 0);
        }
        return p.getY() + 1;
    }

    /**
     * A blow landing on a meteor (Matter Assembly's rule: every hit answers): a white flash on the struck face, a ring on
     * its plane, and chips of crust and crystal thrown off it, more and faster the harder the blow (the seed's low byte).
     */
    private static void hit(Canvas c, Active a, float t) {
        Vec3 cam = c.camera();
        Vec3 face = a.origin(), middle = a.target();
        double dist = face.distanceTo(cam), k = dist > FAR ? FAR / dist : 1;
        Vec3 at = cam.add(face.subtract(cam).scale(k));
        float rock = Math.max(0.4F, a.scale()) * (float) k, life = a.piece().ticks;
        float hard = (a.seed() & 0xFF) / 255F, f = Mth.clamp((life - t) / 8, 0, 1);
        Vec3 out = face.subtract(middle);
        out = out.lengthSqr() < 1.0E-4 ? UP : out.normalize();
        int seed = a.seed() * 7 + (int) (a.start() & 0xFFFF);
        if (c.glow()) {
            float flash = Mth.clamp(1 - t / 4, 0, 1);
            c.glow(at, rock * (0.8F + 1.2F * hard) * (0.6F + flash), WHITE, flash * (0.6F + 0.4F * hard));
            c.glow(at, rock * (1.4F + 1.6F * hard), TEAL, f * 0.35F);
            float spread = 1 - (float) Math.pow(1 - Mth.clamp(t / 10, 0, 1), 3);
            c.ring(at.add(out.scale(0.05F)), out, rock * (0.3F + (0.9F + 1.3F * hard) * spread), rock * 0.06F + 0.03F, 0, TWO_PI,
                    PALE, f * (0.5F + 0.4F * hard) * (1 - spread * 0.5F));
        }
        if (c.solid()) {
            int chips = (minimal() ? 3 : 5) + Math.round((minimal() ? 3 : 9) * hard);
            Vec3 side = Math.abs(out.y) > 0.9 ? new Vec3(1, 0, 0) : out.cross(UP).normalize(), lift = side.cross(out).normalize();
            for (int i = 0; i < chips; i++) {
                float az = hash(seed, i) * TWO_PI, spread = 0.35F + 0.55F * hash(seed, i + 20);
                Vec3 dir = out.add(side.scale(cos(az) * spread)).add(lift.scale(sin(az) * spread)).normalize();
                float speed = rock * (0.12F + 0.22F * hard) * (0.6F + 0.8F * hash(seed, i + 40));
                Vec3 p = at.add(dir.scale(speed * t)).add(0, -0.012 * rock * t * t, 0);
                float s = rock * (0.06F + 0.07F * hash(seed, i + 60)) * (0.7F + 0.6F * hard);
                rock(c, p, s * 1.3F * f, dir, t * 0.4F + i, seed + i, i % 3 == 0 ? 1 : 0.2F, 0, TEAL, PALE, false);
            }
        }
    }

    /** Cracked apart in the sky: a burst of white and teal, and shards of crust flying out of it. */
    private static void shatter(Canvas c, Active a, float t) {
        Vec3 o = a.origin();
        Vec3 cam = c.camera();
        double dist = o.distanceTo(cam), k = dist > FAR ? FAR / dist : 1;
        Vec3 at = cam.add(o.subtract(cam).scale(k));
        float rock = Math.max(0.5F, a.scale()) * (float) k, life = a.piece().ticks, f = Mth.clamp((life - t) / 10, 0, 1);
        int seed = a.seed();
        if (c.glow()) {
            float flash = Mth.clamp(1 - t / 6, 0, 1);
            c.glow(at, rock * 6 * (0.5F + flash), WHITE, flash);
            c.glow(at, rock * 9, TEAL, f * 0.4F);
            c.ring(at, UP, rock * (2 + 8 * Mth.clamp(t / 12, 0, 1)), rock * 0.2F, 0, TWO_PI, PALE, f * 0.7F);
        }
        if (c.solid()) {
            for (int i = 0; i < 12; i++) {
                float az = hash(seed, i) * TWO_PI, el = (hash(seed, i + 20) - 0.5F) * PI;
                Vec3 dir = new Vec3(cos(az) * cos(el), sin(el), sin(az) * cos(el));
                Vec3 p = at.add(dir.scale(rock * 0.4F * t));
                float s = rock * 0.25F * (0.6F + hash(seed, i + 40));
                rock(c, p, s * 1.4F * f, dir, t * 0.2F + i, seed + i, i % 3 == 0 ? 1 : 0.4F, 0, TEAL, WHITE, false);
            }
        }
        if (c.glow()) for (int i = 0; i < 8; i++) {
            float az = hash(seed, i + 60) * TWO_PI, el = (hash(seed, i + 80) - 0.5F) * PI;
            Vec3 dir = new Vec3(cos(az) * cos(el), sin(el), sin(az) * cos(el));
            Vec3 p = at.add(dir.scale(rock * 0.5F * t));
            c.line(p.subtract(dir.scale(rock * 0.8F)), p, rock * 0.08F, mix(TEAL, WHITE, 0.4F), 0, f * 0.8F);
        }
    }
}
