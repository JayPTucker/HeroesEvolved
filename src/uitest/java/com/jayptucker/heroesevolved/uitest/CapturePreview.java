package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.capture.CaptureCommands;
import com.jayptucker.heroesevolved.capture.Cuffs;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.company.Camp;
import com.jayptucker.heroesevolved.company.CompanyAttention;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.Property;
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
 * Downed, cuffed and held: the Helixite machines in a row (running), a downed player's HUD and crawl, the cuffed pose
 * from behind and in front, the struggle HUD and the struggle itself, then the player held in a Company camp's cell and
 * the doctor's talk through the bars. Run with {@code ./gradlew runClient --init-script tools/capture-preview.init.gradle};
 * shots land in {@code build/capture-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class CapturePreview {
    private static final int PHOTOS = 11;
    private static final int X = 2400, Z = 0, Y = -60;
    private static boolean started;
    private static int ticks, age, photos;
    private static String pending;
    private static Camp camp;
    private static boolean talked;
    private static int talkedAt = -1;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.capture"); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try { action.accept(server.getPlayerList().getPlayer(id)); }
            catch (RuntimeException error) { PreviewQuiet.report("CAPTURE_PREVIEW FAIL step at " + age + ": " + error); error.printStackTrace(); }
        });
    }

    private static void shot(String name) { pending = "capture-" + name + ".png"; }

    /** A still side view, the player drawn, no HUD. */
    private static void outside(Minecraft mc, Vec3 at, Vec3 look) {
        mc.options.hideGui = true;
        mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        TempestCamera.fix(at, look);
    }

    /** Your own eyes, with the HUD. */
    private static void inside(Minecraft mc) {
        TempestCamera.fix(null, null);
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        mc.options.hideGui = false;
    }

    private static void place(ServerLevel level, BlockPos at, String id) {
        var block = BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("heroesevolved", id));
        BlockState state = block.defaultBlockState();
        for (Property<?> prop : state.getProperties()) {
            if (prop instanceof BooleanProperty b && (b.getName().equals("active") || b == BlockStateProperties.LIT)) state = state.setValue(b, true);
            if (prop == BlockStateProperties.HORIZONTAL_FACING) state = state.setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        }
        level.setBlock(at, state, 2);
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
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Capture-" + System.currentTimeMillis(),
                    new LevelSettings("Capture preview", GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(77L, false, false),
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
                p.setGameMode(GameType.SURVIVAL);
                p.removeAllEffects();
                ServerLevel level = p.serverLevel();
                level.setDayTime(6_000);
                level.setWeatherParameters(24000, 0, false, false);
                for (int cx = (X - 64) >> 4; cx <= (X + 64) >> 4; cx++)
                    for (int cz = (Z - 64) >> 4; cz <= (Z + 64) >> 4; cz++) level.setChunkForced(cx, cz, true);
                p.teleportTo(level, X + 0.5, Y, Z + 0.5, 180, 0);
            });
            return;
        }
        // Only what this preview starts: the Company never acts on its own here.
        if (age == 112) server(mc, p -> {
            try {
                var f = CompanyAttention.File.class.getDeclaredField("nextOp");
                f.setAccessible(true);
                f.setLong(CompanyAttention.file(p), Long.MAX_VALUE / 4);
            } catch (ReflectiveOperationException ex) { throw new RuntimeException(ex); }
        });
        if (age < 160) return;
        if (age % 20 == 0) com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
        script(mc, age - 160);
    }

    private static void script(Minecraft mc, int t) {
        Vec3 me = mc.player.position();
        switch (t) {
            // The machines, running: radar, deflector, dampener, centrifuge, synthesis station, fabricator, then
            // Helixite's blocks, a lamp and glass.
            case 0 -> server(mc, p -> {
                ServerLevel level = p.serverLevel();
                String[] row = {"meteor_radar", "meteor_deflector", "ability_dampener", "centrifuge", "synthesis_station",
                        "suit_fabricator", "helixite_block", "eclipsed_helixite", "helixite_lamp", "helixite_glass"};
                for (int i = 0; i < row.length; i++) place(level, new BlockPos(X - 9 + i * 2, Y, Z - 30), row[i]);
            });
            case 30 -> outside(mc, new Vec3(X + 0.5, Y + 2.6, Z - 23.5), new Vec3(X + 0.5, Y + 0.6, Z - 30));
            case 40 -> shot("01-machines");
            case 46 -> outside(mc, new Vec3(X - 5.5, Y + 1.6, Z - 27), new Vec3(X - 6.5, Y + 0.5, Z - 30));
            case 52 -> shot("02-machines-close");
            // Downed: the HUD, then the crawl from the side.
            case 60 -> server(mc, p -> System.out.println("CAPTURE_PREVIEW " + CaptureCommands.downFor(p)));
            case 64 -> inside(mc);
            case 80 -> shot("03-downed-hud");
            case 84 -> outside(mc, me.add(2.6, 1.2, 1.2), me.add(0, 0.3, 0));
            case 94 -> shot("04-downed-body");
            // Cuffed: hands behind the back, from behind and in front.
            case 100 -> server(mc, p -> {
                CaptureCommands.releaseFor(p);
                System.out.println("CAPTURE_PREVIEW " + CaptureCommands.cuffFor(p));
            });
            case 116 -> outside(mc, me.add(1.2, 1.9, 2.4), me.add(0, 1.1, 0));
            case 124 -> shot("05-cuffed-back");
            case 128 -> outside(mc, me.add(-1.4, 1.7, -2.6), me.add(0, 1.1, 0));
            case 136 -> shot("06-cuffed-front");
            // The struggle: the arrows on the HUD, then the wrench of the body.
            case 140, 152, 164, 176, 188, 200, 212, 224 -> server(mc, p -> Cuffs.press(p, Cuffs.want(p)));
            case 180 -> inside(mc);
            case 196 -> shot("07-struggle-hud");
            case 204 -> outside(mc, me.add(2.4, 1.6, 1.0), me.add(0, 1.0, 0));
            case 218 -> shot("08-struggling");
            // Held in a camp's cell, seen through the bars; then the doctor comes to talk.
            case 230 -> server(mc, p -> {
                CaptureCommands.releaseFor(p);
                p.setYRot(180);
                System.out.println("CAPTURE_PREVIEW " + CaptureCommands.campFor(p));
                camp = Camp.holding(p);
                if (camp == null) PreviewQuiet.report("CAPTURE_PREVIEW FAIL no camp");
            });
            case 300 -> {
                if (camp == null) return;
                Vec3 cell = Vec3.atBottomCenterOf(camp.cell());
                Vec3 c = Vec3.atBottomCenterOf(camp.center());
                Vec3 out = cell.subtract(c).multiply(1, 0, 1);
                out = out.lengthSqr() < 1 ? new Vec3(0, 0, 1) : out.normalize();
                Vec3 view = mc.player.position();
                outside(mc, view.add(out.scale(-3.6)).add(out.z * 1.4, 1.5, -out.x * 1.4), view.add(0, 1.0, 0));
            }
            case 310 -> shot("09-held-cell");
            case 316 -> {
                if (camp == null) return;
                Vec3 c = Vec3.atBottomCenterOf(camp.center());
                outside(mc, c.add(16, 14, 20), c.add(0, 1, 0));
            }
            case 326 -> shot("10-held-camp");
            case 330 -> server(mc, p -> { if (camp != null) camp.hurry(Math.max(0, Camp.DOCTOR_AT - camp.heldFor())); });
            case 334 -> inside(mc);
            case 780 -> {
                if (!talked) shot("11-doctor-talk");
            }
            case 800 -> {
                System.out.println("CAPTURE_PREVIEW screen " + (mc.screen == null ? "none" : mc.screen.getClass().getSimpleName()));
                mc.setScreen(null);
                server(mc, p -> CaptureCommands.releaseFor(p));
            }
            case 820 -> {
                System.out.println("CAPTURE_PREVIEW_RESULT " + (photos >= PHOTOS ? "PASS" : "FAIL") + ": " + photos + " photos");
                if (photos < PHOTOS) PreviewQuiet.report("CAPTURE_PREVIEW FAIL only " + photos + " photos");
                PreviewQuiet.quit();
            }
            default -> {
                // The doctor's talk opens as he reaches the bars: photograph it once it is up.
                if (t > 334 && t < 780 && talkedAt < 0 && mc.screen != null) talkedAt = t;
                // A second and a half in, so his first line has typed out.
                if (talkedAt > 0 && t == talkedAt + 30 && !talked) { talked = true; shot("11-doctor-talk"); }
                if (t > 334 && t < 780 && t % 40 == 0 && camp != null) server(mc, p -> {
                    var doc = camp.doctor();
                    System.out.println("CAPTURE_PREVIEW doctor " + (doc == null ? "none" : doc.position() + " walking to " + doc.walkingTo())
                            + " gate " + camp.gate() + " held " + camp.heldFor());
                });
            }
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
            System.out.println("CAPTURE_CAPTURE " + pending);
        } catch (Exception ex) { PreviewQuiet.report("CAPTURE_PREVIEW FAIL capture " + pending + ": " + ex); }
        pending = null;
    }
}
