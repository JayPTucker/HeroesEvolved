package com.jayptucker.heroesevolved.company;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.combat.FightingStyles;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

/**
 * The Company's eyes (December 2026, Trello #208): a small four-rotor drone in Company grey, with a red lamp on its nose
 * and a searchlight under it. An operation flies it ({@link #orbit}, {@link #sweep}, {@link #track}, {@link #recall}) and
 * asks it what it sees ({@link #sees}): an investigator's drone circles the spot he came about, a convoy's flies over the
 * road ahead, a raid's two sweep the ground round the house with their lights at night.
 *
 * <p>A few blows bring it down: anything counts fully, and a power that brings fliers out of the sky
 * ({@link BossLocks.Lock#OUT_OF_REACH}) counts more, or, aimed at it ({@link BossLocks.Lockable}), takes it out of the sky
 * at once. It has no mind for a telepath to find. It is never saved (an operation launches its own) and is drawn by
 * {@code client/effects/setpiece/CompanyArt}, never by a renderer; {@link CompanyGeometry} holds the numbers both read.</p>
 */
public class CompanyDrone extends FlyingMob implements BossLocks.Lockable {
    public enum Mode { HOLD, ORBIT, SWEEP, TRACK, RECALL }

    private static final EntityDataAccessor<Boolean> LIGHT = SynchedEntityData.defineId(CompanyDrone.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> SPOTTED = SynchedEntityData.defineId(CompanyDrone.class, EntityDataSerializers.BOOLEAN);
    /**
     * Where its searchlight's pool lies on the ground (drawn by every client, and what it sees by at night): a block
     * anchor and a small offset from it, because a float far out in the world rounds to whole blocks.
     */
    private static final EntityDataAccessor<BlockPos> BEAM_BASE = SynchedEntityData.defineId(CompanyDrone.class, EntityDataSerializers.BLOCK_POS);
    private static final EntityDataAccessor<Vector3f> BEAM = SynchedEntityData.defineId(CompanyDrone.class, EntityDataSerializers.VECTOR3);

    /** The drones this client has in its level, for the art (a client registers each as it ticks). */
    private static final Set<CompanyDrone> CLIENT = Collections.newSetFromMap(new WeakHashMap<>());

    private Mode mode = Mode.HOLD;
    private Vec3 center;
    private double radius = CompanyGeometry.ORBIT, height = CompanyGeometry.HEIGHT;
    private float phase;
    private LivingEntity tracked;
    private Vec3 beamGoal;
    private int recalled, lost;

    public CompanyDrone(EntityType<? extends CompanyDrone> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setPersistenceRequired();
        xpReward = 0;
        phase = level.random.nextFloat() * Mth.TWO_PI;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, CompanyGeometry.HEALTH).add(Attributes.FLYING_SPEED, .4)
                .add(Attributes.MOVEMENT_SPEED, .3).add(Attributes.FOLLOW_RANGE, CompanyGeometry.SIGHT);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(LIGHT, false);
        b.define(SPOTTED, false);
        b.define(BEAM_BASE, BlockPos.ZERO);
        b.define(BEAM, new Vector3f());
    }

    /** A drone at {@code at} for an operation, not yet in the world. */
    static CompanyDrone create(EntityType<? extends CompanyDrone> type, ServerLevel level, Vec3 at) {
        CompanyDrone d = type.create(level);
        if (d == null) return null;
        d.moveTo(at.x, at.y, at.z, level.random.nextFloat() * 360, 0);
        d.center = at;
        d.beamTo(at);
        return d;
    }

    // ------------------------------------------------------------------
    // What an operation tells it to do
    // ------------------------------------------------------------------

    /** Circles {@code center} at {@code radius}, {@code height} over it (its light off). */
    public void orbit(Vec3 center, double radius, double height) {
        this.mode = Mode.ORBIT;
        this.center = center;
        this.radius = radius;
        this.height = height;
        this.tracked = null;
        spot(false);
    }

    /** Sweeps the ground round {@code center} with its searchlight: a slow loop that never runs the same way twice. */
    public void sweep(Vec3 center, double radius, double height) {
        orbit(center, radius, height);
        this.mode = Mode.SWEEP;
        light(true);
    }

    /** Moves the middle of its circle or sweep (a convoy's, as it walks). */
    public void follow(Vec3 center) { this.center = center; }

    /** Keeps its light (or its eye) on {@code target}: hovers over and behind them. */
    public void track(LivingEntity target) {
        if (target == null) return;
        this.mode = Mode.TRACK;
        this.tracked = target;
        this.lost = 0;
        spot(true);
    }

    /** Back to its sweep (it lost whoever it was on). */
    public void resume() {
        if (mode != Mode.TRACK) return;
        tracked = null;
        mode = lit() ? Mode.SWEEP : Mode.ORBIT;
        spot(false);
    }

    /** Flies off and is gone: its operation is over. */
    public void recall() {
        if (mode == Mode.RECALL) return;
        mode = Mode.RECALL;
        tracked = null;
        recalled = 0;
        light(false);
        spot(false);
    }

    public Mode mode() { return mode; }
    public LivingEntity tracked() { return tracked; }
    public boolean lit() { return entityData.get(LIGHT); }
    public boolean spotted() { return entityData.get(SPOTTED); }
    public void light(boolean on) { entityData.set(LIGHT, on); }
    void spot(boolean on) { entityData.set(SPOTTED, on); }
    public Vec3 beam() {
        BlockPos base = entityData.get(BEAM_BASE);
        Vector3f b = entityData.get(BEAM);
        // In double: an int plus a float is a float, which past 8,388,608 blocks out holds only whole numbers.
        return new Vec3(base.getX() + (double) b.x(), base.getY() + (double) b.y(), base.getZ() + (double) b.z());
    }

    private void beamTo(Vec3 at) {
        BlockPos base = entityData.get(BEAM_BASE);
        if (base.distToCenterSqr(at) > 64 * 64) entityData.set(BEAM_BASE, base = BlockPos.containing(at));
        entityData.set(BEAM, new Vector3f((float) (at.x - base.getX()), (float) (at.y - base.getY()), (float) (at.z - base.getZ())));
    }

    /** Ticks it has been unable to see whoever it tracks; an operation lets them go after a while. */
    public int lost() { return lost; }

    /** Moves its searchlight's pool onto {@code at} at once (tests, previews). */
    public void aimAt(Vec3 at) {
        beamGoal = at;
        beamTo(at);
    }

    // ------------------------------------------------------------------
    // What it sees
    // ------------------------------------------------------------------

    /**
     * Whether it sees {@code e}: within {@link CompanyGeometry#SIGHT}, not hidden (Invisibility's cloak, invisible), in a
     * clear line from its lens; and, with its searchlight on, in the light's pool, or right under it. A roof hides you.
     */
    public boolean sees(LivingEntity e) {
        if (!isAlive() || e == null || !e.isAlive() || e.isSpectator() || e.level() != level()) return false;
        if (e instanceof Player p && (p.isCreative() || e instanceof ServerPlayer sp && CompanyAttention.hidden(sp))) return false;
        if (e.isInvisible()) return false;
        double d2 = distanceToSqr(e);
        if (d2 > CompanyGeometry.SIGHT * CompanyGeometry.SIGHT) return false;
        if (lit() && d2 > CompanyGeometry.UNDER * CompanyGeometry.UNDER && !CompanyGeometry.inPool(beam(), e.position())) return false;
        return hasLineOfSight(e);
    }

    // ------------------------------------------------------------------
    // Flying
    // ------------------------------------------------------------------

    @Override public void tick() {
        super.tick();
        if (level().isClientSide) CLIENT.add(this);
    }

    @Override public void aiStep() {
        // A drone with no AI (a test's, a scene's) stays where it is put.
        if (!level().isClientSide && isAlive() && !isNoAi()) steer();
        super.aiStep();
    }

    private void steer() {
        if (center == null) center = position();
        Vec3 goal;
        switch (mode) {
            case ORBIT -> {
                phase += (float) (CompanyGeometry.SPEED * .6 / Math.max(3, radius));
                goal = center.add(Math.cos(phase) * radius, height, Math.sin(phase) * radius);
                beamGoal = ground(center.x + Math.cos(phase) * radius * .4, center.z + Math.sin(phase) * radius * .4);
            }
            case SWEEP -> {
                phase += CompanyGeometry.SWEEP_RATE;
                goal = center.add(radius * .7 * Math.sin(phase), height, radius * .7 * Math.sin(phase * 1.6 + .8));
                beamGoal = CompanyGeometry.sweep(center, radius, phase, this::ground);
            }
            case TRACK -> {
                if (tracked == null || !tracked.isAlive() || tracked.level() != level()) { resume(); return; }
                Vec3 away = position().subtract(tracked.position()).multiply(1, 0, 1);
                away = away.lengthSqr() < 1e-3 ? new Vec3(1, 0, 0) : away.normalize();
                goal = tracked.position().add(away.scale(CompanyGeometry.TRACK_BACK)).add(0, CompanyGeometry.TRACK_UP, 0);
                beamGoal = tracked.position();
                lost = sees(tracked) ? 0 : lost + 1;
            }
            case RECALL -> {
                Vec3 away = position().subtract(center).multiply(1, 0, 1);
                away = away.lengthSqr() < 1e-3 ? new Vec3(1, 0, 0) : away.normalize();
                goal = position().add(away.scale(6)).add(0, 2.5, 0);
                if (++recalled > CompanyGeometry.RECALL_TICKS) { discard(); return; }
            }
            default -> {
                goal = center.add(0, height, 0);
                if (beamGoal == null) beamGoal = ground(center.x, center.z);
            }
        }
        // Never closer to the ground than it must be to clear roofs and trees.
        if (mode != Mode.RECALL) goal = new Vec3(goal.x, Math.max(goal.y, ground(goal.x, goal.z).y + CompanyGeometry.CLEARANCE), goal.z);
        Vec3 to = goal.subtract(position());
        double d = to.length();
        Vec3 want = d < 1e-3 ? Vec3.ZERO : to.scale(Math.min(CompanyGeometry.SPEED, d * .25) / d);
        setDeltaMovement(getDeltaMovement().scale(.6).add(want.scale(.4)));
        if (want.horizontalDistanceSqr() > 1e-4) {
            float yaw = (float) Math.toDegrees(Math.atan2(want.z, want.x)) - 90;
            setYRot(Mth.approachDegrees(getYRot(), yaw, 8));
            yBodyRot = getYRot();
            yHeadRot = getYRot();
        }
        // The light's pool glides to where it is aimed.
        if (beamGoal != null) {
            Vec3 b = beam();
            beamTo(b.distanceToSqr(beamGoal) > 400 ? beamGoal : b.lerp(beamGoal, CompanyGeometry.BEAM_EASE));
        }
    }

    /** The top of the ground at {@code (x, z)}, or a little under the drone where that isn't loaded. */
    Vec3 ground(double x, double z) {
        BlockPos column = BlockPos.containing(x, getY(), z);
        if (!level().hasChunkAt(column)) return new Vec3(x, getY() - CompanyGeometry.HEIGHT, z);
        return new Vec3(x, level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ()), z);
    }

    // ------------------------------------------------------------------
    // Being struck
    // ------------------------------------------------------------------

    /** Every blow counts fully; a power that brings fliers down counts more ({@link BossLocks#hitFactor}). */
    public static float factor(DamageSource source) {
        if (!(source.getEntity() instanceof ServerPlayer)) return 1;
        return Math.max(1, BossLocks.hitFactor(source, BossLocks.Lock.OUT_OF_REACH));
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || isInvulnerableTo(source)) return false;
        boolean hit = super.hurt(source, amount * factor(source));
        if (hit && isAlive() && level() instanceof ServerLevel s) {
            Vec3 c = getBoundingBox().getCenter();
            s.sendParticles(net.minecraft.core.particles.ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 6, .2, .1, .2, .2);
        }
        return hit;
    }

    @Override public boolean isInvulnerableTo(DamageSource source) {
        return source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING) || source.is(DamageTypes.IN_WALL)
                || source.is(DamageTypes.CRAMMING) || source.is(DamageTypes.STARVE) || super.isInvulnerableTo(source);
    }

    /** Shot down: its rotors stop and it falls, trailing smoke (drawn), and breaks where it lands. */
    @Override public void die(DamageSource source) {
        super.die(source);
        light(false);
        spot(false);
        playSound(SoundEvents.ITEM_BREAK, 1, .6F);
        CompanyOps.droneDown(this, source);
    }

    /** The blow that brought it down, kept until the wreck lands and its parts are thrown out there. */
    private DamageSource downedBy;

    /**
     * Shot down, it falls: a flying mob has no gravity of its own, so the server moves the wreck here (with or without AI;
     * clients follow the server's position).
     */
    @Override public void travel(Vec3 input) {
        if (!isDeadOrDying()) { super.travel(input); return; }
        if (level().isClientSide) return;
        Vec3 v = getDeltaMovement();
        setDeltaMovement(v.x * .96, v.y - CompanyGeometry.WRECK_FALL, v.z * .96);
        move(net.minecraft.world.entity.MoverType.SELF, getDeltaMovement());
    }

    /**
     * Tumbling until it hits the ground (or water, or {@link CompanyGeometry#WRECK_TICKS} at most): then it breaks up with
     * a puff and a crack, and its parts land where it did, not in the air where it was hit.
     */
    @Override protected void tickDeath() {
        deathTime++;
        if (level().isClientSide || isRemoved() || deathTime < 3) return;
        if (!onGround() && !isInWater() && deathTime < CompanyGeometry.WRECK_TICKS) return;
        if (level() instanceof ServerLevel s) {
            Vec3 c = position();
            s.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, c.x, c.y + .2, c.z, 8, .3, .1, .3, .02);
            s.sendParticles(net.minecraft.core.particles.ParticleTypes.LAVA, c.x, c.y + .2, c.z, 3, .2, .1, .2, 0);
            s.playSound(null, c.x, c.y, c.z, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, .5F, 1.6F);
            if (downedBy != null) super.dropAllDeathLoot(s, downedBy);
        }
        level().broadcastEntityEvent(this, (byte) 60);
        remove(RemovalReason.KILLED);
    }

    @Override protected void dropAllDeathLoot(ServerLevel level, DamageSource source) { downedBy = source; }

    @Override protected void dropCustomDeathLoot(ServerLevel level, DamageSource source, boolean recentlyHit) {
        super.dropCustomDeathLoot(level, source, recentlyHit);
        spawnAtLocation(new net.minecraft.world.item.ItemStack(Items.IRON_NUGGET, 2 + random.nextInt(3)));
        spawnAtLocation(new net.minecraft.world.item.ItemStack(Items.REDSTONE, 1 + random.nextInt(2)));
        if (random.nextFloat() < .35F) spawnAtLocation(new net.minecraft.world.item.ItemStack(Items.COPPER_INGOT));
    }

    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.CHAIN_HIT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.CHAIN_BREAK; }
    @Override protected SoundEvent getAmbientSound() { return null; }
    @Override public boolean isPushable() { return false; }
    @Override protected void doPush(net.minecraft.world.entity.Entity e) {}
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public boolean canBeLeashed() { return false; }
    @Override public AABB getBoundingBoxForCulling() {
        // Its searchlight reaches the ground far below it.
        return getBoundingBox().minmax(new AABB(beam(), beam()).inflate(CompanyGeometry.POOL));
    }

    // ------------------------------------------------------------------
    // An aimed power use (BossLocks.used)
    // ------------------------------------------------------------------

    /** Out of reach in the air. A telepath's aim finds no mind in it. */
    @Override public BossLocks.Lock lock() { return isAlive() && mode != Mode.RECALL ? BossLocks.Lock.OUT_OF_REACH : null; }
    @Override public Vec3 aimPoint() { return getBoundingBox().getCenter(); }
    @Override public void answered(ServerPlayer player, BossLocks.Key key) {
        if (key == null || !isAlive()) return;
        if (key.role() == BossLocks.Role.BRING_DOWN && FightingStyles.hasPower(player, ModAbilities.TELEPATHY_ID)
                && !FightingStyles.hasPower(player, ModAbilities.MIMICRY_ID)) return;
        float took = getMaxHealth() * (key.strong() ? 1 : CompanyGeometry.AIMED_GOOD);
        // Its own kind of blow, not a punch: a power's passive that counts punches must not count this.
        super.hurt(damageSources().indirectMagic(player, player), took);
    }

    /** The drones this client has (the art's list; empty on a server). */
    public static Set<CompanyDrone> client() {
        CLIENT.removeIf(net.minecraft.world.entity.Entity::isRemoved);
        return CLIENT;
    }
}
