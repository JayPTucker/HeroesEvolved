package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.newpower.NewPowers;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.outpost.OutpostStructure.Site;
import com.jayptucker.heroesevolved.town.FirstTown;
import com.jayptucker.heroesevolved.turning.Theresa;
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
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The end of Chapter Two filmed in one go ({@link FilmRoll}) in the town the new world really made: supper in Peter's barn and the page in his shop, with four at it.
 * {@code ./gradlew runClient --init-script tools/mend-film.init.gradle -Pwhole=true}. The story runs it ({@link Mending}); whoever films it is one more who is told, and isn't there.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class SupperFilm {
    private static final ResourceLocation[] POWERS = {NewPowers.AURORA, NewPowers.SUNBORN, NewPowers.REDSHIFT, NewPowers.WORLDWALKING};
    private static final List<ServerPlayer> FOUR = new ArrayList<>();
    private static ServerLevel level;
    private static Site barn, shop;
    private static boolean started, ended;
    private static int ticks, age, wait, played, after;
    private static volatile boolean choosing;
    private static volatile int state;   // 0 not there yet, 1 at the shop, 2 at the barn, 3 the four are there, 4 it plays

    private static boolean on() { return Boolean.getBoolean("heroes.preview.mendfilm.whole"); }
    private static void fail(String what) { PreviewQuiet.report("SUPPERFILM FAIL " + what); }

    /** Begins it with the four of them at it, and tells {@code by} of it too. */
    private static void begin(ServerPlayer by) {
        try {
            Class<?> kind = Class.forName(Mending.class.getName() + "$Scene");
            var made = kind.getDeclaredConstructor(ServerLevel.class, Site.class, Site.class, List.class, boolean.class);
            made.setAccessible(true);
            Object scene = made.newInstance(level, barn, shop, FOUR, false);
            Field watching = kind.getDeclaredField("watching");
            watching.setAccessible(true);
            @SuppressWarnings("unchecked") Map<UUID, ServerPlayer> all = (Map<UUID, ServerPlayer>) watching.get(scene);
            all.put(by.getUUID(), by);
            var begins = Mending.class.getDeclaredMethod("begin", kind);
            begins.setAccessible(true);
            begins.invoke(null, scene);
        } catch (InvocationTargetException e) { fail("" + e.getCause()); e.getCause().printStackTrace(); }
        catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }
    private static boolean near(BlockPos middle) {
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) if (!level.isPositionEntityTicking(middle.offset(x * 16, 0, z * 16))) return false;
        return true;
    }
    private static void setUp(MinecraftServer server) {
        String[] names = {"one", "two", "three", "four"};
        long[] looks = {12, 5, 3, 8};
        Vec3 door = barn.point(7.5, 1, 3.5);
        for (int i = 0; i < 4; i++) FOUR.add(WorldwalkingPreviewLink.other(level, door, 0, names[i], POWERS[i], new UUID(0x5a5aL * (i + 3), looks[i] * 0x9E3779B97F4A7C15L)));
        var board = server.getScoreboard();
        var team = board.addPlayerTeam("four");
        team.setNameTagVisibility(net.minecraft.world.scores.Team.Visibility.NEVER);
        for (ServerPlayer p : FOUR) board.addPlayerToTeam(p.getScoreboardName(), team);
    }

    @SubscribeEvent public static void tick(ServerTickEvent.Pre e) {
        if (!on() || state != 4) return;
        for (ServerPlayer p : FOUR) { p.setOnGround(true); if (Mending.playing()) Mending.ready(p); }
        // (Whoever films it has no seat to be moved from: they go over to the shop with the others, once it is dark.)
        if (Mending.playing() && !Mending.inShop() && ++played == MendGeometry.BARN_END + 1) {
            BlockPos over = shop.cell(6, 14, 4);
            for (ServerPlayer p : e.getServer().getPlayerList().getPlayers()) if (!FOUR.contains(p)) p.teleportTo(level, over.getX(), over.getY(), over.getZ(), 0, 60);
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
            mc.options.renderDistance().set(Integer.getInteger("heroes.preview.distance", 6));
            mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(FilmRoll.LIVE ? 1D : 0D);
            mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MUSIC).set(FilmRoll.LIVE ? 1D : 0D); // (its films have music: client/sound/SceneMusic)
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Supperfilm-" + System.currentTimeMillis(),
                    new LevelSettings("Supper", GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT), new WorldOptions(20261221L, true, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null || ended) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        mc.getToasts().clear();
        age++;
        var server = mc.getSingleplayerServer();
        UUID id = mc.player.getUUID();
        if (age == 60) server.execute(() -> {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            com.jayptucker.heroesevolved.story.prologue.PrologueService.skip(p);
            com.jayptucker.heroesevolved.story.bunker.CryoChamberService.release(p);
            server.overworld().setDayTime(18_000);
            level = NewWorld.world(server);
            com.jayptucker.heroesevolved.story.companion.PeterStage.crossed(server);
            p.setGameMode(GameType.SPECTATOR);
            p.teleportTo(level, .5, 200, .5, 0, 60);
            choosing = true;
        });
        // (The town takes a while to find. His shop first, for whoever is in it to be there, and then his barn.)
        if (choosing && age % 10 == 0) server.execute(() -> {
            if (!choosing || !FirstTown.ready(level)) return;
            choosing = false;
            barn = Mending.barn(level);
            shop = Mending.shop(level);
            if (barn == null || shop == null) { fail("no barn, or no shop"); return; }
            server.getPlayerList().getPlayer(id).teleportTo(level, shop.origin().getX(), shop.origin().getY() + 30, shop.origin().getZ(), 0, 60);
            PreviewQuiet.report("SUPPERFILM " + RebornAdmin.to(server, Beat.WORN));
            state = 1;
        });
        if ((state == 1 || state == 2) && ++wait > 100 && age % 10 == 0) server.execute(() -> {
            if (state == 1 && near(shop.cell(6, 1, 6))) {
                BlockPos in = barn.cell(7, 5, 6);
                server.getPlayerList().getPlayer(id).teleportTo(level, in.getX(), in.getY(), in.getZ(), 0, 30);
                wait = 0;
                state = 2;
            } else if (state == 2 && near(barn.cell(7, 1, 6)) && FirstTown.barnUp(level) && Bedside.him() != null && Theresa.actor() != null) { setUp(server); wait = 0; state = 3; }
        });
        if (state == 3) {
            if (++wait == 100) FilmRoll.clock();
            if (wait == 140) server.execute(() -> { FilmRoll.level(server); state = 4; begin(server.getPlayerList().getPlayer(id)); });
        }
        if (state == 4 && Mending.playing() && !FilmRoll.rolling()) FilmRoll.roll("SUPPERFILM");
        if (state == 4 && FilmRoll.rolling()) {
            // (With its sound, until the last of the music.)
            if (!Mending.playing() && ++after > (FilmRoll.LIVE ? 180 : 0)) { ended = true; FilmRoll.cut(); System.out.println("SUPPERFILM done"); PreviewQuiet.quit(); return; }
            if (Mending.playing()) FilmRoll.mark(Mending.inShop() ? "shop" : "barn");
            mc.options.hideGui = !com.jayptucker.heroesevolved.client.effects.intro.MomentFilm.playing();
        }
    }
    @SubscribeEvent public static void render(RenderFrameEvent.Post e) { if (on() && state >= 3) FilmRoll.frame(); }
}
