# Item icons and machine models: notes for agents

How the pictures in the inventory and the machines in the world are drawn. Part of the notes for coding agents: start at
[AGENTS.md](../../AGENTS.md). Ores have their own rule (`tools/ore_overlay.py`, see [compat.md](compat.md)); worn armor has the
armor skill; schematics have [create-schematics.md](create-schematics.md).

| What | Generator |
| --- | --- |
| The relics, one 3D model each for the hand, the ground, the pack and the body: Hiro's sword and hilt, the Haitian's necklace, the Ship's Compass, the Lighthouse Lens, the Red Signal Lamp, and the leather that holds them | `tools/generate-hiro-sword.py`, `generate-haitian-necklace.py`, `generate-ships-compass.py`, `generate-lighthouse-lens.py`, `generate-red-signal-lamp.py` (the last three on `relic_boxes.py`; the lamp has two models, lit and at red), `generate-relic-straps.py`; the mark on the sword and the necklace is `hiro_mark.py`, the user's own picture |
| Item icons redrawn in December 2026 (vials, syringes, plates, metals, coils, the protective suits' icons, relics, records) and the four ammunition slot icons | `tools/generate-item-icons.py` (`--sheet out.png` writes them all enlarged) |
| The six machines, textures and models: Centrifuge, Synthesis Station, Suit Fabricator, Ability Dampener, `meteor_radar`, `meteor_deflector`; the cryochamber's item | `tools/generate-machines.py` |
| The machines' screens (one sheet each) | `tools/generate-machine-screens.py` (`--sheet out.png`) |
| Guns and their icons | `tools/GenerateWeaponTextures.java` |
| What each suit looks like worn | `tools/generate-suit-textures.py` |

## The look

- **One icon language.** A dark outline in the item's own hue (never black), four or five tones from a light at the top left,
  one glint, and a silhouette no other item has. An icon must read at 16 pixels in a full chest, so look at the sheet at its real
  size as well as enlarged.
- **Same matter, same ramp.** `generate-machines.py` uses the icons' own colour ramps, so a copper coil and the copper bench it is
  made on match.
- **A worn thing's icon shows what is worn.** The first new suit icons looked good and were wrong: knee pads and cap toes the
  real suits don't have. Photograph the suit on a stand beside its icon (`item-looks-preview`) and copy its big shapes.
- **Two dark marks over a dark bar is a face.** The radiation coat's trefoil over its belt scowled. Join an emblem's parts into
  one shape.
- **A dyed item needs dye in the picture.** The velocity pieces are two layers: `1` to `5` in the grid is the grey layer the game
  tints, everything else the overlay. Leave a band of dye on every piece, the boots too, or its colour can't be seen in a slot.

## Machines

- **Paint elevations, then stand boxes in them.** One 16 pixel picture for each side; `box()` gives every box of the model the
  piece of the picture it stands on, so a part that comes forward keeps its paint and no `uv` is typed by hand. Only things
  with a look of their own (a flask, a rotor, a flame) have their own small picture.
- **What works, glows.** The lit parts are separate boxes with `neoforge_data` light 15 and `shade` off, in the `_on` model
  only. They move by texture frames (a strip and its `.mcmeta`), never by code.
- **A model that isn't a full cube needs `noOcclusion()`** on its block, or the blocks round it lose the faces behind its gaps
  and its inside goes black. Its shape in the world stays a full cube, so pipes, lamps and walls meet it as before.
- **A tilted box takes no `cullface`,** and only turns by 22.5 or 45 degrees on one axis.

## Photographing them

`tools/item-looks-preview.init.gradle` ([previews.md](previews.md)). It finds everything by id and touches no new code, so for an
honest before and after, copy the driver and its script into a `git worktree` of the older commit and run both. It shows machines
at work by setting the block on the client only: the server's machine has no power, and would switch itself off again.
