package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.combat.BossBars;
import com.jayptucker.heroesevolved.endgame.EndClientState;
import com.jayptucker.heroesevolved.endgame.SealView;
import com.jayptucker.heroesevolved.endgame.SpireGeometry;
import com.jayptucker.heroesevolved.endgame.SpireView;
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
 * Under it all hangs one lit crystal for every tower crystal that still mends it (endgame/SealSpires), the two
 * linked ones larger, in the middle.
 * It shows nothing of anyone but the Dragon.
 */
final class SealBossBar implements PaintedBossBar.Style {
    static final SealBossBar STYLE = new SealBossBar();
    private static final ResourceLocation FRAME = PaintedBossBar.texture("seal_bar"), GLOW = PaintedBossBar.texture("seal_bar_glow");
    /** The generator's numbers: the Seal's centre and rings, and the knots' sockets (left wing, then right). */
    private static final float EMBLEM_X = 128, EMBLEM_Y = 14;
    private static final float[][] RINGS = {{17, 5, .5F}, {17, 5, -.5F}, {26, 3.5F, 0}};
    private static final int[][] SOCKETS = {{100, 17}, {70, 15}, {156, 17}, {186, 15}};
    private static final int VIOLET = 0xA78AF2, ROOM = 0xA6F3E8, FRACTURE = 0xF0F2DC, EMBER = 0xFF5A6E, BLUE = 0x7FB0FF, CRYSTAL = 0xF07CE0;
    /** The row of tower crystals: its middle, and how far apart they hang. */
    private static final int CRYSTALS_Y = 51, CRYSTALS_APART = 11;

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
        crystals(g, x, y, boss, time);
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

    private static void crystals(GuiGraphics g, int x, int y, LerpingBossEvent boss, float time) {
        SpireView spires = EndClientState.view().spires();
        if (spires.standing() <= 0 && spires.together() < 0) return;
        int middle = x + PaintedBossBar.W / 2, row = y + CRYSTALS_Y, linked = 0;
        for (int i = 0; i < spires.tops().size(); i++) {
            int state = spires.state(i), at = middle + (i == 0 ? -8 : 7);
            boolean stands = state == SpireGeometry.DOMED || state == SpireGeometry.OPEN;
            if (stands) linked++;
            // The broken one blinks for as long as it can still form again.
            if (stands) crystal(g, at, row, 4, CRYSTAL, 1);
            else if (state == SpireGeometry.BROKEN) crystal(g, at, row, 4, 0x8A6AA8, .5F + .5F * Mth.sin(time * .9F));
        }
        for (int i = 0; i < spires.standing() - linked; i++)
            crystal(g, middle + (i % 2 == 0 ? -1 : 1) * (22 + i / 2 * CRYSTALS_APART) - (i % 2 == 0 ? 1 : 0), row, 3, CRYSTAL, .9F);
        // And what they do: a cross runs up the end of its health with every beat of mending.
        float progress = Mth.clamp(boss.getProgress(), 0, 1), beat = time % 20 / 20;
        if (spires.standing() > 0 && progress > 0 && progress < 1) {
            int at = Math.min(x + PaintedBossBar.CHANNEL_X + Math.round(PaintedBossBar.CHANNEL_W * progress) + 4, x + PaintedBossBar.CHANNEL_X + PaintedBossBar.CHANNEL_W - 3);
            int up = y + PaintedBossBar.CHANNEL_Y + 4 - Math.round(beat * 3), light = Math.round(230 * (1 - beat)) << 24 | PaintedBossBar.mix(CRYSTAL, 0xFFFFFF, .5F);
            if (light >>> 24 > 8) { g.fill(at - 1, up, at + 2, up + 1, light); g.fill(at, up - 1, at + 1, up, light); g.fill(at, up + 1, at + 1, up + 2, light); }
        }
    }
    /** One upright crystal, {@code half} tall each way, with a dark edge and a white heart. */
    private static void crystal(GuiGraphics g, int cx, int cy, int half, int rgb, float light) {
        int body = Math.round(255 * light) << 24 | rgb;
        for (int dy = -half - 1; dy <= half + 1; dy++) {
            int wide = (half + 1 - Math.abs(dy) + 1) / 2;
            g.fill(cx - wide, cy + dy, cx + wide + 1, cy + dy + 1, Math.round(200 * light) << 24 | 0x140A24);
        }
        for (int dy = -half; dy <= half; dy++) {
            int wide = (half - Math.abs(dy) + 1) / 2;
            g.fill(cx - wide, cy + dy, cx + wide + 1, cy + dy + 1, body);
        }
        g.fill(cx, cy - half + 2, cx + 1, cy + half - 1, Math.round(255 * light) << 24 | 0xFFFFFF);
    }
}
