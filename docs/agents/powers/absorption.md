# Power Absorption: notes for agents

Arthur Petrelli's hand on someone's heart (`absorption/`, `ability/types/AbsorptionAbility`). Built December 7, 2026
(Phase 3a of the "gaining and losing powers" work, alongside the Shanti strain in [formula.md](../formula.md)). What
the player sees: [power-absorption.md](../../power-absorption.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## Where it stands

**Still in development** (`ModAbilities.IN_DEVELOPMENT`): an admin can give it, but the Eclipse, the Formula, gifted
villagers and retired-power swaps never roll it, and the catalog tests that expect a finished tree and classes skip it.
What it has now: the Absorb key (sense, draw, let go), Taken I to IV, the world record of who holds whose power, the
victim's dampening, the reclaim on death, admin controls, a Guide line (`guide.heroesevolved.combat.9`), balance rows
and tests (`absorption/AbsorptionGameTests`). **Phase 3b, still to build, in the kit-design checklist's order:** its skill
tree in `skill_trees.json` (with `SkillCatalog` routing and Evolution trial), three classes with Ultimates
(`AbsorptionUltimates`, `combat/UltimateTable`), three finishers (`Takedowns.FINISHERS`, `FINISHER_POWERS` in
`balance.py`), `PowerSounds` rows, an awakening `Spec` in `PowerIntroService` (the two `intro.heroesevolved.power_absorption`
lines are written), its own gestures on the rig (`absorption/AbsorbMotion`, `ABSORB_*`; it borrows `MIMIC_ABSORB`,
`MIMIC_SHIFT` and `MIMIC_SENSE` now), its own art (`client/effects/setpiece/AbsorbArt`; it borrows Mimicry's Absorb
Pain thread and Overcharge flare now, tinted by `MimicColors`), a HUD tile for the held power, and a preview. Then take
it out of `IN_DEVELOPMENT` and add it to `SkillTreeGameTests.POWERS`.

## How it is built

- **One question for borrowed keys: `MimicryService.channel(player)`.** An empath's channeled set or an absorber's held
  power; null for everyone else. Every place that asked `isMimic(p)` and then `memory(p).current()` asks this now
  (`Elements.power`, `BossLocks`, `FightingStyles.borrowed`, `Takedowns.powerOf`, `CryoTechniqueService`, `PowerSounds`,
  `TimeFlow.speedster`, `TimeVeil.movesInTime`), and `MimicryService.borrower(player)` answers "does this player borrow
  at all" (the Charge and Core drains). The ownership gates (`isBorrowingFlight`, `isBorrowing(power)` and the rest)
  and `carries` ask it too, so a taken power's held moves (a flight, a beam, a ride) work for an absorber exactly as for
  an empath, with no new gate in any power. **A third borrower adds a branch to `channel`, never another gate.**
- **Taken keys are Echoes.** `MimicryService.echo(path, copiedSlot, unlock, refusal)` builds a borrowed key named
  `path` that performs `copiedSlot` of whatever `channel` names; Mimicry's five Echoes are the same call. For an absorber
  `cast` runs the move at the absorber's own tier (`borrowTier`: their Power Level's tier, not a Set Level), always at
  full strength, with no copy tax and no copy cooldown (`copyTax` and the cooldown scale are 1 for a non-mimic).
  `echoLock` measures each move against that tier, so a Level 1 absorber holding a Level 20's Pyrokinesis uses only its
  Level 1 moves. The balance table passes the copied move's balanced cost through (`passthrough=True, copy=(1, 1)` in
  `balance.py`).
- **The world keeps who holds what (`absorption/Absorbed`, a `SavedData`),** not the absorber's attachment: a victim who
  is offline when it is taken, or when it comes back, is answered the moment anything asks. `AbsorptionService.taken`
  is true only while the victim's assigned power is still the one taken (a power woken since is theirs).
- **The victim is dampened, not stripped.** `Dampening.dampened` has a branch for `AbsorptionService.taken`, so every
  gate that respects dampening (keys, held powers, passives, Mimicry's imprint) goes quiet, and the power, its Level,
  skills and class stay on them for when it comes back. `AbilityUseService`'s refusal names who holds it. A creature's
  gift (a gifted mob: `GiftedMobs.cleanse`; a gifted villager: `GiftedVillagers.give(null)`) is simply gone, as the
  Shanti strain's loss does it.
- **The draw is held on the server tick with its `ServerPlayer`** (`DRAWS`), as the rules say, so it runs for game-test
  players. It pays the table's `drain` each tick (`PowerBalance.scaledDrain`), breaks on a blow (`LivingDamageEvent.Post`),
  past `BREAK_REACH`, out of sight, when the target turns quiet, or when the key is let go (`release`). Who can be
  drawn is Mimicry's own `imprintOf`, less Sylar's and a meltdown villager's radiation (`imprint`); players obey PvP.
- **What comes back when.** `letGo(owner, why)` is the one way a held power leaves: Shift + Absorb (`deactivate`, free,
  before cooldown and stamina as every ending is), taking another (`returned_for_new`), losing Absorption
  (`onRevoked` → `revoked`), being killed by the victim (`death`, `reclaimed`), or the admin's Give back
  (`returnTo` for a victim whose holder is offline). Killed by anyone else, the absorber keeps it.
- **The client learns the held power from `AbsorptionPayload`** (`network/ClientAbsorption`), so `ClientPowerState.carried`
  includes it and a taken Charge or Core shows its ring (`PowerResources.usable` accepts an absorber as it does an empath).
  The keys' names and icons come with the power sync through `MimicryService.shown`.

## Reusable patterns

- **Tap, hold and Shift on one key without a timer.** Absorb decides on the press: someone with a power under the
  crosshair starts the draw, nobody there senses, Shift lets go (`deactivate`). The crosshair filter only aims at bodies
  that could have a power (players, Sylar, gifted mobs and villagers), so a tap at a cow still senses. This avoids
  Blood Gift's tap-versus-hold wait (`RegenSkills.pressGift`) when the two uses differ by what is in front of you.
- **Test hooks that skip a wait go through the same refusals** (`takeAtOnce`): a test that wrote the record directly
  would pass with the PvP and cooldown checks broken.
