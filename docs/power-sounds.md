# Power sounds

Every power sounds like itself. Each one has a small palette of original, synthesized cues, and every action it has
(core moves, follow-ups, skill-tree actives, Ultimates, fighting-style blows) plays from that palette.

## What you hear

| Cue | When it plays |
| --- | --- |
| **Cast** | Most presses: a core move, a skill-tree active. |
| **Heavy** | An ultimate (the fifth key), a class Ultimate, a signature move, Earthquake, Dive Bomb, Lightspeed. Louder, and heard further away. |
| **Charge** | The press that starts a wind-up: Cinder Spear, Inferno, Skyburst, Critical Mass, Cyclone, Sunfall, Crescendo, Supercharge, Red Lightning. Letting go plays the move itself. |
| **Impact** | Where a power's blow lands on someone, and the free second press of a two-stage move (a slam, a crush, a shatter). |
| **End** | Letting go of something held, or dismissing it with Shift. |
| **Strike / Dodge** | Fighting-style blows and dodges, for the ten powers that fight hand to hand. |

Each power has its own material, so you can tell who is fighting by ear:

| Power | Sounds like |
| --- | --- |
| Cryokinesis | frost hiss, crystalline tinkles, cracking and shattering ice, skate carves |
| Electrokinesis | real electricity: spark snaps, ragged arcs, a tearing lightning crack and its roll, a current sputtering out (its moves' own sounds are in [electrokinesis.md](electrokinesis.md#look-and-sound)) |
| Flight | gusts, pressure booms, swirling wind gathering |
| Hydrokinesis | swishes, bubbles, splashes, a crashing wave, a whip's wet crack |
| Invisibility | a beating glass chord, force-field thuds and booms |
| Matter Assembly | ratchets and clicks locking into a heavy clunk |
| Empathic Mimicry | a sung chord with echoes (an Echo also sounds like the power it borrows); taking a set is a soft amethyst chime and a faint heartbeat (14 dB under the old take; a keep from Level 10 is 7 dB under) |
| Geokinesis | the phasing-era cues (flanged whooshes and very dense thuds) under each move's own stone, gravel and deepslate sounds; to be re-voiced as grinding rock |
| Pyrokinesis | fire whooshes, roars, crackle, flame jets |
| Quake | thumps, rumbling, grinding and cracking rock |
| Induced Radioactivity | a Geiger counter over a reactor hum |
| Regeneration | heartbeats under a warm chord, wet blows |
| Shapeshifting | rippling plates, a brass clank, a growl when the body changes |
| Sonic Resonance | a bowed cello note with glassy partials |
| Superspeed | zips, a sonic crack, blur punches |
| Telekinesis | a low thrum, implosions, kinetic thumps |
| Telepathy | whispers and bells |
| Space-Time | clockwork ticking and a toll |
| Vibe | chirps and grit, like Vibe's existing sounds |
| Aurora | a low magnetic hum, sheets of singing air and iron that rings and scrapes |
| Sunborn | glass and crystal tones over a warm swell, with a crack as light leaves |
| Worldwalking | a blade drawn and ringing, air tearing like cloth, glass falling away, and a warm evening hum from behind the seam |
| Redshift | rushing air, a passing note that drops in pitch as you go by, a soft thump each time your light gets home, and in Slow Light everything an octave down |
| Heavyweight | things that weigh something: a low thud with stone grinding under it, breath and cloth as it goes up, a chalky slap of the hands, and a creak in the ground; no hum and no ring |
| Shade | almost nothing: cloth dragged over a floor, a hush where the sound was, one dull knuckle on wood, and a low plucked string under the big moments |
| Overgrowth | green wood creaking and bending, dry leaves, a pod that pops, soft earth, and petals coming down |
| Entropy | a dry creak and a hiss of dust: old hinges, rust flaking, wood going soft, and a low sag before anything falls |
| Duplication | paper and voices of its own: a page turned, pages riffling, a pack of them slapped flat, and one more pair of feet landing than there should be |
| Mirage | heat over a road: one airy note and the same note a little late, wavering against each other; two bare palms, once, and the weight of something real landing under them; a lie found out goes like a breath let go |
| Power Amplification | an amplifier's growl driven into distortion, a rising power-up whine as Supercharge or Red Lightning builds, overloaded (bit-crushed) red crackle, and a stuttering power-down |
| Power Absorption | suction: noise that swells toward you and cuts off as if swallowed, over a low hum of voices sliding down into the chest; a grip closing is a muffled thump with a short wet catch; letting a power go breathes out and rises. A taken power's moves sound like that power |

## Rules

- **Most powers layer their cue over a move's existing sounds.** Space-Time, Sonic Resonance and Vibe already had
  hand-made sounds, so for them a cue plays only when a move makes no sound of its own.
- **Stealthy moves are quiet to others.** Fade, Vanishing Touch, Vanishing Squad, Read Mind,
  Suggestion, Mind Link, Far Hearing, Memory Walk, Read the Vibe and the Not Here Ultimate play their cue to you alone.
  Surgical Fracture with Surgical Silence plays none.
- **Impacts don't spam.** A target rings at most every half second, an area blow plays once, and damage over time
  (a dose, a burn) makes no impact sound. A plain punch or a weapon sounds like a punch or a weapon, not the power.
- Every cue has a subtitle.

## For developers

- The sounds are made by `tools/generate-power-audio.py` (numpy, scipy and soundfile in `build/audio-tools`); it
  writes `assets/heroesevolved/sounds/power/<power>/<cue>_<n>.ogg` and the `sounds.json` and `en_us.json` entries.
  Re-run it after changing a recipe; it never touches other sounds. Electrokinesis's recipes live in
  `tools/generate-electro-audio.py`, which also writes the power's own `electro.*` events.
- `sounds/PowerCue` lists the powers and cues; `ModSounds.POWER_CUES` registers them as `heroesevolved:power.<power>.<cue>`.
- `sounds/PowerSounds` picks and plays them. `AbilityUseService` calls it for every press, follow-up, dismissal and
  release; `FightingStyles` for strikes and dodges; a `LivingDamageEvent.Post` hook for blows.
- `mixin/ServerSoundCountMixin` counts every sound the server plays, which is how `PowerSounds` knows whether an
  action already made one.
- To give an action a different cue, add it to the tables at the top of `PowerSounds` (`CHARGES`, `PRESS`,
  `FOLLOW_UP`, `PRIVATE`). A new power needs a recipe in the script and an entry in `PowerCue.POWERS` (and
  `STYLED` if it fights).
