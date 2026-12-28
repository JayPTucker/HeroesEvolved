# Force fields: notes for agents

Players: [force-field.md](../force-field.md). Start at [AGENTS.md](../../AGENTS.md).

The user, December 24, 2026: "we should implement a force field into the mod that can be upgraded. The only thing that can break this
force field is Aurora and sunborn's combined beam. This is how we would restrict the quests from starting without them."

| What | Where |
| --- | --- |
| Shape, levels, costs, beam times (read by both sides) | `forcefield/FieldGeometry` |
| Every question about any wall, and every event that stops at one | `forcefield/Fields` |
| One wall: up, down, burnt, who is rightly inside | `forcefield/ForceField` |
| A player's own | `GeneratorField`, `ForceFieldGeneratorBlockEntity`, `ForceFieldGeneratorBlock`, `FieldActions` (its page's buttons), `FieldGround` (where it may not stand) |
| The story's two | `StoryField`, and `reborn/QuestWalls` for which, when, and what is said |
| Whose turn it is, and where they stand | `forcefield/Act` |
| Mixins that note a turn | `ForceFieldTurnsMixin` (entities, machines), `ForceFieldPlayerMixin`, `ForceFieldPacketMixin`, `ForceFieldPayloadMixin`, `ForceFieldBlastMixin`, `ForceFieldBlockMixin.tick`, `ForceFieldLavaMixin`; `ForceFieldLaterMixin` and `ForceFieldQueueMixin` for work put off; `IronsSpellsTurnMixin` |
| Mixins that refuse | `ForceFieldHandsMixin` (`ServerLevel.mayInteract`), `ForceFieldFluidMixin`, `ForceFieldTurnsMixin` (`getEntities`, `destroyBlock`), `ForceFieldChunkMixin` and `ForceFieldSectionMixin` (every block change there is), `ForceFieldBlockMixin` (hardness, drops), `CreateReachMixin` |
| Client: being stopped by it, what their own game may do to them through it, its page | `client/ClientFields`, `ForceFieldPlacedMixin`, `gui/screen/ForceFieldScreen` |
| Drawing | `FieldArt`, `Radiance.skin` (`skin()` in `heroes_radiance.fsh`), `FieldTiles` under a shader pack |
| Console | `FieldsAdmin` |
| Textures and models | `tools/generate-force-field.py` |
| Tests | `forcefield/FieldGameTests`; the story's in `ShipGameTests` and `NoonGameTests` (`nobodyComesNear...`) |
| Pictures | `tools/field-preview.init.gradle` ([previews.md](previews.md)) |

## Rules

- **Ask `Fields`, never the geometry.** `parts(level, a, b)`: does a shut wall stand between two places. `between(p, at)`: does one keep this
  player's hands off that. `shelters`: is this as good as a town by night. `rightly(p, at)`: something that may (a scene, the console) has put
  them there. A new way of moving, hurting, finding or breaking needs nothing of its own. One that changes a body straight away
  without `hurt`, `addEffect` or `getEntities` (a service of ours that keeps its own list) has to ask `parts`, as `PowerWeapons.allowed` does.
  So does every quiet with a reach of its own (`AbilityDampenerBlockEntity.covers`, `SuppressorField.source`, `NecklaceField.covers`, `Totality`):
  the first three were missed until Eclipse armour's was added, because a power that is off looks like nothing being done to anybody.
- **Where a body is decides, not how it got there.** `Fields.people` looks at every player every tick and puts back whoever is inside and may
  not be, to where they last stood outside. So no teleport, phase or breach has to know about walls, and none can be forgotten.
  Their own game stops them first, so they only ever feel a wall.
- **Whoever is inside may always leave, and whoever was inside when it shut stays** (`in`, filled by `settle`). It can't be used to trap or to
  throw anybody out.
- **Only `ForceField.burn` takes one down by force, and only `TrueBlue` calls that.** The beam meets `front()`, the outermost skin left. A
  beam whose Aurora or Sunborn may walk through the wall goes straight through it.
- **What the wall holds is not in the beam's way** (`TrueBlue.bore`). The skins further in lie behind the first, and nobody outside may break a
  block there, so a bank of earth just behind the face stopped the beam at the second skin for good: on a slope the walls round the ship and
  Noonday could not be torn (found by four real games, December 2026).
- **A generator's wall works from `GeneratorField.tick`, not from the level's block entity ticker:** an EMP, stopped time or a kill switch
  skips those, and nothing but the beam may take a wall down. Its battery extracts nothing, so nothing drains it.
- **It stands only in the new world,** because nobody anywhere else has what breaks it, and never where it would shut others out
  (`FieldGround`). A new quest place must be in `Dungeons.places` or `QuestWalls.places`, or people can wall it off.

## Whose turn it is

The first version stopped harm that names its attacker, and a test in the user's whole pack found a long list of ways round that: plain `magic`, effects
with no source, drills on a turning arm, magnets, craters dug the tick after. None of them says it came through a wall. But all of it happens while
somebody is having their turn, so the server notes whose (`Act`), one inside another, and `Fields` asks where that turn is taken from.

- **Fix a leak by noting a turn, not by naming a mod.** First find out what runs it. Nearly always it is one that is noted already, and what is
  missing is what it reaches with: the question belongs in `Fields`, at the narrowest place in vanilla that everything goes through
  (`LevelChunk.setBlockState`, `Level.getEntities`, `LivingIncomingDamageEvent`).
- **Harm and effects are refused both ways, block changes and callings-up only inwards,** and those only by a generator's wall. Whoever may walk in
  keeps their hands in there from outside, not their harm.
- **What a story's own people do is never asked** (`story` in `across`, `harmless`, `ours`): scenes are set going from outside those walls.
- **Block changes that aren't refused:** a block that only changes its state (a signal has to get in), and a plain block a machine sets down in empty
  space (a Create sail folding up would lose its blocks for good). Commands and the console (`Act.nobody`) are nobody's.
- **Work in nobody's turn is let be,** because an insider's own tools work that way too. The exception is a bomb's: Project Explosive digs a nuke's
  crater for seconds, partly from its own clock. `Act.digs` remembers where another mod's thing took thirty blocks away in one turn outside, and
  for a few seconds that mod's own code (its module's name, by `StackWalker`) acts from there. (Remembering wherever any of its things
  was *spent* failed: a bomblet that had drifted in and was gone made the next nuke one from inside.)
- **A shot is asked before it flies** (`flies`), since one at five blocks a tick has done its harm by the time `things` looks. One that has somebody
  in its way on this side flies, and `things` stops it on its first tick too: a bomb that passed a bystander once went off inside.
- **Known by the side it first lay on.** Items and experience are held to `lying` or `outside` from the moment they appear, so no magnet need be
  known. A body that is called up beside a wall is `outside` from then, or it could step in before its fifth tick and count as one that was always there.
- **A weapon may only set something going.** Heaven's Final Symphony is one right click, and then its mod's own clock digs up the land for 25 seconds, in
  nobody's turn; Industrial Foregoing's nuke is lit with flint and steel, by somebody who may never have used the mod, and goes off 40 seconds later. So each wall remembers for a
  minute which mods had something used (what a player holds, the mod whose key it was, a spell another mod has added to Iron's Spells) or standing about outside it (`Act.uses`,
  `during`; `ForceField.going`), and `Act.setGoing` asks whether the code that is changing a block, calling something up or doing nameless harm behind it is
  that mod's. Where that mod only looks for who is near (a spell that holds people up in the air from its own list, or ends them), it has to have been *used* (`looks`): a cart left standing
  outside mustn't blind its mod's clock to whoever lives inside. Create isn't asked there: its clock carries people on everybody's lifts, and has `sweeps`.
- **Ask about nameless harm before `BYPASSES_INVULNERABILITY`.** `LivingEntity.kill()` is `genericKill`, and so is `/kill`; only what runs it tells them apart.
- **Blocks can be written past the chunk, and harm done from another thread.** That nuke does both: `LevelChunkSection.setBlockState`, where nothing says which
  block is meant, and `genericKill` from a `new Thread`. So every section of a server's chunk knows where it is (`Placed`, `ForceFieldSectionMixin`) and asks as the chunk does,
  about a dungeon's sealed ground too; and `Act.now` answers only on the server's own thread, or it would name whoever's turn it happened to be. What writes into a section's palette
  itself (`getStates()`) is still past all of this.
- **A player is moved by their own game, not by the server.** Create's fan and arm run on both, and the server only hears where the player ended up:
  a fan outside blew whoever was inside four blocks, though the server had refused it. So `Act.during` hands a client's turns to `ClientFields`, where a
  machine or a body on the other side of a wall doesn't find *this* player (nobody else is theirs to move). Ask `Act.own(level)`, never
  `isClientSide` alone, before naming a client class: other mods have made-up levels on a server that say they are a client's.
- **Who already stands on a machine stays on it** (`CreateReachMixin`), or a train would drop its owner in their own wall.
- **Where the server puts a player, there they are** (`ClientFields.placed`). Their own game remembers which side they were on, and threw out again whoever a scene
  had set down inside from close by. The server puts back whoever may not be there.
- **What it doesn't stop,** knowingly: another mod's machinery and a few loose things of theirs (Create's arms, a cluster bomb's bomblets) are still *seen*
  to come in, but as `foreign` they hurt, push and break nothing; work from another mod's own clock that isn't a bomb's and that nobody outside has set going with
  something of that mod's in the last minute, if it neither names an attacker nor looks for anybody; anything done from another dimension; lightning out of the sky, which is nobody's; a nuke's fallout, which the mod does to each
  player in their own turn, wherever they stand on poisoned ground; and blocks behind the story's walls, which only the hands of players are kept off.
- **To try it with real mods,** put their jars in the game-test run's `mods` folder and cast, fire or detonate each thing twice, the wall up and
  then down: what shows only with it down was stopped, and what shows neither way wasn't tried. Move the caster back into the
  same *world* each time: one of the spells sends them home, and every one after it then seemed to get through. What
  moves a player has to be tried in the real client: put the jar in the preview's `mods` folder and measure `mc.player`, once with the wall and once with
  `ClientFields.told(List.of())`, which is how it was without this.

## A quest that needs Aurora and Sunborn

Add a `Wall` to `QuestWalls.ALL`: its flag, its `Team.Quest`, the beat from which somebody has been inside (one that can only begin in there: from it on the wall
counts as torn, and Noonday's once named the walk there), skins, colour, shape, `doorstep`, and two
lines of narration (`reborn.heroesevolved.wall.<name>.seen` and `.down`). Leave `StoryField` alone. **Don't put one round a quest that takes other
powers:** only those two can break it, so it would shut out the people the quest is for. `KeepOut` is still what the others use.

- **Torn once is torn for good** (a `RebornData` flag). After that `Team.enough` opens and shuts it. If every visit had to begin with the
  beam, a death in there would cost a three-minute cooldown.
- **`Team.lacks` empty is asked before `torn`:** an admin's "let anyone past" opens an untorn wall only while a power is really missing. With both
  of them there it is theirs to tear, switch or no switch.
- **`asks` lets the pair do True Blue there at any Level,** and `StoryField.stops` cuts the cooldown to 15 seconds: there is a fight behind it.
- **Where the story asks it of them, they need no team** (`ColdRoom.asks`, read by `TrueBlue.joined`). `PowerCombos.partners` wants allies on
  a server with PvP on, and four strangers at the ship's wall pressed the key it told them to press and nothing happened or said why.
- **The console's jumps set the flag** (`Wall.to`), so a story put past the ship finds her wall torn.

## Drawing it

- **One shader for every size.** The mesh (`FieldArt.shell`) only comes near the true shape; the pixel is moved onto it, so a ball of
  8 blocks and a box of 110 have the same smooth edge.
- **The lines are where a wave stands at nought** (`still`), measured in blocks by its steepness, so they keep one width everywhere. Skins are the
  same wave turned and set back along the eye's line. **From far off the deeper nets fade:** four at full strength round Noonday were a scribble.
- **A half-covering warm colour over a blue sky is brown.** Amber light laid over day at half strength took blue out of the sky and gave
  back too little. By day a pixel gives back at least its own colour for what it covers (`own` in `skin()`). Violet and teal hid the fault, so look
  at a warm one before calling a sky effect done.
- **Under a shader pack** (what the user plays with) Iris skips the shader, so `FieldTiles` bakes a tile that repeats and lays it on from three sides. The pack's bloom does the glowing: lines as wide and
  a haze as strong as without one made the dome solid white by day. When a skin goes, the wall wears its old tile until the new one is baked, or all of it blinks.
- **A pack lays its fog over a whole textured quad and keeps the quad's alpha,** so light added from a tile that is solid black between its lines
  adds the fog there too: far walls went white, with a hard edge where one side met the next. A field's tile keeps its strength in its alpha.
- **Complementary gives each triangle one flat colour on anything textured** (`flat in vec4 glColor`); only `position_color`, drawn as lightning, is smooth.
  What has to fade across a big quad looks its strength up along a strip of texture (`FieldTiles.fade`). By day the edge is that paint, not light.
- **A page that a late packet can open opens itself again after you close it.** Every button's answer carried the whole page, and the one that came after
  Escape reopened it. Only `FieldScreenPayload.OPENS` opens; the rest refresh a page that is still up.
