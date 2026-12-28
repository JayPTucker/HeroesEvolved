package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.hole.RevealFilm;
import com.jayptucker.heroesevolved.network.ClientScreenTintState;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.claire.ClaireHome;
import com.jayptucker.heroesevolved.story.companion.CompanionEntity;
import com.jayptucker.heroesevolved.story.companion.PeterHome;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.uitest.FilmRoll;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.item.ItemStack;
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

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TreeSet;
import java.util.function.Consumer;

/**
 * The Dragon's fall and Sylar's reveal, filmed in the real game out of a real End fight (endgame/Reveal, client/hole/RevealFilm), on the
 * film's own clock ({@link FilmRoll}): the Dragon is beaten with the party in front of it, and all the rest is the fight's own.
 *
 * <p>Run: {@code ./gradlew runClient --init-script tools/reveal-film.init.gradle}. {@code -Pat=20,110,300-500/20} takes only those ticks of the
 * film ({@link RevealGeometry}; {@code r00110.jpg}), {@code -Pfrom=0 -Pto=2000} every frame between, {@code -Pfps}. {@code -Pask=<file>}: it stays open, and
 * plays it again for whatever ticks are written to that file, until it says {@code quit}. {@code -Pfriends=3} is how many others there are (stand-ins
 * the server doesn't tick), {@code -Pcast=none} leaves Peter and Claire at home, {@code -Pcharged=true} has them come in charged suits, and
 * {@code -Pskip=400} has whoever is watching see enough of it at that tick. {@code -Plive=true -Psound=true -Pwave=<file>} records its sound.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class RevealShoot {
    private static final boolean ON = Boolean.getBoolean("heroes.preview.reveal"), COMPANY = !"none".equals(System.getProperty("heroes.preview.cast")), SUITS = Boolean.getBoolean("heroes.preview.charged");
    private static final float FROM = Float.parseFloat(System.getProperty("heroes.preview.from", "0")), TO = Float.parseFloat(System.getProperty("heroes.preview.to", "4000"));
    private static final int SKIP = Integer.getInteger("heroes.preview.skip", -1);
    private static final ResourceLocation[] POWERS = {ModAbilities.CRYOKINESIS_ID, ModAbilities.SUPERSPEED_ID, ModAbilities.FLIGHT_ID, ModAbilities.TELEKINESIS_ID, ModAbilities.PYROKINESIS_ID};
    private static final TreeSet<Float> AT = new TreeSet<>();
    private static final List<ServerPlayer> FRIENDS = new ArrayList<>();
    private static boolean started, seen, done, skipped, some;
    private static int startup, age, play = -1, filmed, over;
    private static float last = -1, marked = -1000;

    private static void server(Consumer<ServerPlayer> task) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        mc.getSingleplayerServer().execute(() -> PreviewQuiet.guard("reveal", () -> task.accept(mc.getSingleplayerServer().getPlayerList().getPlayer(id))));
    }
    private static void ask(String what) {
        for (String each : what.trim().split("[,\\s]+")) {
            if (each.isEmpty()) continue;
            String[] range = each.split("[-/]");
            float from = Float.parseFloat(range[0]), to = range.length > 1 ? Float.parseFloat(range[1]) : from, step = range.length > 2 ? Float.parseFloat(range[2]) : 20;
            for (float t = from; t <= to; t += step) AT.add(t);
        }
        some = !AT.isEmpty();
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!ON) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            ask(System.getProperty("heroes.preview.at", ""));
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(Integer.getInteger("heroes.preview.view", 10));
            mc.options.guiScale().set(0);
            mc.options.fov().set(70);
            mc.resizeDisplay();
            mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(FilmRoll.LIVE ? 1D : 0D);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_ANNOUNCE_ADVANCEMENTS).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Reveal-" + System.currentTimeMillis(),
                    new LevelSettings("Reveal Film", GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(Long.getLong("heroes.preview.seed", 73), false, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null || done) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        age++;
        mc.getToasts().clear();
        if (age % 20 == 0) ClientScreenTintState.clear();
        if (age == 100) server(PrologueService::skip);
        if (age == 150) server(p -> FilmRoll.level(p.getServer()));
        if (age == 160 && !FilmRoll.LIVE) FilmRoll.clock();
        if (age == 170) play = 0;
        if (play < 0) return;
        play++;
        if (play == 1) server(RevealShoot::stage);
        if (play == 40) server(RevealShoot::cast);
        // (Staging begins his fight, change and all: none of its drawing is to be in this.)
        if (play == 58) com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.clear();
        if (play == 60) { server(p -> FRIENDS.forEach(EndingFilm::shown)); mc.gui.getChat().clearMessages(true); }
        if (play == 70) server(p -> PreviewQuiet.report("REVEAL_BEGINS " + EndBattle.operatorStart(p, 4)));
        if (play == 400 && !seen) { PreviewQuiet.report("REVEAL FAIL it never began"); PreviewQuiet.quit(); done = true; }
        float t = RevealFilm.t(0);
        if (SKIP >= 0 && t >= SKIP && !skipped) { skipped = true; net.neoforged.neoforge.network.PacketDistributor.sendToServer(com.jayptucker.heroesevolved.network.PlungeSeenPayload.INSTANCE); }
        if (seen && t < 0 && over++ == 40) server(p -> PreviewQuiet.report("REVEAL_AFTER " + EndBattle.status(p.getServer())));
        if (over > 0 && over < 46) over++;
        // It stays, for more of it.
        String file = System.getProperty("heroes.preview.ask", "");
        if (over < 46 || file.isEmpty() && !AT.isEmpty() && play < 4000) { if (over < 46) return; }
        if (file.isEmpty()) { end(mc); return; }
        try {
            Path asked = Path.of(file);
            if (!Files.exists(asked)) return;
            String what = Files.readString(asked);
            Files.delete(asked);
            if (what.contains("quit")) { end(mc); return; }
            AT.clear();
            ask(what);
            seen = skipped = false;
            over = 0;
            last = -1;
            play = 0;
        } catch (java.io.IOException | RuntimeException e) { PreviewQuiet.report("REVEAL WARN " + e); }
    }

    /** The End fight with the Dragon in it, and nobody moving. */
    private static void stage(ServerPlayer p) {
        ArrivalFilm.stage(p);
        var server = p.getServer();
        for (ServerPlayer q : FRIENDS) q.discard();
        FRIENDS.clear();
        EndBattle.reset(server, false);
        // (Another driver in the same kept game may have switched it off.)
        com.jayptucker.heroesevolved.cutscene.CutsceneSettings.set(com.jayptucker.heroesevolved.cutscene.Cutscene.REVEAL, true);
        var end = server.getLevel(Level.END);
        for (Entity e : java.util.stream.StreamSupport.stream(end.getAllEntities().spliterator(), false).toList()) if (e instanceof EnderDragon || e instanceof CompanionEntity) e.discard();
        var fight = end.getDragonFight();
        var access = (com.jayptucker.heroesevolved.mixin.EndFightAccess) fight;
        access.heroes$needsScan(false);
        access.heroes$dragonKilled(false);
        EnderDragon dragon = EntityType.ENDER_DRAGON.create(end);
        dragon.setPos(20, 84, 26);
        dragon.setDragonFight(fight);
        access.heroes$dragonUUID(dragon.getUUID());
        end.addFreshEntity(dragon);
        p.getInventory().setItem(0, new ItemStack(ModItems.HIRO_SWORD.get()));
        p.teleportTo(end, 22, EndGeometry.waveHeight(end, 22, 20, 64), 20, 0, 0);
        EndBattle.begin(dragon, List.of(p)).still(true);
    }
    private static void cast(ServerPlayer p) {
        var e = EndBattle.current();
        for (int i = 0; i < Integer.getInteger("heroes.preview.friends", 3); i++) {
            ServerPlayer q = ReckoningPreview.friend(p, SpentPreview.NAMES[i], POWERS[i]);
            q.moveTo(p.getX() + 2 + 1.5 * i, p.getY(), p.getZ() - 1, 0, 0);
            q.setItemSlot(EquipmentSlot.CHEST, new ItemStack(SpentPreview.WORN[i][0]));
            q.setItemSlot(EquipmentSlot.LEGS, new ItemStack(SpentPreview.WORN[i][1]));
            PlayerProgressionService.setPowerLevel(q, 20);
            e.join(q);
            FRIENDS.add(q);
        }
        if (SUITS) {
            List<ServerPlayer> all = new ArrayList<>(FRIENDS);
            all.add(p);
            for (ServerPlayer q : all) q.setItemSlot(EquipmentSlot.CHEST, InheritancePreview.charged());
        }
        if (COMPANY) PreviewQuiet.report("REVEAL_CAST " + PeterHome.summon(p) + " " + ClaireHome.summon(p));
        else for (var c : e.level.getEntitiesOfClass(CompanionEntity.class, p.getBoundingBox().inflate(160))) c.discard();
    }

    @SubscribeEvent
    public static void frame(RenderFrameEvent.Post event) {
        if (!ON || !started || done) return;
        var mc = Minecraft.getInstance();
        float t = RevealFilm.t(mc.getTimer().getGameTimeDeltaPartialTick(true));
        if (t >= 0) {
            seen = true;
            if (FilmRoll.LIVE) {
                if (t >= FROM && t >= marked + 8) { marked = t; mark(t); }
            } else if (some) {
                if (!AT.isEmpty() && t >= AT.first()) {
                    float at = AT.pollFirst();
                    while (!AT.isEmpty() && t >= AT.first()) AT.pollFirst();
                    FilmRoll.shoot(mc, String.format(Locale.ROOT, "r%05d.jpg", Math.round(at)), "still.png");
                }
            } else if (t >= FROM && t <= TO) { if (filmed == 0) mark(t); FilmRoll.shoot(mc, String.format(Locale.ROOT, "%05d.jpg", ++filmed), "still.png"); }
            last = t;
        } else if (seen && last >= 0 && !FilmRoll.LIVE && TO > 3000 && over > 0 && over < 30 && !some) FilmRoll.shoot(mc, String.format(Locale.ROOT, "%05d.jpg", ++filmed), "still.png");
        FilmRoll.frame();
    }

    private static final StringBuilder MARKS = new StringBuilder();
    /** How far into the film, at which frame, and how much sound there was by then. */
    private static void mark(float t) { MARKS.append(String.format(Locale.ROOT, "%.3f\t%d\t%d%n", t, filmed + 1, FilmRoll.heard())); }

    private static void end(Minecraft mc) {
        done = true;
        mark(last);
        FilmRoll.written();
        try { Files.createDirectories(FilmRoll.folder()); Files.writeString(FilmRoll.folder().resolve("marks.txt"), MARKS); }
        catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
        // (The run's own audit wants a photograph.)
        try (var shot = net.minecraft.client.Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            var still = mc.gameDirectory.toPath().resolve("screenshots").resolve("last.png");
            Files.createDirectories(still.getParent());
            shot.writeToFile(still);
        } catch (java.io.IOException e) { throw new java.io.UncheckedIOException(e); }
        net.minecraft.Util.timeSource = System::nanoTime;
        PreviewQuiet.quit();
    }
}
