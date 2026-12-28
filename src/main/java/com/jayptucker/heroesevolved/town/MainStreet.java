package com.jayptucker.heroesevolved.town;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * The first town's main street, for a scene that happens all along it ({@code reborn/NightCall}): how far down it a thing is, where its
 * lamps hang and which doors open on it. It is measured from the crossing by the green toward the end that people leave town by, so
 * {@code down} is 0 at the green and {@link StreetView#end} under the last lamp; {@code right} is to the right hand of somebody looking that way.
 */
public final class MainStreet {
    /**
     * A door somebody can knock at from the street: its lower half, which way out of it is, and the lot it lets into.
     *
     * @param room how many blocks high it is clear in front of it, but for a step up to the street
     */
    public record Door(BlockPos at, Direction out, TownPlan.Lot lot, double down, double right, int room) {
        /** The middle of its sill, on its outer face. */
        public Vec3 sill() { return Vec3.atBottomCenterOf(at).add(Vec3.atLowerCornerOf(out.getNormal()).scale(.5)); }
        public Vec3 way() { return Vec3.atLowerCornerOf(out.getNormal()); }
        public String is() { return lot.design() == null ? "" : lot.design().id(); }
    }

    /** All of the building {@code door} lets into, from its floor to over its roof. */
    public static BoundingBox box(TownPlan plan, Door door) { return Kept.box(plan, door.lot); }

    /** How far into its lot a building's front may stand. */
    private static final int DEEP = 9;
    /** How far back past the green the street is known. */
    private static final int BACK = 40;

    private final TownPlan plan;
    private final TownPlan.Street main;
    public final StreetView view;

    private MainStreet(TownPlan plan) {
        this.plan = plan;
        main = plan.streets.getFirst();
        int way = plan.stageSide() == 0 ? 1 : plan.stageSide(), end = way > 0 ? main.to() : -main.from(), from = -Math.min(BACK, way > 0 ? -main.from() : main.to());
        List<Integer> heights = new ArrayList<>();
        for (int down = from; down <= end; down++) heights.add(main.height(way * down));
        BlockPos origin = plan.at(0, main.line());
        view = new StreetView(origin, plan.turn.rotate(way > 0 ? Direction.EAST : Direction.WEST), from, List.copyOf(heights), lamps(new StreetView(origin, plan.turn.rotate(way > 0 ? Direction.EAST : Direction.WEST), from, heights, List.of())));
    }
    public static @Nullable MainStreet of(ServerLevel world) {
        TownPlan plan = FirstTown.plan(world);
        return plan == null || plan.streets.isEmpty() ? null : new MainStreet(plan);
    }

    /** Its lamps from the green down to the last, which hangs where people leave the town by. */
    private List<BlockPos> lamps(StreetView v) {
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos at : TownGround.lamps(plan)) {
            Vec3 in = Vec3.atBottomCenterOf(at);
            if (Math.abs(v.right(in)) <= TownPlan.MAIN + TownPlan.WALK && v.down(in) >= -4) out.add(at);
        }
        int way = plan.stageSide();
        if (way != 0) {
            BlockPos foot = plan.at((way > 0 ? main.to() : main.from()) - way, -way * (main.half() + 1));
            out.add(foot.atY(Math.ceilDiv(main.height((way > 0 ? main.to() : main.from()) - way), 2) + 6).relative(plan.turn.rotate(-way > 0 ? Direction.NORTH : Direction.SOUTH)));
        }
        out.sort(Comparator.comparingDouble(at -> v.down(Vec3.atBottomCenterOf(at))));
        return List.copyOf(out);
    }
    /** The bell on the green. */
    public BlockPos bell(ServerLevel world) { return com.jayptucker.heroesevolved.village.Villages.bell(world, plan.bell().atY((int) view.high(0) + 2)); }

    /** Every front door on it that is there now, from the last lamp back to the green and past it. */
    public List<Door> doors(ServerLevel world) {
        List<Door> out = new ArrayList<>();
        for (TownPlan.Lot lot : plan.lots) {
            if (lot.design() == null) continue;
            Direction front = lot.turn().rotate(Direction.NORTH);
            if (front.getAxis() != Direction.Axis.Z) continue;
            int face = front == Direction.NORTH ? lot.rect().v0() : lot.rect().v1();
            if (Math.abs(face - main.line()) > TownPlan.MAIN + TownPlan.WALK + 4) continue;
            Door door = door(world, lot, front, face);
            if (door != null) out.add(door);
        }
        out.sort(Comparator.comparingDouble(Door::down).reversed());
        return out;
    }
    private @Nullable Door door(ServerLevel world, TownPlan.Lot lot, Direction front, int face) {
        TownPlan.Rect r = lot.rect();
        Direction out = plan.turn.rotate(front);
        for (int deep = 0; deep < DEEP; deep++) for (int i = 0; i <= r.u1() - r.u0(); i++) {
            // From the middle of its front to the sides.
            int u = r.midU() + (i % 2 == 0 ? i / 2 : -(i + 1) / 2);
            if (u < r.u0() || u > r.u1()) continue;
            for (int y = 0; y <= 4; y++) {
                BlockPos at = plan.at(u, face - front.getStepZ() * deep).atY(lot.ground() + y);
                BlockState is = world.getBlockState(at);
                if (!(is.getBlock() instanceof DoorBlock) || is.getValue(DoorBlock.HALF) != DoubleBlockHalf.LOWER || is.getValue(DoorBlock.FACING).getAxis() != out.getAxis()) continue;
                Vec3 in = Vec3.atBottomCenterOf(at);
                int room = 0;
                // (Where the street climbs there is a step in front of some doors: whoever stands there has their feet on it, and only what is over it is in their way.)
                while (room < 7 && (room == 0 ? world.getBlockState(at.relative(out)).getCollisionShape(world, at.relative(out)).isEmpty() : clear(world, at.above(room), out))) room++;
                return new Door(at, out, lot, view.down(in), view.right(in), room);
            }
        }
        return null;
    }
    private static boolean clear(ServerLevel world, BlockPos at, Direction out) {
        for (int far = 1; far <= 3; far++) if (!world.getBlockState(at.relative(out, far)).getCollisionShape(world, at.relative(out, far)).isEmpty()) return false;
        return true;
    }
}
