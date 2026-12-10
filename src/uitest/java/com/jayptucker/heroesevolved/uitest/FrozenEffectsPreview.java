package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.styles.Piece;
import com.jayptucker.heroesevolved.time.TimeStopService;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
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
import java.util.function.Consumer;

/**
 * Trello #292: a jolt and a frost blast already in the air when time stops hang where they are, and go on when it runs
 * again. Someone else (unseen here: the shots come from two stands) casts both; the local player stops time three ticks
 * later. Each piece's own clock is read at the start and 1.5 s into the stop: it must not have moved.
 * <pre>./gradlew runClient --init-script tools/frozen-effects-preview.init.gradle</pre>
 * Photographs land in {@code build/frozen-effects-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class FrozenEffectsPreview {
    private static final int X = 1600, Y = -60;
    private static boolean started;
    private static int ticks, world, photos;
    private static String pending;
    private static float arcAt = -1, blastAt = -1;

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> PreviewQuiet.guard("FROZEN_EFFECTS", () -> action.accept(server.getPlayerList().getPlayer(mc.player.getUUID()))));
    }

    private static void check(String what, boolean ok) { PreviewQuiet.check("FROZEN_EFFECTS", ok, what); }

    private static float age(Piece piece) {
        var running = SetPieceClient.running(piece);
        return running.isEmpty() ? -1 : running.getFirst().age(0);
    }

    private static Vec3 from(int side) { return new Vec3(X + 3.5 * side, Y + 1.5, 6); }
    private static Vec3 to(int side) { return new Vec3(X + 3.5 * side, Y + 1, 15); }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("heroes.preview.frozeneffects")) return;
        var mc = Minecraft.getInstance();
        if (!started && ++ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.chatVisibility().set(net.minecraft.world.entity.player.ChatVisiblity.HIDDEN);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("FrozenEffects-" + System.currentTimeMillis(),
                    new LevelSettings("Frozen effects", GameType.CREATIVE, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(92L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null) return;
        mc.getToasts().clear();
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        switch (++world) {
            case 150 -> server(mc, p -> {
                PrologueService.skip(p);
                // Still World ends at once for anyone who doesn't wield Space-Time.
                var time = com.jayptucker.heroesevolved.ability.registry.ModAbilities.TIME_MANIPULATION_ID;
                p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.PLAYER_ABILITIES,
                        com.jayptucker.heroesevolved.ability.data.PlayerAbilityData.empty().assignDormant(time).unlock(time));
                p.setData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY,
                        p.getData(com.jayptucker.heroesevolved.data.ModDataAttachments.POWER_INTRO_HISTORY).with(time));
                com.jayptucker.heroesevolved.progression.PlayerProgressionService.setLevel(p, 10);
                com.jayptucker.heroesevolved.energy.PlayerEnergyService.restore(p, 999);
                com.jayptucker.heroesevolved.network.PlayerPowerSyncService.sync(p);
                var level = p.serverLevel();
                level.setDayTime(6000);
                for (int dx = -8; dx <= 8; dx++) for (int dz = -4; dz <= 20; dz++)
                    level.setBlockAndUpdate(new BlockPos(X + dx, Y - 1, dz), Blocks.SMOOTH_STONE.defaultBlockState());
                p.teleportTo(level, X + .5, Y, -2.5, 0, 0);
                for (int side : new int[]{-1, 1}) {
                    var target = EntityType.HUSK.create(level);
                    target.moveTo(X + 3.5 * side, Y, 15, 180, 0);
                    target.setNoAi(true);
                    target.getPersistentData().putBoolean(com.jayptucker.heroesevolved.gifted.GiftedMobs.ROLLED, true);
                    level.addFreshEntity(target);
                    var stand = EntityType.ARMOR_STAND.create(level);
                    stand.moveTo(X + 3.5 * side, Y, 5.4, 0, 0);
                    level.addFreshEntity(stand);
                }
            });
            case 190 -> {
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                mc.options.hideGui = true;
                TempestCamera.fix(new Vec3(X + 13, Y + 3.5, 10.5), new Vec3(X, Y + 1, 10.5));
            }
            case 200 -> server(mc, p -> {
                SetPiecePayload.send(p.serverLevel(), Piece.ELECTRO_ARC, from(-1), to(-1), 1.2F, null);
            });
            // The frost blast is a stream, each piece six ticks long: one in mid-flight as the stop reaches the screen.
            case 203 -> server(mc, p -> {
                SetPiecePayload.send(p.serverLevel(), Piece.CRYO_BLAST, from(1), to(1), 1, null);
                TimeStopService.start(p, 5);
            });
            case 212 -> { arcAt = age(Piece.ELECTRO_ARC); blastAt = age(Piece.CRYO_BLAST); pending = "01-stopped"; }
            case 238 -> {
                float arc = age(Piece.ELECTRO_ARC), blast = age(Piece.CRYO_BLAST);
                PreviewQuiet.report("FROZEN_EFFECTS ages at the stop " + arcAt + " / " + blastAt + ", 1.5 s later " + arc + " / " + blast);
                check("the jolt is still there and hasn't moved", arcAt >= 0 && Math.abs(arc - arcAt) < .01F);
                check("the frost blast is still there and hasn't moved", blastAt >= 0 && Math.abs(blast - blastAt) < .01F);
                pending = "02-still-stopped";
            }
            case 240 -> server(mc, TimeStopService::stop);
            case 248 -> {
                float arc = age(Piece.ELECTRO_ARC);
                check("when time runs again the jolt goes on", arc < 0 || arc > arcAt + 1);
                pending = "03-time-runs";
            }
            case 270 -> { check("three photographs", photos == 3); TempestCamera.fix(null, null); PreviewQuiet.quit(); }
            default -> { }
        }
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post event) {
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            var path = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending + ".png");
            Files.createDirectories(path.getParent());
            image.writeToFile(path);
            photos++;
        } catch (Exception ex) { check("screenshot " + ex, false); }
        pending = null;
    }
}
