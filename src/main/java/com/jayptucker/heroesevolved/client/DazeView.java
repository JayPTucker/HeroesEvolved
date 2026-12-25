package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * Knocked flat by a blast, seen from inside: blackout, then uncertain blinks from the ground, the head wandering before it
 * can focus, and back up on your feet as the view rises to where you're looking. The Last Day's wave starts with a longer
 * blackout ({@code blackout} ticks, about three seconds): out cold, with two failed tries at opening the eyes, the screams
 * all around heard slowed and smeared ({@code PanicSounds.dazed}). Only this player's view is directed;
 * the server holds the body down. Used by the radiation awakening (after its own blast) and the Last Day's wave, which
 * adds the ringing: a high tone in the ears that fades over several seconds, with everything else muffled under it
 * ({@code mixin/SoundEngineDuckMixin}), after one great crash of glass.
 * <p>
 * The timings are the radiation awakening's (its blinks were tuned for a 140-tick recovery) and stretch with
 * {@code length}.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class DazeView {
    private static ClientLevel world;
    private static LocalPlayer owner;
    private static CameraType before;
    private static Pose beforePose;
    private static long began;
    private static float yaw;
    /** The recovery's length, the extra time held after it, how long of it is out cold, and whether the ears ring. */
    private static int length = 140, grace, blackout;
    /** The screaming heard while out cold. */
    private static com.jayptucker.heroesevolved.client.sound.SynthSound dazed;
    private static boolean ringing;
    /** How muffled the world was last tick, so volumes are re-applied only while it changes. */
    private static float lastDuck = 1;
    /**
     * A quiet come-round ({@link #comeRound}): no screaming while out cold, and the chat (the narrator's lines) stays
     * on screen, over the shut eyes.
     */
    private static boolean quiet;
    /** Whether this frame's eyelids were drawn already, under the chat. */
    private static boolean drewLids;

    private DazeView() {}

    /** On your back for {@code length} ticks (and held {@code grace} more), with ringing ears if {@code ringing}. */
    public static void begin(int length, int grace, boolean ringing) { begin(length, grace, ringing, 0); }

    /** As {@link #begin(int, int, boolean)}, out cold for the first {@code blackout} ticks. */
    public static void begin(int length, int grace, boolean ringing, int blackout) { begin(length, grace, ringing, blackout, false); }

    /**
     * Coming round somewhere quiet (the new world's landfall, {@code client/newworld/LandfallClient}): out cold for
     * {@code blackout} ticks with nothing heard but the world, then the blinks, {@code length} ticks in all; the
     * narrator's lines stay on screen over the shut eyes.
     */
    public static void comeRound(int length, int blackout) { begin(length, 0, false, blackout, true); }

    private static void begin(int length, int grace, boolean ringing, int blackout, boolean quiet) {
        clear();
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        world = mc.level;
        owner = mc.player;
        began = world.getGameTime();
        yaw = owner.getYRot();
        DazeView.length = Math.max(40, length);
        DazeView.grace = Math.max(0, grace);
        DazeView.ringing = ringing;
        DazeView.blackout = Math.clamp(blackout, 0, Math.max(0, DazeView.length - 40));
        DazeView.quiet = quiet;
        before = mc.options.getCameraType();
        beforePose = owner.getForcedPose();
        owner.setForcedPose(Pose.SLEEPING);
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        if (ringing) {
            // The crash first, over everything; then the ringing it leaves behind.
            mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.LASTDAY_SHATTER.get(), 1, 1));
            mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.LASTDAY_RINGING.get(), 1, 0.85F));
        }
        // Out cold: the screaming goes on, slowed and smeared, until they come to.
        if (DazeView.blackout > 0 && !quiet) {
            dazed = com.jayptucker.heroesevolved.client.sound.PanicSounds.dazed(DazeView.blackout);
            if (dazed != null) mc.getSoundManager().play(dazed);
        }
    }

    public static boolean active() {
        Minecraft mc = Minecraft.getInstance();
        return owner != null && mc.player == owner && mc.level == world && owner.isAlive();
    }

    public static void clear() {
        // Never back to lying down: whatever laid the body down before (the Last Day's knockout, a downed body) lays it
        // down again each tick while it still holds, and a lie put back here outlived it.
        if (owner != null && owner.getForcedPose() == Pose.SLEEPING) owner.setForcedPose(beforePose == Pose.SLEEPING ? null : beforePose);
        if (before != null) Minecraft.getInstance().options.setCameraType(before);
        before = null;
        beforePose = null;
        if (dazed != null) dazed.fadeOut(10);
        dazed = null;
        blackout = 0;
        owner = null;
        world = null;
        ringing = false;
        quiet = false;
    }

    /**
     * Ticks since the blast, scaled to the radiation awakening's 140-tick timings: held at 0 while out cold, then the
     * awakening's blinks over what is left.
     */
    private static float age(float partial) {
        float since = world.getGameTime() - began + partial;
        if (blackout <= 0) return since * 140F / length;
        return Math.max(0, since - blackout) * 140F / Math.max(40, length - blackout);
    }

    /** Ticks since the blast, unscaled. */
    private static float since(float partial) { return world.getGameTime() - began + partial; }

    /**
     * How loud the world is through the ringing, 1 when it isn't: muffled almost to nothing while you're down, coming
     * back as you get up, clear a few seconds after.
     */
    public static float duck() {
        return Math.min(lastDay(), SonicDazeClient.duck());
    }

    /** The Last Day's ringing alone. */
    private static float lastDay() {
        if (!ringing || world == null || Minecraft.getInstance().level != world) return 1;
        float since = world.getGameTime() - began;
        float back = smooth(length * 0.55F, length + 90, since);
        return Mth.lerp(back, 0.12F, 1);
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        if (owner == null) {
            restoreVolumes();
            return;
        }
        if (!active() || world.getGameTime() - began > length + grace) {
            // Up again; the ringing goes on fading after.
            boolean ears = ringing && active() && world.getGameTime() - began < length + 90;
            ClientLevel stillHere = world;
            long when = began;
            clear();
            if (ears) { ringing = true; world = stillHere; began = when; }
            return;
        }
        owner.setForcedPose(Pose.SLEEPING);
        if (!clearSight) Minecraft.getInstance().options.setCameraType(CameraType.FIRST_PERSON);
        restoreVolumes();
    }

    /** Re-applies every playing sound's volume while the muffling changes (and once more when it's gone). */
    private static void restoreVolumes() {
        float duck = duck();
        if (Math.abs(duck - lastDuck) < 0.01F) return;
        lastDuck = duck;
        Minecraft mc = Minecraft.getInstance();
        // Re-applies the volume of every playing sound (the category passed only matters for the master channel).
        mc.getSoundManager().updateSourceVolume(SoundSource.AMBIENT, mc.options.getSoundSourceVolume(SoundSource.AMBIENT));
        if (duck >= 1) { ringing = ringing && owner != null; }
    }

    @SubscribeEvent public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        clear(); lastDuck = 1; held = false; heldAt = lookAt = null;
    }

    /**
     * Held off the ground by the throat (the Last Day's snatch, set each tick by {@code LastDayArt}): how tight, 0 to 1,
     * and whether you're still in the grip (you can't move or jump against it).
     */
    public static float strangled;
    public static boolean held;
    /**
     * While held: where the body's feet go next tick (set each tick by {@code LastDayArt} from the server's own path),
     * reached by its own move so the camera's in-between frames stay smooth, and the head the eyes are drawn to.
     */
    public static net.minecraft.world.phys.Vec3 heldAt, lookAt;
    /** How fast the eyes go back to his, per second (about 18% a tick). */
    static final double LOOK_RATE = 4;
    private static long lastFrame = -1;
    /**
     * For previews photographing someone else's view of it: no blur or closing in, and while you're down no eyelids and
     * no steering of the camera (a preview's own lens and camera type stand).
     */
    public static boolean clearSight;
    /**
     * The Space-Time vision's swimming sight, 0 to 1, set each tick by {@code VisionReach}: the held moment blurring the
     * nearer Sylar you come, and time spinning back. {@code heat}: the edges of sight burning while a hand reaches into
     * Ted's light.
     */
    public static float fuzzy, heat;

    @SubscribeEvent public static void movement(MovementInputUpdateEvent event) {
        if (!active() && !held) return;
        event.getInput().forwardImpulse = 0;
        event.getInput().leftImpulse = 0;
        event.getInput().jumping = false;
        event.getInput().shiftKeyDown = false;
        // Carried along the grip's path by its own move (a teleport each tick has no in-between frames). Far off (a
        // late client), the server puts the body back instead.
        var player = event.getEntity();
        if (held && heldAt != null && player.position().distanceToSqr(heldAt) < 4) {
            player.setDeltaMovement(heldAt.subtract(player.position()));
            player.resetFallDistance();
        }
    }

    /** The eyes drawn back to his, eased every frame: set once a tick, the turn moved in visible steps (Trello #223). */
    @SubscribeEvent public static void turn(net.neoforged.neoforge.client.event.RenderFrameEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        long now = System.nanoTime();
        if (!held || lookAt == null || player == null || mc.isPaused()) { lastFrame = -1; return; }
        double dt = lastFrame < 0 ? 0 : Math.min(.1, (now - lastFrame) / 1e9);
        lastFrame = now;
        float k = (float) (1 - Math.exp(-LOOK_RATE * dt));
        var look = lookAt.subtract(player.getEyePosition(event.getPartialTick().getGameTimeDeltaPartialTick(true)));
        float yaw = (float) Math.toDegrees(Math.atan2(-look.x, look.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(look.y, look.horizontalDistance()));
        player.setYRot(player.getYRot() + Mth.wrapDegrees(yaw - player.getYRot()) * k);
        player.setXRot(Mth.clamp(player.getXRot() + (pitch - player.getXRot()) * k, -90, 90));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void hands(RenderHandEvent event) { if (active()) event.setCanceled(true); }

    /** Nothing of the HUD while down; in a quiet come-round the chat stays, drawn over the eyelids (drawn just before it). */
    @SubscribeEvent public static void hud(RenderGuiLayerEvent.Pre event) {
        if (!active()) return;
        if (quiet && event.getName().equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.CHAT)) {
            if (clearSight) return;
            lids(event.getGuiGraphics(), event.getPartialTick().getGameTimeDeltaPartialTick(true));
            drewLids = true;
            return;
        }
        event.setCanceled(true);
    }

    @SubscribeEvent public static void interact(InputEvent.InteractionKeyMappingTriggered event) {
        if (!active()) return;
        event.setCanceled(true);
        event.setSwingHand(false);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void camera(ViewportEvent.ComputeCameraAngles event) {
        if (!active() || clearSight) return;
        float age = age((float) event.getPartialTick());
        float rise = smooth(110, 140, age);
        float sway = (1 - rise) * VisualComfort.shakeScale();
        // On their back, looking up; the head wanders before they can focus. Come round in a crater, nearly straight up
        // at the sky (at the Last Day's angle its walls filled the view).
        float lie = quiet ? -80 : -68;
        event.setPitch(Mth.lerp(rise, lie + 7 * smooth(24, 100, age), owner.getXRot()) + Mth.sin(age * .07F) * 2 * sway);
        event.setYaw(Mth.rotLerp(rise, yaw, owner.getYRot()) + Mth.sin(age * .045F) * 4 * sway);
        event.setRoll((10 + Mth.sin(age * .055F) * 3) * sway);
    }

    /**
     * The world swims out of focus while you're down: the game's own background blur (the one menus use) over the view,
     * strongest as the eyes first open and clearing as you get to your feet. Its strength is the menu blur option's,
     * borrowed for this frame and put back.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void blur(RenderGuiEvent.Pre event) {
        drewLids = false;
        if (!active() && strangled <= 0 && fuzzy <= 0) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        float age = active() ? age(partial) : 1000;
        int radius = active() && !clearSight ? Math.round(8 * (1 - smooth(92, 136, age)) * (0.6F + 0.4F * Mth.sin(age * 0.09F) * Mth.sin(age * 0.09F))) : 0;
        // Choking: the world swims, worse in waves with the pulse.
        Minecraft mc = Minecraft.getInstance();
        if (strangled > 0 && mc.level != null && !clearSight) {
            float pulse = 0.75F + 0.25F * Mth.sin((mc.level.getGameTime() % 24000 + partial) * 0.42F);
            radius = Math.max(radius, Math.round(9 * strangled * pulse));
        }
        // Heavy, but never so thick the held moment can't be made out at arm's length.
        if (fuzzy > 0 && !clearSight) radius = Math.max(radius, Math.round(5 * Math.min(1, fuzzy)));
        swim(radius, partial);
    }

    /** The view out of focus this frame, by {@code radius} (the menu blur's strength): before the screen's own things are drawn. */
    public static void swim(int radius, float partial) {
        if (radius <= 0) return;
        Minecraft mc = Minecraft.getInstance();
        var option = mc.options.menuBackgroundBlurriness();
        int was = option.get();
        try {
            option.set(radius);
            mc.gameRenderer.processBlurEffect(partial);
        } finally {
            option.set(was);
        }
        mc.getMainRenderTarget().bindWrite(false);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void eyes(RenderGuiEvent.Post event) {
        if (strangled > 0 && !clearSight) vignette(event.getGuiGraphics(), strangled, 0x1A0204);
        if (heat > 0 && !clearSight) vignette(event.getGuiGraphics(), Math.min(1, heat) * 0.8F, 0x8A2A06);
        if (!active()) return;
        // Quiet, they were drawn under the chat; drawn here only if the chat layer was skipped this frame.
        if ((!quiet || !drewLids) && !clearSight) lids(event.getGuiGraphics(), event.getPartialTick().getGameTimeDeltaPartialTick(true));
        drewLids = false;
    }

    /** The eyelids over the view, as open as the come-round has got. */
    private static void lids(net.minecraft.client.gui.GuiGraphics g, float partial) {
        float age = age(partial);
        float open = .82F * smooth(12, 34, age) + .18F * smooth(82, 114, age);
        open *= 1 - blink(age, 38, 45, 58);
        open *= 1 - .9F * blink(age, 72, 78, 88);
        float since = since(partial);
        if (since < blackout) {
            // Out cold, trying to come to: twice the eyes almost open, a slit of blurred light, and fall shut again.
            float b = blackout;
            open = .06F * blink(since, b * .45F, b * .52F, b * .62F) + .13F * blink(since, b * .74F, b * .82F, b * .94F);
        }
        eyelids(g, open, 1 - smooth(100, 130, age), Math.round(5 * (1 - smooth(115, 138, age))), 0);
    }

    /**
     * Upper and lower eyelids over the view in {@code rgb}, {@code open} from 0 (shut) to 1: curved by {@code curve} (0 to
     * 1: 0 leaves nothing at the corners once open), with a soft edge {@code feather} high. Shared with the fall into the
     * new world ({@code client/newworld/LandfallClient}).
     */
    public static void eyelids(net.minecraft.client.gui.GuiGraphics g, float open, float curve, int feather, int rgb) {
        // In the screen's own pixels: in the menu's bigger ones the curve was a flight of steps.
        float scale = (float) Minecraft.getInstance().getWindow().getGuiScale();
        int w = Math.round(g.guiWidth() * scale), h = Math.round(g.guiHeight() * scale);
        feather = Math.round(feather * scale);
        int soft = feather;
        g.pose().pushPose();
        g.pose().scale(1 / scale, 1 / scale, 1);
        // All of it in one go: each strip drawn by itself was a draw call of its own, hundreds a frame.
        g.drawManaged(() -> {
            for (int x = 0; x < w; x += 2) {
                float side = (x + 1F - w * .5F) / (w * .5F);
                int lid = Math.round(h * .5F * (1 - open) + h * .13F * side * side * open * curve);
                int right = Math.min(w, x + 2);
                g.fill(x, 0, right, lid, 0xFF000000 | rgb);
                g.fill(x, h - lid, right, h, 0xFF000000 | rgb);
                if (soft > 0) {
                    g.fillGradient(x, lid, right, lid + soft, 0xD0000000 | rgb, rgb);
                    g.fillGradient(x, h - lid - soft, right, h - lid, rgb, 0xD0000000 | rgb);
                }
            }
        });
        g.pose().popPose();
    }

    /** The edges of sight closing in, in {@code rgb} (dark red as the air runs out, orange in a burn): soft from every side. */
    private static void vignette(net.minecraft.client.gui.GuiGraphics g, float k, int rgb) {
        int w = g.guiWidth(), h = g.guiHeight();
        int edge = Math.round(190 * k);
        if (edge <= 0) return;
        int dark = edge << 24 | rgb, none = rgb;
        int band = Math.round(h * 0.34F);
        g.fillGradient(0, 0, w, band, dark, none);
        g.fillGradient(0, h - band, w, h, none, dark);
        int side = Math.round(w * 0.26F);
        for (int x = 0; x < side; x++) {
            float f = 1 - x / (float) side;
            int c = Math.round(edge * f * f) << 24 | rgb;
            g.fill(x, 0, x + 1, h, c);
            g.fill(w - x - 1, 0, w - x, h, c);
        }
    }

    private static float blink(float age, float close, float shut, float reopen) {
        return smooth(close, shut, age) * (1 - smooth(shut, reopen, age));
    }

    private static float smooth(float from, float to, float value) {
        float t = Mth.clamp((value - from) / (to - from), 0, 1);
        return t * t * (3 - 2 * t);
    }
}
