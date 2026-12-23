# Shapeshifting: notes for agents

Forms, the body, Instinct, tricks, Suspicion and the tree (`shapeshift/`, `MorphClient`, `ShapeArt`). It also has the checklist for wiring a new power's tree and classes (see "Wiring a new power's tree and classes"). What the player sees: [shapeshifting.md](../../shapeshifting.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## How the body moves (December 5, 2026, on the shared rig)

- **`shapeshift/ShapeMotion`** bends all 10 gestures: a body that doesn't quite fit, moving from the spine. At rest it
  is `UNEASY` (one shoulder a little high, the weight on one hip). A change curls it up (`CURLED`: folded, the near
  shoulder hiked with a large `tilt`), then it unrolls through the new shape, and afterwards it tries the new weight
  from foot to foot: `rocking` sways the hips side to side (period 14) for a second after Sweep, Shed and the
  awakening, dying away. Guard curls behind the crossed forearms, Nightmare rears up crooked, Lunge throws the spine
  after the lengthening arm. The arms stay in `PowerArmPoses` and `FirstPersonArmGeometry` on `ShapeMotion`'s numbers;
  they leave the legs alone, so the `Beats` set `stand`.
- **The awakening is `SHIFT_AWAKEN`** (it was the shared one-handed `TEMPLE`, now removed; `HandMotion.oneHanded` has
  no gesture left): curled tighter round fingers at the temple, the shoulders hitching unevenly harder, until
  `ShapeMotion.AWAKENED` (30, which the `Spec` reads); then it unrolls, both arms thrown open low and wide, and rocks
  from foot to foot. The release in `PowerIntroService` shows the same held gesture again, which keeps its age.

## Reusable patterns from Shapeshifting

Shapeshifting (`shapeshift/`, stand-ins in `client/MorphClient`, art in `client/effects/setpiece/ShapeArt`,
`ShapeInstinctArt` and `ShapeTrickArt`) was built in November 2026, in phases 1 to 6 of
[docs/shapeshifting.md](../../../docs/shapeshifting.md); phase 7 is polish. It is rollable (not in `IN_DEVELOPMENT`).

- **A form's stats are free damage unless capped and paced.** A held form costs at most 3 stamina a second, under
  recovery, so its body is free to keep. Health was capped by tier but attack wasn't, and a player swings four times a
  second where a mob swings once: a Level 15 warden punched for 30 four times a second (Trello #212). The blow now goes
  through `ShapeshiftService.blow` (`ShapeshiftForms.attackCap`, 4 + 2 per tier) everywhere it is read (the attribute,
  `ShapeshiftHands.blow`, Instinct's `attack`), and a handless form's `ATTACK_SPEED` is `FORM_ATTACK_SPEED` (1). Any new
  stat a form gives needs the same question: what does it do for free, held all day?

- **The kit and where it lives.**
  - **Keys:** Morph (study, the form wheel, revert), Instinct (each form's own attack), Decoy, Reflection and Nightmare.
  - **Classes and their jobs:**
    - `ShapeshiftService`: forms, the body, kin and the shape history.
    - `ShapeshiftForms`: level bands, sizes, kin and the body a form gives.
    - `ShapeshiftTraits` and `ShapeshiftTraitService`: gifts and weaknesses.
    - `ShapeshiftHands`: what a form without hands can't do.
    - `ShapeshiftInstinct` and `InstinctMove`: Instinct.
    - `ShapeshiftTricks` and `ShapeDecoy`: Decoy, Reflection, Nightmare, Borrowed Face, the Doppelganger, cowed and
      turned creatures, and the awakening.
    - `ShapeshiftSuspicion`: Suspicion, exposure and the readers who see through a disguise.
    - `ShapeshiftChat`: speaking as someone.
    - `ShapeshiftSkills`: the 18-node tree, Apex Form and the three classes.
  - **Tests:** `ShapeshiftGameTests`, `ShapeshiftTricksGameTests` and `ShapeshiftSkillsGameTests`.
- **One art language.** Every piece is plates that flip from slate to brass. `ShapeArt` holds the primitives (`hull`,
  `scale`, `face`) and the palette (`SHADOW 1F2A3D`, `SLATE 3E6F86`, `SHEEN 8FCFC6`, `BRASS C29A5E`, `HIGHLIGHT F1ECE2`).
  `ShapeInstinctArt` adds `around` (a ring of plates about any axis), `streak`, `seamRing` and `loose` (a tumbling
  plate), shared with `ShapeTrickArt`. New moves reuse pieces where they can: Hybrid is `SHIFT_TOUCH` on yourself,
  Chimera `SHIFT_STUDY`, Apex Form's growth a `SHIFT_DECOY_BURST`.

- **A power still being built.** Put it in `ModAbilities.IN_DEVELOPMENT` (empty now; the new world's powers are kept out
  of these picks by their own rule, [new-powers.md](../new-powers.md)). `ModAbilities.rollable` keeps it
  out of every random pick (the Eclipse, the Formula, gifted villagers, retired-power swaps) while admins can still give
  it, and `ClassAbilityGameTests` and `SkillTreeGameTests` don't expect a tree or classes from it yet. It still needs a
  `power_balance.json` entry for every action, an intro `Spec` in `PowerIntroService`, a `MimicColors` colour and a
  `PowerIcons` entry.
- **Changing a player's hitbox.** `MorphBodies` answers `EntityEvent.Size` on both sides from two maps (server and client
  are kept apart because an integrated server shares entity ids with its client). Call `refreshDimensions()` after a
  change on each side; the client also re-checks every tick in case the form arrived before the body did.
- **Drawing a player as something else.** Cancel `RenderPlayerEvent.Pre` and draw a client-only stand-in entity (never
  added to the level) with the same renderer call, copying facing, head, swing, crouch and hurt flash each frame and
  the walk cycle each tick (`WalkAnimationState.update`). Check `UnseenClient.hidden` first.
- **Mobs that ignore someone.** Clear the target in `LivingChangeTargetEvent` (as Invisibility does). For mobs already
  fighting, erase `ATTACK_TARGET` and `ANGRY_AT` from the brain too, and check `hasMemoryValue` before `getMemory`:
  fetching a memory a brain doesn't register throws.
- **Attributes from a form.** Read them from one cached example per type (`ShapeshiftForms.example`), add transient
  modifiers with the `heroesevolved:shapeshift_*` ids, and keep health as a fraction across every change.
- **Swapping a body under cover (phase 2).** A model can't be clipped mid-render, so the change hides the swap: solid
  plates (drawn in the SOLID pass, which writes depth) close over the old body, the stand-in is swapped while the shell
  is shut, and the plates fall away from the new one. `MorphClient.Transition` holds both ends; `ShapeshiftGeometry`'s
  `COVERED`, `SWAP` and `SHED` are the one timeline the renderer and `ShapeArt` both read. Keep one stand-in per form
  per player during a change, or the old and new bodies fight over one and are re-created every frame.
- **Animate a state change, not a resync.** `MorphStatePayload.animate` is true only when the form really changes; a
  viewer who starts tracking you gets the state without the ripple.
- **A hull for any body.** `ShapeArt.hull` lays rows of hinged scales on ellipses that follow a body's outline (an
  upright profile and a beast's mound, blended by height over width). Each scale is a lit fan drawn with `Canvas.v`
  (package-private, so per-vertex colours work): a slate front and a brass back a hair apart, so a plate flipped past
  90° really shows its underside, darker at the hinge and paler at glancing angles. Studying, touching and the morph
  are three ways of driving the same hull (a scan band, a distance from the hand, two fronts).
- **Effects round your own body in first person.** Hiding them leaves the player seeing nothing; drawing them at body
  size fills the screen. Draw a wider version (a curtain about a block out) and cull it just below the eye. Measure
  from the current eye, which already sits at the new body's height when the hitbox changes at the start.
- **A form's own arm in first person.** NeoForge's `RenderArmEvent` gives the empty-hand pose already transformed: cancel
  it and render the form's `HumanoidModel` arm (`resetPose()` first) with its texture. Cancel `RenderHandEvent` at HIGH
  priority to show nothing for a handless form. `FirstPersonArmEvents` asks `MorphClient.formArm` so power gestures use
  the form's arm too.
- **Models on a GUI wheel.** `InventoryScreen.renderEntityInInventory` draws any cached, unspawned entity; scale it by
  its largest dimension and translate by half its height. The form wheel (`gui/screen/FormWheelScreen`) is opened by the
  server (`FormLibraryPayload`), answered with `MorphChoicePayload`, and the server throttles picks (`CHOICE_GAP`).
- **A form is a type plus an optional profile (phase 3).** `ShapeshiftForm` keys a creature by its type id and a person by
  `player:<uuid>`, saves a person's id, name and skin texture, and goes over the network with `ByteBufCodecs.GAME_PROFILE`.
  Compare forms by `key()`, never by type: two people are both `EntityType.PLAYER`. The library still reads phase 1's
  list of bare type ids.
- **A creature's own coat rides the same `Look` (December 2026: a brown wolf came back as the default wolf).**
  `ShapeshiftService.formOf` only took a look from MCA (`Villagers.look`), so every other creature became its bare
  type. `ShapeshiftForms.look` now copies the saved keys that hold a variant (`LOOK_KEYS`: `variant`, `Variant`, `Type`,
  `Color`, `VillagerData` and so on) from the creature's own save, only where they differ from the cached example (so a
  default-looking wolf is still the plain form). `Look.shared` names it with an id made from the look itself, so the
  same coat twice is one form, and no payload or save format changed. `MorphClient.creature` dresses every stand-in
  (the morph, a decoy, the wheel, Jade's `seenAs`) with MCA first, then `ShapeshiftForms.dress`, which merges the keys
  into the stand-in's own save and loads it back, as `/data merge entity` does. A new variant is one more name in
  `LOOK_KEYS`. Leave out keys that change size (a slime's `Size`, a baby's `Age`): the hitbox comes from the type.
- **Sitting shapes.** `MorphClient.copyPose` sets `TamableAnimal.setInSittingPose` from the wearer crouching on the
  ground (wolves, cats, parrots and any modded tamable); sneaking itself is untouched, so edges still hold. The player
  renderer's pose stack already carries the crouch drop (`getRenderOffset`, 1/8 down), so a creature stand-in undoes
  it as `BlockFormClient` does, or a sitting wolf (and every creature form while sneaking) sinks into the floor.
  Tests: `ShapeshiftGameTests.aCopiedCreatureKeepsItsCoat`; photographs: `tools/morph-variants-preview.init.gradle`
  (`uitest/MorphVariantsPreview`, flag `heroes.preview.morphvariants`, under a minute).
- **Drawing someone as another player.** `MorphClient.Double` is a client-only `RemotePlayer` with the copied profile.
  It takes the skin from the client's `PlayerInfo` if the person is online, otherwise from
  `SkinManager.getInsecureSkin`, and its customisation byte is set so the hat and sleeves show. It takes its owner's
  entity id, so arm poses keyed by id follow it, and so the `RenderPlayerEvent` handler must skip `Double`s or it
  draws them recursively. Hide your own double's name tag with `RenderNameTagEvent.setCanRender(TriState.FALSE)`.
- **Speaking as someone.** Cancel `ServerChatEvent` and send each viewer a system message built from
  `chat.type.text`, with the name's `SHOW_ENTITY` hover and `/tell` click copied from vanilla, so a bystander can't
  tell it apart. Commands never reach `ServerChatEvent`, so `/msg` stays honest for free.
- **Photograph a change by its progress, not by tick.** The preview's `watch(name, points...)` shoots on the render frame
  where `Transition.progress` passes each point, so the shots land on the same moments whatever the server's timing.
- **Many moves on one key (phase 4).** Instinct is one action whose move comes from the form (`InstinctMove.of`).
  Each move carries its own stamina cost and cooldown, kept per move, and its ordinal rides in the `SHIFT_INSTINCT`
  piece's scale (append new moves at the end). Traits (`ShapeshiftTraits`) and hand rules (`ShapeshiftHands`) are
  read from a living example of the form, cached per side, so a modded mob gets the traits of the vanilla class it
  extends and the client never predicts a use the server refuses.
- **A first-person effect from your arm starts at the hand you see.** A Lunge drawn from the shoulder sat on the
  crosshair. `ShapeInstinctArt.viewHand` puts the start low and to the side of the camera, as `ElectroArt.hand`
  does, and the tip is drawn thinner, with no seam ring, so the target stays visible.
- **A held creature's bands must pinch, not flare.** One row of plates hanging from a seam reads as a skirt from
  any camera above it. The grab draws two rows per band, one hanging and one standing, both tipped in at the
  points (a negative hinge angle in `ShapeArt.scale`), so each band reads as a cuff.
- **Side views of a move.** `TempestCamera.fix(at, lookAt)` holds a still camera for preview drivers (clear it
  with nulls). Keep the game in a third-person mode so the player's body is still drawn.
- **A body for mobs to chase (phase 5).** Decoy is a real, unsaved `PathfinderMob` (`ShapeDecoy`, `.noSave().noSummon()`)
  with no AI, so mobs can target it and hit it. `IEntityWithComplexSpawn` sends its shape in the spawn data, so a viewer
  who arrives late still sees the right body, and its renderer draws the same stand-in a morph uses. It cancels damage
  with no entity behind it (falls, fire) and bursts on the first blow.
- **A set piece's scale is clamped to 0.05–64 on the client.** A flag of 0 or -1 arrives as 0.05. Nightmare's viewer
  flag is 2 (a foe, who sees a warden) or 1 (anyone else); the first version used 0 and -1 and showed everyone the warden.
- **`SimpleAction.builder(path, unlock)` takes a tier (1–5), not a Power Level.** Passing 6, 10 or 15 locks the key
  forever (the HUD shows "[Level 15]"). Instinct had the same mistake (tier 3, Level 6) until phase 5.
- **A status that stops creatures attacking.** `ShapeshiftTricks` keeps one "cowed" map for confused and frightened
  creatures: a `LivingChangeTargetEvent` handler clears their target, a `LivingIncomingDamageEvent` handler at HIGH
  priority cancels their blows, and the tick moves frightened ones away with `DefaultRandomPos.getPosAway`.
- **Seen through by other powers.** `ShapeshiftSuspicion.read(reader, target)` is the one call: Telepathy's Read Mind and
  Vibe's Read the Vibe make it. The next power that should see through a disguise adds one line.
- **Growing a player (phase 6).** Apex Form puts a transient modifier on `Attributes.SCALE`: it syncs to every client by
  itself and resizes the hitbox. Two things must follow it: `MorphBodies`' size event multiplies the form's own size by
  `getScale()`, and `MorphClient` scales the pose stack before drawing the stand-in. Call `refreshDimensions()` after
  changing it, or the hitbox waits for the next tick (and a test FakePlayer never ticks).
- **Drawing a creature as someone else.** Borrowed Face sends a `MorphStatePayload` for the creature's id;
  `MorphClient.renderCreature` cancels `RenderLivingEvent.Pre` and draws the stand-in (a person's `Double`), and the
  StartTracking hook sends it to late viewers. Creatures keep their own hitbox. Sent with `animate`, a creature's
  change plays the same plates as a player's (December 2026, Sylar dropping his Company agent disguise): `update`
  makes a `Transition` sized from the creature's own body, and `renderCreature` draws nothing while the plates are shut
  and the old shape until `SWAP`.
- **Two target rules on one event.** The kin rule (`ShapeshiftService.target`, normal priority) clears a target to
  null; the "turned" rule (`ShapeshiftTricks.target`, low priority) must check its own map before returning early on a
  null target, or the kin rule wins.
- **Leaving the in-development list.** Removing a power from `ModAbilities.IN_DEVELOPMENT` makes it rollable and puts
  it under the catalog tests: add it to `SkillTreeGameTests.POWERS` (and its skip list if it has its own skill tests)
  and to `tools/verify-skill-content.py`'s expected set.
- **Wiring a new power's tree and classes.**
  - **The tree:** the power's entry in `skill_trees.json` (three lanes of six nodes; positions 1 and 4 active, 5 the
    capstone; a signature appended to a lane with `"requires"` set to that lane's mastery, `_1_2`).
  - **Routing:** a line in `SkillCatalog.Node.action` routes the tree to the power's own class. The classes are
    Ultimates: three rows in `combat/UltimateTable` and a `<Power>Ultimates` class ([ultimates.md](../ultimates.md)).
  - **Bookkeeping:**
    - an entry in `SkillTreeService.bonus`'s no-stat-bonus list, and a `forget` call where that class handles a respec;
    - an entry in `EvolutionTrials`;
    - a `case` in `PowerIntroService`'s release for the awakening.
  - **Names:** must match `en_us.json`; check with `python tools/verify-skill-content.py`.
- **Every Ultimate must cast alone.** `UltimateGameTests` casts each one with only a pillager near (and no friends), so
  a Support Ultimate must also help its caster.
- **A short history of shapes.** `ShapeshiftService` remembers the last eight shapes worn (`previous`, `history`,
  `lastCreature`) and when each change happened (`lastChange`). Quick Change, Hybrid, Chimera and Ambush Shift
  all read it; record it wherever a form starts or ends (`morph` and `end` both call `remember`).
- **Borrowing gifts without a shape.** Hybrid's traits come back from `ShapeshiftService.traits(player)` when no shape
  is worn, so every damage and fire hook that already asks about traits works for it unchanged. Its own tick calls
  `ShapeshiftTraitService.tick`. Gifts a client draws (wall climbing, the glowing senses) are left out: the client
  only knows worn shapes.
- **A bonus for one move.** Ambush Shift sets `ShapeshiftInstinct.bonus` around `perform` in `use`, and `hit` multiplies
  by it, so the first Instinct after a change hits harder without every move knowing.
- **Suspicion on the HUD.** `SuspicionPayload` (server to the wearer, only when the value moves a point or reaches 0)
  feeds `gui/SuspicionHudOverlay`, an almond eye under the crosshair that fills brass and flashes red past 70.
  Exposure locks Morph (`ShapeshiftSuspicion.locked`, checked in `study` and `morph`) and bursts the shape off with
  `breakForm`, which sends `SHIFT_EXPOSED` and no ripple (`animate` false).
- **One viewer sees something else.** Nightmare sends each player their own `SHIFT_NIGHTMARE` piece bound to the
  shapeshifter. `SetPieceClient.boundTo(piece, entity)` finds it, and `MorphClient` draws a roaring warden stand-in
  (`roarAnimationState`) in that player's place only on a foe's client.
- **A walking shell.** The Doppelganger is a `ShapeDecoy` with a walk vector: it steps along the ground on the server
  (up a block where it must, stopping at a wall). On the client, `ShapeDecoy.tick` advances its stand-in's walk cycle
  from its own movement.
- **Morph flags.** `MorphStatePayload.flags` carries per-wearer drawing rules (`PERFECT_COPY` hides your own gear in a
  person's shape). Add a bit here before adding a payload.
- **Voice chat stays on the voice thread.** Masking a speaker's voice would mean re-broadcasting audio to whoever is
  near, but `MicrophonePacketEvent` runs off the server thread, where the level can't safely be searched (Telepathy only
  reads routes published from the server tick). The planned Familiar Voice became Practised Manner instead.
- **Chat as someone is a server choice.** `HeroesEvolvedConfig.COMMON.shapeshiftChatImpersonation` turns it off. Nobody
  speaks as an operator (`ShapeshiftService.operator`, asked only by `ShapeshiftChat.speaksAs`), the copied person is told, and operators and telepaths who have
  read the speaker see who really spoke (`ShapeshiftChat.seesThrough`).
- **Guard the abuse, not the target.** Operators were once refused at `refusal` and `morph` to stop fake admin
  announcements, which also stopped every honest copy of an admin (tester report, December 2026). The only abuse was
  chat, so the op check now lives only in `ShapeshiftChat.speaksAs`; creative players were never refused, and spectators
  stay out because `Targeting` never finds them. Put a new limit on the misuse itself, not on who may be copied.
- **Photographs:** `tools/shapeshift-preview.init.gradle` (`uitest/ShapeshiftPreview`, flag `heroes.preview.shapeshift`)
  shoots every phase into `build/shapeshift-preview/screenshots/`.
  - To photograph what only a foe sees, the driver sends the foe's private piece to the local player.
  - A front camera behind a standing mob ends up inside it: move the player clear first.
  - Fixed cameras (`side()`) only see what is staged in front of them.

- **Block forms (Trello #219, December 2026).** A block is a third kind of `ShapeshiftForm`: type
  `EntityType.FALLING_BLOCK` (its 0.98 cube is the hitbox `MorphBodies` gives) plus an `Optional<BlockState>`, keyed
  `block:<id>`, saved with `NbtUtils.writeBlockState` and sent as a block-state id. Ask `isBlock()`/`creature()`, never
  `!person()`, wherever "a creature's shape" is meant (Hybrid's `lastCreature`, Chimera, Apex Form, Pack Leader, the
  Evolved trial all were `!person()` and had to change). The rules live in `shapeshift/ShapeshiftBlocks` (which blocks,
  the body, stillness); the drawing in `client/BlockFormClient`.
  - **Studying:** Morph with no creature in sight clips for a block (`ShapeshiftBlocks.inSight`); `Study` carries a
    `BlockPos` and the state, and `SHIFT_STUDY` with nothing bound draws the scan over a 1×1 cube at the piece's target.
  - **Settling is the server's call.** `ShapeshiftBlocks.tick` counts ticks with the position unchanged (under 0.01) and
    on the ground; at 60 it snaps the body to the cell's centre (`teleportTo`, with `setPos` for fake players whose
    connection drops teleports) and sends `MorphStatePayload.SETTLED`. **Wake on position alone:** the first version
    also woke on `!onGround()`, and a real player is briefly off the ground on the server right after the snap's
    teleport (until the client answers), so every block woke the tick it settled. The game tests' fake players never
    showed it; only the preview did.
  - **Drawing a placed block.** `BlockFormClient.draw` is `FallingBlockRenderer`'s call with three changes:
    `checkSides` true (faces against solid neighbours culled), the seed and light from the cell itself
    (`state.getSeed(cell)`, so the random texture rotation matches a real block there), and the model data from
    `getModelData`. Ambient occlusion and biome tint then come out exactly as chunk rendering's. Undo
    `PlayerRenderer.getRenderOffset` (crouching drops the body 1/8). It slides into the cell over `SLIDE` ticks.
  - **Only whole opaque cubes** (`isSolidRender`, full collision, no block entity): a translucent block would show the
    player's shadow, and a block entity's renderer isn't drawn by `tesselateBlock`.
  - **The tells we hid:** the name tag (never drawn: cancelling `RenderPlayerEvent.Pre` skips it), the missing outline
    (`RenderHighlightEvent.Entity` draws `renderLineBox` round the cell), Jade (`JadeClient` names the block through a
    block accessor). Left as clues: a hit lands on the player, and past entity reach the block pick goes through it.
  - **Mobs:** `ShapeshiftService.target` also clears a target when `ShapeshiftBlocks.unnoticed` (settled, not a hunter);
    on settling, hunters out of sight lose you and those watching become hunters.
  - **Tests and photographs:** `ShapeshiftBlockGameTests`; `tools/block-morph-preview.init.gradle`
    (`uitest/BlockMorphPreview`, flag `heroes.preview.blockmorph`, about a minute) checks settling in the real client.

- **The HUD must read the lock that actually refuses the action.** Morph exposure and per-form Instinct recoveries
  were invisible because only the generic action cooldown was synced. `AbilityAction.Recovery` (optional on
  `SimpleAction.Builder`) supplies the actual end and duration; `ShapeshiftService.recovery` includes exposure and
  wheel settling, and `ShapeshiftInstinct.recovery` reads the current form. Sync after a wheel choice or exposure.

## Three actives in place of three passives (December 2026)

Hollow Crowd, Apex and Long Con are the Rank III rewards of Decoy, Morph and Morph (the recipe is
[kit-design.md](../kit-design.md), "More actives"); `ShapeshiftSkills.decoyLife`, `healthBonus`, `drainPeriod` and
`personReach` still ask `has(player, id)` and `RankPerks` answers. Their slots hold three actives, each its own class
reading `ShapeshiftGeometry`'s `SKIN_*`, `FERAL_*` and `PECK_*`, routed in `ShapeshiftSkills.action` (Feral Hand's
free presses are that action's own `followUp`, so `SkillCatalog`'s chain needs no branch), forgotten in
`ShapeshiftSkills.forget` and cleared on `ServerStoppingEvent`. Drawn by `client/effects/setpiece/ShapeSkillArt`
(`SHIFT_SKIN`, `SHIFT_SKIN_SLIP`, `SHIFT_FERAL`, `SHIFT_PECK`); poses reuse `SHIFT_GUARD`, `SHIFT_SHED`, `SHIFT_LUNGE`,
`SHIFT_SLAM` and `SHIFT_TOUCH`. All three raise Suspicion as Decoy does. Tests: `ShapeshiftActivesGameTests`.

- **`shapeshift/EmptySkin`** (Infiltrator): `LivingIncomingDamageEvent` at HIGH cancels the next enemy blow or shot in
  `SKIN_TICKS` (never one that `BYPASSES_INVULNERABILITY`, and only from a foe `ShapeshiftInstinct.hostile` allows, so
  PvP holds). It still calls `ShapeshiftTricks.struck`, so Reflection answers a blow that found only skin. The step
  out is behind the attacker (its back, else either side, each checked with `SpaceTimeService.safe` on
  `StyleOps.ground`), or `SKIN_ASIDE` swept sideways when the attacker is past `SKIN_BEHIND_REACH`.
- **`shapeshift/FeralHand`** (Beast): claw, horn, jaw on `Signatures.hit` (it clears hurt time, so a quick press lands)
  with `mobAttack(player)`; the horn uses `ShapeshiftInstinct.knock`, the jaw Slowness VII for `FERAL_HOLD`; neither on
  a `Signatures.boss`. The drawing's scale (1, 2, 3) names the strike. Apex Form now requires it.
- **`shapeshift/PeckingOrder`** (Identity): the change waits `PECK_FLIGHT` ticks on the server, so it lands as the
  drawn plates do. A creature's new look is only a `MorphStatePayload` for its id (the morph shell, and Jade's name via
  `MorphClient.seenAs`, come free); a late viewer gets it from `PlayerEvent.StartTracking`. Its hitbox stays its own,
  as Borrowed Face's does. While pecked it is cowed with no daze drawn (`ShapeshiftTricks.hush`). Any hurt above zero
  (LOWEST priority, so cancelled blows don't count) breaks it with `SHIFT_EXPOSED`. `ShapeshiftTricks.giveBack` and its
  tracking handler leave a pecked creature's chicken alone, and the peck ending gives back a Borrowed Face it still
  wears. Players are never changed (their own client would disagree about their body), only confused.
  `SHIFT_PECK` is seeded with the caster's id (`SetPiecePayload.sendSeeded`) so the plates leave the hand they see.
- **Bootstrap trap:** `tools/rank-reward.py` writes the new node without `level`; `SkillCatalog` then defaults row 2 or
  3 to tier 4 and the tree fails to load ("Invalid skill tree"), so the balance dump can't run before
  `balance.py` sets it. Set the row's `LANE_LEVELS` value on the new node first (balance.py writes the same).
