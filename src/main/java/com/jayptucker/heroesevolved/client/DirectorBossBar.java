package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.combat.BossBars;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;

/**
 * The Director's boss bar ({@link PaintedBossBar}, painted by tools/generate-director.py): a slate rule between shutters
 * under a half-risen sun cut by the noon line. Its light goes from gold through orange to white as his phases turn, and
 * the noon line stands where each of them does.
 */
final class DirectorBossBar implements PaintedBossBar.Style {
    static final DirectorBossBar STYLE = new DirectorBossBar();
    private static final ResourceLocation FRAME = PaintedBossBar.texture("director_bar"), GLOW = PaintedBossBar.texture("director_bar_glow");
    private static final int[] PHASES = {0xFFBE54, 0xFF8A2A, 0xFFF3D0};

    private DirectorBossBar() {}

    @Override public ResourceLocation frame(BossBars.Look look) { return FRAME; }
    @Override public ResourceLocation glow(BossBars.Look look) { return GLOW; }
    @Override public int colour(BossBars.Look look, LerpingBossEvent boss) {
        String key = boss.getName().getContents() instanceof TranslatableContents t ? t.getKey() : "";
        return PHASES[Math.clamp(key.isEmpty() ? 0 : key.charAt(key.length() - 1) - '1', 0, 2)];
    }
    @Override public void channel(GuiGraphics g, int x, int y, BossBars.Look look) {
        for (float at : new float[] {com.jayptucker.heroesevolved.turning.NoonGeometry.PHASE_TWO, com.jayptucker.heroesevolved.turning.NoonGeometry.PHASE_THREE}) {
            int px = x + PaintedBossBar.CHANNEL_X + Math.round(PaintedBossBar.CHANNEL_W * at);
            g.fill(px, y + PaintedBossBar.CHANNEL_Y, px + 1, y + PaintedBossBar.CHANNEL_Y + PaintedBossBar.CHANNEL_H, 0xDDFFFBEF);
        }
    }
}
