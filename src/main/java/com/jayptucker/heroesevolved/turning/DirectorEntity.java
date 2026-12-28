package com.jayptucker.heroesevolved.turning;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.combat.BossGear;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;
import org.jetbrains.annotations.Nullable;

/**
 * Ambrose Pell, Director of the Bureau of Meridian Survey (docs/the-director.md): the man who wrote No. He has no power of
 * his own, only the Noon Glass, a lens on a staff that catches sunlight and throws it. {@link NoonFight} runs his fight and
 * {@link NoonMoves} his moves; this is his body, what may hurt it, and what he shows of what he is doing.
 */
public final class DirectorEntity extends Monster implements BossLocks.Lockable, BossLocks.Party {
    /** The part of each of his blows that armour doesn't stop. */
    public static final ResourceKey<DamageType> NOON = ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "noon"));
    /** What his body is doing besides his moves. */
    public static final int STANDING = 0, REELING = 1, SPENT = 2, KNEELING = 3, CALLING = 4;

    /** His move and how often he has moved, so the same one twice still starts again: move | count << 5 | windup << 16. */
    private static final EntityDataAccessor<Integer> MOVE = SynchedEntityData.defineId(DirectorEntity.class, EntityDataSerializers.INT),
            STATE = SynchedEntityData.defineId(DirectorEntity.class, EntityDataSerializers.INT), PHASE = SynchedEntityData.defineId(DirectorEntity.class, EntityDataSerializers.INT);

    private static final Set<DirectorEntity> CLIENT = Collections.newSetFromMap(new WeakHashMap<>());
    /** The one this client sees fought in {@code here} ({@code client/sound/BossMusic}). (One left behind in another world is never told that it is gone.) */
    public static @Nullable DirectorEntity fought(Level here) {
        for (DirectorEntity d : CLIENT) if (!d.isRemoved() && d.level() == here) return d;
        return null;
    }

    NoonFight fight;
    private int moves, movedAt = -1000;

    public DirectorEntity(EntityType<? extends DirectorEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setCanPickUpLoot(false);
        xpReward = 80;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, NoonGeometry.HEALTH).add(Attributes.MOVEMENT_SPEED, .27).add(Attributes.ATTACK_DAMAGE, 1)
                .add(Attributes.FOLLOW_RANGE, 48).add(Attributes.ARMOR, 0).add(Attributes.KNOCKBACK_RESISTANCE, .85).add(Attributes.STEP_HEIGHT, 1.1);
    }

    /** (In a Peaceful world he vanished on his own steps, and nobody could ever get past him: the story waits on this fight.) */
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { super.defineSynchedData(b); b.define(MOVE, 0); b.define(STATE, 0); b.define(PHASE, 1); }
    @Override protected void registerGoals() {}

    void arm() {
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(ModItems.NOON_GLASS.get()));
        setDropChance(EquipmentSlot.MAINHAND, 0);
    }

    // ---------------------------------------------------------------- what he shows

    void moving(NoonMoves.Move move, int windup) { entityData.set(MOVE, move.ordinal() + 1 | (++moves & 1023) << 5 | windup << 16); }
    void still() { entityData.set(MOVE, 0); }
    void state(int state) { entityData.set(STATE, state); }
    void phase(int phase) { entityData.set(PHASE, phase); }
    public int state() { return entityData.get(STATE); }
    public int phase() { return entityData.get(PHASE); }
    /** The move he is in, or null. */
    public NoonMoves.Move move() { int m = (entityData.get(MOVE) & 31) - 1; return m < 0 ? null : NoonMoves.Move.values()[m]; }
    public int windup() { return entityData.get(MOVE) >> 16; }
    /** Ticks since it began, on the client. */
    public float moveAge(float partial) { return tickCount - movedAt + partial; }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (MOVE.equals(key) || STATE.equals(key)) movedAt = tickCount;
    }
    /** The glass at the head of his staff. */
    public Vec3 glass() {
        Vec3 look = Vec3.directionFromRotation(0, yBodyRot);
        return position().add(look.scale(.45)).add(-look.z * .4, NoonGeometry.GLASS_HIGH, look.x * .4);
    }

    /** Where the drawing last put the glass, and when (client only): the light leaves from there. */
    private Vec3 seenAt;
    private int seenTick = -1000;
    public void see(Vec3 at) { seenAt = at; seenTick = tickCount; }
    /** The glass as it is drawn, or where it ought to be if he isn't being drawn. */
    public Vec3 seen(float partial) { return seenAt != null && tickCount - seenTick <= 1 ? seenAt : glass().add(getPosition(partial).subtract(position())); }

    // ---------------------------------------------------------------- his body

    @Override public void tick() {
        super.tick();
        if (!level().isClientSide && (fight == null || !fight.owns(this))) discard();
        if (level().isClientSide) CLIENT.add(this);
    }
    @Override protected void customServerAiStep() {}
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean isPushable() { return false; }
    @Override protected boolean shouldDropLoot() { return false; }
    @Override public boolean canBeLeashed() { return false; }
    @Override protected SoundEvent getAmbientSound() { return null; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.PLAYER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.BEACON_DEACTIVATE; }
    @Override public SoundSource getSoundSource() { return SoundSource.HOSTILE; }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || !Float.isFinite(amount) || amount <= 0) return false;
        if (BossGear.unstoppable(source) || fight == null) return super.hurt(source, amount);
        return fight.hurt(source, amount);
    }
    /** Past his own rules: what {@link NoonFight} let through. */
    boolean take(DamageSource source, float amount) { invulnerableTime = 0; return super.hurt(source, amount); }

    /** One of his blows: scaled to the fight, grown with the target's hearts, part of it past armour (combat/BossGear). */
    void strike(LivingEntity target, float amount, boolean heavy) {
        float total = amount * (fight == null ? 1 : fight.blows()) * BossGear.hearts(target) + (heavy && target instanceof Player ? target.getMaxHealth() * NoonGeometry.HEAVY_SHARE : 0);
        float pierce = total * NoonGeometry.PIERCE;
        target.invulnerableTime = 0;
        target.hurt(damageSources().mobAttack(this), total - pierce);
        if (target.isAlive()) { target.invulnerableTime = 0; target.hurt(noon(), pierce); }
    }
    DamageSource noon() { return new DamageSource(level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(NOON), this); }

    // ---------------------------------------------------------------- the line he pours the light down, as a lock

    @Override public BossLocks.Lock lock() { return fight != null && fight.fighting() && fight.wick != null ? BossLocks.Lock.CURSE : null; }
    @Override public Vec3 aimPoint() { return getBoundingBox().getCenter(); }
    @Override public void answered(ServerPlayer player, BossLocks.Key key) { if (lock() != null) fight.concentrationBroken(player); }
    @Override public List<ServerPlayer> everyone() { return fight == null ? List.of() : fight.fighters(); }
}
