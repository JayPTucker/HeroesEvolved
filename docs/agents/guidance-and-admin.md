# Player guidance and operator tools: notes for agents

Player instructions: [player-guidance.md](../player-guidance.md). Start at [AGENTS.md](../../AGENTS.md).
The existing event cancellation rules remain in [village-events.md](village-events.md), “Overloads”.

## Keep every feature discoverable

- Update the relevant `guide.heroesevolved.<topic>.*` text in `en_us.json` when adding or changing player-facing
  behaviour. `gui/screen/GuideScreen` is available through Powers and Journal before awakening. Its topics point
  toward Loadout descriptions, key bindings, journals, JEI/Jade, signs and conversations. Extend its topic/content
  list when needed; do not hide an essential input or prerequisite only in an external Markdown doc.
- `GuideScreen.text` resolves current key bindings when drawing. Include an unbound-key explanation when a feature
  needs one (a tip once read “Hold unbound”). `%2$s` is ability key 1: it was the removed ability wheel's key, and
  the arguments after it keep their numbers.
  Avoid hard-coded default keys in tips and keep the inventory eclipse button as a way in if Powers is unbound.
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
- **Skill Tree and Class are one Build page (December 2026).** The user picked the title screen's square eclipse as
  the page's centre. `PowersScreen.renderBuild` lays out three parts:
  - `renderEclipse` on the left: `SuperGauge.eclipse`/`rim` at up to 90 px, the class corners (Offense top right,
    Defense bottom right, Support bottom left, matching `SuperGauge.corner`), `PowerIcons.emblem` in the top left, and
    the class, Super, meter and rank under it.
  - `renderBranches`: each branch is a horizontal row (a ray out of the eclipse) with its name and "N of M" above. A
    hex's name sits beside it (`nameRoom` is the column step less the hex), never under it. Hex scale comes from the
    band height (0.5 to 1), so a depth-6 tree (Vibe) still fits at GUI scale 3.
  - `detailStrip` along the bottom: icon, name, role pill, facts, a two-line description with the full text on hover,
    and LEARN/CHOOSE/SWITCH/RESPEC.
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
- `tools/guidance-preview.init.gradle` photographs every topic, note, binding edge case and book page; `-Plive`
  checks login sync, rendered receipts and the real Tips button over an integrated server connection.
- `tools/admin-preview.init.gradle` clicks the real console, checks filtering and opens a command template without
  submitting it, at normal and compact GUI scales. Look at every changed screenshot. Run the whole gameplay suite
  after focused tests pass, and keep [player-guidance.md](../player-guidance.md) current.
