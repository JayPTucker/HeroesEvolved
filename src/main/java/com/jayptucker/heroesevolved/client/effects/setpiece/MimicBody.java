package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.BodyTrace;
import com.jayptucker.heroesevolved.client.ClientReserves;
import com.jayptucker.heroesevolved.client.effects.setpiece.MimicFigures.Line;
import com.jayptucker.heroesevolved.mimicry.MetEveryone;
import com.jayptucker.heroesevolved.motion.BodyAnchors;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.UP;
import static com.jayptucker.heroesevolved.client.effects.setpiece.MimicThread.*;
import static net.minecraft.util.Mth.*;

/**
 * What an empath wears all the time: everybody they remember, as threads. At first there's one, hanging loose from over the heart. From Level 10 three
 * of them go up over a shoulder and are wound down that arm to the wrist. From Level 20 there are four, plaited across the chest and down both arms.
 * Each is its power's own colour; whoever they're being right now is bright, and beats. With everybody in them at once (Everyone I've Met) all of
 * those people's edges stand off their own, and don't quite agree. Afterwards the threads are grey.
 */
final class MimicBody {
    private static final String POWER = "empathic_mimicry";
    private static final double FAR = 44;
    private MimicBody() {}
    static boolean live() { return ClientReserves.any(POWER); }

    static void draw(Canvas c) {
        if (c.solid() || !live()) return;
        for (ClientReserves.Held h : ClientReserves.of(POWER)) {
            if (!(c.level.getEntity(h.entity) instanceof Player p) || p.isInvisible() || p.isSpectator() || MimicFigures.own(p) || p.isInvisibleTo(Minecraft.getInstance().player)) continue;
            if (p.getPosition(c.partial).distanceTo(c.camera()) > FAR) continue;
            wears(c, p, h);
            if (h.surging()) everybody(c, p, h);
        }
    }

    private static void wears(Canvas c, Player p, ClientReserves.Held h) {
        BodyTrace.Limbs l = BodyTrace.of(p);
        if (l == null) return;
        int many = Math.min(MetEveryone.CARRIED, Math.round(h.amount));
        boolean grey = h.spent() || h.flag(MetEveryone.QUIET_FLAG), being = h.flag(MetEveryone.BEING_FLAG);
        int growth = Math.min(2, Math.round(h.growth));
        float beat = beat(c, h);
        int strands = growth == 0 ? 1 : growth == 1 ? 3 : 4;
        float[][] col = new float[strands][];
        float[] a = new float[strands];
        for (int i = 0; i < strands; i++) {
            boolean him = being && i == 0;
            col[i] = grey ? GREY : i < many ? him ? mix(tint(MetEveryone.carried(h.flags, i)), IVORY, .35F * beat) : tint(MetEveryone.carried(h.flags, i)) : GOLD;
            a[i] = (grey ? .5F : him ? .85F + .15F * beat : i < many ? .72F : .45F);
        }
        Vec3 heart = MimicArt.heart(c, p);
        double w = .026;
        if (growth == 0) { loose(c, p, heart, w * 1.15, col[0], a[0], beat, being && !grey); return; }
        boolean lead = BodyAnchors.rightHanded(p);
        if (growth == 1) {
            down(c, l, heart, lead ? 0 : 1, 0, 3, w, col, a);
            if (being && !grey) knot(c, new Vec3[]{heart, heart.add(0, .01, 0), heart.add(0, .02, 0)}, .5, .05 + .015 * beat, col[0], a[0]);
            return;
        }
        // Over the heart, from one shoulder to the other, each over the next.
        Vec3 front = l.chest.subtract(l.spine).normalize(), up = l.collar[0].lerp(l.collar[1], .5).subtract(l.chest).normalize();
        for (int i = 0; i < 4; i++) {
            Vec3[] q = new Vec3[29];
            for (int k = 0; k < q.length; k++) {
                double u = k / 28.0, belly = Math.sin(Math.PI * u), over = u * Math.PI * 4 + i * Math.PI / 2;
                Vec3 at = l.collar[1].lerp(l.collar[0], u);
                q[k] = at.add(heart.subtract(l.collar[0].lerp(l.collar[1], .5)).scale(1.75 * belly)).add(front.scale(.16 * Math.pow(1 - belly, 2) + .016 * Math.cos(over * 2))).add(up.scale(.062 * Math.sin(over) * Math.min(1, belly * 1.5)));
            }
            yarn(c, q, w, col[i], a[i]);
        }
        down(c, l, heart, 0, 0, 2, w, col, a);
        down(c, l, heart, 1, 2, 4, w, col, a);
        if (being && !grey) knot(c, new Vec3[]{heart, heart.add(0, .01, 0), heart.add(0, .02, 0)}, .5, .055 + .02 * beat, col[0], a[0]);
    }
    /** From the heart up over the shoulder and round and round the arm to the wrist: strands {@code from} to {@code to} of them. */
    private static void down(Canvas c, BodyTrace.Limbs l, Vec3 heart, int side, int from, int to, double w, float[][] col, float[] a) {
        Vec3 shoulder = l.shoulder[side], d = l.hand[side].subtract(shoulder), front = l.chest.subtract(l.spine).normalize();
        Vec3 top = shoulder.lerp(l.collar[side], .4).add(front.scale(.1)), up = l.collar[side].subtract(l.chest).normalize();
        // An arm's sides: out from the body, and ahead, however it's held.
        Vec3 dir = d.normalize(), across = l.shoulder[0].subtract(l.shoulder[1]), along;
        across = across.subtract(dir.scale(across.dot(dir)));
        across = across.lengthSqr() < 1e-4 ? turn(dir, 0) : across.normalize(); along = dir.cross(across);
        for (int i = from; i < to; i++) {
            if (to - from == 3) yarn(c, new Vec3[]{heart.add(up.scale(.035 * (i - 1))), heart.lerp(top, .5).add(front.scale(.05)).add(up.scale(.035 * (i - 1))), top}, w, col[i], a[i]);
            yarn(c, wrapped(shoulder.add(d.scale(-.06)), shoulder.add(d.scale(.88)), across, along, .138, to - from == 3 ? 1.5 : 2, (i - from) * Math.PI * 2 / (to - from)), w, col[i], a[i]);
        }
    }
    /** One, that isn't tied to anything yet. It hangs, and swings behind them as they go. */
    private static void loose(Canvas c, Player p, Vec3 heart, double w, float[] col, float a, float beat, boolean being) {
        Vec3 going = p.getPosition(1).subtract(p.getPosition(0)), ahead = MimicArt.ahead(c, p), side = ahead.cross(UP);
        double t = c.now() % 24000;
        Vec3 swing = going.scale(-1.6).add(side.scale(.05 * Math.sin(t * .11))).add(ahead.scale(.05 + .03 * Math.sin(t * .083 + 1)));
        if (swing.length() > .5) swing = swing.normalize().scale(.5);
        Vec3[] q = new Vec3[13];
        for (int i = 0; i < q.length; i++) {
            double u = i / 12.0;
            q[i] = heart.add(ahead.scale(.02 + .05 * u)).add(swing.scale(u * u)).subtract(0, .56 * u - .16 * swing.horizontalDistance() * u, 0).add(side.scale(.035 * Math.sin(u * 7 - t * .14) * u));
        }
        yarn(c, q, w, col, a);
        knot(c, q, .02, .045 + (being ? .02 * beat : 0), col, a);
        knot(c, q, .99, .035, col, a * .9F);
    }
    /** A heart's two beats: slow, unless there's everybody in it. */
    private static float beat(Canvas c, ClientReserves.Held h) {
        double every = h.surging() ? 14 : 26, t = c.now() % 24000 % every / every * 26;
        return (float) Math.max(Math.exp(-t * .35), t > 6 ? .7 * Math.exp(-(t - 6) * .35) : 0);
    }
    /** All of them, in the one body, and none of them quite where the others are. */
    private static void everybody(Canvas c, Player p, ClientReserves.Held h) {
        int many = Math.max(3, Math.min(MetEveryone.CARRIED, Math.round(h.amount)));
        float t = (float) (c.now() % 24000), beat = beat(c, h), worse = h.burning() ? 1.8F : 1;
        for (int i = 0; i < many; i++) {
            float[] col = i < Math.round(h.amount) ? tint(MetEveryone.carried(h.flags, i)) : i % 2 == 0 ? GOLD : IVORY;
            double out = .05 + i * .075 + worse * .03 * sin(t * (.21F + i * .07F) + i * 2) + .07 * beat;
            MimicFigures.round(c, p, new Line(col, .78F - i * .13F).out(out).fill(i == 0 ? .06 : 0).wide(1.1));
        }
    }
}
