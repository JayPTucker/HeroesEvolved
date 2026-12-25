package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.flare.FlareGeometry;
import com.jayptucker.heroesevolved.flare.StrikeGeometry;
import com.jayptucker.heroesevolved.network.ClientCameraShakeState;
import com.jayptucker.heroesevolved.network.SunStrikePayload;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import com.jayptucker.heroesevolved.sounds.ModSounds;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/**
 * The sun being struck, on every screen in the new world ({@link StrikeGeometry}): what the sky's own questions are answered with while
 * it lasts ({@link FlareClient#shown}), what is heard, and the ground shaking under whoever isn't in a film of it (a film's own lens does
 * that). {@code render/StrikeSky} draws the light. Until the blow the sun is whole, whatever this world's own looks like: a showing of it
 * begins as it was.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class StrikeClient {
    private static boolean on;
    private static long bang;
    private static int heard;

    private StrikeClient() {}

    public static void told(SunStrikePayload p) {
        on = p.on();
        bang = p.bang();
        // Whoever comes in half way through doesn't hear all of it at once.
        heard = on ? Math.max(-1, (int) FilmClock.since(bang, 0)) : 0;
    }

    /** Whether it is on, or about to be, over this client. */
    public static boolean on() {
        var level = Minecraft.getInstance().level;
        return on && level != null && level.dimension() == NewWorld.WORLD;
    }

    /** Ticks since the bang (less than none before it); -1000 with none on. */
    public static float t(float partial) { return on() ? FilmClock.since(bang, Minecraft.getInstance().isPaused() ? 0 : partial) : -1000; }

    /** How far along the flare the sun looks, given what it would look like afterwards; -1 for a whole one. */
    static float shown(float after, float partial) {
        float t = t(partial);
        return t < StrikeGeometry.HIT ? -1 : Mth.lerp(StrikeGeometry.turned(t), 0, Math.max(after, FlareGeometry.WAITING));
    }

    /** How far its wound stands open, and how big the wave out of it is, for as they are once it is over. */
    public static float open(float partial) { return on() ? StrikeGeometry.open(t(partial)) : 1; }
    public static float wave(float partial) { return on() ? StrikeGeometry.wave(t(partial)) : 1; }
    static float flash(float partial) { return on() ? StrikeGeometry.flash(t(partial)) * (VisualComfort.reduceFlashing() ? .4F : 1) : 0; }

    /** The day beside a light like that: darker, and a deeper blue. */
    static Vec3 sky(Vec3 was, float partial) {
        float day = on() ? StrikeGeometry.day(t(partial)) : 1;
        return day >= .999F ? was : new Vec3(was.x * day * day, was.y * day, was.z * (.35 + .65 * day));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!on() || mc.isPaused()) return;
        int now = (int) Math.floor(t(0));
        for (int at = heard + 1; at <= now; at++) at(mc, at);
        heard = Math.max(heard, now);
        if (now > StrikeGeometry.LENGTH) on = false;
    }

    private static void at(Minecraft mc, int t) {
        boolean film = com.jayptucker.heroesevolved.client.effects.intro.MomentFilm.playing();
        switch (t) {
            case 0 -> { play(mc, ModSounds.SUN_BANG.get()); if (!film) shake(1.5F, 22); }
            case StrikeGeometry.HIT -> { play(mc, ModSounds.SUN_STRUCK.get()); if (!film) shake(.7F, 26); }
            case StrikeGeometry.QUAKE -> { play(mc, ModSounds.SUN_QUAKE.get()); if (!film) shake(1.8F, StrikeGeometry.SHAKES); }
            default -> {}
        }
    }
    private static void play(Minecraft mc, SoundEvent sound) { mc.getSoundManager().play(SimpleSoundInstance.forUI(sound, 1, 1)); }
    private static void shake(float hard, int ticks) { ClientCameraShakeState.start(hard, ticks); }

    /** The blow's light on everything, warm and never a grey sheet: for whoever could see the sky it came from. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void light(RenderGuiEvent.Post event) {
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true), t = t(partial);
        Minecraft mc = Minecraft.getInstance();
        if (t < StrikeGeometry.HIT || t > StrikeGeometry.HIT + 40 || mc.level == null || !mc.level.canSeeSky(mc.gameRenderer.getMainCamera().getBlockPosition())) return;
        int a = Math.round(120 * flash(partial) * StrikeGeometry.flash(t));
        if (a > 2) event.getGuiGraphics().fill(0, 0, event.getGuiGraphics().guiWidth(), event.getGuiGraphics().guiHeight(), a << 24 | 0xFFC06A);
    }

    @SubscribeEvent public static void left(ClientPlayerNetworkEvent.LoggingOut event) { on = false; }
}
