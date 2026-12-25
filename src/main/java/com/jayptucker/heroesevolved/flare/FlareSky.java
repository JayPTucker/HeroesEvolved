package com.jayptucker.heroesevolved.flare;

import com.jayptucker.heroesevolved.newworld.NewWorld;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Which flare hangs over a level, and how far it has come: the one question the storm, the heat and the land ask
 * ({@link SolarFlare}, {@link FlareLand}, {@link HeatFatigue}). Two worlds have a sun of their own:
 * <ul>
 *   <li>the <b>old world's</b> ({@link FlareData}), which only the console starts since 2.0's part one;</li>
 *   <li>the <b>new world's</b> ({@link FlareWatch}): nothing before the day the sun is struck ({@link SunStrike}); its signs from then, at their faintest; from the day the
 *   readings are found, its two and a half real weeks, stretched over the same stages ({@link FlareGeometry#realTime}); then the hit;
 *   and nothing at all once it has been turned.</li>
 * </ul>
 * The Nether, the End, the past and every other place have none ({@link #NONE}).
 */
public record FlareSky(Kind kind, float progress, float swelter) {
    public enum Kind { NONE,
        /** The old world's own flare. */
        OLD,
        /** The new world from the day its sun is struck, before anyone knows: auroras, static, a scar on the sun, lamps that falter. No flare seen coming. */
        SIGNS,
        /** The new world's two and a half weeks, and after them. */
        COMING }

    public static final FlareSky NONE = new FlareSky(Kind.NONE, -1, 0);

    /** Whether {@code dimension} has a sun a flare can come from: the old world's Overworld, and the new world. */
    public static boolean sunlit(@Nullable ResourceKey<Level> dimension) { return Level.OVERWORLD.equals(dimension) || NewWorld.WORLD.equals(dimension); }

    /** The flare over {@code level} (a server's), or {@link #NONE}. */
    public static FlareSky over(@Nullable Level level) {
        MinecraftServer server = level == null ? null : level.getServer();
        if (server == null || !sunlit(level.dimension())) return NONE;
        if (level.dimension() == Level.OVERWORLD) {
            FlareData data = FlareData.get(server);
            return data.begun() ? new FlareSky(Kind.OLD, data.progress(), data.swelter()) : NONE;
        }
        return FlareWatch.sky(server);
    }

    public boolean any() { return kind != Kind.NONE; }
    /** How strong the sun's heat is, 0 to 1. */
    public float heat() { return FlareGeometry.heat(progress); }
    public boolean hit() { return progress >= 1; }
}
