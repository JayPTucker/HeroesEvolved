package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.worldwalking.SteelHearts;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;

/**
 * The two hearts Hiro's blade took ({@link SteelHearts}), drawn where they were: the bar still has room for them, as its
 * last two, dead and dark with a piece of the sword standing in each (tools/generate-steel-hearts.py). The bar is the
 * game's own, asked to lay out the hearts as if none were gone ({@code mixin/SteelHeartsMixin}), so whatever moves it (a
 * blow's flash, the shake near death, regeneration's wave, a pack's textures, absorption after them) moves these too.
 * Colorful Hearts draws the bar itself, and is asked the same ({@code mixin/ColorfulHeartsMaxMixin}, {@code ...DrawMixin}).
 */
public final class SteelHeartsHud {
    private static final ResourceLocation[] HEARTS = {sprite("steel_heart_0"), sprite("steel_heart_1")}, SHARDS = {sprite("steel_shard_0"), sprite("steel_shard_1")};

    private SteelHeartsHud() {}

    private static ResourceLocation sprite(String name) { return ResourceLocation.fromNamespaceAndPath(HeroesEvolved.MOD_ID, "hud/" + name); }

    /** The maximum health the bar is laid out for: with the two that are gone. */
    public static double whole(Player p, double max) { return SteelHearts.in(p) ? max + SteelHearts.HEALTH : max; }

    /**
     * The bar has just drawn its {@code index}th container of {@code hearts}, at {@code x}, {@code y}. {@code alive}: a
     * living heart may be under it all the same (a bar that lays its second ten over the first), so only the steel is drawn.
     */
    public static void draw(GuiGraphics g, Player p, int index, int hearts, int x, int y, boolean alive) {
        int which = index - hearts + SteelHearts.HEARTS;
        if (which < 0 || which >= SteelHearts.HEARTS || !SteelHearts.in(p)) return;
        g.blitSprite((alive ? SHARDS : HEARTS)[which], x, y, 9, 9);
    }
}
