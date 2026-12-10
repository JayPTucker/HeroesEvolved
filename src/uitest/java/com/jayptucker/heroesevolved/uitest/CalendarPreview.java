package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.events.EclipseCalendarBlock;
import com.jayptucker.heroesevolved.events.EclipseService;
import com.jayptucker.heroesevolved.registry.ModBlocks;
import com.jayptucker.heroesevolved.registry.ModItems;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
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
 * The Eclipse Calendar (Trello #294) on a wall: mid-cycle at noon, at night (its moon), on Eclipse day, while the Eclipse
 * is on, from an angle with calendars on two faces of a pillar, and its icon in the hotbar. Run with
 * {@code ./gradlew runClient --init-script tools/calendar-preview.init.gradle}; shots land in
 * {@code build/calendar-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class CalendarPreview {
    private static final int PHOTOS = 6;
    private static final BlockPos WALL = new BlockPos(140, -60, 96);
    private static boolean started;
    private static int ticks, age, photos;
    private static String pending;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.calendar"); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try { action.accept(server.getPlayerList().getPlayer(id)); }
            catch (RuntimeException error) { PreviewQuiet.report("CALENDAR_PREVIEW FAIL step at " + age + ": " + error); error.printStackTrace(); }
        });
    }

    private static void shot(String name) { pending = "calendar-" + name + ".png"; }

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
            mc.createWorldOpenFlows().createFreshLevel("Calendar-" + System.currentTimeMillis(),
                    new LevelSettings("Calendar preview", GameType.CREATIVE, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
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
                // A pillar of spruce planks two wide and three high, a calendar on its north face and one on its west.
                for (int x = 0; x < 2; x++) for (int y = 0; y < 3; y++) for (int z = 0; z < 2; z++)
                    world.setBlockAndUpdate(WALL.offset(x, y, z), Blocks.SPRUCE_PLANKS.defaultBlockState());
                var calendar = ModBlocks.ECLIPSE_CALENDAR.get().defaultBlockState();
                world.setBlockAndUpdate(WALL.offset(0, 1, -1), calendar.setValue(EclipseCalendarBlock.FACING, Direction.NORTH));
                world.setBlockAndUpdate(WALL.offset(-1, 1, 1), calendar.setValue(EclipseCalendarBlock.FACING, Direction.WEST));
                // The story ends on day 23, so its first Eclipse is day 24; then back to day 18's noon, mid-cycle.
                world.setDayTime(22 * 24000L + 6000);
                EclipseService.storyEnded(p);
                world.setDayTime(17 * 24000L + 6000);
                p.getInventory().setItem(0, new ItemStack(ModItems.ECLIPSE_CALENDAR.get()));
                p.getInventory().selected = 0;
                look(p, WALL.getX() + .5, WALL.getY() + 1.5, WALL.getZ() - 2.2, 0, 8);
            });
            return;
        }
        if (age < 170) return;
        if (age % 20 == 0) com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
        script(mc, age - 170);
    }

    private static void look(ServerPlayer p, double x, double y, double z, float yaw, float pitch) {
        p.teleportTo(p.serverLevel(), x, y - p.getEyeHeight(), z, yaw, pitch);
        p.setYRot(yaw);
        p.setXRot(pitch);
    }

    private static void script(Minecraft mc, int t) {
        switch (t) {
            case 0 -> { mc.options.guiScale().set(2); mc.resizeDisplay(); mc.options.hideGui = true; mc.setScreen(null); }
            case 30 -> shot("01-day18-noon");
            // Night, so the header's moon is tonight's.
            case 32 -> server(mc, p -> p.serverLevel().setDayTime(17 * 24000L + 18000));
            case 60 -> shot("02-day18-night");
            // The calendar's own Eclipse day, at dawn, before first contact.
            case 62 -> server(mc, p -> {
                long next = com.jayptucker.heroesevolved.data.EclipseCalendar.nextEclipseDay(18);
                p.serverLevel().setDayTime(next * 24000L + 10);
            });
            case 92 -> shot("03-eclipse-dawn");
            case 94 -> server(mc, p -> EclipseService.start(p.getServer()));
            case 130 -> shot("04-eclipse-now");
            case 132 -> server(mc, p -> {
                EclipseService.end(p.getServer());
                p.serverLevel().setDayTime(25 * 24000L + 6000);
                look(p, WALL.getX() - 2.0, WALL.getY() + 1.8, WALL.getZ() - 2.0, -45, 14);
            });
            case 162 -> shot("05-two-faces");
            case 164 -> { mc.options.hideGui = false; server(mc, p -> look(p, WALL.getX() + .5, WALL.getY() + 1.5, WALL.getZ() - 1.6, 0, 6)); }
            case 190 -> shot("06-close-with-hotbar");
            case 200 -> {
                System.out.println("CALENDAR_PREVIEW_RESULT " + (photos >= PHOTOS ? "PASS" : "FAIL") + ": " + photos + " photos");
                if (photos < PHOTOS) PreviewQuiet.report("CALENDAR_PREVIEW FAIL only " + photos + " photos");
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
            System.out.println("CALENDAR_CAPTURE " + pending);
        } catch (Exception ex) { PreviewQuiet.report("CALENDAR_PREVIEW FAIL capture " + pending + ": " + ex); }
        pending = null;
    }
}
