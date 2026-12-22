package com.jayptucker.heroesevolved.entity;

import com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry;
import com.jayptucker.heroesevolved.heavyweight.HeftShape;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * One thing a Heavyweight has hold of ({@code heavyweight/Load}). It rides its carrier at a seat on the body, and either
 * has somebody on it (a zombie over a shoulder, a friend, a cart) or is made of blocks itself (a tree, a slab of the
 * ground), which it draws. Let go, one made of blocks flies ({@code heavyweight/Throws} moves it) until it lands. Kept
 * apart from {@link CarryAnchorEntity}, which holds one body at a time in the arms and switches it off: a load is several
 * things at once, each still hurt by what hits it. Never saved: the ground it came from fills back by itself.
 */
public final class HeftEntity extends Entity {
    /** Held on the body; flying free; swung round at arm's length; rolling along the ground; going over from its foot, the way it faces; pushed into a foe's arms. */
    public static final int HELD = 0, THROWN = 1, SWUNG = 2, ROLLED = 3, TOPPLED = 4, GIVEN = 5;

    private static final EntityDataAccessor<CompoundTag> SHAPE = SynchedEntityData.defineId(HeftEntity.class, EntityDataSerializers.COMPOUND_TAG);
    private static final EntityDataAccessor<Integer> CARRIER = SynchedEntityData.defineId(HeftEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CARGO = SynchedEntityData.defineId(HeftEntity.class, EntityDataSerializers.INT);
    /** The seat in the low 3 bits, the mode in the next 3, then the weight. */
    private static final EntityDataAccessor<Integer> HOW = SynchedEntityData.defineId(HeftEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> HALF = SynchedEntityData.defineId(HeftEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> STACKED = SynchedEntityData.defineId(HeftEntity.class, EntityDataSerializers.FLOAT);
    /** Where its middle lay when it was taken hold of, from the carrier's feet. */
    private static final EntityDataAccessor<Vector3f> FROM = SynchedEntityData.defineId(HeftEntity.class, EntityDataSerializers.VECTOR3);
    /** The world's clock when this mode began. */
    private static final EntityDataAccessor<Integer> SINCE = SynchedEntityData.defineId(HeftEntity.class, EntityDataSerializers.INT);

    private HeftShape shape = HeftShape.NONE;
    private Vec3 toward;
    private int steps;
    /** Which way it was last going, for how it tumbles. */
    public Vec3 heading = new Vec3(0, 0, 1);

    public HeftEntity(EntityType<? extends HeftEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder b) {
        b.define(SHAPE, new CompoundTag()); b.define(CARRIER, -1); b.define(CARGO, -1); b.define(HOW, 0);
        b.define(HALF, .5F); b.define(STACKED, 0F); b.define(FROM, new Vector3f()); b.define(SINCE, 0);
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (SHAPE.equals(key)) shape = HeftShape.load(entityData.get(SHAPE));
    }

    // ---- What it is

    public HeftShape shape() { return shape; }
    public void shape(HeftShape made) { shape = made; entityData.set(SHAPE, made.save()); }
    public int seat() { return entityData.get(HOW) & 7; }
    public int mode() { return entityData.get(HOW) >> 3 & 7; }
    public int weight() { return entityData.get(HOW) >> 6; }
    public float half() { return entityData.get(HALF); }
    public float stacked() { return entityData.get(STACKED); }
    private void how(int seat, int mode, int weight) { entityData.set(HOW, seat & 7 | (mode & 7) << 3 | weight << 6); }

    /** Puts it on {@code carrier} at {@code seat}; {@code cargo} is who sits on it, or null when it is made of blocks. */
    public void bind(LivingEntity carrier, Entity cargo, int seat, int weight, double half, double stacked, Vec3 lay) {
        entityData.set(CARRIER, carrier.getId());
        entityData.set(CARGO, cargo == null ? -1 : cargo.getId());
        entityData.set(HALF, (float) half); entityData.set(STACKED, (float) stacked);
        entityData.set(FROM, lay.subtract(carrier.position()).toVector3f());
        entityData.set(SINCE, (int) level().getGameTime());
        how(seat, HELD, weight);
    }
    /** Moves it to another seat, from where it is. */
    public void reseat(int seat, double stacked) {
        if (seat == seat() && Math.abs(stacked - stacked()) < .01) return;
        Entity carrier = getVehicle();
        if (carrier != null) entityData.set(FROM, middle(1).subtract(carrier.position()).toVector3f());
        entityData.set(STACKED, (float) stacked);
        entityData.set(SINCE, (int) level().getGameTime());
        how(seat, mode(), weight());
    }
    public void mode(int mode) { how(seat(), mode, weight()); entityData.set(SINCE, (int) level().getGameTime()); }
    /** Ticks since it was taken up, moved or let go. */
    public float age(float partial) { return Math.max(0, (int) level().getGameTime() - entityData.get(SINCE) + partial); }

    public LivingEntity carrier() { return getVehicle() instanceof LivingEntity body ? body : null; }

    /** Its middle, this frame: on its way up from where it lay, or at its seat on a body as it is drawn now. */
    public Vec3 middle(float partial) {
        LivingEntity carrier = carrier();
        if (carrier == null) return getPosition(partial).add(0, half(), 0);
        Vec3 feet = carrier.getPosition(partial);
        if (mode() == SWUNG) return HeavyweightGeometry.swung(feet, net.minecraft.util.Mth.rotLerp(partial, carrier.yRotO, carrier.getYRot()), age(partial), 2.1 + half());
        Vec3 seat = HeavyweightGeometry.seat(carrier, feet, partial, seat(), half(), stacked());
        double k = age(partial) / HeavyweightGeometry.RISES;
        if (k >= 1) return seat;
        Vec3 from = feet.add(new Vec3(entityData.get(FROM)));
        return HeavyweightGeometry.rise(from, seat, Vec3.directionFromRotation(0, carrier.getViewYRot(partial)), k);
    }
    /** How far up it is, 0 lying where it was to 1 home. */
    public float risen(float partial) { return Math.min(1, age(partial) / HeavyweightGeometry.RISES); }

    // ---- Riding

    @Override public Vec3 getVehicleAttachmentPoint(Entity vehicle) {
        return vehicle.getPassengerRidingPosition(this).subtract(middle(1).subtract(0, half(), 0));
    }
    @Override protected void positionRider(Entity passenger, MoveFunction move) {
        if (hasPassenger(passenger)) move.accept(passenger, getX(), getY() + half() - passenger.getBbHeight() / 2, getZ());
    }
    @Override protected boolean canAddPassenger(Entity passenger) { return getPassengers().isEmpty(); }
    @Override public LivingEntity getControllingPassenger() { return null; }
    /** Folded over a shoulder or astride one: vanilla bends their legs at the hips. */
    @Override public boolean shouldRiderSit() { return seat() != HeavyweightGeometry.OVER && seat() != HeavyweightGeometry.UNDER; }
    @Override public Vec3 getDismountLocationForPassenger(LivingEntity passenger) { return passenger.position(); }

    @Override public void tick() {
        super.tick();
        // Whoever is under a load turns with it, so it never swings away from the shoulder it is drawn on.
        if (getVehicle() instanceof LivingEntity under) under.yBodyRot = under.getYRot();
        if (level().isClientSide) {
            if (mode() == HELD || mode() == SWUNG || mode() == GIVEN) links();
            if (steps > 0 && toward != null && getVehicle() == null) {
                Vec3 step = toward.subtract(position()).scale(1.0 / steps--);
                if (step.lengthSqr() > 1e-6) heading = step.normalize();
                setPos(position().add(step));
            }
            return;
        }
        setDeltaMovement(Vec3.ZERO);
        // A load with nobody under it, or a seat with nobody on it, is no load: whatever it was goes back by itself.
        if (mode() == HELD && tickCount > 2 && (!(getVehicle() instanceof ServerPlayer p) || !p.isAlive() || p.isRemoved() || p.level() != level()
                || shape.empty() && getPassengers().isEmpty())) discard();
        if (tickCount > 24000) discard();
    }
    @Override public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps) {
        toward = new Vec3(x, y, z); this.steps = 2;
        if (position().distanceToSqr(toward) > 1024) { setPos(toward); this.steps = 0; }
    }
    /** Passenger packets can arrive before either body does: tried again until both are here, as {@link CarryAnchorEntity} does. */
    private void links() {
        Entity owner = level().getEntity(entityData.get(CARRIER)), held = level().getEntity(entityData.get(CARGO));
        if (owner == null || owner.isRemoved()) return;
        boolean linked = false;
        if (getVehicle() == null) linked = startRiding(owner, true);
        if (getVehicle() != owner) return;
        if (held != null && !held.isRemoved() && held.getVehicle() == null) linked |= held.startRiding(this, true);
        if (linked) { owner.positionRider(this); if (held != null) positionRider(held); }
    }
    /** Lets go on both sides: the client must not take hold of it again. */
    public void loosen() { entityData.set(CARRIER, -1); entityData.set(CARGO, -1); }

    @Override public AABB getBoundingBoxForCulling() {
        double r = Math.max(1, shape.reach() + .5);
        return getBoundingBox().inflate(r);
    }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 128 * 128; }
    @Override protected void readAdditionalSaveData(CompoundTag tag) {}
    @Override protected void addAdditionalSaveData(CompoundTag tag) {}
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
    @Override public boolean isPickable() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override public boolean canBeCollidedWith() { return false; }
    @Override public boolean shouldBeSaved() { return false; }
}
