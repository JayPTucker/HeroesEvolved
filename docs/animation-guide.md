# Animating abilities: the effects

A guide for anyone (Claude, ChatGPT/Codex, or a person) making a power's **effects** in Heroes Evolved: what is drawn
round the body and in the world. **The standard is 2.0:** the eight powers built for the new world (Aurora, Sunborn,
Redshift, Worldwalking, Heavyweight, Shade, Overgrowth, Entropy) and Volume Two's filmed scenes. Read this before writing
any effect, set piece or camera, and check your work against the list at the end before showing it.

**Nothing made for 1.6.2 or earlier is a model any more** (the user, December 24, 2026). The old world's powers still
play, and their notes are in [1.0-powers.md](agents/1.0-powers.md), but don't copy their look or their movement. Anything
of theirs that is reworked is brought up to this page.

**How the player's body moves is its own skill:** the [animation skill](../.claude/skills/minecraft-animation/SKILL.md) covers gestures, stances,
wind-ups, held poses and first-person hands. A move needs both, because the effect starts when the body arrives.

The player judges a power by watching it. They don't read the description or the code. If it doesn't look good
on screen it isn't finished, however correct it is.

## 1. The bar: one rule, drawn as shapes

- **One rule per power, said in one sentence, and every effect is that rule.** Shade: every shadow is a real one and it
  moves first. Entropy: the effect is the surface of the thing itself. Redshift: light arrives late, so she is teal coming
  and red gone. Somebody should know the power from a single frame with no text in it. If a move needs an effect the rule
  doesn't give, the move is wrong, not the rule.
- **Three colours, each with one meaning, and no others** but the player's own. Look at the three side by side before
  building anything: red, white and blue together read as a flag, whatever they were meant to be.
- **Shapes, not particles.** Curtains, plates, slabs, silhouettes, plants, repainted pixels, light with a real source. A
  pile of particles reads as clutter. Vanilla particles are seasoning at most (a little dust off a footfall).
- **No thin lines and no bolts.** A bare line in the air reads as a debug drawing. Give it a surface to be on: a seam has
  width and another place behind it, a smear has a leading face, a crack has depth.
- **When an effect in the air looks thin, ask what surface it could be on.** The ground, the struck body, the wall and the
  thing in the hand are nearly always better than a shape floating between them.
- **The body matters as much as the effect, and foes answer.** What is hit bends, flashes, sags, is dragged or thrown. An
  effect that lands on somebody who doesn't react looks like it missed.

## 2. How a set is made

**Design it moving, before any Java.** Every 2.0 power began as a plan, 14 to 18 moving sketches in the browser and its
skill tree, which the user reviewed. [tools/effect-sketches/README.md](../tools/effect-sketches/README.md) has the process and the
sketch kit. A sketch settles the rule, the colours, the timing and what the foe does while changing any of them is cheap.

Then every move is drawn in the same three parts:

1. **Show the plan.** The player and the foe see what will happen and where: silver light along the line of a cut, seed
   leaves where a hedge will rise, chalk on the ground where a slab will land, the shadow already there.
2. **Then the build,** leaving the visible hand or foot. It travels; it never appears all at once. The server keeps the
   drawing's schedule, so what is drawn arriving arrives on that tick.
3. **Then the answer.** The struck side changes: a flash on the face it hit, the body going the way it was pushed, the
   ground dented, the wall aged through. Then everything leaves in its own way (it folds, falls, withers, comes home).

**Telegraph every area** on the ground, and fix its spot when the wind-up starts.

## 3. What each 2.0 set does well

Look at the one nearest your idea, in the game or its photographs, before starting. Each power's own notes hold its look
in full and what its photographs put right.

| Set | The rule | What to learn from it |
| --- | --- | --- |
| [Aurora](agents/powers/aurora.md) | Everything is the aurora, and iron rides it | One material for the whole power: curtains woven per pixel (`AuroraShapes.sheet`, `Radiance.veil`). Iron is iron: polished, turning, with weight. An area is told by the aurora itself laid along the ground, never by a compass needle (the user hates them) |
| [Sunborn](agents/powers/sunborn.md) | Gather the sun, then give it | Light as optics and star, not as fire: lenses, coronas, shafts, caustics on the ground, lamps that throw shadows. What is struck flashes, then cools. The beams are the user's favourite |
| [Redshift](agents/powers/redshift.md) | Light arrives late | Colour that carries meaning: teal coming, hot magenta here, ember red leaving. A smear is a surface, never a line. Rings bunch ahead and spread behind. The body stops first and its red is still running up behind it |
| [Worldwalking](agents/powers/worldwalking.md) | Cut the world and step through | Plan, then cut: a silver glow along the line, then the seam, then a pane of the world falling out of it. One real place behind every seam. The shards sit in the hand as a sword does |
| [Heavyweight](agents/powers/heavyweight.md) | Slate presses, chalk plans, bruise gives way | Weight without light: one slab per weight carried, chalk marks first, ground that dents instead of ringing. The hips go first and the load goes last |
| [Shade](agents/powers/shade.md) | Every shadow is a real one, and it moves first | Soft on the ground, with the grass showing through (`ShadeFilm`), and a round, lit body where it stands (`ShadeFlesh`): hands and people with fingers (`ShadeOutline`), never blobs, never a cut-out with an outline. The shadow goes a tick before the body. A whole power drawn dark, readable at noon |
| [Overgrowth](agents/powers/overgrowth.md) | Grown, never scaled | A plant gets longer, puts out leaves, then flowers, always solid and lit. Seed leaves are the plan. Picking it takes the whole of it down |
| [Entropy](agents/powers/entropy.md) | The effect is the surface | It repaints the thing's own pixels (`AgedSkin`, `AgedTiles`), out from a print with five fingers in it. A thing sags before it falls, and its dust comes home. No aura, no smoke, no glow |

Two more to look at: **the reactions** between the five newest ([new-powers.md](agents/new-powers.md), drawn by
`TogetherArt`), where two rules meet and both stay readable, and **the filmed scenes** ("How a filmed scene is built" in
[reborn.md](agents/reborn.md)), where the camera, the light and four people's bodies share one clock.

### Their colours

Name them once, as constants at the top of the power's `*Shapes` class, and read them from there everywhere, the server's
labels included.

| Power | Colours (role) | Where |
| --- | --- | --- |
| Aurora | teal `1FC7B8`, green `33FF75`, violet `995CFF`, each with a deep twin for the soft pass; steel and iron greys; red only for harm | `AuroraShapes` |
| Sunborn | white `FFFAED`, core `FFEDB8`, gold `FFC757`, amber `FF9433`; dawn's rose `FF8C7A`; deep `ED780F` | `SunbornShapes` |
| Redshift | teal coming `0AD1BD` (deep `00525C`), hot magenta here `FF33A8`, red leaving `F71717` (deep `8C050D`, ember `3D0308`). Never blue | `RedshiftShapes` |
| Worldwalking | blade silver `D6E0F2`, white `F5FAFF`, cracked violet `A86BFF` (deep `6633BF`) | `WorldwalkingShapes` |
| Heavyweight | slate `4D586B` (dark `212833`, light `758296`), chalk `F5F2E8`, bruise `540D4D` to `9E218F`; earth. Never blue | `HeavyweightShapes` |
| Shade | ink `030409`, midnight `1D2C70`, moonlight `F4EBCF` | `ShadeShapes` |
| Overgrowth | leaf `2F7D3C` (light `86B04C`, dark `1A5230`), bark `6D4830` (light `B48C5E`, dark `432C1F`), quince pink `F97F98` (light `FFCAD0`, dark `B03350`) | `OvergrowthShapes` |
| Entropy | verdigris `74C2A2` going, rust `74462C` ready, ash `7F7971` done, each light and dark | `client/aged/Ageing` |
| Duplication | citron `E4F23A` going out, coral `FF7A5C` coming home, cream `FFF6E4` the join, each with a deep twin; the bodies never tinted | `DupShapes` |
| Mirage | sand `F2AD54` a lie nobody believes (deep `75451A`), rose `ED4D70` belief (deep `70142B`), dawn lilac `CCC2F2` the nothing underneath; never the three as even stripes | `MirageShapes` |

These are taken: a new set has to look different from every one of them across a field at a glance.

## 4. Principles

Each of these was paid for in a photograph.

**Light**

1. **Glow vanishes on a noon sky, and turns white where it overlaps.** Draw a deeper body in the SOFT pass under it,
   scaled by daylight, and give two overlapping lights different jobs: one bright, one deep. Hold green back in a gold, or
   it turns lemon.
2. **Bright light needs a faded edge as much as dim light.** Hard cuts are found at the brightest part: a boosted sheet's
   ends, a falling beam's sawn-off tip, a glow sliced by the ground. Fade the boost with the shape, bring a column down to
   a point, light a hoop only at its hem, and give a glow near the ground its floor (`Canvas.glow(…, floor)`).
3. **A cone reads as a solid.** From the side draw a soft band that widens; draw nested cones only when looking along it.
   A sheet seen edge-on is a bright line, so turn it or fade it.
4. **A soft ball of light on a burst is everybody's effect.** Show what burst instead: the plate, the pane, the petals.
5. **Light inside a solid block is black.** Something drawn at a wall or the ground asks its brightest neighbour.
6. **Glow can't draw black.** Ink, soot, cracks, blood, water and everything that is matter rather than light goes in the
   SOFT or SOLID pass. Ink needs filling twice to be really dark.

**Shape and place**

7. **A copy of a player is the player:** their skin, armour and held things, never a figure of light or a sprite. The same
   goes for afterimages, echoes, shadows and anyone standing in for them in a film.
8. **Things lie on real planes and follow the ground.** Rings lie on the floor or across the blow, not facing the camera.
   Dust and chalk never make a clean ring.
9. **Watch what a shape reads as.** Even rows read as shelves, a box inside a crown as a crate, a smooth glowing band on
   the ground as a decal, a tint over the whole view as a broken screen.
10. **What strikes must not also stand there.** The slab that hit is gone from where it was.
11. **A drawn block hands over to the real one late,** so the real one never covers its own arrival.
12. **Fast things** need their culling widened along the way they travel (`FlightRenderBoundsMixin`), and face the way
    the body is travelling (`FlightVisualGeometry.travel(player)`, which works for other players too).

**Time**

13. **Nothing pops, and nothing outlives its cast.** Everything fades in and out. A long piece that can be cut short is
    registered with `Cast.stands(piece, at, life)`, so ending the cast sends `Piece.CAST_OVER` and the drawing leaves too.
14. **Order is the story.** Plan, build, answer; body before effect in one power, shadow before body in another. Decide it
    in the power's rule and keep it in every move.
15. **A set piece is a pure function of its age and seed.** Use `Canvas.hash(seed, i)`, never `Random`, so every viewer,
    and one who arrives late, sees the same.

**The view**

16. **Your own ornaments stay out of your own eyes.** Lower and widen them, shrink them near the camera, or draw them at a
    quarter strength in first person. Fade a trail or a late image between about 3 blocks and 1 from the camera.
17. **Show restraint.** Fewer, larger, better forms. Thin out on reduced particle settings, keep the main cue on Minimal,
    and stay inside the budgets: 1200 strokes, 96 live set pieces, 768 custom particles.
18. **Gameplay and drawing share a shape.** Reach, telegraph timing and positions live in one `<Power>Geometry` class that
    the server and the art both read, so a warning fills as the hit lands and the picture never lies.

## 5. The toolbox: which layer to use

| Need | Use | Examples |
| --- | --- | --- |
| A staged animation with a fixed length | **Set piece**: `Piece` + `SetPiecePayload.send` → `PieceArt` → a method in the power's `*Art` class, on `Canvas` | nearly every 2.0 move |
| Light and matter plain triangles can't be: a star, a corona, plasma, glass, caustics, light that throws shadows, aurora curtains, a mark on real ground, polished iron, a rift | **`Radiance`** (one per-pixel shader, `heroes_radiance`): `star`, `corona`, `eclipse`, `plasma`, `hoop`, `column`, `rays`, `shaft`, `panel`, `spectrum`, `halo`, `lens`, `lamp`, `caustic`, `scar`, `drain`, `veil`, `field`, `lane`, `rift`, `iron`, `glow`. Called in any pass, drawn between SOFT and GLOW | `SunbornArt`, `AuroraArt`, `BeamArt` |
| Something large that mostly stands still (a tree, a hedge, a wall of parts) | `Canvas.Recording`: built once, replayed each frame, bent by a `Warp` for wind or walking | `OvergrowthPlants` |
| Repainting a real thing: a mob's skin, a block's own texture | `client/aged` (`AgedSkin`, `AgedTiles`, `Ageing.tone`) | every Entropy mark |
| A true shadow or silhouette of a body; any soft shadow on the ground | `ShadeOutline`, `ShadeShapes.ink` (a soft picture, `ShadeFilm`) | all of Shade |
| A thing of darkness that stands up: a hand, a beast, a figure | `ShadeFlesh`: a list of bones, painted from where the eye is, with light on it and its foot melted into the ground | Shade's hands, beasts and doubles |
| Air or space that bends what is behind it | `Refraction.band` / `halo` / `streak`, queued in the SOFT pass, flushed through `heroes_refract` | Chapter One's torn sky (`SkyRiftArt`), the End's last fights |
| Something with no fixed length that follows state | A client mirror fed by its own payload, drawn each frame from `drawLive(Canvas)`; the resource on the body is a `newpower/Reserve`, with its rings in `client/ClientReserves` | Lodes, Daylight, Shards, Bark |
| An animation timed by a state change | Bit flags in the power's visual-state payload; the client stamps when a flag changes and draws from the phase's age | held moves |
| The player's body (with the [animation skill](../.claude/skills/minecraft-animation/SKILL.md)) | `ArmPose` + the power's `<Power>Motion` (body), `client/<Power>Poses` (arms and first-person hands), sent with `ArmPosePayload.show` | all eight |
| The player seen elsewhere | The real player model, posed (`BodyCopies`; in a film, `client/effects/FilmBodies`) | Redshift's late image, the filmed scenes |
| The view itself | A camera at the end of `Camera.setup` (`TempestCamera`), a view bent after the level (`client/effects/RedshiftView`), or a film's `Reel` | Slow Light, Volume Two's scenes |
| A quick stroke under a second | `AbilityEffects.send` → `LightningRenderer.stroke` / `star`. Mostly the old world's; a 2.0 effect is a set piece | |

### Set pieces and Canvas

1. Add the piece to `styles/Piece.java` with its length in ticks: `MY_PIECE(40)`. **Append it to the end of
   the list** (ordinals go over the network), and bump the protocol version in `network/ModPayloads.java`
   whenever an enum that goes over the network changes.
2. Send it from the server: `SetPiecePayload.send(level, Piece.MY_PIECE, origin, target, scale, boundEntityOrNull)`.
   With a bound entity, the piece can follow it (`a.at(c)`, `a.bound(c)`). `scale` is clamped to 0.05 to 64 on the client.
   For something held, re-send a short piece every ten ticks, fading in and out over two, so the copies hand over without a
   seam.
3. Draw it with a case in `PieceArt` → `static void myPiece(Canvas c, Active a, float t)`, where `t` is its age
   in ticks (with the partial tick).
4. Draw by pass, because each pass has its own blending:
   - `c.solid()`: lit, opaque things (slabs, plants, stone, blades). Use `c.lit(...)` for sun shading. It ignores alpha, so
     a disc or a glow drawn without checking the pass first (`if (!c.solid())`) is also painted there as an opaque plate.
   - `c.soft()`: dust, ink, deep bodies under light, dark strokes, wind.
   - `c.glow()`: additive light.
5. Primitives: `ribbon` (along points, with per-point width and alpha), `helix`, `ring` (on any axis, with a partial arc),
   `disc`, `shell`/`sphere`, `tube`, `revolve` (a lathe profile), `shard`, `box`, `cloud`, `tri`. Helpers: `Canvas.hash`,
   `mix`, `rgb`, `hue`, `smooth`. Textured cards go through `sprite` (SOFT or GLOW only); make the sheet with a generator in
   `tools/`, never by hand.
6. Time inside a piece: use `t` for its own story and `c.now()` for anything that must stay continuous across re-sent
   copies (a spin). **Never `level.getGameTime() + partial`:** a `long` plus a `float` is a `float`, which in a world a year
   old (26 million ticks) only holds every second tick, so it moved ten times a second however fast the game ran. A clock
   that only turns: `level.getGameTime() % 24000 + partial`. The time since a start tick: take the start off first,
   `(level.getGameTime() - start) + partial`. A film: `FilmClock`. `py -3 tools/clock-check.py` finds the bad ones.
7. **Shader packs replace the light.** Read [shaders.md](agents/shaders.md) before a new shader or render type, and photograph the
   effect with a pack too (`RadianceTiles` is what `Radiance` becomes under Iris).

`LightningRenderer`, where a short stroke is really wanted: `stroke(points, startWidth, endWidth, color, alpha, life,
delay)` (half-width in blocks, times in ticks), `star(center, size, color, alpha, life, delay)`, and `hold(key, draw)` for a
shape redrawn from state each client tick, which keeps it from blinking.

### Sound

Every set-piece moment wants a sound. Use vanilla sounds re-pitched; for something bespoke, [agents/audio.md](agents/audio.md)
has the user's sound brief, how OGG files are made here, and live streams (`PcmStream`, `SynthSound`).

## 6. Anchoring to the body

These numbers come from the player model. Getting them wrong is the most common reason an animation looks off.

- **Start from `motion/BodyAnchors`, never your own copy of these numbers.** `mainShoulder(player, partial, main)` gives
  the main shoulder or the other one, on both sides, and moves with a body that folds or turns (0.29 blocks forward at
  a 30° lean). How it works and its known small height error are in the animation skill's
  [rig.md](../.claude/skills/minecraft-animation/references/rig.md), "Effects must still leave the hand".
- **What it uses on an upright body:** 1.375 blocks above the feet standing, 1.17 crouching (`e.isCrouching()`), and
  0.3125 to each side of the body's centre.
- **Arm length:** about 0.72 blocks. A hand pointed along `dir` is at `shoulder + dir * 0.72`.
- **What sits on a body follows its pose, not its feet.** A print drawn at chest height floated behind a runner who leans:
  turn it with the body's fold, tip and bank (`TogetherArt.print`).
- **The body's yaw is not the head's.** Arms hang off the body, which turns with
  `Mth.rotLerp(partial, yBodyRotO, yBodyRot)`. Aim the effect with the look vector, but place the shoulders
  from the body's yaw.
- **Sides:** with yaw in radians, forward is `(-sin yaw, 0, cos yaw)` and the player's right is
  `(-cos yaw, 0, -sin yaw)`.
- **Third-person arm angles:** `aimX = -PI/2 + head.xRot` points an arm straight along the look, and `aimY = head.yRot`.
  **Never spin an arm through a full turn:** it passes through the body and head.
- **First person** is a separate pose (`client/FirstHand` in the power's `*Poses`); write one for every new `ArmPose`, or it
  falls back to a generic hold. Keep the hands in view and off the crosshair. Only move and turn the arm (no scale or
  mirror). `HandMotion` brings the hands up, blends them and drops them away.
- **A gesture's age (`ClientArmPoseState.ageTicks`) already runs smoothly.** Never add the partial tick to it: that
  runs it twice as fast and jumps it back a tick, twenty times a second.
- New `ArmPose` values go **at the end** of the enum (sent by ordinal); bump the protocol in `ModPayloads` when one is
  added or removed. `py -3 tools/pose-audit.py --check` fails on one that nothing shows.

## 7. Recipe for a new ability's animation

1. **Start from its sketch and its rule.** If there is no sketch, make one ([README](../tools/effect-sketches/README.md)). Write the beats in
   a few lines: the plan, the build and the answer, which part of the body each comes from, and what each colour is doing.
2. **Pick the layer** (section 5). Most moves are one set piece plus a gesture.
3. **Build the server side to match** in the power's geometry class: the same origin, direction, size and ticks.
4. **Draw it** by the principles, with the primitives the power's `*Shapes` class already has.
5. **Move the body** with the [animation skill](../.claude/skills/minecraft-animation/SKILL.md), in third and first person, so the hand or foot
   is where the effect starts at the moment it starts.
6. **Make the foe answer,** and the ground if it was struck.
7. **Add the sound.**
8. **Photograph it** (section 9), fix what looks wrong, and photograph it again.
9. **Document it:** what the player sees in the power's page, what you learned in its agent notes.

## 8. A cutscene: what it has to be

**The model is Sylar's death**, from everyone attacking him to the black hole ([the-living-seal.md](the-living-seal.md), "His death and the black
hole"; the timelines, the parting and his end are the parts to watch). The user, December 25, 2026, of that scene: "this whole cutscene is a huge staple so
far. Like all of our cut scenes need to be this good and creative with storytelling." Every new one is held to it. What it does that ours didn't use to:

- **One idea, and it is a story idea.** "They have already lost this, two thousand four hundred and seventy-two times." Every beat, prop and picture is that idea again: the marks
  scratched in the ground, the burnt armor, the sword looked at, "I.. I'm so sorry...". Write the idea in one sentence before any beat; what doesn't come from it goes.
- **Show it before anyone says it.** The timelines are seen, one and then five and then fifty, before the number is spoken, and the number spoken is the number of marks. A
  line then lands on something the player already understands. Nobody explains a scene.
- **Few words, and they cost something.** A stammer, a word cut off by what happens next, an oath under the breath, a line begun to the ground and finished to a face. When a line gets shorter, the time it had goes to whoever says it:
  "I'm… so sorry for what is to come" became "I.. I'm so sorry...", and what it no longer says they now fail to say, a hand half out and down again. Each has its whole time in the box
  (a test counts it), and there is quiet round it. The user's own lines are used letter for letter.
- **What has happened stays on people.** Burnt armor, blood, dust, a broken sword and steel in the chest are kept to the end of the film and past it. Whoever isn't there yet when it happens has none of it.
- **Everyone in the picture is acting.** Peter's hands go to his head while he asks. Those kneeling by the wounded one look round when the others do. Whoever is only listening looks at whoever is speaking.
  Somebody standing at rest in the back of a shot is a mistake.
- **The villain has a turn as well.** He boasts, laughs, finds out that he is afraid, and has the last word. His body says it first and he says it after.
- **Every shot has one job, and the job changes with the shot:** a face, a hand, how far it is, who is behind whom. A new thought is a new shot; the same thought is the same shot, moving a little. Say what a shot is for
  in its comment. When one has to do two things (his laugh and their farewell), it is two shots.
- **Big, then small, then big.** An island burning, and then one person sighing at a sword. The large things are large because of the small ones between them.
- **Sound tells it with the picture off.** Time stops with one short cue and then nothing. Music, where there is any, is written to the beat list; the beats are numbers in one geometry class, and once the music
  is on them they don't move without whoever writes it being told.
- **An arm before the lens is the game's own.** The user, December 26, 2026, of two films with hands that had fingers: "they need to be just normal minecraft hands ... just make them default minecraft ones and dont ever make them
  stretch." So it is the plain 4 x 4 x 12 box in its owner's skin, slim where they are slim, whole, at one size along all of its length, with no fingers and no thumb: `client/reborn/Held.arms` and its `Pen.arm`. It is drawn big enough
  for its shoulder end to lie outside the picture. A thing is held by lying against the end of it, as in the game; what the hand *does* is told by where the arm goes.
- **It never takes anything from the player.** Nobody in it is really hurt or moved, it plays the same for whoever watches, it is right with anyone missing (Peter, Claire, friends, the one it is about), and it keeps to
  reduced flashing and the shake setting.

**How to make one:** the beat list first, in seconds, and to the user in words. Then places and beats in a geometry class, shots as plain functions (places in, a lens out), and every shot looked at on plain figures
(`tools/cut-stills.py`) before the game is opened. Then stills from the game, sixty at a time in one sheet, and only then film. How the code of one is laid out: [reborn.md](agents/reborn.md), "How a filmed scene is built", and the bosses skill's
[built-bosses.md](../.claude/skills/minecraft-bosses/references/built-bosses.md), "The ending that is undone" and "Whoever came back answers for it".

## 9. Checking your work

Game tests check gameplay; they can't show an animation. Every visual must be seen in a real client:

- **Preview scripts:** `./gradlew runClient --init-script tools/new-powers-preview.init.gradle -Ppower=<name>` photographs
  every move of a 2.0 power from the side, at noon and at night, and in first person; `"-Pscenes=(b03|c0).*"` picks scenes and
  `-Pflashes` measures every frame for a flash. Add a new power there rather than writing a new driver. Screenshots land in
  `build/<name>-preview/screenshots/`.
- **Stage, light and frame it by [agents/previews.md](agents/previews.md).** Those rules live only there, so they can't go out of date
  here.
- **Shoot the plan, the peak and the aftermath,** from the side (to judge the body), from behind (what the player sees) and
  in first person, **by day and by night**, and once with a shader pack (`tools/shaders.init.gradle`).
- **Use foes that can move.** One with no AI ignores velocity, so every throw looks broken: give it AI and take its goals
  away.
- **Never `mc.setCameraEntity(otherEntity)`:** the local player stops sending its position. Film from the player's own
  camera, or fix one with `TempestCamera.fix`.
- **Hide the HUD** by cancelling `RenderGuiEvent.Pre`; `mc.options.hideGui` (F1) also hides the first-person hands.
- Show the user the screenshots, not a description.

## 10. Before you call it done

- [ ] It is the power's one rule, in the power's three colours, and could belong to no other power.
- [ ] It is made of shapes on real surfaces: no thin lines, no bolts, particles only as seasoning.
- [ ] It shows the plan, then the build, then the answer; it travels instead of appearing.
- [ ] Whoever or whatever it hits reacts.
- [ ] Every element fades in and out, and the drawing ends when its cast does.
- [ ] The effect starts from the hand or body part the pose points with, in third and first person.
- [ ] The body's movement passes the [animation skill's](../.claude/skills/minecraft-animation/SKILL.md) own checks.
- [ ] Dark things and matter are drawn in the SOFT or SOLID pass; light has a deeper body under it by day.
- [ ] It reads at noon and at night, from the side, from behind and in first person, and with a shader pack.
- [ ] Nothing of the player's own fills their own view.
- [ ] It is deterministic (seeded hashes), so every viewer sees the same.
- [ ] It thins out on reduced particle settings and stays inside the budgets.
- [ ] Network enums were appended at the end and the protocol version was bumped.
- [ ] It has a sound.
- [ ] It was photographed, every shot was looked at, and the user was shown them.
- [ ] The power's page describes what the player sees.
