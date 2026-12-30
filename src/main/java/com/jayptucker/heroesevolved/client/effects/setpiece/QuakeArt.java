package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.combat.PowerCombos;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ParticleStatus;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static net.minecraft.util.Mth.*;

/**
 * Shocks through the ground, for Geokinesis's halves of its combos: clear, shimmering pressure rings, with the ground
 * answering in dark cracks and grit. Three primitives draw every piece:
 * <ul>
 *   <li>{@link #pressure}: a ring of warped air whose edge wobbles;</li>
 *   <li>{@link #crack}: a dark jagged fracture, drawn with normal blending so black shows;</li>
 *   <li>{@link #grit}: flecks of dust and stone thrown out and falling.</li>
 * </ul>
 * Palette: {@code CFE6FF} wave, {@code FFFFFF} core, {@code 7FA8D8} deep, {@code A8946E} dust, {@code 2A2622} crack.
 */
final class QuakeArt {
    private static final float[] WAVE = rgb(0xCFE6FF), CORE = rgb(0xFFFFFF), DEEP = rgb(0x7FA8D8), DUST = rgb(0xA8946E),
            CRACK = rgb(0x2A2622), STONE = rgb(0x6E675E);
    private static final Vec3 UP = new Vec3(0, 1, 0);

    private QuakeArt() {}

    // ------------------------------------------------------------------
    // Primitives
    // ------------------------------------------------------------------

    /** A ring of warped air across {@code axis}: a wobbling bright edge, a white core, a soft blue halo. */
    static void pressure(Canvas c, Vec3 at, Vec3 axis, float radius, float width, float alpha, float wobble, float phase) {
        if (alpha < 0.01F || radius < 0.03F) return;
        Vec3 n = axis.lengthSqr() < 1.0E-6 ? UP : axis.normalize();
        Vec3 u = Math.abs(n.y) > 0.9 ? new Vec3(1, 0, 0).cross(n).normalize() : UP.cross(n).normalize(), v = n.cross(u).normalize();
        int points = Math.max(24, Math.min(80, (int) (radius * 20)));
        Vec3[] ring = new Vec3[points + 1];
        for (int i = 0; i <= points; i++) {
            float ang = i * TWO_PI / points, r = radius * (1 + wobble * sin(ang * 6 + phase));
            ring[i] = at.add(u.scale(cos(ang) * r)).add(v.scale(sin(ang) * r));
        }
        if (c.soft()) c.ribbon(ring, width * 3, DEEP, alpha * 0.18F, alpha * 0.18F);
        if (c.glow()) {
            c.ribbon(ring, width, WAVE, alpha * 0.75F, alpha * 0.75F);
            c.ribbon(ring, width * 0.35F, CORE, alpha * 0.6F, alpha * 0.6F);
        }
    }

    /** A dark jagged fracture from one point to another (normal blending, so it shows dark). */
    static void crack(Canvas c, Vec3 from, Vec3 to, int seed, float width, float alpha) {
        if (!c.soft() || alpha < 0.01F) return;
        c.bolt(from, to, seed, 0.12F, width, CRACK, alpha);
    }

    /** Flecks of dust and stone thrown along {@code push} with some spread, slowing and falling over {@code life} ticks. */
    static void grit(Canvas c, Vec3 at, Vec3 push, int count, float spread, float t, float life, int seed) {
        if (!c.soft() || t > life) return;
        float k = t / life, alpha = (1 - k) * 0.85F;
        for (int i = 0; i < count; i++) {
            Vec3 d = new Vec3(hash(seed, i) - 0.5, hash(seed, i + 100) - 0.3, hash(seed, i + 200) - 0.5).scale(spread * 2).add(push);
            Vec3 p = at.add(d.scale(1 - (1 - k) * (1 - k))).add(0, -0.4 * k * k, 0);
            Vec3 tail = p.subtract(d.normalize().scale(0.08));
            c.line(tail, p, 0.035F, i % 3 == 0 ? STONE : DUST, alpha, alpha * 0.6F);
        }
    }

    private static boolean minimal() { return Minecraft.getInstance().options.particles().get() == ParticleStatus.MINIMAL; }

    /**
     * Jawbreaker, the second geokinetic's half ({@code combo/Jawbreaker}): a thin line of strained air along the ground from the
     * quaker through the foe (the warning); the fist lands and a fault tears along it, a ring of pressure racing down it,
     * grit flung up out of it as it gapes; then, as the teeth shut, rings of pressure out along the ground from the foe.
     * Origin the foe's feet, target where the quaker stood, seed the foe's id, scale the foe's height.
     */
    static void jawSplit(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Vec3 feet = a.origin(), quaker = a.target();
        Entity body = c.level.getEntity(a.seed());
        float h = Math.max(.6F, a.scale()), width = body != null ? PowerCombos.width(body) : .6F;
        int split = com.jayptucker.heroesevolved.combo.Jawbreaker.SPLIT, open = com.jayptucker.heroesevolved.combo.Jawbreaker.OPEN,
                land = com.jayptucker.heroesevolved.combo.Jawbreaker.LAND;
        float life = a.piece().ticks, f = fade(t, life, 0, 8);
        Vec3 fault = com.jayptucker.heroesevolved.combo.Jawbreaker.split(feet, quaker);
        double ring = com.jayptucker.heroesevolved.combo.Jawbreaker.ring(width);
        Vec3 from = quaker.add(fault.scale(.7)).add(0, .04, 0), to = feet.add(fault.scale(ring + 2.2)).add(0, .04, 0);
        int seed = a.seed() * 19 + 11;
        // The warning: strained air along where it will tear.
        if (t >= split - 8 && t < split + 2 && c.glow()) {
            float k = smooth(split - 8, split - 2, t), gone = 1 - smooth(split, split + 2, t);
            c.line(from, from.lerp(to, k), .04F, WAVE, .7F * gone * f, .2F * gone * f);
            pressure(c, from.add(0, .05, 0), UP, .25F + .4F * (1 - k), .04F, .8F * gone * f, .05F, t);
        }
        if (t < split) return;
        float age = t - split, run = smooth(0, 3, age), gape = smooth(split, open, t) * (1 - smooth(land + 6, life, t));
        Vec3 head = from.lerp(to, run);
        // The fault: a dark tear, widest through the ring where the ground heaved apart.
        crack(c, from, head, seed, .1F + .14F * gape, f);
        crack(c, from.add(fault.scale(.4)), head, seed + 5, .06F + .1F * gape, f * .8F);
        // The gap: flat on the ground, a dark split where the two halves heaved apart, narrowing to the ends.
        if (c.soft() && gape > .02F) {
            Vec3 across = new Vec3(-fault.z, 0, fault.x);
            double half = (.1 + .8 * com.jayptucker.heroesevolved.combo.Jawbreaker.PART * gape);
            Vec3 a0 = feet.subtract(fault.scale(ring + 1.4)).add(0, .02, 0), a1 = feet.add(fault.scale(ring + 1.4)).add(0, .02, 0);
            Vec3 m0 = feet.subtract(fault.scale(ring * .7)).add(0, .02, 0), m1 = feet.add(fault.scale(ring * .7)).add(0, .02, 0);
            Vec3 l0 = m0.add(across.scale(half)), r0 = m0.subtract(across.scale(half)), l1 = m1.add(across.scale(half)), r1 = m1.subtract(across.scale(half));
            float al = .92F * f;
            c.tri(a0, l0, r0, CRACK, al, al, al);
            c.tri(l0, l1, r1, CRACK, al, al, al);
            c.tri(l0, r1, r0, CRACK, al, al, al);
            c.tri(l1, a1, r1, CRACK, al, al, al);
        }
        // The pressure ring racing down it.
        if (age < 5) pressure(c, head.add(0, .1, 0), UP, .5F + .3F * run, .06F, (1 - age / 5) * f, .12F, t);
        if (age < 4) pressure(c, from.add(0, .1, 0), UP, .4F + 1.6F * age / 4, .07F, (1 - age / 4) * f, .1F, t);
        grit(c, feet, UP.scale(1.2), minimal() ? 6 : 14, .8F, age, 14, seed + 1);
        grit(c, from.lerp(to, .3), UP.scale(.9), minimal() ? 4 : 8, .5F, age, 12, seed + 2);
        // The jaw shuts: rings out along the ground from the foe.
        if (t >= land) {
            float g = t - land;
            for (int k = 0; k < 2; k++) {
                float gk = g - k * 3;
                if (gk < 0 || gk > 10) continue;
                pressure(c, feet.add(0, .08, 0), UP, (float) ring + .2F + 3.2F * gk / 10, .07F, (1 - gk / 10) * f, .08F, t + k);
            }
            grit(c, feet.add(0, h + .2, 0), UP.scale(.8), minimal() ? 5 : 12, .9F, g, 14, seed + 3);
        }
    }

    /**
     * Drop Hammer, the quaker's half ({@code combo/DropHammer}): the stamp's ring at the quaker's feet, faults running out
     * to the foot of each post, rings of pressure climbing both posts and meeting at the beam as the ram shakes loose;
     * then, as it lands, rings out along the ground from the foe and grit thrown up. Origin the foe's feet, target where
     * the engineer stood, seed the foe's id, scale the foe's height.
     */
    static void hammerShock(Canvas c, Active a, float t) {
        if (c.solid()) return;
        Entity quaker = a.bound(c);
        Entity body = c.level.getEntity(a.seed());
        Vec3 feet = a.origin(), engineer = a.target();
        float h = Math.max(.6F, a.scale()), width = body != null ? PowerCombos.width(body) : .6F;
        int drop = com.jayptucker.heroesevolved.combo.DropHammer.DROP, land = com.jayptucker.heroesevolved.combo.DropHammer.LAND;
        float life = a.piece().ticks, f = fade(t, life, 0, 8);
        Vec3 from = quaker != null ? quaker.getPosition(c.partial) : feet.add(2, 0, 0);
        double top = com.jayptucker.heroesevolved.combo.DropHammer.top(h);
        int seed = a.seed() * 23 + 1;
        if (t < drop) return;
        float age = t - drop;
        // The stamp.
        if (age < 6) pressure(c, from.add(0, .08, 0), UP, .4F + 2F * age / 6, .07F, (1 - age / 6) * f, .1F, t);
        for (int side = -1; side <= 1; side += 2) {
            Vec3 post = com.jayptucker.heroesevolved.combo.DropHammer.post(feet, engineer, width, side);
            // A fault out to the post's foot.
            float run = smooth(0, 2, age);
            crack(c, from.add(0, .03, 0), from.lerp(post, run).add(0, .03, 0), seed + side, .08F, f * (1 - smooth(land + 4, life, t)));
            // Pressure climbing it.
            float climb = (age - 1.5F) / 2.5F;
            if (climb >= 0 && climb <= 1.2F) {
                float k = Math.min(1, climb);
                pressure(c, post.add(0, top * k, 0), UP, .32F + .1F * (1 - k), .05F, (1.2F - climb) / 1.2F * f, .12F, t + side);
            }
            grit(c, post, UP.scale(.5), minimal() ? 3 : 6, .25F, age, 10, seed + side * 5);
        }
        // Meeting at the beam: a ring round it as the ram shakes loose.
        if (age >= 3.5F && age < 8 && c.glow()) {
            float k = (age - 3.5F) / 4.5F;
            pressure(c, feet.add(0, top, 0), UP, .5F + 1.5F * k, .06F, (1 - k) * f, .1F, t);
        }
        // The landing: rings out along the ground, grit up round the foe.
        if (t >= land) {
            float g = t - land;
            for (int k = 0; k < 3; k++) {
                float gk = g - k * 2.5F;
                if (gk < 0 || gk > 11) continue;
                pressure(c, feet.add(0, .08, 0), UP, 1F + 4F * gk / 11, .08F, (1 - gk / 11) * f, .08F, t + k);
            }
            grit(c, feet, UP.scale(1.1), minimal() ? 6 : 16, 1.1F, g, 16, seed + 9);
        }
    }

    /**
     * Earthfall, the quaker's half ({@code combo/Earthfall}): the warning, a ring of strained air on the ground where it will
     * land, filling as the dive comes down; at the blow the stamp's ring, slabs of the ground tipped up in a ring round the
     * crater and falling back, cracks out to them, pressure rings rolling out and grit thrown up. Origin the foe's feet,
     * seed the foe's id.
     */
    static void earthfallRing(Canvas c, Active a, float t) {
        Vec3 feet = a.origin();
        int dive = com.jayptucker.heroesevolved.combo.Earthfall.DIVE, land = com.jayptucker.heroesevolved.combo.Earthfall.LAND;
        float life = a.piece().ticks, f = fade(t, life, 0, 8);
        float reach = (float) com.jayptucker.heroesevolved.combat.PowerCombos.SPLASH_RADIUS;
        int seed = a.seed() * 29 + 3;
        // The warning: where it will land, filling round as the dive comes down.
        if (t >= dive - 4 && t < land && c.glow()) {
            float fill = smooth(dive - 4, land, t);
            pressure(c, feet.add(0, .06, 0), UP, reach, .03F, .35F * f, 0, t);
            if (fill > .01F) c.ring(feet.add(0, .07, 0), UP, reach, .06F, 0, TWO_PI * fill, WAVE, .85F * f);
        }
        if (t < land) return;
        float age = t - land;
        // Slabs of the ground tipped up in a ring round the crater, then dropping back.
        EarthArt.Rock rock = EarthArt.ground(c, feet);
        // Thick slabs heaved up steep, inner edge high, like the lip of a crater; a few chunks thrown up between them.
        int slabs = minimal() ? 8 : 12;
        float up = smooth(0, 2.5F, age) * (1 - smooth(12, 20, age));
        for (int i = 0; i < slabs && up > .01F; i++) {
            float ang = i * TWO_PI / slabs + hash(seed, i) * .2F, r = 1.9F + .45F * hash(seed, i + 20);
            float tip = (.85F + .35F * hash(seed, i + 40)) * up;
            Vec3 at = feet.add(cos(ang) * r, -.25 + .55 * up, sin(ang) * r);
            EarthArt.block(c, at, .62F, .3F, .95F, ang + HALF_PI, -tip, (hash(seed, i + 60) - .5F) * .35F * up, rock);
        }
        for (int i = 0; i < (minimal() ? 4 : 9) && age < 14; i++) {
            float ang = hash(seed, i + 100) * TWO_PI, out = 1.2F + 2.2F * hash(seed, i + 110), k = age / 14;
            float rise = 3.4F * k - 4.2F * k * k;
            if (rise < -.1F) continue;
            Vec3 at = feet.add(cos(ang) * out * (.4F + .6F * k), .2 + rise, sin(ang) * out * (.4F + .6F * k));
            EarthArt.chunk(c, at, .24F + .14F * hash(seed, i + 120), age * .5F + i, age * .3F, 0, rock, 1, seed + i);
        }
        // Cracks out to them.
        float grow = smooth(0, 2, age), gone = 1 - smooth(life - land - 10, life - land, age);
        for (int i = 0; i < (minimal() ? 6 : 10); i++) {
            float ang = i * TWO_PI / 10 + hash(seed, i + 80) * .4F, len = (2.4F + 1.4F * hash(seed, i + 90)) * grow;
            crack(c, feet.add(0, .03, 0), feet.add(cos(ang) * len, .03, sin(ang) * len), seed + i, .07F, gone * f);
        }
        // The stamp's rings rolling out, and grit.
        for (int k = 0; k < 3; k++) {
            float g = age - k * 2.5F;
            if (g < 0 || g > 12) continue;
            pressure(c, feet.add(0, .1, 0), UP, 1F + (reach + 1.5F) * g / 12, .09F, (1 - g / 12) * f, .1F, t + k);
        }
        grit(c, feet, UP.scale(1.4), minimal() ? 8 : 20, 1.6F, age, 18, seed + 7);
    }
}
