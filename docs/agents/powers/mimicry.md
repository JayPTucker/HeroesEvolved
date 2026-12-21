# Empathic Mimicry: notes for agents

Borrowing other powers, kept sets, Echo keys and the memory wheel (`mimicry/`, `MimicArt`, `MemoryWheelScreen`). Read this before adding any power with an ownership gate: Echoes need `MimicryService.isBorrowing...` for it. What the player sees: [empathic-mimicry.md](../../empathic-mimicry.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## How the body moves (December 4, 2026, on the shared rig)

- **`mimicry/MimicMotion`** bends all 10 gestures. Feels first, then echoes: every move starts at the heart (a hand
  there, the body drawn in over it), then opens toward the other person **half a beat late** (`LATE`, one tick held
  after the draw before the opening starts), leaning in to them, and settles into a slightly wider stance, a hint of
  the borrowed power. Three families: reaching for someone (`MIMIC_TOUCH`, `MIMIC_ABSORB`, `MIMIC_LASH`,
  `MIMIC_ALL`), the heart (`MIMIC_SENSE`, `MIMIC_CALM`, `MIMIC_SHIFT`) and opening to everyone (`MIMIC_SURGE`,
  `MIMIC_OPEN`, `MIMIC_AWAKEN`). Only Calm breathes and only Sense sways; the surge pushes out on each heartbeat
  (`MimicMotion.heartbeat`, which the arms read too).
- **Shared poses it borrowed became its own:** a Chorus, Mirror Soul, Shared Gift and Everything At Once's braid
  showed `ARMS_WIDE`; they show `MIMIC_OPEN` (both hands gathered at the heart until `GATHERED`, opened wide and low by
  `SPREAD`). A Chorus's last verse showed `TWO_HANDS`; it shows `MIMIC_ALL` (clasped at the heart, driven out at the
  foes on `Ease.DRIVE` by `LOOSED`, back by `ALL_DONE`).
- **The awakening is `MIMIC_AWAKEN`** (it was the shared `TEMPLE`, then `ARMS_WIDE` on the release): hunched over both
  hands at the heart as the threads reach everyone near, shaking harder and the body turning slowly from one of them to
  the next, until `MimicMotion.AWAKENED` (50, the intro's charge, which the `Spec` reads); then, half a beat late,
  thrown open low and wide, and held. In first person the hands stay under the bottom edge the whole way.
- **Calm's first-person hand stays in the view:** pressed down to height −0.7 (and still at −0.56) it left a 4% sliver at the bottom edge
  for two ticks; it now stops at −0.46.
- Mimicry has no fighting style of its own (it borrows the style of the power it holds), so there is no counter to
  give a gesture.

## Reusable patterns from the Empathic Mimicry rework

Empathic Mimicry (`mimicry/`, art in `client/effects/setpiece/MimicArt`, the wheel in `gui/screen/MemoryWheelScreen`)
became a three-phase kit in November 2026: the power of whoever you are near (Levels 1 to 5), sets kept by touch
(6 to 14), whole kits remembered (15 to 20), five Echo keys and a memory wheel. What the player sees is in
[docs/empathic-mimicry.md](../../../docs/empathic-mimicry.md).

- **Borrow a power by running its real actions.** An Echo (`MimicryService.echo`) wraps the copied power's own
  `AbilityAction` for the same slot and calls it inside `invoke(...)`, which marks the call as borrowed. Powers whose
  native gates check ownership ask `MimicryService.isBorrowingX(player)` (Flight, Pyrokinesis, Invisibility,
  Cryokinesis, Vibe, Matter Assembly, Hydrokinesis, Density). A new power with an ownership gate needs one of these, or Echoes of it
  fail. Switching sets, logging out or changing dimension runs `forget`, which ends every held borrowed action.
- **Stopped time doesn't end a borrowed construct.** `isBorrowingConstructPower` asks `PowerRules.canActHeldInTime`
  (plus Stillheart's preservation), not `canAct`: being frozen in another traveller's Still World once ended an empath's
  borrowed Between Seconds on the spot, where its owner's lasted ([time.md](time.md), "Joining someone else's time").
- **One question: who has a power.** `MimicryService.imprintOf(mimic, entity)` answers for players, gifted villagers,
  the meltdown villager and Sylar (whatever stands in his cases). Attunement, touch, Sense Powers and the stamina passive all use it, so a new
  powered NPC is one more branch there.
- **Keep the old API when the model changes.** The memory became near + kept + channel, but `current()`, `powers()`,
  `remember(player, power, tier)` and `recall(player, step)` still work, so a dozen callers and tests didn't change.
  The codec reads the old `powers`/`active` fields and loads them as kept sets.
- **Menus can show a proxy's target.** `PlayerPowerSyncService` asks `MimicryService.shown(player, action)` and uses
  the copied action's name and path, so the wheel, key list and HUD say "Skyburst", not "Echo II". Resync the loadout
  whenever the channel changes (`MimicryService.sync` does).
- **A second wheel is a small screen and one payload each way.** `MimicMemoryPayload` (server to client, on every
  change and at login) feeds `ClientMimicMemory`; `MimicChoicePayload` (client to server) channels or forgets a slot.
  The key is hold-to-open, tap-to-act (`ClientKeyEvents.handleMemoryKey`); it is the only such wheel key left since
  the ability wheel was removed (December 2026).
- **Two numbers in a piece's scale.** An attunement sends `colourIndex + progress` (whole part and fraction); a touch
  adds 32. Each power's colour lives in `mimicry/MimicColors`, shared by the server and the art.
- **Fade a thread per point near the camera.** `MimicArt.thread` dims each point by its distance to the camera
  (`ribbon` with per-point alphas), so a thread ending at your own chest or passing a front-view camera doesn't fill
  the screen, while the rest of it stays bright. Prefer this to dimming the whole stroke.
- **Throttle touches per target.** One swing can land twice on the same person; two quick touches on different
  people should both count (`LAST_TOUCH` stores the target as well as the time).
- **A saved roll on an entity.** Gifted villagers roll once in `EntityJoinLevelEvent` and save `heroesevolved_gift`
  and `heroesevolved_gift_rolled` in the persistent data, so a reload never re-rolls.

## The empath's own skills (November 2026)

A review found Mimicry the thinnest kit: its own skills had no look at all (Borrowed Strike borrowed Regeneration's
red `BLOOD_THREAD`; Empathic Surge, Calm, Sense Powers and Overcharge drew nothing) and only two poses of its own.

- **One class, `mimicry/MimicSkills`,** holds Borrowed Strike, Empathic Surge and Calm (the branch actives) and Sense
  Powers, Overcharge and Absorb Pain (the techniques). `MimicryService.skill`/`technique` only delegate, so callers did
  not change. Overcharge's flag stays private to `MimicryService` (`overcharge`, `overcharged`).
- **A borrowed touch is one function: `Chorus.touch(player, power, foe, damage, seed)`.** Fire burns, cold slows,
  radiation sickens, a far hand (or Quake, or Flight) shoves, lightning jumps for half. A Chorus voice and Borrowed
  Strike both call it; a new power's touch is one more case there.
- **Hands and heart in one geometry class, `MimicGeometry`** (`hand`, `heart`, `chest`), read by the server for a
  piece's origin and by `MimicArt` every frame, so the thread leaves the hand the player sees.
- **Links in the seed.** Each skill sends one main piece (seed 0, or a target's id) and one piece per person it
  touches with `MimicSkills.LINK` set in the seed and a colour (an effect's `getColor`) or a power's index in the low
  bits; the scale carries an order (start at 1: the client clamps the scale to 0.05). `MimicArt.skill` draws them all.
- **What only the empath should see goes to them alone** (`MimicSkills.privately`): Sense Powers' rings on the people
  it found, like the `PrivateGlow` it sets.
- **Fade the empath's own hands and heart near the camera** (`MimicArt.near`): rings at your own hand or heart filled
  the view in first person.
- **Poses:** `MIMIC_LASH`, `MIMIC_SURGE`, `MIMIC_CALM`, `MIMIC_ABSORB`, `MIMIC_SENSE` (appended to `ArmPose`), with
  first-person geometry for each; Overcharge uses `MIMIC_SHIFT`. Tests: `mimicry/MimicSkillGameTests`; photos:
  `tools/mimicry-preview.init.gradle` (the `m6`-`m11` shots).

## Balance (December 2026)

A server with real players found Mimicry too strong. Measured against each copied power's owner, a bare empath was fair
(the owner's stamina, 1.5x the cooldown, a level weaker), but a built one was not: the tree's row-1 and row-3 nodes
were still blanket bonuses (-25% stamina, +25% to every hit, -25% cooldowns) that every other tree but Superspeed's had
lost, and they stacked with Peter's Burden (-25%), so Echoes cost a median 0.60 of the owner's price and hit harder;
Overcharge with Twin Echo brought a borrowed Ultimate back in 0.56 of the owner's time; an amplifier's Overcharge made
Echoes free with no cooldown at all; and the stamina passive was a flat refill that ignored the pause after a move.

- **An Echo never costs less, or comes back sooner, than its owner's move.** The table holds the copy tax: the Echo
  rows pass the copied cost through (`energy: -1`) and carry `copy_energy` (1.2) and `copy_cooldown` (1.5), read by
  `PowerBalance.copyEnergy`/`copyCooldown` and set in `tools/balance.py` (`COPY_ENERGY`, `COPY_COOLDOWN`). One question,
  `MimicryService.copyTax`, says when it is lifted: Peter's Burden, or Kindred Echo within `KINDRED_RANGE` of the
  channeled set's `origin` (`MimicryService.kindred`). Twin Echo sets an overcharged Echo's cooldown to the owner's
  (x1), not half. Round `Math.ceil(cost * tax - 1e-9)`: 10 x 1.2 is 12.000000000000002.
- **No blanket stat nodes.** `SkillTreeService.bonus` returns 0 for Mimicry too. The six nodes kept their ids
  (`empathic_mimicry_0_0` and so on, constants in `MimicSkills`) and became empath skills: Open Mind (attune in a
  second), Long Thread (Borrowed Strike is a touch), Light Heart (half-price switch), Kindred Echo, Steady Heart (Calm
  reaches 9) and Shared Breath (friends Calm reaches regain 6). `SkillTreeGameTests` no longer uses Mimicry for the
  stat nodes; only Superspeed keeps them.
- **Copies carry none of their owner's tree; each set grows its own** (Set Levels, below). `SkillTreeService.has`
  asks the player's own power, then the channeled set's own tree (`MimicSets.has`).
- **A small cost that is not a move: `PlayerEnergyService.spend`.** Switching sets (`MimicryService.choose`, the wheel
  and a tap of B) costs the table's `mimicry_switch` (5, a row with role `switch` that `PowerBalanceGameTests` lets
  through), half with Light Heart. `spend` takes it without the recovery pause (`tryConsume`) or a held-drain rate on
  the bar (`drain`). A refused switch flashes the bar and keeps the set. Overexertion's `recall` and a touch that keeps
  a set don't pay.
- **A passive that refills stamina belongs in recovery, not in a `restore`.** The empathy passive is now
  `MimicryService.empathy`, added by `PlayerEnergyService.currentRegeneration` after the calm multiplier, so it stops in
  a move's pause and under a held power that holds recovery, and the HUD's rate shows it. Who feels a power is
  refreshed once a second (`MimicryService.empathize`, the `FEELING` set), never searched every tick.
- **Full strength and the Overcharge are two flags.** An `EchoCast` is `full` (runs at the empath's own level: their
  Overcharge or an amplifier's, `MimicryService.fullStrength`) and `charged` (their own Overcharge, spent by the cast
  and what Twin Echo answers). An amplifier's Overcharge now gives an empath full-strength Echoes with every power's
  quarter off (`Amplification.cost`/`cooldown` lost their Echo branch).
- **Four sets at most, and a full memory asks.** The user's rule: one power below Level 6 (whoever you are near), then
  two in all at 6, three at 10, four at 15, the near set counted (`keepCapacity` 0/1/2/3, `KEEP_LEVEL`,
  `SECOND_KEEP_LEVEL`, `REMEMBER_LEVEL`, `MOST_SETS`); Evolved and Sylar's Mirror no longer add a place. A touch with
  the memory full never pushes the oldest out (`keep` returns false): the set goes to the near place, channeled, with a
  `mimicry.heroesevolved.full` line naming the wheel key (`Component.keybind`, so it shows the player's own binding).
  The empath keeps it with `MimicryService.save(player, slot)`: over a kept set, or past them into an empty place;
  the wheel sends it as `MimicChoicePayload.KEEP_NEAR` (right-click; Shift + right-click lets go). Saving empties the
  near place and keeps the channel where it was. `fit` trims an older, bigger memory on login only: `remember` keeps
  sets as if at a tier's level (tests, commands, Take It In), so a per-tick trim to the player's real level would undo
  it. The HUD tile after the Super (`AbilitySlotHudOverlay.memoryTile`) shows the B key, the channeled emblem and a
  dot per set, because nothing else pointed at B once the old ability wheel on R was gone.
- **Resource rings follow what the empath carries (December 2026, 1.2).** A tester's empath had Electrokinesis copied
  and never saw its Charge: every power's ring at the top left asked "is this my own power?", and so did much of the
  server's upkeep, so a borrowed Charge never faded, Critical Mass never bled away, and Resonance and Strain were thrown
  away the tick after an Echo built them. Now **one question, `ability/PowerResources`,** answers "can this player use
  this resource?" for both sides: their own power, or (when the resource's `copies` flag says the server keeps it for
  a copy) a set carried near or kept (`Memory.powers()`). The server asks `PowerResources.holds`/`borrowed` (Electro's
  player tick, Pyro's state packet via `PyroService.heated`, Radiation's cooling in `RadiationService.tick`, Sonic's
  meter, Quake's body); the HUD asks `ClientPowerState.holds`, the same `usable` rule fed the power snapshot and
  `ClientMimicMemory`. Letting a copy go hides its ring at once and drains what it held (Charge, Critical Mass, Strain).
  Regrowth and an amplifier's Charge stay owner-only (`copies` false): the server never gives a copy them.
  Superspeed's Momentum copies since the borrowed run works (below). **A new resource gets a `Resource` row and both sides ask it; never write another "owns X" check for a
  ring.** Rings with several powers showing lay out by label width (`HudGauges.layout`), so none overlaps.
- **Borrowed keys ask one question: `MimicryService.channel(player)` (December 2026).** Power Absorption performs a
  taken power through the same Echo engine, so "which power is this player channeling" became one method that answers
  for an empath (`memory(p).current()`) and an absorber (the power they hold). Never write `isMimic(p)` followed by
  `memory(p).current()` again; ask `channel`, and `borrower` for "does this player borrow at all". `echo(path, slot,
  unlock, refusal)` builds a borrowed key for any borrower. See [absorption.md](absorption.md).
  Tests: `mimicry/MimicGaugeGameTests`; photos and checks through the real server: `tools/mimic-gauge-preview.init.gradle`
  (`uitest/MimicGaugePreview`).
- **A power's upkeep asks `MimicryService.isBorrowing(player, power)`, not only "is this the owner?" (December 2026,
  1.2).** A tester's empath couldn't use copied Superspeed: the Echo of Accelerate started a run and `SpeedService`'s
  tick, asking `awakened` (owner only), stopped it the next tick. The same shape broke Still World, Between Seconds and
  Stasis (`SpaceTimeService.awakened`), every Sonic move (`SonicService.singer` dropped the note, wall, cry, dive and
  crescendo), Backdraft (`PyroFlightService.canStart` asked `isPyrokinetic`) and the form wheel (`ShapeshiftService.choose`
  asked `owns`). Each power now has one gate that says owner **or** borrowing: `SpeedService.runs`,
  `SpaceTimeService.wields`, `singer`, and the existing `isBorrowingPyrokinesis`; the owner's own extras (Overrun,
  Focus's dodge, Foreknowledge, the way back, passives) still ask the owner question on purpose. Two more Echo
  holes: **the Echo now passes `deactivateOnPress` through** (a second press ended Still World, Between Seconds, a ride,
  a prison, Backdraft or Blitz's chain for the owner, but fell through to the cooldown for an Echo, so a held drain ran
  on), and **Rewind's history records while an empath carries Space-Time** (`MimicryService.carries`, the question
  `PowerResources.holds` also asks), or a borrowed Rewind never had anything to fold back. A new power with a held
  state: give its tick the owner-or-borrowing gate and add a test to `mimicry/BorrowedMoveGameTests` that runs the
  Echo and then the power's real tick. **A move with an input of its own (no Echo key) is the easy one to miss:** Flight's
  Barrel Roll stayed owner-only on both sides until a report. Ask `MimicryService.hasInnate`/`innate`
  ([flight.md](flight.md), "Barrel Roll is an innate node"). Services that read
  `PlayerProgressionService.getLevel` instead of the context's level now ask `MimicryService.workingTier` (below).
- **Set Levels: each copied power levels on its own (December 2026, 1.2, approved by the user).** The report: copies
  gave every move at once, with no class, and the Build page had nothing for them. `mimicry/MimicSets` holds it all,
  saved in the `MIMIC_SETS` attachment (`Data(sets by power id, recalled day, version)`, each `Entry(mastery, build)`):
  - **Earning is a mirror, not a split.** `PlayerProgressionService.awardMastery` is the one Mastery funnel, so it calls
    `MimicSets.mirror`: the channeled set gains the same amount, on `SHARE` (0.5) of the owner's curve
    (`threshold(level)`), capped at the empath's own Power Level (`levelFor(mastery, cap)`; held sets fill to just short
    of the next). A level-up says so in chat; smaller changes ask `MimicryService.syncSoon` (one sync a second).
  - **Gates read the set, not the empath.** `MimicryService.echoLock(player, power, copied)` compares the copied
    action's own `unlockLevel()` with the set's tier (plus an amplifier's Breakthrough); the Echo's own table unlock
    (1 to 5 against the empath's tier) is unchanged, so no balance row moved. A locked Echo refuses with its Set Level
    (`mimicry.heroesevolved.echo_locked`) and shows locked in menus (`PlayerPowerSyncService.entry`/`toSnapshots`). The
    `EchoCast` context runs at the set's tier less one (`MimicryService.cast`), not the empath's.
  - **One borrowed wrapper.** `MimicryService.borrowed(definition, select, echo, refusal)` is the Echo's old anonymous
    class: Echoes, a set's learned skills (`setAction(node)`, cached per node) and a set's Super all go through it, so
    they share `INVOKING`/`BORROWING` and every ownership gate's `isBorrowing` answer. A set skill keeps its node's
    definition (the table scales it as its owner's) and pays the Echo rows' copy tax and cooldown (`ECHO_TAX`).
  - **Keys and Loadout.** `Loadout.resolve(player, MIMICRY, id)` falls back to `MimicryService.setSkill` (the channeled
    set's learned active), `Loadout.available` lists the channeled set's skills, `Loadout.superAction` returns
    `MimicryService.setSuper` when `MimicSets.superHolder` (channeled, a class, Set Level 15). A set's new active skill
    is placed on Mimicry's first empty key (`SkillTreeService.placeOnFreeKey`), and a set respec takes its skills off
    (`unplace`).
  - **Class and Super.** `StyleRuntime.hasClass(player, role)` answers own class or channeled set's class for the perks.
    `SuperMeter.chosen/role/level/rank` follow the holder; casts still count under Mimicry's id (what
    `AbilityRanks.used` records for anything cast from an empath's keys).
  - **Points.** `MimicSets.points(level)` = half of `PowerLevels.points`, capped at `MOST_POINTS` (7); no training or
    story points; `purchase` refuses capstones. Its build is stored with `highestLevel` rewritten to the Set Level.
  - **Saves.** `version` 0 means sets predate this: `migrate` (login, before `fit`) raises every carried set to the
    empath's own Power Level, no points spent, no class. `ensure` (every `store`) gives a new copy Set Level 1;
    `remember(player, power, tier)` raises the set to that tier's Level, so tests and commands that keep sets "as if at a
    tier" still get the moves.
  - **Client.** `MimicMemoryPayload.Slot` carries each set's Set Level, Mastery into/needed, held flag, points and learned
    nodes; `Other` rows are the wheel's Level 10 picks (people within `PICK_RANGE`, by entity id) and Level 15 recalls
    (`MimicSets.recallable`, once a day). `MimicChoicePayload` gained `PICK`, `RECALL` and a `target` string;
    `SkillTreeActionPayload` gained `power` (a set's path) for BUY and RESPEC. `PowersScreen.renderSetStrip` draws the
    arrows; the tree page reads a static `shownSet` while it draws, so `learned()`, `superOpen()` and `unlocksAt` answer
    for the set, and the header's points chip asks `headerPoints()` (a `HeroScreen` hook) so it shows the set's points.
    Every "Power Level" a set's page prints says "Set Level" instead (the first photographs still said Power Level on
    the chip, the class card and the locked Echoes). On the Loadout page a locked Echo whose Level the empath has passed
    is waiting for the set, so `levelWord(Ability)` says "Set Level" there.
  - **Admin.** `MIMIC_SET_LEVEL`, `MIMIC_SET_RESET`, `MIMIC_SET_RESET_TREE` (appended to `AdminActionPayload.Action`,
    all in `AdminService.WAITS`, so offline players get them at login), the "MIMICRY SETS / LIVE" panel on the Players
    page (`AdminScreen.mimicSets`), and chat: `/heroesevolved player <name> mimic_set_level <power> <level>`,
    `mimic_set_reset <power>`, `mimic_set_reset_tree <power>`.
  - **Known limit.** A copied passive whose event handler first asks "is this the owner?" stays off even when the set
    learned it; give it the owner-or-borrowing gate (as above) when one is wanted. What level a borrowed move reads:
    `unlockLevel` and `workingTier` (below).
- **Two questions for a borrowed move's level: what it opens, and how strong it runs (December 2026, 1.5).** A tester
  at Level 8 with Space-Time copied couldn't turn Between Seconds' wheel or Freeze. `TimeSlowAction` opened its speeds
  and Freeze by the Echo's context tier, which is the set's tier **less one**, so every "from Level N" inside a move
  opened a whole tier late for an empath, while the Echo key itself opens by the set's tier (`echoLock`). And many
  services ignored the context and read `PlayerProgressionService.getLevel(player)`, so a Level 15 empath with a Set
  Level 3 copy ran, flew, rode and shielded at tier 5. Now:
  - **`MimicryService.unlockLevel(player, power)` / `unlockTier`** answer what opens: the owner's Power Level, an
    empath's **Set Level** (an absorber's own Level). Ask it for any "from Level N" gate inside a move (Space-Time's
    speeds, Freeze and Group Teleport via `TimeManipulationAbility.openedLevel`, Cryo's ride, Backdraft, Rewind's ghost,
    Shapeshift's sizes, Vibe's quick punch and channel). **Not a store the player keeps:** the form library's size
    (`ShapeshiftService.capacity`) reads the empath's own Level, because learning past a Set Level's smaller limit
    deleted shapes they already had (the user asked for this). The library lives on the player, not on the set, so
    switching sets never touches it (`BorrowedMoveGameTests.anEmpathsShapesStayThroughSwitchingSets`).
  - **`MimicryService.workingTier(player, power)` / `workingLevel`** answer how strong: the owner's tier; a borrower's
    tier of the Echo being cast (`CASTING`, set in `invoke`) or last cast (`Borrowing.used`), else the set's tier less
    one (the set's own while overcharged). Every service that scaled a move an Echo can start by `getLevel` asks it
    now (Superspeed's top speed, Flight's and Backdraft's speed steps, Cryo's ride and shells, Pyro's mines, Sonic's
    landing, Telekinesis's skills, Geokinesis, force fields and fades, Matter's capacity, Shapeshift's caps, Vibe's
    aim, a possession's contest and drain). For an owner both answer exactly what `getLevel` did. **A new service that
    scales with level asks `workingTier`; never `getLevel` for a move an Echo can start.** Fighting styles (`PyroCombat`,
    `ElectroCombat`, `HydroCombat`, `QuakeStyle`) still use the empath's own level: they are the empath's own fists.
  - **A borrowed resource's upkeep runs for the copy too.** Hydrokinesis's Water refilled only in the owner's player
    tick, so an empath's reservoir stayed empty and every Echo out of water came out thin. `HydroEvents.playerTick`
    runs `HydroService.borrowedTick` (the reservoir only; healing and breathing stay the owner's) for
    `PowerResources.borrowed(player, WATER)`, and `sync` shows it (`carriesWater`). A new copied resource's refill
    goes the same way.
  - **One differential test checks every move:** `mimicry/EchoParityGameTests` presses all 190 keys (each slot, with and
    without Shift) for an owner and then for an overcharged Set Level 15 empath, and fails on any move that starts or
    holds for the owner but not for the Echo. 25 need a situation the empty room lacks (airborne, a run, an ally, a past
    to rewind) and are checked by reading. Tests for the two questions and the reservoir are in `BorrowedMoveGameTests`.
- **The take is quiet unless it is a choice** (December 2026: the user found the old take, a colour bloom and a
  full-volume ding on every attunement, too loud for early play). `MimicVisuals.imprint` adds `SUBTLE` (0.5) to the
  piece's scale for every passive take and for touches below `FULL_LEVEL` (10); `MimicArt.glow` draws it (faint
  thread, gold aura, rising gold ring, a small tint ring). Gifted mimic mobs send `index + .99` and keep the bloom,
  so only a fraction between .4 and .6 means quiet. Chime `IMPRINT_DING` 0.2 / `IMPRINT_DING_FULL` 0.45 (was 1),
  heartbeat 0.2 / 0.4 (was 0.7): measured from the vanilla OGGs, -14 dB and about -7 dB. Shots: `m1-attune-*`,
  `m2-touch-*` and `m2-touch-full-level15` in `tools/mimicry-preview.init.gradle` (the preview stages a Level 6 empath).
- Tests: `mimicry/MimicSetGameTests` (Set Level curve and cap, mirror, Echo lock, set purchase, class perk, Super
  holder, pick, recall, migration, admin), `mimicry/BorrowedMoveGameTests` (each move above, run through the Echo and the power's own tick),
  `mimicry/MimicBalanceGameTests` (copy tax and Kindred Echo, switch cost, the passive's pause, the six nodes,
  Long Thread and Shared Breath, an older memory fitting), `MimicryGameTests` (the counts, a full memory waiting for the
  empath's choice, keeping into an empty place), `PowerCompatibilityGameTests` (Peter's Burden and Twin Echo against
  the owner's numbers), `AmplificationGameTests` (full strength). Photographs of the sets: `uitest/MimicSetPreview`
  (`tools/mimicry-sets-preview.init.gradle`; the Build page arrows, Set Level 1 and 15, the wheel's pick and recall).
