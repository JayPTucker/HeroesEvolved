# TaCZ weapons and the Ability Dampener: notes for agents

Our gun pack, `weapons/TaczLink`, Forge Energy capabilities and the dampener field. What the player sees: [weapons.md](../weapons.md), [ability-dampener.md](../ability-dampener.md).

Part of the notes for coding agents: start at [AGENTS.md](../../AGENTS.md).

## Reusable patterns from the TaCZ weapons

Heroes Evolved requires TaCZ (Timeless and Classics Zero) and adds power-themed guns, an EMP grenade, and TaCZ guns
for the Company's guards (`weapons/`, art in `client/effects/setpiece/WeaponArt`). What the player sees is in
[docs/weapons.md](../../docs/weapons.md).

- **A gun pack in our own jar.** TaCZ 1.2 reads gun packs through the normal resource and data loaders, so our guns
  are plain files: `data/heroesevolved/index/guns` + `data/guns` (numbers), `index/ammo`, `recipe/` (type
  `tacz:gun_smith_table_crafting`; the 1.21.1 folder is `recipe`, not `recipes`) and `assets/heroesevolved/display`.
  Change a gun's numbers there, not in code. A recipe's `"type": "custom"` result makes any item (the EMP grenade);
  give it a `group` (a table tab such as `explosives`) or it shows in no tab.
- **Borrow TaCZ's shapes, paint our own.** A display file may point `model` and `animation` at TaCZ's own resources
  (`tacz:gun/p90_geo`, `tacz:p90`), so reloads and inspects animate for free. `tools/GenerateWeaponTextures.java`
  reads the borrowed model's geometry from the TaCZ jar and paints every face by part (body, grip, barrel, magazine,
  detail, glow) on its UV layout, and draws the inventory and HUD icons as a side view. No TaCZ texture is copied.
  The Freeze Gun is the exception: `GenerateWeaponTextures.freezeGun` generates its original Bedrock geometry and
  paints it through the same texture/icon pipeline, reusing only TaCZ's pistol hand anchors and animations.
- **One guarded class.** Only `weapons/TaczLink` imports TaCZ, like `radio/RadioLink`: every call is in try/catch and
  sets a `broken` flag, after which the guns fire as plain TaCZ guns and agents fall back to the dart rifle. (The older
  `time/TaczAmmoRecovery` predates it and reaches TaCZ by reflection; move it into `TaczLink` when it next changes.)
- **TaCZ's events may carry nulls.** `EntityHurtByGunEvent.getHurtEntity()` is `@Nullable` in TaCZ's own API, so
  a handler checks the bullet and the hurt entity before anything else and runs its
  body inside the link's try/catch (`TaczLink.vibeIntercept`).
- **Effects ride TaCZ's events.** `EntityHurtByGunEvent.Post` (server side) carries the gun id: `PowerWeapons.hit`
  routes it to heat, cold or taser. `GunShootEvent` draws the muzzle effect; `AmmoHitBlockEvent` feeds cold bolts
  into `TerrainFrost.freezeGun`, shared with Ice Blast. The Freeze Gun includes water and lava in its
  projectile trace so TaCZ reports the first fluid contact as a hit. The effects reuse the powers' own services
  (`CryoService.chill`/`freezeSolid`, `GridDisruption.emp`) at smaller numbers, so a gun is a weak version of a power.
- **Any creature can shoot a TaCZ gun.** Every `LivingEntity` is an `IGunOperator`: put the gun in the main hand,
  `PowerWeapons.draw(mob)`, wait for the draw, then `PowerWeapons.fire(mob, point)`. Swapping guns means another draw.
  Keep the gun's magazine topped with `PowerWeapons.reload`.
- **TaCZ times shots in real milliseconds.** Draws, fire rates and cooldowns read a wall clock, not game ticks. In
  play that is the same thing; in game tests the server runs ticks as fast as it can, so every shot comes back
  `COOL_DOWN`. Tests that fire real TaCZ guns hold each tick to 50 ms (`WeaponGameTests.realTime`); 10 ms was enough for
  a pistol and a taser (`TownLawGameTests`). A test that skips this passes most of the time and fails on a fast run.
- **Slowed time reaches a gun through `TaczLink` (December 2026).** A shooter slowed time holds fires at the gun's own
  gap stretched by their rate: `TaczLink.slowedTrigger` cancels `GunShootEvent` on both sides (each side keeps its own
  last-shot tick, since an integrated server shares the class) while `game time - last < slowedGap` (TaCZ's
  `getShootInterval` in milliseconds / 50 / `PlayerTimeSlow.rate`). An explosive round's `explosionDelayCount` counts
  every tick it runs, so `PowerWeapons.holdFuse` gives one back on each slowed tick that doesn't cover a full tick of
  the round's own (as `ProjectileTimeService` does `tickCount`). Reload and draw times are still TaCZ's wall clock.
- **An armor stand is a test shooter.** It is a living entity with no AI, so it fires exactly where you point it.
- **A held freeze blast needs cold damage, not repeated physical blows.** The former carbine's rounds shattered
  the shell their next pulse hit. `TaczLink.coldBullet` now identifies their damage source for `CryoEvents`' existing
  freezing branch: cold preserves the shell and Cryokinetic immunity, while ordinary blows still shatter it.
  Keep `cold_gun`/`cryo_cell` ids; `TaczLink.prepareCold` migrates an equipped saved gun's semi mode to AUTO without
  replacing its stack or ammunition. New ones use AUTO too. `TerrainFrost.freezeGun` adds two cold per 600-rpm pulse,
  matching Ice Blast's terrain rate. `WeaponArt.frost` stops at the server's first body/block/fluid endpoint and
  supersedes older stream copies; impact pieces stay unbound. The real survival trigger and JEI recipe are checked
  by `tools/freeze-gun-preview.init.gradle` (`FreezeGunPreview`, flag `heroes.preview.freezegun`, eleven photographs).
  TaCZ discards a round after `life - 1` travel ticks: at 80 blocks/second the gun needs a 0.25-second lifetime for
  sixteen blocks, not 0.20. `WeaponGameTests.theFreezeBlastCannotPassThroughCover` checks real hits at fourteen
  blocks and no damage/Frost at eighteen, above the arena lid so its walls cannot hide a range error.
  Lifetime alone varies with entity tick order: `TaczLink.coldInRange` also checks actual body and terrain contacts
  against the round's original position. Freeze assertions start from the observed freeze, not a fixed test tick.

## Reusable patterns from the Ability Dampener

- **A dampened gifted mob must look and act dampened** (December 2026, "Nullifiers were not working on powered mobs":
  the round landed, but nothing showed it and a gifted evoker kept summoning). `GiftedMob` syncs a `DAMPENED` flag the
  moment it changes (`GiftArt` greys and stills the crown, `IllagerCastPoseMixin` hangs the arms), `Dampening.strike`
  tells the shooter, `mixin/SpellcasterDampenMixin` stops a gifted spellcaster's vanilla spells, and a renegade's ward
  falls. A real-shot test: `DampenerGameTests.aRealNullifierShotSilencesAGiftedMob`.
- **One duration for every body, and nothing that washes it out early** (December 2026, "make the Nullifier last as
  long on NPCs as on players"). Players had `ROUND_PLAYER_TICKS` 160 and mobs `ROUND_MOB_TICKS` 200, yet mobs lost it
  sooner: a renegade's phase change (`GiftedMob.unbind`) and Regeneration's second life both call `removeAllEffects`.
  Now `DampenerGeometry.ROUND_TICKS` for all, `unbind` re-adds the round, and the second life waits for the power to
  be on. The deliberate exception is the drain scene's Sylar (`SylarDrain.effect`), who turns any harmful effect back
  on its caster. Grep `removeAllEffects` when adding a mob that clears itself.
- **A mixin for server logic goes in the `mixins` list of `heroesevolved.mixins.json`, not `client`.** The client list is
  skipped on the game-test server (and any dedicated one), so the mixin silently never runs there.
The Ability Dampener (an RF-powered field where no power works) and the Nullifier (a TaCZ pistol charged with RF that
fires dampener rounds) were added in November 2026 (`dampener/`, art in `client/effects/setpiece/DampenerArt`). What the
player sees is in [docs/ability-dampener.md](../../docs/ability-dampener.md).

- **One question for "is this power switched off".** `Dampening.dampened(entity)` covers a live field and a round's
  `DAMPENED` effect. `PowerRules.canActWithoutPreservation` asks it beside the Suppressor and the Eclipse, so every key,
  sustained power and passive goes quiet with no per-power code. NPCs with powers (Sylar) and
  `MimicryService.imprintOf` ask it too. A new way to block powers is one more branch there.
- **The player sees any quiet the same way:** the top-left keys grey out (Trello #274). `dampener/NecklaceField.quiet`
  asks `Dampening.dampened` plus the Eclipse and sends a `QuietPayload` on change, so a new branch in `dampened` greys
  the keys with no client work.
- **A quiet that somebody wears must let bosses go.** The Eclipse armour's Totality (`helix/Totality`, one more branch in `hushed`)
  walks after a boss where a projector stands still, so it would have won every fight by being worn. It holds one for
  `DampenerGeometry.ROUND_TICKS`, then not again for `SHAKEN`, counted on the boss and not on the wearer (two wearers don't
  take turns, and off and on again doesn't start afresh). In the End's last fight his copies are all him (`EndBattle.himself`).
- **Every system that runs a power must ask it, and stop all of it.** A villager's meltdown never asked, so a Nullifier
  round did nothing to him, and a gifted mob only stopped its next cast while its holds, flurries, a move's later steps
  and Regeneration's healing went on (Trello, December 2026). `VillagerMeltdown.tick` now defuses on `dampened`
  (credit from `Dampening.struckBy`, the round's shooter), and `GiftedMob.quiet` drops everything its power was doing.
  TaCZ posts `EntityHurtByGunEvent.Post` even when the hurt was cancelled, so a round still lands on a body whose
  damage is refused; a body that answers blows (the meltdown's countdown) checks `PowerWeapons.isDampenerRound` on the
  direct entity so the round is never taken for a blow. When you add a power-driven event or mob, add its branch here.
- **A timed status as a mob effect.** The round's hold is a real `MobEffect` (`ModItems.DAMPENED`): it syncs, shows an
  icon, refreshes rather than stacks, and survives milk (`fillEffectCures` left empty). Prefer this to a hand-rolled map
  when a status should be visible to the player.
- **A machine's state is "paid this tick".** The projector's field is live only while `level.getGameTime() - paidAt <= 1`,
  so anything that stops it ticking (an EMP's stall via `BlockEntityStallMixin`, an unloaded chunk) drops the field with
  no extra bookkeeping. Copy this for any powered effect that must die when its block stops.
- **A battery that other mods see.** Register `Capabilities.EnergyStorage.BLOCK` for the block entity and
  `Capabilities.EnergyStorage.ITEM` for the item; every FE mod's cables and chargers then work, and `GridDisruption`'s
  EMPs drain them (they only drain storages that `canExtract`). A capability can be registered on another mod's item
  (`tacz:modern_kinetic_gun`) and answer null for every stack that isn't yours.
- **A TaCZ gun that reloads from itself.** TaCZ's internal reserve ("dummy ammo": `DummyAmmo` and `MaxDummyAmmo` in the
  gun's custom data, read through `TaczLink.reserve`) replaces inventory ammo for reloads, and the HUD counts it. The
  Nullifier's battery *is* this reserve, with part-made rounds kept beside it. A gun from the gun smith table has no
  reserve yet, so `Nullifier.carried` gives it one on the next player tick.
- **A gun placed in a structure that may already exist.** Noah's Nullifier (`story/bunker/BunkerNullifier`) is put
  down by the bunker's 20-tick upkeep, once per bunker (`BunkerData.nullifier`), into the first container among its
  markers (`gun:nullifier`, the floor safe drawn by `tools/generate-bunker.py`; then `log:bennet4r`; then
  `loot:security`), so bunkers built before the safe get it too. `Nullifier.charged(rounds)` makes a gun with part of a
  battery. It waits while a marker's chunk is unloaded, but **skip cells outside the build height first**: a deep room
  left out of a shallow world has its markers below the floor, where `isLoaded` is always false, and the first version
  waited forever. `RuinStoryGameTests.noahsNullifierWaitsInTheBunkerOnce` checks it.
- **Using a block with a gun in hand.** TaCZ takes right-click for aiming; its *Interact With Gun* key (O) calls the normal
  use, so `Block.useItemOn` and `PlayerInteractEvent.RightClickBlock` still see it. Say so in the docs.
- **Keep a block's charge when it is broken.** `collectImplicitComponents` / `applyImplicitComponents` with a data
  component (`STORED_ENERGY`) and a `minecraft:copy_components` loot function (`source: block_entity`).
- **Upgrades that change a machine's size live in its geometry and travel in its item (Trello #226).** Range Upgrades
  are a count on the block entity; `DampenerGeometry` answers everything from it (`radii(upgrades)`, `next(radius,
  upgrades)`, `valid(radius, upgrades)`, `upkeep(radius)`, `corona(radius)`, `capacity(upgrades)`), so the block, Jade,
  tooltips and tests ask one place. The battery resizes in place (`Battery.resize`; `EnergyStorage.capacity` is not
  final), and on load the count is read *before* the energy is clamped and the radius validated, or a 25M FE charge in
  a two-upgrade projector is cut to the plain 10M. The count rides in a data component (`DAMPENER_UPGRADES`) beside
  `STORED_ENERGY`, listed in the loot table's `copy_components` and removed in `removeComponentsFromTag`. A minute of
  Corona is paid at the rate it started with (`coronaRate`); stepping up to a dearer radius pays a fresh minute, so a
  field can't be paid for small and run big. Tests: `DampenerGameTests.rangeUpgradesOpenWiderFieldsAtTheirOwnCost`,
  `aBrokenDampenerKeepsItsUpgrades`; photographs: `tools/dampener-range-preview.init.gradle`.
- **A machine that switches every power off is priced for a power plant** (user, December 2026: "balanced for people
  that use powerful reactors"). `DampenerGeometry.UPKEEP` (2k to 20k FE/t) and `UPGRADE_UPKEEP` (60k, 150k, 500k) grow
  faster than the radius; the battery (10M, +20M an upgrade) is a buffer, and `MAX_RECEIVE` (1M a transfer) is set so
  any cable can keep the widest field fed. A raid's pylon keeps the old 6 FE a block (`raidUpkeep`), so
  `CompanyGeometry.PYLON_FE` still lasts a raid and an EMP's 250,000 FE drain still kills it: when you reprice a
  player's machine, check what the Company's copy of it is filled with.
- **Telegraph a field by its edge.** The dome's set piece is re-sent every ten ticks as a twelve-tick piece with two-tick
  fades, checks the block's `ACTIVE` state so it vanishes the moment power is cut, and draws its foot on the ground: the
  edge a player must cross is what matters. Rings that close inward read as "power swallowed"; every other power's rings
  open outward.

- **A second gun on the same battery is a spec, not a copy** (the Longshot, Trello #206). `DampenerGeometry.Gun` holds
  one dampener gun's FE per round, battery, magazine and reach; `Nullifier.spec(stack)` picks it by gun id, and every
  battery, charging, capability and tooltip path reads the spec. `PowerWeapons.isDampenerGun` / `isDampenerRound` are
  the one question for "does this gun (or bullet) dampen". A new dampener gun is a spec, a gun id and its pack files.
- **A gun that always has a scope.** TaCZ's gun data takes `"builtin_attachments": {"scope": {"attachments": [...],
  "default": "tacz:scope_standard_8x"}}`: the default is fitted and zooms with no attachment item (the AUG's pattern;
  the serializer also reads `display_attachment` and `show_icon`). `scope_standard_8x` is TaCZ's scout scope (4.5x/10x),
  not an 8x. Allowed swaps are a `tacz_tags/attachments/allow_attachments/<gun>.json` in our namespace.
- **Creatures can aim and work a bolt.** `PowerWeapons.aim(mob, true)` takes the gun's aimed inaccuracy (a rifle shot
  from the hip scatters 5 degrees, a miss at 64 blocks); after a bolt-action shot TaCZ answers `NEED_BOLT` until
  `PowerWeapons.bolt(mob)`. `DampenerGameTests.aRealLongshotDampensFarBeyondThePistolsReach` shows both, and holds the
  chunks between shooter and target with `LoadedGround.hold` so a 100-block shot is real.
- **Icons of guns built from turned cubes.** `GenerateWeaponTextures.side` leaves out every turned cube, which is fine
  for the pistols but left the AWP frame (octagonal barrel, angled stock) in pieces. `sideTurned` projects each cube's
  corners through its rotation about its pivot (Bedrock stores X and Y negated with X mirrored; Blockbench turns X, then
  Y, then Z) and fills their outline; `Model.mount` adds an attachment (the scope) at a bone such as `scope_pos` for the
  icons only. It is opt-in so the older guns' icons stay byte-identical.
- **A jammed gun is a status, not a flag.** Electrokinesis's Dead Trigger puts `ModItems.JAMMED` on whoever holds the
  gun; `TaczLink` cancels its shot, fire and reload events on both sides while `Jamming.jammed` says so. Any new way
  to stop a gun is one more branch in `Jamming`, not a second check in `TaczLink`.
- **Sylar catches the swept bullet before TaCZ's damage callback.** `story/sylar/SylarProjectiles` checks the full
  next-tick segment, ordinary projectile impacts and `TaczLink`'s guarded damage hook, because a fast TaCZ round can
  cross his catch volume in one tick. Hold the actual projectile for 12 ticks with `TemporalProjectilePayload`, then
  return it with Sylar as owner. A field, a power that silences him, staggering or death release it on its original
  course; test the whole swept segment against cover before catching.
- **No bullet reaches Sylar in any fight, a Nullifier's included** (the user, December 23, 2026). The sweep alone let some by:
  `AABB.clip` finds nothing for a round fired from inside the box, 32 is the most he holds, and TaCZ tests a moving
  target's box five steps behind where it is (`HitboxHelper.getFixedBoundingBox`). So `TaczLink` also asks
  `SylarProjectiles.stops` when a round is about to land, whatever the geometry said. TaCZ throws a round away after a
  hit even when `EntityHurtByGunEvent.Pre` is cancelled, so there it is knocked aside, never held; and its `Post` fires on
  a body that took no damage, so being invulnerable never kept a dampener round out: only cancelling `Pre` does.
- **"Dampened, but not by a gun" is `Dampening.dampenedPastRounds`.** Ask it for a power no round may switch off. If the
  catch asked `dampened`, one round landing in an opening would let in every round after it.
- **A game test that fires real bullets at a body it has just moved** calls `setOldPosAndRot()` on it first, or TaCZ looks for it
  five teleports away and the round flies through (`InheritanceGameTests.bullet`).

## Reusable patterns from machine power: Helixite and Corona Cells (Trello #248/#249/#250, December 2026)

Players: [helixite.md](../helixite.md). Every machine runs on RF **and** a charged Corona Cell; the mod makes no RF.

- **One place for every machine's appetite:** `helix/MachinePower` holds each `Spec` (battery, intake, RF a tick,
  Corona a job, ticks a Corona lasts), the `Battery`, `waiting(...)` reasons and `pay(...)`. Machines, their screens,
  JEI and the docs read it; never retype a number. A new machine adds a `Spec` and extends `helix/CellMachine`.
- **Pay Corona when a job starts, RF every tick it runs.** A cell pulled half way never strands a job, and a machine out
  of RF just waits. Say why it waits (`no_cell`, `cell_empty`, `no_power`) on the screen and in Jade.
- **A battery's `maxReceive` caps every `receiveEnergy`.** A test that fills a battery with one call silently gets only
  the intake (the centrifuge test failed this way): use `Battery.set(...)`.
- **Structures stock their machines:** `MachinePower.Stocked`; `structure/Blueprint` calls `stock()` on every placed
  one, so the bunker's lab works the first time.
- **Live animations are animated textures** (a strip PNG plus `.mcmeta`) on an `ACTIVE`/`LIT` block state, drawn by
  `tools/generate-machines.py` with the model that carries them ([item-art.md](item-art.md)). The state flips only while the machine really works.
- **A menu built from `ContainerLevelAccess.evaluate` must not return null from the lambda:** `evaluate` wraps the
  answer in `Optional.of` and throws. Return an `Optional` and `flatMap`.
- **Every machine's screen is one console** (`client/screen/MachineScreen` over `formula/MachineMenu`): the name plate, the
  machine's own window, one line that says what it is doing or the one thing it still needs, the inventory, and the power bay (RF
  gauge, Corona gauge, cell slot) always in the same place. A new machine extends both, answers `says()`, `burns()` and
  `window(...)`, and gets a 512 x 512 sheet from `tools/generate-machine-screens.py`, whose numbers match the menu's slots.
  The three that guard a place (dampener, Fallfinder, Sky Shield) share `helix/GuardMenu` and `GuardScreens`; each tells its screen
  up to a few numbers of its own through `own(index)`, and a number over 32,767 must be scaled, because container data travels as
  a short.
- **A gauge's number must be the number its words claim.** The Sky Shield's "Power for %s more shots" was fed the shots already
  fired and read 0 on a full battery. The photograph showed it; no test had read the sentence.
- **Photographs of all of it:** `tools/machines-preview.init.gradle` ([previews.md](previews.md)).
- **A redstone output is read with `getBestNeighborSignal(neighbour)`,** not `getSignal(neighbour, dir)` (which asks the
  neighbour's own block): `HelixMachinesGameTests`.
- **Save what a machine has already done, not only its battery and cell.** The Fallfinder (`MeteorRadar`) kept its sweep count, the
  meteors it had called out and its great-meteor warning in fields it never saved, so every chunk reload paid a fresh
  Corona and sounded every alarm again. `MeteorRadar.Entity` saves them; meteor numbers start again after a restart, so
  a saved id counts only if a meteor with that id still lands at the saved spot, and the warning is keyed by the time
  the great meteor is due, not a flag that a reload or a new night could leave stale.
  Test: `HelixMachinesGameTests.aReloadedRadarNeitherPaysAgainNorCallsTheSameStarTwice`.
- **Over-exertion is not a blow.** `OverexertionService.harm` sets health to its target whatever soaked the hit, so
  anything that soaks or banks damage (the Eclipse armour's Corona, Take Everything's kept third) must skip
  `OverexertionService.DAMAGE`, or it pays for nothing (or banks free damage). Tests:
  `EclipseArmourGameTests.itsCoronaSoaksBlowsBeforeHealthButNotHungerOrHazards`,
  `AbsorptionGameTests.takeEverythingDrinksBlowsButNotTheBodysOwnStrain`.
