package com.jayptucker.heroesevolved.wither;

import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The brass spool bolted to the Ossuary's floor north of the dais, that Claire's thread runs through on its way from her
 * to the Wither's star ({@link ClaireCage}). It is a lock ({@link BossLocks.Lock#SHIELD}, which every power answers): a
 * power's blows count by the table, an aimed answer takes a share at once, plain weapons do half, and a skull sent back
 * breaks it outright. Broken, the thread is cut for {@link WitherGeometry#CLAIRE_CUT} ticks and the Wither reels. Drawn
 * by {@code WitherArt} from the Wither's synced state; this entity is only its body.
 */
public final class ClaireSpool extends Monster implements BossLocks.Lockable {
    private RiftWitherEntity boss;
    private int lastStruck = -100;

    public ClaireSpool(EntityType<? extends ClaireSpool> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setPersistenceRequired();
        xpReward = 0;
    }
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 60)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.MOVEMENT_SPEED, 0).add(Attributes.ARMOR, 0);
    }
    @Override protected void registerGoals() {}

    /** A whole spool for {@code boss}, with {@code health}. */
    static ClaireSpool form(RiftWitherEntity boss, float health) {
        ClaireSpool spool = com.jayptucker.heroesevolved.registry.ModEntities.CLAIRE_SPOOL.get().create(boss.level());
        if (spool == null) return null;
        spool.boss = boss;
        spool.getAttribute(Attributes.MAX_HEALTH).setBaseValue(health);
        spool.setHealth(health);
        Vec3 at = WitherGeometry.spool();
        spool.moveTo(at.x, at.y, at.z, 0, 0);
        boss.level().addFreshEntity(spool);
        return spool;
    }
    RiftWitherEntity boss() { return boss; }

    @Override public void tick() {
        super.tick();
        setDeltaMovement(Vec3.ZERO);
        if (level().isClientSide) return;
        if (boss == null || boss.isRemoved() || boss.claire == null || boss.claire.spool != this) { discard(); return; }
        Vec3 at = WitherGeometry.spool();
        if (position().distanceToSqr(at) > 1e-4) setPos(at);
    }
    @Override public boolean isPushable() { return false; }
    @Override protected void pushEntities() {}
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean isInvulnerableTo(DamageSource source) {
        return source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING) || source.is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)
                || source.is(net.minecraft.world.damagesource.DamageTypes.CRAMMING) || super.isInvulnerableTo(source);
    }
    @Override protected SoundEvent getAmbientSound() { return null; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.CHAIN_HIT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.CHAIN_BREAK; }
    @Override public net.minecraft.network.chat.Component getName() {
        return net.minecraft.network.chat.Component.translatable("entity.heroesevolved.claire_spool");
    }

    // ---------------------------------------------------------------- the lock

    @Override public BossLocks.Lock lock() {
        if (boss == null || !boss.fighting() || boss.arriving() || boss.speaking() || boss.claire == null || boss.claire.cut()) return null;
        return BossLocks.Lock.SHIELD;
    }
    @Override public Vec3 aimPoint() { return getBoundingBox().getCenter(); }
    @Override public void answered(ServerPlayer player, BossLocks.Key key) {
        if (lock() == null) return;
        float share = key.strong() ? BossLocks.STRONG_AIMED : BossLocks.GOOD_AIMED;
        if (com.jayptucker.heroesevolved.amplify.Amplification.surged(player)) share *= BossLocks.SURGED;
        Vec3 from = player.getEyePosition().add(player.getLookAngle().scale(.6)).add(0, -.25, 0);
        SetPiecePayload.sendSeeded((ServerLevel) level(), Piece.WITHER_KEY, from, aimPoint(), 1, this, 0,
                key.role().ordinal() | (key.strong() ? 1 << 5 : 0));
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.CHAIN_HIT, SoundSource.HOSTILE, 1.6F, .7F);
        take(getMaxHealth() * share, player);
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || !Float.isFinite(amount) || amount <= 0) return false;
        if (com.jayptucker.heroesevolved.combat.BossGear.unstoppable(source)) return super.hurt(source, amount);
        BossLocks.Lock lock = lock();
        if (lock == null) {
            if (tickCount - lastStruck > 10 && source.getEntity() instanceof ServerPlayer) {
                lastStruck = tickCount;
                level().playSound(null, getX(), getY(), getZ(), SoundEvents.CHAIN_HIT, SoundSource.HOSTILE, 1, .5F);
            }
            return false;
        }
        if (isInvulnerableTo(source)) return false;
        ServerPlayer by = source.getEntity() instanceof ServerPlayer p ? p : null;
        if (by != null && WitherArena.sheltered(by)) return false;
        if (source.getDirectEntity() instanceof RiftSkull skull && skull.returned()) {
            take(getMaxHealth() * 2, by);
            return true;
        }
        float factor = BossLocks.hitFactor(source, lock);
        if (factor <= 0) return false;
        take(Math.min(amount * factor, getMaxHealth() * .6F), by);
        return true;
    }

    /** Takes {@code amount}; at nothing left the spool bursts and the thread is cut. */
    void take(float amount, ServerPlayer by) {
        if (isRemoved() || boss == null || boss.claire == null) return;
        float left = getHealth() - amount;
        lastStruck = tickCount;
        if (left > 0) {
            setHealth(left);
            boss.claire.sync(boss);
            SetPiecePayload.sendSeeded((ServerLevel) level(), Piece.WITHER_CRACK, aimPoint(), aimPoint(), 1, this, 0, 8 + Math.round(7 * (1 - left / getMaxHealth())));
            level().playSound(null, getX(), getY(), getZ(), SoundEvents.CHAIN_HIT, SoundSource.HOSTILE, 1.2F, .6F + .6F * left / getMaxHealth());
            return;
        }
        setHealth(0);
        boss.claire.cut(boss, by);
        discard();
    }
}
