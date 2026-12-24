# Animating abilities: the effects

A guide for anyone (Claude, ChatGPT/Codex, or a person) making a power's **effects** in Heroes Evolved: what is drawn
round the body and in the world. It is drawn from the sets that look best so far: **Quake**, **Superspeed**,
**Space-Time Manipulation** and **Matter Assembly**. Read it before writing any effect, set piece or camera, and check
your work against the list at the end before showing it.

**How the player's body moves is its own skill:** the [animation skill](../.claude/skills/minecraft-animation/SKILL.md) covers gestures, stances,
wind-ups, held poses and first-person hands. A move needs both, because the effect starts when the body arrives.

The player judges a power by watching it. They don't read the description or the code. If it doesn't look good
on screen it isn't finished, however correct it is.

## 1. The bar: geometry, not particle spam

Powers are drawn as **shapes made of light, wind and matter**: ribbons, rings, discs, shells, funnels, cloud
billows, shards and boxes, built in 3D around the body and the world. They are **not** clouds of vanilla
particles.

- What worked: the time-travel intro's blast (lumpy cloud meshes, shells and ribbons), Quake's ring tubes,
  the speedster tornado, Rewrite the Moment's violet trail with ghosts.
- What failed: the first rewind sigil used `END_ROD` particles and looked like a snowstorm. A pile of
  particles reads as clutter; one well-shaped form reads as a power.

Vanilla particles are fine as **seasoning** (a little sand hanging in slowed time, a few reverse-portal motes,
a puff of smoke when a speedster puts out their fire). They are never the main event.

## 2. What the three reference sets do well

### Quake: one idea, everywhere

Daisy's power has a single visual idea: **clear, shimmering rings of pressure**, the way the air warps
round her hands on screen. Every move is a variation on it (`client/effects/QuakeEffects.java`):

- **Shockwave** is a tube of rings opening out from the palm. Each ring appears a moment after the one
  before (`delay = d / 3`), so you *see* the wave travel. Rings widen with distance
  (`0.18 + 0.55 * sqrt(t)`), two thin wavering strands run along the tube, and a ring pops where it lands.
- **Resonate** is one trembling line to the target, then rings shivering up and down its body.
- **Fault Line** is a dark jagged crack across the ground with dust flicked up along it.
- **The cost shows on the body.** Past 80 Strain her forearms shake; at the limit, red and white cracks run
  up both arms with a red flash.

Lesson: **pick one strong visual idea for the power and make every ability a variation on it.** A player
should know which power it is from a single frame.

### Superspeed: the body is the effect

The Flash's lightning and Daphne's blur (`client/effects/SpeedEffects.java`,
`client/effects/setpiece/SpeedArt.java`, `SpeedCyclone.java`, `SpeedAfterimages.java`):

- **Running** leaves a gold ribbon at waist height with a jagged white-gold bolt through it. Lightning
  crawls over the body, more of it with more Momentum.
- **Afterimages** are the player's real skin and pose, frozen in the world and fading. They aren't sprites, and never
  figures of light. A speedster's copies (Between Heartbeats' illusions, a Mirage's runners) are the player too, in
  their armour and holding what they hold, and leave afterimages of themselves (`SpeedIllusions`); a body vibrating too
  fast to hold still is two faint gold copies of it flickering to either side.
- **Cyclone** carries the real body round the ring but draws a stand-in with the player's skin, armour and cape on
  the same lap schedule every frame, leaning into the turn, with fading ghosts behind it. **The speed setting is
  visible:** faster laps, a harder lean, more ghosts further round, a longer trail that fills the body's height,
  torn-air streaks, a bow of pressed air, and at the top a hot, scorched track and lightning on the body. A step up
  leaves a boom ring in the air; a step down, a skid of dust. Wind bands are dragged round after the runner.
- **The tornado** is one shape (`TornadoShape`) shared by the server's physics and the drawing, so what is
  caught rides the wall you see. It pinches to a neck, flares into a lid of storm cloud, turns faster near the
  ground, and comes down by lifting off and thinning away from the bottom up.
- **The stop gust** is skid dust billowing forward, streaks of air rushing on past, a bow wave of pressed air
  and two scorched skid marks.
- **Wind Arms** points both arms along the aim, with the hands circling too fast to see. A blurred disc sits
  at each hand and a funnel of wind spirals off each palm.

Lesson: **put the power in the body and the motion, not just around it.** Use the player's own skin and
pose (afterimages, stand-ins, arm poses), and let the shapes come out of the hands and feet.

### Space-Time: a visual grammar

Time reads as **clockwork made of light** (`client/effects/TimeEffects.java`, `setpiece/RewindArt.java`,
`TimeGhosts.java`). It is a small grammar that every ability speaks:

- **Clock faces** on the ground: two rings, twelve hour marks (every third one longer), and hands.
- **Slowed time** is warm amber and drifts: hands crawl round, and sand hangs in the air, barely falling.
- **Stopped time** is cold violet and holds perfectly still: hands stopped at ten past ten, motes frozen.
- **Bent time is thick air** (`SlowTimeEffects`, `SlowTimeArt`): the world's particles and rain run at the field's rate,
  chips of the ground hang, anyone faster than the world blurs into afterimages, and fast things leave thin pale rings
  in the air (a shot's corkscrew wake, a wading speedster's ripples). Stopped, all of it holds still and turns violet.
- **Rewound time runs backwards.** Trails draw from now to then, the hands spin the wrong way, and ghosts appear
  along the path *newest first*.
- **Fold Space** stages it in steps (`ElectroEffects.later(step, ...)`): the tear behind you pinches shut, a
  seam of light runs to where you land, and a tear opens there.

Lesson: **give the power rules, and let them carry meaning.** Colour, speed and direction tell the player
what is happening (slow, stopped, backwards) without any text.

### Matter Assembly: the build you watch happen

The user's favourite set (November 2026), and the model for anything that builds, collects or spends.

- **Matter** is a ring of amber crystal fragments orbiting the chest, two rings turning opposite ways. The count is
  eased one fragment at a time, so spending and getting it back are visible, never a jump.
- **A Panel shows its plan, then builds it:** thin outlines of every cell, then fragments arcing from the hand with hot
  tails, each cell snapping solid with a flare of its seams **at the tick the server places it**, then a sheen wiping
  across the pane. The hands frame the shape in third and first person.
- **Shards** are crystals turning end over end with an amber tail; every ricochet flashes on the face, spreads a ring on
  its plane and throws chips, and the Shard brightens with each bounce.
- **A Launch Pad** is a plate of rings with chevrons running along its throw; a throw bursts a ring and a column of
  light, and a thrown foe wears a turning reticle that says "shoot me now".
- **Taking things apart** sends every fragment arcing home into the orbit, each with a glint.

### Pyrokinesis: the body fights

Firebending is the best movement in the mod so far, and many (not all) powers should move like it
(`pyro/PyroCombat`, `combat/FightingStyles`, `render/FightingStylePoseRenderer`, `PowerArmPoses.firebend`):

- **The whole body moves, not just the arms.** A jab turns the shoulders into the punch, a roundhouse twists the hips
  round with the kick, a sweep kick drops low and spins once on the planted foot, a jet step leans away from its jet,
  and the flip kick is a full backflip. The legs are posed too (a fighting stance, a chambered knee, a tuck), and the
  camera never turns.
- **Every move has a wind-up, a strike and a recovery,** each a few ticks long, eased with `smooth(age / n)`: the fist
  snaps out in 1.5 ticks and is drawn back over four.
- **The effect leaves the limb that threw it.** Fire leaves the fist that punched (`PyroGeometry.hand`, lead or rear),
  the kick's crescent unrolls behind the foot along its swing, the jet step's flame blasts from the feet and the trailing
  palm.
- **Movement is rewarded.** Dodges have an evasion window, and the first blow dodged loads a counter you can see (the
  rear fist burns brighter). Moving well is part of fighting well.
- **Flight has a body.** Flame Flight streams fire from the palms and boots, follows the bank, and the arms push aft
  beside the hips.

Lesson: **when a power should feel physical, make the body the animation.** Electrokinesis (a boxer's sparks, a clap, a
slam to one knee, flashes as a bolt) and Hydrokinesis (whips cracked overhead, a surfer's stance, a backflip off a
geyser) follow it, each with its own character. Not every power should: how each one could move is in the animation
skill's [power-movement.md](../.claude/skills/minecraft-animation/references/power-movement.md). Firebending still has no fold at the waist, lowered
hips or blending between moves, and Pyrokinesis's casts mostly move only the arms. The skill sets that bar.

## 3. Principles

1. **One idea per power, one palette per power.** Name three to six colours, each with a role. Hard-code them
   as constants at the top of the art class.

   | Power | Palette (role) |
   | --- | --- |
   | Quake | `CFE6FF` wave, `FFFFFF` core, `7FA8D8` deep strand, `A8946E` dust, `2A2622` crack, `FF5A5A` strain/heart |
   | Superspeed | `FFC640` gold, `FFF4C8` hot core, `FF8C1E` amber, pale `DBE6F5` wind, warm dust, soot |
   | Space-Time | `FFD27A` gold, `E8A43C` amber (slowed), `9A7CFF` violet, `5B3FD1` deep, `F4EBFF` pale core, `C9C2FF` ice (stopped) |
   | Invisibility (force fields and Fade) | `9CC8FF` field, `E8F4FF` edge, `3F6FD8` deep halo, `B6A2FF` sheen, `1E2A44` stress cracks (defined once in `ForcePalette`; `ForceArt`, the Fade's refraction strokes in `InvisibilityEffects` and the cloaked body in `OpticalClient` all read it) |
   | Sylar (boss) | `C9A24A` brass, `6E5220` deep brass, `FFE7A8` gilt (every schematic); `4B2F8F`, `B9A6FF`, `EDE6FF` (his telekinesis); each stolen power in its own colour (all in `SylarArt`) |
   | Flight | `535A5A` shadow, `D2D4CE` vapor, `DCDDD5` condensation, `F6F4EC` core (all in `FlightArt`; Tempest's storm uses `DBDBD2` cloud and `EEEDE3` wind) |
   | Vibe | `07162F` void, `183B80` depth, `3096FF` blue, `90E6FF` ice, `EDFAFF` white core, `837CE8` ghost (combat echoes) (all in `VibeArt`) |
   | Pyrokinesis | `A32813` edge, `F76A13` body, `FFBE42` gold (ember fire); `38409E`, `447EF4`, `74CCF3` (blue fire); `493833` soot (all in `PyroArt`) |
   | Electrokinesis | `10172D` shadow, `3D52B8` indigo, `5588FF` blue, `84D5FF` ion, `EAF5FF` core (all in `ElectroArt`, the fighting style included) |
   | Hydrokinesis | `0B3A5C` deep, `1F78B4` sea, `3CC2D6` teal, `9EE8F2` shallow (glints, healing), `F2FBFF` foam, `CDEFFF` ice (all in `HydroArt`) |
   | Cryokinesis | `2E5470` deep (shadow side, seams; soft pass), `5AA8E8` glacier, `A6D8EE` ice, `DDF1F8` rime, `F6FCFF` core, `FF9A3C`/`FFE0A0` warmth drawn out (all in `CryoArt`; solid ice keeps the ice texture) |
   | Telekinesis | `2A1030` plum (refraction shadow, soft pass), `8A2C6E` deep orchid (halo), `D65AA8` orchid (body), `FFB3DE` blush (rim, glints), `FFF3FA` core, dust (all in `KineticArt`) |
   | Regeneration | `3A060C` clot (dark veins, soft pass), `B0101C` blood, `FF4050` bright, `FFD9A0` life gold, `EDE3D0` bone, `FFF4F0` core (all in `RegenArt`; Regrowth's veins in `RegrowthLayer`) |
   | Matter Assembly | `7A4513` deep amber (dark seams, soft pass), `F2A848` amber, `FFC766` honey, `FFE3A0` seam, `FFF1C8` core, `BFE8FF` ice glint (all in `AssemblyArt`; the block texture from `tools/GenerateAssemblyTextures.java`) |
   | Geokinesis (earthbending) | `2B241E` crack, `4A3A2C` mud, `7A6450` soil, `A8946E` dust, `8A8580` grey stone, `2E5E3A` deep jade, `5FA36A` jade (the stamp's ring, the glow and seams), `CFEBC9` pale jade (all in `EarthArt`; `DensityArt` borrows the same constants, and the awakening and gifted mobs use them too) |
   | Induced Radioactivity | `FF4A0C` ember, `FF9330` heat, `FFF2D2` white-hot (the core running hotter), `5FAE1E`/`C4F23C` sickness, `9ADCFF`/`E6F6FF` Cherenkov blue (the Hearth, the EMP), smoke and dust for blasts (all in `RadiationArt`; the hand is `RadiationGeometry.hand`) |
   | Empathic Mimicry | `6B4422` halo (soft pass), `E8C27A` gold thread, `FFF6E0` core, plus the colour of whatever power or sickness is involved, used only for the ring, bead, mote or bloom that names it: a borrowed power's tint from `mimicry/MimicColors` (shared with the server), a lifted effect's own `getColor` (Calm, Absorb Pain) (all in `MimicArt`) |
   | Power Amplification | `2A0A10` shadow, `8E1424` deep, `E0263A` red (bodies in the SOFT pass so they stay red at noon), `FF6A5A` hot rim, `FFE6DE` core; `5588FF` blue and `BFEFFF` ice only where a boosted cold or electric power braids in (all in `AmpArt`) |
   | Shapeshifting | `1F2A3D` shadow, `3E6F86` slate-teal (plate faces), `8FCFC6` sheen, `C29A5E` brass (undersides and seams), `F1ECE2` highlight (all in `ShapeArt`; `ShapeTrickArt` and `ShapeInstinctArt` borrow the same constants) |
   | Sonic Resonance | five tones blended along each sound by `SonicArt.tone`: `FF6F91` rose, `FFB547` amber, `7BE6C4` mint, `5DA8FF` azure, `A97CFF` violet; `FFF8EE` warm core, `FFD27A` gold accent; silence is `2B2A3D` hush with `8C8AA8` hush edge, rings closing inward; the voice as force is `DCE8F4` air (the pale body of a shock front) and `A8A090` dust mixed with the ground's own colour, with prism rims from the refraction pass (all in `SonicArt`) |
   | Telepathy | `241638` shadow, `7A4BD6` violet, `B794FF` lilac, `E6D8FF` pale, `FFF7FF` core; `FF8FC0` rose for a mind won over, `D23A5C` fear for one hurt or in danger (all in `TelepathyArt`) |

   Flight is also a good model of a whole power built from one shape language: every Flight set piece is drawn
   by `FlightArt` from three shared primitives (a translucent `arc` sheet with a turning lip, a broken tapered
   `crest`, and a `spiral`). See [agents/powers/flight.md](agents/powers/flight.md).

2. **Layer every glowing line in three.** Draw a wide, faint halo, then the coloured body, then a thin bright
   core. Rewind's path is exactly this: deep violet at 0.22 wide and 0.4 alpha, violet at 0.07 and 0.85, and a
   pale core at 0.025 and 1.0. One flat line looks cheap.
3. **Make motion tell the story.** Each move should have a wind-up, a release and an aftermath. Stagger
   things in time so they travel (delays, `ElectroEffects.later`, or a set piece's age `t`). A wave should be
   seen moving outward, not appear all at once.
4. **Nothing pops.** Fade every element in and out over a few ticks. Big things leave in a way that suits
   them: a tornado lifts and thins, a breach slams shut in a flash, a clock winds down to rest.
5. **Start the effect from the body.** Effects come out of the hand, the feet or the chest, and the arm pose
   must point where the effect goes. Get the anchor points right (section 5).
6. **Make it readable in daylight, from every side.** Glows use additive blending so they show at noon. Check
   from the side, from behind, from the front and in first person.
7. **Dark needs its own pass.** Black adds nothing when blended additively, so cracks, soot, scorch marks and
   shadows must use normal blending. `LightningRenderer` does this automatically for dark colours; on a
   Canvas, draw them in the SOFT or SOLID pass, not GLOW. The same goes for anything that is matter rather than light:
   blood (`RegenArt`) and water (`HydroArt`) are drawn lit, in the SOFT pass, with only thin glints in GLOW.
8. **Respect the world.** Rings lie on their physical plane (the ground, or across the blast), not facing the
   camera. Things follow the terrain (the Tempest follows the ground's height). Face the way a body is really
   travelling, not where it looks: `FlightVisualGeometry.travel(player)` works for other players too. A body
   moving several blocks a tick needs its culling widened along its travel (`FlightRenderBoundsMixin`), or it
   vanishes at the frame's edge. Fade a trail where it passes
   the camera, so a player's own view isn't striped by it (`RewindArt`'s `clear`). A glow (`c.glow`) is a
   camera-facing sprite: centred on the floor, the ground cuts it into a hard-edged square, so lift it by its radius.
   Lightning never makes a clean circle: a smooth glowing band on the ground reads as a cheap decal (Trello #218), so
   `ElectroArt` breaks its rings into crackling arcs and spreads ground hits as branching crawlers.
9. **Be deterministic.** A set piece is a pure function of its age and seed. Use `Canvas.hash(seed, i)`, never
   `Random`, so every viewer (and a player arriving late) sees the same thing.
10. **Show restraint.** Prefer fewer, larger, better-shaped forms. Thin out decoration when the player's
    particle setting is reduced, and keep only the main cue on Minimal. Stay inside the budgets: 1200
    lightning strokes, 96 live set pieces, and 768 custom particles.
11. **Let gameplay and drawing share a shape.** When the server has a physical shape (a tornado wall, a cone,
    a radius), put its maths in a common class both sides use, as `TornadoShape` does. Then the picture never
    lies about what will hit you.

## 4. The toolbox: which layer to use

| Need | Use | Examples |
| --- | --- | --- |
| A quick strike, ring, bolt or crack (under about a second) | `AbilityEffects.send(level, Kind, origin, target, scale)` → a case in the power's `*Effects.play` → `LightningRenderer.stroke` / `star` | Quake's rings, time's clock, speed trail |
| A staged animation with a fixed length (a few seconds) | **Set piece**: `Piece` + `SetPiecePayload.send` → `PieceArt` → a method in a `*Art` class drawing on `Canvas` | stop gust, Overrun depart/arrive, Matter rise, every class Ultimate |
| Something with no fixed length that follows state | A client state mirror (fed by its own payload) drawn every frame from `drawLive(Canvas)` | Cyclone and tornado, Overrun wake, rewind trail, Flight's wind round charging and diving flyers (`FlightArt.drawLive`) |
| An animation timed by a state change | Bit flags in the power's visual-state payload; the client stamps the time a flag changes and animations read the phase's age | Flight's `FlightVisualStatePayload` flags and `ClientFlightVisualState.phaseAge` |
| The player's body (design it with the [animation skill](../.claude/skills/minecraft-animation/SKILL.md)) | `ArmPose` + `PowerArmPoses` (third person) + `FirstPersonArmGeometry` (first person), sent with `ArmPosePayload.show` | Wind Arms, Flight's coil, brace, roll, clap and cast, Quake strain, cryo lance |
| The player seen elsewhere | A stand-in or afterimage rendering the real player model | Cyclone runner, afterimages, `TimeGhosts` |
| The view | A camera mixin (`TornadoCameraMixin` + `TempestCamera`) | the pulled-back view for every Cyclone run and Tempest, gliding out and home |
| Air, heat or space that bends what is behind it | `Refraction.band` / `halo` / `streak` queued in the SOFT pass; `SetPieceClient` flushes them through the `heroes_refract` shader between SOFT and GLOW | Sonic's shock fronts, its dive and Crescendo gather, the ring of air round a dazed head |
| Light and matter plain triangles can't be: a star, a corona, plasma, glass, caustics, light that throws shadows, aurora curtains, a glowing mark on real ground, polished iron | `Radiance` (`star`, `corona`, `plasma`, `shaft`, `lens`, `caustic`, `lamp`, `veil`, `field`, `lane`, `iron`…), called in any pass, drawn between SOFT and GLOW | every Sunborn and Aurora move (`SunbornArt`, `AuroraArt`) |
| A status the struck player feels (sound, sight) | A client mirror fed on each hit, drained locally on the server's rule; a tickable sound on MASTER under `DazeView.duck`, the scene copy (`SceneCopy`) drawn over the HUD, a `ComputeCameraAngles` roll; a TAIL mixin on `setupRotations` to sway the body | Sonic's daze (`SonicDazeClient`) |

### LightningRenderer (short strokes)

- `stroke(points, startWidth, endWidth, color, alpha, life, delay)`: one tapering camera-facing ribbon along a
  polyline. Width is the half-width in blocks; `life` and `delay` are in ticks. Pass `soft = false` for a
  hard thin core.
- `star(center, size, color, alpha, life, delay)`: a four-pointed glint where something lands or leaves.
- `hold(key, draw)`: for a shape redrawn every client tick from state (a time field's edge, `TimeEffects.edges`):
  the strokes `draw` makes are held at full strength, without fading or flicker, until the key is drawn again, and
  vanish a tick after it stops. Strokes redrawn with a pulse fade between pulses and blink.
- `ElectroEffects.channel(a, b, random, jitter, depth)`: a jagged lightning or crack path.
- `ElectroEffects.later(ticks, runnable)`: stage a step of the animation later.

### Set pieces and Canvas (staged 3D geometry)

1. Add the piece to `styles/Piece.java` with its length in ticks: `MY_PIECE(40)`. **Append it to the end of
   the list** (ordinals go over the network), and bump the protocol version in `network/ModPayloads.java`
   whenever an enum that goes over the network changes.
2. Send it from the server: `SetPiecePayload.send(level, Piece.MY_PIECE, origin, target, scale, boundEntityOrNull)`.
   With a bound entity, the piece can follow it (`a.at(c)`, `a.bound(c)`). For something held, re-send a
   short piece every ten ticks, fading in and out over two, so the copies hand over without a seam (Wind Arms).
3. Draw it with a case in `PieceArt` → `static void myPiece(Canvas c, Active a, float t)`, where `t` is its age
   in ticks (with the partial tick).
4. Draw by pass, because each pass has its own blending:
   - `c.solid()`: lit, opaque things (debris boxes, shards, stone). Use `c.lit(...)` for sun shading. It ignores alpha, so
     a glow or a faint disc drawn without checking the pass first is also painted there as a flat opaque plate.
   - `c.soft()`: smoke, dust, wind, cloud billows (`c.cloud(..., Shades.smoke(c, DUST, 0))`), and dark strokes.
   - `c.glow()`: additive light (lightning, hot cores, energy rings, `c.glow(at, radius, col, alpha)` halos).
5. Primitives: `ribbon` (along points, with per-point width and alpha), `line`, `bolt`, `helix`, `ring` (on any
   axis, with a partial arc), `disc`, `spoke`, `shell`/`sphere`, `tube`, `revolve` (a lathe profile),
   `shard`, `box`, `cloud` (lumpy billows), `tri`. Helpers: `Canvas.hash`, `mix`, `rgb`, `hue`, `smooth`.
   Textured art goes through `sprite` (SOFT or GLOW only): a card from a generated sheet, standing along an axis and
   turned to the camera, drawn full bright after the pass's triangles with vanilla's `position_tex_color`
   (Pyrokinesis's pixel flames, `PyroArt.flame`). Make the sheet with a generator in `tools/`, never by hand.
6. Time inside a piece: use `t` for its own story and `c.now()` for anything that must stay continuous across re-sent
   copies (a spin). **Never `level.getGameTime() + partial`:** a `long` plus a `float` is a `float`, which in a world a year
   old (26 million ticks) only holds every second tick, so it moved ten times a second however fast the game ran. A clock
   that only turns: `level.getGameTime() % 24000 + partial`. The time since a start tick: take the start off first,
   `(level.getGameTime() - start) + partial`. A film: `FilmClock`. `py -3 tools/clock-check.py` finds the bad ones.

### Sound

Every set-piece moment wants a sound. Use vanilla sounds re-pitched (the gust is the breeze wind-charge burst
at 1.35 pitch plus a sweep at 0.7). For something bespoke, [agents/audio.md](agents/audio.md)
has the user's sound brief, how OGG files are made here, and live streams (`PcmStream`, `SynthSound`).

## 5. Anchoring to the body

These numbers come from the player model. Getting them wrong is the most common reason an animation looks off.

- **Start from `motion/BodyAnchors`, never your own copy of these numbers.** `mainShoulder(player, partial, main)` gives
  the main shoulder or the other one, on both sides, and moves with a body that folds or turns (0.29 blocks forward at
  a 30° lean). It replaced 21 copies. How it works and its known small height error are in the animation skill's
  [rig.md](../.claude/skills/minecraft-animation/references/rig.md), "Effects must still leave the hand".
- **What it uses on an upright body:** 1.375 blocks above the feet standing, 1.17 crouching (`e.isCrouching()`), and
  0.3125 to each side of the body's centre.
- **Arm length:** about 0.72 blocks. A hand pointed along `dir` is at `shoulder + dir * 0.72`.
- **The body's yaw is not the head's.** Arms hang off the body, which turns with
  `Mth.rotLerp(partial, yBodyRotO, yBodyRot)`. Aim the effect with the look vector, but place the shoulders
  from the body's yaw.
- **Sides:** with yaw in radians, forward is `(-sin yaw, 0, cos yaw)` and the player's right is
  `(-cos yaw, 0, -sin yaw)`.
- **Third-person arm angles** (`PowerArmPoses`): `aimX = -PI/2 + head.xRot` points an arm straight along the
  look, and `aimY = head.yRot`. Keep motion small and centred on the aim (Wind Arms circles ±0.3 rad round it).
  **Never spin an arm through a full turn**: the first Wind Arms windmilled and the arms passed through the
  body and head.
- **First person** (`FirstPersonArmGeometry`) is a separate pose; write one for every new `ArmPose`, or it
  falls back to a generic hold. Keep the hands in view (about ±0.36 to the sides, −0.36 down, −0.3 forward).
  Only move and turn the arm (no scale or mirror). `HandMotion` brings the hands up, blends them and drops them away.
- **A gesture's age (`ClientArmPoseState.ageTicks`) already runs smoothly.** Never add the partial tick to it: that
  runs it twice as fast and jumps it back a tick, twenty times a second.
- New `ArmPose` values go **at the end** of the enum (sent by ordinal); bump the protocol in `ModPayloads` when one is
  added or removed. `py -3 tools/pose-audit.py --check` fails on one that nothing shows.

## 6. Recipe for a new ability's animation

1. **Write the beat sheet first**, in a few lines: what the player sees during the wind-up, the release and
   the aftermath, which body part it comes from, and which of the power's colours each part uses. Check it
   fits the power's one idea (section 2).
2. **Pick the layer** (section 4). Most new abilities are a set piece plus a gesture.
3. **Build the server side to match**: the same origin, direction and size as the gameplay, and the same
   shared shape if there is one.
4. **Draw it** following the principles: three-layer glows, staggered timing, fades, dark strokes in the
   right pass, a deterministic seed.
5. **Move the body** with the [animation skill](../.claude/skills/minecraft-animation/SKILL.md), in third and first person, so the hand or foot
   is where the effect starts at the moment it starts.
6. **Add the sound.**
7. **Photograph it** (section 7), fix what looks wrong, and photograph it again.
8. **Document it** in the power's doc under its look-and-feel section, in plain words: what the player sees.

## 7. Checking your work

Game tests check gameplay; they can't show an animation. Every visual must be seen in a real client:

- **Preview scripts** live in `tools/*-preview.init.gradle`, with drivers in `src/uitest/java/.../uitest/`
  (copy `HydroPreview`). They make a fresh flat world, give the power, stage the scene,
  and save screenshots to `build/<name>-preview/screenshots/`.
  Run them with `./gradlew runClient --init-script tools/<name>-preview.init.gradle`.
- **Stage, light and frame it by [agents/previews.md](agents/previews.md)** (in the overworld, 50 or more blocks from
  spawn, with the dimension and the block underfoot logged, and an honest pass or fail). Copy `HydroPreview.stage`. Those
  rules live only there, so they can't go out of date here.
- **Shoot several angles and moments**: from the side (to judge the pose), from behind (what the player
  sees), from the front, and at the wind-up, the peak and the aftermath. Crop and enlarge to judge the hands.
- **Don't film a moving player through another entity.** `mc.setCameraEntity(otherEntity)` stops the local
  player sending its position, so the server never sees them move (the first Wind Arms lift preview climbed
  forever because of this). Film movement from the player's own third-person camera.
- **Hide the HUD** by cancelling `RenderGuiEvent.Pre`, so the shots are clean. `mc.options.hideGui` (F1) also hides
  the first-person hands.
- Log numbers that matter (heights, orbit speeds) from both client and server while previewing.
- Show the user the screenshots, not a description.

## 8. Before you call it done

- [ ] It belongs to the power's one visual idea and uses only the power's palette.
- [ ] It is made of shapes, with particles only as seasoning.
- [ ] Glowing lines have a halo, a body and a core.
- [ ] It has a wind-up, a release and an aftermath; things travel instead of appearing at once.
- [ ] Every element fades in and out; nothing pops.
- [ ] The effect starts from the hand or body part the pose points with, in third and first person.
- [ ] The body's movement passes the [animation skill's](../.claude/skills/minecraft-animation/SKILL.md) own checks.
- [ ] Dark parts (cracks, soot) are drawn with normal blending.
- [ ] It reads in daylight and at night, from the side, from behind, from the front and in first person.
- [ ] It is deterministic (seeded hashes), so every viewer sees the same.
- [ ] It thins out on reduced particle settings and stays inside the budgets.
- [ ] Network enums were appended at the end and the protocol version was bumped.
- [ ] It has a sound.
- [ ] It was photographed in a preview at least 50 blocks from spawn, and the screenshots looked right.
- [ ] The power's doc describes what the player sees.
