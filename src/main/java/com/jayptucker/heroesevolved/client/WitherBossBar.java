package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.combat.BossBars;
import net.minecraft.client.gui.components.LerpingBossEvent;
import net.minecraft.resources.ResourceLocation;

/**
 * The Wither's own boss bar ({@link PaintedBossBar}), built from its shapes: a bone shaft with rib teeth and knuckled
 * ends, and its three skulls over the middle (painted by tools/generate-wither-assets.py). The fill, the skulls' eyes and
 * the star burn in the phase's colour (mint, violet, ember; white as it collapses).
 */
final class WitherBossBar implements PaintedBossBar.Style {
    static final WitherBossBar STYLE = new WitherBossBar();
    private static final ResourceLocation FRAME = PaintedBossBar.texture("wither_bar"), EYES = PaintedBossBar.texture("wither_bar_eyes");

    private WitherBossBar() {}

    @Override public ResourceLocation frame(BossBars.Look look) { return FRAME; }
    @Override public ResourceLocation glow(BossBars.Look look) { return EYES; }
    @Override public boolean seats() { return false; }

    @Override public int colour(BossBars.Look look, LerpingBossEvent boss) {
        return switch (boss.getColor()) {
            case PURPLE -> 0xA18AE4;
            case RED -> 0xFF947F;
            case WHITE -> 0xE8FFF4;
            default -> 0x6EE9CF;
        };
    }
}
