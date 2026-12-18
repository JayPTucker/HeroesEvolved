package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.endgame.EndClientState;
import com.jayptucker.heroesevolved.endgame.EndView;
import com.jayptucker.heroesevolved.endgame.Riftwing;
import com.jayptucker.heroesevolved.endgame.SealBrood;
import com.jayptucker.heroesevolved.endgame.SealGeometry;
import com.jayptucker.heroesevolved.endgame.SealView;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.rgb;
import static com.jayptucker.heroesevolved.client.effects.setpiece.Canvas.smooth;
import static net.minecraft.util.Mth.*;

/**
 * The Living Seal's brood (December 2026; {@link Riftwing}, {@link SealBrood}), in the Seal's own language: lean flyers
 * of dark violet hide whose wing membranes carry the Seal's veins, a throat that fills with breath before each spit, and
 * the spit's ring that converges and seats on its mark exactly as the glob lands ({@link SealArt#seat}, in breath).
 * Shapes, not particles: every part in the wing's own frame; the server keeps every timing ({@link SealGeometry}).
 */
final class RiftwingArt {
    private static final float[] HIDE = rgb(0x2A1840), HIDE_LIGHT = rgb(0x47306B), MEMBRANE = rgb(0x3A2260), BONE = rgb(0xCFC6E0),
            VEIN = SealArt.SEAL, EYES = SealArt.FRACTURE, THROAT = SealArt.BREATH;

    private RiftwingArt() {}

    static boolean live() {
        if (!Riftwing.client().isEmpty()) return true;
        EndView v = EndClientState.view();
        return v.dragonFight() && v.seal().move() == SealGeometry.Move.BROOD;
    }

    static void drawLive(Canvas c) {
        for (Riftwing w : Riftwing.client()) {
            if (w.distanceToSqr(c.cx, c.cy, c.cz) > 160 * 160) continue;
            wing(c, w);
        }
        throat(c);
    }

    // ------------------------------------------------------------------ a Riftwing

    private static void wing(Canvas c, Riftwing w) {
        float p = c.partial(), time = w.tickCount + p, since = w.stateTicks(p);
        Riftwing.State state = w.state();
        float yaw = (float) Math.toRadians(Mth.rotLerp(p, w.yRotO, w.getYRot())), pitch = (float) Math.toRadians(Mth.lerp(p, w.xRotO, w.getXRot()));
        float dying = w.deathTime > 0 || !w.isAlive() ? Mth.clamp((w.deathTime + p) / Riftwing.DEATH_TICKS, 0, 1) : 0;
        // Wing beat and fold by state: a steady beat circling, tucked back in the dive, flared and beating hard in the stall.
        float flap, flex, fold, jaw = 0, charge = 0;
        switch (state) {
            case DIVE -> {
                int windup = SealGeometry.spitWindup(Math.max(1, EndClientState.view().phase()));
                float k = smooth(0, 6, since);
                flap = Mth.lerp(k, sin(time * .45F) * .6F, -.25F); flex = .55F; fold = k;
                charge = smooth(0, windup - SealGeometry.GLOB_FLIGHT, since);
                jaw = smooth(windup - SealGeometry.GLOB_FLIGHT - 3, windup - SealGeometry.GLOB_FLIGHT, since);
                pitch += .25F * k;
            }
            case STALL -> { flap = .45F + sin(time * 1.1F) * .35F; flex = .1F; fold = 0; jaw = 1 - smooth(4, 10, since) * .6F; charge = .4F * (1 - smooth(0, 6, since)); pitch -= .5F; }
            case HOME -> { flap = sin(time * .7F) * .7F; flex = .35F + .2F * sin(time * .7F - .8F); fold = .3F; }
            default -> { flap = sin(time * .45F) * .6F; flex = .3F + .2F * sin(time * .45F - .8F); fold = 0; }
        }
        if (dying > 0) { flap = Mth.lerp(dying, flap, -1.1F); fold = Mth.lerp(dying, fold, .6F); pitch += dying * 1.2F; }
        float roll = dying * 2.2F;
        Frame f = new Frame(w.getPosition(p).add(0, w.getBbHeight() / 2, 0), yaw, pitch, roll);
        float alpha = 1 - dying;

        // The tail's sway, the same in every pass.
        Vec3[] tail = new Vec3[5];
        for (int i = 0; i < 5; i++) {
            float k = i / 4F, z = -.45F - k * 1.45F;
            tail[i] = f.at(sin(time * .3F - k * 2.2F) * .14F * k, -.02F + sin(time * .45F - k) * .04F * k, z);
        }
        if (c.solid() && dying < .5F) {
            // Torso broad at the chest, tapering to the tail; neck and skull; a hinged jaw; horns swept back.
            c.shard(f.at(0, 0, .45F), f.at(0, 0, -.6F), .2F, 5, 0, HIDE, 1);
            c.shard(f.at(0, .02F, .3F), f.at(0, .01F, .95F), .12F, 4, .4F, HIDE, 1);
            c.shard(f.at(0, .05F, .72F), f.at(0, -.01F, 1.14F), .11F, 4, 0, HIDE_LIGHT, 1);
            c.shard(f.at(0, -.06F, .74F), f.at(0, -.06F - jaw * .2F, 1.08F), .055F, 3, 0, HIDE_LIGHT, 1);
            for (int s = -1; s <= 1; s += 2) c.shard(f.at(s * .06F, .1F, .82F), f.at(s * .13F, .24F, .58F), .03F, 3, 0, BONE, 1);
            for (int i = 0; i < 4; i++) c.shard(tail[i], tail[i + 1], .11F - i * .025F, 4, 0, HIDE, 1);
            c.shard(tail[4], tail[4].add(tail[4].subtract(tail[3]).normalize().scale(.35)), .07F, 3, 0, BONE, 1);
        }
        for (int s = -1; s <= 1; s += 2) membrane(c, f, s, flap, flex, fold, time, alpha, state == Riftwing.State.STALL);
        if (c.glow()) {
            for (int s = -1; s <= 1; s += 2) c.glow(f.at(s * .065F, .085F, .98F), .07F, EYES, .95F * alpha);
            if (charge > 0) {
                // Its throat filling with breath before the spit.
                c.glow(f.at(0, -.06F, .78F), .14F + .3F * charge, THROAT, .85F * charge * alpha);
                c.glow(f.at(0, -.03F, .45F), .1F + .18F * charge, THROAT, .5F * charge * alpha);
            }
            if (state == Riftwing.State.DIVE) {
                // The air it tears through.
                Vec3 v = w.getDeltaMovement();
                if (v.lengthSqr() > .04) for (int s = -1; s <= 1; s += 2) c.line(f.at(s * .9F, .05F, -.1F), f.at(s * .9F, .05F, -.1F).subtract(v.scale(3)), .03F, VEIN, .5F * alpha, 0);
            }
            if (dying > 0) for (int i = 0; i < 8; i++) {
                float a = i * TWO_PI / 8 + w.getId();
                Vec3 o = f.origin().add(cos(a) * dying * 1.6, sin(a * 1.7F) * dying * .8, sin(a) * dying * 1.6);
                c.line(o, o.add(cos(a) * .3, .2, sin(a) * .3), .05F, i % 2 == 0 ? VEIN : EYES, (1 - dying), 0);
            }
        }
    }

    /**
     * One wing in the wing's frame ({@code side} 1 its right): a leading bone from shoulder to elbow to tip, and a membrane
     * from it back to the flank, its veins glowing in the Seal's violet. {@code flap} raises it about the body's axis,
     * {@code flex} bends the hand, {@code fold} sweeps it back for a dive.
     */
    private static void membrane(Canvas c, Frame f, int side, float flap, float flex, float fold, float time, float alpha, boolean flared) {
        float span = flared ? 1.08F : 1;
        Vec3 shoulder = f.at(side * .16F, .06F, .22F);
        float ex = side * .62F * cos(flap) * (1 - .35F * fold) * span, ey = .06F + .62F * sin(flap);
        Vec3 elbow = f.at(ex, ey, .12F - .3F * fold);
        float hand = flap - flex * .9F;
        float tx = ex + side * .78F * cos(hand) * (1 - .45F * fold) * span, ty = ey + .78F * sin(hand);
        Vec3 tip = f.at(tx, ty, -.2F - .55F * fold), mid = f.at(ex * .85F, ey - .08F, -.58F - .2F * fold), hip = f.at(side * .12F, 0, -.48F);
        if (c.solid() && alpha > .5F) {
            c.shard(shoulder, elbow, .045F, 4, 0, HIDE_LIGHT, 1);
            c.shard(elbow, tip, .032F, 4, 0, HIDE_LIGHT, 1);
            c.shard(tip, tip.add(tip.subtract(elbow).normalize().scale(.18)), .02F, 3, 0, BONE, 1);
        }
        if (c.soft()) {
            c.tri(shoulder, elbow, hip, MEMBRANE, .92F * alpha, .9F * alpha, .92F * alpha);
            c.tri(elbow, mid, hip, MEMBRANE, .9F * alpha, .85F * alpha, .92F * alpha);
            c.tri(elbow, tip, mid, MEMBRANE, .9F * alpha, .75F * alpha, .85F * alpha);
        }
        if (c.glow()) {
            float pulse = .35F + .25F * sin(time * .2F + side);
            c.line(elbow, mid, .025F, VEIN, pulse * alpha, pulse * .4F * alpha);
            c.line(tip, mid, .02F, VEIN, pulse * alpha, pulse * .3F * alpha);
            c.line(shoulder.lerp(elbow, .5), hip.lerp(mid, .5), .02F, VEIN, pulse * .7F * alpha, pulse * .3F * alpha);
        }
    }

    /** Brood Spew's windup on the Dragon itself: breath light climbing its neck and swelling in its throat, then the retch. */
    private static void throat(Canvas c) {
        if (!c.glow()) return;
        EndView v = EndClientState.view();
        if (!v.dragonFight() || v.seal().move() != SealGeometry.Move.BROOD || c.level == null) return;
        if (!(c.level.getEntity(v.dragon()) instanceof EnderDragon dragon)) return;
        SealView s = v.seal();
        float t = s.age() + EndClientState.since(c.partial()), w = Math.max(1, s.windup());
        float charge = smooth(0, w, t), out = 1 - smooth(w + SealGeometry.SPEW_TICKS, w + SealGeometry.SPEW_TICKS + 8, t);
        if (charge <= 0 || out <= 0) return;
        Vec3 head = dragon.head.getBoundingBox().getCenter(), chest = SealGeometry.chest(dragon);
        for (int i = 0; i < 6; i++) {
            // Light climbing from the chest up the neck to the jaw as it fills.
            float k = i / 5F, lit = smooth(k * .7F, k * .7F + .3F, charge);
            c.glow(chest.lerp(head, k).add(0, sin(k * PI) * 1.2, 0), .5F + .5F * k, THROAT, .55F * lit * out);
        }
        float beat = .85F + .15F * sin(t * 1.4F);
        c.glow(head, (1.1F + 1.6F * charge) * beat, THROAT, .75F * charge * out);
        if (t >= w) c.glow(head, 3.2F * (1 - smooth(w, w + SealGeometry.SPEW_TICKS, t)), EYES, .6F * out);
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
    /** A spit's ring: the Seal's converging rings in breath, seating as the glob lands; gone if the wing died unspat. */
    private static void mark(Canvas c, Active a, float t, int fill) {
        if (t < 0 || t > fill + 10) return;
        Entity wing = a.bound(c);
        boolean spat = t >= fill - SealGeometry.GLOB_FLIGHT;
        if (!spat && (wing == null || !wing.isAlive())) return;
        Vec3 spot = a.origin();
        if (t > fill) { SealArt.seat(c, spot, a.scale(), 1, SealArt.FRACTURE, 1 - (t - fill) / 10F, true); return; }
        float p = Mth.clamp(t / fill, 0, 1), alpha = smooth(0, 3, t);
        SealArt.seat(c, spot, a.scale(), p, THROAT, alpha, false);
        if (c.glow() && wing != null && wing.isAlive() && !spat) {
            // Who is coming: a thin thread from the diving wing down to its mark.
            Vec3 from = wing.getPosition(c.partial()).add(0, .3, 0), g = EndBattleArt.ground(c, spot);
            c.line(from, g.add(0, .2, 0), .02F + .03F * p, THROAT, alpha * .15F, alpha * .6F * p);
        }
    }
    /** Brood Spew's arcs: from the jaw out to where each wing will take wing, a dash crawling along each as it fills. */
    private static void spew(Canvas c, Active a, float t, int fill) {
        if (!c.glow() || t < 0 || t > fill + SealGeometry.SPEW_TICKS + 6) return;
        Vec3 from = a.origin(), to = a.target();
        float p = Mth.clamp(t / fill, 0, 1), alpha = smooth(0, 4, t) * (1 - smooth(fill + SealGeometry.SPEW_TICKS, fill + SealGeometry.SPEW_TICKS + 6, t));
        Vec3[] arc = new Vec3[17];
        double rise = 3 + from.distanceTo(to) * .15;
        for (int i = 0; i < 17; i++) { float k = i / 16F; arc[i] = from.lerp(to, k).add(0, 4 * rise * k * (1 - k), 0); }
        c.ribbon(arc, .04F + .04F * p, SealArt.SEAL, alpha * .15F, alpha * .55F);
        int at = Math.min(16, Math.round(p * 16));
        c.glow(arc[at], .25F + .2F * p, THROAT, alpha * .8F);
        if (t >= fill) c.glow(to, .6F, SealArt.FRACTURE, alpha);
    }
    /** A homing wing's thread to the Dragon's head: it flickers like a pulse. */
    private static void home(Canvas c, Active a, float t) {
        if (!c.glow() || t < 0 || t > 8) return;
        Entity wing = a.bound(c);
        if (wing == null || !wing.isAlive()) return;
        Vec3 from = wing.getPosition(c.partial()).add(0, .3, 0);
        float alpha = (1 - t / 8F) * (.6F + .4F * sin(c.time() * .8F));
        c.bolt(from, a.target(), wing.getId() + (int) c.time() / 3, .5F, .05F, SealArt.SEAL, alpha);
    }
    /** A glob of breath in flight: a dark core in a violet glow with a tail; sent back, it burns white. */
    private static void glob(Canvas c, Active a, float t, boolean returned) {
        if (t < 0 || t > 3) return;
        Entity glob = a.bound(c);
        if (glob == null || glob.isRemoved()) return;
        Vec3 at = glob.getPosition(c.partial()).add(0, glob.getBbHeight() / 2, 0), back = glob.getDeltaMovement().scale(-2.5);
        float[] tint = returned ? SealArt.FRACTURE : THROAT;
        if (c.soft()) c.sphere(at, .2F, SealArt.VOID, .85F);
        if (c.glow()) {
            c.glow(at, .55F, tint, .9F);
            c.glow(at, .22F, SealArt.FRACTURE, .7F);
            Vec3[] trail = new Vec3[6];
            for (int i = 0; i < 6; i++) { float k = i / 5F; trail[i] = at.add(back.scale(k)).add(0, sin(c.time() * .9F + k * 4) * .08 * k, 0); }
            c.ribbon(trail, .22F, tint, .7F, 0);
        }
    }
    /** A wing coming apart: violet shards thrown out and a ring of light. */
    private static void burst(Canvas c, Active a, float t) {
        if (!c.glow() || t < 0 || t > 12) return;
        float k = t / 12F, alpha = 1 - k;
        Vec3 o = a.origin();
        c.glow(o, .4F + 1.2F * k, SealArt.SEAL, alpha * .8F);
        c.ring(o, new Vec3(0, 1, 0), .3F + 2.2F * k, .05F, 0, TWO_PI, SealArt.SEAL, alpha);
        for (int i = 0; i < 10; i++) {
            float ang = i * TWO_PI / 10 + i * .7F;
            Vec3 d = new Vec3(cos(ang), sin(ang * 2.3F) * .6, sin(ang)).normalize();
            Vec3 at = o.add(d.scale(2.4 * k)).add(0, -1.2 * k * k, 0);
            c.line(at, at.add(d.scale(.35)), .05F, i % 3 == 0 ? SealArt.FRACTURE : THROAT, alpha, 0);
        }
    }
    /** A wing swallowed at the jaw: a ring of the Seal round its head, the Dragon mended. */
    private static void mend(Canvas c, Active a, float t) {
        if (!c.glow() || t < 0 || t > 16) return;
        float k = t / 16F, alpha = 1 - k;
        Vec3 head = a.origin();
        c.glow(head, 1.6F * (1 - k * .5F), SealArt.SEAL, alpha * .8F);
        for (int i = 0; i < 2; i++) c.ring(head, new Vec3(sin(i * 1.3F) * .4, 1, cos(i * 1.3F) * .4).normalize(), 1 + 3 * k + i, .06F, 0, TWO_PI, i == 0 ? SealArt.SEAL : SealArt.FRACTURE, alpha);
    }

    /** The wing's own frame, turned the way {@link Canvas#box} turns its corners (as CompanyArt's drones). */
    private record Frame(Vec3 origin, float yaw, float pitch, float roll) {
        Vec3 at(float x, float y, float z) {
            float cy0 = cos(yaw), sy0 = sin(yaw), cp = cos(pitch), sp = sin(pitch), cr = cos(roll), sr = sin(roll);
            float x1 = x * cr - y * sr, y1 = x * sr + y * cr;
            float y2 = y1 * cp - z * sp, z2 = y1 * sp + z * cp;
            float x3 = x1 * cy0 - z2 * sy0, z3 = x1 * sy0 + z2 * cy0;
            return origin.add(x3, y2, z3);
        }
    }
}
