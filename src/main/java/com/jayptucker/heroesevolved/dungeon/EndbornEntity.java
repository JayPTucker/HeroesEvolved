package com.jayptucker.heroesevolved.dungeon;

import com.jayptucker.heroesevolved.combat.Telegraphs;
import com.jayptucker.heroesevolved.gifted.GiftedMob;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.hydro.HydroService;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * An Endborn (docs/relics-and-dungeons.md, "Who is in them"): an enderman and a person run together in the dark between
 * the worlds. The body is the enderman's, long and thin or broad; what it wears, and one eye, are somebody's. It folds
 * through space, always by a seam that shows first where it will step out; water burns it and pins it; look it in the eye
 * and it comes. One given a power ({@link GiftedMobs#bestow}) casts it as any gifted mob does.
 *
 * <p>What it is doing is one synced {@link Act}, so the model poses it and the art draws from it on the same clock.</p>
 */
public class EndbornEntity extends Monster {
    /** Strider: thin and quick. Hauler: broad, slow, throws cargo. Navigator: the freighter's keeper. */
    public enum Kind { STRIDER, HAULER, NAVIGATOR }
    /**
     * What its body is doing. LURK: hunched and still until someone comes. RAKE: long arms back, then through. FOLD:
     * drawing in before it folds. REEL: off balance. LIFT, HOLD, THROW: a Hauler's cargo. SLAM: both fists down. The rest
     * are the Navigator's.
     */
    public enum Act { NONE, LURK, RAKE, FOLD, REEL, LIFT, HOLD, THROW, SLAM, BEARING, DEADFALL, NORTH, SPENT, DYING }

    /** Ticks into a RAKE its arms come through; into a FOLD it is gone; into a THROW the cargo leaves; into a SLAM it lands. */
    public static final int RAKE_LANDS = 10, FOLD_AT = 12, THROW_LEAVES = 10, SLAM_LANDS = 15;
    /** A thrown crate's flight, and the ring it lands in: marked as the throw starts. */
    public static final int CARGO_FLIGHT = 16;
    public static final double CARGO_RADIUS = 2.2, SLAM_RADIUS = 3.2, RAKE_REACH = 3.2;
    public static final int REEL_TICKS = 30;
    /** What a blow does to one off balance, and what gets through cargo held in front. */
    static final float REELING = 1.5F, SHIELDED = .3F;

    private static final EntityDataAccessor<Byte> KIND = SynchedEntityData.defineId(EndbornEntity.class, EntityDataSerializers.BYTE),
            ACT = SynchedEntityData.defineId(EndbornEntity.class, EntityDataSerializers.BYTE);

    /** Ticks since the act began, on each side. */
    protected int actTicks;
    protected int foldRests, dodgeRests, blowRests, throwRests = 40;
    private Vec3 foldTo, cargoAt;
    private int cargoFalls = -1;
    /** The dungeon it belongs to, if a room made it: it goes when that room is over. */
    private String dungeon = "";
    private int stray;

    public EndbornEntity(EntityType<? extends EndbornEntity> type, Level level) {
        super(type, level);
        xpReward = 12;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 34).add(Attributes.MOVEMENT_SPEED, .3)
                .add(Attributes.ATTACK_DAMAGE, 6).add(Attributes.FOLLOW_RANGE, 40).add(Attributes.STEP_HEIGHT, 1);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(KIND, (byte) 0);
        b.define(ACT, (byte) 0);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 12));
        targetSelector.addGoal(1, new HurtByTargetGoal(this, EndbornEntity.class));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 5, true, false, e -> act() != Act.LURK));
    }

    // ------------------------------------------------------------------ what it is and what it is doing

    public Kind kind() { return Kind.values()[Math.clamp(entityData.get(KIND), 0, Kind.values().length - 1)]; }
    public EndbornEntity kind(Kind kind) {
        entityData.set(KIND, (byte) kind.ordinal());
        if (kind == Kind.HAULER) {
            getAttribute(Attributes.MAX_HEALTH).setBaseValue(64);
            getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(9);
            getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(.22);
            getAttribute(Attributes.ARMOR).setBaseValue(6);
            getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(.6);
            setHealth(getMaxHealth());
            xpReward = 20;
        }
        refreshDimensions();
        return this;
    }
    public Act act() { return Act.values()[Math.clamp(entityData.get(ACT), 0, Act.values().length - 1)]; }
    public void act(Act act) { entityData.set(ACT, (byte) act.ordinal()); actTicks = 0; }
    public float actTicks(float partial) { return actTicks + partial; }
    /** Cargo is in its hands. */
    public boolean carrying() { Act a = act(); return a == Act.HOLD || a == Act.LIFT && actTicks >= 8 || a == Act.THROW && actTicks < THROW_LEAVES; }
    public boolean reeling() { Act a = act(); return a == Act.REEL || a == Act.SPENT; }
    /** Wet through: it burns, and it can't fold. */
    public boolean wet() { return isInWaterRainOrBubble() || HydroService.soaked(this); }

    @Override public net.minecraft.world.entity.EntityDimensions getDefaultDimensions(net.minecraft.world.entity.Pose pose) {
        var d = super.getDefaultDimensions(pose);
        return entityData != null && kind() == Kind.HAULER ? d.scale(1.5F, 1) : d;
    }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (ACT.equals(key) && level().isClientSide) actTicks = 0;
        if (KIND.equals(key)) refreshDimensions();
    }

    /** Marks it as a room's: it is taken away with the room, and after a restart that left it behind. */
    public EndbornEntity of(String dungeon) { this.dungeon = dungeon; return this; }
    /** Whether a dungeon's room made it, and so whether it is that fight's to keep. */
    public boolean kept() { return !dungeon.isEmpty(); }

    // ------------------------------------------------------------------ every tick

    @Override public void aiStep() {
        super.aiStep();
        actTicks++;
        if (level().isClientSide) return;
        if (!dungeon.isEmpty()) {
            Run run = Dungeons.run(dungeon);
            stray = run == null || run.fight() == null ? stray + 1 : 0;
            if (stray > 40) { discard(); return; }
        }
        if (foldRests > 0) foldRests--;
        if (dodgeRests > 0) dodgeRests--;
        if (blowRests > 0) blowRests--;
        if (throwRests > 0) throwRests--;
        if (cargoFalls >= 0 && --cargoFalls < 0) cargoLands();
        if (isAlive() && wet() && tickCount % 20 == 0) hurt(damageSources().drown(), 1);
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (kind() == Kind.NAVIGATOR) return;
        Act act = act();
        if (act == Act.LURK) { lurk(); return; }
        stared();
        LivingEntity target = getTarget();
        GiftedMob gift = GiftedMobs.of(this);
        switch (act) {
            case REEL -> { getNavigation().stop(); if (actTicks >= REEL_TICKS) act(Act.NONE); return; }
            case RAKE -> {
                getNavigation().stop();
                if (target != null && actTicks < RAKE_LANDS - 3) face(target);
                if (actTicks == RAKE_LANDS) rake(RAKE_REACH, (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
                if (actTicks >= RAKE_LANDS + 8) { act(Act.NONE); blowRests = 14; }
                return;
            }
            case FOLD -> { getNavigation().stop(); if (actTicks >= FOLD_AT) step(true); return; }
            case SLAM -> { getNavigation().stop(); if (actTicks == SLAM_LANDS) slam(); if (actTicks >= SLAM_LANDS + 12) { act(Act.NONE); blowRests = 22; } return; }
            case LIFT -> { getNavigation().stop(); if (actTicks >= 18) act(Act.HOLD); return; }
            case HOLD -> {
                if (target == null) { if (actTicks > 60) act(Act.NONE); return; }
                face(target);
                getNavigation().moveTo(target, .8);
                if (actTicks >= 22 && hasLineOfSight(target)) aim(target);
                return;
            }
            case THROW -> {
                getNavigation().stop();
                if (actTicks == THROW_LEAVES) {
                    cargoFalls = CARGO_FLIGHT;
                    playSound(SoundEvents.ENDER_DRAGON_FLAP, 1, .7F);
                }
                if (actTicks >= THROW_LEAVES + 12) { act(Act.NONE); throwRests = 90; }
                return;
            }
            default -> { }
        }
        if (target == null || !target.isAlive()) { getNavigation().stop(); return; }
        if (gift != null && (gift.casting() || gift.staggered())) return;
        double d = distanceTo(target);
        boolean sight = hasLineOfSight(target);
        if (kind() == Kind.HAULER) {
            if (d < 2.9 && blowRests == 0) { act(Act.SLAM); warnSlam(); return; }
            if (d > 4.5 && d < 22 && sight && throwRests == 0) {
                act(Act.LIFT);
                playSound(SoundEvents.CHAIN_BREAK, 1.4F, .6F);
                return;
            }
        } else {
            if (d < 2.7 && blowRests == 0 && sight) { act(Act.RAKE); playSound(SoundEvents.ENDERMAN_HURT, .7F, .6F); return; }
            if (d > 4 && d < 20 && foldRests == 0 && !wet() && random.nextInt(8) == 0 && foldBeside(target)) return;
        }
        getNavigation().moveTo(target, 1.1);
        getLookControl().setLookAt(target, 40, 40);
    }

    /** Standing in the dark until someone comes near, or strikes it. */
    private void lurk() {
        getNavigation().stop();
        for (Player p : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(4.5, 1.5, 4.5)))
            if (p.isAlive() && !p.isCreative() && !p.isSpectator() && hasLineOfSight(p)) { wake(p); return; }
    }
    public void wake(LivingEntity by) {
        if (act() != Act.LURK) return;
        act(Act.NONE);
        setTarget(by);
        playSound(SoundEvents.ENDERMAN_SCREAM, 1.3F, .7F);
    }

    /** Look one in the eye and it comes for you, whoever it was after. */
    private void stared() {
        if (tickCount % 5 != 0) return;
        for (Player p : level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(18), p -> p != getTarget() && p.isAlive() && !p.isCreative() && !p.isSpectator())) {
            Vec3 to = getEyePosition().subtract(p.getEyePosition());
            double far = to.length();
            if (far > 1 && p.getViewVector(1).dot(to.scale(1 / far)) > 1 - .02 / far && p.hasLineOfSight(this)) {
                setTarget(p);
                playSound(SoundEvents.ENDERMAN_STARE, 1, .8F);
                return;
            }
        }
    }

    protected void face(LivingEntity target) {
        getLookControl().setLookAt(target, 60, 60);
        float yaw = (float) (Math.toDegrees(Math.atan2(target.getZ() - getZ(), target.getX() - getX())) - 90);
        setYRot(yaw); setYHeadRot(yaw); setYBodyRot(yaw);
    }

    // ------------------------------------------------------------------ folding

    /** Draws in and opens a seam at {@code target}'s side; it steps out of it {@link #FOLD_AT} ticks later. */
    private boolean foldBeside(LivingEntity target) {
        Vec3 to = beside(target, 1.9);
        if (to == null) return false;
        fold(to, FOLD_AT);
        return true;
    }
    protected void fold(Vec3 to, int opens) {
        foldTo = to;
        act(Act.FOLD);
        SetPiecePayload.sendSeeded((ServerLevel) level(), Piece.ENDBORN_SEAM, to, position(), 1, this, 0, opens);
        level().playSound(null, to.x, to.y, to.z, SoundEvents.PORTAL_TRIGGER, SoundSource.HOSTILE, .35F, 1.7F);
    }
    protected Vec3 foldSpot() { return foldTo; }
    /** A spot {@code away} blocks from {@code target}, to its side or behind it, that this body fits and may reach. */
    protected Vec3 beside(LivingEntity target, double away) {
        float yaw = (float) Math.toRadians(target.getYRot());
        for (int i = 0; i < 8; i++) {
            double a = yaw + Math.PI / 2 + Math.PI * (random.nextBoolean() ? 1 : 0) + (random.nextDouble() - .5) * (1 + i * .35);
            Vec3 at = stand(target.position().add(-Math.sin(a) * away, 0, Math.cos(a) * away));
            if (at != null) return at;
        }
        return null;
    }
    /** {@code at}, dropped onto the floor under it, if this body has room there and may be there; or null. */
    protected Vec3 stand(Vec3 at) {
        for (int dy = 1; dy >= -3; dy--) {
            BlockPos under = BlockPos.containing(at.x, at.y + dy - 1, at.z);
            if (!level().getBlockState(under).isFaceSturdy(level(), under, net.minecraft.core.Direction.UP)) continue;
            Vec3 to = new Vec3(at.x, under.getY() + 1, at.z);
            if (level().noCollision(this, getDimensions(getPose()).makeBoundingBox(to)) && Dungeons.mayReach((ServerLevel) level(), position(), to)) return to;
        }
        return null;
    }
    /** Goes through; {@code strikes}: comes out with its arms already back. */
    private void step(boolean strikes) {
        Vec3 to = foldTo;
        foldTo = null;
        foldRests = 90;
        if (to == null || wet() || !level().noCollision(this, getDimensions(getPose()).makeBoundingBox(to))) { act(Act.NONE); return; }
        go(to);
        if (getTarget() != null) face(getTarget());
        if (strikes) { act(Act.RAKE); actTicks = 2; } else act(Act.NONE);
    }
    protected void go(Vec3 to) {
        SetPiecePayload.sendSeeded((ServerLevel) level(), Piece.ENDBORN_GONE, position(), to, getBbHeight(), null, 0, 0);
        teleportTo(to.x, to.y, to.z);
        level().playSound(null, to.x, to.y, to.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1, .7F);
    }

    // ------------------------------------------------------------------ its blows

    protected boolean foe(Entity e) {
        return e instanceof LivingEntity l && l.isAlive() && !(e instanceof EndbornEntity) && !(e instanceof CoilEntity)
                && (e instanceof Player p ? !p.isCreative() && !p.isSpectator() : e == getTarget() || !(e instanceof net.minecraft.world.entity.monster.Enemy) && e instanceof net.minecraft.world.entity.TamableAnimal t && t.isTame());
    }
    protected List<LivingEntity> foes(Vec3 at, double radius) {
        return level().getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(radius, 3, radius), e -> foe(e) && flat(e.position().subtract(at)) <= radius);
    }
    static double flat(Vec3 v) { return Math.sqrt(v.x * v.x + v.z * v.z); }

    /** Both long arms through whatever is in front of it. */
    protected void rake(double reach, float damage) {
        Vec3 look = Vec3.directionFromRotation(0, getYRot());
        for (LivingEntity e : foes(position(), reach + .4)) {
            Vec3 to = e.position().subtract(position());
            double d = flat(to);
            if (d > .8 && (to.x * look.x + to.z * look.z) / d < .1) continue;
            strike(e, damage);
            e.push(look.x * .35, .12, look.z * .35);
        }
        playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 1, .6F);
    }
    protected boolean strike(LivingEntity e, float damage) { return e.hurt(damageSources().mobAttack(this), damage); }

    void warnSlam() {
        SetPiecePayload.sendSeeded((ServerLevel) level(), Piece.ENDBORN_RING, position(), position(), (float) SLAM_RADIUS, this, 0, SLAM_LANDS);
        Telegraphs.circle((ServerLevel) level(), position(), SLAM_RADIUS, SLAM_LANDS);
        playSound(SoundEvents.RAVAGER_STEP, 1.4F, .6F);
    }
    private void slam() {
        for (LivingEntity e : foes(position(), SLAM_RADIUS)) {
            if (Math.abs(e.getY() - getY()) > 1.6) continue;
            strike(e, (float) getAttributeValue(Attributes.ATTACK_DAMAGE));
            Vec3 away = e.position().subtract(position());
            double d = Math.max(.4, flat(away));
            e.push(away.x / d * .8, .35, away.z / d * .8);
        }
        com.jayptucker.heroesevolved.network.CameraShakePayload.sendAround((ServerLevel) level(), position(), 10, .35F, 5);
        playSound(SoundEvents.ANVIL_LAND, 1.2F, .5F);
    }

    /** Marks where {@code target} stands, and lets fly at it. */
    void aim(LivingEntity target) {
        act(Act.THROW);
        cargoAt = target.position();
        int lands = THROW_LEAVES + CARGO_FLIGHT;
        SetPiecePayload.sendSeeded((ServerLevel) level(), Piece.ENDBORN_CARGO, position().add(0, getBbHeight(), 0), cargoAt, (float) CARGO_RADIUS, this, 0, lands);
        Telegraphs.circle((ServerLevel) level(), cargoAt, CARGO_RADIUS, lands);
        playSound(SoundEvents.ENDERMAN_SCREAM, 1, .5F);
    }
    private void cargoLands() {
        if (cargoAt == null) return;
        ServerLevel level = (ServerLevel) level();
        for (LivingEntity e : foes(cargoAt, CARGO_RADIUS)) {
            if (Math.abs(e.getY() - cargoAt.y) > 2.2) continue;
            strike(e, (float) getAttributeValue(Attributes.ATTACK_DAMAGE) + 1);
            e.push(0, .3, 0);
        }
        com.jayptucker.heroesevolved.network.CameraShakePayload.sendAround(level, cargoAt, 9, .3F, 4);
        level.playSound(null, cargoAt.x, cargoAt.y, cargoAt.z, SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, SoundSource.HOSTILE, 1, .6F);
        cargoAt = null;
    }

    // ------------------------------------------------------------------ being hit

    @Override public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || kind() == Kind.NAVIGATOR) return super.hurt(source, amount);
        if (com.jayptucker.heroesevolved.combat.BossGear.unstoppable(source)) return super.hurt(source, amount);
        // Its own kind's feet leave the ground too when a hold turns over.
        if (source.is(DamageTypeTags.IS_FALL)) return false;
        if (act() == Act.LURK && source.getEntity() instanceof LivingEntity by) wake(by);
        boolean shot = source.is(DamageTypeTags.IS_PROJECTILE) || source.getDirectEntity() != null && source.getDirectEntity() != source.getEntity();
        if (shot && kind() == Kind.STRIDER && dodgeRests == 0 && !wet() && !reeling() && source.getEntity() instanceof LivingEntity by && dodge(by)) return false;
        if (reeling()) amount *= REELING;
        if (carrying() && source.getSourcePosition() != null) {
            Vec3 to = source.getSourcePosition().subtract(position());
            Vec3 look = Vec3.directionFromRotation(0, getYRot());
            if (to.x * look.x + to.z * look.z > .3 * flat(to)) {
                amount *= SHIELDED;
                playSound(SoundEvents.SHIELD_BLOCK, 1, .6F);
            }
        }
        return super.hurt(source, amount);
    }

    /** Out from under a shot: gone before it arrives, and off balance where it comes out. */
    private boolean dodge(LivingEntity from) {
        for (int i = 0; i < 10; i++) {
            double a = random.nextDouble() * Math.PI * 2, d = 4 + random.nextDouble() * 4;
            Vec3 to = stand(position().add(Math.cos(a) * d, 0, Math.sin(a) * d));
            if (to == null) continue;
            go(to);
            dodgeRests = 100;
            act(Act.REEL);
            setTarget(from);
            return true;
        }
        return false;
    }

    /** A bucket thrown over one: it is soaked, and burns. */
    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        if (!held.is(Items.WATER_BUCKET)) return super.mobInteract(player, hand);
        if (!level().isClientSide) {
            HydroService.soak(this, 200);
            hurt(damageSources().playerAttack(player), 4);
            playSound(SoundEvents.GENERIC_SPLASH, 1, 1);
            player.setItemInHand(hand, ItemUtils.createFilledResult(held, player, new ItemStack(Items.BUCKET)));
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    // ------------------------------------------------------------------

    @Override public boolean removeWhenFarAway(double distance) { return dungeon.isEmpty() && super.removeWhenFarAway(distance); }
    @Override protected boolean isSunBurnTick() { return false; }
    @Override public int getMaxFallDistance() { return 12; }
    @Override public boolean causeFallDamage(float distance, float factor, DamageSource source) { return false; }
    @Override protected SoundEvent getAmbientSound() { return act() == Act.LURK ? null : SoundEvents.ENDERMAN_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENDERMAN_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENDERMAN_DEATH; }
    @Override public float getVoicePitch() { return kind() == Kind.HAULER ? .5F : .75F; }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("Kind", entityData.get(KIND));
        tag.putString("Dungeon", dungeon);
        tag.putBoolean("Lurking", act() == Act.LURK);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(KIND, tag.getByte("Kind"));
        dungeon = tag.getString("Dungeon");
        if (tag.getBoolean("Lurking")) act(Act.LURK);
        refreshDimensions();
    }
}
