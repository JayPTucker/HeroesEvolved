# Vibe: notes for agents

Cisco Ramon's power: blasts, two-way breaches you can see through, visions, holograms and Rift Fall (`vibe/`, `VibeArt`, `BreachViewClient`). What the player sees: [vibe.md](../../vibe.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## The rework of December 24, 2026 (read this first)

The power was made again on 2.0's kit: one rule (match the beat, and it opens), six presses a move, its own reserve, hidden
techniques and a compass tree. The design and its reasons are [vibe-rework.md](../../vibe-rework.md). It is still an **old world
power** ([1.0-powers.md](../1.0-powers.md)): `newpower/Remade` lists the two that use the kit, `NewPowers.is` says no to them,
and they climb to Level 20 with three branches. The sections after this one are older; breaches, visions, frequencies and the
look they describe are what the rework stands on, and still hold. Vibe Lance, Fixed Point, Flashstep and Reverb as skills are gone.

| What | Where |
| --- | --- |
| The beat of every body, and whether a blow counted | `vibe/Beats` (`strike` is the one question; nothing else keeps time) |
| What is worn on the forearms, Feedback, Out of Tune | `vibe/Bands`, a `Reserve` that starts empty and is earned |
| The five moves by press | `vibe/VibeMoves.press` to `Rings`, `Doors` and `VibeBreaches`, `Listening`, `Guards`, `RiftFall` |
| Walking through a breach | `vibe/Passage` on the server, `client/BreachWalkClient` |
| A real door standing by a breach's machinery (Worldwalking's to the shop) | `vibe/Doorway`: nobody's breach, its own rules; a third kind of `VibeBreaches.Gate` |
| A breach under a fall | `vibe/Falls` (saves), `Doors.leap` (throws them on) |
| Blows that come late, ground that hums, hidden techniques | `vibe/Late`, `vibe/Plates`, `vibe/Tunes` |
| Drawing | `client/ClientBeats` (which ring, and what tick was on the screen), `setpiece/BeatArt`, `client/VibeBands`, `VibeArt` |
| Anyone who isn't a player | `gifted/MobVibe`, `vibe/Drops` (their Rift Fall) |
| Admin | `vibe/VibeAdmin`: the row "beats"; `/heroesevolved vibe` |
| Pictures | `tools/new-powers-preview.init.gradle -Ppower=vibe`, scenes in `uitest/RemadeScenes`; `uitest/BreachWalkMeter` measures a walk through a door frame by frame |

- **Judge what they saw.** The client draws the ring from the tempo it was sent and says which tick was on the screen when the
  key went down; the server trusts that within `Beats.TRUST` (6) ticks of its own. Judged by arrival, 150 ms of lag would miss
  every beat.
- **A walk through a door is the client's.** The server used to notice a crossing a network trip late and teleport them to a
  fixed step past the far mouth, standing still: they saw themselves walk on past the door, then snap. Now the client moves its own player on the
  frame the eye meets the opening, keeping the place across the mouth, the look, the pace and the step, and the server checks and
  follows. What each part of it cost before it was smooth: settle the feet on the far floor and let the *eye* make up the
  difference; hang in the air while the far land is still loading; count the player's own ticks, because the server sets the
  world's clock back and a glide was cut short; don't draw the far mouth while they come out of it, or the land they left
  flashes; tell everybody watching just before the body moves, or it slides across the land between the two mouths.
- **A door that saves a life asks for nothing.** `Falls` has no cooldown and no Level past Breach's own, takes only what stamina there is,
  and cushions the fall from the key press, so a body that reaches the ground before its door lands soft too. Looking up means
  they want to be thrown on, not saved.
- **A mob that goes through a door is snapped, not moved.** `teleportTo` alone is eased by every client over three ticks, so it
  slid across the ground between its doors: `MobVibe.out` sends `SnapBodyPayload` with it. Use it for any mob that vanishes from one
  place and is at another.
- **A warning outlasts its fill.** `GiftGeometry.STRIKE_FILLS` and `RIFT_FILLS` are when the ring is full and the blow lands; the piece
  itself lives a few ticks more. Pieces as long as the fill were gone before the hit on a client a tick behind.
- **Asking about PvP with a fake player:** a game test's own fist against a player goes through the server's PvP rule, which is off on
  the test server. Test the rule (`Beats.strike`'s answer), not the damage.

## The vibration language (the rework of December 11, 2026)

Everything Vibe draws is a vibration, and nothing in it is a jagged bolt (the old art was `filament` lightning in
blue, which read as weak Electrokinesis). Every effect and every gesture goes through the same four beats: **the note
is found** (few lobes, loose, slow) → **the pitch climbs** (lobes multiply and tighten) → **it breaks** → **it rings
down** (fewer lobes again, fading). These are my defaults; the user has not confirmed them.

- **Four primitives in `VibeArt`, and nothing else for energy:** `string` (a standing wave along a line: its two
  extremes drawn faintly, the moving strand bright, glints on the still points every `VibeGeometry.NODE_STEP`), `mode`
  (a standing wave round a ring with n lobes), `figure` (the nodal lines sand makes on a struck plate, from the
  `LADDER` of mode pairs, cached in `FIGURES`; a higher step is a finer figure) and `band` (a ribbon through points).
  Air bending is `Refraction.band/halo/streak`. `filament` survives only as a thin straight hair for the plan line.
- **Lobe count is the pitch.** A gather starts on 2–3 lobes and tightens to the cast's own count (the palm blast 3,
  a wide one 5); a breach's rim climbs from 3 to `VibeGeometry.LIP_LOBES` (6) as it opens; a lock's floor
  figure steps up `LADDER` each third of its warning. What rings down loses lobes again. Give a new effect a count and
  a direction (climbing or falling), never a fixed texture.
- **A breach's rim is the same standing wave as its cutout.** `VibeGeometry.lipScale(angle, time)` is
  `cos(angle * LIP_LOBES) * cos(time * LIP_BEAT)`: lobes swinging against each other round points that never move.
  `VibeArt.iris` draws `lipExtreme(angle, ±1)` faintly either side and glints on the still points; the window's
  stencil reads the same `lipScale`, so the view through never shows past the rim.
- **A held blast's hit rides the ring the client draws.** `VibeService.tickStream` puts a pulse in `stream.flying`
  every `STREAM_PULSE` ticks (`nextPulse`) and lands the oldest once it has flown
  `VibeGeometry.pulseTicks(reach)` (2.4 blocks a tick, never under one tick). The client is sent the stream's age as
  the piece's seed (`SetPiecePayload.sendSeeded`), so it draws each ring where the server has it; the second leg of
  Through the Seam is sent the age less the first leg's flight. A pulse that has flown more than two ticks past where
  the blast now ends (the aim swung onto something nearer) is dropped unlanded, as its ring is no longer drawn, or
  swinging onto a near foe would land every pulse in the air on consecutive ticks. `ProjectileRangeGameTests.heldVibeBlastLandsWhenItsRingArrives`
  checks an enemy 24 blocks off is untouched while the first ring flies and hurt as it arrives.
- **A resource you can see, that flies home:** every shot the guard swallows hangs in its mouth as one more ring
  (`guard.stored`, the piece's scale). Return Fire sends `Piece.VIBE_RETURN`: the rings fly to the palm over
  `VibeGeometry.RETURN_TICKS` (3), and the server delays the wave (and Overflow's due tick) by the same constant.
- **Every hit answers.** `Piece.VIBE_HIT` draws a ring on the struck face and its `figure`; `BodyCopies` stands the
  struck body either side of itself as two doubles for `SHIVER_TICKS` (`VibeGeometry.shiver`, wide at once, beating,
  dying away). A blast slung out of a breach flares at the palm (`Piece.VIBE_FLARE`).
- **New pieces and gestures go at the end of their enums** (`VIBE_FLARE`, `VIBE_RETURN`; six gestures below), and the
  protocol string went to 207 (`VersionMismatch.NETWORK`).
- **Photograph a cast a frame a tick:** `./gradlew runClient --init-script tools/vibe-preview.init.gradle
  -Pkit[=blast,blastfp,breach,guard,prism,rift]` shoots each named move from the side on consecutive
  ticks (`kit-<name>-NN.png`), with real foes, and reports each cast's result. The beats of a 6-tick gather cannot be
  judged from the old one-shot-per-move run.

## How the body moves (reworked December 11, 2026, on the shared rig)

- **`vibe/VibeMotion`** bends all 21 gestures through four named silhouettes, one per beat: `FEEL` (light on the
  feet, a little side-on, the lead hand out), `TUNED` (wound round the middle behind that hand), `BROKE` (the hips
  twisted open, the palm gone through) and `RUNG` (knocked back a step with the arm still out; `KNOCKED` is the
  lighter one). `tuning(shape, age, found)` lays a slow shoulder sway over the gather that dies as a fast tremor climbs
  (`tremor`), and `rung(shape, age, at)` shivers the whole body for `RING` (7) ticks after the break (`ringing`,
  `shiver`). The arm files read the same public helpers, so hands and body shake together.
- **A cast's arm stays on the line from tick 0.** The gather ring sits on the casting palm (`VibeGeometry.hand` = the
  main shoulder + reach along the aim), so drawing that arm back for a wind-up pulled the hand out of its own ring.
  The body and the off hand tell the wind-up instead: `VIBE_BLAST` winds the body behind the locked arm, `VIBE_REVERB` crosses
  the wrists out in front and pulls them wide apart, `VIBE_STREAM` leans right in with the off hand gripping the wrist
  and rocks back 5 degrees on every pulse (`pulse(age)`).
- **Six gestures added (the end of `ArmPose`):** `VIBE_BLAST` (a tapped palm blast; `VIBE_PALM` stays the fighting
  jab and the slung blast), `VIBE_REVERB` (`VIBE_CROSS` stays the rear jab), `VIBE_STREAM` (the held blast, which
  borrowed `VIBE_CHANNEL`), `VIBE_PUNCH` (the breach punch, which borrowed `VIBE_PALM`), `VIBE_RETURN` (Return Fire:
  catches the rings at `CAUGHT`, then throws) and `VIBE_MARK` (the marker tap and a Rift
  Beast's command, which borrowed `VIBE_READ`). `VIBE_STREAM` and `VIBE_GUARD` are in
  `Gestures.HELD`.
- **Timings are the server's:** `FOUND_PALM`/`FOUND_HEAVY` are `VibeGeometry.GATHER_PALM`/`GATHER_HEAVY`, `GATHERED`
  and `PULSE` are the stream's, `CAUGHT` is `RETURN_TICKS`, a lock is thrown up at `LOCKED`
  (`LOCK_WARNING_TICKS`), and Rift Fall is dragged down from `RiftFall.WARNING` (`DRAGGING`). `FALLING`, `FALLEN` and
  `STRUCK` are gone.
- **Two shapes that read wrong first and what fixed them.** Breach Guard upright with level arms was a sleepwalker:
  it needed a fold of 18, the hips ahead, a long stance and the palms at face height (`aimX - .3`), as on a door being
  forced. Prism Lock's sink with a fold of 20 and hands at hip height looked like standing: it needed 26 and the arms
  reaching right down (`-1.0` forward), so the palms press the floor figure, before the throw up into a V at `LOCKED`.
- **Kept from the December 4 pass:** Seam Sweep is `VIBE_GROUND` (a palm flat on the ground under a fold of 62, both
  first-person hands under the bottom edge), Breach Kick is `VIBE_KICK` (the firebender's arms, legs and turn through
  `firebend(...)`, plus its own lean back), the blink is `VIBE_SIDESTEP` (the shared sidestep's arms, its own duck),
  and loading a counter shows `VIBE_GUARD` for 8 ticks. The awakening is `VIBE_AWAKEN`: wound with the lead hand out,
  the tremor climbing until `VibeMotion.AWAKENED` (28, the intro's charge, which the `Spec` reads), then torn open and
  knocked back with the lead arm still up on its edge, held; `VibeService.awaken` shows the same held gesture, so it
  keeps its age. Rift Fall's first-person hands go out of the top of the view while the ring fills (held at the top
  edge they covered 62% of it), then are whipped down out of the bottom.
- **First-person yaw is inward-positive.** Reverb's hands were first written with the old `VIBE_CROSS` signs and came
  out apart when "crossed": check every new first-person pose with `tools/first-person-aim.py` before photographing.

## Reusable patterns from Vibe

- **A vision in another world must not be forgotten by its own crossing.** `VibeEvents.dimension` forgets a player who
  changes worlds, which ends any vision; a staged vision (`VibeVisions.staged`, the way back's vision of Odessa) ended
  the tick it began. Moves the vision makes itself go through `VibeVisions.cross`, and the event skips while
  `VibeVisions.crossing()` is true ([time.md](time.md), "The way back").

- **A memory carries how its people looked (Trello #287).** Ghosts read gear off the live body (`Likeness.gear`), so
  anyone unloaded, logged out or dead came back bare, and a player as a nameless default skin. `VibeSight.Trace` and
  `Use` now keep a `Look` (profile and the six equipment slots, copied when the memory is made), sent privately as
  `EchoLookPayload` just before each echo, keyed by where the echo stands; `VibeEchoes.remembered` uses it before the
  live body. Keep the two in step: the payload must go before the `SetPiecePayload` for the same spot.

Vibe (`vibe/`, art in `client/effects/setpiece/VibeArt`) is Cisco Ramon's power, added in November 2026: Vibe Blast,
two-way Breaches, Read the Vibe, Breach Guard → Return Fire and Rift Fall (the slot that was Frequency Lock). What the player sees is in
[docs/vibe.md](../../../docs/vibe.md).

- **A mouth needs room for a body, not its rim (December 2026).** Breaches were refused in corridors, under low
  roofs and beside one block because `clearMouth` asked for the whole 0.96 x 1.27 iris box to be empty. Now a standing
  mouth asks `passable` (the traveler's own box at its feet, or centred on a floating mouth) and the far mouth asks
  `openCenter` plus the existing `safeArrival`. `upright` nudges instead of refusing: it walks tilts, then reaches
  (`REACHES`), lifts and side steps, and takes the first candidate that fits, so a refusal only happens when nothing
  near fits. Aimed exits that hit a face try `surfaceExit` (flush on the face, facing out); hitting a ceiling tries it
  first so the exit opens under the roof, not on top. Grounded entries clamp their tilt to `FREQUENCY_TILT` so a mob
  can still walk in when the viber looks steeply down at a frequency. Tests: `VibeBreachAngleGameTests`.
  A breach whose far end doesn't hang on the look (frequency, glimpse, way back, vision) takes `nearMouth`: the look's
  `upright`, else `upright(player, 0, yaw + turn, 0)` round `TURNS` (45° steps, nearest first), so facing a corridor's
  wall no longer refuses it (Trello #232). `roomHere` asks the same; aimed breaches and markers still follow the look.
- **Two questions, not one: may a breach open here, and may one lead in or out (December 15, 2026).** Every breach
  asked `VibeBreaches.travelWorld`, which refuses all `heroesevolved:` worlds, so no breach opened in the Wither
  fight, though its discharge answer is "hops out through a breach". Now `breachWorld` (travel worlds plus
  `WitherGeometry.DIMENSION`) gates what stays in the viber's world: aimed `open`, `mark`, `openToMarker`, `flash`,
  `VibeBeast.summon`. `travelWorld` still gates everything that crosses worlds or saves a place: `openTo` (frequencies,
  Glimpse, the way back), `openToVision`, visions, `markable`. Inside, `VibeFrequencies.refusal` answers `sealed_in`
  ("only within this place") and `holdTarget` returns -1 right after the marker, so a held key with a pick opens where
  the viber looks. Another arena that should allow breaches is one more branch in `breachWorld`. Test:
  `VibeOssuaryGameTests` (enters the real cage).
- **An open breach is open to anyone (Trello #284, the user: "anyone should").** `VibeBreaches.canCross` asks only
  that the owner can still use powers and anyone else is free to move; friends, foes and mobs all walk through, so the
  owner shuts it behind them. A breach asking `isFriend` was the bug.
- **One crossing test for every opening.** `VibeGeometry.crossing(from, to, center, normal, width, height)` checks a
  segment against the same ellipse the viewer sees. Breaches use it on each traveler's last two body centres; the guard
  uses it on each shot's step. Reuse it for any doorway, rift or window.
- **A portal keeps your direction of travel.** A traveler comes out on the side of the far mouth they were heading for
  (`Mouth.arrival(side)`), turned by the angle between the two mouths (`Mouth.yaw()`). Sending everyone out of the front
  of the far mouth bounced anyone walking back through it between the two mouths.
- **A link to another dimension.** `VibeBreaches` keeps both mouths' chunks ticking while the link is open, moves
  players with `changeDimension(new DimensionTransition(...))`, and adds them to `CROSSING` while they move, so the
  `PlayerChangedDimensionEvent` handler that tidies up a power (`VibeService.forget`) doesn't close the link they're
  using. A saved destination lives in `Player.PERSISTED_NBT_TAG`, so it survives death.
- **A breach view never copies a body part (December 2026).** `Level.getEntities` lists `PartEntity`s (the Ender
  Dragon's parts, other mods' multipart bosses), and a part's `getAddEntityPacket` throws. A breach opened out of the
  End during the Dragon fight crashed a hosted server once someone stood by the far mouth looking back. Every actor
  goes through `BreachActorsPayload.Actor.showable` and `capture`, which returns null for a part and for any entity
  whose copy throws (that type is then left out, logged once). Test: `EndBattleGameTests.breachViewOfTheDragonLeavesItsPartsOut`.
- **A short combat memory.** `VibeSight.record` keeps every hit (`LivingDamageEvent.Post`) in a bounded deque for 25
  seconds; a read replays the matching ones privately (`VibeGeometry.privatePiece`) and marks the attackers. Any
  "what happened here" power can read the same trace. A scene read reaches `VibeSight.SCENE_RADIUS` (12) round the
  touched spot from either fighter: 5 round the victim alone made testers touch the exact spot to replay a fight.
  Powers used are kept beside the blows (`VibeSight.used`, called from `AbilityUseService` next to `Traces.left`, which
  keeps the days-long merged marks; this keeps each use for 25 seconds) and replay as `VIBE_ECHO` pieces whose scale is
  `VibeSight.USE_SCALE` plus the power's `MimicColors` index: the client draws the user tinted that colour with the
  right arm out along the aim, and a thread from the hand. A read never shows the reader's own uses.
- **Catching fast shots needs three hooks.** The guard screens each projectile's step in `EntityTickEvent.Pre`
  (lowest priority), again in `ProjectileImpactEvent` (a shot whose whole step fell between ticks), and TaCZ rounds in
  `TaczLink`'s `EntityHurtByGunEvent.Pre`.
- **Switching another power off for a while.** Rift Fall's landing (and Prism Lock) puts a caught speedster in `VibeService.DESYNCED`, and
  `AbilityUseService` refuses Superspeed while `VibeService.desynced(player)` is true. `desync` is package-visible so
  `VibeKitGameTests` can test the rule directly (the test server never allows PvP).
- **`SpeedService.swept` returns a position, not a displacement.** Subtract the entity's position before measuring how
  far it got. The awakening's rescue once treated the result as a displacement and never moved anyone.
- **A wave through your own portal.** Through the Seam asks `VibeBreaches.seam(owner, from, to)` for the first open
  mouth a wave crosses; it returns the crossing, the matching point on the other mouth and the turned direction
  (`VibeGeometry.rotation`). The first wave stops at the mouth, and a second one leaves the far mouth when the front
  arrives, sharing one strike list. Any projectile that should pass through a portal can use the same lookup.
- **Every passive ties two moves together.** Slingshot (cross a breach → next blast), Return Address (guard → mark),
  Overflow (Return Fire → a small lock queued in `OVERFLOWS`), Residual Sense (damage taken → mark). Marks never shorten
  (`VibeSight.mark(player, target, ticks)` keeps the longer one), so several sources can feed them safely.
- **Waypoints that grow with level.** Breaches go to frequencies (`VibeFrequencies`): a fixed array of slots in the
  player's persisted data (so they survive death), `slots(powerLevel, worlds)` deciding how many are usable (one, then
  one every four Power Levels, two more from World Frequency). An old single-value save (`heroesevolved_vibe_anchor`)
  is read into slot 1 on first use. Copy this for any power with saved places.
- **A saved slot is never overwritten by one click (Trello #283).** The wheel opens on Shift + Breach, so a Shift still
  held turned the first click into a re-tune of the saved slot under the cursor. Shift-click (move here) and right-click
  (forget) on a saved slot now arm on the first click and act on a second within `CONFIRM_MILLIS` (3 s), with a warning
  in the hover text; an empty slot still takes the first click.
- **A wheel pick only picks; the held key pays (December 2026).** The user asked for tap = marker, Shift + Breach =
  the wheel, hold = open. Shift + Breach's `followUp` opens the wheel at once (marked handled, so its release does
  nothing). A click sends `FrequencyChoicePayload.SELECT` (the old `BREACH`, same value 0): `VibeFrequencies.select`
  remembers the slot (`last`), drops any marker and vision spot, and says "Picked: …"; nothing opens and nothing is paid.
  The held key then fires the normal paid press with `VibeFrequencies.holdTarget`: marker, then vision, then the pick
  (`DEATH` too), else where you look (-1). `PICKS` + `activatePick` still route that press through
  `AbilityUseService.activateAction` with Breach's built-in action key, so it works after a rebind and cooldown,
  stamina, sounds and `SimpleAction.Builder.travel`'s distance cost apply. `FrequencyListPayload` carries `selected`
  (drawn as a bright band), `wayBack` and `deathNote` (why Where You Fell can't open, as a lang key). The server checks
  the player's current slot count on each choice. Tests and previews: `VibeBreaches.pickAndHold(player, slot)` (pick,
  press, fire; false if the pick is refused) and `aimHold` (press, hurry, fire at where you look).
- **A marker a tap leaves.** `VibeBreaches.mark` works out the aimed exit now (`aimedExit` on `upright(player, 89.99F)`,
  the same exit a hold would aim at) and keeps it in `MARKERS` with its `ServerPlayer` and an end tick
  (`VibeGeometry.MARKER_TICKS`, 300, one constant the server and `VibeArt.marker`'s countdown arc both read). It is
  sent only to the viber (`PacketDistributor.sendToPlayer`, a `VIBE_MARKER` piece bound to them: thread from the hand,
  dashed outline, countdown, flicker in the last 40 ticks; culled at 320 blocks, not 224). A hold with a live marker
  calls `openToMarker`: the usual near mouth, the marker's mouth as the far one (`Gate.marked`: never re-aimed by
  `follow`), and on opening `unmark(owner, true)` sends `VIBE_MARKER_END` with scale 2 (fills white) instead of 1
  (fades). A marker in another world than the viber's counts as gone.
- **The way back: a destination that isn't a slot.** Where You Fell is `VibeFrequencies.DEATH` (-3; `MARKER` is -4,
  `VISION` and -1 as before), a pick the wheel shows from `WayBack.LEVEL` (10) in Breach mode. `WayBack.frequency` makes
  a `Frequency` from the player's own vanilla `getLastDeathLocation()` (dimension and block), so grave mods are never
  touched and nothing new is saved. `WayBack.refusal` answers what can be known before loading (not unlocked, no death,
  lost world, `travelWorld` false = sealed, world border, standing on it); `BreachGround.loaded` waits for ±24 blocks
  (`VibeFrequencies.loaded(level, frequency, slot)` asks it for `DEATH` and `VISION`), then `WayBack.exit` asks
  `BreachGround.nearest`: a disc of 16 across and 12 up/down for `standable` feet (solid harmless floor, two dry open
  blocks), nearest in 3D first, skipping spots under 4 blocks from the viber, and the first upright mouth `exitFits`
  accepts at four turns; in the open (no ceiling) it then tries the heightmap surface within 24, nearest across. A
  void death clamps the search height into the world first. `WayBack.protectedAt` asks `WorldMutationPolicy.mayAffect`
  at the exit and the landing.
  The gate is `Kind.WAY_BACK` (open `WayBack.LIFETIME`, 600 ticks); its channel art adds `VibeGeometry.WAY_BACK_FLAG` to
  the scale so `VibeArt` draws the dashed outline and the violet rings. Cross-world without World Frequency: only
  `VibeFrequencies.refusal` asks for World Frequency, and the way back skips it. Story worlds stay sealed: the
  Collection sends a player home at once outside a fight and its rebuild discards every non-player entity, so a grave
  there can't be reached anyway (a follow-up for the Collection, not for Vibe).
- **Asking "may I change this ground?" without a break event.** `WorldMutationPolicy.mayAffect(player, level, pos)` is
  the event-free half of `canEdit`: `mayBuild`, a loaded chunk, build height, the world border and `mayInteract`
  (spawn protection). `canEdit` is now `mayAffect` plus the posted `BreakEvent`. Use `mayAffect` for any probe;
  `VibeWayBackGameTests.groundYouMayNotBuildOnIsRefusedWithoutABreakEvent` counts break events to keep it so. A claim
  mod that answers only block events can't be asked this way: it still stops the real edit, but not a breach.
- **Seeing through a portal.** When the destination chunks are loaded, the server captures a `BreachSnapshot` round each mouth (blocks and
  packed light inside a 30-block sphere, plus that biome's sky and water colours and the biome's registry id, run-length packed; a test keeps
  a flat arena's under 64 KB) and sends it in `BreachViewPayload` to players within 112 blocks of the other mouth, and
  again to anyone who arrives later or changes world. `client/effects/BreachViewClient` tessellates it off the render
  thread with the vanilla block and liquid renderers over a `BlockAndTintGetter` backed by the snapshot, into the chunk
  layers, with their relative yaw and pitch baked in (`VibeGeometry.rotation`, reused for actors, travelers and shots).
  Each frame after entities it marks the opening in the stencil buffer,
  pushes its depth to the far plane with `glDepthRange(1, 1)` and fills it with the far sky, draws the far terrain with
  the terrain shaders (`CHUNK_OFFSET` set to the near mouth, fog set to end where the snapshot ends) and writes the
  opening's own depth back.
  - The main target gets its stencil from NeoForge's `RenderTarget.enableStencil()` in a client tick. Fabulous targets
    that copy the main depth buffer use the same depth/stencil format. Far-side translucency draws into the main target.
  - Only the half of the far side ahead of the viewer is drawn, so a wall behind the far mouth never blocks the view;
    blocks in the mouth's plane go in both halves.
  - The liquid renderer writes positions within the block's chunk section and takes no pose; wrap its consumer to add
    the section's corner and the turn (`BreachViewClient.Moved`).
  - **Grass and leaves are coloured on the client.** The getter's `getBlockTint` runs the client's own resolver on the
    biome the snapshot names (`BreachViewClient.Getter`), so a season mod's tints come through too. The server once sent
    grass and leaf colours it worked out itself, which are 0 on a dedicated server: the far side's grass, tufts and
    leaves drew black there, while flowers and dirt drew fine. It showed first under Complementary on a hosted server
    and was reported as a shader bug ([servers.md](../servers.md), "A dedicated server has no colour maps"). The
    multiplayer check opens a breach and checks the colour (`MultiplayerCheckClient`, `multiplayer-breach.png`);
    `-PcheckOnly=breach` on its server run does that step alone in about two minutes, with or without a shader pack.
  - **The opening's sky fill draws through `EffectShaders`.** Through `position_color` a shader pack lit it like a sunlit
    wall (Complementary's `gbuffers_basic`), so the upper half of every opening was a flat white wash under the pack
    ([shaders.md](../shaders.md)).
  - A set piece that frames a window must leave its middle clear: `VibeArt` asks `BreachViewClient.showing(origin)` and
    keeps only the dark rim and the lip.
- **Live entities in the window.** `BreachActorsPayload` sends bounded updates using spawn and appearance data from
  the other mouth. `BreachViewActors` draws detached copies with the vanilla renderers after opaque terrain and before
  translucent terrain. Keep the copies outside the client world's entity list and the rendering inside the stencil.
- **A shot through a breach.** `BreachProjectiles` tests the shot's whole tick segment against both mouths and lets
  cover or a target in front of the opening take the normal hit. Map the crossing point and rotate the full velocity
  between the mouths. The shot resumes its own collision logic from the far mouth on the next tick. `TaczLink`
  maps the round's damage falloff origin and carries TaCZ's runtime-only round fields if it changes dimension.
- **Clients move their own copy of a shot through, the same tick (December 2026).** The server routed shots
  correctly, but each client flies its own copy of every arrow and TaCZ round, and the server's word
  (`ProjectileTimeService.throughBreach`'s warped `TemporalProjectilePayload`) arrives a tick or more later, several
  on a hosted world. Until then the copy flew on past the entrance, as if it had missed, then jumped to the exit
  (Trello: "Guns / other projectiles not going through vibe breaches properly"). Each mouth's `BreachViewPayload`
  now carries a `route` (none for a Glimpse or a scene's window, this world, or another world), and
  `client/BreachShotsClient` screens each client projectile's step in `EntityTickEvent.Pre` against the mouths
  `BreachViewClient.shotRoute` shows: same plane, same cover test, and the same `VibeGeometry.route` the server's
  `BreachProjectiles` uses, so both put the shot in the same place, at the same speed and heading. A shot leaving for
  another world is discarded on the client. When the server's warped payload arrives, `ClientProjectileTime` leaves a
  copy that already went through alone if it lies on the server's line (`BreachShotsClient.agrees`), or it would be
  pulled back by the packet's delay. Tests: `clientsAreToldToRouteShotsWhereTheServerDoes`, plus the real-flight
  `realShotsFlyThroughABreachAndHitWhatIsBeyondIt` and `aRealGunFiresThroughABreachAtWhatIsBeyondIt`. The `-Pbreaches`
  preview fires a second arrow that lives only on the client, which only the client's routing can take through.
- **Photographs:** `tools/vibe-preview.init.gradle` (`uitest/VibePreview`) shoots every core move, active skill, class
  ability, Through the Seam, Overflow, the awakening, the frequency wheel and the view through a breach into a built
  garden into `build/vibe-preview/screenshots/`. It skips the Last Day and stages every scene on one strip of forced
  overworld chunks; breaches are sealed in the mod's own dimensions, so a preview left in the city casts nothing.
  Run with `-Pbreaches` for the focused Fabulous preview of terrain, entities and tilted/floor openings, or with
  `-Pkit[=names]` for a frame a tick of one cast (see "The vibration language").
- **Tap or hold on a key with a free follow-up.** Breach's `followUp` only records the press (`VibeBreaches.PRESSES`,
  holding the `ServerPlayer`, since test players aren't in the player list) and returns true, so the press is free. The
  `release` callback turns a quick let-go into a marker (`mark`); the server tick turns a press still down after `HOLD_TICKS`
  into the normal paid press (`VibeFrequencies.press`, the same path a wheel pick takes, so stamina, cooldown and the
  distance cost apply). A press while a breach is open closes it and marks itself handled, so its release does nothing.
- **Faster with level, then a punch (Trello #262, December 2026).** `VibeGeometry.channelTicks(powerLevel)` (30 at
  Level 1 to 14 at Level 9) and, from `PUNCH_LEVEL` (10), `punchTicks` (8 down to 3). **Pass the Power Level
  (`getPowerLevel`), not `getLevel`:** `getLevel` is the tier (1 to 5), which is why the old curve stopped at 18 ticks;
  `openingABreachNeverGetsSlowerAsAViberLevelsUp` keeps the new curve at or under the old one at every Level. A punched
  gate (`Gate.punch`) is keyed but skips the channel: no beam, no `follow`, no re-aimed exit, and `held` stays false, so
  letting go never collapses it. `begin` sends `VIBE_HIT` on the mouth's plane (flash, ring, chips) and a
  `VIBE_BREACH_SEED` with scale 2, which `VibeArt.seed` draws without the threads from the hands. `lead` moves the near
  mouth ahead of a runner by their pace times the opening time (at most `LEAD_MAX`, 6), if a body fits there. **A
  player's server-side `getDeltaMovement` is not their running** (the client moves them), so the pace is measured from
  their position each tick while the key is down (`Press.was`/`pace`), with `getDeltaMovement` only as the fallback that
  tests set. `open` no longer refuses an angle while there is room round the viber: no floor underfoot falls back to
  the upright mouth, and no room along the look to `nearMouth`'s turned headings. Beam tests run at `PUNCH_LEVEL - 1`;
  the punch's are in `VibeBreachAngleGameTests`; photographs: `-Ppunch` on the Vibe preview.
- **A channelled opening.** A breach begun from the key (`keyed`) takes `VibeGeometry.channelTicks(tier)` to open, its
  near mouth re-aimed from the look every tick (`follow`), and collapses if the key comes up first (`breachRelease`
  gives the stamina back and resets the cooldown). The `VIBE_BREACH_CHANNEL` piece is re-sent every two ticks, bound to
  the viber so it leaves the visible palm, with the progress in its scale and the channel's length in its seed (built
  as a `SetPiecePayload` directly), so the client grows the tear smoothly and the newest copy supersedes the last. A
  mouth that moves needs its chunk tickets remembered (`Gate.tickets`), or close releases the wrong ones. Tests that
  aren't about the channel call `VibeBreaches.hurry` / `aimHold` to keep the old eight-tick opening.
- **A vision is a walking ghost on a leash, with a double left behind.** `vibe/VibeVisions` saves the way home in the
  player's persisted data before anything changes, spawns a `StoryActorEntity` double (`Role.TRAVELER`, `doubleOf`),
  and teleports. Since Trello #278 (December 2026) the watcher is not a spectator: a tester flew through the ground and
  saw caves. They are put in adventure mode (`WATCHING`), invulnerable, standing on ground beside the scene
  (`VibeVisions.stand`: never underground when the scene is outdoors, and it loads that ground first, or the search finds
  no floor and leaves them in the bedrock), and walk; past `LEASH` they are put back at the
  last spot they stood. What spectator gave for free is rebuilt: `mixin/VisionHiddenMixin` hides them from every other
  player (`ServerPlayer.broadcastToPlayer`), `VibeEvents`' ghost guards cancel every use, hit, pickup, blow and target,
  and `MindVoice` drops their proximity voice. **Every gate that asked `isSpectator()` must also ask `VibeVisions.ghost`:**
  a ghost once threw fighting-style strikes at the scene, unseen and untouchable, because the style path only ever
  checked for spectators. `PowerRules.canActHeldInTime` now refuses a ghost (so every style, dodge, combo, Super and
  held power), `FightingStyles.strikeInput` and `EntityCarryService.canPickUp` refuse one, and the client's
  `FightingStyleClient.free` sends nothing while `VibeVisionClient.active`. Shift with any power key leaves (`VibeVisions.press(player, true)`). Logout, death, a power change, a gamemode change by an operator and server stop all end it through
  `VibeService.forget`/`clear`; `login` restores anyone whose save survived a crash, and `orphan` refuses a double that
  loads without its vision. `StoryActorEntity.hurt` swallows every blow before `LivingIncomingDamageEvent`, so the
  double's "tear them back" hook lives in `hurt` itself. Use this for any out-of-body view (astral projection, a
  remote camera).
- **An out-of-body view is placed by looking, never blind (December 2026).** A tester's vision of a villager put them
  inside the ground: the eye was always 9 blocks toward the viber and 5 up, which behind a hill is solid stone.
  `VibeVisions.vantage` keeps that spot when it is open air (head and body block, no fluid, chunk loaded) with a clear
  `ClipContext.Block.VISUAL` line to the target, else tries farther then nearer spots, at its height then higher,
  turning round from the viber's side; then the first open one; then above the heightmap. Any new camera that is put
  somewhere for the player should go through it. Testing: a game-test arena's barrier walls and lid block that line,
  so `VibeVisionGameTests.aVisionNeverPutsTheWatcherInsideTheGround` uses `skyAccess = true` and builds its hill
  inside the walls (and only clears what it built).
- **A village the game's search finds is at height 0 (December 2026).** `findNearestMapStructure` gives a structure's
  start with y 0. A vision of a gift about to wake took that as its place, called it "indoors" (far under the surface),
  and stood the viber in the caves under the village; the breach it left went there too. `VibeVisions.village` stands the
  place on the ground and moves it to the village's bell as the viber arrives. Anything else that takes a spot from
  `VillageIncidents.find` has to load it and do the same before it uses the height. Checked in a real village by the
  `-Pvillage` preview, and by `VibeVisionGameTests.aVillageAboutToBeInTroubleIsSeenFromItsBell...`.
- **Who triggers a vision.** An ally (`Danger.ally`) more than `ALLY_NEAREST` (32) blocks off and under
  `DANGER_HEALTH` (three hearts) always does, unless `VibeVisions.sameFight` (one of `Danger.threats` round the ally
  targets the viber, hit them, or was hit by them in the last ten seconds): a viber fighting beside a friend was pulled
  out of the fight (the user, December 2026: only allies relatively far, about 32 blocks). Village trouble rolls `CHANCE`. The wait between visions is saved in the
  player's persisted data (`VibeVisions.next`/`rest`), so relogging can't reset it. `trigger` skips the wait and the
  roll, for tests, previews and the admin command, then starts the wait like a vision that came by itself: without it,
  the next `CHECK` brought the same vision straight back as the first ended (the friend was still hurt), taking the
  breach it had left (the `-Pcramped` preview caught it; `anAllyInDangerPullsTheViberIntoAVisionAndAHologram` checks).
- **A breach to what a vision showed loads it first (December 2026).** Testers could breach to friends they saw but
  never to villagers: `openToVision` refused with `no_exit` whenever the spot wasn't loaded, and an ally keeps their own
  chunks loaded while a village 150 blocks off unloads as soon as the viber is back in their body. It now goes through
  `VibeFrequencies.prepare` like a far frequency (`get(player, VISION)` is the spot, so `Pending` checks it is still the
  same), and pays when the place has loaded. `select` refuses `VISION` from the wheel, which never offers it.
- **A prompt offers only what the key would do: work it out with the code the key runs (Trello #232, December 2026).**
  A vision always ended with "hold Breach to open a breach to what you saw", but the spot was taken blind (three blocks
  toward the viber from what it showed, dropped to the ground) and the hold looked only three blocks round it, so a
  friend in a cave or a packed room was unreachable (`no_exit`), and a viber back in a nook was refused (`blocked`).
  Now `VibeVisions.afterward` runs when the vision ends, while the place is still loaded: the far mouth is
  `VibeVisions.exit` (`BreachGround.nearest` round that spot, spots with a `VISUAL` line to what was seen first, each
  facing it), and the near side is `VibeBreaches.roomHere`, the same `nearMouth` the hold uses. The closing line is
  `After.BREACH`, `STEP_OUT` (step into the open; the spot is kept) or `ON_FOOT` (no spot kept, bearing given). The
  hold's own refusals say the same (`VibeVisions.noRoom` with the seconds left, `onFoot`), and it tries the saved
  exit (`frequencyExit`) before searching again (`exitNow`). A place not loaded at the end keeps the old guess; the
  hold loads it and searches then. `Spot` keeps `seen` and `beside` for that, and "already there" is measured to
  `seen`. Also: `end` puts back the body's `onGround` (a spectator's is false), or a grounded near mouth never fits.
  Test: `VibeVisionGameTests.aVisionFromACrampedSpotNeverAsksForABreachThatCannotOpen` (a nook, a cave room behind
  rock, with the old search asserted to fail there) and `aVisionWithNowhereToComeOutSaysToGoOnFoot` (over the
  Nether's roof). Admin: `/heroesevolved vibe vision status|trigger`. Any other prompt that names a key ("press X to
  ...") should ask the action's own checks the same way.
- **A vision is heard in two places; the voice stays with the body (December 2026).** `VibeVisions.publish` works out,
  once a tick: `carried` (the viber's voice from the double's eyes to the players within voice range of it, when not
  projecting; each of those players' voices to the viber, at the viber's eye plus their offset from the double, unless
  they are already in earshot of where the viber watches from) and `heardClearly` (per viber, those players).
  `MindVoice.vision` relays `carried` like the hologram (own channel, `vibe_vision` category, closed groups private).
  `MindVoice.seen`, an `EntitySoundPacketEvent` listener at -500 (before the time gate records the delivery), swaps any
  proximity voice delivered to a viber in a vision from someone not in `heardClearly` for the same packet run through
  `VisionVoice` (softened, a faint hall, a slow swell; per speaker and listener codecs, pruned after 30 s idle), and
  skips its own category so the resend isn't caught again. A spectator viber isn't heard by ordinary players, so the
  people in the vision never hear them. Test with `MindVoiceRoutes.voiceDistance` shrunk (reflection from `vibe`), or
  the two places fall within one earshot.
- **Things that remember who placed them.** Vanilla doesn't record a block's placer, so `BlockEvent.EntityPlaceEvent`
  stamps the player's UUID into the block entity's persistent data (`VibeVisions.placed`, `PLACED_BY`) for personal
  blocks only (beds, both halves; chests, barrels, ender chests, furnaces, smokers, shulker boxes). It saves with the
  block entity for free. Pets answer the same question through `OwnableEntity.getOwnerUUID`. A touch vision is Read the
  Vibe with the hand on one (`VibeVisions.touch`, checked first in `VibeSight.read`), within `TOUCH_REACH`, rested
  `TOUCH_REST` apart. Any power that should find a player through their things can ask `placedBy`.
- **Traces that cost nothing until read (December 2026, Trello: "Vibe visions" card's description).** Two memories,
  both written at events that already happen and read only by a viber:
  - **`vibe/Belongings`: an item's first owner** is the `heroesevolved:first_owner` data component (`ModItems.FIRST_OWNER`,
    id and name, persistent and synced, so creative's client-sent stacks keep it). Only unstackable items: a component
    on planks would stop them stacking with anyone else's. Claimed when nobody is on it yet, at crafting, smelting,
    pickup, a container closing and login (`claimAll` walks the inventory). Never changed after: a stolen thing leads
    home.
  - **`vibe/BlockMemory`: what players did to a chunk's blocks** is a chunk attachment (`ModDataAttachments.BLOCK_MEMORY`,
    not saved when empty), at most `CAP` (64) changes for `KEEP` (3 days). `VibeEvents` notes the `BreakEvent` and
    `EntityPlaceEvent` at `LOWEST` (only what nothing cancelled) and a player's `ExplosionEvent.Detonate`. Powers are
    covered for free because they post the same events through `WorldMutationPolicy`. **A break waits for the tick's
    end** (`BlockMemory.broke`, then `settle` on `ServerTickEvent.Post`) and is kept only if the block is gone (air or
    bare fluid): `canEdit` also posts a `BreakEvent` just to ask (a freeze, a shape probe,
    `WorldMutationPolicy.place`; machine stalls, Kill Switch, Beckon, Fast Forward and a frost refresh ask `mayUse` /
    `mayAffect`, which post none), and those were once remembered as "X broke Furnace" for blocks still
    standing. A power that asks now and breaks in a later tick without a second event isn't remembered. A run by one hand, one kind,
    one power within `MERGE_TICKS` in one chunk grows the last entry's box and count instead of adding one, so a Meltdown
    crater is one line per chunk. The power is `VibeSight.powerBehind`: the hand's last use within 10 ticks, or 300
    for a change out of reach. Reads scan only the chunks under the touch radius (`near`).
  - **Who is a hand: `Belongings.person`.** Not a spectator, and a `FakePlayer` only if it stands in the level as a
    player: game tests' players are fake players added to the level, while other mods' quarries and deployers never
    are. Excluding every `FakePlayer` made every test player invisible to both memories.
  - Plain Read the Vibe replays the changes after blows and uses (`VibeSight.read`, chat line per change, action bar if
    nothing else happened). **Shift** (`c.modifierHeld()`) follows: `VibeVisions.touch(player, true)` tries a pet or
    personal block, then `Belongings.heldOfAnother`, then the newest change by another player, and falls back to the
    scene. A block's echo reuses `VIBE_ECHO` with a **negative seed** (`VibeSight.blockSeed`: `-(state id + 1)`), scale =
    kind: `VibeEchoes` skips those, `VibeArt.blockEcho` draws outline, real block (`Canvas.block`, SOLID pass) and the
    shatter or seat. No new `Piece`, so nothing else's enum numbering moves.
  - Admin: `/heroesevolved vibe history status|clear [pos]`, `vibe owner [targets]`. Tests:
    `VibeVisionGameTests.holdingAnotherPlayersSwordAndShiftReadingGivesAVisionOfThem`,
    `blocksRememberWhoChangedThemAndAReadShowsIt` (a real `gameMode.destroyBlock`, and a `canEdit` probe that is not kept), `aChunkRemembersOnlyItsNewestChanges`.
    Photographs: `-Ptraces` on the Vibe preview (`BlockMemory.stage` writes changes by someone who isn't there).
- **Seeing the future is a hook where the event is prepared.** `VillageIncidents.requestAt` calls
  `VibeVisions.foresee`, so a village loading for an incident counts as trouble before it starts. A new kind of
  incident is foreseen for free.
- **A hologram for people who can't see the spectator.** Spectators aren't sent to other players, so
  `VibeHologramPayload` carries the position and look every other tick to players within 64 blocks, and
  `client/effects/VibeHologramClient` draws the player model with the skin from the client's player list: translucent
  and blue-tinted, a charged-creeper `energySwirl` sheen over it, and an offset ghost copy. Simple Voice Chat won't let
  ordinary players hear a spectator, so `MindVoice.hologram` relays their microphone as a locational sound from the
  hologram (`VibeVisions.voices`, published from the server tick), with its own "Vibe Hologram" category.
- **A screen effect as a post chain.** `assets/heroesevolved/shaders/post/vibe_vision.json` chains vanilla's `box_blur`
  and `color_convolve` programs; `client/effects/VibeVisionClient` loads it with `GameRenderer.loadEffect`, animates the
  blur with `PostChain.setUniform("Radius", ...)` and shuts it down only if it is still the current effect (spectating
  a creeper replaces it). Know the chain by its name, not by the object you loaded: a copy loaded again by anything else was
  never taken off. Time it by the client's own ticks: by the world's clock, a vision left under `/tick freeze` stayed blue and
  blurred for good. `vibe-vision-preview -Pclose` checks every way a vision ends. Washes, edges, scan lines and stutters are drawn over the HUD in `RenderGuiEvent.Post`, so a
  preview that wants them must leave the GUI on.
- **Ghosts of real creatures, not stick figures.** Read the Vibe's echoes (`client/effects/VibeEchoes`) draw each body
  with its own model: the `VIBE_ECHO` piece carries the entity type's registry id in its seed (and the living entity's
  id, for a player's skin), the client makes a stand-in per type (`type.create`, or a `RemotePlayer`), poses it and
  renders the model alone (no layers) with `entityTranslucent` plus an `eyes` glow, then the live creature's gear
  (`Likeness`, restoring the shared model's arm poses after), through
  `SetPieceClient.running(piece)`. Don't mark things with `PrivateGlow` outlines in Vibe: a white silhouette seen
  through bodies reads as a stick figure; a `VIBE_HIT` ripple bound to the body says the same.
- **A held beam that pays as it goes.** The held Vibe Blast (`VibeService.stream`) starts a `StaminaDrain` with the
  table's `drain` and ends on the key's `release`, a second press, or an empty bar. Its pulses leave on a due tick
  (`nextPulse`), not by its age, so a first tick that lands late never skips one; each lands after its flight
  (`flying`, `VibeGeometry.pulseTicks`), and it clears the target's `invulnerableTime` before each hit, or a mob
  ignores every other hit 6 ticks apart.
- **A mass drop driven by hand.** Rift Fall (`vibe/RiftFall`) moves every swallowed body itself along a fixed fall line
  (`teleportTo` plus a `ClientboundTeleportEntityPacket` each tick, because a mob's position otherwise reaches clients
  every few ticks), so it lands the same for NoAI test mobs and players, adds no vanilla fall damage, and puts anyone
  still falling down where they'd land if the caster leaves (`forget`). Anything a breach can't take (`fits`) is
  slammed in place.
- **A breach window must write its depth with the depth test on.** Chunk layers' `clearRenderState` turns depth testing
  off, and OpenGL writes no depth while it is off, so `BreachViewClient` re-enables it before putting the opening's
  depth back. Without that, block entities (beds, chests) and translucent blocks behind a breach showed through it.
  Put it back a hair behind the plane (`DEPTH_BACK`, toward the far side), not in it: the iris's rim is drawn in the
  plane, and two surfaces at one depth z-fight, which flickered as jagged shards round the edge.
- **Photographs:** `tools/vibe-vision-preview.init.gradle` (`uitest/VibeVisionPreview`, flag
  `heroes.preview.vibevision`; `-Pcramped` jumps to the vision from a nook, from age 1000, and keeps chat on screen
  for its last line). A player just released from the bunker has a darkness effect for a few seconds: clear
  effects before the first shot. Tests: `py -3 tools/test.py vibe grid` runs only the Vibe (and grid) tests.

## Three actives in place of three passives (December 2026)

Backscatter, Wayfarer and Deep Read are the Rank III rewards of Breach Guard, Breach and Read the Vibe (the recipe is
[kit-design.md](../kit-design.md), "More actives"); the code that asks `SkillTreeService.has` for them is unchanged,
since `RankPerks` answered it (the rework has since folded all three into the moves themselves). Branch 1 had no passive that only made one move bigger (World Frequency changes two and
carries Rift Beast), so Wayfarer, which only adds to crossing a Breach, was the closest fit. Deep Read also widens
Co-Vibe, which is the same read shared. Their slots hold three actives, each its own class reading `VibeGeometry`'s
`KICK_*`, `DOOR_*` and `TUNE_*`, all routed through `VibeSkills.action` (`canUse`, `followUp`, `activate`) and forgotten
and ticked from `VibeService.forget`/`clear`/`tick`:

- **`vibe/Kickback`** (Concussion): the aim is fixed at the press; after `GATHER_PALM` the kit's heavy wave
  (`VibeService.shortWave`, one strike list) runs `KICK_REACH` from the palm and `VibeGeometry.recoil` throws the viber
  the other way with `StyleOps.push` and `StyleMotion.cushion`. The free air kick is the follow-up; a press during the
  gather is swallowed. Pieces `VIBE_KICKBACK` (struck air, rings hung along the throw, a thread to the body that stops
  short of the eyes) and `VIBE_FLARE` for the second kick.
- **`vibe/WrongDoor`** (Breaching): holds a foe (re-anchored every tick it strays) for `DOOR_HOLD`; the free second
  press drops it out where you look (`aimedExit`: on a floor, in front of a wall, or falling from the air, lifted up to
  two blocks until the body fits), otherwise `away` throws it `DOOR_AWAY` from the viber on the ground. Mobs move with
  `teleportTo` plus a `ClientboundTeleportEntityPacket`, players with `teleportTo(level, ..., Set.of(), ...)`. Bosses
  and anything in stopped time are only desynced. Pieces `VIBE_DOOR` (outline first, then the rim with a clear middle
  and three bands that climb from three lobes to six as the hold runs out) and `VIBE_DOOR_OUT` (it supersedes the hold).
- **`vibe/SameWavelength`** (Dimensional Sight): two foes, the aimed one and the nearest within `TUNE_SPAN`, marked for
  `TUNE_TICKS`. Vibe's own `LivingDamageEvent.Post` hook (`events/VibeEvents`) calls `struck`, which queues the shared
  half to land on `pulseTicks` as the `VIBE_TUNED_PULSE` ring arrives; a static `sharing` flag keeps a shared blow (and
  the pluck) from being shared back. The pluck lands on `PLUCK_TICKS`, Reverb's pose break. `VIBE_TUNED` is re-sent
  every second (scale 1 draws the plan, 2 carries on) with the second foe's id in the seed; `VIBE_TUNED_PLUCK` scale 1
  is the pluck, 0 the string going slack.
- Tests: `VibeActivesGameTests`. Game-test players are not ticked, so Kickback's throw is checked on
  `getDeltaMovement` and Wrong Door's exit on the pillager's position the tick the second press lands.
