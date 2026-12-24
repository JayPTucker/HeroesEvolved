# What was studied, and what it taught

Research for the body-motion work, done on November 28, 2026. The user asked for body motion that is more expressive,
pointing to **Essential's emotes** and **Fresh Animations**. These are lessons about motion, not moves to copy: see
"Originality" in [SKILL.md](../SKILL.md). What 2.0's own powers added since is at the end, and where the two differ, 2.0 wins.

**How it was measured.** Frames were sampled from public videos with the built-in browser onto contact sheets, 0.1 to
0.2 seconds apart, so every time below is good to about 2 ticks. Angles are estimates by eye from a low-resolution
video. Use them for proportion, and never as numbers to match.

## Essential's elemental emotes

Several of its emotes are performances of power: fire, ice, lightning underfoot, blood and flight. Each is one idea with a
beginning, a snap and an ending.

**Fire** (a wind-up, a deep lunge and a long breath of fire):

| Time | Body |
| --- | --- |
| 0 to 0.5 s | Weight rocks to one side, then dips, with both arms lifting. The feet don't move |
| 0.7 to 1.4 s | The torso tips far over **sideways and away** (about 45°), with the arms out along one diagonal and the head going with it |
| 1.5 to 1.8 s | It swings up through the middle to its **tallest** shape, leaning the other way: a breath in |
| **1.8 to 2.0 s** | **It drops into a low, wide lunge folded forward at the waist. The whole strike takes about 4 ticks** |
| about 2.2 s | **Only now does the main blast leave,** once the pose has landed. Before that, fire only swirls round the body in the wind-up and puffs upward as it drops: the gathering is shown, and the payoff waits |
| 2 to 8 s | It holds the lunge, alive: small shifts of weight, never frozen and never shaking |

**Blood power-up** (small, then huge): for more than a second the body turns its back, bows and sinks into the smallest
shape it can. In about 4 ticks it whips round and opens, arms flung wide, its feet leaving the ground, while a ring
sweeps out on the same frame. It then settles into a hover that isn't symmetrical (one knee up) and slowly sinks.

**Ice** is a martial flow of side-to-side weight shifts. The arms cross at the chest, then it steps wide and leans well
away with both arms trailing one way. It shifts across to the other foot as the arms sweep through, turns side-on into a
long stance with one arm out, then unwinds and does it again. Each shift lasts 0.3 to 0.5 seconds. **The hips move first
and the arms arrive after them.** The feet stay about a block apart.

**Flight and lightning** are much simpler: a slow lift and turn with arms a little out, and quick steps over sparks at
the feet. A quiet idea can carry a whole move when its timing is right.

**Blending** (general behaviour noted from one read of its public source during this research; nothing was copied or
kept, and the licence doesn't allow building on it): an emote eases in and out over about 0.3 seconds (6 ticks). Body
parts it doesn't use keep their ordinary movement, limbs stay joined to the body while it blends, and capes and wings
get a pose too. Our rig needs all four. The waist maths in [rig.md](rig.md) was written and tested before that read. Build
the blending from [rig.md](rig.md) and these plain facts, and don't go back to the source for it.

## Fresh Animations

**The pack the user linked changes mobs, not players.** Players are covered by its separate *Player Extension*, which
needs Entity Model Features and Entity Texture Features. The frames below are from a side-by-side comparison video that
labels each pack.

- **Crouching is a real fold at the waist.** The torso leans well forward over planted legs that step underneath it. The
  head stays level and looking ahead, and the arms hang from the moved shoulders and swing opposite each other.
- **Wading turns the whole upper body.** With each step the torso turns and tips against the legs, and the arms lift out
  from raised shoulders. The head stays steady in the middle of it.
- **A level head makes everything else look alive.** The body moves round it.
- **Its feature list is a list of states and layers** (from the project page): head turn and head nod animated
  separately, a separate layer for leaning and tilting, separate backward and sideways versions, jump, fall and landing
  animations, and smooth transitions when items are equipped or used.
- **How the packs do it.** Custom entity models set each part's position and rotation from formulas every frame, and
  keep values from frame to frame; the format's documented examples build counters and delays that way. The same trick
  gives smoothing and lag, though the documents don't show it: a value that chases its target a little each frame,
  scaled by frame time so it's the same at any frame rate. Our secondary motion should work like that: keep a follow
  value per player, and never jump to the target.

## Animation libraries (Player Animator and its successor)

`playerAnimator` is no longer updated and points to *Player Animation Library*; both READMEs link to MIT licences.

- They pose six parts plus one bone that moves the whole player. The newer one adds custom pivots (its example is a hip
  bone that turns everything except the legs) and custom bones. Bending the middle of a limb needs another library.
- Animations sit in layers with priorities, and a higher layer can be partly transparent. A fade mixes the old and new
  pose **for each part separately**, and its easing can differ from part to part. Letting the torso blend faster than
  the arm gives overlap for free.

**Why we don't add one as a dependency.** Our gestures are tied to the server's timing, the look direction, handedness,
power state and the place effects start. A library that plays fixed clips would be a second system beside the one that
already works, and a new mod every player must install. We copy the ideas (layers, per-part weights), not the library.

## Craft notes on attacks

- **The fast part of an attack is very short.** One fighting-game developer keeps the swing itself to no more than six
  frames (the article gives no frame rate) and puts the weight in the anticipation and follow-through.
- **In a punch, the head and torso lead,** the bent arm drags behind, and it snaps forward just before impact. After a
  punch, the heavy head snaps a moment after the body has stopped.
- **The longer the build-up, the bigger the pay-off it promises.** Too little build-up has no weight. Too much feels
  unresponsive, so don't use it on an instant cast.
- **Strong poses are held a little longer than in life,** so the player sees them, especially in the follow-through.
- **Follow-through carries weight.** Heavy parts lag further and stop more slowly. It must never take control away from
  the player for long. Ours can fade when they act again, rather than lock them in.
- **Parts don't share their timing.** Everything starting and stopping on the same tick looks mechanical.
- **Freezing both bodies for a few frames on contact** sells a hit. We don't do this for players. It would need care
  around slowed time and other players, so ask first.

None of these articles covers blocky characters with no elbows or knees. For us, the bend in the arm comes from the
shoulder's timing, the torso's turn and the hand's distance from the body, and the bend in the knee comes from lowering
the hips and opening the stance.

## What 2.0's own moves taught

The eight new powers and Chapter One's scenes are the first of ours built on the rig from the start, and the standard now.
What made them work:

- **A sentence before a shape.** Each began as somebody (*a skater who has already gone past*), and every gesture was
  checked against that person. The powers whose sentence said what the body **never** does were the easiest to keep apart.
- **The turn is big and the feet are far apart.** A shot turns the shoulders 30 degrees, a throw goes from 40 one way to
  34 the other, a landing folds 60. Shapes a third of that size read as a player shuffling.
- **An instant move gets its weight after the press, not before it.** It opens on the strike, holds it 1 to 1.5 ticks, is
  knocked back in two and has settled by 8. The recoil is the force; nothing had to wait for a wind-up. One that goes
  straight from standing into its strike reads as a cut: hold the first shape for half a tick to a tick.
- **Something heavy carries the body on past the strike,** and lets go of it last. The follow-through is the weight.
- **The one thing that is slow sells the rest.** A print that stays three ticks after it has done its work, a willow that
  waits at the bottom of its bend, a shot whose body is dead still behind it.
- **Order is character.** Redshift's body stops and her light arrives after; Shade's shadow goes first and the body follows
  it; Heavyweight's hips go under before the hands close.
- **A runner folded at the waist is a sneak.** Vanilla draws holding Shift exactly so. Tip the whole body, keep the fold
  small, keep the arms swinging opposite the legs and in front of the back.
- **Straining is giving way and coming back,** once or twice, slower each time, not trembling (`RebornMotion.SHIELD`).
- **Hands on a real thing need one shared place** with it (`motion/Grip`), or a bent torso carries one fist off it.
- **A pose that repeats without keeping its age** snaps back to its first frame each time it's sent: use the held list,
  `Gestures.HELD`. **A held pose that lowers itself** droops partway through a long hold.
- **Something that runs after a move can replace its gesture** (`effects/ArmPoseActions`): press the real key in a test.

## Sources

Watched (sampled frames, read November 28, 2026):

- [Essential Mod: Emotes](https://www.youtube.com/watch?v=EorgCpNlYYA) (Feather Nerd)
- [Detailed Animations VS Fresh Animations VS Fresh Moves](https://www.youtube.com/watch?v=AixTk0-iNk4) (Lumme)
- [Fresh Animations - Player Extension](https://www.youtube.com/watch?v=8nhCVFMf0nI) (FlippyTheSkipper; the player is
  too small in the frame to measure)

Read:

- [Fresh Animations](https://www.curseforge.com/minecraft/texture-packs/fresh-animations) and its
  [Player Extension](https://www.curseforge.com/minecraft/texture-packs/fa-player-extension): what they change, what
  they need, and their terms (no redistributing the pack or including its unedited files)
- [OptiFine's CEM animation reference](https://optifine.readthedocs.io/cem_animation.html) and
  [Entity Model Features' feature notes](https://github.com/Traben-0/Entity_Model_Features/blob/master/FEATURES.md)
- [Player Animation Library](https://github.com/ZigyTheBird/PlayerAnimationLibrary),
  [playerAnimator](https://github.com/KosmX/minecraftPlayerAnimator) and its
  [fade modifier](https://raw.githubusercontent.com/KosmX/minecraftPlayerAnimator/dev/coreLib/src/main/java/dev/kosmx/playerAnim/api/layered/modifier/AbstractFadeModifier.java)
- [Anatomy of a Successful Attack](https://aztez.com/blog/2014/01/06/anatomy-of-a-successful-attack/) (Aztez)
- [The 12 Principles of Animation in Video Games](https://www.gamedeveloper.com/production/the-12-principles-of-animation-in-video-games),
  [Anticipation](https://gamedeveloper.com/design/adding-weight-to-your-game-design-part-2-anticipation) and
  [Follow-through and Overlap](https://gamedeveloper.com/design/adding-weight-to-your-game-design-part-5-follow-through-overlap)
  (Game Developer)
- [Animation Guidelines](https://devforum.roblox.com/t/animation-guidelines-keep-your-animations-well-made/1293802)
  (Roblox developer forum)
- [Essential's licence](https://github.com/SparkUniverse/Essential-Mod/blob/main/LICENSE): source available to read and
  check, not to use
