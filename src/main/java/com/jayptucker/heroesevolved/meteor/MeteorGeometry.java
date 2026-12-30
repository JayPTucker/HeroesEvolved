package com.jayptucker.heroesevolved.meteor;

import net.minecraft.world.phys.Vec3;

/**
 * Every number a meteor and its drawing share: where it is in the sky at each moment of its fall, how big its rock, its
 * body and its blast are, how long its warning ring takes to fill (exactly as long as the fall), how much it can take
 * before it breaks, and where it sheds its pieces. The server's body ({@link MeteorEntity}) and the client's drawn rock
 * read the same {@link #position}.
 */
public final class MeteorGeometry {
    private MeteorGeometry() {}

    /**
     * A falling star: twenty seconds' fall, a blast of 6, a crater of 4. (Faster since players found them too slow; both
     * bigger since December 2026, the user: "explosions are bigger, especially the great meteor's".)
     */
    public static final int FALL = 400;
    public static final float BLAST = 6, CRATER = 4;
    /** A great meteor: eighty seconds' fall, a blast of 30, a crater of 16 (the config's {@code meteors.greatTicks}). */
    public static final int GREAT_FALL = 1600;
    public static final float GREAT_BLAST = 30, GREAT_CRATER = 16;
    /** How far off and how high each starts, from where it lands. */
    public static final double FAR = 170, HIGH = 190, GREAT_FAR = 420, GREAT_HIGH = 320;
    /** The burning rock's radius, whole. */
    public static final float ROCK = 0.9F, GREAT_ROCK = 4.0F;

    /** Falling stars land this far from a player: on land or in water, wherever the roll falls. */
    public static final double NEAREST = 24, FURTHEST = 96;

    // ------------------------------------------------------------------
    // Where they land, when, and what they leave (December 2026, step 5 of the rework, the user: "no home protection",
    // "random landings": a village, the wild or the sea).
    // ------------------------------------------------------------------

    /**
     * Where a starfall night's great meteor comes down: on a village near a player this share of nights it falls (if one
     * is near enough), at sea this share (if there is open water near), and otherwise on open ground near a player, their
     * home included.
     */
    public static final double VILLAGE_SHARE = 0.5, SEA_SHARE = 0.2;
    /** A great meteor in the wild or at sea lands this far from the player it is near: in sight, and in reach. */
    public static final double WILD_NEAREST = 64, WILD_FURTHEST = 160;
    /** Open water: this deep at least where it lands, and water this far round it on every side. */
    public static final int SEA_DEPTH = 3, SEA_WIDE = 10;
    /** In water, its meteorite sinks this far at most to the bed; deeper, it is lost. */
    public static final int SEABED = 64;

    /**
     * How thick the shower is at {@code night} (0 at dusk, 1 at dawn): a few at dusk, a peak at midnight, thinning to dawn,
     * as a real shower peaks after midnight. Its mean over the night is about 1, so the night brings as many stars as an
     * even one would.
     */
    public static float intensity(float night) {
        float t = Math.max(0, Math.min(1, night));
        return 0.4F + 0.9F * (float) Math.sin(Math.PI * t);
    }

    /** A night's great meteor comes this far into the night at the earliest, and up to this much later: at its peak. */
    public static final int GREAT_EARLIEST = 3_000, GREAT_SPREAD = 3_000;

    /**
     * Stopping one pays better than letting it land. A falling star struck down rains this many Helixite Shards where it
     * was going; a great one broken in the sky lets its heart fall there (this many blocks of meteorite and shards: about
     * what its crater would have held, without the crater). Each who struck a great one earns Mastery by their share of it,
     * the whole of a boss's reward from {@link #FULL_SHARE} of its rock up; a falling star's breaker earns
     * {@link #STAR_MASTERY}.
     */
    public static final int STAR_SHARDS = 3, HEART_METEORITE = 4, HEART_SHARDS = 6;
    public static final int STAR_MASTERY = 6, GREAT_MASTERY = 120;
    public static final float FULL_SHARE = 0.25F;

    /** The Mastery a share of a great meteor ({@code taken} of {@code max}) earns: none for nothing, all from a quarter. */
    public static int mastery(float taken, float max) {
        if (!(taken > 0) || !(max > 0)) return 0;
        return Math.max(1, Math.round(GREAT_MASTERY * Math.min(1, taken / max / FULL_SHARE)));
    }

    /**
     * The path has two legs (December 2026: a meteor must be in reach long enough to fight). The long approach runs from
     * where it starts down to its <em>entry</em>, this share of the way back from where it lands (a great one's is about
     * 75 blocks off its ring), slowing as the air thickens; then the final descent, which takes the rest of the fall and
     * speeds up into the ground. Within a power's reach of the ring it is in sight for most of that last leg.
     */
    public static final double ENTRY = 0.14;
    /** The share of the fall the approach takes; the final descent has the rest. */
    public static final float SPLIT = 0.45F;
    /** How sharply the approach slows into its entry and the descent speeds out of it. */
    public static final double EASE = 1.3;
    /**
     * One that starts lower than this over where it lands (a piece broken off) falls straight there, speeding up. So does
     * a piece of the End, from as high as it comes (December 2026, the user: "make the end debris falling in 2.0 not slow
     * down before it hits the ground"): nobody has to have time to break it, so it may come in hard.
     */
    public static final double DIRECT = 120, DIRECT_EASE = 1.6;

    /**
     * Its body (what blows hit) is this much wider than the rock drawn, so a hit that looks like it struck, strikes
     * (fight-design.md: the hit area a little bigger than the limb).
     */
    public static final float BODY = 2.6F;
    /** Whole, a falling star takes 16 (two hits of a power); a great meteor 400, raised for a party (BossScaling). */
    public static final float HEALTH = 16, GREAT_HEALTH = 400;
    /** A great meteor's level of power its health is tuned for: a fighter at it counts as one. */
    public static final int BASELINE = 3;
    /** No single blow takes more than this share of its health (at least {@link #LEAST_CAP}). */
    public static final float HIT_CAP = 0.08F, LEAST_CAP = 8;
    /**
     * How much a blow counts against it (December 2026, the user: "guns (unless explosives) shouldn't do much damage.
     * Arrows should do practically nothing"). A gifted player's power counts fully, or more with a key that hits out of
     * reach ({@code BossLocks}); explosions count fully, whoever set them off.
     */
    public static final float ARROW = 0.02F, BULLET = 0.1F, PLAIN = 0.25F;
    /**
     * An aimed power use ({@code BossLocks.used}) takes this share of its health at once (a strong key, a good one), and at
     * least this much: half a falling star, or a third.
     */
    public static final float STRONG_AIMED = 0.08F, GOOD_AIMED = 0.05F, STRONG_AIMED_LEAST = 8, GOOD_AIMED_LEAST = 5;
    /**
     * No more than this share of its health comes off in any second (at least {@link #LEAST_SECOND}), whoever strikes: a
     * great one takes seven seconds of everything a party has, and it is in reach for about twenty.
     */
    public static final float SECOND_CAP = 0.15F, LEAST_SECOND = 16;
    /** As a great meteor's health falls past each of these shares, a piece breaks off it and falls as a star of its own. */
    public static final float[] SHED = {0.75F, 0.5F, 0.25F};
    /** Broken up, a great meteor falls as this many stars, landing within this far of its ring's middle. */
    public static final int SHARDS = 4;
    public static final double SHARD_SPREAD = 16;
    /** Broken this high over its ring or higher, a great meteor's pieces burn up in the sky and never land. */
    public static final double BURN_UP = 30;
    /** A blast and crater shrink with what is left of the rock: this share remains of a rock with nothing left. */
    public static final float LEAST_BLAST = 0.45F;
    /** A piece's fall, at least and at most. */
    public static final int PIECE_FALL = 100, PIECE_FALL_MOST = 300;

    // ------------------------------------------------------------------
    // What powers do to it beyond their blows (December 2026, step 4 of the rework: Telekinesis holds it back and
    // steers it, a sonic blow cracks it, fire then ice shatters it, Geokinesis braces the ground, shields cover the village,
    // and an Offense Super has a version for it).
    // ------------------------------------------------------------------

    /**
     * A telekinetic's grip reaches a meteor this far, and an aimed power use ({@code BossLocks.used}) reaches one this far
     * too: it is big enough to take hold of farther off than a creature. It was 48 (grip) and 32 (aimed), measured to a
     * rock that starts {@link #FAR} out and {@link #HIGH} up, so only someone standing under it could reach it before it
     * landed (Trello #251: "make sure you do not have to be within the circle ... at least 48-64 blocks away works").
     * At 128, someone 64 blocks from the ring on its far side still reaches the rock for the last third of its fall.
     */
    public static final double GRIP_REACH = 128, AIM_REACH = 128;
    /** A great meteor gripped falls at this share of its pace for each hand on it; a falling star is held still. */
    public static final float GRIP_PACE = 0.4F;
    /** A grip slides the landing spot toward the telekinetic's aim this many blocks a tick, at most this far from where it was going. */
    public static final double STEER = 0.1, STAR_STEER = 0.25, STEER_MOST = 48, STAR_STEER_MOST = 32;
    /** Pressing Grip again flings the landing spot this far on toward the aim and lets go. */
    public static final double FLING = 8, STAR_FLING = 16;
    /** A sonic blow sets it ringing this long; while it rings every blow cracks this much deeper, and the caps rise as much. */
    public static final int RING_TICKS = 80;
    public static final float CRACKED = 1.5F;
    /** A firebender's blow leaves it white-hot this long; a cryokinetic's power reaching it then shatters a share off it. */
    public static final int HOT_TICKS = 100;
    public static final float THERMAL_SHARE = 0.12F, THERMAL_LEAST = 16;
    /** A quake user's power used this close before a landing, inside its ring, braces the ground: harm and shove are this much. */
    public static final int BRACE_TICKS = 30;
    public static final float BRACED = 0.5F, BRACED_CRATER = 0.7F;
    /**
     * The ground locks this long before it lands: the brace's plates are laid over eight ticks and its ring closes over
     * six more (MeteorAnswerArt.brace), so the drawing finishes as the rock strikes instead of under its dust.
     */
    public static final int BRACE_LEAD = 14;
    /** A shield-maker the blast reaches covers every villager and friend this near. */
    public static final double COVER = 6;
    /** An Offense Super has a meteor in its sights this far off, within this angle of the look, and takes this share of a great one. */
    public static final double STRIKE_REACH = 64, STRIKE_ANGLE = Math.toRadians(14);
    public static final float STRIKE_SHARE = 0.35F;

    /**
     * A Super on a meteor, tick by tick (server and drawing read the same): it winds up until {@code wind}; reaches the
     * rock at {@code arrive} (the body arrives beside it, the shot leaves the hand, the hands close round it); lands its
     * blow at {@code strike}; is home by {@code home}; and ends at {@code length}.
     */
    public record Strike(int wind, int arrive, int strike, int home, int length) {}

    /**
     * How fast a body rises to a meteor and comes home, and a shot flies to it (blocks a tick, on average: an eased path
     * peaks at half again, which keeps a body under the 3.9 a tick a swept move can take without its own motion payload).
     */
    public static final double RISE_SPEED = 2.4, SHOT_SPEED = 4;
    /** A rising caster sets the blow over this many ticks: the axe kick and the claws three, the drill (through the rock) five. */
    public static final int SET = 3, DRILL_SET = 5;

    /**
     * The timeline of a Super on a rock {@code distance} off: {@code approach} 0 rises to it (wind 8, the climb, 12 ticks
     * to set the blow, a breath, the way home), 1 launches at it (wind 20, the flight), 2 closes on it (16 ticks for the
     * hands to reach it, the squeeze, the blow at 40).
     */
    public static Strike strike(int approach, double distance) {
        return switch (approach) {
            case 0 -> {
                int rise = (int) Math.max(10, Math.min(28, Math.round(distance / RISE_SPEED)));
                int arrive = 8 + rise, strike = arrive + 12, home = strike + 6 + rise;
                yield new Strike(8, arrive, strike, home, home + 6);
            }
            case 2 -> new Strike(16, 16, 40, 40, 60);
            default -> {
                int flight = (int) Math.max(5, Math.min(16, Math.round(distance / SHOT_SPEED)));
                yield new Strike(20, 20, 20 + flight, 20 + flight, 20 + flight + 24);
            }
        };
    }

    public static double steer(boolean great) { return great ? STEER : STAR_STEER; }
    public static double steerMost(boolean great) { return great ? STEER_MOST : STAR_STEER_MOST; }
    public static double fling(boolean great) { return great ? FLING : STAR_FLING; }
    /** How fast a meteor with {@code hands} gripping it falls. */
    public static float gripPace(boolean great, int hands) { return hands <= 0 ? 1 : great ? (float) Math.pow(GRIP_PACE, hands) : 0; }
    /** The share of the grip's table drain a meteor costs to hold: a great one more for more rock left. */
    public static float gripCost(boolean great, float mass) { return great ? 0.4F + 0.6F * Math.max(0, Math.min(1, mass)) : 0.5F; }
    /** What thermal shock takes off a meteor that can take {@code max}. */
    public static float thermal(float max) { return Math.max(max * THERMAL_SHARE, THERMAL_LEAST); }

    /** Where it starts in the sky, for one landing at {@code land} from {@code azimuth} (radians). */
    public static Vec3 start(Vec3 land, double azimuth, boolean great) {
        double far = great ? GREAT_FAR : FAR, high = great ? GREAT_HIGH : HIGH;
        return land.add(Math.cos(azimuth) * far, high, Math.sin(azimuth) * far);
    }

    /** Where its long approach ends and its final descent begins. */
    public static Vec3 entry(Vec3 start, Vec3 land) {
        return land.add(start.subtract(land).scale(ENTRY));
    }

    /**
     * Where it is {@code fallen} of the way down (0 to 1): along its approach to its entry, slowing as it comes; then down
     * its final descent, faster as it nears the ground. {@code end} is a piece of the End, which never slows.
     */
    public static Vec3 position(Vec3 start, Vec3 land, float fallen, boolean end) {
        float u = Math.max(0, Math.min(1, fallen));
        // A piece of the End, or one breaking off low in the sky, has no long approach: it keeps falling, faster as it comes.
        if (end || start.y - land.y < DIRECT) return start.lerp(land, Math.pow(u, DIRECT_EASE));
        Vec3 entry = entry(start, land);
        if (u < SPLIT) {
            double w = u / SPLIT;
            return start.lerp(entry, 1 - Math.pow(1 - w, EASE));
        }
        double v = (u - SPLIT) / (1 - SPLIT);
        return entry.lerp(land, Math.pow(v, EASE));
    }

    public static float blast(boolean great) { return great ? GREAT_BLAST : BLAST; }
    public static float crater(boolean great) { return great ? GREAT_CRATER : CRATER; }
    public static int fall(boolean great) { return great ? GREAT_FALL : FALL; }
    /** The rock's radius, whole. */
    public static float rock(boolean great) { return great ? GREAT_ROCK : ROCK; }
    /** The rock's radius with {@code mass} of it left (0 to 1): a great one visibly loses what breaks off it. */
    public static float rock(boolean great, float mass) { return rock(great) * (0.6F + 0.4F * Math.max(0, Math.min(1, mass))); }
    /** Its body's width with {@code mass} of it left. */
    public static float body(boolean great, float mass) { return rock(great, mass) * BODY; }
    public static float health(boolean great) { return great ? GREAT_HEALTH : HEALTH; }
    /** The most one blow takes off a meteor that can take {@code max}. */
    public static float hitCap(float max) { return Math.max(HIT_CAP * max, LEAST_CAP); }
    /** The most that comes off a meteor that can take {@code max} in any second. */
    public static float secondCap(float max) { return Math.max(SECOND_CAP * max, LEAST_SECOND); }
    /** What an aimed power use takes off a meteor that can take {@code max}. */
    public static float aimed(float max, boolean strong) {
        return Math.max(max * (strong ? STRONG_AIMED : GOOD_AIMED), strong ? STRONG_AIMED_LEAST : GOOD_AIMED_LEAST);
    }
    /** What its landing does, with {@code mass} of it left: blast, crater and harm all shrink with it. */
    public static float left(float mass) { return LEAST_BLAST + (1 - LEAST_BLAST) * Math.max(0, Math.min(1, mass)); }

    // ------------------------------------------------------------------
    // Heard and felt (December 2026, the user: a strike is heard from far away, and the ground rumbles and shakes like
    // the grocery store's wave on the Last Day, harder the nearer you are). The server says when and where; each client
    // works out what it hears and feels from these, at its own distance.
    // ------------------------------------------------------------------

    /** Sound crosses this many blocks a tick (343 m/s); a jolt through the ground this many, so it is felt before it is heard. */
    public static final double SOUND = 17.15, GROUND = 120;
    /** How far off a falling star is heard, and a great meteor. */
    public static final double HEARD = 400, GREAT_HEARD = 1400;
    /** Nearer than this a boom is the sharp one, with its crack; further, the low rolling one. */
    public static final double NEAR = 60, GREAT_NEAR = 200;
    /** How far off a landing shakes the ground, and how hard at its middle (a camera shake's strength, about 1.5 degrees each). */
    public static final double FELT = 110, GREAT_FELT = 640;
    public static final float JOLT = 1.4F, GREAT_JOLT = 3.2F;
    /** How long the ground shakes at a landing's middle, and at the edge of where it is felt. */
    public static final int JOLT_TICKS = 24, GREAT_JOLT_TICKS = 70, JOLT_LEAST_TICKS = 8;
    /** Before it lands the ground rumbles this far round where it will, for this long, building to this shake at its middle. */
    public static final double RUMBLE = 72, GREAT_RUMBLE = 280;
    public static final int RUMBLE_TICKS = 100, GREAT_RUMBLE_TICKS = 500;
    public static final float RUMBLE_SHAKE = 0.22F, GREAT_RUMBLE_SHAKE = 0.6F;

    /** What a boom is: a landing, a meteor bursting in the sky, or a piece breaking off one. */
    public enum Boom {
        LANDED(1, 0.25F), BURST(0.85F, 0.35F), SHED(0.55F, 0.15F);

        /** How loud it is beside a landing; how hard its air blast rattles what it reaches, beside a landing's jolt. */
        public final float loud, rattle;

        Boom(float loud, float rattle) { this.loud = loud; this.rattle = rattle; }

        public static Boom of(int ordinal) { return values()[Math.floorMod(ordinal, values().length)]; }
    }

    public static double heard(boolean great) { return great ? GREAT_HEARD : HEARD; }
    public static double near(boolean great) { return great ? GREAT_NEAR : NEAR; }
    public static double felt(boolean great) { return great ? GREAT_FELT : FELT; }

    /** Ticks until a boom {@code distance} off is heard. */
    public static int heardAfter(double distance) { return (int) Math.round(Math.max(0, distance) / SOUND); }

    /** Ticks until a landing {@code distance} off is felt. */
    public static int feltAfter(double distance) { return (int) Math.round(Math.max(0, distance) / GROUND); }

    /**
     * How loud a boom is {@code distance} off (0 to 1): loudest at its middle, nothing past where it is heard, quieter for
     * the rock it lost ({@code left}, {@link #left}).
     */
    public static float loud(boolean great, Boom boom, float left, double distance) {
        double k = 1 - distance / heard(great);
        if (k <= 0) return 0;
        return (float) (boom.loud * (0.5 + 0.5 * Math.min(1, left)) * Math.pow(k, 1.5));
    }

    /** How hard the ground shakes {@code distance} from a landing: hardest at its middle, nothing past where it is felt. */
    public static float jolt(boolean great, float left, double distance) {
        double k = 1 - distance / felt(great);
        if (k <= 0) return 0;
        return (float) ((great ? GREAT_JOLT : JOLT) * Math.min(1, left) * k * k);
    }

    /** How long that shake lasts: longest at the middle. */
    public static int joltTicks(boolean great, double distance) {
        double k = Math.max(0, 1 - distance / felt(great));
        return (int) Math.round(JOLT_LEAST_TICKS + ((great ? GREAT_JOLT_TICKS : JOLT_TICKS) - JOLT_LEAST_TICKS) * k);
    }

    /** How hard a boom's air blast rattles {@code distance} off, as it arrives. */
    public static float rattle(boolean great, Boom boom, float left, double distance) {
        return jolt(great, left, distance) * boom.rattle;
    }

    /** How near its landing is, for its rumble: 0 when the rumble starts, {@code ticksLeft} before it lands, to 1 as it does. */
    public static float closeness(boolean great, int ticksLeft) {
        int span = great ? GREAT_RUMBLE_TICKS : RUMBLE_TICKS;
        return ticksLeft >= span ? 0 : 1 - Math.max(0, ticksLeft) / (float) span;
    }

    /** How hard the ground rumbles {@code distance} from where it will land, {@code ticksLeft} before it does. */
    public static float rumble(boolean great, float left, int ticksLeft, double distance) {
        float k = closeness(great, ticksLeft);
        double d = 1 - distance / (great ? GREAT_RUMBLE : RUMBLE);
        if (k <= 0 || d <= 0) return 0;
        return (float) ((0.03F + (great ? GREAT_RUMBLE_SHAKE : RUMBLE_SHAKE) * k * k) * Math.min(1, left) * d);
    }

    /** How loud that rumble is (0 to 1). */
    public static float rumbleLoud(boolean great, float left, int ticksLeft, double distance) {
        float k = closeness(great, ticksLeft);
        double d = 1 - distance / (great ? GREAT_RUMBLE : RUMBLE);
        if (k <= 0 || d <= 0) return 0;
        return (float) (Math.pow(k, 1.4) * (0.6 + 0.4 * Math.min(1, left)) * Math.sqrt(d) * (great ? 1 : 0.6));
    }

    // ------------------------------------------------------------------
    // The landing, paced (December 2026). A shock ring runs out from where it struck along {@link #front}, which the
    // server (meteor/Impact) and the drawing (MeteorArt) both read: it hurts what is inside the blast and shoves what is
    // past it, breaks windows out to its edge and flattens trees most of the way, as it gets to them. The crater is dug
    // under the dust in the first ticks, rubble is thrown out of it, and the dust hangs over it a while.
    // ------------------------------------------------------------------

    /** How far the shock ring runs: a falling star's, a great meteor's (each shrinks with the rock lost, as the blast does). */
    public static final float SHOCK = 16, GREAT_SHOCK = 64;
    /** How long it takes to get there: fast at first, slowing as it spreads (a blast wave's radius grows as the root of time). */
    public static final int SHOCK_TICKS = 10, GREAT_SHOCK_TICKS = 26;
    /** Trees are flattened out to this share of the shock ring; windows break all the way to its edge. */
    public static final float TREES = 0.7F;
    /** Past the blast, windows break with this chance at the blast's edge, falling to {@link #LAST_GLASS} at the ring's. */
    public static final float FIRST_GLASS = 0.95F, LAST_GLASS = 0.35F;
    /** Past the blast the ring shoves: this hard at the blast's edge (and this far up), falling to nothing at its own. */
    public static final double SHOVE = 1.1, SHOVE_UP = 0.35;
    /** The crater is dug over this many ticks, under the dust. */
    public static final int DIG_TICKS = 3, GREAT_DIG_TICKS = 10;
    /** Rubble thrown out of the crater, landing between its rim and a little past the blast. */
    public static final int EJECTA = 8, GREAT_EJECTA = 64;
    public static final float EJECTA_REACH = 1.15F;
    /** How long the dust hangs over it, and how high its column rises. */
    public static final int DUST_TICKS = 100, GREAT_DUST_TICKS = 300;
    public static final float COLUMN = 9, GREAT_COLUMN = 44;

    public static float shock(boolean great) { return great ? GREAT_SHOCK : SHOCK; }
    public static int shockTicks(boolean great) { return great ? GREAT_SHOCK_TICKS : SHOCK_TICKS; }
    public static int digTicks(boolean great) { return great ? GREAT_DIG_TICKS : DIG_TICKS; }
    public static int ejecta(boolean great) { return great ? GREAT_EJECTA : EJECTA; }
    public static int dustTicks(boolean great) { return great ? GREAT_DUST_TICKS : DUST_TICKS; }
    public static float column(boolean great) { return great ? GREAT_COLUMN : COLUMN; }

    /**
     * How far the shock ring has run {@code ticks} after a landing with {@code left} of its rock ({@link #left}): out to
     * {@link #shock} in {@link #shockTicks}, as the root of the time, so it covers the same ground every tick.
     */
    public static float front(boolean great, float left, float ticks) {
        float k = Math.max(0, Math.min(1, ticks / shockTicks(great)));
        return shock(great) * Math.max(0, Math.min(1, left)) * (float) Math.sqrt(k);
    }

    /** The chance a window {@code distance} from a landing breaks as the ring reaches it (always, inside the blast). */
    public static float glass(boolean great, float left, double distance) {
        float blast = blast(great) * left, shock = shock(great) * left;
        if (distance <= blast) return 1;
        if (distance > shock) return 0;
        return FIRST_GLASS + (LAST_GLASS - FIRST_GLASS) * (float) ((distance - blast) / Math.max(1, shock - blast));
    }

    /** How hard the ring shoves something {@code distance} off, past the blast (0 past its edge). */
    public static double shove(boolean great, float left, double distance) {
        float blast = blast(great) * left, shock = shock(great) * left;
        if (distance > shock) return 0;
        if (distance <= blast) return 1;
        double k = 1 - (distance - blast) / Math.max(1, shock - blast);
        return k * k;
    }

    /** Whether a great meteor's set piece is drawing: a small one's blast is at most {@link #BLAST}, a great one's never under this. */
    public static boolean greatBlast(float blast) { return blast > (BLAST + GREAT_BLAST * LEAST_BLAST) / 2; }
}
