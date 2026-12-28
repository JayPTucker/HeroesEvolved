package com.jayptucker.heroesevolved.keeper;

import com.jayptucker.heroesevolved.combat.BossGear;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.guynorman.GuyRig;
import com.jayptucker.heroesevolved.turning.DirectorEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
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
import org.joml.Vector3f;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.WeakHashMap;

import static com.jayptucker.heroesevolved.keeper.KeeperGeometry.*;

/**
 * The keeper of the lighthouse with no sea (docs/relics-and-dungeons.md): somebody's lighthouse keeper once, coat and hat and all, and the
 * hole mixed him with something else. His eyes haven't opened in years. The lamp is his eye. {@link KeeperFight} runs his fight; this is his
 * body, what may hurt it, and all a screen needs to draw him and the light: what he is in the middle of and since when, where it is meant for,
 * what the lamp was last told, and who else shines.
 */
public final class KeeperEntity extends Monster implements BossLocks.Party {
    /** What he does, how often he has done something (so the same twice still starts again), and when its blow lands: act | count << 6 | windup << 16. */
    private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(KeeperEntity.class, EntityDataSerializers.INT), PART = SynchedEntityData.defineId(KeeperEntity.class, EntityDataSerializers.INT),
            SUN = SynchedEntityData.defineId(KeeperEntity.class, EntityDataSerializers.INT), FOUND = SynchedEntityData.defineId(KeeperEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> SINCE = SynchedEntityData.defineId(KeeperEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Boolean> HOLDS = SynchedEntityData.defineId(KeeperEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> SHINES = SynchedEntityData.defineId(KeeperEntity.class, EntityDataSerializers.FLOAT), COVER = SynchedEntityData.defineId(KeeperEntity.class, EntityDataSerializers.FLOAT);
    /** Where it is meant for, from {@link #FOOT}: a float is too coarse for a place far out in the world. */
    private static final EntityDataAccessor<Vector3f> AIM = SynchedEntityData.defineId(KeeperEntity.class, EntityDataSerializers.VECTOR3);
    /** The block the lamp stands over: the middle of his floor. */
    private static final EntityDataAccessor<BlockPos> FOOT = SynchedEntityData.defineId(KeeperEntity.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<CompoundTag> LAMP = SynchedEntityData.defineId(KeeperEntity.class, EntityDataSerializers.COMPOUND_TAG);

    private static final Set<KeeperEntity> CLIENT = Collections.newSetFromMap(new WeakHashMap<>());
    /** The one this client can see, for the art; a film's own before the server's. */
    public static @Nullable KeeperEntity client() {
        CLIENT.removeIf(Entity::isRemoved);
        KeeperEntity there = null;
        for (KeeperEntity k : CLIENT) { if (k.played != null) return k; if (k.tickCount > 0) there = k; }
        return there;
    }

    /** The one this client sees fought in {@code here}, never a film's own ({@code client/sound/BossMusic}). (One left behind in another world is never told that it is gone.) */
    public static @Nullable KeeperEntity fought(Level here) {
        for (KeeperEntity k : CLIENT) if (k.played == null && !k.isRemoved() && k.level() == here) return k;
        return null;
    }

    @Nullable KeeperFight fight;
    /** What a screen remembers of him from one frame to the next (entity/client/KeeperRenderer). */
    public @Nullable Object seen;
    /** What he does in a film, where there is no fight to ask: how far into {@code act} he is (client/reborn/MorningFilm). */
    public record Played(KeeperAct act, double age) {}
    public @Nullable Played played;
    private KeeperLamp lamp = KeeperLamp.DARK;
    private int acts;
    private double walked, walkedBefore, pace, paceBefore, turn, turnBefore, sure, sureBefore;

    public KeeperEntity(EntityType<? extends KeeperEntity> type, Level level) {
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
        b.define(ACT, 0); b.define(PART, 1); b.define(SUN, -1); b.define(FOUND, -1); b.define(SINCE, 0L); b.define(HOLDS, false);
        b.define(SHINES, 0F); b.define(COVER, 0F); b.define(AIM, new Vector3f(0, -1000, 0)); b.define(FOOT, BlockPos.ZERO); b.define(LAMP, new CompoundTag());
    }

    // ---------------------------------------------------------------- what he shows

    /** He begins {@code act}, meant for {@code aim} and landing {@code windup} ticks in. */
    void act(KeeperAct act, int windup, @Nullable Vec3 aim) {
        aims(aim);
        entityData.set(SINCE, level().getGameTime());
        entityData.set(ACT, act.ordinal() | (++acts & 1023) << 6 | windup << 16);
    }
    void aims(@Nullable Vec3 aim) { entityData.set(AIM, aim == null ? new Vector3f(0, -1000, 0) : aim.subtract(foot()).toVector3f()); }
    void part(int part) { entityData.set(PART, part); }
    void holds(boolean now) { entityData.set(HOLDS, now); }
    void foot(BlockPos at) { entityData.set(FOOT, at); }
    void lamp(KeeperLamp now) { lamp = now; entityData.set(LAMP, now.save()); }
    /** Whoever he has in the light, or null. */
    void found(@Nullable Entity who) { entityData.set(FOUND, who == null ? -1 : who.getId()); }
    /** Who else shines, and how far ({@link KeeperGeometry#DIM}); null and how far the red of the sky comes in, where nobody does. */
    void shines(@Nullable Entity who, double far) { entityData.set(SUN, who == null ? -1 : who.getId()); entityData.set(SHINES, (float) far); }
    /** How much of the lens somebody has covered: leaves (1), or rust in its foot (2 and more). */
    void cover(float how) { entityData.set(COVER, how); }
    /** Time stood still where he is: what he does waits with him, and so does the lamp. */
    void waits() { entityData.set(SINCE, entityData.get(SINCE) + 1); lamp(lamp.later()); }

    public KeeperAct act() { return played != null ? played.act : KeeperAct.values()[entityData.get(ACT) & 63]; }
    public int count() { return played != null ? played.act.ordinal() : entityData.get(ACT) >> 6 & 1023; }
    public int windup() { return entityData.get(ACT) >> 16; }
    public int part() { return entityData.get(PART); }
    /** Whether the lens is in his arm. */
    public boolean holds() { return entityData.get(HOLDS); }
    public KeeperLamp lamp() { return lamp; }
    /** The middle of his floor. */
    public Vec3 foot() { return Vec3.atBottomCenterOf(entityData.get(FOOT)); }
    public @Nullable Entity found() { return level().getEntity(entityData.get(FOUND)); }
    public @Nullable Entity sun() { return level().getEntity(entityData.get(SUN)); }
    public float shines() { return entityData.get(SHINES); }
    public float cover() { return entityData.get(COVER); }
    public @Nullable Vec3 aim() { Vector3f aim = entityData.get(AIM); return aim.y < -500 ? null : foot().add(aim.x, aim.y, aim.z); }
    public double age(float partial) { return Math.max(0, level().getGameTime() - entityData.get(SINCE) + (double) partial); }
    /** The same as it was designed, whatever pace this fight has. */
    public double drawn(float partial) { return played != null ? played.age : act().drawn(age(partial), windup()); }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (LAMP.equals(key) && level().isClientSide) lamp = KeeperLamp.load(entityData.get(LAMP));
    }

    /** The light, wherever it is: over its foot, or in his arm. */
    public Light light(float partial) {
        double now = level().getGameTime() + (double) partial;
        KeeperAct act = act();
        double angle = lamp.angle(now) + (act == KeeperAct.ROUND ? round(age(partial)) : 0), power = lamp.power(now);
        if (act == KeeperAct.TAKES) power *= 1 - smooth(GRIPS + 14, LIFTS, age(partial)) * (1 - smooth(LIFTS + 26, TAKEN, age(partial)));
        if (!holds()) return new Light(foot(), angle, lamp.half(now), power);
        return new Light(lens(partial).with(net.minecraft.core.Direction.Axis.Y, foot().y), angle(facing(partial)), lamp.half(now), power);
    }
    /** The middle of the lens, in his arm. */
    public Vec3 lens(float partial) {
        return GuyRig.world(getPosition(partial), facing(partial), KeeperRig.own(HELD_AHEAD, HELD_HIGH, -HELD_LEFT));
    }

    // ---------------------------------------------------------------- his body

    public KeeperPose pose(float partial) {
        return KeeperMotion.pose(new KeeperMotion.Show(act(), drawn(partial), part(), holds(), Mth.lerp(partial, walkedBefore, walked), Mth.lerp(partial, paceBefore, pace),
                Mth.lerp(partial, turnBefore, turn), Mth.lerp(partial, sureBefore, sure), clock(partial)));
    }
    /** How sure he is of whoever he has in the light, 0 to 1. */
    public double sureness(float partial) { return Mth.lerp(partial, sureBefore, sure); }
    public double clock(float partial) { return played != null ? played.age : tickCount + (double) partial; }
    public float facing(float partial) { return Mth.rotLerp(partial, yBodyRotO, yBodyRot); }

    @Override public void tick() {
        double x = getX(), z = getZ();
        super.tick();
        if (!level().isClientSide && (fight == null || !fight.owns(this))) { discard(); return; }
        if (level().isClientSide) CLIENT.add(this);
        double gone = Math.hypot(getX() - x, getZ() - z);
        walkedBefore = walked; paceBefore = pace; turnBefore = turn; sureBefore = sure;
        boolean on = gone > .008 && gone < 1.5;
        if (on) walked += gone;
        pace += ((on ? 1 : 0) - pace) * .2;
        if (pace < .02) pace = 0;
        Entity who = found();
        sure += ((who == null ? 0 : 1) - sure) * .25;
        // (To his right is round toward the south, as the angles go.)
        if (who != null) turn += (Mth.clamp(wrap(KeeperGeometry.angle(position(), who.position()) - KeeperGeometry.angle(yBodyRot)), -1.4, 1.4) - turn) * .3;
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
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENDERMAN_HURT; }
    @Override protected @Nullable SoundEvent getDeathSound() { return null; }
    @Override public float getVoicePitch() { return .55F + random.nextFloat() * .06F; }
    @Override public SoundSource getSoundSource() { return SoundSource.HOSTILE; }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || !Float.isFinite(amount) || amount <= 0) return false;
        if (fight == null) return super.hurt(source, amount);
        return fight.hurt(source, amount);
    }
    /** Past his own rules: what {@link KeeperFight} let through. */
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
    @Override public List<ServerPlayer> everyone() { return fight == null ? List.of() : fight.fighters(); }
}
