package com.jayptucker.heroesevolved.flight;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.cryo.Still;
import com.jayptucker.heroesevolved.cryo.Stills;
import com.jayptucker.heroesevolved.entity.EntityCarryService;
import com.jayptucker.heroesevolved.flight.FlightMoves.Move;
import com.jayptucker.heroesevolved.network.FlightVisualSyncService;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.speed.SpeedService;
import com.jayptucker.heroesevolved.styles.Piece;
import java.util.Comparator;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * Skyhook: take one as they go by, and it goes where they go. Held, they climb with it, slowly, for it's heavy. Let go in a dive and
 * it has their speed; put down sneaking it lands softly. A hard blow makes them drop it, and nobody who plays is held for more than two
 * seconds.
 */
public final class SkyhookLift {
    static final double CLIMB = .3;
    private SkyhookLift() {}

    /** Climbing with a load. */
    public static boolean isLifting(ServerPlayer p) { Grip g = Casts.running(p, Grip.class); return g != null && g.climbing; }
    static Entity cargo(ServerPlayer p) { Grip g = Casts.running(p, Grip.class); return g == null ? null : g.cargo; }

    static boolean canUse(ServerPlayer p, Press how) {
        if (EntityCarryService.isCarrying(p)) return true;
        if (how == Press.DODGE) return FlightMoves.attacker(p, 5) != null || FlightMoves.refuse(p, "flight.heroesevolved.nobody");
        return target(p, how) != null || Stills.aimed(p, FlightGeometry.HOOK_REACH, true) != null || FlightHidden.canFish(p) || FlightMoves.refuse(p, "flight.heroesevolved.nobody");
    }
    private static LivingEntity target(ServerPlayer p, Press how) {
        boolean friends = how == Press.SPRINT;
        LivingEntity t = Targeting.livingEntityInSight(p, FlightGeometry.HOOK_REACH, e -> (FlightSkillService.isFriend(p, e) || !friends && FlightMoves.foe(p, e)) && EntityCarryService.canPickUp(p, e, FlightGeometry.HOOK_REACH));
        if (t != null) return t;
        // Going by fast, there's no time to aim: whoever is closest to the way they're going.
        if (Height.speed(p) < .6 && how != Press.SPRINT) return null;
        return p.serverLevel().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(FlightGeometry.HOOK_REACH - 1), e -> e != p && e.isAlive()
                        && (friends ? FlightSkillService.isFriend(p, e) : FlightMoves.foe(p, e)) && EntityCarryService.canPickUp(p, e, FlightGeometry.HOOK_REACH))
                .stream().min(Comparator.comparingDouble(e -> e.distanceToSqr(p))).orElse(friends ? target(p, Press.TAP) : null);
    }
    /** With one in their hands: Two Hands brings another to it. */
    static boolean again(ServerPlayer p) {
        if (!FlightMoves.has(p, FlightNodes.TWO_HANDS) || !(cargo(p) instanceof LivingEntity first) || !Casts.running(p, Grip.class).foe) return false;
        // Not by the first thing in the way: that's the one they're holding.
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        LivingEntity second = FlightMoves.foes(p, eye, FlightGeometry.HOOK_REACH).stream().filter(e -> e != first && Casts.centre(e).subtract(eye).normalize().dot(look) > .75)
                .max(Comparator.comparingDouble(e -> Casts.centre(e).subtract(eye).normalize().dot(look))).orElse(null);
        if (second == null) return false;
        double blow = Height.blow(p);
        EntityCarryService.hurl(p, Vec3.ZERO);
        Vec3 mid = p.getEyePosition().add(p.getLookAngle().scale(1.6)), way = FlightMoves.forward(p), side = StyleHits.right(way);
        FlightMoves.strike(p, first, blow, way.scale(.7).add(side.scale(.6)).add(0, .3, 0));
        FlightMoves.strike(p, second, blow, way.scale(.7).add(side.scale(-.6)).add(0, .3, 0));
        Height.spend(p);
        FlightMoves.show(p, Piece.FLIGHT_BLOW, mid, mid.add(way), 1.6, null);
        FlightMoves.pose(p, ArmPose.FLIGHT_CLAP, 12);
        FlightMoves.sound(p, mid, SoundEvents.PLAYER_ATTACK_CRIT, 1.2F, .6F);
        return true;
    }

    static boolean press(ServerPlayer p, Press how) {
        if (EntityCarryService.isCarrying(p)) return switch (how) {
            case SNEAK -> putDown(p);
            case AIR -> letGo(p, true);
            default -> letGo(p, false);
        };
        if (how == Press.DODGE) return swing(p);
        LivingEntity t = target(p, how);
        Still ice = Stills.aimed(p, FlightGeometry.HOOK_REACH, true);
        // Somebody in the ice comes up block and all.
        if (ice != null && (t == null || ice.held == t)) { Casts.start(new Ice(p, ice)); return true; }
        if (t == null) return FlightHidden.fish(p);
        // Asked before the catch: anything being carried counts as no one's foe.
        boolean foe = FlightMoves.foe(p, t);
        Vec3 caught = Casts.centre(t), going = p.getDeltaMovement();
        if (!FlightService.hasActiveSession(p)) FlightService.startFlightSession(p, 0);
        if (t instanceof ServerPlayer friend && !foe && Height.HEIGHT.spent(friend)) Height.wake(friend);
        if (!EntityCarryService.pickUp(p, t)) return false;
        Casts.start(new Grip(p, t, foe));
        FlightService.setPlayerVelocity(p, going);
        FlightMoves.show(p, Piece.FLIGHT_SNATCH, caught, Casts.centre(t), 1, p);
        FlightMoves.pose(p, ArmPose.TWO_HANDS, 20);
        FlightMoves.sound(p, caught, SoundEvents.BREEZE_WHIRL, .8F, 1.5F);
        return true;
    }

    /** One of them, by the collar, for as long as they've got it. */
    static final class Grip extends FlightMoves.Wind {
        final LivingEntity cargo; final boolean foe; final double from = p.getY();
        boolean climbing;
        Grip(ServerPlayer p, LivingEntity cargo, boolean foe) { super(p); this.cargo = cargo; this.foe = foe; }
        @Override protected boolean loose() { return false; }
        @Override protected boolean tick() {
            if (EntityCarryService.carrierOf(cargo) != p) return false;
            if (foe && cargo instanceof ServerPlayer && age > FlightGeometry.HOOK_PLAYER) { drop(p); return false; }
            boolean up = held(Move.HOOK) && age >= Press.HOLD && (!p.onGround() || age < Press.HOLD + 10) && p.getY() < from + FlightGeometry.HOOK_CLIMB && FlightMoves.body(p) == null
                    && FlightService.hasActiveSession(p);
            if (up != climbing) { climbing = up; FlightVisualSyncService.syncToTrackingPlayers(p); if (up) FlightMoves.pose(p, ArmPose.FLIGHT_LIFT, 100); else lowered(p); }
            if (climbing) {
                Vec3 at = p.position(), v = new Vec3(0, foe ? CLIMB : CLIMB * 2, 0);
                FlightService.setPlayerVelocity(p, SpeedService.swept(p, v, point -> EntityCarryService.canTravelTo(p, point)).subtract(at));
                p.resetFallDistance();
            }
            return true;
        }
        @Override protected void end() { if (climbing) { climbing = false; lowered(p); FlightVisualSyncService.syncToTrackingPlayers(p); } }
    }
    private static void lowered(ServerPlayer p) { com.jayptucker.heroesevolved.network.ArmPosePayload.clearIf(p, ArmPose.FLIGHT_LIFT); }
    private static void done(ServerPlayer p) { Casts.stop(p, Grip.class); }

    /** Thrown the way they look; or in a dive, let go of, with every bit of speed the flyer had. */
    private static boolean letGo(ServerPlayer p, boolean dive) {
        double blow = Height.blow(p), speed = Height.speed(p), swift = Height.swift(p);
        Vec3 v = dive ? Height.heading(p).scale(Math.clamp(speed * 1.25, 1.4, 3.4)) : p.getLookAngle().scale(1.4 + swift).add(0, .2, 0);
        boolean foe = cargo(p) instanceof LivingEntity held && Casts.running(p, Grip.class).foe;
        Entity thrown = EntityCarryService.hurl(p, v);
        done(p);
        if (thrown == null) return false;
        Vec3 at = thrown.getBoundingBox().getCenter();
        if (thrown instanceof LivingEntity t) {
            if (foe) { t.setLastHurtByPlayer(p); Casts.start(new Thrown(p, t, dive ? blow : blow * .6)); }
            else {
                t.resetFallDistance();
                // Somebody who grows back would sooner land on it (Drop Me).
                if (!(t instanceof ServerPlayer mends) || !com.jayptucker.heroesevolved.regeneration.Partners.dropped(mends)) {
                    t.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 160, 0, false, false, true));
                    FlightNodes.lendWings(p, t);
                }
                if (FlightMoves.has(p, FlightNodes.TRAPEZE)) Casts.start(new Trapeze(p, t, blow));
            }
        }
        // It's theirs now.
        if (dive) { Height.handOver(p); FlightService.setPlayerVelocity(p, p.getDeltaMovement().scale(.2)); }
        else if (foe) Height.spend(p);
        FlightMoves.show(p, Piece.FLIGHT_SHOVE, at, at.add(v.normalize().scale(4)), 1, null);
        FlightMoves.pose(p, dive ? ArmPose.FLIGHT_BRAKE : ArmPose.FLIGHT_CAST, 9);
        FlightMoves.sound(p, at, SoundEvents.PLAYER_ATTACK_SWEEP, 1, .6F);
        return true;
    }
    private static boolean putDown(ServerPlayer p) {
        Entity released = EntityCarryService.hurl(p, Vec3.ZERO);
        done(p);
        if (released == null) return false;
        if (released instanceof LivingEntity t) {
            t.resetFallDistance();
            t.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 200, 0, false, false, true));
            if (!FlightMoves.foe(p, t)) FlightNodes.lendWings(p, t);
        }
        com.jayptucker.heroesevolved.network.ArmPosePayload.clear(p);
        FlightMoves.sound(p, p.position(), SoundEvents.BREEZE_WHIRL, .5F, 1.7F);
        return true;
    }
    private static void drop(ServerPlayer p) {
        Entity t = EntityCarryService.hurl(p, Vec3.ZERO);
        if (t instanceof LivingEntity living) living.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, false, false, true));
        done(p);
        FlightMoves.say(p, "flight.heroesevolved.shaken_off");
    }
    /** Somebody has hit them hard enough to open their hands. */
    static void struck(ServerPlayer p, float damage) { Grip g = Casts.running(p, Grip.class); if (g != null && g.foe && damage >= 4) drop(p); }

    /** The arm that missed: round, and into whoever is next to them. */
    private static boolean swing(ServerPlayer p) {
        LivingEntity t = FlightMoves.attacker(p, 5);
        if (t == null) return false;
        LivingEntity next = FlightMoves.foes(p, t.position().add(0, .9, 0), 8).stream().filter(o -> o != t).min(Comparator.comparingDouble(o -> o.distanceToSqr(t))).orElse(null);
        Vec3 way = next == null ? FlightMoves.forward(p) : FlightMoves.flat(next.position().subtract(t.position()), p.getYRot());
        FlightMoves.strike(p, t, FlightMoves.damage(p, 3), null);
        Casts.hurl(p, t, way.scale(1.3).add(0, .22, 0), FlightMoves.damage(p, 4));
        Vec3 at = Casts.centre(t);
        FlightMoves.show(p, Piece.FLIGHT_SNATCH, at, at.add(way.scale(2)), 1.3, p);
        FlightMoves.pose(p, ArmPose.FLIGHT_RAKE, 12);
        FlightMoves.sound(p, at, SoundEvents.PLAYER_ATTACK_SWEEP, 1.1F, .6F);
        return true;
    }

    /** On its way down with somebody else's speed: whatever stops it is the blow. */
    static final class Thrown extends FlightMoves.Wind {
        final LivingEntity t; final double blow;
        Thrown(ServerPlayer p, LivingEntity t, double blow) { super(p); this.t = t; this.blow = blow; }
        @Override protected boolean tick() {
            if (!t.isAlive() || t.level() != level || age > 80) return false;
            LivingEntity met = age < 3 ? null : FlightMoves.foes(p, Casts.centre(t), 1.3).stream().filter(o -> o != t).findFirst().orElse(null);
            if (age < 3 || met == null && !t.onGround() && !t.horizontalCollision) return true;
            // What the fall itself would do is in it already.
            t.resetFallDistance();
            FlightMoves.strike(p, t, blow, new Vec3(0, .3, 0));
            for (LivingEntity o : FlightMoves.foes(p, t.position().add(0, .5, 0), 2)) if (o != t) FlightMoves.strike(p, o, blow * .6, FlightMoves.flat(o.position().subtract(t.position()), 0).scale(.6).add(0, .3, 0));
            FlightMoves.show(p, Piece.FLIGHT_LANDING, t.position().add(0, .06, 0), t.position().add(0, 1.06, 0), 2, null);
            FlightMoves.sound(p, t.position(), SoundEvents.WIND_CHARGE_BURST.value(), 1, .8F);
            return false;
        }
    }
    /** A friend, with a flyer's speed: whoever they come down on gets all of it. */
    static final class Trapeze extends FlightMoves.Wind {
        final LivingEntity friend; final double blow;
        Trapeze(ServerPlayer p, LivingEntity friend, double blow) { super(p); this.friend = friend; this.blow = blow; friend.removeEffect(MobEffects.SLOW_FALLING); }
        @Override protected boolean tick() {
            friend.resetFallDistance();
            if (!friend.isAlive() || friend.level() != level || age > 80) return false;
            boolean met = !FlightMoves.foes(p, Casts.centre(friend), 1.6).isEmpty();
            if (age < 3 || !met && !friend.onGround()) return true;
            Vec3 at = friend.position();
            for (LivingEntity t : FlightMoves.foes(p, at.add(0, .5, 0), 2.5)) FlightMoves.strike(p, t, blow, FlightMoves.flat(t.position().subtract(at), 0).scale(.8).add(0, .4, 0));
            FlightMoves.show(p, Piece.FLIGHT_LANDING, at.add(0, .06, 0), at.add(0, 1.06, 0), 2.5, null);
            FlightMoves.sound(p, at, SoundEvents.WIND_CHARGE_BURST.value(), 1.2F, .9F);
            return false;
        }
    }

    /** High Dive: a friend's block of ice, carried up by the top of it, and let go. */
    static final class Ice extends FlightMoves.Wind {
        final Still ice; boolean falling; double top; Vec3 at; double speed;
        Ice(ServerPlayer p, Still ice) { super(p); this.ice = ice; at = ice.at(); FlightMoves.sound(p, at, SoundEvents.GLASS_STEP, 1, .8F); FlightMoves.pose(p, ArmPose.FLIGHT_LIFT, 200); }
        boolean let() {
            if (falling || age < 6) return false;
            falling = true; top = at.y; speed = Math.max(.2, -p.getDeltaMovement().y);
            com.jayptucker.heroesevolved.network.ArmPosePayload.clear(p);
            return true;
        }
        @Override protected boolean tick() {
            if (!falling) {
                if (p.distanceToSqr(at) > 144 || age > 200) let();
                Vec3 want = p.position().add(0, -.4 - ice.box().getYsize(), 0);
                if (age < 8) want = at.lerp(want, age / 8.0);
                Vec3 floor = FlightMoves.ground(p, p.position(), 6);
                at = new Vec3(want.x, Math.max(want.y, floor.y), want.z);
                return Stills.carry(ice, at);
            }
            speed = Math.min(3, speed + .12);
            Vec3 floor = FlightMoves.ground(p, at, speed + .1), next = at.add(0, -speed, 0);
            boolean down = floor.y > next.y + .01;
            at = down ? floor : next;
            if (!Stills.carry(ice, at)) return false;
            if (!down && age < 300) return true;
            double fell = top - at.y;
            Stills.dropped(ice, fell);
            // Whoever's in it has come all that way down too.
            for (LivingEntity t : FlightMoves.foes(p, at.add(0, .5, 0), 3)) FlightMoves.strike(p, t, FlightGeometry.blow(fell, FlightMoves.level(p)), FlightMoves.flat(t.position().subtract(at), 0).scale(.8).add(0, .4, 0));
            FlightMoves.show(p, Piece.FLIGHT_LANDING, at.add(0, .06, 0), at.add(0, 1.06, 0), 3, null);
            FlightMoves.sound(p, at, SoundEvents.GLASS_BREAK, 1.6F, .6F);
            return false;
        }
    }
    /** The key again with a block of ice under them: down it goes. */
    static boolean dropIce(ServerPlayer p) { Ice ice = Casts.running(p, Ice.class); return ice != null && ice.let(); }

    public static void forget(ServerPlayer p) { Casts.stop(p, Grip.class); Casts.stop(p, Ice.class); }
}
