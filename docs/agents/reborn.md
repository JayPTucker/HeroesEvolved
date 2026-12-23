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
| The console's row and commands | `reborn/RebornAdmin` |
| Tests | `reborn/RebornGameTests`; helpers `town/FirstTownTestSupport`, `story/claire/ClaireTestSupport` |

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
