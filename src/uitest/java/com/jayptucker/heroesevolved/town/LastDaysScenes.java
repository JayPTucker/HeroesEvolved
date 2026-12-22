package com.jayptucker.heroesevolved.town;

import com.jayptucker.heroesevolved.flare.FlareNews;
import com.jayptucker.heroesevolved.village.Rebuild;
import com.jayptucker.heroesevolved.village.VillageMemory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.phys.Vec3;

/** A town as the flare gets close, for {@code uitest/NoonPreview}: everything its last days do to it, at once. */
public final class LastDaysScenes {
    private LastDaysScenes() {}

    /** Lets {@code bell}'s town do all that is still to be done at the stage it is at now. */
    public static String all(ServerLevel level, BlockPos bell) {
        VillageMemory.Village v = VillageMemory.of(level, bell);
        for (int i = 0; i < 120; i++) { LastDays.pass(level, v); LastDays.hurry(); }
        for (var s : Rebuild.all(level)) if (s.bell().equals(v.bell()) && FlareNews.stage(level.getServer()) == FlareNews.Stage.TURNED) Rebuild.hurry(level, s, 400);
        return FlareNews.stage(level.getServer()) + ": " + LastDays.boarded(level, v.bell()) + " houses boarded, " + LastDays.broken(level, v.bell()) + " shops broken into";
    }

    /** From across the street of the first building whose design starts with {@code folder}: the {@code nth} of them. */
    public static Vec3[] front(ServerLevel level, BlockPos bell, String folder, int nth) {
        TownPlan plan = TownStructure.planAt(level, bell);
        var lots = plan.lots().stream().filter(l -> l.design() != null && l.design().id().startsWith(folder)).toList();
        TownPlan.Lot lot = lots.get(nth % lots.size());
        Direction street = plan.turn(lot).rotate(Direction.NORTH), side = street.getClockWise();
        Vec3 middle = Vec3.atCenterOf(plan.box(lot.rect(), lot.ground(), lot.ground() + 1).getCenter());
        double deep = (street.getAxis() == Direction.Axis.X ? plan.box(lot.rect(), 0, 1).getXSpan() : plan.box(lot.rect(), 0, 1).getZSpan()) / 2.0;
        Vec3 face = middle.add(street.getStepX() * deep, 3, street.getStepZ() * deep);
        // Wherever across the street no tree, lamp or neighbour stands between.
        for (double out : new double[] {11, 9, 7, 13, 5})
            for (double along : new double[] {6, -6, 3, -3, 0, 9, -9})
                for (double up : new double[] {1.6, 0, 4, 7}) {
                    Vec3 eye = face.add(street.getStepX() * out + side.getStepX() * along, up, street.getStepZ() * out + side.getStepZ() * along);
                    if (clear(level, eye, face.add(street.getStepX() * .6, 0, street.getStepZ() * .6)) && clear(level, eye, face.add(street.getStepX() * .6 + side.getStepX() * 2.5, 1, street.getStepZ() * .6 + side.getStepZ() * 2.5))
                            && clear(level, eye, face.add(street.getStepX() * .6 - side.getStepX() * 2.5, 1, street.getStepZ() * .6 - side.getStepZ() * 2.5))) return new Vec3[] {eye, face};
                }
        return new Vec3[] {face.add(street.getStepX() * 11, 9, street.getStepZ() * 11), face};
    }

    private static boolean clear(ServerLevel level, Vec3 from, Vec3 to) {
        return level.clip(new net.minecraft.world.level.ClipContext(from, to, net.minecraft.world.level.ClipContext.Block.VISUAL, net.minecraft.world.level.ClipContext.Fluid.NONE, net.minecraft.world.phys.shapes.CollisionContext.empty())).getType() == net.minecraft.world.phys.HitResult.Type.MISS;
    }

    /** Down main street, from one end of the town's middle. */
    public static Vec3[] street(ServerLevel level, BlockPos bell) {
        TownPlan plan = TownStructure.planAt(level, bell);
        int ground = plan.lots().getFirst().ground() + 1;
        BlockPos a = plan.at(-26, 0), b = plan.at(30, 1);
        return new Vec3[] {new Vec3(a.getX() + .5, ground + 4, a.getZ() + .5), new Vec3(b.getX() + .5, ground + 4, b.getZ() + .5)};
    }

    /** The nearest clear view of {@code face}, {@code far} blocks off, from about where it looks. */
    public static Vec3[] portrait(ServerLevel level, Vec3 face, float yaw, double far) { return TownScenes.clear(level, face, yaw, far); }
}
