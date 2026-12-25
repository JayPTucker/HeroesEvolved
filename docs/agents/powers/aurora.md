# Aurora: notes for agents

Magnetism as the field that guards the planet (`aurora/`, art in `client/effects/setpiece/AuroraArt`, `AuroraBody` and
`AuroraShapes`). Crowd control: it moves iron, binds foes in ribbons and bends shots. Built December 21, 2026, as the
first and the template of 2.0's ten. What the player sees: [aurora.md](../../aurora.md). What it shares with the other
new powers: [new-powers.md](../new-powers.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## Where things are

| Part | Class |
| --- | --- |
| Keys, damage, impact, what each press does | `AuroraService` |
| Lodes, the Geomagnetic Storm, Demagnetised | `Lodes` (a `Reserve`) |
| The five core moves | `Pull`, `Ribbons`, `LodeVolley`, `Repulse`, `AuroraField` |
| The other skills | `AuroraNodes`, `Fields` (Curtain and Field Lens), `Scrapstorm`, `PoleShift` |
| Supers | `AuroraUltimates` |
| What counts as iron, and how hard the field grips a body | `Iron` |
| Fists and kicks | `LodestoneStyle` |
| Every reach and tick both sides read | `AuroraGeometry` |

## The look: four rules

1. **Everything is aurora.** `AuroraShapes.sheet` hands its grid to `Radiance.veil`, which works the curtain out per
   pixel: three sheets of rays behind one another that slide as the eye moves, a wavy hem, each ray its own height, and
   folds that brighten where they turn edge on. `curtain`, `streamer`, `oval`, `hoop`, `corona` and `petals` are built on
   it. `cord` is the strong heart of a ribbon (braided plasma); `lines` are currents running round a body.
2. **Iron rides the aurora, and is iron.** A band reaches out first (the plan), then carries the iron home (the build).
   `lode`, `dart` and `bristle` are turned metal with the curtains reflected in it (`Radiance.iron`); what is borrowed
   from the world is drawn as the real block or tool (`AuroraShapes.junk`, Anvil Call's anvil).
3. **Areas are told by the aurora itself:** `mark` (a circle) and `lane`, whose rays reach in as `full` goes to 1 on the
   tick the server's hit lands. **Never compass needles on the ground: the user hates them** (December 22, 2026).
4. **A shot that meets the field slides over it,** and the curtain ripples out from where it struck.

The first Lodes were double-pointed crystals, which the user found low quality; then spindles of light, which read as
triangles. A dome's tiers are rows of the same ball (`TIERS`, in degrees), all their rays running to one point overhead;
stacked straight rings read as a cake.
The browser sketches it was ported from are in `tools/effect-sketches/`.

## How her body moves

`aurora/AuroraMotion` bends all 33 gestures. **She is the still point the iron moves round:** weight low, the hips
hauling against the pull before the hand closes, then a turn of the waist to send it on.

- **Hauling** (Pull, Reel, Fling, Knee): she leans away from what she draws in, front foot braced.
- **Weaving** (Whip, Whip Back, Crack, Cast): the shoulders wind and the arm arrives last.
- **Holding the field** (Field, Dome, Guard, Anchor): wide and low, breathing.
- **Riding** (Slide, Hover, Swing, Leap): side-on, the weight between the feet.
- **On the board** (`render/SurfPoseRenderer`): no gesture at all but a stance, as Glacier Ride has. Side-on, feet set
  along the board, arms out, leaning into the speed and banking about the board; a move squares her up to the aim while
  the feet stay put. Without it vanilla ran her legs in the air above the board.
- **Lodestone style** borrows the shared jab, cross, kick, sweep and backflip arms; only the body is hers.
- **The awakening** is `AURORA_AWAKEN`, charge and release on one `Beats`, until `AuroraMotion.AWAKENED`.

## Reusable patterns

- **Lines of a field are seen only where a current runs.** Whole glowing loops round a body read as a cage. `lines`
  lights a short bright bead with a long tail on each, on shells of three sizes, unevenly spaced.
- **A wall of light needs light at its foot too.** Iron Tide's crest alone read as a lip in the air. It is one sheet lit
  from the lip and one from the ground, with the iron thickest along the lip.
- **A net is not rings round a cross.** Web was that, and looked like a target. Uneven spokes with threads that sag
  between them read as a web at once.
- **By day, hold back the sky and open the gaps.** A curtain over a bright sky is only pastel; `veil` covers more and
  squares its light by `Day`, so the rays stand apart.

- **A combo inside one key.** Lash's second and third blows answer the press through the action's `followUp`, so they
  skip the wait but still pay the key's price (`Ribbons.Lash.again`). A press before the arm is back is swallowed, not
  refused.
- **Borrowed iron goes home.** Iron Tide and Scrapstorm draw blocks and never take them, so there is nothing to put back
  after a crash.
- **A tornado has a ceiling.** Scrapstorm carried its foes out of sight; `STORM_LIFTS` keeps them within reach of the
  party.
- **Aim first, point second.** Web lands on whoever is aimed at and only then where the look meets the ground, because at
  a low angle the ground is far behind the foe.

## Defaults waiting for the user

These were open on the design page and were built as it suggested: all the names; the Storm starts on Pull and Repulse
together with the glow full, and ends the same way; Strip takes a mob's armour into the orbit only; the board uses four
Lodes; the dome always goes with its wielder; Aurora villagers work as smiths; the Evolved trial (40 hostile shots turned
aside).

## Not done

- Duplication's reaction is `Fields.covering`: `Fields.over` first, then whoever else they are. Mirage's is in `mirage/MirageReactions`. Shade's is in [shade.md](shade.md): an Aurora's own glow throws everybody's shadow away from her by night.
- `intro/Danger`, `MeteorStrikes` and `NuclearShields` treat Aurora like any power with no answer of its
  own.
- **Its waking is the story's** (Chapter One, not built). Until then `AuroraService.waking` begins and cuts short the drawing (`AURORA_WAKE`) and `awaken` breaks it out: [new-powers.md](../new-powers.md), "How they wake".
