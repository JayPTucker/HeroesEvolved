package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;

/**
 * A long scene filmed in one go as a player sees it, frame by frame ({@code endgame/ArrivalFilm}, {@code endgame/EndingFilm}, {@code town/FirstTownPreview}).
 *
 * <p>Both the game's threads read their time from {@link Util#timeSource}. While it films, that is the film's own clock: one
 * frame on ({@code -Pfps}, 30 of them a second) once the picture is taken <i>and</i> the server has done every tick due by
 * then. So a slow computer makes the same film as a fast one, only later: no tick is skipped, nothing steps.
 *
 * <p>The frames are {@code film/00001.jpg} on in the run's folder, and {@code marks.txt} there says at which frame each scene
 * began. {@code -Plive=true -Psound=true -Pwave=<file>} doesn't film: it plays at the game's own speed for a recording of its
 * sound (OpenAL Soft's {@code wave} driver writing to that file), and the last number of each mark is how many bytes of it there were.
 *
 * <p>A driver calls {@link #clock} (after {@link #level} on the server's thread), {@link #roll} where the film begins,
 * {@link #mark} every tick with the scene on the screen, {@link #frame} after every frame, and {@link #cut} at the end.
 */
public final class FilmRoll {
    public static final int FPS = Integer.getInteger("heroes.preview.fps", 30);
    public static final boolean LIVE = Boolean.getBoolean("heroes.preview.live");
    private static final int EVERY = Integer.getInteger("heroes.preview.every", 1);
    /** How long a frame waits for what is being built round them, in ms. */
    private static final int BUILD_MOST = Integer.getInteger("heroes.preview.settle", 250);
    /** Where the computer's sound goes in a live run ({@code [wave] file} of OpenAL Soft's own settings): how much of it there is at each mark. */
    static final String WAVE = System.getProperty("heroes.preview.wave", "");

    private static boolean clocked, rolling, done;
    private static int frames, filmed;
    /** The film's clock, in nanoseconds: the game's time while it rolls. */
    private static volatile long film;
    private static long rolledAt, looked, ticked = -1;
    /** The server's thread, and when the tick it is in began by the computer's clock (0 between them). */
    private static volatile Thread server;
    private static volatile long served;
    private static String name = "FILM", scene = "";
    private static final StringBuilder MARKS = new StringBuilder();
    private static final ExecutorService WRITER = Executors.newFixedThreadPool(2, r -> { var t = new Thread(r, "film writer"); t.setDaemon(true); return t; });
    private static final Semaphore WAITING = new Semaphore(6);

    private FilmRoll() {}

    /** From here the game's time is the film's (not in a live run). */
    public static void clock() {
        if (LIVE) return;
        clocked = true;
        film = Util.getNanos();
        // (Inside a tick the server's own time runs on: it goes on unloading land for as long as it "has time", which with a
        // clock that stands still is for ever.)
        Util.timeSource = () -> { long from = served; return from != 0 && Thread.currentThread() == server ? film + System.nanoTime() - from : film; };
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Pre.class, e -> { server = Thread.currentThread(); served = System.nanoTime(); });
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> served = 0);
        ClientArmPoseState.clock(() -> film / 1_000_000);
    }

    /** On the server's thread: its next tick is due now, not when it fell behind making the world, which it would race to make up. */
    public static void level(net.minecraft.server.MinecraftServer server) {
        try {
            var next = net.minecraft.server.MinecraftServer.class.getDeclaredField("nextTickTimeNanos");
            next.setAccessible(true);
            next.setLong(server, Util.getNanos());
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    /** The film begins; {@code called} leads every line it reports. */
    public static void roll(String called) {
        name = called;
        rolling = true;
        rolledAt = Util.getNanos();
    }

    public static boolean rolling() { return rolling && !done; }
    public static String scene() { return scene; }
    /** The last frame taken. */
    static int taken() { return frames; }
    public static double seconds() { return (Util.getNanos() - rolledAt) / 1e9; }
    /** Whether {@code scene} was ever on the screen. */
    public static boolean seen(String scene) { return MARKS.toString().contains("\t" + scene + "\t"); }

    /** This is the scene on the screen now. */
    public static void mark(String now) {
        if (now.equals(scene)) return;
        scene = now;
        note(now, frames + 1);
        PreviewQuiet.report(String.format(Locale.ROOT, "%s_SCENE %s at %.1f s, frame %d", name, now, seconds(), frames + 1));
    }

    /** It is over: every frame is on the disk when this returns, and the game's time is its own again. */
    public static void cut() {
        done = true;
        written();
        note("end", frames);
        Util.timeSource = System::nanoTime;
    }

    /** Every frame taken is on the disk; no more can be. */
    public static void written() {
        WRITER.shutdown();
        try { WRITER.awaitTermination(60, TimeUnit.SECONDS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    private static void note(String what, int frame) {
        MARKS.append(String.format(Locale.ROOT, "%.3f\t%d\t%s\t%d%n", seconds(), frame, what, heard()));
        try { Files.createDirectories(folder()); Files.writeString(folder().resolve("marks.txt"), MARKS); }
        catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
    }

    /** How many bytes of the computer's sound are written by now. */
    public static long heard() { return WAVE.isEmpty() ? 0 : Path.of(WAVE).toFile().length(); }

    public static Path folder() { return Minecraft.getInstance().gameDirectory.toPath().resolve("film"); }

    /**
     * The picture is taken, and the film goes on a frame once the server is up to it. Every driver is loaded in every run, so each
     * calls this only in its own: two of them calling it took every picture twice, and a film of 30 a second showed 15.
     */
    public static void frame() {
        if (done || !rolling && !clocked) return;
        var mc = Minecraft.getInstance();
        if (LIVE) {
            // (How much sound there is at every tick: a run that stalls goes on being recorded, and is cut to the picture by these.)
            if (!WAVE.isEmpty() && mc.level != null && mc.level.getGameTime() != ticked) {
                ticked = mc.level.getGameTime();
                PreviewQuiet.report(String.format(Locale.ROOT, "%s_SOUND %s %d %d", name, scene, ticked, heard()));
            }
            // (A look at it twice a second, for whoever checks the run.)
            if (System.nanoTime() - looked > 500_000_000L) { looked = System.nanoTime(); frames++; shoot(mc); }
            return;
        }
        if (rolling && ++frames % EVERY == 0) shoot(mc);
        // Every tick due by now is done, and what it said is on its way here.
        var server = mc.getSingleplayerServer();
        long began = System.nanoTime();
        while (server != null && server.isRunning() && System.nanoTime() - began < 180_000_000_000L) {
            try { if (server.submit(() -> server.getNextTickTime() > film).get(180, TimeUnit.SECONDS)) break; Thread.sleep(1); }
            catch (Exception e) { PreviewQuiet.report(name + " FAIL the server never caught up at frame " + frames + ": " + e); break; }
        }
        // A player's own computer has the land round them built long before this one: give it the time.
        var sections = mc.level == null ? null : mc.levelRenderer.getSectionRenderDispatcher();
        while (sections != null && !sections.isQueueEmpty() && System.nanoTime() - began < BUILD_MOST * 1_000_000L)
            try { Thread.sleep(5); } catch (InterruptedException e) { Thread.currentThread().interrupt(); break; }
        film += 1_000_000_000L / FPS;
        if (frames % 150 == 149) System.out.println(name + "_PACE frame " + frames + " " + scene + " at " + System.currentTimeMillis() / 1000);
    }

    private static void shoot(Minecraft mc) {
        int number = ++filmed;
        shoot(mc, String.format(Locale.ROOT, "%05d.jpg", number), String.format(Locale.ROOT, "%05d-%s.png", number, scene.replace(' ', '-')));
    }

    /** What is on the screen, to {@code called} in the film's folder (and one in ten seconds of it as {@code audit}, a still). */
    public static void shoot(Minecraft mc, String called, String audit) {
        Path to = folder().resolve(called);
        var shot = Screenshot.takeScreenshot(mc.getMainRenderTarget());
        // One still a scene for the run's own audit.
        if (frames % (FPS * 10) == 0) try {
            Path still = mc.gameDirectory.toPath().resolve("screenshots").resolve(audit);
            Files.createDirectories(still.getParent());
            shot.writeToFile(still);
        } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
        WAITING.acquireUninterruptibly();
        WRITER.execute(() -> {
            try (shot) {
                int w = shot.getWidth(), h = shot.getHeight();
                int[] abgr = shot.getPixelsRGBA();
                var image = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
                for (int i = 0; i < abgr.length; i++) { int c = abgr[i]; abgr[i] = (c & 255) << 16 | c & 0xFF00 | c >> 16 & 255; }
                image.setRGB(0, 0, w, h, abgr, 0, w);
                Files.createDirectories(to.getParent());
                var writer = javax.imageio.ImageIO.getImageWritersByFormatName("jpg").next();
                var how = writer.getDefaultWriteParam();
                how.setCompressionMode(javax.imageio.ImageWriteParam.MODE_EXPLICIT);
                how.setCompressionQuality(.95F);
                try (var out = javax.imageio.ImageIO.createImageOutputStream(Files.newOutputStream(to))) {
                    writer.setOutput(out);
                    writer.write(null, new javax.imageio.IIOImage(image, null, null), how);
                }
                writer.dispose();
            } catch (Exception e) { PreviewQuiet.report(name + " FAIL frame " + called + " was not written: " + e); }
            finally { WAITING.release(); }
        });
    }
}
