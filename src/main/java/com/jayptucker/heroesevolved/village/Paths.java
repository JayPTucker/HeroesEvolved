package com.jayptucker.heroesevolved.village;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Connecting new homes to the village's streets, with the same saved sites and crews as buildings. */
public final class Paths {
    private static final int SEARCH = 80, LIMIT = 12_000;
    private static final Map<VillageMemory.Village, Long> LOOKED = new WeakHashMap<>();

    private Paths() {}

    /** Retry homes without a connection, including homes already built when this feature was installed. */
    static void consider(ServerLevel level, VillageMemory.Village v) {
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING)) return;
        long now = level.getGameTime(), last = LOOKED.getOrDefault(v, -1000L);
        if (now >= last && now - last < Projects.RETRY) return;
        LOOKED.put(v, now);
        for (Projects.Home home : v.homes) {
            if (!needsConnection(level, v, home)) continue;
            if (Rebuild.all(level).stream().anyMatch(s -> s.paving && home.equals(s.home))) continue;
            plan(level, v, home);
        }
    }

    static Rebuild.Site plan(ServerLevel level, VillageMemory.Village v, Projects.Home home) {
        if (!level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING) || !needsConnection(level, v, home)) return null;
        List<BlockPos> route = route(level, v.bell, home);
        if (route.isEmpty()) return null; // No safe route yet: keep the home pending and try later.
        List<BlockPos> positions = new ArrayList<>();
        List<BlockState> states = new ArrayList<>();
        for (BlockPos p : route) {
            BlockState ground = level.getBlockState(p);
            if (PlayerBuilt.is(level, p) || !Growth.natural(ground) && !raiseable(level, p)) continue; // Keep paving and owned doorsteps.
            // Plants need to come away before their soil becomes a path.
            for (int y = 2; y >= 1; y--)
                if (!level.getBlockState(p.above(y)).isAir()) {
                    positions.add(p.above(y));
                    states.add(Blocks.AIR.defaultBlockState());
                }
            positions.add(p);
            states.add(paving(Growth.natural(ground) ? ground : level.getBlockState(p.below()), Growth.kind(level, v.bell)));
        }
        if (positions.isEmpty()) { connected(level, v, home); return null; }
        Rebuild.Site site = Rebuild.path(level, v.bell, home, positions, states);
        Projects.signs(level, v);
        return site;
    }

    static boolean needsConnection(ServerLevel level, VillageMemory.Village v, Projects.Home home) {
        if (v.connected.contains(home.origin().asLong())) return false;
        var template = level.getStructureManager().get(home.template()).orElse(null);
        if (template == null) return false;
        var blocks = Growth.blocks(level, template, home.origin(), home.rotation());
        return blocks != null && blocks.stream().anyMatch(b -> b.state().getBlock() instanceof net.minecraft.world.level.block.BedBlock);
    }

    /** The ground outside the actual, rotated front door of {@code home}, or null if it has none that someone could step out of. */
    static BlockPos doorstep(ServerLevel level, BlockPos bell, Projects.Home home) {
        var template = level.getStructureManager().get(home.template()).orElse(null);
        if (template == null) return null;
        var blocks = Growth.blocks(level, template, home.origin(), home.rotation());
        if (blocks == null) return null;
        Direction front = home.rotation().rotate(Growth.front(template, home.template()));
        var ownPorch = porch(level, bell, home);
        BlockPos door = blocks.stream().filter(b -> b.state().getBlock() instanceof DoorBlock
                        && b.state().getValue(DoorBlock.HALF) == DoubleBlockHalf.LOWER)
                .map(b -> b.pos()).min(java.util.Comparator.comparingInt(p -> switch (front) {
                    case NORTH -> p.getZ(); case SOUTH -> -p.getZ(); case WEST -> p.getX(); default -> -p.getX();
                })).orElse(null);
        if (door == null || !level.hasChunkAt(door) || !(level.getBlockState(door).getBlock() instanceof DoorBlock)) return null;
        BlockPos start = surface(level, door.relative(front).below(), door.getY() - 1, ownPorch);
        // A door in the side of a porch doesn't face the street: from its own outer side, then.
        if (start == null) start = surface(level, door.relative(level.getBlockState(door).getValue(DoorBlock.FACING).getOpposite()).below(), door.getY() - 1, ownPorch);
        return start;
    }

    /** A finished player's porch is theirs too: a path may walk across it to reach the street, keeping every block intact. Null for the village's own houses. */
    private static net.minecraft.world.level.levelgen.structure.BoundingBox porch(ServerLevel level, BlockPos bell, Projects.Home home) {
        if (VillageMemory.of(level, bell).owned.values().stream().noneMatch(o -> o.home().equals(home))) return null;
        return level.getStructureManager().get(home.template()).orElseThrow().getBoundingBox(
                new net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings().setRotation(home.rotation()), home.origin());
    }

    /** How far a path keeps from a player's walls, if there is any way round. */
    private static final int CLEAR = 3;

    /** A walkable route from {@code home}'s doorstep, across existing streets to the bell square: not past a player's door, if there is another way. */
    static List<BlockPos> route(ServerLevel level, BlockPos bell, Projects.Home home) {
        PlayerHomes.Near homes = PlayerHomes.round(level, new net.minecraft.world.level.levelgen.structure.BoundingBox(bell).inflatedBy(SEARCH), CLEAR);
        List<BlockPos> route = homes.homes().isEmpty() ? List.of() : route(level, bell, home, homes);
        return route.isEmpty() ? route(level, bell, home, new PlayerHomes.Near(List.of())) : route;
    }
    private static List<BlockPos> route(ServerLevel level, BlockPos bell, Projects.Home home, PlayerHomes.Near homes) {
        BlockPos start = doorstep(level, bell, home);
        if (start == null) return List.of();
        var ownPorch = porch(level, bell, home);
        Map<BlockPos, BlockPos> parent = new HashMap<>();
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        parent.put(start, start);
        open.add(start);
        BlockPos goal = null;
        var town = com.jayptucker.heroesevolved.town.TownStructure.planAt(level, bell);
        while (!open.isEmpty() && parent.size() <= LIMIT) {
            BlockPos at = open.removeFirst();
            boolean square = Math.abs(at.getX() - bell.getX()) <= 2 && Math.abs(at.getZ() - bell.getZ()) <= 2
                    && Math.abs(at.getY() - bell.getY()) <= Growth.SLOPE;
            // A generated town's streets all lead there already: its houses only need a path to the sidewalk.
            square |= town != null && town.onStreet(at.getX(), at.getZ());
            // Follow through to the square: an isolated doorstep or half-finished path is not a connection.
            if (square) { goal = at; break; }
            for (Direction d : Direction.Plane.HORIZONTAL) {
                BlockPos column = at.relative(d);
                if (Math.abs(column.getX() - bell.getX()) > SEARCH || Math.abs(column.getZ() - bell.getZ()) > SEARCH) continue;
                BlockPos next = surface(level, column, at.getY(), ownPorch);
                if (next == null || parent.containsKey(next) || homes.within(next, CLEAR)) continue;
                parent.put(next, at);
                open.addLast(next);
            }
        }
        if (goal == null) return List.of();
        List<BlockPos> route = new ArrayList<>();
        for (BlockPos p = goal;; p = parent.get(p)) {
            route.add(p);
            if (p.equals(start)) break;
        }
        Collections.reverse(route);
        return route;
    }

    private static BlockPos surface(ServerLevel level, BlockPos column, int y, net.minecraft.world.level.levelgen.structure.BoundingBox ownPorch) {
        if (!level.hasChunkAt(column)) return null;
        for (int dy = 1; dy >= -1; dy--) {
            BlockPos p = new BlockPos(column.getX(), y + dy, column.getZ());
            if (!level.getWorldBorder().isWithinBounds(p) || level.isOutsideBuildHeight(p)) continue;
            BlockState ground = level.getBlockState(p);
            if (!ground.getFluidState().isEmpty() || ground.is(Blocks.FARMLAND)
                    || PlayerBuilt.is(level, p) && (ownPorch == null || !ownPorch.isInside(p))) continue;
            boolean walkable = Growth.natural(ground) || ground.is(Blocks.DIRT_PATH)
                    || ground.isFaceSturdy(level, p, Direction.UP) || ground.getBlock() instanceof StairBlock
                    || ground.getBlock() instanceof SlabBlock;
            if (!walkable || ground.is(Blocks.SNOW) || ground.is(Blocks.POWDER_SNOW)) continue;
            if (clear(level, p.above()) && clear(level, p.above(2))) return p;
        }
        // Some vanilla cottages have a two-block foundation and only one entrance stair. One supported approach
        // block makes the missing step, without digging terrain, replacing a player's work or bridging water.
        BlockPos step = new BlockPos(column.getX(), y - 1, column.getZ());
        if (level.getWorldBorder().isWithinBounds(step) && !level.isOutsideBuildHeight(step) && raiseable(level, step)
                && clear(level, step.above()) && clear(level, step.above(2))) return step;
        return null;
    }

    private static boolean raiseable(ServerLevel level, BlockPos p) {
        return clear(level, p) && Growth.natural(level.getBlockState(p.below()))
                && !level.getBlockState(p.below()).is(Blocks.POWDER_SNOW) && !level.getBlockState(p.below()).is(Blocks.SNOW)
                && level.getFluidState(p.below()).isEmpty() && !PlayerBuilt.is(level, p.below());
    }

    private static boolean clear(ServerLevel level, BlockPos p) {
        BlockState state = level.getBlockState(p);
        return !PlayerBuilt.is(level, p) && !PlayerBuilt.cleared(level, p) && state.getFluidState().isEmpty()
                && (state.isAir() || state.canBeReplaced() && !state.isSolid());
    }

    private static BlockState paving(BlockState ground, String kind) {
        if (kind.equals("desert")) return Blocks.SANDSTONE.defaultBlockState();
        return (ground.is(BlockTags.DIRT) ? Blocks.DIRT_PATH : Blocks.GRAVEL).defaultBlockState();
    }

    /** Recheck at placement time: a player may have built, flooded or dug up the planned route. */
    static boolean canPave(ServerLevel level, BlockPos p, BlockState want) {
        if (PlayerBuilt.is(level, p) || PlayerBuilt.cleared(level, p)) return false;
        if (want.isAir()) return clear(level, p) && !level.getBlockState(p).isAir();
        return (Growth.natural(level.getBlockState(p)) || raiseable(level, p)) && !level.getBlockState(p).is(Blocks.POWDER_SNOW)
                && level.getFluidState(p).isEmpty() && clear(level, p.above()) && clear(level, p.above(2));
    }

    static void connected(ServerLevel level, VillageMemory.Village v, Projects.Home home) {
        v.connected.add(home.origin().asLong());
        VillageMemory.get(level).setDirty();
    }
}
