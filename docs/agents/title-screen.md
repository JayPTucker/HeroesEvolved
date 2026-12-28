# The title screen: notes for agents

The first thing anybody sees of 2.0: the sun comes up behind a world of blocks, the moon covers it, and in the dark an aurora
catches under the eclipse and runs both ways round the world until its ends meet. The covered sun is the O of the name. Part
of the notes for coding agents: start at [AGENTS.md](../../AGENTS.md). Jay asked for it on December 28, 2026 ("Maybe make an aurora
around the earth or something on theme with 2.0"). What other mods do to the screen: [servers.md](servers.md), "FancyMenu" and "Essential".

**It gives nothing of the story away.** Everybody meets it before they have played, so it shows no struck sun, no black
hole, no Endborn, no Noonday.

| What | Where |
| --- | --- |
| When everything happens and where it is, for every drawing | `client/TitleScene` (a new beat goes here, never in a drawing) |
| The Earth and its aurora: one full-screen shader | `client/TitleSky`, `shaders/core/heroes_title.fsh` |
| The Earth's land, and the shadow under the name | `tools/generate-title.py` (`--sheet out.png` to look): change it, never the pictures |
| The sun, the moon over it and the O | `client/TitleEclipse`; `letter` is also the O of "Loading" on the way into the new world |
| The stars behind | `client/TitleStars` |
| The order they are drawn in, the name, the buttons, skipping it with a click or Escape | `client/TitleMenu`, `mixin/TitleScreenMixin`, `TitleButtonMixin`, `TitleIconButtonMixin` |
| Its music | `client/sound/TitleMusic` |

## Its beats

In seconds, set to the music that was already there: sunrise from 0 (the first hit is at 0.1 to 0.6), the moon begins at 1.5
and has all of it at 3.3 (the top of the swell), the letters come from 4.35 to 5.85, the sun is in its place by 5.6, the buttons
from 5.9 (`TitleMenu.CONTROLS_REVEAL_MS`, which the client-mods check reads), the aurora closes at 6.6. The theme fades in from 9.05.

After that the Earth turns once in seven and a half minutes and the curtains go on moving. Both follow the player's Panorama
Scroll Speed, and stand still at 0.

## How the Earth is drawn

- **Every pixel steps a ray through real blocks:** 128 by 128 columns a face, heights and lamps from `earth_form.png`, colours
  from `earth_land.png`. The faces' order and which way each lies are in two places that must agree: `column` in the shader and the
  generator.
- **The aurora is a curtain of rays on a folding line round the top,** marched through as light, not a picture laid over it.
  It lights the land and lies in the sea and the ice, which is what makes it look like it stands there. Too few steps show as dark
  upright bars.
- **How fine it is follows the graphics card.** `TitleSky.pace` times the shader on the card and picks from `FINE`: a slow card gets
  a coarser Earth, never a slow menu. The card's clock can lie (a software renderer said 1.5 ms for half a second's work), so
  `TitleSky.watch` also counts slow frames. Previews hold it with `TitleSky.hold`; `-Pfine=0` lets it pace itself, and the log's debug
  lines say what it chose.
- **If the shader fails to load or draw, the log says so** and the stars, the eclipse, the name and the buttons stay.

## What went wrong once

- **The game's own shader for a picture throws away every pixel whose alpha is 0.** A picture that adds light (premultiplied,
  laid with `ONE, ONE_MINUS_SRC_ALPHA`) has exactly that wherever only light is, so the aurora was there over the land and gone
  against the sky. The shader now never writes less than 0.005.
- **The colour set for one drawing multiplies the next.** `TitleMenu.tint` stays until it is set again, so the moon came out grey and
  see-through after a faded glow. Set it before anything drawn with its own vertices.
- **Light laid over the moon shows on its black.** The halo's rays made a star on it. Everything that shines is drawn behind the moon,
  and only the glare at its corner over it.
- **What is left of an eclipsed sun is as bright as the whole one.** Fading the sun as the moon covers it turned the last sliver grey.
- **Clouds only on the top face.** On the sides they are slabs standing on edge, and look like panes of glass.
- **White letters are lost on an aurora:** the name has a soft dark shadow of its own shape under it.

## Looking at it

`tools/title-preview.init.gradle` (`uitest/TitlePreview`) holds the game's clock, so every moment is exact however slow the
computer is. It photographs twelve moments of the intro, then the menu at 1080p, small, square, tall, wide, at GUI scale 2 and two
and a half hours on. `-Pfilm=14` films it from its first black frame, and
`-Pfrom=2.8 -Pfilm=6.1` only that part of it again, under the same numbers. Look at all of the shapes after changing where anything
stands: the name, the Earth and the buttons are placed by different rules (`TitleScene.at`, `eye`, `middle`).
