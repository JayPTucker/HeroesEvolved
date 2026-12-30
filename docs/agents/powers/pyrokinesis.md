# Pyrokinesis: notes for agents

The kit and its art (`pyro/`, `PyroArt`, `EmberArt`). Its melee style, firebending (`pyro/PyroCombat`), runs on the shared engine in [fighting-styles.md](../fighting-styles.md). What the player sees: [pyrokinesis.md](../../pyrokinesis.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## The rework of December 26, 2026 (read this first)

The power was made again on 2.0's kit: one rule (fire needs air: breathe in and a burning foe goes **dark**, any fire of yours
opens it and it bursts, one after another), six presses a move, hidden techniques and a compass tree. The design and its reasons
are [pyrokinesis-rework.md](../../pyrokinesis-rework.md). It is still an **old world power** ([1.0-powers.md](../1.0-powers.md)):
`newpower/Remade` lists it, `NewPowers.is` says no to it, and it climbs to Level 20 with three branches.

| What | Where |
| --- | --- |
| Who is dark, whose, how long, what it bursts for, the chain | `pyro/Embers` (no move keeps its own list): `starve`, `open`, `dark` |
| Bars in the ribs, Runaway, Out of Puff | `pyro/Breaths`, a `Reserve` that counts what is out instead of being spent |
| The five moves by press | `pyro/PyroMoves.press` to `Spears`, `Dragon`, `Storms`, `Jets`, `Suns` |
| Flame Flight | `pyro/PyroFlightService`, unchanged |
| Skills on a key, Pillar of Flame | `pyro/PyroNodes`, `Wingbeat`, `PhoenixService`, `Mines` |
| Torches and campfires gone dark | `pyro/Snuffed` (always given back) |
| What fire leaves, hidden techniques | `pyro/Soot` |
| Drawing | `setpiece/EmberArt` (dark, bursts, soot, air), `PyroArt` (flames and the moves), `client/DarkSkin` (the cracks painted on any model), `EmberSight`, `EmberRibs`, `client/PyroPoses` with `pyro/PyroMotion` |
| Tree page | `gui/PyroCompass` |
| Anyone who isn't a player | `gifted/MobEmber` (the same rule, two and a half seconds from breath in to breath out) |
| Admin | `pyro/PyroAdmin`, the row "embers" |
| Pictures | `tools/new-powers-preview.init.gradle -Ppower=pyrokinesis`, scenes in `uitest/PyroScenes`; flight on real keys in `pyro-preview.init.gradle` |
| Tests | `pyro/PyroMovesGameTests`, `PyroTreeGameTests`, `PyroGameTests`, `gifted/RemadeMovesGameTests` |

- **A chain is worked out from who is dark, a link at a time, each body once,** so it always ends. What follows it (Wildfire) lights only
  those who aren't dark: lighting whoever the last burst had just put out opened them, in a new chain, without end. A burst also drags the air out
  of whoever is burning near, which is why they go dark instead of bursting on the same tick.
- **Death is heard twice, in order.** Skills that act when a dark foe dies (`PyroNodes.died`, HIGH) must run before
  `PyroEvents.death` (NORMAL) makes `Embers` forget it. At LOW the skill found nothing and failed silently.
- **A burst lit by a fist is smaller and never throws its owner** (`Chain.small`, `PyroGeometry.FIST_REACH`): at full size the
  style's own combo blew the fighter out of reach of it.
- **Blue means air, and nothing else.** A second fire colour for a full bar read as the same thing as a foe about to go out.
- **Soot is torn pixel sprites, never blobs.** Drawn as soft round billows it looked like gel balloons. The sheet
  `textures/effects/pyro_smoke.png` (SOOT and SMOULDER rows) is baked by `tools/generate-pyro-flames.py` beside the flames.
- **A warning and what it warns of overlap by a tick or two.** Firestorm's ring ended, then the wall began, and one photograph
  between them showed bare grass: the mark is shown again at age 5 and the ring is drawn as the warning ends.
- **Cracks are painted along pixel edges of the wearer's own skin** (`DarkSkin`): one texel wide, bright, on near black. Two wide,
  they turned the whole body orange at eight blocks and dark read as burning.
- **Photograph fire in a clean field.** The fires of one scene spread into the next until `reset` cleared them.

## What still holds from before

- **Every Pyro flame is a card from one generated sheet (Trello #286).** `PyroArt.flame`, which every tongue, fireball,
  wall, jet and breath goes through, lays 1 to 4 cards along base to tip with `Canvas.sprite`, each on its own frame of
  an 8-frame loop. The sheet is baked by `tools/generate-pyro-flames.py` (`--check` verifies it), which also makes the
  frames of `ModParticles.PYRO_FLAME` / `PYRO_FLAME_BLUE` (`particles/PyroFlameParticle`). A palette is a sheet row
  (`Fire.row`): two rows from the generator and one `Fire` line. `cameraClearance(c, point, size)` fades a card from
  about half its size to 1.3 times it, and one seen down its own axis turns to face the camera. The shot
  `pyro-24-pixel-flame-particles` and the log line `PYRO_CLIENT_PIXEL_FLAMES` check the particles.

- **Pyro's hits are their own damage type, `heroesevolved:pyrokinesis`, not `IN_FIRE` (Trello #285).** Every hit
  (`PyroService.burn`, which melee and every sub-ability go through) once used vanilla `IN_FIRE`, so everything that
  stops fire stopped Pyro: Fire Resistance, the `fireDamage` game rule (off on many servers and modpacks), other mods'
  fire-proof gear and origins, and another pyrokinetic's own fire immunity. The type isn't in `minecraft:is_fire`; it
  is in `heroesevolved:fiery` (with all vanilla fire) and `no_knockback` (as `in_fire` is). Our own fire rules (a
  cryokinetic's weakness, Phoenix, Ember Shroud, Perfect Adaptation, a fire-proof form, a frost suit's wear, meteors,
  awakening peril) ask `PyroService.fiery(source)`; Pyro's passive immunity alone asks vanilla `IS_FIRE`, so two
  pyrokinetics can fight. Only creatures made of fire (`#heroesevolved:fireborn`: blaze, magma cube, strider; `PyroService.fireborn`) still get `IN_FIRE` (`PyroService.fire(player, target)`). **Never ask vanilla `fireImmune()`:** it also covers the Warden, wither skeletons, ghasts, zombified piglins, shulkers, vexes and many modded bosses, and once made every one of them immune to Pyro, punches included (December 2026).
  A new fire rule asks `fiery`, never `IS_FIRE`. Test: `PyroGameTests.pyroHitsLandWhateverStopsFire`.

- **A hit that does nothing is logged once, with why.** `PyroService.unlanded` names the target and the reason
  (invulnerable, refused before the event, cancelled at `LivingIncomingDamageEvent`, seen last by
  `PyroEvents.lastWord` at LOWEST with `receiveCanceled`, or reduced to nothing), once per kind of target. Ask a user
  with a modpack for the log line before guessing which mod is in the way. Test FakePlayers refuse to harm players
  both ways: override `canHarmPlayer` on attacker and victim.

- **A variant flag packed into the piece's scale.** Blue fire adds `PyroGeometry.BLUE_SCALE` (32) to the set
  piece's `scale`; `PyroArt.draw` checks `scale >= BLUE_SCALE` and subtracts it. That gives a second colour
  without a new piece or payload field. Use it for any two-colour variant whose real sizes stay well under 32.

- **Blue fire leaves soul fire.** Blue flames place `Blocks.SOUL_FIRE` where regular fire could stay: twice
  the contact damage and no spreading, so the hotter variant is stronger but safer for builds.

- **The jets ease from the velocity they set, not from what friction left of it.** `PyroFlightService.tick` lerps
  toward the wanted velocity, and it used to start from `getDeltaMovement()`, which vanilla's air friction trims
  between ticks (0.91 across, 0.6 up and down in creative-style flight). It settled at `k / (1 − (1 − k)·f)` of the
  target: the top cruise "3" flew 2.27 blocks a tick, a straight climb 1.24 and the afterburner 4.38 of 5.08
  (measured December 2026 by `flameFlightReallyFliesTheSpeedItAsksFor`, which applies the friction by hand, since
  test players are never ticked). `Jets.cruising` remembers what was pushed (after the sweep) and
  `FlightService.withoutFriction` (Flight's own fix, shared) eases on from it when only friction happened; a knock,
  a wall or a slow is kept. It is cleared whenever something else sets the velocity (takeoff, a jet step), and goes
  with the `Jets` on stop, logout and server stop. Cruise also asks `FlightService.heldToLoadedWorld`, so the faster
  real cruise never outruns chunk loading. `PyroPreview` checks the real client's afterburner against the asked speed.

- **One geometry class for gameplay and drawing.** `pyro/PyroGeometry` holds the shared numbers and the body anchors:
  `castingHand(player, partial)` and `breathOrigin(player, partial)`. The server aims with them and `PyroArt` draws from them, so
  fire leaves the palm the player sees.
- **Private warnings for hidden things.** `PyroGeometry.showPrivate(player, ...)` sends a set piece to the owner only: an armed
  Ember Mine is visible to whoever laid it and to no one else until it goes off.
