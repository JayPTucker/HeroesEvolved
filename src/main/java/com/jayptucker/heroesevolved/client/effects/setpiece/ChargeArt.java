package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.story.sylar.ClockworkCharge;
import com.jayptucker.heroesevolved.story.sylar.SylarUltimatum;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.UP;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;

/**
 * Sylar's clockwork ({@link ClockworkCharge}, {@code story/sylar/SylarUltimatum}), in his brass: a squat drum on three
 * feet with a pale dial on its lid, a second hand that jumps once a tick of his watch (twice as fast in the last stretch),
 * two gears turning in its side and a lamp that winks with each tick. Worn as a collar it is a brass band round the neck
 * with the same dial at the throat. Whoever is undoing it sees a gold arc close round the dial ({@code undone / UNDO});
 * in its last stretch a red sector grows on the dial toward twelve, and a ring on the ground at the blast's reach
 * ({@link SylarUltimatum#REACH}) fills as the clock runs out ({@link SylarUltimatum#LAST}): the server's own numbers, so
 * the ring closes as it goes off. Stopped for good, the hand stands still and the lamp is out. Shapes, not particles.
 */
final class ChargeArt {
    private static final float[] BRASS = SylarArt.BRASS, DEEP = SylarArt.DEEP, GILT = SylarArt.GILT, DIAL = rgb(0xF4ECD8),
            INK = rgb(0x2A2420), RED = SylarArt.RED, LAMP = rgb(0xFFB347), STEEL = rgb(0x8C8F96);

    private ChargeArt() {}

    static boolean live() { return !ClockworkCharge.client().isEmpty(); }

    static void drawLive(Canvas c) {
        for (ClockworkCharge k : ClockworkCharge.client()) {
            if (k.distanceToSqr(c.cx, c.cy, c.cz) > 96 * 96 || k.isInvisible()) continue;
            if (k.collar()) collar(c, k); else drum(c, k);
        }
    }

    /** Where its second hand points: a step a second, two in its last stretch; still once stopped. */
    private static float hand(ClockworkCharge k) {
        int fuse = k.fuse();
        int step = fuse <= SylarUltimatum.LAST ? fuse / 10 : fuse / 20;
        return -step * Mth.TWO_PI / 60F;
    }

    private static void drum(Canvas c, ClockworkCharge k) {
        float p = c.partial(), time = k.tickCount + p;
        Vec3 feet = k.getPosition(p);
        float yaw = (float) Math.toRadians(-k.getYRot());
        Vec3 lid = feet.add(0, .36, 0);
        boolean on = !k.stopped();
        if (c.solid()) {
            // The drum: two boxes turned against each other read round from any side, a lip at the top and three feet.
            c.box(feet.add(0, .2, 0), .19F, .14F, .19F, yaw, 0, 0, DEEP, 1);
            c.box(feet.add(0, .2, 0), .19F, .14F, .19F, yaw + Mth.PI / 4, 0, 0, DEEP, 1);
            c.box(feet.add(0, .335, 0), .21F, .02F, .21F, yaw, 0, 0, BRASS, 1);
            c.box(feet.add(0, .335, 0), .21F, .02F, .21F, yaw + Mth.PI / 4, 0, 0, BRASS, 1);
            for (int i = 0; i < 3; i++) {
                float a = yaw + i * Mth.TWO_PI / 3;
                c.box(feet.add(Mth.sin(a) * .15, .03, Mth.cos(a) * .15), .03F, .03F, .03F, a, 0, 0, BRASS, 1);
            }
            // The winding key on its side.
            Vec3 side = new Vec3(Mth.sin(yaw + Mth.HALF_PI), 0, Mth.cos(yaw + Mth.HALF_PI));
            c.box(feet.add(0, .22, 0).add(side.scale(.24)), .02F, .05F, .06F, yaw + Mth.HALF_PI, 0, 0, STEEL, 1);
        }
        if (c.soft()) {
            c.disc(lid, UP, .17F, DIAL, .95F, .9F);
            c.ring(lid, UP, .175F, .012F, 0, Mth.TWO_PI, BRASS, .9F);
            for (int i = 0; i < 12; i++) c.spoke(lid.add(0, .003, 0), UP, i * Mth.TWO_PI / 12, .13F, .16F, i % 3 == 0 ? .012F : .006F, INK, .8F);
            // The last stretch: a red sector closing on twelve as the clock runs out.
            int fuse = k.fuse();
            if (on && fuse <= SylarUltimatum.LAST) {
                float left = Mth.clamp((fuse - p) / SylarUltimatum.LAST, 0, 1);
                c.ring(lid.add(0, .004, 0), UP, .065F, .065F, 0, Mth.TWO_PI * (1 - left), RED, .55F);
            }
            c.spoke(lid.add(0, .008, 0), UP, hand(k), 0, .15F, .01F, INK, 1);
            // Two gears turning in its side, through a window.
            Vec3 side = new Vec3(Mth.sin(yaw), 0, Mth.cos(yaw));
            for (int g = 0; g < 2; g++) {
                Vec3 hub = feet.add(0, .19, 0).add(side.scale(.195)).add(new Vec3(-side.z, 0, side.x).scale(g == 0 ? -.06 : .06));
                float spin = (on ? time * .12F : 0) * (g == 0 ? 1 : -1.6F);
                c.disc(hub, side, .05F, BRASS, .9F, .8F);
                for (int t = 0; t < 6; t++) c.spoke(hub, side, spin + t * Mth.TWO_PI / 6, .035F, .065F, .012F, DEEP, 1);
            }
        }
        if (c.glow()) {
            if (on) {
                // The lamp winks with each tick.
                int every = k.fuse() <= 60 ? 5 : k.fuse() <= SylarUltimatum.LAST ? 10 : 20;
                float wink = 1 - Mth.clamp(((k.fuse() % every) + p) / 4F, 0, 1);
                c.glow(feet.add(0, .43, 0), .06F + .08F * wink, k.fuse() <= SylarUltimatum.LAST ? RED : LAMP, .4F + .6F * wink);
                undone(c, k, lid);
                lastRing(c, k, feet, p);
            }
        }
    }

    private static void collar(Canvas c, ClockworkCharge k) {
        float p = c.partial();
        Vec3 at = k.getPosition(p);
        float yaw = (float) Math.toRadians(-Mth.rotLerp(p, k.yRotO, k.getYRot()));
        Vec3 face = new Vec3(Mth.sin(yaw), 0, Mth.cos(yaw));
        Vec3 dial = at.add(face.scale(.27)).add(0, .02, 0);
        boolean on = !k.stopped();
        if (c.solid()) {
            c.box(dial.subtract(face.scale(.02)), .07F, .07F, .03F, yaw, 0, 0, DEEP, 1);
            for (int i = 0; i < 8; i++) {
                float a = yaw + i * Mth.TWO_PI / 8;
                c.box(at.add(Mth.sin(a) * .25, 0, Mth.cos(a) * .25), .1F, .035F, .02F, a, 0, 0, BRASS, 1);
            }
        }
        if (c.soft()) {
            c.disc(dial.add(face.scale(.012)), face, .06F, DIAL, .95F, .9F);
            c.spoke(dial.add(face.scale(.016)), face, hand(k), 0, .05F, .006F, INK, 1);
            if (on && k.fuse() <= SylarUltimatum.LAST)
                c.ring(dial.add(face.scale(.014)), face, .025F, .025F, 0,
                        Mth.TWO_PI * (1 - Mth.clamp((k.fuse() - p) / SylarUltimatum.LAST, 0, 1)), RED, .55F);
        }
        if (c.glow() && on) {
            int every = k.fuse() <= SylarUltimatum.LAST ? 10 : 20;
            float wink = 1 - Mth.clamp(((k.fuse() % every) + p) / 4F, 0, 1);
            c.glow(dial.add(face.scale(.03)), .04F + .05F * wink, LAMP, .35F + .5F * wink);
            undone(c, k, dial.add(face.scale(.02)));
        }
    }

    /** Whoever is undoing it: a gold arc closing round it. */
    private static void undone(Canvas c, ClockworkCharge k, Vec3 at) {
        int undone = k.undone();
        if (undone <= 0) return;
        float f = Mth.clamp(undone / (float) SylarUltimatum.UNDO, 0, 1);
        Vec3 axis = k.collar() ? new Vec3(Mth.sin((float) Math.toRadians(-k.getYRot())), 0, Mth.cos((float) Math.toRadians(-k.getYRot()))) : UP;
        float r = k.collar() ? .09F : .24F;
        c.ring(at, axis, r, .02F, 0, Mth.TWO_PI, GILT, .2F);
        c.ring(at, axis, r, .03F, 0, Mth.TWO_PI * f, GILT, .9F);
    }

    /** Its last stretch: the blast's reach on the ground, filling as the clock runs out. */
    private static void lastRing(Canvas c, ClockworkCharge k, Vec3 feet, float p) {
        int fuse = k.fuse();
        if (fuse > SylarUltimatum.LAST) return;
        float f = 1 - Mth.clamp((fuse - p) / SylarUltimatum.LAST, 0, 1);
        Vec3 ground = feet.add(0, .05, 0);
        float r = (float) SylarUltimatum.REACH;
        c.ring(ground, UP, r, .08F, 0, Mth.TWO_PI, BRASS, .35F);
        c.ring(ground, UP, r, .14F, -Mth.HALF_PI, -Mth.HALF_PI + Mth.TWO_PI * f, RED, .75F);
        c.ring(ground, UP, r * f, .05F, 0, Mth.TWO_PI, RED, .25F + .35F * f);
    }
}
