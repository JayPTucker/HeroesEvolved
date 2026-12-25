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
| Mixins | `ForceFieldHandsMixin` (`ServerLevel.mayInteract`), `ForceFieldFluidMixin` |
| Client: being stopped by it, its page | `client/ClientFields`, `gui/screen/ForceFieldScreen` |
| Drawing | `FieldArt`, `Radiance.skin` (`skin()` in `heroes_radiance.fsh`), `FieldTiles` under a shader pack |
| Console | `FieldsAdmin` |
| Textures and models | `tools/generate-force-field.py` |
| Tests | `forcefield/FieldGameTests`; the story's in `ShipGameTests` and `NoonGameTests` (`nobodyComesNear...`) |
| Pictures | `tools/field-preview.init.gradle` ([previews.md](previews.md)) |

## Rules

- **Ask `Fields`, never the geometry.** `parts(level, a, b)`: does a shut wall stand between two places. `between(p, at)`: does one keep this
  player's hands off that. `shelters`: is this as good as a town by night. `rightly(p, at)`: something that may (a scene, the console) has put
  them there. A new way of moving, hurting or reaching needs nothing of its own as long as it moves a body, hurts through
  `LivingIncomingDamageEvent` or breaks through `WorldMutationPolicy`; one that does none of those has to ask `parts`.
- **Where a body is decides, not how it got there.** `Fields.people` looks at every player every tick and puts back whoever is inside and may
  not be, to where they last stood outside. So no teleport, phase or breach has to know about walls, and none can be forgotten.
  Their own game stops them first, so they only ever feel a wall.
- **Whoever is inside may always leave, and whoever was inside when it shut stays** (`in`, filled by `settle`). It can't be used to trap or to
  throw anybody out.
- **Only `ForceField.burn` takes one down by force, and only `TrueBlue` calls that.** The beam meets `front()`, the outermost skin left. A
  beam whose Aurora or Sunborn may walk through the wall goes straight through it.
- **A generator's wall works from `GeneratorField.tick`, not from the level's block entity ticker:** an EMP, stopped time or a kill switch
  skips those, and nothing but the beam may take a wall down. Its battery extracts nothing, so nothing drains it.
- **It stands only in the new world,** because nobody anywhere else has what breaks it, and never where it would shut others out
  (`FieldGround`). A new quest place must be in `Dungeons.places` or `QuestWalls.places`, or people can wall it off.

## A quest that needs Aurora and Sunborn

Add a `Wall` to `QuestWalls.ALL`: its flag, its `Team.Quest`, the beat from which somebody has been inside, skins, colour, shape, `doorstep`, and two
lines of narration (`reborn.heroesevolved.wall.<name>.seen` and `.down`). Leave `StoryField` alone. **Don't put one round a quest that takes other
powers:** only those two can break it, so it would shut out the people the quest is for. `KeepOut` is still what the others use.

- **Torn once is torn for good** (a `RebornData` flag). After that `Team.enough` opens and shuts it. If every visit had to begin with the
  beam, a death in there would cost a three-minute cooldown.
- **`Team.lacks` empty is asked before `torn`:** an admin's "let anyone past" opens an untorn wall only while a power is really missing. With both
  of them there it is theirs to tear, switch or no switch.
- **`asks` lets the pair do True Blue there at any Level,** and `StoryField.stops` cuts the cooldown to 15 seconds: there is a fight behind it.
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
