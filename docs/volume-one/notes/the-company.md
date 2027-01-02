# The Company: notes for agents

Volume One's, moved here when it was taken out (January 2027). The classes it names are in commit `73bb94f4`; how to bring
them back is in [the overview](../README.md#bringing-something-back).

## Reusable patterns from the Company noticing players

An attention meter per player (`company/CompanyAttention`, overworld `SavedData`) and three operations it sets off
(`company/CompanyOps`: `Investigation`, `Convoy`, `Raid`). Built November 2026. What the player sees:
[company-notices.md](../company-notices.md).

- **Feed a meter from the two places everything already passes through.** Every successful activation ends in
  `AbilityUseService`, which now calls `CompanyAttention.seen(player, action, cost)`, and every village event ends in
  `VillageMemory.record`, which calls `CompanyAttention.deed`. "Big" is the stamina the move actually cost (30 or more),
  so the balance table decides what is loud; no list of loud actions to keep up to date. A new source of attention is a
  call to `raise`, never a second meter.
- **Seen means seen.** Witnesses are villagers awake, within 32 blocks, with `hasLineOfSight`; a hidden player
  (`CompanyAttention.hidden`: invisible, or Invisibility's cloak) has none. Only the overworld counts.
- **Decay from the last time it rose, by game time,** so offline players' files fade too and a test can age one
  (`CompanyAttention.quiet`). `set` doesn't count as being seen: a test that sets a value and waits 30 seconds sees it
  drift down, so long tests `raise` instead.
- **Agents on an errand are the same entity, with one tag.** `CompanyOps.AGENT_TAG` turns on `CompanyAgentEntity`'s
  `ErrandGoal` (walk to `walkTo`, or stand still facing `face`, with MOVE and LOOK flags so stroll and look-around goals
  can't pull him off mid-question) and sends `wouldStop` to `CompanyOps.stops`, the operation's own rule. Any fight comes
  first (the goal yields while he has a target). Errand agents get 32 blocks of follow range, or targets past 16 are
  dropped. `GunGoal.start` draws from the hip, so a holstered investigator who is attacked doesn't show two guns.
- **Operations aren't saved; their people carry tags.** An agent tagged but not in a live operation is turned away when
  it joins (a chunk, a restart); a prisoner tagged but not live is let go. Everyone an operation spawns is added to
  `CompanyOps.LIVE` before `addFreshEntity`, or the join check cancels them.
- **Operations keep their `ServerPlayer`**, not a UUID, and pending investigations too, so game-test players work.
  Scheduling that walks the player list (`consider`) takes the time of day as an argument (`consider(p, timeOfDay)`), so
  a test never has to change the world's clock.
- **A convoy is one point on a line.** Its middle moves at a fixed pace along a straight heading and waits for the
  Suppressor and the prisoner; every member walks to a slot round it (`Convoy.slot`). The prisoner is walked through
  their brain's `WALK_TARGET`, set every five ticks so their own schedule can't win. Ground for a slot comes from
  `CompanyOps.ground`: from two blocks above, down to a floor with headroom, or up out of solid ground (the heightmap
  answers a test arena's ceiling).
- **A Suppressor is a dampening field that walks.** `Dampening.dampened` asks `SuppressorField.suppresses`, so a convoy's
  prisoner (or any gifted mob near a Suppressor) has no power, with no new check in `GiftedMob`.
- **Reward from what is there:** agents' gear (`PowerWeapons.ammo` for taser cartridges and Dampener rounds,
  `PowerWeapons.gun(DAMPENER_GUN)`) is empty without TaCZ, so `CompanyOps.drop` skips empty stacks; no new items, nothing
  for JEI or Jade.

### The Company's drones (December 2026)

Trello card 208 called the Company visits dull: a man walks in, talks, walks out. Every operation now sends up drones
(`company/CompanyDrone`), and each visit has a way to play it other than a fight: shoot the investigator's drone down (he
files half as much), lift his notebook from behind (the Company File, -10), catch a convoy unawares (a stun), and stay
out of a raid's searchlights or be marked. Tests: `CompanyDroneGameTests` (`py -3 tools/test.py company`). Photographs:
`tools/company-drone-preview.init.gradle` (`uitest/CompanyDronePreview`, flag `heroes.preview.companydrone`, 13 shots
into `build/company-drone-preview/screenshots/`: close and from under by day, over the village, the file's three pages,
the raid's searchlights and a pool, caught, shot down, falling, the wreck, the convoy).

- **A drone is a flying mob drawn as shapes, and its operation owns it.** `CompanyDrone` is a `FlyingMob` (not saved,
  `NoopRenderer`) steered by a mode (`orbit`, `sweep`, `track`, `recall`); `CompanyArt` draws every drone a client has
  (`CompanyDrone.client()`, a weak set each drone joins on its client tick) in the live set-piece passes, one frame per
  drone like `Canvas.box` turns its corners. Only `Op.launch` spawns one; `Op.finish` recalls them all and
  `Op.droneDown` tells the operation one fell. Every distance lives in `CompanyGeometry`, which the art reads too (the
  pool's drawn radius is `inPool`'s).
- **What a drone sees is one question,** `CompanyDrone.sees`: within `SIGHT` and in a clear line; with its light on, only
  in its pool or within `UNDER`; never anyone `CompanyAttention.hidden`, invisible or creative. Operations ask
  `Op.eyesOn`, and an investigator's camera counts as his eyes in `powerUsed`.
- **A synced world position far from the origin needs an anchor.** The searchlight's pool was a `VECTOR3`, and at the
  game-test arena's x of 9.9 million a float rounds to whole blocks, so the pool's edge failed its test. It is now a
  `BLOCK_POS` anchor plus a small float offset (`CompanyDrone.beamTo`/`beam`), moved when the point strays 64 blocks.
  Copy it for any synced point that isn't an entity's own position.
- **A flying mob has no gravity, and vanilla removes the dead after a second,** still in the air, with its loot popping
  out there. A wreck that falls: override `travel` while `isDeadOrDying` (your own fall), override `tickDeath` to break
  up on `onGround`, in water or after a cap (`WRECK_TICKS`), and keep the source from `dropAllDeathLoot` to drop it
  then.
- **A thing in the air is a boss lock.** The drone is `BossLocks.Lockable` (`OUT_OF_REACH`), so aimed powers answer it
  through `answered`, and `factor` keeps every plain blow, shot and arrow at full: `max(1, hitFactor)`, because the
  table's `PLAIN` is 0.5 (meant for a rock in the sky, not a fragile machine).
- **Sleight of hand asks "unseen".** `Investigation.unseen`: hidden, held in stopped time, stunned (`Stun.held`) or
  behind him (his look against the line to you, under `BEHIND`). A right-click on an operation's agent goes through
  `CompanyOps.reach` (`EntityInteract`, cancelled with `SUCCESS` so nothing else answers it).
- **A convoy's "seen coming" is not its warning.** The drone spotting someone sets `spotted`, not `warned`: the warning
  ("Company business. Keep walking.") still has to come at 14 blocks, and the ambush stun needs both false.
- **Drone tests need `skyAccess = true`,** or the heightmap reads the arena's lid and the drones fly above it.
- **An operation waits for its chunks** (`CompanyOps.prepare` refuses the first call and holds a ticket while they
  load). A preview that force-loads a village and starts a convoy in the same tick gets null: start it a second later
  and retry (`CompanyDronePreview`).

## Reusable patterns from door knocks (December 2026)

Two agents knock on a player's door by day and ask whether they've seen anyone doing anything odd (`company/Canvass`,
kind `CANVASS`); what the Company has written down lives in `company/CompanyRecords` (overworld `SavedData`: doors,
names given, people detained) and comes out as the lead's **Canvass Log** when he is killed. What the player sees:
[company-notices.md](../company-notices.md), "At your door". Tests: `CanvassGameTests` (14, each in its own
`company.canvass.*` batch, in a plank hut with an east door built by the test). Photographs:
`tools/canvass-preview.init.gradle` (`uitest/CanvassPreview`, 13 shots, [previews.md](../../agents/previews.md)).

- **Who is asked is one question,** `Canvass.eligible`: anyone Noticed, anyone named to the Company, and anyone whose
  bed is within `NEIGHBOURS` (96) of a site the Company watches (`CompanyAttention.watchedSites`) or of an online
  Noticed player's home, power or not. Never Hunted (a raid comes instead). The admin row reads the same method.
- **A visit is scheduled on the calendar, not ticks.** `File.knockDue` is a `Days.clock` time: planned a quarter to a
  day and a half after a player first becomes eligible, then 5 to 8 days after each visit (2 to 3 after a threat, an
  unanswered door or nobody home). `consider` resets a past due time to "unplanned" while a player is ineligible, so a
  player who becomes Noticed after a month isn't knocked on that minute. Housemates within `SHARED_HOME` share a visit
  and its next date.
- **Words are capped below Watched.** What is said at a door (`TIP`, `THREAT`) goes through `CompanyAttention.hearsay`,
  which never lifts anyone past `HEARSAY_CAP` (just under Watched): a rumour can bring a knock, never a raid. Deeds
  (hurting or killing an agent, Company property found) use `raise` as before.
- **Find the front door by the roof.** `Canvass.door` scans for door lower halves near the bed; a front door has one
  side open to the sky (`Blackout.roofed`), and failing that the outside is the side farther from the bed. No door at
  all (a bed in the open, a cave) and they walk up to the player instead. The outside cell must be standable.
- **Knock with the door's own sound** (`getSoundType().getHitSound()`, three raps a cycle), so an iron or bamboo door
  sounds like itself; answering is standing within `TALK` of the lead with a clear line, or using him.
- **A choice is one method tests call.** Every answer goes through `Canvass.choose`; `decide(answer, target, story)`
  lets a test pick without the dialogue screen, and `Dialogue.start`'s `onEnd` makes walking out of the box an answer
  (`SILENT`). Claire and Sylar are `STORY_NAME`: neutral, no search, no credit.
- **A search takes only Company property** (`Canvass.contraband`: Helixite, Nullifiers and Longshots, dampener rounds
  via `PowerWeapons.isAmmo` and `TaczLink.ammoId`, books marked as Company paper). The searchers open a container's lid
  for `LOOK_TICKS`, take into `evidence`, and drop all of it when killed; the player is told what went.
- **Dress an agent before he is in the world** (`Op.spawn(role, at, yaw, dress)`). The door partner was created holding
  his Glock, then given the Nullifier and holstered in the same tick: his hand was empty on the server, but a living
  entity sends a hand only when it differs from the last tick's, and empty matched empty, so every client drew the Glock
  held out in front of him for the whole visit (it looked like aiming). Found by photographing it, not by a test: the
  preview now checks the hand the client sees.
- **Who is in a raid is one question:** `CompanyOps.kind(p)` is the subject's own operation, or RAID for anyone else
  `Raid.around(p)` finds within `REACH` of the home. The raid tells everyone within `GONE` every second and once more as
  it finishes (`tellAround`; `CompanyAttention.sync` sends only changes), and the client's ring and the raid's music
  (`client/sound/RaidMusic`, [audio.md](../../agents/audio.md)) both follow it. Test players out of reach go straight up, not out to
  the side, where they stand in a neighbouring test's arena (its raid counted one and brought a fourth agent).
- **A notebook isn't a gun.** `CompanyAgentEntity.standDown` holstered whatever was in the main hand, so the lead's
  writable book went to his hip; it now holsters only a TaCZ gun with the hip empty. `carryNullifier` puts a Nullifier
  on an agent; `GunGoal` fires it first at the gifted (`CompanyAgentEntity.gifted`) until `Dampening.dampened`, then the
  Glock. `menace` draws and aims without firing.
- **Hurry for tests and admins:** `Canvass.hurry()` moves a visit to its next stage (walk → at the door; knocking →
  the last knock), as `Salvage.hurry` does.
- **Admin row:** company, button "Door knock" (`CompanyCommands.startFor("knock")`: at the bed if within 64, else where
  the player stands) and a status line from `AdminEvents.doorKnock` (a visit's stage, or the next knock in days and
  whether someone named them); cancel calls it off through `CompanyOps.callOffAll`. Command:
  `/heroesevolved company knock [player]`.

## Reusable patterns from the combat raid (December 2026)

The Hunted raid comes in waves of kitted agents who fight from cover (`company/Raid`, `Squad`, `RaidTactics`, `Cover`,
`FieldTech`, `RaidPylons`, `Breacher`, `Flashbang`; numbers in `CompanyGeometry`, "the combat raid"). What the player
sees: [company-notices.md](../company-notices.md), "The raid".

- **Waves are one raid, not four.** `Raid.WAVES` lists each wave's kits; `spawnWave(n)` brings one in from a quarter
  turn round the house (`sideFor`), at the first wave's distance, so a test's or preview's raid started with its own way
  in keeps every wave inside its arena. A wave down starts `lull`; `coming()` still checks dawn, the subject down and
  leaving during it. `lastWave()` (tests, previews) and `nextWave()` (admin, `/heroesevolved company raid wave`) skip
  ahead; tests that used to kill "every agent" call `lastWave()` first.
- **A kit is not a role.** `Role` (GUARD, SUPPRESSOR) is synced and drawn; `CompanyAgentEntity.Kit` (RIFLEMAN,
  NULLIFIER, BREACHER, FIELD_TECH) is server-only, saved, and set by `kit(...)` in `Op.spawn`'s dress step (before he
  joins the world, or clients see the Glock). `reach()` and `burst()` follow the kit.
- **Cover is pure geometry** (`Cover.find`/`holds`/`hidden`): a standable block whose crouched chest
  (`CROUCH_CHEST`) the threat's eyes can't see, with a place to shoot from (the same block if his standing eyes clear
  the wall, a neighbour otherwise). Candidates are scored cheaply first, then only the best 80 get clips. The crouching
  box is `CROUCH_HEIGHT` tall (`getDefaultDimensions`), so cover really stops bullets; the renderer sets `crouching`
  from the pose.
- **Arrive by block, not distance.** A path stops about half a block short of a block's middle, so "within .45" was
  never reached and the agent stood forever: `RaidTactics` counts him there when `blockPosition()` is the cover's
  block, and walks the last step with `MoveControl.setWantedPosition` (`walk`).
- **The squad shares one answer each:** `Squad.taken` (no two in one spot), `mayRun` (half at most), `flanker`, and
  `unseen`/`still` (counted from `Raid.coming` every tick, reset only after `Squad.FOUND` ticks of sight, so the agent
  who finds a hider has a second to throw before the count resets).
- **The gun goal asks the tactics.** `GunGoal.tick` calls `RaidTactics.tick(...)`, which moves him and says whether
  he may fire; `fired()` after a burst puts him back down; `struck()` from `hurt` drops him at once. Reloads finish
  wherever he is. Agents without a squad keep the old stand-and-shoot.
- **A job with its own reach picks its cover by that reach.** A field tech fighting from a rifleman's cover (about 11
  blocks) never came inside `PYLON_REACH` (10) to kneel, so in the preview he set no pylon at all. `RaidTactics.open`
  now gives a tech still carrying a pylon cover within `PYLON_REACH - 1` (best 7) and closes him in while strafing;
  `aFieldTechFromAfarComesNearEnoughToSetHisPylon` holds it. Give any new job (a medic, a demolitions man) its range
  the same way.
- **A placed block a raid owns** (`RaidPylons`): registered by position, removed when the raid finishes, and the block
  entity's `company` flag removes it on its own tick if no live raid owns it (a restart). Break, explosion and four
  player hits (`PowerWeapons.hitBlock` for bullets, `ProjectileImpactEvent` for arrows, bullets skipped there) all
  drain it first, so it always drops empty. Draining the RF was not enough: `fill` used to seat a full Corona Cell in
  every deployed pylon and `onRemove` dropped it, so each pylon paid out a free full cell, a player could swap a spent
  cell for it on a live one, and a Range Upgrade fitted to one vanished with the raid. A `company` dampener now gets
  no cell, drops none and refuses cells and upgrades (`AbilityDampenerBlock.refuse`): whatever the enemy's kit holds
  must be the enemy's. Test: `DampenerGameTests.aRaidPylonTakesNoCellOrUpgradeAndLeavesNothing`.
- **A thrown thing on a fixed arc:** `Flashbang` moves a no-gravity `ItemEntity` along its own parabola for
  `BANG_FLIGHT` ticks (exact for tests), then drops it; `Flashbang.clear` checks the same arc before a breacher throws.
  The ring fills by `CompanyGeometry.bangRing`.
- **Goals at priority 0 interrupt the gun goal** (`FieldTech`, `Breacher`); one at the same priority as a running goal
  never would. A goal registered in `registerGoals` runs before the subclass's field initialisers: leave the field
  holding it (`fieldTech`) without an initialiser.
- **Wait a tick for the Suppressor's quiet.** `SuppressorField.update` runs in his `aiStep`, so a test checks
  `suppresses` a tick or two after the wave that brings him.
- **Test players near other tests add men:** a wave counts every other survival player within `REACH`, and other
  tests' players can be that close in a full run. Check at least the base count.
- **Admin row:** company, button "Next raid wave"; the status line adds `Raid.describe()` for a raid the player is in.
- **Photographs:** `tools/raid-preview.init.gradle` (`uitest/RaidPreview`, flag `heroes.preview.raid`).

## Reusable patterns from capture: downed, cuffs and a player held in a camp (December 2026)

Players: [company-notices.md](../company-notices.md), "Downed and captured". Code: `capture/` (`Downed`, `Cuffs`,
`Capture`, `CaptureCommands`), the captive mode of `company/Camp` and `company/CampDoctor`, `compat/worn/WornGear`.

- **One question each:** `Downed.downed` and `Cuffs.cuffed`, answered on both sides (the client from `DownedPayload` /
  `CuffsPayload`) so a client never shows a block it didn't place. `Dampening.dampened` and `Jamming.jammed` each gained
  a branch for them; never check cuffs anywhere else.
- **Test players for death and harm must be real `ServerPlayer`s:** a `FakePlayer` is invulnerable, its `die` skips the
  death event and it can't harm players. Copy `CaptureGameTests.player` (a real player with a packet-dropping
  connection and no spawn grace). Real test players aren't ticked by the level, so `Downed` ticks on the server tick
  and keeps each `ServerPlayer`.
- **An agent's `walkTo` only works on an errand** (`onErrand()`: the operation's tag); steer a lone agent with
  `getNavigation().moveTo` (`Capture.tick`).
- **The Company spares the downed:** `LivingIncomingDamageEvent` and `LivingChangeTargetEvent` are cancelled for agents
  and drones, or the agent who came to cuff them kills them first. The question is `Capture.secured` (down, or hooded on
  the road; `CompanyAgentEntity.wouldStop` asks it too, so the target goal picks a free player): a hooded captive once
  stayed a target, was downed and cuffed again, and queued a second camp. A camp still to be pitched is matched by UUID
  (`Camp.pendingFor` / `dropPending`), and dropped on respawn and by an operator's release.
- **A respawn keeps the entity id; client sets keyed by id must hear it.** `ServerPlayer.restoreFrom` copies only
  `PERSISTED_NBT_TAG`, so the cuffs' root tag is gone on the new body (`tag(p) != null` was false and nothing was sent),
  and a dead downed player left `Downed.CLIENT` holding the id: the respawned player crawled in cuffs. Sync on death and
  on `PlayerRespawnEvent` unconditionally (`Downed.respawn`, `Cuffs.respawn`), and on `StartTracking` send the state
  either way (a watcher who saw the death far from the respawn still holds the id); test with a recording connection
  and a body given the old id (`CaptureGameTests.dyingWhileDownAndCuffedTellsEveryClientItIsOver`).
- **Keep a mob from dying before `LivingDeathEvent`, not at it.** `Villager.die` lets go of its bed and job site and
  tells witnesses it was murdered, then posts the event; cancelling undoes none of it. `GuardianDown.struck` turns the
  killing blow at `LivingDamageEvent.Pre` (lowest priority, new damage 0) and the death event stays only a fallback.
- **Time a town was unloaded is not time it lived through.** `Mayors.Office.missing` counts only looks 200 ticks apart
  (`lookedAt`, not saved); a timestamp made a mayor in a chunk that loaded a moment after the bell's "gone a day" and
  gave the town two sashes. `Mayors.unseatOthers` keeps one; an MCA body swap is told by its name.
- **A captive's gear lives under `Player.PERSISTED_NBT_TAG`**, so it survives death, and it comes back whenever no camp
  holds them (login, respawn, the camp striking). Never write over gear already held.
- **Other mods' slots go through one guarded class,** `compat/worn/WornGear` (Curios, Accessories, Traveler's Backpack,
  Backpacked's equipped backpacks, by reflection, each with a `broken` flag). Boxes are listed in a fixed order (by slot name) so a slot index finds the
  same box when the gear goes back; anything that can't go back is given loose.
- **Iron bars stop a ray, not an eye.** A guard seeing into the cell asks only distance and facing (`Camp.seesIntoCell`);
  `hasLineOfSight` through bars fails.
- **A puzzle needs a readable window:** the Suppressor paces away from the cell (`Camp.pace`) so the captive can struggle
  while his back is turned.

## From village-events.md (taken out of the live notes, January 2027)

### Reusable patterns from events in the wild (December 2026)

The salvage race (`company/Salvage`), holding camps (`company/Camp`), the fugitive (`travel/Fugitive`) and Isaac's
paintings (`foretold/`). What the player sees: [company-notices.md](../company-notices.md) ("Where the taken are held",
"The salvage race"), [travellers.md](../../travellers.md) ("A fugitive"), [isaacs-paintings.md](../isaacs-paintings.md).

- **An operation of a place has no subject.** `CompanyOps.Op.subject` may be null (a crater, a camp): it then takes no
  player's one-operation slot, `finish` sets nobody's next operation, `subjectGone` is false, and the log says `who(op)`.
  `stops(agent, p)` decides who it fights (a salvage team: anyone within `GUARDING` of the crater while they dig; a
  camp: whoever fought it, or was seen inside). `hurtBy(p, agent)` and `holds(entity)` are the hooks for "someone hit one
  of mine" and "this villager is my prisoner" (`CompanyOps.joined` turns away a `Camp.PRISONER` loaded without its camp).
- **Scenery that must go away is `TemporaryBlocks`.** Each block remembers what was there and comes back at expiry, at
  `restore`, across a restart (chunk attachment) and at server stop. Never `setBlock` scenery an event must take down.
  A whole site goes through `TemporaryBlocks.scenery(level, pos, state, duration[, quiet])`, which builds over any
  ground (not logs, leaves, unbreakable blocks or fluids but water); `MAXIMUM_PLACED` is 12,000 so a camp fits.
- **A site is a blueprint with markers, placed as scenery (the camp, December 2026).** `company_camp.blueprint` is
  drafted by `tools/draft-company-camp.py` (change the script, never the file). `Camp.build` reads every spot the
  operation needs from markers (`@guard`, `@patrol`, `@drone`, `@prisoner`, `@suppressor`, `@cell:gate`, `@cell:bar`,
  `@lamp`, `@sign:*`) through `Blueprint.cells()`, and `CampLayout` holds the numbers the server and `CompanyArt`'s
  floodlight beams both read; `theCampsPlanMarksEverySpotItReads` fails when a marker and `CampLayout` disagree. Place
  solid cells first, then what hangs or stands on them (lanterns, signs, carpets, ladders, buttons), and restore in
  reverse order (`Camp.unbuild`), or a lantern pops off before its post comes back.
- **Level the pad, ease its edge, keep each column's soil.** `Camp.level` brings every column inside the fence to the
  camp's floor and eases the next `CampLayout.FEATHER` blocks out to the land (a rounded lerp), filling with the
  column's own soil under its own surface, or cutting from the top and putting the surface back; it skips water, logs,
  leaves and block entities, and `Camp.suitable` refuses ground rougher than `ROUGH`, a trunk in the fence, or leaves
  over the yard.
- **Find a site's floor with `Camp.land`, not `CompanyOps.ground`.** `ground` finds the first place to stand near a
  height; searched from where someone was taken, in a wood that was the canopy, and after six refused tries the camp
  was pitched there anyway, on the treetops (December 2026). `land` takes the surface without leaves and walks down
  any trunk to the soil. The automatic search and both admin commands use it; tests that place a camp on a chosen spot
  call `Camp.pitch` with that spot (`aCampStandsOnTheLandUnderTreesNotOnTheirLeaves`). Blueprint columns past the fence
  ride the eased ground, so the ruts outside the gate sit on the slope.
- **Clear plants quietly before building over them.** Flowers are `BushBlock`s, not `canBeReplaced`, so a flower left
  on a column that was cut popped as an item and was never recorded; and taking one half of tall grass away with
  neighbour updates turned the other half to air unrecorded. `Camp.clearPlant` clears both halves through
  `TemporaryBlocks.scenery(..., quiet)`, which sets `UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE` (`UPDATE_CLIENTS` alone still
  reshapes neighbours). For the same reason `TemporaryBlocks.melt` puts half of a pair (a door, tall grass) back
  without reshaping the other half: the field office's door, restored upper half first, collapsed its lower half and
  the grass under it was never put back. The camp's blocks drop nothing when broken (`Camp.drops`, a
  `BlockDropsEvent`), so a camp is never a farm for iron bars and sea lanterns.
- **Photograph a site on rolling ground with trees.** `tools/camp-preview.init.gradle` (`uitest/CampPreview`, flag
  `heroes.preview.camp`) raises hills, grass, flowers and trees far from spawn, pitches a camp with its guards,
  Suppressor, drones and prisoner, shoots it by day and night from the air, the road, the yard and the side, then
  strikes it and counts every block that differs from before (it must be 0).
- **A world event that happens far from its cause skips game tests.** A camp 96 to 160 blocks off, or a recovery team
  for a test's meteor, lands in another test's arena. `Camp.taken` and `Salvage.landed` return on a `GameTestServer`
  (as `Growth` does); tests call `Camp.pitch` and `Salvage.start` directly, where they choose the spot.
- **Who helped them is spared.** A pursuit that a player cooperated with (`Pursuit.cooperated`) never targets them; one
  that is `hold`ing (questioning) targets only who fought; a hidden fugitive (`Pursuit.HIDING`) is skipped by every
  agent; one who fights back (`Pursuit.RESISTS`) is fought down to `WORN` health before being taken. `MobMoves.foe`
  makes a good gift a foe of exactly the agents whose pursuit is `after` it, so a guardian fugitive fights back.
- **A party sets its own pace** (`Party.pace()`; the fugitive runs at `Fugitive.RUN`, stops for the dialogue and while
  hiding). A choice made in a dialogue is one method (`Fugitive.choose`) that tests call through `decide`, so a test
  never needs the dialogue screen; `Dialogue.start`'s `onEnd` makes walking away a choice too.
- **Start a conversation close by.** `Dialogue` left anyone more than `Dialogue.REACH` (10) from the
  speaker (it now holds whoever it began with where they stood), so a talk begun at a party's `TOLD` (24) shut the box at once and its `onEnd` sent the fugitive running.
  Met far off, they call out and run up first (`Fugitive.approach`, asking within `ASK`); copy it for anyone who
  starts a talk on sight. Test from across the room (`metFromFurtherThanTalkReachesTheyRunUpToYouToAsk`).
- **Light is drawn in the glow pass only.** A set piece's art runs in every `Canvas` pass; the camp's floodlight
  cones, drawn in the solid pass too, were opaque cream posts. Return unless `c.glow()` (as the drone's
  searchlight does), and fade a beam to nothing at its far end with its end circle square to it (`CompanyArt.beam`).
- **Search for footing from the floor under a roof.** `CompanyOps.ground` looks from two blocks up, so under the
  first camp's canopy it found the roof and a guard stood on it; `Camp` asks from `y - 2` for its guards, the
  Suppressor and the patrol corners (the pens and tents have roofs too).
- **A painting is a locked map.** `Painting.make` creates map data with `MapItem.create`, locks it (`data.locked()`, so
  `MapItem.inventoryTick` never redraws it), writes 128 by 128 colours raycast from the real terrain (`Land` reads
  loaded heightmaps and `MapColor`s, and a coarse generator height where nothing is loaded), and tags the stack with
  `CUSTOM_DATA` (`Painting.TAG`: id, kind, day, hours) that the server (`Foretold.carries`) and the tooltip
  (`client/PaintingTooltips`) both read. A map colour byte is `MapColor.id * 4 + brightness`.
- **Loot for our own chests is a global loot modifier keyed by table.** `IsaacLoot` (registered on
  `GLOBAL_LOOT_MODIFIER_SERIALIZERS`, listed in `data/neoforge/loot_modifiers/global_loot_modifiers.json`) reads a map
  of table id to chance and makes the item from the chest's `ORIGIN` when it is first filled, so the painting shows the
  land round that chest. The ruins' loot tables themselves stay as the generator wrote them.
- **A foretold event waits for a witness.** `Foretold.tick` fires only on its day (or up to `LAPSE_DAYS` after), in its
  hours, with a player within `WITNESS` and the spot entity-ticking; then it calls the event's own start
  (`Meteors.greatAt`, `Travellers.start`, `VillageIncidents.requestAt`), never a copy of it. Tests `hurry` their own
  prophecy and `forget` it after (the list is saved data shared by every test running).
- **Admin rows:** company (Salvage team = `CompanyCommands.salvageFor`, Holding camp = `campFor`; cancel also clears
  camps and teams waiting, through `CompanyOps.callOffAll`), travellers (one button per kind, cancel =
  `Travellers.clearAll`), foretold (Paint a meteor/fugitive/trouble, Due now; cancel = `Foretold.clear`). Commands:
  `/heroesevolved company salvage|camp [hurry]`, `/heroesevolved travel fugitive`, `/heroesevolved foretell ...`.
- **A Company hunt that isn't about attention** is still a `CompanyOps.Op` (`Pursuit`, kind `PURSUIT`), so its agents
  get the errand rules, tickets, the leftover check and the HUD for free. Its subject is the player the family asked.
  Agents need a gap between takes and catch a player with them once a pursuit, or a huddled family went at once and the
  penalty doubled.
- **Recheck a capture target after the previous agent acts.** `Pursuit.tick` walks a snapshot of the family, but an
  earlier agent can remove someone in that same tick. Skip dead or removed targets inside the loop, or both agents
  count the same refugee as taken (`PursuitLifecycleGameTests.twoAgentsCannotTakeTheSameRefugee`).
- **Cuffs after a relog (#279).** Static client timers (`CuffsClient.lastSent`, `pausedUntil`) and server timers saved
  ahead of the clock blocked the struggle after logging back in: both sides reset them when they sit in the future, on
  login, and the server re-syncs at `tickCount == 20` to beat the login race.
- **Walk up from open ground; talk only face to face (#277).** `CompanyOps.ground` takes the first standable cell in a
  column, which can be a cave, a roof or the next house. Agents (`Canvass.start`) and Sylar (`SylarDrain.approach`) now
  start from `CompanyOps.approach`: the heightmap top, under open sky, dry, loaded, within 8 of the goal's height, fanning
  round the wanted angle. Talking asks `CompanyOps.faceToFace`: eye-to-eye and body-to-body sight plus a short path
  (`createPath`, at most `reach * 2 + 3` nodes) when further than 2.5 blocks, so a wall, window or floor is never talked
  through; the no-door call needs sight, and Sylar's "stuck" step-in only lands where the player can see him.
- **Anyone caught goes to a cell (#275).** `Pursuit.take` holds every villager it catches: with a gift through
  `Taken.add` (kept, to come back as an asset), without one through `Taken.held` (a `Person` with a null power, never
  stored, so it never takes an asset's place). `Camp.freedPlain` frees them without a gift or a guard post.

## From skills (taken out of the live notes, January 2027)

- **A Suppressor silences gifted mobs.** `Dampening.dampened` asks `SuppressorField`, so a gifted mob within 9 blocks of
  an awake Suppressor has only its hands, the way a convoy keeps its prisoner quiet
  ([company-notices.md](../company-notices.md)).
