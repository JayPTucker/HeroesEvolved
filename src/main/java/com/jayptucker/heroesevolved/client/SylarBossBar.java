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

    /** Half the strip's length, and where it lies under the bar. */
    private static final int STANCE_HALF = 74, STANCE_Y = 41;
    private static float stance, broke = -1000;

    /**
     * His guard, in the frozen city and in the End (combat/duel/Duel): a thin strip under the plate that fills from the
     * middle both ways as it wears down, reddens near the end, and flashes white and empties as it breaks. Nothing shows
     * while it is whole.
     */
    private static void stance(GuiGraphics g, int x, int y, float time, float now, int brass, int mark) {
        if (now >= 1 && stance < 1) broke = time;
        stance = now >= 1 ? 1 : stance + Mth.clamp(now - stance, -0.02F, 0.06F);
        float flash = 1 - Mth.clamp((time - broke) / 14, 0, 1);
        if (stance < 0.02F && flash <= 0) return;
        int cx = x + WATCH_X, top = y + STANCE_Y, half = Math.round(STANCE_HALF * Mth.clamp(stance, 0, 1));
        g.fill(cx - STANCE_HALF - 1, top - 1, cx + STANCE_HALF + 1, top + 3, 0xA0100C06);
        int col = PaintedBossBar.mix(PaintedBossBar.mix(brass, 0xFF4A32, Mth.clamp((stance - 0.55F) / 0.4F, 0, 1)), 0xFFFFFF, flash);
        g.fill(cx - half, top, cx + half, top + 2, 0xFF000000 | col);
        g.fill(cx - half, top, cx + half, top + 1, 0xFF000000 | PaintedBossBar.mix(col, 0xFFFFFF, 0.35F));
        g.fill(cx - 1, top - 1, cx + 1, top + 3, mark);
    }

    /** How near he is to being dragged out of the sky, or his cocoon to breaking: pale, and over the guard, while either lasts. */
    private static void wear(GuiGraphics g, int x, int y, com.jayptucker.heroesevolved.endgame.InheritanceView duel) {
        if (!duel.has(com.jayptucker.heroesevolved.endgame.InheritanceView.ALOFT) && !duel.has(com.jayptucker.heroesevolved.endgame.InheritanceView.COCOONED)) return;
        int left = x + WATCH_X - STANCE_HALF, top = y + STANCE_Y + 5, long_ = Math.round(STANCE_HALF * 2 * Mth.clamp(duel.wear(), 0, 1));
        g.fill(left - 1, top - 1, left + STANCE_HALF * 2 + 1, top + 3, 0xA00B0714);
        g.fill(left, top, left + long_, top + 2, 0xFFE9DCFF);
        for (int i = 1; i < 8; i++) g.fill(left + i * STANCE_HALF / 4, top, left + i * STANCE_HALF / 4 + 1, top + 2, 0xC00B0714);
    }

    @Override public void over(GuiGraphics g, int x, int y, BossBars.Look look, LerpingBossEvent boss, int colour, float pulse, float time) {
        if (look == BossBars.Look.SYLAR_INHERITANCE) {
            PaintedBossBar.sparks(g, x + WATCH_X, y + WATCH_Y + 1, RINGS, colour, time);
            var view = com.jayptucker.heroesevolved.endgame.EndClientState.view();
            boolean fights = view.stage() == com.jayptucker.heroesevolved.endgame.EndBattle.SYLAR;
            var level = net.minecraft.client.Minecraft.getInstance().level;
            var him = level != null && fights && level.getEntity(view.boss()) instanceof com.jayptucker.heroesevolved.story.sylar.SylarEntity s ? s : null;
            stance(g, x, y, time, him == null ? 0 : him.stance(), 0xA67BFF, 0xFFE9DCFF);
            if (fights) wear(g, x, y, view.duel());
            return;
        }
        com.jayptucker.heroesevolved.story.sylar.SylarEntity city = com.jayptucker.heroesevolved.story.sylar.SylarEntity.inCity();
        stance(g, x, y, time, city == null ? 0 : city.stance(), 0xD9A94E, 0xFFFFE7A8);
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
