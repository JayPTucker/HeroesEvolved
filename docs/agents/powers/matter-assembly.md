# Matter Assembly: notes for agents

The engineer (`assembly/`, art in `client/effects/setpiece/AssemblyArt`, shapes in `assembly/AssemblyGeometry`):
amber crystal folded out of thin air into constructs that work for you. Reworked 26 November 2026 to stop
overlapping Geokinesis (rock torn from the ground) and Invisibility (force walls, bridges, bubbles). What the player
sees: [matter-assembly.md](../../matter-assembly.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## The kit, and the IDs it kept

| Action / node ID (kept) | Now | Notes |
| --- | --- | --- |
| `matter_assembly_barricade` | **Panel** | 3x2 pane where you aim, mid-air allowed; steep look = 3x3 floor at foot level ahead (`AssemblyGeometry.floor`); three kept, a fourth recycles the oldest |
| `matter_assembly_shard_lance` | **Shard Lance** | Formed at the hand; ricochets twice off your own cells (+25% a bounce), x1.5 on airborne foes |
| `matter_assembly_causeway` | **Skywalk** | Unchanged; plates spend Matter and return it as they crumble |
| `matter_assembly_cage` | **Launch Pad** | A zone, not blocks: throws friends along, foes up (airborne 40 ticks); two kept; 4 Matter |
| `matter_assembly_cathedral` | **Sentinel Engine** | Turrets prefer airborne foes; their Shards ricochet too |
| `matter_assembly_faultline` | **Kaleidoscope** | Mechanic `kaleidoscope`; `canonical()` maps both names. A roofless mirror ring round a foe held in the middle until it closes; the owner's Shards striking it are caught and rattle `KALEIDO_RATTLE` (3) bounces round the inner faces (`AssemblyGeometry.rattle`), then strike the foe |
| `matter_assembly_bank_shot` | Bank Shot | Now +2 bounces and +35% a bounce (ricochets are core) |

## How the body moves (December 5, 2026, on the shared rig)

- **`assembly/AssemblyMotion`** bends all 9 gestures it shows: a builder judging weight and balance, with the hands and
  the knees. A build squats to frame the shape (`FRAMING`: folded over the knees, hips back, head up on it), rises with
  it as it goes up, and checks it (`CHECKING`: one foot back, the shoulders turned a little, the head tipped to sight
  along it). Form, Plant and Raise squat and rise; Flick turns the shoulder in after the flat hand; Call leans out
  after the hand and comes upright as the Matter comes home; Stride balances on air, the weight easing side to side.
  The arms stay in `PowerArmPoses` and `FirstPersonArmGeometry` on `AssemblyMotion`'s numbers; they leave the legs
  alone, so the `Beats` set `stand`.
- **Borrowed poses:** `MATTER_RAISE` (it was the shared `ARMS_RAISED`, now removed: Phoenix has `FIRE_RISE`).
  `STYLE_HAMMER` went with the finishers in December 2026 (power combos replaced them).
- **The awakening is `MATTER_AWAKEN`** (it was the shared `TWO_HANDS`, which the flight rescue still uses): squatting
  lower to frame a shape the hands can't yet hold, the head tipping as it judges it, until `AssemblyMotion.AWAKENED`
  (50, which the `Spec` reads); then it rises with the shape and checks it, the main hand left out. The release shows
  the same held gesture again, which keeps its age.
- **`MATTER_RAISE` crossed the hands over the face** at the top with the low-arm side-swing sign; overhead the right
  arm swings out with a negative `z` (the animation skill's references/shapes.md).

## Reusable patterns

- **A resource the player can see, that comes home.** `assembly/Matter` holds a pool per assembler (keeping the
  `ServerPlayer`), synced by `MatterStatePayload` to the owner and trackers on change and every five seconds, eased
  one fragment at a time on the client (`ClientMatterState`) and drawn live as an orbit (`AssemblyArt.drawLive`,
  called from `SetPieceClient`). Spending is per cell in `build(...)`; a cell that fails to place is given back.
  Cells taken apart (`collapse`) or expired (`AssemblyTerrain.tick` calls `MatterAssemblyService.expired`, flushed
  once a tick) fly home as one `MATTER_RETURN` piece per owner; a cell someone else breaks is lost. Short of the
  resource, a construct builds partially instead of refusing, and Shard Lance costs none, so the kit never locks
  (Hydrokinesis's "thin from the air" rule).
- **Paced building that matches its drawing.** The server used to place every cell at once, which hid the assembly
  animation behind real blocks. Panels and Kaleidoscopes are now `Job.paced(delay, rate)`: the cast only checks that
  something can start (Matter, one available cell, edit rights), then cells land one or two a tick.
  `AssemblyGeometry.panelArrival(i)` / `kaleidoArrival(i)` give the same schedule to `AssemblyArt`, so each cell's
  fragments arrive and its seam flashes exactly as the block appears. Tests that count cells wait for the schedule.
- **Blueprint, fragments, snap, sheen.** `AssemblyArt.panel` draws the shape's cell outlines first (thin seam lines
  plus a dark soft-pass seam so they read at noon), flies fragments from the visible hand (`AssemblyArt.hand`, camera
  space in first person) along arcs with a hot tail, flares each cell's twelve edges as it lands, then wipes a sheen
  band across the finished pane. Reuse `edges`, `fragment` and `flight` for anything else that assembles.
- **One short piece per projectile step.** A Shard sends `MATTER_SHARD` (4 ticks) each server step: the crystal
  crosses the step in the first tick and its tail fades over the rest, so it never draws twice and never lags the
  server. Ricochets send `MATTER_BOUNCE` with the face normal as target. This replaced per-tick particles.
- **A zone instead of blocks for something you walk over.** A Launch Pad would be a one-block step nobody can walk
  onto, so it is a server zone (`AssemblyGeometry.padZone`) drawn as a held piece (`MATTER_PAD`, re-sent every ten
  ticks with 2/2 fades). Throws use `setDeltaMovement` + `hurtMarked` (reaches players), a per-entity re-arm, and a
  fall cushion for friends in `LivingFallEvent`.
- **Look like your idea, not someone else's.** Assembled matter had vanilla smooth stone's texture and read as
  Geokinesis. `tools/GenerateAssemblyTextures.java` paints clear amber glass (bright rim, highlight streak, corner
  glints; the first try, a diagonal lattice, read as wooden crates); the model uses `render_type` translucent and
  the block skips faces between its own cells (`skipRendering`), so a construct reads as one piece of crystal.

- **A trap tested only on dummies can't trap anything (December 2026).** Kaleidoscope was tested and photographed
  round no-AI pillagers, so nobody saw that a real foe walks out of it: the ring lands over half a second, and
  `AssemblyTerrain.available` never places a cell where a body stands, so a moving foe left a gap and stepped
  through it. It also shielded the foe from the very Shards it was for: a Shard fired from the side struck the
  outside of the mirrors and bounced back out (the space inside is one block, so nothing could rattle in it anyway).
  Now the foe is held in the middle from the cast until the last mirror lands (`MatterAssemblyService.hold`; never a
  boss), and a Shard that strikes the owner's ring is caught and rattles on a fixed path (`AssemblyGeometry.rattle`,
  one ricochet a tick, drawn with the ordinary `MATTER_SHARD`/`MATTER_BOUNCE` pieces) before `strike` lands it. Test
  a trap with a foe that moves (the game test shoves it off-centre mid-close) and with the weapon it is for.
- **The old effect kinds draw in the new art.** `MATTER_WEAVE`, `MATTER_SHARD`, `MATTER_COLLAPSE` and `MATTER_SHIELD`
  (still sent by gifted mobs, the awakening rescues and the ward) are forwarded in `client/effects/ConstructPowerEffects`
  to `MATTER_RISE`, `MATTER_SHARD` with a `MATTER_BOUNCE` where it lands, `MATTER_BOUNCE`, and `MATTER_PANEL` with a
  flash on its face. `MatterAssemblyService` itself no longer sends them: the awakening, Pressure Valve and Second
  Foundation send `MATTER_RISE`/`MATTER_BOUNCE` pieces directly.

## Three actives in place of three passives (December 2026)

Buttressed Corners, Recall Angle and Clean Exit are the Rank III rewards of Panel, Shard Lance and Folded Shelter (the
recipe is [kit-design.md](../kit-design.md), "More actives"; the spec is `tools/rank-rewards/matter_assembly.json`). The
code still asks `has(p, "buttress")` and the rest, which `SkillTreeService.has` now answers from the move's uses. Recall
Angle steers every Shard (Scattershot's, turrets', Unstable Lattice's), not only Shard Lance's: earned by Shard Lance
because that is the move that throws Shards on purpose. Their slots hold three actives, each its own class reading
`AssemblyGeometry`'s `SPAN_*`, `DISC_*` and `BRACE_*`, routed through `MatterAssemblyService.canUse`/`activate`/`followUp`
(the tree builder in `SkillCatalog` now passes `followUp`), and ticked, forgotten and dismantled from it:

- **`assembly/FelledSpan`** (Architecture): the standing wall is drawn only (`MATTER_SPAN`), never real blocks. Its
  strip is fixed at the cast (`spanStrike`); the hit lands on `SPAN_LAND`, the tick `AssemblyArt.span` shows it
  landing (`spanTilt` is shared), and the cells are laid at `FelledSpan.LAY`, three ticks later, so a struck body
  that is thrown is out of its cell first (a cell still filled sends its Matter home). The drawing's fallen boxes are
  `spanCell` rotated about the far foot of the base, which lands exactly on `spanFallen`.
- **`assembly/RoundTrip`** (Ballistics): a server-stepped disc, sent each tick as `MATTER_DISC` like a Shard's step.
  Two identity hit sets (out, home) so each foe is cut once a way; `Signatures.hit` resets i-frames so both land.
  `DISC_LIFE` brings it home as Matter if it is never caught.
- **`assembly/Breakaway`** (Refuge): its own `LivingDamageEvent.Pre` subscriber (after armour; Second Foundation, at
  LOWEST, sees the halved blow). The spall hit is guarded by a `spalling` flag. **Two copies of one bound piece sent
  in the same tick hide each other** (`SetPieceClient.superseded` lets an equal-start copy replace another once it is
  two ticks old, both ways), so the brace is only ever sent from `tick`, at most once a tick (`dirty`), and a recast on
  the same body sends no stop piece.

## Previewing

`tools/assembly-preview.init.gradle` (`uitest/AssemblyPreview`, flag `heroes.preview.assembly`) photographs 25
shots and passes or fails honestly. Lessons it paid for, also in [previews.md](../previews.md):

- `TempestCamera.fix(at, lookAt)` gives a side view; third-person back hides anything you aim at behind the head.
- A `Difficulty.PEACEFUL` world deletes every zombie and pillager the shots need; use EASY with mob spawning off.
- `mc.options.hideGui` also hides the first-person hands; cancel `RenderGuiEvent.Pre` for a clean HUD instead.
- Zombies burn at noon; use a husk. The first frames after loading can show an unrendered sky; shoot later.

## Admin

`/heroesevolved matter status|fill|set <amount>|clear [targets]` (`assembly/AssemblyCommands`).
