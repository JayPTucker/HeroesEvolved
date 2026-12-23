# Overgrowth: notes for agents

Plants that go on growing until they are picked (`overgrowth/`; art in `client/effects/setpiece/Overgrowth*`, the bark in
`client/BarkSkin`, the skill tree in `gui/BoughCompass`). Support. Built December 22, 2026, on the kit Aurora set up. What
the player sees: [overgrowth.md](../../overgrowth.md). What it shares: [new-powers.md](../new-powers.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## Where things are

| Part | Class |
| --- | --- |
| Keys, damage, what each press does, the synced flags | `OvergrowthService` |
| Rings of bark, the three buds | `Bark` (a `Reserve`); Gone Wild, picking yourself, the wooden body in `Wild` |
| Something growing, and what every kind shares | `Plant` (server), `client/ClientPlants` (client), `network/PlantPayload` |
| Everything anyone has growing: how many, who sees it, mending, picking | `Garden` |
| **Every number that follows from a plant's age** | `GrowthGeometry`, read by the server and the drawing |
| The five core moves | `Burr`, `Tendril`, `Spring`, `Hedge`, `Tree` |
| What bodies and shots meet of a plant | `GrowthSolids`, `mixin/PlantCollisionMixin`, `mixin/PlantClimbMixin` |
| Fire, axes, bone meal, crops, blows a plant answers; Cool Shade (`shaded`, which `flare/SolarFlare.exposed` asks) | `OvergrowthEvents` |
| Getting around | `Runner` (on `newpower/Soaring`, and Dandelion), `LivingBridge` (real blocks, saved) |
| Burnt land coming back | `Regrowth` |
| The other skills; the hidden techniques | `OvergrowthNodes`, `OvergrowthSkills`; `Finds` |
| Signatures and Supers | `FourSeasons`, `WoodWalks`, `OvergrowthUltimates` |
| Whips, the heaved root, Sway, Snap Back | `WillowStyle` |
| The admin console's garden row and `/heroesevolved garden` | `OvergrowthAdmin` |

## One plant, one number

- **`growth` is the only thing about a plant that changes by itself.** Height, leash, damage and blossom are functions of it
  in `GrowthGeometry`: grown at 60, ripe at 160, swollen at 260. How fast it goes up is one method, `rate`: ground, a foe
  held, being talked to, snow, the flare's last days. A new thing that hurries or slows plants goes in there.
- **The server says what a plant is and how fast it grows, and nothing more.** Each client goes on growing it alone, so a
  garden costs nothing on the wire. `Plant.tell()` sends it again when its state or its rate changes; forgetting that
  call leaves a plant that looks one age and strikes at another.
- **Age is drawn from `growth`, movement from `lived`.** A plant fed to ripeness is old and has only just come up.
- **A plant is not a block.** Foes and shots ask `GrowthSolids` about the plants near them; friends are told there is
  nothing there. Only a Living Bridge places blocks, and `Regrowth` only undoes what `hazard/Scorch` and
  `flare/FlareLand` did.
- **`counts`** marks the plants that fill a planter's rings. Extra ones (a dodge's burr, a pod's children past the limit,
  Mast Year's two spare) don't, or a planter's oldest hedge would wither for a dodge.

## The look: five rules

1. **Green is growing, bark is holding, blossom is ready.** No other colours (burnt wood is black, autumn is the Signature's).
2. **Grown, never scaled.** A tip travels along a path with its end curled up; behind it the stem thickens, bark climbs and
   leaves unfold. Withering runs the same way, from the tip back.
3. **Seed leaves show the plan,** a pair wherever something is about to be.
4. **Solid by day and by night.** Leaves and bark are lit shapes in the solid pass, lifted a little at night
   (`OvergrowthShapes.own`). Only blossom shines, faintly, and only after dark (`OvergrowthShapes.night`).
5. **Picking takes it all the way down.**

`OvergrowthShapes.stem()` draws every cane, vine, bough and root; `leaf`, `flower`, `clump` (a crown's leaves over a
lumpy shade) and `thorn` are the rest. `tools/effect-sketches/overgrowth.js` has the same shapes to try things in quickly.

## How their body moves

`OvergrowthMotion` bends all 51 gestures; arms in `client/OvergrowthPoses`, on the same beats. The feet stay where they were
put. Four families: **the sow** (underarm from the hip, the hand opening low), **the reach** (a long lean out through the
open hand, then the pull comes from the back), **the bend** (over like a branch, one beat at the bottom, back faster than
it went) and **the pick** (both hands close and pull up to the chest).

## Reusable patterns

- **Drawing a garden is affordable because most of it stands still.** `OvergrowthPlants` builds a plant that isn't moving
  into a `Canvas.Recording` a few times a second and plays it back every frame, bent by the wind. Only what is on somebody,
  or walking, is built each frame. Copy it for anything detailed that mostly stands.
- **A solid that lets friends through** is one RETURN inject on the collision shape, asked by body (`PlantCollisionMixin`,
  as Worldwalking's old land). Both sides must answer alike: the client's own player asks `ClientPlants`, which is told by the
  server whether each plant stands in this viewer's way.
- **Ground to stand on only from above:** crowns, boughs and Runners are solid to feet that are over them and nothing to a
  head that comes up under them, so nobody is caught inside a tree that grows round them.
- **`Soaring` can carry what isn't flight.** The Runner uses its keys, camera and network, and its own end is always in the
  ground: it stops at the end of its reach and roots again wherever it touches down.
- **A box inside a crown reads as a crate.** The first clumps were a dark box with leaves round it, and every tree looked
  built of dark cubes. The shade inside is now a lumpy round, coloured from the leaves' own green, under twice as many
  leaves half as long.
- **Canes alone read as croquet hoops.** A hedge that stops arrows has to look as if it would: leaf from the ground up
  first, canes and thorns over it.
- **A flat blossom is a table top from the side.** Petals stand up out of the middle and only their ends turn out.
- **Leaves in even rows are shelves.** A hedge's clumps were at three heights, and it looked like a bookcase. Give every
  clump its own height (`OvergrowthPlants.foliage`).
- **Staves with a belly, green at the top, are a pumpkin.** A trunk is wide at the foot, straight, twisted a little as it
  goes up, with no two staves alike, roots, and wood right to its broken top (`OvergrowthShapes.staves`).
- **What strikes must not also stand there.** A tree picked with Timber fell, and the same tree stayed standing and went
  brown. When a drawn piece takes a plant's place, end the plant with `PlantPayload.QUIET`, and send its seed and its
  crown so the piece is that same tree (`Tree.timber`).
- **Whatever holds somebody by the feet has to turn them over.** A snared foe hung upright with the vine at its head, which
  looked like a hanging. `ClientPlants.hang` turns the body over at the end of the renderer's own rotations
  (`mixin/PlantHangMixin`), for any creature. Look at every photograph for what it could be taken for.
- **One exception in the drawing empties the whole plant, and only its shadow is left.** The preview still says PASS, so
  search its log for `NullPointerException` before looking at anything (`sink` is null while a plant stands).
- **Bark on an arm starts above the wrist.** Over the hand, in first person, it looked like a boxing glove made of brick.
  Long thin staves whose ends don't line up read as bark; short ones in rows read as masonry.
- **A soft ball of light on a burst is a generic glow.** By day it is all anyone sees. The burst is carried by what
  flies off it.
- **What is thrown leaves on the beat the arm is out** (`OvergrowthMotion.SOWN`). It used to leave on the press, and across
  a short throw it had landed before the arm moved.
- **An action-bar line holds about 72 characters** before it runs off both sides of a small window.
- **A mended health check needs room for the server's own regeneration:** `whatIsLeftRipeMendsUntilItIsPicked` allows for it.

## Checking

- `py -3 tools/test.py overgrowth newpower`. `./gradlew runClient --init-script tools/new-powers-preview.init.gradle
  -Ppower=overgrowth` photographs every move (scenes `a` to `o`); `OvergrowthPreviewLink` sets ages, bark and buds. The
  skill tree: `tools/compass-tree-preview.init.gradle -Ppower=overgrowth`. Over a real server:
  `tools/multiplayer-check.init.gradle -PcheckOnly=newpowers -PcheckPower=overgrowth`, both halves.
- A preview scene that wants a plant ripe sets its age; eight seconds of waiting in 65 scenes is nine minutes.

## Reactions

Working now: **Aurora** (burrs ride on her Lodes: `aurora/LodeVolley`), **Sunborn** (a Sunspot ripens every plant it
touches: `sunborn/Sunspot`) and **Worldwalking** (a vine into a seam comes out of the others: `Finds`).

With **Redshift, Heavyweight, Shade and Entropy** too: [new-powers.md](../new-powers.md), "Where the reactions between the
five live". A carried tree is the same `Tree` with `CARRIED` set and its root on the `HeftEntity` under it, on both sides, so
nothing is sent while it moves. A `Daisy` and a `Rose` are plants that don't count toward how many you may have.

Waiting, because those powers aren't built. Each is one call beside the ones above:

| Power | What to add |
| --- | --- |
| Duplication | A copy beside a plant tends it: `Plant.tended`, so `rate` doubles |
| Mirage | A false hedge over a real one: its art asks `ClientPlants` for the path |

## Defaults waiting for the user

The design page's eight questions were built as it suggested; they are listed on [overgrowth.md](../../overgrowth.md),
"Waiting for the user". Chosen while building:

- **Long Line:** a second press within 3 seconds ties the foe to the block looked at; with no foe it is a line to slide along.
- **Buds** open only for a ripe plant picked while every ring is on. Any ripe pick gives a ring back.
- **How tough a plant is:** 4 for a burr to 26 for a tree as a sprout, twice that grown, three times ripe.
- **A hedge holds** a foe 1.5 seconds and then lets it go for 2, so nobody is held for good. A snare holds a creature 15
  seconds and a player 3.
- **A Living Bridge** is oak wood, fences, azalea leaves and mangrove roots, and gives nothing when it is broken.
- **All bare dirt counts as burnt ground,** the fastest there is, since scorched land is dirt.
- **Dandelion** is Slow Falling with the wind; **Quills** costs two rings; **Knot** needs two foes on leashes; **Poppies**
  sleep 4 seconds, half for a player; a **Pocket Seed** waits 5 minutes; at most seven trees walk.
- **The trial to Evolve:** pick 40 plants in blossom.
- Every stamina price and cooldown, Sylar's and the awakening's lines, the gestures, the sounds, the icons, the tip's
  words (hint id 17; 14 to 16 were left free for the powers built beside this one) and the admin row.

## Not done

- Its waking is built (`OvergrowthWakes`; [new-powers.md](../new-powers.md), "How they wake"); the story parts of the page wait for 2.0's
  story.
- The two reactions above, with Duplication and Mirage.
