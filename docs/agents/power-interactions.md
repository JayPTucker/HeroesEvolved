# Powers working together: notes for agents

The first power that acts on another (a speedster containing a radioactive player's blast). Read it before making any two powers interact. What the player sees: [superspeed.md](../superspeed.md).

Part of the notes for coding agents: start at [AGENTS.md](../../AGENTS.md).

## Reusable patterns from powers working together (speedster containment)

A speedster can run rings round a radioactive player to cool them or hold in their blast
(`speed/SpeedContainment`; docs in [docs/superspeed.md](../../docs/superspeed.md)). It is the first power that acts
on another, and these are the patterns to reuse for the next one.

- **One key, two meanings by context.** The Cyclone key starts a containment run when a hot radioactive player is
  in reach (`SuperspeedAbility.CycloneOrArms.activate` tries `SpeedContainment.start` first), and a Cyclone
  otherwise. Its release goes to whichever is running.
- **The other power exposes a small API, not its internals.** `RadiationService.critical(player)`,
  `hold(player)` (push the warning and the charge back a tick) and `defuse(player, core)` are all the speedster
  needs; it never touches the radiation maps directly.
  - For either kind of reactor (a player or a villager in meltdown), ask `RadiationService.aboutToBlow(t)`,
    `holdBack(t)` and `defuse(t, core, by)`.
  - The speedster's run and the Invisibility bubble (`ForceFieldService.holdReactor`) both use these. A third
    containment should too.
- **Reuse the drawing.** The run is a Cyclone view with a new style (`SpeedCyclonePayload.CONTAIN`): the client's
  runner, trail and wind come for free, a faster lap is one multiplier in `SpeedCyclone.View.angle`, and
  `SpeedArt.containment` draws only what is new on top.
- **Cost that can kill, by tier.** Strain is paid in stamina first and health after
  (`staminaPerHeat` / `healthPerHeat`, kinder at tier 5), with fractional costs carried over in a debt.
  The killing blow is checked *before* it lands, so the death can be special.
- **A special death.** A custom damage type (`data/heroesevolved/damage_type/disintegrated.json`, its death
  messages in `en_us.json`, and the `bypasses_*` damage tags so armor and Resistance don't blunt it) gives the death
  its own message. The `SPEED_DISINTEGRATE` set piece draws the body breaking into cubes, and
  `SpeedArt.disintegrating(id)` hides the real body and corpse while it plays (checked in `SpeedCyclone.hide`).
- **A defence another power provides.** Shield-making powers survive a nuclear blast at tier 4+
  (`radiation/NuclearShields`): the blast asks `NuclearShields.brace(target, center, damage)` before it hurts
  anyone, and the fallout skips anyone still `shielded`. Keep the list of which powers count (a map of power ID to
  shield look) in one place, so adding a power is one line.
- **Hold a death back for its animation.** A beaten speedster isn't killed on the spot: the run enters a failing
  phase (`SpeedContainment.disintegrate` → `burning`), the runner is made invulnerable, the client is told with a
  new view style (`SpeedCyclonePayload.CONTAIN_FAIL`) so the stand-in keeps running but slows to a stop over the burn, the
  disintegration piece follows the runner's view on the ring (cubes break off where the runner was when they let go;
  the body is hidden once `SpeedArt.consumed`), and the kill lands when the animation ends. Make sure nothing (a key release) can end the phase early and leave the player invulnerable.
- **PvP gates player-caused damage.** A blast, beam or anything else a player causes can't hurt other players
  where PvP is off, and the game-test server always has PvP off (`setPvpAllowed(true)` is ignored there). Test
  player-on-player rules by calling the rule directly (as the shield test calls `NuclearShields.brace`).

## Reusable patterns from End portal offerings

What the player sees: [end-portal.md](../end-portal.md). `endportal/EndPortalRitual` owns the offerings, `PortalPact` what they have to be;
`PortalGeometry` owns the frame, hands and timings, and `client/effects/setpiece/PortalArt` draws them.

- **The End waits for the story: one question, three doors.** `EndBattle.storyReady(server)` (the way back won, in
  `WayBackData.won()`, or `EndData.completed` for worlds that already won their End) is asked by the ritual's press
  (refusal `portal.heroesevolved.story`), by `EndEvents.travel` (cancels any trip into the End: portals, breaches,
  commands, since all of them go through `changeDimension`), and by `EndEvents.early`, which once a second sends
  listed players already in the End back to their Overworld respawn. Creative and spectator are exempt, as with the
  level gate. Portal tests win the way back in their `Fixture` and restore it on close, so each needs its own batch.
- **An empty bar is not a receipt.** A held drain's `onEmpty` also runs on death/removal. Opening on that callback
  would let an interrupted or externally exhausted caster complete the ritual. `EndPortalRitual` captures a bar,
  pays exact installments with `PlayerEnergyService.drain`, and deposits only after the complete payment and a fresh
  eligibility check. A zero-rate `StaminaDrain` owns recovery and cancellation; it adds no second charge or practice
  Mastery. The world ritual's level, duration and starting threshold are generated by `tools/balance.py` into
  `end_portal_ritual.json`; ordinary ability discounts do not change a whole-bar offering.
- **Remember the contribution, and whose it was.** A paid eye holds a timed imprint with its giver's id and whether they had
  Space-Time then; four on four sides (`PortalGeometry.side`), each from someone else, open the portal, together or one after
  another. Pending offerings are session state; the opened portal is native blocks, and its openers are saved in `PortalPact`.
- **Ask for everything a ritual needs at the first press, and keep the last place for the one it can't do without**
  (`EndPortalRitual.lacks`; the user, December 22, 2026: four players, one with Space-Time). Counting only at the end would
  empty three bars before saying a fourth is missing; and three offerings without Space-Time would leave a side nobody could
  fill. Whoever is in the room is `Plunge.room`, the same people the open portal takes. Space-Time is `SpaceTimeService.awakened`,
  as in `LastCut`, so an empath's echo doesn't count.
- **Whoever opened it and wasn't there is taken after the others** (`BlackHole.owed`, `seek`, `late`): the same `take` as everyone
  else's, ten seconds after a line if they are playing elsewhere, a few seconds after login if they were away. Asking only at
  login left behind whoever was online: a fighter's last life spent against Sylar puts them in the Asylum as he dies. Never out of
  the Asylum (no line either, until they are home), in creative or during another scene, never for a hole that drew nobody
  (the console's), and never again once an admin has let them go or undone their crossing. Whoever waits is looked up by id each
  tick: a death and a respawn make them another `ServerPlayer`, and the kept one would wait for ever.
- **A rule for groups needs a way out for a test world:** `PortalPact.needed` and `time`, on the console's `endportal` row and
  `/heroesevolved portal`. Portal tests and previews set them, or bring four.
- **A contextual hold remembers which input started it.** `AbilityUseService` routes slot/key presses to the frame
  before the usual cast, and routes only the matching release back. Wheel casts have no sustained key and keep their
  normal behavior. Keep the consumed input until key-up even after completion/cancellation: otherwise it releases a
  normal charged action whose press never ran. `EnderEyeRitualMixin` defers only the opening after vanilla consumes and inserts an eye, keeping
  insertion sounds and comparator updates. Ring queries check loaded chunks before touching blocks.
- **A palm aimed at the block underfoot is hidden inside the legs.** The first photographs showed almost no stream.
  `PortalGeometry.focus` lifts a receiving iris just inside
  the frame; the third-person arms and their streams share it, then the light drains down into the real eye.
  `FirstPersonArmGeometry` uses a forward palm near -94 degrees. Leave the GUI on for first-person photographs: F1
  hides the hands themselves. Copy `EndPortalPreview`: it presses real local keys,
  checks Level 15 is refused, and opens the portal both with a visible partner and after natural solo recovery.
- **What takes them through is one voyage per opening** (`endportal/Plunge`; December 22, 2026): PULL → (space) → ARRIVE →
  GREET, beats and paths in `PlungeGeometry`, the client's half in `client/hole/PlungeFilm`, the drawing in `setpiece/PlungeArt`.
  Players are moved to the End once, as the portal swallows them, and held where they will land while their own client plays the
  fall over the loading End; the server waits for every client's `PlungeSeenPayload` (or a limit), so slow loaders are waited for.
- **Its music is one recording through all four parts** ("All the Way Down", `endportal/PlungeScore`, `client/sound/PlungeMusic`), going round in whole bars while anyone is waited for. Move a beat in `PlungeGeometry` and
  `PlungeScoreGameTests` says which second of the recording no longer fits ([audio.md](audio.md), "A scene in parts that wait for one another"). It ends as the Dragon begins to speak.
- **On a scripted path, each client moves its own player and the server only follows.** Teleporting a player every tick jerks
  them, and a server velocity drifts. Both sides read the same curve (`PlungeGeometry.hauled`, `flies`) from the same start tick;
  the server puts them right only once, some ticks after they should be down. Fake players have no client, so the server moves those.
- **A cutscene that ends in a boss fight is a stage of that fight** (`EndBattle.GREETING`, `endgame/Greeting`): the boss is already
  the fight's own, can't be hurt, shows no bar and plays no music, and the same object goes on into the first phase. The console's
  showing uses the same `Greeting` on a stand-in (`Greeting.standIn`), so the two can't drift apart.
- **Real bodies on a space stage:** `SpaceStage.stage(..., bodies)` draws players with the entity renderer after the stage's solid
  shapes, from an eye at zero. Their gesture must not turn the body too (`PlungeArt.falling`): the stage turns them.
- **`ServerLevel.setChunkForced` loads its chunk before it returns**, so holding the End's 256 that way stopped the server for
  seconds just as the pull began. `EndScenery.hold` forces only the middle one (a level with nobody in it ticks only while a
  chunk is forced) and gives the rest tickets through the chunk source; `EndScenery.ahead` starts them loading while the
  offerings are still being given.
- **Film a creature by where its head was drawn** (`SealBody.point(CROWN)`, eased in `PlungeFilm.head`), not by a guess from its
  position, and set the lens for each shot (`ViewportEvent.ComputeFov`): at a player's own wide view a Dragon ten blocks off is
  small. When a close-up shows only horns, the pose is wrong, not the camera: standing, the game bends each length of the
  Dragon's neck further down than the last, so a "bow" added to that curls its face under it (`DragonPose.BOWED`).
- **The titles are the greeting's first beats** (`endportal/ChapterGeometry`: the lens's one path; `client/hole/ChapterTitle`).
  Everything the Dragon does is counted from `PlungeGeometry.COMES`, so a longer title is one number. The lettering is
  `client/effects/GroundLetters`, shared with the new world's (`VolumeTitle`): give it a picture, a spot, a way and where the
  lens will be squarely over it. Pictures come from `tools/generate-volume-title.py`; on pale ground they need its `HAZE`.
  On bare ground lay them `even`: draped over a step, a letter was torn in two until the lens was squarely over it.
  The lens passes *between* people (`ChapterGeometry.lane`), over a crowd (`low`). Hung across the Dragon's head the title hid
  the one thing it names: it hangs at its feet (`LETTERS_UNDER`), the Dragon rears up over it (`DragonPose.PROUD`), and the
  lens looks up only once it has landed (`LIFT`), so the players' shoulders are seen on the way past.
- **`SealGeometry.yaw` turns a dragon; `PlungeGeometry.faces` turns a player.** They are half a turn apart.
- **A place seen through a hole is worked out per point, as a ray** (`PlungeArt.island`): the ground, each tower as a cylinder, its
  light, from an angle. Painted flat from straight above, a ring of ten towers was a clock face.
- **Keep a `Radiance.lamp` off your own solid shapes:** it lights whatever is in the depth buffer, so a night-dark hole drawn solid
  comes out pale. Draw what must stay dark with the soft shapes.
