package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.combat.BossGear;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.registry.ModEntities;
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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The seam the Endborn came to the crash site by, and still come by ({@link Listeners}): while it stands open, another of them
 * steps out of it. A creature, so whatever hits creatures hits it, with a boss's lock on it: every power counts for more than
 * plain weapons do ({@link BossLocks.Lock#ROOM_WEAPON}). Worn down, it shuts. Drawn by {@code CrashArt}, never saved.
 */
public final class SeamEntity extends Monster implements BossLocks.Lockable {
    private static final EntityDataAccessor<Boolean> OPEN = SynchedEntityData.defineId(SeamEntity.class, EntityDataSerializers.BOOLEAN);
    static final float HEALTH = 60;
    /** How long it takes to open to its full height, and to shut. */
    public static final int OPENS = 30, SHUTS = 24;
    private static final Set<SeamEntity> CLIENT = Collections.newSetFromMap(new WeakHashMap<>());
    /** Those this client can see, for the art. */
    public static Set<SeamEntity> client() { CLIENT.removeIf(Entity::isRemoved); return CLIENT; }

    private @Nullable Vec3 stands;
    /** Ticks since it shut, on each side, or -1; and since something last struck it. */
    private int shut = -1, struck = 1000, swell = 1000;

    public SeamEntity(EntityType<? extends SeamEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setPersistenceRequired();
        xpReward = 0;
    }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.MOVEMENT_SPEED, 0);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { super.defineSynchedData(b); b.define(OPEN, true); }
    @Override protected void registerGoals() {}
    @Override protected boolean shouldDespawnInPeaceful() { return false; }

    /** One at {@code at}, {@code scale} times as hard to shut as for one person. */
    static @Nullable SeamEntity stand(ServerLevel world, Vec3 at, float scale) {
        SeamEntity seam = ModEntities.ENDBORN_SEAM.get().create(world);
        if (seam == null) return null;
        seam.stands = at;
        seam.getAttribute(Attributes.MAX_HEALTH).setBaseValue(HEALTH * scale);
        seam.setHealth(seam.getMaxHealth());
        seam.moveTo(at.x, at.y, at.z, 0, 0);
        return world.addFreshEntity(seam) ? seam : null;
    }

    public boolean open() { return entityData.get(OPEN); }
    /** How far open it stands, 0 to 1: opening, whole, and drawn shut. */
    public float wide(float partial) {
        float up = Math.min(1, (tickCount + partial) / OPENS);
        return shut < 0 ? up : up * Math.max(0, 1 - (shut + partial) / SHUTS);
    }
    /** How lately it was struck, 1 at the moment of it. */
    public float shaken(float partial) { return Math.max(0, 1 - (struck + partial) / 9); }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (OPEN.equals(key) && !open()) shut = 0;
    }
    @Override public void handleEntityEvent(byte id) { if (id == STRUCK) struck = 0; else if (id == SWELL) swell = 0; else super.handleEntityEvent(id); }
    private static final byte STRUCK = 77, SWELL = 78;
    /** Another of them is about to step out of it: it swells for as long as that takes. */
    void swell() {
        level().broadcastEntityEvent(this, SWELL);
        playSound(SoundEvents.PORTAL_TRIGGER, .8F, .6F);
    }
    /** How far it has swollen for whoever comes next, 0 to 1 and back. */
    public float swollen(float partial) { float t = swell + partial; return t > Listeners.SWELLS + 10 ? 0 : t < Listeners.SWELLS ? t / Listeners.SWELLS : 1 - (t - Listeners.SWELLS) / 10; }

    @Override public void tick() {
        super.tick();
        setDeltaMovement(Vec3.ZERO);
        struck++;
        swell++;
        if (shut >= 0) shut++;
        if (level().isClientSide) { CLIENT.add(this); return; }
        if (shut > SHUTS) { discard(); return; }
        if (stands != null && position().distanceToSqr(stands) > 1e-4) setPos(stands);
        if (open() && tickCount % 50 == 1) playSound(SoundEvents.PORTAL_AMBIENT, .7F, .55F);
    }
    @Override public boolean isPushable() { return false; }
    @Override protected void pushEntities() {}
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override protected @Nullable SoundEvent getAmbientSound() { return null; }
    @Override public boolean isInvulnerableTo(DamageSource source) {
        return source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING) || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.CRAMMING) || super.isInvulnerableTo(source);
    }

    // ---------------------------------------------------------------- the lock
    @Override public BossLocks.@Nullable Lock lock() { return open() ? BossLocks.Lock.ROOM_WEAPON : null; }
    @Override public Vec3 aimPoint() { return getBoundingBox().getCenter(); }
    @Override public void answered(ServerPlayer player, BossLocks.Key key) {
        if (open()) take(getMaxHealth() * (key.strong() ? BossLocks.STRONG_AIMED : BossLocks.GOOD_AIMED));
    }
    @Override public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || !Float.isFinite(amount) || amount <= 0 || !open()) return false;
        if (BossGear.unstoppable(source)) { shut(); return true; }
        // (What comes out of it doesn't shut it.)
        if (isInvulnerableTo(source) || !(source.getEntity() instanceof net.minecraft.world.entity.player.Player)) return false;
        float factor = BossLocks.hitFactor(source, BossLocks.Lock.ROOM_WEAPON);
        if (factor <= 0) return false;
        // (Never the whole of it at one stroke.)
        take(Math.min(amount * factor, getMaxHealth() * .4F));
        return true;
    }
    private void take(float amount) {
        float left = getHealth() - amount;
        struck = 0;
        level().broadcastEntityEvent(this, STRUCK);
        if (left <= 0) { shut(); return; }
        setHealth(left);
        level().playSound(null, getX(), getY() + 1.5, getZ(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.HOSTILE, 1.5F, .5F + .5F * left / getMaxHealth());
    }
    /** It is worn through, and goes. */
    void shut() {
        if (!open()) return;
        entityData.set(OPEN, false);
        shut = 0;
        level().playSound(null, getX(), getY() + 1.5, getZ(), SoundEvents.PORTAL_TRIGGER, SoundSource.HOSTILE, 1, 1.9F);
        level().playSound(null, getX(), getY() + 1.5, getZ(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.4F, .6F);
    }
}
