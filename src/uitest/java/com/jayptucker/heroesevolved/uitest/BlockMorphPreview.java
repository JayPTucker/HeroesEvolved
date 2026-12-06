package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.BlockFormClient;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.shapeshift.ShapeshiftBlocks;
import com.jayptucker.heroesevolved.shapeshift.ShapeshiftForm;
import com.jayptucker.heroesevolved.shapeshift.ShapeshiftService;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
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
 * Block forms (Trello #219): studying a stone block in a wall, walking as stone, settling into the wall's gap after
 * three seconds (front and oblique), settling off-grid in an open field beside real stone, an oak log beside a log
 * pile, waking with a step, first person and the form wheel. Staged 1600 blocks out in the overworld.
 *
 * <pre>./gradlew runClient --init-script tools/block-morph-preview.init.gradle</pre>
 * Screenshots go to build/block-morph-preview/screenshots.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class BlockMorphPreview {
    private static final int X = 1600, Y = -60, Z = 1600;
    private static boolean started;
    private static int ticks, worldTicks;
    private static String pending;

    private static void onServer(Minecraft mc, Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayer(mc.player.getUUID())));
    }

    private static void shot(String name) { pending = "block-morph-" + name + ".png"; }

    private static void camera(double x, double y, double z, double lx, double ly, double lz) {
        TempestCamera.fix(new Vec3(X + x, Y + y, Z + z), new Vec3(X + lx, Y + ly, Z + lz));
    }

    private static void put(ServerLevel level, int x, int y, int z, Block block) {
        level.setBlockAndUpdate(new BlockPos(X + x, Y + y, Z + z), block.defaultBlockState());
    }

    private static void stage(ServerPlayer p) {
        ServerLevel level = p.getServer().overworld();
        for (int cx = (X - 16) >> 4; cx <= (X + 24) >> 4; cx++)
            for (int cz = (Z - 16) >> 4; cz <= (Z + 24) >> 4; cz++) level.setChunkForced(cx, cz, true);
        for (int dx = -10; dx <= 12; dx++)
            for (int dz = -6; dz <= 16; dz++) {
                put(level, dx, -1, dz, Blocks.GRASS_BLOCK);
                for (int dy = 0; dy <= 4; dy++) put(level, dx, dy, dz, Blocks.AIR);
            }
        // The wall: two courses of stone with a gap at the foot (x 0), backed so the gap is a niche.
        for (int dx = -3; dx <= 3; dx++) {
            if (dx != 0) put(level, dx, 0, 6, Blocks.STONE);
            put(level, dx, 1, 6, Blocks.STONE);
            put(level, dx, 0, 7, Blocks.STONE);
        }
        // The field: a couple of real stones and a log pile to stand beside.
        put(level, 6, 0, 11, Blocks.STONE);
        put(level, 6, 0, 12, Blocks.STONE);
        put(level, 6, 1, 12, Blocks.STONE);
        for (int dz = 13; dz <= 15; dz++) { put(level, 2, 0, dz, Blocks.OAK_LOG); put(level, 4, 0, dz, Blocks.OAK_LOG); }
        put(level, 2, 1, 14, Blocks.OAK_LOG);
        System.out.println("BLOCK_MORPH staged in " + level.dimension().location() + " on " + level.getBlockState(new BlockPos(X, Y - 1, Z)));
    }

    private static void at(ServerPlayer p, double x, double z, float yaw, float pitch) {
        p.teleportTo(p.getServer().overworld(), X + x, Y, Z + z, yaw, pitch);
        p.setDeltaMovement(Vec3.ZERO);
    }

    private static void check(ServerPlayer p, String what, boolean settled) {
        BlockPos cell = ShapeshiftBlocks.cell(p);
        PreviewQuiet.check("BLOCK_MORPH", ShapeshiftBlocks.settled(p) == settled, what + " (settled=" + ShapeshiftBlocks.settled(p)
                + " cell=" + cell + " at=" + p.position() + " still=" + ShapeshiftBlocks.stillTicks(p) + " ground=" + p.onGround()
                + " passenger=" + p.isPassenger() + " water=" + p.isInWater() + " swim=" + p.isSwimming() + ")");
        if (settled && cell != null)
            PreviewQuiet.check("BLOCK_MORPH", p.position().distanceTo(Vec3.atBottomCenterOf(cell)) < 1.0E-3, what + ": snapped to its cell");
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!Boolean.getBoolean("heroes.preview.blockmorph")) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("BlockMorph-" + System.currentTimeMillis(),
                    new LevelSettings("Block morph preview", GameType.CREATIVE, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(77L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        mc.getToasts().clear();
        int t = ++worldTicks;
        switch (t) {
            case 150 -> onServer(mc, p -> {
                p.getServer().overworld().setDayTime(6000);
                p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                        .assignDormant(ModAbilities.SHAPESHIFTING_ID).unlock(ModAbilities.SHAPESHIFTING_ID));
                p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.SHAPESHIFTING_ID));
                PlayerProgressionService.setPowerLevel(p, 20);
                PlayerEnergyService.setUnlimitedEnergy(p, true);
                com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
                stage(p);
                // Facing the wall's stone just right of the gap.
                at(p, .5, 2.5, -14, 16);
            });
            case 175 -> onServer(mc, p -> { p.removeAllEffects(); p.getAbilities().flying = false; p.onUpdateAbilities(); });
            case 180 -> {
                mc.options.hideGui = true;
                mc.gui.getChat().clearMessages(false);
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                camera(4.5, 2.2, 2.0, 1.0, .9, 5.5);
            }
            case 186 -> onServer(mc, p -> PreviewQuiet.check("BLOCK_MORPH", ShapeshiftService.study(p), "a press studies the stone in sight"));
            case 196 -> shot("01-study");
            case 215 -> onServer(mc, p -> {
                ShapeshiftForm worn = ShapeshiftService.worn(p);
                PreviewQuiet.check("BLOCK_MORPH", worn != null && worn.key().equals("block:minecraft:stone"), "wearing stone: " + worn);
            });
            case 218 -> shot("02-stone");
            // Walk into the gap in the wall.
            case 222 -> onServer(mc, p -> at(p, .5, 3.4, 0, 0));
            case 226 -> { camera(4.5, 1.6, 3.0, .5, .5, 4.5); mc.options.keyUp.setDown(true); }
            case 236 -> shot("03-walking");
            case 262 -> mc.options.keyUp.setDown(false);
            case 266 -> { camera(.5, 1.5, 1.2, .5, .6, 6.5); onServer(mc, p -> check(p, "moments after stopping", false)); }
            case 268 -> shot("04-niche-not-yet");
            case 342 -> onServer(mc, p -> check(p, "three seconds still in the niche", true));
            case 345 -> PreviewQuiet.check("BLOCK_MORPH", BlockFormClient.settled(mc.player.getId()), "the client draws it settled");
            case 350 -> shot("05-niche-settled-front");
            case 352 -> camera(3.6, 2.4, 2.6, .5, .6, 6.5);
            case 356 -> shot("06-niche-settled-oblique");
            // The open field: off the grid beside two real stones.
            case 360 -> { onServer(mc, p -> at(p, 4.27, 11.31, 90, 0)); camera(4.9, 2.6, 7.2, 5.2, .5, 11.6); }
            case 370 -> shot("07-field-not-yet");
            case 436 -> onServer(mc, p -> check(p, "three seconds still in the field", true));
            case 442 -> shot("08-field-settled");
            // An oak log beside the log pile.
            case 446 -> onServer(mc, p -> { at(p, 3.5, 14.5, 0, 0); ShapeshiftService.morph(p, ShapeshiftForm.of(Blocks.OAK_LOG.defaultBlockState())); });
            case 450 -> camera(3.5, 2.6, 10.6, 3.2, .5, 14.2);
            case 530 -> onServer(mc, p -> check(p, "an oak log settled by the pile", true));
            case 536 -> shot("09-log-settled");
            case 540 -> onServer(mc, p -> at(p, 3.5, 14.5 + .7, 0, 0));
            case 544 -> onServer(mc, p -> check(p, "a step wakes it", false));
            case 548 -> shot("10-woken");
            case 552 -> { TempestCamera.fix(null, null); mc.options.setCameraType(CameraType.FIRST_PERSON); mc.options.hideGui = false; }
            case 560 -> shot("11-first-person");
            case 564 -> onServer(mc, ShapeshiftService::openWheel);
            case 576 -> shot("12-wheel");
            case 580 -> { mc.setScreen(null); onServer(mc, ShapeshiftService::forget); }
            case 590 -> PreviewQuiet.quit();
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
            System.out.println("BLOCK_MORPH_CAPTURE " + pending);
        } catch (Exception ex) { throw new RuntimeException(ex); }
        pending = null;
    }
}
