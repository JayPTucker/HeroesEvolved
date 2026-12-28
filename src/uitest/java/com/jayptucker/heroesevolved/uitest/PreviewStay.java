package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

/**
 * A preview's game that doesn't close when its photographs are taken ({@code tools/preview.py --stay}), because starting one takes
 * far longer than most scenes do. It leaves the world and waits at a blank screen for {@value #REQUEST}; then it takes the classes that
 * changed (tools/hot/Hot.java), puts every driver back to how it was before it had run, and lets it start afresh in a new world, with
 * whatever options the request names. What a running game can't take it says ({@code RESTART}) and closes, and preview.py starts another.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class PreviewStay {
    static final boolean ON = System.getenv("HEROES_PREVIEW_STAY") != null;
    static final String REQUEST = "preview-request.txt", OPTIONS = "options-first.txt";
    private static final long IDLE = 30 * 60_000L;
    private static boolean noted;
    private static long since;

    private PreviewStay() {
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void tick(ClientTickEvent.Pre event) throws Exception {
        if (!ON) return;
        Minecraft mc = Minecraft.getInstance();
        Path game = mc.gameDirectory.toPath();
        if (!noted) {
            // The options every run begins with: drivers change the view distance, the clouds, the scale of the screens.
            noted = true;
            mc.options.save();
            Files.copy(game.resolve("options.txt"), game.resolve(OPTIONS), StandardCopyOption.REPLACE_EXISTING);
        }
        if (!PreviewQuiet.over) {
            since = 0;
            return;
        }
        if (since == 0) {
            since = System.currentTimeMillis();
            KeyMapping.releaseAll();
            TempestCamera.fix(null, null);
            if (mc.level != null) mc.level.disconnect();
            mc.disconnect(new GenericMessageScreen(Component.literal("Waiting for the next preview")));
            System.out.println("PREVIEW_STAY waiting");
        }
        Path request = game.resolve(REQUEST);
        if (Files.exists(request)) {
            List<String> lines = Files.readAllLines(request, StandardCharsets.UTF_8);
            Files.delete(request);
            begin(mc, game, lines);
        } else if (System.currentTimeMillis() - since > IDLE) {
            Runtime.getRuntime().halt(0);
        } else {
            Thread.sleep(120);
        }
    }

    /** The request: the folder the game runs from, the newly compiled one and the files that differ (as often as there are such folders), then the options. */
    private static void begin(Minecraft mc, Path game, List<String> lines) throws Exception {
        Class<?> hot = Class.forName("Hot", true, ClassLoader.getSystemClassLoader());
        int at = 0;
        for (; !lines.get(at).equals("options"); ) {
            Path running = Path.of(lines.get(at)), compiled = Path.of(lines.get(at + 1));
            int count = Integer.parseInt(lines.get(at + 2));
            List<String> files = lines.subList(at + 3, at + 3 + count);
            at += 3 + count;
            if (files.isEmpty()) continue;
            String said = (String) hot.getMethod("swap", Path.class, Path.class, List.class).invoke(null, running, compiled, files);
            System.out.println("PREVIEW_STAY " + files.size() + " changed class files: " + said);
            if (!said.startsWith("OK")) {
                stop(game, said);
                return;
            }
            for (String file : files)
                Files.copy(compiled.resolve(file), running.resolve(file), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
        }
        for (String key : System.getProperties().stringPropertyNames())
            if (key.startsWith("heroes.")) System.clearProperty(key);
        for (String option : lines.subList(at + 1, lines.size())) {
            int equals = option.indexOf('=');
            System.setProperty(option.substring(0, equals), option.substring(equals + 1));
        }
        String said;
        try {
            said = (String) hot.getMethod("again").invoke(null);
        } catch (java.lang.reflect.InvocationTargetException e) {
            e.getCause().printStackTrace();
            stop(game, "RESTART a driver could not start over: " + e.getCause());
            return;
        }
        System.out.println("PREVIEW_STAY drivers put back: " + said);
        Files.copy(game.resolve(OPTIONS), game.resolve("options.txt"), StandardCopyOption.REPLACE_EXISTING);
        mc.options.load();
        mc.options.hideGui = false;
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        mc.resizeDisplay();
        PreviewQuiet.again();
        mc.setScreen(new TitleScreen());
    }

    private static void stop(Path game, String said) throws IOException {
        Files.writeString(game.resolve(PreviewQuiet.RESULT), said + "\n");
        Runtime.getRuntime().halt(0);
    }
}
