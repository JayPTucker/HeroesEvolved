package com.jayptucker.heroesevolved.mimicry;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.mimicry.MimicMoves.Move;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/**
 * In Step: pick somebody, and whatever they do next they do with them. {@link InStep} says when two of them are; this is the key that makes
 * sure of it. With Shadow it's a foe that's picked, and they're always just behind it.
 */
public final class Alongside {
    /** How far a look picks somebody, how long they wait for them to do something, and how many in a row while it's held. */
    public static final double PICKS = 24;
    public static final int WAITS = 200, IN_A_ROW = 5, KEEPS_UP = 120, SHADOWS = 100;
    /** What each one in a row adds, and each second of holding costs. */
    static final double EACH = .1, WITH = 2;
    /** Landing together: how far round, how high they're both thrown first when only one of them's up there, and how hard it lands. */
    public static final double LANDS = 5;
    private Alongside() {}

    private static boolean shadow(ServerPlayer p) { return SkillTreeService.has(p, MimicSkills.SHADOW); }
    private static LivingEntity picked(ServerPlayer p) {
        LivingEntity t = MimicMoves.lookedAt(p, PICKS, x -> true);
        // Whoever they're threaded to will do, if they're not looking at anybody.
        return t != null ? t : Threads.friends(p).stream().findFirst().orElse(null);
    }
    static boolean can(ServerPlayer p, Press how) {
        return switch (how) {
            case TAP, SPRINT -> picked(p) != null || MimicMoves.refuse(p, "mimicry.heroesevolved.nobody_there");
            case AIR, DODGE -> true;
            case SNEAK -> foe(p) != null || MimicMoves.refuse(p, "mimicry.heroesevolved.nobody_there");
        };
    }
    /** The one to go round: whoever they're looking at, or whoever their friend is fighting. */
    private static LivingEntity foe(ServerPlayer p) {
        LivingEntity t = MimicMoves.lookedAt(p, 16, x -> Casts.foe(p, x));
        if (t != null) return t;
        for (ServerPlayer friend : Threads.friends(p)) if (friend.getLastHurtMob() != null && Casts.foe(p, friend.getLastHurtMob()) && friend.getLastHurtMob().distanceToSqr(p) < 256) return friend.getLastHurtMob();
        return MimicMoves.nearestFoe(p, p.position(), 8);
    }
    static boolean press(ServerPlayer p, Press how) {
        switch (how) {
            case TAP -> {
                LivingEntity t = picked(p);
                if (t == null) return false;
                if (Casts.foe(p, t) && shadow(p)) { Casts.stop(p, Behind.class); Casts.start(new Behind(p, t)); MimicMoves.pose(p, ArmPose.MIMIC_ROUND, 16); return true; }
                With old = Casts.running(p, With.class);
                if (old != null) old.stop();
                Threads.tie(p, t);
                Casts.start(new With(p, t));
                MimicMoves.pose(p, ArmPose.MIMIC_PICK, 16);
                MimicMoves.sound(p, p.position(), SoundEvents.AMETHYST_BLOCK_RESONATE, 1, 1.5F);
                MimicMoves.tell(p, "mimicry.heroesevolved.with", t.getDisplayName());
            }
            case AIR -> { Casts.start(new Landing(p)); MimicMoves.pose(p, ArmPose.MIMIC_COMES_DOWN, 20); }
            case SPRINT -> { Casts.stop(p, Keeping.class); Casts.start(new Keeping(p, picked(p))); MimicMoves.pose(p, ArmPose.MIMIC_KEEPS_UP, 16); }
            case SNEAK -> { return round(p, foe(p)); }
            case DODGE -> {
                // They dodge, you dodge, and neither of you's there.
                Feels.knows(p, Feels.KNOWS);
                LivingEntity friend = MimicMoves.nearestFriend(p, 16);
                if (friend instanceof ServerPlayer q) { Feels.knows(q, Feels.KNOWS); Threads.tie(p, q); InStep.step(p, q); }
                MimicMoves.pose(p, ArmPose.MIMIC_KNEW, 14);
            }
        }
        return true;
    }
    /** Round to the far side of it, whichever way there's room, so there's one of them on each. */
    private static boolean round(ServerPlayer p, LivingEntity t) {
        if (t == null) return false;
        Vec3 from = p.position(), out = t.position().subtract(from).multiply(1, 0, 1);
        Vec3 way = out.lengthSqr() < 1e-4 ? MimicMoves.forward(p) : out.normalize();
        // Opposite a friend who's on it already, or opposite where they were.
        for (LivingEntity friend : Casts.friends(p, t.position(), 6, false)) if (friend instanceof ServerPlayer) { Vec3 d = t.position().subtract(friend.position()).multiply(1, 0, 1); if (d.lengthSqr() > .01) way = d.normalize(); break; }
        Vec3 to = behind(p, t, way);
        if (to == null) return MimicMoves.refuse(p, "mimicry.heroesevolved.no_room");
        StyleHits.blink(p, to);
        face(p, t);
        MimicMoves.pose(p, ArmPose.MIMIC_ROUND, 14);
        MimicMoves.show(p, Piece.MIMIC_ROUND, from, to, 1, p, t.getId());
        MimicMoves.sound(p, to, SoundEvents.PLAYER_ATTACK_SWEEP, .8F, 1.4F);
        InStep.bigger(p, .5, 60, t, 10);
        return true;
    }
    private static Vec3 behind(ServerPlayer p, LivingEntity t, Vec3 way) {
        double off = t.getBbWidth() / 2 + 1.4;
        for (float turn : new float[]{0, .5F, -.5F, 1, -1}) for (double up : new double[]{0, 1, -1}) {
            Vec3 to = t.position().add(way.yRot(turn).scale(off)).add(0, up, 0);
            if (SpeedService.safe(p, to) && StyleHits.exposed(p, to.add(0, 1, 0), Casts.centre(t))) return to;
        }
        return null;
    }
    static void face(ServerPlayer p, LivingEntity t) {
        Vec3 d = Casts.centre(t).subtract(p.getEyePosition());
        float yaw = (float) (net.minecraft.util.Mth.atan2(-d.x, d.z) * net.minecraft.util.Mth.RAD_TO_DEG), pitch = (float) (-net.minecraft.util.Mth.atan2(d.y, d.horizontalDistance()) * net.minecraft.util.Mth.RAD_TO_DEG);
        p.setYRot(yaw); p.setXRot(pitch); p.setYHeadRot(yaw);
        if (p.connection != null) p.connection.teleport(p.getX(), p.getY(), p.getZ(), yaw, pitch);
    }

    // ---- With them
    /** How much more a step with {@code other} is worth to {@code p}: a tenth for each one before it in a row. */
    static double streak(ServerPlayer p, ServerPlayer other) {
        double most = 0;
        for (With w : Casts.all(With.class)) if (w.p == p && w.who == other || w.p == other && w.who == p) most = Math.max(most, EACH * Math.max(0, w.done - 1));
        return most;
    }
    /** Somebody they've picked has just done something. */
    static void saw(ServerPlayer p, Glimpse g) {
        With w = Casts.running(p, With.class);
        if (w == null || w.who != g.who || g.copied || !MimicryService.themselves(p)) return;
        w.done++;
        Casts.start(new Copies.Later(p, 1, () -> Copies.play(p, g, Press.TAP, null, 1, Math.min(40, Math.max(Press.HOLD + 2, g.heldFor())))));
        if (w.done >= (w.held ? IN_A_ROW : 1)) w.stop();
    }
    /** They've picked somebody, and they're waiting for them. Held, they stay with them. */
    static final class With extends Casts.Cast {
        final LivingEntity who;
        int done;
        boolean held = true;
        With(ServerPlayer p, LivingEntity who) { super(p, ModAbilities.MIMICRY_ID); this.who = who; }
        @Override protected boolean tick() {
            if (!who.isAlive() || who.level() != p.level() || who.distanceToSqr(p) > 32 * 32) return false;
            if (held && !Press.held(p, Move.STEP.key)) held = false;
            if (!held && done > 0) return false;
            if (held && age > Press.HOLD) {
                if (!OverexertionService.drain(p, com.jayptucker.heroesevolved.ability.PowerBalance.drain("mimicry_in_step", WITH) / 20)) return false;
                if (age % 10 == 0) MimicMoves.pose(p, ArmPose.MIMIC_WITH, 14);
            }
            return age < WAITS;
        }
    }

    // ---- They jump, you jump
    static final class Landing extends Casts.Cast {
        private final LivingEntity friend;
        private boolean down;
        Landing(ServerPlayer p) {
            super(p, ModAbilities.MIMICRY_ID);
            LivingEntity near = MimicMoves.nearestFriend(p, 10);
            friend = near;
            // Whoever's still on the ground is up there with them first.
            if (friend != null && friend.onGround()) { StyleHits.shove(friend, new Vec3(0, .85, 0)); if (friend instanceof ServerPlayer q) MimicMoves.pose(q, ArmPose.MIMIC_COMES_DOWN, 24); }
            Casts.launch(p, new Vec3(p.getDeltaMovement().x, friend == null ? .2 : .45, p.getDeltaMovement().z));
        }
        @Override protected boolean tick() {
            int up = friend == null ? 4 : 8;
            if (age < up) return true;
            if (!down) {
                down = true;
                Casts.launch(p, new Vec3(p.getDeltaMovement().x * .4, -1.7, p.getDeltaMovement().z * .4));
                if (friend != null) { StyleHits.shove(friend, new Vec3(0, -1.7, 0)); friend.fallDistance = 0; if (friend instanceof ServerPlayer q) StyleMotion.cushion(q, 60); }
                return true;
            }
            p.resetFallDistance();
            if (!p.onGround() && age < 60 && !p.level().noCollision(p, p.getBoundingBox().move(0, -.3, 0)) || p.onGround() || p.isInWater()) { lands(); return false; }
            return age < 60;
        }
        private void lands() {
            boolean both = friend != null && friend.isAlive() && friend.distanceToSqr(p) < 144;
            double hard = (4 + MimicMoves.tier(p) * 1.2) * (both ? 1.5 : 1);
            for (Vec3 at : both ? new Vec3[]{p.position(), friend.position()} : new Vec3[]{p.position()})
                for (LivingEntity t : StyleHits.foes(p, at, both ? LANDS : LANDS * .7)) if (t.onGround() || t.getY() - at.y < 1.5) {
                    if (t.invulnerableTime > 10 && t.getLastHurtByMob() == p) continue;
                    StyleHits.hurt(p, t, (float) hard);
                    t.invulnerableTime = 20;
                    StyleHits.away(t, at, MimicMoves.forward(p), .5, .45);
                }
            MimicMoves.show(p, Piece.MIMIC_LANDED, p.position(), both ? friend.position() : p.position(), both ? LANDS : LANDS * .7, p, both ? friend.getId() : 0);
            MimicMoves.sound(p, p.position(), SoundEvents.MACE_SMASH_GROUND_HEAVY, both ? 1.2F : .8F, both ? .8F : 1.1F);
            MimicMoves.pose(p, ArmPose.MIMIC_LANDED, 14);
            if (both && friend instanceof ServerPlayer q) { MimicMoves.pose(q, ArmPose.MIMIC_LANDED, 14); InStep.step(p, q); }
        }
    }

    // ---- Keeping up
    /** However they're travelling: at a run beside them, or off the ground if that's where they are. */
    static final class Keeping extends Casts.Cast {
        private final LivingEntity who;
        Keeping(ServerPlayer p, LivingEntity who) { super(p, ModAbilities.MIMICRY_ID); this.who = who; }
        @Override protected boolean tick() {
            if (who == null || !who.isAlive() || who.level() != p.level() || who.distanceToSqr(p) > 48 * 48 || p.isShiftKeyDown()) return false;
            Vec3 way = who.getDeltaMovement().multiply(1, 0, 1);
            Vec3 side = (way.lengthSqr() > .01 ? way.normalize() : MimicMoves.forward(p)).yRot((float) Math.PI / 2);
            if (side.dot(p.position().subtract(who.position())) < 0) side = side.scale(-1);
            Vec3 to = who.position().add(side.scale(who.getBbWidth() / 2 + 1.6)), d = to.subtract(p.position());
            boolean up = !who.onGround() && who.getY() > p.getY() + 1.2;
            double pace = Math.min(1.7, .25 + d.length() * .16);
            if (d.length() > 1.2) StyleMotion.push(p, SpeedService.swept(p, d.normalize().scale(Math.min(pace, d.length()))).subtract(p.position()).add(0, up ? .06 : p.onGround() ? .02 : Math.min(0, p.getDeltaMovement().y), 0));
            p.resetFallDistance();
            StyleMotion.cushion(p, 40);
            if (age % 10 == 0) MimicMoves.pose(p, ArmPose.MIMIC_KEEPS_UP, 14);
            return age < KEEPS_UP;
        }
    }

    // ---- Shadow
    /** Always just behind it, and it can't work out where they've gone. A player's only followed: nobody's eyes are fooled for them. */
    static final class Behind extends Casts.Cast {
        final LivingEntity foe;
        Behind(ServerPlayer p, LivingEntity foe) { super(p, ModAbilities.MIMICRY_ID); this.foe = foe; }
        @Override protected boolean tick() {
            if (!foe.isAlive() || foe.level() != p.level() || foe.distanceToSqr(p) > 32 * 32) return false;
            Vec3 back = foe.getLookAngle().multiply(-1, 0, -1);
            back = back.lengthSqr() < 1e-4 ? MimicMoves.forward(p).scale(-1) : back.normalize();
            Vec3 off = p.position().subtract(foe.position()).multiply(1, 0, 1);
            if (age == 1 || age % 6 == 0 && (off.lengthSqr() < 1e-4 || off.normalize().dot(back) < .3 || off.length() > foe.getBbWidth() / 2 + 3)) {
                Vec3 to = behind(p, foe, back);
                if (to != null) { StyleHits.blink(p, to); if (age == 1) face(p, foe); MimicMoves.show(p, Piece.MIMIC_ROUND, p.position(), to, 1, p, foe.getId()); }
            }
            if (foe instanceof Mob mob && !Casts.boss(foe) && mob.getTarget() == p) mob.setTarget(null);
            return age < SHADOWS;
        }
    }
    /** Whether {@code mob}'s lost them, just behind it. */
    static boolean behind(ServerPlayer p, LivingEntity mob) { Behind b = Casts.running(p, Behind.class); return b != null && b.foe == mob; }
}
