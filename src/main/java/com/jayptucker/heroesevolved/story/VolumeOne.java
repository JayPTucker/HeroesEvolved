package com.jayptucker.heroesevolved.story;

/**
 * Whether Volume One is told: the old world's story, which 1.0 was (docs/volume-one/README.md). It isn't. The user, January 1, 2027: "we need to
 * scrap everything from 1.0", and of what Volume Two's work had made again by then, "They won't be active, but we will keep the code just in
 * case for when we redo 1.0 story". So those parts stay, and ask here before they begin by themselves:
 * <ul>
 *     <li>the End: its portal's four offerings, the Living Seal, Sylar's last cut and the black hole ({@code endportal}, {@code endgame});</li>
 *     <li>the way back to Odessa, and the vision before it ({@code time/wayback}, {@code time/intro});</li>
 *     <li>Claire's call and the two companions at home ({@code story/claire}, {@code story/companion});</li>
 *     <li>the old world's eighteen powers, and the Eclipse that wakes them.</li>
 * </ul>
 * <b>Only what begins one asks.</b> Nothing inside them does, so they stay as they were, and whatever calls them by name (a test, a preview)
 * still runs them. {@code -Dheroesevolved.volumeone=true} has a game of yours tell it again; no server's config can.
 */
public final class VolumeOne {
    private static boolean told = Boolean.getBoolean("heroesevolved.volumeone");

    private VolumeOne() {}

    /** Whether the old world's story goes on by itself. */
    public static boolean told() { return told; }

    /** Tests and previews: it is told from here on, or isn't. Returns what it was. */
    public static boolean tell(boolean now) { boolean was = told; told = now; return was; }
}
