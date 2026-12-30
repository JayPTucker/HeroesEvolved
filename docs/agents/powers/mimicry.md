# Empathic Mimicry: notes for agents

Whatever you see done, you can do (`mimicry/`, `client/effects/setpiece/MimicArt`, `MimicFigures`, `MimicThread`, `gui/screen/MemoryWheelScreen`). **Read this
before adding any power with an ownership gate:** being somebody needs `MimicryService.isBorrowing` for it. What the player sees:
[empathic-mimicry.md](../../empathic-mimicry.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## The rework of December 29, 2026 (read this first)

The power was made again on 2.0's kit. The borrowing engine stayed: you're near somebody, you've got theirs, and your five keys are their five keys. What's new
is **being yourself:** five keys of your own, pressed six ways, all about whoever's in front of you. The design and its reasons are
[empathic-mimicry-rework.md](../../empathic-mimicry-rework.md). It is still an **old world power** ([1.0-powers.md](../1.0-powers.md)): `newpower/Remade` lists it,
and it climbs to Level 20 with three branches (Mirror, Memory, Heart).

**Its keys are two things.** The slots are still `mimicry_echo_1` to `5`. Somebody else's power on the channel, and they're that power's moves. Nobody on it
(`MimicryService.channel(p)` is null), and they're `mimicry_copy_that`, `mimicry_feel`, `mimicry_in_step`, `mimicry_likewise` and `mimicry_all_together`. One
question tells which: `MimicryService.themselves(p)`.

**Gone with it:** Set Levels and everything that hung off them (`MimicSets`, a tree, a class and a Super for each copied power, the arrows on the Build page, the console's
sets panel). A borrowed move opens at the empath's own Level.

| What | Where |
| --- | --- |
| **The rule:** what's just been seen | `Glimpse` (who, what, how they pressed it, for how long), `Glimpses` (`did` writes one down, called once for every press that went off; `bright` is the one they'd do), and what ordinary creatures do: **`Seen`** |
| Doing it | `Copies.play` (runs somebody's real move for a press, whoever's power it is), `MimicryService.Loan` (the power's theirs for as long as the move needs), `MimicMoves.press` to each of the five |
| The five moves by press | `Copies` (Copy That), `Feels` (Feel, and what they're about to do), `Alongside` (In Step), `Likewise` (guards), `Everybody` (All Together) |
| **In step** | `InStep`: every move anybody makes goes past it, and two within ten ticks are one |
| Threads, lending | `Threads` (who's tied to whom), `MimicryService.Loan` and its `Out` (one of your four, given away for a bit) |
| Everyone I've Met | `MetEveryone` (its `Reserve`), and `MetEveryone.quiet` for afterwards |
| Everybody they've ever learned from | `Met` (saved), read by I Remember You and the console |
| The tree and its actives, the Ultimates | `MimicSkills`, `Chorus`, `MimicUltimates` |
| Getting about, none of it on the tree | `MimicTravel` (Keep Up, Come Along, Same Feet and its `Way`s) |
| Hidden techniques, two friends | `MimicHidden`, `MimicPartners` (Relay with Superspeed, Spot the Difference with Shapeshifting) |
| The style | `SameAsYou` |
| What a client knows | `MimicMemoryPayload` to `ClientMimicMemory` (the wheel), the `Reserve`, and the pieces themselves |
| Drawing | `MimicFigures` (a person as a gold outline, and the only thing that draws one), `MimicThread` (one thread, and the only thing that draws one), `MimicBody` (what's worn), `MimicArt` (what happens once, the Ultimates and the awakening too) |
| The body | `MimicMotion` (waist, hips, head), `client/MimicPoses` (arms) |
| Tree page, wheel, admin | `gui/MimicCompass`, `gui/screen/MemoryWheelScreen`, `MimicAdmin` (row "Everybody they've met"; the Players page's meet and forget), `MimicCommands` |
| Pictures | `tools/new-powers-preview.init.gradle -Ppower=empathic_mimicry`, scenes in `uitest/MimicryScenes`; the wheel: `tools/mimicry-preview.init.gradle` |
| Tests | see the end |

- **A new power needs nothing here to be copied, if it's on the kit.** `CopyThatSweepGameTests` copies every power's every move, each way it can be pressed, and fails on one
  that does nothing. What it does need is a word in three places if the default's wrong: `Likewise.kind` (what sort of guard is it?), `Chorus.touch` (what does a touch of it
  do?) and `MimicColors`.
- **A new creature worth copying is a row in `Seen`,** and a line at the bottom of it that notices. Nothing in there may break a block, light a fire or hurt a friend.
- **A copy runs the real move, on loan.** A `Loan` marks the power as borrowed until the move's own cast has finished (six seconds, fifteen at most), so every tick that asks "have
  they still got this?" says yes. A move that's still going when the loan ends is ended by its own power's `forget`.
- **A copied move leaves a glimpse marked `copied`,** and Everyone I've Met won't answer one, so two mimics side by side don't go on for ever. In step does count it.
- **Copy That waits for the move, not the key.** Its cooldown is a map from what was done to when (`Copies.WAIT`), 1.5x the owner's.
- **In step looks both ways.** The second of the two is the one that lands bigger, so the first press has to be remembered for ten ticks, and a press in this tick
  must not count as having happened before itself. `Glimpses.did` is the one funnel to it (`InStep.did`): a new way of doing a move that doesn't go through `AbilityUseService` has to call it.
- **Friends are asked by what's allowed, not by their team:** a thread to a player is for `MimicMoves.friend`, everything else is a foe or nobody.
- **An empath who isn't being anybody still owns everybody's reserve.** `ClientReserves` is keyed by entity and power: keyed by entity alone, the worn threads vanished the moment
  they turned into somebody whose own reserve arrived.

### Drawing it

- **Two shapes.** `MimicFigures.draw` is a person (their own skin's shape, in the pose they had when they did it, as an outline), and `MimicThread` a cord between two places. A glimpse, Chorus's
  ring, All Together, the overcharge and the awakening are all the first. Attuning, Feel, lending, Pass It Along, the worn ones and the rope are all the second.
- **A figure's pose is `ArmPose` plus an age,** worked out by the same code that poses a player, so anything anybody can do, an outline of them can as well.
- **Gold is watching, ivory is in step, and a copied move is never tinted.** Its own power draws it.
- **By day a thread needs to be dark at the edge, not brighter.** Additive gold on a noon sky was nothing at all. The cord is drawn solid, and its glow goes down as the sun comes up.
- **Everything fades near the camera** (`(distance - .8) / 1.6`), or a figure stepping into you fills the view with gold.
- **A guard is a weave with a faint fill between the threads.** The threads alone couldn't be seen past at noon.

### How their body moves

Somebody watching, who's a shade late. Four families: **the watching** (the head tips to one side, and the weight shifts just before the other person's does), **the copy** (theirs,
exactly; there's no gesture for it, the server shows theirs), **the mirror** (theirs, the wrong way round) and **the two of you** (one move with two people in it). As themselves, at rest, they take up the stance
of whoever's nearest (`MimicHidden`'s idle).

- **The copy is the other power's own gesture,** so nothing here may look like a cast of its own. The mimic's gestures are what's either side of it: noticing, taking it, giving it back.

## The borrowing engine (what stayed)

- **Borrow a power by running its real actions.** `MimicryService.borrowed(definition, select, echo, refusal)` wraps the copied power's own `AbilityAction` and calls it inside
  `invoke(...)`, which marks the call as borrowed. **Every power has one gate that says owner or borrowing** (`NewPowers.wields` for the kit's, `SpeedService.runs`, `SpaceTimeService.wields`, `SonicService.singer`, `MimicryService.isBorrowing(player, power)` for
  the rest); a tick that asks only "is this the owner?" stops a borrowed run the tick after it starts. The owner's own extras still ask the owner question on purpose. Turning into somebody else, logging out or
  changing dimension runs `forget`, which ends every held borrowed action.
- **A move with an input of its own (no key) is the easy one to miss:** ask `MimicryService.hasInnate`/`innate` ([flight.md](flight.md), "Barrel Roll is an innate node").
- **`MimicryService.channel(player)` is the one question for "who are they being?"** and `borrower` for "do they borrow at all?" Never read the memory for it.
- **Two questions for a borrowed move's level.** `unlockLevel(player, power)` is what it opens: the empath's own Level. `workingTier(player, power)` is how strong it runs: one below their own, or their own with Overcharge, and a
  held move keeps the one it began with. **A service that scales with level asks `workingTier`, never `getLevel`,** for anything somebody could be borrowing. A store the player keeps (Shapeshifting's shapes) reads their own Level, or it
  deletes what they already had.
- **Stopped time doesn't end a borrowed construct.** `isBorrowingConstructPower` asks `PowerRules.canActHeldInTime`, not `canAct` ([time.md](time.md), "Joining someone else's time").
- **One question: who has a power.** `MimicryService.imprintOf(mimic, entity)` answers for players, gifted villagers, the meltdown villager and bosses. A new powered NPC is one more branch there.
- **Menus can show a proxy's target.** `PlayerPowerSyncService` asks `MimicryService.shown(player, action)`, so the key list and HUD say "Skyburst". Resync the loadout whenever the channel changes (`MimicryService.sync` does).
- **Resource rings: one question, `ability/PowerResources`,** for both sides: their own power, or one they carry whose `copies` flag says the server keeps it for a copy. A new resource gets a row there; never write another "owns X" check for a ring. Its upkeep has to run
  for a borrower too (`HydroEvents.playerTick` and `borrowedTick`).
- **A copy never costs less, or comes back sooner, than its owner's move.** The table holds the tax (`copy_energy` 1.2, `copy_cooldown` 1.5, set in `tools/balance.py`), and `MimicryService.copyTax` says when it's lifted: Peter's Burden, or Kindred Echo near whoever it came
  from. Round with `Math.ceil(cost * tax - 1e-9)`: 10 x 1.2 is 12.000000000000002.
- **Four at most, and a full memory asks.** `keepCapacity` is 0, 1, 2, 3 (`KEEP_LEVEL` 6, `SECOND_KEEP_LEVEL` 10, `REMEMBER_LEVEL` 15), and the near one makes four. A touch with no room never pushes anybody out. `fit` trims an older, bigger memory on login only: `remember` keeps
  powers as if at a tier's Level (tests, commands), so trimming every tick would undo it.
- **Being yourself is a wheel slot, not an empty wheel.** `beYourself` clears the channel and leaves the memory alone. New mimics start there; older saves start as whoever they were being.
- **A small cost that isn't a move: `PlayerEnergyService.spend`,** which takes it without the recovery pause. **A passive that refills stamina belongs in recovery** (`MimicryService.empathy`, added by `PlayerEnergyService.currentRegeneration`), not in a `restore`.
- **The take is quiet unless it's a choice.** `MimicVisuals.imprint` adds .5 to the piece's scale for one nobody asked for, and `MimicArt` draws it small. Being near somebody takes theirs again and again.
- **Two numbers in a piece's scale.** An attunement sends `colour index + progress`; a touch adds 32. Colours are in `MimicColors`, shared by both sides.
- **A saved roll on an entity.** Gifted villagers roll once in `EntityJoinLevelEvent` and save `heroesevolved_gift` and `heroesevolved_gift_rolled`, so a reload never rolls again.
- **What only the mimic should see goes to them alone** (`MimicMoves.privately`): Sense Powers' rings, the outlines Feel draws.
- **An older save needs nothing done to it.** A node that's gone costs nothing (`SkillCatalog.spent` only counts nodes that exist), so its points are back by themselves, and whatever the old sets saved is no longer read.

## Tests and photographs

- `MimicKeysGameTests` (every press), `CopyThatSweepGameTests` (every power's every move, copied), `MimicAroundGameTests` (travel, style, hidden techniques, partners), `MimicTreeGameTests` (evolutions, Chorus, Supers), `MimicSkillGameTests` (the older actives), `MimicryGameTests`
  (what's carried, the wheel, a full memory), `BorrowedMoveGameTests` (moves run through the engine and then their own power's tick), `EchoParityGameTests` (every key of every power, owner against borrower), `MimicBalanceGameTests` (tax, switch, passive), `MimicGaugeGameTests` (rings),
  `PowerCompatibilityGameTests`.
- **A friend has to be somebody real.** Use `new NewHero(h, power, level, true, …)`: fake players have no presses to copy.
- **In the preview the mates aren't real players,** so their moves are sent by `uitest/mimicry/MimicPreviewLink`, which shows the pieces itself.

## Admin

`/heroesevolved mimic status|release [targets]` and `gift <power>` (`MimicCommands`), the console's row on Events (`MimicAdmin.STARTS`), and on Players **meet** and **forget** for one power (`MIMIC_MEET`, `MIMIC_FORGET`), which wait for somebody who's offline.
