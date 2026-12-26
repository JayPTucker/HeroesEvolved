package com.jayptucker.heroesevolved.town;

import com.jayptucker.heroesevolved.structure.Blueprint;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.phys.AABB;

/** What is left of Guynorman's lab, for the tests of the story there. */
public final class LabWreckTestHelp {
    private LabWreckTestHelp() {}

    /** How many of {@code part}'s cells are as the wreck has them, of how many. */
    public static int[] count(ServerLevel world, LabWreck.Part part) { return LabWreck.count(world, part); }

    /** Whether nothing the wreck puts there is left, where the lab's own drawing has something else; and his frames have in them what they had. */
    public static boolean whole(ServerLevel world, LabWreck.Part part) {
        Observatory.Dome dome = Observatory.in(FirstTown.plan(world));
        var origin = dome.origin().below(part.deep);
        java.util.Map<net.minecraft.core.BlockPos, Blueprint.Cell> drawn = new java.util.HashMap<>();
        Blueprint.load(part.whole).cells().forEach(c -> drawn.put(c.offset(), c));
        int left = 0, all = 0;
        for (Blueprint.Cell c : Blueprint.load(part.drawing).cells()) {
            Blueprint.Cell was = drawn.get(c.offset());
            if (was == null || was.state().is(c.state().getBlock())) continue;
            all++;
            if (world.getBlockState(origin.offset(c.offset().rotate(dome.turn()))).is(c.state().getBlock())) left++;
        }
        var at = net.minecraft.world.phys.Vec3.atCenterOf(dome.cell(10, 1, 16));
        long empty = part == LabWreck.Part.BELOW ? 0 : world.getEntitiesOfClass(ItemFrame.class, AABB.ofSize(at, 60, 24, 60), f -> f.getItem().isEmpty()).size();
        return left <= all * .02 && empty == 0;
    }
}
