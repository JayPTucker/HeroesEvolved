package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.progression.PlayerProgressionService;
import com.jayptucker.heroesevolved.speed.SpeedService;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.nio.file.Files;
import java.util.function.Consumer;

/**
 * A Level 3 speedster on water for real (the client holds the keys), for Trello #214 (flag
 * {@code heroes.preview.speed.water}): running onto a pool, then letting go of Forward for a skid dodge to the left with
 * only A held, which must stay on the surface (vanilla drops the sprint without Forward), then sinking once stopped with
 * no key held; and, from the bottom of the pool, swimming up with Forward, Sprint and Jump, which must climb back onto the
 * surface and run on. Every tick is logged on both sides and photographed from the side.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class SpeedWaterPreview {
    /** Flat world: bedrock at -64, ground up to -61; the pool is 3 deep (-63..-61) from POOL_X on, LANE apart. */
    private static final int GROUND = -60, START_X = 300, POOL_X = 310, POOL_LENGTH = 200, LANE = 60, RUN_TICKS = 160;
    private static final double SURFACE = -61 + 8 / 9.0 + .001;

    private static boolean started;
    private static int ticks, worldTicks, photos;
    private static String pending;
    private static int run = -1;
    // The dodge run: lowest point while dodging, and whether it sank once stopped.
    private static double lowestDodging;
    private static boolean dodged;
    // The climb-out run: when it came out, the lowest point running after it, and how far it ran on.
    private static int outAt;
    private static double lowestAfter, outX;

    private static boolean on() { return Boolean.getBoolean("heroes.preview.speed.water"); }

    private static void onServer(Minecraft mc, Consumer<ServerPlayer> action) {
        var server = mc.getSingleplayerServer();
        server.execute(() -> action.accept(server.getPlayerList().getPlayer(mc.player.getUUID())));
    }

    private static void build(ServerPlayer p) {
        var level = p.serverLevel();
        for (int lane = 0; lane < 2; lane++)
            for (int x = POOL_X; x < POOL_X + POOL_LENGTH; x++)
                for (int z = lane * LANE - 24; z <= lane * LANE + 24; z++)
                    for (int y = -63; y <= -61; y++) level.setBlock(new BlockPos(x, y, z), Blocks.WATER.defaultBlockState(), 2);
    }

    private static void keys(Minecraft mc, boolean forward, boolean sprint, boolean left, boolean jump) {
        mc.options.keyUp.setDown(forward);
        mc.options.keySprint.setDown(sprint);
        mc.options.keyLeft.setDown(left);
        mc.options.keyJump.setDown(jump);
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
            mc.createWorldOpenFlows().createFreshLevel("Water-" + System.currentTimeMillis(),
                    new LevelSettings("Water preview", GameType.SURVIVAL, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(77L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.level == null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        worldTicks++;
        if (worldTicks == 150) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            onServer(mc, p -> {
                p.serverLevel().setDayTime(6000);
                p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty()
                        .assignDormant(ModAbilities.SUPERSPEED_ID).unlock(ModAbilities.SUPERSPEED_ID));
                p.setData(ModDataAttachments.POWER_INTRO_HISTORY, p.getData(ModDataAttachments.POWER_INTRO_HISTORY).with(ModAbilities.SUPERSPEED_ID));
                p.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 20 * 600, 4, false, false));
                p.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 20 * 600, 0, false, false));
                PlayerProgressionService.setLevel(p, 3);
                build(p);
            });
        }
        int since = worldTicks - 200;
        if (since < 0) return;
        int i = since / RUN_TICKS, t = since % RUN_TICKS;
        if (i >= 2) {
            if (t == 0 && i == 2) {
                keys(mc, false, false, false, false);
                TempestCamera.fix(null, null);
                PreviewQuiet.check("WATER", photos == 4, "every photograph taken (" + photos + ")");
                PreviewQuiet.quit();
            }
            return;
        }
        run = i;
        var pl = mc.player;
        int z = i * LANE;
        if (t == 0) {
            keys(mc, false, false, false, false);
            onServer(mc, p -> {
                SpeedService.stop(p);
                if (run == 0) p.teleportTo(p.serverLevel(), START_X + .5, GROUND, z + .5, -90, 0);
                else p.teleportTo(p.serverLevel(), POOL_X + 6.5, -63, z + .5, -90, -35);
                p.setDeltaMovement(Vec3.ZERO);
                PlayerEnergyService.restore(p, 999);
            });
        }
        if (t == 8) onServer(mc, SpeedService::toggle);
        if (t == 12) {
            pl.setYRot(-90);
            pl.setXRot(i == 0 ? 0 : -35);
            lowestDodging = lowestAfter = Double.MAX_VALUE;
            dodged = false;
            outAt = -1;
            TempestCamera.fix(new Vec3(POOL_X + 22, -57, z - 14), new Vec3(POOL_X + 22, -60.5, z));
        }
        if (t >= 20) System.out.printf("WATER_C run=%d t=%d x=%.2f y=%.3f z=%.2f ground=%s water=%s sprint=%s swim=%s%n", i, t,
                pl.getX(), pl.getY(), pl.getZ(), pl.onGround(), pl.isInWater(), pl.isSprinting(), pl.isSwimming());
        if (i == 0) dodgeRun(mc, pl, t);
        else climbRun(mc, pl, t);
    }

    /** Onto the pool at a run, then a skid dodge left with only A held, then nothing held. */
    private static void dodgeRun(Minecraft mc, net.minecraft.client.player.LocalPlayer pl, int t) {
        if (t == 20) keys(mc, true, true, false, false);
        if (t == 40) {
            boolean onWater = pl.getX() > POOL_X + 1 && Math.abs(pl.getY() - SURFACE) < .05;
            PreviewQuiet.check("WATER", onWater, String.format("ran out onto the water (x=%.2f y=%.3f)", pl.getX(), pl.getY()));
            keys(mc, false, false, true, false);
            onServer(mc, p -> dodged = FightingStyles.dodge(p, FightingStyles.Dodge.LEFT));
        }
        if (t == 43) pending = "water-dodge-a.png";
        if (t > 40 && t <= 47) lowestDodging = Math.min(lowestDodging, pl.getY());
        if (t == 45) pending = "water-dodge-b.png";
        if (t == 46) keys(mc, false, false, false, false);
        if (t == 100) {
            PreviewQuiet.report(String.format("WATER dodge accepted=%s lowest=%.3f surface=%.3f", dodged, lowestDodging, SURFACE));
            PreviewQuiet.check("WATER", lowestDodging > SURFACE - .05, "a dodge and A alone keep the runner on the water");
            PreviewQuiet.check("WATER", pl.getY() < SURFACE - .3, String.format("stopped with no key held, the runner sinks (y=%.3f)", pl.getY()));
        }
    }

    /** From the bottom of the pool: swim up with Forward, Sprint and Jump, climb out, and run on. */
    private static void climbRun(Minecraft mc, net.minecraft.client.player.LocalPlayer pl, int t) {
        if (t == 20) keys(mc, true, true, false, true);
        boolean onTop = pl.onGround() && !pl.isInWater() && Math.abs(pl.getY() - SURFACE) < .05;
        if (outAt < 0 && t > 20 && !pl.isInWater() && pl.getY() > SURFACE - .05) {
            outAt = t;
            outX = pl.getX();
            keys(mc, true, true, false, false);
            pending = "water-climb-a.png";
        }
        if (outAt > 0 && t > outAt + 6 && t <= outAt + 30) lowestAfter = Math.min(lowestAfter, pl.getY());
        if (outAt > 0 && t == outAt + 30) {
            PreviewQuiet.check("WATER", lowestAfter > SURFACE - .05 && onTop, "and stays on it, running");
            PreviewQuiet.check("WATER", pl.getX() - outX > 5, String.format("and runs on across it (%.1f blocks)", pl.getX() - outX));
        }
        if (outAt > 0 && t == outAt + 12) pending = "water-climb-b.png";
        if (t == 110) {
            keys(mc, false, false, false, false);
            PreviewQuiet.report(String.format("WATER climb out at t=%d lowest after=%.3f", outAt - 20, lowestAfter));
            PreviewQuiet.check("WATER", outAt > 0 && outAt - 20 <= 40, "a swimmer swimming up climbs out onto the water");
        }
    }

    /** The server's view of the same runs, to catch corrections the client never shows. */
    @SubscribeEvent public static void server(ServerTickEvent.Post e) {
        if (!on() || run < 0) return;
        var players = e.getServer().getPlayerList().getPlayers();
        if (players.isEmpty()) return;
        ServerPlayer p = players.getFirst();
        if (p.getX() > START_X - 1 && p.getX() < POOL_X + POOL_LENGTH)
            System.out.printf("WATER_S run=%d x=%.2f y=%.3f sprint=%s%n", run, p.getX(), p.getY(), p.isSprinting());
    }

    @SubscribeEvent public static void render(RenderFrameEvent.Post e) {
        if (pending == null) return;
        var mc = Minecraft.getInstance();
        try (var image = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            var out = mc.gameDirectory.toPath().resolve("screenshots").resolve(pending);
            Files.createDirectories(out.getParent());
            image.writeToFile(out);
            photos++;
            System.out.println("WATER_CAPTURE " + pending);
        } catch (Exception ex) { PreviewQuiet.report("WATER FAIL screenshot " + ex); }
        pending = null;
    }
}
