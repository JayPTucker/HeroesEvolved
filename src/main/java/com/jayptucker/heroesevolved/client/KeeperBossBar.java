package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.combat.BossBars;
import com.jayptucker.heroesevolved.keeper.KeeperEntity;
import com.jayptucker.heroesevolved.keeper.KeeperGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * The lighthouse keeper's boss bar ({@link PaintedBossBar}, painted by tools/generate-keeper-bar.py): his pole laid down, and the lamp over the
 * middle of it. The lamp is his eye, so it shines here as far as it is turned to whoever reads this: full on, and he has them.
 */
final class KeeperBossBar implements PaintedBossBar.Style {
    static final KeeperBossBar STYLE = new KeeperBossBar();
    private static final ResourceLocation FRAME = PaintedBossBar.texture("keeper_bar"), GLOW = PaintedBossBar.texture("keeper_bar_glow");
    /** The lamp; with it in his arm; and with it out, and nothing but a hand on the wall. */
    private static final int[] PARTS = {0xFFD678, 0xFFA24E, 0x8E9CC8};
    /** The generator's numbers: the lamp's middle, half its width at the belly and half its height. */
    private static final int X = 128, Y = 14, WIDE = 11, HIGH = 13;

    private KeeperBossBar() {}

    @Override public ResourceLocation frame(BossBars.Look look) { return FRAME; }
    @Override public ResourceLocation glow(BossBars.Look look) { return GLOW; }
    @Override public int colour(BossBars.Look look, LerpingBossEvent boss) { KeeperEntity him = KeeperEntity.client(); return PARTS[him == null ? 0 : Mth.clamp(him.part() - 1, 0, 2)]; }
    @Override public void channel(GuiGraphics g, int x, int y, BossBars.Look look) {
        for (double at : new double[] {KeeperGeometry.PART_TWO, KeeperGeometry.PART_THREE}) {
            int px = x + PaintedBossBar.CHANNEL_X + (int) Math.round(PaintedBossBar.CHANNEL_W * at);
            g.fill(px, y + PaintedBossBar.CHANNEL_Y, px + 1, y + PaintedBossBar.CHANNEL_Y + PaintedBossBar.CHANNEL_H, 0xDDFFF0D0);
        }
    }
    @Override public void over(GuiGraphics g, int x, int y, BossBars.Look look, LerpingBossEvent boss, int colour, float pulse, float time) {
        KeeperEntity him = KeeperEntity.client();
        var me = Minecraft.getInstance().player;
        if (him == null || me == null) return;
        KeeperGeometry.Light light = him.light(0);
        float power = (float) Mth.clamp(light.power(), 0, 1), off = (float) (light.off(me.position()) / Math.max(.05, light.half())), on = power * (float) Math.exp(-Math.pow(Math.max(0, off - .8), 2) * .35);
        if (power <= .02F) return;
        int warm = PaintedBossBar.mix(PARTS[0], 0xFFFFFF, .25F + .6F * on), cx = x + X, cy = y + Y;
        for (int row = -HIGH + 1; row < HIGH; row++) {
            float k = row / (float) HIGH, half = WIDE * (1 - .36F * k * k) - 1;
            // (It is lit from its heart: most in the middle, and through the wires round it.)
            for (int step = 0; step < 4; step++) {
                int w = Math.round(half * (1 - step * .24F));
                int a = (int) (255 * (.09F * power + .3F * on) * (1 - .5F * Math.abs(k)));
                if (a > 0 && w > 0) g.fill(cx - w, cy + row, cx + w + 1, cy + row + 1, a << 24 | warm);
            }
        }
        // It has found you.
        if (on > .5F) {
            float k = (on - .5F) * 2;
            for (int i = 0; i < 34; i++) {
                int a = (int) (150 * k * (1 - i / 34F) * (1 - i / 34F) * (.9F + .1F * Mth.sin(time * 1.3F)));
                if (a < 4) continue;
                int c = a << 24 | warm;
                g.fill(cx + WIDE + i, cy, cx + WIDE + i + 1, cy + 1, c);
                g.fill(cx - WIDE - i, cy, cx - WIDE - i + 1, cy + 1, c);
            }
        }
    }
}
