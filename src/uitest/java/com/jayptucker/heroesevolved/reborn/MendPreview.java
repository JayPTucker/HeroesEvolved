package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.client.reborn.MendFilm;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.MendPayload;
import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.outpost.OutpostStructure.Site;
import com.jayptucker.heroesevolved.structure.Blueprint;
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
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * The last film of Chapter Two at any tick of it, on a bench: a flat world with Peter's barn and his shop on it, and four players in their places
 * ({@code tools/mend-film.init.gradle}). Each picture is of the film itself, begun {@link #LEAD} ticks before; so what moves in it has moved there.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class MendPreview {
    private static final int LEAD = 24;
    private static final ResourceLocation[] POWERS = {NewPowers.AURORA, NewPowers.SUNBORN, NewPowers.REDSHIFT, NewPowers.WORLDWALKING};
    private static final ArrayDeque<String> SHOTS = new ArrayDeque<>();
    private static final List<ServerPlayer> FOUR = new ArrayList<>();
    private static Site barn, shop;
    private static boolean started, ended;
    private static int ticks, age, taken;
    private static volatile int state;
    /** The picture being taken: whose half, which tick, and the level's tick its half began on. */
    private static volatile String shot;
    private static volatile boolean inBarn;
    private static volatile int at;
    private static volatile long began;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.mendfilm") && !Boolean.getBoolean("heroes.preview.mendfilm.whole"); }
    private static void ask(String what) {
        for (String each : what.trim().split("[,\\s]+")) {
            if (each.isEmpty()) continue;
            String[] range = each.substring(1).split("[-/]");
            int from = Integer.parseInt(range[0]), to = range.length > 1 ? Integer.parseInt(range[1]) : from, step = range.length > 2 ? Integer.parseInt(range[2]) : 20;
            for (int t = from; t <= to; t += step) SHOTS.add(each.charAt(0) + "" + t);
        }
    }

    private static void setUp(MinecraftServer server, UUID id) {
        ServerLevel level = server.overworld();
        level.setDayTime(18_000);
        barn = new Site(new BlockPos(0, -61, 0), Rotation.NONE);
        shop = new Site(new BlockPos(40, -61, 0), Rotation.NONE);
        Blueprint.load("town/outside/barn").place(level, barn.origin(), barn.turn());
        Bedside.lay(level, barn);
        Blueprint.load("town/shops/general_store").place(level, shop.origin(), shop.turn());
        ServerPlayer you = server.getPlayerList().getPlayer(id);
        com.jayptucker.heroesevolved.story.prologue.PrologueService.skip(you);
        com.jayptucker.heroesevolved.story.bunker.CryoChamberService.release(you);
        you.setGameMode(GameType.SPECTATOR);
        you.teleportTo(level, 27, -50, -6, 0, 30);
        String[] names = {"one", "two", "three", "four"};
        long[] looks = {12, 5, 3, 8};
        for (int i = 0; i < 4; i++)
            FOUR.add(WorldwalkingPreviewLink.other(level, sits(i), 0, names[i], POWERS[i], new UUID(0x5a5aL * (i + 3), looks[i] * 0x9E3779B97F4A7C15L)));
    }
    private static Vec3 sits(int i) { return MendGeometry.at(barn, i == 0 ? MendGeometry.seat(MendGeometry.AURORAS) : i == 1 ? MendGeometry.seat(MendGeometry.SUNBORNS) : MendGeometry.seat(MendGeometry.other(i - 2, 2))); }

    /** The four of them do what they do at supper. */
    @SubscribeEvent public static void tick(ServerTickEvent.Pre e) {
        if (!on() || FOUR.isEmpty() || shot == null || !inBarn) return;
        int t = (int) (FOUR.getFirst().serverLevel().getGameTime() - began);
        List<Float> passes = MendGeometry.passes(2, true, true);
        for (int i = 0; i < 4; i++) {
            ServerPlayer p = FOUR.get(i);
            Vec3 to = sits(i);
            p.setPos(to);
            p.setOnGround(true);
            int nth = passes.indexOf(i == 0 ? MendGeometry.AURORAS : i == 1 ? MendGeometry.SUNBORNS : MendGeometry.other(i - 2, 2));
            ArmPose now = Mending.pose(i, nth, passes.size(), t);
            if (t == at - LEAD + 1 || now != Mending.pose(i, nth, passes.size(), t - 1)) ArmPosePayload.show(p, now, 4000);
        }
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
            mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(0D);
            ask(System.getProperty("heroes.preview.mendfilm.shots", ""));
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Mendfilm-" + System.currentTimeMillis(),
                    new LevelSettings("The barn", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT), new WorldOptions(5L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null || ended) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        mc.getToasts().clear();
        var server = mc.getSingleplayerServer();
        UUID id = mc.player.getUUID();
        age++;
        if (age == 40) server.execute(() -> { setUp(server, id); state = 1; });
        if (state == 1 && age > 160) { state = 2; FilmRoll.clock(); server.execute(() -> { FilmRoll.level(server); state = 3; }); }
        if (state == 3) { state = 4; FilmRoll.roll("MENDFILM"); FilmRoll.mark("bench"); }
        if (state == 4 && shot == null) next(mc);
    }
    private static void next(Minecraft mc) {
        String file = System.getProperty("heroes.preview.mendfilm.ask", "");
        if (SHOTS.isEmpty() && !file.isEmpty()) try {
            Path asked = Path.of(file);
            if (!Files.exists(asked)) return;
            String what = Files.readString(asked);
            Files.delete(asked);
            if (!what.contains("quit")) { ask(what); return; }
        } catch (IOException | RuntimeException error) { PreviewQuiet.report("MENDFILM WARN " + error); return; }
        if (SHOTS.isEmpty()) { ended = true; FilmRoll.cut(); System.out.println("MENDFILM done"); PreviewQuiet.quit(); return; }
        String now = SHOTS.poll();
        inBarn = now.charAt(0) == 'b';
        at = Integer.parseInt(now.substring(1));
        began = mc.level.getGameTime() + LEAD - at;
        shot = now;
        MendFilm.told(new MendPayload(inBarn ? MendPayload.BARN : MendPayload.SHOP, began, MendPayload.Place.of(barn), MendPayload.Place.of(shop), FOUR.stream().map(ServerPlayer::getId).toList()));
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (!on() || state < 2) return;
        var mc = Minecraft.getInstance();
        if (shot != null && mc.level != null && mc.level.getGameTime() - began >= at) {
            FilmRoll.shoot(mc, String.format(Locale.ROOT, "%c%05d.jpg", shot.charAt(0), at), "mend-" + shot + ".png");
            System.out.println("MENDFILM took " + shot + " (" + ++taken + ", " + SHOTS.size() + " to go)");
            MendFilm.told(MendPayload.STOP);
            shot = null;
        }
        FilmRoll.frame();
    }
}
