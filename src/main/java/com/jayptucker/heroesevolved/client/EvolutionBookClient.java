package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.gui.screen.GuideScreen;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;

/** Opens <i>Activating Evolution</i> when the local player reads a copy (guidance/EvolutionBookItem). */
public final class EvolutionBookClient {
    private EvolutionBookClient() {}

    public static void open(boolean claire) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1F));
        mc.setScreen(new GuideScreen(mc.screen, claire));
    }
}
