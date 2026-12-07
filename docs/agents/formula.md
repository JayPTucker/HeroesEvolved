# The Formula, blood draws and shared powers: notes for agents

What the player sees: [formula.md](../formula.md). Start at [AGENTS.md](../../AGENTS.md). Code: `formula/`.

## How it is built

- **`FormulaService`** draws blood from players, injects, and owns the body's history: `bloodOrder` (a
  `java.util.Random` shuffle of the rollable powers seeded by world seed and UUID), `next` (the power a good dose would
  wake), `chanceFor` (blood odds, +10% in a pod, minus tolerance, floored) and `waitLeft` (the dose wait on the
  `village/Days` calendar). `FormulaHistory` (attachment `FORMULA_HISTORY`, copied on death) holds awakenings and the
  last dose.
- **`GiftedBlood`** draws from anyone not a player whose `GiftedMobs.powerOf` is Regeneration (a village Healer, a
  travelling healer, a dormant gift, a renegade): bought for emeralds, or forced while helpless (crouching on a friendly
  one). It runs on `PlayerInteractEvent.EntityInteract`, cancelled with `SUCCESS`, because a villager's own
  `mobInteract` answers first and an item's `interactLivingEntity` never runs on one. MCA's humans post the same event
  (`McaLink.usedAt`; crouched, MCA passes the click on, so a forced draw reaches us too). The donor's rest is a
  calendar time in its persistent data (`GiftedBlood.LAST_DRAWN`).
- **Shared powers.** `PowerOwnershipSavedData` keeps one owner per power and, beside it, `shared` holders the Formula
  gave it to anyway. `PlayerAbilityService.assignShared` records one; `revokeAbility` drops the share whenever the
  power leaves; `claim` turns a share into ownership if the owner's claim is gone; the login check accepts a share
  before it would migrate a "duplicate". Nothing else needed changing: systems find a power's users by walking players.
- **Admin.** `AdminActionPayload.Action.RESET_FORMULA` (in `AdminService.WAITS`, so it waits for an offline login;
  also `/heroesevolved player <name> reset_formula`); the history shows on the player's Story line
  (`AdminService.formula`).
- Tests: `FormulaGameTests` (draws, the lab, order, tolerance, wait, a shared awakening, a healer's blood through the
  real right-click) and `admin/FormulaAdminGameTests`.

## Reusable patterns

- **A retry must not be a re-roll.** Anything a player can repeat to fish for a result (a dose, a draw) is decided by
  a seed fixed per player and per step (`FormulaService.next`), and only success moves the step. A random roll per try
  let players inject until they got the power they wanted.
- **A test that awakens a power picks a quiet one.** Awakening intros of Radiation or Quake reach neighbouring tests.
  Claim every other power for a placeholder, or put the body's order at Telepathy
  (`FormulaHistory(bloodOrder.indexOf(TELEPATHY), -1)`), and set shared-power config explicitly, restoring it after.
- **A wait measured on the calendar survives `/time set` backwards:** treat a clock earlier than the stamp as no wait
  (`FormulaService.waitLeft`), or a player is stranded for good.
