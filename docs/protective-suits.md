# Meltdowns, friction and the suits that keep them off

Someone melting down is now dangerous to stand near, and a speedster's top speeds are dangerous to run at. Two suits,
made at a new bench from a new metal, keep it off. The code is in `hazard/` (suits, the bench, burning bodies),
`radiation/MeltdownField` (what pours off a meltdown), `radiation/RadiationDeaths` (bodies burning away) and
`speed/SpeedFriction`.

## What a meltdown does to everything round it

While a radioactive player's Critical Mass charges (voluntary or not) and while a villager's meltdown counts down, the
heat builds with the countdown:

| | At the start | At the end |
| --- | --- | --- |
| **Shock waves** roll out from them, throwing people back, burning them and dosing them | every 4½ s, 6 blocks, weak | every ¾ s, 22 blocks, hard enough to kill |
| **The near-field**: anyone unprotected inside it burns, takes Radiation Sickness and catches fire | 3 blocks | 12 blocks, lethal in seconds |
| **The ground** decays: blocks crack and crumble away, grass scorches to dirt, plants and leaves burn, fires start, water boils off, snow and ice melt, sand fuses to glass | 2 blocks, slowly | 10 blocks, fast |

- The near-field's edge is marked on the ground: a turning dashed ring of heat and green over a faint orange glow.
  Anyone without protection who comes near is told how close is too close.
- Something holding the meltdown in (a speedster's containment run, a freeze, stopped time, a radioactive player drawing
  the heat) weakens the waves to about a third, slows them to half as often, and shrinks the near-field a little.
- A player's meltdown breaks only what they could break; a villager's follows `mobGriefing`, like a creeper's. The
  block under their feet always holds.
- The waves don't throw a speedster running the containment ring, a radioactive player crouched beside them drawing the
  heat, or whoever is carrying them.
- Server owners can turn all of this off with `hazards.meltdownHazards`.

**Who survives it.** A full suit of either kind keeps all of it off (and wears as it does). Radioactive players are
immune: it is their own power. **Regeneration** users are the only ones who can stand in it without a suit: the heat
burns them, their skin peels away and grows back, and it can never take them below half a heart. Everyone else needs
the suit: a speedster to run rings round it, a cryokinetic to get close enough to freeze it (Ice Blast reaches 12
blocks, and so does the near-field at the end), anyone to carry the villager away.

## Burning up

- **Players** burning up (in a meltdown's heat, sick with radiation, or from friction) peel: their own skin flakes away
  pixel by pixel, the edges glowing then charring, over a charred body with ember-lit cracks and a skull's glowing eyes.
  It heals back slowly once the burning stops, and quickly for a Regeneration user. Everyone sees it heal: someone who
  walked off, changed worlds or respawned looks as burnt as they really are when you see them again, not as they were
  when you last saw them.
- **Creatures** badly burnt or badly dosed (sickness stage 3+) shed small glowing cubes that drift up and cool to ash.
- **Anyone who dies of radiation** burns away: the body breaks apart into glowing cubes from the head down, each drifting
  up on the heat and cooling to ash, and no corpse is left. Items still drop. It counts as radiation if a meltdown's heat
  or friction did it, if a radiation power (not a punch or an arrow) did it, if radiation hurt them in the last half
  second (the nuclear blast, the fallout, the sickness), or if they were sick with it when they died.

## Friction

A speedster running faster than about **37 blocks a second** (run settings 5 and 6, or a lower one with a lot of
Momentum, and through the sound barrier) heats up, faster the faster they go. **Lightspeed** adds a burst of heat at
once. The heat shows as smoke, then flames at the feet and the skin scorching away, and past a point it burns them
every half-second until they ease off. At ordinary speeds it cools in a second or two (faster in water or rain). Blitz
and other dashes add none.

Each piece of the **velocity suit** keeps a quarter of it off; the whole suit, all of it.

**The burn gauges.** Two small rings in the row under the ability keys, beside Momentum, each shown only while it
has something to say. **HEAT** fills from amber to orange to a flashing red ("EASE OFF!"), with notches where the skin
starts to scorch (50) and where friction starts to hurt (70). **SKIN** shows how much of your skin has burnt away (from
friction, a meltdown or radiation) in ember red, turning green ("REGROW") as it grows back.

**A speedster heals.** Their body knits back half a health point every 70 ticks at tier 1 down to every 30 at tier 5
(a seventh to a third of a heart a second, on top of ordinary regeneration), once they haven't been hurt for two
seconds, aren't burning from friction or holding a meltdown in, and aren't starving; it costs hunger like ordinary
healing. Their burnt skin grows back faster than anyone's but a Regeneration user's: about 6 seconds from fully burnt at
tier 1, 3 at tier 5 (12 for anyone else, under 2 for Regeneration), and you can watch the peeled pixels fill back in. Server owners can turn
friction off with `hazards.frictionBurns`.

**Holding in a blast needs the suit.** A speedster who runs rings round someone about to go off (a radioactive player
or a villager in meltdown) without the whole velocity suit burns up on the ring for three and a half seconds, harder and
harder, then burns away, and the blast goes on: the suit is what lets the containment run work. In the suit, the hold
lasts ten seconds and builds to a climax, the run strains them less (60% of the heat), and if their body still gives
out they run on, burning, until the hold is done, then burn away taking the blast with them. Cooling a radioactive
player who is merely hot needs no suit.

## The suits

| | Radiation suit | Velocity suit |
| --- | --- | --- |
| What it is | Lead-lined, sealed with rubber (slime), with a leaded-glass visor and a charcoal respirator: a hazmat suit | A speedster's suit: aramid weave (Kevlar) over fired ceramic plates, lead-lined, open at the mouth, pale lenses, white trim |
| Pieces | Radiation Helmet, Chestplate, Leggings, Boots | Velocity Helmet, Chestplate, Leggings, Boots |
| Radiation kept off | a quarter a piece; four seal you in | a quarter a piece; four seal you in (pieces of both suits add up) |
| Friction kept off | none | a quarter a piece |
| Armor | about leather's | a little better than leather's |
| Other | Heavy: each piece slows you 3%, and steadies you against shock waves | Each piece makes anybody 5% faster, power or no power. Dyeable (red by default); the white trim stays white |
| Repair | Lead ingots, at an anvil | Aramid fiber, at an anvil |

Both have their own armor model (`client/SuitModels`) that inflates each box only just past the player's own outer skin
layer, where vanilla armor stands a full pixel off the body: the velocity suit skin-tight (0.55 of a pixel on the head,
0.42 on the body and arms, 0.3 on the legs), the radiation suit a little looser, as hazmat cloth hangs (0.7 on the hood,
0.62 on the coat, 0.55 on the sleeves, 0.5 on the over-boots, 0.35 on the trousers).

Both wear as they absorb radiation or friction. Mixing pieces works for radiation: a velocity cowl over a radiation coat
still counts toward the four. A full suit also makes its wearer immune to Radiation Sickness and the blast's fallout,
but not to the nuclear blast itself: no suit survives ground zero.

**How they look** (rebuilt 5 December 2026 the way Rime and Bedrock Mail were: separate pieces with a lit top edge and
a shadowed foot, a dark layer showing between them, a silhouette that breaks the body's outline, one emblem):

| | Radiation suit | Velocity suit |
| --- | --- | --- |
| Head | A yellow hood with a big amber visor framed in rubber, a streak of sky across the glass; a gas mask's rubber cup under it with a filter cartridge angled out either side; the mask's harness straps round the hood; a rubber seal at the neck | A cowl in the suit's colour, the mouth and chin bare; slanted pale lenses; white fins swept back from the temples |
| Body | Creased yellow cloth with a grey seam down each side; a bright label on the chest with a black trefoil standing off it; a rubber belt with a steel buckle; a steel air tank on the back with a brass valve, held by straps over the shoulders | Panels in the suit's colour; a charcoal under-suit down the sides; a white chest plate with a bold V (for velocity) cut through it in the suit's colour; a white spine plate with a grille of heat vents; a white belt with the suit's colour at the buckle |
| Arms | Sleeves creased at the elbow; black rubber gauntlets taped at the cuff | White shoulder caps and forearm guards; charcoal elbows, inner arms and gloves |
| Legs | Baggy trousers creased at the knee, a pocket with a steel snap on each thigh | A charcoal stripe down the outside, a white guard on each knee |
| Feet | Black rubber over-boots taped at the cuff, with thick soles and toe caps | White boots with a raised cuff, a toe cap and charcoal soles |

Dyeing the velocity suit changes only its own colour: the white plates and the charcoal stay. Each piece looks right
worn alone or with other armor (boots over iron leggings stop at the shin), and the item icons show the same details.
Both are made the way the `minecraft-armor` project skill (`.claude/skills/minecraft-armor/SKILL.md`) describes.

## The materials

Real radiation suits are lead-lined with leaded-glass visors and charcoal respirators; real heat suits are aramid
(Kevlar, Nomex) over ceramic tiles like a spacecraft's heat shield. So:

| Material | How | Stands for |
| --- | --- | --- |
| **Lead Ore** / **Deepslate Lead Ore** | Galena veins in the overworld's stone, Y −32 to 64, about as common as iron | galena, lead's ore |
| **Raw Lead** → **Lead Ingot** | Mine the ore; smelt or blast it (or the ore itself). Tagged `c:ingots/lead`, so other mods' lead works too | lead |
| **Leaded Glass** | 4 glass round 1 lead ingot makes 4. A building block too | radiation-shielding glass |
| **Aramid Fiber** | 3 string, a slime ball and blaze powder make 4 | Kevlar: a polymer, spun and heat-cured |
| **Unfired Ceramic Plate** → **Ceramic Plate** | 2 clay balls and a quartz make 2; fire them in a furnace | silica heat-shield tiles |
| **Respirator Filter** | 2 paper, charcoal and string make 2 | an activated-carbon filter |

## The Suit Fabricator

A sewing-and-pressing bench, and **the only place our armour is made**: lead ingot, shears, lead ingot over wool, a crafting
table and wool over iron, a Helix Coil and iron. It lines and repairs other armour too.

1. **Pick a tab:** Polarite, Dayglass, Nightglass, Ballast, Aerolite, Eclipse, Velocity, Radiation, Lead Lining or Repair. You
   stand in the window wearing the whole set.
2. **Pick a piece.** Point at one to see what it takes. What is missing shows faintly in the six slots with how many.
3. **Lay the materials in,** in any order. The green arrow beside the slots does it for you from your inventory.
4. **Press PRESS.** Three seconds later the piece is in the tray. What was on a netherite or diamond piece (enchantments,
   its name, its wear) stays on what is made from it.

Everything takes **12,000 RF**. The Eclipse, velocity and radiation suits also take **3 Corona** from a charged Corona Cell
([helixite.md](helixite.md)); everything else runs on RF alone.

It can run by itself: hoppers put the picked piece's materials in from the top and sides and take pieces out below, and a
redstone signal presses whenever everything is in.

| Piece | Materials |
| --- | --- |
| Radiation Helmet | leather cap, 2 lead, leaded glass, respirator filter, slime ball |
| Radiation Chestplate | leather tunic, 4 lead, 2 slime balls |
| Radiation Leggings | leather pants, 3 lead, slime ball |
| Radiation Boots | leather boots, 2 lead, slime ball |
| Velocity Helmet | 3 aramid fiber, leaded glass, lead |
| Velocity Chestplate | 6 aramid fiber, 2 ceramic plates, 2 lead |
| Velocity Leggings | 5 aramid fiber, 2 ceramic plates, lead |
| Velocity Boots | 2 aramid fiber, 2 ceramic plates, lead, slime ball |
| Eclipse Helmet | a netherite helmet, 2 Helix Plates |
| Eclipse Chestplate | a netherite chestplate, 4 Helix Plates, a Nether Star |
| Eclipse Leggings | netherite leggings, 4 Helix Plates |
| Eclipse Boots | netherite boots, 2 Helix Plates |
| Polarite Helmet, Chestplate, Leggings, Boots | 5, 8, 7 and 4 Polarite Ingots |
| Dayglass set | the diamond piece, a Block of Dayglass |
| Nightglass set | the diamond piece, a Block of Nightglass |
| Ballast set | the netherite piece, a Ballast Ingot |
| Aerolite set | the netherite piece, an Aerolite Ingot |
| Counterweight Boots | Aerolite Boots, Ballast |

### Lead lining

Any armour, ours or another mod's, can have lead sewn in: the piece, lead ingots (2 for a helmet or boots, 4 for a
chestplate, 3 for leggings) and a string. A lined piece says **Lined with lead**, keeps radiation and heat off as a radiation
suit's does, and makes you 3% slower. Four lined pieces, or lined and suit pieces together, keep all of it off.

### Repair

Anything worn, with **one** of what it is made of (an ingot, a gem or a shard), comes out whole. No experience, and nothing it
costs goes up the next time, as it would at an anvil.

## The Eclipse armour

Not a suit against a hazard but armour above netherite, charged by the Eclipse (Trello #247). A **Helix Plate** is a
Block of Helixite between four lead ingots on a crafting table; at the Fabricator the plates are laid over a netherite
piece, which keeps its enchantments, its name and its wear (a trim doesn't fit the plates and comes off). The chestplate
also sets a **Nether Star** behind its emblem, so a set needs the Wither beaten once. A whole set is a netherite set,
twelve Blocks of Helixite (108 shards), 48 lead and a Nether Star.

| | |
| --- | --- |
| **As armour** | Helmet 5, **chestplate 12**, leggings 9, boots 4: 30 for a set, half as much again as netherite's 20 and the most the game counts. Toughness 4 a piece (netherite: 3), a little more knockback resistance, and it doesn't burn. It tells most against heavy blows: one of 60 gets 12 through, where netherite lets 41 through. (The game's own armor bar stops at 20, so it looks full either way) |
| **Dormant** | No Corona: it still guards as above, and its seams are dark |
| **Charging at the Eclipse** | Worn, or on an armour stand, under open sky through an Eclipse's totality, or [a ring of fire](eclipse.md#a-ring-of-fire) (near a player): threads of light run from the eclipsed sun into its seams, which light one piece at a time, helmet first, 2 Corona a second. A whole set fills in 50 seconds |
| **A Corona Cell** | Used while you wear the armour, a cell pours its charge in, helmet first, and keeps what is left. A full cell fills a full set |
| **Lightning** | An electrokinetic's lightning landing within 2½ blocks of you (theirs, a friend's, an armour stand's) tops each piece up to half: a Chain Lightning bolt 3, a held Live Current pulse 1, a Thunderstrike 15. A foe's armour drinks none |
| **Charged** | It holds Corona: helmet 20, chestplate 30, leggings 30, boots 20 (100 for a set). Every blow spends a point for each point of damage before your health takes any, from the fullest piece first; each soaked blow flashes on the plate it hit. Drowning, hunger, the void, over-exertion (your own body paying for a held power) and the heat a protective suit is for (meltdowns, friction) go straight through |
| **Its gifts** | While the chestplate is charged, its star feeds the wearer: each charged piece adds its share (by what it holds: helmet and boots a fifth each, chestplate and leggings three tenths) of **a quarter more stamina** (the bar itself grows) and of **powers hitting 15% harder**. A whole charged set gives both in full. Plain weapons (swords, axes, bows, guns) are not powers and gain nothing; a fighting style's fists are. Without the chestplate charged, the other pieces only soak. A piece that runs dry stops giving its share at once |
| **Totality** | A key (**U**) that switches off every power near you but your own: see below |
| **Readout** | The CORONA ring in the top-left row while you wear any piece (DORMANT when it is empty, TOTALITY while that is on); the tooltip gives each piece's charge, and a charged piece's icon shows its seams lit |
| **Its core** | The chestplate has room for one core, which works while it is charged: Polarite, Dayglass, Nightglass, Ballast, Ringfire or Inheritance ([new-ores.md](new-ores.md), "Cores"). Hold one over the chestplate in your inventory and right-click; the old one comes back out |
| **Repair** | Helix Plates, at an anvil, or one at the Suit Fabricator |

### Totality

With the whole set on and Corona in the chestplate, press **U** ("Totality" under Heroes Evolved in Key bindings). Until you press it
again, **no power answers within 16 blocks of you but your own**: players and gifted creatures, foes and friends alike.

| | |
| --- | --- |
| **What it stops** | Everything an [Ability Dampener's field](ability-dampener.md) stops, in the same way: no ability answers, what was held or flying ends, a gifted mob is only a mob, a villager's meltdown goes out. Whoever walks into it is told whose it is, and their ability keys grey out |
| **What it costs** | A Corona every 3 seconds, and only while there is somebody's power there for it to hold. A full set holds for about 5 minutes; every blow it soaks takes from the same store. It goes out by itself with the last of the chestplate's Corona, or when a piece comes off |
| **Friends** | Theirs go quiet too. Warn them, or stand 16 blocks off |
| **Bosses** | Sylar, and any gifted boss, is held for **8 seconds**, as long as a Nullifier round would hold him. Then he shakes it off, and no Eclipse armour can hold him again for **30 seconds** |
| **Two wearers** | Each switches the other's power off |
| **What still reaches you** | An Ability Dampener, the Haitian's necklace, cuffs and the rest still quiet your own power |
| **How it looks** | You carry the moon's shadow. Everything within its reach stands in twilight, with thin ripples of shadow running over the ground; what is left of the sun falls near the edge as crescents, thinner the further in, and the edge itself is a sunset all the way round. The ring behind your shoulders turns to the eclipsed sun, a black face with the corona streaming off it. So the edge of the dusk is exactly where powers come back |

#### With a Ringfire Core in it

The same key brings on a **ring of fire** instead. It is for a party: Totality alone shuts your friends off with everyone else, and this one shuts off nobody.

| | |
| --- | --- |
| **What it does** | You and every friend within 16 blocks are **Ringlit**, as everyone is under [the real one](eclipse.md#a-ring-of-fire): hits land 20% harder, you run 10% faster, and powers cost, drain and wait a quarter less. It stays on a friend for 3 seconds after they walk out. Foes and strangers gain nothing, and lose nothing |
| **What it costs** | A **Corona a second**, for as long as it is on: a full set carries it for a minute and forty seconds, less whatever its blows soak up |
| **Changing the core** | Takes effect at the next press: the one that was on goes out |
| **How it looks** | The ring behind your shoulders closes in fire round its black face, and the same ring runs out over the ground and lies there low, just where its strength ends |

**How it looks** (made again for 2.0): midnight-blue Helix Plate edged in gold, and one idea everywhere, the eclipse. The
helmet is a deep hood with a crescent moon standing on the brow, a slit of light under it and dark where the face should
be. The chestplate has the eclipsed sun on the breast, a black disc in a ring of fire with a glint at each corner, and
behind the shoulders a **great ring of light**, the corona itself, seen from every side; broad pauldrons and vambraces with
a crescent blade on each arm. The leggings hang a starry cloth behind, hemmed in gold, and the boots have a tall sunray
standing on each shin. Dormant, all of it is dull bronze. Charged, it burns white-gold a piece at a time, and dims as it is
spent. Its model is `client/EclipseArmourModels`, its textures `tools/generate-eclipse-armour-textures.py`.

Admin: `/heroesevolved eclipse armour status|fill|half|drain|totality [player]` (status also gives the gifts, the stamina and
power multipliers and the bar's maximum, and whose powers its Totality holds; `totality` is the wearer's key), and the operator
menu's Eclipse armour row (Fill, Half, Totality on or off; cancel drains).

## Tests and textures

`radiation/MeltdownFieldGameTests` (who the heat hurts and how much a suit keeps off, Regeneration surviving, the waves,
telling radiation deaths apart, the Fabricator), `speed/SpeedFrictionGameTests` and the new cases in
`village/VillagerMeltdownGameTests` (a speedster without a suit burns away and the blast goes on; late-comers count;
the unloaded aren't counted dead), and `helix/EclipseArmourGameTests` (plating a netherite piece keeps its enchantments;
the charge soaks blows but not hunger or hazards; the eclipsed sun fills it under open sky only, a piece at a time; a
cell pours in; lightning fills to half, for friends only; the chestplate needs its Nether Star; a charged set lengthens the
stamina bar and strengthens powers but not plain weapons, and only with the chestplate charged) and `helix/TotalityGameTests` (what the armour is worth; whom Totality quiets and
what it takes; what it costs; a boss shaking it off; a Ringfire Core making it a ring of fire).

The suits as worn are drawn by `py -3 tools/generate-suit-textures.py`, their icons by `tools/generate-item-icons.py` and the
Fabricator by `tools/generate-machines.py`.

`uitest/SuitPreview` photographs both suits up close from the front, back, side and at the head, the velocity suit in
four dyes, and pieces worn alone and mixed (`-PsuitsOnly` stops after those).
