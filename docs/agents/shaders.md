# Shader packs (Iris): notes for agents

How Heroes Evolved draws under a shader pack (Iris, with Sodium, and a pack such as Complementary Unbound), what Iris
changes about our drawing, and the rules that keep effects and animations right with a pack on and unchanged with it
off. What the player sees: "Shader packs" in [multiplayer.md](../multiplayer.md).

Part of the notes for coding agents: start at [AGENTS.md](../../AGENTS.md). Other mods' renderers (Sodium's
overwrites, Sable) are in [servers.md](servers.md); how to photograph is in [previews.md](previews.md).

Iris is optional: never required, never shipped, never named as a dependency. Only `compat/iris/IrisLink` asks about
it, by reflection on its public API (`net.irisshaders.iris.api.v0.IrisApi`), every call in try/catch with a `broken`
flag, and it answers false without Iris.

## What Iris does to our drawing

- **It swaps vanilla's world shaders for the pack's programs**, by which `GameRenderer` getter is asked for
  (`MixinGameRenderer`, keys in `ShaderKey`). The ones we use:

  | We ask for | The pack draws with | So |
  | --- | --- | --- |
  | `getPositionColorShader` (`RenderType.debugQuads`, set pieces) | `gbuffers_basic`: lit by the lightmap, alpha cut at 0, and in Complementary one colour per triangle | glows dim at night and wash white at noon; soft rings break into dashes, fading tails into steps |
  | `getRendertypeLightningShader` (`RenderType.lightning`) | `gbuffers_lightning`: full bright, smooth colour, no alpha cut | looks as it does without shaders |
  | entity types (`entityTranslucent`, `eyes`, `energySwirl`) | `gbuffers_entities`, `entities_glowing` | lit and shadowed like any mob: right for bodies, copies and coats |
  | `ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT` | `gbuffers_textured` | fine: our particles are one colour a quad |
  | `getPositionColorShader` / `getPositionTexShader` at `AFTER_SKY` | the pack's sky programs | the pack paints its own sky over ours |

- **In the End, Complementary's lightning program is full of holes** (found December 28, 2026, on the user's own pack). It keeps
  `gbuffers_lightning` there for the light of a dying Ender Dragon: `if (dither < 0.8) discard; color.rgb *= 15.0;`, four pixels of every
  five thrown away. Everything of ours was drawn so all through the End's fights, and a solid shell or a slab of rock could be seen through. So
  there (`EffectShaders.holed`) `positionColor`, `debugQuads` and `lightning` give vanilla's **eyes** shader instead: `gbuffers_spidereyes`, which
  draws a colour whole, full bright, into the picture alone. It wants a creature's corners and raises colours to the power of 1.5;
  `EffectShaders.whole` gives it the first and undoes the second, on the way through `BufferUploader` (`WholeEffectsMixin`) and `FastMesh`. Iris also has it
  always add to what is behind, and holds the game's blend switches still meanwhile, so `EffectShaders.mixes` puts the effect's own blending in with
  plain OpenGL calls between the program going on and the draw (`WholeEffectsBlendMixin`). And a mesh written straight into memory must not name
  `DefaultVertexFormat.NEW_ENTITY` (nor `BLOCK`): Iris reads those very objects with a longer step, and all of it was gone; `EffectShaders.CORNER` is the same layout of our own.
  The eyes program says nothing about what a pixel is made of, so an obsidian pillar's shine from behind stood on the front of a shell: what is solid
  goes on once more first, just behind itself, through `position_color` (`EffectShaders.under`). So an effect
  still only says a place and a colour. Iris gives a pack's End to any dimension whose type says `"effects": "minecraft:the_end"`, so `holed` asks for that
  too: the new world's End (where "Show" plays Sylar's ending) and the Asylum were full of holes until January 2, 2027. **Ask `EffectShaders.lightning()`, never `RenderType.lightning()`**, and photograph an End effect with
  `--with shaders`: the overworld's pictures don't show this.
- **A shader Iris doesn't know is skipped.** Any `ShaderInstance` a mod registers is "unknown"; Iris drops every draw
  with it unless the player turns on `allowUnknownShaders` in Iris's config (off by default). A core shader of our own
  for world effects drew nothing at all. Use a vanilla getter whose pack program does what we want.
- **The shadow pass draws the world again** from the sun, before the main pass, every frame:
  - entities are rendered again, so `RenderLivingEvent` and `RenderPlayerEvent` (Pre and Post) fire twice a frame,
    once with the shadow camera's matrices. Under Complementary the local player is drawn there even in first person;
  - the chunk-layer stages (`AFTER_SOLID_BLOCKS`, `AFTER_CUTOUT_MIPPED_BLOCKS_BLOCKS`, `AFTER_CUTOUT_BLOCKS`,
    `AFTER_TRANSLUCENT_BLOCKS`, through Sodium's `NeoForgeLevelRenderHooks`) and `AFTER_BLOCK_ENTITIES` (Iris's
    `MixinShadowRenderer`) fire in it too;
  - `AFTER_ENTITIES`, `AFTER_PARTICLES`, `AFTER_SKY`, `AFTER_WEATHER` and `AFTER_LEVEL` do not.
- **The hand** is drawn by Iris, not vanilla: an empty hand once (its opaque pass), a hand holding a translucent block
  item again in its translucent pass, and `RenderHandEvent` fires in each.
- **The scene is drawn into the pack's own buffers**, not `Minecraft.getMainRenderTarget()`; the pack's final pass
  writes the main target at the end. Each pack program binds the pack's buffers when it is applied, so a draw through a
  vanilla getter lands there whatever target was bound before (the breach view binds the main target and still shows).
  Raw GL on the main target during the level (a clear, a blit, a copy) is overwritten.
- **Post chains** (`gameRenderer.loadEffect`, Vibe's vision) run after Iris's final pass, on the finished image: they
  work. The HUD and every screen draw after the world and are untouched.

## Audit (December 2026)

Every client render path, checked against the facts above. "Fixed" is this change; "fine" was read and needs nothing.

| Area | Where | Finding | Status |
| --- | --- | --- | --- |
| Set pieces (every `*Art`) | `client/effects/setpiece/SetPieceClient.java:200` | drawn with `position_color` at `AFTER_ENTITIES` and `AFTER_PARTICLES`: lit and flat under a pack; soft whites then read grey against the pack's sky | fixed: `EffectShaders.positionColor`, and `EffectShaders.lift` on the SOFT and GLOW passes |
| Lightning strokes | `client/effects/LightningRenderer.java:118` | the dark under-pass used `debugQuads` | fixed: `EffectShaders.debugQuads`; the glow pass was already `lightning` |
| Cold dome | `client/effects/ColdDomeClient.java:46` | `position_color` | fixed |
| Redshift's bent view | `client/effects/RedshiftView` | a core shader of ours, which Iris would skip inside the level | fine: it copies and redraws the finished picture at `AFTER_LEVEL`, once the pack's final pass is done, through a target of its own (`SceneCopy` has no depth and is off under a pack). The pack leaves its depth mask off there, so it is turned on before the target is cleared |
| Set-piece sprites (Pyro's pixel flames) | `client/effects/setpiece/SetPieceClient.sprites` | `position_tex_color` (vanilla's getter), after each SOFT and GLOW pass | the same textured path as the Odessa veil; not yet photographed under a pack (no pack was on hand, December 2026) |
| Odessa blast, rewind | `client/effects/intro/BlastRenderer.java:178,277`, `CrowdRewind.java:280`, `RewindSigil.java:95` | `position_color` | fixed; the veil (`BlastRenderer.java:247`, `position_tex_color`) is textured and fine |
| Last Day film | `client/effects/intro/LastDayCinematic.java:835,851` | `debugQuads` fills | fixed |
| Coats on tools | `client/conjure/ImbueCoatRenderer.java:311,338` | `debugQuads` | fixed; its `lightning` glows are fine |
| Regeneration veins | `client/RegrowthLayer.java:135` | `debugQuads` | fixed |
| Ice meshes, ice skills | `client/effects/CryoMeshVisuals.java:112`, `CryoSkillVisuals.java:77` | drawn at `AFTER_TRANSLUCENT_BLOCKS`, which also fires in the shadow pass, placed from the main camera: stray ice in the shadow map | fixed: skip the shadow pass |
| Vibe echoes, holograms | `client/effects/VibeEchoes.java:89`, `VibeHologramClient.java:96` | the same stage | fixed: skip the shadow pass |
| Pose brackets | `render/PoseBracket.java:43,70` | saved per entity render entry, cleared each frame: a second render of the same body opens its own bracket | fine |
| Flight poses | `render/FlightPoseRenderer.java:48,146,159,169` | the frame's pose is cached by time; borrowed fields count open renders (`depth`) and are put back by the last | fine |
| Fighting-style turns | `render/FightingStylePoseRenderer.java:41,64,71` | kept per player and game tick, read not advanced | fine |
| Gesture blending | `client/BodyMotion.java:53,73` | blends by time, not per call | fine |
| Copies, afterimages | `client/effects/setpiece/BodyCopies.java:59,79`, `SpeedAfterimages.java:66` | copies drawn inside the body's own render (in the shadow pass they cast shadows, as a body should); afterimages captured on the client tick | fine |
| Electro Charge field | `client/ElectroChargeField.java` | the body's shell (`energySwirl`) is lit like a mob under a pack, so faint at low Charge and plain at full; its arcs (`lightning`) stay bright. On a first-person arm the shell drew as holes through the arm, the grass behind showing in the field's lines (December 2026) | fixed: no shell on first-person arms under a pack (`IrisLink.shadersOn`), arcs only; the body's shell brightness gets `EffectShaders.lift` |
| First-person arms | `events/FirstPersonArmEvents.java:38`, `client/HandMotion.java:51` | `HandMotion.frame` gives the same answer twice in one frame | fine; a translucent block item in hand draws our arm twice (its additive glow doubles) |
| Camera moves | `client/effects/TempestCamera.java`, `mixin/TornadoCameraMixin.java:24`, `CarriedCameraMixin.java:31` | moved at the end of `Camera.setup`; the shadow camera follows the main one | fine |
| Particles | `client/effects/PowerParticle.java:212` | `PARTICLE_SHEET_TRANSLUCENT` | fine |
| Vibe's vision | `client/effects/VibeVisionClient.java:80` | a post chain, after Iris's final pass | fine |
| Clouds, sections | `mixin/CloudShaderMixin.java`, `mixin/CameraSectionsMixin.java` | left out under Sodium (`HeroesMixinPlugin.REPLACED_BY`); Iris replaces the cloud shader before ours runs | fine |
| Effects against clouds | `client/effects/EffectDepth.java`, `setpiece/SetPieceClient.java` | soft and glow passes wrote no depth, and clouds drawn after them (Create: Sky on top of the pack's finished picture, Fabulous's cloud layer, vanilla's clouds) covered meteors and bolts in front of them (Barry, December 2026) | fixed: the parts at least a quarter opaque are drawn again into depth only, colour masked off, at the end of `AFTER_PARTICLES`; Iris honours the mask (photographed with Complementary + Euphoria) |
| HUD, screens, title | `client/Title*.java`, gauges | drawn after the world | fine |
| Breach views | `client/effects/BreachViewClient.java:223,410-575` | the far side's terrain drawn with the chunk-layer shaders inside a stencil at `AFTER_ENTITIES` | fine: the terrain programs bind the pack's own buffers, which share the main depth-stencil texture (Iris attaches it as depth and stencil), so the stencil holds and the pack lights the far side. fixed: the opening's sky fill went through `position_color`, the pack's `gbuffers_basic`, which lit it like a sunlit wall: a flat white wash (December 2026). It draws through `EffectShaders` now, the far biome's own sky colour as without a pack |
| Eclipse sky | `render/EclipseSkyRenderer.java`, `EclipseDusk.java`, `SkyRing.java`, `SkyPicture.java`, `shaders/core/heroes_eclipse`, `mixin/EclipseSkyMixin.java`, `EclipseOneMoonMixin.java` | the sun with the moon in front of it, the corona, and the daylight going | made again December 25, 2026; see "The Eclipse, with and without a pack" under "Reusable patterns". Photographed with Complementary Unbound r5.10.1. The preview's far wall (`eclipse-behind-far-wall*.png`) checks that what is nearer hides it |
| The struck sun | `render/StruckSun.java`, `shaders/core/heroes_sun` | our own shader, which Iris skips in the world | fine: drawn into a picture before the frame and laid with the glint shader (see "Reusable patterns"). Photographed with Complementary Unbound r5.10.1; Euphoria Patches not tried |
| The light that strikes the sun | `render/StrikeSky.java`, `client/StrikeClient.java` | drawn with the sun, where `FlareSkyRenderer` draws: at `AFTER_SKY`, or under a pack at `AFTER_PARTICLES`. The day's dimming is the sky and fog colours, which a pack may or may not read | through `EffectShaders.positionColor`, as every effect: not photographed under a pack yet |
| The End's sky in its two fights | `client/effects/EndSky.java`, `shaders/core/heroes_endsky` | a whole-sky shader at `AFTER_SKY`: a pack paints over it | fine as it is: under a pack only the fog's colour changes with the phase, so nothing the fight needs to be read is in the sky alone |
| Sylar's ghost Dragon | `entity/client/GhostDragon.java`, `shaders/core/heroes_spectre` | our own entity shader, which a pack doesn't know | fixed: under one it draws as a tinted, faded body (`Likeness.faded`) with vanilla's `eyes` for its seams |

## Known limits

- **The Eclipse under a pack:** the pack lays its own light haze (Complementary's volumetric light) after everything of ours, and
  nothing here can dim it. At noon, when every Eclipse is total, it is hardly there; early or late in the day (`/time set` with an Eclipse
  called by an admin) it greys the horizon. The pack's own moon still rises at dusk during such an Eclipse (`EclipseOneMoonMixin` hides
  only vanilla's; the Eclipse preview skips that check under a pack). Shadows on the ground stay as sharp as the pack makes
  them until the land is too dark to see them.
- **A breach's opening** shows the far biome's flat sky colour, not the pack's sky: no clouds or sun glow inside, and a deeper blue than the pack's pale horizon (the opening's depth is put back for what draws later, so the pack's `deferred1` takes it for a surface, not sky). Water on the far side draws nearly clear, with no reflection: the view's chunk buffers are built in vanilla's vertex format, without the block ids the pack's water program reads.
- **A translucent block item in hand** (glass, ice) draws our first-person arm in both of Iris's hand passes, so an
  additive glow on it doubles. Rare and harmless.

## Reusable patterns

- **Ask `IrisLink`, never Iris.** `IrisLink.shadersOn()` (a pack is in use), `IrisLink.shadowPass()` (Iris is
  drawing its shadow map now) and `IrisLink.sunPathRotation()` (the pack's tilt of the sun's path, in degrees). They
  answer false or 0 without Iris, with Iris's shaders off, and after any failure.
- **Nothing we draw at `AFTER_SKY` survives a pack.** The pack's sky programs repaint it in their own colours and draw
  their clouds over it, and the pack's sun and moon are its own, on a path tilted by `sunPathRotation` (Iris turns the
  sky Y -90, then Z by the tilt, then X by the time of day). Something that must show in the sky draws at
  `AFTER_PARTICLES` under a pack, through `EffectShaders`, turned the same way (`EclipseSkyRenderer.toTheSun`). There it leaves
  out the event's model-view matrix: after the sky, vanilla has already put the camera's turn in the render system's
  model-view, and multiplying by it again drew the Eclipse's moon nowhere on screen. **Push it out past the terrain:**
  drawn after the scene at the sky's usual 100 blocks, anything further than that is behind it in depth, so the
  Eclipse showed through hills and the horizon. Scale the whole drawing out to twice the render distance (it keeps its
  size on screen, and stays inside the far plane at four times), turn the depth test on, and write no depth, so the
  pack still reads sky there and fogs nothing.
- **Match the pack's sun, don't guess it.** The Eclipse's moon and the solar flare's sun
  (`StruckSun`, `FlareSkyRenderer`) are square unless this says the pack's sun is round. `IrisLink.roundSun()` says whether the pack draws a disc: Iris's API gives
  no pack options, so it reads what Iris keeps on disk (the pack's name in `config/iris.properties`, the player's option
  changes in `shaderpacks/<pack>.txt`), every few seconds. Complementary's `SUN_MOON_STYLE_DEFINE`: 1 (Reimagined)
  keeps vanilla's square, 2 and 3 (Unbound) are round, -1 follows the edition (Reimagined square, Unbound round). Any
  other pack is taken as round. `IrisLink.sunSize()` says how big it is: Complementary's round suns are smaller than vanilla's
  (.945 of it for style 2, .78 for 3), and a moon made to vanilla's measure hid the sun long before its edge was there.
- **A pack's haze turns white sky art grey-blue.** Under a pack the sky art is drawn with depth after particles, and the
  pack lays its own haze over it in its colour, not ours: the flare's white-hot sun at the hit came out a pale grey-blue
  disc under Complementary while its gold stages read right. Keep sky art warm under a pack (`StruckSun`'s `Whitest`
  whitens only to cream there), and photograph every stage with the pack on.
- **Light in a pack's sky must be brighter than white.** Laid on at its plain colours, the flare's energy wave came out a
  mustard cloth, duller than the sky behind it (`flare-preview` with the pack, December 21, 2026). Iris passes
  `ColorModulator` on, so `RenderSystem.setShaderColor` above 1 writes real brightness, and the pack's bloom and grade
  make light of it (`FlareSkyRenderer.PACK_LIGHT`: 2.4 red, 1.65 green, 1.4 blue; the same for all three turned gold to
  lemon). Put the colour back after, and let helpers that set their own (`sprite`) multiply by what was there.
- **A pack tilts the sun's path; level anything meant to lie along the horizon.** Under a pack the sun's frame gets
  `ZP(IrisLink.sunPathRotation())`, so its local x (the axis vanilla's sun turns on, level without a pack) leans by the
  pack's tilt. The flare's tidal wave, laid along that axis, ran corner to corner across the sky under Complementary.
  `FlareSkyRenderer.level` turns it about the sun until its length is level (`sun direction x world up`), choosing the
  way with the crest up so it swings smoothly through noon. Copy it for anything in the sun's frame that should sit
  level.
- **Vertex-coloured world effects draw through `EffectShaders`:** `RenderSystem.setShader(EffectShaders::positionColor)`
  instead of `GameRenderer::getPositionColorShader`, and `EffectShaders.debugQuads()` instead of
  `RenderType.debugQuads()`. Without a pack they are vanilla's own; with one, the lightning shader, whose pack program
  is full bright and smooth. `RenderType.lightning()` is already right. Failed first: a copy of `position_color`
  registered as our own core shader drew nothing, because Iris skips unknown shaders.
- **After the level the pack is done, and it leaves its state behind.** A whole scene drawn at `AFTER_LEVEL` over a
  cleared screen (`SpaceStage`, December 21, 2026) was black under Complementary but for the dust before your eyes.
  Logged there: the depth mask is **off**, and `RenderSystem.clear` obeys it, so the world's depth stayed and hid
  everything past a few blocks. Call `depthMask(true)` before clearing depth. `EffectShaders.positionColor()` still
  answers with the lightning shader at that stage, but as vanilla's own, which fades with the world's fog: turn the fog
  off round the scene (`setShaderFogStart`/`End` to `Float.MAX_VALUE`, put back after). Without a pack nothing shows
  either mistake, so photograph such a scene with one on. When a scene is missing under a pack, log the mask, the depth
  function, the bound framebuffer and a `glReadPixels` of the depth before guessing at the cause.
- **Light goes into the picture alone** (`EffectShaders.light(true)`, then `false`; `SetPieceClient` does it for its SOFT and GLOW passes).
  Complementary's `gbuffers_lightning` writes `DRAWBUFFERS:064`: the colour, and what the pixel is made of, for its reflections later. Additive
  or not, a glow laid over a wall wrote its own there, so the whole disc of it, out to where its alpha is nothing, showed at night as a hard,
  bluish round (a candle on a table, December 26, 2026). `glColorMaski` keeps the other buffers as the wall left them. Only for Complementary
  (`IrisLink.complementary()`): another pack may keep its picture in one of the others. When an effect has an edge where its alpha is 0, look
  at what else the pack's program writes, not at the falloff.
- **A dark laid under a film's own people goes over them under a pack.** Without one, `effects/Gloom` darkens the world and the film draws its
  people on top. A pack has a picture only once it is done, so there the dark is drawn from `MomentFilm.Reel.grade` and covers everybody. `Gloom`
  goes no darker than half there (`PACKS`; the pack's rooms are dark already), and a face far from the lamp needs the pool of light put round it
  (`MendFilm.dark`, Theresa's close-up, December 26, 2026). Look at every close-up of a dark film with a pack on: `tools/mend-film.init.gradle
  -Pshots=... -Pfps=4` with the shaders script takes one about every twenty seconds.
- **Blended and glowing passes are lifted under a pack** (`EffectShaders.lift()`, 1.35, through
  `RenderSystem.setShaderColor`; `SetPieceClient` does it for its SOFT and GLOW passes). The pack's sky is brighter
  than vanilla's and its tonemap pulls whites down: Flight's light-grey vapour matched the haze and read grey, and the
  sonic boom's faint shockwave vanished. Iris passes `ColorModulator` on (`ExtendedShader.getUniform` reads it as
  `iris_ColorModulator`), so the art's colours stay as they are. Solid shapes are not lifted.
- **An effect drawn at a chunk-layer stage or `AFTER_BLOCK_ENTITIES` returns in the shadow pass**
  (`|| IrisLink.shadowPass()`), or it lands in the shadow map placed from the wrong camera. Prefer `AFTER_ENTITIES` or
  `AFTER_PARTICLES` for new effects: they never fire there.
- **Blended effects leave depth for what draws after them** (`EffectDepth.keep(mesh)` before a soft or glow mesh is
  drawn; the lowest-priority `AFTER_PARTICLES` handler writes it). Clouds are drawn after our effects in every mode but
  one, and they decide by depth: without it a cloud behind a meteor was painted over it. Each triangle is cut where its
  alpha crosses `EffectDepth.SOLID` (alpha runs straight across a triangle), so a soft fringe never cuts a hard edge
  out of the cloud behind. Writing depth during the colour pass instead would let blended shapes hide each other.
  On Fabulous, rebind `getParticlesTarget()` first: a `RenderType.lightning()` draw earlier in the stage leaves the
  main target bound.
- **Light worked out per pixel, and how it survives a pack.** `client/effects/setpiece/Radiance` draws stars, coronas,
  plasma, glass, caustics, lamps, aurora curtains, marks on the ground and polished iron with one core shader
  (`heroes_radiance`, its look picked by the `Cloth` uniform), queued in the SOFT pass and flushed by `SetPieceClient`.
  Iris skips that shader in the world, so `RadianceTiles` draws each look in use into a small texture in
  `RenderFrameEvent.Pre`, before the pack takes over, and the same shapes are then drawn with vanilla's
  `position_tex_color`. What it cost to learn:
  - **clear the tile every frame.** A pixel the shader discards keeps last frame's colour, and a stale outline floated a
    block outside every mark;
  - **many sheets deep, the pack's bloom turns light white.** Curtains and marks are drawn at 0.4 and 0.5 of their light;
  - **step the numbers that make a tile** (`canon`, `paint`), or a changing one asks for a new texture every frame;
  - glass bends nothing, lamps are left to the pack's bloom, and iron falls back to plain bars.
- **Dark, soft pictures (Shade's shadows, `setpiece/ShadeFilm`) go through `position_tex`,** which a pack draws with
  `gbuffers_textured`. Three things came out wrong with Complementary Unbound r5.10.1 (December 2026), and `ShadeFilm.send` and
  `drawn` put them right:
  - its `IPBR_PARTICLE_FEATURES` takes any texture **under 1100 across** for a particle's, and whatever is dark and see-through
    in it for campfire smoke, at half its alpha: every soft edge broke into a ragged one. The picture is the left end of a
    texture 1104 wide under a pack, and the UVs stop at `span`;
  - the texel is lit like a wall, so black came out grey: `setShaderColor` at .35 lying and .55 standing;
  - it blends in light, not in screen colours, so what stands takes more alpha (`THICK`) to look as it does without a pack.
  Its depth (`EffectDepth`) covers only what is mostly opaque: depth under the soft edge kept the pack's haze off it, and that drew a pale
  line round the whole body.
- **A picture of ours laid in a pack's sky as it is: vanilla's glint shader.** `render/StruckSun` works the sun out per pixel
  with our own core shader (`heroes_sun`), into a 1024 picture in `RenderFrameEvent.Pre`, and lays that in the sky at
  `AFTER_PARTICLES`. Which vanilla getter lays it was found by trying each under Complementary (December 23, 2026):
  - `getPositionTexShader` and `getPositionTexColorShader` become `gbuffers_textured`: lit, fogged, taken for a particle;
  - `getRendertypeEyesShader` becomes `gbuffers_spidereyes`: full bright, but Iris forces it to add to what is behind, so
    the pack's own sun blazed through ours;
  - **`getRendertypeGlintShader` becomes `gbuffers_armor_glint`: the picture as it is, no fog, our own blending kept.** It is
    faded by the player's "Glint Strength" (three quarters as it comes): set `RenderSystem.setShaderGlintAlpha(1)` round
    the draw and put it back, and call `resetTextureMatrix()` first.

  The pack's sun is some twenty times brighter than white, so any gap in what covers it shows. The pack also takes our colours
  for light, not for a picture of it, which washes gold out to lemon: raise them to a power (`DEEPEN`, 1.4) in the picture.
  - **Iris throws away every pixel with an alpha under 0.0001 in that program** (its `NON_ZERO_ALPHA` test), and light laid on what is
    behind it (`ONE, ONE_MINUS_SRC_ALPHA`) has an alpha of nothing: the Eclipse's whole corona was missing under a pack and there
    without one. Give such light an alpha of .004 (`heroes_eclipse.fsh`, the end).
- **The Eclipse, with and without a pack (December 25, 2026).** `data/EclipsePass` says where the moon is and how dark it is, for the
  picture, the preview and the test alike. The moon can't be seen before it touches the sun: in life the lit sky is in front of its dark
  side. So nothing is drawn sliding up to the sun; a bite is missing from it.
  - **Without a pack we draw the sun too** (`EclipseSkyRenderer.drawsSun`; `StruckSunMixin` leaves vanilla's out), from the game's own
    picture, because only then does the bite show the very sky behind it, whatever a mod or a resource pack makes of it.
  - **Under a pack the sun is there already, so the moon has to be the colour of the pack's sky,** which can't be worked out: a guess showed
    as a dark or an orange lens. `SkyRing` copies the finished picture and its depth, and the shader reads eight points in a ring round the sun and mixes
    them, leaving out any with something in front. Take it before our own sun is drawn (event priority `HIGH`), or the ring picks up its glow.
  - **Whatever comes out of the sun is behind the moon too.** The flare's wave is drawn apart from the struck sun, and was seen through a moon that
    hid only the sun's face. Over that sun the moon covers its whole outline in the ring's colours, without a pack as well
    (`EclipseSkyRenderer.beforeTheWave`), and shows its own face from the first: in the plain colour of the sky it was a blank ball.
  - **A point of the ring that goes off the screen is let go,** unless all of them do: zoomed in close, points kept from a wider look left the moon
    in broad daylight all through totality.
  - **A pack knows nothing of an Eclipse:** the sky went dark by vanilla's colours and the land under it stayed in full sun.
    `EclipseDusk` multiplies the finished scene down at `AFTER_PARTICLES`, the land evenly and the sky by how high it stands, so what is
    left is dark blue overhead and orange at the horizon. What is there then is Complementary's `colortex0`, kept at about the power 1/2.2
    of light: it takes the power 2.2 of it afterwards, so a multiply of .2 comes out at about .03.
  - **A ring of fire is the same shader with a smaller moon** (`EclipsePass.moon`, `Fire`): the ring is what the moon leaves of the sun, so nothing marks where it goes. Flames laid on
    a blue sky by addition alone come out pink: give fire some cover of its own (`flames` in `heroes_eclipse.fsh`). Grow them out of the rim as the ring catches; faded in whole, they were ghosts of flames.
  - **Light over white is spread over its neighbours by a pack:** the ring at ten times white laid a brown haze on the black moon inside it. Three times is white enough.
  - **Eyes that can't see:** the game draws no sky for somebody blind, but our own drawings of it went on (the sun burned on in the dark). Whatever is
    drawn in the sky takes its strength times `render/Sight.ofTheSky`.
  - **A tint over the whole screen greys the light in it.** Dim the land in the world, by depth, and leave the corona alone.
  - `SkyPicture` paints one of our shaders into a picture before the frame and lays it with the glint shader: the struck sun's way,
    made general, with most of the picture given to its middle.
- **Vanilla's own sun is still there behind ours without a pack,** its soft square glow showing as a grid round a drawing
  that fades out. `mixin/StruckSunMixin` leaves it out while ours stands alone (`StruckSun.standsAlone`).
- **Never put a choice inside a sum: `x * (a < b ? c : d)`.** Veil (it comes inside Sable) reads every core shader and writes it
  out again without the brackets round the choice, so it becomes `x * a < b ? c : d`: a compile error with vectors, and a wrong
  number with none said for plain floats. Give the choice a line of its own (December 23, 2026: "operands to relational
  operators must be scalar and numeric", reproduced with Veil 4.3.2's own `glsl-processor`).
- **Per-pixel shapes still show their polygons in four places:** a strip that turns to the camera folds into bare triangles
  where it runs along the view (`Radiance.ribbon` fades it there); a glow that meets the ground is cut in a line
  (`clear_of` fades it by depth); a closed ring shows a seam unless its ends overlap and cross-fade (`Look.lap`; a `Radiance.hoop` from 0 to `Radiance.ROUND`); and a
  pattern wound by `atan` shows a seam unless it repeats a whole number of times.
- **Anything a render event changes must be safe to run twice a frame:** key per-frame state by entity and time (tick
  plus partial), put borrowed fields back in the render's own Post, and advance blends by time, never once per call.
  `PoseBracket`, `FlightPoseRenderer` and `BodyMotion` show how.
- **Draw the level through vanilla's getters and `RenderType`s, never raw GL on `getMainRenderTarget()`:** a pack
  program binds the pack's buffers when applied, but a clear, blit or copy on the main target during the level is
  covered by the pack's final pass. A stencil works (Iris attaches the main depth-stencil texture to its buffers; the
  breach view relies on it).

## How to check under a pack

`tools/shaders.init.gradle` runs any preview with Iris, Sodium and a pack, in a folder of its own beside the preview's
(`build/<preview>-shaders`), so the two runs make before-and-after pairs:

    ./gradlew runClient --init-script tools/new-powers-preview.init.gradle -Ppower=aurora
    ./gradlew runClient --init-script tools/new-powers-preview.init.gradle -Ppower=aurora --init-script tools/shaders.init.gradle

- Iris and Sodium come from Modrinth's maven into Gradle's cache and are copied into the run's `mods` folder (Sodium's
  real mod is a nested jar that a dev classpath never unpacks). `-PirisVersion`/`-PsodiumVersion` take Modrinth version
  IDs.
- The pack is a zip you download yourself (Complementary Unbound from Modrinth or its own page) to
  `build/shaderpacks/` or give with `-PshaderPack=<zip>`. Never commit a pack. A pack patched by another
  (Complementary + Euphoria Patches) is a folder: give the player's own copy with `-PshaderPack=<folder>`, and its
  settings file beside it (`<pack>.txt`) comes along, so the run sees what they see.
- **Before blaming the pack, ask where the player was.** "Shaders break the breach" (December 2026) was a player on a
  dedicated server: the far side's grass drew black because the server had coloured it without colour maps
  ([servers.md](servers.md)), and the same pack drew it right in every preview. The tell was that only biome-tinted
  faces were black (grass tops, tufts, the fringe on grass sides) while flowers and dirt were lit. The player's client
  log names the server it joined (`Connecting to`).
- With the pack on, the game ticks 4 times a second (`-PshaderTickRate`; `PreviewQuiet.started`): frames under a pack
  can take longer than a tick, and drivers capture by tick, so at full speed shots came late or were skipped. Gestures
  last for real milliseconds (`ClientArmPoseState`), so `PreviewQuiet` slows their clock by the same share. Without
  that, the slowed shots showed every effect but a body standing straight, its kick already over: it looked like a
  shader bug and was not. A new timer on real time needs the same.
- `-PshadersOff` keeps Iris and Sodium with the pack off.
- **A pack lights people by block light alone.** The Ossuary's vault has none, so Claire was a black shape in her cage
  while its bars (block displays with their own `brightness`) were lit. Someone who must be seen in a dark room gets
  their own light in their renderer (`getBlockLightLevel`, `getSkyLightLevel`: `StoryActorRenderer.caged`), the same as
  whatever stands round them.
