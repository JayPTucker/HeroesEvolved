package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.story.dialogue.DialogueTiming;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The numbers of Claire's coming home to Peter's shop (docs/volume-two-chapter-two.md, "The crash site and the reunion"): what
 * the server ({@link Reunion}), the lens ({@code client/reborn/ReunionFilm}) and the drawing ({@code client/effects/setpiece/ReunionArt})
 * all read. The words are here too, because everything in it waits for them: each line comes when the one before has been read
 * ({@link Speech#ticks}), and each beat hangs on a line. Every place is in the shop's own drawing
 * ({@code tools/generate-town-buildings.py}, {@code general_store}; its door is x 12, z 2, and the way in from it runs down z).
 */
public final class ReunionGeometry {
    private ReunionGeometry() {}

    public enum Who { PETER, CLAIRE }
    /** What {@code who} says, and when it comes up. */
    public record Line(int at, Who who, String text) {
        /** When all of it has been typed out, and when the box is done with it. */
        public int said() { return at + DialogueTiming.ticks(text); }
        public int read() { return at + Speech.ticks(text); }
    }

    /** When it comes in by the hilt's door: she looks through it at an old man's back; the picture goes black; the bell over the shop's door. */
    public static final int LOOKS = 0, GOES = 74, DARK = 84, BELL = 104, LIGHT = 118;

    // ---- the words, in order; what hangs on them is named below
    private static final List<Line> ALL = new ArrayList<>();
    private static int next = LIGHT + 10;
    private static Line line(Who who, String text, int after) {
        // (The same one going on needs less: the next line comes up in the box they already have.)
        Line l = new Line(next, who, text);
        ALL.add(l);
        next = l.read() + after;
        return l;
    }
    public static final Line SHUT = line(Who.PETER, "We're shut.", 2), SIGN = line(Who.CLAIRE, "It says Bennet on the sign.", 72), LATE = line(Who.PETER, "...You're late.", 6),
            PETER = line(Who.CLAIRE, "Peter?", 26), OLD = line(Who.CLAIRE, "...You're old.", 10), ARM = line(Who.PETER, "I had you by the arm. I had you, and then I didn't.", 2),
            NOW = line(Who.CLAIRE, "You had me by the arm just now.", 78),
            YEARS = line(Who.PETER, "Nine years I went out looking. Every light that came down. And then I put your name on a sign and I waited.", -16),
            NEVER = line(Who.PETER, "I never thought I'd see you again.", 10), ANY = line(Who.PETER, "I never thought I'd see any of us again.", 34),
            FINE = line(Who.CLAIRE, "It's fine. It's just being slow.", 2), GONE = line(Who.PETER, "It isn't being slow. Claire, listen to me. It's gone. Mine went too. You can't heal any more.", 14),
            CAREFUL = line(Who.PETER, "You cut it, it stays cut. You fall, it breaks. You have to be careful. You have to be like everybody else.", 8),
            HOW = line(Who.CLAIRE, "I don't know how to do that.", 8), SHOW = line(Who.PETER, "I've had forty-one years' practice. I'll show you.", 6),
            STITCHES = line(Who.PETER, "That needs stitches. There's only one man in town who can do it.", 4), ANYWAY = line(Who.PETER, "And you've got to go and see him anyway.", 4);
    public static final List<Line> LINES = List.copyOf(ALL);

    // ---- the beats
    /** The string goes out of his hands as she says the name; he doesn't turn round for a long time; and then he does, and comes to her. */
    public static final int DROPS = SIGN.said() - 4, TURNS = PETER.said() + 6, COMES = ARM.at;
    /** His hand goes over his eyes; she has hold of him; they let go; he looks past her; he sees her sleeve, and has her hand. */
    public static final int WEEPS = NOW.said() + 4, HUG = WEEPS + 22, PARTS = NEVER.at - 10, PAST = ANY.at - 8, SEES = ANY.read() - 14, TAKES = SEES + 12;
    /** He looks at what one of them is carrying; it is over. */
    public static final int SCARF = STITCHES.read() - 8, END = ANYWAY.read() + 18;

    // ---- where
    /** Where he stands winding string, with his back to the door, where he comes to, and how far off he holds her to look at her; she inside the door, and a step on. */
    public static final Vec3 HIS = new Vec3(12.5, 1, 6.35), COMES_TO = new Vec3(12.5, 1, 5.02), HOLDS = new Vec3(12.5, 1, 5.24), HERS = new Vec3(12.5, 1, 3.75), STEP = new Vec3(12.5, 1, 4.16);
    /** What he looks at while he winds; and the counter's end of the room, where all of them stand. */
    public static final Vec3 GOODS = new Vec3(12.5, 2, 9.2), ROOM = new Vec3(8.9, 2.4, 5.6);
    /** Where the players stand once they are in: whoever has the scarf first. */
    private static final double[][] PLAYERS = {{9.3, 5.1}, {8.4, 4.4}, {8.2, 6.0}, {9.7, 6.5}, {7.4, 5.2}, {7.5, 6.9}, {8.8, 7.4}, {7.3, 4.2}};
    public static Vec3 player(int i) { double[] at = PLAYERS[i % PLAYERS.length]; return new Vec3(at[0] + (i >= PLAYERS.length ? .3 : 0), 1, at[1]); }

    /** How far back from the hilt's door she stops to look through it. */
    public static final double SHORT = 1.7;

    // ---- the string
    /** The ball in the crook of his hand while he winds; the floor by his feet; and by hers, where it fetches up. */
    private static final Vec3 HELD = new Vec3(12.62, 2.12, 6.72), FLOOR = new Vec3(12.78, 1.12, 6.2), STOPS = new Vec3(12.86, 1.12, 4.3);
    public static final double BALL = .13;
    /** How long it falls for, and how long it rolls. */
    private static final int FALLS = 7, ROLLS = 46;
    /** Where the ball is at {@code t}, and ({@link #rolled}) how far it has turned over, in blocks along the floor. */
    public static Vec3 ball(float t) {
        if (t < DROPS) return HELD.add(.012 * Mth.sin(t * .42F), .012 * Mth.cos(t * .42F), 0);
        float falls = (t - DROPS) / FALLS;
        if (falls < 1) return new Vec3(Mth.lerp(falls, HELD.x, FLOOR.x), Mth.lerp(falls * falls, HELD.y, FLOOR.y), Mth.lerp(falls, HELD.z, FLOOR.z));
        float k = rolls(t), hop = Mth.clamp((t - DROPS - FALLS) / 8, 0, 1);
        return FLOOR.lerp(STOPS, k).add(.09 * Mth.sin(k * 5), .16 * hop * (1 - hop), 0);
    }
    private static float rolls(float t) { float k = Mth.clamp((t - DROPS - FALLS) / ROLLS, 0, 1); return 1 - (1 - k) * (1 - k); }
    public static double rolled(float t) { return rolls(t) * FLOOR.distanceTo(STOPS); }

    /** Whoever is speaking at {@code t}, or was last; null before anybody has. */
    public static Line speaking(float t) {
        Line last = null;
        for (Line l : LINES) if (l.at <= t) last = l;
        return last;
    }
}
