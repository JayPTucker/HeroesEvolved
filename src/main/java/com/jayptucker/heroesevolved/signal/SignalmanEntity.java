package com.jayptucker.heroesevolved.signal;

import com.jayptucker.heroesevolved.combat.BossGear;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.guynorman.GuyRig;
import com.jayptucker.heroesevolved.turning.DirectorEntity;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

import static com.jayptucker.heroesevolved.signal.SignalGeometry.*;

/**
 * The Signalman (docs/the-nine-fourteen.md): something of theirs that picked a lamp up off the ground, saw in the light of it that the end of its world hadn't
 * happened yet, and has kept it lit since. A signal's arm where one of its own was. {@link SignalFight} runs his fight; this is his body, what may hurt it, and
 * all a screen needs to draw him and the hall: what he is in the middle of, what his arm says and since when, and how much is hanging over him.
 */
public final class SignalmanEntity extends Monster implements BossLocks.Party {
    /** What he does, how often he has done something (so the same twice still starts again), and when its blow lands: act | count << 6 | windup << 16. */
    private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(SignalmanEntity.class, EntityDataSerializers.INT), PART = SynchedEntityData.defineId(SignalmanEntity.class, EntityDataSerializers.INT),
            /** What his arm says, and what it said before: says | said << 4. */
            SAYS = SynchedEntityData.defineId(SignalmanEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> SINCE = SynchedEntityData.defineId(SignalmanEntity.class, EntityDataSerializers.LONG), SAID = SynchedEntityData.defineId(SignalmanEntity.class, EntityDataSerializers.LONG);
    /** How much of him hangs in the air, as a share of his health; how fast something has his arm half way; and how much longer he can hold it, at the end. */
    private static final EntityDataAccessor<Float> OWED = SynchedEntityData.defineId(SignalmanEntity.class, EntityDataSerializers.FLOAT), RUST = SynchedEntityData.defineId(SignalmanEntity.class, EntityDataSerializers.FLOAT),
            HOLDS = SynchedEntityData.defineId(SignalmanEntity.class, EntityDataSerializers.FLOAT);

    private static final Set<SignalmanEntity> CLIENT = Collections.newSetFromMap(new WeakHashMap<>());
    /** The one this client can see, for the art; a film's own before the server's. */
    public static @Nullable SignalmanEntity client() {
        CLIENT.removeIf(Entity::isRemoved);
        SignalmanEntity there = null;
        for (SignalmanEntity k : CLIENT) { if (k.played != null) return k; if (k.tickCount > 0) there = k; }
        return there;
    }
    /** The one this client sees fought in {@code here}, never a film's own ({@code client/sound/BossMusic}). */
    public static @Nullable SignalmanEntity fought(Level here) {
        for (SignalmanEntity k : CLIENT) if (k.played == null && !k.isRemoved() && k.level() == here) return k;
        return null;
    }

    @Nullable SignalFight fight;
    /** What a screen remembers of him from one frame to the next (entity/client/SignalmanRenderer). */
    public @Nullable Object seen;
    /** What he does in a film, where there is no fight to ask. */
    public record Played(SignalAct act, double age, int part, Aspect says, double since) {}
    public @Nullable Played played;
    private int acts;
    private double walked, walkedBefore, pace, paceBefore, rust, rustBefore;

    public SignalmanEntity(EntityType<? extends SignalmanEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setCanPickUpLoot(false);
        noCulling = true;
        xpReward = 0;
    }
    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.MOVEMENT_SPEED, .2).add(Attributes.ATTACK_DAMAGE, 1)
                .add(Attributes.FOLLOW_RANGE, 48).add(Attributes.ARMOR, 0).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.STEP_HEIGHT, 1.1);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(ACT, 0); b.define(PART, 1); b.define(SAYS, 0); b.define(SINCE, 0L); b.define(SAID, 0L); b.define(OWED, 0F); b.define(RUST, 0F); b.define(HOLDS, 1F);
    }

    // ---------------------------------------------------------------- what he shows

    /** He begins {@code act}, landing {@code windup} ticks in (or, for one that only lasts, that long). */
    void act(SignalAct act, int windup) {
        entityData.set(SINCE, level().getGameTime());
        entityData.set(ACT, act.ordinal() | (++acts & 1023) << 6 | windup << 16);
    }
    /** His arm goes to {@code now}. */
    void says(Aspect now) {
        entityData.set(SAYS, now.ordinal() | says().ordinal() << 4);
        entityData.set(SAID, level().getGameTime());
    }
    void part(int part) { entityData.set(PART, part); }
    void owed(float share) { if (Math.abs(entityData.get(OWED) - share) > .002F || share == 0) entityData.set(OWED, share); }
    void rust(float how) { entityData.set(RUST, how); }
    void holds(float left) { entityData.set(HOLDS, left); }
    /** Time stood still where he is: what he does waits with him, and so does what his arm says. */
    void waits() { entityData.set(SINCE, entityData.get(SINCE) + 1); entityData.set(SAID, entityData.get(SAID) + 1); }

    public SignalAct act() { return played != null ? played.act : SignalAct.values()[entityData.get(ACT) & 63]; }
    public int count() { return played != null ? played.act.ordinal() : entityData.get(ACT) >> 6 & 1023; }
    public int windup() { return entityData.get(ACT) >> 16; }
    public int part() { return played != null ? played.part : entityData.get(PART); }
    public Aspect says() { return played != null ? played.says : Aspect.values()[entityData.get(SAYS) & 15]; }
    public Aspect said() { return played != null ? Aspect.NONE : Aspect.values()[entityData.get(SAYS) >> 4 & 15]; }
    /** Ticks since his arm began to go where it is. */
    public double since(float partial) { return played != null ? played.since : Math.max(0, level().getGameTime() - entityData.get(SAID) + (double) partial); }
    public float owed() { return entityData.get(OWED); }
    public float holds() { return entityData.get(HOLDS); }
    public double age(float partial) { return Math.max(0, level().getGameTime() - entityData.get(SINCE) + (double) partial); }
    /** The same as it was designed, whatever pace this fight has. */
    public double drawn(float partial) { return played != null ? played.age : act().drawn(age(partial), windup()); }
    /** Whether it is red there now, as the server has it: the arm up, or on its way down and not there yet. */
    public boolean red(boolean west) { return says().red(west) ? since(0) >= GOES_UP : said().red(west) && says() != Aspect.NONE && since(0) < GOES_DOWN; }

    // ---------------------------------------------------------------- his body

    public SignalPose pose(float partial) {
        return SignalMotion.pose(new SignalMotion.Show(act(), drawn(partial), windup() > 0 ? windup() : act().length, part(), says(), said(), since(partial), Mth.lerp(partial, walkedBefore, walked),
                Mth.lerp(partial, paceBefore, pace), Mth.lerp(partial, rustBefore, rust), clock(partial)));
    }
    public double clock(float partial) { return played != null ? played.age : tickCount + (double) partial; }
    /** The way he looks, with however far round one of his blows has taken him. */
    public float facing(float partial) { return Mth.rotLerp(partial, yBodyRotO, yBodyRot) + (float) Math.toDegrees(spin(act(), drawn(partial))); }
    /** The middle of the lamp on his chest. */
    public Vec3 lamp(float partial) {
        return SignalRig.world(getPosition(partial), facing(partial), SignalRig.bones(pose(partial), clock(partial)), SignalRig.Bone.LAMP, 0, 0, 0);
    }

    @Override public void tick() {
        double x = getX(), z = getZ();
        super.tick();
        if (!level().isClientSide && (fight == null || !fight.owns(this))) { discard(); return; }
        if (level().isClientSide) CLIENT.add(this);
        double gone = Math.hypot(getX() - x, getZ() - z);
        walkedBefore = walked; paceBefore = pace; rustBefore = rust;
        boolean on = gone > .008 && gone < 1.5;
        if (on) walked += gone;
        pace += ((on ? 1 : 0) - pace) * .25;
        if (pace < .02) pace = 0;
        rust += (entityData.get(RUST) - rust) * .14;
    }
    /** All of him turns as one, and only as the fight says. */
    @Override protected float tickHeadTurn(float turned, float step) { yBodyRot = getYRot(); return step; }
    public void face(float yaw) { setYRot(yaw); yBodyRot = yaw; setYHeadRot(yaw); }

    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override protected void registerGoals() {}
    @Override protected void customServerAiStep() {}
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean isPushable() { return false; }
    @Override protected void pushEntities() {}
    @Override protected boolean shouldDropLoot() { return false; }
    @Override public boolean canBeLeashed() { return false; }
    @Override protected @Nullable SoundEvent getAmbientSound() { return null; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ZOMBIE_VILLAGER_HURT; }
    @Override protected @Nullable SoundEvent getDeathSound() { return null; }
    @Override public float getVoicePitch() { return .5F + random.nextFloat() * .06F; }
    @Override public SoundSource getSoundSource() { return SoundSource.HOSTILE; }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || !Float.isFinite(amount) || amount <= 0) return false;
        if (fight == null) return super.hurt(source, amount);
        return fight.hurt(source, amount);
    }
    /** Past his own rules: what {@link SignalFight} let through. */
    boolean take(DamageSource source, float amount) { invulnerableTime = 0; return super.hurt(source, amount); }

    /** One of his blows: scaled to the fight, grown with the target's hearts, part of it past armour (combat/BossGear). */
    void strike(LivingEntity target, float amount, boolean heavy) {
        float total = amount * (fight == null ? 1 : fight.blows()) * BossGear.hearts(target) + (heavy && target instanceof Player ? target.getMaxHealth() * HEAVY_SHARE : 0);
        float pierce = total * PIERCE;
        target.invulnerableTime = 0;
        target.hurt(damageSources().mobAttack(this), total - pierce);
        if (!target.isAlive()) return;
        target.invulnerableTime = 0;
        target.hurt(new DamageSource(level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DirectorEntity.NOON), this), pierce);
    }
    /** One that nothing stops: no shield, no armour. */
    void pierces(LivingEntity target, float amount) {
        target.invulnerableTime = 0;
        target.hurt(new DamageSource(level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DirectorEntity.NOON), this), amount * (fight == null ? 1 : fight.blows()) * BossGear.hearts(target));
    }
    @Override public List<ServerPlayer> everyone() { return fight == null ? List.of() : fight.fighters(); }
}
