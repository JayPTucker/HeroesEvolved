# The Formula

Story sources: [the Formula](https://heroes.fandom.com/wiki/Formula) and
[Claire Bennett](https://heroes.fandom.com/wiki/Claire_Bennett). In Heroes, Pinehearst built a
Formula that could give people abilities, and Claire's regenerating blood was the key ingredient.
Here, a player with no power can brew it and inject it to awaken a power. It works in single-player too: a gifted
healer villager's blood will do.

What it wakes is decided by your own blood (below). It usually wakes a power nobody holds, but it can wake one someone
else already has, and then you **share** it. It uses the same awakening intro and advancement as a natural awakening.
Safeguards stop anyone from taking it over and over: a fixed order, tolerance, and a wait. Numbers below are config
defaults.

## The chain

```text
Empty Syringe ──(use on a Regeneration owner or a gifted healer)──► Regenerative Blood Sample
                                                          │
                                     Centrifuge ─────────┘──► Isolated Catalyst
Water Bottle ─► Buffered Saline ─► Unstable Compound ──┐
  (+ Bone Meal)    (+ Helixite Shard)                  ├─► The Formula
                                    Isolated Catalyst ─┘     (Synthesis Station)
The Formula in one hand + an Empty Syringe in the other ──(use)──► Formula Syringe ──(use)──► injection
```

## Crafting

| Item | Recipe |
| --- | --- |
| **Empty Syringe** ×2 | Glass pane, glass bottle and iron nugget in a diagonal |
| **Centrifuge** | Iron, a **Helix Coil**, iron / a Helixite Shard, a comparator, a Helixite Shard / 3 smooth stone |
| **Synthesis Station** | Glass, a **Helix Coil**, glass / copper, a brewing stand, copper / copper, a **Nether Star**, copper. The star is the Wither's ([wither.md](volume-one/wither.md)): until someone has beaten it, the only station is the one in the bunker's lab. A Block of Dayglass will do in the star's place |

Both run on **RF and a charged Corona Cell** ([helixite.md](helixite.md)): a Helix Coil is a Block of Helixite wound in
copper, and the cells are charged under an Eclipse. Both do a great deal more than the Formula now: the Centrifuge spins raw metal into two
ingots, and the Station brews flasks, doses and more ore ([new-ores.md](new-ores.md)). Every three Formulas cost one more Helixite Shard (see below).
Helixite is about a quarter as common as diamonds; see [Pyrokinesis and Helixite](pyrokinesis.md#helixite). Starfall
nights bring more down from the sky ([Starfall](volume-one/starfall.md)).

## Getting blood

The Formula requires a regenerative blood sample: from a player who owns **Regeneration**, or from a **gifted healer**,
a villager whose gift is Regeneration. A [Worldwalker](worldwalking.md)'s blood can't be drawn at all: there is steel in
it, and the needle breaks.

**Donated (85% success):**

- The Regeneration owner **crouches** while you use an Empty Syringe on them.
- Or they use a syringe on themselves.
- Or they hold an empty syringe while casting **Blood Gift**, which bottles the blood instead of healing someone.

A donation costs the donor 4 hearts, which their regeneration grows back. It also earns the
**Save the Cheerleader** advancement.

**Forced (60% success):** a non-consenting owner can only be drained while helpless:

- below 30% health
- frozen solid by Cryokinesis
- held in Telekinesis Grip
- held in stopped time (Freeze, or Between Seconds held on them)
- asleep

A forced draw deals 6 damage and leaves the owner **Drained** for 30 seconds: Weakness II, and their
passive regeneration stops. They're told who did it. While Drained, the Regeneration owner is also mortal: a lethal blow kills them instead of putting them down.

**Limits on forced draws:**

- Each Regeneration owner can be forced at most once every **10 minutes**. The timer survives logout and death.
- Forced draws follow the server's PvP setting and scoreboard teams.
- Server owners can turn them off entirely with `formula.allowForcedDraws = false`.

### From a gifted healer

A village's Healer ([Gifted villagers](gifted-villagers.md)) and a travelling healer ([Travellers](travellers.md))
both have regenerating blood. Use an Empty Syringe on them:

| How | What happens |
| --- | --- |
| **Buy it** (just use it on them) | They fill it for **8 emeralds**, taken from your inventory. Donated blood. They refuse anyone their village distrusts. |
| **Take it** (crouch and use it) | Only while they are asleep, frozen, held, stopped or below 30% health. Up to 6 damage (never lethal), **Drained** for 30 seconds, much worse standing with their people and their village. Forced blood. |
| A renegade whose gift is Regeneration | It never sells. Use the syringe once it is helpless or beaten down below 30% health. |

A healer needs **3 days** between vials, given or taken. Their blood is as strong as their gift is rare: an Uncommon
healer counts as Level 1, Rare as 3, Epic as 6 and Mythic as 10 for the success chance.

**Not in [the new world](the-new-world.md).** Nobody there gives or loses blood, for money or by force, even where an admin has
switched gifted villagers on: *"The Formula does nothing in this world, so their blood is no use to you."* A sample that came through
the fall can still be spun into catalyst, but the Synthesis Station makes no Formula of it there and says *Does nothing here*.

**Other sources.** The stasis bunker's lab keeps a donated sample for a world where no one owns
Regeneration. Older bunkers may still contain Noah Bennet's sample in his former office.

A blood sample can also be injected directly (use it) for 6 health and 10 seconds of Regeneration II.
That spends it, though.

## The lab

**Centrifuge:** the blood sample goes in the upper slot on the left, a **Corona Cell** in the slot on the right (a cell
outline), and it needs **RF** from a cable. (The slot under the sample is for a Book, when it is pulling enchantments:
[machines.md](machines.md#the-centrifuge).)

- A 20-second spin takes 5 Corona when it starts and 40 RF a tick while it turns (16,000 RF). The gauges show the
  battery and the cell, a line under them says why it's waiting (no cell, cell empty, no power), the rotor in the
  middle of the screen turns while it spins, and the lamps round it light one by one as the spin goes on. The block's
  own rotor spins and glows teal while it works.
- Out comes an **Isolated Catalyst** that remembers whose blood it is and how it was taken.

**Synthesis Station:** the reagent at the top, three vials on the manifold below it, and a **Corona Cell** in the slot on
the right (a cell outline; the gauges beside it show the battery and the cell). It needs **RF** from a cable.

- A stage takes 5 Corona when it starts and 30 RF a tick while it brews (12,000 RF). While a stage brews, the pipes
  glow and the reaction column on the right fills and bubbles; it is full when the stage is done. The block's own
  column bubbles while it works.
- Each stage takes 20 seconds and converts up to three bottles with one ingredient:
  1. Water Bottle + **Bone Meal** = Buffered Saline
  2. Buffered Saline + **Helixite Shard** = Unstable Compound
  3. Unstable Compound + **Isolated Catalyst** = **The Formula**

So one blood sample and one Helixite Shard can make up to three Formulas. Each vial's tooltip shows
its donor, how the blood was taken, and its chance of success.

The same station brews the [Shanti strain](#the-shanti-strain) and its cure:

| Bottle | Ingredient | Makes |
| --- | --- | --- |
| Unstable Compound | **Fermented Spider Eye** | **Shanti Strain** (a thrown vial) |
| Buffered Saline | **Isolated Catalyst** | **Shanti Cure** (one catalyst cures three) |

**Automation:** both blocks work with hoppers and item pipes.

| Block | Top | Sides | Bottom (outputs) |
| --- | --- | --- | --- |
| Centrifuge | Whatever is to be spun | Corona Cell, and Books | What came out, and a cell too empty to spin |
| Synthesis Station | Ingredient | Bottles and Corona Cell | Finished bottles, and a cell too empty to brew |

Every completed catalyst or Formula draws Sylar's attention to any powered player within 16 blocks.

## Injection

The Formula only goes in by syringe. Hold the vial in one hand and an **Empty Syringe** in the other and use either:
it draws up into a **Formula Syringe** (which keeps the vial's donor and purity). Then:

- **Use** the Formula Syringe to inject yourself.
- **Use it on a player who is crouching** to inject them. They have to consent.

| Situation | Result |
| --- | --- |
| No power, the roll succeeds | The next power in **your blood order** (below) awakens immediately, with its full intro. Earns **The Formula** advancement. |
| You hold a **dormant** power (the Eclipse chose you, but it hasn't woken) | On success, the Formula wakes *that* power, not a new one. **Worldwalking** can't be woken this way: it isn't in the blood, and the dose is kept ([worldwalking.md](worldwalking.md#how-it-wakes)). |
| The roll fails | Rejection: 30 seconds of Nausea and Weakness, plus Poison (never lethal), 15 seconds longer for each earlier awakening. The loaded syringe is used up. |
| Your body took a dose less than a day ago | Nothing happens and **you keep the loaded syringe**: *"Your blood is still fighting the last dose."* |
| You already have an awakened power | Your body rejects it: up to 4 damage plus sickness, and the dose is spent. Powers don't stack. |
| Shared powers are off and every power is held | Nothing happens, and **you keep the loaded syringe**. |
| You are in [the new world](the-new-world.md#a-new-power), or have crossed into it | Nothing happens, whether you have a power, one asleep or none. Nobody is sick, and **you keep the loaded syringe**: *"The Formula does nothing here. It was made for the old world's powers, and none of those are left to wake. The dose isn't spent."* It never gives or wakes one of the new world's powers in the old world either. |
| During an Eclipse's totality | Nothing happens: *"The Formula is inert under the black sun."* The partial phases before and after do not stop it. |

**Success chance:** 85% for donated blood or 60% for forced, plus 2% for each level the donor had
above 1. For example, donated blood from a level 5 Regeneration owner has a 93% chance. Then:

- **+10%** sealed in a stasis pod ([the Helix Ward](volume-one/the-bunker.md#the-helix-ward)).
- **−20% for each power the Formula has already woken in your body** (tolerance), never below 10%.

The vial's (and the loaded syringe's) tooltip shows the blood's own chance, before the pod and tolerance.

## What wakes: your blood order

Your blood holds every power in an order of its own, fixed for good (by the world and by you). Each power the Formula
wakes moves you one step along it.

- **A failed dose never re-rolls.** Try again and the same power waits, at the same odds less nothing.
- **A power nobody holds** is woken.
- **A power someone else already holds** is usually passed over for the next one. About one time in three (decided
  for you, once, so trying again gives the same answer) your blood insists and you **share** it: you both have that
  power in full. You're told someone else already carries it, and if they're online they feel an echo. In
  single-player nobody else holds anything, so this never comes up.
- If every power is held, the first one in your order is shared.

**The wait.** After any dose that goes in (woken or rejected) your body needs **one in-game day** before the next.
Slept nights count.

A share lasts while you hold the power. If its owner ever lets it go, you become its owner.

**Lore flag:** a player awakened by the Formula is marked as Formula-born, so later story content
can treat them differently.

## The Shanti strain

A virus brewed from the same compound, and the one way a power can be lost.

- **Catching it.** Throw a Shanti Strain vial: everyone within about two and a half blocks of the burst catches it.
  Other players catch it only where PvP lets you hurt them. It also spreads on its own: every five seconds, anyone
  standing within three blocks of someone who carries it (a player, a villager or a gifted creature) has a small
  chance to catch it. Creative and spectating players never do.
- **It stays.** Dying doesn't clear it, and milk doesn't wash it out. Only the cure does.
- **With a power,** it worsens with the time you spend playing (logged out, it waits):

| Stage | From (default) | What you notice |
| --- | --- | --- |
| Fever | the moment you catch it | Your stamina bar looks corrupt: dead cells flicker in it and a bruise creeps back from its end. Stamina recovers at three quarters of its speed. |
| Strain | 3 minutes | Every few seconds your eyes strain: the view doubles, drifts and blurs, and the edge of your sight darkens. The bar twitches and shrinks to 70% of its size; recovery is halved. |
| Silenced | 8 minutes | Your power won't answer at all, as if a dampener held it. The bar goes grey and cracked. |
| Lost | 40 minutes | The strain burns the power out for good. It is freed for someone else to find (a Formula dose, the Eclipse), and your Power Level, mastery, skill tree, class, ranks and Evolution for it are gone. The strain leaves with it. |

- **A Regeneration owner's body fights it,** so in them it worsens at half speed. A gifted villager's or creature's
  gift goes the same way, and is gone for good at the end.
- **Without a power** you only carry it: a cough, no harm, and it passes on its own after 20 minutes. You can still
  pass it on until then.
- **The cure.** Drink a Shanti Cure, or use it on an infected player or villager (it works on villagers before their
  trading opens). The strain leaves; a silenced power answers again at once, exactly as it was (nothing is lost before
  the end); and the cure keeps the strain off you for about a day. Drinking one while well gives the same protection.
- Others see it too: someone who carries it coughs a dark breath now and then, more often as it worsens.

## Config (`heroesevolved-common.toml`, section `formula`)

| Setting | Default |
| --- | --- |
| `allowForcedDraws` | `true` |
| `forcedDrawCooldownSeconds` | `600` |
| `donatedSuccessChance` | `0.85` |
| `forcedSuccessChance` | `0.60` |
| `sharedPowers` | `true` (off: the Formula only ever wakes a power nobody holds) |
| `sharedChance` | `0.35` |
| `tolerancePerAwakening` | `0.20` |
| `minimumChance` | `0.10` |
| `doseWaitDays` | `1.0` |
| `healerPrice` | `8` emeralds |
| `healerRestDays` | `3.0` |

Section `shanti`:

| Setting | Default |
| --- | --- |
| `enabled` | `true` (off: the vials still brew, and nobody catches anything) |
| `strainMinutes` | `3.0` |
| `silenceMinutes` | `8.0` |
| `lossMinutes` | `40.0` |
| `takesPowers` | `true` (off: the strain stops at silence and never takes a power) |
| `carrierMinutes` | `20.0` |
| `spreadChance` | `0.08` (per body nearby, every five seconds) |
| `immunityDays` | `1.0` |

## Admin

- The admin menu's player page shows a body's Formula history under **Body** (awakenings, a shared power, the wait
  left). **Reset Formula**, beside it, clears it: no tolerance, no wait, and the blood order starts
  again. Offline, it waits for their login; `/heroesevolved player <name> reset_formula` does the same, online or not.
- **Shanti: infect / worsen / cure**, there too, give a body the strain, move it on to its next stage
  (worsening the last stage takes the power, if the server allows that), or cure it with the cure's protection. Its
  stage shows on the player's Story line. Offline, each waits for their login; `/heroesevolved player <name>
  shanti_infect` (or `shanti_worsen`, `shanti_cure`) does the same.
- The creative tab has donated and forced variants of each sample, catalyst and vial, and the strain and its cure.

## Not yet included

Regenerate the items' icons with `py -3 tools/generate-item-icons.py`, the two machines with
`py -3 tools/generate-machines.py`, the effect textures with `py -3 tools/generate-formula-textures.py`, and the
machines' screens with `py -3 tools/generate-machine-screens.py`.
