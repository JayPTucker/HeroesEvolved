# Hydrokinesis: notes for agents

The kit and its art (`hydro/`, `WaterArt`, `HydroArt`). Its melee style, waterbending (`hydro/HydroCombat`), runs on the shared engine in [fighting-styles.md](../fighting-styles.md). What the player sees: [hydrokinesis.md](../../hydrokinesis.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## The rework of December 26, 2026 (read this first)

The power was made again on 2.0's kit: one rule (one body of water that is always somewhere: every move starts from it and leaves it
somewhere, and called home it hits everyone in between), six presses a move, hidden techniques and a compass tree. The design and its
reasons are [hydrokinesis-rework.md](../../hydrokinesis-rework.md). It is still an **old world power** ([1.0-powers.md](../1.0-powers.md)):
`newpower/Remade` lists it, `NewPowers.is` says no to it, and it climbs to Level 20 with three branches.

| What | Where |
| --- | --- |
| Where the water is, its size, who has hold of it | `hydro/Waters` (no move keeps its own copy): `take`, `from`, `set`, `lie`, `home`, `freeze`, `size` |
| High Tide and low tide | `hydro/Tides`, a `Reserve` filled by hits on the way home |
| The five moves by press | `hydro/HydroMoves.press` to `Whips`, `Homeward` (with `Riding`), `Swells`, `Arms`, `Whirls` |
| Skills on a key, Water Skin, Spirit Water | `hydro/HydroNodes`; `Undertows` (Undertow, Knot, the wet way, lightning in it); `Leviathan`; `HydroUltimates` |
| Hidden techniques | `hydro/Fishing`, `hydro/Doors` |
| On the client | one `WaterPayload` each time the water changes, kept by `client/ClientWaters`, which runs the same clock |
| Drawing | `setpiece/WaterShapes` (the glassy body: mound, rope, wave, wall, whirl, splash), `WaterArt` (each shape of the body, and what hits), `HydroArt` (Leviathan, geysers, Supers, the awakening), `client/HydroPoses` with `hydro/HydroMotion` |
| Tree page | `gui/HydroCompass` |
| Anyone who isn't a player | `gifted/MobTide` (their whip leaves it lying; 35 ticks later it is called home) |
| Admin | `hydro/HydroAdmin`, the row "tides" |
| Pictures | `tools/new-powers-preview.init.gradle -Ppower=hydrokinesis`, scenes in `uitest/HydroScenes` |
| Tests | `hydro/HydroMovesGameTests`, `HydroCombatGameTests`, `HydroTreeGameTests`, `gifted/RemadeMovesGameTests` |

- **A thing with a place is one object with a worker.** `Waters.Body` knows its shape and which running cast has hold of it
  (`HydroMoves.Flow`). Taking it for a new move ends the old one, and a `Flow`'s `settle` says where it is left, however it ended. A
  second list of "where the water is" in a move once left two puddles.
- **A path worked out once, sent once.** The way home (`HydroGeometry.road`) is found when it is called and goes in the payload; the
  dark strip, the wave and the server's sweep all run along it by `HydroGeometry.front`, so the warning is exactly where it hits.
- **It is always drawn, or it reads as gone.** The first water is told to clients the moment it exists (`Waters.own`), not at the
  first move: before that a new hydrokinetic had a bare waist until they threw it.
- **A reach that hangs on the scenery makes tests and photographs lie.** Dry ground shrinks the water, and with it every reach. The
  preview hides a pool under the turf and the tests pour a bucket first (`HydroFixtures.cow`).
- **Water breaks two ways.** On the ground it is a crown with a ring; on a body in the air it is a burst (`WaterShapes.burst`). A
  crown hanging at chest height looked like a hat.
- **`StyleHits.blink(player, to)` is the whole teleport.** Calling `teleportTo` first and then `blink` with the place they left put
  them straight back, and only a test with a real connection showed it: a `FakePlayer`'s teleport does nothing.
- **What it borrows is a payload keyed by entity id,** so a mob's water is drawn by the same code as a player's.

## What still holds from before

- **Where an element can't live.** `ability/service/Elements` is the one rule: `dried` (an ultra-warm dimension, where the water is a
  dog's size and boils if left lying for `HydroGeometry.BOILS`) and `doused` (rain on fire). It makes them weaker and refuses
  nothing. A new environmental weakness (cold for fire, a vacuum for sound) is one more case.
- **A carried item that refills a resource is spent only when it is needed.** `Waters.pour` empties a bucket or a water bottle only
  when the water is down to a dog, never as a top-up, gives the empty container back and spends nothing in creative. In the
  Nether it isn't spent at all, since it would boil.
- **A status other powers read.** Soaked is a real `MobEffect` (`hydro/Soaked`, `ModItems.SOAKED`) so it syncs and shows an
  icon. Lightning hits it harder, fire turns to steam on it, Ice Daggers freeze it. Make cross-power hooks statuses, not
  private maps.
- **Held moves tick on the server tick, not the player tick,** and keep their `ServerPlayer`, so they run the same for game-test
  players, which the level never ticks.
- **Show nothing for someone who no longer has the power.** `HydroService.powerChanged` drops the water when the power, or the
  borrowed copy of it, goes.
