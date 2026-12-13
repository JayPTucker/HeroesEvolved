# Geokinesis: notes for agents

Earthbending after Hung Gar (`phasing/`: `DensityService`, `EarthGeometry`, `Stones`, `Earthworks`, `EarthStyle`,
`DensitySkills`; art in `client/effects/setpiece/EarthArt` and `DensityArt`). What the player sees: [geokinesis.md](../../geokinesis.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## How the body moves (December 4, 2026, on the shared rig)

- **`phasing/GeoMotion`** bends all 26 gestures, after Hung Gar: rooted, the power rising from the planted feet. The
  body never steps and never leaves its wide, low footing; every strike rises from the legs through the hips and torso,
  then settles back into the footing (`FOOTING`, `SETTLING`..`SETTLED`). The ground moves, not the bender (Quake is
  pushed back by her own force). Families: striking (strike, cross, claw, gauntlet, shove, hammer), raising and
  lowering the earth (lift, raise, wall, tent, heave, slam, stomp, crush, the awakening), feeling it (stance, listen,
  surf, slide, sink) and density (brace, burst, press, close, grasp).
- **The rig turns, the renderer only lowers.** `FightingStylePoseRenderer` used to twist and pitch the whole model,
  legs and all, for every earth move; those turns are now the torso's on the rig, so the feet stay planted, and the
  renderer keeps only `drop` (how low the body sits). Earth Surf's side-on twist and the slides' lean stay in the
  renderer: they ride the ground, which the whole body should do. The legs are still `PowerArmPoses.earthbend`'s, so
  the `Beats` set no `stand`.
- **The arms read the same constants:** the earthbend and density arms' `smooth(age / n)` became
  `move(age, from, to, Ease)` on `GeoMotion`'s beats (`STRUCK`, `SHOVED`, `RAISED`/`STAMPED`, `OVER`/`SLAMMED`...).
- **Shared poses became its own:** `SINK` (the tunnel dodge and sinking), which only Geokinesis showed, was renamed
  `EARTH_SINK`. The rear Rock Strike's `STYLE_CROSS` is `EARTH_CROSS`; it keeps the shared arms through `fighting(...)` (and maps
  to them in first person) with the power's own body. (`EARTH_HAMMER` went with the finishers in December 2026.)
- **The awakening is `EARTH_AWAKEN`** (it was the shared `TWO_HANDS`, then `EARTH_STANCE` on the release): sinking with
  the palms pressed toward the ground, shaking harder until `GeoMotion.AWAKENED` (40, the intro's charge, which the
  `Spec` reads), then the earth comes up and the body rises with it, palms thrust up, and settles into the bridge-arm
  stance, held. `DensityService.awaken` shows the same held gesture. In first person the palms go out past the top
  corners. The counter already raised a pillar with `EARTH_RAISE`.

## Reusable patterns from the earthbending rework

- **One armour: Bedrock Mail.** Mountain Armor (the Mountain signature) is Bedrock Mail roused, not a drawing of its
  own: it calls the mail up or wakes it, the mail's jade blazes, and the blast ends it. Its floating slabs (until 5
  December 2026) ignored the limbs and read as a shell of cubes. See [conjuring.md](../conjuring.md), "One armour per
  power".

Geokinesis was rebuilt as earthbending in November 2026: Root (and, since December, Earth Stamp), Rock Strike, Earth Shackle, Pillar and
Wall, Rising Mountain, the Tiger and Crane style, the Boulder, Mountain and Listener tree, three classes and Rock Clap.
The power id, the action ids and the tree's node ids were all kept, so saved worlds, loadouts and `power_balance.json`
still match (each node slot now holds its earthbending node).

### Earth as a resource

- **Footing is a block tag.** `heroesevolved:earth` (and `earth_heavy`, `earth_metal`) decide what can be bent;
  `EarthGeometry.footing(body, metal)` and `earthUnder(level, at, metal)` are the one question. A modpack adds its own
  stone by adding to the tag.
- **Never let the resource lock the kit.** With no earth underfoot, Rock Strike still throws a pebble at 60% for a
  little more stamina (`Stones.lift`, `PEBBLE_*`), as Hydrokinesis pulls water "thin from the air". Moves that act where
  you aim (pillars, the shackle, the mountain) need earth there and say so.
- **Root is the resource.** It fills while planted (`ROOT_GAIN`, half while moving; Sei Ping Ma half again, and halves
  the drain) and drains in the air; `EarthGeometry.rooted(root)` is the one multiplier every earth hit uses, and
  `DensityService.fullRoot` the one "full" question (Pile Driver's punch, Six Feet's star, `anchored` for the Supercell).
  The HUD reads Root and Breath from `DensityPayload`.
- **No held stance: a press that pays at once (December 2026).** Horse Stance went through two rounds of complaints
  ("entirely useless and silly", then "so bad, remove it from everything"): a held toggle that slowed you, held a pose,
  drew stone greaves and drained stamina, and everything else in the kit asked whether you were in it. G is now
  **Earth Stamp** (`DensityService.stampKey`, action id `phasing_shift` kept): the `EARTH_STOMP` gesture, a warning
  ring filling for `EarthGeometry.STAMP_WINDUP` ticks from the spot the press was made, then `stamp` (a 3.5-block shove,
  a second's slow, `STAMP_DAMAGE` times Root, Root filled at once). Its four-second rest is the action's own cooldown
  (balance.py `cd=4`), so the HUD shows it; a hidden rest made earlier presses do nothing visible. What used to ask "in
  stance?" now asks something the player already has: standing still on earth (Seismic Sense, Wait and Listen), a full
  Root (Pile Driver, Six Feet) or a timed `DensityService.brace` (Stone Skin, Stone Fortress: armor, toughness and no
  knockback, nothing on the feet). Don't bring a held body-state back to this kit.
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
  interpolation, so a stone grows smoothly into a boulder on every client). `Stones` moves each one every server tick and
  sweeps it against bodies (an inflated box clip) and blocks (`ClipContext.Block.COLLIDER`).
- **A rock thrown before it finished rising starts inside the ground.** The lift draws a stone climbing out of its block;
  punched early, its first clip hit that block and it broke at once. `Stones.launch` snaps an unrisen rock to its hover
  point first.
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
- **A lifted plug of ground.** The Rising Mountain tears up the top three layers as displays, each layer a block
  narrower, so it reads as a plug of rock, and moves everyone whose feet were within half a block of the disc's top with
  it each tick. The real ground never moves; `EarthArt.mountain` draws a dark pit under it with rubble falling from its
  underside. Its warning piece is exactly `MOUNTAIN_WARN` long, so the dial fills as it tears free.
- **Tap or hold on one press.** Rock Strike's `activate` lifts a stone that grows every tick while `growing`; the key's
  `release` stops it, and a wheel cast that never releases is capped at `BOULDER_TICKS`. The punch is a `followUp`, so it
  is free and ignores the cooldown, and returns false with nothing held so the next press lifts again.

### Drawing it

- **The block in the seed.** `EarthGeometry.show(..., block)` sends a piece with `Block.getId(state)` as its seed (through
  `PowerCombos.show`); `EarthArt.colour(c, seed)` reads it back and takes the construct's map colour, so chips, slabs and
  claws are the ground's own colour. Real blocks carry the textures; the art adds what blocks can't: cracks, dust, chunks
  in flight and the jade seam.
- **One idea, a few primitives.** `EarthArt` is `chunk` (a lit, uneven lump in the SOLID pass that shrinks rather than
  fades), `crack` (a dark jagged split in the SOFT pass, with an optional jade seam in GLOW), `dust` (a `Shades.smoke`
  billow) and `seam` (a three-layer jade ring). Jade appears only where the bender's will is in the ground.
- **Finish a move to a new idea everywhere it is drawn.** After the rework, phasing was still on screen in four places:
  `DensityArt`'s own violet palette, `DensityEffects`' phase ripples, the awakening's `PowerIntroService` spec, and the
  gifted mobs' moves (`MobMoves`: reach through, embed, phase ambush). `DensityArt` now aliases `EarthArt`'s constants
  (`JADE`, `JADE_PALE`, `JADE_DEEP`, `GREY`, `CRACK`, `MUD`), the awakening is `0x5FA36A` with `DENSITY_SLAM` and
  `DENSITY_RIPPLE`, and a gifted earthbender throws rock, embeds and raises a marked pillar through `EarthGeometry.show`,
  so a mob's move looks like the player's. Grep the old palette's hex and the old move names before calling it done.

### Ticking and tests

- **Earth rises under the foe you look at.** A player aims at a body, not at its feet, and the ray then hits the ground
  in front of it: the first pillars rose two blocks short. Pillar, Quicksand and the Rising Mountain ask
  `Targeting.livingEntityInSight` first and use the earth under that foe (`Earthworks.underFoe`), and only aim at blocks
  with nobody in sight.
- **Carried mobs are sent at once.** `Earthworks.carry` moves a body and, for a mob, broadcasts a
  `ClientboundTeleportEntityPacket`: otherwise a mob's position reaches clients every few ticks and foes on a slammed
  disc hung in the air after it landed.
- **A block display re-reads its block on every data load.** `BlockDebris.resize` puts the block in the tag with the new
  transformation: without it the display turned to air, and every growing boulder vanished.
- **A held pose re-sent on a timer must not cut a move short, and must keep its age.** The old Horse Stance re-sent
  itself every ten ticks over whatever move was playing, and wasn't on the held list (now `Gestures.HELD`), so every
  move snapped back to its first frame. `ArmPosePayload.playing(player)` says what gesture the server last sent and
  whether it is still running; Wait and Listen's pose is re-sent only over itself or nothing, and the earth poses that
  are held (heave, surf, listen) are continuous. The earth poses also keep the legs fully set: ramping them out from
  together made every change of move snap them shut. They never copied the legs onto the skin's outer trousers, which
  stood straight inside the stance until November 28, 2026; `PowerArmPoses.apply` now copies both layers at its end.
- **A toggle's way back must be free.** Tunnel surfaced on a second press, but the press met Tunnel's own cooldown and
  nothing happened. The second press is a free follow-up (`DensitySkills.followUp`, branch 2), and Earth Stamp
  surfaces you too.
- **Aim on the server with the current rotation.** `pick(range, 0, …)` uses last tick's head rotation; a real player
  aims a tick late, and a test FakePlayer (whose old rotation never updates after `lookAt`) aims wherever it first faced.
  Pillar, Quicksand and the mountain use `pick(range, 1, …)`.
- **Tick benders from the service's own map.** Stillness (Seismic Sense, Wait and Listen) walks `DensityService.benders()`,
  not the player list, so test players (never in the list) are ticked too.
- **A test player takes no mob damage.** The test server's difficulty scales a mob's blow on a player to nothing, so
  `ServerPlayer.hurt` never reaches `LivingIncomingDamageEvent`. `DensitySkillsGameTests.blow` builds the event
  (`new LivingIncomingDamageEvent(p, new DamageContainer(source, amount))`) and calls the hooks in priority order.
- **Focused run:** `py -3 tools/test.py phasing FightingStylesGameTests SkillTreeGameTests PowerBalanceGameTests` runs
  the Geokinesis tests with the styles, the tree catalog and the balance checks.
- **Photographs:** `tools/earth-preview.init.gradle` (`uitest/EarthPreview`, flag `heroes.preview.earth`) stages every
  scene on force-loaded overworld grass and shoots into `build/earth-preview/screenshots/`.

- **What a move lends ends with the move.** `DensityService.brace(p, ticks)` keeps the latest end time and takes its
  modifiers off in the tick when it passes; nothing it gives can outlast the move or start costing stamina (the old
  lent stance did both).
- **Bosses go through `DensityService.immovable`.** The earth hurts them but doesn't grip, pin, carry, lift or throw them.
  Any new move that relocates a body asks it first. A construct cell a boss stands in stays open, because
  `TemporaryBlocks.place` refuses an occupied cell.
- **Earth Surf's speed is its own transient modifier (`earth_surf_speed`).** It used to add and remove the Speed effect,
  which deleted any Speed the player already had. A temporary boost must never remove a shared effect it didn't create.

## Patterns kept from the earlier Geokinesis tree

- **The core asks the tree where the moves meet.** Every shockwave asks `DensitySkills.crater` (Pile Driver roots instead
  of throwing), the surfacing uppercut calls `uprooted`, Earth Shackle's second press asks `entomb`. The core keeps its
  own logic; the passives live in the tree's class.
- **Follow-ups on a core key.** Crush and Entombed ride Earth Shackle's key, the shove rides the Pillar's, the punch rides
  Rock Strike's. Each returns false when it doesn't apply, so the normal press still runs and pays its cost.
- **"Your blow" means your fist.** Melee-only passives (Pile Driver, Set in Stone) check
  `source.is(DamageTypes.PLAYER_ATTACK)` and `getDirectEntity() == p`. Thrown rock hurts with `damageSources().thrown(display,
  owner)`, so a rock never counts as a punch.
- **Re-embedding deeper.** `DensityService.entomb` takes the existing hold out of the map, stands the body back on the
  ground, embeds it again at full depth, and puts the old hold back if there is no room. Embedded bodies ignore `IN_WALL`
  damage.
- **Draw at the ground, not the body.** Once a body is embedded, `position()` is under the floor; ask
  `DensityService.surfaceOf(entity)` for the surface it is held in.
- **Separate aiming from the effect.** `sinkhole` picks the ground and `sinkholeAt` opens it; `pillar` aims and
  `pillarAt` builds, so tests and Wait and Listen raise one at a known point.
- **Test gotchas.** `rewind_empty` is 12 × 6 × 12 with a barrier lid, so anything above y = 5 (a pillar's throw, the
  mountain) needs `skyAccess = true`. No-AI mobs never land: set `setOnGround(true)` for anything that checks `onGround()`.
  Fill stone under the arena's floor before burying anything there. The arena's own floor is not earth: tests lay stone.

## Three actives in place of three passives (December 2026)

Shatterpoint, Set in Stone and Uproot are the Rank III rewards of Rock Strike, Earth Shackle and Tunnel (the recipe is
[kit-design.md](../kit-design.md), "More actives"; their ids and every `SkillTreeService.has` check are unchanged, so
`Stones`, `DensityService` and `DensitySkills` read them as before). Their slots hold three new actives, each its own
class reading `EarthGeometry`'s `ROCKFALL_*`, `SLIP_*`/`HEAVE_*` and `FANG_*`, routed through `DensitySkills.technique`
(and `ExpansionSkills.activate`'s phasing case), ticked from `DensitySkills.tick`, and let go in `DensitySkills.drop`/
`forgetActives` (also on a change of dimension) and `clear`:

- **`phasing/Rockfall`** (Boulder): a `BlockDebris` boulder moved every tick along `EarthGeometry.rockfallAt`, which the
  drawing (`EARTH_ROCKFALL_MARK`) also traces as its dashed plan, so the warning ring fills as it lands. The arc is the
  highest of `ROCKFALL_PEAKS` whose sixteen sampled segments clip nothing; the step taken rides in the mark's scale (+10
  each). The aim at a wall lands in front of the face that was hit (`hit.getBlockPos().relative(hit.getDirection())`),
  not on top of the wall.
- **`phasing/Landslip`** (Mountain): one run per player, keeping its `ServerPlayer`. Warning, then bodies slide down
  their own line (`slipAt`, swept with `SpeedService.swept`, set on the ground, moved with `Earthworks.carry`). The heave
  is the free second press: `DensitySkills.followUp` now answers `mechanic.equals("landslip")` before its branch cases.
  A heave asked during the warning or slide waits for the slide to end. `EARTH_SLIP_HEAVE` has the bowl's exact origin
  and target, so `SetPieceClient.superseded` stops the bowl the moment it heaves.
- **`phasing/BurrowingFang`** (Listener): fangs follow their foe a step a tick, each step its own short
  `EARTH_FANG_RUN` piece (the run is always where the server has it; scale .5 under a wall draws nothing). `surface`
  only follows level ground, one step up or an open drop of three: a plain search downward for "air on solid" would go
  through the floor under a wall and put the fang in a cave below. The fang that bursts is a tall `BlockDebris` (squash `FANG_STRETCH`) on `fangRise`.

Nothing here places or breaks a block, and every hit is `thrown` (never `playerAttack`, which Pile Driver and Set in
Stone would take for a punch). Tests: `GeokinesisActivesGameTests`. The arena's lid is at y = 6: a test foe "in the air"
must stay below it (one placed at y = 6 was hurt by the lid and failed the "untouched" check).
