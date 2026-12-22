package com.jayptucker.heroesevolved.outpost;

import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.time.intro.city.CityAudit;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Half;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Walks one of the Bureau's places from outside its gate, as drawn (north at the front): what no one can reach on foot or
 * by ladder, what stands in the air, and where monsters could appear. Places are named as x, y, z on the drawing, y from
 * its ground layer, as tools/generate-outposts.py counts them.
 */
final class OutpostAudit {
    private final ServerLevel level;
    private final Blueprint drawing;
    /** Where the drawing's 0, 0, 0 is in the world, 0 up being its ground layer. */
    private final BlockPos zero;
    private final int bottom, top, wide, deep;
    private final Map<BlockPos, Double> reached = new HashMap<>();
    final List<String> faults = new ArrayList<>();

    OutpostAudit(ServerLevel level, String name, BlockPos zero) {
        this.level = level;
        this.drawing = Blueprint.load("outpost/" + name);
        this.zero = zero;
        int lo = 0, hi = 0, w = 0, d = 0;
        for (Blueprint.Cell c : drawing.cells()) {
            lo = Math.min(lo, c.offset().getY()); hi = Math.max(hi, c.offset().getY());
            w = Math.max(w, c.offset().getX() + 1); d = Math.max(d, c.offset().getZ() + 1);
        }
        bottom = lo; top = hi; wide = w; deep = d;
    }

    private String drawn(BlockPos at) { return at.subtract(zero).toShortString(); }

    OutpostAudit run() {
        walk(zero.offset(wide / 2, 1, -2));
        drawing.cells().forEach(c -> {
            BlockPos at = zero.offset(c.offset());
            String m = c.marker() == null ? "" : c.marker();
            if (m.equals("guard") && !reached.containsKey(at)) faults.add("a guard's post nobody can walk to: " + drawn(at));
            if (m.startsWith("loot:") && !beside(at)) faults.add("a chest nobody can get to: " + m + " at " + drawn(at));
        });
        rooms();
        CityAudit.run(level, zero.getX() - 1, zero.getY() + bottom + 1, zero.getZ() - 1, zero.getX() + wide, zero.getY() + top, zero.getZ() + deep, true).found()
                .forEach((kind, places) -> faults.add(kind + " x" + places.size() + ": " + places.stream().limit(12).map(this::drawn).toList()));
        return this;
    }

    private boolean beside(BlockPos at) {
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-2, -2, -2), at.offset(2, 1, 2))) if (reached.containsKey(p)) return true;
        return false;
    }

    private static boolean passable(BlockState s) {
        return s.isAir() || s.getBlock() instanceof DoorBlock || s.getBlock() instanceof FenceGateBlock || s.is(BlockTags.CLIMBABLE) || s.getBlock() instanceof TrapDoorBlock;
    }
    private boolean clear(BlockPos at) { BlockState s = level.getBlockState(at); return passable(s) || s.getCollisionShape(level, at).isEmpty(); }
    private double top(BlockPos at) { var shape = level.getBlockState(at).getCollisionShape(level, at); return shape.isEmpty() ? 0 : shape.max(Direction.Axis.Y); }

    /** The height feet stand at in this cell, or NaN. */
    private double stand(BlockPos at) {
        BlockState in = level.getBlockState(at);
        if (!in.getFluidState().isEmpty()) return Double.NaN;
        boolean stair = in.getBlock() instanceof StairBlock && in.getValue(StairBlock.HALF) == Half.BOTTOM;
        double low = passable(in) ? in.getBlock() instanceof TrapDoorBlock && top(at) < .3 ? top(at) : 0 : top(at);
        if (low > .57 && !stair) return Double.NaN;
        if (low <= 0) {
            BlockState under = level.getBlockState(at.below());
            boolean hatch = under.getBlock() instanceof TrapDoorBlock && top(at.below()) > .9;
            if (!hatch && (passable(under) || top(at.below()) < .87 || top(at.below()) > 1)) return Double.NaN;
        }
        double feet = at.getY() + (stair ? .5 : low);
        for (int y = at.getY() + 1; y < feet + 1.8; y++) if (!clear(at.atY(y))) return Double.NaN;
        return feet;
    }
    private boolean in(BlockPos p) {
        BlockPos o = p.subtract(zero);
        return o.getX() >= -3 && o.getZ() >= -3 && o.getX() < wide + 3 && o.getZ() < deep + 3 && o.getY() >= bottom && o.getY() <= top + 1;
    }

    private void walk(BlockPos from) {
        if (Double.isNaN(stand(from))) { faults.add("nowhere to stand outside the gate: " + drawn(from)); return; }
        ArrayDeque<BlockPos> next = new ArrayDeque<>(List.of(from));
        reached.put(from, stand(from));
        while (!next.isEmpty()) {
            BlockPos at = next.poll();
            double feet = reached.get(at);
            boolean ladder = level.getBlockState(at).is(BlockTags.CLIMBABLE);
            for (int dy : new int[] {-1, 1}) {
                BlockPos to = at.above(dy);
                boolean climb = level.getBlockState(to).is(BlockTags.CLIMBABLE);
                if ((ladder || climb) && in(to) && clear(to) && clear(to.above()) && !reached.containsKey(to)) { reached.put(to, (double) to.getY()); next.add(to); }
            }
            for (Direction d : Direction.Plane.HORIZONTAL) for (int dy = -2; dy <= 1; dy++) {
                BlockPos to = at.relative(d).above(dy);
                if (reached.containsKey(to) || !in(to)) continue;
                double there = stand(to);
                if (Double.isNaN(there)) {
                    if (dy == 0 && level.getBlockState(to).is(BlockTags.CLIMBABLE)) { reached.put(to, (double) to.getY()); next.add(to); }
                    continue;
                }
                if (there - feet > 1.05 || feet - there > 2.05 || there - feet > .6 && !clear(at.above(2)) || feet - there > .6 && !clear(to.above(2))) continue;
                reached.put(to, there);
                next.add(to);
            }
        }
    }

    private boolean indoors(BlockPos at) { return !Double.isNaN(stand(at)) && level.getBrightness(LightLayer.SKY, at) < 13; }

    /** Patches of floor under a roof, two by two or more, that nobody can walk to. */
    private void rooms() {
        Set<BlockPos> seen = new HashSet<>();
        for (BlockPos p : BlockPos.betweenClosed(zero.offset(0, bottom + 1, 0), zero.offset(wide - 1, top, deep - 1))) {
            BlockPos start = p.immutable();
            if (!indoors(start) || !seen.add(start)) continue;
            ArrayDeque<BlockPos> next = new ArrayDeque<>(List.of(start));
            int size = 0;
            boolean walked = false, floor = false;
            while (!next.isEmpty()) {
                BlockPos at = next.poll();
                size++;
                walked |= reached.containsKey(at);
                floor |= whole(at) && whole(at.east()) && whole(at.south()) && whole(at.east().south());
                for (Direction d : Direction.Plane.HORIZONTAL) {
                    BlockPos to = at.relative(d);
                    if (in(to) && indoors(to) && seen.add(to)) next.add(to);
                }
            }
            if (!walked && floor) faults.add("floor nobody can walk to: " + size + " cells round " + drawn(start));
        }
    }
    private boolean whole(BlockPos at) { return indoors(at) && level.getBlockState(at.below()).isSolidRender(level, at.below()); }
}
