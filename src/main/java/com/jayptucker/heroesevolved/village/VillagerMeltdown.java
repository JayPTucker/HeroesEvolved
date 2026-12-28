package com.jayptucker.heroesevolved.village;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.cryo.CryoService;
import com.jayptucker.heroesevolved.entity.EntityCarryService;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.data.EclipseTimeline;
import com.jayptucker.heroesevolved.network.CameraShakePayload;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.radiation.MeltdownField;
import com.jayptucker.heroesevolved.radiation.NuclearFallout;
import com.jayptucker.heroesevolved.radiation.RadiationDeaths;
import com.jayptucker.heroesevolved.radiation.RadiationService;
import net.minecraft.tags.PoiTypeTags;
import com.jayptucker.heroesevolved.radio.EmergencyBand;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.time.TimeStopService;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * A villager the Eclipse woke a power in: Induced Radioactivity, and no way to hold it. As the sun comes back he starts
 * to glow, and four minutes later ({@link HeroesEvolvedConfig.Common#villagerMeltdownFuseTicks}) he goes off like a
 * radioactive player's Critical Mass: the same blast, radius {@link NuclearFallout#RADIUS} (not the larger awakening
 * blast), its crater carved the moment the wave arrives. He can't help it. It may happen in any village within a few
 * hundred blocks of a player ({@link VillageIncidents}); his village stays loaded ({@link VillageTickets}) and calls for
 * help on the emergency band, so there is time to get there.
 * <p>
 * His village calls for help on the emergency band, and everyone near sees a countdown. Players either get the village
 * out, carrying villagers (sneak + use) to the safe point marked by a column of light, or stop him:
 * <ul>
 *   <li>a speedster runs a containment run round him (the Cyclone key), and holds the blast in;</li>
 *   <li>a radioactive player crouches beside him and draws the heat into themselves;</li>
 *   <li>a cryokinetic holds Ice Blast on him: it holds the countdown, and twelve seconds of it cool him ({@link com.jayptucker.heroesevolved.cryo.CryoBlastService});</li>
 *   <li>freezing him solid (Cryokinesis) or stopping his time (Space-Time) pauses the countdown while it lasts, and slowed
 *       time ({@link #slowed}) slows it;</li>
 *   <li>water or a hydrokinetic's soaking, and a telepath easing his mind, each halve the pace;</li>
 *   <li>a shield-maker from Power Level 10 holds his blast off the villagers near them ({@code NuclearShields.cover});</li>
 *   <li>carrying him well clear of the village means the blast hits no one there;</li>
 *   <li>a dampener (a Nullifier round, an Ability Dampener's field, a Suppressor's quiet) switches his gift off, and the
 *       heat goes out of him at once, as a dampener ends an overload.</li>
 * </ul>
 * Hurting him makes it worse (cold is not a blow): every hit takes {@link #HIT_PENALTY} ticks off the countdown, and if he dies he goes off at
 * once. Rare: {@link HeroesEvolvedConfig.Common#villagerMeltdownChance} each Eclipse.
 * <p>
 * His state is kept in his own data ({@link #TAG}), so a meltdown carries on through a restart or an unloaded chunk.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class VillagerMeltdown {
    public static final String TAG = "heroesevolved_meltdown";
    /**
     * The safe point stands at least {@link #SAFE_DISTANCE} from him (the blast's reach and {@link #SAFE_MARGIN} more),
     * at least {@link #CLEAR_OF_VILLAGE} from any of the village's beds, job sites and bells, on open ground; it counts
     * villagers within {@link #SAFE_RADIUS} of it.
     */
    public static final int SAFE_MARGIN = 52, SAFE_DISTANCE = NuclearFallout.RADIUS + SAFE_MARGIN, SAFE_RADIUS = 7, CLEAR_OF_VILLAGE = 24;
    /** The safe point is never nearer the bell than this, however small the village. */
    static final int SAFE_NEAREST = 40;
    /**
     * His village: every villager within this of the bell, or whose home, job site or meeting place is, or who comes
     * within the blast's reach of him while it lasts. Gathered again every {@link #GATHER_EVERY} ticks, so villagers who
     * wander in (or are born) count too.
     */
    public static final int VILLAGE_RADIUS = 64, GATHER_EVERY = 40;
    /** Players this close see the countdown. */
    static final int WATCH_RANGE = 112;
    /** Each hit takes ten seconds off the countdown (at most once a second). */
    public static final int HIT_PENALTY = 200;
    /** A radioactive player crouching this close draws the heat out; this long and he is cool. */
    public static final double DRAW_REACH = 3;
    public static final int DRAW_TICKS = 160;
    /** The Core a radioactive player takes on every ten ticks of drawing (64 in all, less what settles meanwhile: it runs them hot). */
    static final int DRAW_MASS = 4;
    /** Re-sent this often. */
    static final int PIECE_EVERY = 10;
    /**
     * In water or soaked (a hydrokinetic's soak), his heat builds at this pace; a telepath easing his mind from within
     * {@code OverloadGeometry.MIND_REACH}, in sight, slows it as much again. The two multiply (a quarter pace).
     */
    public static final float COOLED_PACE = .5F, CALMED_PACE = .5F;
    /** When the Eclipse is leaving: how long after the sun returns he starts to glow (20 to 80 seconds). */
    static final int AWAKEN_MIN = 400, AWAKEN_SPREAD = 1200;
    static final ResourceLocation ROOTED = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "meltdown_rooted");

    /** One meltdown under way. */
    public static final class Meltdown {
        final Villager villager;
        final ServerLevel level;
        final BlockPos bell;
        final Vec3 safe;
        final int total;
        int fuse;
        final Set<UUID> village = new LinkedHashSet<>();
        final Set<UUID> safeNow = new HashSet<>();
        /** Those of his village who died, so the count at the end can tell the dead from the merely unloaded. */
        final Set<UUID> dead = new HashSet<>();
        long warnedClose = -1000;
        EmergencyBand.Call call;
        final ServerBossEvent bar;
        long heldAt = -1000, hitAt = -1000, nextShout = -1000;
        int shouts;
        int drawn;
        boolean clearAnnounced;
        /** Part-ticks of countdown owed while something slows it (water, a telepath, slowed time). */
        float pace;
        boolean wasCooled;
        /** Who has been told what their power can do here ({@link PowerAnswers#teach}). */
        final Set<UUID> taught = new HashSet<>();
        Meltdown(Villager villager, ServerLevel level, BlockPos bell, Vec3 safe, int total, int fuse) {
            this.villager = villager; this.level = level; this.bell = bell; this.safe = safe; this.total = total; this.fuse = fuse;
            bar = new ServerBossEvent(Component.literal("Meltdown"), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_10);
            bar.setDarkenScreen(false);
        }
        public int fuse() { return fuse; }
        public int total() { return total; }
        public Vec3 safe() { return safe; }
        public BlockPos bell() { return bell; }
        public Villager villager() { return villager; }
        /** The villagers of his village now standing at the safe point. */
        public int safeCount() { return safeNow.size(); }
        public int villageSize() { return village.size(); }
        public boolean inVillage(Entity e) { return village.contains(e.getUUID()); }
        public EmergencyBand.Call call() { return call; }
    }

    private static final Map<UUID, Meltdown> MELTDOWNS = new HashMap<>();
    /** Gone off, waiting a moment to count who lived. */
    private static final List<Meltdown> ENDING = new ArrayList<>();
    /** Villagers loaded with a meltdown in their data, picked up next tick (not while their chunk is loading). */
    private static final List<Villager> RESUMING = new ArrayList<>();
    /** The Eclipse is leaving: when to wake a villager, if the roll said so. */
    private static long awakenAt = Long.MIN_VALUE;
    private static int awakenTries;
    private static EclipseTimeline.Phase lastPhase;

    private VillagerMeltdown() {}

    // ------------------------------------------------------------------
    // Asking about it, from other powers
    // ------------------------------------------------------------------

    /** Is this a villager in meltdown? */
    public static boolean critical(Entity entity) {
        Meltdown m = MELTDOWNS.get(entity.getUUID());
        return m != null && m.villager == entity;
    }

    public static Meltdown of(Entity entity) {
        Meltdown m = MELTDOWNS.get(entity.getUUID());
        return m != null && m.villager == entity ? m : null;
    }

    public static List<Meltdown> all() { return List.copyOf(MELTDOWNS.values()); }

    /** One more tick held back by something outside (a speedster's containment run). */
    public static void hold(Entity entity) {
        Meltdown m = of(entity);
        if (m != null) m.heldAt = m.level.getGameTime();
    }

    /** It is over: the heat is gone out of him, and he is only a villager again. */
    public static void defuse(Entity entity, ServerPlayer by) {
        Meltdown m = of(entity);
        if (m == null) return;
        finish(m);
        Villager v = m.villager;
        ServerLevel level = m.level;
        SetPiecePayload.send(level, Piece.RAD_EMP, v.position(), v.position().add(0, 1, 0), 9, null);
        level.playSound(null, v.blockPosition(), SoundEvents.BEACON_DEACTIVATE, SoundSource.NEUTRAL, 2.0F, 0.6F);
        level.playSound(null, v.blockPosition(), SoundEvents.VILLAGER_CELEBRATE, SoundSource.NEUTRAL, 1.0F, 1.0F);
        List<ServerPlayer> watching = watchers(m);
        List<ServerPlayer> told = EmergencyBand.sawOrHeard(watching, v.position(), Vec3.atCenterOf(m.bell));
        // Hero of the Village and Mastery come with the village's thanks (VillageMemory.record, VillageThanks).
        for (ServerPlayer p : watching) {
            if (p == by || told.contains(p)) p.sendSystemMessage(Component.literal((by != null ? by.getName().getString() : "Someone")
                    + " stopped the meltdown. Everyone lived.").withStyle(ChatFormatting.GREEN));
        }
        VillageMemory.record(level, m.bell, "a meltdown", VillageMemory.Outcome.SAVED, by, watching, m.village.size(), m.village.size());
    }

    /** How far from someone the admin tools look for a villager to wake. */
    public static final int NEAR = 64;

    /** Wakes it in the nearest grown villager within {@link #NEAR} blocks of {@code at}. Null if there is none. */
    public static Meltdown startNear(ServerLevel level, Vec3 at, int fuse) {
        Villager villager = level.getEntitiesOfClass(Villager.class, new net.minecraft.world.phys.AABB(at, at).inflate(NEAR),
                        v -> v.isAlive() && !v.isBaby() && !critical(v) && !Villagers.inStasis(v))
                .stream().min(java.util.Comparator.comparingDouble(v -> v.distanceToSqr(at))).orElse(null);
        return villager == null ? null : start(villager, fuse);
    }

    /** Ends every meltdown with nothing happening. How many there were. */
    public static int cancelAll() {
        awakenAt = Long.MIN_VALUE;
        for (Villager v : List.copyOf(RESUMING)) resume(v);
        RESUMING.clear();
        List<Meltdown> all = all();
        for (Meltdown m : all) finish(m);
        return all.size();
    }

    /** One line on the meltdowns under way, for the admin menu. */
    public static String describe() {
        List<Meltdown> all = all();
        if (all.isEmpty()) return "No meltdown under way.";
        Meltdown m = all.getFirst();
        int seconds = (m.fuse + 19) / 20;
        return "Meltdown (bell " + m.bell.getX() + ", " + m.bell.getZ() + "): " + seconds / 60 + ":" + String.format("%02d", seconds % 60)
                + " left, " + m.safeNow.size() + "/" + m.village.size() + " safe" + (all.size() > 1 ? " (+" + (all.size() - 1) + " more)" : "") + ".";
    }

    /** Ends a meltdown with nothing happening at all (for admins and tests). */
    public static void cancel(Entity entity) {
        Meltdown m = of(entity);
        if (m != null) finish(m);
    }

    // ------------------------------------------------------------------
    // Starting one
    // ------------------------------------------------------------------

    /** Wakes the power in {@code villager} now, with {@code fuse} ticks to go. Null if he can't (a baby, already going). */
    public static Meltdown start(Villager villager, int fuse) {
        if (!(villager.level() instanceof ServerLevel level) || villager.isBaby() || !villager.isAlive()
                || MELTDOWNS.containsKey(villager.getUUID())) return null;
        BlockPos bell = Villages.nearestBell(level, villager.blockPosition(), VILLAGE_RADIUS).orElse(villager.blockPosition());
        Vec3 safe = safePoint(level, bell, villager.position());
        // Far from anyone, there is time to get there (EmergencyBand.grace).
        fuse += EmergencyBand.grace(level, bell);
        Meltdown m = new Meltdown(villager, level, bell, safe, fuse, fuse);
        save(m);
        begin(m, true);
        return m;
    }

    private static void begin(Meltdown m, boolean fresh) {
        MELTDOWNS.put(m.villager.getUUID(), m);
        root(m.villager, true);
        gather(m);
        // His village stays loaded while it lasts, however far off the nearest player is.
        VillageTickets.hold(m.level, m.bell, key(m));
        m.call = EmergencyBand.call(m.level, m.bell, EmergencyBand.Trouble.MELTDOWN, words(m), m.fuse + 200);
        if (fresh) {
            Vec3 at = m.villager.position();
            m.level.playSound(null, at.x, at.y, at.z, SoundEvents.BEACON_POWER_SELECT, SoundSource.NEUTRAL, 2.0F, 0.5F);
            m.level.playSound(null, at.x, at.y, at.z, SoundEvents.VILLAGER_HURT, SoundSource.NEUTRAL, 1.2F, 0.8F);
            for (ServerPlayer p : EmergencyBand.withRadio(watchers(m)))
                p.sendSystemMessage(Component.literal("A villager has started to glow. Get his village out, or stop him.")
                        .withStyle(ChatFormatting.GOLD));
        }
    }

    /**
     * The safe point: the nearest spot to the bell that is past the edge of the village (no bed, job site or bell within
     * {@link #CLEAR_OF_VILLAGE}), out of the blast's reach from him with {@link #SAFE_MARGIN} to spare, and on open,
     * dry, natural ground (not a roof or a treetop). It looks outward ring by ring from just past the village's furthest
     * building, trying the side away from him first.
     */
    static Vec3 safePoint(ServerLevel level, BlockPos bell, Vec3 him) {
        List<BlockPos> buildings = level.getPoiManager().getInRange(poi -> poi.is(PoiTypeTags.VILLAGE), bell, VILLAGE_RADIUS,
                PoiManager.Occupancy.ANY).map(net.minecraft.world.entity.ai.village.poi.PoiRecord::getPos).toList();
        double extent = 0;
        for (BlockPos b : buildings) extent = Math.max(extent, Math.sqrt(Math.pow(b.getX() - bell.getX(), 2) + Math.pow(b.getZ() - bell.getZ(), 2)));
        Vec3 away = Vec3.atCenterOf(bell).subtract(him).multiply(1, 0, 1);
        double start = away.lengthSqr() < 1 ? 0 : Math.atan2(away.z, away.x);
        Vec3 dryFallback = null, first = null;
        for (int ring = 0; ring < 18; ring++) {
            double d = Math.max(extent + CLEAR_OF_VILLAGE, SAFE_NEAREST) + ring * 6;
            for (int i = 0; i < 16; i++) {
                double a = start + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * Math.PI / 8;
                int x = bell.getX() + (int) Math.round(Math.cos(a) * d), z = bell.getZ() + (int) Math.round(Math.sin(a) * d);
                int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                Vec3 at = new Vec3(x + 0.5, y, z + 0.5);
                if (first == null) first = at;
                BlockPos foot = new BlockPos(x, y, z);
                if (!level.getFluidState(foot.below()).isEmpty() || !level.getFluidState(foot).isEmpty()) continue;
                boolean clearOfBlast = at.subtract(him).horizontalDistanceSqr() >= (double) SAFE_DISTANCE * SAFE_DISTANCE;
                if (clearOfBlast && dryFallback == null) dryFallback = at;
                if (!clearOfBlast || !natural(level.getBlockState(foot.below()))) continue;
                boolean inVillage = false;
                for (BlockPos b : buildings)
                    if (b.distSqr(foot) <= (double) CLEAR_OF_VILLAGE * CLEAR_OF_VILLAGE) { inVillage = true; break; }
                if (!inVillage) return at;
            }
        }
        return dryFallback != null ? dryFallback : first;
    }

    /** Open ground: earth, sand, gravel, stone or snow, not a roof, a path or a treetop. */
    private static boolean natural(net.minecraft.world.level.block.state.BlockState ground) {
        return ground.is(net.minecraft.tags.BlockTags.DIRT) || ground.is(net.minecraft.tags.BlockTags.SAND)
                || ground.is(net.minecraft.world.level.block.Blocks.GRAVEL) || ground.is(net.minecraft.tags.BlockTags.BASE_STONE_OVERWORLD)
                || ground.is(net.minecraft.world.level.block.Blocks.SNOW_BLOCK) || ground.is(net.minecraft.tags.BlockTags.TERRACOTTA);
    }

    /** Adds to his village everyone who belongs to it now; nobody is ever taken off, so the count never shrinks. */
    static void gather(Meltdown m) {
        double reach = VILLAGE_RADIUS + 48;
        for (Villager v : m.level.getEntitiesOfClass(Villager.class, new net.minecraft.world.phys.AABB(m.bell).inflate(reach, 64, reach),
                v -> v != m.villager && v.isAlive()))
            if (!m.village.contains(v.getUUID()) && belongs(m, v)) m.village.add(v.getUUID());
    }

    private static final List<net.minecraft.world.entity.ai.memory.MemoryModuleType<net.minecraft.core.GlobalPos>> PLACES = List.of(
            net.minecraft.world.entity.ai.memory.MemoryModuleType.HOME, net.minecraft.world.entity.ai.memory.MemoryModuleType.JOB_SITE,
            net.minecraft.world.entity.ai.memory.MemoryModuleType.POTENTIAL_JOB_SITE, net.minecraft.world.entity.ai.memory.MemoryModuleType.MEETING_POINT);

    /** Near the bell, in the blast's reach of him, or living, working or meeting in the village. */
    static boolean belongs(Meltdown m, Villager v) {
        if (Villagers.inStasis(v)) return false;
        if (v.blockPosition().distSqr(m.bell) <= (long) VILLAGE_RADIUS * VILLAGE_RADIUS) return true;
        double blast = NuclearFallout.RADIUS + 8;
        if (v.distanceToSqr(m.villager) <= blast * blast) return true;
        var brain = v.getBrain();
        for (var place : PLACES) {
            // Check before fetching: fetching a memory a brain doesn't register throws.
            if (!brain.hasMemoryValue(place)) continue;
            net.minecraft.core.GlobalPos at = brain.getMemory(place).orElse(null);
            if (at != null && at.dimension() == m.level.dimension() && at.pos().distSqr(m.bell) <= (long) VILLAGE_RADIUS * VILLAGE_RADIUS)
                return true;
        }
        return false;
    }

    // ------------------------------------------------------------------
    // Running it
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        for (Villager v : List.copyOf(RESUMING)) resume(v);
        RESUMING.clear();
        eclipse(server);
        for (Meltdown m : List.copyOf(MELTDOWNS.values())) if (m.level.getServer() == server) tick(m);
    }

    static void tick(Meltdown m) {
        Villager v = m.villager;
        if (v.isRemoved()) {
            // Unloaded or gone to another dimension: his data carries the countdown, and it resumes when he is back.
            if (v.isAlive()) pause(m);
            return;
        }
        // A dampener switches his gift off, and with it the heat (Trello, December 2026: a Nullifier round did nothing).
        if (com.jayptucker.heroesevolved.dampener.Dampening.dampened(v)) {
            defuse(v, com.jayptucker.heroesevolved.dampener.Dampening.struckBy(v));
            return;
        }
        long now = m.level.getGameTime();
        boolean frozen = CryoService.isFrozen(v) || TimeStopService.isStopped(v);
        boolean held = m.heldAt == now || m.heldAt == now - 1;
        boolean drawing = draw(m, now);
        boolean cooled = cooled(v);
        ServerPlayer mind = mind(m);
        if (!frozen && !held && !drawing) {
            m.pace += (cooled ? COOLED_PACE : 1) * (mind != null ? CALMED_PACE : 1) * slowed(v);
            while (m.pace >= 1) { m.fuse--; m.pace -= 1; }
        }
        if (cooled && !m.wasCooled)
            for (ServerPlayer p : EmergencyBand.sawOrHeard(watchers(m), v.position(), Vec3.atCenterOf(m.bell)))
                p.displayClientMessage(Component.literal("The water is cooling him. His heat builds at half the pace.")
                        .withStyle(ChatFormatting.AQUA), true);
        m.wasCooled = cooled;
        if (mind != null && now % 20 == 0)
            mind.displayClientMessage(Component.literal("Easing his mind. His heat builds at half the pace.").withStyle(ChatFormatting.LIGHT_PURPLE), true);
        if (m.drawn >= DRAW_TICKS) {
            defuse(v, drawer(m));
            return;
        }
        if (m.fuse <= 0) {
            detonate(m);
            return;
        }
        float progress = 1 - m.fuse / (float) m.total;
        // Shock waves, the lethal heat round him and the ground coming apart, worse the less time is left.
        MeltdownField.tick(v, progress, frozen || held || drawing);
        if (now % GATHER_EVERY == 0) gather(m);
        if (now % 20 == 0 && now - m.warnedClose > 100
                && m.safe.subtract(v.position()).horizontalDistanceSqr() < (double) (NuclearFallout.RADIUS + 2) * (NuclearFallout.RADIUS + 2)) {
            m.warnedClose = now;
            for (ServerPlayer p : EmergencyBand.sawOrHeard(watchers(m), v.position(), m.safe))
                p.displayClientMessage(Component.literal("He's too close to the safe point! Nobody there is safe while he is.")
                        .withStyle(ChatFormatting.RED), true);
        }
        if (now % PIECE_EVERY == 0) {
            save(m);
            // Scale carries how far gone he is, (+2) whether something is holding the heat in right now, (+4) whether water
            // is cooling him and (+8) whether a telepath is easing his mind.
            SetPiecePayload.send(m.level, Piece.VILLAGE_MELTDOWN, v.position(), v.position().add(0, 1, 0),
                    progress + (frozen || held || drawing ? 2 : 0) + (cooled ? 4 : 0) + (mind != null ? 8 : 0), v);
            SetPiecePayload.send(m.level, Piece.VILLAGE_SAFE, m.safe, m.safe.add(0, 1, 0), SAFE_RADIUS, null);
            tally(m);
        }
        if (now % 5 == 0) flee(m, now);
        if (now % 20 == 0) {
            m.call.say(words(m));
            bar(m, progress);
        }
        // It builds: a hum that climbs, and in the last ten seconds the ground shakes.
        int every = m.fuse < 200 ? 10 : 30;
        if (now % every == 0)
            m.level.playSound(null, v.getX(), v.getY(), v.getZ(), SoundEvents.BEACON_AMBIENT, SoundSource.NEUTRAL, 1.5F + progress, 0.5F + 1.3F * progress);
        if (m.fuse < 200 && now % 5 == 0) CameraShakePayload.sendAround(m.level, v.position(), 32, 0.2F + 0.8F * (1 - m.fuse / 200F), 6);
        if (!m.clearAnnounced && v.blockPosition().distSqr(m.bell) > (long) clearDistance() * clearDistance()) {
            m.clearAnnounced = true;
            for (ServerPlayer p : EmergencyBand.sawOrHeard(watchers(m), v.position(), Vec3.atCenterOf(m.bell)))
                p.displayClientMessage(Component.literal("He's clear of the village.").withStyle(ChatFormatting.GREEN), true);
        }
    }

    /** In water, or soaked through (a hydrokinetic's soak, {@code HydroService.soaked}). */
    static boolean cooled(Villager v) {
        return v.isInWater() || com.jayptucker.heroesevolved.hydro.HydroService.soaked(v);
    }

    /**
     * The share of a tick that passes for {@code e}: 1, or less inside slowed time (Space-Time's Between Seconds), which
     * runs a countdown as slowly as it runs the creature (December 2026). Stopped time is a hold, asked separately.
     */
    public static float slowed(Entity e) {
        return 1F / Math.max(1, com.jayptucker.heroesevolved.time.TimeSlowService.mobInterval(e));
    }

    /** The nearest telepath easing his mind: within {@code OverloadGeometry.MIND_REACH} and able to see him. */
    static ServerPlayer mind(Meltdown m) {
        double reach = com.jayptucker.heroesevolved.village.overload.OverloadGeometry.MIND_REACH;
        ServerPlayer best = null;
        double bestD = reach * reach;
        for (ServerPlayer p : m.level.players()) {
            if (!p.isAlive() || p.isSpectator()) continue;
            double d = p.distanceToSqr(m.villager);
            if (d > bestD || !com.jayptucker.heroesevolved.village.overload.Overloads.holds(p, ModAbilities.TELEPATHY_ID)
                    || !p.hasLineOfSight(m.villager)) continue;
            bestD = d;
            best = p;
        }
        return best;
    }

    /** Far enough from the bell that the blast can't reach the village's middle. */
    static int clearDistance() { return NuclearFallout.RADIUS + VILLAGE_RADIUS / 2 + 4; }

    /** Radioactive players crouching beside him draw the heat into themselves. True while one is. */
    private static boolean draw(Meltdown m, long now) {
        ServerPlayer p = drawer(m);
        if (p == null) return false;
        m.drawn++;
        if (now % 10 == 0) {
            RadiationService.addMass(p, DRAW_MASS);
            p.displayClientMessage(Component.literal("Drawing his heat into you  " + Math.round(100F * m.drawn / DRAW_TICKS) + "%")
                    .withStyle(ChatFormatting.YELLOW), true);
            m.level.playSound(null, p.blockPosition(), SoundEvents.BEACON_AMBIENT, SoundSource.PLAYERS, 1.0F, 1.8F);
        }
        return true;
    }

    private static ServerPlayer drawer(Meltdown m) {
        for (ServerPlayer p : m.level.players())
            if (p.isCrouching() && p.isAlive() && !p.isSpectator() && p.distanceToSqr(m.villager) <= DRAW_REACH * DRAW_REACH
                    && radioactive(p) && !RadiationService.critical(p)) return p;
        return null;
    }

    /** The one question for "has this power" ({@code FightingStyles.hasPower}, through {@code Overloads.holds}). */
    private static boolean radioactive(ServerPlayer p) {
        return com.jayptucker.heroesevolved.village.overload.Overloads.holds(p, ModAbilities.RADIATION_ID);
    }

    /** Who of his village is at the safe point now. Those who get there stay huddled there until it is over. */
    /** Villagers this close to him scream and run. */
    public static final double FLEE_RANGE = 20;
    /** A shout every this many ticks, from someone running near a player; it hangs over them this long. */
    static final int SHOUT_EVERY = 26, SHOUT_TICKS = 50;
    /** What they shout as they run. The first is always the first line. */
    static final String[] SHOUTS = {"It's happening again!", "The prophecy was true!!", "He's glowing like the sun!",
            "Run! Get away from him!", "Not again! Not again!", "The eclipse did this to him!", "Where are my children?!",
            "Don't look at the light!", "Make for the green light!", "Somebody help us!", "The sky warned us!", "Keep running!"};
    /**
     * Everyone near him runs, the way Odessa's crowd ran from the light: away from him at a sprint, shouting, with
     * screams riding the runners on the client ({@code PanicSounds.village}). Anyone asleep wakes to it. Those already
     * safe or being carried stay where they are.
     */
    private static void flee(Meltdown m, long now) {
        Villager him = m.villager;
        List<Villager> running = new ArrayList<>();
        for (Villager v : m.level.getEntitiesOfClass(Villager.class, him.getBoundingBox().inflate(FLEE_RANGE),
                v -> v != him && v.isAlive() && !Villagers.inStasis(v) && !m.safeNow.contains(v.getUUID()) && !EntityCarryService.isBeingCarried(v)
                        && v.distanceToSqr(him) <= FLEE_RANGE * FLEE_RANGE)) {
            Shouts.runFrom(v, him.position(), FLEE_RANGE + 8);
            running.add(v);
        }
        if (now >= m.nextShout && !running.isEmpty()) {
            List<Villager> heard = running.stream().filter(v -> m.level.players().stream()
                    .anyMatch(p -> !p.isSpectator() && p.distanceToSqr(v) <= 32 * 32)).toList();
            if (!heard.isEmpty()) {
                Villager who = heard.get(m.level.random.nextInt(heard.size()));
                Shouts.say(m.level, who, m.shouts++ == 0 ? SHOUTS[0] : SHOUTS[1 + m.level.random.nextInt(SHOUTS.length - 1)], SHOUT_TICKS);
            }
            m.nextShout = now + SHOUT_EVERY;
        }
    }

    /** The words being shouted right now, and by whom (for tests). */
    public static List<String> shouting(Entity speaker) { return Shouts.shouting(speaker); }

    /**
     * Who of his village is at the safe point now. Those who get there stay huddled there until it is over. Everyone of
     * his village still in danger glows, so players can find the ones hiding in houses or wandering off.
     */
    private static void tally(Meltdown m) {
        Set<UUID> was = Set.copyOf(m.safeNow);
        m.safeNow.clear();
        for (Villager v : m.level.getEntitiesOfClass(Villager.class, new net.minecraft.world.phys.AABB(BlockPos.containing(m.safe)).inflate(SAFE_RADIUS + 1, 8, SAFE_RADIUS + 1),
                v -> m.village.contains(v.getUUID()) && v.isAlive() && !EntityCarryService.isBeingCarried(v) && safe(m, v))) {
            m.safeNow.add(v.getUUID());
            if (!was.contains(v.getUUID())) {
                root(v, true);
                v.removeEffect(MobEffects.GLOWING);
                m.level.playSound(null, v.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1.0F, 1.0F);
                m.level.playSound(null, v.blockPosition(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.NEUTRAL, 1.0F, 1.2F);
            }
        }
        for (UUID id : m.village)
            if (!m.safeNow.contains(id) && m.level.getEntity(id) instanceof Villager v && v.isAlive())
                v.addEffect(new MobEffectInstance(MobEffects.GLOWING, PIECE_EVERY * 3, 0, false, false, false));
    }

    /** At the safe point, and the safe point out of his reach (someone may have carried him toward it). */
    public static boolean safe(Meltdown m, Entity e) {
        double clear = NuclearFallout.RADIUS + 2;
        return e.position().subtract(m.safe).horizontalDistanceSqr() <= SAFE_RADIUS * SAFE_RADIUS && Math.abs(e.getY() - m.safe.y) < 8
                && e.position().subtract(m.villager.position()).horizontalDistanceSqr() > clear * clear;
    }

    private static void bar(Meltdown m, float progress) {
        int seconds = (m.fuse + 19) / 20;
        m.bar.setName(Component.literal("Meltdown  " + seconds / 60 + ":" + String.format("%02d", seconds % 60)
                + "     Safe " + m.safeNow.size() + "/" + m.village.size()));
        m.bar.setProgress(Mth.clamp(1 - progress, 0, 1));
        m.bar.setColor(m.fuse < 200 ? BossEvent.BossBarColor.RED : BossEvent.BossBarColor.YELLOW);
        Set<ServerPlayer> near = new HashSet<>(watchers(m));
        for (ServerPlayer p : List.copyOf(m.bar.getPlayers())) if (!near.contains(p)) m.bar.removePlayer(p);
        for (ServerPlayer p : near) m.bar.addPlayer(p);
        // What their own power can do here, once, to those with a radio or in sight of it.
        for (ServerPlayer p : EmergencyBand.sawOrHeard(List.copyOf(near), m.villager.position(), Vec3.atCenterOf(m.bell)))
            PowerAnswers.teach(p, EmergencyBand.Trouble.MELTDOWN, m.taught);
    }

    private static Component words(Meltdown m) {
        int seconds = (m.fuse + 19) / 20;
        return Component.literal("Mayday! One of us is glowing like the sun. Get us out! " + seconds / 60 + ":" + String.format("%02d", seconds % 60));
    }

    /** Players near his village or near him. */
    static List<ServerPlayer> watchers(Meltdown m) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer p : m.level.players())
            if (!p.isSpectator() && (p.blockPosition().distSqr(m.bell) <= (long) WATCH_RANGE * WATCH_RANGE
                    || p.distanceToSqr(m.villager) <= WATCH_RANGE * WATCH_RANGE)) out.add(p);
        return out;
    }

    /**
     * Time's up: he goes off where he is, a nuclear blast as big and as loud as a radioactive player's Critical Mass, and
     * he burns away in it. Whoever of his village is alive afterwards made it.
     */
    static void detonate(Meltdown m) {
        Villager v = m.villager;
        List<ServerPlayer> watching = watchers(m);
        finish(m);
        ENDING.add(m);
        if (EntityCarryService.isBeingCarried(v)) EntityCarryService.releaseEntity(v);
        RadiationDeaths.mark(v);
        RadiationService.nuclearBlast(v, false);
        if (v.isAlive()) v.kill();
        m.level.getServer().tell(new net.minecraft.server.TickTask(m.level.getServer().getTickCount() + 10, () -> result(m, watching)));
    }

    /** Alive afterwards: not seen dying, and either alive where they stand or off in an unloaded chunk. */
    static int survivors(Meltdown m) {
        int alive = 0;
        for (UUID id : m.village) {
            if (m.dead.contains(id)) continue;
            Entity e = m.level.getEntity(id);
            if (e == null || e instanceof Villager v && v.isAlive()) alive++;
        }
        return alive;
    }

    private static void result(Meltdown m, List<ServerPlayer> watching) {
        ENDING.remove(m);
        int alive = survivors(m);
        boolean everyone = alive == m.village.size();
        VillageMemory.record(m.level, m.bell, "a meltdown", m.village.size() > 0 && alive == 0 ? VillageMemory.Outcome.FALLEN
                : everyone ? VillageMemory.Outcome.SAVED : VillageMemory.Outcome.HIT, null, watching, alive, m.village.size());
        List<ServerPlayer> told = EmergencyBand.sawOrHeard(watching, m.villager.position(), Vec3.atCenterOf(m.bell));
        for (ServerPlayer p : watching) {
            if (p.isRemoved()) continue;
            if (told.contains(p)) p.sendSystemMessage(Component.literal(everyone ? "He's gone, but his village got out. All " + m.village.size() + " of them."
                    : alive + " of " + m.village.size() + " got out.").withStyle(everyone ? ChatFormatting.GREEN : ChatFormatting.GOLD));
        }
    }

    /** It is over, either way: everything it set going stops. */
    private static void finish(Meltdown m) {
        MELTDOWNS.remove(m.villager.getUUID());
        m.villager.getPersistentData().remove(TAG);
        root(m.villager, false);
        MeltdownField.end(m.villager);
        for (UUID id : m.village) if (m.level.getEntity(id) instanceof Villager v) { root(v, false); v.removeEffect(MobEffects.GLOWING); }
        if (m.call != null) EmergencyBand.end(m.call);
        VillageTickets.release(key(m));
        m.bar.removeAllPlayers();
    }

    /** Off the map for now (unloaded): stop the call and the bar; his data still has the countdown. */
    private static void pause(Meltdown m) {
        MELTDOWNS.remove(m.villager.getUUID());
        if (m.call != null) EmergencyBand.end(m.call);
        VillageTickets.release(key(m));
        m.bar.removeAllPlayers();
    }

    private static String key(Meltdown m) { return "meltdown:" + m.villager.getUUID(); }

    /** He can't walk away from it; villagers who reach safety stay huddled there. */
    private static void root(Villager v, boolean on) {
        AttributeInstance speed = v.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) return;
        if (on) speed.addOrUpdateTransientModifier(new AttributeModifier(ROOTED, -1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        else speed.removeModifier(ROOTED);
    }

    // ------------------------------------------------------------------
    // Keeping it through unloading and restarts
    // ------------------------------------------------------------------

    private static void save(Meltdown m) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("fuse", m.fuse);
        tag.putInt("total", m.total);
        tag.putLong("bell", m.bell.asLong());
        tag.putDouble("safeX", m.safe.x);
        tag.putDouble("safeY", m.safe.y);
        tag.putDouble("safeZ", m.safe.z);
        net.minecraft.nbt.ListTag village = new net.minecraft.nbt.ListTag();
        for (UUID id : m.village) village.add(net.minecraft.nbt.NbtUtils.createUUID(id));
        tag.put("village", village);
        m.villager.getPersistentData().put(TAG, tag);
    }

    @SubscribeEvent
    public static void joined(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof Villager v && v.getPersistentData().contains(TAG))
            RESUMING.add(v);
    }

    private static void resume(Villager v) {
        if (v.isRemoved() || !v.isAlive() || MELTDOWNS.containsKey(v.getUUID()) || !(v.level() instanceof ServerLevel level)) return;
        CompoundTag tag = v.getPersistentData().getCompound(TAG);
        int total = Math.max(1, tag.getInt("total"));
        Meltdown m = new Meltdown(v, level, BlockPos.of(tag.getLong("bell")),
                new Vec3(tag.getDouble("safeX"), tag.getDouble("safeY"), tag.getDouble("safeZ")), total, Math.max(1, tag.getInt("fuse")));
        // His village as it was counted before he unloaded, so those already carried far off still count.
        for (net.minecraft.nbt.Tag id : tag.getList("village", net.minecraft.nbt.Tag.TAG_INT_ARRAY))
            m.village.add(net.minecraft.nbt.NbtUtils.loadUUID(id));
        begin(m, false);
    }

    // ------------------------------------------------------------------
    // Hurting him; his death
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void hurt(LivingIncomingDamageEvent event) {
        Meltdown m = of(event.getEntity());
        if (m == null || event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        event.setCanceled(true);
        // Cold is how a cryokinetic holds him back, not a blow; nor is a Nullifier's round, which switches his gift off.
        if (CryoService.isApplyingColdDamage() || event.getSource().is(DamageTypeTags.IS_FREEZING)
                || com.jayptucker.heroesevolved.weapons.PowerWeapons.isDampenerRound(event.getSource().getDirectEntity())) return;
        long now = m.level.getGameTime();
        if (now - m.hitAt < 20 || !(event.getSource().getEntity() instanceof LivingEntity)) return;
        m.hitAt = now;
        m.fuse = Math.max(1, m.fuse - HIT_PENALTY);
        m.level.playSound(null, m.villager.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.NEUTRAL, 1.5F, 1.6F);
        if (event.getSource().getEntity() instanceof ServerPlayer p)
            p.displayClientMessage(Component.literal("Hurting him only makes him hotter.").withStyle(ChatFormatting.RED), true);
    }

    @SubscribeEvent
    public static void died(LivingDeathEvent event) {
        Meltdown m = of(event.getEntity());
        if (m != null) { detonate(m); return; }
        UUID id = event.getEntity().getUUID();
        for (Meltdown x : MELTDOWNS.values()) if (x.village.contains(id)) x.dead.add(id);
        for (Meltdown x : ENDING) if (x.village.contains(id)) x.dead.add(id);
    }

    // ------------------------------------------------------------------
    // The Eclipse wakes it
    // ------------------------------------------------------------------

    /** As the Eclipse leaves, roll once; if it hits, a villager near a player wakes a little after the sun returns. */
    private static void eclipse(MinecraftServer server) {
        EclipseTimeline.Phase phase = EclipseService.phase(server);
        long now = server.overworld().getGameTime();
        boolean on = com.jayptucker.heroesevolved.events.WorldEvent.MELTDOWN.on(server.overworld());
        if (!on) awakenAt = Long.MIN_VALUE;
        if (phase != lastPhase) {
            if (on && phase == EclipseTimeline.Phase.DEPARTURE && server.overworld().random.nextDouble()
                    < HeroesEvolvedConfig.COMMON.villagerMeltdownChance.get()) {
                awakenAt = now + AWAKEN_MIN + server.overworld().random.nextInt(AWAKEN_SPREAD);
                awakenTries = 0;
            }
            lastPhase = phase;
        }
        if (awakenAt == Long.MIN_VALUE || now < awakenAt) return;
        // A village anywhere within reach of a player (it calls for help and stays loaded); failing that, one beside them.
        if (VillageIncidents.request(server, VillageIncidents.Kind.MELTDOWN) || awaken(server) != null || ++awakenTries >= 12)
            awakenAt = Long.MIN_VALUE;
        else awakenAt = now + 200;
    }

    /** A grown villager near a village's bell and a player, if there is one. */
    public static Meltdown awaken(MinecraftServer server) {
        ServerLevel level = server.overworld();
        List<ServerPlayer> players = new ArrayList<>(level.players());
        java.util.Collections.shuffle(players, new java.util.Random(level.random.nextLong()));
        for (ServerPlayer p : players) {
            if (p.isSpectator() || com.jayptucker.heroesevolved.events.Afk.away(p)) continue;
            List<Villager> near = level.getEntitiesOfClass(Villager.class, p.getBoundingBox().inflate(96),
                    v -> v.isAlive() && !v.isBaby() && !critical(v) && !Villagers.inStasis(v) && Villages.nearestBell(level, v.blockPosition(), VILLAGE_RADIUS).isPresent());
            if (near.isEmpty()) continue;
            Meltdown m = start(near.get(level.random.nextInt(near.size())), HeroesEvolvedConfig.COMMON.villagerMeltdownFuseTicks.get());
            if (m != null) return m;
        }
        return null;
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) { clear(); }

    /** Forgets every meltdown without ending any (their villagers keep their countdowns). */
    public static void clear() {
        for (Meltdown m : List.copyOf(MELTDOWNS.values())) pause(m);
        MELTDOWNS.clear();
        ENDING.clear();
        RESUMING.clear();
        Shouts.clear();
        awakenAt = Long.MIN_VALUE;
        lastPhase = null;
    }
}
