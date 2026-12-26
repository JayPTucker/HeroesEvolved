package com.jayptucker.heroesevolved.newworld;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.town.TownStructure;
import net.minecraft.Util;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ChunkLevel;
import net.minecraft.server.level.ChunkResult;
import net.minecraft.server.level.FullChunkStatus;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureStart;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/**
 * Which towns, relay stations and Noondays really stand, or will, round some ground: whatever is to be put on it asks this first
 * (a great build, {@code builds/BuildGround}; a dungeon, {@code dungeon/Dungeons}). {@link LandingSpots#places} only says where one
 * <i>may</i>, which is cheap and enough for a person, but leaves hardly any ground for something as long as a ship.
 *
 * <p>Asking a chunk what begins there settles it for good. Nobody waits for the answers: with the world being made all round, they
 * took a second. {@link #let} it go once it has been read.</p>
 */
public final class Starts {
    /** How far a town, or a relay station or Noonday, reaches from the middle of the chunk it is begun in, at most. */
    public static final int TOWN = 132, OUTPOST = 72;
    private static final TicketType<ChunkPos> ASKED = TicketType.create(HeroesEvolved.MOD_ID + ":structure_starts", Comparator.comparingLong(ChunkPos::toLong));
    private static final int LEVEL = ChunkLevel.byStatus(FullChunkStatus.FULL) - ChunkLevel.byStatus(ChunkStatus.STRUCTURE_STARTS);

    private final ServerLevel level;
    private final List<ChunkPos> places;
    private final List<CompletableFuture<ChunkResult<ChunkAccess>>> asked = new ArrayList<>();
    private boolean let;

    /** Asks for whatever reaches within {@code round} of {@code ground} (its heights don't matter). */
    public Starts(ServerLevel level, BoundingBox ground, int round) {
        this.level = level;
        places = places(level, ground, round);
        for (ChunkPos c : places) { level.getChunkSource().addRegionTicket(ASKED, c, LEVEL, c); asked.add(ask(c)); }
    }

    /** Where a town or one of the Bureau's places would be begun that could reach within {@code round} of {@code ground}. Any thread may ask. */
    public static List<ChunkPos> places(ServerLevel level, BoundingBox ground, int round) {
        List<ChunkPos> out = new ArrayList<>();
        var state = level.getChunkSource().getGeneratorState();
        for (Holder<StructureSet> set : sets(level)) {
            int reach = round + (set.value().structures().stream().anyMatch(e -> e.structure().value() instanceof TownStructure) ? TOWN : OUTPOST);
            for (int cx = ground.minX() - reach >> 4; cx <= ground.maxX() + reach >> 4; cx++) for (int cz = ground.minZ() - reach >> 4; cz <= ground.maxZ() + reach >> 4; cz++)
                if (off(ground, cx * 16 + 8, cz * 16 + 8) < reach && set.value().placement().isStructureChunk(state, cx, cz)) out.add(new ChunkPos(cx, cz));
        }
        return out;
    }

    /** Whether {@code structure} is a town, a relay station or Noonday. */
    public static boolean ours(ServerLevel level, Structure structure) {
        for (Holder<StructureSet> set : sets(level)) if (set.value().structures().stream().anyMatch(e -> e.structure().value() == structure)) return true;
        return false;
    }
    private static Iterable<Holder<StructureSet>> sets(ServerLevel level) { return level.registryAccess().registryOrThrow(Registries.STRUCTURE_SET).getTagOrEmpty(NewWorld.ONLY_HERE); }

    private static double off(BoundingBox b, int x, int z) { return Math.hypot(x - Mth.clamp(x, b.minX(), b.maxX()), z - Mth.clamp(z, b.minZ(), b.maxZ())); }

    /** (Asked on this thread, it would wait.) */
    private CompletableFuture<ChunkResult<ChunkAccess>> ask(ChunkPos c) {
        return CompletableFuture.supplyAsync(() -> level.getChunkSource().getChunkFuture(c.x, c.z, ChunkStatus.STRUCTURE_STARTS, true), Util.backgroundExecutor()).thenCompose(f -> f);
    }

    /** Whether every one of them has answered. */
    public boolean done() {
        boolean all = true;
        for (int i = 0; i < asked.size(); i++) {
            if (!asked.get(i).isDone()) all = false;
            else if (asked.get(i).isCompletedExceptionally() || !asked.get(i).join().isSuccess()) { asked.set(i, ask(places.get(i))); all = false; }
        }
        return all;
    }

    /** The ground each of those that stand there takes up, once they have all answered ({@link #done}). */
    public List<BoundingBox> boxes() {
        List<BoundingBox> out = new ArrayList<>();
        for (var one : asked) out.addAll(boxes(level, one.join().orElseThrow(IllegalStateException::new)));
        return out;
    }
    private static List<BoundingBox> boxes(ServerLevel level, ChunkAccess chunk) {
        List<BoundingBox> out = new ArrayList<>();
        for (StructureStart start : chunk.getAllStarts().values()) if (start.isValid() && ours(level, start.getStructure())) out.add(start.getBoundingBox());
        return out;
    }

    /** The same at once, for a caller who can't come back for it: the server waits, so never while land is being made all round. */
    public static List<BoundingBox> now(ServerLevel level, BoundingBox ground, int round) {
        List<BoundingBox> out = new ArrayList<>();
        for (ChunkPos c : places(level, ground, round)) out.addAll(boxes(level, level.getChunk(c.x, c.z, ChunkStatus.STRUCTURE_STARTS)));
        return out;
    }

    /** Lets its chunks go: what they answered is kept with the world. */
    public void let() {
        if (let) return;
        let = true;
        for (ChunkPos c : places) level.getChunkSource().removeRegionTicket(ASKED, c, LEVEL, c);
    }
}
