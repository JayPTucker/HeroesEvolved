package com.jayptucker.heroesevolved.nights;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.cutscene.CutsceneGuard;
import com.jayptucker.heroesevolved.dungeon.Dungeons;
import com.jayptucker.heroesevolved.dungeon.EndbornEntity;
import com.jayptucker.heroesevolved.events.PlayerGroups;
import com.jayptucker.heroesevolved.events.WorldEvent;
import com.jayptucker.heroesevolved.forcefield.Fields;
import com.jayptucker.heroesevolved.newpower.Sleepers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldData;
import com.jayptucker.heroesevolved.progression.MasteryService;
import com.jayptucker.heroesevolved.ore.Sunglass;
import com.jayptucker.heroesevolved.ore.Unlit;
import com.jayptucker.heroesevolved.reborn.Beat;
import com.jayptucker.heroesevolved.reborn.Deed;
import com.jayptucker.heroesevolved.reborn.Hammering;
import com.jayptucker.heroesevolved.reborn.RadioCalls;
import com.jayptucker.heroesevolved.reborn.Reborn;
import com.jayptucker.heroesevolved.reborn.Worn;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.village.Days;
import com.jayptucker.heroesevolved.village.Villages;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/**
 * The new world's nights (docs/volume-two-chapter-one.md, "Endborn at night"). About one dry night in three, never two in a
 * row, the Endborn come for every group of players who are out there ({@link NightHunt}); on some of the others one of them
 * only stands far off and looks ({@link Watcher}).
 * <ul>
 *   <li><b>The first visit</b> always comes: the night of the day the first new power wakes in anybody, or the next dry one. The First
 *   feels it ({@link Felt}), and Tomas ({@link Tomas}) comes just before them. In the town's story that is the first night at the
 *   barn, once Peter has gone. If nothing wakes, it is about the second night anybody is there.</li>
 *   <li><b>Rain</b> keeps them away: water burns them. So does a town: its lamps and its police. And for three nights of Chapter Two
 *   there is something under the lab they won't come near at all ({@link Hammering#quiet}).</li>
 *   <li><b>Three pieces of fallen light</b> carried in one group bring them on any dry night: the pods run on it.</li>
 * </ul>
 * One decision is made for the whole world as each night falls and kept with the save, so leaving and coming back changes
 * nothing. The switch is {@link WorldEvent#NIGHTS}; the console's row is {@link NightsAdmin}'s.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Nights {
    /** What this night is: nothing, one of them far off, or a visit. */
    public enum Tonight { NOTHING, WATCHER, HUNT }

    /** Hours of the day: night falls; Tomas comes, on the first; the soonest and the latest they are due; the last they still set out; dawn. */
    static final int DUSK = 12_600, TOMAS = 13_000, SOONEST = 13_500, LATEST = 18_500, LAST = 20_500, DAWN = 23_000;
    /** The latest a first visit is begun: after this there is no time left for all that comes before it, and it is the next night's. */
    static final int TOO_LATE = 18_000;
    /** How near each other players are one group, and how many pieces of fallen light bring them. */
    static final double TOGETHER = 48;
    static final int PIECES = 3;
    /** Without the town's story, and with nothing awake in anybody, the first visit is due once somebody has been in this world for this long (game ticks). */
    private static final long SETTLED = 30_000;
    /** How long after Tomas has gone it goes quiet, and how long a group nobody could reach is left before it is tried again. */
    private static final int BREATH = 600, AGAIN = 200;

    static final List<NightHunt> HUNTS = new ArrayList<>();
    static final List<Watcher> WATCHERS = new ArrayList<>();
    private static long tryAt = -1000, warnedAt = -1000;

    private Nights() {}

    // ------------------------------------------------------------------
    // Questions
    // ------------------------------------------------------------------

    public static int hour(ServerLevel world) { return (int) Math.floorMod(Days.clock(world), Days.DAY); }
    public static boolean dark(int hour) { return hour >= DUSK && hour < DAWN; }

    /** Whether {@code at} is where they don't come: a town, its lamps and its police, near a Daylight Lamp, or inside a good force field. The barn past the last lamp isn't one. */
    public static boolean sheltered(ServerLevel world, BlockPos at) { return FirstTown.inTown(world, at) || Villages.inVillage(world, at) || Fields.shelters(world, at) || Sunglass.near(world, at, Sunglass.KEEPS_OFF); }

    /** Whether they could come for {@code p}: out there, playing, and not in the middle of something else. */
    static boolean fair(ServerPlayer p) {
        if (!p.isAlive() || p.isSpectator() || p.isCreative() || CutsceneGuard.watching(p) || Dialogue.of(p) != null) return false;
        if (Dungeons.at(p.serverLevel(), p.position()) != null) return false;
        // They can't find who the dark hides (Nightglass); only the first time they come, they come to be seen.
        if (NightsData.get(p.server).first >= 0 && Unlit.hidden(p)) return false;
        // Somebody who only came later and has no power to answer with is let be.
        var crossed = NewWorldData.get(p.server).crossed(p.getUUID());
        return crossed == null || !"newcomer".equals(crossed.how()) || MasteryService.hasAwakenedPower(p);
    }

    /** The groups out there they could come for, the biggest first. */
    public static List<List<ServerPlayer>> groups(ServerLevel world) {
        List<ServerPlayer> all = new ArrayList<>();
        for (ServerPlayer p : world.players()) if (fair(p)) all.add(p);
        List<List<ServerPlayer>> groups = new ArrayList<>(PlayerGroups.of(all, TOGETHER));
        groups.sort(Comparator.comparingInt((List<ServerPlayer> g) -> g.size()).reversed());
        return groups;
    }

    /** Whether the first visit is still to come, or is tonight's. */
    static boolean first(NightsData data, long day) { return data.first < 0 || data.first == day; }

    /**
     * Whether the first visit may come now. A power that wakes gives them away ({@link Felt}): from then on it may, and in the town's
     * story not before they are laying low, because Lily tells them of the tall ones first. With nothing awake in anybody yet it still
     * comes, a day later.
     */
    static boolean due(ServerLevel world) {
        MinecraftServer server = world.getServer();
        boolean woke = Sleepers.anyWoke(server);
        if (Reborn.on(server)) return Reborn.from(server, Beat.LOW) && (woke || RadioCalls.day(server) >= 1);
        long landed = NewWorldData.get(server).firstLandfall();
        return landed >= 0 && (woke || world.getGameTime() - landed >= SETTLED);
    }
    /** Whether there is still time tonight for the first visit, with what comes before it. */
    static boolean time(NightsData data, long day, int hour) { return data.first == day || data.warned == day || hour < TOO_LATE; }

    /** Whether they come for {@code group} tonight, whatever the hour. */
    static boolean coming(ServerLevel world, NightsData data, Collection<ServerPlayer> group) {
        if (first(data, data.day)) return data.first == data.day || due(world);
        // (And always for whoever held the shield up, while they have nothing left to hold anything up with.)
        return data.tonight == Tonight.HUNT || pieces(group) >= PIECES || group.stream().anyMatch(Worn::out);
    }

    /** How many pieces of fallen light they carry between them. */
    static int pieces(Collection<ServerPlayer> group) {
        int n = 0;
        for (ServerPlayer p : group) n += p.getInventory().countItem(ModItems.FALLEN_LIGHT.get());
        return n;
    }

    /** The visit {@code p} is in the middle of, or null. */
    static @org.jetbrains.annotations.Nullable NightHunt of(ServerPlayer p) {
        for (NightHunt h : HUNTS) if (h.has(p)) return h;
        return null;
    }
    /** Whether {@code p} is in the middle of the first visit, which is the story's ({@code mission/Missions}): whoever died in it and came back to it is, too. */
    public static boolean inFirst(ServerPlayer p) {
        for (NightHunt h : HUNTS) if (h.first && h.near(p)) return true;
        return false;
    }
    /** Whether {@code e} belongs to a visit, a watcher or Tomas now: one that doesn't was left behind by a restart, and goes. */
    public static boolean knows(EndbornEntity e) {
        return e == Tomas.he() || HUNTS.stream().anyMatch(h -> h.has(e)) || WATCHERS.stream().anyMatch(w -> w.it == e);
    }
    /** Whether one of them out at night may go for {@code p}: never into a town after them. */
    public static boolean open(Player p) { return !(p.level() instanceof ServerLevel world) || !sheltered(world, p.blockPosition()); }

    // ------------------------------------------------------------------
    // The night
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        ServerLevel world = NewWorld.world(server);
        if (world == null) return;
        for (NightHunt h : List.copyOf(HUNTS)) if (h.tick()) { HUNTS.remove(h); over(world, h); }
        WATCHERS.removeIf(Watcher::tick);
        Tomas.tick(world);
        if (server.getTickCount() % 20 == 7 && !world.players().isEmpty()) look(world);
        if (server.getTickCount() % 100 == 31) FallenLight.look(world);
    }

    /** What this hour of this night is for. */
    static void look(ServerLevel world) {
        int hour = hour(world);
        if (!dark(hour)) return;
        NightsData data = NightsData.get(world.getServer());
        long day = Days.today(world), now = world.getGameTime();
        if (data.day != day) decide(world, data, day);
        // (Nor anywhere at all while there is somebody in this land they know.)
        if (hour >= LAST || world.isRaining() || !WorldEvent.NIGHTS.on(world) || Hammering.quiet(world.getServer()) || now < tryAt) return;
        boolean first = first(data, day);
        List<List<ServerPlayer>> groups = groups(world);
        for (List<ServerPlayer> group : groups) {
            if (group.stream().anyMatch(p -> data.came.contains(p.getStringUUID())) || !coming(world, data, group)) continue;
            if (first && data.first < 0 && !before(world, data, day, hour)) return;
            if (first && !warned(world, data, day, hour, group)) return;
            if (hour < (first ? Math.min(SOONEST, data.hour) : data.hour)) continue;
            if (!begin(world, group, first)) tryAt = now + AGAIN;
        }
        if (!first && data.tonight == Tonight.WATCHER && hour >= data.hour) {
            data.tonight = Tonight.NOTHING;
            data.setDirty();
            for (List<ServerPlayer> group : groups) if (!coming(world, data, group)) Watcher.begin(world, group);
        }
    }

    /** What the night that begins now will be. */
    private static void decide(ServerLevel world, NightsData data, long day) {
        data.day = day;
        data.came.clear();
        data.tonight = data.first < 0 ? Tonight.NOTHING
                : data.lastHunt < day - 1 && world.random.nextBoolean() ? Tonight.HUNT
                : world.random.nextBoolean() ? Tonight.WATCHER : Tonight.NOTHING;
        data.hour = SOONEST + world.random.nextInt(LATEST - SOONEST);
        data.setDirty();
    }

    /** What comes before Tomas on the first night: Peter and the radio have had their say, and the First has felt it. True once all that is behind them. */
    private static boolean before(ServerLevel world, NightsData data, long day, int hour) {
        return time(data, day, hour) && !RadioCalls.holdsTheNight(world.getServer()) && hour >= Math.min(TOMAS, data.hour) && Felt.told(world, data);
    }

    /** On the first night Tomas comes first, to wherever most of them are; true once he has been and gone, and a while after. */
    private static boolean warned(ServerLevel world, NightsData data, long day, int hour, List<ServerPlayer> group) {
        if (data.warned == day) return world.getGameTime() - warnedAt >= BREATH;
        if (Tomas.here()) return false;
        if (hour < Math.min(TOMAS, data.hour)) return false;
        if (Tomas.begin(world, group)) return false;
        // There is nowhere for him to stand. They won't wait for him all night.
        if (hour < SOONEST + 1_000) { tryAt = world.getGameTime() + AGAIN; return false; }
        return true;
    }
    static void warned(ServerLevel world) {
        NightsData data = NightsData.get(world.getServer());
        data.warned = Days.today(world);
        data.setDirty();
        warnedAt = world.getGameTime();
    }

    /** They come for {@code group}. False if there is nowhere for them to come from. */
    static boolean begin(ServerLevel world, List<ServerPlayer> group, boolean first) {
        NightHunt hunt = NightHunt.begin(world, group, first);
        if (hunt == null) return false;
        HUNTS.add(hunt);
        NightsData data = NightsData.get(world.getServer());
        long day = Days.today(world);
        // (What the night will be is settled first: settling it forgets who they have been to.)
        if (data.day != day) decide(world, data, day);
        data.lastHunt = day;
        if (data.first < 0) data.first = day;
        for (ServerPlayer p : group) data.came.add(p.getStringUUID());
        data.setDirty();
        return true;
    }

    /** A visit is over: whoever lived through it is remembered for it, and the first leaves something behind. */
    private static void over(ServerLevel world, NightHunt hunt) {
        hunt.ends();
        for (ServerPlayer p : hunt.standing()) Reborn.credit(p, Deed.NIGHT);
        if (hunt.first) Reborn.visited(world.getServer());
    }

    /** Whether the first night they came is behind them: from the morning after it. */
    public static boolean behind(ServerLevel world) {
        long first = NightsData.get(world.getServer()).first;
        return first >= 0 && (Days.today(world) > first || hour(world) >= DAWN) && HUNTS.stream().noneMatch(h -> h.first);
    }
    /** The day of the first visit, as {@code village/Days} numbers them, or -1. */
    public static long firstNight(MinecraftServer server) { return NightsData.get(server).first; }
    /** The story moved, or the console says so: the first visit is behind them, or still to come. */
    public static void first(MinecraftServer server, boolean behind) {
        NightsData data = NightsData.get(server);
        long day = Days.today(server.overworld());
        // (Still to come, and the First has felt it already: it is all still to come.)
        if (!behind && data.felt >= 0) { data.felt = -1; data.setDirty(); }
        if (behind == data.first >= 0) return;
        data.first = data.lastHunt = data.felt = behind ? day - 1 : -1;
        data.warned = -1;
        data.day = -1;
        data.setDirty();
        tryAt = warnedAt = -1000;
    }

    // ------------------------------------------------------------------
    // Around it
    // ------------------------------------------------------------------

    /** Nobody sleeps through a night they are coming in, unless it is under a town's lamps: trying only brings them sooner. */
    @SubscribeEvent
    public static void sleep(CanPlayerSleepEvent event) {
        if (event.getProblem() != null || !(event.getLevel() instanceof ServerLevel world) || world.dimension() != NewWorld.WORLD) return;
        ServerPlayer p = event.getEntity();
        String why = awake(world, p, event.getPos());
        if (why == null) return;
        event.setProblem(Player.BedSleepingProblem.OTHER_PROBLEM);
        p.displayClientMessage(Component.translatable("night.heroesevolved.awake." + why).withStyle(ChatFormatting.LIGHT_PURPLE), true);
    }
    /** What keeps {@code p} from sleeping at {@code bed}, or null. */
    static @org.jetbrains.annotations.Nullable String awake(ServerLevel world, ServerPlayer p, BlockPos bed) {
        if (of(p) != null) return "outside";
        if (Tomas.waitsFor(p)) return "somebody";
        int hour = hour(world);
        if (!dark(hour) || hour >= LAST || world.isRaining() || !WorldEvent.NIGHTS.on(world) || Hammering.quiet(world.getServer()) || !fair(p)) return null;
        NightsData data = NightsData.get(world.getServer());
        long day = Days.today(world);
        if (data.day != day) decide(world, data, day);
        boolean first = first(data, day);
        if (!first && sheltered(world, bed) || first && !time(data, day, hour) || data.came.contains(p.getStringUUID())) return null;
        List<ServerPlayer> group = groups(world).stream().filter(g -> g.contains(p)).findFirst().orElse(null);
        // (Down a mine there is nobody to come: they sleep, and it is another night's.)
        if (group == null || !coming(world, data, group) || NightGround.deep(world, p.blockPosition())) return null;
        if (data.hour > hour) { data.hour = hour; data.setDirty(); }
        tryAt = -1000;
        return "quiet";
    }

    /** The first of them brought down on the first night has a button on its coat. */
    @SubscribeEvent
    public static void died(LivingDeathEvent event) {
        if (event.getEntity() instanceof EndbornEntity e && e.level() instanceof ServerLevel) for (NightHunt h : HUNTS) if (h.has(e)) h.died(e);
    }

    /** Narration, to each of {@code group}. */
    public static void tell(Collection<ServerPlayer> group, Component line) {
        for (ServerPlayer p : group) p.sendSystemMessage(line.copy().withStyle(ChatFormatting.DARK_PURPLE, ChatFormatting.ITALIC));
    }
    /** The way from {@code p} to {@code to}, in a word. */
    public static String way(ServerPlayer p, Vec3 to) { return com.jayptucker.heroesevolved.travel.Wanderer.compassFrom(p.blockPosition(), BlockPos.containing(to)); }

    /** Everything out there now goes, as if it were dawn (the console). */
    static int stop() {
        int n = HUNTS.size() + WATCHERS.size() + (Tomas.here() ? 1 : 0) + (Felt.stop() ? 1 : 0);
        HUNTS.forEach(NightHunt::leave);
        WATCHERS.forEach(Watcher::leave);
        Tomas.leave();
        return n;
    }

    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) {
        HUNTS.clear();
        WATCHERS.clear();
        Tomas.forget();
        Felt.forget();
        tryAt = warnedAt = -1000;
    }
}
