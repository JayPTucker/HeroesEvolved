package com.jayptucker.heroesevolved.story.actor;

import com.jayptucker.heroesevolved.registry.ModEntities;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/**
 * One of Odessa's people: an ordinary man, woman, older neighbour or kid in everyday clothes, drawn on the player model
 * in one of {@link #LOOKS} skins ({@code tools/generate-townspeople.py}). The city's crowd, the people under the
 * rubble, those who run for Primatech's stair and those sealed in the pods are all civilians, never villagers.
 * <p>
 * No will of its own, as a story actor: the scene that made it walks it ({@link #walk}), turns its head ({@link #look})
 * and lays it down. Never hurt, silent (its voice is the scene's own), and saved, because a sleeper in a present-day pod
 * stays there.
 */
public final class CivilianEntity extends PathfinderMob {
    /** How many skins there are: {@code tools/generate-townspeople.py} draws them. */
    public static final int LOOKS = 55;
    /** The everyday looks a crowd picks from (0 to CROWD - 1); the ones after are people of their own. */
    public static final int CROWD = 48;
    /** The Asylum's people (Trello #257, {@code asylum/Asylum}): Hiro, the guide in white and the guide in black. */
    public static final int HIRO = 48, GUIDE_LIGHT = 49, GUIDE_DARK = 50;
    /** The first of Noonday's three survey men ({@code reborn/ColdRoom}): Ned, Arlo and Wendell. */
    public static final int SURVEY = 51;
    /** Hugh's daughter, off the 9:14 ({@code dungeon/TunnelGeometry.ABOARD}). */
    public static final int NELL = 54;
    /** How big a child is drawn. */
    public static final float CHILD = 0.62F;

    private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(CivilianEntity.class, EntityDataSerializers.INT);

    private Vec3 walkTarget, pathedTo;
    private double walkSpeed;
    private int walkClose;
    private Vec3 lookAt;
    private Entity lookAtEntity;

    public CivilianEntity(EntityType<? extends CivilianEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setCanPickUpLoot(false);
        setInvulnerable(true);
        setSilent(true);
        if (getNavigation() instanceof GroundPathNavigation ground) {
            ground.setCanOpenDoors(true);
            ground.setCanPassDoors(true);
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        // A villager's pace, so the scenes' speeds read as they always did.
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, .5)
                .add(Attributes.FOLLOW_RANGE, 48);
    }

    /**
     * A new civilian in look {@code look} (any number: it wraps), not yet in the world: the caller places it, tags it and
     * adds it.
     */
    public static CivilianEntity create(ServerLevel level, int look) {
        CivilianEntity civilian = ModEntities.CIVILIAN.get().create(level);
        if (civilian != null) civilian.look(look);
        return civilian;
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(LOOK, 0);
    }

    @Override protected void registerGoals() {
        // Through doors when a path runs through one, and shut behind them.
        goalSelector.addGoal(1, new OpenDoorGoal(this, true));
    }

    /** Which skin. */
    public int look() { return Math.floorMod(entityData.get(LOOK), LOOKS); }
    public void look(int look) { entityData.set(LOOK, Math.floorMod(look, LOOKS)); }

    /** A kid: drawn (and sized) smaller. */
    public void child(boolean child) {
        AttributeInstance scale = getAttribute(Attributes.SCALE);
        if (scale != null) scale.setBaseValue(child ? CHILD : 1);
    }

    public boolean child() { return getScale() < 0.9F; }

    // ------------------------------------------------------------------
    // Moving them
    // ------------------------------------------------------------------

    /**
     * Walks to {@code to} at {@code speed} (0.4 a stroll, 0.95 a run), stopping within {@code close} blocks. A new target
     * replaces the old one; the path is asked for again if it is dropped (a door shut, someone in the way).
     */
    public void walk(Vec3 to, double speed, int close) {
        // A target that has barely moved (someone being followed) keeps the path it has, until it's a block off.
        boolean same = walkTarget != null && pathedTo != null && pathedTo.distanceToSqr(to) < 1 && walkSpeed == speed;
        walkTarget = to;
        walkSpeed = speed;
        walkClose = close;
        if (!same || getNavigation().isDone()) path();
    }

    public void walk(BlockPos to, double speed, int close) { walk(Vec3.atBottomCenterOf(to), speed, close); }

    /** Stands still where they are. */
    public void stopWalking() {
        walkTarget = pathedTo = null;
        getNavigation().stop();
    }

    /** Whether they've stopped where they were sent (or were never sent anywhere). */
    public boolean arrived() { return walkTarget == null; }

    /** Keeps looking at {@code at} until told otherwise. */
    public void look(Vec3 at) { lookAt = at; lookAtEntity = null; }

    /** Keeps looking at {@code at} (its eyes) until told otherwise. */
    public void look(Entity at) { lookAtEntity = at; lookAt = null; }

    public void stopLooking() { lookAt = null; lookAtEntity = null; }

    private void path() {
        if (walkTarget == null) return;
        pathedTo = walkTarget;
        Path path = getNavigation().createPath(BlockPos.containing(walkTarget), Math.max(0, walkClose));
        if (path != null) getNavigation().moveTo(path, walkSpeed);
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (walkTarget != null) {
            double reach = Math.max(0.7, walkClose + 0.5);
            if (position().distanceToSqr(walkTarget.x, getY(), walkTarget.z) < reach * reach && Math.abs(getY() - walkTarget.y) < 2) stopWalking();
            else if (getNavigation().isDone() && tickCount % 10 == 0) path();
        }
        if (lookAtEntity != null && (lookAtEntity.isRemoved() || lookAtEntity.level() != level())) lookAtEntity = null;
        if (lookAtEntity != null) getLookControl().setLookAt(lookAtEntity, 30, 30);
        else if (lookAt != null) getLookControl().setLookAt(lookAt.x, lookAt.y, lookAt.z, 30, 30);
    }

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) return;
        // Lying down (thrown flat, under rubble, in a pod's sleep), the head stays in line with the body.
        if (getPose() == net.minecraft.world.entity.Pose.SLEEPING) {
            setYHeadRot(yBodyRot);
            setXRot(0);
        }
    }

    // ------------------------------------------------------------------
    // Saved, never hurt, never spoken to
    // ------------------------------------------------------------------

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Look", look());
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        look(tag.getInt("Look"));
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        return com.jayptucker.heroesevolved.combat.BossGear.unstoppable(source) && super.hurt(source, amount);
    }

    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.PLAYER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.PLAYER_DEATH; }
    @Override public boolean canBeLeashed() { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
}
