package com.jayptucker.heroesevolved.redshift;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.combat.Ultimates;
import com.jayptucker.heroesevolved.network.RoadPayload;
import com.jayptucker.heroesevolved.newpower.Captives;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Shots;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.styles.StyleOps;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static com.jayptucker.heroesevolved.redshift.RedshiftGeometry.*;

/** Redshift's Supers: Dark Star (Offense), Too Late (Defense) and Everybody Run (Support). */
public final class RedshiftUltimates {
    public static final Ultimates.Ultimate OFFENSE = Ultimates.Ultimate.offense(DarkStar::new);
    public static final Ultimates.Ultimate DEFENSE = Ultimates.Ultimate.defense((p, tier, foe) -> new TooLate(p, tier));
    public static final Ultimates.Ultimate SUPPORT = Ultimates.Ultimate.support((p, tier, foe) -> new EverybodyRun(p, tier));

    private RedshiftUltimates() {}

    /** Dark Star: a ring run so fast that light can't get out of it. Black inside, one bright rim, and everyone in it drawn to the middle; then they stop, and all of it comes out at once. */
    public static final class DarkStar extends Ultimates.Run {
        public static final int TICKS = STAR_ENDS + 26;
        /** The most of a turn a body is really carried in a tick; past it they are only the rim. */
        private static final double CARRIED = .74;
        private final Vec3 centre;
        private final double start;
        private final Set<UUID> caught = new HashSet<>();

        DarkStar(ServerPlayer p, int tier, LivingEntity foe) {
            super(p, tier, "redshift", "redshift_dark_star", foe);
            Vec3 at = foeAt(), ground = StyleOps.ground(level, at.add(0, 1, 0));
            centre = Math.abs(ground.y - at.y) < 3 ? ground : at;
            Vec3 d = origin.subtract(centre);
            start = d.horizontalDistanceSqr() < .1 ? Math.atan2(-facing.z, -facing.x) : Math.atan2(d.z, d.x);
        }
        @Override protected int length() { return TICKS; }
        private Vec3 ring(int t) {
            double turn = 0;
            for (int i = 1; i <= t; i++) turn += Math.min(CARRIED, starTurn(i) - starTurn(i - 1));
            Vec3 at = RedshiftGeometry.round(centre, STAR, start + turn);
            // In from where they stood to the ring, over the first few steps.
            return t < 6 ? origin.lerp(at, t / 6.0) : at;
        }
        @Override protected void open() {
            cue();
            Casts.stop(player, Pass.class);
            Run.drop(player);
            pose(ArmPose.RS_RING, STAR_IN + 8);
            piece(Piece.RS_ULT_STAR, centre, centre.add(Math.cos(start), 0, Math.sin(start)), (float) STAR, player, foeId() + 1);
            Vec3 look = centre.add(0, 1.2, 0);
            cinema(cam().key(0, around(centre, -STAR - 4, 1.5, 2.6), look).key(STAR_IN, around(centre, -STAR - 6, 6, 5.5), look).key(STAR_IN + 40, around(centre, -5, STAR + 8, 4.4), look)
                    .key(STAR_ENDS - 6, around(centre, -STAR - 5, 5, 2.2), look).key(STAR_ENDS + 5, around(centre, -STAR - 7.5, 3, 2.6), look).key(TICKS - 2, around(centre, -STAR - 6, 2, 2.4), look));
        }
        @Override protected void beat(int age) {
            if (age <= STAR_ENDS) {
                glide(ring(age - 1), ring(age));
                if (age == STAR_IN) { hide(); RedshiftService.flag(player, RedshiftService.UNSEEN, true); sound(centre, RedshiftSounds.PAST_RED, 1.8F, .6F); shake(centre, 26, .4F, 14); }
                if (age % 7 == 0) sound(ring(age), RedshiftSounds.PASS, .9F, Math.min(1.8F, .7F + age * .02F));
                if (age >= 4) hold();
                return;
            }
            if (age == STAR_ENDS + 1) burst();
        }
        /** Everyone in it, whoever it was opened round among them. */
        private List<LivingEntity> inside(double radius) { return StyleOps.foes(player, centre.add(0, 1, 0), radius); }
        /** Whoever is inside can't leave, and is drawn in: time in there has all but stopped. */
        private void hold() {
            for (LivingEntity t : inside(STAR + .4)) {
                if (!Casts.foe(player, t)) continue;
                if (caught.add(t.getUUID())) RedshiftService.show(player, Piece.RS_PULL, t.position(), centre, 1, t);
                Captives.hold(player, t, Captives.How.HELD, 6);
                Vec3 in = centre.subtract(t.position()).multiply(1, 0, 1);
                if (t == foe && held()) { if (in.length() > .5) place(foeAt().add(in.normalize().scale(.06))); }
                else if (in.length() > 1.4 && !Casts.boss(t)) StyleMotion.push(t, in.normalize().scale(Math.min(.2, .05 + age * .002)).add(0, Math.min(0, t.getDeltaMovement().y), 0));
                if (age % 20 == 0) hit(t, .6F + .1F * tier);
            }
            // Nothing that goes in comes out while it runs.
            for (Projectile s : level.getEntitiesOfClass(Projectile.class, player.getBoundingBox().inflate(STAR * 2 + 4), s -> s.position().distanceTo(centre.add(0, 1, 0)) < STAR && s.getOwner() != player)) {
                s.setDeltaMovement(s.getDeltaMovement().scale(.25));
                s.hurtMarked = true;
            }
        }
        private void burst() {
            still();
            show();
            RedshiftService.flag(player, RedshiftService.UNSEEN, false);
            DeadStop.still(player);
            face(centre.subtract(player.position()).scale(-1).add(player.position()).add(0, 1.4, 0));
            pose(ArmPose.RS_STOP, 22);
            sound(centre, RedshiftSounds.HOME, 2, .45F);
            sound(centre, RedshiftSounds.THROUGH, 1.8F, .5F);
            sound(centre, RedshiftSounds.FRONT, 1.8F, .6F);
            shake(centre, 40, 1, 16);
            release();
            for (LivingEntity t : inside(STAR + 2.5)) {
                if (!Casts.foe(player, t)) continue;
                Captives.free(t);
                hit(t, 12 + 1.6F * tier);
                RedshiftNodes.arrived(player, t, Arrival.Kind.ALL);
                Vec3 out = t.position().subtract(centre).multiply(1, 0, 1);
                Casts.move(t, (out.lengthSqr() < .01 ? facing : out.normalize()).scale(1.25).add(0, .6, 0));
            }
        }
        @Override protected void tidy(boolean broken) { RedshiftService.flag(player, RedshiftService.UNSEEN, false); }
    }

    /** Too Late: everyone near runs a step ahead of their own light, and what is thrown at them lands on that. */
    public static final class TooLate extends Ultimates.Run {
        private final Map<UUID, LivingEntity> late = new HashMap<>();
        TooLate(ServerPlayer p, int tier) { super(p, tier, "redshift", "redshift_too_late", null); }
        @Override protected int length() { return LATE_TICKS; }
        @Override protected void open() {
            cue();
            pose(ArmPose.RS_CLAP, 22);
            piece(Piece.RS_ULT_LATE, origin, origin.add(facing), (float) LATE_RADIUS, player, 0);
            RedshiftService.flag(player, RedshiftService.LATE, true);
            shake(origin, 14, .25F, 8);
            heroShot(38, 2);
        }
        @Override protected void beat(int age) {
            for (LivingEntity t : friends(LATE_RADIUS)) join(t, age);
            join(player, age);
            late.values().removeIf(t -> !t.isAlive() || t.level() != level || t.distanceToSqr(player) > LATE_RADIUS * LATE_RADIUS * 1.6);
            for (LivingEntity t : late.values()) LateLight.Late.put(player, t, 4, null);
            if (everySecond()) sound(player.position(), RedshiftSounds.LATE, .4F, 1.5F);
        }
        private void join(LivingEntity t, int age) {
            if (late.put(t.getUUID(), t) == null) piece(Piece.RS_LATE_FRIEND, t.position(), t.position().add(facing), 1, t, LATE_TICKS - age);
        }
        @Override protected void tidy(boolean broken) {
            for (LivingEntity t : late.values()) LateLight.Late.end(t);
            RedshiftService.flag(player, RedshiftService.LATE, false);
        }
    }

    /** Everybody Run: friends run as they do, each on a road of their own, mending as they go; then everyone's light comes home together. */
    public static final class EverybodyRun extends Ultimates.Run {
        private static final class Friend { LivingEntity body; Road road; double phase, imageAt; Vec3 last; }
        private final Map<UUID, Friend> friends = new HashMap<>();
        EverybodyRun(ServerPlayer p, int tier) { super(p, tier, "redshift", "redshift_everybody_run", null); }
        @Override protected int length() { return RUN_TICKS; }
        @Override protected void open() {
            cue();
            pose(ArmPose.RS_WAVE_ON, 26);
            piece(Piece.RS_ULT_RUN, origin, origin.add(facing), (float) RUN_RADIUS, player, 0);
            LateImages.IMAGES.fill(player);
            shake(origin, 20, .3F, 8);
            heroShot(34, 2.6);
        }
        @Override protected void beat(int age) {
            if (age % 10 == 1) for (LivingEntity t : friends(RUN_RADIUS)) if (t != player && !friends.containsKey(t.getUUID())) {
                Friend f = new Friend();
                f.body = t; f.last = t.position();
                if (t instanceof ServerPlayer friend) f.road = new Road(friend);
                friends.put(t.getUUID(), f);
                piece(Piece.RS_LOADED, t.position(), t.position().add(0, 1, 0), 1, t, 20);
            }
            friends.values().removeIf(f -> !f.body.isAlive() || f.body.level() != level);
            for (Friend f : friends.values()) {
                LivingEntity t = f.body;
                t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 25, 5, true, false, true));
                if (t instanceof ServerPlayer friend) StyleMotion.cushion(friend, 25);
                if (everySecond()) t.heal(1.5F + .5F * tier);
                if (f.road != null) lay(f);
            }
            if (everySecond()) player.heal(1.5F + .5F * tier);
        }
        /** Their own road, laid the way a runner's is. */
        private void lay(Friend f) {
            Vec3 at = f.body.position();
            double flat = at.subtract(f.last).horizontalDistance();
            f.phase += stride(flat);
            if (flat > 6 || flat < .02) { f.last = at; return; }
            f.road.step(at, RedshiftGeometry.yaw(at.subtract(f.last)), (float) f.phase, .8F, false);
            if (f.road.length() - f.imageAt >= SPACING) { f.road.leave(0, .8F); f.imageAt = f.road.length(); }
            while (f.road.images.size() > 6) { Road.Image old = f.road.images.removeFirst(); if (old.light != null) old.light.discard(); }
            if (!f.road.images.isEmpty()) f.road.trim(f.road.images.getFirst().s - 1.6);
            if (age % 2 == 0) f.road.sync(RoadPayload.LIVE, 0);
            LateLight.Late.put(player, f.body, 4, f.road);
            f.last = at;
        }
        /** They stop, and everyone's light comes down every road at once. */
        @Override protected void finish() {
            pose(ArmPose.RS_STOP, 14);
            for (Friend f : friends.values()) if (f.road != null && !f.road.images.isEmpty()) { Arrival.start(player, f.road, Arrival.Kind.STOP, 1, 6, LIGHT, null); f.road = null; }
            if (Run.out(player) > 0) Arrival.start(player, Arrival.Kind.STOP, 1.2, 6, null);
            sound(player.position(), RedshiftSounds.COMING, 1.4F, .8F);
        }
        @Override protected void tidy(boolean broken) {
            for (Friend f : List.copyOf(friends.values())) { LateLight.Late.end(f.body); if (broken && f.road != null) { f.road.dark(); f.road.gone(); } }
        }
    }
}
