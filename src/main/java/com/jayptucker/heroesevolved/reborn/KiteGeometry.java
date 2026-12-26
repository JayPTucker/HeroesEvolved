package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.guynorman.GuyGeometry;
import com.jayptucker.heroesevolved.guynorman.GuyMotion;
import com.jayptucker.heroesevolved.outpost.OutpostStructure;
import com.jayptucker.heroesevolved.story.dialogue.DialogueTiming;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.turning.Masts;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * The numbers of the two films at the third mast (docs/volume-two-chapter-two.md, "The third mast"): what the server ({@link ThirdMast}) and the
 * lens ({@code client/reborn/KiteFilm}) both read. The first is {@link Comes}: the third light goes up, and something takes hold of it and winds it
 * in like the string of a kite, until he has the end of it in his palm and there is nobody on it; and then he sees who is standing there. The second
 * is {@link Goes}: they have made him let go, the light finds the place it was meant for, and he goes after it.
 */
public final class KiteGeometry {
    private KiteGeometry() {}

    public enum Who { GUYNORMAN, PETER, CLAIRE }
    /** What {@code who} says (Peter and Claire are on the radio), and when it comes up. */
    public record Line(int at, Who who, String text) {
        /** When all of it has been typed out, and when the box is done with it. */
        public int said() { return at + DialogueTiming.ticks(text); }
        public int read() { return at + Speech.ticks(text); }
    }

    // ------------------------------------------------------------------ where

    /** The floor of a relay station, in its own drawing (tools/generate-outposts.py, {@code relay}): all of it happens in the yard before the hut, which is flat on any hill. */
    private static final double FLOOR = 1;
    /** Where he stands and winds, and the middle of the mast; how high its lamp is over its foot, and how high its light goes. */
    public static final double[] HIS = {15.2, 4}, MAST = {14.5, 11.5};
    public static final double LAMP = 33, HIGH = 150;
    /** Where they stand and see it, and where they have thrown themselves once his fist has come down. */
    private static final double[][] CROWD = {{8.2, 3.9}, {7, 5.5}, {6.9, 2.3}, {5.7, 4.1}, {5.4, 5.8}, {5.3, 2.5}, {4.2, 3.6}, {4, 5.2}},
            CLEAR = {{6.2, 2.6}, {6, 5.4}, {4.6, 3.9}, {4.4, 1.9}, {4, 5.8}, {3, 3}, {2.8, 4.9}, {2.2, 2}};

    public static Vec3 at(OutpostStructure.Site site, double x, double z, double up) { return site.point(x, FLOOR + up, z); }
    public static Vec3 his(OutpostStructure.Site site) { return at(site, HIS[0], HIS[1], 0); }
    public static Vec3 foot(OutpostStructure.Site site) { return Vec3.atBottomCenterOf(Masts.foot(site)); }
    public static Vec3 lamp(OutpostStructure.Site site) { return foot(site).add(0, LAMP, 0); }
    public static Vec3 crowd(OutpostStructure.Site site, int i) { double[] on = CROWD[i % CROWD.length]; return at(site, on[0], on[1], 0); }
    public static Vec3 clear(OutpostStructure.Site site, int i) { double[] on = CLEAR[i % CLEAR.length]; return at(site, on[0], on[1], 0); }
    /** The way he looks from there, at the mast and at them, in degrees. */
    public static float yaw(Vec3 from, Vec3 to) { return (float) (Mth.atan2(-(to.x - from.x), to.z - from.z) * Mth.RAD_TO_DEG); }
    public static float atThem(OutpostStructure.Site site) { return yaw(his(site), crowd(site, 0)); }
    /** Where his fist comes down between him and them. */
    public static Vec3 fist(OutpostStructure.Site site) { return GuyGeometry.ahead(his(site), atThem(site), GuyMotion.SLAM_AT.z / 16, -GuyMotion.SLAM_AT.x / 16); }

    // ------------------------------------------------------------------ he comes for the light

    public static final class Comes {
        /** The light is up, and shakes; a hand has it; he winds it in; the lens is on the end of it; he has all of it; he sees them; his fist is down; it is over. */
        public static final int UP = 44, SHAKES = 92, HAND = 166, WINDS = 214, FROM = 318, ENDS = 424, SEES = ENDS + GuyMotion.SEES_THEM - 4, FALLS = ENDS + GuyMotion.FALLS, END = FALLS + 34;
        /** Something plucks at it: a little, and more, and then it is a pull. */
        public static final int[] TUGS = {SHAKES + 6, SHAKES + 24, SHAKES + 50, SHAKES + 62};

        public static final Line THREE = new Line(28, Who.CLAIRE, "That's three! Peter, that's three, I can see all of them from the..."),
                SHAKING = new Line(SHAKES + 32, Who.CLAIRE, "...Why's that one shaking?"),
                THERE = new Line(WINDS + 14, Who.GUYNORMAN, "There you are."), AGAIN = new Line(WINDS + 52, Who.GUYNORMAN, "There you are."),
                TEA = new Line(FROM + 12, Who.GUYNORMAN, "Come down, love, your tea's going cold."),
                DONT = new Line(SEES + 6, Who.GUYNORMAN, "Don't stand there!"), DOWN = new Line(SEES + 42, Who.GUYNORMAN, "It comes down again. It always comes down again.");
        public static final List<Line> LINES = List.of(THREE, SHAKING, THERE, AGAIN, TEA, DONT, DOWN);

        /** How much of it is up, how hard it is being plucked, and how far down to his hand it has been brought, 0 to 1. */
        public static double up(double t) { double k = Mth.clamp((t - 4) / (UP - 4), 0, 1); return 1 - Math.pow(1 - k, 3); }
        public static double tug(double t) {
            double most = 0;
            for (int i = 0; i < TUGS.length; i++) if (t >= TUGS[i]) most = Math.max(most, (.35 + .22 * i) * Math.exp(-(t - TUGS[i]) / 13));
            return t >= WINDS ? Math.max(.25, most) : most;
        }
        public static double held(double t) { return GuyGeometry.smooth(HAND - 14, HAND + 16, t); }
        /** How much of it he has wound in. */
        public static double wound(double t) { return Mth.clamp((t - WINDS) / (ENDS - 4 - WINDS), 0, 1); }

        private Comes() {}
    }

    // ------------------------------------------------------------------ he goes after it

    public static final class Goes {
        /** It is out of his hand; it stands over the mast again, and leans; his face; he goes; where it goes to; it is over. */
        public static final int FREE = 4, SKY = 40, FACE = 118, WALKS = 246, FAR = 452, BLACK = 540, END = 552;
        /** The light comes over to where the big mirror is, between these. */
        public static final int LEANS = SKY + 12, LEANT = SKY + 66;
        /** Blocks a tick he goes at. */
        public static final double PACE = .11;

        public static final Line OH = new Line(FACE + 8, Who.GUYNORMAN, "...Oh."), OVER_THERE = new Line(FACE + 62, Who.GUYNORMAN, "You're over there."),
                HOLDING = new Line(WALKS + 14, Who.PETER, "All three of them. They're holding. You've done it. ...Is he still there?"),
                WHERE = new Line(WALKS + 136, Who.CLAIRE, "Where does it go, though? The light. Where does it come down?"),
                NOONDAY = new Line(FAR + 40, Who.PETER, "...Noonday.");
        public static final List<Line> LINES = List.of(OH, OVER_THERE, HOLDING, WHERE, NOONDAY);

        public static double held(double t) { return 1 - GuyGeometry.smooth(FREE, FREE + 9, t); }
        public static double leans(double t) { return GuyGeometry.smooth(LEANS, LEANT, t); }

        private Goes() {}
    }

    public static int end(boolean goes) { return goes ? Goes.END : Comes.END; }
    public static List<Line> lines(boolean goes) { return goes ? Goes.LINES : Comes.LINES; }
}
