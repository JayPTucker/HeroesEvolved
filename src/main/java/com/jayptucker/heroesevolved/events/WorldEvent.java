package com.jayptucker.heroesevolved.events;

import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig;
import com.jayptucker.heroesevolved.config.HeroesEvolvedConfig.Common;
import com.jayptucker.heroesevolved.newworld.NewWorld;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.ModConfigSpec.BooleanValue;

import javax.annotation.Nullable;
import java.util.function.Function;

/**
 * The world events of 1.0 and the new world's own, and the one answer to "may this start by itself here?" ({@link #on}). They belong to the old
 * world: the new world (2.0) has events of its own, so there every one of these is off but the Eclipse, which has a sun of
 * its own there and gives a power to whoever has none ({@code data/EclipseSky}). A few more could run there (they need
 * only a town), so an admin can switch those on; the rest have no switch there because they never happen there.
 * The new world's own (the last two) are on there, and have no switch in the old world.
 * <p>
 * Each switch is a line in the config file, changed in game by {@link WorldEventSettings} (the admin console's two rows,
 * and {@code /heroesevolved events}). A switch only stops an event starting <b>by itself</b>: an admin's own start button
 * or command still works. While Volume One isn't told ({@code story/VolumeOne}) nothing starts by itself in the old world, whatever its switches say.
 */
public enum WorldEvent {
    ECLIPSE("eclipse", "Eclipse", "the sun goes dark at noon every few days and dormant powers are handed out", true),
    AWAKENING("awakenings", "Awakenings", "villagers born with a gift, and gifts waking: renegades and guardians", true),
    GIFTED_RAIDERS("giftedRaiders", "Gifted raiders", "raiders and pillagers who carry a power", true),
    TRAVELLERS("travellers", "Travellers", "pedlars, healers, caravans, refugees and wanderers on the road", true),
    NIGHTS("nights", "The Endborn's nights", "Endborn who come for players on some nights, and watch them from far off on others"),
    FALLEN_LIGHT("fallenLight", "Fallen light", "monsters the old powers woke in, each with a piece of fallen light on it");

    /** Its name in the config file and in commands, on a button, and what it is in a line. */
    public final String id, title, what;
    /** Whether it could happen in the new world at all (it needs only a town and players), so has a switch there. */
    public final boolean reachesNewWorld;
    /** Whether it belongs to the new world, and so has no switch in the old one. */
    public final boolean onlyNewWorld;
    /** The old world's switch where the config already had one, in another section; null: one made for it here. */
    private final @Nullable Function<Common, BooleanValue> older;

    WorldEvent(String id, String title, String what, boolean reachesNewWorld) { this(id, title, what, reachesNewWorld, null); }

    /** One of the new world's own. */
    WorldEvent(String id, String title, String what) { this(id, title, what, true, true, null); }

    WorldEvent(String id, String title, String what, boolean reachesNewWorld, @Nullable Function<Common, BooleanValue> older) {
        this(id, title, what, reachesNewWorld, false, older);
    }

    WorldEvent(String id, String title, String what, boolean reachesNewWorld, boolean onlyNewWorld, @Nullable Function<Common, BooleanValue> older) {
        this.id = id;
        this.title = title;
        this.what = what;
        this.reachesNewWorld = reachesNewWorld;
        this.onlyNewWorld = onlyNewWorld;
        this.older = older;
    }

    /** Whether it is on in the new world unless an admin turns it off. */
    public boolean onInNewWorld() { return this == ECLIPSE || onlyNewWorld; }

    /** Whether the config needs a new line for its switch in the old world. */
    public boolean needsOldSwitch() { return older == null && !onlyNewWorld; }

    /** Its switch in the new world ({@code inNewWorld}) or the old one; null where it never happens. */
    public @Nullable BooleanValue setting(boolean inNewWorld) {
        Common config = HeroesEvolvedConfig.COMMON;
        if (inNewWorld) return config.newWorldEvents.get(this);
        return older != null ? older.apply(config) : config.oldWorldEvents.get(this);
    }

    /** Whether it may start by itself in {@code level}: ask this wherever one of these events rolls, and nothing else. */
    public boolean on(Level level) {
        boolean inNewWorld = NewWorld.is(level);
        if (!inNewWorld && !com.jayptucker.heroesevolved.story.VolumeOne.told()) return false;
        BooleanValue setting = setting(inNewWorld);
        return setting != null && setting.get();
    }
}
