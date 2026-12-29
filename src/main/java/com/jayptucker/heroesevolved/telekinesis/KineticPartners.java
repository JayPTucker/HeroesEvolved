package com.jayptucker.heroesevolved.telekinesis;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.cryo.Still;
import com.jayptucker.heroesevolved.cryo.Stills;
import com.jayptucker.heroesevolved.flight.Height;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

import static com.jayptucker.heroesevolved.telekinesis.KineticMoves.*;

/**
 * Two friends it goes well with. <b>Snowball:</b> somebody of Cryokinesis has frozen one of them, and both hands get in behind it and roll it:
 * it gets bigger, and it picks up everybody on its way, till it hits something. <b>Hammer Throw:</b> somebody of Flight, by the ankles, round
 * and round, and then let go. They leave as if they'd dived forty blocks, and whoever they hit has all of it.
 */
public final class KineticPartners {
    static final int ROLLS = 60, SPINS = 24;
    static final double DIVED = 40, REACH = 8, LEAVES = 2.6;
    private KineticPartners() {}

    // ---- Snowball
    /** Shove, leant on, with somebody a friend has frozen right there. */
    static boolean rolls(ServerPlayer p) {
        Still s = null;
        double near = REACH * REACH;
        for (Still o : Stills.all()) {
            if (o.level != p.level() || !(o.held instanceof LivingEntity t) || o.owner != p && !Allies.allied(p, o.owner) || !NewPowers.wields(o.owner, ModAbilities.CRYOKINESIS_ID) || !Casts.foe(p, t)) continue;
            Vec3 to = Casts.centre(t).subtract(p.getEyePosition());
            if (to.lengthSqr() < near && to.normalize().dot(p.getLookAngle()) > .85) { near = to.lengthSqr(); s = o; }
        }
        if (s == null || !FarHands.borrow(p, 2, 10)) return false;
        go(new Snowball(p, s));
        if (s.owner != p) say(s.owner, "telekinesis.heroesevolved.snowball", p.getDisplayName());
        say(p, "telekinesis.heroesevolved.snowball_you");
        return true;
    }
    static double wide(double age, int in) { return Math.min(3, 1.1 + age * .018 + in * .3); }
    static final class Snowball extends Out {
        final Still still; final List<LivingEntity> in = new ArrayList<>(); Vec3 way, at;
        Snowball(ServerPlayer p, Still still) { super(p); this.still = still; way = forward(p); at = still.held.position(); }
        @Override protected void open() { pose(p, ArmPose.FAR_LEAN, ROLLS); sound(p, at, SoundEvents.SNOW_BREAK, 1.2F, .6F); draws(); }
        private void draws() { show(p, Piece.KINETIC_SNOWBALL, at, at.add(way), wide(age, in.size()), still.held); }
        @Override protected boolean tick() {
            int kept = 0;
            for (FarHand h : FarHands.of(p)) if (kept < 2 && h.empty() && (h.free() || h.doing == FarHand.Doing.AWAY)) { FarHands.keeps(h); kept++; }
            // They can lean it one way or the other as it goes.
            if (p.position().distanceToSqr(at) < 20 * 20) way = way.lerp(forward(p), .06).normalize();
            double speed = Math.min(.85, .25 + age * .02), wide = wide(age, in.size());
            Vec3 to = still.held == null ? at : com.jayptucker.heroesevolved.speed.SpeedService.swept(still.held, way.scale(speed).add(0, .02, 0));
            // Down over an edge, and up over a step.
            if (still.held != null && to.subtract(at).horizontalDistance() < speed * .5) { Vec3 up = com.jayptucker.heroesevolved.speed.SpeedService.swept(still.held, new Vec3(0, 1.05, 0)), over = up.add(way.scale(speed)); if (level.noCollision(still.held, still.held.getBoundingBox().move(over.subtract(still.held.position())))) to = over; }
            boolean wall = to.subtract(at).horizontalDistance() < speed * .5;
            if (still.held != null && !wall) for (int i = 0; i < 3 && level.noCollision(still.held, still.held.getBoundingBox().move(to.add(0, -.35, 0).subtract(still.held.position()))); i++) to = to.add(0, -.35, 0);
            if (wall || age > ROLLS || still.held == null || !still.held.isAlive() || !Stills.carry(still, to)) { bursts(); return false; }
            at = to;
            Vec3 middle = at.add(0, wide * .5, 0);
            for (LivingEntity t : StyleHits.foes(p, middle, wide * .6 + .6)) if (t != still.held && !in.contains(t) && !Casts.boss(t) && in.size() < 8) { in.add(t); StyleHits.hurt(p, t, 2 + tier(p) * .4F); sound(p, at, SoundEvents.SNOW_PLACE, 1.2F, .7F); }
            for (int i = 0; i < in.size(); i++) {
                LivingEntity t = in.get(i);
                if (!t.isAlive()) continue;
                double a = age * speed / Math.max(.6, wide * .5) + i * Math.PI * 2 / in.size();
                Vec3 spot = middle.add(way.scale(Math.sin(a) * wide * .35)).add(0, Math.cos(a) * wide * .35 - t.getBbHeight() * .5, 0);
                TelekinesisService.setVelocity(t, spot.subtract(t.position()).scale(.7));
                t.resetFallDistance();
            }
            if (age % 5 == 0) draws();
            if (age % 6 == 0) sound(p, at, SoundEvents.SNOW_STEP, 1.2F, .5F);
            return true;
        }
        private void bursts() {
            float damage = 5 + tier(p) + in.size() * 1.5F;
            Vec3 middle = at.add(0, 1, 0);
            show(p, Piece.KINETIC_BURST, middle, middle.add(way), wide(age, in.size()), null);
            sound(p, at, SoundEvents.PLAYER_HURT_FREEZE, 1.2F, .6F);
            sound(p, at, SoundEvents.GLASS_BREAK, 1.2F, .5F);
            CameraShakePayload.sendAround(level, at, 16, .5F, 8);
            Stills.dropped(still, 12);
            for (LivingEntity t : in) if (t.isAlive()) { StyleHits.hurt(p, t, damage); if (t.isAlive()) { StyleHits.away(t, at.subtract(way.scale(.5)), way, 1.1, .45); t.setTicksFrozen(Math.min(t.getTicksRequiredToFreeze() + 60, t.getTicksFrozen() + 200)); } }
            for (LivingEntity t : StyleHits.foes(p, middle, 3.5)) if (!in.contains(t) && t != still.held) { StyleHits.hurt(p, t, damage * .5F); if (t.isAlive()) StyleHits.away(t, at, way, .9, .3); }
        }
    }

    // ---- Hammer Throw
    /** Whoever's just been thrown is a friend who flies: it's a different sort of throw. */
    static boolean hammer(ServerPlayer p, LivingEntity t, Vec3 way) {
        if (!(t instanceof ServerPlayer friend) || !Allies.allied(p, friend) || !NewPowers.wields(friend, ModAbilities.FLIGHT_ID)) return false;
        go(new Hammer(p, friend));
        return true;
    }
    static final class Hammer extends Out {
        final ServerPlayer friend;
        Hammer(ServerPlayer p, ServerPlayer friend) { super(p); this.friend = friend; }
        private Vec3 spot(double t) { double a = t * t * .028 + Math.toRadians(p.getYRot()); double r = 2.2 + Math.min(1.2, t * .06); return p.position().add(-Math.sin(a) * r, .9, Math.cos(a) * r); }
        @Override protected void open() {
            for (FarHand h : FarHands.of(p)) if (h.free()) h.busy(FarHand.Doing.AWAY, null, null, SPINS);
            show(p, Piece.KINETIC_HAMMER, p.position(), p.position().add(forward(p)), SPINS, friend);
            pose(p, ArmPose.FAR_SWING, SPINS);
            pose(friend, ArmPose.FAR_THROWN, SPINS + 10);
            say(friend, "telekinesis.heroesevolved.hammer_you");
        }
        @Override protected boolean tick() {
            if (!friend.isAlive() || friend.level() != level) return false;
            friend.resetFallDistance();
            if (age < SPINS) {
                Vec3 by = spot(age + 1).subtract(spot(age)), off = spot(age).subtract(friend.position());
                TelekinesisService.setVelocity(friend, by.add(Mth.clamp(off.x * .35, -.5, .5), Mth.clamp(off.y * .35, -.3, .3) + .02, Mth.clamp(off.z * .35, -.5, .5)));
                for (LivingEntity t : StyleHits.foes(p, friend.position().add(0, .6, 0), 1.4)) if (t.invulnerableTime <= 10) { StyleHits.hurt(p, t, 4 + tier(p) * .5F); if (t.isAlive()) StyleHits.away(t, p.position(), forward(p), 1.2, .4); }
                if (age % 6 == 0) sound(p, friend.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1, .6F + age * .03F);
                return true;
            }
            Vec3 way = TelekinesisService.aimAt(p, 64, friend).subtract(friend.getEyePosition()).normalize();
            var pool = Height.HEIGHT.pool(friend);
            pool.amount = Math.max(pool.amount, Math.min(Height.HEIGHT.capacity(friend), DIVED));
            Height.HEIGHT.sync(friend, true);
            TelekinesisService.setVelocity(friend, way.scale(LEAVES).add(0, .1, 0));
            StyleMotion.cushion(friend, 100);
            show(p, Piece.KINETIC_THROW, friend.position(), friend.position().add(way.scale(8)), 1.6, friend);
            sound(p, p.position(), SoundEvents.WIND_CHARGE_BURST.value(), 1.4F, .5F);
            go(new Leaves(p, friend, (float) Math.max(10 + tier(p), Height.blow(friend))));
            return false;
        }
    }
    /** All of that's in the first thing they meet. */
    private static final class Leaves extends Out {
        final ServerPlayer friend; final float damage;
        Leaves(ServerPlayer p, ServerPlayer friend, float damage) { super(p); this.friend = friend; this.damage = damage; }
        @Override protected boolean tick() {
            if (!friend.isAlive() || friend.level() != level || age > 8 && friend.onGround()) return false;
            friend.resetFallDistance();
            Vec3 way = friend.getKnownMovement().lengthSqr() > .05 ? friend.getKnownMovement().normalize() : friend.getLookAngle();
            for (LivingEntity t : StyleHits.foes(p, friend.position().add(0, .9, 0).add(way.scale(.8)), 1.8)) {
                StyleHits.hurt(p, t, damage);
                if (t.isAlive() && !Casts.boss(t)) Flung.body(p, t, way.scale(1.8).add(0, .4, 0), damage * .5F);
                Flung.impact(level, Casts.centre(t), way.reverse(), 2.5);
                CameraShakePayload.sendAround(level, t.position(), 16, .5F, 8);
                sound(p, t.position(), SoundEvents.MACE_SMASH_GROUND, 1, .8F);
                return false;
            }
            return age < 40;
        }
    }
}
