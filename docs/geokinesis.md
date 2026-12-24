# Geokinesis (earthbending)

> **An old-world power (1.0).** This is how it plays and looks today. It is not a model for 2.0's powers, whose bar is
> [animation-guide.md](animation-guide.md).

Geokinesis is earthbending: tearing rock out of the ground, throwing it, raising it and standing on it. It was called
**Density** until December 2026; only the name changed, so a player who had Density has Geokinesis, with the same
keys, skills and class. The power's id is still `heroesevolved:phasing`, and its keys keep their action ids, so worlds,
loadouts and the balance table that already have it keep it. It used to be D.L. Hawkins's phasing (walking through
walls, a hand inside a body); a speedster's Vibrate still walks through walls, so Geokinesis gave that up and became the
power that moves the ground itself. Quake is still its own power: Quake is invisible force (waves, vibrations,
fissures); Geokinesis is solid rock you can see coming, block, stand on and get crushed by.

## Where it comes from: Hung Gar

Earthbending in *Avatar* is choreographed from **Hung Gar**, a Southern Chinese kung fu style from the Shaolin
tiger-crane tradition (Toph fights in Southern Praying Mantis instead). Five of its ideas became rules here:

| Hung Gar | In the game |
| --- | --- |
| **Horse stance** (*sei ping ma*): low and planted; the power comes up from the ground | **Root** and **Earth Stamp**. Standing planted on earth makes every move stronger; in the air you're weak. |
| **Tiger claw**: grip and tear | Every attack tears rock out of the ground first, then strikes with it: lift, then hit. |
| **Iron wire and bridge arms**: hardened forearms | Stone Skin and stone gauntlets. You stand and take a blow rather than leap away. |
| **Neutral jing** ("wait and listen", from Bumi and Toph) | Counters that reward standing still and reading the blow (Neutral Jing, Wait and Listen). |
| **Substance**: earth is the stubborn element | Rock is a solid object: real pillars and walls you can stand on, boulders you can see coming. |

## How you move

You never step. Your feet stay planted wide and low, and every move comes up from them: a punch turns your hips and
shoulders behind it, a shove leans your whole body in behind both palms, raising a pillar sinks you low and then
drives you up with it, and slamming a mountain down folds you over your fists. Listening to the ground bends you low
over your palms; Earth Surf crouches you side-on over the rock. Your awakening sinks you toward the ground, shaking,
until the earth comes up and lifts you with it, chest open and arms raised under twelve rocks torn out of the ground
round you; then you drop low and drive your palms out, and all of them fly out at once to twelve blocks, throwing
everything in reach back, unhurt. Woken for a friend, the ground closes over them in a shell of rock for five
seconds instead (nothing reaches them), leaks jade light through its seams, and bursts, throwing everything on them
clear. See [power-intros.md](power-intros.md).

## Root and footing

- **Footing.** Rock comes from natural ground under you or where you aim: stone, deepslate, dirt, grass, sand, gravel,
  clay, mud, terracotta, sandstone, ores, netherrack, basalt, blackstone, end stone, obsidian and so on (the
  `heroesevolved:earth` block tag, which a modpack can add to). Planks, glass, wool and metal are not earth (metal is,
  with Metalbending).
  - With no earth underfoot (in the air, on a wooden deck), **Rock Strike** still works but throws a pebble at 60%
    and costs 4 more stamina; the other keys need earth where they act ("There's no earth there to move").
- **Root** fills while you stand planted on earth, over two seconds (half as fast while you walk), and **Earth Stamp**
  fills it at once. At full Root everything you throw, raise or slam hits a quarter harder. It drains quickly once you
  leave the ground. The HUD shows it as a brown ring (jade once full), with Breath beside it while you tunnel.
- **Material.** A rock is made of the block it came from, and looks it. With **Know Your Stone** each kind hits its own
  way (below). In the Nether, rock comes up as **molten** magma and sets what it hits on fire.
- You can't suffocate in the earth, and the walls and pillars you raise put back exactly what was there when they
  crumble (they are temporary blocks, and are restored after a crash). Mining one, or blowing it up, crumbles it and
  drops nothing.

## Abilities

| Key | Tier (Level) | Ability | What it does |
| --- | --- | --- | --- |
| G | 1 (Level 1) | **Earth Stamp** | Stamp down. The lead foot comes down a moment after the press and the ground jolts out round you: a jade ring shows its reach, and every foe within 3.5 blocks is shoved back, slowed for a second and takes 2 damage (more with Root). Your Root fills at once. A press, nothing held: it changes nothing about your body and costs nothing afterwards. Needs earth underfoot; once every four seconds (the key shows its wait). Underground, G brings you up. **Shift + G: Seismic Stomp.** One stomp, and for four seconds every footstep within 24 blocks comes up through the ground to you as a ripple, through walls (red for enemies). Anything flying or swimming makes no footsteps. |
| H | 1 (Level 1) | **Rock Strike** | A stomp tears a stone up out of the ground in front of you and it hangs at your chest. **Hold the key** and it grows into a boulder over most of a second. **Press again** to punch it at what you look at (it allows for the drop and finds an enemy in sight): 6 + level damage for a stone, nearly twice that for a boulder, plus a throw. The punch is free and waits on no cooldown. Unthrown, it drops after a couple of seconds. A boulder rolls on through the first body it hits. |
| Z | 2 (Level 3) | **Earth Shackle** | Stone climbs the legs of the enemy you look at (within 8 blocks, standing on earth) and holds it in the ground for 3 + level seconds, half again on mud or clay or if it is Soaked. It can still fight but takes 50% more damage, and struggles free sooner if it fights the ground. **Press again** at it: **Crush**, 4 + level damage and a second and a half longer, free. |
| X | 3 (Level 6) | **Pillar** | A column of stone punches out of the earth you aim at (within 20 blocks), out of a floor or out of a wall, a block a tick (looking at a foe, it rises under the foe's feet): 3 blocks (4 from tier 3, 5 at tier 5), 4 + level damage to what it hits, and it throws it. Aimed at your own feet, it throws **you** up, and the landing hurts nothing. **Shift + X: Wall.** A wall five wide and three high rises from the ground two blocks in front of you in three ticks, and stands ten seconds. Shots stop on it. **Press X again facing it** (free): the **shove** drives it forward eight blocks as a battering ram, climbing a step or dropping with the ground, 5 + level to everything it hits. |
| V | 5 (Level 15) | **Rising Mountain** | The ground cracks in a ring where you aim (up to 24 blocks, radius 3.5; looking at a foe, centred under it) while a jade arc fills round it like a dial: three quarters of a second to get off it. Then the disc tears free and rises up to seven blocks **while you hold the key**, with everyone standing on it. Let go (or hold it two and a half seconds at the top) and it **slams** down: 8 + 2 per level to everyone on it, slowed, and a shockwave round the rim for everyone near. Bosses stay on the ground: they take the slam but never ride the disc. |

**Evolved trial:** move 2,000 blocks of earth: every block a rock flies (a quarter of it), every block of a pillar or wall
raised or shoved, every block tunnelled or surfed.

## Fighting style: Tiger and Crane

With no weapon or tool in hand you fight in Hung Gar's style on the shared controls (see
[fighting-styles.md](fighting-styles.md#tiger-and-crane-geokinesis)). Every blow pulls rock up out of the ground into the
hand, and an earthbender doesn't hop out of the way: the ground carries them.

| Move | What happens |
| --- | --- |
| **Tiger Claw** (lead) | A raking claw with stone closing over the fist, 4 blocks. |
| **Gauntlet Claw** (rear) | The rear fist lands in a full stone gauntlet: 40% harder and a bigger shove. |
| **Twin Slab** (finisher, from level 2) | Both palms drive forward and a slab of ground leaps out ahead into everything in front of you (5 blocks), knocking it back. |
| **Horse Stomp** (low, crouching) | A stamp, and a ring of stone spikes stabs up round you (3.5 blocks): hurt, slowed and bounced. |
| **Earth Slide** (left, right) | The ground under your feet carries you sideways, body upright, **braced**: a blow taken in the slide lands at half strength. |
| **Sink and Surface** (back, from level 2) | Down into the floor and up a few blocks away; blows miss you while you're under. |
| **Neutral Jing** (counter) | The first blow you take in an Earth Slide: a pillar answers the attacker at once (if they stand on earth within 10 blocks), and your next claw goes to them, half again as hard. |

Every Tiger and Crane blow is a quarter harder at full Root.

## Skill tree

Every node changes a move or ties two together; none is a plain stat bonus. Node ids are unchanged from the older tree,
so anything already bought stays bought (each slot now holds its earthbending node).

**When they open.** A skill never opens before the move it changes, and what sits under it waits with it.

**Rank rewards.** Shatterpoint, Set in Stone and Uproot are no longer on the tree (December 2026): each only made one
move bigger, so that move earns it by use, at **Rank III** (75 uses), and points can't buy it. Their places hold three
new actives: Rockfall, Landslip and Burrowing Fang. A save that had bought one gets its point back. The move's card says
what its Rank III brings, and chat tells you when it comes.

| Rank reward (Rank III) | Earned by | What it does |
| --- | --- | --- |
| **Shatterpoint** | Rock Strike | A rock that breaks against a wall bursts into a fan of five stone shards that fly back off it, each about a third of the rock. |
| **Set in Stone** | Earth Shackle | Enemies you hold in the ground can't struggle free, and each blow you land on one holds it a second longer (up to four). |
| **Uproot** | Tunnel | Surfacing from a tunnel under an enemy you hold in the ground tears it out: the uppercut deals double and throws twice as high. Anyone you surface under can't heal for two seconds. |

### Boulder (Hung Gar's tiger, and Bolin)

| Node | Kind | What it does |
| --- | --- | --- |
| **Stacked Stones** | Passive | Rock Strike lifts three stone discs instead of one stone. Each press throws the next disc, free, for a little over half a stone's damage. |
| **Earth Gauntlet** | Active | A glove of stone flies at the enemy you look at within 18 blocks: 4 + level, and it grabs them. With a wall within four blocks behind them it **pins** them to it for two and a half seconds; otherwise it **drags** them back to you. A boss takes the hit, but the glove breaks on it instead of gripping it. |
| **Know Your Stone** | Passive | Sand blinds for two seconds; gravel bursts off your fist as three pellets; deepslate, basalt and obsidian hit 40% harder but fly slower; mud and clay slow what they hit. |
| **Avalanche** | Active | Five boulders tear out of the ground in a line ahead of you, one after another, and roll on over the ground for 16 blocks: 0.8 + 0.2 per level to everything in the way, thrown forward and up. |
| **Rockfall** | Active (25 stamina, 10 s) | Heave a boulder out of the ground over your head and hurl it high at the spot you aim at, up to 24 blocks away (or where the enemy you look at stands). A jade ring fills on the ground there while it flies, with the arc it will take drawn in the air; when the ring is full the boulder crashes down, over walls and cover: 4 + half your level to everything within 3 blocks, knocked back and slowed for a second and a half. The spot is fixed when you throw, so a foe who moves off it is missed. It needs ground underfoot and room over your head, and a clear arc (a roof over the spot refuses it, free). |
| **Metalbending** | Capstone | Iron, copper and gold count as earth to stand on and bend; iron doors and trapdoors open to your bare hand; your rocks hit an armored foe 1 harder for each piece of armor it wears. |

### Mountain (the root)

| Node | Kind | What it does |
| --- | --- | --- |
| **Sei Ping Ma** | Passive | Root fills half again as fast, and drains only half as fast in the air. |
| **Stone Skin → Rebound** | Active | Plates of ground climb onto you for six seconds: +6 armor and +2 toughness, nothing knocks you back, and they bank the weight of every blow you take. Your feet stay quick. Press again: it all comes back out of the ground as a shockwave (radius 3 to 6, 4 to 18 damage). The plates fall away when it ends. |
| **Pile Driver** | Passive | At a full Root a punch drives a standing enemy knee-deep for a second and a half (each enemy once every 8 s), and your shockwaves (Rebound, the mountain's rim) root what they hit instead of throwing it. |
| **Quicksand** | Active | Press down on a point up to 16 blocks away (or under the foe you look at): after half a second's warning ring the earth there turns to quicksand for three seconds, and every enemy in it, or who walks in, sinks waist-deep for two. |
| **Landslip** | Active (24 stamina, 12 s) | Press down on the ground you aim at, up to 16 blocks away (or under the enemy you look at). After a warning ring (just over half a second) the ground there slumps into a bowl, and every enemy standing within 4.5 blocks slides down into the middle, slowed for two seconds. **Press again** (free) before the bowl closes, two seconds later, and it heaves back up: 3 + half your level to everyone in its middle, thrown into the air. A boss takes the heave but never slides or flies. |
| **Entombed** | Capstone | Press Earth Shackle again at an enemy you have already crushed: the ground closes right over it for three seconds (damage every second), then throws it back up. |

### Listener (Toph)

| Node | Kind | What it does |
| --- | --- | --- |
| **Seismic Sense** | Passive | Stand still on earth and the ground tells you who walks on it: every footstep within 20 blocks shows as a ripple, through walls, once a second. |
| **Tunnel** | Active | Drop into the ground and move through it, feeling the footsteps above. Breath runs out in about ten seconds (sixteen at tier 5); run out and the ground throws you out, hurt. Press it again (free, whatever its cooldown) or press Earth Stamp to surface, with an uppercut (3 + level, thrown up) for anyone standing over you. Coming out into a cave or off a cliff ends it on its own. |
| **Grasp from Below** | Passive | Rock Strike while you tunnel grabs the nearest enemy standing above you by the ankles: waist-deep for two seconds, no healing. |
| **Earth Surf** | Active | A wave of ground carries you along at speed for six seconds and climbs a block at a step; anyone in your way is bowled over for 3 + half your level. |
| **Burrowing Fang** | Active (24 stamina, 9 s) | Stamp, and fangs of rock burrow off through the ground after up to three enemies you feel standing on earth within 20 blocks (the one you look at first, then the nearest), behind walls too. A ridge of cracking earth runs at each, following it, and its fang bursts up under it: 3 + half your level, thrown up. An enemy off the ground (jumping, flying, swimming) when its fang arrives is missed. With no one to feel it is refused, free. |
| **Wait and Listen** | Capstone | Stand still on earth for a second and a half and you are **listening**: the next blow aimed at you never lands, a pillar answers it under the attacker, your Root fills, and your next blow lands half again as hard (once every ten seconds). |

### Combos

- **Shackle → Crush → Entombed.** Hold them, squeeze them, then close the ground over them.
- **Pillar under a foe, then Rock Strike in the air.** A thrown foe can't dodge a boulder.
- **Wall, then shove it into a Shackled foe** (it can't step out of the way), or into an Earth Gauntlet pin.
- **Stone Skin → Rebound with Pile Driver.** Soak a crowd's blows, then root all of them at once, then Rising Mountain
  them.
- **Wait and Listen → Rock Strike.** The heard blow fills your Root, and the boulder you throw next lands half again as
  hard on top of it.
- **Tunnel → Grasp from Below → Uproot** (Tunnel's Rank III). Pull an enemy down from underneath, then surface under it.
- **Landslip → Rising Mountain or Rockfall.** Gather a crowd in the bowl, then drop the mountain (or a boulder) on the
  middle before they climb out; or heave them up and Rock Strike them in the air.
- **Seismic Sense → Burrowing Fang.** The foes you see through the wall are the ones the fangs hunt.

### Signature: Mountain Armor

Under Mountain, after Pile Driver. Geokinesis has one armour, Bedrock Mail, and this **rouses it**: cracks open round
your feet and, if you aren't wearing the mail, it is **called up onto every bare slot** from your feet up (closed in a
second, and it costs nothing more to keep up); mail you already wear wakes at once. For **eight seconds** you wear the
mountain, the mail's jade blazing: **+10 armor and +4 toughness on top of the mail, no knockback**, a little slower, and
**every punch lands 3 + tier/2 harder and shoves**. When it runs out, or when you **press again**, the plates **blast
off**: **5 + tier** to every foe within 5 blocks, thrown back, and the mail is gone until you call it again.

## Power combos

From Power Level 3, you and a friend whose power fits yours can strike as one: when a foe within 8 blocks of
you both glows gold, one of you presses **C** on it and the other presses **C** within 8 seconds. Each combo
costs you both 20 stamina and a minute's wait. Shift + C switches combos off and on. The rules every combo
shares are in [power-combos.md](power-combos.md).

| Combo | With | What happens |
|---|---|---|
| **Eruption** | Pyrokinesis | You heave a cone of the ground's own stone up round the foe and close it over its head; the pyrokinetic fills it with fire until it blows its top and throws the foe up on a column of flame. |
| **Jawbreaker** | Quake | You raise a ring of stone teeth round the foe; the quaker splits the ground through it and the ring heaves apart, then you clench and the teeth snap shut like a jaw. |

## Classes

Each class's ability is an **Ultimate** on a long wait (see [Classes](classes.md) for how they work):

| Role | Ultimate |
| --- | --- |
| Offense | **Earth's Embrace**: a stomp swallows the foe in front of you to the waist, two walls of rock clap shut on it, a pillar throws it up, and you heave a boulder out of the ground and punt it into the falling foe. 22 damage, and 6 to everyone near where the boulder bursts. The foe is held the whole time. |
| Defense | **Stone Fortress**: four slabs of rock tear out of the ground and turn round you for 12 seconds. Stone plates hold you so nothing knocks you back, and you take half of every blow; shots stop on the slabs; foes who come close are shackled into the ground. When it ends the slabs are flung outward. |
| Support | **Mountain Hall**: a dome of rock rises over you and everyone within 5 blocks for 12 seconds. Every shot breaks on it, foes are pushed out, and everyone inside mends and takes half the harm. |

## Stone Edge and Bedrock Mail

From Power Level 3 you can case the tool or weapon in your hand in stone (**Stone Edge**: +2 damage, a harder shove,
stone dug half again as fast), and from Level 6 pull **Bedrock Mail** up over every slot you aren't wearing armour
in: tougher than ice, hard to knock back, a little slow, weak to explosions, mended by your Stone Edge's blows. Both
go on a key from Loadout. The details: [conjuring.md](conjuring.md).

## Look and feel

One idea runs through every move: **the ground is mass, and it moves in chunks.**

- **Real rock.** Lifted stones, discs, boulders, Avalanche's rollers, the gauntlet and the lifted mountain are real
  blocks in flight (block displays), made of the block they came from: sand comes up as sandstone, grass as dirt, ore as
  plain stone. Pillars, walls and the tent are real blocks you can stand on.
- **Dark cracks** split the ground wherever it gives (drawn with normal blending so they read in daylight), and **dust**
  rolls off everything that moves. Chips and slabs are lit lumps coloured like the ground they came from.
- **A thin jade seam** (Earth Kingdom green) glows only where the bender's own will is in the ground: the stamp's
  ring, the Rising Mountain's dial, a seismic pulse running out, the listening threads under your feet.
- **The body is Hung Gar.** Every earth gesture sits low with the feet wide, a bridge arm out and a fist chambered at the
  hip; the stamp raises a knee and stamps; the punch turns the shoulders behind it; the pillar is two palms thrust up; the
  wall is forearms raised edge-on; the shove is two palms driven forward; the mountain is held up with straining arms and
  dropped with both fists; the slide stays upright and braced over a low palm; Earth Surf rides side-on. Every pose has
  its first-person version, with the hands at the edges of the view.

## Sylar and gifted mobs

When Sylar has taken Geokinesis, he still fights with D.L. Hawkins's original phasing (**Reach Through** and **Embed**),
and so do gifted villagers and illagers who carry it: see [Sylar](sylar.md) and [gifted mobs](gifted-mobs.md).

## Technical notes

- Stone Skin's and Stone Fortress's plates (`DensityService.brace`) are native attribute modifiers (armor, toughness,
  knockback), so the client agrees with the server. Root and Breath go to the HUD in `DensityPayload`.
- Tunnelling uses a zero-strength attribute marker (`density_sunk` on gravity) that both sides read; `SunkPlayerMixin`
  turns off collision for that player. Bedrock, barriers and protected ground still stop you.
- Footing, Root, materials and every number are in `phasing/EarthGeometry`; thrown rock is `phasing/Stones`; pillars,
  walls, the tent and the mountain are `phasing/Earthworks`; the style is `phasing/EarthStyle`; the tree is
  `phasing/DensitySkills`; the drawing is `client/effects/setpiece/EarthArt` (and `DensityArt` for the pieces kept from
  the older tree).

## Verification

```bash
./gradlew runGameTestServer --init-script tools/density-gametest.init.gradle   # Geokinesis, the styles and the tree catalog
./gradlew runGameTestServer --init-script tools/rewind-gametest.init.gradle    # everything
./gradlew runClient --init-script tools/earth-preview.init.gradle              # photographs
```

`DensityGameTests` covers Earth Stamp (a press that leaves the body alone, its jolt, its rest), Root on earth and in the air, footing on planks, Rock Strike (the
lift, the free punch, the damage), the boulder and the pebble, Earth Shackle and Crush, a pillar that carries and throws a
foe and crumbles back, a wall and its shove, the Rising Mountain's lift and slam, tunnelling and the
trial. `DensitySkillsGameTests` covers every lane: Stacked Stones, Know Your Stone, the Earth Gauntlet's pin, Avalanche,
Shatterpoint (earned by Rock Strike's Rank III), Metalbending's footing, Sei Ping Ma, Stone Skin and Rebound with Pile
Driver, a punch at full Root, Quicksand, Set in Stone (Earth Shackle's) and Entombed, Seismic Stomp, Grasp from Below and
Uproot (Tunnel's), Earth Surf and Wait and Listen. `GeokinesisActivesGameTests` covers the three actives of December 2026:
Rockfall landing on its marked spot over cover (and refusing under a roof or in the air), Landslip drawing foes into the
bowl and the free heave throwing them, and Burrowing Fang finding foes behind a wall and missing one in the air. The
preview photographs every move from behind, the side, the front and first person into `build/earth-preview/screenshots/`
(the three new actives are not in it yet).
