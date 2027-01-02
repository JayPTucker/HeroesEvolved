# Isaac's paintings

Isaac Mendez painted the future. His unfinished canvases turn up in the century-old ruins, and the paint on them is
still tacky: each shows the land round the place it was found, and something about to happen there.

Code: `foretold/Foretold` (what was painted, and when it comes true), `foretold/Painting` (the canvas itself, painted
from the real terrain), `foretold/IsaacLoot` (the chests), `client/PaintingTooltips`. Tests: `ForetoldGameTests`.

## Finding one

A canvas is put in a ruin's chest the first time it is opened:

| Ruin | Chance |
| --- | --- |
| Isaac's studio | always |
| The Bennet house | 1 in 2 |
| A burnt or collapsed house | about 1 in 3 |

It is a locked map called **An Unfinished Canvas**, "Signed I.M.", saying which way it was painted looking from where it
was found. Hold it like a map to see the picture: the real hills, water and trees in that direction, under the painted
sky, with what is coming drawn in.

## What it shows

| Painting | When | What happens |
| --- | --- | --- |
| A great fire falling out of the night sky | at night | A great meteor comes down on that spot (and then, in the wild, a Company recovery team: [the salvage race](company-notices.md#the-salvage-race)) |
| Someone running at dusk, men in dark suits behind them | at dusk | [A fugitive](../travellers.md#a-fugitive) sets out from that spot for the nearest village |
| Smoke over a village, a red ring on the ground | by day | A gift in that village turns renegade ([a renegade's siege](../gifted-mobs.md)) |

It happens 50 to 110 blocks from where the canvas was found (a siege at the nearest village's bell), one or two days
after it was found, in its hours. The tooltip says when: "Tomorrow, at night, by the look of the light."

**It waits for someone to see it.** It happens only once someone is within 128 blocks of the place, in its hours. If
nobody is, it waits for the same hours the next day, for up to three days; after that the paint dries and it never
happens. When it does, whoever carries its canvas is told: "The sky looks exactly like the painting. Look up."

A fugitive or trouble needs a village within 256 blocks of the ruin; without one, Isaac painted a meteor. At most eight
paintings wait to come true at once.

## Admin

- `/heroesevolved foretell meteor|fugitive|trouble [days]` puts a canvas in your hands, painted where you stand, for
  that many days from now (0 to 7, default 1).
- `/heroesevolved foretell list` lists every painting, its place, day, hours and whether it came true.
- `/heroesevolved foretell now` makes every waiting painting due this hour (someone must still be within 128 blocks).
- `/heroesevolved foretell clear` forgets them all: their canvases never come true.
- The admin console's **Isaac's paintings** row has the same controls.
