package com.jayptucker.heroesevolved.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** An invisible passenger of the carrier, and vehicle of the held entity. */
public final class CarryAnchorEntity extends Entity {
    private static final EntityDataAccessor<Float> CARGO_WIDTH = SynchedEntityData.defineId(
            CarryAnchorEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> CARGO_HEIGHT = SynchedEntityData.defineId(
            CarryAnchorEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> CARGO_EYE = SynchedEntityData.defineId(
            CarryAnchorEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Byte> HOLD = SynchedEntityData.defineId(
            CarryAnchorEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Integer> CARRIER_ID = SynchedEntityData.defineId(
            CarryAnchorEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CARGO_ID = SynchedEntityData.defineId(
            CarryAnchorEntity.class, EntityDataSerializers.INT);

    public CarryAnchorEntity(EntityType<? extends CarryAnchorEntity> entityType, Level level) {
        super(entityType, level);
        noPhysics = true;
        setNoGravity(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(CARGO_WIDTH, .6F);
        builder.define(CARGO_HEIGHT, 1.8F);
        builder.define(CARGO_EYE, 1.62F);
        builder.define(HOLD, (byte) CarryGeometry.Hold.ARMS.ordinal());
        builder.define(CARRIER_ID, -1);
        builder.define(CARGO_ID, -1);
    }

    public void bind(Entity carrier, Entity held) { bind(carrier, held, CarryGeometry.hold(held)); }

    /** As {@link #bind(Entity, Entity)}, with the hold chosen by the carrier (the Dragon's talons). */
    public void bind(Entity carrier, Entity held, CarryGeometry.Hold hold) {
        entityData.set(CARRIER_ID, carrier.getId());
        entityData.set(CARGO_ID, held.getId());
        entityData.set(CARGO_WIDTH, held.getBbWidth());
        entityData.set(CARGO_HEIGHT, held.getBbHeight());
        entityData.set(CARGO_EYE, held.getEyeHeight());
        entityData.set(HOLD, (byte) hold.ordinal());
    }

    /** How the cargo is held: decided once on the server at pickup, so every side draws it the same way. */
    public CarryGeometry.Hold hold() {
        CarryGeometry.Hold[] holds = CarryGeometry.Hold.values();
        return holds[Math.floorMod(entityData.get(HOLD), holds.length)];
    }

    public Entity carrier() { return getVehicle(); }

    public Vec3 seatPosition(Entity carrier) {
        Entity held = getFirstPassenger();
        CarryGeometry.Hold hold = hold();
        double width = held == null ? entityData.get(CARGO_WIDTH) : held.getBbWidth();
        double height = held == null ? entityData.get(CARGO_HEIGHT) : held.getBbHeight();
        double eye = held == null ? entityData.get(CARGO_EYE) : held.getEyeHeight();
        return CarryGeometry.position(carrier, hold, width, height, eye);
    }

    @Override
    public Vec3 getVehicleAttachmentPoint(Entity vehicle) {
        // Vanilla places passengers at vehicleSeat - attachment. Cancel its default
        // overhead player seat and substitute the shared, locally derived side slot.
        return vehicle.getPassengerRidingPosition(this).subtract(seatPosition(vehicle));
    }

    @Override
    protected void positionRider(Entity passenger, MoveFunction moveFunction) {
        if (hasPassenger(passenger)) moveFunction.accept(passenger, getX(), getY(), getZ());
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) { return getPassengers().isEmpty(); }

    @Override
    public LivingEntity getControllingPassenger() { return null; }

    /** A person carried in the arms sits in them: vanilla folds their legs at the hips. */
    @Override
    public boolean shouldRiderSit() { return hold() == CarryGeometry.Hold.ARMS; }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity passenger) { return position(); }

    @Override
    public void tick() {
        super.tick();
        setDeltaMovement(Vec3.ZERO);
        if (level().isClientSide) restoreClientLinks();
        Entity owner = carrier();
        if (owner != null) setYRot(owner.getYRot());
        // Pickup constructs both links in one server tick. A short grace also
        // avoids discarding a just-spawned anchor before its passenger is linked.
        // A player carries in their arms; the End Dragon carries in its talons (SealFight's Talon Snatch).
        boolean carrier = owner instanceof ServerPlayer || hold() == CarryGeometry.Hold.TALONS && owner instanceof LivingEntity;
        if (!level().isClientSide && tickCount > 2
                && (!carrier || !owner.isAlive() || owner.isRemoved()
                    || owner.level() != level() || getPassengers().isEmpty())) discard();
    }

    private void restoreClientLinks() {
        // Passenger packets can precede either entity's spawn. Retry from the anchor's tracked IDs
        // once both endpoints exist instead of waiting for another mount change on the server.
        Entity owner = level().getEntity(entityData.get(CARRIER_ID));
        Entity held = level().getEntity(entityData.get(CARGO_ID));
        if (owner == null || held == null || owner.isRemoved() || held.isRemoved()) return;
        boolean linked = false;
        if (getVehicle() == null) linked = startRiding(owner, true);
        if (getVehicle() != owner) return;
        if (held.getVehicle() == null) linked |= held.startRiding(this, true);
        // Placed here only when a link was just made; the level places riders after each tick. Placed every tick here,
        // the held one moved before its own tick saved where it had been, so it had no step to draw between ticks and
        // its carried camera ran a tick ahead (more than the camera's two-block allowance at the End Dragon's speed).
        if (linked) { owner.positionRider(this); positionRider(held); }
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {}

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {}

    @Override
    public boolean isPickable() { return false; }

    @Override
    public boolean isPushable() { return false; }

    @Override
    public boolean canBeCollidedWith() { return false; }

    @Override
    public boolean shouldBeSaved() { return false; }
}
