package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.UP;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;
import static net.minecraft.util.Mth.TWO_PI;
import static net.minecraft.util.Mth.cos;
import static net.minecraft.util.Mth.sin;

/**
 * The last light (Trello #257, {@code combat/BossLives.lastLight}): a fighter's power going off in them on their last
 * life, drawn in the Eclipse's palette (white going corona gold). One idea: the body pulled into a seam of light, then
 * that seam bursting. The seam opens up the body (0 to 6 ticks), a sphere of white light swells past the fighters and
 * thins to a shell (4 to 30), a shock ring races over the ground with a gold ring behind it, rays stand out of the core
 * like a corona round a black sun, and gold motes rise and drift off long after. Origin the feet, scale the radius.
 */
final class LastLightArt {
    private static final float[] WHITE = rgb(0xFFFDF4), CORONA = rgb(0xFFD873), GOLD = rgb(0xE8A93A), EMBER = rgb(0xB8641E),
            SHADOW = rgb(0x120E08);

    private LastLightArt() {}

    static void draw(Canvas c, Active a, float t) {
        Vec3 o = a.origin();
        Vec3 core = o.add(0, 1, 0);
        float r = Math.max(4, a.scale()), life = a.piece().ticks;
        float end = 1 - smooth(life - 14, life, t);
        int seed = a.seed();
        if (c.glow()) {
            // The seam: a line of white light standing up through the body, widening as it opens.
            float seam = smooth(0, 4, t) * (1 - smooth(6, 12, t));
            if (seam > 0) {
                c.line(o.add(0, -.2, 0), o.add(0, 2.2 + 2 * smooth(0, 6, t), 0), .12F + .5F * smooth(0, 6, t), WHITE, seam, seam * .6F);
                c.glow(core, 1.2F + 2.5F * smooth(0, 6, t), CORONA, .6F * seam);
            }
            // The flash, then the swelling light.
            if (t >= 4 && t < 14) c.glow(core, r * .5F * smooth(4, 8, t) + 2, WHITE, .95F * (1 - smooth(8, 14, t)));
            float swell = r * out((t - 4) / 16);
            if (t >= 4) {
                c.glow(core, swell * .7F, CORONA, .35F * (1 - smooth(10, 30, t)));
                // The shell's rim on three planes, so it reads as a sphere from anywhere.
                float shell = (1 - smooth(14, 32, t)) * smooth(4, 6, t);
                c.ring(core, UP, swell, .18F + r * .015F, 0, TWO_PI, WHITE, .7F * shell);
                c.ring(core, new Vec3(1, 0, 0), swell, .14F + r * .012F, 0, TWO_PI, CORONA, .5F * shell);
                c.ring(core, new Vec3(0, 0, 1), swell, .14F + r * .012F, 0, TWO_PI, CORONA, .5F * shell);
            }
            // The shock over the ground, white leading gold.
            Vec3 ground = o.add(0, .06, 0);
            if (t >= 5) {
                float run = r * 1.3F * out((t - 5) / 12), hot = 1 - smooth(10, 26, t);
                c.ring(ground, UP, run, .3F + r * .03F, 0, TWO_PI, WHITE, .85F * hot);
                c.ring(ground, UP, run * .9F, .6F + r * .05F, 0, TWO_PI, GOLD, .5F * hot);
            }
            // The corona: rays standing out of the core, turning slowly, longest at the height of it.
            float rays = smooth(5, 10, t) * (1 - smooth(24, 44, t));
            if (rays > 0) for (int i = 0; i < 16; i++) {
                float ang = i * TWO_PI / 16 + t * .01F + hash(seed, i) * .2F;
                float tilt = (hash(seed, i + 16) - .5F) * 1.4F;
                float len = r * (.45F + .5F * hash(seed, i + 32)) * out((t - 5) / 10);
                Vec3 dir = new Vec3(cos(ang) * cos(tilt), sin(tilt), sin(ang) * cos(tilt));
                c.line(core.add(dir.scale(1.2)), core.add(dir.scale(1.2 + len)), .2F + .2F * hash(seed, i + 48), i % 3 == 0 ? WHITE : CORONA,
                        .7F * rays, 0);
            }
            // Cracks of gold running out over the ground where the shock passed.
            for (int i = 0; i < 9; i++) {
                float ang = (i + hash(seed, i + 70)) * TWO_PI / 9, len = r * .8F * (.5F + .5F * hash(seed, i + 79)) * out((t - 5) / 8);
                if (t > 5) c.bolt(ground, ground.add(cos(ang) * len, 0, sin(ang) * len), seed + i, .25F, .04F, EMBER,
                        .7F * (1 - smooth(16, 40, t)));
            }
            // Motes rising out of where they stood, long after the light has gone.
            for (int i = 0; i < 24; i++) {
                float born = 8 + 30 * hash(seed, i + 100), age = t - born;
                if (age < 0) continue;
                float ang = hash(seed, i + 130) * TWO_PI, out = .4F + r * .25F * hash(seed, i + 160);
                Vec3 at = o.add(cos(ang) * out, .2F + age * (.06F + .05F * hash(seed, i + 190)), sin(ang) * out);
                c.glow(at, .18F + .12F * hash(seed, i + 220), i % 4 == 0 ? WHITE : CORONA, .8F * (1 - smooth(0, 30, age)) * end);
            }
        }
        if (c.solid()) {
            // A black sun for a moment at the heart of it: the eclipse the light pours round.
            float dark = smooth(5, 8, t) * (1 - smooth(14, 22, t));
            if (dark > .02F) c.sphere(core, .55F + .35F * dark, SHADOW, dark);
        }
    }

    private static float out(float x) {
        x = Mth.clamp(x, 0, 1);
        return 1 - (1 - x) * (1 - x) * (1 - x);
    }
}
