package com.jayptucker.heroesevolved.client.newworld;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.network.LandfallPayload;
import com.jayptucker.heroesevolved.newworld.LoadingGeometry;
import com.jayptucker.heroesevolved.newworld.NewWorldGeometry;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import org.jetbrains.annotations.Nullable;

/**
 * Landfall on this client (network/LandfallPayload; newworld/Landfall): you open your eyes falling through a sunny sky,
 * the wind rising in your ears (blurred, for as long as the land takes to load: {@link LoadingFall}), roll over and see the
 * land ({@link #eyes}); then you fall out of that sky wrapped in the
 * hole's light ({@code client/effects/setpiece/LandfallArt}), filmed from over your shoulder with the land rushing up,
 * then from the ground as you come down on it; the strike's flash; the crater from where the camera stands, you sprawled
 * in it; the volume's title, from above ({@link VolumeTitle}); the news reaching the Endborn, a long way off ({@link ThroneFilm}); then black, and you come round in your own eyes, lying there ({@code client/DazeView}: out cold, two tries at
 * opening your eyes, slow blurred blinks at the sky, then up). You are held still until then. Its clock is this client's
 * own ticks.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class LandfallClient {
    private enum Stage { NONE, FALLING, STRUCK }

    private static Stage stage = Stage.NONE;
    private static Vec3 aim = Vec3.ZERO, struckAt = Vec3.ZERO;
    /** Ticks since the fall began, and since the strike (-1 before it). */
    private static int ticks, since = -1;
    /** Ticks since you began to come to in your own eyes, or -1 once the camera has left them (then {@link #ticks} counts). */
    private static int eyes = -1;
    /** Where that count began: 0, or {@link LoadingGeometry#EYES_FROM} after the loading fall; and how long that had lasted. */
    private static int from, hung;
    /** Whether this fall began in your own eyes, and how white the screen was then (the rift's light: HeldClient). */
    private static boolean woke;
    private static float light;
    private static @Nullable CameraType before;
    /** Whether the volume's title comes between the strike's film and the daze; and whether it is all there is (a showing of it). */
    private static boolean titled, alone;
    /** How long the scene after it is given (0 without one): less than its whole length once it has been skipped. And whether it has begun. */
    private static int throne;
    private static boolean throned;
    /** Whether the daze has taken over from the film's black (it is never black again after). */
    private static boolean cameRound;
    /** The ground camera, chosen once as the camera cuts to it. */
    private static @Nullable Vec3 ground;

    /** Everyone this client sees falling into the new world (their bodies: render/FreefallPoseRenderer), by entity id. */
    private static final java.util.Map<Integer, Faller> FALLERS = new java.util.HashMap<>();

    /** One body falling: from {@code from} (by the films' clock as it began), toward the ground at {@code aim}. */
    public record Faller(long from, Vec3 aim) {
        /** Ticks it has been falling. */
        public float age(float partial) {
            var level = Minecraft.getInstance().level;
            return level == null ? 0 : Math.max(0, com.jayptucker.heroesevolved.client.FilmClock.since(from, partial));
        }
    }

    private LandfallClient() {}

    /** Whether {@code id} is falling out of the sky now, and since when. */
    public static @Nullable Faller faller(int id) {
        Minecraft mc = Minecraft.getInstance();
        // Not your own body while you look out of it: its arms are drawn for your eyes (client/hole/FloatingArms).
        return eyes >= 0 && mc.player != null && mc.player.getId() == id ? null : FALLERS.get(id);
    }

    /** How long you have been falling in your own eyes, or -1 when you aren't. */
    public static float eyes(float partial) {
        return stage != Stage.FALLING || eyes < 0 ? -1 : eyes + (Minecraft.getInstance().isPaused() ? 0 : partial);
    }

    /** Whether they lie looking up at the sky, in their own eyes, the land behind their back ({@link LoadingFall#down}). */
    static boolean skyward() { return stage == Stage.FALLING && eyes >= 0 && (LoadingFall.on() || eyes < NewWorldGeometry.EYES_TURN); }

    /** The clock their swaying, their shaking arms and the air going by run on: one from the moment the loading fall began. */
    public static float sway(float partial) { return LoadingFall.on() ? LoadingFall.age(partial) : hung + Math.max(0, eyes(partial)) - from; }

    /** How far their arms have come up in front of them, 0 to 1. */
    private static float raised(float partial) {
        if (LoadingFall.on()) return LoadingFall.raised(LoadingFall.age(partial));
        return from > 0 ? 1 : smooth(NewWorldGeometry.EYES_OPEN + 18, NewWorldGeometry.EYES_OPEN + 42, eyes(partial));
    }

    /** Their arms in their own eyes: the clock they shake by and how far up they are; or null when it isn't their own eyes. */
    public static float @Nullable [] arms(float partial) { return eyes(partial) < 0 ? null : new float[]{sway(partial), raised(partial)}; }

    /** The server's word about player {@code who}. */
    public static void heard(int who, int what, Vec3 at, int then) {
        Minecraft mc = Minecraft.getInstance();
        boolean falls = what == LandfallPayload.FALLING || what == LandfallPayload.LOADING || what == LandfallPayload.WAITING;
        if (falls && mc.level != null) FALLERS.put(who, new Faller(com.jayptucker.heroesevolved.client.FilmClock.tick(), at));
        else FALLERS.remove(who);
        if (mc.player == null || who != mc.player.getId()) return;
        if (what == LandfallPayload.LOADING && stage == Stage.FALLING && LoadingFall.waiting()) {
            // There is somewhere to fall to, in another world: they hang in its sky now, and have seen nothing of that.
            aim = at;
            LoadingFall.somewhere();
            mc.getSoundManager().play(new Wind());
            HeroesEvolved.LOGGER.info("Falling into the new world toward {}", at);
            return;
        }
        if (falls) {
            ThroneFilm.end();
            throne = 0;
            stage = Stage.FALLING;
            aim = at;
            ticks = 0;
            since = -1;
            ground = null;
            cameRound = titled = alone = false;
            light = com.jayptucker.heroesevolved.client.hole.HeldClient.light();
            // In your own eyes first, if there is sky enough under you for it.
            eyes = mc.player.getY() - at.y >= NewWorldGeometry.EYES_LEAST ? 0 : -1;
            woke = eyes >= 0;
            from = hung = 0;
            LoadingFall.stop();
            if (woke && what != LandfallPayload.FALLING) LoadingFall.begin(light, com.jayptucker.heroesevolved.client.hole.HeldClient.word());
            if (woke && what == LandfallPayload.WAITING) LoadingFall.nowhere();
            if (before == null) before = mc.options.getCameraType();
            mc.getSoundManager().play(new Wind());
            HeroesEvolved.LOGGER.info(what == LandfallPayload.WAITING ? "In the sky, until there is somewhere to fall to" : "Falling into the new world toward {}", at);
        } else if (what == LandfallPayload.STRUCK || what == LandfallPayload.TITLED) {
            stage = Stage.STRUCK;
            struckAt = at;
            since = 0;
            titled = what == LandfallPayload.TITLED;
            alone = false;
            throne(then);
            if (ground == null) ground = groundCamera(mc, at);
        } else if (what == LandfallPayload.TITLE || what == LandfallPayload.THRONE) {
            stage = Stage.STRUCK;
            struckAt = at;
            since = NewWorldGeometry.AFTER;
            ticks = 0;
            eyes = -1;
            titled = what == LandfallPayload.TITLE;
            alone = true;
            woke = cameRound = false;
            throne(then);
            if (before == null) before = mc.options.getCameraType();
            if (ground == null) ground = groundCamera(mc, at);
        } else {
            stop();
            if (then == LandfallPayload.WAS_SHOWN) com.jayptucker.heroesevolved.client.sound.EndingMusic.shown();
        }
    }

    /** The scene after the title is to come, {@code ticks} long, or none: its room is read ahead, so nothing waits for that when it is put up. */
    private static void throne(int ticks) {
        ThroneFilm.end();
        throne = ticks;
        throned = false;
        if (ticks > 0) net.minecraft.Util.backgroundExecutor().execute(ThroneSet::drawing);
    }

    /** You have skipped it: you come round now ({@link ThroneFilm}). */
    static void throneSkipped() {
        if (stage != Stage.STRUCK || !throned) return;
        throne = Math.min(throne, Math.max(0, since - titleOver()) + com.jayptucker.heroesevolved.newworld.ThroneGeometry.SKIPPED);
        ThroneFilm.end();
        net.neoforged.neoforge.network.PacketDistributor.sendToServer(com.jayptucker.heroesevolved.network.FilmSkippedPayload.INSTANCE);
    }

    /** Whether you are coming down now (falling, or held on the crater after). */
    public static boolean on() { return stage != Stage.NONE; }

    /** Whether you are in the sky still (the sheath is drawn round you). */
    public static boolean falling() { return stage == Stage.FALLING; }

    /** Ticks since the fall began. */
    public static float ticks(float partial) { return ticks + partial; }

    /** Whether the film's own shots are up (before you come round in your own eyes). */
    public static boolean filming() { return stage == Stage.FALLING || stage == Stage.STRUCK && (since < out() || alone); }

    /** Ticks from the strike to the title's last black, and to coming round in your own eyes. */
    private static int titleOver() { return NewWorldGeometry.AFTER + (titled ? com.jayptucker.heroesevolved.newworld.VolumeGeometry.TITLE : 0); }
    private static int out() { return titleOver() + throne; }

    // What the ending's music asks (client/sound/EndingMusic).

    /** Whether they hang in the sky while the land under them loads. */
    public static boolean hung() { return stage == Stage.FALLING && LoadingFall.on(); }

    /** How many ticks it is until they strike (a little below 0 while the server's word is on its way), or NaN when they aren't falling. */
    public static float toGround() {
        Minecraft mc = Minecraft.getInstance();
        if (stage != Stage.FALLING || mc.player == null) return Float.NaN;
        float left = com.jayptucker.heroesevolved.endgame.EndingScore.toGround(mc.player.getY() - aim.y, eyes,
                eyes < 0 ? -mc.player.getDeltaMovement().y : from > 0 ? LoadingGeometry.FALL : NewWorldGeometry.EYES_FALL);
        // (On their feet and left alone there: they had fallen here before.)
        return left < -20 || mc.player.onGround() && left > 20 ? Float.NaN : left;
    }

    /** Seconds into it since they struck, or NaN with no film of it on the screen. */
    public static double music() {
        return stage != Stage.STRUCK || !filming() || since >= titleOver() && throne <= 0 ? Double.NaN : com.jayptucker.heroesevolved.endgame.EndingScore.landed(since, titleOver());
    }

    /** Ticks into the volume's title, or -1 when it isn't up. */
    static float title(float partial) {
        if (stage != Stage.STRUCK || !titled || since < NewWorldGeometry.AFTER || !filming() || throne > 0 && since >= titleOver()) return -1;
        return Math.min(since - NewWorldGeometry.AFTER + (Minecraft.getInstance().isPaused() ? 0 : partial), com.jayptucker.heroesevolved.newworld.VolumeGeometry.TITLE);
    }

    private static void stop() {
        Minecraft mc = Minecraft.getInstance();
        // Ended while still down (the console's cancel or undo): up at once, as the server has stood them up.
        if (cameRound && com.jayptucker.heroesevolved.client.DazeView.active()) com.jayptucker.heroesevolved.client.DazeView.clear();
        // (Or before the daze had them: this client laid the body down itself, and nothing else would ever get it up.)
        else if (stage == Stage.STRUCK && mc.player != null && mc.player.getForcedPose() == net.minecraft.world.entity.Pose.SLEEPING && !com.jayptucker.heroesevolved.client.DazeView.active()) mc.player.setForcedPose(null);
        cameRound = titled = alone = throned = false;
        throne = 0;
        ThroneFilm.end();
        VolumeTitle.end();
        LoadingFall.stop();
        stage = Stage.NONE;
        since = eyes = -1;
        woke = false;
        ground = null;
        if (before != null) {
            mc.options.setCameraType(before);
            before = null;
        }
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (stage == Stage.NONE) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) { stop(); return; }
        if (mc.isPaused()) return;
        // Hung in the sky first, seeing nothing clearly, until the land under them is drawn (LoadingFall).
        if (stage == Stage.FALLING && LoadingFall.on()) {
            ticks = eyes = 0;
            mc.getToasts().clear();
            mc.player.setDeltaMovement(Vec3.ZERO);
            if (mc.options.getCameraType() != CameraType.FIRST_PERSON) mc.options.setCameraType(CameraType.FIRST_PERSON);
            FALLERS.computeIfPresent(mc.player.getId(), (id, f) -> new Faller(com.jayptucker.heroesevolved.client.FilmClock.tick(), f.aim()));
            if (LoadingFall.tick(mc, aim)) {
                // Your eyes are shut on it: they open on the same sky, and everything goes on from there.
                hung = Math.round(LoadingFall.age(0));
                LoadingFall.stop();
                eyes = from = LoadingGeometry.EYES_FROM;
                light = 0;
            }
            return;
        }
        // Not falling yet while the new world loads round them (the client moves its own player): the clock waits too, so
        // the tumble out of the hole is seen.
        if (stage == Stage.FALLING && mc.screen instanceof net.minecraft.client.gui.screens.ReceivingLevelScreen) {
            ticks = 0;
            if (eyes > 0) eyes = 0;
            FALLERS.computeIfPresent(mc.player.getId(), (id, f) -> new Faller(com.jayptucker.heroesevolved.client.FilmClock.tick(), f.aim()));
            return;
        }
        if (!FALLERS.isEmpty()) FALLERS.keySet().removeIf(id -> mc.level.getEntity(id) == null && id != mc.player.getId());
        if (eyes >= 0 && stage == Stage.FALLING) {
            mc.getToasts().clear();
            if (mc.options.getCameraType() != CameraType.FIRST_PERSON) mc.options.setCameraType(CameraType.FIRST_PERSON);
            // This client moves its own body: slower while they come to, then thrown down as before.
            boolean over = ++eyes >= NewWorldGeometry.EYES || mc.player.getY() - aim.y < NewWorldGeometry.EYES_LEAST - NewWorldGeometry.EYES_DROP;
            mc.player.setDeltaMovement(0, -(over ? NewWorldGeometry.THROWN : from > 0 ? LoadingGeometry.FALL : NewWorldGeometry.EYES_FALL), 0);
            if (over) {
                eyes = -1;
                ticks = 0;
                FALLERS.computeIfPresent(mc.player.getId(), (id, f) -> new Faller(com.jayptucker.heroesevolved.client.FilmClock.tick(), f.aim()));
            }
            return;
        }
        ticks++;
        if (since >= 0) since++;
        mc.getToasts().clear();
        // Down from the strike: this client works out its own player's pose, so it lays the body flat itself (the
        // server holds it flat for everyone else) until the daze takes it over.
        if (stage == Stage.STRUCK && filming()) mc.player.setForcedPose(net.minecraft.world.entity.Pose.SLEEPING);
        if (title(0) == 0 || alone && titled && !VolumeTitle.on()) VolumeTitle.begin(struckAt);
        if (title(0) >= 0) VolumeTitle.tick();
        // The title's last black, and somewhere else altogether behind it.
        if (stage == Stage.STRUCK && throne > 0 && !throned && since >= titleOver()) {
            throned = true;
            VolumeTitle.end();
            ThroneFilm.begin(mc.level, struckAt);
        }
        if (filming()) {
            if (mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        } else if (before != null) {
            VolumeTitle.end();
            ThroneFilm.end();
            mc.options.setCameraType(before);
            before = null;
            // You get up looking out at the land, not at your feet (you fell looking down): the daze rises to it.
            mc.player.setXRot(8);
            mc.player.xRotO = 8;
            if (stage == Stage.STRUCK) {
                com.jayptucker.heroesevolved.client.DazeView.comeRound(NewWorldGeometry.DOWN, NewWorldGeometry.OUT_COLD);
                cameRound = true;
                com.jayptucker.heroesevolved.client.sound.EndingMusic.wake();
            }
        }
        // Low enough: the camera goes down to the ground to watch you come in.
        if (stage == Stage.FALLING && ground == null && mc.player.getY() - aim.y <= NewWorldGeometry.STRIKE_SHOT) ground = groundCamera(mc, aim);
    }

    /**
     * A spot on the ground {@link NewWorldGeometry#GROUND_SHOT_OUT} from where you come down, on the side the fall's
     * bearing gives, standing {@link NewWorldGeometry#GROUND_SHOT_UP} over whatever is there: or the next side round with
     * a clear view of the spot and the air over it, if a tree or a hill is in the way.
     */
    private static Vec3 groundCamera(Minecraft mc, Vec3 at) {
        Vec3 best = null;
        int most = -1;
        for (int i = 0; i < 12 && most < 4; i++) {
            Vec3 spot = groundCamera(mc, at, bearing(at) + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * Mth.PI / 6);
            int clear = 0;
            if (mc.level != null) for (double up : new double[]{.8, 3, 8, 16})
                if (mc.level.clip(new net.minecraft.world.level.ClipContext(spot, at.add(0, up, 0), net.minecraft.world.level.ClipContext.Block.COLLIDER,
                        net.minecraft.world.level.ClipContext.Fluid.NONE, mc.player)).getType() == net.minecraft.world.phys.HitResult.Type.MISS) clear++;
            if (clear > most) { most = clear; best = spot; }
        }
        return best;
    }

    private static Vec3 groundCamera(Minecraft mc, Vec3 at, float bearing) {
        double x = at.x + Math.cos(bearing) * NewWorldGeometry.GROUND_SHOT_OUT, z = at.z + Math.sin(bearing) * NewWorldGeometry.GROUND_SHOT_OUT;
        int y = mc.level == null ? (int) at.y : mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
        return new Vec3(x, Math.max(y, at.y) + NewWorldGeometry.GROUND_SHOT_UP, z);
    }

    /** One bearing per landing, from where it is: the side the cameras stand. */
    private static float bearing(Vec3 at) { return (float) ((Mth.floor(at.x) * 31 + Mth.floor(at.z) * 17 & 1023) / 1024.0 * Math.PI * 2); }

    /** The lens this frame, or null when you look through your own eyes. */
    public static @Nullable TempestCamera.Shot shot(float partial) {
        Minecraft mc = Minecraft.getInstance();
        // (The scene after the title has a lens of its own: client/effects/intro/MomentFilm.)
        if (!filming() || mc.player == null || ThroneFilm.playing()) return null;
        Vec3 me = mc.player.getPosition(partial);
        float e = eyes(partial);
        if (e >= 0) {
            float[] look = look(mc, e, partial);
            return new TempestCamera.Shot(mc.player.getEyePosition(partial), look[0], look[1]);
        }
        TempestCamera.Shot title = VolumeTitle.shot(partial);
        if (title != null) return title;
        if (ground != null) {
            // From the ground: up at you coming in, then on the crater and you lying in it.
            Vec3 look = stage == Stage.STRUCK ? struckAt.add(0, .6, 0) : me.add(0, 1, 0);
            return lens(ground, look);
        }
        // Over your shoulder, a little above and behind, looking down past you at the land coming up and the horizon
        // beyond it; turning slowly.
        float bearing = bearing(aim) + Mth.PI + (ticks + partial) * .004F;
        Vec3 back = new Vec3(Math.cos(bearing), 0, Math.sin(bearing));
        Vec3 at = me.add(0, 1.6 + 2.4, 0).add(back.scale(6));
        Vec3 look = me.add(0, -5.5, 0).subtract(back.scale(5));
        return lens(at, look);
    }

    /**
     * Which way your own eyes look, {yaw, pitch, roll}: up from where you lie in the air, the sun high in sight (straight
     * up into the dark if it isn't up); then over, past the horizon, down at the land.
     */
    private static float[] look(Minecraft mc, float e, float partial) {
        float angle = mc.level.getSunAngle(partial);
        double east = -Math.sin(angle), up = Math.cos(angle);
        // Never square at the sun: it sits up and to one side.
        float yaw = east >= 0 ? -90 : 90, pitch = up > .05 ? (float) -Math.toDegrees(Math.atan2(up, Math.abs(east))) + 14 : -60;
        yaw += 17;
        pitch = Mth.clamp(pitch, -78, -30);
        float turn = Mth.clamp((e - NewWorldGeometry.EYES_TURN) / 30, 0, 1);
        turn = turn * turn * (3 - 2 * turn);
        float t = sway(partial), shake = com.jayptucker.heroesevolved.client.VisualComfort.shakeScale() * Mth.clamp((t - 30) / 40, 0, 1);
        return new float[]{yaw + 3 * Mth.sin(t * .05F) + 46 * turn + shake * .5F * Mth.sin(t * 1.9F),
                Mth.lerp(turn, pitch + 3 * Mth.sin(t * .06F), 58) + shake * .5F * Mth.sin(t * 2.3F + 1),
                -9 + 4 * Mth.sin(t * .07F) + 9 * turn + 26 * Mth.sin(turn * Mth.PI) + shake * .4F * Mth.sin(t * 1.3F)};
    }

    @SubscribeEvent public static void roll(net.neoforged.neoforge.client.event.ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        float partial = (float) event.getPartialTick(), e = eyes(partial);
        if (e >= 0 && mc.level != null) event.setRoll(look(mc, e, partial)[2]);
    }

    /** How far off the edge of the land under you is, {@code round} blocks out from where you fall; {@code round} itself when not falling. */
    public static float seen(float round) {
        Minecraft mc = Minecraft.getInstance();
        if (stage != Stage.FALLING || mc.player == null) return round;
        double high = mc.gameRenderer.getMainCamera().getPosition().y - aim.y;
        return high <= 0 ? round : (float) Math.hypot(high, round);
    }

    /**
     * The land seen from high over it: vanilla's fog hides anything a render distance below you, however wide the sky
     * under you. Round the eye instead of a cylinder, it leaves the land under you clear from any height, and still closes
     * at the edge of what is loaded.
     */
    @SubscribeEvent public static void fog(net.neoforged.neoforge.client.event.ViewportEvent.RenderFog event) {
        Minecraft mc = Minecraft.getInstance();
        if (stage != Stage.FALLING || mc.player == null || event.getMode() != net.minecraft.client.renderer.FogRenderer.FogMode.FOG_TERRAIN
                || event.getType() != net.minecraft.world.level.material.FogType.NONE) return;
        double high = event.getCamera().getPosition().y - aim.y;
        float round = mc.options.getEffectiveRenderDistance() * 16F;
        if (high <= 0) return;
        event.setFogShape(com.mojang.blaze3d.shaders.FogShape.SPHERE);
        event.setNearPlaneDistance((float) Math.max(event.getNearPlaneDistance(), Math.hypot(high, round * .85)));
        event.setFarPlaneDistance((float) Math.max(event.getFarPlaneDistance(), Math.hypot(high, round * .98)));
        event.setCanceled(true);
    }

    /** The wind in your ears, from muffled to roaring as you come to, until you strike. */
    private static final class Wind extends net.minecraft.client.resources.sounds.AbstractTickableSoundInstance {
        Wind() {
            super(net.minecraft.sounds.SoundEvents.ELYTRA_FLYING, net.minecraft.sounds.SoundSource.PLAYERS, net.minecraft.client.resources.sounds.SoundInstance.createUnseededRandom());
            looping = relative = true;
            attenuation = Attenuation.NONE;
            volume = .02F;
            pitch = .6F;
        }

        @Override public void tick() {
            if (!falling()) { stop(); return; }
            float e = eyes(0), k = LoadingFall.on() ? LoadingFall.wind() : e < 0 ? 1 : from > 0 ? Mth.clamp(.82F + (e - from) / 60, 0, 1) : Mth.clamp((e - 6) / 60, 0, 1);
            volume = .06F + .74F * k * k;
            pitch = .6F + .35F * k;
        }

        @Override public boolean canStartSilent() { return true; }
    }

    /** Your eyes, out of focus until they get used to the light. */
    @SubscribeEvent public static void focus(RenderGuiEvent.Pre event) {
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true), e = eyes(partial);
        if (LoadingFall.on()) LoadingFall.focus(partial);
        else if (from == 0 && e >= NewWorldGeometry.EYES_OPEN && e < NewWorldGeometry.EYES_OPEN + 58) com.jayptucker.heroesevolved.client.DazeView.swim(Math.round(9 * (1 - smooth(NewWorldGeometry.EYES_OPEN + 14, NewWorldGeometry.EYES_OPEN + 56, e))), partial);
    }

    /** What your own eyes put over the view: the rift's light sinking to shut lids with the sun on them, then opening. */
    private static void waking(net.minecraft.client.gui.GuiGraphics g, float e) {
        int w = g.guiWidth(), h = g.guiHeight();
        // After the loading fall: one blink, and they see clearly.
        if (from > 0) {
            float clear = smooth(0, LoadingGeometry.CLEAR, e - from);
            LoadingFall.glare(g, .3F * (1 - smooth(2, 18, e - from)));
            if (clear < 1) com.jayptucker.heroesevolved.client.DazeView.eyelids(g, clear, 1 - smooth(.8F, 1, clear), 6, LoadingFall.LIDS);
            return;
        }
        float open = .42F * smooth(NewWorldGeometry.EYES_OPEN, NewWorldGeometry.EYES_OPEN + 12, e);
        open *= 1 - smooth(NewWorldGeometry.EYES_OPEN + 15, NewWorldGeometry.EYES_OPEN + 19, e);
        open = Math.max(open, smooth(NewWorldGeometry.EYES_OPEN + 22, NewWorldGeometry.EYES_OPEN + 42, e));
        // Too bright at first.
        int glare = Math.round(215 * (1 - smooth(NewWorldGeometry.EYES_OPEN + 8, NewWorldGeometry.EYES_OPEN + 62, e)));
        if (glare > 0) g.fill(0, 0, w, h, glare << 24 | com.jayptucker.heroesevolved.client.hole.HeldClient.LIGHT);
        if (open < 1) com.jayptucker.heroesevolved.client.DazeView.eyelids(g, open, 1 - smooth(.8F, 1, open), 6, LoadingFall.LIDS);
        float white = light * (1 - smooth(0, 16, e));
        if (white > 0) g.fill(0, 0, w, h, Math.round(255 * white) << 24 | com.jayptucker.heroesevolved.client.hole.HeldClient.LIGHT);
    }

    private static float smooth(float from, float to, float v) {
        float k = Mth.clamp((v - from) / (to - from), 0, 1);
        return k * k * (3 - 2 * k);
    }

    /** The new world loads behind what covered the screen in the hole, or behind shut eyes. */
    @SubscribeEvent public static void loading(net.neoforged.neoforge.client.event.ScreenEvent.Render.Post event) {
        if (eyes(0) < 0 || LoadingFall.on() || !(event.getScreen() instanceof net.minecraft.client.gui.screens.ReceivingLevelScreen)) return;
        event.getGuiGraphics().fill(0, 0, event.getScreen().width, event.getScreen().height, 0xFF000000 | LoadingFall.LIDS);
        if (light > 0) event.getGuiGraphics().fill(0, 0, event.getScreen().width, event.getScreen().height,
                Math.round(255 * light) << 24 | com.jayptucker.heroesevolved.client.hole.HeldClient.LIGHT);
    }

    private static TempestCamera.Shot lens(Vec3 at, Vec3 lookAt) {
        Vec3 look = lookAt.subtract(at);
        return new TempestCamera.Shot(at, (float) (Mth.atan2(-look.x, look.z) * Mth.RAD_TO_DEG),
                (float) (-Mth.atan2(look.y, look.horizontalDistance()) * Mth.RAD_TO_DEG));
    }

    /** Held still: you are falling, then you are down (and then the daze holds you). */
    @SubscribeEvent public static void movement(MovementInputUpdateEvent event) {
        if (stage == Stage.NONE || stage == Stage.STRUCK && since > out() && !alone) return;
        event.getInput().forwardImpulse = 0;
        event.getInput().leftImpulse = 0;
        event.getInput().jumping = false;
        event.getInput().shiftKeyDown = false;
    }

    /** Your eyes too, while it films: whoever comes down beside you is in your film, and you in theirs. */
    @SubscribeEvent public static void turn(net.neoforged.neoforge.client.event.CalculatePlayerTurnEvent event) { if (filming()) event.setMouseSensitivity(-1 / 3D); }

    @SubscribeEvent public static void hand(RenderHandEvent event) { if (filming()) event.setCanceled(true); }

    @SubscribeEvent public static void hud(RenderGuiLayerEvent.Pre event) { if (filming()) event.setCanceled(true); }

    /** The letterbox while it films; the strike's white; black as the film ends, until your shut eyes take it over. (Under what is said: see {@code DialogueScreen.drawPassing}.) */
    @SubscribeEvent(priority = EventPriority.HIGH) public static void bars(RenderGuiEvent.Post event) {
        if (stage == Stage.NONE || ThroneFilm.playing()) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        var g = event.getGuiGraphics();
        float e = eyes(partial);
        if (LoadingFall.on()) { LoadingFall.over(g, partial); return; }
        if (e >= 0) { waking(g, e); return; }
        // The bars close in as the camera leaves your eyes.
        int w = g.guiWidth(), h = g.guiHeight(), bar = Math.round(h * .11F * (woke && stage == Stage.FALLING ? smooth(0, 10, ticks + partial) : 1));
        float s = since < 0 ? -1 : since + partial;
        // Out of the black at the start, if you didn't open your own eyes on it: you were in the hole a moment ago.
        float black = woke ? 0 : 1 - Mth.clamp((ticks + partial) / 14, 0, 1);
        if (s >= 0) {
            float white = 1 - Mth.clamp(s / 7, 0, 1);
            if (white > 0) {
                int alpha = Math.round(255 * com.jayptucker.heroesevolved.client.VisualComfort.flashAlpha(255) / 255F * white);
                if (alpha > 0) g.fill(0, 0, w, h, alpha << 24 | 0xF6F0FF);
            }
            // To black between the strike's film and the title, up from it and down again.
            float title = title(partial);
            if (title >= 0) black = Math.max(black, com.jayptucker.heroesevolved.newworld.VolumeGeometry.black(title));
            float out = s < NewWorldGeometry.AFTER ? NewWorldGeometry.AFTER : s < titleOver() ? titleOver() : out();
            // Black from the end of the film until the shut eyes take over (only that long: it held black over the
            // world once they were on their feet).
            // (And all of what is left either side of the scene after the title: that has a picture of its own.)
            if (!cameRound && throne > 0 && since >= titleOver()) black = 1;
            else if (!cameRound) black = Math.max(black, com.jayptucker.heroesevolved.newworld.VolumeGeometry.soft((s - (out - com.jayptucker.heroesevolved.newworld.VolumeGeometry.CLOSE)) / (com.jayptucker.heroesevolved.newworld.VolumeGeometry.CLOSE - 1F)));
        }
        if (black > 0) g.fill(0, 0, w, h, Math.round(255 * Math.min(1, black)) << 24);
        if (filming()) {
            g.fill(0, 0, w, bar, 0xFF000000);
            g.fill(0, h - bar, w, h, 0xFF000000);
        }
    }

    @SubscribeEvent public static void left(ClientPlayerNetworkEvent.LoggingOut event) {
        FALLERS.clear();
        if (stage != Stage.NONE) stop();
    }
}
