package com.jayptucker.heroesevolved.client;

import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.DirectJoinServerScreen;
import net.minecraft.client.gui.screens.EditServerScreen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.ProgressScreen;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.AccessibilityOptionsScreen;
import net.minecraft.client.gui.screens.options.LanguageSelectScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.gui.ModListScreen;

/**
 * The places on the title's Earth that its menus look at. A menu none of these is named for (a page of the options, another
 * mod's) keeps the place it was opened from, seen from a step to one side.
 */
enum TitlePlace {
    /** The whole Earth, as the title shows it: {@link TitleScene} has the view. */
    HOME(5.41F, 0.43F, 5.4F, 0.45F, 0, 0, 0, 0.93F, 0, 0.3F, 0.05F),
    /** Their own worlds: a village with its lamps lit, under a peak on an island in the ice. */
    WORLDS(5.41F, 0.22F, 0.42F, 0.90F, 0.66F, 1.05F, -0.28F, 0.60F, -0.62F, 0.25F, 0.050F),
    /** Everybody else's: a coast of towns, past the edge of the world, with the aurora's hem over it. */
    PLAYERS(3.50F, 0.35F, 1.20F, 0.90F, -0.35F, 0.85F, 0.95F, 0.60F, 0.62F, 0.19F, 0.036F),
    /** The options: the bare range in the snow. */
    OPTIONS(0.0F, 0.20F, 0.60F, 0.95F, 0.45F, 1.10F, 0.30F, 0.62F, 0.56F, 0.20F, 0.044F),
    /** The options for whoever sees or hears less: out on the ice, where nothing much is. */
    ICE(2.40F, 0.08F, 0.50F, 1.0F, -0.45F, 1.03F, 0.05F, 0.66F, -0.50F, 0.22F, 0.044F),
    /** The mods, and the languages of the world: all of it from above, inside its crown of light. */
    CROWN(5.41F, 0.75F, 3.60F, 0.60F, 0, 0.90F, 0, 0.62F, 0.66F, 0.14F, 0.030F),
    /** Going into a world: down on the village out of the sky. */
    ENTER(5.41F, 1.20F, 0.90F, 0.90F, 0.68F, 1.0F, -0.28F, 0.50F, 0, -0.40F, 0.050F);

    private final TitleView view;

    TitlePlace(float turn, float tilt, float away, float sees, float x, float y, float z, float middle, float sunX, float sunY, float sunSize) {
        // Its light comes from where it stands in the sky.
        view = new TitleView(turn, tilt, away, sees, x, y, z, middle, sunX, sunY, sunSize,
                sunX * sees * 0.62F, (middle - sunY) * sees * 0.62F, 0, 0.35F);
    }

    /** The one a menu has for its own, or null if it stays where it was opened from. */
    static TitlePlace of(Screen screen) {
        String home = screen.getClass().getPackageName();
        if (home.startsWith("net.minecraft.client.gui.screens.worldselection")) return WORLDS;
        if (home.startsWith("net.minecraft.client.gui.screens.multiplayer") || home.startsWith("com.mojang.realmsclient")
                || screen instanceof DirectJoinServerScreen || screen instanceof EditServerScreen) return PLAYERS;
        if (screen instanceof OptionsScreen) return OPTIONS;
        if (screen instanceof AccessibilityOptionsScreen) return ICE;
        if (screen instanceof LanguageSelectScreen || screen instanceof ModListScreen) return CROWN;
        if (screen instanceof LevelLoadingScreen || screen instanceof ConnectScreen || screen instanceof ReceivingLevelScreen
                || screen instanceof ProgressScreen || screen instanceof GenericMessageScreen) return ENTER;
        return null;
    }

    /**
     * @param step   which way aside of it, -1 to 1
     * @param room   how much of a wide window there is, up to 1: a narrow one sees more of the sides
     * @param since  how long they have been here, in seconds
     * @param motion how much the player lets the menu move, 0 to 1
     */
    TitleView view(float step, float room, float since, float motion) {
        float turn = view.turn() + 0.26F * step, tilt = view.tilt(), away = view.away() * (1 + 0.10F * Math.abs(step));
        float sunX = view.sunX() * room, sunY = view.sunY();
        // (From aside the sun is further out, never further in, where the words are.)
        sunX += Math.signum(sunX) * 0.08F * Math.abs(step);
        // It never stands quite still.
        switch (this) {
            case CROWN -> turn += (since * 0.02F * motion) % Mth.TWO_PI;
            case ENTER -> {
                turn += 0.05F * Math.min(since, 60) * motion;
                away *= 0.42F + 0.58F * (float) Math.exp(-since * 0.35F * motion);
            }
            default -> {
                float aside = 0.05F * Mth.sin((since * 0.11F) % Mth.TWO_PI) * motion, down = 0.012F * Mth.sin((since * 0.083F) % Mth.TWO_PI) * motion;
                turn += aside;
                tilt += down;
                // The sky goes by with it.
                sunX -= aside;
                sunY -= down;
            }
        }
        return new TitleView(turn, tilt, away, view.sees() / room, view.x(), view.y(), view.z(), view.middle(),
                sunX, sunY, view.sunSize(), view.light(), view.lightUp(), 0, view.dusk());
    }
}
