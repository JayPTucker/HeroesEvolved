package com.jayptucker.heroesevolved.turning;

import com.jayptucker.heroesevolved.amplify.Amplification;
import com.jayptucker.heroesevolved.combat.BossGear;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.registry.ModEntities;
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
 * One of the mirrors that come up out of Noonday's yard in the Director's fight ({@link NoonFight}): while any of them
 * throws its light on him, hardly anything reaches him. It is a creature so every power that hits creatures hits it, and a
 * lock target ({@link BossLocks}, the shield): plain weapons do half, a power's blows in full, a key's more, an aimed key a
 * share at once. Broken, its light swings onto him. Standing, whoever is behind one is out of the light. Drawn by {@code NoonArt}.
 */
public final class NoonMirror extends Monster implements BossLocks.Lockable {
    private static final EntityDataAccessor<Integer> INDEX = SynchedEntityData.defineId(NoonMirror.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> LEFT = SynchedEntityData.defineId(NoonMirror.class, EntityDataSerializers.FLOAT);
    private NoonFight fight;

    public NoonMirror(EntityType<? extends NoonMirror> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setPersistenceRequired();
        xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, NoonGeometry.MIRROR_HEALTH)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.MOVEMENT_SPEED, 0).add(Attributes.ARMOR, 0);
    }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { super.defineSynchedData(b); b.define(INDEX, 0); b.define(LEFT, 1F); }
    @Override protected void registerGoals() {}

    static NoonMirror raise(NoonFight fight, int index, float health) {
        NoonMirror m = ModEntities.NOON_MIRROR.get().create(fight.level);
        if (m == null) return null;
        m.fight = fight;
        m.entityData.set(INDEX, index);
        m.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        m.setHealth(health);
        Vec3 at = fight.mirrorAt(index);
        m.moveTo(at.x, at.y, at.z, 0, 0);
        fight.level.addFreshEntity(m);
        return m;
    }

    public int index() { return entityData.get(INDEX); }
    /** How much of it is left, 0 to 1: its cracks. */
    public float left() { return entityData.get(LEFT); }
    /** The middle of its glass. */
    public Vec3 glass() { return position().add(0, NoonGeometry.MIRROR_HIGH, 0); }

    @Override public void tick() {
        super.tick();
        setDeltaMovement(Vec3.ZERO);
        if (level().isClientSide) return;
        if (fight == null || !fight.owns(this)) { discard(); return; }
        Vec3 at = fight.mirrorAt(index());
        if (position().distanceToSqr(at) > 1e-4) setPos(at);
    }
    @Override public boolean isPushable() { return false; }
    @Override protected void pushEntities() {}
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean isInvulnerableTo(DamageSource source) {
        return source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING) || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.CRAMMING)
                || super.isInvulnerableTo(source);
    }
    @Override protected SoundEvent getAmbientSound() { return null; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.GLASS_HIT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.GLASS_BREAK; }

    // ---------------------------------------------------------------- the lock

    @Override public BossLocks.Lock lock() { return fight != null && fight.fighting() ? BossLocks.Lock.SHIELD : null; }
    @Override public Vec3 aimPoint() { return glass(); }
    @Override public void answered(ServerPlayer player, BossLocks.Key key) {
        if (lock() == null) return;
        float share = key.strong() ? BossLocks.STRONG_AIMED : BossLocks.GOOD_AIMED;
        if (Amplification.surged(player)) share *= BossLocks.SURGED;
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 1.4F, 1.3F);
        take(getMaxHealth() * share, player);
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || !Float.isFinite(amount) || amount <= 0) return false;
        if (BossGear.unstoppable(source)) return super.hurt(source, amount);
        if (lock() == null || isInvulnerableTo(source)) return false;
        float factor = BossLocks.hitFactor(source, BossLocks.Lock.SHIELD);
        if (factor <= 0) return false;
        take(Math.min(amount * factor, getMaxHealth() * .6F), source.getEntity() instanceof ServerPlayer p ? p : null);
        return true;
    }

    /** Takes {@code amount}; at nothing left it breaks, and its light goes where it falls. */
    void take(float amount, ServerPlayer by) {
        if (isRemoved() || fight == null) return;
        fight.struck();
        float left = getHealth() - amount;
        SetPiecePayload.send((ServerLevel) level(), Piece.NOON_CRACK, glass(), glass(), left > 0 ? 1 : 2, null);
        if (left > 0) {
            setHealth(left);
            entityData.set(LEFT, left / getMaxHealth());
            level().playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_HIT, SoundSource.HOSTILE, 1.4F, .7F + .5F * left / getMaxHealth());
            return;
        }
        setHealth(0);
        fight.mirrorBroken(this, by);
        discard();
    }
}
