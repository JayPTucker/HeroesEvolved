# Volume Two, Chapter One, "Reborn": notes for agents

The plan is [volume-two-chapter-one.md](../volume-two-chapter-one.md): the story, every scene's words, what was decided and
what is marked New. It is built in its build order, one step at a time; this file says how what is built works. The town itself
is in [new-world.md](new-world.md#the-first-town).

| Built | Where |
| --- | --- |
| The story's record: which beat, who it waits for, what each player did | `reborn/Reborn` (ask it, never `RebornData`), `Beat`, `Deed`, `RebornData` |
| What to do next, in the Journal and on the tracker | `Beat.lead`, `Beat.track`, sent by `RebornLeadPayload` to `client/reborn/RebornClient` |
| The chapter's objectives | `journal/Objectives` (`Part.REBORN`, `listed`), done by a `Deed` |
| The town's rumours of the tall ones | `town/TownTalk` (`TALL_TALES`, `TALL_CHILD`, `TALL_POLICE`) |
| Lily's map of the town (the tour's reward) | `reborn/TownMap` |
| Getting everybody to a scene | `reborn/Gathering` (`here`, `round`, `put`) |
| Guynorman's kitchen table, his radios | `reborn/KitchenTable`, `reborn/Radios` (096.30: the radio mod wants three figures and two, and clears any other as it is carried; `Radios.call` is how he talks to them from here on), `turning/Neighbour` |
| Lily, and her tour | `reborn/Lily`, `reborn/Tour`; the way through any town on foot is `town/TownWay` |
| Old Peter: the scene, where he is, what he sells | `reborn/PeterScene`, `reborn/OldPeter`, `reborn/PeterShop` |
| Theresa, in a town of her own | `turning/Theresa` |
| Things put out for a scene, and somewhere to sit | `reborn/Prop` (`lay`, `sit`): never saved |
| Their skins; their sounds; the photograph | `tools/generate-companion-skins.py`, `tools/generate-reborn-audio.py`, `tools/generate-drawings.py` |
| The console's row and commands | `reborn/RebornAdmin` |
| Tests | `reborn/RebornGameTests`, `reborn/RebornSceneGameTests`, `town/TownWayGameTests`; helpers `town/FirstTownTestSupport`, `story/claire/ClaireTestSupport`, `story/companion/PeterTestSupport`, `story/dialogue/DialogueTestSupport` |
| Photographs | `first-town-preview.init.gradle`, `-Ponly=story` and `-Ponly=people` (plays the first day through, `reborn/RebornStage`) |

## How the story moves

- **One story for a whole world.** `Beat` is the order of it. A scene asks `Reborn.at(server, Beat.X)` before it may start, and ends
  by calling `Reborn.go(server, Beat.Y)`, which never goes back and never happens twice. `Reborn.from(server, beat)` asks whether
  it has got that far. Only the console goes backwards (`set`).
- **It runs only in a world with a first town** (`Reborn.on`). Everybody else who crossed gets a lead of their own
  (`elsewhere`), so no step may assume the town: ask `on`, or `at`, first.
- **`Beat.BUILT` is the last beat anyone can play.** Move it on in the same change that makes the next beat's scene. Past
  it the Journal falls back to what can be done, because a lead nobody can follow is worse than none. `Deed.built` does the same for an objective: nothing lists one that nothing gives.
- **Who it waits for** is `Reborn.cast`: everyone who crossed within two hours of the first, and anyone who helped open the
  End's portal and is still to come. Newcomers and those who came late are never waited for. It is worked out fresh
  until the kitchen table, where `settle` fixes it. A scene that needs everybody asks `Reborn.missing(server)` (their names, for
  the line that says who) and starts when it is empty; an admin can take someone off for good.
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
- **Told again from the start:** `talk.again` says whether it still can be, and the scene's end asks `talk.abandoned()` before it counts.
- **Peter is only old in a world whose Peter crossed** (`OldPeter.here`). Anything about him asks that first; without him the shop has a
  keeper of `town/Shops` and the tour says one line at its door and goes on.
- **Nobody speaks of powers in front of Lily or her father.** `RebornSceneGameTests` reads every line and where she is as it is said.

## Rules for its words

- A beat's `lead` is one instruction and at most 260 characters: it goes beside what the Journal says of a missing power, and
  the packet holds 512 between them. `track` is at most 60.
- **Nobody may name what is coming to the sun, Sylar, or the Endborn** until the story has. Townspeople say "the tall ones".
  `RebornGameTests.everyBeatSaysWhatToDoNextAndNothingGivesTheSunAway` reads every line.
- Nobody in the town has met one, nobody links them to the players, and every rumour carries a clue: that water keeps them off, that they
  step through walls, that people who go looking are the ones who turn up as them, or the Halcyon Drift.
- The town only talks of them once Lily has (`Reborn.rumours`); in a world without the story they always do.

## Reusable patterns

- **Crossing into the new world ends the old one's story.** Everything the Journal said after Volume One was reached by falling
  through `StoryLead.later`, so someone in the new world was told to go back and free Claire. A lead is now for one world or the other
  (`StoryLead.beyond`), and so is an objective (`Objectives.listed`: state 3 in the packet is "not this player's").
  Ask `listed` before showing, tracking or counting one.
- **FTB Quests shows one chapter to everybody,** so a quest that would tell the story is written with `invisible: true`: it can't be
  seen until it is done.
- **A map made by `MapItem.create` is lined up with Minecraft's own grid,** which can cut a town down the middle.
  `TownMap` loads its map from a tag with its own centre instead, and calls vanilla's `update` sixteen times, because each call draws a sixteenth.
- **A way through a town comes from its plan, not from the blocks** (`TownWay`): along the sidewalk of the street you are on, up to the
  street both open off, and down to the other. A mob's own path-finding gives up past about thirty blocks and cuts across
  gardens; here it is only asked for six blocks at a time, and somebody held up for twelve seconds is put on the next of them.
- **A talk that ends as it begins can't be told from one that was left** by the callback alone: `Tour.ended` waits for `talk.over()` and then
  looks at it, and is also how one talk follows another.
- **Someone showing you round strolls.** Lily's tour first went a little under a player's walk, and the user found her too fast: there was
  no time to look at anything. `Tour.PACE` is about half a player's walk (a mob's ground speed goes with the *square* of its speed: .95 is
  3.6 blocks a second, .73 is 2.1). Slower people take longer between two corners, so "stuck" counts from when they last got nearer.
- **Let people walk in before asking them.** `Gathering.here` once asked "Are you coming?" of somebody one step outside the door, over the scene
  they were walking into. Whoever is within 48 blocks now has fifteen seconds first.
- **Write a scene's lines for one player and for seven.** "They're all waiting for you" is wrong when nobody else fell.
- **A seat's height is the chair's top less where the rider's own hips are** (`Prop.sit`, `getVehicleAttachmentPoint`): actors are not
  players, and Peter sat half a block above his bench. The seat is then a little below its block, so `Prop.taken` looks down there too.
- **A voice with no face** (`Speech.NO_FACE`) shows moving bars where the portrait goes: an empty frame looked like a missing picture.
- **Never take a player's radio without looking in their bags:** `newworld/Burning.radios` goes through a saved stack, box in bag in box.
