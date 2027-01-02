# Sylar before the End: notes for agents

Volume One's, moved here when it was taken out (January 2027). The classes it names are in commit `73bb94f4`; how to bring
them back is in [the overview](../README.md#bringing-something-back).

## Reusable patterns from the future-self warning (scrapped December 19, 2026)

The warning (a random omen, then the Space-Time owner's double reaching through a tear a day later) was scrapped: it
sat outside the story's chain, its advice could not be acted on, and its flat breach looked poor. Its
code is in git before that date (`story/future/`). Its quiet-moment check lives on as `story/QuietMoment.now`, which
the way back's pull and its Vibe vision wait for. Its lessons still hold for any scene:

- **Persist the appointment, not the actor.** Save who it is for and when it is due (both the calendar and game
  clocks, so sleeping moves it on); never save the actor. Reconnecting or restarting before the payoff replays the
  scene; the payoff, completion or an explicit cancel consumes it, and a global cancel must consume offline players'
  appointments too.
- **A start condition is not a keep-going condition.** The warning ended whenever its quiet-moment check failed (on
  the ground, unhurt, dry), and its retry started it again from the top a second later, so a player who jumped heard
  their double's words over and over (Barry, December 2026). A running scene asks a looser question (still there,
  still in the dimension, not taken by another scene), and "already said" is saved the moment the player gets the
  payoff, not at the end.
- **A flat tear needs a withdrawal cutoff.** A double moving behind a flat membrane stayed visible to side-on viewers
  after it had gone through: hide it a few ticks before the tear shuts, and end any beams inside the opening. Put a
  preview camera between the observer and the opening: from behind their head, their own body hides the double.

## Reusable patterns from the prisoner and the list (how you meet Sylar)

`story/sylar/SylarStory` runs it, `story/sylar/LevelFive` is the place, `SylarData` keeps the state (its stage, the
list's `Entry`s, the hatch, visits); what the player sees is in [sylar.md](../sylar.md). Since December 2026 the cell
opens on its own after `sylar.daysInCell` and nobody is snatched: he stalks the listed players (`SylarStalk`), and once
he is out a name is crossed out at nightfall only for each sighting owed (`SylarData.owed`). The stalker's lessons are in the
bosses skill's [built-bosses.md](../../../.claude/skills/minecraft-bosses/references/built-bosses.md), "the stalker and
the duel".

- **A story told over nights counts nights, not ticks.** `SylarStory.nightOf(clock)` is `floorDiv(clock - 13000,
  24000)`: it turns over at dusk, so a night slept through still advances it, and the story compares it with the last
  night it handled (`SylarData.lastNight`). `clock` is the day time, or game time when the daylight cycle is off.
  Admin steps and tests set `lastNight` themselves (tests freeze it at 1,000,000 so no real dusk interferes).
- **Name people lazily.** The list's villages are found once (`VillageIncidents.find`), but their villagers aren't
  loaded then: the first time a player comes within 48 blocks, a villager there takes the name and a dormant gift
  (`SylarStory.assign`, preferring one who already has a gift). Whatever happened to the name meanwhile (crossed out,
  given back) is applied then, and again by `EntityJoinLevelEvent` whenever that villager loads later. Keep the state
  on the entry, never only on the entity.
- **A protector counts at the moment it matters.** A player within 24 blocks of a listed villager when the night turns
  spares them that night (`SylarStory.cross` takes the next unguarded name), and hears something pass. A creative or
  spectating player doesn't count (`SylarEntity.counts`).
- **A held actor, not a searched one.** The prisoner is spawned into a freshly loaded, force-loaded chunk, which hides
  its entities from `getEntitiesOfClass` for a few seconds; the first test failed and every Level 5 tick would have
  spawned another. `LevelFive.prisoner` keeps him in a field and searches only as a fallback (discarding extras).
- **A conversation paces itself.** `SylarVoice`'s queue keeps three lines and drops narration when full, so a scene
  with more to say keeps its own list (`SylarStory.Talk`: one line every seven seconds while the player stays near the
  glass) and sends with `SylarVoice.sayNow` / `narrateNow`, which also hold back the queue's next line.
- **Story text on a wall.** Sign text is a `Component`, so `STRIKETHROUGH` and colours work per line
  (`LevelFive.signs` from `SylarStory.listLines`); in a dark room give it glowing text, or it can't be read.
  Waxed weathered copper bulbs give only light 8; exposed ones give 12.
- **A place built once, kept whole.** Level 5 is a pocket dimension built the first time anyone goes down, again when
  `LevelFive.VERSION` passes `SylarData.levelFiveBuilt`; `refresh` then sets the glass, lever, list and prisoner from the
  story's stage. It can't be broken or built on outside creative (`BreakEvent`, `EntityPlaceEvent`, and
  `ExplosionEvent.Detonate` cleared), nor can the hatch above. Its blueprint is drafted by `tools/draft-level-five.py`.
- **A fight that sends you home sends you where you were taken.** A story fight started in Level 5 ends in Level 5, so
  "he comes when you step out of the lift" must not fire again on the way back: `SylarStory` remembers who he has come
  for this visit (`CAME`), cleared only by taking the lift down again.
- **Tests keep the story's blocks to themselves.** Set `SylarData.hatch` to the test's own floor before waking him, or
  the hatch lands in whatever bunker the shared test world has built.

## Sylar's Collection: the classes

| Class | Job |
| --- | --- |
| `story/sylar/SylarEntity` | The boss and the story's actor in one: a fight after `begin(party, refight)`, an actor that scenes move by hand otherwise (`scenePose`, `actor(true)`, `foldAway`). The rules (caps, falloff, idle heal, leash, party scaling), the phases, the cases, Claire's gift and the death scene |
| `SylarMoves` | Every move as a `Move` record (windup, cooldown, the case it draws on, `start`, `pulse`, `land`, `cancel`), the moves still landing after their windup (the ring, the hand, the dashes, the reel, the slab in flight) and the Appraisal hold |
| `SylarGeometry` | Every position, reach and timing the server and the art share; each windup is its telegraph piece's length |
| `CollectionArena` | The pocket dimension: building it, the party in (`open(holder, story)`) and everyone home, the lights, the pillars, outcomes, prizes |
| `SylarStory` | How you meet him: waking at the configured Power Level, the watch list (old names, three gifted villagers named lazily, the listed players), the prisoner's paced talk, the stiff release lever, his cell opening on its own after `daysInCell`, and a name crossed out at nightfall for each sighting owed |
| `SylarStalk` | Once he is out: when each listed player is next watched (Power Level gate, days apart, quiet, one at a time server-wide), which kind of sighting by act, the record per player (`SylarData.Stalk`), the duel's turn, the End's head start, studied page and emptied pages, and moving old worlds on (`migrate`) |
| `SylarSightings` | The sightings themselves: one at a time, him as an actor who can't be hurt, every way to catch him (a long look, a blow, a touch, a telekinetic hold, a read, a Dampener round), and the two outcomes, spotted or studied |
| `SylarFriend`, `Nicknames` | The friend up close: walking to you, asking for an item you carry (taking it when thrown), mining natural stone and ore with a player's swing and break time, small talk; the casual name a friend types (`Nicknames.of`) |
| `SylarUltimatum`, `ClockworkCharge`, `client/effects/setpiece/ChargeArt` | The Ultimatum: a village named by coordinates, a clock that always leaves time to walk there, his clockwork or a collar on a hostage (or the lie), every answer to it, a real blast that the village rebuilds, a hostage taken |
| `radio/RadioVoice` | His words (and a friend's voice) over the frequency a listener's Simple Radio set is tuned to, as a real broadcast |
| `SylarDrain`, `SylarGrip`, `network/SylarGripPayload`, `client/SylarGripView` | "Too fast": once per player, after their Power Level first passes `sylar.drainToLevel`, a time in their active play, then the first moment they are home (or homeless, or an hour overdue), alone and quiet; he walks up as a Company agent (`wear` of `COMPANY_AGENT`, notebook in hand), knocks at the door (`Canvass.door`) or walks to them, talks as Agent So-and-so, drops the act in the morph plates mid-dialogue (`Dialogue.rename` to Sylar); anyone else close is thrown back (`SYLAR_SHOVE`, chat "you'll be next") and everything aimed at him is sent back (`struck`, `impact`, `effect`, `SYLAR_BACKFIRE`); then the lift by the throat, the talk (naming who he has drained, who is next, who isn't there yet), the drain back to the Level, the release. `SylarGrip` holds the shared timing and the held body's path; `SylarGripView` drives `DazeView` (held, eyes on him, choke) from it; `SylarArt.drain` draws the rings coming apart |
| `SylarDuel` | The duel on open ground: finding dry land near the player, the brass ring, the talk, his kit from `GiftedMobs.bestow` steered by `GiftedMob.direct`, knockdowns instead of deaths, the yield at half health, the rematch |
| `SylarMimicry`, `telepathy/MindVoice`, `network/VoiceConsentPayload` | A friend's real voice while he wears their face: opt-in twice (server switch and the speaker's own consent), the last minute kept in memory only, played to one listener with a metallic ring |
| `LevelFive` | Where he was kept: a pocket dimension built once from `level_five`, the hatch in Cell 3, the lift, the glass, the list's signs, the prisoner, protection |
| `SylarData` | Saved: the story's stage, the list and who has heard what, the hatch, visits, wins, each fighter's way home, what they dropped in the hall; and `holds(power)`, which asks the past's own records whether a story case is full |
| `SylarEvents`, `SylarCommands`, `SylarVoice`, `RepairTicketItem`, `SylarsWatchItem` | Hooks (charged swings, the story's clock, login/respawn safety), operator commands (`next` moves the story a step), the paced voice (and `sayNow` for scenes), the re-fight's way in, the first-kill reward |
| `client/effects/setpiece/SylarArt`, `client/sound/SylarMusic`, `entity/client/SylarRenderer` | The schematic telegraphs and the room, the phase loops, the poses |
| `tools/draft-the-collection.py`, `tools/draft-level-five.py`, `tools/generate-sylar-music.py`, `tools/generate-sylar-items.py` | The blueprints, the theme, the item icons |

## Reusable patterns from the Collection

- **Bring the boss with a mystery the player solves, not an item that arrives.** The first version left a ticket in
  the player's pocket at Power Level 8; the user didn't like meeting him that way. Then he was a prisoner who is
  helpful through his glass while the names on a list by his cell were crossed out one a night; that came too fast,
  too. Now the prisoner and his list stay, his cell opens on its own after some nights, and names are crossed out only
  as he watches people (one for each sighting, below), so the player works out who is doing it over weeks. It gives the
  foreshadowing days of play, reasons to travel (guarding a listed villager spares them a night), and the reveal its
  weight. Keep an item (the Repair Ticket) for re-fights only. The story's lessons are in
  [story-and-scenes.md](../../agents/story-and-scenes.md) ("the prisoner and the list").

- **Make the room's machines the boss's move list.** Each case holds one power and powers one move; while a move winds up,
  its case is open and breaking it backfires. Players who learn the room take the boss apart, and the fight gets easier
  as they play well. A case he isn't drawing on mends at once (`pollCases` restores the glass), so nobody can strip the
  room in the first ten seconds. Poll the blocks each tick rather than listening for clicks or breaks: a fist, an
  explosion, a lever thrown by hand or a power's block-breaking all count the same.
- **Put what the boss takes from a player somewhere the party can reach.** Appraisal's stolen power goes into an empty
  case that stays open; breaking it gives the power back. A theft becomes a room objective, not a timer.
- **Let the story's outcomes show in the room.** Claire's and Sprague's cases are full or dark by asking
  `NightThreeData.podKept()` and `AvenueData.grayNeverSaw()` directly (`SylarData.holds`): one question, one place, no
  copy of the past to keep in step. A dark case changes the fight (no second life; a light that fails and leaves him
  spent) and the reward (the ledger's pages).
- **One telegraph primitive per shape, in one art language.** `SylarArt.assembleRing` and `assembleLine` (parts flung
  out and up, sliding in, ticks appearing at half built, a fill growing, a click of light as the last part seats) cover
  most moves; the rest are a hand, a wedge and rays built from the same parts. Every new move costs a few lines.
- **Put a carried number in the piece's seed, not its scale.** The client clamps scale to 0.05..64; a colour index, a
  progress-and-struggle pair or a 12-bit case mask rides in the seed (`SetPiecePayload.sendSeeded`).
- **Draw cover from the client's own world.** The light's rays are clipped against blocks on the client
  (`SylarArt.clipped`), so the shadows behind the pillars and the rubble are exactly where the server's
  `seenFrom` check spares people.
- **Thrown terrain with vanilla display entities.** Hurl lifts nine `Display.BlockDisplay`s (never saved) out of the
  floor and flies them on a fixed arc; landing turns them into rubble that becomes cover. Cancelling puts them back in
  the pit. Copy `SylarMoves.Chunk`.
- **The per-second cap must not undercut the per-hit cap.** With both as "remaining allowance", a 4% per-second cap
  made every hit 4%. The first hit in an empty window may take the per-hit cap; after it the window holds the total.
- **A charged hit frees a held player too.** The Appraisal hold isn't a windup, so `breakConcentration` is called when
  he is casting *or* holding someone.
- **Clear the target's hurt cooldown before a boss move lands** (`hurtFoe`): two of his moves landing a tick apart are
  two blows, not one swallowed by invulnerability frames.
- **Keep a hook that freezes the boss in place for tests and previews** (`still(true)`, `holdOff`): his moves still run
  when started, and nothing walks him off his mark between scenes.
- **Fill the boss bar at once.** A bar refreshed every ten ticks starts empty; `begin` adds the party immediately.
- **Hand back what fighters drop.** The hall is rebuilt every fight, so drops would be lost: `LivingDropsEvent` stashes
  them in saved data and they come back on respawn or login.
- **Music as the game's music.** `SelectMusicEvent` picks the phase's loop while the local player is in the hall
  (`SylarMusic`); a stinger plays on a phase change and the last chord on his death, then silence. The three loops share
  tempo, key and length (24 bars at 68 bpm), made by importing the story and Last Day generators' synthesis.
- **Followers from the gifted system, bound to the room.** Echoes are vindicators given a case's power with
  `GiftedMobs.bestow` (UNCOMMON, evil, tagged `FOLLOWER` and `ROLLED` so nothing re-rolls them), so their moves,
  telegraphs and sigils are the gifted mobs' own. Each is bound to its case: while it walks the case counts as open
  (`SylarEntity.open`), and breaking it fades the echo and takes the power, with no backfire. Count them by the party
  (`SylarEntity.echoes(phase, fighters)`), keep them on the floor and on a fighter (`tickEchoes`), and discard them with
  the boss (`remove`).
- **Sync what the room lets you break.** The `OPEN` mask (drawn on, stolen, or with an echo out) is synced so the art
  edges exactly the breakable cases in gilt; a player should never have to guess which glass will hold.
- **Power combos treat a boss as a big hit** (the phase-threshold finishers and `Takedowns.PhaseFinishable` were
  removed in December 2026). A boss in `heroesevolved:combo_unheld` keeps fighting while the combo plays round it and
  takes the blow through its own `hurt` caps; nothing in the boss needs to know about combos.
- **Test fixtures in the boss's package.** `SylarCollectionGameTests` reads package-private state (`safeHour`, the moves'
  weights) and runs with `py -3 tools/test.py story/sylar` (with `SylarStalkGameTests`), which compiles the root test
  helpers too.

## Reusable patterns from the stalker and the duel (December 2026)

The user found the first version (he came up behind you, snatched you into his hall and could kill you away from
your things) "silly": too fast, too often, and a death you couldn't walk back from. What replaced it:

- **A villain who watches before he fights.** Sightings start at Power Level 4 (`sylar.noticePowerLevel`), come days
  apart (`sylar.minDaysBetweenSightings` and `maxDaysBetweenSightings`), only to a quiet player (Overworld, 200
  calm ticks, not asleep, possessed, in a dialogue, the prologue or the bunker) and one at a time server-wide. They climb in acts gated by Power Level (4/7/10) so a new player
  meets the watcher and a strong one meets the stopped moment. The duel waits for both a count of sightings and Power
  Level 12. Pace by days and gates, never by chance per tick: a per-tick chance clumps.
- **Every sighting can be caught, by powers as well as eyes.** A long look (a spyglass shortens it), a blow, a touch,
  a telekinetic hold, a telepath's read (`ShapeshiftSuspicion.read`, the same question disguises answer) or a Dampener
  round all count. Caught or not, the sighting counts and a name is owed at nightfall, so the threat moves on either
  way; catching him buys something later (the End's head start), letting him study you costs something (his opening
  prism). A watcher that can't be answered is just a cutscene.
- **Nobody dies away from their things.** A blow that would kill in the hall or the duel is cut to leave one heart
  (`LivingDamageEvent.Pre` at LOWEST, `setNewDamage(health - 1)`), the player is knocked down (blind, slowed, ignored
  by `SylarEntity.counts`), and then sent home with everything and a minute of Weakness. A `LivingDeathEvent` at
  HIGHEST cancels any death that slips through, except a source that bypasses invulnerability (`/kill`, the void),
  which must still kill. Copy `CollectionArena.knockOut` and `SylarDuel`'s `down`. Down means flat: the server forces
  `Pose.SLEEPING` every tick while down and sends the Wither's `DazePayload` (its client lays the body down too), and
  every way out (getting up, the yield, closing time, a cancel, a server stop) stands them up again
  (`SylarDuel.standEveryoneUp`). Vanilla doesn't sync a forced pose, and other clients work a remote player's pose
  out again (or take it only from the server, which never sends a forced one), so onlookers saw the body standing.
  `motion/LaidFlat` fixes it for every caller at once: it watches each player's forced pose on their tick and tells
  those tracking them (`LaidFlatPayload`), and `client/LaidFlatClient` puts both the forced pose and the pose back each
  tick. Just force `Pose.SLEEPING` as before. A fake player has no player tick: whatever drives it calls
  `LaidFlat.check` (`SylarStalkPreview` does for Mara, and checks the onlooker sees her flat, then standing).
- **A line he speaks in a friend's name uses their display name** (`worn.getDisplayName()`), not a plain literal:
  hero teams are mirrored onto coloured scoreboard teams (`team/HeroTeams.COLORS`, cyan first), so an ally's name
  shows in their team colour, only the name, exactly as their real chat does. A blue whole line was wrong.
- **Find fighters through the party, not the player list.** The duel kept its downed and reeled players by UUID and
  looked them up with `getPlayerList().getPlayer`; a fake player (a preview's stand-in, another mod's) isn't in that
  list, so its knockdown dropped the tick after it began and it stood up in the ring. `SylarDuel.member` checks the
  party's own `ServerPlayer`s first.
- **A talk before the fight stands everyone within the dialogue box's reach.** `Dialogue` ends a talk once its viewer
  is more than 10 blocks from the speaker (in 3D); the duel first set the party 17 blocks from him, so the talk closed
  on the next tick and the fight began with nothing said. Then 7 blocks across still failed in the test, where he stood
  8 blocks higher: find the party's footing near his height, not the site's (`SylarDuel.FACE`). A test that checks
  `talking()` on the tick the duel begins can't see this: check a few ticks later (the duel test's first step).
- **Check a yield threshold on the landing blow, not only on tick.** Gifted mobs heal out of combat
  (`GiftedMob`, 1 health every 10 ticks after 200 calm ticks), so a test or a slow party that brought him to half and
  then waited watched him heal back over the line before the tick check ran. `SylarDuel.yields` runs right after a hit
  lands, on tick and in the test hook (`woundTo`).
- **Keep a borrowed gift directed until the body is gone.** The first yield called `direct(false)` as he rose: the
  next tick the Mythic gift, no longer directed and at half health, turned unbound (a burst, a dark sky, raiders
  answering its call) in the middle of "Not yet. Not here." `SylarDuel.win` leaves it directed; the yield test checks
  that nothing unbinds and no raider comes.
- **A join hook that turns strays away must know the real one first.** `SylarSightings.join` cancels any held
  creeper that isn't the running sighting's, so `creeper()` must set `s.creeper` *before* `addFreshEntity`; the other
  order turned every creeper sighting away the moment it began. The photographs caught it; a test now does.
- **The villain's powers are the gifted mobs' kits.** The duel bestows Telekinesis (MYTHIC) with `GiftedMobs.bestow`
  and picks each move itself with `GiftedMob.direct(true)` (Space-Time, Flight and Shapeshifting moves from
  `MobMoves`), so every telegraph, sigil and counter is the one players already learned from gifted mobs. No copy.
- **An operator's fight costs no ticket.** `CollectionArena.open(holder, true)` skips tearing the ticket and narrates
  "taken"; `operatorRefusal` asks only "can it open at all?", while a player's `refusal` adds the story's gate (the
  End won, or an old world's Collection win).
- **Another person's voice needs two yeses and no disk.** The server switch and the speaker's own client consent
  (`VoiceConsentPayload`, default no); the last minute of their encoded frames lives in `MindVoice`'s memory only and
  is dropped on logout, on a no, or with the switch. `SylarMimicry` publishes a snapshot once a second because the
  voice thread reads it. Played to one listener only, with a tell (a metallic ring).
- **Hooks for tests and previews:** `SylarDrain.begin(player, true)` brings the drain now (`dueNow`, `forget`,
  `cancel` too), `SylarStalk.show(player, kind)` starts a chosen sighting, `SylarSightings.hurry`
  ends one either way, `SylarDuel.skipTalk` and `woundTo(fraction)` jump the duel. The preview
  (`tools/sylar-stalk-preview.init.gradle`) uses a `FakePlayer` stand-in as the friend (`ContainmentPreview.standIn`).
- **An off switch stops every stage, not only the start.** `sylar.enabled` once stopped only his waking and the
  Tickets: an awake or released Sylar still crossed out names and came for listed players. Every stage now asks
  `SylarStory.enabled()` (nights, visits, a visit already on its way is called off, the lever, the operator's Next),
  and the admin status says he is switched off. A boss or event with a config switch asks one such question in every
  tick and trigger, and a test switches it off mid-story (`SylarCollectionGameTests`).
- **A disguise is caught by what it gets wrong, not by walking up to it** (Trello #241). The first friend waved from
  far off and walking up gave him away; the user wanted him to walk, chat, ask for items and mine "normally". Now he
  comes to you (`SylarFriend`), and is caught by the real friend coming near, a blow, a read, a Dampener round or
  saying his name in chat. He types as a friend would (lower case, `waasssuppp`, a typo) and never says a whole
  username (`Nicknames.of`: `888noah888` is `noah`, `EgglessEggsalad` is `egg`), with one line too carefully
  punctuated as the tell. Mining is a player's: the swing every few ticks, `destroyBlockProgress` each stage, the time
  a player with that pickaxe takes (`breakTicks`), standing at the face first (`footing`: the photographs caught him
  swinging from 4.5 blocks off, across the player), only `minable` blocks (natural stone or ore, no block entity, not
  `PlayerBuilt`, no fluid beside it), and only where mobs may grief. A body that slid instead of walking needed
  `aiStep`'s `updateSwingTime` and the crouch pose synced (`SylarEntity`).
- **What he wants, said in his own voice.** The wiki's Sylar is a watchmaker who must be special and takes what he
  understands. The prisoner says it on visits 2 to 4 (`prisoner.goal.*`), and every Studied sighting adds what he
  learned about that power (`SylarSightings.studyKey(power, studied)`: a first look as a watchmaker, then what he
  wants with it), with a pair of lines for every power and for none. A test checks every key exists.
- **An event that sends players across the map promises them the time.** The Ultimatum's clock is the straight-line
  walk at 4.3 blocks a second, a third again for ground, and 45 seconds, clamped to 1.5 to 6 minutes
  (`SylarUltimatum.deadline`); a test walks every distance from 160 to 1,100. Pick the village only within that reach
  (`NEAR` to `FAR`), and hold its chunks (`VillageTickets.hold`) from the moment it is named.
- **Speak the threat only once the place is real.** He names the village, then waits for it to tick (up to 30
  seconds) before saying what is there, so the claim can name a real villager by profession and the charge is set on
  real ground; if it never loads he says "another time" and the sighting ends with nothing counted.
- **Every answer to a ticking thing is one branch of one tick.** `SylarUltimatum.tick` asks, in order: dampened,
  wet (`isInWaterOrRain` or `HydroService.soaked`), held still (`Mercy.held`, minus carried: carrying it away is the
  point), slowed (`VillagerMeltdown.slowed` scales the pace). Blows go through `struck`: fire or a blast sets it off,
  lightning or an electrokinetic stops it, a source with no entity is ignored (a cactus is no answer), anything else
  takes five seconds off. It is a Mob only so it can take blows and be carried; it can't be killed
  (`hurt` returns false) and discards itself when it isn't the running one (`owns`), so a restart leaves nothing.
- **A failed save must cost something real and be put back.** The blast breaks blocks only through
  `EventHooks.canEntityGrief`, never `PlayerBuilt`, a block entity, a fluid or the bell; it notes the site with
  `Rebuild.note` first and `Rebuild.begin`s it after (or `drop`s an empty one), so the village rebuilds over two days.
  Gone off more than 20 blocks from the bell, it counts as saved.
- **Teach it like any village trouble:** `Trouble.SYLAR` on the emergency band (its brass flare, its call, its
  `PowerAnswers` rows and `anyone` line, each built from `SylarUltimatum`'s constants so the words can't drift), and
  the lie is the one with no call: that, and a telepath hearing it, is how it is found out.
- **A held `ServerPlayer` goes stale when they respawn.** Death and the End's return make a new `ServerPlayer` on the
  same connection. The Ultimatum held the told player's old body: the lie checked its frozen death spot, and the bar
  kept updating it after the new body's removal had cleared the bar on the client, which disconnects
  (`BossHealthOverlay` doesn't check). `SylarUltimatum.respawn` swaps the new body in on `PlayerRespawnEvent` and takes
  the old one off the bar first. Anything that holds a player across a death does the same.
- **A story beat that holds a player in the air (December 2026, "too fast").** The Last Day's snatch taught it: the
  client moves its own body along the path (`client/SylarGripView` sets `DazeView.held`/`heldAt` every tick from
  `SylarGrip.held`, the same function the server uses), and the server only puts the body back if it drifts more than a
  block off it (`teleportTo` with relative rotation, so the view never snaps), zeroes its motion and fall distance, and
  marks `Airborne.moved` each tick so the floating kick lets them be. Whatever else drives `DazeView` must clear only
  what it set: `LastDayArt` used to clear the grip fields every tick outside the Last Day, so it now remembers whether
  it was the one gripping. While held: no damage (`LivingIncomingDamageEvent`), no powers (`PowerRules` asks
  `SylarDrain.held`).
- **A one-time visit waits on the player's own play, then on a moment.** `SylarData.Drain.due` is in the Mastery
  ledger's active ticks, not game time, so a player away from the keys never brings him closer; once due, he tries
  every second for a moment that is right (`SylarDrain.ready`: quiet, on the ground, nobody within
  `drainAloneBlocks`, no conversation or Company visit; `placed`: at home, homeless or `OVERDUE`), and a moment that isn't sets a short `TRY_AT` instead of spending the visit. `done` is saved for
  good and `resetStory` leaves the drains alone: only an operator's Forget lets him come again. **A time counted in a
  ledger goes stale when the ledger is reset:** a power wipe (`PowerWipe`, an operator's reset) puts active ticks back
  to 0, and an old `due` made a player wait out all their earlier play again. `SylarDrain.stale` forgets it once
  they're back under the Level, or once it is further off than `drainMaxMinutes` could set. A talk that waits on
  the player gets a patience limit (`PATIENCE`, then `Dialogue.interrupt` to the ending) and the whole scene a hard
  limit (`LONGEST`), and walking out of the box only skips to the drain.
- **A disguised visit is a borrowed shape plus a scene that walks him (December 2026, "too fast").** He wears
  `ShapeshiftForm.of(COMPANY_AGENT)` (the Shapeshifting client draws the stand-in, with his own held notebook copied
  on), and the actor's own tick steps aside while `SylarDrain.actor()` is him, or `tickActor` stops his navigation
  every tick. Creatures used to change shape with no animation (`MorphClient` only made transitions for players); a
  creature's `wear(form, true)` now plays the same plates (`renderCreature` hides the body while they're shut and swaps
  shapes at `SWAP`). The box changes speaker mid-talk with `Dialogue.rename` (the name rides on every page; the portrait
  is the entity, so it shows whatever it looks like now). Anything that breaks the act early goes through one
  `dropAct(lead)`: it interrupts the talk if one is open, else starts one, and the unmask folds him close first if
  he's out of `Dialogue.REACH`. Walking up has stuck detection (no block of headway in `STUCK` ticks: step close,
  still disguised, within `TALK`: the grip's own `spot` is 4.5 to 8 blocks off, and talking from there failed its test
  whenever the walk stalled): gametest ground 18 blocks out was walled off and he walked for a minute.
- **Reflecting "everything" is three hooks.** Blows reach `SylarEntity.hurt` (sent back as thorns damage, capped to
  leave a player `SPARE` health), shots `ProjectileImpactEvent` (cancelled, turned round at the owner, re-owned by him
  so it can hit them and can't hit him again), harmful effects `MobEffectEvent.Applicable` (`DO_NOT_APPLY`, then given
  to the source or the shot's owner). Each draws `SYLAR_BACKFIRE` from where it met him to whoever sent it.
- **Lowering a Level is safe because points follow the highest one.** `SkillTreeData.Build.highestLevel` keeps the
  points earned, so a drop never strands spent points, and the climb back can't pay them twice. Learned nodes are
  never stripped; abilities above the new tier simply lock until it is reached again.
- **Move saved stories on once.** `SylarData.VERSION` and `SylarStalk.migrate`: a world whose cell was open starts its
  listed players at their third sighting; one where he was beaten keeps its winners' duel won and its gifts given back,
  and lets him out again unless the End is already won.

## From audio.md (taken out of the live notes, January 2027)

Sylar's boss theme (`tools/generate-sylar-music.py`: three phase loops, a stinger, a last chord and the record in
`sounds/music/sylar_*.ogg`, played by `client/sound/SylarMusic` and, for the record, a jukebox) is modelled on the
library's gameplay score states (Score 04's Exploration, Combat and Stealth, and the Combat states of Scores 06
and 08). What the player hears is in [sylar.md](../sylar.md#music).
