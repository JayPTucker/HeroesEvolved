package com.jayptucker.heroesevolved.story.bunker;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.time.intro.city.CityGrid;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.GrindstoneBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.List;

/**
 * Sublevel 4, the stasis bunker under Primatech Paper in Odessa, as it was on Volume One's Last Day: the hall Peter's breach
 * came out in. Only the way back (time/wayback) still goes there, to stand everyone's past self in it; the day itself and
 * the bunker a hundred and three years later are written down in {@code docs/volume-one} and were taken out with it.
 * Its rooms are the {@code stasis_*_past} blueprints ({@code tools/generate-bunker.py}).
 */
public final class PastBunker extends SavedData {
    private record Room(String blueprint, BlockPos at) {
        Room(String blueprint, int x, int y, int z) { this(blueprint, new BlockPos(x, y, z)); }
    }

    /** The rooms, and where each one's anchor lands from the bunker's floor in front of its vault, +Z away from the stair. */
    private static final List<Room> ROOMS = List.of(
            new Room("stasis_airlock_past", -6, 0, 1), new Room("stasis_generator_past", 21, 0, 9), new Room("stasis_lab_past", 11, 0, 24),
            new Room("stasis_records_past", 11, 0, 7), new Room("stasis_east_past", 12, 0, 19), new Room("stasis_infirmary_past", -35, 0, 11),
            new Room("stasis_containment_past", -22, 0, 23), new Room("stasis_west_past", -23, 0, 19), new Room("stasis_hall_past", -10, 0, 32),
            new Room("stasis_commons_past", -11, 0, 10), new Room("stasis_maintenance_past", -2, -8, 1));
    /** Fourteen pods in the hall, Claire Bennet's the last on the east wall, and a private one in the lab. */
    private static final int PODS = 15, LAB = 14, CLAIRE = 13;
    /** Bumped when the bunker must be rebuilt from the rock up. */
    private static final int LAYOUT = 2;

    private static BoundingBox rooms;
    private int layout;

    private PastBunker() {}

    /** The bunker's floor: under Primatech's lobby, eighteen below the street, where the stairwell meets the vault. */
    public static BlockPos origin() { return new BlockPos(CityGrid.SHAFT_X, CityGrid.STREET_Y - 18, CityGrid.SHAFT_Z); }

    /** The space it takes up in Odessa, solid rock around it included. */
    public static BoundingBox bounds() {
        BlockPos origin = origin();
        BoundingBox box = rooms().moved(origin.getX(), origin.getY(), origin.getZ());
        box.encapsulate(origin.offset(0, 10, 0));
        return box.inflatedBy(2);
    }

    private static BoundingBox rooms() {
        if (rooms == null) {
            BoundingBox box = new BoundingBox(BlockPos.ZERO);
            for (Room room : ROOMS) {
                Blueprint blueprint = Blueprint.load(room.blueprint());
                box.encapsulate(room.at().offset(blueprint.offset(0, 0, 0, Rotation.NONE)));
                box.encapsulate(room.at().offset(blueprint.offset(blueprint.width() - 1, blueprint.height() - 1, blueprint.depth() - 1, Rotation.NONE)));
            }
            rooms = box;
        }
        return rooms;
    }

    /** Stands the bunker under the city as it was that evening: built from the rock up the first time, put back after that. */
    public static void restore(ServerLevel city) {
        PastBunker data = city.getDataStorage().computeIfAbsent(new Factory<>(PastBunker::new, (tag, registries) -> {
            PastBunker saved = new PastBunker();
            saved.layout = tag.getInt("layout");
            return saved;
        }), "heroesevolved_last_day");
        if (data.layout != LAYOUT) {
            rock(city);
            data.layout = LAYOUT;
            data.setDirty();
            HeroesEvolved.LOGGER.info("Built the safe house under Primatech at {}", origin());
        }
        BlockPos origin = origin();
        for (Room room : ROOMS) Blueprint.load(room.blueprint()).place(city, origin.offset(room.at()), Rotation.NONE);
        Blueprint.load("lastday_stairwell").place(city, origin, Rotation.NONE);
        // The airlock's north door, three wide and three high to meet the vault.
        for (int dx = -1; dx <= 1; dx++)
            for (int dy = 1; dy <= 3; dy++) city.setBlock(origin.offset(dx, dy, 1), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        vault(city, origin);
        for (int i = 0; i < PODS; i++) {
            BlockPos base = origin.offset(pod(i));
            if (!city.getBlockState(base).is(ModBlocks.CRYOCHAMBER.get())) place(city, base, i);
            else CryoChamberBlock.setOpen(city, base, true);
            sign(city, origin, i);
        }
    }

    /**
     * Fills its volume with rock, so its rooms stand in solid ground. Not above the rooms' own ceilings: that is where the
     * city's cellars and subway steps begin.
     */
    private static void rock(ServerLevel city) {
        BoundingBox box = bounds();
        int top = origin().getY() + rooms().maxY();
        BlockState rock = Blocks.DEEPSLATE.defaultBlockState();
        for (BlockPos pos : BlockPos.betweenClosed(box.minX(), box.minY(), box.minZ(), box.maxX(), top, box.maxZ()))
            city.setBlock(pos, rock, Block.UPDATE_CLIENTS);
    }

    /** The vault at the foot of the stair, shut: its steel plug across the way, its wheel on the outside. */
    private static void vault(ServerLevel city, BlockPos origin) {
        BlockState steel = Blocks.IRON_BLOCK.defaultBlockState(), air = Blocks.AIR.defaultBlockState();
        // Wheels first, so neither is left hanging on air while the plug moves.
        city.setBlock(origin.offset(0, 2, -1), air, Block.UPDATE_ALL);
        city.setBlock(origin.offset(1, 2, -2), air, Block.UPDATE_ALL);
        for (int d = -1; d <= 1; d++)
            for (int dy = 1; dy <= 3; dy++) {
                city.setBlock(origin.offset(d, dy, 0), steel, Block.UPDATE_ALL);
                city.setBlock(origin.offset(2, dy, -2 + d), air, Block.UPDATE_ALL);
            }
        city.setBlock(origin.offset(0, 2, -1), Blocks.GRINDSTONE.defaultBlockState().setValue(GrindstoneBlock.FACE, AttachFace.WALL)
                .setValue(GrindstoneBlock.FACING, Direction.NORTH), Block.UPDATE_ALL);
    }

    /** Pod {@code i}'s base block: seven down the west wall (north first), seven down the east, then the lab's. */
    private static BlockPos pod(int i) {
        return i == LAB ? new BlockPos(22, 2, 41) : new BlockPos(i < 7 ? -8 : 8, 1, 38 + 4 * (i % 7));
    }

    private static void place(ServerLevel city, BlockPos base, int i) {
        BlockState pod = ModBlocks.CRYOCHAMBER.get().defaultBlockState().setValue(CryoChamberBlock.OPEN, true)
                .setValue(CryoChamberBlock.FACING, i == LAB ? Direction.NORTH : i < 7 ? Direction.EAST : Direction.WEST);
        city.setBlock(base, pod, Block.UPDATE_CLIENTS);
        city.setBlock(base.above(), pod.setValue(CryoChamberBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS);
    }

    /** The nameplate over pod {@code i}, where the blueprint hangs one. */
    private static void sign(ServerLevel city, BlockPos origin, int i) {
        Room room = ROOMS.stream().filter(r -> r.blueprint().equals(i == LAB ? "stasis_lab_past" : "stasis_hall_past")).findFirst().orElseThrow();
        List<BlockPos> cells = Blueprint.load(room.blueprint()).markerOffsets(String.format("sign:pod%02d", i + 1));
        if (cells.isEmpty()) return;
        BlockPos pos = origin.offset(room.at()).offset(cells.getFirst());
        if (!(city.getBlockEntity(pos) instanceof SignBlockEntity sign)) return;
        SignText text = new SignText().setColor(DyeColor.LIGHT_BLUE).setHasGlowingText(true)
                .setMessage(0, Component.literal(String.format("SUBJECT %02d", i + 1)))
                .setMessage(1, Component.literal(i == CLAIRE ? "C. BENNET" : ""))
                .setMessage(2, Component.literal("STANDBY"));
        sign.setText(text, true);
        sign.setWaxed(true);
        sign.setChanged();
        city.sendBlockUpdated(pos, city.getBlockState(pos), city.getBlockState(pos), Block.UPDATE_CLIENTS);
    }

    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putInt("layout", layout);
        return tag;
    }
}
