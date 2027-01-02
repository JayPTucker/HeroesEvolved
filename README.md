# Heroes Evolved

A Minecraft 1.21.1 NeoForge mod with unique player powers, shared-world story
events and evolving abilities. Build and run with Java 21.

Requires [Simple Voice Chat](https://www.curseforge.com/minecraft/mc-mods/simple-voice-chat) and
[Simple Voice Radio](https://www.curseforge.com/minecraft/mc-mods/simple-voice-radio) (with Lexiconfig) on the client
and the server: villages call for help over the radio. See [The emergency band](docs/emergency-band.md).

Works on dedicated servers, in worlds hosted for friends (Open to LAN, Essential) and alongside Essential. See
[Playing on a server](docs/multiplayer.md) for what the server and each player need.

## Skills and progression

Open the survival inventory and click **Skills**, next to the recipe book.
Every power has three named branches of six nodes: eighteen per power, 342 in all.
The Abilities page is also the skill tree: each branch is drawn as its real tree, and you learn skills and put them on keys right there.
Powers grow from Level 1 to 20 (Manifesting, Controlled, Practiced, Mastered, and Evolved after a
per-power trial). Levels unlock the core kit and give skill points; story notes hidden in the world
give more. Put any ability on any of eight keys, or cast anything from the **ability wheel** (hold R).
Abilities rank up with use. Purchases and loadouts persist across death and relogging. See
[Power Levels, keys and the ability wheel](docs/progression.md).

The powers have trees: Flight, Cryokinesis, Electrokinesis,
Telekinesis, Telepathy, Regeneration, Time Manipulation, Radiation, Sonic
Resonance, Superspeed, Pyrokinesis, Invisibility, Geokinesis and
Empathic Mimicry, Matter Assembly and [Vibe](docs/vibe.md). The new world of 2.0 brings powers of its own, which climb
to Level 30: [Aurora](docs/aurora.md) (magnetism) and [Sunborn](docs/sunborn.md) (sunlight) are the first two. Sonic Resonance's cries are original synthesized sound design, including a
positional sustained scream that stops when you release its key.

Three powers also have a **signature ability**, a showpiece hung under one branch's Mastery at Level 10:
[Blackout](docs/electrokinesis.md#signature-blackout) (Electrokinesis drinks every machine around her and
kills the grid), [Singularity](docs/space-time-manipulation.md#signature-singularity) (a black hole with an
accretion disk that drags enemies into orbit, swallows shots and collapses in a shockwave) and
[Phoenix](docs/pyrokinesis.md#signature-phoenix) (a firebird that dives through three enemies and comes home
to heal you).

Electric powers reach real machines from other mods. EMPs drain and stop anything storing Forge Energy
(Mekanism, Thermal, Powah, ...) and seize Create's shafts; lightning charges FE machines; Electrokinesis's Kill Switch
shuts one down, and Remote Hand works levers and doors from afar. No machine mod is required. See [Powers and machines](docs/machines.md).

Machines can fight back: an RF-powered [Ability Dampener](docs/ability-dampener.md) holds a field where no power
works, and the Nullifier, a TaCZ pistol charged with RF instead of loaded with ammo, fires rounds that switch a power
off for a few seconds.

See [Matter Assembly](docs/matter-assembly.md): five pieces, and if you put one down touching another they lock and become a machine. A
plate's a wall. A plate and a spring throw people over a house. Ten machines, a lift, bridges, and a suit made of everything you've got out.

See [the skill guide](docs/skill-trees.md) for the original optional skills,
point costs, prerequisites and loadout controls.

See [Sylar](docs/volume-one/sylar.md) for the watchmaker: a prisoner in Level 5 whose watch list loses a name each
night, and a boss fight in his Collection where every power he has taken is a real, telegraphed move,
in three phases.

See [Superspeed](docs/superspeed.md) for the wake: run past anything and it's off its feet and following you, and when you stop it
goes on without you. Run up walls and over water, wind a Cyclone up into a tornado, and slow the world with Perception.

See [Geokinesis](docs/geokinesis.md) for earthbending after Hung Gar: every stone you lift leaves a hole its own shape, and
a stamp shuts it on whoever fell in. Hold for a boulder, walls and pillars to stand on, a disc of ground lifted with
everyone on it, and, since Quake was folded into it, faults that tear the floor open.

See [Carrying](docs/carrying.md): sneak + use to pick up anything about your size. People are carried
in your arms, a bridal carry.

See [A Future Unwritten](docs/volume-one/a-future-unwritten.md) for the expansion that introduced
prophetic paintings and shared reactions between powers.

See [Sonic Resonance](docs/sonic-resonance.md) for the power of Emma Coolidge and Black Canary.
Sound Sight shows every sound around you as colour, through walls. A Resonant Note lures enemies in
and bursts on them, a Wall of Sound turns shots back, and Crescendo builds into one wave.

See [Flight](docs/flight.md): height is speed you haven't spent yet. Climb and you're saving, fall and it's yours, and whatever you hit, you
hit with that. Skyline, Stormbreaker and Wingman branches, and a fighting style that lands from above.

See [Cryokinesis](docs/cryokinesis.md): what you freeze stops halfway through what it was doing, and finishes when the ice breaks,
the way you turned it. Breath, walls, roads and snow to catch things in, and Sculptor, Glacier and Winterbinder branches.

See [Regeneration](docs/regeneration.md): what breaks you grows back ready for it, part by part, and then you hit them with it. A killing blow only puts you down, and limbs grow back from the bone out.

See [Shapeshifting](docs/shapeshifting.md): you never have to change all of you. An iron golem's arm, a goat's legs, a turtle's back, a wolf's head, from any creature you've met, or all of it at once, as before.

See [Induced Radioactivity](docs/induced-radioactivity.md): it won't stop building, and you can only choose who gets it. Every move lets some out,
and whoever it lands on passes their dose to the next. Meltdown, Reactor and Fallout branches, and a fighting style that leaves its print.

See [Electrokinesis](docs/electrokinesis.md) for the rebuilt lightning kit: Charge, tap-or-hold Chain Lightning, and the delayed Thunderstrike.

See [Telepathy](docs/telepathy.md): every mind has one thought in it, and you can take it out and put it in somebody else's. Read, take,
give, link minds that hear each other from anywhere, and step into an empty one and walk it.

See [Telekinesis](docs/telekinesis.md): you've two more hands, and whatever one's holding, it can use. A sword fights beside you, a shield gets in
the way, a bow wants your arrows, a torch goes on ahead, and a cow can be thrown at somebody.

See [Pyrokinesis and Helixite](docs/pyrokinesis.md) for the fire power, its real-fire rules,
reactions with Cryokinesis, Flight and Superspeed, and the new Helixite crystal ore. Pyrokinetics also
[fight with fire](docs/pyrokinesis.md#firebending-fists-feet-and-dodges): empty-handed clicks throw jabs, crosses and
kicked crescents of flame, and double-tapping a direction dodges on a jet step or a backflip.
New players begin on [the Last Day](docs/volume-one/the-last-day.md): they wake in their apartment in Odessa, explore an
ordinary evening, run for the Primatech safe house when the light appears, and are sealed in stasis by Noah Bennet.
They wake in a Cryochamber in that same bunker beneath world spawn, 103 years after Odessa burned. Search the Overworld for the rare Company relay ruins. The bunker
receiver can give you coordinates, recorded in the Journal (**J**). Restore life support and escort
Mara and Ivo out of the annex while Gabriel Gray approaches. The survivors have an account to
share back at the bunker. See [The Last Signal](docs/volume-one/the-bunker.md).

Space-Time Manipulation's [first awakening](docs/time-manipulation-intro.md) takes you and nearby
companions to Odessa at 6:14 to watch Peter Petrelli try to stop Ted Sprague, witness the explosion, watch the city
run backwards, and land together beside the traveller.

See [Invisibility](docs/invisibility.md): nothing you make can break until it's been seen, and that goes for you too. Veil, Aegis and
Pressure branches, and a fighting style they never see coming. See [Empathic Mimicry](docs/empathic-mimicry.md):
whatever you see done, you can do. Be somebody you've met, or be yourself and copy what you've only just seen, and if you do it when they do it, it's one
move and it's bigger than either. See [Geokinesis](docs/geokinesis.md) too, and [the skill guide](docs/skill-trees.md) for how the trees work.

See [The Formula](docs/formula.md) for awakening unclaimed powers without waiting for an
Eclipse: draw Regeneration blood (donated or forced), spin it in a Centrifuge, synthesize
it in a Synthesis Station built from Helixite, then inject it.

See [Carrying](docs/carrying.md) for carrying mobs and players, safe placement, and the shared movement/visibility rules.

## Building structures

Scenery is drawn as text **blueprints** in `src/main/resources/data/heroesevolved/blueprints/`
and placed by the mod. `tools/blueprint.py` validates, renders and imports them (including
`.nbt` files saved with a vanilla structure block), and `tools/blueprint-preview.init.gradle`
photographs one in-game. Claude Code picks up the workflow and style guide automatically from
the project skill in `.claude/skills/minecraft-building/`.

Operators can open `/heroesevolved admin` to manage players, start the Eclipse, call up the bosses and
set off village events. See [The admin menu](docs/admin-menu.md).

## Development

macOS / Linux (set `JAVA_HOME` to a Java 21 JDK first):

```bash
./gradlew runClient
./gradlew build
python3 tools/test.py --all            # or a test class, or --changed
python3 tools/preview.py --list        # photographs of the game
python3 tools/verify-skill-content.py
python3 tools/blueprint.py validate src/main/resources/data/heroesevolved/blueprints/*.blueprint
./gradlew runClient --init-script tools/blueprint-preview.init.gradle -Pblueprint=bunker_chamber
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
