# Space-Time Manipulation

Inspired by [Hiro Nakamura's powers](https://heroes.fandom.com/wiki/Hiro_Nakamura#Powers): spatial travel, carrying someone by touch, relative time, stopped time, reversal, and being in two places at once. This is a gameplay adaptation; it does not simulate every possible past or future.

Space-Time is always the first power a world sees: the first Eclipse gives it, dormant, to a random
player online at totality (see [Who gets a power](eclipse.md#who-gets-a-power)).

## Look and feel

You move like a conductor: the body turns slowly against each gesture, one crisp movement is stopped dead, and then
you stay exactly still while the world moves. Stopping or slowing time draws you in with your fists clenched, shaking
with the strain, until it locks and you don't move at all. A snap tips your head to your raised hand; winding,
turning or recalling bows you over a watch at your chest; a halt, a throw or a press at the ground turns your
shoulders behind the hand and stops dead. Singularity reaches out at a point and closes your fingers on it, Blink
folds you in for the step, and in a stopped world the blade is drawn across your body and brought back.

## Default controls

These are the default keys; rebinding and the inventory skill tree still work.

| Level | Key | Ability | Use |
| --- | --- | --- | --- |
| 1 | G | Fold Space | Blink to a visible surface or into open air. Aiming up near the edge of a ledge, a little over or under it, lands you on top. Cancels falling momentum. It costs **4 stamina plus 0.3 for every block folded** (9 for a 16-block fold, 49 for the full 150, less up to 30% as you level past it), so a short hop is cheap and a long jump is a commitment. Each fold waits on a cooldown that shortens as you level: **3 s at Levels 1-2, 2 s at 3-5, 1 s at 6-9, 0.5 s at 10-14 and 0.25 s from Level 15**, so early on you can't chain hops faster than you could walk. From Level 3, **Shift makes it a Group Teleport**: up to three companions fold with you, each landing where they stood beside you (or round you when that spot is blocked). Companions are friends within 3 blocks (any player while PvP is off; with PvP on, teammates or players crouching to be taken; your pets), friends first, and a creature you're touching that is no monster, such as a villager you're pulling out of danger. |
| 1 | H | Between Seconds (Slow, Slower, Slowest; Shift: Freeze) | Slows everything within 128 blocks of where you start it (see [Where a field reaches](#where-a-field-reaches)): creatures, shots, and other players (their walking, jumps and falls, swings, item use and guns), all at the field's one rate (see [How slowed time holds what it catches](#how-slowed-time-holds-what-it-catches)). It has **three speeds**: **Slow** (one tick in 5) from Level 1, **Slower** (one in 10) from Level 3 and **Slowest** (one in 20) from Level 5. A press starts the slowest you have; **while it holds, Shift + the mouse wheel moves between your speeds** (down slows time further, up lets it run faster; a plain scroll still turns the hotbar) and the action bar names the speed. The field stays on that spot while you move. Every screen inside it takes a faint amber cast. Everyone sees you move as a blur of amber afterimages (see [Faster than time](#faster-than-time) and [Bent time](#bent-time)). It lasts **as long as you hold it**: 10 stamina to start, then **3 a second at Slow, 4 at Slower and 5 at Slowest**, and your stamina doesn't recover meanwhile. Past an empty bar it [over-exerts](stamina-balance.md#over-exertion): your nose bleeds and it costs half a heart at a time, faster and faster, until you let go or your body gives out. Press H again to end it. **From Level 6, Shift + H is Freeze** (Still World, below); Shift + H while time is slowed stops it outright. |
| 6 | Shift + H | Freeze (Still World) | Stops everything within 128 blocks of where you start it but you and **one companion touching you** (anyone a Group Teleport would take; always, with no second key to choose it): creatures, shots and other players, and anyone who walks in later. Every screen inside it turns drained and cold, and everyone it holds sees you frozen where they last saw you (see [Faster than time](#faster-than-time)). Your attacks accumulate and land when time resumes. It lasts **until you press H again or your body gives out** (past an empty bar it [over-exerts](stamina-balance.md#over-exertion)): 20 stamina to start (less up to 30% as you level past Level 6), then 12 a second at Level 6, 10 at Level 10 and 8 at Level 15, with no recovery while the world is still. A full bar holds time for about 8 seconds at Level 6, 11 at Level 10, 17 at Level 15 and 19 at Level 20. Freeze keeps its own 10-second recovery, apart from Between Seconds', so you can still slow time while it recovers. The moment time stops, everyone it reaches hears it stand still, frozen or not; the sound fades away when time runs again. |
| 6 | Z | Trade Places | Look at a creature or player within **32 blocks** and the two of you fold through space into each other's places at once. Pull a friend or a villager out of danger, put a foe where you stood (over the drop, in the fire), or step up into the archer's nest. **A foe arrives lost**: it forgets who it was fighting and is slowed for 1.5 seconds. Bosses are too heavy in time to move; both of you must fit where the other stood (a foe may be put in fire or lava, anyone else only somewhere safe); a player who is no friend can be traded only where you could fight them (one crouching to be taken always can). **14 stamina, 6-second recovery.** |
| 4 | X | Rewrite the Moment | **Tap** to restore the recorded timeline from fifteen seconds ago, including changed blocks, containers, and recorded entities, everywhere you have been in those seconds. **Hold** to turn the dial instead (see [The Rewind dial](#the-rewind-dial)) and go back anywhere from 5 to 30 seconds. Anyone who died in reach lives again. Everyone it reaches is carried back through their own seconds (see [Going back](#going-back)), even across a portal, and lands where they were. You recover lost health. Fifteen seconds cost **120 stamina** (hold Shift as you press to overexert when you're short) and recover in **4 minutes at Level 10, 2½ minutes at Level 15**. While it's ready, a faint ghost of you, ringed in violet and visible only to you, replays you as you were fifteen seconds ago: it walks, turns, crouches, swings, swims and glides exactly as you did, smoothly, and you land exactly where it stands when you press. |
| 5 | V | The Other You | From Level 15. Tear a second you out of yourself for **a minute**: it steps out beside you, in your skin, armour and held items, and fights, mines and goes where you send it. **Press V again** to swap places with it; **Shift + V** gives it a job by what you look at. **If the body you are in dies, you wake in the other one.** It costs **70 stamina** and recovers in **2 minutes**; swaps and jobs are free. See [The Other You](#the-other-you). |

### The Rewind dial

A tap of X folds back fifteen seconds, as it always has (or all you have, if you have been around for less). Hold X
instead and the dial turns: after a moment it reads **5 seconds** and winds on, half a second of past every tick, up
to **30 seconds** in about two and a half seconds of holding. The ghost of where you will land slides back along the
way you came as it winds, a soft tick counts each second, and the action bar reads the dial. **Let go** to fold back
that far. **Press Shift** while it turns to call it off and get your stamina back (if Shift was already down for an
overexerted press, it isn't). A dial left at its furthest folds back by itself after two seconds.

The further back, the dearer, in stamina and in how long Rewind takes to recover, both measured against the tap's:

| Seconds back | Stamina (Level 4) | Recovery |
| --- | --- | --- |
| 5 | about 88 | about ¾ of the tap's |
| 15 (a tap) | 120 | the tap's |
| 30 | about 168 | 1.4 times the tap's |

The dial never winds further than you have recorded, or than your stamina can pay for. An overexerted press stops at
fifteen. A fold that fails (nothing recorded to go back to) gives back everything the press cost.

### The Other You

From Level 15, V tears a second you out of yourself. You press your palm to your chest and shudder; then your arm
sweeps out and the other you slides out of you, seen through, and stands solid beside you a moment later, on your
main-hand side (or the other side, ahead or behind, wherever there is room). It wears your skin, your armour and what
you hold, and a small clock over its head (only you see it) burns down the minute it has, turning violet in its last
seconds. It has your health as it was when it split off, and your armour protects it.

- **Swap (V).** You and it trade places, and bodies: its health becomes yours and yours becomes its. What you carry
  is always with you, in whichever body you are in.
- **A job (Shift + V)**, by what you look at, up to 32 blocks away:

| Look at | It does |
| --- | --- |
| A foe | Fights it, with your strength, until it falls; then guards where it stands. The foe turns on it. |
| Ore, wood or any block the tool in your hand suits | Mines it and the rest of that vein (up to 32 blocks), at the pace your tool would, and keeps what drops. Your tool wears as if you swung it. |
| Any other block, or a creature that is no foe | Goes there and guards the spot. |
| Itself | Folds back into you now. |
| Nothing | Follows you. |

- **Guarding** (where it stands, or beside you when it follows), it goes for any foe within 8 blocks.
- **When its minute is up** it folds back into you and hands you everything it mined (anything that doesn't fit is
  set at your feet). You're warned at 10 and 3 seconds left.
- **If the body you are in dies,** you wake in the other one instead, with its health, your fire and harmful effects
  gone, and the split is over. A death nothing survives (the void, `/kill`) takes you both.
- **If the other body dies,** it is gone, and what it mined falls where it fell.
- It folds back if you cross into another world or log out, and while it stands it keeps its own chunk loaded.

While **Between Seconds** or **Still World** is active, aim at a projectile affected by your field and
right-click within 7 blocks to catch it for 2 stamina, including your own shots and friendly shots.
Frozen bullets, arrows, thrown items and fireballs can all be caught; embedded arrows stay in their blocks.
Arrows (including skeleton arrows), tridents, thrown items and rockets go into your inventory. Fireballs become fire
charges, dragon fireballs become dragon's breath, wind charges are recovered and shulker bullets become shulker shells.
Wither skulls simply disappear. TaCZ bullets glow and keep moving in Between Seconds.
In Still World they hang with a tapered violet tracer and a frozen corkscrew wake, even when fired into already stopped time.
Catching one recovers a matching
round of ammunition. A shotgun blast yields one shell. Shots still in flight resume their normal speed
when the field ends.

### Faster than time

Creatures without Superspeed or Space-Time keep aiming and pathfinding toward the body they last saw where you
entered fast time. Moving, casting or hitting them does not reveal your new position. Their ordinary target and brain
memory recover when time resumes. Gifted creatures with matching temporal powers can see and follow your real body.

### How slowed time holds what it catches

Everything Between Seconds catches runs at one rate, the field's speed: one tick in 5 at Slow, 10 at Slower and 20 at
Slowest. Turning the wheel with Shift held changes the rate for everything caught at once.

| What is caught | How it is slowed |
| --- | --- |
| Creatures | They live one tick in n: walking, attacks, AI, falling and every gifted move. |
| Players | Everything that moves them runs in slow motion: walking and sprinting, jumps (as high, n times as long in the air), sprint-jumps (as far, not further), falls, swimming, flying, gliding and knockback. A bow draws, food is eaten and a crossbow charges one tick in n; their swings recharge, blocks break and guns fire n times slower (a gun's own gap between shots, stretched by the rate). Their mouse turns their head slowly too, at the field's rate but never below a quarter of its usual speed, so a caught player can't whip round to look. Their arm swings n times as slowly, and power melee keeps the same pace: a fighting style's next strike, its combo, its dodge's dash, cooldown and evasion all wait n times as long. The same in an area or across the whole server. Whoever moves in time (the field's holder, a guest, a joiner, a speedster at speed) fights at full pace. |
| Shots | A slow shot keeps 1/n of its speed. Anything faster than 2 blocks a tick (bullets, a full-draw arrow) counts as flying at 2 first, so a bullet crawls at 2/n blocks a tick: 8 blocks a second at Slow, 4 at Slower, 2 at Slowest, slow enough to step aside from. An explosive round's fuse burns only as fast as the round flies. |

Overlapping fields use the strongest rate. Someone moving in time (the one who bent it, a guest, a speedster at speed)
is not held by it.

**Sylar steps into it.** He controls time too: a field, a stasis or a seal has him for one second, then he moves in it
at his own pace and comes for whoever made it, and nothing of time's catches him again for eight seconds. A Super does
hold him ([What can hold him](sylar.md#what-can-hold-him)).

Slowed creatures fight at their slowed pace: melee recovery, AI, gifted windups, pulses, flurries and delayed moves
advance with their body ticks. Their client-side walking, swings, casting poses and bound ability effects use that
same clock; stopped creatures and their bound effects freeze. Overlapping fields use the strongest rate. Your own
animations and those of invited companions keep their normal pace.

**Everything in flight hangs (Trello #292).** A power's effect already under way when time stops, or cast into the field
from outside it, freezes where it is: an electric jolt hangs as a frozen bolt, a frost blast as a still cone of ice, a
fireball's trail, sparks and embers in the air. A shot that leaves a stopper's or a speedster's hand flies its first
moment out and then hangs too. They all go on from where they were the moment time runs again. In Between Seconds the
same effects crawl at the field's pace instead (a jolt takes twenty times as long to cross at Level 5), and the flicker
and crackle in them slow or stop with them. This holds for a field kept to an area and for one across the whole server:
an effect outside an area field keeps its own pace. Your own field's rings and sparkles, and the effects of anyone who
moves in your time (you, invited companions, a fast enough speedster), keep theirs.

**Someone held can't strike.** A player stopped in the field can't punch, throw a fighting style's strike, fire a gun,
use or place anything, and their own screen holds them still as well (no keys, no steps); nothing they try waits to land
when time resumes.

Start Between Seconds or Still World, then **right-click a player within normal interaction reach** (anyone your
crosshair can touch) to bring them into your time. A stopped shot hanging behind them doesn't take the click; one in
front of them, nearer you, is caught as usual. They can move normally, see everyone moving in time, and speak with temporal perceivers. You can
bring several players in; each invitation lasts only for the current field. Ending it, your body giving out,
losing your power, dying, logging out or changing dimension releases them. Someone still invited by another active
traveller keeps that invitation. The older Shift-at-activation companion control still works.

**A guest wears a clock under their feet.** Anyone moving in your time as your guest (brought in by your touch, or let
off by the server's `fieldsCatchPlayers`) has a clock face on the ground under them, for everyone to see: amber and gold
in Between Seconds, violet in Still World, its hands running while the world round them crawls or stands still, inside
a thin ring like the field's edge. Its rim draws round, then the face snaps in with a ring thrown out across the
ground; it follows them, stays on the ground when they jump, and shrinks away when they walk out of your field or the
field ends. Someone time holds can't see a guest of Still World, and so can't see their clock either.

#### Joining someone else's time

When another traveller's Between Seconds or Still World, a speedster's
Perception, or an empath's borrowed field holds you, press your own Between Seconds (H, without Shift) and you
move in it as a guest instead of starting a field of your own. It works even when stopped time has frozen you (your
note at the top of the screen says so), costs nothing, and you wear the field's clock under your feet.

| What happens | Joined |
| --- | --- |
| You stand in two fields at once (overlapping) | You move freely in both; the clock is the one you stand in. |
| You walk from one field into another one | You join that one too as you cross its edge. |
| One of the fields ends | You keep moving in the others. |
| The last field ends | The join is over; there is nothing left to join. |
| You press the key you joined with again | The fields you stand in hold you again. |
| You press the key out of every field | It does its own move (starts your own Between Seconds); the join lapses quietly. |
| Shift and the key | Your own move as ever: Shift + H (Freeze) stops time round you even inside someone else's slowed time. |

Speedsters join the same way with Perception, and an empath with an Echo of Between Seconds or Perception
(or a copied Perception from a speedster's set). A field an empath holds through a borrowed Space-Time set can be
joined like anyone's, and their field lasts while another traveller's stopped time freezes them, as yours does.

**How slowed time sounds:** everyone slowed time reaches (whoever holds the field, wherever they walk, and everyone
inside it; the whole server when time's reach is server-wide) hears it the same way, whether it is Between Seconds or a
speedster's Perception: a rush as time slows, then a low hum that fades in under it and keeps looping for as long as
time stays slowed, however long that is. When time runs at its own pace again, the hum fades away under the sound of
time snapping back. Someone who walks into a field hears it start; someone who walks out hears it end.

**Everything in slowed time sounds slowed:** mobs, footsteps, blasts, a jukebox's record, the music: inside a field every
sound plays slower and deeper, like a tape run slow (at the field's rate, but never below about half speed, the same as
dragged voices). A record already playing bends down as the field reaches it and comes back up to speed when it ends.
Sounds made by whoever is moving faster than time (a traveller, a speedster at speed) keep their pace. Menus and the
sounds of time itself are left alone.

**Voice chat:** when time stops, voices already being heard drag down in pitch and trail into three seconds of
reverb, followed by silence. New speech from players frozen in stopped time is cut off, even if they keep their
microphone open. **Slowed time doesn't silence anyone:** a player caught in Between Seconds keeps talking, and
everyone outside it hears them dragged out, slower and deeper (at the field's rate, but never below about half speed,
so the words still carry), with a little reverb, playing on a moment after they stop. Players slowed together hear
each other plainly. Players caught in slowed time still don't hear anyone outside it. A speedster's **Perception** slows the world the same way, so it drags voices too rather than silencing them. Someone
who talks right through a long slowmo is heard all the way through: nothing is cut, however long they talk (up to half
a minute of speech can wait to be heard), and when time runs again whatever is still waiting fades out quickly.
Players with Superspeed or Space-Time, Mimics channeling either, and invited companions can hear one another;
ordinary frozen listeners cannot overhear them. Normal voice ranges, whispering, closed groups and telepathy's
privacy rules still apply. This covers Simple Voice Chat proximity and groups, telepathic relays, Vibe breaches and
Simple Radio input/output. The **Fading voices** slider controls the dying voice fragments and the dragged-out voices. Speech resumes normally
when time returns. The fragment is a short rolling buffer in memory and is discarded shortly afterward.

### Where a field reaches

Between Seconds and Still World fill a field **128 blocks round the spot where you started them**, from the bottom
of the world to the top. The field stays there until it ends: you can walk, fly or fold out of it and it keeps
running behind you, and anyone or anything that comes into it is caught the moment they cross the edge (a player
running in slows or stops mid-stride; a shot flying in slows as it crosses). Leaving a slowed field frees you at once.
A ring of light on the ground marks the edge for everyone within sight of it, following the land over hills and
valleys, and close to it a faint wall rises so you can see where it stands. A speedster's Perception works the same
way, round the spot where it began.

The server decides the rest in the mod's common config, in the `time` section:

| Setting | Default | What it does |
| --- | --- | --- |
| `fieldReach` | `AREA` | `AREA` keeps every field to its spot; `SERVER` makes them reach the whole server, in every dimension, as they once did. |
| `fieldRadius` | 128 | How far Between Seconds and Still World reach from where they began (8 to 256 blocks). |
| `perceptionRadius` | 128 | The same for a speedster's Perception. |
| `fieldsCatchPlayers` | `ALWAYS` | `ALWAYS`: other players are caught like anyone else. `PVP`: only players you could fight are caught (teammates, and everyone while PvP is off, move freely in your time). `NEVER`: players are never caught, only creatures and shots. A player let off is brought into your time as a guest and told so. |

Operators see every running field, with its owner, where it began and how slow it is, in the admin console's
**Time fields** row (Events). The row can start a timed Between Seconds or Still World round the selected player, with
or without the power, to try the settings, and its cancel ends that player's fields (with nobody selected, every
field). `/heroesevolved timefields list`, `slow [player]`, `stop [player]`, `end [player]` and `endall` do the same.

The settings above can be changed in game, without editing the config: the **Time field settings** row (Events) has a
button each to switch the reach between an area and the whole server, make the fields or Perception a size smaller or
larger (16, 32, 64, 96, 128, 160, 192, 224 or 256 blocks), and move who is caught on (Everyone, PvP only, No players).
Each button says what the setting is now and what a click makes it. **Reset to defaults** puts back an area of 128
blocks that catches everyone. Changes are saved to the config file at once. Running Between Seconds and Still World
take a new reach or size straight away; a running Perception keeps its size until it ends. "Cancel all events" leaves
the settings alone. The same from chat: `/heroesevolved timefields settings`, `reach area|server`,
`radius <8-256>`, `perception <8-256>`, `catches always|pvp|never` and `defaults`.

**In slowed time you are a blur.** Everyone can see you, but you move faster than the world round you, so you leave
afterimages behind you: one every so far you travel, so standing still leaves none, walking a few, and running a
smear of them (amber for a time traveller, gold for a speedster). Slowed creatures still swing at the spot where they
last saw you when time slowed; they can't keep up.

**In stopped time nobody it holds sees you move.** Everyone frozen in the field sees a still figure of you where they
last saw you, with your skin, and your real body, name and shadow are hidden from them, along with any effect drawn
right beside you. Anyone outside the field, in normal time, watches you as you are, and so do players with Superspeed
or Space-Time, or a Mimic channeling either. Someone who walks into the field freezes still seeing you where you were
at that moment. You see a faint copy of yourself on the spot, so you can find it again. A guest you share Still World
with is hidden the same way. Creatures work the same way: those in the field swing at where they last saw you, and
those outside it chase the real you.

When it ends, if you are back on your spot, nobody notices a thing. Anywhere else, the still figure vanishes in a
violet blink for those who were frozen and you appear where you really are. (A speedster's vanishes in a blur and a
gust of wind.) If time was also slowed, it stays slowed, and from then on you are a blur again.

### Bent time

Slowing or stopping time changes the whole world, not just the creatures in it. The air turns as thick as water, and
everything fast leaves a mark in it:

- **The ground lifts.** As time slows, chips of the ground burst up round whoever slowed it, and fine dust keeps rising
  round you and hangs there, barely moving. When time stops it holds perfectly still; when time runs again it falls.
- **Rain slows inside the field, and only there.** Drops crawl down and splash slowly, and the patter quietens;
  stopped, the rain hangs in the air and falls silent. Beyond the edge it falls as ever, so in a storm a curtain of
  hanging rain shows where time changes.
- **Every particle slows with the world**: smoke, splashes, sparks.
- **Blasts take time.** An explosion in slowed time goes off as a shell of fire spreading from its heart: each block
  breaks and each creature is struck only when the front reaches it, so whoever moves faster than the world can outrun
  it. It spreads at one-nth of its usual 40 blocks a second in a field of one tick in n: about 13 blocks a second in a
  speedster's Perception (one in three), about 6 at one in seven (as fast as a sprint) and 2 at one in twenty. In stopped time a blast hangs where it began, a
  fireball with its flames frozen round a white heart, and nothing breaks until time runs there again; then it goes off
  whole, at once. If time runs again while a slow blast is still spreading, the rest of it goes off at once.
- **The place keeps the field's time.** Flowing water and lava, redstone, crops, saplings, fire spreading, furnaces,
  hoppers and other machines run one tick in n where time is slowed and wait where it is stopped. When time runs again,
  everything that was waiting carries on. Outside the field nothing changes.
- **Ragdolls keep the field's time.** With Sable Ragdolls installed, a body knocked into a ragdoll inside a field flies
  and falls at the field's pace, the same arc stretched out, and in stopped time it hangs where it was. When time runs
  again it carries on as it was moving.
- **Fuses burn slowly.** A creeper caught mid-swell, or lit TNT, burns at least six times slower in slowed time (more in
  a slower field), so there is time to get clear, carry it off or answer it. Stopped, it doesn't burn at all.
- **Shots leave rings.** A slowed arrow, bullet or thrown thing drags a corkscrew of thin pale rings behind it through
  the air, each fixed where it was made, widening and fading. Stopped, the rings hold still and turn cold violet.
  A bullet first seen already suspended keeps its original heading and has the same wake behind it.
- **Fast feet kick up the ground.** Anyone running fast through slowed time (a speedster, mostly) sprays chips of the
  ground up behind them, and they hang in the air along the path.
- **Movers blur** (above), and a speedster wades (see [Superspeed](superspeed.md#hands-at-speed-while-accelerate-is-on),
  under Perception).

Everyone it reaches gets a quiet hint in chat, in grey italics, never naming who did it. Players who can't move in
time feel their body lag behind their thoughts ("Your body is still, but your brain seems to be moving faster than
normal... what's happening?"), or stop altogether when time is stopped, and when it is over they are told so ("That
was weird..."). Each has a few variants. Speedsters and time travellers only sense it ("Someone may be messing with
time."). The lines are in `en_us.json` under `time.heroesevolved.veil`.

While time holds you, a small note sits at the top of your screen (below any boss bars, and below a toast it would
reach under), cold violet when time is stopped ("You can't move... almost like someone is messing with time.") and
amber when it is slowed ("Your body won't keep up with your thoughts..."). It fades in as time takes you and out when it lets go, and the field notes at the top
of the screen wait until it is gone. The Guide's "When you're stuck" topic explains it.

**Those caught in it hear nothing of those moving through it.** Someone who moves in time (the one who bent it, a
traveller sharing it, a speedster at speed) can walk round you, place and break blocks and swing at the air, and you
hear none of it, as with their voice in voice chat. Nor do you hear anything played right beside their hidden body.
Players slowed together still hear each other, and everyone still hears time stop, slow and run again.

### Going back

A rewind (Rewrite the Moment, or a speedster's [Overrun](superspeed.md#overrun-outrunning-the-last-minute))
puts the world back at once, then sends back everyone it reaches, one by one:

- **Everywhere you have been.** Block changes, creatures that turned up, and items dropped are recorded
  within 64 blocks of where you are and of everywhere you have been in the time it reaches back. A block
  someone placed where you stood, after you had left, is taken away again.
- **Deaths are undone.** Your own (see below), and anyone else's that happened in reach: where you were
  then, where you are now, or anywhere along your way. They come back alive as they were at that moment,
  with what they carried, and what their death dropped (items and experience) is gone again. A player who
  is offline is put back when they next log in. In hardcore they play again instead of spectating.
- **The trip back.** Everyone the rewind reaches (you, anyone near where you are going back to, anyone
  whose death it undoes) is carried backward along the path they actually took, for up to one and a half
  seconds (three for Overrun), at most 6 blocks a tick. If that is not enough for the whole path, what is
  left is crossed in one cut at the end. Their view glides back along it under a violet edge, their
  controls do nothing, nothing can hurt them, and a violet trail streams along the way they came. Echoes
  of them appear along the path, newest first. Then they land as they were, with the flash and sound
  Rewind has always ended with.
- **What you wear goes back too.** Baubles in Curios or Accessories slots, a Traveler's Backpack on your
  back, and backpacks equipped with Backpacked are put back in the slots they were in at that moment, with
  what was inside them then, the same as your inventory. Something worn now that you didn't have then is
  gone again, so nothing is duplicated. If a slot no longer exists, what was in it goes into your inventory
  (or at your feet if that is full).
- **A backpack your death sent away comes back to you.** Undoing a death takes back the backpack it dropped,
  and one its Recall augment sent to a backpack shelf (on its way or already there), so you wear it again and
  the shelf stays as it was.
- **Across worlds.** History is kept through portals. If the path went through one, the trip goes back
  through it into the other world and on to where they were. Someone who logs out mid-trip lands first.
- **Bosses are too heavy in time.** A rewind leaves every boss and everything its fight is made of as it is:
  its health, its phase, where it is and its bar; its minions, hearts, knots and crystals; the shots it has
  fired; and the ground its arena stands on while the fight is on (the End's arena, the Ossuary, Sylar's hall).
  The same goes for the people of the story's scenes (the Frozen City, Level Five, the Asylum). You, your
  friends, what you dropped and the world around the fight still go back. A boss is never brought back, made
  twice or made to vanish by a rewind.
- **A fight that is over stays over.** A rewind can't reach back past the end of a boss fight (won, lost or
  called off) from in or near its arena, and none of its fighters can rewind across it anywhere, so its prizes
  and its outcome stand. It can't carry you into or out of a scene's own world either (the Frozen City,
  Sylar's hall, Level Five, the Ossuary, the Asylum). Either way the bar says why, and nothing is spent.

### Rewinding your own death

From Level 4, Rewrite the Moment can undo your death. For **fifteen seconds after you die**:

- The death screen shows **Rewind 15 seconds** with a countdown. Pressing it respawns you and, a tick
  later, rewinds: you're back where you stood fifteen seconds before you pressed it, alive, with the
  health, inventory and experience you had then. Or press **Respawn** and then the **Rewind key**
  while the fifteen seconds last; it does the same, even from another dimension.
- The longer you wait, the closer to your death you land: you always go back fifteen seconds from now.
- Everything you dropped when you died is un-made, as are the experience orbs. Drops sitting in a chunk
  that unloaded while you were away are refused when the chunk loads again, so nothing is duplicated.
  Nearby blocks, containers and creatures rewind as usual.
- It needs Rewind off cooldown when you die, and costs what the key does: 120 stamina and the full
  cooldown. A body just back from the dead rarely has that much stamina, so it overexerts (Weakness,
  Nausea and some damage) instead of failing. It is not offered during
  the time-travel story missions, and in hardcore it returns you to Survival.
- **In a boss fight** the fight waits for you while your death can still be undone: it doesn't reset or call
  itself abandoned, and the boss doesn't mend as if nobody were fighting. The rewind carries you back into the
  same fight, with the same boss as wounded as you left it, and you are one of its fighters again. The
  [life](the-asylum.md) that death cost against the Wither or the Living Seal is given back, and the chat says so.
  Dying in the Ossuary it is offered only while the Wither still fights. Your last life is not a death (it is the
  last light), so it is never offered then, and a rewind never gives it back.

Costs and cooldowns come from the stamina table ([Stamina and balance](stamina-balance.md)); the HUD shows final values. Still World stores at most 12 damage per player or 40 per mob, however long it is held. Ranges and level unlocks retain their configuration. Slow and Stop supersede one another. A field keeps to its own area unless the server lets it reach everywhere; inside it, blocks, machines, rain and blasts keep its time too ([Bent time](#bent-time)).

## Power combos

From Power Level 3, you and a friend whose power fits yours can strike as one: when a foe within 8 blocks of
you both glows gold, one of you presses **C** on it and the other presses **C** within 8 seconds. Each combo
costs you both 20 stamina and a minute's wait. Shift + C switches combos off and on. The rules every combo
shares are in [power-combos.md](power-combos.md).

| Combo | With | What happens |
|---|---|---|
| **Thousand Thunders** | Electrokinesis | You fold space open round the foe, six times; a copy of the electrokinetic steps out of each fold, and on one tick every one of them fires a bolt into it. |
| **Ice Age** | Cryokinesis | A clock under the foe races while the cryokinetic's ice grows up round it, age on age; you snap your fingers, the hands race back, the ice crushes in and bursts. |
| **Elsewhen** | Vibe | Vibe opens four breaches round the foe; you set a clock in each to another moment, the foe's own past selves step out and walk in on it, and every moment lands at once. |

## Optional skills

Learn and equip these through the inventory **Skills** button. The tree was rebuilt in November 2026 around the kit
rather than stat bonuses: every node now changes a move or ties two together, and no generic cost, damage or cooldown
nodes remain. Node IDs, points and key assignments carry over from the old tree.

**When they open.** A skill never opens before the move it changes, and what sits under it waits with it. Foreknowledge opens at Level 3 with Second Chance. Still Point works with Between Seconds, so Stillness opens at Level 1.

**Rank rewards.** Held Volley, Long Edge and Wider Era are no longer on the tree (December 2026): each only made one
move bigger, so that move earns it by use, at **Rank III** (75 uses), and points can't buy it. Their places hold three new
actives: Stopped Clock, Shortcut and Take It Back. A save that had bought one gets its point back. The move's card says
what its Rank III brings, and chat tells you when it comes.

| Rank reward (Rank III) | Earned by | What it does |
| --- | --- | --- |
| **Held Volley** | Stasis Seal | Your own shots wait in the seal too, and it reaches five blocks from its centre instead of three. Fill it with arrows, then throw them all at once. |
| **Long Edge** | Moment's Edge | Moment's Edge reaches 20 blocks and five enemies. |
| **Wider Era** | Fast Forward | Fast Forward also reaches every creature within 4 blocks of the one you aim at, each as friend or foe, and grows plants five blocks round you instead of three. |

One rule runs through it: **anything you hold in stopped time stores your blows.** A creature in your Still World,
your Selective Stasis, your Stasis Seal or your Moment's Edge doesn't feel your hits until it is let go, and then
feels them all at once.

### Stillness (stopping things)

| Skill | Kind | What it does |
| --- | --- | --- |
| **Still Point** | Passive | When you start Between Seconds or Still World, Fold Space costs nothing and waits on no cooldown while it holds, three times (the three come back at most once every 10 seconds). Hiro teleporting around a frozen room. |
| **Selective Stasis** | Active (21 stamina, 8 s) | Stop one creature you can see within 20 blocks for 4 to 5.5 seconds. Your blows on it wait and land together when time resumes. **Press again** to snap your fingers and let it go early (free). One creature at a time. |
| **Compound Interest** | Passive | Stored blows grow as they pile up: each adds a tenth to them all (up to 60% more), and a creature holds half again as much. |
| **Stasis Seal** | Technique (24 stamina, 10 s) | Frame a point up to 24 blocks away and seal it in stopped time for eight seconds. Shots that fly in hang there; enemies that walk in stop for two seconds (once each), and your blows on them wait. **Press again** to throw everything inside where you look (free). A seal that runs out lets its shots go on as they were. |
| **Stopped Clock** | Active (23 stamina, 18 s) | Step out of time for up to three seconds. A shell of stopped clocks closes round you: nothing can hurt, push or touch you, and you can't move, strike or use anything. Shots that reach the shell hang in the air round you, and whatever strikes it is stopped for a second. **Press any power key**, or wait, and time catches up: the shell breaks and every hanging shot flies back the way it came, yours now. Only the void and /kill reach you inside. |
| **Return to Sender** | Capstone | Shots you throw from the seal, or that Stopped Clock gives back, become yours, fly half again as fast and curve onto the enemy nearest your aim for two seconds. |

### Wayfinder (folding space)

| Skill | Kind | What it does |
| --- | --- | --- |
| **Behind You** | Passive | Fold Space aimed at an enemy lands you just behind it, facing it (round its side if its back is to a wall). Your next hit on it within two seconds lands 50% harder, or twice as hard if it is held in stopped time. |
| **Spatial Anchor** | Active (16 stamina, 3.25 s) | Shift + key plants a gold clock on safe ground. Press normally to return to it within 512 blocks (768 from Power Level 6, 1,024 from 10, 1,536 from 15, 2,048 at 20), bringing up to three companions beside you (the same ones Fold Space's Group Teleport takes), each in the same place beside you. **Each world keeps its own anchor:** one in the Overworld stays set while you are in the Nether or the End, and planting one there doesn't replace it. Pressed in a world with no anchor, it tells you which world yours is in. **From Power Level 10 it crosses worlds:** pressed anywhere, it takes you (and your companions) to the anchor you planted last, whatever world it is in, with no distance limit between worlds. The story's own places stay sealed. The destination survives relogging and death, and works however far off it is within your reach, loaded or not; it must be clear. |
| **Snap Shut** | Passive | The hole Fold Space leaves behind snaps shut: enemies within 3 blocks of where you stood are dragged into it, take 3 damage and are slowed. The **Singularity** hangs from this node. |
| **Moment's Edge** | Technique (27 stamina, 12 s) | Time stops for a heartbeat. You fold from enemy to enemy, up to three within 12 blocks (nearest first, then nearest to that one), cutting each for 2 + level and landing behind the last. They feel every cut at once when time resumes. |
| **Shortcut** | Active (24 stamina, 10 s) | Fold the space in front of your hand and strike the enemy you aim at, up to 20 blocks away, through it: a ring opens at your fist and another beside them, and the blow comes out of it. **Press again** twice within three seconds (free) to strike from the other side, then from above; the third strike also folds it to your feet (a boss is struck but stays where it is). Each strike deals 2 + half a point per level. |
| **Thousand Cuts** | Capstone | Moment's Edge cuts each enemy twice, and they stay stopped for two seconds after the last cut: every blow you add waits and lands with the rest. |

### Historian (undoing and hurrying time)

| Skill | Kind | What it does |
| --- | --- | --- |
| **Foreknowledge** | Passive | When you Rewrite the Moment or take a Second Chance, you remember who hurt you in the time you undid. For ten seconds a small violet clock marks each of them, seen only by you, and your hits on them land 30% harder. |
| **Second Chance** | Active (26 stamina, 20 s) | Turn your own clock back five seconds: where you stood, the health you lost and your fire. Inventories, blocks and everyone else stay as they are. Needs five seconds of history, and uses it up. |
| **Shared Hour** | Passive | Second Chance takes friends within 6 blocks (teammates, or players crouching) back through their own five seconds too: where they stood, the health they lost and their fire. |
| **Fast Forward** | Technique (21 stamina, 12 s) | Wind a creature's clock five seconds ahead (up to 20 blocks). An enemy suffers its next five seconds of burning, poison and wither at once, its effects run five seconds down, and it is left weary (Slowness II, Weakness); if you hold it in stopped time, its stored blows land now. A friend's harmful effects and fire run down instead, without hurting them, and the next five seconds of their Regeneration arrive at once. Aimed at nothing, crops, saplings and young animals within three blocks grow up. |
| **Take It Back** | Active (21 stamina, 14 s) | Wind one enemy you aim at, up to 24 blocks away, back four seconds. It stands where it stood then, the health it has won back since is lost again, and the helpful effects it found since wear off (harmful ones stay). It also loses its place: for two seconds it forgets its target, is slowed, and its blows don't land. A boss keeps its ground and its health and only loses its place, for one second. |
| **Era's End** | Capstone | Fast Forward on an enemy brings back every blow you landed on it in the last five seconds, at half strength, all at once. |

### Combos worth learning

- **Still World → Still Point → Behind You.** Stop the room, fold behind each enemy for free, and hit each one twice as
  hard (they are held in stopped time). Every blow lands when the Still World ends.
- **Selective Stasis → hits → Fast Forward.** Pile blows on the frozen target (Compound Interest grows them), then Fast
  Forward it: the stored blows land now, along with its poison and burning.
- **Stasis Seal (Rank III) + Return to Sender.** Fire a quiver of arrows into your own seal, then throw them all at
  one enemy.
- **Stopped Clock + Return to Sender.** Step out of time in front of an archer's volley; when time catches up every
  arrow curves back into the enemy nearest your aim.
- **Take It Back after a heal.** An enemy that drinks a potion or regenerates loses it again, and is put back where it
  stood four seconds ago, out of reach of the friend it was chasing.
- **Second Chance + Foreknowledge + Shared Hour.** Pull your group out of a bad five seconds, then punish whoever caused it.

### Signature: Singularity

Wayfinder's signature ability hangs under **Accelerated Force Mastery**, after Spatial Anchor (Level 10, 3 points, 51 stamina, 35 s cooldown). Space folds to a point where you aim (up to 24 blocks, held clear of the surface).

- **For five seconds** a black core with a photon ring and a turning accretion disk (hot gold inside, violet outside) hangs in the air. Every enemy within 10 blocks is dragged into a spiralling orbit, faster the closer it falls; anything within 1.6 blocks of the core takes 0.6 + 0.1 per tier every half second and is slowed. Hostile arrows and fireballs bend into it and vanish. Loose items and experience drift in. Dust is torn off the ground below (cosmetic only: no block is ever touched).
- **Then it collapses:** rings pinch to a point, a flash, and a shockwave throws everything within 8 blocks outward for 3 + 0.5 per tier (less at the edge). What it swallowed is set at your feet.
- Bosses feel 15% of the pull, knockback resistance weakens it, allies feel none, and creatures held in Selective Stasis or a cryo cocoon stay where they are.

## Story: The Way Back

The acquisition vision is Odessa at 6:14 PM on the Last Day, 103 years before [The Last Signal](the-past.md). The HUD reads **PAST · ODESSA, THE LAST DAY** there. It is played in two acts ([time-manipulation-intro.md](time-manipulation-intro.md)): the Last Day's ending held still, where you walk up to Sylar through a world that blurs the nearer you come and grab his sword with the Combo key; then thrown back to Ted's side minutes earlier, where you send Peter to save the man under the rubble, try to reach Ted and are burned back, and freeze his blast and run it all back to the beginning, Sylar's hand on Ted's shoulder. Five durable advancements appear in the vanilla Advancements screen and in the Journal as **The Way Back**.

1. **The Last Day** — stand in Odessa at 6:14 PM and escape the light.
2. **No One Left Behind** — carry a companion through space or share stopped time by touch.
3. **A Place to Return** — establish a spatial anchor.
4. **The Butterfly Effect** — successfully rewrite fifteen seconds.
5. **The Road Not Taken** — there were two of you, and you took both roads: swap into your other self (or wake in it).

### Going back

Whoever owns Space-Time and holds **Hiro's sword** (either hand) can go back to the Last Day's ending: the instant
before Sylar runs Peter through, held still. Time travel is a story event, not a power you can spend.
(While they hold it, the sword also adds 100 to their maximum stamina: [relics.md](relics.md).)

| When | What to do | What happens |
| --- | --- | --- |
| The first time in the world | Press **Freeze** (Shift + H) with the sword in hand, in a quiet moment (not mid-fight) | Time doesn't stop: the sword pulls you back. The press costs nothing. |
| Every time after | **Hold** Freeze two seconds with the sword in hand | A tap is still Freeze. Held, chimes rise; at two seconds Freeze gives way to the pull and what it cost comes back. |
| In the past | **Hold** Freeze two seconds with the sword in hand | Everyone in the past comes home. |
| After Sylar is beaten there | Nothing: the moment is finished | The sword never pulls again in that world; a hold says so. |

**Who comes.** Your allies online (your team), or if you are on no team, up to two other players at random. **A team of
three or more goes three strong or not at all:** at least three of you (you included) must be online and free to go,
and if so many crouch to stay that fewer than three would go, the pull fades. Nobody
else has to be there: you can go alone. Everyone being taken is warned three seconds ahead in chat, with a violet seam
behind them and a chime. **Crouch** during the warning to stay behind. Then you fold to each of them in turn, the way the
awakening's gather does, and land together.

**There.** You land at a street corner a block east of the avenue, south of the City Market. Up the cross street is
the Last Day's ending, frozen: Peter a stumble from his breach, Sylar at his back with the sword drawn, and beyond them
the wall of Ted's blast, held still. You only watch it, for now. Your powers rest until Sylar turns on you (below),
and nothing there can kill you. You
can walk anywhere in Odessa, except into the blast (below); walk up to the breach to see the stab close. Then the
moment plays:

**The frozen city can be broken and built in, the whole trip.** By hand before Sylar's fight, and with powers too once
it is on: anything from the street up breaks or goes up as anywhere, and drops nothing. Time is stopped, so what
breaks hangs where it bursts: its chips fly out, slow, and stop dead in the air, and they stay there until you go home
(or fall at once if the hold is lost and time runs). The road and what lies under it hold, and the bar says so.
Everything you broke or built is put back as the moment had it when everyone goes home.

| When | What you see |
| --- | --- |
| After 3 seconds | Up the avenue, out of a violet fold: **you**, the first time you came here (the awakening vision), with the friends on your team who are with you now. Your earlier selves walk up the road's edge, round the breach, to Sylar's elbow. |
| About 10 seconds in | They close round his sword hand. A flash, and they are gone, thrown back to Ted's side, where the awakening's second act began. |
| About 15 seconds in | The frame lurches, and the sword goes in anyway: Sylar runs Peter through, and Claire screams in Noah's arms. Then it holds again. |
| Straight after | Peter's hold breaks, and the Space-Time owner catches it: from now on **they hold the moment** (below). If they have come up to the breach they drop to one knee at once; anywhere else they hold it on their feet until they get there. |

**The breach is open, but not to you.** Through it you can see the stasis hall under Primatech, where everyone watched
that evening, and **your own past self** in it, frozen in the rows down the aisle, watching the breach (each of you has
one). You can't go through: walk into it and it turns you back onto the street, because the other side is a night you
have already lived. The nearer you come to your own past self as your earlier visit walks up the avenue, the more the
world swims: two of you are in one moment. **Don't touch your past self:** a hand on it (right click) makes the whole
frozen city lurch, with a warning in chat, and once the moment is held it costs the holder a large piece of their grip.

**The held blast still burns.** North of the breach, Ted's blast hangs still over the city. Walk into its dust and it
sets you alight and sears you every half second, harder the deeper you go, while its heat shoves you back out; nobody
gets more than two and a half blocks in. It burns everyone alike, fire-proof or not, friend or foe.

**Trying again.** If Sylar still stands when you come home (the hold gave out, everyone went down, or you came home
early), you are told how to go back: hold Freeze for two seconds with the sword in hand. You must be on solid ground in
the Overworld, out of water and out of harm for ten seconds; if the sword can't pull, it says why (the first press too).
**Sylar is beaten there once:** after a trip comes home with him beaten, the moment is finished, and the sword never
pulls anyone back to it again (the admin console's Reset opens it again). **In the fight** you
can run anywhere in the drawn city, but the breach turns you back and the frozen blast's dust burns and shoves you out,
as before the stab.

**Holding the moment.** From the stab on, the Space-Time owner keeps the moment still, and fights with everyone else.
On their feet, holding it drains their stamina; their powers cost stamina from the same bar. When the bar runs low they
drop to one knee, the way Peter knelt to hold the blast back, the sword fist drawn in to the chest and the other hand
on the forward knee, and catch their breath. Ordinary recovery stops while time is held. The numbers are set in
[stamina-balance.md](stamina-balance.md), "The way back's hold".

| What the holder does | What happens to the bar |
| --- | --- |
| **On their feet** (moving, fighting, using powers) | Drains: a full bar lasts about 36 seconds, at any Power Level (half again as fast with Sylar close on the avenue) |
| **Kneels**, anywhere on the ground (they kneel by themselves after a second standing still) | Refills: empty to full in about 30 seconds |
| Anyone touches their own past self | A fifth of the bar at once, and the grip slips |
| The bar empties on their feet | The body over-exerts, as with any held power (weak, and a heart and a half at a time) |

Below a fifth of the bar on their feet, the holder is told to kneel. They can't slow or stop time in the past: it is
already stopped.

**The grip slips** each time the bar falls past another fifth, and on each touch of a past self: the whole frozen city
lurches, the wall of dust and the fireball over ground zero shudder and come a block nearer, and everything hanging in
the frozen air trembles. The holder is jolted forward and catches themself on one hand. A full bar slips five times on
its way down, and by the last the dust has reached Peter, and its burning edge with it: a holder kneeling right at the
breach may have to shuffle back.

**When the hold gives out** (the holder's body gives out, or a blow that would kill them lands), time runs: the dust
comes down the avenue, over the breach and everyone in it, and two seconds later everyone is home, with *Not this
time... have to go back and try again...* in chat. Holding Freeze with the sword before then still takes everyone home
the gentle way.

**Coming home**, the Space-Time owner lands where they left and everyone else beside them (or where they
were taken from, if that was somewhere else). Logging out in the past, or the server stopping, brings you home the
same way. If the Space-Time owner leaves, everyone comes home.

It never starts while another scene (the awakening vision, the Last Day, the avenue) is in Odessa's city, mid-fight or
mid-combo; the pull simply doesn't come and Freeze works as usual. A viber may have seen the trip coming before anyone
went ([vibe.md](vibe.md), "Visions").

**After the stab, Sylar wakes in the stopped moment** (a short film; hold Sneak to skip) **and turns on everyone.** While the owner of Space-Time holds the moment, the real Sylar fights the
others across the frozen city, from the breach down the avenue to Primatech Paper ([sylar.md](sylar.md), "The second fight").
It touches the hold three ways: every time he reels or crashes, the holder gets 8% of their bar back with a chime; on
the avenue he reaches for the holder with a brass line, and if nobody cuts it a fifth of the bar is torn away and the
grip slips; and while he is on the avenue within 24 blocks of the holder, a standing holder's bar drains half again as
fast. **Everyone's powers work in this fight,** the holder's too, except slowing or stopping time, and so do blows,
food, bows and potions. Blocks can be broken and built from the street up (by hand or by a power; the road under it
stays), and everything changed is put back when the fight ends, as what Sylar breaks is. A holder on their feet
goes with the fight through the smoke; one kneeling stays where they are. The holder never drops to one knee in the
fight's sense: a killing blow on them still loses the hold. Their Trade Places on a
friend who is down lifts that friend at once. Once Sylar is beaten, everyone goes to Peter and takes him
home ([peter.md](peter.md)). What you do with Sylar himself comes later
([time-travel-plan.md](time-travel-plan.md)).

### Cracked time (after Sylar's death)

As Sylar dies at the End, Hiro's sword bursts off its hilt in his hands (the last cut: [the-living-seal.md](the-living-seal.md)),
is left a hilt wherever it is ([relics.md](relics.md)), and **cracks time for good**, for the whole world: anyone who owns Space-Time now or later (by the Formula, for one) is told once.

| What | Whole time | Cracked time |
| --- | --- | --- |
| The way back | The sword takes you into the past | **Closed for good.** The hilt can't open it, and the hold says so |
| Freeze (Still World) | Holds until you let go or your body gives out | Gives out after **5 seconds** at most; a fixed stop lasts **half** as long. Every 1.2 seconds it **stutters**: for a few ticks everything it holds moves, with a sound like breaking glass |
| Between Seconds (slowed time) | 3, 4 or 5 stamina a second | **Half as much again** (4.5, 6 or 7.5) |

The admin console's **Black hole** row can mend time (and crack it again) for testing; mending leaves the hilt a hilt.

Milestones can be earned out of order and survive death and relogging. Existing witnesses of the city receive its milestone on login. The bunker receiver offers directions to the Overworld relay ruins.

Future missions can query `TemporalStoryService.has(player, milestone)` to branch dialogue, gate evidence, or choose a mission stage. Flags are independent from telepathy's existing memory sequence and do not reset it. Suggested continuation: a telepath identifies a survivor's memory, the traveller records the meeting place, and the group revisits that record to discover who triggered the disaster. Existing successful power activations still attract Sylar's attention.

## Effects and multiplayer behavior

- Time reads as clockwork made of light, drawn in the same glowing style as the lightning so it shows in daylight:
  - **Fold Space:** the air where you stood pinches shut behind a fading echo of you (in your armour, holding what you held, like every ghost of you), a seam of light runs to where you land, and it opens there around a small clock.
  - **Between Seconds:** an amber clock face spreads under you and its hands crawl round, and it stays on that spot. A ring of amber light runs over the land round the field's edge, 128 blocks out, with a faint wall rising from it where you stand near it, and inside the field sand hangs in the air around you, barely falling.
  - **Still World:** the same clock in cold violet with its hands stopped at ten past ten, and the same ring and wall round its edge in violet; the amber wall sways slowly, the violet one doesn't move at all. Motes hang perfectly still around anyone inside. A blast set off inside hangs as a fireball (a white heart in a ball of fire rings, its flames frozen mid-reach, a thin violet ring round it); in Between Seconds a blast spreads as a cage of fire rings that grows from its heart, breaking blocks and striking creatures as it reaches them.
  - **Rewrite the Moment:** violet trails run backwards from now to then, and ghosts of you appear along the path, newest first, each caught mid-stride as you really were at that moment. You arrive as rings collapse onto you and the hands spin backwards.
  - **The Other You:** a small amber clock races over your heart while you press in, and a seam of light runs down
    your middle. Then it tears sideways: the other you slides out of you seen through, a sheet of violet threads
    stretched between you, and stands solid in a flash, with gold rings and clock faces stopped at ten past ten under
    you both. A small gold clock over its head, seen only by you, burns down its minute and turns violet for the last
    ten seconds. Every swap is a fold each way; a job sets a gold clock where you sent it, or a mark on the foe it fights.
  - **The Rewind dial:** the ghost of where you will land slides back along your path as the dial winds, playing your own movements backward as it goes.
- The skill tree speaks the same grammar (drawn by `TimeArt`), and every skill has its own pose in third and first person:
  - **Selective Stasis:** you thrust a palm out, and a cold violet clock closes round the target: a face under it and a
    small one over its head, both stopped at ten past ten, three ice rings caging it that never turn, and motes hanging
    perfectly still. Pressing again is a snap of the fingers; the clock cracks outward, its hands race on, and a gold
    slash bursts from the target for every stored blow. Anything a seal or Moment's Edge holds wears the same cage.
  - **Stasis Seal:** both hands frame a point ahead, and a sphere of stopped time hangs there, faint as glass, with a
    clock round its equator and still motes inside. Thrown, it bursts along your aim, and three rings fly after what
    it held.
  - **Behind You** and **Moment's Edge:** a crescent of gold light, ticked like a clock's rim, opens across each enemy you
    cut; the blade is drawn from your opposite hip and slashed out. Seams of folded space join each fold, and an echo of
    you is left at every spot you leave.
  - **Snap Shut:** violet rings fall in on the hole you left, three spiral arms wind into it, a dark core shows where
    space is missing, and it closes in a flash.
  - **Spatial Anchor:** a palm pressed to the ground plants a gold clock face that settles into the earth, its hands
    showing the hour of the day; recalling draws a hand to your chest like a pocket watch and flicks it open.
  - **Second Chance:** a hand at your chest turns a crown backward; violet rings close in on you from wide to tight
    while the clock under you spins backward.
  - **Foreknowledge:** a small violet clock with backward-spinning hands floats over each remembered enemy, for your
    eyes only.
  - **Fast Forward:** a crown twisted forward and flicked at the target. An enemy gets an amber clock whose hands race,
    ring after ring of years climbing up its body and sand pouring down; a friend gets a gentler gold one; growth spreads
    as rings over a wide gold face on the ground.
- Geometry is bounded and uses the shared detail setting/particle budget. No new audio files: imported Blink, Slow/Stop, and cinematic recordings are preserved.
- Time Stop and selective stasis also block movement and interaction packets. Frozen players cannot attack, use items, drop/swap items, or click inventory slots to bypass the effect. Spectators are excluded.
- Fields stop on death, logout, dimension change, suppression, or power removal. Frozen projectile velocity/gravity are restored; no permanent AI flags are written.
- Blink and anchor travel reject obstructed, burning, lava-filled (any fluid but water) or out-of-bounds destinations, so
  Fold Space works underwater; Blink also rejects unloaded
  ones. Looking up (12 degrees or more) with nothing to stand on under the crosshair, it looks for the ledge whose lip is
  nearest the crosshair, within about five degrees (1.5 to 6 blocks) and in plain sight, and lands there. The anchor loads its own chunks from disk first (they exist: someone stood there), so a far anchor works. Blink avoids generating chunks along its aimed path. Personal history is at most 25 samples per traveller.
- Fifteen-second rewinds retain the existing local recording limits and completeness checks. They do not promise recovery of unrecorded distant chunks. A large rewind costs in proportion to what it puts back: a villager meltdown's whole crater (160,000 blocks) goes back in about 0.6 s, where it once held the server for six minutes and a dedicated server's watchdog shut it down.

## Verification

`gradlew.bat runGameTestServer --init-script tools/rewind-gametest.init.gradle`

`SpaceTimeSkillsGameTests` covers the skill tree: Still Point's free folds, stored and compounded blows under Selective
Stasis, the seal holding and throwing shots and creatures, Behind You, Snap Shut, Moment's Edge's delayed cuts, Fast
Forward with Era's End, Foreknowledge, Shared Hour and the anchor bringing a pet home. The older suite includes anchor serialization/blocked arrivals, personal-state restoration without inventory changes, consumed history, real selective tick suspension, companion immunity, projectile release, open-air Blink/fall momentum, and idempotent story flags, alongside existing rewind and other-power regressions.

`GroupTeleportGameTests` folds a traveller with Shift through a friend in a world with PvP off, their wolf, a pig
in their arms, a pillager at their elbow and a pig a few steps off: the first three arrive where they stood beside
them, nobody inside anybody, and the other two stay. A plain fold moves the traveller alone, the anchor brings that
friend home, and with PvP on a stranger comes only by crouching.

`TimeSoundGameTests` walks and builds round a stopped player and a slowed one: neither hears the traveller's
footsteps, a block placed or broken, or a sound by their hidden body, while a second traveller hears it all; two slowed
players still hear each other; everyone hears the cues as time stops and runs again; and each client is told when time
holds them and lets them go. The veil preview (`tools/veil-preview.init.gradle`) photographs the note stopped and
slowed (`veil-9-stopped-note`, `veil-10-slowed-note`, `veil-11-note-gone`) and checks the caster's knock is unheard
while time is stopped.

`./gradlew runClient --init-script tools/time-skills-preview.init.gradle` photographs every skill into `build/time-skills-preview/screenshots/`.

Run `tools/verify-effect-geometry.ps1`, `python tools/verify-skill-content.py`, and `gradlew.bat build` for geometry, content, and packaging checks. Multiplayer feel and the new visual composition still need an in-game playtest.
