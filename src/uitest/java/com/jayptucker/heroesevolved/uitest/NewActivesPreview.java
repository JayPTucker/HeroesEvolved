package com.jayptucker.heroesevolved.uitest;

import com.google.gson.JsonArray;
import com.google.gson.JsonParser;
import com.jayptucker.heroesevolved.ability.AbilityUseContext;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.AbilityRegistry;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.cooldown.CooldownService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.SkillCatalog;
import com.jayptucker.heroesevolved.skills.SkillTreeData;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Pillager;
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
import net.neoforged.neoforge.client.event.RenderGuiEvent;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Photographs every tree active added in place of a rank reward (December 2026): the moves named in
 * {@code tools/rank-rewards/*.json}, or only the powers in {@code -Ppowers=phasing,flight}. Each is cast through its key in
 * a flat world with two pillagers ahead, from a fixed side camera (cast, mid, late, after a second press) and then in
 * first person. Photos: {@code build/new-actives-preview/screenshots/<power>-<move>-<shot>.png}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class NewActivesPreview {
    private static final String FLAG = "heroes.preview.newactives";
    private record Scene(String power, String move) {}
    private static final List<Scene> SCENES = new ArrayList<>();
    private static final List<Pillager> ACTORS = new ArrayList<>();
    /** Ticks a scene takes; its steps are counted from its start. */
    private static final int LENGTH = 100;
    private static boolean started, loaded, hud;
    private static int startup, age, scene = -1, sceneStart;
    private static String capture;
    private static String lastPower;

    private NewActivesPreview() {}

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> PreviewQuiet.guard("NEW_ACTIVES " + current(), () -> action.accept(server.getPlayerList().getPlayer(id))));
    }

    private static String current() { return scene >= 0 && scene < SCENES.size() ? SCENES.get(scene).move : "-"; }

    /** The moves to photograph, from the rank-reward specs (the init script passes the project's folder). */
    private static void load() {
        Path root = Path.of(System.getProperty(FLAG + ".root", "."));
        Set<String> only = new HashSet<>();
        for (String p : System.getProperty(FLAG + ".powers", "").split(",")) if (!p.isBlank()) only.add(p.trim());
        try (var files = Files.list(root.resolve("tools/rank-rewards"))) {
            for (Path file : files.filter(f -> f.toString().endsWith(".json")).sorted().toList()) {
                JsonArray spec = JsonParser.parseString(Files.readString(file)).getAsJsonArray();
                for (var entry : spec) {
                    var o = entry.getAsJsonObject();
                    String power = o.get("power").getAsString();
                    if (only.isEmpty() || only.contains(power))
                        SCENES.add(new Scene(power, o.getAsJsonObject("active").get("id").getAsString()));
                }
            }
        } catch (Exception e) {
            PreviewQuiet.report("NEW_ACTIVES FAIL could not read tools/rank-rewards: " + e);
        }
        System.out.println("NEW_ACTIVES " + SCENES.size() + " moves: " + SCENES);
    }

    /** The scene's power, its whole tree but the capstones learned with a class, stamina full, two foes ahead. */
    private static void stage(ServerPlayer p, Scene s, int spot) {
        ServerLevel world = p.getServer().overworld();
        ResourceLocation power = ResourceLocation.fromNamespaceAndPath("heroesevolved", s.power);
        if (lastPower != null && !lastPower.equals(s.power)) {
            var old = AbilityRegistry.ABILITIES.get(ResourceLocation.fromNamespaceAndPath("heroesevolved", lastPower));
            if (old != null) old.onRevoked(new AbilityUseContext(p, ResourceLocation.fromNamespaceAndPath("heroesevolved", lastPower), 5, false));
        }
        lastPower = s.power;
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power).unlock(power));
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(power));
        com.jayptucker.heroesevolved.hydro.HydroService.powerChanged(p);
        PlayerProgressionService.setPowerLevel(p, 15);
        Set<String> learned = new HashSet<>();
        for (SkillCatalog.Node n : SkillCatalog.nodes(s.power)) if (!n.capstone()) learned.add(n.id());
        SkillCatalog.styles(s.power).stream().findFirst().ifPresent(style -> learned.add(style.id()));
        p.setData(ModDataAttachments.SKILL_TREES, SkillTreeData.empty().with(power.toString(), new SkillTreeData.Build(15, learned, Map.of())));
        ACTORS.forEach(Pillager::discard);
        ACTORS.clear();
        double x = 200 + spot * 32;
        p.teleportTo(world, x + .5, -60, .5, 0, 0);
        p.setDeltaMovement(Vec3.ZERO);
        p.setGameMode(GameType.SURVIVAL);
        p.setHealth(p.getMaxHealth());
        p.removeAllEffects();
        world.setDayTime(6000);
        CooldownService.clearAll(p);
        PlayerEnergyService.restore(p, 999);
        actor(world, p.position().add(.3, 0, 6), 180);
        actor(world, p.position().add(2.6, 0, 9), 200);
        com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
        System.out.println("NEW_ACTIVES staged " + s + " at " + p.blockPosition() + " in " + world.dimension().location()
                + " on " + world.getBlockState(p.blockPosition().below()).getBlock());
    }

    private static void actor(ServerLevel world, Vec3 at, float yaw) {
        Pillager actor = EntityType.PILLAGER.create(world);
        actor.setNoAi(true);
        actor.setPersistenceRequired();
        actor.moveTo(at.x, at.y, at.z, yaw, 0);
        actor.setYHeadRot(yaw); actor.yBodyRot = yaw;
        actor.getAttribute(Attributes.MAX_HEALTH).setBaseValue(200);
        actor.setHealth(200);
        world.addFreshEntity(actor);
        ACTORS.add(actor);
    }

    private static void cast(ServerPlayer p, String move, String what) {
        var result = AbilityUseService.activateAction(p, move, false);
        System.out.println("NEW_ACTIVES " + what + " " + move + " " + result);
        if (what.equals("cast")) PreviewQuiet.check("NEW_ACTIVES", result == com.jayptucker.heroesevolved.ability.AbilityUseResult.SUCCESS,
                move + " casts through its key (" + result + ")");
    }

    private static void shoot(Scene s, String shot) { capture = s.power + "-" + s.move.replace(s.power + "_", "") + "-" + shot + ".png"; }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean(FLAG)) return;
        var mc = Minecraft.getInstance();
        if (!loaded) { loaded = true; load(); }
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.fov().set(78);
            mc.options.renderDistance().set(6);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("NewActives-" + System.currentTimeMillis(),
                    new LevelSettings("New Actives Preview", GameType.CREATIVE, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(71L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (age >= 100) mc.getToasts().clear();
        ++age;
        if (age == 110) {
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            server(mc, CryoChamberService::release);
        }
        if (age < 150) return;
        if (scene < 0 || age - sceneStart >= LENGTH) {
            scene++;
            sceneStart = age;
            if (scene >= SCENES.size()) {
                TempestCamera.fix(null, null);
                PreviewQuiet.check("NEW_ACTIVES", !SCENES.isEmpty(), SCENES.size() + " moves photographed");
                PreviewQuiet.quit();
                return;
            }
        }
        Scene s = SCENES.get(scene);
        int t = age - sceneStart, spot = scene;
        switch (t) {
            case 0 -> {
                hud = false;
                TempestCamera.fix(null, null);
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                server(mc, p -> stage(p, s, spot));
            }
            // The side camera: off to the right, level with the chest, on the line between the player and the foes.
            case 8 -> {
                Vec3 at = mc.player.position();
                TempestCamera.fix(at.add(8, 2.4, 3.5), at.add(0, 1.1, 3.8));
            }
            case 15 -> server(mc, p -> cast(p, s.move, "cast"));
            case 18 -> shoot(s, "1-cast");
            case 24 -> shoot(s, "2-mid");
            case 34 -> shoot(s, "3-late");
            case 40 -> server(mc, p -> cast(p, s.move, "again"));
            case 43 -> shoot(s, "4-again");
            case 52 -> shoot(s, "5-again-late");
            // First person: the drawing must leave the hand you see.
            case 62 -> {
                TempestCamera.fix(null, null);
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                hud = true;
                mc.options.hideGui = false;
                server(mc, p -> stage(p, s, spot));
            }
            case 75 -> server(mc, p -> cast(p, s.move, "first-person"));
            case 78 -> shoot(s, "6-first-person");
            case 84 -> shoot(s, "7-first-person-late");
            default -> { }
        }
    }

    /** No HUD on the side shots; in first person the hands are drawn (hideGui would hide them) but the HUD isn't. */
    @SubscribeEvent public static void hud(RenderGuiEvent.Pre event) {
        if (age >= 100 && Boolean.getBoolean(FLAG)) event.setCanceled(true);
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        if (capture == null) return;
        Minecraft mc = Minecraft.getInstance();
        Path path = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Files.createDirectories(path.getParent());
            image.writeToFile(path);
            System.out.println("NEW_ACTIVES_CAPTURE " + capture);
        } catch (Exception e) {
            PreviewQuiet.report("NEW_ACTIVES FAIL could not capture " + capture + ": " + e);
        } finally {
            capture = null;
        }
    }
}
