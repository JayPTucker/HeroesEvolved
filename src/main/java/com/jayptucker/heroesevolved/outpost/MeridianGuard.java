package com.jayptucker.heroesevolved.outpost;

import com.jayptucker.heroesevolved.weapons.Holstered;
import com.jayptucker.heroesevolved.weapons.Jamming;
import com.jayptucker.heroesevolved.weapons.PowerWeapons;
import com.jayptucker.heroesevolved.weapons.Stun;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;

/**
 * One of the Bureau of Meridian Survey's guards at Noonday (docs/meridian.md): a slate field coat with an orange band on
 * the arm, a peaked cap, a TaCZ pistol on the hip. They stand where the drawing's {@code @guard} cells put them and stay
 * there. Someone who comes near is told to turn round, once; whoever doesn't, or hurts one of them, has every guard on the
 * site after them ({@link Meridian} decides who). Not one of the old world's Company: nobody they beat is carried off.
 */
public final class MeridianGuard extends PathfinderMob implements Holstered {
    /** How many skins there are: {@code tools/generate-outpost-art.py} draws them. */
    public static final int LOOKS = 4;
    public static final double RANGE = 20;
    /** Ticks: raising the gun to fire, between the two shots of a pair, after a pair, drawing, and changing magazines. */
    static final int AIM = 16, GAP = 4, COOLDOWN = 34, DRAW = 8, RELOAD = 44;

    private static final EntityDataAccessor<Boolean> AIMING = SynchedEntityData.defineId(MeridianGuard.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<ItemStack> HOLSTER = SynchedEntityData.defineId(MeridianGuard.class, EntityDataSerializers.ITEM_STACK);

    private @Nullable BlockPos post;
    private ItemStack pistol = ItemStack.EMPTY;
    private boolean started;
    private int warning, quiet;
    private @Nullable LivingEntity warned;

    public MeridianGuard(EntityType<? extends MeridianGuard> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setCanPickUpLoot(false);
        xpReward = 8;
        if (getNavigation() instanceof GroundPathNavigation ground) { ground.setCanOpenDoors(true); ground.setCanPassDoors(true); }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 24).add(Attributes.MOVEMENT_SPEED, .3).add(Attributes.ATTACK_DAMAGE, 4)
                .add(Attributes.FOLLOW_RANGE, 48).add(Attributes.ARMOR, 4);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(AIMING, false);
        builder.define(HOLSTER, ItemStack.EMPTY);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new WarnGoal());
        goalSelector.addGoal(1, new GunGoal());
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, true));   // a jammed gun, or no TaCZ
        goalSelector.addGoal(3, new OpenDoorGoal(this, true));
        goalSelector.addGoal(4, new PostGoal());
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 10));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        // A player who hurts one is Meridian's to name, so that everyone on the site hears of it.
        targetSelector.addGoal(1, new HurtByTargetGoal(this, Player.class, MeridianGuard.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Mob.class, 5, true, false, Meridian::monster) {
            @Override protected double getFollowDistance() { return RANGE; }
        });
    }

    /** Which skin: theirs for good. */
    public int look() { return Math.floorMod(getUUID().hashCode(), LOOKS); }
    public boolean aiming() { return entityData.get(AIMING); }
    public boolean armed() { return !pistol.isEmpty(); }
    public @Nullable BlockPos post() { return post; }
    @Override public ItemStack holstered() { return entityData.get(HOLSTER); }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (!started) start();
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || distanceToSqr(target) > 48 * 48 || target instanceof Player p && !Meridian.wanted(p))) { setTarget(null); target = null; }
        if ((tickCount + getId()) % 10 == 0) Meridian.watch(this);
        if (target != null || warning > 0) quiet = 0;
        else if (!getMainHandItem().isEmpty() && ++quiet > 40) holster();
        if (target == null && tickCount % 100 == 0) heal(1);
    }

    /** Their gun: made here and not as they are created, which is while the world is being made, on another thread. */
    private void start() {
        started = true;
        if (post == null) post = blockPosition();
        pistol = PowerWeapons.gun(PowerWeapons.AGENT_PISTOL);
        entityData.set(HOLSTER, pistol);
        setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        setDropChance(EquipmentSlot.MAINHAND, 0);
    }

    private void holster() {
        entityData.set(AIMING, false);
        entityData.set(HOLSTER, pistol);
        setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
    }

    private void draw() {
        entityData.set(HOLSTER, ItemStack.EMPTY);
        setItemSlot(EquipmentSlot.MAINHAND, pistol);
        PowerWeapons.draw(this);
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.HOSTILE, 0.8F, 1.1F);
    }

    /** Draws on {@code who} and holds it there, without firing: that is their one warning. */
    void warn(LivingEntity who) { warned = who; warning = Meridian.WARNING; }

    /** Sent out to {@code at}, which is where they stand from now on. */
    public void sent(BlockPos at) { post = at; }

    /** Calls everything off. */
    public void standDown() {
        setTarget(null);
        warning = 0;
        if (!getMainHandItem().isEmpty()) holster();
    }

    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.PLAYER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.PLAYER_DEATH; }
    @Override public SoundSource getSoundSource() { return SoundSource.HOSTILE; }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (post != null) tag.putLong("post", post.asLong());
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("post")) post = BlockPos.of(tag.getLong("post"));
    }

    // ------------------------------------------------------------------
    // Goals
    // ------------------------------------------------------------------

    private final class WarnGoal extends Goal {
        WarnGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() { return warning > 0 && getTarget() == null && !pistol.isEmpty(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { getNavigation().stop(); draw(); }
        @Override public void stop() { warning = 0; entityData.set(AIMING, false); }
        @Override public void tick() {
            if (warned == null || !warned.isAlive() || distanceToSqr(warned) > 32 * 32) { warning = 0; return; }
            warning--;
            getLookControl().setLookAt(warned, 30, 30);
            entityData.set(AIMING, Meridian.WARNING - warning > DRAW);
        }
    }

    /** Stops to shoot, a pair at a time, with none of the others in the way. */
    private final class GunGoal extends Goal {
        private int aim, cooldown, drawing, reloading, fired;

        GunGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            LivingEntity target = getTarget();
            return target != null && target.isAlive() && !pistol.isEmpty() && !Jamming.jammed(MeridianGuard.this) && distanceToSqr(target) < 40 * 40;
        }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { aim = fired = 0; }
        @Override public void stop() { entityData.set(AIMING, false); }

        @Override public void tick() {
            LivingEntity target = getTarget();
            if (target == null) return;
            if (cooldown > 0) cooldown--;
            getLookControl().setLookAt(target, 30, 30);
            if (Stun.held(MeridianGuard.this)) { lower(); return; }
            if (getMainHandItem() != pistol) { draw(); drawing = DRAW; reloading = 0; return; }
            if (reloading > 0) { if (--reloading == 0) PowerWeapons.reload(pistol); return; }
            if (drawing > 0) { drawing--; return; }
            if (distanceToSqr(target) > RANGE * RANGE || !getSensing().hasLineOfSight(target) || !Meridian.clear(MeridianGuard.this, target)) {
                lower();
                getNavigation().moveTo(target, 1.0);
                return;
            }
            getNavigation().stop();
            if (cooldown > 0) return;
            entityData.set(AIMING, true);
            if (++aim < (fired > 0 ? GAP : AIM)) return;
            aim = 0;
            String result = PowerWeapons.fire(MeridianGuard.this, target.getBoundingBox().getCenter());
            swing(InteractionHand.MAIN_HAND);
            if ("NO_AMMO".equals(result) || PowerWeapons.rounds(pistol) <= 0) { reloading = RELOAD; lower(); return; }
            if ("SUCCESS".equals(result) && ++fired < 2) return;
            fired = 0;
            cooldown = COOLDOWN;
            entityData.set(AIMING, false);
        }

        private void lower() { aim = 0; entityData.set(AIMING, false); }
    }

    /** Back to where they stand, after a chase. */
    private final class PostGoal extends Goal {
        private int pause;
        PostGoal() { setFlags(EnumSet.of(Flag.MOVE)); }
        @Override public boolean canUse() { return getTarget() == null && post != null && !post.closerToCenterThan(position(), 1.6); }
        @Override public void start() { pause = 20; }
        @Override public void stop() { getNavigation().stop(); }
        @Override public void tick() {
            if (pause > 0) { pause--; return; }
            if (!getNavigation().isDone()) return;
            getNavigation().moveTo(post.getX() + .5, post.getY(), post.getZ() + .5, 0.8);
            pause = 20;
        }
    }
}
