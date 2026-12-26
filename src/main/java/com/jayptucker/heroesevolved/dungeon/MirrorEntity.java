package com.jayptucker.heroesevolved.dungeon;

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
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * What the light of the lighthouse turns on ({@link Lighthouse}), and what it burns through. A creature, so whatever hits creatures hits
 * it, a hand on it does too, and every power can: a mirror goes a notch round for each blow, however hard, and never breaks.
 * <ul>
 *   <li>{@link Kind#HOUSE}: one on every floor. All the way round, it sends the lamp's light down the middle to the cellar;</li>
 *   <li>{@link Kind#LAMP}: three round the lamp room. Turned, it sends the keeper's own light back at him the next time that comes round;</li>
 *   <li>{@link Kind#PLATE}: the iron over each floor of the cellar, thin with rust. Heat goes through it, and first there has to be
 *   light enough to make the heat with ({@code reborn/Undercroft});</li>
 *   <li>{@link Kind#LENS}: the lamp itself, while it stands on its foot ({@code keeper/KeeperFight} says what a hand on it does).</li>
 * </ul>
 * Drawn by {@code client/effects/setpiece/LighthouseArt}.
 */
public final class MirrorEntity extends Monster implements BossLocks.Lockable {
    public enum Kind { HOUSE, LAMP, PLATE, LENS }
    private static final EntityDataAccessor<Integer> WHICH = SynchedEntityData.defineId(MirrorEntity.class, EntityDataSerializers.INT);
    /** How far round it is, in notches; of a plate, how far through. */
    private static final EntityDataAccessor<Float> ROUND = SynchedEntityData.defineId(MirrorEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Boolean> SPENT = SynchedEntityData.defineId(MirrorEntity.class, EntityDataSerializers.BOOLEAN);
    /** Ticks between two notches, so that one swing of something fast isn't all of them; and what a plate takes for each of its own. */
    static final int BETWEEN = 7;
    static final float PLATE = 11;

    /** What happens as it is turned, told by whoever stood it there: false, and it doesn't. */
    public interface Turned { boolean by(MirrorEntity glass, ServerPlayer player, float to); }

    private static final Set<MirrorEntity> CLIENT = Collections.newSetFromMap(new WeakHashMap<>());
    /** Those this client can see, for the art. */
    public static Set<MirrorEntity> client() { CLIENT.removeIf(Entity::isRemoved); return CLIENT; }

    private Run run;
    private Turned turned;
    private Vec3 stands;
    private int since;
    /** The client's own: how far round it is drawn, following {@link #round}. */
    public float drawn, drawnBefore;

    public MirrorEntity(EntityType<? extends MirrorEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setPersistenceRequired();
        xpReward = 0;
    }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.MOVEMENT_SPEED, 0);
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder b) { super.defineSynchedData(b); b.define(WHICH, 0); b.define(ROUND, 0F); b.define(SPENT, false); }
    @Override protected void registerGoals() {}
    @Override protected boolean shouldDespawnInPeaceful() { return false; }

    /** Stands one of them at {@code at}, looking {@code yaw}. */
    public static MirrorEntity stand(Run run, Kind kind, int index, Vec3 at, float yaw, Turned turned) {
        MirrorEntity m = ModEntities.LIGHTHOUSE_MIRROR.get().create(run.level);
        if (m == null) return null;
        m.run = run;
        m.turned = turned;
        m.stands = at;
        m.entityData.set(WHICH, kind.ordinal() * 16 + index);
        m.moveTo(at.x, at.y, at.z, yaw, 0);
        m.setYHeadRot(yaw);
        m.setYBodyRot(yaw);
        run.level.addFreshEntity(m);
        return m;
    }

    @Override protected EntityDimensions getDefaultDimensions(Pose pose) { return switch (kind()) { case PLATE -> EntityDimensions.fixed(2.8F, .8F); case LENS -> EntityDimensions.fixed(2.6F, 4.3F); default -> super.getDefaultDimensions(pose); }; }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> changed) { super.onSyncedDataUpdated(changed); if (WHICH.equals(changed)) refreshDimensions(); }

    public Kind kind() { return Kind.values()[Math.clamp(entityData.get(WHICH) / 16, 0, Kind.values().length - 1)]; }
    public int index() { return entityData.get(WHICH) % 16; }
    public float round() { return entityData.get(ROUND); }
    /** How many notches it has. */
    public int notches() { return switch (kind()) { case LAMP -> 1; case LENS -> 2; default -> LighthouseGeometry.NOTCHES; }; }
    public boolean turnedRound() { return round() >= notches(); }
    /** A lamp mirror that has shown him his face, and is cracked right across: it won't again. */
    public boolean spent() { return entityData.get(SPENT); }

    public void round(float to) { entityData.set(ROUND, Math.clamp(to, 0, notches())); }
    public void spend(boolean now) { entityData.set(SPENT, now); }

    @Override public void tick() {
        super.tick();
        setDeltaMovement(Vec3.ZERO);
        if (level().isClientSide) {
            CLIENT.add(this);
            drawnBefore = drawn;
            if (tickCount < 3) drawnBefore = drawn = round();
            drawn += (round() - drawn) * .22F;
            return;
        }
        since++;
        if (run == null || Dungeons.run(run.plan.name()) != run) { discard(); return; }
        if (stands != null && position().distanceToSqr(stands) > 1e-4) setPos(stands);
    }
    /** (The lamp is iron and glass, and nobody walks through it.) */
    @Override public boolean canBeCollidedWith() { return kind() == Kind.LENS && isAlive(); }
    @Override public boolean isPushable() { return false; }
    @Override protected void pushEntities() {}
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override protected SoundEvent getAmbientSound() { return null; }
    @Override public boolean isInvulnerableTo(DamageSource source) {
        return source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING) || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.CRAMMING)
                || super.isInvulnerableTo(source);
    }

    // ---------------------------------------------------------------- a hand on it, a blow, a power
    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || kind() == Kind.PLATE || turnedRound()) return InteractionResult.PASS;
        if (player instanceof ServerPlayer p) { notch(p, 1); p.swing(hand, true); }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }
    @Override public BossLocks.Lock lock() { return kind() == Kind.LENS ? BossLocks.Lock.ROOM_WEAPON : turnedRound() ? null : BossLocks.Lock.SHIELD; }
    @Override public Vec3 aimPoint() { return getBoundingBox().getCenter(); }
    @Override public void answered(ServerPlayer player, BossLocks.Key key) { notch(player, key.strong() ? 2 : 1); }
    @Override public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || !Float.isFinite(amount) || amount <= 0 || BossGear.unstoppable(source) || isInvulnerableTo(source)) return false;
        if (!(source.getEntity() instanceof LivingEntity by) || by instanceof EndbornEntity) return false;
        ServerPlayer p = by instanceof ServerPlayer player ? player : null;
        // (The lamp has to know what it was, too: leaves, rust or weight.)
        if (kind() != Kind.PLATE) return notch(p, BossLocks.plain(source) ? 1 : 2);
        float factor = BossLocks.hitFactor(source, BossLocks.Lock.SHIELD);
        return factor > 0 && notch(p, Math.min(1, amount * factor / PLATE));
    }

    /** It goes round by {@code by}; true if it did. */
    private boolean notch(ServerPlayer p, float by) {
        if (turnedRound() && kind() != Kind.LENS || since < BETWEEN) return false;
        since = 0;
        float to = Math.min(notches(), round() + by);
        if (turned != null && !turned.by(this, p, to)) return false;
        round(to);
        if (kind() == Kind.PLATE) level().playSound(null, getX(), getY(), getZ(), SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, .8F, 1.5F - .2F * to);
        else {
            level().playSound(null, getX(), getY(), getZ(), SoundEvents.COPPER_TRAPDOOR_OPEN, SoundSource.BLOCKS, 1.2F, .6F + .15F * to);
            if (turnedRound()) level().playSound(null, getX(), getY(), getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 2, .8F);
        }
        return true;
    }
}
