package com.jayptucker.heroesevolved.phasing;

import com.jayptucker.heroesevolved.newpower.Press;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** What the previews need of Geokinesis's own package: fresh ground each time, holes already open, and stone over the boots. */
public final class GeoPreviewLink {
    private GeoPreviewLink() {}

    /** The flat world's own turf, put back over whatever the last scene did to it. */
    public static void reset(ServerPlayer p) {
        GeoMoves.forget(p); DensityService.forget(p);
        com.jayptucker.heroesevolved.conjure.ConjuredArmor.end(p, true);
        DensityService.track(p);
        ServerLevel level = p.serverLevel();
        BlockPos at = p.blockPosition();
        int top = at.getY() - 1;
        for (int x = -16; x <= 16; x++) for (int z = -12; z <= 24; z++) for (int y = -3; y <= 8; y++)
            level.setBlock(new BlockPos(at.getX() + x, top + y, at.getZ() + z), (y > 0 ? Blocks.AIR : y == 0 ? Blocks.GRASS_BLOCK : y == -3 ? Blocks.STONE : Blocks.DIRT).defaultBlockState(), 2);
        for (var item : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, p.getBoundingBox().inflate(32))) item.discard();
    }
    /** A hole of theirs, open since a while ago: columns from where they stand, across and ahead. */
    public static void hole(ServerPlayer p, Vec3 from, int depth, int... xz) {
        List<BlockPos> cells = new ArrayList<>();
        for (int i = 0; i < xz.length; i += 2) cells.add(BlockPos.containing(from.add(xz[i], -.5, xz[i + 1])));
        Pits.Pit pit = Pits.open(p, cells, depth, 1);
        if (pit != null) { pit.due = 0; Pits.tick(p.getServer()); }
    }
    public static void planted(ServerPlayer p) { DensityService.fillRoot(p); }
    public static void broken(ServerPlayer p) { if (!Plates.PLATES.surging(p)) Plates.PLATES.surge(p, true); }
    public static void level(ServerPlayer p) { Plates.PLATES.endSurge(p); }
    public static boolean press(ServerPlayer p, GeoMoves.Move move, Press how) { Press.down(p, move.key); return GeoMoves.press(p, move, how); }
    /** While the ground is broken: a slab up, or down. */
    public static void slab(ServerPlayer p, GeoMoves.Move move) { Plates.slab(p, move == GeoMoves.Move.ROCK); }
    public static void kick(ServerPlayer p) { Columns.kick(p); }
    public static void next(ServerPlayer p) { Lifts.next(p); }
    public static void release(ServerPlayer p, GeoMoves.Move move) { GeoMoves.release(p, move); }
}
