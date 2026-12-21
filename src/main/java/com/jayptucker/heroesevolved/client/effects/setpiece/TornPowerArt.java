package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.endgame.hole.HoleGeometry;
import com.jayptucker.heroesevolved.motion.BodyAnchors;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Map;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.mix;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static net.minecraft.util.Mth.TWO_PI;
import static net.minecraft.util.Mth.clamp;
import static net.minecraft.util.Mth.cos;
import static net.minecraft.util.Mth.sin;

/**
 * A power torn out of someone as the black hole draws them in (endgame/hole/BlackHole.tearPower; the user, December 21,
 * 2026: "their body glows their power's accent color and you see it get ripped into the black hole"). In the power's own
 * colour, shapes only:
 * <ul>
 *   <li>Their body lights up in it ({@code render/TornPowerLayer}), brightest through the middle of the pull, and drains
 *   as the last of it goes.</li>
 *   <li>Strands of it are drawn out of the chest, both shoulders and the head, and dragged into the heart along the curve
 *   every block it eats flies ({@link HoleGeometry#flying}), thickening as the pull grows, with beads of light running
 *   down them into the dark, faster and faster. Near the end their ends tear free of the body and whip in after it.</li>
 *   <li>Chips of the colour peel off the body and fly in along the strands, tumbling, smaller as they near the dark.</li>
 *   <li>Where they go in, the hole's disc takes the colour: a ring round its heart.</li>
 *   <li>As it takes them (or the pull's time is up) the rip: the last of it torn off them in one piece, a stretched shape
 *   of their body flung into the heart, a flash where they were and a ring as the dark swallows it.</li>
 * </ul>
 * The pull's length and the colour are the server's (the piece's scale and seed), so the rip lands as it takes them.
 */
public final class TornPowerArt {
    private static final float[] WHITE = rgb(0xFFFFFF);
    /** Where each torn body was last seen (it is gone from sight once the hole takes it), and when it went. */
    private static final Map<Long, Vec3> LAST = new HashMap<>();
    private static final Map<Long, Float> GONE = new HashMap<>();

    private TornPowerArt() {}

    /** How strongly {@code entity}'s body glows with the power being torn out of it now (TornPowerLayer), 0 to 1. */
    public static float glow(int entity, float partial) {
        Active a = SetPieceClient.boundTo(com.jayptucker.heroesevolved.styles.Piece.END_HOLE_POWER, entity);
        if (a == null) return 0;
        float t = a.age(partial), k = t / length(a);
        return HoleGeometry.tornGlow(k) * (k < 1 ? 1 : 0);
    }

    /** The colour of the power being torn out of {@code entity} now (0xRRGGBB), or -1. */
    public static int color(int entity) {
        Active a = SetPieceClient.boundTo(com.jayptucker.heroesevolved.styles.Piece.END_HOLE_POWER, entity);
        return a == null ? -1 : a.seed() & 0xFFFFFF;
    }

    private static float length(Active a) { return Math.max(4, a.scale() * 10); }

    static void draw(Canvas c, Active a, float t) {
        float length = length(a);
        long key = (long) a.entity() << 32 ^ a.start();
        if (t < 1) { LAST.remove(key); GONE.remove(key); }
        if (LAST.size() > 64) { LAST.clear(); GONE.clear(); }
        float[] accent = rgb(a.seed() & 0xFFFFFF), light = mix(accent, WHITE, .5F);
        Vec3 core = a.origin();
        Entity e = a.bound(c);
        boolean gone = e == null || !e.isAlive() || e.isSpectator();
        Vec3 feet;
        if (!gone) { feet = e.getPosition(c.partial); LAST.put(key, feet); }
        else feet = LAST.getOrDefault(key, a.target());
        // The rip: when it takes them, or when the pull's time is up, whichever comes first.
        float rip = gone ? GONE.computeIfAbsent(key, k -> t) : t >= length ? length : -1;
        if (rip >= 0 && t - rip <= HoleGeometry.TORN_RIP) rip(c, feet, core, (t - rip) / HoleGeometry.TORN_RIP, accent, light, a.seed());
        if (rip >= 0 || gone) return;
        float k = t / length;
        pull(c, e, feet, core, k, t, accent, light, a.seed());
    }

    /** The pull, {@code k} (0 to 1) of the way through: strands, beads and chips going in, the disc taking the colour. */
    private static void pull(Canvas c, Entity e, Vec3 feet, Vec3 core, float k, float t, float[] accent, float[] light, int seed) {
        float comfort = VisualComfort.reduceFlashing() ? .55F : 1;
        float strength = HoleGeometry.tornGlow(k), grip = Canvas.smooth(0, .55F, k);
        // Where the strands leave the body: the chest, both shoulders and the head (each moves with the body's pose).
        Vec3 chest = feet.add(0, e.getBbHeight() * .58, 0);
        Vec3[] roots = e instanceof LivingEntity body
                ? new Vec3[]{chest, BodyAnchors.shoulder(body, c.partial, true), BodyAnchors.shoulder(body, c.partial, false),
                feet.add(0, e.getBbHeight() * .9, 0).add(BodyAnchors.neck(body, c.partial))}
                : new Vec3[]{chest, chest.add(0, .3, 0), chest.add(0, -.3, 0), chest.add(0, .6, 0)};
        int turn = (seed & 1) == 0 ? 1 : -1;
        if (c.glow()) {
            // The light round the body: the power stirring in it.
            c.glow(chest, 1.6F + .6F * strength, accent, .38F * strength * comfort);
            c.glow(chest, .7F, light, .3F * strength * comfort);
            int n = 18;
            for (int s = 0; s < roots.length; s++) {
                Vec3 root = roots[s];
                // The strand reaches out to the heart early on; near the end its body end tears free and follows it in.
                float head = Canvas.smooth(0, .35F, k + s * .03F), tail = Canvas.smooth(HoleGeometry.TORN_DRAIN, 1, k);
                if (head <= tail + .01F) continue;
                Vec3[] points = new Vec3[n + 1];
                float[] width = new float[n + 1], alpha = new float[n + 1], core0 = new float[n + 1];
                float base = (s == 0 ? .22F : .14F) * (.4F + .9F * grip);
                for (int i = 0; i <= n; i++) {
                    float q = tail + (head - tail) * i / n;
                    // Writhing as it's dragged: a twist round its own line, less where it's pulled taut.
                    Vec3 p = HoleGeometry.flying(root, core, q, turn * (s % 2 == 0 ? 1 : -1));
                    float wob = .18F * (1 - q) * sin(t * .5F + q * 9 + s * 2);
                    points[i] = p.add(wob * cos(s + q * 4), wob * .6F, wob * sin(s + q * 4));
                    float fade = 1 - clamp((q - .82F) / .18F, 0, 1);
                    width[i] = base * (1 - .55F * q);
                    alpha[i] = (.35F + .65F * strength) * fade;
                    core0[i] = width[i] * .3F;
                }
                c.ribbon(points, scale(width, 2.4F), accent, scale(alpha, .35F * comfort));
                c.ribbon(points, width, light, scale(alpha, .75F));
                c.ribbon(points, core0, WHITE, scale(alpha, comfort));
                // Beads of it running down the strand into the dark, faster as the pull grows.
                int beads = 3;
                for (int b = 0; b < beads; b++) {
                    float speed = .012F + .03F * grip;
                    float q = ((t * speed + b / (float) beads + hash(seed, s * 7 + b)) % 1F) * (head - tail) + tail;
                    Vec3 at = HoleGeometry.flying(root, core, q, turn * (s % 2 == 0 ? 1 : -1));
                    c.glow(at, .45F * (1 - .5F * q), light, .8F * (1 - q) * comfort);
                }
            }
            // The disc round the heart takes the colour where it goes in.
            Vec3 face = c.camera().subtract(core).normalize();
            float r = (float) HoleGeometry.CORE * (1.1F + .1F * sin(t * .4F));
            c.ring(core, face, r, .3F, 0, TWO_PI, accent, .5F * grip * comfort);
        }
        if (c.solid()) {
            // Chips of it peeling off the body and flying in along the strands, tumbling, shrinking toward the dark.
            int chips = 4 + Math.round(8 * grip);
            for (int i = 0; i < chips; i++) {
                float life = 30 - 14 * grip, phase = ((t + hash(seed, i + 90) * life) % life) / life;
                Vec3 root = roots[i % roots.length].add((hash(seed, i + 30) - .5) * .5, (hash(seed, i + 50) - .5) * .7, (hash(seed, i + 70) - .5) * .5);
                Vec3 at = HoleGeometry.flying(root, core, phase * Canvas.smooth(0, .35F, k), (i & 1) == 0 ? turn : -turn);
                float size = .13F * (1 - phase) * (.6F + .8F * hash(seed, i + 110)) * (.5F + .5F * strength);
                if (size < .02F) continue;
                c.box(at, size, size, size, t * .3F + i, t * .25F + i * 2, i, phase < .3F ? light : accent, 1);
            }
        }
    }

    /**
     * The rip, {@code k} (0 to 1) of the way through: the last of it torn off them as a stretched shape of their body
     * flung into the heart, a flash where they were, a ring as the dark swallows it.
     */
    private static void rip(Canvas c, Vec3 feet, Vec3 core, float k, float[] accent, float[] light, int seed) {
        float comfort = VisualComfort.reduceFlashing() ? .5F : 1, fade = 1 - k;
        Vec3 chest = feet.add(0, 1.0, 0);
        int turn = (seed & 1) == 0 ? 1 : -1;
        if (c.glow()) {
            // The flash where it tore out of them.
            float flash = 1 - Canvas.smooth(0, .35F, k);
            c.glow(chest, 1.2F + 2.5F * k, WHITE, .9F * flash * comfort);
            c.glow(chest, 2.2F + 3 * k, accent, .55F * flash * comfort);
            c.ring(chest, c.camera().subtract(chest).normalize(), .6F + 3.5F * k, .2F * fade, 0, TWO_PI, light, fade * comfort);
            // The torn shape: their body's height of it, stretched out along its flight, its head end far ahead.
            float lead = Canvas.smooth(0, .8F, k), trail = Canvas.smooth(.15F, 1, k);
            int n = 14;
            Vec3[] points = new Vec3[n + 1];
            float[] width = new float[n + 1], alpha = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                float q = trail + (lead - trail) * i / n;
                points[i] = HoleGeometry.flying(chest, core, q, turn);
                width[i] = .55F * (1 - .6F * q) * (.4F + .6F * sin((float) i / n * (float) Math.PI));
                alpha[i] = fade;
            }
            c.ribbon(points, scale(width, 2.2F), accent, scale(alpha, .4F * comfort));
            c.ribbon(points, width, light, scale(alpha, .85F));
            c.ribbon(points, scale(width, .3F), WHITE, scale(alpha, comfort));
            // And the dark swallowing it: a ring of its colour round the heart.
            if (k > .55F) {
                float in = (k - .55F) / .45F;
                Vec3 face = c.camera().subtract(core).normalize();
                c.ring(core, face, (float) HoleGeometry.CORE * (1.05F + 1.4F * in), .35F * (1 - in), 0, TWO_PI, light, (1 - in) * comfort);
                c.glow(core, (float) HoleGeometry.CORE * .8F, accent, .5F * (1 - in) * comfort);
            }
        }
        if (c.solid()) {
            // What's left of it on them, flung in after.
            for (int i = 0; i < 8; i++) {
                float q = clamp(k * (1.1F + .3F * hash(seed, i + 200)) - .05F * i, 0, 1);
                if (q <= 0 || q >= 1) continue;
                Vec3 from = chest.add((hash(seed, i + 210) - .5) * .8, (hash(seed, i + 220) - .5) * 1.4, (hash(seed, i + 230) - .5) * .8);
                Vec3 at = HoleGeometry.flying(from, core, q, (i & 1) == 0 ? turn : -turn);
                float size = .16F * (1 - q);
                if (size > .02F) c.box(at, size, size * .8F, size, k * 9 + i, k * 7 + i, i, i % 3 == 0 ? light : accent, 1);
            }
        }
    }

    private static float[] scale(float[] a, float k) {
        float[] out = new float[a.length];
        for (int i = 0; i < a.length; i++) out[i] = a[i] * k;
        return out;
    }
}
