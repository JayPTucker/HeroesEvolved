# The Eclipse

The Eclipse is how powers enter the world. It is a total solar eclipse that falls on every twentieth
Minecraft day (`eclipse.daysApart`, default 20: every six hours and forty minutes of play), with totality centred on noon. The first comes
the noon after the first night anyone spends out of the bunker. Now and then it isn't total but [a ring of fire](#a-ring-of-fire).

Sylar has been stealing its light for years and keeping it in the End Dragon's shape he wore. When he dies for the last
time, that light bursts inside the black hole he opens, and a sun beyond it flares: [solar-flare.md](solar-flare.md).
This world never gets the flare.

This page is the old world's. [The new world](the-new-world.md#the-eclipse-here) has a sun and an Eclipse of its own.

## Calendar and moon

**The first Eclipse follows the first night after the story.** The first time anyone climbs out of the
stasis bunker into the world (and earns "What happened...?"), the calendar is set so that the night
they spend outside is a starfall night and the world's first Eclipse, the one that always brings
Space-Time, comes at the noon after it. If they come out with less than a quarter of the night left
(or after dawn), a whole night still comes first: the Eclipse is the day after next. From then on an
Eclipse falls every twentieth day. Only the first player out sets it; nobody after moves it, and a world
that has already had an Eclipse keeps its calendar. With the bunker switched off, or until someone
comes out, Eclipse day is the twentieth day of the world (days 20, 40, 60..., counting the first day as
day 1).

**A world already under way** keeps the Eclipse it was waiting for: until December 2026 they came every tenth day, so in such a world the next
one still comes on the day its calendar says, and the ones after it are twenty days apart. The same goes for a server that changes
`eclipse.daysApart`. (The setting has a new name, so a config file from before, which said ten, doesn't hold on to it.)

A solar eclipse can only happen at a new moon, so the Overworld's lunar month is stretched to the
Eclipse interval. Eclipse day is always a new moon. The moon waxes afterwards, is full halfway between Eclipses, and wanes back to new. The moon
phase drives moon rendering, slime spawning and moon brightness exactly as in vanilla, so every
night between Eclipses shows its phase. Dimensions with a fixed time (the Nether, the End, the city)
are unchanged.

There is only ever one moon. While an Eclipse is under way the moon is the one in front of the sun,
so the usual moon opposite the sun is not drawn; an Eclipse started by hand in the evening no longer
shows a second, full moon rising in the east. The moon in front of the sun is only drawn there: the clock, the nights and
the moon's phases run on as they would without it.

The schedule follows the day clock, not a tick counter. Sleeping skips nights but not Eclipse days.
A server that starts mid-Eclipse joins it in progress, so the peak still lands at noon. Winding
time back with `/time set` lets an earlier Eclipse day fire again; a day never hosts two.
Skipping time forward past an Eclipse (`/time add 2d`, or `/time set` to a later day) never loses it or the powers it
hands out: the missed Eclipse comes at the next noon instead (today's, if its first contact is still ahead), and the
twenty-day cycle counts on from there. Before the story has set the first Eclipse, the story still sets it.
It never crosses the sun while the first of you falls into [the new world](the-new-world.md): an Eclipse due that day, or
already on its way, comes the day after instead, with the powers it hands out.

Starfall is not tied to the Eclipse: since December 2026 meteor showers come on rare random nights (see
[Starfall](volume-one/starfall.md)).

## The Eclipse Calendar

A page you hang on a wall to keep count. Craft it from **six paper round a clock, with an ink sac** at the foot
(paper along the top and both sides, the clock in the middle, the ink sac under it), and place it on the side of a
wall; it won't go on a floor or a ceiling, and it falls if its wall goes.

| | |
| --- | --- |
| Header | The day (**DAY 33**) and tonight's moon, as it will rise |
| Grid | This cycle's days, five to a row: the days gone crossed out in red, today ringed, and the last, the Eclipse's day, a black sun in a gold ring |
| Foot | How long until it: **IN 3 DAYS**, **TODAY · NOON** on Eclipse day, **ECLIPSE NOW** while it happens |
| Use it | Reads the same in words: "Day 33. The next Eclipse is day 40: in 7 days, at noon." |
| Comparator | 15 while an Eclipse is under way, 14 on its day, one less for each day before (so 5 nine days out, and nothing from two weeks out) |

It keeps the server's own calendar, so a skipped day or a moved Eclipse shows at once; Jade shows the countdown too.
If the next one is [a ring of fire](#a-ring-of-fire), its day's black sun is drawn with flames round it from the first day of the
cycle, and the words and Jade say so: twenty days to make glasses and set out Helixite.
A cycle longer than thirty days (a server setting) shows only the countdown.

## Phases

| Phase | Default length | What happens |
| --- | --- | --- |
| Approach | 3 min (`approachTicks`) | Nothing slides up to the sun: the moon's dark side can't be seen in a day sky, as in life. A bite is missing from the sun's western side, showing the very sky behind it, and it grows. Daylight barely changes until only a thin crescent is left; then the corona starts to show and the last of the light breaks into beads in the valleys along the moon's edge. |
| Totality | 3.5 min (`totalityTicks`) | One last bead blazes on the edge, a ring with a diamond on it, and goes out as the shadow sweeps over everyone outside. The sun's red skin shows for a few seconds. Then the corona streams out round a black moon, with pink flames standing on the sun's edge and the moon's own face just to be seen by the light of the ground. The stars come out, with the two brightest planets either side of the sun, and there is a sunset all the way round the horizon: lowest in the west as the shadow arrives, and brightest there as it goes. **Dormant powers are handed out, and every power is suppressed.** |
| Departure | 3 min (`departureTicks`) | The first bead blazes on the other side, daylight sweeps back, and the crescent grows into the whole sun as the moon leaves by the east. Powers work again. |

The sun and the moon are square, as the game's are, with the game's own moon for a face. Under a shader pack with a round
sun they are round, with hills and valleys along the moon's edge.

**Looking at it.** In the partial phases (Approach and Departure), staring at the sun for more than
a second and a half burns a spot in your eyes: blind a few seconds and reeling. **Eclipse Glasses** (worn on the head)
let you watch the whole thing; totality itself is safe to look at, and [a ring of fire](#a-ring-of-fire) never is. It counts wherever you can see
the sun from: under a tree, through a window or out of a doorway. A wall, a roof or the leaves right across it are in the way, and in
heavy rain there is no sun to see. (Until December 2026 it asked for open sky straight overhead, and for the sun where the plain game puts it: a
shader pack that tilts the sun's path draws it as much as forty degrees from there at noon, so looking straight at it did nothing.)

**Charging Helixite.** A Block of Helixite under open sky within 32 blocks of a player soaks the corona through
totality, under a column of light, and after 30 seconds of it becomes **Eclipsed Helixite**, the only way to make it
(what Corona Cells and Overcharged Coils are made from; see [helixite.md](helixite.md)). The Company watches the sky:
each block that turns near you draws a little of its attention.

The shadow works through the lightmap: anything lit by the sky darkens, while torch-lit
interiors keep their light. Players with open sky above them also get a screen-space shadow
whose edge visibly sweeps across the view as totality arrives and leaves. Fog dims with the sky
so the horizon does not glow of itself: what light there is comes from past the shadow's edge.
Under a shader pack, whose own sunlight knows nothing of an Eclipse, the land and the sky are darkened with it all the same. Rain hides the moon along with the sun, as vanilla hides the sun.

## A ring of fire

The moon isn't always the same distance off. Now and then it is too far away to cover the sun, and what is left of the sun burns all
the way round it: a **ring of fire**. It comes on the Eclipse's own day, in place of the usual one. **A world's third Eclipse is its first, and
every fifth after that** (`eclipse.ringEvery`, default 5: about every hundred days; 0 for never). Each world keeps its own count, and an
Eclipse an admin starts by hand isn't counted.

| | |
| --- | --- |
| **How you know** | The [Eclipse Calendar](#the-eclipse-calendar) draws its day burning. On the day, the first line in chat says the moon looks small |
| **The sky** | The bite grows as always, but its horns run on round the moon until they meet. Then the ring catches: white-hot against a black moon, gold at its rim, with flames running up off it. It never goes dark. The light is a dull evening's for as long as it is up, and there are no stars, no corona and no sunset round the horizon |
| **How long** | As long as totality would be (3.5 min), with the same three minutes before and after |
| **Powers** | **Nothing falls silent.** No bells, nothing out of the ground, and the Company stays home |
| **Its strength** | Everyone out under it is **Ringlit**, power or no power: everything they hit is hit **20% harder**, they run **10% faster**, and their powers **cost, drain and wait a quarter less**. A ring of light runs in and closes on you as you step out into it. It lasts ten seconds after you leave the light, so a doorway doesn't put it out. It doesn't add to an [amplifier](power-amplification.md)'s boost: the stronger counts |
| **What it leaves** | A Block of Helixite that would become Eclipsed Helixite becomes **Ringfire Helixite** instead: two Eclipsed Helixite, or a **Ringfire Core** for the Eclipse Chestplate ([helixite.md](helixite.md)). Worn Eclipse armour charges as at totality |
| **A new power** | Handed out as at totality, with the same chances: "Something in your blood answers the fire" |
| **Looking at it** | It burns bare eyes **from first to last**, the ring too. Keep the glasses on |

## Who gets a power

The first power a world ever sees is always **Space-Time Manipulation**. At the first totality
with anyone online (strictly: while no power in the world has an owner yet, so a power an admin grants earlier
takes its place), one online player
without a power is chosen at random and given Space-Time, dormant, with no chance roll. If nobody
is online, the first player to join during that totality is the one. Like any first Space-Time
unlock, its awakening later brings the Odessa vision.

After that, every power is random. At the start of totality every online player without a power
gets one roll (`dormantAbilityChance`, default 40%) for a random unclaimed power, and the first
power's owner never rolls again because they already have one. A player who joins during totality
rolls on login. Each Eclipse allows one roll per player, even across reconnects. Each power still
has exactly one owner. None of 2.0's new powers can come from this Eclipse, and the new world's gives only those
([the-new-world.md](the-new-world.md#a-new-power)). The chosen are told only that "something in your blood answers the dark."
Their advancement gives nothing away either: **Feels different…** ("Your body tingles from the
inside… Strange."), a plain hidden advancement with a glowstone-dust icon that only they see. It is
never announced in chat, so nobody else learns who was chosen, and nothing in it names the power.

## Danger: when a dormant power wakes

A dormant power does not wake on its own. It waits for someone to be in real danger: its owner,
or an ally near them. Losing a fight and a blast about to go off wake every power; a deadly fall,
lava or fire, and drowning wake only the powers that can do something about them; and Space-Time
answers anyone under two hearts who is still being hurt, by stopping time. The full table, and
what each power does about each danger, is in [power-intros.md](power-intros.md).

- **The owner:** in a fight (hit by, or hitting, a living attacker within the last
  `awakening.combatWindowSeconds`, default 10) **and** below `awakening.healthThreshold` (default
  4 health, two hearts).
- **An ally:** a friendly player (a teammate, or any player while PvP is off) or the owner's own
  pet, within the power's reach (48 blocks for Superspeed, 64 for Flight, 20 for Space-Time, 24 for
  the rest), in a fight and below the same threshold (pets: 40% of their health if that is lower).
  The nearest one in danger is answered.
- **Flight needs open sky.** It only wakes when its owner has no solid block overhead (leaves don't
  count) and the one in danger is out in the open too. Down in a cave, the owner feels it strain toward
  the sky and nothing happens.

The rest:

- As a fight drags a dormant owner's health down, a heartbeat starts and quickens.
- A blow in a fight that would take the owner or an answered ally below the threshold wakes the
  power before it lands, and is capped so it cannot kill, even through absorption hearts.
- The owner and the one in danger (the intro's ward) are shielded until the power's intro takes over,
  and the intro shields them for its whole length.
- Every intro release grants the owner and the ward a second wind (at least 40% health, Resistance II
  for six seconds) and then saves the ward its own way: a speedster fetches them to its side (or, alone,
  cuts down what was attacking), a flyer carries them into the sky. See `power-intros.md`.
- Low health from something no power can help with (starving, a cactus) wakes only Space-Time, which stops time for anyone under two hearts who is still being hurt. The void and `/kill` wake nothing.
- Nothing wakes during totality.

The Formula and admin awakenings skip the adrenaline requirement.

## The blackout

Totality is the one fight a hero has without their power. Powers go silent only in the Overworld, under the black
sun: in the Nether, the End (its fight included), the past and other places away from the sun they keep working. While
the sun is gone:

- **The bells ring** in every village within 128 blocks of a player, and its people go inside; someone by each bell
  shouts "The sun's gone! Everyone inside!", and chat says: "Bells are ringing. Something is moving out in the dark: get
  under a roof, or stand together." The bells ring again before each wave.
- **Things climb out of the ground.** Ten seconds after the sun goes, and every thirty seconds after that, the ground
  cracks open 14 to 24 blocks from everyone **out under the sky**: a pool of ink spreads, slate shards lever up round its
  rim and violet light runs down the cracks for **two seconds**, then a zombie, husk, skeleton, spider or (now and then) a
  creeper pulls itself out and comes for them. Anyone with a roof over their head is left alone.

  | Difficulty | Each wave, for each player outside |
  | --- | --- |
  | Peaceful | nothing |
  | Easy | 1, one more every third wave |
  | Normal | 2, one more every third wave |
  | Hard | 3, one more every third wave |

  Never more than 8 within 48 blocks of anyone at once (counting cracks still opening), so friends who stand together
  share those 8 between them instead of each drawing their own. None while `doMobSpawning` is off.
- **Nothing undead burns.** With no sun, zombies and skeletons walk at noon, the dark's and the world's alike.
- **The Company comes in the dark.** A Hunted player near home can be raided at totality as at night, when their power
  is silent too. That raid ends when the light comes back ("The sun comes back round the moon. The agents pull back from
  the light and are gone.").
- **When the light comes back** (Departure, or the Eclipse stopped), the dead the dark brought catch fire and the rest sink
  back into the ground they came from. **Every power returns at once:** a diamond of light flares at the chest of
  everyone who has one, a ring of light runs out along the ground from them, and their stamina bar is full.

## A villager's meltdown

Rarely, an Eclipse also wakes a power in a villager. As it leaves, there is a 20% chance
(`villagerMeltdownChance`) that a villager near a player starts to glow 20 to 80 seconds after the sun returns. A
minute later he goes off like a radioactive player's Critical Mass, unless players stop him or get his village out.
His village calls for help on 101.10 FM. See [The emergency band](emergency-band.md).

## Commands

```text
/heroesevolved eclipse start      # full Eclipse from first contact
/heroesevolved eclipse totality   # skip straight to totality
/heroesevolved eclipse ring       # skip straight to a ring of fire
/heroesevolved eclipse ring next|notnext    # the calendar's next one is a ring of fire, or is not
/heroesevolved eclipse stop
/heroesevolved eclipse status     # current phase and time left, or the next Eclipse day
/heroesevolved eclipse meltdown [seconds]   # the nearest grown villager starts to glow
/heroesevolved eclipse blackout             # a blackout wave comes for you now, totality or not
/heroesevolved eclipse blackout stop        # call this totality's blackout off; the dark's things go
/heroesevolved newworld eclipse start|totality|ring|stop|tomorrow|status   # the new world's own (ring next too)
```

The [admin menu](admin-menu.md)'s World page has **Eclipse**, with First contact (a full Eclipse), Totality, Ring of fire, Make the next one a ring of fire and Cancel event.
Its **Blackout (totality)** row shows the wave, how many of the dark's things are about and how many are climbing out,
and has Send a wave (to the selected player), Ring the bells, Light returns and Cancel event. A manual Eclipse started at
night still runs, but the sun, and the moon in front of it, are below the horizon.
