package com.jayptucker.heroesevolved.town;

import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.weapons.Holstered;
import com.jayptucker.heroesevolved.weapons.Jamming;
import com.jayptucker.heroesevolved.weapons.PowerWeapons;
import com.jayptucker.heroesevolved.weapons.Stun;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.EnumSet;
import java.util.List;

/**
 * One of a town's police: someone in a navy uniform who keeps the desk at the station or walks the town's streets, with a
 * TaCZ pistol on their hip. It stays there until a monster comes near or someone hurts one of the town's people
 * ({@link Police} decides who has). A person is warned first, then tased, and only shot at if they still don't stop.
 * Two start at each station, at the {@code @officer} cells of its drawing; one who dies is replaced the next day.
 */
public final class PoliceOfficerEntity extends PathfinderMob implements Holstered {
    /** How many skins there are: {@code tools/GenerateCivilianSkins.java} draws them. */
    public static final int LOOKS = 6;
    /** How near a monster is shot at, and how far a taser reaches. */
    public static final double PISTOL_RANGE = 20, TASER_REACH = 7;
    /** Ticks: raising the gun to fire, between the two shots of a pair, after a pair, drawing, changing magazines, and how long a warning lasts. */
    static final int AIM = 14, GAP = 4, COOLDOWN = 30, DRAW = 8, RELOAD = 40, WARNING = 60;
    private static final String[] NAMES = {"Marsh", "Okafor", "Delgado", "Lindqvist", "Tran", "Whitlock", "Haddad", "Kowalski", "Bright", "Nakamura", "Pell", "Rourke"};

    private static final EntityDataAccessor<Boolean> AIMING = SynchedEntityData.defineId(PoliceOfficerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<ItemStack> HOLSTER = SynchedEntityData.defineId(PoliceOfficerEntity.class, EntityDataSerializers.ITEM_STACK);

    /** Where they stand at the station, whether that is the desk, and the streets they walk ({@link Police}). */
    @Nullable BlockPos post;
    boolean desk;
    List<BlockPos> beat = List.of();
    private ItemStack pistol = ItemStack.EMPTY, taser = ItemStack.EMPTY;
    private boolean started;
    private int warning, quiet;
    private @Nullable LivingEntity warned;

    public PoliceOfficerEntity(EntityType<? extends PoliceOfficerEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setCanPickUpLoot(false);
        if (getNavigation() instanceof GroundPathNavigation ground) { ground.setCanOpenDoors(true); ground.setCanPassDoors(true); }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 30).add(Attributes.MOVEMENT_SPEED, .3).add(Attributes.ATTACK_DAMAGE, 4)
                .add(Attributes.FOLLOW_RANGE, 48).add(Attributes.ARMOR, 6);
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
        goalSelector.addGoal(4, new BeatGoal());
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, Player.class, Villager.class, PoliceOfficerEntity.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Mob.class, 5, true, false, m -> Police.hostile(m)) {
            @Override protected double getFollowDistance() { return PISTOL_RANGE; }
        });
    }

    /** Which skin: theirs for good. */
    public int look() { return Math.floorMod(getUUID().hashCode(), LOOKS); }
    public boolean aiming() { return entityData.get(AIMING); }
    @Override public ItemStack holstered() { return entityData.get(HOLSTER); }

    // ------------------------------------------------------------------
    // The day
    // ------------------------------------------------------------------

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (!started) start();
        LivingEntity target = getTarget();
        if (target != null && (!target.isAlive() || distanceToSqr(target) > 40 * 40 || target instanceof Player p && !Police.wanted(p))) { setTarget(null); target = null; }
        if (target != null || warning > 0) quiet = 0;
        else if (!getMainHandItem().isEmpty() && ++quiet > 40) holster();
        if (target == null && tickCount % 100 == 0) heal(1);
    }

    /** Their guns and name: made here and not as they are created, which for a new town is while the world is being made. */
    private void start() {
        started = true;
        if (post == null) post = blockPosition();
        if (!hasCustomName()) setCustomName(Component.literal("Officer " + NAMES[Math.floorMod(getUUID().hashCode() >> 8, NAMES.length)]));
        pistol = PowerWeapons.gun(PowerWeapons.AGENT_PISTOL);
        taser = PowerWeapons.gun(PowerWeapons.TASER);
        entityData.set(HOLSTER, pistol);
        setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        setDropChance(EquipmentSlot.MAINHAND, 0);
    }

    private void holster() {
        entityData.set(AIMING, false);
        entityData.set(HOLSTER, pistol);
        setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
    }

    /** Takes {@code gun} in hand: the pistol leaves the hip as they reach for either. */
    private void draw(ItemStack gun) {
        entityData.set(HOLSTER, gun == pistol ? ItemStack.EMPTY : pistol);
        setItemSlot(EquipmentSlot.MAINHAND, gun);
        PowerWeapons.draw(this);
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.NEUTRAL, 0.8F, 1.2F);
    }

    /** Draws on {@code who} and holds it there a moment, without firing: that was their one warning. */
    void warn(LivingEntity who) {
        warned = who;
        warning = WARNING;
    }

    /** Calls everything off. */
    void standDown() {
        setTarget(null);
        warning = 0;
        if (!getMainHandItem().isEmpty()) holster();
    }

    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.PLAYER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.PLAYER_DEATH; }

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
        @Override public void start() { getNavigation().stop(); draw(pistol); }
        @Override public void stop() { warning = 0; entityData.set(AIMING, false); }
        @Override public void tick() {
            if (warned == null || !warned.isAlive() || distanceToSqr(warned) > 32 * 32) { warning = 0; return; }
            warning--;
            getLookControl().setLookAt(warned, 30, 30);
            entityData.set(AIMING, WARNING - warning > DRAW);
        }
    }

    /** Stops to shoot: a pair from the pistol, or the taser's one cartridge at a person who was warned. Never with one of the town's people in the way. */
    private final class GunGoal extends Goal {
        private int aim, cooldown, drawing, reloading, fired;

        GunGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        @Override public boolean canUse() {
            LivingEntity target = getTarget();
            return target != null && target.isAlive() && !pistol.isEmpty() && !Jamming.jammed(PoliceOfficerEntity.this) && distanceToSqr(target) < 32 * 32;
        }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { aim = fired = 0; }
        @Override public void stop() { entityData.set(AIMING, false); }

        @Override public void tick() {
            LivingEntity target = getTarget();
            if (target == null) return;
            if (cooldown > 0) cooldown--;
            getLookControl().setLookAt(target, 30, 30);
            if (Stun.held(PoliceOfficerEntity.this)) { lower(); return; }
            boolean tase = target instanceof Player p && !taser.isEmpty() && !Police.dangerous(p);
            ItemStack gun = tase ? taser : pistol;
            if (getMainHandItem() != gun) { draw(gun); drawing = DRAW; reloading = 0; return; }
            if (reloading > 0) { if (--reloading == 0) PowerWeapons.reload(gun); return; }
            if (drawing > 0) { drawing--; return; }
            double reach = tase ? TASER_REACH : PISTOL_RANGE;
            if (distanceToSqr(target) > reach * reach || !getSensing().hasLineOfSight(target) || !clear(target)) { lower(); getNavigation().moveTo(target, 1.0); return; }
            getNavigation().stop();
            if (cooldown > 0) return;
            entityData.set(AIMING, true);
            if (++aim < (fired > 0 ? GAP : AIM)) return;
            aim = 0;
            String result = PowerWeapons.fire(PoliceOfficerEntity.this, target.getBoundingBox().getCenter());
            swing(InteractionHand.MAIN_HAND);
            boolean empty = "NO_AMMO".equals(result) || PowerWeapons.rounds(gun) <= 0;
            if (tase) {
                if (empty) PowerWeapons.reload(gun);
                if ("SUCCESS".equals(result)) setTarget(null);   // that will do, unless they start again
                return;
            }
            if (empty) { reloading = RELOAD; lower(); return; }
            if ("SUCCESS".equals(result) && ++fired < 2) return;
            fired = 0;
            cooldown = COOLDOWN;
            entityData.set(AIMING, false);
        }

        private void lower() { aim = 0; entityData.set(AIMING, false); }

        /** Whether nobody they protect stands between them and {@code target}. */
        private boolean clear(LivingEntity target) {
            Vec3 from = getEyePosition(), to = target.getBoundingBox().getCenter();
            for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(1)))
                if (e != PoliceOfficerEntity.this && e != target && Police.protects(e) && e.getBoundingBox().inflate(.3).clip(from, to).isPresent()) return false;
            return true;
        }
    }

    /** Whoever has the desk keeps to it by day. The other walks the streets, a stretch at a time, and at night both do. */
    private final class BeatGoal extends Goal {
        private @Nullable BlockPos to;
        private int pause, tries;

        BeatGoal() { setFlags(EnumSet.of(Flag.MOVE)); }
        @Override public boolean canUse() { return getTarget() == null && post != null && Dialogue.with(PoliceOfficerEntity.this) == null; }
        @Override public void stop() { getNavigation().stop(); to = null; }

        @Override public void tick() {
            if (pause > 0) { pause--; return; }
            if (to == null) {
                to = next();
                tries = 0;
                if (to == null) { pause = 20; return; }
            } else if (to.closerToCenterThan(position(), 2)) {
                pause = to.equals(post) ? 20 : 30 + getRandom().nextInt(80);
                to = null;
                return;
            } else if (!getNavigation().isDone()) return;
            else if (++tries > 4) { to = null; pause = 40; return; }
            getNavigation().moveTo(to.getX() + .5, to.getY(), to.getZ() + .5, 0.75);
        }

        private @Nullable BlockPos next() {
            boolean night = level().getDayTime() % 24_000 >= Shops.SHUT;
            if (desk && !night || beat.isEmpty()) return post.closerToCenterThan(position(), 1.5) ? null : post;
            for (int i = 0; i < 12; i++) {
                BlockPos at = beat.get(getRandom().nextInt(beat.size()));
                double d = at.distToCenterSqr(position());
                if (d > 8 * 8 && d < 40 * 40) return at;
            }
            return post;   // far from any street: back to the station, and out again from there
        }
    }
}
