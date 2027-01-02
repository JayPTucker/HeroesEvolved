package com.jayptucker.heroesevolved.story;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/** The Journal's lead: what the story asks for next. */
public final class StoryLead {
    private StoryLead() {}

    public static String next(ServerPlayer player) {
        // (Nothing of the old world's is any use to whoever has left it.)
        String later = com.jayptucker.heroesevolved.newworld.NewWorld.crossed(player) ? beyond(player) : later(player), powerless = powerless(player);
        // (The Journal's page and its packet hold 512 characters: the older story waits if both don't fit.)
        if (powerless != null) return later == null || powerless.length() + later.length() > 500 ? powerless : powerless + "\n\n" + later;
        if (later != null) return later;
        return "Volume One isn't told in this world any more. The story goes on in the new one: whoever runs this server can have everyone fall into it, on the admin menu's World page.";
    }

    /** Someone in the new world with no power, and none on its way: what will give them one, and when. */
    private static @org.jetbrains.annotations.Nullable String powerless(ServerPlayer player) {
        var server = player.getServer();
        if (server == null || !com.jayptucker.heroesevolved.newpower.Sleepers.without(player)) return null;
        var sky = com.jayptucker.heroesevolved.data.EclipseSky.NEW;
        if (com.jayptucker.heroesevolved.events.EclipseService.isActive(server, sky)) return "The moon is crossing this world's sun. Be here, in the new world, when it covers it: whatever sleeps in the blood here answers the dark.";
        long days = com.jayptucker.heroesevolved.events.EclipseService.daysToNext(server, sky);
        return "Nothing sleeps in you, and what the old world woke in people doesn't work here. This world's sun goes dark too. "
                + (days < 0 ? "Wait for its Eclipse." : days == 0 ? "Its next Eclipse is today: be in the new world at noon." : days == 1 ? "Its next Eclipse is tomorrow at noon: be in the new world when it comes."
                : "Its next Eclipse is in " + days + " days, at noon: be in the new world when it comes.");
    }

    /**
     * What Volume One keeps asleep of its story (story/VolumeOne), read from the world: the
     * flare, the End, Claire, the way back, Hiro's sword. Null while none of it has begun for this player. For whoever is
     * still in the old world ({@link #beyond} is for the rest).
     */
    static String later(ServerPlayer player) {
        var server = player.getServer();
        if (server == null) return null;
        // (The End is won, and this is somebody who wasn't there for it: nothing of the old world's story is left but the way out of it.)
        if (com.jayptucker.heroesevolved.endgame.hole.BlackHole.open(server))
            return "Sylar is dead, and what took him is still open in the End. Whoever goes near it goes through, to wherever the others went, and nobody has come back. Step through the End portal when you're ready to leave this world.";
        String watch = com.jayptucker.heroesevolved.flare.FlareWatch.lead(player);
        if (watch != null) return watch;
        String flare = com.jayptucker.heroesevolved.flare.SolarFlare.lead(server);
        if (flare != null) return flare;
        var claire = com.jayptucker.heroesevolved.story.claire.ClaireData.get(server);
        switch (claire.stage()) {
            case FREED -> {
                return "Claire told you how the End opens. Find the stronghold (throw an eye of ender and follow it) and fill its frame with twelve eyes; "
                        + com.jayptucker.heroesevolved.endportal.PortalPact.get(server).lead() + ". The Dragon waits, fed on Eclipse light.";
            }
            case CALLING -> {
                return "You're home from the night Peter fell, and Sylar left it on your Space-Time holder's own power. Keep a radio close: something is about to come through.";
            }
            case NONE, CAGED -> { }
        }
        var wayBack = com.jayptucker.heroesevolved.time.wayback.WayBackData.get(server);
        if (wayBack.won()) return null;
        if (wayBack.travelled())
            return "Sylar still stands in the frozen night where Peter fell. Whoever holds Space-Time can hold Hiro's sword and Freeze to go back and finish it.";
        if (com.jayptucker.heroesevolved.story.VolumeOne.told())
            return "Hiro's sword can take whoever holds Space-Time back to the night Peter fell: they hold the sword and Freeze, and anyone near can go with them.";
        return null;
    }

    /**
     * The lead of someone who crossed into the new world: Volume Two's story first ({@code reborn/Reborn}), and after it the flare once
     * they know of it, if there is room for both. Where no story runs, the flare alone.
     */
    private static String beyond(ServerPlayer player) {
        String watch = com.jayptucker.heroesevolved.flare.FlareWatch.lead(player);
        String story = watch == null || com.jayptucker.heroesevolved.flare.FlareWatch.waits(player.server) ? com.jayptucker.heroesevolved.reborn.Reborn.lead(player) : com.jayptucker.heroesevolved.reborn.Reborn.story(player);
        return story == null ? watch : watch == null || story.length() + watch.length() > 500 ? story : story + "\n\n" + watch;
    }

    /** The key the player has bound to the Journal, shown as their own key on their screen. */
    public static Component journalKey() {
        return Component.keybind("key.heroesevolved.open_journal");
    }
}
