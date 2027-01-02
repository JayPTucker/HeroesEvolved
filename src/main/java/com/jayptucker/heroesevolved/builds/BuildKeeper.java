package com.jayptucker.heroesevolved.builds;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.newworld.NewWorldGen;
import net.minecraft.Util;
import net.minecraft.core.RegistryAccess;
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
import java.lang.ref.SoftReference;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * Keeps the copies of the marked builds up to date (docs/falling-builds.md). Every build is copied again each time
 * anybody goes into the End, even one player alone, because from there the black hole may take them: what is seen in
 * space and what comes down is each build as it stood then. One at a time and a little of it each tick ({@link BuildReader}),
 * with only the ground being read loaded, however big it is and however far everyone is from it. The copy before is kept
 * beside it ({@code <name>.before.nbt}). A great one's copy is let go of when memory runs short, and read from its file again.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID)
public final class BuildKeeper {
    /** How long the next of a build's ground may take to load before it is left as it was, in milliseconds. */
    private static final long PATIENCE = 60_000;
    /** How long in each tick a build may be read for. */
    private static final long EACH_TICK = 6_000_000;

    /** What came of copying one: it is kept, there was nothing in its box, or it couldn't be read (or another was asked for instead). The last copy stands if not. */
    enum Came { KEPT, NOTHING, BROKEN }
    /** The builds waiting to be copied, why, and who hears what came of it. */
    private record Asked(Builds.Build build, String why, @Nullable Consumer<Came> told) {}
    private static final Map<String, Asked> WAITING = new LinkedHashMap<>();
    /** The one being copied now: read first, then worked out off the server's thread. */
    private static @Nullable Reading reading;
    private static final class Reading {
        final Asked asked;
        final BuildReader reader;
        @Nullable CompletableFuture<BuildCopy> copy;
        Reading(Asked asked, BuildReader reader) { this.asked = asked; this.reader = reader; }
    }
    private static final Map<String, SoftReference<BuildCopy>> KEPT = new HashMap<>();
    /** Each as it is seen adrift, ready to send, and how many there were to share the sky with when it was drawn up. */
    private record Drawn(int among, CompletableFuture<BuildSky.Picture> picture) {}
    private static final Map<String, Drawn> DRAWN = new HashMap<>();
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
        // (One brought from another world stands nowhere in this one.)
        for (Builds.Build b : Builds.get(server).all()) if (!b.imported()) { copy(b, why); n++; }
        return n;
    }

    /** {@code b} is copied again as soon as its ground is loaded. */
    static void copy(Builds.Build b, String why) { WAITING.putIfAbsent(b.name, new Asked(b, why, null)); }

    /** {@code b}, new or marked again, is copied instead of any other of its name that was waiting to be; {@code told} hears what came of it. */
    static void copy(Builds.Build b, String why, Consumer<Came> told) {
        if (reading != null && reading.asked.build.name.equals(b.name)) done(Came.BROKEN);
        WAITING.put(b.name, new Asked(b, why, told));
    }

    public static boolean busy() { return !WAITING.isEmpty(); }

    /** What is being copied now and how far it has got, for the console. */
    static String doing() {
        if (WAITING.isEmpty()) return "";
        return "copying " + WAITING.keySet().iterator().next() + (reading == null ? "" : " (" + reading.reader.percent() + "% read)") + (WAITING.size() > 1 ? " and " + (WAITING.size() - 1) + " more" : "");
    }

    @SubscribeEvent
    public static void tick(ServerTickEvent.Post event) {
        long from = System.nanoTime();
        tick(event.getServer());
        slowest = Math.max(slowest, System.nanoTime() - from);
    }
    /** The longest any tick of its took, in nanoseconds (tests). */
    static long slowest;

    static void tick(MinecraftServer server) {
        if (WAITING.isEmpty()) return;
        if (reading == null) {
            Asked first = WAITING.values().iterator().next();
            ServerLevel level = server.getLevel(first.build.dimension);
            if (level == null) { WAITING.remove(first.build.name); return; }
            reading = new Reading(first, new BuildReader(level, first.build.min, first.build.max));
        }
        Reading now = reading;
        Builds.Build b = now.asked.build;
        if (now.copy == null) {
            if (!now.reader.step(EACH_TICK)) {
                if (now.reader.waited() > PATIENCE) { HeroesEvolved.LOGGER.warn("The build {} couldn't be copied: its ground never loaded. The last copy stands", b.name); done(Came.BROKEN); }
                return;
            }
            NewWorldGen.Rules rules = NewWorldGen.rules();
            now.copy = CompletableFuture.supplyAsync(() -> { BuildCopy copy = now.reader.finish(); Salvage.count(copy, rules); return copy; }, BuildWork.AWAY);
        }
        if (!now.copy.isDone()) return;
        Came came = Came.BROKEN;
        try {
            BuildCopy copy = now.copy.join();
            came = copy.blocks() > 0 && keep(server, b, copy, now.asked.why) ? Came.KEPT : Came.NOTHING;
            if (came == Came.NOTHING) HeroesEvolved.LOGGER.warn("Nothing is left of the build {}: the last copy stands", b.name);
        } catch (RuntimeException broken) { HeroesEvolved.LOGGER.error("The build {} couldn't be copied. The last copy stands", b.name, broken); }
        done(came);
    }

    private static void done(Came came) {
        Reading was = reading;
        if (was == null) return;
        was.reader.close();
        reading = null;
        WAITING.remove(was.asked.build.name, was.asked);
        if (was.asked.told != null) was.asked.told.accept(came);
    }

    /** Reads {@code b} now, all at once: a small one. One with nothing left standing keeps the copy it had. */
    static boolean read(MinecraftServer server, ServerLevel level, Builds.Build b, String why) { return keep(server, b, BuildCopy.take(level, b.min, b.max), why); }

    static boolean keep(MinecraftServer server, Builds.Build b, BuildCopy copy, String why) {
        if (copy.blocks() == 0 && b.copied > 0) { HeroesEvolved.LOGGER.warn("Nothing is left of the build {}: the last copy stands", b.name); return false; }
        KEPT.put(b.name, new SoftReference<>(copy));
        DRAWN.remove(b.name);
        b.size = BuildLook.extent(copy);
        Builds.get(server).copied(b, copy.blocks(), why);
        Path file = file(server, b.name), before = file.resolveSibling(b.name + ".before.nbt");
        // (The copy is held by this until it is on the disk.)
        writing = writing.thenRunAsync(() -> write(copy, file, before), Util.ioPool());
        return true;
    }

    /** {@code name} as it is seen adrift among {@code among} of them, once it has been drawn up; null in it if there is no copy that can be read. */
    static CompletableFuture<BuildSky.Picture> picture(MinecraftServer server, String name, int among) {
        Drawn drawn = DRAWN.get(name);
        if (drawn != null && drawn.among >= among) return drawn.picture;
        RegistryAccess registries = server.registryAccess();
        CompletableFuture<BuildSky.Picture> picture = later(server, name).thenApplyAsync(copy -> copy == null ? null : BuildSky.Picture.of(BuildLook.adrift(copy, registries, among)), BuildWork.AWAY);
        DRAWN.put(name, new Drawn(among, picture));
        return picture;
    }

    // ------------------------------------------------------------------
    // Where
    // ------------------------------------------------------------------

    private static Path file(MinecraftServer server, String name) { return server.getWorldPath(LevelResource.ROOT).resolve("heroesevolved_builds").resolve(name + ".nbt"); }

    private static void write(BuildCopy copy, Path file, Path before) {
        try {
            Files.createDirectories(file.getParent());
            Path fresh = file.resolveSibling(file.getFileName() + ".new");
            NbtIo.writeCompressed(copy.save(), fresh);
            if (Files.exists(file)) Files.move(file, before, StandardCopyOption.REPLACE_EXISTING);
            Files.move(fresh, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException | RuntimeException e) { // (One that got out of here would stop every copy after it from being written, and read.)
            HeroesEvolved.LOGGER.error("Couldn't save the copy of a build to {}", file, e);
        }
    }

    /** The last copy of {@code name}, or null if there is none that can be read: now, from its file if need be. */
    public static @Nullable BuildCopy get(MinecraftServer server, String name) {
        BuildCopy kept = kept(name);
        if (kept != null) return kept;
        writing.join();
        kept = open(file(server, name), name);
        if (kept != null) KEPT.put(name, new SoftReference<>(kept));
        return kept;
    }

    /** The same, its file read off the server's thread. */
    static CompletableFuture<@Nullable BuildCopy> later(MinecraftServer server, String name) {
        BuildCopy kept = kept(name);
        if (kept != null) return CompletableFuture.completedFuture(kept);
        Path file = file(server, name);
        return writing.thenApplyAsync(v -> open(file, name), Util.ioPool()).thenApplyAsync(copy -> { if (copy != null && kept(name) == null) KEPT.put(name, new SoftReference<>(copy)); return copy; }, server);
    }

    private static @Nullable BuildCopy kept(String name) { SoftReference<BuildCopy> kept = KEPT.get(name); return kept == null ? null : kept.get(); }

    static @Nullable BuildCopy open(Path file, String name) {
        for (Path from : new Path[]{file, file.resolveSibling(name + ".before.nbt")}) {
            if (!Files.exists(from)) continue;
            try {
                BuildCopy copy = BuildCopy.load(NbtIo.readCompressed(from, NbtAccounter.unlimitedHeap()));
                if (copy != null) return copy;
            } catch (IOException | RuntimeException e) {
                HeroesEvolved.LOGGER.error("Couldn't read the copy of a build in {}", from, e);
            }
        }
        return null;
    }

    /** Forgets {@code name} and its files. */
    static void forget(MinecraftServer server, String name) {
        if (reading != null && name.equals(reading.asked.build.name)) done(Came.BROKEN);
        WAITING.remove(name);
        KEPT.remove(name);
        DRAWN.remove(name);
        Path file = file(server, name);
        writing = writing.thenRunAsync(() -> {
            try { Files.deleteIfExists(file); Files.deleteIfExists(file.resolveSibling(name + ".before.nbt")); }
            catch (IOException e) { HeroesEvolved.LOGGER.warn("Couldn't delete {}", file, e); }
        }, Util.ioPool());
    }

    /** Tests: the copies are read from their files again. */
    static void unload() { writing.join(); KEPT.clear(); DRAWN.clear(); }

    @SubscribeEvent public static void stopping(ServerStoppingEvent event) { if (reading != null) reading.reader.close(); reading = null; WAITING.clear(); }

    @SubscribeEvent public static void stopped(ServerStoppedEvent event) { unload(); }
}
