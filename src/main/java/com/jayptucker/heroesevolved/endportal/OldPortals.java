package com.jayptucker.heroesevolved.endportal;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.TheEndGatewayBlockEntity;
import net.minecraft.world.level.block.entity.TheEndPortalBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * A world that had its End portal open before this version came to it has it shut, once: its players open it again, with
 * their powers, and see what it does to whoever is there ({@link Plunge}; the user, December 22, 2026). The eyes stay in
 * the frame, so all it takes is the offerings. Each portal is shut the first time its chunk is loaded, never one the
 * offerings opened, never in the End, and never in a world made on this version.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class OldPortals extends SavedData {
    private static final String ID = "heroesevolved_old_portals";
    /** A world first met by this version later than this in its life (ticks) is an old one. */
    private static final long YOUNG = 200;
    /** How near its middle someone has to be to be told. */
    private static final int TOLD = 48;

    private record Spot(ServerLevel level, BlockPos portal) {}
    /** Portal blocks seen as their chunks loaded: looked at on the server's own tick, once the frame round them is loaded too. */
    private static final Set<Spot> SEEN = new LinkedHashSet<>();

    /** Whether this world was here before this version. */
    private boolean old;
    /** The middles that are dealt with: shut once, or opened with powers since. */
    private final Set<Long> done = new HashSet<>();

    public static OldPortals get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new Factory<>(() -> {
            OldPortals made = new OldPortals();
            made.old = server.overworld().getGameTime() > YOUNG;
            made.setDirty();
            return made;
        }, OldPortals::load), ID);
    }
    private static OldPortals load(CompoundTag tag, HolderLookup.Provider access) {
        OldPortals data = new OldPortals();
        data.old = tag.getBoolean("old");
        for (long at : tag.getLongArray("done")) data.done.add(at);
        return data;
    }
    @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider access) {
        tag.putBoolean("old", old);
        tag.put("done", new LongArrayTag(List.copyOf(done)));
        return tag;
    }

    public boolean old() { return old; }
    /** (Tests.) */
    void old(boolean value) { old = value; setDirty(); }
    void forget(BlockPos center) { done.remove(center.asLong()); setDirty(); }

    /** The offerings opened this one: it stays open. (One world's portals: the overworld's, whatever other mods add.) */
    public static void opened(ServerLevel level, BlockPos center) {
        OldPortals data = get(level.getServer());
        if (data.done.add(center.asLong())) data.setDirty();
    }

    /** Made as soon as the world is up, so that a new world is known for one while it is young. */
    @SubscribeEvent
    public static void started(ServerStartedEvent event) { get(event.getServer()); }
    @SubscribeEvent
    public static void stopped(ServerStoppedEvent event) { SEEN.clear(); }

    /** (Chunks may load off the tick, and never write blocks from here: only remembered.) */
    @SubscribeEvent
    public static void loaded(ChunkEvent.Load event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)
                || level.dimension().equals(Level.END) || NewWorld.is(level)) return;
        for (BlockEntity e : chunk.getBlockEntities().values())
            if (e instanceof TheEndPortalBlockEntity && !(e instanceof TheEndGatewayBlockEntity)) {
                synchronized (SEEN) { SEEN.add(new Spot(level, e.getBlockPos().immutable())); }
            }
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        if (SEEN.isEmpty() || event.getServer().getTickCount() % 10 != 0) return;
        List<Spot> spots;
        synchronized (SEEN) { spots = new ArrayList<>(SEEN); }
        OldPortals data = get(event.getServer());
        for (Spot spot : spots) if (!data.old || !data.waits(spot)) synchronized (SEEN) { SEEN.remove(spot); }
    }

    /** Looks at one portal block; true if the frame it may stand in isn't loaded yet. */
    private boolean waits(Spot spot) {
        ServerLevel level = spot.level;
        if (!level.hasChunkAt(spot.portal)) return false;
        if (!level.getBlockState(spot.portal).is(Blocks.END_PORTAL)) return false;
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            BlockPos center = spot.portal.offset(x, 0, z);
            // (Only while its chunks last: gone out of range, it is met again the next time they load.)
            if (!PortalGeometry.loaded(level, center)) { if (level.hasChunk(ChunkPos.getX(ChunkPos.asLong(spot.portal)), ChunkPos.getZ(ChunkPos.asLong(spot.portal)))) return true; continue; }
            if (PortalGeometry.complete(level, center)) { shut(level, center); return false; }
        }
        return false;
    }

    /** Shuts the portal in this whole frame, if it hasn't been dealt with. */
    boolean shut(ServerLevel level, BlockPos center) {
        if (!old || !done.add(center.asLong())) return false;
        setDirty();
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            BlockPos at = center.offset(x, 0, z);
            if (level.getBlockState(at).is(Blocks.END_PORTAL)) level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        HeroesEvolved.LOGGER.info("The End portal at {} was open before this version: it is shut, and waits for its offerings", center);
        level.playSound(null, center, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 1, .5F);
        for (ServerPlayer p : level.players()) if (p.blockPosition().closerThan(center, TOLD)) p.sendSystemMessage(Component.translatable("portal.heroesevolved.shut", PortalPact.get(level.getServer()).of()));
        return true;
    }
}
