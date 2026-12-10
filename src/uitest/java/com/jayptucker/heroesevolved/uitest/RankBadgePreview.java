package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.gui.screen.PowersScreen;
import com.jayptucker.heroesevolved.network.ClientLoadout;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.skills.SkillTreeService;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

/**
 * Rank badges (Trello #270): a Level 19 Pyrokinetic whose moves sit at Rank I, II and III (and part way to the next),
 * photographed on the HUD's key tiles, the Loadout list and key slots, and the Build page's hexes and card, at GUI
 * scale 2 and 3. Run with {@code ./gradlew runClient --init-script tools/rank-preview.init.gradle}; shots land in
 * {@code build/rank-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class RankBadgePreview {
    private static final String POWER = "pyrokinesis";
    private static final int PHOTOS = 7;
    private static boolean started;
    private static int ticks, age, photos;
    private static String pending;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.rank"); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try { action.accept(server.getPlayerList().getPlayer(id)); }
            catch (RuntimeException error) { PreviewQuiet.report("RANK_PREVIEW FAIL step at " + age + ": " + error); error.printStackTrace(); }
        });
    }

    private static void shot(String name) { pending = "rank-" + name + ".png"; }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Rank-" + System.currentTimeMillis(),
                    new LevelSettings("Rank badge preview", GameType.SURVIVAL, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(91L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (age >= 100) mc.getToasts().clear();
        ++age;
        if (age == 104) { server(mc, PrologueService::skip); return; }
        if (age == 110) {
            server(mc, p -> {
                CryoChamberService.release(p);
                p.setGameMode(GameType.SURVIVAL);
                PlayerAbilityService.grantAbility(p, ModAbilities.PYROKINESIS_ID);
                PlayerProgressionService.setPowerLevel(p, 19);
                // Every rank and the way between: I fresh, I part way, II, II part way, III.
                int[] uses = {0, 12, 25, 60, 75, 90};
                String[] core = {"pyro_flare", "pyro_flame_palm", "pyro_ring_of_fire", "pyro_backdraft", "pyro_inferno"};
                var journey = p.getData(ModDataAttachments.POWER_JOURNEY);
                for (int i = 0; i < core.length; i++) journey = journey.withUses(POWER, core[i], uses[i]);
                int i = 0;
                for (var node : SkillCatalog.nodes(POWER)) if (node.active() && !node.innate()) journey = journey.withUses(POWER, node.id(), uses[i++ % uses.length]);
                p.setData(ModDataAttachments.POWER_JOURNEY, journey);
                PlayerPowerSyncService.sync(p);
                p.removeAllEffects();
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 600, 4, false, false));
                var world = p.getServer().overworld();
                world.setDayTime(6000);
                world.setWeatherParameters(24000, 0, false, false);
                p.teleportTo(world, 140.5, -60, 90.5, 30, 10);
            });
            return;
        }
        if (age < 170) return;
        if (age % 20 == 0) com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
        script(mc, age - 170);
    }

    private static PowersScreen powers(Minecraft mc) {
        if (!(mc.screen instanceof PowersScreen)) mc.setScreen(new PowersScreen());
        return (PowersScreen) mc.screen;
    }

    private static void script(Minecraft mc, int t) {
        switch (t) {
            case 0 -> { mc.options.guiScale().set(3); mc.resizeDisplay(); mc.options.hideGui = false; mc.setScreen(null); }
            // A class, then every skill of the first branch the points allow, so the Build page has learned hexes
            // (bought once the waking is over, as the locked preview does).
            case 36 -> server(mc, p -> {
                var styles = SkillCatalog.styles(POWER);
                if (!styles.isEmpty()) SkillTreeService.purchase(p, styles.getFirst().id());
                for (int pass = 0; pass < 4; pass++)
                    for (var node : SkillCatalog.nodes(POWER)) if (node.branch() == 0 && !node.innate()) SkillTreeService.purchase(p, node.id());
                PlayerPowerSyncService.sync(p);
            });
            case 30 -> {
                var fifth = ClientLoadout.entry(ClientLoadout.onKey(5));
                PreviewQuiet.check("RANK_PREVIEW", fifth != null && fifth.rank() == 3,
                        "a move used 75 times reaches the client as Rank III");
                shot("01-hud-scale3");
            }
            case 32 -> { mc.options.guiScale().set(2); mc.resizeDisplay(); }
            case 44 -> shot("02-hud-scale2");
            case 50 -> powers(mc).page(com.jayptucker.heroesevolved.gui.screen.HeroScreen.Tab.LOADOUT);
            case 64 -> shot("03-loadout");
            case 66 -> powers(mc).keyPressed(org.lwjgl.glfw.GLFW.GLFW_KEY_TAB, 0, 0);
            case 72 -> SkillCatalog.nodes(POWER).stream().filter(n -> n.branch() == 0 && n.active() && !n.innate()).skip(1).findFirst()
                    .ifPresent(n -> powers(mc).select(n.id()));
            case 84 -> shot("04-build");
            case 86 -> { mc.options.guiScale().set(3); mc.resizeDisplay(); }
            case 100 -> shot("05-build-scale3");
            case 102 -> powers(mc).page(com.jayptucker.heroesevolved.gui.screen.HeroScreen.Tab.LOADOUT);
            case 116 -> shot("06-loadout-scale3");
            case 118 -> { mc.setScreen(null); mc.options.guiScale().set(4); mc.resizeDisplay(); }
            case 136 -> shot("07-hud-scale4");
            case 150 -> {
                System.out.println("RANK_PREVIEW_RESULT " + (photos >= PHOTOS ? "PASS" : "FAIL") + ": " + photos + " photos");
                if (photos < PHOTOS) PreviewQuiet.report("RANK_PREVIEW FAIL only " + photos + " photos");
                PreviewQuiet.quit();
            }
            default -> { }
        }
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            photos++;
            System.out.println("RANK_CAPTURE " + pending);
        } catch (Exception ex) { PreviewQuiet.report("RANK_PREVIEW FAIL capture " + pending + ": " + ex); }
        pending = null;
    }
}
