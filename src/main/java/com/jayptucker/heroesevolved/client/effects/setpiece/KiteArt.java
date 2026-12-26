package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.TurningClient;
import com.jayptucker.heroesevolved.client.reborn.KiteFilm;
import com.jayptucker.heroesevolved.guynorman.GuyAct;
import com.jayptucker.heroesevolved.guynorman.GuyEntity;
import com.jayptucker.heroesevolved.guynorman.GuyGeometry;
import com.jayptucker.heroesevolved.guynorman.GuyMotion;
import com.jayptucker.heroesevolved.guynorman.GuyRig;
import com.jayptucker.heroesevolved.guynorman.GuyRig.Bone;
import com.jayptucker.heroesevolved.reborn.KiteGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Map;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.hash;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;

/**
 * The third mast's light once Guynorman has hold of it (docs/guynorman.md, "He comes for the light"): <b>a kite string</b>. It comes down out of the
 * sky into his big hand, from that into his own, lies in loops round his feet, and goes from there back up to its lamp; and what he winds in there is
 * that much less of over them. Let go, it is off through his fingers and stands over its mast again. {@link KiteFilm} says how it is in the films; in the
 * fight it is all in what he does ({@link GuyAct#WINDS}).
 * <p>
 * And what all three do from then on: they lean over the hills, and come down in one place ({@link #arc}).
 */
public final class KiteArt {
    private static final float TAU = Mth.TWO_PI;
    private static final float[] GREEN = rgb(0x58E89A), TEAL = rgb(0x37CDBE), VIOLET = rgb(0x9A72FF), PALE = rgb(0xE4FFEE);
    /** How long it takes to be off through his fingers and up again, in ticks. */
    private static final double SPRINGS = 11;

    /**
     * It, in one frame: how much of it is up over {@code foot}'s lamp; how hard it is plucked; how far it has been drawn down to his {@code hand}, and
     * how much of it wound in; his {@code own} hand and his {@code feet}; how much of its end is left in his palm; and how far it leans to where it
     * {@code meets} the others.
     */
    public record Kite(BlockPos foot, double up, double tug, double held, double wound, Vec3 hand, Vec3 own, Vec3 feet, double palm, double leans, @Nullable Vec3 meets) {
        Vec3 lamp() { return Vec3.atBottomCenterOf(foot).add(0, KiteGeometry.LAMP, 0); }
        /** The end of it that is in the sky. */
        public Vec3 end() { return lamp().add(0, KiteGeometry.HIGH * up, 0).lerp(hand.add(0, .7, 0), wound); }
    }

    private KiteArt() {}

    /** How much is wound in after {@code t} ticks of winding, when all of it takes {@code all}: a pull, and his hand goes up for more. */
    public static double wound(double t, double all) {
        if (t <= 0) return 0;
        double pulls = Math.floor(t / GuyMotion.PULL), k = Mth.clamp((t - pulls * GuyMotion.PULL) / GuyMotion.PULLED, 0, 1);
        return Mth.clamp((pulls + k * k * (3 - 2 * k)) * GuyMotion.PULL / all, 0, 1);
    }

    // ------------------------------------------------------------------
    // Who has hold of it
    // ------------------------------------------------------------------

    private static ClientLevel foundIn;
    private static long foundAt = -1000;
    private static @Nullable GuyEntity him;
    /** How far he had it when he last had it, where, and since when he hasn't. */
    private static double had;
    private static @Nullable Vec3 hadAt;
    private static double let = -1000;

    private static void find() {
        ClientLevel level = Minecraft.getInstance().level;
        long tick = level == null ? 0 : level.getGameTime();
        if (level == foundIn && tick == foundAt) return;
        if (level != foundIn) { hadAt = null; let = -1000; }
        foundIn = level; foundAt = tick; him = null;
        if (level == null || TurningClient.masts().isEmpty()) return;
        for (Entity e : level.entitiesForRendering()) if (e instanceof GuyEntity g && g.played == null && g.act() == GuyAct.WINDS) him = g;
    }

    /** It as it is now, or null while nobody has hold of any of them. */
    private static @Nullable Kite now(float partial) {
        Kite film = KiteFilm.shows(partial);
        if (film != null || KiteFilm.playing()) return film;
        find();
        if (foundIn == null || him == null && hadAt == null) return null;
        double clock = foundIn.getGameTime() + (double) partial;
        if (him != null) {
            Vec3 at = him.getPosition(partial);
            Map<Bone, GuyRig.Placed> bones = GuyRig.bones(him.pose(partial, at));
            Vec3 hand = GuyRig.world(at, him.facing(partial), bones, Bone.HAND, 0, 0, 0), own = GuyRig.world(at, him.facing(partial), bones, Bone.HAND_L, 0, 0, 0);
            double age = him.drawn(partial);
            had = wound(age - GuyGeometry.TAKES, GuyGeometry.WINDS - GuyGeometry.TAKES);
            hadAt = hand;
            let = clock;
            BlockPos foot = nearest(at);
            return foot == null ? null : new Kite(foot, 1, .2, smooth(GuyGeometry.TAKES * .5F, GuyGeometry.TAKES, (float) age), had, hand, own, at, 0, 0, null);
        }
        double k = (clock - let) / SPRINGS;
        BlockPos foot = k >= 0 && k < 1 ? nearest(hadAt) : null;
        if (foot == null) { hadAt = null; return null; }
        double left = Math.pow(1 - k, 2);
        return new Kite(foot, 1, left, left, had * left, hadAt, hadAt, hadAt.add(0, -4, 0), 0, 0, null);
    }
    private static @Nullable BlockPos nearest(Vec3 at) {
        BlockPos best = null;
        for (BlockPos foot : TurningClient.masts()) if (foot.closerToCenterThan(at, 48) && (best == null || foot.distToCenterSqr(at) < best.distToCenterSqr(at))) best = foot;
        return best;
    }

    static boolean live() { return now(0) != null; }
    /** Whether the light of the mast at {@code foot} is drawn here, and not as it stands over every other. */
    static boolean has(Canvas c, BlockPos foot) { Kite k = now(c.partial()); return k != null && k.foot.equals(foot); }

    static void drawLive(Canvas c) {
        Kite k = now(c.partial());
        if (k == null || c.solid()) return;
        float strength = (1 - .45F * c.daylight) * (c.soft() ? .62F : .55F);
        if (k.palm > 0) palm(c, KiteFilm.palm(c.partial()), k.palm);
        if (k.held < .002) { stands(c, k, strength); return; }
        string(c, k, strength);
    }

    // ------------------------------------------------------------------
    // Nobody has it
    // ------------------------------------------------------------------

    /** Over its mast, as high as it has come, plucked at; or leaning to where it goes. */
    private static void stands(Canvas c, Kite k, float strength) {
        if (k.meets != null) { arc(c, k.foot, k.meets, k.leans, strength); return; }
        int n = 44;
        Vec3 lamp = k.lamp(), side = across(c, lamp);
        float time = c.time() * .02F;
        for (int s = 0; s < 3; s++) {
            Vec3[] p = new Vec3[n + 1];
            float[] w = new float[n + 1], a = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                float u = i / (float) n;
                double sway = (Mth.sin(u * 5 + time * 1.7F + s * 1.3F) + .5 * Mth.sin(u * 11 - time * 2.3F)) * (.25 + 1.6 * u) + pluck(c, k.tug, u, 1);
                p[i] = lamp.add(side.scale(sway)).add(0, u * KiteGeometry.HIGH * k.up, 0);
                w[i] = (s == 2 ? 1.5F : 1 - .3F * s) * (.35F + u * .9F);
                a[i] = strength * (s == 2 ? smooth(.2F, .6F, u) * .7F : 1 - .7F * u) * (1 - smooth(.62F, 1, u));
            }
            c.ribbon(p, w, tint(s), a);
        }
        if (c.glow()) { c.glow(lamp, 3, GREEN, .5F * strength); if (k.up < .98) c.glow(lamp.add(0, KiteGeometry.HIGH * k.up * .8, 0), 5, PALE, (float) (.5 * (1 - k.up)) * strength); }
    }
    /** How far to the side a pluck throws it {@code u} of the way up, 0 to 1: it runs along it as it does along a string. */
    private static double pluck(Canvas c, double tug, float u, float wide) {
        if (tug < .02) return 0;
        float t = c.time();
        return wide * tug * 1.9 * Math.sin(u * Math.PI) * (Math.sin(t * 2.1 - u * 24) + .6 * Math.sin(t * 3.3 + u * 41));
    }
    private static float[] tint(int s) { return s == 0 ? GREEN : s == 1 ? TEAL : VIOLET; }
    private static Vec3 across(Canvas c, Vec3 at) { Vec3 to = at.subtract(c.camera()); return new Vec3(-to.z, 0, to.x).normalize(); }

    // ------------------------------------------------------------------
    // He has it
    // ------------------------------------------------------------------

    /** Down out of the sky to his hand, on to his own, round his feet, and back up to its lamp. */
    private static void string(Canvas c, Kite k, float strength) {
        float held = (float) k.held, wound = (float) k.wound;
        Vec3 lamp = k.lamp(), dip = lamp.add(0, 12, 0).lerp(k.hand, held), end = k.end();
        // What is over him: broad and faint where it is still high, and a string in his hand.
        int n = 48;
        Vec3 side = across(c, dip);
        for (int s = 0; s < 3; s++) {
            Vec3[] p = new Vec3[n + 1];
            float[] w = new float[n + 1], a = new float[n + 1];
            Vec3 bend = new Vec3(Mth.lerp(.25, dip.x, end.x), Mth.lerp(.55, dip.y, end.y), Mth.lerp(.25, dip.z, end.z));
            for (int i = 0; i <= n; i++) {
                float u = i / (float) n, broad = (1 - held * (1 - smooth(.1F, .8F, u))) * (1 - .8F * wound);
                double sway = (Mth.sin(u * 5 + c.time() * .034F + s * 1.3F) + .5 * Mth.sin(u * 11 - c.time() * .046F)) * 1.6 * u * broad + pluck(c, k.tug, u, .3F + .7F * broad);
                p[i] = curve(dip, bend, end, u).add(side.scale(sway));
                w[i] = Mth.lerp(broad, .1F + .05F * s, (s == 2 ? 1.5F : 1 - .3F * s) * (.35F + u * .9F));
                a[i] = strength * (s == 2 ? .5F * smooth(.2F, .6F, u) : 1 - .55F * u * broad) * (1 - smooth(.62F, 1, u) * (1 - wound)) * Math.min(1, (n - i) / 2F + .1F);
            }
            c.ribbon(p, w, tint(s), a);
            if (s == 0 && c.glow()) c.ribbon(p, .05F * held + .01F, PALE, .9F * strength, .3F * strength);
        }
        if (c.glow() && wound > .02F) c.glow(end, .9F + 1.4F * (1 - wound), PALE, .55F * strength * wound);
        // And what he has of it already.
        slack(c, k, strength * held, lamp, dip);
        if (c.glow()) { c.glow(k.hand, 1.7F, GREEN, .6F * strength * held); c.glow(lamp, 3, GREEN, .5F * strength); }
    }
    private static Vec3 curve(Vec3 a, Vec3 b, Vec3 to, double u) { double q = 1 - u; return a.scale(q * q).add(b.scale(2 * q * u)).add(to.scale(u * u)); }

    private static void slack(Canvas c, Kite k, float strength, Vec3 lamp, Vec3 dip) {
        double loops = 1 + 7 * k.wound, floor = k.feet.y + .07;
        int hands = 8, round = Mth.ceil(loops * 16), up = 26, n = hands + round + up;
        Vec3[] p = new Vec3[n + 1];
        Vec3 own = dip.lerp(k.own, k.held), last = null;
        for (int i = 0; i <= n; i++) {
            if (i <= hands) p[i] = dip.lerp(own, i / (double) hands).add(0, -.5 * Math.sin(Math.PI * i / hands), 0);
            else if (i <= hands + round) {
                double q = (i - hands) / (double) round, a = q * loops * TAU, r = .75 + .6 * hash(41, (int) (q * loops)) + .2 * Math.sin(a * 1.7);
                Vec3 on = new Vec3(k.feet.x + .25 * Math.sin(a * .37) + Math.cos(a) * r, floor + .035 * q * loops, k.feet.z + .25 * Math.cos(a * .29) + Math.sin(a) * r);
                // (It falls to them from his hand.)
                p[i] = last = own.lerp(on, Math.min(1, q * loops * 2.2));
            } else {
                double q = (i - hands - round) / (double) up;
                Vec3 from = last == null ? own : last, low = new Vec3(Mth.lerp(.75, from.x, lamp.x), floor + 1.5, Mth.lerp(.75, from.z, lamp.z));
                p[i] = curve(from, low, lamp, q);
            }
            // (Before he has it, it only hangs there from its lamp.)
            double u = i / (double) n;
            p[i] = dip.lerp(lamp, u).lerp(p[i], k.held);
        }
        c.ribbon(p, c.soft() ? .15F : .11F, c.soft() ? TEAL : GREEN, strength, strength * .8F);
        if (c.glow()) c.ribbon(p, .035F, PALE, strength, .5F * strength);
        if (c.glow() && k.wound > .05) c.glow(k.feet.add(0, .3, 0), (float) (1.2 + 1.3 * k.wound), GREEN, (float) (.35 * k.wound) * strength);
    }

    /** What is left of it in his palm: a hand's length of string, and nobody. */
    private static void palm(Canvas c, Vec3 at, double left) {
        if (c.solid() || left <= .01) return;
        Vec3[] p = new Vec3[15];
        for (int i = 0; i < p.length; i++) { double a = i * .8; p[i] = at.add(Math.cos(a) * (.1 + .022 * i), .05 + .012 * i, Math.sin(a) * (.1 + .022 * i)); }
        c.ribbon(p, .06F, c.soft() ? TEAL : GREEN, (float) left, (float) (.4 * left));
        if (c.glow()) { c.ribbon(p, .02F, PALE, (float) left, (float) left); c.glow(at.add(0, .1, 0), .8F, GREEN, (float) (.55 * left)); }
    }

    // ------------------------------------------------------------------
    // Where it goes
    // ------------------------------------------------------------------

    /** What is drawn of the world has an end: anything past it is brought in along its bearing, and as much smaller. */
    private static float near(Canvas c, Vec3 at) {
        Vec3 from = at.subtract(c.camera());
        double far = Math.hypot(from.x, from.z), most = Minecraft.getInstance().gameRenderer.getRenderDistance() * 2.2;
        return far > most ? (float) (most / far) : 1;
    }
    /** From the lamp of the mast at {@code foot} over the hills to {@code meets}; {@code leans} 0 is straight up, 1 all the way there. */
    static void arc(Canvas c, BlockPos foot, Vec3 meets, double leans, float strength) {
        if (c.solid()) return;
        Vec3 lamp = Vec3.atBottomCenterOf(foot).add(0, KiteGeometry.LAMP, 0), side = across(c, lamp);
        double high = Math.max(lamp.y, meets.y) + 190;
        Vec3 top = new Vec3(Mth.lerp(.42, lamp.x, meets.x), high, Mth.lerp(.42, lamp.z, meets.z));
        int n = 60;
        float k = (float) leans, time = c.time() * .02F, phase = hash(foot.hashCode(), 1) * 40;
        for (int s = 0; s < 3; s++) {
            Vec3[] p = new Vec3[n + 1];
            float[] w = new float[n + 1], a = new float[n + 1];
            for (int i = 0; i <= n; i++) {
                float u = i / (float) n;
                double sway = (Mth.sin(u * 5 + time * 1.7F + phase + s * 1.3F) + .5 * Mth.sin(u * 11 - time * 2.3F + phase)) * (.25 + 1.6 * u * (1 - k * smooth(.7F, 1, u)));
                Vec3 at = lamp.add(0, u * KiteGeometry.HIGH, 0).lerp(curve(lamp, top, meets, u), k).add(side.scale(sway));
                float near = near(c, at), run = .75F + .25F * Mth.sin(u * 17 - time * 9 + phase);
                p[i] = near < 1 ? c.camera().add(at.subtract(c.camera()).scale(near)) : at;
                double seen = p[i].distanceTo(c.camera());
                w[i] = (float) Math.max((s == 2 ? 1.5F : 1 - .3F * s) * (.35F + u * .9F * (1 - .6F * k * u)) * near, seen * .0045) * (s == 2 ? 1.3F : 1);
                a[i] = strength * run * (s == 2 ? smooth(.2F, .6F, u) * .6F : 1 - .6F * u * (1 - k)) * Mth.lerp(k, 1 - smooth(.62F, 1, u), 1);
            }
            c.ribbon(p, w, tint(s), a);
        }
        if (!c.glow()) return;
        if (lamp.distanceTo(c.camera()) < 200) c.glow(lamp, 3, GREEN, .5F * strength);
        if (k < .6F) return;
        float near = near(c, meets);
        Vec3 at = c.camera().add(meets.subtract(c.camera()).scale(near));
        float beat = .85F + .15F * Mth.sin(c.time() * .11F), on = smooth(.75F, 1, k);
        c.glow(at, (float) Math.max(5 * near, at.distanceTo(c.camera()) * .035), GREEN, .55F * strength * beat * on);
        c.glow(at, (float) Math.max(1.6 * near, at.distanceTo(c.camera()) * .011), PALE, .8F * strength * beat * on);
    }
}
