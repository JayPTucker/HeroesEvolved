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
 * and it comes. One given a power ({@link GiftedMobs#bestow}) casts it as any gifted mob does. It folds only to where it can
 * see, so a shut door keeps it out. Out at night ({@link #nightly}) it belongs to {@code nights/Nights}, which sends it.
 *
 * <p>What it is doing is one synced {@link Act}, so the model poses it and the art draws from it on the same clock.</p>
 */
public class EndbornEntity extends Monster {
    /** Strider: thin and quick. Hauler: broad, slow, throws cargo. Navigator: the freighter's keeper. Tomas: the one who never fights.
     *  First: the one who fell first and has been here longest (reborn/DeepHall); it only talks yet. */
    public enum Kind { STRIDER, HAULER, NAVIGATOR, TOMAS, FIRST }
    /**
     * What its body is doing. LURK: hunched and still until someone comes. RAKE: long arms back, then through. FOLD:
     * drawing in before it folds. REEL: off balance. LIFT, HOLD, THROW: a Hauler's cargo. SLAM: both fists down. BEARING
     * to DYING are the Navigator's. WATCH: upright and still, looking at somebody. HANDS: both hands up, and empty (Tomas).
     * SIT: on the ground, long arms round its knees. PART: drawing folded dark aside with both hands. CRADLE: somebody small
     * lifted against its chest. HELD: the Navigator's hands behind her, on the wheel in her back; WHEEL: the same through the
     * film of Lily being taken, to where she lets go of it (both on {@code reborn/ShipGeometry}'s ticks, as PART is). RUNS_IN and
     * ENTHRONED: whoever brings the First the news, and the First in its seat (on {@code newworld/ThroneGeometry}'s). FEELS: a power
     * has woken in one of the people they are looking for, and every one of them knows it at once (on {@code newworld/FeltGeometry}'s).
     */
    public enum Act { NONE, LURK, RAKE, FOLD, REEL, LIFT, HOLD, THROW, SLAM, BEARING, DEADFALL, NORTH, SPENT, DYING, WATCH, HANDS, SIT, PART, CRADLE, HELD, WHEEL, RUNS_IN, ENTHRONED, FEELS }

    /** Ticks into a RAKE its arms come through; into a FOLD it is gone; into a THROW the cargo leaves; into a SLAM it lands. */
    public static final int RAKE_LANDS = 10, FOLD_AT = 12, THROW_LEAVES = 10, SLAM_LANDS = 15;
    /** A thrown crate's flight, and the ring it lands in: marked as the throw starts. */
    public static final int CARGO_FLIGHT = 16;
    public static final double CARGO_RADIUS = 2.2, SLAM_RADIUS = 3.2, RAKE_REACH = 3.2;
    public static final int REEL_TICKS = 30;
    /** How long one that has just stepped out at night stands and looks before it comes. */
    public static final int LOOKS = 30;
    /** What a blow does to one off balance, and what gets through cargo held in front. */
    static final float REELING = 1.5F, SHIELDED = .3F;

    private static final EntityDataAccessor<Byte> KIND = SynchedEntityData.defineId(EndbornEntity.class, EntityDataSerializers.BYTE),
            ACT = SynchedEntityData.defineId(EndbornEntity.class, EntityDataSerializers.BYTE);

    /** Ticks since the act began, on each side. */
    protected int actTicks;
    protected int foldRests, dodgeRests, blowRests, throwRests = 40;
    private Vec3 foldTo, cargoAt;
    /** Hunting with one that has a power: which, its own place at the foe's side, how long it has stood there, and how long it still goes in. */
    private EndbornEntity lead;
    private Vec3 flank;
    private int waited, goesIn;
    /** It sees its foe and can't walk to them: a Strider is taller than a doorway. */
    private boolean shutOut;
    private int cargoFalls = -1;
    /** The dungeon it belongs to, if a room made it: it goes when that room is over. */
    private String dungeon = "";
    private int stray;
    /** Out at night, where it has been told to stand and whom to look at, and whether it is on its way out of here for good. */
    private boolean night, still, leaving;
    /** A scene's own: it is never saved, and it walks where the scene sends it. */
    private boolean scenes;
    private Vec3 walks;
    private double walkSpeed;
    private Vec3 post;
    private LivingEntity looksAt;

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
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 5, true, false, e -> act() != Act.LURK && may(e)));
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
    /** On a film's own clock: {@code ticks} into {@code act}, whatever it was doing (a client's own Endborn, client/newworld/ThroneFilm). */
    public void act(Act act, int ticks) { if (act() != act) act(act); actTicks = ticks; }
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

    /** Out at night: {@code nights/Nights} sent it, and it goes when that has forgotten it. */
    public EndbornEntity nightly() { night = true; return this; }
    /** It only stands and looks ({@code nights/Watcher}). */
    public EndbornEntity still() { still = true; act(Act.WATCH); return this; }
    /** Where to stand while it has nobody to go for, and whom to look at from there; or nowhere. */
    public void post(Vec3 at, LivingEntity look) { post = at; looksAt = look; }
    public boolean posted() { return post != null; }
    public Vec3 postAt() { return post; }
    /** A scene made it, and whoever plays that is the one who takes it away again: never saved, never far enough off to go by itself. */
    public EndbornEntity ofScene() { scenes = true; setPersistenceRequired(); return this; }
    @Override public boolean shouldBeSaved() { return !scenes && super.shouldBeSaved(); }
    /** One that never fights goes to {@code at} on foot and stops there. */
    public void walks(Vec3 at, double speed) { walks = at; walkSpeed = speed; }
    public boolean walking() { return walks != null; }
    /** Put down at {@code at}, looking {@code yaw}: wherever it was going, it is there. */
    public void place(Vec3 at, float yaw) {
        walks = null;
        getNavigation().stop();
        moveTo(at.x, at.y, at.z, yaw, 0);
        turned(yaw);
    }
    /** All of it looks {@code yaw}. */
    public void turned(float yaw) { setYRot(yaw); setYHeadRot(yaw); setYBodyRot(yaw); }
    /** Whether it only looks, or only talks: it never goes for anyone, no mob goes for it ({@code Dungeons.spared}), and it is gone if a player strikes it. */
    public boolean harmless() { return kind() == Kind.TOMAS || kind() == Kind.FIRST || still; }
    /** Whether it may go for {@code e}. */
    private boolean may(LivingEntity e) { return !leaving && !harmless() && (!night || !(e instanceof Player p) || com.jayptucker.heroesevolved.nights.Nights.open(p)); }
    @Override public void setTarget(LivingEntity target) { super.setTarget(target == null || may(target) ? target : null); }
    /** It draws in, folds, and is gone from here for good. */
    public void away() {
        if (leaving) return;
        setTarget(null);
        leaving = true;
        act(Act.FOLD);
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.PORTAL_TRIGGER, SoundSource.HOSTILE, .35F, 1.7F);
    }
    public boolean leaving() { return leaving; }

    // ------------------------------------------------------------------ every tick

    @Override public void aiStep() {
        super.aiStep();
        actTicks++;
        if (level().isClientSide) return;
        if (!dungeon.isEmpty()) {
            Run run = Dungeons.run(dungeon);
            stray = run == null || !run.plan.busy(run) ? stray + 1 : 0;
            if (stray > 40) { discard(); return; }
        } else if (night) {
            stray = com.jayptucker.heroesevolved.nights.Nights.knows(this) || leaving ? 0 : stray + 1;
            if (stray > 40) { away(); return; }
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
        if (leaving) {
            getNavigation().stop();
            if (actTicks < FOLD_AT) return;
            SetPiecePayload.sendSeeded((ServerLevel) level(), Piece.ENDBORN_GONE, position(), position().add(0, 6, 0), getBbHeight(), null, 0, 0);
            level().playSound(null, getX(), getY(), getZ(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1, .7F);
            discard();
            return;
        }
        if (act == Act.LURK) { lurk(); return; }
        if (harmless()) { only(act); return; }
        stared();
        LivingEntity target = getTarget();
        if (target != null && !may(target)) { setTarget(null); target = null; }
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
            case WATCH -> { getNavigation().stop(); if (looksAt != null) face(looksAt); if (actTicks >= LOOKS) act(Act.NONE); return; }
            case FOLD -> { getNavigation().stop(); if (actTicks >= FOLD_AT) step(target != null); return; }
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
        if (target == null || !target.isAlive()) { if (post != null) stand(); else getNavigation().stop(); return; }
        if (gift != null && gift.holding()) return;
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
            boolean round = flanks(target);
            if (round) return;
            if (tickCount % 10 == 0 || !sight) shutOut = sight && !walksTo(target);
            if (d > 4 && d < 20 && foldRests == 0 && !wet() && (shutOut || random.nextInt(goesIn > 0 ? 2 : 8) == 0) && foldBeside(target)) return;
            // It stays where it sees them until it can fold in: any nearer, the top of the doorway hides them, and it would only stand at the door.
            if (shutOut && d > 4 && d < 20 && foldRests > 0 && !wet()) { getNavigation().stop(); face(target); return; }
        }
        getNavigation().moveTo(target, 1.1);
        getLookControl().setLookAt(target, 40, 40);
    }

    /** Whether there is a way to {@code target} on foot for a body this tall. */
    private boolean walksTo(LivingEntity target) {
        var way = getNavigation().createPath(target, 1);
        return way != null && way.canReach();
    }

    /** What one that never fights does: walks where it is sent, or stays and looks. */
    private void only(Act act) {
        if (walks != null) {
            if (flat(walks.subtract(position())) < .45) { walks = null; getNavigation().stop(); }
            else if (tickCount % 10 == 0 || getNavigation().isDone()) getNavigation().moveTo(walks.x, walks.y, walks.z, walkSpeed);
            return;
        }
        getNavigation().stop();
        if (looksAt == null || !looksAt.isAlive() || act == Act.PART || act == Act.CRADLE) return;
        // Sitting, only its head turns.
        if (act == Act.SIT) getLookControl().setLookAt(looksAt, 20, 30); else face(looksAt);
    }

    /**
     * With one of them that has a power on the same foe, a Strider doesn't walk up the middle: it goes round to a side of its
     * own, out of the way of what is thrown, and comes in as that one casts, or when it has stood there long enough. True while
     * it is going round or waiting.
     */
    private boolean flanks(LivingEntity target) {
        if (goesIn > 0) { goesIn--; return false; }
        if (tickCount % 10 == 0 || flank == null) flank = flank(target);
        if (flank == null) { waited = 0; return false; }
        GiftedMob holds = GiftedMobs.of(lead);
        if (holds == null || holds.casting() && position().distanceToSqr(flank) < 9 || waited > FLANK_WAITS) {
            waited = 0;
            goesIn = 40;
            return false;
        }
        if (position().distanceToSqr(flank) > 2.2) getNavigation().moveTo(flank.x, flank.y, flank.z, 1.25);
        else { getNavigation().stop(); face(target); waited++; }
        return true;
    }
    /** Its place at {@code target}'s side, across from the next one's, seen from the one that has the power; null without one. */
    private Vec3 flank(LivingEntity target) {
        lead = null;
        List<EndbornEntity> with = new java.util.ArrayList<>();
        for (EndbornEntity e : level().getEntitiesOfClass(EndbornEntity.class, target.getBoundingBox().inflate(24), e -> e.isAlive() && e.getTarget() == target && e.kind() == Kind.STRIDER)) {
            GiftedMob g = GiftedMobs.of(e);
            if (g == null) with.add(e);
            else if (e != this && !g.staggered() && !com.jayptucker.heroesevolved.dampener.Dampening.dampened(e)) lead = e;
        }
        if (lead == null || !with.contains(this)) return null;
        with.sort(java.util.Comparator.comparingInt(Entity::getId));
        int i = with.indexOf(this);
        Vec3 line = lead.position().subtract(target.position());
        double a = Math.atan2(line.z, line.x) + (i % 2 == 0 ? 1 : -1) * Math.toRadians(100 + 35 * (i / 2 % 3));
        for (double d = FLANK; d >= 3; d -= 1.5) {
            Vec3 at = stand(target.position().add(Math.cos(a) * d, 0, Math.sin(a) * d));
            if (at != null) return at;
        }
        return null;
    }
    /** How far to a foe's side it waits, and for how long at the most. */
    private static final double FLANK = 6;
    private static final int FLANK_WAITS = 50;

    /** To its place, on foot or folding to it if it can see it, and there it stands and looks. */
    private void stand() {
        double far = position().distanceTo(post);
        if (far > 7 && foldRests == 0 && !wet() && sees(post)) { Vec3 to = stand(post); if (to != null) { fold(to, FOLD_AT); return; } }
        if (far > 1.6) { getNavigation().moveTo(post.x, post.y, post.z, 1); return; }
        getNavigation().stop();
        if (looksAt != null && looksAt.isAlive()) face(looksAt);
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
        // Nothing to see at its sides (it is looking in through a doorway): in front of it, then.
        if (to == null || !sees(to)) to = stand(target.position().add(position().subtract(target.position()).multiply(1, 0, 1).normalize().scale(1.9)));
        if (to == null || !sees(to)) return false;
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
    /** Whether it can see all the way to where it would stand at {@code to}: it can't step through what it can't see through. */
    protected boolean sees(Vec3 to) {
        return level().clip(new net.minecraft.world.level.ClipContext(getEyePosition(), to.add(0, 1.2, 0), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                net.minecraft.world.level.ClipContext.Fluid.NONE, this)).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
    }
    /** {@code at}, dropped onto the floor under it, if this body has room there and may be there; or null. */
    protected Vec3 stand(Vec3 at) {
        for (int dy = 1; dy >= -3; dy--) {
            BlockPos under = BlockPos.containing(at.x, at.y + dy - 1, at.z);
            double top = com.jayptucker.heroesevolved.nights.NightGround.top((ServerLevel) level(), under);
            if (top < 0) continue;
            Vec3 to = new Vec3(at.x, under.getY() + top, at.z);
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
        return e instanceof LivingEntity l && l.isAlive() && !(e instanceof EndbornEntity) && !(e instanceof CoilEntity) && !(e instanceof MirrorEntity) && !(e instanceof com.jayptucker.heroesevolved.reborn.SeamEntity)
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
        if (leaving) return false;
        // (By somebody, that is: a guard's stray shot or a golem's fist doesn't move it.)
        if (harmless()) { if (source.getEntity() instanceof Player) away(); return false; }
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
            if (to == null || !sees(to)) continue;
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
            // The blow first: a pyrokinetic's own sets light to what it hits, and would steam the water straight off again.
            hurt(damageSources().playerAttack(player), 4);
            HydroService.soak(this, 200);
            playSound(SoundEvents.GENERIC_SPLASH, 1, 1);
            player.setItemInHand(hand, ItemUtils.createFilledResult(held, player, new ItemStack(Items.BUCKET)));
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    // ------------------------------------------------------------------

    /** A world without monsters keeps Tomas, who doesn't fight, and the Navigator: with her gone and never beaten, the ship couldn't be won. */
    @Override protected boolean shouldDespawnInPeaceful() { return kind() != Kind.TOMAS && kind() != Kind.NAVIGATOR && !scenes; }
    @Override public boolean removeWhenFarAway(double distance) { return dungeon.isEmpty() && super.removeWhenFarAway(distance); }
    @Override protected boolean isSunBurnTick() { return false; }
    @Override public int getMaxFallDistance() { return 12; }
    @Override public boolean causeFallDamage(float distance, float factor, DamageSource source) { return false; }
    @Override protected SoundEvent getAmbientSound() { return act() == Act.LURK || harmless() ? null : SoundEvents.ENDERMAN_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.ENDERMAN_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.ENDERMAN_DEATH; }
    @Override public float getVoicePitch() { return kind() == Kind.HAULER ? .5F : .75F; }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putByte("Kind", entityData.get(KIND));
        tag.putString("Dungeon", dungeon);
        tag.putBoolean("Lurking", act() == Act.LURK);
        tag.putBoolean("Night", night);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(KIND, tag.getByte("Kind"));
        dungeon = tag.getString("Dungeon");
        night = tag.getBoolean("Night");
        if (tag.getBoolean("Lurking")) act(Act.LURK);
        refreshDimensions();
    }
}
