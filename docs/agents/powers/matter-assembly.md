# Matter Assembly: notes for agents

Five pieces, ten machines, and the leased blocks that bridges and walls are made of (`assembly/`, `client/ClientWorks`, and four art classes
beginning `Assembly`). What the player sees: [matter-assembly.md](../../matter-assembly.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## The rework of December 29, 2026 (read this first)

The power was made again on 2.0's kit: one rule (**put a piece down touching another, and they lock, and become a machine**), five keys pressed
six ways, a fighting style (it never had one), hidden techniques and a compass tree. The design and its reasons are
[matter-assembly-rework.md](../../matter-assembly-rework.md). Action and node ids were kept, so **Plate is `matter_assembly_barricade`, Blade
`matter_assembly_shard_lance`, Spring `matter_assembly_cage`, Wheel `matter_assembly_causeway`, Eye `matter_assembly_cathedral`** and
Kaleidoscope is still `matter_assembly_faultline`, in every table and config. It is still an **old world power**
([1.0-powers.md](../1.0-powers.md)): `newpower/Remade` lists it, and it climbs to Level 20 with three branches (Architecture, Ballistics,
Refuge). Matter, the leases, paced building and every land rule stayed.

| What | Where |
| --- | --- |
| **The rule:** which two make what | `assembly/MachineKind.of` (ten rows, and never any more), `BitKind` |
| Where a piece would go if the key were let go of now, and what it'd make | `Fit`: **one question, asked by the ghost and by the server** |
| Everything standing: putting down, locking, hitting, taking apart | `Work` (one of them), `Works` (all of them) |
| What a piece does by itself, and what a machine does | `Loose`, `Machines` (`tick` notices somebody, `go` sets it off, `land` is the blow) |
| The five moves by press | `AssemblyMoves.press` to `Works`, `Shards` (blades), `Throws` (springs), `Wheels`, `AssemblySight` (eyes) |
| How a thing with a wheel goes: a step, a drop, up a wall | `Rolls` |
| What's made of blocks | `Builds` (paced jobs), `Bridges` (stairs, bridge, hut, cradle, Skywalk, doors), `AssemblyTerrain` (the leases) |
| Matter, and the overcharge | `Matter` (what everything calls), `Chips` (its `Reserve`), `BigMachine` |
| The tree and its actives | `AssemblySkills`, `Kaleidoscope`, `FelledSpan`, `RoundTrip`, `Breakaway`, `Ballista` |
| Hidden techniques, the lift, two friends | `AssemblyHidden`, `Lift`, `AssemblyPartners` (Wind-Up with Superspeed, Nobody Touched It with Invisibility) |
| The style, the Ultimates | `ToolboxStyle`, `AssemblyUltimates` |
| What a client knows | `WorkPayload` to `client/ClientWorks` (what's standing); the chips go with every other `Reserve`, to `client/ClientReserves` |
| Drawing | `setpiece/AssemblyShapes` (the parts, and nothing else draws one), `AssemblyWorks` (what's standing, chips, the Big Machine), `AssemblyActs` (what happens once), `AssemblyBuilds` (bridges, Ballista, Ultimates), `AssemblyArt` (blades in the air, bounces, Matter coming home, the combos) |
| The body | `AssemblyMotion` (waist, hips, head), `client/AssemblyPoses` (arms) |
| Tree page, admin | `gui/AssemblyCompass`, `AssemblyAdmin` (row "Machines"), `AssemblyCommands` |
| Pictures | `tools/new-powers-preview.init.gradle -Ppower=matter_assembly`, scenes in `uitest/AssemblyScenes` |
| Tests | `MatterAssemblyKeysGameTests` (every press), `MatterAssemblyMachinesGameTests` (the ten, the lift, what's hidden), `MatterAssemblyGameTests` (Matter, land rules, leases), `MatterAssemblyActivesGameTests` |

- **The ghost can't be wrong, because it's the same question.** `Fit.look` says where, facing what, locking with what. The server sends the
  answer to the one holding the key (`Works.ghost`), and then does exactly that. The design had the client guess; it doesn't know what a
  claim allows.
- **Only plates are blocks.** The other four, and every machine, are a `Work` with a place and a box, and a drawing. Nothing trips over them,
  a hit finds them by ray (`Works.hand`), and a machine that moves costs one line of `WorkPayload` a few ticks apart, which the client smooths.
- **A machine of plate-and-something takes the plate's blocks away** when it locks, and it's a `Work` from then on. `built` in `Fit` is the
  other way about: a piece on a bridge takes the bridge for its plate, and the bridge stays.
- **`Work.base()` is worked out, never stored.** It crept a little every time a machine that rolls was turned.
- **Going off is one method.** `Machines.go(w, who, yaw, byHand)` is a foot on it, a hand, Round Trip going past, a friend, or the machine next door
  (One Thing Leads to Another), so the capstone's a loop over the nearest. `LEAVE` keeps whoever it's just thrown from setting it off again.
- **A third piece is `twice`.** The second blow comes `TWICE` ticks after, through the same `land`.
- **The Shutter asks what a wall asks.** It only slides if the shot would've gone past it to somebody on its side.
- **A lift, or anything that's stood on, moves whoever's on it itself.** `Lift` puts its riders at the plate's height and tells each player so.
  It used to throw them off the top, over a wall one block thick: step off gently (.24 a tick) and cushion the landing. On the rider's own
  screen the plate lags behind their feet by a few ticks, so `ClientWorks.Shown.at` keeps a moving lift under whoever's on it.
- **Blocks only through `Builds`.** `ConstructBlock` takes itself away if `AssemblyTerrain` doesn't own its cell, so `TemporaryBlocks` can't
  place one (the awakening's room tried). `Builds.emergency` is the way for anything free or sudden.
- **What a plate stood in comes back.** A plate can go where there's grass or snow; the lease keeps the state (`Cell.was`) and puts it back.
- **It must be ticked by its own service, and stop when it's switched off.** `MatterAssemblyService.valid` is asked by every job, `Work` and shard.

### Drawing it

- **One shape, five users.** The hammer in the fist, the one in the Big Machine, the Grand Design's and the Chopper's blade are the same calls into
  `AssemblyShapes`, with a frame of another size. Anything new is made of those, or it looks like another power's.
- **A part's drawn three times over:** thin lines (`ghost`) where it's going, folded flat on the way, and opening with a spark where it lands.
  `AssemblyBuilds` and `AssemblyActs.packet` both do it, so a bridge and a spring go up alike.
- **Parts that fly at you must shrink near the camera.** The Big Machine's pieces come to the body, and in first person they filled the view.
  `packet` makes them small within a block or so of the eye.
- **A held piece needs a longer life than the gap between its sendings,** and a check for a newer one (`AssemblyBuilds`' Ballista, `newer`).
  At exactly the same length it wasn't there for a frame, once a second.
- **A thing sent one step a tick** (a blade in the air, the disc) is drawn past the end of its step until the next one comes, and stops the
  moment it's been followed. Otherwise it stutters with the server.
- **Live things need two lines in `SetPieceClient`:** `drawLive`, and `live()` in the quick way out above it. Without the second they're
  only there while something else is.

### How their body moves

Somebody who measures twice. The **hands always have something in them,** or have just put it down, and they never wave at anything. Four
families: the measure (side on, one eye shut, a thumb up at arm's length, and the rest of them waiting), the fit (both hands bring it in, and
it's a hip that pushes it home), the wind (one arm goes round like a handle, with the whole of that shoulder in it) and the step back (one foot
back, hands on hips, and the head goes over to one side: `BodyPose.cock`).

`KINETIC_GATHER`'s body still lives in `AssemblyMotion`, for Telekinesis.

## Patterns that stayed

- **A resource the player can see, that comes home.** Spending is per cell in `Builds`; a cell that fails to place is given back. Cells taken
  apart or run out fly home as one `MATTER_RETURN` piece an owner (`Builds.expired`, flushed once a tick); a cell somebody else breaks is lost.
  Short of it a thing's built part way instead of being refused, and a blade costs none, so the kit never locks.
- **Paced building that matches its drawing.** Placing every cell at once hid the assembly behind real blocks. A job lays a cell or two a tick,
  and `AssemblyGeometry`'s arrivals give the art the same schedule. Tests that count cells wait for it.
- **A trap tested only on dummies can't trap anything.** Kaleidoscope was tested round no-AI pillagers, so nobody saw that a real foe walks out:
  the ring takes half a second to land, and `AssemblyTerrain.available` never fills a cell where a body stands. Now the foe is held in the
  middle till the last mirror's in (never a boss), and a blade that strikes the ring is caught and rattles on a fixed path
  (`AssemblyGeometry.rattle`). Test a trap with a foe that moves, and with the weapon it's for.
- **The old effect kinds draw in the new art.** `MATTER_WEAVE`, `MATTER_SHARD`, `MATTER_COLLAPSE` and `MATTER_SHIELD` (still sent by gifted mobs
  and a few rescues) are forwarded in `client/effects/ConstructPowerEffects`.
- **`assembly/FelledSpan`:** the standing wall is only drawn. Its strip is fixed at the cast (`spanStrike`); the hit lands on `SPAN_LAND`, the
  tick the drawing shows it landing (`spanTilt` is shared), and the cells are laid three ticks later, so a struck body is out of its cell first.
- **`assembly/RoundTrip`:** a server-stepped disc with two sets of who's been hit (out, home), so each foe is cut once a way.
- **`assembly/Breakaway`:** its own `LivingDamageEvent.Pre` subscriber (after armour; Second Foundation, at LOWEST, sees the halved blow). The
  burst is guarded by `spalling`. **Two copies of one bound piece sent in the same tick hide each other** (`SetPieceClient.superseded` works both
  ways), so the plates are only ever sent from `tick`, at most once a tick (`dirty`).
- **Kept in the world, not the save.** Every cell's lease is per dimension: place, owner, when it ends, what was there. Cleanup removes only a
  block that's still ours, unloaded chunks are never loaded for it, and a block with no lease takes itself away, so a rewind can't leave one.
