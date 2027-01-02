# The Eclipse

Every twentieth Minecraft day (`eclipse.daysApart`, default 20: every six hours and forty minutes of play) the moon covers the
[new world](the-new-world.md#the-eclipse-here)'s sun, with totality centred on noon. The first comes at noon two days after the
first of you lands. It gives a power to whoever still has none, silences everyone's while it is dark, and turns Helixite left out
under it into something better. Now and then it isn't total but [a ring of fire](#a-ring-of-fire).

The Overworld of an older world had one too. It was how [Volume One](volume-one/README.md)'s powers came, and it no longer comes
by itself; what it brought with it is in [meltdowns-and-the-blackout.md](volume-one/meltdowns-and-the-blackout.md).

## Calendar and moon

A solar eclipse can only happen at a new moon, so the lunar month is stretched to the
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
twenty-day cycle counts on from there.
It never crosses the sun while the first of you falls: one due that day comes the day after instead.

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
(what Corona Cells and Overcharged Coils are made from; see [helixite.md](helixite.md)).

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
| **Powers** | **Nothing falls silent** |
| **Its strength** | Everyone out under it is **Ringlit**, power or no power: everything they hit is hit **20% harder**, they run **10% faster**, and their powers **cost, drain and wait a quarter less**. A ring of light runs in and closes on you as you step out into it. It lasts ten seconds after you leave the light, so a doorway doesn't put it out. It doesn't add to an [amplifier](power-amplification.md)'s boost: the stronger counts |
| **What it leaves** | A Block of Helixite that would become Eclipsed Helixite becomes **Ringfire Helixite** instead: two Eclipsed Helixite, or a **Ringfire Core** for the Eclipse Chestplate ([helixite.md](helixite.md)). Worn Eclipse armour charges as at totality |
| **A new power** | Handed out as at totality, with the same chances: "Something in your blood answers the fire" |
| **Looking at it** | It burns bare eyes **from first to last**, the ring too. Keep the glasses on |

## Who gets a power

Whoever fell into the new world is owed a power already ([A new power](the-new-world.md#a-new-power)). The Eclipse is for anybody
who still has none: at totality each of them is given one of the ten new powers, without fail, asleep. So is whoever comes in while the
sun is still dark. They are told only that "something in your blood answers the dark." Their advancement gives nothing away
either: **Feels different…** ("Your body tingles from the inside… Strange."), which only they see. It is never announced in chat.

## Danger: when a dormant power wakes

A dormant power does not wake on its own. It waits for someone to be in real danger: its owner,
or an ally near them. Losing a fight and a blast about to go off wake every power; a deadly fall,
lava or fire, and drowning wake only the powers that can do something about them. The full table, and
what each power does about each danger, is in [power-intros.md](power-intros.md).

- **The owner:** in a fight (hit by, or hitting, a living attacker within the last
  `awakening.combatWindowSeconds`, default 10) **and** below `awakening.healthThreshold` (default
  4 health, two hearts).
- **An ally:** a friendly player (a teammate, or any player while PvP is off) or the owner's own
  pet, within the power's reach (24 blocks for most), in a fight and below the same threshold (pets: 40% of their health if that is lower).
  The nearest one in danger is answered.

The rest:

- As a fight drags a dormant owner's health down, a heartbeat starts and quickens.
- A blow in a fight that would take the owner or an answered ally below the threshold wakes the
  power before it lands, and is capped so it cannot kill, even through absorption hearts.
- The owner and the one in danger (the intro's ward) are shielded until the power's intro takes over,
  and the intro shields them for its whole length.
- Every intro release grants the owner and the ward a second wind (at least 40% health, Resistance II
  for six seconds) and then saves the ward its own way. See [power-intros.md](power-intros.md).
- Starving, a cactus, the void and `/kill` wake nothing.
- Nothing wakes during totality.

Admin awakenings skip the adrenaline requirement.

## Commands

```text
/heroesevolved newworld eclipse start|totality|ring|stop|tomorrow|status   # the new world's (ring next: the calendar's next one)
/heroesevolved eclipse start|totality|ring|stop|status                     # the same in the Overworld
```

The [admin menu](admin-menu.md)'s World page has **Eclipse: new world**, with First contact (a full Eclipse), Totality, the next one at
noon tomorrow, Ring of fire, Make the next one a ring of fire and Cancel event. One started at night still runs, but the sun, and the
moon in front of it, are below the horizon.
