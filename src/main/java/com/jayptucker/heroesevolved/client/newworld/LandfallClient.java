package com.jayptucker.heroesevolved.client.newworld;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.network.LandfallPayload;
import com.jayptucker.heroesevolved.newworld.NewWorldGeometry;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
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
 * Landfall on this client (network/LandfallPayload; newworld/Landfall): you fall out of the new world's sky wrapped in the
 * hole's light ({@code client/effects/setpiece/LandfallArt}), filmed from over your shoulder with the land rushing up,
 * then from the ground as you come down on it; the strike's flash; the crater from where the camera stands, you sprawled
 * in it; then black, and you come round in your own eyes, lying there ({@code client/DazeView}: out cold, two tries at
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
    private static @Nullable CameraType before;
    /** Whether the daze has taken over from the film's black (it is never black again after). */
    private static boolean cameRound;
    /** The ground camera, chosen once as the camera cuts to it. */
    private static @Nullable Vec3 ground;

    /** Everyone this client sees falling into the new world (their bodies: render/FreefallPoseRenderer), by entity id. */
    private static final java.util.Map<Integer, Faller> FALLERS = new java.util.HashMap<>();

    /** One body falling: from {@code from} (the client's game time as it began), toward the ground at {@code aim}. */
    public record Faller(long from, Vec3 aim) {
        /** Ticks it has been falling. */
        public float age(float partial) {
            var level = Minecraft.getInstance().level;
            return level == null ? 0 : Math.max(0, level.getGameTime() - from + partial);
        }
    }

    private LandfallClient() {}

    /** Whether {@code id} is falling out of the sky now, and since when. */
    public static @Nullable Faller faller(int id) { return FALLERS.get(id); }

    /** The server's word about player {@code who}. */
    public static void heard(int who, int what, Vec3 at) {
        Minecraft mc = Minecraft.getInstance();
        if (what == LandfallPayload.FALLING && mc.level != null) FALLERS.put(who, new Faller(mc.level.getGameTime(), at));
        else FALLERS.remove(who);
        if (mc.player == null || who != mc.player.getId()) return;
        if (what == LandfallPayload.FALLING) {
            stage = Stage.FALLING;
            aim = at;
            ticks = 0;
            since = -1;
            ground = null;
            cameRound = false;
            if (before == null) before = mc.options.getCameraType();
            HeroesEvolved.LOGGER.info("Falling into the new world toward {}", at);
        } else if (what == LandfallPayload.STRUCK) {
            stage = Stage.STRUCK;
            struckAt = at;
            since = 0;
            if (ground == null) ground = groundCamera(mc, at);
        } else stop();
    }

    /** Whether you are coming down now (falling, or held on the crater after). */
    public static boolean on() { return stage != Stage.NONE; }

    /** Whether you are in the sky still (the sheath is drawn round you). */
    public static boolean falling() { return stage == Stage.FALLING; }

    /** Ticks since the fall began. */
    public static float ticks(float partial) { return ticks + partial; }

    /** Whether the film's own shots are up (before you come round in your own eyes). */
    private static boolean filming() { return stage == Stage.FALLING || stage == Stage.STRUCK && since < NewWorldGeometry.AFTER; }

    private static void stop() {
        Minecraft mc = Minecraft.getInstance();
        // Ended while still down (the console's cancel or undo): up at once, as the server has stood them up.
        if (cameRound && com.jayptucker.heroesevolved.client.DazeView.active()) com.jayptucker.heroesevolved.client.DazeView.clear();
        cameRound = false;
        stage = Stage.NONE;
        since = -1;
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
        // Not falling yet while the new world loads round them (the client moves its own player): the clock waits too, so
        // the tumble out of the hole is seen.
        if (stage == Stage.FALLING && mc.screen instanceof net.minecraft.client.gui.screens.ReceivingLevelScreen) {
            ticks = 0;
            FALLERS.computeIfPresent(mc.player.getId(), (id, f) -> new Faller(mc.level.getGameTime(), f.aim()));
            return;
        }
        if (!FALLERS.isEmpty()) FALLERS.keySet().removeIf(id -> mc.level.getEntity(id) == null && id != mc.player.getId());
        ticks++;
        if (since >= 0) since++;
        mc.getToasts().clear();
        // Down from the strike: this client works out its own player's pose, so it lays the body flat itself (the
        // server holds it flat for everyone else) until the daze takes it over.
        if (stage == Stage.STRUCK && since < NewWorldGeometry.AFTER) mc.player.setForcedPose(net.minecraft.world.entity.Pose.SLEEPING);
        if (filming()) {
            if (mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        } else if (before != null) {
            mc.options.setCameraType(before);
            before = null;
            // You get up looking out at the land, not at your feet (you fell looking down): the daze rises to it.
            mc.player.setXRot(8);
            mc.player.xRotO = 8;
            if (stage == Stage.STRUCK) {
                com.jayptucker.heroesevolved.client.DazeView.comeRound(NewWorldGeometry.DOWN, NewWorldGeometry.OUT_COLD);
                cameRound = true;
            }
        }
        // Low enough: the camera goes down to the ground to watch you come in.
        if (stage == Stage.FALLING && ground == null && mc.player.getY() - aim.y <= NewWorldGeometry.STRIKE_SHOT) ground = groundCamera(mc, aim);
    }

    /**
     * A spot on the ground {@link NewWorldGeometry#GROUND_SHOT_OUT} from where you come down, on the side the fall's
     * bearing gives, standing {@link NewWorldGeometry#GROUND_SHOT_UP} over whatever is there.
     */
    private static Vec3 groundCamera(Minecraft mc, Vec3 at) {
        float bearing = bearing(at);
        double x = at.x + Math.cos(bearing) * NewWorldGeometry.GROUND_SHOT_OUT, z = at.z + Math.sin(bearing) * NewWorldGeometry.GROUND_SHOT_OUT;
        int y = mc.level == null ? (int) at.y : mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING, Mth.floor(x), Mth.floor(z));
        return new Vec3(x, Math.max(y, at.y) + NewWorldGeometry.GROUND_SHOT_UP, z);
    }

    /** One bearing per landing, from where it is: the side the cameras stand. */
    private static float bearing(Vec3 at) { return (float) ((Mth.floor(at.x) * 31 + Mth.floor(at.z) * 17 & 1023) / 1024.0 * Math.PI * 2); }

    /** The lens this frame, or null when you look through your own eyes. */
    public static @Nullable TempestCamera.Shot shot(float partial) {
        Minecraft mc = Minecraft.getInstance();
        if (!filming() || mc.player == null) return null;
        Vec3 me = mc.player.getPosition(partial);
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
        Vec3 look = me.add(0, -10, 0).subtract(back.scale(5));
        return lens(at, look);
    }

    private static TempestCamera.Shot lens(Vec3 at, Vec3 lookAt) {
        Vec3 look = lookAt.subtract(at);
        return new TempestCamera.Shot(at, (float) (Mth.atan2(-look.x, look.z) * Mth.RAD_TO_DEG),
                (float) (-Mth.atan2(look.y, look.horizontalDistance()) * Mth.RAD_TO_DEG));
    }

    /** Held still: you are falling, then you are down (and then the daze holds you). */
    @SubscribeEvent public static void movement(MovementInputUpdateEvent event) {
        if (stage == Stage.NONE || stage == Stage.STRUCK && since > NewWorldGeometry.AFTER) return;
        event.getInput().forwardImpulse = 0;
        event.getInput().leftImpulse = 0;
        event.getInput().jumping = false;
        event.getInput().shiftKeyDown = false;
    }

    @SubscribeEvent public static void hand(RenderHandEvent event) { if (filming()) event.setCanceled(true); }

    @SubscribeEvent public static void hud(RenderGuiLayerEvent.Pre event) { if (filming()) event.setCanceled(true); }

    /** The letterbox while it films; the strike's white; black as the film ends, until your shut eyes take it over. */
    @SubscribeEvent public static void bars(RenderGuiEvent.Post event) {
        if (stage == Stage.NONE) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        var g = event.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight(), bar = Math.round(h * .11F);
        float s = since < 0 ? -1 : since + partial;
        // Out of the black at the start: you were in the hole a moment ago.
        float black = 1 - Mth.clamp((ticks + partial) / 14, 0, 1);
        if (s >= 0) {
            float white = 1 - Mth.clamp(s / 7, 0, 1);
            if (white > 0) {
                int alpha = Math.round(255 * com.jayptucker.heroesevolved.client.VisualComfort.flashAlpha(255) / 255F * white);
                if (alpha > 0) g.fill(0, 0, w, h, alpha << 24 | 0xF6F0FF);
            }
            float out = NewWorldGeometry.AFTER;
            // Black from the end of the film until the shut eyes take over (only that long: it held black over the
            // world once they were on their feet).
            if (!cameRound) black = Math.max(black, Mth.clamp((s - (out - 8)) / 8, 0, 1));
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
