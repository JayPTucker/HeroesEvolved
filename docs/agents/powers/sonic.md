# Sonic Resonance: notes for agents

The kit, follow-ups and the interaction tree (`sonic/`, `SonicArt`, `SonicSkills`). What the player sees: [sonic-resonance.md](../../sonic-resonance.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## How her body moves (December 2026, on the shared rig)

- **Her awakening is `SONIC_AWAKEN`** (December 3, 2026): hunched with her hands over her ears as the world gets too
  loud, shaking harder as it builds, then thrown open, head back, by her first scream on `SonicMotion.AWAKENED`, the
  intro's charge. Every move she makes is now on the rig.

The second power reworked on the rig, after Quake (the animation skill's fast path).

- **`sonic/SonicMotion`** holds her 18 bodies as `motion/Beats`, in four families that share a shape and differ in
  degree: the loud voice (Cry, Scream, Howl, Crescendo's gather and release, Sing), the quiet head (Cup, Listen, Hum,
  Hush), the hand (Pluck, Snap, Clench, Conduct) and the whole body (Wall, Shove, Vault, Dive). `PowerArmPoses.sonic`
  and `FirstPersonArmGeometry` time her arms from the same constants (`VOICE`, `THROWN`, `FLICKED`, `DRIVEN`,
  `downbeat`), and `BUILT` is `SonicService.CRESCENDO_TICKS`.
- **She is not Quake.** She stands tall on a narrow singer's stance and leads with the chest and head; Quake lunges
  low on a wide one and leads from the feet. Nothing of Quake's shapes was reused, only the timing of a move that acts
  on the press (out at once, thrown back by it, steadied).
- **Every move acts on the press**, so nothing winds up. Shatter Note's old gesture raised the hand for three ticks
  and snapped after the hit had landed; it now snaps on the press.
- **The voice leaves the mouth the body carries.** `SonicGeometry.mouth` adds `BodyAnchors.neck`, the first anchor
  that isn't a shoulder, and every server path shows the gesture before sending the effect.
- **Held:** Sing joined Scream, Gather, Dive, Hum and Hush on `Gestures.HELD`, because Standing Wave re-sends it.
- **Crescendo's arms never spread before:** raised to the front, they were "spread" with `zRot`, which only spins an
  arm about its own length. They open with `yRot` now (the rig.md trap Quake's shell hit first). The first-person Wall,
  Shove, Clench, Cup and Sing lost rolls that swung their arms 30° to 52° sideways.
- **Strips:** the held moves need `-Pticks=60 -Pages=-1,2,5,8,12,16,20,30,45,59.75,63` to show the whole build.

## Reusable patterns from the Sonic Resonance rework

Sonic Resonance (`sonic/`, art in `client/effects/setpiece/SonicArt`) was reworked in November 2026: every move,
skill and style has its own pose and set piece, three moves gained free follow-ups, and the tree became eighteen
interactions (`sonic/SonicSkills`). What the player sees is in [docs/sonic-resonance.md](../../../docs/sonic-resonance.md).

- **One damage helper makes a status cheap.** Every sonic hit goes through `SonicService.hit(owner, target, damage)`.
  Ringing (`SonicService.ring`) is left by four sources (Focused Shriek, Shatter Note, a braced Cry, Deep Echo), and
  `hit` cashes it in for extra damage and Resonance. Route a power's damage through one helper, and a new mark or
  bonus is one change.
- **Moves that pass through your own constructs.** A Cry or Crescendo checks its line against the singer's Note
  (`onLine`: distance from a segment) and Wall (`throughWall`: a ray crossing the wall's plane inside its box). A tap
  through the Note breaks it harmonic for free; the held scream feeds it; Feedback Loop amplifies through the Wall.
  Cheap geometry against your own things gives combos without new state.
- **One key, several follow-ups.** Note (press: break; Shift: carry it once), Wall (press: shove; Shift: drop),
  Vault (press in the air: dive). `SimpleAction.followUp` runs before cooldown and stamina and sees
  `c.modifierHeld()`, so one predicate picks between two follow-ups. A follow-up that returns false falls through
  to the normal Shift-deactivate (the Wall's drop).
- **A moving construct drawn from one packet.** A shoved Wall moves a fixed `SonicGeometry.WALL_PUSH_SPEED` a tick;
  the server and `SonicArt` both call `SonicGeometry.pushed(start, normal, age)`, so a single `SONIC_WALL_PUSH`
  piece draws the whole roll. The standing wall's re-sent piece is bound to the owner, so `superseded` stops it the
  moment the push starts.
- **An opposite is the same shapes inverted.** Silence (Quiet Zone, Silence Dome) reuses `SonicArt.front` in slate
  colours with rings that close inward. Four primitives (`front`, `trace`, `staff`, `glyph`) and one palette
  (`tone(k)` blends rose, amber, mint, azure and violet) draw all twenty-one pieces.
- **Re-sent poses must be continuous.** The scream, Crescendo's gather, the dive, Resonant Guard's hum and the Quiet
  Zone's hush are refreshed while they last, so they are on the held list, `Gestures.HELD`; otherwise each
  refresh restarts the gesture from frame one.
- **Delegate the whole branch.** `SkillActionService` returns `SonicSkills.skill(c, branch)` directly.
- **Taking a power off the stat-bonus list breaks tests that used its stat nodes.** A stamina-discount test bought
  `sonic_resonance_0_0`; it now uses Empathic Mimicry (see [quake.md](quake.md)). Search the tests for a power's `_0_0`/`_1_0`/`_2_0` nodes when you add it
  to `SkillTreeService.bonus`'s list.
- **Photographs:** `tools/sonic-kit-preview.init.gradle` (`uitest/SonicKitPreview`) shoots every move, skill and
  style into `build/sonic-kit-preview/screenshots/`.

## The voice as force (December 2026, Trello #180 "more like Black Canary")

The user asked for the cries to be higher quality and more intense, like Black Canary's, and for anyone hit to have
ringing ears and slightly dazed sight that depends on how long they were in the blast.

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
  `theRingingHoldsThenDrainsAndSparesCreativePlayers`. The preview's `d1`..`d4` shots photograph a foe in the scream,
  reeling, and your own dazed view, and check `Refraction.framesBent()`.


## Three actives in place of three passives (December 2026)

Wider Shatter, Siren Song and Long Silence are the Rank III rewards of Shatter Note, the Resonant Note (`sonic_note`)
and Quiet Zone (the recipe is [kit-design.md](../kit-design.md), "More actives"). Their ids are unchanged, so
`SonicService.has(p, id)` still asks for them and `skills/RankPerks` answers. Their slots hold three new actives, each
its own class reading `SonicGeometry`'s `SUPERSONIC_*`, `SLAPBACK_*` and `COUNTER_*`, routed by
`SonicSkills.technique(AbilityUseContext, mechanic)` (the overload passes the cast's tier; the old `technique(player,
mechanic)` stays for the older techniques and their tests). `SonicSkills.tick`, `forget` and `clear` call each class's.

- **`sonic/Supersonic`** (Resonant Breaker): the path is planned and fixed at the press with `SpeedService.sweptFrom`
  (refused in `canUse` when there are under 2 blocks of room, before anything is paid); the body is moved by
  `StyleMotion.dash` with a `cushion`, but the boom only reads the planned path, so a dash cut short by a wall changes
  nothing a foe can see. The boom's timing is one function, `SonicGeometry.supersonicBoomAt(along)`, which the server
  strikes by and `SonicArt.supersonic` draws the rings and the head by: that is what keeps the warning ring at each block
  filling exactly as the boom gets there.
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
- Tests: `SonicActivesGameTests` (one per move; the wolf is tamed with `setTame` + `setOwnerUUID` rather than `tame(player)`,
  so no advancement trigger runs for the fake player). Not photographed yet (this change had no client runs): the first preview
  should look at the trail's rings from the side, a slapback leg's face ring on a wall, and the answer from a friend.
