package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.time.wayback.WakeGeometry;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.function.Function;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.UP;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;
import static com.jayptucker.heroesevolved.time.wayback.WakeGeometry.*;
import static net.minecraft.util.Mth.TWO_PI;

/**
 * Sylar stepping into the stopped second ({@code time/wayback/WayBackWake}), on {@link WakeGeometry}'s clock. One idea:
 * <b>the stillness is a thing, and it breaks</b>. It stands round him as thin violet glass. A clock face shows behind him
 * with its hands at ten past ten, as stopped time's are; the long hand sticks and springs back, and each try runs a crack
 * further through the glass; then it goes, the glass bursts off him, and the pieces stop in the air a little way out,
 * because everything but him is still stopped. From there a small brass clock runs under his feet: the same one that shows
 * under anyone let into a traveller's time.
 * <p>
 * The blood goes the same way: a red film on the blade, thrown off it in one arc by the flick, every drop stretched along
 * its flight and stopped where it had got to.
 */
public final class WakeArt {
    private static final float[] BLOOD = rgb(0x7A0B12), WET = rgb(0xB5131C), CLOT = rgb(0x3E0508);
    /** The glass round him: how wide, tall and deep, in blocks. */
    private static final double RX = .82, RY = 1.12, RZ = .95;

    private WakeArt() {}

    /** The clock, the glass and the break, round {@code feet} as he faces {@code facing}. */
    public static void waking(Canvas c, float t, Vec3 feet, Vec3 facing) {
        float u = t - STIRS;
        if (u < 0) return;
        Vec3 chest = feet.add(0, 1.08, 0);
        float in = smooth(0, 9, u), after = t - BREAKS;
        // The face behind him, larger than he is; as it goes it opens past him and is gone.
        float gone = smooth(4, 20, after);
        if (gone < 1) {
            float r = (.95F + .35F * in) * (1 + .7F * gone);
            TimeArt.face(c, chest.add(facing.scale(-.75)).add(0, .3, 0), facing, r, 10 / 12F + minute(t) / 12, minute(t),
                    after < 0 ? SylarArt.STOP : SylarArt.BRASS, in * (1 - gone));
        }
        if (after < 0) glass(c, t, chest, in);
        else burst(c, after, chest, feet);
        // In: his own clock, running under him.
        if (after > 3) {
            float own = smooth(3, 10, after) * (1 - smooth(END - 14, END - 2, t));
            TimeArt.face(c, feet.add(0, .05, 0), UP, .82F, t / 480, t / 40, SylarArt.BRASS, own);
            if (c.glow()) c.ring(feet.add(0, .05, 0), UP, .98F, .022F, 0, TWO_PI, SylarArt.GILT, .7F * own);
        }
    }

    /** Where the long hand is, in turns: ten past, a mark forward and back at each try, and then away. */
    private static float minute(float t) {
        float at = 10 / 60F;
        for (int i = 0; i < TRIES.length - 1; i++) {
            float k = t - TRIES[i];
            if (k >= 0 && k < 6) at += (1.2F + .5F * i) / 60 * (k < 1 ? k : 1 - smooth(1, 6, k));
        }
        float away = Math.max(0, t - BREAKS);
        return at + away * away * .006F + away * .02F;
    }

    /** A point on the glass at angles {@code a} round and {@code b} up from its foot, 0 to 1. */
    private static Vec3 on(Vec3 chest, double a, double b, double out) {
        double p = Math.PI * b, s = Math.sin(p);
        return chest.add(Math.cos(a) * s * RX * out, -Math.cos(p) * RY * out, Math.sin(a) * s * RZ * out);
    }

    /** The stillness round him, and the cracks each try runs through it. */
    private static void glass(Canvas c, float t, Vec3 chest, float in) {
        if (!c.glow()) return;
        float shiver = 0;
        for (int at : TRIES) if (t >= at) shiver = Math.max(shiver, 1 - (t - at) / 5);
        c.shell(chest, (float) RX, (float) RY, (float) RZ, Mth.PI, SylarArt.STOP_PALE, in * (.26F + .3F * shiver), .06F, Canvas.PLAIN, 0);
        for (int i = 0; i < TRIES.length; i++) {
            float k = t - TRIES[i];
            if (k < 0) continue;
            // Four cracks a try, each branching as it runs over the glass.
            for (int n = 0; n < 4; n++) {
                int seed = 900 + i * 17 + n;
                double a = hash(seed, 1) * TWO_PI, b = .25 + .5 * hash(seed, 2), lean = (hash(seed, 3) - .5) * 1.6;
                Vec3 last = on(chest, a, b, 1.005);
                int steps = 7 + i;
                float run = smooth(0, 2.5F, k) * steps;
                for (int j = 0; j < steps && j < run; j++) {
                    a += lean * .16 + (hash(seed, 10 + j) - .5) * .5;
                    b = Mth.clamp(b + (n % 2 == 0 ? .055 : -.055) + (hash(seed, 30 + j) - .5) * .05, .03, .97);
                    Vec3 next = on(chest, a, b, 1.005);
                    c.line(last, next, .024F, SylarArt.WHITE, .95F, .8F);
                    c.line(last, next, .07F, SylarArt.STOP, .35F, .3F);
                    if (hash(seed, 50 + j) > .6F)
                        c.line(next, on(chest, a + (hash(seed, 70 + j) - .5) * .7, Mth.clamp(b + .06, .03, .97), 1.005), .014F, SylarArt.STOP_PALE, .8F, .1F);
                    last = next;
                }
            }
        }
        if (shiver > 0) c.glow(chest, 1.1F, SylarArt.STOP, .3F * shiver);
    }

    /** It goes: pieces of the glass thrown out and stopped where they are, a ring along the road, and the light of it. */
    private static void burst(Canvas c, float after, Vec3 chest, Vec3 feet) {
        float fade = 1 - smooth(16, 74, after);
        if (fade <= 0) return;
        if (c.glow()) {
            float k = smooth(0, 12, after);
            if (after < 14) {
                c.ring(feet.add(0, .06, 0), UP, .6F + 5.2F * k, .16F * (1 - k) + .02F, 0, TWO_PI, SylarArt.STOP_PALE, .9F * (1 - k));
                c.ring(chest, UP, .8F + 2.4F * k, .05F, 0, TWO_PI, SylarArt.WHITE, .7F * (1 - k));
                c.glow(chest, 1.9F, SylarArt.STOP_PALE, .75F * (1 - smooth(0, 7, after)));
            }
        }
        if (c.solid()) return;
        for (int i = 0; i < 58; i++) {
            double a = hash(41, i) * TWO_PI, b = .06 + .88 * hash(43, i);
            float far = .35F + 1.9F * hash(47, i) * hash(47, i), rest = 1 - (float) Math.pow(1 - Mth.clamp(after / (4 + 3 * hash(53, i)), 0, 1), 3);
            Vec3 at = on(chest, a, b, 1 + far * rest);
            // Turning until it stops, and then not at all.
            float turn = hash(59, i) * TWO_PI + rest * (3 + 4 * hash(61, i)), size = .07F + .15F * hash(67, i);
            Vec3 x = new Vec3(Mth.cos(turn), Mth.sin(turn * .7F), Mth.sin(turn)).normalize(), y = x.cross(new Vec3(.3, 1, .2)).normalize();
            Vec3 p = at.add(x.scale(size)), q = at.add(x.scale(-size * .6)).add(y.scale(size * .7)), r = at.add(x.scale(-size * .4)).add(y.scale(-size * .55));
            if (c.soft()) { c.tri(p, q, r, SylarArt.STOP_DEEP, .3F * fade, .12F * fade, .2F * fade); continue; }
            c.tri(p, q, r, SylarArt.STOP_PALE, .4F * fade, .08F * fade, .2F * fade);
            c.line(p, q, .012F, SylarArt.WHITE, .9F * fade, .5F * fade);
            c.line(q, r, .009F, SylarArt.STOP, .6F * fade, .6F * fade);
            c.line(r, p, .012F, SylarArt.STOP_PALE, .5F * fade, .9F * fade);
        }
    }

    // ------------------------------------------------------------------
    // The blood
    // ------------------------------------------------------------------

    /** The red on the blade, from {@code palm} along {@code line}: the point of it while it is in him, most of it once it is out. */
    public static void blade(Canvas c, float t, Vec3 palm, Vec3 line) {
        if (!c.solid() || t >= FLICKED) return;
        double from = Mth.lerp(smooth(PULL + 2, FREE, t), .86, .42);
        // Runs of it, wet and dark, each a sliver along the steel; the flick strips them from the point back.
        float left = 1 - smooth(FLICK, FLICKED, t);
        for (int i = 0; i < 9; i++) {
            double a = from + (BLADE - .03 - from) * (i / 9.0) * left, b = a + (.12 + .16 * hash(83, i)) * left;
            if (b > BLADE + .01) b = BLADE + .01;
            if (b - a < .02) continue;
            Vec3 side = line.cross(UP).normalize().scale((hash(89, i) - .5) * .03);
            c.shard(palm.add(line.scale(a)).add(side), palm.add(line.scale(b)).add(side), .034F + .016F * hash(97, i), 4, hash(101, i) * 3,
                    i % 3 == 0 ? WET : i % 3 == 1 ? BLOOD : CLOT, 1);
        }
    }

    /**
     * What the flick threw, at {@code t}: each drop leaves the blade as it passes, along its sweep, and stops. {@code palms}
     * is where his palm was at a tick.
     */
    public static void flicked(Canvas c, float t, Function<Float, Vec3> palms) {
        if (t < FLICK || c.soft()) return;
        int n = 46;
        for (int i = 0; i < n; i++) {
            float at = FLICK + .35F + 1.6F * i / n, k = Mth.clamp((t - at) / (3 + 3 * hash(103, i)), 0, 1);
            if (t < at) continue;
            Vec3 line = WakeGeometry.blade(at), way = WakeGeometry.blade(at + .12F).subtract(WakeGeometry.blade(at - .12F));
            if (way.lengthSqr() < 1e-6) continue;
            double along = .5 + (BLADE - .5) * Math.sqrt(hash(107, i));
            way = way.normalize().add(line.scale(.45 + .5 * hash(109, i))).add(0, .22 * hash(113, i), 0).normalize();
            float rest = 1 - (1 - k) * (1 - k) * (1 - k);
            double far = (.35 + 1.55 * hash(127, i) * along) * rest;
            Vec3 drop = palms.apply(at).add(line.scale(along)).add(way.scale(far)).add(0, -.16 * rest * rest, 0);
            float size = .011F + .02F * hash(131, i) * hash(131, i) + (i % 11 == 0 ? .012F : 0);
            if (c.glow()) {
                // The instant each one stops: a pinprick of stopped time.
                float still = t - at - 3 - 3 * hash(103, i);
                if (still >= 0 && still < 5) c.glow(drop, .07F, SylarArt.STOP_PALE, .8F * (1 - still / 5));
                continue;
            }
            // Drawn out along the way it was going; the slower it had got, the rounder.
            double stretch = size * (1.5 + 3.4 * hash(137, i));
            c.shard(drop.subtract(way.scale(stretch)), drop.add(way.scale(stretch * .7)), size, 5, i, i % 4 == 0 ? WET : i % 4 == 3 ? CLOT : BLOOD, 1);
        }
    }
}
