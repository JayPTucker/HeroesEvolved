package com.jayptucker.heroesevolved.town;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.flare.FlareNews;
import com.jayptucker.heroesevolved.flare.FlareNews.Stage;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.village.PlayerBuilt;
import com.jayptucker.heroesevolved.village.Projects;
import com.jayptucker.heroesevolved.village.Repairs;
import com.jayptucker.heroesevolved.village.Shouts;
import com.jayptucker.heroesevolved.village.VillageMemory;
import com.jayptucker.heroesevolved.village.Villages;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A town with the sun coming (the user, December 21, 2026: "towns empty out and shops are looted toward the end"). With
 * three days left its shops shut at noon with half on the shelves, there are no market days, and people nail boards over
 * their windows; on the last day nobody opens, everybody is indoors, and one shop after another has its windows put in when
 * no one is standing by. Once the flare is turned the boards come down and the town mends what was broken, for nothing. Only
 * the building's own windows are ever touched: never a chest, never a place a player has built in or owns. Where nothing may
 * break blocks (the mobGriefing rule) the shops only shut. What the player sees: {@code docs/the-director.md}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class LastDays extends SavedData {
    private static final String NAME = HeroesEvolved.MOD_ID + "_last_days";
    /** How often a town goes on to its next building, and how far a player must be for its windows to go in. */
    static final int EVERY = 100, UNSEEN = 12;
    /** How many of a broken shop's windows go, of ten. */
    private static final int GONE = 7;
    /** What a shop has left to sell. */
    static final int SHELVES = 3;

    /** By their town's bell: the houses boarded up and the shops broken into, each by its corner. */
    private final Map<Long, Set<Long>> boarded = new HashMap<>(), broken = new HashMap<>();

    /** One thing to do to one block, and when. */
    record Job(ServerLevel level, BlockPos at, BlockState to, boolean smash) {}
    static final ArrayDeque<Job> JOBS = new ArrayDeque<>();

    private LastDays() {}

    public static LastDays get(ServerLevel level) { return level.getDataStorage().computeIfAbsent(new Factory<>(LastDays::new, LastDays::load), NAME); }

    // ------------------------------------------------------------------
    // How things stand
    // ------------------------------------------------------------------

    private static Stage stage(ServerLevel level) { return level.dimension() == NewWorld.WORLD ? FlareNews.stage(level.getServer()) : Stage.TURNED; }
    /** The last three days: short hours, thin shelves, boards going up, no markets. */
    public static boolean late(ServerLevel level) { Stage s = stage(level); return s == Stage.DAYS || shut(s); }
    /** The last day and after it hits: nothing opens and everyone is indoors. */
    public static boolean shut(ServerLevel level) { return shut(stage(level)); }
    private static boolean shut(Stage s) { return s == Stage.LAST_DAY || s == Stage.HIT; }

    public static int broken(ServerLevel level, BlockPos bell) { return get(level).broken.getOrDefault(bell.asLong(), Set.of()).size(); }
    public static int boarded(ServerLevel level, BlockPos bell) { return get(level).boarded.getOrDefault(bell.asLong(), Set.of()).size(); }

    // ------------------------------------------------------------------
    // Each tick
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        int now = event.getServer().getTickCount();
        if (now % 3 == 0) work();
        if (now % EVERY != 31) return;
        ServerLevel level = NewWorld.world(event.getServer());
        if (level == null || level.players().isEmpty()) return;
        for (VillageMemory.Village v : Shops.towns(level)) pass(level, v);
    }

    /** One look at {@code v}: people sent in, and the next house or shop. */
    static void pass(ServerLevel level, VillageMemory.Village v) { pass(level, v, stage(level)); }
    static void pass(ServerLevel level, VillageMemory.Village v, Stage stage) {
        if (shut(stage) && level.isDay()) indoors(level, v);
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING) || JOBS.stream().anyMatch(j -> j.level == level)) return;
        LastDays data = get(level);
        if (stage == Stage.DAYS || shut(stage)) {
            if (!data.board(level, v, stage)) if (shut(stage)) data.smash(level, v);
        } else if (data.boarded.containsKey(v.bell().asLong()) || data.broken.containsKey(v.bell().asLong())) data.mend(level, v);
    }

    /** Everyone caught in the open goes home. */
    private static void indoors(ServerLevel level, VillageMemory.Village v) {
        for (Villager x : Villages.members(level, v.bell()))
            if (x.isAlive() && !x.isTrading() && !x.isSleeping() && Dialogue.with(x) == null && level.canSeeSky(BlockPos.containing(x.getEyePosition()))) Shouts.shelter(x);
    }

    /** The town's own buildings under {@code folder}, nearest the bell first. */
    private static List<Projects.Home> buildings(ServerLevel level, VillageMemory.Village v, String folder) {
        List<Projects.Home> out = new ArrayList<>(Projects.pieces(level, v));
        out.removeIf(h -> !h.template().getPath().startsWith("town/" + folder + "/"));
        out.sort(Comparator.comparingDouble(h -> h.origin().distSqr(v.bell())));
        return out;
    }

    /** Boards over the next house's windows: every other house with days to go, all of them on the last. Whether one was done. */
    private boolean board(ServerLevel level, VillageMemory.Village v, Stage stage) {
        Set<Long> done = boarded.getOrDefault(v.bell().asLong(), Set.of());
        for (Projects.Home h : buildings(level, v, "houses")) {
            if (done.contains(h.origin().asLong()) || stage == Stage.DAYS && (Math.floorMod(h.origin().getX() * 31 + h.origin().getZ() * 17, 7) & 1) == 0) continue;
            List<BlockPos> windows = windows(level, v, h);
            if (windows == null) continue;
            note(boarded, v, h);
            for (BlockPos at : windows) JOBS.add(new Job(level, at, board(level.getBlockState(at)), false));
            return true;
        }
        return false;
    }

    /** The next shop's windows go in, if nobody is near enough to stop it. */
    private boolean smash(ServerLevel level, VillageMemory.Village v) {
        Set<Long> done = broken.getOrDefault(v.bell().asLong(), Set.of());
        for (Projects.Home h : buildings(level, v, "shops")) {
            if (done.contains(h.origin().asLong())) continue;
            List<BlockPos> windows = windows(level, v, h);
            if (windows == null || windows.isEmpty() || level.players().stream().anyMatch(p -> !p.isSpectator() && windows.stream().anyMatch(w -> p.blockPosition().closerThan(w, UNSEEN)))) continue;
            // What the town was like before: anything missing from here on is damage.
            if (!v.baselined()) Repairs.check(level, v);
            note(broken, v, h);
            for (BlockPos at : windows) if (Math.floorMod(at.hashCode() * 0x9E3779B9 >> 9, 10) < GONE) JOBS.add(new Job(level, at, Blocks.AIR.defaultBlockState(), true));
            doors(level, v, h, true);
            return true;
        }
        return false;
    }
    /** Leaves {@code h}'s street doors standing open, or shuts them. */
    private static void doors(ServerLevel level, VillageMemory.Village v, Projects.Home h, boolean open) {
        for (Map.Entry<BlockPos, BlockState> e : Repairs.wanted(level, v, h).entrySet()) {
            BlockState drawn = e.getValue();
            if (!(drawn.getBlock() instanceof DoorBlock) || !level.hasChunkAt(e.getKey()) || drawn.getValue(DoorBlock.HALF) != DoubleBlockHalf.LOWER || drawn.getValue(DoorBlock.FACING).getAxis() != front(h)) continue;
            BlockState now = level.getBlockState(e.getKey());
            if (now.getBlock() instanceof DoorBlock d && now.getValue(DoorBlock.OPEN) != open) d.setOpen(null, level, now, e.getKey(), open);
        }
    }
    /** The axis its street door faces along: a drawing faces north. */
    private static Direction.Axis front(Projects.Home h) { return h.rotation().rotate(Direction.NORTH).getAxis(); }

    /**
     * It is over: boards down, and builders sent to every broken shop. Each building stays on its list until that is seen to be
     * done: whoever comes home first stands at one end of the town while the other isn't loaded, and may walk off again before
     * the last board is down. Struck off at once, those houses stayed boarded up for good.
     */
    private void mend(ServerLevel level, VillageMemory.Village v) {
        Set<Long> up = boarded.getOrDefault(v.bell().asLong(), Set.of()), down = broken.getOrDefault(v.bell().asLong(), Set.of()), stillUp = new HashSet<>(), stillDown = new HashSet<>();
        for (Projects.Home h : Projects.pieces(level, v)) {
            long at = h.origin().asLong();
            boolean boards = up.contains(at), smashed = down.contains(at);
            if (!boards && !smashed) continue;
            Map<BlockPos, BlockState> drawn = level.hasChunkAt(h.origin()) ? Repairs.wanted(level, v, h) : null;
            if (drawn == null || !drawn.keySet().stream().allMatch(level::hasChunkAt)) {
                if (boards) stillUp.add(at);
                if (smashed) stillDown.add(at);
                continue;
            }
            if (boards) for (Map.Entry<BlockPos, BlockState> e : drawn.entrySet())
                if (window(e.getValue()) && boards(level.getBlockState(e.getKey())) && !PlayerBuilt.is(level, e.getKey())) {
                    JOBS.add(new Job(level, e.getKey(), e.getValue(), false));
                    stillUp.add(at);
                }
            if (smashed) {
                doors(level, v, h, false);
                Repairs.plan(level, v, h);
            }
        }
        left(boarded, v, stillUp);
        left(broken, v, stillDown);
        setDirty();
    }
    private static void left(Map<Long, Set<Long>> in, VillageMemory.Village v, Set<Long> homes) { if (homes.isEmpty()) in.remove(v.bell().asLong()); else in.put(v.bell().asLong(), homes); }
    private void note(Map<Long, Set<Long>> in, VillageMemory.Village v, Projects.Home h) { in.computeIfAbsent(v.bell().asLong(), k -> new HashSet<>()).add(h.origin().asLong()); setDirty(); }

    // ------------------------------------------------------------------
    // Windows
    // ------------------------------------------------------------------

    private static boolean window(BlockState s) { return s.is(Tags.Blocks.GLASS_PANES) || s.is(Tags.Blocks.GLASS_BLOCKS); }
    private static boolean boards(BlockState s) { return s.is(Blocks.SPRUCE_TRAPDOOR) || s.is(Blocks.SPRUCE_PLANKS); }

    /** The windows {@code h} has on its first floor and still has, lowest first; null if it isn't all loaded or a player has built in it. */
    private static List<BlockPos> windows(ServerLevel level, VillageMemory.Village v, Projects.Home h) {
        List<BlockPos> out = new ArrayList<>();
        for (Map.Entry<BlockPos, BlockState> e : Repairs.wanted(level, v, h).entrySet()) {
            if (!level.hasChunkAt(e.getKey()) || PlayerBuilt.is(level, e.getKey())) return null;
            if (window(e.getValue()) && level.getBlockState(e.getKey()).is(e.getValue().getBlock())) out.add(e.getKey().immutable());
        }
        int first = out.stream().mapToInt(BlockPos::getY).min().orElse(0);
        out.removeIf(p -> p.getY() > first + 2);
        out.sort(Comparator.<BlockPos>comparingInt(BlockPos::getY).thenComparingInt(p -> p.getX() + p.getZ()));
        return out;
    }

    /** What is nailed over a window: a board flat across a pane, planks where the glass is a whole block. */
    private static BlockState board(BlockState window) {
        if (!(window.getBlock() instanceof IronBarsBlock)) return Blocks.SPRUCE_PLANKS.defaultBlockState();
        boolean alongX = window.getValue(IronBarsBlock.EAST) || window.getValue(IronBarsBlock.WEST);
        return Blocks.SPRUCE_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.OPEN, true).setValue(TrapDoorBlock.FACING, alongX ? Direction.NORTH : Direction.EAST);
    }

    /** The next pane of whatever is being done. */
    private static void work() {
        Job j = JOBS.poll();
        if (j == null || !j.level.hasChunkAt(j.at)) return;
        BlockState now = j.level.getBlockState(j.at);
        if (j.smash) { if (window(now)) j.level.destroyBlock(j.at, false); return; }
        if (!window(now) && !boards(now)) return;
        // A pane goes back knowing its neighbours, as the drawing's own were settled.
        j.level.setBlock(j.at, Block.updateFromNeighbourShapes(j.to, j.level, j.at), Block.UPDATE_ALL);
        j.level.playSound(null, j.at, window(j.to) ? SoundEvents.WOOD_BREAK : SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1, .8F + j.level.random.nextFloat() * .3F);
    }
    /** Everything under way done at once (tests, previews). */
    static void hurry() { while (!JOBS.isEmpty()) work(); }

    // ------------------------------------------------------------------

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) { tag.put("boarded", write(boarded)); tag.put("broken", write(broken)); return tag; }
    private static ListTag write(Map<Long, Set<Long>> from) {
        ListTag list = new ListTag();
        from.forEach((bell, homes) -> { CompoundTag t = new CompoundTag(); t.putLong("bell", bell); t.putLongArray("homes", homes.stream().mapToLong(Long::longValue).toArray()); list.add(t); });
        return list;
    }
    private static LastDays load(CompoundTag tag, HolderLookup.Provider registries) {
        LastDays d = new LastDays();
        read(tag.getList("boarded", Tag.TAG_COMPOUND), d.boarded);
        read(tag.getList("broken", Tag.TAG_COMPOUND), d.broken);
        return d;
    }
    private static void read(ListTag list, Map<Long, Set<Long>> to) {
        for (Tag x : list) { Set<Long> homes = new HashSet<>(); for (long l : ((CompoundTag) x).getLongArray("homes")) homes.add(l); to.put(((CompoundTag) x).getLong("bell"), homes); }
    }

    @SubscribeEvent public static void stop(ServerStoppingEvent event) { hurry(); }
}
