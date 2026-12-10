package com.jayptucker.heroesevolved.gui;

import com.jayptucker.heroesevolved.ability.service.AbilityRanks;
import net.minecraft.client.gui.GuiGraphics;

/**
 * A move's Rank (Trello #270): its Roman numeral, drawn as tiny serifed strokes on a dark tab, so I, II and III read at a
 * glance on a 20-pixel icon at any GUI scale, coloured like medals (bronze, silver, gold). One place draws it for the HUD's
 * key tiles, the Loadout list and key slots and the Build page's hexes, so they always agree.
 */
public final class RankBadge {
    public static final int BRONZE = 0xFFC98A4B, SILVER = 0xFFDCE2EA, GOLD = 0xFFF4C542;
    private static final int BACKING = 0xD00B0D12, RIM = 0xFF2A2F38;
    /** One stroke: three pixels wide with its serifs, five tall; one pixel between strokes. */
    private static final int STROKE = 3, HEIGHT = 5;

    private RankBadge() {}

    public static int color(int rank) { return rank >= 3 ? GOLD : rank == 2 ? SILVER : BRONZE; }

    /** The badge's whole width for {@code rank}: its strokes and a pixel of tab round them. */
    public static int width(int rank) {
        int n = Math.clamp(rank, 1, 3);
        return n * STROKE + (n - 1) + 2;
    }

    public static int height() { return HEIGHT + 2; }

    /** Draws the badge with its top left at {@code x, y}; nothing for a rank under 1 (a move that doesn't rank). */
    public static void draw(GuiGraphics g, int x, int y, int rank) {
        if (rank < 1) return;
        int n = Math.min(rank, 3), w = width(n), color = color(n);
        g.fill(x, y, x + w, y + height(), BACKING);
        g.renderOutline(x - 1, y - 1, w + 2, height() + 2, RIM);
        for (int i = 0; i < n; i++) {
            int sx = x + 1 + i * (STROKE + 1);
            g.fill(sx, y + 1, sx + STROKE, y + 2, color);                 // top serif
            g.fill(sx + 1, y + 2, sx + 2, y + HEIGHT, color);             // stem
            g.fill(sx, y + HEIGHT, sx + STROKE, y + HEIGHT + 1, color);   // bottom serif
        }
    }

    /** How far {@code uses} has come toward the next Rank, 0 to 1; 1 at Rank III. */
    public static float progress(int rank, int uses) {
        if (rank >= 3) return 1;
        int from = rank == 2 ? AbilityRanks.RANK_TWO : 0, to = rank == 2 ? AbilityRanks.RANK_THREE : AbilityRanks.RANK_TWO;
        return Math.clamp((uses - from) / (float) (to - from), 0, 1);
    }

    /** A one-pixel line {@code w} long showing the way to the next Rank, in that Rank's colour (gold and full at III). */
    public static void progressLine(GuiGraphics g, int x, int y, int w, int rank, int uses) {
        if (rank < 1) return;
        int filled = Math.round(w * progress(rank, uses));
        g.fill(x, y, x + w, y + 1, 0x66000000);
        if (filled > 0) g.fill(x, y, x + filled, y + 1, color(Math.min(3, rank + (rank >= 3 ? 0 : 1))));
    }

    /** "Rank II · 40 of 75 uses to Rank III", or "Rank III (the highest)". */
    public static String describe(int rank, int uses) {
        String[] names = {"I", "II", "III"};
        int r = Math.clamp(rank, 1, 3);
        if (r >= 3) return "Rank III (the highest)";
        int next = r == 1 ? AbilityRanks.RANK_TWO : AbilityRanks.RANK_THREE;
        return "Rank " + names[r - 1] + " · " + uses + " of " + next + " uses to Rank " + names[r];
    }
}
