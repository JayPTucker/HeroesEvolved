# Guynorman's fight

**Being designed, not built** (December 25, 2026). The moving sketches are `tools/effect-sketches/guynorman.html`; the story round the
fight is [volume-two-chapter-two.md](volume-two-chapter-two.md). This page is the brief it is built from, and turns into the player's page when it is.

## Who

- **What he wants:** some of Lily's light is still up in the big mirror at Noonday. He hears her in it, thinks she is stuck, and wants to pull her out. You are in
  the way.
- **His one rule:** what he breaks, he breaks twice. A blow stays in the air as his own fist in stopped time, and when he closes his hand it lands again.
- **His arm:** the shard of the sword in it has Sylar's blood on it. Each of its five big blades holds something Sylar stole, and lights in its own colour before he
  uses it.
- **Colours:** the arm's violet `#8a4cff` and its pale edge `#f2e6ff`; the blades' violet `#b072ff`, amber `#ffb347`, blue `#7fd4ff`, white `#d8fbff` and red
  `#ff5a6e`; his own teal `#2c9aa0`, and Lily's scarf `#f0bb35`, on the hand he never hits with.

## Where, and in which order

| Part | Where | Health | The arm | What he has |
| --- | --- | --- | --- | --- |
| 1. The arm drags | Noonday's yard | 100 to 66% | 0.8 of its size | It lands twice, the long sweep, the yard over your head, blades in the ground |
| 2. It heals bigger | The tower's stairs | 66 to 33% | 1 | The same, in less room, the freezing stairs, and the split that closes |
| 3. It carries him | The balcony at the big mirror | 33% to the shard | 1.36 | Whatever blades he has left, faster, and the floor that stops |

He is met twice before that: in town (he can't be beaten there) and for a minute at the third mast, where only his rule and one blade are shown.

## Moves

Times are in ticks, twenty a second. Every mark fills exactly as the blow lands, and stays where it was when it began.

| Move | Blade | Tell | Lands | What it does | How it is answered |
| --- | --- | --- | --- | --- | --- |
| **It lands twice** | Violet | 26, the arm goes up | A circle of 2.7: 14, then 18 and a knockdown | Up to three stay hanging, and one closed hand lands them all | Stand anywhere else, and remember where |
| **The long sweep** | Violet | 22, the arm goes wide | A half ring, 3 to 6 blocks out: 11 | Its cut stays standing (3 to walk through) and goes back the other way, 6 ticks end to end | Jump it, be inside 3 blocks of him, or at the far end for the way back |
| **The yard over your head** | Amber | 30, his fingers go in | Eight pieces, one every 13: a circle of 1.6, 12 each | The shadows follow you, and stop 12 before the drop | Keep moving. 40 damage while he holds them drops the lot on him |
| **He pulls down the light** | Amber | 40, he reaches up | Nobody | That mast stops pushing for as long as he has it | 60 damage makes him let go. His back is to you |
| **Blades in the ground** | Blue | 48, four of them, humming | Everything between them: 16 and a short stun | | Get out, or knock one over: it goes back up his arm |
| **The stairs freeze** | White | 20, his palm goes down | A step every 6: 6, and held by the feet for 60 | Spikes come up behind it | Keep climbing. Anything heavy, hot or rooted breaks it back down to him |
| **It heals bigger** | Red | The split hangs open 58 | Nobody | A fifth of what he lost comes back, and the arm grows | Don't let it close (below) |
| **The floor stops** | Violet | 26, three patches fill | Circles of 2.2, stopped for 60 | You are held as you were, then the arm comes down on you | A friend's hit breaks it. Alone, moving hard for 40 does |

- **Up close** he only shoves with the arm's elbow (10 ticks, 6 damage, a long push), so standing behind him isn't safe for ever.
- **Whoever climbs out of reach** has the slab under them pulled out (Telekinesis), or a hanging blow is thrown at them.
- **He is slow.** 0.11 blocks a tick in part one. The arm is what reaches you.

## Weak windows

- **Break the blade while it is lit** (22 to 30 ticks before every use; 25 damage to it). The ability goes off in his own arm, he is open for four seconds, and he has lost it
  for the night. An unlit blade only rings.
- **The split.** At every quarter of his health the arm comes open for 58 ticks and takes double. Something in it holds it open for six seconds, and then nothing grows.
- **Spent.** After a closed hand has landed three blows, his arm lies on the ground for 45 ticks.
- **The dark.** When the shield over the mirror grows, his arm goes out for five seconds: no blades, no second blows, double damage.

## What each power does here

| Power | The blades and the split | What lands twice | The yard, the circuit and the stairs |
| --- | --- | --- | --- |
| Redshift | Slowed light on the split: it closes at a quarter of the pace | Runs out from under it, or carries somebody out | Outruns the cold; knocks a blade down in passing |
| Worldwalking | Wedges the split with a cut that won't close; takes out the shard | Sends a hanging fist through a rift, back at him | Steps over the frozen stairs |
| Heavyweight | Weighs the split open; breaks a lit blade in one blow | Braces, and is not knocked down | One blow drops the whole yard; stamps the cold back down |
| Shade | Goes into the split's own shadow and out behind him | Passes under a hanging fist's shadow | The shadows of the slabs are doors |
| Overgrowth | Roots hold the split open | Roots hold a hanging fist up for three seconds | Holds a landing against the cold; catches a slab |
| Entropy | Ages the split, so it can't knit | Ages a hanging fist away | Rusts a standing blade through |
| Duplication | One of them is in the split, and it closes on nobody | He closes his hand on the wrong one | Everybody knocks down a blade at once |
| Mirage | He goes for a blade that isn't lit | He aims the first blow at somebody who isn't there | The shadows follow the lie |
| Aurora | At the mirror. Down here: holds the arm by its iron | Turns the sweep aside | Holds the standing blades down |
| Sunborn | At the mirror. Down here: burns the split's edges, so they won't meet | Out from under in a flash | Melts the stairs |

Anybody at all can hit a lit blade, push a bar from the yard into the split, and knock a blade over.

## The rules

Copied from the Director's fight (`turning/NoonFight`), except where they differ.

- 620 health for one, scaled by the party's strength (`BossScaling`); no blow over 6% of it, no second over 4%; full damage within 24 blocks, none from 36.
- What is meant to hurt him goes through the caps: a broken blade (5% of his health), a dropped yard (6%), a closed circuit with a gap in it (5%).
- **Nobody loses the story here.** Whoever goes down is carried out of the gate and walks back in, as at the Director's. With nobody left standing he starts his part again,
  with the blades he still had.
- He is in `c:bosses`. He can't be lifted, held, frozen or put through a rift.
- **He doesn't die.** At a twentieth of his health he stops at Lily's door, and the rest is the scene there: Theresa on the radio, the shard, the fall, and Redshift catching him.

## Built from

- **One rig.** `tools/effect-sketches/guynorman-model.js` has the bones, their lengths and the reach: the hand and the feet go where the server says, and the joints are
  worked out from that. So the fist that is drawn is the fist that hits. The model takes both from it.
- **One geometry** (`GuyGeometry`) for the fight, the drawing and the tests, as `NoonGeometry` is.
- **Music:** his theme is the user's own. Until it is there, the fight has the arm's own sounds and no music.
- **Nothing old:** Telekinesis, Cryokinesis and Regeneration are drawn again here, at 2.0's standard.
