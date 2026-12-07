package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.effects.SceneCopy;
import com.jayptucker.heroesevolved.formula.ShantiService;
import com.jayptucker.heroesevolved.gui.ScreenTintOverlay;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/**
 * The Shanti strain from inside ({@code formula/ShantiService}), read from the local player's own effect.
 *
 * <p>The stamina bar rots ({@link #corrupt}, from {@code EnergyHudOverlay}): dead cells flicker in the fill from the
 * first fever, a bruise creeps back from its end and the bar twitches once the strain reaches the eyes, and a silenced
 * power's bar goes grey and cracked. The eyes strain ({@link #eyes}): every few seconds the view swims, doubles and
 * softens, with a dark rim round it, worse once the power is silenced.
 */
@EventBusSubscriber(modid = HeroesEvolved.MOD_ID, value = Dist.CLIENT)
public final class ShantiView {
    /** The strain's colours: the bruise, its dark veins, and a sick green fleck. */
    private static final int BRUISE = 0xFF3B2147, VEIN = 0xFF150A1A, FLECK = 0xFFA9C46A;
    /** How long between strain episodes, and how long one lasts, in ticks. */
    private static final float CYCLE = 220, EPISODE = 80;

    private ShantiView() {}

    /** 0 well, 1 fever (or carrying it), 2 strain, 3 silenced. */
    public static int stage() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player == null ? 0 : ShantiService.shown(mc.player);
    }

    /** How far the bar twitches sideways this frame, in GUI pixels. */
    public static int jitter(float clock) {
        int stage = stage();
        if (stage < 2) return 0;
        int frame = (int) (clock / 2);
        int roll = hash(frame, 91);
        return roll % (stage == 3 ? 5 : 9) == 0 ? (roll >> 4) % 2 == 0 ? -1 - stage / 3 : 1 + stage / 3 : 0;
    }

    /** Rots the bar drawn at ({@code x}, {@code y}), {@code w} by {@code h}, whose fill is {@code fill} pixels long. */
    public static void corrupt(GuiGraphics g, int x, int y, int w, int h, int fill, float clock) {
        int stage = stage();
        if (stage == 0) return;
        if (stage == 3) {
            // Silenced: grey, still, cracked through.
            g.fill(x, y, x + w, y + h, 0xC0302A33);
            for (int c = 0; c < 6; c++) {
                int cx = x + 6 + c * (w - 12) / 5 + (hash(c, 7) % 5) - 2;
                for (int dy = 0; dy < h; dy++) g.fill(cx + ((dy + c) % 3 == 0 ? 1 : 0), y + dy, cx + 1 + ((dy + c) % 3 == 0 ? 1 : 0), y + dy + 1, 0xE0150A1A);
            }
        }
        // A bruise creeping back from the end of the fill, breathing.
        if (fill > 2) {
            float breath = .8F + .2F * Mth.sin(clock * .12F);
            int creep = Math.min(fill, Math.round(w * (stage == 1 ? .14F : stage == 2 ? .26F : .4F) * breath));
            for (int i = 0; i < creep; i++) {
                float a = (1 - i / (float) creep) * (stage == 1 ? .6F : stage == 2 ? .8F : .5F);
                g.fill(x + fill - 1 - i, y, x + fill - i, y + h, argb(a, BRUISE));
            }
        }
        // Dead cells flickering in and out, more as it worsens; a fleck of green in some.
        int frame = (int) (clock / (stage == 1 ? 6 : 3));
        int cells = stage == 1 ? 6 : stage == 2 ? 9 : 10;
        for (int i = 0; i < cells; i++) {
            int roll = hash(frame, i);
            int cx = x + roll % w, cw = 1 + (roll >> 8) % 3, cy = y + (roll >> 12) % h, ch = 2 + (roll >> 16) % Math.max(1, h - 1);
            boolean onFill = cx - x < fill;
            g.fill(cx, cy, Math.min(x + w, cx + cw), Math.min(y + h, cy + ch), onFill ? 0xE0150A1A : 0x60A0A0A0);
            if (onFill && (roll >> 20) % 4 == 0) g.fill(cx, cy, cx + 1, cy + 1, FLECK);
        }
        // Now and then a torn line across it.
        if (stage >= 2 && hash(frame, 77) % 4 == 0) {
            int ty = y + 1 + hash(frame, 78) % Math.max(1, h - 2), tx = x + hash(frame, 79) % (w / 2);
            g.fill(tx, ty, tx + w / 3, ty + 1, 0xA0A9C46A);
        }
    }

    /**
     * Strained eyes, drawn over the world before the HUD: every few seconds the view doubles and drifts, softens at its
     * worst, and the rim of sight darkens. Even when something hides the HUD, the eyes still strain.
     */
    @SubscribeEvent(priority = EventPriority.HIGH, receiveCanceled = true)
    public static void eyes(RenderGuiEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        int stage = stage();
        if (mc.player == null || stage < 2 || DazeView.active()) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(true);
        float k = strain(mc.player.tickCount + partial, stage);
        GuiGraphics g = event.getGuiGraphics();
        int w = g.guiWidth(), h = g.guiHeight();
        // The rim of sight, always a little dark while strained, darker in an episode.
        ScreenTintOverlay.drawVignette(g, 0x0C0610, Math.round(35 + 55 * k + (stage == 3 ? 25 : 0)));
        if (k <= .02F) return;
        int blur = k > .55F ? (stage == 3 ? 2 : 1) : 0;
        if (blur > 0) {
            var option = mc.options.menuBackgroundBlurriness();
            int was = option.get();
            try {
                option.set(blur);
                mc.gameRenderer.processBlurEffect(partial);
            } finally {
                option.set(was);
            }
            mc.getMainRenderTarget().bindWrite(false);
        }
        int texture = SceneCopy.take();
        if (texture >= 0) {
            float t = mc.player.tickCount + partial;
            float drift = (.006F + .014F * k) * w;
            float dx = Mth.sin(t * .045F) * drift, dy = Mth.cos(t * .031F) * drift * .3F;
            SonicDazeClient.ghost(g, texture, w, h, dx, dy, .82F, .9F, .78F, .1F + .16F * k);
        }
    }

    /** How hard the eyes strain now, 0 to 1: an episode every few seconds, and a constant ache once silenced. */
    public static float strain(float t, int stage) {
        float phase = (t % CYCLE) / EPISODE;
        float episode = phase < 1 ? Mth.sin(phase * Mth.PI) : 0;
        return Mth.clamp(stage == 3 ? .25F + .75F * episode : episode * .85F, 0, 1);
    }

    private static int hash(int a, int b) {
        int h = a * 0x9E3779B1 + b * 0x85EBCA77;
        h ^= h >>> 15; h *= 0x2C1B3C6D; h ^= h >>> 12;
        return h & 0x7FFFFFFF;
    }

    private static int argb(float alpha, int rgb) { return Math.round(Mth.clamp(alpha, 0, 1) * 255) << 24 | (rgb & 0xFFFFFF); }
}
