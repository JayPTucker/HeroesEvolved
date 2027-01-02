package com.jayptucker.heroesevolved.story.sylar;

import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.TamableAnimal;
import com.jayptucker.heroesevolved.mimicry.MimicColors;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.*;

/**
 * Sylar, in the two fights that were made again for Volume Two: the frozen city of the way back ({@link FrozenCityFight}) and the
 * End ({@code endgame/EndBattle}, as the Inheritance). Each of them drives him from outside: his moves, the blows he takes and
 * his death are theirs, and this is the body they share, with what the client draws of it. Anywhere else he is a story actor
 * ({@link #actor(boolean)}), who can't be hurt. His Collection, his stalking and his hunts were Volume One's
 * ({@code docs/volume-one}).
 */
public final class SylarEntity extends PathfinderMob implements Enemy, com.jayptucker.heroesevolved.combat.BossLocks.Lockable, com.jayptucker.heroesevolved.combat.duel.Duelist {
    private static final EntityDataAccessor<Integer> PHASE = SynchedEntityData.defineId(SylarEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> POSE = SynchedEntityData.defineId(SylarEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> FLAGS = SynchedEntityData.defineId(SylarEntity.class, EntityDataSerializers.INT);
    /** The frozen city: what his body is doing (story/actor/SwordMotion, packed), and how near his guard is to breaking (0 to 1). */
    private static final EntityDataAccessor<Integer> SWING = SynchedEntityData.defineId(SylarEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Float> STANCE = SynchedEntityData.defineId(SylarEntity.class, EntityDataSerializers.FLOAT);
    /** Synced flags: fighting, winding a move up, reeling, spent, dying, downed, hovering. */
    public static final int FIGHTING = 1, CASTING = 2, STAGGERED = 4, SPENT = 8, DYING = 16, DOWNED = 32, HOVERING = 64;
    private static final int CATCHING = 256;
    /**
     * His second fight, in the frozen city of the way back ({@link FrozenCityFight}): driven from outside, as the End's
     * Inheritance is. SHELLED: slabs torn from the air orbit him (the debris shell); PERCHED: up on a roof.
     */
    public static final int FROZEN_CITY = 4096, SHELLED = 8192, PERCHED = 16384;
    /** In the frozen city: a move nothing breaks off is under way (his sword, or a gift he is braced for): no glint to hit. */
    public static final int BRACED = 32768;
    /** The End: a second of him, made again (endgame/Inheritance's echo): nothing touches it, and it is gone with its string. */
    public static final int AGAIN = 65536;
    /** The End: one of the copies he splits himself into (endgame/InheritanceCopies): him to the eye, but for the Dragon's light on him. */
    public static final int COPY = 131072;
    /** The End: the charge out of their suits is in him (endgame/FreeEnergy), until his guard is broken. */
    public static final int SUPERCHARGED = 262144;
    /**
     * The End: he is splitting himself, and flickers between the places his copies will stand in. Three bits each: which of
     * them this body stands in, and how many there are (0: he isn't). InheritanceGeometry#there says in which he is.
     */
    private static final int PLACE = 19, PLACES = 22;

    /** How he holds himself: drawn by {@code SylarRenderer} (arms) and readable by scenes. */
    public enum Pose {
        NONE, ONE_HAND, TWO_HANDS, RAISED, CROUCH, STAGGER, HOLD, KNEEL, RUPTURE,
        /** His death (endgame/LastCut): run through from the front; his hands on the blade as it heats; cracking. */
        IMPALED, GRAB, CRACKING,
        /** Held up off his feet by Peter; everything he has drawn in for the wave; and up into the sky after it (endgame/GripGeometry). */
        SEIZED, GATHER, RISING
    }

    // ------------------------------------------------------------------
    // The rules his fights share (the bosses skill's defaults)
    // ------------------------------------------------------------------

    /** No hit takes more than this fraction of his health (and at least {@link #HIT_FLOOR}); no twenty ticks more than the next. */
    public static final float HIT_CAP = 0.06F, HIT_FLOOR = 10, SECOND_CAP = 0.04F;
    /** Full damage from attackers within {@link #FALLOFF_FULL} blocks, none from past {@link #FALLOFF_NONE}. */
    public static final double FALLOFF_FULL = 24, FALLOFF_NONE = 36;
    /** A blow from anything but a player (a golem, lava, a fall) does at most this. */
    public static final float NON_PLAYER_CAP = 3;
    /** He heals this fraction of his health a second once nothing has hurt him for {@link #IDLE_TICKS} and he sees nobody. */
    public static final float IDLE_HEAL = 0.05F;
    public static final int IDLE_TICKS = 200;
    /** Where the phases turn. */
    public static final float PHASE_TWO = 2 / 3F, PHASE_THREE = 1 / 3F;
    /** A cracked concentration and being spent make every hit on him count this much more. */
    public static final float STAGGER_BONUS = 1.25F, SPENT_BONUS = 1.5F;
    /**
     * Gear never carries his fights: a share of each of his blows is what he took from others, which no armour was made for
     * ({@link #gift}).
     */
    public static final net.minecraft.resources.ResourceKey<net.minecraft.world.damagesource.DamageType> GIFT = net.minecraft.resources.ResourceKey.create(
            net.minecraft.core.registries.Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath("heroesevolved", "sylar_gift"));
    /** A blow of {@link #GIFT}, credited to him. */
    public DamageSource gift() {
        return new DamageSource(level().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.DAMAGE_TYPE).getHolderOrThrow(GIFT), this);
    }

    public SylarEntity(EntityType<? extends SylarEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired(); setCanPickUpLoot(false); setSilent(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 60).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.ATTACK_DAMAGE, 5).add(Attributes.FOLLOW_RANGE, 64).add(Attributes.ARMOR, 10)
                .add(Attributes.ARMOR_TOUGHNESS, 4).add(Attributes.KNOCKBACK_RESISTANCE, 0.75);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PHASE, 1); builder.define(POSE, 0); builder.define(FLAGS, 0);
        builder.define(SWING, 0); builder.define(STANCE, 0F);
    }

    @Override protected void registerGoals() { goalSelector.addGoal(0, new FloatGoal(this)); }

    /**
     * His arm swings play out (a wave, a pickaxe at a wall). Monsters advance their swing here and a plain pathfinder
     * doesn't, so until Trello #241 every swing he made in a friend's face was sent and never drawn.
     */
    @Override public void aiStep() { updateSwingTime(); super.aiStep(); }

    /**
     * Down on his knee he only turns his head to whoever talks to him (endgame/Reckoning): the body stays as the scene has
     * it, where a mob's own would swing round under the head.
     */
    @Override protected float tickHeadTurn(float yaw, float step) {
        if (!inheritance() || castPose() != Pose.KNEEL) return super.tickHeadTurn(yaw, step);
        yBodyRot = getYRot();
        return step;
    }

    /** Crouched (a friend's hello: down, up, down) or standing, as the face he wears is drawn. */
    public void crouch(boolean on) {
        setShiftKeyDown(on);
        setPose(on ? net.minecraft.world.entity.Pose.CROUCHING : net.minecraft.world.entity.Pose.STANDING);
    }

    // ------------------------------------------------------------------
    // What the client and scenes read
    // ------------------------------------------------------------------

    public int phase() { return entityData.get(PHASE); }
    /** Whether he is the End's. */
    public boolean inheritance() { return is(512); }
    public void beginInheritance() {
        actor=false;entityData.set(FLAGS,512|FIGHTING);entityData.set(PHASE,1);
        setNoGravity(true);getNavigation().stop();getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
    }
    /** An earlier second of him, in the End: drawn, never fought ({@link #AGAIN}). */
    public void beginEcho(int phase) {
        beginInheritance();
        entityData.set(PHASE, phase); entityData.set(FLAGS, 512 | AGAIN);
        setInvulnerable(true); setSilent(true); setCustomNameVisible(false); noPhysics = true; setNoAi(true);
    }
    public boolean again() { return is(AGAIN); }
    /** One of the copies he splits himself into, in the End: fought, and driven from outside ({@link #COPY}). */
    public void beginCopy(int phase) {
        beginInheritance();
        entityData.set(PHASE, phase); entityData.set(FLAGS, 512 | COPY);
        setNoGravity(false); setCustomNameVisible(false);
        getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.4);
    }
    public boolean copy() { return is(COPY); }
    /** This body stands in place {@code place} of the {@code places} he flickers between; 0 of 0 when that is over. */
    public void flickers(int place, int places) { entityData.set(FLAGS, flags() & ~(63 << PLACE) | (place & 7) << PLACE | (places & 7) << PLACES); }
    public int place() { return flags() >> PLACE & 7; }
    public int places() { return flags() >> PLACES & 7; }
    public boolean supercharged() { return is(SUPERCHARGED); }
    public void supercharged(boolean on) { entityData.set(FLAGS, on ? entityData.get(FLAGS) | SUPERCHARGED : entityData.get(FLAGS) & ~SUPERCHARGED); }
    /** The End's phase, for his body and what of the Dragon shows on it. */
    public void inheritancePhase(int phase) { entityData.set(PHASE, phase); }
    public void inheritancePose(int phase,Pose pose,boolean casting,boolean dying) {
        entityData.set(PHASE,phase);scenePose(pose);
        entityData.set(FLAGS,512|FIGHTING|(casting?CASTING:0)|(dying?DYING:0)|HOVERING|(dying?0:entityData.get(FLAGS)&SUPERCHARGED));
    }
    public boolean inheritanceDamage(DamageSource source,float amount) { return super.hurt(source,amount); }
    /** In the frozen city of the way back ({@link FrozenCityFight}). */
    public boolean frozenCity() { return is(FROZEN_CITY); }
    /** In the frozen city: the debris shell orbits him; he is up on a roof. */
    public boolean shelled() { return is(SHELLED); }
    public boolean perched() { return is(PERCHED); }
    /** Becomes the frozen city's Sylar: fought, but every move, hit and death goes through the fight. */
    public void beginFrozenCity() {
        actor = false;
        entityData.set(FLAGS, FROZEN_CITY | FIGHTING); entityData.set(PHASE, 1);
        getNavigation().stop();
        // A hard enough blow moves him, so he can be knocked into a wall (FrozenCityFight's crash).
        getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.5);
    }
    /** The frozen city's fight sets what the client draws: his phase, his pose, and its flags (CASTING, STAGGERED...). */
    public void frozenCityState(int phase, Pose pose, int flags) {
        entityData.set(PHASE, phase); scenePose(pose); entityData.set(FLAGS, FROZEN_CITY | FIGHTING | flags);
    }
    /** What his body does from this tick, in the frozen city or the End (story/actor/SwordMotion). */
    public void swing(com.jayptucker.heroesevolved.story.actor.SwordMotion.Swing swing, int windup) {
        entityData.set(SWING, com.jayptucker.heroesevolved.story.actor.SwordMotion.pack(swing, windup, (swing() >> 16) + 1));
    }
    public int swing() { return entityData.get(SWING); }
    public void stance(float share) { if (Math.abs(share - stance()) > 0.004F || share == 0 || share >= 1) entityData.set(STANCE, share); }
    /** How near his guard is to breaking, 0 to 1 (the strip under his bar). */
    public float stance() { return entityData.get(STANCE); }

    // Client: when the swing being drawn began, and the one before it, to blend out of.
    private int shownSwing, lastSwing, swingAt, lastSwingAt;
    public int lastSwing() { return lastSwing; }
    public float swingAge(float partial) { return tickCount + partial - swingAt; }
    public float lastSwingAge(float partial) { return tickCount + partial - lastSwingAt; }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (!SWING.equals(key) || !level().isClientSide || swing() == shownSwing) return;
        lastSwing = shownSwing; lastSwingAt = swingAt;
        shownSwing = swing(); swingAt = tickCount;
    }
    /** Client: the frozen city's Sylar, for the strip under his bar. */
    private static java.lang.ref.WeakReference<SylarEntity> inCity = new java.lang.ref.WeakReference<>(null);
    public static SylarEntity inCity() {
        SylarEntity s = inCity.get();
        return s == null || s.isRemoved() || !s.frozenCity() ? null : s;
    }
    @Override public void tick() {
        super.tick();
        if (!level().isClientSide || !frozenCity() && !(inheritance() && com.jayptucker.heroesevolved.story.actor.SwordMotion.swing(swing()) != com.jayptucker.heroesevolved.story.actor.SwordMotion.Swing.NONE)) return;
        if (frozenCity()) inCity = new java.lang.ref.WeakReference<>(this);
        // His whole body faces what he fights: a mob's own drags round after its head.
        yBodyRot = yHeadRot;
    }
    /** For the frozen city's rules: the hit as the entity's own (past the fight's caps). */
    boolean frozenCityDamage(DamageSource source, float amount) { return super.hurt(source, amount); }
    public void inheritanceDeath(DamageSource source) { entityData.set(FLAGS,512|DYING);super.die(source); }
    public int flags() { return entityData.get(FLAGS); }
    public boolean is(int flag) { return (flags() & flag) != 0; }
    public boolean fighting() { return is(FIGHTING); }
    public Pose castPose() {
        Pose pose = Pose.values()[Math.clamp(entityData.get(POSE), 0, Pose.values().length - 1)];
        return pose == Pose.NONE && is(CATCHING) ? Pose.ONE_HAND : pose;
    }
    void catching(boolean active) { flag(CATCHING, active); }
    /** Who has already been told that no bullet reaches him, this fight. */
    private final java.util.Set<UUID> gunners = new java.util.HashSet<>();
    /** He stopped a round of {@code shooter}'s: the first time in a fight, they are told what to do instead. */
    public void stopped(Entity shooter) {
        if (shooter instanceof ServerPlayer p && fighting() && gunners.add(p.getUUID())) SylarVoice.warn(p, "story.heroesevolved.sylar.warn.bullets");
    }
    /** For scenes that move him by hand: how he holds himself, so a windup reads. */
    public void scenePose(Pose pose) { entityData.set(POSE, pose.ordinal()); }
    /** What a telepath hears in his head mid-fight. */
    public String mindLine() {
        if (inheritance()) return com.jayptucker.heroesevolved.endgame.EndBattle.mindLine();
        if (frozenCity()) return FrozenCityFight.mindLine();
        return "He is taking everybody in the room apart in his head, and putting them back. It costs him nothing.";
    }

    /** What he holds, for whoever copies him: his own telekinesis. */
    public List<ResourceLocation> collection() { return List.of(com.jayptucker.heroesevolved.ability.registry.ModAbilities.TELEKINESIS_ID); }

    private void flag(int flag, boolean on) { entityData.set(FLAGS, on ? flags() | flag : flags() & ~flag); }
    public void hovering(boolean on) { flag(HOVERING, on); setNoGravity(on); }

    // ------------------------------------------------------------------
    // A borrowed shape (an animal, or a friend's face)
    // ------------------------------------------------------------------

    private com.jayptucker.heroesevolved.shapeshift.ShapeshiftForm wearing;

    /** What shape he wears now (null: his own). */
    public com.jayptucker.heroesevolved.shapeshift.ShapeshiftForm wearing() { return wearing; }

    /** He wears {@code form} (null: his own face), drawn by the Shapeshifting client like any morph. */
    public void wear(com.jayptucker.heroesevolved.shapeshift.ShapeshiftForm form, boolean animate) {
        wearing = form;
        if (!level().isClientSide)
            net.neoforged.neoforge.network.PacketDistributor.sendToPlayersTrackingEntity(this, morphPayload(animate));
    }

    public com.jayptucker.heroesevolved.network.MorphStatePayload morphPayload(boolean animate) {
        return new com.jayptucker.heroesevolved.network.MorphStatePayload(getId(), java.util.Optional.ofNullable(wearing), animate, 0);
    }

    /** Whom his moves hurt: fighters, and anything on their side (golems, villagers, pets); never another monster. */
    boolean foe(LivingEntity e) {
        if (e == this || !e.isAlive() || e.isSpectator() || e.isInvulnerable()) return false;
        if (e instanceof Player p) return !p.isCreative();
        return e instanceof AbstractGolem || e instanceof AbstractVillager || e instanceof TamableAnimal pet && pet.isTame();
    }

    List<LivingEntity> foesNear(Vec3 at, double radius) {
        return level().getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(at, at).inflate(radius, 6, radius), this::foe);
    }

    /** The colour index ({@link MimicColors}) of a power; his own telekinesis' for none. */
    static int colour(ResourceLocation power) { return MimicColors.index(power == null ? "telekinesis" : power.getPath()); }

    static void push(Entity e, Vec3 velocity) { e.setDeltaMovement(velocity); e.hurtMarked = true; }

    static Vec3 flat(Vec3 v) { Vec3 f = new Vec3(v.x, 0, v.z); return f.lengthSqr() < 1e-6 ? new Vec3(0, 0, 1) : f.normalize(); }

    Vec3 hand() { return position().add(0, 1.45, 0).add(flat(getLookAngle()).scale(0.45)); }

    void sound(Vec3 at, SoundEvent sound, float volume, float pitch) {
        level().playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch);
    }

    // ------------------------------------------------------------------
    // An actor: him standing in a scene
    // ------------------------------------------------------------------

    private boolean actor;

    /**
     * Makes him a story actor: he stands where he is put, turns to watch whoever is nearest, and
     * cannot be hurt (a hand moves, and whoever struck at him is somewhere else).
     */
    public void actor(boolean actor) { this.actor = actor; if (actor) getNavigation().stop(); }
    public boolean actor() { return actor && !fighting(); }

    private void tickActor(ServerLevel level) {
        getNavigation().stop();
        Player near = level.getNearestPlayer(this, 12);
        if (near != null && !near.isSpectator()) getLookControl().setLookAt(near, 30, 30);
    }

    // ------------------------------------------------------------------
    // Nothing but a power holds him (Unbound, Meddling)
    // ------------------------------------------------------------------

    private final Unbound unbound = new Unbound(this);
    /** What he does about whatever tries to hold him, and whom he would rather have for it. */
    public Unbound unbound() { return unbound; }

    /** What getting loose has to know of the fight he is in now, or null: a scene, a copy of him, a talk. */
    @javax.annotation.Nullable Unbound.Ring ring() {
        if (level().isClientSide || actor() || copy() || again()) return null;
        if (inheritance()) return com.jayptucker.heroesevolved.endgame.EndBattle.ringOf(this);
        return frozenCity() ? FrozenCityFight.ring(this) : null;
    }

    /** Nothing but this mod or the game takes him out of the world: caught in an item, he is still standing there. */
    private boolean kept(RemovalReason reason) {
        return !level().isClientSide && isAlive() && !isRemoved() && (reason == RemovalReason.DISCARDED || reason == RemovalReason.KILLED) && unbound.refuses(false);
    }
    @Override public boolean startRiding(Entity vehicle, boolean force) { return (level().isClientSide || unbound.rides(vehicle)) && super.startRiding(vehicle, force); }
    @Override public void setLeashedTo(Entity holder, boolean broadcast) { if (level().isClientSide || !unbound.refuses(true)) super.setLeashedTo(holder, broadcast); }
    @Override public boolean addEffect(MobEffectInstance effect, @javax.annotation.Nullable Entity source) {
        return (level().isClientSide || !unbound.shrugs(effect, source)) && super.addEffect(effect, source);
    }
    @Override public void forceAddEffect(MobEffectInstance effect, @javax.annotation.Nullable Entity source) {
        if (level().isClientSide || !unbound.shrugs(effect, source)) super.forceAddEffect(effect, source);
    }
    /** Whether this mod switched his mind off (a scene, a test), so nobody switches it back on for him. */
    boolean quieted;
    @Override public void setNoAi(boolean off) {
        if (off && !level().isClientSide) { if (unbound.refuses(false)) return; quieted = true; }
        super.setNoAi(off);
    }
    @Override public Entity changeDimension(net.minecraft.world.level.portal.DimensionTransition to) { return level().isClientSide || !unbound.refuses(true) ? super.changeDimension(to) : null; }
    @Override public boolean teleportTo(ServerLevel to, double x, double y, double z, Set<net.minecraft.world.entity.RelativeMovement> relative, float yaw, float pitch) {
        return (to == level() || !unbound.refuses(true)) && super.teleportTo(to, x, y, z, relative, yaw, pitch);
    }
    @Override public boolean canUsePortal(boolean passengers) { return false; }
    /** Webs, thorns and powder snow close on nothing; mud and honey don't drag at him. */
    @Override public void makeStuckInBlock(net.minecraft.world.level.block.state.BlockState state, Vec3 motion) {}
    @Override protected float getBlockSpeedFactor() { return 1; }
    @Override protected float getBlockJumpFactor() { return 1; }

    /** He folds away like a watch case closing: gone. */
    public void foldAway() {
        if (level() instanceof ServerLevel level) {
            SetPiecePayload.send(level, Piece.SYLAR_ARRIVE, position(), getEyePosition(), 1, null);
            sound(position(), SoundEvents.BELL_RESONATE, 1.0F, 0.6F);
        }
        discard();
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        // In the End his fight moves him (endgame/Inheritance); before it and after it he stays where the scenes put him.
        if(inheritance()){fallDistance=0;if(duel()==null){getNavigation().stop();setDeltaMovement(Vec3.ZERO);}return;}
        if (frozenCity()) { fallDistance = 0; return; }
        if (level() instanceof ServerLevel actorLevel && actor()) tickActor(actorLevel);
    }

    // ------------------------------------------------------------------
    // Taking damage
    // ------------------------------------------------------------------

    @Override public boolean hurt(DamageSource source, float amount) {
        if(inheritance())return com.jayptucker.heroesevolved.endgame.EndBattle.sylarHit(this,source,amount);
        if (frozenCity()) return level().isClientSide ? false : FrozenCityFight.hurt(this, source, amount);
        if (!level().isClientSide && actor() && !com.jayptucker.heroesevolved.combat.BossGear.unstoppable(source)) {
            // He is here to talk. A hand moves, and whoever struck at him is somewhere else.
            if (source.getEntity() instanceof LivingEntity attacker)
                push(attacker, flat(attacker.position().subtract(position())).scale(1.2).add(0, 0.4, 0));
            return false;
        }
        return super.hurt(source, amount);
    }

    /** A hit counts as charged: a full-strength swing, a critical arrow, or a blow of eight or more. */
    public static boolean charged(DamageSource source, float amount) {
        if (source.getDirectEntity() instanceof AbstractArrow arrow) return arrow.isCritArrow();
        if (source.getEntity() instanceof Player player && source.getDirectEntity() == player && SylarEvents.fullSwing(player)) return true;
        return amount >= 8 && source.getEntity() instanceof Player;
    }

    // ------------------------------------------------------------------
    // Housekeeping
    // ------------------------------------------------------------------

    @Override public boolean isPushable() { return !fighting() && super.isPushable(); }
    @Override public boolean causeFallDamage(float distance, float multiplier, DamageSource source) { return !fighting() && super.causeFallDamage(distance, multiplier, source); }
    @Override public void remove(RemovalReason reason) { if (!kept(reason)) super.remove(reason); }
    @Override public boolean shouldBeSaved() { return false; }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 128 * 128; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public Component getName() { return hasCustomName() ? super.getName() : Component.translatable("entity.heroesevolved.sylar"); }

    // ------------------------------------------------------------------
    // A lock an aimed power can answer (the frozen city's shell, the line to the holder, the rooftops)
    // ------------------------------------------------------------------

    @Override public com.jayptucker.heroesevolved.combat.BossLocks.Lock lock() {
        if (level().isClientSide) return null;
        return inheritance() ? com.jayptucker.heroesevolved.endgame.EndBattle.sylarLock(this) : frozenCity() ? FrozenCityFight.lockOn(this) : null;
    }
    /** The hand-to-hand fight he is in now (combat/duel/Duel), or null. */
    @Override public com.jayptucker.heroesevolved.combat.duel.Duel duel() {
        if (level().isClientSide) return null;
        if (inheritance()) return com.jayptucker.heroesevolved.endgame.EndBattle.duelOf(this);
        return frozenCity() && FrozenCityFight.sylar() == this ? FrozenCityFight.state() : null;
    }
    @Override public Vec3 aimPoint() { return getBoundingBox().getCenter(); }
    @Override public void answered(ServerPlayer player, com.jayptucker.heroesevolved.combat.BossLocks.Key key) {
        if (inheritance()) com.jayptucker.heroesevolved.endgame.EndBattle.sylarAnswered(this, player, key);
        else if (frozenCity()) FrozenCityFight.answered(this, player, key);
    }
}
