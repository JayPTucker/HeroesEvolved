package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.guynorman.GuyGeometry;
import com.jayptucker.heroesevolved.outpost.OutpostStructure;
import com.jayptucker.heroesevolved.outpost.OutpostStructure.Site;
import com.jayptucker.heroesevolved.story.dialogue.DialogueTiming;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.turning.NoonGeometry;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * The last night at Noonday (docs/volume-two-chapter-two.md, "The last night"): every place, number and beat of it that the server
 * ({@link LastNight}), its films ({@code client/reborn/LastNightFilm}) and its drawing ({@code client/effects/setpiece/LastNightArt}) all read.
 * Places are points of Noonday's own drawing, as in {@link TowerGeometry}: people stand at 17 in the yard and at 33 on the balcony.
 * <p>
 * One picture runs through all of it: <b>two people with their arms held out, and a gap between them.</b> It is Guynorman's drawing (downstairs, chapter
 * two), it is how the two of them stand here with Lily's door between them, it is the shape of the hole the shield tears in, and it is what is left
 * at the end, with a candle in it. Nobody says so.
 */
public final class LastNightGeometry {
    private LastNightGeometry() {}

    // ------------------------------------------------------------------ where

    /** The balcony's floor, and the middle of the yard. */
    public static final double UP = TowerGeometry.FLOOR, YARD = NoonGeometry.FLOOR;
    public static final Vec3 CENTRE = new Vec3(NoonGeometry.CX, YARD, NoonGeometry.CZ);
    /** Where the two of them stand, one at each end of the balcony with Lily's door between, and how near that is to be in it. Aurora's is the north one. */
    public static final Vec3 AURORA = new Vec3(11, UP, 50.3), SUNBORN = new Vec3(11, UP, 58.7);
    public static final double RING = 1.9;
    /** What he has laid before her door: a plate, and a candle. */
    public static final Vec3 PLATE = new Vec3(12.5, UP, 54.5), DOOR = new Vec3(14, UP + 1.6, 54.5);
    /** The big mirror on the crown, its foot, and where he crouches at it with his arm round her light. */
    public static final Vec3 MIRROR = new Vec3(20.5, 49.5, 54.5), GLASS = new Vec3(20.5, 49, 52.6), CROWN = new Vec3(20.5, 45, 50.2);
    /** The floor of light the shield spreads out from the balcony: its middle, how far it goes, and how far from the middle he goes on it. */
    public static final Vec3 LIGHT = new Vec3(1.5, UP, 54.5);
    public static final double WIDE = 13.5, HIS = 9.5;
    /** The balcony's rail, which the arm takes with it: its column, and from where to where. */
    public static final int RAIL = 8, RAIL_FROM = 49, RAIL_TO = 60;
    /** Where they stand when it comes to it: side by side before her door with their backs to it, as far apart as somebody would take up. */
    public static final Vec3 HERS = new Vec3(10.6, UP, 52.6), THEIRS = new Vec3(10.6, UP, 56.4);
    /** Where he is at her door, as far as he gets from it, and where he is laid down; whoever takes the shard out of him, on their way to him and there; and whoever is under him. */
    public static final Vec3 AT_DOOR = new Vec3(10.1, UP, 54.5), OFF_IT = new Vec3(4.6, UP, 54.5), LAID = new Vec3(2.8, YARD, 47.2), TAKES_FROM = new Vec3(6.4, UP, 58.6), TAKES = new Vec3(11.4, UP, 57.3), UNDER = new Vec3(4.7, YARD, 47.4);
    /** Where the arm drags him from in the yard, and to; the foot of the tower's own wall under the end of the balcony; and the rail it goes over. */
    public static final Vec3 LIES = new Vec3(17.5, YARD, 9), DRAGS = new Vec3(15.2, YARD, 20), FACE = new Vec3(15.4, 21.5, 47.1), OVER = new Vec3(10, UP + 1.5, 46.9);
    /** The gate, where two people came to look for them. */
    public static final Vec3 CLAIRE = new Vec3(20.9, YARD, 1.6), PETER = new Vec3(19.2, YARD, .9);

    /** Where everybody stands as it begins, behind each other in the yard with their backs to the gate; where the ones who fight him are put, in the yard and on the light. */
    private static final double[][] CROWD = {{20.5, 6.2}, {18.9, 5.6}, {22.2, 5.5}, {17.4, 6.4}, {23.7, 6.3}, {19.7, 4.2}, {21.5, 4.1}, {17.9, 4.3}}, ON = {{4.5, 50.2}, {4.5, 58.8}, {6.6, 54.5}, {6.8, 51.5}, {6.8, 57.5}, {2.5, 47.5}, {2.5, 61.5}, {7, 48.9}};
    public static Vec3 crowd(int i) { double[] at = CROWD[i % CROWD.length]; return new Vec3(at[0], YARD, at[1]); }
    /** Where the ones who fight him are put in the yard: across the gate end of it, clear of the middle. */
    private static final double[][] BELOW = {{20.5, 3.4}, {17.2, 4}, {23.8, 4}, {14.4, 5.4}, {26.6, 5.4}, {20.5, 1.8}, {12, 7.4}, {29, 7.4}}, BY = {{12.2, 54.2}, {10.4, 52.8}, {10.4, 56.2}, {9.6, 54.5}, {12.4, 52.4}, {12.4, 56.6}};
    public static Vec3 yard(int i) { double[] at = BELOW[i % BELOW.length]; return new Vec3(at[0], YARD, at[1]); }
    /** Where they stand round the two of them when it is over. */
    public static Vec3 by(int i) { double[] at = BY[i % BY.length]; return new Vec3(at[0], UP, at[1]); }
    /** Out of the way at either end of the balcony, while it is only about the two of them. */
    public static Vec3 aside(int i) { double[] at = ASIDE[i % ASIDE.length]; return new Vec3(at[0], UP, at[1]); }
    private static final double[][] ASIDE = {{12.4, 49.9}, {12.4, 59.2}, {9.4, 49.8}, {9.4, 59.3}, {11, 49.7}, {11, 59.4}};
    /** Where the arm sets him down, up there. */
    public static final Vec3 HIS_PLACE = new Vec3(2.4, UP, 54.5);
    public static Vec3 on(int i) { double[] at = ON[i % ON.length]; return new Vec3(at[0], UP, at[1]); }

    public static Vec3 at(Site site, Vec3 in) { return site.point(in.x, in.y, in.z); }
    public static Vec3 at(Site site, double x, double y, double z) { return site.point(x, y, z); }
    /** The way from one point of the drawing to another, as somebody faces it in the world, in degrees. */
    public static float yaw(Site site, Vec3 from, Vec3 to) { Vec3 a = at(site, from), b = at(site, to); return (float) (Mth.atan2(-(b.x - a.x), b.z - a.z) * Mth.RAD_TO_DEG); }
    /** Whether a point of the drawing is on the balcony or the light round it. */
    public static boolean up(Vec3 in) { return in.y > UP - 1.5 && in.y < UP + 12 && in.x < 15 && (in.x > RAIL && in.z > 47.5 && in.z < 61.5 || Math.hypot(in.x - LIGHT.x, in.z - LIGHT.z) < WIDE + 1); }

    // ------------------------------------------------------------------ the shield

    /** How often it grows: over Noonday, over the land, and round the whole Earth. */
    public static final int GROWTHS = 3;
    /** The stamina each of them puts into it for each of those, in their own power. What crouching there is worth a second, and what runs back out of it a second. */
    public static final float[] FILL = {120, 150, 180};
    public static final float HAND = 4, LEAKS = .8F;
    /** What of it still goes in while he has hold of one of the three ribbons. */
    public static final float HELD = 2 / 3F;
    /** How long a growth takes to run out to its edge, in ticks, and how far that is in blocks (the third is as far as there is sky). */
    public static final int GROWS = 70;
    public static final double[] OUT = {64, 230, 900};
    /** The flare comes down where they stand: how often, how long it is seen first, how wide, and what it does. */
    public static final int PRESSES = 190, WARNS = 34;
    public static final double PRESSED = 1.7;
    public static final float PRESS_HURT = 7;
    /** How often an Endborn steps out to pull them apart, and how many there are at once. */
    public static final int STEPS_OUT = 20 * 24, AT_ONCE = 2;
    /** Where he comes down off the crown. */
    public static final Vec3 LANDS = new Vec3(20.5, YARD, 13);
    /** Where they step out: at the back of either ring, and over the rail. */
    public static final Vec3[] OUT_OF = {new Vec3(10, UP, 53), new Vec3(10, UP, 56), new Vec3(12, UP, 52.2), new Vec3(12, UP, 56.8)};

    /** How long the night is, once the clock runs: milliseconds of the flare's own countdown. */
    public static final long LASTS = 20 * 60_000L;
    /** How long whoever goes down is in Peter's shop before the door lets them back by itself, in ticks. */
    public static final int IN_SHOP = 20 * 40;
    /** Nobody of them left at Noonday or in the shop for so long, and it is over. */
    public static final int ALONE = 20 * 25;
    /** The Power Level Aurora and Sunborn need for it. */
    public static final int LEVEL = 10;

    /** How big the shield is with {@code growths} of it done and the next so far on its way: 0 to {@link #GROWTHS}. */
    public static float size(int growths, float aurora, float sunborn) { return Math.min(GROWTHS, growths + (growths < GROWTHS ? Math.min(aurora, sunborn) : 0)); }

    // ------------------------------------------------------------------ what is said

    public enum Who { GUYNORMAN, PETER, CLAIRE, THERESA, WALKER }
    /** What {@code who} says (Peter, Claire and Theresa on the radio unless they are {@code here}), and when it comes up. */
    public record Line(int at, Who who, String text, boolean here) {
        public Line(int at, Who who, String text) { this(at, who, text, false); }
        /** When all of it has been typed out, and when the box is done with it. */
        public int said() { return at + DialogueTiming.ticks(text); }
        public int read() { return at + Speech.ticks(text); }
    }
    public enum Film {
        PULLS, CLIMBS, HOLDS;
        public int end() { return switch (this) { case PULLS -> Pulls.END; case CLIMBS -> Climbs.END; case HOLDS -> Holds.END; }; }
        public List<Line> lines() { return switch (this) { case PULLS -> Pulls.LINES; case CLIMBS -> Climbs.LINES; case HOLDS -> Holds.LINES; }; }
    }

    /** 0 to 1, starting and stopping gently. */
    public static double smoothly(double x) { return GuyGeometry.smooth(0, 1, x); }
    static double k(double from, double to, double t) { return GuyGeometry.smooth(from, to, t); }

    // ------------------------------------------------------------------ he has his arm round her

    /**
     * The first. A plate and a candle on the floor before an iron door that will never open; up the wall from there, on the crown, he is asleep on his
     * knees with his arm round the light in the mirror, as you hold a child who has dropped off. They come into the yard, and look up. He wakes, and pulls: and the
     * sky drops. Then he sees that somebody is there, and asks them where she is.
     */
    public static final class Pulls {
        /** Up the wall; he is there; they come in; he stirs; he pulls; it lurches; he has let go of it and looks down; he asks; he steps off; it is over. */
        public static final int WALL = 74, CROWN = 128, YARD = 206, STIRS = 268, PULLS = 300, LURCHES = 322, SEES = 408, ASKS = 442, STEPS = 548, LANDS = 574, END = 596;

        public static final Line COLD = new Line(26, Who.GUYNORMAN, "It'll go cold, love."),
                HUGS = new Line(YARD + 8, Who.CLAIRE, "Is he... is he hugging it?"),
                GOT = new Line(STIRS + 2, Who.GUYNORMAN, "Up you get. Home."),
                CLOCK = new Line(LURCHES + 22, Who.PETER, "No, no, no. That's not hours. That's minutes. Get up there, the two of you, get up there now!"),
                BEHIND = new Line(ASKS, Who.GUYNORMAN, "Is she behind you?"), AGAIN = new Line(ASKS + 40, Who.GUYNORMAN, "She'll be behind you."), THRICE = new Line(ASKS + 80, Who.GUYNORMAN, "Is she behind you?");
        public static final List<Line> LINES = List.of(COLD, HUGS, GOT, CLOCK, BEHIND, AGAIN, THRICE);

        /** How far he has pulled her light out of the mirror, and how far the sky has dropped, 0 to 1. */
        public static double pulled(double t) { return k(PULLS, LURCHES, t) * (1 - .55 * k(LURCHES + 20, SEES, t)); }
        public static double dropped(double t) { return k(LURCHES, LURCHES + 40, t); }
        /** How far from the crown to the yard he is, over the ground and down, 0 to 1. */
        public static double over(double t) { return Mth.clamp((t - STEPS) / (LANDS - STEPS), 0, 1); }
        private Pulls() {}
    }

    // ------------------------------------------------------------------ the arm takes him up

    /**
     * The second. He has had enough. The arm hasn't: it gets up by itself, walks on its fingers to the tower, and goes up it hand over hand with him hanging from it by the
     * shoulder, his own hand holding on to everything they pass.
     */
    public static final class Climbs {
        /** The fingers move; it goes; he holds on to the ground; up the wall; over the rail; the light comes out to meet them; it is over. */
        public static final int FINGERS = 14, GOES = 44, WALL = 104, OVER = 206, SPREADS = 232, END = 282;

        public static final Line NO = new Line(FINGERS + 16, Who.GUYNORMAN, "No, no, not that way. Please."),
                KNOW = new Line(WALL + 6, Who.GUYNORMAN, "I don't want to know how it works. I don't want to know."),
                STAND = new Line(SPREADS + 4, Who.CLAIRE, "You can stand on it! Peter, they're standing on it!");
        public static final List<Line> LINES = List.of(NO, KNOW, STAND);

        /** How far up the wall he is, from the yard to over the rail; it goes in pulls, a hand at a time. */
        public static final int PULL = 17;
        public static double up(double t) {
            double pulls = (t - WALL) / PULL, whole = Math.floor(pulls), all = (OVER - WALL) / (double) PULL;
            return t <= WALL ? 0 : Mth.clamp((whole + k(.15, .85, pulls - whole)) / all, 0, 1);
        }
        /** How far out the floor of light is, 0 to 1. */
        public static double spread(double t) { return k(SPREADS - 8, END - 14, t); }
        /** How far the arm has dragged him over the yard, 0 to 1: a pull of its fingers, and what comes after it. */
        public static double dragged(double t) { double pulls = (t - GOES) / PULL, whole = Math.floor(pulls), all = (WALL - GOES) / (double) PULL; return t <= GOES ? 0 : Mth.clamp((whole + k(.3, 1, pulls - whole)) / all, 0, 1); }
        private Climbs() {}
    }

    // ------------------------------------------------------------------ her door, the shard, and the whole Earth

    /**
     * The third. He is at her door, and the arm wants it open, and his own hand is all that is stopping it. Theresa asks him whether he has had anything to eat. That is
     * the last clear moment he gets: he looks up, and sees what he has been pulling at. Worldwalking takes the shard out. The light goes out from under him, up to where it is needed, and somebody is
     * under him before he lands. Then it is up to the two of them, and it goes all the way round. And it doesn't hold.
     */
    public static final class Holds {
        /** At the door; the radio; the plate; he looks up; the hand goes in; it is out; he goes over; caught; laid down. */
        public static final int RADIO = 62, EAT = 112, PLATE = 168, LOOK = 252, LILY = 330, STEPS = 404, IN = 436, OUT = 470, SHARD = 512, FALLS = 540, CAUGHT = 580, LAID = 624;
        /** The two of them; their light goes up; from out there: it comes up out of the air, and is one, and has gone round the Earth, and the flare breaks on it. */
        public static final int TWO = 660, RISES = 706, ROUND = 760, MEET = ROUND + 26, CLOSED = 868, BREAKS = 884;
        /** Their hands; the gap; it tears; what comes down leans; Claire; Peter; the masts give what they have; the mirror goes. */
        public static final int HANDS = 952, TEARS = 1006, SAID = 1034, LEANS = 1086, SHE = 1112, HE = 1196, PUSH = 1262, BURSTS = 1300, SLIDES = 1318;
        /** From out there again: it is further off, and it has not gone; the first night in weeks, with it standing in that; they go down; the candle; it is over. */
        public static final int FAR = SLIDES + 20, NIGHT = FAR + 108, KNEES = NIGHT + 60, CANDLE = KNEES + 72, BLACK = CANDLE + 80, END = BLACK + 18;

        public static final Line ME = new Line(RADIO, Who.THERESA, "Guy. It's me."), HAD = new Line(EAT, Who.THERESA, "Have you had anything to eat?"),
                SUPPER = new Line(PLATE + 22, Who.GUYNORMAN, "...I had supper on."),
                KNOW = new Line(LOOK - 4, Who.THERESA, "I know you did. Look up, love. That's our Lily, and you've pulled half of her down."),
                SORRY = new Line(LILY + 34, Who.GUYNORMAN, "...That's her holding it. All this time. She's been holding it up by herself."),
                ONLY = new Line(OUT + 14, Who.WALKER, "That's the only one that's coming."),
                HOLDING = new Line(BREAKS + 6, Who.PETER, "It's holding. It's holding, you've got it, you've..."),
                TOLD = new Line(SAID, Who.PETER, "I told them they could. It said they could.", true),
                LEANING = new Line(SHE + 26, Who.CLAIRE, "Peter? Why's it leaning?", true),
                NOTHING = new Line(HE + 14, Who.PETER, "...I didn't see anything.", true),
                GONE = new Line(FAR + 14, Who.CLAIRE, "Is it gone?"),
                FURTHER = new Line(FAR + 58, Who.PETER, "No. It's only further off.");
        public static final List<Line> LINES = List.of(ME, HAD, SUPPER, KNOW, SORRY, ONLY, HOLDING, TOLD, LEANING, NOTHING, GONE, FURTHER);

        /** How far he has gone from her door, backwards: to where there was a floor; and how far he has fallen. */
        public static double steps(double t) { return k(SHARD, FALLS + 4, t); }
        public static double fallen(double t) { double x = Mth.clamp((t - FALLS) / (CAUGHT + 6 - FALLS), 0, 1); return x * x; }
        /** The floor of light, which goes up to where it is needed. */
        public static double floor(double t) { return 1 - k(FALLS - 16, FALLS + 6, t); }
        /** How far up the two of them have come to where they are one, 0 to 1; how far round the Earth that is, 0 to 1; how much of it has gone again; and how far what is left leans to her. */
        public static double rises(double t) { double x = Mth.clamp((t - ROUND + 14) / (MEET - ROUND + 14D), 0, 1); return x * (1.6 - .6 * x); }
        public static double round(double t) { double x = Mth.clamp((t - MEET) / (CLOSED - MEET), 0, 1); return x * (.6 + .4 * x); }
        public static double torn(double t) { return k(TEARS, LEANS + 40, t); }
        public static double leans(double t) { return k(LEANS, SHE + 10, t) * (1 - k(PUSH - 6, PUSH + 10, t)); }
        /** How bright the masts' last push is; how far the flare has slid back out of the sky. */
        public static double push(double t) { return k(PUSH, BURSTS, t) * (1 - k(BURSTS, BURSTS + 8, t)); }
        public static double back(double t) { return k(SLIDES, FAR + 60, t); }
        private Holds() {}
    }

    /** The site told by its first block and how it is turned, as a payload carries it. */
    public static Site site(net.minecraft.core.BlockPos origin, int turn) { return new OutpostStructure.Site(origin, net.minecraft.world.level.block.Rotation.values()[turn & 3]); }
}
