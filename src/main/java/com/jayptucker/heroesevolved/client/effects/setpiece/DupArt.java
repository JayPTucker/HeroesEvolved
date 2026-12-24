package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.client.DuplicationPoses;
import com.jayptucker.heroesevolved.client.effects.setpiece.DupCrowd.Row;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;
import com.jayptucker.heroesevolved.duplication.DupGeometry;
import com.jayptucker.heroesevolved.duplication.DuplicationMotion;
import com.jayptucker.heroesevolved.duplication.DuplicationWakes;
import com.jayptucker.heroesevolved.entity.client.ShapeDecoyRenderer;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.shapeshift.ShapeDecoy;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.function.Consumer;

import static com.jayptucker.heroesevolved.client.DuplicationPoses.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.DupCrowd.*;
import static com.jayptucker.heroesevolved.client.effects.setpiece.DupShapes.*;
import static com.jayptucker.heroesevolved.duplication.DupGeometry.*;

/** Duplication's set pieces ({@code styles/Piece}, DUP_*), on the schedule {@link DupGeometry} gives the server too. */
final class DupArt {
    private DupArt() {}

    static void draw(Canvas c, Active a, float t) {
        Entity bound = a.bound(c);
        AbstractClientPlayer who = who(c, bound);
        Vec3 from = a.origin(), to = a.target();
        switch (a.piece()) {
            case DUP_SPLIT -> split(c, who, from, to, a.seed(), t);
            case DUP_HOME -> home(c, who, from, to, a.scale(), a.seed(), t);
            case DUP_FALL -> fall(c, who, from, flat(to.subtract(from)), a.seed() == 1, t);
            case DUP_GUEST -> guest(c, who, from, to, a.scale() <= .051 ? 0 : a.scale(), a.seed(), t);
            case DUP_FAN -> blow(c, from, to.subtract(from), a.scale(), a.seed(), t);
            case DUP_FEET -> feet(c, from, flat(to.subtract(from)), t / 4, OUT, a.scale() * (1 - smooth(22, 32, t)));
            case DUP_HEARTS -> hearts(c, from, to, a.seed(), a.scale(), t);
            case DUP_SHARE -> share(c, bound, from, to, a.seed(), t);
            case DUP_SWATH -> swath(c, bound, from, to, a.scale(), a.seed(), t);
            case DUP_CHANGE -> change(c, who, from, to, a.seed(), t);
            case DUP_STAIR -> { struck(c, from.add(0, .02, 0), new Vec3(.05, 1, .1), .75, t, HOME, shares(0, 1, 1), LYING, 5, a.seed()); }
            case DUP_RING -> ring(c, who, from, flat(to.subtract(from)), a.scale(), a.seed() == 1, t);
            case DUP_NET -> net(c, who, from, t);
            case DUP_ROW -> row(c, who, from, flat(to.subtract(from)), t);
            case DUP_HOUSE -> house(c, bound, from, t);
            case DUP_SPILL -> spill(c, who, bound, from, a.seed(), t);
            case DUP_WALL -> wall(c, who, bound, a.scale(), a.seed() == 1, t);
            case DUP_NOW -> now(c, bound, from, a.scale(), t);
            case DUP_CORD -> corded(c, bound, a.seed(), a.scale(), t);
            case DUP_CHAIN -> gate(c, who, from, flat(to.subtract(from)), t);
            case DUP_TIDE -> tide(c, who, from, flat(to.subtract(from)), t);
            case DUP_PILE -> pile(c, who, from, a.scale(), t);
            case DUP_ARMS -> arms(c, who, from, flat(to.subtract(from)), a.scale(), t);
            case DUP_PLUS -> plus(c, who, bound, t);
            case DUP_WAKE -> wake(c, who, from, flat(to.subtract(from)), a.seed() == 1, t);
            default -> {}
        }
    }

    // ---- Who, and where

    /** Whose likeness a piece bound to {@code bound} wears: a player's own, or for one of a Duplicator's bodies its maker's. */
    static AbstractClientPlayer who(Canvas c, Entity bound) {
        if (bound instanceof AbstractClientPlayer player) return player;
        return bound instanceof ShapeDecoy decoy && decoy.ownerId() >= 0 && c.level.getEntity(decoy.ownerId()) instanceof AbstractClientPlayer owner ? owner : null;
    }
    /** Whether this is the player looking on, or one of theirs: what runs between them is theirs alone to see. */
    static boolean ours(Entity bound) {
        var me = Minecraft.getInstance().player;
        return me != null && bound != null && (bound == me || bound instanceof ShapeDecoy decoy && decoy.ownerId() == me.getId());
    }
    /** {@code at}, or where they have got to since if it was where they were. */
    private static Vec3 held(Canvas c, Entity body, Vec3 at) {
        if (body == null) return at;
        Vec3 now = body.getPosition(c.partial);
        return now.distanceToSqr(at) < 20 ? now : at;
    }
    static Vec3 grounded(Canvas c, Vec3 at) {
        double y = EntropyShapes.floor(c, at.add(0, .6, 0), 3);
        return Math.abs(y - at.y) < 2.4 ? new Vec3(at.x, y, at.z) : at;
    }
    /** The line of colour round them as somebody goes out from them or comes home, unless the eye is theirs. */
    static void rim(Canvas c, AbstractClientPlayer who, Ink ink, double a) {
        if (who == null || a <= .02 || !c.solid() || ConjureArt.self(who) || who.isInvisible()) return;
        DupCrowd.rim(c, who, who.getPosition(c.partial), Mth.rotLerp(c.partial, who.yBodyRotO, who.yBodyRot), like(who, c.partial), ink, a);
    }

    // ---- Out, home, and gone

    private static void split(Canvas c, AbstractClientPlayer who, Vec3 from, Vec3 to, int id, float t) {
        Entity body = id >= 0 ? c.level.getEntity(id) : null;
        Vec3 a = held(c, who, from), b = held(c, body, to);
        Vec3 way = body == null ? flat(b.subtract(a)) : Vec3.directionFromRotation(0, body.getYRot());
        feet(c, grounded(c, b), way, (t + 2) / 4, OUT, 1 - smooth(SPLIT + 2, SPLIT + 8, t));
        if (who == null) return;
        if (t < SPLIT) chain(c, who, a, b, out(t / 4.5), smooth(4, SPLIT, t), OUT, Row.PLAIN);
        rim(c, who, OUT, .8 * shows(t, 7, .5, 5));
        if (!c.solid() || body == null || !(body instanceof ShapeDecoy decoy) || !ShapeDecoyRenderer.opening(decoy, c.partial)) return;
        ArmPose pose = ClientArmPoseState.get(id);
        filled(c, who, b, body.getYRot(), does(who, pose, ClientArmPoseState.ageTicks(id), 0, 0), (t - 4.5) / 4.5, OUT);
    }

    private static void home(Canvas c, AbstractClientPlayer who, Vec3 from, Vec3 to, double size, int hearts, float t) {
        if (who == null) return;
        Vec3 now = who.getPosition(c.partial);
        boolean theirs = now.distanceToSqr(to) < 20;
        Vec3 b = theirs ? now : to;
        if (t < FOLD) chain(c, who, from, b, out(t / 4), smooth(2.5, FOLD, t), HOME, Row.PLAIN);
        feet(c, grounded(c, from), flat(b.subtract(from)), 1, HOME, .8 * (1 - smooth(2, 9, t)));
        if (!theirs) { feet(c, grounded(c, b), flat(b.subtract(from)), t / 4, HOME, 1 - smooth(9, 15, t)); return; }
        rim(c, who, HOME, (.5 + .5 * size) * shows(t - FOLD + 1, 10, .5, 8));
        // What it had left comes back with it: only they are told how much.
        if (hearts > 0 && ours(who) && t > FOLD) for (int i = 0; i < Math.min(8, (hearts + 1) / 2); i++) {
            double e = t - FOLD - i * 1.4;
            if (e > 0 && e < 14) heart(c, now.add(0, 1.2 + e * .07, 0).add(right(flat(c.camera().subtract(now).yRot(1.57F))).scale((i % 2 == 0 ? .3 : -.3) * (1 + i * .15))), .022 * unit((14 - e) / 4), 1);
        }
    }

    /** One of them struck down: flat in three ticks, over backward like a sheet of card, and shut edge on where it lies. */
    private static void fall(Canvas c, AbstractClientPlayer who, Vec3 at, Vec3 way, boolean crowd, float t) {
        double e = crowd ? t * 1.6 : t;
        if (who == null || e > 24) return;
        double over = Math.pow(unit((e - 2) / 8), 2);
        if (c.solid()) stand(c, who, at.add(0, .03 * over, 0), yaw(way), m -> {
            linked((float) mixN(.3, 1.15, unit(e / 4)), 0, 0, 0).accept(m);
            m.head.xRot = (float) (-.5 * unit(e / 3));
        }).whole(Math.max(.05, 1 - snap(e / 4))).wide(1 - smooth(13, 22, e)).edge(unit(e / 2)).halo(CORAL, CORAL_D, unit(e / 2)).tipped(-1.53 * over, 0);
        bits(c, at.add(0, 1.1, 0), way.scale(-1), t, crowd ? 5 : 12, HOME, 7, .13);
        if (c.glow() && t < 5) c.glow(at.add(0, 1.1, 0), 1.1F, CORAL, .5F * (1 - t / 5));
    }

    /** Poses that run all the way there, and those that keep the way their maker is facing. */
    private static boolean runs(ArmPose pose) { return switch (pose) { case DUP_CHARGE, DUP_LINE, DUP_SIDE_LEFT, DUP_SIDE_RIGHT, DUP_SHUFFLE, DUP_LEG_UP -> true; default -> false; }; }
    private static boolean faces(ArmPose pose, double far) { return switch (pose) { case DUP_SIDE_LEFT, DUP_SIDE_RIGHT, DUP_LIFT, DUP_THROW, DUP_BENT, DUP_UNDER, DUP_LEG_UP -> true; case DUP_TOGETHER -> far > 1.2; default -> far < .05; }; }

    private static void guest(Canvas c, AbstractClientPlayer who, Vec3 from, Vec3 to, double lift, int seed, float t) {
        int ticks = seed >> 12 & 255;
        ArmPose pose = ArmPose.values()[Math.clamp(seed & 0xFFF, 0, ArmPose.values().length - 1)];
        double far = to.subtract(from).horizontalDistance(), there = runs(pose) ? ticks : Math.min(ticks, Math.max(4, STRIKE - 3)), k = runs(pose) ? unit(t / there) : ease(t / there);
        Vec3 at = from.lerp(to, k).add(0, lift * 4 * k * (1 - k), 0), way = flat(to.subtract(from));
        feet(c, grounded(c, to), way, (t + 1) / 3, OUT, 1 - smooth(there, there + 5, t));
        if (who == null || t > ticks + 5 || !c.solid()) return;
        double turn = faces(pose, far) ? who.getYRot() + (pose == ArmPose.DUP_LEG_UP ? 180 : 0) : yaw(way), run = k < 1 && lift == 0 ? unit(far / there / .3) : 0;
        Consumer<PlayerModel<?>> posing = does(who, pose, t, t * 1.15, pose == ArmPose.DUP_LEG_UP ? 0 : run);
        if (t < ticks) filled(c, who, at, turn, posing, (t + .6) / 4, OUT); else shuts(c, who, at, turn, posing, (t - ticks) / 5, HOME);
    }

    // ---- Blows

    private static void blow(Canvas c, Vec3 at, Vec3 way, double size, int seed, float t) {
        int n = (seed & 15) + 1, all = Math.max(n, (seed >> 4 & 15) + 1), kind = seed >> 8;
        Ink ink = kind == 1 ? HOME : kind == 2 ? JOIN : OUT;
        if (kind == 3) { struck(c, at, UP3, size, t, OUT, shares(0, n, all), LYING, 6, seed); return; }
        // Three or more: it opens round the foe's waist like a ruff, a share of it toward each of them.
        if (n >= 3 || kind == 1) {
            Vec3 side = flat(way);
            Fold round = new Fold(RUFF.cup(), RUFF.hub(), RUFF.pleats(), Math.atan2(side.z, side.x));
            struck(c, at.add(0, -.15, 0), UP3, size * 1.35, t, ink, shares(0, n, all), round, 8 + n * 2, seed);
        } else struck(c, at, way.scale(-1).add(0, .1, 0), size * .85, t, ink, shares(0, n, all), kind == 2 ? new Fold(.02, .12, 18, 0) : BLOW, 8, seed);
    }
    private static final Vec3 UP3 = new Vec3(0, 1, 0);

    private static void hearts(Canvas c, Vec3 from, Vec3 to, int seed, double size, float t) {
        int n = Math.min(8, seed & 15);
        boolean lost = (seed & 16) != 0;
        if (!c.solid()) return;
        for (int i = 0; i < n; i++) {
            double e = t - i * 1.6;
            if (e < 0 || e > 18) continue;
            double k = lost ? out(e / 10) : ease(e / 13), s = .03 * size * unit(e / 2) * unit((18 - e) / 4);
            Vec3 side = right(flat(to.subtract(from).add(.01, 0, 0))).scale((i % 2 == 0 ? 1 : -1) * (.15 + .12 * i));
            heart(c, from.lerp(to, k).add(side.scale(Math.sin(k * Math.PI) + (lost ? k : 0))).add(0, (lost ? .1 : .55) * Math.sin(k * Math.PI), 0), s, lost ? 1 - k : 1);
        }
    }

    /** A hurt passed on along the ground from one to the next: 0 a hurt, 1 even shares of what is left, 2 round a ring of twelve. */
    private static void share(Canvas c, Entity bound, Vec3 from, Vec3 to, int seed, float t) {
        if (seed == 2) {
            // Both ways round the ring at once, and they meet at the back.
            Vec3 mid = from.lerp(to, .5), way = flat(from.subtract(mid));
            double r = from.distanceTo(to) * .5 + .45, head = unit(t / 9), tail = smooth(5, 16, t);
            Vec3 low = grounded(c, mid.add(0, -1.1, 0));
            for (int s = -1; s <= 1; s += 2) for (int i = 0; i < 12; i++) {
                double u0 = i / 12.0, u1 = (i + 1) / 12.0;
                if (u0 < head && u1 > tail) strip(c, low.add(turned(way, s * Math.PI * u0).scale(r)), low.add(turned(way, s * Math.PI * u1).scale(r)), unit((head - u0) * 12), unit((tail - u0) * 12), HOME, .15);
            }
            return;
        }
        if (!ours(bound)) return;
        Ink ink = seed == 1 ? JOIN : HOME;
        strip(c, grounded(c, from.add(0, -1, 0)), grounded(c, to.add(0, -1, 0)), t / 7, (t - 6) / 8, ink, .15);
        if (bound instanceof AbstractClientPlayer player) rim(c, player, ink, .8 * shows(t - 6, 10, .5, 8));
    }

    // ---- Core moves

    /** Shoulder to shoulder: footprints a stride ahead of each of them, and what is in front of them pushed up like a rucked page. */
    private static void swath(Canvas c, Entity bound, Vec3 from, Vec3 to, double half, int n, float t) {
        Vec3 way = flat(to.subtract(from)), side = right(way);
        for (int i = 0; i <= n; i++) { double off = (i - n * .5) * LINK * .8; trail(c, from.add(side.scale(off)), to.add(side.scale(off)), t / 7, (t - 4) / 12, OUT, .8); }
        double far = bound == null ? 7 * unit(t / 11) : Math.clamp(bound.getPosition(c.partial).subtract(from).dot(way), 0, 9), up = out(t / 4) * (1 - smooth(10, 17, t));
        if (up <= .01) return;
        Vec3 at = from.add(way.scale(far + 1));
        int m = 10;
        for (int i = 0; i < m; i++) {
            double u0 = i / (double) m * 2 - 1, u1 = (i + 1) / (double) m * 2 - 1, wave = .34 * up;
            Vec3 p = at.add(side.scale(u0 * half)).add(way.scale(-.5 * u0 * u0 + (i % 2) * .16)), q = at.add(side.scale(u1 * half)).add(way.scale(-.5 * u1 * u1 + ((i + 1) % 2) * .16));
            Vec3 top = way.scale(.22 * up).add(0, wave, 0);
            facet(c, p.add(0, .03, 0), q.add(0, .03, 0), q.add(top), p.add(top), OUT, i % 2 == 0 ? .08 : .6, 1.2);
            if (c.solid()) quad(c, p.add(top), q.add(top), q.add(top).add(0, .05, 0), p.add(top).add(0, .05, 0), i % 2 == 0 ? CREAM : CREAM_D, 1, 1, 1, 1);
        }
    }

    private static void change(Canvas c, AbstractClientPlayer who, Vec3 from, Vec3 to, int id, float t) {
        double a = shows(t, 11, .5, 9);
        rim(c, who, JOIN, a);
        if (who != null && c.solid() && c.level.getEntity(id) instanceof LivingEntity body && a > .02)
            DupCrowd.rim(c, who, body.getPosition(c.partial), body.yBodyRot, does(who, ClientArmPoseState.get(id), ClientArmPoseState.ageTicks(id), 0, 0), JOIN, a);
        for (Vec3 at : new Vec3[]{from, to}) feet(c, grounded(c, at), flat(to.subtract(from)), 1, JOIN, a);
    }

    private static final double SPIN = .6;
    /** Scatter: out as fast as anyone can run, hand in hand and facing out; a beat; and shut round the circle onto one sheet. */
    private static void ring(Canvas c, AbstractClientPlayer who, Vec3 at, Vec3 way, double wide, boolean soft, float t) {
        Ink ink = soft ? JOIN : OUT;
        double r = DupGeometry.ring(t, wide), shut = smooth(RING_STANDS, RING_ENDS, t);
        int most = Math.clamp((int) Math.round(TAU * wide / 1.62), 10, 34), n = Math.max(3, (int) Math.round(most * Math.min(1, .35 + r / wide)));
        for (int i = 0; i < most; i++) { Vec3 out = turned(way, TAU * i / most + SPIN); feet(c, grounded(c, at.add(out.scale(wide))), out, (t + 1.5) / 4, ink, 1 - smooth(RING_OPENS, RING_OPENS + 5, t)); }
        if (c.glow() && t < 6) c.glow(at.add(0, 1, 0), 1.8F, ink.c(), .5F * (1 - t / 6));
        if (t < 5) bits(c, at.add(0, 1, 0), UP3, t, 14, ink, 3, .2);
        if (who == null || !c.solid()) return;
        double run = t < RING_OPENS ? .7 : .7 * (1 - unit((t - RING_OPENS) / 3));
        if (shut > .97) return;
        int here = shut > 0 ? Math.max(1, (int) Math.ceil(most * (1 - shut))) : n;
        double span = shut > 0 ? TAU * here / most : TAU;
        for (int i = 0; i < here; i++) {
            Vec3 out = turned(way, SPIN + span * i / here);
            Vec3 stand = grounded(c, at.add(out.scale(r)));
            stand(c, who, stand, yaw(out), linked(spread(2 * r * Math.sin(Math.PI / Math.max(3, shut > 0 ? most : n))), t * 1.3F + i * 1.7F, (float) run, (float) (14 * run)))
                    .whole(.05).edge(1).halo(ink.c(), ink.d(), 1).wide(here == 1 ? unit((.97 - shut) * 14) : 1);
        }
    }

    /** They lie on the air hand in hand, their feet to the middle: a net made of them. */
    private static void net(Canvas c, AbstractClientPlayer who, Vec3 at, float t) {
        double open = out(t / 7), shut = smooth(NET_LASTS, NET_LASTS + 9, t);
        Vec3 down = grounded(c, at);
        for (int i = 0; i < 12; i++) { Vec3 out = turned(new Vec3(0, 0, 1), TAU * i / 12); feet(c, down.add(out.scale(NET)), out, (t + 1) / 4, OUT, 1 - smooth(9, 16, t)); }
        if (who == null || !c.solid() || shut >= 1) return;
        double dip = -.12 * Math.exp(-t * .12) * Math.sin(t * .7);
        for (int row = 0; row < 2; row++) {
            int n = row == 0 ? 6 : 13;
            for (int i = 0; i < n; i++) {
                Vec3 out = turned(new Vec3(0, 0, 1), TAU * (i + .5 * row) / n);
                double r = (row == 0 ? .12 : 1.62) * open, far = open * (1 - shut);
                stand(c, who, at.add(out.scale(r * (1 - .7 * shut))).add(0, dip * (2 - row) + .02 * (i % 2) + .03 * row, 0), yaw(out), linked(row == 0 ? .5F : 1.35F, 0, 0, 0))
                        .whole(.06).wide(Math.max(0, far)).edge(1).halo(OUT.c(), OUT.d(), .7).tipped(Math.PI / 2, 0);
            }
        }
    }

    private static void row(Canvas c, AbstractClientPlayer who, Vec3 from, Vec3 way, float t) {
        Vec3 side = right(way);
        double far = DupGeometry.row(t), shut = smooth(ROW_RUNS - 1, ROW_RUNS + 7, t), wide = LINK * (ROW_COUNT - 1) * .5 * out((t + 1) / 6) * (1 - shut);
        for (int i = 0; i < ROW_COUNT; i++) { Vec3 off = side.scale((i - (ROW_COUNT - 1) * .5) * LINK); trail(c, from.add(off), from.add(off).add(way.scale(ROW_FAR)), t / 9, (t - 4) / 16, OUT, .8); }
        if (who == null || !c.solid() || t > ROW_RUNS + 9) return;
        float run = (float) (1 - unit((t - ROW_RUNS) / 3));
        for (int i = 0; i < ROW_COUNT; i++) {
            double u = i - (ROW_COUNT - 1) * .5;
            if (wide < .25 && i != ROW_COUNT / 2) continue;
            Vec3 at = grounded(c, from.add(way.scale(far + (i % 2 == 0 ? .1 : -.1))).add(side.scale(u / ((ROW_COUNT - 1) * .5) * wide)));
            stand(c, who, at, yaw(way) + (i % 2 == 0 ? 9 : -9), linked(.62F, t * 1.25F + i, run * .95F, 18 * run)).whole(.05).edge(1).halo(OUT.c(), OUT.d(), 1).wide(shut > .8 ? unit((1 - shut) * 5) : 1);
        }
    }

    // ---- Everyone

    private static void house(Canvas c, Entity bound, Vec3 at, float t) {
        Vec3 now = held(c, bound, at);
        for (int i = 0; i < CROWD - 1; i++) { Vec3 off = DupGeometry.house(i, 0); feet(c, grounded(c, now.add(off)), flat(off), (t - i * .5) / 4, OUT, 1 - smooth(16, 26, t)); }
        struck(c, now.add(0, .12, 0), UP3, 2.4, t * .8, OUT, shares(0, 1, 1), new Fold(.12, .3, 30, 0), 20, 5);
        if (c.glow()) c.glow(now.add(0, 1, 0), 2.4F, CITRON, (float) (.4 * shows(t, 10, 1, 8)));
    }

    /** Everyone at once, home: too many of them for one doorway. */
    private static void spill(Canvas c, AbstractClientPlayer who, Entity bound, Vec3 at, int n, float t) {
        Vec3 now = held(c, bound, at);
        for (int i = 0; i < Math.min(n, CROWD); i++) {
            Vec3 from = grounded(c, now.add(DupGeometry.house(i, 0)));
            double e = t - (i % 4) * 1.4;
            if (who != null && e >= 0 && e < FOLD) chain(c, who, from, now, out(e / 4), smooth(2.5, FOLD, e), HOME, Row.of(2));
            feet(c, from, flat(now.subtract(from)), 1, HOME, .8 * (1 - smooth(2, 10, e)));
        }
        rim(c, who, HOME, shows(t - 6, 18, 1, 12));
        bits(c, now.add(0, 1, 0), UP3, t - 7, 18, HOME, 11, .15);
    }

    private static void wall(Canvas c, AbstractClientPlayer who, Entity bound, double n, boolean alone, float t) {
        if (bound == null || t > WALL_LASTS + 6) return;
        Vec3 at = bound.getPosition(c.partial), way = Vec3.directionFromRotation(0, bound.getViewYRot(c.partial)), side = right(way);
        double up = out(t / 5) * (1 - smooth(WALL_LASTS, WALL_LASTS + 6, t)), half = n * WALL_WIDE * .5;
        Vec3 mid = at.add(way.scale(.75)).add(alone ? side.scale(WALL_WIDE * .5) : Vec3.ZERO);
        // The page's edge along the ground in front of them: past here, no.
        strip(c, grounded(c, mid.subtract(side.scale(half * up + .3))), grounded(c, mid.add(side.scale(half * up + .3))), 1, 0, OUT, .13);
        if (alone && who != null && c.solid()) {
            Vec3 stand = grounded(c, at.add(side.scale(WALL_WIDE)));
            if (t < WALL_LASTS) filled(c, who, stand, bound.getViewYRot(c.partial), does(who, ArmPose.DUP_WALL, t, 0, 0), t / 7, OUT);
            else shuts(c, who, stand, bound.getViewYRot(c.partial), does(who, ArmPose.DUP_WALL, 20, 0, 0), (t - WALL_LASTS) / 6, HOME);
        }
    }

    /** In step: footprints going out from them all round, every one on the same beat. */
    private static void now(Canvas c, Entity bound, Vec3 from, double wide, float t) {
        Vec3 at = held(c, bound, from);
        for (int beat = 0; beat < 3; beat++) {
            double e = t - beat * 8, r = 1.2 + (wide - 1.2) * beat / 2.0;
            int n = 10 + beat * 8;
            if (e > 0 && e < 18) for (int i = 0; i < n; i++) { Vec3 out = turned(new Vec3(0, 0, 1), TAU * i / n + beat * .2); feet(c, grounded(c, at.add(out.scale(r))), out, e / 3, beat == 1 ? JOIN : OUT, 1 - smooth(8, 17, e)); }
        }
        struck(c, at.add(0, .1, 0), UP3, 1.5, t, JOIN, shares(0, 1, 1), LYING, 6, 2);
    }

    private static void corded(Canvas c, Entity bound, int id, double size, float t) {
        if (bound == null) return;
        double gone = smooth(TAKES, TAKES + 8, t);
        Vec3 at = bound.getPosition(c.partial);
        if (id < 0) { wound(c, at.add(0, .5, 0), bound.getBbWidth() * .5 + .12, bound.getBbHeight() * .4, 3, out(t / 10) * (1 - gone), HOME); return; }
        Entity other = c.level.getEntity(id);
        if (other == null) return;
        Vec3 there = other.getPosition(c.partial);
        double k = out(t / 8) * (1 - gone);
        if (!ours(bound)) return;
        cord(c, at.add(0, .95, 0), there.add(0, .95, 0), k, OUT);
        wound(c, there.add(0, .86, 0), .34, .16, 2, k, OUT);
    }

    // ---- The great ones

    /** Chain Reaction: seven of them in a line off one hand, coming round like a gate off its hinges, the last of them flying. */
    private static void gate(Canvas c, AbstractClientPlayer who, Vec3 at, Vec3 way, float t) {
        double reach = chainReach(), turned = DupGeometry.chain(t), on = Mth.clamp((t - CHAIN_LINE) / CHAIN_SPINS, 0, 1);
        if (!c.solid()) for (int i = 0; i < 44; i++) { double q = TAU * i / 44; Vec3 out = turned(way, q); feet(c, grounded(c, at.add(out.scale(reach))), right(out), (t - 2 - i * .25) / 4, OUT, .9 * (1 - smooth(CHAIN_LINE + 8, CHAIN_LINE + 22, t))); }
        // Where they have just been: the ground they swept, folded up behind them and falling flat again.
        if (t > CHAIN_LINE + 3 && t < CHAIN_GOES + 10) {
            double a0 = Math.atan2(way.z, way.x) + turned - .06, back = Math.min(turned, 1.5 * on + .2) * (1 - smooth(CHAIN_GOES, CHAIN_GOES + 9, t)) / TAU;
            Vec3 low = at.add(0, .06, 0);
            for (int lane = 0; lane < 3; lane++) {
                double r0 = reach * (.42 + .2 * lane), r1 = r0 + reach * .17;
                int m = Math.max(2, (int) (back * 60));
                for (int i = 0; i < m; i++) {
                    double q0 = a0 - back * TAU * i / m, q1 = a0 - back * TAU * (i + 1) / m, h = .5 * on * (1 - i / (double) m), h0 = i % 2 == 0 ? h : .02, h1 = i % 2 == 0 ? .02 : h;
                    facet(c, on(low, q0, r0, h0), on(low, q0, r1, h0), on(low, q1, r1, h1), on(low, q1, r0, h1), OUT, i % 2 == 0 ? .1 : .6, 1);
                }
            }
        }
        if (who == null || !c.solid()) return;
        for (int i = 0; i < CHAIN; i++) {
            double born = 1 + i * 2, outer = (i + 1) / (double) CHAIN, fast = ease(on * 1.5);
            if (t < born) break;
            if (t < CHAIN_GOES) {
                Vec3 here = chained(at, way, i, t), prev = i == 0 ? at : chained(at, way, i - 1, t), arm = flat(here.subtract(prev));
                if (t < born + 4) chain(c, who, prev, here, out((t - born) / 2.5), smooth(born + 1.5, born + 4, t), OUT, Row.of(1));
                double fly = smooth(.35, .95, fast * (.3 + .7 * outer));
                float run = (float) (fast * (1 - fly));
                filled(c, who, here, yaw(right(arm)), m -> {
                    linked((float) (1.05 + .1 * fast), t * (.7F + (float) fast) + 1.7F, run, (float) (12 * fast)).accept(m);
                    if (fly > 0) { m.rightLeg.xRot += (float) (.5 * fly + .18 * Math.sin(t * .9) * fly); m.leftLeg.xRot += (float) (.75 * fly - .18 * Math.sin(t * .9) * fly); }
                }, (t - born - 1.5) / 4, OUT).tipped(.12 * fast, (.2 * fast + .85 * fly));
            } else {
                // Let go: straight on, whichever way they were going.
                double e = t - CHAIN_GOES;
                Vec3 out = turned(way, DupGeometry.chain(CHAIN_GOES)), go = right(out);
                Vec3 here = at.add(out.scale(LINK * (i + 1))).add(go.scale(e * .8 * (i + 2) / CHAIN)).add(0, Math.max(0, i < 3 ? 0 : (i - 2) * .22 + .12 * e - .02 * e * e), 0);
                shuts(c, who, here, yaw(go), linked(1.3F, t * 1.2F + i, .8F, 24), (e - 3) / 11, HOME);
            }
        }
    }
    private static Vec3 on(Vec3 at, double angle, double r, double up) { return at.add(Math.cos(angle) * r, up, Math.sin(angle) * r); }

    /** Doubling: one, two, four, and at sixty-four they run. Each new one opens off the shoulder of the one it came from. */
    private static void tide(Canvas c, AbstractClientPlayer who, Vec3 from, Vec3 way, float t) {
        int n = DupGeometry.tide(t);
        Vec3 side = right(way), low = who == null ? from : new Vec3(from.x, who.getPosition(c.partial).y, from.z);
        double pace = front(t + .5) - front(t - .5), run = smooth(.15, .6, pace), stride = front(t) * 2.1;
        for (int i = 0; i < Math.min(16, n); i++) if (t < HALVES_FROM) { Vec3 at = walks(low, way, i, t).add(way.scale(1.5 + 1.2 * run)).subtract(side.scale(SHOULDER * .5)); feet(c, grounded(c, at), way, 1, OUT, .75 * smooth(2, 8, t) * (.55 + .45 * Math.sin(stride + i))); }
        if (who == null || !c.solid()) return;
        boolean growing = t < RUNS_FROM, going = t >= HALVES_FROM;
        double beat = growing ? t % EACH : going ? (t - HALVES_FROM) % EACH : 99;
        for (int i = 0; i < 64; i++) {
            boolean here = i < n, left = going && !here && i < n * 2 && beat < 5;
            if (!here && !left) continue;
            Vec3 at = tidal(c, low, way, side, i, t);
            if (at == null) continue;
            Consumer<PlayerModel<?>> posing = does(who, null, 0, stride + (i % 5) * .5, .4 + .6 * run);
            double tip = .05 + .17 * run;
            if (left) { shuts(c, who, at, yaw(way), posing, beat / 5, HOME); continue; }
            boolean born = growing && i >= n / 2 && n > 2 || t < EACH && i > 0;
            filled(c, who, at, yaw(way), posing, born ? (beat + .5) / 5 : 1, OUT).tipped(tip, 0);
        }
    }
    /** Where one of them is, one place along so that the bearer is in the middle of the front; null for the bearer's own place. */
    private static Vec3 tidal(Canvas c, Vec3 low, Vec3 way, Vec3 side, int i, float t) {
        int n = DupGeometry.tide(t), wide = Math.min(ABREAST, n);
        if (i == wide / 2) return null;
        return grounded(c, walks(low, way, i, t).subtract(i < ABREAST ? side.scale(SHOULDER * .5) : Vec3.ZERO));
    }

    /** Pile On: in from every side, one on top of another; it heaves; and then the whole heap is flat. */
    private static void pile(Canvas c, AbstractClientPlayer who, Vec3 at, double size, float t) {
        for (int i = 0; i < PILERS; i++) { Vec3 out = turned(new Vec3(0, 0, 1), i * 2.39996); feet(c, grounded(c, at.add(out.scale(3.3))), out.scale(-1), (t - jumps(i) + 9) / 4, OUT, 1 - smooth(jumps(i), jumps(i) + 5, t)); }
        double flat = smooth(PILE_FLAT - 2, PILE_FLAT + 2, t), heave = .38 * shows(t - PILE_HEAVES + 1, 11, 3, 6) + .04 * Math.sin(t * .8) * smooth(jumps(PILERS - 1), PILE_HEAVES - 4, t);
        if (t >= PILE_FLAT) struck(c, at.add(0, .12, 0), UP3, 2.8, t - PILE_FLAT, OUT, shares(0, PILERS, PILERS), new Fold(.12, .16, 36, 0), 26, 9);
        if (who == null || !c.solid()) return;
        for (int i = 0; i < PILERS; i++) {
            double e = t - jumps(i), k = unit(e / PILE_JUMP);
            if (e < -6) continue;
            Vec3 out = turned(new Vec3(0, 0, 1), i * 2.39996), start = grounded(c, at.add(out.scale(3.3)));
            // Lying across it, feet out, each a different way.
            Vec3 lies = turned(new Vec3(0, 0, 1), i * 2.39996 + (i % 3 - 1) * .5), heap = heaped(i, size), on = at.add(heap.x, heap.y * (1 - .96 * flat) + .012 * i * flat + heave * (1 + .5 * heap.y) * (1 - flat), heap.z).add(lies.scale(.85));
            Vec3 here = start.lerp(on, ease(k)).add(0, 1.7 * 4 * k * (1 - k), 0);
            double shut = (t - PILE_FLAT - 9 - (i % 4)) / 9;
            Consumer<PlayerModel<?>> posing = k < 1 ? does(who, ArmPose.DUP_PILE, mixN(DuplicationMotion.COILED, DuplicationMotion.LANDED, k), 0, 0)
                    : linked(1.2F, t * .45F + i, (float) (.35 * (1 - flat)), 0);
            float yaw = yaw(out.scale(-1).lerp(lies.scale(-1), k));
            if (shut >= 1) continue;
            if (shut > 0) { stand(c, who, here, yaw, posing).whole(.05).wide(1 - ease(shut)).edge(1).halo(CORAL, CORAL_D, 1).tipped(1.5, 0); continue; }
            filled(c, who, here, yaw, posing, e < 0 ? (e + 6) / 5 : 1, OUT).tipped(1.5 * smooth(.35, 1, k), 0).whole(e < 0 ? Math.max(.05, snap((e + 6) / 5)) : Math.max(.05, 1 - flat)).edge(e < 0 ? 1 - unit((e + 6) / 5) : flat);
        }
    }

    /** Arm in Arm: twelve of them round a circle, facing out, arms linked. */
    private static void arms(Canvas c, AbstractClientPlayer who, Vec3 at, Vec3 way, double wide, float t) {
        double open = out((t - 1) / ARMS_CLOSE), shut = smooth(ARMS_LASTS, ARMS_LASTS + 9, t);
        for (int i = 0; i < ARMS; i++) { Vec3 out = turned(way, TAU * i / ARMS + .26); feet(c, grounded(c, at.add(out.scale(wide))), out, (t - i * .3) / 4, OUT, 1 - smooth(ARMS_CLOSE + 4, ARMS_CLOSE + 14, t)); }
        if (who == null || !c.solid() || shut >= 1) return;
        double r = wide * Math.max(.12, open) * (1 - .85 * shut);
        for (int i = 0; i < ARMS; i++) {
            if (r < 1.2 && i % 2 == 1) continue;
            Vec3 out = turned(way, TAU * i / ARMS + .26);
            double push = 0;
            // A blow on any of them goes round them all: each gives a little, the ones beside it a little later.
            for (Active hit : SetPieceClient.running(com.jayptucker.heroesevolved.styles.Piece.DUP_SHARE)) if (hit.seed() == 2 && hit.origin().distanceToSqr(at) < 64) {
                double off = Math.acos(Math.clamp(flat(hit.origin().subtract(at)).dot(out), -1, 1)) / (TAU / ARMS);
                push = Math.max(push, shows(hit.age(c.partial) - off * 1.1, 9, .7, 7) * (off < .6 ? 1 : .35));
            }
            Vec3 stand = grounded(c, at.add(out.scale(r - .2 * push)));
            float gap = spread(2 * r * Math.sin(Math.PI / ARMS));
            double fill = (t - ARMS_CLOSE + 2 - i * .25) / 5;
            var one = stand(c, who, stand, yaw(out), linked(gap, t * 1.2F + i, (float) (.6 * (1 - unit((t - 9) / 4))), (float) (6 - 14 * push)));
            if (shut > 0) one.whole(.05).edge(1).halo(CORAL, CORAL_D, 1); else if (fill < 1) one.whole(Math.max(.05, snap(fill))).edge(1 - unit(fill)).halo(CITRON, CITRON_D, 1 - unit(fill));
            else if (push > .03) one.halo(CORAL, CORAL_D, push);
        }
    }

    /** Plus One: another of a friend, at their side and in step with them, for as long as it lasts. */
    private static void plus(Canvas c, AbstractClientPlayer who, Entity bound, float t) {
        if (!(bound instanceof LivingEntity friend)) return;
        float yaw = Mth.rotLerp(c.partial, friend.yBodyRotO, friend.yBodyRot);
        Vec3 at = friend.getPosition(c.partial), beside = grounded(c, at.add(right(Vec3.directionFromRotation(0, yaw)).scale(1.1)));
        Vec3 way = Vec3.directionFromRotation(0, yaw);
        feet(c, beside, way, (t + 1) / 4, OUT, 1 - smooth(12, 20, t));
        if (who == null) {
            // Not somebody we can draw another of: the footprints beside them are there the whole time instead.
            feet(c, beside, way, 1, OUT, .8 * smooth(12, 20, t) * (1 - smooth(PLUS_LASTS - 8, PLUS_LASTS, t)));
            return;
        }
        if (!c.solid()) return;
        if (t < 8) chain(c, who, at, beside, out(t / 4), smooth(3, 8, t), OUT, Row.of(1));
        if (t < PLUS_LASTS) filled(c, who, beside, yaw, like(who, c.partial), (t - 4) / 5, OUT);
        else { chain(c, who, beside, at, out((t - PLUS_LASTS) / 3), smooth(PLUS_LASTS + 2, PLUS_LASTS + 8, t), HOME, Row.of(1)); rim(c, who, HOME, shows(t - PLUS_LASTS - 4, 6, .5, 5)); }
    }

    /**
     * How it wakes: both ways at once. The other one of them is the one they are, in a mirror; they look at each other;
     * and one steps into the other. Their own body goes the one way ({@link DuplicationMotion#aside}), and this draws the other.
     */
    private static void wake(Canvas c, AbstractClientPlayer who, Vec3 at, Vec3 way, boolean foe, float t) {
        double off = DuplicationMotion.aside(DuplicationMotion.AWAKENED + t);
        Vec3 side = right(way), there = grounded(c, at.subtract(side.scale(off)));
        for (int s = -1; s <= 1; s += 2) feet(c, grounded(c, at.add(side.scale(s * DuplicationWakes.SIDE))), way, 1, OUT, 1 - smooth(DuplicationMotion.APART, DuplicationMotion.APART + 8, t));
        // It comes down between the two of them.
        if (t > 3) struck(c, at.add(0, .1, 0).add(way.scale(foe ? .3 : 0)), UP3, foe ? 1.2 : .8, t - 4, JOIN, shares(0, 1, 1), LYING, foe ? 12 : 4, 4);
        rim(c, who, JOIN, shows(t - DuplicationMotion.JOINS, 14, 1, 10));
        if (who == null || !c.solid() || t > DuplicationMotion.JOINS + 1) return;
        // (Their own shadow stays where they really are, in the middle, so it is left out and this one goes with them.)
        if (off > .05) DupCrowd.shade(c, grounded(c, at.add(side.scale(off))).add(way.scale(-.5)), way, .5, .5);
        filled(c, who, there, yaw(way), DuplicationPoses.doing(who, ArmPose.DUP_AWAKEN, DuplicationMotion.AWAKENED + t, 0, 0, true), (t + 1.5) / 5, OUT)
                .edge(t < 6 ? 1 - unit(t / 5) : 0).whole(t > DuplicationMotion.JOINS - 3 ? Math.max(.05, (DuplicationMotion.JOINS + 1 - t) / 4) : Math.max(.05, snap((t + 1.5) / 5)));
    }
}
