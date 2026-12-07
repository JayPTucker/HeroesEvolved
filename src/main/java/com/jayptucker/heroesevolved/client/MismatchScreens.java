package com.jayptucker.heroesevolved.client;

import com.jayptucker.heroesevolved.HeroesEvolved;
import com.jayptucker.heroesevolved.mixin.DisconnectedScreenAccess;
import com.jayptucker.heroesevolved.mixin.ModMismatchScreenAccess;
import com.jayptucker.heroesevolved.network.VersionMismatch;
import java.util.Map;
import net.minecraft.client.gui.screens.DisconnectedScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.gui.ModMismatchDisconnectedScreen;

/**
 * The client's half of {@link VersionMismatch}: when a join fails and Heroes Evolved's channels are among the failures,
 * the player reads one plain message instead of NeoForge's channel table. Only Heroes Evolved failed: a screen of its
 * own. Other mods failed too: NeoForge's table stays, with our rows folded into one. Anything unexpected leaves
 * NeoForge's screen as it was.
 */
public final class MismatchScreens {
    private static boolean broken;

    private MismatchScreens() {
    }

    public static Screen explain(Screen screen) {
        if (broken || !(screen instanceof ModMismatchDisconnectedScreen)) {
            return screen;
        }
        try {
            ModMismatchScreenAccess neo = (ModMismatchScreenAccess) screen;
            Map<ResourceLocation, Component> failures = neo.heroes$failures();
            VersionMismatch.Explained explained = VersionMismatch.onClient(failures, VersionMismatch.ownLabel());
            if (explained == null) {
                return screen;
            }
            HeroesEvolved.LOGGER.warn("Joining failed: {}", explained.message().getString());
            if (!explained.alone()) {
                VersionMismatch.fold(failures, explained.message());
                return screen;
            }
            return new DisconnectedScreen(back(neo.heroes$parent()), VersionMismatch.title(), explained.message());
        } catch (RuntimeException | LinkageError e) {
            broken = true;
            HeroesEvolved.LOGGER.warn("Couldn't explain a failed join; showing NeoForge's screen", e);
            return screen;
        }
    }

    /** NeoForge's screen goes back to the plain disconnect screen; ours goes where that one would. */
    private static Screen back(Screen parent) {
        if (parent instanceof DisconnectedScreen disconnected) {
            Screen before = ((DisconnectedScreenAccess) disconnected).heroes$parent();
            if (before != null) {
                return before;
            }
        }
        return parent != null ? parent : new JoinMultiplayerScreen(new TitleScreen());
    }
}
