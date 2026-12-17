# The sky: holes in the clouds

Player doc: [cloud-holes.md](../cloud-holes.md). Built December 2026 for Trello #221 (vanilla's clouds, and at first
Simple Clouds and Project Atmosphere's; on 6 December 2026 the user swapped those for **Create: Sky**, LockBoss's big 3D
clouds of blocks, and the Simple Clouds and Atmosphere support was removed).

## How it is built

- **One question, one place:** "does this tear the clouds" is `sky/CloudHoles.cue`, called at the end of
  `AbilityEffects.send` and `SetPiecePayload.sendSeeded`. It sorts the visual cues every power already sends using
  its tables: `SHOT_KINDS` / `SHOT_PIECES` (light or heavy), `NUKE_KINDS` / `NUKE_PIECES` (ring). A new beam that should reach
  the sky is one line in a table, not a new call. Tornadoes call `CloudHoles.storm` from `SpeedCyclonePayload`'s send;
  meteor landings call `CloudHoles.blast` from `Impact.start`; the admin console and `/heroesevolved clouds` go
  through `CloudHoleCommands.tear`. `BURST_PIECES` (Flight's sound barrier, `FLIGHT_BARRIER`) is a short round hole
  along the boom's heading with a ring (`CloudHoles.burst`): out of the clouds it cuts nothing.
- **The server never knows where the clouds are.** A hole is a capsule (two points and a radius that grows and
  shrinks, `ClientCloudHoles.Hole.radius`) in `CloudHolePayload`. A shot is carried 640 blocks on past its end, and a
  blast or a storm is a column up to y 2048. Each client cuts the part that crosses its own clouds, so vanilla, Create:
  Sky and a changed cloud height all work from the same packet.
- **Flyers and meteors are seen by each client, with no packets:** `ClientCloudHoles.tick` watches every player's
  `xo → position` and every `ClientMeteors` view. Anything faster than 0.75 blocks a tick inside the cloud band grows a
  tunnel, extending one capsule while the path stays straight (dot > 0.906, under 48 blocks) and starting the next
  where it bends.
- **Vanilla clouds:** `StormCloudsMixin` (HEAD/RETURN of `renderClouds`) calls `VanillaCloudHoles.begin`/`end`;
  `CloudShaderMixin` (RETURN of `GameRenderer.getRendertypeCloudsShader`) hands back our `heroes_clouds` core
  shader while holes are near. The fragment shader finds the cloud cell from the texture coordinate
  (`floor(mod(uv*256, 256))`), so a hole drops whole 12-block cells, walls and all. It rides the drift because
  each hole stores `drift()` (the renderer's tick count × 0.03) from when it was torn. Sodium and Embeddium draw clouds
  themselves, so `HeroesMixinPlugin.REPLACED_BY` leaves `CloudShaderMixin` out there.
- **Create: Sky** (`compat/createsky/CreateSkyHoles`; CurseForge only, all rights reserved, no source, so it is
  compiled against from Curse Maven and never bundled) bakes its clouds into a block volume (a block is `blockSize`
  world blocks, 4 by default, 8 and 16 in its far and horizon volumes) and ray-marches it every frame in
  `cloud_march.glsl`, which its `clouds` and `clouds_near` programs include. Its `GlProgram.build` reads each stage
  through its own `#include` preprocessor and compiles it with `compile(type, source, name)`;
  `CreateSkyShaderMixin` wraps that call and `CreateSkyHoles.patch` adds four things by pattern, all or nothing: our
  uniforms and functions before `stormGloom(`; after the cell test (`cellHasCloud = ...uOccupancy...;`) a cell wholly
  inside a hole is skipped and one that may touch a ring is visited; after `blockMin = ...` (the coarse 16-block skip in
  `clouds_near`) a block near a ring is not jumped; and every sampled block (`vec4 vox = texelFetch(uLight, ...)`) goes
  through `heroesVoxel`: empty inside a hole (radius at least 0.9 of a block, so a young tunnel shows), lit within a
  block and a half of the wall (`vox.gba` is sun, sky and openness, so the wall reads as a bright circle), and solid,
  bright cloud inside a ring's torus. `CreateSkyShaderMixin` also remembers each patched program at `build`'s RETURN and
  uploads the holes at `use()`'s TAIL (`glUniform*`, the program is bound). `CreateSkyFrameMixin` (TAIL of
  `SkyFrame.compute`, named by string because the class is package-private, fields by `@Shadow`) hands over the camera,
  the camera moved against the wind (`camCloudX/Z`: where its clouds are sampled), the cloud base and thickness; the
  holes are packed there once a frame by `ClientCloudHoles.packSky`, camera-relative in blocks in the clouds' frame,
  each moved by the wind offset it was torn at (`Hole.skyX/Z`). A ring sits a quarter of the way up the clouds (at most
  48 blocks) where the hole's line crosses that height, or at a short hole's middle. `CreateSkyHoles.band()` is the
  cloud band for flyers' tunnels while it drew in the last second.
- Create: Sky cancels `LevelRenderer.renderClouds` at HEAD, so vanilla's holes never draw under it; it draws its own
  clouds whatever the vanilla Clouds setting says.
- **Holes follow any angle.** Every hole is a capsule along the real path (a flyer's `xo → position` each tick), and both
  renderers measure the true 3D distance to it, so a climb or a dive through the clouds cuts a slanted tunnel and vanilla's
  thin layer an elongated hole where the line crosses it. A trail starts a new piece where it bends more than 25 degrees
  (`BEND`) or passes 48 blocks, so a climb-and-dive leaves two slanted runs meeting at the top. The preview flies a
  45-degree climb and dive (30 in vanilla) and checks that the pieces it left are slanted.

## Reusable patterns

- **A mod that is only on CurseForge comes from Curse Maven** (`curse.maven:<slug>-<project id>:<file id>`, an
  `exclusiveContent` repository for the `curse.maven` group): `compileOnly`, plus `localRuntime` behind a `-P` flag.
  Read an all-rights-reserved mod's shaders and `javap -p -c` its classes to find the hooks; never copy them.
- **Hook a package-private class by name and its fields by `@Shadow`** (`@Mixin(targets = "...SkyFrame")`), and inject
  with only the `CallbackInfo` when the method's parameters name types you cannot see. This beats reflection, which
  needs the package opened to us.
- **Patch a ray-march where it samples, not where it bakes.** Create: Sky bakes its density and light a few rows at a
  time over many frames (`CloudVolume.fillRow`, `lightRow`, `refreshEvery`) and keeps the result, so a hole put into the
  bake would show only where it was next re-baked. Its march runs every frame over every visible block, so holes cut
  there open, widen and close smoothly. The cost: sunlight and cloud shadows are baked, so the ground under a hole
  stays in the cloud's shadow. Skip whole cells inside a hole (fewer
  steps), and when adding cloud where there was none (rings), also stop the empty-space skips from jumping over it.
- **Match another mod's shader by pattern, not by whole lines.** Log what was patched (`patched into Create: Sky's
  clouds.fsh`), so a run shows it took, and count the patched programs (`CreateSkyHoles.patched()`, which the preview
  checks).
- **Patch another mod's shader source all or nothing.** If any anchor is missing, switch off with one
  log line and return the source untouched (`CreateSkyHoles.patch`), so their update costs us the feature, never
  their clouds.
- **Swap a vanilla core shader for one draw** by wrapping the getter at RETURN while a flag is set, not by replacing
  the shader for good. That way other mods that ask for the clouds shader at other times still get vanilla's.
- **A re-sent cue needs a throttle keyed by its source and place** (`CloudHoles.due`): beams are re-sent every few ticks,
  and without it one held beam sent twenty holes a second.

- **Create: Sky draws its clouds at one of three times, so check ordering in each** (`tools/cloud-order-preview.init.gradle`).
  On Fast and Fancy (no Fabulous, pack or Distant Horizons) it draws at `AFTER_BLOCK_ENTITIES`, before our effects,
  writing its depth where it is past 0.3 thick, so effects depth-test against it and order right. On Fabulous (or with
  Distant Horizons) it draws in vanilla's cloud slot, after `AFTER_PARTICLES`; under a shader pack it wraps
  `GameRenderer`'s `renderLevel` call and draws on the finished picture. Both read the scene's depth, so an effect that
  wrote none was painted over: meteors and bolts vanished in front of clouds (Barry, December 2026). `EffectDepth`
  gives our blended effects depth (shaders.md). Photograph at dusk: a white bolt is invisible against white cloud at
  noon, which looks like the same bug.

- **Photograph holes over thick cloud, from steeply below, with a "before" from the same camera.** The first run
  placed scenes at fixed spots that turned out to be thin cloud, and shot them from 20 degrees up: every hole was
  invisible. `CloudHolesPreview.densest` reads `textures/environment/clouds.png` with the same cell mapping as the
  shader (`u = (x + drift) / 12`, `v = z / 12 + 0.33`) to find thick cloud near each scene. Cameras look 30 to 50
  degrees up with the field of view at 90, and a camera straight under the blast's centre must show the hole dead
  centre, which proves the mapping.

## Checking it

- Tests: `py -3 tools/test.py sky` (`sky/CloudHoleGameTests`: which cues tear, shapes, throttles, no sky in the Nether, the admin console).
- Photographs: `./gradlew runClient --init-script tools/cloud-holes-preview.init.gradle` (vanilla), and again with
  `-PcreateSky` (Create: Sky from Curse Maven, its cover raised to 0.85 by a written `config/createsky-client.toml` so
  an overcast deck gives every hole cloud to cut), which writes to `build/cloud-holes-preview-createsky/`.
