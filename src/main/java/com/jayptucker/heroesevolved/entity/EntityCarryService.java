package com.jayptucker.heroesevolved.entity;

import com.jayptucker.heroesevolved.newpower.Lent;
import com.jayptucker.heroesevolved.ability.service.PowerRules;
import com.jayptucker.heroesevolved.registry.ModEntities;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.portal.DimensionTransition;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;

/** Carrier -> anchor -> cargo is one vanilla riding graph, predicted identically on both clients. */
public final class EntityCarryService {
    private static final String RECOVERY_TAG = "heroesevolved_carry_original";
    private static final double MAX_REACH = 7;
    /** Sneak + use reach; Skyhook passes the longer {@link #MAX_REACH} and with it the overhead lift. */
    public static final double ORDINARY_REACH = 4;
    private static final Map<UUID, Carry> CARRIES = new HashMap<>();
    private static final Map<UUID, UUID> CARRIERS_BY_CARGO = new HashMap<>();

    private EntityCarryService() {}

    public static boolean canPickUp(ServerPlayer player, Entity target, double reach) {
        return canPickUp(player, target, reach, reach > ORDINARY_REACH);
    }

    /**
     * Ordinary hands carry anything about your own size or smaller; {@code lift} (Flight's Skyhook)
     * also raises bigger things overhead. Bosses are never carried.
     */
    public static boolean canPickUp(ServerPlayer player, Entity target, double reach, boolean lift) {
        return canPickUp(player, target, reach, lift, true);
    }

    /**
     * A scene's own lift (the Last Day's people dug out of the rubble): an ordinary pickup within reach, but someone lying
     * at your feet among the stones needn't be in clear sight of your eyes.
     */
    public static boolean pickUpBeside(ServerPlayer player, Entity target) {
        if (target == null) return false;
        recover(target);
        if (!canPickUp(player, target, ORDINARY_REACH, false, false)) return false;
        return attach(player, target);
    }

    private static boolean canPickUp(ServerPlayer player, Entity target, double reach, boolean lift, boolean sight) {
        if (target == null || !CarryGeometry.liftable(target, lift) || target.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES)
                || target instanceof com.jayptucker.heroesevolved.story.sylar.SylarEntity
                || target instanceof com.jayptucker.heroesevolved.story.sylar.ClockworkCharge charge && charge.collar()) return false;
        if (target == player || !Double.isFinite(reach) || reach <= 0
                || !player.isAlive() || player.isRemoved() || player.isSpectator() || player.isSleeping()
                || PowerRules.immobilized(player) || player.isPassenger() || !player.getPassengers().isEmpty()
                || target.level() != player.level() || !target.isAlive() || target.isRemoved() || target.isSpectator()
                || target instanceof CarryAnchorEntity || target.isPassenger() || !target.getPassengers().isEmpty()
                || CARRIES.containsKey(target.getUUID()) || CARRIERS_BY_CARGO.containsKey(player.getUUID())
                || isCarrying(player) || CARRIERS_BY_CARGO.containsKey(target.getUUID())
                // Out of the body in a vision, a viber touches nothing there (Trello #278), and lifts nothing either.
                || com.jayptucker.heroesevolved.vibe.VibeVisions.ghost(player)
                || belongsElsewhere(player, target)) return false;
        Vec3 center = target.getBoundingBox().getCenter();
        double range = Math.min(reach, MAX_REACH);
        if (player.getEyePosition().distanceToSqr(center) > range * range) return false;
        return CarryGeometry.fits(player, target, CarryGeometry.position(player, target))
                && (!sight || player.serverLevel().clip(new ClipContext(player.getEyePosition(), center,
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS);
    }

    /**
     * Someone's creature this player may not walk off with. A pet or a tamed horse goes only with its owner. An animal
     * (farm, water or ambient: anything a farm or a claim keeps) stays where the player may not interact: spawn
     * protection, the world border, and any claim mod that answers {@code Level.mayInteract}. The sneak-click pickup runs
     * before other mods see the click (events/EntityCarryEvents), so this is the protection it gets.
     */
    public static boolean belongsElsewhere(ServerPlayer player, Entity target) {
        if (target instanceof net.minecraft.world.entity.OwnableEntity owned && owned.getOwnerUUID() != null
                && !owned.getOwnerUUID().equals(player.getUUID())) return true;
        boolean property = target instanceof net.minecraft.world.entity.animal.Animal
                || target instanceof net.minecraft.world.entity.animal.WaterAnimal
                || target instanceof net.minecraft.world.entity.ambient.AmbientCreature
                || target instanceof net.minecraft.world.entity.OwnableEntity;
        if (!property) return false;
        net.minecraft.core.BlockPos at = target.blockPosition();
        ServerLevel level = player.serverLevel();
        return !level.getWorldBorder().isWithinBounds(at) || !level.mayInteract(player, at);
    }

    /** Skyhook uses the full seven-block reach; ordinary interaction supplies its shorter reach. */
    public static boolean pickUp(ServerPlayer player, Entity target) { return pickUp(player, target, MAX_REACH); }

    public static boolean pickUp(ServerPlayer player, Entity target, double reach) {
        if (target == null) return false;
        recover(target);
        if (!canPickUp(player, target, reach)) return false;
        return attach(player, target);
    }

    private static boolean attach(ServerPlayer player, Entity target) {
        active(player.getUUID());
        Vec3 seat = CarryGeometry.position(player, target);
        CarryAnchorEntity anchor = new CarryAnchorEntity(ModEntities.CARRY_ANCHOR.get(), player.serverLevel());
        anchor.bind(player, target);
        anchor.setPos(seat);
        anchor.setYRot(player.getYRot());
        if (!player.serverLevel().addFreshEntity(anchor)) return false;
        if (!anchor.startRiding(player, true)) {
            anchor.discard();
            return false;
        }
        Original original = Original.capture(target);
        original.store(target);
        hold(target);
        if (!target.startRiding(anchor, true)) {
            original.restore(target);
            target.getPersistentData().remove(RECOVERY_TAG);
            anchor.stopRiding();
            anchor.discard();
            return false;
        }
        Carry carry = new Carry(player, target, anchor, original, player.serverLevel(), target.position());
        CARRIES.put(player.getUUID(), carry);
        CARRIERS_BY_CARGO.put(target.getUUID(), player.getUUID());
        position(carry);
        return true;
    }

    public static boolean isCarrying(ServerPlayer player) {
        return holding(player.getUUID()) != null;
    }

    public static boolean isBeingCarried(Entity entity) {
        return carrierOf(entity) != null;
    }

    /** Who has {@code entity} in their arms, or null. */
    public static ServerPlayer carrierOf(Entity entity) {
        UUID carrier = CARRIERS_BY_CARGO.get(entity.getUUID());
        Carry carry = carrier == null ? null : holding(carrier);
        return carry != null && carry.cargo == entity ? carry.carrier : null;
    }

    public static void tick(ServerPlayer player) {
        Carry carry = active(player.getUUID());
        if (carry == null) return;
        if (PowerRules.immobilized(player)) {
            releaseCarry(carry, carry.lastSafe, Vec3.ZERO, true);
            return;
        }
        Vec3 seat = carry.anchor.seatPosition(player);
        if (!CarryGeometry.fits(player, carry.anchor.hold(), carry.cargo.getBbWidth(), carry.cargo.getBbHeight(), seat)) {
            // An oversized passenger must not be dragged into a solid ceiling or narrow tunnel.
            releaseCarry(carry, carry.lastSafe, Vec3.ZERO, true);
            return;
        }
        hold(carry.cargo);
        position(carry);
        // Cargo in the arms is drawn above its real position, so remember a spot it can stand in instead.
        Vec3 release = CarryGeometry.releasePoint(player, carry.cargo);
        if (safe(carry.cargo, release)) carry.lastSafe = release;
        else if (safe(carry.cargo, carry.cargo.position())) carry.lastSafe = carry.cargo.position();
    }

    /** A high-speed move has to clear the entire overhead load as well as the carrier. */
    public static boolean canTravelTo(ServerPlayer player, Vec3 destination) {
        Carry carry = CARRIES.get(player.getUUID());
        if (carry == null || carry.anchor.hold() != CarryGeometry.Hold.OVERHEAD || !valid(carry)) return true;
        Vec3 seat = carry.anchor.seatPosition(player).add(destination.subtract(player.position()));
        return safe(carry.cargo, seat);
    }

    /** Moves a carrier at a checked portal exit, keeping the cargo and its original flags together. */
    public static boolean travelWithCargo(ServerPlayer player, ServerLevel level, Vec3 at, float yaw,
                                          BooleanSupplier moveCarrier) {
        Carry carry = active(player.getUUID());
        if (carry == null) return moveCarrier.getAsBoolean();
        Entity cargo = carry.cargo;
        var height = player.getDimensions(net.minecraft.world.entity.Pose.STANDING).height();
        Vec3 offset = CarryGeometry.seat(carry.anchor.hold(), player.getBbWidth(), height,
                cargo.getBbWidth(), cargo.getBbHeight(), cargo.getEyeHeight(), CarryGeometry.side(player));
        Vec3 seat = at.add(CarryGeometry.rotate(offset, yaw));
        if (carry.anchor.hold() == CarryGeometry.Hold.OVERHEAD
                && !CarryGeometry.clear(level, player, cargo.getBbWidth(), cargo.getBbHeight(), seat)) return false;

        if (level == carry.level) {
            if (!moveCarrier.getAsBoolean()) return false;
            position(carry);
            carry.lastSafe = releasePosition(cargo, CarryGeometry.releasePoint(player, cargo), at);
            return true;
        }

        if (!cargo.canChangeDimensions(carry.level, level)) return false;
        // Vanilla removes the old passenger graph during dimension changes. Restore the cargo's flags before it
        // transfers, so the destination's entity-join recovery cannot pick up a stale carry.
        releaseCarry(carry, currentSeat(carry), Vec3.ZERO, false);
        if (!moveCarrier.getAsBoolean()) {
            attach(player, cargo);
            return false;
        }
        Entity transferred = cargo.changeDimension(new DimensionTransition(level, seat, Vec3.ZERO,
                cargo.getYRot(), cargo.getXRot(), DimensionTransition.DO_NOTHING));
        if (transferred != null) {
            carry.original.restore(transferred);
            if (!attach(player, transferred)) {
                teleport(transferred, releasePosition(transferred, CarryGeometry.releasePoint(player, transferred), at));
            }
        }
        return true;
    }

    /** Invalid placement does not change either mount link, protection or ownership. */
    public static boolean setDown(ServerPlayer player, Vec3 destination) {
        Carry carry = active(player.getUUID());
        if (carry == null || !finite(destination) || player.position().distanceToSqr(destination) > 8 * 8
                || !safe(carry.cargo, destination)
                || !carry.level.noCollision(carry.cargo, CarryGeometry.box(carry.cargo, destination))) return false;
        Vec3 from = carry.cargo.getBoundingBox().getCenter();
        Vec3 to = destination.add(0, carry.cargo.getBbHeight() * .5, 0);
        if (carry.level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, carry.cargo)).getType() != HitResult.Type.MISS) return false;
        releaseCarry(carry, destination, Vec3.ZERO, false);
        return true;
    }

    /** Ends both roles, so disconnecting or changing dimension while held cannot strand a partner. */
    public static void release(ServerPlayer player) { releaseEntity(player); }

    public static void releaseEntity(Entity entity) {
        Carry own = CARRIES.get(entity.getUUID());
        if (own != null) releaseCarry(own, currentSeat(own), Vec3.ZERO, true);
        UUID owner = CARRIERS_BY_CARGO.get(entity.getUUID());
        Carry held = owner == null ? null : CARRIES.get(owner);
        if (held != null) releaseCarry(held, currentSeat(held), Vec3.ZERO, true);
        recover(entity);
    }

    public static Entity hurl(ServerPlayer player, Vec3 velocity) {
        Carry carry = active(player.getUUID());
        if (carry == null || !finite(velocity)) return null;
        Entity cargo = carry.cargo;
        Vec3 bounded = velocity.lengthSqr() > 3.8 * 3.8 ? velocity.normalize().scale(3.8) : velocity;
        Vec3 origin = bounded.lengthSqr() > 0 && carry.anchor.hold() == CarryGeometry.Hold.OVERHEAD
                ? carry.anchor.seatPosition(player) : currentSeat(carry);
        releaseCarry(carry, origin, bounded, false);
        return cargo;
    }

    /** Release before world/player saving: temporary anchors intentionally have no disk representation. */
    public static void releaseAll() {
        for (Carry carry : List.copyOf(CARRIES.values()))
            releaseCarry(carry, currentSeat(carry), Vec3.ZERO, true);
        CARRIES.clear();
        CARRIERS_BY_CARGO.clear();
    }

    /** Restores originals from a saved mid-carry entity after restart or an interrupted session. */
    public static void recover(Entity entity) {
        if (entity.level().isClientSide || !entity.getPersistentData().contains(RECOVERY_TAG)) return;
        UUID owner = CARRIERS_BY_CARGO.get(entity.getUUID());
        Carry carry = owner == null ? null : CARRIES.get(owner);
        if (carry != null && carry.cargo == entity && valid(carry)) return;
        if (carry != null) releaseCarry(carry, entity.position(), Vec3.ZERO, false);
        if (!entity.getPersistentData().contains(RECOVERY_TAG)) return;
        Original.read(entity.getPersistentData().getCompound(RECOVERY_TAG)).restore(entity);
        entity.getPersistentData().remove(RECOVERY_TAG);
        if (entity.getVehicle() instanceof CarryAnchorEntity anchor) {
            entity.stopRiding();
            if (anchor.getPassengers().isEmpty()) anchor.discard();
        }
        entity.resetFallDistance();
    }

    /**
     * What they really have in their arms, and only a question: every "is this a foe" asks it, often while the world is looking through its
     * entities, and letting go then (it takes the anchor out of the world) brought the server down. The next {@link #tick} lets go.
     */
    private static Carry holding(UUID owner) {
        Carry carry = CARRIES.get(owner);
        return carry != null && valid(carry) ? carry : null;
    }

    private static Carry active(UUID owner) {
        Carry carry = CARRIES.get(owner);
        if (carry != null && !valid(carry)) {
            releaseCarry(carry, currentSeat(carry), Vec3.ZERO, true);
            return null;
        }
        return carry;
    }

    private static boolean valid(Carry carry) {
        return carry.carrier.isAlive() && !carry.carrier.isRemoved() && !carry.carrier.isSpectator()
                && !carry.carrier.isPassenger() && carry.carrier.level() == carry.level
                && carry.cargo.isAlive() && !carry.cargo.isRemoved() && carry.cargo.level() == carry.level
                && !carry.anchor.isRemoved() && carry.anchor.level() == carry.level
                && carry.anchor.getVehicle() == carry.carrier && carry.cargo.getVehicle() == carry.anchor
                && carry.anchor.getPassengers().size() == 1
                && carry.cargo.getPassengers().isEmpty();
    }

    private static void position(Carry carry) {
        // Vanilla also invokes these links while ticking passengers on both sides.
        // There are no independent anchor teleports or per-tick player correction packets.
        carry.carrier.positionRider(carry.anchor);
        carry.anchor.positionRider(carry.cargo);
        carry.anchor.setYRot(carry.carrier.getYRot());
    }

    private static Vec3 currentSeat(Carry carry) {
        if (carry.cargo.getVehicle() != carry.anchor || carry.anchor.getVehicle() != carry.carrier)
            return carry.cargo.position();
        if (carry.carrier.level() == carry.level && carry.cargo.level() == carry.level
                && !carry.carrier.isRemoved() && carry.carrier.isAlive()) {
            Vec3 release = CarryGeometry.releasePoint(carry.carrier, carry.cargo);
            if (safe(carry.cargo, release)) return release;
            Vec3 seat = carry.anchor.seatPosition(carry.carrier);
            if (safe(carry.cargo, seat)) return seat;
        }
        return carry.cargo.level() == carry.level ? carry.lastSafe : carry.cargo.position();
    }

    private static void releaseCarry(Carry carry, Vec3 preferred, Vec3 velocity, boolean cushion) {
        if (!CARRIES.remove(carry.carrier.getUUID(), carry)) return;
        CARRIERS_BY_CARGO.remove(carry.cargo.getUUID(), carry.carrier.getUUID());
        Entity cargo = carry.cargo;
        // A dismount/teleport/other mount belongs to that system. Only retire our old carry state.
        boolean movedElsewhere = cargo.getVehicle() != carry.anchor;
        Vec3 fallback = cargo.level() == carry.level ? carry.lastSafe : cargo.position();
        Vec3 destination = movedElsewhere ? cargo.position() : releasePosition(cargo, preferred, fallback);
        if (cargo.getVehicle() == carry.anchor) cargo.stopRiding();
        carry.original.restore(cargo);
        cargo.getPersistentData().remove(RECOVERY_TAG);
        carry.anchor.ejectPassengers();
        carry.anchor.stopRiding();
        carry.anchor.discard();
        if (!cargo.isRemoved() && !movedElsewhere) {
            teleport(cargo, destination);
            cargo.resetFallDistance();
            cargo.setDeltaMovement(velocity);
            cargo.hurtMarked = true;
            if (cargo instanceof ServerPlayer player) player.connection.send(new ClientboundSetEntityMotionPacket(player));
            if (cushion && cargo instanceof LivingEntity living)
                living.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 100, 0));
            // A villager carried into a town and put down there lives there now (Trello #280).
            if (cargo instanceof net.minecraft.world.entity.npc.Villager villager && carry.carrier instanceof ServerPlayer by)
                com.jayptucker.heroesevolved.village.Settlers.broughtIn(villager, by);
        }
    }

    private static Vec3 releasePosition(Entity cargo, Vec3 preferred, Vec3 lastSafe) {
        if (safe(cargo, preferred)) return preferred;
        if (safe(cargo, lastSafe)) return lastSafe;
        Vec3 origin = cargo.position();
        for (double height : new double[]{0, 1, 2, 3}) {
            for (double distance : new double[]{0, 1, 2, 3}) {
                for (int side = 0; side < (distance == 0 ? 1 : 8); side++) {
                    double angle = side * Math.PI / 4;
                    Vec3 candidate = origin.add(Math.cos(angle) * distance, height, Math.sin(angle) * distance);
                    if (safe(cargo, candidate)) return candidate;
                }
            }
        }
        // Never send non-finite coordinates or pull a dimension traveller back to the former world.
        return origin;
    }

    private static boolean safe(Entity cargo, Vec3 feet) {
        return finite(feet) && CarryGeometry.clear(cargo, cargo.getBbWidth(), cargo.getBbHeight(), feet);
    }

    private static boolean finite(Vec3 vector) {
        return vector != null && Double.isFinite(vector.x) && Double.isFinite(vector.y) && Double.isFinite(vector.z);
    }

    private static void teleport(Entity entity, Vec3 position) {
        if (entity instanceof ServerPlayer player)
            player.teleportTo(player.serverLevel(), position.x, position.y, position.z, player.getYRot(), player.getXRot());
        else entity.teleportTo(position.x, position.y, position.z);
    }

    private static void hold(Entity entity) {
        entity.setDeltaMovement(Vec3.ZERO);
        entity.resetFallDistance();
        entity.setNoGravity(true);
        entity.noPhysics = true;
        entity.setInvulnerable(true);
        if (entity instanceof Mob mob) {
            mob.getNavigation().stop();
            mob.setNoAi(true);
        }
    }

    private record Original(boolean noGravity, boolean noPhysics, boolean invulnerable, boolean noAi) {
        static Original capture(Entity entity) {
            return new Original(Lent.WEIGHT.without(entity), entity.noPhysics, entity.isInvulnerable(), Lent.WILL.without(entity));
        }
        void store(Entity entity) {
            CompoundTag tag = new CompoundTag();
            tag.putBoolean("no_gravity", noGravity);
            tag.putBoolean("no_physics", noPhysics);
            tag.putBoolean("invulnerable", invulnerable);
            tag.putBoolean("no_ai", noAi);
            entity.getPersistentData().put(RECOVERY_TAG, tag);
        }
        static Original read(CompoundTag tag) {
            return new Original(tag.getBoolean("no_gravity"), tag.getBoolean("no_physics"), tag.getBoolean("invulnerable"), tag.getBoolean("no_ai"));
        }
        void restore(Entity entity) {
            entity.setNoGravity(noGravity);
            entity.noPhysics = noPhysics;
            entity.setInvulnerable(invulnerable);
            if (entity instanceof Mob mob) mob.setNoAi(noAi);
        }
    }

    private static final class Carry {
        final ServerPlayer carrier;
        final Entity cargo;
        final CarryAnchorEntity anchor;
        final Original original;
        final ServerLevel level;
        Vec3 lastSafe;
        Carry(ServerPlayer carrier, Entity cargo, CarryAnchorEntity anchor, Original original, ServerLevel level, Vec3 lastSafe) {
            this.carrier = carrier;
            this.cargo = cargo;
            this.anchor = anchor;
            this.original = original;
            this.level = level;
            this.lastSafe = lastSafe;
        }
    }
}
