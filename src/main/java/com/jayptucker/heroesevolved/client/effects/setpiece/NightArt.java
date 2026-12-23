package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.BodyTrace;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.mimicry.MimicColors;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.clock;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.easeOut;
import static com.jayptucker.heroesevolved.client.effects.setpiece.AuroraShapes.unit;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;

/**
 * The new world's nights ({@code nights/}). Two hands:
 * <ul>
 *   <li><b>The seam among the trees</b> ({@code NIGHT_SEAM}): the Endborn's own violet lens ({@link FreighterArt#lens}), opening
 *       slowly, with its light lying on the grass and the trunks round it, and blades of grass lifting into it. It shuts
 *       behind whoever stepped out.</li>
 *   <li><b>Fallen light</b>: an old power in a monster lights the monster up in that power's colour ({@link #lit}, called for
 *       every gifted mob of that origin), so it is found from far off at night: strands of light that climb off its body,
 *       and its colour thrown on the ground round it. A piece of it used ({@code FALLEN_LIGHT_TAKEN}) runs out of the hand,
 *       up the arm and through the body.</li>
 * </ul>
 * Palette: violet {@code B56CFF}, the power's own colour ({@link MimicColors}), grass {@code 5E7F3E}.
 */
final class NightArt {
    private static final float[] SEAM = rgb(0xB56CFF), GRASS = rgb(0x5E7F3E), DRY = rgb(0xA8923F);
    /** How far off a lit one is still drawn: about as far as the game sends a monster at all. */
    private static final double FAR = 128;
    /** Within this it also throws light on what is round it. */
    private static final double NEAR = 56;

    private NightArt() {}

    static void draw(Canvas c, Active a, float t) {
        switch (a.piece()) {
            case NIGHT_SEAM -> seam(c, a, t);
            case FALLEN_LIGHT_TAKEN -> taken(c, a, t);
            default -> { }
        }
    }

    // ------------------------------------------------------------------ the seam

    private static void seam(Canvas c, Active a, float t) {
        int opens = Math.max(1, a.seed());
        float k = smooth(0, opens, t), shut = 1 - smooth(opens + 14, opens + 34, t);
        if (shut <= 0 || t < 0) return;
        Vec3 at = a.origin();
        // A hair of light first, which is all anybody sees for a while; then it opens as somebody comes.
        FreighterArt.lens(c, at, 3.1, Math.max(.05F, k * k) * shut, Math.min(1, t / 8) * shut, t * .6F);
        float seed = hash(at.hashCode(), 3) * 9;
        Radiance.lamp(c, at.add(0, 1.5, 0), 7.5F, SEAM, (.25F + .75F * k) * shut, true, 0, seed);
        Radiance.glow(c, at.add(0, 1.55, 0), 1.5F + k, SEAM, .3F * (.3F + .7F * k) * shut, 0, .5F, seed);
        if (c.solid()) for (int i = 0; i < 9; i++) {
            // Grass, a blade at a time, off the ground and in.
            float in = (t * .022F + hash(7, i)) % 1, turn = hash(i, 3) * Mth.TWO_PI + in * 2, r = (1 - in * in) * 1.7F, size = .05F * shut * (1 - in * .5F) * Math.min(1, in * 8);
            c.box(at.add(Mth.cos(turn) * r, .08 + in * in * 1.6, Mth.sin(turn) * r), size * .4F, size * 1.7F, size * .4F, turn, in * 6, in * 3, i % 3 == 0 ? DRY : GRASS, 1);
        }
    }

    // ------------------------------------------------------------------ fallen light

    /** A monster with an old power in it, in that power's colour {@code tint}. */
    static void lit(Canvas c, LivingEntity body, Vec3 feet, float[] tint, boolean boss) {
        double d = feet.distanceTo(c.camera());
        if (c.solid() || d > FAR) return;
        float time = clock(c), seed = body.getId() % 23 * .37F, breath = .82F + .18F * Mth.sin(time * .07F + seed), big = boss ? 1.35F : 1;
        double high = body.getBbHeight(), wide = body.getBbWidth() * .5;
        Vec3 chest = feet.add(0, high * .62, 0);
        // It swells a little with distance, so the last thing left of it at the edge of sight is still its colour.
        float off = (float) Mth.clamp((d - 18) / 70, 0, 1);
        Radiance.glow(c, chest, (1.1F + 1.6F * off) * big, tint, (.34F + .3F * off) * breath, .1F + .25F * off, .55F, seed);
        if (d > NEAR) return;
        Radiance.lamp(c, chest, 6.5F * big, tint, .75F * breath, true, 0, seed);
        // Strands of it climb off the body and are gone over its head.
        int strands = d > 26 ? 3 : 5;
        for (int i = 0; i < strands; i++) {
            float run = (time * .013F + i / (float) strands + seed) % 1, turn = i * 2.4F + seed + time * .012F;
            int n = 9;
            Vec3[] line = new Vec3[n];
            float[] w = new float[n], a = new float[n];
            for (int j = 0; j < n; j++) {
                float u = j / (n - 1F), at = run * 1.25F - .35F + u * .4F, up = unit(at);
                double r = (wide + .1) * (1 - .45 * up) + .07 * Mth.sin(at * 11 + i);
                line[j] = feet.add(Mth.cos(turn + at * 2.1F) * r, high * (.12 + 1.1 * at), Mth.sin(turn + at * 2.1F) * r);
                w[j] = .055F * big * Mth.sin(Mth.PI * u) + .012F;
                a[j] = .8F * breath * Mth.sin(Mth.PI * u) * smooth(0, .12F, at) * (1 - smooth(.82F, 1.05F, at));
            }
            Radiance.plasma(c, line, w, a, tint, .5F, .45F, seed + i);
        }
    }

    /** A piece used: out of the hand, up the arm, through the body, and out of it. */
    private static void taken(Canvas c, Active a, float t) {
        if (c.solid() || !(a.bound(c) instanceof LivingEntity body) || !body.isAlive() || t < 0 || t > 34) return;
        float[] tint = rgb(MimicColors.color(a.seed() >> 1));
        boolean main = (a.seed() & 1) == 0, self = ConjureArt.self(body);
        BodyTrace.follow(body);
        Vec3 hand = AuroraShapes.hand(c, body, main), feet = body.getPosition(c.partial()), chest = feet.add(0, body.getBbHeight() * .7, 0);
        float seed = body.getId() % 19 * .43F, held = (1 - smooth(6, 13, t));
        // The piece itself, burning down in the fingers.
        Radiance.glow(c, hand, self ? .16F : .42F, tint, .8F * held, .5F, .5F, seed);
        BodyTrace.Limbs l = self ? null : BodyTrace.of(body);
        float env = smooth(2, 8, t) * (1 - smooth(20, 34, t));
        if (l != null) {
            int side = l.hand[0].distanceToSqr(hand) <= l.hand[1].distanceToSqr(hand) ? 0 : 1;
            Vec3[] arm = StirArt.skin(c, StirArt.fine(l.hand[side], l.elbow[side], l.shoulder[side], l.chest));
            float at = easeOut((t - 1) / 13) * 1.15F;
            float[] w = new float[arm.length], al = new float[arm.length];
            for (int i = 0; i < arm.length; i++) {
                float u = i / (arm.length - 1F), near = (float) Math.exp(-(u - at) * (u - at) / .05);
                w[i] = .07F + .09F * near;
                al[i] = u > at + .12F ? 0 : (.3F + .7F * near) * (1 - smooth(16, 30, t));
            }
            Radiance.plasma(c, arm, w, al, tint, .45F, .6F, seed);
            chest = l.chest;
        }
        if (!self) Radiance.glow(c, chest, .55F + .5F * smooth(9, 20, t), tint, .55F * env, .25F, .6F, seed + 2);
        Radiance.lamp(c, chest, 5, tint, env, false, 0, seed);
    }
}
