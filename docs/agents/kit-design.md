# Designing or reworking a power: notes for agents

Every power's rework solved problems the next one will meet. This page is the way into them: a checklist for wiring a
new power, then tables of "I need to..." with the pattern that already does it and the file that explains it. Read the
linked section before writing anything new; reuse beats a second copy.

Part of the notes for coding agents: start at [AGENTS.md](../../AGENTS.md).

## Before you start

- Read the power's player doc (`docs/<power>.md`) and its agent notes (`docs/agents/powers/<power>.md`).
- Read [animation-guide.md](../animation-guide.md) before any effect, set piece or camera, and the
  [animation skill](../../.claude/skills/minecraft-animation/SKILL.md) before anything that moves the body.
- **Should it move like Pyrokinesis?** If the power is physical, start from firebending and the shared fighting-style
  engine ([fighting-styles.md](fighting-styles.md)). A telepath or a healer has no business doing backflips.
- Design at least one interaction between the kit's own moves and one with another power. A tree is eighteen
  interactions, not stat bonuses ([powers/radiation.md](powers/radiation.md), "A skill tree of interactions").

## Checklist: wiring a new power

**One of the new world's powers (2.0)?** Read [new-powers.md](new-powers.md) first: its kit (presses, casts, the resource
and its Overcharge, captives, the compass tree) is already built.

| Step | Where | Notes |
| --- | --- | --- |
| Keep it out of random rolls while it is built | `ModAbilities.IN_DEVELOPMENT` | [powers/shapeshifting.md](powers/shapeshifting.md), "A power still being built" |
| A balance entry for every action | `tools/balance.py`, then `py -3 tools/balance.py` | "Stamina: how it is built" below; `PowerBalanceGameTests` fails without it |
| An awakening and the dangers it answers | intro `Spec` in `PowerIntroService`, `Danger`'s sets, a case in `intro/PerilRelease` | [awakenings.md](awakenings.md) |
| A colour and an icon | `mimicry/MimicColors`, `PowerIcons` | Mimicry's threads and the wheel use the colour |
| Echoes of it work | ownership gates ask `MimicryService.isBorrowing...` | [powers/mimicry.md](powers/mimicry.md) |
| The tree and three classes | `skill_trees.json`, `SkillCatalog.Node.action`, `SkillTreeService.bonus`'s no-stat list, `EvolutionTrials` | [powers/shapeshifting.md](powers/shapeshifting.md), "Wiring a new power's tree and classes"; [powers/radiation.md](powers/radiation.md) |
| Three Ultimates (the classes' abilities) | a `<Power>Ultimates` class, its rows in `combat/UltimateTable`, `<POWER>_ULT_*` pieces in the power's art | [ultimates.md](ultimates.md) |
| Every node opens when its move does | `USES`, `ALIASES` and `OPENS_LATE` in `tools/balance.py` (`unlock_order`, run by `balance.py` and `checks.py`) | a node that names a later move opens with it; [progression.md](progression.md), "A skill never opens before its move" |
| Names that match, and no name used twice | `en_us.json`; `python tools/verify-skill-content.py`; search `skill_trees.json` and `en_us.json` for the new name first | keep node and action IDs when reworking ([powers/radiation.md](powers/radiation.md)). A Super, a node and a fighting-style counter of one power once shared a name four times over (Second Chance, Aegis, Eye of the Storm, Cold Snap; renamed December 2026), and a rename must also reach the tree's descriptions, the Guide's power chapters (`guide.heroesevolved.power.<id>.*`), `tools/balance.py`'s review notes and the player docs |
| A power combo, when the power pairs with another | `combo/<Name>` on `PowerCombos.COMBOS`, `COMBOS` in `tools/balance.py`, a lang line | [power-combos.md](power-combos.md) |
| Sounds | the tables at the top of `sounds/PowerSounds` | [audio.md](audio.md) |
| A fighting style, if physical | `FightingStyles.STYLES`, `FightingStyleClient.STYLED` | [fighting-styles.md](fighting-styles.md) |
| How it moves, and a gesture for each action | the [animation skill](../../.claude/skills/minecraft-animation/SKILL.md), starting with a row in its `power-movement.md` | leave every action that poses itself out of `effects/ArmPoseActions` |
| Its own art class and palette | `client/effects/setpiece/<Power>Art` | "Drawing it" below |
| Leaving development | remove from `IN_DEVELOPMENT` (one of the new world's: add to `NewPowers.DRAWN`, [new-powers.md](new-powers.md)); add to `SkillTreeGameTests.POWERS` and `verify-skill-content.py`'s expected set | [powers/shapeshifting.md](powers/shapeshifting.md), "Leaving the in-development list" |
| Docs and photographs | `docs/<power>.md` (what the player sees), `docs/agents/powers/<power>.md`, a row in AGENTS.md, a preview script | [previews.md](previews.md) |

## Moves and keys

| I need... | Pattern | Read |
| --- | --- | --- |
| Hits that land as a travelling shape reaches each target | a per-target countdown from one shared arrival function | [powers/telekinesis.md](powers/telekinesis.md) (Shove) |
| A held thing swung like a club, thrown harder for the whip | a hold point on the look, a capped chase, the last swing speeds | [powers/telekinesis.md](powers/telekinesis.md) (Grip) |
| A second press that is free and ignores the cooldown | `SimpleAction.builder(...).followUp(...)` | [powers/radiation.md](powers/radiation.md) (Fission Leap), [powers/quake.md](powers/quake.md) |
| Two different follow-ups on one key | the follow-up reads `c.modifierHeld()` | [powers/sonic.md](powers/sonic.md) |
| Tap for one thing, hold for another | record the press, let the server tick decide | [powers/regeneration.md](powers/regeneration.md) (Blood Gift), [powers/vibe.md](powers/vibe.md) (Breach) |
| A move held for as long as it is paid for | `StaminaDrain.start`, `drain` | "Stamina: how it is built" below, [powers/vibe.md](powers/vibe.md) (held Vibe Blast) |
| A cost that depends on distance | `AbilityAction.travelCost` | "Stamina: how it is built" below |
| A big ultimate others can stop | a long, visible charge that damage breaks | [powers/radiation.md](powers/radiation.md) (Critical Mass) |
| A channel that collapses if released early | re-aimed each tick, refund on early release | [powers/vibe.md](powers/vibe.md) |
| A follow-up that spends what the first part banked | a running total on the move | [powers/regeneration.md](powers/regeneration.md) (Blood Bond) |
| A core move made free for a while | override `energyCost`, `cooldownTicks` and `cooldownId` | [powers/time.md](powers/time.md) (Still Point) |
| A wheel of choices | a small screen and one payload each way | [powers/mimicry.md](powers/mimicry.md), [powers/vibe.md](powers/vibe.md) (frequencies) |
| Saved places that grow with level | slots in persisted data | [powers/vibe.md](powers/vibe.md) |
| A key that means two things by context | try the special case first | [power-interactions.md](power-interactions.md) |
| Many moves on one key | the move comes from state; each keeps its own cost and cooldown | [powers/shapeshifting.md](powers/shapeshifting.md) (Instinct) |
| A power to act through a player for a while | `intro/Surge` | [awakenings.md](awakenings.md) |
| A signature that plays out over seconds (windup, beats, a free second press) | a `Signatures.Run` keyed by mechanic and caster; the node routed in `Signatures.ROUTES` | below, "Signatures that play out" |

### More actives: rank rewards and new tree actives (December 2026)

The user wanted "maybe 15" moves per power and passives that come from using a move. For every power but Empathic
Mimicry, each branch's cheap passive that only made **one** move bigger (a reach, a radius, a count, a duration) left
the tree and became that move's **Rank III reward**; its slot holds a **new active**. That is 5 core moves plus 10 tree
actives (9 plus the Signature). No active was removed. Space-Time was the first: Held Volley, Long Edge and Wider Era
became rewards, and Stopped Clock, Shortcut and Take It Back took their places. To do another power:

1. **Pick the three passives, one per branch:** a plain passive (not a capstone, Signature, innate node or row-0 opener)
   that only enlarges one active, a tree active or a core move. One that changes several moves or adds a behaviour stays.
2. **Write `tools/rank-rewards/<power>.json` and run `python3 tools/rank-reward.py` on it.** It moves the passive into
   the tree's `"rank_perks"` (keeping its id, name, description and icon), puts the new active in the same slot (so every
   other node keeps its row, Level and positional id), re-points whatever required the passive, and writes the lang
   entries beside the move they came from. It refuses a name already used anywhere. **Never give a tree active a
   `"role"`:** on a node that marks a class Super, and `balance.py` prices it by the Super meter.
3. **Nothing in the power's code changes for the reward.** `SkillTreeService.has(player, id)` answers a reward id from
   `skills/RankPerks.earned`: the power is theirs (or an empath channels its set), the move is held (a tree move must be
   learned) and its uses reach the Rank. An old save that bought the passive is stripped and refunded in
   `SkillCatalog.withoutInnate`. The card shows the reward (`SkillCatalog.perkText`), chat says when it comes
   (`AbilityRanks.used`), and `/heroesevolved rank set <move> <1-3>` (`skills/RankCommands`) jumps a move's Rank.
4. **Route the new mechanic** where the power's other tree actives go (`ExpansionSkills.canUse`/`activate` then
   `AdvancedTechniques`, or the power's own skill class), with its free second press in the power's `followUp`. Give a
   move of more than a few dozen lines its own class (`time/StoppedClock`, `Shortcut`, `TakeItBack`): numbers in the
   power's geometry class, held state keeping its `ServerPlayer`, a `forget` hooked into the power's own forget/drop,
   and a clear on `ServerStoppingEvent`. A move that leaves you unable to act adds its question to
   `PowerRules.canActHeldInTime` and lets its own key end it in `AbilityUseService` before the refusal (Stopped Clock).
5. **Draw it** with new `Piece`s beside the power's own (enum order is the wire format; add, never reorder), routed in
   `PieceArt`, drawn in `<Power>Art` to the Matter Assembly bar, with a pose from the animation skill.
6. **Review its damage in `tools/balance.py`** beside the power's other reviews (`reviewed` or `utility_reviews`), then
   run `BalanceDumpGameTests` and `balance.py`: the band (late: 14 to 32 stamina) sets its price and the review must sit
   within 30% of the damage that price implies.
7. **Test each new active** in `<power>/...ActivesGameTests` (copy `time/SpaceTimeActivesGameTests`). A fake player
   keeps the three seconds of spawn protection a real one ticks away, so clear `spawnInvulnerableTime` by reflection or
   no blow lands on it (and a "nothing hurt you" check passes for the wrong reason: hurt it once first as a control).
   Keep foes within about 9 blocks of `rewind_empty`'s player; one at 10 sat outside the aim. A test that bought a moved
   passive now learns the move and sets `PowerJourney.withUses(power, move, AbilityRanks.RANK_THREE)`.
8. **Docs:** the power's player page gets a "Rank rewards" table (reward, the move that earns it, what it does) and the
   new actives' rows in place of the old passives'; its agent notes say what the new classes are.

Lessons from doing 17 powers at once (the other three, Hydrokinesis, Power Amplification and Power Absorption, were dropped on December 20, 2026, for 2.0):

- `rewind_empty` has barrier walls about 10 blocks ahead and a lid overhead (a foe at y=6 was hurt by it); keep test
  foes close and low. Zombies burn in the daytime test world and spoil damage counts and "any hurt wakes it" checks:
  use pillagers.
- `rank-reward.py` now copies the slot's `level`/`power_level` onto the new active. Before that the game refused to
  load the tree ("Invalid skill tree": the new node defaulted to a later tier than a node below it), and `balance.py`
  could not run without a game-test dump to fix it.
- `configured-text.py` reads `rank_perks` too, so a reward keeps its `ConfiguredText.fill` numbers
  (`SkillCatalog.Perk.description()` fills them like a node's).
- Pick honestly: several branches had no passive that enlarged only one move. The builders took the closest fit
  (Sterile Ice, Safe Harbor, Shared Senses, Recall Angle, Wider Shatter); two rewards on one move is fine (Morph earns
  Apex and Long Con).
- Powers built in parallel collide in the same few lines: `ExpansionSkills.canUse`/`activate` case lists, the
  follow-up chain in `SkillCatalog.Node.action()` (add a power's branch just before the telepathy line that ends it),
  `PieceArt`'s case lists, `balance.py`'s `USES`, and the "Checked N tree actives" line of `docs/stamina-balance.md`
  (re-run `balance.py` after merging rather than resolving it by hand). Keep both sides' lines; where both extended
  the same existing case, merge the labels into one line or the switch has a duplicate label.

### Signatures that play out

Thirteen signatures (Epicenter, Microburst, Puppeteer, Fission Star, Standing Wave, Lightning Round, Bastion, Mountain
Armor, Chorus, Ballista, Leviathan, Overdrive, Heartstrings) share one runner, `expansion/Signatures`. Copy it for the next one:

- **One class per signature in its power's package** (`quake/Epicenter`, `hydro/Leviathan`): public timing constants that
  the art reads (`HEAVE`, `SLAM`, `Ballista.lands(part)`, `Leviathan.strikeAt(i)`), `canUse`, `activate`, and a nested
  `Run extends Signatures.Run` with `tick()` (false when done), `press()` (the free second press) and `cancel()` (death,
  logout, a dampened power: undo attribute modifiers, give back spent Matter). Add one line to `Signatures.ROUTES`.
- **`SkillCatalog` sends any signature node whose mechanic is routed there,** before the power's own skill class, so
  Flight, Hydrokinesis, Power Amplification and Matter Assembly need no special case. Its `followUp` is `Signatures.press`.
- **Runs keep their `ServerPlayer` and tick on the server tick,** so game-test players run too (`SignatureSetGameTests`
  casts every one through its key and checks it at the ticks its class names). `Signatures.foes`, `hit` (resets
  `invulnerableTime` so each beat lands) and `fling` (never throws a boss) are the shared helpers.
- **Long drawings are re-sent each second rather than sent once,** so ending early never leaves a drawing running:
  a short piece per beat (`SONIC_STANDING`, `FORCE_BASTION`, `MATTER_TURRET`) or per phase (`HYDRO_LEVIATHAN_RISE`,
  `STRIKE`, `DIVE`, drawn from one serpent shape so they chain), with seed 0 marking the first sending that plays the
  arrival.
- **Check a new class name and a new player-facing name before writing.** A signature first written as
  `flight/Downburst` overwrote Flight's existing finisher of that name (restored from git; the signature is
  `Microburst`), and "Critical Mass" and "Blitz" were already Radiation and Superspeed actions (now Fission Star and
  Lightning Round). `ls` the package and search `en_us.json` for the name first.
- **Your own pets are not foes.** `ExpansionSkills.hostile` (used by every tree skill and `Signatures.foes`) once hit a
  player's own tamed wolf, found when Overdrive's forks struck the wolf it had just linked; it now spares the caster's
  `OwnableEntity` pets and armor stands, as `StyleOps.isFoe` always did.
- **Signature node ids follow the tree's own ids.** Matter Assembly, Hydrokinesis and Power Amplification name their nodes
  (`matter_assembly_round_trip`, `hydro_0_2`, `amp_1_2`); a `requires` of `power_1_2` that doesn't exist makes the
  whole tree invalid and every skill test fail.

## Rules, statuses and other powers

| I need... | Pattern | Read |
| --- | --- | --- |
| One friend/foe rule for a whole power | `isFriend` / `hostile` on `team/Allies.allied`; `Allies.spares` before any push, freeze or pull | [teams.md](teams.md), [powers/flight.md](powers/flight.md); "hostile is not not-a-friend" in [powers/regeneration.md](powers/regeneration.md) |
| One place every hit of the power goes through | a single damage helper | [powers/sonic.md](powers/sonic.md) (`SonicService.hit`) |
| Who an area hit reaches | `Targeting.reachSqr(target, centre) <= r * r`: distance to the nearest point of the body, never `position()` (the feet). Feet distance missed ravagers, ghasts, the Rift Wither and modded bosses unless a blast landed by their feet (December 2026; about fifty selectors changed) | `ability/Targeting` |
| Aiming at a multipart boss | `Targeting.body(entity)`: a NeoForge `PartEntity` answers for its parent. `livingEntityInRange` already asks it | `ability/Targeting` |
| A power's hit that isn't fire, cold, lightning or a blow | `PowerDamage.of(caster)`: `heroesevolved:power`, magic that passes armour but isn't in `witch_resistant_to`, with the caster credited. Vanilla `indirectMagic` let witches take 15%, and `magic()` (no attacker) gave no XP, player loot or revenge (December 2026). A creature's own power (gifted mobs, bosses) keeps its own source | `ability/PowerDamage` |
| A creature immune to one element | ask a tag, not `fireImmune()`: Pyrokinesis asks `PyroService.fireborn` (`#heroesevolved:fireborn`). Vanilla's flag also covers the Warden, wither skeletons, ghasts and modded bosses, and once made all of them immune to Pyro | [powers/pyrokinesis.md](powers/pyrokinesis.md) |
| Telling a player why blocks weren't changed | `WorldMutationPolicy.canEdit` tells them itself (game mode, spawn protection, a claim or another mod), once every 5 s and only within 3 s of a power key press (`PowerFeedback.pressed`), so frost underfoot never nags. A probe asks `mayAffect` and, if it refuses, `WorldMutationPolicy.tell` | `effects/WorldMutationPolicy` |
| Working a block without breaking it (a lever, door, chest, machine, a container a rewind refills) | `WorldMutationPolicy.mayUse` at the moment the power works it: spawn protection plus the right-click event claim mods answer. It refuses a block in another world than the player's, because the right-click takes its world from its player and claims would be asked about the wrong world (a rewind from the Nether reset a chest in a claimed Overworld base; so a rewind whose rewinder crossed worlds refills no containers back home). A probe that changes nothing (can I aim here, which crops can grow) asks `mayAffect`. `canEdit` posts a break event that Read the Vibe records as the player breaking the block and that spends raid pylons, so it runs only at a real break: until December 2026 Fast Forward posted one per crop, leaf and grass block it ticked, and five other places probed with it | `effects/WorldMutationPolicy` |
| A reason recorded for a press the action rejects | `PowerFeedback.explain` then return rejected: `report` shows it (it once dropped every reason an `activate` recorded) and adds no generic line when there is none | `ability/service/PowerFeedback` |
| A rule between two powers | one line where the damage is dealt | [fighting-styles.md](fighting-styles.md) (lightning style, shared styles) |
| A status other powers can read | a real `MobEffect` | [powers/hydrokinesis.md](powers/hydrokinesis.md) (Soaked), [weapons-and-dampener.md](weapons-and-dampener.md) (Dampened) |
| A resource the player can see on the body | a small state payload and live drawing | [powers/hydrokinesis.md](powers/hydrokinesis.md) |
| A resource that never locks the kit | a weaker move instead of a refusal | [powers/hydrokinesis.md](powers/hydrokinesis.md) ("thin from the air") |
| A place an element can't work | `ability/service/Elements` | [powers/hydrokinesis.md](powers/hydrokinesis.md) |
| One power acting on another | a small API on the other power | [power-interactions.md](power-interactions.md) |
| A defence another power provides | a map of power to shield | [power-interactions.md](power-interactions.md) (`NuclearShields`) |
| What a power does to a boss's lock (a ward, a heart, a curse, a blast) | one table of keys, `combat/BossLocks` | the bosses skill's [built-bosses.md](../../.claude/skills/minecraft-bosses/references/built-bosses.md) |
| To stop a gun firing for a while | a real `MobEffect`, TaCZ events cancelled on both sides | [powers/electrokinesis.md](powers/electrokinesis.md) (`Jamming`) |
| Take a power out of the mod | one successor table every loader asks | [powers/electrokinesis.md](powers/electrokinesis.md) (`RetiredPowers`) |
| To switch another power off for a while | a refusal in `AbilityUseService` | [powers/vibe.md](powers/vibe.md) (desync), [weapons-and-dampener.md](weapons-and-dampener.md) (`Dampening.dampened`) |
| Every kind of stop to store blows the same way | `SpaceTimeService.holder` | [powers/time.md](powers/time.md) |
| A cost that can kill, and a special death | stamina, then health; a custom damage type | [power-interactions.md](power-interactions.md), [hazards-and-suits.md](hazards-and-suits.md) |
| Respect cover | raycast from the effect | [powers/flight.md](powers/flight.md) (`TornadoWind.exposed`) |
| Deflect or catch shots | one entry point for every case | [powers/quake.md](powers/quake.md) (`QuakeKinetics.disrupt`), [powers/invisibility.md](powers/invisibility.md), [powers/superspeed.md](powers/superspeed.md) (Wind Arms), [powers/electrokinesis.md](powers/electrokinesis.md) (`ElectroMachines.screenCatch`) |
| Catch bullets that cross a block a tick | sample the step, three hooks | [powers/quake.md](powers/quake.md), [powers/vibe.md](powers/vibe.md) |
| Temporary blocks that survive a crash | `cryo/TemporaryBlocks` | [powers/invisibility.md](powers/invisibility.md), [powers/cryokinesis.md](powers/cryokinesis.md) |
| To hold a creature | re-anchor it every tick | [powers/invisibility.md](powers/invisibility.md) (bubble), [powers/geokinesis.md](powers/geokinesis.md) |
| A history of where things were | a bounded deque per creature | [powers/time.md](powers/time.md), [powers/telepathy.md](powers/telepathy.md) (`MindMemory`), [powers/vibe.md](powers/vibe.md) (`VibeSight`) |
| A change to the player's size or body | `MorphBodies`, `Attributes.SCALE` | [powers/shapeshifting.md](powers/shapeshifting.md) |
| Voice chat or chat as someone | `MindVoice`, `ServerChatEvent` | [powers/telepathy.md](powers/telepathy.md), [powers/shapeshifting.md](powers/shapeshifting.md) |
| An out-of-body view | a spectator on a leash, with a double | [powers/vibe.md](powers/vibe.md) (visions) |
| State that must not outlive the power | clear it after the change, not before | [awakenings.md](awakenings.md) (`HydroService.powerChanged`) |
| A static list that holds a `ServerLevel` | clear it on `ServerStoppingEvent`, not only on logout. A singleplayer player comes back with the same id, and the next world's server thread would tick the entry and wait forever on the closed world's chunks | `QuakeEvents`, `SecondSelf` |
| A tick loop over a static map whose body hurts, kills or moves creatures | walk `List.copyOf(MAP.entrySet())`, skip an entry that is gone (`MAP.get(k) != v`) and remove with `MAP.remove(k, v)`. A blow that kills runs the death, leave-level and power-loss handlers before `hurt` returns, and they change the map mid-walk (`ConcurrentModificationException`, a server crash: Apex Form's end, December 2026) | `ShapeshiftSkills.serverTick`, `ShapeshiftInstinct.tick`, `SecondSelf.tick`, `ElectroService.tick` (lights put out after the walk) |
| A two-player combo | `PowerCombos.Combo` | [power-combos.md](power-combos.md) |
| One power to change every other power's numbers | each power asks `Amplification.surged` where it decides its own number; shared bonuses in shared paths (`AbilityRanks`, `StaminaDrain`) | [powers/amplification.md](powers/amplification.md) |
| A status every client can draw on someone else | its own payload, sent on change and on `StartTracking` (vanilla syncs only your own effects) | [powers/amplification.md](powers/amplification.md) (`SuperchargedPayload`) |
| A status the struck body feels (ringing ears, swimming sight) that grows with exposure | the server counts a 0-1 level per body and sends it only when a hit raises it; every client drains it on the same rule; sound, sight and a body sway on the client | [powers/sonic.md](powers/sonic.md) (`SonicDaze`, `SonicDazeClient`) |

## Moving bodies

| I need... | Pattern | Read |
| --- | --- | --- |
| A dash over 3.9 blocks a tick | `SkyburstMotionPayload` each tick | [powers/flight.md](powers/flight.md) |
| Any fast move that can't pass through walls | `SpeedService.swept` (returns a position) | [powers/flight.md](powers/flight.md) |
| A short hop | `setDeltaMovement` plus the vanilla motion packet | [powers/radiation.md](powers/radiation.md) |
| A landing that always comes, and no fall damage after | a timeout, a ten-tick cushion | [powers/radiation.md](powers/radiation.md) |
| A ground dash, a flip, a skid | `StyleMotion.dash`, `impulse`, `skid` | [fighting-styles.md](fighting-styles.md) |
| To nudge a player without killing their momentum | do it on their client | [powers/flight.md](powers/flight.md), [powers/superspeed.md](powers/superspeed.md) (run stop) |
| A fast orbit | an ideal point runs round the circle | [powers/flight.md](powers/flight.md) (Tempest) |
| To turn a player without moving them | `connection.teleport` with absolute coordinates | [awakenings.md](awakenings.md) |
| A smooth scripted path | `PowerCombos.glide` | [power-combos.md](power-combos.md) |
| A route through caves | bounded breadth-first search | [awakenings.md](awakenings.md) |
| Carrying | `CarryAnchorEntity` | [powers/flight.md](powers/flight.md) |
| A chain of teleports behind targets | a ticked sequence | [powers/time.md](powers/time.md) (Moment's Edge) |
| A vortex, whirlpool or storm | a new style of the shared tornado | [powers/flight.md](powers/flight.md), [powers/hydrokinesis.md](powers/hydrokinesis.md) (Maelstrom) |

## Stamina: how it is built

Moved here from AGENTS.md's "Stamina and balance" (December 2026), which keeps the rules every task needs. The rules
and the full table are in [docs/stamina-balance.md](../stamina-balance.md); numbers change in `tools/balance.py`.

- **What the table can say.** An entry with `energy: -1` passes the code's value through (Mimicry's Echoes already
  pay the copied move's balanced cost). The table can also set `unlock` (read by
  `AbilityActionDefinition.unlockLevel()`), `drain` and `per_block`, and fighting-style moves as
  `style_<power>_<move>` (`PowerBalance.styleEnergy`).
- **Stamina is fractional.** `PlayerEnergyService.getStamina` is exact; `getEnergy` rounds down for code that thinks in
  whole points. Recovery runs every tick (`PlayerEnergyService.tick`, from the player tick) and a small
  `StaminaPayload` carries the bar; the full power sync no longer goes out on every change.
- **Two ways to spend.** `tryConsume` / `consumeUpTo` are for moves: they pause recovery for
  `staminaRecoveryDelayTicks` (1.5 s). `drain(player, amount)` is for anything held (flights, toggles, beams, streams,
  a morph's upkeep): fractions are fine and it never restarts the pause. A held power must use `drain`, or flying
  would stop recovery for good.
- **Held for as long as it is paid for.** `energy/StaminaDrain.start(player, id, perSecond, holdsRecovery, onEmpty)`
  takes stamina every server tick and calls `onEmpty` when the bar can't pay; `stop` ends it quietly. Still World
  (`TimeStopService.hold`) and Between Seconds (`TimeSlowService.hold`) use it with `holdsRecovery` true, and end on a
  second press (`deactivateOnPress`). `start` still gives the old fixed-length field to scenes, intros and tests.
  Drains tick on the server tick and keep their `ServerPlayer`, so they run for game-test players.
- **Costs that depend on what a use will do.** `AbilityAction.travelCost(context)` adds stamina after the table (Fold
  Space: 0.3 a block to the destination its own `destination(...)` search finds, the same one the fold then uses). It
  is not scaled by the table again; skill and rank discounts still apply.
- **The HUD reads `ClientStamina`,** which runs the bar forward on the server's rates between packets and keeps a
  trailing "just spent" value. `PlayerEnergyService.refused(player)` flashes and shakes the bar; call it wherever a move
  is refused for lack of stamina (`AbilityUseService` and `ComboStyle.pay` do).
- **Our HUD makes room instead of fighting other mods for it (`gui/HudRoom`, December 2026).** The stamina bar once
  sat at a fixed `guiHeight() - 49` and stepped over air bubbles and a mount's hearts by hand, so every other mod's bar
  in that stack (thirst, temperature, armour toughness) drew on top of it. It now takes its row with
  `HudRoom.claimRight`, NeoForge's shared `Gui.rightHeight` rule: everything drawn after it (air, vehicle hearts, other
  mods' bars, the action bar and held item name, which read `max(leftHeight, rightHeight)`) moves above it, with no list
  of mods. Iron's Spells' mana bar (registered above `AIR_LEVEL`, anchor `Hunger`) is one: it drew right over the old
  fixed bar. Its `ROOM` (18) covers our numbers too: Iron's draws its 21-pixel image 8 above its row and its mana text
  11 below that, so 16 left them a pixel apart. The ability keys and rings report what they drew each frame
  (`HudRoom.keysDrawn`); Simple Voice Chat's group heads, drawn at 4,4 in the same corner from its
  `RenderGuiLayerEvent.Post` on the hotbar, ask `HudRoom.belowKeys` through `mixin/VoiceGroupHudMixin` (a
  `@WrapOperation` on its move to the configured spot, `require = 0`, applied only with `voicechat` installed), and so
  does FTB Ultimine's info panel (top left, inset 2, drawn after every layer while its key is held) through
  `mixin/UltimineHudMixin`, on `renderGameOverlay`'s one `translate`. Read the other mod's bytecode (`javap -c`) for the
  exact call before wrapping it, and fit `belowKeys` to its anchor: a negative or far-off spot is the player's choice. A mod
  that draws at a fixed spot is moved by the player instead: `hudKeysX/Y` in the client config, and the Effects
  Settings button "Ability keys". A new piece of our HUD in a shared stack takes its room through `HudRoom` too.
- **Practice discount.** `AbilityRanks.energy` takes 4% off per Power Level since an action unlocked (its
  `definition().unlockLevel()`, so skills and class abilities count from their node's level), capped at 30%, then
  Rank III's 10%. Activation and every HUD path go through it; held drains don't. Tests that check a charged cost
  must compute it with `AbilityRanks.energy`, not read the table.
- **Menus describe costs with `PowerBalance.describe(path, energy)`** ("20 + 12/s stamina"), so held and distance
  costs read the same on the Loadout and Build pages.
- **Photographs:** `tools/stamina-preview.init.gradle` (`uitest/StaminaHudPreview`, flag `heroes.preview.stamina`)
  shoots the bar full, just spent, recovering, during Still World, low and refused into `build/stamina-preview/`.
  A preview must call `PlayerPowerSyncService.sync` after granting a power, or the HUD doesn't know it has one.

## Reusable patterns from stamina bookkeeping

- **A never-started pause still goes into a packet.** `PlayerEnergyService.State` once used `Long.MIN_VALUE` for
  `pausedUntil`: subtracting the current time overflowed, sending a 2,147,483,647-tick recovery countdown on a fresh
  sync (and 1,000 on a refusal). Use a safe negative timestamp for both it and `sentAt`.
- **Spending up to a cost includes the final fraction.** `PlayerEnergyService.consumeUpTo` once floored stamina before
  paying, so overexertion kept 0.75 stamina and never paused recovery. Subtract the exact payment and return whole
  points only for callers that use that count. `energy/StaminaAccountingGameTests` checks both packets and payments.
- **Anything that runs while its key is held pays while it runs.** Every action that overrides `release` (or a
  `SimpleAction` built with `.release`) and keeps going between press and release needs a per-second cost: a
  `StaminaDrain.start` with `PowerBalance.drain(id, fallback)`, stopped on every path that ends it (release, Shift-stop,
  `stopAll`/`forget`, `clear`, and the drain's own `onEmpty`), or an `OverexertionService.drain` on its pulse. Cyclone once
  skipped its first three seconds and its anchored storm, Wind Arms, Tempest and Maelstrom paid only to start, and the
  Meltdown Beam (`RadiationService.startEmission`) and Read Mind (`TelepathyFocus.start`) were free for as long as they
  were held. Put the rate in `tools/balance.py` as `drain=`, and test a paid second plus a collapse ending it
  (`energy/HeldWindGameTests`, `meltdownBeamPaysStaminaEverySecondItIsHeld`). Hold-to-charge moves that fire once on
  release (spears, Inferno, Crescendo, Rock Strike) are one cast and don't drain.
- **Past an empty bar a held power over-exerts; it doesn't end** (December 2026, the user: "slowing down time, it may
  hurt half a heart the longer they have it and no stamina, nose bleed. Flight, half a heart. Red on the player's
  screen closing in the lower health they are"; Trello #240 raised each strain to a heart and a half, with
  Weakness II for 30 s). One place: `energy/OverexertionService`. A held power pays through
  `OverexertionService.drain(player, amount)` (a `StaminaDrain` does it for you; a pulse calls it instead of
  `PlayerEnergyService.drain`). It pays from stamina while it can; past that it spends what is left, marks a strain
  and returns true, so the power runs on; it returns false only once the body has given out, and the caller ends the
  power on the same branch it always had. Award Mastery only for what stamina paid (`if (!straining(p))`), or
  straining becomes a free Mastery farm. Rules the first draft broke:
  - **A due strain lands on a payment, never in the tick loop.** Strains landing on the service's own tick kept
    hitting for the 22-tick grace after the key was let go; now `strain` applies the half-heart when the power next
    pays, so letting go costs nothing more and a once-a-second pulse (Flight) takes at most one a second.
  - **It never kills.** `harm` never takes health under `FLOOR` (one heart); reaching it calls `collapse`: blind,
    still (Jump Boost 200 wraps to no jumping, as `SylarDuel.knockdown`), fall cancelled (`StaminaEvents.fall`),
    `DazePayload` once landed, `PowerRules.canActHeldInTime` and `immobilized` say no, `wake` after `KNOCKDOWN`. The
    Shift-overexerted move (`apply`) goes through the same `harm`.
  - **Its damage type is its own** (`heroesevolved:overexertion`): armour, effects, resistance, enchantments and
    knockback don't touch it, and it is in `#minecraft:bypasses_cooldown`, or a hit inside the hurt cooldown (or any
    hit on an unticked test player after the first) is swallowed.
  - **Nothing else may hide the price** (the user: other mods' regen must never keep a straining player from getting
    very low). While `straining` (collapse included) `StaminaEvents.heal` cancels every `LivingHealEvent` at LOWEST,
    and the strain's `ceiling` (health only falls) puts back health anything raised with `setHealth`; `harm` sets
    health to its target after `hurt` if another mod cut or cancelled the hit, and gives back absorption it soaked.
    Only `abilities.invulnerable` (creative, spectator) is spared. Test: `nothingElseCanKeepTheBodyFromPaying`.
  - **Recovery holds while straining** (`PlayerEnergyService.currentRegeneration`), so the bar stays empty and the
    strain doesn't flicker on and off as recovery trickles in.
  - **Upkeep that isn't a power being pushed passes `overexerts` false** to `StaminaDrain.start` (conjured coats and
    armour, the portal offering, the End altars) and still ends at an empty bar.
  - **The nosebleed is one long piece, not refreshes.** `Piece.OVEREXERTION` at scale 1 wells up; scale 2 carries on one
    already running (no fade-in), so the refreshes after each strain and the fade after letting go never restart it.
  - **The red edge reads health on the client** (`EnergyHudOverlay.renderOverexertionBorder`); the server only keeps
    `ClientOverexertionState` alive with a 30-tick `OverexertionEffectPayload` every 10 ticks while straining.
  - Tests: `energy/OverexertionGameTests` (pace, release, floor, collapse, upkeep, Shift move). A test player needs
    `isInvulnerableTo` false and `spawnInvulnerableTime` 0, or no strain lands. Tests that once emptied the bar to end a
    held power now empty it, check the strain, then `collapse` and check the end.
- **Damage answers to its stamina.** `tools/balance.py` keeps a `DAMAGE_AUDIT` entry for every tree active, signature,
  Ultimate and fighting-style move, measured from the Java (the full sequence on one target at the unlock tier,
  pulses and hops counted, invulnerability resets checked), and fails if one is missing or more than 30% off what its
  cost buys. A new or reworked move adds its `reviewed(...)` line in the same change; fix a miss by changing the
  damage in code, not by inventing a utility reserve.

## Keeping it cheap (December 2026 performance audit)

Code asked for every mob, entity, block change, block entity or frame multiplies by thousands. Each of these cost
real milliseconds a tick or frame until it was fixed; copy the fix.

- **Ask one static "anything active?" first, before any map lookup, attachment or NBT read.** `Mob.getTarget`, line of
  sight and brain memories went through Time Veil's gift and guest lookups for every mob, many times a tick, with no
  veil anywhere; every mob's own tick, `MobTimeSync` (a walk over every loaded entity) and every gifted mob asked
  `TemporalMobTime.interval`, which read each one's gift first with no field on the server. Now `TimeVeil.veiling()`
  and `TemporalMobTime.anyoneHeld()` (five `isEmpty` checks) come first. Others: `CryoService.isFrozen`,
  `CryoTechniqueService.preserved`, `TimeRewindContainers.watching`, `BlizzardFog.calm`, `SetPieceClient.idle`.
- **Check the cheap condition before the expensive one.** `FlightDynamicsService.tick` asked every power rule
  (`PowerRules.canAct`, which scans the inventory for the necklace) for every player each tick before the one-read
  "is a flight session on?".
- **Never search for a foe every tick per mob.** `GiftedMob.target` ran a box query and a line of sight per candidate each
  tick for every gifted mob with no foe (village guardians never have one). It now searches every `SEEK_TICKS` of the
  mob's own ticks and keeps what it found while it still qualifies (`stillFoe`). Put `hasLineOfSight` last in a filter.
- **Don't copy a collection to walk it on a hot path** (`Dampening.field` copied its field set on every power check);
  walk it with an iterator, and return a shared `List.of()` for "none" (`SetPieceClient.on`, asked for every body drawn).
- **Re-save only what changed.** Rewind's container capture saved every block entity in 64 blocks four times a second
  per time user; it now re-saves one only when `Level.blockEntityChanged` fires for it (`mixin/BlockEntityChangedMixin`,
  the same signal chunk saving relies on), when it is a new object, or after a staggered refresh
  (`TimeRewindContainers`). Saved data marks itself dirty only when something changed (`Traces` once wrote 600 marks at
  every autosave).
- **A static map keyed by mob or player needs a way to shrink:** prune by "is it still loaded?" on a slow timer
  (`Traces.forgetStale`), not only on server stop.
- **A budgeted world build spends only what the tick has spare** (`FractureCity.budget` reads
  `getAverageTickTimeNanos` minus its own smoothed share), never a flat 12 to 36 ms on a server already behind.
- **A timed list is walked only when something can be due.** `TemporaryBlocks.tick` walked up to 12,000 placed blocks
  every tick to melt none; it now keeps `nextWalk`, the soonest melt in server ticks (a world's clock never runs ahead
  of the server's), lowered by every `put`.
- **Look for a block in a chunk's palettes before reading its blocks.** `EclipseCharging.soak` read 4,225 columns per
  player each second looking for Helixite; `LevelChunkSection.maybeHas` rules out a whole chunk at once.
- **Answer a question from the saved data when tidying it can't change the answer.** `SkillTreeService.has` (about
  150 callers, many per tick) built and copied the whole tree each call; tidying only removes innate skills, which
  answer first.
- **Before a deep `CompoundTag.equals`, compare something cheap that must also match** (`TimeRewindEntities.capture`
  checks the position first: a moved entity's tag can't be equal).
- **A state packet goes out on change, plus a heartbeat just inside the client's lapse,** never on a flat timer
  (`PyroFlightService.sync`, `InvisibilityService`'s optical state, `FlightVisualSyncService`; a new tracker is sent
  the state on start-tracking). A private copy of vanilla entity data (`PrivateGlow`) is re-sent when the real data
  changes, on start-tracking (vanilla re-sends the real data then) and on a slow backstop.
- **One action, one sync.** `AbilityUseService.activate` holds `PlayerPowerSyncService` (`hold`/`release`) so every
  part of a press that asks for a sync gets one, sent at the end with the final state.
- **Geometry that is the same every frame is drawn once and replayed** (`Canvas.Recording`, `CryoConstructArt`):
  record world positions, not camera-relative ones, and throw the recording away on every input it read (blocks,
  daylight, the ground under it). Never record a camera-facing pass.
- **Don't attach data to every chunk by asking for it:** `getData` creates the attachment (and it is saved with the
  chunk). Ask `hasData` first on chunk load (`TemporaryBlocks.recover`).
- On the client: **a set piece's `live()` means "something to draw now", not "could draw"** (`ComboArt.live` was true for
  everyone past Power Level 3, so the whole set-piece pipeline ran every frame); **entity scans a drawer needs are made
  once a tick, not per pass per frame** (`ComboArt.foes`, `SylarArt.sylars`); **write vertices straight in**
  (`addVertex(x, y, z)`): `addVertex(Matrix4f, ...)` allocates a `Vector3f` per vertex, and the canvas matrix is the
  identity (`Canvas.v`, `CloudMesh.puff` turns positions once per vertex when it is not).
- **A big mesh is worked out by every free core** (`client/effects/FastMesh`, `BlastRenderer`). The Last Day's blast is
  250,000 vertices; built on the render thread it was 15 to 22 ms a frame, most of the frame in a modpack. Each piece is
  a record that knows its size and writes its own stretch of one buffer, so it may read only what it was handed: no static
  that changes mid-frame, no shared scratch array (a `ThreadLocal` one is fine). Shared corners are written once and indexed.
- **What hangs still is worked out once** (`BlastRenderer.Shape`): split each vertex into what depends on the thing (place,
  colour as lit) and what depends on the eye (haze), keep the first while its clock stands, and do only the second each
  frame. 21.8 ms fell to 1.2. The key must hold everything the shape was made from; prove a rewrite by building the old
  classes' mesh and the new one's from the same camera and comparing every vertex, not by looking at two photographs.
- **Nothing is read from the disk in a frame that matters** (`client/Warmup`). Java reads a class the first time it is
  used, and the game a picture the first time it is drawn, with the frame waiting: the first gesture of a session asks
  every power's poses "is it yours?" and stopped a film for 2.3 seconds on a busy disk; a title's picture took .7. The
  classes under `client`, `motion` and `render` are read at the title screen by one quiet thread (nothing to register: it
  goes by package), and a film calls `Warmup.picture` for each of its pictures as it begins (`GroundLetters` does for its own).

## Drawing it

Read [animation-guide.md](../animation-guide.md) first; these are the code patterns behind it.

| I need... | Pattern | Read |
| --- | --- | --- |
| A hand of light that reads at noon, curled, spread, posed | `KineticArt.hand` (filled palm, glass fingers) and `claw` | [powers/telekinesis.md](powers/telekinesis.md) |
| A construct the player watches assemble | blueprint, fragments from the hand, snap, sheen; the server builds on the drawing's schedule (`Job.paced`, `AssemblyGeometry.panelArrival`) | [powers/matter-assembly.md](powers/matter-assembly.md) |
| A spendable resource orbiting the body that flies home when returned | a pool + state payload, eased client mirror, `drawLive` orbit, a return piece | [powers/matter-assembly.md](powers/matter-assembly.md) (`Matter`) |
| A projectile that reads at speed | one short piece per server step (crystal crosses the step in a tick, tail fades), a flash piece per ricochet | [powers/matter-assembly.md](powers/matter-assembly.md) (`MATTER_SHARD`) |
| A coherent look for a whole kit | one art class, a few primitives, one palette | [powers/flight.md](powers/flight.md) (`FlightArt`), [powers/electrokinesis.md](powers/electrokinesis.md), [powers/sonic.md](powers/sonic.md), [powers/invisibility.md](powers/invisibility.md) |
| A variant without a new piece | a flag added to the piece's `scale` (clamped 0.05 to 64 on the client) | [powers/pyrokinesis.md](powers/pyrokinesis.md) (`BLUE_SCALE`), [powers/mimicry.md](powers/mimicry.md), [powers/shapeshifting.md](powers/shapeshifting.md) |
| A held effect | short pieces re-sent with fades | [powers/radiation.md](powers/radiation.md), [powers/electrokinesis.md](powers/electrokinesis.md) |
| A held piece that stops the moment it ends | `SetPieceClient.superseded` | [powers/invisibility.md](powers/invisibility.md) |
| An effect that lasts as long as a state | live drawing, no packet per frame | [powers/flight.md](powers/flight.md), [powers/pyrokinesis.md](powers/pyrokinesis.md) |
| Effects from the visible hand | a reach from `motion/BodyAnchors`' shoulder, in geometry shared by server and art | [powers/pyrokinesis.md](powers/pyrokinesis.md) (`PyroGeometry`), [powers/electrokinesis.md](powers/electrokinesis.md) |
| First person that doesn't fill the screen | gestures at the view's edge; fade near the camera | [powers/superspeed.md](powers/superspeed.md), [powers/mimicry.md](powers/mimicry.md), [powers/shapeshifting.md](powers/shapeshifting.md) |
| A pose per maneuver | phase flags and `phaseAge` | [powers/flight.md](powers/flight.md) |
| A held pose that doesn't droop | the held list, `Gestures.HELD` (package `motion`) | [powers/hydrokinesis.md](powers/hydrokinesis.md), [powers/sonic.md](powers/sonic.md) |
| A move to keep its own gesture | leave it out of `effects/ArmPoseActions`, which runs last | [powers/radiation.md](powers/radiation.md) |
| The body to move with a gesture: weight, waist, head, planted feet | the [animation skill](../../.claude/skills/minecraft-animation/SKILL.md) and `motion/Gestures.body` | its [rig.md](../../.claude/skills/minecraft-animation/references/rig.md) |
| The whole model to spin, flip or lean as one piece | `FightingStylePoseRenderer` | [fighting-styles.md](fighting-styles.md) |
| Water, blood or colour that reads at noon | the coloured body in SOFT, rims in GLOW | [powers/hydrokinesis.md](powers/hydrokinesis.md), [powers/regeneration.md](powers/regeneration.md) |
| An aura that follows the body | a render layer that draws the model again a size larger (`client/SuperchargeField`); with arcs from the posed parts and its own first-person shell, `client/ElectroChargeField` | [powers/amplification.md](powers/amplification.md), [powers/electrokinesis.md](powers/electrokinesis.md) |
| Afterimages, ghosts and copies of bodies | `SpeedAfterimages`, `ElectricalAfterimages`, `VibeEchoes`, `BodyCopies`; **a copy wears and holds what its body did**: snapshot `Likeness.gear` with the pose (and `Likeness.hold` before `setupAnim`), then `Likeness.draw` **before** the body's skin, in the same tint and fade: each faded type flushes in the order asked, so the gear's depth hides the skin under it (skin drawn first showed a face through a glass helmet). Its armour goes through the NeoForge armour hooks (a suit's own model and dye) and its items through `ItemInHandRenderer`; glints are left off. Restore a shared renderer model's arm poses afterwards. **Redrawing gear in one look (`Likeness.as`) takes only what is written the way that look is** (`Likeness.redrawable`: the same vertex format and mode); anything else is left off. A coat's glow (position and colour only) once went into Arc Step's entity-format field and crashed the game at the next flush, blaming whatever item was held (December 2026) | [powers/superspeed.md](powers/superspeed.md), [fighting-styles.md](fighting-styles.md), [powers/vibe.md](powers/vibe.md), [power-combos.md](power-combos.md) |
| A player drawn as something else | a client-only stand-in | [powers/shapeshifting.md](powers/shapeshifting.md) |
| A changed skin | repaint a copy of the skin | [hazards-and-suits.md](hazards-and-suits.md) (`BurnClient`) |
| A screen effect | a post chain | [powers/vibe.md](powers/vibe.md) |
| Air, heat or space that bends what is behind it (shock waves, heat haze, warped space) | `Refraction.band`/`halo`/`streak` queued in SOFT, flushed through the `heroes_refract` shader between SOFT and GLOW; off under Iris, scaled by Distortion Effects | [powers/sonic.md](powers/sonic.md), "The voice as force" |
| A star, plasma, glass, caustics, cast light, an aurora curtain, a mark on the ground, polished metal | `Radiance`, one per-pixel shader with every look in it, and baked tiles under a shader pack | [shaders.md](shaders.md), "Light worked out per pixel"; `SunbornArt`, `AuroraArt` |
| A camera that watches a big effect | `TempestCamera`; never `setCameraEntity` | [powers/flight.md](powers/flight.md) |
| A soft glow texture (halo, corona, flare) in the world | draw it with `GameRenderer.getPositionTexShader` and tint it with `RenderSystem.setShaderColor` (reset after): vanilla's `position_tex_color` shader throws away every pixel under 0.1 alpha and cut the Eclipse's corona into hard-edged blobs | `render/EclipseSkyRenderer.sprite` |
| Something in the sky that rides with the sun | draw at `AFTER_SKY` in the sun's frame (`YP -90`, then `XP` by `getTimeOfDay`); hide vanilla's moon while it stands in for it (`EclipseOneMoonMixin`), and turn clouds off in previews, which draw in front of the sky | `render/EclipseSkyRenderer`, `uitest/EclipsePreview` |
| Something seen from very far off | live drawing, scaled near the camera | [village-events.md](village-events.md) (flares), [story-and-scenes.md](story-and-scenes.md) (the sky fight) |
| A fast mover that doesn't vanish | widen culling along its travel | [powers/flight.md](powers/flight.md) |
| A copy of a body drawn away from it (a lifted or falling stand-in, a door's double) | widen the real body's culling to cover its copies (`BodyCopyBoundsMixin` asks `BodyCopies.bounds`); a vertex wrapper finishes a quad on its format's elements, never on a normal (text has none, and a held glyph was written into an ended batch); never draw a whole entity inside a set-piece pass: queue it, draw it after the mesh and restore the pass's shader, depth and cull (`BodyCopies.figures`) | `client/effects/setpiece/BodyCopies` |
| A readout on the HUD | a ring gauge in `HudGauges` | [hazards-and-suits.md](hazards-and-suits.md) |
| Quieter effects for players who ask | `minimal()` / `detail()` | [powers/flight.md](powers/flight.md) |

## Sound and feel

| I need... | Pattern | Read |
| --- | --- | --- |
| A sound for every action | `PowerSounds` tables, one hook | [audio.md](audio.md) |
| A sound heard far away | a fixed-range event matched in `sounds.json` | [powers/flight.md](powers/flight.md) |
| A tremor | `CameraShakePayload.sendAround` | [powers/flight.md](powers/flight.md) |
| A cue only the user hears | a sound packet to one player | [audio.md](audio.md) |

- **An action with its own recovery exposes it through `AbilityAction.recovery`.** Generic cooldown snapshots
  alone hid Morph's exposure lock and Instinct's per-form waits. `PlayerPowerSyncService` uses the returned end and
  duration for keyed and wheel loadouts; keep the same question when another action owns an internal recovery.
