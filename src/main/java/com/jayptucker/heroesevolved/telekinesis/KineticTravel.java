package com.jayptucker.heroesevolved.telekinesis;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.PowerBalance;
import com.jayptucker.heroesevolved.ability.Targeting;
import com.jayptucker.heroesevolved.combat.StyleHits;
import com.jayptucker.heroesevolved.combat.StyleMotion;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.energy.StaminaDrain;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.Press;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForgeMod;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.jayptucker.heroesevolved.telekinesis.KineticGeometry.*;
import static com.jayptucker.heroesevolved.telekinesis.KineticMoves.*;

/**
 * How somebody with Telekinesis gets about, and none of it's on the tree. A palm under them is something to jump off, once for each hand.
 * Hand over Hand (3): a hand takes hold of the wall, or of whoever they look at, and hauls them to it, and they can hang there and reach
 * for the next. Levitate (6): a hand under their feet. Sit Down (10): both hands under the boat they're in.
 */
public final class KineticTravel {
    static final int HAUL_AT = 3, LEVITATE_AT = 6, SIT_AT = 10;
    /** How near a wall has to be to take hold of it without being hauled to it. */
    static final double HANG = 5;
    /** What a boat with two hands under it does in a tick, and what a second of it costs. */
    static final double SAILS = .62, SITTING = 4;
    public static final String LEVITATES = "telekinesis_levitate";
    private static final ResourceLocation FLIGHT = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "kinetic_levitate");
    /** How many times they've jumped off a palm since they were last on the ground. */
    private static final Map<UUID, Jumped> JUMPS = new HashMap<>();
    private record Jumped(ServerPlayer p, int n) {}
    private KineticTravel() {}

    static void tick() {
        JUMPS.values().removeIf(j -> j.p.onGround() || j.p.isInWater() || j.p.isRemoved());
    }
    static void forget(ServerPlayer p) { JUMPS.remove(p.getUUID()); }
    static void clear() { JUMPS.clear(); }

    // ---- Something to jump off
    static boolean jumps(ServerPlayer p) {
        if (floats(p)) return false;
        int had = JUMPS.containsKey(p.getUUID()) ? JUMPS.get(p.getUUID()).n : 0;
        if (had >= FarHands.room(p)) return refuse(p, "telekinesis.heroesevolved.no_more_jumps");
        if (FarHands.borrow(p, 10) == null) return false;
        JUMPS.put(p.getUUID(), new Jumped(p, had + 1));
        leap(p, .68, .3);
        // The palm's come down on somebody.
        for (LivingEntity t : StyleHits.foes(p, p.position().subtract(0, 1.5, 0), 2.6)) { StyleHits.hurt(p, t, 3 + tier(p) * .5F); if (t.isAlive()) StyleHits.away(t, p.position(), forward(p), .9, .25); }
        if (level(p) >= LEVITATE_AT && Press.held(p, Move.SHOVE.key)) go(new Rises(p));
        return true;
    }
    private static void leap(ServerPlayer p, double up, double on) {
        Vec3 way = forward(p), had = p.getDeltaMovement().multiply(1, 0, 1);
        if (had.length() > .4) had = had.normalize().scale(.4);
        push(p, had.add(way.scale(on)).add(0, up, 0));
        p.resetFallDistance();
        StyleMotion.cushion(p, 60);
        show(p, Piece.KINETIC_STEP, p.position(), p.position().add(0, 1, 0), 1, p);
        pose(p, ArmPose.FAR_JUMP, 14);
        sound(p, p.position(), SoundEvents.BREEZE_JUMP, .8F, 1.1F);
    }
    /** Vector Step: it's behind them, and it throws them. The other one can do it again. */
    static boolean step(ServerPlayer p, boolean back) {
        if (FarHands.borrow(p, 14) == null) return false;
        Vec3 way = p.getLookAngle();
        way = new Vec3(way.x, Mth.clamp(way.y, -.2, .6), way.z).normalize().scale(back ? -1 : 1);
        push(p, way.scale(1.25).add(0, .42, 0));
        p.resetFallDistance();
        StyleMotion.cushion(p, 80);
        show(p, Piece.KINETIC_STEP, p.position().add(0, .9, 0), p.position().add(0, .9, 0).add(way), 1, p);
        pose(p, ArmPose.FAR_STEP, 16);
        sound(p, p.position(), SoundEvents.BREEZE_JUMP, 1, .9F);
        sound(p, p.position(), SoundEvents.WIND_CHARGE_BURST.value(), .6F, 1.1F);
        return true;
    }
    /** Still holding it as they go up: they're staying there. */
    private static final class Rises extends Out {
        Rises(ServerPlayer p) { super(p); }
        @Override protected boolean tick() {
            if (!held(Move.SHOVE) || p.onGround()) return false;
            if (age < Press.HOLD) return true;
            levitate(p);
            return false;
        }
    }

    // ---- Levitate
    public static boolean floats(ServerPlayer p) { return Casts.running(p, Floats.class) != null; }
    static boolean levitate(ServerPlayer p) {
        if (floats(p) || p.isPassenger() || p.isFallFlying() || p.isInWaterOrBubble() || com.jayptucker.heroesevolved.pyro.PyroFlightService.isFlying(p)) return false;
        FarHand h = null;
        if (!KineticSkills.has(p, KineticSkills.LOOK_NO_HANDS)) {
            h = FarHands.of(p).stream().filter(o -> o.empty() && o.doing == FarHand.Doing.AWAY && !o.away()).findFirst().orElse(FarHands.free(p));
            if (h == null) return refuse(p, "telekinesis.heroesevolved.full");
        }
        if (p.getAttribute(NeoForgeMod.CREATIVE_FLIGHT) == null) return false;
        go(new Floats(p, h));
        return true;
    }
    static final class Floats extends Out {
        final FarHand hand; final boolean flew; final float speed; double floor;
        Floats(ServerPlayer p, FarHand hand) { super(p); this.hand = hand; flew = p.getAbilities().flying; speed = p.getAbilities().getFlyingSpeed(); }
        @Override protected void open() {
            var flight = p.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
            if (flight != null && !flight.hasModifier(FLIGHT)) flight.addTransientModifier(new AttributeModifier(FLIGHT, 1, AttributeModifier.Operation.ADD_VALUE));
            p.getAbilities().flying = true;
            p.getAbilities().setFlyingSpeed(LEVITATE_SPEED);
            p.onUpdateAbilities();
            StaminaDrain.start(p, LEVITATES, PowerBalance.drain(LEVITATES, 4), false, this::stop);
            draws();
            sound(p, p.position(), SoundEvents.BEACON_ACTIVATE, .5F, 1.6F);
            say(p, "telekinesis.heroesevolved.levitate");
        }
        private void draws() { show(p, Piece.KINETIC_LEVITATE, p.position(), p.position().add(0, 1, 0), 1, p); pose(p, ArmPose.FAR_LEVITATE, 15); }
        @Override protected boolean tick() {
            if (p.isInWaterOrBubble() || p.isPassenger() || p.isFallFlying() || p.onGround() && age > 12) return false;
            if (hand != null) { if (!hand.empty()) return false; FarHands.keeps(hand); }
            p.resetFallDistance();
            if (!p.getAbilities().flying) { p.getAbilities().flying = true; p.onUpdateAbilities(); }
            // An arm's only so long: any higher, and it lets them sink back.
            BlockHitResult under = level.clip(new ClipContext(p.position(), p.position().add(0, -LEVITATE_HEIGHT - 4, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, p));
            double high = under.getType() == HitResult.Type.MISS ? LEVITATE_HEIGHT + 4 : p.getY() - under.getLocation().y;
            if (high > LEVITATE_HEIGHT) TelekinesisService.setVelocity(p, new Vec3(p.getDeltaMovement().x, -.18, p.getDeltaMovement().z));
            // Whatever's lying about under them comes up as well. It can't help it.
            if (age % 4 == 0) for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(3), i -> i.getY() < p.getY() + .8 && !TelekinesisService.isHeld(i))) item.setDeltaMovement(item.getDeltaMovement().multiply(.6, 0, .6).add(0, .1, 0));
            if (age % 10 == 0) draws();
            return true;
        }
        @Override protected void end() {
            StaminaDrain.stop(p, LEVITATES);
            var flight = p.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
            if (flight != null) flight.removeModifier(FLIGHT);
            p.getAbilities().setFlyingSpeed(speed);
            p.getAbilities().flying = flew && p.mayFly();
            p.onUpdateAbilities();
            p.resetFallDistance();
            if (p.isAlive()) p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 60, 0, false, false));
            if (hand != null) hand.freeAt = hand.now();
        }
    }
    /** Shove, while it's going: held, it lets them down. A tap's only a throw. */
    static final class LetsDown extends Out {
        LetsDown(ServerPlayer p) { super(p); }
        @Override protected boolean tick() {
            if (!held(Move.SHOVE)) return false;
            if (age < Press.HOLD) return true;
            Casts.stop(p, Floats.class);
            return false;
        }
    }

    // ---- Hand over Hand
    private record Hold(LivingEntity foe, Vec3 grip, Vec3 normal, Vec3 dest, boolean hangs) {}
    private static Hold aim(ServerPlayer p) {
        Vec3 eye = p.getEyePosition();
        boolean hauls = level(p) >= HAUL_AT;
        if (hauls) {
            LivingEntity foe = Targeting.livingEntityInRange(p, HAUL_RANGE, ClipContext.Fluid.NONE, t -> Casts.foe(p, t) && !TelekinesisService.isHeld(t));
            if (foe != null && foe.distanceTo(p) >= HAUL_MIN) return new Hold(foe, Casts.centre(foe), flat(p.position().subtract(foe.position())), beside(p, foe), false);
        }
        BlockHitResult hit = p.serverLevel().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(hauls ? HAUL_RANGE : HANG)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (hit.getType() != HitResult.Type.BLOCK) return null;
        Direction face = hit.getDirection();
        Vec3 normal = Vec3.atLowerCornerOf(face.getNormal()), grip = hit.getLocation();
        // Up on top of it; hanging under it; or on the face of it, with the hand at the grip.
        Vec3 dest = face == Direction.UP ? grip.add(0, .02, 0) : face == Direction.DOWN ? grip.subtract(0, p.getBbHeight() + .1, 0) : grip.add(normal.scale(p.getBbWidth() * .5 + .05)).subtract(0, 1.2, 0);
        // The floor's only somewhere to be hauled to if it's some way off.
        if (face == Direction.UP && (!hauls || dest.distanceTo(p.position()) < HAUL_MIN)) return null;
        return new Hold(null, grip, normal, dest, face != Direction.UP);
    }
    private static Vec3 beside(ServerPlayer p, LivingEntity foe) { return foe.position().add(flat(p.position().subtract(foe.position())).scale(foe.getBbWidth() * .5 + .7)); }
    private static Vec3 flat(Vec3 v) { v = new Vec3(v.x, 0, v.z); return v.lengthSqr() < 1e-5 ? new Vec3(0, 0, -1) : v.normalize(); }

    static boolean reaches(ServerPlayer p) { return !p.isPassenger() && !p.isFallFlying() && aim(p) != null; }
    static boolean grips(ServerPlayer p) {
        Hold hold = aim(p);
        FarHand h = FarHands.borrow(p, 6);
        if (hold == null || h == null) return false;
        Casts.stop(p, Floats.class);
        go(new Haul(p, h, hold));
        return true;
    }
    /** On the way, or hanging there: the other hand takes hold of the next. If there isn't one, they swing up and on. */
    static boolean next(ServerPlayer p) {
        Haul was = Casts.running(p, Haul.class);
        if (was == null || was.age < 4) return false;
        Hold hold = aim(p);
        FarHand h = FarHands.free(p);
        if (hold == null || h == null || hold.foe == null && hold.dest.distanceTo(p.position()) < 1.5) { was.vaults(); return true; }
        h.busy(FarHand.Doing.AWAY, null, null, 6);
        was.stop();
        go(new Haul(p, h, hold));
        return true;
    }
    /** Shove, hanging there: off it. */
    static boolean lets(ServerPlayer p) {
        Haul was = Casts.running(p, Haul.class);
        if (was == null || was.age < 3 || Press.held(p, Move.GRIP.key)) return false;
        was.vaults();
        return true;
    }
    public static boolean hauling(ServerPlayer p) { return Casts.running(p, Haul.class) != null; }
    public static boolean hanging(ServerPlayer p) { Haul h = Casts.running(p, Haul.class); return h != null && h.hung > 0; }

    private static final class Haul extends Out {
        final FarHand hand; final Hold to; final int limit; int hung; boolean vaulted;
        Haul(ServerPlayer p, FarHand hand, Hold to) { super(p); this.hand = hand; this.to = to; limit = haulTicks(to.dest.distanceTo(p.position())); }
        private Vec3 grip() { return to.foe != null ? Casts.centre(to.foe) : to.grip; }
        private void draws(double phase) { show(p, Piece.KINETIC_HAUL, grip(), grip().add(to.normal), phase, to.foe != null ? to.foe : p); }
        @Override protected void open() {
            pose(p, ArmPose.FAR_HAUL, 14);
            draws(1);
            sound(p, p.position(), SoundEvents.BREEZE_CHARGE, .7F, .9F);
            sound(p, to.grip, SoundEvents.ARMOR_EQUIP_CHAIN.value(), .7F, .7F);
        }
        @Override protected boolean tick() {
            if (to.foe != null && (!to.foe.isAlive() || to.foe.level() != level) || p.isPassenger()) return false;
            FarHands.keeps(hand);
            p.resetFallDistance();
            if (hung > 0) {
                hung++;
                if (p.isShiftKeyDown() && hung > 4 || hung > HANGS_FOR || hung % 10 == 0 && !OverexertionService.drain(p, 1)) return false;
                stays();
                if (hung % 10 == 0) { draws(1); pose(p, ArmPose.FAR_HANG, 14); }
                return true;
            }
            Vec3 dest = to.foe != null ? beside(p, to.foe) : to.dest, way = dest.subtract(p.position());
            boolean there = to.foe != null ? p.distanceTo(to.foe) - to.foe.getBbWidth() * .5 <= HAUL_STRIKE_REACH : way.length() <= HAUL_ARRIVE;
            if (there || age > limit) return arrives(there);
            // Onto the top of something, the feet go up over the lip instead of into the side of it.
            double across = Math.hypot(way.x, way.z);
            if (to.foe == null && !to.hangs && across > .6) way = way.add(0, Math.min(1.5, across * .4), 0);
            TelekinesisService.setVelocity(p, way.normalize().scale(Math.min(haulSpeed(age), way.length())).add(0, .08, 0));
            if (age % 10 == 0) { draws(1); pose(p, ArmPose.FAR_HAUL, 14); }
            return true;
        }
        private boolean arrives(boolean there) {
            if (to.foe != null) {
                TelekinesisService.setVelocity(p, flat(p.position().subtract(to.foe.position())).scale(.25).add(0, .2, 0));
                if (there && Casts.foe(p, to.foe)) {
                    // They get there with a palm.
                    float damage = HAUL_DAMAGE + tier(p);
                    Vec3 on = flat(to.foe.position().subtract(p.position()));
                    StyleHits.hurt(p, to.foe, damage);
                    if (to.foe.isAlive() && !Casts.boss(to.foe)) Flung.body(p, to.foe, on.scale(1.1).add(0, .35, 0), damage);
                    Flung.impact(level, Casts.centre(to.foe).subtract(on.scale(to.foe.getBbWidth() * .5)), on.reverse(), Math.max(1, to.foe.getBbWidth() * 1.4));
                    pose(p, ArmPose.FAR_PALM, 12);
                    sound(p, to.foe.position(), SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1, .8F);
                }
                return false;
            }
            if (there && to.hangs) { hung = 1; stays(); draws(1); pose(p, ArmPose.FAR_HANG, 14); sound(p, to.grip, SoundEvents.ANVIL_STEP, .7F, 1.2F); return true; }
            TelekinesisService.setVelocity(p, Vec3.ZERO);
            return false;
        }
        /** Held still: the client would fall between one of these and the next if it weren't told every tick. */
        private void stays() { p.setDeltaMovement(Vec3.ZERO); p.hurtMarked = true; p.connection.send(new ClientboundSetEntityMotionPacket(p)); }
        void vaults() {
            vaulted = true;
            stop();
            Vec3 on = flat(p.getLookAngle());
            push(p, on.scale(.42).add(0, .62, 0));
            show(p, Piece.KINETIC_STEP, p.position(), p.position().add(on), 1, p);
            pose(p, ArmPose.FAR_JUMP, 12);
            sound(p, p.position(), SoundEvents.BREEZE_JUMP, .8F, 1.2F);
        }
        @Override protected void end() {
            draws(2);
            hand.freeAt = hand.now();
            if (!p.isAlive()) return;
            p.resetFallDistance();
            p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, vaulted ? 30 : 40, 0, false, false));
        }
    }

    // ---- Sit Down
    /** The boat they're steering, if both hands could go under it. */
    static Boat boat(ServerPlayer p) { return level(p) >= SIT_AT && p.getVehicle() instanceof Boat boat && boat.getControllingPassenger() == p ? boat : null; }
    public static boolean sits(ServerPlayer p) { return Casts.running(p, Sits.class) != null; }
    static boolean sitsDown(ServerPlayer p) {
        Sits was = Casts.running(p, Sits.class);
        if (was != null) { was.stop(); return true; }
        Boat boat = boat(p);
        boolean free = KineticSkills.has(p, KineticSkills.LOOK_NO_HANDS);
        if (boat == null || !free && !FarHands.borrow(p, 2, 6)) return false;
        go(new Sits(p, boat, free));
        return true;
    }
    static final class Sits extends Out {
        final Boat boat; final boolean free;
        Sits(ServerPlayer p, Boat boat, boolean free) { super(p); this.boat = boat; this.free = free; }
        @Override protected void open() {
            TelekinesisService.floats(boat, true);
            pose(p, ArmPose.FAR_SIT, 16);
            show(p, Piece.KINETIC_SEDAN, boat.position(), boat.position().add(0, 1, 0), free ? 0 : 1, boat);
            sound(p, boat.position(), SoundEvents.BREEZE_CHARGE, 1, .6F);
            say(p, "telekinesis.heroesevolved.sit_down");
        }
        @Override protected boolean tick() {
            if (!boat.isAlive() || p.getVehicle() != boat || boat.level() != level) return false;
            if (!free) { int n = 0; for (FarHand h : FarHands.of(p)) if (n < 2 && h.empty() && (h.free() || h.doing == FarHand.Doing.AWAY)) { FarHands.keeps(h); n++; } if (n < 2) return false; }
            if (age % 10 == 0 && !OverexertionService.drain(p, SITTING * .5)) return false;
            // The way the boat points, and up or down as they look; it's never quite still.
            float pitch = p.getXRot();
            Vec3 way = Vec3.directionFromRotation(0, boat.getYRot());
            double on = p.zza > 0 ? SAILS : p.zza < 0 ? -SAILS * .4 : 0, up = p.zza == 0 ? 0 : -Mth.clamp(pitch / 60, -1, 1) * SAILS * .8;
            if (age < 10) up = Math.max(up, .16);
            else if (up < 0 && !level.noCollision(boat, boat.getBoundingBox().move(0, -.6, 0))) up = 0;
            up += Math.sin(age * .15) * .012;
            Vec3 was = boat.getDeltaMovement(), by = was.lerp(way.scale(on).add(0, up, 0), .35);
            boat.setDeltaMovement(by);
            boat.hurtMarked = true;
            // It's the one who's steering it that says where it is, so they have to be told.
            p.connection.send(new ClientboundSetEntityMotionPacket(boat));
            for (Entity rider : boat.getIndirectPassengers()) rider.resetFallDistance();
            boat.resetFallDistance();
            for (LivingEntity t : StyleHits.foes(p, boat.position().add(way.scale(1.4)).add(0, .4, 0), 1.6)) if (on > 0 && !boat.hasIndirectPassenger(t) && t.invulnerableTime <= 10) { StyleHits.hurt(p, t, 3 + tier(p) * .5F); StyleHits.shove(t, way.scale(1).add(0, .35, 0)); }
            if (age % 10 == 0) { show(p, Piece.KINETIC_SEDAN, boat.position(), boat.position().add(0, 1, 0), free ? 0 : 1, boat); pose(p, ArmPose.FAR_SIT, 15); }
            return true;
        }
        @Override protected void end() {
            if (!boat.isRemoved()) { TelekinesisService.floats(boat, false); boat.resetFallDistance(); }
            for (FarHand h : FarHands.of(p)) if (h.empty() && h.doing == FarHand.Doing.AWAY) h.freeAt = h.now();
            for (Entity rider : boat.getIndirectPassengers()) if (rider instanceof LivingEntity t) t.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 80, 0, false, false));
            StyleMotion.cushion(p, 100);
        }
    }

    // ---- Caught
    private static final Map<UUID, Long> CATCHES = new HashMap<>();
    static boolean ready(ServerPlayer p) { return CATCHES.getOrDefault(p.getUUID(), -100000L) + CATCH_COOLDOWN <= p.serverLevel().getGameTime(); }
    /** Soft Landing, among these (the tests give their own, since they aren't in the level's list). */
    static boolean catchFall(LivingEntity fallen, float distance, List<ServerPlayer> catchers) {
        if (distance < CATCH_FALL) return false;
        for (ServerPlayer by : catchers) {
            if (!mine(by) || !KineticSkills.has(by, KineticSkills.SOFT_LANDING) || by != fallen && (!Allies.allied(by, fallen) || !by.hasLineOfSight(fallen)) || by.distanceToSqr(fallen) > CATCH_REACH * CATCH_REACH) continue;
            FarHand h = FarHands.free(by);
            if (h == null || !ready(by)) continue;
            CATCHES.put(by.getUUID(), by.serverLevel().getGameTime());
            h.busy(FarHand.Doing.AWAY, null, null, 14);
            fallen.resetFallDistance();
            show(by, Piece.KINETIC_CUSHION, fallen.position(), fallen.position().add(0, 1, 0), handScale(fallen.getBbWidth(), fallen.getBbHeight()), fallen);
            sound(by, fallen.position(), SoundEvents.WOOL_PLACE, 1, .6F);
            return true;
        }
        return false;
    }
    static void clearCatches() { CATCHES.clear(); }
}
