package com.jayptucker.heroesevolved.guynorman;

import com.jayptucker.heroesevolved.combat.BossGear;
import com.jayptucker.heroesevolved.combat.BossLocks;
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
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Guynorman as the arm has him (docs/guynorman.md): five blocks of him bent under the thing his arm has become. {@link GuyFight} runs his
 * fight; this is his body, what may hurt it, and all that every screen needs to draw him: what he is in the middle of and since when,
 * where it is meant for, how big the arm is, which blades are gone, and what of his stands about in the world.
 */
public final class GuyEntity extends Monster implements BossLocks.Lockable, BossLocks.Party {
    /** What he does, how often he has done something (so the same twice still starts again), and when its blow lands: act | count << 6 | windup << 16. */
    private static final EntityDataAccessor<Integer> ACT = SynchedEntityData.defineId(GuyEntity.class, EntityDataSerializers.INT),
            PART = SynchedEntityData.defineId(GuyEntity.class, EntityDataSerializers.INT), GONE = SynchedEntityData.defineId(GuyEntity.class, EntityDataSerializers.INT),
            BROKE = SynchedEntityData.defineId(GuyEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> SINCE = SynchedEntityData.defineId(GuyEntity.class, EntityDataSerializers.LONG);
    private static final EntityDataAccessor<Float> SIZE = SynchedEntityData.defineId(GuyEntity.class, EntityDataSerializers.FLOAT), WAS = SynchedEntityData.defineId(GuyEntity.class, EntityDataSerializers.FLOAT);
    /** Where it is meant for, from {@link #HOME}: a float is too coarse for a place far out in the world. */
    private static final EntityDataAccessor<Vector3f> AIM = SynchedEntityData.defineId(GuyEntity.class, EntityDataSerializers.VECTOR3);
    private static final EntityDataAccessor<BlockPos> HOME = SynchedEntityData.defineId(GuyEntity.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<CompoundTag> THINGS = SynchedEntityData.defineId(GuyEntity.class, EntityDataSerializers.COMPOUND_TAG);

    /** Whether he is fought to his music: not on the nights he is only passing. */
    private static final EntityDataAccessor<Boolean> SINGS = SynchedEntityData.defineId(GuyEntity.class, EntityDataSerializers.BOOLEAN);

    private static final Set<GuyEntity> CLIENT = Collections.newSetFromMap(new WeakHashMap<>());
    /** The one this client sees fought in {@code here}, never a film's own ({@code client/sound/BossMusic}). (One left behind in another world is never told that it is gone.) */
    public static @Nullable GuyEntity fought(Level here) {
        for (GuyEntity g : CLIENT) if (g.played == null && !g.isRemoved() && g.level() == here) return g;
        return null;
    }

    @Nullable GuyFight fight;
    /** What a screen remembers of him from one frame to the next (entity/client/GuyRenderer). */
    public @Nullable Object seen;
    /** What he does in a film, where there is no fight to ask: {@code age} ticks into {@code act} as it was designed, {@code walked} blocks on (client/reborn/NightFilm). */
    public record Played(GuyAct act, double age, double walked, double pace) {}
    /** Set on the one a film has for itself, which is nowhere but on that screen; null for any other. */
    public @Nullable Played played;
    private int acts;
    private List<GuyThing> things = List.of();
    /** How far he has walked, and how much of a walk it is, this tick and the last. */
    private double walked, walkedBefore, pace, paceBefore;

    public GuyEntity(EntityType<? extends GuyEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setCanPickUpLoot(false);
        noCulling = true;
        xpReward = 120;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, GuyGeometry.HEALTH).add(Attributes.MOVEMENT_SPEED, .2).add(Attributes.ATTACK_DAMAGE, 1)
                .add(Attributes.FOLLOW_RANGE, 48).add(Attributes.ARMOR, 0).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.STEP_HEIGHT, 1.1);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(ACT, 0);
        b.define(PART, 1);
        b.define(GONE, 0);
        b.define(BROKE, 0);
        b.define(SINCE, 0L);
        b.define(SIZE, GuyGeometry.SIZES[0]);
        b.define(WAS, GuyGeometry.SIZES[0]);
        b.define(AIM, new Vector3f());
        b.define(HOME, BlockPos.ZERO);
        b.define(THINGS, new CompoundTag());
        b.define(SINGS, false);
    }

    // ---------------------------------------------------------------- what he shows

    /** He begins {@code act}, meant for {@code aim} and landing {@code windup} ticks in. */
    public void act(GuyAct act, int windup, @Nullable Vec3 aim) {
        entityData.set(HOME, blockPosition());
        entityData.set(AIM, aim == null ? new Vector3f(0, -1000, 0) : aim.subtract(Vec3.atLowerCornerOf(blockPosition())).toVector3f());
        entityData.set(SINCE, level().getGameTime());
        entityData.set(ACT, act.ordinal() | (++acts & 1023) << 6 | windup << 16);
    }
    public void part(int part) { entityData.set(PART, part); }
    void sings(boolean now) { entityData.set(SINGS, now); }
    public boolean sings() { return entityData.get(SINGS); }
    public void gone(int mask) { entityData.set(GONE, mask); }
    public void broke(GuyBlade blade) { entityData.set(BROKE, blade.ordinal()); }
    /** How big his arm is, and what it was before it grew. */
    public void size(float now, float was) { entityData.set(WAS, was); entityData.set(SIZE, now); }
    public void show(List<GuyThing> all) { things = List.copyOf(all); entityData.set(THINGS, GuyThing.save(all)); }
    /** Time stood still where he is: what he does waits with him. */
    void waits() { entityData.set(SINCE, entityData.get(SINCE) + 1); }

    public GuyAct act() { return played != null ? played.act : GuyAct.values()[entityData.get(ACT) & 63]; }
    /** How many times he has begun something: another number is another blow. */
    public int count() { return played != null ? played.act.ordinal() : entityData.get(ACT) >> 6 & 1023; }
    /** In Peter's barn, and with his arm round the light until they come for him ({@code GuyMotion.hugs}): his eyes are shut. */
    public boolean asleep(float partial) { return act() == GuyAct.SLEEPS || act() == GuyAct.HUGS && drawn(partial) < com.jayptucker.heroesevolved.reborn.LastNightGeometry.Pulls.STIRS + 6; }
    public int windup() { return entityData.get(ACT) >> 16; }
    public int part() { return entityData.get(PART); }
    public int gone() { return entityData.get(GONE); }
    public GuyBlade broke() { return GuyBlade.values()[entityData.get(BROKE)]; }
    public float size() { return entityData.get(SIZE); }
    public float was() { return entityData.get(WAS); }
    public List<GuyThing> things() { return things; }
    /** Where what he does is meant for, or null. */
    public @Nullable Vec3 aim() {
        Vector3f aim = entityData.get(AIM);
        return aim.y < -500 ? null : Vec3.atLowerCornerOf(entityData.get(HOME)).add(aim.x, aim.y, aim.z);
    }
    /** Ticks since he began it. */
    public double age(float partial) { return Math.max(0, level().getGameTime() - entityData.get(SINCE) + (double) partial); }
    /** The same as it was designed, whatever pace this fight has. */
    public double drawn(float partial) { return played != null ? played.age : act().drawn(age(partial), windup()); }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (THINGS.equals(key) && level().isClientSide) things = GuyThing.load(entityData.get(THINGS));
    }

    // ---------------------------------------------------------------- where every bone of him is

    /** His body now, his feet at {@code at}. */
    public GuyPose pose(float partial, Vec3 at) {
        Vec3 aim = aim();
        return GuyMotion.pose(new GuyMotion.Show(act(), drawn(partial), size(), was(), part(), gone(), broke(), aim == null ? null : GuyRig.own(at, facing(partial), aim),
                played != null ? played.walked : walkedBefore + (walked - walkedBefore) * partial, pace(partial), tickCount + (double) partial));
    }
    /** How much of a walk he is in, 0 to 1. */
    public double pace(float partial) { return played != null ? played.pace : paceBefore + (pace - paceBefore) * partial; }
    public float facing(float partial) { return net.minecraft.util.Mth.rotLerp(partial, yBodyRotO, yBodyRot); }
    /** The middle of {@code blade} in the world, on the server. */
    public Vec3 blade(GuyBlade blade) {
        Map<GuyRig.Bone, GuyRig.Placed> bones = GuyRig.bones(pose(0, position()));
        Vec3[] edge = GuyRig.edge(position(), yBodyRot, bones, blade);
        return edge[0].lerp(edge[1], .55);
    }
    /** The middle of the forearm: where it splits. */
    public Vec3 arm() { return GuyRig.world(position(), yBodyRot, GuyRig.bones(pose(0, position())), GuyRig.Bone.CORE, 0, -16, 6); }

    // ---------------------------------------------------------------- his body

    @Override public void tick() {
        double x = getX(), z = getZ();
        super.tick();
        if (level().isClientSide) CLIENT.add(this);
        if (!level().isClientSide && fight != null && !fight.owns(this)) { discard(); return; }
        double gone = Math.hypot(getX() - x, getZ() - z);
        walkedBefore = walked;
        paceBefore = pace;
        boolean on = act() == GuyAct.STAND && gone > .01;
        if (on) walked += gone;
        pace += ((on ? 1 : 0) - pace) * (on ? .25 : .15);
        if (pace < .02) pace = 0;
    }
    /** All of him turns as one, and only as the fight says. */
    @Override protected float tickHeadTurn(float turned, float step) { yBodyRot = getYRot(); return step; }
    /** (On a screen he isn't walked about by himself: he goes where the server has him.) */
    public void face(float yaw) { setYRot(yaw); yBodyRot = yaw; setYHeadRot(yaw); }

    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override protected void registerGoals() {}
    @Override protected void customServerAiStep() {}
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean isPushable() { return false; }
    @Override protected void pushEntities() {}
    @Override protected boolean shouldDropLoot() { return false; }
    @Override public boolean canBeLeashed() { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 160 * 160; }
    @Override protected SoundEvent getAmbientSound() { return null; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.PLAYER_HURT; }
    @Override protected float getSoundVolume() { return 1.4F; }
    @Override public float getVoicePitch() { return .62F + random.nextFloat() * .08F; }
    @Override protected SoundEvent getDeathSound() { return null; }
    @Override public SoundSource getSoundSource() { return SoundSource.HOSTILE; }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || !Float.isFinite(amount) || amount <= 0) return false;
        if (BossGear.unstoppable(source) || fight == null) return super.hurt(source, amount);
        return fight.hurt(source, amount);
    }
    /** Past his own rules: what {@link GuyFight} let through. */
    boolean take(DamageSource source, float amount) { invulnerableTime = 0; return super.hurt(source, amount); }

    /** One of his blows: scaled to the fight, grown with the target's hearts, part of it past armour (combat/BossGear). */
    void strike(LivingEntity target, float amount, boolean heavy) {
        float total = amount * (fight == null ? 1 : fight.blows()) * BossGear.hearts(target) + (heavy && target instanceof Player ? target.getMaxHealth() * GuyGeometry.HEAVY_SHARE : 0);
        float pierce = total * GuyGeometry.PIERCE;
        target.invulnerableTime = 0;
        target.hurt(damageSources().mobAttack(this), total - pierce);
        // (Whoever went down to that is out of it already, and gets no more.)
        if (!target.isAlive() || fight != null && target instanceof ServerPlayer p && fight.out(p)) return;
        target.invulnerableTime = 0;
        target.hurt(new DamageSource(level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(DirectorEntity.NOON), this), pierce);
    }

    // ---------------------------------------------------------------- the split, as a lock

    @Override public BossLocks.Lock lock() { return fight != null && act() == GuyAct.SPLIT ? BossLocks.Lock.WEAK_POINT : null; }
    @Override public Vec3 aimPoint() { return arm(); }
    @Override public void answered(ServerPlayer player, BossLocks.Key key) { if (lock() != null) fight.wedge(player, key.strong() ? 2 : 1); }
    /** Anybody at all can push a bar from the yard into it. */
    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!held.is(Items.IRON_BARS) || act() != GuyAct.SPLIT) return super.mobInteract(player, hand);
        if (player instanceof ServerPlayer p && fight != null) { held.consume(1, p); fight.wedge(p, 2); }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    @Override public List<ServerPlayer> everyone() { return fight == null ? List.of() : fight.fighters(); }
}
