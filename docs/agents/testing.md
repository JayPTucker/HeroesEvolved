# Game tests: notes for agents

How to run the gameplay tests, and every gotcha past work ran into. The gotchas were found one power at a time and used
to sit in that power's section; they are gathered here, each marked with where it came from.

Part of the notes for coding agents: start at [AGENTS.md](../../AGENTS.md).

## Running them

- **Run tests with `py -3 tools/test.py`**. It takes any mix of targets and prints a few lines:

  | Command | Runs |
  | --- | --- |
  | `py -3 tools/test.py DialogueGameTests` | a class (simple or full name, or its `.java` path) |
  | `py -3 tools/test.py DialogueGameTests.aSceneThatTakesEveryoneEndsItQuietly` | one test (`Class.method`, `Class#method`, the bare method name, or the lowercase name the log prints) |
  | `py -3 tools/test.py story/dialogue village/overload` | packages, with slashes or dots |
  | `py -3 tools/test.py DialogueGameTests --stay` | the same on a server that stays up: **use this while you work on something** |
  | `py -3 tools/test.py --changed` | the tests that what you changed since `main` can touch (`--list` only names them, `--base REV` compares with another commit) |
  | `py -3 tools/test.py --failed` | the tests that failed in the last run |
  | `py -3 tools/test.py --all` | every test, shared between as many servers as the machine carries (`--servers N` to say how many) |
  | `py -3 tools/test.py --summary [log]` | no run: summarises any game-test `latest.log` |

- **While you work on something: `--stay`.** Starting a test server takes 20 to 30 s, and most tests are over in one. With `--stay` it is
  left up, and the next run puts what you changed into it: measured in a cloud container, a changed test or method is answered in 4 to 12 s
  instead of 28 to 50. It starts a new server by itself, and says why, when a change can't go into a running one (a mixin, an event
  listener, a static value worked out as a class loads, a resource). A server nobody asks anything of for 30 minutes closes, and
  `--stop` closes it at once. **Its world and its statics have been through your earlier runs,** so take the last word from a run
  without it. `tools/live.py` can look into it while it is up ("Looking into a running game" in [previews.md](previews.md)).
- **Before you push: `--changed`.** A test class is picked if it names a class you changed, itself or through a helper; failing that, the
  tests of its package, or those of what uses it. It is a quick look, not the verdict: GitHub runs everything.
- **You can edit and compile while tests run.** Each server runs a copy of the classes, in its own world folder.
- **What it prints:** the verdict and counts, the time split into Gradle, server start, tests and stop, and each
  failure's test, file:line (the test's own line, then the line of ours the error came from) and message. Read that,
  not the log. Gradle's output is in `build/test-run-world/gradle-output.txt`, the game's in `build/test-run-world/logs/run-main.log`
  (and `run-rerun.log`); a second server's in `build/test-run-world-2`, and so on, `--stay`'s in `build/test-stay-world`.
- **A broken run says why:** compile errors with file:line, the dedicated-server check's report, or the crash.
  A misspelt target is refused before anything starts, with the closest names.
- **Failures get one re-run on their own** (up to 10 required failures, skip with `--no-rerun`). One that then passes is
  reported as "PASSED on its own (failed only in the big run)", never hidden: the order and load flakes below. Check
  its message names nothing your change touched before calling it a flake.
- **Exit code:** 0 passed, 1 a required test failed, 3 failures passed on their own, 2 the run broke (compile error,
  crash, dedicated-server check, timeout, nothing matched). `--timeout MINUTES` stops a stuck run and its server. Gradle arguments go
  after `--`: `py -3 tools/test.py compat -- -Pmca`.
- **How it works:** `tools/test.init.gradle` compiles all of `src/gametest` and writes down what a test server is started with; `test.py`
  starts it itself, with no Gradle in between, and skips Gradle when nothing changed. The tests are picked inside the game:
  `harness/TestRunHarness` reads `test-filter.txt` from the world folder on `ServerAboutToStartEvent`, before the server splits its tests
  into batches, and writes `test-results.txt` (one line per test, and what each batch took). `harness/TestStay` is the server that stays,
  and `tools/hot/Hot.java` the agent that changes its classes. That needs JetBrains' Java for anything but the inside of a method:
  `tools/gamekit.py` finds IntelliJ's own, `HEROES_JBR` names another, and a cloud machine fetches one.
- **The whole suite on one computer** takes about 25 minutes with one server and gains from more only while each has a core and a half: on
  a four-core cloud machine three servers took two thirds of one's time. There, run `--changed` and let GitHub run the rest.
- **A fresh machine** spends some minutes on downloads at its first test. `py -3 tools/ready.py` gets all of it, for tests, previews and
  live games, before anybody waits: a cloud machine's setup script can run it.
- **Where tests live.** `src/gametest/java` (NeoForge game tests) and `src/gametest/resources` (test structures such as
  `rewind_empty`, and `data/minecraft/worldgen/world_preset/flat.json`, which lists every dimension the test server has).
  They are loaded only by an init script, so they never ship in the mod's jar. The only plain check outside the game is
  the effect geometry check below.
- **GitHub runs the whole suite on eight machines** (`.github/workflows/build.yml`), for each push to a pull request and for what lands on
  `main`. **A branch without a pull request isn't built:** open one (a draft will do), or start the workflow by hand
  (`gh api -X POST repos/JayPTucker/HeroesEvolved/actions/workflows/build.yml/dispatches -f ref=<branch>`). A newer push stops the run of
  the one before it. Each machine runs `python3 tools/test.py --all --part 3/8`, and the last job, "Every test", joins their results: it is
  green only if every part finished and every test was in exactly one of them. Read its log first: every failure is there, by name.
  - **Who gets which** is worked out by `harness/TestShards` from `src/gametest/resources/heroes-test-seconds.txt`: whole classes, but the
    batches of a long one apart. What is quick or not in the file goes where its name says, so a new test moves nobody else's. When the last
    job says the parts are uneven, copy the timings it prints into that file: that deals everything out anew, so do it in a change of its own.
    Every machine works the whole deal out by itself, so nothing in it may depend on the order things are found in: classes are listed in
    the disk's order, and two tests of one name in different classes once gave two machines different answers (70 tests ran twice). The
    parts now send a hash of the deal along, and the last job fails if they differ.
  - **Every part starts with nobody's leftovers.** Dealt out anew, a test that leans on what another left (a chunk it loaded, an event it
    ended) or trips over it (hay in Peter's barn, a night already settled) fails for the first time. It was always wrong: mend the test, by
    having it set what it needs at its start.
  - **"Failed only in the big run"? Run that part here:** `python3 tools/test.py --all --part 5/8`, six minutes. The tests of a part run in
    the same order on every machine, so what fails by its order fails again.
  - The same by hand: `./gradlew runGameTestServer --init-script tools/rewind-gametest.init.gradle` runs everything on one server, with
    its log in `build/rewind-gametest-world/logs/latest.log`; `py -3 tools/test.py --summary <that log>` lists what failed.
- **Every run also checks dedicated-server safety.** The server starts with `tools/ClientClassTracer.java`'s agent, and the run fails if
  any test path loads a client-only class (a real server has none; the dev server has them all). Its log is `client-class-loads.txt` in
  the world folder, with the stack of each load. Game tests never encode packets: use the multiplayer check for payloads
  ([servers.md](servers.md)).
- **Focused runs by area.** Name the classes or packages to `tools/test.py`; it compiles every helper, so nothing is
  listed by hand. What each area's tests are called:

| Area | `py -3 tools/test.py ...` |
| --- | --- |
| Admin protection, permissions, dormant assignments, offline edits | `admin` |
| Skill trees, classes, balance | `skills` |
| True Blue | `combo` |
| The Super meter, Ultimates | `SuperMeterGameTests UltimateGameTests` |
| Who powers may target | `CombatTargetGameTests` |
| Fighting styles | `FightingStylesGameTests` |
| Hydrokinesis in the Nether, Pyrokinesis in the rain | `ElementsGameTests` |
| The dialogue box | `story/dialogue` |
| The living radio and gifted villagers at work | `LivingRadioGameTests GiftedWorkGameTests` |
| Travellers, growing villages, projects, tiers, homes, markets, building crews | `travel VillageGrowthGameTests VillageProjectGameTests VillageUpgradeGameTests VillageLifeGameTests VillageWorkGameTests` |
| World events in multiplayer and singleplayer | `WorldEventBalanceGameTests` |
| Villagers with the real Minecraft Comes Alive ([mca.md](mca.md)); without `-Pmca`, the same tests on vanilla spawning | `compat TravellerBodiesGameTests -- -Pmca` |
| Four players against the Dragon and Sylar: everyone gone after, his copies, powered armor drained, the charge he takes at the reveal. One of them tries every piece of real powered armor whose mod is loaded (Mekanism, AdvancedAE, Iron Jetpacks): put their jars and the libraries they need in one folder; without them it logs what it didn't test | `EndPartyGameTests -- -Pterralith=<folder of jars>` |
| What villages remember, scars, rebuilding | `ConsequenceGameTests` |
| Meteors | `meteor` |
| What a new world begins with, old builds brought over | `newworld builds` |
| The parts of Volume One kept asleep: the End, the way back, Claire, the two companions | `endgame endportal time/wayback story/claire story/companion` |
| That nothing of Volume One begins by itself | `VolumeOneGameTests` |
| Holes in the clouds | `sky` |
| Gifted mobs, village events, nuclear blasts, Empathic Mimicry | `gifted village radiation mimicry` |
| Perception and projectiles, with real TaCZ entity ticks | `PerceptionProjectileGameTests` |
| Long range, obstruction and projectile lifetimes | `ProjectileRangeGameTests` |
| Radiation, the first awakening, crater recovery | `radiation` |
| How the new world's powers wake: who gets which, the dawn, its Eclipse, each scene | `SleepersGameTests NewWorldEclipseGameTests NewAwakeningGameTests` |
| Telepathy | `telepathy` |
| Voice and shared-time rules, time flow, the veil | `TemporalSharingGameTests FrozenProjectileGameTests TimeFlowGameTests TimeVeilGameTests` |
| Vibe and the grid | `vibe grid` |
| Geokinesis with the styles, the tree catalog and balance | `phasing FightingStylesGameTests SkillTreeGameTests PowerBalanceGameTests` |

- **The older focused scripts still work** (`tools/<name>-gametest.init.gradle`, and
  `tools/structure-gametest.init.gradle -PtestPackages=a,b`, whose default is `structure`), each in a world and classes
  folder of its own. They compile only the folders they list, so a package that borrows the root
  `PowerOwnershipTestSupport` or another package's helpers fails to compile unless those are listed too: prefer
  `tools/test.py`. A new focused script must include `com/jayptucker/heroesevolved/harness/**` so it gets the shutdown
  watchdog; better, add a row above instead of a script.
- **The other checks GitHub runs:** `./gradlew build`, `python3 tools/blueprint.py validate` over every blueprint, and
  `python3 tools/verify-skill-content.py`. Run `py -3 tools/balance.py --check` too whenever costs change,
  and `py -3 tools/pose-audit.py --check` whenever a gesture (`ArmPose`) does. `py -3 tools/clock-check.py --check` finds a drawing clock that
  stops working in an old world (a `long` time added to a `float`). `py -3 tools/checks.py` runs those five
  at once (`--build` adds the build) and prints one line each, with the tail of any that fails. `balance.py` reads the
  newest action dump of any game-test world.
- **The land check** (`tools/land-check.init.gradle`, `runServer`, about a minute) makes a real world with nobody in it and
  writes `build/land-check/<name>/land-check.txt`: the old world compared block by block with another run's, 48 landings in the
  new world, ores a chunk, structure sets each world leaves out, and biomes with no monsters. Run it, with and without the
  terrain mod's jars (`-Pterralith=<folder>`), after changing `KeptLand`, `LandingSpots`, `NewWorldGen` or a biome tag. **Two runs of
  the same game never match exactly:** compare with a second plain run before calling a difference yours.
- **Game tests call the server directly.** They never press a key, so a broken click, double-tap or key binding passes
  every test. The fighting preview's `-Pinput` run and `flight-roll-preview` are the checks of real input (see
  [previews.md](previews.md)).
- **The effect geometry check** (`tools/verify-effect-geometry.ps1`) compiles the mod and runs
  `tools/EffectGeometryCheck.java` against its classes with no game open: meshes, poses, particles and payload
  round-trips, one `PASS:` line each. GitHub doesn't run it, so it rots: by November 2026 it was broken two ways at
  once and nobody had noticed. Run it after changing anything it calls, and when you delete a class, delete its block
  too.
  - **There is no client in it.** `Minecraft.getInstance()` is null, so client code it reaches that reads the client's
    world throws. Wrap that block in `withClientOutsideAWorld`, which puts in a client with no world for the block's
    length. Don't add a null-client guard to the game's code for it: a client always exists in game
    (`ClientFlightVisualState.update` crashed it this way).
  - **It must run in Windows PowerShell 5.1,** the one Windows ships (`pwsh`, version 7, may be missing). 5.1 has no
    `-Encoding utf8NoBOM` (and its `utf8` writes a BOM, which java reads as part of the first argument): write files
    with `[IO.File]::WriteAllText` and `UTF8Encoding($false)`. When output is redirected, 5.1 turns a native tool's
    stderr (javac's warnings) into errors, so run tools through `Invoke-EffectTool` and judge them by exit code.

## Volume One in tests

Volume One is asleep in the game (`story/VolumeOne`) and awake in the test server: `harness/TestWorlds` sets `VolumeOne.tell(true)` and
`Beginning.byItself(false)` as it starts, so the tests of what is kept (the End, the way back, the old powers) still stage it, and the
test world doesn't begin with the fall. So:

- **A test of what a player meets now says `VolumeOne.tell(false)` itself** and puts back what it returned, in a `finally`, in one tick
  (`VolumeOneGameTests`, `ProgressionReworkGameTests`). It is one static for the whole server: never leave it changed across ticks.
- **Something new that begins by itself is asked there.** `VolumeOneGameTests` goes through every `WorldEvent`, the End's story, the way back
  and the admin menu's side with Volume One asleep.
- Classes named in these notes that aren't in the code (`VillagerMeltdownGameTests`, `SylarCollectionGameTests`, `CompanyNoticeGameTests`,
  `WitherGameTests`, `PrologueGameTests`) went with Volume One in January 2027. The lesson stands; the class is in commit `73bb94f4`.

## Before you blame your change

<!-- from the body-motion audit, November 2026 -->
- **Don't start a compile while a run that Gradle started itself is going** (`gradlew runClient`, `runGameTestServer`). It runs from
  `build/classes`: the second build rewrites the classes it is still loading, and it dies halfway with a `NoClassDefFoundError` for a
  class nobody touched (`ConjureRules`, December 22, 2026). `tools/test.py`, `tools/preview.py` and `tools/live.py` run from copies, so
  beside those it is safe. (Not beside a preview `--with mods` or `--with shaders`: Gradle starts that one.)
- **A test that fails on GitHub every time and never here may be two subscribers in the other order.** Two `@SubscribeEvent` methods for one
  event at one priority run in the order the disk lists their classes in, which is another on another machine (and in the jar). A new
  GitHub machine image turned `combat` and `invisibility` round on January 2, 2027: a hidden body halved a blow before the Super's bubble took
  it, and a pane took the blow a slide had dodged. Where the order matters, one of the two calls the other (`Ultimates.incoming`,
  `FightingStyles.incoming`) or has another priority.
- **Days go by while a suite runs,** for a test's tick takes about a millisecond, and tests set the clock on by more. An Eclipse that came at
  its own noon switched every power off for a minute, and six unrelated tests failed with `POWER_SUPPRESSED` or a missing boost.
  `harness/NoStrayEclipse` lets none come by itself. An event that starts by the clock needs the same.
- **A creature a test puts outside its plot stands on awake land.** Only the plot's own chunks are held, and until a chunk further out
  has been let in, nothing finds a creature there and it doesn't tick. That was behind several "failed once in the whole suite, passed
  alone" tests. `harness/SleepingLand` holds the land under every creature a test's own code adds to the overworld. It leaves alone what
  the mod adds while a test calls it, and other dimensions: `tools/test.py` names those under a test that failed ("was put on land that
  wasn't awake"). Hold that land first (`LoadedGround.hold`), and hold the way there for anything that walks.
- **A focused suite can crash on classes we deleted.** Each focused script compiles into its own folder
  (`build/<name>-test-runtime`), and Gradle can leave deleted classes there. The radiation suite still held a retired boss's,
  and crashed the server before any test ran (`does not have member field ... 'elleEnabled'`). If a suite dies on a
  class or field that isn't in the source, delete only that folder's `classes` folder and run it again.

<!-- from the Living Seal rework, November 2026 -->
- **The server can hang after the tests finish; the harness now ends it.** On this Windows machine many runs (the
  endgame package, `vibe/VibeFrequencyGameTests.java`, `meteor`, and on December 7, 2026 the 7 dialogue tests) logged
  "All N required tests passed", then "Saving worlds", and never exited. A thread dump shows the server thread spinning
  in vanilla's stop loop (`MinecraftServer.stopServer` waits while `ChunkMap.hasWork()`, stuck in
  `ChunkMap.processUnloads` -> `CompletableFuture.postComplete`). Read from vanilla's
  `ChunkMap.scheduleUnload` and thread dumps (December 23, 2026): a dropped chunk that isn't ready to save puts itself
  back in the unload queue, and the stop empties that queue in one loop with no time limit. Moving a player to new ground
  just before the stop hung most runs. `harness/TestRunHarness` starts a watchdog on
  `ServerStoppingEvent` once every test has reported: 20 s later it logs a warning, writes `HUNG_SHUTDOWN` to
  `test-results.txt` and halts with the exit code the server would have used (the number of failed required tests).
  It is in the CI run, `tools/test.py` and every focused script. If a run still hangs (a script without the harness),
  stop the leftover `java.exe` (match `*<your build folder>*` in its command line, never the shared Gradle daemon).
<!-- from rescue awakenings -->
- **A rule about "whoever in this world has X" finds other tests' players.** Some tests leave a player in the server's
  list with their power, and in the whole suite Worldwalking's shards went to one of them, not the test's own. Set those
  players' power aside and give it back at the end (`WorldwalkingGameTests.theShardsGoIntoWhoeverHeldTheSword`), and
  name who was picked in the failure message.
- **The suite is order-sensitive.** Adding or renaming test batches reshuffles the run order, and about eight older
  tests (conduits, Sylar's escape, rapid punches, Long Winter, Fault, the Sentry Seal) then fail on power-ownership
  leaks with no code change. Check against the untouched code with stand-in tests of the same names before blaming a
  change. To check this way, write stand-ins that only call `succeed()` under the same class, method and batch names into
  a clean `git worktree add --detach <dir> origin/main`, then run `tools/test.py --all --no-rerun` there.
- **An operation that looks round for players finds the neighbours' too.** A convoy reaches 32 blocks, so the door
  knock and raid tests' players next door alarmed it, turned its agents and counted as extra players for backup; it
  could also take a neighbour's villager. Give the operation its own audience in the test (`Convoy.only(players...)`,
  per instance, never a static) and act on what it really took (`op.prisoner()`), not on the villager you spawned.
- **Find what leaks, not only which test fails.** Batches overlap in time (many start within the same millisecond), and
  the test world in `build/test-run-world` is kept between runs. On December 7, 2026, five tests failed every full run
  and passed alone. There were four causes, now fixed:
  - **Vanilla despawned their mobs.** `Mob.checkDespawn` discards a mob that isn't persistent once the nearest listed
    player is over 128 blocks away. A mock player from any other test counts, but a `FakePlayer` doesn't. The sign:
    `age 0` and `removed DISCARDED`. `harness/NoTestDespawn` denies vanilla despawning in game-test servers.
  - **A step guard that ends the scene on failure is wrong.** A `GameTestSequence` step that throws is retried every
    tick until the timeout. Clean up from `h.runAtTickTime(timeout - 2, ...)` instead (the retired Night Three tests did).
    A test that timed out with a night running left Pod 14 "kept" for Sylar's tests.
  - **Never wipe shared saved data that a running test reads.** `forgetAll()` erased another test's night record. Forget
    only your own player's record, and wait for the scene to be idle.
    Two tests in one batch run side by side too, and can start a tick apart (each waits for its own ground to load): one
    reset the Asylum's stays while the other stood in there, and it was sent home (`AsylumGameTests`, December 2026).
    Another ended with `SonicDaze.clear()`, everybody's, and took away most of what its neighbour's held scream had built up.
  - **Saved entities come back.** A night agent saved by an autosave loaded a few ticks after `start()` swept the
    dimension, so a second Suppressor kept Gray quiet. The fix was to turn away scene entities
    `loadedFromDisk` in the scene's `EntityJoinLevelEvent` handler. Any scene that sweeps stale entities needs the same.
  - **A player left in the player list is "somebody online" for the rest of the run.** The way-back team test took its
    owner out of the world and never off the list, so once new batches moved it earlier, the flare's countdown found
    company and a crossing found a clock it may not turn (two failures, neither naming it, December 2026). Take a player
    off the list wherever you take them out of the world (`WayBackGameTests.remove`). To find who was left: log the names
    in `getPlayerList()` from a `ServerTickEvent.Post` each time they change, and look for one that stays.
  Vanilla also tells every listed player when a test passes. A listener that checks "nothing is said in chat" must
  ignore `ReportGameListener` (`DialogueGameTests.Listener`). Still open: Sylar Collection tests share his saved cases,
  so `theTicketTakesItsHolderAndFriendsInAndEveryoneHome` fails when only the story classes run together (not in full runs).
<!-- from Shapeshifting -->
- **Fake players share one connection.** NeoForge gives every `FakePlayer` the same `Connection`, and a few tests close
  its channel as they end. A test that needs the player "connected" (chat is dropped on a closed one, silently) sets a
  new `EmbeddedChannel` when the channel is null **or closed** (`TelepathyGameTests.player`). Asking only for null passed
  alone and failed in the whole suite as soon as new tests moved the running order (December 2026).
- **Known flaky tests.** `facilitybuildsinbatchesandmanualroutecansavebothcaptives` (waits on chunk loading) failed once
  during this work and passed on the next run with no change. Re-run before blaming new code.
  `afallingstarlandshurtsandleavesmeteorite` (Starfall) failed once on December 4, 2026 with "Close by, it hurts:
  10.0" after a change that touched only body motion, and passed on the re-run.
  `hisneighboursscreamandrun` (the meltdown crowd) was flaky too, and is fixed: it read a runner's walk target at one
  tick, but the meltdown re-sets it every five and the brain drops a target it can't path to in a walled arena, so it
  now looks across a window. Check a re-sent brain memory over a window, never at one tick. It still failed about one clean full run in five
  ("They break into a run ... distance 3.1") until December 6, 2026: the runner's target is FLEE_RANGE + 8 blocks out,
  past the test's forced chunks, and with the way there unloaded the brain found no path and dropped the target in its
  own tick, before the test looked (each tick runs entities, then the test's tasks, then `ServerTickEvent.Post`). The test
  now forces and waits for every chunk on the escape route. **Anything a test needs to walk, path or tick more than a
  chunk outside its structure must have its chunks forced and entity-ticking first.** It still failed about one full
  run in five, with the same "distance 3.1", until December 19, 2026. The cause wasn't load at all: vanilla's idle
  villagers pick a neighbour to chat with (InteractWith, then TradeWithVillager), and a chat walks both toward each
  other every tick, so a neighbour who had started chatting with the man in meltdown was pulled back to him whatever
  the run order said. Fixed in the mod (`Shouts.dropEverything`), and `aNeighbourChattingWithHimStillRuns` stages the
  chat every time. To find such a cause, log the brain each few ticks in a throwaway test (activity, WALK_TARGET and
  its speed, INTERACTION_TARGET, navigation done) rather than lengthening waits.
  `agreatmeteorcallsforhelpanditsvillageruns` (Starfall) had the first of those causes, the unloaded way out, and failed a
  GitHub run until December 25, 2026. Staged on fresh ground 16 times it failed once and nearly failed twice more; with the
  ground held (`LoadedGround.hold`) the target was seen within six ticks all 16 times.
  `ballastisnotmovedandlandshard` (the ores) failed a GitHub run on December 25, 2026 with "dragged down: 0.0". Its block stood
  two past the arena's edge, so where the arena ended on a chunk's edge (3 starts in 16) the phantom's chunk was held by nobody
  and it never ticked, though the block beside it did. It failed again the same day with "1.38": that phantom had
  drifted over the edge of its chunk and stopped there. **A few blocks past the arena is far enough:** a mob that never moved,
  or stopped partway, has stopped ticking. It now holds that ground (`LoadedGround.hold`). It still failed 3 times in 1,320, reading
  the height once, at the end: a pulled phantom can climb back out, and one left alone swoops 4 blocks down one time in five, so
  that height proved little either way. It now asks for the pull itself, the most it fell in one tick. **Measure the same thing
  without the cause, too,** before you pick a number that proves it.
  `longreachextendsgripacquisitionwithoutbreakingitsmaintenance` (Telekinesis) failed one full run waiting 60 ticks for
  its target 38 blocks out: it spawned the target before its forced chunk existed. Waiting 240 ticks for the chunk
  instead still failed (December 2026, "loaded true"), for a test tick is a millisecond long and all 240 were over within
  the second. **Never count ticks to wait for ground:** it now calls `LoadedGround.hold`, which waits in real time.
  `slapbackbouncesoffawallandstrikesaroundcoverlouder` (Sonic) failed 7 of 40 GitHub builds with the echo never
  landing ("0.0", no planned strikes) until December 21, 2026. The note met the wall exactly on the joint between two of
  its blocks, and rounding, which depends on the world position, sometimes called that the farther block's covered side:
  the note rattled about inside the joint. Fixed in the mod (`Slapback.face`). What found it: the same throw staged at the
  exact positions GitHub's failures name, printing every step as the move itself saw it. Measured after the cast, the
  gesture had already moved the mouth, and everything looked right.
  `SylarCollectionGameTests.breakingTheCaseHeDrawsFromBackfiresAndALockedCaseMends` waited on "The hall comes alive" and
  failed four full runs (never alone) until December 27, 2026: the same mistake again. It is the first test of a full run to open
  the hall, so it alone finds the hall's chunks unmade, and its 300 ticks were over in four seconds, too few on a slow
  machine. `open` now waits in real time (`LoadedGround.ticking`). **When only one test of a family fails, look at which runs
  first.** Its package
  (`village`) borrows `radiation`'s helpers, which borrow the root `PowerOwnershipTestSupport`: run it alone with
  `py -3 tools/test.py village`, which compiles every helper.
  `standingbesidethemsavesthem` (a siege) failed CI on six commits in a row and about one clean full run in four, and
  passed alone 40 times: the pillager's own villager-hunting goal took back the target the siege had set. Fixed in the
  mod (`Renegades.retarget`), see the gifted-mob notes. A cluster of four neighbours failed together once on December 6,
  2026 (`aconvoysdroneseeswhoevercomes`, `shockwavesrolloutandgrowastimerunsout`,
  `longwinterandshatteredskykeepandstrengthenthefrozenlink`, `momentsedgecutseachenemyandtheyfeeleverycutatonce`, all
  within 800 blocks and 15 seconds) and not in the next eight runs. Their messages now print entity age, entity-ticking,
  `TimeFlow.status` and what killed the meltdown core: read them before re-running.
- **Never call `runAfterDelay` (or `onEachTick`) from inside a delayed task more than a few times.** The runner is
  walking its task map then; once the map grows past its threshold it rehashes under the walk and the whole test server
  crashes (`NullPointerException ... "this.wrapped" is null` in `GameTestInfo.tickInternal`). Wait in a sequence
  instead (`helper.startSequence().thenWaitUntil(...)`, as `VillagerMeltdownGameTests.whenTicking` does): sequences
  tick after the map, so scheduling from them is safe. `MeteorGameTests.awaitBody` waits the same way (it once gave up after 80 ticks
  on a far chunk in the full suite; it now waits 180 and its tests have 100 more ticks).
- **Reading a CI failure without signing in.** `tools/test.py` prints an annotation for each failed test, and annotations are public:
  `https://api.github.com/repos/JayPTucker/HeroesEvolved/check-runs/<job id>/annotations` (the job id is in
  `.../actions/runs/<run id>/jobs`). A cloud machine has `gh`, which reads the whole log:
  `gh api repos/JayPTucker/HeroesEvolved/actions/jobs/<job id>/logs`. It can't download the artifacts there. CI's random rarities and test placement differ from
  yours, so a test that passes every local run can fail every CI run: put the values that decide it in the message.
  `SiegeGameTests.aFalteringRenegadeIsBroughtBack` keeps a per-tick trace for that reason.
  `thelastdayrunsfromapartmenttopod` failed four full runs in a row once another batch was added ("The guards, Noah and
  Claire are all placed: 8", "Rubble comes down...: 2") and passed alone every time; it is fixed. The guards' chunks and
  the stasis hall's, forced when the day starts, were still waking under the suite's load: the test now waits for all ten
  of the cast and for every hall chunk to be entity-ticking before the blast, and counts the deepslate tiles the blast
  drops as rubble too.
  `afallingstarlandshurtsandleavesmeteorite` failed once in a full run (December 4, 2026: "Close by, it hurts: 10.0",
  the pig beside the impact unhurt) during a Vibe change that touches no meteor code, and the meteor tests all passed
  alone straight after.
- **The speedster tornado's tests race chunk loading** (as the retired Sylar hunt tests did). They have failed with no
  code change, sometimes twice running. Re-run them alone before blaming a change.
<!-- from Telepathy -->
- **Local full-suite runs start from the default config.** A forward speed of 15 left in
  `build/rewind-gametest-world/config` since October made both Skyburst tests fail locally and nowhere else (a tap
  already hit the 10-block cap); `tools/rewind-gametest.init.gradle` now deletes that config with the world, as GitHub's
  fresh checkout does. When a test passes alone but fails in the full run, compare the run's config before blaming code.
<!-- from Telepathy -->
- **A zombie burns in daylight even with no AI.** `setNoAi` stops the brain, not `Zombie.aiStep`'s sunburn, and
  the full suite reaches a test at any time of day. Earth Stamp's test passed alone and failed in the suite
  when its out-of-range zombie caught fire ("a foe beyond the ring is untouched"). Use husks (or a mob that never
  burns) wherever a test asserts exact health.
- **Tests that wait on a chunk wait for it.** A freshly loaded chunk can take seconds to start entity-ticking while the
  suite runs, and a test FakePlayer moving out of its arena leaves no player to keep chunks ticking. Sylar's boss bar and
  the meltdown crowd now wait for `isPositionEntityTicking` before their clock starts; the flight rescue measures the
  flyer while the ally is carried; the anchored tornado's far cow stands inside the arena's barrier walls; Sylar's tests wait
  for every corner of his hall to come alive.
  The same goes for a mob that walks out of its arena: the forming Wither is dragged eight blocks, into the next chunk over
  when the arena is the last of its row, and hung at that edge past the check (one run in two hundred, December 2026).
  Test ticks are a millisecond long, so count only those in which the far end is awake (`WitherGameTests`' first test).
- **Pocket dimensions hide players at first.** For a few seconds after an arena dimension is built, a player in a chunk
  that isn't entity-ticking yet is invisible to `getEntitiesOfClass`. Wait for every corner of the room
  (`SylarCollectionGameTests.ready`), not just the boss's chunk.
- **Wait for every distant target, including a later replacement.** The frozen-villager story test could miss its
  first mind at 30 blocks or its second at 35, depending on chunk alignment. `CryoGameTests.frozenVillagersKeepTelepathyStoryProgress`
  holds the path's chunks and waits for both villagers in the real entity query before reading. It releases only its
  own tickets and cleans up on timeout too. A direct entity reference does not prove that targeting can see it.

## Clean up, or break every later test

<!-- from the Watchmaker (retired) -->
- **Test gotchas.** `FakePlayer` ignores `awardStat` (set stats with `getStats().setValue`). Wrap every sequence step in
  a guard that removes the test's players on failure: a test that dies mid-sequence leaves its players owning their
  powers, and every later test that grants those powers fails (34 failures once).
<!-- from Induced Radioactivity -->
- **Nothing put off runs once a test is over.** A `runAfterDelay` later than the `succeed()` is dropped, so a config value
  or a switch it was to put back stays changed for every test after it, and which ones those are depends on the order the
  batches run in: it only shows in the full suite. Change a shared setting as late as you can and put it back in a
  `finally` in the last check (`TrueBlueGameTests.switchedOffItStopsAtTheWall`).
- **Tests that start a detonation must clean up on failure.** If an early `runAfterDelay` check throws before
  the fixture's `finally`, the test player stays registered and *really detonates* later, wrecking every test
  that runs near it (15 unrelated failures once). Wrap early checks in `try { ... } catch (RuntimeException e)
  { remove(player); throw e; }`.
<!-- from Space-Time -->
- **Time fields and parallel tests.** A field reaches 128 blocks round where it began (`fieldReach` AREA), which
  covers many test structures at once. `TimeFieldTestSupport.reset()` (called by its `start`) shrinks both radii to
  `RADIUS` (50) and catches every player; `serverWide(true)`, `radius(...)` and `catches(...)` change one setting
  inside a one-test batch, and `finally` puts it back with `reset()`. A test that checks who the stand-in fools must
  start a real field (`TimeStopService.start`), since a viewer no field holds sees through it.
- **A test that waits while a field runs** needs its owner found each tick: Between Seconds and Freeze keep the
  `ServerPlayer` they were cast by (`OWNERS`), so a FakePlayer that is in neither the player list nor the world keeps
  its field. Never leave a FakePlayer in the player list across a tick: the server's time sync asks its connection for
  a channel and the test server crashes. `TimeBlocksGameTests` waits on water, a hopper and blasts this way.
- **End every field a test starts, in `finally`,** Perception included (`AdvancedTechniques.endPerception`): a field
  lasts while it is paid for, and tests sit within 50 blocks of each other, so one left up slows a neighbour's shots.
  Which test is the neighbour changes whenever a batch is added: `everyTechniqueActivatesSafely` once left Perception
  up and the Wall of Sound test beside it failed only after four time batches moved it there. To find such a field,
  put `TimeFlow.status(server)` in the failing assertion's message; it names every live field and where it began.
  Photographs: `tools/veil-preview.init.gradle` (`uitest/TimeVeilPreview`, flag `heroes.preview.veil`), with a second
  player staged as in `ContainmentPreview`.

- **The End's island is shared by every End test, and nothing puts it back.** One test let Sylar's black hole run on the
  world's own ticks and it ate part of the island; three later fight tests then stood him over nothing, the fight put him
  back in the middle as it should, and his throw was called off. They passed alone, and in any part of the suite. A test
  that lets a real hole run calls `HoleEatGameTests.spareTheIsland(true)`, and `false` in its clean-up. To find such a
  thing, log the ground's height each tick against what it was *first*: the hole takes a few blocks a tick, so comparing
  with the tick before showed nothing.
- **A fighter with nothing forced on them chooses for themselves.** When a move a test began is over, Sylar rests a second
  and then takes his next, which may be into the air. Hold his `rest` up while the test only waits
  (`InheritanceGameTests.quietly`), and run a new fight test a few dozen times in one go before trusting it.
- **A test that reaches past its own structure holds the chunks it uses.** Test spots are far out and only partly
  loaded, so an entity spawned a few chunks away may not be found by `getEntitiesOfClass`. Force them
  (`setChunkForced`, releasing only those it forced), wait a few ticks for the ticket, then act:
  `VillageGrowthGameTests.aThrivingVillageBuildsOneOfItsOwnHouses` lost its newcomer now and then in the full suite.
  Even a few blocks past the edge can be too far: the chunks next to the forced ones load but never tick entities, so
  an Ender Dragon three blocks outside `rewind_empty` sometimes never placed its parts (December 2026,
  `PowerComboGameTests.theDragonIsReachedAtItsHeadAndStruckOnItsChest`, which now hovers it over the structure).
  A few ticks can also be too few on a busy machine, where a tick is quick and the chunk is not: `LoadedGround.hold` waits
  for the ground itself (`TurningGameTests.theGlassBringsNoonDown` waited 20 ticks and now and then hit nobody).
  Placing a block loads its chunk but doesn't wake it: of 150 mobs put on such land the same moment none was found, and
  with `hold` first all 150 were (`PuppetGameTests.held`, whose mob 12 blocks ahead could stand in the next chunk).
  To see such a failure, run the one test 40 times side by side: a throwaway class of `@GameTest` methods that call it.

- **Chunks far out take as long as they take.** Ticks here run as fast as the computer can, and a chunk is made on its own time, so a step that waits for land, an
  entity to tick or a town to be built can pass thousands of ticks in a few seconds. Give such a test a big `timeoutTicks` (12,000 to 24,000), and hold its chunks with a
  `FORCED` ticket that `close` takes back.
- **Making a town's land is the slow part.** `FirstTownTestSupport` keeps the plan it found between tests and passes over land already used: go through it, never look for a town yourself. (`FirstTownGameTests` does, being the test of the choice itself, so the helper passes over a town that turns out to be made and looks again.) Once there are no more it goes round those it has, about five: a test must not mind that others have been in its town, nor which of them it gets, since adding a test anywhere shifts them all. The test world begins no towns or outposts except while the helper is open; what was begun is still finished afterwards (`TownGameTests.structures`), or a street had a hole where a chunk was made a moment too late.

## Test players

- **2.0 is tested with four people or more** (Jay, December 23, 2026: "no need to do singleplayer tests"): nobody gets there with fewer, and a main quest needs the people whose
  powers it uses. Give a new test, preview or photograph of 2.0 at least four, with those powers among them; stand-ins count. No checks of somebody going through it alone.
<!-- from rescue awakenings -->
- **Moving a `FakePlayer` in tests.** Its connection ignores teleports and motion payloads, so call `absMoveTo` (or
  `setPos`) as well, as `FlightRescue.drive` does. A `FakePlayer` refuses to ride anything,
  so anyone a test carries must be a real `ServerPlayer` on an `EmbeddedChannel` (`RescueGameTests.carriable`).
<!-- from hurting a test player -->
- **Test players keep three seconds of spawn protection** even when `isInvulnerableTo` is overridden: `ServerPlayer.hurt`
  checks `spawnInvulnerableTime` itself. Zero it by reflection. Skeleton arrows
  also scale to nothing on the test server's difficulty; use an ownerless shot.
<!-- from Shapeshifting -->
- **Testing what a FakePlayer can't feel.** A game-test FakePlayer is invulnerable, so no damage event ever reaches it.
  The events call small entry points (`ShapeshiftTricks.struck`, `ShapeshiftSuspicion.blow`) that tests call directly.
<!-- from Space-Time -->
- **Tests.** `SpaceTimeSkillsGameTests` uses a `FakePlayer` whose `teleportTo` also calls `absMoveTo` and whose
  `isInvulnerableTo` is false, and zeroes `spawnInvulnerableTime` by reflection before it is hurt. Package-private entry
  points (`seal`, `throwSeal`, `forwardEnemy`, `rewindPersonal`) let a test drive each skill without aiming.
<!-- from Telepathy -->
- **Test players must be in the player list** when the code looks them up by id: links and routes resolve members with
  `getPlayerList().getPlayer`. The test fixture adds and removes them by reflection, as `RegenerationGameTests` does.
- **A listed FakePlayer crashes the server at the next time sync** unless its connection answers `hasChannel`. Every 20
  ticks NeoForge's `synchronizeTime` asks each listed player's connection whether it has the custom time channel, and a
  `FakePlayer`'s connection has no netty channel (a `NullPointerException` in `ChannelAttributes`). A test that keeps a
  listed player past a 20-tick boundary gives it a connection of its own that answers: `CompanyAgentGameTests`' aim test
  makes a `ServerGamePacketListenerImpl` with a bare `Connection` and overrides `hasChannel(ResourceLocation)` (false)
  and `send` (nothing). It used to pass only when the guard fired before the boundary.
- **Above the build limit nothing is ticking.** The meltdown tests float villagers at y 500; `isPositionEntityTicking`
  is false there whatever the chunk. Teleporting into a freshly forced chunk before its entities have loaded only passed
  when it happened to be ready (it failed every time in the smaller gifted suite): wait for `hasChunk` and
  `areEntitiesLoaded(chunk)` first (`VillagerMeltdownGameTests.villagersCarriedToTheSafePointCountAndStay`).
  A count of ticks is no substitute: the ship's tests gave her four, and one run in six found nine pods of twelve
  (`ColdRoom.keep` leaves a chunk that is still reading for the next second). They wait for it now (`ShipGameTests.awake`).
  One added there too early isn't found by its id either (`WitherGameTests.peterGoesForTheHeartsAndCountsInTheParty`
  failed on GitHub only): force the chunk, then wait for that and `isPositionEntityTicking`.
- **Every `FakePlayer` shares one connection,** so a test that closes its fighters' channels closes everyone's, and vanilla
  drops a chat line from a closed one without a word. The End's clean-up did, and a telepathy test run later failed every
  time on GitHub and never alone. Give a test player a new channel when it has none **or it isn't open**
  (`TelepathyGameTests.player`).
- **Player marks outlive a test.** `PlayerBuilt` marks sit on the chunk, and later batches reuse test positions: a test
  that lays ground clears the marks in its box first (`PlayerBuilt.clear`), or a stall or house refuses ground an
  earlier test's player "built" (it flaked one run in three).
- **Room for a village house in a test:** the arena is too small and has a ceiling; lay an open grass platform at y 300
  (nothing above it) and put the bell on it (`VillageGrowthGameTests.aThrivingVillageBuildsOneOfItsOwnHouses`), then
  clear the box afterwards.
- **Sleeping in a test:** post `new CanPlayerSleepEvent(player, bedPos, null)` on `NeoForge.EVENT_BUS` and read
  `getProblem()` (`WorldEventBalanceGameTests`, `CompanyNoticeGameTests.lyingDownWhileHuntedBringsTheRaid`).
- **Unloading in a test:** `entity.remove(Entity.RemovalReason.UNLOADED_TO_CHUNK)` stands in for a chunk unloading
  under it (`CompanyNoticeGameTests`' unloaded escort and prisoner). A position 90,000 blocks out is never ticking, for a
  "not loaded yet" case; release any ticket it starts (`CompanyOps.callOffAll` clears prep tickets).
- **Never clean up in a `finally` inside `succeedWhen`.** It retries until the checks pass, so the first failure's cleanup
  runs and the retry then fails on the cleaned-up state, hiding the real cause (an attention reading 0.0 instead of a
  missed step). Assert, then clean up at the end of the lambda.
<!-- from Regeneration -->
- **Tests.** `RegenerationGameTests`' fixture puts the FakePlayer in the player list, so features ticked through
  `getPlayerList().getPlayer` (the downed timer, Shared Blood's lookup) work; reuse it. A cow's 10 health caps any
  heal you assert on; a zombie's armour shaves a couple of points off a hit; use a pillager for exact numbers.
<!-- from Sonic Resonance -->
- **A FakePlayer never lands.** A test singer that isn't in the level is still ticked by the service's own server
  tick, but `onGround()` never comes true, so Sonic Dive lands on its `DIVE_MAX` timeout (as Fission Leap's slam
  does). Tests that need skill nodes set `SKILL_TREES` directly.
<!-- from Shapeshifting -->
- **Operators in game tests.** The game-test server's `PlayerList.op` grants level 0. Add a
  `ServerOpListEntry(profile, 4, false)` to `getOps()` yourself, and remove it afterwards.
- **Held moves must tick on the server tick.** The level never ticks a game-test player, so anything driven from the
  player tick never runs in a test. Keep a reference to the `ServerPlayer` and tick from the service's server tick
  (Octopus Form, Wave Rider, Maelstrom, `StaminaDrain`). Keep the owner, not its UUID: test players aren't in the
  player list unless the fixture adds them.
- **A `FakePlayer` ignores `openMenu`,** so tests build a menu directly (Mind's Eye).
- **PvP is off on the game-test server**, so player-on-player damage never lands. Test the rule itself, as the shield
  test calls `NuclearShields.brace` and Vibe's tests call `desync`. `setPvpAllowed(true)` does flip what
  `isPvpAllowed` answers, though, and **must be put back** (read it first, restore it in every clean-up path): with
  PvP off every other player is a friend (`StyleOps.isFriend`), so one test class leaving it on once failed 21
  ally tests (Vibe visions, rescues, perils) that only ran after it in the full suite, and another did the same again:
  switch it on through one helper that remembers the old value and puts it back in the shared clean-up (`NewHero.pvp`).
- **Tests that check a charged cost** must work it out with `AbilityRanks.energy`, not read the balance table
  ([kit-design.md](kit-design.md), "Stamina: how it is built"). `PlayerProgressionService.getLevel` is the power's tier (1 to 5);
  the unlock check uses `getPowerLevel`, and tests set it with `setPowerLevel`.
<!-- from Between Heartbeats and the passives of a power since taken out, November 2026 -->
- **A mob's blow on a player scales with difficulty.** `mobAttack` is changed by `Player.hurt` before any of our hooks
  see it, so an exact number from it depends on the test world. Use `generic()` (no attacker) for an exact check, or
  compare two equal blows (Grounded's test: a powered foe's 10 lands at four fifths of a plain foe's 10).
- **Time anything in a run by the run's own clock.** A spawned helper entity's `tickCount` did not advance in the
  test world (Between Heartbeats' illusions), so a window measured on it never opened.

## Letting chance look for faults

What found faults that reading three times had not (the sweep of December 28, 2026). Each is an hour's throwaway test:

- **A monkey on every screen:** a real client opens each of our screens and clicks, drags, scrolls and types at random spots,
  thousands of times, with a printed seed. It found the Suit Fabricator crashing on a suit's tab with no piece chosen:
  `List.of(...)` throws on `indexOf(null)` and `contains(null)`, where an `ArrayList` answers -1 and false. Ask for null first.
- **Every payload there and back:** fill each record with random values, encode it, decode it, compare. Then send the ones a client
  may send to a real server. Out-of-range values that come back changed are not faults; an exception with values the game makes is.
- **Everything saved:** fill every `SavedData`, block entity and entity by reflection, save, load, compare. What differs has to be
  something that is not meant to be kept.
- **Skill trees:** buy at random until nothing more can be bought, at random levels: points never below zero, never two versions of
  one move, never more capstones than the level holds, and every node bought at least once.
- **Every block with every tool:** a block a player can hold has to come back with some tool.

Three of these stay in the suite (December 29, 2026), and cost a minute:

- **`newpower/AnyOldHowGameTests`:** for every power on the kit, 400 ticks of any key, any way, at anything, Supers and all, with
  foes and a friend about. Then the power is taken away, and nothing of it may be left: no cast, no hold, no attribute, no weight,
  mind or voice missing, no saved flag. Twice each, by seed; the second time there is somebody else to fight. It found a server
  crash the first day (a pack hit by somebody unseen).
- **`newpower/Wire`:** a `NewHero` made as a real player sends every packet through its codec: written, read back, written again,
  and the two compared. Single-player never does any of that, so a payload that can't be read only fails on a server.
- **`uitest/AnyOldHowPreview`:** the same keys in a real client (`tools/anyhow-preview.init.gradle -Ppowers=a,b -Pseed=2`), for
  what only drawing can break: the run fails if a piece failed to draw.

## Two powers at once

`newpower/PairSweepGameTests` makes a test for every two of the ten new powers, as friends (`newpower.pair.shade.with.entropy`)
and as enemies (`.against.`), for each of the sixteen remade ones with the next of them and with one of the new ten, and for every
power with itself. Both know their whole tree; every core move on every press, every active skill and all three Supers
of both are dealt out in turn, one on top of another, at six armoured foes and at each other, with a shot in the air now and
then. Then both lose their powers. Nothing about any one move is checked, only that nothing broke: no crash, no friend hurt by
a friend, and every body as free as it was found (no hold, no missing weight, mind or voice, no attribute left behind). It
takes about a minute and a half, and runs in the full suite.

- **Some pairs, or many deals.** `HEROES_PAIRS='.*shade.*' HEROES_PAIRS_TIMES=5 py -3 tools/test.py PairSweepGameTests` plays
  only the pairs whose name matches, five times, each dealt another way. `tools/test.py` can't pick a made test by its name.
  `HEROES_PAIRS_EVERY=1` makes every two of all twenty-six (702, about 16 minutes), for after a change to something they all share.
- **A test's players are not ticked by the world,** so an effect on one never runs down: `free` leaves out what an active effect
  does. And the arena's edge isn't ticking unless it is asked for (`LoadedGround.hold`): a mob thrown there kept its cold for ever.
- **Some of it is chance** (creatures, and the world's own dice), so a pair that crashed on GitHub may pass here: play that one sixty
  times (`HEROES_PAIRS_TIMES=60`, 4 s each). A crash's verdict lists the mod's own lines in the stack, each once: for a stack that
  overflowed, that is the loop.
- **Each pair logs one line,** `PAIR <name>: cast …, refused …, harm …, left …, blocks …`. Read it as well as the verdict:
  `blocks {air>stone at …}` and `left {…}` are what the two of them left lying about. ` for now` is a hole or a block that is
  still going to be put back.
- **Run it after touching anything two powers share:** `Captives`, `Casts`, `TemporaryBlocks`, `Together`, `Allies`.

## Arenas and mobs

<!-- from the five new powers together -->
- **A field outlives the test that made it.** `lightningChargesAMachineItLandsOn` failed only on GitHub, where a sweep's Blackout ran
  just before it: its pulse was still over the plot. Whatever needs a working machine calls `GridDisruption.clear()` first.
  A storm stays for a minute too, and hides the sun. A test that lets any power loose ends with `NewHero.fair(level)`,
  which clears both.
- **The plot next door is still there.** Two tests passed alone and failed only in the whole suite, and in both the power was
  right: a village test's bell stood within 64 blocks, so The Whole House rightly refused to lift a house "in a village"
  (`HeavyFixture.leaveTheVillage`), and somebody's blocks hung over the plot, so there truly was no sun on it
  (`ShadeGameTests.openSky` clears them and logs what they were). A test about villages, homes or the sky makes its own
  surroundings first, and a refused move's failure says why (`NewHero.told`).
<!-- from rescue awakenings -->
- **Test arenas have a lid.** A game test's arena is boxed in barrier blocks, ceiling included, unless the test sets
  `skyAccess = true`; anything that checks for open sky (Flight's awakening) needs it. Heightmaps count the lid too, so
  anything that finds the surface from one (a meteor landing on water, `Starfall.open`) reads the barrier as the top
  without it (`MeteorGameTests.pool`). The `rewind_empty` floor is at relative y=1, so stand players at y=2.
<!-- from Geokinesis -->
- **A power that runs further than twelve blocks needs a field.** `RedshiftFixture.field(h, heroes...)` stands each hero on open
  ground far from every arena, with loaded chunks a hundred blocks both ways, before the test's first tick; `leave(h)` lets
  them go. In an arena the barrier walls stop a pass, and it looks like a bug in the move.
- **Test gotchas.** `rewind_empty` is 12 × 6 × 12 with a barrier lid, so anything above y = 5 needs
  `skyAccess = true`. No-AI mobs never land: set `setOnGround(true)` for anything that checks `onGround()` (Pile Driver,
  Grasp from Below). Fill stone under an arena's floor (y = 0 and −1) before burying anything there.
<!-- from Invisibility -->
- **Test gotchas.** No-AI mobs ignore velocity (assert on `getDeltaMovement`, or use a mob with AI such as a pig),
  and the `rewind_empty` arena is 12 blocks across: entities placed beyond it sit in unloaded or solid ground.
- **A mob's own attack is scaled by the test server's difficulty.** Use generic damage when a test needs exact numbers
  (`TakedownGameTests`).
- **Mark test mobs as already rolled.** Gifted rolls make a test random: mark test mobs `ROLLED` and give test villagers a
  null gift ([gifted-mobs.md](../../.claude/skills/minecraft-bosses/references/gifted-mobs.md)).
- **A mini-boss only takes a player's blows.** Anything else is capped at 3 a hit, so kill one in a test with a player's
  blow.
- **A new dimension must be listed for tests** in `src/gametest/resources/data/minecraft/worldgen/world_preset/flat.json`,
  or `server.getLevel(...)` returns null there.
<!-- from fixing main's CI, December 2026 -->
- **Running a failed part again on GitHub** (`rerun-failed-jobs`) leaves both tries' results, `results-6-try-1` and `-try-2`; "Every test" counts
  each part's last one (`tools/test.py`, `last_tries`). Until January 2, 2027 both had one name, and a part that had passed could still be tallied as failed.
- **Tests that fail only in CI's big run (no re-run there).** Eight failed on main at once; the causes, to check first:
  - *A key moved and the test still presses the old one,* or a number it hard-codes changed (Freeze went to
    Shift + H; slowed time's rate is `TimeGeometry.interval(0)`, not 7). Read the numbers from the geometry class.
  - *Neighbouring tests' players are in range.* An operation that looks for players 32 blocks round is alarmed by the
    next test's: give it its own audience (`Convoy.only`, as `CompanyDroneGameTests` and `CompanyNoticeGameTests`).
  - *A real villager's brain acts within a few ticks:* it claims a bed (give it back with `PoiManager.release` and erase
    `HOME` just before counting, `PopulationGameTests`). Turning its AI off instead removes it from the town's count.
  - *A town placed inside 64 blocks (`Villages.RADIUS`) of the action* already holds anyone standing there: put a
    stand-in town 100 blocks off (`CampGameTests`).
  - *Ground not yet entity-ticking on the test's first tick* under load: ask again each tick for a while and fail with
    which condition said no (`anEscortWhoseChunksUnloadIsLostNotBeaten`).
  - *Something outside the test's 12 blocks.* Only the test's own area is force-loaded (entity-ticking); a block or bell a
    few blocks past it is in a chunk that is loaded but not ticking whenever the run's origin puts a chunk border
    there. Keep what must tick inside the 12 blocks (`TownMergeGameTests.meadow`).
    A mob put into a chunk that hasn't loaded at all is found by nothing, so it isn't frozen, counted or hit: a dome's
    mobs 18 blocks out failed `main` once, and a villager two blocks from a bell in the next chunk ("8 and 1: 8 0") a
    pull request. Name every spot a test uses past its arena, where people stand included, with `harness/LoadedGround.hold`.
    The runner lets go of forced chunks after each batch; a test's own listener that does it runs after the next batch
    has started, and takes that one's ground (the run hangs).
    It lets go in the test's own level only. In the End, don't force ground under a running fight: the fight holds the
    island and drops the same tickets as it ends, and a chunk left on the forced list with no ticket can never be held
    again, so a later test waits for it until it times out. Wait for the fight's own hold (`EndPartyGameTests.ground`). Where no fight
    runs, force it and then wait with `LoadedGround.ticking`: forcing alone wakes nothing yet, and 70 ticks were over in a tenth
    of a second, so now and then the End's black hole passed a pig by (`HoleEatGameTests`).
  - *Waiting in ticks for land that other threads make in their own time.* A run goes past 3,000 ticks in well under a minute, and
    Peter's barn waits for all of its field and the way to it before it goes up: `theConsoleEndsSupperAndClearsTheBarn` gave up on it
    once on GitHub and never here, at the same spot, where the wait is 45 ticks. Hold the land first, so it is made there and then
    (`FirstTownTestSupport.barnLand`, `Told.barn`). Its failure says now which chunks were still missing (`FirstTownTestSupport.barn`).
  - *Measuring a foe long after the move.* Its own mind walks it off: a pulled Pillager landed 3.7 blocks out at tick 19 and
    had strolled past 5.8 by tick 40. Note where it is on the tick it lands (`AuroraGameTests.pullTearsAnArmouredFoeLooseOnItsBeat`).
  - *A move that waits for far ground itself.* A breach finishes opening only once its far mouth's chunk is ticking, some 60
    blocks out, and a 60-tick test ran out first on GitHub. The move holds that ground; the test pumps it in with
    `LoadedGround.ticking` before its clock runs on (`VibeBreachAngleGameTests.aBodyIsCarriedThroughASlantedMouth`; the
    upward breach in `VibeCombatGameTests` ran out of its 200 ticks the same way).
  - *Another world with nobody in it.* A level with no players in its list and no forced chunks stops running its blocks and
    entities after 300 ticks, and region tickets and a test's own players don't count. A block entity put there never even
    gets its `onLoad`. It passes alone, and fails in a full run whose earlier tests left that world empty: call
    `resetEmptyTime()` on it every tick (`FieldGameTests.Ground`).
  - *Light read a few ticks after a block changed.* It is worked out on another thread in real time: under a fresh roof
    `canSeeSky` said open sky for up to 45 ms here, and longer than a 5-tick wait on GitHub. Call `LoadedGround.lit` with the
    changed blocks first (`SolarFlareGameTests.theHeatBurnsOnlyThoseInTheOpenByDay`), whether it reads sky or block light. Counting
    ticks doesn't help: a test's ticks run as fast as they can, so 80 of them passed in under a second while Noonday's lamps
    took 0.4 s on an idle machine (`OutpostGameTests.everyRoomOfTheBureausCanBeReachedAndIsLit`).
  - *Things a structure put down, counted at once.* Pictures and stands of a town placed in the same tick are in the level, but
    `getEntitiesOfClass` sees them only when their chunk has let its entities in. `LoadedGround.until(level, () -> count >= n)`
    waits for that in real time (`FirstTownGameTests.theFirstTownStandsAsItWasChosen`).
  - *Land the server is meant to make while it goes on ticking.* A game test's ticks don't wait for one another, so 1,200 can be over in a
    second or two, before the threads that make land have had any time. `LoadedGround.giveItTime(h)` makes each last 20 ms
    (`NewWorldGameTests.landIsThereOnlyOnceItIsMade`).
  - *Something another test left hanging over the plot.* Plots are a few blocks apart, and the game clears twenty blocks over the one it is
    about to use. Tests with `skyAccess = true` get everything over them cleared (`harness/OpenSky`), and the log names what was there.
  - *Something the whole world has one of,* counted up by another test. The hilt a test held was already an old one, because a test before
    it had handed one out. Set it to what the test needs at the start and put it back at the end (`ShopDoorGameTests.thereIsOneHilt`).
  - *A random start that a short timeout doesn't cover.* A convoy drone starts its circle at a random angle and takes
    ~350 ticks to go round; a 200-tick test failed whenever it began on the far side. Give it the whole cycle.
  - *A failed test that never cleans up* breaks the next one: `succeedWhen` that times out skips its cleanup, and the
    convoy it left took the escort test's ground. For long waits use `onEachTick` that cleans up and calls `h.fail`
    itself before the timeout (`aConvoysDroneSeesWhoeverComes`).
    In a sequence, a `thenExecute` that fails ends the test on that tick: no later step runs, nor a `runAtTickTime` set
    for just before the timeout (only a `thenWaitUntil` is tried again until then). Hand the clean-up to
    `harness/OnFailure.run(h, ...)` as you make what needs it, as `FrozenCityGameTests.crosser` does. One failed way-back
    test used to leave its player listed and its trip running, and failed 47 of the 63 tests round it.
  - *A boss choosing for himself.* Sylar picks his moves at random, so a test of something else in his fight fails now
    and then: `atTheStabTheOwnerKneelsAndHolds...` failed one run in ten when his Throw took the kneeling holder off the
    ground ("Still for a moment, they kneel again"). Call `FrozenCityGameTests.quiet()` once his fight is on.
  - *The story moved on by the console.* `RebornAdmin.to` turns all three masts past the night at the third one, and nothing turns them back, so a later
    test found Noonday under a dome. And past
    the quiet nights Guynorman's lab is broken up once it is loaded: the next test's story had forgotten that, and four of his lamps were gone. A story test puts back what it found (`reborn/Found`, held by `BeamGameTests.Told` and `NoonGameTests.Story`).
  - *Passing for another reason.* The keeper's test asked only that somebody was hurt in the end. He had called Endborn up the light instead of reaching, and they
    had usually hurt them by then, not always. Assert what he is doing as well as what came of it.
  - *Judging one random draw.* Where a falling town is torn is chance, and one fall in twenty leaves a corner nearly bare:
    ask it of many draws from fixed seeds (`GreatBuildGameTests.tornAllOver`).
    The same of a limit set just under what one draw gave: half of the time a house keeps 71 of a hundred columns on its own ground, and at least 48 (400 falls),
    and a limit of 55 failed one run in forty though nothing hung. Draw it a few hundred times before choosing a limit, or ask what must always
    be so: that as much rests as should (`LandingGroundGameTests.nothingHangsOffACliff`).
  - *A question chance didn't ask.* "She was offered a taken place, and refused it" needs her to be offered one: forty random places
    were all clear once in CI. Draw again until the case comes up, to a deadline, and check the rule on every draw
    (`SitingGameTests.aDungeonGoesWhereNothingStands`).
  - *A village's houses go up wherever chance puts them.* One time in seven its second went so close to its first that a bigger house no
    longer fitted there, so "it could be made bigger" failed though no player's home was near. Ask it before the others are built
    (`PlayerHomesGameTests.aVillageBuildsNothingAtAPlayersDoor`).
  - *Put right a tick too late.* What the game asks once a second is asked in the tick a test sets up in, one time in twenty. A player set down at Guynorman's
    door was turned away from his note in the next step, and in a town that faces south they had read it by then. Set everything up before the test
    lets go of the tick (`NoonGameTests.heHasGoneToLookForHer`).
  - *What a map saves, compared as it was written.* A map read back writes its entries in another order. Compare what is in it (`PlayerHomesGameTests.kept`).
- **Five more ways CI differed from this machine** (December 21, 2026: no green build on GitHub since December 17, while
  every full run here passed):
  - *Two listeners on one event run in another order there.* `@EventBusSubscriber` classes of equal priority register in
    the order their files are listed, which differs between Linux and Windows, and so between a jar and a dev run. On
    GitHub `Mercy` ticks before `GiftedMobs`, here after, so `nullifiedItFightsWithASwordOrRuns` failed every build there
    and never here. If the order matters, make the code right for both, and have the test call the other listener itself
    (`Mercy.tick(g)`) so it is staged on every machine. The order is in `debug.log`
    ("Subscribing @EventBusSubscriber class"). It can differ between two GitHub runs too: a listener that calls the event
    off hides it from the ones after, so a check that something drops nothing asks `isCanceled()` as well as for an empty
    list (`CampGameTests`: a camp's blocks are borrowed ones, and `CryoEvents.drops` calls those off).
  - *Ticks are no clock.* The server runs them flat out: 18 ticks took 53 ms on GitHub. Nothing on another thread can be
    waited for in ticks. For a worker, wait on its own answer in real time, with a limit (`DiscordLinkGameTests.await`);
    a player added with `addNewPlayer` loads the chunks round them in the background, so they may not be there yet.
  - *What the mod keeps by chunk is split when the test sits on a chunk's edge.* Count every chunk the test touches
    (`blocksRememberWhoChangedThemAndAReadShowsIt`).
  - *A villager or monster can be born gifted.* One villager in twenty is, and a speedster or time traveller keeps up with
    slowed time (`TemporalMobTime.perceives`): "one tick in three: 1, 3". Before adding one whose nature matters, call
    `GiftedVillagers.give(villager, null)`, or put `GiftedMobs.ROLLED` on a monster.
  - *A shape that is exact on paper* (a 45 degree line meeting a wall on a whole number) goes either way with the world
    position. Aim a test off the joint, or make the code settle the tie and test the tie itself.
- **Replay CI's run here.** Vanilla starts the tests at a random spot within 15 million blocks, so which test meets a
  chunk border (or a neighbour) changes every run, and CI's failures may not show here. Every test writes its position
  (`AT name x y z`) to `build/test-run-world/test-results.txt`. A CI failure's message gives its position: CI's origin =
  that position − the same test's `AT` position + this run's origin (vanilla logs "tests are now running at position").
  Write `x z` to `build/test-run-world/test-origin.txt` and run `py -3 tools/test.py --all`: the harness seeds the level
  so the run starts there (`TestRunHarness.seedFor`), and the whole layout is CI's. Only `--all` keeps the layout (a
  filter changes it); delete the file afterwards. Don't replay near 0, 0: the bunker is built at world spawn and the
  test grid overlaps it.
- **Stopping a mob means its strafe too.** `getNavigation().stop()` leaves `MoveControl.strafe` set, and a circling
  renegade then slid out of a crouching player's Mercy reach; `GiftedMob.standStill` stops both.

## TaCZ guns in tests

- **TaCZ times shots in real milliseconds.** The game-test server runs ticks as fast as it can, so every shot comes back
  `COOL_DOWN`. Tests that fire real guns hold each tick to 50 ms (`WeaponGameTests.realTime`). An armor stand is a good
  test shooter: living, no AI, fires exactly where it is pointed ([weapons-and-dampener.md](weapons-and-dampener.md)).
- **"Out of range" has to be far out of range.** TaCZ sends every bullet off at twice the speed in its gun's file
  (`GlobalBulletSpeedModifier`, 2 by default), so the Nullifier's rounds last some 90 blocks, not 50. The Longshot's test
  had them "fall short" of a pig at 64, where they passed under its feet by a finger's width: one in eight hit it, and the
  test then failed now and then, with a message about the other gun. Both pigs now stand 100 blocks out.

## Tests to read before writing your own

| Need | Copy from |
| --- | --- |
| A player in the player list | `RegenerationGameTests`, `TelepathyReworkGameTests` |
| Two players and a carry | `RescueGameTests.carriable` |
| A hurtable test player | `SpaceTimeSkillsGameTests`, `QuakeReworkGameTests` |
| Voice-chat routes without audio | `TelepathyReworkGameTests` (`nearVoices` shrinks the range to five blocks) |
| Every blueprint placing cleanly | `BlueprintPlacementGameTests` |
| Every balance entry being a real action | `PowerBalanceGameTests`, `BalanceDumpGameTests` |
| Gifted mobs, raids and moves | `GiftedMobGameTests` (`GiftedMob.land`, `Renegades.hurry`) |
| Every class Ultimate, cast for real | `UltimateGameTests` (a `@GameTestGenerator`, one batch per Ultimate) |
| A real player that area searches can find | `new NewHero(h, power, level, true)` (`addNewPlayer`, then `removePlayerImmediately`) |
| A scene of the new world's story, start to end | `ShipGameTests.Aboard`, `NoonGameTests.Story`: a list of steps, each tried every tick until it says yes, and one `close` that puts the world back |
| Something that needs a custom dimension | the game-test server loads only the vanilla dimensions, so anything that has to open one of ours refuses there. Plant the state it would leave (a map entry, a saved-data record) and test what reads it |
