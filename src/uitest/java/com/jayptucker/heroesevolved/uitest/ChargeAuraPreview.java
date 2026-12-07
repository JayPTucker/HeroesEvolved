package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.electro.ElectroService;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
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
import java.util.function.Consumer;

/**
 * Photographs Electrokinesis's stored Charge into {@code build/charge-preview/screenshots/} (flag
 * {@code heroes.preview.charge}, shots named {@code charge-<tag>-...} by {@code -Ptag}).
 *
 * <ul>
 *   <li>The field the body wears at low (20), half (55) and full (100) Charge, with husks standing by: from the side, from
 *   the front, in two bent gestures (the slam down onto one knee and Storm Surge's coil) and in first person, idle and
 *   with both palms up.</li>
 *   <li>Full Charge at dusk.</li>
 *   <li>The HUD's Charge meter: empty, filling, Charged, full (flashing), just spent, and a refusal.</li>
 * </ul>
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class ChargeAuraPreview {
    private static final double X = 420, Z = 40;
    private static final int[] LEVELS = {20, 55, 100};
    private static boolean started, bare;
    private static int ticks, worldTicks, photos;
    private static String pending;

    private ChargeAuraPreview() {}

    private static boolean on() { return Boolean.getBoolean("heroes.preview.charge"); }

    private static String tag() { return System.getProperty("heroes.preview.charge.tag", "shot"); }

    private static void server(Minecraft mc, String scene, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> PreviewQuiet.guard(scene, () -> action.accept(server.getPlayerList().getPlayer(id))));
    }

    private static void place(ServerPlayer p, float yaw, float pitch) {
        p.teleportTo(p.server.overworld(), X + .5, -60, Z + .5, yaw, pitch);
        p.setDeltaMovement(Vec3.ZERO);
    }

    private static void husk(ServerPlayer p, double x, double z, float yaw) {
        var husk = EntityType.HUSK.create(p.serverLevel());
        husk.setNoAi(true);
        husk.setInvulnerable(true);
        husk.setPersistenceRequired();
        husk.moveTo(x, -60, z, yaw, 0);
        husk.setYHeadRot(yaw);
        husk.yBodyRot = yaw;
        p.serverLevel().addFreshEntity(husk);
    }

    /** Sets the Charge to exactly {@code value}, with a full stamina bar and no gesture left over. */
    private static void charge(ServerPlayer p, int value) {
        ElectroService.drainCharge(p);
        if (value > 0) ElectroService.addCharge(p, value);
        PlayerEnergyService.restore(p, 999);
    }

    /** A refusal for lack of Charge, if this build has one (the run before the meter existed has none). */
    private static void refuse(ServerPlayer p) {
        try {
            ElectroService.class.getMethod("refuseCharge", ServerPlayer.class).invoke(null, p);
        } catch (ReflectiveOperationException e) {
            System.out.println("CHARGE_PREVIEW no refusal in this build");
        }
    }

    private static Vec3 feet() { return new Vec3(X + .5, -60, Z + .5); }

    private static void side(Minecraft mc) {
        bare = true;
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        TempestCamera.fix(feet().add(2.7, 1.25, .55), feet().add(0, .95, .35));
    }

    private static void front(Minecraft mc) {
        bare = true;
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        TempestCamera.fix(feet().add(1.35, 1.35, 2.45), feet().add(0, .95, 0));
    }

    private static void firstPerson(Minecraft mc) {
        bare = false;
        TempestCamera.fix(null, null);
        mc.options.setCameraType(CameraType.FIRST_PERSON);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.fov().set(70);
            mc.options.guiScale().set(3);
            mc.resizeDisplay();
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Charge-" + System.currentTimeMillis(),
                    new LevelSettings("Charge preview", GameType.SURVIVAL, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(91L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        mc.getToasts().clear();
        mc.options.hideGui = false;
        int t = ++worldTicks;
        if (t == 200) {
            server(mc, "stage", p -> {
                com.jayptucker.heroesevolved.story.prologue.PrologueService.skip(p);
                com.jayptucker.heroesevolved.story.bunker.CryoChamberService.release(p);
                var level = p.server.overworld();
                for (int cx = 24; cx <= 28; cx++) for (int cz = 0; cz <= 4; cz++) level.setChunkForced(cx, cz, true);
                level.setDayTime(6000);
                p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                        .assignDormant(ModAbilities.ELECTROKINESIS_ID).unlock(ModAbilities.ELECTROKINESIS_ID));
                p.setData(ModDataAttachments.POWER_INTRO_HISTORY,
                        p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.ELECTROKINESIS_ID));
                PlayerProgressionService.setLevel(p, 10);
                p.setGameMode(GameType.SURVIVAL);
                p.removeAllEffects();
                place(p, 0, 6);
                // Foes standing by: two ahead of her (seen past her in the side shots and first person), one behind.
                husk(p, X - 1.6, Z + 4.4, 180);
                husk(p, X + 1.9, Z + 5.6, 200);
                husk(p, X - 3.2, Z - 1.4, 60);
                PlayerPowerSyncService.sync(p);
                System.out.println("CHARGE_PREVIEW staged in " + p.level().dimension().location() + " on "
                        + p.level().getBlockState(p.blockPosition().below()).getBlock());
            });
            return;
        }
        // Three Charge levels, each from the side, the front, two bent gestures and first person.
        for (int i = 0; i < LEVELS.length; i++) {
            int base = 260 + i * 200, value = LEVELS[i];
            String name = "charge-" + tag() + "-" + value;
            int at = t - base;
            switch (at) {
                case 0 -> { side(mc); server(mc, name, p -> { place(p, 0, 6); charge(p, value); }); }
                case 20 -> pending = name + "-side-a.png";
                case 23 -> pending = name + "-side-b.png";
                case 30 -> front(mc);
                case 40 -> pending = name + "-front.png";
                case 50 -> { side(mc); server(mc, name, p -> ArmPosePayload.show(p, ArmPose.ELECTRO_SLAM, 40)); }
                case 58 -> pending = name + "-pose-slam.png";
                case 80 -> { front(mc); server(mc, name, p -> ArmPosePayload.show(p, ArmPose.ELECTRO_COIL, 40)); }
                case 90 -> pending = name + "-pose-coil.png";
                case 110 -> { firstPerson(mc); server(mc, name, p -> { place(p, -8, 10); charge(p, value); }); }
                case 125 -> pending = name + "-first-person.png";
                case 130 -> server(mc, name, p -> ArmPosePayload.show(p, ArmPose.ELECTRO_CUP, 60));
                case 142 -> pending = name + "-first-person-palms.png";
                default -> { }
            }
        }
        switch (t) {
            // Full Charge at dusk.
            case 860 -> { side(mc); server(mc, "dusk", p -> { p.serverLevel().setDayTime(12900); place(p, 0, 6); charge(p, 100); }); }
            case 880 -> pending = "charge-" + tag() + "-100-dusk-side.png";
            case 884 -> { front(mc); }
            case 894 -> pending = "charge-" + tag() + "-100-dusk-front.png";
            // The meter, in first person with the HUD up.
            case 900 -> { firstPerson(mc); server(mc, "meter", p -> { p.serverLevel().setDayTime(6000); place(p, -8, 10); charge(p, 0); }); }
            case 945 -> pending = "charge-" + tag() + "-meter-0-empty.png";
            case 950 -> server(mc, "meter", p -> ElectroService.addCharge(p, 30));
            case 953 -> pending = "charge-" + tag() + "-meter-1-filling.png";
            case 966 -> pending = "charge-" + tag() + "-meter-2-30.png";
            case 970 -> server(mc, "meter", p -> ElectroService.addCharge(p, 25));
            case 986 -> pending = "charge-" + tag() + "-meter-3-charged.png";
            case 990 -> server(mc, "meter", p -> ElectroService.addCharge(p, 45));
            case 993 -> pending = "charge-" + tag() + "-meter-4-full-a.png";
            case 997 -> pending = "charge-" + tag() + "-meter-4-full-b.png";
            case 1006 -> pending = "charge-" + tag() + "-meter-4-full-c.png";
            case 1010 -> server(mc, "meter", p -> PreviewQuiet.check("CHARGE_PREVIEW_SPEND", ElectroService.spendOvercharge(p), "a full Charge spends"));
            case 1014 -> pending = "charge-" + tag() + "-meter-5-spent-a.png";
            case 1022 -> pending = "charge-" + tag() + "-meter-5-spent-b.png";
            case 1030 -> server(mc, "meter", p -> { ElectroService.addCharge(p, 12); refuse(p); });
            case 1033 -> pending = "charge-" + tag() + "-meter-6-refused-a.png";
            case 1035 -> pending = "charge-" + tag() + "-meter-6-refused-b.png";
            case 1060 -> {
                PreviewQuiet.check("CHARGE_PREVIEW_PHOTOS", photos >= 30, photos + " photographs");
                PreviewQuiet.quit();
            }
            default -> { }
        }
    }

    /** Third-person shots are of the body alone; first person keeps the HUD (the meter is in it). */
    @SubscribeEvent public static void hud(RenderGuiEvent.Pre event) {
        if (on() && bare) event.setCanceled(true);
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            photos++;
            System.out.println("CHARGE_CAPTURE " + pending);
        } catch (Exception ex) {
            PreviewQuiet.report("CHARGE_PREVIEW FAIL capture " + pending + ": " + ex);
        }
        pending = null;
    }
}
