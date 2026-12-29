# Sonic Resonance: notes for agents

Notes, rings and where they cross (`sonic/`, `NoteArt`, `SonicArt`, `ClientNotes`). What the player sees: [sonic-resonance.md](../../sonic-resonance.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## The rework of December 28, 2026 (read this first)

The power was made again on 2.0's kit: one rule (**one note is a nudge; where two notes cross, it breaks**), five keys pressed six ways, a
fighting style of its own, hidden techniques and a compass tree. The design and its reasons are
[sonic-resonance-rework.md](../../sonic-resonance-rework.md). Action and node ids were kept (`sonic_vault` is Listen now). It is still an
**old world power** ([1.0-powers.md](../1.0-powers.md)): `newpower/Remade` lists it, and it climbs to Level 20 with three branches (Resonant
Breaker, Echo Cartographer, Harmonist). Seeing sound, the daze, bent air and the voice's own drawing stayed. Resonance as a bar, Ringing
as a mark and Supersonic are gone.

| What | Where |
| --- | --- |
| **The rule:** every note there is, how many rings are on each body now, and what that does | `sonic/Notes` (a `Reserve`: what a singer has is how many notes, and what fills the ring round the keys is crossings), `sonic/Note` (one note and its kinds) |
| Every number, where a ring is at any moment, and the ground it runs over | `SonicGeometry` (`rings`, `walk`, `meet`, `crossing`) |
| The five moves by press | `SonicMoves.press` to `Cries`, `Listening` (Listen, key id `sonic_vault`), `Turns` (Resonant Note), `Walls`, `Crescendos` |
| A wall standing in a foe's way, or a floor under a friend | `Walls.solids`, asked by `invisibility/PaneSolids` |
| The tree, hidden techniques, two friends | `SonicSkills`, `StandingWave`, `Slapback`, `Counterpoint`, `SonicHidden`, `SonicPartners` |
| The style, the Ultimates | `SonicStyle`, `SonicUltimates` |
| What a client knows | `NotePayload` and `SoundWallPayload` to `client/ClientNotes`, which works the rings out by itself |
| Drawing | `setpiece/NoteArt` (notes, rings, crossings, walls), `setpiece/SonicArt` (the voice, the Ultimates, the daze), `client/effects/SoundSight` |
| The body | `SonicMotion` (waist, chest, head), `client/SonicPoses` (arms) |
| Tree page, admin | `gui/SonicCompass`, `SonicAdmin` (row "Notes"), `SonicCommands` |
| Pictures | `tools/new-powers-preview.init.gradle -Ppower=sonic_resonance`, scenes in `uitest/SonicScenes` |
| Tests | `SonicReworkGameTests`, `SonicTreeGameTests`, `SonicFriendsGameTests`, `SonicActivesGameTests`, `SonicGameTests` |

- **A crossing is found for each body, not for each pair of rings.** `Notes.bodies` asks how many rings of this singer's are on somebody
  this tick: one is a nudge, two or more a crossing. No pair of circles is ever worked out for a blow; only `NoteArt` does that, for the
  bright line. So four notes cost what one does, and three rings on somebody is three rings, not three pairs.
- **The server and the drawing both ask `SonicGeometry.rings` where a ring is.** A note is told once, and again only when how it goes
  changes. The client counts the same clock on from there.
- **`Notes.cross` is the one place a crossing strikes,** and it holds the rule that nobody's struck twice in a second. The tree's crossings
  (Focused Shriek, Sing Along, the style's shout) go through it too, or a clap and a shout would have cost less than a cry and struck more.
- **A re-sent blow needs its own least gap.** Crescendo built all the way sends four rings from each of four notes: sixteen blows in two
  seconds. `Throat.struck` lets one foe be struck once in 12 ticks, and `Throat.mended` one friend mend once in 15, however many there are.
- **Look at things as often as a ring passes them.** Glass between two notes was looked at every third tick to save time, and two rings that
  just touch are past each other in one. It's every tick now unless there's a crowd of notes.
- **A mob can't be told not to have heard once.** Clearing its target works for a tick, then it finds the singer again by itself.
  `SonicEvents.target` says no while it's walking to a hum, dazed by a howl, or on the wrong side of a wall of quiet (`Walls.muffles`).
- **Send a mob somewhere more than once.** One `moveTo` is dropped if the mob's in the air, or by its next goal. A howl keeps a list of who it
  sent where (`SonicSkills.LOST`) and sends them on again whenever they've stopped.
- **A wall of sound is `PaneSolids`' business, not a block.** `Walls.solids` gives it shapes for one body at a time: a foe's stopped by it, a
  friend walks through, and a floor of it holds friends up.
- **The rings' three colours are the rule, not a palette.** Rose is a voice being sung, low blue a note that's been left, bell where they
  cross. Listening keeps every colour, because that's what's heard. Nothing's drawn as a stave or a note head any more.
- **Tests:** foes in `NewHero` have 200 health, and a hum doesn't lead anything over 100. A friend of a fake player is a tamed wolf:
  `Casts.friends` never finds a fake player. An arrow leaves the test's box in half a second, and reads as slow ever after.

### How their body moves

Somebody who hears everything a moment before anybody else does, and whose voice is a good deal bigger than they are. Four families: the
breath (the ribs up, the shoulders back), the note (out of the chest, the chin after it, the hands open at their sides), the push (their own
voice moves them and they lean into it) and the hush (small and still, a hand to the ear). They never point. The voice leaves the mouth the
body carries: `SonicGeometry.mouth` adds `BodyAnchors.neck`, and every path shows the gesture before sending the effect.

## The voice as force, and what it does to whoever's hit (Trello #180)

The user asked for the cries to be more intense, and for anyone hit to have ringing ears and slightly dazed sight that depends on how
long they were in the blast. All of this stayed through the rework.

- **Air is drawn as shock fronts, not rings of colour.** `SonicArt.shock(c, at, dir, radius, k, light, air, ripple,
  phase)` is one front: a bright rim (three-layer glow), a thick pale body of air (`AIR`) behind it and a prism edge.
  A move is a train of them leaving the mouth at the move's speed (`CRY_SPEED`, `CRESCENDO_SPEED`, `SHRIEK_SPEED`
  blocks a tick), light fading fast (`exp(-since*.55)`) and air slowly (`exp(-since*.16)`), so the head of the train
  is a flash and its tail is a pressure wave. `mouthFlash`, `core`, `speedLines`, `impact` (rings on the struck
  plane, chips, dust) and `groundShock` finish every move; `dust`/`dustRiver` colour the dust from the block under
  the beam (`dustColour`: its map colour mixed 45% toward `DUST`), found by `groundBelow` on the client.
- **Bent air is a real refraction pass, `client/effects/setpiece/Refraction`.** Shapes are queued in SOFT
  (`band`: a frustum cup round an axis; `halo`: a camera-facing ring; `streak`: a camera-facing ribbon), and
  `SetPieceClient.render` calls `Refraction.flush()` between SOFT and GLOW. The flush copies the main target
  (`SceneCopy.take()`: `glBlitFramebuffer` into a `TextureTarget`, the draw binding restored in `finally`) and draws
  the shapes with the core shader `heroes_refract` (POSITION_TEX_COLOR). `u` runs −1 to 1 across a shape; the
  fragment shader pushes the sample along the screen-space gradient of `u` (`dFdx`/`dFdy`) by `sin(u·π)` and samples
  red, green and blue at three different pushes for a prism split. The colour carries the knobs: red = bend,
  green = split, blue = catches (a sliver of light on the squeezed side), alpha = amount. **Any power can use it** for
  heat haze, shock waves or warped space: queue a shape in SOFT. It is off under an Iris pack (`compat/iris/IrisLink.shadersOn`, the one guarded
  Iris class) and scales with vanilla's Distortion Effects (`screenEffectScale`).
- **A status the server counts and every client drains.** `sonic/SonicDaze` keeps a level 0 to 1 per body:
  `SonicService.hit` (and `StandingWave`'s two hits, which don't go through it) adds `exposure(damage)` =
  0.04 + 0.025 per point. It holds `HOLD` ticks after the last hit and drains `DRAIN` a tick, and `decayed(level, ticks)`
  is the one rule: the server sends `SonicDazePayload(entity, level, kick)` only when a hit raises it (to the body
  and everyone tracking it) and to anyone who starts tracking a body still reeling (`SonicDaze.tracking`, no jolt), and every
  client runs `decayed` from the moment it heard. Nothing is sent while it fades.
- **What the daze looks like is the client's (`client/SonicDazeClient`).** The whine is an
  `AbstractTickableSoundInstance` on the MASTER source, so `DazeView.duck()` (which now takes the lower of the Last
  Day's duck and `SonicDazeClient.duck()`) muffles every other sound without muffling the whine. Double vision draws
  the scene copy twice in `RenderGuiEvent.Pre` (priority HIGH, `receiveCanceled`), tinted rose and azure and drifting
  apart; blur borrows `processBlurEffect` with the menu blur option; the roll is `ViewportEvent.ComputeCameraAngles`
  times `VisualComfort.shakeScale()`, skipped while `DazeView` runs; a hard hit flashes white through
  `VisualComfort.flashAlpha`.
- **A body bent by a status: a TAIL mixin on `LivingEntityRenderer.setupRotations`** (`mixin/SonicDazeBodyMixin`).
  It runs inside the renderer's own push/pop, so the sway and jolt can never unbalance the pose stack the way a
  `RenderLivingEvent` push without its pop would. The halo round a dazed head is `SonicArt.drawLive` (skipped for your
  own head in first person and past 64 blocks).
- **A re-sent piece draws once.** The scream is re-sent every two ticks with a long life; `SonicArt` draws only the
  copy `SetPieceClient.boundTo(Piece.SONIC_SCREAM, owner)` returns, or the overlapping copies stack into a glare.
- **Server feel.** Every cry shakes the camera of everyone within 10 blocks (`CameraShakePayload.sendAround`), a held
  scream every half second, and kicks block dust off the ground under the beam (`SonicService.kickDust`, which checks
  `hasChunkAt`); a cry that lands plays a wind-charge burst where it hits.
- **Admin:** `sonic/SonicCommands`: `/heroesevolved sonic daze status|set <level>|clear [targets]`. `set` reaches
  creative players (a hit never does), so you can see and hear it while building. Tests:
  `SonicGameTests.aCryRingsTheEarsAndAHeldScreamLeavesThemReelingLonger`,
  `theRingingHoldsThenDrainsAndSparesCreativePlayers`.

## Two moves with a rule of their own

- **`sonic/Slapback`**: the whole flight is planned at the throw (`path`: `level.clip`, reflect off `Slapback.face`,
  restart 0.05 off it). Never reflect off a bare `hit.getDirection()`: on the joint between two blocks of a wall it can name
  the side the next block covers, and the note stayed inside the joint (December 2026). Each foe is struck by the earliest leg that passes it, at `SonicGeometry.slapbackAt`
  ticks, and re-checked then (a foe that walked well off the line is missed). Each leg is its own `SONIC_SLAPBACK`
  piece sent with `delay` = the whole ticks before it starts; the fraction of a tick (in sixteenths) and the face it
  ends on are packed in the seed, so a 4-blocks-a-tick note doesn't jump a block at each bounce. Bounce sounds ride
  the same schedule.
- **`sonic/Counterpoint`**: a `LivingIncomingDamageEvent` at HIGH priority cancels the first blow whose source has a
  living entity, on the singer or on anyone `Allies.allied` with her within `COUNTER_RADIUS`; a shot is answered at
  its shooter (`source.getEntity()`). `BYPASSES_INVULNERABILITY` and entity-less damage land. The hum is removed
  before the answer's own `SonicService.hit`, so the answer can't set off another. The held note is re-sent every 10
  ticks and drawn from the newest copy only, and stops drawing at once when `SONIC_COUNTER_ANSWER` supersedes it.
