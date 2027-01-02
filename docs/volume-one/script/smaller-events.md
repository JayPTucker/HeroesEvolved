# Starfall, Isaac's paintings, power traces and the blackout: every word of it

Taken from the code of commit `73bb94f4`, class by class, in the order the code holds it. Under each class is what it
was for; an *italic* line is the method or list the lines under it came from. `%s` and `…` stand for a name or a number
the game filled in. How the player met all this is in the player pages beside this folder.

## Foretold

Isaac's paintings (December 2026): a canvas found in a ruin's chest (IsaacLoot) shows something that will happen in a day or two, at a place in view of where it was found (Painting). It does happen: on its day (or the first day after, within LAPSE_DAYS), in its painted hours, once someone is within WITNESS of the place. It waits for a witness; Isaac painted what someone would see.
- METEOR: a great meteor at night, on open ground (and then the Company's salvage team).
- FUGITIVE: someone running from the Company at dusk, toward a village nearby (travel/Fugitive).
- TROUBLE: a gift turning on a village nearby, by day (a renegade's siege).

Saved with the overworld. What the player sees: docs/isaacs-paintings.md.

*foretell*

- A great fire falling out of the night sky.
- Someone running at dusk, and men in dark suits behind them.
- Smoke over …, and a red ring on the ground.

*happen*

- The sky looks exactly like the painting. Look up.
- The light is just as Isaac painted it. Someone is coming down the road.
- Isaac's painting: it's happening, the way he saw it.

## ForetoldCommands

/heroesevolved foretell meteor|fugitive|trouble [days] gives the player one of Isaac's canvases painted where they stand; foretell list, foretell now (every waiting one due this hour) and foretell clear.

*foretell*

- Isaac has painted nothing yet.
- at …, day … (… to …),
- painting(s) still waiting.

*paint for*

- Isaac only painted the Overworld.
- Nothing to paint here: no open, loaded ground 50 to 110 blocks off
- (a fugitive or trouble needs a village within 256 blocks)
- , or eight paintings are already waiting.
- Gave … a canvas of …
- in … days

*due now*

- No painting is waiting to come true.
- painting(s) due now; each happens once someone is within … blocks of its place.

## IsaacLoot

Puts one of Isaac's unfinished canvases (Foretold, Painting) in a ruin's chest when it is first opened: always in his studio, often in the Bennet house, sometimes in a burnt or collapsed house. The chances are in data/heroesevolved/loot_modifiers/isaac_paintings.json, keyed by loot table. The painting is made when the chest is filled, so it shows the land around that chest.

## Painting

One of Isaac's paintings (Foretold): a locked map canvas painted with the real view from where it was found, looking toward where it will happen. The land is the world's own (each column's height and its blocks' map colours, cast out in a fan like a painter's eye, farther ground darker), so standing where it was found and looking the same way, the hills match. Over the land, what is coming: a great meteor's streak, someone running with men in suits behind them, or smoke over a village. The sky is the time it will happen (night with that night's moon, a dusk, a morning).

*make*

- An Unfinished Canvas
- Signed I.M. The paint is still tacky.
- Painted looking … from where it was found (…, …).

## Traces

Powers leave marks: where someone used a power hard, the place remembers it for a few days (a faint scorch, frost, static, a hum), fading as it ages. Only a Vibe user senses them (Trello, November 2026: seeing how powers were used through the world is Vibe's alone): drawn as motes for them, and read by crouching by one, whose it was and when. Nobody else sees them at all. The Company still finds unseen marks near villages (sweep), and a hostile gifted mob on the move leaves a trail (trail). Saved per level. What the player sees: docs/power-traces.md.

*most*

- The ground here is scorched in a ring
- There's frost here that shouldn't be
- The air here prickles with static
- Everything here is damp, as if after a storm
- The ground here is cracked, as if something struck it
- Something here gives off a faint green light
- The grass here is flattened in a swirl
- The air here hums, very faintly

*left*

- out past
- again. Nobody saw who.

*read*

- passed near here not long ago.
- Someone used … near here, not long ago.

*plain age*

- A few hours old.
- Half a day old, maybe.
- A day old, maybe.

*ago*

- a little while ago
- about a day ago

*rumour*

- Frost in the middle of the day
- The air crackling
- A field soaked with no rain
- The ground split open
- Something glowing green
- The grass flattened in rings
- A humming in the air

*sweep now*

- traces found near a village

## Starfall

Starfall night: now and then, on a night nobody can know ahead of time, from dusk to dawn. Each night's chance is meteorNightChance, rolled from the world's seed and the day (chosen), so the same nights fall after a restart and a night never turns on or off halfway; two starfalls are always more than GAP nights apart. Until December 2026 it was the night before every Eclipse: the user wanted it at random times, on rare occasions, with nothing to do with the Eclipse. While it lasts the sky is full of streaks for everyone in the Overworld, and a falling star comes down near each player about every meteorSeconds seconds (drop): seldom at dusk, thickest at midnight, thinning toward dawn (intensity). On some nights (meteorGreatChance) a great meteor comes down near a player, at a random place (December 2026, the user: "random landings"): a village half the time, the open ground three times in ten, the sea one time in five (great(MinecraftServer, Target)).

*update*

- Stars are falling tonight.

*great*

- a village near a player
- the sea near … at
- near
- at

*sleep*

- Stars are falling: the sky's too bright to sleep.

## Blackout

Totality is a blackout (December 2026). When the moon covers the sun every power on Earth falls silent, and for those minutes the dark has things in it.
- Every village bell near a player rings and its people go inside (vanilla's bell: they hide), and the bells ring again before each wave.
- Waves climb out of the ground near everyone out under the sky: the ground cracks open for RISE_TICKS first (BLACKOUT_RISE), then a zombie, husk, skeleton, spider or creeper pulls itself out and comes for them. More on harder difficulties and as the dark goes on, never more than MOST round anyone; none on Peaceful, with mob spawning off, or for anyone under a roof.
- With no sun nothing undead burns (mixin/SunlessBurnMixin asks sunGone).
- The Company comes for the hunted in the dark: totality counts as night for a raid (CompanyOps.dark).
- When the light comes back (departure, or the eclipse ended), the undead the dark brought catch fire and the rest sink back into the ground (BLACKOUT_SINK); and every power comes back at once, a surge of light from everyone who has one (BLACKOUT_SURGE) and a full stamina bar.

Powers are silent the whole time, so this is the one fight a hero has without theirs: guns, blades, walls and each other.

*fall*

- Bells are ringing. Something is moving out in the dark: get under a roof, or stand together.

*ring bells*

- The sun's gone! Everyone inside!

## TraceScannerItem

The Trace Scanner (December 2026): a Company-style wand that hears what a power left behind (Traces). Anyone can use it, but it hears much less than a Vibe user sees: the nearest mark within RANGE blocks, what kind, how far and which way, and roughly how old; never whose it was, never a trail's way. Each sweep burns CORONA Corona from a cell in the inventory, and it rests COOLDOWN ticks between sweeps.

*use*

- The scanner needs a charged Corona Cell in your inventory.

*sweep*

- Nothing within %s blocks.
- Trace of %s, %s blocks %s. %s

*append hover text*

- Use to hear the nearest power trace within %s blocks: what kind, how far, which way and how old, never whose. Each sweep burns a Corona from a cell you carry.
