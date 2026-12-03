# Cryokinesis: notes for agents

One art class (`client/effects/setpiece/CryoArt`), terrain freezing (`cryo/TerrainFrost`) and the signature
(`cryo/AbsoluteZero`). What the player sees: [cryokinesis.md](../../cryokinesis.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## Reusable patterns from terrain freezing

Cold hits freeze the terrain they land on (`cryo/TerrainFrost`, art in `CryoArt.terrainFrost`): Ice Blast, Crystal
Lance, Frost Armor shards and the Freeze Gun. Solids turn to brittle frost that thaws back, water to ice and lava to
obsidian. What the player sees is in [docs/cryokinesis.md](../../../docs/cryokinesis.md#freezing-terrain).

- **One entry per source, one rule for all.** `blast`, `projectile` and `freezeGun` each take the hit and an amount of
  cold; `spread` shares it over the exposed 3 x 3 patch (aimed block full, edges two-thirds, corners half, each checked
  for line of sight from the impact so a covered face is skipped), and no neighbour may finish while the aimed block is
  still cooling. A new cold source is one more entry with its own amount.
- **Hardness decides the time.** `TerrainFrost.required` (20 + 8 * sqrt(hardness)) is the only number; balance by the
  amounts a source adds, not by special cases per block.
- **Show progress on a block without touching it.** The cold is a map, drawn two ways: a rime piece on the struck face
  that the client replaces as it grows (`CRYO_TERRAIN_FROST`; scale 1 clears it) and the vanilla break overlay sent with
  `level.destroyBlockProgress` under a negative id per block (`crackId`), which never matches an entity, so it doesn't
  fight anyone's mining. Clear the overlay (-1) when the block turns or the cold fades. Use this for anything wearing a
  block down (acid, heat, vines).
- **Ask permission once, when the block changes.** Building cold checks only `mayBuild`, `mayInteract` and the world
  border; the break event fires inside `TemporaryBlocks.freezeSolid` / `WorldMutationPolicy.place` at the change. A
  refusal is remembered for the contact timeout, so a protected wall isn't asked again every pulse.
- **Fire on a mob's body is put out by the cold, not the other way round.** `CryoService.tick` used to zero a chilled
  creature's cold whenever it was on fire, and the sun relights undead every tick, so skeletons by day never froze
  (Trello, November 2026). Only lava, a fire block or a burning player (a Pyrokinetic's flames) melts it now
  (`meltsCold`); anything else is cleared for 2 cold a tick. `immune` asks the entity type's freeze-immune tag for
  mobs: vanilla `canFreeze` also counts one leather piece, which mobs spawn wearing.
- **Cold puts fuses out.** `CryoService.coolFuse` (from `chill` and `freezeSolid`) clears a creeper's lit fuse
  (`CreeperSwellAccess.heroesEvolved$ignited`, a static accessor) and runs the swell back by the cold added; a
  chilled creeper's fuse is held out every tick. Ice Blast's stream catches what crosses it every tick, not every
  pulse (`CryoBlastService.freezeShots`, within `CATCH_RADIUS` of its line): primed TNT is doused (`douse`, dropped
  as an item), enemy arrows stop and lose their damage, fireballs go out. Allies' and the caster's shots pass.
  Tests: `cryo/CryoHazardGameTests`.
- **Part blocks freeze into the frost form that keeps their height.** Only full cubes used to freeze, so stairs never
  did (Trello, November 2026). `TerrainFrost.frozenForm` is the one answer: full blocks and stairs become `SURFACE`, a
  bottom slab `LOW`, a top slab `DECK`; anything thinner (fences, panes, doors, whose other half would pop off) is
  null and skipped. `TemporaryBlocks.freezeSolid` takes the form; the saved original brings the exact state back.
- **Hitting liquids.** Ice Blast and Crystal Lance trace with `ClipContext.Fluid.ANY`; TaCZ rounds get it through
  `mixin/CryoCarbineBulletMixin` (the Freeze Gun's cold pulses only; its saved gun id is still `cold_gun`).
- **Photographs:** `tools/terrain-frost-preview.init.gradle` (`uitest/TerrainFrostPreview`, flag
  `heroes.preview.terrainfrost`) holds the real Ice Blast key on stone, obsidian, water and lava, breaks the ice by hand,
  and logs each patch's blocks and progress (`TERRAIN_SHOT`) into `build/terrain-frost-preview/`.

- **A frozen animation needs a frozen interpolation value.** Cancelling mob ticks still replayed the previous
  walking step every render frame. `TemporalMobAnimationMixin` returns partial tick 1 for `FrozenVisuals.isFrozen`,
  holding the last pose. Glacier Ride keeps its actual `ServerPlayer` and ticks through `CryoRideService.tickAll`
  once per server tick; the action's release hook ends the ride, so a held key has no short lifetime.

- **A frozen player's voice is muffled at the source.** `CryoService.tick` publishes the frozen players
  (`IcedVoice.publish`, from `isFrozen`, so game-test players count); `telepathy/MindVoice` muffles their microphone
  frames before proximity, groups, radios and Far Hearing read them. The effect (`cryo/IcedVoice`) is two 900 Hz
  low-passes, a 310 Hz body peak, two wall reflections 2.3 and 3.7 ms back and a faint shiver, mixed in over 0.12 s
  and out over 0.3 s. Every way of freezing a player goes through `freezeSolid`, so nothing else needs to know. See
  "Changing a voice for everyone" in [telepathy.md](telepathy.md).

## Glacier Ride (reworked December 2026)

The card said "so bad, redo it and make it ten times cooler". The ribbon itself (real temporary ice, half-block steps,
`cell`/`platform`/`ribbon`/`nextTread`/`followTread`) was sound and kept; what changed is how it moves, looks and feels
(`cryo/CryoRideService`, `render/CryoRidePoseRenderer`, `client/CryoRideClient`, `CryoArt.ride*`,
`client/sound/GlacierRideSound`). What the player sees: [cryokinesis.md](../../cryokinesis.md).

- **Momentum is one number with one rule.** `glide` (0 to 1) grows holding a line, faster downhill, and is spent
  climbing, carving (per radian of turn) and braking; `speed(step, glide)` is the only speed. With no keys the ride
  coasts on it (a low grip toward `pace * glide`) instead of stopping dead. Tests can call `glide(...)` directly.
- **A server-flown arc keeps the client honest.** The leap keeps `noGravity` and sends the ballistic velocity every
  tick, as the ride already does, so the client never adds its own gravity. Where the glacier catches the rider is one
  function (`catchSurface`: take-off height, higher ground, or the ground under Shift); `landing` runs the same arc
  ahead of time with it, so the telegraphed landing ring (`CRYO_RIDE_LEAP`'s target) is where they come down. The
  tread is laid the tick before the feet arrive, and the catch fires a tick early (`flyLeap`: when the next two ticks
  of fall would pass the tread): a real client moves the body a tick before the server hears of it, so a catch on the
  last tick left the feet a frame inside the grass before they snapped up. Game tests can't show this; only the
  preview's client did.
- **Ramming asks the existing questions.** Targets are `Danger.threats(p, p, r)` (monsters, whatever targets or last
  hurt you) inside the swept lane and `ExpansionSkills.hostile` (PvP), so villagers and passive animals are passed by.
  No new friend/foe code. Each ram drains 2 stamina a point; `RAM_REST` keeps one foe from being hit every tick.
- **Glacier Ride is held.** Pressing starts it, letting go (`release`, from `ActionInputPayload`'s key-up) ends it,
  and a second press does the same. Previews and tests that tap it get a ride of one tick.
- **Letting go and being stopped are different calls.** `release` (the key's release, or a second press) launches at
  speed; `stop` (stamina, a wall, losing the power, logout) only steps off with Slow Falling. Route only the player's
  choice through `release`.
- **One whole-body pose a frame, read by both halves.** `CryoRidePoseRenderer.stance` works out the lean, bank, spin,
  hip drop and every limb once a frame (cached by age, so smoothing moves once), in `RenderPlayerEvent.Pre`;
  `PowerArmPoses` reads the same `Stance` to set the legs back under the leaning body and keep the head on the way
  ahead. Without that the feet slide behind a leaning body. The drop is the rig's rule (12 px minus the reach of the
  planted leg). **The old bank leaned out of turns:** in the body's frame (after `YP(-bodyYaw)`), `ZP` positive tips
  toward the player's right, and turning right is yaw increasing, so the bank is `+turn`. Use body yaw, not head yaw,
  for that frame. Skip anything else at age 0 (vanilla's first-person hand).
- **A trail from one short piece a tick.** `CRYO_RIDE` is sent every tick for the tick's segment, so consecutive
  pieces join into continuous grooves; only the newest few draw the plan ahead. Ride pieces carry scale 1.05 + glide
  (over 1.01) so the Ice Skater's one-off glide (scale 1) keeps plain grooves; real ice meshes curl off only every
  third ride piece.
- **Sound per rider, on the body's beat.** `GlacierRideSound` follows each rider in sight (any player, not only you)
  and fades instead of cutting; the stride crunch plays on the client at the tick the pose's push starts
  (`STRIDE_TICKS`, shared with the pose).
- **Payloads:** `CryoRideInputPayload` gained `leap` (the client detects the double tap every tick, like Flame Flight)
  and `CryoRideStatePayload` gained `glide` and `leaping`; the protocol is 137.
- Tests: `cryo/GlacierRideGameTests` (momentum, coast and brake; the leap lands on ice at take-off height; a ram;
  the launch), plus the older ride tests in `CryoReworkGameTests` and `bugs/TrelloRegressionGameTests`.

## One look (November 2026)

The power had four palettes and three ways of drawing: particle streaks and vanilla snowflakes (`CryoEffects`), set
pieces in `CryoBlastArt` and `StyleArt`, and a construct renderer, each in its own blues. It is now:

- **`CryoArt` draws all cold**, in one palette (the table in [animation-guide.md](../../animation-guide.md)): the Ice
  Blast stream and quench, terrain frost, frost-construct cells (`CryoConstructArt` only keeps the client's cell cache),
  the Ice Skater's strip, the three finishers, and Absolute Zero.
- **The old `CRYO_*` effect kinds are shapes now.** `client/effects/CryoEffects` starts one `CRYO_FX` piece with the
  kind's ordinal in the seed's high bits (`kind << 16 | hash`); `CryoArt.fx` draws each from four primitives: `hexRing`
  (ice's own ring), `feather` (veins with barbs on a plane), `chips` (translucent, in the soft pass: opaque solid chips
  read as blue gravel) and `snowfall`. Gifted cryokinetics and the Ice Skater get the new look with no server change.
- **Solid ice keeps the ice texture** (`CryoSkillVisuals`, `CryoMeshVisuals`, `FrozenVisuals`), so a construct and a
  real ice block match. Don't recolour it to the palette.
- **No particle bursts.** The shatter's 50 blue-ice block particles and 25 snowflakes were removed from
  `CryoService.thaw`'s shatter path; a couple of snowflakes on a frozen body remain as seasoning.
- **A warm accent means heat leaving.** `WARM` is used only where heat is drawn out (Last Warmth, a siphoned reactor,
  Absolute Zero's embers), so the player reads it as "the cold is taking something".

## Absolute Zero (the signature)

`cryo/AbsoluteZero`, routed by mechanic `absolute_zero` through `expansion/ExpansionSkills`. Copied from
`electro/BlackoutService`: a channel kept on the server tick with the `ServerPlayer`, then one release. Foes are fixed
when the channel starts (`foes`), slowed and put out while it runs, and frozen with `CryoService.freezeSolid` at the end
(bosses take `coldHit` only). Stamina comes back with `PlayerEnergyService.restore`. Pieces: `CRYO_ZERO` round the
caster, one `CRYO_EMBER` per foe (bound to it, the caster's id in the seed). Tests: `cryo/AbsoluteZeroGameTests`.
Photographs: `tools/cryoart-preview.init.gradle` (`uitest/CryoArtPreview`, flag `heroes.preview.cryoart`).
