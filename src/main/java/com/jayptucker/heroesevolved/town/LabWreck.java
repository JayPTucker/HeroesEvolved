package com.jayptucker.heroesevolved.town;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.dungeon.Sealed;
import com.jayptucker.heroesevolved.reborn.Aftermath;
import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.village.VillageTickets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.decoration.HangingEntity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.decoration.Painting;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/**
 * Guynorman's lab after he has been left alone in it (docs/volume-two-chapter-two.md, "Three quiet nights" and "Downstairs"): the
 * ground floor broken up, and the rooms under it as something too big for them left them. Each {@link Part} is a drawing of only
 * what is different, laid over the lab and taken off again, so the console can go back past it.
 * <p>
 * A cell is changed only where the lab still is as it was drawn there: whatever somebody has put in his house since stays.
 */
public final class LabWreck {
    public enum Part {
        /** The map room and the kitchen. Never the stretch of wall that {@link LabWall} looks after. */
        GROUND("town/landmarks/lab_wrecked", "town/" + TownPlan.LAB.id(), 0),
        /** Under the hatch. */
        BELOW("town/below/lab_wrecked", Downstairs.DRAWING, Downstairs.DEEP);

        final String drawing, whole;
        final int deep;
        Part(String drawing, String whole, int deep) { this.drawing = drawing; this.whole = whole; this.deep = deep; }
    }

    private static final int QUIET = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final String FRAME = "frame:", PICTURE = "painting:";

    private LabWreck() {}

    /** Wrecks {@code part} of the first town's lab, or puts it back; false in a world without one, or while it isn't all loaded. */
    public static boolean set(ServerLevel world, Part part, boolean wrecked) {
        Observatory.Dome dome = Observatory.in(FirstTown.plan(world));
        if (dome == null || !loaded(world, dome)) return false;
        Sealed.working(() -> lay(world, dome, part, wrecked));
        return true;
    }
    /** (What hangs on its walls comes in after its blocks do.) */
    private static boolean loaded(ServerLevel world, Observatory.Dome dome) {
        BlockPos a = dome.cell(0, 0, 0), b = dome.cell(20, 0, 32);
        if (!VillageTickets.there(world, a, b)) return false;
        for (int x = Math.min(a.getX(), b.getX()) >> 4; x <= Math.max(a.getX(), b.getX()) >> 4; x++)
            for (int z = Math.min(a.getZ(), b.getZ()) >> 4; z <= Math.max(a.getZ(), b.getZ()) >> 4; z++) if (!world.areEntitiesLoaded(ChunkPos.asLong(x, z))) return false;
        return true;
    }

    private static void lay(ServerLevel world, Observatory.Dome dome, Part part, boolean wrecked) {
        Map<BlockPos, Blueprint.Cell> whole = new HashMap<>();
        for (Blueprint.Cell c : Blueprint.load(part.whole).cells()) whole.put(c.offset(), c);
        Blueprint wreck = Blueprint.load(part.drawing);
        BlockPos origin = dome.origin().below(part.deep);
        for (Blueprint.Cell c : wreck.cells()) {
            BlockPos at = origin.offset(c.offset().rotate(dome.turn()));
            Blueprint.Cell was = whole.get(c.offset());
            // (Outside its walls the lab's drawing says nothing: that is the ground it is dug in.)
            BlockState before = was != null ? was.state() : part == Part.BELOW ? earth(at.getY()) : Blocks.AIR.defaultBlockState();
            BlockState to = wrecked ? c.state() : before, from = wrecked ? before : c.state(), now = world.getBlockState(at);
            if (was == null && wrecked || holds(now, from)) world.setBlock(at, to.rotate(dome.turn()), QUIET);
            if (was != null && was.marker() != null && was.marker().startsWith(FRAME)) frame(world, at, wrecked ? ItemStack.EMPTY : item(was.marker()));
            // His own pictures are gone from the walls, and what he has drawn since is on one of them.
            String mine = wrecked ? was == null ? null : was.marker() : c.marker();
            if (mine != null && mine.startsWith(PICTURE)) for (Painting p : hung(world, Painting.class, at)) p.discard();
        }
        (wrecked ? wreck : Blueprint.load(part.whole)).addMissing(world, origin, dome.turn(), marker -> marker.startsWith(PICTURE));
    }
    /** Whether what was {@code drawn} there still is, whichever way it has settled since, or with its lamp out. */
    private static boolean holds(BlockState now, BlockState drawn) {
        return now.is(drawn.getBlock()) || !drawn.isAir() && now.is(Aftermath.out(drawn).getBlock()) || drawn.getBlock() instanceof LanternBlock && now.isAir();
    }
    private static BlockState earth(int y) { return (y < 0 ? Blocks.DEEPSLATE : Blocks.STONE).defaultBlockState(); }

    private static <T extends HangingEntity> java.util.List<T> hung(ServerLevel world, Class<T> kind, BlockPos at) {
        return world.getEntitiesOfClass(kind, new AABB(at).inflate(3), e -> e.getPos().equals(at));
    }
    private static void frame(ServerLevel world, BlockPos at, ItemStack what) {
        for (ItemFrame f : hung(world, ItemFrame.class, at)) if (f.getItem().isEmpty() != what.isEmpty()) f.setItem(what, false);
    }
    /** What a {@code @frame:<item>:<facing>} holds. */
    private static ItemStack item(String marker) {
        ResourceLocation id = ResourceLocation.tryParse(marker.substring(FRAME.length(), marker.lastIndexOf(':')));
        return id == null ? ItemStack.EMPTY : new ItemStack(BuiltInRegistries.ITEM.get(id));
    }

    /** A place marked {@code marker} in what {@code part}'s drawing changes, in the world, or null. */
    public static @Nullable BlockPos marked(ServerLevel world, Part part, String marker) {
        Observatory.Dome dome = Observatory.in(FirstTown.plan(world));
        if (dome == null) return null;
        return Blueprint.load(part.drawing).markerOffsets(marker).stream().findFirst().map(at -> dome.origin().below(part.deep).offset(at.rotate(dome.turn()))).orElse(null);
    }

    /** How many of {@code part}'s cells are as the wreck has them, and how many it has (tests, the console). */
    static int[] count(ServerLevel world, Part part) {
        Observatory.Dome dome = Observatory.in(FirstTown.plan(world));
        int[] out = new int[2];
        if (dome != null) for (Blueprint.Cell c : Blueprint.load(part.drawing).cells()) {
            out[1]++;
            if (world.getBlockState(dome.origin().below(part.deep).offset(c.offset().rotate(dome.turn()))).is(c.state().getBlock())) out[0]++;
        }
        return out;
    }
}
