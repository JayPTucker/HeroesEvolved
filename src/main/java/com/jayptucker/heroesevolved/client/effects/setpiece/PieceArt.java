package com.jayptucker.heroesevolved.client.effects.setpiece;

import com.jayptucker.heroesevolved.client.effects.setpiece.SetPieceClient.Active;

/** Which drawing each set piece uses. */
final class PieceArt {
    private PieceArt() {}

    static void draw(Canvas c, Active a, float t) {
        switch (a.piece()) {
            case SUN_MUZZLE, SUN_SLUG, SUN_HIT, SUN_RAY, SUN_SWEEP, SUN_FLASH,
                    SUN_BLIND, SUN_FLARE, SUN_SPOT, SUN_SPOT_HELD, SUN_SPOT_AT, SUN_PRISM,
                    SUN_PRISM_FLASH, SUN_CRESCENT, SUN_AFTERIMAGE, SUN_STEP, SUN_HALO, SUN_HALO_BURST,
                    SUN_LAMP, SUN_SEARED, SUN_POOL, SUN_SEAR, SUN_SHARE, SUN_DAWN,
                    SUN_PROMINENCE, SUN_TAKEOFF, SUN_ZENITH, SUN_SPENT, SUN_DRINK, SUN_DAWN_BEAM,
                    SUN_PILLAR, SUN_ARRAY, SUN_ULT_SPEAR, SUN_ULT_AUREOLE, SUN_ULT_DAY, SUN_WAKE -> SunbornArt.draw(c, a, t);
            case WW_STRUCK, WW_BREAK, WW_PASS, WW_CUT, WW_PLAN, WW_THROW, WW_ONE_CUT, WW_SCATTER, WW_LEFT,
                    WW_HOME, WW_RING, WW_HANG, WW_STRIKE, WW_GATHER, WW_AHEAD, WW_STUCK, WW_FORM, WW_BEAT, WW_FROZEN,
                    WW_FALL, WW_FAR_BLAST, WW_RISE, WW_SINK, WW_BOULDER_UP, WW_BOULDER, WW_BOULDER_BURST, WW_SLABS,
                    WW_LANDSLIDE, WW_SPLIT, WW_BURST, WW_WARM, WW_HAND, WW_SWORD_OUT, WW_SWORD_BACK, WW_HEAVY,
                    WW_REND, WW_WORLDCUT, WW_TURN, WW_PLANT, WW_CAGE, WW_SELF, WW_SELF_HIT, WW_ULT_DOORS,
                    WW_ULT_OTHER, WW_ULT_CROSSROADS, WW_WAKE, WW_SHOP_KEY, WW_SHOP_DOOR, WW_SHOP_SHUT -> WorldwalkingArt.draw(c, a, t);
            case RS_STRUCK, RS_TURN, RS_GUST, RS_LINE, RS_ORBIT, RS_SWEEP, RS_FLING, RS_AIM, RS_STOP, RS_MEET, RS_PULL, RS_LATE,
                    RS_CAUGHT, RS_OPEN, RS_GATHER, RS_FRONT, RS_NEEDLE, RS_STANDS, RS_FLAT, RS_BLAST, RS_SLAM_WARN, RS_SLAM,
                    RS_FELLED, RS_BROKEN, RS_TAKE, RS_SKIP, RS_NOTE, RS_SHUTTER, RS_DOPPLER, RS_VANISH, RS_ESCAPE, RS_LOADED,
                    RS_SLOW, RS_PAST_RED, RS_EXPOSURE, RS_PHOTO, RS_AWAY, RS_ROUND, RS_ULT_STAR, RS_ULT_LATE, RS_LATE_FRIEND, RS_ULT_RUN -> RedshiftArt.draw(c, a, t);
            case HEAVY_GRIP, HEAVY_STACK, HEAVY_DENT, HEAVY_SMACK, HEAVY_MARK, HEAVY_PATH, HEAVY_TEAR, HEAVY_LETGO, HEAVY_LIGHT,
                    HEAVY_WHIRL, HEAVY_BREACH, HEAVY_PALMS, HEAVY_CATCH, HEAVY_SLIP, HEAVY_KNOCK, HEAVY_ROAD, HEAVY_CLAP,
                    HEAVY_BELL, HEAVY_FOOTING, HEAVY_CABER, HEAVY_RUG, HEAVY_SAG, HEAVY_HEAP_OUT, HEAVY_ONE_MORE,
                    HEAVY_BUCKLE, HEAVY_SHRUG, HEAVY_ULT_SWING, HEAVY_ULT_SKY, HEAVY_ULT_HANDS -> HeavyweightArt.draw(c, a, t);
            case SHADE_SHORT, SHADE_TOUCH, SHADE_HOLE, SHADE_HOME, SHADE_FALL, SHADE_SLIP, SHADE_ROAD, SHADE_SWING,
                    SHADE_RISE, SHADE_TRIP, SHADE_HAND, SHADE_SHUT, SHADE_WAIT, SHADE_SHOULDER, SHADE_BURST, SHADE_GRIP,
                    SHADE_ARM, SHADE_PULL, SHADE_EYES, SHADE_SPAT, SHADE_SNARE, SHADE_PALM, SHADE_COVER, SHADE_DUSK,
                    SHADE_TAKE, SHADE_SET, SHADE_THROWN, SHADE_FLARE, SHADE_CROC, SHADE_BITE, SHADE_STAG, SHADE_SHELL,
                    SHADE_HERON, SHADE_PUNCH, SHADE_DUCK, SHADE_UPPERCUT, SHADE_KNEES, SHADE_STANDS, SHADE_THROUGH,
                    SHADE_RUNS, SHADE_CAUGHT, SHADE_SHEET, SHADE_MOTHS, SHADE_PUPPETS, SHADE_LOW_SUN, SHADE_DRAGGED,
                    SHADE_CUT, SHADE_LOOSE_HIT, SHADE_ULT_FALLS, SHADE_FALLS_DOWN, SHADE_ULT_HANDS, SHADE_THROWN_BACK,
                    SHADE_ULT_NIGHT -> ShadeArt.draw(c, a, t);
            case OG_CHIPS, OG_PICK, OG_THORN, OG_GREEN, OG_MEND, OG_SPROUT, OG_STRUCK, OG_AWAKEN, OG_SHOOT, OG_THROWN,
                    OG_BURST, OG_FED, OG_LASH, OG_REACH, OG_COIL, OG_CREEP, OG_GRAFT, OG_KNOT, OG_SPRING, OG_LANDED,
                    OG_SNAG, OG_VOLLEY, OG_CROP, OG_TIMBER, OG_WILD, OG_SELF, OG_SPLIT, OG_DANDELION, OG_QUILLS,
                    OG_MAST, OG_SLEEP, OG_TENDED, OG_CANE, OG_HEAVE, OG_UPROOT, OG_BOUGH, OG_YEAR, OG_ULT_TRAP,
                    OG_ULT_OAK, OG_ULT_ORCHARD -> OvergrowthArt.draw(c, a, t);
            case ENT_PRINT, ENT_LEAP, ENT_SLIP, ENT_FALLS, ENT_ASH, ENT_STATUE, ENT_STATUE_FALLS, ENT_HOME, ENT_CATCH, ENT_DUD,
                    ENT_POWDER, ENT_SCRAPE, ENT_THROWN, ENT_SPLASH, ENT_RAIN, ENT_KNOCK, ENT_CAVE, ENT_SCRAP, ENT_SOIL, ENT_ASHFALL,
                    ENT_HANDFUL, ENT_DRAW, ENT_GREY, ENT_GIVEN, ENT_WEATHER, ENT_ULT_EVERYTHING, ENT_ULT_NOTHING,
                    ENT_ULT_GOOD -> EntropyArt.draw(c, a, t);
            case DUP_SPLIT, DUP_HOME, DUP_FALL, DUP_GUEST, DUP_FAN, DUP_FEET, DUP_HEARTS, DUP_SHARE, DUP_SWATH, DUP_CHANGE, DUP_STAIR,
                    DUP_RING, DUP_NET, DUP_ROW, DUP_HOUSE, DUP_SPILL, DUP_WALL, DUP_NOW, DUP_CORD, DUP_CHAIN, DUP_TIDE, DUP_PILE,
                    DUP_ARMS, DUP_PLUS, DUP_WAKE -> DupArt.draw(c, a, t);
            case MIR_STUMBLE, MIR_FLAT, MIR_DOWN, MIR_FALLING, MIR_DOUBTS, MIR_GIVES_UP, MIR_SHAKEN, MIR_LANDS, MIR_CRIT,
                    MIR_BURST, MIR_STAMP, MIR_CLAP, MIR_DARE, MIR_THROUGH, MIR_SHORT, MIR_BETWEEN, MIR_MENDS, MIR_HAY,
                    MIR_HEAT, MIR_BREAKS, MIR_NOSE, MIR_BACK, MIR_THROWN, MIR_SEEN, MIR_ALONG, MIR_PICTURE, MIR_VACANT,
                    MIR_PAINTED, MIR_DAWN, MIR_FEINT, MIR_OPENS, MIR_SHUTS, MIR_HAMMER, MIR_KNOCK, MIR_SLIDES,
                    MIR_ULT_NOTHING, MIR_ULT_FINE, MIR_AWAKEN, MIR_TOUCH -> MirageArt.draw(c, a, t);
            case TG_WEIGHTS, TG_POSE, TG_KNEW, TG_LOOK, TG_ROOTS, TG_PULLED, TG_ROSE, TG_SIFT, TG_TREAD, TG_BURST -> TogetherArt.draw(c, a, t);
            case AURORA_PULL, AURORA_REEL, AURORA_PUSH, AURORA_SCRAP, AURORA_HOME, AURORA_HIT,
                    AURORA_STORM, AURORA_MAGNETIZED, AURORA_FALLEN, AURORA_BOARD, AURORA_DRIVER, AURORA_TRAIL,
                    AURORA_REPULSE, AURORA_RIPPLE, AURORA_SHOVE, AURORA_LEAP, AURORA_ANCHOR, AURORA_DOME,
                    AURORA_GROUND, AURORA_BOUND, AURORA_RIBBON, AURORA_SWING, AURORA_CUT, AURORA_TRIP,
                    AURORA_TIE, AURORA_TRAP, AURORA_LASH, AURORA_WEB, AURORA_NEEDLE, AURORA_LODE,
                    AURORA_LODE_HOME, AURORA_DRIVE, AURORA_MINE, AURORA_MINE_BURST, AURORA_RAIL, AURORA_ANVIL,
                    AURORA_CURTAIN, AURORA_LENS, AURORA_COMPASS, AURORA_FIST, AURORA_KICK, AURORA_SCRAPSTORM,
                    AURORA_SCRAPBURST, AURORA_SHIFT, AURORA_ULT_TIDE, AURORA_ULT_DOME, AURORA_ULT_LIGHTS, AURORA_WAKE -> AuroraArt.draw(c, a, t);
            case END_BATTLE_FIELD, END_BATTLE_CHANNEL, END_BATTLE_CANCEL,
                    END_BATTLE_PHASE,
                    END_BATTLE_REFUGE,
                    END_BATTLE_IMPACT, END_BATTLE_WAVE, END_BATTLE_BOLT, END_BATTLE_POOL -> EndBattleArt.draw(c,a,t);
            case END_CHANGE -> EndChangeArt.draw(c, a, t);
            case SIGNAL_CRACK, SIGNAL_BREAK, SIGNAL_BREACH, SIGNAL_SHUT, SIGNAL_THREAD -> SignalArt.draw(c, a, t);
            case INHERIT_MARK, INHERIT_BLOW, INHERIT_CANCEL, INHERIT_LEAP, INHERIT_CLASH, INHERIT_BROKEN, INHERIT_CHAINS, INHERIT_FURROW, INHERIT_HELD,
                    INHERIT_HAUL, INHERIT_TEAR, INHERIT_UNDO, INHERIT_DIVE, INHERIT_BREATH, INHERIT_BURN, INHERIT_STONE, INHERIT_RETURN, INHERIT_LANDED,
                    INHERIT_CRUMBLE, INHERIT_WINGS, INHERIT_DRAGON, INHERIT_RIBS, INHERIT_GHOST, INHERIT_ENDINGS,
                    INHERIT_CATCH, INHERIT_SEND, INHERIT_ROCK, INHERIT_ROCK_THROWN, INHERIT_SIPHON, INHERIT_CHARGED, INHERIT_COPY, INHERIT_FINGER, INHERIT_HUNGER -> InheritanceArt.draw(c, a, t);
            case INHERIT_FREE, INHERIT_SUPER, INHERIT_GROUNDED -> FreeEnergyArt.draw(c, a, t);
            case END_HOLE, END_HOLE_TAKE, END_DYING_STRIKE, END_SWORD_SHATTER, END_HOLE_BIT, END_HOLE_ITEM -> HoleArt.draw(c, a, t);
            case END_HOLE_POWER -> TornPowerArt.draw(c, a, t);
            case REBORN_STIR -> StirArt.draw(c, a, t);
            case NIGHT_SEAM, FALLEN_LIGHT_TAKEN -> NightArt.draw(c, a, t);
            case POD_FOLDS -> ShipArt.draw(c, a, t);
            case LAMP_BURSTS -> TowerArt.draw(c, a, t);
            case GUARD_UP, GUARD_HIT, GUARD_BROKEN -> GuardArt.draw(c, a, t);
            case END_HALT -> HaltArt.draw(c, a, t);
            case LANDFALL_BURN -> BurnArt.draw(c, a, t);
            case NOON_RING_MARK, NOON_LANE_MARK, NOON_RING, NOON_LANE, NOON_SWEEP, NOON_FLASH_MARK, NOON_FLASH, NOON_BURST_MARK, NOON_BURST,
                    NOON_WICK, NOON_CRACK, NOON_BACKFIRE, NOON_FALL, NOON_FEED, NOON_TURN -> NoonArt.draw(c, a, t);
            case END_SEAL_WARNING, END_SEAL_KEY, END_SEAL_CRACK, END_SEAL_SHATTER, END_SEAL_SPARED, END_SEAL_SWEEP, END_SEAL_UNDER, END_SEAL_CURTAIN, END_SEAL_FISSURE, END_SHACKLE, END_SHACKLE_ENDS -> SealArt.draw(c, a, t);
            case END_BROOD -> RiftwingArt.draw(c, a, t);
            case END_SPIRE -> SpireArt.draw(c, a, t);
            case ENDBORN_SEAM, ENDBORN_GONE, ENDBORN_RING, ENDBORN_CARGO, HOLD_TURN, STEAM_JET, NAV_BEARING, NAV_DEADFALL,
                    NAV_NORTH, NAV_THREAD, NAV_PHASE, NAV_DEATH, COIL_HIT -> FreighterArt.draw(c, a, t);
            case LAMP_SPOT, LAMP_HAND -> LighthouseArt.draw(c, a, t);
            case KEEPER_BURN -> KeeperArt.draw(c, a, t);
            case KINETIC_SEND, KINETIC_SHOVE, KINETIC_THROW, KINETIC_IMPACT, KINETIC_SHOT, KINETIC_RETURN, KINETIC_PIN, KINETIC_ROUND_UP, KINETIC_POP,
                    KINETIC_STEP, KINETIC_LEVITATE, KINETIC_CUSHION, KINETIC_SKYFALL, KINETIC_GATHER, KINETIC_FLICK, KINETIC_HAUL, KINETIC_WRIST,
                    KINETIC_FINGER, KINETIC_SLAP, KINETIC_LEAN, KINETIC_PLOUGH, KINETIC_CLAP, KINETIC_THUNDER, KINETIC_SWEEP, KINETIC_STRIP,
                    KINETIC_JUGGLE, KINETIC_ROW, KINETIC_SEDAN, KINETIC_HANDS_UP, KINETIC_WEIGHTLESS, KINETIC_CATCH_ME, KINETIC_SNOWBALL,
                    KINETIC_BURST, KINETIC_HAMMER, KINETIC_SHADOWS, KINETIC_SLING, KINETIC_NET, KINETIC_HIGH_FIVE, KINETIC_GOOD_DOG, KINETIC_TUG,
                    KINETIC_FOREHEAD, KINETIC_FEET, KINETIC_SCRUFF, KINETIC_ARMS_LENGTH, KINETIC_EIGHT, KINETIC_LIMP, KINETIC_WAKE -> KineticArt.draw(c, a, t);
            case WITHER_FORM, WITHER_BREACH, WITHER_AURA, WITHER_WARNING, WITHER_PULSE, WITHER_IMPACT,
                    WITHER_NOVA, WITHER_BACKFIRE, WITHER_PHASE, WITHER_DEATH, WITHER_CANCEL,
                    WITHER_FIRE, WITHER_WAKE, WITHER_ARC, WITHER_HEAD_WARN, WITHER_MUZZLE,
                    WITHER_CRACK, WITHER_SPIRES, WITHER_DETONATE, WITHER_TEAR, WITHER_OPEN, WITHER_SPEW,
                    WITHER_KEY, WITHER_HEART_BREAK, WITHER_WARD_BREAK, WITHER_WARD_HIT, WITHER_MARK, WITHER_MEND,
                    WITHER_SPARED, WITHER_STEP, WITHER_CAGE, WITHER_WELL, WITHER_HOLD, WITHER_SCATTER, WITHER_UNDERTOW, WITHER_VAULTFALL,
                    WITHER_COLLAPSE, WITHER_RIBFALL, WITHER_SHED -> WitherArt.draw(c,a,t);
            case END_PORTAL_DORMANT, END_PORTAL_CHANNEL, END_PORTAL_IMPRINT, END_PORTAL_OPEN, END_PORTAL_CANCEL -> PortalArt.draw(c, a, t);
            case OVEREXERTION -> OverexertionArt.draw(c, a, t);
            case CONJURE_COAT, CONJURE_STRIKE, CONJURE_FORM, CONJURE_BREAK -> ConjureArt.draw(c, a, t);
            case FLIGHT_BLOW, FLIGHT_GUST, FLIGHT_SHOVE, FLIGHT_BOOM, FLIGHT_MARK, FLIGHT_LANDING, FLIGHT_SNATCH, FLIGHT_STILL, FLIGHT_WARM, FLIGHT_LINE,
                    FLIGHT_FIRE -> WindArt.draw(c, a, t);
            case RAD_CONE, RAD_FRONT, RAD_RAY, RAD_JET, RAD_RING, RAD_BURST, RAD_HOT, RAD_DOME, RAD_BELL, RAD_GATHER, RAD_DRAW, RAD_PRINT, RAD_EARTHED,
                    RAD_PIECE, RAD_MARK, RAD_SICK, RAD_PASS, RAD_SKIN, RAD_CARRIER -> CoreArt.draw(c, a, t);
            case FLIGHT_RELEASE, FLIGHT_SKYBURST, FLIGHT_IMPACT, FLIGHT_RESCUE, FLIGHT_SHELTER,
                    FLIGHT_CURRENT, FLIGHT_THERMAL_MARK, FLIGHT_THERMAL_RISE, FLIGHT_INTERCEPT, FLIGHT_BARRIER -> FlightArt.draw(c, a, t);
            case PYRO_FORGE, PYRO_SPEAR, PYRO_BREATH, PYRO_FIRESTORM_PRIME, PYRO_FIRESTORM,
                    PYRO_BURST, PYRO_SUN_CHARGE, PYRO_SUN_DROP, PYRO_LASH, PYRO_MANTLE,
                    PYRO_CAUTERIZE, PYRO_MINE_ARM, PYRO_MINE_WARN, PYRO_SHEPHERD, PYRO_TAKEOFF, PYRO_PHOENIX, PYRO_WAKE,
                    PYRO_JAB, PYRO_KICK, PYRO_SWEEP_KICK, PYRO_JET_STEP, PYRO_FLIP,
                    PYRO_COUNTER, PYRO_FLASHOVER, PYRO_WINGBEAT,
                    PYRO_DARK, PYRO_STARVE, PYRO_OUT, PYRO_DRAG, PYRO_BACKDRAFT, PYRO_INHALE, PYRO_PUFF, PYRO_PIN, PYRO_SPARK, PYRO_HOOP, PYRO_ROLL,
                    PYRO_LID, PYRO_WALL, PYRO_BLACK_SUN, PYRO_TRAIL, PYRO_SMOULDER, PYRO_SMOKE, PYRO_RUNAWAY, PYRO_PUFFED, PYRO_FLUE, PYRO_SEEN, PYRO_PILLAR -> PyroArt.draw(c, a, t);
            case ELECTRO_DRAW, ELECTRO_ARC, ELECTRO_CURRENT, ELECTRO_ORB, ELECTRO_PRIME, ELECTRO_WARN,
                    ELECTRO_DEVICE, ELECTRO_JAM,
                    ELECTRO_STRIKE, ELECTRO_PULSE, ELECTRO_RIDE, ELECTRO_SCAR, ELECTRO_COIL, ELECTRO_SIPHON,
                    ELECTRO_BLACKOUT, ELECTRO_FIELD,
                    ELECTRO_THREAD, ELECTRO_WATER,
                    ELECTRO_POLE, ELECTRO_ATTRACT, ELECTRO_BREAKER, ELECTRO_TRIP, ELECTRO_JET, ELECTRO_DIVE,
                    ELECTRO_SPARK, ELECTRO_CLAP, ELECTRO_GROUND_ARC, ELECTRO_ARC_STEP, ELECTRO_DECOY, ELECTRO_GROUND_OUT,
                    ELECTRO_LOADED, ELECTRO_BOLT, ELECTRO_CONTACT, ELECTRO_RETURN, ELECTRO_HOP, GIFT_STRIKE_WARN -> ElectroArt.draw(c, a, t);
            case ELECTRO_ARC_FLASH, ELECTRO_FUSE, ELECTRO_JUMP, ELECTRO_ROD, ELECTRO_SPEAR, ELECTRO_TRIP_LINE, ELECTRO_WIRE,
                    ELECTRO_BECOME, ELECTRO_REFORM -> CircuitArt.draw(c, a, t);
            case MIMIC_ATTUNE, MIMIC_IMPRINT, MIMIC_SHIFT -> MimicArt.draw(c, a, t);
            case SONIC_CRY, SONIC_SCREAM, SONIC_VAULT, SONIC_DIVE, SONIC_LANDING, SONIC_GATHER, SONIC_SHRIEK, SONIC_DISSONANCE, SONIC_GUARD,
                    SONIC_QUIET, SONIC_SLAPBACK, SONIC_COUNTERPOINT, SONIC_COUNTER_ANSWER -> SonicArt.draw(c, a, t);
            case REGEN_STREAM, REGEN_FAN, REGEN_CPR, REGEN_BLOW, REGEN_STUCK, REGEN_THUMP, REGEN_KNIT, REGEN_THROWN, REGEN_SLAM, REGEN_TORN, REGEN_OUT,
                    REGEN_LENT, REGEN_RAIN, REGEN_LIMB, REGEN_ARM, REGEN_PLANT, REGEN_BOND, REGEN_HUSK, REGEN_BURST -> RegenArt.draw(c, a, t);
            case TELE_COMMAND, TELE_LISTEN, TELE_VOICE, TELE_WEAVE, TELE_PERSUADE, TELE_WON, TELE_RECALL, TELE_MEMORY,
                    TELE_ECHO, TELE_LOST, TELE_FRIGHT, TELE_HIVE_LINK, TELE_HALO, TELE_PROJECT, TELE_SEIZE, TELE_FORESIGHT,
                    TELE_FORESEEN, TELE_DREAM, TELE_DREAMING, TELE_WAKE -> TelepathyArt.draw(c, a, t);
            case VIBE_GATHER, VIBE_WAVE, VIBE_CROSSWAVE, VIBE_HIT, VIBE_BREACH_SEED, VIBE_BREACH_OPEN,
                    VIBE_BREACH_ARRIVE, VIBE_BREACH_CLOSE, VIBE_TRANSIT, VIBE_TOUCH, VIBE_ECHO, VIBE_GUARD,
                    VIBE_GUARD_CLOSE, VIBE_LOCK_WARN, VIBE_LOCK, VIBE_AWAKEN, VIBE_BEAST, VIBE_KICK, VIBE_SEAM,
                    VIBE_BREACH_CHANNEL, VIBE_PROJECT, VIBE_HOP, VIBE_STREAM,
                    VIBE_RIFT_ZONE, VIBE_RIFT_SKY, VIBE_RIFT_FALL, VIBE_MARKER, VIBE_MARKER_END, VIBE_FLARE,
                    VIBE_RETURN, VIBE_KICKBACK, VIBE_DOOR, VIBE_DOOR_OUT, VIBE_TUNED, VIBE_TUNED_PULSE,
                    VIBE_TUNED_PLUCK, GIFT_RIFT_ZONE -> VibeArt.draw(c, a, t);
            case VIBE_FOUND, VIBE_SHAKE, VIBE_OPENED, VIBE_FEEDBACK, VIBE_FEEDBACK_BEAT, VIBE_SILENCE, VIBE_SLAM, VIBE_BURST, VIBE_WIDE,
                    VIBE_POINT, VIBE_QUICK, VIBE_FIST, VIBE_STUCK, VIBE_LATE, VIBE_HEARD, VIBE_WIND, VIBE_BRUSH, VIBE_PLATE, VIBE_HUMMING,
                    VIBE_RIFT_FLOOR, VIBE_RIFT_UP -> BeatArt.draw(c, a, t);
            case TIME_STASIS, TIME_RELEASE, TIME_ANCHOR, TIME_SECOND, TIME_SEAL, TIME_SEAL_BREAK, TIME_CUT, TIME_SNAP,
                    TIME_MARK, TIME_FORWARD, TIME_SPLIT, TIME_OTHER, TIME_CLOCK, TIME_CLOCK_BREAK, TIME_FOLD,
                    TIME_BACK, TIME_HOLE, TIME_TAKES, TIME_BURST, TIME_ROAD, TIME_ARRIVE, TIME_PULSE -> TimeArt.draw(c, a, t);
            case TIME_WELL, TIME_WELL_SHUT -> TimeWellArt.draw(c, a, t);
            case SECOND_TAKEN, SECOND_GIVEN, SECOND_SPENT, TIME_TOUCH, TIME_SLIP, TIME_THIRTEENTH, TIME_OWED, TIME_CUTS_LAND, TIME_THOUGHT, TIME_DIAL -> SecondArt.draw(c, a, t);
            case DENSITY_HARDEN, DENSITY_REBOUND, DENSITY_PILE, DENSITY_SINK_MARK, DENSITY_SINKHOLE, DENSITY_ENTOMB, DENSITY_UPROOT,
                    DENSITY_GRASP -> DensityArt.draw(c, a, t);
            case EARTH_STAMP, EARTH_LIFT, EARTH_THROW, EARTH_SHATTER, EARTH_SHACKLE, EARTH_CRUSH, EARTH_TUNNEL, EARTH_PILLAR,
                    EARTH_WALL, EARTH_SHOVE, EARTH_MOUNTAIN_MARK, EARTH_MOUNTAIN, EARTH_MOUNTAIN_SLAM, EARTH_GAUNTLET, EARTH_AVALANCHE,
                    EARTH_TENT, EARTH_SURF, EARTH_STOMP, EARTH_LISTEN, EARTH_CLAW, EARTH_SLAB, EARTH_SPIKES,
                    EARTH_SLIDE, EARTH_AWAKEN, EARTH_AWAKEN_SHELL, EARTH_ROCKFALL_MARK, EARTH_ROCKFALL, EARTH_SLIP_MARK, EARTH_SLIP,
                    EARTH_SLIP_HEAVE, EARTH_FANG_RUN, EARTH_FANG -> EarthArt.draw(c, a, t);
            case AMP_ZAP, AMP_SURGE, AMP_OVERCHARGE, AMP_BOLT, AMP_BEAM, AMP_BURST, AMP_SHOCK, AMP_JUMP, AMP_GATHER, AMP_WAVE,
                    AMP_THREAD, AMP_BURNOUT, AMP_WILD, AMP_DOOR, AMP_DOME, AMP_STORM, AMP_AWAKEN, AMP_BACKLASH -> AmpArt.draw(c, a, t);
            case EXPLODING_MAN -> MiniBlast.draw(c, a.origin(), a.scale() / 80F, a.scale() * 1.15F, t, a.piece().ticks);
            case SPEED_GUST -> SpeedArt.gust(c, a, t);
            case SPEED_SHARED_TIME -> SpeedArt.sharedTime(c, a, t);
            case SPEED_ARMS -> SpeedArt.arms(c, a, t);
            case SPEED_DEFLECT -> SpeedArt.deflect(c, a, t);
            case SPEED_DISINTEGRATE -> SpeedArt.disintegrate(c, a, t);
            case SHIELD_BRACE -> ShieldArt.draw(c, a, t);
            case VILLAGE_MELTDOWN, VILLAGE_SAFE -> VillageArt.draw(c, a, t);
            case GIFT_AWAKEN, GIFT_TURN, GIFT_UNBOUND, GIFT_MARK, GIFT_MARK_BROKEN, GIFT_RETURN, GIFT_BEHEAD -> GiftArt.draw(c, a, t);
            case BLACKOUT_RISE, BLACKOUT_SINK, BLACKOUT_SURGE -> BlackoutArt.draw(c, a, t);
            case OVERLOAD_EMBER, OVERLOAD_FIRESTORM, OVERLOAD_DEEP_FREEZE -> OverloadArt.draw(c, a, t);
            case METEOR_IMPACT, METEOR_SHATTER, METEOR_HIT, LANDFALL_IMPACT, END_CHUNK_IMPACT -> MeteorArt.draw(c, a, t);
            case COMPANY_CAMP_LIGHTS -> CompanyArt.campLights(c, a, t);
            case METEOR_QUENCH, METEOR_BRACE -> MeteorAnswerArt.draw(c, a, t);
            case METEOR_STRIKE -> MeteorStrikeArt.draw(c, a, t);
            case CRYO_BLAST, CRYO_QUENCH, CRYO_CAST, CRYO_TERRAIN_FROST -> CryoArt.draw(c, a, t);
            case STYLE_ICE_STRIP -> CryoArt.strip(c, a.origin(), a.target(), t, a.piece().ticks, a.seed());
            case CRYO_FX -> CryoArt.fx(c, a, t);
            case REGEN_FX -> RegenArt.fx(c, a, t);
            case REGEN_STAND -> RegenArt.stand(c, a, t);
            case REGEN_TAUNT -> RegenArt.taunt(c, a, t);
            case REGEN_COVER -> RegenArt.cover(c, a, t);
            case REGEN_TAKEN -> RegenArt.taken(c, a, t);
            case EARTH_EPICENTER -> PitArt.epicenter(c, a, t);
            case FLIGHT_MICROBURST -> FlightArt.microburst(c, a, t);
            case FLIGHT_WINDBREAK -> FlightArt.windbreak(c, a, t);
            case FLIGHT_CUTBACK -> FlightArt.cutback(c, a, t);
            case FLIGHT_SHEAR -> FlightArt.shear(c, a, t);
            case FLIGHT_STRUCK -> FlightArt.struck(c, a, t);
            case TELEPATHY_STRINGS -> TelepathyArt.strings(c, a, t);
            case TELEPATHY_SNIP -> TelepathyArt.snip(c, a, t);
            case RAD_STAR_CHARGE, RAD_STAR, RAD_STAR_BLAST -> RadiationArt.draw(c, a, t);
            case NOTE_MEND, NOTE_CRACK, NOTE_STOPS, NOTE_RIDE, NOTE_ENCORE, NOTE_SENT, NOTE_LISTEN, NOTE_FAR, NOTE_MISSED, NOTE_TURNS, NOTE_HOLDS,
                    NOTE_MEETS, NOTE_BAR, NOTE_CLAP -> NoteArt.draw(c, a, t);
            case WAKE_TAKES, WAKE_HITS, WAKE_SKID, WAKE_CANT_STOP, WAKE_THROWN, WAKE_HANGS, WAKE_STOP, WAKE_DOWN, WAKE_WHIP, WAKE_DASH, WAKE_WINDS, WAKE_OFF,
                    WAKE_ROUND, WAKE_CLAP, WAKE_WEDGE, WAKE_TIDY, WAKE_LAP, WAKE_TOP, WAKE_RING, WAKE_TIGHT, WAKE_SECOND, WAKE_STEP, WAKE_LOOK, WAKE_BOW,
                    WAKE_WORLD -> TowArt.draw(c, a, t);
            case MIND_LOOK, MIND_DEEP, MIND_PLUCK, MIND_GIVE, MIND_RING, MIND_WAKE, MIND_NOISE, MIND_DROPS, MIND_LYING, MIND_STEPPED, MIND_PASSES, MIND_WATCH,
                    MIND_WAY, MIND_TIP, MIND_TAP, MIND_PALM, MIND_WRIST, MIND_WORD, MIND_LEAN, MIND_COUNTER, MIND_STRING, MIND_LOST_YOU, MIND_INTO, MIND_JOINED,
                    TELE_ULT_FEARS -> ThoughtArt.draw(c, a, t);
            case SONIC_STANDING -> SonicArt.standing(c, a, t);
            case SONIC_STANDING_BREAK -> SonicArt.breakWave(c, a, t);
            case SPEED_ROUND -> SpeedArt.round(c, a, t);
            case SPEED_ROUND_HIT -> SpeedArt.roundHit(c, a, t);
            case FORCE_BASTION -> PaneArt.bastion(c, a, t);
            case FORCE_BASTION_BURST -> PaneArt.bastionBurst(c, a, t);
            case DENSITY_ARMOR -> DensityArt.mountain(c, a, t);
            case DENSITY_ARMOR_BURST -> DensityArt.mountainBurst(c, a, t);
            case MIMIC_CHORUS -> MimicArt.chorus(c, a, t);
            case MIMIC_VOICE -> MimicArt.voice(c, a, t);
            case MATTER_BALLISTA -> AssemblyBuilds.ballista(c, a, t);
            case MATTER_TURRET -> AssemblyBuilds.turret(c, a, t);
            case HYDRO_LEVIATHAN_RISE, HYDRO_LEVIATHAN_STRIKE, HYDRO_LEVIATHAN_DIVE -> HydroArt.leviathan(c, a, t);
            case AMP_OVERDRIVE -> AmpArt.overdrive(c, a, t);
            case AMP_DISCHARGE -> AmpArt.discharge(c, a, t);
            case CRYO_CALM -> StillArt.calm(c, a, t);
            case CRYO_BREATH -> StillArt.breath(c, a, t);
            case CRYO_KNOCK -> StillArt.knock(c, a, t);
            case CRYO_GROW -> StillArt.grow(c, a, t);
            case CRYO_SNOW -> StillArt.snow(c, a, t);
            case CRYO_FRONT -> StillArt.front(c, a, t);
            case CRYO_ZERO -> CryoArt.zero(c, a, t);
            case CRYO_EMBER -> CryoArt.ember(c, a, t);
            case CRYO_WHEEL_FORGE -> CryoArt.wheelForge(c, a, t);
            case CRYO_WHEEL -> CryoArt.wheel(c, a, t);
            case CRYO_FLOE -> CryoArt.floe(c, a, t);
            case RAD_HEAT, RAD_LEAP, RAD_SLAM, RAD_ZONE, RAD_EMP, RAD_BEAM, RAD_CHARGE, RAD_LANCE -> RadiationArt.draw(c, a, t);
            case RAD_SHOCK, RAD_FIELD, RAD_FLAKE, RAD_DISINTEGRATE -> HazardArt.draw(c, a, t);
            case SPEED_VACUUM -> CycloneArt.vacuum(c, a, t);
            case SPEED_GASP -> CycloneArt.gasp(c, a, t);
            case FORCE_BUBBLE, FORCE_SHATTER, FORCE_RIPPLE, FORCE_NOBODY, FORCE_DOWN, FORCE_PLATE, FORCE_SMACK, FORCE_WAVE, FORCE_GOES, FORCE_PULL, FORCE_SPLINTER, FORCE_CHUTE,
                    FORCE_ORBIT, FORCE_MITT, FORCE_FOUND, FORCE_KEPT, FORCE_HIDDEN, FORCE_SUNBEAM, FORCE_SQUEEZE, FORCE_EDGE -> PaneArt.draw(c, a, t);
            case FORCE_SHIELD, FORCE_PUSH, FORCE_FORM, FORCE_BRIDGE, FORCE_WALL, FORCE_CRUSH, FORCE_BEAD,
                    FORCE_NOVA_CHARGE, FORCE_NOVA, FORCE_DISC, FORCE_VANISH, FORCE_NET,
                    FORCE_BLINDFOLD, FORCE_BLIND_STEP, FORCE_SKIP, FORCE_SKIP_HOME, FORCE_MINE, FORCE_MINE_FUSE -> ForceArt.draw(c, a, t);
            case OVERRUN_DEPART -> SpeedArt.depart(c, a, t);
            case OVERRUN_ARRIVE -> SpeedArt.arrive(c, a, t);
            case MATTER_RISE -> AssemblyBuilds.rise(c, a, t);
            case MATTER_PLATE -> AssemblyArt.plate(c, a, t);
            case MATTER_LAUNCH -> AssemblyArt.launch(c, a, t);
            case MATTER_KALEIDO -> AssemblyArt.kaleido(c, a, t);
            case MATTER_SHARD -> AssemblyActs.blade(c, a, t);
            case MATTER_BOUNCE -> AssemblyArt.bounce(c, a, t);
            case MATTER_FLIES, MATTER_GATHERS, MATTER_LEADS, MATTER_CONE, MATTER_KNOWS, MATTER_LINE, MATTER_WOUND, MATTER_PARRY, MATTER_BOUNCED, MATTER_SWING, MATTER_TOPPLE, MATTER_WHEELS,
                    MATTER_RUNS_ON, MATTER_LOADED, MATTER_SUIT_UP, MATTER_SUIT_DOWN, MATTER_FIST, MATTER_STAMP, MATTER_HAMMER, MATTER_SAW, MATTER_SPANNER, MATTER_CREEPER, MATTER_SLIDING_DOOR,
                    MATTER_JACK, MATTER_STUCK, MATTER_WAKE -> AssemblyActs.draw(c, a, t);
            case MATTER_RETURN -> AssemblyArt.returning(c, a, t);
            case MATTER_SPAN -> AssemblyBuilds.span(c, a, t);
            case MATTER_DISC -> AssemblyActs.disc(c, a, t);
            case MATTER_BRACE -> AssemblyBuilds.brace(c, a, t);
            case STORY_BOLT, STORY_GRIP -> StoryArt.draw(c, a, t);
            case SYLAR_ROOM, SYLAR_LOCK, SYLAR_HURL_MARK, SYLAR_IMPACT, SYLAR_REEL_MARK, SYLAR_REEL, SYLAR_LATTICE_MARK,
                    SYLAR_LATTICE, SYLAR_ICE_MARK, SYLAR_ICE, SYLAR_FAULT_MARK, SYLAR_FAULT, SYLAR_RING_MARK, SYLAR_RING,
                    SYLAR_HAND_MARK, SYLAR_HAND, SYLAR_BLUR_MARK, SYLAR_BLUR, SYLAR_HOURS_MARK, SYLAR_HOURS, SYLAR_LIGHT_MARK,
                    SYLAR_LIGHT, SYLAR_FIZZLE, SYLAR_APPRAISE_MARK, SYLAR_HOLD, SYLAR_TAKE, SYLAR_RELEASE, SYLAR_YOURS_MARK,
                    SYLAR_YOURS, SYLAR_BACKFIRE, SYLAR_STAGGER, SYLAR_PHASE, SYLAR_COVER, SYLAR_SHOVE, SYLAR_ARRIVE,
                    SYLAR_DEATH, SYLAR_DUEL_RING, SYLAR_STUDY, GIFT_LANDING_MARK, GIFT_LANE_MARK, SYLAR_DRAIN, SYLAR_BLADE_MARK, SYLAR_BLADE,
                    SYLAR_SMOKE, SYLAR_SHELL, SYLAR_REACH_MARK, SYLAR_THROW_MARK, SYLAR_WRECK, SYLAR_LIFT,
                    SYLAR_INSIGHT, SYLAR_THRUST_MARK, SYLAR_THRUST, SYLAR_SLAM_MARK, SYLAR_CLASH, SYLAR_UNBOUND, SYLAR_FLING_MARK -> SylarArt.draw(c, a, t);
            case GUN_HEAT, GUN_FROST, GUN_TASER -> WeaponArt.draw(c, a, t);
            case SHIFT_STUDY, SHIFT_TOUCH, SHIFT_LUNGE, SHIFT_INSTINCT, SHIFT_HOLD, SHIFT_SONIC, SHIFT_GAZE,
                 SHIFT_DECOY, SHIFT_DECOY_BURST, SHIFT_REFLECT, SHIFT_NIGHTMARE, SHIFT_EXPOSED, SHIFT_DAZE, SHIFT_PLATES,
                 SHIFT_SKIN_SLIP, SHIFT_PECK -> ShapeArt.draw(c, a, t);
            case SHIFT_BLOW, SHIFT_REACH, SHIFT_THUD, SHIFT_KICKOFF, SHIFT_PIN, SHIFT_SHELL, SHIFT_CLANG, SHIFT_SPLAT, SHIFT_SHRIEK, SHIFT_SWISH, SHIFT_HERD, SHIFT_LEND, SHIFT_BLANK -> PartArt.draw(c, a, t);
            case DAMPENER_FIELD, DAMPENER_SHOT, DAMPENER_HIT, DAMPENER_MARK, DAMPENER_CHARGE -> DampenerArt.draw(c, a, t);
            case HELIX_CORONA, HELIX_ECLIPSED, HELIX_BEAM, ECLIPSE_THREAD, ECLIPSE_LIT, ECLIPSE_SOAK -> HelixArt.draw(c, a, t);
            case TOTALITY, TOTALITY_ENDS -> TotalityArt.draw(c, a, t);
            case RINGFIRE, RINGFIRE_ENDS -> TotalityArt.ringOfFire(c, a, t);
            case RINGLIT -> RinglightArt.draw(c, a, t);
            case RELIC_APART, RELIC_THROUGH, RELIC_NEEDLE, RELIC_LENS, RELIC_LAMP -> RelicArt.draw(c, a, t);
            case FLASK -> FlaskArt.draw(c, a, t);
            case SKY_BUBBLE, SKY_HOLDS, PAD_THROW -> SkyArt.draw(c, a, t);
            case LAST_LIGHT -> LastLightArt.draw(c, a, t);
            case HYDRO_WHIP, HYDRO_SNARE, HYDRO_WAVE, HYDRO_TENDRIL, HYDRO_BURST, HYDRO_SPLASH, HYDRO_WHIRLPOOL,
                    HYDRO_DELUGE, HYDRO_LASH, HYDRO_DAGGER, HYDRO_WHEEL, HYDRO_FLOW, HYDRO_VAULT, HYDRO_UNDERTOW, HYDRO_LOADED,
                    HYDRO_GEYSER_MARK, HYDRO_GEYSER, HYDRO_JET, HYDRO_WALL, HYDRO_HEAL, HYDRO_RAIN,
                    HYDRO_AWAKEN, HYDRO_POUR, HYDRO_CRACK, HYDRO_PAST, HYDRO_HAUL, HYDRO_ROUND, HYDRO_RING_MARK, HYDRO_RING, HYDRO_BREAK, HYDRO_SLICK,
                    HYDRO_DASHED, HYDRO_CAUGHT, HYDRO_SHATTER, HYDRO_ICED, HYDRO_TIDE, HYDRO_EBB, HYDRO_STEAM, HYDRO_ARM, HYDRO_ALL_ARMS, HYDRO_INK,
                    HYDRO_FETCH, HYDRO_DROWN, HYDRO_PLUG, HYDRO_MEND, HYDRO_KNOT, HYDRO_ROPE, HYDRO_LIVE, HYDRO_SELF, HYDRO_SPIRIT, HYDRO_TOWED, HYDRO_TINT,
                    HYDRO_SKIP -> HydroArt.draw(c, a, t);
            case STYLE_LENS_JAB, STYLE_SHARDS, STYLE_FORCE_BURST, STYLE_FIELD_SLAM, STYLE_LENS_SLIDE,
                    STYLE_BOUNCE -> StyleArt.draw(c, a, t);
            // The class Ultimates, each in its power's own art class. The engine's own pieces draw nothing.
            case ULT_HIDE, ULT_SHOW, ULT_CUT, CAST_OVER -> { }
            case RAD_PULSE -> RadiationArt.pulse(c, a, t);
            case RAD_DOSE -> RadiationArt.dose(c, a, t);
            case RAD_CHAIN -> RadiationArt.chain(c, a, t);
            case RAD_FALLOUT -> RadiationArt.fallout(c, a, t);
            case RAD_ULT_POINT -> RadiationArt.point(c, a, t);
            case RAD_ULT_LEAD -> RadiationArt.lead(c, a, t);
            case RAD_ULT_HEARTH -> RadiationArt.hearth(c, a, t);
            case RAD_BLOWBACK, RAD_ROD, RAD_ROD_HELD, RAD_ROD_HOME, RAD_QUARANTINE_MARK, RAD_QUARANTINE,
                    RAD_QUARANTINE_HIT -> RadiationArt.actives(c, a, t);
            case EARTH_BROKEN -> PitArt.broken(c, a, t);
            case EARTH_QUAKE -> PitArt.quake(c, a, t);
            case EARTH_ULT_EMBRACE -> EarthArt.embrace(c, a, t);
            case EARTH_ULT_ROCK -> { }
            case EARTH_ULT_FORTRESS -> EarthArt.fortress(c, a, t);
            case EARTH_ULT_HALL -> EarthArt.hall(c, a, t);
            case EARTH_ULT_CHIP -> EarthArt.chip(c, a, t);
            case SHIFT_ULT_APEX -> ShapeArt.apex(c, a, t);
            case SHIFT_ULT_FORTRESS -> ShapeArt.fortress(c, a, t);
            case MATTER_ULT_DESIGN -> AssemblyBuilds.design(c, a, t);
            case MATTER_ULT_CITADEL -> AssemblyBuilds.citadel(c, a, t);
            case MATTER_ULT_HOSPITAL -> AssemblyBuilds.hospital(c, a, t);
            case VIBE_ULT_DROP -> VibeArt.drop(c, a, t);
            case VIBE_ULT_GHOST -> VibeArt.between(c, a, t);
            case VIBE_ULT_PASS -> VibeArt.pass(c, a, t);
            case VIBE_ULT_HARBOR -> VibeArt.harbor(c, a, t);
            case AMP_ULT_FEEDBACK -> AmpArt.feedback(c, a, t);
            case AMP_ULT_ARMOR -> AmpArt.redArmor(c, a, t);
            case AMP_ULT_LINK -> AmpArt.ampLink(c, a, t);
            case REGEN_ULT_BRAWL -> RegenArt.brawl(c, a, t);
            case REGEN_ULT_UNDYING -> RegenArt.undying(c, a, t);
            case REGEN_ULT_BLOOD -> RegenArt.lifeblood(c, a, t);
            case REGEN_ULT_SAVED -> RegenArt.saved(c, a, t);
            case FORCE_ULT_BOX -> ForceArt.crushBox(c, a, t);
            case FORCE_ULT_AEGIS -> ForceArt.aegis(c, a, t);
            case FORCE_ULT_BUBBLE -> ForceArt.vanishBubble(c, a, t);
            case MIMIC_ULT_ALL -> MimicArt.everything(c, a, t);
            case MIMIC_ULT_VOICES -> { }
            case MIMIC_ULT_GIFT -> MimicArt.gift(c, a, t);
            case MIMIC_LASH, MIMIC_SURGE, MIMIC_CALM, MIMIC_ABSORB, MIMIC_SENSE, MIMIC_OVERCHARGE -> MimicArt.skill(c, a, t);
            case ABSORB_THREAD, ABSORB_TAKEN, ABSORB_RETURN, ABSORB_SENSE, ABSORB_GRIP, ABSORB_SIPHON, ABSORB_HURL,
                    ABSORB_SHED, ABSORB_BREATH, ABSORB_WISP, ABSORB_PRESS, ABSORB_AWAKEN, ABSORB_STRINGS, ABSORB_TEAR, ABSORB_ULT_HOLLOW,
                    ABSORB_ULT_DRINK, ABSORB_ULT_BURST, ABSORB_ULT_TRANSFUSION -> AbsorbArt.draw(c, a, t);
            case TELE_ULT_MIND -> TelepathyArt.mind(c, a, t);
            case TELE_ULT_DOUBLES, TIME_ULT_COPIES -> { }
            case TELE_ULT_POP -> TelepathyArt.pop(c, a, t);
            case TELE_ULT_LINK -> TelepathyArt.link(c, a, t);
            case KINETIC_ULT_WRECK -> KineticUltArt.wreck(c, a, t);
            case KINETIC_ULT_STOP -> KineticUltArt.stop(c, a, t);
            case KINETIC_ULT_HELD -> KineticUltArt.held(c, a, t);
            case KINETIC_ULT_CRADLE -> KineticUltArt.cradle(c, a, t);
            case KINETIC_SWAT_ULT -> KineticUltArt.cradleSwat(c, a, t);
            case TIME_ULT_STOPPED -> TimeArt.tenPastTen(c, a, t);
            case TIME_ULT_MARK -> TimeArt.markUlt(c, a, t);
            case TIME_ULT_REWIND -> TimeArt.rewindUlt(c, a, t);
            case TIME_ULT_HOURS -> TimeArt.hours(c, a, t);
            case FLIGHT_ULT_SKY -> FlightArt.sky(c, a, t);
            case FLIGHT_ULT_EYE -> FlightArt.eye(c, a, t);
            case FLIGHT_ULT_WINGS -> FlightArt.wings(c, a, t);
            case SONIC_ULT_FINAL -> SonicArt.finalMovement(c, a, t);
            case SONIC_ULT_DEAD -> SonicArt.deadAir(c, a, t);
            case SONIC_ULT_HUSHED -> SonicArt.hushed(c, a, t);
            case SONIC_ULT_ANTHEM -> SonicArt.anthem(c, a, t);
            case SPEED_ULT_WORLD -> SpeedArt.world(c, a, t);
            case SPEED_ULT_HEART -> SpeedArt.heart(c, a, t);
            case SPEED_ULT_DODGE -> SpeedArt.dodge(c, a, t);
            case SPEED_ULT_RESCUE -> SpeedArt.rescue(c, a, t);
            case SPEED_DELIVERY -> SpeedArt.delivery(c, a, t);
            case SPEED_TAG -> SpeedArt.tag(c, a, t);
            case SPEED_TAG_LAND -> SpeedArt.tagLand(c, a, t);
            case SPEED_WATCH -> SpeedArt.watch(c, a, t);
            case SPEED_CLOSE_CALL -> SpeedArt.closeCall(c, a, t);
            case PYRO_ULT_SUN -> PyroArt.sun(c, a, t);
            case PYRO_ULT_FLAME -> PyroArt.livingFlame(c, a, t);
            case PYRO_ULT_FLARE -> PyroArt.flare(c, a, t);
            case PYRO_ULT_NOVA -> PyroArt.nova(c, a, t);
            case PYRO_ULT_BONFIRE -> PyroArt.bonfire(c, a, t);
            case PYRO_ULT_COCOON -> PyroArt.cocoon(c, a, t);
            case ELECTRO_ULT_STORM -> ElectroArt.storm(c, a, t);
            case ELECTRO_ULT_ARC -> ElectroArt.arc(c, a, t);
            case ELECTRO_ULT_SHELL -> ElectroArt.shell(c, a, t);
            case ELECTRO_ULT_PULSE -> ElectroArt.restart(c, a, t);
            case HYDRO_ULT_BARREL -> HydroArt.barrel(c, a, t);
            case HYDRO_ULT_CITADEL -> HydroArt.citadel(c, a, t);
            case HYDRO_ULT_SPLASH -> HydroArt.swallow(c, a, t);
            case HYDRO_ULT_MONSOON -> HydroArt.monsoon(c, a, t);
            case HYDRO_ULT_SPRING -> HydroArt.ultSpring(c, a, t);
            case CRYO_ULT_GLACIER -> CryoArt.glacier(c, a, t);
            case CRYO_ULT_CITADEL -> CryoArt.citadel(c, a, t);
            case CRYO_ULT_SHARD -> CryoArt.wallShard(c, a, t);
            case CRYO_ULT_SNOW -> CryoArt.hibernation(c, a, t);
            case CRYO_ULT_ARMOUR -> CryoArt.frostArmour(c, a, t);
            case CRYO_ULT_COCOON -> CryoArt.cocoon(c, a, t);
            // Power combos, each half in its power's own art class; the bodies (copies, the carried foe) in BodyCopies.
            case COMBO_THUNDER_FOLD -> TimeArt.thunderFold(c, a, t);
            case COMBO_THUNDER_BOLTS -> ElectroArt.thunderBolts(c, a, t);
            case COMBO_WATER_SPHERE -> HydroArt.waterSphere(c, a, t);
            case COMBO_WATER_BOLT -> ElectroArt.waterBolt(c, a, t);
            case COMBO_WATER_CHAIN -> ElectroArt.waterChain(c, a, t);
            case COMBO_THERMAL_FROST -> CryoArt.thermalFrost(c, a, t);
            case COMBO_THERMAL_FIRE -> PyroArt.thermalFire(c, a, t);
            case COMBO_COMET_LIFT -> KineticUltArt.comet(c, a, t);
            case COMBO_COMET_FIRE -> PyroArt.cometFire(c, a, t);
            case COMBO_COMET_BODY, COMBO_ELSEWHEN_SELVES, COMBO_FALL_BODY, COMBO_DOORS_SELVES, COMBO_WHIRL_BODY, COMBO_EARTHFALL_BODY -> { }
            case COMBO_ICEAGE_CLOCK -> TimeArt.iceAgeClock(c, a, t);
            case COMBO_ICEAGE_GLACIER -> CryoArt.iceAgeGlacier(c, a, t);
            case COMBO_STORM_HAIL -> CryoArt.stormHail(c, a, t);
            case COMBO_STORM_BOLTS -> ElectroArt.stormBolts(c, a, t);
            case COMBO_AVALANCHE_BREACH -> VibeArt.avalancheBreach(c, a, t);
            case COMBO_AVALANCHE_SNOW -> CryoArt.avalancheSnow(c, a, t);
            case COMBO_ELSEWHEN_BREACHES -> VibeArt.elsewhenBreaches(c, a, t);
            case COMBO_ELSEWHEN_CLOCKS -> TimeArt.elsewhenClocks(c, a, t);
            case COMBO_STORMGATE_BREACH -> VibeArt.stormgateBreach(c, a, t);
            case COMBO_STORMGATE_BOLTS -> ElectroArt.stormgateBolts(c, a, t);
            case COMBO_SHATTER_GLAZE -> CryoArt.shatterGlaze(c, a, t);
            case COMBO_SHATTER_NOTES -> SonicArt.shatterNotes(c, a, t);
            case COMBO_RAILGUN_RAILS -> AssemblyArt.railgunRails(c, a, t);
            case COMBO_RAILGUN_CHARGE -> ElectroArt.railgunCharge(c, a, t);
            case COMBO_SYNAPSE_NERVES -> TelepathyArt.synapseNerves(c, a, t);
            case COMBO_SYNAPSE_BOLT -> ElectroArt.synapseBolt(c, a, t);
            case COMBO_FALL_BREACHES -> VibeArt.fallBreaches(c, a, t);
            case COMBO_FALL_DIVE -> FlightArt.fallDive(c, a, t);
            case COMBO_DOORS_BREACHES -> VibeArt.doorsBreaches(c, a, t);
            case COMBO_DOORS_TRAILS -> SpeedArt.doorsTrails(c, a, t);
            case COMBO_WHIRL_WIND -> SpeedArt.whirlWind(c, a, t);
            case COMBO_WHIRL_FIRE -> PyroArt.whirlFire(c, a, t);
            case COMBO_ERUPT_CONE -> EarthArt.eruptCone(c, a, t);
            case COMBO_ERUPT_FIRE -> PyroArt.eruptFire(c, a, t);
            case COMBO_JAW_TEETH -> EarthArt.jawTeeth(c, a, t);
            case COMBO_JAW_SPLIT -> QuakeArt.jawSplit(c, a, t);
            case COMBO_HAMMER_FRAME -> AssemblyArt.hammerFrame(c, a, t);
            case COMBO_HAMMER_SHOCK -> QuakeArt.hammerShock(c, a, t);
            case COMBO_EARTHFALL_DIVE -> FlightArt.earthfallDive(c, a, t);
            case COMBO_EARTHFALL_RING -> QuakeArt.earthfallRing(c, a, t);
            case COMBO_ECHO_DOME -> ForceArt.echoDome(c, a, t);
            case COMBO_ECHO_CRY -> SonicArt.echoCry(c, a, t);
            case COMBO_CONTAIN_SPHERE -> ForceArt.containSphere(c, a, t);
            case COMBO_CONTAIN_CORE -> RadiationArt.containCore(c, a, t);
            case COMBO_HORN_RINGS -> AmpArt.hornRings(c, a, t);
            case COMBO_HORN_CRY -> SonicArt.hornCry(c, a, t);
            case COMBO_ZERO_CORE -> RadiationArt.zeroCore(c, a, t);
            case COMBO_ZERO_BODY -> RegenArt.zeroBody(c, a, t);
            case COMBO_SUN_WIND -> SpeedArt.whirlWind(c, a, t);
            case COMBO_SUN_CORE -> RadiationArt.sunCore(c, a, t);
            case COMBO_FEAR_MIND -> TelepathyArt.fearMind(c, a, t);
            case COMBO_FEAR_POUNCE -> ShapeArt.fearPounce(c, a, t);
            case COMBO_CLOCK_CHARGE -> AmpArt.clockCharge(c, a, t);
            case COMBO_CLOCK_RUN -> SpeedArt.clockRun(c, a, t);
        }
    }
}
