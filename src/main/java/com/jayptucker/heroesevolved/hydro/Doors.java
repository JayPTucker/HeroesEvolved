package com.jayptucker.heroesevolved.hydro;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.effects.WorldMutationPolicy;
import com.jayptucker.heroesevolved.newpower.Techniques;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.phys.Vec3;

/** Under the Door: sent at a shut one, it goes underneath, and opens it from the other side. */
final class Doors {
    private Doors() {}

    static void pass(ServerPlayer p, Vec3 was, Vec3 now) {
        double far = was.distanceTo(now);
        for (double d = 0; d <= far + .01; d += .5) if (open(p, BlockPos.containing(was.lerp(now, far < .01 ? 0 : d / far).add(0, .2, 0)))) return;
    }
    /** A whip that ended against one. */
    static void under(ServerPlayer p, Vec3 from, Vec3 end) {
        Vec3 on = end.subtract(from);
        if (on.lengthSqr() > .01) open(p, BlockPos.containing(end.add(on.normalize().scale(.6))));
    }
    private static boolean open(ServerPlayer p, BlockPos pos) {
        ServerLevel level = p.serverLevel();
        if (!level.hasChunkAt(pos)) return false;
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof DoorBlock door) || state.getValue(DoorBlock.OPEN) || state.is(Blocks.IRON_DOOR)
                || !WorldMutationPolicy.mayUse(p, level, pos) || !Techniques.find(p, ModAbilities.HYDROKINESIS_ID, "under_the_door")) return false;
        door.setOpen(p, level, state, pos, true);
        HydroMoves.show(p, Piece.HYDRO_RING, Vec3.atBottomCenterOf(pos), Vec3.atBottomCenterOf(pos), .9, null);
        return true;
    }
}
