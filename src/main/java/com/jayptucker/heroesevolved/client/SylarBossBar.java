package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.combat.BossBars;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Sylar's own boss bars ({@link PaintedBossBar}), from his idea, he sees how it works (painted by
 * tools/generate-sylar-bar.py): the works of a watch, a brass movement plate with rack teeth, a wheel seated at each
 * end and a pocket watch over the middle between two smaller wheels. Its hour marks and jewels burn in the phase's
 * colour, and its second hand ticks; each phase seats with a flash, as his moves land when the last part seats. One
 * look serves his Collection (the name keeps the cases still standing) and the frozen city. In the End, after the
 * Seal's light is his, the watch holds the Seal's star, its three orbit rings turn round the case with a spark on each,
 * and violet cracks run through the brass.
 */
final class SylarBossBar implements PaintedBossBar.Style {
    static final SylarBossBar STYLE = new SylarBossBar();
    private static final ResourceLocation FRAME = PaintedBossBar.texture("sylar_bar"), GLOW = PaintedBossBar.texture("sylar_bar_glow"),
            END_FRAME = PaintedBossBar.texture("sylar_bar_inheritance"), END_GLOW = PaintedBossBar.texture("sylar_bar_inheritance_glow");
    /** The generator's numbers: the watch's centre, the second hand's length, the Inheritance's rings round the case. */
    private static final int WATCH_X = 128, WATCH_Y = 16;
    private static final float HAND = 7.2F, TAIL = 2.2F;
    private static final float[][] RINGS = {{19, 5, .42F}, {19, 5, -.42F}, {27, 3.5F, 0}};

    private SylarBossBar() {}

    @Override public ResourceLocation frame(BossBars.Look look) { return look == BossBars.Look.SYLAR_INHERITANCE ? END_FRAME : FRAME; }
    @Override public ResourceLocation glow(BossBars.Look look) { return look == BossBars.Look.SYLAR_INHERITANCE ? END_GLOW : GLOW; }

    @Override public int colour(BossBars.Look look, LerpingBossEvent boss) {
        if (look == BossBars.Look.SYLAR_INHERITANCE)
            // Leaning violet: the Seal's light he carries, then a dangerous coral at the last.
            return switch (boss.getColor()) { case BLUE -> 0x7FB0FF; case RED -> 0xFF8F87; case WHITE -> 0xF0F2DC; default -> 0xA78AF2; };
        // His telekinesis's violet, the red of the hall gone dark, the Masterwork's gold.
        return switch (boss.getColor()) { case RED -> 0xFF5B4A; case YELLOW -> 0xFFC94A; case WHITE -> 0xFFF6E0; case BLUE -> 0x7FB0FF; default -> 0xB9A6FF; };
    }

    @Override public void over(GuiGraphics g, int x, int y, BossBars.Look look, LerpingBossEvent boss, int colour, float pulse, float time) {
        if (look == BossBars.Look.SYLAR_INHERITANCE) {
            PaintedBossBar.sparks(g, x + WATCH_X, y + WATCH_Y + 1, RINGS, colour, time);
            return;
        }
        // The second hand, a tick a second.
        float a = (float) Math.floor(time / 20) % 60 / 60F * Mth.TWO_PI;
        float dx = Mth.sin(a), dy = -Mth.cos(a);
        int hand = 0xFF000000 | PaintedBossBar.mix(colour, 0xFFFFFF, .35F);
        int steps = Math.round((HAND + TAIL) * 2);
        for (int i = 0; i <= steps; i++) {
            float r = -TAIL + (HAND + TAIL) * i / steps;
            int px = Math.round(x + WATCH_X + dx * r), py = Math.round(y + WATCH_Y + dy * r);
            g.fill(px, py, px + 1, py + 1, hand);
        }
    }
}
