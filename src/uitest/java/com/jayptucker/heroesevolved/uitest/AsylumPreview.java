package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.ability.service.PlayerAbilityService;
import com.jayptucker.heroesevolved.asylum.Asylum;
import com.jayptucker.heroesevolved.asylum.AsylumData;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.combat.BossLives;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.network.BossLivesPayload;
import com.jayptucker.heroesevolved.network.PlayerPowerSyncService;
import com.jayptucker.heroesevolved.network.SetPiecePayload;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.story.actor.CivilianEntity;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.dialogue.Dialogue;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.styles.Piece;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Husk;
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
import java.nio.file.Path;
import java.util.function.Consumer;

/**
 * Lives and the Asylum (Trello #257), photographed: the heads under the ability tiles, a last light going off among foes
 * (from the side, frame by frame), waking in the Asylum, Hiro's greeting in the dialogue box, all eight trials (the
 * Bells ringing, the Lamps' pattern and one pull lighting three, the light running across the Lit Path, the Leap, the
 * Weights, the maze's mouth and blind inside it, the Riddle asked, the Two Doors and a guide's question),
 * the Threshold and Hiro's farewell, stepping into the light, and home with nothing but what they carried. Run with
 * {@code ./gradlew runClient --init-script tools/asylum-preview.init.gradle}; shots land in
 * {@code build/asylum-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class AsylumPreview {
    private static final int PHOTOS = 29;
    private static final Vec3 FIELD = new Vec3(300.5, -60, 0.5), FALLEN = new Vec3(312.5, -60, 0.5);
    private static boolean started, failed;
    private static int ticks, age, photos;
    private static String pending;
    private static CivilianEntity standIn;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.asylum"); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try { action.accept(server.getPlayerList().getPlayer(id)); }
            catch (RuntimeException error) { fail("step at " + age + ": " + error); error.printStackTrace(); }
        });
    }

    private static void fail(String why) {
        failed = true;
        PreviewQuiet.report("ASYLUM_PREVIEW FAIL " + why);
    }

    private static void check(boolean ok, String what) {
        System.out.println("ASYLUM_PREVIEW " + (ok ? "PASS " : "FAIL ") + what);
        if (!ok) fail(what);
    }

    private static void camera(Minecraft mc, Vec3 at, Vec3 look) {
        mc.execute(() -> {
            TempestCamera.fix(at, look);
            mc.options.setCameraType(at == null ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK);
        });
    }

    private static void shot(String name) { pending = "asylum-" + name + ".png"; }

    private static AsylumData.Stay stay(ServerPlayer p) { return AsylumData.get(p.getServer()).stay(p.getUUID()); }

    /** A point in {@code p}'s wing, from the blueprint's offsets (x, y, z from the anchor; y 0 is the floor). */
    private static Vec3 in(ServerPlayer p, double x, double y, double z) {
        BlockPos base = Asylum.base(stay(p).slot);
        return new Vec3(base.getX() + .5 + x, base.getY() + y, base.getZ() + .5 + z);
    }

    private static Vec3 in(ServerPlayer p, String marker, double up) {
        BlockPos m = Asylum.mark(marker);
        return in(p, m.getX(), m.getY() + up, m.getZ());
    }

    private static void to(ServerPlayer p, Vec3 at, float yaw) {
        p.teleportTo(p.serverLevel(), at.x, at.y, at.z, yaw, 0);
        p.setDeltaMovement(Vec3.ZERO);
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
            mc.createWorldOpenFlows().createFreshLevel("Asylum-" + System.currentTimeMillis(),
                    new LevelSettings("Asylum preview", GameType.SURVIVAL, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(257L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (age >= 100) mc.getToasts().clear();
        ++age;
        if (age == 104) { server(mc, PrologueService::skip); return; }
        if (age < 110) return;
        script(mc, age - 110);
    }

    private static void script(Minecraft mc, int t) {
        switch (t) {
            case 0 -> server(mc, p -> {
                CryoChamberService.release(p);
                p.setGameMode(GameType.SURVIVAL);
                p.removeAllEffects();
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 900, 4, false, false));
                p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty().replaceWithUnlockedPower(ModAbilities.PYROKINESIS_ID));
                PlayerProgressionService.setPowerLevel(p, 8);
                PlayerPowerSyncService.sync(p);
                p.getInventory().clearContent();
                p.getInventory().add(new ItemStack(Items.DIAMOND_SWORD));
                p.getInventory().add(new ItemStack(Items.BREAD, 12));
                p.getInventory().add(new ItemStack(Items.TOTEM_OF_UNDYING));
                ServerLevel level = p.serverLevel();
                for (int cx = 16; cx <= 22; cx++) for (int cz = -3; cz <= 3; cz++) level.setChunkForced(cx, cz, true);
                to(p, FIELD, -90);
                BossLives.restore(p);
            });
            // The HUD as the fight sees it: one life gone (fight 0, the Wither), then two.
            case 30 -> {
                mc.options.hideGui = false;
                server(mc, p -> BossLivesPayload.send(p, BossLives.Fight.WITHER.ordinal(), 1));
            }
            case 40 -> shot("01-hud-heads");
            case 42 -> server(mc, p -> BossLivesPayload.send(p, BossLives.Fight.WITHER.ordinal(), 2));
            case 50 -> shot("02-hud-last-head");
            case 52 -> server(mc, p -> {
                BossLivesPayload.send(p, -1, 0);
                ServerLevel level = p.serverLevel();
                standIn = CivilianEntity.create(level, 7);
                standIn.moveTo(FALLEN.x, FALLEN.y, FALLEN.z, 90, 0);
                level.addFreshEntity(standIn);
                for (int i = 0; i < 4; i++) {
                    double a = Math.PI * (.35 + i * .45);
                    Husk z = EntityType.HUSK.create(level);
                    z.moveTo(FALLEN.x + Math.cos(a) * 7, FALLEN.y, FALLEN.z + Math.sin(a) * 7, (float) (Math.toDegrees(a) + 90), 0);
                    z.setNoAi(true);
                    level.addFreshEntity(z);
                }
                to(p, FIELD.add(0, 0, -20), -90);
            });
            case 54 -> { mc.options.hideGui = true; camera(mc, FALLEN.add(-6, 2.4, 15), FALLEN.add(0, 2.4, 0)); }
            case 64 -> shot("03-before");
            case 66 -> server(mc, p -> SetPiecePayload.send(p.serverLevel(), Piece.LAST_LIGHT, FALLEN, FALLEN.add(0, 1, 0), 12, null));
            case 69 -> shot("04-light-seam");
            case 70 -> server(mc, p -> { if (standIn != null) standIn.discard(); });
            case 74 -> shot("05-light-burst");
            case 81 -> shot("06-light-sphere");
            case 93 -> shot("07-light-shock");
            case 115 -> shot("08-light-motes");
            case 140 -> {
                camera(mc, null, null);
                server(mc, p -> BossLives.lastLight(p, BossLives.Fight.WITHER));
            }
            case 160 -> server(mc, p -> {
                check(Asylum.inside(p), "the last light took them to the Asylum");
                check(stay(p) != null, "a stay of their own");
            });
            case 165 -> server(mc, p -> camera(mc, in(p, 0, 1.62, 0), in(p, 0, 1.5, 4)));
            case 178 -> shot("09-wake");
            case 180 -> server(mc, p -> camera(mc, in(p, 4.5, 2.6, 1), in(p, 0, 1.4, 2.2)));
            // Hiro speaks about two seconds in, once he's loaded with the wing.
            case 290 -> shot("10-hiro-greets");
            case 292 -> server(mc, p -> { for (int i = 0; i < 3; i++) Dialogue.advance(p); });
            case 330 -> shot("11-hiro-asks");
            case 332 -> server(mc, p -> {
                check(Dialogue.of(p) != null, "Hiro's greeting is in the box");
                Dialogue.finish(p);
            });
            case 340 -> server(mc, p -> {
                check(stay(p).opened == 1, "the greeting opens the first veil");
                camera(mc, in(p, 0, 2.2, 1), in(p, 0, 1.8, 14));
            });
            case 352 -> shot("12-first-veil-open");
            // I. The Bells ring the first round as they walk in.
            case 354 -> server(mc, p -> {
                to(p, in(p, "spawn:bells", 1), 0);
                camera(mc, in(p, "spawn:bells", 2.6).add(0, 0, 1.5), in(p, "bell:1", .5).add(1, 0, 0));
            });
            case 380 -> shot("13-bells-ringing");
            // II. The Lamps: the pattern in the west wall, one pull lighting three, then the answer.
            case 420 -> server(mc, p -> {
                check(Asylum.skip(p), "next trial: the Lamps");
                camera(mc, in(p, "spawn:lamps", 2.2).add(2, 0, 1), in(p, "shown:2", 0));
            });
            case 434 -> shot("14-lamps-pattern");
            case 436 -> server(mc, p -> {
                Asylum.pull(p.serverLevel(), p, stay(p), 2);
                check(Asylum.lampsLit(p.serverLevel(), stay(p)) == 0b01110, "one lever lights three lamps");
                camera(mc, in(p, "spawn:lamps", 2.6).add(-3, 0, 0), in(p, "lever:2", .5).add(1, 0, 0));
            });
            case 450 -> shot("15-lamps-one-pull");
            case 452 -> server(mc, p -> {
                Asylum.pull(p.serverLevel(), p, stay(p), 2);
                int answer = Asylum.answer(Asylum.lamps(stay(p)));
                for (int i = 0; i < 5; i++) if ((answer >> i & 1) == 1) Asylum.pull(p.serverLevel(), p, stay(p), i);
                check(stay(p).opened == 3, "the pattern lit opens the Lit Path");
            });
            case 462 -> shot("16-lamps-answered");
            // III. The Lit Path: the light runs once, a few stones lit at a time.
            case 464 -> server(mc, p -> {
                to(p, in(p, "spawn:path", 1), 0);
                camera(mc, in(p, "spawn:path", 5.2).add(0, 0, -1), in(p, 0, 0, 39));
            });
            case 514 -> shot("17-path-light-runs");
            case 544 -> shot("18-path-light-later");
            // IV. The Leap.
            case 600 -> server(mc, p -> {
                check(Asylum.skip(p), "next trial: the Leap");
                camera(mc, in(p, -5, 4.8, 47), in(p, 1, 0, 53));
            });
            case 614 -> shot("19-leap");
            // V. The Weights.
            case 616 -> server(mc, p -> {
                check(Asylum.skip(p), "next trial: the Weights");
                camera(mc, in(p, "spawn:weights", 3.2).add(0, 0, -1), in(p, 0, 0, 68));
            });
            case 630 -> shot("20-weights");
            // VI. The Unlit Maze: its mouth, then blind inside it, first person.
            case 632 -> server(mc, p -> {
                check(Asylum.skip(p), "next trial: the Unlit Maze");
                camera(mc, in(p, "spawn:maze", 2.8).add(4, 0, 0), in(p, 0, 1.5, Asylum.box("maze")[2] + 1));
            });
            case 646 -> shot("21-maze-mouth");
            case 648 -> {
                camera(mc, null, null);
                // Into the first hall, facing the way it opens (each stay's maze is its own).
                server(mc, p -> {
                    int z0 = Asylum.box("maze")[2];
                    var open = Asylum.maze(stay(p));
                    int[][] ways = {{0, 1, 0}, {1, 0, -90}, {-1, 0, 90}};
                    int[] way = ways[0];
                    for (int[] w : ways) if (open.contains(Asylum.cell(w[0], z0 + w[1]))) { way = w; break; }
                    to(p, in(p, 0, 1, z0), way[2]);
                });
            }
            case 680 -> {
                shot("22-maze-blind");
                server(mc, p -> check(p.hasEffect(MobEffects.BLINDNESS), "blind inside the maze"));
            }
            // VII. The Riddle: he asks as they come near.
            case 682 -> server(mc, p -> {
                check(Asylum.skip(p), "next trial: the Riddle");
                to(p, in(p, "guide:riddle", 1).add(0, 0, -3.2), 0);
                camera(mc, in(p, "guide:riddle", 2.4).add(3.5, 0, -3.5), in(p, "guide:riddle", 1.4).add(0, 0, -1.4));
            });
            case 700 -> server(mc, p -> {
                check(Dialogue.of(p) != null, "the one in black asks without being asked");
                Dialogue.advance(p);
            });
            case 800 -> shot("23-riddle");
            case 802 -> server(mc, p -> {
                Dialogue.choose(p, Asylum.riddleAnswer(stay(p)));
                Dialogue.finish(p);
                check(stay(p).opened == 8, "the right answer opens the Two Doors");
            });
            // VIII. The Two Doors, and a guide's question.
            case 810 -> server(mc, p -> {
                to(p, in(p, "spawn:doors", 1).add(-2.5, 0, 0), 0);
                camera(mc, in(p, "spawn:doors", 3.4).add(3, 0, -1.5), in(p, 0, 1.6, 112));
            });
            case 826 -> shot("24-two-doors");
            case 828 -> server(mc, p -> {
                CivilianEntity white = Asylum.person(p.serverLevel(), stay(p), Asylum.WHITE);
                check(white != null, "the guide in white stands at the doors");
                if (white == null) return;
                to(p, in(p, "guide:light", 1).add(0, 0, -2.2), 0);
                Asylum.talkTo(p, white);
                Dialogue.advance(p);
                camera(mc, in(p, "guide:light", 2.4).add(3.2, 0, -2.5), in(p, "guide:light", 1.4).add(0, 0, -1));
            });
            case 874 -> shot("25-guide-question");
            case 876 -> server(mc, p -> {
                Dialogue.finish(p);
                check(Asylum.skip(p), "through the right door");
                to(p, in(p, "spawn:threshold", 1), 0);
                camera(mc, in(p, "spawn:threshold", 2.6).add(-2.5, 0, -1), in(p, "hiro:9", 1.2));
            });
            case 894 -> shot("26-threshold");
            case 896 -> server(mc, p -> {
                to(p, in(p, "hiro:9", 1).add(-1.5, 0, -1.5), 0);
                camera(mc, in(p, "hiro:9", 2.4).add(-4, 0, -2.5), in(p, "hiro:9", 1.4).add(-.8, 0, -.8));
            });
            case 964 -> shot("27-farewell");
            case 974 -> server(mc, p -> {
                check(Dialogue.of(p) != null, "Hiro says goodbye in the box");
                Dialogue.finish(p);
                to(p, in(p, "light", 1).add(1, 0, 1), 0);
                camera(mc, in(p, 0, 3.4, Asylum.mark("light").getZ() - 6), in(p, 0, 1.2, Asylum.mark("light").getZ() + 1));
            });
            case 1002 -> shot("28-into-the-light");
            case 1044 -> {
                mc.options.hideGui = false;
                camera(mc, null, null);
                server(mc, p -> {
                    // Home: face the longest clear way, a little up, so the shot shows where they woke.
                    float best = 0; int far = -1;
                    for (int yaw = 0; yaw < 360; yaw += 45) {
                        Vec3 dir = Vec3.directionFromRotation(0, yaw);
                        int clear = 0;
                        while (clear < 24 && p.level().getBlockState(BlockPos.containing(p.getEyePosition().add(dir.scale(clear + 1)))).isAir()) clear++;
                        if (clear > far) { far = clear; best = yaw; }
                    }
                    p.connection.teleport(p.getX(), p.getY(), p.getZ(), best, -8);
                    p.serverLevel().setDayTime(6000);
                    check(!Asylum.inside(p), "the light sent them home");
                    check(PlayerAbilityService.getData(p).assignedPower().isEmpty(), "no power came home");
                    check(p.getInventory().countItem(Items.DIAMOND_SWORD) == 1, "they kept what they carried");
                    check(BossLives.left(p, BossLives.Fight.WITHER) == BossLives.MAX, "every life back");
                });
            }
            case 1074 -> shot("29-home");
            case 1084 -> {
                boolean pass = photos >= PHOTOS && !failed;
                System.out.println("ASYLUM_PREVIEW_RESULT " + (pass ? "PASS" : "FAIL") + ": " + photos + " photos");
                if (photos < PHOTOS) PreviewQuiet.report("ASYLUM_PREVIEW FAIL only " + photos + " photos");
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
            System.out.println("ASYLUM_CAPTURE " + pending);
        } catch (Exception ex) { fail("capture " + pending + ": " + ex); }
        pending = null;
    }
}
