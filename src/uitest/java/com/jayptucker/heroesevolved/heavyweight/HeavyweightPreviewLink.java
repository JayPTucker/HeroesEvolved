package com.jayptucker.heroesevolved.heavyweight;

import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import com.jayptucker.heroesevolved.village.PlayerBuilt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/** What the photographs of Heavyweight (uitest/NewPowersPreview) set up by hand, from inside its own package. */
public final class HeavyweightPreviewLink {
    private HeavyweightPreviewLink() {}

    public static void reset(ServerPlayer p) { WholeHouse.clear(); Load.dropAll(p); HeavyweightService.forget(p); }

    /** The ground whole again, and nothing left standing on it from the scene before (a wall pushed over, a house moved). */
    public static void sweep(ServerLevel level, Vec3 round) {
        HeavyweightService.clear();
        BlockPos at = BlockPos.containing(round);
        for (BlockPos b : BlockPos.betweenClosed(at.offset(-26, 0, -26), at.offset(26, 15, 26))) if (!level.getBlockState(b).isAir()) level.setBlock(b, Blocks.AIR.defaultBlockState(), 18);
        for (Entity e : level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, new net.minecraft.world.phys.AABB(at).inflate(40))) e.discard();
    }

    /** A block of {@code what} already up on the shoulder. */
    public static void load(ServerPlayer p, Block... what) {
        for (Block b : what) need(Load.take(p, Load.Kind.BLOCK, HeftShape.one(b.defaultBlockState()), Weighing.of(p.level(), b.defaultBlockState()), p.position().add(0, 1, 1), null, null) != null, "no room for " + b);
    }
    public static void lift(ServerPlayer p, Entity body, boolean gently) { need(Load.take(p, body, gently) != null, "couldn't lift " + body); }
    /** A slab of earth three across and an oak, as if torn up here. */
    public static void slab(ServerPlayer p) {
        List<HeftShape.Cell> cells = new ArrayList<>();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) { cells.add(new HeftShape.Cell(new BlockPos(x, 0, z), Blocks.GRASS_BLOCK.defaultBlockState())); if (x == 0 || z == 0) cells.add(new HeftShape.Cell(new BlockPos(x, -1, z), Blocks.DIRT.defaultBlockState())); }
        need(Load.take(p, Load.Kind.SLAB, new HeftShape(cells, false), Weighing.SLAB, p.position(), null, null) != null, "no room for a slab");
    }
    public static void tree(ServerPlayer p) {
        List<HeftShape.Cell> cells = new ArrayList<>();
        oak((at, state) -> cells.add(new HeftShape.Cell(at, state)));
        need(Load.take(p, Load.Kind.TREE, new HeftShape(cells, true), 3, p.position(), null, null) != null, "no room for a tree");
    }
    /** An oak of five logs and its crown, told block by block from its foot. */
    public static void oak(java.util.function.BiConsumer<BlockPos, BlockState> put) {
        for (int y = 0; y < 5; y++) put.accept(new BlockPos(0, y, 0), Blocks.OAK_LOG.defaultBlockState());
        BlockState leaves = Blocks.OAK_LEAVES.defaultBlockState().setValue(BlockStateProperties.DISTANCE, 1);
        for (int y = 3; y <= 6; y++) { int r = y < 5 ? 2 : 1; for (int x = -r; x <= r; x++) for (int z = -r; z <= r; z++) {
            if (Math.abs(x) == r && Math.abs(z) == r && (y == 6 || y == 3) || x == 0 && z == 0 && y < 5) continue;
            put.accept(new BlockPos(x, y, z), leaves);
        } }
    }

    /** Every place filled: a golem's worth of iron first. */
    public static void full(ServerPlayer p) { while (Load.room(p) > 0) load(p, Load.room(p) >= 2 ? Blocks.IRON_BLOCK : Blocks.COBBLESTONE); }
    public static void light(ServerPlayer p) { Load.lighten(p); }
    public static void surge(ServerPlayer p) { need(Weights.WEIGHTS.surge(p, false), "One More refused"); }
    public static void endSurge(ServerPlayer p) { Weights.WEIGHTS.endSurge(p); }
    public static void rug(ServerPlayer p) { need(PullTheRug.canUse(p) && PullTheRug.activate(p, 3), "Pull the Rug refused"); }
    public static void all(ServerPlayer p) { need(IsThatAll.canUse(p) && IsThatAll.activate(p, 3), "Is That All refused"); }
    public static void blow(ServerPlayer p, Entity foe, float much) { p.invulnerableTime = 0; p.hurt(p.damageSources().mobAttack((net.minecraft.world.entity.LivingEntity) foe), much); }
    private static void need(boolean ok, String what) { if (!ok) PreviewQuiet.report("NEW_POWERS FAIL heavyweight: " + what); }

    /** A cottage somebody built, with its lowest corner at {@code at}: seven by six, a door, windows, a bed, a chest and a lamp inside. */
    public static void cottage(ServerPlayer p, BlockPos at, Consumer<BlockPos> placed) {
        ServerLevel level = p.serverLevel();
        java.util.function.BiConsumer<BlockPos, BlockState> put = (o, state) -> { BlockPos b = at.offset(o); level.setBlock(b, state, 18); PlayerBuilt.mark(level, b); placed.accept(b); };
        for (int x = 0; x < 7; x++) for (int z = 0; z < 6; z++) {
            put.accept(new BlockPos(x, 0, z), Blocks.OAK_PLANKS.defaultBlockState());
            boolean edge = x == 0 || z == 0 || x == 6 || z == 5, corner = (x == 0 || x == 6) && (z == 0 || z == 5);
            for (int y = 1; y <= 3; y++) if (edge) {
                if (x == 3 && z == 0 && y < 3) continue;
                boolean window = y == 2 && !corner && ((x == 0 || x == 6) && (z == 2 || z == 3) || (z == 0 || z == 5) && (x == 1 || x == 5));
                put.accept(new BlockPos(x, y, z), corner ? Blocks.OAK_LOG.defaultBlockState() : window ? Blocks.GLASS.defaultBlockState() : Blocks.WHITE_TERRACOTTA.defaultBlockState());
            }
        }
        for (int y = 0; y < 4; y++) for (int x = 0; x < 7; x++) for (int z = y == 3 ? 2 : y - 1; z <= (y == 3 ? 3 : 6 - y); z++) {
            boolean south = z >= 3, rim = z == y - 1 || z == 6 - y;
            if (y == 3 && z > 3) continue;
            BlockState roof = Blocks.DARK_OAK_PLANKS.defaultBlockState();
            if (rim) roof = Blocks.DARK_OAK_STAIRS.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, south ? Direction.NORTH : Direction.SOUTH);
            else if (x != 0 && x != 6) continue;
            else roof = Blocks.WHITE_TERRACOTTA.defaultBlockState();
            put.accept(new BlockPos(x, 4 + y, z), roof);
        }
        BlockState door = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
        put.accept(new BlockPos(3, 1, 0), door);
        put.accept(new BlockPos(3, 2, 0), door.setValue(BlockStateProperties.DOUBLE_BLOCK_HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER));
        BlockState bed = Blocks.RED_BED.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH);
        put.accept(new BlockPos(5, 1, 3), bed.setValue(BlockStateProperties.BED_PART, BedPart.FOOT));
        put.accept(new BlockPos(5, 1, 4), bed.setValue(BlockStateProperties.BED_PART, BedPart.HEAD));
        put.accept(new BlockPos(1, 1, 4), Blocks.CHEST.defaultBlockState());
        put.accept(new BlockPos(1, 1, 3), Blocks.CRAFTING_TABLE.defaultBlockState());
        put.accept(new BlockPos(3, 1, 4), Blocks.LANTERN.defaultBlockState());
        p.setRespawnPosition(level.dimension(), at.offset(5, 1, 4), 0, false, false);
    }
    public static String house(ServerPlayer p) { return WholeHouse.busy(p) ? "busy" : "not busy"; }
    public static Vec3 at(double x, double y, double z) { return new Vec3(x, y, z); }
}
