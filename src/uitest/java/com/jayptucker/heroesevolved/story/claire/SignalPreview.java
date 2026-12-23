package com.jayptucker.heroesevolved.story.claire;

import com.jayptucker.heroesevolved.ability.data.PlayerAbilityData;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.data.ModDataAttachments;
import com.jayptucker.heroesevolved.story.bunker.CryoChamberService;
import com.jayptucker.heroesevolved.story.prologue.PrologueService;
import com.jayptucker.heroesevolved.time.wayback.WayBackData;
import com.jayptucker.heroesevolved.uitest.PreviewQuiet;
import com.jayptucker.heroesevolved.wither.WitherArena;
import com.jayptucker.heroesevolved.wither.WitherData;
import com.jayptucker.heroesevolved.wither.WitherGeometry;
import com.jayptucker.heroesevolved.worldwalking.WorldwalkingPreviewLink;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;

import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * Claire's call and the breach it breaks open (story/claire/SignalCrack, drawn by SignalArt), photographed as it happens: the
 * crack showing itself, its clock stepping to twelve, the burst held in the air, the breach standing by day and by night, from
 * the front, the side, behind and far off, and mending when the Wither's fight is over. Before that it checks where the
 * breach would open: in the open, from inside a house, in a sealed room, in the air, on an islet, and beside a friend.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class SignalPreview {
    private static final Vec3 HOME = new Vec3(150.5, -60, 150.5);
    /** One photograph: when (in the scene's own ticks), its name, where from, and what it looks at. */
    private record Take(int at, String name, Supplier<Vec3> eye, Supplier<Vec3> look) {}

    private static boolean started;
    private static int startup, age, scene, begun = -1, next;
    private static String capture;
    private static boolean told;
    private static Vec3 ground, out;
    private static List<Take> takes = List.of();

    private static ServerPlayer me() {
        var mc = Minecraft.getInstance();
        return mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
    }
    private static void server(Consumer<ServerPlayer> task) {
        Minecraft.getInstance().getSingleplayerServer().execute(() -> PreviewQuiet.guard("signal", () -> task.accept(me())));
    }
    private static void check(boolean ok, String what) { PreviewQuiet.check("SIGNAL_PREVIEW", ok, what); }

    /** A place by the breach: across it, over the ground, and out in front. */
    private static Supplier<Vec3> by(double across, double up, double front) {
        return () -> ground == null ? HOME : ground.add(out.cross(new Vec3(0, 1, 0)).scale(across)).add(out.scale(front)).add(0, up, 0);
    }
    private static Take take(int at, String name, double x, double y, double z) { return new Take(at, name, by(x, y, z), by(0, 2.7, 0)); }

    /** The scene's own clock: her call's, then the standing breach's, then its mending's. */
    private static long clock() {
        var server = Minecraft.getInstance().getSingleplayerServer();
        long now = server.overworld().getGameTime();
        return scene == 1 ? (ClaireData.get(server).onAir() < 0 ? -1 : now - ClaireData.get(server).onAir()) : begun < 0 ? -1 : now - begun;
    }

    private static void rate(ServerPlayer p, float ticks) { p.server.tickRateManager().setTickRate(ticks); }

    private static void begin(int which, List<Take> shots) {
        scene = which;
        takes = shots;
        next = 0;
        begun = (int) Minecraft.getInstance().getSingleplayerServer().overworld().getGameTime();
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        if (!Boolean.getBoolean("heroes.preview.signalbreach")) return;
        var mc = Minecraft.getInstance();
        if (!started && ++startup >= 35 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.options.renderDistance().set(8);
            mc.options.fov().set(70);
            mc.options.guiScale().set(2);
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("Signal-" + System.currentTimeMillis(),
                    new LevelSettings("Signal Preview", GameType.CREATIVE, false, Difficulty.NORMAL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(73, false, false),
                    a -> a.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        }
        if (mc.player == null || mc.getSingleplayerServer() == null || mc.getOverlay() != null || me() == null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        age++;
        if (age % 20 == 0) mc.getToasts().clear();
        if (age == 104) server(PrologueService::skip);
        if (age == 120) server(p -> {
            CryoChamberService.release(p);
            p.removeAllEffects();
            p.setData(ModDataAttachments.PLAYER_ABILITIES, PlayerAbilityData.empty());
            ServerLevel l = p.getServer().overworld();
            l.setDayTime(5000);
            p.teleportTo(l, HOME.x, HOME.y, HOME.z, 0, 0);
            p.getAbilities().flying = false;
            p.onUpdateAbilities();
        });
        if (age == 200) server(p -> {
            PreviewQuiet.report("SIGNAL_PREVIEW staged in " + p.level().dimension().location() + " on " + p.serverLevel().getBlockState(p.blockPosition().below()));
            places(p);
            WayBackData.get(p.getServer()).win();
            com.jayptucker.heroesevolved.time.wayback.WayBackPreviewLink.held(p);
            PreviewQuiet.report("SIGNAL_PREVIEW " + ClaireStory.callNow(p));
        });
        if (age == 201) begin(1, List.of(
                take(SignalGeometry.CRACK + 7, "01-a-crack-in-the-air.png", 3, 2, 7),
                new Take(SignalGeometry.CRACK + 24, "02-from-whoever-held-it.png", null, null),
                take(SignalGeometry.CRACK + 84, "03-its-hand-steps.png", 2, 1.8, 7),
                take(SignalGeometry.BREAK - 3, "04-nearly-twelve.png", 0, 1.8, 7),
                take(SignalGeometry.BREAK + 9, "05-it-whitens.png", 4, 2.4, 8),
                take(SignalGeometry.BREAK + SignalGeometry.BURST + 2, "06-it-bursts.png", 5, 2.6, 9),
                take(SignalGeometry.BREAK + SignalGeometry.STOPS + 4, "07-and-stops-dead.png", 5, 2.6, 9),
                take(SignalGeometry.BREAK + SignalGeometry.STOPS + 9, "08-held-from-the-side.png", 10, 2.6, 2),
                take(SignalGeometry.BREAK + SignalGeometry.DRAWN + 8, "09-drawn-back.png", 5, 2.6, 9),
                take(ClaireStory.CALL_TICKS + 6, "10-it-stands-open.png", 0, 1.8, 7)));
        long clock = scene == 0 ? -1 : clock();
        if (scene == 1 && clock >= SignalGeometry.CRACK - 12 && !told) { told = true; server(p -> rate(p, 3)); }
        var spot = SignalCrack.spot();
        if (scene == 1 && spot != null) { ground = spot.ground(); out = WitherGeometry.forward(spot.facing()); }
        if (clock < 0) return;
        if (next < takes.size()) {
            Take take = takes.get(next);
            if (clock >= take.at - 2 && capture == null) {
                boolean own = take.eye == null;
                mc.options.setCameraType(own ? CameraType.FIRST_PERSON : CameraType.THIRD_PERSON_BACK);
                mc.options.hideGui = !own;
                if (own) {
                    TempestCamera.fix(null, null);
                    if (ground != null) mc.player.lookAt(net.minecraft.commands.arguments.EntityAnchorArgument.Anchor.EYES, ground.add(0, 2.4, 0));
                } else TempestCamera.fix(take.eye.get(), take.look.get());
            }
            if (clock >= take.at && capture == null) { capture = take.name; next++; }
            return;
        }
        if (capture != null) return;
        switch (scene) {
            case 1 -> {
                if (clock < ClaireStory.CALL_TICKS + 12) return;
                server(p -> {
                    var data = WitherData.get(p.getServer());
                    check(WitherArena.ready() && data.signal() && data.source.at().distanceTo(ground) < .01, "it is the Wither's way in, where the crack was");
                    double off = p.position().subtract(ground).horizontalDistance();
                    check(off >= SignalGeometry.NEAR - 1 && off <= SignalGeometry.FAR + 1, String.format(Locale.ROOT, "it opened %.1f blocks off", off));
                    p.getServer().overworld().setDayTime(5000);
                    rate(p, 8);
                });
                begin(2, List.of(
                        take(12, "11-day-close.png", 1.2, 1.7, 4),
                        take(18, "12-day-angle.png", -6, 2.4, 6),
                        take(24, "13-day-side.png", 9, 2.4, .5),
                        take(30, "14-day-behind.png", 3, 2, -7),
                        take(36, "15-day-far.png", 20, 9, 60)));
            }
            case 2 -> {
                server(p -> p.getServer().overworld().setDayTime(18000));
                begin(3, List.of(
                        take(30, "16-night-front.png", 0, 1.8, 8),
                        take(36, "17-night-close.png", -.6, 1.7, 3.2),
                        take(42, "18-night-angle.png", 6, 2.6, 6.5),
                        take(48, "19-night-far.png", -30, 8, 60)));
            }
            case 3 -> {
                server(p -> { p.getServer().overworld().setDayTime(5000); rate(p, 3); WitherArena.reset(p.getServer(), false); });
                begin(4, List.of(
                        take(5, "20-its-glass-flies-home.png", 3, 2.2, 8),
                        take(SignalGeometry.HOME + 3, "21-whole-for-a-moment.png", 3, 2.2, 8),
                        take(SignalGeometry.GONE - 1, "22-the-second-ends.png", 3, 2.2, 8),
                        take(SignalGeometry.GONE + 22, "23-only-air.png", 3, 2.2, 8)));
            }
            case 4 -> {
                server(p -> {
                    rate(p, 20);
                    check(!WitherArena.busy(p.getServer()), "it is gone with the fight");
                    // Walked into, it takes them to her.
                    ClaireStory.reset(p.getServer());
                    ClaireStory.cageNow(p.getServer());
                    WitherArena.openForSignal(p.getServer().overworld(), ground, 0);
                    p.teleportTo(p.getServer().overworld(), ground.x, ground.y, ground.z + 6, 180, 0);
                });
                begin(5, List.of());
            }
            case 5 -> {
                if (clock < 20) return;
                server(p -> p.teleportTo(p.getServer().overworld(), ground.x, ground.y, ground.z + .3, 180, 0));
                begin(6, List.of());
            }
            case 6 -> {
                if (clock < 20) return;
                server(p -> {
                    check(WitherArena.inside(p), "walking into it leads to the Ossuary");
                    WitherArena.reset(p.getServer(), false);
                    PreviewQuiet.report("SIGNAL_PREVIEW done");
                });
                begin(7, List.of());
            }
            case 7 -> { if (clock >= 30) { scene = 0; PreviewQuiet.quit(); } }
            default -> { }
        }
    }

    // ---------------------------------------------------------------- where it would open

    private static void fill(ServerLevel l, int x0, int y0, int z0, int x1, int y1, int z1, BlockState s) {
        for (BlockPos at : BlockPos.betweenClosed(x0, y0, z0, x1, y1, z1)) l.setBlock(at, s, 2);
    }
    private static double off(Vec3 a, Vec3 b) { return a.subtract(b).horizontalDistance(); }

    /** Every kind of place a holder may be in, forty tries each. */
    private static void places(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        RandomSource random = RandomSource.create(5);
        int x = 150, y = -60, z = 150;
        BlockState stone = Blocks.STONE_BRICKS.defaultBlockState(), air = Blocks.AIR.defaultBlockState(), water = Blocks.WATER.defaultBlockState();
        long took = System.nanoTime();
        List<Vec3> open = new ArrayList<>();
        for (int i = 0; i < 40; i++) open.add(SignalCrack.find(l, p, random));
        took = (System.nanoTime() - took) / 40;
        check(open.stream().allMatch(v -> v != null && off(v, p.position()) >= SignalGeometry.NEAR && off(v, p.position()) <= SignalGeometry.FAR), "in the open: between NEAR and FAR");
        int ways = (int) open.stream().map(v -> (int) Math.floor((Math.atan2(v.z - p.getZ(), v.x - p.getX()) + Math.PI) / (Math.PI / 4)) % 8).distinct().count();
        check(ways >= 6, "in a random direction (" + ways + " of 8 seen)");
        PreviewQuiet.report(String.format(Locale.ROOT, "SIGNAL_PREVIEW finding a place takes %.1f ms", took / 1e6));

        // A house with a door: outside, under the sky.
        fill(l, x - 4, y, z - 4, x + 4, y + 4, z + 4, stone);
        fill(l, x - 3, y, z - 3, x + 3, y + 3, z + 3, air);
        BlockState door = Blocks.OAK_DOOR.defaultBlockState();
        l.setBlock(new BlockPos(x, y, z + 4), door, 2);
        l.setBlock(new BlockPos(x, y + 1, z + 4), door.setValue(net.minecraft.world.level.block.DoorBlock.HALF, net.minecraft.world.level.block.state.properties.DoubleBlockHalf.UPPER), 2);
        boolean outside = true;
        for (int i = 0; i < 20; i++) { Vec3 v = SignalCrack.find(l, p, random); outside &= v != null && off(v, p.position()) >= SignalGeometry.NEAR && v.y == y; }
        check(outside, "from inside a house: out through its door");

        // The door bricked up: nowhere to walk to but the room.
        fill(l, x, y, z + 4, x, y + 1, z + 4, stone);
        check(SignalCrack.find(l, p, random) == null, "in a sealed room: no place, so it opens in front of them");
        Vec3 front = SignalCrack.inFront(l, p);
        check(Math.abs(front.x - x - .5) < 3.5 && Math.abs(front.z - z - .5) < 3.5, "...in the room with them");
        fill(l, x - 4, y, z - 4, x + 4, y + 4, z + 4, air);

        // Forty blocks up: on the land under them.
        p.setPos(x + .5, y + 40, z + .5);
        Vec3 under = SignalCrack.find(l, p, random);
        check(under != null && under.y == y, "in the air: on the land under them");
        p.setPos(HOME);

        // An islet in a lake wider than FAR: over the water only because there is no land.
        int r = 34;
        fill(l, x - r, y - 1, z - r, x + r, y - 1, z + r, water);
        fill(l, x - 2, y - 1, z - 2, x + 2, y - 1, z + 2, Blocks.GRASS_BLOCK.defaultBlockState());
        Vec3 sea = SignalCrack.find(l, p, random);
        check(sea != null && off(sea, p.position()) >= SignalGeometry.NEAR, "on an islet: over the water");
        // A causeway to a shore: on the shore.
        fill(l, x + 3, y - 1, z, x + 14, y - 1, z, Blocks.GRASS_BLOCK.defaultBlockState());
        fill(l, x + 15, y - 1, z - 6, x + 26, y - 1, z + 6, Blocks.GRASS_BLOCK.defaultBlockState());
        boolean dry = true;
        for (int i = 0; i < 20; i++) { Vec3 v = SignalCrack.find(l, p, random); dry &= v != null && v.x > x + 14; }
        check(dry, "with any land in reach: on the land");
        fill(l, x - r, y - 1, z - r, x + r, y - 1, z + r, Blocks.GRASS_BLOCK.defaultBlockState());

        // Never beside a friend.
        ServerPlayer friend = WorldwalkingPreviewLink.other(l, HOME.add(20, 0, 0), 0, "Ando", com.jayptucker.heroesevolved.ability.registry.ModAbilities.FLIGHT_ID);
        boolean clear = true;
        for (int i = 0; i < 40; i++) { Vec3 v = SignalCrack.find(l, p, random); clear &= v != null && v.distanceTo(friend.position()) >= SignalGeometry.CLEAR - 1; }
        check(clear, "never within CLEAR of a friend");
        WorldwalkingPreviewLink.alone();
    }

    /** Only the shot from the player's own eyes keeps the HUD: Claire's box would stand over the rest. */
    @SubscribeEvent
    public static void hud(net.neoforged.neoforge.client.event.RenderGuiEvent.Pre event) {
        if (Boolean.getBoolean("heroes.preview.signalbreach") && Minecraft.getInstance().options.hideGui) event.setCanceled(true);
    }

    @SubscribeEvent
    public static void frame(RenderFrameEvent.Post event) {
        if (capture == null) return;
        var mc = Minecraft.getInstance();
        try (var shot = Screenshot.takeScreenshot(mc.getMainRenderTarget())) {
            var file = mc.gameDirectory.toPath().resolve("screenshots").resolve(capture);
            Files.createDirectories(file.getParent());
            shot.writeToFile(file);
            System.out.println("SIGNAL_CAPTURE " + capture + " at " + clock() + " camera " + mc.gameRenderer.getMainCamera().getPosition());
        } catch (Exception e) { PreviewQuiet.report("SIGNAL_PREVIEW FAIL " + e); }
        capture = null;
    }
}
