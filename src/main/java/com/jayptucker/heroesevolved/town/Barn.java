package com.jayptucker.heroesevolved.town;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.village.VillageTickets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BiomeTags;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * Peter's barn, alone in its wheat past the first town's last lamp (docs/agents/new-world.md, "The barn"). Not part of the
 * town: its place is picked with the town's ({@link FirstTown}) and it is put up by itself, once, on land that is already
 * made, while the players are still on their way down. To leave it out, have {@link #spot} answer null.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class Barn {
    /** Its drawing, facing north: its door is in the middle of that side, three rows in, with the ground they arrive on before it. */
    static final String DRAWING = "town/outside/barn";
    static final int WIDE = 15, DEEP = 22;
    /** How far past the last lamp it stands, in blocks. */
    static final int LEAST = 150, MOST = 250;
    /** How far the wheat grows round it, and how far toward the town from its door. */
    static final int FIELD = 26, FRONT = 60;
    /** How wide the way from the last lamp to the wheat is kept clear of trees, either side of its middle. */
    private static final int WAY = 4;

    /** Where it stands: its first block, how it is turned (its door looks at the town), and where the way to it starts. */
    public record Spot(BlockPos origin, Rotation turn, BlockPos lamp) {
        public BlockPos cell(int x, int y, int z) { return origin.offset(new BlockPos(x, y, z).rotate(turn)); }
        /** The step outside its door. */
        public BlockPos door() { return cell(WIDE / 2, 1, -1); }
        /** Which way its door looks. */
        public Direction facing() { return turn.rotate(Direction.NORTH); }
        /** The spot in the wheat, on the way from town, from which somebody looks back at the lamps. */
        public BlockPos lookBack() { return door().relative(facing(), 24); }
        List<BlockPos> marked(String marker) {
            List<BlockPos> out = new ArrayList<>();
            if (marker.equals("wheat_look_back")) out.add(lookBack());
            if (Blueprint.exists(DRAWING)) for (BlockPos at : Blueprint.load(DRAWING).markerOffsets(marker)) out.add(cell(at.getX(), at.getY(), at.getZ()));
            return out;
        }
        /** Whether {@code at} is within {@code r} of its field, or of the way to it from the last lamp. */
        boolean near(BlockPos at, int r) {
            BoundingBox field = land(this).inflatedBy(r);
            if (at.getX() >= field.minX() && at.getX() <= field.maxX() && at.getZ() >= field.minZ() && at.getZ() <= field.maxZ()) return true;
            double wx = door().getX() - lamp.getX(), wz = door().getZ() - lamp.getZ(), dx = at.getX() - lamp.getX(), dz = at.getZ() - lamp.getZ();
            double t = Math.clamp((dx * wx + dz * wz) / Math.max(1, wx * wx + wz * wz), 0, 1);
            return Math.hypot(dx - wx * t, dz - wz * t) < r + WAY;
        }
        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putLong("at", origin.asLong());
            t.putInt("turn", turn.ordinal());
            t.putLong("lamp", lamp.asLong());
            return t;
        }
        static Spot load(CompoundTag t) { return new Spot(BlockPos.of(t.getLong("at")), Rotation.values()[Math.clamp(t.getInt("turn"), 0, 3)], BlockPos.of(t.getLong("lamp"))); }
    }

    private Barn() {}

    // ------------------------------------------------------------------
    // Where
    // ------------------------------------------------------------------

    /**
     * A level place for it past the end of {@code plan}'s way out: straight on if the land allows, and otherwise further and
     * further round. Everything between is dry and never steep, and the dome can be seen from its door. Null if there is none.
     */
    static @Nullable Spot spot(TownPlan plan, TownStructure.Ground ground, int sea) {
        TownPlan.Edge edge = plan.edge();
        Observatory.Dome dome = Observatory.in(plan);
        if (edge == null || dome == null) return null;
        BlockPos lamp = edge.at(), top = dome.cell(LabGeometry.LAMP[0], LabGeometry.LAMP[1], LabGeometry.LAMP[2]);
        double straight = Math.atan2(edge.out().getStepZ(), edge.out().getStepX());
        for (int off : new int[] {0, 15, -15, 30, -30, 45, -45, 60, -60})
            for (int far = LEAST + 20; far <= MOST - 20; far += 20) {
                double a = straight + Math.toRadians(off);
                Spot s = fits(ground, sea, lamp, top, lamp.getX() + (int) Math.round(Math.cos(a) * far), lamp.getZ() + (int) Math.round(Math.sin(a) * far));
                if (s != null) return s;
            }
        return null;
    }

    private static @Nullable Spot fits(TownStructure.Ground ground, int sea, BlockPos lamp, BlockPos top, int x, int z) {
        // The guess first: it is a hundred times cheaper than the real height.
        if (ground.guesses() && (!FirstTown.dry(ground, x, z, sea) || !crossed(ground, sea, lamp, x, z, true))) return null;
        int y = ground.height(x, z);
        var biome = ground.biome(x, y, z);
        if (y <= sea + 1 || biome.is(BiomeTags.IS_FOREST) || biome.is(BiomeTags.IS_TAIGA) || biome.is(BiomeTags.IS_JUNGLE) || biome.is(BiomeTags.IS_RIVER) || biome.is(BiomeTags.IS_OCEAN)) return null;
        for (int dx = -10; dx <= 10; dx += 10) for (int dz = -10; dz <= 10; dz += 10) if (Math.abs(ground.height(x + dx, z + dz) - y) > 2) return null;
        if (!crossed(ground, sea, lamp, x, z, false)) return null;
        // From its door the dome stands clear of the land between.
        double eye = y + 2.6, tall = top.getY() - eye, reach = Math.hypot(top.getX() - x, top.getZ() - z);
        for (double d = 16; d < reach - 24; d += 12) {
            double t = d / reach;
            if (ground.height(Mth.floor(Mth.lerp(t, x, top.getX())), Mth.floor(Mth.lerp(t, z, top.getZ()))) + 1 > eye + tall * t) return null;
        }
        Direction facing = Direction.getNearest(lamp.getX() - x, 0, lamp.getZ() - z);
        Rotation turn = switch (facing) { case EAST -> Rotation.CLOCKWISE_90; case SOUTH -> Rotation.CLOCKWISE_180; case WEST -> Rotation.COUNTERCLOCKWISE_90; default -> Rotation.NONE; };
        BlockPos middle = new BlockPos(WIDE / 2, 0, DEEP / 2).rotate(turn);
        return new Spot(new BlockPos(x - middle.getX(), y - 1, z - middle.getZ()), turn, lamp);
    }

    /** Whether the land from the last lamp to {@code x, z} can be run across: dry, and no step in it steeper than one in two. */
    private static boolean crossed(TownStructure.Ground ground, int sea, BlockPos lamp, int x, int z, boolean rough) {
        double far = Math.hypot(x - lamp.getX(), z - lamp.getZ());
        int before = lamp.getY();
        for (double d = 8; d <= far; d += 8) {
            int wx = Mth.floor(Mth.lerp(d / far, lamp.getX(), x)), wz = Mth.floor(Mth.lerp(d / far, lamp.getZ(), z));
            int h = rough ? ground.rough(wx, wz) : ground.height(wx, wz);
            if (h <= sea || Math.abs(h - before) > (rough ? 6 : 4)) return false;
            before = h;
        }
        return true;
    }

    // ------------------------------------------------------------------
    // Putting it up
    // ------------------------------------------------------------------

    private static final String KEY = "first_town:barn";

    /** Once the town is chosen, its land is made and it is put up, before anyone can have come near. */
    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 20 != 13) return;
        ServerLevel world = NewWorld.world(event.getServer());
        if (world == null || FirstTown.plan(world) == null) return;
        FirstTown.Data d = FirstTown.Data.of(world);
        if (d.barn == null || d.barnUp || !Blueprint.exists(DRAWING)) return;
        VillageTickets.hold(world, d.barn.door().relative(d.barn.facing(), 16), KEY, 7);
        BoundingBox land = land(d.barn);
        for (int x = land.minX() >> 4; x <= land.maxX() >> 4; x++) for (int z = land.minZ() >> 4; z <= land.maxZ() >> 4; z++) if (!world.hasChunk(x, z)) return;
        raise(world, d.barn);
        d.barnUp = true;
        d.setDirty();
        VillageTickets.release(KEY);
    }

    /** The ground it and its wheat take up. */
    private static BoundingBox land(Spot s) {
        BlockPos front = s.door().relative(s.facing(), FRONT), back = s.cell(WIDE / 2, 0, DEEP - 1);
        return new BoundingBox(Math.min(front.getX(), back.getX()) - FIELD, 0, Math.min(front.getZ(), back.getZ()) - FIELD,
                Math.max(front.getX(), back.getX()) + FIELD, 0, Math.max(front.getZ(), back.getZ()) + FIELD);
    }

    static void raise(ServerLevel world, Spot s) {
        // The field: an oval round the barn, drawn out toward the town, its edge uneven.
        BoundingBox land = land(s);
        Direction out = s.facing(), across = out.getClockWise();
        BlockPos door = s.door();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        double length = FRONT + DEEP + FIELD / 2.0;
        for (int x = land.minX(); x <= land.maxX(); x++) for (int z = land.minZ(); z <= land.maxZ(); z++) {
            int f = (x - door.getX()) * out.getStepX() + (z - door.getZ()) * out.getStepZ(), a = (x - door.getX()) * across.getStepX() + (z - door.getZ()) * across.getStepZ();
            // From the back of the field (-1) to its end toward the town (1).
            double along = (f + DEEP + FIELD / 2.0) / length * 2 - 1, edge = Math.sin(x * .7) * .04 + Math.sin(z * .9 + 2) * .04;
            if (along * along + (double) a * a / (FIELD * FIELD) > 1 + edge) continue;
            BlockPos in = new BlockPos(x, 0, z).subtract(s.origin().atY(0)).rotate(TownPlan.back(s.turn()));
            if (in.getX() >= -2 && in.getX() <= WIDE + 1 && in.getZ() >= -2 && in.getZ() <= DEEP + 1) continue;
            at.set(x, clear(world, x, z), z);
            if (!world.getBlockState(at).is(BlockTags.DIRT) || !world.getFluidState(at.above()).isEmpty()) continue;
            // A trodden path from the door through it.
            if (Math.abs(a) <= 1 && f > 0) { set(world, at, (Math.floorMod(x * 31 + z * 17, 5) < 2 ? Blocks.COARSE_DIRT : Blocks.DIRT_PATH).defaultBlockState()); continue; }
            set(world, at, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, FarmBlock.MAX_MOISTURE));
            set(world, at.above(), Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, Math.floorMod(x * 7 + z * 13 + (x * z >> 3), 9) == 0 ? 6 : 7));
        }
        // No tree stands in the way from the last lamp to it.
        BlockPos lamp = s.lamp();
        double far = Math.hypot(door.getX() - lamp.getX(), door.getZ() - lamp.getZ()), nx = -(door.getZ() - lamp.getZ()) / far, nz = (door.getX() - lamp.getX()) / far;
        for (double d = 2; d < far - FRONT; d++) for (int w = -WAY; w <= WAY; w++) {
            int x = Mth.floor(Mth.lerp(d / far, lamp.getX(), door.getX()) + nx * w), z = Mth.floor(Mth.lerp(d / far, lamp.getZ(), door.getZ()) + nz * w);
            if (world.hasChunk(x >> 4, z >> 4)) clear(world, x, z);
        }
        // The barn itself: level ground under it, then its own blocks.
        for (int dx = -2; dx <= WIDE + 1; dx++) for (int dz = -2; dz <= DEEP + 1; dz++) {
            BlockPos c = s.cell(dx, 0, dz);
            clear(world, c.getX(), c.getZ());
            for (int y = 10; y > 0; y--) if (!world.getBlockState(c.above(y)).isAir()) set(world, c.above(y), Blocks.AIR.defaultBlockState());
            boolean under = dx >= 0 && dx < WIDE && dz >= 0 && dz < DEEP;
            set(world, c, (under ? Blocks.COARSE_DIRT : Blocks.GRASS_BLOCK).defaultBlockState());
            for (int y = 1; y < 6 && world.getBlockState(c.below(y)).canBeReplaced(); y++) set(world, c.below(y), Blocks.DIRT.defaultBlockState());
        }
        world.getServer().getStructureManager().getOrCreate(ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, DRAWING))
                .placeInWorld(world, s.origin(), s.origin(), new StructurePlaceSettings().setRotation(s.turn()).setKnownShape(true).setLiquidSettings(LiquidSettings.IGNORE_WATERLOGGING), world.random, QUIET);
    }

    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static void set(ServerLevel world, BlockPos at, BlockState state) { world.setBlock(at, state, QUIET); }

    /** Takes whatever grows in a column off it, trees and all, and returns the height of the ground block there. */
    private static int clear(ServerLevel world, int x, int z) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x, world.getHeight(Heightmap.Types.WORLD_SURFACE, x, z), z);
        while (at.getY() > world.getMinBuildHeight()) {
            BlockState s = world.getBlockState(at);
            boolean grown = s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES) || s.getFluidState().isEmpty() && s.canBeReplaced() || s.is(BlockTags.FLOWERS) || s.is(Blocks.BEE_NEST);
            if (!grown) break;
            if (!s.isAir()) set(world, at, Blocks.AIR.defaultBlockState());
            at.move(Direction.DOWN);
        }
        return at.getY();
    }
}
