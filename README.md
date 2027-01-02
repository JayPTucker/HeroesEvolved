# Heroes Evolved

A Minecraft 1.21.1 NeoForge mod with unique player powers, a shared story told in volumes, and abilities that grow. Build and
run with Java 21.

Requires [Simple Voice Chat](https://www.curseforge.com/minecraft/mc-mods/simple-voice-chat),
[Simple Voice Radio](https://www.curseforge.com/minecraft/mc-mods/simple-voice-radio) (with Lexiconfig) and
[TaCZ](https://modrinth.com/mod/timeless-and-classics-zero) on the client and the server. See
[The emergency band](docs/emergency-band.md) and [Power-themed weapons](docs/weapons.md).

Works on dedicated servers, in worlds hosted for friends (Open to LAN, Essential) and alongside Essential. See
[Playing on a server](docs/multiplayer.md) for what the server and each player need.

## Volume Two

A new world begins with a fall out of a torn sky, into a world that isn't yours. Everything happens from there:
[the new world](docs/the-new-world.md), its towns and their people, its own Nether and End, and a solar flare on its way.

- **Chapter One, ["Reborn"](docs/volume-two-chapter-one.md), and Chapter Two, ["Truth and Consequences"](docs/volume-two-chapter-two.md)**,
  for four players or more: a main quest waits until the people whose powers it needs are there.
- **Ten powers,** one to each player, that climb to Level 30: [Aurora](docs/aurora.md) (magnetism), [Sunborn](docs/sunborn.md)
  (sunlight), [Worldwalking](docs/worldwalking.md) (openings between worlds), [Redshift](docs/redshift.md) (light that arrives late),
  [Heavyweight](docs/heavyweight.md), [Shade](docs/shade.md), [Overgrowth](docs/overgrowth.md), [Entropy](docs/entropy.md),
  [Duplication](docs/duplication.md) and [Mirage](docs/mirage.md). Two of them together can fire [True Blue](docs/power-combos.md), and
  the others [react](docs/new-power-reactions.md) when they meet.
- **Dungeons and relics:** [the freighter, the lighthouse](docs/relics-and-dungeons.md) and [the 9:14's tunnel](docs/the-nine-fourteen.md).
- **Your old builds can fall too.** Mark them in an older world, then bring them over from the admin menu:
  [Builds that fall](docs/falling-builds.md).

## Playing

- **[The panel on the right of the screen](docs/player-guidance.md)** always says what to do next, and which way it is. Hold the
  player-list key (Tab) for all of it. Tips explain a control the first time it matters.
- **[Power Levels and keys](docs/progression.md),** [skill trees](docs/skill-trees.md),
  [classes and their Supers](docs/classes.md), [fighting styles](docs/fighting-styles.md) and [stamina](docs/stamina-balance.md).
- **[Teams](docs/teams.md)** and [carrying](docs/carrying.md): sneak and use to pick up anything about your size. People are carried in
  your arms.
- **The world:** [the Eclipse](docs/eclipse.md), [gifted mobs](docs/gifted-mobs.md), [villages that grow](docs/village-growth.md),
  [travellers](docs/travellers.md) and [the radio](docs/living-radio.md).
- **Gear:** [new ores](docs/new-ores.md), [Helixite](docs/helixite.md), [machines](docs/machines.md),
  [protective suits](docs/protective-suits.md), [the Formula](docs/formula.md), the [Ability Dampener](docs/ability-dampener.md) and
  the [force field](docs/force-field.md).
- **With other mods:** [JEI and Jade](docs/jei-and-jade.md), [Minecraft Comes Alive](docs/minecraft-comes-alive.md), FTB Quests, Create and
  anything that runs on Forge Energy.

Operators can open `/heroesevolved admin` to manage players, start the Eclipse, call up the bosses, go to any part of the
story and import builds. See [The admin menu](docs/admin-menu.md).

## Volume One

The first story (Odessa's last day, the bunker, Sylar, the Company, the Wither and the End), with its eighteen powers, left the
game in January 2027, to be made again later. What it had is written down in [docs/volume-one](docs/volume-one/README.md), and the
last commit with all of it is `73bb94f4`. The parts that had been remade already are still in the code, switched off.

## Building structures

Scenery is drawn as text **blueprints** in `src/main/resources/data/heroesevolved/blueprints/`
and placed by the mod. `tools/blueprint.py` validates, renders and imports them (including
`.nbt` files saved with a vanilla structure block), and `tools/blueprint-preview.init.gradle`
photographs one in-game. Claude Code picks up the workflow and style guide automatically from
the project skill in `.claude/skills/minecraft-building/`.

## Development

macOS / Linux (set `JAVA_HOME` to a Java 21 JDK first):

```bash
./gradlew runClient
./gradlew build
python3 tools/test.py --all            # or a test class, or --changed
python3 tools/preview.py --list        # photographs of the game
python3 tools/verify-skill-content.py
python3 tools/blueprint.py validate src/main/resources/data/heroesevolved/blueprints/*.blueprint
./gradlew runClient --init-script tools/blueprint-preview.init.gradle -Pblueprint=the_freighter
```

Windows:

```powershell
.\gradlew.bat runClient
.\gradlew.bat build
python tools/test.py --all
python tools/preview.py --list
.\tools\verify-effect-geometry.ps1
python tools/verify-skill-content.py
```

Time Stop is a local ability field; it keeps the multiplayer server running.
The test suite is loaded separately and is excluded from the released mod JAR.
