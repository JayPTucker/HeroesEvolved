package com.jayptucker.heroesevolved.town;

import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.time.intro.city.CityAudit;
import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Walks one generated town as a player would and lists what is wrong with it: anything that is not as its building was
 * drawn, rooms and doors nobody can walk to from main street, streets that are blocked, broken or hollow, cliffs left at
 * its edges, water on its ground, and dark floors indoors.
 */
final class TownAudit {
    private final ServerLevel level;
    private final TownPlan plan;
    private final Map<String, List<String>> found = new LinkedHashMap<>();

    private TownAudit(ServerLevel level, TownPlan plan) { this.level = level; this.plan = plan; }

    /**
     * One building standing alone on level ground with its street before it (north of it, as drawn): its rooms, doors,
     * lights and supports, each fault with its place on the drawing.
     */
    static Map<String, List<String>> of(ServerLevel level, TownPlan.Design d, BlockPos origin) {
        TownAudit a = new TownAudit(level, TownPlan.alone(d, origin));
        a.walk(origin.offset(d.wide() / 2, 1, -2));
        a.scenery();
        return a.found;
    }

    static Map<String, List<String>> of(ServerLevel level, TownPlan plan) {
        TownAudit a = new TownAudit(level, plan);
        a.buildings();
        a.walk(plan.at(2, 0).atY(plan.streets().getFirst().height(2) / 2));
        a.streets();
        a.edges();
        a.scenery();
        return a.found;
    }

    private void flag(String kind, String where) { found.computeIfAbsent(kind, k -> new ArrayList<>()).add(where); }

    // ------------------------------------------------------------------ what was drawn is what stands there

    private void buildings() {
        for (TownPlan.Lot l : plan.lots()) {
            if (l.design() == null) {
                BoundingBox b = plan.box(l.rect(), l.ground(), l.ground());
                for (BlockPos at : BlockPos.betweenClosed(b.minX(), l.ground(), b.minZ(), b.maxX(), l.ground() + 6, b.maxZ())) {
                    BlockState s = level.getBlockState(at);
                    if (at.getY() == l.ground() ? !s.isSolidRender(level, at) : !s.isAir() && !s.canBeReplaced() && !(s.getBlock() instanceof net.minecraft.world.level.block.BushBlock)) flag("empty lot not level and clear", s + " at " + at.toShortString());
                }
                continue;
            }
            Map<String, Integer> wrong = new LinkedHashMap<>();
            Map<String, BlockPos> first = new LinkedHashMap<>();
            for (Blueprint.Cell cell : Blueprint.load("town/" + l.design().id()).cells()) {
                BlockPos at = cell.offset().rotate(plan.turn(l)).offset(plan.origin(l));
                BlockState is = level.getBlockState(at), drawn = cell.state();
                if (is.is(drawn.getBlock()) || drawn.isAir() && is.isAir()) continue;
                // Grass under a building's own floor may have turned to dirt, and snow lies on roofs.
                if (is.is(net.minecraft.world.level.block.Blocks.SNOW) && drawn.isAir()) continue;
                // A garden's open water freezes in cold country.
                if (is.is(net.minecraft.world.level.block.Blocks.ICE) && drawn.is(net.minecraft.world.level.block.Blocks.WATER)) continue;
                String what = l.design().id() + ": " + name(is) + " instead of " + name(drawn);
                wrong.merge(what, 1, Integer::sum);
                first.putIfAbsent(what, at.immutable());
            }
            wrong.forEach((what, n) -> flag("building not as drawn", what + " x" + n + " at " + first.get(what).toShortString()));
        }
    }

    // ------------------------------------------------------------------ on foot

    /** The height a player's feet stand at in the cell {@code at}, or NaN where they can't stand. */
    private double stand(BlockPos at) {
        BlockState in = level.getBlockState(at);
        if (!in.getFluidState().isEmpty()) return Double.NaN;
        double low = passable(in) ? 0 : top(at, in);
        if (low > .57 && !(in.getBlock() instanceof net.minecraft.world.level.block.StairBlock)) return Double.NaN;
        boolean stair = low > .57;
        if (low <= 0) {
            BlockPos under = at.below();
            BlockState s = level.getBlockState(under);
            if (passable(s) || top(under, s) < .87 || top(under, s) > 1) return Double.NaN;
        }
        if (stair && !in.getValue(net.minecraft.world.level.block.StairBlock.HALF).equals(net.minecraft.world.level.block.state.properties.Half.BOTTOM)) return Double.NaN;
        double feet = at.getY() + (stair ? .5 : low);
        for (int y = at.getY() + 1; y < feet + 1.8; y++) if (!clear(at.atY(y))) return Double.NaN;
        return feet;
    }
    private boolean clear(BlockPos at) { BlockState s = level.getBlockState(at); return passable(s) || s.getCollisionShape(level, at).isEmpty(); }
    private static boolean passable(BlockState s) { return s.isAir() || s.getBlock() instanceof DoorBlock || s.getBlock() instanceof FenceGateBlock; }
    private double top(BlockPos at, BlockState s) {
        var shape = s.getCollisionShape(level, at);
        return shape.isEmpty() ? 0 : shape.max(Direction.Axis.Y);
    }

    private final Long2DoubleOpenHashMap reached = new Long2DoubleOpenHashMap();

    /** Everywhere a player can get to from {@code road} without breaking anything. */
    private void walk(BlockPos road) {
        BoundingBox box = null;
        for (TownPlan.Lot l : plan.lots()) box = join(box, plan.box(new TownPlan.Rect(l.rect().u0() - 3, l.rect().v0() - 3, l.rect().u1() + 3, l.rect().v1() + 3), l.ground() - 6, l.ground() + 26));
        for (TownPlan.Street s : plan.streets()) box = join(box, plan.box(s.rect(), s.height(s.from()) / 2 - 6, s.height(s.to()) / 2 + 6));
        ArrayDeque<BlockPos> next = new ArrayDeque<>();
        for (int dy = -1; dy <= 1 && next.isEmpty(); dy++) if (!Double.isNaN(stand(road.above(dy)))) { next.add(road.above(dy)); reached.put(road.above(dy).asLong(), stand(road.above(dy))); }
        if (next.isEmpty()) { flag("street broken", "nowhere to stand in the middle of main street, " + road.toShortString()); return; }
        while (!next.isEmpty()) {
            BlockPos at = next.poll();
            double feet = reached.get(at.asLong());
            boolean ladder = level.getBlockState(at).is(net.minecraft.tags.BlockTags.CLIMBABLE);
            if (ladder) for (int dy : new int[] {-1, 1}) step(next, at.above(dy), dy > 0 ? feet + 1 : feet - 1, true, box);
            for (Direction d : Direction.Plane.HORIZONTAL)
                for (int dy = -2; dy <= 1; dy++) {
                    BlockPos to = at.relative(d).above(dy);
                    if (reached.containsKey(to.asLong()) || !box.isInside(to)) continue;
                    double there = stand(to);
                    if (Double.isNaN(there)) { if (dy == 0 && level.getBlockState(to).is(net.minecraft.tags.BlockTags.CLIMBABLE)) step(next, to, to.getY(), true, box); continue; }
                    // A step up of half a block, or a jump where there is room over their head for it.
                    if (there - feet > 1.05 || feet - there > 2.05 || there - feet > .6 && !clear(at.above(2))) continue;
                    if (feet - there > .6 && !clear(to.above(2))) continue;
                    reached.put(to.asLong(), there);
                    next.add(to);
                }
        }
        for (TownPlan.Lot l : plan.lots()) if (l.design() != null) rooms(l);
    }
    private void step(ArrayDeque<BlockPos> next, BlockPos to, double feet, boolean climbing, BoundingBox box) {
        if (reached.containsKey(to.asLong()) || !box.isInside(to) || !clear(to) && !level.getBlockState(to).is(net.minecraft.tags.BlockTags.CLIMBABLE) && !(level.getBlockState(to).getBlock() instanceof net.minecraft.world.level.block.TrapDoorBlock)) return;
        reached.put(to.asLong(), feet);
        next.add(to);
    }

    /** Every patch of floor indoors that nobody can walk to, and floors with nothing on them. */
    private void rooms(TownPlan.Lot l) {
        BoundingBox b = plan.box(l.rect(), l.ground() + 1, l.ground() + Blueprint.load("town/" + l.design().id()).height() - 1);
        LongOpenHashSet seen = new LongOpenHashSet();
        int inside = 0, got = 0;
        for (BlockPos p : BlockPos.betweenClosed(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ())) {
            if (!indoors(p, b) || !seen.add(p.asLong())) continue;
            BlockPos start = p.immutable();
            ArrayDeque<BlockPos> next = new ArrayDeque<>(List.of(start));
            int size = 0;
            boolean walked = false, floor = false;
            while (!next.isEmpty()) {
                BlockPos at = next.poll();
                size++;
                walked |= reached.containsKey(at.asLong());
                // A floor is two by two of whole blocks: the tops of shelves, beams and a car's roof are not rooms.
                floor |= whole(at, b) && whole(at.east(), b) && whole(at.south(), b) && whole(at.east().south(), b);
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    BlockPos to = at.relative(d);
                    if (b.isInside(to) && indoors(to, b) && seen.add(to.asLong())) next.add(to);
                }
            }
            inside += size;
            if (walked) got += size;
            else if (floor) flag("floor nobody can walk to", l.design().id() + ": " + size + " cells round " + start.toShortString() + " (" + drawnAt(l, start) + ")");
        }
        if (inside > 0 && got == 0) flag("building nobody can enter", l.design().id() + " at " + plan.origin(l).toShortString());
    }
    private boolean whole(BlockPos at, BoundingBox b) { return indoors(at, b) && level.getBlockState(at.below()).isSolidRender(level, at.below()); }
    /** Where {@code at} is on the building's own drawing: x, layer, z. */
    private String drawnAt(TownPlan.Lot l, BlockPos at) {
        BlockPos o = plan.origin(l);
        for (Blueprint.Cell c : Blueprint.load("town/" + l.design().id()).cells()) if (c.offset().rotate(plan.turn(l)).offset(o).equals(at)) return "drawn " + c.offset().toShortString();
        return "beside it at " + at.subtract(o).rotate(TownPlan.back(plan.turn(l))).toShortString();
    }
    private boolean indoors(BlockPos at, BoundingBox b) {
        if (Double.isNaN(stand(at))) return false;
        for (int y = at.getY() + 2; y <= b.maxY() + 1; y++) if (level.getBlockState(at.atY(y)).isSolidRender(level, at.atY(y)) || level.getBlockState(at.atY(y)).getBlock() instanceof net.minecraft.world.level.block.StairBlock) return level.getBrightness(net.minecraft.world.level.LightLayer.SKY, at) < 14;
        return false;
    }

    // ------------------------------------------------------------------ the streets

    private void streets() {
        for (TownPlan.Street s : plan.streets()) {
            String name = s.main() ? "main street" : (s.east() ? "lane at " : "side street at ") + s.line();
            for (int along = s.from() + 5; along <= s.to() - 5; along++) {
                if (Math.abs(s.height(along) - s.height(along - 1)) > 1) flag("street steps more than half a block", name + " at " + along);
                for (int across = -s.half() - TownPlan.WALK; across <= s.half() + TownPlan.WALK; across++) {
                    BlockPos in = s.east() ? plan.at(along, s.line() + across) : plan.at(s.line() + across, along);
                    int h = s.height(along);
                    boolean road = Math.abs(across) <= s.half();
                    BlockPos top = in.atY(Math.floorDiv(h, 2) - 1);
                    if (!level.getBlockState(top).isSolidRender(level, top) && !level.getBlockState(top.below()).isSolidRender(level, top.below())) flag("hole in a street", name + " " + top.toShortString() + " " + name(level.getBlockState(top)));
                    for (int d = 1; d <= 2; d++) if (level.getBlockState(top.below(d)).isAir() || !level.getFluidState(top.below(d)).isEmpty()) { flag("hollow under a street", name + " " + top.below(d).toShortString()); break; }
                    if (road) for (int up = 1; up <= 3; up++) {
                        BlockState over = level.getBlockState(top.above(up));
                        if (!over.isAir() && !(over.getBlock() instanceof net.minecraft.world.level.block.SlabBlock) && !(over.getBlock() instanceof LeavesBlock) && Math.abs(across) < s.half() - 1 && !over.is(net.minecraft.world.level.block.Blocks.SNOW) && !over.is(net.minecraft.tags.BlockTags.BUTTONS))
                            flag("something in the road", name + " " + top.above(up).toShortString() + " " + name(over));
                    }
                    if (road && Math.abs(across) < s.half() - 1 && !reachedNear(top)) flag("road nobody can walk", name + " " + top.toShortString() + " (" + along + " of " + s.from() + ".." + s.to() + ") under " + name(level.getBlockState(top.above())) + ", " + name(level.getBlockState(top.above(2))) + ", " + name(level.getBlockState(top.above(3))));
                }
            }
        }
    }
    private boolean reachedNear(BlockPos top) { for (int dy = 0; dy <= 3; dy++) if (reached.containsKey(top.above(dy).asLong())) return true; return false; }

    // ------------------------------------------------------------------ where it meets the land

    private void edges() {
        BoundingBox all = null;
        for (TownPlan.Lot l : plan.lots()) all = join(all, plan.box(l.rect(), 0, 0));
        for (TownPlan.Street s : plan.streets()) all = join(all, plan.box(s.rect(), 0, 0));
        int cliffs = 0, water = 0;
        for (int x = all.minX() - 9; x <= all.maxX() + 9; x++)
            for (int z = all.minZ() - 9; z <= all.maxZ() + 9; z++) {
                int near = distance(x, z);
                if (near > 0 && level.getFluidState(new BlockPos(x, surface(x, z), z)).is(net.minecraft.tags.FluidTags.LAVA)) flag("lava beside town", x + ", " + surface(x, z) + ", " + z + " (" + near + " out)");
                if (near > 4) continue;   // further out, what is steep is the land's own
                int here = surface(x, z);
                if (near == 0) {
                    if (watered(x, z)) continue;
                    for (int y = here; y <= here + 2; y++) if (!level.getFluidState(new BlockPos(x, y, z)).isEmpty()) { flag("water in town", x + ", " + y + ", " + z); break; }
                    continue;
                }
                for (Direction d : new Direction[] {Direction.EAST, Direction.SOUTH}) {
                    if (near != 3 || distance(x + d.getStepX(), z + d.getStepZ()) != 2 || distance(x - d.getStepX(), z - d.getStepZ()) != 2) continue;
                    int one = surface(x + d.getStepX(), z + d.getStepZ()), other = surface(x - d.getStepX(), z - d.getStepZ());
                    if (one == other && here < one && !watered(x, z)) flag("ditch between two lots", x + ", " + here + ", " + z);
                }
                int cx = x, cz = z;
                boolean sign = plan.welcomes().stream().anyMatch(w -> Math.abs(w.foot().getX() - cx) + Math.abs(w.foot().getZ() - cz) <= 2);   // its posts are logs
                for (int y = here + 1; y <= here + 24 && !sign; y++) {
                    BlockState tree = level.getBlockState(new BlockPos(x, y, z));
                    if (tree.is(net.minecraft.tags.BlockTags.LOGS) || tree.getBlock() instanceof net.minecraft.world.level.block.LeavesBlock && !tree.getValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT)) { flag("wild tree trimmed, not felled", x + ", " + y + ", " + z); break; }
                }
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    if (distance(x + d.getStepX(), z + d.getStepZ()) > 4) continue;
                    if (distance(x + d.getStepX(), z + d.getStepZ()) == 0) continue;
                    int step = here - surface(x + d.getStepX(), z + d.getStepZ());
                    if (step > 4) flag("cliff beside town", step + " blocks at " + x + ", " + here + ", " + z + " (" + near + " out)");
                }
            }
    }
    private int distance(int x, int z) {
        BlockPos in = plan.in(x, z);
        int best = 99;
        for (TownPlan.Street s : plan.streets()) best = Math.min(best, s.rect().away(in.getX(), in.getZ()));
        for (TownPlan.Lot l : plan.lots()) best = Math.min(best, l.rect().away(in.getX(), in.getZ()));
        return best;
    }
    /** Whether a building of the town has water of its own there (the garden's beds, the green's fountain). */
    private boolean watered(int x, int z) {
        BlockPos in = plan.in(x, z);
        for (TownPlan.Lot l : plan.lots()) if (l.design() != null && l.rect().holds(in.getX(), in.getZ())) return true;
        return false;
    }
    private int surface(int x, int z) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x, level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE, x, z), z);
        while (at.getY() > 0) {
            BlockState s = level.getBlockState(at);
            if (!s.getFluidState().isEmpty()) break;   // a lake's surface, not its bed
            if (s.isSolidRender(level, at) && !s.is(net.minecraft.tags.BlockTags.PLANKS) && !(s.getBlock() instanceof net.minecraft.world.level.block.HugeMushroomBlock) && !s.is(net.minecraft.world.level.block.Blocks.MOSSY_COBBLESTONE) && !s.is(net.minecraft.tags.BlockTags.LOGS) && !(s.getBlock() instanceof LeavesBlock)) break;
            at.move(Direction.DOWN);
        }
        return at.getY();
    }

    // ------------------------------------------------------------------ and what CityAudit asks of any scenery

    private void scenery() {
        for (TownPlan.Lot l : plan.lots()) {
            if (l.design() == null) continue;
            BoundingBox b = plan.box(l.rect(), l.ground() - 2, l.ground() + 40);
            CityAudit.run(level, b.minX() - 1, b.minY(), b.minZ() - 1, b.maxX() + 1, b.maxY(), b.maxZ() + 1, true).found()
                    .forEach((kind, places) -> { if (!kind.contains("mushroom")) flag(kind, l.design().id() + " x" + places.size() + " (" + String.join("; ", places.stream().limit(5).map(at -> drawnAt(l, at)).toList()) + ") at " + places.getFirst().toShortString()); });
        }
    }

    private static BoundingBox join(BoundingBox a, BoundingBox b) {
        if (a == null) return new BoundingBox(b.minX(), b.minY(), b.minZ(), b.maxX(), b.maxY(), b.maxZ());
        return new BoundingBox(Math.min(a.minX(), b.minX()), Math.min(a.minY(), b.minY()), Math.min(a.minZ(), b.minZ()), Math.max(a.maxX(), b.maxX()), Math.max(a.maxY(), b.maxY()), Math.max(a.maxZ(), b.maxZ()));
    }
    private static String name(BlockState s) { Block b = s.getBlock(); return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b).getPath(); }
}
