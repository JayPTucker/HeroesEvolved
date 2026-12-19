package com.jayptucker.heroesevolved.client.effects;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.flare.EruptionGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.Holder;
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
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

import static com.jayptucker.heroesevolved.flare.EruptionGeometry.*;

/**
 * The eruption film on this client (network/EruptionPayload; the plan: docs/time-travel-plan.md, "The eruption and the
 * countdown"): its clock, the lens it gives {@link TempestCamera} (at your own eye, so nothing round you unloads, turned
 * to the stage's own camera), the letterbox and the white and black between shots, you held still, and its sounds. The
 * stage itself is drawn by {@code setpiece/EruptionArt}. Hold Sneak for a second to skip it.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class EruptionFilm {
    /**
     * Ticks of it played here, or -1 with none. Counted by this client's own ticks, not the level's clock: the fighters
     * are sent home from the End while it plays, and a new level starts its clock at 0 until the server's time arrives.
     */
    private static int played = -1;
    private static int sneakHeld, lastSound = -1;
    private static final Set<SoundInstance> OWN = Collections.newSetFromMap(new IdentityHashMap<>());

    private EruptionFilm() {}

    /** The server's word: the film, {@code into} ticks of it already played. */
    public static void start(int into) {
        if (Minecraft.getInstance().level == null) return;
        played = Math.max(0, into);
        sneakHeld = 0;
        lastSound = into - 1;
        HeroesEvolved.LOGGER.info("The eruption film starts, {} ticks in", into);
    }

    /** Ticks into the film, or -1 when none plays. */
    public static float t(float partial) {
        if (played < 0) return -1;
        float t = played + (Minecraft.getInstance().isPaused() ? 0 : partial);
        return t >= LENGTH ? -1 : t;
    }

    public static boolean playing() { return t(0) >= 0; }

    /** Stops it here (skipped, or the world left). */
    public static void stop() {
        played = -1;
        sneakHeld = 0;
        Minecraft mc = Minecraft.getInstance();
        for (SoundInstance s : OWN) mc.getSoundManager().stop(s);
        OWN.clear();
    }

    /** The lens for this frame: at your eye, turned the way the stage's camera looks; null with no film. */
    public static TempestCamera.Shot shot(float partial) {
        float t = t(partial);
        Minecraft mc = Minecraft.getInstance();
        if (t < 0 || mc.player == null) return null;
        Vec3[] cam = EruptionGeometry.camera(t);
        Vec3 look = cam[1].subtract(cam[0]);
        return new TempestCamera.Shot(mc.player.getEyePosition(partial), (float) (Mth.atan2(-look.x, look.z) * Mth.RAD_TO_DEG),
                (float) (-Mth.atan2(look.y, look.horizontalDistance()) * Mth.RAD_TO_DEG));
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (played < 0) return;
        if (mc.isPaused()) return;
        if (++played >= LENGTH) { stop(); return; }
        float t = played;
        // Nothing pops up over it.
        mc.getToasts().clear();
        // Sneak held a second skips it.
        if (mc.options.keyShift.isDown()) { if (++sneakHeld >= SKIP_HOLD) { stop(); return; } } else sneakHeld = 0;
        sounds(mc, (int) t);
    }

    @SubscribeEvent public static void left(ClientPlayerNetworkEvent.LoggingOut event) { stop(); }

    /**
     * Its sounds, from the game's own (no music: MUSIC HOOK, the user's own cue for the eruption, would start at tick 0):
     * the island groaning and the wave tearing loose, the rush across space, the strike, the eruption, the hum by Earth.
     */
    private static void sounds(Minecraft mc, int t) {
        for (int at = lastSound + 1; at <= t; at++) {
            switch (at) {
                case LEAVE + SWELL -> play(mc, SoundEvents.ENDER_DRAGON_GROWL, .5F, .45F);
                case LEAVE + LIFT -> { play(mc, SoundEvents.WARDEN_SONIC_BOOM, .9F, .55F); play(mc, SoundEvents.GENERIC_EXPLODE, .8F, .5F); }
                case CROSS + 2 -> play(mc, SoundEvents.ELYTRA_FLYING, .5F, .7F);
                case STRIKE + IMPACT -> {
                    play(mc, SoundEvents.LIGHTNING_BOLT_THUNDER, 1, .5F);
                    play(mc, SoundEvents.GENERIC_EXPLODE, 1, .4F);
                    play(mc, SoundEvents.BEACON_POWER_SELECT, .8F, .5F);
                }
                case ERUPT + BREAK -> { play(mc, SoundEvents.WARDEN_SONIC_BOOM, .8F, .45F); play(mc, SoundEvents.LIGHTNING_BOLT_IMPACT, .6F, .6F); }
                case EARTH + 8 -> play(mc, SoundEvents.BEACON_AMBIENT, .7F, .5F);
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

    private static void play(Minecraft mc, Holder<SoundEvent> sound, float volume, float pitch) { play(mc, sound.value(), volume, pitch); }

    /** Only its own sounds while it plays. */
    @SubscribeEvent public static void hush(PlaySoundEvent event) {
        if (event.getSound() == null || !playing()) return;
        if (OWN.contains(event.getOriginalSound())) return;
        event.setSound(null);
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

    /** The letterbox, the white over its start and the strike, the black between shots, and how to skip it. */
    @SubscribeEvent public static void bars(RenderGuiEvent.Post event) {
        float t = t(event.getPartialTick().getGameTimeDeltaPartialTick(true));
        if (t < 0) return;
        var g = event.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight(), bar = Math.round(h * .11F);
        float white = white(t);
        if (white > 0) {
            int alpha = Math.round(255 * com.jayptucker.heroesevolved.client.VisualComfort.flashAlpha(255) / 255F * Math.min(1, white));
            if (alpha > 0) g.fill(0, 0, w, h, alpha << 24 | 0xFFF7E4);
        }
        float black = black(t);
        if (black > 0) g.fill(0, 0, w, h, Math.round(255 * black) << 24);
        g.fill(0, 0, w, bar, 0xFF000000);
        g.fill(0, h - bar, w, h, 0xFF000000);
        // How to skip, faint in the lower bar after its first moments.
        float hint = Mth.clamp((t - 40) / 20, 0, 1) * (1 - Mth.clamp((t - (LENGTH - 60)) / 20, 0, 1));
        if (hint > 0) {
            int a = Math.max(8, Math.round(150 * hint));
            var font = Minecraft.getInstance().font;
            Component text = Component.translatable("hud.heroesevolved.flare.skip");
            g.drawString(font, text, w - font.width(text) - 10, h - bar / 2 - 4, a << 24 | 0xB0B0B0, false);
            if (sneakHeld > 0) {
                int fill = Math.round((font.width(text)) * Math.min(1, sneakHeld / (float) SKIP_HOLD));
                g.fill(w - font.width(text) - 10, h - bar / 2 + 6, w - font.width(text) - 10 + fill, h - bar / 2 + 7, a << 24 | 0xFFC94A);
            }
        }
    }
}
