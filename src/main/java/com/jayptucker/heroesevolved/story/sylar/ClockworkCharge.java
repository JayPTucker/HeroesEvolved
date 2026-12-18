package com.jayptucker.heroesevolved.story.sylar;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * Sylar's clockwork ({@link SylarUltimatum}): a brass drum the size of a loaf, its face a clock whose hand closes on twelve,
 * left somewhere in a village, or a collar of the same works round a villager's neck. It does nothing of its own: the
 * Ultimatum keeps its schedule on the server and tells it what to show ({@link #fuse}, {@link #undone}, {@link #collar}),
 * and {@code client/effects/setpiece/ChargeArt} draws it from those (no renderer of its own).
 * <p>
 * It is a creature on purpose, so every power that holds a creature holds it ({@code gifted/Mercy.held}: frozen, stopped,
 * gripped, shackled, bubbled), it can be carried (sneak and use), soaked and switched off. It can't be killed: blows go to
 * {@link SylarUltimatum#struck}, which decides what each does to the works. Never saved: a restart ends the Ultimatum.
 */
public class ClockworkCharge extends Mob {
    private static final EntityDataAccessor<Integer> FUSE = SynchedEntityData.defineId(ClockworkCharge.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> UNDONE = SynchedEntityData.defineId(ClockworkCharge.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> COLLAR = SynchedEntityData.defineId(ClockworkCharge.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> STOPPED = SynchedEntityData.defineId(ClockworkCharge.class, EntityDataSerializers.BOOLEAN);
    private static final Set<ClockworkCharge> CLIENT = Collections.newSetFromMap(new WeakHashMap<>());

    public ClockworkCharge(EntityType<? extends ClockworkCharge> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setSilent(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(FUSE, 0);
        b.define(UNDONE, 0);
        b.define(COLLAR, false);
        b.define(STOPPED, false);
    }

    /** Ticks left on its clock (what its hand shows). */
    public int fuse() { return entityData.get(FUSE); }
    void fuse(int ticks) { entityData.set(FUSE, Math.max(0, ticks)); }
    /** How far someone has got undoing it, out of {@link SylarUltimatum#UNDO}. */
    public int undone() { return entityData.get(UNDONE); }
    void undone(int ticks) { entityData.set(UNDONE, Math.max(0, ticks)); }
    /** Worn round a hostage's neck, not left on the ground. */
    public boolean collar() { return entityData.get(COLLAR); }
    void collar(boolean on) { entityData.set(COLLAR, on); setNoGravity(on); noPhysics = on; }
    /** Stopped for good: its hand stands still and its glow is out. */
    public boolean stopped() { return entityData.get(STOPPED); }
    void stopped(boolean on) { entityData.set(STOPPED, on); }

    @Override protected void registerGoals() {}

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) CLIENT.add(this);
        else if (!SylarUltimatum.owns(this)) discard();
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (com.jayptucker.heroesevolved.combat.BossGear.unstoppable(source)) return super.hurt(source, amount);
        if (!level().isClientSide) SylarUltimatum.struck(this, source);
        return false;
    }

    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        // Sneaking is carrying (events/EntityCarryEvents), which comes first; a plain use works at the clock.
        if (player.isShiftKeyDown() || hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer sp) SylarUltimatum.tinker(sp);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override public boolean isPushable() { return !collar(); }
    @Override protected void doPush(net.minecraft.world.entity.Entity entity) {}
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean canBeLeashed() { return false; }

    /** The charges this client knows of, for the art. */
    public static Set<ClockworkCharge> client() {
        CLIENT.removeIf(net.minecraft.world.entity.Entity::isRemoved);
        return CLIENT;
    }
}
