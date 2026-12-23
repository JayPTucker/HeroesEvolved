package com.jayptucker.heroesevolved.meteor;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.data.EclipseCalendar;
import com.jayptucker.heroesevolved.network.StarfallPayload;
import com.jayptucker.heroesevolved.village.VillageIncidents;
import com.jayptucker.heroesevolved.village.Villages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Starfall night: now and then, on a night nobody can know ahead of time, from dusk to dawn. Each night's chance is
 * {@link HeroesEvolvedConfig.Common#meteorNightChance}, rolled from the world's seed and the day ({@link #chosen}), so
 * the same nights fall after a restart and a night never turns on or off halfway; two starfalls are always more than
 * {@link #GAP} nights apart. Until December 2026 it was the night before every Eclipse: the user wanted it at random
 * times, on rare occasions, with nothing to do with the Eclipse. While it lasts the sky is full
 * of streaks for everyone in the Overworld, and a falling star comes down near each player about every
 * {@link HeroesEvolvedConfig.Common#meteorSeconds} seconds ({@link Meteors#drop}): seldom at dusk, thickest at midnight,
 * thinning toward dawn ({@link MeteorGeometry#intensity}). On some nights ({@link HeroesEvolvedConfig.Common#meteorGreatChance})
 * a great meteor comes down near a player, at a random place (December 2026, the user: "random landings"): a village
 * half the time, the open ground three times in ten, the sea one time in five ({@link #great(MinecraftServer, Target)}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Starfall {
    /** The night runs from dusk to dawn: these times of day. */
    public static final long DUSK = 13_000, DAWN = 23_000;
    /** A starfall never comes within this many nights of the last one. */
    public static final int GAP = 5;
    /** Players this close share falling stars. */
    public static final double SHARE = 96;

    /** Where a great meteor comes down. */
    public enum Target { VILLAGE, WILD, SEA }

    private static boolean forced, on;
    private static long cancelledNight = -1;
    private static long greatAt = -1;
    private static final Map<UUID, Long> NEXT = new HashMap<>();

    private Starfall() {}

    /** Whether {@code dayTime} falls in a starfall night in a world with this {@code seed}: dusk to dawn on a chosen day. */
    public static boolean night(long seed, long dayTime) {
        long time = EclipseCalendar.timeOfDay(dayTime);
        return time >= DUSK && time < DAWN && chosen(seed, EclipseCalendar.day(dayTime));
    }

    /**
     * Whether the night of {@code day} brings a starfall: its own roll comes up, and none of the {@link #GAP} nights
     * before it rolled one. Only a day's roll is read, never a stored schedule, so it is the same answer every time it
     * is asked, on any tick and after any restart.
     */
    public static boolean chosen(long seed, long day) {
        double chance = nightChance();
        if (day < 0 || roll(seed, day) >= chance) return false;
        for (int back = 1; back <= GAP; back++) if (day - back >= 0 && roll(seed, day - back) < chance) return false;
        return true;
    }

    /** The first day from {@code day} on (at most a year ahead) whose night brings a starfall, or -1 (admins). */
    public static long nextNight(long seed, long day) {
        for (long d = Math.max(0, day); d < day + 400; d++) if (chosen(seed, d)) return d;
        return -1;
    }

    /** The day's roll in [0, 1), from the world's seed alone (SplitMix64). */
    static double roll(long seed, long day) {
        long z = seed + 0x5DEECE66DL + day * 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        z ^= z >>> 31;
        return (z >>> 11) * 0x1.0p-53;
    }

    private static double nightChance() {
        try {
            return HeroesEvolvedConfig.COMMON.meteorNightChance.get();
        } catch (RuntimeException notLoaded) {
            return 0.07;
        }
    }

    /** Whether the world's clock is in a starfall night now (ignoring admins). */
    public static boolean night(MinecraftServer server) {
        ServerLevel level = server.overworld();
        return night(level.getSeed(), level.getDayTime());
    }

    /** Whether the shower is falling now (its night, or an admin's). */
    public static boolean active(MinecraftServer server) {
        long clock = server.overworld().getDayTime();
        return forced || com.jayptucker.heroesevolved.events.WorldEvent.STARFALL.on(server.overworld()) && night(server)
                && EclipseCalendar.day(clock) != cancelledNight;
    }

    /** Whether it is falling in {@code level}: only ever the old world's own sky, never the new world's, whatever an admin starts. */
    public static boolean active(ServerLevel level) { return level == level.getServer().overworld() && active(level.getServer()); }

    /** Starts or stops a starfall now, whatever the night (admins, previews). */
    public static void force(MinecraftServer server, boolean start) {
        forced = start;
        cancelledNight = start ? -1 : EclipseCalendar.day(server.overworld().getDayTime());
        update(server);
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        ServerLevel level = server.overworld();
        long now = level.getGameTime();
        if (now % 20 != 0) return;
        update(server);
        if (!on) return;
        if (greatAt >= 0 && now >= greatAt) {
            greatAt = -1;
            String where = great(server, roll(level.random.nextDouble()));
            HeroesEvolved.LOGGER.info("Starfall: great meteor {}", where == null ? "found nowhere to land" : "coming down on " + where);
        }
        // Forced showers (admins, previews) fall at the night's average; a real night has its shape.
        float rate = forced ? 1 : MeteorGeometry.intensity(progress(level.getDayTime()));
        int mean = Math.max(20, Math.round(HeroesEvolvedConfig.COMMON.meteorSeconds.get() * 20 / rate));
        for (ServerPlayer p : level.players()) {
            // Nothing falls for someone away from the keys (Trello #237); friends at the keys near them still share theirs.
            if (p.isSpectator() || com.jayptucker.heroesevolved.events.Afk.away(p)) continue;
            long next = NEXT.computeIfAbsent(p.getUUID(), id -> now + (long) (mean * (0.3 + level.random.nextDouble() * 0.7)));
            if (now < next) continue;
            long again = now + (long) (mean * (0.5 + level.random.nextDouble()));
            // Everyone near shares this star: friends together see as many as one player alone.
            for (ServerPlayer q : level.players())
                if (!q.isSpectator() && q.distanceToSqr(p) <= SHARE * SHARE) NEXT.put(q.getUUID(), Math.max(NEXT.getOrDefault(q.getUUID(), 0L), again));
            near(p);
        }
    }

    /** Notices the night beginning or ending: tells the Overworld, and rolls for a great meteor. */
    private static void update(MinecraftServer server) {
        boolean now = active(server);
        if (now == on) return;
        on = now;
        ServerLevel level = server.overworld();
        NEXT.clear();
        greatAt = on && level.random.nextDouble() < HeroesEvolvedConfig.COMMON.meteorGreatChance.get()
                ? level.getGameTime() + MeteorGeometry.GREAT_EARLIEST + level.random.nextInt(MeteorGeometry.GREAT_SPREAD) : -1;
        for (ServerPlayer p : level.players()) {
            PacketDistributor.sendToPlayer(p, new StarfallPayload(on));
            if (on) p.sendSystemMessage(Component.literal("Stars are falling tonight.").withStyle(ChatFormatting.AQUA));
        }
    }

    /** Ticks until tonight's great meteor sets out, or -1 if none is due (a Meteor Radar hears it coming). */
    public static long greatIn(MinecraftServer server) {
        return greatAt < 0 ? -1 : Math.max(0, greatAt - server.overworld().getGameTime());
    }

    /** How far through its night {@code dayTime} is: 0 at dusk, 1 at dawn. */
    public static float progress(long dayTime) {
        return (float) (EclipseCalendar.timeOfDay(dayTime) - DUSK) / (DAWN - DUSK);
    }

    /** Where a great meteor goes for a roll in [0, 1): a village, then the sea, then the open ({@link MeteorGeometry#VILLAGE_SHARE}). */
    public static Target roll(double roll) {
        if (roll < MeteorGeometry.VILLAGE_SHARE) return Target.VILLAGE;
        return roll < MeteorGeometry.VILLAGE_SHARE + MeteorGeometry.SEA_SHARE ? Target.SEA : Target.WILD;
    }

    /**
     * Brings a great meteor down at {@code target} near a random player at the keys ({@code events/Afk}). A village with nobody near enough, or a sea with
     * none in reach, falls back to the open. Says where (for admins and the log); null if there was nowhere at all.
     */
    public static String great(MinecraftServer server, Target target) {
        ServerLevel level = server.overworld();
        if (target == Target.VILLAGE && VillageIncidents.request(server, VillageIncidents.Kind.METEOR)) return "a village near a player";
        List<ServerPlayer> players = new ArrayList<>(level.players().stream().filter(p -> !p.isSpectator() && com.jayptucker.heroesevolved.events.Afk.here(p)).toList());
        Collections.shuffle(players, new java.util.Random(level.random.nextLong()));
        int ticks = HeroesEvolvedConfig.COMMON.meteorGreatTicks.get();
        if (target == Target.SEA) for (ServerPlayer p : players) {
            Meteor m = sea(p, MeteorGeometry.SEA_WIDE, ticks);
            if (m != null) return "the sea near " + p.getGameProfile().getName() + " at " + BlockPos.containing(m.land()).toShortString();
        }
        for (ServerPlayer p : players) {
            Meteor m = wild(p, ticks);
            if (m != null) return (m.bell != null ? "a village" : "the open") + " near " + p.getGameProfile().getName()
                    + " at " + BlockPos.containing(m.land()).toShortString();
        }
        return null;
    }

    /**
     * A great meteor on dry ground {@link MeteorGeometry#WILD_NEAREST} to {@link MeteorGeometry#WILD_FURTHEST} blocks
     * from {@code p}, wherever that is: a field, a forest, a player's house (no home protection). If it happens to be a
     * village, the village is told. Null if no loaded dry ground was found.
     */
    public static Meteor wild(ServerPlayer p, int ticks) {
        ServerLevel level = p.serverLevel();
        for (int tries = 0; tries < 16; tries++) {
            BlockPos top = dry(level, pick(level.random, p.position(), MeteorGeometry.WILD_NEAREST, MeteorGeometry.WILD_FURTHEST));
            if (top == null) continue;
            BlockPos bell = Villages.hasBell(level, top) ? Villages.bell(level, top) : null;
            return Meteors.drop(level, Vec3.atBottomCenterOf(top), true, ticks, level.random.nextDouble() * Math.PI * 2, bell);
        }
        return null;
    }

    /**
     * A great meteor into open water {@link MeteorGeometry#WILD_NEAREST} to {@link MeteorGeometry#WILD_FURTHEST} blocks from
     * {@code p}: at least {@link MeteorGeometry#SEA_DEPTH} deep, with water {@code wide} blocks out on all four sides (so a
     * pond doesn't count). Null if there is none in reach.
     */
    public static Meteor sea(ServerPlayer p, int wide, int ticks) {
        ServerLevel level = p.serverLevel();
        for (int tries = 0; tries < 32; tries++) {
            BlockPos top = water(level, pick(level.random, p.position(), MeteorGeometry.WILD_NEAREST, MeteorGeometry.WILD_FURTHEST), wide);
            if (top == null) continue;
            return Meteors.greatAt(level, Vec3.atBottomCenterOf(top), ticks);
        }
        return null;
    }

    /** Where a great meteor in the open could come down in {@code column}: its surface, if loaded and dry; else null. */
    public static BlockPos dry(ServerLevel level, BlockPos column) {
        BlockPos top = surface(level, column);
        return top == null || !level.getFluidState(top.below()).isEmpty() || !level.getFluidState(top).isEmpty() ? null : top;
    }

    /** Where a great meteor into the sea could come down in {@code column}: its surface, if loaded and {@link #open}; else null. */
    public static BlockPos water(ServerLevel level, BlockPos column, int wide) {
        BlockPos top = surface(level, column);
        return top == null || !open(level, top, wide) ? null : top;
    }

    /** Whether the surface {@code top} is deep water with water {@code wide} out on all four sides. */
    public static boolean open(ServerLevel level, BlockPos top, int wide) {
        for (int d = 1; d <= MeteorGeometry.SEA_DEPTH; d++)
            if (!level.getFluidState(top.below(d)).is(FluidTags.WATER)) return false;
        for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            BlockPos out = top.relative(dir, wide);
            if (!level.hasChunkAt(out)) return false;
            BlockPos surface = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, out);
            if (!level.getFluidState(surface.below()).is(FluidTags.WATER)) return false;
        }
        return true;
    }

    /** A random column {@code nearest} to {@code furthest} blocks from {@code from} (its y is 0). */
    public static BlockPos pick(net.minecraft.util.RandomSource random, Vec3 from, double nearest, double furthest) {
        double a = random.nextDouble() * Math.PI * 2;
        double d = nearest + random.nextDouble() * (furthest - nearest);
        return BlockPos.containing(from.x + Math.cos(a) * d, 0, from.z + Math.sin(a) * d);
    }

    /** The surface of {@code column} (what is there, water included); null if it isn't loaded. */
    private static BlockPos surface(ServerLevel level, BlockPos column) {
        return level.hasChunkAt(column) ? level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column) : null;
    }

    /**
     * A falling star near {@code p}: between {@link MeteorGeometry#NEAREST} and {@link MeteorGeometry#FURTHEST} blocks off,
     * on whatever is there: ground, a roof, a lake or the sea (it splashes down and boils off). Null if nothing there is loaded.
     */
    public static Meteor near(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        for (int tries = 0; tries < 8; tries++) {
            BlockPos top = surface(level, pick(level.random, p.position(), MeteorGeometry.NEAREST, MeteorGeometry.FURTHEST));
            if (top != null) return Meteors.drop(level, Vec3.atBottomCenterOf(top));
        }
        return null;
    }

    /**
     * Nobody sleeps through a starfall: in singleplayer sleep would skip the one night it comes, and in multiplayer it
     * would skip it for everyone. Refused like any bed that can't be slept in, with the reason.
     */
    @SubscribeEvent
    public static void sleep(net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent event) {
        if (event.getProblem() != null || event.getLevel() != event.getEntity().getServer().overworld() || !active(event.getEntity().getServer())) return;
        event.setProblem(net.minecraft.world.entity.player.Player.BedSleepingProblem.OTHER_PROBLEM);
        event.getEntity().displayClientMessage(Component.literal("Stars are falling: the sky's too bright to sleep.").withStyle(ChatFormatting.AQUA), true);
    }

    @SubscribeEvent
    public static void login(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) PacketDistributor.sendToPlayer(p, new StarfallPayload(on && p.level() == p.getServer().overworld()));
    }

    @SubscribeEvent
    public static void changed(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer p) PacketDistributor.sendToPlayer(p, new StarfallPayload(on && p.level() == p.getServer().overworld()));
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) {
        forced = false;
        cancelledNight = -1;
        on = false;
        greatAt = -1;
        NEXT.clear();
    }

    /** One line for admins. */
    public static String describe(MinecraftServer server) {
        String great = greatAt < 0 ? "" : " A great meteor in " + Math.max(0, greatAt - server.overworld().getGameTime()) / 20 + " s.";
        ServerLevel level = server.overworld();
        long next = nextNight(level.getSeed(), EclipseCalendar.day(level.getDayTime()) + (on ? 1 : 0));
        String coming = next < 0 ? "" : " Next starfall: the night of day " + (next + 1) + ".";
        return (on ? "Stars are falling" + (forced ? " (started by hand)" : "") : "No starfall now") + "." + great + coming + " " + Meteors.describe();
    }
}
