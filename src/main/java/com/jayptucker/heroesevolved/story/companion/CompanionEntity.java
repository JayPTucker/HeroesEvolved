package com.jayptucker.heroesevolved.story.companion;

import com.jayptucker.heroesevolved.registry.ModEntities;
import com.jayptucker.heroesevolved.team.Allies;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Someone the players saved and brought home, living in the present: Peter Petrelli now (taken on the way back,
 * time/wayback/WayBackPeter), Claire later (docs/time-travel-plan.md, "Following: Peter and Claire"). One entity for both,
 * with a {@link Role} each: a style, not a second system. Saved, one per role per world ({@link PeterData}), never
 * despawns.
 * <p>
 * <b>Who he answers:</b> anyone can talk to him (right-click, the dialogue box: {@link PeterTalks}); only the players who
 * saved him ({@link #savers}) and anyone allied to any of them ({@link #answers}, {@link Allies#allied}) get the full
 * talk and can give orders: <b>Follow me</b> (whoever asked last leads; first, the Space-Time owner who held him through
 * the jump), <b>Wait here</b>, <b>Go home</b>. Home is where he landed until someone shows him a bed.
 * <p>
 * <b>He fights beside you</b> with Empathic Mimicry, as a gifted guardian ({@code gifted/GiftedMobs.bestow}): he copies the
 * power of whatever he fights (a telekinetic throw when it has none), goes for what attacks his leader and what his leader
 * attacks, and never hurts a player, a villager or an ally. <b>He can't be lost:</b> a killing blow puts him down instead
 * ({@code gifted/GuardianDown}: he has Claire's ability), and he gets up and goes home; the void sends him home; and if he
 * is somehow killed, he is back at home a few seconds later ({@link PeterHome}).
 */
public final class CompanionEntity extends PathfinderMob {
    private static final EntityDataAccessor<Integer> ROLE = SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ORDER = SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);

    public enum Role {
        PETER("Peter Petrelli", ChatFormatting.DARK_AQUA, "peter_bandaged");

        public final String display;
        public final ChatFormatting color;
        /** Its skin, under textures/entity ({@code tools/GenerateStoryActorTextures.java} draws it). */
        public final String skin;

        Role(String display, ChatFormatting color, String skin) { this.display = display; this.color = color; this.skin = skin; }
    }

    /** What he is doing: following his leader, waiting where he was told, or at home. */
    public enum Order { FOLLOW, WAIT, HOME }

    /** Following: he walks after his leader past this, runs past {@link #RUN}, and catches up by a fold past {@link #CATCH_UP}. */
    public static final double CLOSE = 3.5, RUN = 9, CATCH_UP = 24;
    /** At home: he walks back past this, and is sent there by a fold past {@link #HOME_FOLD} (or from another world). */
    public static final double HOME_REACH = 3, HOME_FOLD = 48;
    /** He fights what is this near his leader (following) or him (waiting, at home), and no further. */
    public static final double GUARD = 16;
    /** A bed this near whoever is talking to him can be given to him. */
    public static final int BED_REACH = 6;

    private final List<UUID> savers = new ArrayList<>();
    private @Nullable UUID leader;
    /** The leader as last seen: a game-test or fake player is never in the player list, so a UUID alone can't find it. */
    private @Nullable ServerPlayer leaderNow;
    private ResourceKey<Level> homeWorld = Level.OVERWORLD;
    private @Nullable BlockPos home, bed;
    /** Ticks since he last asked for a path (a path is asked for again every few ticks, not every tick). */
    private int pathed;
    /** Ticks left lying where he landed (not saved: a restart has him up). */
    private int landing;

    public CompanionEntity(EntityType<? extends CompanionEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setCanPickUpLoot(false);
        if (getNavigation() instanceof GroundPathNavigation ground) {
            ground.setCanOpenDoors(true);
            ground.setCanPassDoors(true);
        }
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 40).add(Attributes.MOVEMENT_SPEED, .32)
                .add(Attributes.FOLLOW_RANGE, 32).add(Attributes.ARMOR, 4).add(Attributes.STEP_HEIGHT, 1.0);
    }

    /**
     * A new companion at {@code at}, saved by {@code savers}, home where he stands; its first leader is {@code leader}. Not
     * in the world yet: the world's data must know him first ({@link PeterHome}), or he is turned away as a copy.
     */
    static @Nullable CompanionEntity make(ServerLevel level, Role role, Vec3 at, float yaw, List<UUID> savers, @Nullable ServerPlayer leader) {
        CompanionEntity c = ModEntities.COMPANION.get().create(level);
        if (c == null) return null;
        c.role(role);
        c.moveTo(at.x, at.y, at.z, yaw, 0);
        c.setYHeadRot(yaw);
        c.setYBodyRot(yaw);
        c.savers.addAll(savers);
        c.homeWorld = level.dimension();
        c.home = BlockPos.containing(at);
        if (leader != null) { c.leader = leader.getUUID(); c.leaderNow = leader; c.order(Order.FOLLOW); }
        else c.order(Order.HOME);
        return c;
    }

    /** Lying where he landed for {@code ticks}, then on his feet (the short fade after the jump home). */
    public void land(int ticks) {
        landing = ticks;
        setPose(net.minecraft.world.entity.Pose.SLEEPING);
    }

    /** Ticks left lying where he landed. */
    public int landing() { return landing; }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ROLE, 0);
        builder.define(ORDER, Order.HOME.ordinal());
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 8));
        goalSelector.addGoal(9, new RandomLookAroundGoal(this));
    }

    // ------------------------------------------------------------------
    // Who he is, and who he answers
    // ------------------------------------------------------------------

    public Role role() { return Role.values()[Math.clamp(entityData.get(ROLE), 0, Role.values().length - 1)]; }
    void role(Role role) {
        entityData.set(ROLE, role.ordinal());
        setCustomName(Component.literal(role.display).withStyle(role.color));
    }

    public Order order() { return Order.values()[Math.clamp(entityData.get(ORDER), 0, Order.values().length - 1)]; }
    private void order(Order order) { entityData.set(ORDER, order.ordinal()); }

    public List<UUID> savers() { return List.copyOf(savers); }
    public @Nullable UUID leader() { return order() == Order.FOLLOW ? leader : null; }
    public @Nullable BlockPos home() { return home; }
    public ResourceKey<Level> homeWorld() { return homeWorld; }
    public @Nullable BlockPos bed() { return bed; }

    /** Whether {@code player} saved him, or is allied to someone who did: they get the full talk and give orders. */
    public boolean answers(ServerPlayer player) {
        if (savers.contains(player.getUUID())) return true;
        for (UUID id : savers) {
            ServerPlayer saver = player.server.getPlayerList().getPlayer(id);
            if (saver != null && Allies.allied(player, saver)) return true;
        }
        // Allies of an offline saver: the team knows them by id.
        for (UUID id : savers) if (com.jayptucker.heroesevolved.team.HeroTeams.sameTeam(player.server, player.getUUID(), id)) return true;
        return false;
    }

    /** The leader he follows, if they're on this server and in his world, or null. */
    public @Nullable ServerPlayer leaderPlayer() {
        if (leader == null || !(level() instanceof ServerLevel level)) return null;
        ServerPlayer p = leaderNow != null && leaderNow.getUUID().equals(leader) && !leaderNow.hasDisconnected() ? leaderNow
                : level.getServer().getPlayerList().getPlayer(leader);
        return p == null || p.isRemoved() && p.getRemovalReason() != null && p.getRemovalReason().shouldDestroy() ? null : p;
    }

    // ------------------------------------------------------------------
    // Orders
    // ------------------------------------------------------------------

    /** Follow me: {@code player} leads him now (whoever asked last). */
    public void follow(ServerPlayer player) {
        leader = player.getUUID();
        leaderNow = player;
        order(Order.FOLLOW);
        PeterData.of(this).changed(this);
    }

    /** Wait here: he stays where he stands. */
    public void waitHere() {
        order(Order.WAIT);
        getNavigation().stop();
        PeterData.of(this).changed(this);
    }

    /** Go home: back to his bed, or to where he landed. */
    public void goHome() {
        order(Order.HOME);
        setTarget(null);
        PeterData.of(this).changed(this);
    }

    /** {@code pos} (a bed's head) is his now, and home with it. */
    public void claimBed(BlockPos pos) {
        bed = pos.immutable();
        home = pos.immutable();
        homeWorld = level().dimension();
        PeterData.of(this).changed(this);
    }

    /** An unclaimed, empty bed's head within {@link #BED_REACH} of {@code near}, or null. */
    public @Nullable BlockPos bedNear(Vec3 near) {
        BlockPos centre = BlockPos.containing(near);
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(centre.offset(-BED_REACH, -2, -BED_REACH), centre.offset(BED_REACH, 2, BED_REACH))) {
            if (!level().hasChunkAt(p)) continue;
            var state = level().getBlockState(p);
            if (!(state.getBlock() instanceof BedBlock) || state.getValue(BedBlock.PART) != BedPart.HEAD || state.getValue(BedBlock.OCCUPIED)) continue;
            if (p.equals(bed)) continue;
            double d = p.distToCenterSqr(near);
            if (d < bestDist) { bestDist = d; best = p.immutable(); }
        }
        return best;
    }

    // ------------------------------------------------------------------
    // Every tick
    // ------------------------------------------------------------------

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level)) return;
        if (landing > 0) {
            getNavigation().stop();
            if (--landing == 0) setPose(net.minecraft.world.entity.Pose.STANDING);
            return;
        }
        pathed++;
        if (tickCount % 100 == 0) checkBed(level);
        switch (order()) {
            case FOLLOW -> tickFollow(level);
            case WAIT -> tickGuard(position());
            case HOME -> tickHome(level);
        }
    }

    private void tickFollow(ServerLevel level) {
        ServerPlayer lead = leaderPlayer();
        // Left behind (logged out, gone to another world, dead): he goes home on his own, never into unloaded ground.
        if (lead == null || lead.level() != level || !lead.isAlive() || lead.isSpectator()) { goHome(); return; }
        leaderNow = lead;
        // What attacks his leader, and what his leader attacks: never a player, a villager or anything not a monster.
        LivingEntity threat = lead.getLastHurtByMob();
        if (threat == null || !(threat instanceof Enemy) || !threat.isAlive() || threat.distanceToSqr(lead) > GUARD * GUARD) threat = lead.getLastHurtMob();
        if (threat instanceof Enemy && threat.isAlive() && threat.distanceToSqr(lead) <= GUARD * GUARD && getTarget() == null) setTarget(threat);
        if (fight(lead.position())) return;
        double d = distanceTo(lead);
        if (d > CATCH_UP) { catchUp(level, lead); return; }
        if (d > CLOSE) { if (pathed >= 10 || getNavigation().isDone()) { pathed = 0; getNavigation().moveTo(lead, d > RUN ? 1.35 : 1.0); } }
        else getNavigation().stop();
    }

    /** Fights what is near {@code centre}: closes in until his moves reach. True while he has a foe. */
    private boolean fight(Vec3 centre) {
        LivingEntity t = getTarget();
        if (t == null) return false;
        if (!t.isAlive() || t.isRemoved() || t.level() != level() || t.distanceToSqr(centre) > (GUARD + 4) * (GUARD + 4)
                || t instanceof Player || !(t instanceof Enemy)) { setTarget(null); return false; }
        getLookControl().setLookAt(t, 30, 30);
        double reach = 8;
        if (distanceTo(t) > reach || !hasLineOfSight(t)) {
            if (pathed >= 8 || getNavigation().isDone()) { pathed = 0; getNavigation().moveTo(t, 1.2); }
        } else getNavigation().stop();
        return true;
    }

    private void tickGuard(Vec3 centre) {
        if (!fight(centre)) getNavigation().stop();
    }

    private void tickHome(ServerLevel level) {
        if (home == null) { home = blockPosition(); homeWorld = level.dimension(); PeterData.of(this).changed(this); }
        if (level.dimension() != homeWorld || distanceToSqr(Vec3.atBottomCenterOf(home)) > HOME_FOLD * HOME_FOLD) { sendHome(); return; }
        Vec3 spot = Vec3.atBottomCenterOf(home);
        if (fight(spot)) return;
        if (distanceToSqr(spot) > HOME_REACH * HOME_REACH) {
            if (pathed >= 20 || getNavigation().isDone()) { pathed = 0; getNavigation().moveTo(spot.x, spot.y, spot.z, 1.0); }
        }
    }

    /** His bed was broken: home stays where it stood, and the bed is forgotten. */
    private void checkBed(ServerLevel level) {
        if (bed == null || level.dimension() != homeWorld || !level.hasChunkAt(bed)) return;
        if (!(level.getBlockState(bed).getBlock() instanceof BedBlock)) { bed = null; PeterData.of(this).changed(this); }
    }

    /** Far behind his leader: a short fold to their side (a tamed wolf's catch-up, by Space-Time). */
    private void catchUp(ServerLevel level, ServerPlayer lead) {
        for (int i = 0; i < 8; i++) {
            double angle = Math.PI * 2 * i / 8;
            Vec3 at = lead.position().add(Math.cos(angle) * 2, 0, Math.sin(angle) * 2);
            if (!level.hasChunkAt(BlockPos.containing(at)) || !level.noCollision(this, getDimensions(getPose()).makeBoundingBox(at))
                    || level.noCollision(this, getDimensions(getPose()).makeBoundingBox(at.add(0, -0.6, 0)))) continue;
            fold(level, at);
            return;
        }
    }

    /** Sends him home now, by a fold: across worlds too (his home's chunk is loaded first). */
    public void sendHome() {
        if (!(level() instanceof ServerLevel here)) return;
        ServerLevel there = here.getServer().getLevel(homeWorld);
        if (there == null) there = here.getServer().overworld();
        BlockPos h = home == null ? there.getSharedSpawnPos() : home;
        there.getChunk(h.getX() >> 4, h.getZ() >> 4);
        Vec3 at = standing(there, h);
        order(Order.HOME);
        setTarget(null);
        getNavigation().stop();
        if (there == here) { fold(here, at); PeterData.of(this).changed(this); return; }
        // Across worlds he arrives as a new entity with his id: record that one, not the copy left behind.
        if (teleportTo(there, at.x, at.y, at.z, java.util.Set.of(), getYRot(), getXRot())
                && there.getEntity(getUUID()) instanceof CompanionEntity arrived) PeterData.of(arrived).changed(arrived);
    }

    /** A spot to stand at by {@code pos}: on it if it's open, else beside it (a bed's side). */
    private Vec3 standing(ServerLevel level, BlockPos pos) {
        for (BlockPos p : new BlockPos[] {pos.above(), pos.north(), pos.south(), pos.east(), pos.west(), pos.above(2)}) {
            Vec3 at = Vec3.atBottomCenterOf(p);
            if (level.noCollision(this, getDimensions(getPose()).makeBoundingBox(at))) return at;
        }
        return Vec3.atBottomCenterOf(pos.above());
    }

    private void fold(ServerLevel level, Vec3 at) {
        com.jayptucker.heroesevolved.network.SetPiecePayload.send(level, com.jayptucker.heroesevolved.styles.Piece.TIME_RELEASE,
                position(), getEyePosition(), 1, null);
        teleportTo(at.x, at.y, at.z);
        getNavigation().stop();
        setDeltaMovement(Vec3.ZERO);
        fallDistance = 0;
        level.playSound(null, blockPosition(), com.jayptucker.heroesevolved.sounds.ModSounds.TIME_BLINK.get(),
                net.minecraft.sounds.SoundSource.NEUTRAL, .6F, 1.2F);
    }

    // ------------------------------------------------------------------
    // Harm
    // ------------------------------------------------------------------

    @Override public boolean hurt(DamageSource source, float amount) {
        // Never by a player or anyone on a player's side: he isn't a target for the people he fights beside.
        Entity by = source.getEntity();
        if (by instanceof Player || by instanceof CompanionEntity) return false;
        // The void sends him home instead (he can't be lost).
        if (source.is(DamageTypes.FELL_OUT_OF_WORLD) && !level().isClientSide) { sendHome(); return false; }
        return super.hurt(source, amount);
    }

    /** Got up after going down (gifted/GuardianDown): he goes home to mend, as a player respawns. */
    public void gotUp() {
        if (order() != Order.WAIT) goHome();
    }

    @Override public boolean isAlliedTo(Entity other) {
        return other instanceof Player || other instanceof CompanionEntity || super.isAlliedTo(other);
    }

    // ------------------------------------------------------------------
    // Talking
    // ------------------------------------------------------------------

    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer server) PeterTalks.open(server, this);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override protected boolean shouldDespawnInPeaceful() { return false; }
    @Override public boolean canBeLeashed() { return false; }

    // ------------------------------------------------------------------
    // Saved
    // ------------------------------------------------------------------

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("Role", role().name());
        tag.putString("Order", order().name());
        ListTag list = new ListTag();
        for (UUID id : savers) list.add(NbtUtils.createUUID(id));
        tag.put("Savers", list);
        if (leader != null) tag.putUUID("Leader", leader);
        tag.putString("HomeWorld", homeWorld.location().toString());
        if (home != null) tag.put("Home", NbtUtils.writeBlockPos(home));
        if (bed != null) tag.put("Bed", NbtUtils.writeBlockPos(bed));
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        try { role(Role.valueOf(tag.getString("Role"))); } catch (IllegalArgumentException e) { role(Role.PETER); }
        try { order(Order.valueOf(tag.getString("Order"))); } catch (IllegalArgumentException e) { order(Order.HOME); }
        savers.clear();
        for (Tag t : tag.getList("Savers", Tag.TAG_INT_ARRAY)) savers.add(NbtUtils.loadUUID(t));
        leader = tag.hasUUID("Leader") ? tag.getUUID("Leader") : null;
        ResourceLocation world = ResourceLocation.tryParse(tag.getString("HomeWorld"));
        homeWorld = world == null ? Level.OVERWORLD : ResourceKey.create(Registries.DIMENSION, world);
        home = NbtUtils.readBlockPos(tag, "Home").orElse(null);
        bed = NbtUtils.readBlockPos(tag, "Bed").orElse(null);
    }
}
