package com.jayptucker.heroesevolved.reborn;

import com.jayptucker.heroesevolved.guynorman.GuyAct;
import com.jayptucker.heroesevolved.guynorman.GuyGeometry;
import com.jayptucker.heroesevolved.guynorman.GuyMotion;
import com.jayptucker.heroesevolved.story.dialogue.DialogueTiming;
import com.jayptucker.heroesevolved.story.dialogue.Speech;
import com.jayptucker.heroesevolved.town.StreetView;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/**
 * The numbers of the two films of the night Guynorman comes to town (docs/volume-two-chapter-two.md, "The night he comes to town"): what the
 * server ({@link NightCall}) and the lens ({@code client/reborn/NightFilm}) both read. The first is {@link In}: a street whose lamps go out one
 * after another, with nobody under them, until there is one left over a door. The second is {@link Six}: the same street through the same lens,
 * and the lamps come on again one after another, with one of them under each; all but the nearest.
 */
public final class NightGeometry {
    private NightGeometry() {}

    public enum Who { GUYNORMAN, PETER, CLAIRE }
    /** What {@code who} says, and when it comes up. */
    public record Line(int at, Who who, String text) {
        /** When all of it has been typed out, and when the box is done with it. */
        public int said() { return at + DialogueTiming.ticks(text); }
        public int read() { return at + Speech.ticks(text); }
    }

    // ------------------------------------------------------------------ where

    /**
     * Where it happens: the street, the first door he knocks at and the way out of it, Peter's, and the bell on the green.
     * {@code wood} is that first door as it is when it is whole and shut, the lower half of it.
     * A place by a door is {@code out} blocks out from its sill (in is less than nothing), {@code along} blocks down the street from it and {@code up} over it.
     */
    public record Stage(StreetView street, BlockPos door, Direction out, BlockState wood, BlockPos shop, Direction shopOut, BlockPos bell) {
        private static final StreamCodec<ByteBuf, BlockState> WOOD = ByteBufCodecs.idMapper(Block.BLOCK_STATE_REGISTRY);
        public static final StreamCodec<RegistryFriendlyByteBuf, Stage> STREAM_CODEC = StreamCodec.of((buf, s) -> {
            StreetView.STREAM_CODEC.encode(buf, s.street);
            buf.writeBlockPos(s.door);
            buf.writeEnum(s.out);
            WOOD.encode(buf, s.wood);
            buf.writeBlockPos(s.shop);
            buf.writeEnum(s.shopOut);
            buf.writeBlockPos(s.bell);
        }, buf -> new Stage(StreetView.STREAM_CODEC.decode(buf), buf.readBlockPos(), buf.readEnum(Direction.class), WOOD.decode(buf), buf.readBlockPos(), buf.readEnum(Direction.class), buf.readBlockPos()));

        public Vec3 house(double out, double along, double up) { return by(door, this.out, out, along, up); }
        public Vec3 peters(double out, double along, double up) { return by(shop, shopOut, out, along, up); }
        /** By the bell: {@code off} blocks from it away from the street, toward the hall. */
        public Vec3 green(double off, double along, double up) {
            Vec3 b = Vec3.atBottomCenterOf(bell);
            double side = street.right(b) < 0 ? -1 : 1;
            return b.add(street.side().scale(off * side)).add(street.way().scale(along)).add(0, up, 0);
        }
        private Vec3 by(BlockPos door, Direction way, double out, double along, double up) {
            return Vec3.atBottomCenterOf(door).add(Vec3.atLowerCornerOf(way.getNormal()).scale(.5 + out)).add(street.way().scale(along)).add(0, up, 0);
        }
        /** The lamp that is left at the end of the first film: the one nearest that door. */
        public int left() {
            int best = 0;
            for (int i = 1; i < street.lamps().size(); i++) if (away(i) < away(best)) best = i;
            return best;
        }
        private double away(int i) { return Vec3.atCenterOf(street.lamps().get(i)).distanceToSqr(house(2, 0, 4)); }
        /** How far down the street the {@code i}th lamp is. */
        public double down(int i) { return street.down(Vec3.atBottomCenterOf(street.lamps().get(i))); }
        /** When the {@code i}th lamp goes out in the first film, and when it comes on in the second. */
        public int goes(int i) {
            int n = street.lamps().size(), left = left(), k = 0;
            if (i == left) return In.LAMP;
            for (int j = n - 1; j > i; j--) if (j != left) k++;
            return In.out(k, n - 1);
        }
        public int comes(int i) {
            List<Double> down = new java.util.ArrayList<>();
            for (int j = 0; j < street.lamps().size(); j++) down.add(down(j));
            return Six.on(i, down, last());
        }
        /** The nearest lamp the lens can see all of: the last to come on again, and nobody is under it. */
        public int last() {
            for (int i = 0; i < street.lamps().size(); i++) if (down(i) >= LENS + NEAREST) return i;
            return 0;
        }
        /** Under the {@code i}th lamp, a step into the road. */
        public Vec3 under(int i) {
            Vec3 lamp = Vec3.atBottomCenterOf(street.lamps().get(i));
            return street.at(street.down(lamp), Math.signum(street.right(lamp)) * 1.7, 0);
        }
    }

    /** How far down the street the lens stands that sees all of it, how high, and how high the picture is, in degrees. It is the same one both times. */
    public static final double LENS = -6, LENS_UP = 2.9;
    public static final float LONG = 27;
    /** A lamp nearer to it than this is out of the picture, or only its light is in it. */
    private static final double NEAREST = 12;

    /** Where Peter and Claire stand in front of his door, and the {@code i}th of the players round them. */
    public static final double[] PETERS = {1, 0}, CLAIRES = {1.15, .95};
    public static double[] porch(int i) {
        double[][] all = {{1.3, -1.25}, {1.5, 1.95}, {1.6, -2.2}, {2.2, -.6}, {2.3, .8}, {2.3, -1.7}, {2.4, 2.4}, {3, 0}};
        return all[i % all.length];
    }

    // ------------------------------------------------------------------ "Is she in?"

    /** The first film. */
    public static final class In {
        private In() {}

        /** The last of the lamps but one goes out; that one is left; and somebody knocks at the door under it. */
        public static final int DARKENED = 168, KNOCKS = DARKENED + 30;
        /** How long before that each of the others went, the last first: quicker and quicker. */
        private static final int[] BEFORE = {0, 7, 16, 28, 44, 66, 96, 126};
        /** When the {@code k}th of {@code n} goes, counting from the far end. */
        public static int out(int k, int n) { int back = n - 1 - k; return back < BEFORE.length ? DARKENED - BEFORE[back] : 30; }

        /** The act he knocks in begins; from in there; the door moves; and he is in the gap of it. */
        public static final int HAND = KNOCKS - GuyGeometry.KNOCKS[0] + 2, INSIDE = KNOCKS + GuyGeometry.KNOCKS[2] - GuyGeometry.KNOCKS[0] + 12, OPENS = INSIDE + 26, BENDS = OPENS + 6;
        public static final int KNOCKING = KNOCKS - GuyGeometry.KNOCKS[0];
        public static int knock(int i) { return KNOCKING + GuyGeometry.KNOCKS[i]; }
        public static final Line EVENING = new Line(BENDS + 18, Who.GUYNORMAN, "Evening. Is she in? She'll be behind you. She stops to look at things.");
        /** Peter's door; over his shoulder; his face. (The picture goes on ahead: a line of somebody else's comes up when the one before it is read.) */
        public static final int PORCH = EVENING.said() + 26;
        public static final Line EVERYBODY = new Line(EVENING.read() + 1, Who.PETER, "Everybody in. Now. ...That's not one of them.");
        public static final int ACROSS = EVERYBODY.said() + 20;
        public static final Line POLO = new Line(EVERYBODY.read() + 1, Who.CLAIRE, "Peter, he's wearing a polo shirt.");
        public static final int FACE = POLO.said() + 18;
        public static final Line GUY = new Line(POLO.read() + 1, Who.PETER, "Guy? Guy, what have you done?");
        /** He has heard his name: he comes up out of the door, and round. */
        public static final int HEARD = GUY.said() + 8, ROUND = HEARD + 24, LOOKS = ROUND + 40;
        /** Three times, and each time all of it is back where it was a moment ago: the picture, he, and the arm on its way up. */
        public static final Line SUPPER = new Line(Math.max(LOOKS + 14, GUY.read() + 1), Who.GUYNORMAN, "I had supper on. I had supper on. I had supper on.");
        public static final int TIMES = 3;
        private static final float EVERY = 17.4F, BACK = 9;
        /** When he says it for the {@code i}th time: as the box types the first letter of it. */
        public static int again(int i) { return SUPPER.at + Math.round(i * EVERY); }
        /** The lamp goes; the arm comes down in the dark. */
        public static final int LAMP = SUPPER.at + 64, FALLS = LAMP + 14, END = FALLS + 18;

        /** Which moment of it is on the screen at {@code t}: it jumps back twice while he says it. */
        public static float shows(float t) {
            int times = 0;
            while (times + 1 < TIMES && t >= again(times + 1)) times++;
            return t - times * BACK;
        }
        /** How far up the arm is at {@code shows}, in ticks of the blow it is the beginning of. */
        public static double lifts(float shows) { return Mth.clamp((shows - SUPPER.at) * .62F, 0, 26); }

        public static List<Line> lines() { return List.of(EVENING, EVERYBODY, POLO, GUY, SUPPER); }
        /** How far the door is open at {@code t}, in degrees: a hand's breadth, and then as far as his face needs; and he shuts it after him. */
        public static float ajar(float t) { return (14 * smooth(t, OPENS, OPENS + 14) + 46 * smooth(t, BENDS + 2, BENDS + 16)) * (1 - smooth(t, HEARD + GuyGeometry.SHUTS - 7, HEARD + GuyGeometry.SHUTS)); }
    }

    // ------------------------------------------------------------------ "Six"

    /** The second film. It begins on the sixth stroke. */
    public static final class Six {
        private Six() {}

        /** His face; what he says; he puts it down beside them; it is down. */
        public static final int FACE = 24;
        public static final Line HOME = new Line(GuyMotion.LOOKS_AT_IT + 14, Who.GUYNORMAN, "Oh! Is that the time? She'll be home.");
        public static final int LAYS = GuyMotion.LAYS_IT - 4, DOWN = GuyMotion.LAID;
        /** From inside the house again, whose door is on the ground: he stands it up; knocks on it twice; nobody comes. */
        public static final int DOOR = DOWN + 26, MENDS = DOOR + 6, STANDS = MENDS + GuyMotion.STANDS_IT, LEFT = MENDS + 104;
        public static int knock(int i) { return MENDS + GuyMotion.TWICE[i]; }
        /** The street, and he goes home up it. Where in the street he is when it begins, and how fast he goes. */
        public static final int STREET = LEFT, FROM = 36;
        public static final double WALKS = .2;
        /** Where he goes past the lens, a step to the side of it. */
        public static final double PASSES = 1.5;
        public static double down(float t) { return FROM - (t - STREET - 4) * WALKS; }
        /** He is past the lens and out of the picture; the nearest of the lamps comes on; and it is dark. */
        public static final int GONE = STREET + (int) ((FROM - LENS + 2) / WALKS) + 4, LAST = GONE + 24, BLACK = LAST + 76;
        /** Knocks on glass, a long way down. */
        public static final int GLASS = BLACK + 26, END = GLASS + 52;
        public static int glass(int i) { return GLASS + i * 11; }
        public static final Line OKAY = new Line(STREET + 128, Who.CLAIRE, "Is everybody okay?"), WAIT = new Line(LAST + 12, Who.CLAIRE, "...Wait. Where's...");

        /**
         * When the {@code i}th lamp comes on, of a street whose lamps are {@code down} blocks down it: those beyond him one after another from the
         * far end, the others once he has gone by, and the {@code last} when he has gone altogether.
         */
        public static int on(int i, List<Double> down, int last) {
            if (i == last) return LAST;
            double at = down.get(i);
            if (at < FROM - 2) return Math.min(LAST - 12, STREET + 4 + (int) ((FROM - at + 5) / WALKS));
            int after = 0;
            for (double other : down) if (other > at) after++;
            return STREET + 16 + after * 15;
        }
        public static List<Line> lines() { return List.of(HOME, OKAY, WAIT); }
    }

    /** Where Six begins: they are by the bell with their back to it, and he is over them with his to the hall. */
    public static final double RINGS = 3, HIS = 6.5;

    /** What he is in the middle of at {@code t} of the first film, and how far in. */
    public record Doing(GuyAct act, double age) {}
    public static Doing in(float t) {
        float s = In.shows(t);
        if (s < In.KNOCKING) return new Doing(GuyAct.STAND, 0);
        if (s < In.BENDS) return new Doing(GuyAct.KNOCK, s - In.KNOCKING);
        if (s < In.HEARD) return new Doing(GuyAct.ASK, s - In.BENDS);
        if (s < In.SUPPER.at - 4) return new Doing(GuyAct.SORRY, s - In.HEARD);
        return new Doing(GuyAct.SLAM, In.lifts(s));
    }
    public static Doing six(float t) {
        if (t < Six.DOOR) return new Doing(GuyAct.SIX, t);
        if (t < Six.STREET) return new Doing(GuyAct.MENDS, Math.max(0, t - Six.MENDS));
        return new Doing(GuyAct.STAND, 0);
    }

    static float smooth(float t, float from, float to) { float k = Mth.clamp((t - from) / (to - from), 0, 1); return k * k * (3 - 2 * k); }
}
