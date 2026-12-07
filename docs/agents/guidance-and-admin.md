# Player guidance and operator tools: notes for agents

Player instructions: [player-guidance.md](../player-guidance.md). Start at [AGENTS.md](../../AGENTS.md).
The existing event cancellation rules remain in [village-events.md](village-events.md), “Overloads”.

## Keep every feature discoverable

- Update the relevant `guide.heroesevolved.<topic>.*` text in `en_us.json` when adding or changing player-facing
  behaviour. The Guide is a book now (see below): `gui/screen/GuideScreen` is *Activating Evolution* open in your
  hands. Its chapters point toward Loadout descriptions, key bindings, journals, JEI/Jade, signs and conversations.
  Extend its topic/content list when needed (a new chapter also wants a `.epigraph` line of Chandra's own); do not hide
  an essential input or prerequisite only in an external Markdown doc. Point players at a chapter as
  "Activating Evolution → <chapter>", never "Guide →".
- **The Guide is the book *Activating Evolution* (December 2026, Trello "Mohinder Suresh's Dad's book for the
  guide").** The user asked for Dr. Chandra Suresh's book to replace the menu's Guide tab, found in the bunker
  (several copies, and one Claire left), and for the hero menu not to be in the inventory until a gift has woken.
  - `guidance/EvolutionBookItem` (`activating_evolution`, craftable from a book and an ink sac) opens the screen
    through `client/EvolutionBookClient.open(boolean)`: a static call with a plain argument, so the common item class
    never names a client type. Claire's copy is the same item with custom data `claire` (`EvolutionBookItem.claires()`):
    her inscription draws inside the cover and it never stacks with the others.
  - `story/bunker/EvolutionBooks` keeps the copies on the radios' rule: `stock` tops the Records supply chest
    (`BunkerRadios.chest`) up to `owed(players)` = max(`SEVERAL` 3, sleepers), counted in `BunkerData.books`; `claire`
    leaves hers once (`BunkerData.claireBook`) in the chest beside Pod 14, or on the floor by an older bunker's lectern;
    both run on the bunker's upkeep tick, so worlds built before the book get them too. `veteran` runs at login, once a
    player (`SETTLED` in persistent data): anyone with `BUNKER_AWOKEN` or an awake gift is handed a copy, and everyone
    when the bunker is switched off. `BUNKER_AWOKEN` is set during the waking, never at login, so a new player is never
    mistaken for a veteran. Claire's note comes back whenever slot 13 is empty and no written book is in the chest
    (it used to wait for the whole chest to be empty, which her copy would have stopped for good).
  - `HeroScreen.awakened()` is the one question for "may the hero menu open": the inventory's eclipse button
    (`InventorySkillTreeEvents`, hidden and inactive, re-checked every frame) and the Powers key (`ClientKeyEvents`)
    ask it. `HeroScreen.tabs()` drops Loadout and Build before awakening, so the Journal key's frame shows only Team,
    Journal and Settings. There is no `Tab.GUIDE`.
  - The screen: the left page holds the title, a drawn helix, the contents and the Key bindings/Tips buttons; the right
    page pages the same `lines(...)` the old scrolling page used (first page shorter for the heading and epigraph).
    A topic's lines are `guide.heroesevolved.<topic>.1` to `.20` (`GuideScreen.MAX_LINES`; it was 12 until `world.13`
    went unseen): 1 to 4 always, 5 on only if the key exists, so a topic may skip a number. Give a new subject the next free number rather than taking one another change may use
    (two sessions both wrote `world.6` in December 2026).
    Previews click the real Tips button through `GuideScreen.tipsButton()` and read `at()` for the chapter and page.
    The item icon is drawn by `tools/generate-evolution-book.py`.
- `GuideScreen.text` resolves current key bindings when drawing. Include an unbound-key explanation when a feature
  needs one (a tip once read “Hold unbound”). `%2$s` is ability key 1: it was the removed ability wheel's key, and
  the arguments after it keep their numbers.
  Avoid hard-coded default keys in tips and keep the inventory eclipse button as a way in if Powers is unbound (it
  shows once the gift has woken; before that the book and the Journal key are the ways in).
- Add timely mechanical advice to `guidance/GuidanceData.Hint` and `PlayerGuidance` using existing synced gameplay
  state. Hint IDs are saved bits: append IDs, never reorder/reuse them. `GuidanceData.next` owns priority and repeat
  suppression; `GuidanceService` persists personal preferences and receipts in a copy-on-death attachment.
- **Starting a note and keeping it up are two questions (December 2026).** One readability check (on the ground, out
  of water, unhurt, stamina calm, no menu or scene) chose a note and also drew it, so every jump hid the card and
  landing brought it back (Trello: "Tooltips/hints disappear when jumping and reappear"). `PlayerGuidance.calm` now
  only gates a new note; `PlayerGuidance.shown` (menus, F1, scenes, blackouts, scripted dimensions) gates drawing and
  the note's clock, so a note lasts `NOTE_TICKS` (thirty seconds) of being on screen, drawn as a draining bar along
  its foot (`draw(g, hint, left)`). `GuidanceLivePreview` jumps with a note up and checks it stays and drains.
- A selected note is not yet a read note. `PlayerGuidance.Layers` records it only after drawing; menus, F1 and
  cancelled HUD layers must not consume it. The shared readability check defers notes around combat, narration,
  blackouts, flight and scripted dimensions. Keep the off switch and the quiet interval; story dialogue stays in the dialogue box or speech bubbles, and the Last Day's chat holds only its bold » guiding lines.
- Boss/discovery clues can use `tools/survivor-journals.json`. Regenerate with
  `python tools/generate-survivor-journals.py`; `--check` detects stale loot. The generator adds an independent
  optional roll to ruin/ordinary Odessa supplies, preserving earlier signed story notes. These vanilla Book and
  Quills remain editable and grant no story skill points. Never hand-edit generated journal loot.

- **Key clashes are asked about at the first press (December 2026).** NeoForge clicks every active mapping on a key,
  so a power key that shares Minecraft's or another mod's key fires both (Ability 4's X and the Finisher's C are Minecraft's creative hotbar keys). The user asked
  for a pop-up instead of only a red line in Controls. `input/KeyConflicts` listens to `InputEvent.Key` and
  `MouseButton.Post`; when one of `ModKeyMappings.all()` is pressed in play and `KeyConflicts.rivals` finds another
  mapping that fires with it (same key, overlapping contexts, compatible modifiers; not NeoForge's `same`, which also
  counts a modifier matching a key), it drains both mappings' clicks, releases them and opens `KeyConflictScreen`:
  unbind the others, rebind ours (re-asks if the new key is shared), or keep both. Kept pairs live in the client
  config (`keptKeyClashes`, "ours|other|key", so moving either asks again); Settings has the switch. A new key we
  register must join `ModKeyMappings.all()`. Checked by `tools/keyclash-preview.init.gradle`.

## The hero menu's colours

- **Every page of the hero menu draws from `HeroScreen.theme`, a `gui/MenuTheme` (December 2026).** It is made from
  `PowerUiColors.fill(power)`, the stamina bar's colour, for the power the player holds (dormant too), and
  `MenuTheme.CLASSIC` (the old gold book) with none. `HeroScreen.render` sets the field once a frame; pages read
  `theme.accent()`, `text()`, `muted()`, `dim()`, `line()`, the button and row fills, `wire()` for lit tree lines.
  `EffectsSettingsScreen` (the Settings tab) calls `HeroScreen.theme()` for its panel. Never write a gold or brown
  literal on a menu page again: add a field to `MenuTheme` (and its `CLASSIC` value) instead. Colours with a meaning
  of their own stay fixed: role colours (`roleColor`), `RED`/`GREEN`, team colours, the Journal's lead.
- **Headings are lifted, not raw.** `MenuTheme.readable` lifts the power colour toward white until it reads
  (`READABLE`, 0.62 by eye) on the dark backdrop: Amplification's red would vanish otherwise.
  `MenuThemeGameTests` (`-PtestPackages=gui`) checks every power for this and for text contrast.
- **Hex sprites are neutral and inked.** `hex/learned` and `hex/selected` are grey and white
  (`tools/generate-hex-icons.py`); `PowersScreen.inked` multiplies them by `theme.ink()` with `GuiGraphics.setColor`
  and resets it to white. A coloured sprite would muddy under the tint.
- **Skill names break only between words (December 2026).** The old helper cut a word that was wider than its lane
  ("Jetstrea / m") and the last row's names ran into the Mastery and stamina bars. `PowersScreen.label`/`fit` try
  sizes 0.75 down to 0.6 with whole words, wrap to two lines first and end in "…" only as a last resort; each line has
  a dark backing so a tree line never strikes through it.
- **Skill Tree and Class are one Build page (December 2026).** The user then picked "branches as columns, levels as
  rows" from three mockups (lanes with a side card; columns; rays round the eclipse). `PowersScreen.renderBuild` lays
  out three parts:
  - `renderClassHeader` over the tree: a small `SuperGauge.eclipse`/`rim` square the header's height, the chosen
    Super's name, a bar and `meter()` ("63% · Rank II"), and the classes as buttons in `SkillCatalog.ROLES` order, each
    with its Super's name. A click shows a class in the card, a second click chooses it (as a hex learns); with no
    class yet they blink. The old corner boxes were too small to read once the eclipse shrank.
  - `renderColumns`: a column per branch (name and a learned bar on top, a stem into the root), depth as rows with the
    lowest Level of each row on the left ("Lv 3"), a fork's lanes side by side (`treePlaces`, unchanged), every name
    under its hex (`underHex`). One hex scale everywhere, from the narrowest lane and the row height, leaving
    `labelRoom` plus a 4 px gap: a fork's crossing line runs 3 px over the child, and once struck through a name when
    the label filled the row (Vibe's six rows at GUI scale 3).
  - `detailCard` down the right, the page's full height: icon, name, role pill, kind, facts as label/value rows, the
    whole description through `block` (sizes 1, 0.85, 0.75; cut only at the smallest, with the rest on hover), then
    LEARN or CHOOSE/SWITCH over RESPEC at the foot.
  The Tab key cycles Loadout and Build only. `PowersScreen.select(id)` opens Build on that node, so every old "open
  the Class page" link lands there.
- **Tree badges keep fixed colours.** The capstone ✦ is always gold (top right of the hex) and the signature ★
  violet (top left), never `theme.accent()`: in a blue theme a blue ✦ read as a second kind of star. Hovering a hex
  (`PowersScreen.badged`) and its card both spell out what each badge means; the Guide's growth page names both.
- **Photographs:** `tools/skill-ui-preview.init.gradle` ends with `theme-<power>-<page>.png` for ten powers and the
  power-less gold book (`SkillUiPreview.THEMED`); check a white power (Flight) and a dark one (Amplification). Pages
  ending in `3` are shot at GUI scale 3, `noclass` before a class is chosen, `full` with a full Super meter.
- **The Super note** (`Hint.SUPER`, id 10) is the class note: it appears as soon as the loadout is known after
  awakening and comes **before** the skills note in `GuidanceData.next`, because no skill can be learned until a
  class is chosen (the id stays 10; only the order changed). The Guide's controls page lists the Super key after keys
  1 to 8 (`super_key`). `GuideScreen.text` passes the Super key as `%13$s`.
- **Locked is a mystery (December 2026).** The user wants what a player hasn't unlocked kept secret until it is
  earned. Every surface that shows a locked core ability, gift, Super, skill or class draws `AbilityIcons.locked`
  (the padlock, `gui/sprites/padlock.png` from `tools/generate-hex-icons.py`) instead of its glyph, "???" for its name,
  no role, cost, cooldown, rank, description or ★/✦ badge, and says only what opens it ("Unlocks at Power Level N",
  "Needs a class"). Loadout's rows, card and key chips read `Ability.unlocked`, which is the server's
  `LoadoutPayload.Entry.unlocked()` (the tier rule in `PlayerPowerSyncService.entry`); Build reads
  `PowersScreen.revealed` (learned, or awake and `opens` its Level, and for a non-innate skill `classChosen`), and
  `PowersScreen.lockedCard` is the card. `opens` is now the screen's one Level check (`canLearn`, the class buttons,
  `blocker` use it). The server still sends locked entries' names and numbers (the HUD and Loadout need the entry);
  only drawing hides them. Two server pieces keep the secret too: `AbilityUseService`'s refusal says "This move unlocks
  at Level N", never the name (`PowerFeedbackGameTests`), and `SkillTreeService.bind` refuses a locked core move or
  gift (`isUnlockedAt`, `ProgressionReworkGameTests.aLockedCoreMoveCannotBePutOnAKeyUntilItsLevel`); keys 1 to 5 still
  start on the five core moves. A new page or tooltip that shows an ability must ask the same questions, never its
  own. Photographed by `tools/locked-preview.init.gradle`.
- **No ability wheel (December 2026).** The user removed it once the Key clash pop-up made binding keys painless:
  every move is cast from keys 1 to 8 or the Super key, and a newly learned active skill goes on the first empty key
  (`SkillTreeService.purchase`). Old saves' "wheel" field is ignored by the codec. Don't add a cast-by-pick screen
  back without asking; `ActionInputPayload` key 0 still casts by action key for inputs of their own (Flame Flight's
  double jump).

## Keep operator tools current

- `admin/AdminCommands` walks the server's registered Brigadier trees on refresh, including separately registered
  branches such as Mimicry. The Commands tab must not maintain a second hand-written list of command strings.
  Register new debug commands under `/heroesevolved`; add any genuinely new root to `AdminCommands.ROOTS` and test it.
  The browser filters by the operator's permissions and opens a template in vanilla chat. It does not execute on
  selection. Commands run as the operator, at their position; the sidebar player is not an implicit target.
- Use `AdminEvents` for an event's variants, scope, status and start/cancel lifecycle. Commands complement the
  structured menu. A new event must appear in both, and cancellation includes pending starts and saved resume queues.
  `AdminService` owns player operations and rechecks operator permission on every request. Append payload action
  enum entries, keep client/server payload versions in step, and return fresh state and useful feedback.
- **Server settings an operator changes in game are a settings row, not a new payload.** The "Time field settings"
  row (`AdminEvents.SETTINGS`, `time/TimeFieldSettings`) is an `EventEntry` whose buttons are built from the current
  values ("Fields: 128 > 160"), whose start changes one setting and whose cancel resets the defaults. `AdminScreen`
  draws such a row as CHANGED FROM DEFAULTS / DEFAULTS with a "Reset to defaults" button, and "Cancel all events"
  skips it (`AdminEvents.setting`), or cleaning up events would quietly reset the server's choices. Write the value
  with `ConfigValue.set` then `save()` (so it outlasts a restart), and give the same setters a command. A game test
  that changes a server-wide setting changes it and puts it back in the same tick (`TimeFieldSettingsGameTests`),
  since other tests run beside it, and turns the file write off (`TimeFieldSettings.writes`): NeoForge reloads a
  saved config file a moment later, and that reload once put 128 blocks back over the test server's 50 and failed a
  neighbouring time test.
- Guidance itself has “Replay tips” and “Give civilian journal” under Debug. Journal delivery reads the actual
  loot table, so editing its content needs no duplicate admin catalogue. Resetting another player's history is an
  operator action, never a normal player's client preference request.

## Verification

- `tools/structure-gametest.init.gradle -PtestPackages=guidance` checks hints, persistence and actual journal loot.
- `tools/admin-gametest.init.gradle` checks operator protections, the command catalogue and admin actions.
- `tools/guidance-preview.init.gradle` photographs every chapter of *Activating Evolution*, Claire's copy, a page
  turn into the next chapter, every note, binding edge case and journal page; `-Plive` checks login sync, rendered
  receipts and the real Tips button over an integrated server connection, then the copies in the supply chest, using
  Claire's copy, and the eclipse button and Powers key before and after awakening.
- `-PtestPackages=guidance` also runs `EvolutionBookGameTests` (copies owed and stocked, Claire's copy once beside her
  note, veterans handed one, the recipe).
- `tools/admin-preview.init.gradle` clicks the real console, checks filtering and opens a command template without
  submitting it, at normal and compact GUI scales. Look at every changed screenshot. Run the whole gameplay suite
  after focused tests pass, and keep [player-guidance.md](../player-guidance.md) current.
