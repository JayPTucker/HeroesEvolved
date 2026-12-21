package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.newworld.LandfallClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.UP;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;
import static net.minecraft.util.Mth.PI;
import static net.minecraft.util.Mth.TWO_PI;
import static net.minecraft.util.Mth.cos;
import static net.minecraft.util.Mth.sin;

/**
 * Landfall's drawing (newworld/Landfall; client/newworld/LandfallClient): you falling out of the new world's sky like a
 * falling star, wrapped in the hole's light. A bow of white heat under your feet where the air breaks on you, a sheath of
 * violet light round your body streaming up behind you into a long tail, and shards of the End's stone you brought
 * through burning off it. The End's palette (MeteorArt's for its pieces, and Aerolite's), shapes only.
 */
final class LandfallArt {
    private static final float[] VIOLET = rgb(0x9C78FF), PEARL = rgb(0xE4D8FF), WHITE = rgb(0xFFF8FF), PALE = rgb(0xCDB8FF),
            STONE = rgb(0xCFCB92), EMBER = rgb(0xFFB070);

    private LandfallArt() {}

    static boolean live() { return LandfallClient.falling(); }

    static void drawLive(Canvas c) {
        if (!LandfallClient.falling()) return;
        LocalPlayer p = Minecraft.getInstance().player;
        if (p == null) return;
        float partial = c.partial(), t = LandfallClient.ticks(partial), time = c.time();
        Vec3 feet = p.getPosition(partial), mid = feet.add(0, .9, 0);
        double vy = p.getDeltaMovement().y;
        // How hot it burns: the faster you fall, the longer and brighter; in as you come out of the hole.
        float speed = (float) Math.min(1, Math.max(0, -vy) / 3.6), in = smooth(0, 10, t);
        float heat = in * (.35F + .65F * speed);
        if (heat <= .01F) return;
        int seed = 4271;
        if (c.glow()) {
            // The tail: up from you along the way you came, three layers, flickering at its edges.
            int n = 18;
            float length = 6 + 26 * speed;
            Vec3[] trail = new Vec3[n + 1];
            float[] width = new float[n + 1], alpha = new float[n + 1], core = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                float q = i / (float) n;
                float sway = .25F * q * sin(time * .7F + q * 6);
                trail[i] = mid.add(sway, q * length, .25F * q * cos(time * .6F + q * 5));
                width[i] = (1.5F + 1.1F * q) * (1 - q * .55F);
                alpha[i] = heat * (1 - q) * (1 - q);
                core[i] = width[i] * .3F;
            }
            c.ribbon(trail, scale(width, 1.9F), VIOLET, scale(alpha, .4F));
            c.ribbon(trail, width, PALE, scale(alpha, .7F));
            c.ribbon(trail, core, WHITE, alpha);
            // The sheath round your body, and its light.
            c.glow(mid, 2.6F, VIOLET, heat * .35F);
            c.glow(mid, 1.2F, PEARL, heat * .35F);
            // The bow under your feet, where the air breaks: a white cap and a ring flattened across your fall.
            Vec3 bow = feet.add(0, -.25, 0);
            c.glow(bow, .8F + .5F * speed, WHITE, heat * .6F);
            c.ring(bow, UP, 1.0F + .4F * speed, .16F, 0, TWO_PI, WHITE, heat * .6F);
            c.ring(bow.add(0, .5, 0), UP, 1.4F + .6F * speed, .22F, 0, TWO_PI, PALE, heat * .35F);
        }
        if (c.solid()) {
            // Shards of the End's stone burning off you: each lifts away up the tail, turning, and is gone.
            int shards = 7;
            for (int i = 0; i < shards; i++) {
                float life = 26, phase = ((t + hash(seed, i) * life) % life) / life;
                float a = hash(seed, i + 20) * TWO_PI + phase * 1.5F;
                float r = .55F + .5F * phase, up = phase * (4 + 9 * speed);
                Vec3 at = mid.add(cos(a) * r, up - .4, sin(a) * r);
                float s = .16F * (1 - phase) * (.7F + .6F * hash(seed, i + 40));
                if (s <= .02F) continue;
                c.box(at, s, s * .8F, s, time * .2F + i, time * .15F + i, i, phase < .35F ? EMBER : STONE, 1);
            }
        }
        if (c.glow()) {
            // Their burning: a hot point on each shard as it goes.
            for (int i = 0; i < 7; i++) {
                float life = 26, phase = ((t + hash(seed, i) * life) % life) / life;
                float a = hash(seed, i + 20) * TWO_PI + phase * 1.5F;
                Vec3 at = mid.add(cos(a) * (.55F + .5F * phase), phase * (4 + 9 * speed) - .4, sin(a) * (.55F + .5F * phase));
                c.glow(at, .4F * (1 - phase), EMBER, heat * .6F * (1 - phase));
            }
            // Out of the hole: its violet closing over you in your first moments.
            float out = 1 - smooth(0, 14, t);
            if (out > 0) c.shell(mid, 2.4F, 2.4F, 2.4F, PI, VIOLET, out * .5F, 0, Canvas.PLAIN, time * .05F);
        }
    }

    private static float[] scale(float[] a, float k) {
        float[] out = new float[a.length];
        for (int i = 0; i < a.length; i++) out[i] = a[i] * k;
        return out;
    }
}
