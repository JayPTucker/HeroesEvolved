package com.jayptucker.heroesevolved.redshift;

import com.jayptucker.heroesevolved.sounds.ModSounds;
import net.minecraft.sounds.SoundEvent;

/**
 * Redshift's own sounds, made in {@code tools/generate-redshift-audio.py}: rushing air, a note that drops as it goes by,
 * and one deep thump when the light gets home. Each has one meaning wherever it plays.
 */
public final class RedshiftSounds {
    /** A body going past. */
    public static final SoundEvent PASS = of("pass");
    /** Round something, and off. */
    public static final SoundEvent SWING = of("swing");
    /** Dead still from full speed: everything else arrives after. */
    public static final SoundEvent STOP = of("stop");
    /** The light has set off down the road. */
    public static final SoundEvent COMING = of("coming");
    /** An image going through somebody. */
    public static final SoundEvent THROUGH = of("through");
    /** An image home. */
    public static final SoundEvent HOME = of("home");
    /** A blow that met only light. */
    public static final SoundEvent LATE = of("late");
    /** The front let go, and what it meets. */
    public static final SoundEvent FRONT = of("front");
    /** Things dragged along behind. */
    public static final SoundEvent WAKE = of("wake");
    /** Light held back: everything sinks an octave; and time picking up again. */
    public static final SoundEvent SLOW = of("slow"), RESUME = of("resume");
    /** A full speed reached; the Starbow closed. */
    public static final SoundEvent READY = of("ready");
    /** Past red: the last of the light stretched out of hearing. */
    public static final SoundEvent PAST_RED = of("past_red");
    /** A shutter. */
    public static final SoundEvent SHUTTER = of("shutter");
    /** A foot planted on a hard turn. */
    public static final SoundEvent SCUFF = of("scuff");

    private RedshiftSounds() {}

    private static SoundEvent of(String name) { return ModSounds.redshift(name).get(); }
}
