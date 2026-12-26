# Missions, and what somebody who dies in one keeps: notes for agents

The user, December 24, 2026: "If everyone dies in a quest mission or a story mission in 2.0 keep inventory would be on for them".
The coordinator read it as any death in one, not only when all of them fall. What the player sees: "If you die on a mission" in
[the-new-world.md](../the-new-world.md). Code: `mission/`.

| Piece | Class |
| --- | --- |
| Which places are a mission, and when: the one question, `Missions.at(player)` | `mission/Missions` (`ALL`, a line each) |
| What a death in one keeps | `mission/KeptBelongings` |
| Where the game asks | `mixin/KeepsBelongingsMixin` (`ServerPlayer.die`), `WakesWithBelongingsMixin` (`PlayerList.respawn`), `KeepInventoryRuleMixin` (`GameRules.getRule`) |
| Tests | `mission/MissionDeathGameTests`; where each mission is: `reborn/RebornMissionGameTests`, and lines in `ShipGameTests`, `NightsGameTests`, `TurningGameTests` |

## Adding a mission

**Every new quest or story mission of the new world gets a line in `Missions.ALL`:** an id for the log, and an `in(ServerPlayer)`
beside the code that runs it. It is asked while they die, so it must not need them alive, on a list of the living, or the same
object as before (somebody who came back is a new `ServerPlayer`: compare UUIDs). It says yes in the mission's own place while the
mission is on, and no on the way there and once the story has moved on. A new dungeon needs nothing: `Dungeons.in` is every one of
them, always. Ask it in a test, once in and once out.

| Id | Yes while |
| --- | --- |
| `tour` | Lily is walking them round, within `Tour.WITH` of her |
| `barn` | The first night, within `BarnNight.ROUND` of the barn |
| `first_night` | The Endborn's first visit, near any of them. Later nights are the world's own and aren't one |
| `ship` | From the tracker until they are past her, inside `Ship.KEEP` |
| `dungeon` | Anywhere inside a dungeon, story or not |
| `noonday` | From the tracker's second call to the end of the run, inside `TowerGeometry.KEEP` |
| `crash` | Chapter Two's crash site: from the moment the Endborn turn round until the last is down (`Listeners.in`), within `CrashGeometry.ROUND` |
| `guynorman` | At his table while supper is told, and in his house or under it once his door stands open (`Underneath.in`) |
| `night` | Anywhere in the first town while he goes from door to door, and in both its films (`NightCall.in`) |
| `flare` | At a mast still to be turned or with its guards about, in Noonday's yard once all are turned, and round any fight with the Director |

## How a death keeps things

- **It is the keepInventory rule itself, on for one player while they die and while they wake,** and nothing else. The first
  version only stopped vanilla's own drops (it was the End finale's alone), and a gravestone mod emptied them all the same: Epitaphs
  reads the rule in its own `LivingDeathEvent` listener and clears every slot into a grave. Curios, Accessories, Backpacked, Cosmetic Armor
  and Tool Belt all ask the rule too, so with it on they each do what their own users expect, and nothing is stashed or handed back
  by us that could be lost or doubled.
- **The mixin is on `getRule`, not `getBoolean`,** which calls it: Epitaphs reads `getRule(...).get()`.
- **The scope is a thread's, and nests.** A blast that kills two judges each for itself, and single-player's client asks the rule on its own thread.
- **What was decided is on the body** (`ModDataAttachments.KEPT_BELONGINGS`, saved, not copied on death), so leaving from the death screen, or a
  mission that ends before they press the button, changes nothing. Every death is judged afresh.
- **A power that saves somebody as they die** (Duplication's `Homebody.saves`) runs inside that death, so it only has to ask the rule
  before it drops anything, and say which happened.
- **The End's finale asks here too** (`why`), and so does a last light (`BossLives.spares`), which other mods hear of as a death before
  it stops being one. Lives, the refuge and the Wither's rules are `combat/BossLives` and `endgame/FallenFighter`'s, as they were.

**Testing with the pack's mods.** Curios comes with `-- -Pcurios`; Backpacked with `-Pbackpacked` where CurseForge can be reached. Epitaphs (it needs
NeoForge 21.1.248: `-Pneo_version=21.1.268`), Cosmetic Armor Reworked and Tool Belt are on CurseForge only: put the pack's own jars on `localRuntime` from
an init script outside the repository, never in it. `MissionDeathGameTests` looks for Epitaphs' graves by itself.
