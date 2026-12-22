package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.combat.BossBars;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * The Navigator's boss bar ({@link PaintedBossBar}, painted by tools/generate-navigator-bar.py): a length of the Halcyon
 * Drift's hull, riveted and rusting, a copper coil wound at each end, and over the middle the compass she won't put down.
 * Its needle hunts, never at rest, and swings right round as a hit lands.
 */
final class NavigatorBossBar implements PaintedBossBar.Style {
    static final NavigatorBossBar STYLE = new NavigatorBossBar();
    private static final ResourceLocation FRAME = PaintedBossBar.texture("navigator_bar"), GLOW = PaintedBossBar.texture("navigator_bar_glow");
    /** The generator's numbers: the compass's middle and its needle's length. */
    private static final int X = 128, Y = 15;
    private static final float HAND = 7.4F;

    private NavigatorBossBar() {}

    @Override public ResourceLocation frame(BossBars.Look look) { return FRAME; }
    @Override public ResourceLocation glow(BossBars.Look look) { return GLOW; }
    /** The magnets' cold light, and once the hold has turned under her, the violet of what she has become. */
    @Override public int colour(BossBars.Look look, LerpingBossEvent boss) {
        return switch (boss.getColor()) { case PURPLE -> 0xC07BFF; case RED -> 0xFF5B4A; case YELLOW -> 0xFFD25A; default -> 0x4FDDE4; };
    }

    @Override public void over(GuiGraphics g, int x, int y, BossBars.Look look, LerpingBossEvent boss, int colour, float pulse, float time) {
        float health = Mth.clamp(boss.getProgress(), 0, 1);
        // The less there is left of her, the wider it hunts.
        float a = (1 - health) * Mth.TWO_PI * 2 + Mth.sin(time * .11F) * (.25F + .9F * (1 - health)) + Mth.sin(time * .37F) * .12F;
        float dx = Mth.sin(a), dy = -Mth.cos(a);
        for (int i = -10; i <= 15; i++) {
            float r = HAND * i / 15F;
            int px = Math.round(x + X + dx * r), py = Math.round(y + Y + dy * r);
            g.fill(px, py, px + 1, py + 1, i < 0 ? 0xFF3A424C : i > 11 ? 0xFFFF9A78 : 0xFFD83A2C);
        }
        g.fill(x + X - 1, y + Y - 1, x + X + 1, y + Y + 1, 0xFFFFE7A8);
    }
}
