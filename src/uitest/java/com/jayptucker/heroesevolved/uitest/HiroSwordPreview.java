package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.ArmPose;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.network.ArmPosePayload;
import com.jayptucker.heroesevolved.registry.ModItems;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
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
import java.nio.file.Path;
import java.util.function.Consumer;

/**
 * Hiro Nakamura's sword (December 2026, redrawn from the user's reference): held at the side and seen from the side,
 * thrust out on a straight arm, from the front, in first person with the hotbar, in the open inventory, dropped on the
 * ground, in an item frame straight on and at an angle, and close up in the hand. Checks the model baked with its
 * quads on our own texture. Staged 1900 blocks from spawn on a flat world. Screenshots go to
 * build/sword-preview/screenshots.
 *
 * <pre>./gradlew runClient --init-script tools/sword-preview.init.gradle</pre>
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class HiroSwordPreview {
    private static final int X = 1900, Y = -60, Z = 0;
    /** Where the player stands, facing north; the right hand is on the east side. */
    private static final Vec3 P = new Vec3(X + 0.5, Y, Z + 0.5);
    /** The item frame hangs here, on a wall one block north of it. */
    private static final BlockPos FRAME = new BlockPos(X, Y + 1, Z - 5);
    private static final Vec3 DROP = new Vec3(X + 2.5, Y + 0.1, Z - 3);
    private static boolean started;
    private static int ticks, worldTicks;
    private static String pending;

    private static void onServer(Minecraft mc, Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayer(mc.player.getUUID())));
    }

    private static void shot(String name) { pending = "sword-" + name + ".png"; }

    /** Prints the right arm's angles at a shot, so a held transform can be computed instead of guessed. */
    private static void logArm(String when) {
        var mc = Minecraft.getInstance();
        if (mc.getEntityRenderDispatcher().getRenderer(mc.player) instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer r) {
            var arm = r.getModel().rightArm;
            System.out.printf("SWORD_ARM %s x=%.1f y=%.1f z=%.1f%n", when,
                    Math.toDegrees(arm.xRot), Math.toDegrees(arm.yRot), Math.toDegrees(arm.zRot));
        }
    }

    private static void camera(Vec3 at, Vec3 look) {
        Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
        TempestCamera.fix(at, look);
    }

    private static ItemStack sword() { return new ItemStack(ModItems.HIRO_SWORD.get()); }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!Boolean.getBoolean("heroes.preview.sword")) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Sword-" + System.currentTimeMillis(),
                    new LevelSettings("Sword preview", GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(78L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        int t = ++worldTicks;
        switch (t) {
            case 150 -> onServer(mc, p -> {
                ServerLevel level = p.serverLevel();
                level.setDayTime(6000);
                for (int dx = -6; dx <= 6; dx++) for (int dz = -8; dz <= 6; dz++)
                    level.setBlockAndUpdate(new BlockPos(X + dx, Y - 1, Z + dz), Blocks.SMOOTH_STONE.defaultBlockState());
                // A dark wall for the item frame, north of the stage.
                for (int dx = -2; dx <= 2; dx++) for (int dy = 0; dy <= 2; dy++)
                    level.setBlockAndUpdate(new BlockPos(X + dx, Y + dy, Z - 6), Blocks.DEEPSLATE_TILES.defaultBlockState());
                p.getAbilities().invulnerable = true;
                p.onUpdateAbilities();
                p.teleportTo(level, P.x, P.y, P.z, 180, 5);
                p.setItemInHand(InteractionHand.MAIN_HAND, sword());
            });
            // From the player's right: the sword hangs from the hand, pointing forward and down.
            case 180 -> camera(P.add(2.4, 1.05, -0.5), P.add(0.35, 0.8, -0.75));
            case 196 -> { logArm("idle"); shot("1-held-side"); }
            // Thrust: the arm locked straight out, seen from the front and a little to the right.
            case 200 -> onServer(mc, p -> ArmPosePayload.show(p, ArmPose.ELECTRO_LANCE, 100));
            case 212 -> camera(P.add(2.1, 1.55, -2.6), P.add(0.3, 1.25, -1.0));
            case 226 -> { logArm("thrust"); shot("2-thrust"); }
            case 232 -> camera(P.add(-2.0, 1.4, -2.4), P.add(0.3, 1.25, -1.0));
            case 244 -> shot("3-thrust-left");
            // The front, as another player sees you walk up.
            case 250 -> { TempestCamera.fix(null, null); mc.options.setCameraType(CameraType.THIRD_PERSON_FRONT); }
            case 310 -> shot("4-held-front");
            // First person, with the hotbar.
            case 316 -> {
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                mc.options.hideGui = false;
                mc.gui.getChat().clearMessages(false);
                // The advancement and objective toasts of a fresh world would cover the HUD.
                mc.getToasts().clear();
                mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            }
            case 336 -> shot("5-first-person");
            // The inventory open: the icon in a slot.
            case 340 -> { mc.getToasts().clear(); mc.setScreen(new InventoryScreen(mc.player)); }
            case 356 -> shot("6-inventory");
            case 360 -> { mc.setScreen(null); mc.options.hideGui = true; }
            // Dropped on the ground.
            case 366 -> onServer(mc, p -> {
                ItemEntity drop = new ItemEntity(p.serverLevel(), DROP.x, DROP.y, DROP.z, sword());
                drop.setDeltaMovement(Vec3.ZERO);
                drop.setNeverPickUp();
                p.serverLevel().addFreshEntity(drop);
            });
            case 376 -> camera(DROP.add(1.5, 0.9, 1.3), DROP.add(0, 0.45, 0));
            case 392 -> shot("7-ground");
            // In an item frame: the model straight on, then from an angle.
            case 396 -> onServer(mc, p -> {
                ItemFrame frame = new ItemFrame(p.serverLevel(), FRAME, Direction.SOUTH);
                frame.setItem(sword(), false);
                p.serverLevel().addFreshEntity(frame);
            });
            case 406 -> camera(Vec3.atCenterOf(FRAME).add(0, 0, 1.35), Vec3.atCenterOf(FRAME).add(0, 0, -0.4));
            case 422 -> shot("8-frame");
            case 426 -> camera(Vec3.atCenterOf(FRAME).add(1.1, 0.5, 1.0), Vec3.atCenterOf(FRAME).add(0, 0, -0.4));
            case 440 -> shot("9-frame-angle");
            // Close, in the hand.
            case 446 -> camera(P.add(1.45, 0.95, -0.55), P.add(0.35, 0.8, -0.8));
            case 460 -> shot("10-detail");
            case 466 -> {
                var model = mc.getItemRenderer().getModel(sword(), mc.level, mc.player, 0);
                int quads = model.getQuads(null, null, RandomSource.create(42)).size();
                String sprite = model.getParticleIcon().contents().name().toString();
                PreviewQuiet.check("SWORD", quads >= 60 && sprite.equals("heroesevolved:item/hiro_sword"),
                        "the model baked from our texture: " + quads + " quads on " + sprite);
            }
            case 476 -> PreviewQuiet.quit();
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
            System.out.println("SWORD_CAPTURE " + pending);
        } catch (Exception ex) { throw new RuntimeException(ex); }
        pending = null;
    }
}
