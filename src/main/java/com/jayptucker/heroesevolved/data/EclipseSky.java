package com.jayptucker.heroesevolved.data;

import com.jayptucker.heroesevolved.newworld.NewWorld;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

/**
 * Whose sun an Eclipse crosses: the old world's, or the new world's own (2.0). Each keeps its own Eclipse, calendar and
 * moon, on the one clock both worlds share; everything that asks about an Eclipse asks about one of these two.
 */
public enum EclipseSky {
    OLD(Level.OVERWORLD, "heroesevolved_eclipse"), NEW(NewWorld.WORLD, "heroesevolved_new_eclipse");

    /** The one dimension whose sky it is seen in: only there is it dark, and only there do powers fall silent. */
    public final ResourceKey<Level> dimension;
    /** Its saved data's name. */
    final String data;

    EclipseSky(ResourceKey<Level> dimension, String data) { this.dimension = dimension; this.data = data; }

    /** The sun the people of {@code level} live under, seen from there or not: the new world's three dimensions, and everywhere else. */
    public static EclipseSky of(Level level) { return NewWorld.is(level) ? NEW : OLD; }

    /** The sun in {@code level}'s own sky, or null where there is none to go dark (a Nether, an End, a story place). */
    public static @Nullable EclipseSky over(Level level) {
        for (EclipseSky sky : values()) if (sky.dimension.equals(level.dimension())) return sky;
        return null;
    }
}
