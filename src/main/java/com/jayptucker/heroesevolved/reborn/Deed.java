package com.jayptucker.heroesevolved.reborn;

/**
 * Something Volume Two, Chapter One remembers a player for: the Journal's objective it marks ({@code journal/Objectives},
 * by the same id) and the story's Mastery for it (docs/volume-two-chapter-one.md, "Pace"). Given by
 * {@link Reborn#credit}, once each, and kept until their new power is awake to learn from it.
 */
public enum Deed {
    TOWN("reborn_town", Beat.TOWN, 0, true),
    TOGETHER("reborn_together", Beat.TOWN, 0, false),
    TABLE("", Beat.TOWN, 100, false),
    TOUR("reborn_tour", Beat.PATCHED, 0, false),
    GIRDERS("", Beat.TOUR, 200, false),
    NIGHT("reborn_night", Beat.LOW, 300, false),
    LIGHT("reborn_light", Beat.LOW, 300, false),
    CALL("reborn_call", Beat.CALL, 0, false),
    NAME("reborn_name", Beat.SHIP, 300, false),
    /** (Its fight pays 160 more each time it is beaten, dungeon/Freighter: 600 the first.) */
    NAVIGATOR("reborn_navigator", Beat.ABOARD, 440, true),
    GLASS("reborn_glass", Beat.GLASS, 400, false),
    CASE("reborn_case", Beat.HALL, 300, false),
    REACH("reborn_reach", Beat.RUN, 500, false);

    /** The objective it does, or "". */
    public final String objective;
    /** The beat from which the Journal lists that objective: not before, or the list would tell the story. */
    public final Beat from;
    public final int mastery;
    /** Whether anything gives it yet: until then nobody is asked for it. */
    public final boolean built;

    Deed(String objective, Beat from, int mastery, boolean built) {
        this.objective = objective;
        this.from = from;
        this.mastery = mastery;
        this.built = built;
    }

    /** The one that does the objective {@code id}, or null. */
    public static @org.jetbrains.annotations.Nullable Deed doing(String id) {
        for (Deed d : values()) if (!d.objective.isEmpty() && d.objective.equals(id)) return d;
        return null;
    }
}
