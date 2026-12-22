package com.jayptucker.heroesevolved.client.hole;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.VisualComfort;
import com.jayptucker.heroesevolved.client.effects.TempestCamera;
import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

import static com.jayptucker.heroesevolved.endgame.hole.DriftGeometry.*;

/**
 * Adrift in space on this client, between Sylar's death and the fall into the new world ({@link HeldClient};
 * endgame/hole/DriftGeometry), and wherever else the sun's being struck is shown (network/EruptionPayload, after which it
 * gives you your own world back): its clock, your eyes (at your own eye, so nothing unloads, turned and rolled as you
 * float), the black it comes out of and the white it ends in, and its sounds: next to nothing, your own heart, the powers
 * tearing past and the sun struck, then space breaking and the pull. The stage is {@code setpiece/DriftArt}, your hands {@code client/hole/FloatingArms}. Its clock is
 * this client's own ticks. Hold Sneak for a second to skip it, as any film.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class DriftFilm {
    private static final net.minecraft.resources.ResourceLocation VIGNETTE = net.minecraft.resources.ResourceLocation.withDefaultNamespace("textures/misc/vignette.png");
    /** Coming back out of the light, for someone only shown it, takes this long. */
    private static final int BACK = 24;
    private static int played = -1, sneakHeld, back;
    private static final Set<SoundInstance> OWN = Collections.newSetFromMap(new IdentityHashMap<>());

    private DriftFilm() {}

    public static void start(int into) {
        if (Minecraft.getInstance().level == null) return;
        for (SoundInstance s : OWN) Minecraft.getInstance().getSoundManager().stop(s);
        OWN.clear();
        back = 0;
        played = into;
        sneakHeld = 0;
        // MUSIC HOOK (the user's own cue): adrift; PASS, the powers go by; HIT, the sun struck; OPEN, the rift.
        play(new Loop(SoundEvents.BEACON_AMBIENT, Loop.HUM));
        play(new Loop(SoundEvents.BEACON_AMBIENT, Loop.BEAM));
        play(new Loop(SoundEvents.ELYTRA_FLYING, Loop.WIND));
        HeroesEvolved.LOGGER.info("Adrift");
    }

    /** Ticks into it, or -1 when it isn't playing. */
    public static float t(float partial) {
        if (played < 0) return -1;
        return Math.min(LENGTH, played + (Minecraft.getInstance().isPaused() ? 0 : partial));
    }

    public static boolean playing() { return played >= 0; }

    /** Over (played out, skipped, or the world left). */
    public static void stop() {
        played = -1;
        sneakHeld = 0;
        Minecraft mc = Minecraft.getInstance();
        for (SoundInstance s : OWN) mc.getSoundManager().stop(s);
        OWN.clear();
    }

    public static TempestCamera.Shot shot(float partial) {
        float t = t(partial);
        Minecraft mc = Minecraft.getInstance();
        if (t < 0 || mc.player == null) return null;
        float[] look = look(t);
        float shake = shake(t);
        return new TempestCamera.Shot(mc.player.getEyePosition(partial), look[0] + shake * Mth.sin(t * 2.7F), look[1] + shake * .8F * Mth.sin(t * 3.3F + 1));
    }

    /** How hard they are shaken, in degrees: the powers going by, the sun struck, space bursting at their back. */
    private static float shake(float t) {
        float by = t < PASS - 5 ? 0 : t < PASS ? (t - PASS + 5) / 5 : (float) Math.exp((PASS - t) / 11);
        return VisualComfort.shakeScale() * (1.7F * by + (t < HIT ? 0 : .8F * (float) Math.exp((HIT - t) / 9)) + (t < OPEN ? 0 : 2 * (float) Math.exp((OPEN - t) / 10)));
    }

    @SubscribeEvent public static void roll(ViewportEvent.ComputeCameraAngles event) {
        float t = t((float) event.getPartialTick());
        if (t >= 0) event.setRoll(look(t)[2] + shake(t) * .7F * Mth.sin(t * 2.1F + 2));
    }

    @SubscribeEvent public static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) return;
        if (back > 0) back--;
        if (played < 0) return;
        if (++played >= LENGTH) {
            stop();
            // Out of the light again, for whoever was only shown it.
            if (!HeldClient.held()) back = BACK;
            return;
        }
        mc.getToasts().clear();
        if (mc.options.keyShift.isDown()) { if (++sneakHeld >= SKIP_HOLD) { stop(); return; } } else sneakHeld = 0;
        if (played < PASS - 8 && played % 26 == 20) one(SoundEvents.WARDEN_HEARTBEAT, .55F, .8F);
        switch (played) {
            case PASS - 5 -> one(SoundEvents.TRIDENT_RIPTIDE_3.value(), 1, .55F);
            case PASS -> {
                one(SoundEvents.WARDEN_SONIC_BOOM, .9F, .75F);
                one(SoundEvents.BEACON_ACTIVATE, .9F, .7F);
            }
            case HIT -> {
                one(SoundEvents.LIGHTNING_BOLT_THUNDER, 1, .5F);
                one(SoundEvents.GENERIC_EXPLODE.value(), 1, .4F);
                one(SoundEvents.BEACON_POWER_SELECT, .8F, .5F);
            }
            case HIT + 6 -> one(SoundEvents.WARDEN_SONIC_BOOM, .6F, .45F);
            case CRACK, CRACK_2, CRACK_3 -> {
                float hard = played == CRACK ? .6F : played == CRACK_2 ? .8F : 1;
                one(SoundEvents.GLASS_BREAK, hard, .5F);
                one(SoundEvents.AMETHYST_CLUSTER_BREAK, hard, .5F);
            }
            case OPEN -> {
                one(SoundEvents.GLASS_BREAK, 1, .4F);
                one(SoundEvents.WARDEN_SONIC_BOOM, .7F, .6F);
                one(SoundEvents.BEACON_POWER_SELECT, .8F, .6F);
            }
            default -> { }
        }
    }

    private static void one(SoundEvent sound, float volume, float pitch) { play(SimpleSoundInstance.forUI(sound, pitch, volume)); }

    private static void play(SoundInstance s) {
        OWN.add(s);
        Minecraft.getInstance().getSoundManager().play(s);
    }

    /** Space's own hum, dying as it opens; the powers streaming by; or the wind through the rift, rising as it pulls. */
    private static final class Loop extends AbstractTickableSoundInstance {
        static final int HUM = 0, BEAM = 1, WIND = 2;
        private final int kind;

        Loop(SoundEvent sound, int kind) {
            super(sound, SoundSource.MASTER, SoundInstance.createUnseededRandom());
            this.kind = kind;
            looping = relative = true;
            attenuation = Attenuation.NONE;
            volume = .01F;
            pitch = .5F;
        }

        @Override public void tick() {
            if (!playing()) { stop(); return; }
            float t = t(0), pull = pulled(t);
            float by = smooth(PASS - 6, PASS, t) * (1 - .55F * smooth(PASS + 4, LAST, t)) * (1 - smooth(LAST, HIT + LAST - PASS, t));
            volume = Math.max(.001F, switch (kind) {
                case WIND -> (t < OPEN ? .1F * cracked(t) + .5F * by : .35F) + .6F * pull;
                case BEAM -> .9F * by;
                default -> .4F * Mth.clamp(t / FADE, 0, 1) * (1 - pull);
            });
            pitch = kind == WIND ? .55F + .5F * Math.max(pull, by) : kind == BEAM ? 1.7F - .5F * smooth(PASS, HIT, t) : .5F;
        }

        @Override public boolean canStartSilent() { return true; }
    }

    /** Only its own sounds while it plays. */
    @SubscribeEvent public static void hush(PlaySoundEvent event) {
        if (event.getSound() != null && playing() && !OWN.contains(event.getOriginalSound())) event.setSound(null);
    }

    @SubscribeEvent public static void movement(MovementInputUpdateEvent event) {
        if (!playing()) return;
        event.getInput().forwardImpulse = 0;
        event.getInput().leftImpulse = 0;
        event.getInput().jumping = false;
        event.getInput().shiftKeyDown = false;
    }

    @SubscribeEvent public static void hand(net.neoforged.neoforge.client.event.RenderHandEvent event) { if (playing()) event.setCanceled(true); }

    @SubscribeEvent public static void hud(RenderGuiLayerEvent.Pre event) { if (playing()) event.setCanceled(true); }

    /** Out of the black; the flash as space bursts, and the light taking everything. No bars: these are your own eyes. */
    @SubscribeEvent public static void over(RenderGuiEvent.Post event) {
        float t = t(event.getPartialTick().getGameTimeDeltaPartialTick(true));
        var g = event.getGuiGraphics();
        if (t < 0) {
            if (back > 0) g.fill(0, 0, g.guiWidth(), g.guiHeight(), Math.round(255 * back / (float) BACK) << 24 | HeldClient.LIGHT);
            return;
        }
        float black = 1 - Mth.clamp((t - 2) / FADE, 0, 1);
        if (black > 0) g.fill(0, 0, g.guiWidth(), g.guiHeight(), Math.round(255 * black) << 24);
        float comfort = VisualComfort.flashAlpha(255) / 255F;
        float flash = (t < OPEN ? 0 : .6F * (1 - Mth.clamp((t - OPEN) / 5, 0, 1))) * comfort;
        // The sun struck: warm light on everything, never a grey sheet.
        float struck = t < HIT ? 0 : .34F * (1 - Mth.clamp((t - HIT) / 7, 0, 1)) * comfort;
        if (struck > 0) g.fill(0, 0, g.guiWidth(), g.guiHeight(), Math.round(255 * struck) << 24 | 0xFFB24A);
        behind(g, smooth(OPEN - 1, OPEN + 2, t) * (1 - smooth(SWING + 5, SWUNG, t)));
        float light = Mth.clamp((t - WHITE + 14) / 14, 0, 1);
        float white = Math.max(flash, light * light);
        if (white > 0) g.fill(0, 0, g.guiWidth(), g.guiHeight(), Math.round(255 * white) << 24 | HeldClient.LIGHT);
    }

    /** Its light coming round them from behind, on every edge of what they see: vanilla's own vignette, lit instead of darkened. */
    private static void behind(net.minecraft.client.gui.GuiGraphics g, float light) {
        if (light <= 0) return;
        int w = g.guiWidth(), h = g.guiHeight();
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE_MINUS_SRC_COLOR);
        g.setColor(light, .97F * light, .9F * light, 1);
        for (int i = 0; i < 2; i++) g.blit(VIGNETTE, 0, 0, -90, 0, 0, w, h, w, h);
        g.setColor(1, 1, 1, 1);
        RenderSystem.defaultBlendFunc();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
    }

    @SubscribeEvent public static void left(ClientPlayerNetworkEvent.LoggingOut event) { stop(); back = 0; }
}
