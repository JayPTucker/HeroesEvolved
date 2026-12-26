package com.jayptucker.heroesevolved.guynorman;

import com.jayptucker.heroesevolved.combat.BossGear;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.registry.ModEntities;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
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
import org.jetbrains.annotations.Nullable;

/**
 * Something of Guynorman's that can be struck by itself: the blade in his arm that is lit just now, one of the four in the ground, the front of
 * the cold on its way up, a fist of his that hangs. A creature, so that every power and every weapon that hits creatures hits it. It isn't drawn:
 * what it stands for is. {@link GuyFight} says what comes of it.
 */
public final class GuyPiece extends Monster implements BossLocks.Lockable {
    /** What it stands for. The first two anybody can break; the others only somebody with a power that has an answer to them. */
    public enum Of {
        BLADE(BossLocks.Lock.SHIELD, true), ROD(BossLocks.Lock.ROOM_WEAPON, true), COLD(BossLocks.Lock.ROOM_WEAPON, false), FIST(BossLocks.Lock.ROOM_WEAPON, false);
        final BossLocks.Lock lock;
        final boolean anybody;
        Of(BossLocks.Lock lock, boolean anybody) { this.lock = lock; this.anybody = anybody; }
    }
    private static final EntityDataAccessor<Integer> OF = SynchedEntityData.defineId(GuyPiece.class, EntityDataSerializers.INT);
    private @Nullable GuyFight fight;
    /** Which blade it is, or which of the things that stand about ({@link GuyThing#id}) it belongs to and which part of that. */
    int thing, part;

    public GuyPiece(EntityType<? extends GuyPiece> type, Level level) {
        super(type, level);
        setNoGravity(true);
        noPhysics = true;
        setPersistenceRequired();
        xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, GuyGeometry.BLADE_HEALTH).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.MOVEMENT_SPEED, 0).add(Attributes.ARMOR, 0);
    }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { super.defineSynchedData(b); b.define(OF, 0); }
    @Override protected void registerGoals() {}

    static @Nullable GuyPiece put(GuyFight fight, Of of, int thing, int part, float health, Vec3 middle) {
        GuyPiece b = ModEntities.GUYNORMAN_PIECE.get().create(fight.level);
        if (b == null) return null;
        b.fight = fight;
        b.thing = thing;
        b.part = part;
        b.entityData.set(OF, of.ordinal());
        b.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        b.setHealth(health);
        b.middle(middle);
        fight.level.addFreshEntity(b);
        return b;
    }
    public Of of() { return Of.values()[entityData.get(OF)]; }
    GuyBlade blade() { return GuyBlade.values()[part]; }
    void middle(Vec3 at) { setPos(at.x, at.y - getBbHeight() / 2, at.z); }

    @Override public void tick() {
        super.tick();
        setDeltaMovement(Vec3.ZERO);
        if (!level().isClientSide && (fight == null || !fight.owns(this))) discard();
    }
    @Override public boolean isPushable() { return false; }
    @Override protected void pushEntities() {}
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean isInvulnerableTo(DamageSource source) {
        return source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING) || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.CRAMMING) || super.isInvulnerableTo(source);
    }
    @Override protected SoundEvent getAmbientSound() { return null; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.AMETHYST_CLUSTER_HIT; }
    @Override protected SoundEvent getDeathSound() { return null; }

    @Override public BossLocks.Lock lock() { return fight != null && !isRemoved() ? of().lock : null; }
    @Override public Vec3 aimPoint() { return getBoundingBox().getCenter(); }
    @Override public void answered(ServerPlayer player, BossLocks.Key key) { if (lock() != null) take(getMaxHealth() * (key.strong() ? .6F : .4F), player); }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || !Float.isFinite(amount) || amount <= 0) return false;
        if (BossGear.unstoppable(source)) return super.hurt(source, amount);
        if (lock() == null || isInvulnerableTo(source)) return false;
        float factor = BossLocks.hitFactor(source, of().lock);
        if (factor <= 0 || !of().anybody && factor <= BossLocks.PLAIN) return false;
        take(amount * Math.max(1, factor), source.getEntity() instanceof ServerPlayer p ? p : null);
        return true;
    }
    void take(float amount, @Nullable ServerPlayer by) {
        if (isRemoved() || fight == null) return;
        fight.struck();
        float left = getHealth() - amount;
        level().playSound(null, getX(), getY(), getZ(), left > 0 ? SoundEvents.AMETHYST_CLUSTER_HIT : SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 2, .6F + .5F * Math.max(0, left) / getMaxHealth());
        if (left > 0) { setHealth(left); return; }
        discard();
        fight.broken(this, by);
    }
}
