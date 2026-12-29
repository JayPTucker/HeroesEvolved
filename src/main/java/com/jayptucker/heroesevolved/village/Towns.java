package com.jayptucker.heroesevolved.village;

import com.jayptucker.heroesevolved.HeroesEvolved;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.StructureTags;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * One village, one town (December 2026). A village was remembered by its bell, but one village can have several: vanilla's
 * {@code plains_meeting_point_3} has two, and modded houses add more (Iron's Spellbooks' priest house has one in its tower).
 * Each bell became a town of its own with its own notice board, side by side. Now:
 * <ul>
 *     <li>{@link #same} is the one question "are these bells one village": the same village structure, or (when a structure
 *     can't tell them apart) bells within {@link #NEAR} blocks. {@link VillageMemory#of} asks it before naming a new town,
 *     so a second bell joins the town that is already there.</li>
 *     <li>{@link #duplicates} finds towns already made twice, and {@link #merge} folds the smaller into the larger: its
 *     history, standing, homes, orders and gathered materials move over, its board comes down (only the board's own
 *     blocks, never a player's; the chest's contents go into the kept board's chest) and its bell answers to the kept town
 *     from then on ({@code VillageMemory.absorbed}). Growth's pass runs it by itself on loaded villages; the admin console's
 *     "Duplicate towns" row and {@code /heroesevolved village towns [merge]} run it now.</li>
 * </ul>
 */
public final class Towns {
    /** Bells this close (across the ground) with no village structure telling them apart are one village. */
    public static final int NEAR = 24;
    /** How often Growth's pass looks for towns made twice, in ticks. */
    static final int EVERY = 1200;

    /** Game-test areas where the {@link #NEAR} rule applies (on the game-test server it applies nowhere else). */
    private static final List<AABB> TRIALS = new CopyOnWriteArrayList<>();

    private Towns() {}

    /** One town made twice: the one it keeps, the one it folds in, and why it can't yet (null if it can). */
    public record Pair(VillageMemory.Village keep, VillageMemory.Village fold, String waiting) {}

    // ------------------------------------------------------------------
    // The question
    // ------------------------------------------------------------------

    /** Whether the bells at {@code a} and {@code b} belong to one village. */
    public static boolean same(ServerLevel level, BlockPos a, BlockPos b) {
        if (a.equals(b)) return true;
        long dx = a.getX() - b.getX(), dz = a.getZ() - b.getZ();
        if (dx * dx + dz * dz > (long) Villages.FURTHEST * Villages.FURTHEST) return false;
        StructureStart sa = start(level, a), sb = start(level, b);
        if (sa != null && sb != null)
            return sa == sb || sa.getChunkPos().equals(sb.getChunkPos()) && sa.getStructure() == sb.getStructure();
        return dx * dx + dz * dz <= (long) NEAR * NEAR && near(level, a, b);
    }

    /** The village structure with a piece at {@code bell}, or null (none, or its chunk isn't loaded: never load one). */
    static StructureStart start(ServerLevel level, BlockPos bell) {
        if (!level.hasChunkAt(bell)) return null;
        StructureStart s = level.structureManager().getStructureWithPieceAt(bell, StructureTags.VILLAGE);
        return s.isValid() ? s : null;
    }

    /** Whether {@code pos} (in a loaded chunk) is on the ground of a village the world was generated with. */
    static boolean generatedAt(ServerLevel level, BlockPos pos) {
        var villages = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE).getTag(StructureTags.VILLAGE);
        if (villages.isEmpty()) return false;
        for (StructureStart s : level.structureManager().startsForStructure(new net.minecraft.world.level.ChunkPos(pos),
                x -> villages.get().stream().anyMatch(h -> h.value() == x))) {
            var box = s.getBoundingBox();
            if (s.isValid() && pos.getX() >= box.minX() && pos.getX() <= box.maxX() && pos.getZ() >= box.minZ() && pos.getZ() <= box.maxZ()) return true;
        }
        return false;
    }

    private static boolean near(ServerLevel level, BlockPos a, BlockPos b) {
        if (!(level.getServer() instanceof net.minecraft.gametest.framework.GameTestServer)) return true;
        // Every test's bell stands a few blocks from the next test's; they are separate villages unless a test says so.
        for (AABB box : TRIALS) if (box.contains(a.getCenter()) && box.contains(b.getCenter())) return true;
        return false;
    }

    /** Game tests: bells inside {@code box} follow the real-world rule. */
    public static void trial(AABB box) { TRIALS.add(box); }

    /** Game tests: {@code box} is done. */
    public static void endTrial(AABB box) { TRIALS.remove(box); }

    /** The remembered town {@code bell} belongs to, other than one at {@code bell} itself: the nearest, or null. */
    static VillageMemory.Village sibling(ServerLevel level, Iterable<VillageMemory.Village> towns, BlockPos bell) {
        VillageMemory.Village best = null;
        for (VillageMemory.Village v : towns)
            if (!v.bell.equals(bell) && same(level, v.bell, bell) && (best == null || v.bell.distSqr(bell) < best.bell.distSqr(bell))) best = v;
        return best;
    }

    // ------------------------------------------------------------------
    // Finding towns made twice
    // ------------------------------------------------------------------

    /** Every town made twice in {@code level}, each with the town it would be folded into. */
    public static List<Pair> duplicates(ServerLevel level) {
        List<VillageMemory.Village> towns = new ArrayList<>(VillageMemory.all(level));
        towns.removeIf(v -> v.fallen);
        towns.sort(BIGGER);
        List<Pair> out = new ArrayList<>();
        List<VillageMemory.Village> taken = new ArrayList<>();
        for (int i = 0; i < towns.size(); i++) {
            VillageMemory.Village keep = towns.get(i);
            if (taken.contains(keep)) continue;
            for (int j = i + 1; j < towns.size(); j++) {
                VillageMemory.Village fold = towns.get(j);
                if (taken.contains(fold) || !same(level, keep.bell, fold.bell)) continue;
                taken.add(fold);
                out.add(new Pair(keep, fold, waiting(level, keep, fold)));
            }
        }
        return out;
    }

    /** The larger town first: a board, then its tier, then what it built and who lives there, then how far its project got. */
    static final Comparator<VillageMemory.Village> BIGGER = Comparator
            .comparing((VillageMemory.Village v) -> v.board == null)
            .thenComparing(v -> -v.tier)
            .thenComparing(v -> -(v.houses + v.homes.size() + v.owned.size() + v.orders.size()))
            .thenComparing(v -> -progress(v))
            .thenComparing(v -> -v.history.size())
            .thenComparing(v -> v.firstDay < 0 ? Long.MAX_VALUE : v.firstDay)
            .thenComparing(v -> v.bell.asLong());

    private static float progress(VillageMemory.Village v) {
        Projects.Project p = v.project;
        if (p == null || p.stage == Projects.Stage.DONE) return 0;
        return p.stage == Projects.Stage.GATHERING ? p.fraction() : 1 + p.stage.ordinal();
    }

    private static boolean active(Projects.Project p) { return p != null && p.stage != Projects.Stage.DONE; }

    /** Why {@code fold} can't be folded into {@code keep} yet, or null. */
    static String waiting(ServerLevel level, VillageMemory.Village keep, VillageMemory.Village fold) {
        if (!level.isPositionEntityTicking(keep.bell) || !level.isPositionEntityTicking(fold.bell)) return "waits for both bells to be loaded";
        if (fold.board != null && keep.board != null)
            for (Projects.Cell c : Projects.layout(fold.board, Projects.wood(Growth.kind(level, fold.bell))))
                if (!level.hasChunkAt(c.pos())) return "waits for its board to be loaded";
        if (active(fold.project) && fold.project.stage == Projects.Stage.BUILDING && active(keep.project)
                && (keep.project.stage == Projects.Stage.BUILDING || keep.paused != null))
            return "waits for one of them to finish building";
        return null;
    }

    // ------------------------------------------------------------------
    // Folding one into the other
    // ------------------------------------------------------------------

    /** Folds every town made twice that can be now. How many were folded. */
    public static int mergeAll(ServerLevel level) {
        int n = 0;
        for (Pair p : duplicates(level))
            if (p.waiting() == null && VillageMemory.remembers(level, p.keep().bell) && VillageMemory.remembers(level, p.fold().bell)
                    && merge(level, p.keep(), p.fold())) n++;
        return n;
    }

    /** Growth's pass: now and then, folds what it can. */
    static void tick(ServerLevel level) {
        if (level.getGameTime() % EVERY != 0) return;
        int n = mergeAll(level);
        if (n > 0) HeroesEvolved.LOGGER.info("Folded {} village town(s) that had been made twice", n);
    }

    /** Folds {@code fold} into {@code keep}. False if it can't yet ({@link #waiting}). */
    public static boolean merge(ServerLevel level, VillageMemory.Village keep, VillageMemory.Village fold) {
        if (keep == fold || waiting(level, keep, fold) != null) return false;
        VillageMemory data = VillageMemory.get(level);
        String keptName = keep.name, foldedName = fold.name;
        // Its market packs up; the kept town holds its own.
        if (fold.market != null) Markets.close(level, fold, false);
        // What happened to it, who it owes and what it knows.
        keep.history.addAll(fold.history);
        keep.history.sort(Comparator.comparingLong(VillageMemory.Entry::day));
        fold.standing.forEach((id, s) -> keep.standing.merge(id, s, Integer::sum));
        fold.names.forEach(keep.names::putIfAbsent);
        for (BlockPos m : fold.memorials) if (!keep.memorials.contains(m)) keep.memorials.add(m);
        for (UUID id : fold.busts) if (!keep.busts.contains(id)) keep.busts.add(id);
        for (UUID id : fold.told) if (!keep.told.contains(id)) keep.told.add(id);
        // Its heroes' statues stand for the kept town now: a figure no town remembers pulls itself down. One not loaded
        // is still remembered through the folded bell, which answers to the kept town.
        for (Statues.Statue s : fold.statues) {
            Statues.Statue mine = Statues.of(keep, s.hero);
            if (mine != null && !s.raised()) continue;                       // owed by both: once is enough
            if (mine != null && !mine.raised()) keep.statues.remove(mine);   // one standing outranks one still owed
            keep.statues.add(s);
            if (s.figure != null && level.getEntity(s.figure) instanceof HeroStatue figure) figure.cast(s, keep.bell);
        }
        // Old memorials and busts it never turned into statues are the kept town's to turn now.
        if (!fold.statued) keep.statued = false;
        // Its mayor's thanks (after the statues: a lapsing thanks puts the hero's up).
        Mayors.fold(level, keep, fold);
        // How it grew.
        keep.houses += fold.houses;
        keep.sheltered += fold.sheltered;
        keep.kindness.addAll(fold.kindness);
        keep.kindness.sort(Long::compare);
        while (keep.kindness.size() > 20) keep.kindness.removeFirst();
        if (fold.firstDay >= 0 && (keep.firstDay < 0 || fold.firstDay < keep.firstDay)) keep.firstDay = fold.firstDay;
        keep.lastGrowth = Math.max(keep.lastGrowth, fold.lastGrowth);
        keep.lastWear = Math.max(keep.lastWear, fold.lastWear);
        keep.lastLeave = Math.max(keep.lastLeave, fold.lastLeave);
        keep.tier = Math.max(keep.tier, fold.tier);
        keep.marketHeld = Math.max(keep.marketHeld, fold.marketHeld);
        keep.marketNews = Math.max(keep.marketNews, fold.marketNews);
        keep.connected.addAll(fold.connected);
        keep.replaced.addAll(fold.replaced);
        keep.unbuilt.addAll(fold.unbuilt);
        keep.baselined |= fold.baselined;
        keep.people.fold(fold.people);
        keep.reach = Math.max(keep.reach, fold.reach);
        for (Projects.Home h : fold.homes)
            if (keep.homes.stream().noneMatch(k -> k.origin().equals(h.origin()))) keep.homes.add(h);
        // Its residents: homes players own, homes on order, owners still to be told.
        fold.owned.forEach(keep.owned::putIfAbsent);
        for (UUID id : fold.orders) if (!keep.orders.contains(id) && !keep.owned.containsKey(id)) keep.orders.add(id);
        keep.waking.addAll(fold.waking);
        // Its projects: nothing anyone gave is lost.
        fold(keep, fold.project);
        fold(keep, fold.paused);
        if (keep.planned == null) keep.planned = fold.planned;
        // Its board comes down, or becomes the kept town's if that has none.
        if (keep.board == null) keep.board = fold.board;
        else if (fold.board != null)
            takeDown(level, fold, level.hasChunkAt(keep.board.chest())
                    && level.getBlockEntity(keep.board.chest()) instanceof ChestBlockEntity c ? c : null);
        // Sites it was building or mending carry on for the kept town; its bell answers to the kept town from now on.
        Rebuild.rekey(level, fold.bell, keep.bell);
        data.absorb(fold, keep);
        Projects.forgotten(fold.bell);
        Repairs.forgotten(fold.bell);
        Projects.signs(level, keep);
        data.setDirty();
        Component line = Component.literal(foldedName + " was always part of " + keptName + ": its notice board has come down,"
                + " and everything given to it counts for " + keptName + ".").withStyle(ChatFormatting.GRAY);
        for (ServerPlayer p : level.players()) if (p.blockPosition().distSqr(keep.bell) <= 96 * 96) p.sendSystemMessage(line);
        HeroesEvolved.LOGGER.info("Village {} (bell {}) folded into {} (bell {})", foldedName, fold.bell.toShortString(), keptName,
                keep.bell.toShortString());
        return true;
    }

    /** Hands {@code p} (the folded town's project or the one it set aside) to {@code keep}, so nothing gathered is lost. */
    private static void fold(VillageMemory.Village keep, Projects.Project p) {
        if (!active(p)) return;
        if (!active(keep.project)) { keep.project = p; return; }
        // One being built stays the current project, its site carrying on (waiting() made sure the kept town isn't
        // building and has its set-aside slot free); the kept town's own waits its turn.
        if (p.stage == Projects.Stage.BUILDING && keep.project.stage != Projects.Stage.BUILDING && keep.paused == null) {
            keep.paused = keep.project;
            keep.project = p;
            return;
        }
        if (keep.paused == null) { keep.paused = p; return; }
        // Both slots are full (waiting() has held back anything still building): a home on order waits its turn, and
        // what was gathered counts toward the kept project wherever it needs it.
        if (p.owner != null && !keep.orders.contains(p.owner) && !keep.owned.containsKey(p.owner)) keep.orders.addFirst(p.owner);
        Projects.Project into = keep.project.stage == Projects.Stage.GATHERING ? keep.project : keep.paused;
        p.have.forEach((m, n) -> { if (into.need(m) > 0) into.have.merge(m, n, Float::sum); });
        into.givers.addAll(p.givers);
    }

    /** Takes {@code fold}'s board down, for good ({@link #takeDown(ServerLevel, Projects.Board, String, Container)}). */
    private static void takeDown(ServerLevel level, VillageMemory.Village fold, Container to) {
        Projects.Board b = fold.board;
        fold.board = null;
        takeDown(level, b, Growth.kind(level, fold.bell), to);
    }

    /** Takes down {@code b}, a board of a {@code kind} village: only its own blocks, never a player's; its chest's things go to {@code to} (or drop). */
    static void takeDown(ServerLevel level, Projects.Board b, String kind, Container to) {
        if (level.getBlockEntity(b.chest()) instanceof ChestBlockEntity from && !PlayerBuilt.is(level, b.chest())) {
            for (int i = 0; i < from.getContainerSize(); i++) {
                ItemStack s = from.removeItemNoUpdate(i);
                if (s.isEmpty()) continue;
                if (to != null) s = HopperBlockEntity.addItem(null, to, s, null);
                if (!s.isEmpty()) from.setItem(i, s);   // dropped where it stood when the chest comes down
            }
            from.setChanged();
        }
        List<Projects.Cell> cells = new ArrayList<>(Projects.layout(b, Projects.wood(kind)));
        java.util.Collections.reverse(cells);   // chest and signs first, posts last
        for (Projects.Cell c : cells) {
            if (!level.hasChunkAt(c.pos()) || PlayerBuilt.is(level, c.pos()) || !level.getBlockState(c.pos()).is(c.state().getBlock())) continue;
            // The chest drops anything that didn't fit as it goes, and tells a chest a player joined to it that it is single again.
            level.setBlock(c.pos(), Blocks.AIR.defaultBlockState(), c.state().is(Blocks.CHEST) ? Block.UPDATE_ALL : Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
    }

    // ------------------------------------------------------------------
    // Admin
    // ------------------------------------------------------------------

    /** Makes a town of the bell nearest {@code at}, whoever put it there: the only way to have one that wasn't generated. */
    public static String found(ServerLevel level, BlockPos at) {
        BlockPos bell = level.getPoiManager().findClosest(t -> t.is(net.minecraft.world.entity.ai.village.poi.PoiTypes.MEETING), at,
                Villages.RADIUS, net.minecraft.world.entity.ai.village.poi.PoiManager.Occupancy.ANY).orElse(null);
        if (bell == null) return "No bell within " + Villages.RADIUS + " blocks to found a town round.";
        VillageMemory.Village v = VillageMemory.find(level, bell);
        if (v != null) return v.name + " already stands here.";
        return VillageMemory.rememberApart(level, bell).name + " is founded round the bell at " + bell.toShortString()
                + ". Its board goes up and its people are counted within a few seconds.";
    }

    /**
     * Forgets the town at {@code at} that isn't a generated village (a player's home that became one before December
     * 2026): its board and statues come down, another mod's village there goes too, and its bell never makes a town again.
     */
    public static String forget(ServerLevel level, BlockPos at) {
        VillageMemory.Village v = VillageMemory.near(level, at);
        if (v == null) return "No town here to forget.";
        if (!level.hasChunkAt(v.bell)) return v.name + "'s bell isn't loaded. Stand nearer to it.";
        if (generatedAt(level, v.bell)) return v.name + " was generated with the world, so it stays. Only a town made from a player's own bell can be forgotten.";
        if (v.market != null) Markets.close(level, v, false);
        if (v.board != null) takeDown(level, v, null);
        VillageMemory.forget(level, v.bell);
        PlayerBuilt.mark(level, v.bell);
        VillageMemory.get(level).homeBell(v.bell, true);
        Villagers.forgetTown(level, v.bell);
        return v.name + " is a home again, not a town. Everyone there keeps their bed and their family.";
    }

    /** One line per town made twice, for the console and {@code /heroesevolved village towns}. */
    public static List<String> describe(ServerLevel level) {
        List<String> out = new ArrayList<>();
        for (Pair p : duplicates(level))
            out.add(p.fold().name + " (bell " + p.fold().bell.toShortString() + ") is part of " + p.keep().name + " (bell "
                    + p.keep().bell.toShortString() + ", " + Math.round(Math.sqrt(p.fold().bell.distSqr(p.keep().bell))) + " blocks away): "
                    + (p.waiting() == null ? "ready to fold in" : p.waiting()) + ".");
        return out;
    }

    /** The console row's status. */
    public static String status(MinecraftServer server) {
        ServerLevel level = server.overworld();
        List<Pair> found = duplicates(level);
        long ready = found.stream().filter(p -> p.waiting() == null).count();
        return VillageMemory.all(level).size() + " town(s) remembered. " + (found.isEmpty()
                ? "No village has been made into two towns."
                : found.size() + " town(s) are part of another village's town (" + ready + " ready to fold in): "
                + String.join(" ", describe(level)))
                + " Growth folds them in by itself once both bells are loaded; Merge now folds every ready one: the larger town"
                + " keeps its name, tier, projects and residents, the other's board comes down (never a player's blocks) and"
                + " its chest's things move to the kept board.";
    }

    /** The console's Merge now: folds every ready one in the Overworld and says what's left. */
    public static String mergeNow(MinecraftServer server) {
        ServerLevel level = server.overworld();
        int n = mergeAll(level);
        int left = duplicates(level).size();
        return "Folded " + n + " town(s) into the village they belong to." + (left > 0 ? " " + left
                + " still waiting: " + String.join(" ", describe(level)) : "");
    }

    /** Whether any town in the Overworld was made twice. */
    public static boolean any(MinecraftServer server) { return !duplicates(server.overworld()).isEmpty(); }
}
