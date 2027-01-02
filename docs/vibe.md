# Vibe

One of the old world's powers ([1.0-powers.md](1.0-powers.md)): nobody has it or draws it in the new world, and it climbs to
Level 20. Remade in December 2026 from [this design](vibe-rework.md). See
[ranged attack distances](projectile-ranges.md) for how far things reach, and [stamina-balance.md](stamina-balance.md) for what
every move costs.

## The idea: match the beat, and it opens

Everything shakes a little, each thing at a beat of its own, and you can feel it through your palm. Hit a thing in time, three
times, and it opens: a guard, a doorway, a place that shows you what happened there.

1. **Feel.** The first touch finds a foe's beat. From then on a **ring** closes on it, over and over: once a second for something
   your size, quicker for small things, slower for big ones.
2. **Match.** As the ring reaches the body it turns apricot. *That's when to hit it.* The first blow in time makes it shake, and the
   second staggers it.
3. **Open.** The third opens it. For 4 seconds it's out of step with the world: it takes half as much again, its blows come late,
   and your next move sends it through a door.

- **Out of time costs nothing.** The blow still lands and still hurts. It just doesn't count.
- **Or hold.** A held blast finds the beat by itself by its third ring. It's slower, and it's certain.
- **Things fall into step.** Shake two foes within 4 blocks of each other and they share one beat. One blow in time counts on both.
- **You see a ring closing on you too.** Dodge exactly as it lands and you've shaken it off.
- **A boss** takes six to open, for 2 seconds, its beat changes when the boss does, and no door will hold it.
- **You're judged by the ring you saw,** not by when the server heard. The moment is a quarter of a second either side; Settings
  can widen it, draw the ring larger, or add a tick to hear.

**Three colours** always mean the same thing. **Cobalt** is a beat you've found. **Pale aqua** is shaking: the nearer to opening, the
paler. **Apricot** is now.

## Bands, and Feedback

Each blow in time puts a **band** of humming light round your forearms: three at Level 1, five at 10 and seven at 20. They throw
your rings farther and open your doors faster and wider. Six seconds without a blow in time and they slip off, one by one. They
are also the ring under your ability keys, at the top left.

With every band on, match one more and the air starts to howl. Press Vibe Blast and Breach together for **Feedback**: for 8 seconds
everything within 16 blocks keeps *your* beat, every blow is in time, and every door opens at once and costs nothing. The price is
silence. Every door you have slams, and you are **Out of Tune**: no beat, no doors, no sound at all, for 2 seconds and one more for
each you stayed past 8. A friend who lands a blow beside you brings you back.

## The five core moves

Each changes with how you press it: a tap, a hold, in the air, sprinting, sneaking, or right after a dodge.

| Level | Move | Tap | Hold | In the air | Sprinting | Sneaking | After a dodge |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | **Vibe Blast** | One ring off your palm, out to 24 blocks. In time, it throws them | A steady blast that finds the beat by its third ring | Straight down. You go up, and everyone under you is shaken | A ring bursts ahead of your shoulder, and doors and gates fly open | Both palms, low and wide: everyone within 6 blocks falls into one beat | Point blank, and always in time |
| 1 | **Breach** | A marker where you look, for 15 seconds | The door opens: to your marker, your pick on the wheel, or where you look | It opens under your feet and saves you ([Falling](#falling)) | It opens ahead of you. Run straight through | The wheel of saved places, from Level 3 | **It opens under the blow.** Their own fist comes out behind their head |
| 3 | **Read the Vibe** | A hand on a place or a person, and you see what happened there | Eyes shut: every beat within 32 blocks shows through the walls | You see where doors have been opened here in the last 3 days. Hold Breach while you look at one to open it again | Brush past a foe and you have its beat, and your first hit counts as two | Follow something of another player's back to them | Their next blow hangs in the air before they throw it |
| 6 | **Breach Guard** | A round door in front of you eats arrows and bullets, and you have the beat of whoever fired. Press again and it all comes back out | Kept up while you walk, as wide as a doorway | Under you: fall in, and step out standing | Run behind it. Whoever it meets comes out behind you | Left standing for 6 seconds in front of a friend | Whatever they just threw comes out behind them |
| 10 | **Rift Fall** | A door in the sky, and one under every foe in the ring you mark. When it fills, they drop through and slam down. Anyone already open falls twice | The floor stays open for 5 seconds, and whatever walks in goes | You go through as well, and come down on top of them | A door under each foe you run past | Turned over: the ground throws them up out of it | Only the attacker, dropped on its own friends |

A boss, and anything too big, takes Rift Fall's slam where it stands. **Their own fist** works on players where PvP is on.

## Opening a breach

An open breach hums: a low, crackling drone comes from each mouth while it stays open, heard about 16 blocks off, and
fades as the tear shuts.

A breach from the Breach key is channelled, the way it looks on the show. Hold the key for a quarter of a second and
your arm locks out toward where you look: a blue blast hums from your palm and, a couple of steps ahead, a tear
opens from a point into a full iris. Its rim is a standing wave: six lobes breathing in and out between still points
of light, climbing from three as it opens. It opens faster with every Power Level:

| Power Level | How it opens | Time to open |
| --- | --- | --- |
| 1 to 5 | The blast from your palm | 30 ticks (1.5 s) at Level 1, three fewer each Level, 18 at Level 5 |
| 6 to 9 | The blast from your palm | One fewer each Level, 14 at Level 9 |
| 10 to 13 | **A quick punch** cracks the air open, no blast | 8 ticks at Level 10, 7 from Level 12 |
| 14 to 20 | **One very fast punch** | None: the door stands open as your fist lands |

**The punch (from Power Level 10).** Hold Breach and you throw one quick punch where the breach will be: the air
flashes and cracks, chips fly off it, and the tear opens on its own a moment later (from Level 14, at once). You can let go at once, and you
don't have to stand still: if you are running, it opens ahead of where you will be (up to six blocks farther), so you
run straight into it. It stays where you punched it.

Below Level 10, while it opens it follows your look, yaw and pitch, at any angle: straight up,
slanted, or level. Standing on the ground, a breach to a frequency, a vision or Where You Fell tilts at most 30° so
you can always walk into it; in the air it faces wherever you look. You can let go once it has opened. Let go before that and it pinches shut,
and you get the stamina back and no cooldown starts. Every band you wear (below) makes it quicker still, and with all of them on a door
opens at a touch.

Where a hold goes, first to last:

| What is set | Where the hold opens |
| --- | --- |
| A marker (a tap in the last 15 seconds) | At the marker |
| A vision in the last 30 seconds | On the nearest open ground beside what the vision showed (see below) |
| A pick on the wheel | That frequency, where you look (the centre), or where you fell |
| Nothing | Where you look |

A pick stays picked, so a hold takes you home again until you pick something else. If the picked frequency is out of
reach from here (you are standing on it, or it is in a world you can't reach), the hold opens where you look.

## Walking through one

A breach is a doorway, not a teleport. You walk, run or jump into it and you are walking, running or jumping out of the other side
on the same step, at the same pace, with your eyes where they were: nothing stops, jerks or blinks. If the ground beyond hasn't
loaded yet you hang in the mouth for a moment until it has. A door keeps your speed whichever way it faces: fall into one in the
floor and you leave the other at the pace you fell. Friends, foes, animals, boats and shots go through too.

## Falling

**Press Breach while you fall** and a door tears open under your boots. You drop into it and step out of another, standing, on the
ledge or roof you look at, or on the ground right below you, or, over lava or the void, on the nearest safe ground.

- It works from Level 1, whether Breach is ready or not, and for whatever stamina you have left.
- The fall stops counting the moment you press, so a late press still saves you.
- **Look up** and it throws you on instead: out where you look, at the speed you fell.

## The marker

**Tap** Breach (press and let go within a quarter of a second) and a thin violet outline of a doorway snaps into place
where you look, on the ground or along your aim, the way a breach there would stand. Only you see it. A thread of light
runs to it from your hand, an arc round it counts down its 15 seconds, and it flickers in the last two. Then **hold**
Breach and the breach tears open in front of you as usual, with its far mouth at the marker, whichever way you are now
facing: the outline fills in white as the mouth arrives. A tap costs nothing; another tap moves the marker. Picking
something on the wheel clears it. Marking where there is no room for a breach is refused, as aiming there would be.

## Frequencies

A frequency is a place you have tuned, like a waypoint. It saves your dimension, position and facing. From
Power Level 3, click an empty slot to save where you stand on solid, open ground. You start with one slot
and gain another at Levels 4, 8, 12, 16 and 20. The dimmed slot on the wheel shows the next unlock. **World Frequency**
adds two slots and lets a breach reach frequencies in other dimensions.

**Shift + Breach** opens the wheel at once. Click a frequency to pick it (the wheel shows your pick with a bright
band, and closes), then hold Breach to open a breach there. Click the centre to pick where you look. Shift-click a
frequency twice to move it to where you stand, right-click it twice to forget it (the first click only asks, so a Shift still held from opening the wheel never writes over a saved place) and press R over a slot to rename it. Moving a frequency keeps its custom name. Each slot shows its world,
its name (the biome it was tuned in until you name it)
and how far away it is. A breach to a frequency stays open for 15 seconds (an aimed one for 9) and costs Breach's
stamina plus 1 for every 40 blocks, up to 30 more, or 15 more to another world. A frequency is kept through death. The
single location Attune Frequency used to save becomes your first frequency.

A saved frequency opens a doorway you can walk out of. If the original spot is blocked, Breach looks up to three blocks
around it for a clear landing and keeps the saved position. A destination in unloaded chunks is prepared before
the cast spends stamina. Press Breach again to cancel while it is loading.

## Where You Fell (the way back)

From **Power Level 10** the Breach wheel has a violet sector, **Where You Fell**, under the frequencies. Pick it and
hold Breach, and the breach opens to the place you last died, wherever that is: this world or another (no World Frequency
needed). It is part of Breach: no skill point, no key of its own.

- **Cost and time:** Breach's stamina plus 1 for every 40 blocks, up to 30 more, or 15 more to another world, the same
  as a frequency. Breach's cooldown. It stays open 30 seconds, so you can walk back through with what you picked up.
- **Who crosses:** the same as any breach: anyone, players and mobs that fit, friend or foe, both ways.
- **Safe ground:** where you died is often why you died. The far mouth opens on the nearest ground you could stand on:
  solid, not lava, fire, magma or powder snow, with two blocks of dry, open air, within 16 blocks across and 12 up or
  down of the spot. Past that, in the open, it looks for the surface within 24 blocks (a fall off an End island, a deep
  pit). If there is nothing, it stays shut and says so.
- **Your grave:** a grave or dropped items (vanilla or a grave mod such as Corpse) are left exactly where they lie. The
  breach only takes you there.
- **When it won't open** (nothing is spent): you haven't died yet; you are below Level 10; you died in one of the mod's
  story worlds (sealed, like every breach there); the world is gone; the spot is past the world border; you are
  standing on it; there is no safe ground near it; or the ground there is somewhere you may not build (spawn
  protection, adventure play). A far place is loaded first, as a frequency is.

## Power traces: yours alone to sense

Where anyone used a power hard, the place keeps a mark for days (a scorch, frost, static, a hum). Only a Vibe user
sees these marks, from 48 blocks, and reads one by crouching beside it: what was used, how long ago and whose it
felt like. A renegade's trail of marks shows which way it went. Nobody else sees them at all. See
[Power traces](volume-one/power-traces.md).

## Seeing through a breach

Each open mouth shows the destination's blocks, water, plants, lighting and biome colours. The view samples up to
30 blocks in every direction beyond the far mouth and fades into the destination's sky or haze near the edge.
Walk around a mouth and the view moves with you. Nearby players, creatures and other visible entities update live
with their movement and equipment, including at destinations outside your normal render distance. Terrain is
captured once when the destination chunks are ready.

Simple Voice Chat carries proximity speech both ways through an open Breach, including across dimensions. The
voice comes from your side of the opening and fades with the distance each person stands from their mouth. Whisper
range and private groups follow Simple Voice Chat's rules. Relayed voices have their own **Vibe Breach** volume slider.

Arrows and TaCZ rounds can fly through either mouth. The shot keeps its speed, pitch, and aim relative to the opening,
even when the exit faces another direction or opens in another dimension. Cover and targets in front of the entrance
still intercept a shot. On the far side, the projectile resumes its normal hit and damage rules. Everyone near a
mouth sees the shot go in and come straight out of the other one, even on a server with lag; it never seems to fly on
past the tear first. Glimpse lets you see entities without letting shots or travelers through.

## Aiming a breach

Hold Breach with nothing marked or picked (or with the wheel's centre picked) to link to a point along your aim. The range starts at 30 blocks. At Power Level 10
and again at 15 it matches Space-Time Manipulation's Fold Space range (230 and 300 blocks with default settings)
through loaded terrain. Both mouths follow the pitch of your view. Aiming into open sky can put an exit in
midair. Aiming at the ground places the exit at a clear landing with room between the mouths. Aiming at a wall or a
ceiling opens the far mouth flush against it, facing out of the face you hit, so a breach under a roof comes out
under the roof.

Look steeply down (at least 60°) while standing to open the near mouth flat in the ground under your feet. You
drop through and fall out of a mouth that opens three blocks above clear ground near where you aimed. When the
ground you aimed at is right under you, the exit looks for room about twelve blocks ahead. Looking into the hole
shows the ground waiting below the far mouth. Allies and mobs who step onto the hole follow you down. Jump up through
the far mouth to come back out a step beside the hole. Nobody is taken again for a second and a half after a drop, so
nobody falls straight back. Blasts don't pass through floor breaches.

A breach needs room for a body to pass, not for its whole rim: it opens in a corridor one block wide and two high,
under a low ceiling or beside a block. When something is in the way, the near mouth slides to the closest spot that
fits (a little nearer or further, up or down, or to one side) instead of refusing. A breach whose far end doesn't depend
on where you look (to a frequency, a glimpse, Where You Fell or what a vision showed) also turns, level, to whichever
side of you has room, so facing the wall of a corridor doesn't stop it. Only when nothing near you fits is the cast
refused, for free. You never come out inside blocks, in fluid you would be stuck in, past the world border
or in unloaded land.

Breach travel requires room for the opening and the traveler. You come out on the side you were heading for,
turned by the angle between the two mouths. Mobs can cross if they fit. The mod's story and rewind
dimensions keep their own entrances and exits. The Wither's Ossuary is the one exception: in that fight
breaches, markers, Stride and Rift Beast all work, but only within the Ossuary. No frequency reaches in
or out, none can be tuned there, and holding Breach with a frequency picked opens where you look instead.
The return breach is still the way home.

## Visions

Like Cisco, a viber gets visions they can't control: there is no key for them and no way to refuse one. The world
flickers and blurs around them when, within twelve chunks (192 blocks):

- **an ally is in danger:** a friendly player or their own pet more than 32 blocks away drops below three hearts. This
  always brings a vision (closer than 32 blocks, you're near enough to help, so it never does). Nor does it while you
  are already in their fight: when whatever is hurting them is after you too, or you have just hit it or been hit by
  it. The one nearest to death comes first.
- **a village is in trouble:** a villager melting down, a renegade turning on its village, or a raid. These bring a
  vision about half the times they could.
- **a village is about to be:** a village being prepared for an incident (an awakening, a renegade, a meltdown) shows
  in a vision before it starts, tinted a little violet. This is seeing the future.
- **a trip into the past is coming:** once, about three minutes after a viber logs in, while nobody has yet gone back
  to the Last Day in that world and someone owns Space-Time Manipulation, they see it: Odessa's last evening held still,
  Peter on one knee holding the blast, Sylar at his back with the sword drawn, and three people facing Sylar: the viber,
  the owner of Space-Time and one more. It is violet, like every vision of the future, and it comes only once. A viber
  who awakens after that trip has happened never sees it ([space-time-manipulation.md](space-time-manipulation.md),
  "Going back").

After a vision, a viber can't have another for ten minutes (`vibeVisionMinutes` in the common config; 0 turns visions
off). The wait is saved on the player, so logging out and back in doesn't reset it.

A chat line says what and where ("Claire is in danger, 44 blocks south"). Then for ten seconds the viber leaves their
body: they stand there on their feet, unseen, in a washed-out, cold blue world with soft bright edges, scan lines and
the odd stutter, and can walk round (not fly, not pass through walls) within 24 blocks of what they are shown; walk
past that and you are put back. Nobody there sees or hears them, nothing there can hurt them or chase them, and they
can't touch, open or pick up anything. They start on the ground a few steps from it with a clear view, from your side
when that side is open, and otherwise from another side or closer in (inside the room, if it's indoors). When what
they are shown is out in the open, they never start below the ground, and a village about to be in trouble is seen from
the ground by its bell. **Shift + any power key** ends the vision and
brings them straight back. A still double of them stands where they were. Anyone who
attacks the vision's ally is marked for half a minute, so Vibe Blast and Rift Fall hit them harder. A blow to the
double tears the viber back at once and lands on them. Their powers don't answer during a vision, and neither do their
fists: no fighting-style strikes, dodges or combos, and they can't pick anything up.

**Holograms.** From Power Level 12, pressing any power key during a vision (of an ally or a village in trouble now)
projects the viber there as a hologram: their own skin, cold blue and see-through, with a sheen of light running over
it, flickering like a bad signal and turning as they look. Players nearby can see it and, with Simple Voice Chat, hear
the viber's voice from it, with its own **Vibe Hologram** volume slider. It can't touch, block or hurt anything. Press
again to fade out.

**Visions by touch.** Cisco can also vibe someone by touching something of theirs. Use Read the Vibe with your hand on
(within 2.5 blocks of, and looking at) a bed, chest, trapped chest, barrel, ender chest, furnace, blast furnace, smoker
or shulker box another player placed, or an animal another player has tamed, and you get a vision of that player
wherever they are in this world, the same way as above (the double, the hologram from Level 12, the breach
afterwards). These blocks remember who placed them from now on; ones placed before this update don't. If the owner is
offline, in another world or a spectator, the touch spends the read and shows nobody. A vision by touch doesn't use the
ten-minute wait, but you can have only one every thirty seconds. Touching your own things reads the scene as usual.

**Following a trace (Shift + Read the Vibe).** Hold Shift as you press Read the Vibe to follow something back to its
owner, the same way as a vision by touch (same thirty-second wait):

- **Something of theirs in your hand.** Tools, weapons, armour, guns and anything else that doesn't stack remember the
  first player they belonged to: whoever first crafted, smelted, picked up or carried it. That stays on it when it
  changes hands, so a stolen sword still leads back to whoever it was made for. Your main hand is read first, then
  your off hand. Things that stack (planks, food, arrows) don't remember anyone, so they still stack with everyone's.
- **Blocks they changed where you touch.** The newest change another player made within 2.5 blocks of your hand (see
  below).

With nothing of anyone else's to follow, Shift + Read the Vibe reads the scene as usual.

**Block history.** The world remembers what players do to its blocks for three in-game days: who broke, placed or blew
them up (with TNT they lit, or a power), when, and with which power. Read the Vibe on a spot replays the changes within
2.5 blocks of where you touch, oldest first: a thin cold outline of the block, then the block itself, flickering. A
broken or blown-up block shatters into chips (a blast with a ring); a placed one grows into its outline and seats with
a bright seam. A ghost of whoever did it reaches for it from where they stood, in their power's colour if a power did
it. Each change is also a line in your chat ("Ando broke Stone here with Geokinesis, 40 seconds ago."); a whole crater or
wall made at once is one line ("140 blocks"). You see the newest three changes (six from Level 10), never your own.

Only players' own changes are kept: leaves falling, crops growing, water, mobs and machines are not. Each chunk keeps
its newest 64 changes.

**Voice chat in a vision.** With Simple Voice Chat, a viber in a vision is in two places at once. They speak from
their body: the people standing by the double hear them there, as if they had never left, and nobody in the vision
hears them (until they appear as a hologram, when their voice comes from the hologram instead). They hear both places:
the people by their body clearly, placed round them as those people stand round the double, and the people in the
vision with the same words, unchanged, but softened and hanging in the air, as a voice in a vision sounds. These have
their own **Vibe Vision** volume slider. Closed groups stay private.

When the vision ends the viber is back in their body. For the next thirty seconds, holding Breach opens a breach
straight to what they saw: a friend, a villager in trouble, a raid or a village about to be. A place far off, which
unloads once you are back in your body, is loaded first (the bar says so), and the breach opens and is paid for once it
is there.

The far mouth opens on the nearest open ground beside what you saw, preferring a spot that can see it, facing it, so
you step out toward your friend. When the ground right beside them is crowded (a cave, a packed room, a cliff edge),
it opens a little farther off, up to 16 blocks away and 12 up or down, or on the surface below a friend high in the
air. The vision works this out as it ends, while the place is still loaded, and its last line in chat only offers what
a hold can really do:

| The vision's last line | What it means |
| --- | --- |
| Hold Breach in the next thirty seconds | A breach can open from where you stand to beside what you saw. |
| There is no room round you for a breach to open | You are somewhere too cramped (a nook, a one-block shaft). Step out into the open, where there is room to walk two steps, within thirty seconds, then hold Breach. |
| Nowhere near what you saw has room for a breach to come out | There is no ground there a breach can come out on. It says how far and which way, so you can go on foot. A hold then goes where it would anyway. |

If you hold Breach somewhere cramped, it is refused for free and the bar says to step into the open and how many
seconds are left. A breach to what you saw never needs you to face a particular way: if the way you look is blocked,
the near mouth turns to whichever side has room.

## Skill tree

Three branches, all open from Level 1. Any earlier skill in a branch opens the next. Where two share a line you pick one: they
are versions of the same core move, for good until a respec.

### Concussion: striking

| Level | Skill | What it does |
| --- | --- | --- |
| 1 | **Sand on a Plate** | Strike the ground and its figure stands there for 3 seconds. Every foe on it shares one beat |
| 3 | **Through the Seam** | A blast that goes into one of your doors comes out of the other with the range it had left, still in time |
| 6 | **Kickback** (active) | A blast at point-blank range throws whoever is within 4 blocks one way and you the other. Aim down to leap, and press again in the air for one more, free |
| 10 | **Left Humming** or **Off the Wall** | The held blast leaves its wave standing in the air for 5 seconds; or rings bounce, twice, and keep time |
| 14 | **Prism Lock** (active) | A patch of floor that shakes everyone on it three times, in their own beat. Whoever is still there for the third comes open |
| 18 | **All in Time** (capstone) | Open one foe, and every other foe keeping that beat opens with it |

### Breaching: doors

| Level | Skill | What it does |
| --- | --- | --- |
| 1 | **Slingshot** | Your first blow in the 3 seconds after you step through a door is always in time |
| 3 | **Safe Horizon** | Whoever comes through your door comes out unburnt, and harder to hurt for 4 seconds |
| 6 | **World Frequency** | The wheel reaches other worlds, and holds two more places |
| 6 | **Wrong Door** (active) | A tear closes round one foe up to 20 blocks away and holds it for 2 seconds. Press again and it drops out wherever you look |
| 10 | **Third Door** or **Hold the Door** | You hold open three, and what goes in one comes out of the next; or your doors stay for a minute |
| 10 | **Rift Beast** (signature) | You pull something out of a worse world. For 45 seconds it follows you, fights what you fight, and strikes with you when you strike in time |
| 14 | **Swallow Whole** or **Give It Back Twice** | Breach Guard takes blasts too, and anyone who charges it; or whatever goes in comes out two times |
| 14 | **Higher** or **Somewhere Else** | Rift Fall's sky door opens twice as far up; or they come out at the place you picked on your wheel, and stay there (never players, bosses, or anything named, kept or gifted; their drops stay behind) |
| 18 | **Wide Load** (capstone) | Your doors can open seven blocks across. Horses, boats, carts and the whole party go through |

### Insight: seeing

| Level | Skill | What it does |
| --- | --- | --- |
| 1 | **Residual Sense** | Whoever hurts you, you have their beat |
| 3 | **Perfect Pitch** | The moment to strike lasts half as long again |
| 6 | **Glimpse** (active) | A window onto a saved place, for 10 seconds. You can look, and nothing crosses |
| 10 | **Same Wavelength** (active) | Two foes on one string for 8 seconds. What one takes, the other takes half of, up to 4 a blow. Press again to pluck it |
| 14 | **Say When** or **Second Sight** | Your friends see the rings, and their blows in time count; or you always see the next blow of anyone whose beat you have |
| 18 | **Friends on the Dial** (capstone) | Everyone on your team is a place on the wheel. Hold Breach and step out beside them, wherever they are |

**If you had the power before the rework** you keep it, your Level, your keys and every saved place, and every skill point comes back
to spend again. Vibe Lance and Fixed Point are gone. Reverb is Vibe Blast while sneaking, Flashstep is Stride, Co-Vibe is Say
When, Return Address comes with Breach Guard, and Overflow is Give It Back Twice.

### Supers

One for each class, on the Super key ([Classes](classes.md)).

| Class | Super | What it does |
| --- | --- | --- |
| Offense | **Dimension Drop** | The foe falls through a door, and your palm blasts it from one into the next five times, each in time and each harder, before the last drops it out of the sky |
| Defense | **Between Worlds** | For 10 seconds blows pass straight through you, and shots come out beside whoever fired them |
| Support | **Safe Harbor** | Doors bring every friend within 20 blocks to your side, under one wide door that hides you all while you mend |

## Breach Boxing (fighting style)

With no weapon or tool in hand: don't mash. Hit, hit, hit. Thrown in time, those three are all it takes to open somebody. The rules
every style shares are in [fighting-styles.md](fighting-styles.md).

| Move | How | What happens |
| --- | --- | --- |
| **Palm** | Attack | It finds the beat, or counts if you have it. The ring runs on into whoever stands behind |
| **Other palm** | Attack again | Wrists crossed, then pulled apart |
| **Breach Kick** | Attack a third time | Your foot goes into a tear at your side and comes out of one behind them, up to 7 blocks away |
| **Seam Sweep** | Crouch and attack | A palm on the ground cracks a seam ahead. Whoever is on it is tripped and slowed |
| **Breach Hop** | Movement and left or right | In one tear and out of another six blocks along |
| **Fold Back** | Movement and back | A step back through a tear, and the spot you left bursts |
| **Counter** | Attack after a blow you dodged | Your next strike comes out of a tear at the attacker's back, always in time |

## Getting around: Stride

Your own footsteps are a beat. Sprint, and a ring closes round your feet every few steps. **Jump as it lands** and a door opens ahead
of you: you come out 6 blocks on without slowing. Keep time and each is longer, up to 18 blocks at Level 20. Miss, and you've
only jumped. It costs 2 stamina a door.

- **From Level 6** it goes any way you look: across a gap, up onto a roof, straight down.
- **From Level 20** hold Breach while you run and the door to your picked place opens ahead of you.

## Hidden techniques

Found by experimenting, not bought. Found once, they're yours for good.

| Technique | How it's found | What it does |
| --- | --- | --- |
| **House Band** | Fight beside a playing jukebox | Everything near falls in with the music, foes too, and it's hard to miss |
| **Opera** | Blast a window, then once more in time | Every pane joined to it goes at once, away from you |
| **Mind the Gap** | Shut a door while a foe is halfway through | It's stuck there, half here and half there. Both halves can be hit |
| **Faster and Faster** | Shoot an arrow into one of two doors that face each other | Round it goes, quicker each time. Shut the door, and it leaves |
| **Long Arm** | Open a door beside your own chest, stand at the other one, and reach through | You can use what's on the far side without going: chests, levers, beds |
| **Handshake** | Two people with this power knock on the same door from both sides | It stays open between you for as long as you're both here |
| **Sleepwalk** | Leave a marker, and go to bed | You wake up where the marker was |

## Others who fight with it

Peter, renegades and gifted mobs use this version too: see [gifted-mobs.md](gifted-mobs.md). Their third blow in time opens **you**: you
take half as much again and your powers go quiet for three seconds, so dodge as the ring lands. Stay out of a ring on the ground
with a door in the sky above it.

## Look and feel

Everything Vibe does is a vibration, and looks like one: rings with lobes, a string that swings between still points, and the figures
sand makes on a struck plate. The more lobes, the nearer to opening. There is never a jagged line in it; bolts are
Electrokinesis's. A door is a standing wave with a lit rim, and through it is the real place on the other side.

Your body has four ways of moving: **the feel** (side-on, the lead hand out and swaying), **the strike** (still, still, then all of it from
the hips, stopped dead at the end), **the door** (both hands in the gap, pulling it wide like lift doors) and **the step** (straight through
without breaking stride). At rest you nod very slightly, to whatever's nearest.

The awakening opens two flickering tears around the caster, then a breach opens flat in the ground under the one in danger. Alone, you drop through it and out of another breach overhead, at the first safe spot 16 to 28 blocks away from whatever was on you, which loses you. For a friend, they drop through and come out beside you. Whatever stood round them is knocked out of step as they go.

## Previewing and testing

Test the power with `/heroesevolved power give @s vibe` on a player without an assigned power. `/heroesevolved vibe
wayback status` says where a player last died and whether, and where, the way back would open;
`wayback death <pos>` sets their last death in your world, `wayback forget` clears it, and `wayback open [players]`
picks Where You Fell and holds Breach for them. `/heroesevolved vibe vision trigger [players]` gives each the vision
they would have now, skipping the wait and the chance (the wait then starts, as after any vision), and
`vision status [players]` says what their last vision left: where a held Breach would come out, how many seconds are
left, and whether there is room round them to open it.

```bash
./gradlew runClient --init-script tools/new-powers-preview.init.gradle -Ppower=vibe
```

photographs every move, the beat, the doors, the skills and the gifted who use it into
`build/new-powers-preview-vibe/screenshots/`. `tools/vibe-vision-preview.init.gradle` photographs visions, holograms, the marker, the
wheel and the way back.

## Power combos

From Power Level 3, you and a friend whose power fits yours can strike as one: when a foe within 8 blocks of
you both glows gold, one of you presses **C** on it and the other presses **C** within 8 seconds. Each combo
costs you both 20 stamina and a minute's wait. Shift + C switches combos off and on. The rules every combo
shares are in [power-combos.md](volume-one/combos.md).

| Combo | With | What happens |
|---|---|---|
| **Snowslide** | Cryokinesis | You tear a breach open high over the foe onto a far snowfield; the cryokinetic breaks the snow loose and it pours down through, burying the foe. |
| **Elsewhen** | Space-Time Manipulation | You open four breaches round the foe; the time-bender sets a clock in each to another moment, and the foe's own past selves step out and walk in on it. |
| **Stormgate** | Electrokinesis | You tear a breach open high over the foe into a storm somewhere else; the electrokinetic calls it through, three small bolts and then the great one. |
| **Endless Fall** | Flight | You open a breach under the foe and one high over it; it falls through the floor and out of the sky again and again, and the flier dives in after it on the last fall. |
| **Many Doors** | Superspeed | You open six doors round the foe and one by the speedster; they run into theirs and out of every other at once, three rounds of blows. |
