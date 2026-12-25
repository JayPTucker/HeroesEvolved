package com.jayptucker.heroesevolved.client.newworld;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.client.TitleEclipse;
import com.jayptucker.heroesevolved.client.VisualComfort;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/**
 * LOADING, at the bottom right while the new world loads ({@link LoadingFall}, and the dark before it in
 * {@code client/hole/HeldClient}): the title screen's lettering, its O the title's eclipse. The letters are a picture with
 * a gap for it ({@code tools/generate-loading-word.py}, which prints the numbers here).
 */
public final class LoadingWord {
    private static final ResourceLocation LETTERS = ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "textures/gui/title/loading.png");
    /** The picture, one half of it (the letters'; the shadow's is under it), and in it: how far the word goes, its capitals, the middle of its O and the room round it. */
    private static final int WIDE = 1024, HALF = 192, WIDTH = 834, CAP = 72, O = 200, ECLIPSE = 80, MARGIN = 60;
    /** How tall its capitals are, and how far from the corner it stands, as parts of the screen's height. */
    private static final float TALL = .031F, IN = .06F;

    private LoadingWord() {}

    /** The word, {@code alpha} there. */
    public static void draw(GuiGraphics g, float alpha) {
        if (alpha <= .01F) return;
        int w = g.guiWidth(), h = g.guiHeight();
        float scale = h * TALL / CAP;
        // A narrow window has room for a smaller one.
        scale = Math.min(scale, w * .5F / WIDTH);
        var pose = g.pose();
        g.flush();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableDepthTest();
        pose.pushPose();
        pose.translate(w - h * IN - (WIDTH - MARGIN) * scale, h - h * IN - (HALF + CAP) / 2F * scale, 0);
        pose.scale(scale, scale, 1);
        g.setColor(1, 1, 1, alpha);
        g.blit(LETTERS, 0, 0, 0, HALF, WIDE, HALF, WIDE, HALF * 2);
        g.blit(LETTERS, 0, 0, 0, 0, WIDE, HALF, WIDE, HALF * 2);
        TitleEclipse.letter(g, O, HALF / 2F, ECLIPSE, (Util.getMillis() % 3_600_000) / 1000F * VisualComfort.shakeScale(), alpha);
        g.setColor(1, 1, 1, 1);
        pose.popPose();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
    }
}
