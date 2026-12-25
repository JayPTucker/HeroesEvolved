package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.client.effects.setpiece.BuildArt;
import com.jayptucker.heroesevolved.client.hole.DriftFilm;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.network.ClientScreenTintState;
import com.jayptucker.heroesevolved.newworld.LandingSpots;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.newworld.NewWorldGen;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.items.IItemHandler;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.regex.Pattern;

/**
 * Builds from the old world in a real modpack ({@code tools/modpack-check.py <instance> --builds}, docs/falling-builds.md): a
 * hut, a room with every block of the pack that keeps things (filled), one of every block there is, and a walled town hundreds of
 * blocks wide made of the pack's own ({@code --town 512x200}), each marked and copied as an admin does it, seen adrift with twenty
 * more, and brought down in the new world as the pack makes it. How long and how much memory each part took, what came through of
 * every kind of store, and what was in it: {@code builds-pack/report.txt} and {@code stores.tsv} in the game folder.
 */
// (Both its sides run in a client's game: on a real server, which compiles this in for the multiplayer check, its class can't even be loaded.)
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class BuildsPackCheck {
    private BuildsPackCheck() {}

    static final boolean ON = Boolean.getBoolean("heroes.preview.buildspack");
    /** Which are brought down, in this order. */
    private static final List<String> NAMES = List.of(System.getProperty("heroes.check.builds", "hut,stores,all,town").split(","));
    private static final String AGAIN = System.getProperty("heroes.check.again", "");
    private static final int SIDE, TALL;
    static { String[] size = System.getProperty("heroes.check.town", "512x200").split("x"); SIDE = Integer.parseInt(size[0]); TALL = Integer.parseInt(size[1]); }
    /** Never put down: what fills the world by itself, or takes the game down in a mod's own code. */
    private static final Pattern SKIP = Pattern.compile("copycats:|recipebook_never|ae2:debug_|mycelial");
    private static final BlockPos HUT = new BlockPos(20000, -60, 20000), STORES = new BlockPos(20200, -60, 20000), ALL = new BlockPos(20400, -60, 20000), TOWN = new BlockPos(21000, 90, 21000), CELLS = new BlockPos(20100, -60, 20000);
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS;

    // ------------------------------------------------------------------
    // The server's side
    // ------------------------------------------------------------------

    private record Box(BlockPos min, BlockPos max) {}
    private static final Map<String, Box> BOXES = new HashMap<>();
    private static final ArrayDeque<Runnable> WORK = new ArrayDeque<>();
    private static volatile int working;

    /** What one kind of store had in it, and what came of it. */
    private static final class Kept {
        final String how;
        final Salvage.Fate fate;
        int before, items, landed, after, ash, whole;
        String opened = "";
        Kept(String how, Salvage.Fate fate) { this.how = how; this.fate = fate; }
    }
    private static final Map<String, Kept> KEPT = new TreeMap<>();
    /** What would keep only things of its own kind, and doesn't come through. */
    private static final List<String> PICKY = new ArrayList<>();
    /** The pack's own building blocks and stores, for the town. */
    private static final List<BlockState> WALLS = new ArrayList<>(), CHESTS = new ArrayList<>();
    private static int kinds, refused;

    static List<ItemStack> inside(ServerLevel level, BlockPos pos) {
        List<ItemStack> out = new ArrayList<>();
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) return out;
        if (be instanceof Container c) { for (int i = 0; i < c.getContainerSize(); i++) if (!c.getItem(i).isEmpty()) out.add(c.getItem(i)); return out; }
        // (Some show what they hold on one side only.)
        for (Direction side : SIDES) {
            IItemHandler h = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, be.getBlockState(), be, side);
            List<ItemStack> here = new ArrayList<>();
            if (h != null) for (int i = 0; i < h.getSlots(); i++) if (!h.getStackInSlot(i).isEmpty()) here.add(h.getStackInSlot(i));
            if (here.size() > out.size()) out = here;
        }
        return out;
    }
    private static final Direction[] SIDES = {null, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.EAST, Direction.WEST, Direction.DOWN};

    /** Puts a few stacks in what stands at {@code pos}. "" if nothing can be kept there, else how. */
    private static String fill(ServerLevel level, BlockPos pos) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) return "";
        List<ItemStack> things = List.of(new ItemStack(Items.IRON_INGOT, 16), new ItemStack(Items.BREAD, 8), new ItemStack(Items.OAK_LOG, 20), new ItemStack(Items.COAL, 12));
        if (be instanceof Container c && c.getContainerSize() > 0) {
            for (int i = 0, k = 0; i < c.getContainerSize() && k < things.size(); i++) if (c.canPlaceItem(i, things.get(k))) c.setItem(i, things.get(k++).copy());
            be.setChanged();
            return "container";
        }
        String how = "";
        for (Direction side : SIDES) {
            IItemHandler h = level.getCapability(Capabilities.ItemHandler.BLOCK, pos, be.getBlockState(), be, side);
            if (h == null || h.getSlots() == 0) continue;
            how = "handler";
            boolean took = false;
            for (ItemStack thing : things) { ItemStack left = thing.copy(); for (int i = 0; i < h.getSlots() && !left.isEmpty(); i++) left = h.insertItem(i, left, false); took |= left.getCount() < thing.getCount(); }
            if (took) break;
        }
        be.setChanged();
        return how;
    }

    private static void put(ServerLevel level, BlockPos p, BlockState s) { level.setBlock(p, s, FLAGS); }
    private static void put(ServerLevel level, BlockPos p, Block b) { put(level, p, b.defaultBlockState()); }

    private static void load(ServerLevel level, Box b) { for (int x = b.min.getX() >> 4; x <= b.max.getX() >> 4; x++) for (int z = b.min.getZ() >> 4; z <= b.max.getZ() >> 4; z++) level.getChunk(x, z); }

    /** Everything is put up, a piece at a time. */
    private static void make(ServerLevel level) {
        NewWorldGen.Rules rules = NewWorldGen.rules();
        WORK.add(() -> {
            Box b = new Box(HUT.offset(-2, -3, -2), HUT.offset(6, 5, 6));
            load(level, b);
            for (int x = 0; x < 5; x++) for (int z = 0; z < 5; z++) for (int y = 0; y < 4; y++)
                if (y == 3 || (x == 0 || z == 0 || x == 4 || z == 4) && !(z == 0 && x == 2 && y < 2)) put(level, HUT.offset(x, y, z), y == 3 ? Blocks.SPRUCE_PLANKS : Blocks.OAK_PLANKS);
            put(level, HUT.offset(1, 0, 3), Blocks.CHEST);
            put(level, HUT.offset(3, 0, 3), Blocks.BARREL);
            fill(level, HUT.offset(1, 0, 3));
            // A freezer with its fridge on it, as that mod's own item puts them, and the stove that came back a stack short.
            int k = 0;
            for (String id : List.of("cfm:freezer_light", "cfm:freezer_dark", "refurbished_furniture:light_stove", "refurbished_furniture:dark_stove", "cookingforblockheads:red_oven", "occultism:storage_controller")) {
                Block it = BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse(id));
                BlockPos at = HUT.offset(1 + k % 3, k < 3 ? 0 : 2, 1 + k / 3);
                k++;
                if (it == Blocks.AIR) continue;
                put(level, at, it);
                fill(level, at);
                if (id.contains("freezer")) { put(level, at.above(), BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse(id.replace("freezer", "fridge")))); fill(level, at.above()); }
                note("BEFORE " + id + ": " + inside(level, at) + (id.contains("freezer") ? "; the fridge on it " + inside(level, at.above()) : "") + ", stands by its own rule: " + level.getBlockState(at).canSurvive(level, at));
            }
            fill(level, HUT.offset(3, 0, 3));
            BOXES.put("hut", b);
        });
        if (NAMES.contains("cells")) {
            ServerPlayer p = level.getServer().getPlayerList().getPlayers().getFirst();
            PackCells.note = BuildsPackCheck::note;
            p.teleportTo(level, CELLS.getX() + 20, -52, CELLS.getZ() - 6, 0, 30);
            later(level, 40, () -> PackCells.put(level, p, CELLS));
            later(level, 100, () -> PackCells.join(level));
            later(level, 140, () -> {
                BOXES.put("cells", new Box(CELLS.offset(0, 0, 0), CELLS.offset(PackCells.WIDE - 1, 4, PackCells.DEEP - 1)));
                PackCells.PUT.forEach((at, id) -> { PackCells.BEFORE.put(at, PackCells.read(level, at)); note("BEFORE " + id + ": " + PackCells.BEFORE.get(at)); write("cells.txt", "BEFORE " + id + " " + PackCells.saved(level, at)); });
            });
        }
        List<Block> every = new ArrayList<>();
        for (Block b : BuiltInRegistries.BLOCK) if (!b.defaultBlockState().isAir() && !SKIP.matcher(BuiltInRegistries.BLOCK.getKey(b).toString()).find()) every.add(b);
        kinds = every.size();
        // A room of every store: on floors of stone, three apart so that nothing joins up.
        WORK.add(() -> load(level, new Box(STORES.offset(-2, 0, -2), STORES.offset(62, 0, 62))));
        int[] n = {0};
        for (int from = 0; from < every.size(); from += 200) {
            List<Block> some = every.subList(from, Math.min(every.size(), from + 200));
            WORK.add(() -> {
                for (Block b : some) {
                    BlockState s = b.defaultBlockState();
                    String id = BuiltInRegistries.BLOCK.getKey(b).toString();
                    try {
                        if (!id.startsWith("minecraft:") && !s.hasBlockEntity() && s.isCollisionShapeFullBlock(EmptyBlockGetter.INSTANCE, BlockPos.ZERO) && s.canOcclude() && Salvage.fate(s, rules) == Salvage.Fate.MAY) WALLS.add(s);
                        if (!s.hasBlockEntity()) continue;
                        BlockPos at = STORES.offset(n[0] % 20 * 3 + 1, n[0] / 400 * 4, n[0] / 20 % 20 * 3 + 1);
                        put(level, at, s);
                        String how = fill(level, at);
                        List<ItemStack> in = how.isEmpty() ? List.of() : inside(level, at);
                        if (in.isEmpty()) {
                            // (A disk drive takes only disks: nothing of ours stays in it, but a player's would.)
                            if (!how.isEmpty() && Salvage.fate(s, rules) != Salvage.Fate.KEPT) PICKY.add(id);
                            put(level, at, Blocks.AIR);
                            continue;
                        }
                        Kept k = new Kept(how, Salvage.fate(s, rules));
                        k.before = in.size();
                        k.items = in.stream().mapToInt(ItemStack::getCount).sum();
                        KEPT.put(id, k);
                        if (!id.startsWith("minecraft:") && k.fate == Salvage.Fate.KEPT) CHESTS.add(s);
                        n[0]++;
                    } catch (Throwable broken) { refused++; note("REFUSED " + id + ": " + broken); }
                }
            });
        }
        WORK.add(() -> {
            int floors = (n[0] - 1) / 400 + 1;
            for (int f = 0; f <= floors; f++) for (int x = 0; x < 60; x++) for (int z = 0; z < 60; z++) put(level, STORES.offset(x, f * 4 - 1, z), Blocks.STONE_BRICKS);
            for (int y = 0; y < floors * 4; y++) for (int i = 0; i < 60; i++) if (i % 6 != 3) { put(level, STORES.offset(i, y, -1), Blocks.BRICKS); put(level, STORES.offset(i, y, 60), Blocks.BRICKS); put(level, STORES.offset(-1, y, i), Blocks.BRICKS); put(level, STORES.offset(60, y, i), Blocks.BRICKS); }
            BOXES.put("stores", new Box(STORES.offset(-1, -3, -1), STORES.offset(60, floors * 4 - 1, 60)));
            note("STORES " + n[0] + " kinds of block keep things, of " + kinds + "; " + refused + " refused to be put down or filled");
        });
        // Everything there is, side by side.
        if (NAMES.contains("all")) WORK.add(() -> load(level, new Box(ALL.offset(-2, 0, -2), ALL.offset(82, 0, 82))));
        if (NAMES.contains("all")) for (int from = 0; from < every.size(); from += 200) {
            int first = from;
            WORK.add(() -> {
                for (int i = first; i < Math.min(every.size(), first + 200); i++) {
                    BlockPos at = ALL.offset(i % 40 * 2, i / 1600 * 3, i / 40 % 40 * 2);
                    try { put(level, at, every.get(i)); } catch (Throwable broken) { note("REFUSED " + BuiltInRegistries.BLOCK.getKey(every.get(i)) + ": " + broken); }
                }
            });
        }
        if (NAMES.contains("all")) WORK.add(() -> {
            int floors = (every.size() - 1) / 1600 + 1;
            for (int f = 0; f <= floors; f++) for (int x = 0; x < 80; x++) for (int z = 0; z < 80; z++) put(level, ALL.offset(x, f * 3 - 1, z), Blocks.SMOOTH_STONE);
            BOXES.put("all", new Box(ALL.offset(-1, -3, -1), ALL.offset(80, floors * 3, 80)));
        });
        if (NAMES.contains("town")) town(level, TOWN, SIDE, TALL);
    }

    /** Once the world is {@code ticks} older than now (nothing else is put up meanwhile). */
    private static void later(ServerLevel level, int ticks, Runnable what) {
        long at = level.getGameTime() + ticks;
        Runnable[] wait = {null};
        wait[0] = () -> { if (level.getGameTime() < at) WORK.addFirst(wait[0]); else what.run(); };
        WORK.add(wait[0]);
    }

    /** How high the ground is there. */
    private static int hill(int x, int z) { return (int) Math.round(9 * Math.sin(x / 41.0) * Math.cos(z / 53.0) + 4 * Math.sin((x + z) / 19.0)); }

    /** The walled town of {@code GreatBuildGameTests}, of the pack's own blocks, with the pack's stores in its keep. */
    private static void town(ServerLevel level, BlockPos at, int side, int tall) {
        int edge = 6, keep = Math.max(24, side / 4), k0 = (side - keep) / 2, k1 = k0 + keep - 1, base = hill(side / 2, side / 2);
        Random random = new Random(5);
        List<BlockState> own = new ArrayList<>();
        WORK.add(() -> { for (int i = 0; i < 240 && !WALLS.isEmpty(); i++) own.add(WALLS.get(random.nextInt(WALLS.size()))); });
        for (int cx = 0; cx < side; cx += 16) { int x0 = cx; WORK.add(() -> load(level, new Box(at.offset(x0, 0, 0), at.offset(Math.min(side, x0 + 16) - 1, 0, side - 1)))); }
        for (int xx = 0; xx < side; xx++) {
            int x = xx;
            WORK.add(() -> {
                BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
                for (int z = 0; z < side; z++) {
                    int g = hill(x, z);
                    for (int y = -20; y < g; y++) put(level, p.set(at.getX() + x, at.getY() + y, at.getZ() + z), y == g - 1 ? Blocks.GRASS_BLOCK : y > g - 5 ? Blocks.DIRT : Blocks.STONE);
                    int ring = Math.min(Math.min(x, z), Math.min(side - 1 - x, side - 1 - z)) - edge;
                    if (ring >= 0 && ring < 3) for (int y = g; y < g + 14 + (ring == 0 && (x + z) % 4 < 2 ? 2 : 0); y++) put(level, p.set(at.getX() + x, at.getY() + y, at.getZ() + z), ring == 1 && y < g + 12 ? Blocks.COBBLESTONE : Blocks.STONE_BRICKS);
                    if (x < k0 || x > k1 || z < k0 || z > k1) continue;
                    int kx = x - k0, kz = z - k0;
                    boolean wall = kx < 2 || kz < 2 || kx > keep - 3 || kz > keep - 3 || kx % 12 == 6 || kz % 12 == 6;
                    for (int y = Math.min(g, base); y < base + tall; y++) {
                        int f = Math.floorMod(y - base, 6);
                        boolean door = f > 0 && f < 4 && (kx % 12 == 0 || kz % 12 == 0), window = f > 1 && f < 5 && (kx < 2 || kz < 2 || kx > keep - 3 || kz > keep - 3) && (kx + kz) % 6 == 3;
                        p.set(at.getX() + x, at.getY() + y, at.getZ() + z);
                        if (f == 0) put(level, p, Blocks.DARK_OAK_PLANKS);
                        else if (wall && !door) put(level, p, window ? Blocks.YELLOW_STAINED_GLASS.defaultBlockState() : own.isEmpty() ? Blocks.DEEPSLATE_BRICKS.defaultBlockState() : own.get(Math.floorMod(Math.floorDiv(y - base, 6) * 7, own.size())));
                        else if (f == 1 && kx % 12 == 9 && kz % 12 == 9) {
                            BlockState store = CHESTS.isEmpty() ? Blocks.BARREL.defaultBlockState() : CHESTS.get(Math.floorMod(kx * 31 + kz * 17 + y * 7, CHESTS.size()));
                            try { put(level, p, store); fill(level, p.immutable()); } catch (Throwable broken) { note("REFUSED in the town " + store + ": " + broken); }
                        }
                    }
                }
            });
        }
        for (int hx = edge + 6; hx + 10 < side - edge - 4; hx += 14) {
            int h0 = hx;
            WORK.add(() -> {
                BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
                for (int hz = edge + 6; hz + 10 < side - edge - 4; hz += 14) {
                    if (h0 + 11 >= k0 - 3 && h0 <= k1 + 3 && hz + 11 >= k0 - 3 && hz <= k1 + 3) continue;
                    int floor = hill(h0 + 5, hz + 5), high = 5 + (h0 * 7 + hz * 3) % 9;
                    BlockState wall = own.isEmpty() ? Blocks.BRICKS.defaultBlockState() : own.get(Math.floorMod(h0 * 13 + hz * 5, own.size()));
                    for (int x = 0; x < 10; x++) for (int z = 0; z < 10; z++) {
                        boolean side0 = x == 0 || z == 0 || x == 9 || z == 9;
                        for (int y = Math.min(hill(h0 + x, hz + z), floor); y <= floor + high; y++) if (side0 && !(x == 4 && z == 0 && y > floor && y < floor + 3) || y == floor || y == floor + high) put(level, p.set(at.getX() + h0 + x, at.getY() + y, at.getZ() + hz + z), y == floor ? Blocks.SPRUCE_PLANKS.defaultBlockState() : wall);
                        put(level, p.set(at.getX() + h0 + x, at.getY() + floor + high + 1 + Math.min(x, 9 - x), at.getZ() + hz + z), Blocks.RED_TERRACOTTA);
                    }
                }
            });
        }
        int[] along = {edge + 1, side / 2, side - edge - 2};
        for (int tx : along) for (int tz : along) if (tx != side / 2 || tz != side / 2) WORK.add(() -> {
            BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
            int g = hill(tx, tz), top = g + 22 + tall / 5;
            for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) for (int y = g - 3; y < top; y++) {
                double r = Math.hypot(x, z);
                if (r <= 6.3 && (r > 4.4 || (y - g) % 7 == 0)) put(level, p.set(at.getX() + tx + x, at.getY() + y, at.getZ() + tz + z), r > 4.4 ? Blocks.STONE_BRICKS : Blocks.OAK_PLANKS);
            }
        });
        WORK.add(() -> {
            BOXES.put("town", new Box(at.offset(0, -20, 0), at.offset(side - 1, tall + 24, side - 1)));
            // Twenty more to hang round them: parts of it, of every size.
            for (int i = 0; i < 20; i++) { int w = 6 + i * i / 2, x = 20 + i * 11 % Math.max(1, side - w - 30), z = 20 + i * 37 % Math.max(1, side - w - 30); BOXES.put("part" + i, new Box(at.offset(x, -6, z), at.offset(x + w, 20 + i * 2, z + w))); }
        });
    }

    // ------------------------------------------------------------------
    // How long, how much
    // ------------------------------------------------------------------

    private static volatile String phase = "start";
    private static final Map<String, List<Integer>> TICKS = new java.util.concurrent.ConcurrentHashMap<>(), FRAMES = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Map<String, Long> MOST = new java.util.concurrent.ConcurrentHashMap<>(), OWN = new java.util.concurrent.ConcurrentHashMap<>(), BEGAN = new java.util.concurrent.ConcurrentHashMap<>(), ENDED = new java.util.concurrent.ConcurrentHashMap<>();
    private static final List<String> ORDER = java.util.Collections.synchronizedList(new ArrayList<>());
    private static long tickFrom, frameLast;

    private static long used() { Runtime r = Runtime.getRuntime(); return r.totalMemory() - r.freeMemory() >> 20; }

    private static void phase(String to) {
        ENDED.put(phase, System.nanoTime());
        phase = to;
        if (!ORDER.contains(to)) { ORDER.add(to); BEGAN.put(to, System.nanoTime()); }
        frameLast = 0;
    }

    private static Path out() { return Minecraft.getInstance().gameDirectory.toPath().resolve("builds-pack"); }
    private static synchronized void note(String line) {
        PreviewQuiet.report("BUILDS_PACK " + line);
        try { Files.createDirectories(out()); Files.writeString(out().resolve("report.txt"), line + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND); } catch (IOException ignored) {}
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST) public static void before(ServerTickEvent.Pre event) { if (ON) tickFrom = System.nanoTime(); }
    @SubscribeEvent(priority = EventPriority.LOWEST) public static void after(ServerTickEvent.Post event) {
        if (!ON) return;
        TICKS.computeIfAbsent(phase, k -> java.util.Collections.synchronizedList(new ArrayList<>())).add((int) ((System.nanoTime() - tickFrom) / 10_000));
        OWN.merge(phase, Math.max(BuildFalls.slowest, BuildKeeper.slowest) / 10_000, Math::max);
        BuildFalls.slowest = BuildKeeper.slowest = 0;
        if (Boolean.getBoolean("heroes.check.weigh")) sample(event.getServer().overworld());
        MOST.merge(phase, used(), Math::max);
        for (long from = System.nanoTime(); !WORK.isEmpty() && System.nanoTime() - from < 150_000_000L; ) {
            Runnable next = WORK.poll();
            try { next.run(); if (WORK.peek() == next) break; } catch (Throwable broken) { note("FAIL while putting it up: " + broken); broken.printStackTrace(); }
        }
        working = WORK.size();
    }

    private static synchronized void write(String file, String line, boolean... more) { try { Files.createDirectories(out()); Files.writeString(out().resolve(file), line + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND); } catch (IOException ignored) {} }

    /** Once a second: what the last clearing-up left in memory, and how many chunks wait to be written down. */
    private static void sample(ServerLevel level) {
        if (level.getServer().getTickCount() % 10 != 0) return;
        long kept = java.lang.management.ManagementFactory.getMemoryPoolMXBeans().stream().filter(p -> p.getName().contains("Old Gen")).mapToLong(p -> p.getUsage().getUsed()).sum() >> 20;
        int waiting = -1;
        try {
            var worker = net.minecraft.world.level.chunk.storage.ChunkStorage.class.getDeclaredField("worker");
            worker.setAccessible(true);
            Object io = worker.get(level.getChunkSource().chunkMap);
            for (var f : io.getClass().getDeclaredFields()) if (Map.class.isAssignableFrom(f.getType())) { f.setAccessible(true); waiting = ((Map<?, ?>) f.get(io)).size(); }
        } catch (ReflectiveOperationException | RuntimeException broken) { write("memory.tsv", "" + broken); }
        write("memory.tsv", phase + "\t" + level.getServer().getTickCount() + "\t" + used() + "\t" + kept + "\t" + level.getChunkSource().getLoadedChunksCount() + "\t" + waiting);
    }

    /** What is really kept in memory now, and by what (the game stops for some seconds; only with heroes.check.weigh). */
    private static void weigh(String when) {
        if (!Boolean.getBoolean("heroes.check.count")) return;
        try {
            String all = (String) java.lang.management.ManagementFactory.getPlatformMBeanServer().invoke(new javax.management.ObjectName("com.sun.management:type=DiagnosticCommand"), "gcClassHistogram", new Object[] {new String[0]}, new String[] {String[].class.getName()});
            note("WEIGHED " + when + ": " + used() + " MB in use");
            write("weighed.txt", "== " + when + ": " + used() + " MB\n" + all.lines().limit(75).collect(java.util.stream.Collectors.joining("\n")), true);
        } catch (Exception broken) { note("FAIL weighing: " + broken); }
        frameLast = 0;
    }

    private static String over(List<Integer> hundredths) {
        if (hundredths == null || hundredths.isEmpty()) return "none";
        int[] all; synchronized (hundredths) { all = hundredths.stream().mapToInt(i -> i).sorted().toArray(); }
        return String.format(Locale.ROOT, "%d, middle %.1f ms, 99th %.1f, worst %.1f, %d over 50 ms", all.length, all[all.length / 2] / 100F, all[(int) (all.length * .99)] / 100F, all[all.length - 1] / 100F, Arrays.stream(all).filter(i -> i > 5000).count());
    }

    private static void summary() {
        ENDED.put(phase, System.nanoTime());
        for (String p : ORDER) note(String.format(Locale.ROOT, "TIMES %s: %.1f s; server ticks %s (the builds' own part %.1f at worst); frames %s; memory in use %d MB at most", p, (ENDED.getOrDefault(p, System.nanoTime()) - BEGAN.get(p)) / 1e9,
                over(TICKS.get(p)), OWN.getOrDefault(p, 0L) / 100F, over(FRAMES.get(p)), MOST.getOrDefault(p, 0L)));
        StringBuilder t = new StringBuilder("id\thow\tfate\tstacks before\titems before\tlanded\tstacks after\tash\twhole\topened\n");
        KEPT.forEach((id, k) -> t.append(String.join("\t", id, k.how, k.fate.toString(), "" + k.before, "" + k.items, "" + k.landed, "" + k.after, "" + k.ash, "" + k.whole, k.opened)).append('\n'));
        try { Files.writeString(out().resolve("stores.tsv"), t); } catch (IOException broken) { note("FAIL " + broken); }
    }

    // ------------------------------------------------------------------
    // The client's side
    // ------------------------------------------------------------------

    private static boolean made, done;
    private static int clientTicks, settled, age, step, since, shots, scene;
    private static String capture;
    private static volatile BuildFalls.Fall fall;
    private static volatile boolean ready, asked;
    private static volatile BuildFalls.Stage stage;
    private static final int[] SPACE = {10, 30, 50, 70, 90, 110, 130, 150, 170, 190};
    private static int which;

    private static void server(Consumer<ServerPlayer> task) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        mc.getSingleplayerServer().execute(() -> PreviewQuiet.guard("builds pack", () -> task.accept(mc.getSingleplayerServer().getPlayerList().getPlayer(id))));
    }

    private static void end() { if (done) return; done = true; TempestCamera.fix(null, null); summary(); PreviewQuiet.quit(); }
    private static void go(int to) { step = to; since = 0; }

    @EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
    public static final class Client {
        @SubscribeEvent public static void tick(ClientTickEvent.Post event) { if (ON && !done) BuildsPackCheck.tick(); }
        @SubscribeEvent public static void frame(RenderFrameEvent.Post event) { if (ON) BuildsPackCheck.frame(); }
    }

    private static void frame() {
        long now = System.nanoTime();
        if (frameLast > 0) FRAMES.computeIfAbsent(phase, k -> java.util.Collections.synchronizedList(new ArrayList<>())).add((int) Math.min(Integer.MAX_VALUE, (now - frameLast) / 10_000));
        frameLast = capture == null ? now : 0;
        if (capture == null) return;
        var mc = Minecraft.getInstance();
        try (var shot = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            var f = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture + ".png");
            Files.createDirectories(f.getParent());
            shot.writeToFile(f);
        } catch (Exception e) { note("FAIL " + capture + ": " + e); }
        capture = null;
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        clientTicks++;
        if (!made) {
            if (mc.getOverlay() != null || clientTicks < 40) return;
            if (mc.screen instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen) { mc.options.onboardAccessibility = false; mc.setScreen(new TitleScreen(true)); return; }
            if (!(mc.screen instanceof TitleScreen) || ++settled < 40) return;
            made = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(12);
            mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(0D);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            // A world where they were put up and saved before the game was started again, as they are for players.
            if (!AGAIN.isEmpty()) { step = Boolean.getBoolean("heroes.check.copy-again") ? 2 : 4; mc.createWorldOpenFlows().openWorld(AGAIN, () -> { note("FAIL " + AGAIN + " didn't open"); end(); }); return; }
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("BuildsPack-" + System.currentTimeMillis(),
                    new LevelSettings("Builds pack", GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT), new WorldOptions(73, false, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
            return;
        }
        if (mc.player == null && clientTicks % 40 == 0 && (mc.screen instanceof net.minecraft.client.gui.screens.ConfirmScreen || mc.screen instanceof net.minecraft.client.gui.screens.BackupConfirmScreen)) {
            var buttons = mc.screen.children().stream().filter(net.minecraft.client.gui.components.Button.class::isInstance).map(net.minecraft.client.gui.components.Button.class::cast).toList();
            buttons.get(mc.screen instanceof net.minecraft.client.gui.screens.BackupConfirmScreen ? 1 : 0).onPress();
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        age++; since++;
        if (age % 10 == 0) { ClientScreenTintState.clear(); mc.getToasts().clear(); }
        if (age == 60 && AGAIN.isEmpty()) server(PrologueService::skip);
        if (age == 76 && AGAIN.isEmpty()) server(p -> {
            CryoChamberService.release(p);
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.PYROKINESIS_ID));
            p.setGameMode(GameType.CREATIVE);
            p.getServer().overworld().setDayTime(3000);
        });
        if (age < 100) return;
        try { step(mc); } catch (RuntimeException broken) { note("FAIL " + broken); broken.printStackTrace(); end(); }
    }

    private static void step(Minecraft mc) {
        switch (step) {
            case 0 -> { phase("putting them up"); server(p -> { make(p.getServer().overworld()); working = WORK.size(); asked = true; }); go(1); }
            case 1 -> {
                if (since % 200 == 0) System.out.println("BUILDS_PACK putting them up: " + working + " left, " + used() + " MB");
                if (asked && working == 0 && since > 40) { asked = false; System.gc(); note("MEMORY before anything is copied: " + used() + " MB, of " + (Runtime.getRuntime().maxMemory() >> 20)); weigh("before anything is copied"); go(2); }
            }
            // Marked and saved as an admin does.
            case 2 -> {
                if (!AGAIN.isEmpty() && age < 400) return;
                String name = NAMES.get(which);
                phase("copying " + name);
                ready = false;
                server(p -> {
                    Box b = BOXES.computeIfAbsent(name, n -> { Builds.Build was = Builds.get(p.getServer()).get(n); return new Box(was.min, was.max); });
                    p.teleportTo(p.getServer().overworld(), b.min.getX() - 30, Math.max(-59, b.min.getY() + 26), b.min.getZ() - 30, -45, 10);
                    BuildMarking.corner(p, b.min, false);
                    BuildMarking.corner(p, b.max, true);
                    long from = System.nanoTime();
                    String said = BuildAdmin.save(p, name, List.of(p.getGameProfile()), false);
                    note(String.format(Locale.ROOT, "SAVE %s (%.1f ms): %s", name, (System.nanoTime() - from) / 1e6, said));
                });
                go(3);
            }
            case 3 -> {
                if (since % 5 == 0) server(p -> ready = Builds.get(p.getServer()).get(NAMES.get(which)) != null && !BuildKeeper.busy());
                if (since > 6000) { note("FAIL " + NAMES.get(which) + " was never saved"); end(); return; }
                if (!ready) return;
                String name = NAMES.get(which);
                server(p -> note("SAVED " + Builds.get(p.getServer()).get(name).line() + "; " + Salvage.count(BuildKeeper.get(p.getServer(), name), NewWorldGen.rules()).words()));
                weigh(name + " saved");
                if (++which < NAMES.size()) go(2); else { which = 0; go(4); }
            }
            // Adrift: only theirs, then with twenty more.
            case 4 -> {
                if (!AGAIN.isEmpty() && age < 400) return;
                if (scene == 0 && !AGAIN.isEmpty()) note("MEMORY in the old world after starting again: " + used() + " MB");
                phase(scene == 0 ? "adrift" : "adrift with twenty more");
                shots = 0;
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                server(p -> note("SPACE " + BuildAdmin.space(p)));
                go(5);
            }
            case 5 -> {
                float t = DriftFilm.t(0);
                if (t >= 0 && shots < SPACE.length && t >= SPACE[shots]) capture = String.format(Locale.ROOT, "1-space-%d-%03d", scene, SPACE[shots++]);
                if (t >= 0 && (shots == 2 || shots == 8) && capture != null) weigh("adrift, scene " + scene + ", photograph " + shots);
                if (t >= 0 && shots == 6 && capture != null) note("ADRIFT scene " + scene + ": " + BuildArt.adrift() + " drawn, " + mc.getFps() + " frames a second");
                if (since > 1200 && shots == 0) { note("FAIL the space scene never played"); go(6); return; }
                if (shots == SPACE.length && t < 0) go(6);
            }
            case 6 -> {
                if (since < 40) return;
                if (scene++ == 0 && NAMES.contains("town") && AGAIN.isEmpty()) {
                    server(p -> { for (int i = 0; i < 20; i++) { Box b = BOXES.get("part" + i); Builds.Build one = new Builds.Build("part" + i, p.getServer().overworld().dimension(), b.min, b.max); BuildKeeper.copy(one, "check", came -> { if (came == BuildKeeper.Came.KEPT) Builds.get(p.getServer()).put(one); else note("part of the town: " + came); }); } });
                    phase("copying twenty more");
                    go(7);
                } else go(Boolean.getBoolean("heroes.check.space-only") ? 98 : 8);
            }
            case 7 -> { if (since % 5 == 0) server(p -> ready = !BuildKeeper.busy()); if (since == 1) ready = false; if (since > 20 && ready || since > 4000) go(4); }
            // The new world, as the pack makes it.
            case 8 -> {
                phase("going over");
                ready = false;
                server(p -> {
                    ServerLevel world = NewWorld.world(p.getServer());
                    world.setDayTime(3000);
                    for (int i = 0; i < 4000; i++) {
                        int x = 1200 + i % 60 * 24, z = 1200 + i / 60 * 24, y = LandingSpots.height(world, x, z);
                        if (y > 64 && y < 130 && LandingSpots.land(world, x, y, z)) { p.teleportTo(world, x + .5, y + 1, z + .5, 0, 0); note("LAND at " + x + ", " + y + ", " + z); ready = true; return; }
                    }
                    note("FAIL no land to stand on");
                });
                go(9);
            }
            case 9 -> { if (ready && NewWorld.is(mc.level) && (since > 200 && mc.levelRenderer.hasRenderedAllSections() || since > 900)) { System.gc(); note("MEMORY over there: " + used() + " MB"); weigh("over there"); go(10); } }
            case 10 -> {
                String name = NAMES.get(which);
                phase(name + " READ");
                fall = null; stage = null; shots = 0;
                server(p -> {
                    p.getAbilities().flying = false;
                    p.onUpdateAbilities();
                    BuildFalls.drop(p, Builds.get(p.getServer()).get(name));
                    fall = BuildFalls.newest();
                });
                go(11);
            }
            case 11 -> falling(mc);
            case 12 -> wreck(mc);
            // (The game is ended without saving: for a world that is to be opened again it is written down first.)
            case 98 -> {
                if (since == 1) { ready = false; server(p -> { try { p.getServer().saveEverything(false, true, true); } catch (RuntimeException broken) { note("FAIL the world can't be saved: " + broken); } note("The world is saved: " + p.getServer().getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).normalize().getFileName()); ready = true; }); }
                if (since > 1 && ready) end();
            }
            default -> end();
        }
    }

    private static void falling(Minecraft mc) {
        BuildFalls.Fall f = fall;
        String name = NAMES.get(which);
        if (f == null) { if (since > 200) { note("FAIL " + name + " was never dropped"); end(); } return; }
        if (f.stage != stage) { stage = f.stage; phase(name + " " + stage); System.out.println("BUILDS_PACK " + name + " " + stage + " after " + since + " ticks, " + used() + " MB"); if (stage == BuildFalls.Stage.SKY || stage == BuildFalls.Stage.DIG) shots = 0; }
        if (since > 12000) { note("FAIL " + name + " is still at " + stage); end(); return; }
        if (stage == BuildFalls.Stage.SKY && f.from != null) {
            float down = (mc.level.getGameTime() - f.start) / (float) f.ticks;
            TempestCamera.fix(mc.player.getEyePosition(), BuildGeometry.at(f.from, f.land, Math.clamp(down, 0, 1)));
            if (shots < 5 && down >= .3F + shots * .16F) capture = "2-" + name + "-fall-" + ++shots;
            // (A great one comes down hundreds of blocks away: they go and stand by it, to have it drawn.)
            if (f.reach() > 100 && !near) { near = true; server(p -> { p.getAbilities().flying = true; p.onUpdateAbilities(); p.teleportTo((ServerLevel) p.level(), f.land.x + f.reach() + 60, f.land.y + 50, f.land.z, 90, 10); }); }
        } else if ((stage == BuildFalls.Stage.DIG || stage == BuildFalls.Stage.SET) && f.reach() > 100) {
            TempestCamera.fix(f.land.add(f.reach() + 60, 60, 0), f.land.add(f.reach() - 60, 10, 0));
            if (shots < 6 && since % 60 == 0) capture = "3-" + name + "-struck-" + ++shots;
        } else if (stage == BuildFalls.Stage.DIG || stage == BuildFalls.Stage.SET) {
            double r = Math.max(14, f.reach());
            Vec3 side = mc.player.getEyePosition().subtract(f.land).multiply(1, 0, 1).normalize();
            TempestCamera.fix(f.land.add(side.scale(r * 1.8)).add(0, r * .7, 0), f.land.add(0, r * .15, 0));
            if (shots < 3 && since % 12 == 0) capture = "3-" + name + "-struck-" + ++shots;
        }
        if (stage != BuildFalls.Stage.DONE) return;
        if (f.wreck == null) { note("FAIL " + name + " found nowhere to come down"); next(); return; }
        note(String.format(Locale.ROOT, "DOWN %s at %s, %d blocks off, after %d tries: %d of %d blocks came (%d could, %d in all), %d stores, %s in them", name, BlockPos.containing(f.land).toShortString(), Math.round(f.land.subtract(mc.player.position()).horizontalDistance()), f.tries,
                f.wreck.came(), f.copy.blocks(), f.wreck.could, f.set.size(), f.stores.size(), f.wreck.inside));
        phase(name + " there");
        shots = 0;
        double r = Math.max(14, f.reach());
        server(p -> { p.getAbilities().flying = true; p.onUpdateAbilities(); p.teleportTo((ServerLevel) p.level(), f.land.x, f.land.y + Math.min(r, 90) + 8, f.land.z, 0, 60); });
        go(12);
    }

    private static boolean near;
    /** A great one from inside what is drawn: at its rim, over its streets, at its keep, and from above. */
    private static final Vec3[][] GREAT = {{new Vec3(1.15, 60, 0), new Vec3(.7, 0, 0)}, {new Vec3(.75, 40, .1), new Vec3(.4, 10, 0)}, {new Vec3(.5, 70, .3), new Vec3(0, 40, 0)}, {new Vec3(.1, 110, .4), new Vec3(0, 60, 0)}, {new Vec3(0, 18, -.8), new Vec3(0, 20, 0)}, {new Vec3(-.7, 25, -.6), new Vec3(-.4, 0, -.3)}};

    private static void wreck(Minecraft mc) {
        BuildFalls.Fall f = fall;
        String name = NAMES.get(which);
        if (since == 1) server(p -> { int air = 0; for (BlockPos q : f.stores) if (f.level.getBlockState(q).isAir()) { air++; note("GONE already: a store at " + q.toShortString() + ", over " + f.level.getBlockState(q.below())); } });
        if (f.reach() > 100) {
            if (since == 60) server(p -> count(p, f, name));
            int view = (since - 100) / 200, at = (since - 100) % 200;
            if (since < 100) return;
            if (view >= GREAT.length) { next(); return; }
            Vec3 eye = f.land.add(GREAT[view][0].multiply(f.reach(), 1, f.reach())), to = f.land.add(GREAT[view][1].multiply(f.reach(), 1, f.reach()));
            TempestCamera.fix(eye, to);
            if (at == 0) server(p -> p.teleportTo((ServerLevel) p.level(), eye.x, eye.y, eye.z, 0, 0));
            if (at == 190) capture = "4-" + name + "-wreck-" + (view + 1);
            return;
        }
        double r = Math.max(14, f.reach());
        // Its dust has to clear (15 seconds), and the land round it to be drawn.
        if (since == 5) TempestCamera.fix(f.land.add(1, r * 2, 1), f.land);
        if (since == 60) server(p -> count(p, f, name));
        if (since < 360) return;
        Vec3[] from = {new Vec3(r * 1.5, r * .8, 0), new Vec3(-r * .9, r * .35 + 6, r * .9), new Vec3(1, r * 2, 1), new Vec3(0, r * .3 + 5, -r * 1.2)};
        int view = (since - 360) / 60;
        if (view < from.length) {
            TempestCamera.fix(f.land.add(from[view]), f.land.add(0, r * .1, 0));
            if ((since - 360) % 60 == 55) capture = "4-" + name + "-wreck-" + (view + 1);
            return;
        }
        next();
    }

    private static void next() {
        TempestCamera.fix(null, null);
        if (++which < NAMES.size()) go(10); else { System.gc(); note("MEMORY at the end: " + used() + " MB"); go(99); }
    }

    /** What stands, and what is in it. */
    private static void count(ServerPlayer p, BuildFalls.Fall f, String name) {
        ServerLevel world = f.level;
        int stands = 0, stores = 0, stacks = 0, ash = 0, empty = 0;
        Map<String, Integer> gone = new TreeMap<>();
        for (BlockPos q : f.set) if (!world.getBlockState(q).isAir()) stands++;
        for (BlockPos q : f.stores) {
            BlockState s = world.getBlockState(q);
            String id = BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString();
            stores++;
            if (name.startsWith("hut")) try { note("AFTER " + name + " " + id + ": " + inside(world, q)); } catch (Throwable ignored) {}
            List<ItemStack> in;
            try { in = inside(world, q); } catch (Throwable broken) { note("FAIL reading " + id + ": " + broken); continue; }
            if (in.isEmpty()) { empty++; gone.merge(id, 1, Integer::sum); }
            Kept k = name.equals("stores") ? KEPT.get(id) : null;
            if (k != null) k.landed++;
            for (ItemStack one : in) {
                boolean burnt = one.is(ModItems.ASH.get());
                stacks++;
                if (burnt) ash++;
                if (k != null) { k.after++; if (burnt) k.ash++; else k.whole++; }
            }
        }
        // (Only once all of them are read: opening one can change its neighbours.)
        if (name.equals("stores")) for (BlockPos q : f.stores) {
            BlockState s = world.getBlockState(q);
            Kept k = KEPT.get(BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString());
            if (k != null) k.opened = open(p, world, q, s);
        }
        note(String.format(Locale.ROOT, "STANDS %s: %d of %d put down; %d stores with %d stacks, %d of them ash; %d empty %s", name, stands, f.set.size(), stores, stacks, ash, empty, name.equals("stores") || gone.size() < 20 ? gone : gone.size() + " kinds"));
        if (name.equals("cells")) {
            Map<String, List<BlockPos>> there = new TreeMap<>();
            for (BlockPos q : f.stores) there.computeIfAbsent(BuiltInRegistries.BLOCK.getKey(world.getBlockState(q).getBlock()).toString(), k -> new ArrayList<>()).add(q);
            ServerLevel old = p.getServer().overworld();
            for (String id : new java.util.LinkedHashSet<>(PackCells.PUT.values())) {
                List<BlockPos> at = there.getOrDefault(id, List.of());
                java.util.Set<String> say = new java.util.LinkedHashSet<>();
                for (BlockPos q : at) { say.add(PackCells.read(world, q)); write("cells.txt", "AFTER " + id + " at " + q.toShortString() + " " + PackCells.saved(world, q)); }
                note("CAME " + id + " x" + at.size() + ": " + say);
                for (BlockPos q : at) { String opened = open(p, world, q, world.getBlockState(q)); if (!opened.isEmpty() && q == at.getFirst()) note("OPENED " + id + ": " + opened); }
            }
            PackCells.PUT.forEach((at, id) -> { String now = PackCells.read(old, at); if (!now.equals(PackCells.BEFORE.get(at))) note("THE OLD ONE CHANGED " + id + ": " + now); });
        }
        if (!name.equals("stores")) return;
        List<String> lost = new ArrayList<>(), emptied = new ArrayList<>();
        KEPT.forEach((id, k) -> { if (k.landed == 0) lost.add(id + " (" + k.how + ", " + k.fate + ")"); else if (k.after == 0) emptied.add(id); });
        note("LOST " + lost.size() + " kinds of store of " + KEPT.size() + " never landed: " + lost);
        note("PICKY " + PICKY.size() + " more hold only certain things and never come: " + PICKY);
        note("EMPTIED " + emptied.size() + " landed with nothing: " + emptied);
        // What stands in the old world is as it was.
        ServerLevel old = p.getServer().overworld();
        int same = 0, less = 0;
        for (BlockPos q : BlockPos.betweenClosed(BOXES.get("stores").min, BOXES.get("stores").max)) if (old.getBlockState(q).hasBlockEntity()) { if (inside(old, q).isEmpty()) less++; else same++; }
        note("OLD WORLD " + same + " stores still full there, " + less + " empty");
    }

    /** Opened as a player does, for a mod whose screen can't bear a block that was set down by another. */
    private static String open(ServerPlayer p, ServerLevel world, BlockPos q, BlockState s) {
        try {
            var hit = new BlockHitResult(q.getCenter(), Direction.UP, q, false);
            var did = s.useWithoutItem(world, p, hit);
            boolean open = p.containerMenu != p.inventoryMenu;
            if (open) p.closeContainer();
            return open ? "opens" : did.toString();
        } catch (Throwable broken) { p.closeContainer(); note("OPENING " + BuiltInRegistries.BLOCK.getKey(s.getBlock()) + " broke: " + broken); return "broke"; }
    }
}
