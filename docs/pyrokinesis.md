# Pyrokinesis and Helixite

One of the old world's powers ([1.0-powers.md](1.0-powers.md)): nobody has it or draws it in the new world, and it climbs to
Level 20. Remade in December 2026 from [this design](pyrokinesis-rework.md). See
[ranged attack distances](projectile-ranges.md) for how far things reach, and [stamina-balance.md](stamina-balance.md) for what
every move costs. Numbers are configurable starting values.

## The idea: fire needs air

Shut a burning room up tight and the flames die down, and it goes black, and quiet. Then somebody opens the door.

**Breathe in, and a burning foe goes dark. Breathe out, and it bursts.**

1. **Light.** Any fire of yours: a spear, a breath, a punch.
2. **Starve.** Sneaking breathes in, whichever move you do it with. The flame leaves them and comes to your mouth, and what's left
   smoulders: black, with red in the cracks. They can't sprint or call for help, and they aren't being burned.
3. **Open.** Any fire of yours that touches a dark foe lets the air back in. That's a **backdraft**: 4 blocks wide, and as strong
   as the burning you put out.

- **The chain.** A burst drags in the air from 5 blocks round it. Whoever is *burning* there goes dark as it happens. Whoever was
  dark *already* bursts too, half a second later. So put them all out, then light one.
- **Held long, it goes blue.** For 3 seconds the cracks are red. Then they turn blue, and the burst is half as big again. At 5
  seconds it's simply out, and you get nothing.
- **A small fire makes a small burst.** What your fists light goes off a third as hard as what a spear lights, and throws nobody but them.
- **Your own burst never hurts you. It throws you** (below).
- **It's fair to be hit by.** A dark player can get wet, or stand still and sneak for a second to pat it out. Stepping 5 blocks from
  their friends keeps it to one.
- **A boss** goes dark for 2 seconds at most, and the burst counts as one heavy hit. It isn't thrown.

**Three colours** always mean the same thing. **Orange** is burning. **Soot** is starved. **Blue** is air getting in.

## Your ribs, and Runaway

The bars of a grate glow in your chest: one lit for each fire you're holding dark. You can hold three at Level 1, five at 10 and
seven at 20. With every bar lit, the oldest goes out to make room. The same count is the first ring under your ability keys. From
Level 10 your hands are black to the wrist, too.

Each fire you take also fills the second ring. When it's full, press Cinder Spear and Dragon's Breath together for **Runaway**: for
8 seconds nothing waits. Whatever your fire touches goes dark and bursts by itself a heartbeat later, all of it blue. The price is
your own air. You're **Out of Puff**: bent over, no sprint and no moves for 2 seconds, and one more for each second you stayed past 8.
A friend who stands beside you for a second gets your breath back.

## The five core moves

Each changes with how you press it: a tap, a hold, in the air, sprinting, sneaking, or right after a dodge.

| Level | Move | Tap | Hold | In the air | Sprinting | Sneaking | After a dodge |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | **Cinder Spear** | A bolt that sets one foe alight, up to 80 blocks off | It grows for a second and goes through three | Straight down: a ring of fire where it lands | Off the shoulder. You don't slow | You snatch the fire off one foe. It goes dark, and your next spear is that fire, half as strong again | Point blank: alight and dark in one blow |
| 1 | **Dragon's Breath** | One short puff. It lights nothing, and opens whatever is dark | The cone, for as long as you've breath, 6 blocks growing to 10 | It pushes you back and up | You run on, and leave a wall of it behind you | **The long breath in.** Every flame in front of you goes dark, and each foe is pulled a step closer | Round you in a ring |
| 3 | **Firestorm** | A ring of fire where you look, 4 blocks across | It climbs into walls, and whoever stays inside starts to run short of air | It comes down with you, and lands when you do | It rolls ahead of you like a hoop | **Shut the lid** on a ring you have: everything inside goes dark together | It closes round whoever just swung at you |
| 6 | **Flame Flight** | Take off, or land | The afterburner | **Meteor Dive:** you land as a backdraft yourself | A low run, with the ground behind you alight | **Dark jets:** you glide, with no light and no sound | One burst sideways. Where you were is on fire |
| 10 | **Sunfall** | A small sun, dropped at once | It drinks every fire within 16 blocks and grows with each | You ride it down | It rolls along the ground ahead of you | **The black sun:** it hangs there, and foes under it choke until you let go | Straight down on the one who missed you |

Friends never go dark and never burn, and breathing in puts out a friend who's on fire.

## Firebending: fists, feet and dodges

With no weapon or tool in hand you fight with fire. The three strikes are the rule: **light, starve, open.**

| Move | How | What happens |
| --- | --- | --- |
| **Jab** | Attack | A fist of fire that sets the first foe on your aim alight |
| **Cross** | Attack again | It lands and pulls back hard, and the fire comes with it: they go dark |
| **Roundhouse** | Attack a third time | A crescent of fire 7 blocks out. Whoever is dark in it opens |
| **Sweep kick** | Crouch and attack | A ring of fire along the ground that takes the legs from under everyone round you, and lights them |
| **Jet Step** | Movement and left or right | Flame from your boots and palm throws you about 5 blocks sideways |
| **Flip Kick** | Movement and back | You backflip away as your feet kick an arc of fire up through everything in front |
| **Counterflame** | Dodge through a blow | You breathe in as it goes past, and whoever threw it goes dark. Your next punch is free, and is the open door |

Strikes never set blocks alight. Out of stamina, the click is a plain punch. `fightingStyleStrikes` and `fightingStyleDodges` in the
client config switch the style off. The rules every style shares are in [fighting-styles.md](fighting-styles.md).

## Getting around

- **Ride the Blast (Level 1).** Any backdraft of yours within 4 blocks throws you away from it and up, about 6 blocks, unharmed. Jump
  as it goes off and it's 10. Nobody has to be in it: breathe in at a torch or a campfire and it goes dark, and will do. Sneak to
  stay where you are.
- **Flame Flight (Level 6).** Double-tap Jump works too. Scroll sets the throttle from 0 to 4: cruise is 1.35 to 3 blocks a tick.
  Hold Forward to cruise and let go to hover. **Sprint** while holding Forward is the afterburner, about 5 blocks a tick and up
  to 5.8 with banked Momentum, for 8 more stamina a second. Flying costs 10 stamina a second and hovering 6. **Momentum** builds
  as you travel and is spent on Meteor Dive. Landing, being put out or running dry leaves 6 seconds of slow falling.
- **Dark jets.** Sneak and press Flame Flight in the air. You glide a long way, and nothing sees you coming.

## Passive

- **Fire can't hurt you,** and from Level 3 neither can lava. Another pyrokinetic's attacks still can: theirs is a power, not just fire.
- **Your flames always burn.** They're their own kind of damage, so Fire Resistance, a server with fire damage switched off or another
  mod's fireproof gear doesn't stop them. Armour softens it, and creatures made of fire (blazes, striders, magma cubes) shrug it off.
- **Rain halves your fire,** and nothing stays dark in it: it just goes out. **Under water** nothing works at all, and your jets go out.
- **Cold hurts you half as much again.** An Ice Blast or a solid freeze stops your breath: whatever you're doing ends, and every dark
  foe is simply out.
- **Rooms and corridors help.** With walls on three sides or more a burst has nowhere else to go, and reaches up to twice as far.

## Skill tree

Three branches, all open from Level 1. Any earlier skill in a branch opens the next. Where two share a line you pick one: they
are versions of the same core move, for good until a respec. Capstones open at 18, and Evolving at 20 holds a second.

### Kindler: many

| Level | Skill | What it does |
| --- | --- | --- |
| 1 | **Kindling** | A burning foe sets light to any other it touches |
| 3 | **Flashpoint** | A burst drags in air from 8 blocks round it, not 5 |
| 6 | **Ember Lash** (active) | A rope of fire round one foe, up to 20 blocks off. It lands three blocks in front of you, wherever you're looking by then, and arrives dark |
| 10 | **Sparks Fly** or **Pull the Pin** | Cinder Spear throws three sparks where it lands, each at somebody who isn't alight; or it stays stuck in them, and pressing again brings it home with their air |
| 10 | **Ember Mine** (active) | An ember pushed into the ground, already dark. Two at once, for 40 seconds. Any fire of yours opens it, or any foe that steps on it |
| 14 | **Flashover** (active) | Every burning foe you can see within 16 blocks goes dark at once, and 0.6 seconds later they all open. It uses none of your bars |
| 14 | **Kiln** or **Loose Ring** | Firestorm holds three more dark for you, off your bars; or kick the ring, or puff at it, and it rolls away until it hits something |
| 18 | **Wildfire** (capstone) | The last burst of a chain sets everybody still standing alight again |

### Blue Flame: one

| Level | Skill | What it does |
| --- | --- | --- |
| 1 | **Stoke** | Hit a dark foe with anything that isn't fire and its burst is a quarter stronger, up to three times |
| 3 | **Short of Air** | A dark foe hits a third less hard |
| 6 | **Heat Mantle** (active) | For 8 seconds shots burn up before they reach you, and foes who stand close catch fire. Each shot is a breath you're holding: breathe out, and each flies at somebody |
| 10 | **Long Draught** or **Full Lungs** | The puff goes on for 24 blocks and opens everything on the way; or breathing in reaches all the way round you |
| 14 | **White Heat** | They turn blue after 2 seconds, and stay dark for 8 |
| 14 | **Heavy Air** or **Two Suns** | Nobody under the black sun can walk out; or hang a black one and drop a burning one, and bring them together |
| 18 | **Flint's Fury** (capstone) | Hold just one foe dark and its burst is a quarter stronger for each bar left empty |

### Phoenix: friends, and yourself

| Level | Skill | What it does |
| --- | --- | --- |
| 1 | **Warm Blood** | Standing in fire gives you stamina, and your breath back sooner |
| 3 | **Cauterizing Flame** (active) | Closes a friend's wounds within 8 blocks, or your own, and clears what's wrong with them |
| 6 | **Fire Shepherd** (active) | Calls in every fire near you, off friends, walls and trees. Each heals you a little |
| 10 | **Hearthkeeper** | Your bursts throw friends too, unharmed, and they land softly |
| 10 | **Phoenix** (signature) | A bird of fire out of your chest, with a black feather for each foe you're holding dark. It dives on each and opens it. If it opened them all it comes home blue and heals you twice as much |
| 14 | **Wingbeat** (active) | Wings of flame and one beat, five blocks up. What was under you opens. Press again in the air for a second |
| 14 | **Contrail** or **Night Flight** | Your exhaust hangs in the air for 6 seconds: light one end; or with the jets dark you're as fast as you are burning, 4 seconds at a time |
| 18 | **Pillar of Flame** (capstone) | Fall while you hold three foes dark or more, and you go out, and come back burning with 4 hearts. It takes every breath. Not in rain or water, and once every 10 minutes |

The three Supers are on the [Classes](classes.md) page: **Rising Sun**, whose fifth blow puts them out and whose sixth opens them;
**Living Flame**, when whoever strikes you goes dark until it ends; and **Bonfire Vigil**, which takes the air from burning foes who
come near.

## What nobody tells you

A few things this power does are never explained in the game. They're found by trying, and once found they're yours for good. They
all follow from the rule: ask what else has fire in it, or a door.

<details><summary>The seven of them (spoilers)</summary>

| Technique | How | What it does |
| --- | --- | --- |
| **Lights, Please** | Breathe in, in a room with six torches or more | They all go dark. Breathe out and they come back, one after another |
| **Open Door** | Leave a fire in a closed room, and go out | It starves in there. The next one to open the door opens the fire |
| **Up the Flue** | Set off a backdraft at the foot of a shaft | All of it goes up, and so does anybody standing in it |
| **Firebreak** | Breathe in for 3 seconds at the edge of a burning forest | 32 blocks of it go out at once |
| **Back in the Forge** | Puff on a lit furnace | It finishes what's in it, straight away |
| **Breathe Together** | Two people with Pyrokinesis: one breathes in, the other out | The burst belongs to both, and is twice as wide |
| **Chimney Sweep** | Fight on in the smoke your bursts leave | You see everyone in it by their cracks. They can't see you |

</details>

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
shares are in [power-combos.md](volume-one/combos.md).

| Combo | With | What happens |
|---|---|---|
| **Thermal Shock** | Cryokinesis | The cryokinetic seals the foe in a prism of ice; you drive a palm of fire into it and it bursts into shards and steam. |
| **Comet** | Telekinesis | The telekinetic lifts the foe high; you set it alight and the far hand brings it down in a burning arc that lands in a ring of fire. |
| **Firewhirl** | Superspeed | The speedster runs a funnel of wind round the foe; you drive fire into its foot and the whirl lifts the foe and flings it out burning. |
| **Eruption** | Geokinesis | The geokinetic closes a cone of stone over the foe; you fill it with fire until it blows its top and throws the foe up on a column of flame. |

## Reactions

| Reaction | How | Result |
| --- | --- | --- |
| **Fresh Air** | A friend with Flight, Superspeed or Sonic Resonance strikes a foe you've put out | The wind of it lets the air in: they burst, and the backdraft is yours |
| **Thermal Shock** | Any pyrokinetic hit on an enemy a cryokinetic has frozen solid | Uses up the freeze. A steam explosion deals 10 damage (4 to players) and blinds anything within 3 blocks |
| **Steam Veil** | Your fire hits water, ice or snow, a cryokinetic's included | A steam cloud for 6 seconds. Mobs can't target anyone inside it, and mobs inside can't see out |
| **Firestorm** | A Flight **Tempest** or Superspeed **Whirlwind** passes through a Firestorm ring | The vortex catches fire for 5 seconds, igniting and damaging everything nearby |

Each gives two training points the first time you discover it.

## Awakening

*Something is burning*: for 2.5 seconds your hands smoulder while a flame helix rises around you.
Then **FLASHPOINT**: two rings of real fire burst outward, at radii 5 and 8, and enemies within eight
blocks are burned for 14, thrown back and set alight. Woken for a friend, the ring rises round them
instead. You're protected throughout, and the intro only ever plays once.

## Others who have it

Gifted villagers, illagers and renegades with Pyrokinesis play by the same rule. One that has set you alight can breathe in, and you
go dark; two and a half seconds later it breathes out. Get wet, stand still and sneak for a second, get out of its sight, or make it
reel. And step away from your friends. Sylar's copy throws bolts that set you alight.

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
  Meteorite** in their craters: two to four shards a block (see [Starfall](volume-one/starfall.md)).
- **How rare:** two vein attempts per chunk, of up to four blocks, and veins exposed to air are
  often discarded. That works out to **about a quarter as common as diamonds**. An hour of
  deepslate strip-mining should find roughly 6–12 shards.

That rarity is deliberate. Building the two lab blocks should feel like a real milestone, and each
Formula should cost something, without needing an endgame grind.

Regenerate the textures with `python3 tools/generate-helixite-textures.py`.
