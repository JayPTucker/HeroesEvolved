# Time Manipulation introduction

**Asleep since January 2027.** This belongs to [Volume One](volume-one/README.md): its code is kept and tested, switched off
(`story/VolumeOne`), and nobody meets it in a normal game until Volume One is made again. What follows is how it plays when awake.

The first unlocked Time Manipulation assignment queues a one-time vision of
Odessa on the Last Day, at 6:14 PM, which in this world happened 103 years before [The Last Signal](volume-one/the-bunker.md)
(and is the evening new players live as [the Last Day](volume-one/the-last-day.md)).
The HUD reads PAST · ODESSA, THE LAST DAY for everyone there. Natural awakening,
`/heroes` grants, and admin replacements all enter through `PlayerAbilityService`.
Dormant assignment alone does not trigger it. An existing unlocked time user who
has never seen this introduction gets it on their next login. The seen flag
survives logout, death, and power replacement.

At acquisition, the server captures other players in the same dimension whose
feet are within a spherical ten-block radius (inclusive). Then the new traveller
**gathers everyone else online** (`time/intro/TimeGather`): every second and a
half they fold space to the next player, nearest first and one world at a time,
with a blink and a resonating chime at both ends and a violet flash for whoever is
taken. Everyone already gathered folds along, and the newcomer is taken by the
wrist. Players in story dimensions, arenas, a vision or an avenue run are left
where they are. When nobody is left, the whole group travels to
`heroesevolved:time_fracture`. If the traveller leaves or dies mid-gather, everyone
taken goes back where they were. **When the vision ends, everyone lands together
beside the traveller**, in a ring of open standing places around where they were
when the power woke. Each visitor still keeps their own saved dimension, position,
yaw, and pitch as a recovery ticket (for a gathered player, the place they were
taken from), used if they log out or the server stops mid-vision. Companions without Time Manipulation
remain eligible for their own introduction if they later acquire the power.

## The vision

The vision is played, not watched (December 2026). It has two acts and an ending, and everyone the traveller brought
goes through it together. Follow the gold » lines in chat; when a gold prompt shows under your crosshair, press the
**Combo key** (C by default).

### Act one: the moment before the sword

| What you see | What you do |
| --- | --- |
| You arrive up the avenue, south of the market, and time is already stopped: the end of the Last Day, held. Peter has hold of Ted's blast a few blocks off the ground, the breach open behind him, and Sylar has just stepped out of nowhere at his back, Hiro's sword drawn back for the thrust. Nothing moves; a low ring hangs in the air. Chat: *This already happened.* and » *Walk up to Sylar.* | Walk up the avenue. |
| From ten blocks off, the world starts to swim: the nearer Sylar you come, the more it blurs, worst at arm's length. Within ten blocks Sylar glints gold, the way a combo's foe does. | Keep going. |
| At his elbow, facing the sword: **[C] Grab the sword**. | Press the Combo key. |
| A cutscene: you and everyone you brought close round Sylar's sword hand, reaching for it, filmed from beside his arm as your hands close on the grip. At the touch there is a flash, the held moment spins backwards (the film runs back toward Peter taking hold of the blast), and your view rolls twice round and swims. | Watch. |

### Act two: Ted's side

| What you see | What you do |
| --- | --- |
| Thrown back to minutes before the light: up the avenue north of Kirby Plaza, facing south toward Ted Sprague, glowing steady in the plaza. Chat: *Minutes earlier.* and » *Approach the glowing man.* Peter and Sylar fight high over the avenue; Peter throws Sylar into a tower and lands beside Ted. The people of Odessa are on the streets north of the plaza, going about their evening. | Walk down to the plaza. |
| Within eight blocks of Peter, he talks to you in the dialogue box: *"Get back! Get away from him, he's going to blow!"* then *"Wait... who are you?"* (together, whoever came up first leads the conversation and picks the replies; if the leader leaves, it ends for everyone, and Peter or Ted talks again to whoever comes up after a few seconds) | Reply: *"Did you save the guy down the street yet?"* |
| Peter is lost: *"What? What guy?"* | Reply: *"The man pinned under the rubble by the market. Go save him. I'll take care of Ted."* |
| *"...Okay. Okay! Keep him talking. I'll be right back!"* He flies off south toward the market (this is the man he saves on the Last Day). The sirens start and the street runs. | |
| Once he's gone, a thought of your own: *There's got to be a way to fix all of this.* Ted talks to you as best he can, holding it in: he asks whether you have abilities. | Reply: *"Time travel. Or... something like that."* |
| *"Then you can move people... You should be able to teleport me..."* He glints gold, and » *Press C to reach for Ted.* Within seven blocks, facing him: **[C] Reach for Ted**. | Press the Combo key. |
| Your hand goes out into his light and burns before it is halfway there (filmed over your shoulder): flames on your palm, the edges of your sight burning orange, three burns of a heart and a half each (never below three hearts), and you're thrown back a step. You can't get close enough to even try. | Watch. |
| Ted: *"It's no use... RUN!"* then *"Get as far from here as you can... and find Hiro Nakamura..."* *"...if he isn't already dead."* (these go on by themselves) | |
| He can't hold it. A ring of heat bursts out of him across the plaza and throws everyone back off their feet; a second and a half later, **6:14**: the flash. | |

If nobody reaches for Ted within a minute and a half, his last words come anyway. If nobody grabs the sword within four
minutes, the first visitor takes hold of it.

### The ending

| What you see | What you do |
| --- | --- |
| The fireball swells and the wall of dust comes, and a few blocks before it reaches the nearest of you, **time stops**: *Time stops.* Everything holds for two and a half seconds; the clock of your power snaps open under whoever has it. | |
| Then it all runs back, all the way to your arrival: the wave goes home, the fireball shrinks into the man, and everyone round you runs backwards along the very paths they took, violet trails behind them. So do Peter, Sylar and Ted, and so do **ghosts of you and the other players** (your own skin and gear), walking backwards through everything you did since arriving. The longer the act ran, the faster it runs back (five to eleven seconds). | Watch. |
| It holds at the very beginning: *Before any of it.* Ted standing in the plaza, barely glowing, and **Sylar beside him, his hand on Ted's shoulder**. A thought: *Sylar. His hand on Ted's shoulder... He brought him here. He started all of this.* » *Go after Sylar.* | Walk toward him. |
| Within twelve blocks of him (or after 25 seconds), time comes back: Sylar turns, and his telekinesis throws all of you back. | |
| Then you are home: everyone lands together beside the traveller, where they were when the power woke. Chat: *You were there.* | |

You can't be hurt in the vision except by reaching into Ted's light, and that never takes you below three hearts.
Powers, mining, placement, item use and trading are blocked. In act one you can walk the avenue round the breach (no
further north than Sylar's back); in act two the streets round the plaza, never nearer Ted than his heat allows.

The model of the blast is shared: `IntroBlast` gives the front's radius at any
moment, the server decides from it when time stops for each visitor, and the
client draws the wall exactly there. The destruction happens on each viewer's
own client only. The server's city is never touched, so there is nothing to
rebuild afterwards. Every
destroyed block is logged with the moment it broke, which is how the rewind
puts them back. The flight of each piece of debris is a closed formula of time,
so it plays backwards without being simulated twice.

The cloud and the wall are real geometry, not sprites: lumpy spheres whose
bumps are baked once per variant, shaded per vertex by the sun, the sky and
their own heat, with the same distance haze as the city. They are drawn
independently of the player's particle settings and entity distance.

Visitors can walk, look and climb. Damage, death, powers, mining, placement,
item use, and trading are blocked during the visit. Active flight, carried
entities, time fields and telekinesis are stopped on entry. The scene
does not change inventories or game modes.

## The city

`FractureCity` draws Odessa from `CityPlan`: 256 by 256 blocks (sixteen chunks
across), eight by eight city blocks of 32 on a grid of eight-wide roads. The
avenue runs north-south along x 0..7 and ends in a T in front of Primatech
Paper at the south edge. Parked cars and other street furniture leave the avenue clear.

- **Districts.** Odessa is built like a slice of Manhattan. The skyline peaks
  in the middle of town, where two great towers stand either side of the
  avenue: the Odessa State Building (limestone piers, three setbacks, a lit deco
  crown and a mooring mast, past y 240) and the Bishop Building (white brick,
  a crown of steel arches over lit sunbursts, and a needle). Round them stand
  bronze glass slabs over plazas, deco setback towers with spires, gothic towers
  under copper roofs, and towers with lower annexes. Kirby Plaza, where the light
  falls, sits in the downtown cluster at the north end of the avenue, ringed by
  dark glass offices. Pre-war apartment blocks with water tanks and midtown
  offices and hotels step down to the edges, where each residential street is a
  row of narrow buildings of their own widths and heights: brownstones with
  stoops, brick walk-ups with shops and fire escapes, now and then a tenement.
- **Buildings have depth.** Windows are set a block back between piers two
  blocks deep, with a stone sill (an upside-down stair) below and a lintel above;
  glass towers have curtain walls flush between mullions. Behind every window is
  a room three blocks deep with its own ceiling light where the lights are on.
  Brick and brownstone buildings carry a dark cornice over the sidewalk, and many
  brick walk-ups have iron fire escapes. Brick ones have shops with striped
  awnings hung from the fascia, display shelves, named signs and doors, and water
  towers and stair huts on their roofs. Brownstones have stoops with solid cheeks
  and iron rails. Towers have lobbies with glass doors under a canopy. About a
  third of the windows are lit.
- **Nothing hangs in the air.** Every awning, cornice, canopy, stoop and fire
  escape hangs from its own wall, and only over the sidewalk. Every door opens
  onto floor on both sides. `CityAudit` checks the whole city and its outskirts
  block by block, and a game test fails if anything floats.
- **No monsters.** Nothing hostile spawns in Odessa on its own, however dark a
  room is: it is a memory of one evening, not a place monsters live.
- **Streets.** Raised sidewalks behind a curb, double yellow lines, stop lines
  and crosswalks, tall lamp posts leaning lanterns over the road, traffic signals
  with street names on every corner, manholes, street trees in fenced pits,
  hydrants, benches and bins, open-backed bus shelters on the avenue, and parked
  cars on the side streets.
- **Landmarks.** City hall faces the avenue with a colonnade and a clock tower
  stopped at 6:14. **Kirby Plaza** is dark granite ruled in pale lines, with a
  great red sculpture of two stepped ribbons crossing on a black plinth near the
  avenue (behind Ted as you look up the avenue at him), hedged planters and
  uplights. **Odessa Square**, a block south-east of the great towers, is red
  steps facing up the avenue and a building wrapped in lit, lettered billboards
  and a news ticker, with a subway entrance in its paving. **The Commons** fill
  the north-west corner: a pond with a stone bridge, a wooded ramble, a great
  lawn with a bandshell, and a mall between rows of trees. There is a church with
  a steeple, a parking lot, a construction site whose tower crane stands over the
  skyline, and Primatech Paper closing the avenue. Half the parked cars are
  yellow cabs, and slab towers have plazas with planters and subway entrances. The
  church has pews, an altar and chained lanterns; city hall's doors open onto a
  landing with steps down to its hall.
- **Outskirts.** A ring 96 blocks deep surrounds the city on the same grid:
  suburbs of ranch houses with yards, driveways and cars; a gas station, motel,
  diner and strip mall on the roads in; then oil country (pumpjacks, tank
  batteries, a barn and windmill, the Odessa water tower, a freight train by a
  grain elevator); then prairie along highways with power lines. Beyond the
  ring the dimension's own ground is grass.

The city is built while the server runs, a chunk at a time, never more than
about twelve milliseconds a tick, and reused afterwards. The city's own chunks
come first (scenes may start once they stand); the outskirts follow, nearest
first, and the build carries on after a restart from where it stopped. Its version is saved
with it: a city from an older version is rebuilt over, column by column, the
first time the server starts. Any rectangle can be put back exactly as the plan
draws it (`FractureCity.rebuild`). Requests wait for construction to finish, and simultaneous groups queue
one scene at a time.

The client caps effective rendering at twelve chunks only while in this
dimension. Lower graphics settings are respected and saved preferences are
never changed. Warm dusk haze hides the horizon; after the flash it turns
white, then burning orange, and closes in as the dust comes. World rules stay
unchanged.

## Leaving

Return tickets are serialized and saved before crossing dimensions. Logout
returns a visitor immediately; login recovers an interrupted ticket after a
crash; a normal server shutdown returns the remaining group. The crowd and
scene chunk tickets are removed on completion, and startup releases any city
chunk tickets left by an interrupted server. Sound and client scene state clear
on exit or disconnect. On a completed return home the owner gets the second
wind, and nearby monsters lose their target.

## Verification

With JDK 21, run:

```text
./gradlew.bat build
./gradlew.bat runGameTestServer --init-script tools/rewind-gametest.init.gradle
./gradlew.bat runClient --init-script tools/time-intro-preview.init.gradle
./gradlew.bat runClient --init-script tools/time-city-preview.init.gradle
```

`TimeIntroGameTests` drives the whole vision as players would: the actual dimension, waiting for the city, the
ten-block audience boundary, arriving in sight of the held moment, the sword refused from up the avenue and taken at
Sylar's elbow, everyone gathered round it, the throw back to Ted's side with Peter and Sylar in the sky, the crowd, Peter
landing and the conversation that sends him off, Ted's plea, the burning reach (it hurts, never past a few hearts),
time stopping before the blast reaches anyone, the beginning with Sylar's hand on Ted, the push, power and damage
protection, serialized recovery tickets, logout and reconnect recovery, complete return to each visitor's own position
and orientation, one-time eligibility, crowd cleanup and chunk-ticket release. Its geometry test checks the blur starts
ten blocks from Sylar, the walks reach the sword and Ted, and the city's details. The test-only flat world preset
includes the city because Minecraft's GameTest server normally omits custom dimensions; it is not shipped in the
production jar.

The intro preview plays the whole vision in a fresh world as a player would (walking up, pressing the key, answering
Peter and Ted) and photographs it beat by beat into `build/time-intro-preview/screenshots/`; the city preview
photographs the city from the street and the air into
`build/time-city-preview/screenshots/`.

## Sound

The sirens are made live on the client (`CitySiren`), the way a mechanical siren
makes its sound: a rotor whose speed is its pitch, its motor switched on and off
for the wail, a horn turning on its mast, distance, wind, and the echoes of the
streets. Each siren plays once as the crowd starts running.

The panic is two layers (`PanicSounds`). All around, the crowd: overlapping
pieces of the CC0 crowd recording, each at its own pitch, distance and direction.
Close by, single voices riding the people running past, three at most, each
screaming two to four times with breaths between and a little Doppler as they go.
Each voice is one performer from clean CC0 recordings, cut by
`tools/prepare-screams.py` into `assets/heroesevolved/audio/panic/`, so a
runner keeps one voice. Minecraft
only streams about eight sounds at once, so at the flash only the nearest voice
goes on, leaving room for the blast. See
`assets/heroesevolved/sounds/intro/credits.txt` and
`assets/heroesevolved/audio/panic/credits.txt` for the recordings. The hum, the
roar of the wave, breaking glass and the sound of time stopping are vanilla
sounds.
