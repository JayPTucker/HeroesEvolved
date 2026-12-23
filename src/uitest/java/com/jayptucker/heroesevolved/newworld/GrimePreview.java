package com.jayptucker.heroesevolved.newworld;

import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.client.newworld.GrimeClient;
import com.jayptucker.heroesevolved.network.ClientArmPoseState;
import com.jayptucker.heroesevolved.network.ClientScreenTintState;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import com.jayptucker.heroesevolved.worldwalking.WorldwalkingPreviewLink;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * The fall's dirt and blood on players (newworld/Grime, render/LastDayGrimeLayer), standing on a flat world: four of them
 * just landed, one with each set of cuts, from the front, the back and close up; the same four through their day; in two
 * pieces of armor; and your own hands, idle, in a gesture and on Hiro's sword. {@code ./gradlew runClient --init-script tools/grime-preview.init.gradle};
 * photographs in {@code build/grime-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class GrimePreview {
    private static final double X = 200.5, Y = -60, Z = 200.5;
    private static boolean started;
    private static int startup, age;
    private static String capture;
    private static final List<ServerPlayer> MATES = new ArrayList<>();

    private static void server(Consumer<ServerPlayer> task) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        mc.getSingleplayerServer().execute(() -> PreviewQuiet.guard("grime", () -> task.accept(mc.getSingleplayerServer().getPlayerList().getPlayer(id))));
    }

    /** An id that is given these cuts (and the other dirt from whoever is beside them), and one of the game's own skins that nobody before it wears. */
    private static UUID id(int cuts) {
        for (long n = 0; ; n++) {
            UUID id = new UUID(0x5EED_0000_0000_4000L + cuts * 131L, 0x8000_0000_0000_0000L + n);
            if (Math.floorMod(id.hashCode() >> 7, 8) == cuts + cuts % 2 * 4 && Math.floorMod(id.hashCode(), 18) == new int[]{1, 3, 15, 7}[cuts]) return id;
        }
    }

    private static void look(double x, double y, double z, double atX, double atY, double atZ) {
        TempestCamera.fix(new Vec3(X + x, Y + y, Z + z), new Vec3(X + atX, Y + atY, Z + atZ));
    }

    /** Each of the four as long after their landing as {@code ages} says. */
    private static void aged(int... ages) {
        server(p -> {
            for (int i = 0; i < MATES.size(); i++) {
                Grime.struck(MATES.get(i), false);
                if (ages[i] > 0) older(MATES.get(i), ages[i]);
            }
        });
    }

    private static void older(ServerPlayer p, int by) {
        var data = NewWorldData.get(p.getServer());
        data.grimy(p.getUUID(), p.getServer().overworld().getGameTime() - by);
        net.neoforged.neoforge.network.PacketDistributor.sendToAllPlayers(
                new com.jayptucker.heroesevolved.network.GrimePayload(p.getUUID(), true, data.grimy().get(p.getUUID())));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("heroes.preview.grime")) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(8);
            mc.options.fov().set(70);
            mc.options.getSoundSourceOptionInstance(net.minecraft.sounds.SoundSource.MASTER).set(0D);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Grime-" + System.currentTimeMillis(),
                    new LevelSettings("Grime Preview", GameType.SURVIVAL, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(73, false, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        age++;
        if (age % 20 == 0) {
            ClientScreenTintState.clear();
            mc.getToasts().clear();
        }
        if (age == 60) server(PrologueService::skip);
        if (age == 76) server(p -> {
            CryoChamberService.release(p);
            p.removeAllEffects();
            var world = p.getServer().overworld();
            world.setDayTime(3500);
            p.teleportTo(world, X, Y, Z + 8, 180, 5);
            p.getInventory().clearContent();
        });
        if (age == 200) server(p -> {
            p.removeAllEffects();
            // Turned a little, so the light falls across them.
            for (int i = 0; i < 4; i++) MATES.add(WorldwalkingPreviewLink.other(p.serverLevel(), new Vec3(X + (i - 1.5) * 1.5, Y, Z), 14,
                    "Fell" + i, ModAbilities.PYROKINESIS_ID, id(i)));
        });
        switch (age) {
            case 220 -> { mc.options.hideGui = true; mc.options.setCameraType(CameraType.THIRD_PERSON_BACK); look(0, 1.5, 4.6, 0, .95, 0); }
            case 235 -> { check(false); capture = "1-before.png"; }
            case 237 -> aged(0, 0, 0, 0);
            case 250 -> { check(true); capture = "2-landed-front.png"; }
            case 252 -> look(-2.25 + .5, 1.6, 1.9, -2.25, 1.15, 0);
            case 256 -> capture = "3-close-0.png";
            case 258 -> look(-.75 + .5, 1.6, 1.9, -.75, 1.15, 0);
            case 262 -> capture = "3-close-1.png";
            case 264 -> look(.75 + .5, 1.6, 1.9, .75, 1.15, 0);
            case 268 -> capture = "3-close-2.png";
            case 270 -> look(2.25 + .5, 1.6, 1.9, 2.25, 1.15, 0);
            case 274 -> capture = "3-close-3.png";
            case 276 -> look(0, 1.7, -4.4, 0, .95, 0);
            case 280 -> capture = "4-landed-back.png";
            case 282 -> look(3.4, 2.7, 1.2, 1.4, 1.1, 0);
            case 286 -> capture = "5-from-over-them.png";
            // One day: an hour in, noon, dusk and the last of it.
            case 288 -> { aged(3_000, 9_000, 18_000, 23_400); look(0, 1.5, 4.6, 0, .95, 0); }
            case 300 -> capture = "6-through-the-day.png";
            case 302 -> {
                aged(0, 0, 0, 0);
                server(p -> {
                    for (ServerPlayer m : MATES) {
                        // (Nothing ticks them, so nothing else tells the client what they put on.)
                        m.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.IRON_CHESTPLATE));
                        m.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
                        p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEquipmentPacket(m.getId(), List.of(
                                com.mojang.datafixers.util.Pair.of(EquipmentSlot.CHEST, m.getItemBySlot(EquipmentSlot.CHEST)),
                                com.mojang.datafixers.util.Pair.of(EquipmentSlot.FEET, m.getItemBySlot(EquipmentSlot.FEET)))));
                    }
                });
            }
            case 316 -> capture = "7-in-armor.png";
            case 318 -> {
                TempestCamera.fix(null, null);
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                server(p -> Grime.struck(p, false));
                mc.options.hideGui = false;
                mc.player.setXRot(12);
            }
            case 345 -> capture = "8-your-hand.png";
            case 347 -> server(p -> older(p, 12_000));
            case 357 -> capture = "8a-your-hand-by-noon.png";
            // Both hands in a power's gesture, then on Hiro's sword: each is drawn in a place of its own.
            case 359 -> { server(p -> older(p, 0)); ClientArmPoseState.set(mc.player.getId(), ArmPose.KINETIC_PIN, 30); }
            case 369 -> capture = "8b-a-gesture.png";
            case 395 -> server(p -> p.getInventory().setItem(0, new ItemStack(com.jayptucker.heroesevolved.registry.ModItems.HIRO_SWORD.get())));
            case 425 -> capture = "8c-hiros-sword.png";
            case 427 -> ClientArmPoseState.set(mc.player.getId(), ArmPose.KATANA_KARATAKE, com.jayptucker.heroesevolved.sword.Katana.length(ArmPose.KATANA_KARATAKE));
            case 430 -> capture = "8d-its-cut.png";
            case 440 -> { server(p -> p.getInventory().clearContent()); mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT); }
            case 455 -> capture = "9-you.png";
            case 457 -> server(Grime::clean);
            case 469 -> { PreviewQuiet.check("GRIME_CLEAN", GrimeClient.age(mc.player, 0) < 0, "clean again"); capture = "9a-you-clean.png"; }
            case 477 -> PreviewQuiet.quit();
            default -> { }
        }
    }

    private static void check(boolean dirty) {
        var mc = Minecraft.getInstance();
        PreviewQuiet.check("GRIME_FOUR", MATES.size() == 4, "four of them to look at");
        for (ServerPlayer m : List.copyOf(MATES)) {
            var seen = mc.level.getPlayerByUUID(m.getUUID());
            PreviewQuiet.check("GRIME_" + (dirty ? "ON" : "OFF"), seen != null && GrimeClient.age(seen, 0) >= 0 == dirty,
                    m.getGameProfile().getName() + (dirty ? " is covered in it" : " is clean before the fall"));
        }
    }

    @SubscribeEvent
    public static void frame(RenderFrameEvent.Post event) {
        if (capture == null) return;
        var mc = Minecraft.getInstance();
        try (var shot = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            var f = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
            Files.createDirectories(f.getParent());
            shot.writeToFile(f);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        capture = null;
    }
}
