# Pyrokinesis: notes for agents

The kit and its art (`pyro/`, `PyroArt`). Firebending, the melee style every physical power copies, is in [fighting-styles.md](../fighting-styles.md). What the player sees: [pyrokinesis.md](../../pyrokinesis.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## How the body moves (December 5, 2026, on the shared rig)

- **`pyro/PyroMotion`** bends all 18 of its own gestures: firebending's breath and power from the hips. Every move
  breathes in (`INHALE`: the chest lifts, the weight sits back), drives from the back foot (the hips go forward first
  and the shoulders turn after them) and lands in a deep stance with the breath let out (`EXHALED`). Held casts
  (Forge, Breath, Sun, the awakening) breathe: a slow fold in and out on `Beats.wave`.
- **The fighting moves set no `stand`:** `PowerArmPoses.firebend` sets their legs. Only the punches' turn, the kick's
  lean back, the sweep's fold and Dragon Coil's turn into the palm moved to the rig; the roundhouse's whole-body turn,
  the sweep's spin, the jet-step's roll, the backflip and Dragon Coil's drop stay in `FightingStylePoseRenderer`
  (the kick and flip there are shared with `VIBE_KICK` and `FORCE_FLIP`, which have their own bodies). The casts leave
  the legs alone, so their `Beats` set `stand`.
- **The arms run on `PyroMotion`'s numbers** in `PowerArmPoses` and `FirstPersonArmGeometry` (`move(age, from, to,
  ease)` in place of `smooth(age / n)`), so the punch lands, the lash snaps and the release drives out on the body's
  beat.
- **Two shared gestures became its own.** Phoenix shows `FIRE_RISE` (thrown up with the bird; it was `ARMS_RAISED`,
  which Matter Assembly still uses). The awakening is `FIRE_AWAKEN` (it was `TWO_HANDS_STRAIN`, now removed, then
  `ARMS_WIDE`, which Quake still uses): breathing in deeper over the fists, shaking, until `PyroMotion.AWAKENED` (50,
  which the `Spec` reads); then the fire breaks out, the chest thrown open and the arms wide, and the breath is let out
  into the stance. The release shows the same held gesture again, which keeps its age.
- **The Sun's first-person arms filled 65% of the view** halfway up (the lint's `fills`); they now spread wider as they
  lift. **Raised overhead, the Sun's and Phoenix's fists crossed over the face** with the low-arm side-swing sign
  (Phoenix copied `ARMS_RAISED`'s, which has the same fault): overhead, the right arm swings out with a negative `z`
  (the animation skill's references/shapes.md).

## Reusable patterns from the Pyrokinesis rework

Pyrokinesis (`pyro/`, art in `client/effects/setpiece/PyroArt`) was reworked alongside Flight. What the player
sees is in [docs/pyrokinesis.md](../../../docs/pyrokinesis.md).

- **Every Pyro flame is a pixel-flame card from one sheet (Trello #286).** The look the user asked for (pixel fire
  with crisp colour bands and white-gold hearts) can't be drawn with untextured ribbons, so `PyroArt.flame`, the one
  primitive every tongue, fireball (`orb`), wall, jet and breath goes through, now lays 1 to 4 camera-turned cards
  along base to tip with `Canvas.sprite`, each on its own frame of an 8-frame loop, and throws an ember or two off the
  top; `sparks` draws pixel embers too. The art is baked by `tools/generate-pyro-flames.py` (`--check` verifies it):
  a heat field with smooth wrapping noise rising through a tongue shape, banded into the `Fire` palette plus a white
  heart, so it loops without a seam. Two tongue shapes a palette, ember rows on the sheet's bottom, and the same
  frames as square particle textures for `ModParticles.PYRO_FLAME` / `PYRO_FLAME_BLUE` (`particles/PyroFlameParticle`,
  full bright, plays its frames over its life), which `PyroEffects` spits in place of vanilla's flame. A palette is a
  sheet row (`Fire.row`), so a new palette is two rows from the generator and one `Fire` line.
  - **Size the near-camera fade by the card.** With the old thin ribbons a flat 0.7 to 2.4 block fade was enough;
    cards are ~4.4 times a ribbon's width, and the comet's trail flames pointed at the camera filled the screen with
    a dozen giant pixels. `cameraClearance(c, point, size)` fades from about half the card's size to 1.3 times it.
  - **A card seen down its own axis turns to face the camera** (`Canvas.sprite` blends from axis-standing to
    upright-on-screen as the view comes within ~10 degrees of the axis), or a flame thrown at the viewer is an edge.
  - Shot `pyro-24-pixel-flame-particles` and `PYRO_CLIENT_PIXEL_FLAMES` (live `PyroFlameParticle`s counted through the
    particle engine) check the particle side; every other Pyro shot shows the cards.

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
- **One geometry class for gameplay and drawing.** `pyro/PyroGeometry` holds the shared numbers (the breath
  cone's slope, warning lengths, the sun's flight time) and the body anchors: `castingHand(player, partial)`
  (the main shoulder from `motion/BodyAnchors`, then 0.64 along the look) and
  `breathOrigin(player, partial)`. The server aims with them and `PyroArt` draws from them, so fire leaves the
  palm the player sees.
- **A variant flag packed into the piece's scale.** Blue fire adds `PyroGeometry.BLUE_SCALE` (32) to the set
  piece's `scale`; `PyroArt.draw` checks `scale >= BLUE_SCALE` and subtracts it. That gives a second colour
  without a new piece or payload field. Use it for any two-colour variant whose real sizes stay well under 32.
- **One `Fire` palette record, two palettes.** `PyroArt` keeps `Fire(edge, body, gold)` records (`EMBER`
  red-orange-gold, `BLUE` indigo-blue-cyan) and passes one to every primitive (`billows`, `flame`, `orb`,
  `jet`, `curtain`, `marker`), so every move switches colour together.
- **Mark the ground before the hit.** Firestorm marks its footprint for 0.6 s (`STORM_WARNING`) before the
  wall rises, Collapse shrinks the wall over `COLLAPSE_WARNING`, Sunfall shows its impact ring while it
  charges, and Ember Mines give a public `MINE_WARNING`. A readable telegraph makes area damage fair.
- **Private warnings for hidden things.** `PyroGeometry.showPrivate(player, ...)` sends a set piece to the
  owner only: an armed Ember Mine is visible to whoever laid it and to no one else until it triggers.
- **Abilities that feed each other.** Dragon's Breath aimed at your own Firestorm *fans* it (wider and
  faster-burning); a fully charged Cinder Spear or a Blue Lance primes armed Ember Mines along its path;
  Fire Shepherd turns fires back into Heat. Cross-ability interactions like these are what make a kit fun
  to master. Design new kits with at least one.
- **Blue fire leaves soul fire.** Blue flames place `Blocks.SOUL_FIRE` where regular fire could stay: twice
  the contact damage and no spreading, so the hotter variant is stronger but safer for builds.
- **Live drawing for flight jets.** `PyroArt.live()` / `drawLive(c)` draw the flame streams on palms and
  boots for every pyro flyer each frame, following the bank, the same way `FlightArt` draws wind.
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

## Three actives in place of three passives (December 2026)

Long Fuse, Furnace and Thaw are the Rank III rewards of Ember Mine, Dragon's Breath (`pyro_flame_palm`) and Fire
Shepherd (the recipe is [kit-design.md](../kit-design.md), "More actives"; the spec is `tools/rank-rewards/pyrokinesis.json`).
Code that asks `SkillTreeService.has(p, "pyrokinesis_long_fuse")` and the rest still works: the rank answers it. Their
slots hold three new actives, each its own class in `pyro` reading `PyroGeometry`'s `FLASHOVER_*`, `GLARE_*` and
`WING_*` (and `flashoverDamage`, `glareDamage`, `wingDamage`, `inGlare`, `facing`), routed by `ExpansionSkills`
(`canUse`, and the first `activate` switch, since none needs the aimed block) to `PyroService.technique`, with
`PyroService.followUp` for second presses (one line in `SkillCatalog`'s follow-up chain). Each keeps its `ServerPlayer`,
ticks from `PyroService.tick`, and is dropped in `PyroService.forget` and `clear`.

- **`pyro/Flashover`** (Kindler): marks up to `FLASHOVER_SPOTS` burning hostile foes in line of sight; each spot's
  place and damage are fixed at the cast (the damage reads the foe's remaining fire ticks then), drawn as
  `PYRO_FLASHOVER` (an ember thrown from the hand, then a ring whose fuse closes exactly on `FLASHOVER_WARNING`) and
  burst as `PYRO_BURST`. Spots burst strongest first and a `Set<UUID>` hits each foe once. It also touches off armed
  Ember Mines in sight through `PyroService.touchOffMines`, which only calls the mine's own `warn`, so a mine keeps
  its public warning and eruption. The refusal (nothing burning, no mine armed) happens in `cast`, so `activate`
  returns false and nothing is spent; `canUse` only refuses a second Flashover while one is pending.
- **`pyro/SearingGlare`** (Blue Flame): the cone's origin (the casting hand) and aim are fixed at the press; the flash
  comes `GLARE_WINDUP` ticks later (`FIRE_FORGE`, then `FIRE_RELEASE` `GLARE_OPEN` ticks before). A foe is struck
  only if it is in `inGlare`, faces the light (`facing`, its view vector against the hand) and the hand can see its
  eyes. Dazzled creatures are this class's one question, `dazzled`: their target and `ATTACK_TARGET` memory are
  cleared each tick, and `LivingChangeTargetEvent` is cancelled for them (NeoForge's `Mob.setTarget` posts it), so a
  dazzled mob can't take a new target. Players get Blindness; a boss is dazzled for `GLARE_BOSS` only.
- **`pyro/Wingbeat`** (Phoenix): one `StyleMotion.push` (not a `dash`, so the fighting style's dodges stay free, and
  `StyleMotion.dashing` stays false), Slow Falling and `StyleMotion.cushion` for the drift. The ring is on
  `FlightService.ground` under the caster at the press, so a beat from a ledge marks the floor below (up to
  `WING_GROUND`), or nothing if there is none; it bursts on `WING_WARNING`. `again` is the free second beat (airborne,
  within `WING_DRIFT`, once), and `PYRO_WINGBEAT` with scale 0 draws the wings alone. Pillar of Flame multiplies the
  first lift by `WING_PILLAR`. Not while `PyroFlightService.isFlying` (its jets set the velocity every tick).
- **Testing them.** `PyroActivesGameTests` calls each class's package-private `tick(now + warning)` instead of
  waiting, which fires the burst on the spot. A pyrokinetic's own control blow can set the target alight, so a test
  that needs a foe not burning calls `clearFire()` after it.
