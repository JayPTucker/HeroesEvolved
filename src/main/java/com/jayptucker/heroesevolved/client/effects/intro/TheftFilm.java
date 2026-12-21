package com.jayptucker.heroesevolved.client.effects.intro;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import com.jayptucker.heroesevolved.time.wayback.TheftGeometry;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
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

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

import static com.jayptucker.heroesevolved.time.wayback.TheftGeometry.*;

/**
 * Sylar's theft as a film on this client (network/TimeIntroPayload.PAST_THEFT; the plan: docs/time-travel-plan.md, "The
 * theft"): four shots on {@link TheftGeometry}'s clock (the street's mouth as he folds in, the hall as he steps out of
 * it, close on his hand on Claire's shoulder, wide on Noah's empty arms), you held still, a letterbox, and its sounds.
 * The players and Sylar are real; the hall's Claire and Noah are the held film's ({@link LastDayCinematic}). Timed on the
 * level's clock, as the server's beats are. Hold Sneak for a second to skip it.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class TheftFilm {
    /** Hold Sneak this many ticks to skip it. */
    static final int SKIP_HOLD = 20;
    /** The level tick it began on, or -1 with none. */
    private static long startedAt = -1;
    private static boolean skipped;
    private static int sneakHeld, lastSound = -1;
    private static CameraType before;
    private static final Set<SoundInstance> OWN = Collections.newSetFromMap(new IdentityHashMap<>());

    private TheftFilm() {}

    /** The server's word: the theft began at level tick {@code now}. */
    static void start(long now) {
        startedAt = now;
        skipped = false;
        sneakHeld = 0;
        lastSound = -1;
        HeroesEvolved.LOGGER.info("The theft film starts");
    }

    /** Ticks into the film, or -1 when none plays (or it was skipped). */
    public static float t(float partial) {
        if (startedAt < 0 || skipped || !IntroScene.inMoment()) return -1;
        float t = IntroScene.now(Minecraft.getInstance().isPaused() ? 0 : partial) - startedAt;
        return t < 0 || t >= END ? -1 : t;
    }

    public static boolean playing() { return t(0) >= 0; }

    /** Stops it here (skipped, or the world left). */
    static void stop() {
        skipped = true;
        sneakHeld = 0;
        Minecraft mc = Minecraft.getInstance();
        for (SoundInstance s : OWN) mc.getSoundManager().stop(s);
        OWN.clear();
        if (before != null) {
            mc.options.setCameraType(before);
            before = null;
        }
    }

    /** The lens for this frame: the shot's own place and look; null with no film. */
    public static TempestCamera.Shot shot(float partial) {
        float t = t(partial);
        if (t < 0) return null;
        Vec3[] cam = TheftGeometry.camera(t);
        if (cam == null) return null;
        Vec3 look = cam[1].subtract(cam[0]);
        return new TempestCamera.Shot(cam[0], (float) (Mth.atan2(-look.x, look.z) * Mth.RAD_TO_DEG),
                (float) (-Mth.atan2(look.y, look.horizontalDistance()) * Mth.RAD_TO_DEG));
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (startedAt < 0) return;
        float t = t(0);
        if (t < 0) {
            // Over (or the moment ended): your own view back.
            if (before != null) { mc.options.setCameraType(before); before = null; }
            if (!skipped && (mc.level == null || mc.level.getGameTime() - startedAt >= END || !IntroScene.inMoment())) startedAt = -1;
            return;
        }
        // Seen from where the camera is: you are drawn where you stand, if the shot finds you.
        if (before == null) before = mc.options.getCameraType();
        if (mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK) mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
        mc.getToasts().clear();
        if (mc.options.keyShift.isDown()) { if (++sneakHeld >= SKIP_HOLD) { stop(); return; } } else sneakHeld = 0;
        sounds(mc, (int) t);
    }

    @SubscribeEvent public static void left(ClientPlayerNetworkEvent.LoggingOut event) { stop(); startedAt = -1; }

    /**
     * Its sounds, from the game's own, played here (the hall is too far from you for the server's): his folds, the hand,
     * the take. No music: MUSIC HOOK, the user's own cue for the theft, would start at tick 0.
     */
    private static void sounds(Minecraft mc, int t) {
        for (int at = lastSound + 1; at <= t; at++) {
            switch (at) {
                case ARRIVE, EMERGE -> { play(mc, ModSounds.TIME_BLINK.get(), .9F, .7F); play(mc, SoundEvents.ILLUSIONER_MIRROR_MOVE, .8F, .5F); }
                case IN -> play(mc, ModSounds.TIME_BLINK.get(), .8F, .6F);
                case HAND -> play(mc, SoundEvents.AMETHYST_BLOCK_RESONATE, .7F, .5F);
                case TAKE -> {
                    play(mc, SoundEvents.ILLUSIONER_MIRROR_MOVE, 1.1F, .45F);
                    play(mc, ModSounds.TIME_BLINK.get(), 1, .5F);
                }
                default -> { }
            }
        }
        lastSound = t;
    }

    private static void play(Minecraft mc, SoundEvent sound, float volume, float pitch) {
        SoundInstance s = SimpleSoundInstance.forUI(sound, pitch, volume);
        OWN.add(s);
        mc.getSoundManager().play(s);
    }

    /** Held still: you are watching. */
    @SubscribeEvent public static void movement(MovementInputUpdateEvent event) {
        if (!playing()) return;
        event.getInput().forwardImpulse = 0;
        event.getInput().leftImpulse = 0;
        event.getInput().jumping = false;
        event.getInput().shiftKeyDown = false;
    }

    @SubscribeEvent public static void hand(RenderHandEvent event) { if (playing()) event.setCanceled(true); }

    /** Nothing of the game's screen while it plays: just the film. */
    @SubscribeEvent public static void hud(RenderGuiLayerEvent.Pre event) { if (playing()) event.setCanceled(true); }

    /** The letterbox, a dip to black between shots, and how to skip it. */
    @SubscribeEvent public static void bars(RenderGuiEvent.Post event) {
        float t = t(event.getPartialTick().getGameTimeDeltaPartialTick(true));
        if (t < 0) return;
        var g = event.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight(), bar = Math.round(h * .11F);
        float black = black(t);
        if (black > 0) g.fill(0, 0, w, h, Math.round(255 * black) << 24);
        g.fill(0, 0, w, bar, 0xFF000000);
        g.fill(0, h - bar, w, h, 0xFF000000);
        float hint = Mth.clamp((t - 20) / 16, 0, 1) * (1 - Mth.clamp((t - (END - 30)) / 16, 0, 1));
        if (hint > 0) {
            int a = Math.max(8, Math.round(150 * hint));
            var font = Minecraft.getInstance().font;
            Component text = Component.translatable("hud.heroesevolved.flare.skip");
            g.drawString(font, text, w - font.width(text) - 10, h - bar / 2 - 4, a << 24 | 0xB0B0B0, false);
            if (sneakHeld > 0) {
                int fill = Math.round(font.width(text) * Math.min(1, sneakHeld / (float) SKIP_HOLD));
                g.fill(w - font.width(text) - 10, h - bar / 2 + 6, w - font.width(text) - 10 + fill, h - bar / 2 + 7, a << 24 | 0xFFC94A);
            }
        }
    }

    /**
     * Black in from the cut out of your own eyes, a dip as he crosses from the street to the hall (the other cuts are
     * straight), and out to your own eyes at the end.
     */
    static float black(float t) {
        float k = 1 - Mth.clamp(t / 6, 0, 1), d = Math.abs(t - SHOTS[1]);
        if (d < 4) k = Math.max(k, 1 - d / 4);
        return Math.max(k, Mth.clamp((t - (END - 8)) / 8, 0, 1));
    }
}
