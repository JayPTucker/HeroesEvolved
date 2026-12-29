package com.jayptucker.heroesevolved.signal;

import com.jayptucker.heroesevolved.combat.BossGear;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity;
import com.jayptucker.heroesevolved.dungeon.Run;
import com.jayptucker.heroesevolved.registry.ModEntities;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;

import static com.jayptucker.heroesevolved.signal.SignalGeometry.*;

/**
 * An iron lever by the line of the 9:14 ({@code dungeon/Tunnel}). A creature, so a hand on it does, and so does every power that hits creatures. It is held, not
 * switched: it goes over for as long as somebody stays on it, and comes back by itself.
 * <ul>
 *   <li>{@link Kind#SIGNAL}: on the way in. Over, the line is at red;</li>
 *   <li>{@link Kind#POINTS}: in the hall. It is heavy, and goes over a little at a time; all the way, and the 9:14 takes the other road.</li>
 * </ul>
 * Drawn by {@code client/effects/setpiece/TunnelArt}.
 */
public final class SignalLever extends Monster implements BossLocks.Lockable {
    public enum Kind { SIGNAL, POINTS }
    private static final EntityDataAccessor<Integer> WHICH = SynchedEntityData.defineId(SignalLever.class, EntityDataSerializers.INT);
    /** How far over it is, 0 to 1. */
    private static final EntityDataAccessor<Float> OVER = SynchedEntityData.defineId(SignalLever.class, EntityDataSerializers.FLOAT);

    private static final Set<SignalLever> CLIENT = Collections.newSetFromMap(new WeakHashMap<>());
    /** Those this client can see, for the art. */
    public static Set<SignalLever> client() { CLIENT.removeIf(Entity::isRemoved); return CLIENT; }

    private Run run;
    private Vec3 stands;
    /** Whose hands are on it, and until when; and until when a power has it by itself. */
    private final Map<UUID, Integer> hands = new HashMap<>();
    private int held;
    /** The client's own: how far over it is drawn. */
    public float drawn, drawnBefore;

    public SignalLever(EntityType<? extends SignalLever> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setPersistenceRequired();
        xpReward = 0;
    }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.MOVEMENT_SPEED, 0);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { super.defineSynchedData(b); b.define(WHICH, 0); b.define(OVER, 0F); }
    @Override protected void registerGoals() {}
    @Override protected boolean shouldDespawnInPeaceful() { return false; }

    /** Stands one of them at {@code at}, its handle towards {@code yaw}. */
    public static SignalLever stand(Run run, Kind kind, int index, Vec3 at, float yaw) {
        SignalLever m = ModEntities.SIGNAL_LEVER.get().create(run.level);
        if (m == null) return null;
        m.run = run;
        m.stands = at;
        m.entityData.set(WHICH, kind.ordinal() * 16 + index);
        m.moveTo(at.x, at.y, at.z, yaw, 0);
        m.setYHeadRot(yaw);
        m.setYBodyRot(yaw);
        run.level.addFreshEntity(m);
        return m;
    }

    public Kind kind() { return Kind.values()[Math.clamp(entityData.get(WHICH) / 16, 0, Kind.values().length - 1)]; }
    public int index() { return entityData.get(WHICH) % 16; }
    public float over() { return entityData.get(OVER); }
    public boolean allOver() { return over() >= 1; }
    public void over(float to) { entityData.set(OVER, Math.clamp(to, 0, 1)); }
    /** Whether anybody, or anything of theirs, is on it now. */
    public boolean held() { return tickCount <= held || !hands.isEmpty(); }

    @Override public void tick() {
        super.tick();
        setDeltaMovement(Vec3.ZERO);
        if (level().isClientSide) {
            CLIENT.add(this);
            drawnBefore = drawn;
            if (tickCount < 3) drawnBefore = drawn = over();
            drawn += (over() - drawn) * .35F;
            return;
        }
        if (run == null || Dungeons.run(run.plan.name()) != run) { discard(); return; }
        if (stands != null && position().distanceToSqr(stands) > 1e-4) setPos(stands);
        hands.values().removeIf(until -> tickCount > until);
        float was = over();
        if (kind() == Kind.SIGNAL) over(was + (held() ? .2F : -.2F));
        // A hand each, two at the most; let go of, it creeps back.
        else if (was < 1) over(held() ? was + Math.max(1, Math.min(2, hands.size())) / (float) POINTS_ALONE : was - 1F / POINTS_ALONE);
        if (was < 1 && over() >= 1) sound(SoundEvents.ANVIL_PLACE, 1.2F, .7F);
        else if (was > 0 && over() <= 0) sound(SoundEvents.IRON_TRAPDOOR_CLOSE, 1, .6F);
        else if (over() > was && tickCount % 8 == 0) sound(SoundEvents.CHAIN_STEP, 1.2F, .6F + .5F * over());
    }
    private void sound(SoundEvent s, float volume, float pitch) { level().playSound(null, getX(), getY(), getZ(), s, SoundSource.BLOCKS, volume, pitch); }

    @Override public boolean isPushable() { return false; }
    @Override protected void pushEntities() {}
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override protected SoundEvent getAmbientSound() { return null; }
    @Override public boolean isInvulnerableTo(DamageSource source) {
        return source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING) || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.CRAMMING) || super.isInvulnerableTo(source);
    }

    // ---------------------------------------------------------------- a hand on it, a power
    /** (The game asks again every four ticks for as long as the button is down.) */
    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer p) hold(p);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    /** A hand of {@code p}'s is on it. */
    public void hold(ServerPlayer p) { hands.put(p.getUUID(), tickCount + HAND); }
    /** Something of somebody's has it for {@code ticks}, and has put it over by {@code share}. */
    public void takes(int ticks, float share) {
        held = Math.max(held, tickCount + ticks);
        if (kind() == Kind.POINTS && !allOver()) over(over() + share);
    }
    @Override public BossLocks.Lock lock() { return BossLocks.Lock.ROOM_WEAPON; }
    @Override public Vec3 aimPoint() { return getBoundingBox().getCenter(); }
    @Override public void answered(ServerPlayer player, BossLocks.Key key) { takes(key.strong() ? 100 : 60, key.strong() ? 1 : .5F); }
    @Override public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || !Float.isFinite(amount) || amount <= 0 || BossGear.unstoppable(source) || isInvulnerableTo(source)) return false;
        if (!(source.getEntity() instanceof ServerPlayer p) || source.getEntity() instanceof EndbornEntity) return false;
        if (BossLocks.plain(source)) { hold(p); return true; }
        BossLocks.Key key = BossLocks.key(p, BossLocks.Lock.ROOM_WEAPON);
        takes(key != null && key.strong() ? 60 : 30, key != null && key.strong() ? .5F : .25F);
        return true;
    }
}
