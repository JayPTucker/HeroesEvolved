package com.jayptucker.heroesevolved.uitest;

import com.jayptucker.heroesevolved.client.FlareClient;
import com.jayptucker.heroesevolved.compat.iris.IrisLink;
import com.jayptucker.heroesevolved.data.EclipseCalendar;
import com.jayptucker.heroesevolved.data.EclipseSky;
import com.jayptucker.heroesevolved.data.EclipseTimeline;
import com.jayptucker.heroesevolved.network.ClientEclipseState;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.StructureTags;
import net.minecraft.util.Mth;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Vector3f;

/**
 * A whole Eclipse filmed over a village, as frames for a video ({@link FilmRoll}; {@code tools/eclipse-film.init.gradle}):
 * the long partial phases sped up, the seconds round totality as they are. The day's clock goes with it, so the sun climbs as
 * it is taken, as it does in play. {@code -Pnew=true}: the new world's struck sun, over whatever land is there. {@code -Pring=true}: the
 * rare one that never goes dark, a ring of fire.
 */
@EventBusSubscriber(modid = "heroesevolved", value = Dist.CLIENT)
public final class EclipseFilm {
    private static final int APPROACH = 3600, TOTALITY = 4200, DEPARTURE = 3600, SECOND = APPROACH, THIRD = APPROACH + TOTALITY;
    /** Where on the screen the sun is kept: in the middle, up over the land, or not at all (the camera looks level, turning {@code from} to {@code to} degrees from the sun). */
    private enum Look { SUN, OVER_LAND, HORIZON }

    /** One shot: its length in seconds, the Eclipse's ticks it goes from and to, and the field of view it goes from and to (over land, whatever it takes). */
    private record Shot(String name, double seconds, double from, double to, Look look, float wide, float narrow, float turnFrom, float turnTo) {
        /** As it is in play: a second for a second. */
        static Shot real(String name, double seconds, double from, Look look, float wide, float narrow) { return new Shot(name, seconds, from, from + seconds * 20, look, wide, narrow, 0, 0); }
        static Shot turn(String name, double seconds, double from, float a, float b) { return new Shot(name, seconds, from, from + seconds * 20, Look.HORIZON, 75, 75, a, b); }
        static Shot fast(String name, double seconds, double from, double to, Look look, float wide, float narrow) { return new Shot(name, seconds, from, to, look, wide, narrow, 0, 0); }
    }

    private static final Shot[] SHOTS = {
            Shot.fast("the-bite", 7, -200, SECOND - 500, Look.OVER_LAND, 0, 0),
            Shot.fast("the-crescent", 4, APPROACH * .55, SECOND - 70, Look.SUN, 24, 17),
            Shot.real("the-last-light", 7, SECOND - 70, Look.SUN, 17, 17),
            Shot.real("the-shadow-comes", 6, SECOND - 50, Look.OVER_LAND, 0, 0),
            Shot.turn("sunset-all-round", 6, SECOND + 1200, 55, -95),
            Shot.real("totality", 4, SECOND + TOTALITY / 2.0, Look.SUN, 26, 20),
            Shot.real("the-light-returns", 6, THIRD - 60, Look.SUN, 20, 20),
            Shot.real("day-again", 4, THIRD - 25, Look.OVER_LAND, 0, 0),
            Shot.fast("the-moon-goes", 4, THIRD + 100, THIRD + DEPARTURE + 60, Look.OVER_LAND, 0, 0)};

    private static final Shot[] RING_SHOTS = {
            Shot.fast("the-small-moon", 6, -150, SECOND - 400, Look.OVER_LAND, 0, 0),
            Shot.fast("the-horns", 4, APPROACH * .62, SECOND - 60, Look.SUN, 24, 17),
            Shot.real("the-ring-closes", 8, SECOND - 60, Look.SUN, 17, 15),
            Shot.real("over-the-land", 6, SECOND - 10, Look.OVER_LAND, 0, 0),
            Shot.turn("the-strange-light", 6, SECOND + 1200, 55, -95),
            Shot.real("the-ring", 6, SECOND + TOTALITY / 2.0, Look.SUN, 22, 14),
            Shot.real("the-ring-breaks", 6, THIRD - 50, Look.SUN, 17, 17),
            Shot.fast("the-small-moon-goes", 4, THIRD + 100, THIRD + DEPARTURE + 60, Look.OVER_LAND, 0, 0)};

    private static final boolean NEW = Boolean.getBoolean("heroes.preview.new"), RING = Boolean.getBoolean("heroes.preview.ring");
    private static final int SEED = Integer.getInteger("heroes.preview.seed", 5);
    private static int ticks, world, clocked = -1;
    private static boolean started, placed;
    private static double rolled = -1;
    /** The film's own field of view, or 0 before it rolls. */
    private static float fov;
    private static final java.util.List<Shot> CUT = new java.util.ArrayList<>();

    private static boolean built(Minecraft mc) {
        int far = mc.options.renderDistance().get() - 1;
        var at = mc.player.chunkPosition();
        for (int x = -far; x <= far; x++) for (int z = -far; z <= far; z++)
            if (x * x + z * z <= far * far && !mc.level.getChunkSource().hasChunk(at.x + x, at.z + z)) return false;
        return true;
    }

    private static boolean on() { return Boolean.getBoolean("heroes.preview.eclipse_film"); }

    @SubscribeEvent public static void tick(ClientTickEvent.Post e) {
        if (!on()) return;
        Minecraft mc = Minecraft.getInstance();
        if (!started && ++ticks > 40 && mc.screen != null && mc.getOverlay() == null) {
            started = true;
            mc.options.pauseOnLostFocus = false;
            mc.getTutorial().setStep(net.minecraft.client.tutorial.TutorialSteps.NONE);
            var rules = new GameRules();
            rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
            rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
            rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
            mc.createWorldOpenFlows().createFreshLevel("EclipseFilm-" + System.currentTimeMillis(),
                    new LevelSettings("Eclipse film", GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules, WorldDataConfiguration.DEFAULT),
                    new WorldOptions(SEED, true, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getOrThrow(WorldPresets.NORMAL).createWorldDimensions(), mc.screen);
            String only = System.getProperty("heroes.preview.only", "");
            for (Shot shot : RING ? RING_SHOTS : SHOTS) if (only.isEmpty() || java.util.Arrays.stream(only.split(",")).anyMatch(shot.name::contains)) CUT.add(shot);
        }
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null) return;
        if (mc.screen instanceof net.minecraft.client.gui.screens.PauseScreen) mc.setScreen(null);
        var server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        world++;
        if (world == 60) {
            // (A shader pack's run is slowed down for photographs; a film has its own clock instead.)
            server.execute(() -> server.tickRateManager().setTickRate(20));
            mc.options.renderDistance().set(Integer.getInteger("heroes.preview.distance", 10));
            // (Vanilla's clouds go over the sun a block at a time; a pack draws its own.)
            mc.options.cloudStatus().set(net.minecraft.client.CloudStatus.OFF);
            mc.options.bobView().set(false);
        }
        if (world == 100) server.execute(() -> PreviewQuiet.guard("eclipse film", () -> {
            var p = server.getPlayerList().getPlayer(id);
            com.jayptucker.heroesevolved.story.bunker.CryoChamberService.release(p);
            p.setGameMode(GameType.SPECTATOR);
            p.serverLevel().setWeatherParameters(1_000_000, 0, false, false);
            server.overworld().setDayTime(EclipseCalendar.TICKS_PER_DAY + 300);
            if (NEW) {
                com.jayptucker.heroesevolved.cutscene.CutsceneSettings.set(com.jayptucker.heroesevolved.cutscene.Cutscene.SPACE, false);
                com.jayptucker.heroesevolved.newworld.NewWorldAdmin.visitNow(p);
                com.jayptucker.heroesevolved.flare.FlareWatch.strike(server);
                com.jayptucker.heroesevolved.flare.SunStrike.done(server);
                return;
            }
            var level = server.overworld();
            BlockPos village = level.findNearestMapStructure(StructureTags.VILLAGE, p.blockPosition(), 100, false);
            BlockPos at = village == null ? p.blockPosition() : village;
            // Back from it, so its roofs stand under the sun as the last of it goes.
            Vector3f sun = sun(EclipseCalendar.firstContactTimeOfDay(APPROACH, TOTALITY) + SECOND);
            float away = Integer.getInteger("heroes.preview.back", 50) / Mth.sqrt(sun.x * sun.x + sun.z * sun.z);
            BlockPos from = at.offset(Math.round(-sun.x * away), 0, Math.round(-sun.z * away));
            level.getChunk(at);
            level.getChunk(from);
            int ground = Math.max(level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ()), level.getHeight(Heightmap.Types.MOTION_BLOCKING, from.getX(), from.getZ()));
            p.connection.teleport(from.getX() + .5, ground + Integer.getInteger("heroes.preview.up", 14), from.getZ() + .5, -90, 0);
            PreviewQuiet.report("ECLIPSE_FILM village at " + at);
        }));
        if (NEW && world == 220) server.execute(() -> {
            var p = server.getPlayerList().getPlayer(id);
            p.setGameMode(GameType.SPECTATOR);
            p.connection.teleport(p.getX(), p.getY() + Integer.getInteger("heroes.preview.up", 20), p.getZ(), 0, 0);
        });
        if (world > 120) {
            mc.setScreen(null);
            mc.options.hideGui = true;
            mc.gui.getChat().clearMessages(true);
            mc.getToasts().clear();
            // (The pod's red alarm, still on the screen.)
            com.jayptucker.heroesevolved.network.ClientScreenTintState.clear();
        }
        // The land all round is there first (or half the horizon is empty air).
        if (world > 300 && clocked < 0 && (built(mc) || world > 4000)) {
            clocked = world;
            server.execute(() -> { FilmRoll.level(server); mc.execute(FilmRoll::clock); });
        }
        // First the fog of the pod they came out of goes, and a pack's own exposure and shadows settle.
        if (clocked > 0 && world == clocked + 120) { FilmRoll.roll("ECLIPSE_FILM"); rolled = FilmRoll.seconds(); }
    }

    /** Before anything of the frame is worked out: where the moon is, what hour it is, and which way the camera looks. */
    @SubscribeEvent public static void frame(RenderFrameEvent.Pre e) {
        if (!on() || world < 300 || CUT.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        double t = rolled < 0 ? 0 : FilmRoll.seconds() - rolled;
        int i = 0;
        while (i < CUT.size() && t >= CUT.get(i).seconds) t -= CUT.get(i++).seconds;
        if (i == CUT.size()) {
            if (!placed) {
                placed = true;
                PreviewQuiet.check("ECLIPSE_FILM", (FlareClient.shown(0) >= 0) == NEW, NEW ? "under the struck sun" : "under the plain sun");
                FilmRoll.cut();
                PreviewQuiet.quit();
            }
            return;
        }
        Shot shot = CUT.get(i);
        if (rolled >= 0) FilmRoll.mark(shot.name);
        double through = t / shot.seconds, since = Mth.lerp(through, shot.from, shot.to);
        float partial = e.getPartialTick().getGameTimeDeltaPartialTick(true);
        double now = mc.level.getGameTime() + (double) partial;
        long start = Math.round(now - since);
        EclipseSky sky = NEW ? EclipseSky.NEW : EclipseSky.OLD;
        // (Left alone while it is right to a tick, or a shot at its own speed would tremble.)
        if (Math.abs(now - ClientEclipseState.timeline().startGameTime() - since) > 1.01)
            ClientEclipseState.set(sky, new EclipseTimeline(start, APPROACH, TOTALITY, DEPARTURE, RING), EclipseCalendar.intervalDays(), 1);
        long day = EclipseCalendar.TICKS_PER_DAY + EclipseCalendar.firstContactTimeOfDay(APPROACH, TOTALITY) + Math.round(since);
        mc.level.setDayTime(day);
        float ease = (float) (through * through * (3 - 2 * through));
        fov = Mth.lerp(ease, shot.wide, shot.narrow);
        Vector3f sun = sun(day);
        float yaw = (float) Math.toDegrees(Math.atan2(-sun.x, sun.z)), pitch = (float) -Math.toDegrees(Math.asin(sun.y));
        // The sun near the top of the picture and land at the foot of it, however wide that is.
        if (shot.look == Look.OVER_LAND) {
            float high = Math.max(-pitch, 28) + 9, low = 25;
            fov = high + low;
            pitch = (low - high) / 2;
        }
        if (shot.look == Look.HORIZON) { yaw += Mth.lerp(ease, shot.turnFrom, shot.turnTo); pitch = -14; }
        // Twice round before it rolls, so the land behind the camera is built by the time a shot turns to it.
        if (clocked < 0 || world < clocked + 80) { yaw = world * 9; pitch = 15; fov = 90; }
        aim(mc, yaw, pitch);
    }

    /** Which way the sun stands at a time of day, a pack's tilt and all. */
    private static Vector3f sun(long dayTime) {
        return new Vector3f(0, 1, 0).rotateX(Minecraft.getInstance().level.dimensionType().timeOfDay(dayTime) * Mth.TWO_PI)
                .rotateZ(IrisLink.sunPathRotation() * Mth.DEG_TO_RAD).rotateY(-Mth.HALF_PI);
    }

    private static void aim(Minecraft mc, float yaw, float pitch) {
        mc.player.setYRot(yaw); mc.player.setXRot(pitch); mc.player.setYHeadRot(yaw);
        mc.player.yRotO = yaw; mc.player.xRotO = pitch; mc.player.yHeadRotO = yaw;
    }

    @SubscribeEvent public static void fov(ViewportEvent.ComputeFov e) { if (on() && fov > 0) e.setFOV(fov); }

    @SubscribeEvent public static void taken(RenderFrameEvent.Post e) {
        if (!on()) return;
        FilmRoll.frame();
    }
}
