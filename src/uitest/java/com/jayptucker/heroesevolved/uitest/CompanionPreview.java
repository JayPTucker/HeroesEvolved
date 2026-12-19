package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.gifted.GuardianDown;
import com.jayptucker.heroesevolved.gui.screen.GuideScreen;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.claire.ClaireHome;
import com.jayptucker.heroesevolved.story.claire.ClaireStory;
import com.jayptucker.heroesevolved.story.companion.CompanionEntity;
import com.jayptucker.heroesevolved.story.companion.CompanionFight;
import com.jayptucker.heroesevolved.story.companion.PeterHome;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.time.wayback.WayBackData;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BedPart;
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
 * Peter and Claire as companions (story/companion), photographed from the side: both asleep in their own beds at night,
 * awake and fighting a monster near home, crossing into the Nether beside the one they follow, Claire's blood thread
 * mending her friend, her catch of a killing blow, Peter catching a friend's deadly fall (story/companion/PeterPick),
 * Peter mending asleep in his bed after a beating, and the Guide's page.
 * Run with {@code ./gradlew runClient --init-script tools/companion-preview.init.gradle}; shots land in
 * {@code build/companion-preview/screenshots/}.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class CompanionPreview {
    /** Home, well away from the bunker the prologue leaves at the world's origin. */
    private static final BlockPos O = new BlockPos(160, -60, 120);
    /** The beds' feet (Peter's, Claire's), facing south. */
    private static final BlockPos PETER_BED = O.offset(4, 0, 0), CLAIRE_BED = O.offset(7, 0, 0);
    private static final BlockPos NETHER = new BlockPos(8, 72, 8);
    private static boolean started, slept, guarded, crossed, mended, caught, mending, arrived, fallCaught;
    private static int ticks, age, photos, mendFrom = -1, arrivedAt = -1000, fallFrom = -1;
    private static volatile boolean fallSeen;
    private static volatile String fallWith = "";
    private static String pending;
    private static float healthBefore;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.companion"); }

    private static void server(Minecraft mc, Consumer<ServerPlayer> action) {
        var id = mc.player.getUUID();
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try { action.accept(server.getPlayerList().getPlayer(id)); }
            catch (RuntimeException error) { PreviewQuiet.report("COMPANION_PREVIEW FAIL step at " + age + ": " + error); error.printStackTrace(); }
        });
    }

    private static void shot(String name) { pending = "companion-" + name + ".png"; }

    /** Old chat (the bunker's waking lines) cleared before a photograph that has nothing to say. */
    private static void quiet() { Minecraft.getInstance().gui.getChat().clearMessages(false); }

    private static void look(Vec3 eye, Vec3 at) {
        Minecraft.getInstance().options.setCameraType(CameraType.THIRD_PERSON_BACK);
        TempestCamera.fix(eye, at);
    }

    private static void bed(ServerLevel level, BlockPos foot) {
        level.setBlock(foot, Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH).setValue(BedBlock.PART, BedPart.FOOT), 3);
        level.setBlock(foot.south(), Blocks.RED_BED.defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH).setValue(BedBlock.PART, BedPart.HEAD), 3);
    }

    /** A plank floor round the beds, a lantern on a post at each end: home. */
    private static void home(ServerLevel level) {
        for (BlockPos p : BlockPos.betweenClosed(O.offset(1, -1, -3), O.offset(10, -1, 4))) level.setBlock(p, Blocks.SPRUCE_PLANKS.defaultBlockState(), 3);
        for (int x : new int[] {1, 10}) {
            level.setBlock(O.offset(x, 0, -3), Blocks.SPRUCE_FENCE.defaultBlockState(), 3);
            level.setBlock(O.offset(x, 1, -3), Blocks.LANTERN.defaultBlockState(), 3);
        }
        bed(level, PETER_BED);
        bed(level, CLAIRE_BED);
    }

    private static Vec3 beds() { return Vec3.atCenterOf(PETER_BED).add(1.5, 0, .5); }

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
            mc.createWorldOpenFlows().createFreshLevel("Companions-" + System.currentTimeMillis(),
                    new LevelSettings("Companion preview", GameType.SURVIVAL, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(77L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        if (age >= 100) mc.getToasts().clear();
        ++age;
        switch (age) {
            case 104 -> server(mc, PrologueService::skip);
            case 110 -> server(mc, p -> {
                CryoChamberService.release(p);
                p.setGameMode(GameType.SURVIVAL);
                p.removeAllEffects();
                ServerLevel world = p.getServer().overworld();
                world.setWeatherParameters(24000, 0, false, false);
                world.setDayTime(14000);
                home(world);
                p.teleportTo(world, O.getX() + 5.5, O.getY(), O.getZ() - 6.5, 180, -70);
                p.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 100000, 0, false, false));
                WayBackData.get(p.getServer()).win();
                PeterHome.reset(p.getServer());
                ClaireStory.reset(p.getServer());
            });
            case 116 -> server(mc, p -> {
                System.out.println("COMPANION_PREVIEW " + PeterHome.summon(p));
                System.out.println("COMPANION_PREVIEW " + ClaireStory.freeNow(p));
            });
            case 124 -> server(mc, p -> {
                MinecraftServer s = p.getServer();
                CompanionEntity peter = PeterHome.find(s), claire = ClaireHome.find(s);
                peter.claimBed(PETER_BED.south());
                claire.claimBed(CLAIRE_BED.south());
                peter.goHome();
                claire.goHome();
            });
            case 170 -> { mc.options.guiScale().set(2); mc.resizeDisplay(); mc.options.hideGui = false; mc.setScreen(null); }
            // Night: both asleep in their own beds, from the side.
            case 260 -> {
                look(beds().add(-5, 3.2, 6.5), beds().add(0, -.4, 0));
                server(mc, p -> {
                    MinecraftServer s = p.getServer();
                    slept = PeterHome.find(s).isSleeping() && ClaireHome.find(s).isSleeping();
                    System.out.println("COMPANION_PREVIEW night: Peter " + PeterHome.status(s) + " | Claire " + ClaireHome.status(s));
                    if (!slept) PreviewQuiet.report("COMPANION_PREVIEW FAIL they aren't both asleep at night");
                });
            }
            case 264 -> quiet();
            case 266 -> shot("01-asleep-in-their-beds");
            case 270 -> look(beds().add(4.5, 1.6, 4), beds().add(0, -.4, .3));
            case 276 -> shot("02-asleep-close");
            // A monster comes within 24 blocks of home: they wake and go for it.
            case 290 -> server(mc, p -> {
                Zombie z = EntityType.ZOMBIE.create(p.serverLevel());
                z.moveTo(beds().x + 13, O.getY(), beds().z + 1, 90, 0);
                z.setPersistenceRequired();
                z.setNoAi(true);
                p.serverLevel().addFreshEntity(z);
            });
            case 300 -> look(beds().add(4, 3, -9), beds().add(6, 0, 1));
            case 330 -> {
                server(mc, p -> {
                    MinecraftServer s = p.getServer();
                    guarded = !PeterHome.find(s).isSleeping() && !ClaireHome.find(s).isSleeping()
                            && (PeterHome.find(s).getTarget() instanceof Zombie || ClaireHome.find(s).getTarget() instanceof Zombie);
                    System.out.println("COMPANION_PREVIEW guarding: Peter " + PeterHome.status(s) + " | Claire " + ClaireHome.status(s));
                    if (!guarded) PreviewQuiet.report("COMPANION_PREVIEW FAIL they didn't wake to guard home");
                });
                shot("03-awake-guarding-home");
            }
            case 350 -> shot("04-guarding-fight");
            // Day; they follow the player, who goes through to the Nether.
            case 380 -> server(mc, p -> {
                for (Zombie z : p.serverLevel().getEntitiesOfClass(Zombie.class, p.getBoundingBox().inflate(64))) z.discard();
                p.serverLevel().setDayTime(1000);
                MinecraftServer s = p.getServer();
                p.teleportTo(p.serverLevel(), O.getX() + 5.5, O.getY(), O.getZ() - 10.5, 180, -70);
                PeterHome.find(s).follow(p);
                ClaireHome.find(s).follow(p);
                ServerLevel nether = s.getLevel(Level.NETHER);
                nether.getChunk(NETHER.getX() >> 4, NETHER.getZ() >> 4);
                for (BlockPos b : BlockPos.betweenClosed(NETHER.offset(-7, -1, -7), NETHER.offset(7, 10, 7)))
                    nether.setBlock(b, b.getY() == NETHER.getY() - 1 ? Blocks.CRIMSON_NYLIUM.defaultBlockState() : Blocks.AIR.defaultBlockState(), 2);
            });
            // A camera left fixed in the old world centres the new world's drawing on that spot, so the loading
            // screen waits for ever on the player's own section: let it go before every change of world.
            case 440 -> { TempestCamera.fix(null, null); server(mc, p -> p.teleportTo(p.getServer().getLevel(Level.NETHER), NETHER.getX() + .5, NETHER.getY(), NETHER.getZ() + .5, 0, -70)); }
            // Hurt: Claire's blood thread mends her friend.
            case 530 -> { quiet(); server(mc, p -> { p.setHealth(8); CompanionFight.readyCatch(); }); }
            case 532 -> { healthBefore = 8; mendFrom = age; }
            // A killing blow: Claire catches it.
            case 640 -> server(mc, p -> {
                p.setHealth(3);
                p.hurt(p.damageSources().generic(), 100);
                caught = p.isAlive() && p.getHealth() >= CompanionFight.CATCH_LEFT;
                if (!caught) PreviewQuiet.report("COMPANION_PREVIEW FAIL Claire didn't catch the killing blow");
            });
            case 643 -> shot("08-claire-catches-a-death");
            // Home again; Peter beaten away from home mends asleep in his bed.
            case 700 -> { TempestCamera.fix(null, null); server(mc, p -> p.teleportTo(p.getServer().overworld(), O.getX() + 5.5, O.getY(), O.getZ() - 14.5, 180, -70)); }
            // Peter beaten away from home mends asleep in his bed.
            case 900 -> { quiet(); TempestCamera.fix(null, null); }
            case 902 -> server(mc, p -> {
                CompanionEntity peter = PeterHome.find(p.getServer());
                peter.hurt(p.serverLevel().damageSources().generic(), 10_000);
            });
            case 960 -> {
                look(beds().add(-3.5, 1.6, 3.5), beds().add(-1, -.4, 0));
                server(mc, p -> {
                    CompanionEntity peter = PeterHome.find(p.getServer());
                    mending = peter != null && GuardianDown.down(peter) && peter.isSleeping();
                    System.out.println("COMPANION_PREVIEW beaten: Peter " + PeterHome.status(p.getServer()));
                    if (!mending) PreviewQuiet.report("COMPANION_PREVIEW FAIL Peter isn't mending asleep in his bed");
                });
            }
            case 966 -> shot("10-peter-mends-in-his-bed");
            case 980 -> { TempestCamera.fix(null, null); mc.options.setCameraType(CameraType.FIRST_PERSON); mc.setScreen(new GuideScreen(null).topic("gear").last()); }
            case 990 -> shot("11-guide-at-home");
            case 1010 -> {
                boolean pass = slept && guarded && crossed && mended && caught && fallCaught && mending && photos >= 11;
                if (!mended) PreviewQuiet.report("COMPANION_PREVIEW FAIL Claire never mended her friend");
                if (photos < 11) PreviewQuiet.report("COMPANION_PREVIEW FAIL only " + photos + " photos");
                System.out.println("COMPANION_PREVIEW_RESULT " + (pass ? "PASS" : "FAIL") + ": " + photos + " photos");
                server(mc, p -> { PeterHome.reset(p.getServer()); ClaireStory.reset(p.getServer()); });
                PreviewQuiet.quit();
            }
            default -> {}
        }
        // The crossing: photographed as soon as the Nether is drawn, while their arrival still glows.
        if (age > 440 && !arrived && age < 520 && mc.screen == null && mc.level != null && mc.level.dimension() == Level.NETHER) {
            arrived = true;
            arrivedAt = age;
            quiet();
            look(Vec3.atBottomCenterOf(NETHER).add(-6, 2.5, 1), Vec3.atBottomCenterOf(NETHER).add(0, .8, 0));
        }
        if (arrived && age == arrivedAt + 4) shot("05-nether-they-cross");
        if (arrived && age == arrivedAt + 20) server(mc, p -> {
            MinecraftServer s = p.getServer();
            CompanionEntity peter = PeterHome.find(s), claire = ClaireHome.find(s);
            crossed = peter != null && claire != null && peter.level() == p.level() && claire.level() == p.level()
                    && peter.distanceTo(p) < 5 && claire.distanceTo(p) < 5 && peter.distanceTo(claire) > 1;
            System.out.println("COMPANION_PREVIEW nether: Peter " + PeterHome.status(s) + " | Claire " + ClaireHome.status(s));
            if (!crossed) PreviewQuiet.report("COMPANION_PREVIEW FAIL they didn't cross into the Nether beside the player, apart");
        });
        if (arrived && age == arrivedAt + 21) { quiet(); look(Vec3.atBottomCenterOf(NETHER).add(.5, 2.2, 5.5), Vec3.atBottomCenterOf(NETHER).add(0, .9, 0)); }
        if (arrived && age == arrivedAt + 24) shot("06-nether-beside-you");
        if (age == 525 && !arrived) PreviewQuiet.report("COMPANION_PREVIEW FAIL the Nether was never drawn");
        // A deadly fall: home again (once the overworld is drawn), the player drops thirty blocks beside Peter, who
        // copies a power that catches falls and catches them before the ground, without a block.
        if (age >= 740 && fallFrom < 0 && age < 900 && mc.screen == null && mc.level != null && mc.level.dimension() == Level.OVERWORLD) {
            fallFrom = age;
            quiet();
            Vec3 at = Vec3.atBottomCenterOf(O).add(5.5, 0, -14.5);
            server(mc, p -> {
                p.teleportTo(p.serverLevel(), at.x, O.getY() + 30, at.z, 90, 0);
                p.setDeltaMovement(Vec3.ZERO);
                p.setHealth(p.getMaxHealth());
            });
            // Framed from the ground to the catch: it comes about half a second before the landing, some fifteen up.
            look(at.add(17, 8, -5), at.add(0, 8, 0));
        }
        if (fallFrom > 0 && !fallCaught && age > fallFrom + 2 && age < fallFrom + 120) {
            server(mc, p -> {
                if (fallSeen || !p.hasEffect(MobEffects.SLOW_FALLING)) return;
                var gift = com.jayptucker.heroesevolved.gifted.GiftedMobs.of(PeterHome.find(p.getServer()));
                fallWith = (gift == null ? "?" : gift.power()) + " at " + String.format("%.1f", p.getY() - O.getY()) + " up";
                fallSeen = true;
            });
            if (fallSeen) {
                fallCaught = true;
                System.out.println("COMPANION_PREVIEW fall: Peter caught it with " + fallWith);
                shot("09-peter-catches-a-fall");
            }
        }
        if (fallFrom > 0 && !fallCaught && age == fallFrom + 120) PreviewQuiet.report("COMPANION_PREVIEW FAIL Peter didn't catch the fall");
        if (age == 900 && fallFrom < 0) PreviewQuiet.report("COMPANION_PREVIEW FAIL the fall never started");
        // The mend: photographed the moment the health comes back (her thread is in the air then).
        if (mendFrom > 0 && !mended && age > mendFrom && age < 638 && mc.player.getHealth() > healthBefore + .5F) {
            mended = true;
            look(mc.player.position().add(-5.5, 2, 2), mc.player.position().add(0, 1, 0));
            shot("07-claire-mends");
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
            System.out.println("COMPANION_CAPTURE " + pending);
        } catch (Exception ex) { PreviewQuiet.report("COMPANION_PREVIEW FAIL capture " + pending + ": " + ex); }
        pending = null;
    }
}
