package com.jayptucker.heroesevolved.gui;

import com.jayptucker.heroesevolved.client.ClientBossLives;
import com.jayptucker.heroesevolved.combat.BossLives;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;

/**
 * Lives in a boss fight (Trello #257): the player's own head, once for each of {@link BossLives#MAX} lives, in a row under
 * the ability tiles while they're in the Wither's fight or the End's finale. A life lost is drawn grey with a crack down
 * through it.
 */
public final class BossLivesHud {
    public static final int SIZE = 12, GAP = 3;
    private static final int CRACK = 0xFF1A1A1A, CRACK_EDGE = 0x90FFFFFF, FRAME = 0xA0101318;

    private BossLivesHud() {}

    /** Draws the row at {@code x, y} if the player is in a fight; returns the y under it (or {@code y} if nothing drew). */
    public static int draw(GuiGraphics g, int x, int y) {
        var mc = Minecraft.getInstance();
        if (!ClientBossLives.fighting() || mc.player == null) return y;
        var skin = mc.player.getSkin();
        int lost = ClientBossLives.lost();
        for (int i = 0; i < BossLives.MAX; i++) {
            int hx = x + i * (SIZE + GAP);
            g.fill(hx - 1, y - 1, hx + SIZE + 1, y + SIZE + 1, FRAME);
            boolean gone = i >= BossLives.MAX - lost;
            if (gone) RenderSystem.setShaderColor(.42F, .42F, .42F, 1F);
            PlayerFaceRenderer.draw(g, skin, hx, y, SIZE);
            if (gone) {
                RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
                crack(g, hx, y);
            }
        }
        return y + SIZE + GAP;
    }

    /** A jagged crack from the crown down to the chin, with a pale edge along one side. */
    private static void crack(GuiGraphics g, int x, int y) {
        int[] path = {6, 5, 7, 6, 4, 5, 7, 6, 5, 6, 7, 6};
        for (int row = 0; row < SIZE; row++) {
            int cx = x + path[row % path.length] * SIZE / 12;
            g.fill(cx, y + row, cx + 1, y + row + 1, CRACK);
            g.fill(cx + 1, y + row, cx + 2, y + row + 1, CRACK_EDGE);
        }
        // A branch off to one side.
        g.fill(x + 3, y + 7, x + 6, y + 8, CRACK);
        g.fill(x + 2, y + 8, x + 4, y + 9, CRACK);
    }
}
