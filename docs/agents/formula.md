# The Formula, blood draws, shared powers, the Shanti strain and the one-of-a-kind relics: notes for agents

What the player sees: [formula.md](../formula.md) and [relics.md](../relics.md). Start at [AGENTS.md](../../AGENTS.md). Code: `formula/`.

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
- **It does nothing in the new world** (the user, December 2026: there is no Regeneration there to make it from).
  `FormulaService.inertIn(level)` and `inert(player)` are the one answer, asked first in `inject` (before the Eclipse and
  before "already powered", which spends the dose and sickens), in `GiftedBlood.draw` and by the Synthesis Station (its reason "useless"). A dormant new power is refused in
  either world. `inert` also covers someone who crossed and is back in the old world on a visit. The admin's "old powers may
  be given to those who crossed" switch lets it work again. Tooltips ask `PurityItem.nowhere`, since a client can't see that switch.
- **Shared powers.** `PowerOwnershipSavedData` keeps one owner per power and, beside it, `shared` holders the Formula
  gave it to anyway. `PlayerAbilityService.assignShared` records one; `revokeAbility` drops the share whenever the
  power leaves; `claim` turns a share into ownership if the owner's claim is gone; the login check accepts a share
  before it would migrate a "duplicate". Nothing else needed changing: systems find a power's users by walking players.
- **Admin.** `AdminActionPayload.Action.RESET_FORMULA` (in `AdminService.WAITS`, so it waits for an offline login;
  also `/heroesevolved player <name> reset_formula`); the history shows on the player's Story line
  (`AdminService.formula`).
- **The Shanti strain** (`ShantiService`; state `ShantiInfection`, attachment `SHANTI`, copied on death). Its stage
  is worked out from ticks of play against config minutes (`stageAt`); `advance` runs every second from the server
  tick for every loaded infected body (`SICK`, filled on infect, on `EntityJoinLevelEvent` and from the player list),
  and `spread` every five seconds. The effect `ModItems.SHANTI` mirrors the stage in its amplifier (0 fever or carrier,
  1 strain, 2 silenced), infinite, no cures, put back by `advance` after death or `/effect clear`; it is what clients
  and `Dampening.dampened` (through `ShantiService.silenced`) read, so the server and the body's own HUD agree with no
  payload. Stamina reads `recovery`/`maximum` in `PlayerEnergyService.regenerationPerSecond` and `getMaximumEnergy`.
  The loss (`lose`) resets that power's tree and class (`SkillTreeService.reset`), Power Level and mastery
  (`PLAYER_PROGRESSION`), ranks, trials and Evolution (`PowerJourney.forget`), removes the power and releases the
  claim if this body owned it; a gifted mob is cleansed and a villager's dormant gift cleared.
- **Its items.** `ShantiVialItem` throws a `ShantiVialItem.Thrown` (entity `shanti_strain`, `ThrownItemRenderer`)
  that bursts through `ShantiService.splash` (PvP-checked for other players, the thrower included). `ShantiCureItem`
  drinks, or gives through `give`, which a villager reaches by `PlayerInteractEvent.EntityInteract` (as `GiftedBlood`).
  Brews are rows in `SynthesisStationBlockEntity.result`, so JEI's Synthesis page shows them from the rule.
- **The lab screens are ours, never a vanilla container's.** The Centrifuge and Synthesis Station once drew the
  furnace and brewing stand, so the slot that takes glowstone wore the brewing stand's blaze-powder outline (Discord,
  December 2026). Both are now machine consoles like the rest (`client/screen/LabScreens` on `MachineScreen`; how:
  [weapons-and-dampener.md](weapons-and-dampener.md), "Every machine's screen is one console").
- **What the Centrifuge can spin is one method,** `CentrifugeBlockEntity.spin(level, stack)`, which returns a `Spin`: what goes in
  and how many, what must lie beside it, the finds with their chances, the cost and the time. Blood, raw metals (any mod's, through
  the furnace's own recipes), sand, gravel and ash (`sifts`) and enchantments (`pull`) are all rows of it, and JEI reads the same.
- **Its view.** `client/ShantiView`: `corrupt` and `jitter` are called by `EnergyHudOverlay` after the notches;
  `eyes` (on `RenderGuiEvent.Pre`, like `SonicDazeClient.eyes`) reuses `SonicDazeClient.ghost` and
  `ScreenTintOverlay.drawVignette`. Photographs: the stamina preview's `shanti-*.png` shots.
- **Admin.** `SHANTI_INFECT`, `SHANTI_WORSEN`, `SHANTI_CURE` (all in `WAITS`), and `AdminService.shanti` on the Story
  line.
- Tests: `FormulaGameTests` (draws, the lab, order, tolerance, wait, a shared awakening, a healer's blood through the
  real right-click), `ShantiGameTests` (stages, silence, cure, loss and release, spread, carriers, a gift burning out,
  splash and PvP, brews) and `admin/FormulaAdminGameTests`.
- **Relics** (`item/Relics`, SavedData `heroesevolved_relics`): the world's one-of-a-kind things, `Relic.HIRO_SWORD`,
  `Relic.HAITIAN_NECKLACE` and 2.0's `Relic.SHIPS_COMPASS`, `LIGHTHOUSE_LENS` and `RED_SIGNAL_LAMP` ([dungeons.md](dungeons.md)). `Relics.mint(server, relic, how)` is the only way one comes out: it returns the stack
  and records it (how, and the day), or null once one is out. `available`, `reset` (admin `RESET_RELICS`, "Relics:
  found again") and `describe` (the diagnostics line). Where they come from: `Relics.drops` (the first lethal
  Suppressor's `LivingDropsEvent`) and `SylarDuel.win` (the first duel won). Both items refuse every damage on the
  ground (`canBeHurtBy`), never despawn (`getEntityLifespan`) and call `Relics.keep` from `onEntityItemUpdate`, which
  lifts one fallen below the world back to the surface.
- **The necklace** (`item/HaitianNecklaceItem`): use toggles a `worn` flag in its custom data; `worn(entity)` (any
  inventory slot) is the one question for the wearer. Worn, it is also a 16-block quiet round them for everyone
  (`dampener/NecklaceField.covers`, Trello #274: it keeps each wearer's `ServerPlayer`, added on use and by a player
  tick, pruned on the server tick). Both are asked by `Dampening.dampened` (so Mimicry, Absorption and every refusal follow),
  `TelepathyService.mindInSight` and `TelepathySkills.mind`, `CompanyAttention.noticeable` and `SylarStalk.begin`
  (skips wearers unless forced). `AbilityUseService` names the necklace in its refusal.
- **Seen worn, and the quiet seen:** `NecklaceField.tell` sends each player a `QuietPayload` when it changes (every 5
  ticks it checks): whether *any* dampening holds them (`Dampening.dampened` or the Eclipse), which greys every key and
  the Super gauge in `AbilitySlotHudOverlay`, and the entity ids of wearers in their world, which `client/NecklaceLayer`
  draws as a 16x16 texture on the chest (over a chestplate when one is worn). The art is
  `tools/generate-haitian-necklace.py` (one model of boxes for the hand and the chest, from the user's photo).
- **The mark** on the necklace's pendant, on Hiro's sword and on its hilt is one shape, `tools/hiro_mark.py`, traced from the picture the user
  sent for it (December 28, 2026: "same color, but should look like this"): one bar on the right above, two on the left below, the lower one
  shorter. It is their one exception to "emblems are our own", so change where it sits or its size, never its shape. On a grip it is a thin plate each side
  with a cut-out texture, never mirrored, upright when the blade points up. A pendant is solid, so from behind it is mirrored: it is turned (180
  about Y) in a hand, for whoever stands in front.
- **The sword** (`item/HiroSwordItem`, redrawn December 2026 from the user's photo of a black katana): its model and
  its texture come from one generator, `tools/generate-hiro-sword.py` (PIL), which lists the parts as boxes with a
  painter per face, packs one padded region per face on a 512 by 256 sheet at 16 texels a unit, paints each texel by
  its place on the sword (so the temper line and the wrap run on across segments) and writes the model with the UVs.
  What it had to work round: rotations come only in 22.5-degree steps, so the blade's curve is twenty stair-stepped
  segments of one thickness on a bowing centreline (six showed as notches, and a taper put each flat on its own plane
  so the steps showed as seams), each a flat box plus a thinner edge box (the ridge line and bevel), and the tip four
  steps back to the point; the guard is an octagon of six boxes (a plus and four corners turned 45 degrees) that
  overlap only where both are painted one flat colour, so their coplanar faces can't be seen fighting; the blade's
  elements have `shade: false`, since vanilla dims east and west faces to 60% and the flat sides went grey; faces hidden
  inside other boxes are left out. Keep the grip at -0.4..6.4 on +Y: `LastDayCinematic.GRIP` holds Sylar's palm at its
  middle. Its `display` block is worked out, not guessed, from the frames in [previews.md](previews.md), "Where a held
  item's axes point". Photograph with `sword-preview.init.gradle` (`uitest/HiroSwordPreview`).
- **The sword on the back and in motion** (December 2026, the user's photos of a katana in a strapped black sheath):
  - `sword/KatanaMotion` is the whole of it as pure maths (no client classes): seven gestures (`KATANA_KESA` to
    `KATANA_SHEATHE`), the arms, wrist and body of each at any age, the sheath's place on the back, and the first-person
    path. Server, body, first person, trail, sounds and tests all read it. One `sheath(main, out, off)` matrix places the
    sheath and the sword in it, so they can't drift apart.
  - `sword/Katana` holds the rules: the order of the cuts (`next`), who wears the sheath (`carries`, synced by
    `SwordWornPayload` every four ticks when it changes and on tracking), and `show`, which checks and rate-limits what a
    client says it swung (`SwordMovePayload`) before passing it on. Nothing about the blow is decided there.
  - `client/KatanaClient` turns a click into the next cut (`HiroSwordItem.onEntitySwing` swallows vanilla's swing on the
    client only), notices the sword entering and leaving the main hand, and draws first person.
    `client/SwordBackLayer` draws the sheath, strap and, during a move, the sword itself;
    `mixin/FistsHandItemMixin` leaves it out of vanilla's held-item layer then. `client/effects/KatanaTrail` is the line
    in the air. `tools/generate-katana-audio.py` makes the sounds on the motion's own beats.
  - Photograph with `katana-preview.init.gradle` (`-Ponly=worn,third,first,live`) and lay the strips out with
    `py -3 tools/katana-sheet.py`.
- Tests: `sword/KatanaGameTests` (the stamina, the sheath, the order of the cuts, the motion's promises);
  `item/RelicGameTests` (worn quiets, hides the mind and the file; each relic once until reset; the Suppressor
  drop; nothing destroys one on the ground and the void gives it back).

## Reusable patterns

- **One power to a player: a give frees the claim on the power they had before** (`PlayerAbilityService.settleClaims`,
  `PowerOwnershipSavedData.releaseFor`). Every successful give (grant, dormant assignment, Formula share, admin swap,
  awake or dormant) ends with it, and so does login, for claims an older build left behind. Until December 2026 a swap
  revoked the old power but kept its claim, so an admin who gave someone a new power took the old one out of the roll
  for good. Removing a power on its own still keeps the claim (they can be given it back; an admin's give to someone
  else frees it through `adminFree`), and the Shanti strain releases its own.
- **More than one player with the same power (December 2026).** The user wanted admins to be able to allow it. It is the
  Formula's own share: `PowerOwnershipSavedData` keeps one owner and the others in `shared`, in the order they came to it.
  `PlayerAbilityService.giveShared` (console) and `assignShared` (Formula, `Sleepers`, `Bearer.give`) are the only ways in.
  - **When the owner lets go, the longest-standing sharer owns it** (`release` calls `handOn`). Before that, a power
    somebody still had counted as free, and the next roll could give it to a third.
  - **Ask for holders with `admin/PowerMove.holders`** (owner first, then sharers; only those who really have it, saved
    files too). Never write "the holder" of a power: a scene, quest or combo takes any one who is there, or the nearest.
    Checked in December 2026: `reborn/Team` (passes with one holder present), the girders, the iron door, the
    tracker, the barn, the last cut, the way back, the portal ritual, `Navigator` and the draws. Only True Blue had to change
    (`TrueBlue.held`, the nearest hand). The shards still have one bearer (`Bearer.heir`).
  - Putting a shared power back to sleep revokes it first, which drops the share: `replaceWithDormantAbility` shares it again.

- **A retry must not be a re-roll.** Anything a player can repeat to fish for a result (a dose, a draw) is decided by
  a seed fixed per player and per step (`FormulaService.next`), and only success moves the step. A random roll per try
  let players inject until they got the power they wanted.
- **A test that awakens a power picks a quiet one.** Awakening intros of Radiation or Quake reach neighbouring tests.
  Claim every other power for a placeholder, or put the body's order at Telepathy
  (`FormulaHistory(bloodOrder.indexOf(TELEPATHY), -1)`), and set shared-power config explicitly, restoring it after.
- **A fake player infected in a test keeps spreading.** Game-test players are never removed, so a body left infected
  goes on advancing and coughing on the same spot (other tests' villagers) for twenty minutes. Cure every body in a
  `finally` (`ShantiGameTests`).
- **An effect a stage drives must not decide the stage.** The attachment holds the truth; the effect only mirrors it
  and is put back each second, so death, milk or `/effect clear` can't cure anything.
- **An effect strength drawn on a schedule never reaches 1 if it is scaled.** The eye-strain preview waited for
  `strain > .9` while stage 2 peaks at `.85`, and missed the shot: wait for a value the curve can reach.
- **One of a kind is a saved flag, not a structure.** A relic placed in a structure can be found twice (two copies of
  the structure) or never (a world that doesn't generate it). Mint it at an event that happens once per world and
  record it in world SavedData (`Relics.mint`), and make the item itself impossible to lose on the ground.
- **A held item that must turn in the hand can't be drawn by vanilla's held-item layer.** It fixes the item to the arm,
  so a cut with a turning wrist, or a blade passing between a sheath and a hand, needs the item drawn by a layer of
  ours for the length of the move (`SwordBackLayer`), with vanilla's draw cancelled for exactly the same frames
  (`KatanaClient.takes`), or there are two swords or none.
- **`item.onEntitySwing` returning true on the server stops `swinging` too,** which other code reads (the way back's
  Freeze). Cancel vanilla's swing on the client only.
- **A static `ItemStack` of ours in an event class crashes the game at load** ("Trying to access unbound value"): the
  class is loaded to register its events before items exist. Make it when first asked for (`KatanaClient.plain`).
- **A wait measured on the calendar survives `/time set` backwards:** treat a clock earlier than the stamp as no wait
  (`FormulaService.waitLeft`), or a player is stranded for good.
