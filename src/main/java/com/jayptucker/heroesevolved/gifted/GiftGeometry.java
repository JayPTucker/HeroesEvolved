package com.jayptucker.heroesevolved.gifted;

import java.util.Map;
import java.util.Set;

/**
 * The shapes of gifted mobs' moves ({@link MobMoves}), read by the server and the drawing alike: how far a move that
 * bursts out of the caster reaches (the ring {@code GiftArt.cast} draws at its feet fills to exactly that), which moves
 * fix their spot on a mark of their own (so their windup is the mark's), and the patterns an unbound mob strings its
 * moves into.
 */
public final class GiftGeometry {
    private GiftGeometry() {}

    /** Telekinesis's storm lifts everyone this near. */
    public static final double TK_STORM = 9;
    /** Cryokinesis: the cold snap and the blizzard. */
    public static final double COLD_SNAP = 6, BLIZZARD = 9;
    /** Induced Radioactivity's meltdown pulse; damage falls to nothing a little past it. */
    public static final double MELTDOWN = 10, MELTDOWN_FALLOFF = 13;
    /** Geokinesis's ground pound. */
    public static final double GROUND_POUND = 7;
    /** Sonic Resonance's burst. */
    public static final double SONIC_BURST = 5;
    /** Superspeed's whirlwind, at a spot fixed when it starts to spin up. */
    public static final double WHIRLWIND = 6;
    /** Hydrokinesis's drench, at a spot fixed when it starts. */
    public static final double DRENCH = 3;
    /** Geokinesis's pillar, rising under a spot fixed when it starts. */
    public static final double PILLAR = 1.6;
    /** Electrokinesis: the sky's strike round its mark, and how far a Dead Short's ring reaches (past its edge the line lets go). */
    public static final double STRIKE = 2.5, DEAD_SHORT = 8;
    /** Vibe's floor that drops out of the sky. */
    public static final double RIFT = 3;
    /** How long the two warnings take to fill ({@code GIFT_STRIKE_WARN}, {@code GIFT_RIFT_ZONE}): their moves' own windups. They stay a moment full. */
    public static final int STRIKE_FILLS = 30, RIFT_FILLS = 26;
    /** Power Amplification's red storm. */
    public static final double RED_STORM = 6;
    /**
     * Moves that fix a spot ({@code GiftedMob.mark}) and how far round it their hit lands, as their landing reads it:
     * what {@code combat/Telegraphs} warns of.
     */
    private static final Map<String, Double> MARKED = Map.ofEntries(
            Map.entry("thunderstrike", STRIKE), Map.entry("frequency_lock", RIFT), Map.entry("breach_step", MobVibe.REACH), Map.entry("firestorm", 4.5),
            Map.entry("whirlwind", WHIRLWIND), Map.entry("dive", MobMoves.DIVE_RADIUS), Map.entry("pillar_ambush", PILLAR),
            Map.entry("assembled_crossfire", 2.7), Map.entry("shard_storm", 4.2), Map.entry("drench", DRENCH), Map.entry("geyser", 2.5));
    /** Moves whose mark sets a lane out from the caster: its half width, and how long it runs (0: to the mark). */
    private static final Map<String, double[]> LANED = Map.of("fault_line", new double[]{1.8, 16}, "skyburst", new double[]{MobMoves.LANE_HALF_WIDTH, 0});

    /** How far round its mark {@code move}'s hit lands, or 0 if it marks no spot. */
    public static double marked(String move) { return MARKED.getOrDefault(move, 0.0); }

    /** {@code move}'s lane from the caster ({half width, length or 0 for to the mark}), or null. */
    public static double[] laned(String move) { return LANED.get(move); }

    /** The windup of a move whose spot is drawn by a landing mark: exactly the mark's length ({@code Piece.GIFT_LANDING_MARK}). */
    public static final int LANDING_MARK = 20;

    private static final Map<String, Double> AROUND = Map.of(
            "tk_storm", TK_STORM, "cold_snap", COLD_SNAP, "blizzard", BLIZZARD, "meltdown_pulse", MELTDOWN,
            "ground_pound", GROUND_POUND, "sonic_burst", SONIC_BURST, "red_storm", RED_STORM, Guards.BURSTS, GuardGeometry.BURST,
            "storm_surge", DEAD_SHORT);

    /**
     * How far a move that bursts out of the caster itself reaches, or 0 for one that doesn't. The cast ring at its feet
     * is drawn this wide while it winds up, so standing outside the ring is standing out of reach.
     */
    public static double around(String move) { return AROUND.getOrDefault(move, 0.0); }

    /**
     * Moves whose spot is drawn by a mark with its own length (a landing ring, a lane): their windup is never stretched
     * for a weaker party, or the mark would fill before the blow.
     */
    public static final Set<String> FIXED = Set.of("dive", "skyburst", "whirlwind", "drench", "pillar_ambush");

    /**
     * Patterns: once a mob is unbound, each of these moves is followed straight away by the next, the first setting up
     * the second (a pin and then the throw, the slowing lightning and then the strike from the sky). A pattern is the
     * power's own, so learning one power's renegade teaches you that power's.
     */
    public static final Map<String, String> FOLLOW = Map.ofEntries(
            Map.entry("tk_pin", "tk_throw"),
            Map.entry("chain_lightning", "thunderstrike"),
            Map.entry("ice_lance", "cold_snap"),
            Map.entry("fire_bolt", "fire_stream"),
            Map.entry("gamma_lance", "radiant_heat"),
            Map.entry("ground_pound", "rock_throw"),
            Map.entry("blitz", "lightning_throw"),
            Map.entry("slow_time", "time_fold"),
            Map.entry("sonic_burst", "scream"),
            Map.entry("gale", "dive"),
            Map.entry("mind_spike", "dominate"),
            Map.entry("force_push", "vanish"),
            Map.entry("embed", "rock_throw"),
            Map.entry("matter_shield", "assembled_crossfire"),
            Map.entry("blood_mend", "reckless_lunge"),
            Map.entry("water_whip", "drench"),
            Map.entry("red_bolt", "supercharge_side"),
            Map.entry("breach_step", "vibe_blast"),
            Map.entry("terrify", "beast_lunge"));

    /** The move that follows {@code move} in its power's pattern, or null. */
    public static String follow(String move) { return FOLLOW.get(move); }

    /** Rest between the two moves of a pattern; less once a renegade is breaking. */
    public static final int FOLLOW_GAP = 10, FOLLOW_GAP_BREAKING = 6;
    /** After a pattern's last move it slumps this long, open like a spent mob. */
    public static final int SLUMP = 24;
}
