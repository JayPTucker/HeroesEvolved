# Cryokinesis

See [ranged attack distances](projectile-ranges.md) for the current projectile and beam ranges.

Cryokinesis draws on Killer Frost's heat absorption. Ice Blast builds **Frost** while it draws
energy out of flames and unstable reactors. Solid ice construction, Glacier Ride and deliberate
shatters let you turn that cold into cover, movement and burst damage.

The five base action IDs and all eighteen purchased skill IDs stay compatible with existing
saves and loadouts. Their displayed names and controls have been redesigned.

## Frost and counterplay

Cold slows a target before enough accumulated Frost forms a brittle shell. Frost uses the
existing chill system, including vanilla frost overlay, shivering and a transient movement
penalty. It starts settling after cold is no longer applied. Bosses chill rather than being
held indefinitely, and cold-immune creatures resist the freeze.

- Ice Blast builds Frost on the first enemy in its path. Release to stop the blast.
- Crystal Prison primes an unprepared target with Frost; prepared cold forms a solid shell.
- Physical hits can shatter frozen targets. The caster can deliberately shatter their own
  prepared prison with its follow-up key press.
- Frozen players can press **Jump or Attack** to crack the shell. Accepted presses are rate
  limited, and stronger casters require more deliberate struggles. An on-screen fracture
  display and visible cracks show progress.
- Heat thaws the ice, and a teammate can break a prison with a strike. A short thaw grace
  prevents a player being immediately locked into another freeze.
- **A frozen player's voice is muffled.** On Simple Voice Chat their voice comes from inside the
  ice: the bright part of speech is gone (everything above about 1 kHz), what is left sounds boxed
  in by the shell, a little quieter and shivering. Everyone hears it that way: nearby, in a voice
  chat group, over a Simple Radio and through Far Hearing. The ice closes over a sentence in about a
  tenth of a second and lets it go over a third of a second after the thaw, so nothing clicks. A
  telepathic link (Mind Link, Hive Link, Mind Network, the inner voice) still carries the words
  clearly: the ice is round the mouth, not the mind.
- The caster and allies are excluded from the deliberate hostile shatter burst.

## Cold against fuses, flames and shots

- **Creepers.** Cold puts a creeper's fuse out. One pulse of Ice Blast runs a hissing creeper's fuse back to nothing
  and snuffs a fuse lit with flint and steel; while it stays chilled its fuse can't catch again. Freezing it solid
  puts the fuse out for good.
- **Primed TNT** caught in the Ice Blast stream goes out and drops as a block of TNT where it was.
- **Arrows** fired by enemies freeze as they cross the stream: they stop dead and drop, and can't hurt anyone they
  fall on. Blaze and ghast fireballs are put out. Your own and your allies' shots pass through.
- **Undead in daylight still freeze.** Burning in sunlight (or from a flaming arrow) used to melt the cold every
  tick, so skeletons and zombies by day never froze. Now the cold puts that fire out at a small cost. Lava or
  standing in fire still melts it at once.
- **Leather doesn't protect a mob.** Vanilla lets one piece of leather armour make anything immune to freezing, and
  skeletons and zombies spawn wearing it. Against a Cryokinetic it only protects players. Cold-immune creatures
  (strays, polar bears, snow golems) still resist.

## Freezing terrain

Hold **Ice Blast** or the **Freeze Gun** on a surface. A patch
of frost grows across the exposed **3 × 3** area around the hit. The block under your
aim freezes first. Cold builds two-thirds as fast along its edges and half as fast at the
corners, and no neighbour finishes before the block you aim at.

You can watch the change spread. Rime grows over each struck face, and cracks run through each
solid block as it turns brittle, so the patch whitens and splits from the middle outward. Harder
blocks take longer (the cold a block needs is 20 + 8 × √hardness):

| Material | Aimed block | Whole patch |
| --- | --- | --- |
| Water | half a second | about a second |
| Lava | about a second | about two and a half seconds |
| Stone, dirt, wood | about a second and a half | about three seconds |
| Obsidian | about four seconds | about eight seconds (one full Ice Blast) |

Crystal Lance and Frost Armor shards also spread cold on impact. A Lance adds three times as
much as a shard. Unfinished frost and its cracks fade four seconds after the last cold hit,
and the block starts again from nothing.

Solid blocks turn into brittle ice you can break by hand. Break it within twelve
seconds to clear the block, or let it thaw back into its original material. The ice
yields no drops. Water turns into ordinary ice, and lava cools into obsidian. World
protection applies to terrain changes. Unbreakable blocks, blocks with inventories and
waterlogged blocks are ineligible.

| Block | Freezes into |
| --- | --- |
| Full blocks and stairs | a full block of ice (the ice fills the step) |
| A bottom slab | the bottom half, so a floor of slabs is walked on at the same height |
| A top slab | the top half |
| Fences, walls, panes, doors and other thin blocks | nothing: they are left alone |

A thawed stair or slab comes back exactly as it was, facing the same way.

## Heat absorption

- **Keep a safe distance.** Near the end of a meltdown its lethal near-field reaches 12 blocks. Ice Blast reaches 24 blocks, so
  emergency cooling can begin from outside that field. Entering the field still requires a full radiation or velocity
  suit (see [Meltdowns, friction and the suits](protective-suits.md)).

- **Reactor rescue.** Aim Ice Blast directly at a radioactive player during their warning or
  charge. Ice Blast pauses the countdown while it stays on target. Keep it there for 12 seconds
  to drain Core to 30 or below and cancel the detonation. Losing contact resumes the countdown
  and resets stabilization progress.
  A villager in meltdown is cooled the same way: twelve seconds on him and he is safe, and the cold never counts as
  hurting him (see [the emergency band](emergency-band.md)).
  This works with PvP disabled and leaves the reactor unharmed. Allies and crouching players
  can also be cooled before they go critical. With PvP enabled, the blast can drain a hostile
  reactor that is already running hot.
- **Pyrokinesis.** Ice Blast on a hostile Pyro user or a solid freeze snuffs their active
  Breath, flight jets, and ongoing fire attacks. Ice Blast also puts out exposed fire and
  soul fire in its path where you can edit blocks.
- **Shatter payoff.** Stealing heat refunds some stamina. Absorb enough in one cast or finish
  a reactor rescue to empower your next Crystal Prison shatter for 12 seconds. The burst
  reaches 4.5 blocks and deals 12 base damage, up from 3 blocks and 8 base damage.

## Base actions

These are the default keys; optional learned skills can replace them as usual.

| Key | Level | Action | Behavior |
| --- | --- | --- | --- |
| G | 1 | **Ice Blast** | Hold to aim a two-handed, 12-block stream of ice. It uses stamina while held and lasts up to eight seconds per cast. |
| H | 2 | **Glacial Sculpt** | Aim at a clear surface to grow a faceted frost wall. **Shift + H** makes a three-block-wide staircase you can walk up. Aiming at an owned construct reshapes it for eight stamina, with a two-second settling time, even while the new-wall cast is recovering. |
| Z | 3 | **Glacier Ride** | Hold to skate on a ribbon of ice that grows ahead of you; let go to step off. Look and movement keys steer. Speed builds the longer you hold a line. Hold **Space** to climb or **Shift** to descend; **double-tap Space** to leap. Let go of **W** to coast, **S** brakes, Sprint and the scroll wheel go faster. At speed you ram what attacks you, and letting go launches you. |
| X | 4 | **Crystal Prison** | Concentrate cold around a target within twelve blocks. An unprepared cast adds Frost; prepared Frost forms a prison. Press again to shatter that shell, with a short hostile burst around it. |
| V | 5 | **Whiteout** | Aim a growing winter field. A one-second wind-up precedes Frost, snow and rising ice spires. **Shift + V** deliberately collapses the prepared ice and frozen enemies after the wind-up. |

Glacier Ride begins on a supported surface and crosses limited gaps. The ribbon forms
half-block steps ahead of the skater on climbs and descents. It follows their momentum through turns and can widen into
a route for companions. Solid obstructions, exhausted stamina, loss of the power and invalid
terrain end the ride safely. There is no fixed four-second cutoff: a paid hold continues until you release it.
Frozen creatures keep a still pose, including their legs.

| On the ride | What happens |
| --- | --- |
| **Momentum** | Holding a straight line builds speed for about four seconds, up to 55% faster than your speed step; going downhill (Shift) builds it faster, climbing spends it, and hard carves bleed some (half as much with Sure Footing). A thin frost gauge under the crosshair fills with it, with a pip for each speed step. |
| **Coast and brake** | Let go of Forward and you glide on, slowing over about a second. Back brakes hard and spends the momentum. |
| **Leap** (double-tap Space) | 6 stamina. The ice flicks up under your skates and throws you into an arc about two and a half blocks high, turning you once round in the air. A frost ring marks where you will come down, and the glacier rises to catch you there at your take-off height, or on the ground if it is higher (a roof, a hill). Hold Shift in the air to come down to the ground below instead. Frost runs out from the landing and chills whatever was attacking you within 2.5 blocks. |
| **Ram** | At speed (the two top steps, or the first with momentum built), anything attacking you that is in your lane is struck aside and chilled: 2 damage, up to 5 with full momentum, at most once a second for each foe, and 2 stamina for each point. Villagers and animals that aren't attacking you are passed by. |
| **Launch** | Let go at speed and the end of the ribbon curls into a lip that throws you on and up. You sail down under Slow Falling. |

The controls are shown under the crosshair for the first few seconds of each ride. The view widens a little as
momentum builds (scaled by the FOV Effects setting).

A combat sequence is **Ice Blast → Glacial Sculpt → Glacier Ride → Crystal Prison → shatter**.
Whiteout prepares a larger battlefield: cold links the ice, the field grows, and the final
collapse spends what has been built.

## Fighting style: Ice Skater

With no weapon or tool in hand you fight in the Ice Skater style on the shared fighting-style controls (see [fighting-styles.md](fighting-styles.md#ice-skater-cryokinesis)): chilling frost jabs (a Soaked foe freezes at once), an ice-spike uppercut, a frost ring, skates that leave lingering strips of ice, a spinning back glide, and Hard Freeze, which freezes whoever you evaded as both your hands close on them. You move like a skater: a slow turn away, one long line through, then perfectly still on the last shape. Your awakening hunches you round the cold, shivering, until it throws you open.

## Three skill branches

The branches unlock interactions; their roots and masteries no longer silently apply the
old blanket cost, damage or cooldown bonuses.

**When they open.** A skill never opens before the move it changes, and what sits under it waits with it. Architectural Memory opens at Level 3 with Glacial Sculpt. Sure Footing opens at Level 3 too: standing on your own sculpted ice quickens you, and once Glacier Ride comes at 6 it steadies your skating as well. Echoing Fracture opens at 10 with Crystal Prison.

| Branch | Opening → active → mastery | Technique → upgrade → capstone |
| --- | --- | --- |
| **Sculptor** | **Architectural Memory:** longer-lived sculpted ice → **Crystal Lance:** forge and launch a physical spear → **Fracture Lines:** collapsing constructed ice spreads Frost | **Rime Loom:** grow and guide a physical path → **Frost Wheel:** a thrown wheel of ice that cuts out and back → **Suspension Stitch:** longer weave with bounded rising stairs |
| **Glacier** | **Sure Footing:** your own sculpted ice quickens your step; steadier skating that keeps its speed through carves → **Frost Armor:** six consumable plates and a countershot → **Cold Wake:** skating chills nearby enemies | **Stillheart Cocoon:** store impacts in a protective shell → **Floe Step:** step off floes of ice in the air → **Second Spring:** stronger opening recovery and nearby healing |
| **Winterbinder** | **Hoarfrost:** faster stream buildup → **Cold Snap:** expanding cold front → **Echoing Fracture:** deliberate prison shatters spread Frost | **Brittle Constellation:** share Frost through crystal stars → **Permafrost:** a closing ring that freezes feet to the ground → **Shattered Sky:** stronger staged fractures that refreeze prepared surviving mobs |

**Rank rewards.** Double Weave, Sterile Ice and Long Winter are no longer on the tree (December 2026): each only made
one move bigger, so that move earns it by use, at **Rank III** (75 uses), and points can't buy it. Their places hold
three new actives: Frost Wheel, Floe Step and Permafrost. A save that had bought one gets its point back. The move's
card says what its Rank III brings, and chat tells you when it comes.

| Rank reward (Rank III) | Earned by | What it does |
| --- | --- | --- |
| **Double Weave** | Rime Loom | The growing path is three blocks wide, and Glacier Ride lays a wider ribbon for companions. |
| **Sterile Ice** | Stillheart Cocoon | The cocoon removes harmful effects as its shell forms. |
| **Long Winter** | Brittle Constellation | The crystal network lasts ten seconds instead of six. |

### Nine active sub-abilities

These are separate learned actions and can be bound to any ability key. Their
existing purchase IDs remain compatible with saved characters.

- **Crystal Lance:** Forge a faceted spear for 0.6 seconds, adjusting aim during the wind-up.
  It then flies up to forty blocks with actual swept collision. Its impact builds Frost;
  prepared targets freeze and frozen targets fracture, splashing cold to nearby visible foes.
  A wall or another body can intercept the spear after it has been launched.
- **Frost Armor:** Six thick plates orbit for up to eight seconds. Each catches one hostile
  projectile or absorbs part of a physical impact, then breaks. Fire melts two plates and
  receives less protection. Caught impacts store cold. **Press again** to spend the remaining
  plates as an aimed ten-block shard fan; stored cold strengthens those shots. Exhausted
  armor leaves no lingering Resistance or Fire Resistance potion shield.
- **Cold Snap:** A raised ice front expands across seven blocks over 0.6 seconds. Each enemy
  meets it once. Fresh enemies gain Frost, prepared targets freeze, and frozen targets
  shatter. The front respects cover, giving its position and timing a real combat role.
- **Rime Loom:** A temporary path grows one physical segment every three ticks, filling inside
  corners so its turns stay walkable. **Aim and
  press again while it grows** to bend its remaining course. At Rank III (Double Weave) it
  grows three blocks wide; Suspension Stitch extends it to twenty-four segments and permits bounded
  half-block stairs. Each segment remembers its original terrain and lasts twelve seconds.
- **Stillheart Cocoon:** Shelter yourself or a friendly/consenting creature in a layered
  pressure-bearing shell. It catches up to 80% of ordinary damage within a finite reservoir;
  an exhausted shell opens. **Press again** to open early, recover health and spend stored
  impacts in a Frost pulse that leaves allies unharmed. Players remain inside for at most
  three seconds and mobs six. Shift targets the caster. Stored pressure strengthens recovery;
  Second Spring also heals nearby visible friends; at Rank III (Sterile Ice) the shell also
  cleanses harmful effects as it forms. Revocation or invalid cleanup grants no
  healing. A self-preserved caster can open only this cocoon; other powers stay locked.
- **Brittle Constellation:** Mark up to four visible enemies with rotating crystal stars.
  Formation adds a little Frost rather than an instant solid freeze. Further Frost applied
  to one star shares a bounded amount with its visible partners. Physically shattering a
  frozen star consumes the network and sends a staged fracture along its links, one hop
  every four ticks. Cover breaks the travelling chain, and it cannot recursively trigger
  itself. At Rank III (Long Winter) the network lasts ten seconds; Shattered Sky's stronger fractures
  briefly refreeze prepared surviving mobs.


The three actives of December 2026, each in the slot under its branch's technique:

| Active | Branch | Stamina, cooldown | What it does |
| --- | --- | --- | --- |
| **Frost Wheel** | Sculptor (after Rime Loom) | 24, 8 s | A wheel of ice forms on your palm, edge by edge, for 0.6 seconds, then you throw it. It spins out up to 16 blocks, cutting every enemy it passes, and wheels back to your hand, cutting them again. **Press again** while it flies (free) to call it home at once; a wall turns it back early and leaves a little rime on it. Each cut deals 2 + half a point per level and builds Frost; a frozen enemy shatters. |
| **Floe Step** | Glacier (after Stillheart Cocoon) | 18, 8 s | A floe of ice forms under your feet and throws you about four blocks up. **Press again** in the air, up to twice, each within two and a half seconds of the last (free), to kick off a new floe toward where you look. Each floe bursts as you leave it and chills enemies up to six blocks below it, and you land without fall damage. Not while riding Glacier Ride, flying or mounted. |
| **Permafrost** | Winterbinder (after Brittle Constellation) | 25, 12 s | Press a palm to the ground: frost races to where you aim (an enemy, or the ground, up to 20 blocks), where a ring of rime six blocks across shows at once and closes over 0.7 seconds, so enemies can step out. Every enemy still inside takes 3 damage, gains Frost and is frozen to the ground by the feet for three seconds (two for a player): it can't walk or jump, but can still strike what it reaches. A boss is only struck and chilled. With nothing solid in reach, it won't cast. |

Only one capstone may be learned at a time (two once Evolved), from Power Level 18.

### Signature: Absolute Zero

Under Winterbinder, after Echoing Fracture. Raise both palms and, for a second and a half, **draw the warmth out of every
foe within 12 blocks**: an ember (the only warm colour in your kit) leaves each one and runs along a thread to your
hands while frost rims creep over it, fires near them go out, and they slow to a crawl. Then the cold closes: every
drained foe takes 4 + tier and **freezes solid for three seconds**, a hexagonal frost wave races out over the ground,
and the heat comes back to you as stamina, 4 for each foe (up to 24). Strike a frozen foe to shatter it, as with Crystal
Prison. Bosses are too big to freeze; they take the cold as damage.

## Three-dimensional ice and restoration

Sculpt walls, stairs and bridges draw faceted frost meshes over their temporary collision
shapes. Adjacent sections share an edge, and players can walk up the half-block stairs.
Placement does not replace
containers, permanent obstacles or occupied space, and the caster's build permissions and
protection hooks apply. Ice is created and removed under bounded work budgets.

Each temporary block remembers its exact original state. Melting restores that state unless a
player has deliberately changed the block since placement. Repeated frosting extends the expiry
while preserving the first original state. The chunk stores recovery information, so unloading
or restarting does not turn a temporary bridge into permanent terrain. Unloaded chunks are not
forced; recovery resumes when they load. Server shutdown restores loaded temporary ice.

The shared system retains its four-thousand-block cap, ninety-six-write thaw budget and soft
two-millisecond allowance. Large patches melt gradually rather than restoring every block in a
single expensive tick.

## Effects and controls

**One look.** Every Cryokinesis effect is drawn by one art class, `CryoArt`, in one palette: deep `2E5470` (the shadow
side of ice, seams), glacier `5AA8E8`, ice `A6D8EE`, rime `DDF1F8`, a white core `F6FCFF`, and warmth `FF9A3C` for heat
being drawn out. Its shapes are the power's signature: **hexagonal rims** of frost (where a chill lands, round a freezing
body, at a shatter, at the edge of Whiteout), **feathered frost veins** spreading over a struck face or the ground,
translucent **ice chips**, and **snow** that hangs and drifts. Solid ice standing in the world (a lance, armour, a
cocoon, spires, a frozen shell) keeps the ice block's own texture, so a construct and a real ice block match. Nothing is
a cloud of particles any more.

- Both palms brace and spray rolling frost clouds full of tumbling ice chips. The spray widens
  as it travels, then disperses into powder at impact. Amber flecks drift back toward the
  caster while cooling a reactor. Snuffed fire breaks into ice chips and fades into mist.
- When Glacial Sculpt builds or reshapes a wall or ramp, the caster sprays frost from both
  hands across the growing ice. Rime Loom and Glacier Ride direct the spray at new sections
  of the deck. The deck stays pale and clear so players can see where to step.
- Short palm bursts form Crystal Prison, the lance, armor, Cold Snap, the Stillheart shell,
  and the first star in Brittle Constellation. Whiteout casts frost into the storm and feeds
  its growing spires. The Ultimates (Glacier Fall, Winter Citadel, Hibernation) open with the same frost spray.
- Glacier Ride skates like a speed skater: pulling away you push off each foot in turn with the arms swinging against
  the legs; as momentum builds you fold into a tuck with a hand behind your back; in a carve you bank into the turn
  with the inside hand trailing toward the ice. The blades cut two grooves that glow as they are cut, a thin line of
  rime runs ahead to where the ribbon is about to grow, and at speed ice sprays off the blades and the cold cuts the
  air in front of your shins. A leap flicks the ice up in crystal blades, dots out the arc and rings the landing; you
  turn once round in the air and land on one foot forward and one back. The launch curls the ribbon's end into a lip
  of real ice that shatters behind you. The blades hiss louder and higher with speed, and each push crunches.
- Prison cracks become more pronounced as a trapped player fights the shell.
- Shattered ice breaks into tumbling fragments that dissolve into snow.
- Whiteout expands before its cold takes hold, with growing spires, linked Frost veins and a
  readable collapse. Reduced particle settings retain the important boundaries and growth.

## Compatibility and verification

The underlying freeze, shatter and thaw services remain available for existing story moments,
awakening, power reactions and borrowed actions. Legacy Blizzard and the larger awakening dome
still use their bounded terrain sweep and restoration system; the new Whiteout is the base
ultimate rather than a renaming of that old instant dome.

The isolated Cryo rework tests cover held Frost buildup and release, emergency reactor cooling,
Pyro cancellation, extinguishing fire without reaching through cover, solid build-permitted
construction, walking up a ramp without jumping, prepared prison/shatter, player struggle rate limits, heat thaw, Whiteout wind-up
and collapse, physical skating and its rising ceiling, safe quick-reshape dispatch, gravity
cleanup, and preserved eighteen-node identities. Dedicated combat/technique tests also cover
physical lance travel and interception, finite armor and explicit countershots, conditional
Cold Snap, guided construction, pressure recovery, safe self-cocoon input, shared Frost and
staged nonrecursive crystal fractures.
The existing freeze, terrain recovery, reaction, story and compatibility regressions remain.

Run the live visual/control preview with Java 21:

```sh
./gradlew runClient --offline --init-script tools/cryo-preview.init.gradle
```

It uses actual survival controls and captures Ice Blast, solid walls and ramps, the riding
ribbon and carve, prison/shatter, and the stages of Whiteout. It also plays through a
reactor rescue, a Pyro quench, and walking up the ramp and across a woven bridge. The preview
and GameTest code are excluded from the release JAR.

The six optional skills have their own live control and mesh preview:

```sh
./gradlew runClient --offline --init-script tools/cryo-skills-preview.init.gradle
```

It photographs forging and flying lances, armor plate loss/countershots, the travelling cold
front, a guided rising weave, pressure-bearing cocoon release and the staged crystal network.

## Frost Edge and Rime Mail

From Power Level 3 you can lay a coat of ice on the tool or weapon in your hand (**Frost Edge**: +1 damage, each blow
chills, and the ice takes the tool's wear), and from Level 6 grow **Rime Mail** over every slot you aren't wearing
armour in; whoever strikes it is chilled, fire melts it twice as fast and your Frost Edge's blows mend it. Both go on
a key from Loadout. The details: [conjuring.md](conjuring.md).

## Power combos

From Power Level 3, you and a friend whose power fits yours can strike as one: when a foe within 8 blocks of
you both glows gold, one of you presses **C** on it and the other presses **C** within 8 seconds. Each combo
costs you both 20 stamina and a minute's wait. Shift + C switches combos off and on. The rules every combo
shares are in [power-combos.md](power-combos.md).

| Combo | With | What happens |
|---|---|---|
| **Thermal Shock** | Pyrokinesis | Frost climbs the foe and seals it in a prism of ice; the pyrokinetic drives a palm of fire into it and it bursts into shards and steam. |
| **Ice Age** | Space-Time Manipulation | The time-bender hurries time round the foe through an ice age: layer on layer of your ice grows up round it, then at the snap the ages crush in on it and the glacier bursts. |
| **Ice Storm** | Electrokinesis | You throw the cold up into a hail cloud over the foe; the electrokinetic lights it from inside and three bolts come out of it into the foe. |
| **Snowslide** | Vibe | Vibe tears a breach open over the foe onto a far snowfield; you break the snow loose and it pours through, burying the foe. |
| **Glass Choir** | Sonic Resonance | You glaze the foe in a shell of ice that rings like glass; the sonic's notes crack it, and the high cry shatters it. |

## Damage and stamina

Crystal Lance hits for 8 + tier, Cold Snap for 5, and Brittle Constellation fractures for 6 (9 with its stronger chain upgrade), before freezing and shattering bonuses. Frost Wheel cuts each enemy twice (out and back) for 2 + tier/2 a cut, and Permafrost deals 3 to each enemy it closes on. Full formulas and unlock-tier comparisons are in [Stamina and balance](stamina-balance.md#every-damage-review).
