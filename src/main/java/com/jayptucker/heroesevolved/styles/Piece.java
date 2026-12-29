package com.jayptucker.heroesevolved.styles;

/**
 * Every set piece: a showpiece animation drawn on the client as real geometry, as a function of its age in
 * ticks (like the vision's explosion). The server sends where it happens and when; both sides know how long it
 * lasts. Pieces marked "per ally" are sent once for each player they touch, bound to that player.
 */
public enum Piece {
    // Radiation
    // Space-Time
    // Pyrokinesis
    // Cryokinesis
    // Electrokinesis
    // Flight
    // Telepathy
    // Regeneration
    // Sonic Resonance
    // Superspeed
    // Invisibility
    // Geokinesis
    // Empathic Mimicry
    // Matter Assembly
    // Induced Radioactivity's Critical Mass, drawn as the vision's blast
    EXPLODING_MAN(600),
    // Superspeed's own: the wind a sudden stop throws ahead, and outrunning the last minute (leaving, arriving)
    SPEED_GUST(34), OVERRUN_DEPART(44), OVERRUN_ARRIVE(110),
    // Matter Assembly: matter torn up out of the ground into a construct; a sentinel turret's crystal head
    MATTER_RISE(30),
    // Wind Arms: a funnel of wind off each circling hand, re-sent while held
    SPEED_ARMS(12),
    FLIGHT_RELEASE(24), FLIGHT_IMPACT(26), FLIGHT_RESCUE(24), FLIGHT_SHELTER(10),
    FLIGHT_CURRENT(10), FLIGHT_THERMAL_MARK(8), FLIGHT_THERMAL_RISE(19), FLIGHT_INTERCEPT(13),
    FLIGHT_SKYBURST(30),
    // Flight's actives added December 2026 (flight/Windbreak, flight/Cutback, flight/WindShear). FLIGHT_WINDBREAK: the
    // sheet of wind across your front (bound to you; target sets the way it faces; scale its radius). FLIGHT_CUTBACK: one
    // pass (bound to you; origin where it began, target where it ends, at the body's middle; scale the pass, 1 to 3).
    // FLIGHT_SHEAR: Wind Shear (bound to you; origin the hand, target where its way ends; seed 0 the plan at the press,
    // seed 1 the crescent from its release). FLIGHT_STRUCK: something cut, or turned on the sheet (origin where, target
    // one block along the way it went; scale 2 for Cutback's throw).
    FLIGHT_WINDBREAK(36), FLIGHT_CUTBACK(24), FLIGHT_SHEAR(22), FLIGHT_STRUCK(16),
    // Pyrokinesis uses the same tongues of flame for every cast and its blue-hot variant.
    PYRO_FORGE(7), PYRO_SPEAR(14), PYRO_BREATH(8), PYRO_FIRESTORM_PRIME(12), PYRO_FIRESTORM(14),
    PYRO_COLLAPSE(8), PYRO_BURST(24), PYRO_SUN_CHARGE(7), PYRO_SUN_DROP(12), PYRO_LASH(6),
    PYRO_MANTLE(8), PYRO_CAUTERIZE(26), PYRO_MINE_ARM(24), PYRO_MINE_WARN(8), PYRO_LANCE(9),
    PYRO_SHEPHERD(16), PYRO_TAKEOFF(20), PYRO_PHOENIX(3), PYRO_WAKE(12),
    // Pyrokinesis's actives added December 2026 (pyro/PyroNodes, Wingbeat; BLUE_SCALE added for blue fire).
    // PYRO_FLASHOVER: one marked foe, origin the casting hand, target where it stood (fixed): an ember thrown there by
    // FLASHOVER_THROWN, then a ring (scale its radius) filling until it bursts on FLASHOVER_WARNING (the burst is PYRO_BURST).
    // PYRO_WINGBEAT: bound to the caster, origin the marked ground, target a step along the aim; scale the ring's radius
    // (0: the wings only). PYRO_GLARE and PYRO_GLARE_HIT are no longer sent or drawn: they keep the places of what follows.
    PYRO_FLASHOVER(com.jayptucker.heroesevolved.pyro.PyroGeometry.FLASHOVER_WARNING + 2),
    PYRO_GLARE(18), PYRO_GLARE_HIT(14), PYRO_WINGBEAT(18),
    // Induced Radioactivity: the heat cone, Fission Leap's launch and slam, contaminated ground, the EMP, the beam
    // (re-sent while held) and Critical Mass building
    RAD_HEAT(14), RAD_LEAP(26), RAD_SLAM(34), RAD_ZONE(12), RAD_EMP(22), RAD_BEAM(4), RAD_CHARGE(64),
    ELECTRO_DRAW(9), ELECTRO_ARC(13), ELECTRO_CURRENT(6), ELECTRO_ORB(5), ELECTRO_PRIME(8),
    ELECTRO_WARN(16), ELECTRO_STRIKE(23), ELECTRO_PULSE(26), ELECTRO_RIDE(15), ELECTRO_SCAR(com.jayptucker.heroesevolved.electro.ElectroGeometry.SCAR_TICKS),
    ELECTRO_COIL(8), ELECTRO_SIPHON(9), ELECTRO_BLACKOUT(32), ELECTRO_FIELD(30),
    // Induced Radioactivity's Gamma Lance: a bolt of gamma light down its line
    RAD_LANCE(12),
    // Invisibility's force fields: lens shells with a bright rim and hexagonal facets. Constructs, bubbles, the shield and
    // the disc are re-sent every ten ticks while they last.
    FORCE_SHIELD(12), FORCE_PUSH(18), FORCE_FORM(10), FORCE_BRIDGE(12), FORCE_WALL(12), FORCE_BUBBLE(12), FORCE_CRUSH(10),
    FORCE_BEAD(9), FORCE_NOVA_CHARGE(22), FORCE_NOVA(30), FORCE_DISC(12), FORCE_VANISH(18), FORCE_NET(16),
    FORCE_SHATTER(18), FORCE_RIPPLE(8),
    // Invisibility's actives of December 2026 (invisibility/Blindfold, SkippingLens, PressureMine; ForceArt, on ForceGeometry's
    // ticks). FORCE_BLINDFOLD: a band of bent light over a foe's eyes (bound to the foe; origin the caster's hand, target its
    // eyes; scale 1 on the first sending, which flies from the hand and wraps, 0.5 on the re-sends each second).
    // FORCE_BLIND_STEP: the step into its blind spot (bound to the caster; origin where they stood, target where they step
    // out). FORCE_SKIP: one leg of the Skipping Lens (bound to the foe it flies at; origin where it leaves, target that foe's
    // middle; scale the leg's ticks; the seed the thrower's entity id on the first leg, negative after).
    // FORCE_SKIP_HOME: the lens flying home (bound to the thrower; origin where it leaves; scale the leg's ticks). FORCE_MINE: an armed Pressure Mine (origin its spot;
    // target the hand it left on the first sending, the spot itself on the re-sends each second; scale its blast radius).
    // FORCE_MINE_FUSE: lit, its reach flaring on the ground for MINE_FUSE ticks, then the burst (origin its spot; scale the
    // blast radius).
    FORCE_BLINDFOLD(24), FORCE_BLIND_STEP(16), FORCE_SKIP(30), FORCE_SKIP_HOME(34), FORCE_MINE(24), FORCE_MINE_FUSE(28),
    // A speedster burning away on a containment run
    SPEED_DISINTEGRATE(104),
    // A shield-maker's shield holding against a nuclear blast, then keeping the fallout off
    SHIELD_BRACE(200),
    CRYO_BLAST(6), CRYO_QUENCH(17), CRYO_CAST(14),
    // A villager in meltdown (re-sent every ten ticks; scale is how far gone, +2 while held) and his village's safe point
    VILLAGE_MELTDOWN(12), VILLAGE_SAFE(12),
    // The story's scripted fights (the Last Day's sky fight, the Space-Time vision), drawn by StoryArt: a forked lightning
    // bolt (origin the hand, target where it lands, scale its thickness) and a telekinetic grip (origin the held body,
    // target the hand, scale how hard it holds, bound to whoever is held)
    STORY_BOLT(10), STORY_GRIP(12),
    // Sylar in the Collection (story/sylar), drawn by SylarArt. Every telegraph is a brass schematic that assembles as the
    // move lands, so each _MARK lasts exactly its move's windup; seeded pieces carry a MimicColors index in their seed.
    // The room (re-sent every second, bound to him; scale the phase): specimens in their cases, the thread to the case he
    // draws on, his loupe, the lights and the great movement overhead. A locked case mending itself. Then each move's
    // telegraph and what it does (see SylarMoves for what origin, target and scale carry), Appraisal's hold (bound to the
    // held player; scale the progress, seed colour * 100 + how hard they have fought) and the theft into a case, a
    // stolen power going home, a backfire, his broken concentration, a phase change (scale the new phase), the pillars
    // rising, the shove, the fold into and out of the hall (bound to each player; scale 1 leaving, 2 arriving, 3 home),
    // and his death (scale the cases still standing, as a bit mask)
    SYLAR_ROOM(24), SYLAR_LOCK(16), SYLAR_HURL_MARK(24), SYLAR_IMPACT(26), SYLAR_REEL_MARK(12), SYLAR_REEL(10),
    SYLAR_LATTICE_MARK(24), SYLAR_LATTICE(14), SYLAR_ICE_MARK(28), SYLAR_ICE(34), SYLAR_FAULT_MARK(20), SYLAR_FAULT(24),
    SYLAR_RING_MARK(20), SYLAR_RING(46), SYLAR_HAND_MARK(30), SYLAR_HAND(40), SYLAR_BLUR_MARK(24), SYLAR_BLUR(10),
    SYLAR_HOURS_MARK(60), SYLAR_HOURS(36), SYLAR_LIGHT_MARK(60), SYLAR_LIGHT(40), SYLAR_FIZZLE(30), SYLAR_APPRAISE_MARK(16),
    SYLAR_HOLD(12), SYLAR_TAKE(36), SYLAR_RELEASE(30), SYLAR_YOURS_MARK(16), SYLAR_YOURS(12), SYLAR_BACKFIRE(36),
    SYLAR_STAGGER(30), SYLAR_PHASE(40), SYLAR_COVER(40), SYLAR_SHOVE(10), SYLAR_ARRIVE(30), SYLAR_DEATH(60),
    // Sylar watching (story/sylar/SylarSightings) and his duel on open ground (SylarDuel). SYLAR_DUEL_RING: the brass
    // ring he draws round the ground (origin its middle, scale its radius; sent again while it stands). SYLAR_STUDY:
    // his loupe's look across the distance, a thin line of light from his eye to whoever he studies (origin his eye,
    // target theirs). GIFT_LANDING_MARK / GIFT_LANE_MARK: a gifted flyer's dive ring and skyburst lane (MobMoves; their
    // windups are these lifetimes; scale the radius or half width, seed the power's colour).
    SYLAR_DUEL_RING(40), SYLAR_STUDY(40), GIFT_LANDING_MARK(20), GIFT_LANE_MARK(22),
    // The power-themed TaCZ guns: the heat gun's flame, the cold gun's frost streak (scale 0) and burst (scale 1), and a
    // taser's barbs and current (bound to whoever they bit)
    GUN_HEAT(8), GUN_FROST(12), GUN_TASER(16),
    // The Ability Dampener, drawn by DampenerArt (a slate lattice and rings that close inward, as if a wave were being
    // cancelled): the projector's field (re-sent; scale is its radius, target.x - origin.x how far it has spun up), the
    // Nullifier's shot, a round landing (bound to whoever it hit; scale is their height), a dampened body's collar
    // (re-sent, bound) and the gun drinking from a machine (bound to the player; scale is the rounds it took)
    DAMPENER_FIELD(12), DAMPENER_SHOT(10), DAMPENER_HIT(16), DAMPENER_MARK(12), DAMPENER_CHARGE(16),
    // Electrokinesis: Circuit Thread crawling block to block (a run of metal lighting up), and current racing across water
    // to a body in it (scale: the ticks it takes to get there; Conduction's water surge)
    ELECTRO_THREAD(16), ELECTRO_WATER(26),
    // The circuit's own moments, drawn by CircuitArt (its lines, the rungs and the arc between the palms are drawn live from
    // ClientCircuits and ClientReserves). ARC_FLASH: it lets go (bound to them; scale the reach). FUSE: it has blown (bound;
    // scale its size). JUMP: somebody or something is started again (bound; origin the feet, target the middle). ROD: Lightning
    // Rod, thrown from target and standing at origin. SPEAR: the glass a strike left in sand (scale 1 standing, re-sent; 2 one
    // tick of its flight, origin to target). TRIP_LINE: what an Arc Step leaves at chest height. WIRE: High Wire, from where
    // they jumped to where it ends (bound), for as long as they are on it.
    ELECTRO_ARC_FLASH(26), ELECTRO_FUSE(44), ELECTRO_JUMP(18), ELECTRO_ROD(168), ELECTRO_SPEAR(44),
    ELECTRO_TRIP_LINE(com.jayptucker.heroesevolved.electro.ElectroGeometry.TRIP_STAYS + 4), ELECTRO_WIRE(80),
    // The tree actives of December 2026: Opposites Attract's charge on a body (re-sent while it waits) and the two drawn
    // together, Circuit Breaker's shell round you and the blow it trips, and Blue Jet's climb and its dive
    ELECTRO_POLE(12), ELECTRO_ATTRACT(14), ELECTRO_BREAKER(32), ELECTRO_TRIP(14), ELECTRO_JET(14), ELECTRO_DIVE(18),
    // Empathic Mimicry: the thread of an attunement (re-sent as it builds), the moment a set is taken, and a switch
    MIMIC_ATTUNE(12), MIMIC_IMPRINT(28), MIMIC_SHIFT(18),
    // Sonic Resonance, all drawn by SonicArt: the cry and the held scream (re-sent while it lasts), a Note playing
    // (re-sent; scale grows as it is fed) and breaking (+32 when harmonic), the Wall (re-sent) and its push, the
    // vault, the dive (re-sent) and the landing, Crescendo gathering (re-sent; scale is how built) and going out,
    // the skills (Focused Shriek, a Ringing mark re-sent on its target, Shatter Note, Dissonant Wave, Echo Map's sweep,
    // Resonant Guard and Quiet Zone, both re-sent)
    SONIC_CRY(22), SONIC_SCREAM(5), SONIC_NOTE(12), SONIC_NOTE_BURST(26), SONIC_WALL(12), SONIC_WALL_PUSH(18),
    SONIC_VAULT(16), SONIC_DIVE(5), SONIC_LANDING(28), SONIC_GATHER(8), SONIC_CRESCENDO(40), SONIC_SHRIEK(18),
    SONIC_RING(12), SONIC_SHATTER(20), SONIC_DISSONANCE(22), SONIC_ECHO(40), SONIC_GUARD(12), SONIC_QUIET(12),
    // Sonic's actives added December 2026 (sonic/Supersonic, Slapback, Counterpoint). SONIC_SUPERSONIC: the launch, the
    // trail of held air and the boom running down it (origin where she left, target where she stops, both at chest
    // height; bound to her). SONIC_SLAPBACK: one leg of the bouncing note (origin to target; sent with the delay it
    // starts after, scale 1 + the bounces before it, seed's low 3 bits the face it ends on, 7 for none, the next 4 the
    // sixteenths of a tick it started late; the first leg bound to her). SONIC_COUNTERPOINT: the held note (bound to her,
    // re-sent every 10 ticks; scale the reach it covers friends to). SONIC_COUNTER_ANSWER: the answer, from the body that
    // was struck to whoever struck it (bound to the singer).
    SONIC_SUPERSONIC(32), SONIC_SLAPBACK(26), SONIC_COUNTERPOINT(12), SONIC_COUNTER_ANSWER(18),
    // Regeneration, drawn by RegenArt: Blood Stream's flow (re-sent while held, bound to Claire), Bloodletting's fan, a
    // Freefall landing, Pay It Back's burst, Play Dead's slowing heartbeat (re-sent, bound) and Revive's compressions
    REGEN_STREAM(5), REGEN_FAN(16), REGEN_CPR(20),
    // Telepathy, drawn by TelepathyArt: Drop It's word, Far Hearing's listening (re-sent, bound) and a voice heard (sent to
    // the listener; scale 1 + 10 × how far), Dream Double's weave, Persuasion's talk-down (scale is its length in ticks)
    // and a mind won over (re-sent on a persuaded mob), Memory Walk's cast, a trail segment (private; scale 1 + 10 × how
    // long ago, +32 where it was hurt) and the echo where the memory began, Lost in Thought (re-sent), Waking Fright,
    // Hive Link's threads and a linked friend's halo (private, re-sent; +16 speaking, +32 in danger), and a voice
    // inside your head (Mind Network)
    TELE_COMMAND(14), TELE_LISTEN(12), TELE_VOICE(12), TELE_WEAVE(22), TELE_PERSUADE(40), TELE_WON(12), TELE_RECALL(18),
    TELE_MEMORY(200), TELE_ECHO(200), TELE_LOST(12), TELE_FRIGHT(18), TELE_HIVE_LINK(26), TELE_HALO(12), TELE_PROJECT(12),
    // Telepathy's actives added December 2026. TELE_SEIZE: one Own Worst Enemy blow (telepathy/OwnWorstEnemy), origin the
    // hand and target the foe's eyes, bound to the telepath with the foe's id in the seed; scale the blow's number, +10 on
    // the last, which leaves it reeling. TELE_FORESIGHT: Saw It Coming's open mind (telepathy/SawItComing; bound to the
    // telepath). TELE_FORESEEN: the blow it read, origin where it would have landed and target the striker's eyes, bound
    // to the telepath with the striker's id in the seed; scale 2 when the striker is left off balance. TELE_DREAM: a
    // Daydream planted or spreading (telepathy/Daydream), origin the hand or the dreamer it spread from, bound to the new
    // dreamer with the telepath's id in the seed; scale 1 from the hand, 2 when spread. TELE_DREAMING: a dreamer (bound;
    // re-sent every second; scale its height). TELE_WAKE: a dreamer woken (bound; scale 2 when a blow woke it).
    TELE_SEIZE(24), TELE_FORESIGHT(40), TELE_FORESEEN(20), TELE_DREAM(24), TELE_DREAMING(24), TELE_WAKE(14),
    // Vibe: split blue wave fronts, two-sided breaches, combat echoes and collapsing interference bands.
    VIBE_GATHER(9), VIBE_WAVE(34), VIBE_CROSSWAVE(34), VIBE_HIT(14), VIBE_BREACH_SEED(14),
    VIBE_BREACH_OPEN(12), VIBE_BREACH_ARRIVE(16), VIBE_BREACH_CLOSE(10), VIBE_TRANSIT(18),
    VIBE_TOUCH(24), VIBE_ECHO(29), VIBE_GUARD(10), VIBE_GUARD_CLOSE(10), VIBE_LOCK_WARN(16),
    VIBE_LOCK(33), VIBE_AWAKEN(28),
    // Vibe's Rift Beast (re-sent, bound to it), and the style's Breach Kick (origin the foot's mouth, target the far mouth
    // behind the foe) and Seam Sweep (a crack along the ground; scale is its length)
    VIBE_BEAST(12), VIBE_KICK(14), VIBE_SEAM(18),
    // A breach channelled from the palm (re-sent every two ticks, bound to the viber; scale is 1 + how far it has opened,
    // the seed the channel's whole length in ticks), and a vision's hologram arriving or leaving (bound to nothing;
    // scale 1 arriving, 0.5 leaving)
    VIBE_BREACH_CHANNEL(5), VIBE_PROJECT(16),
    // Breach Boxing's Breach Hop: a tear at the hopper's side (origin) and one farther along (target), the second
    // opening as they dive into the first
    VIBE_HOP(10),
    // A held Vibe Blast, re-sent every two ticks: bound to the viber it runs from their palm to the origin; unbound (the
    // leg out of a breach) from origin to target. Scale above 1 is Slingshot's harder blast.
    VIBE_STREAM(5),
    // Rift Fall: the zone's warning ring (scale its radius), the breach in the sky (origin, facing down at the zone's
    // centre; scale its radius; bound to the caster, whose palms feed it at first; seed how long it stays), and one
    // body's plunge out of it (bound to the body; origin where it comes out, target where it lands; scale its height)
    VIBE_RIFT_ZONE(20), VIBE_RIFT_SKY(70), VIBE_RIFT_FALL(13),
    // A tapped Breach's marker, seen only by the viber: the far mouth's outline where the breach will come out (origin
    // its centre, target one block along its facing; bound to the viber, so the aim's thread leaves their hand), for
    // VibeGeometry.MARKER_TICKS, the time the server keeps it. VIBE_MARKER_END: the outline let go (bound to the viber;
    // scale 2 when the breach it planned opens into it, 1 when it lapses or is replaced).
    VIBE_MARKER(com.jayptucker.heroesevolved.vibe.VibeGeometry.MARKER_TICKS), VIBE_MARKER_END(12),
    // Vibe's actives of December 2026 (vibe/Kickback, WrongDoor, SameWavelength). KICKBACK: the recoil's wake, lobed
    // rings left hanging in the air behind the viber as their own blast throws them (bound to the viber; origin where
    // they were thrown from, target a step along the throw; scale 1 the first kick, 2 the free second). DOOR: Wrong
    // Door's tear standing round a foe while it holds it (bound to the foe; origin its centre, target a step toward the
    // viber). DOOR_OUT: the foe sent through, the tear round it swallowing it and a second one opening where it drops
    // out (bound to the foe, so it ends DOOR; origin where it was, target the exit; scale 0 when the tear only lets go).
    // TUNED: Same Wavelength's string between two foes (bound to the first, the second's id in the seed; re-sent every
    // second). TUNED_PULSE: a blow ringing down the string (origin the struck foe, target the other, bound to the other,
    // which feels it as the ring arrives on VibeGeometry.pulseTicks). TUNED_PLUCK: the string plucked and broken (bound
    // to the first, the second's id in the seed; both are struck on VibeGeometry.PLUCK_TICKS).
    VIBE_KICKBACK(16), VIBE_DOOR(com.jayptucker.heroesevolved.vibe.VibeGeometry.DOOR_HOLD + 4), VIBE_DOOR_OUT(18), VIBE_TUNED(22),
    VIBE_TUNED_PULSE(14), VIBE_TUNED_PLUCK(com.jayptucker.heroesevolved.vibe.VibeGeometry.PLUCK_TICKS + 14),
    // Space-Time's skill tree, drawn by TimeArt (clockwork made of light): Selective Stasis's cage (re-sent, bound to the
    // target) and the release when its stored blows land (scale is how many), a Spatial Anchor planted (target holds the
    // hands' time of day), Second Chance's arrival, Stasis Seal's sphere (re-sent; scale is its radius) and its throw, one
    // cut of Moment's Edge or a Behind You strike (scale 1, +10 for a replayed blow), the hole Fold Space leaves snapping
    // shut (Snap Shut; scale is its reach), Foreknowledge's private mark (re-sent, bound) and Fast Forward (bound; scale 1
    // on an enemy, 33 on a friend, 16 + radius for growth)
    TIME_STASIS(130), TIME_RELEASE(20), TIME_ANCHOR(30), TIME_SECOND(20), TIME_SEAL(12), TIME_SEAL_BREAK(16), TIME_CUT(12),
    TIME_SNAP(14), TIME_MARK(12), TIME_FORWARD(24),
    // Space-Time's actives added December 2026 (time/StoppedClock, time/Shortcut, time/TakeItBack). TIME_CLOCK: the shell
    // of stopped time round you (bound to you, re-sent every second; scale is its radius). TIME_CLOCK_BREAK: time catching
    // up as it ends (bound; scale is how many shots it gives back). TIME_FOLD: one Shortcut strike, origin your hand and
    // target the fold beside the foe (bound to the foe; scale 1 to 3, the strike's number, +10 on the last, which folds the
    // foe to you). TIME_BACK: Take It Back, origin where the foe stood four seconds ago and target where it was wound back
    // from (bound to the foe).
    TIME_CLOCK(24), TIME_CLOCK_BREAK(16), TIME_FOLD(14), TIME_BACK(22),
    // Geokinesis's older (phasing) skill tree, drawn by DensityArt. Since the earthbending rework only Harden (Stone Skin),
    // Rebound, the Pile Driver root, Sinkhole (Quicksand), Entombed, Uproot and Grasp from Below are still sent; the rest
    // keep their places because pieces go over the network by ordinal. Pass Through's wake through
    // a body (scale is the body's height), an Ambush-primed hand (private, bound) and its strike, a wall left open by
    // Ghost Network (re-sent; +10 when Phase Carry opens it), Harden's stone skin (re-sent, bound; scale 1 + weight / 8)
    // and Rebound (scale is its radius), a Pile Driver or Crater Landing root, Sinkhole's warning and its soft ground
    // (re-sent; scale is its radius), the ground closing over an Entombed body, Uproot, Fade Through (bound), Grasp from
    // Below, Phase Fall (origin the floor, target the landing) and Untouchable's slip (bound)
    DENSITY_PASS(12), DENSITY_PRIMED(60), DENSITY_AMBUSH(12), DENSITY_DOOR(12), DENSITY_HARDEN(12), DENSITY_REBOUND(16),
    DENSITY_PILE(12), DENSITY_SINK_MARK(10), DENSITY_SINKHOLE(12), DENSITY_ENTOMB(20), DENSITY_UPROOT(14), DENSITY_FADE(60),
    DENSITY_GRASP(14), DENSITY_DROP(14), DENSITY_SLIP(14),
    // A shot caught in a speedster's Wind Arms and blown back (drawn by SpeedArt): origin where it turned, target one
    // block along its new path; scale 1, or 0.7 for a bullet
    SPEED_DEFLECT(10),
    // Firebending, drawn by PyroArt (all bound to the fighter; BLUE_SCALE added for blue fire): a fist of fire from hand to
    // end (scale 1, or 1 + BLAZING for a Counterflame fireball), a roundhouse's crescent (origin the hip, target the
    // crescent's far middle), a spinning sweep kick's ring (scale is its radius), a jet step (origin and target the feet
    // before and after), a backflip's rising arc (origin the hip, target its far middle), and a dodged blow (Counterflame)
    PYRO_JAB(9), PYRO_KICK(12), PYRO_SWEEP_KICK(14), PYRO_JET_STEP(14), PYRO_FLIP(14), PYRO_COUNTER(12),
    // Shapeshifting, drawn by ShapeArt (both bound to the creature, shown only to the shapeshifter and to it): plates
    // tracing a studied creature's outline (origin the studier's eye), and plates rippling out from a touching hand
    // (origin the touch). The morph itself is drawn live from MorphStatePayload, not as a piece.
    SHIFT_STUDY(20), SHIFT_TOUCH(14),
    // Shapeshifting's Instinct (ShapeArt): Lunge's lengthening arm of plates (origin the shoulder, target the reach; scale
    // 1 on a hit), any other form's move (bound to the shapeshifter; scale is the InstinctMove's ordinal), a zombie's grab
    // (bound to the held creature), the warden's charge and boom (origin the chest, target the far end), and the
    // guardian's gaze (bound to its target)
    SHIFT_LUNGE(10), SHIFT_INSTINCT(16), SHIFT_HOLD(40), SHIFT_SONIC(26), SHIFT_GAZE(22),
    // Shapeshifting's tricks (ShapeArt): the seam down a decoy's back while it stands (bound to the decoy; scale its
    // height) and its burst (scale 1 when struck), Reflection's mirror between you and your attacker (bound to you;
    // origin your chest, target theirs), Nightmare's flare (sent to each viewer alone, bound to the shapeshifter; scale 2
    // for a foe, who sees a warden in your place, 1 for anyone else), a disguise bursting off (bound to the wearer;
    // scale its width), and the plates circling a confused creature's head (bound to it; scale its length in ticks)
    SHIFT_DECOY(240), SHIFT_DECOY_BURST(22), SHIFT_REFLECT(20), SHIFT_NIGHTMARE(36), SHIFT_EXPOSED(24), SHIFT_DAZE(40),
    // Plate Mail: plates locked flat over the body, re-sent every ten ticks while it lasts (bound to the wearer; scale its width)
    SHIFT_PLATES(12),
    // Shapeshifting's actives of December 2026 (shapeshift/ShapeshiftTricks, PeckingOrder; drawn by ShapeSkillArt).
    // SHIFT_SKIN_SLIP: the empty skin a blow struck, caving in, and the shifter closing up where they stepped out (bound
    // to them; origin where they stood, target where they stepped out, scale their height). SHIFT_PECK: Pecking Order's
    // plates flying from the hand and landing (bound to the creature; origin the hand, target its middle; scale 1 when it
    // becomes a chicken, 2 when they only daze it).
    SHIFT_SKIN_SLIP(com.jayptucker.heroesevolved.shapeshift.ShapeshiftGeometry.SKIN_SLIP_TICKS),
    SHIFT_PECK(com.jayptucker.heroesevolved.shapeshift.ShapeshiftGeometry.PECK_FLIGHT + 12),
    // Electrokinesis's fighting style, drawn by ElectroArt (bound to the fighter unless said): a spark from fist to end
    // (scale 1 on a hit, .7 on a miss, + CHAINED when Ground Out loaded it), a Thunderclap's fan (origin the palms, target
    // its far middle; scale its reach), a Grounding Strike's ring (origin the feet, target a block ahead; scale its
    // radius), an Arc Step (origin and target the feet before and after; scale 2 for a Flashback), a Flashback's static
    // (unbound; scale its radius; it bursts FLASHBACK_FUSE ticks in), a blow grounded out, and the loaded rear fist (re-sent)
    ELECTRO_SPARK(9), ELECTRO_CLAP(14), ELECTRO_GROUND_ARC(16), ELECTRO_ARC_STEP(12), ELECTRO_DECOY(24),
    ELECTRO_GROUND_OUT(14), ELECTRO_LOADED(7),
    // Hydrokinesis, drawn by HydroArt (living water: glassy sea-blue bodies with foam lips and white spray; THIN added to
    // the scale when the water was pulled from the air). The kit: a Water Whip from hand to end (bound to the bender;
    // scale 1 on a hit, .6 a miss, + 4 for a snare), the coil a snare throws round its catch (bound to it; origin the
    // hand; scale its height), a Crashing Wave and a Tsunami (origin the floor it rises from, target its reach along the
    // ground; scale half its width), an Octopus Form arm lashing out (bound; origin the arm's root, target the foe), every
    // arm thrown out at once (bound; scale the burst's radius), a splash anywhere (scale its radius), Maelstrom's opening
    // whirlpool (scale its ring) and the Deluge it comes down as (scale its reach).
    HYDRO_WHIP(12), HYDRO_SNARE(14), HYDRO_WAVE(28), HYDRO_TENDRIL(9), HYDRO_BURST(16), HYDRO_SPLASH(16),
    HYDRO_WHIRLPOOL(36), HYDRO_DELUGE(26),
    // Waterbending (bound to the bender): a lash (scale 1 / .6, + 4 when Turn the Tide loaded it), one ice dagger (origin
    // the hands), a Water Wheel (scale its radius), a Flow Step (origin and target the feet before and after), a Geyser
    // Vault's column (origin where it bursts, target a block ahead; scale its radius), a blow turned (Turn the Tide), and
    // the loaded rear hand (re-sent)
    HYDRO_LASH(10), HYDRO_DAGGER(10), HYDRO_WHEEL(14), HYDRO_FLOW(16), HYDRO_VAULT(18), HYDRO_UNDERTOW(12), HYDRO_LOADED(7),
    // Hydrokinesis's tree and classes: a Geyser's mark and its burst (scale the radius), the Pressure Jet (bound, re-sent
    // every two ticks from the palms to its end), a Tide Wall (re-sent; origin its foot, target a block along its facing;
    // scale half its width), Healing Water wrapping its target (bound to it), a Rain Call cloud (bound to the caller,
    // re-sent; scale its radius), a Tidal Dome and a Healing Spring (re-sent; scale the radius), and the awakening (bound;
    // target the ward)
    HYDRO_GEYSER_MARK(16), HYDRO_GEYSER(24), HYDRO_JET(4), HYDRO_WALL(12), HYDRO_HEAL(20), HYDRO_RAIN(12),
    HYDRO_AWAKEN(30),
    // Fighting styles, drawn by StyleArt. Force Palm (in the force fields' lenses and panes, bound to the fighter): a jab
    // through a lens on the knuckles (origin the fist, target the end; scale 1 on a hit, .6 a miss), one shard of a
    // released Pressure (origin the fist), a Force Burst's fan of lenses (origin the chest, target its far middle; scale
    // its reach), a Field Slam's dome (scale its radius), a Shield Slide's pane (origin and target the feet before and
    // after) and a Bounce's trampoline pane (origin the feet, target a block back). Ice Skater: a skate's ice strip,
    // lingering (origin and target its ends).
    STYLE_LENS_JAB(9), STYLE_SHARDS(10), STYLE_FORCE_BURST(14), STYLE_FIELD_SLAM(16), STYLE_LENS_SLIDE(12), STYLE_BOUNCE(14),
    STYLE_ICE_STRIP(60),
    // A meltdown (MeltdownField): a shock wave rolling out (scale its radius; the target's height above the origin its
    // strength), the near-field's lethal edge on the ground (re-sent, bound to whoever is melting down; scale its
    // radius), cubes peeling off a burning body (bound to it; scale how badly), and a body burning away to cubes when
    // radiation kills it (bound to it, so its corpse is hidden; scale its height, the target along its facing as far as
    // it is wide)
    RAD_SHOCK(16), RAD_FIELD(12), RAD_FLAKE(24), RAD_DISINTEGRATE(90),
    // Rime accumulating on one face, replaced as it grows. Scale 1 clears the face.
    CRYO_TERRAIN_FROST(80),
    // A slow Cyclone's vacuum (re-sent every ten ticks while it holds; scale its radius): the air dragged out of the ring
    SPEED_VACUUM(12),
    // A breath torn out of a creature choking in that vacuum (bound to it; origin its eyes, target the eye of the ring,
    // scale its width), sent each time it chokes
    SPEED_GASP(14),
    // Gifted mobs (gifted/GiftedMob): a gift waking (scale the power's colour index plus .75 if it woke evil, .25 if good),
    // a villager turning into an illager (scale the colour index), and a mini-boss going unbound at half health (bound to
    // it; scale the colour index plus .5). All drawn by GiftArt.
    GIFT_AWAKEN(30), GIFT_TURN(44), GIFT_UNBOUND(36),
    // Shared speedster Perception: gold lightning flowing round the guest's waist, re-sent every eight ticks.
    SPEED_SHARED_TIME(12),
    // Power Amplification, drawn by AmpArt (red lightning: crimson bodies in the soft pass, hot rims and pale cores in
    // glow). A zap from the hand to an ally (bound to the amplifier; seed the ally's id); the crackle climbing an ally as a
    // Surge takes hold (bound to the ally); an Overcharge's ring of sparks tightening round the ally (bound to the ally,
    // its whole length); a bolt and a beam (origin the hand, target the end; bound to the caster; scale the strength);
    // Van Full's burst (scale the radius); Shock Therapy's jolt (bound to whoever is jolted); Jumpstart into a block or a
    // machine (origin the hand, target the block); A Thousand Times' gathering (bound) and its wave (scale the radius);
    // the Partner thread (bound to the amplifier, seed the partner's id); Burnout and a misfire (bound to the victim);
    // Doorbuster's blast; the Invisibility overcharge's dome (scale the radius); a storm bolt from the sky; the
    // awakening; a backlash (bound).
    AMP_ZAP(10), AMP_SURGE(24), AMP_OVERCHARGE(120), AMP_BOLT(8), AMP_BEAM(10), AMP_BURST(16), AMP_SHOCK(14),
    AMP_JUMP(16), AMP_GATHER(40), AMP_WAVE(18), AMP_THREAD(12), AMP_BURNOUT(24), AMP_WILD(14), AMP_DOOR(14),
    AMP_DOME(12), AMP_STORM(10), AMP_AWAKEN(30), AMP_BACKLASH(16),
    // Geokinesis's earthbending (phasing/, art in EarthArt). Earth pieces made of a block carry its id in the seed.
    EARTH_STAMP(16), EARTH_LIFT(14), EARTH_THROW(8), EARTH_SHATTER(16), EARTH_SHACKLE(20), EARTH_CRUSH(14), EARTH_TUNNEL(16),
    EARTH_PILLAR(14), EARTH_WALL(14), EARTH_SHOVE(10), EARTH_MOUNTAIN_MARK(15), EARTH_MOUNTAIN(12), EARTH_MOUNTAIN_SLAM(30),
    EARTH_GAUNTLET(16), EARTH_AVALANCHE(20), EARTH_TENT(20), EARTH_SURF(12), EARTH_STOMP(24), EARTH_LISTEN(12), EARTH_CLAW(8),
    EARTH_SLAB(12), EARTH_SPIKES(16), EARTH_SLIDE(14),
    // Geokinesis's tree actives of December 2026 (phasing/Rockfall, Landslip, BurrowingFang), timed by EarthGeometry, every
    // one with the ground's block id in its seed. EARTH_ROCKFALL_MARK: where the boulder will land, for as long as it flies
    // (origin the landing spot, target the point over the head it is thrown from; scale the radius, +10 for each step down
    // EarthGeometry.ROCKFALL_PEAKS the arc took). EARTH_ROCKFALL: its impact (scale the radius). EARTH_SLIP_MARK: Landslip's
    // warning (scale the radius). EARTH_SLIP: the bowl, as long as it can stay open, and EARTH_SLIP_HEAVE: the heave, which
    // supersedes it (both: origin the middle, target a block above it; scale the radius). EARTH_FANG_RUN: one step of a
    // Burrowing Fang through the ground (origin where it was, target where it is; scale 1, or .5 where it runs under a wall).
    // EARTH_FANG: a fang bursting up (origin the ground, target a block above it; scale 1 on a hit, .6 empty).
    EARTH_ROCKFALL_MARK(com.jayptucker.heroesevolved.phasing.EarthGeometry.ROCKFALL_LANDS), EARTH_ROCKFALL(30),
    EARTH_SLIP_MARK(com.jayptucker.heroesevolved.phasing.EarthGeometry.SLIP_WARN),
    EARTH_SLIP(com.jayptucker.heroesevolved.phasing.EarthGeometry.SLIP_PULL + com.jayptucker.heroesevolved.phasing.EarthGeometry.SLIP_OPEN
            + com.jayptucker.heroesevolved.phasing.EarthGeometry.SLIP_CLOSE), EARTH_SLIP_HEAVE(22), EARTH_FANG_RUN(12), EARTH_FANG(22),
    // Overloads (village/overload), drawn by OverloadArt: a wildfire's ember (origin above the eye, target where it lands;
    // its ring glows OverloadGeometry.EMBER_WARNING ticks, then it burns EMBER_BURN; scale its radius), the Firestorm's wall
    // rushing out (scale its reach), and the Deep Freeze's white wave (scale its reach).
    OVERLOAD_EMBER(130), OVERLOAD_FIRESTORM(40), OVERLOAD_DEEP_FREEZE(40),
    // Starfall (meteor/), drawn by MeteorArt: a meteor landing (origin where it landed; scale its blast; as long as a great
    // one's dust hangs, MeteorGeometry.GREAT_DUST_TICKS) and one broken apart in the sky (origin where it broke; scale its
    // rock's radius; METEOR_HIT is a blow landing on it, below).
    METEOR_IMPACT(300), METEOR_SHATTER(30),
    // A Company camp's floodlights sweeping the night sky (company/Camp), drawn by CompanyArt: origin the camp's middle on
    // the ground; scale 32, so it is sent 256 blocks out. Sent again as each one ends, for as long as it is dark.
    COMPANY_CAMP_LIGHTS(220),
    OVEREXERTION(6000),
    // End portal offerings: origin the center's surface, target the eye, bound to a channeling player.
    // Seed: power colour in bits 0..4, paid channel ticks above it. OPEN packs the pair's colours in five bits each.
    END_PORTAL_DORMANT(24), END_PORTAL_CHANNEL(14), END_PORTAL_IMPRINT(14), END_PORTAL_OPEN(54), END_PORTAL_CANCEL(18),
    WITHER_FORM(158), WITHER_BREACH(14), WITHER_AURA(14), WITHER_WARNING(80), WITHER_PULSE(90),
    WITHER_IMPACT(24), WITHER_NOVA(24), WITHER_BACKFIRE(36), WITHER_PHASE(50), WITHER_DEATH(116), WITHER_CANCEL(84),
    END_BATTLE_FIELD(14), END_BATTLE_CHANNEL(14), END_BATTLE_CANCEL(150),
    END_BATTLE_PHASE(60),
    // The Dragon changing back into Sylar (client/effects/setpiece/EndChangeArt): origin where it lay, target the Seal's
    // centre; seed bit 0 his return after a wipe, bit 1 no body to change, the Dragon's yaw in degrees above them.
    END_CHANGE(com.jayptucker.heroesevolved.endgame.EndGeometry.CHANGE_TICKS + 12),
    // Sylar's death (client/effects/setpiece/HoleArt). END_HOLE: origin the hole's heart, seed its age in ticks, sent
    // again every second. END_HOLE_TAKE: someone taken (target where they were; seed 1 for Sylar). END_DYING_STRIKE:
    // origin his chest, bound to the sword's holder (target straight up with none). END_SWORD_SHATTER: bound to the holder.
    // END_HOLE_BIT: one block it swept up late flying in (origin where it was, target its heart, seed the block's state id);
    // the blocks of its main eating fly from the schedule every client keeps (client/hole/HoleEatClient), not from these.
    // END_HOLE_ITEM: one thing its inrush tears out of a pack (endgame/hole/Inrush), gone for good: origin the pack, target
    // its heart, seed the item's id. The last cut itself (endgame/LastCut) is drawn live, by client/effects/setpiece/LastCutArt.
    END_HOLE(30), END_HOLE_TAKE(24), END_DYING_STRIKE(26), END_SWORD_SHATTER(40), END_HOLE_BIT(100), END_HOLE_ITEM(100),
    END_BATTLE_REFUGE(14),
    END_BATTLE_IMPACT(24), END_BATTLE_WAVE(180), END_BATTLE_BOLT(10),
    // A breath pool on the ground: origin its centre, scale its radius, seed its lifetime in ticks.
    END_BATTLE_POOL(180),
    WITHER_FIRE(16), WITHER_WAKE(18), WITHER_ARC(20), WITHER_HEAD_WARN(48), WITHER_MUZZLE(12),
    // The Wither, continued: a stance crack across its chest (seed: cracks so far), one Bone Spires crack (origin the
    // creature, target the mark; its spires burst in order), the death detonation (origin the star, scale its radius),
    // the tear it drops out of over the dais, and the exit tearing open where it died (origin center, target + normal).
    WITHER_CRACK(16), WITHER_SPIRES(80), WITHER_DETONATE(150), WITHER_TEAR(70), WITHER_OPEN(60),
    // A skeleton of its brood thrown from its mouth (origin) onto its mark (target), seed the phase.
    WITHER_SPEW(30),
    // Its locks (combat/BossLocks). An aimed power answering a heart (origin the hand, target the heart, seed the role
    // and bit 5 strong); a heart shattering or re-forming (origin the heart, target the star; seed its state, bit 3 a
    // re-forming one); the Star Ward shattering off its ribs; the ward turning a blow at its gate; the Hunger Mark's
    // thread (origin the marked fighter, bound to them; seed 1 when it snaps, 2 while unseen); a brood skeleton carrying
    // bone back (bound to it; seed bit 4 when it climbs in); a fighter a power carried out of the discharge (seed the role).
    WITHER_KEY(18), WITHER_HEART_BREAK(34), WITHER_WARD_BREAK(46), WITHER_WARD_HIT(12), WITHER_MARK(14), WITHER_MEND(14),
    WITHER_SPARED(22),
    // Its other ways to fight: a Breach Step's tear (origin its center, target + its normal; seed 1 the one it leaves by),
    // the Bone Cage (origin the center on the floor, scale its radius; seed 0 holding someone, 2 empty, 1 shattered by a
    // power, 3 sinking), and a Starving Well (origin the star, scale its blast radius, seed its age; re-sent as it drifts).
    WITHER_STEP(20), WITHER_CAGE(52), WITHER_WELL(3),
    // The Ossuary coming apart (wither/Ossuary): an arc of its wall falling into the breach (origin the arc's middle on
    // the wall's face, target + outward, scale half its length along the wall), the middle rib's lower length falling
    // along the rim (origin where it lands, target + outward; seed the fall's ticks: WitherGeometry.ribFall), and a sheet
    // of the hide torn off and drunk by the star (origin the vault's axis at the sheet's height, target the star, scale
    // how far from the axis the flakes leave, seed how many).
    WITHER_COLLAPSE(44), WITHER_RIBFALL(34), WITHER_SHED(30),
    // The moves that use the broken room (wither/WitherMoves). WITHER_UNDERTOW: the tide while it holds (origin its feet,
    // target the gap on the floor, bound to it; seed the fallen arc in bits 0..3, the phase above; it runs
    // WitherGeometry.UNDERTOW_TICKS and leaves the air in every lee still, by WitherGeometry.lee). WITHER_VAULTFALL: a rib
    // torn loose and falling (origin the middle of its band on the floor; seed its index in WitherGeometry.VAULT_RIBS in
    // bits 0..3, the phase above; it falls on WitherGeometry.vaultFallen and lands by VAULT_DROP).
    WITHER_UNDERTOW(66), WITHER_VAULTFALL(44),
    // WITHER_HOLD (wither/WitherSpeech, Trello #257): the wall of light round the dais while it speaks before the fight,
    // re-sent each second; origin the dais, target the Wither, scale the wall's radius (negative: the wall coming down).
    WITHER_HOLD(24),
    // WITHER_SCATTER (wither/WitherTouch, Trello #257): its first defeat seen from the Overworld, sent to each player alone
    // (origin where they stand): a seam opens high in the sky and its light falls on the land all round.
    WITHER_SCATTER(220),
    // Electrokinesis's machine nodes (electro/ElectroMachines): a device the current reached (scale 1 worked, 2 killed);
    // a jammed gun spitting sparks (bound to its holder, re-sent while it lasts).
    ELECTRO_DEVICE(16), ELECTRO_JAM(12),
    // Matter Assembly, the engineer (assembly/MatterAssemblyService, drawn by AssemblyArt; shapes in AssemblyGeometry):
    // a panel snapping together cell by cell (origin its base cell, target base + facing, scale its shape flags, bound
    // to the builder); a Skywalk plate; a Launch Pad held (re-sent) and placed; a throw off a pad (bound to who flew);
    // a Kaleidoscope's mirrors; one step of a Shard in flight (scale its brightness); a ricochet (target the face's
    // normal); Matter flying home (scale how many, bound to the owner).
    MATTER_PLATE(14), MATTER_LAUNCH(16), MATTER_KALEIDO(140),
    MATTER_SHARD(4), MATTER_BOUNCE(10), MATTER_RETURN(24),
    // Matter Assembly's actives added December 2026 (assembly/FelledSpan, RoundTrip, Breakaway; beats in AssemblyGeometry).
    // SPAN: Felled Span's wall from blueprint to landing (origin its base cell's foot, target a step along the way it
    // falls, scale its rows, under 1 when it was called off; bound to the builder). DISC: one server step of Round Trip's
    // disc (scale 1 out, 2 flying home). BRACE: Breakaway's plates on the body they guard (bound to it, origin the
    // builder's hand at the cast; re-sent each second and when one breaks; seed bits 0-3 the plates on, from bit 4 the
    // ticks since the cast).
    MATTER_SPAN(com.jayptucker.heroesevolved.assembly.AssemblyGeometry.SPAN_LAND + 16), MATTER_DISC(4), MATTER_BRACE(26),
    // The Living Seal (endgame/SealFight, drawn by SealArt; numbers in SealGeometry): a warning on the ground or in the
    // air (seed: the move, bit 5 the landing flash, the ticks its fill runs from bit 6; scale a radius); an aimed power
    // reaching a knot or dragging it down, and Riftbrand's thread (origin the hand or the branded, target the lock; seed
    // the role and bit 5 strong); a knot or its stance cracking (seed 0..16 how far; scale 2 a knot breaking, 3 a tower
    // crystal); the Seal shattering off its chest (scale 1 a phase, 2 a backfire, 3 the star cracking); a fighter a power
    // carried out of The Unmaking (bound to them; seed the role).
    END_SEAL_WARNING(130), END_SEAL_KEY(18), END_SEAL_CRACK(16), END_SEAL_SHATTER(46), END_SEAL_SPARED(22),
    // Telekinesis, the far hand (telekinesis/, drawn by KineticArt; numbers in KineticGeometry). What the hands are holding is FarHandsPayload's; these are
    // what one does once. The seed is the caster's id. SEND: the force leaving their own hand (origin that, target where it's going). SHOVE: the palm driven
    // along the aim. THROW: the hand that lets go (origin where, target along it, scale the size; bound to what's thrown). IMPACT: something striking
    // something (origin the contact, target contact + the struck face's normal, scale its size). SHOT: a finger and thumb round a caught shot (bound,
    // re-sent). RETURN: one sent back (origin the shot, target along its way). PIN: a palm on a body (bound; target along the press; re-sent). ROUND_UP:
    // two hands cupping foes together (origin the centre, scale the radius; re-sent). POP: a palm under somebody, or (2) over them (bound). STEP: their own
    // hand throwing them (bound; target along it). LEVITATE: a palm under both feet (bound, re-sent). CUSHION: one under somebody falling (bound). SKYFALL:
    // the haul, the hang and the drop (bound to the body; origin the drop point, scale the radius). GATHER: a hand taking a friend home (bound).
    KINETIC_SEND(8), KINETIC_SHOVE(16), KINETIC_THROW(16), KINETIC_IMPACT(14), KINETIC_SHOT(14), KINETIC_RETURN(10), KINETIC_PIN(14),
    KINETIC_ROUND_UP(14), KINETIC_POP(12), KINETIC_STEP(14), KINETIC_LEVITATE(14), KINETIC_CUSHION(18), KINETIC_SKYFALL(56), KINETIC_GATHER(34),
    // FLICK: one finger against a thumb, and off (origin the hand, target the struck point; scale the ticks it takes to get there). HAUL: the hand on a wall
    // or a foe, and the rope from it to theirs (origin the grip, target grip + the face's normal; bound to the foe, else to the caster; re-sent; scale 2 the
    // let-go).
    KINETIC_FLICK(18), KINETIC_HAUL(14),
    // Cryokinesis in one art class (CryoArt). FX: what the older short CRYO_* effects draw now, started on the client
    // (client/effects/CryoEffects) with the effect's ordinal in the seed's high bits. ZERO: Absolute Zero round its caster
    // (bound to them, scale the radius): the cold gathering for the channel, then the freezing wave. EMBER: one foe's
    // warmth drawn out along a thread to the caster's palms while frost creeps over it (bound to the foe, seed the caster).
    CRYO_FX(30), CRYO_ZERO(64), CRYO_EMBER(34),
    // Cryokinesis's actives added December 2026 (cryo/FrostWheel, FloeStep). WHEEL_FORGE: the wheel forged
    // on the palm (bound to the caster, the throw's seed). WHEEL: one tick of the thrown wheel (origin and target the
    // segment it crossed, bound to the caster, the throw's seed); its scale says what: 1 out, 2 home, 3 the catch, 4 it
    // breaking up, 5 a cut (origin the struck face, target along the wheel's way). FLOE: a floe stepped off (origin where
    // it formed, target along the throw, scale the step's number).
    CRYO_WHEEL_FORGE(14), CRYO_WHEEL(18), CRYO_FLOE(22),
    // Regeneration in one art class (RegenArt). FX: what the older short REGEN_* effects draw now, started on the client
    // (client/effects/RegenerationEffects) with the effect's ordinal in the seed's high bits. STAND: Last One Standing
    // round Claire (bound, re-sent while it lasts). TAUNT: a cord of blood from a foe she has drawn to her (bound to the
    // foe, seed her id, re-sent). RELEASE: the banked wounds let go (origin her feet, scale the radius).
    REGEN_FX(32), REGEN_STAND(14), REGEN_TAUNT(14),
    // Regeneration's actives added December 2026 (regeneration/InHarmsWay, NoHoldingBack, PassItOn). COVER: In Harm's Way's
    // tether from Claire to the friend she covers (bound to the friend, seed her id, scale the leash; re-sent every second;
    // the first also draws her leap, origin where she stood and target where she lands). TAKEN: a blow meant for them drawn
    // into her (origin their middle, target her chest, bound to her; seed their id, scale the wound). SHATTER: No Holding
    // Back's blow, origin her fist and target the struck face (bound to the foe; seed her id, scale its height). PASS: one
    // run of Pass It On's blood (bound to whoever it runs to; scale its travel in ticks; seed her id × 8 + the run's
    // number, 0 leaving her hand).
    REGEN_COVER(24), REGEN_TAKEN(16),
    // The signatures run by expansion/Signatures, each drawn by its power's own art class. EARTH_EPICENTER: the faults,
    // the heave and the drop (origin the centre). FLIGHT_MICROBURST: the lid, the column, the outflow (origin the ground,
    // target the lid). TELEPATHY_STRINGS / SNIP: a marionette's cross over a strung foe, and the strings cut (bound to the
    // puppet, the telepath's id in the seed). RAD_STAR_CHARGE / STAR / STAR_BLAST: the core grown in cupped hands (bound),
    // the thrown core (re-sent every other tick) and its blast (origin where it went off, target the ground under it).
    // SONIC_STANDING / STANDING_BREAK: the column of sound (re-sent each beat, the beat in the seed) and its breaking.
    // SPEED_ROUND / ROUND_HIT: one hop of a Lightning Round (seed the hop) and a strike. FORCE_BASTION / BASTION_BURST: the dome
    // (re-sent each second; seed 0 raises it) and its burst. DENSITY_ARMOR / ARMOR_BURST: the ground answering Mountain Armor
    // (bound; the scale is the ticks until it closes) and its plates blasting off. MIMIC_CHORUS / VOICE: the ring of voices (bound; voices packed in
    // the seed) and one voice's bolt (the power's index in the scale). MATTER_BALLISTA / TURRET: the ballista folding
    // together and one beat of it (seed 1 fires). HYDRO_LEVIATHAN_RISE / STRIKE / DIVE: the water serpent (origin the
    // pool; a strike's target is the spot, its index the seed). AMP_OVERDRIVE / DISCHARGE: a linked body held open (bound,
    // the amplifier's id in the seed) and one fork of the overflow.
    EARTH_EPICENTER(54), FLIGHT_MICROBURST(50), TELEPATHY_STRINGS(12), TELEPATHY_SNIP(14),
    RAD_STAR_CHARGE(32), RAD_STAR(3), RAD_STAR_BLAST(34), SONIC_STANDING(22), SONIC_STANDING_BREAK(26),
    SPEED_ROUND(10), SPEED_ROUND_HIT(8), FORCE_BASTION(22), FORCE_BASTION_BURST(24), DENSITY_ARMOR(28), DENSITY_ARMOR_BURST(26),
    MIMIC_CHORUS(22), MIMIC_VOICE(12), MATTER_BALLISTA(26), MATTER_TURRET(26),
    HYDRO_LEVIATHAN_RISE(12), HYDRO_LEVIATHAN_STRIKE(18), HYDRO_LEVIATHAN_DIVE(12), AMP_OVERDRIVE(22), AMP_DISCHARGE(12),
    // The class Ultimates (combat/Ultimates). ULT_HIDE: the body it is bound to is not drawn (re-sent every 8 ticks while
    // hidden); ULT_SHOW ends that at once. ULT_CUT: an Ultimate cut short; every Ultimate piece bound to the same body
    // stops drawing at once.
    ULT_HIDE(12), ULT_SHOW(2), ULT_CUT(2),
    // Superspeed. SPEED_ULT_WORLD: Around the World, the whole sequence (bound to the speedster, the foe's id in the
    // seed; origin where it began, target the foe). SPEED_ULT_HEART: Between Heartbeats held (re-sent each second, the
    // second in the seed) and SPEED_ULT_DODGE one sidestep's afterimage (origin where it stood, target where it went).
    // SPEED_ULT_RESCUE: Rescue Run's route (origin the speedster, target one friend, seed the friend's order).
    SPEED_ULT_WORLD(140), SPEED_ULT_HEART(24), SPEED_ULT_DODGE(14), SPEED_ULT_RESCUE(40),
    // Superspeed's tree actives (speed/SpeedActives). SPEED_DELIVERY: Special Delivery's carry (origin where the foe was
    // seized, target where it was dropped, scale its height; seed 1 if a wall ended the run). SPEED_TAG: one of Delayed
    // Reaction's marks (bound to the foe; origin its feet then, target the struck point; scale its height, seed the
    // strike's count on it), gone when SPEED_TAG_LAND (bound to it; origin its centre, target where the blows came from;
    // seed how many) lands them. SPEED_WATCH: Close Call's ring (bound to the ward, re-sent each second; origin the
    // speedster, seed 0 the first sending to a friend, which draws a lane from them), gone when SPEED_CLOSE_CALL (bound
    // to the ward; origin where it stood, target where it was pulled, scale its height, seed the threat's yaw in degrees).
    SPEED_DELIVERY(26), SPEED_TAG(40), SPEED_TAG_LAND(16), SPEED_WATCH(26), SPEED_CLOSE_CALL(20),
    // Pyrokinesis. PYRO_ULT_SUN: Rising Sun, the whole sequence (bound to the firebender, the foe's id in the seed; target
    // the foe). PYRO_ULT_FLAME: Living Flame held (re-sent each second, the second in the seed); PYRO_ULT_FLARE a jet at an
    // attacker (seed 0) or a shot burned up (seed 1); PYRO_ULT_NOVA its end (scale the radius). PYRO_ULT_BONFIRE: Bonfire
    // Vigil (re-sent each second; scale its reach); PYRO_ULT_COCOON a friend wrapped in flame (bound; scale their height).
    PYRO_ULT_SUN(120), PYRO_ULT_FLAME(24), PYRO_ULT_FLARE(12), PYRO_ULT_NOVA(26), PYRO_ULT_BONFIRE(24), PYRO_ULT_COCOON(30),
    // Electrokinesis. ELECTRO_ULT_STORM: Thunderhead, the whole sequence (bound to the caster, the foe's id in the seed).
    // ELECTRO_ULT_ARC: one fork from origin to target (scale its width). ELECTRO_ULT_SHELL: Storm Shell held (re-sent each
    // second, the second in the seed, -1 its discharge; scale its radius). ELECTRO_ULT_PULSE: Restart's line to one friend
    // (bound to them; scale their height; seed their order).
    ELECTRO_ULT_STORM(120), ELECTRO_ULT_ARC(10), ELECTRO_ULT_SHELL(24), ELECTRO_ULT_PULSE(60),
    // Hydrokinesis. HYDRO_ULT_BARREL: Riptide Barrel (bound to the caster, the foe's id in the seed). HYDRO_ULT_CITADEL:
    // Tidal Citadel (re-sent each second; -1 its fall; scale its radius) and HYDRO_ULT_SPLASH a shot swallowed.
    // HYDRO_ULT_MONSOON: the rain (re-sent each second; scale its radius); HYDRO_ULT_SPRING a spring under a friend (bound).
    HYDRO_ULT_BARREL(120), HYDRO_ULT_CITADEL(24), HYDRO_ULT_SPLASH(10), HYDRO_ULT_MONSOON(24), HYDRO_ULT_SPRING(24),
    // Cryokinesis. CRYO_ULT_GLACIER: Glacier Fall (bound to the caster, the foe's id in the seed, scale the foe's height).
    // CRYO_ULT_CITADEL: Winter Citadel's walls (re-sent each second; -1 the burst; scale the ring's radius) and
    // CRYO_ULT_SHARD a shot shattering on them. CRYO_ULT_SNOW: Hibernation's snow (re-sent each second; scale its radius),
    // CRYO_ULT_ARMOUR frost armour on a friend and CRYO_ULT_COCOON a friend's crystal cocoon (both bound; scale their height).
    CRYO_ULT_GLACIER(110), CRYO_ULT_CITADEL(24), CRYO_ULT_SHARD(12), CRYO_ULT_SNOW(24), CRYO_ULT_ARMOUR(40), CRYO_ULT_COCOON(50),
    // Flight. FLIGHT_ULT_SKY: Stratosphere (bound to the flyer, the foe's id in the seed, scale the climb's height).
    // FLIGHT_ULT_EYE: Eye of the Storm (re-sent each second, -1 the break; scale its radius). FLIGHT_ULT_WINGS: Airlift's
    // wings on a friend (bound; re-sent every three seconds; scale their height).
    FLIGHT_ULT_SKY(160), FLIGHT_ULT_EYE(24), FLIGHT_ULT_WINGS(64),
    // Sonic Resonance. SONIC_ULT_FINAL: Final Movement (bound to her, the foe's id in the seed, scale its height).
    // SONIC_ULT_DEAD: Dead Air (re-sent each second, -1 the break; scale its radius); SONIC_ULT_HUSHED a shot dying in it.
    // SONIC_ULT_ANTHEM: the Anthem's stave (bound; re-sent each second; scale its reach).
    SONIC_ULT_FINAL(120), SONIC_ULT_DEAD(24), SONIC_ULT_HUSHED(12), SONIC_ULT_ANTHEM(24),
    // Telepathy. TELE_ULT_MIND: Mindbreak (bound to the telepath, the foe's id in the seed, scale its height); TELE_ULT_FEARS
    // one of the thoughts they've taken, going in (bound to the foe; ThoughtArt; scale its kind and 1). TELE_ULT_DOUBLES: Not
    // Here, the body hidden (bound to the telepath; BodyCopies); TELE_ULT_POP where they were. TELE_ULT_LINK: One Mind on a friend (bound; re-sent every three seconds).
    TELE_ULT_MIND(120), TELE_ULT_FEARS(80), TELE_ULT_DOUBLES(200), TELE_ULT_POP(16), TELE_ULT_LINK(64),
    // Telekinesis. KINETIC_ULT_WRECK: Wrecking Hand (bound to the caster, the foe's id in the seed, scale its height).
    // KINETIC_ULT_STOP: Stop Everything's raised hand (bound; re-sent each second; scale the reach); KINETIC_ULT_HELD a shot
    // held still (bound to the shot). KINETIC_ULT_CRADLE: the cupped hands (re-sent each second; scale the radius);
    // KINETIC_SWAT_ULT a foe batted back out of it (origin the foe, target the middle).
    KINETIC_ULT_WRECK(120), KINETIC_ULT_STOP(24), KINETIC_ULT_HELD(200), KINETIC_ULT_CRADLE(24), KINETIC_SWAT_ULT(12),
    // Space-Time. TIME_ULT_STOPPED: Ten Past Ten (bound to the caster, the foe's id in the seed, scale its height);
    // TIME_ULT_COPIES the caster frozen at every step (bound to the caster; BodyCopies). TIME_ULT_MARK: Second Chance's mark
    // (re-sent each second) and TIME_ULT_REWIND the rewind back to it (seed 0) or the hours given back (seed 1).
    // TIME_ULT_HOURS: Borrowed Hours on a friend (seed 0) or a foe (seed 1) (bound; re-sent every three seconds).
    TIME_ULT_STOPPED(110), TIME_ULT_COPIES(110), TIME_ULT_MARK(24), TIME_ULT_REWIND(30), TIME_ULT_HOURS(64),
    // Regeneration. REGEN_ULT_BRAWL: Can't Stop Me (bound to her, the foe's id in the seed, scale its height).
    // REGEN_ULT_UNDYING: Unkillable (bound; re-sent each second; -1 the burst). REGEN_ULT_BLOOD: Lifeblood to one friend
    // (bound to them, her id in the seed, scale their height); REGEN_ULT_SAVED a friend held at their last heart (bound).
    REGEN_ULT_BRAWL(110), REGEN_ULT_UNDYING(24), REGEN_ULT_BLOOD(64), REGEN_ULT_SAVED(30),
    // Invisibility. FORCE_ULT_BOX: Crush Box (bound to her, the foe's id in the seed, scale its height). FORCE_ULT_AEGIS:
    // Aegis (bound; re-sent each second; -1 the shedding). FORCE_ULT_BUBBLE: a friend's Vanishing Act bubble (bound).
    FORCE_ULT_BOX(110), FORCE_ULT_AEGIS(24), FORCE_ULT_BUBBLE(64),
    // Empathic Mimicry. MIMIC_ULT_ALL: Everything at Once (bound to him, the foe's id in the seed, scale its height), its
    // voices in MIMIC_ULT_VOICES (bound to him, packed in the seed like a Chorus; draws nothing). MIMIC_ULT_GIFT: a gift to
    // a friend (bound to them, his id in the seed, the power's index in the scale).
    MIMIC_ULT_ALL(120), MIMIC_ULT_VOICES(120), MIMIC_ULT_GIFT(40),
    // Matter Assembly. MATTER_ULT_DESIGN: Grand Design (bound to her, the foe's id in the seed, scale its height).
    // MATTER_ULT_CITADEL: the Citadel's panels (bound; re-sent each second; -1 coming apart; scale the radius).
    // MATTER_ULT_HOSPITAL: the Field Hospital (re-sent each second, bound to her for the fragments' source; -1 coming apart).
    MATTER_ULT_DESIGN(120), MATTER_ULT_CITADEL(24), MATTER_ULT_HOSPITAL(24),
    // Vibe. VIBE_ULT_DROP: Dimension Drop (bound to him, the foe's id in the seed). VIBE_ULT_GHOST: Between Worlds, the body
    // as a blue ghost (bound; re-sent each second; BodyCopies). VIBE_ULT_PASS: a breach pair (origin in, target out).
    // VIBE_ULT_HARBOR: Safe Harbor's breach overhead (re-sent each second; scale its radius).
    VIBE_ULT_DROP(120), VIBE_ULT_GHOST(24), VIBE_ULT_PASS(16), VIBE_ULT_HARBOR(24),
    // Power Amplification. AMP_ULT_FEEDBACK: Feedback Loop (bound to him, the foe's id in the seed, scale its height).
    // AMP_ULT_ARMOR: Red Armor (bound; re-sent each second; scale his height). AMP_ULT_LINK: Everyone, Now on a friend
    // (bound to them, his id in the seed; re-sent every three seconds).
    AMP_ULT_FEEDBACK(110), AMP_ULT_ARMOR(24), AMP_ULT_LINK(64),
    // Shapeshifting. SHIFT_ULT_APEX: Apex Predator (bound to the shifter, the foe's id in the seed, scale its height).
    // SHIFT_ULT_FORTRESS: Living Fortress's plates (bound; re-sent each second; -1 the plates bursting off).
    SHIFT_ULT_APEX(110), SHIFT_ULT_FORTRESS(24),
    // Geokinesis. EARTH_ULT_EMBRACE: Earth's Embrace (bound to her, the foe's id in the seed, scale its height); its rock's
    // block in EARTH_ULT_ROCK (bound to her, the block id in the seed; draws nothing). EARTH_ULT_FORTRESS: Stone Fortress's
    // slabs and EARTH_ULT_HALL: Mountain Hall's dome (re-sent each second; the block id in the seed's low 24 bits, the second
    // in its top byte, 255 the end; scale the radius). EARTH_ULT_CHIP: a shot breaking on rock (the block id in the seed).
    EARTH_ULT_EMBRACE(120), EARTH_ULT_ROCK(120), EARTH_ULT_FORTRESS(24), EARTH_ULT_HALL(24), EARTH_ULT_CHIP(12),
    // Induced Radioactivity. RAD_PULSE, RAD_DOSE, RAD_CHAIN, RAD_FALLOUT: the older short effects as shapes (a pulse of
    // heat, a dose settling on a body, sickness jumping, ash falling; the scale their size). RAD_ULT_POINT: Point of No
    // Return (bound to him, the foe's id in the seed). RAD_ULT_LEAD: Lead Heart's dome (bound; re-sent each second; -1 the
    // panels blown out; scale its radius). RAD_ULT_HEARTH: the Cherenkov Hearth (re-sent each second; scale its reach).
    RAD_PULSE(16), RAD_DOSE(16), RAD_CHAIN(18), RAD_FALLOUT(60), RAD_ULT_POINT(120), RAD_ULT_LEAD(24), RAD_ULT_HEARTH(24),
    // Induced Radioactivity's actives added December 2026 (radiation/Blowback, FuelRod, Quarantine; numbers in
    // RadiationGeometry). RAD_BLOWBACK: the blast from both palms (bound to the caster; origin the palms, target the end of
    // its reach, scale how many it struck). RAD_ROD: the rod drawn from the chest and thrown (bound to the thrower; origin
    // the hand, target where it sticks, scale its flight in ticks, the Core it carries in the seed). RAD_ROD_HELD: the rod
    // radiating where it stuck (re-sent; bound to the foe it is in, if any; target a step along its axis, scale its reach).
    // RAD_ROD_HOME: the rod flying home (bound to the thrower; origin where it was, scale the ticks home, the Core in the
    // seed). RAD_QUARANTINE_MARK: the warning ring, filling over the windup (scale its radius). RAD_QUARANTINE: the fence
    // (re-sent each second, the second in the seed; target its top, scale its radius). RAD_QUARANTINE_HIT: a foe thrown
    // back off it (origin the spot on the fence, target a step outward, scale the foe's height).
    RAD_BLOWBACK(14), RAD_ROD(16), RAD_ROD_HELD(12), RAD_ROD_HOME(12), RAD_QUARANTINE_MARK(16), RAD_QUARANTINE(24),
    RAD_QUARANTINE_HIT(10),
    // Empathic Mimicry's own skills (mimicry/MimicSkills; MimicArt), all bound to the empath unless said. MIMIC_LASH:
    // Borrowed Strike (origin the hand, target the foe, the foe's id in the seed, scale the channelled power's index).
    // MIMIC_SURGE: Empathic Surge's heartbeat (seed 0, scale its reach) and a thread to each friend (bound to the friend,
    // origin the empath's heart, LINK in the seed). MIMIC_CALM: Calm's settling ring (seed 0, scale its reach) and a mote
    // of a lifted effect (origin where it rose, target the heart, LINK | its colour in the seed, scale its order).
    // MIMIC_ABSORB: Absorb Pain (origin the friend's chest, target the heart, the effect's colour in the seed or -1, scale
    // its order). MIMIC_SENSE: Sense Powers' heartbeat going out (seed 0, scale its reach) and, sent only to the empath, a
    // person found (bound to them, LINK | their power's index). MIMIC_OVERCHARGE: rings closing on both hands (scale the
    // channelled power's index).
    MIMIC_LASH(18), MIMIC_SURGE(30), MIMIC_CALM(34), MIMIC_ABSORB(30), MIMIC_SENSE(44), MIMIC_OVERCHARGE(20),
    // HYDRO_POUR: a water bucket poured into a hydrokinetic's reservoir (bound to them): water spills from the main hand,
    // arcs down into the waist and closes round it as a ring, joining the water they carry (HydroService.pour).
    HYDRO_POUR(14),
    // Geokinesis's awakening (December 2026; EarthArt, EarthGeometry). EARTH_AWAKEN: alone, rocks tear up round the
    // bender, hover in a ring and fly out all at once (origin the feet, the block in the seed, scale the reach).
    // EARTH_AWAKEN_SHELL: for an ally, a shell of rock closes round them, holds, leaks jade light and bursts (bound to
    // them, the block in the seed, scale its radius).
    EARTH_AWAKEN(32), EARTH_AWAKEN_SHELL(116),
    // Coats and conjured armour (conjure/; ConjureArt), the element's ordinal in the seed's low byte. CONJURE_COAT: the
    // element drawn from the free hand onto the held tool (origin the free hand, target the tool hand, bound to the
    // caster). CONJURE_STRIKE: a coated blow landing, or a coat let go (origin the point, target toward the eye; scale
    // its size). CONJURE_FORM: armour fragments leaving the hand for each piece's place, landing on ConjureGeometry's
    // schedule (bound to the wearer; the pieces' mask in the seed's second byte; bit 16 a single piece growing back,
    // landing at tick 4). CONJURE_BREAK: a piece falling away (the piece's index in the second byte; scale 1.4 broken).
    CONJURE_COAT(16), CONJURE_STRIKE(12), CONJURE_FORM(26), CONJURE_BREAK(28),
    // A blow landing on a meteor in the sky (meteor/Meteors.struck; MeteorArt): a flash on the struck face, a ring on its
    // plane and chips of crust thrown off it (origin the point struck, target the rock's middle; scale the rock's radius;
    // the seed's low byte how hard, 0..255 of a tenth of its health).
    METEOR_HIT(16),
    // What powers do to a meteor beyond their blows (meteor/; MeteorAnswerArt). METEOR_QUENCH: thermal shock, cold on
    // white-hot rock (origin the rock's middle, target the point struck; scale the rock's radius). METEOR_BRACE: the ground
    // locking under a quake user and out to the landing (bound to them; origin their feet, target the landing; scale the
    // blast). METEOR_STRIKE: an Offense Super played on a meteor (bound to the caster; origin where they stood, target the
    // rock's middle; scale its radius; the seed its look, MeteorStrikes.Look), on MeteorGeometry.strike's timeline.
    METEOR_QUENCH(36), METEOR_BRACE(40), METEOR_STRIKE(130),
    // A renegade's siege (gifted/Renegades; GiftArt, on SiegeGeometry's clock). GIFT_MARK: a ring of thorns closing on the
    // villager it marked, and its line to them (bound to the villager; origin their feet, target the renegade; the seed the
    // renegade's entity id; scale the power's colour times two plus how far it has closed, 1 closed), re-sent every
    // MARK_EVERY ticks so the copies overlap. GIFT_MARK_BROKEN: the ring breaking as they are saved (origin their feet,
    // target whoever saved them; scale the power's colour). GIFT_RETURN: a renegade brought back, the crown shattering,
    // gold climbing it and the flash the body changes under at RETURN_TICKS (origin its feet; scale the power's colour).
    GIFT_MARK(12), GIFT_MARK_BROKEN(18), GIFT_RETURN(44),
    // The blackout at totality (events/Blackout; BlackoutArt, on BlackoutGeometry's clock). BLACKOUT_RISE: the ground
    // cracking open for RISE_TICKS before something climbs out, then closing behind it (origin the spot; the seed its
    // cracks). BLACKOUT_SINK: one of the dark's things sinking back as the light returns (origin its feet; scale its
    // width). BLACKOUT_SURGE: a power coming back with the sun (bound to the player; origin their feet).
    BLACKOUT_RISE(52), BLACKOUT_SINK(24), BLACKOUT_SURGE(40),
    // Breaking the sound barrier (flight/SoundBarrier; FlightArt.barrier). Bound to the flyer, whose vapour cone flashes
    // for its first ticks; origin where it broke (the body's middle), target one block along the travel; scale the speed
    // in blocks a tick. The ring opens on the plane across the travel, where it broke.
    FLIGHT_BARRIER(32),
    // Space-Time's The Other You (time/SecondSelf; TimeArt, on SecondSelf's and TimeMotion's ticks). TIME_SPLIT: the seam
    // down your middle while the hand presses in, torn open sideways as the other self slides out to where it stands
    // (bound to you; origin your feet, target its feet). TIME_OTHER: the small clock over the other self's head, seen only
    // by you, its gold running out (bound to it; scale the share of its minute left), re-sent every second.
    TIME_SPLIT(30), TIME_OTHER(24),
    // Power Absorption (absorption/; AbsorbArt, on AbsorbGeometry's ticks). Colours: the seed's low 24 bits are the
    // taken power's colour (MimicColors.color), or -1 for none (the absorber's own crimson). ABSORB_THREAD: the draw, a
    // hand of light closed round something in their chest and a braided thread to your heart (origin their chest,
    // target your heart, bound to you; scale how far the draw has gone, 0 to 1; re-sent each second). ABSORB_TAKEN: the
    // power arriving in your heart, rings closing, a bloom and veins (bound to you; origin your heart). ABSORB_RETURN: a
    // held power leaving your heart for home (bound to you; origin the heart, target where it flies). ABSORB_SENSE: the
    // tap's heartbeat going out (bound to you; origin the heart, target the feet, scale the reach, seed 0) and, sent
    // only to you, a person found (bound to them; origin your feet, target their chest, FOUND | their colour).
    // ABSORB_GRIP: Heart Grip, a hand shaped round the foe's heart that closes on GRIP_LAND (bound to the foe; origin its
    // chest, target your hand). ABSORB_SIPHON: one bead from a foe to your heart over BEAD_TRAVEL (bound to you; origin
    // its chest). ABSORB_HURL: Unleash, the held power thrown (origin the hand, target the foe's chest, bound to the foe;
    // scale the ticks it flies). ABSORB_SHED: Cast Off's ring filling, then the burst (bound to you; origin the feet;
    // scale the reach). ABSORB_BREATH: Stolen Breath round you (bound to you; origin the feet; scale the reach).
    // ABSORB_WISP: a breath leaving a foe for your mouth over BREATH_ARRIVE (bound to you; origin its chest).
    // ABSORB_PRESS: Nullify's palm on the foe's chest and the ring closing on its power (bound to the foe; origin its
    // chest, target your hand). ABSORB_AWAKEN: a thread torn from a threat into the heart as the power wakes (bound to you;
    // origin its chest). ABSORB_STRINGS: Heartstrings, one string from your heart into a foe (bound to you, the foe's id
    // in the seed; origin its chest, target your heart; re-sent every Heartstrings.RESEND ticks; scale 2 the first time,
    // when it shoots out, 1 when a bead comes home along it, .5 otherwise). ABSORB_TEAR: that string torn out (scale 1)
    // or snapped (scale .5), bound and seeded the same.
    ABSORB_THREAD(30), ABSORB_TAKEN(24), ABSORB_RETURN(28), ABSORB_SENSE(44), ABSORB_GRIP(18), ABSORB_SIPHON(14),
    ABSORB_HURL(40), ABSORB_SHED(24), ABSORB_BREATH(26), ABSORB_WISP(16), ABSORB_PRESS(24), ABSORB_AWAKEN(32),
    ABSORB_STRINGS(12), ABSORB_TEAR(20),
    // Power Absorption's Ultimates (absorption/AbsorptionUltimates).
    // ABSORB_ULT_HOLLOW: Hollow Out (bound to you, the foe's id in the seed, scale its height). ABSORB_ULT_DRINK: Take
    // Everything's dark corona (bound to you; re-sent each second; scale how full it is, 0 to 1). ABSORB_ULT_BURST: what
    // it drank let out (bound to you; origin the feet; scale the reach). ABSORB_ULT_TRANSFUSION: a friend's ills drawn out
    // and warmth sent back (bound to the friend; origin your heart, target their chest).
    ABSORB_ULT_HOLLOW(120), ABSORB_ULT_DRINK(24), ABSORB_ULT_BURST(22), ABSORB_ULT_TRANSFUSION(40),
    // "Too fast" (story/sylar/SylarDrain): the gear rings round the held player coming apart, tooth by tooth, and flying
    // to his hand on SylarGrip's schedule (bound to the held player; origin their chest, target his hand; seed the
    // power's colour). Its life is SylarGrip.DRAIN, so the drop lands as the last tooth seats.
    SYLAR_DRAIN(com.jayptucker.heroesevolved.story.sylar.SylarGrip.DRAIN),
    // Helixite and the Eclipse (helix/EclipseCharging), drawn by HelixArt. HELIX_CORONA: the corona pouring down a column
    // into a Block of Helixite under the open sky (re-sent each second while it soaks; origin the block's top, scale
    // how far it has soaked, 0 to 1). HELIX_ECLIPSED: the moment it turns, its seams snapping white-gold.
    // HELIX_BEAM: the Sky Shield's shot at a meteor, origin the lens, target the meteor (scale 1.5 for a great meteor).
    HELIX_CORONA(24), HELIX_ECLIPSED(30), HELIX_BEAM(14),
    // The Eclipse armour (helix/EclipseArmour), drawn by HelixArt, all bound to the wearer; the seed is the piece's slot
    // (0 helm .. 3 sabatons) plus 4 times where the light comes from (0 the eclipsed sun, 1 a Corona Cell, 2 lightning).
    // ECLIPSE_THREAD: a thread of corona light from its source into that piece's seams (re-sent each second while it
    // fills; scale how full the piece is). ECLIPSE_LIT: the piece's seams catching all at once. ECLIPSE_SOAK: a blow
    // the charge took (origin the chest, target where it came from; scale by how much it took).
    ECLIPSE_THREAD(24), ECLIPSE_LIT(30), ECLIPSE_SOAK(14),
    // The last light (combat/BossLives.lastLight, Trello #257), drawn by LastLightArt: a fighter's power going off in them
    // on their last life against a boss. Origin their feet, scale the radius; bound to nobody (they are gone into the
    // Asylum a tick later and the light stays where they stood).
    LAST_LIGHT(70),
    // Power combos (combat/PowerCombos, one class each in combo/), each half drawn in its own power's art, on the
    // combo class's beats. Origin the foe's feet, scale its height, seed its entity id; a ULT_CUT bound to the same body
    // stops any of them (a combo cut short).
    // Thousand Thunders: THUNDER_FOLD (TimeArt, bound to the time-bender) the folds of space round the foe;
    // THUNDER_BOLTS (bound to the electrokinetic) its copies (BodyCopies) and their bolts (ElectroArt). Target the
    // electrokinetic's feet, which places the copies (ThousandThunders.spot).
    COMBO_THUNDER_FOLD(com.jayptucker.heroesevolved.combo.ThousandThunders.TICKS),
    COMBO_THUNDER_BOLTS(com.jayptucker.heroesevolved.combo.ThousandThunders.TICKS),
    // Live Water: WATER_SPHERE (HydroArt, bound to the waterbender; target the electrokinetic's feet) the ropes and the
    // sphere; WATER_BOLT (ElectroArt, bound to the electrokinetic; target the waterbender's feet) the lance and the
    // charged water; WATER_CHAIN (ElectroArt, unbound) one hop of the current, origin one foe's waist, target the next's.
    COMBO_WATER_SPHERE(com.jayptucker.heroesevolved.combo.LiveWater.TICKS),
    COMBO_WATER_BOLT(com.jayptucker.heroesevolved.combo.LiveWater.TICKS), COMBO_WATER_CHAIN(14),
    // Thermal Shock: THERMAL_FROST (CryoArt, bound to the cryokinetic) the climbing frost, the prism and its shards;
    // THERMAL_FIRE (PyroArt, bound to the pyrokinetic) the gathered fire, the jet and the steam. Target the partner's feet.
    COMBO_THERMAL_FROST(com.jayptucker.heroesevolved.combo.ThermalShock.TICKS),
    COMBO_THERMAL_FIRE(com.jayptucker.heroesevolved.combo.ThermalShock.TICKS),
    // Comet: target the landing; scale + Comet.UNHELD for a boss (only a ball of fire flies). COMET_LIFT (KineticArt,
    // bound to the telekinetic) the far hand; COMET_FIRE (PyroArt, bound to the pyrokinetic) the fire thrown up, the
    // burning, the tail and the ring where it lands; COMET_BODY (BodyCopies, bound to the foe) the foe drawn on the path.
    COMBO_COMET_LIFT(com.jayptucker.heroesevolved.combo.Comet.TICKS),
    COMBO_COMET_FIRE(com.jayptucker.heroesevolved.combo.Comet.TICKS),
    COMBO_COMET_BODY(com.jayptucker.heroesevolved.combo.Comet.LAND + 1),
    // Ice Age: ICEAGE_CLOCK (TimeArt, bound to the time-bender) the racing clock, the hurried time and the snap back;
    // ICEAGE_GLACIER (CryoArt, bound to the cryokinetic) the frost, the glacier's layers and its shattering.
    COMBO_ICEAGE_CLOCK(com.jayptucker.heroesevolved.combo.IceAge.TICKS),
    COMBO_ICEAGE_GLACIER(com.jayptucker.heroesevolved.combo.IceAge.TICKS),
    // Ice Storm: STORM_HAIL (CryoArt, bound to the cryokinetic) the cold thrown up, the cloud and the hail; STORM_BOLTS
    // (ElectroArt, bound to the electrokinetic) the charge, the leader into the cloud, its flicker and the bolts down.
    COMBO_STORM_HAIL(com.jayptucker.heroesevolved.combo.IceStorm.TICKS),
    COMBO_STORM_BOLTS(com.jayptucker.heroesevolved.combo.IceStorm.TICKS),
    // Snowslide (id avalanche): AVALANCHE_BREACH (VibeArt, bound to Vibe) the breach in the sky onto a far snowfield; AVALANCHE_SNOW
    // (CryoArt, bound to the cryokinetic) the frost into it, the torrent and the burial.
    COMBO_AVALANCHE_BREACH(com.jayptucker.heroesevolved.combo.Snowslide.TICKS),
    COMBO_AVALANCHE_SNOW(com.jayptucker.heroesevolved.combo.Snowslide.TICKS),
    // Elsewhen: target where Vibe stood as it began (Elsewhen.spot). ELSEWHEN_BREACHES (VibeArt, bound to Vibe) the
    // breaches round the foe; ELSEWHEN_CLOCKS (TimeArt, bound to the time-bender) a clock in each mouth and the trails;
    // ELSEWHEN_SELVES (BodyCopies, bound to the foe) its past selves on Elsewhen.self's path.
    COMBO_ELSEWHEN_BREACHES(com.jayptucker.heroesevolved.combo.Elsewhen.TICKS),
    COMBO_ELSEWHEN_CLOCKS(com.jayptucker.heroesevolved.combo.Elsewhen.TICKS),
    COMBO_ELSEWHEN_SELVES(com.jayptucker.heroesevolved.combo.Elsewhen.LAND + 1),
    // Stormgate: STORMGATE_BREACH (VibeArt, bound to Vibe) the breach in the sky into a storm; STORMGATE_BOLTS
    // (ElectroArt, bound to the electrokinetic) the far storm's lightning through it and down on the foe.
    COMBO_STORMGATE_BREACH(com.jayptucker.heroesevolved.combo.Stormgate.TICKS),
    COMBO_STORMGATE_BOLTS(com.jayptucker.heroesevolved.combo.Stormgate.TICKS),
    // Glass Choir (id shatter_note): SHATTER_GLAZE (CryoArt, bound to the cryokinetic) the frost, the glaze and its cracks and the burst;
    // SHATTER_NOTES (SonicArt, bound to the sonic) the hum, the rising notes, the Cry and the shells of sound.
    COMBO_SHATTER_GLAZE(com.jayptucker.heroesevolved.combo.GlassChoir.TICKS),
    COMBO_SHATTER_NOTES(com.jayptucker.heroesevolved.combo.GlassChoir.TICKS),
    // Railgun: target the breech (Railgun.breech). RAILGUN_RAILS (AssemblyArt, bound to the engineer) the plan, the
    // rails built and sent home, the slug and the strike; RAILGUN_CHARGE (ElectroArt, bound to the electrokinetic) the
    // charge laddering between the rails and the shot's channel.
    COMBO_RAILGUN_RAILS(com.jayptucker.heroesevolved.combo.Railgun.TICKS),
    COMBO_RAILGUN_CHARGE(com.jayptucker.heroesevolved.combo.Railgun.TICKS),
    // Synapse: SYNAPSE_NERVES (TelepathyArt, bound to the telepath) the thread into the mind and the nerves lit;
    // SYNAPSE_BOLT (ElectroArt, bound to the electrokinetic) the bolt down the nerves and the crackling lock after it.
    COMBO_SYNAPSE_NERVES(com.jayptucker.heroesevolved.combo.Synapse.LAND + 10),
    COMBO_SYNAPSE_BOLT(com.jayptucker.heroesevolved.combo.Synapse.LAND + com.jayptucker.heroesevolved.combo.Synapse.STUN),
    // Endless Fall: target the flier's start; scale + EndlessFall.UNHELD for a boss (it is never dropped). FALL_BREACHES
    // (VibeArt, bound to Vibe) the floor and sky breaches; FALL_DIVE (FlightArt, bound to the flier) the wakes, the dive
    // and the landing; FALL_BODY (BodyCopies, bound to the foe) the foe drawn on EndlessFall.at.
    COMBO_FALL_BREACHES(com.jayptucker.heroesevolved.combo.EndlessFall.TICKS),
    COMBO_FALL_DIVE(com.jayptucker.heroesevolved.combo.EndlessFall.TICKS),
    COMBO_FALL_BODY(com.jayptucker.heroesevolved.combo.EndlessFall.LAND + 1),
    // Many Doors: target the speedster's start. DOORS_BREACHES (VibeArt, bound to Vibe) the doors; DOORS_TRAILS
    // (SpeedArt, bound to the speedster) the trails and strikes; DOORS_SELVES (BodyCopies, bound to the speedster) the
    // speedster run into their door and out of every other (ManyDoors.self, ManyDoors.runner).
    COMBO_DOORS_BREACHES(com.jayptucker.heroesevolved.combo.ManyDoors.TICKS),
    COMBO_DOORS_TRAILS(com.jayptucker.heroesevolved.combo.ManyDoors.TICKS),
    COMBO_DOORS_SELVES(com.jayptucker.heroesevolved.combo.ManyDoors.TICKS),
    // Firewhirl: origin the foe's feet, seed the foe's id. WHIRL_WIND (SpeedArt, bound to the speedster, target their
    // start) the ring trails and the funnel, and BodyCopies draws the speedster running the ring (Firewhirl.runner);
    // WHIRL_FIRE (PyroArt, bound to the pyrokinetic, target their start) the fire; WHIRL_BODY (BodyCopies, bound to a
    // held foe) the foe carried up the funnel and flung out (Firewhirl.at).
    COMBO_WHIRL_WIND(com.jayptucker.heroesevolved.combo.Firewhirl.TICKS),
    COMBO_WHIRL_FIRE(com.jayptucker.heroesevolved.combo.Firewhirl.TICKS),
    COMBO_WHIRL_BODY(com.jayptucker.heroesevolved.combo.Firewhirl.LAND + 4),
    // Eruption: origin the foe's feet, seed the foe's id, scale the foe's height. ERUPT_CONE (EarthArt, bound to the
    // geokinetic, target the pyrokinetic) the cone of the ground's stone and its blow; ERUPT_FIRE (PyroArt, bound to the
    // pyrokinetic, target the geokinetic) the fire fed in, the glowing seams and the column of flame.
    COMBO_ERUPT_CONE(com.jayptucker.heroesevolved.combo.Eruption.TICKS),
    COMBO_ERUPT_FIRE(com.jayptucker.heroesevolved.combo.Eruption.TICKS),
    // Jawbreaker: origin the foe's feet, target where the quaker stood (both halves), seed the foe's id, scale its
    // height. JAW_TEETH (EarthArt, bound to the geokinetic) the ring of stone teeth (Jawbreaker.tooth); JAW_SPLIT
    // (QuakeArt, bound to the quaker) the fault torn through the foe and the rings when the jaw shuts.
    COMBO_JAW_TEETH(com.jayptucker.heroesevolved.combo.Jawbreaker.TICKS),
    COMBO_JAW_SPLIT(com.jayptucker.heroesevolved.combo.Jawbreaker.TICKS),
    // Drop Hammer: origin the foe's feet, target where the engineer stood (both halves), seed the foe's id, scale its
    // height. HAMMER_FRAME (AssemblyArt, bound to the engineer) the frame built, the ram's fall and the Matter home;
    // HAMMER_SHOCK (QuakeArt, bound to the quaker) the stamp climbing the posts and the rings when the ram lands.
    COMBO_HAMMER_FRAME(com.jayptucker.heroesevolved.combo.DropHammer.TICKS),
    COMBO_HAMMER_SHOCK(com.jayptucker.heroesevolved.combo.DropHammer.TICKS),
    // Earthfall: origin the foe's feet, target where the flier started, seed the foe's id, scale its height (plus UNHELD
    // for a boss). EARTHFALL_DIVE (FlightArt, bound to the flier) the wake, the dive and the impact, and BodyCopies draws
    // the flier on Earthfall.flier; EARTHFALL_RING (QuakeArt, bound to the quaker) the warning and the ring that erupts;
    // EARTHFALL_BODY (BodyCopies, bound to a held foe) the foe carried up and driven down (Earthfall.foe).
    COMBO_EARTHFALL_DIVE(com.jayptucker.heroesevolved.combo.Earthfall.TICKS),
    COMBO_EARTHFALL_RING(com.jayptucker.heroesevolved.combo.Earthfall.TICKS),
    COMBO_EARTHFALL_BODY(com.jayptucker.heroesevolved.combo.Earthfall.LAND + 1),
    // Echo Chamber: origin the ground under the foe, target the sonic's feet (both halves: the door faces them), seed the
    // foe's id, scale the foe's height from the ground (Run.tall). ECHO_DOME (ForceArt, bound to the field-maker) the
    // plan, the panes flying from the hand, the door shut, the flexing and the burst; ECHO_CRY (SonicArt, bound to the
    // sonic) the hum, the cry in at the door, its laps round the walls and the sound breaking out.
    COMBO_ECHO_DOME(com.jayptucker.heroesevolved.combo.EchoChamber.TICKS),
    COMBO_ECHO_CRY(com.jayptucker.heroesevolved.combo.EchoChamber.TICKS),
    // Containment: origin the foe's feet, seed the foe's id, scale its height. CONTAIN_SPHERE (ForceArt, bound to the
    // field-maker, target the radioactive player) the rings closing, the sphere, its strain and its crown opening;
    // CONTAIN_CORE (RadiationArt, bound to the radioactive player, target the field-maker) the heat poured in, the core
    // and the column of the blast.
    COMBO_CONTAIN_SPHERE(com.jayptucker.heroesevolved.combo.Containment.TICKS),
    COMBO_CONTAIN_CORE(com.jayptucker.heroesevolved.combo.Containment.TICKS),
    // War Horn: origin the foe's feet, target the sonic's, seed the foe's id, scale its height. HORN_RINGS (AmpArt, bound
    // to the amplifier) the rings thrown out into a horn; HORN_CRY (SonicArt, bound to the sonic) the hum, the cry
    // growing through them and the wall of sound.
    COMBO_HORN_RINGS(com.jayptucker.heroesevolved.combo.WarHorn.TICKS),
    COMBO_HORN_CRY(com.jayptucker.heroesevolved.combo.WarHorn.TICKS),
    // Ground Zero: origin the ground under the foe, target the regenerator's start, seed the foe's id, scale its height.
    // ZERO_CORE (RadiationArt, bound to the radioactive player) the reach on the ground, the core grown, thrown, gone
    // critical and the blast; ZERO_BODY (RegenArt, bound to the regenerator) the hold, the burn and the heartbeat.
    COMBO_ZERO_CORE(com.jayptucker.heroesevolved.combo.GroundZero.TICKS),
    COMBO_ZERO_BODY(com.jayptucker.heroesevolved.combo.GroundZero.TICKS),
    // Bottled Sun: origin the funnel's foot, seed the foe's id, scale its height. SUN_WIND (SpeedArt.whirlWind and
    // BodyCopies, Firewhirl's wind; target the speedster's start) the run and the funnel; SUN_CORE (RadiationArt, bound to
    // the radioactive player, target their start) the heat in them, the blast held in the funnel and the vent.
    COMBO_SUN_WIND(com.jayptucker.heroesevolved.combo.BottledSun.TICKS),
    COMBO_SUN_CORE(com.jayptucker.heroesevolved.combo.BottledSun.TICKS),
    // Worst Fear: origin the foe's feet, target the shapeshifter's start, seed the foe's id, scale its height. FEAR_MIND
    // (TelepathyArt, bound to the telepath) the thread, the pull and the fear drawn from its own model (BodyCopies.figure);
    // FEAR_POUNCE (ShapeArt, bound to the shapeshifter) the change and the pounce.
    COMBO_FEAR_MIND(com.jayptucker.heroesevolved.combo.WorstFear.TICKS),
    COMBO_FEAR_POUNCE(com.jayptucker.heroesevolved.combo.WorstFear.TICKS),
    // Overclock: origin the foe's feet, target the speedster's, seed the foe's id, scale its height. CLOCK_CHARGE (AmpArt,
    // bound to the amplifier) the charge and the lightning in the path; CLOCK_RUN (SpeedArt, and BodyCopies for the
    // speedster at each blow, bound to the speedster) the path and the blows.
    COMBO_CLOCK_CHARGE(com.jayptucker.heroesevolved.combo.Overclock.TICKS),
    COMBO_CLOCK_RUN(com.jayptucker.heroesevolved.combo.Overclock.TICKS),
    // Electrokinesis's lightning language (ElectroArt.bolt, December 2026). BOLT: a bolt from the hand, origin the hand
    // (bound to the caster), target what it hits, scale its weight: the stepped leader, the return stroke on
    // ElectroGeometry.LEADER_TICKS, the re-strikes, the afterglow. CONTACT: where current met a body or a face, origin
    // the point, target a step back toward where it came from, bound to the body (its scale the body's width). RETURN:
    // an orb that found nothing flying home to the hand, origin where it gave up, bound to the caster.
    ELECTRO_BOLT(18), ELECTRO_CONTACT(8), ELECTRO_RETURN(com.jayptucker.heroesevolved.electro.ElectroGeometry.ORB_HOME + 3),
    // HOP: one hop of Chain Lightning, origin the body just struck, target the next; its dart leader takes
    // ElectroGeometry.HOP_GAP ticks and the server shocks the next body then (ARC is the instant arc every other
    // effect throws: its stroke flashes at once).
    ELECTRO_HOP(12),
    // Vibe's vibration language (VibeArt, December 2026). FLARE: a blast slung out of a breach leaving the palm (bound
    // to the viber; origin the palm, target a step along the aim). RETURN: Return Fire's banked rings flying from the
    // guard (origin) into the palm over VibeGeometry.RETURN_TICKS, when the wave leaves it (bound; scale the shots
    // banked, target where the wave ends).
    VIBE_FLARE(8), VIBE_RETURN(com.jayptucker.heroesevolved.vibe.VibeGeometry.RETURN_TICKS + 5),
    // Vibe's beat (vibe/Beats, client/effects/setpiece/BeatArt). FOUND: a beat has been felt on a body (bound; scale its
    // height). SHAKE: a blow in time (bound; target a step the way it was hit, scale how many have counted). OPENED: it is out
    // of step with the world (bound; scale its height). FEEDBACK: every band let go at once (bound; scale its reach), BEAT its
    // pulse each time the beat comes round, SILENCE what it costs (scale how many ticks).
    VIBE_FOUND(16), VIBE_SHAKE(16), VIBE_OPENED(26), VIBE_FEEDBACK(30), VIBE_FEEDBACK_BEAT(20), VIBE_SILENCE(26),
    // Vibe Blast's other presses. SLAM: a ring driven straight down (origin the ground it meets, target the feet it left, scale
    // its reach). BURST: off the shoulder at a run (origin the shoulder, target as far as it goes). WIDE: both palms, low
    // (origin the hips, scale its reach). POINT: a palm laid on them (origin the palm, target them).
    VIBE_SLAM(20), VIBE_BURST(14), VIBE_WIDE(22), VIBE_POINT(13),
    // Its quick doors. QUICK: a tear that opens for one body and shuts behind it (target the way through, scale its size). FIST: a
    // blow gone in at origin and out at target, behind the head it came from (bound to them; scale 1 a fist, 2 a shot). STUCK: half
    // a body in a shut door (bound; target the way it faced, scale 1 where it is, 2 where the other half is).
    VIBE_QUICK(14), VIBE_FIST(18), VIBE_STUCK(60),
    // What it reads. LATE: a blow hanging in the air (origin whoever threw it, bound, target where it lands, scale how long
    // off). HEARD: a beat heard through a wall, for the listener only (bound; target its head, scale 40 and its period, below 40
    // for a friend's). WIND: a door that was opened here once, for whoever felt for it (scale 1; target the way it faced). BRUSH:
    // a hand trailed past them (bound to the viber; target them).
    VIBE_LATE(14), VIBE_HEARD(14), VIBE_WIND(com.jayptucker.heroesevolved.vibe.VibeGeometry.MARKER_TICKS), VIBE_BRUSH(14),
    // What stays. PLATE: the figure a struck floor holds (scale its reach, the seed how long). HUMMING: a wave left standing in
    // the air from origin to target (the seed how long).
    VIBE_PLATE(60), VIBE_HUMMING(100),
    // Rift Fall. FLOOR: held open (scale its reach, target the door in the sky, the seed how long). UP: turned over, the ground
    // throwing them out of it (scale its reach).
    VIBE_RIFT_FLOOR(com.jayptucker.heroesevolved.vibe.RiftFall.FLOOR), VIBE_RIFT_UP(30),
    // Sylar's second fight, in the frozen city of the way back (story/sylar/FrozenCityMoves; SylarArt draws them; their
    // windups are these lifetimes). BLADE_MARK: Hiro's Blade's brass wedge (origin his feet, target the wedge's far middle,
    // scale its half angle in radians). BLADE: the slash. SMOKE: black smoke gathering where he steps out (origin its foot;
    // scale 2 for his arrival at a phase change, bigger). SHELL: slabs torn from the air orbiting him, ringed in brass
    // (bound to him; drawn while he holds the shell). REACH_MARK: the line from his hand to the holder (origin his hand,
    // bound to the holder; scale how much of it has been cut, 0 to 1, sent again as it is). THROW_MARK: Through the Wall's
    // line (origin his feet, target its end; scale its half width). WRECK: hanging wreckage trembling (origin the slab's
    // middle; scale how near it is to falling; seed 1 for a viewer whose power answers it). LIFT: the violet ring round a
    // kneeling fighter filling as a friend lifts them (bound to them; scale the share lifted).
    SYLAR_BLADE_MARK(60), SYLAR_BLADE(10), SYLAR_SMOKE(16), SYLAR_SHELL(com.jayptucker.heroesevolved.story.sylar.FrozenCityGeometry.SHELL_TICKS + 30),
    SYLAR_REACH_MARK(60), SYLAR_THROW_MARK(20), SYLAR_WRECK(24), SYLAR_LIFT(12),
    // The one finisher (gifted/Beheading): a renegade with Regeneration loses its head to a blade. Bound to it; origin its
    // neck, target the swinger's eyes (the head flies away from them), scale the neck's height over its feet (the floor).
    // GiftArt draws the cut; client/effects/setpiece/Beheadings hides the dying body's head and throws the real one.
    GIFT_BEHEAD(50),
    // The Living Seal's brood (endgame/SealBrood, Riftwing; drawn by RiftwingArt). The seed's low 3 bits are the role, the
    // rest a fill in ticks. MARK: a spit's ring (origin the spot, target where the wing was, scale the radius; bound to the
    // wing: gone if it dies before spitting). SPEW: an arc from the jaw to where a wing will take wing (origin the jaw,
    // target the place; bound to the Dragon). HOME: the thread from a homing wing to the Dragon's head (bound to the wing).
    // GLOB: a glob's trail (bound to it). BURST: a wing coming apart (origin it). MEND: a wing swallowed (origin the head).
    END_BROOD(60),
    // The new world (newworld/Landfall), drawn by MeteorArt's landing in the End's light: someone striking the ground out
    // of the sky (origin where they struck; scale its blast), and a piece of the End coming down with them (the same).
    LANDFALL_IMPACT(300), END_CHUNK_IMPACT(300),
    // Something burning off them on the way down (newworld/Burning; BurnArt): bound to them, seed the part (low 3 bits: 0
    // boots to 3 helmet, 4 the pack) and, above them, the id of the item burning, for its colour.
    LANDFALL_BURN(70),
    // A power torn out of someone as the black hole draws them in (endgame/hole/BlackHole.tearPower; drawn by
    // TornPowerArt, their body glowing by render/TornPowerLayer): bound to them, origin the hole's heart, target where they
    // were, scale the ticks until it takes them over 10, seed the power's colour (0xRRGGBB), plus EVERY_GIFT for an
    // empath's: every gift's colour at once. Long enough for the longest pull (64 scale) and the rip after it.
    END_HOLE_POWER(640 + com.jayptucker.heroesevolved.endgame.hole.HoleGeometry.TORN_RIP),
    // The Space-Time owner's try at stopping it (endgame/HaltGeometry, from HaltGeometry.REACH; client/effects/setpiece/HaltArt):
    // bound to them, origin the hole's heart, target the ground under them.
    END_HALT(com.jayptucker.heroesevolved.endgame.HaltGeometry.BREAK - com.jayptucker.heroesevolved.endgame.HaltGeometry.REACH + com.jayptucker.heroesevolved.endgame.HaltGeometry.FLIES + 14),
    // Sylar seeing how it is done (time/wayback/WayBackButterfly): his brass assembles round the one who came back, its
    // hands run backwards, and every part goes home to his eye (origin their feet, target his eyes, bound to them).
    SYLAR_INSIGHT(78),
    // His sword and his feet in the frozen city (story/sylar/FrozenCityBlade; SylarArt). THRUST_MARK: a lane he is about to
    // cut (origin where it starts, target its end, scale half its width, seed its windup in ticks, plus SECOND for a cut
    // that waits in stopped time and lands violet). THRUST: the cut down it. SLAM_MARK: the ring he will land in (scale its
    // radius, seed its windup). CLASH: steel or a dodge meeting a blow (origin where, target where it came from; seed 0 a
    // shield's sparks, 1 a dodge's ring, 2 his guard broken).
    SYLAR_THRUST_MARK(60), SYLAR_THRUST(12), SYLAR_SLAM_MARK(60), SYLAR_CLASH(14),
    // Nothing but a power holds him (story/sylar/Unbound; SylarArt). UNBOUND: what held him, as he sees it, closes round where
    // he stood and comes apart (origin his feet, target his eyes, scale his height). FLING_MARK: the ring under whoever did it,
    // its parts pointing up, before they are thrown (origin the ring, target his eyes, scale its radius, seed its colour).
    SYLAR_UNBOUND(30), SYLAR_FLING_MARK(18),
    // Aurora (aurora/*, drawn by AuroraArt). A piece's seed is said where it is sent; those that say how long they stand
    // carry their ticks in the seed and are only ever cut short by these lifetimes.
    AURORA_PULL(26), AURORA_REEL(90), AURORA_PUSH(16), AURORA_SCRAP(24), AURORA_HOME(20), AURORA_HIT(12), AURORA_STORM(24),
    AURORA_MAGNETIZED(60), AURORA_FALLEN(200), AURORA_BOARD(14), AURORA_DRIVER(50), AURORA_TRAIL(90), AURORA_REPULSE(24),
    AURORA_RIPPLE(16), AURORA_SHOVE(16), AURORA_LEAP(18), AURORA_ANCHOR(130), AURORA_DOME(20), AURORA_GROUND(24),
    AURORA_BOUND(260), AURORA_RIBBON(20), AURORA_SWING(200), AURORA_CUT(4), AURORA_TRIP(18), AURORA_TIE(260), AURORA_TRAP(620),
    AURORA_LASH(18), AURORA_WEB(30), AURORA_NEEDLE(40), AURORA_LODE(40), AURORA_LODE_HOME(40), AURORA_DRIVE(20),
    AURORA_MINE(620), AURORA_MINE_BURST(22), AURORA_RAIL(120), AURORA_ANVIL(com.jayptucker.heroesevolved.aurora.AuroraGeometry.ANVIL_LANDS + 26),
    AURORA_CURTAIN(com.jayptucker.heroesevolved.aurora.AuroraGeometry.CURTAIN_TICKS), AURORA_LENS(com.jayptucker.heroesevolved.aurora.AuroraGeometry.LENS_TICKS), AURORA_COMPASS(50), AURORA_FIST(12), AURORA_KICK(14),
    AURORA_SCRAPSTORM(com.jayptucker.heroesevolved.aurora.AuroraGeometry.STORM_LANDS), AURORA_SCRAPBURST(26), AURORA_SHIFT(com.jayptucker.heroesevolved.aurora.AuroraGeometry.SHIFT_SLAMS + 20),
    AURORA_ULT_TIDE(com.jayptucker.heroesevolved.aurora.AuroraGeometry.TIDE_CRASHES + 30), AURORA_ULT_DOME(com.jayptucker.heroesevolved.aurora.AuroraGeometry.DOME_TICKS), AURORA_ULT_LIGHTS(com.jayptucker.heroesevolved.aurora.AuroraGeometry.LIGHTS_TICKS),
    // Sunborn (sunborn/*, drawn by SunbornArt), the same way.
    SUN_MUZZLE(9), SUN_SLUG(24), SUN_HIT(14), SUN_RAY(8), SUN_SWEEP(14), SUN_FLASH(16), SUN_BLIND(200), SUN_FLARE(com.jayptucker.heroesevolved.sunborn.SunbornGeometry.FLARE_TICKS),
    SUN_SPOT(com.jayptucker.heroesevolved.sunborn.SunbornGeometry.LANCE_FOCUS + com.jayptucker.heroesevolved.sunborn.SunbornGeometry.COLUMN_TICKS + 12), SUN_SPOT_HELD(1200), SUN_SPOT_AT(10), SUN_PRISM(com.jayptucker.heroesevolved.sunborn.SunbornGeometry.PRISM_SET),
    SUN_PRISM_FLASH(12), SUN_CRESCENT(12), SUN_AFTERIMAGE(26), SUN_STEP(12), SUN_HALO(com.jayptucker.heroesevolved.sunborn.SunbornGeometry.PRISM_TICKS), SUN_HALO_BURST(16),
    SUN_LAMP(56), SUN_SEARED(16), SUN_POOL(com.jayptucker.heroesevolved.sunborn.SunbornGeometry.POOL_TICKS * 2), SUN_SEAR(8), SUN_SHARE(50), SUN_DAWN(com.jayptucker.heroesevolved.sunborn.SunbornGeometry.DAWN_TICKS),
    SUN_PROMINENCE(com.jayptucker.heroesevolved.sunborn.SunbornGeometry.PROMINENCE_FLIGHT + 10), SUN_TAKEOFF(22), SUN_ZENITH(26), SUN_SPENT(30), SUN_DRINK(com.jayptucker.heroesevolved.sunborn.SunbornGeometry.DRINK_MOST + 8),
    SUN_DAWN_BEAM(5), SUN_PILLAR(34), SUN_ARRAY(com.jayptucker.heroesevolved.sunborn.SunbornGeometry.BURST_CLOSES + 16), SUN_ULT_SPEAR(com.jayptucker.heroesevolved.sunborn.SunbornGeometry.SPEAR_SWEEPS + 16),
    SUN_ULT_AUREOLE(com.jayptucker.heroesevolved.sunborn.SunbornGeometry.AUREOLE_TICKS), SUN_ULT_DAY(com.jayptucker.heroesevolved.sunborn.SunbornGeometry.DAY_TICKS),
    // Worldwalking (worldwalking/*, drawn by WorldwalkingArt), the same way. The seams themselves are sent on their own (SeamPayload).
    WW_STRUCK(16), WW_BREAK(30), WW_PASS(14), WW_CUT(12), WW_PLAN(64), WW_THROW(24), WW_ONE_CUT(24), WW_SCATTER(24), WW_LEFT(16), WW_HOME(26), WW_RING(14),
    WW_HANG(64), WW_STRIKE(12), WW_GATHER(20), WW_AHEAD(18), WW_STUCK(220), WW_FORM(22), WW_BEAT(44), WW_FROZEN(130), WW_FALL(20), WW_FAR_BLAST(30),
    WW_RISE(22), WW_SINK(14), WW_BOULDER_UP(12), WW_BOULDER(92), WW_BOULDER_BURST(24), WW_SLABS(40), WW_LANDSLIDE(50), WW_SPLIT(20), WW_BURST(24), WW_WARM(24), WW_HAND(24),
    WW_SWORD_OUT(40), WW_SWORD_BACK(30), WW_HEAVY(20), WW_REND(26), WW_WORLDCUT(34), WW_TURN(16), WW_PLANT(26), WW_CAGE(com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.CAGE_SLAMS + 24), WW_SELF(com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.OLD_SELF_TICKS + 20), WW_SELF_HIT(24),
    WW_ULT_DOORS(com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.DOORS_END + 24), WW_ULT_OTHER(com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.OTHER_SIDE_TICKS + 20), WW_ULT_CROSSROADS(com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.CROSSROADS_TICKS),
    // Redshift (redshift/*, drawn by RedshiftArt), the same way. The roads and their late images are sent on their own (RoadPayload).
    RS_STRUCK(18), RS_TURN(18), RS_GUST(14), RS_LINE(20), RS_ORBIT(28), RS_SWEEP(20), RS_FLING(30), RS_AIM(12), RS_STOP(22), RS_MEET(16), RS_PULL(26), RS_LATE(16),
    RS_CAUGHT(110), RS_OPEN(26), RS_GATHER(10), RS_FRONT(34), RS_NEEDLE(26), RS_STANDS(com.jayptucker.heroesevolved.redshift.RedshiftGeometry.FRONT_STANDS + 10), RS_FLAT(16), RS_BLAST(18), RS_SLAM_WARN(16), RS_SLAM(26),
    RS_FELLED(40), RS_BROKEN(20), RS_TAKE(16), RS_SKIP(18), RS_NOTE(26), RS_SHUTTER(16), RS_DOPPLER(30), RS_VANISH(18), RS_ESCAPE(40), RS_LOADED(26),
    RS_SLOW(26), RS_PAST_RED(30), RS_EXPOSURE(com.jayptucker.heroesevolved.redshift.RedshiftGeometry.SHUTTER + 14), RS_PHOTO(com.jayptucker.heroesevolved.redshift.RedshiftGeometry.SHUTTER + 16), RS_AWAY(com.jayptucker.heroesevolved.redshift.RedshiftGeometry.GONE + 8), RS_ROUND(com.jayptucker.heroesevolved.redshift.RedshiftGeometry.ROUND + 10),
    RS_ULT_STAR(com.jayptucker.heroesevolved.redshift.RedshiftGeometry.STAR_ENDS + 30), RS_ULT_LATE(40), RS_LATE_FRIEND(com.jayptucker.heroesevolved.redshift.RedshiftGeometry.LATE_TICKS + 4), RS_ULT_RUN(50),
    // The bearer's heart (worldwalking/Bearer, Waking): seed Waking.STIR a beat of what sleeps in them, STOP the whole of its waking (target: the way they face).
    WW_WAKE(com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.WAKE_CUT + com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.WAKE_ON + 24),
    // The dungeons (dungeon/*, drawn by FreighterArt and EndbornArt). SEAM: where an Endborn will step out (origin it, seed the
    // ticks until it does; bound to it). GONE: where one folded away from (scale its height). RING: a slam's (seed its
    // windup). CARGO: a Hauler's crate, ring and flight (origin over its head, target the spot, seed the ticks to landing).
    ENDBORN_SEAM(34), ENDBORN_GONE(14), ENDBORN_RING(34), ENDBORN_CARGO(50),
    // HOLD_TURN: a hold's lights running up its walls or down them (origin and target its corners, scale the ticks, seed 1
    // for up), and its cargo falling after. STEAM_JET: a lane across the engine room (seed its warning).
    HOLD_TURN(110), STEAM_JET(com.jayptucker.heroesevolved.dungeon.FreighterGeometry.STEAM_WARNS + 22),
    // The Navigator's, each on FreighterGeometry's clock and bound to her: a needle that stops on you and iron down its line
    // (seed 1: on the ceiling), a ring under falling cargo (target the ceiling over it), the rose (seed its safe point),
    // a coil's thread to her (seed 1: snapping), her second half, her end; a coil struck (scale; seed 1 burst).
    NAV_BEARING(com.jayptucker.heroesevolved.dungeon.FreighterGeometry.BEARING_STRIKES + 16), NAV_DEADFALL(com.jayptucker.heroesevolved.dungeon.FreighterGeometry.DEADFALL_LANDS + 24),
    NAV_NORTH(com.jayptucker.heroesevolved.dungeon.FreighterGeometry.NORTH_STRIKES + 26), NAV_THREAD(14), NAV_PHASE(40), NAV_DEATH(100), COIL_HIT(16),
    // The lighthouse's watch room (dungeon/Lighthouse, drawn by LighthouseArt): a round of light going over the boards (origin to target,
    // scale its radius, seed the ticks it takes), and what comes down where it has found somebody (target the glass it comes through, seed its windup).
    LAMP_SPOT(420), LAMP_HAND(com.jayptucker.heroesevolved.dungeon.LighthouseGeometry.SPOT_STRIKES + 24),
    // The keeper's own (keeper/KeeperFight, drawn by KeeperArt; the rest of him is on his entity): a board his burning glass has crossed, still alight (seed the ticks).
    KEEPER_BURN(com.jayptucker.heroesevolved.keeper.KeeperGeometry.BURNS_ON),
    // The Director at Noonday and the push after him (turning/NoonFight, NoonMoves; drawn by NoonArt with NoonGeometry's
    // numbers). Marks carry their windup in the seed's low 12 bits, and bit 12 if they are his (gone if he is broken off).
    // RING_MARK: the Bureau's sign closing on the ground (scale its radius; bound to whoever carries it, for the last of
    // WICK). LANE_MARK: origin to target, scale half its width. RING and LANE: the light landing there (RING's target 24
    // up). SWEEP: the staff's arc (bound to him, scale its reach, seed which way). FLASH_MARK, FLASH: the glass filling and
    // going off (bound to him). BURST_MARK, BURST: his noon (origin the glass, target the yard's middle, scale the dome).
    // WICK: the light poured into one of them (bound to them, scale its windup, seed all of it). CRACK: light breaking
    // off glass (scale 1, or 2 for a whole mirror). BACKFIRE: a broken mirror's beam swinging through him. FALL: the light
    // leaving him. FEED: a power going into the push (origin the hand, target the tower's mirror, seed its ring).
    // TURN: everything thrown at the sun (origin the tower's mirror, target the yard's middle).
    NOON_RING_MARK(120), NOON_LANE_MARK(80), NOON_RING(20), NOON_LANE(14), NOON_SWEEP(9), NOON_FLASH_MARK(80), NOON_FLASH(16),
    NOON_BURST_MARK(140), NOON_BURST(26), NOON_WICK(200), NOON_CRACK(16), NOON_BACKFIRE(18), NOON_FALL(50), NOON_FEED(24),
    NOON_TURN(com.jayptucker.heroesevolved.turning.NoonGeometry.FINISH),
    // Heavyweight (heavyweight/*, drawn by HeavyweightArt), the same way: slate presses, chalk plans, bruise gives way.
    HEAVY_GRIP(16), HEAVY_STACK(30), HEAVY_DENT(70), HEAVY_SMACK(16), HEAVY_MARK(80), HEAVY_PATH(24), HEAVY_TEAR(26), HEAVY_LETGO(22), HEAVY_LIGHT(44),
    HEAVY_WHIRL(16), HEAVY_BREACH(30), HEAVY_PALMS(26), HEAVY_CATCH(18), HEAVY_SLIP(14), HEAVY_KNOCK(16), HEAVY_HOLDS(com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry.HOLDS_STAY),
    HEAVY_ROAD(com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry.ROAD_STAYS), HEAVY_RUG(com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry.RUG_TICKS + 24), HEAVY_SAG(com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry.HEAP_THROWS + 14), HEAVY_HEAP_OUT(36),
    HEAVY_CLAP(26), HEAVY_ONE_MORE(30), HEAVY_BUCKLE(40), HEAVY_SHRUG(40), HEAVY_BELL(40), HEAVY_FOOTING(24), HEAVY_OUTLINE(24), HEAVY_CABER(30), HEAVY_TUMBLE(80), HEAVY_FLAT(80),
    HEAVY_ULT_SWING(com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry.SWING_LANDS + 40), HEAVY_ULT_SKY(com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry.SKY_TICKS + 50), HEAVY_ULT_HANDS(com.jayptucker.heroesevolved.heavyweight.HeavyweightGeometry.HANDS_TICKS),
    // Shade (shade/*, drawn by ShadeArt), the same way. What it has done to a body is sent on its own (ShadeMarkPayload).
    SHADE_SHORT(18), SHADE_TOUCH(32), SHADE_HOLE(16), SHADE_HOME(90), SHADE_FALL(16), SHADE_SLIP(60), SHADE_ROAD(120), SHADE_SWING(34), SHADE_RISE(20), SHADE_TRIP(22),
    SHADE_HAND(34), SHADE_SHUT(16), SHADE_WAIT(80), SHADE_SHOULDER(26), SHADE_BURST(24), SHADE_GRIP(400), SHADE_ARM(200), SHADE_PULL(200), SHADE_EYES(60), SHADE_SPAT(34),
    SHADE_SNARE(com.jayptucker.heroesevolved.shade.ShadeGeometry.SNARE + 10), SHADE_PALM(90), SHADE_COVER(28), SHADE_DUSK(24), SHADE_TAKE(20), SHADE_SET(640), SHADE_THROWN(30), SHADE_FLARE(16),
    SHADE_CROC(com.jayptucker.heroesevolved.shade.ShadeGeometry.CROC_GROWS + 30), SHADE_BITE(com.jayptucker.heroesevolved.shade.ShadeGeometry.CROC_GONE + 6), SHADE_STAG(com.jayptucker.heroesevolved.shade.ShadeGeometry.STAG_TICKS + 14), SHADE_SHELL(com.jayptucker.heroesevolved.shade.ShadeGeometry.SHELL_TICKS + 12), SHADE_HERON(22),
    SHADE_PUNCH(36), SHADE_DUCK(14), SHADE_UPPERCUT(20), SHADE_KNEES(26), SHADE_STANDS(com.jayptucker.heroesevolved.shade.ShadeGeometry.STANDS_UP + 6), SHADE_THROUGH(34), SHADE_RUNS(34), SHADE_CAUGHT(20),
    SHADE_SHEET(26), SHADE_MOTHS(60), SHADE_PUPPETS(44), SHADE_LOW_SUN(com.jayptucker.heroesevolved.shade.ShadeGeometry.LOW_SUN_HEAP + 22), SHADE_DRAGGED(24), SHADE_CUT(36), SHADE_LOOSE_HIT(34),
    SHADE_ULT_FALLS(com.jayptucker.heroesevolved.shade.ShadeGeometry.FALLS_BODIES + 18), SHADE_FALLS_DOWN(40), SHADE_ULT_HANDS(com.jayptucker.heroesevolved.shade.ShadeGeometry.HANDS_TICKS + 24), SHADE_THROWN_BACK(26), SHADE_ULT_NIGHT(com.jayptucker.heroesevolved.shade.ShadeGeometry.NIGHT_TICKS),
    // Overgrowth (overgrowth/*, drawn by OvergrowthArt), the same way. The plants themselves are sent on their own (PlantPayload).
    OG_CHIPS(26), OG_PICK(16), OG_THORN(12), OG_GREEN(16), OG_MEND(26), OG_SPROUT(18), OG_STRUCK(14), OG_AWAKEN(80), OG_SHOOT(com.jayptucker.heroesevolved.overgrowth.OvergrowthMotion.AWAKENED - com.jayptucker.heroesevolved.overgrowth.OvergrowthWakes.SHOOTS + 24), OG_THROWN(40), OG_BURST(26), OG_FED(18),
    OG_LASH(14), OG_REACH(26), OG_COIL(26), OG_CREEP(30), OG_GRAFT(26), OG_KNOT(30), OG_SPRING(96), OG_LANDED(16), OG_SNAG(30), OG_VOLLEY(30), OG_CROP(44),
    OG_TIMBER(56), OG_WILD(40), OG_SELF(40), OG_SPLIT(30), OG_DANDELION(16), OG_QUILLS(18), OG_MAST(34), OG_SLEEP(90), OG_TENDED(16), OG_CANE(11), OG_HEAVE(24),
    OG_UPROOT(26), OG_BOUGH(24), OG_YEAR(com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.YEAR + 26), OG_ULT_TRAP(com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.TRAP + 24), OG_ULT_OAK(com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.OAK + 24), OG_ULT_ORCHARD(com.jayptucker.heroesevolved.overgrowth.GrowthGeometry.ORCHARD + 24),
    /** Not drawn: what a cast left standing (seed: its piece, origin: where, target.x: its life in ticks) fades now ({@code newpower/Casts}). */
    CAST_OVER(2),
    // Entropy (entropy/*, drawn by EntropyArt), the same way. What ages on a body or a block is synced on its own (AgedPayload, AgedBlocksPayload).
    ENT_PRINT(16), ENT_LEAP(12), ENT_SLIP(18), ENT_FALLS(46), ENT_ASH(64), ENT_STATUE(com.jayptucker.heroesevolved.entropy.EntropyGeometry.STATUE), ENT_STATUE_FALLS(44), ENT_HOME(24), ENT_CATCH(22), ENT_DUD(24),
    ENT_POWDER(26), ENT_SCRAPE(14), ENT_THROWN(30), ENT_SPLASH(20), ENT_RAIN(30), ENT_KNOCK(26), ENT_CAVE(44), ENT_SCRAP(22), ENT_SOIL(com.jayptucker.heroesevolved.entropy.EntropyGeometry.SOIL), ENT_ASHFALL(com.jayptucker.heroesevolved.entropy.EntropyGeometry.ASHFALL),
    ENT_HANDFUL(com.jayptucker.heroesevolved.entropy.EntropyGeometry.HANDFUL_SINK + com.jayptucker.heroesevolved.entropy.EntropyGeometry.HANDFUL_HOLD + 30), ENT_DRAW(26), ENT_GREY(26), ENT_GIVEN(28), ENT_WEATHER(20),
    ENT_ULT_EVERYTHING(com.jayptucker.heroesevolved.entropy.EntropyGeometry.EVERYTHING_OUT + com.jayptucker.heroesevolved.entropy.EntropyGeometry.EVERYTHING_STILL + com.jayptucker.heroesevolved.entropy.EntropyGeometry.EVERYTHING_BACK + 24), ENT_ULT_NOTHING(com.jayptucker.heroesevolved.entropy.EntropyGeometry.NOTHING_LANDS), ENT_ULT_GOOD(com.jayptucker.heroesevolved.entropy.EntropyGeometry.GOOD_GIVES + 30),
    // What 2.0's five newest powers do to each other (newpower/Together, drawn by TogetherArt). Seeds and scales are said where each is sent.
    TG_WEIGHTS(com.jayptucker.heroesevolved.redshift.RedshiftGeometry.SOFT + com.jayptucker.heroesevolved.heavyweight.WaitForIt.MOST * com.jayptucker.heroesevolved.heavyweight.WaitForIt.EVERY + 60),
    TG_POSE(28), TG_KNEW(34), TG_LOOK(204), TG_ROOTS(36), TG_PULLED(40), TG_ROSE(40), TG_SIFT(36), TG_TREAD(34), TG_BURST(48),
    // The first time each of these wakes, charge and release in one (seed below 0: it was cut short, draw no more of it).
    SUN_WAKE(com.jayptucker.heroesevolved.sunborn.SunbornMotion.AWAKENED + 50), AURORA_WAKE(com.jayptucker.heroesevolved.aurora.AuroraMotion.AWAKENED + 56),
    // Sylar's Inheritance in the End (endgame/Inheritance, drawn by InheritanceArt): where a blow will land, and the blow; what
    // each of his moves leaves in the air and the ground; and what comes out of him between the phases.
    INHERIT_MARK(140), INHERIT_BLOW(26), INHERIT_CANCEL(2), INHERIT_LEAP(18), INHERIT_CLASH(20), INHERIT_BROKEN(40), INHERIT_CHAINS(110),
    INHERIT_FURROW(80), INHERIT_HELD(12), INHERIT_HAUL(30), INHERIT_TEAR(40), INHERIT_UNDO(com.jayptucker.heroesevolved.endgame.InheritanceGeometry.UNDO + 14),
    INHERIT_DIVE(22), INHERIT_BREATH(com.jayptucker.heroesevolved.endgame.InheritanceGeometry.BREATH_SWEEPS + 8), INHERIT_BURN(com.jayptucker.heroesevolved.endgame.InheritanceGeometry.BURNS + 4),
    INHERIT_STONE(200), INHERIT_RETURN(com.jayptucker.heroesevolved.endgame.InheritanceGeometry.RETURNS + 20), INHERIT_LANDED(50), INHERIT_CRUMBLE(30),
    INHERIT_WINGS(com.jayptucker.heroesevolved.endgame.InheritanceGeometry.WINGS_OUT + 30), INHERIT_DRAGON(com.jayptucker.heroesevolved.endgame.InheritanceGeometry.DRAGON_CHANGE + 10), INHERIT_RIBS(com.jayptucker.heroesevolved.endgame.InheritanceGeometry.RIBS_RISE + 20),
    INHERIT_GHOST(30), INHERIT_ENDINGS(com.jayptucker.heroesevolved.endgame.InheritanceGeometry.ENDINGS + com.jayptucker.heroesevolved.endgame.InheritanceGeometry.ENDINGS_BLAST),
    // What he took from other people (endgame/InheritanceGifts). INHERIT_CATCH: his hand on what was shot at him, bound to him,
    // until INHERIT_SEND lets it go (origin his palm, target the end of a lane, seed how many). INHERIT_ROCK: one torn out of the
    // ground at origin, hanging at target (seed: which, of how many, shifted 3) until INHERIT_ROCK_THROWN with the same seed
    // carries it to target. INHERIT_SIPHON: origin the marked ground, bound to him, seed the wearer's id; INHERIT_CHARGED: the
    // charge he took, on his claws.
    INHERIT_CATCH(70), INHERIT_SEND(24), INHERIT_ROCK(120), INHERIT_ROCK_THROWN(46), INHERIT_SIPHON(com.jayptucker.heroesevolved.endgame.InheritanceGeometry.SIPHON + 26),
    INHERIT_CHARGED(com.jayptucker.heroesevolved.endgame.InheritanceGeometry.SIPHON_KEEPS),
    // The Living Seal (endgame/SealFight), all bound to it. END_SEAL_SWEEP: origin its body, target the altar its chain is torn
    // from, seed the windup | which altar << 10. END_SEAL_UNDER: the light of it running under the ground from origin to
    // target. END_SEAL_CURTAIN: origin its jaws over the middle, target the ground where the curtain starts, scale 1 or 2 for
    // which way it turns, seed the windup. END_SEAL_FISSURE: a lane that opens at once, origin to target, scale its half width.
    END_SEAL_SWEEP(150), END_SEAL_UNDER(46), END_SEAL_CURTAIN(380), END_SEAL_FISSURE(80),
    // The two linked pillars (endgame/SealSpires), drawn by SpireArt. Seed: what happened (SealSpires.FALLS and on); origin where,
    // target the way in from there for a shot stopped at a dome.
    END_SPIRE(44),
    // Volume Two, Chapter One (reborn/Stirring): Aurora or Sunborn stirring under the skin of whoever it sleeps in, bound to
    // them. Seed: which of the two (0 Aurora, 1 Sunborn) | when (Stirring.When) << 1.
    REBORN_STIR(com.jayptucker.heroesevolved.reborn.Stirring.LONGEST),
    // The new world's nights (nights/Nights). NIGHT_SEAM: a seam opening among the trees at origin, seed how many ticks until one
    // of them steps out of it. FALLEN_LIGHT_TAKEN: a piece of fallen light used, bound to whoever used it, seed the colour of
    // the power it fills (MimicColors) << 1 | which hand (0 main, 1 off).
    NIGHT_SEAM(160), FALLEN_LIGHT_TAKEN(34),
    // A pod in the Halcyon Drift's last hold folding away (reborn/ColdRoom, drawn by ShipArt): origin its foot, target + the way
    // its glass looks.
    POD_FOLDS(32),
    // One of Noonday's lamps as somebody runs past it (reborn/LastRun, drawn by TowerArt): origin its middle, scale 1 a whole
    // block of light or less for a lantern, seed 0 white or 1 amber. It flares, and it goes.
    LAMP_BURSTS(40),
    // What a gifted mob does about a blow (gifted/Guards, GuardGeometry; GuardArt). All of them bound to the mob, scale its
    // power's colour (MimicColors), target the way it faces. GUARD_UP: a wall or a shield, seed how long it stands | the block it
    // stands on << 8. GUARD_HIT, GUARD_BROKEN: a blow on it, and the last one: seed which kind | that block << 8.
    GUARD_UP(96), GUARD_HIT(14), GUARD_BROKEN(30),
    // The breach Claire's call breaks open (story/claire/SignalCrack, drawn by SignalArt; numbers in SignalGeometry): origin its
    // middle, target + its normal. SIGNAL_CRACK: the stopped second cracking, re-sent every ten ticks, seed its age;
    // SIGNAL_BREAK: it bursts, hangs and opens; SIGNAL_BREACH: standing open, re-sent every ten ticks; SIGNAL_SHUT: its glass
    // flies home and the second ends. SIGNAL_THREAD: from whoever held that second (bound to them) to its middle, seed its age.
    SIGNAL_CRACK(16), SIGNAL_BREAK(com.jayptucker.heroesevolved.story.claire.SignalGeometry.OPEN + 14), SIGNAL_BREACH(16),
    SIGNAL_SHUT(com.jayptucker.heroesevolved.story.claire.SignalGeometry.GONE + 16), SIGNAL_THREAD(14),
    // Sylar in the End, more than one of him (endgame/InheritanceCopies, drawn by InheritanceArt), seed & 15 what it is: 0 the
    // Space-Time clock in one of the places he flickers between (bound to him, target his own), which | how many << 4 | << 8, and
    // << 12 whether he goes straight on without stopping to mock anyone; 1 the butterfly one of them puts a heel on (bound to it,
    // target where it stands); 2 it is broken, and what that costs him runs home (origin its chest, target his); 3 it goes back into
    // him, from origin to target (neither bound).
    INHERIT_COPY(com.jayptucker.heroesevolved.endgame.InheritanceGeometry.SPLIT + com.jayptucker.heroesevolved.endgame.InheritanceGeometry.MOCKS),
    // The charge in their suits, at the end of his reveal (endgame/FreeEnergy, EndGeometry's FREE_ beats; FreeEnergyArt). INHERIT_FREE:
    // one suit, bound to its wearer, seed his id. INHERIT_SUPER: him, bound to him, seed how many suits. INHERIT_GROUNDED: his guard
    // breaks and it all goes into the ground (origin where he stands, target his chest, bound to him).
    INHERIT_FREE(com.jayptucker.heroesevolved.endgame.EndGeometry.FREE_BURST + 20), INHERIT_SUPER(com.jayptucker.heroesevolved.endgame.EndGeometry.FREE_TICKS + 12),
    INHERIT_GROUNDED(26),
    // What he does about a crowd (endgame/InheritanceCrowd, drawn by InheritanceArt), both bound to him. INHERIT_FINGER: one line of
    // his finger's, from under his hand (origin) out past whoever it is for (target), seed its windup. INHERIT_HUNGER: the thread
    // he draws somebody's power out on, seed their id << 6 | the colour of it (MimicColors) + 1.
    INHERIT_FINGER(com.jayptucker.heroesevolved.endgame.InheritanceGeometry.FINGER + 16),
    INHERIT_HUNGER(com.jayptucker.heroesevolved.endgame.InheritanceGeometry.HUNGER + com.jayptucker.heroesevolved.endgame.InheritanceGeometry.HUNGER_TAKES + 10),
    // The Dragon's shackles (endgame/SealShackles, drawn by SealArt): END_SHACKLE a chain between two of them (bound to one, seed the
    // other's id), standing until END_SHACKLE_ENDS: origin and target where each end was, bound to the same one, scale 1 pulled
    // apart, 2 shut on them.
    END_SHACKLE(com.jayptucker.heroesevolved.endgame.SealGeometry.SHACKLE + com.jayptucker.heroesevolved.endgame.SealGeometry.SHACKLE_HOLDS + 2), END_SHACKLE_ENDS(30),
    // Duplication (duplication/DuplicationService, numbers in DupGeometry; drawn by DupArt and DupCrowd). Most are bound to
    // whoever they are of, and draw them as they look now. DUP_SPLIT: one steps out, origin them, target where it stands, seed
    // its entity id (-1 for a guest). DUP_HOME: one folds back in, origin where it stood, target them, seed its hearts. DUP_FALL:
    // one folds shut for good, target + the way it faced, seed 1 one of a crowd. DUP_GUEST: one more for a moment, from origin
    // to target, scale how high it goes, seed its ArmPose | ticks << 12.
    DUP_SPLIT(24), DUP_HOME(26), DUP_FALL(34), DUP_GUEST(64),
    // DUP_FAN: a cut-paper fan where a blow lands, one leaf for each of them in it (origin where, target + the way it went; seed
    // leaves - 1 | of how many - 1 << 4 | kind << 8). DUP_FEET: footprints where one is going to be. DUP_HEARTS: hearts from
    // origin to target, seed how many, + 16 lost. DUP_SHARE: a blow passed on from one to the next, seed 1 even shares.
    DUP_FAN(20), DUP_FEET(34), DUP_HEARTS(30), DUP_SHARE(22),
    // DUP_SWATH: the line, arms linked, from origin to target. DUP_CHANGE: two who change places. DUP_STAIR: up over their own
    // backs. DUP_RING: Scatter's ring (scale its radius, seed 1 harmless); DUP_NET: arms linked over somebody; DUP_ROW: the row
    // that runs on. DUP_HOUSE: a Full House begins (seed how many); DUP_SPILL: a pool spilling out (seed how many).
    DUP_SWATH(30), DUP_CHANGE(20), DUP_STAIR(30), DUP_RING(com.jayptucker.heroesevolved.duplication.DupGeometry.RING_ENDS + 4),
    DUP_NET(com.jayptucker.heroesevolved.duplication.DupGeometry.NET_LASTS + 10), DUP_ROW(26), DUP_HOUSE(40), DUP_SPILL(40),
    // DUP_WALL: shoulder to shoulder (scale how many, seed 1 only for a blow). DUP_NOW: Everybody, Now. DUP_CORD: tied to
    // whoever keeps them, seed its entity id (-1 tied with nobody).
    DUP_WALL(com.jayptucker.heroesevolved.duplication.DupGeometry.WALL_LASTS + 8), DUP_NOW(36), DUP_CORD(com.jayptucker.heroesevolved.duplication.DupGeometry.TAKES + 10),
    // The great ones: Chain Reaction, Doubling, Pile On (scale the foe's size, seed its id), Arm in Arm (scale its radius),
    // Plus One (bound to each friend), and the awakening (seed 1 with somebody there).
    DUP_CHAIN(com.jayptucker.heroesevolved.duplication.DupGeometry.CHAIN_ENDS + 12), DUP_TIDE(com.jayptucker.heroesevolved.duplication.DupGeometry.TIDE_ENDS + 10),
    DUP_PILE(com.jayptucker.heroesevolved.duplication.DupGeometry.PILE_ENDS), DUP_ARMS(com.jayptucker.heroesevolved.duplication.DupGeometry.ARMS_LASTS + 10),
    DUP_PLUS(com.jayptucker.heroesevolved.duplication.DupGeometry.PLUS_LASTS + 10), DUP_WAKE(com.jayptucker.heroesevolved.duplication.DuplicationWakes.RELEASES + 6),
    // Mirage (mirage/*, drawn by MirageArt), the same way. The lies themselves are synced on their own (LiePayload) and drawn live (MirageBody).
    // On a body for as long as the seed says: MIR_STUMBLE, MIR_FLAT, MIR_DOWN (in a pit whose middle is the target), MIR_FALLING, MIR_DOUBTS, MIR_GIVES_UP.
    MIR_SHAKEN(18), MIR_LANDS(16), MIR_CRIT(20), MIR_STUMBLE(60), MIR_FLAT(120), MIR_DOWN(130), MIR_FALLING(130), MIR_DOUBTS(60), MIR_GIVES_UP(100),
    MIR_BURST(24), MIR_STAMP(44), MIR_CLAP(16), MIR_DARE(24), MIR_THROUGH(24), MIR_SHORT(18), MIR_BETWEEN(24), MIR_MENDS(30), MIR_HAY(70),
    MIR_HEAT(34), MIR_BREAKS(40), MIR_NOSE(30), MIR_BACK(28), MIR_THROWN(60), MIR_SEEN(26), MIR_ALONG(26), MIR_PICTURE(40), MIR_VACANT(50), MIR_PAINTED(246), MIR_DAWN(206),
    // Misdirection: MIR_FEINT from the false hand to whoever it is for, seed the move (LEAD, REAR, FINISHER, LOW); MIR_OPENS and MIR_SHUTS from where they stood to where they stand.
    MIR_FEINT(12), MIR_HAMMER(20), MIR_OPENS(20), MIR_SHUTS(18),
    // The Supers. MIR_KNOCK: a blow stopped at the house's wall. MIR_SLIDES: a mark sliding off somebody, seed 1 when half of it turns out to be true.
    MIR_ULT_NOTHING(com.jayptucker.heroesevolved.mirage.MirageGeometry.NOTHING_ENDS + 24), MIR_KNOCK(18), MIR_ULT_FINE(com.jayptucker.heroesevolved.mirage.MirageGeometry.FINE_ENDS + 20), MIR_SLIDES(26),
    // The awakening: the wall they didn't know they had told, and the hand going through it.
    MIR_AWAKEN(60), MIR_TOUCH(40),
    // Electrokinesis, held Ride the Lightning (electro/LivingBolt), drawn by CircuitArt and bound to the rider: ELECTRO_BECOME they come
    // apart, target a step along the look; ELECTRO_REFORM they are somebody again, target back along the way they came.
    ELECTRO_BECOME(26), ELECTRO_REFORM(20),
    // Electrokinesis and Vibe in the hands of a gifted mob, Peter or Sylar (gifted/MobCircuit, MobVibe): the players' own warnings at a
    // slower pace, since what they warn of takes longer to land. GIFT_STRIKE_WARN the leader stepping down to a marked spot;
    // GIFT_RIFT_ZONE Rift Fall's ring filling.
    GIFT_STRIKE_WARN(33), GIFT_RIFT_ZONE(29),
    // Space-Time made again (time/Seconds and the rest, drawn by SecondArt). SECOND_TAKEN: a mark flies from who it was (origin) to who
    // took it (target, bound to them), scale how many they have now. SECOND_GIVEN: one goes to a friend (bound to them) and turns round
    // them for scale seconds, or until it is spent (0: it is used as it gets there). SECOND_SPENT: a blow stopped an inch short, at
    // origin, facing target.
    SECOND_TAKEN(26), SECOND_GIVEN(20 * 30 + 12), SECOND_SPENT(18),
    // TIME_TOUCH: two fingers stopped dead on somebody (origin, pushing toward the other way from target), scale how hard.
    // TIME_SLIP: Not There, from origin to target.
    TIME_TOUCH(14), TIME_SLIP(14),
    // TIME_THIRTEENTH: it strikes, bound to whoever struck it. TIME_OWED: and stands still for them after, scale the seconds.
    TIME_THIRTEENTH(50), TIME_OWED(500),
    // TIME_CUTS_LAND: every cut hanging happens to this one (bound), scale how many. TIME_THOUGHT: nothing that hits them (bound) has yet.
    TIME_CUTS_LAND(20), TIME_THOUGHT(com.jayptucker.heroesevolved.time.TimeNodes.THOUGHT),
    // What the rest of the power says with (TimeEffects turns its old cues into these). TIME_HOLE: somebody went from origin to target.
    // TIME_TAKES: something takes hold, scale how wide. TIME_BURST: a moment breaks open. TIME_ROAD: one stretch of a road back, scale how
    // far back (0 to 20). TIME_ARRIVE: the end of one. TIME_PULSE: the clock where time is changed, scale its reach, seed 1 if it stopped.
    TIME_HOLE(16), TIME_TAKES(24), TIME_BURST(20), TIME_ROAD(26), TIME_ARRIVE(26), TIME_PULSE(16),
    // A Singularity (time/SingularityService, drawn by TimeWellArt), origin where it is, target a block along the way it leans. TIME_WELL
    // until TIME_WELL_SHUT, the same two places: scale how far it throws, or under 1 if it only goes out.
    TIME_WELL(com.jayptucker.heroesevolved.time.SingularityService.LIFETIME + 4), TIME_WELL_SHUT(26),
    // TIME_DIAL: the marks behind somebody who has this power and isn't a player (time/MobSeconds), scale how many, told again at each change.
    TIME_DIAL(260),
    // The Sky Shield's dome (helix/MeteorDeflector, drawn by SkyArt), origin its lens, target the lens moved out as far as the dome
    // stands. SKY_BUBBLE: how much it covers, shown when it is set down, used or widened. SKY_HOLDS: the sun's heat running off it.
    SKY_BUBBLE(200), SKY_HOLDS(90),
    // A Launch Pad throwing somebody (ore/LaunchPadBlock, drawn by SkyArt): origin the pad, target a block the way it throws, scale how many
    // pads there were in the row.
    PAD_THROW(16),
    // A flask breaking (ore/Flasks, drawn by FlaskArt): origin where, target its reach away, scale 1 + which of the four it was. Each holds as
    // long as its Kind says.
    FLASK(220),
    // Eclipse armour's Totality (helix/Totality, drawn by TotalityArt), bound to whoever wears it, scale how far it reaches. TOTALITY is told
    // again while it is on, until TOTALITY_ENDS.
    TOTALITY(90), TOTALITY_ENDS(26),
    // The same with a Ringfire Core in the chestplate: a ring of fire carried instead of the dark (TotalityArt too).
    RINGFIRE(90), RINGFIRE_ENDS(26),
    // Somebody taking a ring of fire's light (events/Ringlight; RinglightArt), bound to them, origin their feet: the ring closes round them.
    RINGLIT(34),
    // The door of Peter's shop (worldwalking/ShopDoor; WorldwalkingDoorArt): origin the middle of its sill, target a block the way in, scale
    // ShopDoor.WHOLE or LIGHT (round the one that is really there). KEY: drawn in the air by the shards of whoever turns it (seed their
    // id), as long as it takes. DOOR: standing, told again while it does (seed for how many ticks it has). SHUT: gone.
    WW_SHOP_KEY(com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.KEY_TURNED + com.jayptucker.heroesevolved.worldwalking.WorldwalkingGeometry.KEY_WAITS + 20), WW_SHOP_DOOR(16), WW_SHOP_SHUT(24),
    // What a relic does for whoever its power isn't (relic/RelicMoves, on RelicGeometry's clock; RelicArt), each bound to them, origin their feet.
    // APART: loose, until a blow has gone THROUGH. NEEDLE: read and then followed, target the friend it points at, seed their id. LENS: once round,
    // target a block the way it starts, scale how far it reaches.
    RELIC_APART(com.jayptucker.heroesevolved.relic.RelicGeometry.APART_LASTS), RELIC_THROUGH(com.jayptucker.heroesevolved.relic.RelicGeometry.APART_PASSES + 12),
    RELIC_NEEDLE(com.jayptucker.heroesevolved.relic.RelicGeometry.NEEDLE_SETTLES + com.jayptucker.heroesevolved.relic.RelicGeometry.NEEDLE_MOST), RELIC_LENS(com.jayptucker.heroesevolved.relic.RelicGeometry.LAMP_TICKS),
    // Pyrokinesis remade (pyro/Embers and the moves; drawn by EmberArt). DARK: a foe gone dark, bound to it, told again every ten ticks:
    // target (how long it has been, when it turns blue, when it is out), scale its height, seed how often it was stoked. STARVE: a flame
    // leaving origin for the mouth of whoever breathes in (bound to them; scale the size of what it left). OUT: it went out by itself.
    // DRAG: the air dragged in round a burst, scale how far. BACKDRAFT: the burst (scale its radius, blue added).
    PYRO_DARK(13), PYRO_STARVE(12), PYRO_OUT(20), PYRO_DRAG(10), PYRO_BACKDRAFT(26),
    // INHALE: the long breath in, origin the mouth, target its far end, scale 2 all the way round. PUFF: a breath out that lights nothing.
    // PIN: a spear stuck in somebody (bound). SPARK: one spark flying origin to target. HOOP: a ring of fire rolling on its edge. LID: shut.
    PYRO_INHALE(8), PYRO_PUFF(12), PYRO_PIN(24), PYRO_SPARK(8), PYRO_HOOP(3), PYRO_ROLL(3), PYRO_LID(18),
    // WALL: a length of standing fire origin to target (seed how long). BLACK_SUN: hung at origin over target, scale its reach, seed its age.
    // TRAIL: exhaust hanging in the air, dark (scale 1) or going up (2). SMOULDER: a dark torch. SMOKE: what a burst leaves, scale its size.
    PYRO_WALL(110), PYRO_BLACK_SUN(9), PYRO_TRAIL(120), PYRO_SMOULDER(22), PYRO_SMOKE(90),
    // RUNAWAY, PUFFED: the overcharge starting and what it costs. FLUE: a burst gone up a shaft. SEEN: a foe seen by its cracks through the
    // smoke, private. PILLAR: Pillar of Flame, going out and coming back.
    PYRO_RUNAWAY(30), PYRO_PUFFED(40), PYRO_FLUE(28), PYRO_SEEN(12), PYRO_PILLAR(44),
    // Hydrokinesis remade (hydro/Waters and the moves; drawn by WaterArt; scale 32 or more is thin water, HydroGeometry.THIN). CRACK: a
    // rope of it thrown origin to target. PAST: a strike that goes past a foe and curls round (scale 2 the other way). HAUL: it has hold
    // of them (bound) and draws back to origin. ROUND: all the way round whoever it is bound to, scale how wide.
    HYDRO_CRACK(12), HYDRO_PAST(12), HYDRO_HAUL(18), HYDRO_ROUND(12),
    // RING_MARK, RING: where it will break down, and breaking (scale the radius). BREAK: a wave falling over (scale half its width). SLICK: a wet
    // way. DASHED: it has gone through somebody (bound). CAUGHT: it closes round somebody. SHATTER: ice let go. ICED: a blow that froze.
    HYDRO_RING_MARK(10), HYDRO_RING(16), HYDRO_BREAK(18), HYDRO_SLICK(120), HYDRO_DASHED(12), HYDRO_CAUGHT(16), HYDRO_SHATTER(16), HYDRO_ICED(12),
    // TIDE: High Tide coming in over the ground (scale how far; seed 1 while it lasts). EBB: out again. STEAM: some of it boiled off.
    HYDRO_TIDE(30), HYDRO_EBB(26), HYDRO_STEAM(24),
    // ARM: one arm's slap. ALL_ARMS: eight at once. INK: black water, scale its reach. FETCH: two long arms out and back (bound to what they fetch).
    HYDRO_ARM(10), HYDRO_ALL_ARMS(16), HYDRO_INK(14), HYDRO_FETCH(24),
    // DROWN: up to the neck in it (bound, scale the height). PLUG: down a hole at origin and up at target. MEND: it runs up a friend and off.
    HYDRO_DROWN(62), HYDRO_PLUG(18), HYDRO_MEND(20),
    // KNOT, ROPE: tied to the puddle. LIVE: lightning along it. SELF: water left standing in somebody's shape (seed them). SPIRIT: it closes
    // over them and lets them up. TOWED: the way it takes them. TINT: something in the water (seed the colour). SKIP: a skip across a pond.
    HYDRO_KNOT(16), HYDRO_ROPE(12), HYDRO_LIVE(9), HYDRO_SELF(100), HYDRO_SPIRIT(40), HYDRO_TOWED(16), HYDRO_TINT(20), HYDRO_SKIP(10),
    // Geokinesis remade (phasing/Pits and the moves; drawn by EarthArt; the block's id in the seed; its holes are drawn live by PitArt).
    // BROKEN: Broken Ground, everything round them in slabs (scale how far, and half more while it lasts). QUAKE: one wave of the
    // Earthquake going out (scale how far).
    EARTH_BROKEN(30), EARTH_QUAKE(24),
    // Cryokinesis remade (cryo/Stills and the moves; drawn by StillArt; the stills themselves are drawn live from StillPayload).
    // CALM: dead calm, everything near them stopped (bound, scale its radius; seed 1 for the end). BREATH: off two fingers, origin to
    // target (scale how wide). KNOCK: one crack running origin to target. GROW: ice growing where it's told (origin to target). SNOW:
    // it comes down round target (scale its radius). FRONT: a front of it rolling origin to target.
    CRYO_CALM(20), CRYO_BREATH(12), CRYO_KNOCK(12), CRYO_GROW(14), CRYO_SNOW(20), CRYO_FRONT(26),
    // Flight remade (flight/FlightMoves; drawn by WindArt: bent lines with no corners, slate for height and late sun for speed). BLOW: a
    // blow landing (origin to the way it threw them, scale its worth). GUST: air going out flat from origin (target which way is up, scale
    // how far). SHOVE: a push of air, origin to target (scale how wide). BOOM: rings about a line (origin, target its way). MARK: where
    // they'll come down (origin the ground, target them, scale how wide). LANDING: they have. SNATCH: a hand closing on somebody.
    FLIGHT_BLOW(14), FLIGHT_GUST(18), FLIGHT_SHOVE(16), FLIGHT_BOOM(20), FLIGHT_MARK(44), FLIGHT_LANDING(26), FLIGHT_SNATCH(12),
    // STILL: a column of air that isn't moving (origin the ground, target its top; a second beat at a time). WARM: warm air going up, for a
    // flyer alone. LINE: the line they've just flown, left standing. FIRE: a twister that's been through something burning.
    FLIGHT_STILL(24), FLIGHT_WARM(44), FLIGHT_LINE(100), FLIGHT_FIRE(10),
    // Induced Radioactivity remade (radiation/RadiationMoves; drawn by CoreArt: rings on their way out, orange for what's in them, white
    // for what's coming out, sick green for what's in somebody else). CONE: out of the hands, origin to target (scale its half-width at
    // the end; seed 1 held, 2 and 3 out of the back, 4 a side vent, 5 down). FRONT: a wave rolling origin to target (seed 1: a pulse's).
    // RAY: a line (scale how thick; seed 0 a lance, 1 re-sent while held, 2 a branch). JET: out of the feet, origin to target. RING:
    // along the ground (scale how far). BURST: it goes off (scale how far). HOT: hot ground, re-sent each second (scale how far).
    RAD_CONE(14), RAD_FRONT(18), RAD_RAY(10), RAD_JET(16), RAD_RING(18), RAD_BURST(28), RAD_HOT(32),
    // DOME: out of all of them (scale how far; seed 1 coming back in, 2 a Dead Zone). BELL: dropping origin to target, and standing.
    // GATHER: drawn in to origin (scale from how far). DRAW: a stream, origin to target (seed 1 a blast going in, 2 going out to a
    // friend). PRINT: a hand, left on somebody. EARTHED: let down into the ground.
    RAD_DOME(24), RAD_BELL(54), RAD_GATHER(14), RAD_DRAW(20), RAD_PRINT(24), RAD_EARTHED(20),
    // PIECE: a piece of the Core, origin to target (scale its size; seed whose it is, twice over, and one more if it's lying there). MARK: where one's waiting (scale how far). SICK:
    // a dose going down in a body (scale how deep). PASS: it goes on to the next, origin to target. SKIN: Lead Skin (scale its seconds).
    // CARRIER: somebody pointed at (scale its seconds).
    RAD_PIECE(16), RAD_MARK(12), RAD_SICK(24), RAD_PASS(14), RAD_SKIN(160), RAD_CARRIER(120),

    // Invisibility remade (invisibility/Panes, client/effects/setpiece/PaneArt); the panes themselves are told by PanePayload. NOBODY:
    // all of it gone for a while (bound to them). DOWN: on their face (bound, scale seconds). PLATE: one thrown (bound to the thrower;
    // origin the hand, target as far as it'd go; friends only). SMACK: something's met one (target the way it went). WAVE: a wall of
    // them shoved (scale half its width; friends only). GOES: one goes off (scale its reach). PULL: all drawn in to the origin (scale
    // from how far). SPLINTER: one piece of one, to whoever it finds. CHUTE: opened over them (bound). ORBIT: one that goes round them
    // (bound, scale seconds). MITT: round a fist (seed 0), a head (1) or all of them with snow in it (2); bound, scale seconds. FOUND:
    // what's been found of a shelter's shell (bound; target's height above the origin the share; scale its radius). KEPT: a blast kept in
    // a ball (scale seconds, or minus the seconds it takes to get to the target). HIDDEN: where a hidden thing is (scale seconds; friends
    // only). SUNBEAM: through a pane to a point. SQUEEZE: one each side of them (target a side, scale height; friends only). EDGE: one
    // turned sideways, going through (scale its ticks; friends only).
    FORCE_NOBODY(30), FORCE_DOWN(44), FORCE_PLATE(22), FORCE_SMACK(14), FORCE_WAVE(16), FORCE_GOES(22), FORCE_PULL(18), FORCE_SPLINTER(8), FORCE_CHUTE(16),
    FORCE_ORBIT(104), FORCE_MITT(124), FORCE_FOUND(24), FORCE_KEPT(104), FORCE_HIDDEN(604), FORCE_SUNBEAM(30), FORCE_SQUEEZE(16), FORCE_EDGE(10),

    // Regeneration remade (regeneration/RegenMoves, client/effects/setpiece/RegenArt). A seed that says what a thing's made of has a bit
    // for each Growth. BLOW: one lands (target the way it went). STUCK: barbs left in them (bound, scale their height). THUMP: a heart,
    // hard, over the ground (scale its reach). KNIT: blood goes back in, and it shuts (bound, scale their size). THROWN: a piece of them,
    // origin to target (scale its ticks). SLAM: down on it (scale its reach). TORN: a bit left behind (target the way they went). OUT:
    // everything that was in them comes out (bound, scale how much). LENT: grown on somebody else (bound, scale seconds). RAIN: from
    // the origin down to the target (scale half its width). LIMB: an arm on the ground, lying toward the target (scale seconds). ARM: one
    // thrown, to the target, and back if the seed says so (scale its ticks). PLANT: feet in the ground (bound, scale seconds). BOND: a
    // thread to a friend (bound to them, seed whose it is, scale seconds). HUSK: the skin they left (bound to it, scale seconds). BURST:
    // everything on them goes at once (scale its reach).
    REGEN_BLOW(16), REGEN_STUCK(62), REGEN_THUMP(18), REGEN_KNIT(16), REGEN_THROWN(24), REGEN_SLAM(28), REGEN_TORN(16), REGEN_OUT(20), REGEN_LENT(604), REGEN_RAIN(20),
    REGEN_LIMB(304), REGEN_ARM(44), REGEN_PLANT(84), REGEN_BOND(204), REGEN_HUSK(124), REGEN_BURST(26),
    // Shapeshifting remade (client/effects/setpiece/PartArt; what's grown on them is client/PartLayer's). Seeds start with the PartKind.
    // BLOW: one lands (origin where, target the way, scale how big, seed kind, 16 fresh, 32 it puts them on their back). REACH: a part a
    // long way from whoever's it is, there and back (bound to them, origin the hand, target what it's after, scale its ticks, seed kind,
    // 16 the other arm, 32 it stays and pulls them after it, 64 it comes back with something, 128 out of the neck). THUD: somebody heavy
    // comes down (scale how wide). KICKOFF: off the ground (seed kind). PIN: eight legs over somebody (bound, scale their width). SHELL:
    // shut round a friend (bound, scale seconds, seed kind). CLANG: something bounced off (target where from). SPLAT: jelly on the ground
    // (scale how wide, seed 1 it was hot). SHRIEK: rings out of a mouth (origin it, target how far). SWISH: a tail round (scale how far,
    // target ahead). HERD: everything they've ever met, going past them (scale how wide). LEND: a part goes across to a friend (bound to
    // them, seed kind). BLANK: nobody's home (bound).
    SHIFT_BLOW(16), SHIFT_REACH(18), SHIFT_THUD(20), SHIFT_KICKOFF(16), SHIFT_PIN(32), SHIFT_SHELL(28), SHIFT_CLANG(12), SHIFT_SPLAT(26), SHIFT_SHRIEK(16), SHIFT_SWISH(12),
    SHIFT_HERD(30), SHIFT_LEND(14), SHIFT_BLANK(24),
    // Sonic Resonance remade (sonic/Notes, client/effects/setpiece/NoteArt); the notes, their rings and the walls themselves are told by
    // NotePayload and SoundWallPayload. MEND: a chord's ring has reached a friend. CRACK: rings (scale) crossing on somebody (bound), from
    // their feet to the top of them. STOPS: a shot stopped dead, and which way it was going. RIDE: a ring carrying somebody (bound) from one
    // place to another, for scale ticks. ENCORE: everything they've sung, again (scale 3), Crescendo (2), or all of it stopped (less than .1).
    // SENT: a note on its way to where it'll hang. LISTEN: a listening going out scale blocks, or down to the target. FAR: one voice, and
    // which way. MISSED: a blow that was heard coming, and who swung it.
    NOTE_MEND(14), NOTE_CRACK(18), NOTE_STOPS(12), NOTE_RIDE(26), NOTE_ENCORE(26), NOTE_SENT(12), NOTE_LISTEN(26), NOTE_FAR(26), NOTE_MISSED(14),
    // TURNS: one's been turned round (the target's above it: its rings run in) or up (scale 2). HOLDS: one holding somebody (bound), scale wide.
    // MEETS: where Crescendo's rings are going to be, in scale ticks. BAR: a crossing that stays (Standing Wave's cage), for twice scale ticks.
    // CLAP: the fighting's hands and feet, and which way.
    NOTE_TURNS(16), NOTE_HOLDS(22), NOTE_MEETS(44), NOTE_BAR(120), NOTE_CLAP(12),
    // LAMP: on red round them, scale how far; its light itself is client/effects/RedshiftView's, with a runner's.
    RELIC_LAMP(com.jayptucker.heroesevolved.relic.RelicGeometry.RED_TICKS),
    // Superspeed made again (speed/Wake; drawn by client/effects/setpiece/TowArt). TAKES: somebody falls in (target the runner; bound to
    // them; scale how wide). HITS: two bodies, or a body and a wall (target the way it was going; scale). SKID: a stretch of burnt line on
    // the ground, from where to where. CANT_STOP: it starts (bound). THROWN: one on its way (target where it's heading; bound).
    // HANGS: one hanging in Perception, and an arrow the way it'll go (re-sent). STOP: they stopped here, going that way (scale 1 and up,
    // -1 eased off). DOWN: a column of air going down. WHIP: a hairpin (scale 1 or 2, the side). DASH: from there to there.
    WAKE_TAKES(14), WAKE_HITS(16), WAKE_SKID(70), WAKE_CANT_STOP(40), WAKE_THROWN(22), WAKE_HANGS(14), WAKE_STOP(50), WAKE_DOWN(36), WAKE_WHIP(28), WAKE_DASH(20),
    // WINDS: winding up on the spot (re-sent; scale how far, 0 to 1). OFF: out of the blocks. ROUND: once round somebody. CLAP: a wall of
    // air. WEDGE: the air going first (re-sent, bound). TIDY: a draught inwards (scale how far). LAP: everybody to the middle. TOP: out
    // through the top (target how high). RING: a ring of wind (re-sent; scale its radius). TIGHT: a close one round somebody (bound).
    // SECOND: the other ring (re-sent; scale 2 a tornado). STEP: a foot on something hanging. LOOK: Second Look. BOW: a wall of water.
    WAKE_WINDS(8), WAKE_OFF(32), WAKE_ROUND(16), WAKE_CLAP(26), WAKE_WEDGE(8), WAKE_TIDY(28), WAKE_LAP(30), WAKE_TOP(36), WAKE_RING(9), WAKE_TIGHT(34),
    // WORLD: what comes back with somebody who's been right round it: sand, snow, leaves, and a penguin.
    WAKE_SECOND(9), WAKE_STEP(12), WAKE_LOOK(24), WAKE_BOW(7), WAKE_WORLD(110),
    // Telepathy made again (telepathy/Thoughts; drawn by client/effects/setpiece/ThoughtArt). A thought is a loop of light; its kind
    // (telepathy/ThoughtKind) is packed in the scale as 1 and up. LOOK: a pinch of nothing opening over somebody (target their head;
    // bound). DEEP: a hand going into it, up to there (scale how far in, 0 to 1). PLUCK: one of them drawn out and across to the hand
    // (from the head, to the hand). GIVE: the same the other way, and in at the temple. RING: everybody round about them, all at once
    // (scale how far). WAKE: a mind waking up again (bound). NOISE: everything they're holding, let go at once. DROPS: one falling.
    MIND_LOOK(14), MIND_DEEP(10), MIND_PLUCK(14), MIND_GIVE(12), MIND_RING(20), MIND_WAKE(10), MIND_NOISE(30), MIND_DROPS(24),
    // LYING: one on the ground waiting for a foot (re-sent every 20). STEPPED: and it's found one. PASSES: from one of them to another,
    // no hand in it. WATCH: an eye kept on something (scale how big). WAY: a stretch of the way somebody knows (re-sent every 60).
    // TIP: where whatever they were thinking of is.
    MIND_LYING(24), MIND_STEPPED(14), MIND_PASSES(10), MIND_WATCH(20), MIND_WAY(70), MIND_TIP(60),
    // The fighting: TAP, two fingers on a forehead; PALM, flat on a temple; WRIST, a wrist turned over; WORD, said into its face; LEAN,
    // out of the way of it already; COUNTER, and it's no idea what it was doing. STRING: the strings up from a wrist to somebody
    // (re-sent every 4). LOST_YOU: where did you go (over a head; bound).
    MIND_TAP(12), MIND_PALM(14), MIND_WRIST(12), MIND_WORD(22), MIND_LEAN(12), MIND_COUNTER(20), MIND_STRING(6), MIND_LOST_YOU(28),
    // INTO: the way from one head to another while somebody's going along it (scale how far they've got, 0 to 1), or, at 2, while what the
    // other sees comes back (bound to the other; re-sent every 4). JOINED: two of them, and each has what the other was thinking.
    MIND_INTO(8), MIND_JOINED(46),
    // Matter Assembly remade (client/effects/setpiece/AssemblyArt). FLIES: a folded piece from a hand (origin) to where it opens (target),
    // scale one and which of the five. GATHERS: scale of them out of a machine (origin) and to a body or a place (target). LEADS: one
    // machine set another off, a spark along the ground between them. CONE: what a pointing eye sees (origin the eye, target its far end; bound; re-sent
    // every 6). KNOWS: an eye open over somebody whose blow's been seen. LINE: where a spring will land them, dashed. WOUND: a turn's been put on it.
    MATTER_FLIES(18), MATTER_GATHERS(22), MATTER_LEADS(12), MATTER_CONE(8), MATTER_KNOWS(14), MATTER_LINE(4), MATTER_WOUND(16),
    // MARK and DOOR are sent only to those who'd know: whoever an eye sees (scale their height), and a way through (scale its height).
    MATTER_MARK(14), MATTER_DOOR(26),
    // PARRY: a blade came round and was in the way of a hand. BOUNCED: a spring under somebody (scale how hard). SWING: a hinged plate
    // (origin the hinge's foot, target the way it goes, scale how wide, minus if it's shutting). TOPPLE: a plate falling flat on the next.
    // WHEELS: under the feet of somebody riding (bound, re-sent every 6; scale 1 one under each foot, 2 one). RUNS_ON: a bolt's wheel, off along the ground.
    MATTER_PARRY(12), MATTER_BOUNCED(16), MATTER_SWING(12), MATTER_TOPPLE(18), MATTER_WHEELS(12), MATTER_RUNS_ON(16),
    // LOADED: a piece going into a ballista (scale one and which). SUIT_UP and SUIT_DOWN: the Big Machine (bound, scale how many pieces are in
    // it): it's worn for as long as ClientReserves says it is. FIST: one of its (scale the pieces, minus for the left). STAMP: both its feet (scale its reach).
    MATTER_LOADED(20), MATTER_SUIT_UP(24), MATTER_SUIT_DOWN(40), MATTER_FIST(14), MATTER_STAMP(26),
    // Toolbox (bound to the fighter, target the foe or a point ahead): HAMMER, SAW (across, and back), SPANNER, CREEPER, the
    // board under them, SLIDING_DOOR, the plate that opened beside them (origin its foot, target the way it shoved), JACK, a spring under the foe and the big hammer.
    MATTER_HAMMER(14), MATTER_SAW(12), MATTER_SPANNER(16), MATTER_CREEPER(12), MATTER_SLIDING_DOOR(22), MATTER_JACK(26),
    // STUCK: a thrown blade, in whoever it hit (bound, the way it was going), till it comes to bits.
    // WAKE: the first thing they ever make (bound): five pieces in their hands that won't hold, and won't, and then do.
    MATTER_STUCK(22), MATTER_WAKE(76),

    // Telekinesis made again (telekinesis/KineticGeometry; drawn by KineticArt). The hands by their shoulders, and whatever's in them, are ClientFarHands's;
    // these are what a hand does once. WRIST: round somebody's wrist and gone (bound, scale their height). FINGER: one finger (origin where, target whoever's
    // doing it; scale 1 a press, 2 beckoning something home, 3 a tap on the shoulder). SLAP: the flat of one, going that way (scale its size).
    KINETIC_WRIST(14), KINETIC_FINGER(16), KINETIC_SLAP(12),
    // LEAN: two flat hands on somebody, held there (bound to the leaner, scale how far off, re-sent every 6). PLOUGH: the same, along the ground in front of them (bound, once a slide).
    KINETIC_LEAN(12), KINETIC_PLOUGH(18),
    // CLAP: two of them, shut on it (target along the way they came from; scale their size, and 8 for each step up in who's between them). THUNDER: the
    // biggest, and the ring off it. SWEEP: two along the ground from both sides (bound). STRIP: a blade taken off somebody and gone home (bound to them).
    KINETIC_CLAP(18), KINETIC_THUNDER(30), KINETIC_SWEEP(18), KINETIC_STRIP(16),
    // JUGGLE: the two of them going round under what's up there (origin the middle, bound to the juggler, re-sent). ROW: a line of them stood up (scale how many).
    KINETIC_JUGGLE(16), KINETIC_ROW(34),
    // SEDAN: a hand under each side of a boat (bound to it, scale 1 it's flying, 0 it's sat on the water; re-sent). HANDS_UP: a hand round each of somebody's wrists, and up (bound, scale seconds).
    KINETIC_SEDAN(16), KINETIC_HANDS_UP(80),
    // WEIGHTLESS: where nothing weighs anything (scale its radius, re-sent each second). CATCH_ME: a friend, from here to there (bound to them, scale how many ticks it takes).
    KINETIC_WEIGHTLESS(26), KINETIC_CATCH_ME(40),
    // Two of them together. SNOWBALL: it, rolling (bound to whoever was in it first, target its way, scale how wide; re-sent every 4); BURST: and that's the end of it.
    // HAMMER: a friend swung round by the ankles (bound to them, scale how many turns).
    KINETIC_SNOWBALL(8), KINETIC_BURST(26), KINETIC_HAMMER(30),
    // Hidden ones. SHADOWS: a rabbit on a wall. SLING: two hands and what's between them (scale how far it's pulled; over 2, let go). NET: string between
    // two hands (scale 2 if it's flat; re-sent). HIGH_FIVE; GOOD_DOG, a pat; TUG, one end of it (scale who's winning, re-sent every 6).
    KINETIC_SHADOWS(16), KINETIC_SLING(14), KINETIC_NET(16), KINETIC_HIGH_FIVE(20), KINETIC_GOOD_DOG(40), KINETIC_TUG(12),
    // Hands in Pockets. FOREHEAD: a flick of one finger on it (bound). FEET: out from under them. SCRUFF: they pick themselves up by the collar (bound).
    // ARMS_LENGTH: a palm on somebody's forehead for as long as it takes (bound, scale seconds).
    KINETIC_FOREHEAD(16), KINETIC_FEET(14), KINETIC_SCRUFF(16), KINETIC_ARMS_LENGTH(60),
    // EIGHT: all of them opening (bound). LIMP: and then none of them (bound, scale seconds).
    KINETIC_EIGHT(26), KINETIC_LIMP(40),
    // WAKE: the first time. Bound to whoever it's happening to: two hands push themselves up out of the ground beside them. Bound to anything else: one of
    // those round it, holding it up (scale tens of ticks).
    KINETIC_WAKE(96);

    /** Added to {@link #END_HOLE_POWER}'s seed: the power torn out is an empath's, in every gift's colour. */
    public static final int EVERY_GIFT = 1 << 24;

    /** How long it is drawn, in ticks. */
    public final int ticks;

    Piece(int ticks) { this.ticks = ticks; }

    private static final Piece[] VALUES = values();

    public static Piece byId(int id) { return id >= 0 && id < VALUES.length ? VALUES[id] : null; }
}
