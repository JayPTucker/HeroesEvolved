# Volume Two, Chapter One, "Reborn": notes for agents

The plan is [volume-two-chapter-one.md](../volume-two-chapter-one.md): the story, every scene's words, what was decided and
what is marked New. It is built in its build order, one step at a time; this file says how what is built works. The town itself
is in [new-world.md](new-world.md#the-first-town).

| Built | Where |
| --- | --- |
| The story's record: which beat, who it waits for, what each player did | `reborn/Reborn` (ask it, never `RebornData`), `Beat`, `Deed`, `RebornData` |
| What to do next, on the panel at the right of the screen | `Beat.track` (shut: a few words) and `Beat.lead` (opened out), sent by `RebornLeadPayload` to `client/reborn/RebornClient`, drawn by `journal/ClientObjectives.Tracker` |
| The chapter's objectives | `journal/Objectives` (`Part.REBORN`, `listed`), done by a `Deed` |
| The town's rumours of the tall ones | `town/TownTalk` (`TALL_TALES`, `TALL_CHILD`, `TALL_POLICE`) |
| Lily's map of the town (the tour's reward) | `reborn/TownMap` |
| Getting everybody to a scene | `reborn/Gathering` (`here`, `round`, `put`) |
| Whom a main quest can't be done without | `reborn/Team` (`Quest`, `may`, `enough`, `missing`) |
| The nights: visits, watchers, Tomas, fallen light | `nights/`; [below](#the-nights) |
| The steel coming out at that table, filmed | `reborn/Splinter` (the server's side), `reborn/SteelGeometry` (every beat and place), `client/reborn/SteelFilm`, `SteelProps`, `Figure` (everyone in it, drawn by us), `reborn/SteelScore` |
| Guynorman's kitchen table, his radios | `reborn/KitchenTable`, `reborn/Radios` (096.30: the radio mod wants three figures and two, and clears any other as it is carried; `Radios.call` is how he talks to them from here on), `turning/Neighbour` |
| Lily, and her tour | `reborn/Lily`, `reborn/Tour`; the way through any town on foot is `town/TownWay` |
| Old Peter: the scene, where he is, what he sells | `reborn/PeterScene`, `reborn/OldPeter`, `reborn/PeterShop` |
| What Hiro's hilt opens, worked out with a Worldwalker; the hilt handed back | `reborn/HiltLesson`, `OldPeter.Front` (the shop's front door), then `worldwalking/ShopDoor` |
| What he tells anyone who asks about the land, the nights, the ores and what they make | `reborn/PeterLand`; `Dialogue.join` lets a friend sit in on it |
| "NO!": the sun struck, the girders, the film of it, who runs | `reborn/Girders` (the blow itself is [new-world.md](new-world.md#the-day-the-sun-is-struck)'s), numbers in `GirdersGeometry`, film in `client/reborn/GirdersFilm`, iron and dust in `client/effects/setpiece/GirdersArt`, Redshift's first run in `redshift/FirstRun`; the building is `town/PictureHouse` (standing and fallen) |
| The run out of town, Peter in front | `reborn/Leaving`, numbers in `LeavingGeometry`, film in `client/reborn/LeavingFilm`; its music is written to its beats (`LeavingScore`) |
| Peter showing them his barn, its first night and first light | `reborn/BarnNight` (`arrived`, `script`, `dawnScript`) |
| Which powers are kept asleep for the story | `reborn/Holding`: the one question, asked by `AwakeningService.answers`, `Sleepers.wake` and what the panel tells whoever has none (`Reborn.tell`) |
| Aurora and Sunborn stirring (crater, first light, his call) | `reborn/Stirring`, drawn by `client/effects/setpiece/StirArt` |
| The quiet days on the radio, and the call for help | `reborn/RadioCalls`, which counts days from `RebornData.fell` (the girders) |
| The tracker, the beam, the hole in his wall | `reborn/TrackerScene`, numbers in `BeamGeometry`, gestures in `RebornMotion` and `client/RebornPoses`, film in `client/reborn/BeamFilm`, light in `client/effects/setpiece/BeamArt`, wall in `town/LabWall`; its music is written to its beats, and goes on under what he says after (`BeamScore`) |
| Lily's tracker | `reborn/TrackerItem` (points at `Dungeons.freighter`), needle in `client/DungeonClient`, drawn by `tools/generate-lilys-tracker.py` |
| The ship: who may come near, the dark across her door, Tomas by it | `reborn/Ship`, numbers in `ShipGeometry`, drawn by `client/effects/setpiece/ShipArt` from `ShipDarkPayload` |
| Her last hold: the pods, Lily taken, True Blue, the three men | `reborn/ColdRoom`, film in `client/reborn/ColdFilm`, gestures in `RebornMotion`; its music is written to its beats, and to the lamp's roll (`ColdScore`) |
| Where Noonday is, for the tracker and the map | `reborn/Noonday` |
| The wall of force round the ship and Noonday, which only True Blue tears | `reborn/QuestWalls`, on `forcefield/StoryField` ([force-field.md](force-field.md)) |
| Who counts as near a quest's place, and where somebody is put down outside it | `reborn/KeepOut` |
| Which of it is a mission, so that whoever dies in it keeps everything | `mission/Missions` ([missions.md](missions.md)): a new quest is a line there |
| Noonday as the story has it: iron, lamps, Lily behind the glass, the room before and after | `reborn/NoonTower`, places and ticks in `TowerGeometry`; its light on clients is `NoonLightPayload`, drawn by `client/effects/setpiece/TowerArt`. [Below](#the-ending) |
| The locked hall and its film; the run; the iron door and its film | `reborn/DeepHall`, `LastRun`, `IronDoor`; films `client/reborn/HallFilm`, `DoorFilm`; what is in anybody's hands in them `client/reborn/FilmHands`; the hall's music and the door's are written to their beats (`HallScore`, `DoorScore`; [audio.md](audio.md), "A piece for one scene"), so a changed one means playing it again |
| The empty lab, the note, telling Peter | `reborn/Aftermath`, `OldPeter.after` |
| Chapter Two so far | [The crash site and the bell](#chapter-two-the-crash-site-and-the-bell), [at Guynorman's](#chapter-two-at-guynormans), [the night he comes to town](#chapter-two-the-night-he-comes-to-town) |
| Theresa, in a town of her own | `turning/Theresa` |
| Things put out for a scene, and somewhere to sit | `reborn/Prop` (`lay`, `hang`, `sit`): never saved |
| Their skins; their sounds; the photograph | `tools/generate-companion-skins.py`, `tools/generate-reborn-audio.py`, `tools/generate-drawings.py` |
| The console's row and commands | `reborn/RebornAdmin` |
| Tests | `reborn/RebornGameTests`, `reborn/RebornSceneGameTests`, `reborn/GirdersGameTests`, `reborn/BeamGameTests`, `reborn/ShipGameTests`, `reborn/NoonGameTests`, `reborn/FilmTurnGameTests` (heads and bodies in films), `town/TownWayGameTests`; helpers `town/FirstTownTestSupport`, `story/claire/ClaireTestSupport`, `story/companion/PeterTestSupport`, `story/dialogue/DialogueTestSupport` |
| Photographs | `first-town-preview.init.gradle`, `-Ponly=story`, `-Ponly=people` (plays the first day through, `reborn/RebornStage`), `-Ponly=asks` (Lily asked for her tour without the one it takes), `-Ponly=girders` ("NO!" and the run) `-Ponly=beam` (barn, flickers, call, tracker) `-Ponly=ship` (`reborn/ShipStage`) and `-Ponly=noonday` (`reborn/NoonStage`: the whole ending, from the fence to telling Peter) |

## How the story moves

- **One story for a whole world.** `Beat` is the order of it. A scene asks `Reborn.at(server, Beat.X)` before it may start, and ends
  by calling `Reborn.go(server, Beat.Y)`, which never goes back and never happens twice. `Reborn.from(server, beat)` asks whether
  it has got that far. Only the console goes backwards (`set`).
- **It runs only in a world with a first town** (`Reborn.on`). Everybody else who crossed gets a lead of their own
  (`elsewhere`), so no step may assume the town: ask `on`, or `at`, first.
- **`Beat.BUILT` is the last beat anyone can play.** Move it on in the same change that makes the next beat's scene. Past
  it the panel falls back to what can be done, because a lead nobody can follow is worse than none. `Deed.over` is the beat by which an objective can't be done any more: whoever joins after it is never sent to do it (somebody new was told to let Lily show them round after she had died).
- **Who it waits for** is `Reborn.cast`: everyone who crossed within two hours of the first, and anyone who helped open the
  End's portal and is still to come. Newcomers and those who came late are never waited for. It is worked out fresh
  until the kitchen table, where `settle` fixes it. A scene that needs everybody asks `Reborn.missing(server)` (their names, for
  the line that says who) and starts when it is empty; an admin can take someone off for good.
- **A main quest takes the people whose powers it uses, and only them** (decided, 2026-12-23). A scene that uses a power is a row of `Team.Quest`
  and passes it to `Gathering.here`: it is ready when those people are there, asks the others, and holds on `GRACE` ticks for
  them. Nobody stands in for a missing power. A quest's place keeps people out by the same question (`Team.enough`). An admin's switch
  (`Team.ANYONE`, off) lets a group past without a power **nobody on the server has**; one somebody has is still waited for.
- **Ask it before whatever leads up to the quest, not only at the quest.** Lily's tour ends under the girders, which take Redshift, and only the girders
  asked: she showed a group without it round the whole town, then called them back over the radio, and only then were they told (Jay, December 28, 2026).
  `Tour.waits` asks at her first word, at every step (`holds`) and once it is over; `Team.next` names the quest from the beat *before* its lead-in, so the
  panel and the console say it too; and `Girders` calls nobody while its people aren't in the world (a saved world may already stand there).
- **What a player did is a `Deed`**, given with `Reborn.credit(player, deed)`: once each, whoever asks again. It marks its
  objective and teaches its Mastery. Nobody has a power for most of the chapter, so the Mastery is **owed** until their new power
  wakes, and paid then. (Without that the first evening of the story would have taught nothing.)
- **The story's Mastery adds up to 3,000**, the plan's table; `RebornGameTests` checks the sum.

## How a scene with people in it is built

- **One class has each person,** and its tick keeps them where they should be by the hour (`Lily`, `OldPeter`, `Neighbour`, `Theresa`). A
  scene that needs them calls `lend(true)`: their own tick leaves them alone until `lend(false)`. Give everybody back in one `over()`
  that every ending goes through, or a person stands where the scene left them for good.
- **Ask `Gathering.here` every half second until it says yes.** It asks whoever is missing, and brings those who say so. Then
  `Dialogue.group` with everyone in `Gathering.round`, led by the one the scene is about.
- **`Script.by` changes who is talking** in the same box: face, name and voice. The conversation still belongs to the first
  speaker, and ends if its leader is more than ten blocks from them, so a scene's people have to stay within that of each other.
- **What a line needs to happen goes in the page's `onShow`, and moving somebody goes in `then`.** Every walk needs a second line that
  puts them there if they haven't arrived: a player can click faster than an old man crosses a shop.
- **Told again from the start:** `talk.again` says whether it still can be, and the scene's end asks `talk.broken()` before it counts, never
  `abandoned()`: that is only a leader walking out on others. Somebody alone whose game drops, who dies or who is carried off was
  counted as having heard all of it, and the story went on without them. Escape is still a choice: they have had it.
- **A limit on how long a scene waits stops while somebody is talking.** The kitchen table gave up after eight minutes, in the middle of a
  slow reader's conversation, and called it told.
- **Each scene has a `stop()` that is not its ending:** it forgets its talk first and ends it after, so nothing that hangs on the talk runs.
  `RebornAdmin.to` calls every one of them before it moves the story. Finished later, a talk left open moved the story on from where the console had just put it.
- **Peter is only old in a world whose Peter crossed** (`OldPeter.here`). Anything about him asks that first; without him the shop has a
  keeper of `town/Shops` and the tour says one line at its door and goes on.
- **So does anything the panel says.** `Reborn.lead` has a second line for every beat that would send them to him;
  `BeamGameTests.nobodyIsSentToAPeterWhoIsNotThere` walks every beat in both kinds of world.
- **A person's idle talk has to know how the story stands.** From the call until they come back without her, Guynorman and Peter have a menu of their own
  (`Neighbour.missing`, `OldPeter.gone`): the first version offered to talk about gulls while his daughter was gone. A new beat asks both what they'd say in it.
- **Whatever is new and Peter would know about needs a `Topic` in `PeterLand`,** or joins one, by `held`, in the change that adds it. Jay: "Be sure peters
  dialogue is updated with any new stuff we add that he would logically know about." `PeterLandGameTests.heKnowsWhatEverythingIsFor` shows him every item of ours and
  fails for one he has nothing to say about; what he couldn't know, or speaks of in a scene of its own, goes in its `NOT_HIS` with the reason. No test
  sees a new monster, place or event, so ask yourself. A line says where it is or how to make it, and what it is good for, in his voice, with no number a server
  can change and nothing the story hasn't let him hear (the test's `NEVER`). The `about` menus hold seven questions each: a thing that needs no question of its own is a `Topic`
  with no `about`, which only comes up when he is shown it.
- **What he knows of the land is `PeterLand.Know`,** read afresh for every menu, so a line that depends on the story asks that and nothing else. He
  has no idea what a Sky Shield is for until the readings are out, and says nothing of the tall ones' habits until somebody has told him they came.
- **A talk anybody can sit in on can change hands,** so what one of its replies does is for `OldPeter.leads(p, him)`, asked as the reply is picked, never
  for the player it began with: handed on, "[See what he has]" would otherwise have opened the counter for somebody who had walked away.
- **Menus that are never used up have no last page.** `DialogueTestSupport.lines` follows the same reply to the same question once, however it is come
  to; without that, reading Peter's took every order of his twenty questions.
- **Whoever a scene has still answers when they're clicked,** with one short line (`Neighbour.waiting`). Silence reads as broken.
- **Somebody can come to the shop with a power awake already** (danger or a dawn wakes them). `PeterScene.SOME` remembers that they said so, and the barn answers it.
- **Nobody speaks of powers in front of Lily or her father.** `RebornSceneGameTests` reads every line and where she is as it is said.

## How a filmed scene is built

"NO!", the run to the barn and the beam are all built the same way; copy `TrackerScene`, the newest. **What one has to be is in
[animation-guide.md](../animation-guide.md), "A cutscene: what it has to be"**: the user holds every new one to Sylar's death.

- **Four files:** the server's scene (who, where, what really changes), a geometry class both sides read (every tick and place, in
  the drawing's own cells, turned with `PictureHouse.Spot.at`), the client's film (shots, lens, black), and the art. `GirdersPayload`
  carries all three films: when it began, where the drawing stands and how it is turned, and who is in it.
- **A world can be shut in the middle of any of them.** A flag that says a real block has been changed is set in the tick that changes it, not when the
  film ends, and what is only half done is undone or finished in `ServerStoppingEvent`, before the save (`IronDoor.stopping`,
  `Girders.stopping`). Before that, a world shut while the iron door closed came back with a wreck nothing knew was one.
- **What is real happens on the server at the film's own tick:** the wall goes at `OFF`, both powers wake at `OFF`, the clock leaves its frame at `CLOCK`.
- **A thing the film draws and then leaves lying is put down for real only once the film is over** (`ColdRoom.lamp`, never while there is a `scene`). `keep` runs every second and goes by the flag that she is
  taken, which is set in the middle of the film: the real lamp lay where it would stop two seconds before the drawn one had rolled there, and there were two. A showing takes the real one away first (`away`) and puts
  it back. And the word that a film is over goes to **everybody it began for** (`off`), not only to who still watches: whoever skipped it goes on drawing its things by its clock.
- **Broken off before the point of no return, nothing has happened** and it is told again (`broken`); after it, `finish` does all that
  was left at once. Skipped by everyone, or switched off in the console, is the same `finish`.
- **The console shows it harmlessly** (`Cutscene`, a `Rehearsal` in `Showing`): one player plays every part, and the wall is only gone on their screen
  (`LabWall.show`). **Whoever is being shown something isn't there** for anything that moves the story on by where people stand: ask `Cutscenes.showing(p)`,
  as `Gathering.near` and `DeepHall` do. A showing of the hall once began the real one.
- **A film says who is in it and what each of them looks at** (`Reel.cast`, `looks`, and `stands` where they aren't simply left where they were put). `client/effects/FilmBodies` turns every one of
  them, head and body, on every screen. A film used to turn only its own player, each on their own screen: two real players on a real server saw each other's head up to 179 degrees off in 129 of 162 ticks,
  because the mouse still turned it, or they had skipped the film and walked off. Now the mouse is held while a film plays, and somebody who has left is drawn on their mark for whoever still
  watches. Never turn a player in a film yourself. Check it with `-PcheckOnly=heads` ([servers.md](servers.md)); one player alone, or stand-ins, never show it.
- **A film knows its marks (`Reel.placed`), and nobody is shoved off one.** `FilmBodies` once took for a mark wherever somebody was ten ticks in: when the server was slow to say they had been put there, that was
  where they had come from, and they were kept there for the whole film (1.4 blocks off, half inside somebody else, on one screen and not on the other). Give a new film's marks from the same geometry the server stands
  them by. And the others pass through this screen's player on their way to theirs, which pushed them up to half a block off: `FilmUnmovedMixin` holds them while a film plays. `heads` measures both on both screens.
  **A film that moves its people half way through says so in `stands`** (`SupperFilm`, table and then street; `ReunionFilm`, wood and then shop): told nothing, every screen kept the others on their first mark, and
  the street was empty but for the one whose screen it was. The ground in a street isn't in any drawing, so both sides ask `Supper.ground`.
- **Bodies follow heads by the game's own rule** (`FilmTurn`: 50 degrees of neck, then .3 of the way a tick). A stiffer neck looked better by itself, but a pose leans the way the body faces and the lenses were
  set with that: it put the runner's head over the iron door's window.
- **Put a player down with `Gathering.put` or `Cutscenes.place`, never a bare `teleportTo`:** a teleport turns the eyes and leaves the head and body as they were, and those are what the others see. A preview's
  stand-ins (`FakePlayer`) never tick, so theirs stayed that way for a whole film.
- **Anyone with no part of their own** stands where `watcher(i)` says. `BeamGameTests` checks that nobody stands in anybody, or in its way.

- **A film that looks at the sky brings its own hour** (`client/effects/intro/FilmSky`, as the volume's title does): the server's clock is anything the tour left it at, and a shader pack tilts the sun's path. `GirdersFilm.find`
  tries every hour and place in the street for one with an open line to the sun and faces under it, on each screen by itself, and logs what it chose. So which way the sun is isn't the server's to know:
  whoever looks at it is turned there by the client (`Reel.looks`, and `GirdersFilm.her` for Lily).
- **Whoever says something in a film says it to those who skipped it too.** `Girders.said` remembers whether they heard Lily and Peter in the film; if not, the talk after it opens with the same lines.

## The ship

- **`Ship` changes nothing about the dungeon.** `bars` is one more question where the dungeon already asks who may stand where, and everything in `Ship` and
  `ColdRoom` is off unless `Reborn.on` and the beat is before `FAR`. Past it, or with no story, she is the dungeon she was, and anyone may go in.
- **The Navigator's chart room hints at Chapter Two** ([dungeons.md](dungeons.md#the-chart-room)): new wording there goes through `LandfallBook` or `ChartLayout`, and must
  not say what is coming, who is falling, that Peter fell, or how to get into the basement lab. The user approves its words.
- **She and Noonday each have a wall, not a rule of their own** (`QuestWalls`, since December 24, 2026; before that people were only put back over an unseen line). It stands `KEEP` blocks
  out, and `ROUND` says who counts as there. Whoever is inside already is never thrown out when the other leaves, and whoever logs in inside was there already (`tickCount`). A test, a preview or a
  jump that puts somebody near either before `FAR` or `AFTER` calls `QuestWalls.SHIP.torn(server, true)` (or `NOONDAY`) first, or puts them down through `Gathering.put`.
- **The dark is a drawing and a rule, no block:** players and thrown things are turned round at `DARK_X`; `parted` is one time both sides read.
- **The pods are real blocks in sealed ground** (`Sealed.working`), put there by `keep` each time the hold wakes and taken by `fold` or `to`. What happened to each is a flag
  (`pod:free:i`, `pod:gone:i`), so a restart puts back exactly what was there.
- **Nobody can fail to save three:** `fold` stops while only as many are left as are still needed, and passes over any with hands on it.
- **Tomas is one `EndbornEntity`** of kind `TOMAS`, brought by day while somebody is near and gone at dusk. He says "we" until he has his name and "I" after it: `Words` is
  the only place his lines are, and `ShipGameTests.whatIsSaidAtTheShip` reads them all.

## The ending

- **The Director is a gate, not an ending** (`Yard`; the user, December 23, 2026: "the director fight should be before this... we find lily at the end"). `Yard` only decides when he comes out and what he
  stands in the way of; the fight is `turning/NoonFight` with `Why.STORY`: no dome, no push, its own words, nobody dies of it (`carry`, `breath`), and it can be lost any number
  of times without the story moving. **`Yard.bars` is the one question** whether he is still in the way: `DeepHall` asks it before the iron, the panel and the console before
  what they say. `TurningData.beaten` is the one place that remembers he is beaten, for both the story and the flare, so a world that beat him before the story reached Noonday has an empty yard.
- **The blast is held, and the building stays** (the user, same day: "otherwise I like your idea", of a blast that is huge but held). If Noonday went, she would have died for nothing, and the mirror
  is needed later. So the size of it is shown by what gets round the door: the room filling behind the window (`FILLS`, `WHITE`), the bulge, the shaking, and the shield nearly going (`NEARLY`).
- **She slams a button and the door slams** (the user: "the door should slam close fast and we should see the redrun user toggle their slow mo"). The red is the real one: the film sends the same
  slowed view Redshift's owner has (`TowerGeometry.SLOW`), so if that look changes, the film's does too.
- **The notebook says there is a lab, and nothing it could be asked** (`Notebook`; the user: "we should find in the book descriptions about his lab in the basement rather than be told the whole plan
  for the masts"). A test keeps the masts, the mirror and the way in out of it. Its rooms are `generate-town-buildings.py`'s `lab_below`: change one and change the other.
- **`NoonTower.keep` is the one place its blocks are put right.** Every second, near it, whatever isn't as the beat has it is changed: iron, lamps, pod, the room
  whole or gone. So a beat set in the console, a restart in the middle, or a Noonday built before the tower had a room all come right by themselves. While a film plays there
  it does nothing, because the film moves the same blocks.
- **`Brush` puts blocks down in the world or on one player's screen.** The console's showing uses the second, so nothing real changes.
- **One set of numbers.** `TowerGeometry` has where everybody is at each tick (`mark(part, alone, t)`, `lily(t)`, `edge(t)` of the door); the server puts people there and
  the film looks there. `NoonGameTests.nobodyWalksThroughAWall` walks every part through every tick against the drawing: move a key and run it.
- **One reason for the blast: the Endborn rigged the reactor to go when she leaves her pod** (Jay's, December 23). So nothing up there is wrong before `OPENS`: no siren, no
  needle past the red, no words about it on the way up. She says so in the runner's arms (`RIGGED`, `HURRY`), the needles go over as she does (`NEEDLES`), and that is why she runs back in.
- **The button is at the back of the room** (Jay's: "This would give more reason for her to run in and press it"): `TowerGeometry.BUTTON`, on the south wall past the gauges, ten blocks from the door.
  It has to be seen from the doorway and she has to be seen from it through the last of the gap, past the reactor's foot; `NoonGameTests` checks both lines. A film's far-off
  person in a gap is a long lens (a view of 12 to 17 degrees), not somebody moved nearer. Old Noondays are put right by `NoonTower.keep`.
- **What happens at the iron door, in order** (Jay's, December 23): she runs in without a word, the button, her scarf, the door slams, the runner's red and their hand on the scarf, then the shouting and Sunborn's
  blast (`GATHERS` to `FADES`), then "I'm so sorry...", and only then her lines, through the window. The mark that blast leaves is a door of its own (`NoonIronworkBlock.MARKED`,
  `NoonTower.Leaf.MARKED`), put there while the glare hides the change, and it is under the scorching of the bowed door as well.
- **One pair of hands does a thing in a film, and the rest watch** (Jay's, December 23, of Lily's pod: "only one opens it and makes the hand motions, not everyone"). The same
  gesture on everybody at once reads as a row of copies, and whoever is nearest the lens hides the one who matters. `TowerGeometry.opens` says whose hands; the others stand back
  from it, where the lens sees past them.
- **It ends straight in front of the door** (Jay's, December 23): her last line is for her dad, whoever ran looks at the scarf (`HOLDS_IT`), all of them walk up to
  stand in front of the door (`TOGETHER`), "Lily...", and the lens goes up (`RISES`) past the next title on the wall (in the middle at `LETTERS`; it is slower there and never stops, `TowerGeometry.climbs`: "it doesnt need to stop on the chapter title"). The title is on the wall from
  `TOGETHER` on and out of the frame until the lens gets there: what a rising camera uncovers was always there. Where it is and how wide it is are `TowerGeometry.TITLE_AT` and
  `TITLE_WIDE`; `NoonGameTests` checks that there is wall behind all of it and that nobody hides anybody from the front.
- **And past it, into the sky** (Jay's, December 23): by `OVER` the lens is clear of the tower (`SKY`), the sky cracks twice (`CRACKS`, `WORSE`), tears open
  (`TEARS`), somebody comes out and down across it at forty-five degrees (`SOMEONE` to `LOST`), and it shuts (`HEALS`): `client/effects/setpiece/SkyRiftArt`. **It is Claire,
  in her own body and her cheerleader's clothes** (`SkyRiftArt.her`, a `StoryActorEntity` this client makes for itself, drawn after the world's own entities so that the fire comes behind her). Only
  how far off she is keeps anybody from being sure: no name, no word, and the sounds have subtitles of their own (`reborn_sky_breaks`, `reborn_far_strike`), because a borrowed
  sound brings its subtitle with it ("Distant meteor strike").
- **Whatever comes down out of the sky comes down like the old builds** (Jay's: "Use the same animations and stuff as like the houses / builds falling"): `BuildArt.burning`
  (fire, smoke, blocks burning off it) on `BuildGeometry.at`'s way. The first version, a small dark shape sinking straight down with a thin line of light over it, "looks really
  bad". By day additive fire is washed out against the sky: draw the same ribbon in the SOFT pass under it.
- **A thing far off in the sky is placed in degrees, not blocks** (`DoorFilm.Sky.at(round, up, near)`), at 86% of this player's own render distance: it is the same size for
  everybody and the land still hides it. Look first at how much of the frame it fills, and keep all of its way in one picture: a wide shot with the whole fall across it, not a lens that chases it.
- **Never stand a made-up dark figure in for somebody we have a model of** (Jay's: "get rid of the black figure ... looks so bad"). Use the model, and an animation the game
  already has: `render/FreefallPoseRenderer.shape`, `turn` and `limbs` are the players' fall into this world for any body. Dark clothes go black against fire and sky: light the
  body from the lens's side and from the fire (`RenderSystem.setShaderLights`), and put the level's own lights back.
- **Somebody far away is drawn at their real size for how far that is** (Jay's, of her at three times it: "way too large"). What has to be noticed from there is what is round
  them: the fire, the smoke behind them, the way it all goes.
- **Bring something nearer along the line to the lens, not along the lens's own way:** fifteen degrees off the middle, the second puts it visibly beside what it was in front of.
- **Parts, not players** (`IronDoor.parts`): one runs (Redshift, else somebody without either light), one shields (Aurora), one lends (Sunborn), and the
  rest wait. With only two, the Sunborn runs and lends (`BOTH`).
- **The run can't be lost.** A fall or a death puts them back at the last stairs they reached (`TowerGeometry.stairs`), and nothing up there starts until all of them are at the iron door.
- **No power works in the reactor's light:** `Dampening.dampened` asks `LastRun.drowned`. On the balcony they do, or nobody could hold the blast back.
- **The flare's countdown starts as the hall's film ends** (`DeepHall.clock`; the user, December 23, 2026: "when everyone finds the information inside the
  base"). Until `Beat.RUN` readings found on their own tell people and start no clock (`FlareWatch.waits`). It is told to everyone in the cast, and `RebornData`
  remembers that the story started it (`DeepHall.CLOCK`), so the console can take it back.
  **It holds at one day left, and Chapter Two moves it** (`FlareWatch.hold(Beat)`: 24, 18, 12, 6 hours): to bring it nearer, give a beat its hours there, and nothing else. It waits while anyone
  watches a scene, tells everybody who knows (`flare_watch.nearer.N`), and stands still again (`stands`: fewer fires, other talk in the towns). Moving the day by hand below that lets it land (`loose`). The panel says the story first and the flare after it (`StoryLead.beyond`).


## The nights

`nights/` belongs to the new world, not to the story: it asks `Reborn` when there is one, and has a clock of its own when there isn't.

- **`Nights` decides once per night,** for the whole world, and `NightsData` saves it: `HUNT`, `WATCHER` or `NOTHING`. Groups are `PlayerGroups` 48 blocks
  apart. Three pieces of fallen light in one group (`pieces`) count as a visit on any dry night.
- **An awakening brings the first visit** (`Nights.due`, `Sleepers.anyWoke`; the user, December 25, 2026): the night of the first new power that wakes in anybody, in the story once the beat is `LOW`. With nothing awake it comes a day
  later. The order that night: Peter goes home, Guynorman tries his radio (`RadioCalls.holdsTheNight` keeps the night for both), the First feels it (`Felt`), Tomas a few seconds later, thirty seconds of quiet, and then they come. All of it takes
  a while, so past `TOO_LATE` (midnight) it is the next night's, and nobody is kept from their bed for it.
- **`Felt` plays once for the world** (`NightsData.felt`), for everybody at once. It waits up to a minute for whoever is talking, asleep, in a dungeon or in another scene. Skipping it counts as seen; everyone leaving in the middle doesn't. Switched off
  (`Cutscene.FELT`), they come all the same. The console's "The first visit is still to come" makes it due again.
- **`NightHunt` is one visit:** quiet, a seam each (`SEAM` ticks, shared with `NightArt`), then the pack. Whoever has a foe fights; whoever hasn't takes a
  `post` round the last place they knew. One at a time looks for a `gap` it can see somebody through. **They step only to what they can see** (`EndbornEntity.sees`), which is
  the whole of "shut the door", so never give them a second way in.
- **A Strider can't walk through a doorway** (2.8 blocks tall), so it folds in, and only from where it can see in: 9 to 14 blocks out. When it sees its foe
  and has no way to them on foot (`shutOut`) it stays put until it may fold. It used to walk on while its fold rested, lose sight of them under the top of the
  door, and stand there, and players could leave a door open all night; `NightsGameTests.aShutDoor...` failed now and then for it. When a test like that
  fails, print everyone's place, act and sight every ten ticks: that showed it at once.
- **`NightGround.at` is where one of them can stand** outside: solid top, room for three blocks, not in a town or a dungeon. `side` picks several along the trees.
- **Everything out there is forgotten with the server** (`Nights.stopped`), and an Endborn whose visit is gone folds away by itself.
- **`FallenLight.wake` makes a lit monster:** a gifted mob of origin `FALLEN`, marked rolled and touched so nothing else gives it a power, scaled by `MobScaling.keepPace`.
- **A nights test chooses who has woken** (`newpower/WokenTestSupport`) and has no story (`reborn/RebornTestSupport.off`): an earlier test's player may have woken, and the First feels it in the middle of yours.
- Tests: `nights/NightsGameTests` (one batch each). Photographs: `-Ponly=nights`, `-Ponly=guards` (`nights/NightStage`, `gifted/GuardStage`); the First's two scenes and Tomas after them, for a video: `-Ponly=feltfilm`.

## Chapter Two: the crash site and the bell

The plan is [volume-two-chapter-two.md](../volume-two-chapter-two.md), and what is built of it is told there under "as built". Its beats go on from Chapter One's
in the same `Beat`: `SMOKE`, `FALL`, `CLAIRE`, `HOME`.

| Built | Where |
| --- | --- |
| The morning it begins, Peter's lamp, the smoke, what he says | `reborn/Smoke`; the smoke on every screen is `SmokePayload`, drawn by `client/effects/setpiece/CrashArt` |
| The shape of the crash site and every place in it | `reborn/CrashGeometry` (`Place.at(along, across)`) |
| Finding a wood for it, and ploughing it up | `reborn/CrashSite`: the search on a thread of its own (`builds/BuildWork.AWAY`), all of the digging at once, while nobody is near |
| The Endborn who listen, and their seam | `reborn/Listeners`, `SeamEntity`; who may come near is `Team.Quest.CRASH` |
| Claire: behind the tree, with them, at Peter's | `reborn/ClaireBack` (role `CLAIRE_FALLEN`, tag `heroesevolved_claire_back`) |
| Her coming home | `reborn/Reunion`, its beats, lines and marks in `ReunionGeometry`; film `client/reborn/ReunionFilm` on `MomentFilm`, his string `client/effects/setpiece/ReunionArt`; its music is written to those beats (`ReunionScore`, [audio.md](audio.md), "A piece for one scene"): change a line or a length and `ReunionScoreGameTests` says that it must be played again |
| The console | `RebornAdmin` buttons 23 to 25 (`lamp`, `crash`, `bell`), stops in `AdminJump` |
| Tests | `reborn/ChapterTwoGameTests`: both ways home, played from the lamp to the bench |
| Photographs | `first-town-preview.init.gradle`, `-Ponly=crash` (`,site` the place alone, `,nosite` without it) and `-Ponly=bell` (`,foot` in by the shop's own door, `,film` a photograph every tick), moved along by `reborn/CrashStage` |

- **Ask `OldPeter.there(world)` in anything that runs every tick,** not `shop(world)`: that one reads the street's paving, and while the town is still being made it
  stops the server until it is. In the same way `VillageTickets.there` says a chunk is really there; `hasChunk` says yes as soon as it is held.
- **Ground that is thrown about block by block is a chequered floor.** The first crater picked each block's material at random and looked like noise from
  every side. `CrashSite.patch` is smooth noise a few blocks across: what lies where, how high the heaps are and where the ground still glows all come from it.
- **The ground is under what grows, and more grows than trees.** `CrashSite.floor` took a jungle's bamboo for the ground, so everyone stood on top of it, seventeen blocks over Claire, and the story
  stopped. Bamboo, cane and giant mushrooms are looked through now, and taken away where it burnt and where anybody stands (`CrashSite.cut`).
- **Look for a place by what it has to look like, and look further rather than take a bad one.** A town on open grass got a crash site "in a wood" with no tree in it, and a
  desert town got one half up a mesa. The share of wood has to be .8, the crater's own land counts most, and the search widens three times before the best there is will do.
- **A place found can be somebody's by the time it is used, and the story still has to go on.** `CrashSite` keeps 64 blocks from any player's home (`PlayerHomes`), when it looks and again when it digs.
  If everywhere it found is taken it looks all over again (twelve times at most, with another seed), and from the fourth on 24 blocks will do.
- **Asking the generator for the height of the ground costs milliseconds a column,** and a search asks thousands. Two places a tick looked cheap and would have held the server at a few
  ticks a second for a minute. Take down what belongs to the server first (`FirstTown.stands`, `Dungeons.places`), ask the generator on another thread, and ask each column once.
- **What stands far off is drawn to be seen from there.** The smoke at its true size was a thread from the town. It is as high in the sky from there as from halfway.
- **`face(somebody.position())` looks at their shoes.** Two people talking half a block apart showed the lens nothing but hair, whatever the angle. `StoryActorEntity.meet` turns to
  them and looks them in the eye; and people a scene has to see the faces of stand at least a block apart.
- **A story's skipped days bring an Eclipse with them,** and at totality nobody has a power, so nobody is a team: `BeamGameTests.Told` ends it every tick. A test's players don't
  age either: one struck once by a mob is "in a fight" for good, and `Gathering` never asks them anywhere (`setLastHurtByMob(null)`).
- **She goes with whoever is nearest,** so in a test the one who stays behind has to be further from her than the one she should follow.

## Chapter Two: at Guynorman's

Beats `HOME` (supper), `QUIET` (three nights), `DOWN` (his door is open) and `PLAN` (they have read what he left).

| Built | Where |
| --- | --- |
| Supper, and how it ends | `reborn/Supper`, its beats, lines, places and what is on the table in `SupperGeometry`; film `client/reborn/SupperFilm`, who is at the table in each of the nine evenings `client/reborn/SupperEvenings`, the drawer's light, the candles and the scarf `client/effects/setpiece/SupperArt`; its music is written to those beats (`SupperScore`; [audio.md](audio.md), "A piece for one scene"), so a changed one means playing it again |
| The three nights: the hammering, his bolted doors, Peter's bench, Tomas, and which half of the lab is broken up when | `reborn/Hammering`; the Endborn's nights ask `Hammering.quiet` |
| The lab as he leaves it | `town/LabWreck` lays `town/landmarks/lab_wrecked` and `town/below/lab_wrecked` over the lab, and takes them off again. Both are drawn as changes to the lab's own drawing (`Changes` in `tools/generate-town-buildings.py`) |
| What is found by looking at it, and Peter on the radio | `reborn/Underneath`: one `Find` each, by its marker in those drawings, with its text in `reborn.heroesevolved.below.*` |
| Whether he is in | `Aftermath.away` (he is out after Lily), `Aftermath.gone` (nobody has seen him since supper) |
| The console | `RebornAdmin` buttons 26 to 28 (`supper`, `quiet`, `below`), stops in `AdminJump` |
| Tests | `reborn/GuynormanGameTests` |
| Photographs | `first-town-preview.init.gradle`, `-Ponly=supper`, `quiet`, `under`, or all three in that order (`,film` every tick of how supper ends), moved along by `reborn/LabStage` |

- **What makes a film worth watching** (the user, December 25, 2026, on the 2,473 timelines ending: every cutscene has to be "this good and creative with
  storytelling"). Supper was filmed twice: the first cut showed what happened, in twenty seconds, and said nothing. What the second one has, and the next one needs:
  - **One idea, and it can be said in a sentence.** Here: it is about one empty chair. Every picture is that idea again; what isn't goes.
  - **One picture that comes back changed.** The same lens, never moved, at nine evenings, at tonight, and at him alone. Nobody has to be told what has gone.
  - **What the player already knows, used.** Nine clocks were in his house from the start. Now each is an evening, and he breaks them in the order he would least like.
  - **Few words.** Three lines, all from the plan. The best of it has none.
  - **A rhythm**: each evening shorter than the last, one long hang in the air, one long wait before the last clock.
  - **It ends on a question**, from a place nobody has looked from yet.
- **What the film's tools are for.** `MomentFilm.Reel`: `hides` (who isn't in this picture: somebody's pig walked in front of the lens), `stage` (what is drawn into the world for one
  picture), `grade` (the colour of the whole of it, `client/effects/Gloom`: memories are warmer, tonight is not). `client/effects/PictureShards` breaks the picture on the screen into pieces of
  itself. People who are only remembered are drawn, not spawned (`SupperEvenings`), and tinted as one, or their clothes catch the light of tonight.
- **Somebody at a table is posed, not seated on something**: hips on the chair's height, knees bent, both feet on the floor, hands on the wood. Photograph it from the side; from the lens it
  looked right while he sat a hand's breadth in the air.
- **Cloth held in a hand hangs from it** (Lily's scarf, `SupperArt`): a chain of points under gravity, worked out from the film's own time, so it is the same on every screen and in every take.
- **A film's sound is recorded in the real game** and laid under the pictures: `-Ponly=supper,film -Pwave` prints `SUPPER_SOUND <tick> <bytes>` for every tick, which says where in the
  recording the film begins ([previews.md](previews.md)). A film run saves the game muted in its `options.txt`: set `soundCategory_master` back to 1 first, or it is a recording of nothing.
- **A wreck is a list of changes, not a second house.** Each cell of the lab changes only where the lab still is as it was drawn, so whatever a player has put in his
  house stays, and taking the wreck off gives the same house back. Frames and paintings aren't cells: they are emptied and hung on their own, once the entities of those chunks are there.
- **Things to read are read by looking.** Nobody clicks anything: whoever stands by it and turns to it reads it, and everybody near them does (`Underneath`, `Aftermath.reads`).
- **Nights are counted by their dawns** (`Hammering.nights`), on the calendar's clock: days since a beat began would make "three nights" end at noon.

## Chapter Two: the night he comes to town

Beats `NIGHT` (he is out there, or comes again tonight) and `TAKEN` (he has gone home, and somebody is missing). `PLAN` waits for three in the morning.

| Built | Where |
| --- | --- |
| The night: asked over, first film, his round, the bell, second film, dawn | `reborn/NightCall` (`Part` IN, ROUND, SIX), its beats, lines and places in `NightGeometry` |
| The street: doors and lamps broken and mended, people woken and sent, the bell's strokes | `reborn/NightTown`; what it has taken down is in `RebornData.kept` until it is back, also over a restart |
| Him from door to door | `guynorman/GuyErrand`, the head of a `GuyFight` that can't be won; what a door is and what is said there is its `Night`, so it is tested without a town |
| The films | `client/reborn/NightFilm`; the lamps' light, the seam and the dust `client/effects/setpiece/StreetArt`; their music is written to those beats (`NightScore`; [audio.md](audio.md), "A piece for one scene"), so a changed one means playing it again |
| The console | `RebornAdmin` button 29 (`night`): he comes, the film is over, it strikes six, he has gone home |
| Tests | `reborn/NightCallGameTests`, `guynorman/GuyErrandGameTests` |
| Photographs | `first-town-preview.init.gradle`, `-Ponly=nightcall` (`,six` begins at the round, `,film` every tick), moved along by `reborn/CallStage` |

- **A street at night is dark only where the picture is made dark.** The town's windows and lanterns light it whatever the hour, and with every street lamp out it still looked like dusk.
  `Gloom.draw` with its pool on what the picture is about, worked out from the lens every frame (`NightFilm.dark`), made it three in the morning.
- **A film's Guynorman is each screen's own** (`GuyEntity.played`: the act, how far into it, how far he has walked). The server has none while a film plays, so a skip, a stop and the console have nothing to clean up.
- **`Radiance` only draws in the soft pass.** Asked for inside `if (c.glow())` it draws nothing and says nothing. `Radiance.lamp` is what lights the road and whoever stands on it; a glow only
  lights the air.
- **A drawn door is lit from in front of it.** Lit as a block, its edge beside the wall takes the light from inside the wall: a black stripe down the picture (`BlockRenderer.renderSingleBlock` with one light).
- **No two towns are the same, and a beat that waits for a place must not wait for a perfect one.** `NightTown.of` once wanted level pavement in front of Peter's door and a house
  farther down across the street. Where the street climbs there is half a block of step there, so there was no town, no night, and nothing said why: the story stood still
  (four real games found it; the test town is flat). Now Peter's door is always one of them and the first door is the best there is. A new beat that asks a place of the town needs the same fallback.
- **Time stands still for whoever plays it, not only on their screens:** `NightCall.hold` sets every world's clock back to three once a second, and whoever sleeps that night is woken at three (`SleepFinishedTimeEvent`).

## Chapter Two: the lighthouse

The tower, its mirrors and its keeper: [dungeons.md](dungeons.md#the-lighthouse) and the bosses skill. What follows is the story's.

| What | Where |
| --- | --- |
| Who it has, waking them, the light, the iron, what is down there | `reborn/Undercroft`; the flags all begin `lighthouse:` |
| How the keeper ends, for everybody up there | `reborn/Morning`, `client/reborn/MorningFilm` |
| The nine counted in, from Peter's radio call to dawn | `reborn/CountedIn`, its beats, lines and places in `CountedGeometry`, `client/reborn/CountedFilm`, the pages in `client/reborn/DrawnPage` |
| Their music, written to those beats (a changed one means playing it again) | `reborn/LighthouseScore`; [audio.md](audio.md), "A piece for one scene" |
| Tests | `dungeon/LighthouseGameTests`, `reborn/ChapterTwoGameTests` |

- **`TAKEN` waits for the keeper, `MORNING` for them to come to Peter's door, `COUNTED` is how it stands.** Whoever has Sunborn when `TAKEN` begins is taken; with nobody who has it, nobody is, and the team rule keeps the last stair shut.
- **A team rule bars the way in, never the way on.** `Undercroft.bars` leaves a floor that has begun alone (`Listeners.bars` does the same): when the Sunborn's game dropped in the
  keeper's film, everybody else was put out at the door, the room started again and he had to be beaten twice. Whoever dropped is credited too (`KeeperFight.ends`).
- **A film with one player in it who may not be there.** `CountedGeometry.shows` runs past the tenth page when nobody was the tenth, so there is one list of beats and not two; both sides ask `has` before a beat happens.
- **Nine people who aren't in the world.** They are only on the screens (`CountedFilm`: civilians with ids below nought), moved a tick ahead of the game with `lerpTo`, which makes them walk by the game's own legs.
- **A drawing of somebody is made from their skin** (`DrawnPage`): the colours of the face, with its real eyes and brows rubbed out and drawn again by a child. Whoever changes `CountedGeometry.LOOKS` changes both, and the pod they sleep in.
- **`PAGES` is in the order they come up, `NAMES` in the order of the nine.** The first cut mixed the two, and Little Mae stood behind Dorrie's page.
- **Faces in the dark at noon.** The game lights people from north and south, so in a street that runs east and west everybody's face is grey. `MomentFilm.Reel.light` gives a film its own two lights for whoever is in it.

## Chapter Two: Hugh's lamp

What a dungeon beside the story looks like: nothing waits for it, and nothing after it needs it. The tunnel itself: [dungeons.md](dungeons.md#the-914).

| What | Where |
| --- | --- |
| Hugh by the bell, at the mouth, giving the lamp away, at home with Nell and the six; everything they say | `reborn/RedLamp`; the flags are `redlamp:told`, `redlamp:in` and `redlamp:home` |
| The film as the fight ends | `reborn/NineFifteen` (the server's part), `NineFifteenGeometry` (beats, marks), `client/reborn/NineFifteenFilm`; its music is written to those beats (`NineFifteenScore`) |
| The objective, the team rule | `Deed.LAMP` in `journal/Objectives`; `Team.Quest.TUNNEL` (Redshift) |
| The console | `RebornAdmin` button 35 (`hugh`): told, the train is in, the lamp is given; the stop `tunnel` of "Go to any part of the story" (`Stages.tunnel`) |
| Tests | `reborn/RedLampGameTests` (their words, and all of it played), `dungeon/TunnelGameTests` |

- **Where somebody is, is one question asked once a second** (`RedLamp.where`: by the bell, at the mouth, nowhere). Whoever isn't there any more is let go of and made again at the next place, so a restart, the console and an unloaded chunk need nothing of
  their own. What must be seen first (he finishes his sentence, he walks off down the road) holds the answer back for that long.
- **The lamp goes to whoever has Redshift, then to whoever is there.** `whose` waits for them a while; the item is only minted as it leaves his hand (`gives`), so closing the world half way through gives it away the next time.
- **Look somebody up in their own level** (`level.getPlayerByUUID`), not in the server's player list: a game test's players aren't in the list, and he stood there with his arm out for ever.
- **Seven people in one film who aren't in the world,** as the nine were (`CountedFilm`). The hug is two bodies posed at each other by hand; from the side their arms are a tangle, and three quarters on from low down it is a hug.

## Chapter Two: the third mast

| What | Where |
| --- | --- |
| The second page, which mast is next, what Peter and Claire say on the radio | `reborn/SecondPage` |
| Both films and the fight between them, on the server | `reborn/ThirdMast`; beats, lines and places in `KiteGeometry` |
| The fight | `guynorman/GuyKite`: the head of a `GuyFight`, as `GuyErrand` is for the night in town |
| The lens, and the Guynorman in the films | `client/reborn/KiteFilm` |
| The films' music, written to those beats (a changed one means playing it again) | `reborn/KiteScore`; [audio.md](audio.md), "A piece for one scene" |
| The light as a string, and as an arc over the hills | `setpiece/KiteArt`; where the arcs come down is `TurningPayload.meet` |
| Tests | `guynorman/GuyKiteGameTests`, `reborn/ChapterTwoGameTests.theSecondPageSendsThemToTheMasts` |

- **`MASTS` waits for the third mast, `KITE` for him to let go, `FOLLOWS` is how it stands.** `Masts.turn` asks `ThirdMast.turned` first, so nobody's radio line lands in the film. From `MASTS` on the ring in Noonday's
  yard refuses (`Turning.call`): crouching in it would turn the flare behind the story's back.
- **The light is drawn from him, not beside him.** `KiteArt` asks for the bones of his hands every frame, in the fight from what he does (`GuyAct.WINDS`, already synced) and in a film from `KiteFilm.shows`, so
  the string is in his fingers whatever the pose does. `NoonArt.mast` leaves the mast out that `KiteArt.has`.
- **A thing seen past what is drawn of the world is brought in along its bearing** and drawn as much smaller (`KiteArt.near`): the arcs end a thousand blocks off, and nothing past the far plane is drawn.
- **A lens on the end of something that is pulled** goes by the same steps the pull is drawn by (`KiteArt.wound`), or it slides while the hands work.

## Chapter Two: the last night

| What | Where |
| --- | --- |
| The whole of it on the server: gathering, the two halves, who goes down, the three films | `reborn/LastNight` |
| Every place, number, beat and line of it | `reborn/LastNightGeometry`, which the server, the lens and the drawing all read |
| His half of the fight | `guynorman/GuyNight`: the head of a `GuyFight`, as `GuyKite` is; it asks `GuyNight.Shield` for everything of the other half |
| The lens and the people in the films | `client/reborn/LastNightFilm` |
| The dome, the ribbons, the floor of light, the tear, the flare as a ceiling and as the edge of a night, the two beams | `setpiece/LastNightArt`; the Earth from out there `LastNightSpace` (the beams meet, the one light goes round, the shield opens; and once more as the flare stands off); the plate, the candle and the shard `LastNightProps` |
| What every game knows of the shield | `ShieldPayload`, `client/ShieldClient` |
| The films' music, written to those beats (a changed one means playing it again) | `reborn/LastNightScore`; [audio.md](audio.md), "A piece for one scene" |
| Tests | `reborn/LastNightGameTests`, `guynorman/GuyNightGameTests` |

- **Each half waits for the other, and is told that it does.** His parts end at a floor of health until the shield has grown (`Shield.open`), and the shield doesn't grow until he is in that part
  (`LastNight.shield`). Whichever is first gets a line on the screen; without it both looked like a bug.
- **The night keeps its own list of people** (`Night.everyone`). Whoever is in Peter's shop isn't in Noonday's yard, and may have logged off there: look them up in it, never in the server's list. Whoever logs in again
  is a new `ServerPlayer`, and takes the old one's place in it.
- **The films hide the real people and draw their own,** so everybody a film brings in has to be let through its `hides`. Guynorman has his own renderer and none of the events that hide a living entity reach it: `GuyRenderer.unseen`.
- **The sky belongs to the flare,** which draws itself at midnight too. A film that ends in a dark night has to say so: `LastNightFilm.night` takes the flare's aurora and its light away.
- **What he does on a turn is asked for on the last tick of his rest** (`rest > 1`, not `> 0`): one tick later he has begun something else, and he never once went for a light.

## Chapter Two: the worn-out days

`reborn/Worn` counts what each of them still has to rest (`RebornData.worn`, in ticks, only while they are here); `client/WornOutClient` is all that anybody sees of it, told by `WornOutPayload`.

- **What anybody asks:** `PlayerEnergyService` for the bar (`Worn.maximum`) and how fast it fills (`Worn.recovery`), the Supers' own check, `nights/Nights` and `nights/NightHunt` for who the Endborn go for.
- **The flicker leaves drawings out, not particles:** `WornOutClient.blinks(entity, seed, now)` is asked where a power's pieces are drawn, and answers for two ticks at a time, or it reads as a fault of the screen.
- **The shaking hands come after every other pose** (`mixin/PlayerModelMixin`), so they shake in a gesture too.

## Chapter Two: supper and the page

| What | Where |
| --- | --- |
| Gathering, the two halves, what is said, the morning after | `reborn/Mending` |
| Every place, seat, beat and line of it | `reborn/MendGeometry` |
| Guynorman in the barn for good, the hay, the stool, the empty chair, the crate; Theresa beside him | `reborn/Bedside` (what she says is in `turning/Theresa`) |
| The lens, the people, Peter's hands as he sees them | `client/reborn/MendFilm`; the page, the plate, the jar, the blankets, the lamps and the scarred hand `MendProps` |
| Its music, a piece to a half, written to those beats (a changed one means playing it again) | `reborn/MendScore`; [audio.md](audio.md), "A piece for one scene" |
| Claire without her bandage | `Role.CLAIRE_MENDED`, which `ClaireBack` gives her from `MENDING` on |
| A bench that takes a picture of any tick of it | `tools/mend-film.init.gradle`, `reborn/MendPreview`; all of it in the real town, `-Pwhole=true`, `reborn/SupperFilm` |
| Tests | `reborn/MendingGameTests` |

- **It is dark between the halves for as long as the slowest screen takes.** The players are put in the shop, each screen answers once its land is there (`Mending.ready`), and only then does the second half begin, for all of them at once.
- **A plate that goes round has one list of who it passes** (`MendGeometry.passes`), so that the server's hands, the lens and the plate agree for one player and for eight, and for a Sunborn who isn't there.
- **Somebody drawn sitting has their eyes where they sit.** `Doubles.draw` took everybody's eyes to be at standing height, and everyone at supper looked at the floor. Give it `eyes`: .98 for the floor, 1.46 for a chair.
- **Everybody has something to look at** (`MendGeometry.gaze`), and it is raised as the plate comes near: a head bent right down to its own lap shows the lens its hair.
- **What a film needs in a place and an admin's showing hasn't got there is lent to that one screen** (`MendFilm.lends` and `back`): the hay, the chair, and light blocks. Nothing is put in the world for it.
- **Dropped items lie on the floor of a film.** Three "guns" at supper were item entities; `hides` takes `ItemEntity` too.
- **Wait for a drawing to stand before anything is laid in it.** The barn goes up when somebody first comes near. Hay that was put there a second before was built over (`FirstTown.barnUp`).
- **A hand the film draws itself** takes the entity's own away with `StoryActorEntity.armHeld`, on that screen. It is always the game's own arm in that person's skin (`Held.arms`, `Pen.arm`; `MendProps.arm` for one that lies in the world): never fingers, never
  stretched (the user, December 26, 2026). At its real size beside a thing 0.3 across it is `MendFilm.LIFE`; any smaller and its shoulder end floats in the picture.
  It is 0.7 of a block long, so whoever reaches leans in: the lens comes to within 1.1 blocks of what is held (`barnSees`, the jar and the
  blankets), or the arm ends in mid-air. Work out where its other end falls in the picture before photographing: it has to be under the edge.
- **A stage in space has the good light too** (`SpaceStage.stage` flushes `Radiance` between its soft and glowing passes), but its looks are made for things a few blocks across: build the stage that small (`LastNightSpace`: the Earth is 8 blocks) and set
  `c.daylight = 0`. A lens there can be turned about the way it looks (`roll`), so "up" can be away from the ground in one shot and north in the next.
- **What is brighter than everything has nothing brighter behind it.** The shield was a white ball with the flare going past before and behind it: the streams are thinned where they cross it on the screen (`LastNightSpace.flare`), and it is green and gold again.

## Rules for its words

- A beat's `lead` is one instruction and at most 260 characters: it goes beside what the panel says of a missing power, and
  the packet holds 512 between them. `track` is at most 60.
- **Nobody may name what is coming to the sun, Sylar, or the Endborn** until the story has. Townspeople say "the tall ones".
  `RebornGameTests.everyBeatSaysWhatToDoNextAndNothingGivesTheSunAway` reads every line.
- Nobody in the town has met one, nobody links them to the players, and every rumour carries a clue: that water keeps them off, that they
  step through walls, that people who go looking are the ones who turn up as them, or the Halcyon Drift.
- The town only talks of them once Lily has (`Reborn.rumours`); in a world without the story they always do.

## Reusable patterns

- **A room that stops in mid-air is drawn by us, all of it** (`SteelFilm`; the steel at the kitchen table). Everyone in the picture is a `Figure`: a player model posed from the film's own clock,
  so "stopped" is that clock held at one tick for everybody but the one who can still look round. Real players and `FilmBodies` go on breathing. A model baked by hand has `young = true` until it is told
  otherwise (a small body with a huge head), and any block of the room that the film moves is lent: hidden for the film, and put back in the dark before its last tick, or two ticks after a skip.
  A thing falling keeps its speed and its turning up to the tick it stops at, or the stop reads as a slow landing.
- **One face turning into another in the same place** (the steel): the reflection and the real head behind it are lined up on the lens at the cut (`SteelGeometry`), so the eyes don't move and only whose they are does.
- **A head goes round its neck, not after a point** (Jay on the first version: "it looks like the players head snaps at the end"). Three causes, all in `client/reborn/Figure`: a look moved from one point to
  another passes right by the face on its way (`looks(a).turns(b, k)` turns by angles instead); somebody lying down turned their head by the way they lay, where their own feet are "straight down" and a head has no left or
  right, so it spun as they sat up (`lie` turns it on the shoulders they have by then); and a pose that begins anew in the middle of a shot (begin it on the cut). A picture a second shows none of it:
  `client/reborn/SteelJumps` (uitest) measures every head, body and hand a quarter of a tick at a time, and found 32 jumps in a film that had been looked at from end to end. Copy it for the next one.
- **A step that was a talk and gets a film in front:** `KitchenTable.begin` plays `Splinter` and hands it `talk` as what comes after. The film sets its own flag at its point of no return
  (`Splinter.OUT_OF_THEM`), so a world shut afterwards goes straight to "What happened to you?"; before it, nothing has happened and all of it is told again. Switched off, the old script says it all.
- **A bench stands 400 blocks from the spawn** (`SteelPreview`): the prologue's bunker is under a flat world's spawn, and its alarm lit the windows red.
- **A line anybody can hear at any time must be true at every beat.** Reading both chapters through (December 26, 2026) found about twenty that were right when they were written and stayed
  on: Peter "can't stop smiling" while Sunborn was kidnapped, Theresa waiting for Lily's cart after Lily had died, the radio quoting Guynorman while he was behind a bolted door. A `default` in a
  `switch` on the beat is where they hide. When a beat is added, or something happens to Lily, Guynorman or Claire, read `OldPeter.second` and `menu`, `Theresa.script`, `Neighbour.nextDoor`,
  `ClaireBack.script`, `Turning.lead`, `FlareNews`, `TownTalk` and `PeterLand` for that beat, and add a line to `TalkKeepsUpGameTests`, which walks the first ones through all of them.
- **A drawing's cells count from its anchor, a `Site` from its corner.** `outpost/noonday` has `anchor: 0 16 0`, so its lamps were looked for sixteen blocks too low and
  none ever went out. Add `anchorX/Y/Z` to a cell's offset before asking `Site.cell` (`NoonTower.lamps`).
- **"Near" is not "inside".** The iron door opened for somebody standing in front of it, and the scene began while people still stood at the open doorway: both asked how
  far they were from the middle of the room. Ask whether they are within its walls (`DeepHall.within`).
- **An unlit redstone torch lights itself again** two ticks after it is put down. For a dead one use something else (`NoonTower.dim`: a red candle).
- **An `@EventBusSubscriber` class is loaded before any item exists.** A `static final ItemStack` of one of ours in `DoorFilm` stopped the whole game from starting. Keep it in
  a class nothing subscribes (`FilmHands`), or make it when it is asked for. Game tests can't catch this: a dedicated server never loads the client's classes. Start the client once.
- **Players in a film hold what they were holding.** Somebody carried Lily with a sword in their hand, and "still holding her scarf" was said of a hand with a pass in it. `FilmHands` says
  what is drawn there; nothing leaves their inventory.
- **Glass between the lens and what it looks at** is taken off that client's screen while the film plays, and put back in `stop` (`HallFilm.clear`).
- **Look for the back of a head in every shot.** The lens was placed by where the subject is; the friend standing between was found only in photographs. Take
  everybody's marks at that tick, and keep each at least 15 degrees off the line to the subject, for two players and for seven.
- **Light behind translucent glass is never seen through it.** Translucent blocks write their depth before our effects are drawn, so `Radiance` and the bolts vanish behind them, and the
  iron door's window was a flat grey square with the whole blast behind it. Where light has to show through, the glass is `cutout`: clear, with a few solid pixels of shine
  (`tools/generate-noon-ironwork.py`, `glass`).
- **A film's beats are written from each other** (`MOVES = SLAMS + 12`), never as bare ticks: `TowerGeometry` was all bare, and moving four lines to the other side of the door
  meant finding every tick after them. Marks, lens, sounds and gestures already ask for the beats by name.
- **A black shot means the camera, or the player it belongs to, is in a wall.**
- **Whoever moves a player past a gate tells the gate** (`Dungeons.rightly`, `NoonTower.rightly`), or it puts them back out.
- **A choice's lines are written when it is picked,** all of them at once; only what is in `then` waits for its own page.
- **A story's Endborn are monsters to the game.** Harmless ones answer `Dungeons.spared`; one the story can't do without must not vanish in Peaceful (`shouldDespawnInPeaceful`).
  So must nobody else it waits for: the Director stood on his steps for one tick there, and the way into Noonday was shut for good. Found only because the previews play in Peaceful.
- **`Run.cleared` waits for the locker in the room after the boss.** To ask whether the boss is beaten, ask how many rooms are open.
- **People freed at a player's feet walk clear before they talk,** or three of them speak from inside each other.

- **Crossing into the new world ends the old one's story.** Everything a lead said after Volume One was reached by falling
  through `StoryLead.later`, so someone in the new world was told to go back and free Claire. A lead is now for one world or the other
  (`StoryLead.beyond`), and so is an objective (`Objectives.listed`: state 3 in the packet is "not this player's").
  Ask `listed` before showing, tracking or counting one.
- **FTB Quests shows one chapter to everybody,** so a quest that would tell the story is written with `invisible: true`: it can't be
  seen until it is done.
- **A map made by `MapItem.create` is lined up with Minecraft's own grid,** which can cut a town down the middle.
  `TownMap` loads its map from a tag with its own centre instead, and calls vanilla's `update` sixteen times, because each call draws a sixteenth.
- **A way through a town comes from its plan, not from the blocks** (`TownWay`): along the sidewalk of the street you are on, up to the
  street both open off, and down to the other. A mob's own path-finding gives up past about thirty blocks and cuts across
  gardens; here it is only asked for six blocks at a time. Held up for a second she goes on to the next; put there (after twelve) is the last resort.
- **A talk that ends as it begins can't be told from one that was left** by the callback alone: `Tour.ended` waits for `talk.over()` and then
  looks at it, and is also how one talk follows another.
- **Someone showing you round strolls.** Lily's tour first went a little under a player's walk, and the user found her too fast: there was
  no time to look at anything. `Tour.PACE` is about half a player's walk (a mob's ground speed goes with the *square* of its speed: .95 is
  3.6 blocks a second, .73 is 2.1). Slower people take longer between two corners, so "stuck" counts from when they last got nearer.
- **`walkTo` gets them all the way there** (`StoryActorEntity`). The game's own path counts the *next block* as there and ends 1.2 to 1.5 blocks short, for
  every mob: Lily stood before each door for twelve seconds, was put in place, and only then spoke. The last step is now walked straight. To stop somebody
  use `halt()`, never `getNavigation().stop()`: that keeps where they were going, and half a second later they walk on.
- **A planned way through a street runs into what stands in it.** Lamps, trees and postboxes are set along the same line as `TownWay`'s: `Tour.ground` gives
  the paving beside them. Whatever else holds her up for a second is passed by: any step but the last will do, and near the last is there.
  `TownWay` starts from the *nearest* street, which from indoors can be through a wall: out of Peter's corner shop she goes by his door first (`Tour.way`).
  `lilyWalksUpToADoorAndTalks` and `lilyLeavesPetersShopByItsDoor` fail if she ever stands or jumps; each walks one leg of one town, so after a change
  here walk every leg, in several towns.
- **Nobody sees chat while they are talked to.** The box hides it, and a line over the hotbar has gone before the box shuts. The gold "team of Evolved
  people" was sent as Lily began to speak, and the photograph hadn't got it. `Team.refuse` now waits for the box to shut; do the same for any line of your own.
- **Let people walk in before asking them.** `Gathering.here` once asked "Are you coming?" of somebody one step outside the door, over the scene
  they were walking into. Whoever is within 48 blocks now has fifteen seconds first.
- **And then leave them be** (Jay, December 28, 2026: "peter calls over radio waaay too often reminding you to continue the story"). It asked again
  every minute, and forgot it had asked whenever somebody looked in, so coming and going brought the next call in fifteen seconds. How long anybody is
  left alone is one question, `Gathering.due` (the server's `newWorld.storyCallMinutes`, ten): every reminder that repeats asks it, Guynorman's
  radio too. Give each place of a scene its own id, or somebody who wouldn't come to the first isn't asked to the second. And a call that says "they're all
  there" asks first whether anybody is (`LastNight`).
- **Nothing plays on a radio people carry unless somebody is calling** (Jay, December 28, 2026: "this awful static happens with it in your inv").
  Whatever goes out over a frequency is heard on every radio tuned to it for about 600 blocks, and Simple Radio plays it some 10 dB louder than it was made. The
  flare's static was one burst every minute or two for each player: with six on Guynorman's channel that was one about every fifteen seconds, from Lily's tour on.
  `SolarFlare.step` leaves the new world's radios alone now. A call's crackle is under a
  second and is played to whoever is being called, not over the frequency (`Radios.call`).
- **Write a scene's lines for one player and for seven.** "They're all waiting for you" is wrong when nobody else fell.
- **A seat's height is the chair's top less where the rider's own hips are** (`Prop.sit`, `getVehicleAttachmentPoint`): actors are not
  players, and Peter sat half a block above his bench. The seat is then a little below its block, so `Prop.taken` looks down there too.
- **A voice with no face** (`Speech.NO_FACE`) shows moving bars where the portrait goes: an empty frame looked like a missing picture.
- **Never take a player's radio without looking in their bags:** `newworld/Burning.radios` goes through a saved stack, box in bag in box.
- **A client knows two heights of the ground only:** `WORLD_SURFACE` and `MOTION_BLOCKING`. Any other heightmap reads as the bottom of the world
  there, and the run out of town was filmed from under it. A roof counts as ground to both, so somebody running through a shelter ran over it:
  `LeavingGeometry.top` looks down through whatever has room to stand under it.
- **People who run along a line drawn beforehand need a way round what a town puts on it** (`reborn/Course`). Everyone climbed over the notice board, and
  Peter, set on "the top of what is there", dropped off a neighbour's roof out of nowhere (Jay, December 25, 2026). `Course.of` follows the ground a step
  at a time from a height that is known, swerves the whole group together, and gives `lane(...)` for each of them; server and film each find the same way.
  Say how far they may go to either side: the lens stands on one of them. Test it on a street with something in it, never on a flat floor.
  **One town is not every town:** it was clear in the town it was filmed in, and in 2 of the other 4 a lamp, a hole or a cliff edge was in the way. Now they
  draw in where it is narrow (`LeavingGeometry.CLOSER`) and look no further than they get before the dark. The full run gets a different town from a run
  of one class alone, so play a town's test in all of them first: a throwaway class that calls it from five batches gets the next town each time.
- **Whoever comes into a scene comes from somewhere the player knows, and is seen coming.** Peter's shop is always `TownPlan.STEPS` from the picture house,
  so he throws his own door open and runs down the street in one shot, before the lens is with the three of them.
- **Awake late, or for ever asleep:** a power kept for a scene needs a day on which it stops waiting (`Holding.NIGHTS`, `LONG`), counted from
  something that has happened. A story that is off, or not for this player, holds nothing.
- **What stirs in the crater hasn't been laid down in them yet** (`Sleepers` waits until they are on their feet): `Sleepers.sign` draws it early and
  marks it as seen, and nobody draws again for whoever has seen theirs.
- **A second player for a test's scene:** `world.addNewPlayer` once, never twice, and let nothing tick them. Several tests in one new world use up its land:
  `FirstTownTestSupport` passes over towns whose ground is already made.
- **To take one of two players out of a scene in a test,** set their health to 0 and back: they are gone to everything that asks `isAlive`, without
  leaving the level.
- **A static import loses to a method of the same name** in the class, whatever its arguments: `BeamArt.blue(...)` hid `BeamGeometry.blue(t)`.
- **Whoever is carried is drawn from the body that carries them** (`entity/client/Carried`), not from their own place. Lily was first moved along by the
  server beside the runner, and the user saw her lag behind: two bodies moved over the network are never on the same tick. Ask the carrier's own drawn
  position, turn and lean for this frame, hang the carried one from it, and pose both sets of arms for it.
- **A yes is for the scene that asked** (`Gathering`): it is good for fifteen seconds, and only while the same scene is still asking. One given late
  carried somebody off to a scene they had never heard of.
- **Something put right "when somebody is near" has to go on being asked.** The console moved the story back while the admin stood
  elsewhere, and the street under the picture house, or the wall of the lab, stayed as it was. `Girders.tick` and `TrackerScene.patch` compare
  what stands there with where the story is, each time it is loaded.
- **A body with no room to stand is put on all fours by the game itself** (`Player.updatePlayerPose`: the swimming pose, wherever lying down fits
  and standing doesn't). Jay saw Redshift crawl off to save Lily (December 23, 2026), and nothing was wrong with the run: the lantern of the barrier
  round the fallen iron hung at the runner's head. When somebody crawls in a film look for the block, not the pose: `cutscene/FilmPerf` prints
  `FILM_PERF_BODY` with whatever is in the way, for everybody in the film. The test is `GirdersGameTests.nobodyGoesToSaveHerOnAllFours`.
- **Two drawings of one place say nothing about each other's extra blocks.** A cell a blueprint leaves alone (`_`) isn't air, so going from the fallen
  drawing back to the standing one left the iron and both lanterns in the street, in the console's showing and, once the story had been taken back,
  in the real scene. Ask `PictureHouse.states`, which counts what only the other drawing has as air. And a showing sets the place as it was
  from its first tick (`Seen.STANDING`): whoever watches it may be past that part of the story.
- **A chunk loaded while another one's creatures are put away takes the server down** (seen once, leaving Noonday: `processUnloads`, "Exception ticking world"): the game is walking
  the very set that the loading changes. `mixin/EntityUnloadMixin` walks a copy, and names whoever did it in the log, once ("were being put away"). If you see that line,
  fix the caller it names: `Entity.remove`, `stopRiding` and `onRemovedFromLevel` must not read blocks where `hasChunkAt` is false.
- **A lens and a person can stand in the same place.** The one who starts after Lily stood where the next shot is taken from, so four shots were the inside of his head, or his back.
  When a mark or a shot moves, check every part's `mark` against every lens on the same ticks (with three people, with four, and with the rest), and look at each photograph for who is hidden.
- **Nobody may be there to be given a thing.** Whatever a scene hands over is owed (`IronDoor.SCARF`) if everybody was dead or gone at that tick.
- **"Start over" keeps what says how things stand in the world** (`RebornData.STANDING`: the tower wrecked, its lamps, the dome's, the
  note on it). With those flags gone, nothing knew there was anything to put back, and a second telling found the iron door shut.
  A new flag that says a real block has been changed goes in that list.
- **`Blueprint.place` never overwrites what can't be broken.** The iron door is unbreakable, so a test that places the tower again
  over an old one keeps the old door: clear those cells first (`NoonGameTests.Story`).
- **Several people through one door need a way each.** Everyone after the fourth ran the same line three ticks apart, and with six or
  more, two were in one place at the doorway. How long each holds back and where across the door they go (`TowerGeometry.GETS_IN`,
  `GETS_OUT`) was found by a search over every tick; `NoonGameTests.nobodyWalksThroughAWall` compares all eleven parts.
  Moving one mark by the door means searching again: a standing place in the way of the others' lanes put four pairs of them inside each other. They line up in
  front of the door, go along the wall inside it, and only then out to where they stand.
- **A mark behind a post is a face behind a post.** The lens along the faces in "NO!" is a block and a half in front of each mark, so
  look at the drawing for anything between the two (`GirdersGeometry.mark`).
- **New messages: raise `VersionMismatch.NETWORK`, cap every string where the message is made,** and run
  `RebornPacketGameTests` and the multiplayer check's `reborn` step. A line one letter over its limit
  disconnects whoever it is sent to, and single-player never shows it.
- **Clean up a test's players and their powers:** a power given in one test stays claimed by that player (`PowerOwnershipSavedData`), and a later test in another
  class can't give it to anybody. `PowerOwnershipTestSupport.release` in the stage's `close`.
- **Photograph a scene in a second world** (`-Pseed=...`). Everything had been filmed in one world, where Noonday happens to lie unturned and the town on
  open ground. The multiplayer check's world had both the other way: Lily's pod stood with its back to the room, because `CryoChamberBlock` had no
  `rotate`, and the lens outside the beam's wall was inside a spruce. `BlockStateFactsGameTests.everyBlockWithAFrontTurnsWithItsBuilding`
  now asks it of every block of ours, and a shot from far off out of doors names several stands and takes the first that sees (`Stand.clear`), once, as the film begins.
- **The check's `reborn` step needs structures** (its init script turns them on for that step alone): a world without them has no first town, and so no story.
- **A nights test says who is due** (`past()`): late in a long run a test world landed long ago, and Tomas, who is owed, comes in place of whoever the test is waiting for.
