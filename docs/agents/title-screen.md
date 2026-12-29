# The title screen: notes for agents

The first thing anybody sees of 2.0: the sun comes up behind a world of blocks, the moon covers it, and in the dark an aurora
catches under the eclipse and runs both ways round the world until its ends meet. The covered sun is the O of the name. Part
of the notes for coding agents: start at [AGENTS.md](../../AGENTS.md). Jay asked for it on December 28, 2026 ("Maybe make an aurora
around the earth or something on theme with 2.0"), and the same day for its menus to keep the background "but to transition to a
part of the world, zoomed in". What other mods do to the screen: [servers.md](servers.md), "FancyMenu" and "Essential".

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
| Other mods' buttons: into the corner, out of the way | `client/TitleGuests`, `compat/quark/QuarkLink` |
| Which place on the Earth each menu looks at | `client/TitlePlace`: a new menu of ours gets a line in `of` |
| Flying from one to the next | `client/TitleCamera`; `client/TitleView` is all that a view is made of |
| The Earth behind the other menus, in place of the game's panorama and its blur | `mixin/MenuSkyMixin`, `TitleMenu.behind` |
| Its music | `client/sound/TitleMusic` |

## Its beats

In seconds, set to the music that was already there: sunrise from 0 (the first hit is at 0.1 to 0.6), the moon begins at 1.5
and has all of it at 3.3 (the top of the swell), the letters come from 4.35 to 5.85, the sun is in its place by 5.6, the buttons
from 5.9 (`TitleMenu.CONTROLS_REVEAL_MS`, which the client-mods check reads), the aurora closes at 6.6. The theme fades in from 9.05.

After that the Earth turns once in seven and a half minutes and the curtains go on moving. Both follow the player's Panorama
Scroll Speed, and stand still at 0.

## The other menus

Click one and the name goes, the Earth comes up, and the menu opens over a part of it seen from close by. Back flies home, and
the sun is back in the name as it arrives.

| Menu | Where it is |
| --- | --- |
| The worlds, making or editing one | A village with its lamps lit, under a peak on an island in the ice |
| Multiplayer, its server pages, Realms | A coast of towns past the edge of the world, under the aurora's hem |
| Options | The bare range in the snow |
| Accessibility options | Out on the open ice, where little is behind the words |
| Mods, languages, and any menu the title opens that has no place | The whole top of the Earth from above, slowly turning |
| Going into a world or a server, until the game takes over | Down on the village out of the sky, closer the longer it takes |
| A page of a menu (Video Settings) | Where it was opened from, seen from a step to one side |

- **A view is followed, never blended.** Each menu has its view at every moment, moving of itself. When another takes over, what
  lies between the two becomes a remainder that dies away in a second and a half, starting at the speed it had. So a menu left
  half way there turns round without a jolt, and the title's intro stays to the frame as it was set (`TitleCamera.follow`).
- **It takes off.** Straight from one place to the next goes through mountains, and once through four blocks of the Earth's edge,
  so every flight between places gets a push upwards (`LEAP`). After moving a place, film the tour and look for a flight through
  land.
- **Sizes die away as logarithms, the turn the shorter way round,** or a flight from near to far does all its climbing at the end.
- **The eclipse flies as what it is, a block in front of a sun.** Slid across the picture it was a black sticker going through the name and the
  words (Jay: "Make the eclipse look a bit better when moving around"). Now (`TitleCamera.Swing`, drawn by `TitleEclipse.block` and `sun`):
  the moon makes a quarter turn on its way, which leaves a block looking as it did, so it can start and stop anywhere; it is nearer than the
  sun, so it runs ahead and the sun comes out on the side it leaves, lights the moon's sides and a little of the land (`TitleScene.DAWN`),
  and flares up once more as the moon shuts on it. It goes over the top (`LIFT`) and is across before it is down, so it drops into the name from above. All of it
  comes from the speed of what is left of the flight, so at rest, and through the whole intro, there is none of it.
- **From close by a block gets a face:** its 16 by 16 grain, turf on earth, houses with lit windows, warm light round them
  (`matter`, `speck` and `window` in the shader). It fades in only where a block is more than about 20 pixels wide, so the title
  itself has none of it. Clouds fade right before the eye.
- **The game's blur is left out only when the Earth was drawn.** If the shader fails, or another mod draws its own background, the
  menu keeps the game's panorama and its blur. The game's dark sheets behind lists stay: they are what makes words readable, and a
  view behind a menu is dimmed a little more by its `dusk`.
- **The sun is kept off the words:** each place says where in the picture it stands. Look at it at 1080p and in a square window.
- Panorama Scroll Speed at 0 takes the flights away too: the menu opens where it looks.

## Other mods' buttons

Jay, December 29, 2026, with a picture of Quark's button over "Minecraft Realms" and its speech bubble over "Multiplayer" and "Mods":
"Can we fix the title screen to where quark and other mods dont get in our way?"

- **Mods hang a button of theirs beside a vanilla one,** which they find by its words (Quark by "Mods", Create by "Multiplayer", Supplementaries by "Mods",
  each 4 pixels off). Vanilla has room there; between our two columns there is none.
- **So whatever another mod puts on our buttons, right beside them or over the name goes to the bottom right corner** (`TitleGuests`), in rows above the
  copyright line, in the first room there is. It works as it did, has our buttons' look with its own picture or letter, and a narrow one says
  its mod's name when pointed at. A button that already stands out of the way stays where it is.
- **Anything whose words are not in `TitleMenu.OWN` is another mod's.** A button of the game's or ours that is new on the title needs its key there.
- **It is looked at before every frame, not once.** `ScreenEvent.Init.Post` is too early even at the lowest priority: Supplementaries listens at that one
  too, and which of two comes first is the order the mods loaded in.
- **Essential and FancyMenu are left alone** (`LAY_OUT_THEMSELVES`): they lay out the whole screen round our buttons and go on moving their own.
- **Quark's bubble is drawn by its button,** so it would hang half out of the window in the corner. `QuarkLink` turns it off there; the pause menu still has it.
- **Checking it:** `guests-*` in the title preview has stand-ins that do as those mods do, and every picture of the title checks that each
  guest is off our buttons and the name, whole in the window, off its neighbours and can be clicked. With the real mods:
  `tools/preview.py title --with mods "-Pmods=<jars>" -Ponly=menu`. Quark 4.1-491 and Supplementaries 4.1.10 want a newer NeoForge than ours
  (`-Pneo_version=21.1.268`); a mod that can't load leaves the game on its error screen for good, so look in the log if nothing comes.
  Seen so in December 2026: Quark, Zeta, Create and Supplementaries, alone, with Essential 1.5.3 and with FancyMenu 3.11.2.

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
- **Some menus draw frames of their own while they open** (Create New World's "Preparing..."), inside the preview's own frame event,
  which opened them again without end. `TitlePreview.open` lets nothing else happen while one opens.
- **What is left of an eclipsed sun is as bright as the whole one.** Fading the sun as the moon covers it turned the last sliver grey.
- **Clouds only on the top face.** On the sides they are slabs standing on edge, and look like panes of glass.
- **White letters are lost on an aurora:** the name has a soft dark shadow of its own shape under it.

## Looking at it

`tools/title-preview.init.gradle` (`uitest/TitlePreview`) holds the game's clock, so every moment is exact however slow the
computer is. It photographs twelve moments of the intro, then the menu at 1080p, small, square, tall, wide, at GUI scale 2 and two
and a half hours on. `-Pfilm=14` films it from its first black frame, and
`-Pfrom=2.8 -Pfilm=6.1` only that part of it again, under the same numbers. `-Ponly=place` photographs
every menu where it looks (fourteen, then four in a square window), and `-Ptour=true -Pfilm=33` films a visit to them all and back. Look
at all of the shapes after changing where anything
stands: the name, the Earth and the buttons are placed by different rules (`TitleScene.at`, `eye`, `middle`).
