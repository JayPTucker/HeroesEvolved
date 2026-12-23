package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.endgame.EndClientState;
import com.jayptucker.heroesevolved.endgame.EndView;
import com.jayptucker.heroesevolved.endgame.Riftwing;
import com.jayptucker.heroesevolved.endgame.SealBrood;
import com.jayptucker.heroesevolved.endgame.SealGeometry;
import com.jayptucker.heroesevolved.endgame.SealView;
import com.jayptucker.heroesevolved.entity.client.RiftwingRenderer;
import com.jayptucker.heroesevolved.entity.client.SealBody;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;
import static net.minecraft.util.Mth.*;

/**
 * What is light and air about the Living Seal's brood ({@link Riftwing}, {@link SealBrood}); the wings themselves are small
 * Dragons ({@link RiftwingRenderer}). A throat fills with fire before each spit, the island cracks open under whoever it is
 * for ({@link Radiance#rift}, full exactly as the spit lands), and what is spat is burning breath with a tail. The server
 * keeps every timing ({@link SealGeometry}).
 */
final class RiftwingArt {
    private static final float[] HIDE = rgb(0x2B2436), WHITE = rgb(0xFFF3D6);

    private RiftwingArt() {}

    static boolean live() {
        if (!Riftwing.client().isEmpty()) return true;
        EndView v = EndClientState.view();
        return v.dragonFight() && v.seal().move() == SealGeometry.Move.BROOD;
    }

    static void drawLive(Canvas c) {
        for (Riftwing w : Riftwing.client()) if (w.isAlive() && w.distanceToSqr(c.cx, c.cy, c.cz) < 160 * 160) wing(c, w);
        throat(c);
    }

    /** The breath in its throat, and in a dive the air it goes through. */
    private static void wing(Canvas c, Riftwing w) {
        float p = c.partial(), charge = RiftwingRenderer.charge(w, p);
        if (charge > 0) {
            Vec3 mouth = RiftwingRenderer.mouth(w, p), back = Vec3.directionFromRotation(w.getViewXRot(p), w.getViewYRot(p)).scale(-1);
            // Fire coming up its neck and out between its teeth.
            Radiance.plasma(c, new Vec3[] {mouth.add(back.scale(.9)), mouth.add(back.scale(.4)), mouth, mouth.subtract(back.scale(.25 + .3 * charge))},
                    new float[] {.05F, .12F + .08F * charge, .15F + .16F * charge, .03F}, new float[] {0, .7F * charge, charge, 0}, SealArt.light(), .5F, .5F + .4F * charge, w.getId() * .13F);
            if (charge > .6F) Radiance.lamp(c, mouth, 3.5F, SealArt.light(), (charge - .6F) * 1.6F, false, 0, .1F);
        }
        Vec3 v = w.getDeltaMovement();
        if (w.state() == Riftwing.State.DIVE && v.lengthSqr() > .09) {
            Vec3 at = w.getPosition(p).add(0, .35, 0), side = norm(new Vec3(-v.z, 0, v.x));
            for (int s = -1; s <= 1; s += 2) {
                Vec3 tip = at.add(side.scale(s * .62)).add(norm(v).scale(-.5));
                Refraction.streak(c, tip.subtract(v.scale(4)), tip, .02F, .12F, .5F, .2F, .15F, .8F);
            }
        }
    }
    private static Vec3 norm(Vec3 v) { return v.lengthSqr() < 1e-8 ? new Vec3(0, 1, 0) : v.normalize(); }

    /** The Dragon bringing them up (Brood Spew): fire climbing its neck under the hide, swelling at the jaw, and then out. */
    private static void throat(Canvas c) {
        EndView v = EndClientState.view();
        if (!v.dragonFight() || v.seal().move() != SealGeometry.Move.BROOD) return;
        SealView s = v.seal();
        Vec3 mouth = SealBody.point(SealBody.Point.MOUTH), chest = SealBody.point(SealBody.Point.CHEST), crown = SealBody.point(SealBody.Point.CROWN);
        if (mouth == null || chest == null || crown == null) return;
        float t = s.age() + EndClientState.since(c.partial()), w = Math.max(1, s.windup());
        float charge = smooth(0, w, t), out = 1 - smooth(w + SealGeometry.SPEW_TICKS, w + SealGeometry.SPEW_TICKS + 8, t);
        if (charge <= 0 || out <= 0) return;
        // Three swallows of it go up the neck, each bigger than the one before.
        Vec3[] neck = new Vec3[12]; float[] wide = new float[12], al = new float[12];
        for (int i = 0; i < 12; i++) {
            float k = i / 11F, lump = Math.max(0, sin((k * 1.2F - t * .055F) * TWO_PI));
            neck[i] = chest.lerp(crown, k).add(0, sin(k * PI) * .8, 0);
            wide[i] = .35F + (.5F + .6F * charge) * lump * lump;
            al[i] = smooth(k * .7F, k * .7F + .3F, charge) * (.25F + .75F * lump) * out * smooth(0, .15F, k);
        }
        Radiance.plasma(c, neck, wide, al, SealArt.light(), .3F, .5F, .7F);
        Radiance.glow(c, mouth, (.7F + 1.3F * charge) * (.93F + .07F * sin(t * 1.4F)), SealArt.light(), .85F * charge * out, .8F, .7F, .2F);
        Radiance.lamp(c, mouth, 5 + 9 * charge, SealArt.light(), .7F * charge * out, true, 0, .3F);
        if (t >= w && t < w + 9) {
            float k = (t - w) / 9;
            Refraction.halo(c, mouth, 1 + 6 * k, .8F, 1 - k, .5F, .25F, 1 - k);
        }
    }

    // ------------------------------------------------------------------ the brood's pieces

    static void draw(Canvas c, Active a, float t) {
        int role = SealBrood.seedRole(a.seed()), fill = Math.max(1, SealBrood.seedFill(a.seed()));
        switch (role) {
            case SealBrood.MARK -> mark(c, a, t, fill);
            case SealBrood.SPEW -> spew(c, a, t, fill);
            case SealBrood.HOME -> home(c, a, t);
            case SealBrood.GLOB -> glob(c, a, t, SealBrood.seedFill(a.seed()) == 1);
            case SealBrood.BURST -> burst(c, a, t);
            case SealBrood.MEND -> mend(c, a, t);
            default -> {}
        }
    }
    /** Where a spit will land: the ground opens, full as it lands; and closes again if the wing died before it spat. */
    private static void mark(Canvas c, Active a, float t, int fill) {
        if (t < 0 || t > fill + 14) return;
        Entity wing = a.bound(c);
        if (t < fill - SealGeometry.GLOB_FLIGHT && (wing == null || !wing.isAlive())) return;
        float seed = (float) ((a.origin().x * .37 + a.origin().z * .61) % 7);
        if (t <= fill) { Radiance.rift(c, a.origin(), a.scale(), 0, t / fill, SealArt.light(), smooth(0, 3, t), seed); return; }
        Radiance.rift(c, a.origin(), a.scale(), 0, 1 + (t - fill) / 14F, SealArt.light(), 1, seed);
        InheritanceArt.impact(c, EndBattleArt.ground(c, a.origin()), 1.2F, t - fill, 14, SealArt.light(), (int) (seed * 100), .7F);
    }
    /** Where each will be spat to: the air dented along its way there, tightening as the throat fills. */
    private static void spew(Canvas c, Active a, float t, int fill) {
        if (t < 0 || t > fill + 6) return;
        Vec3 from = SealBody.point(SealBody.Point.MOUTH), to = a.target();
        if (from == null || fill <= 1) from = a.origin();
        float p = Mth.clamp(t / fill, 0, 1), alpha = smooth(0, 4, t) * (1 - smooth(fill, fill + 6, t));
        Vec3[] arc = new Vec3[17]; float[] w = new float[17], al = new float[17];
        double rise = 3 + from.distanceTo(to) * .15;
        for (int i = 0; i < 17; i++) {
            float k = i / 16F;
            arc[i] = from.lerp(to, k).add(0, 4 * rise * k * (1 - k), 0);
            w[i] = .10F + .10F * p;
            al[i] = alpha * smooth(k - .1F, k + .1F, p * 1.3F) * (.2F + .8F * Math.max(0, sin((k * 4 - t * .09F) * TWO_PI))) * .7F;
        }
        Radiance.plasma(c, arc, w, al, SealArt.light(), .2F, .3F, (float) (to.x % 5));
    }
    /** One going home to feed the Dragon: what is in it is already pulled out of it, toward the jaw. */
    private static void home(Canvas c, Active a, float t) {
        if (t < 0 || t > 8) return;
        Entity wing = a.bound(c);
        if (wing == null || !wing.isAlive()) return;
        Vec3 from = wing.getPosition(c.partial()).add(0, .35, 0), to = SealBody.point(SealBody.Point.MOUTH);
        if (to == null) to = a.target();
        Vec3[] l = new Vec3[12]; float[] w = new float[12], al = new float[12];
        for (int i = 0; i < 12; i++) {
            float k = i / 11F;
            l[i] = from.lerp(to, k).add(0, sin(k * PI) * .8 + .2 * sin(k * 9 - c.time() * .4F), 0);
            w[i] = .16F * (1 - .6F * k);
            al[i] = (1 - t / 8) * .8F * (.3F + .7F * Math.max(0, sin((k * 3 - c.time() * .07F) * TWO_PI)));
        }
        Radiance.plasma(c, l, w, al, SealArt.light(), .4F, .4F, wing.getId() * .1F);
    }
    /** A gob of burning breath with its tail after it; one a fighter sent back is white hot. */
    private static void glob(Canvas c, Active a, float t, boolean returned) {
        if (t < 0 || t > 3) return;
        Entity glob = a.bound(c);
        if (glob == null || glob.isRemoved()) return;
        Vec3 at = glob.getPosition(c.partial()).add(0, glob.getBbHeight() / 2, 0), way = norm(glob.getDeltaMovement());
        float[] tint = returned ? WHITE : SealArt.light();
        Vec3[] l = new Vec3[7]; float[] w = new float[7], al = new float[7];
        for (int i = 0; i < 7; i++) {
            float k = i / 6F;
            l[i] = at.add(way.scale(.3 - 2.6 * k)).add(0, sin(c.time() * .9F + k * 5) * .1 * k, 0);
            w[i] = .42F * (float) Math.pow(1 - k, .7) * smooth(-.15F, .12F, k) + .02F;
            al[i] = (1 - k * .8F) * smooth(-.12F, .08F, k);
        }
        Radiance.plasma(c, l, w, al, tint, .55F, .9F, glob.getId() * .17F);
        Radiance.lamp(c, at, 4, tint, .7F, false, 0, .2F);
        Refraction.streak(c, at.subtract(way.scale(2)), at, .1F, .4F, .5F, .3F, .2F, 1);
    }
    /** One coming apart: its hide in pieces, and the fire that was in it. */
    private static void burst(Canvas c, Active a, float t) {
        if (t < 0 || t > 16) return;
        Vec3 at = a.origin().add(0, .3, 0);
        int seed = (int) (at.x * 31 + at.z * 17);
        InheritanceArt.chips(c, at, new Vec3(0, .4, 0), t, 16, 18, .26F, .15F, HIDE, seed);
        InheritanceArt.sparks(c, at, new Vec3(0, .3, 0), t, 13, 16, .4F, SealArt.light(), seed);
        if (t < 7) {
            float k = t / 7;
            Refraction.halo(c, at, .4F + 1.8F * k, .8F, 1 - k, .5F, .2F, 1 - k);
            Radiance.glow(c, at, .5F + .8F * k, SealArt.light(), 1 - k, .8F, .9F, seed * .1F);
        }
    }
    /** One swallowed: it goes down the Dragon's throat as light. */
    private static void mend(Canvas c, Active a, float t) {
        if (t < 0 || t > 16) return;
        Vec3 mouth = SealBody.point(SealBody.Point.MOUTH), chest = SealBody.point(SealBody.Point.CHEST);
        if (mouth == null || chest == null) { mouth = a.origin(); chest = a.origin().add(0, -1, 0); }
        float k = t / 16F;
        Vec3[] l = new Vec3[8]; float[] w = new float[8], al = new float[8];
        for (int i = 0; i < 8; i++) {
            float u = i / 7F, lump = 1 - Mth.clamp(Math.abs(u - k * 1.2F) / .3F, 0, 1);
            l[i] = mouth.lerp(chest, u).add(0, sin(u * PI) * .8, 0); w[i] = .3F + 1.1F * lump; al[i] = lump;
        }
        Radiance.plasma(c, l, w, al, SealArt.light(), .3F, .7F, .4F);
        Radiance.lamp(c, mouth, 9, SealArt.light(), 1 - k, true, 0, .2F);
    }
}
