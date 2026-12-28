package com.jayptucker.heroesevolved.radiation;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import static com.jayptucker.heroesevolved.radiation.RadiationMoves.*;

/**
 * Critical Mass: not what comes off the Core. The Core. Tapped, a piece of it, thrown; held, all of it, and twenty-five seconds; in
 * the air it's dropped and throws them up; running, it's left behind; sneaking, they swallow whatever's about to go off; and after a
 * dodge it's in the hands of whoever swung.
 */
public final class Masses {
    private static final int COST = 30, REACH_IN = 10, FUSE = 30, KEPT = 600;
    private static int made;
    private Masses() {}

    /** What the drawing knows one of them by: an even number, and one more once it's lying there. */
    private static int id() { return made = made % 1000000 + 2; }

    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case TAP -> Casts.start(new ReachIn(p));
            case AIR -> {
                Lump d = new Lump(p, new Vents.Vent(p, COST), p.position().add(0, .3, 0), new Vec3(0, -.9, 0));
                d.dropped = true;
                Casts.start(d);
                pose(p, ArmPose.RAD_DROP, 12);
            }
            case SPRINT -> {
                Lump left = new Lump(p, new Vents.Vent(p, COST), p.position().add(0, .8, 0).subtract(forward(p).scale(.5)), forward(p).scale(-.12).add(0, .08, 0));
                left.fuse = FUSE;
                Casts.start(left);
                pose(p, ArmPose.RAD_LEAVE, 12);
                sound(p, p.position(), SoundEvents.BEACON_POWER_SELECT, .8F, 1.5F);
            }
            case SNEAK -> Casts.start(new Swallow(p));
            case DODGE -> { return theirs(p); }
        }
        return true;
    }
    /** Free: throws one they've caught, or sets off one that's waiting. */
    static boolean again(ServerPlayer p) {
        Caught caught = Casts.running(p, Caught.class);
        if (caught != null) { caught.toss(); return true; }
        for (Lump piece : Casts.all(Lump.class)) if (piece.p == p && piece.waiting && piece.kept) { piece.go(); piece.stop(); return true; }
        return false;
    }

    /** A hand in, and a piece of it out. Held, it's all of it. */
    private static final class ReachIn extends Hands {
        ReachIn(ServerPlayer p) { super(p); pose(p, ArmPose.RAD_REACH_IN, REACH_IN + 10); sound(p, p.position(), SoundEvents.RESPAWN_ANCHOR_CHARGE, .8F, 1.4F); }
        @Override protected boolean tick() {
            if (age == Press.HOLD && held(Move.MASS)) {
                if (RadiationService.bigReady(p)) { RadiationService.beginDetonation(p, level(p), true); return false; }
                say(p, "radiation.heroesevolved.not_yet", RadiationService.bigSeconds(p));
            }
            if (age < REACH_IN) return true;
            Vec3 look = p.getLookAngle();
            Casts.start(new Lump(p, new Vents.Vent(p, COST), RadiationGeometry.hand(p, 1), look.scale(RadiationGeometry.THROW).add(0, .12, 0)));
            sound(p, p.position(), SoundEvents.BLAZE_SHOOT, 1, .6F);
            return false;
        }
    }

    /** A piece of the Core, out in the open. */
    static final class Lump extends Out {
        final Vents.Vent v;
        Vec3 at, going;
        double size = 1, share = 1.5;
        int caught, fuse;
        boolean waiting, kept, dropped, small;
        private long waits;
        private final int id = id();
        Lump(ServerPlayer p, Vents.Vent v, Vec3 at, Vec3 going) { super(p); this.v = v; this.at = at; this.going = going; }
        @Override protected boolean tick() {
            if (waiting) {
                if (age % 10 == 0) draw();
                boolean trodden = age - waits > 8 && foes(p, at, 1.3).stream().anyMatch(t -> t.getBoundingBox().inflate(.5).contains(at.add(0, .1, 0)));
                if (trodden || age - waits >= (kept ? KEPT : fuse)) { go(); return false; }
                return true;
            }
            Vec3 next = at.add(going);
            BlockHitResult wall = level.clip(new ClipContext(at, next, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            boolean landed = wall.getType() == HitResult.Type.BLOCK;
            Vec3 to = landed ? wall.getLocation().add(Vec3.atLowerCornerOf(wall.getDirection().getNormal()).scale(.12)) : next;
            LivingEntity met = small && age < 6 ? null : foes(p, to, 2).stream().filter(t -> t.getBoundingBox().inflate(.35).contains(to) || t.getBoundingBox().inflate(.35).clip(at, to).isPresent()).findFirst().orElse(null);
            Vec3 was = at;
            at = met != null ? met.getBoundingBox().getCenter() : to;
            // Hot Potato: they've got there before it came down.
            if (!small && !dropped && fuse == 0 && !landed && met == null && age > 5 && p.getBoundingBox().inflate(.9).contains(at) && caught < 3 && RadiationHidden.find(p, "hot_potato")) {
                Casts.start(new Caught(p, this));
                return false;
            }
            if (landed || met != null) {
                boolean floor = landed && wall.getDirection() == net.minecraft.core.Direction.UP;
                if (met == null && (fuse > 0 || !small && !dropped && has(p, RadiationSkills.FUSE))) {
                    if (floor || fuse == 0) { waiting = true; kept = fuse == 0; waits = age; going = Vec3.ZERO; draw(); if (kept) say(p, "radiation.heroesevolved.waiting"); return true; }
                    going = new Vec3(0, -.2, 0);
                    return true;
                }
                go();
                return false;
            }
            going = going.scale(.99).add(0, -RadiationGeometry.FALLS, 0);
            if (age % 2 == 1) show(p, Piece.RAD_PIECE, was, at.add(going), .2 * size * (small ? .6 : 1), null, id);
            return age < 120 || at.y > level.getMinBuildHeight();
        }
        private void draw() {
            show(p, Piece.RAD_PIECE, at, at, .2 * size, null, id + 1);
            show(p, Piece.RAD_MARK, at.add(0, .05, 0), at.add(0, 1, 0), RadiationGeometry.PIECE * size, null);
            sound(p, at, SoundEvents.NOTE_BLOCK_HAT.value(), .7F, 1.6F);
        }
        void go() {
            double r = small ? RadiationGeometry.SMALL : RadiationGeometry.PIECE * size;
            blow(v, at, r, share * size, small ? 2 : 4);
            if (dropped) {
                double under = p.getY() - at.y;
                if (under < 14 && p.position().subtract(at).horizontalDistance() < 6) { StyleMotion.push(p, new Vec3(0, 1.35, 0)); StyleMotion.cushion(p, 160); pose(p, ArmPose.RAD_LAUNCH, 12); }
            }
            // Cluster: it breaks up when it lands.
            if (!small && has(p, RadiationSkills.CLUSTER)) for (int i = 0; i < 5; i++) {
                double g = i * Math.PI * 2 / 5 + .4;
                Lump bit = new Lump(p, v, at.add(0, .5, 0), new Vec3(Math.cos(g) * .34, .5, Math.sin(g) * .34));
                bit.small = true; bit.share = .45;
                Casts.start(bit);
            }
        }
    }
    /** Goes off at a point: everyone of theirs round it, and not their friends. */
    static void blow(Vents.Vent v, Vec3 at, double r, double share, int depth) {
        ServerPlayer p = v.p;
        Vents.land(v, Vents.round(p, at.add(0, -.2, 0), r), share, depth, Vents.outward(at, .95, .42));
        show(p, Piece.RAD_BURST, at, at.add(0, 1, 0), r * .85, null);
        Vec3 g = ground(p, at, 2);
        if (g != null) show(p, Piece.RAD_RING, g, g.add(0, 1, 0), r, null);
        sound(p, at, SoundEvents.GENERIC_EXPLODE.value(), r > 3 ? 1.6F : .8F, r > 3 ? .8F : 1.3F);
        if (r > 3) CameraShakePayload.sendAround(p.serverLevel(), at, 20, .8F, 9);
    }

    /** Hot Potato: caught, and bigger. They've three seconds to throw it again. */
    static final class Caught extends Hands {
        final Lump was;
        private final int id = id();
        Caught(ServerPlayer p, Lump was) { super(p); this.was = was; pose(p, ArmPose.RAD_REACH_IN, 60); sound(p, p.position(), SoundEvents.RESPAWN_ANCHOR_CHARGE, 1, 1.4F + .2F * was.caught); say(p, "radiation.heroesevolved.caught"); }
        @Override protected boolean tick() {
            if (age % 2 == 1) show(p, Piece.RAD_PIECE, RadiationGeometry.cupped(p, 1), RadiationGeometry.cupped(p, 1), .2 * was.size * 1.3, null, id);
            if (age < 60) return true;
            blow(was.v, p.position().add(0, .5, 0), RadiationGeometry.PIECE * was.size, was.share * was.size, 4);
            return false;
        }
        void toss() {
            Lump next = new Lump(p, was.v, RadiationGeometry.hand(p, 1), p.getLookAngle().scale(RadiationGeometry.THROW).add(0, .12, 0));
            next.caught = was.caught + 1; next.size = was.size * 1.22;
            stop();
            Casts.start(next);
            pose(p, ArmPose.RAD_THROW, 10);
            sound(p, p.position(), SoundEvents.BLAZE_SHOOT, 1, .6F);
        }
    }

    // ---- Swallow it
    /** Arms open, and whatever goes off goes into them. */
    static final class Swallow extends Hands {
        Swallow(ServerPlayer p) { super(p); pose(p, ArmPose.RAD_SWALLOW, 130); sound(p, p.position(), SoundEvents.BEACON_ACTIVATE, .8F, .6F); }
        @Override protected boolean tick() {
            Vec3 mid = p.position().add(0, 1, 0);
            if (age % 6 == 1) show(p, Piece.RAD_GATHER, mid, mid, 2.4, p);
            for (Entity e : level.getEntities(p, p.getBoundingBox().inflate(8), Entity::isAlive)) {
                if (e instanceof net.minecraft.world.entity.item.PrimedTnt tnt && tnt.getFuse() < 40) { tnt.discard(); took(e.position(), 40); }
                else if (e instanceof net.minecraft.world.entity.monster.Creeper c && (c.isIgnited() || c.getSwellDir() > 0)) { c.setSwellDir(-1); c.discard(); took(e.position().add(0, .8, 0), 30); }
                else if (e instanceof LivingEntity t && age >= 10 && RadiationService.aboutToBlow(t)) { RadiationService.defuse(t, 20, p); took(t.position().add(0, 1, 0), 40); }
            }
            return age < 20 || held(Move.MASS) && age < 120;
        }
        void took(Vec3 from, int core) {
            show(p, Piece.RAD_DRAW, from, p.position().add(0, 1.2, 0), 2, p, 1);
            sound(p, from, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), 1.2F, .7F);
            RadiationService.addMass(p, core);
        }
        @Override protected void end() { ArmPosePayload.clearIf(p, ArmPose.RAD_SWALLOW); }
    }
    /** An explosion's about to happen. True if somebody's had it. */
    static boolean swallowed(ServerLevel level, Vec3 at) {
        for (Swallow s : Casts.all(Swallow.class)) if (s.level == level && s.p.position().distanceToSqr(at) < 100) { s.took(at, 40); return true; }
        return false;
    }

    // ---- Here. Hold this
    private static boolean theirs(ServerPlayer p) {
        LivingEntity t = attacker(p, 8);
        if (t == null) return refuse(p, "radiation.heroesevolved.nobody");
        Vents.Vent v = new Vents.Vent(p, COST);
        pose(p, ArmPose.RAD_TAKE, 14);
        StyleMotion.push(p, flat(p.position().subtract(t.position()), p.getYRot()).scale(.6).add(0, .3, 0));
        sound(p, t.position(), SoundEvents.TNT_PRIMED, 1, 1.4F);
        int id = id();
        Casts.start(new Out(p) {
            @Override protected boolean tick() {
                Vec3 at = RadiationGeometry.cupped(t, 1);
                if (!t.isAlive()) { blow(v, at, 3, 1.4, 4); return false; }
                if (age % 2 == 1) show(p, Piece.RAD_PIECE, at, at, .2, null, id);
                if (age % 10 == 1) sound(p, at, SoundEvents.NOTE_BLOCK_HAT.value(), 1, 1.2F + age * .015F);
                if (age < 40) return true;
                blow(v, at, 3.4, 1.6, 4);
                return false;
            }
        });
        return true;
    }
}
