# Containment Failure, the lives and the Asylum: notes for agents

Volume One's, moved here when it was taken out (January 2027). The classes it names are in commit `73bb94f4`; how to bring
them back is in [the overview](../README.md#bringing-something-back).

## Containment Failure: reusable patterns

The Wither (`wither/`: `RiftWitherEntity`, `WitherMoves`, `WitherGeometry`, `WitherArena`, `WitherEvents`; art in
`client/effects/setpiece/WitherArt` and `WitherFloorWave`; body in `entity/client/RiftWitherModel`; score in
`tools/generate-wither-music.py`). Rebuilt in November 2026 after the user called the first version "low quality and
nothing like Cataclysm": a scaled vanilla Wither in an empty 81-block disc with hairline effects and a muddy score.

- **A boss is a body first.** The rebuild's biggest win was a real creature: `RiftWitherModel` is a hierarchical model
  (yoke, stretching IK necks, hinged ribs, clawed arms, a tail with follow-through) whose bones end exactly at
  `WitherGeometry`'s anchors, posed by keyframe curves (`k(t, ...)`) on synced action age, and drawn with two emissive
  layers (eyes and star; fractures that brighten each phase). Scaling a vanilla model up never reads as a boss.
- **Give a large boss actual motion and a combat rhythm.** `WitherGeometry.chain` picks range-sensitive phase chains;
  `WitherMoves.tickMotion` moves the body over several ticks with collision substeps, fixed endpoints and a
  once-per-fighter hit set. A blocked descent must not damage the unreachable marked floor.
- **Make the room's counterplay visible in the warning.** Ribbreaker sweeps the real body along its lane when the windup
  starts (`WitherMoves.warn`); if stone is in the way the warning draws a burst glyph there, so baiting it into a pillar
  is something a player can plan. A hovering boss is snagged by any 1-high block, so the generator keeps rubble against
  pillar plinths and remains at the wall's foot, never loose on the fighting floor.
- **Real floor, no entities.** The rolling pulse lifts the actual floor blocks in a ring (`WitherFloorWave`, a
  `RenderLevelStageEvent` renderer reading the running `WITHER_PULSE` pieces), each by `WitherGeometry.lift`, the same
  height the server's hit uses, so "jump it" is honest. One-off chunks (slams, crashes, the death's ribs) are
  `QuakeDebrisEntity`, which never removes or places a block.
- **A body passing through a breach.** The breach's near-black fill is drawn after entities, so whatever is behind its
  plane is hidden from the front; the renderer also shrinks the body by how far its feet are behind the plane
  (`RiftWitherEntity.gateDepth`, synced gate position and yaw; `RiftWitherRenderer.size`). The same pair does the
  summoning-site swallow and the arrival out of a tear over the dais. The tunnel behind a breach recedes away from the
  camera, so it has depth from either side.
- **"Too easy" is a numbers problem first.** The first rebuild looked right and the user still called it too easy: 440
  health (25 s at the damage cap), 6 to 14 a hit, 11 attacks in 37 s, a 2.6 s slump after every chain. The harder pass
  (`WitherGeometry.castWindup`, `restScale`, `spentTicks`, `damage`) raised health to 720, roughly doubled damage with
  +15% a phase and Wither II, cut windups 14% and 26% in later phases, made every third bite, rake, slam and charge a
  feint that holds its coil (synced as `ACTION_WINDUP`, so the warning and the pose still fill exactly to the hit),
  added combos through the chain (`quickFollow`: tether into bite, a missed charge turning back), and reached 18 attacks
  in the same 37 s. Measure attacks a minute and damage a hit before and after, and test the feints and combos.
- **A boss bar built from the boss** (Bosses'Rise; the Wither's first, Sylar's and the Living Seal's on December 21,
  2026). `client/PaintedBossBar` is the one subscriber to `CustomizeGuiOverlayEvent.BossEventProgress`: it asks
  `combat/BossBars.of(name)` whose bar it is (by the name's translation key; common code, so `BossBarsGameTests` asks
  it too), cancels only those, and draws a generated frame, the channel filled in the phase colour with notches, a pale
  trail easing down after a hit, the glow map tinted the phase colour (pulsing), and the name centred above; a painted
  bar takes 60 pixels, so anything placed under the bars asks `PaintedBossBar.height` (`TimeHeldClient` assumed 19).
  Each boss is one `Style`: `WitherBossBar` (bone shaft, rib teeth, three skulls), `SealBossBar` (crystal blade, wings,
  the Seal on its chest, knot sockets lit from `EndClientState`, sparks riding the rings), `SylarBossBar` (a watch's
  works and a pocket watch with a ticking second hand; in the End the Seal's star in his case, its rings round it).
  Textures come from generators on `tools/bar_canvas.py` (`generate-seal-assets.py`, `generate-sylar-bar.py`; the
  Wither's own predates it); never paint a PNG by hand. What it took: **a bar named with a literal is invisible to
  the key lookup** (Sylar's two bars and the End's were built with literal names and renamed only on their first
  update), so every boss bar gets a translation key from construction. **A prefix can catch a bar that isn't
  the boss's**: `wither.heroesevolved.` also matched Claire's hostage bar under the Wither's and drew her a second bone
  bar with skulls; `BossBars` excludes it and the test keeps it vanilla. **An emblem has to read at 2 GUI pixels a
  line**: rings over a soft round void read as a spoked wheel (wrong for the Seal, which must never hint at Sylar's
  gears), so the Seal's rings sit on a dark scaled keel instead; light (Sylar's Inheritance rings) is drawn after the
  frame's outline pass, or every gap over the sky gets boxed in ink. Preview: `tools/boss-bar-preview.init.gradle`.
- **Minions a boss throws should land where the warning said.** Bone Brood flies each wither skeleton on the shared
  `WitherGeometry.spewArc` with its AI off and invulnerable, sets it down exactly on its mark, then turns its AI on
  (`WitherMoves.Spew`); the art draws the same arc. Every summoned body is tagged (`WitherMoves.BROOD`): drops and
  experience are cancelled, its own skulls pass it by, it crumbles after 30 s, and a cap per party plus a per-phase
  cooldown (`RiftWitherEntity.broodReady`, skipped in the chain when not ready) keep the floor from flooding.
- **A dragged actor needs its chunks.** The summoning-site Wither is pulled several blocks; force the 3x3 chunks round
  the breach while the encounter runs, and give the intro a watchdog on the arena clock so a stalled actor still
  leaves the breach usable (`WitherArena.tick`).
- **Fake players are not in the level's list.** The first detonation looped `level.players()` and missed every game-test
  fighter. Area effects that must reach the whole fight ask the boss's party too (`RiftWitherEntity.everyone`).
- **Time an encounter on its own clock.** `WitherArena.clock` advances once per `tick`, so the exit's opening, the
  knock-downs and the close can be stepped in a test by calling `tick`, which game time can't be.
- **Server reads don't wait for sync.** `exposed()` read synced state that only updates on the next tick, so a crash on a
  move's last tick looked unexposed; on the server it reads its own fields.
- **A death scene can end the fight with a set piece.** Thrash, ribs burst, rise and swell, drink the room in, detonate
  (`WitherMoves.deathTick`): `WitherArena.blast` knocks every unshielded player flat with the Last Day's `DazePayload`
  (blackout, ringing, blinking awake) and holds them down; a raised shield facing it or a `NuclearShields` power holds.
  The exit tears open where it died while they are still down, and the prizes are thrown out of it.
- **Test whether the counter can physically be used.** `anchorGlassHasRealReachableOpenFaces` casts an actual
  player-height block ray from all four sides of each pylon to its heart. It caught a brick under the cradle that
  blocked two of the four faces.
- **Powers answer locks through one table** (`combat/BossLocks`, November 25, 2026). The user's rule was that a boss is
  beaten with powers, not a sword. Each phase is built from locks (`WitherGeometry.locks`): the Star Ward and its
  skulls; the mending brood, the feeding hearts and the Hunger Mark; the discharge, the open star and the hearts. Every
  power has a key with a role, a strength and a channel: its **hits** count more against the lock's target
  (`hitFactor`: plain weapons half, a power's blows in full, a strong key 2.5x), an **aimed** use answers it
  (`BossLocks.used`, called from `AbilityUseService` after every successful use, finds the `Lockable` the player
  looks at), its **kit** already does it (anything that `setOwner`s a projectile returns a skull), or a use in the
  moment (**timed**: `usedWithin`) avoids the blow. The fight, the glints (only the local player's power's keys)
  and `everyPowerHasAStrongAnswerInEveryPhase` all read the table. The Guide listed each power's answers too, until
  the user made the book's boss chapters Isaac's paintings only (December 19, 2026): the glint is where a player learns them. That test caught two
  gaps at once: Hydrokinesis with nothing strong in phase one, and a Mark with only one role.
- **Lock targets are real entities, not blocks.** Glass in a pylon could be broken only by powers that break blocks.
  A `HungerHeart` is a `Monster` with no AI in `c:bosses` (so it can't be frozen, lifted or embedded), so every power
  that hits creatures hits it. It handles its own health (no invulnerability frames, a per-hit ceiling), tells
  the boss in `heartBroken`, and is drawn by the boss's aura (`NoopRenderer`) from a synced bit field (`HEARTS`).
- **Curses are real effects** (`ModItems.HUNGERING`, listed in `BossLocks.curses()`), so milk and every power that
  clears effects lift them as well as the aimed cleanse.
- **A gate makes a lock a lock.** Taking only a quarter of each blow is just a slower fight. The ward also refuses
  any blow that would take the Wither below seven tenths (`WARD_GATE`), like Helvar's health gates. Heals never lift
  it back into a beaten phase (`mend`, `phaseTop`).
- **Finding a fake player near a lock.** Game-test players and other mods' fake players are not in the level's
  entity lists. `BossLocks.Party` lets a boss hand over its own party (`RiftWitherEntity.everyone`), so a cleanse
  aimed at an ally finds them.
- **Lock tests wait for the pocket.** Entity queries in a freshly forced chunk return nothing for a few seconds,
  so an aimed answer or an ally search right after `enter` finds nobody. Those tests run at tick 100.
- **Stage aimed answers from the ground.** A preview that placed the player in mid-air saw them fall a block
  before the use, which turned their aim 13 degrees off a heart (the window is 11). Set the feet on the floor, then
  aim.
- **A solid crystal is dark at night.** `Canvas.shard` lights solids by the sun, so a heart drawn in the SOLID pass
  alone read as a grey lump under the Ossuary's night sky. Draw the same shard again in the GLOW pass as lit glass.
- **More ways to fight, faster** (November 25, 2026). The user wanted it faster and more creative, and noted that
  players arrive with strong gear from other mods. Four moves joined the bite, rake, beams, rain, pulse, hook, charge,
  slam, spires, brood and discharge: **Breach Step** (a gap closer: it falls into a tear and comes out of a second
  one past its focus, facing back; `RiftWitherEntity.step` sets `GATE`, so the renderer's existing shrink-behind-the-plane
  draws it coming through), **Tail Reap** (a low full circle answered by a jump; `atItsBack` makes a fighter hugging
  its back meet the tail first), **Bone Cage** (a hold that any power use breaks, `BossLocks.lastUse`; its three
  mouths follow) and **Starving Well** (a moving hazard that pulls and collapses). Chains are three or four moves, rests
  and slumps are shorter, side heads fire half again as often, and a far fighter is reached by a step, not a walk.
  `fasterPaceNeverCutsAWarningUnderItsFloor` checks that no phase, feint or Starving pushes any windup under its
  floor.
- **Gear-proofing is three rules.** Caps as fractions of its health (5% a blow, 2.5% a second) stop one-hit kills
  whatever the weapon; 30% of each of its blows is `heroesevolved:star_hunger` (in `bypasses_armor`), so armour can't
  zero it; heavy blows add 5% of the target's maximum health, so extra hearts can't either. A returned skull is a
  counter and skips the per-second budget, like a backfire.
- **Gear-proofing, part two: `combat/BossGear`** (December 18, 2026), shared by the Wither, the Seal and all three
  Sylar fights. Blows × `hearts(target)` (√(max health / 20), 1 to 2.5, players only). One `BossGear.Read` per attempt
  (`RiftWitherEntity.gear`, `EndDamage.gear`, `SylarEntity.gear`, `FrozenCityFight.Fight.gear`): call `plainBlow(clock,
  raw, budget)` with the blow before the caps and the listed per-second budget, then multiply both caps by `cap(source)`;
  measure against the listed budget, never the tightened one, or the read feeds itself. Give effects through
  `afflict(target, effect, clock, fallback)` and call `tick(clock)` each tick, so an item that refuses an effect, or strips
  it within two ticks, is answered by the fallback (Wither II → `WitherGeometry.WITHERED` star hunger; Riftbrand →
  `BRAND_REFUSED` seconds of drink); `proofCount` sizes the brood (`WitherGeometry.broodCount(phase, fighters, gear)`).
  Only `BossGear.unstoppable` skips a boss's rules; `BossLocks.plain` now counts any item with attack damage, any other
  mod's damage type and any other mod's projectile as a plain blow (modded swords used to count as a power's).
- **One bad id empties a whole tag.** `ends_bosses` first named `minecraft:fell_out_of_world` (the void's id is
  `out_of_world`); the loader dropped the tag, so not even `/kill` ended a boss. `trueDamageFromOtherModsIsCappedLikeAnyBlow`
  checks both members; read `Couldn't load tag` in the run log after adding one.
- **A moving hazard drawn by re-sent pieces doubles** if a piece lives longer than the gap between sends: the Starving
  Well showed two stars until it was re-sent every 2 ticks with a 3-tick life.
- **Holding a fake player needs `setPos` after `teleportTo`.** NeoForge's fake players ignore `teleportTo`, so the
  cage's hold falls back to setting the position.
- **Staging: never cancel and start on the same server tick.** The first cage and well photographs lost their
  warnings because the preview's reset sent `WITHER_CANCEL` on the tick the move started (`superseded` counts equal
  timestamps). Reset a few ticks earlier.
- **Scale to the party's strength, not its headcount.** `RiftWitherEntity.strengths` keeps each joiner at the strongest
  they have been (`strengthOf`: awakened power or not, Power Level), re-read every five seconds so a mid-fight level-up
  counts; health and hearts follow the sum and only rise (`rescale`), while its blows (`blowScale`), warnings
  (`windupScale`, never under the floors) and side-head rate follow the fighters present. A test caught that a small
  windup bonus rounds away on a short move: check it against a clearly weaker party.
- **Every move has a floor and an end pose.** `castWindup` never goes under `floor(move)` (8 ticks for the bite,
  10 for the hook, 12 with an area mark), however fast a later phase or Starving makes it. `hold(move)` is the end
  pose before the window opens.
- **Cancellation must invalidate queued work.** `WitherArena` captures a generation when it queues the formation actor
  and rejects stale actors in `swallowed`.
- **Replace the construction before the vanilla explosion.** `WitherEvents.formed` intercepts a newly made invulnerable
  native Wither in `EntityJoinLevelEvent`; a second construction refunds its ingredients.
- **Keep retreat useful without providing a firing nest.** A sheltered return alcove behind a baffle: `sheltered`
  excludes both outgoing damage and targeting there. Release only chunk tickets the encounter took.
- **A canceled warning must stay canceled.** `WITHER_CANCEL` outlives every Wither warning; cancel on an earlier server
  tick than starting the next pose (`superseded` includes equal timestamps).
- **A ray with no entity needs an empty collision context** (`CollisionContext.empty()`), and **a broad-phase box is not
  a circular impact** (`RiftSkull.onHit` measures from each hitbox to the impact).
- **Preview after the transfer settles,** and stage tears and bodies with a fixed `TempestCamera` shot per beat
  (`WitherPreview` for the story beats, `WitherReworkPreview` for every move and the live AI, `WitherLocksPreview`
  for the locks). For close-ups of a heart, place the camera straight down one of the cradle's open faces: from a
  diagonal, the corner talons hide it.
- **A room that comes apart is one class on the arena's clock** (December 2026, `wither/Ossuary`; branch
  `wither-revamp`). `WitherArena.phase(n)` hands the phase to `Ossuary.phase`, which queues every break as a task
  on the arena's own tick count (the wall's arcs, the rib, the hide's sheets, the channels, the fissures), so a game
  test steps the room with `WitherArena.tick` and a skipped phase still breaks what it would have. Nothing is
  remembered: the blueprint puts every cell back (air included) before the next attempt, so `reset` only clears lists.
- **What breaks is marked in the blueprint or computed from the geometry class, never hand-listed.** The hide is
  `@wither:skin`, the floor's cracks `@wither:fissure`, the channel's glass, bed and lamps `@wither:channel`, `:bed`,
  `:node`; the wall's arcs come from `WitherGeometry.BREACHES` and `inBreach`, with a pier left under every rib's foot
  (`pier`), so the vault never hangs in the air. A marker's cell keeps its block: add the marker to the state the
  generator already put there (`here + ' @wither:fissure'`).
- **Break the room only where the fight never reads it.** Everything the fight or a test reads stays: the flight
  volume, the pillars' feet, the anchors, the arch with the way in, the arc behind the south pylon. The fighting plane
  stays flat: channels are glass flush with the floor over a bed that changes (basalt, froglight, lava), fissures are
  magma in place of paving, a slam's scar swaps paving for fused stone and rubble at the same height. Telegraphs are
  drawn on a flat floor and a hovering body snags on anything that rises.
- **Magma and lava as light only.** `WitherEvents.hotFloor` cancels `HOT_FLOOR` damage in the cage, and the lava sits
  under glass with stone on every side. Say so in the doc and the fight (a chat line or the look of the cracks), or players avoid them.
- **A fallen wall needs three guards.** A player who walks off is caught by the arena's own bounds check and pays for
  it (`WitherArena.fell`: a share of health through the boss's own damage type, never lethal, then the way in), so the
  fall is no free dodge; the charge's lane stops at the rim (`WitherGeometry.offFloor` in the sweep) so the body
  never ends in the void; and whatever lands on the floor as new cover (`wither_rib_fallen`) is drawn falling first
  with its footprint on the floor, hurts nobody, and moves whoever stands there just inside it (`clearLanding`).
- **A custom sky is one small class.** `client/effects/WitherSky` registers `DimensionSpecialEffects` under the id the
  dimension type's `effects` names and draws in `renderSky` with vanilla's position-colour shader (dark dome first,
  then everything else additive). It reads the boss's synced phase from the level, eased, for its tint. A shader pack
  paints its own sky over it ([shaders.md](../../agents/shaders.md)), so nothing may depend on it.
- **A curve that leaves the wall straight up must be walked by its own length.** The vault's ribs stepped evenly in x
  along a superellipse, so the first step rose seven blocks and every rib floated four blocks above the wall for a
  month, hidden by the dark. `rib_point` now walks the curve's arc length (a table, then `bisect`). A game test now
  looks for bone at each rib's foot. Check any generated arch where it meets what holds it.
- **Photograph a room's breaks from where nothing stands in the way.** The first shots of the wall falling were taken
  through a pillar, and one from inside a plinth. Before placing a camera, check the line from eye to target against
  the geometry class's pillars and anchors; `WitherRoomPreview` is the driver to copy for a room.
- **Then it fights with the room it broke** (December 2026, part 2: `Move.UNDERTOW`, `Move.VAULT`). A move that needs
  the room in some state asks one `...Ready()` on the entity (`undertowReady`: an arc of wall has fallen;
  `vaultReady`: the hide is shed, nothing is still falling, a marked rib stands within `VAULT_NEAR` of its focus) and
  the chain gives way when it is false (no rib, so it slams; no gap, so the chain's next move), like `broodReady`.
  New `Move` values go at the END of the enum: a warning's seed carries `ordinal()`.
- **A force that lasts is an impulse the client adds, never a velocity packet a tick.** The Undertow first set each
  player's delta with `hurtMarked` every tick: a standing fighter moved 3.3 blocks in three seconds and could neither
  walk against it nor jump, because every packet replaced their own steps. `network/ImpulsePayload.push` sends a small
  vector the client adds to its own motion; the same numbers then dragged a still fighter 9.2 blocks in the real
  client (`WitherRuinPreview` measures it with no keys held), and walking, jumping and flying all still work. On the
  ground a steady push of v a tick drifts about 2.2 v a tick; in the air nothing slows it (about 11 v), so the air
  gets its own share (`UNDERTOW_AIR`). The server keeps what it asked of each player (`RiftWitherEntity.dragged`) for
  tests, since a fake player never moves. Mobs have no client: add to their delta on the server.
- **A pull's shelter is one test the server and the drawing both ask.** `WitherGeometry.lee` is the real collision
  ray (stone within `UNDERTOW_LEE` between the feet and the gap, at the knee or the chest), and it takes a `Level`, so
  the art asks it of the client's own level and a wall a power raised counts with no extra code. `WitherArt.flow`
  samples it along forty rays to the gap every ten ticks; the streaks skip the pockets, and the points where open air
  meets a pocket are joined ray to ray into a thin outline. Drawn as a bright dash per ray, the same data read as
  litter on the floor; joined, it reads as "stand here".
- **Who a pull spares is the lock the discharge already has** (`BossLocks.key(p, Lock.UNBLOCKABLE)` in
  `WitherMoves.tideShare`): a brace takes a share, a dodge or a stop used within `UNDERTOW_GRACE` takes all of it, and
  the flash is the existing `WITHER_SPARED` piece. No new table and no second question.
- **A warning that crosses the whole room is outlined at full length on its first tick.** Vaultfall's band first
  filled from the rims as a faint wash: from the floor it could not be seen until half the windup was gone, and one
  pillar hid the rest. Both edges are now bright from rim to rim at once, and only the fill and the rungs tell the
  time (`WitherArt.vaultBand`). The hooked rib glows overhead with a thread from the claw, but the floor mark is the
  one a fighter reads.
- **What falls is drawn by the function that hits.** `WitherGeometry.vault(z, t)` is the rib's curve,
  `vaultFallen(age)` how far it has dropped and `vaultLands(z, x)` the tick each length strikes. `WitherMoves.tickFall`
  hits a fighter when the bone reaches their height and throws debris at each length's own tick, and
  `WitherArt.vaultfall` draws the same lengths. The real blocks leave when the windup ends (`Ossuary.tear`, by the
  `wither:rib` marker the generator writes) and the scar is placed when the last length lands
  (`Ossuary.vaultLanded`), so blocks never cover the drawing.
- **Dust is many small puffs, not a volume.** Soft clouds four blocks across at alpha .55 along the landing line drew
  as grey tents over the floor. The Wither's other clouds stay under 1.5 blocks and .45; the fix was small short
  puffs each side of the line.
- **A move that spends the room needs the room's status to say so.** `Ossuary.status()` counts the ribs pulled down
  beside the stumps, so the admin console's live line shows what cover is left, and `WitherRuinPreview` checks the
  fight against that line.

### Claire in the cage (December 18, 2026)

Once the way back is won, Claire hangs in a cage over the dais and the Wither drinks her life to heal ([claire.md](../../claire.md)).

- **A hostage is a second bar and a lock, not a second boss.** `ClaireCage` is one helper the Wither ticks
  (`RiftWitherEntity.claire`): a `ServerBossEvent` for her life, a `StoryActorEntity` in the cage, and a
  `ClaireSpool` that is a `BossLocks.Lockable` on the existing `SHIELD` lock, so every power's answer already in the
  table breaks it. No new key table, and the hearts' rules (sheltered refusals, plain chip caps, returned skulls)
  apply as written.
- **Heal from what the blow took, not what was swung.** The drink first owed `amount` from `hurt`, before the boss's
  armour: it healed more than the blow cost (`WitherGameTests.claireHangs...`). It now owes the health actually lost.
  A drink is also capped by her life and by the top of the phase (`mend`).
- **Harder must stay fair.** Her fight gives fresh lives once (`ClaireData.refresh`, `BossLives.set`) and caps a
  rematch's tier (`CLAIRE_REMATCH_CAP`), since a re-fight with her in it is forced on players who won already.
- **Displays for a set piece that must not save.** The cage is `Display.BlockDisplay` parts built from NBT
  (`CagePart`, `shouldBeSaved` false, centred by translating `-turn * size / 2`), cleared by tag on reset
  (`ClaireCage.clearLeftovers`), so a crash never leaves a cage in the Ossuary.
- **Pack a hostage's state into one synced int.** `RiftWitherEntity.CLAIRE` carries held, cut, life (7 bits), drinks
  and the spool's health; the art reads it, and the multiplayer check's `story` step reads it on a real client.

### The chapter's title over Claire's fight (December 22, 2026)

The user: "for the wither fight to save Claire: Volume One, Chapter Four, Fight or Flight", and "Make sure in the Wither
cutscene it shows Claire trapped at the top in her cage". `wither/WitherTitle` decides who sees it and holds the boss,
`ChapterFourGeometry` has every place and time (both sides), `cutscene/ChapterTitles` plays it.

- **A title that opens a fight holds the boss's arrival, not the fight's start.** `RiftWitherEntity`'s arrival branch asks
  `WitherTitle.holds(this, t)`: at 0 until the film reaches the dais, so its landing happens *in* the film, and at its last
  tick until everyone has seen or skipped it, so it never speaks over the card. Everything after is the same fight.
- **People come through a breach one at a time.** It waits five seconds for whoever stands by the breach outside
  (`WitherTitle.WAIT`), lets late ones into the rest of it until the lens reaches Claire, and after that they are simply in the
  room. Nobody already fighting is ever taken out for a friend who hasn't seen it.
- **Something hung high needs two shots in the one move: close, then wide.** Claire's cage hangs 26 blocks over the dais, 47
  degrees up from where the party stands: too far to know her by, and cut off by the letterbox. On the way `TitleMove.focus`
  turns the lens squarely to her and narrows it to 15 degrees (at 24 she was a red dot), from as high as it can stand, so
  the cage's floor doesn't hide her. The last frame is by the floor with a 70-degree lens: their backs, the Wither, the card
  and her cage, all in it. `ChapterFourGameTests.clear` measures both.
- **Plan a lens over real blocks before filming it.** The first path went by a broken pillar that filled half the picture for
  three seconds. The blocks are on disk: a blueprint is text, and a preview's saved world has the rest (`region/*.mca`), so a
  forty-line ray caster in Python showed every shot of a path in seconds, and matched the photographs.
- **Measure the pace, don't guess it.** `TitleReads` (game tests) counts how long the lettering is wholly in the picture (three
  seconds at least; both titles have over four) and how fast the lens turns (never over 50 degrees a second: at 59 the turn
  up to Claire was a swing). It caught a path whose points were at different heights, which ran the lens off the words.

## Lives, the last light and the Asylum: reusable patterns (December 2026, Trello #257)

Each player has three lives against the Wither, ever, and three in each attempt at the finale (`combat/BossLives`, a `Lost`
attachment copied on death). In the finale the third leaves them on one knee ("Out of lives in the End", below). Against the
Wither the third cancels the death, sets off the last light (`Piece.LAST_LIGHT`, `LastLightArt`: 15% of the
boss, a 30 s `Amplification.lastLight` for allies) and admits them to the Asylum (`asylum/Asylum`, its own dimension:
eight seeded trials in a wing drawn by `tools/draft-asylum.py`, home through the light with `PowerWipe.unmake`).
Player page: [the-asylum.md](../the-asylum.md).

- **Count lives at LOWEST priority, after the fights' own death handlers.** `BossLives.died` runs last and skips an
  already-cancelled death, so the End's HIGH anchor and the fights' drop stashing see an ordinary death until the third.
  Another LOWEST listener runs before or after it in an order nobody chose: one that must not see the last light as a
  death asks `BossLives.spares` (the rewind's death offer used to carry a player out of the Asylum back into the fight).
- **A rewound death gives its life back** (`BossLives.rewound`, called from the rewind's `restorePlayer` with the lives
  in its copy of the player). Something else that undoes a death should call it the same way, never set the count.
  The Asylum is entered at the next server tick (`Asylum.PENDING`), never inside the blow that felled them.
- **A cancelled death must be healed, and cancel only the deaths you mean.** `BossLives.died` once cancelled every death
  of anyone with a stay and left them at 0 health: the client showed the death screen, and its respawn (no
  keepInventory) left everything they carried behind. `Asylum.fell` now takes only the pending tick and a death inside
  the Asylum, sets health back to full and puts them at the start of their room; elsewhere a stay-holder dies normally.
- **Ask one question for "is this player fighting".** `BossLives.fight(p)`: in the Ossuary while the Wither is alive and
  not dying, or in the End's party in its arena. A death anywhere else costs no life.
- **Entities added to freshly forced chunks are not found at once.** `addFreshEntity` returned true but
  `getEntities` saw nobody for many ticks while the wing's chunks came up to entity-ticking. The greeting waits until
  Hiro is found (up to 10 s); the game test waits with `startSequence().thenWaitUntil` until all three people are found,
  not a fixed delay, which failed again once the wing grew longer.
- **A blueprint laid over itself keeps its containers.** Placing the same chest state leaves its block entity, so a
  reused wing's chest still held the last stay's stones (the test found five weights for two). Empty containers
  (`clearContent`) whenever a structure is rebuilt in place.
- **A puzzle's "lamps" are two blocks that differ at a glance, not redstone lamps.** Lit and unlit redstone lamps
  barely differed in the Asylum's bright room (the first photographs); the Lamps now swap shroomlight and polished
  blackstone, the same two blocks as the pattern they copy, and `Asylum.pull` sets them itself (levers on posts, the
  vanilla toggle cancelled). Read the state back from the blocks: it can't drift.
- **Puzzles from a seed, with a check for fairness.** `everySeedMakesFairPuzzles` walks 400 seeds: no bell twice
  running, every lamp pattern reachable and at least three pulls (five lamps flipped in threes can't make every pattern:
  pulling 0, 1, 3 and 4 changes nothing), the path crossing the floor stone by stone, and a way through every maze.
- **Hold the people's `ServerPlayer`, not a UUID** (`Asylum.HERE`, `PENDING`): game-test players are in no player list.
- **Two tests that reset the same saved data go in different batches.** Both walk-throughs built wing 0 side by side.
- **Rematches go through the boss's own health and hit helpers (December 2026).** `BossRematch` is applied where each
  fight already sizes itself: `RiftWitherEntity.rescale` and `blowScale`, `SealFight.rescale` and `blows()`,
  Inheritance Sylar's `damage.scale` and `EndMoves.hit` (stage SYLAR only: the Seal's moves go through `SealFight.hit`),
  `SylarEntity.begin` and `hurtFoe` (the Collection), and `RenegadeFight.party` and `blows()`. Each fight holds its tier
  for the attempt (only raised, like party health), and a renegade's falls back to 0 when its fight cools down. Wins are
  counted in `WitherArena.victory`, `EndBattle.startVictory`, `CollectionArena.defeated` and `RenegadeLoot.award`.
  Test: `combat/BossRematchGameTests`.
- **Only a power that teleports moves a mob through walls (December 2026).** Barry walled renegades in and they got out:
  every renegade's leash (`RenegadeFight.blinkHome`, ten seconds alone past `HOME`) teleported it home whatever its
  power, and boxing one in is exactly what makes it give up its foe (`RenegadeWits` stuck, then shunned) and start that
  clock. Invisibility's vanish and Flight's dive also `teleportTo`'d straight to the player. One question now,
  `MobMoves.teleports(power)` (Space-Time and Vibe): only those blink home (and not while nullified); the rest walk
  and, walled in, stay put and heal there. A move that relocates without that power is swept (`SpeedService.swept`, as
  blitz and skyburst already were) or needs a clear straight way (`MobMoves.clearTo`), and its strike lands only if it
  arrived. A new renegade or boss move that sets a position asks the same. Tests:
  `RenegadeFightGameTests.walledIn*`, `boxedInOnlyATeleportMoveGetsOut`.
- **Letting out means letting out someone who is in (December 2026).** `Asylum.release` always ran `home`: anyone with no
  stay was sent to their bed, healed and given every life back, and with `unmake` lost their power. The console's
  Cancel all events releases every online player, so it sent the whole server home (and moved the admin preview's
  player away from the towns it was about to merge); "home through the light" wiped a player who had never been in.
  It now returns false and does nothing unless they have a stay, are pending or stand in the Asylum, and only a stay is
  unmade. An admin "cancel" or "release" written for everyone must be a no-op for anyone it doesn't hold. Test:
  `AsylumGameTests.lettingOutSomeoneWhoIsNotThereLeavesThemBe`.
- **A boss that talks first holds the room, not the players' controls** (`wither/WitherSpeech`). Its lines go to chat on
  a fixed clock (`line(t)`), and a map of the last line each fighter heard sends a late joiner the current line at once,
  never the start. A wall (`Piece.WITHER_HOLD`, re-sent each second) pushes anyone inside back out, `hurt` returns false
  and no move starts; `skipArrival` skips the speech too, so tests and previews that skip the arrival never meet it.
- **An event seen everywhere is sent to each player alone** (`WitherTouch.show`: `PacketDistributor.sendToPlayer` with
  the origin where they stand). `SetPiecePayload.send` would show every nearby player everyone else's copy. Players in
  another dimension at the time are remembered (`AWAY`) and shown it when they come back to the Overworld.
- **A new world rule reads old saves sensibly.** `WitherData.load` without a `scattered` key counts any recorded winner
  as having scattered the light, so a world beaten before hard mode existed starts in it.

## Reusable patterns from the Wither's theme

`tools/generate-wither-music.py` ("The Hungry Cage": three phase loops, stinger, last chord, record) imports Sylar's kit
and orchestra (`generate-sylar-music.py`, guarded `__main__`) and adds bone rattles, chain clanks, a growling staccato
bass and a rising sub. What the player hears is in [wither.md](../wither.md#music-the-hungry-cage).

- **The first score failed on numbers anyone could have measured.** It measured a 137 Hz centroid, 78% of its energy at
  60 to 250 Hz, under 1% above 1 kHz and 25% percussion, and its three phases measured alike: a drone with thumps, which
  the user heard as "so bad". The library's Combat states measure a 310 to 860 Hz centroid, 5 to 10% at 1 to 4 kHz and
  34 to 44% percussion. The rebuild measures 406, 649 and 767 Hz for its three phases with 2 to 8% at 1 to 4 kHz.
  Measure every loop against a reference before wiring it in, and make each phase measurably different.
- **`finish` squashes anything that peaks over 0.78** with a tanh, so a drum-heavy loop normalised on the band above
  150 Hz came out 3 dB louder and flattened. Pick targets that leave every loop unlimited (peak under 0.75), stepping up
  a little per phase; the Wither's land at -21.0, -20.8 and -20.0 dBFS.
- **Hold the last chord for the moment it belongs to.** `WitherMusic` silences the fight when the death scene starts and
  plays the last chord at the detonation, so it rises out of the `DazeView` ringing instead of under the death throes.
- **Rebuilt to the user's own picks** (November 25, 2026): two `Music_06` layers for the fight (183300580, 432375702),
  a third for after it dies (1048779095) and Score 01's Stinger 03; the measurements are in the generator's docstring.
  The score moved from E at 100 bpm to A minor with a Phrygian B-flat at 75 bpm driven in sixteenths (the references'
  key and pulse, still the Wither's half-step hunger), 24 bars (76.8 s), and every loop takes the first layer's shape: a
  hush, an impact at bar 4, a build, full stops on the last beat of bars 15 and 19 (`stops()` gates the dry mix, so the
  reverb rings into the hole) and a rise back round. The second layer (one impact, then a throbbing drone) became the
  section-turn `impact` plus `drone_pulse`. Threefold Hunger measures 440 Hz centroid against the reference's 444, 62%
  against 60% at 60-250 Hz, 21% against 22% percussion; the stinger 541 Hz against 478, 67% against 74% at 250 Hz-1 kHz.
  `WitherMusic`'s bar is now 64 ticks.
- **A new aftermath loop** (`wither_aftermath`) plays from 130 ticks after the detonation (as the last chord fades) for as
  long as the player is in the Ossuary, fading in over five seconds, and gives way if a new fight starts. A sound's own
  `rise` in `WitherMusic.Stem` sets how fast it fades in.
- **A low pulse fools the band-limited levelling.** `finish` measures above 150 Hz; with a sixteenth-note bass under
  everything, the full-band loudness came out about 6 dB above the target and hit the limiter. Set the target from the
  first measured render (the Wither's are now -25.8, -23.9 and -23.4 for -22.3, -21.6 and -21.4 dBFS).
- **Slow low chords read as percussion and onsets** to the median-filter split and the flux counter: equal-tempered
  thirds and fifths beat a few times a second in the low band. The aftermath measures 22% percussion against the
  reference's 11% though it has no drums to speak of; judge it by the spectrogram's blocks, not that number.

## From previews.md (taken out of the live notes, January 2027)

- **Wither:** `tools/wither-preview.init.gradle` photographs the story: the native construction knitting together, the
  seam splitting behind it and tearing open, the Wither dragged backwards through, the standing breach, the arrival out
  of a tear over the Ossuary's dais (first person), the Ossuary from above, the entrance and the wall, the death scene,
  the detonation (the camera's player holds a shield power so the blast can be seen, then is knocked flat by
  `WitherArena.blast`), blackout, blinking awake under the vault, the exit where it died, and the home breach slamming
  shut. Driver: `uitest/WitherPreview`; photos: `build/wither-preview/screenshots/`. It runs `CityAudit` over the cage
  (its dark-floor count is wall tops and the foundation rim: the cage's void biome spawns nothing).
  `tools/wither-rework-preview.init.gradle` photographs every move's warning and landing (a charge staged into a
  pillar), all three phases, 37 seconds of unpaused pursuit with real movement input, the Wither Guide and clicks on
  the actual admin start/entry/phase/cancel controls. Driver: `wither/WitherReworkPreview`; photos:
  `build/wither-rework-preview/screenshots/`. `tools/wither-locks-preview.init.gradle` photographs its locks as a
  empath and then a pyrokinetic sees them: the ward and its hearts with the glint, an aimed sever, a heart
  shattering and re-forming, the ward breaking, a feeding heart, the brood carrying bone back, the Hunger Mark, the
  open star, the discharge's last moment and a dodge out of it, the Guide's Wither chapter (Isaac's paintings only since December 19, 2026; the shot is still named `18-guide-your-power`) and the admin status. It
  reports PASS or FAIL for the override, the ward, the mending and the dodge. Driver: `wither/WitherLocksPreview`;
  photos: `build/wither-locks-preview/screenshots/`. `tools/wither-moves-preview.init.gradle` photographs its four
  newer moves warned, struck and ended (Breach Step, Tail Reap, the Bone Cage broken by a power, a Starving Well
  drifting and collapsing) and reports PASS or FAIL for each. Driver: `wither/WitherMovesPreview`; photos:
  `build/wither-moves-preview/screenshots/`. `tools/wither-touch-preview.init.gradle` photographs it speaking behind its wall
  before the fight (chat shown), the wall coming down, and hard mode: its light falling over the Overworld at night and a
  zombie that rose with a power, with the admin status. Driver: `wither/WitherTouchPreview`; photos:
  `build/wither-touch-preview/screenshots/`. `tools/wither-room-preview.init.gradle` photographs the room itself: whole
  (the closed vault, the hide's tears and the breach sky through them, the floor's relief), the vessel breaking a frame
  at a time (the wall's arcs falling, the middle rib coming down), Critical Mass (the hide shed, the floor's cracks),
  and the scars a slam, a crashed charge and a beam leave. It reports PASS or FAIL for the room having broken. Driver:
  `wither/WitherRoomPreview`; photos: `build/wither-room-preview/screenshots/`.
  `tools/wither-ruin-preview.init.gradle` photographs the two moves that use the broken room: Undertow from above and
  at eye height (the gap lighting, the tide, the pockets of still air outlined behind stone) and Vaultfall twice, from
  above and from the floor, a frame for each stage of the fall, then the scar and the stumps. It reports PASS or FAIL
  for the gap and the rib it picked, for a fighter with no keys held being dragged 5 to 14 blocks, for the hide being
  shed, and for the ribs and stumps in the admin status. Driver: `wither/WitherRuinPreview`; photos:
  `build/wither-ruin-preview/screenshots/`. Lives and the Asylum: `tools/asylum-preview.init.gradle` (driver
  `uitest/AsylumPreview`, 29 photos: the heads under the ability tiles, a last light among Husks, every trial with its
  answer, Hiro's greeting and farewell, home); photos: `build/asylum-preview/screenshots/`.

## From story-and-scenes.md (taken out of the live notes, January 2027)

- **Land a freed captive where the room's own pieces can't hide them.** The Wither's exit opens where it died
  (usually the dais) and faces the way in, so Claire, landing just south of the dais, stood behind it from every
  approach. `WitherGeometry.claireLanding` puts her three blocks in front of the exit wherever it opens, kept on the
  floor, and the gathered half ring stands north of her: the way out frames her instead of hiding her.
- **A cage hung overhead is seen from below.** Its floor is an open grate (`ClaireCage.build`): a solid plate hid all of
  Claire but the top of her head from everyone on the ground.

## From skills (taken out of the live notes, January 2027)

- **An exception to "powers belong to people" is a mark on the mob, not a wider type check** (Trello #257, hard mode).
  `WitherTouch.roll` runs first in `GiftedMobs.join` (natural Overworld spawns of the `wither_touchable` tag, once the
  world's `WitherData.scattered`), sets `GiftedMobs.TOUCHED` and then `bestow`s with origin `TOUCHED`; `mayCarry` accepts
  a mob with that mark, so the gift survives every reload while a gift on any unmarked zombie is still taken away. An
  Epic touched monster calls its own kind (`GiftedMob.follower`), not raiders. Test: `WitherTouchGameTests`.
