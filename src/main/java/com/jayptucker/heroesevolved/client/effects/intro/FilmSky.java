package com.jayptucker.heroesevolved.client.effects.intro;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.jetbrains.annotations.Nullable;

/**
 * A sky of a film's own over this screen: the hour it is played at, and dry. The volume's title ({@code client/newworld/VolumeTitle})
 * and the day the sun is struck ({@code client/reborn/GirdersFilm}) both need the sun where the lens can find it. What the server says of
 * the time and the weather meanwhile is kept, and put back after: nothing but the picture changes, and nobody else's does.
 */
public final class FilmSky {
    /** Whose sky it is, or null with none on. */
    private static @Nullable ClientLevel over;
    /** The world's own time of day (and when it was that) and rain, put back after; and the hour last set. */
    private static long day, dayAt, set;
    private static float wet, thunder;

    private FilmSky() {}

    /** From now on {@link #hour} says what the time is. A film that takes over from another keeps what that one put by. */
    public static void begin() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || over == level) return;
        over = level;
        day = set = level.getDayTime();
        dayAt = level.getGameTime();
        wet = level.getRainLevel(1);
        thunder = level.getThunderLevel(1);
    }

    /** Every frame, after the server's words are read and before anything is drawn: it is {@code hour} (0 to 24000), and dry. */
    public static void hour(int hour) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || over != level) return;
        long now = level.getDayTime();
        // The clock runs on by itself a tick at a time from where the film set it; anything else is the server's word.
        if (Math.abs(now - set) > 40) { day = now; dayAt = level.getGameTime(); }
        set = day - Math.floorMod(day, 24000L) + hour;
        level.getLevelData().setDayTime(set);
        if (level.getRainLevel(1) > 0) { wet = level.getRainLevel(1); level.setRainLevel(0); }
        if (level.getThunderLevel(1) > 0) { thunder = level.getThunderLevel(1); level.setThunderLevel(0); }
    }

    /** The world's own again. */
    public static void end() {
        ClientLevel level = Minecraft.getInstance().level;
        boolean here = level != null && over == level;
        over = null;
        if (!here) return;
        level.getLevelData().setDayTime(day + level.getGameTime() - dayAt);
        level.setRainLevel(wet);
        level.setThunderLevel(thunder);
    }
}
