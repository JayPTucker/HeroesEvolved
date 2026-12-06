# Holes in the clouds

Powers move the sky. Fly through a cloud and you leave a tunnel behind you; fire at the sky and the shot punches a hole
where it crosses the clouds; a nuclear blast blows the whole cloud deck open and shoves it out into a thick ring. Each
hole opens fast, keeps widening for a while, drifts with the wind like the clouds round it, then slowly fills back in.

It works in vanilla's clouds and in the volumetric clouds of **Simple Clouds**, which **Project Atmosphere** uses. In
Simple Clouds the hole goes through the whole depth of the cloud, and a blast's ring is real, thicker cloud. Every
player sees the same holes. Each client cuts them out of its own clouds, so it doesn't matter which cloud mod a player has, or
whether they have one at all.

## What tears the sky

| What | Hole | Lasts |
| --- | --- | --- |
| **Flying through a cloud** (any player in the air: Flight, a speedster's leap, being thrown, an elytra) faster than 0.75 blocks a tick | A tunnel along the path, about 6 blocks across at first and 32 by the time it stops widening | 1 minute |
| **A falling star or a great meteor** coming down through the clouds | A tunnel along its fall: 16 blocks across, widening to 52 (a great meteor: 28 to 84) | 1 min 20 s to 1 min 40 s |
| **A shot at the sky**, about 40 degrees up or steeper: fire bolts and streams, lightning arcs, cryo bolts, radiation beams, sonic waves and screams, Vibe's stream, force pushes, pressure waves | A hole where the shot's line crosses the clouds, 12 blocks across, widening to 44 | 1 minute |
| **A heavy shot at the sky:** Nuclear Ray, Radiation Lance, a pyro lance, Skyburst, lightning from the sky (Sky Bolt, Strike, Lance) | 20 blocks, widening to 68 | 1 minute |
| **A meteor landing** | A hole straight above the crater, 2.5 times as wide as the blast (80 to 360 blocks across), opening in 7 s | 2 minutes |
| **A nuclear blast** (Induced Radioactivity's shockwave) or **a great meteor landing**, or **the Wither's death blast** | The same, and in Simple Clouds the cloud it cleared is pushed out into a thick ring round the hole | 3 minutes |
| **A tornado** (a speedster's Cyclone, Flight's Tempest) | An eye in the clouds over the storm that follows it, 40 to 180 blocks across | 30 s after it passes |
| **The Last Day's blast** | The sky over Odessa is torn open as the light goes up | |

A held beam tears the sky once and not again on every tick (once every 1.5 s from the same spot), and a tornado's eye
is cut again every 2 s as it moves. Holes only form where there is a sky: never in the Nether or the End, or anywhere
else with a ceiling.

## Turning it off

**Settings tab** of the hero menu, **Holes in the clouds: Torn / Off**. Off keeps every cloud whole for you alone;
other players still see their holes. The Guide (*Activating Evolution*, "The world") explains it.

## Mods

- **Vanilla clouds:** holes are cut cell by cell in the cloud grid (12-block squares), so their edges are blocky like
  the clouds, and the sides of the cells round a hole stay. Under **Sodium** or **Embeddium**, which draw vanilla's
  clouds their own way, holes show only in Simple Clouds.
- **Simple Clouds / Project Atmosphere:** holes are carved out of the cloud volume itself and move with its wind. If
  a Simple Clouds update changes the shader we hook, holes switch off with a line in the log, and its clouds draw as
  before.

## Admin

`/heroesevolved clouds shot|blast|ring|eye` tears each kind of hole over you; `clear` fills every hole for every player;
`status` says how many have been torn and the last one. The admin console's **Holes in the clouds** entry does the
same over the selected player (Start: shot overhead, blast, shockwave ring, storm's eye; Cancel fills them all).

Code: `sky/CloudHoles` decides what tears the sky and sends `network/CloudHolePayload`; `client/sky/ClientCloudHoles`
keeps the holes and tracks flyers and meteors; `client/sky/VanillaCloudHoles` and the `heroes_clouds` shader cut
vanilla's clouds; `compat/simpleclouds/SimpleCloudsHoles` cuts Simple Clouds'. Tests: `sky/CloudHoleGameTests`.
Photographs: `tools/cloud-holes-preview.init.gradle` (add `-Patmosphere` for Project Atmosphere).
