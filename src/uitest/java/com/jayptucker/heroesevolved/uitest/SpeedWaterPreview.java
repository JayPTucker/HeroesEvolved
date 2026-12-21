package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.ability.registry.ModAbilities;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.client.effects.setpiece.SurfaceWake;
import com.jayptucker.heroesevolved.combat.FightingStyles;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.energy.PlayerEnergyService;
import com.jayptucker.heroesevolved.hazard.SuitItems;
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
import net.minecraft.world.entity.EquipmentSlot;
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
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.nio.file.Files;
import java.util.function.Consumer;

/**
 * A Level 3 speedster on water for real (the client holds the keys), for Trello #214 (flag
 * {@code heroes.preview.speed.water}): running onto a pool, then letting go of Forward for a skid dodge to the left with
 * only A held, which must stay on the surface (vanilla drops the sprint without Forward), then sinking once stopped with
 * no key held; and, from the bottom of the pool, swimming up with Forward, Sprint and Jump, which must climb back onto the
 * surface and run on. Every tick is logged on both sides and photographed from the side. Then the same dodge over and
 * over ({@link #skids}), since one alone only shows whether that one was lucky. Then the wake a run leaves
 * ({@code SurfaceWake}): at the slowest pace and the fastest, from every side, a hop, a hard turn, and stopping dead.
 * {@code -Ppart=skids} or {@code -Ppart=wakes} runs only that part.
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

    /** Which part to run: {@code all}, {@code skids} or {@code wakes}. */
    private static final String PART = System.getProperty("heroes.preview.speed.water.part", "all");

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
        mc.options.keyRight.setDown(false);
        mc.options.keyDown.setDown(false);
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
        int runs = PART.equals("all") ? 2 * RUN_TICKS : 0, skids = PART.equals("wakes") ? 0 : SKIDS * SKID_TICKS;
        if (since >= runs) {
            run = -1;
            int at = since - runs;
            if (at < skids) skids(mc, at / SKID_TICKS, at % SKID_TICKS);
            else if (at == skids && skids > 0) skidsDone(mc);
            else if (PART.equals("skids")) PreviewQuiet.quit();
            else {
                // The dodges' last checks took a tick of their own: the first wake's setup is its tick 0, so it starts after.
                int from = at - skids - (skids > 0 ? 1 : 0);
                wake(mc, from / WAKE_TICKS, from % WAKE_TICKS);
            }
            return;
        }
        int i = since / RUN_TICKS, t = since % RUN_TICKS;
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

    // ------------------------------------------------------------------ the dodge, over and over

    /** Dodges: left, right and back in turn, each group of three {@link #PHASE} ms later in the client's tick. */
    private static final int SKIDS = 15, SKID_TICKS = 38, PHASE = 10;
    private static final FightingStyles.Dodge[] WAYS = {FightingStyles.Dodge.LEFT, FightingStyles.Dodge.RIGHT, FightingStyles.Dodge.BACK};
    private static int skidAt, skidAirborne, taken, dropped, unshot;
    private static double skidLowest;
    private static volatile boolean accepted;

    /**
     * A skid's pushes leave the server a tick apart, and whether the client ticks between the first two depends only on
     * when in its tick the key was pressed. So the same dodge is sent at every phase of the tick: a fault in the first
     * push alone hid behind the second one most of the time in single player.
     */
    private static void skids(Minecraft mc, int i, int t) {
        var pl = mc.player;
        var way = WAYS[i % WAYS.length];
        if (t == 0) {
            keys(mc, false, false, false, false);
            skidAt = -1;
            onServer(mc, p -> {
                SpeedService.stop(p);
                p.teleportTo(p.serverLevel(), POOL_X - 4.5, GROUND, .5, -90, 0);
                p.setDeltaMovement(Vec3.ZERO);
                PlayerEnergyService.restore(p, 999);
            });
            TempestCamera.fix(new Vec3(POOL_X + 14, -56.5, -14), new Vec3(POOL_X + 12, -60, 0));
        }
        if (t == 4) onServer(mc, SpeedService::toggle);
        if (t == 6) pl.setYRot(-90);
        if (t == 8) keys(mc, true, true, false, false);
        if (skidAt < 0 && t > 8 && t < SKID_TICKS - 9 && pl.getX() > POOL_X + 10 && onWater(pl)) {
            skidAt = t;
            skidAirborne = 0;
            skidLowest = Double.MAX_VALUE;
            accepted = false;
            keys(mc, false, false, way == FightingStyles.Dodge.LEFT, false);
            mc.options.keyRight.setDown(way == FightingStyles.Dodge.RIGHT);
            mc.options.keyDown.setDown(way == FightingStyles.Dodge.BACK);
            var server = mc.getSingleplayerServer();
            var id = pl.getUUID();
            java.util.concurrent.CompletableFuture.delayedExecutor(i / WAYS.length * PHASE, java.util.concurrent.TimeUnit.MILLISECONDS)
                    .execute(() -> server.execute(() -> accepted = FightingStyles.dodge(server.getPlayerList().getPlayer(id), way)));
            return;
        }
        if (skidAt < 0) return;
        int since = t - skidAt;
        if (since <= 7) {
            skidLowest = Math.min(skidLowest, pl.getY());
            if (!pl.onGround()) skidAirborne++;
        }
        if (since == 4 && i < WAYS.length) { pending = "skid-" + way.name().toLowerCase(java.util.Locale.ROOT) + ".png"; unshot++; }
        if (since == 7) {
            boolean fell = skidLowest < SURFACE - .05;
            if (accepted) taken++;
            if (fell) dropped++;
            System.out.printf("WATER_SKID %d %s +%dms accepted=%s lowest=%.3f airborne=%d %s%n", i, way, i / WAYS.length * PHASE,
                    accepted, skidLowest, skidAirborne, fell ? "FELL IN" : "stayed up");
        }
    }

    private static void skidsDone(Minecraft mc) {
        keys(mc, false, false, false, false);
        TempestCamera.fix(null, null);
        PreviewQuiet.check("WATER", taken == SKIDS, "every dodge was taken (" + taken + " of " + SKIDS + ")");
        PreviewQuiet.check("WATER", dropped == 0, "no dodge drops the runner in, whenever in the tick it comes (" + dropped + " of " + SKIDS + " did)");
    }

    // ------------------------------------------------------------------ the wake

    private static final int WAKE_TICKS = 84, SHOT = 56;
    /** One run across the pool: where the camera rides (or null: the player's own view), and whether at the top pace. */
    private record Wake(String name, boolean fast, Vec3 seat, Vec3 aim) {}
    private static final Wake[] WAKES = {
            new Wake("slow-side", false, new Vec3(-2.5, 1.6, 6.5), new Vec3(-2.5, .7, 0)),
            new Wake("fast-side", true, new Vec3(-7, 2.4, 13), new Vec3(-7, 1.6, 0)),
            new Wake("fast-own-view", true, null, null),
            new Wake("fast-behind", true, new Vec3(-15, 4.5, 3), new Vec3(0, 1, 0)),
            new Wake("fast-ahead", true, new Vec3(6, 2, 3.5), new Vec3(-5, 1.2, 0)),
            new Wake("fast-turn", true, new Vec3(-4, 8, -13), new Vec3(-3, .5, 0)),
            new Wake("fast-first-person", true, null, null),
            new Wake("stop", true, null, null),
    };
    private static Vec3 seat, aim;
    private static float slow, fast;
    private static int cuts, steps = 100, entered, landed, crowns;

    private static void wake(Minecraft mc, int i, int t) {
        if (i >= WAKES.length) {
            if (i > WAKES.length || t > 0) return;
            keys(mc, false, false, false, false);
            seat = null;
            TempestCamera.fix(null, null);
            PreviewQuiet.check("WATER", slow > .3F && fast > slow * 2, String.format("faster is bigger: %.2f blocks slow, %.2f at the top", slow, fast));
            PreviewQuiet.check("WATER", cuts == 0, "every wake is unbroken (" + cuts + " cuts)");
            PreviewQuiet.check("WATER", steps >= 2, "every run shows its footfalls (at least " + steps + ")");
            PreviewQuiet.check("WATER", entered == WAKES.length, "running onto the water throws up a crown: " + entered + " of " + WAKES.length);
            PreviewQuiet.check("WATER", landed == 1, "so does landing on it from a hop");
            PreviewQuiet.check("WATER", photos == (PART.equals("all") ? 4 : 0) + unshot + WAKES.length + 2, "every photograph taken (" + photos + ")");
            PreviewQuiet.quit();
            return;
        }
        Wake w = WAKES[i];
        var pl = mc.player;
        boolean stop = w.name.equals("stop"), hop = w.name.equals("fast-ahead");
        if (t == 0) {
            keys(mc, false, false, false, false);
            seat = w.seat;
            aim = w.aim;
            TempestCamera.fix(null, null);
            mc.options.setCameraType(w.name.endsWith("first-person") ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK);
            onServer(mc, p -> {
                SpeedService.stop(p);
                PlayerProgressionService.setLevel(p, w.fast ? 15 : 3);
                // Without the suit a run this fast burns them, and each burn checks their stride.
                p.setItemSlot(EquipmentSlot.HEAD, new ItemStack(SuitItems.VELOCITY_COWL.get()));
                p.setItemSlot(EquipmentSlot.CHEST, new ItemStack(SuitItems.VELOCITY_SUIT.get()));
                p.setItemSlot(EquipmentSlot.LEGS, new ItemStack(SuitItems.VELOCITY_LEGGINGS.get()));
                p.setItemSlot(EquipmentSlot.FEET, new ItemStack(SuitItems.VELOCITY_BOOTS.get()));
                p.teleportTo(p.serverLevel(), START_X + .5, GROUND, w.name.endsWith("turn") ? -14.5 : .5, -90, 0);
                p.setDeltaMovement(Vec3.ZERO);
                PlayerEnergyService.restore(p, 999);
            });
        }
        if (t == 6) onServer(mc, SpeedService::toggle);
        if (t == 8) { pl.setYRot(-90); pl.setXRot(w.name.endsWith("first-person") ? 8 : 0); }
        if (t == 10) keys(mc, true, true, false, false);
        if (t == 13 || t == 14) onServer(mc, p -> {
            for (int k = 0; k < 8; k++) SpeedService.changeSpeed(p, w.fast ? 1 : -1);
            if (w.fast) SpeedService.atLeastMomentum(p, 100);
        });
        // The first stride off the shore: one crown, whatever pace.
        if (t > 10 && t < 45 && FIRST[i] == 0 && onWater(pl)) FIRST[i] = t;
        if (FIRST[i] > 0 && t == FIRST[i] + 3 && SurfaceWake.splashes() > 0) entered++;
        if (hop && t == 26) keys(mc, true, true, false, true);
        if (hop && t == 28) keys(mc, true, true, false, false);
        if (hop && t > 28 && SurfaceWake.splashes() > crowns) landed++;
        crowns = SurfaceWake.splashes();
        if (w.name.endsWith("turn") && t >= 44 && t < 58) pl.setYRot(-90 + (t - 43) * 5);
        if (stop) { stopDead(mc, pl, t); return; }
        if (t == SHOT) {
            int id = pl.getId();
            float high = SurfaceWake.sprayHeight(id);
            if (w.fast) fast = Math.max(fast, high); else slow = high;
            cuts += SurfaceWake.breaks(id, 8);
            steps = Math.min(steps, SurfaceWake.footfalls(id));
            pending = "wake-" + (i + 1) + "-" + w.name + ".png";
            System.out.printf("WATER_WAKE %s pace=%.2f spray=%.2f footfalls=%d cuts=%d%n", w.name,
                    Math.hypot(pl.getX() - pl.xo, pl.getZ() - pl.zo), high, SurfaceWake.footfalls(id), SurfaceWake.breaks(id, 8));
        }
    }

    private static final int[] FIRST = new int[WAKES.length];

    private static boolean onWater(net.minecraft.client.player.LocalPlayer pl) {
        return com.jayptucker.heroesevolved.speed.SpeedMovement.onWaterRun(pl);
    }

    /** Lets go of every key at the top pace, seen from a still camera beside where they stop: the wave ahead, then sinking. */
    private static void stopDead(Minecraft mc, net.minecraft.client.player.LocalPlayer pl, int t) {
        if (t == 40) {
            keys(mc, false, false, false, false);
            Vec3 at = pl.position().add(4, 0, 0);
            seat = null;
            TempestCamera.fix(at.add(1, 3.2, 10), at.add(1, .8, 0));
        }
        if (t == 47) pending = "wake-8-stop-a.png";
        if (t == 52) pending = "wake-8-stop-b.png";
        if (t == 64) pending = "wake-8-stop-c.png";
    }

    @SubscribeEvent public static void camera(RenderFrameEvent.Pre e) {
        var mc = Minecraft.getInstance();
        if (!on() || seat == null || mc.player == null) return;
        Vec3 at = mc.player.getPosition(e.getPartialTick().getGameTimeDeltaPartialTick(false));
        TempestCamera.fix(at.add(seat), at.add(aim));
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
