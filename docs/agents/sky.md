# The sky: holes in the clouds

Player doc: [cloud-holes.md](../cloud-holes.md). Built December 2026 for Trello #221 (Project Atmosphere's volumetric
clouds, and vanilla's).

## How it is built

- **One question, one place:** "does this tear the clouds" is `sky/CloudHoles.cue`, called at the end of
  `AbilityEffects.send` and `SetPiecePayload.sendSeeded`. It sorts the visual cues every power already sends using
  its tables: `SHOT_KINDS` / `SHOT_PIECES` (light or heavy), `NUKE_KINDS` / `NUKE_PIECES` (ring). A new beam that should reach
  the sky is one line in a table, not a new call. Tornadoes call `CloudHoles.storm` from `SpeedCyclonePayload`'s send;
  meteor landings call `CloudHoles.blast` from `Impact.start`; the admin console and `/heroesevolved clouds` go
  through `CloudHoleCommands.tear`.
- **The server never knows where the clouds are.** A hole is a capsule (two points and a radius that grows and
  shrinks, `ClientCloudHoles.Hole.radius`) in `CloudHolePayload`. A shot is carried 640 blocks on past its end, and a
  blast or a storm is a column up to y 2048. Each client cuts the part that crosses its own clouds, so vanilla, Simple
  Clouds and a changed cloud height all work from the same packet.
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
- **Simple Clouds** (Project Atmosphere drives it) builds its cloud mesh in a compute shader (`cube_mesh.comp`): a cube
  is cloud where `noise + fade > 0`. `SimpleCloudsShaderMixin` wraps `GlslPreprocessor.process` in
  `ComputeShader.compileShader`, and `SimpleCloudsHoles.patch` adds `heroesHoles(x, y, z)` to every cloud test
  (`CLOUD_TEST`, a pattern for `getNoiseForLayerGroup(group, x, <height>, z, gradient) + fade`): −12 inside a hole,
  plus a Gaussian bump just outside it for a ring. Simple Clouds has two such tests. Project Atmosphere compiles its
  own copy (`projectatmosphere:cube_mesh`) with a third, for hurricanes, that samples a warped `sampleY`. `SimpleCloudsMeshMixin` (HEAD of
  `CloudMeshGenerator.prepareMeshGen`) uploads the nearest 32 holes with `glProgramUniform*` in mesh space (blocks / 8,
  y from the cloud height, minus the scroll since the hole was torn, so it drifts with the noise). Both mixins are
  `remap = false`, `require = 0`, and applied only when `simpleclouds` is loaded (`HeroesMixinPlugin.NEEDS`).

## Reusable patterns

- **Another mod's API jar may be jar-in-jar, so it is not on our compile classpath.** Simple Clouds bundles its API
  (`ScAPICloudManager`), and compiling against it failed with "cannot access". Read such classes by reflection in one
  inner class that loads only once the mod is known to be installed (`SimpleCloudsHoles.Link`). Mix only into the
  classes in the mod's own jar.
- **Match another mod's shader by pattern, not by whole lines, and expect a second mod to ship its own copy.** The
  first patch matched Simple Clouds' two lines exactly, and under Project Atmosphere it switched itself off. Atmosphere
  compiles its own `cube_mesh` whose lines read `sampleY` and add a hurricane test. A regex over the call shape covers
  both. Log what was patched and how many matches were found (`patched into ... (3 cloud tests)`), so a run shows it took.
- **Patch another mod's shader source all or nothing.** If any anchor is missing, switch off with one
  log line and return the source untouched (`SimpleCloudsHoles.patch`), so their update costs us the feature, never
  their clouds.
- **Swap a vanilla core shader for one draw** by wrapping the getter at RETURN while a flag is set, not by replacing
  the shader for good. That way other mods that ask for the clouds shader at other times still get vanilla's.
- **A re-sent cue needs a throttle keyed by its source and place** (`CloudHoles.due`): beams are re-sent every few ticks,
  and without it one held beam sent twenty holes a second.

- **Photograph holes over thick cloud, from steeply below, with a "before" from the same camera.** The first run
  placed scenes at fixed spots that turned out to be thin cloud, and shot them from 20 degrees up: every hole was
  invisible. `CloudHolesPreview.densest` reads `textures/environment/clouds.png` with the same cell mapping as the
  shader (`u = (x + drift) / 12`, `v = z / 12 + 0.33`) to find thick cloud near each scene. Cameras look 30 to 50
  degrees up with the field of view at 90, and a camera straight under the blast's centre must show the hole dead
  centre, which proves the mapping.

## Checking it

- Tests: `./gradlew runGameTestServer --init-script tools/structure-gametest.init.gradle "-PtestPackages=sky,admin,PowerOwnershipTestSupport.java"`
  (`sky/CloudHoleGameTests`: which cues tear, shapes, throttles, no sky in the Nether, the admin console).
- Photographs: `./gradlew runClient --init-script tools/cloud-holes-preview.init.gradle` (vanilla), and again with
  `-Patmosphere` (Project Atmosphere, Simple Clouds, Serene Seasons, GlitchCore, Gabou's libs and Architectury from Modrinth; its weather
  is usually an overcast storm deck, so holes read as deep wells with layered walls), which
  write to `build/cloud-holes-preview-atmosphere/`. `-PsimpleClouds` adds Simple Clouds alone.
