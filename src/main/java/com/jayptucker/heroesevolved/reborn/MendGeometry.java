package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.outpost.OutpostStructure.Site;
import com.jayptucker.heroesevolved.story.dialogue.DialogueTiming;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The last film of Volume Two, Chapter Two (docs/volume-two-chapter-two.md, "Supper"): when everything in it happens, and where, for the server
 * ({@link Mending}) and the screens ({@code client/reborn/MendFilm}).
 * <p>
 * It is told by <b>what Peter's hands have hold of</b>. He says it himself, about the cleverest man he ever met: he mostly held things for him. So it is seen
 * from his hands: a lantern, a jar, the edge of a blanket, a plate, a bandage, and a page; and at the end of it, hers. His face isn't in it until he has to look
 * at something he can't hold for anybody.
 * <p>
 * The first half is in his barn ({@code town/Barn}'s drawing) and the second upstairs in his shop, that night.
 */
public final class MendGeometry {
    private MendGeometry() {}

    public enum Who { PETER, CLAIRE, THERESA }
    /** What is said, and when it comes up. */
    public record Line(int at, Who who, String text) {
        /** When all of it has been typed out, and when the box is done with it. */
        public int said() { return at + DialogueTiming.ticks(text); }
        public int read() { return at + Speech.ticks(text); }
    }

    // ------------------------------------------------------------------ the barn, in ticks

    /** The match; the lantern has come all the way along the arm to him. */
    public static final int MATCH = 14, ALONG = 26;
    public static final Line WORKED = new Line(ALONG + 12, Who.PETER, "I worked with a man called Mohinder Suresh. Cleverest man I ever met.");
    /** A jar; the blankets. */
    public static final int JAR = Math.max(WORKED.read() + 2, ALONG + 156);
    public static final Line HELD = new Line(JAR + 10, Who.PETER, "I mostly held things for him.");
    public static final int BLANKET = HELD.read() + 4;
    public static final Line WATCHED = new Line(BLANKET + 24, Who.PETER, "But I watched.");
    /** Her face; and his hands, one of them holding the other still. */
    public static final int HER = WATCHED.read() + 6;
    public static final Line CAN_YOU = new Line(HER + 14, Who.THERESA, "Can you mend him?");
    public static final int HANDS = CAN_YOU.read() + 2;
    public static final Line START = new Line(HANDS + 26, Who.PETER, "I can start.");
    /** A plate goes round. It is with each of them for so long, however many of them there are, and then there is nobody to take it. */
    public static final int PLATE = START.read() + 8, ROUND = 216, NOBODY = PLATE + ROUND, DOWN = NOBODY + 26;
    public static final Line ASKED = new Line(DOWN + 12, Who.THERESA, "She asked for one thing. She asked you to make sure he made it."), DID = new Line(ASKED.read() + 14, Who.THERESA, "And you did.");
    /** All of them, from past the empty chair. His own hand closes on her scarf, and nobody sees it. */
    public static final int EMPTY = DOWN + 9, CLOSES = DID.said() + 4;
    /** Her bandage comes off; it is off. */
    public static final int BANDAGE = DID.read() + 26, OFF = BANDAGE + 58;
    public static final Line SCAR = new Line(OFF + 4, Who.PETER, "That'll scar.");
    public static final int CLAIRE = SCAR.read() + 2;
    public static final Line REALLY = new Line(CLAIRE + 8, Who.CLAIRE, "Really?"), NEVER = new Line(REALLY.read() + 2, Who.CLAIRE, "I've never had one.");
    /** She shows it to both of them at once, one arm out to each. That is what he is looking at. */
    public static final int BETWEEN = NEVER.read() + 8, STOPS = BETWEEN + 34, BARN_BLACK = BETWEEN + 104, BARN_END = BARN_BLACK + 10;
    /** How long the first half stays black at the most, while everybody is taken to the shop. */
    public static final int WAITS = 20 * 20;

    public static final List<Line> LINES = List.of(WORKED, HELD, WATCHED, CAN_YOU, START, ASKED, DID, SCAR, REALLY, NEVER);

    // ------------------------------------------------------------------ the shop, in ticks of the second half

    /** He hangs the lantern up, and turns it down; the page comes up, and open; it is against the light, and somebody's shadow is on it. */
    public static final int LAMP = 10, TURNS_DOWN = 44, PAGE = 88, OPENS = PAGE + 16, OPEN = OPENS + 26, AGAINST = OPEN + 16, SHADOW = AGAINST + 26;
    /** A finger; it fits; the page goes down, and there she is. */
    public static final int FINGER = SHADOW + 66, FITS = FINGER + 18, LOWERS = FITS + 52, LOWERED = LOWERS + 22;
    /** His face. He looks at the page; at her; and at neither. */
    public static final int FACE = LOWERED + 70, AT_HER = FACE + 40, AT_STOVE = AT_HER + 58;
    /** The stove. */
    public static final int STOVE = AT_STOVE + 30, DOOR = STOVE + 14, IN = DOOR + 26, CATCHES = IN + 22, BURNT = CATCHES + 124;
    /** Her blanket, as he did it for the other one; and her hand. */
    public static final int COVERS = BURNT + 16, HOLDS = COVERS + 62, HELD_FAST = HOLDS + 22;
    /** A lamp in a window. */
    public static final int WINDOW = HELD_FAST + 62, SHOP_BLACK = WINDOW + 96, TITLE = SHOP_BLACK + 24, SHOP_END = TITLE + 104;

    // ------------------------------------------------------------------ where: the barn

    public static final double FLOOR = 1;
    /** Him: where his hips are, half lying against the hay, his face to the door and the arm along the straw to his right. */
    public static final Vec3 HIS = new Vec3(6.4, FLOOR, 12.3);
    public static final float HIS_WAY = 180;
    /** The ring they sit in, and how far round it each of them is: from the chair, the way the plate goes. */
    public static final Vec3 MIDDLE = new Vec3(5.05, FLOOR, 7.95);
    public static final double RADIUS = 2.15;
    public static final float PETERS = 52, AURORAS = 206, CLAIRES = 237, SUNBORNS = 268, THERESAS = 316;
    /** A seat at {@code round} degrees, on the floor; and one that much further out. */
    public static Vec3 seat(float round, double out) {
        double a = Math.toRadians(round);
        return MIDDLE.add(Math.sin(a) * (RADIUS + out), 0, Math.cos(a) * (RADIUS + out));
    }
    public static Vec3 seat(float round) { return seat(round, 0); }
    /** The most of the others there is room for between Peter and the two of them; whoever is left stands behind. */
    public static final int SEATS = 6;
    /** The {@code i}th of {@code n} others: how far round. */
    public static float other(int i, int n) { return n <= 1 ? 128 : Mth.lerp(i / (float) (n - 1), n == 2 ? 104 : 84, n == 2 ? 154 : 176); }
    public static Vec3 behind(int i) { return seat(100 + i * 20 % 100, 1.5); }

    /** The blocks that are put there for good: the hay he lies on, her chair for the one who sits with him, and the empty one. */
    public static final List<BlockPos> HAY = List.of(new BlockPos(5, 1, 14), new BlockPos(6, 1, 14), new BlockPos(7, 1, 14), new BlockPos(5, 1, 15), new BlockPos(6, 1, 15), new BlockPos(7, 1, 15));
    /** Where she sits, on the first of these. */
    public static final Vec3 BESIDE = new Vec3(3.5, FLOOR, 12.5);
    public static final BlockPos STOOL = new BlockPos(3, 1, 12), CHAIR = new BlockPos(4, 1, 10), CRATE = new BlockPos(4, 1, 14);
    /** The seat of the empty chair: where the plate is put. The jar on the crate by his head. */
    public static final Vec3 LAID = new Vec3(4.5, FLOOR + .53, 10.34), JARS = new Vec3(4.5, FLOOR + 1, 14.42);

    /** Everybody the plate goes past, in order, by how far round they are, and the chair last. ({@code two}: which of Aurora and Sunborn are there.) */
    public static List<Float> passes(int others, boolean aurora, boolean sunborn) {
        List<Float> out = new ArrayList<>(List.of(PETERS));
        for (int i = 0; i < Math.min(others, SEATS); i++) out.add(other(i, Math.min(others, SEATS)));
        if (aurora) out.add(AURORAS);
        out.add(CLAIRES);
        if (sunborn) out.add(SUNBORNS);
        out.add(THERESAS);
        return out;
    }
    /** The tick at which the {@code i}th of those {@code n} reaches for it. */
    public static int reaches(int i, int n) { return PLATE + Math.round(ROUND * i / (float) n); }
    /** How far along that list it is at {@code t}: a whole number while somebody has it, and between two of them between those. */
    public static float at(float t, int n) {
        float each = ROUND / (float) n, in = Mth.clamp((t - PLATE) / each, 0, n - .001F);
        int i = (int) in;
        float k = Mth.clamp((in - i - .46F) / .54F, 0, 1);
        return Math.min(n - 1, i + k * k * (3 - 2 * k));
    }

    /** How high somebody's eyes are who sits on the floor. */
    public static final double SITTING = .98;
    /** Where the hands of whoever sits at {@code round} are when they have it, and the plate at {@code t}. */
    public static Vec3 lap(float round) { return seat(round, -.58).add(0, .49, 0); }
    /** What somebody at {@code round} looks at while it goes round: the face of whoever has it, or, when it is they who do, the one it is to go to. */
    public static Vec3 gaze(float t, List<Float> all, float round) {
        if (t >= NOBODY) return LAID.add(0, .2, 0);
        int n = all.size(), i = Math.min(n - 1, (int) at(t, n));
        double in = (t - PLATE) / (ROUND / (double) n) - i;
        Vec3 has = seat(all.get(i)).add(0, SITTING, 0), next = i + 1 < n ? seat(all.get(i + 1)).add(0, SITTING, 0) : LAID;
        return all.get(i) == round ? lap(round).add(0, .2, 0).lerp(next, smooth(.1, .34, in)) : i + 1 < n && all.get(i + 1) == round ? has.lerp(plate(t, all).add(0, .28, 0), smooth(.4, .6, in)) : has.lerp(next, smooth(.6, .95, in));
    }
    public static Vec3 plate(float t, List<Float> all) {
        if (t >= NOBODY) {
            // She holds it out, a little; and there is nobody; and she leans over and puts it down.
            double k = smooth(NOBODY + 4, DOWN, t);
            Vec3 from = lap(THERESAS);
            return from.lerp(LAID, k).add(0, .1 * Math.sin(Math.PI * k), 0);
        }
        float at = at(t, all.size());
        int i = Math.min(all.size() - 1, (int) at);
        float k = at - i, round = i + 1 < all.size() ? Mth.lerp(k, all.get(i), all.get(i + 1)) : all.get(i);
        return lap(round).add(0, .1 * Math.sin(Math.PI * k), 0);
    }

    // ------------------------------------------------------------------ where: upstairs in his shop

    public static final double UP = 6;
    /** Her chair by the window, and which way she sits in it; and the lantern he hangs up behind her head. */
    public static final Vec3 ASLEEP = new Vec3(12.42, UP, 4.5), LANTERN = new Vec3(13.62, UP + 1.28, 4.5);
    /** Where he sits, at the little table; and what he sees from there. */
    public static final Vec3 SITS = new Vec3(3.5, UP, 4.5), EYES = new Vec3(3.86, UP + 1.6, 4.5);
    /** The stove: the block of it, and the middle of its front. */
    public static final BlockPos STOVES = new BlockPos(3, 6, 8);
    public static final Vec3 MOUTH = new Vec3(3.5, UP + .44, 8);
    /** Where everybody is put while they watch it: out of the picture, behind the wall. */
    public static Vec3 watches(int i) { return new Vec3(4.5 + i % 3, UP, 10.5 + i / 3 % 3 * .8); }

    /** How far the page has burnt at {@code t}, 0 to 1. */
    public static float burnt(float t) { return Mth.clamp((t - CATCHES) / (BURNT - CATCHES), 0, 1); }

    public static double smooth(double from, double to, double t) { double x = Mth.clamp((t - from) / (to - from), 0, 1); return x * x * (3 - 2 * x); }

    public static Vec3 at(Site site, Vec3 in) { return site.point(in.x, in.y, in.z); }
}
