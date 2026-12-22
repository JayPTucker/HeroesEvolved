# Sunborn: notes for agents

Sunlight stored in the body and given back through lenses (`sunborn/`, art in `client/effects/setpiece/SunbornArt`,
`SunbornBody` and `SunbornShapes`). Ranged damage, fought like a gunslinger. Built December 21, 2026, on the kit Aurora
set up. What the player sees: [sunborn.md](../../sunborn.md). What it shares: [new-powers.md](../new-powers.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## Where things are

| Part | Class |
| --- | --- |
| Keys, damage, what each press does | `SunbornService` |
| Daylight, Zenith, Sunspent, how much sun is on them | `Daylight` (a `Reserve`) |
| The five core moves | `Sunshot`, `BurningGlass`, `Flash`, `Sunspot`, `Prisms` |
| One shot or beam of light: what it strikes, glances off and passes through | `Light` |
| The other skills | `SunbornNodes`, `SecondDawn`, `Sunburst` |
| Supers | `SunbornUltimates` |
| Quick draw, flash step, crescent kick | `SunshotStyle` |
| Every reach and tick both sides read | `SunbornGeometry` |

## The look: four rules

1. **No thin lines.** A ray is a tapered wedge; a beam is a wide shaft with a white core, a gold sheath and halos sliding
   along it.
2. **Gather, then give.** A lens forms and gathers to a white focus (the plan), then gives the light (the build).
3. **Areas are telegraphed by focal rings** that tighten to a point. Aurora's telegraph is compass needles.
4. **What light strikes answers** with a white flash, a halo on the struck face and a gold glow that cools.

**Never fire.** No move places fire or sets a body alight; heat is damage, melting and glow. The palette is white-gold,
never Pyrokinesis's orange and red.

## Sunflight

**No wings.** The first design had wings of rays, and the user dropped them for a golden glow round the whole body with a
beam of sun energy behind, handled like Flight. They named Captain Marvel's glow as the feel; the look is ours, with no
star, costume or copied shape.

- The ride is `newpower/Soaring` (kind Sunflight): the wheel's speeds, the body along its path, a hover when Forward is
  let go. It has no Barrel Roll, Momentum, sound barrier or ramming, which stay Flight's.
- The glow is gold thin over the skin, so the face still shows, inside a smooth aura. Spikes off the outline read as
  thorns. The beam is a wide shaft along the path really flown, so it bends through turns.
- Both keep their gold in the soft pass: additive light on a blue sky turns white.

## How their body moves

`sunborn/SunbornMotion` bends all 28 gestures. **A gunslinger with a craftsman's hands:** loose and side-on, still for
the instant the light leaves, then the recoil runs down through the back foot.

- **Drawing** (Draw, Draw Off, Fan, Aim, Blast, Holster): the hip turns first, the arm snaps level, the muzzle kicks up.
- **Focusing** (Beam, Gather, Steer, Prism, Shield): square and braced, both hands on the lens.
- **Letting go** (Flash, Throw, Zenith, Array): curled in over the light, then thrown open.
- **The crescent** (`SUN_CRESCENT`) has its own legs: the heel goes low across and sweeps up and out, the same way its arc
  of light is drawn, on `CRESCENT_SWEPT`. It first borrowed firebending's roundhouse and looked the same as Aurora's kick.
- **The awakening** is `SUN_AWAKEN`, until `SunbornMotion.AWAKENED`.

## Reusable patterns

- **A style's strike is not a move.** Hip shots go through `Light.fire`, which grows a move with Level, so the style
  divides that growth back out.
- **A held beam has weight.** Burning Glass slows its wielder by 35% until Burning Sky; without that nothing stopped a
  player from walking a foe down with it.
- **Copies are the player.** The afterimage is `Likeness` (their skin, armour and held items), like every other copy in
  the mod.

## Defaults waiting for the user

Built as the design page suggested: all the names; Zenith starts on Sunshot and Flash together with the halo full; a Sun
Lamp stops monsters spawning, two at most; Sunflight's name and details; the Evolved trial (40 enemies hit with light
bent by a prism, a lens or a glance).

## Not done

- The reactions with powers that aren't together yet (Overgrowth, Mirage, Redshift, Heavyweight). Shade's are
  built ([shade.md](shade.md)).
- `intro/Danger`, `MeteorStrikes` and `NuclearShields` treat Sunborn like any power with no answer of its
  own.
- The awakening is written but nothing in play starts it until the crossing does.
