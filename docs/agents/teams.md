# Teams and allies (agent notes)

Player doc: [docs/teams.md](../teams.md). Package `team`: `TeamData` (saved data `heroesevolved_teams`), `HeroTeams`
(the service and events), `Allies` (the one question), `TeamCommands` (`/heroteam`, `/heroesevolved teams`). Client:
`client/ClientTeam`, `gui/screen/TeamScreen` (hero menu tab `TEAM`), payloads `TeamStatePayload` (to the client) and
`TeamActionPayload` (to the server; acts only as its sender).

## How it works

- **A hero team is mirrored onto a vanilla scoreboard `PlayerTeam`** named `heroes_<id>`, with friendly fire off and
  see-friendly-invisibles on. Almost every friend/foe helper in the mod already asked `isAlliedTo` / `canHarmPlayer`,
  and `ServerPlayer.hurt` refuses player-caused damage when `canHarmPlayer` is false, so the mirror alone makes guns,
  arrows, blows and most powers spare allies. Tamed pets answer `getTeam()` with their owner's team.
- **The saved data is the truth; the scoreboard is rebuilt from it.** `ServerStartedEvent` removes orphaned
  `heroes_` teams and re-mirrors the rest; logins re-mirror. Invitations are kept in memory only.
- **A server's own scoreboard team wins.** `mirror` never moves a name off a team that doesn't start with
  `heroes_`; inviting or accepting is refused with `SERVER_TEAM`.
- **Scoreboard teams work by name,** so game tests give every `FakePlayer` a unique name.

## The one question

- **`Allies.allied(a, b)`** is the friend/foe question: the same entity, the same owner (a pet stands for its
  owner by `OwnableEntity.getOwnerUUID()`), the same hero team, or vanilla `isAlliedTo` either way. `StyleOps.isFoe`
  and `isFriend`, `FlightSkillService.isFriend`, `TelekinesisService.friendly`, `ExpansionSkills.hostile`,
  `SkillActionService.hostile`, `SonicService.canHit`, `SpeedService.canHit`, `MatterAssemblyService.canHarm` and the
  Space-Time aim all call it. Add a branch here; never write a second copy.
- **`Allies.spares(caster, target)`** is for code that pushes, freezes, slows or pulls without dealing damage
  (vanilla only blocks damage): true for allies, and for any player when PvP is off or `canHarmPlayer` says no.
  Raw sites that use it: Cryo's Cold Dome, ice bolt and flash-freeze aims (they look past allies), ice spike, deep
  freeze and blizzard; Geokinesis's `Earthworks.launch`; Quake's beam, area, shove and wave; Regeneration's aura and
  fan against the undead.
- **`Allies.shielded(a, b)`** is the harm question: `allied`, except between two players on one hero team whose Team
  PvP is on (`Allies.sparring`, from `TeamData.Team.friendlyFire`, saved as `pvp`; the mirror sets
  `setAllowFriendlyFire` from it). Every "may this hit them" helper asks it: `StyleOps.isFoe`, `ExpansionSkills.hostile`,
  `SkillActionService.hostile`, `SonicService.canHit`, `SpeedService.canHit`, `MatterAssemblyService.canHarm`, the
  Space-Time aim, Flight's takeoff blast, hostile and deflection checks, Telekinesis's hostile and deflection checks, and
  `Allies.spares`. Help (`StyleOps.isFriend`, `FlightSkillService.isFriend`, `TelekinesisService.friendly`) keeps
  asking `allied`, so heals and carries still reach a sparring teammate. Pets are never sparring. A new harm check asks
  `shielded`; a new help check asks `allied`.
- **`StyleOps.isFriend` keeps the PvP-off rule:** any player is a friend unless both are on different teams.
- **`Allies.foe(caster, target)` is the whole "may a harmful power strike this" question (December 2026):** not the
  caster, alive, not a spectator, not `spares`, not an armour stand, not a body someone is carrying. About twenty powers
  each kept a copy, and they disagreed: armour stands soaked chain and homing slots for Electro, Pyro, Hydro and Flight
  (and AoE knocked the armour off displays), only Flight-based checks spared a carried body, and Shapeshifting's
  instinct skipped the PvP test. `FlightSkillService.hostile`, `StyleOps.isFoe`, `ExpansionSkills.hostile`,
  `SkillActionService.hostile`, `SonicService.canHit`, `SpeedService.canHit`, `TelekinesisService.hostile` and
  `ShapeshiftInstinct.hostile` are now this, narrowed where a power means it (Pyrokinesis, Hydrokinesis and the
  fighting styles also spare villagers; Telekinesis also needs `eligibleTarget`). A new foe test starts from it.

## Reusable patterns

- **An area effect that isn't damage needs its own guard.** The Cold Dome froze allies even after the scoreboard
  mirror, because freezing and shoving never reach `hurt`. Any new area loop that moves or slows entities calls
  `Allies.spares` (or a helper that does) before acting.
- **Heals go only to `bonded` targets.** Regeneration's aura once healed every player in range, enemies in PvP
  included; it now heals `entity == player || bonded(player, entity)`.
- **Hazards are excepted on purpose.** Meltdown fields, nuclear fallout and Quake's explosive detonation are "nobody's
  blow" and still hurt allies; the Guide and player doc say so.
- **Capture a final copy for lambdas** after a team variable is reassigned (`TeamData.Team joined = team`).

## Checking it

`py -3 tools/test.py team` runs
`team/TeamGameTests` (invites, the mirror, leaders, the helpers, pets, area effects sparing allies). The Team page is
photographed by `tools/team-preview.init.gradle` into `build/team-preview/screenshots/`.
