# Power Absorption: notes for agents

Arthur Petrelli's hand on someone's heart (`absorption/`, `ability/types/AbsorptionAbility`). Built December 7, 2026
(Phase 3a of the "gaining and losing powers" work, alongside the Shanti strain in [formula.md](../formula.md)). What
the player sees: [power-absorption.md](../../power-absorption.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

**A 1.0 power: the old world's only.** The systems below are live. Its look and its motion (`absorption/AbsorbMotion`,
`AbsorbArt`) are from before 2.0 and are not a model for anything new; a rework is made the way 2.0's powers are
([1.0-powers.md](../1.0-powers.md)).

## Where it stands

**Built and rollable** (finished December 8, 2026, Trello #239; `ModAbilities.IN_DEVELOPMENT` is empty). It has the
Absorb key (sense, draw, let go), Taken I to IV, the world record of who holds whose power, the victim's dampening,
the reclaim on death, admin controls, a Guide line (`guide.heroesevolved.combat.9`), and:

- **The tree** (`skill_trees.json`, three branches of six: The Hand, The Taken, The Heart, and the Signature
  **Heartstrings** under Deep Breath, `absorption/Heartstrings` on `expansion/Signatures`), routed through
  `SkillCatalog` to `AbsorptionSkills.action`. Its six actives (Heart Grip, Siphon, Unleash, Cast Off, Stolen Breath,
  Nullify) and twelve passives live in `AbsorptionSkills`; every timing is in `AbsorbGeometry`, which the art reads too.
- **Three classes** (`AbsorptionUltimates`: Hollow Out, Take Everything, Transfusion) in `combat/UltimateTable`.
- **No combo of its own;** holding a power, an absorber plays that power's combos (`PowerCombos.wields`).
- **Its own gestures** (`AbsorbMotion`, `ArmPose.ABSORB_*`, first person in `client/AbsorbPoses`) and **its own art**
  (`client/effects/setpiece/AbsorbArt`, every `ABSORB_*` piece, routed in `PieceArt`).
- **An awakening** (`PowerIntroService` `Spec`, `AbsorptionSkills.awaken`), an Evolution trial (draw 15 powers),
  `PowerSounds` rows and its own OGGs (`tools/generate-power-audio.py`, `power_absorption()`), an Amplification row
  (`AmpTuned`: a surge halves the draw, an overcharge takes it at once, then the hand is locked), and balance rows.
- **Tests:** `absorption/AbsorptionGameTests` (the steal) and `absorption/AbsorptionSkillGameTests` (one per active and
  the passives' numbers); Heartstrings in `expansion/SignatureSetGameTests`. It is in `SkillTreeGameTests.POWERS`, `UltimateGameTests`, `UnlockOrderGameTests` and
  `tools/verify-skill-content.py`.

**Photographs:** `./gradlew runClient --init-script tools/absorption-preview.init.gradle` (`-Ponly=heartstrings`
for one scene) stages the draw, every active, Heartstrings and Hollow Out from the side; shots in
`build/absorption-preview/screenshots/`.

The Taken keys' tiles show the held power's moves (names and icons through `MimicryService.shown`), so there is no
separate HUD tile for the held power.

## How it is built

- **One question for borrowed keys: `MimicryService.channel(player)`.** An empath's channeled set or an absorber's held
  power; null for everyone else. Every place that asked `isMimic(p)` and then `memory(p).current()` asks this now
  (`Elements.power`, `BossLocks`, `FightingStyles.borrowed`, `PowerCombos.wields`, `CryoTechniqueService`, `PowerSounds`,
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
- **A silence you can still undo yourself: `Dampening.quiet(attacker, target, ticks)` and
  `Dampening.dampened(entity, except)`.** Nullify and Lingering Grip quiet a power by touch, as a dampener round does,
  and the draw asks `dampened(target, absorber)`, so the absorber's own quiet doesn't stop them drawing it out, while a
  dampener field or someone else's round still does. Add the next "quiet that its maker ignores" the same way, not as
  a second effect.
- **Blows that land as the drawing arrives: `AbsorptionSkills.later(owner, ticks, run)`.** Heart Grip's close, Unleash's
  arrival, Siphon's beads coming home and Cast Off's ring filling are each one scheduled run at the tick `AbsorbGeometry`
  names, ticked on the server tick with the `ServerPlayer` (dropped if the owner is gone). It keeps the art's numbers
  and the server's in one class, as the rules ask; game tests wait those ticks with `runAfterDelay`.
- **Gesture beats must strictly increase.** `Beats.to(THRUST, …).hold(CLOSING)` with both at 3 threw "Beat at 3.0 is
  not after 3.0" in `AbsorbMotion`'s static init, which failed every move that used the class, not just Heart Grip.
  Derive one beat from the next (`THRUST = GRIP_SHAPED - 1`) instead of giving two of them the same number.
- **A piece the server re-sends fades into its next copy.** The draw's thread is sent again while it holds; `AbsorbArt`
  fades each copy out over its last ticks (`fade(t, 22, 3, 3)`) and stops at 22, so the copies overlap without a
  flicker or a double-bright frame. **Never re-send it on the tick it ends:** a thread sent on the take's own tick kept
  beads running into the heart for a second after the power had landed (`age < ticks` in `AbsorptionService.tick`).
- **A held piece stops when its ending starts.** Heartstrings' taut string is re-sent every half second and lives 12
  ticks, so the copy sent just before the tear went on drawing over the hook whipping home. `AbsorbArt.ended` asks
  `SetPieceClient.running(ABSORB_TEAR)` for a tear with the same seed (the foe) and owner that started at or after this
  copy, and the string stops. Use the same check for any re-sent piece that has its own ending piece.
- **Preview shots are queued, not one field.** `AbsorptionPreview` first kept one `pending` name, so two shots asked
  for before the next frame kept only the last, and "all photographs" failed with the scenes fine. Keep a list and
  write every name from the next frame. When a shot looks empty, print the server's own age at the checks (`draw age at
  25 = 24`) before blaming the art: client and server ticks drift by a few between runs, so a shot two ticks after a
  short piece can miss it in one run and catch it in the next.
