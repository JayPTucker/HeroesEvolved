# Pyrokinesis: the rework (the design)

**Built, December 2026.** What a player gets is on [Pyrokinesis's own page](pyrokinesis.md); this one says why.

The design of [Pyrokinesis](pyrokinesis.md) as it is now, one of the old world's powers
([1.0-powers.md](1.0-powers.md)), made the way 2.0's powers are. Its moving sketches are
`tools/effect-sketches/pyrokinesis-rework.html`.

## The idea: fire needs air

Everybody knows fire goes out without air. Fewer people know what happens next. Shut a burning room up tight and the flames
die down, and it goes black, and quiet. Then somebody opens the door.

That's the whole power. **Breathe in, and a burning foe goes dark. Breathe out, and it bursts.** It used to make
more fire. Now it decides when.

- **What it is for:** crowds, closed rooms, and anybody standing too near their friends. You win by waiting.
- **Palette:** three colours that always mean the same thing. **Orange** is burning. **Soot** is starved: black, with red
  still showing in the cracks. **Blue** is air getting in: the root of every burst.
- **Its shapes** are tongues of flame, torn black smoke, and air you can see moving, always in towards you or out away from you.
- **Element:** air. The fire is only what it does.
- **Never** a ball of light. When something bursts, you see the soot tear open and the fire come out of it.

## In, and out

This is the rule the whole power is made of.

- **Set it alight.** Your fire burns a foe a little at a time, as fire does.
- **Breathe in, and it goes dark.** The flame leaves the foe and comes to your mouth. What's left smoulders: it can't roar,
  sprint or call for help, and it isn't being burned. **Sneaking always breathes in,** whichever move you do it with.
- **Breathe out, and it bursts.** Any fire of yours that touches a dark foe lets the air back in. That's a **backdraft**: 4
  blocks wide, and as strong as the burning you put out.
- **The chain.** A burst drags in the air from all round it, so a *burning* foe within 5 blocks goes dark as it happens. If
  it was dark *already*, it bursts too, half a second later. So put them all out, then light one.
- **Held long, it goes blue.** For the first 3 seconds the cracks are red. After that they turn blue, and the burst is half
  as big again. At 5 seconds it's simply out, and you get nothing.
- **Your own burst never hurts you. It throws you.** That's how you get about.
- **It's fair to be hit by.** A dark foe smokes, its cracks brighten, and you can hear it ticking. A player who has gone dark
  can step 5 blocks from their friends, get wet, or stand still and sneak for a second to pat it out.
- **A boss** goes dark for 2 seconds at most. The burst counts as one heavy hit. It isn't thrown.

## How it plays: light, starve, open

1. **Light.** Spear, breath, or two punches.
2. **Starve.** Sneak and breathe in. Now they're quiet, and close together, and very dangerous.
3. **Open.** Blow on one of them.

**Your ribs are the gauge.** They glow like the bars of a grate. Each fire you're holding dark lights one bar. You can hold
three at Level 1, five at 10 and seven at 20. Breathe in with every bar lit and the oldest one goes out. This replaces the
Heat bar.

## Runaway (the overcharge)

Hold as many as you can, and take one breath more. Press Cinder Spear and Dragon's Breath together.

- **For 8 seconds nothing waits.** Whatever your fire touches goes dark and bursts by itself, a heartbeat later, and so does
  whatever's next to it. All of it is blue.
- **The price is your own air.** You're **Out of Puff**: bent over, hands on your knees. You can't sprint, breathe in or use a move
  for 2 seconds, and one more for each you stayed past 8. Any fire you have in the world goes out.
- **Somebody can bring you back.** A friend who stands next to you for a second gets your breath back.

## A body that grows

| Level | How Pyrokinesis looks |
| --- | --- |
| 1 | Three bars of your ribs glow through your shirt. Your breath smokes |
| 10 | Five. Your hands are black to the wrist, with red in the cracks |
| 20 | Seven. Embers go in towards you when you breathe in, and out again when you breathe out |

## The five core moves

All five keep their names. Each changes with how you press it.

| Level | Move | Tap | Hold | In the air | Sprinting | Sneaking | Right after a dodge |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | **Cinder Spear** | A bolt that sets one foe alight, up to 80 blocks off | It grows as long as you are, and goes through three | Straight down: a ring of fire where it lands | Thrown off the shoulder. You don't slow | You snatch the fire off one foe, and hold it. It goes dark, and your next spear is that fire, thrown back | Point blank: alight and dark in one blow |
| 1 | **Dragon's Breath** | One short puff. It lights nothing. It sets off whatever is dark | The cone, for as long as you've breath, 6 blocks growing to 10 | It pushes you back and up | You run on ahead of it, and leave a wall of it behind you | **The long breath in.** Every flame in front of you goes dark, and each foe is pulled a step closer | Round you in a ring, off the turn |
| 3 | **Firestorm** | A ring of fire where you look, 4 blocks across | The ring climbs into walls. Whoever is inside starts to run short of air | It drops round you, and lands when you do | It rolls ahead of you like a hoop | Shut the lid: everything inside goes dark together | It closes round whoever just swung at you |
| 6 | **Flame Flight** | Take off, or land, as now | The afterburner, as now | Meteor Dive: you land as a backdraft yourself | A low run. The ground behind you is alight | Dark: jets off, gliding. No light and no sound | One burst sideways. Where you were is on fire |
| 10 | **Sunfall** | A small sun, dropped at once | It drinks every fire within 16 blocks, and grows with each | You ride it down | It rolls along the ground in front of you | **The black sun.** It hangs there without air, and foes under it choke, until you let go | Straight down on the one who missed you |

- **Friends** never go dark and never burn. Breathing in puts out a friend who's on fire.
- **Real fire** is lit by your moves, as now, and breathing in puts it out. A server can still switch it off.

## Movement and fighting: Firebending

Firebending stays, on the shared engine, and its body motion is held to 2.0's standard. It gains the rule: **one, two, three
is light, starve, open.**

- **Three strikes:** a **jab** breathed out, which sets them alight; a **cross** that lands and pulls back hard, taking the fire
  with it; then the **roundhouse**, and they burst. The sweep kick stays: it takes the legs from under them all, and lights them.
- **The dodge is Jet Step,** as now, and Flip Kick backwards.
- **The counter:** you breathe in as the blow goes past, and the one who threw it goes dark. Your next punch is the open door.
- **At rest** you stand low and side-on, and you breathe. In for three, out for three. Everything near you that's burning
  leans with it.

**How the body moves,** in four families:

| Family | What the body does |
| --- | --- |
| **The breath in** | Chest up, weight back on the rear foot, elbows drawn in, chin lifting. The hands close last |
| **The breath out** | From the back heel, through the hips, to the open palm. The chest empties, and stays low for a moment |
| **The hold** | Very still. One fist shut at the ribs, the other hand flat, as if keeping a lid down |
| **The blast** | Knees up, arms in, thrown. You uncurl at the top, and look for where you'll land |

## Getting around

Outside the tree, for everyone with Pyrokinesis.

- **Ride the Blast (Level 1).** Any backdraft within 4 blocks throws you, away from it and up, about 6 blocks. It doesn't hurt.
  Jump as it goes off and it's 10. Nobody has to be in it: a dark torch or campfire will do. This is the one that takes practice.
- **Flame Flight (Level 6),** as now, with its throttle, its afterburner and its dive. A backdraft in the air throws you too.
- **No light (Level 6).** Breathe in while you fly and the jets go dark. You glide a long way, and nothing sees you coming.

## Move evolutions

Five times, you pick one of two versions of a core move, for good until a respec.

| Level | Move | Evolution A | Evolution B |
| --- | --- | --- | --- |
| 10 | Cinder Spear | **Sparks Fly:** where it lands it throws three sparks, and each finds somebody who isn't alight | **Pull the Pin:** it stays stuck in them. Call it back, and it brings their air with it |
| 10 | Dragon's Breath | **Long Draught:** the puff doesn't stop. It goes on for 24 blocks, and opens everything on the way | **Full Lungs:** breathing in reaches all the way round you |
| 14 | Firestorm | **Kiln:** the ring can hold three more dark, and they don't use up your breath | **Loose Ring:** kick it, and it rolls away by itself until it hits something |
| 14 | Flame Flight | **Contrail:** your exhaust hangs in the air for 6 seconds. Light one end | **Night Flight:** dark, you're as fast as you are burning, for 4 seconds at a time |
| 14 | Sunfall | **Heavy Air:** the black sun pulls. Whoever's under it can't walk out | **Two Suns:** one burning, one black. Bring them together |

## The skill tree: three branches

All three open from Level 1. Capstones open at 18, and Evolving at 20 holds a second. Every node is an interaction, not a stat
bonus. Skills marked "now" are ones the power has today, fitted to the rule. Any earlier skill in the same branch opens the next.

### Kindler (many)

| Level | Node | Kind | What it does |
| --- | --- | --- | --- |
| 1 | **Kindling** | Passive | Now, on the rule: a burning foe sets light to anyone it touches |
| 3 | **Flashpoint** | Passive | Now, on the rule: when a burst drags in air, it reaches 8 blocks, not 5 |
| 6 | **Ember Lash** | Active | Now: a rope of fire that reels one foe in. It arrives dark, on top of its friends if you aim it so |
| 10 | **Sparks Fly / Pull the Pin** | Evolution | See above |
| 10 | **Ember Mine** | Active | Now: two embers you hide in the ground, already dark. Any fire opens them, or any foot |
| 14 | **Flashover** | Active | Now, on the rule: arms wide, and every burning foe you can see goes dark at once, then opens at once, 0.6 seconds later |
| 14 | **Kiln / Loose Ring** | Evolution | See above |
| 18 | **Wildfire** | Capstone | The last burst in a chain sets everyone still standing alight again. Breathe in |

### Blue Flame (one)

| Level | Node | Kind | What it does |
| --- | --- | --- | --- |
| 1 | **Stoke** | Passive | Now, on the rule: hit a dark foe with anything that isn't fire, and its burst is a quarter stronger, up to three times |
| 3 | **Short of Air** | Passive | A dark foe hits a third less hard |
| 6 | **Heat Mantle** | Active | Now: shots burn up before they reach you. Each one is a breath you're holding |
| 10 | **Long Draught / Full Lungs** | Evolution | See above |
| 14 | **White Heat** | Passive | Now, on the rule: they turn blue after 2 seconds, and stay dark for 8 |
| 14 | **Heavy Air / Two Suns** | Evolution | See above |
| 18 | **Flint's Fury** | Capstone | Hold just one foe dark, with every breath you have. Its burst takes all of them |

### Phoenix (friends, and yourself)

| Level | Node | Kind | What it does |
| --- | --- | --- | --- |
| 1 | **Warm Blood** | Passive | Now, on the rule: standing in fire gives your breath back |
| 3 | **Cauterizing Flame** | Active | Now: a flame that closes a friend's wounds, or your own |
| 6 | **Fire Shepherd** | Active | Now: call in every fire near you, off friends, walls and trees, and be healed by each |
| 10 | **Hearthkeeper** | Passive | Now, on the rule: your bursts throw friends too, without hurting them, and they land softly |
| 10 | **Phoenix** | Signature | See "Signature" |
| 14 | **Wingbeat** | Active | Now: wings of flame and one beat. What was under you opens |
| 14 | **Contrail / Night Flight** | Evolution | See above |
| 18 | **Pillar of Flame** | Capstone | Now, on the rule: fall while you're holding three breaths or more, and you go out, and come back burning, with 4 hearts. It takes every breath. Not in rain or water, and once every 10 minutes |

## Signature

- **Phoenix (Level 10, Phoenix).** You have this one now, and it stays: a bird of fire comes out of your chest and hunts.
  **What's new:** it comes out black, one feather for each breath you're holding, and dives on each foe you've put out. Every
  dive opens one. If it opened them all, it comes home burning blue and heals you.

## Classes and Supers

The three it has now, played on the rule.

| Class | Super | What it does |
| --- | --- | --- |
| Offense | **Rising Sun** | A knee, six blows, an axe kick. The first five put its fire out a little more. The sixth lets the air in |
| Defense | **Living Flame** | For 12 seconds you are fire. Whoever strikes you goes dark on the spot. At the end you breathe out |
| Support | **Bonfire Vigil** | A great fire where you stand. Friends by it mend, and can't fall. Foes who come near have the air taken from them |

## Hidden techniques

Found by experimenting, not bought. Found once, they're yours for good.

| Technique | How it's found | What it does |
| --- | --- | --- |
| **Lights, Please** | Breathe in, in a room with six torches or more | They all go dark, and so does the room. Breathe out and they come back, one after another |
| **Open Door** | Leave a fire in a closed room, and go out | It starves in there. The next one to open the door opens the fire |
| **Up the Flue** | Set off a backdraft at the foot of a shaft | All of it goes up. So does anybody standing in it |
| **Firebreak** | Breathe in for 3 seconds at the edge of a burning forest | 32 blocks of it go out at once |
| **Back in the Forge** | Puff on a furnace | It finishes what's in it, straight away |
| **Breathe Together** | Two people with Pyrokinesis: one breathes in, the other out | The burst belongs to both, and is twice as wide |
| **Chimney Sweep** | Fight on in the smoke your bursts leave | You see everyone in it by their cracks. They can't see you |

## With other powers

Its four combos with friends stay as they are, and so does everything the old powers already do to each other. One is new:

- **Fresh Air, with Flight, Superspeed or Sonic Resonance.** Any gust a friend makes lets the air in. They can open what you've
  put out.

## The world feeds it

| Stronger | Weaker |
| --- | --- |
| Rooms, caves and corridors: the burst has nowhere else to go, and reaches twice as far along them | Open plains: one burst, and the wind takes the rest |
| Wood, wool, leaves and hay: what your own fire has lit goes dark, and opens too | Rain: nothing stays dark in it. It just goes out. Your fire still burns, half as strong |
| Fire, lava and magma: breath comes back faster | Water: out at once. Nothing works under it |
| Coal, and campfires: a dark one keeps for a minute | Snow and ice: they melt, and wet the ground |

## What makes it its own power

| Not... | Because |
| --- | --- |
| **The Pyrokinesis there was** | That one makes more fire. This one takes it away first |
| **Cryokinesis's rework** | Ice keeps a foe's own movement. This keeps your fire. A dark foe can still walk about |
| **Electrokinesis's rework** | It adds foes together and strikes once. This goes from one to the next, and where they stand decides how far |
| **Vibe's rework** | It's about the exact moment. Here you've several seconds, and the question is who you leave until last |
| **Induced Radioactivity** | Its core climbs whatever you do. This sits and waits for you |

## What stays, what changes, what goes

| | |
| --- | --- |
| **Stays as it is** | Flame Flight: its throttle, speeds, afterburner and dive. Fire not hurting you, and lava from Level 3. Pixel fire. Real fire and its rules. Flame Edge. The dodges. The four combos with friends. The awakening |
| **Changes** | The five core moves get six presses each. Sneaking breathes in. The strikes are light, starve, open. The skills marked "now" are fitted to the rule. Blue means air, not a full bar |
| **Goes into something else** | The Heat bar is the bars of your ribs. Fanning a Firestorm is lighting what's inside it. Detonating a burning foe is the backdraft |
| **Goes** | Blue Lance and Searing Glare. Rain switching the whole power off |
| **For whoever has it now** | They keep the power, their Level and their keys, and get every skill point back to spend again |

## What was settled

You left these to me, on what fits the mod and is fair. Any of them can still be changed.

1. **Rain halves the fire, and nothing stays dark in it.** Losing your whole power to the weather is no fun. Losing its best
   trick for a while is a reason to find a roof.
2. **Pillar of Flame isn't a free second life.** You need three breaths held, it takes all of them, and you come back with 4
   hearts. Not in rain or water, and once every 10 minutes. Regeneration is still the power about not dying: it does it every
   time, and for nothing.
3. **Blue Lance and Searing Glare go,** and their points come back. They were two more beams, and neither cared about air.
4. **Blue is air getting in,** and nothing else. One colour, one meaning.
5. **Real wood and leaves join in only where your own fire lit them,** and only if the server allows fire. A backdraft never
   breaks a block by itself.
6. **The names stay** as they are here.

## For agents (when building)

- An old-world power: Level 20, three branches, nothing in the new world. Read [powers/pyrokinesis.md](agents/powers/pyrokinesis.md),
  [new-powers.md](agents/new-powers.md) and [fighting-styles.md](agents/fighting-styles.md) first. Move it onto `newpower/` as
  Vibe was (`newpower/Remade`), and keep the ids of the five actions and of every skill marked "now".
- **Dark is one object on the server** (`pyro/Embers`): body, owner, when it went dark, the fire ticks it had left, times stoked.
  `Embers.starve(owner, body)`, `Embers.open(owner, body)`, `Embers.dark(body)`. Every move asks it and nothing else keeps it.
- **A chain is worked out on the opening tick** and scheduled 10 ticks a link, each body once, so it can't run for ever.
- The ribs are a `Reserve`. Rain asks the same place as today, and halves instead of refusing.
- `PyroArt.flame` and the generated flame sheet stay. Blue is a palette row that exists. Soot is SOFT, never glow.
- Bursts deal `heroesevolved:pyrokinesis`, never vanilla fire, and go through `StyleOps` so bosses, friends and PvP are asked once.
- `Stoke` reads any damage that isn't `fiery`. Two pyrokinetics' embers belong to whoever starved them.
