package com.jayptucker.heroesevolved.ability;

/**
 * A power's gestures. Named for the arms, which is all most of them move so far; a gesture may pose the whole body (how
 * is in .claude/skills/minecraft-animation/SKILL.md). Sent by ordinal: add new ones at the end, never leave one nothing
 * shows, and bump the protocol in {@code ModPayloads} whenever one is added or removed. {@code tools/pose-audit.py}
 * says which parts each gesture moves, and fails with {@code --check} on one that is never shown.
 */
public enum ArmPose {
    /** Both arms out, palms forward, toward where the player is looking. */
    TWO_HANDS,
    /** Both arms out and trembling with the strain of a sustained power. */
    /** Both arms raised overhead. */
    /** The main hand pressed to the temple in concentration. */
    /** Shapeshifting's awakening (shapeshift/ShapeMotion): curled round a hand at the temple until the change takes,
     *  then unrolled through the new shape (it was the shared TEMPLE). */
    SHIFT_AWAKEN,
    /** Matter Assembly's awakening (assembly/AssemblyMotion): squatting lower to frame a shape it can't yet hold, then
     *  rising with it and checking it (it was the shared TWO_HANDS). */
    MATTER_AWAKEN,
    /** Both arms driven down toward the ground. */
    /** Arms held out and down at the sides as the body sinks into the ground. */
    EARTH_SINK,
    /** A gathered elbow, snapping wrist and drawn-back recovery. */
    FIRE_LASH,
    /** Cupped palms slowly feeding a fire core. */
    FIRE_FORGE,
    /** One palm thrust out along the aim while the other arm braces, then drawn back. */
    FIRE_RELEASE,
    /** Alternating pressure against a sustained cone of flame. */
    FIRE_BREATH,
    /** Draw loose fire inward with alternating open palms. */
    FIRE_SHEPHERD,
    /** Close hands to the chest, then open like rising wings. */
    FIRE_CAUTERIZE,
    /** Gather low, then lift a growing sun overhead. */
    FIRE_SUN,
    /** Sweep a low ember outward into a rising field. */
    FIRE_SWEEP,
    /** Separate a refracted double from between the palms. */
    OPTICAL_SPLIT,
    /** Brush light outward to settle a shared veil. */
    OPTICAL_VEIL,
    /** Cross the hands briefly, then scatter several optical echoes. */
    OPTICAL_DISPERSE,
    /** Alternating palms sustain a fine stream of rime. */
    CRYO_WEAVE,
    /** A low sweep raises sculpted ice. */
    CRYO_SCULPT,
    /** Draw both hands inward around a crystal prison. */
    CRYO_PRISON,
    /** Snap a formed lattice apart. */
    CRYO_SHATTER,
    /** Spread a gathering winter storm out from the body. */
    CRYO_WHITEOUT,
    /** A crouched skate, with a guiding hand and a balancing arm. */
    CRYO_SURF,
    /** Draw a forming crystal lance back, then release it from the leading hand. */
    CRYO_LANCE,
    /** Fold the palms inward to assemble orbiting armor plates. */
    CRYO_GUARD,
    /** Snap both palms toward the ground to send out a ring of cold. */
    CRYO_SNAP,
    /** Alternating hands stitch a growing icy route. */
    CRYO_LOOM,
    /** Cradle a protective shell between open palms. */
    CRYO_SHELTER,
    /** Spread and turn the hands to set a constellation of linked crystals. */
    CRYO_STARS,
    /** Both arms straight along the aim, each hand whipping round its own tight circle into a funnel of wind. */
    WIND_ARMS,
    FLIGHT_COIL, FLIGHT_BRACE, FLIGHT_ROLL, FLIGHT_CLAP, FLIGHT_CAST,
    FIRE_DIVE,
    /** Pyrokinesis (pyro/PyroMotion): Phoenix's release, thrown up with the bird (it was the shared ARMS_RAISED). */
    FIRE_RISE,
    /** Pyrokinesis's awakening: breathing in deeper over the fists until the fire breaks out and throws the arms wide
     *  (it was TWO_HANDS_STRAIN, then ARMS_WIDE on the release). */
    FIRE_AWAKEN,
    ELECTRO_DRAW, ELECTRO_CAST, ELECTRO_STREAM, ELECTRO_CALL, ELECTRO_COIL, ELECTRO_RELEASE,
    /** Invisibility's force fields: palms up behind a lens, a two-handed thrust, a low sweep that lays a span,
     *  an open hand sealing a bubble, a closing fist, and arms gathering then flung wide for Force Nova. */
    FORCE_SHIELD, FORCE_PUSH, FORCE_BUILD, FORCE_BUBBLE, FORCE_CRUSH, FORCE_NOVA,
    /** Electrokinesis: arms flung back as the body becomes the bolt (Ride the Lightning); palms cupped round a
     *  forming orb, then pushed out (Ball Lightning); a braced, straight-armed lance (Arc Lance); a palm laid on
     *  metal (Circuit Thread); fists clenched at the sides as current floods the body (Overcharge); a palm driven
     *  down into the ground (Ground Sink); a two-finger point that plants an anchor (Arc Lattice). */
    ELECTRO_RIDE, ELECTRO_CUP, ELECTRO_LANCE, ELECTRO_OVERCHARGE, ELECTRO_GROUND, ELECTRO_POINT,
    /** Superspeed's skills: a boxer's guard (Reflex Focus), arms flung low and flickering (Speed Mirage), a fist
     *  driven through (Momentum Strike), a javelin throw (Lightning Throw), an arm round someone's shoulders
     *  (Slipstream Rescue) and open hands held perfectly still (Perception). */
    SPEED_GUARD, SPEED_SPLIT, SPEED_LUNGE, SPEED_THROW, SPEED_ESCORT, SPEED_STILL,
    /** Empathic Mimicry: an open palm laid on someone to keep their power; a hand drawn to the heart, then opened,
     *  to switch which remembered power answers. */
    MIMIC_TOUCH, MIMIC_SHIFT,
    /** Sonic Resonance (sonic/SonicMotion, client/SonicPoses). The breath: CRY, thrown out of the ribs; SCREAM, braced and shaking (held); VAULT,
     *  down at the ground; DIVE, a palm at the ground all the way (held); GATHER, everything they've got, drawn in (held), and RELEASE, all of it
     *  out; CUP, a needle through both hands; HOWL, low and wide; SING, arms opened. The note: PLUCK, one set ringing; CONDUCT, a beat given. The
     *  push: WALL, palms up flat; SHOVE. The hush: LISTEN, a hand to the ear; HUM (held); HUSH, a finger to the lips. */
    SONIC_CRY, SONIC_SCREAM, SONIC_PLUCK, SONIC_WALL, SONIC_SHOVE, SONIC_VAULT, SONIC_DIVE, SONIC_GATHER,
    SONIC_RELEASE, SONIC_CUP, SONIC_HOWL, SONIC_LISTEN, SONIC_HUM, SONIC_HUSH, SONIC_CONDUCT, SONIC_SING,
    /** Geokinesis, striking the ground itself (phasing/QuakeMotion): a fist driven into it, both palms sweeping it up,
     *  forearms crossed and braced, and a stomp into a wide, rooted stance. */
    QUAKE_PUNCH_DOWN, QUAKE_UPHEAVAL, QUAKE_BRACE, QUAKE_ROOT,
    /** Regeneration. The core: hands pressed to the wound, then flexed out (Rapid Mending); a palm offered up (Blood
     *  Gift) and held out with the other hand gripping the forearm (Blood Stream); chest out, arms spread low, daring it
     *  (Indestructible), arms flung up (Freefall) and fists driven down on landing; arms opened to draw friends in (Blood
     *  Bond) and hands pulled to the chest then thrown open (Pay It Back); a hand pressing into a friend (Second Life).
     *  The skills: a cut palm flung across (Bloodletting), a palm drawing a wound in (Take the Wound), fists clenched and
     *  flexed (Adrenal Rush), fists tensed at the sides (Adaptation), an arm pushing up off the ground (getting up from
     *  Play Dead) and both hands pumping down (Revive's chest compressions). Last, arms out, palms open, daring
     *  them to try. */
    REGEN_MEND, REGEN_OFFER, REGEN_STREAM, REGEN_BRACE, REGEN_LEAP, REGEN_LAND, REGEN_EMBRACE, REGEN_PAYBACK, REGEN_INJECT,
    REGEN_FLING, REGEN_DRAW, REGEN_PUMP, REGEN_HARDEN, REGEN_RISE, REGEN_COMPRESS, REGEN_DEFY,
    /** What Telepathy had already: two fingers at the temple; both hands out over the strings; a sharp two-fingered point (Drop It);
     *  fingers at both temples, head bowed (Far Hearing); hands turning something small over (Daydream); an open palm held out, the other
     *  hand on the heart (Persuasion); a palm passed slowly before the eyes (Memory Walk); palms raised, then pressed out toward friends
     *  (Hive Link). The rest of it is MIND_, at the end. */
    TELE_READ, TELE_PUPPET, TELE_COMMAND, TELE_LISTEN, TELE_WEAVE, TELE_PERSUADE,
    TELE_MEMORY, TELE_HIVE,
    VIBE_PALM, VIBE_OPEN, VIBE_READ, VIBE_GUARD, VIBE_LOCK, VIBE_CROSS, VIBE_STEP,
    /** Space-Time's skills. A palm thrust out, fingers spread, that closes into a fist as the clock locks (Selective
     *  Stasis); a raised hand that snaps its fingers (the stasis released); a palm pressed down toward the ground (an
     *  anchor planted); a hand drawn to the chest and flicked open like a pocket watch (recall); a hand at the chest
     *  turning a crown backward (Second Chance); both hands framing a point ahead (Stasis Seal); one arm swept forward
     *  (the seal thrown); a blade drawn from the opposite hip and slashed across (Moment's Edge); a hand that twists a
     *  crown forward and flicks it at the target (Fast Forward). */
    TIME_HALT, TIME_SNAP, TIME_PLANT, TIME_RECALL, TIME_WIND, TIME_FRAME, TIME_THROW, TIME_DRAW, TIME_TURN,
    /** Geokinesis's gestures outside its earthbending stance: fists clenched low at the sides, braced (brace); both arms
     *  flung out and down as the weight is let go (burst); a palm pressed down at a distant point (press); both hands
     *  pressed down and closed together (close); a hand thrust straight up to grab (grasp). */
    DENSITY_BRACE, DENSITY_BURST, DENSITY_PRESS, DENSITY_CLOSE, DENSITY_GRASP,
    /** Firebending. The lead fist driven out along the aim while the rear hand guards the chin (jab); the rear fist
     *  driven through as the lead pulls back (cross); the rear leg swung round at hip height, arms flung out for balance
     *  (roundhouse); dropped low on one leg, the other swept round in a full turn, hands to the ground (sweep kick); a
     *  palm thrust out against the direction of travel, feet tucked (jet step); arms thrown up and back as the legs
     *  kick over in a backflip (flip kick). */
    FIRE_JAB, FIRE_CROSS, FIRE_KICK, FIRE_SWEEP_KICK, FIRE_STEP, FIRE_FLIP,
    /** Shapeshifting. Two fingers at the temple, the other arm folded under the elbow, while a creature is studied
     *  (study); one palm drawn down over the face as the plates start to climb (sweep); an open palm laid on a creature
     *  to learn its shape (touch). */
    SHIFT_STUDY, SHIFT_SWEEP, SHIFT_TOUCH,
    /** Shapeshifting's Lunge: the arm thrown straight along the aim as it lengthens, the other drawn back. */
    SHIFT_LUNGE,
    /** Shapeshifting's tricks: shoulders rolled back as you step out of a shell (shed, also when a disguise bursts off);
     *  a flat palm raised between you and your attacker like a mirror (reflect); arms flung wide as the nightmare rears
     *  (nightmare). */
    SHIFT_SHED, SHIFT_REFLECT, SHIFT_NIGHTMARE,
    /** Shapeshifting's classes and signature: forearms crossed over the chest as plates lock on (guard); both fists
     *  driven down for Apex Form's slam (slam). */
    SHIFT_GUARD, SHIFT_SLAM,
    /** Electrokinesis's fighting style. The lead fist snapped out with the fingers opening as the spark leaves (jab);
     *  the rear fist driven through (cross); both palms swung in and slammed together in front of the chest
     *  (Thunderclap); dropped to one knee with the palm driven into the floor (Grounding Strike); the body flicked
     *  sideways, both arms trailing (Arc Step); arms swept back and the body thrown backward (Flashback). */
    ELECTRO_JAB, ELECTRO_CROSS, ELECTRO_CLAP, ELECTRO_SLAM, ELECTRO_STEP, ELECTRO_FLASH,
    /** Electrokinesis's line (electro/ElectroMotion, client/ElectroPoses): the palm flat on the floor that closes it, leaning
     *  back against both ends of it, drinking it home hand over hand, both palms feeding a machine, the arc dragged open
     *  between them, setting somebody's heart going, walking it, and dragging one along the floor behind. */
    ELECTRO_SHORT, ELECTRO_KEEP, ELECTRO_DRINK, ELECTRO_FEED, ELECTRO_FLASH_ON, ELECTRO_JUMP, ELECTRO_WIRE, ELECTRO_TRAIL,
    /** Hydrokinesis's kit, all flowing arcs from the shoulder rather than straight thrusts. The main arm drawn high and
     *  back and cracked down along the aim (Water Whip); the arm flung out, then hauled back to the chest (snare); both
     *  arms swept low and heaved up and forward together (Crashing Wave); arms held out and circling slowly, palms open,
     *  as the arms of water turn (Octopus Form); both arms flung out at once (the burst); a surfer's stance, arms out for
     *  balance (Wave Rider); arms thrown up as the body leaves the crest (leap); both arms raised and circling overhead
     *  (Maelstrom). */
    WATER_WHIP, WATER_HEAVE, WATER_OCTOPUS, WATER_BURST, WATER_SURF, WATER_LEAP, WATER_CALL,
    /** Waterbending. The lead hand flicks a lash from the hip up and out (lash); the rear hand sweeps a backhand across
     *  (backhand); both hands drawn back and thrust forward, fingers spread, throwing daggers (Ice Daggers); a low crouch,
     *  arms sweeping round (Water Wheel); one palm pushed down and back as the body skates (Flow Step); arms flung up and
     *  back through a backflip (Geyser Vault). */
    WATER_LASH, WATER_BACKHAND, WATER_DAGGERS, WATER_WHEEL, WATER_FLOW, WATER_VAULT,
    /** Hydrokinesis's skills and classes: both palms pushed forward together (Pressure Jet); palms turned up and lifted
     *  (Geyser, Tide Wall, Water Spout, Rain Call); hands cupped at the chest, then pressed out toward the target (Healing
     *  Water, Healing Spring). */
    WATER_PUSH, WATER_RAISE, WATER_HEAL,
    /** Shared fighting-style poses (combat/ComboStyle), used by Superspeed, Cryokinesis, Geokinesis, Regeneration,
     *  Invisibility and Telekinesis, each with its own art: a lead jab and a rear cross from a guard; both fists pumping
     *  too fast to follow (flurry); a lead hook round the side; a rear haymaker swung from behind the shoulder; a rising
     *  uppercut; both palms driven out (double palm); a palm
     *  pressed to the floor from a crouch (ground); a low slide on one hip, the lead arm reaching ahead (slide); a quick
     *  step sideways, guard up (sidestep); arms out through a full turn (spin). */
    STYLE_JAB, STYLE_CROSS, SPEED_FLURRY, 
    VIBE_GROUND, STYLE_SIDESTEP, CRYO_SPIN,
    /** A palm of fire thrust out (Thermal Shock, the fire half): dropped into a low horse stance, the rear palm thrust
     *  out at the foe, the lead fist drawn back to the hip. */
    FIRE_PALM,
    /** Blur Boxing's skids (speed/SpeedStyle). Back: thrown backward, the body turning side-on as it drops to one knee,
     *  the lead hand dragging on the ground in front and the rear arm flung back for balance, then rising. Left and
     *  right (the way the skid travels): crouched low and leaning away from the slide, the trailing hand flat on the
     *  ground braking, the leading leg out straight and the other arm up for balance. */
    SPEED_SKID_BACK, SPEED_SKID_LEFT, SPEED_SKID_RIGHT,
    /** A runner letting go at speed (speed/SpeedService.skidStop): a hockey stop, the body turned side-on to the run,
     *  crouched and leaning back from it, the rear hand on the ground braking and the lead arm out for balance. */
    SPEED_SKID_STOP,
    /** Vibe channelling a breach (vibe/VibeBreaches): the casting arm held straight out at the tear, palm open and
     *  trembling with the blast, the other drawn back to brace. Re-sent while it opens, so it holds. */
    VIBE_CHANNEL,
    /** Breach Boxing's Breach Hop: both forearms thrown up across the face as the body dives sideways through a tear. */
    VIBE_HOP,
    /** Rift Fall: both arms thrown up at the sky, shaking as they tear it open, then dragged down as the ground gives way. */
    VIBE_RIFT,
    /** Geokinesis's earthbending, after Hung Gar (phasing/). Stance: feet wide, knees bent low, fists chambered at the
     *  hips (the awakening, Heavy Hand, Stone Fortress). Lift: both palms rise from the hips to the chest, drawing a
     *  stone up. Strike: a straight punch from the hip with the body turned behind it. Stomp: the lead knee raised and
     *  driven down, the arms pressing down with it.
     *  Raise: both palms thrust up from low, a pillar. Wall: both forearms brought up together edge-on, a wall. Shove: both
     *  palms driven forward at chest height. Heave: both arms lifting something enormous (held). Slam: both fists brought
     *  down from overhead. Claw: a tiger claw raking forward, fingers hooked. Gauntlet: the arm thrown out straight, fist
     *  closed. Surf: knees bent, arms out for balance (held). Listen: low, palms flat toward the ground (held). Crush: a
     *  raised fist clenched hard. Tent: both arms swept up and apart. Slide: braced side-on, the leading palm low. */
    EARTH_STANCE, EARTH_LIFT, EARTH_STRIKE, EARTH_STOMP, EARTH_RAISE, EARTH_WALL, EARTH_SHOVE, EARTH_HEAVE, EARTH_SLAM,
    EARTH_CLAW, EARTH_GAUNTLET, EARTH_SURF, EARTH_LISTEN, EARTH_CRUSH, EARTH_TENT, EARTH_SLIDE_LEFT, EARTH_SLIDE_RIGHT,
    /** Both palms reaching down toward a filled End portal eye; held while an offering is paid. */
    PORTAL_CHANNEL,
    /** Electrokinesis's Counterweight: the arm thrown straight along the aim at the metal, fingers spread, the other
     *  swept back as the line hauls the body after it. Winchline: the fist yanked back to the shoulder, reeling. */
    ELECTRO_HAUL, ELECTRO_REEL,
    /** Matter Assembly, the engineer. Form: both hands raised, palms facing, framing the shape, then pushed apart as it
     *  snaps together. Flick: the hand snapped forward from the shoulder, fingers flat, a shard leaving them. Plant:
     *  both palms pressed down at the ground, then flicked up. Raise: both arms swept up from low to high as the turrets
     *  rise. Stride: arms out, palms down, balancing on air. Call: an open hand drawn back to the chest, calling the
     *  Matter home. */
    MATTER_FORM, MATTER_FLICK, MATTER_RAISE, MATTER_STRIDE, MATTER_CALL,
    /** Induced Radioactivity (client/RadiationPoses). Cup: both palms round a core at the chest, trembling. Palms: both
     *  thrust along the aim, heels together. Flare: arms flung wide and up as the core lets go. Grip: a fist at a foe's
     *  collar, the other drawn back. Raise: the core lifted overhead. Point: two fingers flicked at the target. */
    RAD_CUP, RAD_PALMS, RAD_FLARE, RAD_GRIP, RAD_RAISE, RAD_POINT,
    /** Induced Radioactivity (radiation/RadMotion): the leap's launch and dive (they were the shared GROUND), and its
     *  awakening, folding tighter round a core that will not stop until it breaks out (it was ARMS_WIDE). */
    RAD_LAUNCH, RAD_DIVE, RAD_AWAKEN,
    /** Empathic Mimicry's own skills (mimicry/MimicSkills). Lash: the rear hand at the heart, the lead hand thrown open
     *  at a foe like the crack of a whip (Borrowed Strike). Surge: both arms flung wide, palms forward, pulsing with the
     *  heartbeat (Empathic Surge). Calm: a hand flat on the heart, the other palm pressed slowly down (Calm). Absorb:
     *  both hands reach out and draw in to the chest (Absorb Pain). Sense: a hand on the heart, the other open low at the
     *  side, still, listening (Sense Powers). */
    MIMIC_LASH, MIMIC_SURGE, MIMIC_CALM, MIMIC_ABSORB, MIMIC_SENSE,
    /** Superspeed (speed/SpeedMotion). Cross: the other fist driven through after the lunge, everything behind it.
     *  Awaken: a sprinter's set, perfectly still, then already gone. (Her flurry and slide sit with the style poses.) */
    SPEED_AWAKEN,
    /** Flight (flight/FlightMotion). Land: a heavy landing, one hand down. Call: a hand on the spot she calls the wind
     *  to, the other raised, brought down as a Microburst slams. Gather: arms swept wide, drawing the air in. Lift: both
     *  hands up, lifting. Uppercut: Stratosphere's punch. Awaken: crouched to spring, then launched. */
    FLIGHT_LAND, FLIGHT_CALL, FLIGHT_LIFT, FLIGHT_UPPERCUT, FLIGHT_AWAKEN,
    /** Flight remade (client/FlightPoses). Stall: arms gone wide, nothing under them. Out: cold, on their back (held). Climb: one hand up
     *  (held). Fold: arms in, chin down (held). Hang: standing on nothing (held). Launch: off the end of a run. Beat: both arms down, once. */
    FLIGHT_STALL, FLIGHT_OUT, FLIGHT_CLIMB, FLIGHT_FOLD, FLIGHT_HANG, FLIGHT_LAUNCH, FLIGHT_BEAT,
    /** Pull: out of a dive, arms swept. Brake: both palms out, feet first. Spend: knelt on what they've landed on, one fist down. Skim:
     *  flat along the ground, one hand trailing. Flip: over the top. Turn: one shoulder dropped into it. */
    FLIGHT_PULL, FLIGHT_BRAKE, FLIGHT_SPEND, FLIGHT_SKIM, FLIGHT_FLIP, FLIGHT_TURN,
    /** Talon: down on a shoulder, across with the other foot, and both feet at once. */
    FLIGHT_HEEL, FLIGHT_RAKE, FLIGHT_STOOP,
    /** Sonic Resonance (sonic/SonicMotion): hands to her ears as the world gets too loud, then the first scream. */
    SONIC_AWAKEN,
    /** Regeneration (regeneration/RegenMotion): her fighting style's blows (a hook, a haymaker, a headbutt, a shoulder
     *  charge and the guard she takes blows in), and her awakening: dying over the wound, then standing through it. */
    REGEN_HOOK, REGEN_HAYMAKER, REGEN_HEADBUTT, REGEN_TACKLE, REGEN_GUARD, REGEN_AWAKEN,
    /** Telekinesis's awakening (telekinesis/KineticMotion): one hand up as things round them begin to rise, then both thrown wide as everything lifts. */
    KINETIC_AWAKEN,
    /** Cryokinesis (cryo/CryoMotion): the shared jab and cross with her own body, both palms pressed to the ice, and her
     *  awakening: hunched and hugging herself as the cold climbs, then thrown open as the dome breaks out. */
    CRYO_JAB, CRYO_CROSS, CRYO_GROUND, CRYO_AWAKEN,
    /** Electrokinesis (electro/ElectroMotion): her awakening, hunched round her fists while the current climbs, then
     *  thrown up at the sky as the lightning answers. */
    ELECTRO_AWAKEN,
    /** Invisibility's force fields (invisibility/ForceMotion): the shared jab, cross and sidestep with their own body, a
     *  palm to the floor on one knee, the Bounce (the firebender's backflip arms with their own tuck), and the
     *  awakening: sheltered behind crossed forearms, then thrown open. */
    FORCE_CROSS, FORCE_SIDESTEP, FORCE_FLIP, FORCE_AWAKEN,
    /** Empathic Mimicry (mimicry/MimicMotion). Open: both hands at the heart, then opened wide to everyone (a Chorus, the Ultimates). Awaken:
     *  whoever's walking past, one after another, and then all of them at once; then thrown open, half a beat late. */
    MIMIC_OPEN, MIMIC_AWAKEN,
    /** Vibe (vibe/VibeMotion). Kick: Breach Kick, the firebender's kick arms and turn with its own lean. Sidestep: the
     *  shared sidestep's arms with its own duck. Awaken: wound round the middle with a hand out, feeling for the
     *  frequency, then the tear pulled apart and the body knocked back with one arm still on its edge. (Its seam on
     *  the ground, VIBE_GROUND, sits with the style poses: it was the shared STYLE_GROUND, which only Vibe showed.) */
    VIBE_KICK, VIBE_SIDESTEP, VIBE_AWAKEN,
    /** Telepathy (telepathy/TeleMotion): its awakening, fingers at both temples as every mind near floods in, folding
     *  and shaking, then the head thrown back and the arms flung open as it breaks through. */
    TELE_AWAKEN,
    /** Space-Time (time/TimeMotion): a hand reached at a point in space whose fingers close on it (Singularity); folded
     *  in for a step through space (Blink, the group fold); the blade's return across the body (the stopped finisher's
     *  cuts); drawn in and clenched, then locked dead still while the world stops or slows (Freeze, Between
     *  Seconds). */
    TIME_CRUSH, TIME_BLINK, TIME_STILL,
    /** Geokinesis (phasing/GeoMotion): the rear fist across from the footing (the shared cross's arms); both fists brought
     *  down from overhead (the shared hammer's arms); and its awakening, sinking into the ground with the palms pressed
     *  toward it until the earth comes up and the body rises with it. */
    EARTH_AWAKEN,
    /** Hydrokinesis (hydro/HydroMotion): its awakening, arms rising and circling as the body sways harder round its
     *  middle, calling the water up, until it bursts out round them and the chest is thrown open. */
    WATER_AWAKEN,
    /** Coats (conjure/Imbue; conjure/ConjureMotion and client/ConjurePoses): the tool raised across the body while the
     *  free palm is drawn along it from the grip to the tip, laying the element on it; each power's body its own (the
     *  skater's stillness, the firebender's snap, the lean back, the rooted stance). */
    CRYO_COAT, FIRE_COAT, ELECTRO_COAT, EARTH_COAT,
    /** Conjured armour (conjure/ConjuredArmor): the arms crossed tight over the chest, then flung down and out as the
     *  pieces climb from the feet; ice with the body rising onto the toes, stone sinking into a wide stance. */
    CRYO_MAIL, EARTH_MAIL,
    /** Superspeed's wall run (speed/WallRun, speed/SpeedMotion): leaning out from the wall with the feet on it, legs
     *  and fists pumping a blur up it; vaulting over the top, a hand planted on the lip and the legs swung through; and
     *  kicking off it in a backflip when the height is spent or the runner jumps. */
    SPEED_WALL_RUN, SPEED_WALL_VAULT, SPEED_WALL_FLIP,
    /** Space-Time's The Other You (time/TimeMotion, time/SecondSelf): the hand pressed flat to the chest while the body
     *  shudders, two in one; then torn open sideways, the arm flung out after the other self as it slides away. */
    TIME_SPLIT,
    /** Vibe's casts on the note's four beats (vibe/VibeMotion: feeling, tuned, broke, rung). Blast: the lead hand out
     *  finding the note with the body wound behind it, the hips thrown open as it breaks, knocked back and ringing.
     *  Reverb: both hands out, crossed at the wrists, then pulled wide apart. Stream: the arm locked out at what the
     *  held blast pours on, the other hand gripping its wrist, kicked by every pulse (held). Punch: a fist swung right
     *  through and stopped dead where the air cracks into a breach. Return: the palm out catching what the guard banked,
     *  rocked back, then throwing it. Mark: a flick of the lead hand at a spot. */
    VIBE_BLAST, VIBE_REVERB, VIBE_STREAM, VIBE_PUNCH, VIBE_RETURN, VIBE_MARK,
    /** Vibe's six presses (vibe/VibeMotion, client/VibePoses). The strike: a palm driven at the floor from the air (Slam), the
     *  shoulder put through it at a run (Shoulder), both palms swept low and wide (Wide), and one laid on them point blank
     *  (Point). The door: pulled open under their own feet (Leap), hauled apart in front of a fist (Fist), planted and left
     *  (Plant), scooped under them as they fall (Scoop, held). The step: straight through without breaking stride (Stride), a
     *  knock, a reach through (Reach), a fall out of the sky (Dive, held),
     *  the step down out of a door that caught one (Land). The feel: a hand to the ear, eyes shut (Listen, held),
     *  a hand in the wind (Wind), one trailed past somebody (Brush), and two fingers stopping a blow in the air (Hang). Rift
     *  Fall: the ground turned over (Upturn) and doors flung down either side (Scatter). Feedback, and the silence after it. */
    VIBE_SLAM, VIBE_SHOULDER, VIBE_WIDE, VIBE_POINT, VIBE_LEAP, VIBE_FIST, VIBE_PLANT, VIBE_SCOOP, VIBE_STRIDE, VIBE_KNOCK, VIBE_REACH,
    VIBE_DIVE, VIBE_LISTEN, VIBE_WIND, VIBE_BRUSH, VIBE_HANG, VIBE_UPTURN, VIBE_SCATTER, VIBE_FEEDBACK, VIBE_DEAF, VIBE_LAND,
    /** Space-Time's hold in the way back (time/TimeMotion, time/wayback/WayBackHold). Kneel: Peter's hold breaks onto
     *  them, and they drop onto one knee by the breach, the sword fist drawn in to the chest and the other hand slapped
     *  onto the forward knee. Knelt: held there, dead still (held). Slip: the grip slips: pitched forward and down, the
     *  free hand thrown at the ground to catch it, shaking; then hauled back up onto the knee. */
    TIME_KNEEL, TIME_KNELT, TIME_SLIP,
    /** Sylar's last cut and the black hole (endgame/LastCutMotion, client/CutPoses). Stab: arriving coiled before him,
     *  both hands on the grip low at the hip, then the whole body driven in behind the blade, held there; as he grips it
     *  and it heats, leaning back hauling on it. Thrown: flung off it by the burst, back arched and arms thrown out,
     *  down flat on the back, then up onto an elbow. Wounded: on one knee, folded over the shards in the chest, a hand
     *  pressed to the wound, the hilt low in the other (held). Flinch: an arm thrown up across the face against the
     *  burst, turned from it. Resist: turned from the hole and leaning hard away from it, braced, an arm over the face and
     *  the other clawing ahead, dragged back a step at a time (held). Swept: torn off the feet, arms and legs thrown out,
     *  tumbling (held). */
    END_STAB, END_THROWN, END_WOUNDED, END_FLINCH, END_RESIST, END_SWEPT,
    /** Hiro's sword (sword/KatanaMotion, client/KatanaClient). Kesa: down from the main shoulder to the far hip. Kiriage:
     *  back up the same line, edge first. Yoko: flat across, hips and all. Karatake: raised overhead and brought straight
     *  down with both hands, sinking into a long stance. Tsuki: drawn back at the hip and driven in, on the run. Draw: the
     *  hand over the shoulder to the grip, the other on the sheath, pulled out and cut down into the hand. Sheathe: a flick
     *  to the side, up and over, the tip into the mouth and down home. */
    KATANA_KESA, KATANA_KIRIAGE, KATANA_YOKO, KATANA_KARATAKE, KATANA_TSUKI, KATANA_DRAW, KATANA_SHEATHE,
    /** Aurora (aurora/AuroraMotion, client/AuroraPoses): the planet's field is taken hold of, leaned on and let go, always
     *  from the hips. Pull, reel (held), fling, a sprinting knee and a push; the slides of its dodge and rails; aiming the
     *  Mass Driver, the storm drawn in, the ring of Lodes, plates gathered on; the wave's leap, the hover on it, the anchored
     *  stance and one hand or both against a field; the whip and its back cut, the crack, a ribbon cast, the swing; a Lode
     *  thrown, the spun sawring, the guard behind it, the slam, the call to the sky; then Lodestone style's own blows. */
    AURORA_PULL, AURORA_REEL, AURORA_FLING, AURORA_KNEE, AURORA_PUSH, AURORA_SLIDE, AURORA_SLIDE_LEFT, AURORA_SLIDE_RIGHT,
    AURORA_AIM, AURORA_STORM, AURORA_RING, AURORA_GATHER, AURORA_LEAP, AURORA_HOVER, AURORA_ANCHOR, AURORA_FIELD, AURORA_DOME,
    AURORA_WHIP, AURORA_WHIP_BACK, AURORA_CRACK, AURORA_CAST, AURORA_SWING, AURORA_THROW, AURORA_SPIN, AURORA_GUARD, AURORA_SLAM,
    AURORA_CALL, AURORA_JAB, AURORA_CROSS, AURORA_KICK, AURORA_SWEEP, AURORA_BACKFLIP,
    /** Sunborn (sunborn/SunbornMotion, client/SunbornPoses): a gunslinger's hands. The quick draw from either hip, the lens
     *  gathered before the palm, the careful aim, both hands' blast and its long hold, the fan, the spent guns shaken out;
     *  the beam's locked arm, its sweep and back slash; the flash, its hold, thrown behind on the run; a throw; the hand
     *  that calls the sun down and the one that steers it; the prism set and held; the shield; light given to a friend;
     *  the crescent kick and the flash step; standing on light; drinking it, the lens ring opened, and Zenith taking hold. */
    SUN_DRAW, SUN_DRAW_OFF, SUN_GATHER, SUN_AIM, SUN_BLAST, SUN_BLAST_HOLD, SUN_FAN, SUN_HOLSTER, SUN_BEAM, SUN_SWEEP, SUN_SLASH,
    SUN_FLASH, SUN_FLASH_HOLD, SUN_COVER, SUN_THROW, SUN_CALL, SUN_STEER, SUN_PRISM, SUN_PRISM_HOLD, SUN_SHIELD, SUN_GIVE,
    SUN_CRESCENT, SUN_STEP, SUN_HOVER, SUN_DRINK, SUN_ARRAY, SUN_ZENITH,
    /** The two awakenings (held): the field takes hold of her, then she of it, arms up under the lights; the light finds
     *  the veins of two raised hands and climbs, then the chest opens. */
    AURORA_AWAKEN, SUN_AWAKEN,
    /** Worldwalking (worldwalking/WorldwalkingMotion, client/WorldwalkingPoses): a swordsman's, with the shards as the sword.
     *  Down from the shoulder, up from the hip, across; under the feet, low along the ground, the dash through, the one slow
     *  draw; a shard thrown; apart (Step Aside) and the answer to a blow; the call home, on past you, one alone, hung (held),
     *  gathered under a leap; the shove, held in there (held), thrown out, dropped, carried on the run, the seam held out to
     *  catch; ground raised, drawn out (held), a boulder heaved, two slabs clapped; into the old land and out of it; a
     *  friend's hand; the skipped beat; Shatterpoint and broken. */
    WW_CUT_DOWN, WW_CUT_UP, WW_CUT_ACROSS, WW_CUT_UNDER, WW_CUT_LOW, WW_DASH, WW_ONE_CUT, WW_THROW, WW_STEP, WW_COUNTER,
    WW_SHEATHE, WW_SHEATHE_ON, WW_SHEATHE_ONE, WW_SHEATHE_HANG, WW_LEAP, WW_SHOVE, WW_EXILE_HOLD, WW_EXILE_OUT, WW_EXILE_DOWN,
    WW_CARRY, WW_CATCH, WW_RAISE, WW_DRAW_OUT, WW_HEAVE, WW_CLAP, WW_WALK_IN, WW_WALK_OUT, WW_HAND, WW_SKIP, WW_SHATTERPOINT, WW_BROKEN,
    /** The broken blade on its hilt: pressed to the heart and drawn out of it, and put back; the long cut, the turning one, the door's
     *  long cut and the choosing before it (held), the guard (held), the point driven into the ground. Then the cage of
     *  seams, the self who stayed, the three Supers, the ledge, and the awakening (held). */
    WW_SWORD_OUT, WW_SWORD_BACK, WW_HEAVY, WW_REND, WW_WORLDCUT, WW_CHOOSE, WW_GUARD, WW_PLANT, WW_CAGE, WW_SELF, WW_DOORS,
    WW_CIRCLE, WW_CROSSROADS, WW_POCKET, WW_AWAKEN,
    /** Redshift (redshift/RedshiftMotion, client/RedshiftPoses): a runner's, leaned so far there is nothing left to stand
     *  on, and then dead still. Past a foe with the palm out, back past them off the heel with an elbow, low under a blow,
     *  over the top, straight through a line; swung round something by the main hand (RIGHT) or the other (LEFT), a sweep with one hand down, a foe swung
     *  round by both; braced on the marks. */
    RS_FLYBY, RS_ELBOW, RS_UNDER, RS_OVER, RS_LINE, RS_SWING_RIGHT, RS_SWING_LEFT, RS_SWEEP, RS_FLING_RIGHT, RS_FLING_LEFT, RS_BRACE,
    /** Dead still, hands open; the same leaning into what is coming, hung in the air, run to meet it, a hand up to hold the
     *  light back (held), the red letting go. A hand trailed behind, the road laid open, drawn round, a lunge pulled past. The
     *  light pressed up in front, let go of, thrown, carried (held), driven down, left standing. */
    RS_STOP, RS_LEAN, RS_HANG, RS_MEET, RS_HOLD, RS_RESUME, RS_WAKE, RS_OPEN, RS_CURL, RS_LUNGE, RS_PUSH, RS_LET_GO, RS_THROW, RS_CARRY, RS_SLAM, RS_STAND,
    /** The style's palm, shoulder and low heel, the step aside and the answer to a blow; seeing where they will run, gone
     *  from sight, somebody brought back, speed taken, the climb; past red, the shutter, turned and away, the ring, the
     *  hands clapped, everybody waved on, and the awakening (held). */
    RS_PALM, RS_SHOULDER, RS_LOW, RS_LATE, RS_COUNTER, RS_DOPPLER, RS_VANISH, RS_CARRYING, RS_TAKE, RS_ESCAPE, RS_PAST_RED, RS_EXPOSE, RS_AWAY, RS_RING,
    RS_CLAP, RS_WAVE_ON, RS_AWAKEN,
    /** The first run (reborn/Girders): everyone's flinch from what is coming down, an arm up against it and their eyes on it
     *  (held); and the scream, thrown at it from the hips with one hand out for her (held). Then somebody up off their feet and
     *  run with, one arm behind their back and one under their knees (held). */
    RS_LOOK_UP, RS_NO, RS_CRADLE,
    /** Volume Two, Chapter One (reborn/RebornMotion, client/RebornPoses; all held): the hand on Guynorman's tracker that won't
     *  come off it, the main one, the other, or both of somebody who is alone with it. */
    RB_TOUCH, RB_TOUCH_OFF, RB_TOUCH_BOTH,
    /** The iron door (reborn/IronDoor; all held): both palms working at the glass she is behind; her scarf caught out of the
     *  air and held; running for the door with everything hanging, by nobody's own light; the reach for a door that is shutting, the blows on it, and being torn off it; doing the tearing; both
     *  hands up under the blast, and a hand laid on that back to lend it the sun; down against it; and the scarf looked at. */
    RB_GLASS, RB_CATCH, RB_SLOW, RB_TOO_LATE, RB_DRAG, RB_SHIELD, RB_LEND, RB_COVER, RB_SCARF,
    /** The last night (reborn/LastNight; all held): both arms out to the sides with a whole sky on them; the same from when it closes to
     *  when they are on their knees; a hand into an arm that isn't an arm any more, and what was in it out; and down beside somebody. */
    RB_HOLDS, RB_GIVES, RB_TAKE, RB_BESIDE,
    /** Supper in the barn (reborn/Mending; all held): sat on the floor; a plate taken from whoever is on their left and given to whoever is on their right; and an
     *  arm out to somebody on the right, and to somebody on the left. */
    RB_FLOOR, RB_PASSES, RB_TO_RIGHT, RB_TO_LEFT,
    /** Shade (shade/ShadeMotion, client/ShadePoses): low, folded, and the hand stops while the shadow's goes on. Sitting up
     *  after Turnabout and the blink of somebody thrown into the light; the dive, the drop, lying under (held), up out of
     *  it and up running; both fists; a tap; the trip on the run; the reach and its wait (held); the snap; the leap and
     *  the landing on a palm; an arm caught out of the air; the grab, the pull (held), the tread; hands set, a catch. */
    SHADE_SIT_UP, SHADE_BLINK, SHADE_DIVE, SHADE_DROP, SHADE_UNDER, SHADE_COME_UP, SHADE_COME_UP_RUN, SHADE_BOTH, SHADE_TAP,
    SHADE_TRIP, SHADE_REACH, SHADE_WAIT, SHADE_SNAP, SHADE_POUNCE, SHADE_LAND, SHADE_CATCH_ARM, SHADE_GRAB, SHADE_PULL,
    SHADE_TREAD, SHADE_SET, SHADE_CATCH,
    /** Light: a hand closed over it, the dusk drawn in (held) and let go, closed on the run, over somebody's eyes, taken,
     *  set down, thrown. The Hand Shadows: the Crocodile open (held) and shut, the Stag, the Owl (held), curled up under the
     *  Tortoise (held), the Heron. */
    SHADE_CLOSE, SHADE_DUSK, SHADE_LET_GO, SHADE_CLOSE_RUN, SHADE_COVER_EYES, SHADE_TAKE, SHADE_SET_DOWN, SHADE_THROW,
    SHADE_JAWS, SHADE_JAWS_SHUT, SHADE_ANTLERS, SHADE_OWL, SHADE_CURL, SHADE_HERON,
    /** Shadowboxing: the jab at the air, the cross at the ground, the open hand that lifts, the low scythe, Duck and the hand
     *  under the chin. Then Turnabout, Shadowless, the stamp on a runaway; a pick, the shadow sent ahead (held), a beckon, a
     *  friend covered; Low Sun (held) and its close, the cut; the three Supers, and the awakening (held). */
    SHADE_JAB, SHADE_CROSS, SHADE_LIFT, SHADE_SCYTHE, SHADE_DUCK, SHADE_UPPERCUT, SHADE_TURNABOUT, SHADE_SHADOWLESS, SHADE_STAMP,
    SHADE_PICK, SHADE_AHEAD, SHADE_BECKON, SHADE_COVER_FRIEND, SHADE_LOW_SUN, SHADE_LOW_SUN_SHUT, SHADE_CUT, SHADE_FALLS,
    SHADE_WALKS_AWAY, SHADE_CUP, SHADE_OPEN_HANDS, SHADE_GOOD_NIGHT, SHADE_AWAKEN,
    /** Overgrowth (overgrowth/OvergrowthMotion, client/OvergrowthPoses): a gardener's hands and a tree's back. The sow: a
     *  burr shaken off a sleeve, slapped on, flicked out, fed in the palm (held), thrown fed, scattered in a ring, pressed
     *  in. The reach: the arm a vine leaves by, coiled round it (held), low along the ground, a bough bent down, a friend
     *  wrapped, a haul, two ends knotted, everything gathered out of the ground (held). */
    OG_SHAKE, OG_SLAP, OG_SOW, OG_FEED, OG_SOW_THROW, OG_SCATTER, OG_PRESS, OG_REACH, OG_COIL, OG_TRIP, OG_BEND_DOWN, OG_WRAP, OG_HAUL, OG_KNOT, OG_GATHER,
    /** The pick: everything at once, in passing, one alone, a blossom off its stem, stamped on, come down on. The bend: a
     *  hedge raised, trailed, arched over, one cane, drawn along (held), a trunk shut round, one heaved up, ridden up, and
     *  the leap off it. */
    OG_SPRING, OG_PASS, OG_PLUCK, OG_PICK, OG_STOMP, OG_LANDED, OG_RAISE, OG_TRAIL, OG_BOWER, OG_CANE, OG_DRAW, OG_HOLLOW, OG_HEAVE, OG_RIDE_UP, OG_LEAP,
    /** Quills, Mast Year; gone wild, burst out of it, shut in the wood (held), and out of it; onto a Runner, and drifting
     *  under a seed clock (held). Willow: the cane and back again, what comes out of the bend, the low turn, the sways. */
    OG_QUILLS, OG_MAST, OG_WILD, OG_BURST_OUT, OG_WOODEN, OG_STEP_OUT, OG_STEP_ON, OG_DRIFT,
    OG_WHIP, OG_WHIP_BACK, OG_SNAP_BACK, OG_SWEEP, OG_SWAY, OG_SWAY_LEFT, OG_SWAY_RIGHT, OG_BACKBEND,
    /** Both palms on the ground for a year, the wood called up on its roots, the trap closed with both hands, a tree called
     *  up behind, and the awakening (held). */
    OG_PALMS, OG_ARISE, OG_TRAP, OG_CALL_UP, OG_AWAKEN,
    /** The last blow over Sylar, stopped (time/wayback/WayBackButterfly): a step up to him, whatever is in the hand drawn
     *  up overhead and held there, shaking; it falls, and stops dead a hand from the one who is suddenly in the way; a
     *  step back off them, and the arm comes down slowly, forgotten. */
    TIME_EXECUTE,
    /** Heavyweight (heavyweight/HeavyweightMotion, client/HeavyweightPoses): four families, under, carry, drive and let go.
     *  Under it and up onto a shoulder; a long pull and up overhead; snatched out of the air; scooped on the run; knelt for a
     *  friend; the arm that swung taken; the ground torn out; one in each hand, knocked together. The three ways of standing
     *  under a load (held): one shoulder, both, overhead. */
    HEAVY_GRAB, HEAVY_HEAVE, HEAVY_SNATCH, HEAVY_SCOOP, HEAVY_GENTLE, HEAVY_ARMLOCK, HEAVY_SLAB, HEAVY_TWO,
    HEAVY_CARRY_ONE, HEAVY_CARRY_BOTH, HEAVY_CARRY_OVER,
    /** Thrown off the shoulder, from overhead with both hands, a two-handed shove; swung round and round (held) and let go;
     *  spiked straight down, rolled along the ground, set down gently, over the hip behind. */
    HEAVY_THROW, HEAVY_THROW_BIG, HEAVY_SHOVE, HEAVY_SPIN, HEAVY_SPIN_OUT, HEAVY_SPIKE, HEAVY_ROLL_OUT, HEAVY_SET, HEAVY_HIP,
    /** Come Down: sinking for the long one (held), going up, coming down (held), the landing, knees first (held), elbow first,
     *  the foe pinned (held). Barge: shoulder down and driving (held), through and out of it, leaning on a wall (held), in
     *  under the arm. */
    HEAVY_SINK, HEAVY_LEAP, HEAVY_FALL, HEAVY_LAND, HEAVY_KNEES, HEAVY_ELBOW, HEAVY_PIN,
    HEAVY_BARGE, HEAVY_BARGE_END, HEAVY_PUSH, HEAVY_UNDER_ARM,
    /** Got It: hands up for it, caught, the load turned to the blow (held), held out like a plough (held), a roof on one knee
     *  (held), a fist caught and squeezed. */
    HEAVY_READY, HEAVY_CAUGHT, HEAVY_SHIELD, HEAVY_PLOUGH, HEAVY_ROOF, HEAVY_SQUEEZE,
    /** Grappler style: a forearm, a shoulder under the ribs, both arms round and over; the load as a club across and back, and
     *  a boot; Slip Under, a roll over one shoulder, leaning in to take it, Over We Go. */
    HEAVY_FOREARM, HEAVY_RIBS, HEAVY_OVER, HEAVY_CLUB, HEAVY_CLUB_BACK, HEAVY_BOOT, HEAVY_SLIP, HEAVY_TUCK, HEAVY_LEAN, HEAVY_SUPLEX,
    /** The tree's: a load pushed into someone's arms, a punt, a friend hauled up, the rug pulled and whipped, a clap, a house
     *  held up (held), fingers in a wall (held), riding what was thrown (held). One More, buckled under it (held), shrugged off.
     *  Under the heap and out of it; the three Supers; the awakening (held). */
    HEAVY_GIVE, HEAVY_PUNT, HEAVY_HAUL, HEAVY_RUG, HEAVY_CLAP, HEAVY_HOUSE, HEAVY_CLIMB, HEAVY_RIDE,
    HEAVY_ONE_MORE, HEAVY_BUCKLED, HEAVY_SHRUG, HEAVY_HEAP, HEAVY_ULT_SWING, HEAVY_ULT_SKY, HEAVY_ULT_HANDS, HEAVY_AWAKEN,
    /** Entropy (entropy/EntropyMotion, client/EntropyPoses): an open hand, never a fist. The style's three touches, the low
     *  one, the slip inside and the hand trailed along the arm; a print laid, kept (held), left from overhead, trailed on
     *  the run, unfelt, on the back; the palm put up and what it caught, both up (held), hands down before a landing, the
     *  blade snatched on the run, in front of a friend, not letting go (held); the knock, the lean (held), heels down,
     *  through the wall, a piece hooked off and thrown, the kick to the knee; rust scraped off the arm, walked in (held),
     *  scattered, the shoulder, taken back, the trip; the palm on the ground, the kneeling ring (held), both hands through
     *  the ground, the stride, a hand on a wall, the spot pointed at; the hand held out, soil crumbled, arms shaken out. */
    ENT_HEEL, ENT_BACKHAND, ENT_PALMS, ENT_LOW, ENT_INSIDE, ENT_ALONG, ENT_PRINT, ENT_KEEP, ENT_VAULT, ENT_TRAIL, ENT_QUIET, ENT_BACK,
    ENT_CATCH, ENT_CAUGHT, ENT_SHIELD, ENT_SOFTEN, ENT_SNATCH, ENT_STAND_IN, ENT_SHAKE, ENT_KNOCK, ENT_LEAN, ENT_STOMP, ENT_THROUGH, ENT_HOOK,
    ENT_THROW, ENT_KICK, ENT_SCRAPE, ENT_WALK, ENT_SCATTER, ENT_SHOULDER, ENT_TAKE, ENT_TRIP, ENT_PALM_DOWN, ENT_KNEEL, ENT_CAVE, ENT_STRIDE,
    ENT_WALL, ENT_POINT, ENT_HOLD_OUT, ENT_CRUMBLE, ENT_SHAKE_OUT,
    /** The Signatures (a palm over the heart, hands down and waiting (held), one finger; the hand held up open (held) and
     *  closed), the three Supers and the giving away, Gone Grey taking hold, on one knee worn out, a statue (held), hands
     *  sunk in a wall (held), and the awakening (held). */
    ENT_HEART, ENT_WAIT, ENT_ONE_FINGER, ENT_OPEN_HAND, ENT_FIST, ENT_EVERYTHING, ENT_NOTHING, ENT_GOOD, ENT_GIVE, ENT_GREY, ENT_KNEES, ENT_STATUE,
    ENT_CLIMB, ENT_AWAKEN,
    /** Entropy: the crooked blade's forehand, while Scrap is on. */
    ENT_CUT,
    /** Sylar's death again (endgame/LastCutMotion, client/CutPoses): the one the burst threw getting up off their back;
     *  whoever else is here running to them (held), on both knees by them (held), holding them up (held), and bent over
     *  to see (held). */
    END_RISE, END_RUSH, END_TEND, END_STEADY, END_STAND_BY,
    /** In the black hole's pull, no two alike (END_RESIST is leaning hard away): the wounded one limping away from it, a hand to
     *  the chest (held); flat on the ground hanging on by the fingers, the legs dragged up toward it (held); down on a knee, a
     *  hand dug in (held). And the Space-Time owner's try at stopping it: turned back, a hand thrown out, then on their knees
     *  with nothing left (endgame/HaltGeometry). */
    END_LIMP, END_CLING, END_DIG_IN, END_HALT,
    /** True Blue (combo/TrueBlueMotion, client/TrueBluePoses), Aurora and Sunborn together: a hand held out to the other
     *  (held); their inside hands clasped from the first step in until it is spent (held), with the main hand or the off
     *  one; and thrown apart after. */
    BLUE_OFFER, BLUE_CLASP, BLUE_CLASP_OFF, BLUE_PART, BLUE_PART_OFF,
    /** Duplication (duplication/DuplicationMotion, client/DuplicationPoses). Step Out: the shoulder that leaves the other, the
     *  finger that says where (held), a hand on their own back and off it, one left behind, the wrist let go, up off their own
     *  shoulders; under it, and hanging there (held). All Together: come on, the blow, the blow that lands late, the lift
     *  (held) and the drop, the shoulders to it, heels first, arms linked; the low sweep, and catching whoever fell. Change
     *  Places: through, looking through the other's eyes (held), both ways, the shuffle. */
    DUP_STEP_OUT, DUP_POINT, DUP_SEND, DUP_LEAVE, DUP_LET_GO, DUP_STEP_UP, DUP_UNDER, DUP_UNDER_HELD, DUP_CHARGE, DUP_TOGETHER,
    DUP_TOGETHER_LATE, DUP_LIFT, DUP_THROW, DUP_HEAVE, DUP_HEELS, DUP_LINE, DUP_SWEEP, DUP_MEET, DUP_CHANGE, DUP_LOOK, DUP_TWO_WAYS,
    DUP_SHUFFLE,
    /** Fold In: arms open for them, folding shut and folded (held), up the backs of the others, bent for them, pushed, the
     *  shove. Scatter: the ring's middle (held), walking (held), the net. Told to: sat (held), asleep (held), keeping
     *  somebody (held). */
    DUP_HOME, DUP_FOLDING, DUP_FOLDED, DUP_STAIR, DUP_BENT, DUP_PUSHED, DUP_SHOVE, DUP_RING, DUP_WALKING, DUP_NET, DUP_SIT, DUP_ASLEEP, DUP_KEEP,
    /** Tag: jab, hook, the hand laid on (tag!), heel, the low one, a side step either way. Getting about: hands cupped and the
     *  vault out of them, the ladder of themselves (held). The nodes: shoulder to shoulder (held), a hand on each side, both
     *  arms round it (held), the catch, everybody at once. A Full House and Beside Themselves (held); a high five; stood on
     *  their own shoulders (held). */
    DUP_JAB, DUP_HOOK, DUP_HAND_ON, DUP_HEEL, DUP_LOW, DUP_SIDE_LEFT, DUP_SIDE_RIGHT, DUP_LEG_UP, DUP_VAULT, DUP_LADDER, DUP_WALL, DUP_SHARES,
    DUP_TAKE, DUP_CATCH, DUP_NOW, DUP_HOUSE, DUP_BESIDE, DUP_FIVE, DUP_TALL,
    /** The hinge of Chain Reaction (held), the leap of Pile On, elbows linked (held), Plus One's hand held out, and the
     *  awakening (held). */
    DUP_CHAIN, DUP_PILE, DUP_ARMS, DUP_PLUS, DUP_AWAKEN,
    /** Out of lives in the End (endgame/SpentMotion, client/CutPoses): down on one knee, a fist on the ground, catching their
     *  breath (held); up off it again; and hung in the air in Sylar's hold (held). */
    END_SPENT, END_SPENT_UP, END_HUNG,
    /** Mirage (mirage/MirageMotion, client/MiragePoses). The show: the arm goes wide and they are meant to watch it (the wolf, driven
     *  (held), out of the sky, the herd, the giant, leading it (held)). The look: the head goes where the thing isn't (hush, a point
     *  over the shoulder, both ways at once, stirring them up (held)). The mime: hands on something that isn't there (a wall put up,
     *  a house folded round them (held), a door painted, a pit, a lie taken back). The clap: it, on the run, and kept shut (held). */
    MIRAGE_SHOW, MIRAGE_DRIVE, MIRAGE_SKY, MIRAGE_HERD, MIRAGE_TALL, MIRAGE_LEAD, MIRAGE_HUSH, MIRAGE_POINT, MIRAGE_BOTH, MIRAGE_STIR,
    MIRAGE_FRONT, MIRAGE_HOUSE, MIRAGE_PAINT, MIRAGE_PIT, MIRAGE_TAKE, MIRAGE_CLAP, MIRAGE_CLAP_RUN, MIRAGE_PRESS,
    /** Misdirection: the false left, look over there, the hammer that isn't there, the foot from under them, just out of reach,
     *  just in reach, and standing easy. */
    MIRAGE_JAB, MIRAGE_LOOK, MIRAGE_HAMMER, MIRAGE_LOW, MIRAGE_DODGE, MIRAGE_COUNTER, MIRAGE_IDLE,
    /** Mirage's tree and its price: come on then, a straight face (held), the heat, Only Light; the ground is lava, a town lifted
     *  over them (held), the three Supers, and the awakening (held). */
    MIRAGE_DARE, MIRAGE_FACE, MIRAGE_HEAT, MIRAGE_LIGHT, MIRAGE_LAVA, MIRAGE_FATA, MIRAGE_NOTHING, MIRAGE_SAFE, MIRAGE_FINE, MIRAGE_AWAKEN,
    /** Electrokinesis's Ride the Lightning held (electro/LivingBolt): sinking and drawing in as they come apart, up onto the
     *  toes after the light; and down out of it again, feet first, one hand to the ground, then up and shaking out the hand. */
    ELECTRO_BECOME, ELECTRO_REFORM,
    /** Volume Two, Chapter One (reborn/RebornMotion): the ground shaking under them, feet wide and both arms out for a hold on
     *  something (held). */
    RB_QUAKE,
    /** Space-Time (time/TimeMotion, client/TimePoses). A Second Early, its style: two fingers on the breastbone, a palm put exactly
     *  there, two fingers behind the knee, not being there, and the slipped blow taken out of the air. */
    TIME_TAKE, TIME_PALM, TIME_LOW, TIME_SLIPPED, TIME_COUNTER,
    /** The five moves': a second put in a friend's hand, the thirteenth hour struck, a turn with the blade out, standing somewhere
     *  faintly (held), one of them held still (held), caught in the air (held), back up a fall, back down a road, sent back where
     *  they came from, trading places, a hand on one and an eye on another (held), and a second fed to the other you (held). */
    TIME_GIVE, TIME_THIRTEENTH, TIME_ROUND_CUT, TIME_FAINT, TIME_GRIP, TIME_HANG, TIME_BACKFALL, TIME_BACKPEDAL, TIME_SWAP,
    TIME_REACH, TIME_FEED,
    /** Up the rain (held), hanging off a shot (held), a hand on the hilt that isn't there (held), and a friend's hurt put off. */
    TIME_RIDE, TIME_FACE_OFF, TIME_THOUGHT,
    /** The ending that is undone (endgame/UndoneMotion, client/UndonePoses), shown only by its film (client/hole/UndoneFilm). Blow after
     *  blow (held); thrown the length of the island and rolling (held); everybody else before the fire, and burnt by it (held); the one
     *  who sees it all (held), stops time and goes back (held); and their later self with the sword through his back (held). */
    END_ONSET, END_HURLED, END_BRACED, END_WITNESS, END_STAYS, END_BACKSTAB,
    /** Worldwalking's door (worldwalking/ShopDoor): the hilt held out, put into a lock that isn't there and turned like a handle; leaned
     *  on while nobody has answered it yet (held); and pulled, as the door comes open or goes to. */
    WW_KEY, WW_KEY_HELD, WW_KEY_PULL,
    /** Every other time they tried (endgame/TriesMotion, client/TriesPoses), shown only by the same film: thrown back into it and up again,
     *  the cut away, telling another of them (held), being told (held), sat down (held), scratching a mark (held), shouting at the fire
     *  (held); and the last of them, with the sword before their eyes (held). */
    END_COMES, END_GOES, END_TELLS, END_HEARS, END_SITS, END_MARKS, END_RAGES, END_LAST,
    /** Whoever came back, once it is done and everyone has seen them (endgame/PartingGeometry): walking in, looked to, answering for it, and going. */
    END_PARTING,
    /** What all of that does to them (endgame/TriesMotion, held, shown only by the same film): scratching the mark of one more, and asleep on the hilt; with an
     *  idea, until they are told; at their own head; down on a knee, and up to a hand that isn't there; and whoever is holding it down to them. */
    END_TALLY, END_HOPES, END_THINKS, END_BREAKS, END_OFFERS,
    /** The relics' key (relic/RelicMotion, client/RelicPoses): the hilt turned in the belt behind them; the compass read, and then followed, the arm
     *  with it out ahead of the rest of them (held); and the lens held up over the head while its light goes round. */
    RELIC_HILT, RELIC_NEEDLE, RELIC_LENS, RELIC_LAMP,
    /** Pyrokinesis remade (pyro/PyroMotion, client/PyroPoses): the long breath in (held), a puff, the hold (held), an ember put out into
     *  the ground, the lid shut, the arms flung wide, a fire snatched, a low run on the jets (held), thrown by their own burst, Runaway
     *  starting, and out of puff with their hands on their knees (held). */
    PYRO_INHALE, PYRO_PUFF, PYRO_HOLD, PYRO_SNUFF, PYRO_LID, PYRO_WIDE, PYRO_SNATCH, PYRO_LOWRUN, PYRO_THROWN, PYRO_RUNAWAY, PYRO_PUFFED,
    /** Hydrokinesis remade (hydro/HydroMotion, client/HydroPoses). SEND: from the back foot through the hips and off the fingers.
     *  GATHER: both hands reach out low, close and draw in to the hip. CATCH: half a turn and a step back as it arrives. LIFT: palms
     *  up from the floor, knees first. LAY: pressed flat. FLUNG, TOWED: carried by it. LEGS: run on eight of them. TIDE, LOW: High
     *  Tide coming in, and out. */
    WATER_SEND, WATER_GATHER, WATER_CATCH, WATER_LIFT, WATER_LAY, WATER_FLUNG, WATER_TOWED, WATER_LEGS, WATER_TIDE, WATER_LOW,
    /** Cryokinesis remade (cryo/CryoMotion). BREATH: shoulders up, chin down, off two fingers. CRACK: a knuckle, small and exact.
     *  TURN: both hands swing the block round. TOEPICK: all of it stops at once on one toe, palm out. */
    CRYO_BREATH, CRYO_CRACK, CRYO_TURN, CRYO_TOEPICK,
    /** Induced Radioactivity remade (radiation/RadMotion, client/RadiationPoses). OPEN: it goes out of all of them, chest first. HOLD_IN:
     *  folded round it (held). SAG: one long breath out. BEAM: both hands down a line (held). DOWN: palms at the ground, held up by it
     *  (held). FINGER: one finger, and a lot of care (held). COIL: down onto it (held). BOUND: low and long. LET_DOWN: on one knee, both
     *  palms to the ground (held). LAND: down, hard. THROW_OPEN: thrown off the front of them. BELL: pulled down over somebody. */
    RAD_OPEN, RAD_HOLD_IN, RAD_SAG, RAD_BEAM, RAD_DOWN, RAD_FINGER, RAD_COIL, RAD_BOUND, RAD_LET_DOWN, RAD_LAND, RAD_THROW_OPEN, RAD_BELL,
    /** GIVE_HERE: both hands out for somebody's trouble, and in. SWEEP: right across. JAB: straight through. REACH_IN: a hand in, and a
     *  piece of it out. THROW, DROP, LEAVE: what becomes of it. SWALLOW: arms open for it (held). STEADY: hands together. KNEES: it has
     *  all gone (held). */
    RAD_GIVE_HERE, RAD_SWEEP, RAD_JAB, RAD_REACH_IN, RAD_THROW, RAD_DROP, RAD_LEAVE, RAD_SWALLOW, RAD_STEADY, RAD_KNEES,
    /** Hot Hands: one flat hand to the chest, the other back across, both with all their weight, a hand on a shin, a vent out of the left
     *  side and the right, and a fist taken in an open hand. */
    RAD_PUSH, RAD_SLAP, RAD_BOTH, RAD_SHIN, RAD_SIDE_LEFT, RAD_SIDE_RIGHT, RAD_TAKE,
    /** Invisibility remade (invisibility/ForceMotion, client/ForcePoses). The hold: HOLD, one flat palm, arm not quite straight (held).
     *  GIVE: it's been hit, and gives a little. KNOCKED: it's broken, and so are they, nearly. RUN: a shoulder behind it (held). SET:
     *  put down with both hands, and left. SORE: a palm out, just where their fist was going. PARASOL: one hand up, hanging from it. */
    FORCE_HOLD, FORCE_GIVE, FORCE_KNOCKED, FORCE_RUN, FORCE_SET, FORCE_SORE, FORCE_PARASOL,
    /** The press: DRAW, back over the hip; THROW, flat, off the back of the hand; LIFT, palms up from the knees; STAMP, both feet;
     *  SHOVE, both hands with everything behind them; HANDBACK, taken on one hand and given back with the other. */
    FORCE_DRAW, FORCE_THROW, FORCE_LIFT, FORCE_STAMP, FORCE_SHOVE, FORCE_HANDBACK,
    /** The fold: FOLD, all of them turned edge-on until there's nothing left to see; CURL, knees to the chest (held); GATHER, hands
     *  together at the heart; CLOSE, a hand shut slowly; FIST, round somebody else's; CLEAR, wiped clean. */
    FORCE_FOLD, FORCE_CURL, FORCE_GATHER, FORCE_CLOSE, FORCE_FIST, FORCE_CLEAR,
    /** And nothing: QUIET, two fingers and no more; STEPS, one foot put out over nothing; WEAVE, one hand past the other, and again
     *  (held); ROUND, a hand all the way round; GOES, hands open, and it's all gone off; the fighting's FAN, DOOR and SHIN. */
    FORCE_QUIET, FORCE_STEPS, FORCE_WEAVE, FORCE_ROUND, FORCE_GOES, FORCE_FAN, FORCE_DOOR, FORCE_SHIN,
    /** Standing on something going fast that isn't there: side-on, knees soft, a hand out to each side of it (held). */
    FORCE_RIDE,
    /** Regeneration remade (regeneration/RegenMotion, client/RegenPoses). The offer: STRIKE, STRIKE_LEFT, KICK, BARGE, what's grown on that
     *  part put into somebody; CHARGE, head down and through (held); STAMP; GUARD_LEFT, GUARD_RIGHT, GUARD_LEG, a forearm or a shin put in
     *  the way; STAND, arms wide, come on then (held); BURSTS, all of it let go of. */
    REGEN_STRIKE, REGEN_STRIKE_LEFT, REGEN_KICK, REGEN_BARGE, REGEN_CHARGE, REGEN_STAMP, REGEN_GUARD_LEFT, REGEN_GUARD_RIGHT, REGEN_GUARD_LEG, REGEN_STAND, REGEN_BURSTS,
    /** The give: LIMP, let go of everything on the way down (held); LOOSE, torn out of whatever had them; DROP, gone at the knees; CATCH,
     *  arms up under somebody (held). */
    REGEN_LIMP, REGEN_LOOSE, REGEN_DROP, REGEN_CATCH,
    /** The knit: KNITTING, drawn in round it, walking (held); KNIT_ARM, one forearm in the other hand; PUSH_OUT, everything in them, out;
     *  BOTTLE, a palm wrung out into one; THROW, a bit of themselves, overarm; SLAP, a hand out to be slapped (held); EYES, flicked in
     *  them; LEAVE, an arm taken off at the shoulder and put down; TOUCH, a palm laid on whoever did it. */
    REGEN_KNITTING, REGEN_KNIT_ARM, REGEN_PUSH_OUT, REGEN_BOTTLE, REGEN_THROW, REGEN_SLAP, REGEN_EYES, REGEN_LEAVE, REGEN_TOUCH,
    /** Shapeshifting remade (shapeshift/ShapeMotion, client/ShapePoses). The fit: FIT, a new part turned this way and that. The heft, an
     *  arm: CLUB, CLAW, TENTACLE, one blow with it, and the same with the other one; REEL, hauled up after it; BACKHAND, going by;
     *  CLEVER, one small hand doing something; THROW, by the wrist, and over. */
    SHIFT_FIT, SHIFT_CLUB, SHIFT_CLUB_LEFT, SHIFT_CLAW, SHIFT_CLAW_LEFT, SHIFT_TENTACLE, SHIFT_TENTACLE_LEFT, SHIFT_REEL, SHIFT_BACKHAND, SHIFT_CLEVER, SHIFT_THROW,
    /** Legs: LEAP; LAND, one hand down; CAT, the right way up (held); GALLOP, on all four (held); KICK, both, backwards; FLAP, one beat. */
    SHIFT_LEAP, SHIFT_LAND, SHIFT_CAT, SHIFT_GALLOP, SHIFT_KICK, SHIFT_FLAP,
    /** The tuck: TUCK, shut (held); ROLL, over and over (held); BALL, round, and bouncing (held); BRISTLE, straight through (held). */
    SHIFT_TUCK, SHIFT_ROLL, SHIFT_BALL, SHIFT_BRISTLE,
    /** A head: BITE; BUTT; SHRIEK; DIVE, straight down (held); RAM, head down and running (held); CALL, one long note. */
    SHIFT_BITE, SHIFT_BUTT, SHIFT_SHRIEK, SHIFT_DIVE, SHIFT_RAM, SHIFT_CALL,
    /** LEND, here, have this; MENAGERIE, all of them, one after another; APEX, the worst of all of them. */
    SHIFT_LEND, SHIFT_MENAGERIE, SHIFT_APEX,
    /** The fighting: a cat's PAW, a wolf's RAKE, a HOOF, a TAIL, a BEAR's both; and SMALL, down and away, any way. */
    SHIFT_PAW, SHIFT_RAKE, SHIFT_HOOF, SHIFT_TAIL, SHIFT_BEAR, SHIFT_SMALL, SHIFT_SMALL_LEFT, SHIFT_SMALL_RIGHT,
    /** Sonic Resonance remade (sonic/SonicMotion, client/SonicPoses). The breath: BRACED, a cry off both feet planted; AHEAD, sung on in
     *  front as they run; FACE, right in somebody's; SHOUT, from the ribs; ENCORE, every one of them, again; HOARSE, a hand to the throat
     *  and nothing coming out (held). */
    SONIC_BRACED, SONIC_AHEAD, SONIC_FACE, SONIC_SHOUT, SONIC_ENCORE, SONIC_HOARSE,
    /** The note: TURN, one turned up between two fingers; TURN_UP, all of them; HANG, one hung up high; SHOULDER, one set down there;
     *  CHORD, three at once; ANSWER, a blow rung back. */
    SONIC_TURN, SONIC_TURN_UP, SONIC_HANG, SONIC_SHOULDER, SONIC_CHORD, SONIC_ANSWER,
    /** The push: STAMP, a heel; PRESS, both palms down on the air under them; RIDE, crouched on a ring going out (held); LANDED, down on
     *  one hand; CLAP, STOMP and SLAP, the fighting's hands and feet; BACK, thrown off the ground backwards; LATE and LATE_RIGHT, gone
     *  sideways a beat behind. */
    SONIC_STAMP, SONIC_PRESS, SONIC_RIDE, SONIC_LANDED, SONIC_CLAP, SONIC_STOMP, SONIC_SLAP, SONIC_BACK, SONIC_LATE, SONIC_LATE_RIGHT,
    /** The hush: SOFT, on the balls of their feet; LISTENING, still, with the head on one side (held); OFFBEAT, not where they were. */
    SONIC_SOFT, SONIC_LISTENING, SONIC_OFFBEAT,
    /** Superspeed remade (speed/SpeedMotion, client/SpeedPoses). The lean: WIND, on their toes and going nowhere (held); OFF, out of the
     *  blocks; KICK_OFF, off nothing at all; GONE, there and then not; HUSH, on the balls of their feet; WEDGE, both blades of the hands
     *  out ahead; CANT_STOP, and it's got them. */
    SPEED_WIND, SPEED_OFF, SPEED_KICK_OFF, SPEED_GONE, SPEED_HUSH, SPEED_WEDGE, SPEED_CANT_STOP,
    /** The stride: THROUGH, a shoulder first and out the other side; LINE, the next one, and the next; DIVE, feet last; SHOULDER, without
     *  slowing down; SNATCH, a hand out as they go by; RESCUE, both arms round somebody; PASS_ON, a hand back with it, like a baton. */
    SPEED_THROUGH, SPEED_LINE, SPEED_DIVE, SPEED_SHOULDER, SPEED_SNATCH, SPEED_RESCUE, SPEED_PASS_ON,
    /** The swing: SWERVE_LEFT and SWERVE_RIGHT, lying over on the inside; HAIRPIN, right round on one hand; ROUND, once round somebody;
     *  CIRCLING, an arm out to the middle; TIGHT, closer; UP_TOP, spinning up out of it; SWEEP_IN, a slow scoop with both arms. */
    SPEED_SWERVE_LEFT, SPEED_SWERVE_RIGHT, SPEED_HAIRPIN, SPEED_ROUND, SPEED_CIRCLING, SPEED_TIGHT, SPEED_UP_TOP, SPEED_SWEEP_IN,
    /** The stop: STOP, side on with a knee down; SKIDDING, the same, and it's a long way (held); DROP, everything goes down and they
     *  don't; EASE, up onto their heels; BEHIND, already behind you; CLAP and BLOWBACK, two hands and an elbow; ALL_OF_IT, a punch with
     *  the rest of them in it; TOUCH, a fingertip that turns somebody round; TUMBLE, head over heels, and then flat on their back. */
    SPEED_STOP, SPEED_SKIDDING, SPEED_DROP, SPEED_EASE, SPEED_BEHIND, SPEED_CLAP, SPEED_BLOWBACK, SPEED_ALL_OF_IT, SPEED_TOUCH, SPEED_TUMBLE,
    /** Blur Boxing: JABS, three from one shoulder; PASS_LEFT and PASS_RIGHT, by its ear; SKID_BLOW, they've stopped and it hasn't;
     *  UNDER, between its legs; TOO_SLOW, looking at a watch they haven't got. */
    SPEED_JABS, SPEED_PASS_LEFT, SPEED_PASS_RIGHT, SPEED_SKID_BLOW, SPEED_UNDER, SPEED_TOO_SLOW,
    /** Telepathy remade (telepathy/TeleMotion, client/TelepathyPoses). The tilt: LOOK, the head goes over and two fingers up; DEEP, the
     *  same and closer (held); LOOK_DOWN, over the edge of nothing; BRUSH, fingertips along them in passing; EYE, one kept on it; KNEW,
     *  one step ahead; LEAN_LEFT, LEAN_RIGHT and LEAN_BACK, already out of the way; WHAT, both hands up, no idea. */
    MIND_LOOK, MIND_DEEP, MIND_LOOK_DOWN, MIND_BRUSH, MIND_EYE, MIND_KNEW, MIND_LEAN_LEFT, MIND_LEAN_RIGHT, MIND_LEAN_BACK, MIND_WHAT,
    /** The pluck: PLUCK, a thread drawn out between finger and thumb; PLUCK_TWO, one with each hand; SCOOP, past, and it's in their hand;
     *  LIFT, out from behind; SOOTHE, a palm that takes it off them; CATCH, out of the air. */
    MIND_PLUCK, MIND_PLUCK_TWO, MIND_SCOOP, MIND_LIFT, MIND_SOOTHE, MIND_CATCH,
    /** The give: GIVE, two fingers flicked out from their own temple; PRESS_IN, put in with the thumb; SPRINKLE, over them from above;
     *  TOSS, on the ground without looking; BECKON, come on, all of you; PASS_ON, in one hand and out of the other; OFFER, on an open
     *  palm; SELF, back in at their own temple; NOISE, both hands off their head at once. */
    MIND_GIVE, MIND_PRESS_IN, MIND_SPRINKLE, MIND_TOSS, MIND_BECKON, MIND_PASS_ON, MIND_OFFER, MIND_SELF, MIND_NOISE,
    /** Together: LINK, a hand out and one on their chest; GATHER, both arms round everybody; BIRD, an arm up for one; THIS_WAY, over the
     *  shoulder; HUSH, a finger to the lips; DUCK, get down. */
    MIND_LINK, MIND_GATHER, MIND_BIRD, MIND_THIS_WAY, MIND_HUSH, MIND_DUCK,
    /** The strings: STEP_IN, forward and gone; ARMS_LENGTH, five fingers working (held); STRING_BLOW, a wrist dropped; WINGS, both
     *  arms spread; ON_YOU_GO, a push at nobody's back; LET_GO, the hand opens; ONE_SECOND, a finger up; EVERYONE, both hands up, every
     *  finger. */
    MIND_STEP_IN, MIND_ARMS_LENGTH, MIND_STRING_BLOW, MIND_WINGS, MIND_ON_YOU_GO, MIND_LET_GO, MIND_ONE_SECOND, MIND_EVERYONE,
    /** Two Fingers: TAP, on the forehead; PALM, flat on the temple; WRIST, theirs turned over; WORD, leaning right in. */
    MIND_TAP, MIND_PALM, MIND_WRIST, MIND_WORD,
    /** Matter Assembly remade (assembly/AssemblyMotion, client/AssemblyPoses). The measure: MEASURE, one eye shut and a thumb up at
     *  arm's length (held); POINTS, the thumb turned to a finger, going along (held); LINE, a line paced out for a friend (held);
     *  SEEN, it's seen that blow; LOOK_THERE, two fingers from the eye to over there; TURN, a plate walked round by its edge. */
    MATTER_MEASURE, MATTER_POINTS, MATTER_LINE, MATTER_SEEN, MATTER_LOOK_THERE, MATTER_TURN,
    /** The fit: PLATE, two hands under it and up; LAY, laid flat; PUT, small, and down; SET, right by the feet, and patted; LOCK, brought
     *  in and pushed home with a hip; HANG, hung on nothing at eye height; UNDERFOOT, pushed down under both feet; STEP, laid in front
     *  and stepped up on; SLAM, across, with a shoulder behind it; UNDER, slid along the floor under them; SHOULDER, sat on one. */
    MATTER_PLATE, MATTER_LAY, MATTER_PUT, MATTER_SET, MATTER_LOCK, MATTER_HANG, MATTER_UNDERFOOT, MATTER_STEP, MATTER_SLAM, MATTER_UNDER, MATTER_SHOULDER,
    /** The throw: DISC, off the back hand; LONG, a spear with all of them behind it; THREE, dealt straight down; PARRY, it was in the way
     *  of their hand; FAN, five off a spread hand; BIG_DISC, all the way round and let go; DRAWN, back over the shoulder (held); LET_GO,
     *  the hand opens; BOWL, along the ground from a knee; TOES, rolled off the instep. */
    MATTER_DISC, MATTER_LONG, MATTER_THREE, MATTER_PARRY, MATTER_FAN, MATTER_BIG_DISC, MATTER_DRAWN, MATTER_LET_GO, MATTER_BOWL, MATTER_TOES,
    /** The wind: WIND, one arm round like a handle (held); BOUNCED, up off it with the knees in; BOUND, one stride off a spring; SHOVE,
     *  both palms and a step; RAISES, hauled up hand over hand; UNFOLDS, a folded thing shaken open; BALLISTA, stood up and cranked. */
    MATTER_WIND, MATTER_BOUNCED, MATTER_BOUND, MATTER_SHOVE, MATTER_RAISES, MATTER_UNFOLDS, MATTER_BALLISTA,
    /** On wheels: RIDE, one foot on and leaning (held); SKATES, one under each foot (held); ROLLS_IN, down out of the air and rolling. */
    MATTER_RIDE, MATTER_SKATES, MATTER_ROLLS_IN,
    /** What's for other people: HANDS_OVER, given with both hands; POCKET, folded and patted into a pocket; DRAWINGS, a sheet held up and
     *  looked over; HUT, two walls and then the roof; CRADLE, held low, and up; DOORWAY, a frame drawn with a finger, and pushed; PLATES_ON,
     *  slapped on somebody's back; KALEIDO, both hands turned about each other. */
    MATTER_HANDS_OVER, MATTER_POCKET, MATTER_DRAWINGS, MATTER_HUT, MATTER_CRADLE, MATTER_DOORWAY, MATTER_PLATES_ON, MATTER_KALEIDO,
    /** The Big Machine: GATHERS, arms out and it all comes; FIST_RIGHT and FIST_LEFT, from the elbow; BIG_LEAP and BIG_CHARGE, all of it;
     *  BIG_VOLLEY, both arms straight; BIG_WALK, one leg and then the other (held); FALLS_APART, looking at their own hands. */
    MATTER_GATHERS, MATTER_FIST_RIGHT, MATTER_FIST_LEFT, MATTER_BIG_LEAP, MATTER_BIG_CHARGE, MATTER_BIG_VOLLEY, MATTER_BIG_WALK, MATTER_FALLS_APART,
    /** Toolbox: HAMMER, short and from the elbow; SAW, across and back; SPANNER, round an ankle and turned; CREEPER, flat on
     *  a board with wheels; SLIDING_DOOR, shoved a step; JACK, a heel on it, and the big hammer up; NOTHING, both pockets turned out. */
    MATTER_HAMMER, MATTER_SAW, MATTER_SPANNER, MATTER_CREEPER, MATTER_SLIDING_DOOR, MATTER_JACK, MATTER_NOTHING,
    /** The supers: FRAMES, a foe framed between both hands; HOISTS, a hammer hauled up on a rope; BRINGS_DOWN, all of it; SHELL, panel by
     *  panel round them; ROOF, both arms up, and wide. CART, up on one with both hands on the front board (held). */
    MATTER_FRAMES, MATTER_HOISTS, MATTER_BRINGS_DOWN, MATTER_SHELL, MATTER_ROOF, MATTER_CART,

    /**
     * Telekinesis (telekinesis/KineticMotion): somebody whose hands don't have to go anywhere, because two others do. They're small, from the
     * wrist, and the body's easy; it's only when there's weight on the end of it that the back and the feet join in.
     * NOTHING, both palms out and empty; TAKE, fingers shut on something a long way off; BOTH, two hands for something big; USE, a turn of the wrist
     * for whatever it's holding; OFFER, handed to a friend; PUT, set down; ARM, an elbow laid on the air (a hand for somebody to hang on
     * to); PASSING, hooked out of the way at a run.
     */
    FAR_NOTHING, FAR_TAKE, FAR_BOTH, FAR_USE, FAR_OFFER, FAR_PUT, FAR_ARM, FAR_PASSING,
    /** THROW, underarm and gone; HEAVE, both of them, from the hips; PALM, one flat push; LEAN, all their weight on somebody who isn't there (held);
     *  PLOUGH, shoulder down behind two flat hands (held); SLAP_ASIDE, the back of one; FINGER, one of them crooked; CLUB, somebody swung like a bat. */
    FAR_THROW, FAR_HEAVE, FAR_PALM, FAR_LEAN, FAR_PLOUGH, FAR_SLAP_ASIDE, FAR_FINGER, FAR_CLUB,
    /** Clap: OPEN, arms wide; CLAP, shut; ENCORE, and again; OVERHEAD, up there; SWEEP, along the ground; PULL, hand over hand; BLADE, on the flat of it. */
    FAR_CLAP_OPEN, FAR_CLAP, FAR_ENCORE, FAR_OVERHEAD, FAR_SWEEP, FAR_PULL, FAR_BLADE,
    /** Catch: CATCH, one hand up (held); CATCH_RUN, and going (held); SEND, all of it back; SEND_BACK, one of them; DROP, let fall. */
    FAR_CATCH, FAR_CATCH_RUN, FAR_SEND, FAR_SEND_BACK, FAR_DROP,
    /** JUGGLE, both hands going round each other (held); ALL_OF_IT, everything up there, thrown; ROW, they've stood them in a line. */
    FAR_JUGGLE, FAR_ALL_OF_IT, FAR_ROW,
    /** Getting about: JUMP, off their own palm; STEP, shoved out of the way by it; LEVITATE, sat up there with a knee over the other (held); HAUL, a rope that
     *  isn't there (held); HANG, by one hand (held); SIT, in a chair that isn't there (held). */
    FAR_JUMP, FAR_STEP, FAR_LEVITATE, FAR_HAUL, FAR_HANG, FAR_SIT,
    /** Skills: ONE_FINGER, a flick; PIN, a thumb on somebody (held); ROUND_UP, arms round nobody (held); SPIKE, over the top; SKYFALL, right up and
     *  then down; PICKPOCKET, two fingers behind their back; LEAVE, hold that; LEND, here, have it; HANDS_UP_ALL, stick them up; HANDS_UP, theirs (held). */
    FAR_ONE_FINGER, FAR_PIN, FAR_ROUND_UP, FAR_SPIKE, FAR_SKYFALL, FAR_PICKPOCKET, FAR_LEAVE, FAR_LEND, FAR_HANDS_UP_ALL, FAR_HANDS_UP,
    /** UP_YOU_GET, both palms lifted; CATCH_ME, a friend lobbed; THROWN, what they look like (held); WEIGHTLESS, everything up (held). */
    FAR_UP_YOU_GET, FAR_CATCH_ME, FAR_THROWN, FAR_WEIGHTLESS,
    /** Hidden ones: SWING, round and round; RABBIT, a shadow on a wall; STRETCH, a slingshot pulled back (held); HIGH_FIVE. */
    FAR_SWING, FAR_RABBIT, FAR_STRETCH, FAR_HIGH_FIVE,
    /** Hands in Pockets, and neither of them comes out: SLAP and SLAP_TWO, a nod one way and the other; FLICK, the chin; FEET, one kicked out;
     *  SCRUFF, picked up by their own collar; ARMS_LENGTH, looking the other way (held). */
    FAR_SLAP, FAR_SLAP_TWO, FAR_FLICK, FAR_FEET, FAR_SCRUFF, FAR_ARMS_LENGTH,
    /** EIGHT, both arms let hang and all the others open (held); LIMP, and then they won't come (held). */
    FAR_EIGHT, FAR_LIMP,
    /** The supers: WRECK_LIFT, WRECK_TEAR, WRECK_ACROSS and WRECK_BACK, WRECK_CRUSH, WRECK_DOWN; STOP, one hand up and everything's stopped; CRADLE, both round them. */
    FAR_WRECK_LIFT, FAR_WRECK_TEAR, FAR_WRECK_ACROSS, FAR_WRECK_BACK, FAR_WRECK_CRUSH, FAR_WRECK_DOWN, FAR_STOP, FAR_CRADLE,
    /**
     * Empathic Mimicry made again (mimicry/MimicMotion, client/MimicPoses): somebody who can't help doing what you do. What they copy is
     * shown with its owner's own gesture; these are what's left. NOTHING, both hands looked at, and there's nothing in them; KEEP, something put away
     * over the heart; PUSH, a palm; and what a creature does, done by a person: BOW, no bow; LOB, over the shoulder; THREE, flicked off the fingers; SPIT;
     * FANGS, both hands up out of the ground; BURST, curled up and then not; ELSEWHERE; CLIMB, hand over hand; ROAR; RAM, head down.
     */
    MIMIC_NOTHING, MIMIC_KEEP, MIMIC_PUSH, MIMIC_BOW, MIMIC_LOB, MIMIC_THREE, MIMIC_SPIT, MIMIC_FANGS, MIMIC_BURST, MIMIC_ELSEWHERE, MIMIC_CLIMB, MIMIC_ROAR, MIMIC_RAM,
    /** Feel: THREAD, one hand to the heart and the other held out; LISTEN, head down, both hands a little out (held); BELOW, down to all of them; BRUSH, a hand
     *  trailed past; LEND, here; KNEW, they've already moved. */
    MIMIC_THREAD, MIMIC_LISTEN, MIMIC_BELOW, MIMIC_BRUSH, MIMIC_LEND, MIMIC_KNEW,
    /** In Step: PICK, you; WITH, the weight going from foot to foot (held); COMES_DOWN and LANDED; KEEPS_UP, a glance across; ROUND, a turn on one heel. */
    MIMIC_PICK, MIMIC_WITH, MIMIC_COMES_DOWN, MIMIC_LANDED, MIMIC_KEEPS_UP, MIMIC_ROUND,
    /** Likewise: GUARD, one palm up and the other behind it (held); BOTH_ARMS, when there's nothing better (held); RETURN, and there it goes. */
    MIMIC_GUARD, MIMIC_BOTH_ARMS, MIMIC_RETURN,
    /** All Together: EACH, a hand thrown out, and then the other; AT_ONCE, the lot of them; DOWN, from above; AHEAD, straight on. */
    MIMIC_EACH, MIMIC_AT_ONCE, MIMIC_DOWN, MIMIC_AHEAD,
    /** EVERYONE, everybody they've met comes in at once; QUIET, and then nobody (held). SIMON, a finger up: watch me. PASS, in at one hand and out at the
     *  other. REMEMBER, eyes shut, a hand at the temple. */
    MIMIC_EVERYONE, MIMIC_QUIET, MIMIC_SIMON, MIMIC_PASS, MIMIC_REMEMBER,
    /** Same as You: THEIRS, a plain punch, for when nobody's shown them a better; OWN, the palm that's nobody's but theirs; STEPS, a foot where yours was going;
     *  MIRROR_STEP, past each other; AWAY, back; AFTER_YOU, inside your swing; FOLDED, arms, because yours are (held). */
    MIMIC_THEIRS, MIMIC_OWN, MIMIC_STEPS, MIMIC_MIRROR_STEP, MIMIC_AWAY, MIMIC_AFTER_YOU, MIMIC_FOLDED,
    /** Hidden ones, and the two they share with somebody: JINX, a hand over the mouth; BELL, swung from the waist; WORK, at a bench that isn't there (held); YAWN; SLAP,
     *  a hand hit in passing; SPOT, exactly how you're stood (held). */
    MIMIC_JINX, MIMIC_BELL, MIMIC_WORK, MIMIC_YAWN, MIMIC_SLAP, MIMIC_SPOT,
    /** The Supers' own: PLAIT, everybody's threads pulled into one rope; DRIVE, and through it goes; SOUL, both palms out to whoever's coming (held). */
    MIMIC_PLAIT, MIMIC_DRIVE, MIMIC_SOUL
}
