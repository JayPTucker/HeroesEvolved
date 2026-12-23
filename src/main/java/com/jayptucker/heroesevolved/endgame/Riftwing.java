package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * A Riftwing (December 2026): the Living Seal's brood, retched out of its throat by Brood Spew ({@link SealBrood}). It
 * never touches anyone. It circles high over one fighter and takes its turn diving at them, in five beats: it tips into
 * a dive as a ring fixes on the ground ({@link SealGeometry#spitWindup}), its throat glows, the glob leaves its jaw
 * {@link SealGeometry#GLOB_FLIGHT} ticks before the ring fills and lands as it does, it stalls low with its wings flared
 * (the window), and it climbs back. One that lives {@link SealGeometry#HOME_AFTER} ticks flies home into the Dragon's jaw
 * and mends it. The server steers it along exact paths, so the glob lands as its ring fills; the client, knowing only its
 * state, draws a small Dragon (entity/client/RiftwingRenderer) and the light it carries (client/effects/setpiece/RiftwingArt).
 */
public final class Riftwing extends FlyingMob implements Enemy {
    public enum State { LAUNCH, CIRCLE, DIVE, STALL, CLIMB, HOME }
    private static final EntityDataAccessor<Byte> STATE = SynchedEntityData.defineId(Riftwing.class, EntityDataSerializers.BYTE);
    private static final Set<Riftwing> CLIENT = Collections.newSetFromMap(new WeakHashMap<>());
    /** How long a dying one takes to come apart. */
    public static final int DEATH_TICKS = 6;

    // The server's path (a launch or a dive: a cubic curve followed tick by tick), its fighter and its clocks.
    private Vec3 a, b, c, d;
    private int pathAge, pathLen;
    private ServerPlayer fighter;
    /** The spot its current dive fixed when the dive began. */
    Vec3 spot;
    int age, stateAge, nextDive, index;
    private float orbit;
    private boolean spat;
    // The client's clock for its pose: when its state last changed.
    private int stateSince;

    public Riftwing(EntityType<? extends Riftwing> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setPersistenceRequired();
        xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, SealGeometry.WING_HEALTH).add(Attributes.FLYING_SPEED, .6)
                .add(Attributes.FOLLOW_RANGE, 64);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(STATE, (byte) 0);
    }
    public State state() { return State.values()[Math.clamp(entityData.get(STATE), 0, State.values().length - 1)]; }
    private void set(State state) { entityData.set(STATE, (byte) state.ordinal()); stateAge = 0; pathAge = 0; }
    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (STATE.equals(key)) stateSince = tickCount;
    }
    /** Ticks in its present state, as this client saw it change. */
    public float stateTicks(float partial) { return tickCount - stateSince + partial; }
    public static Set<Riftwing> client() { CLIENT.removeIf(Entity::isRemoved); return CLIENT; }

    // ------------------------------------------------------------------ what the brood tells it

    /** Leaves the Dragon's jaw along an arc to {@code to}, over its fighter; its first dive waits its turn. */
    void launch(Vec3 mouth, Vec3 to, int index, ServerPlayer fighter) {
        this.index = index;
        this.fighter = fighter;
        orbit = (float) Math.atan2(to.z - (fighter == null ? to.z : fighter.getZ()), to.x - (fighter == null ? to.x : fighter.getX()));
        moveTo(mouth.x, mouth.y, mouth.z, 0, 0);
        Vec3 out = to.subtract(mouth);
        path(mouth, mouth.add(out.scale(.25)).add(0, 6, 0), to.subtract(out.scale(.2)).add(0, 3, 0), to, SealGeometry.launchTicks(out.length()));
        set(State.LAUNCH);
        nextDive = pathLen + SealGeometry.FIRST_DIVE + Math.min(index, SealGeometry.STAGGER_MAX) * SealGeometry.DIVE_STAGGER;
    }
    private void path(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int len) { this.a = a; this.b = b; this.c = c; this.d = d; pathLen = Math.max(1, len); pathAge = 0; }
    private Vec3 along(double t) { double u = 1 - t; return a.scale(u * u * u).add(b.scale(3 * u * u * t)).add(c.scale(3 * u * t * t)).add(d.scale(t * t * t)); }
    public ServerPlayer fighter() { return fighter; }

    // ------------------------------------------------------------------ flying

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) CLIENT.add(this);
    }

    @Override public void aiStep() {
        if (!level().isClientSide && isAlive() && !isNoAi()) steer();
        super.aiStep();
    }

    /** It moves exactly as {@link #steer} set it, with no drag of its own; a dying one drops. */
    @Override public void travel(Vec3 input) {
        if (level().isClientSide) { super.travel(input); return; }
        if (isDeadOrDying()) setDeltaMovement(getDeltaMovement().multiply(.9, 1, .9).add(0, -.06, 0));
        move(MoverType.SELF, getDeltaMovement());
    }

    private void steer() {
        var battle = EndBattle.current();
        if (battle == null || battle.level != level() || battle.stage != EndBattle.DRAGON || battle.seal == null || battle.dragon == null || !battle.dragon.isAlive()) { crumble(); return; }
        SealFight seal = battle.seal;
        // Not one of this brood's (a copy brought back from a save with no path to fly): it goes, before its path is read.
        if (!seal.brood.wings.contains(this)) { discard(); return; }
        int phase = seal.phase();
        age++; stateAge++;
        if (age >= SealGeometry.HOME_AFTER && state() != State.HOME && state() != State.DIVE && state() != State.STALL && state() != State.LAUNCH) {
            // Its time is up: home to mend the Dragon, or, with nothing left to feed it, to pieces.
            if (!seal.mends()) { crumble(); return; }
            set(State.HOME);
        }
        if (fighter == null || !fighter.isAlive() || !seal.fighters().contains(fighter)) fighter = seal.brood.fighterFor(this);
        switch (state()) {
            case LAUNCH -> {
                follow(true);
                if (pathAge >= pathLen) set(State.CIRCLE);
            }
            case CIRCLE -> {
                orbit += SealGeometry.WING_TURN;
                steerTo(orbitPoint(seal), SealGeometry.WING_SPEED);
                if (fighter != null && age >= nextDive && seal.casting != SealGeometry.Move.UNMAKING && seal.playing != SealGeometry.Move.UNMAKING && seal.brood.mayDive(this)) dive(seal, phase);
            }
            case DIVE -> {
                follow(false);
                if (!spat && pathAge >= pathLen - SealGeometry.GLOB_FLIGHT) spit(battle, phase);
                if (pathAge >= pathLen) { set(State.STALL); setDeltaMovement(Vec3.ZERO); }
            }
            case STALL -> {
                setDeltaMovement(0, Math.sin(stateAge * .6) * .03, 0);
                if (stateAge >= SealGeometry.STALL_TICKS) set(State.CLIMB);
            }
            case CLIMB -> {
                orbit += SealGeometry.CLIMB_TURN;
                steerTo(orbitPoint(seal), SealGeometry.WING_SPEED);
                if (stateAge >= SealGeometry.CLIMB_TICKS) { set(State.CIRCLE); nextDive = age + SealGeometry.diveCooldown(phase) + Math.floorMod(index * 7, 20); }
            }
            case HOME -> {
                if (!seal.mends()) { crumble(); return; }
                Vec3 head = battle.dragon.head.getBoundingBox().getCenter();
                steerTo(head, SealGeometry.HOME_SPEED);
                if (stateAge % 5 == 1) SetPiecePayload.sendSeeded((ServerLevel) level(), Piece.END_BROOD, position(), head, 1, this, 0, SealBrood.seed(SealBrood.HOME, 8));
                if (head.distanceTo(position()) < SealGeometry.HOME_REACH) seal.brood.home(this);
            }
        }
        face();
    }
    /** Where it circles: round its fighter (or the Dragon), well over the ground or the fighter, whichever is higher. */
    private Vec3 orbitPoint(SealFight seal) {
        Vec3 centre = fighter != null ? fighter.position() : seal.dragon().position();
        double over = Math.max(seal.ground(centre.x, centre.z) + SealGeometry.WING_HEIGHT, centre.y + 6);
        return new Vec3(centre.x + Math.cos(orbit) * SealGeometry.WING_ORBIT, over, centre.z + Math.sin(orbit) * SealGeometry.WING_ORBIT);
    }
    private void follow(boolean ease) {
        pathAge = Math.min(pathLen, pathAge + 1);
        double t = pathAge / (double) pathLen;
        t = ease ? t * t * (3 - 2 * t) : t * (1.5 - t * .5);
        Vec3 to = along(Math.min(1, t));
        setDeltaMovement(to.subtract(position()));
    }
    /**
     * Turns its velocity toward {@code goal}, no faster than {@code most} a tick, no harder than its acceleration, and no
     * faster than it can still brake for: it once overshot its place on the circle and darted back at full speed.
     */
    private void steerTo(Vec3 goal, double most) {
        Vec3 want = goal.subtract(position());
        double away = want.length(), speed = Math.min(most, Math.min(away, Math.sqrt(2 * SealGeometry.WING_ACCEL * away)));
        if (away > 1e-6) want = want.scale(speed / away);
        Vec3 v = getDeltaMovement(), change = want.subtract(v);
        if (change.length() > SealGeometry.WING_ACCEL) change = change.normalize().scale(SealGeometry.WING_ACCEL);
        setDeltaMovement(v.add(change));
    }
    private void face() {
        Vec3 v = state() == State.STALL && spot != null ? spot.subtract(position()).multiply(1, 0, 1) : getDeltaMovement();
        if (v.horizontalDistanceSqr() < 1e-4) return;
        float yaw = (float) (Mth.atan2(v.z, v.x) * Mth.RAD_TO_DEG) - 90;
        setYRot(yaw); yBodyRot = yaw; yHeadRot = yaw;
        if (state() != State.STALL) setXRot((float) Mth.clamp(-Mth.atan2(v.y, Math.sqrt(v.horizontalDistanceSqr())) * Mth.RAD_TO_DEG, -70, 70));
        else setXRot(0);
    }

    // ------------------------------------------------------------------ its one move: the spit

    /** Fixes the spot under its fighter, marks it, and tips into the dive that ends stalled over it. */
    private void dive(SealFight seal, int phase) {
        spot = seal.under(fighter);
        Vec3 flat = spot.subtract(position()).multiply(1, 0, 1);
        Vec3 dir = flat.lengthSqr() < .01 ? Vec3.directionFromRotation(0, getYRot()) : flat.normalize();
        Vec3 stall = spot.add(0, SealGeometry.STALL_HEIGHT, 0).subtract(dir.scale(1.5));
        int windup = SealGeometry.spitWindup(phase);
        Vec3 from = position();
        path(from, from.add(getDeltaMovement().scale(4)).add(0, 2, 0), stall.subtract(dir.scale(7)).add(0, 3, 0), stall, windup);
        set(State.DIVE);
        spat = false;
        SetPiecePayload.sendSeeded((ServerLevel) level(), Piece.END_BROOD, spot, from, SealGeometry.GLOB_RADIUS, this, 0, SealBrood.seed(SealBrood.MARK, windup));
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.PHANTOM_SWOOP, SoundSource.HOSTILE, 2.5F, .6F);
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.ENDER_DRAGON_AMBIENT, SoundSource.HOSTILE, 1.2F, 1.9F);
    }
    /** The glob leaves its jaw on a straight line, landing on the spot as the ring fills. */
    private void spit(EndBattle.Encounter battle, int phase) {
        spat = true;
        if (spot == null || !(level() instanceof ServerLevel level)) return;
        EndBolt glob = com.jayptucker.heroesevolved.registry.ModEntities.RIFT_GLOB.get().create(level);
        if (glob == null) return;
        Vec3 mouth = position().add(Vec3.directionFromRotation(getXRot(), getYRot()).scale(.9)).add(0, .3, 0);
        glob.setOwner(this);
        glob.setPos(mouth);
        glob.setDeltaMovement(spot.add(0, .1, 0).subtract(mouth).scale(1D / SealGeometry.GLOB_FLIGHT));
        glob.accelerationPower = 0;
        glob.shard(SealGeometry.globDamage(phase));
        level.addFreshEntity(glob);
        battle.bolts.add(glob);
        level.playSound(null, mouth.x, mouth.y, mouth.z, SoundEvents.LLAMA_SPIT, SoundSource.HOSTILE, 2.5F, .55F);
        level.playSound(null, mouth.x, mouth.y, mouth.z, SoundEvents.ENDER_DRAGON_SHOOT, SoundSource.HOSTILE, 1F, 1.7F);
    }

    // ------------------------------------------------------------------ an end

    /** Its maker is gone: it falls apart into violet sparks, with no death. */
    void crumble() {
        if (level() instanceof ServerLevel level)
            SetPiecePayload.sendSeeded(level, Piece.END_BROOD, position(), position(), 1, null, 0, SealBrood.seed(SealBrood.BURST, 0));
        discard();
    }
    @Override public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel level)
            SetPiecePayload.sendSeeded(level, Piece.END_BROOD, position(), position(), 1, null, 0, SealBrood.seed(SealBrood.BURST, 0));
    }
    @Override protected void tickDeath() {
        if (++deathTime >= DEATH_TICKS && !level().isClientSide && !isRemoved()) remove(RemovalReason.KILLED);
    }
    @Override protected boolean shouldDropLoot() { return false; }
    @Override public boolean isPushable() { return false; }
    @Override protected void doPush(Entity entity) {}
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.PHANTOM_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.PHANTOM_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.PHANTOM_DEATH; }
    @Override public float getVoicePitch() { return 1.35F + random.nextFloat() * .15F; }
    @Override public int getAmbientSoundInterval() { return 160; }
}
