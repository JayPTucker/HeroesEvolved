package com.jayptucker.heroesevolved.company;

import com.jayptucker.heroesevolved.story.sylar.SylarEntity;
import com.jayptucker.heroesevolved.weapons.PowerWeapons;
import com.jayptucker.heroesevolved.weapons.Stun;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * A Company agent: a man in a dark suit who stands a post, challenges strangers, and fires
 * tranquilizer darts. Darts are aimed, not instant: a guard stops, raises the rifle, and a thin red
 * line shows where it is pointed for most of a second before it fires. Break his line of sight, or be
 * moving fast, and it misses.
 *
 * <p>In the present a guard is armed with TaCZ guns instead ({@linkplain #armed() armed}): a Glock he fires in
 * pairs after the same red sight-line, and the Company taser he switches to when someone comes within seven blocks.
 * Only the past's guards still carry the dart rifle, because nobody may be killed there.</p>
 *
 * <p>The {@link Role#SUPPRESSOR} carries no rifle. He keeps a {@link SuppressorField}: near him nobody's
 * power answers, a player's or Gabriel Gray's. Up close he still hits like a man who has done this before.</p>
 *
 * <p>An agent in the past is {@linkplain #nonLethal() non-lethal}: you can't kill anyone there, so a blow
 * that would kill puts him on the floor, out cold, for the rest of the night instead. Agents fire on
 * any Sylar tagged {@link #LOOSE_TAG}: Gray out of his cell.</p>
 */
public class CompanyAgentEntity extends PathfinderMob implements com.jayptucker.heroesevolved.weapons.Holstered {
    public enum Role { GUARD, SUPPRESSOR }
    /**
     * What a raid's guard carries ({@link Raid}): a Glock and taser as always ({@code STANDARD}); an M4A1 instead of the
     * Glock ({@code RIFLEMAN}); a Nullifier besides ({@code NULLIFIER}); an MP5, flashbangs and a way through doors and
     * glass ({@code BREACHER}); or a Dampener pylon to set down ({@code FIELD_TECH}).
     */
    public enum Kit { STANDARD, RIFLEMAN, NULLIFIER, BREACHER, FIELD_TECH }

    public static final String LOOSE_TAG = "heroesevolved_loose";
    public static final int AIM_TICKS = 16, SHOT_COOLDOWN = 40;
    public static final double DART_RANGE = 18, CLOSE = 2.5;
    /** The armed guard's numbers: pistol range and aim, shots per pair, the taser's reach and recharge. */
    public static final double PISTOL_RANGE = 20, TASER_REACH = 7;
    public static final int PISTOL_AIM = 12, TASER_AIM = 8, BURST = 2, BURST_GAP = 4, PISTOL_COOLDOWN = 40,
            TASER_COOLDOWN = 80, DRAW_TICKS = 8, RELOAD_TICKS = 40;
    private static final int SHOUT_EVERY = 200;
    private static final Vector3f SIGHT = new Vector3f(0.95F, 0.12F, 0.1F);
    private static final Vector3f QUIET = new Vector3f(0.52F, 0.5F, 0.6F);

    private static final EntityDataAccessor<Integer> ROLE = SynchedEntityData.defineId(CompanyAgentEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> AIMING = SynchedEntityData.defineId(CompanyAgentEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> OUT_COLD = SynchedEntityData.defineId(CompanyAgentEntity.class, EntityDataSerializers.BOOLEAN);
    /** The gun in his hip holster while his hands are empty (empty once he has drawn it), drawn by every client. */
    private static final EntityDataAccessor<ItemStack> HOLSTER = SynchedEntityData.defineId(CompanyAgentEntity.class, EntityDataSerializers.ITEM_STACK);

    private BlockPos post;
    private boolean nonLethal;
    private final Map<UUID, Integer> shouted = new HashMap<>();
    /** An armed guard's two guns; whichever he isn't holding is on his belt. */
    private ItemStack pistol = ItemStack.EMPTY, taser = ItemStack.EMPTY;
    /** A Nullifier, for an agent sent to people's doors ({@link #carryNullifier}): fired first at anyone with a power. */
    private ItemStack nullifier = ItemStack.EMPTY;
    /** On an errand ({@code CompanyOps}): where he is walking (null: standing), how fast, and whom he faces. */
    private Vec3 walkTo;
    private double walkSpeed = 1;
    private Entity facing;
    private Kit kit = Kit.STANDARD;
    /** A raid's: his squad, how he moves in a fight, and what he still carries. */
    private Squad squad;
    private RaidTactics tactics;
    private int pylons, bangs;
    private FieldTech fieldTech;

    public CompanyAgentEntity(EntityType<? extends CompanyAgentEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setCanPickUpLoot(false);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, .3)
                .add(Attributes.ATTACK_DAMAGE, 3).add(Attributes.FOLLOW_RANGE, 16).add(Attributes.ARMOR, 2);
    }

    /**
     * An agent at his post, facing {@code yaw}, not yet added to the world (tag him first if a scene needs
     * to). A non-lethal agent goes down instead of dying.
     */
    public static CompanyAgentEntity create(EntityType<? extends CompanyAgentEntity> type, ServerLevel level, Role role,
                                            Vec3 at, float yaw, boolean nonLethal) {
        CompanyAgentEntity agent = type.create(level);
        if (agent == null) return null;
        agent.moveTo(at.x, at.y, at.z, yaw, 0);
        agent.setYHeadRot(yaw);
        agent.setYBodyRot(yaw);
        agent.setRole(role);
        agent.guard(BlockPos.containing(at));
        agent.nonLethal = nonLethal;
        agent.arm();
        return agent;
    }

    /** A summoned agent (or one from a spawn egg) gets his rifle and stands watch where he appeared. */
    @Override public net.minecraft.world.entity.SpawnGroupData finalizeSpawn(net.minecraft.world.level.ServerLevelAccessor level,
            net.minecraft.world.DifficultyInstance difficulty, net.minecraft.world.entity.MobSpawnType type,
            net.minecraft.world.entity.SpawnGroupData data) {
        setRole(role());
        if (post == null) guard(blockPosition());
        return super.finalizeSpawn(level, difficulty, type, data);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ROLE, 0);
        builder.define(AIMING, false);
        builder.define(OUT_COLD, false);
        builder.define(HOLSTER, ItemStack.EMPTY);
    }

    /**
     * Holsters the gun in his hand: his hands go empty and it sits on his right hip, where everyone sees it, until
     * {@link #draw}. A scene's guard keeps it there until the trouble starts (the Last Day's agents until the fight).
     */
    public void holster() {
        ItemStack held = getMainHandItem();
        if (held.isEmpty() || role() != Role.GUARD) return;
        entityData.set(HOLSTER, held);
        setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
    }

    /** Draws the holstered gun: back in his hand, with the sound of it clearing leather. */
    public void draw() {
        ItemStack gun = holstered();
        if (gun.isEmpty()) return;
        entityData.set(HOLSTER, ItemStack.EMPTY);
        setItemSlot(EquipmentSlot.MAINHAND, gun);
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.HOSTILE, 0.8F, 1.2F);
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.HOSTILE, 0.5F, 1.5F);
    }

    /** The gun on his hip, or empty if he isn't wearing one there. */
    @Override public ItemStack holstered() { return entityData.get(HOLSTER); }
    @Override public boolean showsHolster() { return !outCold(); }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        // A raid's field tech and breacher break off shooting to set a pylon or throw a flashbang.
        fieldTech = new FieldTech(this);
        goalSelector.addGoal(0, fieldTech);
        goalSelector.addGoal(0, new Breacher(this));
        goalSelector.addGoal(1, new DartGoal());
        goalSelector.addGoal(1, new GunGoal());
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true));
        goalSelector.addGoal(3, new ErrandGoal());
        goalSelector.addGoal(3, new MoveTowardsRestrictionGoal(this, 0.9));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.55));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, CompanyAgentEntity.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, SylarEntity.class, 5, true, false,
                target -> target.getTags().contains(LOOSE_TAG)));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, Player.class, 5, true, false, this::wouldStop));
    }

    // ------------------------------------------------------------------
    // Who he is
    // ------------------------------------------------------------------

    public Role role() { return Role.values()[Math.clamp(entityData.get(ROLE), 0, Role.values().length - 1)]; }

    public void setRole(Role role) {
        entityData.set(ROLE, role.ordinal());
        arm();
    }

    /**
     * Hands him what his role and time carry: nothing for the Suppressor, the dart rifle in the past, and in the
     * present a TaCZ pistol with the taser on his belt (the dart rifle again if TaCZ can't make them).
     */
    private void arm() {
        pistol = ItemStack.EMPTY;
        taser = ItemStack.EMPTY;
        entityData.set(HOLSTER, ItemStack.EMPTY);
        if (role() == Role.GUARD && !nonLethal) {
            pistol = PowerWeapons.gun(PowerWeapons.AGENT_PISTOL);
            taser = PowerWeapons.gun(PowerWeapons.TASER);
        }
        // A guard in the past still darts people (DartGoal, the Last Day's tranquilizer), but carries a TaCZ sidearm, as
        // the Company's men do; the crossbow is only for a world without TaCZ.
        ItemStack sidearm = role() == Role.GUARD && !armed() ? PowerWeapons.gun(PowerWeapons.AGENT_PISTOL) : ItemStack.EMPTY;
        setItemSlot(EquipmentSlot.MAINHAND, role() != Role.GUARD ? ItemStack.EMPTY : armed() ? pistol
                : !sidearm.isEmpty() ? sidearm : new ItemStack(Items.CROSSBOW));
        setDropChance(EquipmentSlot.MAINHAND, 0);
    }

    /** True for a guard carrying TaCZ guns (one in the present) rather than the dart rifle. */
    public boolean armed() { return role() == Role.GUARD && !pistol.isEmpty() && !taser.isEmpty(); }

    public ItemStack pistol() { return pistol; }

    // ------------------------------------------------------------------
    // A raid's kit and squad
    // ------------------------------------------------------------------

    public Kit kit() { return kit; }

    /**
     * Kits an armed guard out for a raid (call before he joins the world, so clients see the gun with him): his main gun
     * for the rifleman and breacher, a Nullifier, flashbangs or a pylon.
     */
    public void kit(Kit kit) {
        this.kit = kit;
        if (!armed()) return;
        switch (kit) {
            case RIFLEMAN -> primary(PowerWeapons.AGENT_RIFLE);
            case BREACHER -> {
                primary(PowerWeapons.AGENT_SMG);
                bangs = CompanyGeometry.BANGS;
                opensDoors();
            }
            case NULLIFIER -> carryNullifier();
            case FIELD_TECH -> pylons = 1;
            case STANDARD -> { }
        }
    }

    private void primary(net.minecraft.resources.ResourceLocation id) {
        ItemStack gun = PowerWeapons.gun(id);
        if (gun.isEmpty()) return;
        pistol = gun;
        setItemSlot(EquipmentSlot.MAINHAND, gun);
    }

    /** How far he shoots: a rifle further than a pistol, an MP5 a little less. */
    public double reach() {
        return kit == Kit.RIFLEMAN && PowerWeapons.is(pistol, PowerWeapons.AGENT_RIFLE) ? 30
                : kit == Kit.BREACHER && PowerWeapons.is(pistol, PowerWeapons.AGENT_SMG) ? 18 : PISTOL_RANGE;
    }

    /** Rounds in one burst of his main gun. */
    int burst() { return kit == Kit.BREACHER && PowerWeapons.is(pistol, PowerWeapons.AGENT_SMG) ? 3 : BURST; }

    public int pylons() { return pylons; }
    void pylons(int n) { pylons = Math.max(0, n); }
    public int bangs() { return bangs; }
    void bangs(int n) { bangs = Math.max(0, n); }

    /** Where he is setting a pylon down now (kneeling), or null. */
    public BlockPos placing() { return fieldTech == null ? null : fieldTech.placing(); }

    public Squad squad() { return squad; }

    /** Joins a raid's squad: from now on he fights from cover ({@link RaidTactics}). */
    void squad(Squad squad) {
        this.squad = squad;
        this.tactics = squad == null ? null : new RaidTactics(this, squad);
    }

    /** How he is moving in a raid's fight: in the open, running to cover, down behind it or up to shoot (null: not a raid's). */
    public RaidTactics.Phase cover() { return tactics == null ? null : tactics.phase(); }

    /** The cover he has, or null. */
    public Cover.Spot coverSpot() { return tactics == null ? null : tactics.spot(); }

    /** Gets down (or up): crouched, his box only {@link CompanyGeometry#CROUCH_HEIGHT} tall. */
    public void crouch(boolean down) {
        Pose want = down ? Pose.CROUCHING : Pose.STANDING;
        if (getPose() != want && !outCold()) setPose(want);
    }

    @Override protected EntityDimensions getDefaultDimensions(Pose pose) {
        EntityDimensions standing = super.getDefaultDimensions(pose);
        return pose == Pose.CROUCHING ? EntityDimensions.scalable(standing.width(), (float) CompanyGeometry.CROUCH_HEIGHT)
                .withEyeHeight((float) CompanyGeometry.CROUCH_EYE) : standing;
    }
    public ItemStack taser() { return taser; }
    public ItemStack nullifier() { return nullifier; }

    /**
     * Gives an armed guard a Nullifier and wears it on his hip (his Glock and taser stay on his belt): the gun he shows
     * at someone's door ({@link #menace}), and the one he fires first, in a fight, at anyone with a power who isn't
     * dampened already. False if he isn't armed or TaCZ can't make it.
     */
    public boolean carryNullifier() {
        if (!armed()) return false;
        ItemStack gun = PowerWeapons.gun(PowerWeapons.DAMPENER_GUN);
        if (gun.isEmpty()) return false;
        nullifier = gun;
        setItemSlot(EquipmentSlot.MAINHAND, gun);
        holster();
        return true;
    }

    /**
     * Draws his gun on {@code target} and holds it there, the red line along the barrel, without firing: a threat. Call
     * every tick it lasts; {@link #standDown} puts it away.
     */
    public void menace(LivingEntity target) {
        if (!holstered().isEmpty()) draw();
        entityData.set(AIMING, true);
        getLookControl().setLookAt(target, 30, 30);
        if (tickCount % 3 == 0 && level() instanceof ServerLevel level) sight(level, target);
    }

    /** Lowers a gun drawn in a threat and holsters it again. */
    public void standDown() {
        entityData.set(AIMING, false);
        // Only a gun goes back on his hip (not the notebook in his hand), and only if the hip is empty.
        if (getTarget() == null && holstered().isEmpty() && PowerWeapons.gunId(getMainHandItem()) != null) holster();
    }

    private boolean opensDoors;

    /**
     * Lets him open wooden doors on his way and shut them behind him (an errand that goes indoors: a search of someone's
     * home). Only for errands: a guard at his post, or a raid, still stops at a closed door.
     */
    public void opensDoors() {
        if (opensDoors) return;
        opensDoors = true;
        if (getNavigation() instanceof net.minecraft.world.entity.ai.navigation.GroundPathNavigation ground) {
            ground.setCanOpenDoors(true);
            ground.setCanPassDoors(true);
        }
        goalSelector.addGoal(2, new net.minecraft.world.entity.ai.goal.OpenDoorGoal(this, true));
    }

    /** Whether {@code target} has a power to switch off: a player with one, or a gifted mob. */
    static boolean gifted(LivingEntity target) {
        return target instanceof ServerPlayer p ? com.jayptucker.heroesevolved.combat.BossLocks.gifted(p)
                : com.jayptucker.heroesevolved.gifted.GiftedMobs.isGifted(target);
    }

    /** Where he stands watch; he won't chase anyone far from it. */
    public void guard(BlockPos post) {
        this.post = post.immutable();
        restrictTo(post, role() == Role.SUPPRESSOR ? 6 : 10);
    }

    public BlockPos post() { return post; }
    public boolean aiming() { return entityData.get(AIMING); }

    /** Raises his weapon (both hands, to the shoulder) or lowers it, for a scene that moves him itself. */
    public void aiming(boolean up) { entityData.set(AIMING, up); }
    public boolean outCold() { return entityData.get(OUT_COLD); }
    public boolean nonLethal() { return nonLethal; }
    public void setNonLethal(boolean nonLethal) {
        this.nonLethal = nonLethal;
        arm();
    }

    /**
     * Strangers are stopped; anyone in creative or spectating, or just put under, is left alone. An agent on an errand in
     * the open world stops only whom his operation says ({@code CompanyOps.stops}). One the Company already has (down, or
     * hooded on the road) is no target, so the nearest free player is chosen instead.
     */
    private boolean wouldStop(LivingEntity target) {
        if (!(target instanceof ServerPlayer player) || player.isCreative() || player.isSpectator() || Tranquilizer.spared(player)
                || com.jayptucker.heroesevolved.capture.Capture.secured(player)) return false;
        return !onErrand() || CompanyOps.stops(this, player);
    }

    // ------------------------------------------------------------------
    // Errands
    // ------------------------------------------------------------------

    /** Whether he is out on one of the Company's operations ({@code CompanyOps}) rather than standing a post. */
    public boolean onErrand() { return getTags().contains(CompanyOps.AGENT_TAG); }

    /** On an errand: walks to {@code to} at {@code speed} (a navigation speed), unless he is fighting. */
    public void walkTo(Vec3 to, double speed) {
        walkTo = to;
        walkSpeed = speed;
        facing = null;
    }

    /** On an errand: stands where he is. */
    public void stopWalking() {
        walkTo = null;
        getNavigation().stop();
    }

    /** On an errand and standing: faces {@code entity} (null: whatever he likes). */
    public void face(Entity entity) { facing = entity; }

    public Vec3 walkingTo() { return walkTo; }

    // ------------------------------------------------------------------
    // Going down
    // ------------------------------------------------------------------

    @Override public boolean hurt(DamageSource source, float amount) {
        if (outCold()) return false;
        if (amount > 0 && !level().isClientSide() && !isInvulnerableTo(source)) {
            if (tactics != null) tactics.struck();
            if (fieldTech != null) fieldTech.struck();
        }
        if (nonLethal && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) && amount >= getHealth() + getAbsorptionAmount()) {
            super.hurt(source, Math.max(0, getHealth() - 1));
            knockOut();
            return true;
        }
        return super.hurt(source, amount);
    }

    /** Out cold for the rest of the night: on the floor, no orders, no field, and nothing more can hurt him. */
    public void knockOut() {
        if (outCold()) return;
        settle();
        setHealth(Math.max(1, getHealth()));
        if (level() instanceof ServerLevel level) {
            level.playSound(null, getX(), getY(), getZ(), SoundEvents.PLAYER_BIG_FALL, SoundSource.HOSTILE, 1.0F, 0.8F);
            if (role() == Role.SUPPRESSOR) for (ServerPlayer player : level.players())
                if (player.distanceToSqr(this) <= 24 * 24) player.sendSystemMessage(Component.literal(
                        "The man in the gray suit goes down. The quiet around him lifts, and your power comes back.").withStyle(ChatFormatting.AQUA));
        }
    }

    private void settle() {
        entityData.set(OUT_COLD, true);
        entityData.set(AIMING, false);
        setTarget(null);
        getNavigation().stop();
        goalSelector.removeAllGoals(goal -> true);
        targetSelector.removeAllGoals(goal -> true);
        SuppressorField.update(this, false);
    }

    @Override public boolean isPushable() { return !outCold() && super.isPushable(); }

    @Override public void remove(RemovalReason reason) {
        super.remove(reason);
        SuppressorField.update(this, false);
    }

    @Override public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel level)) return;
        if (role() == Role.SUPPRESSOR) {
            boolean awake = isAlive() && !outCold();
            SuppressorField.update(this, awake);
            if (awake && tickCount % 10 == 0) quietRing(level);
        }
        shouted.values().removeIf(until -> until < tickCount);
        if (kit == Kit.BREACHER && tickCount % 20 == 0 && isAlive() && !outCold()) Breacher.smash(this);
    }

    /** The edge of the quiet: a slow ring of grey motes on the floor at the field's radius. */
    private void quietRing(ServerLevel level) {
        DustParticleOptions dust = new DustParticleOptions(QUIET, 1.3F);
        double turn = tickCount * 0.02;
        for (int i = 0; i < 16; i++) {
            double angle = turn + i * Math.PI * 2 / 16;
            level.sendParticles(dust, getX() + Math.cos(angle) * SuppressorField.RADIUS, getY() + 0.15,
                    getZ() + Math.sin(angle) * SuppressorField.RADIUS, 1, 0, 0, 0, 0);
        }
    }

    // ------------------------------------------------------------------
    // The rifle
    // ------------------------------------------------------------------

    /** The telegraph: a short red line along the barrel toward whoever he is aiming at. */
    private void sight(ServerLevel level, LivingEntity target) {
        Vec3 from = getEyePosition().subtract(0, 0.2, 0);
        Vec3 to = target.getBoundingBox().getCenter();
        Vec3 step = to.subtract(from);
        double length = step.length();
        DustParticleOptions dust = new DustParticleOptions(SIGHT, 0.5F);
        for (double d = 1; d < Math.min(length, 12); d += 0.75) {
            Vec3 at = from.add(step.scale(d / length));
            level.sendParticles(dust, at.x, at.y, at.z, 1, 0, 0, 0, 0);
        }
    }

    /** The guard says something the first time he turns on someone (and now and then after). */
    private void shout(LivingEntity target) {
        if (!(level() instanceof ServerLevel level) || shouted.containsKey(target.getUUID())) return;
        shouted.put(target.getUUID(), tickCount + SHOUT_EVERY);
        String line = target instanceof SylarEntity
                ? (role() == Role.GUARD ? "Guard: Gray's out of his cell! Put him down!" : "The man in the gray suit turns to face Gray.")
                // Out in the world (a raid, a convoy), not in the bunker's corridors.
                : role() == Role.GUARD && onErrand() ? "Agent: Company! Hands where I can see them!"
                : role() == Role.GUARD ? "Guard: Stop right there! Nobody's supposed to be down here!"
                : "The man in the gray suit doesn't say anything. He just watches you come.";
        for (ServerPlayer player : level.players())
            if (player.distanceToSqr(this) <= 20 * 20) player.sendSystemMessage(Component.literal(line).withStyle(ChatFormatting.GRAY));
    }

    /** True if a target this fast across the ground is likely to make a dart miss. */
    static boolean dodges(LivingEntity target, double roll) {
        double dx = target.getX() - target.xo, dz = target.getZ() - target.zo;
        double speed = Math.sqrt(dx * dx + dz * dz);
        return speed > 0.5 ? roll < 0.85 : speed > 0.2 && roll < 0.45;
    }

    private void fire(LivingEntity target) {
        if (!(level() instanceof ServerLevel level)) return;
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.CROSSBOW_SHOOT, SoundSource.HOSTILE, 0.9F, 1.4F);
        swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        if (dodges(target, getRandom().nextDouble())) {
            Vec3 past = target.getBoundingBox().getCenter().add(target.getX() - target.xo, 0.3, target.getZ() - target.zo);
            Tranquilizer.trail(level, getEyePosition().subtract(0, 0.2, 0), past);
            return;
        }
        Tranquilizer.dart(this, target);
    }

    /** Aim, wait, fire. Moves to regain sight of the target, and stops to shoot. */
    final class DartGoal extends Goal {
        private int aim, cooldown;

        DartGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }

        private boolean usable() {
            LivingEntity target = getTarget();
            return role() == Role.GUARD && !armed() && !outCold() && target != null && target.isAlive()
                    && distanceToSqr(target) > CLOSE * CLOSE && distanceToSqr(target) <= (DART_RANGE + 8) * (DART_RANGE + 8);
        }

        @Override public boolean canUse() { return usable(); }
        @Override public boolean canContinueToUse() { return usable(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { aim = 0; }
        @Override public void stop() { aim = 0; entityData.set(AIMING, false); }

        @Override public void tick() {
            LivingEntity target = getTarget();
            if (target == null) return;
            getLookControl().setLookAt(target, 30, 30);
            if (cooldown > 0) cooldown--;
            boolean sees = getSensing().hasLineOfSight(target);
            if (!sees || distanceToSqr(target) > DART_RANGE * DART_RANGE) {
                aim = 0;
                entityData.set(AIMING, false);
                getNavigation().moveTo(target, 1.0);
                return;
            }
            getNavigation().stop();
            if (cooldown > 0) return;
            if (aim == 0) {
                shout(target);
                level().playSound(null, getX(), getY(), getZ(), SoundEvents.CROSSBOW_LOADING_END.value(), SoundSource.HOSTILE, 0.7F, 1.3F);
            }
            entityData.set(AIMING, true);
            aim++;
            if (aim % 3 == 1 && level() instanceof ServerLevel level) sight(level, target);
            if (aim >= AIM_TICKS) {
                fire(target);
                aim = 0;
                cooldown = SHOT_COOLDOWN;
                entityData.set(AIMING, false);
            }
        }
    }

    // ------------------------------------------------------------------
    // The guns (an armed guard in the present)
    // ------------------------------------------------------------------

    /**
     * Pistol at range, taser up close. He stops to shoot, raises the gun with the same red sight-line as the dart
     * rifle, fires a pair, and changes magazines when he runs dry. Within seven blocks he swaps to the taser, fires its
     * one cartridge, and swaps back while it recharges. A guard held by a taser himself does nothing.
     */
    final class GunGoal extends Goal {
        private int aim, cooldown, taserCooldown, drawing, reloading, fired;
        /** The gun he is changing the magazine of. */
        private ItemStack reloadingGun = ItemStack.EMPTY;

        GunGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }

        private boolean usable() {
            LivingEntity target = getTarget();
            if (!armed() || outCold() || target == null || !target.isAlive()) return false;
            // A fried gun (Dead Trigger) won't fire: he puts it down and swings it instead.
            if (com.jayptucker.heroesevolved.weapons.Jamming.jammed(CompanyAgentEntity.this)) return false;
            double d = distanceToSqr(target);
            // Taser spent and someone in his face: he puts the gun down and hits them.
            if (d <= CLOSE * CLOSE && taserCooldown > 0) return false;
            return d <= (reach() + 8) * (reach() + 8);
        }

        @Override public boolean canUse() { return usable(); }
        @Override public boolean canContinueToUse() { return usable(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() {
            aim = 0;
            fired = 0;
            // A gun on his hip comes out first.
            if (!holstered().isEmpty()) entityData.set(HOLSTER, ItemStack.EMPTY);
            LivingEntity target = getTarget();
            holster(target != null && dampens(target) ? nullifier : pistol);
        }

        /** The Nullifier first, at anyone with a power it can still switch off, within its reach. */
        private boolean dampens(LivingEntity target) {
            return !nullifier.isEmpty() && gifted(target) && !com.jayptucker.heroesevolved.dampener.Dampening.dampened(target)
                    && distanceToSqr(target) <= com.jayptucker.heroesevolved.dampener.DampenerGeometry.RANGE
                    * com.jayptucker.heroesevolved.dampener.DampenerGeometry.RANGE;
        }
        @Override public void stop() {
            aim = 0;
            entityData.set(AIMING, false);
            if (tactics != null) tactics.stop();
        }

        /** Puts {@code gun} in his hand (the other goes on his belt) and starts the draw. */
        private void holster(ItemStack gun) {
            if (getMainHandItem() != gun) setItemSlot(EquipmentSlot.MAINHAND, gun);
            PowerWeapons.draw(CompanyAgentEntity.this);
            drawing = DRAW_TICKS;
            aim = 0;
        }

        @Override public void tick() {
            LivingEntity target = getTarget();
            if (target == null) return;
            if (taserCooldown > 0 && --taserCooldown == 0) PowerWeapons.reload(taser);
            if (cooldown > 0) cooldown--;
            getLookControl().setLookAt(target, 30, 30);
            if (Stun.held(CompanyAgentEntity.this)) { entityData.set(AIMING, false); aim = 0; return; }
            double d = distanceToSqr(target), reach = reach();
            boolean sees = getSensing().hasLineOfSight(target);
            if (tactics != null) {
                // A raid's man moves as his tactics say, and changes magazines wherever he is (best behind cover).
                boolean may = tactics.tick(target, sees, d, reloading == 0 && drawing == 0 && cooldown == 0, reach);
                if (reloading > 0) {
                    if (--reloading == 0) PowerWeapons.reload(reloadingGun);
                    entityData.set(AIMING, false);
                    return;
                }
                if (!may) {
                    if (drawing > 0) drawing--;
                    aim = 0;
                    fired = 0;
                    entityData.set(AIMING, false);
                    return;
                }
            } else {
                if (!sees || d > reach * reach) {
                    aim = 0;
                    entityData.set(AIMING, false);
                    getNavigation().moveTo(target, 1.0);
                    return;
                }
                getNavigation().stop();
                if (reloading > 0) {
                    if (--reloading == 0) PowerWeapons.reload(reloadingGun);
                    return;
                }
            }
            boolean close = d <= TASER_REACH * TASER_REACH && taserCooldown == 0, dampen = !close && dampens(target);
            ItemStack want = close ? taser : dampen ? nullifier : pistol;
            if (getMainHandItem() != want) { holster(want); return; }
            if (drawing > 0) { drawing--; return; }
            if (cooldown > 0) return;
            if (aim == 0 && fired == 0) {
                shout(target);
                level().playSound(null, getX(), getY(), getZ(), SoundEvents.ARMOR_EQUIP_IRON.value(), SoundSource.HOSTILE, 0.7F, 1.4F);
            }
            entityData.set(AIMING, true);
            aim++;
            if (aim % 3 == 1 && fired == 0 && level() instanceof ServerLevel level) sight(level, target);
            if (aim < (close ? TASER_AIM : fired > 0 ? BURST_GAP : PISTOL_AIM)) return;
            aim = 0;
            String result = PowerWeapons.fire(CompanyAgentEntity.this, target.getBoundingBox().getCenter());
            swing(net.minecraft.world.InteractionHand.MAIN_HAND);
            if (close) {
                // One cartridge: back to the pistol while the taser recharges.
                taserCooldown = TASER_COOLDOWN;
                fired = 0;
                cooldown = 10;
                entityData.set(AIMING, false);
                if (tactics != null) tactics.fired();
                return;
            }
            if ("NO_AMMO".equals(result) || PowerWeapons.rounds(want) <= 0) {
                reloading = RELOAD_TICKS;
                reloadingGun = want;
                fired = 0;
                entityData.set(AIMING, false);
                level().playSound(null, getX(), getY(), getZ(), SoundEvents.ARMOR_EQUIP_CHAIN.value(), SoundSource.HOSTILE, 0.8F, 0.8F);
                if (tactics != null) tactics.fired();
                return;
            }
            // The Glock and the rifle fire pairs, the MP5 threes; one Nullifier round is enough to switch a power off.
            if ("SUCCESS".equals(result) && !dampen && ++fired < burst()) return;
            fired = 0;
            cooldown = PISTOL_COOLDOWN;
            entityData.set(AIMING, false);
            if (tactics != null) tactics.fired();
        }
    }

    /**
     * An errand's walking: to where his operation sends him, or standing still (facing whom it says), so he doesn't
     * wander off mid-question. Any fight comes first.
     */
    final class ErrandGoal extends Goal {
        private int repath;

        ErrandGoal() { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }

        @Override public boolean canUse() { return onErrand() && !outCold() && getTarget() == null; }
        @Override public boolean canContinueToUse() { return canUse(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void start() { repath = 0; }
        @Override public void stop() { getNavigation().stop(); }

        @Override public void tick() {
            if (facing != null && facing.isAlive()) getLookControl().setLookAt(facing, 30, 30);
            if (walkTo == null || distanceToSqr(walkTo) <= 1.5) {
                if (!getNavigation().isDone()) getNavigation().stop();
                return;
            }
            if (facing == null) getLookControl().setLookAt(walkTo.x, walkTo.y + getEyeHeight(), walkTo.z);
            if (--repath <= 0 || getNavigation().isDone()) {
                repath = 10;
                getNavigation().moveTo(walkTo.x, walkTo.y, walkTo.z, walkSpeed);
            }
        }
    }

    // ------------------------------------------------------------------
    // Saving
    // ------------------------------------------------------------------

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("role", role().name());
        if (post != null) tag.putLong("post", post.asLong());
        tag.putBoolean("non_lethal", nonLethal);
        tag.putBoolean("out_cold", outCold());
        if (kit != Kit.STANDARD) tag.putString("kit", kit.name());
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        Role role = Role.GUARD;
        try { role = Role.valueOf(tag.getString("role")); } catch (IllegalArgumentException ignored) {}
        setRole(role);
        guard(tag.contains("post") ? BlockPos.of(tag.getLong("post")) : blockPosition());
        nonLethal = tag.getBoolean("non_lethal");
        arm();
        if (tag.getBoolean("out_cold")) settle();
        try { if (tag.contains("kit")) kit(Kit.valueOf(tag.getString("kit"))); } catch (IllegalArgumentException ignored) {}
    }
}
