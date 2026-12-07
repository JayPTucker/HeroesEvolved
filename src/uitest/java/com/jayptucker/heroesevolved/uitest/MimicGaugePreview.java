package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.electro.ElectroService;
import com.jayptucker.heroesevolved.gui.AbilitySlotHudOverlay;
import com.jayptucker.heroesevolved.gui.HudGauges;
import com.jayptucker.heroesevolved.mimicry.MimicryService;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.pyro.PyroService;
import com.jayptucker.heroesevolved.quake.QuakeKit;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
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
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Photographs and checks the rings at the top left for an empath (flag {@code heroes.preview.mimicgauges}), driven
 * through the real server: Electrokinesis carried shows its Charge; two and then three resource powers carried show
 * every ring, in neat rows that never overlap; letting Electrokinesis go hides its ring; an electrokinetic's own Charge
 * is as it was. Shots go to {@code build/mimic-gauge-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class MimicGaugePreview {
    private static final Set<String> CHARGE = Set.of("CHARGE", "CHARGED", "OVERCHARGED"), HEAT = Set.of("HEAT", "BLUE HEAT");
    private static boolean started;
    private static int startup, age;
    private static String capture;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.mimicgauges"); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayer(id)));
    }

    /** Makes the player a Level 15 holder of {@code power} alone, with an empty memory. */
    private static void become(ServerPlayer p, ResourceLocation power) {
        MimicryService.forget(p);
        p.setData(ModDataAttachments.MIMIC_MEMORY, MimicryService.Memory.empty());
        p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power).unlock(power));
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(power));
        PlayerProgressionService.setPowerLevel(p, 15);
        MimicryService.sync(p);
        PlayerPowerSyncService.sync(p);
    }

    private static void keep(ServerPlayer p, ResourceLocation power) {
        MimicryService.remember(p, power, 4);
        MimicryService.sync(p);
    }

    /** The words under the rings in the row now. */
    private static List<String> labels() {
        return AbilitySlotHudOverlay.gauges(0).stream().map(HudGauges.Gauge::label).toList();
    }

    /** Checks the row: which rings it must and must not have, and that no two labels overlap or leave the screen. */
    private static void check(String shot, boolean charge, boolean heat, boolean strain) {
        // The HUD is the subject: other drivers in the uitest source set may have hidden it (F1), so show it.
        var mc = Minecraft.getInstance();
        mc.options.hideGui = false;
        List<String> labels = labels();
        String seen = String.join(", ", labels);
        boolean hasCharge = labels.stream().anyMatch(CHARGE::contains), hasHeat = labels.stream().anyMatch(HEAT::contains),
                hasStrain = labels.contains("STRAIN");
        if (hasCharge != charge) PreviewQuiet.report("MIMIC_GAUGES FAIL " + shot + ": Charge ring " + (charge ? "missing" : "shown") + " [" + seen + "]");
        if (hasHeat != heat) PreviewQuiet.report("MIMIC_GAUGES FAIL " + shot + ": Heat ring " + (heat ? "missing" : "shown") + " [" + seen + "]");
        if (hasStrain != strain) PreviewQuiet.report("MIMIC_GAUGES FAIL " + shot + ": Strain ring " + (strain ? "missing" : "shown") + " [" + seen + "]");
        int right = mc.getWindow().getGuiScaledWidth() - 8;
        int[] widths = labels.stream().mapToInt(mc.font::width).toArray();
        int[][] at = HudGauges.layout(widths, 8, right);
        for (int i = 0; i < at.length; i++) {
            float centre = at[i][0] + HudGauges.SIZE / 2F, half = widths[i] / 4F;
            float left = Math.min(at[i][0], centre - half), end = Math.max(at[i][0] + HudGauges.SIZE, centre + half);
            if (left < 8 - 0.01F || end > right + 0.01F)
                PreviewQuiet.report("MIMIC_GAUGES FAIL " + shot + ": " + labels.get(i) + " leaves the screen");
            if (i > 0 && at[i][1] == at[i - 1][1]) {
                float prevCentre = at[i - 1][0] + HudGauges.SIZE / 2F;
                float prevEnd = Math.max(at[i - 1][0] + HudGauges.SIZE, prevCentre + widths[i - 1] / 4F);
                if (left < prevEnd - 0.01F)
                    PreviewQuiet.report("MIMIC_GAUGES FAIL " + shot + ": " + labels.get(i) + " overlaps " + labels.get(i - 1));
            }
        }
        System.out.println("MIMIC_GAUGES " + shot + " [" + seen + "] rows " + (at.length == 0 ? 0 : at[at.length - 1][1] + 1)
                + " carried " + com.jayptucker.heroesevolved.network.ClientPowerState.carried().stream().map(ResourceLocation::getPath)
                .sorted().collect(Collectors.joining(",")));
        System.out.println("MIMIC_GAUGES STATE hideGui=" + mc.options.hideGui + " cinematic=" + com.jayptucker.heroesevolved.client.effects.intro.LastDayCinematic.playing()
                + " daze=" + com.jayptucker.heroesevolved.client.DazeView.active() + " screen=" + mc.screen + " overlay=" + mc.getOverlay()
                + " gui=" + mc.getWindow().getGuiScaledWidth() + "x" + mc.getWindow().getGuiScaledHeight());
        capture = shot + ".png";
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
            mc.createWorldOpenFlows().createFreshLevel("MimicGauges-" + System.currentTimeMillis(),
                    new LevelSettings("Mimic Gauge Preview", GameType.CREATIVE, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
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
                CryoChamberService.release(p);
                p.setGameMode(GameType.SURVIVAL);
                p.getAbilities().invulnerable = true;
                p.onUpdateAbilities();
                var world = p.getServer().overworld();
                world.setChunkForced(9, 9, true);
                p.teleportTo(world, 150.5, -60, 150.5, 0, 0);
                world.setDayTime(6000);
                become(p, ModAbilities.MIMICRY_ID);
            });
            return;
        }
        if (age < 170) return;
        if (age % 20 == 0) com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
        int t = age - 170;
        switch (t) {
            case 5 -> { mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT); mc.options.hideGui = false; }
            // An empath carrying Electrokinesis: its Charge, built by a borrowed bolt.
            case 10 -> server(mc, p -> { keep(p, ModAbilities.ELECTROKINESIS_ID); ElectroService.addCharge(p, 64); });
            case 40 -> check("1-mimic-electro-charge", true, false, false);
            // Pyrokinesis too: both rings.
            case 50 -> server(mc, p -> { keep(p, ModAbilities.PYROKINESIS_ID); PyroService.addHeat(p, 45); ElectroService.addCharge(p, 4); });
            case 80 -> check("2-mimic-two-powers", true, true, false);
            // And Quake, with Electrokinesis full: three rings, OVERCHARGED the widest label.
            case 90 -> server(mc, p -> { keep(p, ModAbilities.QUAKE_ID); QuakeKit.setStrain(p, 55); ElectroService.fillCharge(p); PyroService.addHeat(p, 4); });
            case 120 -> check("3-mimic-three-overcharged", true, true, true);
            // Let Electrokinesis go: its ring hides, the others stay.
            case 130 -> server(mc, p -> {
                int slot = MimicryService.memory(p).powers().indexOf(ModAbilities.ELECTROKINESIS_ID);
                MimicryService.forgetSlot(p, slot);
                MimicryService.sync(p);
                PyroService.addHeat(p, 2);
            });
            case 150 -> check("4-electro-let-go", false, true, true);
            // An electrokinetic of her own: her Charge ring as before, and no empath's rings.
            case 160 -> server(mc, p -> { become(p, ModAbilities.ELECTROKINESIS_ID); ElectroService.addCharge(p, 64); });
            case 190 -> check("5-electrokinetic-own", true, false, false);
            case 205 -> PreviewQuiet.quit();
            default -> { }
        }
    }

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        if (capture == null || !on()) return;
        Minecraft mc = Minecraft.getInstance();
        Path path = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Files.createDirectories(path.getParent());
            image.writeToFile(path);
            System.out.println("MIMIC_GAUGES CAPTURE " + capture);
        } catch (Exception e) {
            PreviewQuiet.report("MIMIC_GAUGES CAPTURE FAIL " + capture + " " + e);
        }
        capture = null;
    }
}
