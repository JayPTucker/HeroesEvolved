package com.jayptucker.heroesevolved.client.newworld;

import com.jayptucker.heroesevolved.newworld.ThroneGeometry;
import com.jayptucker.heroesevolved.structure.Blueprint;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The Halcyon Drift's throne room, cell for cell from the ship's own drawing, on this player's screen alone: put up in the empty
 * air high over the crater they lie in while the screen is black, and taken down again behind the next black
 * ({@link ThroneFilm}). The ship herself lies hundreds of blocks off and isn't built until somebody comes near her
 * ({@code dungeon/Dungeons}), so nobody's game has her to look at yet. These are real blocks to this client: the game lights
 * and draws them as any others, shader packs too. The server never hears of them, so nobody else sees them, two people down at
 * once each have their own, and leaving takes it away.
 */
final class ThroneSet {
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final BlockState DARK = Blocks.BLACK_CONCRETE.defaultBlockState(), AIR = Blocks.AIR.defaultBlockState();
    /** What is put up, by the ship's cell: the doors open, some light of the film's own, and a dark shell where the drawing is cut. Worked out once, ahead of time and off the game's own thread ({@link LandfallClient}). */
    private static @Nullable Map<BlockPos, BlockState> drawing;

    final ClientLevel level;
    final BlockPos corner;
    /** What goes where, a chunk at a time, and what was there. */
    private final Map<ChunkPos, Map<BlockPos, BlockState>> chunks = new LinkedHashMap<>();
    private final Map<BlockPos, BlockState> before = new HashMap<>();

    ThroneSet(ClientLevel level, Vec3 struck) {
        this.level = level;
        corner = ThroneGeometry.corner(struck, level.getMaxBuildHeight());
        drawing().forEach((cell, state) -> {
            BlockPos at = corner.offset(cell);
            chunks.computeIfAbsent(new ChunkPos(at), c -> new LinkedHashMap<>()).put(at, state);
        });
    }

    /** A place in the ship's cells, here. */
    Vec3 at(Vec3 cell) { return Vec3.atLowerCornerOf(corner).add(cell); }
    /** All of it. */
    AABB box() { BoundingBox b = ThroneGeometry.SHOWN; return new AABB(at(new Vec3(b.minX() - 1, b.minY() - 1, b.minZ())), at(new Vec3(b.maxX() + 1, b.maxY() + 1, b.maxZ() + 1))); }

    /**
     * Puts up whatever isn't up: called every tick, because the land comes a chunk at a time after the title (its view was off at
     * the town), and a chunk the server sends again comes without this. Returns whether all of it stands.
     */
    boolean stand() {
        boolean all = true;
        for (var chunk : chunks.entrySet()) {
            ChunkPos at = chunk.getKey();
            if (!level.getChunkSource().hasChunk(at.x, at.z)) { all = false; continue; }
            var first = chunk.getValue().entrySet().stream().filter(e -> !e.getValue().isAir()).findFirst().orElse(null);
            if (first != null && level.getBlockState(first.getKey()) == first.getValue()) continue;
            chunk.getValue().forEach((pos, state) -> {
                BlockState was = level.getBlockState(pos);
                if (was == state) return;
                before.put(pos, was);
                level.setBlock(pos, state, FLAGS);
            });
        }
        return all;
    }

    /** Takes it down: every cell that is still ours is what it was. */
    void strike() {
        before.forEach((pos, was) -> { if (level.hasChunkAt(pos) && level.getBlockState(pos) == level(pos)) level.setBlock(pos, was, FLAGS); });
        before.clear();
    }
    private @Nullable BlockState level(BlockPos pos) {
        var chunk = chunks.get(new ChunkPos(pos));
        return chunk == null ? null : chunk.get(pos);
    }

    static synchronized Map<BlockPos, BlockState> drawing() {
        if (drawing != null) return drawing;
        Blueprint ship = Blueprint.load("the_freighter");
        BoundingBox b = ThroneGeometry.SHOWN;
        Map<BlockPos, BlockState> cells = new HashMap<>(), out = new LinkedHashMap<>();
        // One cell more at the end that is cut and underneath, for the dark beyond what is shown.
        for (int x = b.minX() - 1; x <= b.maxX(); x++) for (int y = b.minY() - 1; y <= b.maxY(); y++) for (int z = b.minZ(); z <= b.maxZ(); z++) {
            BlockState state = ship.state(x, y, z);
            if (x < b.minX() || y < b.minY() || state == null) state = DARK;
            if (ThroneGeometry.DOORS.isInside(x, y, z) || ThroneGeometry.BAR.isInside(x, y, z)) state = AIR;
            cells.put(new BlockPos(x, y, z), state);
        }
        for (int[] l : ThroneGeometry.LIGHTS) cells.put(new BlockPos(l[0], l[1], l[2]), Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, l[3]));
        cells.forEach((cell, state) -> {
            // Nothing can be seen of a block with a whole block on every side of it.
            boolean buried = state.canOcclude();
            for (Direction d : Direction.values()) { BlockState by = cells.get(cell.relative(d)); buried &= by == null || by.canOcclude(); }
            if (!buried) out.put(cell, state);
        });
        return drawing = out;
    }
}
