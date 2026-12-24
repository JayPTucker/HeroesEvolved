package com.jayptucker.heroesevolved.endgame;

import com.jayptucker.heroesevolved.combat.duel.Duel;
import com.jayptucker.heroesevolved.combat.duel.Duel.Cut;
import com.jayptucker.heroesevolved.combat.duel.Duel.Shape;
import com.jayptucker.heroesevolved.motion.Beats;
import com.jayptucker.heroesevolved.story.actor.SwordMotion.Swing;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/**
 * The numbers of Sylar's Inheritance ({@link Inheritance}), which its drawing, its body and its tests all read: how long each
 * blow winds up, where it reaches, and where everything that flies, falls or sweeps is at any tick. What a mark shows on the
 * ground is what the blow hits.
 */
public final class InheritanceGeometry {
    private InheritanceGeometry() {}

    // ------------------------------------------------------------------
    // The ground he fights on
    // ------------------------------------------------------------------

    /** How far from the island's middle he follows anyone. */
    public static final double FOLLOWS = 58;
    /** The Dragon's ribs (the last phase): how far from the middle they stand, how high they close, how many, and how long they rise. */
    public static final double RIBS = 36, RIBS_HIGH = 19;
    public static final int RIB_COUNT = 22, RIBS_RISE = 46;

    // ------------------------------------------------------------------
    // His guard and his breath
    // ------------------------------------------------------------------

    /** What his guard is worth of his health, how much more each time it has broken, and at most. */
    public static final float GUARD_SHARE = 0.15F, GUARD_LEARNS = 1.1F, GUARD_MOST = 1.5F;
    /**
     * What answers him in each phase ({@link com.jayptucker.heroesevolved.combat.BossLocks}): the Dragon's hide he fights behind
     * (his guard, and the cocoon), the light in his chest while he is down, and what no shield stops (his hold, All the Endings);
     * then the air, and the stones he throws.
     */
    public static com.jayptucker.heroesevolved.combat.BossLocks.Lock[] locks(int phase) {
        var hide = com.jayptucker.heroesevolved.combat.BossLocks.Lock.SHIELD;
        var chest = com.jayptucker.heroesevolved.combat.BossLocks.Lock.WEAK_POINT;
        var hold = com.jayptucker.heroesevolved.combat.BossLocks.Lock.UNBLOCKABLE;
        var stones = com.jayptucker.heroesevolved.combat.BossLocks.Lock.ROOM_WEAPON;
        var air = com.jayptucker.heroesevolved.combat.BossLocks.Lock.OUT_OF_REACH;
        return new com.jayptucker.heroesevolved.combat.BossLocks.Lock[][] {{hide, chest, hold}, {hide, chest, hold, air, stones}, {hide, chest, hold, stones}}[Math.clamp(phase, 1, 3) - 1];
    }
    /** How much more of his guard a blow wears with a key to it: of what the key is worth against anything else shut. */
    public static final float GUARD_KEYS = 0.4F;
    /** What an aimed answer wears off his guard, of what it takes off anything else shut. */
    public static final float GUARD_AIMED = 0.5F;
    /** What a blow to the light in his chest does with a strong key to it, and with a good one, while he is down. */
    public static final float CHEST_STRONG = 1.3F, CHEST_GOOD = 1.15F;

    /** How long he is down when it breaks; caught where he undid it; dragged down by an altar's chain; after his last word. */
    public static final int BROKEN = 78, CAUGHT = 120, CHAINED = 90, EMPTIED = 100;
    /** How long a blow that breaks a move off staggers him, and how long before another can. */
    public static final int REELS = 26, STEADY = 100;
    /** His breath after a string, and after one that ended heavily; and when he cuts it short. */
    public static final int RECOVER = 24, RECOVER_HEAVY = 34, CUT_SHORT = 8;

    /** How long he walks round you between moves. */
    public static int rest(int phase, RandomSource random) { return (phase == 1 ? 20 : phase == 2 ? 15 : 11) + random.nextInt(9); }

    /** How far he keeps off, how fast he goes round, and past what he comes running. */
    public static double keeps(int phase) { return 4.8 - 0.4 * phase; }
    public static double pace(int phase) { return 0.1 + 0.015 * phase; }
    public static final double RUNS = 12;

    // ------------------------------------------------------------------
    // The Dragon's claws: his strings (docs/the-living-seal.md, "Inheritance")
    // ------------------------------------------------------------------

    private static final double WIDE = Math.toRadians(64), BLADES = Math.toRadians(112);

    private static Cut right(int at, int windup) { return new Cut(Swing.TALON_RIGHT, Shape.WEDGE, at, windup, 9, 4.7, WIDE, 3.2, false); }
    private static Cut left(int at, int windup) { return new Cut(Swing.TALON_LEFT, Shape.WEDGE, at, windup, 9, 4.7, WIDE, 2.6, false); }
    private static Cut quickRight(int at, int windup) { return new Cut(Swing.TALON_RIGHT, Shape.WEDGE, at, windup, 6, 4.2, Math.toRadians(52), 2.0, false); }
    private static Cut quickLeft(int at, int windup) { return new Cut(Swing.TALON_LEFT, Shape.WEDGE, at, windup, 6, 4.2, Math.toRadians(52), 2.0, false); }
    private static Cut both(int at, int windup) { return new Cut(Swing.TALON_BOTH, Shape.LANE, at, windup, 15, 6.4, 1.5, 2.4, true); }
    private static Cut through(int at, int windup) { return new Cut(Swing.IMPALE, Shape.DASH, at, windup, 12, 9, 1.15, 10.5, false); }
    private static Cut pounce(int at, int windup) { return new Cut(Swing.POUNCE, Shape.SLAM, at, windup, 15, 3.8, 0, 17, true); }
    private static Cut tail(int at, int windup, double reach) { return new Cut(Swing.TAIL, Shape.ROUND, at, windup, 10, reach, Math.PI, 0, false); }
    private static Cut wings(int at, int windup) { return new Cut(Swing.WINGBLADE, Shape.SCYTHE, at, windup, 15, 8.8, BLADES, 0, true, 2.9); }

    /** Talons: one, the other, and both together, held long past where you'd guess. With the wings, they take the ones who backed off. */
    public static List<Cut> talons(int phase) {
        return switch (phase) {
            case 1 -> List.of(right(0, 14), left(17, 11), both(31, 25));
            case 2 -> List.of(right(0, 14), left(17, 11), wings(31, 23));
            default -> List.of(right(0, 13), left(16, 10), both(29, 23), wings(55, 22));
        };
    }

    /** Flay: quick, and then not. The last one goes through you. */
    public static List<Cut> flay(int phase) {
        return switch (phase) {
            case 1 -> List.of(quickLeft(0, 13), quickRight(14, 9), quickLeft(24, 9), through(35, 24));
            case 2 -> List.of(quickLeft(0, 13), quickRight(14, 9), quickLeft(24, 9), quickRight(34, 9), through(45, 25));
            default -> List.of(quickLeft(0, 12), quickRight(13, 9), quickLeft(23, 9), quickRight(33, 9), through(44, 25), through(74, 15));
        };
    }

    /** Pounce: he comes down where you stood. Then the claw that was still up. */
    public static List<Cut> pounces(int phase) {
        return switch (phase) {
            case 1 -> List.of(pounce(0, 28), right(31, 13));
            case 2 -> List.of(pounce(0, 27), wings(30, 20));
            default -> List.of(pounce(0, 26), pounce(29, 24), tail(56, 13, 6));
        };
    }

    /** The Tail: jump it; and it comes back round wider, after a wait. */
    public static List<Cut> tails(int phase) {
        return phase == 1 ? List.of(tail(0, 16, 5.2), tail(18, 21, 6.6)) : List.of(tail(0, 15, 5.2), tail(17, 20, 6.8), both(40, 20));
    }

    /** Scissors (with the wings): two blades pass over whoever is close in to him, so run in; then the tail, so jump. */
    public static List<Cut> scissors(int phase) {
        List<Cut> out = new ArrayList<>(List.of(wings(0, 24), tail(26, 15, 5.4)));
        if (phase == 3) out.add(wings(43, 20));
        return out;
    }

    // ------------------------------------------------------------------
    // Several of them at once
    // ------------------------------------------------------------------

    /**
     * With more than one of them in reach he doesn't stay on the one he began with: the next blow of a string that winds up at
     * least this long goes for somebody it hasn't gone for yet, and for that one he turns as far as it takes. Whoever he is
     * already on still gets round him ({@link Duel#TURN}).
     */
    public static final int TURNS_TO = 11;
    /** Whoever he has left alone draws him: this much nearer (blocks) for each second of it, up to a most. */
    public static final double NEGLECTED = 1.6, NEGLECTED_MOST = 26;
    /** His other hand: while he fights one of them, how long between the rocks it throws at the rest, for each of the rest and at the least. */
    public static int otherHand(int phase, int others) { return Math.max(Mth.lerpInt(Crowd.press(others + 1), 24, 14), (phase == 1 ? 120 : phase == 2 ? 102 : 84) / Math.max(1, others)); }
    /** How far it reaches, and how long it leaves anyone he has just gone for. */
    public static final double OTHER_HAND_REACH = 44;
    public static final int OTHER_HAND_SPARES = 40;
    /** What one of those does to him turned round, of what one of Torn Ground's does (there are many more of them). */
    public static final float OTHER_HAND_RETURNED = 0.5F;

    /** How long a string runs, its last blow's landing. */
    public static int length(List<Cut> cuts) { return cuts.getLast().lands(); }

    // ------------------------------------------------------------------
    // Rend: three furrows run out through the ground
    // ------------------------------------------------------------------

    public static final int REND = 24;
    public static final double REND_LENGTH = 19, REND_HALF = 1.15, REND_SPEED = 1.5, REND_FAN = Math.toRadians(21);
    public static final float REND_DAMAGE = 12;
    /** Where furrow {@code i} of three ends, from {@code at} toward {@code facing}. */
    public static Vec3 furrow(Vec3 at, Vec3 facing, int i) { return at.add(facing.yRot((float) ((i - 1) * -REND_FAN)).scale(REND_LENGTH)); }

    // ------------------------------------------------------------------
    // The throat: he takes hold of someone
    // ------------------------------------------------------------------

    public static final int GRAB = 21, HOLDS = 64;
    public static final double GRAB_REACH = 7.5, GRAB_HALF = 1.1, HELD_OUT = 1.35, HELD_UP = 0.85;
    /** What he takes each second he holds them, the throw at the end, and what a friend must do to him (a share of his health) to free them. */
    public static final float SQUEEZE = 3, THROWN = 11, FREED = 0.012F;

    // ------------------------------------------------------------------
    // Reach: he is where you ran to, or you are where he wants you
    // ------------------------------------------------------------------

    /** Stolen Second: how long the tear he will step out of stands behind you, and how far behind. */
    public static final int SECOND = 17;
    public static final double SECOND_BEHIND = 2.6;
    /** The hand that pulls flyers down: its windup, its reach, how far you must have moved, and the pull. */
    public static final int HAUL = 24, HAUL_PULL = 11;
    public static final double HAUL_REACH = 44, HAUL_MISS = 3.6;
    public static final float HAUL_DAMAGE = 5;

    // ------------------------------------------------------------------
    // The wings
    // ------------------------------------------------------------------

    /** The Stoop: how high he goes, how long he takes to get there, how often he dives, and one dive's windup, passing and shape. */
    public static final double ALOFT = 11, DIVE_BEFORE = 13, DIVE_AFTER = 10, DIVE_HALF = 1.9;
    public static final int RISES = 16, DIVES = 3, DIVES_MOST = 5, DIVE_EVERY = 46, DIVE = 24, DIVE_PASS = 9;
    /** One dive for each of them, three at the least. */
    public static int dives(int fighters) { return Math.clamp(fighters, DIVES, DIVES_MOST); }
    public static final float DIVE_DAMAGE = 13;
    /** How much of his health, by a lock's counting, drags him down; and how long he falls. */
    public static final float DRAG_SHARE = 0.042F;
    public static final int FALLS = 9;

    /** Where he is on a dive, {@code k} from 0 to 1: down onto the lane, along it, and up out of it. */
    public static Vec3 dive(Vec3 from, Vec3 in, Vec3 out, Vec3 to, float k) {
        if (k < 0.3F) return from.lerp(in, Beats.ease(Beats.Ease.DRIVE, k / 0.3F));
        if (k < 0.7F) return in.lerp(out, (k - 0.3F) / 0.4F);
        return out.lerp(to, Beats.ease(Beats.Ease.SMOOTH, (k - 0.7F) / 0.3F));
    }

    /** The Breath: its windup, how long it sweeps, how far round, how far out, and how wide the flame is. */
    public static final int BREATH = 28, BREATH_SWEEPS = 46;
    public static final double BREATH_TURN = Math.toRadians(150), BREATH_REACH = 16, BREATH_HALF = Math.toRadians(11);
    public static final float BREATH_DAMAGE = 7;
    /** Which way the flame points {@code age} ticks into its sweep, {@code side} 1 or -1 the way it goes round. */
    public static Vec3 breath(Vec3 facing, int side, float age) {
        float k = Mth.clamp(age / BREATH_SWEEPS, 0, 1);
        return facing.yRot((float) (side * BREATH_TURN * (0.5 - k)));
    }
    /** What it leaves burning: how wide each patch is, how long it lasts, and what standing in it takes twice a second. */
    public static final double BURN = 2.3;
    public static final int BURNS = 110, BURN_EVERY = 6;
    public static final float BURN_DAMAGE = 2;

    /** The Cocoon: how long his wings stay shut, how much breaks them, how his guard mends, and what comes if nobody does. */
    public static final int COCOON = 150, COCOON_TELLS = 30;
    public static final float COCOON_SHARE = 0.05F, COCOON_MENDS = 0.011F, COCOON_TAKES = 0.15F, COCOON_DAMAGE = 14;
    public static final double COCOON_BURST = 8;

    // ------------------------------------------------------------------
    // Towerfall: the tops of the towers
    // ------------------------------------------------------------------

    /** How long he takes to tear them loose, how far apart they land, and how far they crush. */
    public static final int TEARS = 40, STONES_APART = 15, STONES_MOST = 6;
    public static final double STONE = 3.5;
    public static final float STONE_DAMAGE = 14;
    /** What an answered stone does to him when it comes back: of his health, and of his guard; and how long it takes to get there. */
    public static final float RETURNED = 0.035F, RETURNED_WEARS = 0.34F;
    public static final int RETURNS = 9;
    /** How many fallen stones may stand at once. */
    public static final int PILES = 5;

    /** Where a torn stone is {@code age} ticks into a throw that lands at {@code lands}: up out of its tower, hanging over him, then down. */
    public static Vec3 stone(Vec3 from, Vec3 hang, Vec3 to, float age, int lands) {
        float up = Mth.clamp(age / (TEARS * 0.8F), 0, 1);
        int fall = 11;
        if (age < lands - fall) {
            Vec3 at = from.lerp(hang, Beats.ease(Beats.Ease.SMOOTH, up)).add(0, Math.sin(up * Math.PI) * 5, 0);
            // It shudders as the tower lets go of it.
            return up < 0.2F ? at.add(Math.sin(age * 2.3) * 0.12, 0, Math.cos(age * 1.9) * 0.12) : at.add(0, Math.sin(age * 0.17 + from.x) * 0.25 * up, 0);
        }
        float k = Mth.clamp((age - (lands - fall)) / fall, 0, 1);
        return hang.lerp(to, k * k).add(0, Math.sin(k * Math.PI) * 1.5, 0);
    }

    // ------------------------------------------------------------------
    // What he took from other people: his hand, and lightning (InheritanceGifts)
    // ------------------------------------------------------------------

    /**
     * The Catch: how long he goes on gathering what is shot at him at most and at least, how long after the last one he starts to
     * aim, how long he aims, and how many he can hold. How near a shot must pass, how wide its lane back is, and how fast it goes.
     */
    public static final int GATHERS = 34, GATHERS_LEAST = 14, GATHERS_AFTER = 9, AIMS = 18, HANDFUL = 16, SENT_AT_ONCE = 4;
    public static final double CATCHES = 2.3, SHOT_HALF = 0.9, SHOT_SPEED = 2.4, SHOT_PAST = 7, SHOT_MARKED = 26;
    /** What a handful does to whoever it was for: the first of it, each one more, and no more than. An explosive one bursts this far. */
    public static final float SHOT_DAMAGE = 6, SHOT_EACH = 0.9F, SHOT_MOST = 13, SHOT_BURST = 12;
    public static final double SHOT_BURSTS = 3;
    /** What a shot turned round a second time wears off his guard, and how long before he can catch another handful. */
    public static final float SHOT_WEARS = 0.09F;
    public static int catchEvery(int phase) { return 190 - 25 * phase; }

    /** Where the {@code i}th thing he caught hangs, off his open palm: spread like seeds in a sunflower across {@code facing}. */
    public static Vec3 caught(Vec3 feet, Vec3 facing, int i) {
        double a = i * 2.399963, r = 0.34 * Math.sqrt(i + 0.4);
        Vec3 side = new Vec3(-facing.z, 0, facing.x);
        return feet.add(facing.scale(1.55 + 0.16 * (i % 3))).add(0, 1.75 + Math.sin(a) * r * 0.85, 0).add(side.scale(Math.cos(a) * r + 0.22));
    }

    /** Torn Ground: how long the rocks take to come up, how far apart he throws them, how long each flies, and how wide it lands. */
    public static final int HURL = 26, HURL_APART = 13, HURL_LATE = 9, HURL_FLIES = 6, HURL_MARK = 20;
    public static final double ROCK = 1.9;
    public static final float ROCK_DAMAGE = 8, ROCK_RETURNED = 0.012F, ROCK_WEARS = 0.13F;
    public static int rocks(int phase) { return 2 + phase; }
    /** One for each of them, up to five. */
    public static int rocks(int phase, int fighters) { return Math.max(rocks(phase), Math.min(5, fighters)); }
    /** When rock {@code i} of {@code n} leaves his hand: evenly, and the last one late. */
    public static int hurled(int i, int n) { return HURL + i * HURL_APART + (i == n - 1 ? HURL_LATE : 0); }
    /** Where rock {@code i} hangs before he throws it: in an arc over his shoulders. */
    public static Vec3 hangs(Vec3 feet, Vec3 facing, int i, int n) {
        double a = (i - (n - 1) / 2.0) * 0.62;
        Vec3 out = facing.yRot((float) (Math.PI + a)).scale(2.1);
        return feet.add(out.x * 1.35, 3.5 + 0.5 * Math.cos(a * 1.4), out.z * 1.35);
    }
    /** Where a rock is {@code age} ticks after it left the ground: up fast and slower, then hanging, a little uneasy. */
    public static Vec3 risen(Vec3 from, Vec3 hang, float age, int i) {
        float k = Beats.ease(Beats.Ease.SNAP, Mth.clamp((age - i * 2) / (HURL * 0.62F), 0, 1));
        return from.lerp(hang, k).add(0, Math.sin(age * 0.19 + i * 1.7) * 0.09 * k, 0);
    }

    /** The Siphon: how long he takes, how far he reaches for it, how near the mark you must be, what it does, and how long he keeps the charge. */
    public static final int SIPHON = 30, SIPHON_KEEPS = 170, SIPHON_RUNS = 16, SIPHON_EVERY = 400, SIPHONS_AT_ONCE = 8;
    public static final double SIPHON_REACH = 30, SIPHON_MARK = 2.3;
    public static final float SIPHON_DAMAGE = 5, SIPHON_CHARGED = 1.15F;

    /**
     * What he took out of their suits before the fight (endgame/FreeEnergy) is in him until his guard is broken: his blows are
     * worth more, by how many suits it came out of, and he waits a third less between them. Breaking his guard knocks it out
     * of him, and leaves him down {@link #GROUNDED} ticks longer than it would have.
     */
    public static final int GROUNDED = 40;
    public static float supercharged(int suits) { return suits <= 0 ? 1 : Math.min(1.3F, 1.1F + 0.05F * suits); }

    // ------------------------------------------------------------------
    // The Dragon behind him (the last phase)
    // ------------------------------------------------------------------

    /** What the whole Dragon does a beat after him: a claw comes down, its tail goes round, its jaws close along a lane. */
    public enum Ghost {
        CLAW(27, 15), TAIL(26, 12), JAWS(30, 16);
        public final int windup;
        public final float damage;
        Ghost(int windup, float damage) { this.windup = windup; this.damage = damage; }
        private static final Ghost[] ALL = values();
        public static Ghost byId(int id) { return id < 0 || id >= ALL.length ? null : ALL[id]; }
    }
    /** How long its blow is held after it lands, how long it takes to come out of him, and its size. */
    public static final int GHOST_HOLDS = 14, GHOST_COMES = 60;
    /** How far off somebody else may be for it to go for them. */
    public static final double GHOST_REACH = 40;
    public static final float GHOST_SIZE = 1.35F;
    public static final double CLAW = 5.6, TAIL_IN = 4.5, TAIL_OUT = 17, JAWS_LONG = 25, JAWS_HALF = 3.1;
    public static final double TAIL_HALF = Math.toRadians(100);

    /** Whether {@code foe}, {@code half} wide and its feet at {@code feet}, is in the Dragon's blow made at {@code at} toward {@code to}. */
    public static boolean ghostHits(Ghost ghost, Vec3 at, Vec3 to, Vec3 feet, double half) {
        double up = feet.y - at.y, flat = Math.hypot(feet.x - at.x, feet.z - at.z);
        if (up < -4) return false;
        return switch (ghost) {
            case CLAW -> flat <= CLAW + half && up < 4;
            case JAWS -> up < 4.5 && Duel.off(feet, at, to) <= JAWS_HALF + half;
            case TAIL -> {
                if (up > Duel.JUMP_CLEAR || flat < TAIL_IN - half || flat > TAIL_OUT + half) yield false;
                Vec3 way = Duel.flat(to.subtract(at));
                yield Math.acos(Mth.clamp(((feet.x - at.x) * way.x + (feet.z - at.z) * way.z) / Math.max(0.01, flat), -1, 1)) <= TAIL_HALF;
            }
        };
    }

    /** All the Endings: how long he holds it over the middle, how high, and what it takes from anyone it can see. */
    public static final int ENDINGS = 122, ENDINGS_BLAST = 26;
    public static final double ENDINGS_UP = 7.5, ALTAR_NEAR = 7;
    public static final float ENDINGS_DAMAGE = 26;

    // ------------------------------------------------------------------
    // His own time
    // ------------------------------------------------------------------

    /** The second he does again: how long after the string it starts, how long it stays, and how much of the blow is left in it. */
    public static final int ECHO_AFTER = 15, ECHO_FADES = 12;
    public static final float ECHO_DAMAGE = 0.55F;
    public static int echoEvery(int phase) { return phase == 1 ? 420 : phase == 2 ? 340 : 280; }
    /** Undoing his guard breaking: how long the way back takes, how far back he goes, and how near its end you can catch him. */
    public static final int UNDO = 34, UNDO_BACK = 62;
    public static final double UNDO_CATCH = 4.2;
    /** What that leaves worn if nobody does. */
    public static final float UNDO_LEAVES = 0.45F;

    // ------------------------------------------------------------------
    // More of him (the user, December 23, 2026: he "should be able to clone himself and have multiple clones", and does it with
    // Space-Time: he "would flicker back and forth between multiple different positions depending on how many clones are being made")
    // ------------------------------------------------------------------

    /** He splits: how long all of it takes, and from when in it he is in every one of the places at once. */
    public static final int SPLIT = 46, EVERYWHERE = 38;
    /** How long he stands in a place before he is in the next: less each time. */
    private static final int[] STANDS = {6, 5, 4, 4, 3, 3, 3};
    private static final int STANDS_LAST = 2;
    /** When in the splitting he comes to his {@code step}th place (0: where he stood when he began). */
    public static int comes(int step) {
        int at = 0;
        for (int i = 0; i < step; i++) at += i < STANDS.length ? STANDS[i] : STANDS_LAST;
        return at;
    }
    /** How many times he has moved, {@code age} ticks into it. */
    public static int moves(float age) {
        int step = 0;
        while (comes(step + 1) <= age) step++;
        return step;
    }
    /**
     * Whether he is in place {@code place} of {@code places} (0: where he began, then one for each copy), {@code age} ticks into
     * splitting: round them all in turn, and at the last in all of them.
     */
    public static boolean there(float age, int place, int places) { return age >= EVERYWHERE || moves(Math.max(0, age)) % places == place; }
    /** Where he was this many ticks ago he can still be hit: a blow aimed at him there has already left. */
    public static final int STILL_THERE = 4;
    public static boolean caught(int age, int place, int places) {
        for (int back = 0; back <= STILL_THERE; back++) if (there(Math.max(0, age - back), place, places)) return true;
        return false;
    }
    /** The first time, all of him stop to laugh at you: how long, and when in it each brings his heel down (as his line has typed out). */
    public static final int MOCKS = 62, HEEL = 38;
    /** Where that is: in front of his right foot. */
    public static Vec3 underfoot(Vec3 feet, Vec3 facing) { return feet.add(facing.scale(0.62)).add(new Vec3(-facing.z, 0, facing.x).scale(0.14)); }
    /** How long they stand there before they come at you, any other time. */
    public static final int COPIES_WAIT = 16;
    /** Not before this many ticks of the fight, and this long after the last of them is gone. */
    public static final int COPIES_FROM = 260, COPIES_AGAIN = 560;
    /** How long they stay if nobody breaks them, and how long going back into him takes. */
    public static final int COPIES_STAY = 380, FOLDS = 14;
    /** One for each of the others, never more than this in a phase, and one more against five or more; and one even for somebody who came alone. */
    public static int copies(int phase, int fighters) { return Math.clamp(fighters - 1, 1, (phase == 1 ? 2 : phase == 2 ? 3 : 4) + (fighters >= 5 ? 1 : 0)); }
    /** How far from him they stand, spread round him with the first toward whoever it is for. */
    public static final double COPY_OUT = 3.4;
    public static Vec3 stepsOut(Vec3 me, Vec3 toward) { return me.add(new Vec3(toward.x - me.x, 0, toward.z - me.z).normalize().scale(COPY_OUT)); }
    /** What a copy's blows are worth beside his, more of it against a crowd (Crowd). */
    public static float copyDamage(int fighters) { return COPY_DAMAGE + 0.2F * Crowd.press(fighters); }
    /** That, for one or two of them; what it takes to break one, as a share of all his health; the most one blow takes of that. */
    public static final float COPY_DAMAGE = 0.5F, COPY_SHARE = 0.022F, COPY_CAP = 0.4F;
    /** What each one broken costs him (of his health, and of his guard), what each that comes home mends of his guard, and how long he reels if nobody let one home. */
    public static final float COPY_COSTS = 0.008F, COPY_WEARS = 0.12F, COPY_MENDS = 0.15F;
    public static final int COPIES_REEL = 46;
    /** Its breath between strings, how near it comes, and past what it comes running. */
    public static int copyRests(RandomSource random) { return 26 + random.nextInt(16); }
    public static final double COPY_KEEPS = 4.4, COPY_RUNS = 9;
    /** Its strings: shorter than his, and always from the claws. {@code far}: whoever it is for keeps off, so it leaps. */
    public static List<Cut> copyString(int turn, boolean far) {
        if (far) return List.of(pounce(0, 30));
        return turn % 2 == 0 ? List.of(right(0, 16), left(20, 14)) : List.of(quickLeft(0, 15), quickRight(17, 12), right(31, 20));
    }

    // ------------------------------------------------------------------
    // What he does about a crowd (endgame/InheritanceCrowd)
    // ------------------------------------------------------------------

    /** How much of the way they are going he leads somebody who keeps running, and the fastest (blocks a tick) he takes them to be going. */
    public static final double LEADS = 0.9, LEADS_MOST = 0.42;
    /** One Finger: how long a set of lines takes to land, how soon the next is drawn, and how many sets in a phase. */
    public static final int FINGER = 24, FINGER_AGAIN = 17;
    public static int fingers(int phase) { return 1 + Math.clamp(phase, 1, 3); }
    /** How far a line reaches, how far past whoever it is for it goes, and half its width. */
    public static final double FINGER_REACH = 28, FINGER_PAST = 4, FINGER_HALF = 0.8;
    public static final float FINGER_DAMAGE = 11;
    /**
     * The Hunger: how long he reaches for them, how long he draws before their power is his and how long he keeps it; how far he
     * can do it from, and how long they must be out of his sight to be rid of him.
     */
    public static final int HUNGER = 26, HUNGER_TAKES = 80, HUNGER_KEEPS = 240, HUNGER_BLIND = 8;
    public static final double HUNGER_REACH = 32;
    /** What the others must do to him to cut it (a share of his health), what that wears off his guard, what it mends of it a tick, and what it does to them if nobody does. */
    public static final float HUNGER_CUT = 0.012F, HUNGER_WEARS = 0.25F, HUNGER_MENDS = 0.004F, HUNGER_DAMAGE = 8;

    // ------------------------------------------------------------------
    // The changes of phase
    // ------------------------------------------------------------------

    /** The wings tear out of his back at this tick of the first change; and how far the gust of it throws anyone. */
    public static final int WINGS_OUT = 30, WINGS_CHANGE = 66;
    public static final double GUST = 9;
    /** The last change: he goes up, the ribs come up out of the ground, the Dragon comes out of him, and he comes down. */
    public static final int LIFTS = 18, RIBS_AT = 22, GHOST_AT = 44, DRAGON_CHANGE = 118;
    /** Four stones fall as it comes, so there is something to stand behind: how far out, and when. */
    public static final double PILE_OUT = 15;
    public static final int PILES_AT = 34;
    /** How far up he is held through the last change, {@code age} ticks in. */
    public static double lifted(float age) {
        return 4.5 * Beats.move(age, LIFTS, LIFTS + 22, Beats.Ease.SMOOTH) * (1 - Beats.move(age, DRAGON_CHANGE - 12, DRAGON_CHANGE, Beats.Ease.DRIVE));
    }
}
