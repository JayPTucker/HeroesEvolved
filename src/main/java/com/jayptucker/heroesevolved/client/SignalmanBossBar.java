package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.combat.BossBars;
import com.jayptucker.heroesevolved.signal.Aspect;
import com.jayptucker.heroesevolved.signal.SignalAct;
import com.jayptucker.heroesevolved.signal.SignalGeometry;
import com.jayptucker.heroesevolved.signal.SignalmanEntity;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * The Signalman's boss bar ({@link PaintedBossBar}, painted by tools/generate-signalman-bar.py): his arm, straight out, and over it the two
 * glasses of his lamp. The one that is before it is lit, so whether it is red is here to be read as well; and what hangs in the red and
 * hasn't got to him is marked off the end of what he has left, in the colour it lands in.
 */
final class SignalmanBossBar implements PaintedBossBar.Style {
    static final SignalmanBossBar STYLE = new SignalmanBossBar();
    private static final ResourceLocation FRAME = PaintedBossBar.texture("signalman_bar"), GLOW = PaintedBossBar.texture("signalman_bar_glow");
    /** One arm; both of them; the lamp cracked; and how much longer he can hold it, when that is all the bar shows. */
    private static final int[] PARTS = {0xFF6A44, 0xFF4030, 0xFF3FA6};
    private static final int HOLDS = 0xFFD890, RED = 0xFF3418, TEAL = 0x1FE0CC, OWED = 0xFF3FA6;
    /** The generator's numbers: the middles of the two glasses, and half their width. */
    private static final int RED_X = 114, TEAL_X = 142, Y = 13, R = 9;

    private SignalmanBossBar() {}

    private static boolean holds(SignalmanEntity him) { return him.act() == SignalAct.KNEELS || him.act() == SignalAct.LETS_GO; }

    @Override public ResourceLocation frame(BossBars.Look look) { return FRAME; }
    @Override public ResourceLocation glow(BossBars.Look look) { return GLOW; }
    @Override public int colour(BossBars.Look look, LerpingBossEvent boss) {
        SignalmanEntity him = SignalmanEntity.client();
        return him == null ? PARTS[0] : holds(him) ? HOLDS : PARTS[Mth.clamp(him.part() - 1, 0, 2)];
    }
    @Override public void channel(GuiGraphics g, int x, int y, BossBars.Look look) {
        SignalmanEntity him = SignalmanEntity.client();
        if (him != null && holds(him)) return;
        for (double at : new double[] {SignalGeometry.PART_TWO, SignalGeometry.PART_THREE}) {
            int px = x + PaintedBossBar.CHANNEL_X + (int) Math.round(PaintedBossBar.CHANNEL_W * at);
            g.fill(px, y + PaintedBossBar.CHANNEL_Y, px + 1, y + PaintedBossBar.CHANNEL_Y + PaintedBossBar.CHANNEL_H, 0xDDFFF0D0);
        }
    }
    @Override public void over(GuiGraphics g, int x, int y, BossBars.Look look, LerpingBossEvent boss, int colour, float pulse, float time) {
        SignalmanEntity him = SignalmanEntity.client();
        if (him == null) return;
        if (him.owed() > 0 && !holds(him)) {
            int end = Math.round(PaintedBossBar.CHANNEL_W * boss.getProgress()), from = Math.max(0, end - Math.max(1, Math.round(PaintedBossBar.CHANNEL_W * him.owed())));
            int a = (int) (255 * (.72F + .22F * Mth.sin(time * .5F)));
            for (int i = from; i < end; i++) {
                int px = x + PaintedBossBar.CHANNEL_X + i, cy = y + PaintedBossBar.CHANNEL_Y;
                for (int row = 0; row < PaintedBossBar.CHANNEL_H; row++) if ((i + row) % 4 < 2) g.fill(px, cy + row, px + 1, cy + row + 1, a << 24 | OWED);
            }
        }
        boolean red = him.says().any(), clear = him.says() == Aspect.CLEAR || him.says().split();
        double since = him.since(0);
        if (red) lit(g, x + RED_X, y + Y, RED, (float) SignalGeometry.smooth(SignalGeometry.GOES_UP - 4, SignalGeometry.GOES_UP, since), time);
        if (clear) lit(g, x + TEAL_X, y + Y, TEAL, (float) SignalGeometry.smooth(SignalGeometry.GOES_DOWN - 3, SignalGeometry.GOES_DOWN, since), time);
    }
    /** One glass with the lamp behind it. */
    private static void lit(GuiGraphics g, int cx, int cy, int colour, float k, float time) {
        if (k <= .02F) return;
        for (int ring = 0; ring < 7; ring++) {
            int r = R + 5 - ring * 2, a = (int) (255 * k * (ring < 3 ? .1F : .26F) * (.93F + .07F * Mth.sin(time * .9F))), c = ring < 5 ? colour : PaintedBossBar.mix(colour, 0xFFFFFF, .6F);
            if (r < 1) r = 1;
            for (int row = -r; row <= r; row++) {
                int half = (int) Math.sqrt(r * r - row * row);
                g.fill(cx - half, cy + row, cx + half + 1, cy + row + 1, a << 24 | c);
            }
        }
    }
}
