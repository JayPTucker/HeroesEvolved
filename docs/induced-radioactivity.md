# Induced Radioactivity

> **An old-world power (1.0).** This is how it plays and looks today. It is not a model for 2.0's powers, whose bar is
> [animation-guide.md](animation-guide.md).

See [ranged attack distances](projectile-ranges.md) for the current projectile and beam ranges.

A reactor you run hot. Induced Radioactivity is heat, a radiation sickness that spreads through a crowd,
electromagnetic pulses and, at the top, a nuclear blast. Design source:
[Radiation Emission](https://heroes.fandom.com/wiki/Radiation_Emission). The numbers below are game design
choices.

## Core: the hotter you run, the stronger you are

Core (the stored "stress") builds as you use your power and as you are hurt. It is fuel as well as a danger.
The HUD shows **Core** as a ring under your ability keys, with notches at each threshold and the tier named under it.

| Core | State | What it does |
| --- | --- | --- |
| 0–39 | Stable | Normal strength. |
| 40–79 | **Hot** | Radiation powers deal **25% more damage**, and Radiant Heat sets what it hits alight. A Geiger counter crackles around you. |
| 60+ | **Glowing** | You glow orange, and radiation leaks onto **enemies** within 3 blocks (never allies). |
| 80–99 | **Critical** | **50% more damage**; Radiant Heat and a Fission Leap slam give two stages of sickness, and the heat burns longer. |
| 100 | Meltdown | A 25-second countdown begins with a three-second warning to vent Core before you lose control. |

A Cryokinetic player can hold Ice Blast on you to pause a meltdown and draw out Core. Twelve seconds
of continuous contact brings you down to 30 Core or less and ends the charge, including an involuntary detonation.

**Radiation Sickness** is a stacking dose in five stages: each second it burns for half a heart per stage
(armor does not help, and the undead are not spared) and saps attack strength. Whoever holds Induced
Radioactivity is immune to it. A creature that dies while sick **bursts**, damaging and dosing everything
around it, so radiation spreads through a crowd as a chain reaction.

## Abilities

| Key | Level | Action | What it does |
| --- | --- | --- | --- |
| G | 1 | **Radiant Heat** | A white-hot **cone** from your palms burns, doses and **throws back** up to six enemies within 8 blocks, harder the closer they stand. Once you run Hot it sets them alight (longer when Critical). With nothing in reach, the heat works on terrain: it boils source water, thaws ice and melts iron doors, trapdoors or bars (permissions and protection events apply). +6 Core. |
| H | 2 | **Fission Leap** | A blast under your feet **launches you** about ten blocks up and forward; the shock where you left throws and doses enemies within 3.5 blocks. **Press again in the air to slam** down along your aim (always at least a steep dive): you land in a bigger blast (4 + level / 2 blocks) that throws and doses everything around and leaves the ground **contaminated for 8 seconds**, so anyone who walks in later keeps getting dosed. The second press is free. You take no fall damage from a leap. +8 Core for each blast. |
| Z | 3 | **Electromagnetic Pulse** (EMP) | Kills redstone within 16 blocks for 10 seconds and powered machines too: Forge Energy machines (Mekanism, Thermal...) are drained and stop, and Create's shafts seize (see [Powers and machines](machines.md)). Its front **shoves enemies within 10 blocks away**, slowed, weakened and revealed. It **vents 25 Core**: your panic button. |
| X | 4 | **Meltdown Beam** | **Hold** to pour Core out through a thick, piercing heat beam (48-block reach) that you sweep with your aim. Each pulse vents 3 Core and hits everything on the line harder the more Core is left; it ends when you let go, run cool, or after five seconds; past an empty stamina bar it [over-exertion](stamina-balance.md#over-exertion)s until your body gives out. It costs 18 stamina to start and 12 a second while held. Needs 10 Core to start. **Shift** stops it at once. |
| V | 5 | **Critical Mass** | You **rise off the ground** and glow brighter for **25 seconds** before you detonate. Shift or **8 damage** interrupts a voluntary charge. External containment can stop either kind of detonation. |

A good sequence: **Radiant Heat to build Core → Fission Leap into a crowd → Meltdown Beam from the air →
slam → EMP to vent** (or let the Core climb and finish with Critical Mass).

Action IDs are unchanged (`radiation_pulse` is Fission Leap, `radiation_meltdown_beam` the beam,
`radiation_exploding_man` Critical Mass), so saved loadouts, balance and config entries still apply.

## Speedsters can hold it in

A speedster (tier 3 and up) can run rings round you when you are Hot or about to blow: the run drains your Core,
and if you are about to detonate (voluntarily or not) it holds the blast in and defuses it after ten seconds that build
to a climax.
It can kill the speedster: if the heat would, they burn away to ash on the ring, and the blast still stops. A speedster
without the whole velocity suit can't hold it at all: they burn up on the ring for three and a half seconds, then burn
away, and the blast goes on. A suited speedster whose body gives out runs on until the hold is done, then burns away
taking the blast with them. See
[Superspeed](superspeed.md#running-the-heat-out-of-a-radioactive-player).

## A force bubble can hold it in

An Invisibility user of tier 4 (Power Level 10) or more can seal you in a bubble when you are about to blow.
While they keep paying for it (8 stamina a second, within 24 blocks), your countdown stops and none of your heat
gets out. After ten seconds the blast is defused and your Core settles at 30. A weaker bubble breaks at once, and
if theirs gives way the countdown runs on. See [Invisibility](invisibility.md#holding-a-blast-in).

## Melting down

While Critical Mass charges (voluntary or not) the heat pours off you, building as the end comes: **shock waves** roll
out further, harder and closer together (6 blocks every 4½ seconds at first, 22 blocks every ¾ second at the end), a
**lethal near-field** (3 blocks at first, 12 at the end) burns and doses anyone unprotected, and the ground round you
cracks and crumbles, scorches, burns and boils. You are immune, and so is every other radioactive player; a full
radiation or velocity suit keeps it off; a Regeneration user burns but can't die of it. Anyone radiation kills burns
away to glowing cubes. See [Meltdowns, friction and the suits](protective-suits.md).

## Shields can hold the blast

Players whose power raises shields survive a nuclear blast (Critical Mass or the awakening) if they are tier 4
(Power Level 10) or higher. As the wave reaches them, a shield flares up round them in their power's own look:
a force-field lattice (Invisibility), a shimmering kinetic shell (Telekinesis), plates of assembled matter
(Matter Assembly), a crown of ice (Cryokinesis) or rings of sound (Sonic Resonance), with ripples running across
the face turned to the blast.

- The wave hurts them far less (half at tier 4, a quarter at tier 5), throws them a third as far and doesn't dose
  them, and it can never take them below one heart.
- The shield then stands, faint and flickering, for ten seconds: the fallout can't touch them while they get clear.
- Below tier 4, or without a shield power, the blast hits as hard as ever.
- **The shield covers those near them.** Any villager, and any ally, within 6 blocks of a shield-maker who can brace
  is covered the same way (the same share gets through, never enough to kill), as for a meteor's landing. This is how a
  shield-maker saves the neighbours who stayed beside a villager's meltdown.

A blast only hurts other players where PvP is on (the server's `pvp` setting); with PvP off it never did.
The logic is in `radiation/NuclearShields`; the art in `client/effects/setpiece/ShieldArt`.

## Skill tree

Three branches of six, built around the kit: every node changes how a move plays or ties two moves
together, and none is a flat stat bonus. Purchases from the older tree carry over (the node IDs are
unchanged). Only one capstone can be learned at a time (two once Evolved), from Power Level 18.

**When they open.** A skill never opens before the move it changes, and what sits under it waits with it. Fallout Boots opens at Level 3 with Fission Leap.

| Branch | Passive | Active | Third | Technique | Fifth | Capstone |
| --- | --- | --- | --- | --- | --- | --- |
| **Meltdown** (heat and the beam) | **Searing Palms**: Radiant Heat reaches 11 blocks and throws harder; three or more enemies in one cone build twice the Core. | **Gamma Lance**: a lance pierces everything on a line up to 80 blocks for 4 + 0.5 per level and a stage of sickness. With 15 Core it spends it and hits twice as hard with two stages. | **Blowback** (active, 24 stamina, 8 s): both palms throw a blast of white heat along your aim. Enemies within 6 blocks in front take 2 + level, catch fire and are thrown away, and the blowback hurls you about 9 blocks the other way; aim at the ground to be thrown straight up. No fall damage until you land. +5 Core. | **Heat Vent**: dump up to 30 Core into a roaring 9-block cone that burns harder the more you vent, ignites and throws. | **Chain Vent**: every sick enemy Heat Vent hits bursts as if it had died, spreading the sickness. | **Supercritical**: while Critical, every enemy you kill bursts in a small blast and feeds you 5 Core. |
| **Reactor** (running Core) | **Hot Start**: Core cools half as fast while you rest. | **Lead Skin**: Resistance II for 8 seconds, and melee attackers are dosed. | **Safe Venting**: EMP vents 40 Core and turns half into stamina; each Meltdown Beam pulse restores a point of stamina. | **Reactor Core**: turn up to 20 Core into stamina and give friends within 6 blocks a burst. | **Fuel Rod** (active, 25 stamina, 12 s): draw a white-hot rod out of your chest and throw it up to 32 blocks. It carries up to 15 Core out of you and sticks in the first enemy (2 + level) or in the ground, and for 8 seconds every enemy within 3 blocks of it is dosed each second. **Press again** (free) to call it home: it tears free (1 + half a level) and gives the Core back as it reaches your hand. Left to burn out, that Core is spent. | **Breeder Reactor**: once a minute, reaching 100 Core gives ten seconds of **Overdrive** (radiation hits twice as hard) instead of failing. Vent before it ends. |
| **Fallout** (the leap and contaminated ground) | **Fallout Boots**: Fission Leap's launch contaminates the ground you left for 5 seconds. | **Decontaminate**: purge harmful effects and flames from you and friends within 8 blocks, then Fire Resistance. | **Quarantine** (active, 27 stamina, 16 s): point at the ground up to 16 blocks away and a green ring 8 blocks across marks it, filling as a warning. Then it closes into a fence of sickly light for 5 seconds and the ground inside is contaminated. An enemy that tries to cross it, in or out, is thrown back, and burned for 2 + half a level the first time. A boss is burned but walks through; you and your friends cross freely. | **Glowing Path**: for 8 seconds you leave contaminated ground wherever you walk. | **Half-Life**: your contaminated ground lasts twice as long and doses two stages at a time. | **Catastrophe**: a slam into ground you contaminated sets it off, 60% wider and half again as strong, leaving a bigger patch. |

**Rank rewards.** Focused Beam, Power Transfer and Second Leap are no longer on the tree (December 2026): each only
made one move bigger, so that move earns it by use, at **Rank III** (75 uses), and points can't buy it. Their places
hold three new actives: Blowback, Fuel Rod and Quarantine. A save that had bought one gets its point back. The move's
card says what its Rank III brings, and chat tells you when it comes.

| Rank reward (Rank III) | Earned by | What it does |
| --- | --- | --- |
| **Focused Beam** | Meltdown Beam | Meltdown Beam deals 30% more damage. |
| **Power Transfer** | Reactor Core | Reactor Core converts up to 40 Core, and the friends you power dig faster. |
| **Second Leap** | Fission Leap | Fission Leap can launch you once more in mid-air before you slam. |

Builds to try: **Fallout** for a leap-and-slam brawler (Fallout Boots, Fission Leap used to Rank III for Second Leap,
then a slam into your own patch for a Catastrophe; a Quarantine keeps them standing in it); **Meltdown** for running
Critical and chaining kills (Heat Vent the sick, then Supercritical bursts; Blowback gets you out when they close in);
**Reactor** to live at 100 Core in Overdrive and vent it into stamina, parking Core in a Fuel Rod until you want it back.

### Signature: Fission Star

Under Meltdown, after Blowback. Cup your hands and a **white-hot core grows between them** for a
second and a half, rings of heat falling in on it, then you throw it. It **drifts out slowly**, a ring on the ground beneath
it showing what it will cover, and goes off when it touches a wall, the ground or a foe, after 27 blocks, or when you
**press again**: a white sphere bursts, and everyone within **5 blocks** with a clear line to it takes **8 + tier**, is
dosed with radiation sickness, and the ground there **stays contaminated** for five seconds.

## How you move

You are holding back something that wants out. Holding the core folds you tight round your chest and you tremble with
it; letting it go throws your chest open and your head back, and afterwards you sag forward, spent. A Fission Leap
crouches you over the blast and throws you up out of it, arms flung down behind; the slam folds you over both fists
on the way down. Your awakening folds you tighter and tighter for thirty seconds, shaking harder, until your arms are
thrown wide as the core goes. Blowback throws both palms open at the foe as the recoil carries you back; a Fuel Rod is
thrown from a pointing hand and caught again in a grip; a Quarantine is pointed onto the ground.

## Look and feel

Every move is drawn in 3D on every nearby client (`client/effects/setpiece/RadiationArt`), in three colours:
**heat** is orange going white-hot, **sickness** is a sickly yellow-green, and the **EMP** is a cold electric blue.

- **Radiant Heat:** the palms flare white, rings of heat race out and widen into the cone one after another,
  rays of white heat flicker along it, embers are carried on, and thin haze peels off its end.
- **Fission Leap:** each blast is the same shape at two sizes: a white flash, a hot shock ring racing over the
  ground with a green ring of sickness behind it, heat cracks running out, a ball of fire boiling up into smoke,
  dust rolling out and stones thrown. The launch adds a column of thrust up your path; the slam adds a pillar of
  light where you struck and a green pool where the ground is contaminated.
- **Contaminated ground:** a sickly glow with a slowly turning edge, motes rising out of it and bubbles of light
  popping on it.
- **EMP:** a pale blue shell bursts out of you, a ring races over the ground to the pulse's edge with current
  crackling along it, and arcs reach up from you in the first moments.
- **Meltdown Beam:** a wide orange glow, a hot body and a white core, rings of heat running along it, and
  smoke where it lands.
- **Critical Mass:** you swell with light as you rise, rings of heat collapse in on you faster and faster, the
  ground under you cracks and glows, and dust lifts off it. Then the blast below.
- **Poses:** every move has its own, and its light leaves the palm you can see (first person too): both hands cupped
  round the light while heat or a star gathers, palms pushed out as heat and the beam pour from them, both hands
  flared open for the EMP, Lead Skin and a blast, a grip that takes hold, and a pointed hand for a lance
  or a chain. The light is shapes, not particles.
- **Ultimates** ([Classes](classes.md)): **Point of No Return** runs the glow in your chest from orange to white with
  light spreading through your veins before it goes off; **Lead Heart** locks lead-glass panels into a dome;
  **Cherenkov Hearth** raises a reactor's heart glowing blue behind a cage of rods.
- Gifted mobs, villagers and the story's radioactive characters draw the same shapes: their older effects start these
  pieces on your screen.

## Power combos

From Power Level 3, you and a friend whose power fits yours can strike as one: when a foe within 8 blocks of
you both glows gold, one of you presses **C** on it and the other presses **C** within 8 seconds. Each combo
costs you both 20 stamina and a minute's wait. Shift + C switches combos off and on. The rules every combo
shares are in [power-combos.md](power-combos.md).

| Combo | With | What happens |
|---|---|---|
| **Containment** | Invisibility | The force-field maker seals the foe in a sphere of force, and you pour your heat into it until it goes critical. The blast goes straight up out of its top: the foe takes all of it, with the sickness, and nothing round it is hurt. |
| **Ground Zero** | Regeneration | The regenerator seizes the foe and holds on, and you throw a core of heat at the two of them. It goes off: the foe takes the blast and the sickness, foes in the ring take some too, and the regenerator gets up mended. |
| **Bottled Sun** | Superspeed | You go critical beside the foe while the speedster runs a ring round you both until the wind stands up into a funnel. The funnel holds your blast and vents it straight up: foes inside take it, with the sickness, and nothing outside is hurt. |

## Awakening and stress

The first unlocked acquisition of the power starts a thirty-second uncontrolled
charge. It wakes only to save its owner, never for an ally (anything attacking a
friend within eight blocks of them is burned all the same, 3 every half second and
a dose). Its last three seconds are seen from far off, and the view cuts to black
at the flash. Ability inputs and direct attempts to vent or calm down cannot stop it.
Damage and death protection last through the intro's recovery. The buildup uses
the same reactor light, rising pose, sound, shock waves, lethal radiation field
and crumbling ground as pressing V for Critical Mass, including its suit protection
and radiation immunity. The charge ends in the nuclear blast, then settles with
forty percent stress. The crater clears the ground directly beneath the owner too;
once it is carved, they teleport to its actual floor and lie on their back.
For seven seconds the view is forced into first person: black at first, then curved
eyelids open, falter shut twice and slowly focus up past the crater rim. Movement
and held items wait until they recover. Their previous camera mode and pose return
when it ends, including when the intro is interrupted.
The existing acquisition history prevents removal/regrant from repeating it.
Started intros retain the existing interruption behavior on logout, dimension
change, power removal or Eclipse suppression.

Afterward, actual health damage adds three stress per point, capped at one
hundred. Actions also raise stress. After five seconds without injury, it cools
at one point per second. At sixty percent radiation leaks onto nearby enemies.
At one hundred, a three-second warning gives a chance to vent, followed by a
22-second involuntary charge. Stress is serialized with the player;
disconnecting does not erase it. Full stress rearms the warning when play resumes.
Death or power removal resets it. The first-intro protection expires normally:
ordinary attacks can kill an experienced user.

## Glow and audio

An additive, full-bright orange emission mask follows the player's actual
animated model, including slim skins, clothing layers and first-person hands.
The underlying skin stays intact. RGB intensity rises with stress and pulses
gently; charging starts hot and grows brighter. Four dedicated effect kinds
provide heat shimmer, expanding shockwave rings, a rising plume, EMP ripples
and drifting fallout ash.

The original four-second reactor loop combines bass harmonics and a modulated
whine. A moving sound instance raises pitch and volume throughout the charge,
including for observers. Tracking updates initialize late observers; completion,
cancellation, disconnect and dimension changes stop the sound. Identity-checked,
short-lived client state prevents stale sounds or glow after entity ID reuse.
Existing Flight, Time Manipulation and city-intro sound assets are preserved.
Rebuild the original assets with `tools/generate-nuclear-assets.py`.

## Nuclear blast and fallout

The first awakening creates a forty-eight-block spherical blast (ninety-six
blocks across). Later detonations retain a twenty-four-block radius. The first
wave deals 120 health damage at its center, tapering to 32 at its boundary;
later waves deal 80 down to 20, before armor and other normal reductions.
The damage/visual front reaches its radius in five ticks, and the whole crater
goes in that same moment, in one tick (`NuclearFallout.carve`), top down. The
inside of the sphere is cleared without neighbour or shape updates (nothing is
left there to hear about it); the outer shell, and any block touching water or
lava, updates fully, so sand falls in, water flows and torches drop at the rim as
after an ordinary explosion. The crater of a later detonation (and a villager's
meltdown) is twice its damage reach: radius 48 (`NuclearFallout.CRATER_RADIUS`),
while the wave still hurts out to 24; the first awakening's crater stays at its
own 48. In solid stone that is about 235,000 blocks, carved in about 136 ms (one
tick, measured in `uitest/GiftedPreview`); a radius-24 crater was about 30,000
blocks in 21 ms. Silent block writes avoid separate break particles and sounds
for every destroyed block while retaining normal chunk updates. It vaporizes
ordinary blocks, preserves a small footing for later detonations (the awakening
clears it and places the owner on the crater floor), ignores fluids and unbreakable
blocks, and respects build permissions, world borders, spawn protection and
canceled block-break events. It never deliberately loads chunks and does not
alter the future-city or Temporal Snapshot dimensions. Normal world writes
remain visible to Time Rewind. Containers use normal removal behavior.

A radioactive volume remains at the detonation's original location for sixty
seconds, damaging creatures that enter after the wave. It is dimension-local
and expires without leaving permanent poison blocks. The owner is immune to
their own wave and fallout, without the old one-health penalty. Fallout from
other sources is still dangerous. Blast/EMP work queues are bounded and cleared
on server shutdown; fallout does not move with a departing owner.

During the thirty-second awakening and the final three seconds of later charges,
nearby ordinary blocks crack, emit smoke, and eventually crumble.
Both charges use `MeltdownField` for the expanding decay footprint and its bounded
block cracks. Protected blocks remain, and crack animations clear when the charge
ends or is canceled.

All players in the same dimension within three hundred blocks receive ground
shake, including those exactly on the boundary. It lasts six seconds for the
awakening and four seconds for later detonations, with distance falloff.
A blast is centred on the ground under the caster, who has risen a few blocks while charging.
The explosion is drawn as the Odessa blast from the Time Manipulation vision,
scaled to the detonation (`MiniBlast`, see [Classes](classes.md#how-they-are-drawn)). It plays fast: the
flash and fireball snap out in a few ticks and the shock and its dust race out at once, while the mushroom
cloud still rises and rolls over at its own pace:
the white flash, the fireball rolling up into a mushroom cap on a stem of dust,
the dust thrown up at its foot, a pale condensation dome racing out with the
shock and a ring of dust rolling past the blast radius and settling. The billows
are real geometry lit by the sun and their own heat; the cloud thins away over
its last five seconds. The awakening blast (radius 48) is twice the size of a
later one (radius 24). Anyone arriving late sees it at the age it has reached.
The fast ground shockwave remains. Radiation's Offense Ultimate,
**Point of No Return**, goes off at point-blank range in a small version of the same blast. Independent packets
reach observers within four hundred blocks, refresh their age, and initialize
players entering the area. Clouds cool into smoke, last thirty seconds and
fade over their final five seconds. Rendering remains visible on Minimal
particles and does not require tracking the owner or changing render settings.

## Unique storyline roles

Every registered power has one permanent owner in the world's persistent
ownership registry. Dormant assignments reserve it immediately; awakening,
admin grants and replacement commands all enforce the same rule. Ownership
survives disconnect, death, power removal and server restart. An original owner
can regain their role, while another player cannot claim it. Eclipse rolls
select only powers available to that player. With all registered roles claimed,
additional players remain unassigned rather than receiving duplicates.

On upgrading an existing world, offline player files are scanned before new
assignments. Existing ownership records take precedence; otherwise duplicate
legacy claims are resolved deterministically by player-file UUID order. A
conflicting player receives an unclaimed dormant role on login if one remains.
The awakening also tells its owner that the heat that burned Odessa has found
a new body, and tells nearby witnesses who have progressed the Telepathy/city storyline.
Worlds that already kept Gabriel Gray from the light in the earlier Avenue episode retain that
outcome. Sylar cannot copy Induced Radioactivity in those worlds. See [Sylar](sylar.md).

## Verification

`RadiationGameTests` also covers the kit: the cone hits and throws what is in front and not behind,
Critical Core hits harder and burns, doses stack and the caster is immune, a sick creature's death spreads
the sickness, Fission Leap's launch throws and doses what is close and cushions the caster, a slam lands
in a blast that leaves contaminated ground dosing latecomers, the held beam drains Core and stops on
release, a hard enough hit breaks a voluntary charge, and the tree: Gamma Lance pierces a line and hits twice as hard
with Core to spend, Chain Vent bursts the sick, Fallout Boots, Second Leap (earned by Fission Leap's Rank III) and
Catastrophe change the leap, Breeder Reactor runs in Overdrive instead of melting down, and Supercritical kills burst and
feed Core, and EMP vents Core, staggers enemies and shoves them away. `RadiationActivesGameTests` covers the three
actives of December 2026: Blowback burns and throws what is in front (nothing behind) and hurls the caster back, or
straight up when aimed down; a Fuel Rod carries 15 Core out, sticks in the first foe, doses what is near it and not
what is far, tears free on the second press and brings the Core home; a Quarantine is only a warning until it fills,
then puts a foe trying to walk out back inside and one trying to walk in back outside, burning both. Photograph every power with
`./gradlew runClient --init-script tools/radiation-preview.init.gradle`
(screenshots in `build/radiation-preview/screenshots/`, including the blast frame by frame as
`radiation-8-blast-*.png`).

The isolated server suite checks the complete first awakening, lethal damage
protection and its expiration, uncancellable first charge, harmful radiation
against undead, a real forty-block terrain hit, protected blocks and bedrock,
injury stress, involuntary meltdown, self-immunity, fallout entry/boundary/expiry,
redstone shutdown/recovery, water/ice/metal heat interactions, voluntary
cancellation and retained stress on disconnect.
Existing Cryokinesis, ranged reach, rewind and storyline tests remain included.
Additional checks cover charge decay and cancellation, heavy wave damage,
actual shake delivery at 250 and 300 blocks, exclusion at 300.01, independent
cloud delivery, exclusive dormant/admin claims, saved ownership, offline
migration and roster exhaustion. Fixtures run in separate batches because the
production role ownership applies to test players too.

Performance regression checks cover simultaneous dense craters each carved in a
single tick without per-block break events, and
cloud heartbeats retaining their original coordinates after the owner moves.
Silent crater writes also restore through Time Rewind, including container
contents without duplicate drops. The complete isolated suite has 42 tests.
The geometry check verifies finite smoke geometry, UVs, colors, camera angles,
detail levels and the per-cloud vertex limit. These checks do not measure
client frame rate or guarantee the cost of third-party block callbacks.

`tools/verify-effect-geometry.ps1` also checks wide/slim body and hand meshes,
orange brightness scaling, all forty-eight effect codecs and radiation state
start/stop packets. Asset generation verifies finite audio samples and decoded
headroom. An in-game visual/audio playtest is still needed for subjective glow,
shader compatibility and sound balance.


Camera-anchor correction: the cloud and city cinematic submit camera-relative
world vertices without applying the event view matrix a second time. The active
shader supplies that rotation. Geometry regression checks cover camera movement,
yaw and pitch; server cloud heartbeats retain the original detonation center.
The ground dust skirt reaches full spread in about 1.4 seconds. The crater is
carved all at once when the wave reaches its edge, five ticks after the blast.

## Damage and stamina

Heat Vent hits for 1.5 + Core vented / 30 and burns for four seconds. Blowback hits for 2 + tier and burns for three
seconds; a Fuel Rod for 2 + tier where it sticks and 1 + tier / 2 when it tears free, its doses first-stage only; a
Quarantine burns a foe that tries to cross for 2 + tier / 2, once, and two seconds of fire. Lead Skin gives an uninfected melee attacker first-stage sickness; repeated hits neither stack nor refresh that dose. Full formulas and unlock-tier comparisons are in [Stamina and balance](stamina-balance.md#every-damage-review).
