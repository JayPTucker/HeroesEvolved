package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.combat.BossBars;
import com.jayptucker.heroesevolved.guynorman.GuyBlade;
import com.jayptucker.heroesevolved.guynorman.GuyEntity;
import com.jayptucker.heroesevolved.guynorman.GuyGeometry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;

/**
 * Guynorman's boss bar ({@link PaintedBossBar}, painted by tools/generate-guynorman-bar.py): his arm laid down, what is left of him
 * burning in the split. The five blades stand out of it: the one that is lit in him is lit here, and one he has lost is a stump.
 */
final class GuynormanBossBar implements PaintedBossBar.Style {
    static final GuynormanBossBar STYLE = new GuynormanBossBar();
    private static final ResourceLocation FRAME = PaintedBossBar.texture("guynorman_bar"), GLOW = PaintedBossBar.texture("guynorman_bar_glow"),
            BLADES = PaintedBossBar.texture("guynorman_bar_blades"), LIT = PaintedBossBar.texture("guynorman_bar_blades_lit");
    private static final int[] PARTS = {0xB072FF, 0xD85CDC, 0xF0DCFF};
    /** Where each stands along the arm, as the generator has them, and how much of the sheet is its own. */
    private static final int[] AT = {58, 92, 126, 160, 194};
    private static final GuyBlade[] ORDER = {GuyBlade.TIME, GuyBlade.LIFT, GuyBlade.VOLT, GuyBlade.COLD, GuyBlade.HEAL};
    private static final int OWN = 34;

    private static @Nullable GuyEntity him;
    private static long looked = -1000;

    private GuynormanBossBar() {}

    /** The one it is the bar of, looked for once a tick. */
    private static @Nullable GuyEntity him() {
        var level = Minecraft.getInstance().level;
        if (level == null) return him = null;
        if (level.getGameTime() == looked && him != null && !him.isRemoved() && him.level() == level) return him;
        looked = level.getGameTime();
        him = null;
        for (Entity e : level.entitiesForRendering()) if (e instanceof GuyEntity g) him = g;
        return him;
    }

    @Override public ResourceLocation frame(BossBars.Look look) { return FRAME; }
    @Override public ResourceLocation glow(BossBars.Look look) { return GLOW; }
    @Override public int colour(BossBars.Look look, LerpingBossEvent boss) { GuyEntity g = him(); return PARTS[g == null ? 0 : Mth.clamp(g.part() - 1, 0, 2)]; }
    @Override public void channel(GuiGraphics g, int x, int y, BossBars.Look look) {
        for (float at : new float[] {GuyGeometry.PART_TWO, GuyGeometry.PART_THREE}) {
            int px = x + PaintedBossBar.CHANNEL_X + Math.round(PaintedBossBar.CHANNEL_W * at);
            g.fill(px, y + PaintedBossBar.CHANNEL_Y, px + 1, y + PaintedBossBar.CHANNEL_Y + PaintedBossBar.CHANNEL_H, 0xDDF4E8FF);
        }
    }
    @Override public void over(GuiGraphics g, int x, int y, BossBars.Look look, LerpingBossEvent boss, int colour, float pulse, float time) {
        GuyEntity he = him();
        for (int i = 0; i < ORDER.length; i++) {
            GuyBlade blade = ORDER[i];
            if (he != null && blade.in(he.gone())) continue;
            int u = AT[i] - OWN / 2, high = 24;
            g.blit(BLADES, x + u, y, u, 0, OWN, high, PaintedBossBar.W, PaintedBossBar.H);
            float lit = he == null ? 0 : (float) he.pose(0, he.position()).lit(blade);
            if (lit <= .02F) continue;
            float k = lit * (.85F + .15F * Mth.sin(time * 1.1F));
            g.setColor(blade.red(), blade.green(), blade.blue(), k);
            g.blit(LIT, x + u, y, u, 0, OWN, high, PaintedBossBar.W, PaintedBossBar.H);
            g.setColor(1, 1, 1, 1);
        }
    }
}
