package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gui.screen.DialogueScreen;
import com.jayptucker.heroesevolved.radio.BandChatter;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.travel.Party;
import com.jayptucker.heroesevolved.travel.Travellers;
import com.jayptucker.heroesevolved.travel.Wanderer;
import com.jayptucker.heroesevolved.village.Projects;
import com.jayptucker.heroesevolved.village.Settlers;
import com.jayptucker.heroesevolved.village.VillageMemory;
import com.jayptucker.heroesevolved.village.Villagers;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BellAttachType;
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
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Who lives in a town (Trello #236): the notice board with its Population and Neighbours signs on the posts, close on
 * each, then a wanderer's dialogue box (who they are, the questions, a story of the old days, the news with where it
 * happened, and being asked along). Run with
 * {@code ./gradlew runClient --init-script tools/population-preview.init.gradle}; shots land in
 * {@code build/population-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class PopulationPreview {
    private static final int PHOTOS = 7;
    private static final Vec3 SPOT = new Vec3(800.5, -60, 0.5);
    private static boolean started;
    private static int ticks, age, photos;
    private static String pending;
    private static volatile Vec3 boardFront, boardMiddle, popSign, nearSign;
    private static Wanderer wanderer;
    private static final List<String> FAILS = new ArrayList<>();

    private static boolean on() { return Boolean.getBoolean("heroes.preview.population"); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try { action.accept(server.getPlayerList().getPlayer(id)); }
            catch (RuntimeException error) { fail("step at " + age + ": " + error); error.printStackTrace(); }
        });
    }

    private static void fail(String why) {
        FAILS.add(why);
        PreviewQuiet.report("POPULATION_PREVIEW FAIL " + why);
    }

    private static void check(boolean ok, String what) {
        System.out.println("POPULATION_PREVIEW " + (ok ? "ok " : "FAIL ") + what);
        if (!ok) fail(what);
    }

    private static void shot(String name) { pending = "population-" + name + ".png"; }

    /** A dialogue shot waits for its line to finish typing (a cap keeps a stuck box from holding the run). */
    private static String typedShot;
    private static int typedWait;
    private static void shotWhenTyped(String name) { typedShot = name; typedWait = 0; }

    private static void bed(ServerLevel level, BlockPos foot) {
        BlockState state = Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.NORTH).setValue(BedBlock.PART, BedPart.FOOT);
        level.setBlock(foot, state, 3);
        level.setBlock(foot.north(), state.setValue(BedBlock.PART, BedPart.HEAD), 3);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!on()) return;
        var mc = Minecraft.getInstance();
        ticks++;
        if (!started && ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.guiScale().set(3);
            mc.resizeDisplay();
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Population-" + System.currentTimeMillis(),
                    new LevelSettings("Population preview", GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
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
                p.setGameMode(GameType.CREATIVE);
                p.removeAllEffects();
                ServerLevel level = p.getServer().overworld();
                level.setDayTime(5_000);
                level.setWeatherParameters(24000, 0, false, false);
                for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++)
                    level.setChunkForced(((int) SPOT.x >> 4) + dx, ((int) SPOT.z >> 4) + dz, true);
                p.teleportTo(level, SPOT.x, SPOT.y, SPOT.z - 12, 0, 0);
            });
            return;
        }
        if (age < 160) return;
        if (age % 20 == 0) com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
        if (typedShot != null && (DialogueScreen.typed() || ++typedWait > 200)) {
            if (!DialogueScreen.typed()) fail(typedShot + " never finished typing");
            shot(typedShot);
            typedShot = null;
        }
        script(mc, age - 160);
    }

    private static void script(Minecraft mc, int t) {
        switch (t) {
            case 0 -> server(mc, p -> {
                ServerLevel level = p.serverLevel();
                BlockPos bell = BlockPos.containing(SPOT);
                level.setBlockAndUpdate(bell, Blocks.BELL.defaultBlockState().setValue(BellBlock.ATTACHMENT, BellAttachType.FLOOR));
                for (int i = 0; i < 4; i++) bed(level, bell.offset(-14 + i * 3, 0, 14));
                for (int i = 0; i < 3; i++) {
                    Villager v = EntityType.VILLAGER.create(level);
                    v.moveTo(Vec3.atBottomCenterOf(bell.offset(-3 + i * 3, 0, -4)));
                    v.getPersistentData().putBoolean(GiftedMobs.ROLLED, true);
                    Villagers.enter(level, v);
                }
            });
            case 10 -> server(mc, p -> {
                ServerLevel level = p.serverLevel();
                BlockPos bell = BlockPos.containing(SPOT);
                var v = VillageMemory.of(level, bell);
                // Neighbours within the radio's reach: one doing well, one that fell.
                VillageMemory.of(level, bell.offset(300, 0, -180)).people().countedForPreview(11, 12, 1);
                VillageMemory.of(level, bell.offset(-240, 0, 260)).people().countedForPreview(0, 0, 0);
                Projects.consider(level, v);
                Settlers.consider(level, v);
                Projects.signs(level, v);
                Projects.Board b = v.board();
                check(b != null && Projects.whole(level, v), "the board is up with its post signs");
                if (b == null) return;
                Vec3 face = new Vec3(b.facing().getStepX(), 0, b.facing().getStepZ());
                boardMiddle = Vec3.atCenterOf(b.at(0, 1, 0));
                boardFront = boardMiddle.add(face.scale(7)).add(0, 1.2, 0);
                popSign = Vec3.atCenterOf(b.postSign(0));
                nearSign = Vec3.atCenterOf(b.postSign(1));
                check(v.people().people() == 3, "three people counted: " + v.people().people());
                System.out.println("POPULATION_PREVIEW sign " + String.join(" | ", Settlers.populationSign(v)));
                System.out.println("POPULATION_PREVIEW neighbours " + String.join(" | ", Settlers.neighboursSign(level, v)));
            });
            case 30 -> {
                if (boardFront == null) { fail("no board to photograph"); return; }
                mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
                mc.options.hideGui = true;
                TempestCamera.fix(boardFront, boardMiddle);
            }
            case 50 -> shot("1-board");
            case 52 -> {
                Vec3 out = boardFront.subtract(boardMiddle).normalize().scale(2.2);
                TempestCamera.fix(popSign.add(out).add(0, .15, 0), popSign);
            }
            case 70 -> shot("2-population-sign");
            case 72 -> {
                Vec3 out = boardFront.subtract(boardMiddle).normalize().scale(2.2);
                TempestCamera.fix(nearSign.add(out).add(0, .15, 0), nearSign);
            }
            case 90 -> shot("3-neighbours-sign");
            // A wanderer comes up to talk.
            case 92 -> {
                TempestCamera.fix(null, null);
                mc.options.hideGui = false;
                mc.options.setCameraType(CameraType.FIRST_PERSON);
                server(mc, p -> {
                    ServerLevel level = p.serverLevel();
                    Vec3 me = SPOT.add(30, 0, 30);
                    p.teleportTo(level, me.x, me.y, me.z, 0, 0);
                    BandChatter.news(level, BlockPos.containing(SPOT).offset(120, 0, -60), "Someone saw lights over the north field again. Nobody's saying whose.", 24000);
                    Party party = Travellers.start(level, Party.Kind.WANDERER, me.add(0, 0, 3), BlockPos.containing(SPOT));
                    check(party instanceof Wanderer, "a wanderer on the road");
                    if (party instanceof Wanderer w) wanderer = w;
                });
            }
            case 100 -> server(mc, p -> {
                if (wanderer == null) return;
                wanderer.walker().teleportTo(p.getX(), p.getY(), p.getZ() + 2.6);
                wanderer.walker().setYRot(180);
                wanderer.walker().setYHeadRot(180);
                wanderer.talk(p);
            });
            case 110 -> {
                check(DialogueScreen.open(), "their dialogue box is up");
                shotWhenTyped("4-wanderer-hello");
            }
            case 320 -> server(mc, Dialogue::advance);
            case 330 -> {
                check(DialogueScreen.open(), "the questions are up");
                shotWhenTyped("5-wanderer-questions");
            }
            case 540 -> server(mc, p -> Dialogue.choose(p, 0));
            case 550 -> shotWhenTyped("6-wanderer-old-days");
            case 760 -> server(mc, Dialogue::advance);
            case 770 -> server(mc, p -> Dialogue.choose(p, 1));
            case 780 -> shotWhenTyped("7-wanderer-news");
            case 990 -> {
                System.out.println("POPULATION_PREVIEW_RESULT " + (photos >= PHOTOS && FAILS.isEmpty() ? "PASS" : "FAIL") + ": " + photos + " photos, " + FAILS);
                if (photos < PHOTOS) fail("only " + photos + " photos");
                server(mc, p -> { Dialogue.quit(p); Travellers.clearAll(); });
            }
            case 996 -> PreviewQuiet.quit();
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
            System.out.println("POPULATION_CAPTURE " + pending);
        } catch (Exception ex) { fail("capture " + pending + ": " + ex); }
        pending = null;
    }
}
