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
import net.minecraft.server.MinecraftServer;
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
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Someone the players saved and brought home, living in the present: Peter Petrelli now (taken on the way back,
 * time/wayback/WayBackPeter), Claire later (docs/volume-one/way-back-plan.md, "Following: Peter and Claire"). One entity for both,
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
 * <p>
 * <b>As a companion</b> (docs/volume-one/way-back-plan.md, "Peter and Claire as companions"): a bed of their own, taken as a
 * villager takes one (its home point); asleep in it from dusk to dawn; guarding {@link #GUARD_HOME} blocks round home;
 * beaten, Peter folds home and mends asleep in his bed, while Claire gets straight back up; following, they cross into
 * other worlds with their leader ({@link CompanionTravel}) and fight story-safe ({@link CompanionFight}).
 */
public final class CompanionEntity extends PathfinderMob {
    private static final EntityDataAccessor<Integer> ROLE = SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> ORDER = SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.INT);
    /** Whose power Peter holds, by name for Jade ("Using Ana's Pyrokinesis"); empty for one of his own. */
    private static final EntityDataAccessor<String> COPYING = SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.STRING);
    /** Following someone he can't be with, and waiting at home for them ({@link #keepsHome}). */
    private static final EntityDataAccessor<Boolean> APART = SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);

    /** Out of the clothes they were saved in, into their own ({@link #change}). */
    private static final EntityDataAccessor<Boolean> CHANGED = SynchedEntityData.defineId(CompanionEntity.class, EntityDataSerializers.BOOLEAN);

    public enum Role {
        PETER("Peter Petrelli", ChatFormatting.DARK_AQUA, "peter_bandaged", "mending_clothes"),
        /**
         * Claire, freed from the Wither's cage (story/claire/ClaireHome): the sixteen-year-old Sylar took out of the Last
         * Day's hall (time/wayback/WayBackTheft), in the clothes she wore that night until she has a home to change in.
         */
        CLAIRE("Claire Bennet", ChatFormatting.GOLD, "claire_bennet", "claire_refuge");

        public final String display;
        public final ChatFormatting color;
        /** What they were saved in and what they wear once home, under textures/entity ({@code tools/generate-companion-skins.py}). */
        public final String skin, homeSkin;

        Role(String display, ChatFormatting color, String skin, String homeSkin) {
            this.display = display; this.color = color; this.skin = skin; this.homeSkin = homeSkin;
        }
    }

    /** What he is doing: following his leader, waiting where he was told, or at home. */
    public enum Order { FOLLOW, WAIT, HOME }

    /** Following: he walks after his leader past this, runs past {@link #RUN}, and catches up by a fold past {@link #CATCH_UP}. */
    public static final double CLOSE = 3.5, RUN = 9, KEEP_UP = 12, CATCH_UP = 24;
    /** At home: he walks back past this, and is sent there by a fold past {@link #HOME_FOLD} (or from another world). */
    public static final double HOME_REACH = 3, HOME_FOLD = 48;
    /** He fights what is this near his leader (following) or him (waiting, at home), and no further. */
    public static final double GUARD = 16;
    /** A bed this near whoever is talking to him can be given to him. */
    public static final int BED_REACH = 6;
    /** At home he fights what comes this near home (his bed), and no further. */
    public static final double GUARD_HOME = 24;
    /** He sleeps at home from dusk to dawn: these ticks of the day, in a world that has days. */
    public static final int SLEEP_FROM = 12600, SLEEP_TO = 23400;
    /** Beaten, Peter lies this long where he fell before he folds home to mend asleep in his bed. */
    public static final int DOWN_FOLD = 40;
    /**
     * Following someone he can't be with (offline, dead, in a place he never enters: {@link CompanionTravel#apart}), he
     * holds his ground this long, through a death screen or a quick reload, and then waits at home for them.
     */
    public static final int APART_HOME = 100;

    private final List<UUID> savers = new ArrayList<>();
    private @Nullable UUID leader;
    private ResourceKey<Level> homeWorld = Level.OVERWORLD;
    private @Nullable BlockPos home, bed;
    /** Ticks since he last asked for a path (a path is asked for again every few ticks, not every tick). */
    private int pathed;
    /** Ticks left lying where he landed (not saved: a restart has him up). */
    private int landing;
    /** Ticks so far that he hasn't been able to be with his leader, up to {@link #APART_HOME} (not saved). */
    private int apart;
    /** His bed was broken: the next talk asks for another. */
    private boolean bedLost;
    /** Ticks down so far (beaten, mending); not saved. */
    private int downFor;
    /** Just woken by someone talking to him: the talk opens with it. */
    private boolean woke;
    /** Claire's last mend out of a fight (her own tick). */
    int mendAt = -1000;
    /** When Peter last answered a friend's danger ({@link PeterPick#answer}). */
    int answeredAt = -1000;
    /** When Peter took the power he holds, why, and when he last mended a friend ({@link PeterPick}). */
    public int pickedAt = -1000, mendedAt = -1000;
    public PeterPick.Why why = PeterPick.Why.FIGHT;
    /** The blow he started last, so he doesn't repeat it when another is ready ({@link PeterPick#move}). */
    String lastMove = "";
    /** When he last took each power, so his friends' powers take turns ({@link PeterPick}). */
    private final java.util.Map<ResourceLocation, Integer> used = new java.util.HashMap<>();
    /** Who the power he holds is from (a friend, his leader, his foe), or null for one of his own. */
    @Nullable Entity copiedFrom;
    /** His footwork in a fight ({@link PeterMoves}). */
    final PeterMoves moves = new PeterMoves(this);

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
    public static @Nullable CompanionEntity make(ServerLevel level, Role role, Vec3 at, float yaw, List<UUID> savers, @Nullable ServerPlayer leader) {
        CompanionEntity c = ModEntities.COMPANION.get().create(level);
        if (c == null) return null;
        c.role(role);
        c.moveTo(at.x, at.y, at.z, yaw, 0);
        c.setYHeadRot(yaw);
        c.setYBodyRot(yaw);
        c.savers.addAll(savers);
        c.homeWorld = level.dimension();
        c.home = BlockPos.containing(at);
        if (leader != null) { c.leader = leader.getUUID(); CompanionTravel.led(c, leader); c.order(Order.FOLLOW); }
        else c.order(Order.HOME);
        return c;
    }

    /**
     * His home and bed as his world remembers them ({@link PeterData}, ClaireData): a new body (called to someone, or
     * back after a death) keeps the bed he was given, and its home point stays his.
     */
    public void keepHome(ResourceKey<Level> world, @Nullable BlockPos pos, boolean hasBed) {
        if (pos == null) return;
        homeWorld = world;
        home = pos.immutable();
        bed = hasBed ? pos.immutable() : null;
        change();
    }

    /**
     * A new body for one that was lost, at home: still following whoever the old one followed (its world's data), so he
     * goes to them as soon as he can ({@link CompanionTravel}).
     */
    public void resume(String order, @Nullable UUID leader) {
        if (leader == null || !Order.FOLLOW.name().equals(order)) return;
        this.leader = leader;
        order(Order.FOLLOW);
    }

    /** Lying where he landed for {@code ticks}, then on his feet (the short fade after the jump home). */
    public void land(int ticks) { land(ticks, true); }

    /**
     * Held where they arrived for {@code ticks} before following: lying there if {@code down} (Peter after the jump
     * home), or on their feet (Claire stepping out of the dark, shading her eyes).
     */
    public void land(int ticks, boolean down) {
        landing = ticks;
        if (down) setPose(net.minecraft.world.entity.Pose.SLEEPING);
    }

    /** Ticks left lying where he landed. */
    public int landing() { return landing; }

    /** Where he is, his orders and his home, for his world's data (Peter's or Claire's), so the console can say where. */
    void remember() {
        if (role() == Role.CLAIRE) { if (getServer() != null) com.jayptucker.heroesevolved.story.claire.ClaireData.get(getServer()).changed(this); }
        else PeterData.of(this).changed(this);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ROLE, 0);
        builder.define(ORDER, Order.HOME.ordinal());
        builder.define(COPYING, "");
        builder.define(APART, false);
        builder.define(CHANGED, false);
    }

    /**
     * Peter now holds {@code power}, from {@code from} (null: his own): who it is from is synced for Jade, and a new
     * power starts its hold ({@link PeterPick#HOLD}).
     */
    public void copying(ResourceLocation power, @Nullable Entity from) {
        Entity source = from == this ? null : from;
        var g = com.jayptucker.heroesevolved.gifted.GiftedMobs.of(this);
        if (g == null || !power.equals(g.power()) || copiedFrom == null && pickedAt < 0) {
            pickedAt = tickCount;
            used.put(power, tickCount);
        }
        copiedFrom = source;
        String name = source == null ? "" : source.getName().getString();
        if (!name.equals(entityData.get(COPYING))) entityData.set(COPYING, name);
    }

    /** Whose power he holds, by name; empty for one of his own (Jade). */
    public String copyingFrom() { return entityData.get(COPYING); }

    /** When he last took {@code power} (-1000: never). */
    int usedAt(ResourceLocation power) { return used.getOrDefault(power, -1000); }

    /** Who the power he holds is from, or null for one of his own. */
    public @Nullable Entity copiedFrom() { return copiedFrom; }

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

    /** Whether they have changed out of what they were saved in (Role.skin) into their own clothes (Role.homeSkin). */
    public boolean changed() { return entityData.get(CHANGED); }
    /**
     * Into their own clothes, for good. Never in front of anyone in the middle of a scene: only going to bed, being sent
     * home from somewhere else, or as a new body there.
     */
    void change() { entityData.set(CHANGED, true); }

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

    /** The leader he follows, if they're on this server (in any world), or null. */
    public @Nullable ServerPlayer leaderPlayer() {
        return leader == null || !(level() instanceof ServerLevel level) ? null : CompanionTravel.leader(level.getServer(), role(), leader);
    }

    /** At home: told to be, or waiting there for a leader he can't be with now ({@link #APART_HOME}). */
    public boolean keepsHome() { return order() == Order.HOME || order() == Order.FOLLOW && entityData.get(APART); }

    /** Within a walk of home (nothing folds him there from nearer than {@link #HOME_FOLD}). */
    boolean atHome() {
        return home != null && level().dimension().equals(homeWorld) && distanceToSqr(Vec3.atBottomCenterOf(home)) <= HOME_FOLD * HOME_FOLD;
    }

    /** Following someone he could be with now: wherever he is, he is on his way to them. */
    private boolean called() {
        return order() == Order.FOLLOW && CompanionTravel.apart(level().dimension(), leaderPlayer()) == null;
    }

    /**
     * A friend: anyone who saved him or is allied to someone who did ({@link #answers}), his leader, and anyone allied to
     * his leader ({@link Allies#allied}). Claire mends and catches only friends; nobody else is helped or harmed.
     */
    public boolean befriends(Player player) {
        if (!(player instanceof ServerPlayer p)) return false;
        if (answers(p)) return true;
        ServerPlayer lead = leaderPlayer();
        return lead != null && (lead == p || lead.getUUID().equals(p.getUUID()) || Allies.allied(lead, p));
    }

    /** Following someone, awake and on their feet: in their fight, and counted in a boss's party ({@code combat/BossScaling}). */
    public boolean fights() {
        return isAlive() && !isRemoved() && order() == Order.FOLLOW && !isSleeping()
                && !com.jayptucker.heroesevolved.gifted.GuardianDown.down(this);
    }

    /** Whether he crosses into another world with {@code leader} now: following them, from any distance, and on his feet. */
    public boolean crossesWith(ServerPlayer leader) {
        return isAlive() && order() == Order.FOLLOW && leader.getUUID().equals(this.leader)
                && !com.jayptucker.heroesevolved.gifted.GuardianDown.down(this);
    }

    // ------------------------------------------------------------------
    // Orders
    // ------------------------------------------------------------------

    /** Follow me: {@code player} leads him now (whoever asked last). */
    public void follow(ServerPlayer player) {
        wake();
        leader = player.getUUID();
        CompanionTravel.led(this, player);
        order(Order.FOLLOW);
        together();
        remember();
    }

    /** Wait here: he stays where he stands. */
    public void waitHere() {
        wake();
        order(Order.WAIT);
        getNavigation().stop();
        remember();
    }

    /** Go home: back to his bed, or to where he landed. */
    public void goHome() {
        order(Order.HOME);
        setTarget(null);
        remember();
    }

    /**
     * {@code pos} (a bed's head) is his now, and home with it. He takes its home point as a villager does, so no villager
     * claims it, and lets go of the old bed's.
     */
    public void claimBed(BlockPos pos) {
        releaseBed();
        bed = pos.immutable();
        home = pos.immutable();
        homeWorld = level().dimension();
        bedLost = false;
        if (level() instanceof ServerLevel level) {
            PoiManager poi = level.getPoiManager();
            if (poi.exists(pos, h -> h.is(PoiTypes.HOME)) && poi.getFreeTickets(pos) > 0)
                poi.take(h -> h.is(PoiTypes.HOME), (h, at) -> at.equals(pos), pos, 1);
        }
        remember();
    }

    /** Lets go of his bed's home point (a new bed, a reset). */
    public void releaseBed() {
        if (bed != null && getServer() != null) {
            ServerLevel there = getServer().getLevel(homeWorld);
            if (there != null) releaseBed(there, bed);
        }
    }

    /** Lets go of the home point at {@code pos} if one is taken there (his bed, with his body loaded or not). */
    public static void releaseBed(ServerLevel level, BlockPos pos) {
        if (!level.hasChunkAt(pos)) return;
        PoiManager poi = level.getPoiManager();
        if (poi.exists(pos, h -> h.is(PoiTypes.HOME)) && poi.getFreeTickets(pos) < 1) poi.release(pos);
    }

    /** Someone broke his bed since he last had one: the next talk asks for another. */
    public boolean bedLost() { return bedLost; }

    /** Woken by the talk that just opened (read once). */
    public boolean wokeNow() { boolean w = woke; woke = false; return w; }

    /** An unclaimed, empty bed's head within {@link #BED_REACH} of {@code near}, or null. */
    public @Nullable BlockPos bedNear(Vec3 near) {
        BlockPos centre = BlockPos.containing(near);
        BlockPos best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(centre.offset(-BED_REACH, -2, -BED_REACH), centre.offset(BED_REACH, 2, BED_REACH))) {
            if (!level().hasChunkAt(p)) continue;
            var state = level().getBlockState(p);
            if (!(state.getBlock() instanceof BedBlock) || state.getValue(BedBlock.PART) != BedPart.HEAD || state.getValue(BedBlock.OCCUPIED)) continue;
            if (p.equals(bed) || takenElsewhere(p)) continue;
            double d = p.distToCenterSqr(near);
            if (d < bestDist) { bestDist = d; best = p.immutable(); }
        }
        return best;
    }

    /**
     * A bed that isn't free for him: the other companion's (Peter and Claire each need their own), or one a villager has
     * claimed (its home point has no ticket left).
     */
    private boolean takenElsewhere(BlockPos p) {
        MinecraftServer server = getServer();
        if (server != null) {
            if (role() != Role.PETER) {
                PeterData d = PeterData.get(server);
                if (d.hasBed() && p.equals(d.home()) && d.homeWorld() == level().dimension()) return true;
            }
            if (role() != Role.CLAIRE) {
                var d = com.jayptucker.heroesevolved.story.claire.ClaireData.get(server);
                if (d.hasBed() && p.equals(d.home()) && d.homeWorld() == level().dimension()) return true;
            }
        }
        if (level() instanceof ServerLevel level) {
            PoiManager poi = level.getPoiManager();
            return poi.exists(p, h -> h.is(PoiTypes.HOME)) && poi.getFreeTickets(p) < 1;
        }
        return false;
    }

    // ------------------------------------------------------------------
    // Every tick
    // ------------------------------------------------------------------

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level)) return;
        // Given up for lost and replaced, then back after all (his ground loaded late): there is one of each per world.
        if (tickCount % 100 == 0 && !(role() == Role.CLAIRE ? com.jayptucker.heroesevolved.story.claire.ClaireHome.own(this) : PeterHome.own(this))) { discard(); return; }
        if (landing > 0) {
            getNavigation().stop();
            if (--landing == 0) setPose(net.minecraft.world.entity.Pose.STANDING);
            return;
        }
        // The Dragon is down, and it is him, and he is talking: they hear him out, as everybody does (endgame/Reveal).
        if (com.jayptucker.heroesevolved.endgame.EndBattle.revealing(this)) { hearOut(); return; }
        pathed++;
        if (tickCount % 100 == 0) checkBed(level);
        if (isSleeping()) { setAggressive(false); tickSleep(level); return; }
        if (role() == Role.CLAIRE) CompanionFight.mend(this);
        else { PeterPick.answer(this); moves.link(); }
        // Peter steps out of a marked hit even when he isn't fighting (following his leader through a boss's room).
        if (role() == Role.PETER && getTarget() == null && moves.dodging(null)) { setAggressive(false); return; }
        switch (order()) {
            case FOLLOW -> tickFollow(level);
            case WAIT -> tickGuard(position());
            case HOME -> tickHome(level);
        }
        // Shown by Jade ("Guarding home"); a player's model ignores it.
        setAggressive(getTarget() != null);
    }

    /** Nobody to fight and nowhere to go: they stand and look at who is speaking. */
    private void hearOut() {
        setTarget(null);
        setAggressive(false);
        getNavigation().stop();
        var e = com.jayptucker.heroesevolved.endgame.EndBattle.current();
        if (e != null && e.boss() != null) getLookControl().setLookAt(e.boss(), 30, 30);
    }

    private void tickFollow(ServerLevel level) {
        ServerPlayer lead = leaderPlayer();
        // Follow me is a promise: while he can't be with them he waits, first here and then at home, still theirs.
        if (lead == null || CompanionTravel.apart(level.dimension(), lead) != null) { waitApart(level); return; }
        together();
        CompanionTravel.led(this, lead);
        // Where he is, now and then, so a chunk unloading under him (or a restart) can't lose him.
        if (tickCount % 100 == 0) remember();
        // In another world, however they got there and however far off he was: he crosses to them as soon as he can.
        if (lead.level() != level) {
            if (tickCount % CompanionTravel.REJOIN_EVERY == 0) CompanionTravel.rejoin(this, lead);
            tickGuard(position());
            return;
        }
        // What attacks his leader, and what his leader attacks: never a player, a villager or anything not a monster.
        LivingEntity threat = lead.getLastHurtByMob();
        if (threat == null || !foe(threat) || threat.distanceToSqr(lead) > GUARD * GUARD) threat = lead.getLastHurtMob();
        if (threat != null && foe(threat) && threat.distanceToSqr(lead) <= GUARD * GUARD && getTarget() == null) setTarget(threat);
        // Peter goes for an open lock (a heart, a knot, a ward) before the boss's body: his hits count against it.
        if (role() == Role.PETER && tickCount % 20 == 0) {
            LivingEntity lock = PeterPick.lockTarget(this, lead.position(), GUARD);
            if (lock != null) setTarget(lock);
        }
        if (fight(lead.position())) return;
        // Peter goes to a hurt friend he means to mend (PeterPick.mendee) before he falls in behind his leader.
        if (role() == Role.PETER && moves.tending()) return;
        double d = distanceTo(lead);
        if (d > CATCH_UP) { catchUp(level, lead); return; }
        if (role() == Role.PETER && d > KEEP_UP && moves.keepsUp(lead)) return;
        if (d > CLOSE) { if (pathed >= 10 || getNavigation().isDone()) { pathed = 0; getNavigation().moveTo(lead, d > RUN ? 1.35 : 1.0); } }
        else getNavigation().stop();
    }

    /** With his leader again, or on his way to them. */
    private void together() {
        apart = 0;
        if (entityData.get(APART)) entityData.set(APART, false);
    }

    /** He can't be with his leader now: a moment where he stands ({@link #APART_HOME}), then at home until he can. */
    private void waitApart(ServerLevel level) {
        if (apart < APART_HOME) {
            if (++apart == APART_HOME) entityData.set(APART, true);
            tickGuard(position());
        } else tickHome(level);
    }

    /** Fights what is near {@code centre}: closes in until his moves reach. True while he has a foe. */
    private boolean fight(Vec3 centre) {
        LivingEntity t = getTarget();
        if (t == null) return false;
        double guard = (keepsHome() ? GUARD_HOME : GUARD) + 4;
        if (t.isRemoved() || t.level() != level() || t.distanceToSqr(centre) > guard * guard || !foe(t)) { setTarget(null); return false; }
        getLookControl().setLookAt(t, 30, 30);
        if (role() == Role.PETER) { moves.fight(t); return true; }
        double reach = 8;
        if (distanceTo(t) > reach || !hasLineOfSight(t)) {
            if (pathed >= 8 || getNavigation().isDone()) { pathed = 0; getNavigation().moveTo(t, 1.2); }
        } else getNavigation().stop();
        return true;
    }

    /**
     * What he fights: what a good guardian fights ({@code gifted/MobMoves.foe}: monsters, raiders, evil gifts, the
     * Company hunting one), never a player, a villager or an animal, and never a boss he has left to the players
     * ({@link CompanionFight#leaves}).
     */
    boolean foe(LivingEntity t) {
        if (!t.isAlive() || t instanceof Player) return false;
        var g = com.jayptucker.heroesevolved.gifted.GiftedMobs.of(this);
        return g != null ? com.jayptucker.heroesevolved.gifted.MobMoves.foe(g, t) : t instanceof Enemy && !CompanionFight.leaves(t);
    }

    /** The nearest foe within {@code reach} of {@code centre}, or null. */
    private @Nullable LivingEntity foeNear(ServerLevel level, Vec3 centre, double reach) {
        LivingEntity best = null;
        double bestDist = reach * reach;
        for (LivingEntity t : level.getEntitiesOfClass(LivingEntity.class, new AABB(centre, centre).inflate(reach), this::foe)) {
            double d = t.distanceToSqr(centre);
            if (d <= bestDist) { bestDist = d; best = t; }
        }
        return best;
    }

    private void tickGuard(Vec3 centre) {
        if (!fight(centre)) getNavigation().stop();
    }

    private void tickHome(ServerLevel level) {
        if (home == null) { home = blockPosition(); homeWorld = level.dimension(); remember(); }
        if (!atHome()) { toHome(order()); return; }
        Vec3 spot = Vec3.atBottomCenterOf(home);
        // He guards home: what comes within GUARD_HOME of it is his to fight.
        if (getTarget() == null && tickCount % 10 == 0) {
            LivingEntity foe = foeNear(level, spot, GUARD_HOME);
            if (foe != null) setTarget(foe);
        }
        if (fight(spot)) return;
        // Night: to bed.
        if (bed != null && night(level) && !called() && distanceToSqr(spot) <= (HOME_REACH + 1) * (HOME_REACH + 1) && bedFree(level)) { sleep(); return; }
        if (distanceToSqr(spot) > HOME_REACH * HOME_REACH) {
            if (pathed >= 20 || getNavigation().isDone()) { pathed = 0; getNavigation().moveTo(spot.x, spot.y, spot.z, 1.0); }
        }
    }

    // ------------------------------------------------------------------
    // Sleeping
    // ------------------------------------------------------------------

    /** Dusk to dawn, in a world that has days. */
    public static boolean night(Level level) {
        if (level.dimensionType().hasFixedTime()) return false;
        long day = level.getDayTime() % 24000;
        return day >= SLEEP_FROM && day < SLEEP_TO;
    }

    private boolean bedFree(ServerLevel level) {
        if (bed == null || level.dimension() != homeWorld || !level.hasChunkAt(bed)) return false;
        var state = level.getBlockState(bed);
        return state.getBlock() instanceof BedBlock && !state.getValue(BedBlock.OCCUPIED);
    }

    /** Into his bed, still. */
    private void sleep() {
        if (bed == null) return;
        getNavigation().stop();
        setTarget(null);
        startSleeping(bed);
        change();
        goalSelector.disableControlFlag(Goal.Flag.LOOK);
        goalSelector.disableControlFlag(Goal.Flag.MOVE);
    }

    /** Awake (dawn, a foe, an order, a blow or a talk), standing beside his bed. Nothing if he is down and mending. */
    public void wake() {
        if (com.jayptucker.heroesevolved.gifted.GuardianDown.down(this)) return;
        if (isSleeping()) stopSleeping();
        goalSelector.enableControlFlag(Goal.Flag.LOOK);
        goalSelector.enableControlFlag(Goal.Flag.MOVE);
    }

    private void tickSleep(ServerLevel level) {
        getNavigation().stop();
        Vec3 spot = Vec3.atBottomCenterOf(home == null ? blockPosition() : home);
        // (Asleep at home while whoever he follows was away: up, and off to them.)
        if (!keepsHome() || called() || !night(level) || bed == null || !bed.equals(getSleepingPos().orElse(null))) { wake(); return; }
        if (tickCount % 10 == 0) {
            LivingEntity foe = foeNear(level, spot, GUARD_HOME);
            if (foe != null) { wake(); setTarget(foe); }
        }
    }

    // ------------------------------------------------------------------
    // Down and mending
    // ------------------------------------------------------------------

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level) || isRemoved()) return;
        if (!com.jayptucker.heroesevolved.gifted.GuardianDown.down(this)) { downFor = 0; return; }
        if (++downFor == DOWN_FOLD) mendAtHome(level);
    }

    /**
     * Beaten, Peter mends at home, as a player respawns: after lying a moment where he fell he folds home and sleeps in
     * his bed until he is whole (told to wait, he mends where he lies). Claire gets up where she fell ({@link #downTicks}).
     */
    private void mendAtHome(ServerLevel level) {
        if (role() != Role.PETER || order() == Order.WAIT) return;
        CompanionEntity at = this;
        boolean home = this.home != null && level.dimension() == homeWorld && distanceToSqr(Vec3.atBottomCenterOf(this.home)) <= (HOME_REACH + 2) * (HOME_REACH + 2);
        if (!home) {
            // They were told to expect him at their side: they hear where he went instead.
            ServerPlayer lead = order() == Order.FOLLOW ? leaderPlayer() : null;
            at = sendHome();
            if (lead != null) lead.sendSystemMessage(Component.translatable("companion.heroesevolved.peter.beaten"
                    + (EndArrival.comesBack(level.getServer(), role()) ? ".end" : "")).withStyle(ChatFormatting.GRAY));
        }
        if (at != null) at.restInBed();
    }

    /** Lies in his bed (down, mending), if it stands and is free. */
    private void restInBed() {
        if (!(level() instanceof ServerLevel level) || !bedFree(level)) return;
        startSleeping(bed);
        change();
    }

    /** Claire, beaten, is back up this soon: what would put Peter down for a while only stops her a moment. */
    public static final int CLAIRE_DOWN = 60;

    /** How long a beaten companion lies mending, from a guardian's {@code base}: Claire gets straight back up. */
    public int downTicks(int base) {
        return role() == Role.CLAIRE ? Math.min(base, CLAIRE_DOWN) : base;
    }

    /** His bed was broken: home stays where it stood, and the bed is forgotten. */
    private void checkBed(ServerLevel level) {
        if (bed == null || level.dimension() != homeWorld || !level.hasChunkAt(bed)) return;
        if (!(level.getBlockState(bed).getBlock() instanceof BedBlock)) { bed = null; bedLost = true; remember(); }
    }

    /** Far behind his leader: a short fold to their side (a tamed wolf's catch-up, by Space-Time). */
    private void catchUp(ServerLevel level, ServerPlayer lead) {
        // On the ground only: he waits for a flying leader to come down.
        Vec3 at = CompanionTravel.beside(level, lead.position(), this, 0);
        if (at != null) fold(level, at);
    }

    /** Sends him home now, by a fold, to stay there: across worlds too (his home's chunk is loaded first). */
    public @Nullable CompanionEntity sendHome() { return toHome(Order.HOME); }

    /** Folds him home with {@code then} as his order: {@link Order#FOLLOW}, he waits there for whoever he follows. */
    private @Nullable CompanionEntity toHome(Order then) {
        if (!(level() instanceof ServerLevel here)) return null;
        ServerLevel there = here.getServer().getLevel(homeWorld);
        if (there == null) there = here.getServer().overworld();
        BlockPos h = home == null ? there.getSharedSpawnPos() : home;
        there.getChunk(h.getX() >> 4, h.getZ() >> 4);
        Vec3 at = standing(there, h);
        if (isSleeping() && !com.jayptucker.heroesevolved.gifted.GuardianDown.down(this)) stopSleeping();
        order(then);
        if (there != here || distanceToSqr(at) > HOME_FOLD * HOME_FOLD) change();
        setTarget(null);
        getNavigation().stop();
        if (there == here) { fold(here, at); remember(); return this; }
        // Across worlds he arrives as a new entity with his id: record that one, not the copy left behind.
        CompanionEntity arrived = moveWorlds(there, at, getYRot());
        if (arrived != null) arrived.remember();
        return arrived;
    }

    /**
     * Moves him to {@code there} as vanilla's teleport does (a new entity with his id; this one is removed as having
     * changed worlds) and returns the new one. A lookup by id can't be used for that: where its chunk's entities are
     * still loading (somewhere nobody has been yet), the new body is in the world but hidden for a tick or two.
     * Turned away there (another mod cancelled it), he is in no world at all: he is put back at home
     * ({@link CompanionTravel#lost}).
     */
    private @Nullable CompanionEntity moveWorlds(ServerLevel there, Vec3 at, float yaw) {
        unRide();
        if (!(getType().create(there) instanceof CompanionEntity arrived)) return null;
        arrived.restoreFrom(this);
        arrived.moveTo(at.x, at.y, at.z, yaw, 0);
        arrived.setYHeadRot(yaw);
        arrived.apart = apart;
        arrived.entityData.set(APART, entityData.get(APART));
        setRemoved(RemovalReason.CHANGED_DIMENSION);
        there.addDuringTeleport(arrived);
        if (arrived.isAddedToLevel()) return arrived;
        CompanionTravel.lost(there.getServer(), role());
        return null;
    }

    /** On his feet, whether he was asleep or still lying where he landed: he is about to go somewhere. */
    void rise() {
        wake();
        if (landing > 0) { landing = 0; setPose(net.minecraft.world.entity.Pose.STANDING); }
    }

    /**
     * Crosses to {@code at} in {@code there}, beside {@code leader}, still following them (a portal, a breach, anything
     * that moved his leader to another world). Across worlds he arrives as a new entity with his id: that one is
     * returned and recorded.
     */
    @Nullable CompanionEntity crossTo(ServerLevel there, Vec3 at, ServerPlayer leader) {
        if (!(level() instanceof ServerLevel here)) return null;
        rise();
        com.jayptucker.heroesevolved.network.SetPiecePayload.send(here, com.jayptucker.heroesevolved.styles.Piece.TIME_RELEASE,
                position(), getEyePosition(), 1, null);
        float yaw = (float) Math.toDegrees(Math.atan2(-(leader.getX() - at.x), leader.getZ() - at.z));
        CompanionEntity arrived;
        if (there == here) { teleportTo(at.x, at.y, at.z); arrived = this; }
        else {
            setTarget(null);
            arrived = moveWorlds(there, at, yaw);
        }
        if (arrived == null) return null;
        arrived.leader = leader.getUUID();
        CompanionTravel.led(arrived, leader);
        arrived.order(Order.FOLLOW);
        arrived.together();
        arrived.setYRot(yaw);
        arrived.setYHeadRot(yaw);
        arrived.getNavigation().stop();
        arrived.setDeltaMovement(Vec3.ZERO);
        arrived.fallDistance = 0;
        there.playSound(null, arrived.blockPosition(), com.jayptucker.heroesevolved.sounds.ModSounds.TIME_BLINK.get(),
                net.minecraft.sounds.SoundSource.NEUTRAL, .6F, 1.2F);
        arrived.remember();
        return arrived;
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
        // The void sends him home instead (he can't be lost), and from there back to whoever he follows.
        if (source.is(DamageTypes.FELL_OUT_OF_WORLD) && !level().isClientSide) { toHome(order() == Order.FOLLOW ? Order.FOLLOW : Order.HOME); return false; }
        if (!level().isClientSide && isSleeping()) wake();
        return super.hurt(source, amount);
    }

    /**
     * Got up after going down (gifted/GuardianDown): Peter is at home (he mended asleep in his bed) and stays there, as a
     * player respawns, unless told to wait; Claire just carries on.
     */
    public void gotUp() {
        if (isSleeping()) stopSleeping();
        goalSelector.enableControlFlag(Goal.Flag.LOOK);
        goalSelector.enableControlFlag(Goal.Flag.MOVE);
        downFor = 0;
        if (role() == Role.CLAIRE) return;
        if (order() != Order.WAIT) goHome();
    }

    /** He never steps through a portal on his own: following, he crosses with his leader ({@link CompanionTravel}). */
    @Override public boolean canUsePortal(boolean allowPassengers) { return false; }

    @Override public boolean isAlliedTo(Entity other) {
        return other instanceof Player || other instanceof CompanionEntity || super.isAlliedTo(other);
    }

    // ------------------------------------------------------------------
    // Talking
    // ------------------------------------------------------------------

    @Override protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        if (player instanceof ServerPlayer server) {
            if (isSleeping() && !com.jayptucker.heroesevolved.gifted.GuardianDown.down(this)) { wake(); woke = true; }
            if (role() == Role.CLAIRE) com.jayptucker.heroesevolved.story.claire.ClaireTalks.open(server, this);
            else PeterTalks.open(server, this);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    /** Gone for good (a reset, a new body, a death) while asleep: the bed is left empty, not marked occupied for ever. */
    @Override public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && !level().isClientSide && isSleeping()) stopSleeping();
        super.remove(reason);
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
        tag.putBoolean("BedLost", bedLost);
        tag.putBoolean("Changed", changed());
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
        bedLost = tag.getBoolean("BedLost");
        // One saved before there were two outfits has been home a while: in their own clothes.
        entityData.set(CHANGED, !tag.contains("Changed") || tag.getBoolean("Changed"));
    }
}
