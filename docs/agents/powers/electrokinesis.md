# Electrokinesis: notes for agents

Current as a player power (`electro/`, `ElectroArt`). The lightning fighting style is in [fighting-styles.md](../fighting-styles.md). What the player sees: [electrokinesis.md](../../electrokinesis.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

**A rework is being built** (December 24, 2026): [electrokinesis-rework.md](../../electrokinesis-rework.md). It belongs to the old world only ([1.0-powers.md](../../1.0-powers.md)).

## The lightning language (December 10, 2026 rework)

Every effect in the kit is drawn as real lightning behaves, and the server lands every hit on the drawing's clock (the
Matter Assembly bar: show the plan, then the build). Action and node IDs did not change; no balance number did.

- **The sequence** (`ElectroArt.bolt`): a *stepped leader* (`leader`: thin, dim, advancing a node at a time behind a
  bright tip, `branches` splitting off the nodes it has passed) reaches its mark over `leaderTicks`; the *return
  stroke* lights the whole channel at once, white at the core, its branches lit for that one flash; `restrikes`
  re-strikes follow `ElectroGeometry.RESTRIKE_GAP` apart, each dimmer, a little off the channel (`channel(seed + 7919 i)`
  lerped 30%) and never branched; then an indigo afterglow with sparks. `channel(start, end, seed, wander)` is the one
  path: the same seed is the same path, so leader, stroke, re-strikes and glow all run it. A leader that finds nothing
  (`miss`) dies into `twigs`. Real lightning does this (stepped leader, return stroke, dart leaders, forked lightning
  when a dart leader takes a new path), and it is what makes a bolt read as lightning rather than a glowing line.
- **The server keeps the schedule.** Chain Lightning is a `Bolt` job in `ElectroService.BOLTS`: the release sends
  `ELECTRO_BOLT` (hand to mark, bound to the caster; the seed's lowest bit marks a miss) and the hit lands in `tickBolt` on
  `ElectroGeometry.LEADER_TICKS` (2); each hop is chosen as the last body is shocked, drawn as `ELECTRO_HOP` (a dart
  leader, `HOP_GAP` ticks) and shocked when it lands (`hopLands(i)`). Block hits and orb priming wait the same two
  ticks. Tests that fired a bolt and asserted on the same tick now wait `LEADER_TICKS + 1`
  (`ElectroService.boltInFlight` tells them the leader is out).
- **Every hit answers** from the one hit path: `ElectroService.shock` sends `ELECTRO_CONTACT` bound to the struck body
  (origin its centre, target a unit step back toward the caster, scale its width): `contact` draws a white flash just
  off the near face, a jagged star of rays on that plane with a crackling ring behind, and chips flying off. It replaced
  the `ELECTRIC_SPARK` particles.
- **Live Current is a tether:** `streamPulse` drops its body only past `TETHER_HOLD` (dot .55), `range + 2` or no
  sight, and `ELECTRO_CURRENT`'s seed is the body's entity id (−1 for none) so the art bends the channel after it
  between pulses.
- **Ball Lightning is slung sidearm** and is a *knot* (`knot`: short channels skinning an unseen ball, re-struck every
  tick, round a white heart; never a sphere). The orb stays in the hand for `ElectroGeometry.SLING` (6) ticks
  (`tickOrb` moves it with `handPosition` and sends the first `ELECTRO_ORB` as it leaves, along the look of that
  moment); `ELECTRO_DRAW` with scale 2 or more draws the knot riding the arm's sweep (`slingHand`, the same curve as
  the arms in both views). An orb that lashed nobody (`Orb.lashed`) and ran out of range or life flies home over
  `ORB_HOME` ticks (`ELECTRO_RETURN`, bound to the caster) and gives `ORB_HOME_CHARGE` back.
- **Thunderstrike's warning is the leader coming down** (`warning`: a stepped leader from 16 blocks up over
  `STRIKE_DELAY − 1`, `streamers` reaching up from the floor, `scorch` darkening), and its bolt is the return stroke
  racing *upward* from the ground (`strike`: lit in under a tick, three re-strikes, `pulse` on the floor). No ring.
- **Ride the Lightning leaves her facade where she left:** the first `ELECTRO_RIDE` segment is bound to the rider, and
  `client/effects/ElectricalAfterimages` draws its charged likeness for the segments it finds bound (12-tick fade).
- **Storm Surge gathers from the ground:** `ELECTRO_FIELD` is `leader`s rising from round her feet to her hands as the
  charge builds, over a growing `scorch`; the release is `pulse` (channels, no ring).
- **New pieces go at the end** of `styles/Piece` (`ELECTRO_BOLT`, `ELECTRO_CONTACT`, `ELECTRO_RETURN`, `ELECTRO_HOP`) and
  the protocol was bumped (`VersionMismatch.NETWORK` 206). `corona`, `ring`, `fork` and `braid` stay for the Ultimates'
  and combos' art; the kit itself draws knots and crawl.
- **Checked before any photo:** the first-person sling rolled 40° swung the fist out of the view at the middle of the
  sweep (`tools/first-person-aim.py` showed the fist OFF); 15° keeps it in. The call's hand raised with pitch −130
  pointed the arm *down* (more negative than −90 is down, not up); −15 puts the fist at the top of the view.
- **A piece that starts from the viewer's hand must check the hand is still near where it began** (`nearHand`,
  `STALE` = 2.5 blocks). The preview's Ball Lightning shots showed a 170-block laser from the hand: three Live Current
  pieces from the scene before were still alive (the preview's server ran a few ticks behind the client's release),
  each re-binding its start to the hand after the teleport and running back to its old end. A tether whose hand has
  gone draws nothing (the live stream re-sends from the new hand every two ticks); a bolt already in the air stays
  where it was fired from. The same guard covers an Arc Step mid-bolt.
- **A telegraph is drawn for the player on the ground, not the camera in the sky:** the first warning leader
  (width .07, alpha .6) and 1.6-block streamers were dots in a side photograph from eye height. The stepped leader of
  any telegraph is drawn at nearly the stroke's width (`leader` at `.85 × width`, alpha .8), its streamers 2.3 blocks,
  and the chain's leader the same: a plan the player cannot see is no plan.
- **Flashes at the hands are flashes at the camera in first person:** Thunderclap's meet glow (1.25 blocks of white at
  the palms) whited the clapper's own view out. `clap` scales it to .3 when the owner is the local first-person player.

## How her body moves (December 10, 2026, on the shared rig; first on December 4)

- **`electro/ElectroMotion`** bends all 22 of its gestures from three named silhouettes: `EASY` (the weight sat back
  on one hip, the main shoulder a little back), `LOADED` (the unhurried lean back, `torso(-10, -28, -7).hips(1.4, -.8)`,
  the hand behind the hip), `SNAPPED` (shapes.md's strike, `torso(11, 32, 5)`) and `OFF` (settled back on the hip with
  the shoulders still a little through), plus a loose boxer's `GUARD`. An electrokinetic is playful and showing off,
  and every strong move is lean back → snap → off-centre with a shake-out (`shaken(...)`: a short `Beats.wave` on turn
  and tilt that dies in four ticks, as if the current is still in her). Dodges are pulled along by the bolt. Four
  families: sparks (jab, cross, clap, slam onto the fist, step, Flashback, the two-finger flick), the bolt from the hand
  (draw, cast, the tether, Arc Lance, calling the strike with two fingers, the orb slung sidearm, the rod to the
  ground), current through the body (coil from the floor, release, overcharge, the palm on a conductor, riding the bolt,
  the awakening) and metal on a line (Counterweight, Winchline). The December 10 rework deepened the lean back (it was a
  few degrees), made the draw pull the hand behind the hip, turned the cupped orb into a sidearm sling (`COCKED`,
  `SLUNG` = `ElectroGeometry.SLING`), the call into two fingers whipped down, the stream into a lean back on the
  tether, and the slam into shapes.md's fist on the ground (fold 62).
- **Her fighting style's turns moved onto the rig:** `FightingStylePoseRenderer` keeps only `ELECTRO_STEP`'s lean
  along the line of travel; the jab and cross twist, the clap's lean, the slam's drop and the Flashback's lean back are
  `ElectroMotion`'s now (both at once would double them). The arms stay in `PowerArmPoses.lightningStyle`; the rig's
  `stand` plants the legs over the ones the style sets.
- **Timings come from the server:** the draw loads over `ElectroService.TAP_TICKS` (`DRAWN`); Thunderstrike's hand is
  up by `RAISED` and snaps down at the foe on `ElectroGeometry.STRIKE_DELAY` (`CALLED`), when the bolt lands; the rod
  is driven at the ground between `DRIVE` and `DRIVEN`; the cast's arm starts early (`move(age, -.8F, ARRIVED, SNAP)`)
  and the bolt's return stroke lands on `ElectroGeometry.LEADER_TICKS` as it arrives; the orb leaves the hand on
  `SLUNG` (`ElectroGeometry.SLING`).
- **Her awakening is `ELECTRO_AWAKEN`** (it was the shared `ARMS_WIDE`, and the release the shared `ARMS_RAISED`):
  hunched round her fists, jittering harder until `ElectroMotion.AWAKENED` (50, the intro's charge), then thrown up
  in a V at the sky on her toes and held. The intro's release shows the same held gesture.
- **Arc Lance** (`ELECTRO_LANCE`, a class skill in `skills/SkillActionService`) was missing from `pose-audit.py`'s
  lists, so it had no "before" strip; the audit now reads each `case "<power>" ->` there.
- **Read wrong, caught by the lint before any photo:** Ride the Lightning's arms swept back to `xRot` 1.35 rose up
  behind her back once the body leaned 30° into the bolt (`behind`); they now stop at 0.95. Grounding Touch's palm,
  tipped up to pitch −120, left a sliver of arm at the edge; it now stops at −102, and the other hand goes below the
  view. The awakening's hands thrown up out of the top of the view left a 1% speck of each arm in the bottom corners
  (the lint ignored specks under 3% then; it now flags any that last two ticks); they now go out under the bottom
  edge and apart, as Cryokinesis's do.

## How it sounds (December 2026)

Every Electrokinesis sound is made by `tools/generate-electro-audio.py` from physical models of electricity (how,
and what failed before, is in [audio.md](../audio.md), "Reusable patterns from Electrokinesis's sounds"). The move code
plays the power's own events, `ModSounds.ELECTRO_*`, never a vanilla stand-in:

| Event | Plays for | Replaced |
| --- | --- | --- |
| `electro.zap` | jabs, forks, orb sparks, a stream's far end, Flash, Ground Out, small Ultimate hits | `lightning_bolt.impact` at pitch 1.6 to 2.0, `firecharge.use`, `beacon.power_select` |
| `electro.bolt` | Thunderstrike, the slam and clap, Ride the Lightning, decoy bursts, Grid Lightning, combos | `lightning_bolt.impact` near pitch 1 |
| `electro.thunder` | an overcharged clap or Thunderstrike, Storm Surge, the Ultimates, Thousand Thunders | `lightning_bolt.thunder`, `trident.thunder` |
| `electro.power_up` | Overcharge, Storm Surge, Thunderstrike's warning, Ground Out, combo wind-ups, the Blackout's wind-up | `beacon.activate`, `beacon.power_select`, `respawn_anchor.charge` |
| `electro.power_down` | ending a stream or a surge, burning out, Kill Switch, the Blackout | `beacon.deactivate`, `conduit.deactivate` |
| `electro.arc` | Live Current, relays, the surge's held hum, Winchline, the siphon, Overload's jolts, Short Circuit's crawl | `guardian.attack`, `respawn_anchor.charge`, `beacon.activate` |
| `electro.fry` | a backfire, Short Circuit, jamming a gun, Kill Switch | `redstone_torch.burnout`, `fire.extinguish`, `lightning_bolt.impact` |

Vanilla stays where it is the real thing: copper bulbs toggling, chains, the trident's pull, the heartbeat, the far
weather thunder that `thunder()` layers under a called-down strike (a vanilla recording that reaches 128 blocks).

- **Keep our files' pitch between about 0.85 and 1.15.** The old calls pitched vanilla lightning to 2.0, which is what
  made them sound like toys; the new files have the right pitch already, and their variants give the variety.

## Current runs through metal (Trello #233, December 2026)

The card asked for every Electrokinesis ability to "surge through iron, copper, etc like how normal electricity would".
`electro/Conduction` does it for all of them at once, through two shared hooks, not per move:

- **Every hit on a body** goes through `ElectroService.shock` (about 56 callers: strikes, combos, Chain Lightning's
  leaps, Live Current, orbs, Storm Surge, Ride the Lightning, Static Touch). It calls `Conduction.fromHit`, which asks
  `Conduction.touching(body)` (the body's box, or its minecart's, inflated 0.12 against real block shapes) and surges
  from there. **Every end on a block** (Chain Lightning with no target, Live Current held on a block every 10 ticks,
  Ball Lightning's burst, Thunderstrike's landing) calls `Conduction.intoBlock`, which also takes metal within 1.5
  blocks of the impact. A new electro move gets surging for free if it hits through `shock`; if it ends on a block,
  add one `intoBlock` beside its `energize`.
- **What conducts is one question,** `Conduction.conductive`: the block tag `#heroesevolved:conductive` (vanilla metal,
  rails, bars, chains, cauldrons, plus optional `#c:storage_blocks/<metal>` for other mods) or any block named copper.
  Remote Hand, Circuit Thread (`ExpansionSkills.conductorNetwork`, which now delegates), Counterweight and `magnetic`
  ask it; there used to be two hand-written lists that disagreed.
- **The server keeps the drawing's schedule.** `ElectroGeometry.surgeArrives(depth)` (3 blocks a tick, after a 3-tick
  crawl into the entry) is both when each `ELECTRO_THREAD` link is drawn (its delay) and when the pending shock lands
  (`Conduction.tick`). Damage is `ElectroGeometry.surgeDamage`. Tests check the far body is not hurt before the crawl
  arrives and is after.
- **No storms of recursion.** A shock a surge delivers runs with `surging > 0`, so it never surges again (otherwise two
  foes on one floor shock each other forever). Each body is surged at most every `SURGE_GAP` ticks, a held stream
  surges at most that often per caster (`STREAM`), and a surge reaches at most `SURGE_MOST_HITS` bodies, nearest first.
- Friends are spared by asking `ElectroService.hostile` (the one ally question), the caster and the body that took the
  original hit are excluded. Tests: `electro/ConductionGameTests`.

## Current runs through water (Trello #272, December 2026)

The user's answer: water conducts like metal, about 24 blocks, foes only, "but I take a jolt if I am in the water,
too". It rides the same two hooks (`fromHit`, `intoBlock`) and the same schedule, damage, gap and recursion guard as
metal; only the network and the drawing differ.

- **Water is searched as a set, not a tree.** `Conduction.water(level, start)` is a breadth-first search over
  `Conduction.wet` blocks (any water fluid state: source, flowing, waterlogged, bubble column) within
  `ElectroGeometry.WATER_REACH` (24) of the entry, capped at `WATER_MOST_BLOCKS` (30,000: a full sea hemisphere of
  that radius), in fastutil `LongOpenHashSet`/`LongArrayFIFOQueue` so an ocean costs about a millisecond. A body is
  reached by its straight distance from the entry (`surgeArrives(distance)`), not the path: water is a volume.
- **A body is in the water** when its box overlaps a water block below that block's fluid height
  (`Conduction.inWater`). **Mobs standing on a water block's top are not in it**: a test or preview must spawn them
  at the pond's floor (the preview first put pillagers at the grass height and nothing conducted).
- **One surge per caster per pool.** `WET` remembers the last water each caster electrified for `SURGE_GAP` ticks, so
  Chain Lightning leaping between five foes in one pond searches it once.
- **The caster is a body in the water like any other** (`Pending.self`): it is looked for explicitly too, because
  test players and other mods' fake players are not in the level's entity lists. Their share is `JOLT_SHARE` (half),
  and it lands through **`ElectroService.jolt`, the one way an electrokinetic's own current comes back through
  water**: casting wet (`backfireIfWet` in `ElectroService` and `ElectroCombat`), the charge dump and the water surge
  all call it, and it lands at most every `JOLT_GAP` ticks, so a cast in a pond doesn't hurt twice. It uses the
  magic damage source (`backfire`): lightning damage would feed the caster.
- **Thunderstrike's old 8-block water splash is gone;** `intoBlock` takes water within 1.5 blocks of the impact, so a
  strike on a pond now uses the shared surge. Never keep a move's private water check beside it, or water foes are
  hit twice.
- **The drawing:** `Piece.ELECTRO_WATER` (`ElectroArt.waterRun`) is a crawler skimming the surface from the entry to
  each body, its bright front reaching them `scale` ticks after it starts (sent with delay `SURGE_CRAWL`, scale
  `arrives - SURGE_CRAWL`), then an `ELECTRO_ARC` up into the body on its tick and an `ELECTRO_PULSE` where the
  current went in. Water keeps no burn, so it leaves nothing behind. Photographed by the electro preview's
  `-PelectroWater` scene (`electro-18-water-*`).

## Reusable patterns from the Electrokinesis rework

Electrokinesis (`electro/`, art in `client/effects/setpiece/ElectroArt`) is current: Charge,
Chain Lightning / Live Current, Ball Lightning, Thunderstrike, Ride the Lightning, Storm Surge, Blackout and seven
skills, each with its own arm pose and set piece (November 2026). What the player sees is in
[docs/electrokinesis.md](../../../docs/electrokinesis.md).

- **One art class, a handful of primitives.** Every piece is drawn by `ElectroArt` from the lightning language above
  (`channel`, `leader`, `branches`, `bolt`, `contact`, `knot`, `streamers`), `crawl` (a ground-hugging channel, light
  and burn), `pulse` (crawlers racing out over the floor) and `scorch`, all through `stroke`'s three layers; `fork`,
  `ring` (crackling arcs, below), `corona` and `braid` remain for the Ultimates and the combos.
- **No clean circles (Trello #218, December 2026).** The old `ring` was `Canvas.ring`'s smooth band and `pulse` a
  bright hoop over a dark band with fingers arched under it like a lampshade; players called them low quality and
  lame. `ring` now breaks the circle into a few arcs (about one per 0.85 blocks of length) that wander off it by up to
  `min(0.22 r, 0.035 + 0.05 r)`, with gaps, re-struck every two ticks, with a spur now and then; every caller (warnings,
  coronas, hit rings, Static Screen, Overcharge) changed with it, and a telegraph still reads as its radius. `pulse` has
  no ring at all: `crawl` channels (a damped zig-zag walk, hugging the floor, two or three twigs) run out to the front,
  flickering, with arcs leaping off their tips and the same paths burnt dark in the soft pass. `scorch` lost its dark
  disc for kinked, branching rays. Never draw `c.ring`/`c.disc` in this kit again.
- **A glow on the floor is cut square.** `c.glow` is a camera-facing sprite, so one centred at ground height is clipped
  by the ground into a hard-edged half square (it showed under Grounding Strike and filled a first-person Arc Step).
  Lift each floor glow by its own radius, as `pulse`'s tip glows and Grounding Strike's flare are. Palette: `10172D` shadow, `3D52B8` indigo, `5588FF` blue, `84D5FF` ion,
  `EAF5FF` core. New moves are new arrangements of these, not new primitives (Arc Lance's straight beam, Circuit
  Thread's lit block edges and Arc Lattice's sagging wire are the exceptions, and they still use the palette).
- **Effects leave the palm the player sees.** `ElectroArt.hand(c, owner, reach)` uses `ElectroGeometry.hand` in third
  person and a camera-space point in first person, so a bolt starts at the visible hand in both. Bind the piece to the
  caster (`show(..., player)`) for this to work.
- **Every move has its own pose,** in third (`PowerArmPoses`) and first person (`FirstPersonArmGeometry.electro` and
  `skills`): draw, cast, stream, call, coil, release, ride (arms flung back), cup (the sidearm sling), lance (braced,
  straight arm), touch (palm on metal), overcharge (fists clenched at the sides), ground (palm driven down) and point.
- **Held constructs are re-sent short pieces.** Ground Sink's rod, Arc Lattice's anchors and wires go out every ten
  ticks as 12-tick pieces that fade in and out over two (`fade(t, ticks, 2, 2)`), so copies hand over seamlessly. The
  sink's stored charge rides in the piece's `scale` (1 + charge / 16) and brightens the rod's tip.
- **Thin a beam that passes the camera.** Arc Lance dims itself where it runs close by the camera (the front view looks
  straight down it) but not for the caster's own first-person view, where the hand is always beside the camera.
- **Telegraphs share their timing.** `ElectroGeometry.STRIKE_DELAY` and `SURGE_TICKS` drive both the server's delay and
  the warning ring's build, so the marker always fills exactly as the bolt lands.
- **A seed the art reads goes through `ElectroGeometry.seeded`, never `show`'s last argument (a delay).** The rework
  passed a miss flag, a hop's number, `now % 997` and Live Current's tethered body id as `show(..., delay)`: the client
  waits up to 200 ticks for a delay, so every hit's contact flash came up to ten seconds late and the tether never
  followed its body. A player saw it as Live Current vanishing the moment it locked onto a mob and coming back seconds
  later (every stream piece waited the body's id in ticks). The bolt's miss is now the seed's lowest bit (`ElectroArt`,
  `ELECTRO_BOLT`). To check anything that comes and goes over a few ticks, film it a frame per tick:
  `-PelectroChain` shoots a tapped Chain Lightning (side, then first person) and a held Live Current swung from open air
  onto a foe, at foes that can be hurt, as `chain-side-NN`, `chain-fp-NN` and `chain-hold-NN` (NN = ticks since the
  press); lay them out on one contact sheet to read them.
- **A surge only works blocks the caster may change.** `Conduction.surge` and `ElectroService.energize` ask
  `WorldMutationPolicy.mayAffect` (no `BreakEvent`: a toggle is not a break) for each bulb or rod before working it, since
  metal can run from open ground into a claim. `ElectroService.forget` drops the caster's shocks still crawling
  (`Conduction.forget`), and `Conduction.tick` lands nothing for an owner who is removed or disconnected.

## Charge boosts any other ability (December 2026, Trello #282)

Past 50 Charge, the next ability that is not Electrokinesis's own drinks all of it, with the *element*, so an Echo of
Electro counts as Electro's own. `AbilityUseService` **arms** the boost (`ChargeBoost.arm`) before the press is priced
and cast, **spends** the Charge (`ChargeBoost.spend`) once `activate` succeeds, and **disarms** it on every refusal after
arming. It once ran only after `activate`: the cast that drank the Charge got none of it (its reach, its instant hits),
and the next casts within two seconds got it free. The boost is `1 + charge / 200` (+25% at 50, +50% at 100) on the
hits the caster lands for `ChargeBoost.WINDOW` (40 ticks: long enough for a thrown or delayed hit to arrive) and on
`Amplification.reach`, the one place powers ask how far they reach. It is that cast's alone: the next ability press
(`arm` clears the last boost first), a fighting-style strike or dodge (`FightingStyles.strikeInput`/`dodge`) or a plain
swing (`AttackEntityEvent`) ends it (`ChargeBoost.end`). Electrokinesis's own moves are left out because they already
spend Charge their own way (Charged reach, Overcharged extras). The user's rule: **the show's electrokinetic is never named** in code, docs or
text for this power; it is "an electrokinetic".

## The Charge field and meter (December 2026)

The user asked for stored Charge to be seen on the body (a charged creeper's field, subtler, in Electro's palette) and
read on the HUD. Before it, Charge showed only as two straight `ELECTRO_AURA` forks re-sent every second from the
server, which stuck out of the body whatever its pose and streaked across the first-person view.

- **Synced, not sent as pieces.** `ElectroService` keeps each Charge's `ServerPlayer` and sends `ChargeStatePayload`
  (entity, charge, flags; charge -1 forgets) from `syncCharges()`, the first thing its server tick does, to the owner
  and everyone tracking them, whenever the value changed or a refusal waits; `tracking()` answers `StartTracking` with
  the current value or -1, so a body that walked out of sight never keeps a stale field. `client/ClientCharge` eases
  `shown` toward it and keeps a trailing value and "since spend / refusal / full / surge" counters (Matter's pattern).
  The thresholds live in `ElectroGeometry` (`MAX_CHARGE`, `CHARGED`, `CHARGE_HOLD_TICKS`, `CHARGE_DECAY`,
  `chargeShare`), which the server, the field and the meter all read. `ELECTRO_AURA` is no longer sent.
- **The field is a render layer of shells** (`client/ElectroChargeField`, after `SuperchargeField`): `PlayerModel`s
  baked with `CubeDeformation` 0.6 (just outside hat and jacket), 1.2 over armour (per part: head, chest, feet slots)
  and 0.32 for first-person arms. Each part `copyFrom`s the posed part, so the rig's bends and `FightingStylePoseRenderer`'s
  turns carry it. Two `energySwirl` passes of `electro_field.png` (36 short jagged leaders in a 128 tile from
  `GenerateElectroTextures.field()`, about 17% lit) drift on out-of-step sine offsets, never one diagonal. Brightness
  is the vertex colour: about 0.07 at 20 Charge, 0.15 at half, 0.34 pulsing at full, a flicker re-struck every other
  tick, and a flare for 14 ticks after a gain of 20 or more, all times `EffectShaders.lift()` (a pack lights the shell
  like a mob, and in daylight it washed out).
- **Arcs are worked out from the posed parts, each frame.** `Arcs.body` takes each part's matrix
  (`translateAndRotate`) and walks a short path round its box's sides (`around`), arching off the shell, or sparks off
  the fingertips, or leaps palm to palm bowed "ahead" of the body; 2 to 4 staggered slots, each re-struck every two
  ticks. Strokes are camera-facing strips in `RenderType.lightning()` (stays full-bright under a pack), the camera at
  the origin of the entity pose space.
- **First person needs its own widths and its own shell.** A hand is 0.3 to 0.8 blocks from the eye: the body's arc
  widths made pale bands across the view, and the body's 0.6 shell (and the armour shell, though vanilla draws no
  armour on that arm) swelled into a ghost beside the arm. `stroke(..., near)` caps the half-width per block from the
  eye (`FIRST_PERSON_CRAWL`, `FIRST_PERSON_LEAP`), and the hand shell is 0.32. Under a shader pack the hand shell is
  not drawn at all: the pack's hand pass turned its lines into holes through the arm; the arcs still draw. Gesture arms get it from
  `FirstPersonArmEvents.renderArm`; vanilla's empty hand through `Hands` (`RenderArmEvent` at LOWEST, cancel, redraw,
  field on top, as `RadiationHandGlow`). The hands' tips are remembered per frame for the arc between them.
- **The meter is a ring in the top-left row with every power's readouts** (`gui/ChargeMeter.gauges`; the row gives
  OVERCHARGED, its widest label, room of its own). It shows for whoever can use Charge, an empath carrying
  Electrokinesis too (`PowerResources.Resource.CHARGE`, see [mimicry.md](mimicry.md), "Resource rings"), and the
  Charge's upkeep (`ElectroEvents.onPlayerTick`) asks the same; a copy let go drains it. It was first put beside the stamina bar; the
  user wants every power's ring at the top left with the others. Like them it shows only while it has something to
  say (any Charge, or a spend or refusal still showing). `Gauge.ghost` shows the trail of what was spent, a notch at
  50, CHARGE / CHARGED / OVERCHARGED, `Gauge.decorate` draws a burst ring and rim sparks at full, and `Gauge.nudge`
  shakes it with a red number when `ElectroService.refuseCharge(player)` was called. **Nothing in the kit refuses for lack of Charge yet:** a move that
  needs Charge must call `refuseCharge` where it refuses.
- **Operators:** `/heroesevolved charge status|fill|set <amount>|clear|refuse [targets]` (`electro/ElectroCommands`).
- **Checks:** `ElectroGameTests` (`electro.charge`, `electro.charge_command`), the multiplayer check's
  `-PcheckOnly=charge` step for the payload, and `tools/charge-preview.init.gradle` (`uitest/ChargeAuraPreview`, flag
  `heroes.preview.charge`, `-Ptag=` names the shots): side, front, slam and coil poses, first person and cupped palms at
  20, 55 and 100, dusk, then every meter state, into `build/charge-preview/screenshots/`.

## Reusable patterns from absorbing Technopathy (November 2026)

Technopathy was retired and its best ideas became six Electrokinesis nodes (`electro/ElectroMachines`): Remote Hand,
Kill Switch, Dead Trigger, Return to Sender, Counterweight and Winchline. They replaced the tree's six flat stat nodes
and kept their positional IDs (`electrokinesis_0_0`, `_0_2`, `_1_0`, `_1_2`, `_2_0`, `_2_2`), so saved builds still
match; Electrokinesis is now on `SkillTreeService.bonus`'s no-stat list.

- **Retiring a power is one table.** `ability/registry/RetiredPowers` maps a removed power to its successor (Technopathy
  to Electrokinesis; Precognition to none). Every loader of a saved power id asks it: a player's power
  (`PowerOwnershipEvents.retired` gives the successor when it is unclaimed, else a random unclaimed power, keeping
  awake, Evolved and Power Level), a gifted mob's `Gift.read`, Sylar's watch list (`SylarData.load`) and Mimicry's
  `Imprint` codec (`RetiredPowers.CODEC`). Removing enum constants that go over the network (`Piece`, `Kind`) means a
  protocol bump in `ModPayloads`. Shared colour lists (`MimicColors`) are indexed on both sides from code, so dropping
  an entry needs no migration.
- **Extra meanings on an existing key, not new keys.** Shift + press first runs the action's `deactivate`; when that
  returns false (nothing to stop) the normal activation runs with `modifierHeld`. Chain Lightning records Shift at press
  (`Hold.off`) for the tap's release; Ride the Lightning reads it in `activate` and tries Counterweight first. Both still
  pay their own cost and cooldown.
- **A ground move settles every step.** Ride the Lightning stepped level from where you stood, so off a ledge or
  mid-jump it ended in the air (Trello, November 2026). `ElectroService.settle` sweeps each half-block step down to the
  floor within `ElectroGeometry.RIDE_DROP` (then closes the last quarter block by bisection with `SpeedService.safe`) and
  ends the ride at a deeper drop. Copy it for any dash that should stay on the ground.
- **Work a device the way a hand would.** `ElectroMachines.permitted` is build rights (adventure mode works nothing,
  unlike a bare hand) plus the shared question `WorldMutationPolicy.mayUse` (height, border, `mayInteract`, and the
  `RightClickBlock` claim mods cancel). It was a copy of `mayUse` until December 2026; ask `mayUse`, never post a
  second click of your own. Kill Switch asks only `mayBuild`, because `GridDisruption.stall` already asks `mayUse`:
  one click per Kill Switch. It never posts a `BreakEvent`, which the old Technopathy did through
  `WorldMutationPolicy.canEdit` (that records echoes and mirrors snapshots). Doors are worked from their lower half,
  both halves are checked, and nothing closes on a living body.
- **Is this gun jammed: one question.** `weapons/Jamming.jammed` reads a real `MobEffect` (`ModItems.JAMMED`), so it
  syncs to the jammed player's own client. `TaczLink` cancels `GunShootEvent`, `GunFireEvent` and `GunReloadEvent` on
  **both** sides (a player's shot starts on their client); TaCZ then reports `FORGE_EVENT_CANCEL`. The Company guard's
  `GunGoal` stops while jammed, so his melee takes over.
- **A screen that returns shots needs the swept step.** `ElectroMachines.screenCatch` tests each projectile's whole
  step against every live Static Screen (`SkillActionService.screens`) in `EntityTickEvent.Pre`, `ProjectileImpactEvent`
  and `TaczLink`'s pre-hurt hook. Check the step to the screen's edge with a plain block clip: TaCZ's
  `bulletObstructed` also counts entities on the path and refused clean catches. A turned round is remembered so it is
  not caught twice, and its new course goes to clients with `TemporalProjectilePayload` (as `SylarProjectiles` does).
- **Game-test arenas are walled.** `rewind_empty` is 12 x 6 x 12 inside a barrier. A test round started outside it is
  rightly refused by the cover check; stage shots inside. Drive catch functions directly (as the Vibe and Quake tests
  do) rather than waiting for a bare TaCZ round to tick.

## Three actives in place of three passives (December 2026)

Live Wire, Insulated Roots and Closed Circuit are the Rank III rewards of Circuit Thread, Ground Sink and Arc Lattice
(the recipe is [kit-design.md](../kit-design.md), "More actives"; `ExpansionSkills` still asks `has(p, id)` for them,
which `RankPerks` now answers). Their slots hold three new actives, each its own class in `electro/` reading
`ElectroGeometry`'s `POLE_*`, `BREAKER_*`, `JET_*` and `DIVE_*`. `electro/ElectroActives` routes them:
`ExpansionSkills.canUse`/`activate` hand it the three mechanics, and the second press comes through an
`electrokinesis` branch in `SkillCatalog.Node.action()`'s follow-up chain (Electrokinesis had none before). Each class
is forgotten from `ElectroService.forget` and clears on `ServerStoppingEvent`; runs keep their `ServerPlayer`.

- **`electro/OppositesAttract`** (Conductor): the first press charges the foe you aim at (`ELECTRO_POLE`, re-sent every
  `POLE_RESEND` ticks while it waits; scale 1 or 2 is the sign, +2 the sending that lands it, 5 a block); a free second
  press within `POLE_WINDOW` charges another foe or a block, and both are pulled to fixed goals over `POLE_PULL` ticks.
  The pull moves a mob with `move(MoverType.SELF, (goal - pos) / ticksLeft)` each tick (a no-AI mob ignores velocity,
  and the self-correcting share lands it on the meeting tick whatever collides); a player gets the same step as motion
  with `hurtMarked`. A boss's goal is null: it holds, and the other's goal is moved to it. `ELECTRO_ATTRACT` is
  bound to the first body with the second's id as its seed (0: a block), and flashes on `POLE_PULL`.
- **`electro/CircuitBreaker`** (Groundkeeper): a closed breaker grounds the first hostile blow on you or an ally
  (`Allies.allied`) within `BREAKER_REACH` in `LivingIncomingDamageEvent` (HIGH; never `BYPASSES_INVULNERABILITY`),
  discards a projectile that carried it, turns twice its damage into Charge and `shock`s the attacker back if
  `ElectroService.visible`. The attacker's own damage event from that shock is skipped (`attacker == owner`).
  `ELECTRO_TRIP` is bound to the owner so it supersedes `ELECTRO_BREAKER` at once.
- **`electro/BlueJet`** (Storm Geometry): up with `SpeedService.sweptFrom` (refused under `JET_LEAST` of room), Slow
  Falling for `JET_WINDOW`; the free dive fixes its landing at the press (a wall's hit steps out along the face normal
  and settles down), holds you still for `DIVE_TICKS` while `ELECTRO_DIVE`'s leader steps down, then teleports you and
  lands the strike (`shock`, `Signatures.fling`, `Conduction.intoBlock`). Its own fall cushion map answers
  `LivingFallEvent` as Counterweight's does, but the first landing spends it, so a cliff jumped off just after the jet
  still hurts.
- **Tests:** `ElectroActivesGameTests` (one per move). Its fake player overrides both `teleportTo`s with `absMoveTo`
  (a fake connection drops teleports) and gets an `EmbeddedChannel`; foes stay within about 6 blocks, inside the arena's
  barrier. `ElectroService.flashLight` is package-private now so the three can light the room as other strikes do.
