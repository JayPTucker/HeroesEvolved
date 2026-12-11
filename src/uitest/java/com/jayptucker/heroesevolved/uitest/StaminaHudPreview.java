package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.AbilitySlot;
import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.AbilityUseService;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.energy.StaminaDrain;
import com.jayptucker.heroesevolved.input.ModKeyMappings;
import com.jayptucker.heroesevolved.network.ClientLoadout;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.skills.Loadout;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.time.TimeStopService;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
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
import net.neoforged.neoforge.network.PacketDistributor;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Consumer;

/**
 * Photographs the stamina bar in each of its states (full, just spent, recovering, Still World held, low, refused) into
 * {@code build/stamina-preview/screenshots/}, then the room it keeps in the HUD ({@code gui/HudRoom}): air bubbles, a
 * mount's hearts and the action bar pushed above it, the ability keys moved by the client config, and Simple Voice
 * Chat's group heads sent below the keys. Then closes. Flag {@code heroes.preview.stamina}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class StaminaHudPreview {
    private static final int STAGE = 150;
    private static boolean started;
    private static int startup, age;
    private static String capture;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.stamina"); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayer(id)));
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.guiScale().set(2);
            mc.resizeDisplay();
            mc.options.renderDistance().set(4);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Stamina-" + System.currentTimeMillis(),
                    new LevelSettings("Stamina Preview", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(73L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (age >= 100) mc.getToasts().clear();
        ++age;
        if (age == 104) { server(mc, com.jayptucker.heroesevolved.story.prologue.PrologueService::skip); return; }
        if (age == 110) {
            mc.options.setCameraType(CameraType.FIRST_PERSON);
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
            var power = ModAbilities.TIME_MANIPULATION_ID;
            server(mc, p -> {
                CryoChamberService.release(p);
                p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().assignDormant(power).unlock(power));
                p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(power));
                PlayerProgressionService.setPowerLevel(p, 15);
                p.setGameMode(GameType.SURVIVAL);
                var world = p.getServer().overworld();
                world.setChunkForced(STAGE >> 4, STAGE >> 4, true);
                world.setDayTime(6000);
                p.teleportTo(world, STAGE + .5, -60, STAGE + .5, 0, 10);
                PlayerEnergyService.restore(p, 999);
                com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
                PlayerEnergyService.sendNow(p);
                System.out.println("STAMINA_PREVIEW staged in " + p.level().dimension().location() + " on "
                        + world.getBlockState(p.blockPosition().below()));
            });
            return;
        }
        if (age % 20 == 0) com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
        String stillWorld = Loadout.base(AbilitySlot.TERTIARY);
        switch (age) {
            case 195 -> {
                if (!ClientLoadout.onKey(3).equals(stillWorld)) throw new IllegalStateException("Still World is not on key 3");
            }
            case 200 -> capture = "stamina-1-full.png";
            case 210 -> server(mc, p -> PlayerEnergyService.tryConsume(p, 45));
            case 214 -> capture = "stamina-2-just-spent.png";
            case 270 -> capture = "stamina-3-recovering.png";
            case 290 -> ModKeyMappings.ABILITY_3.setDown(true);
            case 292 -> ModKeyMappings.ABILITY_3.setDown(false);
            case 300 -> server(mc, p -> {
                if (!StaminaDrain.active(p, TimeStopService.DRAIN)) throw new IllegalStateException("Pressing key 3 did not cast Still World");
                System.out.println("STAMINA_PREVIEW key 3 cast Still World");
            });
            case 330 -> capture = "stamina-4-still-world.png";
            case 332 -> { mc.options.guiScale().set(3); mc.resizeDisplay(); }
            case 334 -> capture = "ability-hud-scale3.png";
            case 336 -> { mc.options.guiScale().set(2); mc.resizeDisplay(); }
            case 340 -> server(mc, p -> AbilityUseService.activateAssignedAction(p, AbilitySlot.TERTIARY, false));
            case 345 -> server(mc, p -> PlayerEnergyService.tryConsume(p, Math.max(0, PlayerEnergyService.getEnergy(p) - 22)));
            case 352 -> capture = "stamina-5-low.png";
            case 380 -> server(mc, p -> {
                com.jayptucker.heroesevolved.cooldown.CooldownService.clearAll(p);
                PlayerEnergyService.tryConsume(p, PlayerEnergyService.getEnergy(p));
                System.out.println("STAMINA_PREVIEW refused " + AbilityUseService.activateAssignedAction(p, AbilitySlot.TERTIARY, false));
            });
            case 382 -> capture = "stamina-6-refused.png";
            case 400 -> server(mc, p -> {
                var power = ModAbilities.SUPERSPEED_ID;
                p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(power));
                com.jayptucker.heroesevolved.ability.service.PlayerAbilityService.replaceWithAbility(p, power);
                PlayerProgressionService.setPowerLevel(p, 20);
                com.jayptucker.heroesevolved.cooldown.CooldownService.clearAll(p);
                PlayerEnergyService.restore(p, 999);
                com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
                PlayerEnergyService.sendNow(p);
            });
            case 410 -> ModKeyMappings.ABILITY_4.setDown(true);
            case 430 -> server(mc, p -> {
                boolean paid = StaminaDrain.active(p, "speed_cyclone")
                        && com.jayptucker.heroesevolved.speed.SpeedKit.cycloning(p)
                        && PlayerEnergyService.getStamina(p) < PlayerEnergyService.getMaximumEnergy(p);
                PreviewQuiet.report("STAMINA_PREVIEW held Cyclone " + (paid ? "PASS" : "FAIL"));
                if (paid) PlayerEnergyService.sendNow(p);
            });
            case 434 -> capture = "stamina-7-held-cyclone.png";
            case 440 -> ModKeyMappings.ABILITY_4.setDown(false);
            // The Super gauge at the end of the tiles: an Offense class at Super Level III (Level 20, 8 casts), filling,
            // full and cast; then the Defense class at Super Level V.
            case 450 -> server(mc, p -> {
                StaminaDrain.stop(p, "speed_cyclone");
                boolean chosen = com.jayptucker.heroesevolved.skills.SkillTreeService.purchase(p, "superspeed_lightning_flurry");
                com.jayptucker.heroesevolved.combat.UltimateCommands.casts(p, 8);
                com.jayptucker.heroesevolved.combat.SuperMeter.set(p, 63);
                PlayerEnergyService.restore(p, 999);
                PlayerEnergyService.sendNow(p);
                PreviewQuiet.report("STAMINA_PREVIEW chose a class " + (chosen ? "PASS" : "FAIL"));
                int level = com.jayptucker.heroesevolved.combat.SuperMeter.rank(p);
                PreviewQuiet.report("STAMINA_PREVIEW Super Level III " + (level == 3 ? "PASS" : "FAIL " + level));
            });
            case 470 -> capture = "super-gauge-1-filling.png";
            case 474 -> server(mc, p -> com.jayptucker.heroesevolved.combat.SuperMeter.set(p, com.jayptucker.heroesevolved.combat.SuperMeter.FULL));
            case 479 -> capture = "super-gauge-2-flare.png";
            case 500 -> capture = "super-gauge-3-full.png";
            case 502 -> { mc.options.guiScale().set(3); mc.resizeDisplay(); }
            case 504 -> capture = "super-gauge-4-scale3.png";
            case 506 -> { mc.options.guiScale().set(2); mc.resizeDisplay(); }
            // The Super key casts it: a Defense class, which needs no foe in front of it.
            case 510 -> server(mc, p -> {
                com.jayptucker.heroesevolved.skills.SkillTreeService.purchase(p, "superspeed_phase_blur");
                com.jayptucker.heroesevolved.combat.SuperMeter.set(p, com.jayptucker.heroesevolved.combat.SuperMeter.FULL);
            });
            case 520 -> ModKeyMappings.SUPER.setDown(true);
            case 522 -> ModKeyMappings.SUPER.setDown(false);
            case 530 -> server(mc, p -> {
                boolean cast = com.jayptucker.heroesevolved.combat.Ultimates.running(p)
                        && com.jayptucker.heroesevolved.combat.SuperMeter.charge(p) < 1;
                PreviewQuiet.report("STAMINA_PREVIEW Super key cast " + (cast ? "PASS" : "FAIL"));
            });
            case 534 -> capture = "super-gauge-5-cast.png";
            // 25 casts at Level 20: Super Level V, all five marks lit.
            case 540 -> server(mc, p -> {
                com.jayptucker.heroesevolved.combat.UltimateCommands.casts(p, 25);
                com.jayptucker.heroesevolved.combat.SuperMeter.set(p, 40);
                int level = com.jayptucker.heroesevolved.combat.SuperMeter.rank(p);
                PreviewQuiet.report("STAMINA_PREVIEW Super Level V " + (level == 5 ? "PASS" : "FAIL " + level));
            });
            case 552 -> capture = "super-gauge-6-level5.png";
            case 556 -> { mc.options.guiScale().set(3); mc.resizeDisplay(); }
            case 560 -> capture = "super-gauge-7-level5-scale3.png";
            // The Shanti strain: a fever, strained eyes and a silenced power, then the cure.
            case 566 -> { mc.options.guiScale().set(2); mc.resizeDisplay(); }
            case 770 -> server(mc, p -> {
                StaminaDrain.stop(p, "speed_cyclone");
                p.getInventory().setItem(0, new net.minecraft.world.item.ItemStack(com.jayptucker.heroesevolved.registry.ModItems.SHANTI_STRAIN.get(), 8));
                p.getInventory().setItem(1, new net.minecraft.world.item.ItemStack(com.jayptucker.heroesevolved.registry.ModItems.SHANTI_CURE.get(), 3));
                p.getInventory().selected = 0;
                boolean caught = com.jayptucker.heroesevolved.formula.ShantiService.infect(p, null);
                PreviewQuiet.report("STAMINA_PREVIEW shanti caught " + (caught ? "PASS" : "FAIL"));
                PlayerEnergyService.restore(p, 999);
                PlayerEnergyService.tryConsume(p, PlayerEnergyService.getEnergy(p) / 3);
                PlayerEnergyService.sendNow(p);
            });
            case 790 -> capture = "shanti-1-fever.png";
            case 796 -> server(mc, p -> {
                com.jayptucker.heroesevolved.formula.ShantiService.worsen(p);
                PlayerEnergyService.sendNow(p);
            });
            case 1070 -> server(mc, p -> {
                com.jayptucker.heroesevolved.formula.ShantiService.worsen(p);
                PlayerEnergyService.sendNow(p);
            });
            case 1350 -> server(mc, p -> {
                boolean silent = com.jayptucker.heroesevolved.dampener.Dampening.dampened(p)
                        && com.jayptucker.heroesevolved.formula.ShantiService.stage(p) == com.jayptucker.heroesevolved.formula.ShantiService.Stage.SILENCED;
                PreviewQuiet.report("STAMINA_PREVIEW shanti silenced " + (silent ? "PASS" : "FAIL"));
                com.jayptucker.heroesevolved.formula.ShantiService.cure(p);
                PlayerEnergyService.sendNow(p);
            });
            case 1370 -> capture = "shanti-4-cured.png";
            // The room the HUD keeps (gui/HudRoom). Under water: the air bubbles go above the bar.
            case 1380 -> server(mc, p -> {
                var world = p.serverLevel();
                var feet = p.blockPosition();
                for (int dy = 0; dy < 3; dy++)
                    for (int dx = -1; dx <= 1; dx++)
                        for (int dz = -1; dz <= 1; dz++)
                            world.setBlockAndUpdate(feet.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.WATER.defaultBlockState());
                p.setAirSupply(p.getMaxAirSupply() * 2 / 3);
                PlayerEnergyService.restore(p, 999);
                PlayerEnergyService.tryConsume(p, 30);
                PlayerEnergyService.sendNow(p);
            });
            case 1392 -> capture = "room-1-air.png";
            // On a horse: its hearts take the hunger bar's place and go above the stamina bar.
            case 1396 -> server(mc, p -> {
                var world = p.serverLevel();
                var feet = p.blockPosition();
                for (int dy = 0; dy < 3; dy++)
                    for (int dx = -1; dx <= 1; dx++)
                        for (int dz = -1; dz <= 1; dz++)
                            world.setBlockAndUpdate(feet.offset(dx, dy, dz), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState());
                p.setAirSupply(p.getMaxAirSupply());
                var horse = net.minecraft.world.entity.EntityType.HORSE.create(world);
                horse.moveTo(p.getX(), p.getY(), p.getZ(), p.getYRot(), 0);
                horse.setTamed(true);
                world.addFreshEntity(horse);
                p.startRiding(horse, true);
            });
            case 1412 -> mc.gui.setOverlayMessage(net.minecraft.network.chat.Component.literal("The action bar clears the stamina bar"), false);
            case 1416 -> capture = "room-2-mount-action-bar.png";
            case 1420 -> {
                server(mc, p -> p.stopRiding());
                com.jayptucker.heroesevolved.config.ClientVisualSettings.HUD_KEYS_Y.set(72);
            }
            case 1430 -> capture = "room-3-keys-moved.png";
            case 1432 -> {
                // Simple Voice Chat's heads: our handler merged into its draw, and its default corner sent below the keys.
                boolean merged = false;
                try {
                    for (var method : Class.forName("de.maxhenkel.voicechat.voice.client.GroupChatManager").getDeclaredMethods())
                        merged |= method.getName().contains("clearKeys");
                } catch (ClassNotFoundException missing) {
                    System.out.println("STAMINA_PREVIEW no Simple Voice Chat on the classpath");
                }
                PreviewQuiet.report("STAMINA_PREVIEW voice heads mixin applied " + (merged ? "PASS" : "FAIL"));
                double moved = com.jayptucker.heroesevolved.gui.HudRoom.belowKeys(4, 4);
                double away = com.jayptucker.heroesevolved.gui.HudRoom.belowKeys(4, -20);
                PreviewQuiet.report("STAMINA_PREVIEW voice heads below keys " + (moved > 72 + 32 && away == -20 ? "PASS" : "FAIL " + moved + " " + away));
                com.jayptucker.heroesevolved.config.ClientVisualSettings.HUD_KEYS_Y.set(8);
            }
            case 1440 -> PreviewQuiet.quit();
            default -> { }
        }
        // Strained eyes come in episodes: shoot each stage at an episode's height.
        int shown = com.jayptucker.heroesevolved.client.ShantiView.stage();
        float strain = com.jayptucker.heroesevolved.client.ShantiView.strain(mc.player.tickCount, shown);
        if (age > 800 && age < 1060 && shown == 2 && !strainShot && strain > .8F) { strainShot = true; capture = "shanti-2-strain.png"; }
        if (age > 1080 && age < 1340 && shown == 3 && !silentShot && strain > .95F) { silentShot = true; capture = "shanti-3-silenced.png"; }
    }

    private static boolean strainShot, silentShot;

    @SubscribeEvent public static void frame(RenderFrameEvent.Post event) {
        if (capture == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            Path out = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            System.out.println("STAMINA_CAPTURE " + capture);
        } catch (Exception ex) { throw new RuntimeException(ex); }
        capture = null;
    }
}
