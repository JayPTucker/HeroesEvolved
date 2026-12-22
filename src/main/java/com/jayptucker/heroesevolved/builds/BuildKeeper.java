package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.village.VillageTickets;
import net.minecraft.Util;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

/**
 * Keeps the copies of the marked builds up to date (docs/falling-builds.md). Every build is copied again each time
 * anybody goes into the End, even one player alone, because from there the black hole may take them: what is seen in
 * space and what comes down is each build as it stood then. One at a time, each with its own ground loaded while it is
 * read, however far everyone is from it. The copy before is kept beside it ({@code <name>.before.nbt}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class BuildKeeper {
    /** How long a build's ground may take to load before it is left as it was. */
    private static final int PATIENCE = 1200;

    /** The builds waiting to be copied, and why. */
    private static final Map<String, String> WAITING = new LinkedHashMap<>();
    private static @Nullable String loading;
    private static int waited;
    private static final Map<String, BuildCopy> KEPT = new HashMap<>();
    /** The files are written off the server's thread, one after another. */
    private static CompletableFuture<Void> writing = CompletableFuture.completedFuture(null);

    private BuildKeeper() {}

    // ------------------------------------------------------------------
    // When
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void entered(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (!Level.END.equals(event.getTo()) || event.getEntity().getServer() == null) return;
        int n = copyAll(event.getEntity().getServer(), event.getEntity().getGameProfile().getName() + " went to the End");
        if (n > 0) HeroesEvolved.LOGGER.info("{} went to the End: copying {} build(s) as they stand now", event.getEntity().getGameProfile().getName(), n);
    }

    /** Every build is copied again, starting now; how many. */
    public static int copyAll(MinecraftServer server, String why) {
        int n = 0;
        for (Builds.Build b : Builds.get(server).all()) { copy(b, why); n++; }
        return n;
    }

    /** {@code b} is copied again as soon as its ground is loaded. (One being loaded now hasn't been read yet, so that will do.) */
    static void copy(Builds.Build b, String why) { WAITING.putIfAbsent(b.name, why); }

    public static boolean busy() { return !WAITING.isEmpty(); }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) { tick(event.getServer()); }

    static void tick(MinecraftServer server) {
        if (WAITING.isEmpty()) return;
        String name = WAITING.keySet().iterator().next();
        Builds.Build b = Builds.get(server).get(name);
        ServerLevel level = b == null ? null : server.getLevel(b.dimension);
        if (level == null) { done(name); return; }
        if (!name.equals(loading)) { loading = name; waited = 0; VillageTickets.hold(level, b.middle(), key(name), 4); }
        if (!BuildCopy.loaded(level, b.min, b.max)) {
            if (++waited > PATIENCE) { HeroesEvolved.LOGGER.warn("The build {} couldn't be copied: its ground never loaded. The last copy stands", name); done(name); }
            return;
        }
        String why = WAITING.get(name);
        read(server, level, b, why);
        done(name);
    }

    private static void done(String name) {
        WAITING.remove(name);
        VillageTickets.release(key(name));
        loading = null;
    }

    private static String key(String name) { return "build:" + name; }

    /** Reads {@code b} now (its ground is loaded). One with nothing left standing keeps the copy it had. */
    static boolean read(MinecraftServer server, ServerLevel level, Builds.Build b, String why) {
        BuildCopy copy = BuildCopy.take(level, b.min, b.max);
        int blocks = copy.blocks();
        if (blocks == 0 && b.copied > 0) { HeroesEvolved.LOGGER.warn("Nothing is left of the build {}: the last copy stands", b.name); return false; }
        KEPT.put(b.name, copy);
        Builds.get(server).copied(b, blocks, why);
        Path file = file(server, b.name), before = file.resolveSibling(b.name + ".before.nbt");
        CompoundTag tag = copy.save();
        writing = writing.thenRunAsync(() -> write(tag, file, before), Util.ioPool());
        return true;
    }

    // ------------------------------------------------------------------
    // Where
    // ------------------------------------------------------------------

    private static Path file(MinecraftServer server, String name) { return server.getWorldPath(LevelResource.ROOT).resolve("heroesevolved_builds").resolve(name + ".nbt"); }

    private static void write(CompoundTag tag, Path file, Path before) {
        try {
            Files.createDirectories(file.getParent());
            Path fresh = file.resolveSibling(file.getFileName() + ".new");
            NbtIo.writeCompressed(tag, fresh);
            if (Files.exists(file)) Files.move(file, before, StandardCopyOption.REPLACE_EXISTING);
            Files.move(fresh, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            HeroesEvolved.LOGGER.error("Couldn't save the copy of a build to {}", file, e);
        }
    }

    /** The last copy of {@code name}, or null if there is none that can be read. */
    public static @Nullable BuildCopy get(MinecraftServer server, String name) {
        BuildCopy kept = KEPT.get(name);
        if (kept != null) return kept;
        writing.join();
        Path file = file(server, name);
        for (Path from : new Path[]{file, file.resolveSibling(name + ".before.nbt")}) {
            if (!Files.exists(from)) continue;
            try {
                kept = BuildCopy.load(NbtIo.readCompressed(from, NbtAccounter.unlimitedHeap()));
                if (kept != null) { KEPT.put(name, kept); return kept; }
            } catch (IOException | RuntimeException e) {
                HeroesEvolved.LOGGER.error("Couldn't read the copy of a build in {}", from, e);
            }
        }
        return null;
    }

    /** Forgets {@code name} and its files. */
    static void forget(MinecraftServer server, String name) {
        if (name.equals(loading)) done(name);
        WAITING.remove(name);
        KEPT.remove(name);
        Path file = file(server, name);
        writing = writing.thenRunAsync(() -> {
            try { Files.deleteIfExists(file); Files.deleteIfExists(file.resolveSibling(name + ".before.nbt")); }
            catch (IOException e) { HeroesEvolved.LOGGER.warn("Couldn't delete {}", file, e); }
        }, Util.ioPool());
    }

    /** Tests: the copies are read from their files again. */
    static void unload() { writing.join(); KEPT.clear(); }

    @SubscribeEvent public static void stopping(ServerStoppingEvent event) { WAITING.clear(); loading = null; }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { unload(); }
}
