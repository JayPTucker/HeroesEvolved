package com.jayptucker.heroesevolved.dungeon;

import com.jayptucker.heroesevolved.combat.BossGear;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * One of the four coils round the Navigator's hold: while any is lit, most of every blow slides off her. A creature, so
 * whatever hits creatures hits it; plain weapons do less than a power, as with any boss's lock ({@link BossLocks}).
 * Broken, it stands dark on its pad and may light again. Drawn by {@code FreighterArt}.
 */
public final class CoilEntity extends Monster implements BossLocks.Lockable {
    private static final EntityDataAccessor<Boolean> LIT = SynchedEntityData.defineId(CoilEntity.class, EntityDataSerializers.BOOLEAN);
    static final float HEALTH = 26;
    NavigatorEntity keeper;
    /** The coils this client can see, for the art. */
    private static final java.util.Set<CoilEntity> CLIENT = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());
    public static java.util.Set<CoilEntity> client() { CLIENT.removeIf(net.minecraft.world.entity.Entity::isRemoved); return CLIENT; }
    private Vec3 stands;

    public CoilEntity(EntityType<? extends CoilEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setPersistenceRequired();
        xpReward = 0;
    }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.MOVEMENT_SPEED, 0);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { super.defineSynchedData(b); b.define(LIT, true); }
    @Override protected void registerGoals() {}
    /** (Gone, they would go on shielding her: only a broken one is dark.) */
    @Override protected boolean shouldDespawnInPeaceful() { return false; }

    static CoilEntity stand(NavigatorEntity keeper, Vec3 at, float scale) {
        CoilEntity coil = com.jayptucker.heroesevolved.registry.ModEntities.FREIGHTER_COIL.get().create(keeper.level());
        if (coil == null) return null;
        coil.keeper = keeper;
        coil.stands = at;
        coil.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH * scale);
        coil.setHealth(coil.getMaxHealth());
        coil.moveTo(at.x, at.y, at.z, 0, 0);
        keeper.level().addFreshEntity(coil);
        return coil;
    }

    public boolean lit() { return entityData.get(LIT); }
    void light() {
        if (lit()) return;
        setHealth(getMaxHealth());
        entityData.set(LIT, true);
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.BEACON_ACTIVATE, SoundSource.HOSTILE, 1.6F, 1.4F);
    }

    @Override public void tick() {
        super.tick();
        setDeltaMovement(Vec3.ZERO);
        if (level().isClientSide) { CLIENT.add(this); return; }
        if (keeper == null || keeper.isRemoved()) { discard(); return; }
        if (stands != null && position().distanceToSqr(stands) > 1e-4) setPos(stands);
    }
    @Override public boolean isPushable() { return false; }
    @Override protected void pushEntities() {}
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override protected SoundEvent getAmbientSound() { return null; }
    @Override public boolean isInvulnerableTo(DamageSource source) {
        return source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING) || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.CRAMMING)
                || super.isInvulnerableTo(source);
    }

    // ---------------------------------------------------------------- the lock
    @Override public BossLocks.Lock lock() { return lit() ? BossLocks.Lock.SHIELD : null; }
    @Override public Vec3 aimPoint() { return getBoundingBox().getCenter(); }
    @Override public void answered(ServerPlayer player, BossLocks.Key key) {
        if (lit()) take(getMaxHealth() * (key.strong() ? BossLocks.STRONG_AIMED : BossLocks.GOOD_AIMED), player);
    }
    @Override public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || !Float.isFinite(amount) || amount <= 0 || !lit()) return false;
        if (BossGear.unstoppable(source)) { take(getMaxHealth() * 2, null); return true; }
        if (isInvulnerableTo(source)) return false;
        float factor = BossLocks.hitFactor(source, BossLocks.Lock.SHIELD);
        if (factor <= 0) return false;
        take(Math.min(amount * factor, getMaxHealth() * .6F), source.getEntity() instanceof ServerPlayer p ? p : null);
        return true;
    }
    /** Out at once, whatever it had left, and she isn't told: whoever burst it sees to her ({@link NavigatorEntity#trueBlue}). */
    void bursts(ServerPlayer by) {
        if (!lit()) return;
        entityData.set(LIT, false);
        SetPiecePayload.sendSeeded((ServerLevel) level(), Piece.COIL_HIT, aimPoint(), aimPoint(), 1.6F, this, 0, 1);
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.HOSTILE, 1.4F, 1.3F);
    }
    private void take(float amount, ServerPlayer by) {
        if (keeper != null && keeper.waiting()) return;
        float left = getHealth() - amount;
        ServerLevel level = (ServerLevel) level();
        SetPiecePayload.sendSeeded(level, Piece.COIL_HIT, aimPoint(), aimPoint(), left > 0 ? .5F : 1.6F, this, 0, left > 0 ? 0 : 1);
        if (left > 0) {
            setHealth(left);
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.COPPER_BULB_BREAK, SoundSource.HOSTILE, 1.4F, .6F + .5F * left / getMaxHealth());
            return;
        }
        entityData.set(LIT, false);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.LIGHTNING_BOLT_IMPACT, SoundSource.HOSTILE, 1.4F, 1.3F);
        if (keeper != null) keeper.coilBroke(this, by);
    }
}
