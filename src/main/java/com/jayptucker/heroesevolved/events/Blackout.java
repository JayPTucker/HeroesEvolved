package com.jayptucker.heroesevolved.events;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.ability.data.AbilityStatus;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.village.Shouts;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static com.jayptucker.heroesevolved.events.BlackoutGeometry.BELL_REACH;
import static com.jayptucker.heroesevolved.events.BlackoutGeometry.COUNT_REACH;
import static com.jayptucker.heroesevolved.events.BlackoutGeometry.FAR;
import static com.jayptucker.heroesevolved.events.BlackoutGeometry.FIRST_WAVE;
import static com.jayptucker.heroesevolved.events.BlackoutGeometry.MOST;
import static com.jayptucker.heroesevolved.events.BlackoutGeometry.NEAR;
import static com.jayptucker.heroesevolved.events.BlackoutGeometry.RISE_TICKS;
import static com.jayptucker.heroesevolved.events.BlackoutGeometry.WAVE_EVERY;

/**
 * Totality is a blackout (December 2026). When the moon covers the sun every power on Earth falls silent, and for those
 * minutes the dark has things in it.
 * <ul>
 *   <li>Every village bell near a player rings and its people go inside (vanilla's bell: they hide), and the bells ring
 *       again before each wave.</li>
 *   <li>Waves climb out of the ground near everyone out under the sky: the ground cracks open for
 *       {@link BlackoutGeometry#RISE_TICKS} first ({@code BLACKOUT_RISE}), then a zombie, husk, skeleton, spider or
 *       creeper pulls itself out and comes for them. More on harder difficulties and as the dark goes on, never more than
 *       {@link BlackoutGeometry#MOST} round anyone; none on Peaceful, with mob spawning off, or for anyone under a roof.</li>
 *   <li>With no sun nothing undead burns ({@code mixin/SunlessBurnMixin} asks {@link #sunGone}).</li>
 *   <li>The Company comes for the hunted in the dark: totality counts as night for a raid ({@code CompanyOps.dark}).</li>
 *   <li>When the light comes back (departure, or the eclipse ended), the undead the dark brought catch fire and the rest
 *       sink back into the ground ({@code BLACKOUT_SINK}); and every power comes back at once, a surge of light from
 *       everyone who has one ({@code BLACKOUT_SURGE}) and a full stamina bar.</li>
 * </ul>
 * Powers are silent the whole time, so this is the one fight a hero has without theirs: guns, blades, walls and
 * each other.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Blackout {
    /** On everything the dark brought. */
    public static final String TAG = HeroesEvolved.MOD_ID + "_blackout";

    private record Rising(ServerLevel level, BlockPos at, EntityType<? extends Mob> type, ServerPlayer target, long due) {}

    private static final List<Rising> RISING = new ArrayList<>();
    /** What the dark brought that is still about (pruned as they go). */
    private static final Set<Mob> LIVE = new HashSet<>();
    /** The dark's things loaded from disk after the light came back: unmade on the next tick. */
    private static final Set<Mob> STRAYS = new HashSet<>();
    private static boolean dark;
    /** An admin called this totality's blackout off: no more waves until the light is back. */
    private static boolean calledOff;
    private static long nextWave = -1000;
    private static int wave;

    private Blackout() {}

    /** Is the blackout on (totality has fallen and the light hasn't come back)? */
    public static boolean dark() { return dark; }

    /** How many cracks are opening now. */
    public static int rising() { return RISING.size(); }

    /** How many of the dark's things are about. */
    public static int live() {
        LIVE.removeIf(Mob::isRemoved);
        return LIVE.size();
    }

    /** A line for admins. */
    public static String describe() {
        return (dark ? "Blackout on, wave " + wave + ". " : "No blackout. ") + live() + " of the dark's things about, "
                + rising() + " climbing out.";
    }

    /** No sun to burn in: totality over the overworld. */
    public static boolean sunGone(Level level) {
        return level instanceof ServerLevel s && s.dimension() == Level.OVERWORLD && EclipseService.isTotality(s.getServer());
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        ServerLevel overworld = server.overworld();
        long now = overworld.getGameTime();
        boolean totality = EclipseService.isTotality(server) && WorldEvent.BLACKOUT.on(overworld);
        if (totality && !dark && !calledOff) fall(server);
        else if (!totality && (dark || calledOff)) {
            calledOff = false;
            lightReturns(server);
        }
        if (dark && now >= nextWave) {
            nextWave = now + WAVE_EVERY;
            wave(overworld);
        }
        if (!RISING.isEmpty())
            for (Rising r : List.copyOf(RISING))
                if (r.level.getServer() == server && r.level.getGameTime() >= r.due) {
                    RISING.remove(r);
                    emerge(r);
                }
        if (!STRAYS.isEmpty() && !totality)
            for (Mob m : List.copyOf(STRAYS))
                if (m.getServer() == server) {
                    STRAYS.remove(m);
                    if (!m.isRemoved() && m.level() instanceof ServerLevel level) unmake(level, m);
                }
        if (dark && now % 20 == 0) hunt(server);
    }

    /** The sun goes: bells, a line, the first wave on its way. */
    static void fall(MinecraftServer server) {
        dark = true;
        wave = 0;
        ServerLevel level = server.overworld();
        nextWave = level.getGameTime() + FIRST_WAVE;
        ringBells(level, true);
        Component line = Component.literal("Bells are ringing. Something is moving out in the dark: get under a roof, or stand together.")
                .withStyle(ChatFormatting.DARK_PURPLE);
        for (ServerPlayer p : level.players()) if (!p.isSpectator()) p.sendSystemMessage(line);
        HeroesEvolved.LOGGER.info("Totality: the blackout begins");
    }

    /**
     * Rings every village bell within {@link BlackoutGeometry#BELL_REACH} of a player (its people go inside); with
     * {@code shout}, someone by each bell calls everyone in. How many rang.
     */
    public static int ringBells(ServerLevel level, boolean shout) {
        Set<BlockPos> bells = new HashSet<>();
        for (ServerPlayer p : level.players())
            if (!p.isSpectator())
                level.getPoiManager().findAll(poi -> poi.is(PoiTypes.MEETING), pos -> com.jayptucker.heroesevolved.village.Villages.townBell(level, pos), p.blockPosition(), BELL_REACH,
                        PoiManager.Occupancy.ANY).forEach(b -> bells.add(b.immutable()));
        int rung = 0;
        for (BlockPos b : bells) {
            if (!level.isPositionEntityTicking(b)) continue;
            BlockState state = level.getBlockState(b);
            if (!(state.getBlock() instanceof BellBlock bell) || !bell.attemptToRing(level, b, null)) continue;
            rung++;
            if (!shout) continue;
            level.getEntitiesOfClass(Villager.class, new AABB(b).inflate(24), v -> v.isAlive() && !v.isBaby()).stream()
                    .min(Comparator.comparingDouble(v -> v.distanceToSqr(Vec3.atCenterOf(b))))
                    .ifPresent(v -> Shouts.say(level, v, "The sun's gone! Everyone inside!", 80));
        }
        return rung;
    }

    /** A wave: the bells, then cracks opening near everyone out under the sky. How many are coming. */
    public static int wave(ServerLevel level) {
        if (level.getDifficulty() == Difficulty.PEACEFUL || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return 0;
        int per = perWave(level.getDifficulty(), wave++);
        ringBells(level, false);
        int sent = 0;
        for (ServerPlayer p : List.copyOf(level.players())) if (exposed(p)) sent += send(level, p, per);
        return sent;
    }

    /** How many come for each player in wave {@code wave} (from 0): one more every third wave. */
    public static int perWave(Difficulty difficulty, int wave) {
        int base = switch (difficulty) {
            case PEACEFUL -> 0;
            case EASY -> 1;
            case NORMAL -> 2;
            case HARD -> 3;
        };
        return base == 0 ? 0 : base + wave / 3;
    }

    /**
     * Out under the dark: alive, playing, in the overworld, with no roof over their head ({@link #roofed}).
     */
    public static boolean exposed(ServerPlayer p) {
        if (!p.isAlive() || p.isCreative() || p.isSpectator() || p.level().dimension() != Level.OVERWORLD) return false;
        return !roofed(p.level(), BlockPos.containing(p.getEyePosition()));
    }

    /**
     * Whether something that shuts out the sky stands over {@code eye}: read from the blocks themselves, not the sky
     * light (which lags a block placed or broken) or the motion heightmap (which counts glass and barriers as roofs).
     */
    public static boolean roofed(Level level, BlockPos eye) {
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, eye.getX(), eye.getZ());
        BlockPos.MutableBlockPos at = eye.mutable();
        for (int y = eye.getY() + 1; y < top; y++) {
            at.setY(y);
            BlockState state = level.getBlockState(at);
            if (!state.isAir() && !state.propagatesSkylightDown(level, at)) return true;
        }
        return false;
    }

    /** Up to {@code n} come for {@code p}, as room allows. How many. */
    public static int send(ServerLevel level, ServerPlayer p, int n) {
        int room = Math.min(n, MOST - near(level, p.position()));
        int sent = 0;
        for (int i = 0; i < room; i++) {
            BlockPos at = spot(level, p.position());
            if (at == null) break;
            rise(level, at, pick(level.random), p);
            sent++;
        }
        return sent;
    }

    /** The dark's things, and cracks opening, within {@link BlackoutGeometry#COUNT_REACH} of {@code at}. */
    static int near(ServerLevel level, Vec3 at) {
        double reach = (double) COUNT_REACH * COUNT_REACH;
        int n = 0;
        for (Mob m : LIVE) if (m.isAlive() && m.level() == level && m.distanceToSqr(at) <= reach) n++;
        for (Rising r : RISING) if (r.level == level && r.at.distToCenterSqr(at) <= reach) n++;
        return n;
    }

    /**
     * Open ground {@link BlackoutGeometry#NEAR} to {@link BlackoutGeometry#FAR} blocks from {@code from}: the top of
     * a loaded column, solid and dry underfoot, two clear blocks, not far above or below them, and not on another crack.
     */
    public static BlockPos spot(ServerLevel level, Vec3 from) {
        RandomSource random = level.random;
        for (int tries = 0; tries < 16; tries++) {
            double ang = random.nextDouble() * Math.PI * 2, d = NEAR + random.nextDouble() * (FAR - NEAR);
            int x = Mth.floor(from.x + Math.cos(ang) * d), z = Mth.floor(from.z + Math.sin(ang) * d);
            if (!level.isPositionEntityTicking(BlockPos.containing(x, from.y, z))) continue;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            if (Math.abs(y - from.y) > 10) continue;
            BlockPos at = new BlockPos(x, y, z), under = at.below();
            BlockState ground = level.getBlockState(under);
            if (!ground.getFluidState().isEmpty() || !ground.isFaceSturdy(level, under, Direction.UP)) continue;
            if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty() || !level.getFluidState(at).isEmpty()
                    || !level.getBlockState(at.above()).getCollisionShape(level, at.above()).isEmpty()) continue;
            boolean taken = false;
            for (Rising r : RISING) if (r.level == level && r.at.distSqr(at) < 9) { taken = true; break; }
            if (!taken) return at;
        }
        return null;
    }

    /** What climbs out: mostly the walking dead, then spiders, skeletons, the odd creeper. */
    static EntityType<? extends Mob> pick(RandomSource random) {
        int i = random.nextInt(12);
        return i < 4 ? EntityType.ZOMBIE : i < 6 ? EntityType.HUSK : i < 8 ? EntityType.SKELETON : i < 11 ? EntityType.SPIDER : EntityType.CREEPER;
    }

    /**
     * The ground at {@code at} cracks open, and {@link BlackoutGeometry#RISE_TICKS} later a {@code type} climbs out of it
     * and comes for {@code target} (or whoever is nearest).
     */
    public static void rise(ServerLevel level, BlockPos at, EntityType<? extends Mob> type, ServerPlayer target) {
        RISING.add(new Rising(level, at.immutable(), type, target, level.getGameTime() + RISE_TICKS));
        Vec3 c = Vec3.atBottomCenterOf(at);
        SetPiecePayload.sendSeeded(level, Piece.BLACKOUT_RISE, c, c, 1, null, 0, level.random.nextInt(1 << 20));
        level.playSound(null, at, SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.HOSTILE, 1.6F, 0.5F);
    }

    private static void emerge(Rising r) {
        ServerLevel level = r.level;
        if (!level.isPositionEntityTicking(r.at)) return;
        Mob m = r.type.create(level);
        if (m == null) return;
        Vec3 c = Vec3.atBottomCenterOf(r.at);
        m.moveTo(c.x, c.y, c.z, level.random.nextFloat() * 360, 0);
        m.finalizeSpawn(level, level.getCurrentDifficultyAt(r.at), MobSpawnType.EVENT, null);
        m.addTag(TAG);
        level.addFreshEntityWithPassengers(m);
        LIVE.add(m);
        ServerPlayer target = r.target != null && prey(r.target, level) ? r.target : nearestPrey(level, c, 32);
        if (target != null) m.setTarget(target);
        level.playSound(null, r.at, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 1.4F, 0.6F);
    }

    private static boolean prey(ServerPlayer p, ServerLevel level) {
        return p.isAlive() && !p.isRemoved() && p.level() == level && !p.isCreative() && !p.isSpectator();
    }

    private static ServerPlayer nearestPrey(ServerLevel level, Vec3 at, double reach) {
        ServerPlayer best = null;
        double bestD = reach * reach;
        for (ServerPlayer p : level.players()) {
            if (!prey(p, level)) continue;
            double d = p.distanceToSqr(at);
            if (d < bestD) { bestD = d; best = p; }
        }
        return best;
    }

    /** The dark's things don't give up in the daylight that isn't there: anything that lost its prey finds the nearest. */
    private static void hunt(MinecraftServer server) {
        LIVE.removeIf(Mob::isRemoved);
        for (Mob m : LIVE) {
            if (m.getServer() != server || !(m.level() instanceof ServerLevel level)) continue;
            if (m.getTarget() != null && m.getTarget().isAlive()) continue;
            ServerPlayer p = nearestPrey(level, m.position(), 32);
            if (p != null) m.setTarget(p);
        }
    }

    /**
     * The light comes back: the dark's things go ({@link #unmakeAll}), and every power returns at once ({@link #surge}).
     * How many of the dark's things were still about.
     */
    public static int lightReturns(MinecraftServer server) {
        dark = false;
        int n = unmakeAll(server);
        for (ServerPlayer p : List.copyOf(server.overworld().players())) surge(p);
        HeroesEvolved.LOGGER.info("The light returns: the blackout ends ({} left)", n);
        return n;
    }

    /** Calls this totality's blackout off (admin): no more waves, and everything it brought is unmade. How many. */
    public static int callOff(MinecraftServer server) {
        if (dark) {
            dark = false;
            calledOff = true;
        }
        return unmakeAll(server);
    }

    /** Unmakes everything the blackout brought and every crack still opening, without the surge (tests). How many. */
    public static int unmakeAll(MinecraftServer server) {
        RISING.removeIf(r -> r.level.getServer() == server);
        int n = 0;
        for (Mob m : List.copyOf(LIVE)) {
            if (m.getServer() != server) continue;
            LIVE.remove(m);
            if (m.isAlive() && !m.isRemoved() && m.level() instanceof ServerLevel level) {
                unmake(level, m);
                n++;
            }
        }
        return n;
    }

    /** Forgets every crack opening within {@code radius} of {@code at} and quietly removes the dark's things there (tests). */
    public static int clearNear(ServerLevel level, Vec3 at, double radius) {
        double r2 = radius * radius;
        int n = 0;
        for (Rising r : List.copyOf(RISING))
            if (r.level == level && r.at.distToCenterSqr(at) <= r2) { RISING.remove(r); n++; }
        for (Mob m : List.copyOf(LIVE))
            if (m.level() == level && m.distanceToSqr(at) <= r2) { LIVE.remove(m); m.discard(); n++; }
        return n;
    }

    /** The light finds one of the dark's things: the undead catch fire, the rest sink back into the ground. */
    public static void unmake(ServerLevel level, Mob m) {
        LIVE.remove(m);
        if (m.getType().is(EntityTypeTags.UNDEAD)) {
            // Alight once; from here on it is an ordinary one of the dead (a reload must not light it again).
            m.removeTag(TAG);
            m.igniteForSeconds(10);
            return;
        }
        Vec3 at = m.position();
        SetPiecePayload.sendSeeded(level, Piece.BLACKOUT_SINK, at, at, Math.max(.6F, m.getBbWidth()), null, 0, m.getId());
        level.playSound(null, m.blockPosition(), SoundEvents.SCULK_BLOCK_BREAK, SoundSource.HOSTILE, 1.4F, 0.5F);
        for (Mob rider : m.getPassengers().stream().filter(e -> e instanceof Mob).map(e -> (Mob) e).toList()) rider.stopRiding();
        m.discard();
    }

    /**
     * {@code p}'s power comes back with the light, all at once: a surge of light from them and a full stamina bar. Only
     * for someone whose power is awake. Whether it came.
     */
    public static boolean surge(ServerPlayer p) {
        if (!p.isAlive() || p.isSpectator()) return false;
        var power = PlayerAbilityService.getData(p).assignedPower();
        if (power.isEmpty() || power.get().getValue().status() != AbilityStatus.UNLOCKED) return false;
        PlayerEnergyService.restore(p, (double) PlayerEnergyService.getMaximumEnergy(p));
        SetPiecePayload.send(p.serverLevel(), Piece.BLACKOUT_SURGE, p.position(), p.position(), 1, p);
        p.serverLevel().playSound(null, p.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.9F, 1.5F);
        return true;
    }

    @SubscribeEvent
    public static void joined(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() || !(event.getEntity() instanceof Mob m) || !m.getTags().contains(TAG)) return;
        MinecraftServer server = m.getServer();
        if (server == null) return;
        if (EclipseService.isTotality(server)) LIVE.add(m);
        else if (event.loadedFromDisk()) STRAYS.add(m);
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) {
        RISING.clear();
        LIVE.clear();
        STRAYS.clear();
        dark = false;
        calledOff = false;
        nextWave = -1000;
        wave = 0;
    }
}
