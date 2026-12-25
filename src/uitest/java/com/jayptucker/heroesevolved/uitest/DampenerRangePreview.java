package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.dampener.AbilityDampenerBlockEntity;
import com.jayptucker.heroesevolved.dampener.Dampening;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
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
 * Range Upgrades in a Dampener (Trello #226): three fitted by hand (the action bar and Jade say so), then the same field from
 * high up at 16 blocks and at 48, wool posts standing at 16, 24, 32 and 48 blocks for scale, and from inside its new
 * edge. Run with {@code ./gradlew runClient --init-script tools/dampener-range-preview.init.gradle}; shots land in
 * {@code build/dampener-range-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class DampenerRangePreview {
    private static final int PHOTOS = 6;
    private static final BlockPos PYLON = new BlockPos(140, -60, 96);
    private static boolean started, reached;
    private static int ticks, age, photos;
    private static String pending;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.dampenerrange"); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try { action.accept(server.getPlayerList().getPlayer(id)); }
            catch (RuntimeException error) { PreviewQuiet.report("RANGE_PREVIEW FAIL step at " + age + ": " + error); error.printStackTrace(); }
        });
    }

    private static void shot(String name) { pending = "range-" + name + ".png"; }

    private static AbilityDampenerBlockEntity field(ServerPlayer p) {
        return (AbilityDampenerBlockEntity) p.serverLevel().getBlockEntity(PYLON);
    }

    /** Uses the upgrade in hand on the pylon, as a right-click does. */
    private static void fit(ServerPlayer p) {
        var level = p.serverLevel();
        level.getBlockState(PYLON).useItemOn(p.getMainHandItem(), level, p, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(PYLON).add(0, .5, 0), Direction.UP, PYLON, false));
    }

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
            mc.createWorldOpenFlows().createFreshLevel("Range-" + System.currentTimeMillis(),
                    new LevelSettings("Range preview", GameType.CREATIVE, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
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
                p.setGameMode(GameType.CREATIVE);
                p.removeAllEffects();
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 600, 4, false, false));
                var world = p.getServer().overworld();
                world.setWeatherParameters(24000, 0, false, false);
                world.setDayTime(6000);
                // A stone pad, the pylon, and wool posts at 16, 24, 32 and 48 blocks out along +x.
                for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) world.setBlockAndUpdate(PYLON.offset(x, -1, z), Blocks.SMOOTH_STONE.defaultBlockState());
                world.setBlockAndUpdate(PYLON, ModBlocks.ABILITY_DAMPENER.get().defaultBlockState());
                var posts = new net.minecraft.world.level.block.Block[] {Blocks.RED_WOOL, Blocks.ORANGE_WOOL, Blocks.YELLOW_WOOL, Blocks.LIME_WOOL};
                int[] at = {16, 24, 32, 48};
                for (int i = 0; i < at.length; i++) for (int y = 0; y < 4; y++) {
                    world.setBlockAndUpdate(PYLON.offset(at[i], y, 0), posts[i].defaultBlockState());
                    world.setBlockAndUpdate(PYLON.offset(0, y, -at[i]), posts[i].defaultBlockState());
                }
                field(p).fill(100_000);
                p.getInventory().setItem(0, new ItemStack(ModItems.DAMPENER_RANGE_UPGRADE.get(), 3));
                p.getInventory().selected = 0;
                look(p, PYLON.getX() + .5, PYLON.getY() + 2.1, PYLON.getZ() - 2.2, 0, 32);
            });
            return;
        }
        if (age < 170) return;
        if (age % 20 == 0) com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
        script(mc, age - 170);
    }

    private static void look(ServerPlayer p, double x, double y, double z, float yaw, float pitch) {
        // Flying, so a camera up in the air stays there.
        p.getAbilities().flying = true;
        p.onUpdateAbilities();
        p.setDeltaMovement(Vec3.ZERO);
        p.teleportTo(p.serverLevel(), x, y - p.getEyeHeight(), z, yaw, pitch);
        p.setYRot(yaw);
        p.setXRot(pitch);
    }

    private static void script(Minecraft mc, int t) {
        switch (t) {
            case 0 -> { mc.options.guiScale().set(2); mc.resizeDisplay(); mc.options.hideGui = false; mc.setScreen(null); mc.gui.getChat().clearMessages(false); }
            case 10 -> server(mc, DampenerRangePreview::fit);
            case 30 -> shot("01-fitted-one");
            case 32 -> server(mc, p -> { fit(p); fit(p); });
            case 52 -> shot("02-fitted-three");
            // Up to 16 blocks and full, then the whole field from high above the far corner.
            case 54 -> server(mc, p -> {
                var field = field(p);
                while (field.radius() != 16) field.cycleRadius();
                field.fill(field.capacity());
                look(p, PYLON.getX() - 62, PYLON.getY() + 46, PYLON.getZ() + 70, -138, 24);
            });
            case 56 -> mc.options.hideGui = true;
            case 96 -> shot("03-field-16");
            case 98 -> server(mc, p -> { var field = field(p); while (field.radius() != 48) field.cycleRadius(); });
            case 140 -> shot("04-field-48");
            // Inside its new edge, 44 blocks out, looking back at the pylon past the posts.
            case 142 -> server(mc, p -> look(p, PYLON.getX() + 44.5, PYLON.getY() + 1.62, PYLON.getZ() + 6.5, 98, 4));
            case 172 -> { shot("05-inside-edge"); server(mc, p -> reached = Dampening.dampened(p)); }
            // Jade on the upgraded pylon, close.
            case 176 -> { mc.options.hideGui = false; server(mc, p -> look(p, PYLON.getX() + .5, PYLON.getY() + 2.1, PYLON.getZ() - 2.2, 0, 32)); }
            case 200 -> shot("06-jade");
            case 210 -> {
                boolean pass = photos >= PHOTOS && reached;
                System.out.println("RANGE_PREVIEW_RESULT " + (pass ? "PASS" : "FAIL") + ": " + photos + " photos, 44 blocks out dampened=" + reached);
                if (!pass) PreviewQuiet.report("RANGE_PREVIEW FAIL photos=" + photos + " dampenedAt44=" + reached);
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
            System.out.println("RANGE_CAPTURE " + pending);
        } catch (Exception ex) { PreviewQuiet.report("RANGE_PREVIEW FAIL capture " + pending + ": " + ex); }
        pending = null;
    }
}
