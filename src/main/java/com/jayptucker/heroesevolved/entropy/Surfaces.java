package com.jayptucker.heroesevolved.entropy;

import com.jayptucker.heroesevolved.cryo.TemporaryBlocks;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.network.AgedBlocksPayload;
import com.jayptucker.heroesevolved.network.AgedBlocksPayload.Cell;
import com.jayptucker.heroesevolved.network.AgedBlocksPayload.Kind;
import com.jayptucker.heroesevolved.newpower.Casts;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newpower.Reserve;
import com.jayptucker.heroesevolved.newpower.Together;
import com.jayptucker.heroesevolved.team.Allies;
import com.jayptucker.heroesevolved.vibe.BlockMemory;
import com.jayptucker.heroesevolved.village.PlayerBuilt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static com.jayptucker.heroesevolved.entropy.EntropyGeometry.*;
import static com.jayptucker.heroesevolved.entropy.EntropyService.has;

/**
 * Old Ground and old walls. A {@link Patch} is a list of blocks and the tick the edge reaches each: only the look of them
 * changes ({@code AgedBlocksPayload}, drawn by the client on the same ticks), and a foe who stands on one that is old gets
 * its print, from the feet up. Falling in, the caves and the ways through take blocks out for real, through
 * {@code cryo/TemporaryBlocks.hollow}, which puts them back even after a crash and never on top of anyone.
 */
public final class Surfaces {
    /** One stretch of ground an edge has been put into. */
    static final class Patch {
        final ServerPlayer owner; final ServerLevel level; final long began; final int life; final boolean creeps;
        final Map<BlockPos, Integer> cells = new HashMap<>();
        long creptAt;
        AABB box;
        Patch(ServerPlayer owner, int life, boolean creeps) { this.owner = owner; level = owner.serverLevel(); began = level.getGameTime(); this.life = life; this.creeps = creeps; }
        boolean old(BlockPos pos, long now) { Integer at = cells.get(pos); return at != null && now - began >= at && now - began < at + life; }
        void add(BlockPos pos, int at) { cells.putIfAbsent(pos, at); AABB one = new AABB(pos).inflate(1, 2, 1); box = box == null ? one : box.minmax(one); }
        int last() { int last = 0; for (int at : cells.values()) last = Math.max(last, at); return last; }
    }
    private record Road(ServerPlayer owner, ServerLevel level, Set<BlockPos> cells, AABB box, long until) {}
    private static final List<Patch> PATCHES = new ArrayList<>();
    private static final List<Road> ROADS = new ArrayList<>();
    private static final AtomicInteger NEXT = new AtomicInteger();
    private static final net.minecraft.resources.ResourceLocation ROAD_ID = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("heroesevolved", "worn_road");
    private static final Map<UUID, LivingEntity> ON_ROAD = new HashMap<>();

    private Surfaces() {}

    static int id() { return NEXT.incrementAndGet(); }

    // ---- What it may touch

    /** Whose it is, as far as anyone knows: theirs or a friend's, or nobody's. Never a stranger's wall. */
    public static boolean theirs(ServerPlayer p, ServerLevel level, BlockPos pos) {
        if (!PlayerBuilt.is(level, pos)) return true;
        if (level.getServer().isSingleplayer() && level.getServer().getPlayerCount() <= 1) return true;
        for (BlockMemory.Change change : BlockMemory.near(level, Vec3.atCenterOf(pos), .1, null)) {
            if (change.kind() != BlockMemory.Kind.PLACED) continue;
            if (change.actor().equals(p.getUUID())) return true;
            ServerPlayer builder = level.getServer().getPlayerList().getPlayer(change.actor());
            return builder != null && Allies.allied(p, builder);
        }
        return false;
    }

    /** Whether an edge takes to this block at all. Probes only; the real edit asks again. */
    public static boolean ages(ServerPlayer p, ServerLevel level, BlockPos pos) {
        if (!WorldMutationPolicy.mayAffect(p, level, pos)) return false;
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || !state.getFluidState().isEmpty() || state.getDestroySpeed(level, pos) < 0 || state.getBlock() instanceof BedBlock || level.getBlockEntity(pos) != null) return false;
        if (com.jayptucker.heroesevolved.cryo.FrostConstructBlock.isFrost(state) || TemporaryBlocks.isTemporary(level, pos)) return has(p, "nothing_holds");
        if (Stuff.of(state) == Stuff.NEVER && !has(p, "even_gold")) return false;
        return theirs(p, level, pos);
    }

    /** What people made: planks, brick, cut stone, doors, iron. Never the ground itself, a tree or a machine. */
    static boolean made(BlockState state) {
        if (state.getBlock() instanceof DoorBlock || state.getBlock() instanceof TrapDoorBlock || state.getBlock() instanceof FenceGateBlock) return true;
        if (state.getBlock() instanceof BaseRailBlock || state.is(BlockTags.LEAVES)) return false;
        // A log lying down is a cabin's wall; one standing up is a tree, unless somebody has stripped it.
        if (state.is(BlockTags.LOGS) && state.hasProperty(net.minecraft.world.level.block.RotatedPillarBlock.AXIS) && state.getValue(net.minecraft.world.level.block.RotatedPillarBlock.AXIS) != net.minecraft.core.Direction.Axis.Y) return true;
        if (state.is(BlockTags.PLANKS) || state.is(BlockTags.WOOL) || state.is(BlockTags.FENCES) || state.is(BlockTags.WALLS) || state.is(BlockTags.STONE_BRICKS)
                || state.is(BlockTags.WOODEN_STAIRS) || state.is(BlockTags.WOODEN_SLABS) || state.is(BlockTags.STAIRS) || state.is(BlockTags.SLABS)) return true;
        String id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        for (String word : new String[]{"brick", "cobble", "polished", "smooth", "cut_", "chiseled", "tiles", "concrete", "terracotta", "plaster", "bookshelf", "bars", "iron_block", "copper", "panel", "plate", "stripped", "steel", "pillar", "crate", "scaffold", "hay_block"})
            if (id.contains(word)) return !id.contains("_ore") && !id.contains("powder");
        return false;
    }

    /** What Level it takes to run straight through this: 1 wood and doors, 6 brick and stone, 20 iron. */
    static int through(BlockState state) {
        Stuff of = Stuff.of(state);
        return of == Stuff.IRON || of == Stuff.HARD || of == Stuff.NEVER ? 20 : of == Stuff.WOOD || of == Stuff.LEATHER || of == Stuff.FLESH ? 1 : 6;
    }

    // ---- Putting an edge into the ground

    /** Lays an edge over {@code cells} (each with the tick it is reached). Returns the patch, or null if none took. */
    static Patch lay(ServerPlayer p, Vec3 from, Map<BlockPos, Integer> cells, int life) { return lay(p, from, cells, life, false); }
    static Patch lay(ServerPlayer p, Vec3 from, Map<BlockPos, Integer> cells, int life, boolean creeps) {
        Patch patch = new Patch(p, life, creeps);
        grow(patch, from, cells);
        if (patch.cells.isEmpty()) return null;
        PATCHES.add(patch);
        while (PATCHES.stream().filter(o -> o.owner == p).count() > 12) PATCHES.remove(PATCHES.stream().filter(o -> o.owner == p).findFirst().orElseThrow());
        return patch;
    }
    /** Adds to one already laid; {@code cells} are timed from now. */
    static void grow(Patch patch, Vec3 from, Map<BlockPos, Integer> cells) {
        int age = (int) (patch.level.getGameTime() - patch.began);
        List<Cell> sent = new ArrayList<>();
        for (var e : cells.entrySet()) {
            if (patch.cells.containsKey(e.getKey()) || !ages(patch.owner, patch.level, e.getKey())) continue;
            patch.add(e.getKey().immutable(), age + e.getValue());
            sent.add(new Cell(e.getKey().immutable(), e.getValue(), patch.level.getBlockState(e.getKey())));
        }
        if (!sent.isEmpty()) AgedBlocksPayload.send(patch.level, new AgedBlocksPayload(id(), Kind.AGE, from, patch.life, sent));
    }

    /** Whether the block under or at {@code pos} is old now, through anyone friendly to {@code p} (null: anyone's). */
    static boolean old(ServerLevel level, BlockPos pos, ServerPlayer p) {
        long now = level.getGameTime();
        for (Patch patch : PATCHES) if (patch.level == level && (p == null || patch.owner == p) && patch.old(pos, now)) return true;
        return false;
    }
    static List<BlockPos> oldNear(ServerPlayer p, Vec3 at, double radius) {
        List<BlockPos> out = new ArrayList<>();
        long now = p.serverLevel().getGameTime();
        for (Patch patch : PATCHES) if (patch.owner == p && patch.level == p.serverLevel() && patch.box.inflate(radius).contains(at))
            for (BlockPos pos : patch.cells.keySet()) if (Vec3.atCenterOf(pos).distanceToSqr(at) < radius * radius && patch.old(pos, now)) out.add(pos);
        return out;
    }

    /** Sunborn's light on old stone: that one block of it dries out and drops. */
    public static void lit(ServerPlayer p, BlockPos pos) {
        long now = p.serverLevel().getGameTime();
        for (Patch patch : List.copyOf(PATCHES)) if (patch.level == p.serverLevel() && (patch.owner == p || com.jayptucker.heroesevolved.team.Allies.allied(p, patch.owner)) && patch.old(pos, now)) {
            if (crumble(patch.owner, Vec3.atCenterOf(pos), List.of(pos), 2, WALL_BACK, Kind.FALL) > 0) Together.did(p, NewPowers.SUNBORN, patch.owner, NewPowers.ENTROPY, "bone_dry");
            return;
        }
    }

    // ---- Taking it out

    /**
     * The blocks go old over {@code delay} ticks from {@code from} and fall to powder; back after {@code life}. Doors go with
     * their other half. Whatever may not go is left standing.
     */
    static int crumble(ServerPlayer p, Vec3 from, Collection<BlockPos> cells, int delay, int life, Kind kind) {
        ServerLevel level = p.serverLevel();
        Map<BlockPos, Cell> take = new LinkedHashMap<>();
        double far = .1;
        for (BlockPos pos : cells) far = Math.max(far, Vec3.atCenterOf(pos).distanceTo(from));
        for (BlockPos pos : cells) {
            if (!ages(p, level, pos)) continue;
            BlockState state = level.getBlockState(pos);
            int at = Math.max(0, (int) Math.round(delay * (.35 + .65 * Vec3.atCenterOf(pos).distanceTo(from) / far)));
            take.put(pos.immutable(), new Cell(pos.immutable(), at, state));
            if (state.hasProperty(BlockStateProperties.DOUBLE_BLOCK_HALF)) {
                BlockPos other = pos.relative(state.getValue(BlockStateProperties.DOUBLE_BLOCK_HALF) == DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN);
                BlockState half = level.getBlockState(other);
                if (half.is(state.getBlock())) take.put(other.immutable(), new Cell(other.immutable(), at, half));
            }
        }
        if (take.isEmpty()) return 0;
        AgedBlocksPayload.send(level, new AgedBlocksPayload(id(), kind, from, life, List.copyOf(take.values())));
        if (delay <= 0) out(p, take.values(), life);
        else EntropyService.each(p, delay + 1, age -> { List<Cell> now = new ArrayList<>(); for (Cell c : take.values()) if (c.delay() == age - 1 || age == delay + 1 && c.delay() >= age - 1) now.add(c); out(p, now, life); });
        Vec3 c = Vec3.atCenterOf(take.keySet().iterator().next());
        EntropyService.sound(p, c, SoundEvents.GRAVEL_BREAK, 1.2F, .6F);
        // Rot is good soil, once it has come down.
        Vec3 low = take.keySet().stream().map(Vec3::atBottomCenterOf).min(java.util.Comparator.comparingDouble(v -> v.y)).orElse(c);
        int roses = 1 + take.size() / 5;
        EntropyService.after(p, delay + 4, () -> com.jayptucker.heroesevolved.overgrowth.ComeUpRoses.ruin(p, low.add(0, .4, 0), roses, Math.min(3, .4 + take.size() * .12)));
        return take.size();
    }
    private static void out(ServerPlayer p, Collection<Cell> cells, int life) {
        ServerLevel level = p.serverLevel();
        for (Cell c : cells) if (level.getBlockState(c.pos()).equals(c.was())) TemporaryBlocks.hollow(level, c.pos(), life, p);
    }

    /** Every tree and everything people made standing within {@code radius}, from the feet up, nearest first; {@code most} blocks of it. */
    static Map<BlockPos, Double> standing(ServerPlayer p, Vec3 at, double radius, int high, int most) {
        ServerLevel level = p.serverLevel();
        Map<BlockState, Boolean> known = new java.util.IdentityHashMap<>();
        Map<BlockPos, Double> out = new HashMap<>();
        int r = (int) Math.ceil(radius), cx = BlockPos.containing(at).getX(), cz = BlockPos.containing(at).getZ(), low = (int) Math.floor(at.y + .1);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            double d = Math.hypot(cx + x + .5 - at.x, cz + z + .5 - at.z);
            if (d > radius || !level.hasChunkAt(pos.set(cx + x, low, cz + z))) continue;
            for (int y = 0; y < high; y++) {
                BlockState state = level.getBlockState(pos.set(cx + x, low + y, cz + z));
                if (!state.isAir() && known.computeIfAbsent(state, EntropyGeometry::stands) && ages(p, level, pos)) out.put(pos.immutable(), d);
            }
        }
        if (out.size() <= most) return out;
        Map<BlockPos, Double> near = new HashMap<>();
        out.entrySet().stream().sorted(Map.Entry.comparingByValue()).limit(most).forEach(e -> near.put(e.getKey(), e.getValue()));
        return near;
    }

    /** The ground under a point falls in: {@code radius} wide, {@code deep} down. How many blocks went. */
    static int cave(ServerPlayer p, Vec3 at, double radius, int deep, int delay) {
        List<BlockPos> cells = new ArrayList<>();
        ServerLevel level = p.serverLevel();
        int r = (int) Math.ceil(radius);
        for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            double d = Math.sqrt(x * x + z * z);
            if (d > radius) continue;
            BlockPos top = surface(level, BlockPos.containing(at).getX() + x, at.y, BlockPos.containing(at).getZ() + z, 1, 3);
            if (top == null) continue;
            int down = d > radius - .8 ? Math.max(1, deep - 1) : deep;
            for (int y = 0; y < down; y++) cells.add(top.below(y));
        }
        int n = crumble(p, at, cells, delay, WALL_BACK, Kind.FALL);
        if (n > 0) {
            EntropyService.show(p, com.jayptucker.heroesevolved.styles.Piece.ENT_CAVE, at, at.add(0, -deep, 0), radius, null);
            EntropyService.sound(p, at, SoundEvents.GRAVEL_FALL, 1.6F, .5F);
        }
        return n;
    }

    // ---- A way through (a wall), and the floor

    /**
     * The hole a body makes going through a wall from {@code eye} along {@code way}: two high and a body wide, up to
     * {@code thick} blocks deep, or empty if it is thicker than that or something in it may not go.
     */
    static List<BlockPos> hole(ServerPlayer p, Vec3 feet, Vec3 way, double ahead, int thick, java.util.function.Predicate<BlockState> goes) {
        ServerLevel level = p.serverLevel();
        Vec3 dir = new Vec3(way.x, 0, way.z).normalize(), side = new Vec3(-dir.z, 0, dir.x);
        Set<BlockPos> cells = new java.util.LinkedHashSet<>();
        double wall = -1;
        for (double s = .2; s <= ahead + thick + .3; s += .2) {
            boolean solid = false;
            for (int y = 0; y < 2; y++) for (double o : new double[]{-.27, .27}) {
                BlockPos pos = BlockPos.containing(feet.add(dir.scale(s)).add(side.scale(o)).add(0, y + .1, 0));
                BlockState state = level.getBlockState(pos);
                if (state.getCollisionShape(level, pos).isEmpty()) continue;
                // A step up is a step, not a wall.
                if (y == 0 && wall < 0 && level.getBlockState(pos.above()).getCollisionShape(level, pos.above()).isEmpty() && !(state.getBlock() instanceof DoorBlock) && !(state.getBlock() instanceof FenceGateBlock)) return List.of();
                solid = true;
                if (!goes.test(state) || !ages(p, level, pos)) return List.of();
                cells.add(pos.immutable());
            }
            if (solid) { if (wall < 0) { if (s > ahead) return List.of(); wall = s; } if (s - wall > thick + .15) return List.of(); }
            else if (wall >= 0) return List.copyOf(cells);
        }
        return List.of();
    }

    // ---- Each tick

    static void tick(MinecraftServer server) {
        for (Patch patch : List.copyOf(PATCHES)) {
            long now = patch.level.getGameTime();
            int age = (int) (now - patch.began);
            if (patch.owner.isRemoved() && !patch.owner.isAlive() || age > patch.last() + patch.life) { PATCHES.remove(patch); continue; }
            if (now % 3 == 0) for (LivingEntity t : patch.level.getEntitiesOfClass(LivingEntity.class, patch.box)) {
                if (!t.onGround() || Places.of(t) != null && !Places.of(t).dead()) continue;
                BlockPos under = under(t);
                if (patch.old(under, now) && Places.ages(patch.owner, t)) {
                    Places.print(patch.owner, t, Place.LEGS, Places.How.QUIET);
                    EntropyService.sound(patch.owner, t.position(), SoundEvents.ROOTED_DIRT_STEP, .8F, .6F);
                }
            }
            // Falls In: under whoever is standing on it once it has been old for three seconds.
            if (has(patch.owner, "falls_in") && now % 5 == 0) for (LivingEntity t : patch.level.getEntitiesOfClass(LivingEntity.class, patch.box)) {
                Integer at = patch.cells.get(under(t));
                if (at == null || age < at + FALLS_IN || !t.onGround() || !Places.ages(patch.owner, t)) continue;
                cave(patch.owner, t.position(), 1.6, 2, 3);
                break;
            }
            if (patch.creeps && age > FAN && now - patch.creptAt >= 5) { patch.creptAt = now; creep(patch); }
        }
        roads();
    }
    static BlockPos under(LivingEntity t) { return BlockPos.containing(t.getX(), t.getBoundingBox().minY - .1, t.getZ()); }

    /** Keeps Going: a tongue of it after the nearest foe. */
    private static void creep(Patch patch) {
        LivingEntity foe = null; double least = 18 * 18; BlockPos edge = null;
        for (LivingEntity t : com.jayptucker.heroesevolved.combat.StyleHits.foes(patch.owner, patch.box.getCenter(), 18)) {
            if (Places.of(t) != null) continue;
            for (BlockPos pos : patch.cells.keySet()) { double d = pos.distToCenterSqr(t.position()); if (d < least) { least = d; foe = t; edge = pos; } }
        }
        if (foe == null) return;
        Vec3 from = Vec3.atCenterOf(edge), way = foe.position().subtract(from).multiply(1, 0, 1);
        if (way.lengthSqr() < 1.2) return;
        way = way.normalize();
        Map<BlockPos, Integer> next = new LinkedHashMap<>();
        for (double s = .8; s < 2.2; s += .7) for (double o = -.7; o <= .7; o += .7) {
            Vec3 at = from.add(way.scale(s)).add(-way.z * o, 0, way.x * o);
            BlockPos top = surface(patch.level, (int) Math.floor(at.x), at.y, (int) Math.floor(at.z), 2, 3);
            if (top != null) next.put(top, (int) (s * 2));
        }
        grow(patch, from.add(0, .5, 0), next);
    }

    // ---- Worn Road

    static void road(ServerPlayer p, Vec3 from, Vec3 way) {
        ServerLevel level = p.serverLevel();
        Set<BlockPos> cells = new java.util.LinkedHashSet<>();
        List<Cell> sent = new ArrayList<>();
        double y = from.y;
        for (double s = 0; s < 28; s += .8) {
            BlockPos mid = null;
            for (double o = -1; o <= 1; o += 1) {
                Vec3 at = from.add(way.scale(s)).add(-way.z * o, 0, way.x * o);
                BlockPos top = surface(level, (int) Math.floor(at.x), y, (int) Math.floor(at.z), 2, 3);
                if (top == null) continue;
                if (o == 0) mid = top;
                if (cells.add(top)) sent.add(new Cell(top, (int) (s * .7), level.getBlockState(top)));
            }
            if (mid == null) break;
            y = mid.getY();
        }
        if (sent.isEmpty()) return;
        AABB box = new AABB(sent.getFirst().pos());
        for (BlockPos c : cells) box = box.minmax(new AABB(c));
        ROADS.removeIf(r -> r.owner == p);
        ROADS.add(new Road(p, level, cells, box.inflate(1, 2, 1), level.getGameTime() + 1200));
        AgedBlocksPayload.send(level, new AgedBlocksPayload(id(), Kind.ROAD, from, 1200, sent));
    }
    private static void roads() {
        if (ROADS.isEmpty() && ON_ROAD.isEmpty()) return;
        ROADS.removeIf(r -> r.level.getGameTime() > r.until || r.owner.isRemoved() && !r.owner.isAlive());
        Set<UUID> on = new java.util.HashSet<>();
        for (Road road : ROADS) for (LivingEntity t : Casts.friends(road.owner, road.box.getCenter(), 34, true)) {
            if (t.level() != road.level || !(road.cells.contains(under(t)) || !t.onGround() && ON_ROAD.containsKey(t.getUUID()) && road.cells.contains(under(t).below()))) continue;
            on.add(t.getUUID());
            var speed = t.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
            if (speed != null && !speed.hasModifier(ROAD_ID)) speed.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(ROAD_ID, 1, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            ON_ROAD.put(t.getUUID(), t);
        }
        for (LivingEntity t : List.copyOf(ON_ROAD.values())) if (!on.contains(t.getUUID())) offRoad(t);
    }
    private static void offRoad(LivingEntity t) {
        ON_ROAD.remove(t.getUUID());
        var speed = t.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED);
        if (speed != null) speed.removeModifier(ROAD_ID);
    }
    static boolean onRoad(LivingEntity t) { return ON_ROAD.containsKey(t.getUUID()); }

    /** Blocks above everything else that would fall with {@code pos}: a tree, a pillar, a tower, never the ground. Empty if it isn't one. */
    static List<BlockPos> stands(ServerPlayer p, BlockPos pos, int most) {
        ServerLevel level = p.serverLevel();
        if (!ages(p, level, pos)) return List.of();
        boolean tree = level.getBlockState(pos).is(BlockTags.LOGS);
        if (!tree && !made(level.getBlockState(pos)) && !level.getBlockState(pos).is(BlockTags.MINEABLE_WITH_PICKAXE)) return List.of();
        Set<BlockPos> seen = new java.util.LinkedHashSet<>();
        java.util.ArrayDeque<BlockPos> next = new java.util.ArrayDeque<>();
        next.add(pos.immutable()); seen.add(pos.immutable());
        while (!next.isEmpty()) {
            BlockPos at = next.poll();
            for (int x = -1; x <= 1; x++) for (int y = 0; y <= 1; y++) for (int z = -1; z <= 1; z++) {
                BlockPos to = at.offset(x, y, z);
                if (seen.contains(to) || Math.abs(to.getX() - pos.getX()) > (tree ? 6 : 3) || Math.abs(to.getZ() - pos.getZ()) > (tree ? 6 : 3)) continue;
                BlockState state = level.getBlockState(to);
                if (state.isAir() || state.canBeReplaced()) continue;
                boolean part = tree ? state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES) : Math.abs(x) + y + Math.abs(z) == 1 && !state.is(BlockTags.DIRT) && !state.is(BlockTags.SAND);
                // At its foot only what stands on its own: a wall as wide as it is high is a wall.
                if (!part || !ages(p, level, to)) continue;
                seen.add(to.immutable()); next.add(to.immutable());
                if (seen.size() > most) return List.of();
            }
        }
        int top = pos.getY();
        for (BlockPos c : seen) top = Math.max(top, c.getY());
        return top - pos.getY() < 2 ? List.of() : List.copyOf(seen);
    }

    static void forget(ServerPlayer p) { PATCHES.removeIf(o -> o.owner == p); ROADS.removeIf(r -> r.owner == p); offRoad(p); }
    static void clear() { PATCHES.clear(); ROADS.clear(); for (LivingEntity t : List.copyOf(ON_ROAD.values())) offRoad(t); }
    static List<Patch> patches() { return List.copyOf(PATCHES); }
    static long now(ServerPlayer p) { return Reserve.now(p); }
}
