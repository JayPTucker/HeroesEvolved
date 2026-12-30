# The new world's powers: notes for agents

The ten power sets of 2.0 ([2.0-plan.md](../2.0-plan.md), section 5) share one kit, built once with Aurora as its first
user and Sunborn and Worldwalking after it (December 2026). Building the next means one subclass or one class of each
thing below, never a second system. The powers' own notes: [aurora.md](powers/aurora.md), [sunborn.md](powers/sunborn.md),
[worldwalking.md](powers/worldwalking.md), [redshift.md](powers/redshift.md), [heavyweight.md](powers/heavyweight.md),
[shade.md](powers/shade.md), [overgrowth.md](powers/overgrowth.md), [entropy.md](powers/entropy.md),
[duplication.md](powers/duplication.md), [mirage.md](powers/mirage.md).

**Designing** one (the plan, its moving sketches and its tree, which the user reviews before any Java) has its own guide:
[tools/effect-sketches/README.md](../../tools/effect-sketches/README.md).

Part of the notes for coding agents: start at [AGENTS.md](../../AGENTS.md).

## What sets them apart

- `newpower/NewPowers` is the list, and the answer to "is this one of them" (`is`), its Level (`level`), how far the
  body has grown (`growth`: 0 to 3 at Levels 1, 10, 20, 30) and how much its moves have (`grown`).
- **They climb to Level 30** (`PowerLevels.NEW_MAX`, `PowerLevels.top(power)`); the old twenty stop at 20. A point a
  level past 20 makes 33 in all, against about 54 for the whole tree. The stage from 25 is **Ascendant**.
- **They are a pool of their own.** `ModAbilities.rollable` says no to every one of them, so nothing of the old world's
  (its Eclipse, the Formula, gifted villagers, retired-power swaps) can hand one out, and nothing of the new world's hands
  out an old one (`NewWorld.barred`). The new world draws from `NewPowers.DRAWN`: the other nine, without Worldwalking, which
  only ever goes to its bearer ([worldwalking.md](powers/worldwalking.md), "How it wakes"). `IN_DEVELOPMENT` is empty.
- The Guide's Gifts pages leave them out: its writer never knew the new world.

## How they wake

The player's page is [the-new-world.md](../the-new-world.md#a-new-power). Five classes in `newpower/`, and a scene for each of five:

| Class | What it answers |
| --- | --- |
| `Draw` | Who gets which: what the console set, then the main ones (`NewPowers.FIRST`: Redshift, then Aurora, then Sunborn; the marked first), the rules about old powers (`NEVER`), no repeats while one is free. Nothing but the rules, so a test can deal it three hundred hands |
| `Choices` | What an operator decides: a power set for somebody, up to four marked players, clearing both; and how the main four stand, for the menu. By UUID, so for someone who isn't here too. The menu's requests and the commands all come through `AdminService.CHOICES` |
| `SleeperData` | What was drawn for each player, when it was put in them, whether it has woken. Saved with the world |
| `Sleepers` | The one place that asks: who is `owed` one (crossed with a power, whenever that was), who is `without` (an Eclipse's), when it wakes by itself, and the console's sleep, wake and forget |
| `NewPowerWokeEvent` | Posted once for each player ever, when their first new power's scene is over. **Anything that should follow someone's first waking listens to this** and asks nothing else |
| `intro/AwakeningScene` | A power's own waking (Heavyweight, Shade, Overgrowth, Entropy, Duplication, Mirage), on the ordinary session: `begin`, `charge`, `release`, `after`, `over`, its shots, and `can`/`needs`. `Who.danger()` is false when nothing was wrong |

**Redshift, Aurora and Sunborn have no scene here, on purpose.** They had one each for a day; the user scrapped them (December 22,
2026) because Chapter One's story wakes those three: Redshift at the girders, Aurora and Sunborn together at the tracker. Don't
build them another. For whoever the story doesn't wait for they wake by the same two rules as the rest, through the plain
`awaken` each was built with (`PowerIntroService`'s switches). **What keeps a power asleep for the story is `reborn/Holding`,**
asked in two places: `AwakeningService.answers` (every danger asks it) and the top of `Sleepers.wake` (the dawn). It lets go by itself
after some nights ([reborn.md](reborn.md)).

**Adding another** (all ten are in): one line in `NewPowers.DRAWN`, one in `intro/AwakeningScenes`, an intro
`Spec`, and `Danger.SOLO_ONLY` or its reach (`Danger.reach`) for whom it answers. The rules about who never draws them are already in `Draw.NEVER`. The tests that go round the powers
pick them up from `DRAWN`.

- **Draw for everyone at once.** Whoever lands first would otherwise pick from more than the rest, and somebody with a rule
  could be left with nothing. `Sleepers.drawTogether` includes those still in the hole; what is drawn is kept for them.
  Nobody has seen a kept power, so when one more person is there to draw, all who haven't had theirs yet draw again: the
  marks and the order decide who gets the main ones, not who fell into the hole first.
- **The main four** (the user, December 2026) are `NewPowers.MAIN`. Worldwalking is never drawn: ask `Bearer.heir` whose it
  is. Somebody must have Redshift (it saves Lily in Chapter One), so a former speedster takes it when nobody else can.
- **A power that moves leaves the one it slept in** (`Sleepers.takeBack`): they are due another (`Sleeper.again`), and someone
  who is away loses it as they join (`Sleeper.taken`, `Sleepers.login`, before `PowerOwnershipEvents` claims anything).
- **Ask `NewPowers.drawn(x)` and `main(x)`, not `DRAWN.contains(x)`.** "What is set for them" is null for nearly everyone, and a
  list made with `List.of` throws when asked for null: it would have stopped the server at the first landing.
- **A scene can't lean on a skill.** Whoever has just woken has learned nothing, and a move's helper often asks for its node
  first (Aurora's `Pull.strip` took no iron off anyone). Give the scene a call of its own, and test it on someone with an empty tree.
- **Nothing changes once it has woken.** `Choices.awake` asks the player, or their save when they are away. Only an admin moves
  one then, or lets a second player have it (`admin/PowerMove`, [guidance-and-admin.md](guidance-and-admin.md)).
- **A rule must never cost anyone a set while there is one for them.** Dealing one by one can hand the last person the one
  thing they mustn't have, so `Draw.match` lets an earlier one swap.
- **Ask who still has it, not who owned it.** A power taken from someone goes round again: `PowerOwnershipSavedData.holds`
  looks at the player, or at their save when they are away.
- **The scene is one, the danger is part of it.** Write it with the blow (`intro/Assailant`: it steps up and swings on the
  tick you say; an archer's arrow arrives then), then see what is left of it with nobody there.
- **What a scene does to them mustn't be undone by the power's own rules.** Every move asks whether it may go on; a cast
  begun by an awakening answers yes for itself (`Casts.Cast.loose`).
- **Nothing falls, or is said to, before the new world's Eclipse** (the user, December 2026). Starfall is the old world's, has no
  switch there and doesn't follow the Eclipse; `NewWorldEclipseGameTests.nothingFallsAndNothingIsSaidTheNightBefore` holds it.
- **The Formula wakes none of them** (the user, December 2026; [formula.md](formula.md)): `FormulaService.inert`.
- **Which sun?** `data/EclipseSky`. Every question about an Eclipse takes one, or a level; the old world's answers are
  what you get if you don't say.

## The shared kit (`newpower/`)

| Class | What it is |
| --- | --- |
| `Press` | "One key, many moves." `Press.of` reads the body at the press: dodge, sneak, air, sprint or tap. Holding can't be known at the press, so a move starts its plan at once and asks `Press.held` at `Press.HOLD` ticks |
| `Casts` | Everything running is a `Casts.Cast`, told its age each tick, so the server acts on the tick the drawing shows. It ends with the power, the caster or the level |
| `Reserve` | The resource on the body, its glow, and the Overcharge ("surge"): free moves, then growing harm after `safeTicks`, then spent. One subclass per power (`Lodes`, `Daylight`, `Shards`, `Bark`). Drawn by `client/ClientReserves`, whose rings sit at the top left. **Its own service must tick it** (`X.X.tick(server)`): Superspeed's and Telepathy's weren't, and their overcharge never ended (`ReservesTickGameTests` now checks every one) |
| `Captives` | Bodies tied, hung, held or dazzled. Never `setNoAi`: they are told to stay each tick, and a blow they try to land is refused. A boss is only slowed. **Every hold is its owner's own,** because two players hold one foe all the time: a move that ends calls `free(t, p)`, and only being thrown, carried off or rescued calls `free(t)`, which looses everybody's. Ask `bound` or `is(t, how)`, not `of(t).how == …`: `of` is only the firmest. Being dazzled is no hold, and freeing never cures it |
| `Lent` | What a move takes off something while it has it: `WEIGHT`, `VOICE`, `WILL`. `take` and `back`, never `setNoGravity`, `setSilent` or `setNoAi`: Minecraft saves all three, so a mob held when its chunk unloaded came back floating or mindless. To note how something was, ask `without`, or what is only borrowed is written down as its own (a player picked up by a flyer in the middle of `PowerCombos.hover` was given that back for good) |
| `Shots` | Shots meeting a field: found, and turned along its face |
| `Soaring` | Getting around on a double tap of Jump: Field Surf and Sunflight are two `Kind`s of one ride |
| `Techniques` | Hidden techniques, found by doing and kept with the power's move counts |
| `Together` | What the 44 reactions share: which pairs meet (`meet`), the nearest friend with a power (`near`), and telling both players the first time (`did`; `found` for one of them). See the next section |

## Where the reactions between the five live

Player's page: [new-power-reactions.md](../new-power-reactions.md). Each lives with the power whose insides it uses most
and is **called from that power's own moves**: nothing looks for them on a timer. All ten are drawn by
`client/effects/setpiece/TogetherArt` (pieces `TG_*`), tested by the four `*TogetherGameTests`, and photographed with
`-Ppower=together`.

| Reaction | Class | Who calls it |
| --- | --- | --- |
| Wait for It | `heavyweight/WaitForIt` | `redshift/OpenRoads` as it carries a Heavyweight |
| Hold That Pose | `shade/HoldThatPose` | `shade/Underhand` |
| Before You Know It | `overgrowth/BeforeYouKnowIt` | `redshift/Run` (running by) and `redshift/Arrival` (the light coming home); `Plant.payload` asks it how old a plant looks to each viewer |
| Stripped | `entropy/Stripped` | `entropy/Handprint`, then `redshift/Arrival` |
| Look Up | `shade/LookUp` | `shade/StayPut`, then `heavyweight/Throws` |
| Growing on Me | `overgrowth/GrowingOnMe` | `overgrowth/Tree` and `heavyweight/TakeHold`; `Load.Held.grows` is the tree on a load |
| Tread Lightly | `entropy/TreadLightly` | `heavyweight/Burden` on each footfall |
| Pushing Up Daisies | `overgrowth/PushingUpDaisies` | `shade/StayPut`; `Shelter` says whose tree a place is under |
| Moth-Eaten | `entropy/MothEaten` | `entropy/Handprint`; `Marks.HOLED` tells clients whose shadow has holes |
| Come Up Roses | `overgrowth/ComeUpRoses` | whatever breaks an old thing (`entropy/Places`, `Surfaces`); a rose knocks through `entropy/Ruin` |

**Duplication and Mirage meet every other one.** Duplication keeps its side in one class, `duplication/Reactions`, which the
others ask from their own moves ([duplication.md](powers/duplication.md), "With the other nine"); Mirage keeps its own in
`mirage/MirageReactions`, which mostly looks at what stands near a lie ([mirage.md](powers/mirage.md), "With the other
nine"). `Together.meet(a, b)` says which pairs do anything: every one but Aurora and Sunborn.

**The seventeen older ones** (Aurora, Sunborn and Worldwalking with the rest) have no class of their own: each is a line or
two in the move it happens in, found by searching for its id in a `Together.did(...)` call:

| | Redshift | Heavyweight | Shade | Overgrowth | Entropy | Worldwalking |
| --- | --- | --- | --- | --- | --- | --- |
| Aurora | `express_line` | `drawn_to_it` | `glow_in_the_dark` | `flying_seeds` | `rust_belt` | `bring_it_here` |
| Sunborn | `carried_away` | `too_hot_to_handle` | `long_shadows` | `full_sun` | `bone_dry` | `in_every_window` |
| Worldwalking | `right_through` | `twice_as_hard` | `evening_light` | `through_the_cracks` | `years_go_by` | |

**A reaction nobody is told about is a reaction nobody finds.** Those seventeen worked for a week before anything named them:
a player only saw their shot come out of the wrong seam. So every new one goes in `Together.ALL`, gets its two lines in
`en_us.json`, calls `did` where it has really happened (not where it might), and has a test that ends in
`NewHero.bothTold`.

**Two powers on one foe, one block or one tick** is where the bugs are, never in either power alone.
`PairSweepGameTests` plays all 45 pairs of the new ten, and the remade ones, friends and enemies: [testing.md](testing.md), "Two powers at once". What it found:

- **Walk a copy of any list a hit can add to.** A hit can set off the other power's move, which throws something:
  `Casts.Hurled.tickAll` walked the list itself, and the server stopped.
- **Whoever ends a hold ends their own** (`Captives`, above). One player letting go once freed the other's captive.
- **Ground is shared.** `cryo/TemporaryBlocks` owns everything that is only there for a while or only gone for a while. Ask
  `isTemporary` before taking, growing or copying a block; nothing it placed ever drops (`CryoEvents.drops`); a fence that
  changed shape, or earth that greened, is still its block (`still`); and grass that died under it comes back (`TURF`).
- **A block that nobody took up is a copy.** `Load.set` builds for good only when the load has a `hole` to keep.
- **A friend's penalty is a bug.** Shade's dusk dimmed every Sunborn's beam; `Dusk.dims(by, body)` asks whose it is.
- **A question must not do anything.** "Is this a foe" is asked inside `getEntities`, while the world walks its own list, and inside
  vanilla's goals. Three of ours did something then and stopped the server, or could have: a twister that counted who it had spared,
  whoever carries somebody letting go of them, and a pack told to forget who hit it in the middle of asking who hit it. Collect
  first and act after, or leave it for the tick (`TornadoWind.storm`, `EntityCarryService.holding`, `InvisibilityService.search`).
- **An answer must not be answerable.** Two Heavyweights with their hands open caught each other's answer to a catch until the
  server ran out of stack (`GotIt.Ready.answering`), and a burst that lit everybody still standing opened whoever it had just put
  out, whose burst lit the first again (`Embers.ended`). So a counter's own blow can't be countered, and the end of a chain leaves
  alone whatever could start it again. `StyleHits.hurt` stops 32 blows deep whatever happens, which saves the server and not the
  fight. A power is played against itself in the sweep too: a mirror match, or a mimic, is where the same answer meets itself.
- **Losing a power ends everything of it,** Supers and Signatures too (`ExpansionSkills.forget` calls `Signatures.forget`).

Another power joins by adding its class beside these and its ids to `Together.ALL`.

Evolutions are a pair of nodes with `rival` naming each other; learning one locks the other until a respec. A node with
`power_level` opens at that exact Level instead of at its tier's.

## The tree screen

`gui/CompassTree` draws a new power's tree as a compass instead of columns of hexes (the user chose it, December 21, 2026).
It only lays out and draws; what a click does and what the card says stay in `PowersScreen`. **A new power adds a
`Theme`** and, if its art is a new kind, a branch, node, middle and pointer beside the two there. Which skill opens which
follows the sketch: any earlier node in the branch is enough (`requires` is empty), except where a node builds on
another. Locked skills stay unnamed, as in every tree. Photograph it with `tools/compass-tree-preview.init.gradle`.

**Words never overlap, and no theme places its own** (the user, December 24, 2026: pages were "over-crowded" with "text
overlapping each other"). `gui/CompassLabels` places every skill's name and branch's title together, for the page's size:
each has a list of places it could go, and they move until none is on another word, a node or the middle. `CompassTree`
tries the largest letters first (`letterSizes()`, whole screen pixels) and goes down a size when they can't all fit or
cover more than `CROWDED` of the page. So a new power:

- **says how big its art is.** Its `Look` needs a case in `extent()` (how far a node's picture reaches from its middle),
  in `clear()` (half the width of a branch's art, which names stand clear of) and, if its middle isn't round, `heart()`.
- **never writes words itself,** and draws from `places()`, `ring(k)`, `rx` and `ry`, never from fixed distances: nodes
  on one ring move apart for bigger names, and rings sit at `.235 + .145k`. A branch of more than six rings (six
  different Levels) has them closer together, so art on one reads a node's own distance, `Place.radius()`, not `ring(k)`.
- **may have three branches or four.** With three (south, east, west) the middle moves up.
- **passes the check:** `-Pevery -Ppower=<power>` photographs the page at four window sizes and fails on any word that
  touches something ([previews.md](previews.md)). Then look at the photographs: a name can be clear of everything and
  still sit beside the wrong node.
- **makes one art object a frame.** Each measures the time since the last one was made. `BoughCompass` made two, so the
  second always found none gone by, and from its first day Overgrowth's page had no wood and no flowers: the word check
  passed, and the photographs looked like a sparse page, not a broken one. Hold a photograph beside the approved sketch
  (`tools/effect-sketches/<power>-tree.html`), and never explain a bare one away as "not finished growing".

## Reusable patterns

- **A drawing must end with its cast.** Pools, prisms and curtains are drawn as one long piece, so one that ended early
  (a second cast, a switched-off power) stood on in the next scene. Register it with `Cast.stands(piece, at, life)`:
  `stop()` then sends `Piece.CAST_OVER` and `SetPieceClient` fades the matching piece.
- **Bright light needs a faded edge as much as dim light.** Every hard cut found in the photographs was the brightest
  part of a shape: the ends of a boosted sheet, a hoop lit along its whole length, a falling sunbeam's sawn-off tip, a
  glow sliced by the ground. Fade the boost with the shape (`Look.open`, `.tail`, `.foot`), light a hoop only at its hem,
  bring a falling column down to a point, and give a glow near the ground its floor (`Canvas.glow(…, floor)`,
  `SunbornShapes.dome`).
- **One big cone reads as a solid.** Its outline shows whatever its transparency. From the side draw a soft band that
  widens, and only when looking along it draw nested cones (`SunbornArt.flash`).
- **Additive light vanishes on a noon sky.** Both powers draw a deeper body in the soft pass, scaled by daylight, under
  the light. Check every effect at noon and at night.
- **Your own ornaments stay out of your own eyes.** Lodes, prisms and halos that looked right in third person filled the
  view in first person: lower and widen them, shrink them near the camera, or draw them at a quarter strength.
- **Test and photograph with foes that can move.** A foe with no AI ignores velocity, so throws and pulls look broken;
  give it AI and remove its goals.
- **A foe that forgets is not a foe that stops.** A blinded or bound mob picked its target again on the next tick;
  `Captives.hunt` refuses the new target while it is held.
- **Aurora and Sunborn never react with each other,** by the user's word; their one move together is True Blue, which both
  choose ([power-combos.md](power-combos.md), "True Blue").
- **The server's copy of a real player trails a glide.** `PowerCombos.glide` moves the client; the server's body follows a
  tick or two behind. Whatever is chained after a glide starts from where the path ended (`redshift/Pass.here`), never from
  `p.position()`, or the body is jerked back. A fake player is moved at once, so no game test shows it: photograph it.
- **Read what the server can already see.** Banking sends no packet; the server sees a body going along beside a wall
  (`redshift/Bank.seen`).
- **A summoned fake player is not a friend.** `Casts.friends` finds players in the world, so a test needs a real one
  (`NewHero(…, real = true, …)`) on the same team.

- **Ask for the shade in both lights.** A tree's shade was found through `Shadows.patch`, which only exists while the sun is
  up, so a daisy never grew at night. A question about a place needs its night answer too (`Shelter.over`), and a test at
  both hours.
- **What is muted must be muted before it is sent.** `Canvas.v` wrote each vertex and then asked whether it was only being
  recorded, so a plant rebuilt while it was carried was drawn twice: once where it was, once upright. It went unseen for as
  long as recorded things stood still.
- **What sits on a body follows its pose, not its feet.** A print drawn at chest height floated behind a runner who leans.
  `TogetherArt.print` takes the same `Stride` the body is posed with and turns with its fold, tip and bank.

## Checking

- `py -3 tools/test.py NewAwakeningGameTests SleepersGameTests NewWorldEclipseGameTests` for how they wake: every scene with a sword, a creeper
  and nobody. `tools/awakening-preview.init.gradle -Pphotos -Ponly=shade -Pdanger=fight,dawn` photographs one as a strip.
- `py -3 tools/test.py newpower aurora sunborn worldwalking redshift heavyweight shade overgrowth entropy duplication mirage` (a few minutes). `NewPowerSweepGameTests` presses every move of every
  new power in every way there is and fails on any error, so a new power is covered as soon as it is on the list.
- `./gradlew runClient --init-script tools/new-powers-preview.init.gradle -Ppower=aurora` photographs every move;
  `"-Pscenes=(b03|c0).*"` picks scenes. Two powers can be shot at once: each has its own game folder.
