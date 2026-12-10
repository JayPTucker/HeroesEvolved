package com.jayptucker.heroesevolved.meteor;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.combat.BossLocks;
import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.weapons.PowerWeapons;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A meteor's body in the sky: what blows, beams, bolts and explosions strike (December 2026, the user: meteors are things
 * in the sky that take damage, so a fire user spends their Ultimate on one). It has no will of its own: {@link Meteors}
 * places it on its {@link Meteor}'s path every tick, keeps its health, and spawns it only over ground whose entities tick;
 * it is never saved, and one whose meteor is gone takes itself away.
 *
 * <p>A blow counts against it by what dealt it ({@link #factor}): a gifted player's power fully, or more with a key that
 * reaches what is out of reach ({@link BossLocks.Lock#OUT_OF_REACH}); an explosion fully, whoever set it off; a sword
 * swing a quarter; a bullet a tenth; an arrow almost nothing. An aimed power use ({@link BossLocks.Lockable}) takes a
 * share at once. It is drawn by the meteor's art ({@code MeteorArt}), never by a renderer.
 */
public final class MeteorEntity extends Mob implements BossLocks.Lockable {
    private static final EntityDataAccessor<Boolean> GREAT = SynchedEntityData.defineId(MeteorEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> MASS = SynchedEntityData.defineId(MeteorEntity.class, EntityDataSerializers.FLOAT);
    /** Vanilla caps a creature's health here; a meteor's own health is kept by its {@link Meteor}, this only shows it. */
    private static final float SHOWN_MOST = 1024;

    private Meteor meteor;

    public MeteorEntity(EntityType<? extends MeteorEntity> type, Level level) {
        super(type, level);
        setNoGravity(true);
        setNoAi(true);
        noPhysics = true;
        xpReward = 0;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, MeteorGeometry.HEALTH)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.MOVEMENT_SPEED, 0).add(Attributes.ARMOR, 0);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder b) {
        super.defineSynchedData(b);
        b.define(GREAT, false);
        b.define(MASS, 1F);
    }

    /** A body for {@code m}, at its place in the sky now; null if the type can't be made. */
    static MeteorEntity spawn(Meteor m) {
        MeteorEntity body = ModEntities.METEOR.get().create(m.level);
        if (body == null) return null;
        body.meteor = m;
        body.entityData.set(GREAT, m.great);
        body.mirror(m);
        body.refreshDimensions();
        body.place(m.sky());
        m.level.addFreshEntity(body);
        return body;
    }

    /** The meteor it is the body of (server only; null once that is gone). */
    public Meteor meteor() { return meteor; }
    public boolean great() { return entityData.get(GREAT); }
    /** How much of the rock is left (0 to 1), as its size and hitbox show. */
    public float mass() { return entityData.get(MASS); }

    /** Its middle at {@code center}. */
    void place(Vec3 center) {
        double half = getBbHeight() / 2;
        double x = center.x, y = center.y - half, z = center.z;
        if (position().distanceToSqr(x, y, z) > 1e-6) {
            xo = getX(); yo = getY(); zo = getZ();
            setPos(x, y, z);
        }
    }

    /** Its size and shown health follow what is left of the rock. */
    void mirror(Meteor m) {
        float shown = Math.min(SHOWN_MOST, m.maxHealth);
        var max = getAttribute(Attributes.MAX_HEALTH);
        if (max != null && Math.abs(max.getBaseValue() - shown) > 1e-3) max.setBaseValue(shown);
        setHealth(Math.max(0.01F, shown * m.mass()));
        float mass = m.mass();
        if (Math.abs(entityData.get(MASS) - mass) > 0.02F || mass <= 0) {
            Vec3 middle = getBoundingBox().getCenter();
            entityData.set(MASS, mass);
            refreshDimensions();
            if (tickCount > 0) place(middle);
        }
    }

    @Override protected EntityDimensions getDefaultDimensions(Pose pose) {
        float w = MeteorGeometry.body(great(), mass());
        return EntityDimensions.scalable(w, w).withEyeHeight(w / 2);
    }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (GREAT.equals(key) || MASS.equals(key)) refreshDimensions();
    }

    @Override public AABB getBoundingBoxForCulling() { return getBoundingBox().inflate(4); }

    @Override public void tick() {
        super.tick();
        setDeltaMovement(Vec3.ZERO);
        if (level().isClientSide) return;
        // An orphan (its meteor landed or broke, or the server restarted round it): gone.
        if (meteor == null || Meteors.get(meteor.id) != meteor || meteor.body != this) discard();
    }

    // ------------------------------------------------------------------
    // Being struck
    // ------------------------------------------------------------------

    /**
     * How much of a blow counts against a meteor: explosions fully, whoever set them off; arrows almost nothing; bullets
     * a tenth; a plain weapon or an ungifted player a quarter; a gifted player's power fully, or more with a key that
     * reaches what is out of reach ({@link BossLocks#hitFactor}). Nothing for anything that is no one's (a hazard, a
     * mob).
     */
    public static float factor(DamageSource source) {
        if (source.is(DamageTypeTags.IS_EXPLOSION)) return 1;
        Entity direct = source.getDirectEntity();
        if (direct instanceof AbstractArrow) return MeteorGeometry.ARROW;
        if (direct != null && PowerWeapons.isBullet(direct)) return MeteorGeometry.BULLET;
        if (!(source.getEntity() instanceof ServerPlayer player)) return 0;
        if (BossLocks.plain(source) || !BossLocks.gifted(player)) return MeteorGeometry.PLAIN;
        return BossLocks.hitFactor(source, BossLocks.Lock.OUT_OF_REACH);
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || !Float.isFinite(amount) || amount <= 0) return false;
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            // /kill and the void: the rock is gone at once, as if broken by no one.
            if (meteor != null) Meteors.struck(meteor, meteor.health + 1, null, getBoundingBox().getCenter(), true);
            else discard();
            return true;
        }
        if (meteor == null || isInvulnerableTo(source)) return false;
        float factor = factor(source);
        if (factor <= 0) return false;
        ServerPlayer by = source.getEntity() instanceof ServerPlayer p ? p : null;
        Vec3 at = source.getSourcePosition() == null ? getBoundingBox().getCenter() : source.getSourcePosition();
        // A gifted player's own power (not a plain weapon) is what rings it, heats it or shatters it hot.
        boolean power = by != null && !BossLocks.plain(source) && BossLocks.gifted(by);
        return Meteors.struck(meteor, amount * factor, by, at, false, power) > 0;
    }

    @Override public boolean isInvulnerableTo(DamageSource source) {
        return source.is(DamageTypeTags.IS_FALL) || source.is(DamageTypeTags.IS_DROWNING) || com.jayptucker.heroesevolved.pyro.PyroService.fiery(source)
                || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.CRAMMING) || source.is(DamageTypes.FLY_INTO_WALL)
                || source.is(DamageTypes.STARVE) || super.isInvulnerableTo(source);
    }

    // ------------------------------------------------------------------
    // An aimed power use (BossLocks.used)
    // ------------------------------------------------------------------

    /**
     * Out of reach while it falls. A telepath's aim finds no mind in it (December 2026, the user: support powers get
     * everyone out instead), so a telepath alone has no key here.
     */
    @Override public BossLocks.Lock lock() { return meteor == null ? null : BossLocks.Lock.OUT_OF_REACH; }
    @Override public Vec3 aimPoint() { return getBoundingBox().getCenter(); }
    /** A burning rock in the sky is seen and reached from much farther off than a creature (Trello #251). */
    @Override public double aimReach() { return MeteorGeometry.AIM_REACH; }
    @Override public void answered(ServerPlayer player, BossLocks.Key key) {
        if (meteor == null || key == null) return;
        if (key.role() == BossLocks.Role.BRING_DOWN && FightingStyles.hasPower(player, ModAbilities.TELEPATHY_ID)
                && !FightingStyles.hasPower(player, ModAbilities.MIMICRY_ID)) return;
        float took = MeteorGeometry.aimed(meteor.maxHealth, key.strong());
        if (com.jayptucker.heroesevolved.amplify.Amplification.surged(player)) took *= BossLocks.SURGED;
        Vec3 from = player.getEyePosition().add(player.getLookAngle().scale(.6)).add(0, -.25, 0);
        Meteors.struck(meteor, took, player, from, false, true);
    }

    // ------------------------------------------------------------------
    // Nothing moves it but its path
    // ------------------------------------------------------------------

    @Override public boolean isPushable() { return false; }
    @Override protected void pushEntities() {}
    @Override public void push(double x, double y, double z) {}
    @Override public void knockback(double strength, double x, double z) {}
    @Override public boolean canBeAffected(MobEffectInstance effect) { return false; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public void checkDespawn() {}
    @Override public boolean displayFireAnimation() { return false; }
    @Override public boolean isPersistenceRequired() { return true; }
    @Override protected SoundEvent getAmbientSound() { return null; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return null; }
    @Override protected SoundEvent getDeathSound() { return null; }
    @Override public Component getName() {
        return Component.translatable(great() ? "entity.heroesevolved.great_meteor" : "entity.heroesevolved.meteor");
    }
}
