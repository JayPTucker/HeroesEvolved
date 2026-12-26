# Flight — own the sky

> **An old-world power (1.0).** This is how it plays and looks today. It is not a model for 2.0's powers, whose bar is
> [animation-guide.md](animation-guide.md).

Flight is an aerial momentum kit. Build airspeed in cruise, brake and redirect it with
Skyburst, catch someone with Skyhook, or spend your speed on a Meteor Drop or Tempest.
Double-tap Jump toggles Flight and the mouse wheel sets cruise speed. The highest setting
cruises at 3.2 blocks a tick by default (64 blocks a second): half as fast again as the 2.2 it really flew before December 2026, when air friction quietly held every setting to three quarters of its number. The pilot banks into turns, and releasing Forward
brakes toward a hover. Hold **Movement** (Left Alt) and press Strafe Left or Right in the air to **Barrel Roll** that way, or Back to
**backflip**. Tempest slows your incoming motion gradually, then your laps form its funnel before it ever pulls. Its twin condensation trails follow your boots through the turn.

Unlocking Flight grants fall-damage immunity, even with flying toggled off or during an Eclipse.

## Barrel Roll

Every flyer can Barrel Roll from Level 1. It costs no skill points and takes no key.

- **How to do it:** while flying, hold **Movement** (Left Alt) and press **Strafe Left** (A) to roll left or
  **Strafe Right** (D) to roll right, or **Back** (S) to backflip. Either key can go down first. It follows your
  Controls settings (Movement is in the Heroes Evolved section), so rebound keys work too. While you fly, these
  keys roll rather than dodge in a fighting style.
- **What it does:** a roll is a 0.6-second corkscrew that carries your entry speed. A backflip loops you back over the
  top, about ten blocks behind you and three up at its highest, and sets you down at the height you started, still
  facing the same way. Both evade alike: the first hostile projectile you deflect banks 15 Momentum. Solid walls stop
  either.
- **Cost:** 4 stamina each, before the usual practice discounts, and **no cooldown** (Trello, November 2026): the next
  one goes as soon as the last has finished. A tap while one is under way does nothing and costs nothing. Without the
  stamina, the bar flashes and you don't roll. A roll never overexerts you.
- **On the HUD:** while you're in the air, a **ROLL** ring sits beside your Flight ring. **OK** means a tap will
  roll. **LOW** means you're short on stamina, and **-** means another maneuver is under way.
- **When it won't fire:** on the ground, out of flight, with a menu or chat open, or in the middle of another maneuver.
- **With a borrowed Flight:** an empath channeling a copy of Flight and an absorber holding it roll and backflip the same
  way, on the same keys, with the same ring. An empath pays the usual [copy tax](empathic-mimicry.md) on it.

If you bought Barrel Roll before it became free, its 2 skill points are back in your pool. A key that held it returns to
its normal ability, or stays empty if you had moved that ability to another key.

## The sound barrier

Faster than **2.3 blocks a tick** (the two top cruise speeds, and every Skyburst) you break the sound barrier: a deep
boom, a cone of vapour round you, rings of pressed air and a sheet of condensation thrown open across your path, a shake, and **every pane
and block of glass within 8 blocks shatters** (where you may build; nothing drops). The boom also **throws every foe
within 6 blocks out from your path and staggers them** (Slowness for a second and a half); it hurts no one, and
starting to cruise no longer blasts anything near you either. While a boom is ready, a ring of mist tightens on the air
just ahead of you as you speed up towards the barrier, and a faint ring at the boom's reach stands round you just before
it breaks.

It booms **once** for each time you really break it:

- Scrolling the speed up and down at the top never booms again. Only slowing **below 1 block a tick for a whole
  second** (a hover, a stop, a long brake; even the first speed is faster than that) gets the barrier ready to break once more.
- Two booms are always at least **5 seconds** apart.
- A Skyburst release is its own boom: the cruise it hands back into doesn't boom a second time. A barrel roll and an
  Ultimate never boom.

While you stay past it, a cone of vapour clings round your shoulders and streaks of shimmering air race past you (round
the camera in first person).

## Fighting at speed

Flying fast is a weapon in itself. None of these has a key or costs stamina: they come from how you fly, and you pay in
speed and Momentum. They touch only **foes** (monsters, villains, anything that has turned on you, players you may
fight), never villagers, pets or animals, so a fast pass over a village or a pasture is safe.

| What you do | What happens | Numbers |
| --- | --- | --- |
| **Break the sound barrier** | Foes round you are thrown out from your path and staggered (see above). | 6 blocks; no damage; Slowness III for 1.5 s |
| **Fly through a foe** at the second speed or faster | You ram it: it takes a blow and is thrown on along your path, and you lose almost half your speed. The same foe can't be rammed again for a second. A steep dive never rams: it saves its blow for the ground, so the ring shows where you really land. | 2.15 at the second speed, 3.5 at the third, 4.55 at the top |
| **Dive steeply into the ground** at 2 blocks a tick or more (about 37 degrees down or steeper) | You land in a strike: a pressure wave round your landing hurts and throws every foe in reach, and spends your Momentum. A ring of mist on the ground shows where you will land and how wide the strike will be, closing round as you come down. It ends your flight, like any landing. | 2 + 0.6 a block a tick + 0.012 a point of Momentum blocks (at most 4.5); 1.4 a block a tick + 0.025 a point of Momentum damage (at most 6). Meteor Drop is always bigger |
| **Turn hard low over the ground** at the second speed or faster (a half turn in a second and a half or tighter), within 10 blocks of it | Little whirlwinds of vapour spin up on the ground on the outside of your turn. Each shows its reach with a ring for half a second, then draws in foes within 4.5 blocks, whirls each one up for a moment and throws them out to fall. It throws each foe once, and lasts 3 seconds. | One every 0.4 s at most, three standing at once; about 7 blocks tall |

A ram, a dive strike and the whirlwinds come only from cruising: a Skyburst, a barrel roll and Meteor Drop have hits of
their own. A boss takes a ram's blow but keeps its footing, and no whirlwind lifts one.

## Momentum

The HUD shows **Momentum (0–100)** beneath your selected speed. Actually travelling
forward at a faster wheel setting builds it: roughly 12–22 points per second,
depending on the selected speed. Pressing Forward into a wall does not count.
Hovering loses 4 points a second. Wind halos and a rising tone signal 50 and 100.

Skyburst, Meteor Drop, a Skyhook hurl or spin throw, Tempest and Vacuum Clap each spend the whole reserve once.
Their strength scales continuously with the amount spent, so you can make a quick
maneuver now or take another lap for a stronger one. Canceling Skyburst, Meteor Drop or
Vacuum Clap during preparation keeps the reserve. Landing or ending Flight clears it. Death, power removal,
suppression, immobilization, dimension changes and logout clear pending maneuvers.

## Actions

Keys below are the default slots; learned optional skills can replace them as before.

| Key | Level | Move | How it plays |
| --- | --- | --- | --- |
| G | 1 | **Free Flight** | Toggle a controlled hover. Double-tap Jump also toggles it. Scroll up/down while airborne to choose speed; hold Forward to travel. Level 1 can already cruise at the first speed (1.1 blocks a tick); each Power Level up to 4 opens the next (1.6, 2.5 and 3.2). You now really fly at the speed you pick. Above 2.2 blocks a tick you are held to 2.2 until the world a second ahead of you has loaded, so you never fly off its edge. Flying forward costs **4 stamina a second** and hovering **1.5**, which calm recovery outpaces. |
| H | 1 | **Skyburst** | **Tap:** burst forward immediately, angling upward from the ground. **Hold:** brake as wind coils around you, then release along your new aim for a faster, longer dash. Fully coils in 1.5 seconds and automatically releases at 2 seconds. Momentum increases thrust and duration. Your selected speed carries into the next cruise. **Driven into the ground** (aimed down), the boom goes off against it: a blast that hurts every foe within 2 to 4.5 blocks (wider the faster you were going) and throws them back. **Shift + H** cancels the charge without spending Momentum. Its cooldown starts when the dash ends (however long you held it), so you can't fire one dash straight into the next. |
| Z | 3 | **Meteor Drop** | Requires being airborne. Hang inside a collapsing wind disc for 0.5 seconds, then accelerate downward. Aim to curve your descent. Hitting solid ground or a wall releases a pressure wave that hurts every foe within 5 to 9.5 blocks and throws them back and up, always wider and harder than a Skyburst into the ground. More Power Levels and Momentum mean a wider, harder impact. **Shift + Z** aborts. |
| X | 4 | **Skyhook** | Seize someone in sight within 7 blocks. **A foe** is carried straight up, fast (about a second), 48 blocks above where you caught them, or as high as the sky over you allows. There you spin round twice with them and let go in a random direction: a fall most mobs don't survive (water, slow fallers and the biggest mobs do). The throw is faster with Momentum, and the kill is yours. **A friend** is caught and carried instead (grabbing from the ground starts a quick takeoff). Press again to hurl whoever you hold along your aim (a foe early, before the top), faster with Momentum. Allied throws receive Slow Falling. Any other maneuver during the climb stops it and leaves the foe in your arms. **Shift + X** releases them gently with Slow Falling, for free. |
| V | 5 | **Tempest** | Gather the wind for one second, then descend or climb to 8 blocks over the spot ahead and **circle it tight**, about 4.5 blocks out. Your laps form the funnel: it takes **three seconds of laps** (about three and a half) before it stands, and nothing is pulled until then. **If you run into anything while it forms** (a tree, a wall, a roof) the wind breaks up and the Tempest is over, so circle somewhere open. Once formed it pulls exposed foes from within 20 blocks and carries them up the wall for five seconds, while you keep whipping round just outside it; look to steer it across the terrain. The finale hurls captives out of the funnel. From the moment you start your view glides back out of your eyes to frame the whole storm (about 34 blocks back and 15 up, pulled in if a wall is in the way), turns when you turn, and glides back to you after the finale or a cancel. Momentum strengthens the storm's damage and final throw. **Shift + V** cancels. |

A useful sequence: **Free Flight → wheel up → Forward → hold Skyburst → turn and release →
Skyhook → hurl → Meteor Drop.** For crowd control, bank Momentum, then steer a Tempest
through a group and follow its finale with another pass.

## Skimming

Fly low over water and it answers. This is only for show: it never hurts, slows or moves anyone. Everyone nearby sees
and hears it.

| What you do | What the water does |
| --- | --- |
| **Cruise low** | Two walls of spray peel off either side behind you with a tail of water down the middle, throwing drops and leaving mist and a V of foam that spreads and fades over three seconds. |
| **Fly faster** | It grows steeply: about a block high at the first cruise speed, about four at the top, and about twice that behind a Skyburst. |
| **Fly lower** | Bigger too. It starts a few blocks up (about 5 at the first speed, 9 at the top) and is full height within about a block of the surface. |
| **Turn hard** | The outside wall is thrown higher, the inside one lower. |
| **Hover** close above | Rings press out across the surface from under you, with small drops jumping. |
| **Dive in** | A crown of water goes up where you broke the surface, with a column rebounding from its middle. The faster you hit, the bigger. |
| **Break the sound barrier or Skyburst** near it | A low ring of spray races out across the water. |

A rush of spray follows you, louder and brighter with speed. In first person, drops streak past below the view.

**Lava** does the same, heavier and glowing, and **sand** and **snow** blow up in a trail of dust in their own colour.
Your Particles setting thins it: Minimal keeps only the two walls and the foam. It works the same with a borrowed Flight.

## Feel and effects

In the air your body bends inside its flight pose: you curl tight while Skyburst gathers, stretch out chest-first
in a burst or dive, tuck through the middle of a barrel roll, open your chest and curl in as you clap, and swing a
shoulder through as you cast.

- Flight uses translucent gray and ivory condensation with broken, tapered crests. In a hover, the pilot holds their
  arms apart and staggers their feet. At speed, a leading fist and a trailing arm tilt along the
  actual flight path. A bow of compressed air rides ahead, and **one unbroken contrail streams from each boot**, through
  every turn, roll and dive: bright and thin where it leaves the boot, it spreads, thins and fades over about a second
  and a half, shedding puffs of cloud as it goes. Faster flight draws wider, brighter trails. Past the sound barrier a
  vapour cone rides on your shoulders and streaks of shimmering air race past; in first person the wind lines stream
  round the view.
- **Low over water you leave a wake**, like a jet skimming the sea: see [Skimming](#skimming).
- In Skyburst's wind-up, the hands draw inward as wind bands tighten. On release, an expanding
  ivory pressure front snaps open with a deep sonic boom and sheds a long condensation wake. The boom
  carries up to 192 blocks. Everyone within 64 blocks feels a brief tremor that weakens with distance.
  The dash sustains thrust before easing into cruise and stops short of obstacles. Skyhook traces the
  catch and holds cargo in your arms or overhead through flight, then sends a smaller collar with the throw.
  Lifting a foe, you rise upright with a whoosh; at the top your whole body (and the foe with it) whirls round twice,
  faster and faster, with a rising whirl of wind, and lets go on the side it flies off to, then unwinds to your facing.
  Carrying keeps the normal horizontal flying pose above speed level 1; the load follows your body's pitch and bank
  while your arms hold it securely. Iron golems are too heavy for Skyhook.
- Meteor Drop starts in an upright brace, tips into the plunge and fans pressure fronts along
  the surface it strikes, throwing up chips of it. A Skyburst into the ground does the same, smaller. While a Tempest forms, a faint outline of the whole funnel stands over the eye and lights
  ring by ring from the bottom as your laps build the wind up to it; a wake runs round your orbit, strands of
  condensation are dragged down from you to the ground, a skirt of cloud gathers and its 20-block reach is warned on
  the ground as bands spiral inward. When it forms, a bright seam runs round its foot, a ring of air bursts out and
  the funnel rises inside the outline. If a lap is blocked, all of it blows apart. Targets get the whole forming
  time to escape before the pull begins.
- Rescue Rush traces a winding path to the catch. Wind Sanctuary raises a shallow wind dome
  and marks hostile shots as it deflects them. Jetstream draws moving crests down a lane.
  Thermal Lance tightens a ground ring and opens it into a column. Vacuum Clap sweeps the
  hands together and reverses the incoming wind into an expanding front. The Ultimates
  (Stratosphere, Eye of the Storm, Airlift) use the same wind shapes. Reduced particle settings keep
  the strongest cues.
- Stratosphere takes the fight into the sky. Wind gathers round you, you shoot in and punch the foe off its feet,
  lift it, and an uppercut breaks the sound barrier and throws it straight up. You drop to a crouch and spring after
  it with a boom off the ground, chase it up (above the clouds from the surface; under a roof, as high as fits), hit
  it with an uppercut from below and a swat from its far side, catch it, turn over and drive it head-first all the way
  down into a crater of mist, landing beside it. You fly in full flight pose for the dash, the climb, the chases and
  the dive. The camera follows the whole fight and hands back as you stand up.

  | Beat | When | Damage |
  | --- | --- | --- |
  | Dash punch | 0.8 s | 2 |
  | Uppercut, the launch | 1.9 s | 4 |
  | Uppercut in the sky | 3.7 s | 2 |
  | Swat in the sky | 4.4 s | 2 |
  | Driven into the ground | 6.6 s | 11, and 6 to everyone else within 6 |

## Purchasable skills

All eighteen nodes have been redesigned. Seventeen are bought; Barrel Roll is free and shown
in the tree as innate. The eight purchasable active techniques can replace any of your
five ability keys. Purchases retain their saved IDs and point costs. Each branch has its own
play loop; opening and mastery nodes no longer grant blanket cost, damage or cooldown bonuses.
The normal capstone rules apply: capstones open at Power Level 18, and a build holds one (two once Evolved). The Level column below is the tier (1 to 5; see [progression](progression.md)).

**Rank rewards.** Safe Harbor, Vector Control and Rising Pressure are no longer on the tree (December 2026): each only
made one move bigger, so that move earns it by use, at **Rank III** (75 uses), and points can't buy it. Their places
hold three new actives: Windbreak, Cutback and Wind Shear. A save that had bought one gets its point back. The move's
card says what its Rank III brings, and chat tells you when it comes. A reward for Wind Sanctuary or Thermal Lance
counts only while that skill is learned; Vector Control, Skyburst's, needs nothing else.

| Rank reward (Rank III) | Earned by | What it does |
| --- | --- | --- |
| **Safe Harbor** | Wind Sanctuary | Wind Sanctuary heals each friend one heart once per cast and grants Resistance I while they remain inside. |
| **Vector Control** | Skyburst | Skyburst fully coils in 0.9 seconds instead of 1.5, letting you redirect your airspeed sooner. |
| **Rising Pressure** | Thermal Lance | Thermal Lance sends a second lifting pulse 0.4 seconds after the first, holding enemies aloft for your follow-up. |

### Sky Guard

| Skill | Type | Level / points | Effect |
| --- | --- | --- | --- |
| **Featherlight** | Passive | 1 / 1 | Cushions visible teammates within 18 blocks. Falls of up to 10 blocks deal no damage. Larger falls deal half damage. |
| **Rescue Rush** | Active | 2 / 2 | Rush to a visible teammate or your tamed pet within 18 blocks, reset their fall and grant 8 seconds of Slow Falling plus two hearts of absorption. |
| **Tandem Lift** | Passive | 3 / 2 | Rescue Rush lifts both of you on an upward gust and banks 15 Momentum for your next maneuver. |
| **Wind Sanctuary** | Active | 2 / 2 | Aim at solid ground within 20 blocks to shelter a 5-block area for 6 seconds. Friends land softly; incoming hostile projectiles slow and turn outward once. Shift + key dismisses it. |
| **Windbreak** | Active (23 stamina, 12 s) | 4 / 2 | Throw your hands up and a curved sheet of wind stands across your front for a second and a half, wrapped round you. Hostile shots that reach it are thrown back at whoever loosed them, yours now. Blows struck from in front at you, or at a friend just behind you (within 3.5 blocks), are turned aside, and the attacker is thrown back and slowed (a boss is only slowed). The first thing it turns banks 15 Momentum if you are flying. Shift + key lowers it. |
| **Last-Second Save** | Capstone | 5 / 3 | Once every 45 seconds, catch a visible teammate within 18 blocks after a fall over 10 blocks. Negate their landing damage and grant 5 seconds of Slow Falling. Bank 25 Momentum if you are flying. |

### Jetstream

| Skill | Type | Level / points | Effect |
| --- | --- | --- | --- |
| **Ram Air** | Passive | 1 / 1 | Build Momentum 30% faster during real forward flight at a faster wheel setting. |
| **Barrel Roll** | Innate | 1 / free | Every flyer has it: Movement (Left Alt) + Strafe Left or Right while flying, or + Back to backflip. See [Barrel Roll](#barrel-roll). |
| **Cutback** | Active (24 stamina, 10 s) | 3 / 2 | Needs Ram Air. Dart through the enemy you aim at, up to 16 blocks away, cutting it as you pass, and come out 5 blocks beyond it turned to face it. **Press again** twice (free) within three seconds of a pass ending to cut back through it from the far side; a press during a pass waits for it to end. The third pass throws it up and away (a boss is cut but keeps its footing). Each pass deals 2 + half a point per tier. Walls stop a pass; an enemy that steps off your line isn't cut. On foot, the first pass lifts you into flight. Shift + key stops it. |
| **Jetstream** | Active | 2 / 2 | Lay a 12-block wind lane for 8 seconds. Friends gain Speed II, Jump Boost and Slow Falling; enemies are carried along it. Solid terrain clips its reach. Shift + key dismisses it. |
| **Draft Rider** | Passive | 3 / 1 | Jetstream reaches 20 blocks. While you are flying, the first friend other than you to ride a current banks 20 Momentum for you, once per cast. |
| **Slipstream Echo** | Capstone | 5 / 3 | A Skyburst that spends at least 50 Momentum leaves an 8-block wind lane for 4 seconds, letting friends follow your launch. |

### Stormbreaker

| Skill | Type | Level / points | Effect |
| --- | --- | --- | --- |
| **Pressure Tap** | Passive | 1 / 1 | A successful airborne melee hit during Flight banks 5 Momentum, at most once every half second. Power damage and friendly hits do not count. |
| **Thermal Lance** | Active | 2 / 2 | Aim at solid ground within 20 blocks. After 0.4 seconds, a 3.5-block-radius updraft damages and lifts enemies and cushions allies. Fly into your own column to gain a lift and 20 Momentum once per cast. Shift + key cancels the warning. |
| **Wind Shear** | Active (23 stamina, 8 s) | 3 / 2 | Slash an open hand across your aim: a thin line shows the way first, then a crescent of wind leaves your hand at the end of the sweep and skims out along it, up to 22 blocks. It cuts every enemy it passes through once, for 5 + tier, and throws them aside (a boss is cut but not thrown). Walls stop it; stepping off its line dodges it. Shift + key before it leaves your hand cancels it. |
| **Vacuum Clap** | Active | 2 / 2 | Draw visible enemies inward for 0.4 seconds, then clap out a 6-block pressure wave. Release spends stored Momentum for a harder burst. Shift + key cancels before release and keeps Momentum. |
| **Dead Calm** | Passive | 3 / 1 | Vacuum Clap reaches 9 blocks and brakes incoming hostile projectiles during its wind-up. |
| **Sonic Bloom** | Capstone | 5 / 3 | Meteor Drop and Vacuum Clap echo once after 0.6 seconds: a second pressure wave deals half damage within 90% of the original radius. |

Projectile defenses leave friendly shots alone and act once per incoming projectile per cast.
Walls clip movement, shelter and damage.

Try **Thermal Lance (Rank III: Rising Pressure) → Meteor Drop → Sonic Bloom** for an aerial crowd-control
build, or **Rescue Rush → Tandem Lift → Wind Sanctuary** to bring a friend back safely. **Wind Shear** catches a
line of enemies coming at you, **Cutback** carves one apart from three sides, and **Windbreak** answers an archer
or a charge in front of you (and of the friend behind you).
**Ram Air → charged Skyburst → Slipstream Echo → Jetstream** turns your flight path into a
route the team can follow.

### Signature: Microburst

Under Stormbreaker, after Wind Shear. Sweep a hand down at a spot up to 24 blocks away. A
**lid of cloud gathers** over it while a ring of wind turns on the ground beneath, drawing tighter. After a second the
**column slams down**: everyone inside the 6-block ring takes **6 + tier** and is **pinned** (barely able to move) for two
seconds, and anything flying there is driven into the ground. Then the air spills out along the ground in curling sheets
and **throws whoever stands just past the ring away**. The spot is fixed when you point, so the ring is a fair warning.

## Rules and tuning

Meteor Drop, Skyburst's ground blast and Tempest respect solid cover and allies. They never break blocks or start fires.
A Skyburst stopped by a wall or a ceiling makes no blast; only the ground.
Wind puts fire out: flying fast through fire (faster than a sprint) blows it out, and the flames it lit on you,
and a Tempest puts out fire round its foot.
Maneuvers cannot overwrite each other. The landing cushion from a dive expires after the maneuver.
A canceled wind-up keeps its original stamina cost and cooldown; releasing
Skyburst never charges a second activation cost. Past an empty stamina bar sustained flight [over-exertion](stamina-balance.md#over-exertion): it keeps you up on your health,
a heart and a half at a time, until you land or your body gives out, when it ends and you fall (the fall doesn't hurt).

New config defaults: Skyburst costs 18 stamina with a 3-second cooldown. Flying forward costs the balance table's
`flight_toggle` drain, 4 stamina a second (it was 9), and hovering that times `energyDrainPerSecond /
boostEnergyDrainPerSecond` (3/8 by default, 1.5 a second; it was 4). Tempest costs 55 with a 30-second cooldown, a 20-block pull reach,
an 8-block base funnel setting, a 6.5-block minimum orbit and 5 active seconds after the warning.
Shared balance tuning applies, so displayed costs and cooldowns can be lower. Existing server configs retain
their saved values. Skyburst starts at 2.5 times the configured forward speed and peaks at 10 blocks
per tick with default settings and a full charge and Momentum reserve. Its thrust lasts 20–29 ticks.
The old ascent-duration entry remains for config compatibility.

## Power combos

From Power Level 3, you and a friend whose power fits yours can strike as one: when a foe within 8 blocks of
you both glows gold, one of you presses **C** on it and the other presses **C** within 8 seconds. Each combo
costs you both 20 stamina and a minute's wait. Shift + C switches combos off and on. The rules every combo
shares are in [power-combos.md](power-combos.md).

| Combo | With | What happens |
|---|---|---|
| **Endless Fall** | Vibe | Vibe drops the foe through a floor breach and out of a sky breach again and again; you climb to wait by the sky breach and dive in after it on the last fall, driving it into the ground. |
| **Earthfall** | Geokinesis | You seize the foe, climb nine blocks and power-dive it into the ground; the geokinetic stamps as it hits and the ground erupts round the crater. |

## Verification and preview

```bash
./gradlew build
./gradlew runGameTestServer --init-script tools/rewind-gametest.init.gradle
python3 tools/verify-skill-content.py
./gradlew runClient --init-script tools/flight-preview.init.gradle
```

The preview creates a separate flat world and writes staged screenshots to
`build/flight-preview/screenshots/`. Flight GameTests cover Momentum, Skyburst range and wall stops, Skyhook attachment, input
release/cost/cooldown, cancellation, dive wind-up, collision/cover and fall-protection expiry.
The existing four wheel-control tests continue to cover level caps, braking and resets.
`FlightSkillGameTests` additionally checks purchases and save compatibility, all six
techniques, linked passive upgrades, projectile/team/cover rules, cancellation and respec cleanup.
Game tests never press a key, so `tools/flight-roll-preview.init.gradle` presses the real strafe keys, and
`tools/flight-water-preview.init.gradle` does for an empath's copy, after photographing the wakes over water, lava and sand.

## Damage and stamina

Tempest costs its startup stamina plus **12 stamina per second**, from the windup until it ends. Past an empty bar it [over-exertion](stamina-balance.md#over-exertion)s; it ends when your body gives out. Thermal Column hits for 6; Vacuum Clap hits for 7 + 0.05 per Momentum spent. Full formulas and unlock-tier comparisons are in [Stamina and balance](stamina-balance.md#every-damage-review).
