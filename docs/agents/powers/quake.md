# Quake: notes for agents

Follow-ups, wave deflection and the interaction tree (`quake/`, `QuakeArt`, `QuakeSkills`). What the player sees: [quake.md](../../quake.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## How her body moves (the pilot for the rig, November 2026)

Quake was the first power reworked on the shared rig (the animation skill), so her gestures are the example to copy.
Since December 3, 2026 every move she makes uses her own body: Double Palm is her `QUAKE_RELEASE` push, the Recoil
dodge has `QUAKE_RECOIL`, Rebound throws `QUAKE_PALM`, and her awakening is `QUAKE_AWAKEN`, a held gesture whose
release lands on `QuakeMotion.AWAKENED`, the awakening's charge. The shared `STYLE_DOUBLE_PALM` only she used is gone.

- **An awakening resends its pose every 10 ticks,** so a power's own awakening gesture must be on `Gestures.HELD` and
  read the charge length from the same constant as `PowerIntroService`'s `Spec`, or it restarts every half second.

- **`quake/QuakeMotion`** holds each body as `motion/Beats` and names the beats both sides share (`THRUST`, `KNOCKED`,
  `SLAM`, `COILED`, `STRUCK`, `STOMPED`...). `PowerArmPoses` and `FirstPersonArmGeometry` time her arms from the same
  constants, and the ones that are server timings come from them (`QuakeGeometry.LANCE_DELAY`), so changing a delay moves the body with it.
- **Only the Seismic Lance winds up,** because only it lands later than the key press. Everything else snaps past its
  pose on the press, and the drama is in the knock-back and the brace.
- **Where effects leave:** `QuakeGeometry.palm` (one palm) and `palms` (between both, for the beam) start at
  `BodyAnchors`, and every server path shows the gesture *before* it sends the effect, so the anchor reads the new
  bend. `QuakeKit.hand` (Strain lines) uses `palm`, and the fracture cracks follow the drawn arms
  (`client/effects/QuakeFractures`).
- **Who else shows her gestures:** her Ultimates (`QuakeUltimates`: `QUAKE_CLENCH`). Telekinesis's Crush used to borrow `QUAKE_CLENCH` and has its own
  `KINETIC_CLENCH` now, so it doesn't fold like her.
- **Tremor Sense's palm on the ground** (`QUAKE_FEEL`) is only ever shown crouching, and its fold is set for that;
  `QuakeKit.tickStillness` clears it the moment she stands or moves.
- **First person aims with pitch and yaw only** (the animation skill's rig.md, "First-person hands"): her palms and
  beam used to lie across the view because a roll swung the arm 50° to 62° out to the side. Punches and blasts drive
  straight out about 10° inward, the slams end with the fist at the bottom edge, and the other hand braces low.
- **Strips:** `./gradlew runClient --init-script tools/motion-preview.init.gradle -Pgestures=QUAKE_PALM,...`, with
  `-Plook=crouch` for the three ground moves (Fault Line, the aftershock, Tremor Sense) and `-Plook=first` for her hands.

## Reusable patterns from the Quake rework

Quake (`quake/`, new art in `client/effects/setpiece/QuakeArt`) was reworked in November 2026: free follow-ups on four
moves, blasts that shake bullets to dust and set off explosives, an eighteen-node interaction tree (`quake/QuakeSkills`)
and 23 poses. What the player sees is in [docs/quake.md](../../../docs/quake.md).

- **One place decides what a wave does to things.** `QuakeKinetics.disrupt(owner, entity, push)` answers for every
  blast, the beam and the Vibration Shell: an incoming TaCZ bullet turns to dust, an explosive goes off where it is
  (credited to whoever fired it), a creeper's fuse is lit, any other shot turns back and becomes hers. Give the next
  deflecting power (a shield, a force field) the same single entry point instead of copying the cases.
- **Fast things need a forward-looking check.** Bullets cross several blocks a tick, so `QuakeKinetics.crossing` tests the
  shot's position *and* where it will be next tick against the blast's line, with a wider reach for bullets
  (`QuakeGeometry.BULLET_CATCH`). Held effects (the beam, the shell) screen shots every tick, even when they only hit
  bodies every few.
- **Reading another mod's private state.** TaCZ keeps a round's explosion settings private; `TaczLink.explosive` reads
  them by reflection inside its try/catch and treats any failure as an ordinary round. `PowerWeapons.testBullet` makes
  a bare bullet for tests (`EntityKineticBullet.TYPE`).
- **A follow-up for each signature move.** Shockwave → Double Tap (a time window kept in `DOUBLE_TAPS`), Resonate →
  Shatter (collapse the rest of a running effect into one blow), Fault Line → Upheaval (finish a travelling effect at
  once), Earthquake → an early aftershock (`followUp` that calls the existing `deactivate`). All are
  `followUp`s, so they are free and ignore the cooldown.
- **Follow-ups change what other tests see.** A second Shockwave press is now Double Tap, so a test that expected the
  second press to hit the cooldown now presses three times (`PowerFeedbackGameTests`).
- **Passives that link two moves, by checking the other's state.** Live Fault (a crack under her own resonance collapses
  it), Pressure Skin (a shot is cancelled while braced, blasting or shelled), Read the Pulse (a felt heartbeat is marked
  and the next hit on it, in `LivingIncomingDamageEvent`, lands harder), Kinetic Sink (each shot broken calls
  `QuakeKit.relieve`). Each is a few lines where the two moves already meet.
- **A telegraph a beat before an aimed hit.** Seismic Lance marks the target's feet and strikes `LANCE_DELAY` ticks later,
  queued in `LANCES`. A test that checks damage at once must wait for it (the all-skills test exempts it).
- **Moving stat-bonus tests again.** Quake joined the no-stat-bonus list, so the discount and attack-bonus tests in
  `SkillTreeGameTests` moved to Empathic Mimicry and Electrokinesis. These are the powers that still have the generic
  nodes.
- **Photographs:** `tools/quake-kit-preview.init.gradle` (`uitest/QuakeKitPreview`) shoots every move, follow-up, skill and
  style into `build/quake-kit-preview/screenshots/`.

## Three actives in place of three passives (December 2026)

Short Fuse, Counter Balance and Wider Incision are the Rank III rewards of Fault Script, Counterforce and Surgical
Fracture (the recipe is [kit-design.md](../kit-design.md), "More actives"); `ExpansionSkills` still asks for them by id
and `skills/RankPerks` answers. Their slots hold three new actives, each its own class reading `QuakeGeometry`'s
`LIQUEFY_*`, `LOOSE_*` and `SKIP_*`, all routed through `QuakeSkills.technique` (from `AdvancedTechniques`),
`QuakeSkills.canTechnique` (from `ExpansionSkills.canUse`) and `QuakeSkills.followUp` (a Quake branch added to
`SkillCatalog`'s follow-up chain; Quake had none before):

- **`quake/Liquefaction`** (Faultwright): a ground zone aimed like Seismic Lance but at the floor (`aim` clips the look,
  steps back off a wall's face, then `QuakeService.findSurface`). Its place is fixed at the cast and it only warns for
  `LIQUEFY_DELAY`; then a server-ticked run re-applies Slowness and the Jump-200 no-jump trick every 10 ticks and damps a
  mob's own push (a player's client obeys the Slowness). The free second press sets it (during the warning, it sets the
  moment the ground turns). `QUAKE_LIQUEFY` is unbound with fixed origin and target so `QUAKE_LIQUEFY_SET` (same pair)
  supersedes it; a zone that ends without a blow sends the set at scale 0.5, which draws only the crust.
- **`quake/ShakeLoose`** (Counterforce): a disarm that never loses an item. The real stack stays in a map and on the
  mob's persistent data (`KEPT`), while a never-saved `Display.ItemDisplay` subclass (`Shown`, fed through
  `readAdditionalSaveData` because the setters are private) flies on a server-set arc. A real `ItemEntity` was rejected:
  hoppers take items whatever their pickup delay. It goes back into its slot when time is up (dropped if the slot was
  filled meanwhile), on `LivingDeathEvent` before drops are rolled, on server stop, and on `EntityJoinLevelEvent` for a mob
  that unloaded while loose. Numbness is one map read in `LivingIncomingDamageEvent` by the source's entity, so arrows
  count too. `QuakeGeometry.weaponHand` is where both the server throws from and the art shakes.
- **`quake/SkippingStone`** (Seamfinder): a hand-flown pellet, not an entity. Each tick it clips blocks and inflated
  hostile boxes along a `SKIP_SPEED` step and reflects off a face's normal (`QuakeGeometry.reflect`). Each step is drawn
  as its own `QUAKE_SKIP` piece (the first bound to her so first person sees it leave the visible palm), so the drawing is
  never ahead of the hit. A test that aims at the floor can only be hit by a skip, which proves the bounce without a
  wall build.
