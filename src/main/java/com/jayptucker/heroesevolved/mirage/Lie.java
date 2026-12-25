package com.jayptucker.heroesevolved.mirage;

import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.mirage.MirageGeometry.Shape;
import com.jayptucker.heroesevolved.network.LiePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.jayptucker.heroesevolved.mirage.MirageGeometry.*;

/**
 * One thing that isn't there. Told, it slides out of the haze, and the longer foes look at it the surer they are: {@link
 * #belief}, 0 to 3. It ends one of four ways: it comes true for one blow ({@link #clap}), somebody lays a hand on it and
 * finds out ({@link #found}), its owner takes it back, or nobody ever touches it. What it is made of, how it moves and
 * what it does when it is true are its {@link Shape}'s ({@link Truths}).
 *
 * <p>There is no creature behind it: nothing to push, target, save or count. Every client is told what to draw, and only
 * its owner's side that it's a lie ({@link Lies#wire}).
 */
public final class Lie extends Casts.Cast {
    private static int ids;

    public final int id = ++ids;
    public final Shape shape;
    final int seed;
    public Vec3 at;
    public float yaw;
    /** How sure they are of it, in steps. */
    public double belief;
    /** The tick its shadow landed, or -1; and until when it stays true. */
    int trueAt = -1, holds;
    int life;
    int state;
    /** Whoever wears it, and whoever it is told about (Turncoat's victim; the foe a wolf springs at). */
    LivingEntity on, to;
    /** Which way it was looked at, or where it is going. */
    Vec3 way = Vec3.ZERO;
    /** Its blocks, for a picture made of them. */
    Picture picture;
    /** Whoever notices it now; whoever has taken part in telling it, or been told it's so; who has taken a hand to it (Big Bad Wolf). */
    final Set<LivingEntity> watchers = new HashSet<>(), told = new HashSet<>();
    int hands, blows;
    /** Its owner has had their first blow from behind it (Out of Nowhere). */
    boolean shot;
    /** Everybody knows it: simply true, until the fight is over. */
    boolean known;
    /** Part of a scene: no hand and no shot finds it out until the scene lets go of it. */
    boolean staged;
    Shimmers.Away shimmer;
    final Set<ServerPlayer> seen = new HashSet<>();
    private boolean ended;
    private double said = -1;
    private Vec3 saidAt = Vec3.ZERO;
    private float saidYaw;
    /** Moves it each tick, if it moves. */
    Runnable mover;
    /** What else happens as it ends. */
    Runnable after;

    Lie(ServerPlayer p, Shape shape, Vec3 at, float yaw) {
        super(p, NewPowers.MIRAGE);
        this.shape = shape; this.at = at; this.yaw = yaw; seed = p.getRandom().nextInt(4096);
        life = shape.kind == Kind.FRONT ? FRONT_LASTS : LASTS;
    }

    // ---- What it is

    public boolean ended() { return ended; }
    public boolean isTrue() { return trueAt >= 0; }
    boolean is(int flag) { return MirageGeometry.is(state, flag); }
    boolean owner(LivingEntity t) { return t == p || Allies.allied(p, t); }
    boolean told(LivingEntity t) { return told.contains(t); }
    /** How hard it comes true, in whole steps: at least one, once anybody believes it at all. */
    public int steps() { return Math.clamp((int) (belief + 1e-6), 0, STEPS); }
    double high() {
        return switch (shape) {
            case GIANT -> tall(state) * shown(belief);
            case WOLF -> is(BIG) ? 2.1 : 1.1;
            case WALL -> picture == null ? WALL_HIGH : picture.high;
            case HOUSE, HILL -> 3;
            default -> Math.max(.5, shape.high);
        };
    }
    /** Where an eye looks for it. */
    Vec3 heart() {
        if (on != null) return Casts.centre(on);
        if (shape == Shape.WINGS) return swoop(at, yaw, age);
        if (shape == Shape.GIANT) return at.add(0, Math.min(1.4, high() * .5), 0);
        if (shape == Shape.HAND) return at.add(0, hangs(belief, age) + .4, 0);
        return at.add(0, shape == Shape.PIT || shape == Shape.GROUND || shape == Shape.LAVA ? .1 : high() * .5, 0);
    }
    /** How far off it is noticed. */
    double reach() { return switch (shape) { case GIANT, HAND, TOWN -> 34; case HISS, RUDE -> 14; case OASIS -> 32; default -> NOTICE; }; }
    /** Light enough to see it by: a lie is only light. */
    boolean lit(Vec3 where) { BlockPos pos = BlockPos.containing(where); return !level.isLoaded(pos) || level.getMaxLocalRawBrightness(pos) > 1; }

    /** What has to be touched to find out: nothing, for a sound or something worn. */
    List<AABB> body() {
        if (shape.heard() || shape.worn() || shape.great()) return List.of();
        if (picture != null) return picture.touch(at);
        List<AABB> out = new ArrayList<>();
        double k = is(BIG) ? 1.9 : 1;
        switch (shape) {
            case WINGS -> { Vec3 h = heart(); out.add(new AABB(h, h).inflate(1.2, .5, 1.2)); }
            case HAND -> out.add(AABB.ofSize(at.add(0, hangs(belief, age) + .5, 0), 3.2, 1, 3.2));
            case CATTLE -> { for (int i = 0; i < HERD; i++) out.add(AABB.ofSize(at.add(herd(i, yaw)).add(0, .7, 0), .9, 1.4, .9)); }
            case GIANT -> {
                double s = tall(state) / 40;
                Vec3 ahead = Vec3.directionFromRotation(0, yaw), right = new Vec3(-ahead.z, 0, ahead.x);
                for (int side : new int[]{1, -1}) out.add(AABB.ofSize(at.add(right.scale(side * 4 * s)).add(0, 1.2, 0), 6 * s, 2.4, 6 * s));
            }
            default -> { for (int i = 0; i < (is(PACK) ? 3 : 1); i++) out.add(AABB.ofSize(at.add(packed(i, yaw)).add(0, shape.high * k * .5, 0), shape.wide * k, shape.high * k, shape.wide * k)); }
        }
        return out;
    }
    /** How far a point is from any of it. */
    double distance(Vec3 to) {
        double least = to.distanceTo(new Vec3(at.x, Math.clamp(to.y, at.y, at.y + high()), at.z));
        for (AABB box : body()) least = Math.min(least, Math.sqrt(box.distanceToSqr(to)));
        return least;
    }

    // ---- Being believed

    @Override protected boolean loose() { return true; }
    
    @Override protected boolean tick() {
        if (ended) return false;
        if (on != null && (!on.isAlive() || on.isRemoved() || on.level() != level)) { end(LiePayload.FADED); return false; }
        if (age % 5 == 1) watch();
        if (mover != null) { mover.run(); if (ended) return false; }
        if (!isTrue()) {
            climb();
            if (touched()) return false;
            if (age >= life) { end(LiePayload.FADED); return false; }
            if (MirageNodes.everybodyKnows(this)) { known = true; clap(); }
        } else if (!standsTrue()) return false;
        if (age % 2 == 0) said();
        return true;
    }

    private void climb() {
        double cap = Math.max(belief, Belief.cap(this)), rate = Belief.rate(this);
        if (Belief.cap(this) < belief) belief = Math.max(Belief.cap(this), belief - .05);
        int before = steps();
        if (rate > 0) belief = Math.min(Math.min(cap, STEPS), belief + rate);
        if (steps() > before) Lies.stepped(this);
    }
    /** Somebody proved it: another step at once, for whatever reason. */
    void surer(double steps) {
        int before = steps();
        belief = Math.min(STEPS, belief + steps);
        if (steps() > before) Lies.stepped(this);
        said = -1;
    }

    /** Who can see it from where they stand. */
    void watch() {
        double reach = reach();
        Set<LivingEntity> now = new HashSet<>();
        Vec3 middle = shape == Shape.WINGS ? at : heart();
        for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, new AABB(middle, middle).inflate(reach + 2, Math.min(reach + 2, 24), reach + 2)))
            if (Casts.foe(p, t) && Belief.notices(t, this)) now.add(t);
        for (LivingEntity t : now) if (!watchers.contains(t)) MirageNodes.met(this, t);
        // Word Gets Round: one that believes brings in its own kind, whether they can see it or not.
        if (belief >= 1 && MirageService.has(p, "word_gets_round")) for (LivingEntity t : List.copyOf(now)) {
            if (told(t)) continue;
            for (LivingEntity other : level.getEntitiesOfClass(LivingEntity.class, t.getBoundingBox().inflate(8), o -> o.getType() == t.getType() && Casts.foe(p, o))) if (Belief.open(other, this)) now.add(other);
        }
        watchers.clear();
        watchers.addAll(now);
        for (LivingEntity t : watchers) GiveGround.minds(t);
    }

    /** Whether somebody walked into it, or something went through it. */
    private boolean touched() {
        if (age < FORMS || staged) return false;
        List<AABB> body = body();
        if (body.isEmpty()) return false;
        for (LivingEntity t : watchersNear()) {
            for (AABB box : body) if (box.intersects(t.getBoundingBox().deflate(.05))) { if (shape == Shape.DOOR) Truths.bumps(this, t); else hand(t); break; }
            if (ended) return true;
        }
        return ended;
    }
    private List<LivingEntity> watchersNear() {
        List<LivingEntity> out = new ArrayList<>();
        Vec3 h = shape == Shape.WINGS ? heart() : at;
        for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, new AABB(h, h).inflate(picture == null ? 6 : picture.wide * .5 + 3, 6, picture == null ? 6 : picture.wide * .5 + 3))) if (Casts.foe(p, t) && !told(t)) out.add(t);
        return out;
    }

    // ---- How it goes

    /** {@code by} lays a hand on it. A Big Bad Wolf takes three to find out. */
    public void hand(LivingEntity by) {
        if (ended || staged || isTrue()) return;
        if (MirageNodes.dared(this, by)) return;
        if (is(BIG) && ++hands < 3) { Lies.shaken(this, by); return; }
        found(by);
    }

    /** Found out: it falls to pieces, and whoever struck it falls through where it was. */
    void found(LivingEntity by) {
        if (ended) return;
        Balance.fooled(p, by, this);
        ended = true;
        Shimmers.SHIMMERS.back(p, shimmer, LOST);
        finish(LiePayload.FOUND);
    }

    /** A shot went through it: a step of belief goes with it. */
    void shaken(LivingEntity by) {
        if (ended || staged || isTrue()) return;
        belief -= 1;
        Lies.shaken(this, by);
        if (belief < 0) { belief = 0; if (by != null) found(by); else end(LiePayload.FOUND); }
    }

    /** It's so. The shadow lands now, and the blow {@link MirageGeometry#SHADOW} ticks later. */
    void clap() {
        if (ended || isTrue()) return;
        trueAt = age;
        to = Truths.prey(this);
        Lies.trued(this);
    }

    /** What it does while it's true; false once that is over. */
    private boolean standsTrue() {
        int since = age - trueAt, shadow = shape.shadow();
        boolean again = holds > 0 || is(STAYS) || known && nearest(24) != null;
        if (since < shadow) return true;
        if (since == shadow || again && (since - shadow) % AGAIN == 0) {
            blows++;
            Truths.blow(this);
            if (blows == 1) { Shimmers.SHIMMERS.back(p, shimmer, 0); shimmer = null; MirageService.cameTrue(this); }
        }
        if (holds > 0) holds--;
        if (is(STAYS) && since > STAYS_TRUE) { end(LiePayload.SPENT); return false; }
        if (again) {
            // Its shadow gathers again before each blow, so there is always the same warning.
            if ((since - shadow) % AGAIN == AGAIN - shadow && since > shadow) { to = Truths.prey(this); Lies.tell(this); }
            return true;
        }
        if (since < shadow + Truths.lingers(this)) return true;
        end(LiePayload.SPENT);
        return false;
    }

    /** Over: {@code how} is one of {@link LiePayload}'s. Its shimmer comes home. */
    void end(int how) {
        if (ended) return;
        ended = true;
        Shimmers.SHIMMERS.back(p, shimmer, how == LiePayload.FOUND ? LOST : 0);
        finish(how);
    }
    private void finish(int how) {
        shimmer = null;
        Lies.gone(this, how);
        if (after != null) { Runnable then = after; after = null; then.run(); }
        stop();
    }
    /** Its cast ended some other way: its owner died, left, or lost the power. */
    @Override protected void end() { end(LiePayload.FADED); }

    // ---- What everyone is told

    /** Whether this viewer is on its owner's side, and so knows. In the heat not even its owner does. */
    boolean knows(ServerPlayer viewer) { return (viewer == p ? !Shimmers.SHIMMERS.surging(p) : Allies.allied(p, viewer)); }

    LiePayload payload(ServerPlayer viewer) {
        boolean ours = knows(viewer);
        int wire = (ours ? LiePayload.OURS : 0) | (viewer == p ? LiePayload.MINE : 0) | (isTrue() ? LiePayload.TRUE : 0);
        int shown = ours ? state : state & SHOWN;
        // A giant is as high as they believe it, so everybody is told how high; of anything else a foe is told nothing.
        float sure = ours || shape == Shape.GIANT ? (float) belief : -1;
        return new LiePayload(id, wire, viewer == p || ours ? p.getId() : -1, shape.ordinal(), seed, at, yaw, age, sure, isTrue() ? age - trueAt : -1, shown,
                on == null ? -1 : on.getId(), to == null ? -1 : to.getId(), way, picture == null ? Picture.NONE : picture.wire());
    }
    /** A step to one side, or a little more sure: only that, while nothing else changed. */
    private void said() {
        boolean moved = at.distanceToSqr(saidAt) > 1e-4 || Math.abs(yaw - saidYaw) > .5, more = Math.abs(belief - said) > .04;
        if (!moved && !more) return;
        said = belief; saidAt = at; saidYaw = yaw;
        for (ServerPlayer v : seen) Lies.send(v, LiePayload.moved(id, at, yaw, knows(v) || shape == Shape.GIANT ? (float) belief : -1));
    }
    void again() { said = -1; }

    /** Straight ahead of it. */
    Vec3 ahead() { return Vec3.directionFromRotation(0, yaw); }
    /** Turns to face a point, a little each tick. */
    void face(Vec3 to, float most) {
        Vec3 d = to.subtract(at);
        if (d.horizontalDistanceSqr() < .01) return;
        yaw = net.minecraft.util.Mth.approachDegrees(yaw, MirageGeometry.yaw(d), most);
    }
    /** The nearest foe to it who might believe it. */
    LivingEntity nearest(double within) {
        LivingEntity best = null; double least = within * within;
        for (LivingEntity t : StyleHits.foes(p, at, within)) if (t.position().distanceToSqr(at) < least && !told(t)) { least = t.position().distanceToSqr(at); best = t; }
        return best;
    }
}
