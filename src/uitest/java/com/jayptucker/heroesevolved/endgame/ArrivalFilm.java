package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.DazeView;
import com.jayptucker.heroesevolved.client.hole.DriftFilm;
import com.jayptucker.heroesevolved.client.hole.HeldClient;
import com.jayptucker.heroesevolved.client.hole.LastCutClient;
import com.jayptucker.heroesevolved.client.newworld.LandfallClient;
import com.jayptucker.heroesevolved.client.newworld.LoadingFall;
import com.jayptucker.heroesevolved.client.newworld.ThroneFilm;
import com.jayptucker.heroesevolved.client.newworld.VolumeTitle;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.endgame.hole.BlackHole;
import com.jayptucker.heroesevolved.mixin.EndFightAccess;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.network.ClientScreenTintState;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.claire.ClaireHome;
import com.jayptucker.heroesevolved.story.claire.ClaireStory;
import com.jayptucker.heroesevolved.story.companion.PeterHome;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.time.TimeCrack;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * The whole way from the End into the new world, filmed in one go as a player sees it: Sylar's last line, the black hole
 * taking everyone, the island going in, adrift in space, the loading fall, the fall, the strike, the volume's title, the
 * First hearing of it, coming round, and on their feet. Nothing is staged after the first jump: every scene follows the one
 * before by itself, through the films' own lenses, with the screen as a player has it.
 *
 * <p>Both the game's threads read their time from {@link Util#timeSource}. While it films, that is the film's own clock: one
 * frame on ({@code -Pfps}, 30 of them a second) once the picture is taken <i>and</i> the server has done every tick due by
 * then. So a slow computer makes the same film as a fast one, only later: no tick is skipped, nothing steps.
 *
 * <p>Run: {@code ./gradlew runClient --init-script tools/arrival-film.init.gradle [-Psize=1280x720] [-Pfps=30]}. The frames are
 * {@code build/arrival-film/film/00001.jpg} on, and {@code marks.txt} there says at which frame each scene began. {@code -Plive=true -Psound=true
 * -Pwave=<file>} doesn't film: it plays at the game's own speed for a recording of its sound (OpenAL Soft's {@code wave} driver
 * writing to that file), and the last number of each mark is how many bytes of it there were.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class ArrivalFilm {
    static final int FPS = Integer.getInteger("heroes.preview.fps", 30), EVERY = Integer.getInteger("heroes.preview.every", 1);
    static final boolean LIVE = Boolean.getBoolean("heroes.preview.live");
    /** How long it goes on once they are on their feet, in seconds; and how long a frame waits for what is being built round them, in ms. */
    private static final int STANDING = 9, BUILD_MOST = Integer.getInteger("heroes.preview.settle", 250);
    /** Given up on after this many seconds of film. */
    private static final int LONGEST = 420;

    private static boolean started, jumped, clocked, rolling, done;
    private static int startup, age, frames, filmed, up = -1;
    /** The film's clock, in nanoseconds: the game's time while it rolls. */
    private static volatile long film;
    private static long rolledAt, looked;
    /** Where the computer's sound goes in a live run ({@code [wave] file} of OpenAL Soft's own settings): how much of it there is at each mark. */
    private static final String WAVE = System.getProperty("heroes.preview.wave", "");
    private static String scene = "";
    private static final StringBuilder MARKS = new StringBuilder();
    private static final ExecutorService WRITER = Executors.newFixedThreadPool(2, r -> { var t = new Thread(r, "film writer"); t.setDaemon(true); return t; });
    private static final Semaphore WAITING = new Semaphore(6);

    private static void server(Consumer<ServerPlayer> task) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        mc.getSingleplayerServer().execute(() -> PreviewQuiet.guard("arrival", () -> task.accept(mc.getSingleplayerServer().getPlayerList().getPlayer(id))));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("heroes.preview.arrival")) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(Integer.getInteger("heroes.preview.view", 12));
            mc.options.guiScale().set(0);
            mc.options.fov().set(70);
            mc.resizeDisplay();
            mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(LIVE ? 1D : 0D);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_ANNOUNCE_ADVANCEMENTS).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Arrival-" + System.currentTimeMillis(),
                    new LevelSettings("Arrival Film", GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(Long.getLong("heroes.preview.seed", 73), true, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null || done) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        age++;
        mc.getToasts().clear();
        if (!rolling && age % 20 == 0) ClientScreenTintState.clear();
        if (age == 104) server(PrologueService::skip);
        if (age == 110) server(ArrivalFilm::stage);
        if (age == 170) server(p -> PreviewQuiet.report("ARRIVAL_CAST " + PeterHome.summon(p) + " " + ClaireHome.summon(p)));
        // The server has fallen behind making the world, and would race through what follows to make it up: it is let off that first.
        if (age == 190) server(p -> level(p.getServer()));
        if (age == 200 && !LIVE) clock();
        if (age == 230) server(p -> PreviewQuiet.report("ARRIVAL_CUT " + EndBattle.operatorStart(p, 8)));
        var cut = LastCutClient.cut();
        if (age > 230 && !jumped) {
            if (cut != null && LastCutClient.t(0) >= 12) {
                jumped = true;
                server(p -> PreviewQuiet.report("ARRIVAL_LAST_LINE " + EndBattle.operatorStart(p, 9)));
            } else if (age > 800) { PreviewQuiet.report("ARRIVAL FAIL the last cut never began"); PreviewQuiet.quit(); done = true; }
        }
        // Rolling from his last line.
        if (jumped && !rolling && cut != null && LastCutClient.t(0) >= cut.after()) {
            rolling = true;
            mc.gui.getChat().clearMessages(true);
            mc.options.hideGui = false;
            rolledAt = Util.getNanos();
        }
        if (rolling) mark(now(mc, cut));
    }

    /** From here the game's time is the film's. */
    static void clock() {
        clocked = true;
        film = Util.getNanos();
        Util.timeSource = () -> film;
        ClientArmPoseState.clock(() -> film / 1_000_000);
    }

    /** The server's next tick is due now, not when it fell behind (this driver only). */
    static void level(net.minecraft.server.MinecraftServer server) {
        try {
            var next = net.minecraft.server.MinecraftServer.class.getDeclaredField("nextTickTimeNanos");
            next.setAccessible(true);
            next.setLong(server, Util.getNanos());
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    /** Which scene is on this player's screen. */
    private static String now(Minecraft mc, com.jayptucker.heroesevolved.network.LastCutPayload cut) {
        if (DriftFilm.playing()) return "space";
        if (ThroneFilm.playing()) return "throne";
        if (VolumeTitle.on()) return "title";
        if (DazeView.active()) return "waking";
        if (LandfallClient.on()) return LoadingFall.on() ? "loading" : LandfallClient.eyes(0) >= 0 ? "eyes" : LandfallClient.falling() ? "falling"
                : LandfallClient.filming() ? "strike" : "up";
        if (HeldClient.held()) return "inside";
        if (cut != null && !scene.equals("inside") && (scene.isEmpty() || scene.startsWith("hole") || scene.equals("last line"))) {
            float t = LastCutClient.t(0);
            return t >= cut.players() ? "hole takes them" : t >= cut.open() ? "hole" : "last line";
        }
        return scene.equals("waking") ? "up" : scene;
    }

    private static double seconds() { return (Util.getNanos() - rolledAt) / 1e9; }

    private static void mark(String now) {
        if (!now.equals(scene)) {
            scene = now;
            MARKS.append(String.format(Locale.ROOT, "%.3f\t%d\t%s\t%d%n", seconds(), frames + 1, now, heard()));
            PreviewQuiet.report(String.format(Locale.ROOT, "ARRIVAL_SCENE %s at %.1f s, frame %d", now, seconds(), frames + 1));
            write();
        }
        if (now.equals("up") && up < 0) up = age;
        if (up >= 0 && age - up >= STANDING * 20 || seconds() > LONGEST) {
            done = true;
            if (up < 0) PreviewQuiet.report("ARRIVAL FAIL they never got to their feet: still " + scene);
            for (String must : List.of("hole", "inside", "space", "loading", "falling", "title", "throne", "waking", "up"))
                PreviewQuiet.check("ARRIVAL_" + must.toUpperCase(Locale.ROOT), MARKS.toString().contains("\t" + must + "\t"), "they saw it");
            written();
            MARKS.append(String.format(Locale.ROOT, "%.3f\t%d\tend\t%d%n", seconds(), frames, heard()));
            write();
            Util.timeSource = System::nanoTime;
            PreviewQuiet.quit();
        }
    }

    /** Every frame taken is on the disk. */
    static void written() {
        WRITER.shutdown();
        try { WRITER.awaitTermination(60, TimeUnit.SECONDS); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
    }

    static long heard() { return WAVE.isEmpty() ? 0 : Path.of(WAVE).toFile().length(); }

    static Path folder() { return Minecraft.getInstance().gameDirectory.toPath().resolve("film"); }

    private static void write() {
        try { Files.createDirectories(folder()); Files.writeString(folder().resolve("marks.txt"), MARKS); }
        catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
    }

    /** The picture is taken, and the film goes on a frame once the server is up to it. */
    @SubscribeEvent
    public static void frame(RenderFrameEvent.Post event) {
        if (done || !rolling && !clocked) return;
        var mc = Minecraft.getInstance();
        if (LIVE) {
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
            catch (Exception e) { PreviewQuiet.report("ARRIVAL FAIL the server never caught up at frame " + frames + ": " + e); break; }
        }
        // A player's own computer has the land round them built long before this one: give it the time.
        var sections = mc.level == null ? null : mc.levelRenderer.getSectionRenderDispatcher();
        while (sections != null && !sections.isQueueEmpty() && System.nanoTime() - began < BUILD_MOST * 1_000_000L)
            try { Thread.sleep(5); } catch (InterruptedException e) { Thread.currentThread().interrupt(); break; }
        film += 1_000_000_000L / FPS;
        if (frames % 150 == 149) System.out.println("ARRIVAL_PACE frame " + frames + " " + scene + " at " + System.currentTimeMillis() / 1000);
    }

    private static void shoot(Minecraft mc) {
        int number = ++filmed;
        shoot(mc, String.format(Locale.ROOT, "%05d.jpg", number), String.format(Locale.ROOT, "%05d-%s.png", number, scene.replace(' ', '-')));
    }

    /** What is on the screen, to {@code name} in the film's folder (and one in ten seconds of it as {@code audit}, a still). */
    static void shoot(Minecraft mc, String name, String audit) {
        Path to = folder().resolve(name);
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
            } catch (Exception e) { PreviewQuiet.report("ARRIVAL FAIL frame " + name + " was not written: " + e); }
            finally { WAITING.release(); }
        });
    }

    /** The End with Sylar on his last hit by the middle of the island, and them in front of him in iron, Hiro's sword in hand. */
    static void stage(ServerPlayer p) {
        var server = p.getServer();
        CryoChamberService.release(p);
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.TIME_MANIPULATION_ID));
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.TIME_MANIPULATION_ID));
        PlayerProgressionService.setPowerLevel(p, 20);
        com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
        EndBattle.reset(server, false);
        BlackHole.reset(server);
        TimeCrack.mend(server);
        PeterHome.reset(server);
        ClaireStory.reset(server);
        ClaireStory.storyDone(server);
        p.removeAllEffects();
        p.getInventory().clearContent();
        p.getInventory().add(new ItemStack(ModItems.HIRO_SWORD.get()));
        var pack = List.of(Items.DIAMOND_PICKAXE, Items.BREAD, Items.TORCH, Items.GOLDEN_APPLE, Items.ENDER_PEARL, Items.ARROW, Items.BOW, Items.COOKED_BEEF);
        for (int i = 0; i < pack.size(); i++) p.getInventory().setItem(i + 1, new ItemStack(pack.get(i), pack.get(i).getDefaultMaxStackSize() > 1 ? 16 : 1));
        p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
        p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.IRON_LEGGINGS));
        p.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.IRON_BOOTS));
        var end = server.getLevel(Level.END);
        EndScenery.hold(end);
        p.teleportTo(end, 17, 72, 21, 0, 0);
        var fight = end.getDragonFight();
        var access = (EndFightAccess) fight;
        access.heroes$needsScan(false);
        access.heroes$dragonKilled(false);
        for (Entity e : java.util.stream.StreamSupport.stream(end.getAllEntities().spliterator(), false).toList()) if (e instanceof EnderDragon) e.discard();
        EnderDragon dragon = EntityType.ENDER_DRAGON.create(end);
        dragon.setPos(.5, 89, .5);
        dragon.setDragonFight(fight);
        access.heroes$dragonUUID(dragon.getUUID());
        end.addFreshEntity(dragon);
        var battle = EndBattle.begin(dragon, List.of(p));
        battle.still(true);
        battle.unmasked(new Vec3(0, 64, 0));
        battle.beginSylar();
        battle.holdOff(10000);
        battle.sylar.setPos(.5, battle.seal == null ? 66 : battle.seal.ground(.5, 12), 12);
        p.teleportTo(end, 6, battle.seal == null ? 66 : battle.seal.ground(6, 20), 20, 0, 0);
        p.getAbilities().invulnerable = true;
        p.onUpdateAbilities();
    }
}
