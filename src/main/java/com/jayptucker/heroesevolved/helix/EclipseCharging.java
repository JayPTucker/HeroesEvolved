package com.jayptucker.heroesevolved.helix;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.company.CompanyAttention;
import com.jayptucker.heroesevolved.data.EclipseSky;
import com.jayptucker.heroesevolved.data.EclipseTimeline;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.styles.Piece;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * A Block of Helixite left under the open sky through an Eclipse's totality drinks the corona and becomes Eclipsed
 * Helixite (Trello #248). Only the top block of a column soaks (nothing above it), within {@link #RADIUS} blocks of a
 * player in that sun's own world; it takes {@link #SECONDS} seconds of totality, so a whole totality (3½ minutes by default)
 * is plenty, and a block carried indoors half way keeps what it soaked until the light ends.
 *
 * <p>The light shows: a column pours down into every soaking block, seen from far off in the dark. The Company watches
 * the sky at every Eclipse: each block that turns near a player raises their attention by {@link #ATTENTION}, up to
 * {@link #MOST_ATTENTION} an Eclipse, so a field of them is noticed and one or two barely are.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class EclipseCharging {
    /** Columns round each overworld player that are looked at, each way. */
    public static final int RADIUS = 32;
    /** Seconds of totality a block must soak to turn. */
    public static final int SECONDS = 30;
    /** Attention for each block turned near a player, and the most one Eclipse can add. */
    public static final float ATTENTION = 1.5F, MOST_ATTENTION = 12;

    private static final Map<GlobalPos, Integer> SOAKED = new HashMap<>();
    private static final Map<UUID, Float> NOTICED = new HashMap<>();

    private EclipseCharging() {}

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % 20 != 0) return;
        for (EclipseSky sky : EclipseSky.values()) {
            ServerLevel level = server.getLevel(sky.dimension);
            if (level == null) continue;
            if (!EclipseService.phase(server, sky).middle()) {
                SOAKED.keySet().removeIf(at -> at.dimension() == sky.dimension);
                if (sky == EclipseSky.OLD) NOTICED.clear();
                continue;
            }
            soak(level);
            EclipseArmour.eclipse(level);
        }
    }

    /** One second of totality, or of a ring of fire: every open-sky Block of Helixite near a player soaks a second more. */
    public static int soak(ServerLevel level) {
        // Chunk by chunk, and only those whose blocks include Helixite at all: reading every column round every player
        // (4,225 each) in one tick of every second cost close to a millisecond a player (December 2026 performance audit).
        Block helixite = HelixItems.HELIXITE_BLOCK.get();
        List<ServerPlayer> watchers = new ArrayList<>();
        LongOpenHashSet chunks = new LongOpenHashSet();
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator()) continue;
            watchers.add(player);
            BlockPos at = player.blockPosition();
            for (int cx = (at.getX() - RADIUS) >> 4; cx <= (at.getX() + RADIUS) >> 4; cx++)
                for (int cz = (at.getZ() - RADIUS) >> 4; cz <= (at.getZ() + RADIUS) >> 4; cz++) chunks.add(ChunkPos.asLong(cx, cz));
        }
        Set<BlockPos> open = new HashSet<>();
        for (LongIterator it = chunks.iterator(); it.hasNext(); ) {
            long key = it.nextLong();
            LevelChunk chunk = level.getChunkSource().getChunkNow(ChunkPos.getX(key), ChunkPos.getZ(key));
            if (chunk == null || !holds(chunk, helixite)) continue;
            int baseX = ChunkPos.getX(key) << 4, baseZ = ChunkPos.getZ(key) << 4;
            for (int lx = 0; lx < 16; lx++)
                for (int lz = 0; lz < 16; lz++) {
                    int x = baseX + lx, z = baseZ + lz;
                    if (!near(watchers, x, z)) continue;
                    BlockPos top = new BlockPos(x, chunk.getHeight(Heightmap.Types.MOTION_BLOCKING, lx, lz), z);
                    if (chunk.getBlockState(top).is(helixite)) open.add(top);
                }
        }
        int turned = 0;
        Block into = (EclipseService.phaseOver(level) == EclipseTimeline.Phase.RING ? HelixItems.RINGFIRE_HELIXITE : HelixItems.ECLIPSED_HELIXITE).get();
        for (BlockPos pos : open) {
            int seconds = SOAKED.merge(GlobalPos.of(level.dimension(), pos), 1, Integer::sum);
            Vec3 face = Vec3.atBottomCenterOf(pos.above());
            if (seconds >= SECONDS) {
                SOAKED.remove(GlobalPos.of(level.dimension(), pos));
                level.setBlock(pos, into.defaultBlockState(), Block.UPDATE_ALL);
                SetPiecePayload.send(level, Piece.HELIX_ECLIPSED, face, face, 1, null);
                level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.4F, 0.6F);
                level.playSound(null, pos, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.8F, 1.5F);
                notice(level, pos);
                turned++;
            } else {
                SetPiecePayload.send(level, Piece.HELIX_CORONA, face, face, seconds / (float) SECONDS, null);
                if (seconds % 5 == 1) level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.7F, 0.5F + seconds / (float) SECONDS);
            }
        }
        return turned;
    }

    /** Whether any of this chunk's blocks may be {@code block}: a look at each section's palette, not its blocks. */
    private static boolean holds(LevelChunk chunk, Block block) {
        for (LevelChunkSection section : chunk.getSections())
            if (!section.hasOnlyAir() && section.maybeHas(state -> state.is(block))) return true;
        return false;
    }

    /** Whether a column is within {@link #RADIUS} of a watching player, each way. */
    private static boolean near(List<ServerPlayer> watchers, int x, int z) {
        for (ServerPlayer player : watchers) {
            BlockPos at = player.blockPosition();
            if (Math.abs(x - at.getX()) <= RADIUS && Math.abs(z - at.getZ()) <= RADIUS) return true;
        }
        return false;
    }

    /** The Company saw the light come down: the nearest player within reach takes the attention. */
    private static void notice(ServerLevel level, BlockPos pos) {
        if (!CompanyAttention.enabled() || com.jayptucker.heroesevolved.newworld.NewWorld.is(level)) return;
        ServerPlayer nearest = null;
        double best = (double) RADIUS * RADIUS * 2;
        for (ServerPlayer p : level.players()) {
            double d = p.blockPosition().distSqr(pos);
            if (!p.isSpectator() && d <= best) { best = d; nearest = p; }
        }
        if (nearest == null) return;
        float so = NOTICED.getOrDefault(nearest.getUUID(), 0F);
        float by = Math.min(ATTENTION, MOST_ATTENTION - so);
        if (by <= 0) return;
        NOTICED.put(nearest.getUUID(), so + by);
        CompanyAttention.raise(nearest, by, pos, "eclipse_charge");
    }

    /** For the admin console and tests: how many blocks are soaking right now. */
    public static int soaking() { return SOAKED.size(); }
}
