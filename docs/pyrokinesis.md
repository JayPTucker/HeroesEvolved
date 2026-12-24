# Pyrokinesis and Helixite

> **An old-world power (1.0).** This is how it plays and looks today. It is not a model for 2.0's powers, whose bar is
> [animation-guide.md](animation-guide.md).

See [ranged attack distances](projectile-ranges.md) for the current projectile and beam ranges.

Character sources: [Meredith Gordon](https://heroes.fandom.com/wiki/Meredith_Gordon),
[Flint Gordon](https://heroes.fandom.com/wiki/Flint_Gordon) and
[Pyrokinesis](https://heroes.fandom.com/wiki/Pyrokinesis). Meredith's orange fire is the base
power. Flint's hotter blue flame is its high-end state. Numbers are configurable starting values.

Pyrokinesis is the thirteenth unique power. It uses the normal one-owner rule, Eclipse assignment,
awakening, mastery and skill points.

## Passive

- **Fire can't hurt you.** Burning, fire blocks and fireballs do nothing. From **level 3**, lava
  can't hurt you either. Another pyrokinetic's attacks still can: theirs is a power, not just fire.
- **Your flames always burn.** Every Pyrokinesis hit, punches and kicks included, is its own kind of damage rather than
  ordinary fire, so Fire Resistance, a server with fire damage turned off, or another mod's fire-proof gear doesn't
  stop it. Armor still softens it, and creatures made of fire (blazes, striders, magma cubes) still shrug it off.
- **Burning Touch (level 2):** your punches set targets on fire.
- **Heat (0–100):** using fire builds Heat. It starts cooling three seconds after you stop.
  At **80 Heat** your flames turn **blue** and deal 50% more damage. Water and rain reset Heat to zero.
- **Fuel and weakness:** standing in fire or lava restores 3 stamina per second. Water and rain cost
  2 stamina per second (recovery keeps running against it, so you tire rather than stall). Cold damage, including Cryokinesis, hurts you 50% more. A hostile
  Ice Blast or a solid freeze also drains your Heat and snuffs active flame attacks and jets.
- **Rain puts you out.** Standing in the rain (rain falling on your feet or head; a roof, an overhang or a dry biome
  keeps you burning), Pyrokinesis does nothing. Every move, firebending strike, dodge and combo **fizzles** instead
  (a hiss and a puff of smoke from the palms, free: no stamina, no cooldown). The moment the rain reaches you, held
  flames go out: Flame Flight's jets, breath and palm streams, the fire ring, Ember Mines, a falling sun and the
  Phoenix (which also burns out if it flies into rain). Smoke keeps curling off you until you get under cover.
- **Contained fire:** crouch while casting and creatures still burn, but no fire blocks are placed.

## Actions

The base kit combines sustained flight, aimed fire constructs and Heat-powered attacks. Action IDs,
skill purchases and equipped loadouts carry over.
These are the default keys; Loadout moves any action to any key.

| Key | Level | Action | Behavior | Base stamina / cooldown |
| --- | --- | --- | --- | --- |
| G | 1 | **Cinder Spear** | Tap for a 80-block fire bolt or hold up to 1 s for a piercing spear. A full charge can spend 20 Heat to widen the strike. Burning enemies can detonate and scorch others nearby. A fully charged spear also primes armed Ember Mines along its path. | 14 / 1.25 s |
| H | 1 | **Dragon's Breath** | Hold a sweeping flame cone for up to 5 s. It pushes enemies back and builds Heat, extending its reach from 6 to 10 blocks. Aim at your Firestorm to feed it. Works during Flame Flight. | 12 / 4 s, then 3 stamina every 5 ticks |
| Z | 2 | **Firestorm** | Mark the ground for 0.6 s, then raise a radius-4 fire circle for 8 s. It draws in burning foes and consumes exposed hostile shots. Breath widens it to 5.5 blocks and makes it burn faster. Shift + Z collapses the circle after a short warning. Heat and a fanned circle strengthen the blast. | 35 / 15 s |
| X | 3 | **Flame Flight** | Toggle flight with this key or double-tap Jump. Scroll for throttle, then hold Forward to cruise in a streamlined flying pose with banking. Release to brake into a hover; toggle again for a soft landing. While airborne, Shift + X spends 16 stamina to dive into a fiery impact. | 25 / 5 s to start; 6 stamina/s hovering, 10 stamina/s moving or boosting |
| V | 5 | **Sunfall** | Hold up to 3 s to grow a miniature sun above the locked target. Release to drop it onto the marked area. Longer charges widen the impact up to 10 blocks. Stored Heat fuels the blast, and blue Heat makes it hotter. Shift + V cancels the charge. | 75 / 48 s with default config and shared balance |

## How you move

You move like a firebender: power comes from your breath and your hips. Before a cast you breathe in, your chest
lifting and your weight sitting back; then you drive from your back foot, hips first and shoulders after, and you land
in a deep stance with the breath let out. Punches turn your shoulders into them, a roundhouse leans you back off the
kick, a sweep folds you low over your planted hands, and Dragon Coil turns you into the thrust palm. Held fire (the
forge, the breath, the sun) rises and falls with your breathing. Phoenix throws you up with the bird. Your awakening
has you breathing deeper and deeper over your fists until the fire breaks out and throws your arms wide.

## Firebending: fists, feet and dodges

A pyrokinetic fights with fire thrown from the fists and feet, and dodges on jets of flame. None of it needs a key:
it's how your bare hands and movement keys work once you have the power.

### Strikes (left-click with no weapon or tool in hand)

Each click throws the next strike of a combo. A click within about a second of the last keeps the combo going; a
slower one starts it again. Clicking at a block you're close enough to dig still digs it.

| Strike | Level | What happens | Stamina |
| --- | --- | --- | --- |
| **Jab** | 1 | Your lead fist snaps out and a fist of fire flies 16 blocks along your aim. It hits the first enemy in its path for 0.8 + 0.2 × level fire damage and knocks them back a little, without setting them alight. | 2 |
| **Cross** | 1 | The same from your rear fist. At level 1 the jab and cross simply alternate. | 2 |
| **Roundhouse** | 2 | The third strike. Your rear leg swings round at hip height and throws a crescent of fire 7 blocks out, 110° wide. Everything in it takes 0.4 + 0.2 × level, burns for 1 s and is thrown away from you. | 5 |
| **Sweep kick** | 2 | **Crouch and click.** You drop low and sweep one leg through a full turn. A ring of fire rolls out 4 blocks across the ground, burning and tripping everyone round you, front and back. | 5 |

- Strikes follow Heat like the rest of the kit: blue fire hits 50% harder.
- Strikes never set blocks on fire, so they're safe to throw anywhere.
- A kick whose fire sweeps through your own **Firestorm** fans it, the same as Dragon's Breath does.
- Holding an item, standing in water, or holding a cast (Breath, a charging Spear or Sunfall) means an ordinary punch.
  So does running out of stamina: the click still lands as a punch on whatever you were aiming at.

### Dodges (Movement + a direction)

| Dodge | Level | What happens | Stamina |
| --- | --- | --- | --- |
| **Jet Step** | 1 | **Hold Movement (Left Alt) and press left or right.** Flame bursts from your feet and the far palm and throws you about 5 blocks sideways, leaving scorch marks on the ground. | 8 |
| **Flip Kick** | 2 | **Hold Movement and press back.** Your feet fire down and forward and you backflip away. As your legs come over, they kick an arc of fire up through everything in front of you, launching them into the air. At level 1, back is a plain Jet Step backward. | 11 |

- Dodges have a 0.9 s cooldown and also work during Flame Flight, where the jet step is a quick sideways burst.
- Your landing is cushioned for two seconds after any dodge.
- **Evasion:** for the first 8 ticks (0.4 s) of a dodge, blows from creatures, players and projectiles miss you.
- **Counterflame:** the first blow you evade in a dodge gives 10 Heat and loads your rear fist, which glows. Your
  next click within two seconds is a free cross that throws a fireball: twice as wide, 2.2× damage, a heavier
  knockback, and it bursts over nearby enemies if the target was already burning. Dodge through an attack and punish
  it straight away.

Both controls can be switched off in the client config (Mods → Heroes Evolved → Config: `fightingStyleStrikes` and
`fightingStyleDodges`, shared with Electrokinesis's and Hydrokinesis's styles). Server owners can change the stamina
costs and the dodge cooldown under `pyrokinesis` in the common config.

Firebending was the first fighting style, and the others are built on it: Electrokinesis fights with sparks and flashes
of lightning ([electrokinesis.md](electrokinesis.md#fighting-style-lightning)) and Hydrokinesis as a waterbender
([hydrokinesis.md](hydrokinesis.md#waterbending-the-fighting-style)). The controls, the evasion window and the cushioned
landing work the same for all three.

## Flame Flight and Heat

- **X or double-tap Jump** toggles Flame Flight. Double-tap Jump always selects the base flight
  action even if a learned technique occupies X.
- **Scroll the mouse wheel** to choose throttle, like Flight. Level 1 unlocks settings 0–1, and each
  Power Level up to 4 opens the next, so level 4 has all of 0–4. Setting 0 allows slow positioning; release movement to hover. Flight starts at setting 1.
- **Settings 1–4 cruise at 1.35, 1.9, 2.45 and 3 blocks a tick** (27 to 60 blocks a second) with the default
  cruise speed, and the jets hold that speed in climbs and dives as well as level flight. Before December 2026,
  vanilla's air friction quietly held the top setting to 2.27 blocks a tick and a straight climb to 1.24. While
  the world ahead is still loading, cruise waits at 2.2 blocks a tick, as Flight's does.
- **WASD** steers relative to your view. Hold Forward to cruise along your aim, including climbs
  and dives. Release movement to brake into a hover. Cruise eases into a streamlined flying pose
  and banks smoothly through turns while the camera stays level.
- **Space** rises; **Shift** descends, at half a block a tick (0.65 with Pillar of Flame). Flames stream from
  both hands and feet in hover and cruise.
- The on-screen throttle, Momentum and Heat readouts show your selected speed and reserves.
- **Hover control improves with level:** level 3 gently sways and bobs, level 4 has less drift,
  and level 5 holds steady. The drift is smooth and fades while steering.
- **Sprint while holding Forward** ignites the afterburner, paying **8 Heat up front** for each
  second of boost. It reaches full thrust in 5 ticks: about 5.1 blocks a tick at the top throttle, rising to
  5.8 with banked Momentum. Attacks build
  Heat, so fighting replenishes fuel for another burst of speed. Moving or boosting costs 10
  stamina per second; hovering costs 6.
- **Momentum (0–100)** builds from real forward travel at a cruise throttle. Faster settings and
  boosting build it faster; hovering lets it bleed away. Pushing into a wall does not build it.
  Momentum adds to afterburner speed and is spent on a wider, harder Meteor Dive.
- **X** ends flight. **Shift + X** while airborne starts **Meteor Dive**. Hang for 0.4 s as flame folds
  inward, then steer the accelerating plunge. On contact, flame washes out in a circle and nearby
  players feel the impact. Exposed enemies burn and get thrown clear.
- Past an empty bar Flame Flight [over-exertion](stamina-balance.md#over-exertion)s and keeps you up on your health. Stopping flight, your body giving
  out, or being quenched by water or rain gives **6 seconds of Slow Falling**. Death, logout, dimension changes and loss of the power clear flight state.
- **Pillar of Flame** reduces hover drain to 4 stamina per second and strengthens vertical thrust.

Place Firestorm, then feed it with Dragon's Breath to gather a wider group. Collapse the fed circle
or take off, afterburn around the group and dive back into it. For a ranged setup, plant Ember Mines
along a route and light them from a distance with Blue Lance or a fully charged Cinder Spear.

## Feel and effects

- Every flame is pixel fire: ragged, flickering tongues in crisp bands from a dark red rim through orange and gold
  to a small white-gold heart, with embers winking off the tips. Fists, jets, breath, fireballs, walls, ground fire,
  the Phoenix and the sparks Backdraft throws all burn the same way. At blue Heat the same tongues burn indigo at the
  rim, blue in the body and white-blue at the heart, and blue fire gives off no smoke. Cinder Spear gathers at the casting hand, then a fireball pulls a curling
  trail out along the aim. Dragon's Breath rolls outward in overlapping tongues of flame.
- Firestorm marks its footprint before raising a turning wall of fire. Collapse folds the wall inward,
  then throws flame back across its footprint. Sunfall burns above the warning ring, accelerates
  into it, then sends a column and a wave across the marked area.
- In flight the flame streams follow your palms and boots as you bank. The afterburner opens a longer
  exhaust and leaves a fading wake along your path. Meteor Dive gathers a collar of flame before it
  releases. The flight camera stays level.
- **Firebending.** A jab or cross flares at the knuckles, then a tight fist of flame with a combed tail flies along
  your aim and splashes back where it lands. Your shoulders turn into each punch while the other fist guards your
  chin. The roundhouse chambers your rear leg and swings it round as your hips twist with it. A crescent of flame
  tongues unrolls behind the foot, with a bright leading lip, and flies outward. The sweep kick spins your body once
  on one planted leg and rolls a wheel of fire out across the ground. A jet step leans you into the dash, with jets
  from both feet and the far palm, a launch blast behind you and two scorched skid marks. The flip kick turns a full
  backflip as an arc of fire rises in front of you. A Counterflame snaps a ring of flame round your body, and your
  rear fist burns until you throw it.
- Ember Lash curls from hand to target as it reels. The Mantle turns around the caster, and mines mark
  their blast radius when triggered. Cauterizing Flame climbs around its recipient. Fire Shepherd draws
  streams from fires and rescued allies into the caster's palm. The Phoenix folds its wings on a dive.

## Real fire

Orange flames use normal Minecraft fire placement. Blue flames leave vanilla Soul Fire wherever
regular fire could stay. Soul Fire deals twice the contact damage of regular fire and does not spread.

- Every fire block goes through the same checks as a normal block placement: build permission,
  spawn protection, claim and protection mods, world border, and loaded chunks.
- Regular fire can spread and burn wood according to the vanilla `doFireTick` gamerule.
- The Odessa vision and Temporal Snapshot protect their terrain from placed fire.
- **Rewrite the Moment** records the burned blocks, so a time traveller can undo a fire.
- Server owners can make all pyrokinetic fire cosmetic with `pyrokinesis.worldFire = false` in the
  common config. Creatures still burn, but no blocks catch.

## Flame Edge

From Power Level 3 you can wrap the tool or weapon in your hand in fire (**Flame Edge**: +1 damage, each blow sets
the foe alight, and what you dig comes out smelted). Water puts it out. Put it on a key from Loadout. The details:
[conjuring.md](conjuring.md).

## Power combos

From Power Level 3, you and a friend whose power fits yours can strike as one: when a foe within 8 blocks of
you both glows gold, one of you presses **C** on it and the other presses **C** within 8 seconds. Each combo
costs you both 20 stamina and a minute's wait. Shift + C switches combos off and on. The rules every combo
shares are in [power-combos.md](power-combos.md).

| Combo | With | What happens |
|---|---|---|
| **Thermal Shock** | Cryokinesis | The cryokinetic seals the foe in a prism of ice; you drive a palm of fire into it and it bursts into shards and steam. |
| **Comet** | Telekinesis | The telekinetic lifts the foe high; you set it alight and the far hand brings it down in a burning arc that lands in a ring of fire. |
| **Firewhirl** | Superspeed | The speedster runs a funnel of wind round the foe; you drive fire into its foot and the whirl lifts the foe and flings it out burning. |
| **Eruption** | Geokinesis | The geokinetic closes a cone of stone over the foe; you fill it with fire until it blows its top and throws the foe up on a column of flame. |

## Skill tree (18 nodes)

The nine active techniques use distinct gestures and interact with Heat and the base kit. The opening
and mastery nodes now improve specific maneuvers. Only one capstone can be learned at a time (two once Evolved), from Power Level 18.

| Branch | Active skill | Technique → upgrade → capstone |
| --- | --- | --- |
| **Kindler** | **Ember Lash** sets a foe burning and reels them toward you until they reach three blocks or break cover. **Kindling** grants 4 extra Heat when a Cinder Spear hits. **Flashpoint** refunds 8 Heat per cast that detonates a burning enemy. | **Ember Mine** hides two embers. Foes, charged Cinder Spear and Blue Lance can prime them. **Flashover** makes every burning foe in sight flare: a ring marks where each stands and bursts 0.6 seconds later, and your armed mines go off. **Wildfire** leaves real fire and primes nearby mines in sight, each with its own warning. |
| **Blue Flame** | **Heat Mantle** grants Resistance and burns exposed foes and hostile projectiles. Each consumed shot feeds 2 Heat, capped at 8 per pulse. **Stoke** grants 2 extra Heat per successful Breath pulse. **Searing Glare** gathers a point of fire between your palms and lets it burn white: foes in front of you that face it are seared and blinded. | **Blue Lance** pierces 96 blocks and leaves a brief damaging seam. It primes armed mines along its path. **White Heat** lowers the blue threshold to 60. **Flint's Fury** makes Sunfall blue and three blocks wider. |
| **Phoenix** | **Cauterizing Flame** heals, cleanses and extinguishes a friend in sight or yourself. Spend Heat for absorption. **Warm Blood** generates 5 Heat per second in fire or lava. **Hearthkeeper** halves the absorption cost and banks Heat when Fire Shepherd rescues burning friends. | **Fire Shepherd** extinguishes nearby fires for stamina, health and Heat, and helps burning friends. **Wingbeat** throws you up on wings of flame and bursts the ground you left; press again in the air to beat once more. **Pillar of Flame** strengthens vertical flight thrust, reduces hover drain and makes Wingbeat throw you higher. |

### The new actives (December 2026)

| Skill | Kind | What it does |
| --- | --- | --- |
| **Flashover** (Kindler, under Ember Mine) | Active (27 stamina, 12 s) | Sweep your arms open and every burning enemy you can see within 16 blocks flares. An ember flies from your hand to where each one stands and lights a ring of flame round it; a fuse of fire runs round the ring, and when it closes, 0.6 seconds after the cast, the ring bursts. Everything in it takes 2 + level fire damage, plus 1 for every second that enemy had left to burn (up to 4 more), and burns for three seconds; a foe caught by two rings is hit once, by the stronger. Your armed Ember Mines in sight within 16 blocks go off too, each with its own warning. **Step out of a ring before it closes** to escape it. With nothing burning in sight and no mine armed, it is refused and costs nothing. |
| **Searing Glare** (Blue Flame, under Heat Mantle) | Active (25 stamina, 14 s) | Cup your palms round a point of fire for 0.4 seconds, then throw them open: it burns white for an instant. Every enemy within 12 blocks in front of you (a wide cone, drawn faintly while you gather it) that is **facing you** is seared for 2 + half a point per level, burns for two seconds and is blinded: a creature loses its target and can't find one for three seconds, and a player can't see for three seconds. Anyone who looks away in time is spared. A boss is dazzled for only one second. It is always blue fire. |
| **Wingbeat** (Phoenix, under Fire Shepherd) | Active (25 stamina, 11 s) | Wings of flame burst from your back and beat once, throwing you about five blocks up, and you drift down slowly with your landing cushioned. The downbeat drives fire into the ground where you stood: a ring 3.5 blocks across is marked at once and bursts 0.4 seconds later, hitting enemies still in it for 2 + half a point per level, burning them for three seconds and throwing them out (a boss stays where it is). **Press again in the air** within 2.5 seconds (free) for a second beat that lifts you again and carries you forward. Not while Flame Flight carries you, nor in water. |

**Rank rewards.** Long Fuse, Furnace and Thaw are no longer on the tree (December 2026): each only made one move
bigger, so that move earns it by use, at **Rank III** (75 uses), and points can't buy it. Their places hold the three
new actives above. A save that had bought one gets its point back. The move's card says what its Rank III brings, and
chat tells you when it comes.

| Rank reward (Rank III) | Earned by | What it does |
| --- | --- | --- |
| **Long Fuse** | Ember Mine | Keep three Ember Mines at once, and widen each eruption from 2.5 to 4 blocks. |
| **Furnace** | Dragon's Breath | Blue Dragon's Breath keeps a Firestorm fanned for 2.4 seconds instead of 1.2. |
| **Thaw** | Fire Shepherd | Fire Shepherd also thaws frozen and chilled friends within five blocks. |

**Combos worth learning.** Ember Lash or Dragon's Breath first, then **Flashover**: the longer they have left to burn,
the harder each ring bursts. **Searing Glare** before a Cinder Spear or Ember Lash: a blinded creature stands without a
target while you line up the shot. **Wingbeat** out of a crowd closing in, then the second beat over their heads while
the ring bursts behind you.

Mines remain private while dormant; their warning and eruption become visible to everyone when
triggered. Blue Lance's drilling seam stays on its original line rather than following a changing
aim. Ember Lash visibly reels its target instead of ending with a single shove.

### Signature: Phoenix

The Phoenix branch's signature ability hangs under **Hearthkeeper** (3 points,
55 stamina, 30 s cooldown). The fire takes wing.

A firebird tears itself out of your chest and climbs: a white-hot body, wings whose leading edges
burn brightest with tongues of flame trailing off them as flight feathers, a crest, and three long
plumes of tail that ripple as it flies, shedding embers. It wheels once over your head, then hunts
enemies it can see within 24 blocks, favoring burning targets. Each dive strikes for 7 + level fire damage, sets the
target burning for six seconds, throws it along the dive and lights real fire where it stood (subject
to the same fire rules as the rest of the kit). Anything else it brushes past on the way is singed.
It pulls up and dives at the next one: three in all, or four at tier 5. Cast at blue Heat for blue
wings and stronger dives.

When it returns, it heals 2 health plus 2 per strike, gives 5 Heat plus 5 per strike and grants
ten seconds of Fire Resistance. Water smothers it and solid cover can interrupt its hunt.

## Reactions

| Reaction | How | Result |
| --- | --- | --- |
| **Thermal Shock** | Any pyrokinetic hit on an enemy a Cryokinetic has frozen solid | Uses up the freeze. A steam explosion deals 10 damage (4 to players) and blinds anything within 3 blocks. |
| **Steam Veil** | Cinder Spear or Dragon's Breath hits water, ice or snow, including Cryo's ice walls and paths | A steam cloud for 6 s. Mobs can't target anyone inside it, and mobs inside can't see out. |
| **Firestorm** | A Flight **Tempest** or Superspeed **Whirlwind** passes through a Firestorm circle | The vortex catches fire for 5 s, igniting and damaging everything nearby. |

Each reaction gives two training points the first time you discover it, the same as the existing reactions.

## Awakening

*Something is burning*: for 2.5 seconds your hands smoulder while a flame helix rises around you.
Then **FLASHPOINT**: two rings of real fire burst outward, at radii 5 and 8, and enemies within eight
blocks are burned for 14, thrown back and set alight. Woken for a friend, the ring rises round them
instead. You're protected throughout, and the intro only ever plays once.

Sylar can learn Pyrokinesis. His copied version throws fire bolts that set you alight.

## Helixite

Helixite is a new crystal ore and the mineral the [Formula](formula.md) laboratory is built from:
two shards for the Centrifuge, one for the Synthesis Station, and one for each batch of Unstable Compound.

- **Where:** the Overworld, **Y −64 to 0**. Veins are most common around **Y −32**, nearly always
  in deepslate.
- **What it looks like:** teal-and-violet crystal clusters. The ore **glows faintly** (light
  level 3), so you can spot it in a dark cave.
- **Mining:** iron pickaxe or better. Drops one **Helixite Shard** plus experience. Fortune adds
  more shards; Silk Touch gives the ore block.
- **From the sky:** on starfall nights, which come rarely and at random, falling stars leave **Helixite
  Meteorite** in their craters: two to four shards a block (see [Starfall](meteor-shower.md)).
- **How rare:** two vein attempts per chunk, of up to four blocks, and veins exposed to air are
  often discarded. That works out to **about a quarter as common as diamonds**. An hour of
  deepslate strip-mining should find roughly 6–12 shards.

That rarity is deliberate. Building the two lab blocks should feel like a real milestone, and each
Formula should cost something, without needing an endgame grind.

Regenerate the textures with `python3 tools/generate-helixite-textures.py`.

## Verification

Firebending's game tests (`PyroCombatGameTests`) cover the jab–cross–roundhouse combo and its timing, the level-1
loop, the empty-hand rule, the sweep kick tripping enemies on every side and fanning a Firestorm, evasion and
Counterflame, the flip kick's launch and cushion, and running out of stamina. The preview
`./gradlew runClient --offline --init-script tools/firebending-preview.init.gradle` photographs every strike, kick
and dodge from behind, in front and in first person into `build/firebending-preview/screenshots/`.

Game tests cover aimed casts, charge cancellation, the Firestorm warning and Breath interaction,
Sunfall's locked impact, and the collision sweep for Meteor Dive. They also check flight permissions,
fuel, input expiry, braking, support effects and the mine warning, and that cruise, a straight climb and the
afterburner really fly their speeds with vanilla's air friction applied between ticks.

The isolated live-client preview checks the real flight key, wheel-selected cruise, pitched
climbing, banking, real-travel Momentum, the real afterburner speed against what the jets ask (it logs
`PYRO_CLIENT_REAL_SPEED`), wheel braking, steady level-five hover and gentle
level-three drift. It also checks double-tap Jump, Cinder Spear hits and Shift + flight-key
Meteor Dive impact, and captures the poses, flame trails, Cinder Spear, Sunfall and Meteor Dive. Run it with
`./gradlew runClient --offline --init-script tools/pyro-preview.init.gradle` under Java 21.

## Damage and stamina

Blue Lance hits for (3 + 0.5 per tier) × 1.5; its seam hits for 0.5 every four ticks. Heat Mantle deals 0.1 each second plus refreshed burning. Firebending kicks ignite for one second; ordinary jabs do not ignite. The loaded Counterflame still multiplies a jab by 2.2. Full formulas and unlock-tier comparisons are in [Stamina and balance](stamina-balance.md#every-damage-review).
