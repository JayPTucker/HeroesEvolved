package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.combat.BossBars;
import com.jayptucker.heroesevolved.endgame.EndClientState;
import com.jayptucker.heroesevolved.endgame.SealView;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * The Living Seal's own boss bar ({@link PaintedBossBar}), built from its shapes (painted by
 * tools/generate-seal-assets.py): a crystal blade under the Dragon's spread wings, shards of Starfall hanging under it,
 * and on its chest the Seal, three orbit rings round a star, with a spark riding each ring. The fill, the rings and the
 * star burn in the phase's colour (violet, blue, ember; white once it is down), fracture-white marks show where each
 * phase turns, and a socket on the wings shows each knot: lit cyan while it wards, burning while it feeds the Dragon.
 * It shows nothing of anyone but the Dragon.
 */
final class SealBossBar implements PaintedBossBar.Style {
    static final SealBossBar STYLE = new SealBossBar();
    private static final ResourceLocation FRAME = PaintedBossBar.texture("seal_bar"), GLOW = PaintedBossBar.texture("seal_bar_glow");
    /** The generator's numbers: the Seal's centre and rings, and the knots' sockets (left wing, then right). */
    private static final float EMBLEM_X = 128, EMBLEM_Y = 14;
    private static final float[][] RINGS = {{17, 5, .5F}, {17, 5, -.5F}, {26, 3.5F, 0}};
    private static final int[][] SOCKETS = {{100, 17}, {70, 15}, {156, 17}, {186, 15}};
    private static final int VIOLET = 0xA78AF2, ROOM = 0xA6F3E8, FRACTURE = 0xF0F2DC, EMBER = 0xFF5A6E, BLUE = 0x7FB0FF;

    private SealBossBar() {}

    @Override public ResourceLocation frame(BossBars.Look look) { return FRAME; }
    @Override public ResourceLocation glow(BossBars.Look look) { return GLOW; }

    @Override public int colour(BossBars.Look look, LerpingBossEvent boss) {
        // White once its health is gone, as it falls.
        if (boss.getProgress() <= 0) return FRACTURE;
        return switch (boss.getColor()) { case BLUE -> BLUE; case RED -> EMBER; case WHITE -> FRACTURE; default -> VIOLET; };
    }

    @Override public void channel(GuiGraphics g, int x, int y, BossBars.Look look) {
        // Where its phases turn: a fracture-white line through the channel at each third.
        for (int i = 1; i <= 2; i++) {
            int at = x + PaintedBossBar.CHANNEL_X + PaintedBossBar.CHANNEL_W * i / 3;
            g.fill(at, y + PaintedBossBar.CHANNEL_Y, at + 1, y + PaintedBossBar.CHANNEL_Y + PaintedBossBar.CHANNEL_H, 0xCC000000 | FRACTURE);
        }
    }

    @Override public void over(GuiGraphics g, int x, int y, BossBars.Look look, LerpingBossEvent boss, int colour, float pulse, float time) {
        PaintedBossBar.sparks(g, x + EMBLEM_X, y + EMBLEM_Y, RINGS, colour, time);
        // The knots, in their sockets on the wings (only while the Dragon fights: the view is empty otherwise).
        SealView seal = EndClientState.view().seal();
        for (int i = 0; i < SOCKETS.length && i < seal.knots().size(); i++) {
            int state = seal.knots().get(i), sx = x + SOCKETS[i][0], sy = y + SOCKETS[i][1];
            int lit = switch (state) {
                case SealView.WARDING -> PaintedBossBar.mix(ROOM, 0xFFFFFF, .3F * pulse);
                case SealView.FEEDING -> PaintedBossBar.mix(colour, 0xFFFFFF, .25F + .35F * Mth.sin(time * .5F) * Mth.sin(time * .5F));
                case SealView.DORMANT -> 0x4A3C70;
                default -> -1;
            };
            if (lit < 0) continue;
            g.fill(sx - 1, sy, sx + 2, sy + 1, 0xFF000000 | lit);
            g.fill(sx, sy - 1, sx + 1, sy + 2, 0xFF000000 | lit);
            if (state != SealView.DORMANT) {
                int halo = 0x90000000 | lit;
                g.fill(sx - 2, sy, sx - 1, sy + 1, halo); g.fill(sx + 2, sy, sx + 3, sy + 1, halo);
                g.fill(sx, sy - 2, sx + 1, sy - 1, halo); g.fill(sx, sy + 2, sx + 1, sy + 3, halo);
                g.fill(sx, sy, sx + 1, sy + 1, 0xFFFFFFFF);
            }
        }
    }
}
