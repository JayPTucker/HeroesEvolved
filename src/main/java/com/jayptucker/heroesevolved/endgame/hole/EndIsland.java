package com.jayptucker.heroesevolved.endgame.hole;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.village.VillageTickets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.feature.EndPodiumFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.SpikeFeature;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.feature.configurations.SpikeConfiguration;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;

/**
 * The End's main island made whole again, for the console only: whoever goes back to a part of the story from before the black
 * hole ate it ({@link HoleEater}) needs it under their feet. The world's own generator works the ground out anew, off the
 * server's thread, so it is the island it was, and it is laid only where nothing is now; then the pillars with their crystals
 * and the way out are put up as the game puts them. What players built there went into the hole, and stays gone.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class EndIsland {
    /** Chunks being worked out at a time, and the most laid in a tick. */
    private static final int AHEAD = 96, A_TICK = 32;
    private static final int REACH = (int) Math.ceil(HoleGeometry.EAT_RADIUS / 16) + 1;
    /** Its ground is held loaded meanwhile: what hangs over it can only be found, and cleared, while it is. */
    private static final String TICKET = "heroesevolved:end_island";
    /** How long the pillars wait for what is saved there to be read, at most, in ticks. */
    private static final int WAIT = 200;

    private static final class Work {
        final ServerLevel end;
        final Deque<ChunkPos> left;
        final Map<ChunkPos, CompletableFuture<ChunkAccess>> made = new LinkedHashMap<>();
        /** The whole island, and not only some of its ground (tests). */
        final boolean all;
        int blocks, waited;
        Work(ServerLevel end, Collection<ChunkPos> at, boolean all) { this.end = end; left = new ArrayDeque<>(at); this.all = all; }
    }
    private static @Nullable Work work;
    /** It has been made whole since the server started: an End with no island of its own is not looked at again. */
    private static boolean looked;

    private EndIsland() {}

    /** Whether the hole has eaten any of it. */
    public static boolean bitten(MinecraftServer server) { return HoleData.get(server).bitten(); }
    public static boolean busy() { return work != null; }

    /** Has it made whole if it isn't: null once it is, else what it is waited for with. */
    public static @Nullable String whole(MinecraftServer server) {
        if (work == null && !bitten(server) && (looked || !hollow(server))) return null;
        mend(server);
        return work == null ? null : "it is still coming back.";
    }

    /** It comes back, over the next seconds. The hole must not be eating: {@link BlackHole#reset} first. */
    public static String mend(MinecraftServer server) {
        ServerLevel end = server.getLevel(Level.END);
        if (end == null) return "There is no End.";
        if (HoleData.get(server).eats()) return "The black hole is eating the End: reset it first.";
        if (work != null) return "The End's island is coming back already.";
        List<ChunkPos> at = new ArrayList<>();
        for (int x = -REACH; x <= REACH; x++) for (int z = -REACH; z <= REACH; z++) at.add(new ChunkPos(x, z));
        // (The middle of it first.)
        at.sort(java.util.Comparator.comparingInt(c -> c.x * c.x + c.z * c.z));
        VillageTickets.hold(end, BlockPos.ZERO, TICKET, REACH + 2);
        mend(end, at, true);
        return "The End's island is coming back as it first was, over the next seconds. What players built there doesn't.";
    }
    static void mend(ServerLevel end, Collection<ChunkPos> at, boolean all) { work = new Work(end, at, all); }

    /** Whether there is nothing where its middle should be (eaten before the hole kept a record of it). */
    private static boolean hollow(MinecraftServer server) {
        ServerLevel end = server.getLevel(Level.END);
        if (end == null) return false;
        int none = 0;
        for (int i = 0; i < 8; i++) {
            int x = (int) Math.round(Math.cos(Math.PI / 4 * i) * 28), z = (int) Math.round(Math.sin(Math.PI / 4 * i) * 28);
            end.getChunk(x >> 4, z >> 4);
            if (end.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) <= end.getMinBuildHeight()) none++;
        }
        return none >= 4;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        Work w = work;
        if (w == null || w.end.getServer() != event.getServer()) return;
        while (w.made.size() < AHEAD && !w.left.isEmpty()) { ChunkPos at = w.left.poll(); w.made.put(at, made(w.end, at)); }
        int laid = 0;
        for (Iterator<Map.Entry<ChunkPos, CompletableFuture<ChunkAccess>>> all = w.made.entrySet().iterator(); all.hasNext() && laid < A_TICK; ) {
            var one = all.next();
            if (!one.getValue().isDone()) continue;
            all.remove();
            laid++;
            try { w.blocks += lay(w.end, one.getKey(), one.getValue().join()); }
            catch (RuntimeException e) { HeroesEvolved.LOGGER.error("The End's island couldn't be made whole at {}", one.getKey(), e); }
        }
        if (!w.left.isEmpty() || !w.made.isEmpty()) return;
        if (w.all && w.waited++ < WAIT && !read(w.end)) return;
        work = null;
        if (!w.all) return;
        raise(w.end);
        VillageTickets.release(TICKET);
        looked = true;
        HoleData.get(w.end.getServer()).bitten(false);
        HeroesEvolved.LOGGER.info("The End's island is whole again: {} blocks", w.blocks);
    }

    /** Whether everything saved over the island is there to be found. */
    private static boolean read(ServerLevel end) {
        for (int x = -REACH; x <= REACH; x++) for (int z = -REACH; z <= REACH; z++) if (!end.areEntitiesLoaded(ChunkPos.asLong(x, z))) return false;
        return true;
    }

    /** The ground of one chunk as the world first made it, on another thread. */
    private static CompletableFuture<ChunkAccess> made(ServerLevel end, ChunkPos at) {
        var from = end.getChunkSource();
        return from.getGenerator().fillFromNoise(Blender.empty(), from.randomState(), new Bare(end),
                new ProtoChunk(at, UpgradeData.EMPTY, end, end.registryAccess().registryOrThrow(Registries.BIOME), null));
    }
    /** No building shapes this ground. (The world's own answer would be asked of its chunks, from the wrong thread.) */
    private static final class Bare extends StructureManager {
        Bare(ServerLevel end) { super(end, end.getServer().getWorldData().worldGenOptions(), null); }
        @Override public List<StructureStart> startsForStructure(ChunkPos at, Predicate<Structure> which) { return List.of(); }
    }

    /** {@code from} where the world has nothing now. Straight into the chunk, a section at a time: it is a million blocks. */
    private static int lay(ServerLevel end, ChunkPos at, ChunkAccess from) {
        LevelChunk chunk = end.getChunk(at.x, at.z);
        int laid = 0;
        for (int i = 0; i < chunk.getSectionsCount(); i++) {
            LevelChunkSection made = from.getSection(i), now = chunk.getSection(i);
            if (made.hasOnlyAir()) continue;
            boolean empty = now.hasOnlyAir();
            for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                BlockState state = made.getBlockState(x, y, z);
                if (state.isAir() || !now.getBlockState(x, y, z).isAir() || !HoleGeometry.eats(at.getMinBlockX() + x, at.getMinBlockZ() + z)) continue;
                now.setBlockState(x, y, z, state);
                laid++;
            }
            if (empty && !now.hasOnlyAir()) end.getChunkSource().getLightEngine().updateSectionStatus(SectionPos.of(at, chunk.getSectionYFromSectionIndex(i)), false);
        }
        if (laid == 0) return 0;
        Heightmap.primeHeightmaps(chunk, ChunkStatus.FULL.heightmapsAfter());
        chunk.setUnsaved(true);
        for (ServerPlayer p : end.getChunkSource().chunkMap.getPlayers(at, false))
            if (p.connection != null) p.connection.send(new ClientboundLevelChunkWithLightPacket(chunk, end.getLightEngine(), null, null));
        return laid;
    }

    /** Its pillars, each with its crystal, and the way out, shut. */
    private static void raise(ServerLevel end) {
        var generator = end.getChunkSource().getGenerator();
        // (Every crystal of theirs goes: some were on their way into the hole, and hang where it let go of them.)
        for (EndCrystal old : List.copyOf(end.getEntities(EntityType.END_CRYSTAL, c -> HoleGeometry.eats(c.getBlockX(), c.getBlockZ())))) old.discard();
        for (SpikeFeature.EndSpike spike : SpikeFeature.getSpikesForLevel(end)) {
            Feature.END_SPIKE.place(new SpikeConfiguration(false, List.of(spike), null), end, generator, RandomSource.create(), new BlockPos(spike.getCenterX(), 45, spike.getCenterZ()));
        }
        // (Where the game's own fight looks for it: on the ground in the middle, or where it stands already.)
        BlockPos out = end.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, EndPodiumFeature.getLocation(BlockPos.ZERO)).below();
        while (end.getBlockState(out).is(Blocks.BEDROCK) && out.getY() > end.getSeaLevel()) out = out.below();
        new EndPodiumFeature(false).place(FeatureConfiguration.NONE, end, generator, RandomSource.create(), out);
    }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { work = null; looked = false; }
}
