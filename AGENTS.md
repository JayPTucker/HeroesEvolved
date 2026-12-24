# Notes for coding agents

Heroes Evolved is a Minecraft 1.21.1 NeoForge mod (Java 21, mod id `heroesevolved`, package
`com.jayptucker.heroesevolved`): twenty-one player powers (2.0: ten more, eight built) with skill trees, classes, fighting styles and combos, story
bosses, gifted mobs, village emergencies and a playable prologue. It needs TaCZ, Simple Voice Chat and Simple Radio
(with Lexiconfig) on both sides.

## How these notes are organised (read this first)

These notes are split across files because one was too big to read (Codex reads only the first 32 KiB of AGENTS.md). This file holds what applies to every task. Everything else is in:

- **`docs/agents/`**: how things are built and the patterns to reuse, by topic, with one file per power in
  `docs/agents/powers/`.
- **`.claude/skills/`**: step-by-step skills for body motion, bosses and mobs, building, armor, and trailers. Claude loads them by itself;
  other agents read the `SKILL.md` named in the table below.
- **`docs/*.md`**: what the player sees, one page per power or system. These are the specifications.

**Before you start a task, find its rows in the table below and read those files.** They hold the rules past work
paid for, and code that ignores them gets redone. If a task touches several areas, read each one. If nothing matches, search `docs/agents/` and `.claude/skills/` for the system's class names before writing
anything new.

**When you review, reorganise or add to these notes, read every file in `docs/agents/` and `.claude/skills/` first**,
so nothing is duplicated, contradicted or lost, and keep the index below complete.

## Read before you work

| When the task involves... | Read |
| --- | --- |
| How a player's body moves: a gesture, cast, stance, dodge, held pose or first-person hands | **the animation skill**: [.claude/skills/minecraft-animation/SKILL.md](.claude/skills/minecraft-animation/SKILL.md). Bend bodies only with its rig (package `motion`); **never change vanilla's own motion**. Reworking a power: its "fast path" |
| Any ability effect, set piece or camera | [docs/animation-guide.md](docs/animation-guide.md) (the quality bar, tools, body anchors, how to photograph), then "Drawing it" in [kit-design.md](docs/agents/kit-design.md). **Matter Assembly is the bar for effects** (see below) |
| Designing, adding or reworking a power, a skill tree or a class | [kit-design.md](docs/agents/kit-design.md) (the checklist and every reusable pattern), then the power's own notes. A 2.0 power: [new-powers.md](docs/agents/new-powers.md) first |
| One power | its row in "Powers" below: its agent notes and its player doc |
| A power that fights hand to hand | [fighting-styles.md](docs/agents/fighting-styles.md). **Pyrokinesis is the bar** (see below) |
| Power combos (two players) | [power-combos.md](docs/agents/power-combos.md) |
| Classes and their Ultimates | [ultimates.md](docs/agents/ultimates.md) |
| Awakenings, intros, saving someone in danger | [awakenings.md](docs/agents/awakenings.md) |
| Teams, allies, who a power spares or helps | [teams.md](docs/agents/teams.md); the player's page is [docs/teams.md](docs/teams.md) |
| Two powers acting on each other | [power-interactions.md](docs/agents/power-interactions.md) |
| Opening the End portal (four players, one with Space-Time), who it takes | [power-interactions.md](docs/agents/power-interactions.md), "End portal offerings", and [end-portal.md](docs/end-portal.md) |
| The native End Dragon, Inheritance Sylar, grounding altars, End checkpoints or the rupture finale | The bosses skill, its [built-bosses.md](.claude/skills/minecraft-bosses/references/built-bosses.md), "The Living Seal", and [the-living-seal.md](docs/the-living-seal.md) |
| The new world (crossing, landfall, old builds falling in, its Nether, End, towns and their people, relay stations, Noonday, Guynorman, the Director, the flare), Aerolite | [new-world.md](docs/agents/new-world.md), [aerolite.md](docs/agents/aerolite.md) |
| Volume Two's story ("Reborn"): its beats, leads, objectives, scenes | [reborn.md](docs/agents/reborn.md), then the plan it names |
| Relics and their sealed dungeons in the new world (the freighter), the Endborn, ground nothing can break | [dungeons.md](docs/agents/dungeons.md), [relics-and-dungeons.md](docs/relics-and-dungeons.md) |
| Any mob that fights with a power, a mini-boss, a boss or a world event | **the bosses skill**: [.claude/skills/minecraft-bosses/SKILL.md](.claude/skills/minecraft-bosses/SKILL.md). **First its [fight-design.md](.claude/skills/minecraft-bosses/references/fight-design.md)**: how to make the best fights (powers must be needed: locks every power can open; five-phase animation; Souls-like numbers), from seven boss mods ([boss-mods.md](.claude/skills/minecraft-bosses/references/boss-mods.md)) |
| Any structure, room, city block, arena, or Java that places scenery block by block | **the building skill**: [.claude/skills/minecraft-building/SKILL.md](.claude/skills/minecraft-building/SKILL.md) |
| Scattered Overworld ruins and their books (survivors' tales, Claire's days), rarity, terrain blending or submerged salvage | The building skill, then [story-and-scenes.md](docs/agents/story-and-scenes.md), "Scattered ruins": edit the generators it names, never their output |
| Anything worn (armor, suits, helmets, costumes) | **the armor skill**: [.claude/skills/minecraft-armor/SKILL.md](.claude/skills/minecraft-armor/SKILL.md) |
| The Last Day, Odessa, the bunker, story actors, scripted scenes; Claire's call and the solar flare; Peter and Claire as companions | [story-and-scenes.md](docs/agents/story-and-scenes.md) |
| Village distress calls, the radio, villager meltdowns, overloads, Starfall (meteors), what villages remember, scars, rebuilding, the Company noticing players (attention, investigators, convoys, raids, camps, salvage, door knocks, downed and captured players, cuffs), Isaac's paintings, the living radio, gifted villagers' work and favours, power traces, travellers on the road (wanderers too), villages that grow (notice boards, tiers, homes of your own, market days, leaving players' blocks alone), what is a village (`Villages`), who lives in a town (moving in, towns coming back, people walking between towns) | [village-events.md](docs/agents/village-events.md) |
| Holes in the clouds (flyers, shots, blasts, storms, booms), Create: Sky | [sky.md](docs/agents/sky.md) |
| Coats on held tools (Frost/Flame/Charged/Stone Edge), conjured armour (Rime/Bedrock Mail), loadout gifts | [conjuring.md](docs/agents/conjuring.md) |
| TaCZ guns, machines (RF and Corona Cells, Helixite), the Ability Dampener | [weapons-and-dampener.md](docs/agents/weapons-and-dampener.md); players: [weapons.md](docs/weapons.md), [helixite.md](docs/helixite.md), [machines.md](docs/machines.md), [ability-dampener.md](docs/ability-dampener.md) |
| Meltdown hazards, protective suits, HUD ring gauges | [hazards-and-suits.md](docs/agents/hazards-and-suits.md), [protective-suits.md](docs/protective-suits.md) |
| Sounds, music, OGG files, voice chat | [audio.md](docs/agents/audio.md) (**music is never synthesized now**: recorded instruments only; the user's own recorded tracks now score the Last Day): start from the user's reference library it describes (`C:\Users\jaypa\OneDrive\Desktop\MYMUSIC`), never ship any of it; [powers/telepathy.md](docs/agents/powers/telepathy.md) for voice chat. Music is made in `tools/music/` (audio.md, "How music is made now") |
| Costs, cooldowns, drains, unlock levels | "Stamina and balance" below, and [stamina-balance.md](docs/stamina-balance.md) |
| Mastery, Power Levels, max stamina, anything that rewards play (and stopping farms), monsters that keep pace with Power Levels (`MobScaling`) | [progression.md](docs/agents/progression.md) |
| The Formula, blood draws (players or gifted healers), shared powers, gaining or losing a power by science (the Shanti strain), the one-of-a-kind relics (necklace, Hiro's sword) | [formula.md](docs/agents/formula.md), [docs/formula.md](docs/formula.md) |
| Player guidance, the Guide (the book *Activating Evolution*, its Gifts), the Journal's Objectives (and FTB Quests), contextual tips, civilian journals, admin controls or debug commands | [guidance-and-admin.md](docs/agents/guidance-and-admin.md), [player-guidance.md](docs/player-guidance.md), [admin-menu.md](docs/admin-menu.md) |
| Adding or changing any item, block, entity, mob, machine, recipe or disguise; JEI or Jade themselves | [compat.md](docs/agents/compat.md) (its checklist) |
| Spawning, replacing or special-casing a villager; Minecraft Comes Alive | [mca.md](docs/agents/mca.md). **Never `EntityType.VILLAGER.create` plus `addFreshEntity`:** use `Villagers.actor` or `Villagers.enter` |
| Dedicated servers, hosted worlds (LAN, Essential), packets and codecs, other mods' mixins, Essential, FancyMenu, the Discord link | [servers.md](docs/agents/servers.md), [multiplayer.md](docs/multiplayer.md), [discord.md](docs/discord.md) |
| Shader packs (Iris), render stages, the shaders or RenderTypes world effects draw with | [shaders.md](docs/agents/shaders.md) |
| Writing, running or fixing game tests, or the effect geometry check | [testing.md](docs/agents/testing.md) |
| Screenshots of anything in game | [previews.md](docs/agents/previews.md) |
| A trailer, teaser or any video of the mod (shots, camera moves, slow motion, grade, titles, its music) | **the trailer skill**: [.claude/skills/minecraft-trailer/SKILL.md](.claude/skills/minecraft-trailer/SKILL.md), then the plan in [docs/trailer/storyboard.md](docs/trailer/storyboard.md) and the lessons in [previews.md](docs/agents/previews.md), "Filming the trailer". Its music: the skill's "Scoring" and [trailer-music.md](.claude/skills/minecraft-trailer/references/trailer-music.md), or "A finished track instead" for a Suno track |

### Powers

| Power | Agent notes | What the player sees |
| --- | --- | --- |
| Cryokinesis | [powers/cryokinesis.md](docs/agents/powers/cryokinesis.md) (terrain freezing) | [cryokinesis.md](docs/cryokinesis.md) |
| Geokinesis (earthbending; id `phasing`) | [powers/geokinesis.md](docs/agents/powers/geokinesis.md) | [geokinesis.md](docs/geokinesis.md) |
| Electrokinesis | [powers/electrokinesis.md](docs/agents/powers/electrokinesis.md) | [electrokinesis.md](docs/electrokinesis.md) |
| Empathic Mimicry | [powers/mimicry.md](docs/agents/powers/mimicry.md) | [empathic-mimicry.md](docs/empathic-mimicry.md) |
| Flight | [powers/flight.md](docs/agents/powers/flight.md) | [flight.md](docs/flight.md), [carrying.md](docs/carrying.md) |
| Hydrokinesis | [powers/hydrokinesis.md](docs/agents/powers/hydrokinesis.md) | [hydrokinesis.md](docs/hydrokinesis.md) |
| Induced Radioactivity | [powers/radiation.md](docs/agents/powers/radiation.md) | [induced-radioactivity.md](docs/induced-radioactivity.md) |
| Invisibility (force fields) | [powers/invisibility.md](docs/agents/powers/invisibility.md) | [invisibility.md](docs/invisibility.md) |
| Power Amplification | [powers/amplification.md](docs/agents/powers/amplification.md) (it changes every other power's numbers) | [power-amplification.md](docs/power-amplification.md) |
| Pyrokinesis | [powers/pyrokinesis.md](docs/agents/powers/pyrokinesis.md) | [pyrokinesis.md](docs/pyrokinesis.md) |
| Quake | [powers/quake.md](docs/agents/powers/quake.md) | [quake.md](docs/quake.md) |
| Regeneration | [powers/regeneration.md](docs/agents/powers/regeneration.md) | [regeneration.md](docs/regeneration.md) |
| Shapeshifting | [powers/shapeshifting.md](docs/agents/powers/shapeshifting.md) | [shapeshifting.md](docs/shapeshifting.md) |
| Sonic Resonance | [powers/sonic.md](docs/agents/powers/sonic.md) | [sonic-resonance.md](docs/sonic-resonance.md) |
| Space-Time Manipulation, slowed time, the way back (time travel) | [powers/time.md](docs/agents/powers/time.md) | [space-time-manipulation.md](docs/space-time-manipulation.md), [time-travel-plan.md](docs/time-travel-plan.md), [time-manipulation-intro.md](docs/time-manipulation-intro.md) |
| Superspeed | [powers/superspeed.md](docs/agents/powers/superspeed.md) | [superspeed.md](docs/superspeed.md) |
| Telepathy | [powers/telepathy.md](docs/agents/powers/telepathy.md) | [telepathy.md](docs/telepathy.md) |
| Vibe | [powers/vibe.md](docs/agents/powers/vibe.md) | [vibe.md](docs/vibe.md) |
| Matter Assembly | [powers/matter-assembly.md](docs/agents/powers/matter-assembly.md) (Matter, paced building, the effects bar) | [matter-assembly.md](docs/matter-assembly.md) |
| Telekinesis | [powers/telekinesis.md](docs/agents/powers/telekinesis.md) (the far hand; hits that land as the drawing reaches them) | [telekinesis.md](docs/telekinesis.md) |
| Power Absorption | [powers/absorption.md](docs/agents/powers/absorption.md) (taking a power; borrowed keys ask `MimicryService.channel`) | [power-absorption.md](docs/power-absorption.md) |
| Aurora | [powers/aurora.md](docs/agents/powers/aurora.md) | [aurora.md](docs/aurora.md) |
| Sunborn | [powers/sunborn.md](docs/agents/powers/sunborn.md) | [sunborn.md](docs/sunborn.md) |
| Worldwalking | [powers/worldwalking.md](docs/agents/powers/worldwalking.md) | [worldwalking.md](docs/worldwalking.md) |
| Redshift | [powers/redshift.md](docs/agents/powers/redshift.md) (light that arrives late; Slow Light; the bent view) | [redshift.md](docs/redshift.md) |
| Heavyweight | [powers/heavyweight.md](docs/agents/powers/heavyweight.md) | [heavyweight.md](docs/heavyweight.md) |
| Shade | [powers/shade.md](docs/agents/powers/shade.md) | [shade.md](docs/shade.md) |
| Overgrowth | [powers/overgrowth.md](docs/agents/powers/overgrowth.md) | [overgrowth.md](docs/overgrowth.md) |
| Entropy | [powers/entropy.md](docs/agents/powers/entropy.md) (ageing painted on anything) | [entropy.md](docs/entropy.md) |

Shared systems with player docs: [fighting-styles.md](docs/fighting-styles.md), [power-combos.md](docs/power-combos.md),
[classes.md](docs/classes.md) (the Ultimates), [skill-trees.md](docs/skill-trees.md), [progression.md](docs/progression.md),
[power-intros.md](docs/power-intros.md), [power-sounds.md](docs/power-sounds.md), [gifted-mobs.md](docs/gifted-mobs.md),
[sylar.md](docs/sylar.md), [company-agents.md](docs/company-agents.md),
[wither.md](docs/wither.md) (Containment Failure: the breach it is dragged through, the Ossuary, its death blast and exit),
[the-living-seal.md](docs/the-living-seal.md) (the native End Dragon and Sylar's Inheritance finale),
[the-asylum.md](docs/the-asylum.md) (three lives per great fight, the last light, the Asylum's trials),
[eclipse.md](docs/eclipse.md) (the Eclipse, its blackout and villager meltdowns),
[emergency-band.md](docs/emergency-band.md), [overloads.md](docs/overloads.md), [meteor-shower.md](docs/meteor-shower.md),
[lasting-consequences.md](docs/lasting-consequences.md), [company-notices.md](docs/company-notices.md),
[living-radio.md](docs/living-radio.md), [gifted-villagers.md](docs/gifted-villagers.md), [power-traces.md](docs/power-traces.md),
[travellers.md](docs/travellers.md), [village-growth.md](docs/village-growth.md), [isaacs-paintings.md](docs/isaacs-paintings.md),
[the-last-day.md](docs/the-last-day.md), [end-portal.md](docs/end-portal.md), [conjuring.md](docs/conjuring.md),
[the-past.md](docs/the-past.md), [peter.md](docs/peter.md) (Peter on the way back, always saved, and Peter at home),
[claire.md](docs/claire.md) (her call, her cage, home), [solar-flare.md](docs/solar-flare.md), [meridian.md](docs/meridian.md), [the-director.md](docs/the-director.md), [jei-and-jade.md](docs/jei-and-jade.md),
[minecraft-comes-alive.md](docs/minecraft-comes-alive.md), [cloud-holes.md](docs/cloud-holes.md),
[formula.md](docs/formula.md), [relics.md](docs/relics.md), [projectile-ranges.md](docs/projectile-ranges.md) (how far ranged attacks reach),
[a-future-unwritten.md](docs/a-future-unwritten.md) (an older expansion's techniques, still playable). Decided but not
built yet: [todo.md](docs/todo.md); take a line off when you build it. Planned for 2.0:
[2.0-plan.md](docs/2.0-plan.md), [new-power-reactions.md](docs/new-power-reactions.md) (built).

## Pyrokinesis is the bar for movement and fighting

Pyrokinesis has the best movement in the mod: firebending's combo of fists and kicks, jet-step dodges with an evasion
window, a backflip kick, a counter that rewards a dodge, whole-body turns, and Flame Flight's jets on palms and boots.
Many other abilities should move like it, though not all (a telepath or a healer does no backflips). When a power should feel physical, start from firebending: the shared `combat/FightingStyles` engine gives
any power the same input, dodges, evasion and counters (Electrokinesis's lightning style and Hydrokinesis's
waterbending are each one class on it, plus art and poses), and `render/FightingStylePoseRenderer` turns the whole
body. It is not the ceiling: the animation skill sets the bar for new motion. See [fighting-styles.md](docs/agents/fighting-styles.md) and [docs/pyrokinesis.md](docs/pyrokinesis.md).

## Matter Assembly is the bar for effects

The user's favourite effects are Matter Assembly's; build new ones the same way
([powers/matter-assembly.md](docs/agents/powers/matter-assembly.md), [animation-guide.md](docs/animation-guide.md)):

- **Shapes, not particles,** in one art class with one palette, and **everything leaves the visible hand** (camera
  space in first person).
- **Show the plan, then the build:** a thin blueprint of the shape first, pieces flying from the hand along arcs with
  hot tails, each part snapping in with a bright seam as it lands, a sheen to finish.
- **The server keeps the drawing's schedule.** If the drawing shows parts arriving, the server places them at those
  ticks (a paced job and one shared timing function), so real blocks never cover the animation.
- **A resource you can see on the body,** eased one piece at a time, that visibly flies home when it is returned.
- **Every hit and bounce answers:** a flash on the struck face, a ring on its plane, chips thrown off it.
- **Photograph it from the side** (`TempestCamera.fix`) with real foes present, look at every shot, and fix what reads
  wrong (a texture that looks like crates, a step hidden behind the head) before calling it done.

## Where things are

- `src/main/java/com/jayptucker/heroesevolved/`: a package per power (`pyro`, `cryo`, `electro`, `hydro`, `speed`,
  `flight`, `quake`, `sonic`, `telepathy`, `telekinesis`, `time`, `radiation`, `regeneration`, `phasing` for Geokinesis,
  `invisibility`, `mimicry`, `shapeshift`, `assembly` for Matter Assembly, `vibe`, `aurora`, `sunborn`, `worldwalking`, `redshift`, `heavyweight`, `shade`, `overgrowth` (on `newpower`),
  `entropy`, `amplify` for Power
  Amplification) and shared ones:
  `ability` (actions, use, balance), `combat` (fighting styles, combos), `skills` and `styles` (trees, classes),
  `energy` (stamina), `progression`, `intro` (awakenings), `motion` (how gestures bend the body, where hands are), `effects` and `client/effects` (set pieces; each power's art
  is `client/effects/setpiece/<Power>Art`), `network`, `story` (prologue, bunker, Sylar and his Collection, actors), `gifted`,
  `village` (with `village/overload`, the storms), `meteor` (Starfall), `company` (Company agents, attention and its operations), `trace` (power traces), `travel` (travellers on the road), `radio`, `weapons`, `dampener`, `hazard`, `structure` (blueprints),
  `mixin`, `compat` (the optional JEI and Jade plugins). Also: `admin` (the console), `guidance` (the Guide, tips),
  `gui`, `team`, `conjure`, `dungeon`, `sky` (cloud holes), `wither`, `endgame` and `endportal` (the End), `expansion` (Signatures,
  power reactions), `foretold` (Isaac's paintings), `formula`, `grid`, `events` (awakenings, the blackout), `input`
  (keys), `data` (saved data, the Eclipse's calendar).
- `src/main/resources/data/heroesevolved/`: `blueprints/`, `power_balance.json`, `skill_trees.json`, tags, damage types.
- `src/gametest/` (game tests) and `src/uitest/` (preview drivers) load only through init scripts in `tools/`, so they
  never ship in the jar.
- `tools/`: init scripts for tests and previews, `balance.py`, `blueprint.py`, the generators for every texture
  and sound (`generate-*.py`, `Generate*.java`), and `trailer/` (the trailer's Blender edit, its composed score and orchestral sampler, a music
  analyzer, stills).
  **Generated files are changed by changing their generator**, never by hand.

## Commands

- **Build:** `./gradlew build`.
- **Game tests:** `py -3 tools/test.py <Class | Class.method | package | --failed | --all>` compiles every test (no
  helper lists), runs the named ones, prints only the verdict (failures with file:line), re-runs failures alone once and
  never hangs at shutdown; `--summary <log>` reads any log, CI's too. GitHub runs
  `./gradlew runGameTestServer --init-script tools/rewind-gametest.init.gradle`. More: [testing.md](docs/agents/testing.md).
- **Checks:** `py -3 tools/checks.py`: blueprints, skill content and `configured-text.py --check` (no text types out a number a server can change; GitHub runs these three), `balance.py`,
  `pose-audit.py` and `clock-check.py --check`; `--build` adds the build.
- **Previews:** `./gradlew runClient --init-script tools/<name>-preview.init.gradle`; screenshots land in
  `build/<name>-preview/screenshots/`. A new preview script applies `tools/preview-result.gradle` so it passes or fails
  honestly. Rules and the list: [previews.md](docs/agents/previews.md). Trailers: the trailer skill.
- **On this Windows machine** Python is `py -3` (or `python`, not `python3`), `JAVA_HOME` is already a Java 21 JDK, and
  `PYTHONIOENCODING=utf-8` is needed for scripts that print Greek letters. Write scripts to a file and run them (a shell heredoc
  has turned Python's `\n` escapes into real newlines). Git stores LF (`core.autocrlf`), so a
  file saved with LF commits unchanged: never write scripts to restore CRLF. Blender 5.0 is in
  `C:\Program Files\Blender Foundation\Blender 5.0\`.

## Rules that apply everywhere

Each rule cost a bug once. The file in brackets has the story and the code to copy.

- **One question, one place.** Who is a friend (`Allies.allied`), who holds a creature in stopped time
  (`SpaceTimeService.holder`), who has a power (`MimicryService.imprintOf`), is this power switched off
  (`Dampening.dampened`), is this gun jammed (`Jamming.jammed`), does a suit protect (`Suits`), may an old event start here (`WorldEvent.on`), is this player watching a scene (`CutsceneGuard.watching`: no mob may touch them), what can a power answer (`Danger.answers`), what a power does to a boss's lock
  (`BossLocks.key`), what ends a boss or story actor outright (`BossGear.unstoppable`, never `BYPASSES_INVULNERABILITY`). Add a branch to
  the existing question; never write a second copy ([kit-design.md](docs/agents/kit-design.md)).
- **Add a style, not a second system.** A new vortex is a style of the shared tornado; a new fighting style is one
  class on `FightingStyles`; a combo is one object on `PowerCombos`; a gifted mob uses `GiftedMobs.bestow`.
- **The server and the drawing share their numbers.** Positions, reaches and telegraph timings live in one geometry
  class per power (`PyroGeometry`, `ElectroGeometry`, `SylarGeometry`) that both the server and the art read, so a
  warning ring fills exactly as the hit lands and fire leaves the hand the player sees.
- **Every area hit is telegraphed** before it lands, and its spot is fixed when the windup starts, so moving beats it.
- **Held things tick on the server tick and keep their `ServerPlayer`,** not a UUID: game-test players and other mods'
  fake players are not ticked by the level and are not in the player list.
- **A held power pays with `drain`** (`OverexertionService.drain`: past an empty bar it over-exerts), never
  `tryConsume`, or recovery stops for good (see below).
- **Clear synced state after a change, not before:** a sync sent while the power is still owned re-sends the old state
  ([awakenings.md](docs/agents/awakenings.md)).
- **Never `Minecraft.setCameraEntity(otherEntity)`:** the local player stops moving and reporting. Move the camera at the
  end of `Camera.setup` (`TempestCamera`) ([powers/flight.md](docs/agents/powers/flight.md)).
- **Fast moves are swept** (`SpeedService.swept`, which returns a position), and anything over 3.9 blocks a tick needs
  its own motion payload ([powers/flight.md](docs/agents/powers/flight.md)).
- **Keep action and node IDs when reworking; change only names** in `en_us.json`, so loadouts, balance, configs and
  poses still match ([powers/radiation.md](docs/agents/powers/radiation.md)).
- **When a new effect replaces an old one, remove the old `AbilityEffects.send`,** or both draw. A new gesture
  also loses its old row in `effects/ArmPoseActions`, which runs last and would replace it.
- **A set piece's `scale` is clamped to 0.05 to 64 on the client.** Flags packed into it must stay inside that; send
  anything bigger through synced entity data.
- **Fighting strikes never place blocks;** only a kit's casts light real fire or freeze terrain.
- **Posting a `BreakEvent` is not a free probe.** `WorldMutationPolicy.canEdit` posts one, and that records temporal
  echoes and mirrors breaks into snapshots. Post only at the real break; probe with `mayBuild`, `mayInteract` and the
  world border.
- **Player-caused damage obeys PvP.** A hazard (meltdown heat, friction) is nobody's blow, so it hurts friends too. Pick
  a hit's damage type on purpose: a landing that used `playerAttack` once counted as a punch for another power's
  passive ([powers/regeneration.md](docs/agents/powers/regeneration.md)).
- **A real dedicated server has no client classes,** but dev servers do, so the full suite traces every client class
  the server loads and fails on ours. Client types stay in client code; single-player never encodes packets, so check
  payload changes with the multiplayer check ([servers.md](docs/agents/servers.md)).
- **Never `@Redirect` or `@Overwrite`;** another mod on the same call crashes the game. Use MixinExtras
  (`@WrapOperation`, `@WrapWithCondition`, `@ModifyExpressionValue`) ([servers.md](docs/agents/servers.md)).
- **Another mod is touched by one guarded class** (`TaczLink`, `RadioLink`, `MindVoice`; an optional mod gets one
  plugin package, `compat/jei`, `compat/jade`, `compat/fancymenu`): every call in try/catch, a `broken` flag, and a fallback, so an update
  to that mod never crashes ours.
- **An entity removed by unloading is not dead.** `isRemoved()` is true for an entity whose chunk unloaded; ask
  `getRemovalReason().shouldDestroy()` before treating it as killed, keep an event's place loaded with
  `VillageTickets.hold` while it runs, and never read or write blocks where `hasChunkAt` is false
  ([village-events.md](docs/agents/village-events.md), "unloaded chunks").
- **Small Java traps that bit:** start "last time" fields at `-1000`, not `Long.MIN_VALUE` (the subtraction overflows);
  never change a set while walking it (walk `List.copyOf`); check `brain.hasMemoryValue` before `getMemory`; a helper
  named like a base-class method can silently call the base one (`pay` in `ComboStyle`); an `int` or a `long` plus a
  `float` is a `float`, too coarse past 8,388,608: far out (`CompanyDrone.beam` casts to `double`), and for **any clock in a world
  months old** (`getGameTime() + partial` moved films ten times a second; use `FilmClock`, `Canvas.now`, or `% 24000` first:
  `tools/clock-check.py`).
- **No character speaks in chat:** every line goes to the dialogue box (`story/dialogue/Speech`); only background words
  (mid-fight, a crowd) stay in chat, by `Speech.aside`. Narration goes to chat, one line per beat; no captions.
- **Original work only.** Characters adapt the Heroes series, but lines, looks, numbers, emblems, music and sound are our
  own; never copy a real costume, song or texture.

## Stamina and balance

Every cost, cooldown, per-second drain and unlock tier is set in one place. The rules and the full table are in
[docs/stamina-balance.md](docs/stamina-balance.md). How the code is built is in [kit-design.md](docs/agents/kit-design.md), "Stamina:
how it is built"; read it before touching a cost.

- **Change numbers in `tools/balance.py`, never by hand.** It holds the rules (about 2 stamina per point of damage at
  the unlock tier, +40% per extra target, 3 per second of control, 0.35 per block, a band per key) and every core
  action's inputs. It writes `data/heroesevolved/power_balance.json`, the skill and class numbers in `skill_trees.json`
  (designed values kept as `design_energy`/`design_cooldown`), and the doc. `py -3 tools/balance.py --check` fails if
  any is stale. It reads each action's cost from `build/balance/actions.json`, which `BalanceDumpGameTests` writes in
  each game-test world (the newest wins).
- **The table is absolute, scaled from each action's own base.** `PowerBalance.energy(id, configured)` returns the
  table's stamina times `configured / base_energy`, so another tier, mode or server config scales in proportion, and
  zero stays zero. A new core action must be added there, or `PowerBalanceGameTests` fails.
- **Two ways to spend.** `tryConsume` / `consumeUpTo` are for moves: they pause recovery for
  `staminaRecoveryDelayTicks` (1.5 s). `drain(player, amount)` (or `energy/StaminaDrain.start`) is for anything held:
  fractions are fine and it never restarts the pause.
- **Practice discount.** `AbilityRanks.energy` takes 4% off per Power Level since an action unlocked, capped at 30%,
  then Rank III's 10%. Tests that check a charged cost must compute it with `AbilityRanks.energy`, not read the table.

## Finishing a piece of work

- **Keep player guidance current in the same change.** Every new or changed player-facing feature needs an entry or
  updated explanation in game: an ability card, item help, a tip or a line where it happens. The Guide's writer
  lived before the explosion: it holds only gifts, controls and Isaac's paintings, never the later world. Explain hidden inputs, prerequisites and recovery from refusal.
  Add a one-time contextual note only when timing helps; use original civilian journals or dialogue for discoveries
  and boss counterplay without spoiling the story. Read [guidance-and-admin.md](docs/agents/guidance-and-admin.md).
- **Keep the admin console current in the same change.** New debug commands belong under `/heroesevolved` so the
  live Commands page discovers them automatically. A new command root must also enter `AdminCommands` and its tests.
  New events, bosses, state or debug operations need appropriate admin controls, live status, target/scope labels,
  permission checks and cancellation/reset paths, and a place in `AdminLayout` (its test fails without one). Never
  leave a command-only feature behind. Test the server checks and click/photograph the actual menu controls.
- **Photograph it** if anyone will see it ([previews.md](docs/agents/previews.md)), look at every shot, and show the
  user. Run focused tests (`tools/test.py`), then the whole suite (`--all`) before calling it done.
- **Make it show right in JEI and Jade.** Anything new a player can hold, place, meet or craft (an item, block,
  entity, mob, machine, recipe) or that changes how something looks (a disguise, hiding, a stand-in body) goes through
  the checklist at the top of [compat.md](docs/agents/compat.md) in the same change: names, the creative tab, hiding
  what can't be had, info pages, recipe categories, Jade's hidden types, and the disguise questions Jade asks.
- **Update the player doc** (`docs/<topic>.md`): what the player sees, in plain words, with tables for moves.
- **Add what you learned to the agent notes for that area,** not to this file: a "Reusable patterns" bullet that says
  what failed, why, and the class to copy. Put a rule here only if it applies to every task, and keep this file under
  30 KB, because Codex stops reading at 32 KiB. A new notes file gets a row in the tables above.
