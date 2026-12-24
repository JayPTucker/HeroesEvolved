package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.setpiece.Radiance;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/**
 * Has what a film needs in memory before the film asks for it. Java reads a class from the jar the first time something
 * uses it, and the game a picture the first time it is drawn, each while the frame waits: the first gesture of a session
 * asks every power's poses in turn whether it is theirs, and on a busy disk that held one film still for 2.3 seconds, and
 * a chapter's title another for .7. So, once, as soon as the title screen is up, one quiet thread reads the drawing's
 * classes; and a film names its own pictures as it begins ({@link #picture}).
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class Warmup {
    private static final String OURS = "com.jayptucker.heroesevolved.";
    private static final Executor QUIET = Executors.newSingleThreadExecutor(run -> {
        Thread thread = new Thread(run, "heroesevolved-warmup");
        thread.setDaemon(true);
        thread.setPriority(Thread.MIN_PRIORITY);
        return thread;
    });
    private static final Map<ResourceLocation, CompletableFuture<Void>> PICTURES = new HashMap<>();
    private static boolean begun;

    private Warmup() {}

    /** Whether a class of ours is read early: what draws, films and moves bodies. Not the optional links to other mods, which may not be there. */
    public static boolean wanted(String name) {
        if (!name.startsWith(OURS)) return false;
        String own = name.substring(OURS.length());
        return own.startsWith("client.") || own.startsWith("motion.") || own.startsWith("render.");
    }

    /** Once the game has loaded and stands at its title screen, where there is time. */
    @SubscribeEvent public static void begin(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (begun || mc.getOverlay() != null) return;
        begun = true;
        QUIET.execute(() -> Radiance.ahead(mc));
        QUIET.execute(Warmup::classes);
    }

    private static void classes() {
        long from = System.nanoTime();
        int read = 0;
        var file = ModList.get().getModFileById(HeroesEvolved.MOD_ID);
        List<String> names = file == null ? List.of() : file.getFile().getScanResult().getClasses().stream().map(c -> c.clazz().getClassName()).filter(Warmup::wanted).sorted().toList();
        for (String name : names) {
            // Read and defined, but not begun: a class still sets itself up when it is first used, on the thread it expects.
            try { Class.forName(name, false, Warmup.class.getClassLoader()); read++; }
            catch (Throwable missing) { HeroesEvolved.LOGGER.debug("Not read early: {} ({})", name, missing.toString()); }
        }
        HeroesEvolved.LOGGER.info("Read {} of {} drawing classes ahead of time in {} ms", read, names.size(), (System.nanoTime() - from) / 1_000_000);
    }

    /** Reads a picture a film will show, away from the frame. Call it as the film begins; it stays, like any picture drawn once. */
    public static void picture(ResourceLocation picture) {
        CompletableFuture<Void> before = PICTURES.get(picture);
        if (before != null && !before.isDone()) return;
        PICTURES.put(picture, Minecraft.getInstance().getTextureManager().preload(picture, QUIET));
    }

    /** Whether it can be drawn: false only while it is being read. */
    public static boolean ready(ResourceLocation picture) {
        CompletableFuture<Void> reading = PICTURES.get(picture);
        return reading == null || reading.isDone();
    }
}
