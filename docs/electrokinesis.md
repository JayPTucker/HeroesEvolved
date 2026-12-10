# Electrokinesis

See [ranged attack distances](projectile-ranges.md) for the current projectile and beam ranges.

Power source: [Electric Manipulation](https://heroes.fandom.com/wiki/Electric_Manipulation). Blue, crackling
current is the look; a weakness to water is the drawback. Numbers are configurable starting values.

## Passive

- **Charge (0–100):** static builds in you as you fight. Each shock adds 3 (2 per Live Current
  pulse), sprinting adds 2 a second, and standing in a thunderstorm adds 3 a second. It starts
  draining eight seconds after you stop.
  - **Charged (50+):** Chain Lightning leaps one extra time, and Static Touch hits 2 harder.
  - **Overcharged (100):** your next power is **empowered** and spends the whole Charge (see the table).
  - **Any other ability at 50+:** a move that isn't one of Electrokinesis's own (another power you carry, an Echo, a
    skill or class move) drinks the whole Charge and lands harder: **+25% at 50, up to +50% at 100**, on its damage for
    two seconds and on its reach where the move has one. A crackle of current runs over you as it goes in.
- **You can see your Charge.** A faint field of blue-white current hugs your body just off the skin (and your
  armour, when you wear it), scrolling and flickering. It is barely there at low Charge, brighter and livelier as it
  fills, and at 100 it pulses. Small arcs crawl over your arms, legs and chest now and then, spit off your fingertips
  and leap from one hand to the other; more of them, more often, the fuller you are. The field follows every pose,
  and in first person you see it on your hands. Everyone near you sees it too, so a full Charge is a warning.
- **The Charge meter** is a ring at the top left, under your ability keys with the other powers' rings (an empath
  carrying Electrokinesis sees it too), shown whenever you hold any Charge: your Charge in the middle and a notch at 50. It is blue while building, turns pale
  blue at **CHARGED** and flashes white at **OVERCHARGED**, with a burst and sparks off the rim when it fills. When
  you spend Charge the ring empties with a pale trail showing what went; if a move is ever refused for lack of
  Charge, the ring shakes and the number turns red.
- **Lightning feeds you.** Lightning never hurts you: it restores 30 stamina and fills your Charge.
  Thunderstorms also speed up stamina regeneration.
- **Static Touch (level 2):** each punch you can pay 4 stamina for shocks and briefly stuns its target.
- **Water turns on you.** Stepping into water with 20+ Charge dumps all of it at once: it shocks
  enemies in the water around you, and you. Using power while in water also hurts you.
- **Machines:** a bolt or stream that hits a **lightning rod** makes it give off a redstone pulse, and
  one that hits a **copper bulb** toggles it, just as a real strike would. Lightning that lands on anything
  storing **Forge Energy** (a Mekanism cube, a Thermal cell, any FE/RF machine) charges it: Chain Lightning
  4,000 FE, Live Current 10,000 FE a second, Thunderstrike 40,000 FE, and Storm Surge arcs 20,000 FE into
  every machine around you. See [Powers and machines](machines.md).
- **Current runs through metal.** Every Electrokinesis hit carries on through metal the way real electricity
  does. Shock a foe who is standing on or touching metal (an iron floor, rails, a cage of bars, a chain, a
  copper roof, a cauldron), or end a bolt, a held stream, a Ball Lightning burst or a Thunderstrike on metal, and
  the current crawls along every connected block, drawn as a bright thread running block to block, and shocks each
  other foe touching that metal **as the thread reaches them** (a mob riding a minecart counts as touching the
  rails). You and your friends are never shocked by it.

  | | |
  | --- | --- |
  | What conducts | iron, gold, copper (every kind, waxed or weathered) and netherite blocks; other mods' metal blocks (tin, steel, bronze, aluminium...); iron bars, doors and trapdoors; chains, rails, anvils, cauldrons, hoppers, lanterns, bells, lightning rods and weighted pressure plates |
  | How far | up to 64 connected blocks, within 24 blocks of where it went in |
  | How fast | three blocks a tick, so a long run takes a moment to reach the far end |
  | How hard | 60% of the hit, losing 2% a block (never below half of that) |
  | How often | each foe at most once every half second; a held Live Current surges every half second; a shock the metal gives never starts another |

  A lightning rod in the metal gives off its pulse and a copper bulb in it toggles, as a real strike would.
  Builders can add blocks to the `heroesevolved:conductive` block tag.
- **Current runs through water too.** Shock a foe standing or swimming in water, or end a bolt, a stream, a
  Ball Lightning burst or a Thunderstrike in water (or right beside it), and the current spreads through all the
  water connected to that spot: you see branching current race across the surface to each foe in it, and it shocks
  them **as it arrives**. A foe in another pond, or on the bank, is safe. Water hits foes only, but it does not know
  you: **if you are standing in the same water, it comes back into you** as a jolt (half of what reaches you), so
  fight from the bank.

  | | |
  | --- | --- |
  | What conducts | water: ponds, rivers, the sea, waterlogged blocks and bubble columns, as long as it is connected |
  | How far | everywhere the connected water reaches within 24 blocks of where the current went in |
  | How fast | three blocks a tick, like metal |
  | How hard | 60% of the hit, losing 2% a block (never below half of that); your own jolt is half of that again |
  | How often | each foe at most once every half second, at most ten foes; you take at most one jolt a second, however many ways your current comes back |

## Actions

| Key | Level | Action | Behavior | Overcharged | Base stamina / cooldown |
| --- | --- | --- | --- | --- | --- |
| G | 1 | Chain Lightning | **Tap** to fork a bolt through foes or prime your own Ball Lightning. **Hold** to use Live Current for up to 4 seconds at 15 stamina per second, locking the target in place. | Two extra leaps and 40% more damage on a tap. Live Current deals 25% more damage. | 18 / 1.25 s |
| H | 2 | Ball Lightning | Send an orb that curves toward exposed foes, lashes them in flight and bursts on contact. **Shift + H** bursts it early. Hit it with Chain Lightning to stop it in place and trigger a wider burst after a brief warning. | Lashes two foes and deals a larger burst. | 25 / 3 s |
| Z | 3 | Thunderstrike | Mark an impact with a warning ring and rising streamers for 0.8 seconds. Creepers charge and pigs transform on exposed impacts. Striking water sends the current through all of it (see "Current runs through water too"). | Three separately marked strikes. | 45 / 10 s |
| X | 4 | Ride the Lightning | Run as a bolt along the ground in the direction you face: up short ledges, down slopes and drops of up to four and a half blocks, stopping at the edge of a deeper one. Ridden mid-jump, it starts from the ground under you. Shocks foes close to the route. The ground you crossed stays live for 3 seconds. | 60% farther. | 30 / 5 s |
| V | 5 | Storm Surge | Lift off and gather charge for 1.5 seconds inside a marked perimeter, then release through exposed foes within 10 blocks or 16 in a thunderstorm. Spending 10 Charge adds 1 damage. **Shift + V** cancels the wind-up. | Spends all Charge on release. | 110 / 120 s |

Overexerting leaves you slowed and lashes exposed foes nearby. Solid cover blocks combat arcs.

## Fighting style: lightning

With no weapon or tool in hand, an electrokinetic fights up close with the current in their fists, the way a firebender fights with fire
(see [pyrokinesis.md](pyrokinesis.md#firebending-fists-feet-and-dodges)). Clicking a block still digs it; holding an
item fights the ordinary way.

### Strikes (left-click with no weapon or tool in hand)

| Strike | Level | What happens | Stamina |
| --- | --- | --- | --- |
| **Spark Jab** | 1 | The lead fist snaps out and a spark leaps from the knuckles. Lightning finds the nearest body within about a block of your aim, out to 12 blocks: 0.8 + 0.2 × level damage (+1 when Charged), and a jolt. With nothing to hit, it cracks against a block or dies in the air. | 2 |
| **Spark Cross** | 1 | The same from the rear fist. Sparks alternate jab, cross, jab while you keep clicking. | 2 |
| **Thunderclap** | 2 | The third click of a combo. Both palms swing in and slam together in front of your chest: a fan of forks blows across a 6-block cone, 0.8 + 0.2 × level damage, throwing foes back and locking their legs for 1.5 s. **At full Charge** it spends it all: 9 blocks and 60% more damage. | 5 |
| **Grounding Strike** | 2 | **Crouch and click.** You drop to one knee and drive your palm into the floor: a ring of current runs out 4.5 blocks along the ground, all round you, jolting and slowing everyone on it. | 5 |

- Every hit feeds Charge like the rest of the kit.
- Fighting with wet hands still sends the current back through you. A target that is wet, or **Soaked** by a
  hydrokinetic, takes half again as much.
- Out of stamina, the click lands as a plain punch on whatever you were aiming at.

### Dodges (Movement + a direction)

| Dodge | Level | What happens | Stamina |
| --- | --- | --- | --- |
| **Arc Step** | 1 | **Hold Movement (Left Alt) and press left or right.** You flash about 5 blocks sideways as a bolt. A full-size electrical facade of your body hangs where you stood for a moment, joined to you by a flickering arc. | 8 |
| **Flashback** | 2 | **Hold Movement and press back.** You snap 6 blocks backward and leave a charge of static where you stood: your charged electrical facade crackles harder as a warning ring closes in on it, then bursts 0.6 s later, jolting and freezing anyone standing in it. At level 1, back is a plain Arc Step. | 11 |

- **Evasion:** for the first 8 ticks of a dodge, blows from creatures, players and projectiles miss you. Your landing is
  cushioned for a moment after.
- **Ground Out:** the first blow you evade gives 15 Charge and grounds the attacker. A corona snaps round you and your
  rear fist crackles; your next click within two seconds is a free cross whose spark runs through that attacker,
  wherever they are within 16 blocks, at 50% more damage, then leaps on to up to three foes near them.

### How it looks

Every move is built from the kit's own lightning (indigo halo, blue channel, white core). There are no clean circles
anywhere in the kit: wherever current spreads in a ring (a blast front, a warning's edge, the orbits round a corona) it
is broken into a few crackling arcs that wander off the circle and strike again every tenth of a second, and wherever it
hits the ground it crawls out across the floor in branching channels and leaves them burnt dark behind it.

- **Sparks** flash a corona at the knuckles, race out in two ticks and keep flickering with return strokes. A crackling
  ring blows back off a body they hit; a miss splits and dies in the air.
- **Thunderclap** brings two small coronas together at the palms, a white flash and a crackling ring blown off the
  hands, then a fan of forks opening across the cone with a jagged leading edge.
- **Grounding Strike** drives a bolt down through the palm, burns a dark, branching scorch star into the floor and sends
  the ground discharge out: channels of current racing over the floor to 4.5 blocks, arcs leaping off their tips.
- **Arc Step and Flashback** leave a full-size, three-dimensional electrical facade behind: a solid-shaped head,
  torso, arms and legs wrapped in scrolling blue-white charge, like the field around a charged creeper. Your armour's
  shapes (a suit's fins and plates, a helmet's crest) and whatever you held stand in the same field. The body
  stays frozen at the departure point while the field crawls over its surface, then fades away. Flashback holds it
  until the static bursts. Short Circuit uses the same charged facade; none of these effects draw line skeletons.
  Current crawls out over the ground at both ends of the dodge. Minimal particles keeps the main field and omits the
  outer sheen.

The body moves too, and every move shows off: an easy lean back onto one hip, a fast snap from the front shoulder,
then a little shake-out as if the current is still in you. Sparks are boxer's punches from a high guard, with the
shoulders turning into each one. The clap leans back with the arms wide, then folds into the swing. The slam drops you
to one knee with a hand driven at the floor. A sideways flash leans along its line with both arms flung back, and a
Flashback throws the body back as the bolt yanks you. Casting leans back while the hand loads and snaps through as the
bolt goes; Thunderstrike holds a hand up at the sky until the bolt lands; the stream is held loose on one hip. Your
awakening hunches you round your fists, jittering as the current climbs, then throws your arms up at the sky as the
lightning answers.

The controls can be switched off with `fightingStyleStrikes` and `fightingStyleDodges` in the client config. Stamina costs
and the dodge cooldown are under `electrokinesis` in the common config.

## Look and sound

Indigo outlines frame blue channels with pale centers. A tap gathers at your palm before the forks
run from target to target. Live Current braids around the main arc, and Ball Lightning carries three
rotating arcs around its core. Rising streamers converge at each Thunderstrike marker before the
bolt drops. Ride the Lightning leaves a dim ground trace that flickers until it cools. Storm Surge
coils around your chest as you rise, then a pulse spreads out under successive thunderbolts.

Strikes and bursts briefly light nearby blocks. Every sound is real electricity's own (December 2026), not
borrowed beacons or lightning pitched up:

| Sound | What it is | Where you hear it |
| --- | --- | --- |
| **Zap** | one hard snap and a short ragged arc | jabs, forks, Ball Lightning's sparks, the far end of Live Current, a Flash |
| **Bolt** | the leader's sizzle, then a close strike's tearing crack and a short roll | Thunderstrike, the slam, Ride the Lightning's landing, combos |
| **Thunder** | a big crack that rolls away, swelling as farther stretches of the bolt are heard | an overcharged clap, Storm Surge, the Ultimates |
| **Power up** | a contactor's clunk, a hum swelling under a charging whine, sparks | Overcharge, Storm Surge starting, Thunderstrike's warning |
| **Power down** | the hum and whine sagging, the current sputtering out, a last pop, metal ticking as it cools | letting go of Live Current, Storm Surge ending, the Kill Switch, a Blackout |
| **Arc** | a live arc held a moment, buzzing at mains rate, then breaking with a pop | Live Current, relays, Winchline, the Blackout's siphon |
| **Fry** | a short circuit: a pop, a dying sizzle, a breath of smoke | a backfire, Short Circuit, jamming a gun |

Your own power's cues (a press, a charge, a blow landing, a strike, a dodge) are made the same way: trains of real
discharges, never a buzzing tone.

Each base power has its own arm pose. Chain Lightning draws the hand back and snaps it forward, Live Current
holds it out trembling, Thunderstrike raises it to the sky, and Storm Surge coils the arms in, then flings them wide.
**Ball Lightning** cups both palms round the forming orb in front of the chest and pushes it out from between them.
**Ride the Lightning** whips both arms straight back past the hips as the body becomes the bolt.

## Skill tree

**When they open.** A skill never opens before the move it changes, and what sits under it waits with it. Counterweight answers Shift + Chain Lightning, so Storm Geometry opens at Level 1 like the others. Winchline sits under Arc Lattice, whose wires it reels along.

**Arc Lance** reaches its listed 80-block range and forks to up to two exposed foes near its target.
**Static Screen** marks the area where it reflects projectiles. **Overcharge** fills Charge as well
as granting Speed II and Haste II.

How each skill looks:

| Skill | What you see |
| --- | --- |
| Arc Lance | The casting arm locks straight, braced by the other hand, and kicks up with the recoil. The shot is one dead-straight beam, white at the core, with a coil of ions spinning down it and rings blown off the palm; as it fades it breaks back into ordinary forked lightning, which then leaps to the nearby foes. |
| Static Screen | The arms fling wide and a ring of struts rises round you, crowned by a broken ring. |
| Overcharge | Fists clench at your sides and shake as a band of current climbs your body from the feet to the crown, then the arms flex out as it flares off your chest in a ring. |
| Circuit Thread | A flat palm laid toward the metal, trembling. Current crawls from it into the first conductor, then from block to block, and each block's edges light up as it arrives. |
| Ground Sink | A hand raised overhead and driven down at the ground: a strike into the floor, and a rod of current left standing in grounding rings, its tip glowing brighter as it stores projectile energy. Cast again and the rod blows, forking into everything nearby. |
| Arc Lattice | A two-finger flick sends a spark to the surface, where a small three-pronged pylon is planted. Anchors are joined by taut, slightly sagging wires with a bead of light running along them. |
| Blackout | See below. |

The class Ultimates have their own pieces too ([Classes](classes.md)): Thunderhead's storm cloud and colossal bolt, Storm Shell's crawling shell, and Restart's heartbeat running from friend to friend.

### Machines and magnetism

Each branch opens on a node that changes a move you already have, and its Mastery adds a second one. (These six took
the place of the old flat stamina, damage and cooldown bonuses, and carry what used to be Technopathy: a technopath in
an older world wakes up as an electrokinetic if Electrokinesis is free.)

| Node | Branch, Power Level | How you use it | What it does | What you see |
| --- | --- | --- | --- | --- |
| **Remote Hand** | Conductor, 1 | Tap Chain Lightning at a lever, button, door, trapdoor, fence gate or copper bulb. Shift + tap to turn it off or close it. | Current works the device, through every protection a hand would need. Tap a copper, iron or chain conductor instead and current runs through it (up to 48 connected blocks) to every control it touches, up to six: all ON / OPEN, or with Shift all OFF / CLOSED. It never closes a door on anyone standing in it. | The bolt lands, current crawls along the conductor, and each device's edges light up as it switches. |
| **Kill Switch** | Conductor, 6 | Shift + tap Chain Lightning at a powered machine. | Anything holding Forge Energy, or Create machinery, shuts off for five seconds and then wakes exactly as it was. An Ability Dampener's projector is a machine too: kill it from outside its field and the field drops until it wakes. A plain tap still charges a machine. | The machine's edges light, then a bright line sweeps down it from the top and everything above it goes dark. |
| **Dead Trigger** | Groundkeeper, 1 | Automatic. | Chain Lightning, Live Current and your Spark strikes jam the gun in a target's hand for three seconds (the **Jammed** effect): it won't fire or reload. A jammed Company guard puts his pistol or taser down and swings it instead. On players it obeys PvP. | Short sparks spit from the gun hand round a knot of current for as long as the jam lasts. |
| **Return to Sender** | Groundkeeper, 6 | Raise Static Screen. | The screen catches bullets as well as arrows, the moment they cross its edge, and sends every shot back at whoever fired it when there's a clear line to them (otherwise straight back the way it came). A returned shot is yours. | A fork of lightning throws the shot back off the screen's edge. |
| **Counterweight** | Storm Geometry, 1 | Shift + tap Chain Lightning (or, from Level 10, Shift + Ride the Lightning), aimed at iron, copper, chain, a rail, a lightning rod, an anvil, a lantern or one of your own lattice anchors within 24 blocks. | A magnetic line hauls you there at speed, up walls too, and lifts you a little as you arrive so you can catch a ledge. You take no fall damage from the haul or just after it. A device or machine you aim at answers first (Remote Hand, Kill Switch); aimed at anything else, Shift + Chain Lightning strikes and Shift + Ride blinks as usual. | Your arm is thrown straight at the metal and a taut line of current joins your hand to it, beads of light running out along it. |
| **Winchline** | Storm Geometry (under Arc Lattice), 6 | Arc Lattice. | A wire that catches someone reels them toward its nearest anchor for a second. A wall or cover between them snaps the line. | A taut line from the anchor to the body, a ring of current round them, and your fist yanked back. |

### Signature: Blackout

Groundkeeper's signature ability hangs under **Return to Sender** (Level 10, 3 points, 45 stamina,
30 s cooldown). You drink the grid.

1. **The siphon (1 s).** She lifts her arms and every powered thing within 12 blocks throws an arc into her
   chest: Forge Energy machines, Create machinery, redstone blocks, lit lamps and live wire. The arcs come
   faster as the pull builds, with motes of light running along them into her.
2. **The pulse.** Branching channels of current race over the ground out to 20 blocks and leave dark burns behind.
   For 12 seconds redstone gives no signal, FE machines are drained and stop, Create's
   shafts seize, and energy items enemies carry are drained (see [Powers and machines](machines.md)).
   Enemies within 12 blocks are shocked (5 + level), slowed and plunged into **Darkness**.
3. **The payoff.** The pulse gives 20 Charge, plus 1 per 2,000 FE drained, plus 3 per machine (up to 10).
   Drink a big enough grid and you come out of it Overcharged.

## Previewing

```bash
./gradlew runClient --init-script tools/electro-preview.init.gradle
```

casts the base powers, the Ball Lightning combo, Blackout and Static Screen, and saves screenshots in
`build/electro-preview/screenshots/`. The gameplay checks are in
`src/gametest/java/com/jayptucker/heroesevolved/electro/ElectroGameTests.java`.

```bash
./gradlew runClient --init-script tools/lightning-preview.init.gradle
```

photographs the fighting style (sparks, the Thunderclap, Grounding Strike, Arc Step, Flashback, Ground Out and first
person) into `build/lightning-preview/screenshots/`; its checks are in `ElectroCombatGameTests.java`.

## Charged Edge

From Power Level 3 you can charge the tool or weapon in your hand (**Charged Edge**: +1 damage, half of each blow
jumps to the nearest other foe, to two if the one you hit is wet, and you dig a quarter faster). Put it on a key from
Loadout. The details: [conjuring.md](conjuring.md).

## Power combos

From Power Level 3, you and a friend whose power fits yours can strike as one: when a foe within 8 blocks of
you both glows gold, one of you presses **C** on it and the other presses **C** within 8 seconds. Each combo
costs you both 20 stamina and a minute's wait. Shift + C switches combos off and on. The rules every combo
shares are in [power-combos.md](power-combos.md).

| Combo | With | What happens |
|---|---|---|
| **Thousand Thunders** | Space-Time Manipulation | The time-bender folds space open round the foe and a copy of you steps out of each fold; on one tick every one of you fires a bolt into it. |
| **Live Water** | Hydrokinesis | The waterbender closes a sphere of water round the foe; you drive a lance of lightning into it, it bursts, and the current runs on through every soaked foe near. |
| **Ice Storm** | Cryokinesis | The cryokinetic gathers a hail cloud over the foe; you send a leader up into it, light it from inside and bring three bolts down out of it. |
| **Stormgate** | Vibe | Vibe tears a breach open over the foe into a storm somewhere else; you call it through, three small bolts and then the great one. |
| **Railgun** | Matter Assembly | The engineer builds rails toward the foe; your current leaps over it to them, ladders up their length and fires the slug through the foe and on down the line. |
| **Synapse** | Telepathy | The telepath maps the foe's nerves; your bolt runs down every one of them and locks it up for 3 seconds. |

