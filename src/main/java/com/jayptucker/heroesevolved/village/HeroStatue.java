package com.jayptucker.heroesevolved.village;

import com.jayptucker.heroesevolved.ability.ArmPose;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.material.PushReaction;

import java.util.Optional;
import java.util.UUID;

/**
 * The golden figure on a hero's plinth (Trello #269): their own body, cast in gold at {@link Statues#SCALE} times life
 * size, frozen in their power's signature gesture. The plinth and plaque are real blocks; this is only the figure. It
 * can't be hurt or pushed, and it keeps no state of its own that matters: the village's record ({@link Statues.Statue})
 * is the truth, and a figure whose record is gone is taken away when it loads.
 */
public final class HeroStatue extends Entity {
    private static final EntityDataAccessor<Optional<UUID>> HERO = SynchedEntityData.defineId(HeroStatue.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<String> NAME = SynchedEntityData.defineId(HeroStatue.class, EntityDataSerializers.STRING);
    /** The hero's skin, as their profile's "textures" property (empty: the client looks them up, or a default skin). */
    private static final EntityDataAccessor<String> SKIN = SynchedEntityData.defineId(HeroStatue.class, EntityDataSerializers.STRING);
    /** The power whose signature gesture it holds ({@code heroesevolved:pyrokinesis}), or empty. */
    private static final EntityDataAccessor<String> POWER = SynchedEntityData.defineId(HeroStatue.class, EntityDataSerializers.STRING);
    /** Ticks left of the unveiling: a cloth lifts off it as the mayor shows it to the town. */
    private static final EntityDataAccessor<Integer> VEIL = SynchedEntityData.defineId(HeroStatue.class, EntityDataSerializers.INT);
    /** How long the unveiling takes. */
    public static final int UNVEIL = 50;

    private BlockPos bell = BlockPos.ZERO;

    public HeroStatue(EntityType<? extends HeroStatue> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
        setInvulnerable(true);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(HERO, Optional.empty());
        builder.define(NAME, "");
        builder.define(SKIN, "");
        builder.define(POWER, "");
        builder.define(VEIL, 0);
    }

    /** Dresses it as {@code statue}'s hero. */
    void cast(Statues.Statue statue, BlockPos bell) {
        entityData.set(HERO, Optional.of(statue.hero));
        entityData.set(NAME, statue.name);
        entityData.set(SKIN, statue.skin == null ? "" : statue.skin);
        entityData.set(POWER, statue.power == null ? "" : statue.power);
        this.bell = bell.immutable();
        setYRot(statue.yaw);
        setYHeadRot(statue.yaw);
    }

    public Optional<UUID> hero() { return entityData.get(HERO); }
    public String heroName() { return entityData.get(NAME); }
    public String skin() { return entityData.get(SKIN); }
    public String power() { return entityData.get(POWER); }
    /** The gesture it holds, or null (no power known yet). */
    public ArmPose gesture() { return Statues.gesture(power()); }
    public BlockPos bell() { return bell; }
    /** Ticks left of the unveiling (0 once it's over). */
    public int veil() { return entityData.get(VEIL); }
    void unveil() { entityData.set(VEIL, UNVEIL); }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) return;
        int veil = veil();
        if (veil > 0) entityData.set(VEIL, veil - 1);
        // Asked of the record every few seconds: a figure nobody remembers (the village fell, or an operator took it
        // down while it was unloaded) goes.
        if (tickCount % 100 == 1 && level() instanceof ServerLevel server && !Statues.remembered(server, this)) discard();
    }

    @Override public Component getName() { return Component.literal("Statue of " + heroName()); }
    @Override public boolean isPickable() { return true; }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
    @Override public boolean skipAttackInteraction(Entity attacker) { return true; }
    @Override public boolean isPushable() { return false; }
    @Override public PushReaction getPistonPushReaction() { return PushReaction.IGNORE; }
    @Override public boolean ignoreExplosion(net.minecraft.world.level.Explosion explosion) { return true; }
    @Override public boolean shouldRenderAtSqrDistance(double distance) { return distance < 160 * 160; }
    @Override public boolean isAttackable() { return false; }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("hero")) entityData.set(HERO, Optional.of(tag.getUUID("hero")));
        entityData.set(NAME, tag.getString("name"));
        entityData.set(SKIN, tag.getString("skin"));
        entityData.set(POWER, tag.getString("power"));
        bell = BlockPos.of(tag.getLong("bell"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        hero().ifPresent(id -> tag.putUUID("hero", id));
        tag.putString("name", heroName());
        tag.putString("skin", skin());
        tag.putString("power", power());
        tag.putLong("bell", bell.asLong());
    }

    @Override public boolean isInvisibleTo(Player player) { return false; }
}
