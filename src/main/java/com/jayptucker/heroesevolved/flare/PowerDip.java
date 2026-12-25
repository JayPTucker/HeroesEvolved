package com.jayptucker.heroesevolved.flare;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.grid.GridDisruption;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.ore.Polarity;
import com.jayptucker.heroesevolved.village.Shouts;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/**
 * Anything electric round a player falters while a flare hangs over them: RF machines, Create's rotation and redstone (the
 * user, December 21, 2026: "RF machines and anything that is electric powered should fluctuate at times including
 * redstone"). Three ways: a <b>flicker</b> (off and on a few times), a <b>dip</b> (out for most of a second) and a
 * <b>brownout</b> (out for four), each one or more of {@link GridDisruption#brownout}'s fields, so nothing is drained,
 * carried off or broken and everything wakes as it was. The lamps go with it: lanterns, copper bulbs and lit redstone lamps
 * near by burn low and blue on the screens of whoever is there. Only their screens: no block changes. In a town, somebody
 * remarks on it.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class PowerDip {
    public enum Kind {
        /** Off, on, off, on: ticks of each, off first. */
        FLICKER(3, 4, 5, 3, 2, 7, 9), DIP(16), BROWNOUT(4, 5, FlareGeometry.BROWNOUT_TICKS);
        final int[] beats;
        Kind(int... beats) { this.beats = beats; }
        /** How long it takes, all told. */
        public int length() { int n = 0; for (int b : beats) n += b; return n; }
    }

    /** At most this many lamps falter at once, nearest first. */
    private static final int LAMPS = 64;
    /** A town says something about it at most this often (ticks). */
    private static final int REMARKS = 2400;

    private static final class Dip {
        final ServerLevel level;
        final BlockPos at;
        final Kind kind;
        final List<BlockPos> lamps;
        int beat = -1;
        long next;
        Dip(ServerLevel level, BlockPos at, Kind kind, List<BlockPos> lamps) { this.level = level; this.at = at; this.kind = kind; this.lamps = lamps; next = level.getGameTime(); }
    }
    private static final List<Dip> DIPS = new ArrayList<>();
    private static final Map<UUID, Long> REMARKED = new HashMap<>();

    private PowerDip() {}

    /** Which way it falters, {@code progress} of the way to the hit: mostly flickers and dips at first, mostly brownouts at the end. */
    public static Kind roll(RandomSource random, float progress) {
        float brownout = .15F + .45F * Math.clamp(progress, 0, 1), r = random.nextFloat();
        return r < brownout ? Kind.BROWNOUT : r < brownout + (1 - brownout) * .6F ? Kind.FLICKER : Kind.DIP;
    }

    /** Everything electric round {@code p} falters. False, and nothing happens, if there is nothing electric near them. */
    public static boolean strike(ServerPlayer p, Kind kind) { return strike(p.serverLevel(), p.blockPosition(), kind); }

    public static boolean strike(ServerLevel level, BlockPos at, Kind kind) {
        List<BlockPos> lamps = find(level, at, FlareGeometry.BROWNOUT_RADIUS, s -> low(s) != null, LAMPS);
        // A Block of Polarite holds its lamps up with the rest of what is round it.
        List<BlockPos> steady = Polarity.steadying(level, at, FlareGeometry.BROWNOUT_RADIUS);
        if (!steady.isEmpty()) lamps = lamps.stream().filter(pos -> !Polarity.steady(steady, pos)).toList();
        if (lamps.isEmpty() && !GridDisruption.powered(level, at, FlareGeometry.BROWNOUT_RADIUS)) return false;
        Dip dip = new Dip(level, at.immutable(), kind, lamps);
        DIPS.add(dip);
        step(dip);
        remark(level, at);
        return true;
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (DIPS.isEmpty()) return;
        DIPS.removeIf(d -> d.level.getServer() == event.getServer() && d.level.getGameTime() >= d.next && !step(d));
    }

    /** Its next beat, off or on. False once it is over, and every lamp as it was. */
    private static boolean step(Dip d) {
        d.beat++;
        boolean off = d.beat % 2 == 0;
        if (d.beat >= d.kind.beats.length) { lamps(d, false); return false; }
        int ticks = d.kind.beats[d.beat];
        d.next = d.level.getGameTime() + ticks;
        if (off) {
            GridDisruption.brownout(d.level, d.at, FlareGeometry.BROWNOUT_RADIUS, ticks);
            boolean out = ticks >= FlareGeometry.BROWNOUT_TICKS;
            d.level.playSound(null, d.at, out ? SoundEvents.BEACON_DEACTIVATE : SoundEvents.COPPER_BULB_TURN_OFF, SoundSource.AMBIENT, out ? .7F : .8F, out ? .5F : .7F + .1F * d.beat);
        }
        lamps(d, off);
        return true;
    }

    // ------------------------------------------------------------------
    // The lamps
    // ------------------------------------------------------------------

    /** How a lit lamp looks starved: a blue flame in a lantern, a dark bulb. Null for anything else. */
    static BlockState low(BlockState s) {
        if (s.is(Blocks.LANTERN)) return Blocks.SOUL_LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, s.getValue(LanternBlock.HANGING)).setValue(LanternBlock.WATERLOGGED, s.getValue(LanternBlock.WATERLOGGED));
        if (s.getBlock() instanceof net.minecraft.world.level.block.CopperBulbBlock || s.is(Blocks.REDSTONE_LAMP)) return s.getValue(BlockStateProperties.LIT) ? s.setValue(BlockStateProperties.LIT, false) : null;
        return null;
    }

    /** Shows everyone near its lamps low, or as they are. The world itself is never touched. */
    private static void lamps(Dip d, boolean low) {
        if (d.lamps.isEmpty()) return;
        List<ServerPlayer> near = d.level.players().stream().filter(p -> p.blockPosition().closerThan(d.at, 128)).toList();
        for (BlockPos pos : d.lamps) {
            if (!d.level.isLoaded(pos)) continue;
            BlockState real = d.level.getBlockState(pos), shown = low ? low(real) : real;
            if (shown == null) continue;
            var packet = new ClientboundBlockUpdatePacket(pos, shown);
            for (ServerPlayer p : near) p.connection.send(packet);
        }
    }

    /** Blocks within {@code radius} that {@code wanted} asks for, nearest first, at most {@code limit}: whole sections without any are skipped unread. */
    public static List<BlockPos> find(ServerLevel level, BlockPos at, int radius, Predicate<BlockState> wanted, int limit) {
        List<BlockPos> out = new ArrayList<>();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int cx = at.getX() - radius >> 4; cx <= at.getX() + radius >> 4; cx++) for (int cz = at.getZ() - radius >> 4; cz <= at.getZ() + radius >> 4; cz++) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
            if (chunk == null) continue;
            for (int sy = SectionPos.blockToSectionCoord(at.getY() - radius); sy <= SectionPos.blockToSectionCoord(at.getY() + radius); sy++) {
                int i = level.getSectionIndexFromSectionY(sy);
                if (i < 0 || i >= chunk.getSectionsCount()) continue;
                LevelChunkSection section = chunk.getSection(i);
                if (section.hasOnlyAir() || !section.maybeHas(wanted)) continue;
                for (int k = 0; k < 4096; k++) {
                    int x = k & 15, z = k >> 4 & 15, y = k >> 8;
                    if (!wanted.test(section.getBlockState(x, y, z))) continue;
                    m.set((cx << 4) + x, (sy << 4) + y, (cz << 4) + z);
                    if (m.distSqr(at) <= (double) radius * radius) out.add(m.immutable());
                }
            }
        }
        out.sort(java.util.Comparator.comparingDouble(p -> p.distSqr(at)));
        return out.size() > limit ? out.subList(0, limit) : out;
    }

    // ------------------------------------------------------------------
    // Somebody remarks on it
    // ------------------------------------------------------------------

    private static void remark(ServerLevel level, BlockPos at) {
        if (!NewWorld.is(level)) return;
        long now = level.getGameTime();
        for (Villager v : level.getEntitiesOfClass(Villager.class, new net.minecraft.world.phys.AABB(at).inflate(14), v -> v.isAlive() && !v.isSleeping() && !v.isBaby() && !v.isTrading())) {
            var town = com.jayptucker.heroesevolved.village.VillageMemory.near(level, v.blockPosition());
            if (town == null || com.jayptucker.heroesevolved.story.dialogue.Dialogue.with(v) != null) continue;
            UUID id = UUID.nameUUIDFromBytes(town.bell().toShortString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            if (now - REMARKED.getOrDefault(id, -10_000L) < REMARKS) return;
            REMARKED.put(id, now);
            Shouts.talk(level, v, FlareNews.lamps(level.getServer(), level.getRandom()), 60);
            return;
        }
    }

    @SubscribeEvent
    public static void stop(ServerStoppingEvent event) { DIPS.clear(); REMARKED.clear(); }
}
