package com.jayptucker.heroesevolved.signal;

import com.jayptucker.heroesevolved.combat.BossGear;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.registry.ModEntities;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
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

import static com.jayptucker.heroesevolved.signal.SignalGeometry.*;

/**
 * One blow of the Signalman's, hanging over the place it is meant for until the red goes: his hammer, or a counterweight off the gantry. A creature, so
 * a hand on it does, and so does every power that hits creatures: hit it often enough and it never comes down. {@link SignalFight} says when it does.
 */
public final class HangingBlow extends Monster implements BossLocks.Lockable {
    /** Whether it is a counterweight, how many plain hits it still stands, whether it will come out over his own head, and the tick it is let go (0: it hangs). */
    private static final EntityDataAccessor<Boolean> WEIGHT = SynchedEntityData.defineId(HangingBlow.class, EntityDataSerializers.BOOLEAN), SENT = SynchedEntityData.defineId(HangingBlow.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> LEFT = SynchedEntityData.defineId(HangingBlow.class, EntityDataSerializers.INT), WARNS = SynchedEntityData.defineId(HangingBlow.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Long> FALLS_AT = SynchedEntityData.defineId(HangingBlow.class, EntityDataSerializers.LONG);

    private static final Set<HangingBlow> CLIENT = Collections.newSetFromMap(new WeakHashMap<>());
    /** Those this client can see, for the art. */
    public static Set<HangingBlow> client() { CLIENT.removeIf(Entity::isRemoved); return CLIENT; }

    @Nullable SignalFight fight;
    /** The place it is over, on the floor. */
    private Vec3 mark = Vec3.ZERO;
    /** Whether red has had it since it was swung, and how long it has been over somebody with nothing to hold it. */
    boolean held;
    int loose;

    public HangingBlow(EntityType<? extends HangingBlow> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setPersistenceRequired();
        xpReward = 0;
    }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.MOVEMENT_SPEED, 0);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(WEIGHT, false); b.define(SENT, false); b.define(LEFT, BREAKS); b.define(WARNS, 0); b.define(FALLS_AT, 0L);
    }
    @Override protected void registerGoals() {}
    @Override protected boolean shouldDespawnInPeaceful() { return false; }

    static @Nullable HangingBlow over(SignalFight fight, ServerLevel level, Vec3 mark, boolean weight, int warns) {
        HangingBlow b = ModEntities.SIGNAL_BLOW.get().create(level);
        if (b == null) return null;
        b.fight = fight;
        b.mark = mark;
        b.entityData.set(WEIGHT, weight);
        b.entityData.set(WARNS, warns);
        float yaw = level.random.nextInt(8) * 45 + 12;
        b.moveTo(mark.x, mark.y + TAP_FROM, mark.z, yaw, 0);
        b.setYBodyRot(yaw);
        level.addFreshEntity(b);
        return b;
    }

    public boolean weight() { return entityData.get(WEIGHT); }
    public boolean sent() { return entityData.get(SENT); }
    /** How many plain hits it still stands. */
    public int left() { return entityData.get(LEFT); }
    /** How long it is over somebody where nothing holds it, and the tick it was let go of, or 0. */
    public int warns() { return entityData.get(WARNS); }
    public long fallsAt() { return entityData.get(FALLS_AT); }
    public Vec3 mark() { return level().isClientSide ? position().subtract(0, TAP_FROM, 0) : mark; }
    void send() { entityData.set(SENT, true); }
    /** It is let go of now. */
    void falls() { if (fallsAt() == 0) entityData.set(FALLS_AT, level().getGameTime()); }

    @Override public void tick() {
        super.tick();
        setDeltaMovement(Vec3.ZERO);
        if (level().isClientSide) { CLIENT.add(this); return; }
        if (fight == null || !fight.owns(this)) discard();
    }

    @Override public boolean isPushable() { return false; }
    @Override protected void pushEntities() {}
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override protected @Nullable SoundEvent getAmbientSound() { return null; }
    @Override public BossLocks.Lock lock() { return BossLocks.Lock.ROOM_WEAPON; }
    @Override public Vec3 aimPoint() { return getBoundingBox().getCenter(); }
    @Override public void answered(ServerPlayer player, BossLocks.Key key) { hit(player, key.strong() ? BREAKS : 2); }
    @Override public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || !Float.isFinite(amount) || amount <= 0 || BossGear.unstoppable(source) || fallsAt() > 0) return false;
        if (!(source.getEntity() instanceof ServerPlayer p)) return false;
        if (BossLocks.plain(source)) { hit(p, 1); return true; }
        BossLocks.Key key = BossLocks.key(p, BossLocks.Lock.ROOM_WEAPON);
        boolean breaks = key != null && key.strong() || BossLocks.has(p, NewPowers.HEAVYWEIGHT) || BossLocks.has(p, NewPowers.SUNBORN) || BossLocks.has(p, NewPowers.ENTROPY);
        hit(p, breaks ? BREAKS : 2);
        return true;
    }
    private void hit(ServerPlayer by, int hard) {
        if (fallsAt() > 0 || isRemoved()) return;
        int left = left() - hard;
        entityData.set(LEFT, Math.max(0, left));
        level().playSound(null, getX(), getY(), getZ(), left > 0 ? SoundEvents.ANVIL_PLACE : SoundEvents.SHIELD_BREAK, SoundSource.HOSTILE, 1.2F, left > 0 ? 1.5F : .7F);
        if (left <= 0) { if (fight != null) fight.broken(this, by); discard(); }
    }
}
