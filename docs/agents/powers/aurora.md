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

1. **Everything is aurora.** `AuroraShapes.sheet` is a grid coloured by height (a bright green hem, violet above) with
   flickering rays and waves of light. `curtain`, `streamer`, `oval`, `hoop` and `corona` are built on it. Never a thin
   line: the user found single field lines lackluster.
2. **Iron rides the aurora.** A band reaches out first (the plan), then carries the iron home (the build).
3. **Areas are telegraphed by compass needles** swinging to point at the spot.
4. **A shot that meets the field slides over it,** and the curtain ripples out from where it struck.

Lodes are spindles of light, fine at both ends. The first ones were double-pointed crystals, which the user found low
quality. Big domes need fine rays with dark gaps (`sharp` 3, `rayMin` 0) and a wavy hem, or they read as a frosted cake.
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

- The reactions with powers that aren't together yet (Entropy, Redshift, Heavyweight). Shade's are built
  ([shade.md](shade.md)): an Aurora's own glow throws everybody's shadow away from her by night.
- `intro/Danger`, `MeteorStrikes` and `NuclearShields` treat Aurora like any power with no answer of its
  own.
- The awakening is written but nothing in play starts it until the crossing does.
