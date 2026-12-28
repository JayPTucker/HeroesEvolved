package com.jayptucker.heroesevolved.village;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.company.Camp;
import com.jayptucker.heroesevolved.company.CompanyOps;
import com.jayptucker.heroesevolved.entity.EntityCarryService;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.mimicry.GiftedVillagers;
import com.jayptucker.heroesevolved.radio.BandChatter;
import com.jayptucker.heroesevolved.radio.EmergencyBand;
import com.jayptucker.heroesevolved.travel.Travellers;
import com.jayptucker.heroesevolved.village.overload.Overloads;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Who lives in a town, and people moving in (Trello #236, December 2026). A town counts its people and beds while it is
 * loaded (the board's Population sign and the radio say them); anyone from elsewhere who stays near its bell for half a
 * minute moves in (carried, brought by boat, walked in, a wanderer who was asked), giving up the bed they had and taking
 * a free one here; a town that fell, or that nobody lives in, lives again when someone moves in. A crowded town, now and
 * then, sends someone down the road to an emptier one near it; they are saved off the world while they walk
 * ({@link Migrant}) and come up the road into their new town when it is next loaded. What the player sees:
 * {@code docs/village-growth.md}, "How many live there".
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Settlers {
    /** On a villager (persistent data, which a story or event never needs): the bell of the town they live in. */
    public static final String TOWN = HeroesEvolved.MOD_ID + "_town";
    /** On a villager: the town they are staying near on the way to moving in, and since when (game time). */
    static final String ARRIVING = HeroesEvolved.MOD_ID + "_arriving", SINCE = HeroesEvolved.MOD_ID + "_arriving_since",
            SEEN = HeroesEvolved.MOD_ID + "_arriving_seen";
    /** On a villager: they come from elsewhere (a wanderer who was asked), so the town they stay in welcomes them. */
    public static final String NEWCOMER = HeroesEvolved.MOD_ID + "_newcomer";
    /**
     * On a villager: they asked to be taken to a town (someone freed from a camp), so they move in at the first one they
     * reach, as soon as they are in it (Trello #276/#280).
     */
    public static final String WANTS_HOME = HeroesEvolved.MOD_ID + "_wants_home";
    /** Someone being walked to a town ({@link #escort}): who they follow, and where they asked to go. */
    private record Escort(Villager x, ServerPlayer by, BlockPos to) {}
    private static final java.util.Map<UUID, Escort> ESCORTS = new java.util.HashMap<>();
    /** Someone from elsewhere who stays in a town ({@link #staying}: 48 blocks of a small one's bell) this long moves in. */
    public static final int SETTLE_TICKS = 600;
    /** A home further than this from a town is somewhere else: a neighbouring village's people never wander this far. */
    public static final int ELSEWHERE = 128;
    /**
     * A town gives someone to another when it has at least {@link #GIVES_FROM} people and {@link #GAP} more than the
     * other, which is within {@link #MOVE_REACH} blocks; each gives and takes at most once every {@link #MOVE_EVERY} days.
     */
    public static final int GIVES_FROM = 7, GAP = 3, MOVE_REACH = 512, MOVE_EVERY = 2;
    /** On the road at this many blocks a second, never under {@link #SHORTEST_WALK} ticks. */
    static final double WALK_PACE = 1;
    static final long SHORTEST_WALK = 2400;
    static final int PASS = 100, UNSEEN = 32;
    private static final List<MemoryModuleType<GlobalPos>> PLACES = List.of(MemoryModuleType.HOME, MemoryModuleType.JOB_SITE,
            MemoryModuleType.POTENTIAL_JOB_SITE, MemoryModuleType.MEETING_POINT);
    /** The day each world last rolled for who moves ({@link #migrate}): one day for both had the new world's towns never send anyone. */
    private static final java.util.Map<net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level>, Long> ROLLED = new java.util.HashMap<>();

    private Settlers() {}

    /**
     * How someone came to move in: they stayed (brought by a player, or came on their own and stayed), a player led them
     * there (a wanderer who was asked), they walked from a busier town to help ({@link #migrate}), a wanderer came on
     * their own, or they came back to the town they had left (turned back on the road). Whoever is near is thanked only when someone brought or led them.
     */
    public enum Arrival { STAYED, LED, MIGRANT, WANDERER, HOME }

    /**
     * Someone on the road to a town: who they are (saved whole), their name, where they set out from, when they arrive,
     * and whether they are going back home (turned back by an admin).
     */
    public record Migrant(CompoundTag body, String name, long from, String fromName, long due, boolean home) {
        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.put("body", body);
            t.putString("name", name);
            t.putLong("from", from);
            t.putString("from_name", fromName);
            t.putLong("due", due);
            t.putBoolean("home", home);
            return t;
        }

        static Migrant load(CompoundTag t) {
            return new Migrant(t.getCompound("body"), t.getString("name"), t.getLong("from"), t.getString("from_name"), t.getLong("due"),
                    t.getBoolean("home"));
        }

        Migrant dueNow(long clock) { return new Migrant(body, name, from, fromName, clock, home); }
    }

    /** What a town knows of its people, saved with it ({@code VillageMemory}): counted while it is loaded. */
    public static final class State {
        /** Its people, beds and free beds when last counted (-1: never counted). */
        int people = -1, beds = -1, free = -1;
        /** Whether everyone there has been counted as its own once (who was there first is never a newcomer). */
        boolean censused;
        /** How many have moved in, the day it came back to life, and the days it last gave and took someone. */
        int newcomers;
        long revived = -1, gave = -100, got = -100;
        /** Who is on the road to it. */
        final List<Migrant> incoming = new ArrayList<>();
        /** Everyone who lives there and where they were last seen, so people in the unloaded end of a big town still count. */
        final java.util.Map<UUID, Long> roll = new java.util.HashMap<>();

        public int people() { return people; }
        public int beds() { return beds; }
        public int free() { return free; }
        public int newcomers() { return newcomers; }
        public long revived() { return revived; }
        public List<Migrant> incoming() { return List.copyOf(incoming); }
        /** As if it had been counted with these numbers (previews: a neighbour far off that is never loaded). */
        public void countedForPreview(int people, int beds, int free) { this.people = people; this.beds = beds; this.free = free; }

        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putInt("people", people);
            t.putInt("beds", beds);
            t.putInt("free", free);
            t.putBoolean("censused", censused);
            t.putInt("newcomers", newcomers);
            t.putLong("revived", revived);
            t.putLong("gave", gave);
            t.putLong("got", got);
            ListTag list = new ListTag();
            for (Migrant m : incoming) list.add(m.save());
            t.put("incoming", list);
            ListTag names = new ListTag();
            roll.forEach((id, at) -> {
                CompoundTag r = new CompoundTag();
                r.putUUID("id", id);
                r.putLong("at", at);
                names.add(r);
            });
            t.put("roll", names);
            return t;
        }

        void load(CompoundTag t) {
            if (t.isEmpty()) return;
            people = t.getInt("people");
            beds = t.getInt("beds");
            free = t.getInt("free");
            censused = t.getBoolean("censused");
            newcomers = t.getInt("newcomers");
            revived = t.getLong("revived");
            gave = t.getLong("gave");
            got = t.getLong("got");
            for (Tag m : t.getList("incoming", Tag.TAG_COMPOUND)) incoming.add(Migrant.load((CompoundTag) m));
            for (Tag r : t.getList("roll", Tag.TAG_COMPOUND)) roll.put(((CompoundTag) r).getUUID("id"), ((CompoundTag) r).getLong("at"));
        }

        /** {@code fold} was folded into this town (village/Towns): its people and anyone on the road to it are ours. */
        void fold(State fold) {
            newcomers += fold.newcomers;
            incoming.addAll(fold.incoming);
            roll.putAll(fold.roll);
            censused |= fold.censused;
            got = Math.max(got, fold.got);
            gave = Math.max(gave, fold.gave);
        }
    }

    // ------------------------------------------------------------------
    // Counting
    // ------------------------------------------------------------------

    /**
     * Whether {@code x} can be one of a town's people: not passing through (a traveller, a wanderer), not held (the
     * Company's prisoner), not part of a scene, not asleep in a pod.
     */
    public static boolean counts(Villager x) {
        if (!x.isAlive() || Villagers.inStasis(x) || Villagers.isActor(x)) return false;
        var tags = x.getTags();
        return !tags.contains(Travellers.TAG) && !tags.contains(CompanyOps.PRISONER_TAG) && !tags.contains(Camp.PRISONER);
    }

    /**
     * The people of {@code v} in the world now (loaded ones): those it counts as its own. Before its first count that is
     * every member nobody else counts; after it, only those marked as its own ({@link #consider} marks anyone born there
     * on its next pass), so someone who has only just come is not one of its people until they move in.
     */
    public static List<Villager> people(ServerLevel level, VillageMemory.Village v) {
        List<Villager> out = new ArrayList<>();
        for (Villager x : Villages.members(level, v.bell)) {
            if (!counts(x)) continue;
            VillageMemory.Village home = homeOf(level, x);
            if (home == v || home == null && !v.people.censused) out.add(x);
        }
        return out;
    }

    /** The beds of the village round {@code bell}: all of them, or only those nobody sleeps in ({@code free}). */
    public static int beds(ServerLevel level, BlockPos bell, boolean free) {
        VillageMemory.Village v = VillageMemory.find(level, bell);
        return (int) level.getPoiManager().getInRange(t -> t.is(PoiTypes.HOME), bell, Villages.reach(level, bell),
                free ? PoiManager.Occupancy.HAS_SPACE : PoiManager.Occupancy.ANY).filter(bed -> v == null || Villages.owns(level, v, bed.getPos())).count();
    }

    /**
     * How many live in {@code v}: everyone of its own in the world now, and everyone who was last seen in a part of it that
     * isn't loaded. Someone who died, moved away or was taken is struck off ({@link #gone}, or when they aren't where they were).
     */
    private static int enrol(ServerLevel level, VillageMemory.Village v, List<Villager> here) {
        var roll = v.people.roll;
        java.util.Set<UUID> seen = new java.util.HashSet<>();
        for (Villager x : here) {
            seen.add(x.getUUID());
            roll.put(x.getUUID(), x.blockPosition().asLong());
        }
        roll.entrySet().removeIf(e -> !seen.contains(e.getKey()) && (level.getEntity(e.getKey()) != null || loadedRound(level, BlockPos.of(e.getValue()))));
        return roll.size();
    }

    /** Whether the people of {@code at}'s chunk and those round it are all in the world: anyone last seen there would be seen now. */
    private static boolean loadedRound(ServerLevel level, BlockPos at) {
        int cx = at.getX() >> 4, cz = at.getZ() >> 4;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++)
            if (!level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(cx + dx, cz + dz))) return false;
        return true;
    }

    /** Someone left the world for good (they died, were taken, set out for another town): no town counts them now. */
    @SubscribeEvent
    public static void gone(net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent event) {
        if (!(event.getEntity() instanceof Villager x) || !(event.getLevel() instanceof ServerLevel level)) return;
        var why = x.getRemovalReason();
        if (why == null || !why.shouldDestroy()) return;   // only unloaded: still on the roll
        VillageMemory.Village v = homeOf(level, x);
        if (v != null && v.people.roll.remove(x.getUUID()) != null) VillageMemory.get(level).setDirty();
    }

    /** Counts {@code v}'s people and beds again if it is loaded. True if anything changed. */
    public static boolean count(ServerLevel level, VillageMemory.Village v) {
        if (!level.isPositionEntityTicking(v.bell)) return false;
        State s = v.people;
        List<Villager> here = people(level, v);
        Villages.measure(level, v, here);
        int n = enrol(level, v, here), beds = beds(level, v.bell, false), free = beds(level, v.bell, true);
        boolean changed = n != s.people || beds != s.beds || free != s.free;
        s.people = n;
        s.beds = beds;
        s.free = free;
        if (changed) VillageMemory.get(level).setDirty();
        return changed;
    }

    /**
     * Whether nobody is there in {@code v} now, for what the town says out loud (the radio, Trello #265): it fell; or,
     * loaded, not one villager who counts stands in it (a newcomer not yet settled still talks for it); or, not loaded,
     * its last count found nobody. A loaded town is recounted on the way.
     */
    public static boolean nobodyThere(ServerLevel level, VillageMemory.Village v) {
        if (v.fallen) return true;
        if (!level.isPositionEntityTicking(v.bell)) return v.people.people == 0;
        count(level, v);
        for (Villager x : Villages.members(level, v.bell)) if (counts(x)) return false;
        return true;
    }

    /** Whether nobody lives in {@code v}: it fell, or its last count found nobody. */
    public static boolean deserted(VillageMemory.Village v) { return v.fallen || v.people.people == 0; }

    /** The town {@code x} lives in, as they were last counted, or null (never counted, or a town since forgotten). */
    public static VillageMemory.Village homeOf(ServerLevel level, Villager x) {
        var data = x.getPersistentData();
        return data.contains(TOWN) ? VillageMemory.find(level, BlockPos.of(data.getLong(TOWN))) : null;
    }

    /** {@code x} lives in {@code v} now. */
    static void settle(Villager x, VillageMemory.Village v) {
        var data = x.getPersistentData();
        data.putLong(TOWN, v.bell.asLong());
        data.remove(ARRIVING);
        data.remove(SINCE);
        data.remove(SEEN);
        data.remove(NEWCOMER);
        x.removeTag(WANTS_HOME);
        ESCORTS.remove(x.getUUID());
    }

    // ------------------------------------------------------------------
    // Moving in
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.overworld().getGameTime() % PASS != 0) return;
        // As with boards, only in real worlds: every game test's bell is a few blocks from the next test's, and their
        // people would move between them. Tests call consider and migrate themselves.
        if (server instanceof net.minecraft.gametest.framework.GameTestServer) return;
        for (ServerLevel level : Villages.worlds(server)) {
            for (VillageMemory.Village v : VillageMemory.all(level)) consider(level, v);
            migrate(level);
        }
    }

    /**
     * One pass over {@code v} while it is loaded: who is on the road to it arrives, anyone from elsewhere who has stayed
     * near its bell long enough moves in, and its people and beds are counted (its board's Population sign follows).
     */
    public static void consider(ServerLevel level, VillageMemory.Village v) {
        if (!level.isPositionEntityTicking(v.bell)) return;
        arrivals(level, v);
        State s = v.people;
        long now = level.getGameTime();
        boolean first = !s.censused;
        Vec3 bell = Vec3.atCenterOf(v.bell);
        // The first look at it: its whole extent has to be known before its people are counted.
        if (first) Villages.measure(level, v, List.of());
        double staying = staying(v);
        // Everyone who belongs there or is near it: anyone of its own is marked as such wherever they are in it, and
        // anyone from elsewhere moves in once they have stayed in it.
        List<Villager> about = new ArrayList<>(Villages.members(level, v.bell));
        for (Villager x : level.getEntitiesOfClass(Villager.class, new AABB(v.bell).inflate(staying, 24, staying)))
            if (!about.contains(x)) about.add(x);
        for (Villager x : about) {
            if (!counts(x)) continue;
            boolean near = x.position().subtract(bell).horizontalDistanceSqr() <= staying * staying;
            VillageMemory.Village home = homeOf(level, x);
            if (home == v) { forgetArriving(x); continue; }
            // Carried through on the way somewhere else: not staying yet.
            if (EntityCarryService.isBeingCarried(x)) continue;
            // Someone who asked to be brought here moves in as soon as they are in it (Trello #276).
            if (x.getTags().contains(WANTS_HOME) && inTown(v, x)) { moveIn(level, v, x, from(level, x, home), Arrival.LED); continue; }
            // Someone from another town (unless their bed is here), or someone new whose bed or work was far away. Nobody
            // lives in a fallen town, and nobody was in an empty one when it was last counted: anyone there now came.
            boolean elsewhere = home != null ? !bedHere(level, v, x) : fromAfar(level, v, x);
            boolean newcomer = elsewhere || x.getPersistentData().getBoolean(NEWCOMER) || v.fallen || s.people == 0 && !first;
            if (!newcomer) { if (home == null) settle(x, v); continue; }
            if (!near || !stayed(x, v, now)) continue;
            moveIn(level, v, x, from(level, x, home), Arrival.STAYED);
        }
        if (!s.censused) { s.censused = true; VillageMemory.get(level).setDirty(); }
        boolean renamed = Villagers.shareName(level, v);
        if (count(level, v) || renamed) Projects.signs(level, v);
    }

    /** Whether {@code x} stands within {@code v}'s bounds. */
    static boolean inTown(VillageMemory.Village v, Villager x) { return in(v, x.blockPosition()); }

    private static boolean in(VillageMemory.Village v, BlockPos at) { return at.distSqr(v.bell) <= (long) v.reach * v.reach; }

    /** How near its bell someone has to stay to move in: anywhere in it but its very edge. */
    static double staying(VillageMemory.Village v) { return v.reach - Villages.EDGE; }

    /** The standing town (not fallen) nearest {@code at} within the band's reach, or null. */
    public static VillageMemory.Village nearestStanding(ServerLevel level, BlockPos at) {
        VillageMemory.Village best = null;
        long r = EmergencyBand.range();
        for (VillageMemory.Village v : VillageMemory.all(level))
            if (!v.fallen && v.bell.distSqr(at) <= r * r && (best == null || v.bell.distSqr(at) < best.bell.distSqr(at))) best = v;
        return best;
    }

    /**
     * {@code x} asked {@code by} to walk them to {@code to} (Trello #276): they follow {@code by} and move in at the first
     * town they come into, the one they asked for or another on the way.
     */
    public static void escort(ServerLevel level, Villager x, ServerPlayer by, VillageMemory.Village to) {
        x.addTag(WANTS_HOME);
        ESCORTS.put(x.getUUID(), new Escort(x, by, to.bell));
    }

    /** Whether {@code x} is being walked somewhere to live (tests). */
    public static boolean escorted(Villager x) { return ESCORTS.containsKey(x.getUUID()); }

    /**
     * {@code by} put {@code x} down after carrying them (Trello #280): set down inside a town that isn't theirs, they live
     * there now, with no half minute's wait.
     */
    public static void broughtIn(Villager x, ServerPlayer by) {
        if (!(x.level() instanceof ServerLevel level) || !x.isAlive() || !counts(x)) return;
        VillageMemory.Village v = townAt(level, x);
        VillageMemory.Village home = homeOf(level, x);
        if (v == null || home == v) return;
        // One of its own never counted yet (carried round their own town): simply theirs, with no welcome.
        if (home == null && !fromAfar(level, v, x) && !v.fallen && !x.getPersistentData().getBoolean(NEWCOMER)) { settle(x, v); return; }
        moveIn(level, v, x, from(level, x, home), Arrival.LED);
    }

    /** The remembered town whose bounds {@code x} stands in, the nearest if two overlap, or null. */
    static VillageMemory.Village townAt(ServerLevel level, Villager x) {
        VillageMemory.Village best = null;
        for (VillageMemory.Village v : VillageMemory.all(level))
            if (inTown(v, x) && (best == null || v.bell.distSqr(x.blockPosition()) < best.bell.distSqr(x.blockPosition()))) best = v;
        return best;
    }

    /** Every half second: those being walked to a town follow, and move in once they are in one. */
    @SubscribeEvent
    public static void escorts(ServerTickEvent.Post event) {
        if (ESCORTS.isEmpty() || event.getServer().getTickCount() % 10 != 0) return;
        for (Escort e : List.copyOf(ESCORTS.values())) {
            Villager x = e.x;
            if (!x.isAlive() || x.isRemoved() || !(x.level() instanceof ServerLevel level)) { ESCORTS.remove(x.getUUID()); continue; }
            if (EntityCarryService.isBeingCarried(x)) continue;
            VillageMemory.Village v = townAt(level, x);
            if (v != null && homeOf(level, x) != v && counts(x)) { moveIn(level, v, x, from(level, x, homeOf(level, x)), Arrival.LED); continue; }
            ServerPlayer by = e.by;
            if (by.isRemoved() || by.level() != x.level() || by.distanceToSqr(x) > 48 * 48) continue;
            if (by.distanceToSqr(x) > 3 * 3)
                x.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(by.position(), 0.7F, 2));
        }
    }

    /** Whether {@code x}, never counted anywhere, lived somewhere else: their bed (or else their work) more than {@link #ELSEWHERE} away. */
    static boolean fromAfar(ServerLevel level, VillageMemory.Village v, Villager x) {
        var brain = x.getBrain();
        for (var place : List.of(MemoryModuleType.HOME, MemoryModuleType.JOB_SITE)) {
            if (!brain.hasMemoryValue(place)) continue;
            GlobalPos at = brain.getMemory(place).orElse(null);
            if (at == null) continue;
            return at.dimension() != level.dimension() || at.pos().distSqr(v.bell) > Math.pow(Math.max(ELSEWHERE, v.reach + Villages.RADIUS), 2);
        }
        return false;
    }

    /** Whether {@code x}'s bed is in {@code v} (someone of a town next door who sleeps at this one's edge). */
    static boolean bedHere(ServerLevel level, VillageMemory.Village v, Villager x) {
        var brain = x.getBrain();
        if (!brain.hasMemoryValue(MemoryModuleType.HOME)) return false;
        GlobalPos at = brain.getMemory(MemoryModuleType.HOME).orElse(null);
        return at != null && at.dimension() == level.dimension() && in(v, at.pos());
    }

    /** Where {@code x} came from, as the town would say it. */
    static String from(ServerLevel level, Villager x, VillageMemory.Village home) {
        if (home != null) return home.name;
        var brain = x.getBrain();
        if (brain.hasMemoryValue(MemoryModuleType.HOME)) {
            GlobalPos at = brain.getMemory(MemoryModuleType.HOME).orElse(null);
            VillageMemory.Village was = at == null || at.dimension() != level.dimension() ? null : VillageMemory.near(level, at.pos());
            if (was != null) return was.name;
        }
        return "the road";
    }

    /**
     * Whether {@code x} has stayed near {@code v} for {@link #SETTLE_TICKS}; starts the count if not yet, or again if
     * they were away (not seen near it on the last pass).
     */
    static boolean stayed(Villager x, VillageMemory.Village v, long now) {
        var data = x.getPersistentData();
        boolean away = !data.contains(SEEN) || now - data.getLong(SEEN) > PASS * 2L || data.getLong(SEEN) > now;
        data.putLong(SEEN, now);
        if (away || !data.contains(ARRIVING) || data.getLong(ARRIVING) != v.bell.asLong() || !data.contains(SINCE) || data.getLong(SINCE) > now) {
            data.putLong(ARRIVING, v.bell.asLong());
            data.putLong(SINCE, now);
            return false;
        }
        return now - data.getLong(SINCE) >= SETTLE_TICKS;
    }

    private static void forgetArriving(Villager x) {
        x.getPersistentData().remove(ARRIVING);
        x.getPersistentData().remove(SINCE);
        x.getPersistentData().remove(SEEN);
    }

    /**
     * {@code x} comes to live in {@code v}, from {@code from}: whatever bed, job and meeting place they had anywhere else
     * is let go, they take a free bed here if there is one, and they are counted as its own. A town that fell or stood
     * empty lives again. Whoever brought or led them (within 24 blocks) is thanked a little.
     */
    public static void moveIn(ServerLevel level, VillageMemory.Village v, Villager x, String from, Arrival how) {
        boolean migrant = how == Arrival.MIGRANT;
        var brain = x.getBrain();
        for (var place : PLACES) {
            if (!brain.hasMemoryValue(place)) continue;
            GlobalPos at = brain.getMemory(place).orElse(null);
            if (at != null && at.dimension() == level.dimension() && in(v, at.pos())) continue;
            x.releasePoi(place);
            brain.eraseMemory(place);
        }
        boolean bed = brain.hasMemoryValue(MemoryModuleType.HOME) || claimBed(level, v, x);
        boolean revive = deserted(v);
        settle(x, v);
        State s = v.people;
        s.newcomers++;
        s.got = Days.today(level);
        String who = who(x);
        List<ServerPlayer> near = new ArrayList<>();
        for (ServerPlayer p : level.players()) if (!p.isSpectator() && p.blockPosition().distSqr(v.bell) <= 128L * 128) near.add(p);
        if (revive) {
            revive(level, v, who, near);
        } else if (how == Arrival.HOME) {
            for (ServerPlayer p : near) p.sendSystemMessage(Component.literal(who + " is back in " + v.name + ".").withStyle(ChatFormatting.GREEN));
        } else {
            String line = migrant ? who + " has come from " + from + " to help " + v.name + " grow."
                    : who + " has moved into " + v.name + (from.equals("the road") ? "" : " from " + from) + ".";
            for (ServerPlayer p : near)
                p.sendSystemMessage(Component.literal(line + (bed ? "" : " There's no bed free for them yet.")).withStyle(ChatFormatting.GREEN));
            BandChatter.news(level, v.bell, v.name + " has a new neighbour: " + who + (from.equals("the road") ? ", off the road." : ", from " + from + "."),
                    (int) Days.DAY);
        }
        for (ServerPlayer p : near)
            if ((how == Arrival.STAYED || how == Arrival.LED) && p.distanceToSqr(x) <= 24 * 24) {
                VillageMemory.thank(v, p, 1);
                Growth.kindness(level, v.bell);
            }
        Shouts.talk(level, x, revive ? "Somebody has to be first." : bed ? "So this is " + v.name + ". I could get used to it." : "A roof would be nice. I'll manage.", 80);
        VillageMemory.get(level).setDirty();
        count(level, v);
        Projects.signs(level, v);
        HeroesEvolved.LOGGER.info("{} moved into {} from {}{}", who, v.name, from, revive ? " (it lives again)" : "");
    }

    /**
     * {@code x} is taken in by the town round {@code bell} with a welcome of its own (refugees, a fugitive): they live
     * there now and take a free bed if there is one, with no second line about it. A town that stood empty lives again.
     */
    public static void takeIn(ServerLevel level, BlockPos bell, Villager x) {
        if (!x.isAlive()) return;
        VillageMemory.Village v = VillageMemory.of(level, bell);
        if (deserted(v)) { moveIn(level, v, x, "the road", Arrival.WANDERER); return; }
        if (!x.getBrain().hasMemoryValue(MemoryModuleType.HOME)) claimBed(level, v, x);
        settle(x, v);
        v.people.newcomers++;
        v.people.got = Days.today(level);
        VillageMemory.get(level).setDirty();
        count(level, v);
        Projects.signs(level, v);
    }

    /** A free bed in {@code v} for {@code x}, taken as vanilla's own villagers take one. False if there is none. */
    static boolean claimBed(ServerLevel level, VillageMemory.Village v, Villager x) {
        BlockPos bed = level.getPoiManager().take(t -> t.is(PoiTypes.HOME), (t, p) -> Villages.owns(level, v, p), v.bell, v.reach).orElse(null);
        if (bed == null) return false;
        x.getBrain().setMemory(MemoryModuleType.HOME, GlobalPos.of(level.dimension(), bed));
        return true;
    }

    /** {@code v}, fallen or empty, has someone living in it again: it is a town once more, and word gets round. */
    static void revive(ServerLevel level, VillageMemory.Village v, String who, List<ServerPlayer> near) {
        boolean fell = v.fallen;
        String since = null;
        for (VillageMemory.Entry e : v.history) if (e.outcome() == VillageMemory.Outcome.FALLEN) since = e.what();
        v.fallen = false;
        v.told.clear();
        v.people.revived = Days.today(level);
        Component line = Component.literal(v.name + " lives again. " + who + " has made a home " + (fell ? "among the ruins" : "in its empty houses")
                + ". Others may follow, if it has beds for them.").withStyle(ChatFormatting.GREEN);
        for (ServerPlayer p : near) p.sendSystemMessage(line);
        BandChatter.news(level, v.bell, "Somebody's living in " + v.name + " again. Lights in the windows"
                + (since == null ? "." : " for the first time since " + since + "."), (int) (Days.DAY * 2));
    }

    /** How a town says who someone is: their name, or "A farmer". */
    public static String who(Villager x) {
        String name = x.getName().getString();
        if (x.hasCustomName() || x.getClass() != Villager.class) return name;
        String lower = name.toLowerCase(Locale.ROOT);
        return ("aeiou".indexOf(lower.isEmpty() ? 'x' : lower.charAt(0)) >= 0 ? "An " : "A ") + lower;
    }

    // ------------------------------------------------------------------
    // Moving between towns
    // ------------------------------------------------------------------

    /**
     * Once a day, each town that would take someone ({@link #wants}) has an even chance that a busier town near it, loaded
     * now, sends someone its way.
     */
    static void migrate(ServerLevel level) {
        if (!rolls(level)) return;
        List<VillageMemory.Village> all = VillageMemory.all(level);
        for (VillageMemory.Village to : all) {
            if (!wants(level, to) || level.random.nextFloat() >= 0.5F) continue;
            VillageMemory.Village from = donor(level, to, all, false);
            if (from == null) continue;
            Villager x = goer(level, from);
            if (x != null) send(level, from, to, x);
        }
    }

    /** Whether {@code level} hasn't rolled today. It has now. */
    static boolean rolls(ServerLevel level) {
        Long today = Days.today(level);
        return !today.equals(ROLLED.put(level.dimension(), today));
    }

    /**
     * Whether {@code to} would take someone from a busier town: someone lives there (the first has to be brought), it has
     * a free bed, nobody is already on the way, and it hasn't taken anyone for {@link #MOVE_EVERY} days.
     */
    public static boolean wants(ServerLevel level, VillageMemory.Village to) {
        State s = to.people;
        return !to.fallen && s.people > 0 && s.free > 0 && s.incoming.isEmpty() && Days.today(level) - s.got >= MOVE_EVERY;
    }

    /**
     * The nearest town within {@link #MOVE_REACH} of {@code to} that can spare someone for it, loaded now and calm:
     * {@link #GIVES_FROM} people or more, {@link #GAP} more than {@code to}, and not giving again too soon
     * ({@code anyTime} skips that, for admins).
     */
    static VillageMemory.Village donor(ServerLevel level, VillageMemory.Village to, List<VillageMemory.Village> all, boolean anyTime) {
        long today = Days.today(level);
        VillageMemory.Village best = null;
        for (VillageMemory.Village from : all) {
            if (from == to || from.fallen || !level.isPositionEntityTicking(from.bell) || EmergencyBand.troubled(level, from.bell)) continue;
            if (from.bell.distSqr(to.bell) > (long) MOVE_REACH * MOVE_REACH) continue;
            int theirs = from.people.people, ours = Math.max(0, to.people.people);
            if (theirs < GIVES_FROM || theirs < ours + GAP || !anyTime && today - from.people.gave < MOVE_EVERY) continue;
            if (best == null || from.bell.distSqr(to.bell) < best.bell.distSqr(to.bell)) best = from;
        }
        return best;
    }

    /**
     * Who {@code from} can spare: a grown villager with no gift, free to go (not carried, riding or in a storm), whom no
     * player is near enough to see leave and no player has named; someone without a job first. Never the mayor: an MCA
     * mayor has a name MCA gave, not a player, so the named-villager rule below doesn't keep them.
     */
    static Villager goer(ServerLevel level, VillageMemory.Village from) {
        List<Villager> can = new ArrayList<>();
        for (Villager x : people(level, from)) {
            if (x.isBaby() || GiftedMobs.isGifted(x) || GiftedVillagers.gift(x) != null || x.isPassenger() || x.isVehicle()
                    || EntityCarryService.isBeingCarried(x) || x.isSleeping() || Mayors.isMayor(x)
                    || com.jayptucker.heroesevolved.town.Shops.trade(x) != null) continue;
            if (x.getPersistentData().contains(VillagerMeltdown.TAG) || x.getPersistentData().contains(Overloads.TAG)) continue;
            if (x.hasCustomName() && x.getClass() == Villager.class) continue;   // someone a player named stays where they are
            boolean seen = false;
            for (ServerPlayer p : level.players()) if (!p.isSpectator() && p.distanceToSqr(x) <= UNSEEN * UNSEEN) seen = true;
            if (!seen) can.add(x);
        }
        can.sort(Comparator.comparing((Villager x) -> x.getBrain().hasMemoryValue(MemoryModuleType.JOB_SITE)));
        return can.isEmpty() ? null : can.getFirst();
    }

    /** {@code x} leaves {@code from} for {@code to}, to help it grow. True if they set out. */
    public static boolean send(ServerLevel level, VillageMemory.Village from, VillageMemory.Village to, Villager x) {
        String who = who(x);
        if (!travel(level, x, to, from.name, from.bell)) return false;
        from.people.gave = Days.today(level);
        count(level, from);
        Projects.signs(level, from);
        BandChatter.news(level, from.bell, who + " is off down the road from " + from.name + " to " + to.name + ". They say " + to.name
                + " could use the hands.", (int) Days.DAY);
        return true;
    }

    /**
     * {@code x} sets out for {@code to} from {@code fromBell}: they let go of every bed and job, are saved whole, and
     * leave the world. They arrive after the walk ({@link #WALK_PACE}), when {@code to} is next loaded
     * ({@link #arrivals}). A wanderer left behind on the way to a town comes this way too. False if they can't be saved.
     */
    public static boolean travel(ServerLevel level, Villager x, VillageMemory.Village to, String fromName, BlockPos fromBell) {
        if (x.isPassenger()) x.stopRiding();
        for (var place : PLACES) {
            if (x.getBrain().hasMemoryValue(place)) x.releasePoi(place);
            x.getBrain().eraseMemory(place);
        }
        forgetArriving(x);
        // Off their old town's roll now: once they no longer say where they lived, nothing else could strike them off.
        VillageMemory.Village left = homeOf(level, x);
        if (left != null) left.people.roll.remove(x.getUUID());
        x.getPersistentData().remove(TOWN);
        x.removeTag(Travellers.TAG);
        CompoundTag body = new CompoundTag();
        if (!x.save(body)) return false;
        double d = Math.sqrt(fromBell.distSqr(to.bell));
        long due = Days.clock(level) + Math.max(SHORTEST_WALK, (long) (d / WALK_PACE * 20));
        to.people.incoming.add(new Migrant(body, who(x), fromBell.asLong(), fromName, due, false));
        if (!x.isRemoved()) {
            Villagers.leaving(x);
            x.discard();
        }
        VillageMemory.get(level).setDirty();
        HeroesEvolved.LOGGER.info("{} set out from {} for {}", who(x), fromName, to.name);
        return true;
    }

    /** Whoever on the road to {@code v} is due comes up the road into it (it is loaded and not in trouble). */
    static void arrivals(ServerLevel level, VillageMemory.Village v) {
        State s = v.people;
        if (s.incoming.isEmpty() || EmergencyBand.troubled(level, v.bell)) return;
        long clock = Days.clock(level);
        for (Migrant m : List.copyOf(s.incoming)) {
            if (clock < m.due()) continue;
            if (arrive(level, v, m)) { s.incoming.remove(m); VillageMemory.get(level).setDirty(); }
        }
    }

    /**
     * {@code m} comes into {@code v}: themselves again (name, job, trades, look), at the edge of town on the side they came
     * from, walking in, and moving in at once. True when they are here (or can't be made, and are forgotten).
     */
    static boolean arrive(ServerLevel level, VillageMemory.Village v, Migrant m) {
        Villager x = EntityType.create(m.body(), level).filter(e -> e instanceof Villager).map(e -> (Villager) e).orElse(null);
        if (x == null) {
            HeroesEvolved.LOGGER.warn("{} never reached {}: they couldn't be made again", m.name(), v.name);
            return true;
        }
        if (level.getEntity(x.getUUID()) != null) x.setUUID(UUID.randomUUID());   // their old body is somehow still about
        Vec3 at = edge(level, v, BlockPos.of(m.from()));
        x.moveTo(at.x, at.y, at.z, (float) Math.toDegrees(Math.atan2(-(v.bell.getX() + .5 - at.x), v.bell.getZ() + .5 - at.z)), 0);
        x.setDeltaMovement(Vec3.ZERO);
        for (var place : PLACES) x.getBrain().eraseMemory(place);
        Villager in = Villagers.returning(level, x);
        if (in == null) return false;
        moveIn(level, v, in, m.fromName(), m.home() ? Arrival.HOME : Arrival.MIGRANT);
        in.getBrain().setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(v.bell, 0.55F, 4));
        return true;
    }

    /** Where someone coming from {@code from} reaches {@code v}: 36 blocks out on that side, on the ground, where it ticks. */
    static Vec3 edge(ServerLevel level, VillageMemory.Village v, BlockPos from) {
        Vec3 bell = Vec3.atBottomCenterOf(v.bell);
        Vec3 dir = Vec3.atBottomCenterOf(from).subtract(bell).multiply(1, 0, 1);
        if (dir.lengthSqr() < 1) dir = new Vec3(1, 0, 0);
        dir = dir.normalize();
        for (int out = 36; out >= 8; out -= 7) {
            Vec3 at = CompanyOps.ground(level, bell.x + dir.x * out, bell.z + dir.z * out, bell.y);
            if (level.isPositionEntityTicking(BlockPos.containing(at))) return at;
        }
        return CompanyOps.ground(level, bell.x + 2, bell.z, bell.y);
    }

    // ------------------------------------------------------------------
    // What a town says about it
    // ------------------------------------------------------------------

    /**
     * Towns that need people, within {@code reach} of {@code at}: fallen or empty ones first (someone has to be first),
     * then those with free beds and the fewest people; nearest first within each. Never one in trouble.
     */
    public static List<VillageMemory.Village> wanting(ServerLevel level, BlockPos at, int reach) {
        List<VillageMemory.Village> out = new ArrayList<>();
        for (VillageMemory.Village v : VillageMemory.all(level)) {
            if (v.bell.distSqr(at) > (long) reach * reach || EmergencyBand.troubled(level, v.bell)) continue;
            State s = v.people;
            if (deserted(v) || s.free > 0 && s.people >= 0 && s.people < s.beds) out.add(v);
        }
        out.sort(Comparator.comparing((VillageMemory.Village v) -> !deserted(v)).thenComparingInt(v -> Math.max(0, v.people.people))
                .thenComparingDouble(v -> v.bell.distSqr(at)));
        return out;
    }

    /** Other remembered towns within the band's reach of {@code v}, nearest first. */
    public static List<VillageMemory.Village> neighbours(ServerLevel level, VillageMemory.Village v) {
        long r = EmergencyBand.range();
        List<VillageMemory.Village> out = new ArrayList<>();
        for (VillageMemory.Village o : VillageMemory.all(level)) if (o != v && o.bell.distSqr(v.bell) <= r * r) out.add(o);
        out.sort(Comparator.comparingDouble(o -> o.bell.distSqr(v.bell)));
        return out;
    }

    /** One sentence on how many live in {@code v}, as people say it (a wanderer, the population command). */
    public static String populationLine(VillageMemory.Village v) {
        State s = v.people;
        if (v.fallen) return "Nobody's lived there since it fell.";
        if (s.people < 0) return "Don't know how many live there.";
        if (s.people == 0) return "Nobody lives there now.";
        String n = s.people == 1 ? "One person lives there" : s.people + " people live there";
        return n + (s.free > 0 ? ", with " + s.free + (s.free == 1 ? " bed" : " beds") + " going spare." : ", and every bed's taken.");
    }

    /** The board's Population sign: how many live there, its beds, and whether it can take more. */
    public static String[] populationSign(VillageMemory.Village v) {
        State s = v.people;
        String people = v.fallen ? "Fallen" : s.people < 0 ? "Not counted" : s.people == 0 ? "Nobody lives here"
                : s.people + (s.people == 1 ? " person" : " people");
        String beds = s.beds < 0 ? "" : s.beds == 0 ? "No beds" : s.beds + " beds, " + Math.max(0, s.free) + " free";
        String status = !s.incoming.isEmpty() ? s.incoming.size() + " on the way"
                : deserted(v) ? "Bring people here" : s.free > 0 ? "Room for " + s.free + " more" : s.beds >= 0 ? "Needs more homes" : "";
        return new String[]{"Population", people, beds, status};
    }

    /** The board's Neighbours sign: the three nearest towns, how many live in each and which way. */
    public static String[] neighboursSign(ServerLevel level, VillageMemory.Village v) {
        String[] lines = {"Neighbours", "", "", ""};
        List<VillageMemory.Village> near = neighbours(level, v);
        if (near.isEmpty()) { lines[2] = "None known"; return lines; }
        for (int i = 0; i < Math.min(3, near.size()); i++) {
            VillageMemory.Village o = near.get(i);
            String count = o.fallen ? "fallen" : o.people.people < 0 ? "?" : o.people.people == 0 ? "empty" : String.valueOf(o.people.people);
            String way = Growth.compass(v.bell, o.bell);
            String shortWay = way.replace("north", "N").replace("south", "S").replace("east", "E").replace("west", "W").replace("-", "");
            // Widest first: the word, then a bare 0 for an empty town so the way still fits, then no way at all.
            String line = o.name + " " + count + " " + shortWay;
            if (Projects.width(line) > Projects.SIGN_WIDTH && count.equals("empty")) line = o.name + " 0 " + shortWay;
            if (Projects.width(line) > Projects.SIGN_WIDTH) line = o.name + " " + count;
            while (Projects.width(line) > Projects.SIGN_WIDTH && line.length() > 4) line = line.substring(0, line.length() - 1);
            lines[1 + i] = line;
        }
        return lines;
    }

    // ------------------------------------------------------------------
    // Admin
    // ------------------------------------------------------------------

    /** One line on the town nearest {@code at} and everyone on the road (admin status, the population command). */
    public static String describe(ServerLevel level, BlockPos at) {
        int road = 0;
        for (VillageMemory.Village v : VillageMemory.all(level)) road += v.people.incoming.size();
        VillageMemory.Village v = nearest(level, at);
        if (v == null) return "No remembered village near here. " + road + " on the road between towns.";
        count(level, v);
        State s = v.people;
        StringBuilder b = new StringBuilder(v.name + " (" + EmergencyBand.coords(v.bell) + "): " + (v.fallen ? "fallen" : s.people < 0 ? "not counted yet" : s.people + " people")
                + ", " + Math.max(0, s.beds) + " beds (" + Math.max(0, s.free) + " free), " + s.newcomers + " moved in"
                + (s.revived >= 0 ? ", lived again on day " + s.revived : "") + (wants(level, v) ? ", would take someone" : "") + ".");
        for (Migrant m : s.incoming) {
            float days = Math.max(0, m.due() - Days.clock(level)) / (float) Days.DAY;
            b.append(" ").append(m.name()).append(" on the way from ").append(m.fromName()).append(days <= 0 ? " (due now)." : String.format(Locale.ROOT, " (%.1f days).", days));
        }
        return b.append(" ").append(road).append(" on the road in all.").toString();
    }

    /** The remembered town nearest {@code at} within the band's reach, or null. */
    public static VillageMemory.Village nearest(ServerLevel level, BlockPos at) {
        VillageMemory.Village best = null;
        long r = EmergencyBand.range();
        for (VillageMemory.Village v : VillageMemory.all(level))
            if (v.bell.distSqr(at) <= r * r && (best == null || v.bell.distSqr(at) < best.bell.distSqr(at))) best = v;
        return best;
    }

    /** Everyone staying near the town nearest {@code at} who would move in does so now (admin). What happened. */
    public static String settleNow(ServerLevel level, BlockPos at) {
        VillageMemory.Village v = nearest(level, at);
        if (v == null) return "No remembered village near here.";
        if (!level.isPositionEntityTicking(v.bell)) return v.name + " isn't loaded.";
        int before = v.people.newcomers;
        long now = level.getGameTime();
        for (Villager x : level.getEntitiesOfClass(Villager.class, new AABB(v.bell).inflate(staying(v), 24, staying(v)), Settlers::counts)) {
            x.getPersistentData().putLong(ARRIVING, v.bell.asLong());
            x.getPersistentData().putLong(SINCE, now - SETTLE_TICKS);
            x.getPersistentData().putLong(SEEN, now);
        }
        consider(level, v);
        int moved = v.people.newcomers - before;
        return moved == 0 ? "Nobody near " + v.name + " is from elsewhere; " + v.people.people + " live there." : moved + " moved into " + v.name + ".";
    }

    /** Someone from the busiest town near the one nearest {@code at} sets out for it, due at once (admin). */
    public static String migrateNow(ServerLevel level, BlockPos at) {
        VillageMemory.Village to = nearest(level, at);
        if (to == null) return "No remembered village near here.";
        for (VillageMemory.Village v : VillageMemory.all(level)) count(level, v);
        VillageMemory.Village from = donor(level, to, VillageMemory.all(level), true);
        if (from == null) return "No loaded town within " + MOVE_REACH + " blocks of " + to.name + " has " + GIVES_FROM + "+ people and "
                + GAP + " more than it to spare.";
        Villager x = goer(level, from);
        if (x == null) return from.name + " has nobody free to go (or everyone is in sight of a player).";
        String who = who(x);
        if (!send(level, from, to, x)) return who + " couldn't set out.";
        arriveNow(level);
        return who + " set out from " + from.name + " for " + to.name + "; due now" + (level.isPositionEntityTicking(to.bell)
                ? "." : ", arriving when " + to.name + " is next loaded.");
    }

    /** Everyone on the road arrives as soon as their town is loaded; those already loaded now (admin). */
    public static String arriveNow(ServerLevel level) {
        long clock = Days.clock(level);
        int n = 0;
        for (VillageMemory.Village v : VillageMemory.all(level)) {
            v.people.incoming.replaceAll(m -> m.dueNow(clock));
            n += v.people.incoming.size();
            arrivals(level, v);
        }
        VillageMemory.get(level).setDirty();
        return n == 0 ? "Nobody is on the road." : n + " on the road made due; those whose town is loaded are there now.";
    }

    /** How many are on the road between towns. */
    public static int onRoad(ServerLevel level) {
        int n = 0;
        for (VillageMemory.Village v : VillageMemory.all(level)) n += v.people.incoming.size();
        return n;
    }

    /** Everyone on the road turns back for the town they left (admin cancel). How many. */
    public static int turnBack(ServerLevel level) {
        int n = 0;
        long clock = Days.clock(level);
        for (VillageMemory.Village v : VillageMemory.all(level)) {
            for (Migrant m : List.copyOf(v.people.incoming)) {
                VillageMemory.Village home = VillageMemory.find(level, BlockPos.of(m.from()));
                if (home == null || home == v || m.home()) continue;
                v.people.incoming.remove(m);
                home.people.incoming.add(new Migrant(m.body(), m.name(), v.bell.asLong(), v.name, clock, true));
                n++;
            }
        }
        if (n > 0) VillageMemory.get(level).setDirty();
        return n;
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) { ROLLED.clear(); ESCORTS.clear(); }
}
