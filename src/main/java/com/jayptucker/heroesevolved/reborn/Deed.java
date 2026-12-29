package com.jayptucker.heroesevolved.reborn;

/**
 * Something Volume Two remembers a player for: the Journal's objective it marks ({@code journal/Objectives},
 * by the same id) and the story's Mastery for it (docs/volume-two-chapter-one.md, "Pace"; from {@link #CRASH} on, Chapter Two's). Given by
 * {@link Reborn#credit}, once each, and kept until their new power is awake to learn from it.
 */
public enum Deed {
    TOWN("reborn_town", Beat.TOWN, 0, null),
    TOGETHER("reborn_together", Beat.TOWN, 0, null),
    TABLE("", Beat.TOWN, 100, null),
    TOUR("reborn_tour", Beat.PATCHED, 0, Beat.GIRDERS),
    GIRDERS("", Beat.TOUR, 200, null),
    NIGHT("reborn_night", Beat.LOW, 300, null),
    LIGHT("reborn_light", Beat.TRACKER, 300, null),
    CALL("reborn_call", Beat.CALL, 0, Beat.TRACKER),
    NAME("reborn_name", Beat.SHIP, 300, Beat.ABOARD),
    /** (Its fight pays 160 more each time it is beaten, dungeon/Freighter: 600 the first.) */
    NAVIGATOR("reborn_navigator", Beat.ABOARD, 440, null),
    GLASS("reborn_glass", Beat.GLASS, 400, Beat.FAR),
    /** (The fight pays for itself: a skill point, and his Glass.) */
    YARD("reborn_yard", Beat.NOONDAY, 200, Beat.HALL),
    CASE("reborn_case", Beat.HALL, 200, Beat.RUN),
    REACH("reborn_reach", Beat.RUN, 400, Beat.AFTER),
    /** Whoever stood at the end of the furrow when nothing was left listening there. */
    CRASH("reborn_crash", Beat.FALL, 600, Beat.CLAIRE),
    BELL("reborn_bell", Beat.CLAIRE, 400, Beat.HOME),
    /** Whoever sat at his table when he was told, and whoever read what he left on the walls under it. */
    SUPPER("reborn_supper", Beat.HOME, 300, Beat.QUIET),
    BELOW("reborn_below", Beat.DOWN, 400, Beat.PLAN),
    /** Whoever was in the street when it struck six. */
    SIX("reborn_six", Beat.NIGHT, 500, Beat.TAKEN),
    /** (Its fight pays 160 more each time, as the Navigator's does.) */
    KEEPER("reborn_keeper", Beat.TAKEN, 440, null),
    /** Whoever stood outside Peter's and counted them in. */
    COUNTED("reborn_counted", Beat.MORNING, 300, Beat.COUNTED),
    /** Whoever got everybody off the 9:14 ({@link RedLamp}; its fight pays 170 more each time). */
    LAMP("reborn_lamp", Beat.COUNTED, 430, null),
    /** Whoever was at the third mast when he let go of its light. */
    KITE("reborn_kite", Beat.MASTS, 440, Beat.FOLLOWS),
    /** Whoever was at Noonday when the shield went all the way round. */
    HELD("reborn_held", Beat.FOLLOWS, 700, Beat.WORN),
    /** Whoever was at supper in the barn. */
    SUPPED("reborn_supped", Beat.WORN, 300, Beat.MENDING);

    /** The objective it does, or "". */
    public final String objective;
    /** The beat from which the Journal lists that objective: not before, or the list would tell the story. */
    public final Beat from;
    public final int mastery;
    /** The beat by which it is over for good, or null: whoever wasn't there for it is never sent to do it after that (Lily shows nobody round once she has gone). */
    public final @org.jetbrains.annotations.Nullable Beat over;

    Deed(String objective, Beat from, int mastery, @org.jetbrains.annotations.Nullable Beat over) {
        this.objective = objective;
        this.from = from;
        this.mastery = mastery;
        this.over = over;
    }

    /** The one that does the objective {@code id}, or null. */
    public static @org.jetbrains.annotations.Nullable Deed doing(String id) {
        for (Deed d : values()) if (!d.objective.isEmpty() && d.objective.equals(id)) return d;
        return null;
    }
}
