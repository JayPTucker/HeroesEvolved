package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.AbilityUseResult;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.OverexertionService;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.flight.FlightService;
import com.jayptucker.heroesevolved.network.ClientScreenTintState;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.time.TimeSlowService;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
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

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

/**
 * Over-exertion, photographed: Between Seconds held past an empty bar (the nosebleed up close, the red edge at full and
 * at low health), the body giving out (from inside and from the side), and Flight held past empty.
 * {@code tools/overexertion-preview.init.gradle}, flag {@code heroes.preview.overexertion}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class OverexertionPreview {
    private static final String TAG = "OVEREXERTION_PREVIEW";
    private static final int SHOTS = 8;
    private static final Vec3 STAGE = new Vec3(150.5, -60, 150.5);
    private static int startup, age, photos;
    private static boolean started;
    private static String pending;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.overexertion"); }

    private static void server(Consumer<ServerPlayer> action) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        mc.getSingleplayerServer().execute(() -> PreviewQuiet.guard(TAG,
                () -> action.accept(mc.getSingleplayerServer().getPlayerList().getPlayer(id))));
    }

    private static void reset(ServerPlayer p, ResourceLocation power) {
        TimeSlowService.stop(p);
        FlightService.stopForPowerRemoval(p);
        OverexertionService.wake(p);
        for (Entity e : p.serverLevel().getAllEntities()) if (e instanceof Mob) e.discard();
        p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(power));
        // Space-Time's own awakening is the Odessa vision; seen already, so the stage stays the stage.
        p.setData(ModDataAttachments.TIME_INTRO_SEEN, true);
        PlayerAbilityService.replaceWithAbility(p, power);
        PlayerProgressionService.setPowerLevel(p, 6);
        com.jayptucker.heroesevolved.cooldown.CooldownService.clearAll(p);
        p.setGameMode(GameType.SURVIVAL);
        p.removeAllEffects();
        p.setHealth(p.getMaxHealth());
        p.setDeltaMovement(Vec3.ZERO);
        var level = p.getServer().overworld();
        for (int x = 7; x <= 12; x++) for (int z = 7; z <= 12; z++) level.setChunkForced(x, z, true);
        level.setDayTime(6000);
        p.teleportTo(level, STAGE.x, STAGE.y, STAGE.z, 0, 0);
        PlayerEnergyService.restore(p, 999);
        PlayerPowerSyncService.sync(p);
    }

    private static void camera(Vec3 at, Vec3 focus) {
        Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
        TempestCamera.fix(at, focus);
    }

    private static void firstPerson() {
        TempestCamera.fix(null, null);
        Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.guiScale().set(2);
            mc.resizeDisplay();
            mc.options.renderDistance().set(6);
            mc.options.screenEffectScale().set(0D);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Overexertion-" + System.currentTimeMillis(),
                    new LevelSettings("Overexertion", GameType.CREATIVE, false, Difficulty.NORMAL, true, rules,
                            WorldDataConfiguration.DEFAULT),
                    new WorldOptions(73, false, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(),
                    mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        age++;
        mc.getToasts().clear();
        switch (age) {
            case 100 -> server(p -> {
                com.jayptucker.heroesevolved.story.prologue.PrologueService.skip(p);
                com.jayptucker.heroesevolved.story.bunker.CryoChamberService.release(p);
            });
            case 120 -> {
                mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
                mc.options.hideGui = true;
                server(p -> reset(p, ModAbilities.TIME_MANIPULATION_ID));
            }
            // Between Seconds, then an empty bar: it keeps running and the body pays.
            case 140 -> server(p -> {
                var result = AbilityUseService.activateAssignedAction(p, AbilitySlot.SECONDARY, false);
                PreviewQuiet.check(TAG, result == AbilityUseResult.SUCCESS && TimeSlowService.hasActiveField(p),
                        "Between Seconds starts (" + result + ")");
                PlayerEnergyService.drain(p, PlayerEnergyService.getStamina(p));
            });
            case 150 -> camera(STAGE.add(1.0, 1.75, 1.7), STAGE.add(0, 1.55, 0));
            case 185 -> pending = "01-between-seconds-nosebleed.png";
            case 190 -> camera(STAGE.add(-1.6, 1.6, 0.9), STAGE.add(0, 1.5, 0.1));
            case 196 -> pending = "02-nosebleed-profile.png";
            case 200 -> {
                firstPerson();
                mc.options.hideGui = false;
                server(p -> PreviewQuiet.check(TAG, OverexertionService.straining(p) && TimeSlowService.hasActiveField(p)
                        && p.getHealth() < p.getMaxHealth(), "Past an empty bar the field holds and costs health ("
                        + p.getHealth() + ")"));
            }
            case 212 -> pending = "03-red-edge-high-health.png";
            case 215 -> server(p -> p.setHealth(7));
            case 232 -> pending = "04-red-edge-low-health.png";
            case 235 -> server(p -> p.setHealth(3.4F));
            case 241 -> pending = "05-red-edge-last-hearts.png";
            // Keep holding: at one heart the body gives out.
            case 300 -> {
                pending = "06-collapsed-daze.png";
                server(p -> PreviewQuiet.check(TAG, OverexertionService.collapsed(p) && !TimeSlowService.hasActiveField(p)
                        && p.isAlive() && p.getHealth() >= OverexertionService.FLOOR,
                        "The body gave out at one heart and the field ended (" + p.getHealth() + ")"));
            }
            case 305 -> {
                // The body as others see it: this client's own daze view stood down for the shot (the server still
                // holds the body on the ground, and LaidFlat lays it flat for everyone watching; here the forced pose
                // is put back by hand, since clearing the view stood this client's body up).
                com.jayptucker.heroesevolved.client.DazeView.clear();
                mc.player.setForcedPose(net.minecraft.world.entity.Pose.SLEEPING);
                mc.options.hideGui = true;
                camera(STAGE.add(2.6, 1.4, 1.8), STAGE.add(0, 0.3, 0.2));
            }
            case 312 -> pending = "07-collapsed-body.png";
            // Flight past an empty bar.
            case 360 -> server(p -> {
                reset(p, ModAbilities.FLIGHT_ID);
                p.teleportTo(p.serverLevel(), STAGE.x, STAGE.y + 6, STAGE.z, 0, 0);
                p.setOnGround(false);
                FlightService.toggleFlight(p);
            });
            // The last stamina spent on a move mid-air: recovery pauses, the next pulse finds nothing, and from then on
            // the body pays (recovery stays held while it strains).
            case 375 -> server(p -> PlayerEnergyService.consumeUpTo(p, 999));
            case 380 -> camera(STAGE.add(1.2, 7.8, 1.9), STAGE.add(0, 7.5, 0));
            case 430 -> {
                pending = "08-flight-overexerting.png";
                server(p -> PreviewQuiet.check(TAG, OverexertionService.straining(p) && FlightService.hasActiveSession(p)
                        && !p.onGround(), "Flight keeps you up past an empty bar (straining " + OverexertionService.straining(p)
                        + ", flying " + FlightService.hasActiveSession(p) + ", y " + (p.getY() - STAGE.y) + ")"));
            }
            case 460 -> {
                PreviewQuiet.check(TAG, photos == SHOTS, photos + "/" + SHOTS + " photographs");
                PreviewQuiet.quit();
            }
            default -> {}
        }
        if (age % 20 == 0 && age < 140) ClientScreenTintState.clear();
    }

    @SubscribeEvent
    public static void frame(RenderFrameEvent.Post event) {
        if (pending == null || !on()) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            photos++;
        } catch (Exception e) {
            PreviewQuiet.report(TAG + " FAIL: " + e);
        }
        pending = null;
    }
}
