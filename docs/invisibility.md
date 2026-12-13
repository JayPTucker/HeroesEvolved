# Invisibility — light bent and made solid

See [ranged attack distances](projectile-ranges.md) for the current projectile and beam ranges.

Invisibility bends light. Bent round a body, it hides you, your friends and the things you touch. Bent hard enough, it turns
solid: **force fields** that block, carry, hold, crush and burst. Every move shares one picture, **a lens of
clear light**, and the moves feed each other: blocked hits charge the Push, the Push sends bubbles rolling, a Nova
punishes anything you are holding and breaks your constructs into shards.

The action IDs and all eighteen skill IDs are kept from the earlier kits, so saved loadouts, purchases,
`power_balance.json` and config keys carry over. Only names, descriptions and mechanics changed.

## Base actions

These are the default keys; learned active skills can replace them as usual.

| Key | Level | Action (ID) | What it does | Stamina / cooldown |
| --- | --- | --- | --- | --- |
| G | 1 | **Fade** (`invisibility_fade`) | Toggle invisibility. Friends (allies, crouching players) and your tamed pets within 3 blocks fade with you while they stay close. Press again or Shift + key to reappear. | 6 / 0.5 s, then 2 a second walking (1 crouched or standing still, 4 sprinting) plus 1 a second per friend sharing it |
| H | 1 | **Lens Shield → Force Push** (`invisibility_silent_step`) | A curved lens of force follows your aim for 3 seconds. It **takes every blow, shot and blast from the front whole** until it has taken 14 + 6 × tier, then shatters and the rest gets through (see [Shells](#shells-and-what-breaks-them)); each hit it takes stores a **Pressure** (up to 6). **Press again** (free) to throw it: a wall of force travels 24 blocks at 2.6 blocks a tick, dealing 4 + level + 2 per Pressure and throwing foes harder for each Pressure. Walls stop it. | 14 / 4 s |
| Z | 2 | **Force Bridge** (`invisibility_unseen_strike`) | A walkable span of force, three blocks wide and up to 12 long, runs the way you face, straight or diagonal (the nearest of the eight compass and in-between directions), and rises or falls as steeply as you look, up to 45 degrees: look up along a diagonal for a diagonal staircase. A diagonal span is a band of cells joined edge to edge, never more than a block apart. Cast while falling, it starts under your feet. It stops where a wall blocks your headroom. You and your friends on it step up its one-block stairs without jumping. Lasts 10 seconds; you can keep two. | 16 / 4 s |
| X | 3 | **Bubble → Crush** (`invisibility_shroud`) | **Aimed at a foe** (up to 20 blocks): seal it in a sphere for 5 seconds. It is held where it was sealed and cannot hurt anyone outside it. **Press again** (free) to crush every foe you hold: 6 + 2 × level + 1.5 per second held. **Aimed at a friend or at nothing**: shelter yourself and up to five friends and pets within 3.5 blocks for 6 seconds; each shell **takes every blow, shot and blast from outside whole** until it has taken 100 + 20 × tier (enough for TNT going off beside you), then shatters (see [Shells](#shells-and-what-breaks-them)). **Aimed at primed TNT or a TNT minecart**: seal it where it is. A blast inside a bubble can be held in: see [Holding a blast in](#holding-a-blast-in). | 25 / 10 s |
| V | 5 | **Force Nova** (`invisibility_ghost_protocol`) | One second of visible wind-up (shells close round you; a ring marks the 12-block reach on the ground), then a burst: up to 12 + 2 × level damage, less toward the edge, and a throw outward. Foes held in bubbles take **double** and are released. Hostile projectiles in range vanish. Your bridges and barriers break into shards that cut foes beside them (4 + level). Then you vanish for 3 seconds. Walls shelter what is behind them. | 90 / 90 s |

### How the moves play together

- **Shield, then Push.** Hold the lens up while they shoot at you, then return their fire as a Push that
  hits harder for every arrow you caught.
- **Bubble, then Push.** A Push that meets a held bubble sends it rolling at 1.15 blocks a tick for over a
  second. It bowls over every foe in its path (5 + level each) and pops against the first wall, hurting its
  passenger.
- **Bubble, then Nova.** Seal the most dangerous foe first; the Nova hits it twice as hard.
- **Bridges and barriers are ammunition.** Build them where the fight will be: the Nova turns them into shrapnel.
- **Fade, then strike.** Force moves are attacks: casting one while faded flickers you visible (unless you
  learn Unseen Force).

### Shells and what breaks them

The Lens Shield and a shelter's shells are strong but not endless: each takes blows whole until it is worn through.

| Shell | Takes | Tier 1 | Tier 5 |
| --- | --- | --- | --- |
| Lens Shield | blows, shots and blasts from the front | 20 | 44 |
| Shelter (each shell) | blows, shots and blasts from outside; a friend's blows pass | 120 | 200 |

- **Worn, not broken:** every hit it takes ripples where it lands, and dark cracks spread over it as it wears.
  The hit that breaks it shatters it into shards, and whatever it couldn't take gets through.
- **Blasts:** primed TNT going off beside you (around 45 harm on Normal) is taken whole by any shelter, so it
  survives one at every tier; a few more wear it through. A blast a shell takes whole doesn't throw you either.
- **Shots** stopped before they land wear it by the damage they would have done (an arrow's, a trident's), others
  by 5. The shot that breaks it goes on through.
- **Not blocked:** falls, fire and lava, drowning, hunger, poison and magic, and anything else a shield couldn't
  stop. Your own blows never wear your shield, but your own TNT does.
- The **Force Barrier** is a wall of solid blocks and doesn't wear; Bastion still halves harm under its dome.

### Holding a blast in

A blast that goes off inside a bubble is held in if the bubble is strong enough. A bubble holds a blast of
2 + tier blocks' radius, and Tight Seal (Bubble's Rank III reward) adds one.

| Blast | Radius | Held from |
| --- | --- | --- |
| Creeper | 3 | tier 1 |
| Primed TNT, TNT minecart | 4 | tier 2 (Power Level 3), or tier 1 with Tight Seal |
| Charged creeper | 6 | tier 4 (Power Level 10), or tier 3 with Tight Seal |

- **Held in:** nothing outside the bubble breaks or gets hurt, and the bubble is spent. A held creeper that
  blows up only blows up itself.
- **Too big:** the blast bursts the bubble and goes on as if it weren't there.
- **Sealing explosives.** Aim Bubble at primed TNT or a TNT minecart (up to 20 blocks) to seal it where it is
  for 5 seconds (8 with Tight Seal, Bubble's Rank III reward). If it goes off in that time, it goes off inside.
- **Someone about to blow.** From tier 4 (Power Level 10), aim Bubble at a radioactive player in Critical Mass
  (or whose containment is failing) or a villager in meltdown, friend or not. The bubble holds their countdown
  back for as long as you keep paying 8 stamina a second and stay within 24 blocks, and nothing of their heat
  gets out. After ten seconds the blast is defused and a player's Core settles at 30. Crush won't close a bubble
  like this.
  - Below tier 4 the heat tears straight through the bubble.
  - Past an empty stamina bar holding it [over-exertion](stamina-balance.md#over-exertion)s. Go too far, or let your body give out, and the bubble gives way and
    the countdown runs on.

## Fighting style: Force Palm

With no weapon or tool in hand you fight in the Force Palm style on the shared fighting-style controls (see [fighting-styles.md](fighting-styles.md#force-palm-invisibility)): jabs through a knuckle lens, a Force Burst fan, a Field Slam dome, a Shield Slide behind a pane, a trampoline Bounce, and stored Pressure released as shards. While you are invisible, the lens is all an enemy sees of the blow.

Your whole body moves carefully, as if the shield could break: side-on behind your forearms with your chin tucked.
Strong moves gather in behind your arms, step low and push with your hips, then lean into the field as if it pushes
back; crushing a bubble or gathering a nova makes you tremble harder as it builds. Fading draws you in small, a
mirror copy steps you aside, and dispersing throws you open. Taking a blow to store Pressure raises your forearms
behind the lens. Your awakening folds you small behind crossed forearms, shaking, until the field bursts out and
throws your arms open.

## Exposure and counterplay

Fade keeps the Exposure system. Movement adds Exposure, sprinting much more than walking, and less as you
level; standing still or crouching lets it settle. At 85 the refraction breaks and you flicker visible for a
second.

How you move also sets what the Fade costs to hold: half its rate while you crouch or stand still, its full rate
while you walk, and twice it while you sprint. Creeping is the cheap, quiet way to stay hidden.

- Attacks and force moves reveal their caster briefly. Damage taken flickers the victim visible without
  ending the Fade. Water, rain and fire give you away.
- Echo Sense, Tremor Sense and the other sensing powers still pierce concealment (and also reveal hidden pets
  and objects).
- A mob that loses you searches your last known position. Within two blocks it can still notice you.
- A foe in a bubble can still be hit by your friends; it simply cannot move or hit back.
- Force Nova's second-long wind-up and its ground ring tell everyone nearby to get out of the way.

## Eighteen-node skill tree

Three branches of interactions, with no blanket stat bonuses (Invisibility is on the no-stat-bonus list in
`SkillTreeService.bonus`). Branch actives route to `invisibility/InvisibilitySkills`.

| Branch | Opening → active → mastery | Technique → upgrade → capstone |
| --- | --- | --- |
| **Veil** (unseen people and things) | **Quiet Light** (`_0_0`): walking builds half the Exposure, and friends sharing your Fade build none → **Vanishing Touch** (`_0_1`): the friend, pet, villager or object under your aim (up to 16 blocks: a boat, a cart, a dropped item, an armour stand) is invisible for 20 s; hunters lose a hidden creature → **Unseen Constructs** (`_0_2`): your shield, bridges, barriers, bubbles and disc are drawn only for you and your friends | **Vanishing Squad** (`smoke_and_mirrors`): you and every friend, pet and companion within 8 blocks fade for 10 s → **Blindfold** (`blindfold`): the enemy you aim at (20 blocks) can't see you or your friends for 6 s (a boss 2 s); press again to step into its blind spot → **Unseen Force** (`assassin`): force moves cast while fully unseen hit 40% harder and don't reveal you |
| **Aegis** (shields and things to stand on) | **Wide Lens** (`_1_0`): the shield is half again as wide and lasts 5 s → **Force Barrier** (`_1_1`): a solid wall 7 wide and 4 tall where you aim (20 blocks) for 10 s → **Safety Net** (`_1_2`): a pad of force catches a fall of 6+ blocks, once every 10 s | **Force Disc** (`pickpocket`): ride a disc that glides where you look for 8 s; crouch to step off and drift down → **Skipping Lens** (`skipping_lens`): a thrown lens strikes up to four enemies in turn, each once, then flies home → **Rebound** (`phantom`): projectiles your shield, Push, barrier or shelter stops fly back at whoever fired them |
| **Pressure** (blasts and containment) | **Hard Push** (`_2_0`): Push reaches 32 blocks and throws half again as hard → **Pinpoint** (`_2_1`): a bead of force at a foe up to 24 blocks: 6 + level damage and it pops them into the air → **Pressure Mine** (`pressure_mine`): a knot of force pressed into the ground; an enemy stepping on it, or your second press, flares its reach and bursts it | **Kinetic Shell** (`cloak_field`): seal up to 4 foes within 6 blocks of where you aim for 3 s; one Crush closes them all, at 12% of a normal Crush's damage → **Pressure Chain** (`wider_cloak`): a crushed bubble bursts onto foes within 4 blocks for half the crush damage → **Implosion** (`claudes_lesson`): the Nova's wind-up pulls foes within 16 blocks inward and seals the six nearest, so the burst strikes them all double |

**Rank rewards.** Long Vanish, Steady Disc and Tight Seal are no longer on the tree (December 2026): each only made one
move bigger, so that move earns it by use, at **Rank III** (75 uses), and points can't buy it. Their places hold three new
actives: Blindfold, Skipping Lens and Pressure Mine. A save that had bought one gets its point back. The move's card says
what its Rank III brings, and chat tells you when it comes. (Tight Seal keeps its old id, `invisibility_2_2`.)

| Rank reward (Rank III) | Earned by | What it does |
| --- | --- | --- |
| **Long Vanish** | Vanishing Squad | Vanishing Squad reaches 12 blocks and lasts 20 seconds, and Vanishing Touch reaches 24 blocks and lasts 40 seconds. |
| **Steady Disc** | Force Disc | Force Disc lasts 16 seconds, and Force Bridges stand for 20 seconds instead of 10. |
| **Tight Seal** | Bubble | Bubbles hold foes for 8 seconds instead of 5, crushing them deals 50% more damage, and they hold in a blast one block bigger. |

### The three new actives

| Skill | Branch, after | Stamina / cooldown | What it does |
| --- | --- | --- | --- |
| **Blindfold** | Veil, after Vanishing Squad (Level 4) | 21 / 15 s | Bend the light round the eyes of the enemy you aim at, up to 20 blocks away: for **6 seconds** it can't see you or your friends. A creature drops you as its target and can't take you or a friend again, however close (it still fights anyone else); a player is blinded. **Press again** while it lasts (free, once) to step into its blind spot: behind its back, facing it, or round its side if its back is in a wall. A boss is blinded for only **2 seconds**. |
| **Skipping Lens** | Aegis, after Force Disc (Level 4) | 24 / 12 s | Throw a lens of force at the enemy you aim at, up to 20 blocks away. It strikes for **4 + half a point per level**, skips to the nearest other enemy within **8 blocks** that it can reach in a clear line and strikes again, up to **four enemies, each once**, then flies back to your hand. One lens at a time. A boss is struck but not thrown. |
| **Pressure Mine** | Pressure, after Pinpoint (Level 3) | 23 / 12 s | Press a knot of force into the ground where you aim, or under the enemy you aim at, up to 20 blocks away; it lasts **30 seconds**. When an enemy steps onto it, or when you **press again** (free), its whole reach flares on the ground for **half a second**, everyone can see it, then it bursts: **5 + level** at its middle, falling to two thirds at its 4-block edge, enemies thrown up and out. Step out of the ring to dodge it. One mine at a time. |

Good combinations: **Pinpoint → Bubble** holds a foe in mid-air; **Kinetic Shell → Push** rolls one bubble into
the others; **Unseen Constructs + Force Barrier** builds a wall your foes cannot see; **Vanishing Squad →
Implosion** brings the whole team in unseen for the finisher; **Blindfold → step → Bubble** seals a hunter from
behind before it sees you; **Force Push → Pressure Mine** throws a foe onto the mine; and **Skipping Lens** cast while
fully unseen (with **Unseen Force**) strikes every foe in the chain 40% harder.

### Signature: Bastion

Under Aegis, after Safety Net. Throw up a **dome of force 6 blocks round where you stand** for six
seconds: a hexagonal lattice, brightest at its edges, a sheen climbing it. **Shots from outside glance off it and fly
back** (each glance ripples the wall), **foes inside are shoved out** through it, and **friends under it take half
damage**. When it ends, or when you **press again**, it bursts outward: **3 + tier** to every foe within 9 blocks, thrown
clear.

## What the player sees

One idea runs through every move: **a lens of bent light**. Every field is a clear, faintly blue sheet or shell
with a bright rim where you see it edge-on and a fine triangular facet lattice that flashes where it is
struck. All of it is drawn by `client/effects/setpiece/ForceArt` from four shared shapes: `lens` (a bowed round
sheet), `pane` (a flat sheet with facets and lit edges), `cage` (a sphere wrapped in six great circles, the
geodesic bubble) and `facet` (a tumbling triangle shard). Palette: `9CC8FF` field, `E8F4FF` edge, `3F6FD8` deep
halo, `B6A2FF` violet sheen, `1E2A44` stress cracks (drawn with normal blending).

- **Fade**: the refracted silhouette peels away (the existing optical effects), and your own hands become
  faint contours. Pets beside you go with you.
- **Lens Shield**: the palms rise and a bowed lens opens in front of them, held up by two threads of light from
  the hands. Each Pressure adds a violet ring inside the rim; a hit makes a facet ripple where it lands, and
  jagged cracks (a dark core and a faint bright seam) spread out from its middle as it wears. Worn through, it
  bursts into shards with a flash.
- **Force Push**: a white flash at the palms, then the lens flies forward and widens, with two fading ghosts
  behind it and a wake of pressure rings.
- **Force Bridge and Force Barrier**: a bright seam runs along the span (or rises up the wall) and leaves the
  faceted panes behind; rails glow along the bridge's edges and risers mark each step (on a diagonal, every cell's
  top is its own pane, each outer cell shows its own side down the stepped edges, and the rails follow them). The panes are exactly the solid cells (temporary
  `minecraft:barrier` blocks, which are invisible on their own).
- **Bubble**: a geodesic cage with a violet sheen closes round the foe and turns slowly; a shelter is larger,
  paler and without the sheen; each hit on it ripples where it lands and cracks spread over it as it wears, until it
  pops into facets. **Crush**: the cage shrinks to a third of its size as dark stress cracks spread
  over it, then pops into tumbling facets. A **rolling** bubble spins about its direction of travel.
- **Force Nova**: shells close in round the body while the reach is drawn on the ground; then a flash, a
  geodesic shell racing out to 12 blocks with a violet one behind it, a three-layer shock ring on the ground and
  facets drifting away. Implosion adds violet spokes running inward along the ground.
- **Vanishing Touch**: a cage closes round the target until even its rim is gone. **Vanishing Squad**: a pale
  dome sweeps out to its reach.
- **Pinpoint**: a bead with a three-layer streak, then a small lens pop. **Force Disc**: a faceted disc under
  the feet shedding rings below. **Safety Net**: a lens that dips under the landing and ripples out.
- **Blindfold**: a thread of light leaves your hand along an arc and reaches the foe's eyes; a band runs round its
  head from the face to the back and snaps shut with a bright seam, and a small violet lens settles over its eyes,
  turning, with a sheen across it. **The step**: where you stood a pane of light turns edge-on and folds shut, a
  thin seam runs low to its back, and a second pane opens there as you step out of it.
- **Skipping Lens**: a small lens leaves your hand spinning flat, tilted into its path, with a streak and two fading
  ghosts; each foe it reaches flashes, a ring opens on the struck face and chips fly off it; it skips on, and comes
  home smaller to your palm with a small flash.
- **Pressure Mine**: a bead flies from your hand along an arc and is pressed flat into the ground with a bright seam
  and a sheen: a faint faceted lens with three small rings turning round a bead above it, and a faint ring where a
  foe sets it off. Lit, its whole 4-block reach flares on the ground in three layers while a second ring grows from
  its middle to meet the edge exactly as it bursts: a flash, a low dome of force thrown out, a shock ring and facets
  flung up. With **Unseen Constructs** your foes can't see the armed mine, but everyone sees it flare.

Arm poses (third and first person): `FORCE_SHIELD` (palms up behind the lens), `FORCE_PUSH` (draw back and
thrust), `FORCE_BUILD` (a low sweep), `FORCE_BUBBLE` (one hand aimed, sealing), `FORCE_CRUSH` (hands closing,
trembling) and `FORCE_NOVA` (arms gathered, then flung wide). Fade, Touch and Squad use the older optical
poses. Blindfold draws two fingers across (`OPTICAL_SPLIT`) and steps with `OPTICAL_VEIL`; Skipping Lens is thrown
with the Push's thrust and caught with `FORCE_SHIELD`; Pressure Mine is pressed in with `FORCE_BUILD` and set off with
`FORCE_CRUSH`. The shield, bridges, bubbles and disc are re-sent as short set pieces every ten ticks while they last, each
fading in and out over two ticks.

Sounds are re-pitched vanilla sounds: amethyst resonance and beacon tones for fields forming, the wind-charge
burst for pushes and pops, glass breaking for bubbles bursting.

## Power combos

From Power Level 3, you and a friend whose power fits yours can strike as one: when a foe within 8 blocks of
you both glows gold, one of you presses **C** on it and the other presses **C** within 8 seconds. Each combo
costs you both 20 stamina and a minute's wait. Shift + C switches combos off and on. The rules every combo
shares are in [power-combos.md](power-combos.md).

| Combo | With | What happens |
|---|---|---|
| **Echo Chamber** | Sonic Resonance | You raise a dome of force over the foe: its plan, then panes flying from your hand and snapping in, one doorway left open toward the sonic. They cry into it, the last pane shuts behind the cry, and it runs round the walls, louder every lap, until the dome bursts in shards and sound. Every foe takes the shards, even one sound can't touch. |
| **Containment** | Induced Radioactivity | Three rings of force close into a sphere round the foe, held shut from your palm. The radioactive player pours their heat into it until it goes critical; then you open it at the top only, and the blast goes straight up. The foe takes all of it, with the sickness, and nothing round it is hurt, so it is safe beside a friend. |

## Implementation notes

- `invisibility/InvisibilityService` owns Fade, Exposure, shared Fades, hidden creatures and objects
  (`hide`/`unhide`, sent with `UnseenPayload`) and Vanishing Squad. Non-living hidden things are skipped by
  `mixin/UnseenObjectMixin`.
- `invisibility/ForceFieldService` owns every field: shields, travelling Push waves, constructs (cells placed
  with `cryo/TemporaryBlocks`, restored without effects when the construct ends), bubbles (hold, crush, roll,
  shelter), the Nova, the disc, Pinpoint, Kinetic Shell and Safety Net.
- `invisibility/ForceGeometry` holds the shapes shared by the server and the art: the shield's centre, radius
  and sag, the Push's speed and reach, bubble radii, the crush curve and the bridge's cell layout.
- `invisibility/InvisibilitySkills` holds the node IDs and routes the six tree actives.
- The old Mirage decoys (`OpticalDecoyService`, its client and two payloads) were removed; the network protocol
  version was bumped.

## Cleanup

Death, logout, dimension changes, power removal, suppression and immobilization end Fade, shields, waves,
constructs, bubbles the player made or is held in, the Nova wind-up and the disc. Constructs restore exactly
what was there. Hidden creatures and objects return when their time ends, when hurt or set alight, or when
a sensing power reveals them. A pre-existing vanilla Invisibility potion is restored when Fade ends.

## Verification

`InvisibilityGameTests` covers Fade, Exposure, reveals, shared Fades, potion restoring, a borrowed Fade, the
shield stopping arrows and storing Pressure, the shield taking blows and blasts whole until it shatters, the Push hurting and throwing, Rebound, the bridge (solid, three
lanes, stopped by a wall, a step-up for those on it, restored exactly; laid on the diagonal as a band joined edge to
edge; every heading's steepest climb and drop walkable, a block at most between neighbours), the barrier, the bubble holding and silencing a foe, the crush,
the roll, the shelter taking blows and arrows whole and being worn by them, a tier-one shelter living through TNT
beside you and breaking under more, the Nova's wind-up and double damage, Vanishing Touch,
Vanishing Squad, the disc, Safety Net, Pinpoint, Kinetic Shell, Pressure Chain, Implosion, Unseen Force and
saved node identities. The full suite runs with
`./gradlew runGameTestServer --init-script tools/rewind-gametest.init.gradle`.

The preview `./gradlew runClient --init-script tools/invisibility-preview.init.gradle` casts every base action
and tree ability 600+ blocks from spawn and saves screenshots to `build/invisibility-preview/screenshots/`.

## Damage and stamina

Kinetic Shell can hold four foes, so each of its bubbles crushes for 12% of the single-target Bubble formula. Skipping
Lens strikes each foe once (4 + tier/2), so a lone foe takes one strike; Pressure Mine deals (5 + tier) at its middle,
falling to 65% at 4 blocks. The ordinary Bubble retains its full crush. Full formulas and unlock-tier comparisons are in [Stamina and balance](stamina-balance.md#every-damage-review).
