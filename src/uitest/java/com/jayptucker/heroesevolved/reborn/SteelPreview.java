package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.client.reborn.GirdersFilm;
import com.jayptucker.heroesevolved.client.reborn.SteelFilm;
import com.jayptucker.heroesevolved.network.GirdersPayload;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.story.actor.StoryActorEntity;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.structure.Blueprint;
import com.jayptucker.heroesevolved.town.PictureHouse;
import com.jayptucker.heroesevolved.uitest.FilmRoll;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import com.jayptucker.heroesevolved.worldwalking.WorldwalkingPreviewLink;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * The steel comes out ({@code client/reborn/SteelFilm}) at any tick of it, on a bench: a flat world with Guynorman's house on it and four of them in his kitchen
 * ({@code tools/steel-film.init.gradle}). Each picture is of the film itself, begun {@link #LEAD} ticks before.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class SteelPreview {
    private static final int LEAD = 3;
    private static final ResourceLocation[] POWERS = {NewPowers.WORLDWALKING, NewPowers.AURORA, NewPowers.SUNBORN, NewPowers.REDSHIFT};
    private static final ArrayDeque<Integer> SHOTS = new ArrayDeque<>();
    private static final List<ServerPlayer> ROUND = new ArrayList<>();
    private static PictureHouse.Spot lab;
    private static boolean started, ended, scanned;
    private static int ticks, age, taken;
    private static volatile int state;
    /** The tick being photographed (-1: none), and the level's tick the film began on for it. */
    private static int at = -1;
    private static long began;

    /** All of it in one go, as the story plays it ({@link Splinter#play}), with whoever is at this screen one of those round the table; and his question after it. */
    private static final boolean WHOLE = Boolean.getBoolean("heroes.preview.steelfilm.whole");
    /** How much of his question is filmed, in ticks. */
    private static final int AFTER = 70;
    private static volatile boolean asks;
    private static int since;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.steelfilm"); }
    private static void ask(String what) {
        for (String each : what.trim().split("[,\\s]+")) {
            if (each.isEmpty()) continue;
            String[] range = each.split("[-/]");
            int from = Integer.parseInt(range[0]), to = range.length > 1 ? Integer.parseInt(range[1]) : from, step = range.length > 2 ? Integer.parseInt(range[2]) : 20;
            for (int t = from; t <= to; t += step) SHOTS.add(t);
        }
    }

    private static void setUp(MinecraftServer server, UUID id) {
        ServerLevel level = server.overworld();
        level.setDayTime(Long.getLong("heroes.preview.steelfilm.time", 4_000));
        lab = new PictureHouse.Spot(new BlockPos(400, -61, 0), Rotation.values()[Integer.getInteger("heroes.preview.steelfilm.turn", 0)]);
        Blueprint.load("town/landmarks/lab").place(level, lab.origin(), lab.turn());
        ServerPlayer you = server.getPlayerList().getPlayer(id);
        com.jayptucker.heroesevolved.story.prologue.PrologueService.skip(you);
        com.jayptucker.heroesevolved.story.bunker.CryoChamberService.release(you);
        you.setGameMode(GameType.SPECTATOR);
        var above = lab.at(8, 14, 22);
        you.teleportTo(level, above.x, above.y, above.z, 0, 60);
        String[] names = {"one", "two", "three", "four"};
        long[] looks = {12, 5, 3, 8};
        for (int i = 0; i < Math.min(4, Integer.getInteger("heroes.preview.steelfilm.round", 4)); i++) {
            var in = SteelGeometry.stands(i);
            if (WHOLE && i == 3) { you.setGameMode(GameType.ADVENTURE); ROUND.add(you); continue; }
            ROUND.add(WorldwalkingPreviewLink.other(level, lab.at(in.x, in.y, in.z), 0, names[i], POWERS[i], new UUID(0x5a5aL * (i + 3), looks[i] * 0x9E3779B97F4A7C15L)));
        }
    }

    private static void whole(MinecraftServer server) {
        ServerLevel level = server.overworld();
        var table = lab.at(7.5, 3, 25.5);
        StoryActorEntity guy = StoryActorEntity.spawn(level, StoryActorEntity.Role.GUYNORMAN, lab.at(SteelGeometry.GUYS.x, SteelGeometry.FLOOR, 26.5), 0, "steel_film"),
                lily = StoryActorEntity.spawn(level, StoryActorEntity.Role.LILY, lab.at(9.5, SteelGeometry.FLOOR, 23), 0, "steel_film");
        ServerPlayer hurt = ROUND.getFirst();
        Splinter.play(level, lab, ROUND, hurt, guy, lily, () -> {
            asks = true;
            Dialogue.group(hurt, ROUND, guy, guy.speakerName(), guy.voice(), KitchenTable.asks(new Dialogue.Script(), level, table, guy, lily, hurt, hurt), null);
        });
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.gamma().set(.5);
            mc.options.renderDistance().set(Integer.getInteger("heroes.preview.distance", 5));
            mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(FilmRoll.LIVE ? 1D : 0D);
            ask(System.getProperty("heroes.preview.steelfilm.shots", ""));
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Steelfilm-" + System.currentTimeMillis(),
                    new LevelSettings("The kitchen", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT), new WorldOptions(5L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null || ended) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        mc.getToasts().clear();
        var server = mc.getSingleplayerServer();
        UUID id = mc.player.getUUID();
        age++;
        if (age == 40) server.execute(() -> { setUp(server, id); state = 1; });
        if (state == 1 && age > 160 && !(WHOLE && FilmRoll.LIVE)) { state = 2; FilmRoll.clock(); server.execute(() -> { FilmRoll.level(server); state = 3; }); }
        if (WHOLE) {
            if (state == 3 || state == 1 && FilmRoll.LIVE && age > 160) { state = 4; server.execute(() -> whole(server)); }
            if (state == 4 && SteelFilm.playing()) { state = 5; FilmRoll.roll("STEELFILM"); FilmRoll.mark("film"); }
            if (state == 5 && asks) { FilmRoll.mark("asks"); if (++since > AFTER) { ended = true; FilmRoll.cut(); System.out.println("STEELFILM done"); PreviewQuiet.quit(); } }
            return;
        }
        if (state == 3) { state = 4; PreviewQuiet.numbersOnly(); FilmRoll.roll("STEELFILM"); FilmRoll.mark("bench"); }
        if (state == 4 && at < 0) next(mc);
    }
    private static void next(Minecraft mc) {
        String file = System.getProperty("heroes.preview.steelfilm.ask", "");
        if (SHOTS.isEmpty() && !file.isEmpty()) try {
            Path asked = Path.of(file);
            if (!Files.exists(asked)) return;
            String what = Files.readString(asked);
            Files.delete(asked);
            if (!what.contains("quit")) { ask(what); return; }
        } catch (IOException | RuntimeException error) { PreviewQuiet.report("STEELFILM WARN " + error); return; }
        if (SHOTS.isEmpty()) { ended = true; FilmRoll.cut(); System.out.println("STEELFILM done"); PreviewQuiet.quit(); return; }
        at = SHOTS.poll();
        began = mc.level.getGameTime() + LEAD - at;
        GirdersFilm.told(GirdersPayload.steel(began, lab, -1, -1, ROUND.stream().map(ServerPlayer::getId).toList()));
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (!on() || state < 2) return;
        var mc = Minecraft.getInstance();
        if (at >= 0 && mc.level != null && mc.level.getGameTime() - began >= at) {
            if (!scanned) {
                scanned = true;
                var jumps = com.jayptucker.heroesevolved.client.reborn.SteelJumps.all(ROUND.size() - 1);
                jumps.forEach(j -> System.out.println("STEELFILM jumps: " + j));
                PreviewQuiet.check("STEELFILM", jumps.isEmpty(), "nobody jumps between two cuts (" + jumps.size() + " do)");
            }
            FilmRoll.shoot(mc, String.format(Locale.ROOT, "t%05d.jpg", at), "steel-" + at + ".png");
            System.out.println("STEELFILM took " + at + " (" + ++taken + ", " + SHOTS.size() + " to go)");
            GirdersFilm.told(GirdersPayload.STOP);
            at = -1;
        }
        FilmRoll.frame();
    }
}
