package com.jayptucker.heroesevolved.wither;

import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.gifted.GiftedMobs;
import com.jayptucker.heroesevolved.gui.screen.AdminScreen;
import com.jayptucker.heroesevolved.network.ClientScreenTintState;
import com.jayptucker.heroesevolved.admin.AdminService;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.components.Button;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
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
import java.util.function.Consumer;

/**
 * Photographs the Wither speaking before its fight (Trello #257: the wall of light round the dais, its lines in chat) and
 * hard mode: its light falling over the Overworld after its first defeat, and a zombie that rose with a power in it.
 * Flag {@code heroes.preview.witherTouch}; shots in {@code build/wither-touch-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class WitherTouchPreview {
    private static final int PHOTOS = 9;
    private static boolean started, failed;
    private static int startup, age, photos;
    private static String capture;
    private static Mob touched;

    private static void server(Consumer<ServerPlayer> task) {
        var mc = Minecraft.getInstance();
        var id = mc.player.getUUID();
        mc.getSingleplayerServer().execute(() -> {
            try { task.accept(mc.getSingleplayerServer().getPlayerList().getPlayer(id)); }
            catch (Throwable e) { e.printStackTrace(); check(false, "step at " + age + ": " + e); }
        });
    }

    private static void check(boolean ok, String what) {
        if (!ok) failed = true;
        PreviewQuiet.report("WITHER_TOUCH " + (ok ? "PASS " : "FAIL ") + what);
    }

    private static void look(Vec3 eye, Vec3 at) {
        Minecraft.getInstance().options.setCameraType(eye == null ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK);
        TempestCamera.fix(eye, at);
    }

    private static void at(ServerPlayer p, Vec3 feet, float yaw, float pitch) {
        p.teleportTo(p.serverLevel(), feet.x, feet.y, feet.z, yaw, pitch);
        p.connection.teleport(feet.x, feet.y, feet.z, yaw, pitch);
    }

    private static void click(String text) {
        var mc = Minecraft.getInstance();
        if (mc.screen instanceof AdminScreen screen) for (var child : screen.children())
            if (child instanceof Button button && button.getMessage().getString().contains(text) && button.active) {
                screen.mouseClicked(button.getX() + button.getWidth() / 2D, button.getY() + button.getHeight() / 2D, 0);
                return;
            }
        check(false, "click " + text);
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("heroes.preview.witherTouch")) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup > 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(10);
            mc.options.guiScale().set(2);
            mc.resizeDisplay();
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Wither-Touch-" + System.currentTimeMillis(),
                    new LevelSettings("Wither Touch", GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(73, false, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        age++;
        mc.getToasts().clear();
        ClientScreenTintState.clear();
        Vec3 floor = WitherGeometry.floor();
        switch (age) {
            case 104 -> server(PrologueService::skip);
            case 115 -> server(p -> {
                CryoChamberService.release(p);
                p.removeAllEffects();
                WitherArena.reset(p.getServer(), false);
                WitherData.get(p.getServer()).gather();
                at(p, new Vec3(150.5, -60, 150.5), 0, 0);
            });
            case 140 -> server(p -> PreviewQuiet.report("WITHER_TOUCH_BREACH " + WitherArena.operatorStart(p, 0)));
            // It arrives (not skipped this time), then speaks behind its wall.
            case 330 -> server(p -> {
                check(WitherArena.operatorStart(p, 1).startsWith("Entered"), "entered the fight");
                p.setGameMode(GameType.SURVIVAL);
                p.getAbilities().invulnerable = true;
                p.onUpdateAbilities();
                at(p, floor.add(4, 0, 17), 180, 0);
            });
            case 330 + WitherGeometry.ARRIVAL_TICKS + 20 -> server(p -> {
                var b = WitherArena.boss();
                check(b != null && b.speaking(), "it speaks after it arrives");
                float hp = b.getHealth();
                b.invulnerableTime = 0;
                check(!b.hurt(b.damageSources().playerAttack(p), 5) && b.getHealth() == hp, "no harm while it speaks");
                at(p, floor.add(2, 0, 5), 180, 0);
            });
            case 330 + WitherGeometry.ARRIVAL_TICKS + 24 -> server(p ->
                    check(p.position().subtract(floor).horizontalDistance() > WitherSpeech.HOLD - 1.5, "its wall puts them back outside it"));
            case 330 + WitherGeometry.ARRIVAL_TICKS + 200 -> {
                mc.options.hideGui = false;
                look(floor.add(-18, 9, 16), floor.add(0, 3, 0));
            }
            case 330 + WitherGeometry.ARRIVAL_TICKS + 216 -> capture = "01-it-speaks-behind-its-wall.png";
            case 330 + WitherGeometry.ARRIVAL_TICKS + 230 -> {
                mc.options.hideGui = true;
                look(floor.add(-18, 9, 16), floor.add(0, 3, 0));
            }
            case 330 + WitherGeometry.ARRIVAL_TICKS + 240 -> capture = "02-the-wall-round-the-dais.png";
            case 330 + WitherGeometry.ARRIVAL_TICKS + 250 -> server(p ->
                    check(WitherArena.operatorStart(p, 5).contains("stops talking") && !WitherArena.boss().speaking(), "the console skips its speech"));
            case 330 + WitherGeometry.ARRIVAL_TICKS + 254 -> capture = "03-the-wall-comes-down.png";
            // Home, at night: its light scattered (as its first defeat does), falling over the land.
            case 700 -> server(p -> {
                WitherArena.reset(p.getServer(), false);
                p.setGameMode(GameType.CREATIVE);
                p.getServer().overworld().setDayTime(15000);
            });
            case 720 -> server(p -> {
                at(p, new Vec3(150.5, -60, 150.5), 200, -62);
                check(WitherArena.operatorStart(p, 6).contains("hard mode on") && WitherTouch.scattered(p.getServer()), "the console scatters its light");
            });
            case 722 -> look(null, null);
            case 750 -> capture = "04-a-seam-opens-in-the-sky.png";
            case 775 -> server(p -> at(p, new Vec3(150.5, -60, 150.5), 200, -24));
            case 790 -> capture = "05-its-light-falls.png";
            case 830 -> {
                look(new Vec3(150.5, -50, 120.5), new Vec3(150.5, -54, 170.5));
            }
            case 840 -> capture = "06-on-the-land-all-round.png";
            case 880 -> capture = "07-landing-rings.png";
            // A zombie spawning on its own rises with a power in it.
            case 930 -> server(p -> {
                double chance = HeroesEvolvedConfig.COMMON.witherTouchedChance.get();
                HeroesEvolvedConfig.COMMON.witherTouchedChance.set(1.0D);
                var level = p.serverLevel();
                var zombie = EntityType.ZOMBIE.create(level);
                zombie.moveTo(150.5, -60, 156.5, 180, 0);
                zombie.finalizeSpawn(level, level.getCurrentDifficultyAt(zombie.blockPosition()), MobSpawnType.NATURAL, null);
                zombie.setNoAi(true);
                zombie.setYHeadRot(180);
                zombie.setYBodyRot(180);
                level.addFreshEntity(zombie);
                HeroesEvolvedConfig.COMMON.witherTouchedChance.set(chance);
                touched = zombie;
                check(GiftedMobs.isGifted(zombie), "a zombie spawning now rises with a power");
                at(p, new Vec3(150.5, -60, 151.5), 0, 0);
            });
            case 936 -> {
                mc.options.hideGui = false;
                look(new Vec3(153.5, -58.4, 151.5), new Vec3(150.5, -59, 156.5));
            }
            case 960 -> capture = "08-touched-zombie.png";
            case 975 -> {
                look(null, null);
                mc.setScreen(null);
                AdminScreen.showPlace("fight_wither");
                server(AdminService::open);
            }
            case 995 -> click("Wither: Containment Failure");
            case 1010 -> capture = "09-admin-status.png";
            case 1020 -> server(p -> {
                check(WitherArena.operatorStart(p, 6).contains("hard mode off") && !WitherTouch.scattered(p.getServer()), "the console gathers it back");
                if (touched != null) touched.discard();
            });
            case 1030 -> {
                boolean pass = photos >= PHOTOS && !failed;
                System.out.println("WITHER_TOUCH_RESULT " + (pass ? "PASS" : "FAIL") + ": " + photos + " photos");
                if (photos < PHOTOS) PreviewQuiet.report("WITHER_TOUCH FAIL only " + photos + " photos");
                PreviewQuiet.quit();
            }
            default -> {}
        }
    }

    @SubscribeEvent
    public static void frame(RenderFrameEvent.Post event) {
        if (capture == null) return;
        var mc = Minecraft.getInstance();
        try (var shot = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            var path = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
            Files.createDirectories(path.getParent());
            shot.writeToFile(path);
            photos++;
            System.out.println("WITHER_TOUCH_CAPTURE " + capture);
        } catch (Exception e) { throw new RuntimeException(e); }
        capture = null;
    }
}
