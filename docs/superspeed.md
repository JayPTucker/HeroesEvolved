# Superspeed

> **An old-world power (1.0).** This is how it plays and looks today. It is not a model for 2.0's powers, whose bar is
> [animation-guide.md](animation-guide.md).

A new unique ability set (`heroesevolved:superspeed`) combining the movement and reaction theme of [Heroes' Enhanced Speed](https://heroes.fandom.com/wiki/Enhanced_Speed) with Flash-inspired golden lightning, rapid strikes, and a running whirlwind. Enhanced Speed informs the contact rescue, brief wall traversal, and resistance to slowed time while already moving. This is a bounded Minecraft adaptation, not literal intercontinental or faster-than-light travel.

## Reworked kit (Daphne Millbrook and the Flash)

Daphne Millbrook said the world stops when she runs; she was also a thief who could be gone and back
before you blinked. The kit keeps the Flash's golden lightning and adds her blink.

### Momentum

Running builds **Momentum** (0 to 100), shown as a gold ring under your ability keys, with the number in the middle,
notches at 30, 50, 60 and 80, and pips under it for your run-speed setting. It flashes at 100. Beside it, only when they
have something to say, sit rings for Overrun, friction heat and burnt skin.

| Momentum | What happens |
| --- | --- |
| 30 | Blitz can spend 30 for harder blows |
| 50 | Lightning crackles over your body as you run |
| 60 | You **buffet** enemies you run past: 2 damage, thrown aside, once a second each |
| 100 | You **break the sound barrier**: a boom, and a cone of white rings behind you |

No amount of Momentum takes you **through** a wall: a wall you run into fast enough you
[run up](#wall-running), and Blitz needs a clear path to its target.

**Letting go skids you to a stop.** Release Forward while running at 10 blocks a second or more and you
don't halt dead: you turn side-on like a hockey stop, crouch and lean back from the run with one hand
dragging on the ground, and slide to a halt (about half a block from a slow run, four flat out). Dirt
flies up at your hand and scorched skid marks are left behind. Press Forward again, hit a wall or take
off and the slide ends at once. If you let go in mid-stride, the skid starts when you land.

**Sudden stops** throw a gust. Come down from a run of at least 18 blocks a second (with 40 or more
Momentum) to a third of that pace in a tick or two, by letting go of the keys or by running into
something, and the air you were dragging keeps going. It rushes on past you in pale streaks and
spreads, a bow wave of pressed air rolls ahead, skid dust billows forward off your feet, grit is
flung on, and two scorched skid marks lie behind you, glowing for a moment. Anything within 4.5
blocks is shoved back a couple of blocks, hardest straight ahead; it does no damage. Players are
only shoved where PvP allows it. Bursts (Blitz, Lightspeed, dashes) do not count as stops, and nor
does meeting a wall you run up.

At 50 or more, your next real punch is still the charged strike. Ability hits never spend it.
Lightspeed spends all your Momentum.


### Hands at speed (while Accelerate is on)

- **Impact punches.** A real punch thrown while running lands with your actual speed behind it: from
  about 12 blocks a second up to full force at 40. That's up to 10 bonus damage against mobs (2.5
  against players), plus a shockwave, a camera jolt, and the target blasted along your running line. A
  mob that hits a wall while flying takes up to 6 more. Each target can take one impact every
  half-second, and every impact costs you 15 Momentum. This stacks with the 50-Momentum charged strike.
- **Rapid punches.** Your weapon recharges three times faster. Hold attack on an enemy to punch every
  few ticks without waiting out its flinch. Every blow after the first in a flurry does half damage
  (a third against players).
- **Catch.** Right-click a projectile in flight within 7 blocks to catch it out of the air
  for 2 stamina. Arrows and thrown items go into your inventory. Fireballs
  become fire charges; wither skulls disappear. Tridents, rockets and wind charges are recovered too.
  Perception also lets you catch shots it slows, including TaCZ bullets and your own shots,
  while Accelerate is off. Slowed bullets glow and return matching ammo when caught.
- **Perception** (a skill on the Perception path) slows everything within 128 blocks of where you start it to a third of its speed, or a sixth with
  Flash Time. The field stays on that spot while you run (out of it, if you like), and whoever comes into it slows as
  they cross the edge; a ring of gold light over the land marks where it ends. The server can change its size or make
  it reach everywhere (see [Where a field reaches](space-time-manipulation.md#where-a-field-reaches)). It lasts **as
  long as you pay for it**: 14 stamina to start, then 3 a second (2 with Long Perception, its Rank III reward), and your stamina doesn't
  recover meanwhile. Press its key again, or Shift and its key, to end it; past an empty bar it [over-exertion](stamina-balance.md#over-exertion)s until you do, or your body gives out.
  The action bar shows what it costs and how long your stamina will last at that. Other players in the field move and
  recharge attacks more slowly, and their screens take a faint amber cast, so they can tell time is being slowed.
  Projectiles, including your own arrows and TaCZ rounds, slow down once fired and keep moving even with Flash Time.
  Starting it sends a pulse of lightning off your body: a flash at your chest, bolts racing out along the ground and
  gold rings opening after them. Your hands stay free (punch, catch and use items as usual), and Accelerate stays on
  at its full pace. Perception has gold clock rings, hanging sparks and a slow heartbeat. It sounds as Between Seconds
  does, for everyone it reaches: a rush as time slows, a hum looping while it holds, and time snapping back as it ends
  (see "How slowed time sounds" in [Space-Time Manipulation](space-time-manipulation.md)).
  It bends the world the way Between Seconds does: dust rises and hangs, rain slows, particles drift, fuses burn
  slowly and shots drag rings through the air (see [Bent time](space-time-manipulation.md#bent-time)).
    - **Running in thick air.** In someone else's slowed time (another speedster's Perception or anyone's Between
      Seconds) a speedster at speed is still fast, but not as fast: the air drags at you as water would, and you keep
      55% of your speed (40% in stopped time). Your own Perception never slows you, running or walking; standing in
      someone else's slowed time you are slowed like anyone until you break into a run. You wade: a ripple spreads across the ground from each footfall,
      rings of air peel off your body behind you, the air piles up ahead of your shins like a bow wave with a V of wake
      opening behind, and your feet kick the ground up into a spray that hangs along your path.
    - **Join someone else's time.** When another speedster's Perception or a traveller's Between Seconds or Freeze
      holds you (an empath's borrowed one too), press Perception without Shift: you move in it at your full pace, frozen
      or not, with its clock under your feet, at no cost. You move in every other field you walk into, keep moving when
      one of them ends, and are held again when you press Perception again or the last one ends. See
      [Joining someone else's time](space-time-manipulation.md#joining-someone-elses-time).
    - **A blur to everyone.** Everyone sees you run in slowed time as a smear of faint gold afterimages, left every so
      far you travel, so the faster you go the more of them there are (about one a tick at full speed).
    - **Too fast to follow.** Ordinary mobs keep targeting the position where you entered Perception. Their attacks,
      gifted casts, body animations and bound power effects slow with them. Gifted Superspeed and Space-Time mobs can
      still track you and keep their own pace. Tracking returns when Perception ends.
    - **Share your pace from Power Level 10.** Activate Perception, then right-click a player or passive creature (such as a
      villager or animal) within normal interaction
      reach. They move normally, see you moving, and can speak with other temporal perceivers until Perception ends.
      Gold lightning flows around their waist like a waterbender's reservoir: a broad amber halo, a gold orbit and a
      thin white-hot core, with bright heads racing around it. Only temporal perceivers see it. Several players can
      join; the invitations end on power loss, death, logout or dimension change too. Passive guests think, move and animate
      at your pace until Perception ends; right-clicking a villager to share takes priority over opening trades.
    - **Voices drag.** Anyone caught in your Perception keeps talking, and is heard slower and deeper for as long as
      it lasts, as in Between Seconds; nothing they say is cut off. Superspeed and Space-Time users, Mimics channeling
      either, and invited players hear each other plainly under the usual range and privacy rules. When Perception
      ends, any dragged speech still waiting fades out quickly; the voice chat's Fading voices slider controls how
      dragged voices sound. See [shared time and voice chat](space-time-manipulation.md#faster-than-time).
  - **Nobody sees you move.** Everyone else sees you standing perfectly still where you started, and your real
    body, name and shadow are hidden from them, along with any lightning or trail near you. Only players with
    Superspeed or Space-Time (or a Mimic channeling either) see you as you are. You see a faint copy of yourself
    on the spot.
  - **Ending it.** Back on your spot, nobody notices a thing. Anywhere else, the still figure vanishes in a blur
    of afterimages, a gold streak and a gust of wind, and you are wherever you really are.
  - **A hint in chat.** Everyone else gets a quiet grey line when it starts and when it is over (see
    [Faster than time](space-time-manipulation.md#faster-than-time)); other speedsters and time travellers only
    sense that someone is bending time.
- **Lightning Throw** now uses your own gold lightning.
### Abilities

| Key | Tier (Level) | Ability | What it does | Cost / cooldown |
| --- | --- | --- | --- | --- |
| G | 1 (Level 1) | **Accelerate** | Toggle, then sprint. Scroll while sprinting to adjust speed. Walk or crouch for precision. Press again to stop. | Free; 3 stamina per running second |
| H | 1 (Level 1) | **Blitz** | Rush the enemy you look at, up to 12 + 2 per tier blocks, and land four blows in a fraction of a second. **Press again within a moment** and you are already on the next enemy within 10 blocks, up to the tier in extra links (six enemies at tier 5). 30 Momentum makes every blow 2 harder. With no one in sight it is a straight **dash**, the old Quickstep. | 14 / 2 s; chained presses are free |
| Z | 2 (Level 3) | **Snatch** | In one blink, take every dropped item within reach (up to 16 stacks), pluck enemy shots out of the air (arrows go in your pocket), and take the weapon from the hand you look at. Another player's weapon is knocked to their feet instead. An afterimage holds your place: to anyone watching, you never moved. | 20 / 10 s |
| X | 4 (Level 10) | **Cyclone** | Run rings around where you stand for three seconds. You are seen out on the ring, running laps, not standing in the middle, and your view pulls back so you can watch yourself run them. The wind drags enemies around and up, flings their shots away and hurts them every half second, then throws them all up and out. **Hold the key** for nine and a half seconds and the ring rises into a **tornado** (see below). **Scroll** while it runs to set its speed (1 up to your fastest run setting, starting at your current one): at **1-2** it's a **vacuum** that drags the air out of the ring: whatever is caught is held where it is and burns out, its breath is gone within a second, and from then it **chokes every half second** (drowning in the air, through armour), a white breath torn from its mouth into the eye. The undead and anything else that doesn't breathe are torn at by the falling pressure after the same second, and even a tapped three-second vacuum chokes what it holds. It never rises (held, it lasts up to ten seconds for stamina each second); at **3 and up** it's the wind, harder the faster, and rises when held. Slow an unanchored tornado back to 2 and it comes down into a vacuum. It never rises round a radioactive player or a villager in meltdown. A ring on the HUD shows its speed: VACUUM, WIND, TORNADO or NO LIFT. | 30 to start + 4/s while active / 12 s |
| Shift + X | 4 (Level 10) | **Wind Arms** | Spin both arms out in front so fast they become two funnels of wind, for as long as you hold the key (up to three seconds). **Look ahead** and everything in front of you, out to 14 blocks, is blown away (harder the closer it is): creatures, dropped items, primed TNT and TNT minecarts. Shots flying into the funnels are turned round, blown back the way they came at their own speed, and become yours: arrows, potions, a ghast's fireball (back at the ghast), a wither skull, an EMP grenade, and TaCZ bullets and explosive rounds, which are caught even though they cross the whole funnel in a single tick. A shot from behind still hits your back, and your friends' shots pass. A puff of air and a gold streak show where each one turned. Clouds are carried off: a lingering potion's or dragon's breath cloud drifts away and thins until it is gone, and smoke (a smoke bomb, a campfire, an explosion's smoke) and any other particles in the funnels are torn out into a plume and fade within three seconds; pointed down, the downdraft throws them out in a ring. It does no harm and puts out flames. **Look down** (more than about 45 degrees) and the funnels lift you up to 7 blocks off the ground, where you hover, drifting the way you face; let go and you float down. | 12 to start + 4/s while held / 4 s (its own cooldown, separate from Cyclone's) |
| V | 5 (Level 15) | **Lightspeed** | Streak up to 48 blocks forward along a clear path. Everything on the line takes 8 + tier + Momentum / 5, is set alight for two seconds and is thrown aside. You leave a scorched scar and a sonic boom where you stop. Spends all your Momentum. | 50 / 45 s |

### Cyclone and its tornado

Your real body runs laps of the ring. Enemies can hit you where they see you running. The runner wears your
skin, armour, held items and cape, leans into the run and toward the eye, with fading afterimages strung out
behind it. The laps follow the ground: a rise or dip of one or two blocks from where you started is run up and
over, and you run straight across a deeper hole. A wall taller than that, fire or lava ends the Cyclone safely. A gold trail with lightning jumping off it follows the runner.
Pale bands of wind are dragged round after it, and dust and grit circle the rim.

- **Your view.** For the whole run, ring or tornado, your view glides back out of your eyes to stand behind the
  ring, about 15 blocks back from its middle and 7 up, so you watch yourself running it. It turns when
  you turn. When the ring rises into a tornado, the view glides further out and up with the funnel (about 26
  blocks back and 12 up once it is full height), so you see the whole funnel, what it has caught and your runner
  at its foot. When the run is over (or you step out of an anchored tornado) the view stays a moment on the end of
  it, then glides back into your eyes. A containment run is watched the same way.
- **Faster settings look faster.** The speed you scroll to is the speed you run, and you can see it:

  | Setting | Laps | What you see |
  | --- | --- | --- |
  | 1 | a little under one a second | a short gold trail, a few afterimages, a slight lean |
  | 3 | about one every three-quarters of a second | the trail a third of the way round, a string of afterimages |
  | 6 | nearly three a second | the trail all but a full ring of light the height of your body, afterimages most of the way round, a hard lean, torn air streaking past, a bow of pressed air ahead of you, lightning crawling over you and the track glowing hot and scorched |

  Your legs blur, the wind bands, dust and grit are dragged round faster, and the rush of the wind climbs in pitch.
  Each step up leaves a gold boom ring hanging in the air where you broke into the faster pace; each step down
  throws a skid of dust off your feet. The speed never jumps: you speed up or ease off over a fraction of a second.

Keep the key held for **9½ seconds** and the ring **rises into a tornado**. A quick press still makes a three-second ring:

- **Its shape.** The funnel stands on a slim foot inside your ring, pinches to a neck a few blocks up, and
  flares to a lid of storm cloud 26 blocks up and 11 across. It is billowing dust and cloud that turns faster
  near the ground, with streaks spiralling up its wall, your gold lightning wound up inside it, and debris
  carried up it.
- **It draws things in.** Creatures and loose items out to **24 blocks** are dragged in along the ground,
  swirling, faster the closer they get.
- **It carries them up.** Whatever reaches the funnel is whirled round its wall and carried up it to about
  12 blocks, taking 2.5 + tier / 2 every half second, with no fall damage while it is carried. Shots are
  thrown out.
- **It leaves them no air.** Anything that breathes loses its breath inside it (a player sees their bubbles
  drain) and then drowns in the air every half second until it is let go.
- **Hold it to anchor it.** Cyclone costs 4 stamina a second from the start, including the low ring and vacuum. Keep holding for **three seconds after it
  rises** and it is anchored with a roll of thunder. Let go then and you step out of it,
  free to move, while it stands on its own until **thirty seconds** after it rose. The anchored tornado
  still drains your stamina. Let go before anchoring, or let your body give out from [over-exertion](stamina-balance.md#over-exertion) at any point, and it comes down at once.
- **Coming down.** It lifts off the ground and thins away from the bottom up, and everything it carried is
  thrown out of it from wherever it was, so the fall does the rest.

A quick press is still the three-second ring. The server's wind and the drawing share one shape
(`TornadoShape`) and one wind (`TornadoWind`), and Flight's Tempest uses the same tornado in the sky's colours.

### Running the heat out of a radioactive player

Press the Cyclone key (X, tier 3 and up) with a radioactive player within 10 blocks who is running **Hot**
(40+ Core) or about to blow, and instead of a Cyclone you run rings round *them*, about twice as fast as a
Cyclone, 4.5 blocks out (6.5 while holding a blast in, to keep clear of it). Your runner circles them inside a spinning wall of gold light, and their heat is dragged out on the wind:
orange streams spiral out of their body to the wall, with green motes pulled after them.

- **Cooling.** While they are only Hot, every tick of running carries a point of Core out of them, until they are
  cool (10 Core) or ten seconds pass. Let go of the key and you stop.
- **Containment.** If their containment is failing, or the blast is already charging (theirs or an involuntary
  meltdown), the run **holds it in**: neither the warning nor the charge runs down while you run. Hold it for **ten seconds**, while it builds all the way to the moment it breaks (the wall of light
  grows denser and taller, rings of pressure close in on them faster and faster, gold lightning leaps from the wall to
  them, the ground shakes harder and the wind climbs), and it is **defused** with a cold shock rolling out over the
  ground; their Core settles at 30. Once you are containing a blast you can't let go.
- **The cost.** The heat you carry is paid in stamina: 1 stamina a unit at tier 5, 1.8 below it. When your stamina
  runs out you overexert and the heat burns you instead (0.15 health a unit at tier 5, 0.4 below it). A full
  containment carries 120 units (1.2 a tick): a tier-5 runner with stamina to spare comes out unhurt; a tier-4 runner at full
  health and stamina barely lives; one already drained does not.
- **Burning away.** If the heat would kill you, it has beaten you, but you take the rest of it with you: **the
  blast stops at once**, and their Core drops to nothing. Your runner keeps running the ring as they burn: their body
  glows white-hot and cracks with gold light, then comes apart from the head down, each glowing cube left behind on
  the ring where it broke off, drifting up on the heat and cooling to ash. They slow as they go, and the last of them,
  their legs, crumbles where they come to a stop. Nothing can hurt you while you burn, and you die only when it is
  done, about five seconds after the heat beat you. The death message reads that you burned away holding back a
  meltdown.
- **The climb.** The strain is back-loaded: you carry little heat at first and nearly four times as much by the
  end (the same 120 units in all), the shaking and the hum quicken in the last quarter, a heartbeat thuds under them,
  and the wall comes to a head: lightning everywhere, a white-hot core and a pillar of light. Halfway, you're told to
  hold on.
- **Burning away where you broke.** A runner who burns away stays where the heat beat them: if whoever they were
  holding is carried off meanwhile, the burning body doesn't follow.
- **Dying doesn't end it early.** In the suit, if the heat would kill you mid-hold, your body gives out but you run
  on: nothing can hurt you, you pay nothing more, and you burn hotter and hotter until the ten seconds are up. Then the
  heat takes you, and you take the blast with you.
- **The suit.** Holding a blast in needs the whole **velocity suit** (see
  [Meltdowns, friction and the suits](protective-suits.md)). Without it the friction and the radiation go straight
  through you: you burn up on the ring, harder and harder, for three and a half seconds, then burn away, and the blast
  goes on. In the suit you carry only 60% of the
  heat. Cooling someone who is merely Hot needs no suit.

### Friction

Faster than about 37 blocks a second (run settings 5 and 6, or a lower one with plenty of Momentum) your body heats
from friction, and Lightspeed adds a burst of it: smoke, then flames at your feet and your skin scorching away, then
burns every half-second until you ease off. It cools in a second or two at ordinary speeds. A **Cyclone** heats you by
its speed setting, not by how fast its laps carry you: a vacuum or any slower wind builds none, the setting one below
your fastest heats slowly, and your fastest about as fast as a hard run (a tapped ring smokes but doesn't burn; holding
it there for a tornado starts burning after about four seconds). Each piece of the velocity
suit keeps a quarter of it off; the whole suit, all of it. A **heat ring** beside Momentum shows the heat climbing toward
the scorch and burn notches, and a **skin ring** how much of your skin has burnt away. Your body heals a little on its own (faster at
higher tiers, paid for in hunger) and your burnt skin grows back in a few seconds. See
[Meltdowns, friction and the suits](protective-suits.md).

### Overrun: outrunning the last minute

Speedsters with **run speed 5** (tier 4 and up) can run so fast they overrun time, but only while running at **speed 5 or 6**:
at a slower setting the charge never builds, and you're told to scroll up. There is nothing to press.

1. **Run flat out.** With Accelerate on, sprint at 20 blocks a second or more with at least 90
   Momentum. A corner or a jump is forgiven (half a second); easing off for longer lets the charge fade.
2. **The wake** shows after about eight seconds flat out. Violet and gold streams braid along the
   path you just ran, a clock face turns backward at your feet, faster and faster, and glints are shed
   behind you. Near the end, rings in the air ahead rush at you.
3. **The breach** opens after twenty seconds. A ring of light appears in the air thirteen blocks ahead,
   with the clock's marks round it and its hands spinning backward. A tunnel of rings leads down into
   it and the air streams in. For three seconds it comes on toward you.
4. **Run through it** and you go back **a minute**. The world snaps back at once: everything within 64
   blocks of where you stood then, and of everywhere you have been since, is as it was. That covers blocks
   (placed or broken, even after you left the spot), chests, creatures, and people with what they carried.
   Things that turned up since are gone. **Deaths are undone**: yours, and anyone else's in reach. They come
   back alive as they were, and what their deaths dropped is gone again. Then everyone it reaches is
   **carried back through their own minute**: you first, gliding backward along the way you ran for three
   seconds under a violet edge, with the rewind's violet trail streaming along it. If you went through a
   portal in that minute, the trip goes back through it. Anyone else it reaches does the same along their
   own path. Then you all land as you were. See
   [Going back](space-time-manipulation.md#going-back) for the details, shared with Rewrite the Moment. Where you left, the breach
   slams shut in a flash and a ripple of time spreads out. Where you arrive, a column of light comes
   down and a ring of wind runs out over the ground. Ripples of time spread and lightning crosses the
   ground. Light is drawn into you, and a clock face under your feet spins its hands backward and winds
   down to rest. The action bar reads *One minute ago.*

**On the HUD**, a violet ring beside Momentum says where Overrun stands: the time left in the middle (*7m*, then
*42s*) while it cools down (or while it is still gathering its minute of history, after logging in or after the last
one); *OK* when it can charge, then a ring that fills as you run flat out, flashing *GO* once the breach is open.
Below Power Level 15 the ring only appears while you run flat out, with a dim *15* to say it needs Power Level 15.

Ease off while the breach is open and it closes; the wake drops back to where it first showed. Overrun
needs a full minute of history (none after logging in). Dying or going through a portal ends the run,
but not the minute behind you, so you can still go back into it: past your own death, or back through the
portal. It works once every ten minutes. Your Mastery, cooldowns and powers are never rolled back.
It does not work in the Odessa vision.

The history is the one Time Manipulation's Rewind keeps (`TimeRewindBlocks`, `TimeRewindEntities`,
`TimeRewindContainers`, `TimeRewindPlayers`), sampled once a second and kept for 64 seconds instead of 16;
the trip back is `RewindTravel`. Like Rewind, it also rolls back other players within reach.

The old Quickstep lives on as Blitz with no target. Lightning Flurry became Blitz's flurry, and
Whirlwind became Cyclone. Redline is replaced by Lightspeed, and by Momentum itself, which now does
more on its own.

**Evolved trial:** run 20 km (20,000 blocks) with Accelerate.

**Run speed.** Scroll up or down while sprinting with Accelerate to move one setting at a time. The HUD above Momentum shows your selected speed and the number of settings you have unlocked. Accelerate starts at your fastest unlocked setting. The wheel selects hotbar slots normally when Accelerate is off or when you walk or crouch. Your selection is ready when you sprint again with Accelerate on.

| Setting | Unlocks at Power Level | Base sprint multiplier |
| --- | --- | --- |
| 1 | 1 | 2x |
| 2 | 1 | 4x |
| 3 | 3 | 5x |
| 4 | 6 | 6x |
| 5 | 10 | 7x |
| 6 | 15 | 8x |

Sprint movement uses native synced attributes. Running builds Momentum, adding up to another 2x to the selected speed. At least 50 Momentum empowers the next direct attack, consuming the charge for up to 12 bonus damage against mobs or 4 against players. The flurry deals 60% base damage against players. Other ordinary movement modifiers still apply. Camera expansion is capped at 1.12x to avoid extreme speed-induced distortion. While Accelerate is on you step straight up a full block (or a block and a slab) without jumping, sprinting or not. Running, you go up stairs (and staircases of full blocks) at your running pace, as many steps a tick as your speed carries you (up to eight), instead of stumbling up one step a tick; a wall more than a step and a half high still stops you. Run off a ledge of up to about two and a half blocks and you drop straight onto the lower ground, keeping your run, instead of hanging in the air; deeper drops fall normally. You take **no fall damage** while Accelerate is on. If you are on fire, half a second of running flat out (0.6 blocks a tick or more) fans the flames out, with a puff of smoke; it does nothing in lava.

At **level 3**, sprinting with Accelerate supports your feet on the water surface using matching client/server collision. This includes flowing water and water plants.

- **Dodge and steer on it.** Skid dodges (A, S or D), strafing, backing off and punching all keep you up while you
  are still moving: the run on the water only ends when you stop with no key held, crouch, or turn Accelerate off.
- **Climb back on from a swim.** In the water, hold Forward and Sprint and swim up (or jump): once your feet are within
  about a block of the top, you burst out onto the surface with a splash and run on. You can't climb out under a
  ceiling, from deep down (swim up first) or while crouching.
- It does not support lava running or catch long falls.
- **You leave a wake.** A tall, narrow tail of water kicks up off your heels and curves away behind you, foam curls off
  either foot, and every footfall leaves a small splash and a ring. It grows with your pace: about a block high at the
  lowest setting, three and a half flat out. Your lightning shines gold on the water under you. Running on from the
  shore, or landing from a jump, throws up a crown of spray; a hard turn throws the outside higher. Everyone nearby sees
  and hears it, it is only for show, and your Particles setting thins it. In your own view from behind it is kept clear
  of the camera.
- **Stop dead** and the water you were running with goes on without you: a wave rolls out ahead, in place of the dust and
  scorched skid marks a [sudden stop](#momentum) leaves on land. Then you sink, with a splash.

### Wall running

Run into a wall at **25 blocks a second or more** and you don't stop: you run straight up it. Below that
pace a wall stops you as it always has. Run-speed setting 1 never gets there, setting 2 does once you
have about 25 Momentum, and setting 3 (Power Level 3) and up get there as soon as you are up to speed.
What counts is how fast you were really going over the last few strides, so a run-up matters: a step
off a standstill climbs nothing. Measured off a sixteen-block run-up: setting 1 stops at the wall, setting 3
climbs about 13 blocks, setting 6 about 22.

The faster you hit it, the higher you go:

| Pace at the wall | How high the run carries you |
| --- | --- |
| 25 blocks a second | 8 blocks |
| 30 | about 12 |
| 40 | about 19 |
| 50 | about 27 |
| 57 or more | 32, the most |

- **Up the face.** You lean out from the wall with your feet on it, fists pumping, each step kicking a
  puff of the wall's own dust and leaving a gold streak and afterimages of you, leaning as you were;
  the last couple of blocks of your height slow you down.
- **Over the top.** Reach the top and you slap a hand on the lip and vault over it, landing running.
  If the cliff steps back to another face just beyond the lip, the same climb carries on up it.
- **Out of height.** Run out of height before the top and you backflip off it with a boom against the
  stone, away from the wall and up.
- **Jump** at any point to kick off the wall the same way; **let go of Forward, crouch or look away**
  (more than about 70 degrees) to drop off it. A ceiling ends the climb too.
- **What counts as a wall:** something more than a step and a half high (anything less you just run up
  as a step), with room above your head to climb, that you meet roughly head on (within about 50
  degrees). A wall beside you or met at a glance stops you as before.
- **One climb per run-up.** Touch the ground again to climb again.
- It costs nothing extra: the climb is part of the run, so Accelerate keeps paying its usual stamina,
  your Momentum holds all the way up, and you take no fall damage dropping off.
- Any wall, however thin and however fast you are, is run up: speedsters don't pass through walls.
- Not in water, while flying or gliding, or while riding something.

In first person your view never tips: you see your fists pumping at the bottom of the screen and the
wall sliding down past you. Everyone else sees your whole body lean out from the face.

Running with Accelerate costs only **part of vanilla's sprinting hunger**, less as you grow into the power:
60% at Power Level 1, falling evenly to 15% at Power Level 20 (vanilla charges by the block, and at fifty
blocks a second it would empty a full bar in about twelve seconds; Accelerate is paid for in stamina). At
Power Level 15, where Overrun opens, the twenty-odd seconds flat out it takes cost about nine food points,
under half a bar. Momentum only fades once you have really
stopped: a tick with no step while you are still running (moves arriving unevenly from the client) costs nothing.

While **Accelerate is enabled**, edible food is consumed **four times faster**, even when standing still. A normal 32-tick meal takes 8 ticks (0.4 seconds). Nutrition, item consumption, and food effects stay normal. Disabling Accelerate restores normal eating speed immediately, including during a meal. Bows, potions, milk, and other non-food uses are unaffected.

## Fighting style: Blur Boxing

With no weapon or tool in hand you fight in the Blur Boxing style on the shared fighting-style controls (see [fighting-styles.md](fighting-styles.md#blur-boxing-superspeed)): three-blow jabs, a Blitz that closes the gap and skids to a stop in front of the foe, a Skid Sweep, Skid Turns (left and right: a low sideways slide braked on one hand), a Skid Stop (back: thrown backward onto one knee, sliding to a halt), and Too Slow, a barrage from afterimages circling whoever you evaded.

## Skill tree

Three paths of six skills, plus the Signature, Lightning Round: nineteen in all. Each path opens with a passive, an
active skill and the passive's Mastery, then two techniques and a capstone. Costs and cooldowns are in
[Stamina and balance](stamina-balance.md).

**Rank rewards.** Lingering Mirage, Charged Throw and Long Perception are no longer on the tree (December 2026): each
only made one move bigger, so that move earns it by use, at **Rank III** (75 uses), and points can't buy it. Their places
hold three new actives: Special Delivery, Delayed Reaction and Close Call. A save that had bought one gets its point
back. The move's card says what its Rank III brings, and chat tells you when it comes.

| Rank reward (Rank III) | Earned by | What it does |
| --- | --- | --- |
| **Lingering Mirage** | Speed Mirage | Your copies run for ten seconds instead of six. |
| **Charged Throw** | Lightning Throw | The bolt chains to two more enemies near the first. |
| **Long Perception** | Perception | Perception costs a third less stamina a second to hold, so it lasts half as long again. |

| Path | First three | Technique, upgrade, capstone |
| --- | --- | --- |
| **Courier** | **Efficient Stride**: activation costs 10% less → **Reflex Focus** (active): for six seconds you sidestep an incoming shot when there is a clear path, 3 stamina a dodge, at most one a second. It does not stop melee, blasts or falls → **Efficient Stride Mastery**: another 15% (25% in all) | **Speed Mirage** (active): three copies of you tear loose and run for six seconds; mobs within 16 blocks hunting you go after them instead, and a hit dissolves a copy → **Special Delivery** (active, 24 stamina, 12 s): seize the enemy you look at, up to 12 blocks away, and run it up to 16 blocks the way you face along a path you both fit. You drop it there for 4 + half a point per tier, slowed and weakened for a second and a half; if a wall ends the run it is slammed into it for 2 + half a point per tier more. A boss can't be carried and only takes the blow → **Time Remnant** (capstone): your remnants strike foes within four blocks every second |
| **Momentum Fighter** | **Kinetic Force**: your attacks hit 10% harder while your power is awake → **Momentum Strike** (active): rush a visible foe up to 40 blocks away along a clear path and land a hard blow. It never passes through walls → **Kinetic Force Mastery**: another 15% (25% in all), not during an Eclipse | **Lightning Throw** (active): spend at least 30 Momentum to hurl a bolt of your own lightning at a foe within 32 blocks; it counts as electricity → **Delayed Reaction** (active, 24 stamina, 10 s): strike the enemy you look at, up to 16 blocks away, and be back where you stood before it notices; a gold mark glows where you hit it. **Press again** twice (free) to strike again, the same enemy or others. A second and a half after the first strike (or just after the third) every blow lands at once: 2 + half a point per tier for each, and each enemy is knocked away from you (a boss keeps its feet) → **Infinite Mass Punch** (capstone): at 90 Momentum or more, your next punch spends it all on one devastating, launching blow |
| **Perception** | **Quick Recovery**: cooldowns 10% shorter → **Slipstream Rescue** (active): carry a nearby villager, friendly creature, teammate or crouching player up to 12 blocks ahead; both bodies need a clear path → **Quick Recovery Mastery**: another 15% (25% in all) | **Perception** (active): slow everything in a field round where you start it, for as long as you pay (see [Hands at speed](#hands-at-speed-while-accelerate-is-on)) → **Close Call** (active, 23 stamina, 16 s): for eight seconds you keep watch over the friend you look at, up to 24 blocks away (or over yourself, looking at no one). The first blow, shot or blast that would reach them misses: you are there first and pull them a couple of blocks aside, and shove back whoever swung. You need a clear line to them, within 40 blocks, when it comes; a fall, fire or poison doesn't use it → **Flash Time** (capstone): everything in the field slows to a sixth instead of a third; incoming shots keep moving so you can catch them |

### How the skills look

Your whole body moves with them: still, then already somewhere else. A strike is already through its target the
moment you press the key, stretched long behind the fist, then leans hard against its own stop; the guard is one
low coil that bobs on your toes; Lightning Throw is cocked back and turned away, then your whole body whips through
under the arm. While you run, jump or swim, your legs keep moving and the move plays from the waist up.

Every skill has its own pose (in third and first person) and is drawn in the speedster's gold, using the
player's real afterimages rather than sprites:

| Skill | What you see |
| --- | --- |
| Reflex Focus | Fists come up into a boxer's guard. Three gold rings close in at eye height, one after another, round a still afterimage of you. |
| A dodge | You are simply beside where you were: an afterimage stays where the shot was aimed, a low gold streak and two scorched skid lines run to where you went, and a glint flashes where it would have hit. |
| Speed Mirage | Three copies of you (your face, your armour, whatever you hold) run separate paths around you, trailing gold lightning and your own afterimages. Enemies can chase and strike them; a hit dissolves a copy in a harmless burst. With Time Remnant, a remnant beside each foe lashes out when it strikes. |
| Momentum Strike | The rush is strung out as afterimages along a gold lane; the fist drives through, and a cone of shock rings blows out the far side of the target. |
| Lightning Throw | The arm cocks back over the shoulder as lightning gathers in the hand, then whips through like a javelin; the bolt leaves the hand a moment later and bursts where it lands. Charged Throw's hops (Rank III) follow on without a wind-up. |
| Special Delivery | You are behind the enemy in a flash with the arm thrown forward, and it is run ahead of you: a gold lane burns along the ground under it, a pale wake streams behind its body and a grey outline of it is left where it was seized. Dropped in the open it skids in a gold ring and dust lines; driven into a wall there is a flash, a ring on the wall's face, cracks and chips of stone thrown back. |
| Delayed Reaction | A lunge, and one gold stroke out to the enemy and home again: you never seem to leave. Where each blow fell a small gold ring glows on its body, ticking once for each blow it carries and tightening as they wait. When they land the marks flash out together: a ring for every blow ripples across the line they came along, and sparks and chips fly out the far side. |
| Close Call | Fists come up into a guard. A thin gold ring settles round the one you watch, ticks round it like a watch face and a bright hand sweeping it; on a friend a gold lane runs out to them first. When the blow comes, it slashes through a pale outline of them left standing, and they are already a couple of blocks aside at the end of a bowed gold lane, a ring closing at their feet. |
| Slipstream Rescue | One arm reaches round the person beside you. Your path is a gold ribbon with afterimages; theirs is a pale ribbon of pressed wind wrapped in rings. |
| Perception | Open hands held a little out from your sides, perfectly still, while the gold clock rings ripple out. |
| Rescue Run (Support Ultimate) | Each friend is fetched along a gold arc, their outline fading where they stood, and a ring closes round them as they land beside you. |
| Between Heartbeats (Defense Ultimate) | A heartbeat rings out across the ground and you start to vibrate: faint gold copies of your body flicker to either side of you, faster and faster, inside a trembling gold shimmer. Then you come apart. A flash at your chest, three gold streaks, and three illusions of you (your face, your armour, whatever you hold) tear loose and run. Every stride they take too fast to see is strung out behind them as your own afterimages, and they keep vibrating the whole time. They swing at their enemies from one side, blur round, and swing from another; a blow on one leaves your afterimage standing where it was as it steps aside, and the last blow bursts it into a ring of afterimages. At the end they run home into you. |

### Between Heartbeats

The Superspeed Defense Ultimate (class tree, Level 3; 50 stamina, two minutes to recover).

| Beat | What happens |
| --- | --- |
| Vibration (under a second) | You blur in place. Blows on you land at half from now until it ends, a fall or fire as well. |
| The split | Three illusions of you tear loose and run out in three directions. |
| Twelve seconds | Each illusion picks an **enemy within 32 blocks of you** (a monster, anything hunting you or a friend, or whoever you just fought), one each where it can, and runs to it at a speedster's pace. It strikes for **2** about once a second, coming at it from a new side each time, and the enemy turns on the illusion instead of you. Everything else hunting you or a friend within 32 blocks turns on the nearest illusion too. With nothing to fight, the illusions run a ring round you. |
| A blow on an illusion | It steps aside. The third blow breaks it. |
| The end | The illusions still standing run home into you. |

Villagers, animals and other creatures nobody is fighting are left alone. An illusion that can't reach its enemy (a wall, a gap) is simply beside it in a flash. Your own blows and blasts pass through your illusions.

Learn and equip these with the inventory **Skills** button. Passive discounts apply to initial activation costs and cooldowns, not ongoing running or dodge costs. Running earns Mastery for actual stamina spent. Each running interval is paid upfront so toggling cannot avoid the drain; walking does not consume running stamina.

### Signature: Lightning Round

Under Momentum Fighter, after Kinetic Force Mastery. Visit **every foe within 16 blocks** you can
see, up to six, each the nearest to the last: you arrive behind each one and strike it for **4 + tier**, one every three
ticks, then you are **back where you started**. Each hop leaves a gold afterimage of you where you stood and a jagged
streak of lightning along the path; each strike flashes and rings on the body. **Nothing can touch you** while it lasts.

## Power interactions and awakening

- Only one player can own Superspeed, through the existing persistent ownership system. It participates in the normal assignment pool and admin menus.
- The awakening is the relay in [power-intros.md](power-intros.md#rescues): every ally fetched to your side and patched up, or, alone, a lap that cuts down every threat under 30 health (the kill line every awakening shares) and throws tougher ones back with a blow of 10. It records completion through the existing intro history.
- An actively sprinting, moving speedster can move through Between Seconds and Freeze. Standing still does not confer immunity. Between Seconds held on one foe remains a separate counter. Being frozen solid, suppression, death, riding, elytra flight, dimension changes, logout or power removal ends enhanced running.
- Sylar notices successful activations normally. Once he learns Superspeed, his copied-power attack can rush through a checked path and strike at close range.
- **Wind puts fire out.** Running through fire fast enough (well past a sprint) blows it out with a hiss and a puff
  of smoke, along with the flames it lit on you. A Cyclone blows out fire inside its ring and on its path every
  quarter second (a fire on the path no longer ends the laps), and a risen tornado puts out fire round its foot.
- The one trip through time is Overrun, a minute back, for tier-5 runners only. Rewind, the time stop and the rest stay Time Manipulation's. No unrestricted phasing through protected buildings or bedrock.

## Power combos

From Power Level 3, you and a friend whose power fits yours can strike as one: when a foe within 8 blocks of
you both glows gold, one of you presses **C** on it and the other presses **C** within 8 seconds. Each combo
costs you both 20 stamina and a minute's wait. Shift + C switches combos off and on. The rules every combo
shares are in [power-combos.md](power-combos.md).

| Combo | With | What happens |
|---|---|---|
| **Many Doors** | Vibe | Vibe opens six doors round the foe and one beside you; you run into yours and out of every other at once, striking from all sides three times, then step back out where you began. |
| **Firewhirl** | Pyrokinesis | You run a ring round the foe until the wind stands up into a funnel; the pyrokinetic sets it alight and the fire whirl lifts the foe and flings it out burning. |
| **Bottled Sun** | Induced Radioactivity | The radioactive player goes critical beside the foe while you run a ring round them both until the wind stands up into a funnel. The funnel holds the blast and vents it straight up: foes inside take it, with the sickness, and nothing outside is hurt. |
| **Overclock** | Power Amplification | The amplifier pours red lightning into you until you can't hold it. You hit the foe from every side, two blows a tick for over a second, then a last, harder blow, and you are back where you stood. |

## Safety and performance

Dash and rescue paths check body-sized boxes every quarter block, up to forty blocks per action. They reject unloaded chunks, obstructed space, lava, fire and world boundaries. Horizontal bursts preserve downward velocity and accumulated fall distance. Normal running uses ordinary Minecraft collisions.

Running trails send at most ten bounded segment descriptions per second per moving runner. Clients render amber ribbons, short lightning branches and pressure rings using the existing particle/detail budget. Afterimages capture the actual skin and running limb pose at fixed world coordinates, fading from 42% opacity over 18 ticks. Slim/wide arms and enabled skin layers are supported. Every afterimage is you as you were at that moment: your armour (a suit's own shape and dye, conjured Rime or Bedrock Mail) and whatever you held, in the same gold fade as your body (enchantment glints and capes are left off). A copy (a Speed Mirage runner, a Between Heartbeats illusion) is a whole body in your armor, holding what you hold, and leaves afterimages of itself dressed the same way. At most 96 ghosts are retained across the scene, with lower emission at minimal particles. Ordinary running ghosts create no extra entities or afterimage packets. Speed Mirage uses three real, targetable decoy bodies and clears them when the skill ends or the power is lost.

A whirlwind considers at most 32 affected entities per update. Transient movement modifiers and runtime combat state are removed on cleanup. Existing imported recordings remain unchanged; new speed cues use vanilla wind and sweep sounds.

Both client and server need the updated mod.

## Verification

Run `gradlew.bat runGameTestServer --init-script tools/rewind-gametest.init.gradle` for gameplay tests. `SpeedRunGameTests` covers the tornado (it rises only when held, carries what it caught up its funnel, costs stamina, and throws everything out when let go), a quick press staying a ring, the sudden-stop gust (it shoves only what is close, does no harm, and fires once per stop), Overrun charging only at tier 5 and closing when you ease off, and crossing (position, a broken block, inventory and a newcomer all rolled back, then the cooldown), a block placed where you stood after you left, a death along your way and your own death undone, running hunger falling with Power Level, the ledge rules (a full-block step, a snap down a two-block drop but not a real fall, and no fall damage), running putting out flames (not a jog, not before half a second), and Wind Arms (blowing away what is ahead and nothing behind, harmlessly, putting out flames; lifting when pointed down; turning arrows, fireballs and TaCZ bullets, ordinary and explosive, back as yours, even a bullet that crosses the whole funnel in one tick, but not your own shot, one from behind or one wide of the funnels; blowing primed TNT away; and carrying a lingering cloud off). `PerceptionHeldGameTests` holds Perception past its old six seconds through the real key, paying 3 a second with recovery waiting, and ends it with a second press, with Shift and the key, and with an empty bar; Long Perception, earned at Rank III, costs 2 a second. `SpeedActivesGameTests` covers the three actives of December 2026: Special Delivery running a foe into the arena's wall (both bodies moved, the drop and the slam, the daze) and only striking a boss, Delayed Reaction's three strikes on two foes landing together just after the third (nothing before, the speedster never leaving, one knock-back), and Close Call cancelling a friend's first blow (pulled aside, the striker shoved, the next blow landing) and your own, while a fall neither misses nor spends it. The slowed-time preview photographs its action-bar line (`15-perception-held`, `16-perception-paid`). `gradlew.bat runClient --init-script tools/windarms-preview.init.gradle` photographs Wind Arms into `build/windarms-preview/screenshots/`. `RewindTravelGameTests` checks the trip back across worlds and its speed limit; `tools/rewind-travel-preview.init.gradle` photographs a Rewrite the Moment that goes back through the Nether. `WallRunGameTests` covers wall running: the pace gate and height by pace, vaulting onto a six-block wall and landing on top, kicking off when the height runs out, a jump kicking off and letting go dropping off, what counts as a wall (not a block and a slab, not one beside you or met at a glance, not in a low tunnel), the server counting the climb as running (Momentum held, stamina paid, no gust), a vault carrying on up the next face, a climb never ended being forgotten, and a one-block wall at full Momentum being climbed, never passed through (`-PtestPackages=speed,radiation/MeltdownFieldGameTests.java`). `gradlew.bat runClient --init-script tools/speed-wallrun-preview.init.gradle` runs a real client up walls and photographs it into `build/speed-wallrun-preview/screenshots/`. `gradlew.bat runClient --init-script tools/speedrun-preview.init.gradle` photographs the runner, the tornado, a real stop and a real twenty-second run into Overrun, into `build/speedrun-preview/screenshots/`. Superspeed coverage also includes native stride changes and cleanup, wall-safe bursts, preserved falling momentum, energy exhaustion and rapid-toggle protection, stopped-time/cold interactions, paid projectile dodges, contact rescue, momentum strikes, interrupted flurries and unique ownership.

`tools/verify-effect-geometry.ps1` checks the shared geometry and effect payloads; `python tools/verify-skill-content.py` checks all eleven trees, 99 nodes and 33 optional actions. `gradlew.bat build` produces the installable JAR. These checks do not replace a multiplayer visual/movement playtest.
