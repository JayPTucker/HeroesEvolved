package com.jayptucker.heroesevolved.guidance;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** Personal hint preferences and receipts, saved with the player and copied on death. */
public record GuidanceData(boolean enabled, long seen) {
    public static final Codec<GuidanceData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.BOOL.optionalFieldOf("enabled", true).forGetter(GuidanceData::enabled),
            Codec.LONG.optionalFieldOf("seen", 0L).forGetter(GuidanceData::seen)
    ).apply(i, GuidanceData::new));

    // These numbers are save data: append new hints without changing existing IDs.
    public enum Hint {
        WELCOME(0, "start"), AWAKENED(1, "controls"), STAMINA(2, "growth"),
        SKILLS(3, "growth"), STYLE(4, "combat"), PORTAL(5, "portal"),
        DISTRESS(6, null), EVOLVE(7, "growth"), TEAM(8, "team"), GIFTS(9, "gear"), SUPER(10, "combat"),
        MOVEMENT(11, "combat"),
        /** Worldwalking's: what a seam is for, with the first one open; and the hilt, once it answers (from Level 20). */
        SEAMS(12, null), BROKEN_BLADE(13, null),
        /** The new world's other powers', each when its moment first comes ({@link Context#own}): Redshift's late images, which way
         *  a Shade's shadow falls, the first thing an Entropy made old, an Overgrowth's plant in blossom, what a Heavyweight's
         *  load does, One More with every place full, and a friend near with another of these powers ({@code newpower/Together}). */
        LATE_LIGHT(14, null), SHADOWS(15, null), OLD_THINGS(16, null), RIPE(17, null), LOAD(18, null), ONE_MORE(19, null), TOGETHER(20, null),
        /** The new world's, each when it first comes up, power or no power: on their feet after the fall, in a town, and with
         *  one of the tall ones in sight ({@link #HERE}). */
        LANDING(21, null), FIRST_TOWN(22, null), TALL_ONES(23, null),
        /** Duplication's: what being more than one means, the first time another of them is out ({@link #OWN}). */
        SELVES(24, null),
        /** A Mirage's: the first lie of theirs that is believed all the way. */
        BELIEF(25, null),
        /** The two old powers made again ({@code newpower/Remade}): Electrokinesis's first line and Vibe's first ring, somebody
         *  else's line on you (whatever your own power), and a Vibe who has just fallen a long way ({@link #OWN}). */
        CIRCUIT(26, null), BEAT(27, null), THEIR_LINE(28, null), FELL(29, null),
        /** Space-Time's: the first second on the dial, the first cut Hiro's sword leaves hanging, and the dial full with the
         *  thirteenth mark lit. */
        SECONDS(30, null), HANGING(31, null), THIRTEENTH(32, null),
        /** The first time somebody wears a whole charged set of Eclipse armour: the key it has ({@code helix/Totality}). */
        TOTALITY(33, null),
        /** The first time somebody stands in a ring of fire's light ({@code events/Ringlight}). */
        RINGLIT(34, null),
        /** The first relic somebody has in a hand or on that isn't their own power's: the key it has for them ({@code relic/RelicMoves}). */
        RELIC(35, null);

        /** The new powers' own notes, in the order they are given. */
        private static final java.util.List<Hint> OWN = java.util.List.of(LATE_LIGHT, SHADOWS, OLD_THINGS, BELIEF, RIPE, LOAD, ONE_MORE, THEIR_LINE, CIRCUIT, BEAT, FELL, SECONDS, HANGING, THIRTEENTH, TOGETHER, SELVES);

        /** The new world's notes, the Eclipse armour's and the relics', power or no power, the pressing one first. They come before any other: whoever needs them has just lost everything else. */
        private static final java.util.List<Hint> HERE = java.util.List.of(TALL_ONES, RINGLIT, TOTALITY, RELIC, LANDING, FIRST_TOWN);

        public final int id;
        /** The chapter the note belongs to, or null when the book has none: a village's call is the world after the
         *  explosion, which Chandra never wrote about (December 19, 2026). */
        public final String topic;
        Hint(int id, String topic) { this.id = id; this.topic = topic; }
        public String key() { return "guide.heroesevolved.hint." + name().toLowerCase(java.util.Locale.ROOT); }
        /** Its words where they are read: nobody can walk to the bunker's chest from the {@code newWorld}, so the first one there says how the book is made. */
        public String key(boolean newWorld) { return this == WELCOME && newWorld ? key() + "_new_world" : key(); }
        public static Hint byId(int id) {
            for (Hint hint : values()) if (hint.id == id) return hint;
            return null;
        }
    }

    public static GuidanceData empty() { return new GuidanceData(true, 0); }
    /** Observations use existing client state; no second set of gameplay eligibility rules. */
    public record Context(boolean portal, boolean awake, boolean needsRest, boolean distress,
                          boolean skills, boolean styled, boolean evolve, boolean playmate, boolean gifts, boolean classes,
                          boolean mover, boolean seams, boolean sword, java.util.Set<Hint> own) {
        /** {@code playmate}: another player is near and you are on no team, so your powers would treat them as anyone else.
         *  {@code gifts}: a coat or armour has opened but is on no key.
         *  {@code classes}: a class can be chosen (from awakening). Its note comes before the skills note, because no
         *  skill can be learned until a class is chosen.
         *  {@code mover}: a fighting style or Flight, whose dodges, rolls and backflip are Movement (Left Alt) with a
         *  direction; the note reaches flyers (who never get the style note) and players who read it before the
         *  taps became a held key (December 2026).
         *  {@code seams}: a Worldwalker with one of their own seams open. {@code sword}: a Worldwalker the hilt answers, carrying it.
         *  {@code own}: the notes of a new power, or of the new world, whose moment has come. */
        public Context(boolean portal, boolean awake, boolean needsRest, boolean distress, boolean skills, boolean styled,
                       boolean evolve, boolean playmate, boolean gifts, boolean classes, boolean mover, boolean seams, boolean sword) {
            this(portal, awake, needsRest, distress, skills, styled, evolve, playmate, gifts, classes, mover, seams, sword, java.util.Set.of());
        }
        /** Somebody awake whose power's own notes are due, and nothing else. */
        public static Context of(Hint... own) {
            return new Context(false, true, false, false, false, false, false, false, false, false, false, false, false, java.util.Set.of(own));
        }
        public Context(boolean portal, boolean awake, boolean needsRest, boolean distress, boolean skills, boolean styled,
                       boolean evolve, boolean playmate, boolean gifts, boolean classes, boolean mover) {
            this(portal, awake, needsRest, distress, skills, styled, evolve, playmate, gifts, classes, mover, false, false);
        }
        public Context(boolean portal, boolean awake, boolean needsRest, boolean distress, boolean skills, boolean styled,
                       boolean evolve, boolean playmate, boolean gifts, boolean classes) {
            this(portal, awake, needsRest, distress, skills, styled, evolve, playmate, gifts, classes, false);
        }
        public Context(boolean portal, boolean awake, boolean needsRest, boolean distress, boolean skills, boolean styled,
                       boolean evolve, boolean playmate, boolean gifts) {
            this(portal, awake, needsRest, distress, skills, styled, evolve, playmate, gifts, false);
        }
        public Context(boolean portal, boolean awake, boolean needsRest, boolean distress, boolean skills, boolean styled,
                       boolean evolve, boolean playmate) {
            this(portal, awake, needsRest, distress, skills, styled, evolve, playmate, false);
        }
        public Context(boolean portal, boolean awake, boolean needsRest, boolean distress, boolean skills, boolean styled, boolean evolve) {
            this(portal, awake, needsRest, distress, skills, styled, evolve, false);
        }
    }

    public Hint next(Context c) {
        if (!enabled) return null;
        if (c.portal && !hasSeen(Hint.PORTAL)) return Hint.PORTAL;
        for (Hint hint : Hint.HERE) if (c.own.contains(hint) && !hasSeen(hint)) return hint;
        if (c.awake && c.needsRest && !hasSeen(Hint.STAMINA)) return Hint.STAMINA;
        if (c.distress && !hasSeen(Hint.DISTRESS)) return Hint.DISTRESS;
        if (!hasSeen(Hint.WELCOME)) return Hint.WELCOME;
        if (!c.awake) return null;
        if (!hasSeen(Hint.AWAKENED)) return Hint.AWAKENED;
        if (c.seams && !hasSeen(Hint.SEAMS)) return Hint.SEAMS;
        if (c.sword && !hasSeen(Hint.BROKEN_BLADE)) return Hint.BROKEN_BLADE;
        for (Hint hint : Hint.OWN) if (c.own.contains(hint) && !hasSeen(hint)) return hint;
        if (c.playmate && !hasSeen(Hint.TEAM)) return Hint.TEAM;
        if (c.classes && !hasSeen(Hint.SUPER)) return Hint.SUPER;
        if (c.skills && !hasSeen(Hint.SKILLS)) return Hint.SKILLS;
        if (c.styled && !hasSeen(Hint.STYLE)) return Hint.STYLE;
        if (c.mover && !hasSeen(Hint.MOVEMENT)) return Hint.MOVEMENT;
        if (c.evolve && !hasSeen(Hint.EVOLVE)) return Hint.EVOLVE;
        if (c.gifts && !hasSeen(Hint.GIFTS)) return Hint.GIFTS;
        return null;
    }

    public boolean hasSeen(Hint hint) { return (seen & (1L << hint.id)) != 0; }
    public GuidanceData mark(Hint hint) { return new GuidanceData(enabled, seen | (1L << hint.id)); }
    public GuidanceData enabled(boolean value) { return new GuidanceData(value, seen); }
}
