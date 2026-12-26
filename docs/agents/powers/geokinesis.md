# Geokinesis: notes for agents

The kit and its art (`phasing/`, `PitArt`, `EarthArt`, `DensityArt`, `QuakeArt`). Its melee style, Tiger and Crane (`phasing/EarthStyle`), runs on the shared engine in [fighting-styles.md](../fighting-styles.md). What the player sees: [geokinesis.md](../../geokinesis.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## The rework of December 26, 2026 (read this first)

The power was made again on 2.0's kit, and Quake was folded into it: one rule (every stone lifted leaves a hole of its own shape, and
shutting the hole hurts whoever is in it), six presses a move, hidden techniques and a compass tree. The design and its reasons are
[geokinesis-rework.md](../../geokinesis-rework.md). Its registry id is still `phasing` and its action and node ids were kept. It is still an
**old world power** ([1.0-powers.md](../1.0-powers.md)): `newpower/Remade` lists it, `NewPowers.is` says no to it, and it climbs to Level 20
with three branches (Boulder, Mountain, Fault).

| What | Where |
| --- | --- |
| Every hole: how it is dug, who falls in, how it shuts | `phasing/Pits` (no move digs for itself: it hands its cells to `Pits.open`) |
| The blocks that came out, moving as one piece | `phasing/Slab` (a stone, a boulder, a mountain's disc); `Rocks` for those in the air |
| How many holes are allowed, Broken Ground | `phasing/Plates`, a `Reserve` that only counts |
| The five moves by press | `phasing/GeoMoves.press` to `Lifts`, `Stamps`, `Columns`, `Shackles`, `Mountains` |
| Skills on a key, and what the tree does as a hole opens, takes or shuts | `phasing/GeoNodes`, `DensitySkills`, `Epicenter`, `BurrowingFang`, `MountainArmor`, `DensityUltimates` |
| Hidden techniques | `phasing/GeoHidden` |
| Held, planted, in the ground | `DensityService`: one hold (`Embedded`) for a hole, a shackle, a lid and Broken Ground's price |
| Numbers | `GeoGeometry` (the rework's), `EarthGeometry` (what rock is and where it comes from) |
| On the client | `PitPayload` when a hole changes, kept by `client/ClientPits` |
| Drawing | `setpiece/PitArt` (holes and their jade line), `EarthArt`, `QuakeArt` (cracks and grit); the bodies are `phasing/GeoMotion` and `QuakeMotion`, the arms `client/PowerArmPoses` |
| Tree page | `gui/GeoCompass` |
| Admin | `phasing/GeoAdmin` |
| Pictures | `tools/new-powers-preview.init.gradle -Ppower=phasing`, scenes in `uitest/GeoScenes` |
| Tests | `phasing/GeoHolesGameTests`, `GeoTreeGameTests` |

- **A hole is really dug only where it may be.** `TemporaryBlocks.hollow` takes the blocks where the owner may change every one of them
  and nobody built there, and puts them back after a crash or an unload. Anywhere else the hole is only drawn, and works the same: the
  body is let down by the shackle's own hold. So a protected claim, a boss's room and a test arena all play alike.
- **What came up knows where it came from.** `Rocks.Rock.home` is the hole, so Homesick, Cork and Rolling Stone are each a few
  lines. A list of "stones" and a list of "holes" joined by position lost each other the first time a stone was thrown.
- **Look for the ground under a hole before you use it.** A body in a dug hole stands lower than the floor: ask
  `DensityService.surfaceOf(entity)`, never `position()`.

### Quake, folded in

Quake's id is retired (`ability/registry/RetiredPowers`): a saved Quake is a Geokinesis at the same Level with its points back, even
beside a geokinetic who already has it, as a share (`RetiredPowers.joins`). Epicenter, Fault Line and Earthquake are in the Fault branch;
Strain, Resonate, Quake Blast and the palms are gone. Its mob moves (`ground_pound`, `fault_line`), Sylar's fault, the meteor's brace, its lock
answers and its three combos are Geokinesis's. Jawbreaker is for two geokinetics, the one combo of a power with itself, so
`PowerCombos.match` takes them in the order it is given.

What its code taught, for the next power that needs it (the classes are in git, as of `28ee36e1`, in `quake/`):

- **One place decides what a wave does to things.** One `disrupt(owner, entity, push)` for every blast, beam and shell: a bullet turns to
  dust, an explosive goes off where it is, any other shot turns back. Don't copy the cases into each move.
- **Fast things need a forward-looking check.** A bullet crosses several blocks a tick: test where it is *and* where it will be next tick,
  with a wider reach for bullets. `TaczLink.explosive` reads a round's private explosion settings by reflection.
- **A disarm that never loses an item** keeps the real stack in a map and on the mob's saved data, and flies a never-saved
  `Display.ItemDisplay`. A real `ItemEntity` was rejected: hoppers take it whatever its pickup delay.

## What still holds from before

### Earth as a resource

- **Footing is a block tag.** `heroesevolved:earth` (and `earth_heavy`, `earth_metal`) decide what can be bent;
  `EarthGeometry.footing(body, metal)` and `earthUnder(level, at, metal)` are the one question. A modpack adds its own
  stone by adding to the tag.
- **Never let the resource lock the kit.** With no earth underfoot, Rock Strike still throws a pebble at 60% for a
  little more stamina (`Rocks`), as Hydrokinesis pulls water "thin from the air". Moves that act where
  you aim (pillars, the shackle, the mountain) need earth there and say so.
- **Rock wears the ground's texture.** `Canvas.block` queues a real block (its model and texture) in the SOLID pass,
  drawn after it with `renderSingleBlock`, turned exactly as `Canvas.box` turns (yaw, pitch, roll) so a box call swaps
  for a block call one for one. `EarthArt.Rock` carries the block and its map colour (for spikes and glints that can't
  be blocks); `EarthArt.ground(c, at)` reads the earth under a spot. Every slab, chunk and plate of the earth art goes
  through it, so rock torn from sand is sandstone and from a path is dirt, not a brown box.
- **The material decides the look and, with a skill, the hit.** `EarthGeometry.Material.of(state)` sorts a block into
  stone, heavy, sand, gravel, mud or metal. `construct(state)` turns any ground into what may safely be placed or shown:
  never a block that falls (sand becomes sandstone), spreads (grass becomes dirt), hurts (magma becomes netherrack), has
  a block entity, or is worth more than the ground (ores become stone).

### Real rock

- **Flying rock is a block display.** `entity/BlockDebris` (shared with Telekinesis's arsenal) is a centred, never-saved
  `Display.BlockDisplay` with `block(state)` and `resize(size, ticks)` (the transformation is re-read with an
  interpolation, so it grows smoothly on every client). Whoever owns it moves it every server tick and
  sweeps it against bodies (an inflated box clip) and blocks (`ClipContext.Block.COLLIDER`).
- **Ground searches need a depth that fits the thing.** `EarthGeometry.ground(level, at, depth)`: Avalanche's boulders
  look from a step above their foot down 3.5 blocks; searching from the boulder's centre with the footing depth found
  nothing and broke every boulder on its first roll.
- **Constructs are temporary blocks you take down yourself.** Pillars, walls and the tent go in with
  `TemporaryBlocks.place` (so a crash restores them) with a duration longer than the construct's own, and
  `Earthworks.crumble` puts them back with `TemporaryBlocks.restore` (dust, no ice-melt effects). A `BreakEvent` on a
  construct cell is cancelled and the cell crumbles instead, and `ExplosionEvent.Detonate` strips construct cells from
  the blast: nothing drops, so nothing can be farmed.
- **Bodies in the way are moved before the block goes in.** `TemporaryBlocks.place` skips occupied cells, so a rising
  pillar steps whatever stands in its next cell up (or along) with `PowerCombos.move`, then places, and throws it off the
  top when it finishes. A shoved wall moves column by column, each following its own ground (a step up, a drop of two).

### Drawing it

- **The block in the seed.** `EarthGeometry.show(..., block)` sends a piece with `Block.getId(state)` as its seed (through
  `PowerCombos.show`); `EarthArt.colour(c, seed)` reads it back and takes the construct's map colour, so chips, slabs and
  claws are the ground's own colour. Real blocks carry the textures; the art adds what blocks can't: cracks, dust, chunks
  in flight and the jade seam.
- **Finish a move to a new idea everywhere it is drawn.** After the rework, phasing was still on screen in four places:
  `DensityArt`'s own violet palette, `DensityEffects`' phase ripples, the awakening's `PowerIntroService` spec, and the
  gifted mobs' moves (`MobMoves`: reach through, embed, phase ambush). `DensityArt` now aliases `EarthArt`'s constants
  (`JADE`, `JADE_PALE`, `JADE_DEEP`, `GREY`, `CRACK`, `MUD`), the awakening is `0x5FA36A` with `DENSITY_SLAM` and
  `DENSITY_RIPPLE`, and a gifted earthbender throws rock, embeds and raises a marked pillar through `EarthGeometry.show`,
  so a mob's move looks like the player's. Grep the old palette's hex and the old move names before calling it done.

### Ticking and tests

- **Earth rises under the foe you look at.** A player aims at a body, not at its feet, and the ray then hits the ground
  in front of it: the first pillars rose two blocks short. Pillar and the Rising Mountain ask
  `Targeting.livingEntityInSight` first and use the earth under that foe, and only aim at blocks
  with nobody in sight.
- **Carried mobs are sent at once.** `Earthworks.carry` moves a body and, for a mob, broadcasts a
  `ClientboundTeleportEntityPacket`: otherwise a mob's position reaches clients every few ticks and foes on a slammed
  disc hung in the air after it landed.
- **A block display re-reads its block on every data load.** `BlockDebris.resize` puts the block in the tag with the new
  transformation: without it the display turned to air, and every growing boulder vanished.
- **A toggle's way back must be free.** Tunnel surfaced on a second press, but the press met Tunnel's own cooldown and
  nothing happened. The way back is free now, and Earth Stamp surfaces you too.
- **Aim on the server with the current rotation.** `pick(range, 0, …)` uses last tick's head rotation; a real player
  aims a tick late, and a test FakePlayer (whose old rotation never updates after `lookAt`) aims wherever it first faced.
  Pillar and the mountain use `pick(range, 1, …)`.
- **Tick benders from the service's own map.** Stillness (Seismic Sense, Wait and Listen) walks `DensityService.benders()`,
  not the player list, so test players (never in the list) are ticked too.
- **A test player takes no mob damage.** The test server's difficulty scales a mob's blow on a player to nothing, so
  `ServerPlayer.hurt` never reaches `LivingIncomingDamageEvent`. `GeoFixtures` builds the event
  (`new LivingIncomingDamageEvent(p, new DamageContainer(source, amount))`) and calls the hooks in priority order.
- **What a move lends ends with the move.** `DensityService.brace(p, ticks)` keeps the latest end time and takes its
  modifiers off in the tick when it passes; nothing it gives can outlast the move or start costing stamina (the old
  lent stance did both).
- **Bosses go through `DensityService.immovable`.** The earth hurts them but doesn't grip, pin, carry, lift or throw them.
  Any new move that relocates a body asks it first. A construct cell a boss stands in stays open, because
  `TemporaryBlocks.place` refuses an occupied cell.
- **Earth Surf's speed is its own transient modifier (`earth_surf_speed`).** It used to add and remove the Speed effect,
  which deleted any Speed the player already had. A temporary boost must never remove a shared effect it didn't create.

### The body in the ground

- **"Your blow" means your fist.** Melee-only passives (Pile Driver, Set in Stone) check
  `source.is(DamageTypes.PLAYER_ATTACK)` and `getDirectEntity() == p`. Thrown rock hurts with `damageSources().thrown(display,
  owner)`, so a rock never counts as a punch.
- **Re-embedding deeper.** `DensityService.entomb` takes the existing hold out of the map, stands the body back on the
  ground, embeds it again at full depth, and puts the old hold back if there is no room. Embedded bodies ignore `IN_WALL`
  damage.
- **Draw at the ground, not the body.** Once a body is embedded, `position()` is under the floor; ask
  `DensityService.surfaceOf(entity)` for the surface it is held in.
- **Test gotchas.** `rewind_empty` is 12 × 6 × 12 with a barrier lid, so anything above y = 5 (a pillar's throw, the
  mountain) needs `skyAccess = true`. No-AI mobs never land: set `setOnGround(true)` for anything that checks `onGround()`.
  Fill stone under the arena's floor before burying anything there. The arena's own floor is not earth: tests lay stone.
- **`BurrowingFang` follows level ground only.** `surface` takes one step up or an open drop of three: a plain search downward for "air on
  solid" goes through the floor under a wall and puts the fang in a cave below.
