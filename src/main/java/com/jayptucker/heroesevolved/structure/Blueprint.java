package com.jayptucker.heroesevolved.structure;

import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A text blueprint: a palette of single characters and horizontal layers drawn bottom-up as
 * grids (rows run north to south, +Z; columns west to east, +X). '.' is air and '_' leaves the
 * existing block. A palette entry may carry an {@code @marker} so code can finish that block
 * (fill a chest, put a book on a lectern). {@code @painting:<variant>:<facing>} on an air cell hangs a
 * painting whose anchor block is that cell. The same format is checked and rendered by
 * tools/blueprint.py; see .claude/skills/minecraft-building for the full reference.
 */
public final class Blueprint {
    private static final Pattern LAYER = Pattern.compile("^layer\\s+(\\d+)(?:\\s*-\\s*(\\d+))?\\s*:\\s*$");
    private static final Pattern ENTRY = Pattern.compile("^(\\S)\\s*=\\s*(\\S+)(?:\\s+@(\\S+))?\\s*$");
    private static final Pattern SIGN = Pattern.compile("^([a-z0-9_]+)((?:\\s+[a-z_]+)*)\\s*=\\s*(.*)$");
    /** Text for a {@code @sign:<id>} marker: up to four lines, a dye color, and whether it glows. */
    public record SignLines(List<String> lines, net.minecraft.world.item.DyeColor color, boolean glow) {}
    /** Read by world generation's threads too (town/TownGround). */
    private static final Map<String, Blueprint> CACHE = new java.util.concurrent.ConcurrentHashMap<>();

    public final String name;
    private final Map<Character, BlockState> palette;
    private final Map<Character, String> markers;
    private final Map<String, SignLines> signs;
    private final List<List<String>> layers;
    public final int anchorX, anchorY, anchorZ;

    private Blueprint(String name, Map<Character, BlockState> palette, Map<Character, String> markers, Map<String, SignLines> signs,
                      List<List<String>> layers, int[] anchor) {
        this.name = name; this.palette = palette; this.markers = markers; this.signs = signs; this.layers = layers;
        anchorX = anchor[0]; anchorY = anchor[1]; anchorZ = anchor[2];
    }

    public int height() { return layers.size(); }
    public int depth() { return layers.isEmpty() ? 0 : layers.getFirst().size(); }
    public int width() { return depth() == 0 ? 0 : layers.getFirst().getFirst().length(); }

    /** Whether the grid cell is one the blueprint draws, block or air ({@code _} leaves what is there). */
    public boolean draws(int x, int y, int z) {
        if (y < 0 || y >= layers.size()) return false;
        List<String> rows = layers.get(y);
        if (z < 0 || z >= rows.size()) return false;
        String row = rows.get(z);
        return x >= 0 && x < row.length() && row.charAt(x) != '_';
    }

    /** What the blueprint draws in a grid cell, never turned; null where it leaves what is there. */
    public @org.jetbrains.annotations.Nullable BlockState state(int x, int y, int z) {
        if (!draws(x, y, z)) return null;
        char key = layers.get(y).get(z).charAt(x);
        return key == '.' ? Blocks.AIR.defaultBlockState() : palette.get(key);
    }

    /** Whether the mod ships a blueprint called {@code name}. */
    public static boolean exists(String name) {
        if (CACHE.containsKey(name)) return true;
        return Blueprint.class.getResource("/data/heroesevolved/blueprints/" + name + ".blueprint") != null;
    }

    /** Loads {@code data/heroesevolved/blueprints/<name>.blueprint} from the mod jar, once. */
    public static Blueprint load(String name) {
        return CACHE.computeIfAbsent(name, key -> {
            try (InputStream stream = Blueprint.class.getResourceAsStream("/data/heroesevolved/blueprints/" + key + ".blueprint")) {
                if (stream == null) throw new IllegalArgumentException("No blueprint named " + key);
                return parse(key, new String(stream.readAllBytes(), StandardCharsets.UTF_8));
            } catch (IOException error) {
                throw new IllegalStateException("Could not read blueprint " + key, error);
            }
        });
    }

    public static Blueprint parse(String fallbackName, String text) {
        Map<Character, BlockState> palette = new HashMap<>();
        Map<Character, String> markers = new HashMap<>();
        Map<String, SignLines> signs = new HashMap<>();
        Map<Integer, List<String>> layers = new TreeMap<>();
        String name = fallbackName;
        int[] anchor = {0, 0, 0};
        String section = "";
        List<String> current = null;
        int lineNumber = 0;
        for (String raw : text.split("\\R", -1)) {
            lineNumber++;
            boolean inLayer = section.equals("layer");
            if (inLayer && raw.stripLeading().startsWith("#")) continue;
            String line = inLayer ? raw.stripTrailing() : raw.split("#", 2)[0].stripTrailing();
            String stripped = line.strip();
            if (stripped.isEmpty()) { if (inLayer) section = ""; continue; }
            Matcher layer = LAYER.matcher(stripped);
            if (layer.matches()) {
                int low = Integer.parseInt(layer.group(1));
                int high = layer.group(2) == null ? low : Integer.parseInt(layer.group(2));
                current = new ArrayList<>();
                for (int y = low; y <= high; y++) layers.put(y, current);
                section = "layer";
                continue;
            }
            if (inLayer) { current.add(line); continue; }
            if (stripped.equals("palette:")) { section = "palette"; continue; }
            if (stripped.equals("signs:")) { section = "signs"; continue; }
            if (stripped.startsWith("name:")) { name = stripped.substring(5).strip(); section = ""; continue; }
            if (stripped.startsWith("anchor:")) {
                String[] parts = stripped.substring(7).strip().split("\\s+");
                for (int i = 0; i < 3; i++) anchor[i] = Integer.parseInt(parts[i]);
                section = "";
                continue;
            }
            if (section.equals("signs")) {
                Matcher sign = SIGN.matcher(stripped);
                if (!sign.matches()) throw new IllegalArgumentException(fallbackName + " line " + lineNumber + ": signs look like  id [color] [glow] = line | line");
                var color = net.minecraft.world.item.DyeColor.BLACK;
                boolean glow = false;
                for (String option : sign.group(2).strip().split("\\s+")) {
                    if (option.isEmpty()) continue;
                    if (option.equals("glow")) glow = true;
                    else color = net.minecraft.world.item.DyeColor.byName(option, net.minecraft.world.item.DyeColor.BLACK);
                }
                List<String> lines = Arrays.stream(sign.group(3).split("\\|", -1)).map(String::strip).limit(4).toList();
                signs.put(sign.group(1), new SignLines(lines, color, glow));
                continue;
            }
            if (section.equals("palette")) {
                Matcher entry = ENTRY.matcher(stripped);
                if (!entry.matches()) throw new IllegalArgumentException(fallbackName + " line " + lineNumber + ": bad palette entry");
                char key = entry.group(1).charAt(0);
                String state = entry.group(2);
                if (!state.equals("keep")) palette.put(key, state(state, fallbackName, lineNumber));
                if (entry.group(3) != null) markers.put(key, entry.group(3));
                continue;
            }
            throw new IllegalArgumentException(fallbackName + " line " + lineNumber + ": unexpected text");
        }
        List<List<String>> ordered = new ArrayList<>();
        for (int y = 0; layers.containsKey(y); y++) ordered.add(layers.get(y));
        if (ordered.size() != layers.size()) throw new IllegalArgumentException(fallbackName + ": layers must start at 0 with no gaps");
        return new Blueprint(name, palette, markers, signs, ordered, anchor);
    }

    private static BlockState state(String text, String blueprint, int line) {
        String full = text.contains(":") && !text.startsWith("[") ? text : "minecraft:" + text;
        try {
            return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), full, false).blockState();
        } catch (Exception error) {
            throw new IllegalArgumentException(blueprint + " line " + line + ": " + error.getMessage(), error);
        }
    }

    /** Where a grid cell lands, relative to the placement position, after rotation about the anchor. */
    public BlockPos offset(int x, int y, int z, Rotation rotation) {
        BlockPos local = new BlockPos(x - anchorX, y - anchorY, z - anchorZ);
        return local.rotate(rotation);
    }

    /**
     * Places the blueprint with its anchor at {@code at}. Never replaces bedrock or other
     * unbreakable blocks. Returns every marked block's world position, by marker name.
     */
    public Map<String, List<BlockPos>> place(ServerLevel level, BlockPos at, Rotation rotation) {
        return place(level, at, rotation, layers.size() - 1);
    }

    /** Places layers up to and including {@code topLayer}: a cut-away for looking inside. */
    public Map<String, List<BlockPos>> place(ServerLevel level, BlockPos at, Rotation rotation, int topLayer) {
        return place(level, at, rotation, topLayer, (layer, state) -> state);
    }

    /**
     * Swaps blocks as they are placed: {@code remap} gets each cell's layer and block state and returns
     * the state to place instead. The same blueprint can then be built as it was at another time (the
     * bunker on the third night of the lockdown, before the cave broke in). Markers stay on their cells.
     */
    public interface Remap { BlockState apply(int layer, BlockState state); }

    public Map<String, List<BlockPos>> place(ServerLevel level, BlockPos at, Rotation rotation, int topLayer, Remap remap) {
        Map<String, List<BlockPos>> marked = new HashMap<>();
        Map<BlockPos, String> paintings = new LinkedHashMap<>();
        List<BlockPos> placed = new ArrayList<>();
        Set<BlockPos> written = new HashSet<>();
        for (int y = 0; y < Math.min(layers.size(), topLayer + 1); y++) {
            List<String> rows = layers.get(y);
            for (int z = 0; z < rows.size(); z++) {
                String row = rows.get(z);
                for (int x = 0; x < row.length(); x++) {
                    char key = row.charAt(x);
                    if (key == '_') continue;
                    BlockState state = key == '.' ? Blocks.AIR.defaultBlockState() : palette.get(key);
                    if (state == null) continue;
                    state = remap.apply(y, state);
                    BlockPos pos = at.offset(offset(x, y, z, rotation));
                    if (level.isOutsideBuildHeight(pos)) continue;
                    BlockState existing = level.getBlockState(pos);
                    if (!existing.isAir() && existing.getDestroySpeed(level, pos) < 0) continue;
                    // No shape updates while placing: cells are written north to south, so a vine or a pane would
                    // otherwise be judged (and a vine deleted) before the wall south or east of it exists.
                    level.setBlock(pos, state.rotate(rotation), Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
                    written.add(pos.immutable());
                    if (!state.isAir()) placed.add(pos.immutable());
                    if (state.hasBlockEntity() && level.getBlockEntity(pos) instanceof com.jayptucker.heroesevolved.helix.MachinePower.Stocked machine)
                        machine.stock();
                    String marker = markers.get(key);
                    if (marker == null) continue;
                    marked.computeIfAbsent(marker, k -> new ArrayList<>()).add(pos.immutable());
                    if (marker.startsWith("painting:")) paintings.put(pos.immutable(), marker.substring(9));
                    writeSign(level, pos, marker);
                }
            }
        }
        settleShapes(level, placed, written);
        // Paintings last, once the walls they hang on exist.
        paintings.forEach((pos, spec) -> hangPainting(level, pos, spec, rotation));
        return marked;
    }

    /**
     * The pass vanilla structures make once every block is down: each block placed asks its neighbours for its shape
     * again, so stair corners, pane and bar arms, fence and wall joints come out the same whichever order (and rotation)
     * the cells were written in, and then the world's blocks round the edge do the same (a fence outside now meets the
     * new wall). Twice, because a wall's height depends on the walls beside it. A block this would remove (a torch with
     * nothing behind it, a door missing its other half, a plant on stone) is left as drawn;
     * {@code BlueprintPlacementGameTests} reports those instead.
     */
    private static void settleShapes(ServerLevel level, List<BlockPos> placed, Set<BlockPos> written) {
        Set<BlockPos> edge = new LinkedHashSet<>();
        for (BlockPos pos : written)
            for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
                BlockPos next = pos.relative(side);
                if (!written.contains(next) && !level.isOutsideBuildHeight(next)) edge.add(next);
            }
        for (int pass = 0; pass < 2; pass++) {
            for (BlockPos pos : placed) settle(level, pos);
            for (BlockPos pos : edge) settle(level, pos);
        }
    }

    private static void settle(ServerLevel level, BlockPos pos) {
        BlockState now = level.getBlockState(pos);
        if (now.isAir()) return;
        BlockState settled = Block.updateFromNeighbourShapes(now, level, pos);
        if (settled != now && !settled.isAir()) level.setBlock(pos, settled, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
    }

    /**
     * Adds the marked cells that {@code which} accepts to a build that already stands, and nothing
     * else: a block goes in only where the spot is empty, and a painting only where none hangs yet.
     * This is how a detail added to a blueprint later reaches a world built before it, without
     * rebuilding over anything a player changed.
     */
    public void addMissing(ServerLevel level, BlockPos at, Rotation rotation, java.util.function.Predicate<String> which) {
        Map<BlockPos, String> paintings = new LinkedHashMap<>();
        for (int y = 0; y < layers.size(); y++) {
            List<String> rows = layers.get(y);
            for (int z = 0; z < rows.size(); z++) {
                String row = rows.get(z);
                for (int x = 0; x < row.length(); x++) {
                    String marker = markers.get(row.charAt(x));
                    if (marker == null || !which.test(marker)) continue;
                    BlockPos pos = at.offset(offset(x, y, z, rotation));
                    if (level.isOutsideBuildHeight(pos)) continue;
                    if (marker.startsWith("painting:")) { paintings.put(pos.immutable(), marker.substring(9)); continue; }
                    BlockState state = palette.get(row.charAt(x));
                    if (state == null || !level.getBlockState(pos).isAir()) continue;
                    level.setBlock(pos, state.rotate(rotation), Block.UPDATE_ALL);
                    writeSign(level, pos, marker);
                }
            }
        }
        paintings.forEach((pos, spec) -> {
            boolean hanging = !level.getEntitiesOfClass(net.minecraft.world.entity.decoration.Painting.class,
                    new net.minecraft.world.phys.AABB(pos).inflate(8), painting -> painting.getPos().equals(pos)).isEmpty();
            if (!hanging) hangPainting(level, pos, spec, rotation);
        });
    }

    /** Writes a {@code @sign:<id>} marker's text on the sign at {@code pos}, waxed so nobody edits it. */
    private void writeSign(ServerLevel level, BlockPos pos, String marker) {
        SignLines text = marker.startsWith("sign:") ? signs.get(marker.substring(5)) : null;
        if (text == null || !(level.getBlockEntity(pos) instanceof net.minecraft.world.level.block.entity.SignBlockEntity sign)) return;
        var front = new net.minecraft.world.level.block.entity.SignText().setColor(text.color()).setHasGlowingText(text.glow());
        for (int i = 0; i < text.lines().size(); i++) front = front.setMessage(i, net.minecraft.network.chat.Component.literal(text.lines().get(i)));
        sign.setText(front, true);
        sign.setWaxed(true);
    }

    /** {@code spec} is {@code <variant>:<facing>}, e.g. {@code explosion:east}; the variant is a heroesevolved painting. */
    private static void hangPainting(ServerLevel level, BlockPos pos, String spec, Rotation rotation) {
        String[] parts = spec.split(":");
        if (parts.length != 2) return;
        var direction = net.minecraft.core.Direction.byName(parts[1]);
        var variant = level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.PAINTING_VARIANT)
                .getHolder(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("heroesevolved", parts[0]));
        if (direction == null || direction.getAxis().isVertical() || variant.isEmpty()) return;
        var bounds = new net.minecraft.world.phys.AABB(pos).inflate(8);
        level.getEntitiesOfClass(net.minecraft.world.entity.decoration.Painting.class, bounds, old -> old.getPos().equals(pos)).forEach(old -> old.discard());
        level.addFreshEntity(new net.minecraft.world.entity.decoration.Painting(level, pos, rotation.rotate(direction), variant.get()));
    }

    /**
     * One cell a blueprint draws: where it lands relative to the anchor (unrotated), its layer, its block (air for
     * {@code .}) and its marker, or null.
     */
    public record Cell(BlockPos offset, int layer, BlockState state, String marker) {}

    /**
     * Every cell that isn't keep ({@code _}), bottom layer first and north to south in each, for code that places a
     * blueprint its own way (a camp that must go away again puts each through {@code TemporaryBlocks}).
     */
    public List<Cell> cells() {
        List<Cell> out = new ArrayList<>();
        for (int y = 0; y < layers.size(); y++)
            for (int z = 0; z < layers.get(y).size(); z++) {
                String row = layers.get(y).get(z);
                for (int x = 0; x < row.length(); x++) {
                    char key = row.charAt(x);
                    if (key == '_') continue;
                    BlockState state = key == '.' ? Blocks.AIR.defaultBlockState() : palette.get(key);
                    if (state != null) out.add(new Cell(offset(x, y, z, Rotation.NONE), y, state, markers.get(key)));
                }
            }
        return out;
    }

    /** Writes a {@code @sign:<id>} marker's text on a sign placed some other way than {@link #place}. */
    public void sign(ServerLevel level, BlockPos pos, String marker) {
        if (marker != null) writeSign(level, pos, marker);
    }

    /** Every grid cell whose block matches {@code test}, relative to the anchor, unrotated, in reading order. */
    public List<BlockPos> cellsMatching(java.util.function.Predicate<BlockState> test) {
        List<BlockPos> found = new ArrayList<>();
        for (int y = 0; y < layers.size(); y++)
            for (int z = 0; z < layers.get(y).size(); z++) {
                String row = layers.get(y).get(z);
                for (int x = 0; x < row.length(); x++) {
                    BlockState state = palette.get(row.charAt(x));
                    if (state != null && test.test(state)) found.add(offset(x, y, z, Rotation.NONE));
                }
            }
        return found;
    }

    /** As {@link #cellsMatching}, with each cell's block. */
    public Map<BlockPos, BlockState> statesMatching(java.util.function.Predicate<BlockState> test) {
        Map<BlockPos, BlockState> found = new LinkedHashMap<>();
        for (int y = 0; y < layers.size(); y++)
            for (int z = 0; z < layers.get(y).size(); z++) {
                String row = layers.get(y).get(z);
                for (int x = 0; x < row.length(); x++) {
                    BlockState state = palette.get(row.charAt(x));
                    if (state != null && test.test(state)) found.put(offset(x, y, z, Rotation.NONE), state);
                }
            }
        return found;
    }

    /** True when the grid cell (x west to east, y up, z north to south, from the grid's corner) is keep ({@code _}). */
    public boolean isKeep(int x, int y, int z) {
        if (y < 0 || y >= layers.size() || z < 0 || z >= layers.get(y).size()) return false;
        String row = layers.get(y).get(z);
        return x >= 0 && x < row.length() && row.charAt(x) == '_';
    }

    /** Every grid cell carrying {@code marker}, relative to the anchor, unrotated, in reading order. */
    public List<BlockPos> markerOffsets(String marker) {
        List<BlockPos> found = new ArrayList<>();
        // (Asked of every building in a town each second, and hardly any of them has it.)
        if (!markers.containsValue(marker)) return found;
        for (int y = 0; y < layers.size(); y++)
            for (int z = 0; z < layers.get(y).size(); z++) {
                String row = layers.get(y).get(z);
                for (int x = 0; x < row.length(); x++)
                    if (marker.equals(markers.get(row.charAt(x)))) found.add(offset(x, y, z, Rotation.NONE));
            }
        return found;
    }
}
