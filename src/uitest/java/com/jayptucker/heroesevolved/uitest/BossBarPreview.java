package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.combat.BossBars;
import com.jayptucker.heroesevolved.endgame.EndClientState;
import com.jayptucker.heroesevolved.endgame.EndView;
import com.jayptucker.heroesevolved.endgame.SealView;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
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

import java.lang.reflect.RecordComponent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Photographs the painted boss bars (client/PaintedBossBar): Sylar's in each of his three fights and each phase, the
 * Living Seal's in each phase with its knots, the Wither's beside them for comparison, a trail and a phase seating, and
 * the bars that must stay vanilla (a gifted mob's, Claire's under the Wither's), at GUI scales 2 and 3, by day and night.
 * The integrated server sends each fight's real bar names, colours and progress, so the bars arrive the way a fight's
 * do. Flag {@code heroes.preview.bossbars}; shots go to {@code build/boss-bar-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class BossBarPreview {
    private static boolean started;
    private static int startup, age, step = -1, stepAge;
    private static String capture;
    private static final List<ServerBossEvent> SHOWN = new ArrayList<>();
    private static SealView seal = SealView.EMPTY;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.bossbars"); }

    /** One bar of a scene: its name, colour and progress, and whether it should be painted or stay vanilla. */
    private record Bar(Component name, BossEvent.BossBarColor colour, float progress, boolean painted) {}
    /** A scene: the bars on screen, the knots the Seal's bar shows, day or night, and (optional) a hit taken. */
    private record Scene(String name, List<Bar> bars, List<Integer> knots, boolean night, float hitTo, int captureAt) {
        Scene(String name, List<Bar> bars, List<Integer> knots, boolean night) { this(name, bars, knots, night, -1, 20); }
    }

    private static Bar bar(String key, BossEvent.BossBarColor colour, float progress, Object... args) {
        return new Bar(Component.translatable(key, args), colour, progress, true);
    }

    private static final List<Integer> KNOTS_WARDING = List.of(SealView.WARDING, SealView.WARDING, SealView.NONE, SealView.WARDING),
            KNOTS_FEEDING = List.of(SealView.DORMANT, SealView.FEEDING, SealView.NONE, SealView.DORMANT), NO_KNOTS = List.of();

    private static final String KEEPER = "dungeon.heroesevolved.lighthouse.keeper.bar";
    /** Every one of them, or those whose names match {@code -Pscenes}. */
    private static final List<Scene> SCENES = java.util.stream.Stream.of(
            // The lighthouse's keeper: one light goes round behind his name, and it goes down with him.
            new Scene("keeper-full", List.of(bar(KEEPER, BossEvent.BossBarColor.YELLOW, .92F)), NO_KNOTS, true),
            new Scene("keeper-half", List.of(bar(KEEPER, BossEvent.BossBarColor.YELLOW, .5F)), NO_KNOTS, true),
            new Scene("keeper-low", List.of(bar(KEEPER, BossEvent.BossBarColor.YELLOW, .16F)), NO_KNOTS, true),
            new Scene("keeper-day", List.of(bar(KEEPER, BossEvent.BossBarColor.YELLOW, .7F)), NO_KNOTS, false),
            // The Wither beside each, for comparison.
            new Scene("compare-wither-sylar", List.of(bar("entity.heroesevolved.rift_wither", BossEvent.BossBarColor.GREEN, .8F),
                    bar("story.heroesevolved.sylar.bar.1", BossEvent.BossBarColor.PURPLE, .9F, 9)), NO_KNOTS, false),
            new Scene("compare-wither-seal", List.of(bar("wither.heroesevolved.phase.2", BossEvent.BossBarColor.PURPLE, .5F),
                    bar("endgame.heroesevolved.dragon.1", BossEvent.BossBarColor.PURPLE, .85F)), KNOTS_WARDING, true),
            // Sylar's Collection, each phase, the cases counting down.
            new Scene("sylar-collection-1", List.of(bar("story.heroesevolved.sylar.bar.1", BossEvent.BossBarColor.PURPLE, .93F, 9)), NO_KNOTS, true),
            new Scene("sylar-collection-2", List.of(bar("story.heroesevolved.sylar.bar.2", BossEvent.BossBarColor.RED, .55F, 6)), NO_KNOTS, true),
            new Scene("sylar-collection-3", List.of(bar("story.heroesevolved.sylar.bar.3", BossEvent.BossBarColor.YELLOW, .24F, 3)), NO_KNOTS, true),
            new Scene("sylar-collection-end", List.of(bar("story.heroesevolved.sylar.bar.end", BossEvent.BossBarColor.YELLOW, 0F)), NO_KNOTS, true),
            // The frozen city.
            new Scene("sylar-city-1", List.of(bar("story.heroesevolved.sylar.city.bar.1", BossEvent.BossBarColor.PURPLE, .9F)), NO_KNOTS, true),
            new Scene("sylar-city-2", List.of(bar("story.heroesevolved.sylar.city.bar.2", BossEvent.BossBarColor.RED, .5F)), NO_KNOTS, true),
            new Scene("sylar-city-3", List.of(bar("story.heroesevolved.sylar.city.bar.3", BossEvent.BossBarColor.WHITE, .15F)), NO_KNOTS, true),
            // The Living Seal, each phase, with its knots.
            new Scene("seal-1", List.of(bar("endgame.heroesevolved.dragon.1", BossEvent.BossBarColor.PURPLE, .88F)), KNOTS_WARDING, true),
            new Scene("seal-2", List.of(bar("endgame.heroesevolved.dragon.2", BossEvent.BossBarColor.BLUE, .52F)), KNOTS_FEEDING, true),
            new Scene("seal-3", List.of(bar("endgame.heroesevolved.dragon.3", BossEvent.BossBarColor.RED, .2F)), NO_KNOTS, true),
            new Scene("seal-down", List.of(bar("endgame.heroesevolved.dragon.3", BossEvent.BossBarColor.RED, 0F)), NO_KNOTS, true),
            // Sylar's Inheritance in the End.
            new Scene("sylar-inheritance-1", List.of(bar("endgame.heroesevolved.sylar.1", BossEvent.BossBarColor.PURPLE, .9F)), NO_KNOTS, true),
            new Scene("sylar-inheritance-2", List.of(bar("endgame.heroesevolved.sylar.2", BossEvent.BossBarColor.BLUE, .55F)), NO_KNOTS, true),
            new Scene("sylar-inheritance-3", List.of(bar("endgame.heroesevolved.sylar.3", BossEvent.BossBarColor.RED, .2F)), NO_KNOTS, true),
            new Scene("sylar-inheritance-release", List.of(bar("endgame.heroesevolved.release", BossEvent.BossBarColor.WHITE, 0F)), NO_KNOTS, true),
            // By day.
            new Scene("day-sylar-collection-2", List.of(bar("story.heroesevolved.sylar.bar.2", BossEvent.BossBarColor.RED, .6F, 7)), NO_KNOTS, false),
            new Scene("day-seal-1", List.of(bar("endgame.heroesevolved.dragon.1", BossEvent.BossBarColor.PURPLE, .9F)), KNOTS_WARDING, false),
            // A hit: the pale trail easing down after the fill; then a new phase seating with a flash.
            new Scene("trail-sylar", List.of(bar("story.heroesevolved.sylar.bar.1", BossEvent.BossBarColor.PURPLE, .85F, 9)), NO_KNOTS, true, .62F, 24),
            new Scene("trail-seal", List.of(bar("endgame.heroesevolved.dragon.2", BossEvent.BossBarColor.BLUE, .6F)), NO_KNOTS, true, .4F, 24),
            new Scene("seating-sylar", List.of(bar("story.heroesevolved.sylar.bar.2", BossEvent.BossBarColor.RED, .66F, 8)), NO_KNOTS, true, -1, 3),
            // What stays vanilla: a gifted mob's bar, and Claire's under the Wither's.
            new Scene("vanilla-gifted", List.of(bar("story.heroesevolved.sylar.bar.1", BossEvent.BossBarColor.PURPLE, .9F, 9),
                    new Bar(Component.literal("Mara").withStyle(ChatFormatting.GOLD).append(Component.literal("  Champion Pyrokinesis").withStyle(ChatFormatting.GRAY)),
                            BossEvent.BossBarColor.RED, .7F, false)), NO_KNOTS, false),
            new Scene("vanilla-claire", List.of(bar("wither.heroesevolved.phase.2", BossEvent.BossBarColor.PURPLE, .6F),
                    new Bar(Component.translatable("wither.heroesevolved.claire.bar").withStyle(ChatFormatting.GOLD), BossEvent.BossBarColor.YELLOW, .75F, false)), NO_KNOTS, false))
            .filter(s -> s.name().matches(System.getProperty("heroes.preview.scenes", ".*"))).toList();

    private static final int SCENE_TICKS = 30;

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayer(id)));
    }

    /** A record built by component name, every other component left at its zero, so a new component never breaks this. */
    private static <T extends Record> T record(Class<T> type, Map<String, Object> values) {
        try {
            RecordComponent[] parts = type.getRecordComponents();
            Class<?>[] types = new Class<?>[parts.length];
            Object[] args = new Object[parts.length];
            for (int i = 0; i < parts.length; i++) {
                types[i] = parts[i].getType();
                Object v = values.get(parts[i].getName());
                if (v == null) {
                    Class<?> c = types[i];
                    v = c == int.class ? (Object) 0 : c == float.class ? (Object) 0F : c == double.class ? (Object) 0D : c == boolean.class ? (Object) false
                            : c == long.class ? (Object) 0L : c == Vec3.class ? Vec3.ZERO : c == List.class ? List.of() : c == SealView.class ? SealView.EMPTY : null;
                }
                args[i] = v;
            }
            return type.getDeclaredConstructor(types).newInstance(args);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }

    /** The Seal's knots, shown in its bar: the End view stays inactive (stage 0), so nothing else of the fight draws. */
    private static void knots(List<Integer> states) {
        if (states.isEmpty()) { seal = SealView.EMPTY; EndClientState.clear(); return; }
        List<Float> health = new ArrayList<>();
        List<Vec3> at = new ArrayList<>();
        for (int i = 0; i < states.size(); i++) { health.add(1F); at.add(Vec3.ZERO); }
        Map<String, Object> s = new HashMap<>();
        s.put("action", -1); s.put("feeding", states.indexOf(SealView.FEEDING)); s.put("knots", states); s.put("health", health); s.put("at", at);
        seal = record(SealView.class, s);
        acceptSeal();
    }

    private static void acceptSeal() {
        if (seal == SealView.EMPTY) return;
        Map<String, Object> v = new HashMap<>();
        v.put("stage", 0); v.put("phase", 1); v.put("boss", -1); v.put("dragon", -1); v.put("altar", -1); v.put("move", -1); v.put("sampled", -1);
        v.put("floor", 64F); v.put("seal", seal);
        EndClientState.accept(record(EndView.class, v));
    }

    private static void show(Minecraft mc, Scene scene) {
        server(mc, p -> PreviewQuiet.guard(scene.name(), () -> {
            for (ServerBossEvent e : SHOWN) e.removeAllPlayers();
            SHOWN.clear();
            for (Bar b : scene.bars()) {
                var e = new ServerBossEvent(b.name(), b.colour(), BossEvent.BossBarOverlay.NOTCHED_10);
                e.setProgress(b.progress());
                e.addPlayer(p);
                SHOWN.add(e);
                PreviewQuiet.check("BOSS_BAR_PREVIEW", (BossBars.of(b.name()) != null) == b.painted(),
                        scene.name() + ": " + b.name().getString() + " is " + BossBars.of(b.name()));
            }
            p.serverLevel().setDayTime(scene.night() ? 18000 : 6000);
        }));
        knots(scene.knots());
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("BossBars-" + System.currentTimeMillis(),
                    new LevelSettings("Boss Bar Preview", GameType.CREATIVE, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(61L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (age >= 100) mc.getToasts().clear();
        ++age;
        if (age == 104) { server(mc, com.jayptucker.heroesevolved.story.prologue.PrologueService::skip); return; }
        if (age == 110) {
            server(mc, p -> {
                com.jayptucker.heroesevolved.story.bunker.CryoChamberService.release(p);
                p.setGameMode(GameType.CREATIVE);
                p.getAbilities().invulnerable = true;
                p.getAbilities().flying = true;
                p.onUpdateAbilities();
                var world = p.getServer().overworld();
                world.setChunkForced(9, 9, true);
                p.teleportTo(world, 150.5, -50, 150.5, 30, -18);
                world.setDayTime(18000);
            });
            return;
        }
        if (age < 170) return;
        if (age % 20 == 0) { com.jayptucker.heroesevolved.network.ClientScreenTintState.clear(); acceptSeal(); }
        int scenes = SCENES.size(), total = scenes * 2;
        if (step < 0 || ++stepAge >= SCENE_TICKS) {
            step++;
            stepAge = 0;
            if (step >= total) {
                server(mc, p -> { for (ServerBossEvent e : SHOWN) e.removeAllPlayers(); SHOWN.clear(); });
                PreviewQuiet.report("BOSS_BAR_PREVIEW_RESULT PASS: " + total + " scenes");
                PreviewQuiet.quit();
                step = Integer.MIN_VALUE / 2;
                return;
            }
            int scale = step < scenes ? 2 : 3;
            if (mc.options.guiScale().get() != scale) { mc.options.guiScale().set(scale); mc.resizeDisplay(); }
            // The bars are the HUD: previews start as if F1 were pressed (PreviewQuiet).
            mc.options.hideGui = false;
            mc.player.setYRot(30); mc.player.setXRot(-18);
            show(mc, SCENES.get(step % scenes));
            return;
        }
        Scene scene = SCENES.get(step % scenes);
        // A hit taken: the fill drops at once, the pale trail eases down after it.
        if (scene.hitTo() >= 0 && stepAge == scene.captureAt() - 6)
            server(mc, p -> SHOWN.get(0).setProgress(scene.hitTo()));
        // A phase seating: the colour changes, the glow flashes white and settles.
        if (scene.name().startsWith("seating") && stepAge == scene.captureAt() + 16 - 2)
            server(mc, p -> SHOWN.get(0).setColor(BossEvent.BossBarColor.YELLOW));
        int at = scene.name().startsWith("seating") ? scene.captureAt() + 16 : scene.captureAt();
        if (stepAge == at) capture = String.format("s%d-%02d-%s.png", mc.options.guiScale().get(), step % scenes + 1, scene.name());
    }

    /** The End music clears the End view every tick outside the End, where these are staged: give the knots back each frame. */
    @SubscribeEvent public static void beforeFrame(RenderFrameEvent.Pre event) { if (on()) acceptSeal(); }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        if (capture == null || !on()) return;
        Minecraft mc = Minecraft.getInstance();
        Path path = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Files.createDirectories(path.getParent());
            image.writeToFile(path);
            System.out.println("BOSS_BAR_PREVIEW CAPTURE " + capture);
        } catch (Exception e) {
            PreviewQuiet.report("BOSS_BAR_PREVIEW CAPTURE FAIL " + capture + " " + e);
        }
        capture = null;
    }
}
