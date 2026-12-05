# The Eclipse

The Eclipse is how powers enter the world. It is a total solar eclipse that falls on every tenth
Minecraft day (`eclipse.intervalDays`, default 10), with totality centred on noon.

## Calendar and moon

A solar eclipse can only happen at a new moon, so the Overworld's lunar month is stretched to the
Eclipse interval. Eclipse day (days 10, 20, 30... counting the first day as day 1) is always a new
moon. The moon waxes afterwards, is full halfway between Eclipses, and wanes back to new. The moon
phase drives moon rendering, slime spawning and moon brightness exactly as in vanilla, so every
night between Eclipses shows its phase. Dimensions with a fixed time (the Nether, the End, the city)
are unchanged.

There is only ever one moon. While an Eclipse is under way the moon is the one in front of the sun,
so the usual moon opposite the sun is not drawn; an Eclipse started by hand in the evening no longer
shows a second, full moon rising in the east.

The schedule follows the day clock, not a tick counter. Sleeping skips nights but not Eclipse days.
A server that starts mid-Eclipse joins it in progress, so the peak still lands at noon. Winding
time back with `/time set` lets an earlier Eclipse day fire again; a day never hosts two.

The night before each Eclipse day is a **starfall night**: meteors fall, some near players, leaving Helixite
Meteorite in their craters, and now and then a great one comes down on a village (see [Starfall](meteor-shower.md)).

## Phases

| Phase | Default length | What happens |
| --- | --- | --- |
| Approach | 3 min (`approachTicks`) | A dark square moon slides steadily onto the square sun, darkening to the title screen's blue-black as it covers it. Daylight barely changes until the last sliver; then a pale rim and a soft corona appear, and the last light blazes on the moon's upper corner as a warm bead with a long level streak. |
| Totality | 3.5 min (`totalityTicks`) | The umbra sweeps over everyone outside, the sky goes near-night and the stars come out. The black square looks as it does on the title screen: a thin pale rim, warm on the side the light left, a soft blue-white corona and faint green and violet light around it, and a held glow on the hot corner that moves to the opposite corner, where the sun will return. **Dormant powers are handed out, and every power is suppressed.** |
| Departure | 3 min (`departureTicks`) | The first light flares on the moon's lower corner, the moon slides off the other side and daylight returns. Powers work again. |

The shadow works through the lightmap: anything lit by the sky darkens, while torch-lit
interiors keep their light. Players with open sky above them also get a screen-space shadow
whose edge visibly sweeps across the view as totality arrives and leaves. Fog dims with the sky
so the horizon does not glow. Rain hides the moon along with the sun, as vanilla hides the sun.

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
has exactly one owner. The chosen are told only that "something in your blood answers the dark."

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

## A villager's meltdown

Rarely, an Eclipse also wakes a power in a villager. As it leaves, there is a 20% chance
(`villagerMeltdownChance`) that a villager near a player starts to glow 20 to 80 seconds after the sun returns. A
minute later he goes off like a radioactive player's Critical Mass, unless players stop him or get his village out.
His village calls for help on 101.10 FM. See [The emergency band](emergency-band.md).

## Commands

```text
/heroesevolved eclipse start      # full Eclipse from first contact
/heroesevolved eclipse totality   # skip straight to totality
/heroesevolved eclipse stop
/heroesevolved eclipse status     # current phase and time left, or the next Eclipse day
/heroesevolved eclipse meltdown [seconds]   # the nearest grown villager starts to glow
```

The [admin menu](admin-menu.md)'s World & Events tab has Start, Totality and Stop buttons; Start begins a full Eclipse. A manual Eclipse started at
night still runs, but the sun, and the moon in front of it, are below the horizon.
