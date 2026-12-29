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
import net.minecraft.world.level.ChunkPos;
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
    /** How far the field's ground is cut or banked up at the most: what is steeper than that stays as it is, and nothing grows on it. */
    private static final int DEEPEST = 12;
    /** How wide the way from the last lamp to the wheat is kept clear of trees, either side of its middle. */
    private static final int WAY = 4;

    /** How far from its door nothing grows between it and the dome, in blocks. */
    private static final int SEEN = 110;

    /** How far past the last lamp the way goes straight on before it turns for the barn, in blocks: clear of the town's last yards and its sign. */
    private static final int STRAIGHT = 18;

    /** Where it stands: its first block, how it is turned (its door looks at the town), where the way to it starts, and the one bend in that. */
    public record Spot(BlockPos origin, Rotation turn, BlockPos lamp, BlockPos bend) {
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
            return off(at.getX(), at.getZ()) < r + WAY;
        }
        /** Whether its field, or the way to it, comes within {@code r} blocks of {@code lot} (its heights don't matter). */
        boolean meets(BoundingBox lot, int r) {
            BoundingBox wide = lot.inflatedBy(r), field = land(this);
            return wide.intersects(field.minX(), field.minZ(), field.maxX(), field.maxZ()) || crosses(lamp, bend, wide) || crosses(bend, door(), wide);
        }
        private static boolean crosses(BlockPos a, BlockPos b, BoundingBox box) {
            int steps = Math.max(1, Math.max(Math.abs(b.getX() - a.getX()), Math.abs(b.getZ() - a.getZ())));
            for (int i = 0; i <= steps; i++) {
                int x = a.getX() + (b.getX() - a.getX()) * i / steps, z = a.getZ() + (b.getZ() - a.getZ()) * i / steps;
                if (box.intersects(x, z, x, z)) return true;
            }
            return false;
        }
        /** Whether the column {@code x, z} is on the level ground it stands on, two blocks round it. */
        boolean under(int x, int z) {
            BlockPos in = new BlockPos(x, 0, z).subtract(origin.atY(0)).rotate(TownPlan.back(turn));
            return in.getX() >= -2 && in.getX() <= WIDE + 1 && in.getZ() >= -2 && in.getZ() <= DEEP + 1;
        }
        /** How far the column {@code x, z} is from that level ground, in blocks. */
        int away(int x, int z) {
            BlockPos in = new BlockPos(x, 0, z).subtract(origin.atY(0)).rotate(TownPlan.back(turn));
            return (int) Math.hypot(Math.max(0, Math.max(-2 - in.getX(), in.getX() - WIDE - 1)), Math.max(0, Math.max(-2 - in.getZ(), in.getZ() - DEEP - 1)));
        }
        /** How far the column {@code x, z} is from the middle of the way. */
        double off(int x, int z) { return Math.min(off(lamp, bend, x, z), off(bend, door(), x, z)); }
        private static double off(BlockPos a, BlockPos b, int x, int z) {
            double wx = b.getX() - a.getX(), wz = b.getZ() - a.getZ(), dx = x - a.getX(), dz = z - a.getZ();
            double t = Math.clamp((dx * wx + dz * wz) / Math.max(1, wx * wx + wz * wz), 0, 1);
            return Math.hypot(dx - wx * t, dz - wz * t);
        }
        /** From its door toward {@code dome}, as far as the trees in the way of it are felled. */
        BlockPos toward(BlockPos dome) {
            BlockPos d = door();
            double far = Math.max(1, Math.hypot(dome.getX() - d.getX(), dome.getZ() - d.getZ())), t = Math.min(1, SEEN / far);
            return new BlockPos((int) Mth.lerp(t, d.getX(), dome.getX()), 0, (int) Mth.lerp(t, d.getZ(), dome.getZ()));
        }
        CompoundTag save() {
            CompoundTag t = new CompoundTag();
            t.putLong("at", origin.asLong());
            t.putInt("turn", turn.ordinal());
            t.putLong("lamp", lamp.asLong());
            t.putLong("bend", bend.asLong());
            return t;
        }
        static Spot load(CompoundTag t) { return new Spot(BlockPos.of(t.getLong("at")), Rotation.values()[Math.clamp(t.getInt("turn"), 0, 3)], BlockPos.of(t.getLong("lamp")), BlockPos.of(t.getLong("bend"))); }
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
        BlockPos lamp = edge.at(), bend = lamp.relative(edge.out(), STRAIGHT), top = dome.cell(LabGeometry.LAMP[0], LabGeometry.LAMP[1], LabGeometry.LAMP[2]);
        double straight = Math.atan2(edge.out().getStepZ(), edge.out().getStepX());
        for (int turn = 0; turn <= 7; turn++) for (int side = 1; side >= (turn == 0 ? 1 : -1); side -= 2)
            for (int far = LEAST + 12; far <= MOST - 10; far += 14) {
                double a = straight + Math.toRadians(turn * 12 * side);
                Spot s = fits(ground, sea, lamp, bend, top, lamp.getX() + (int) Math.round(Math.cos(a) * far), lamp.getZ() + (int) Math.round(Math.sin(a) * far));
                if (s != null) return s;
            }
        return null;
    }

    private static @Nullable Spot fits(TownStructure.Ground ground, int sea, BlockPos lamp, BlockPos bend, BlockPos top, int x, int z) {
        // The guess first: it is a hundred times cheaper than the real height.
        if (ground.guesses() && (!FirstTown.dry(ground, x, z, sea) || !crossed(ground, sea, lamp, bend, x, z, true))) return null;
        int y = ground.height(x, z);
        var biome = ground.biome(x, y, z);
        if (y <= sea + 1 || wooded(biome) || biome.is(BiomeTags.IS_RIVER) || biome.is(BiomeTags.IS_OCEAN)) return null;
        for (int dx = -10; dx <= 10; dx += 10) for (int dz = -10; dz <= 10; dz += 10) if (Math.abs(ground.height(x + dx, z + dz) - y) > 3) return null;
        if (!crossed(ground, sea, lamp, bend, x, z, false)) return null;
        // From its door the dome stands clear of the land between, and of the trees on it.
        double eye = y + 2.6, tall = top.getY() - eye, reach = Math.hypot(top.getX() - x, top.getZ() - z);
        for (double d = 16; d < reach - 24; d += 12) {
            double t = d / reach;
            int wx = Mth.floor(Mth.lerp(t, x, top.getX())), wz = Mth.floor(Mth.lerp(t, z, top.getZ())), h = ground.height(wx, wz);
            if (h + 1 > eye + tall * t || h + 9 > eye + tall * t && d > FRONT && wooded(ground.biome(wx, h, wz))) return null;
        }
        Direction facing = Direction.getNearest(lamp.getX() - x, 0, lamp.getZ() - z);
        Rotation turn = switch (facing) { case EAST -> Rotation.CLOCKWISE_90; case SOUTH -> Rotation.CLOCKWISE_180; case WEST -> Rotation.COUNTERCLOCKWISE_90; default -> Rotation.NONE; };
        BlockPos middle = new BlockPos(WIDE / 2, 0, DEEP / 2).rotate(turn);
        return new Spot(new BlockPos(x - middle.getX(), y - 1, z - middle.getZ()), turn, lamp, bend);
    }

    private static boolean wooded(net.minecraft.core.Holder<net.minecraft.world.level.biome.Biome> b) { return b.is(BiomeTags.IS_FOREST) || b.is(BiomeTags.IS_TAIGA) || b.is(BiomeTags.IS_JUNGLE); }

    /** Whether the land from the last lamp to {@code x, z} can be run across: dry, and no step in it steeper than one in two. */
    private static boolean crossed(TownStructure.Ground ground, int sea, BlockPos lamp, BlockPos bend, int x, int z, boolean rough) {
        double far = Math.hypot(x - bend.getX(), z - bend.getZ());
        int before = lamp.getY();
        for (double d = 8 - STRAIGHT; d <= far; d += 8) {
            // Straight on from the lamp first (below nothing), then for the barn.
            double t = d < 0 ? -d / STRAIGHT : d / far;
            BlockPos to = d < 0 ? lamp : new BlockPos(x, 0, z);
            int wx = Mth.floor(Mth.lerp(t, bend.getX(), to.getX())), wz = Mth.floor(Mth.lerp(t, bend.getZ(), to.getZ()));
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
        // The field, and the way to it: the half by the barn and the half by the town.
        BlockPos door = d.barn.door(), lamp = d.barn.lamp();
        double far = Math.hypot(door.getX() - lamp.getX(), door.getZ() - lamp.getZ()), near = Math.min(1, 56 / far);
        VillageTickets.hold(world, door.relative(d.barn.facing(), 16), KEY, 7);
        VillageTickets.hold(world, new BlockPos((int) Mth.lerp(near, lamp.getX(), door.getX()), lamp.getY(), (int) Mth.lerp(near, lamp.getZ(), door.getZ())), KEY + ":way", 5);
        for (long c : needs(d.barn)) if (!VillageTickets.there(world, ChunkPos.getX(c), ChunkPos.getZ(c))) return;
        raise(world, d.barn);
        d.barnUp = true;
        d.setDirty();
        VillageTickets.release(KEY);
        VillageTickets.release(KEY + ":way");
    }

    /** The chunks that must be there before it goes up: its own and its wheat's, and those the way to it goes through. */
    static java.util.Set<Long> needs(Spot s) {
        java.util.Set<Long> out = round(s);
        BoundingBox land = land(s);
        for (int x = land.minX() >> 4; x <= land.maxX() >> 4; x++) for (int z = land.minZ() >> 4; z <= land.maxZ() >> 4; z++) out.add(ChunkPos.asLong(x, z));
        return out;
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
            if (s.under(x, z)) continue;
            int ground = clear(world, x, z);
            if (!world.getBlockState(at.set(x, ground, z)).isSolidRender(world, at) || !world.getFluidState(at.above()).isEmpty()) continue;
            // It lies round the barn like a dish, no steeper than one in three, whatever the land did there: cut down or banked up to that.
            int slope = Math.max(0, s.away(x, z) - 4) / 3, level = Math.clamp(ground, s.origin().getY() - slope, s.origin().getY() + slope);
            if (Math.abs(level - ground) > DEEPEST) continue;
            for (int y = ground + 1; y > level; y--) set(world, at.set(x, y, z), Blocks.AIR.defaultBlockState());
            // Wheat grows on earth, in a desert too: he carted it.
            for (int y = Math.min(ground, level) - 1; y <= level; y++) if (!world.getBlockState(at.set(x, y, z)).is(BlockTags.DIRT)) set(world, at, Blocks.DIRT.defaultBlockState());
            at.set(x, level, z);
            // A trodden path from the door through it.
            if (Math.abs(a) <= 1 && f > 0) { set(world, at, (Math.floorMod(x * 31 + z * 17, 5) < 2 ? Blocks.COARSE_DIRT : Blocks.DIRT_PATH).defaultBlockState()); continue; }
            set(world, at, Blocks.FARMLAND.defaultBlockState().setValue(FarmBlock.MOISTURE, FarmBlock.MAX_MOISTURE));
            set(world, at.above(), Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, Math.floorMod(x * 7 + z * 13 + (x * z >> 3), 9) == 0 ? 6 : 7));
        }
        way(world, s);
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

    /**
     * The way from the last lamp to the door, which everyone runs down together: no tree over it, nothing steeper than a
     * block in it, and half a step of stone wherever it climbs one, so nobody has to jump.
     */
    private static void way(ServerLevel world, Spot s) {
        TownPlan plan = FirstTown.plan(world);
        int level = s.origin().getY();
        java.util.Map<Long, Integer> path = new java.util.HashMap<>();
        java.util.Set<Long> laid = new java.util.HashSet<>();
        for (long chunk : round(s)) for (int x = ChunkPos.getX(chunk) << 4, x1 = x + 16; x < x1; x++)
            for (int z = ChunkPos.getZ(chunk) << 4, z1 = z + 16; z < z1; z++) {
                double off = s.off(x, z);
                if (off > WAY + .5 || !world.hasChunk(x >> 4, z >> 4)) continue;
                // The barn's own ground is laid level after this; the road and whatever of the town it passes stay as they are.
                if (s.under(x, z)) { path.put(ChunkPos.asLong(x, z), level); laid.add(ChunkPos.asLong(x, z)); continue; }
                if (plan != null && FirstTown.in(plan, new BlockPos(x, 0, z), 0)) continue;
                int y = clear(world, x, z);
                if (world.getBlockState(new BlockPos(x, y, z)).getBlock() instanceof CropBlock) y--;   // through the wheat, which stays
                // Trodden down to it where the field stands higher than its door.
                int most = level + Math.max(0, (int) Math.sqrt(s.door().atY(0).distSqr(new BlockPos(x, 0, z))) - 5) / 3;
                if (off <= TREAD && y > most && y < most + 6) {
                    for (int up = y + 2; up > most; up--) set(world, new BlockPos(x, up, z), Blocks.AIR.defaultBlockState());
                    set(world, new BlockPos(x, y = most, z), Blocks.GRASS_BLOCK.defaultBlockState());
                }
                if (off <= TREAD && world.getFluidState(new BlockPos(x, y, z)).isEmpty()) path.put(ChunkPos.asLong(x, z), y);
            }
        // Nor does a tree stand between the door and the dome. What is left of one cut at the edge falls by itself, once it is looked at.
        Observatory.Dome dome = plan == null ? null : Observatory.in(plan);
        BlockPos end = dome == null ? s.door() : s.toward(dome.cell(LabGeometry.LAMP[0], LabGeometry.LAMP[1], LabGeometry.LAMP[2]));
        java.util.Set<Long> over = round(s);
        along(over, s.door(), end);
        for (long chunk : over) for (int x = ChunkPos.getX(chunk) << 4, x1 = x + 16; x < x1; x++)
            for (int z = ChunkPos.getZ(chunk) << 4, z1 = z + 16; z < z1; z++) {
                double off = Math.min(s.off(x, z), Spot.off(s.door(), end, x, z));
                if (off >= WAY + 7 || !world.hasChunk(x >> 4, z >> 4) || plan != null && FirstTown.in(plan, new BlockPos(x, 0, z), 0)) continue;
                TownGround.trees(world, x, z, TownGround.surface(world, x, z), off <= WAY + .5 ? 0 : TownGround.TREES + 1, tree -> set(world, tree, Blocks.AIR.defaultBlockState()));
            }
        // A lone block standing up out of it is taken off, and a lone hole filled.
        java.util.Set<Long> cut = new java.util.HashSet<>();
        for (int pass = 0; pass < 3; pass++) for (long c : List.copyOf(path.keySet())) {
            if (laid.contains(c)) continue;
            int y = path.get(c), most = highest(path, c), least = lowest(path, c);
            if (most > world.getMinBuildHeight() && y > most) { path.put(c, most); cut.add(c); }
            else if (least < world.getMaxBuildHeight() && y < least) path.put(c, least);
        }
        for (long c : cut) {
            int x = ChunkPos.getX(c), z = ChunkPos.getZ(c);
            for (int up = path.get(c) + 4; up > path.get(c); up--) set(world, new BlockPos(x, up, z), Blocks.AIR.defaultBlockState());
            BlockPos top = new BlockPos(x, path.get(c), z);
            if (world.getBlockState(top).is(Blocks.DIRT)) set(world, top, Blocks.GRASS_BLOCK.defaultBlockState());
        }
        // Banked up where it drops more than a block over two columns: a half step on every one of them running is a jump each.
        for (boolean more = true; more; ) {
            more = false;
            for (long c : List.copyOf(path.keySet())) {
                int up = highestNear(path, c) - 1;
                if (path.get(c) >= up || laid.contains(c)) continue;
                path.put(c, up);
                more = true;
            }
        }
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        path.forEach((c, y) -> {
            if (laid.contains(c)) return;
            int x = ChunkPos.getX(c), z = ChunkPos.getZ(c);
            for (int fill = y; !world.getBlockState(at.set(x, fill, z)).isSolidRender(world, at) && !world.getBlockState(at).is(Blocks.FARMLAND) && !world.getBlockState(at).is(Blocks.DIRT_PATH) && fill > y - 12; fill--)
                set(world, at, (fill == y ? Blocks.GRASS_BLOCK : Blocks.DIRT).defaultBlockState());
            if (highest(path, c) > y) {
                if (world.getBlockState(at.set(x, y, z)).is(Blocks.FARMLAND)) set(world, at, Blocks.DIRT.defaultBlockState());
                set(world, at.set(x, y + 1, z), (Math.floorMod(x * 5 + z * 3, 4) == 0 ? Blocks.ANDESITE_SLAB : Blocks.COBBLESTONE_SLAB).defaultBlockState());
            }
        });
    }
    /** The chunks that way goes through. */
    static java.util.Set<Long> round(Spot s) {
        java.util.Set<Long> out = new java.util.HashSet<>();
        along(out, s.lamp(), s.bend());
        along(out, s.bend(), s.door());
        return out;
    }
    private static void along(java.util.Set<Long> out, BlockPos a, BlockPos b) {
        double far = Math.max(1, Math.sqrt(a.atY(0).distSqr(b.atY(0))));
        for (double d = 0; d <= far; d += 4) for (int dx = -WAY - 1; dx <= WAY + 1; dx += WAY + 1) for (int dz = -WAY - 1; dz <= WAY + 1; dz += WAY + 1)
            out.add(ChunkPos.asLong(Mth.floor(Mth.lerp(d / far, a.getX(), b.getX())) + dx >> 4, Mth.floor(Mth.lerp(d / far, a.getZ(), b.getZ())) + dz >> 4));
    }
    /** How far either side of its middle that way is trodden, in blocks. */
    private static final double TREAD = 2.5;

    /** The highest ground beside the column {@code c} of {@code path}, or far below any where nothing is. */
    private static int highest(java.util.Map<Long, Integer> path, long c) {
        int x = ChunkPos.getX(c), z = ChunkPos.getZ(c), top = Integer.MIN_VALUE + 1;
        for (Direction d : Direction.Plane.HORIZONTAL) top = Math.max(top, path.getOrDefault(ChunkPos.asLong(x + d.getStepX(), z + d.getStepZ()), Integer.MIN_VALUE + 1));
        return top;
    }

    /** The highest ground within two steps of the column {@code c} of {@code path}. */
    private static int highestNear(java.util.Map<Long, Integer> path, long c) {
        int x = ChunkPos.getX(c), z = ChunkPos.getZ(c), top = highest(path, c);
        for (Direction d : Direction.Plane.HORIZONTAL) top = Math.max(top, highest(path, ChunkPos.asLong(x + d.getStepX(), z + d.getStepZ())));
        return top;
    }

    private static int lowest(java.util.Map<Long, Integer> path, long c) {
        int x = ChunkPos.getX(c), z = ChunkPos.getZ(c), low = Integer.MAX_VALUE;
        for (Direction d : Direction.Plane.HORIZONTAL) low = Math.min(low, path.getOrDefault(ChunkPos.asLong(x + d.getStepX(), z + d.getStepZ()), Integer.MAX_VALUE));
        return low;
    }

    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static void set(ServerLevel world, BlockPos at, BlockState state) { world.setBlock(at, state, QUIET); }

    /** What stands about on wild ground and would trip somebody running. */
    private static final java.util.Set<Block> LYING = java.util.Set.of(Blocks.BEE_NEST, Blocks.PUMPKIN, Blocks.MELON, Blocks.CACTUS, Blocks.SUGAR_CANE, Blocks.BAMBOO, Blocks.MOSSY_COBBLESTONE,
            Blocks.SWEET_BERRY_BUSH, Blocks.BROWN_MUSHROOM_BLOCK, Blocks.RED_MUSHROOM_BLOCK, Blocks.MUSHROOM_STEM);

    /** Takes whatever grows in a column off it, trees and all, and returns the height of the ground block there. */
    private static int clear(ServerLevel world, int x, int z) {
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos(x, world.getHeight(Heightmap.Types.WORLD_SURFACE, x, z), z);
        while (at.getY() > world.getMinBuildHeight()) {
            BlockState s = world.getBlockState(at);
            boolean grown = s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES) || s.getFluidState().isEmpty() && s.canBeReplaced() || s.is(BlockTags.FLOWERS) || LYING.contains(s.getBlock());
            if (!grown) break;
            if (!s.isAir()) set(world, at, Blocks.AIR.defaultBlockState());
            at.move(Direction.DOWN);
        }
        return at.getY();
    }
}
