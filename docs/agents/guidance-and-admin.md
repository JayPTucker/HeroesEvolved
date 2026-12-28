# Player guidance and operator tools: notes for agents

Player instructions: [player-guidance.md](../player-guidance.md). Start at [AGENTS.md](../../AGENTS.md).
The existing event cancellation rules remain in [village-events.md](village-events.md), “Overloads”.

## Keep every feature discoverable

- **Once-per-player marks use `data/LifelongFlags`, never the top of `getPersistentData()`.** Only its
  `PlayerPersisted` part survives a death or the End's return (`ServerPlayer.restoreFrom`). The "already handed
  Activating Evolution" mark lived at the top, so every death meant another copy at the next login (December 2026).
  Claire's and Guynorman's notes and the Last Day's "slept" mark had the same flaw. `LifelongFlags` still reads the
  old spot, and `EvolutionBookGameTests.dyingDoesNotHandOutAnotherCopy` checks a death with `restoreFrom`.
  A mark meant to last one life only (a hover, a held song) can stay where it was.
- **Text never types out a number the server can change** (December 2026, a tester: Between Seconds' card said 128
  blocks on a server set to 32). A description, Guide entry, tooltip or skill node that names a configured number
  (`HeroesEvolvedConfig`) or a held power's stamina a second (the balance table times `staminaCostScale`) takes it as a
  translation argument: `%s`, or `%15$s` onward in a Guide entry (after `GuideScreen.text`'s 14 key names; `%14$s` is the Movement key). The value is
  a `value("<config key>", ...)` in `ability/ConfiguredText`, worked out on the server exactly as the game uses it,
  and listed under the text's key in its `fill(...)` lines; the server sends them all (`ConfiguredTextPayload`) at
  login, on a config file reload and when the console's time-field or mob-scaling settings change, because COMMON is
  not synced. Render the text through `ConfiguredText.translatable(key, leading...)` (cards, `GuideScreen.text`, the
  Shanti cure's tooltip do); a skill node's `description()` fills itself. JEI builds its info pages once while joining,
  before the server's numbers arrive, so a JEI page names no configured number (it points to the tooltip or the
  Guide). `tools/configured-text.py --check` (in `checks.py` and CI) finds such numbers from each option's name and
  default, and checks each filled text's placeholder count; a number that only looks like an option goes in its
  `ALLOWED` with the reason. `ConfiguredTextGameTests` sets the radius to 32 and reads 32. Numbers that are constants
  in code stay typed out; an action's own cost and cooldown belong to the card's header (live from `LoadoutPayload`),
  not its description.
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
    went unseen): line 1 always, every later one only if the key exists, so a topic may skip any number (it was 1 to 4
    always until the later world's pages left on December 19, 2026, leaving gaps in start and gear). Give a new subject the next free number rather than taking one another change may use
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
- `Hint.TOGETHER` (id 20) comes up when an ally within 24 blocks has another of the five powers in `newpower/Together.POWERS`.
  It says how to try a reaction and names none; `Together.found` names each in chat the first time it happens.
- A selected note is not yet a read note. `PlayerGuidance.Layers` records it only after drawing; menus, F1 and
  cancelled HUD layers must not consume it. The shared readability check defers notes around combat, narration,
  blackouts, flight and scripted dimensions. Keep the off switch and the quiet interval; story dialogue stays in the dialogue box or speech bubbles, and the Last Day's chat holds only its bold » guiding lines.
- Boss/discovery clues can use `tools/survivor-journals.json`. Regenerate with
  `python tools/generate-survivor-journals.py`; `--check` detects stale loot. The generator adds an independent
  optional roll to ruin/ordinary Odessa supplies, preserving earlier signed story notes. These vanilla Book and
  Quills remain editable and grant no story skill points. Never hand-edit generated journal loot.

- **Key clashes are asked about at the first press (December 2026).** NeoForge clicks every active mapping on a key,
  so a power key that shares Minecraft's or another mod's key fires both (Ability 4's X and the Combo key's C are Minecraft's creative hotbar keys). The user asked
  for a pop-up instead of only a red line in Controls. `input/KeyConflicts` listens to `InputEvent.Key` and
  `MouseButton.Post`; when one of `ModKeyMappings.all()` is pressed in play and `KeyConflicts.rivals` finds another
  mapping that fires with it (same key, overlapping contexts, compatible modifiers; not NeoForge's `same`, which also
  counts a modifier matching a key), it drains both mappings' clicks, releases them and opens `KeyConflictScreen`:
  unbind the others, rebind ours (re-asks if the new key is shared), or keep both. Kept pairs live in the client
  config (`keptKeyClashes`, "ours|other|key", so moving either asks again); Settings has the switch. A new key we
  register must join `ModKeyMappings.all()`. Checked by `tools/keyclash-preview.init.gradle`.
- **The book is from the past, and its future is Isaac's paintings** (the user, December 19, 2026). Chandra Suresh
  wrote *Activating Evolution* before the explosion on the Last Day (*"How would he have any logical way to know about
  any of that? This is someone who wrote the book before the initial explosion"*), and his only window on anything after
  it is Isaac Mendez's paintings of the future (*"how would the writer from the past know anything about any of this
  besides from seeing Isaac Mendez's paintings of the future"*). So nothing in the book comes from anyone telling him
  about later days: no survivors' accounts, no letters, no "the stories say" (both were tried and refused the same day).
  **The End portal**, **The Hungry Cage**, **Beyond the Eyes** and **The Last Light** are canvases he saw in Isaac's
  loft, each a painted moment (two people on the ring's edge pouring their gifts in; a crystal in a cradle of bone
  smashed; a blow landing on marks nobody stands on; three pale faces at every fighter's shoulder), with his own guess
  at what it means. A painting shows a moment, never a rule, a number or an answer. The sun's page (`world.21`) is his
  research (the storm of 1859) and two canvases Isaac began beside his black sun, with no cause. Tie a painted page to
  a painting players can meet where one fits (*The Black Sun* in his studio, the explosion, the sleeper, the foretold
  canvases in `foretold/`, [isaacs-paintings.md](../isaacs-paintings.md)); a canvas that exists only in the book is
  one he saw in the loft, and the book never promises it can be found. What he knew from his own research before that
  night (his accounts of gifted people in *The Gifts*) stays as research, and must not hint at what becomes of anyone.
  The way back, Peter and Claire are not in it at all (a myth of the sword and Peter and Claire as names on his list
  were tried and taken out). Exact steps go where the game speaks for itself: the portal's own messages
  (`portal.heroesevolved.*`) and JEI, the fight's marks, glints and chat lines, the sword's tooltip, JEI page and
  `wayback.heroesevolved.*` lines, the Journal's lead (`StoryLead`), the past fight's `sylar.city.*` warnings (lifting
  a friend who kneels), `peter_go_self` (touch Peter), `not_without_peter` (the sword, before he is fetched), the fading ink's lines, and a grey
  `talk_hint` under each companion's landing (`PeterHome.arrive`, `ClaireHome`). The per-power boss lines the book
  once printed under the Wither and Dragon chapters (`GuideScreen`, from `BossLocks`) were taken out for this. When
  you add a story how-to, put it there, never in the book; a line in Chandra's own voice must be something he could
  know before that night or have seen in a painting.
- **Nothing in the book may make its writer seem to know the world after the explosion** (the user, December 19, 2026:
  *"If it makes it seem like the current writer knows the future, remove it."*). That took out far more than the story:
  the bunker (`start.2`), the Eclipse and the Formula as ways to a gift (`start.3`), the named bosses and their rules
  (`growth.14`, `growth.15`, the lists in `growth.4`, `.9`, `.11`, `combat.3`, `.9`), village meltdowns (`combat.10`),
  all of Following leads but the Journal, the marks powers leave (`world.2`, once `watched.11`), the sky and the sun,
  the whole of **Being watched** (gone from `TOPICS`), and Gear's machines, Nullifier, Formula, Shanti strain, necklace,
  cuffs, Eclipse armour and Helixite (Gear keeps JEI, suits, coats and conjured armour). What stays: the gifts, growth,
  fighting, teams, controls, the UI and Isaac's canvases. The later world is taught where it happens instead: an
  audit that day found nearly every input already in chat, HUD, tooltips, JEI and the Journal, and the gaps were
  filled there (`hint.distress` names the flare's colours and has no chapter, so `Hint.topic` is null and the note's
  footer is `more_off`; `Canvass.knock`'s first line says how to answer; `FieldTech.start` narrates how to stop a
  pylon; `Mercy`'s falter line names the crimson cut line; `CompanyAttention.changed`'s NOTICED line says quiet days
  close the file; `jei.heroesevolved.info.eclipsed_helixite`). Still untaught: a renegade ward's speed against powers,
  carrying a villager to a town or a wanderer, the mayor's three-day glow, the AFK rule, and bosses' armour-piercing
  share and blows that grow with your hearts. Their `ConfiguredText` values went with their pages.

## The Gifts and the Objectives (Trello #295)

The user wanted the book to cover every power "showing the ability set's full potential" in Chandra's voice, as a
scientist who doesn't know everything, and found players never noticed the Journal, so it gained Objectives with
rewards, a toast and a tracker, mirrored in FTB Quests when that is installed.

- **The book has two parts in one chapter list.** `GuideScreen.chapters()` is the Field Notes' `TOPICS`, then
  `power:<path>` for every power with a tree, sorted by its shown name; turning, the arrows and `topic(id)` all walk
  that list, and the contents page's two tabs only choose which part is listed (`part`). A gift's prose is
  `guide.heroesevolved.power.<path>.epigraph` and `.1` to `.N` (all optional; a power with none says its notes aren't
  written). Chapter numerals are worked out (`numeral`), never a fixed array: the old 14-entry array was one chapter
  from running out.
- **A catalogue from data, prose by hand.** Under the prose, `GuideScreen.catalogue` lists the core actions (with
  `PowerLevels.levelForTier`), conjured gifts, each branch and the node it ends in, Signatures, the three class
  Supers and the combos from `PowerCombos.all()`. Never type those lists into the lang file: they go stale with the
  next rename. The prose (written December 2026 from each power's player doc) names no keys and no numbers at all, so
  rebinding or a server's config never makes it wrong; keep it that way when you rewrite one.
- **Objectives ask the game's own questions** (`journal/Objectives`): advancements, `PlayerProgressionService`,
  `SuperMeter.chosen`/`casts`, `HeroTeams.teamOf`, `StoryDiscoveries`, `LastSignalService.phase`, `SylarData.wins`.
  The server asks them every 40 ticks (and at login); each check runs in its own try/catch. An objective with no such
  question has `check == null` and is reported by its system (`Objectives.complete` in `PowerCombos.land` and
  `VillageThanks.pay`). Ids are kept forever: saves, the hidden advancement's criteria and the FTB chapter use them.
- **Done is kept apart from the power.** `ModDataAttachments.OBJECTIVES` (copied on death) is not part of
  `PowerWipe`, so losing a power never takes back an objective it earned.
- **Pay once, from one place.** `Objectives.claim` is the only payer, used by the Journal's button
  (`ObjectiveActionPayload`), the console and the FTB chapter's command reward
  (`/heroesevolved objectives claim {p} <id>`). A second claim says so and pays nothing.
- **Several at once, one toast.** `mark` sends one toast id, or `*N` for several, so a returning player whose old
  progress completes six objectives at login sees one toast, not six.
- **The tracker stays out of the way:** no screen, no F1/F3, not in a great fight (`ClientBossLives.fighting`).
  `tracked` is `""` (follow the next open one), `"-"` (hidden) or an id, which falls back to following when done.
- **An objective belongs to a world.** `Objectives.listed(player, o)` is the one question for showing, tracking or counting it; Volume
  Two's come from the story's own record ([reborn.md](reborn.md)). The list's length differs from player to player, so never print
  `ALL.size()` to one. It also hides what a player's power can never do (`PowerCombos.any`), and `Objective.hint(power)`
  words a hint for the new powers where the old one names keys or gifts they don't have.
- **When an episode is retired, look for what waited on it.** The Last Day lost its avenue, and the advancement
  `story/six_fifteen` was never granted again; but the first objective of all still asked for it, so nobody could finish it and the
  tracker stood on it for good (December 28, 2026). Point the objective at what the story does now, and give an advancement
  nobody can earn `"hidden": true` (those who have it keep it). To look: every id in `data/heroesevolved/advancement` whose
  only trigger is `minecraft:impossible` has to be named in some Java that still runs.
- **A tip for someone without a power** goes in `GuidanceData.Hint.HERE`: every other tip waits for a power, and whoever has just
  crossed has none.
- **`JournalScreen.openAt` counts from the Objectives**, which became chapter 0; previews that open a chapter by
  number moved by one.

## The hero menu's colours

- **Every page of the hero menu draws from `HeroScreen.theme`, a `gui/MenuTheme` (December 2026).** It is made from
  `PowerUiColors.fill(power)`, the stamina bar's colour, for the player's awake power, and
  `MenuTheme.CLASSIC` (the old gold book) with none or a dormant one: the Journal opens before awakening, and its
  header and colours once named the dormant gift (fixed 2026-12-16), so a dormant power is never shown in the frame. `HeroScreen.render` sets the field once a frame; pages read
  `theme.accent()`, `text()`, `muted()`, `dim()`, `line()`, the button and row fills, `wire()` for lit tree lines.
  `EffectsSettingsScreen` (the Settings tab) calls `HeroScreen.theme()` for its panel. Never write a gold or brown
  literal on a menu page again: add a field to `MenuTheme` (and its `CLASSIC` value) instead. Colours with a meaning
  of their own stay fixed: role colours (`roleColor`), `RED`/`GREEN`, team colours, the Journal's lead.
- **Headings are lifted, not raw.** `MenuTheme.readable` lifts the power colour toward white until it reads
  (`READABLE`, 0.62 by eye) on the dark backdrop: Amplification's red would vanish otherwise.
  `MenuThemeGameTests` (`py -3 tools/test.py gui`) checks every power for this and for text contrast.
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
    Super's name, a bar and `meter()` ("63% · Level II"; ??? and "Unlocks at Power Level 15" before the Super opens), and the classes as buttons in `SkillCatalog.ROLES` order, each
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
- **The Movement note** (`Hint.MOVEMENT`, id 11, December 2026): dodges, Flight's Barrel Roll and its backflip moved
  from triple and double taps to the Movement key (Left Alt, `ModKeyMappings.MOVEMENT`, passed as `%14$s`) held with a
  direction. Its own note (`Context.mover`: a fighting style or Flight) comes after the style note, so it reaches
  flyers, who never get that one, and players who read the style note when it still said triple-tap. When a control
  changes for players who already read its note, add a new note like this one rather than only rewording the old.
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
- **A refusal is one short line: about 60 characters at most.** `PowerFeedback.explain` and `reject` show it on the
  action bar, which never wraps; the way back's "powers rest" line ran 95 characters and spilled off both edges of the
  screen (seen only in a photograph). Put the how-to in chat, where lines wrap, and keep the action bar to what
  happened and the one thing to do.
- **No ability wheel (December 2026).** The user removed it once the Key clash pop-up made binding keys painless:
  every move is cast from keys 1 to 8 or the Super key, and a newly learned active skill goes on the first empty key
  (`SkillTreeService.purchase`). Old saves' "wheel" field is ignored by the codec. Don't add a cast-by-pick screen
  back without asking; `ActionInputPayload` key 0 still casts by action key for inputs of their own (Flame Flight's
  double jump).

## Keep operator tools current

- **`admin/AdminLayout` is the one list of where everything is** (December 23, 2026: the user's *"we need a redone admin menu.
  Organized better for 1.0 and 2.0. All story events, cutscenes, etc in order"*). The screen draws from it, the search reads it
  and `AdminLayoutGameTests` fails for a row, a row's button or a `Cutscene` that has no place, so build the thing, run
  `py -3 tools/test.py admin` and put it where the message says:
  - **A new row** (`AdminEvents`): a `Place` in the group of the page it belongs to, for each world it works in. `row(id, row)` shows
    all of it; `named` calls it something shorter (the list has room for about 26 letters); `some` puts only some of its buttons
    there; `just` does too, with words of its own because the row's are about other buttons (such a place has no way to stop it).
  - **A new cutscene:** `film(Cutscene.X)` on the line of the story it plays at. Show and On / Off draw themselves.
  - **A new step of the story:** a `Line`, and in `AdminStory` its mark (`done` and `now`) and what **Go to here** changes. The
    question and the deed are **one list of changes** there: what is asked is what is done. Then the way there, below.
  - **The way there** (`admin/AdminJump`, December 23, 2026: the user's *"I can fast forward or rewind myself to any part of the
    story to test it out"*): each line has `Stop`s (`begins` and `stop` in `AdminLayout`), and `old` or `fresh` in `AdminJump`
    has the steps to each. A step is a question asked every half second until it is so (`until`, `comes`, `stand`), with a
    time after which the jump ends and **says why**. Never wait by a count of ticks for something that can be asked, never
    write a second copy of a scene: call what the row's own button calls, and put where the new world's scenes begin in
    `reborn/Stages`. A test fails for a stop with no way of its own. **Every new scene, phase or film of the story gets a
    stop in the same change.** The record alone (`Only change the story`) refuses while anything runs; a jump calls it off.
    What went wrong here: a dead player can't be moved, healed or asked, so whoever is dead is respawned first, at any step
    (`rise`: `PlayerList.respawn`, then `connection.player`, or the connection goes on moving the body that died); a fight in the
    End that is reset **begins again at the next tick** while anybody able stands on the island, so they are taken off it in
    the same tick; and a moment of a scene is only reached once people stand where it is seen (`PrologueService.showMoment`).
    Stand people with `NewWorld.round` (room to stand, and what they came for in sight): "by the marker" put them facing a wall
    at two stops and inside each other at the ship's door. Somebody who only comes out for a player nearby (Lily) needs them
    at her door, not across the square: one player happened to be near enough, four weren't, so **try a stop with four**.
    What a scene has used up must be put back, not only its record: the black hole eats the End's island for good, so a jump
    to the End after somebody has seen the ending arrived over nothing. `endgame/hole/EndIsland` works its ground out anew
    with the world's own generator off the server's thread, and lays it only where there is air. And a scene that is **still
    taking people** has to be reset, not only let go of: the hole takes whoever it has drawn wherever they are put
    (`BlackHole.pulling`).
    **What people hold is used up too:** the last cut leaves Hiro's sword in shards, so a second look at it had nobody to run
    him through and nothing broke (the log said `Sylar's last cut: nobody rushes in with nothing`, and the jump still passed).
    `AdminJump.sword` puts it back, and the preview now fails unless the sword is broken after `reveal:cut`. Ask that the scene
    **did what it is for**, not only that somebody arrived.
    The **game's own record** has to agree as well as ours: an End the story called won, in a world whose Dragon nobody had
    killed, woke one for the next to arrive (`AdminStory.noDragon`). And **what is asleep in unloaded ground is not gone**:
    a Dragon whose fight was called off is saved with its chunk, `getDragons()` doesn't list it, and it flew over Sylar's
    last cut minutes later. `AdminStory.dismiss` writes its id down (`EndData.dismissed`) and it is refused as it is read back.
    **A film can be begun late:** its screens work out where it is from the tick they are told it began on, so the server puts the
    place as that moment leaves it and tells them an earlier tick (`IronDoor.late`, for the breach in the sky). They play every
    sound they are behind with at once, so only do it past a cut to silence. In a new world that tick is
    below zero, which the player of films took for no film at all: every stop "passed" and only the photographs showed it.
    **A film can be switched off,** and then it is over
    in the tick it begins: ask whether it plays **or has** (`Stages.cold`, `Stages.door`), or the jump waits for it in vain.
    **Break off what plays even when the story's record doesn't move** (`Stages.still`, in `callOff`): two places of one beat are
    a jump apart, so nothing told the first one's film to stop. It went on over the second place, and the second film's step took
    it for its own. **Once is not enough:** a scene that begins by itself when they are all in its place begins again before they are
    moved out of it, so nothing of the chapter begins until a jump has stood them somewhere (`AdminJump.leaving`, asked in
    `Gathering.here`, which every such scene goes through: a new one has to as well), and nothing moves a set for whoever is still
    in it (`DeepHall.tick`: the iron opened again behind them). **Whoever the scene before brought** isn't there after a jump
    (Peter and Lily in the street: `Stages.leave`). And **put a set back as its scene begins**, not only in a once-a-second look
    that leaves playing scenes alone (`IronDoor.play`). So try places **of one line, one straight after another, in both directions**.
    **A stop that needs something of the player** (armor that runs on power) is refused before anything changes, and says so in
    the box first (`AdminJump.charge`); and what a scene takes from them is given back by the jump, or it can't be gone back to
    (`EndBattle.recharge`). Look at every stop's photograph for **whether they can see it**: he stood 30 blocks off for that one.
    Try a stop in a **brand new world**, not only after the one before it, and let the scene run on from there by itself
    (`goeson` in the preview's `-Pjumps`, `ends` for the last film of Chapter One; `eaten` has the hole eat the End first).
  - **A button that can't be undone:** its warning in `AdminLayout.warning`. That alone makes it red and makes it ask.
  - **How a row is stopped:** its name in `AdminLayout.CANCELS`, unless "Cancel event" says it. "" where one of its own buttons does
    the same. The first photographs had "Cancel event" on objectives (it forgets every one) and on fourteen more where it wasn't one.
  - **About one player:** `ONE_PLAYER`. With somebody selected who is offline, those rows' cancels used to fall on everyone
    online (every player's objectives forgotten); now the server refuses.
  - **Its words:** write a row's scope and status with " / cancel: everyone" and "Cancel sends everyone home". Where its button
    has a name of its own, `AdminLayout.says` puts that name in (a button called "Call him off" under a text that said
    "Cancel" sent the reader looking for a Cancel); a test fails for a "cancel" it can't replace.
- `AdminLayout` holds no client class (the server reads it for `AdminStory`). The rows' titles and buttons come from the server,
  so the search takes them as `Rows`.
- **What is drawn in front of the menu is moved forward** (`AdminScreen.question`): text with a shadow stands 0.03 before what is
  filled after it, so the menu's button names showed through the red question.
- `admin/AdminCommands` walks the server's registered Brigadier trees on refresh, including separately registered
  branches such as Mimicry. The Commands page must not maintain a second hand-written list of command strings.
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
- **A cutscene is shown as a rehearsal, never as the event** (the user, December 21, 2026: "Have a way to manually toggle
  cutscenes in admin menu"; both readings were built: a Play button for each and a switch for each). `cutscene/Cutscene`
  lists them, `Cutscenes` shows them, `CutsceneSettings` switches them. A new cutscene of the story needs all of:
  1. a line in `Cutscene` with what it shows and what its switch leaves, and its place in the story (`AdminLayout`);
  2. a `Rehearsal` (`refuses`, `set` in the dark, `ready`, `begin`, `tick`, `end`) from the class that plays it, which
     sets the scene with its **show** flag, so every place that would save, award, move or take something asks the flag;
  3. `Cutscenes.on(...)` where the story starts it, with what the scene does to the world done at once when it is off.
     "No film" is not "not in the scene": `LastCut.watching` stays true with the film off, because it keeps players
     unhurt, out of the End's exit and in order while the hole drags them. A test of the switch looks at the packets
     sent (`ReckoningGameTests.withItsCutsceneOffTheHoleOpensAtOnce`), and what clears an event clears its watchers;
  4. a branch in `CutscenePreview.filming`, and a test that nothing of it stays (`CutsceneGameTests.untouched`);
  5. a line in `CutsceneGuard.watching`, the one place that says who is in a scene, unless a class it already asks covers it.
     No mob targets or hurts anyone in one (the user, December 22, 2026). Ordinary dialogue boxes, out-of-body views and
     a Super's camera are not cutscenes. `CutsceneGuardGameTests`.
  **A chapter's title** (VOLUME ONE and its card) is less work: `cutscene/ChapterTitles` plays it to whoever hasn't seen it
  (`CHAPTERS_SEEN`), keeps them unhurt, takes late ones in and tells its caller each tick whether to go on waiting;
  its clock starts only when every client says its world has loaded (`FilmReadyPayload`; at most ten seconds for a friend);
  `cutscene/TitleMove` is the glide (a way, a tilt, a lens, something to look at on the way, the card), given its places by
  one geometry class beside the scene (`ChapterThreeGeometry`, `ChapterFourGeometry`); `client/effects/ChapterFilm` draws
  any of them. **A volume's or chapter's name is always in quotation marks** (the user, December 24, 2026): on its card, in the
  Journal, the tracker and the console. Volume One is "Evolved" (the user, the same night), Volume Two "Powerless". A new one is a `Chapter`, a geometry class, two pictures from `tools/generate-volume-title.py`, and the first
  four points above (`CutsceneGuard` already asks `ChapterTitles`). Its test walks the whole move: the lens in the open, past people and not through them, bare ground under
  the lettering, no jumps, for every size of party, and how long the words can be read (`TitleReads`). Chapter Five's is
  the exception: it is the first shot of the End's own film (`client/hole/ChapterTitle`), which measures land that is
  different in every world; all of them share the letters (`GroundLetters`: `flat` on a built floor, laid over the land outdoors).
  The way home is a saved ticket (`CUTSCENE_VISIT`) taken before they move, so logging out or a crash brings them back
  at the next login. Keep the `ServerPlayer`, not a look-up by UUID.
- **"The server played it" is not "they saw it."** The first showing of the Last Day passed every server check with an
  empty hall on screen for a minute: a jump far into the light in a world 25 seconds old began before the world did, and
  the client read a negative start as "no light". So `CutscenePreview` counts the ticks each film is really drawn
  (`filming`), and "none" is a value no clock can reach (`IntroScene.DARK`), never -1.
- **An upkeep job is a tool row.** The "Duplicate towns" row (`AdminEvents.TOWNS`, `village/Towns`) has nothing running
  to cancel: `AdminEvents.tool` makes `AdminScreen` draw it as FOUND / ALL CLEAR with its buttons ("Merge now") and no
  Cancel, and "Cancel all events" skips it. Its status is the live list the command prints (`village towns`).
- **"Cancel all events" is for every player and never takes progress** (`AdminService.KEPT_BY_CANCEL_ALL`, December 2026). It passed
  the selected player to each row's cancel, so only that player's Super, combo and time field stopped; it passes nobody now. And it walked every row's
  cancel, so it forgot the selected player's objectives, drained their Eclipse armour and ran the End's
  `reset(server, false)` (End never won, checkpoint gone) with no fight running. A row whose cancel resets progress goes in
  that set; a running End fight stops with `reset(server, true)`.
- **Offline players wait in a queue; their files are never written (December 2026).** The user runs a server and asked
  to edit players who are offline. Of the two safe ways (load the `.dat`, apply, save; or a pending store applied at
  login) we chose the store, because writing someone's file races their login and every service would need a body to
  act on anyway:
  - `admin/OfflinePlayers` finds them (`playerdata/*.dat`, the user cache **by UUID only**, and the world's own record
    of names, `OfflineEdits.seen`) and reads a saved file into a `FakePlayer` that is never added to a level, so
    `AdminService.describe` shows saved figures through the same getters as an online player. Never call
    `GameProfileCache.get(name)`: a name it lacks goes to Mojang (the search "away" once listed a stranger called
    "Away"), and an offline-mode server invents a profile. The user cache also forgets names after a month, which is
    why the world keeps its own.
  - What is kept with the world and not with the player needs no waiting: `REMOVE_FROM_TEAM` and `AdminService.CHOICES` (who
    gets which new power) act at once by UUID, online or not. Their commands take the name as a plain word
    (`OfflineCommands.PLAYERS`, `resolve`), because one that takes a player selector is queued for the login.
  - `admin/OfflineEdits` (SavedData) holds each player's waiting edits: a menu action by its **enum name** (so
    renumbering never changes what a save means) or a chat command with the permission level it was typed at. A
    `PlayerLoggedInEvent` handler at `LOWEST` priority takes the whole list off the queue, then runs each through
    `AdminService.applyWaiting` → the same `perform` as an online click, or the command dispatcher. Login and admin
    requests share the server thread, so a request either finds the player online and applies live or queues; nothing
    can land between `placeNewPlayer` and the login event. That is the whole "edit races a login" story, and
    `OfflineAdminGameTests` checks both orders.
  - `AdminService.WAITS` is the one list of actions that can wait (anything saved with the player); travel, incidents,
    meltdowns, fights and raids need them in the world and are refused with a reason. The screen greys the same set
    (`AdminScreen.waits`). A new player action joins `WAITS` if it only changes saved state.
  - Toggles take a value now (0 flips, 1 on, 2 off). The menu sends the state its button shows, and a queued flip is
    stored as the state it flips to, so two clicks can't silently cancel out across a login.
  - "Setter" edits (Level, class, attention, the toggles, reset) replace an older one of the same kind still waiting;
    Mastery grants add up. Cancel with `CANCEL_PENDING` (index, or -1 for all).
  - `admin/OfflineCommands`: `/heroesevolved player <name|uuid> <action> [input]` routes any menu player action through
    `AdminService.request`; `offline list|cancel|find` manage the queue; and a `CommandEvent` listener lets **every**
    `/heroesevolved` command that names one player take an offline name. It queues the parsed command with the name
    replaced by `OfflineEdits.NAME` (a player argument takes no UUID: `EntitySelectorParser` marks a UUID as an entity
    and `EntityArgument.players()` refuses it), filled in with the name they join under. Never write a second offline
    path for a command; it gets this for free.
  - The menu: offline entries are marked ○ (+n waiting), searched with the box above the list (the filter rides on
    REFRESH's argument and is kept per operator in `AdminService.FILTERS`), read in full only when selected. The page
    shows the saved figures, **Waiting for login** with a Cancel per edit, and after a join **Applied at their last
    login** (`OfflineEdits.applied`, kept in memory only).
- **Opening a player's inventory (December 2026).** `admin/PlayerItemsMenu` (`OPEN_INVENTORY`), drawn by
  `gui/screen/PlayerItemsScreen`. The slots are the player's own items, so every rule here is there to stop a stack being doubled:
  - **It asks every tick, and before every click, whether that `ServerPlayer` is still the one in the player list.** A death or
    the End's return makes a new one that holds the same stacks, and taking from the old one leaves them on both.
  - **Never on oneself:** both halves would be one inventory, and `moveItemStackTo` merges a stack into itself.
  - **An open backpack writes its contents back into its stack when it closes,** so a click on anything that doesn't stack closes
    what the player has open first.
  - Things leave their slot before they arrive anywhere, and are put back if there is no room.
  - Other mods' slots come from `WornGear.places` (live, one by one) and `WornGear.kinds` (names and pictures). They change as
    things come off, so the menu asks again each tick; its 30 worn slots are windows onto a page of that list, and what each
    shows is synced as a data slot. The client needs no API of either mod.
  - Both mods refuse to let go of a cursed piece through their own `extractItem`; the menu sets the slot instead.
  - Tests: `admin/PlayerItemsGameTests` (with `-- -Pcurios` on a real Curios slot). A `FakePlayer` never opens a menu, so the real
    opening is checked by `tools/admin-preview.init.gradle -Ponly=items`; add `-Pcurios` and a data pack that gives the player
    slots to see baubles. Accessories was tried the same way, with its jar and owo-lib added to `localRuntime`.
  - Not covered: backpacks equipped with Backpacked or Traveler's Backpack in their own slots (the pack's backpack mod is to be
    replaced). `WornGear.take` and `give` know both.
- **Moving a power and letting two have the same (December 2026).** `admin/PowerMove`: `move`, `give`, `holders`, `names`.
  Commands `power move` and `power share`; actions `MOVE_POWER` (target: whoever has it, argument: the id of whoever gets it) and
  `GIVE_POWER` / `GIVE_DORMANT_POWER` with value 1 (0 is refused if somebody has it). How a shared power is kept:
  [formula.md](formula.md), "More than one player with the same power".
  - **A move acts at once on somebody who isn't here, and still never writes their file.** That the power in the file is
    somebody else's now is `PowerOwnershipSavedData.moved`; `PowerMove.login` takes it out of them first thing at login
    and gives them another. Anything that reads a saved file for a power asks `PowerOwnershipSavedData.gone` (it also knows
    `Sleepers`' and `Bearer`'s own marks); `OfflinePlayers.read` and `holds` do already, so use those.
  - `MOVE_POWER` is handled in `AdminService.request` before the offline queue, as the who-gets-which actions are.
  - In the new world whoever lost theirs is due another through `Sleepers.moved`; one that slept is laid in the other with
    `Sleepers.lay`, so it still wakes at dawn; Worldwalking goes with `Bearer.hand`, which moves the shards.
  - The questions' words are `AdminLayout.moving` and `sharing`; the menu knows who has what from
    `AdminStatePayload.holders`.
- **Class & skills on the Player page (December 2026).** `SET_CLASS` (argument: role) goes through
  `SkillTreeService.purchase` on the class node, `RESPEC_SKILLS` and `RESET_SKILL_TREE` through `reset` (below), `RESET_LOADOUT` through
  `bind(key, null)` for keys 1 to 8, `ADD_TRAINING` through `awardTraining`, `RESET_RANKS` through
  `PowerJourney.withoutUses`. Each then calls `SkillTreeService.sync`.
- **Resetting a skill tree (December 2026).** Skill points became scarce (21 at most against 33 to 36-point trees; 22 since Evolving gives 2), so
  players on the user's server want respecs and admins grant them. `RESET_SKILL_TREE` (argument: a power id, `all`, or
  "" for the power held; value 1 also clears the class) goes through `SkillTreeService.reset(player, power, keepClass)`,
  **the one respec**: the Build page's RESPEC (`respecialize`) is its combat and canAct checks in front of the same call,
  and the old `RESPEC_SKILLS` action is now `reset` of the held power keeping the class (its waiting edits still mean
  the same). It forgets the held power's running skill state only when that power is held awake; another power's saved
  tree is just rewritten. It keeps `highestLevel` and `training` in the build and never touches `PowerJourney`, so
  points earned stay; `slots` become `Map.of()`, so every key is back on its default and none can name a lost skill.
  `resetAll` covers every saved tree plus the held power. `AdminService.treeScope` is the one parse of the argument
  (short names get our namespace; unknown is refused before anything queues), used by the menu, the offline queue
  and `OfflineCommands` (`reset_skill_tree [all|<power>] [clear_class]`). Resets are not "setters": two waiting resets
  both apply.
  - **Live status rides on `PlayerEntry.trees`** (`AdminStatePayload.Tree`: power, held, class, points from levels,
    training, notes, taken, spent, free, learned names), built by `AdminService.trees` without calling `build()` for a
    power not held, so describing never rewrites a save. `VersionMismatch.NETWORK` went up with the codec.
  - **The confirmation is the screen's.** `AdminScreen.reset` keeps the chosen tree, class choice and a
    `confirmingReset` flag (cleared when another player is selected); **Reset tree…** only flips the flag and the red
    line plus **Confirm reset** sends. Commands have no second step, as with every other command.
  - **Giving points.** The console's only grants are **+2 training** (capped at `MAX_TRAINING`, so one press per
    power and then nothing) and **Give 1 back** (only what was taken). Its point controls sit together under "Skill
    points / give & take". A real grant beyond the earned caps would be a new rule (for instance letting `taken` go
    negative); ask the user before adding one.
  - Tests: `admin/SkillResetAdminGameTests` (online, offline at join, keys cleared, points kept, permission).
    Photographed by `tools/admin-preview.init.gradle` (`-Ponly=offline`).
- **Taking skill points away.** `TAKE_SKILL_POINTS` (value: points; negative gives taken ones back) moves
  `PowerJourney.taken` (saved as `taken_points`, 0 to 100). `SkillTreeService.storyPoints` subtracts it, so every
  spend, refund and display already counts it, and no second rule exists. The free total may go below zero: learned
  skills stay, nothing new can be bought, and a Respec refunds against the smaller total. Takes queued for an offline
  player add up (they are not a setter); the Build line in the console shows "k taken".
- Guidance itself has “Replay tips” and “Give civilian journal” on the Player page, under Journal. Journal delivery reads the actual
  loot table, so editing its content needs no duplicate admin catalogue. Resetting another player's history is an
  operator action, never a normal player's client preference request.

- **A row's text has a size, and the row with nobody selected is the longest.** An event row's scope holds 128
  characters and its status 1,024. The New world row's scope reached 131 once "Select an online player" stood where a
  short test name had been, and the packet then disconnected whoever opened the console. `EventEntry` cuts both to
  size now, and `WorldEventGameTests.everyRowFitsItsPacketWithNobodySelected` fails if any row had to be cut.
- **Switches for 1.0's world events** (December 21, 2026; `events/WorldEventSettings`): two settings rows, one per
  world. A single event's own row says SWITCHED OFF in front of its status (`marked`), so an admin who looks there first
  finds out why nothing comes.
- **The new world's own rows** (December 22, 2026): `new_eclipse` and `newpowers`. An action on a player that must name one of
  a list (which power to put to sleep) is a variant past the row's fixed ones (`NEW_POWERS_ACTS` + its place in
  `NewPowers.DRAWN`), so the list grows by itself.
- **Objectives (December 2026).** The user asked to force-complete quests from the console. The Player page's **Journal** picks one objective and sends `COMPLETE_OBJECTIVE` (argument: its id, or
  "all"), which is `ObjectiveCommands.complete`, so the FTB chapter's advancement task ticks with it and the reward
  waits to be claimed (never paid here). It is in `AdminService.WAITS`, so it queues for an offline player. Live status
  is `PlayerEntry.objectives` (the ids done, in the Journal's order; `VersionMismatch.NETWORK` 212). "All" goes through
  `Objectives.complete(player, ids)`, one mark and one toast, not one per objective. The row's own Complete next and
  Complete all are therefore not drawn (`AdminLayout.DRAWN`); its rewards, tracker and Forget are further down the page. Test:
  `admin/ObjectiveAdminGameTests`.

## Verification

- `py -3 tools/test.py guidance` checks hints, persistence and actual journal loot.
- `py -3 tools/test.py admin` checks operator protections, the command catalogue and admin actions,
  `SkillResetAdminGameTests` and `OfflineAdminGameTests` (an edit shows up at the join, one races the login, permission refusal, codec and save).
  A test "login" loads the saved file into a FakePlayer, puts it in `PlayerList`'s `players` and `playersByUUID` by
  reflection (the getters are read-only, and a queued command finds its player by name through the list), calls
  `OfflineEdits.login`, and takes it out again in the same tick.
- `tools/guidance-preview.init.gradle` photographs every chapter of *Activating Evolution*, Claire's copy, a page
  turn into the next chapter, every note, binding edge case and journal page; `-Plive` checks login sync, rendered
  receipts and the real Tips button over an integrated server connection, then the copies in the supply chest, using
  Claire's copy, and the eclipse button and Powers key before and after awakening.
- `guidance` also runs `EvolutionBookGameTests` (copies owed and stocked, Claire's copy once beside her
  note, veterans handed one, the recipe).
- **Photographing the admin menu:** `tools/admin-preview.init.gradle` presses the real menu in a world with a first town and three
  crossed players. `-Ponly=` runs parts alone: `pages` (every page and place of both worlds, every line of the story open; fails for a
  name with no room), `compact` (the same pages at GUI scale 3), `story` (Go to here, a showing, who has to be there, the search),
  `tools` (start and stop, switches, settings, commands), `offline` ("Away_Hero", found by search, edits waiting, the skill
  tree's reset), `powers` (who gets which) and, only when it is asked for, `jump` (taken to every stop of the story from a brand
  new world with three stand-ins, photographed there twice; `-Pjumps=reveal:cut,dies,town` for some, `dies` being a death on the
  way; about 40 minutes for all, so ask for the lines you changed). It is a list of steps (`open`, `turn`, `press`, `sure` for one that asks, `photo`):
  add yours to the part it belongs to. `AdminScreen.showPlace`, `showLine` and `showPart` open the menu anywhere, for any preview.
  Look at every changed screenshot. Run the whole gameplay suite
  after focused tests pass, and keep [player-guidance.md](../player-guidance.md) current.
