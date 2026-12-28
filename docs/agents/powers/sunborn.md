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

They are holding a star, so every shape is a star's anatomy or what a lens does to light. All of it is drawn by
`Radiance` (see [shaders.md](../shaders.md), "Light worked out per pixel"), never by plain triangles.

1. **Star parts and optics.** A gathered shot is a small star (`star`, `corona`), a throw is a prominence (`plasma`), what
   is spent leaves a sunspot (`scar`), light through a lens lies on the ground as caustics (`caustic`), and it falls on
   everything near and throws bodies' shadows (`lamp`). A beam is a wide shaft (`shaft`) with a white core, a gold sheath
   and halos sliding along it; **the user likes the beams, so leave them.**
2. **Gather, then give.** A lens forms and gathers to a white focus (the plan), then gives the light (the build).
3. **Areas are telegraphed by focal rings** that tighten to a point. Aurora's are ovals whose rays reach in.
4. **What light strikes answers** with a white flash, a halo on the struck face and a gold glow that cools.

**Never fire.** No move places fire or sets a body alight; heat is damage, melting and glow. The palette is white-gold,
never Pyrokinesis's orange and red.

## The glow while they use it

The user asked for it (December 23, 2026: "a golden glow around them when using their powers similar to Aurora").
`SunbornBody.casting` draws it on `ClientReserves.Held.lit`, which any `SUN_` or `BLUE_` gesture raises: `aura`, one soft
`glow` behind the body, `SunbornShapes.currents` and a `lamp`. It gives way to Sunflight's and Zenith's own.

- **No soft light may reach under the feet of someone standing,** or the ground cuts it off in a hard line that shows at
  dusk and by night. The `glow`'s radius is less than its height; `aura` runs a fifth past both its ends, so it starts a
  sixth of the way up the body.
- **Currents run along the body's own axis** (feet to crown), so they lie down with a swimmer. Aurora's `loop` stands
  upright and has to be hidden for one.
- **Not a corona.** Its streamers turn to torn white paper before a pale wall by day; `aura` and `glow` stay gold.
- **`level.isDay()` is no use on a client:** it was still true at midnight, and sunbeams poured into a Sunborn all night.
  Ask `Canvas.daylight`.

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
- **In their own eyes the arm is held straight out, from the bottom of the view to just off the crosshair,** and the held
  beam, the slugs and the flares leave that fist (`SunbornBody.held`, `OwnHand.start`). It once stood in the middle of the
  view while the arm lay across it, and the user called it "so broken looking" (December 28, 2026).

## Reusable patterns

- **Hold green back or gold turns lemon.** Bright gold clips red first, then green, and passes through yellow-green on
  the way to white. The shader's `expose` bends it through cream. Gold light laid over grass is lime unless it also
  covers a little of the grass.
- **Loops round a star thin as it grows.** Magnetic loops drawn at a hand-held star's thickness read as wings or petals
  on a big one.
- **A hit's light goes at once.** The foe has been thrown by the next tick, so a star left where they stood looks like a
  mistake: two or three ticks, then only the ground remembers.

- **A style's strike is not a move.** Hip shots go through `Light.fire`, which grows a move with Level, so the style
  divides that growth back out.
- **A held beam has weight.** Burning Glass slows its wielder by 35% until Burning Sky; without that nothing stopped a
  player from walking a foe down with it.
- **Copies are the player.** The afterimage is `Likeness` (their skin, armour and held items), like every other copy in
  the mod.

## Defaults waiting for the user

Built as the design page suggested: all the names; Zenith starts on Sunshot and Flash together with the halo full; a Sun
Lamp stops monsters spawning, two at most; Sunflight's name and details; the Evolved trial (40 enemies hit with light
bent by a prism, a seam or a glance).

## Photographing one

`NewPowersPreview`'s scenes `l01` to `l07` show the glow at each growth. A second player there is a stand-in outside the
server's list, so nobody is told what they carry and a Sunborn or Aurora mate stands there plain: call `carries`.

## Not done

- Duplication's reaction is a branch of `Light.leg`, beside the seam's; Mirage's is in `mirage/MirageReactions`.
- `intro/Danger`, `MeteorStrikes` and `NuclearShields` treat Sunborn like any power with no answer of its
  own.
- **Its waking is the story's** (Chapter One, not built). Until then `SunbornService.waking` begins and cuts short the drawing (`SUN_WAKE`) and `awaken` breaks it out: [new-powers.md](../new-powers.md), "How they wake".
