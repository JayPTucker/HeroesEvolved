# Coats and conjured armour

Four elemental powers can lay their element over the tool or weapon in your hand, and two of them can grow armour
over your body. Neither is a skill you learn: every holder of the power has them, and puts them on a key like any
other move.

## Putting them on a key

Open your powers page, go to **Loadout**, and put the coat (and the armour, if your power has it) on one of the keys
1 to 8 or on the wheel. The Loadout lists them as **Gift (always yours)**. The Guide's *Gear & machines* topic says
the same in game.

| Power | Coat (Power Level 3) | Armour (Power Level 6) |
| --- | --- | --- |
| Cryokinesis | Frost Edge | Rime Mail |
| Pyrokinesis | Flame Edge | none |
| Electrokinesis | Charged Edge | none |
| Geokinesis | Stone Edge | Bedrock Mail |

## Coats

Hold a tool or weapon (a sword, axe, pickaxe, shovel, hoe, trident or mace) and press the key. You raise the tool
across your chest and run your free palm along it from grip to tip; pieces of your element fly from that hand and
close over the tool as the palm reaches the tip. From then on the tool's head or blade is its element, in first
person and on your body for everyone else to see. Each coat follows the shape of whatever you hold, so a sword, an axe
and a pickaxe each become their own elemental weapon, and the handle stays bare in your grip.

- A **Frost Edge** turns it to ice: it freezes from the guard to the tip behind your palm, swells a pixel past the
  edge with a pale rim and deep-blue streaks running along it, grows little crystals off its edges (most of them over
  the guard), and lets frost creep a little way down the handle. Now and then a glint runs along the blade.
- A **Flame Edge** turns it to fire: yellow-hot at the heart, orange, then red at the rim, with heat rolling up towards
  the tip and short tongues flickering off its edges. It burns as bright in the dark, and the top of the handle
  smoulders.
- A **Charged Edge** turns it to dark charged steel with a crackling electric-blue edge and a white bolt zigzagging
  from guard to tip, struck afresh many times a second, with sparks jumping off the edge.
- A **Stone Edge** casts it in cut stone: pieces with dark joins between them, lumps of rock on its edges and a seam of
  jade glowing up the blade. A collar of stone grips the top of the handle.

| Coat | Each blow that lands | Digging |
| --- | --- | --- |
| Frost Edge | +1 damage and chills the foe | the ice takes the tool's wear, so it doesn't lose durability |
| Flame Edge | +1 damage and sets the foe alight (a soaked foe is scalded by steam instead) | what you dig comes out smelted: ore as ingots, sand as glass |
| Charged Edge | +1 damage, and half of it jumps to the nearest other foe (to two of them if the one you hit is wet) | a quarter faster |
| Stone Edge | +2 damage and a harder shove | stone and ore half again as fast |

- **Cost:** 8 stamina to lay it, then 1 a second while it lasts, 1.5 for every blow that lands, and a little for every
  block it improves (Frost pays for the wear it keeps off instead). Only a real swing of the tool counts as a blow.
- **It ends** when you press the key again, put the tool away (even swapping to an identical one), run out of stamina,
  or your power is switched off (a dampener, the eclipse). A Flame Edge is put out by water and can't be lit
  underwater. Nothing is left on the item: a coat is never saved.
- **Refused** with an empty hand or something that isn't a tool ("Hold a tool or weapon to coat it.").

## Conjured armour

Press the key and you cross your arms over your chest, then fling them down and out. Your element shows the plan of
the armour around you, then pieces fly in and lock on from your feet up: boots, leggings, chestplate, helmet, each
with a bright seam as it lands. It protects from the moment each piece lands.

| | Rime Mail (Cryokinesis) | Bedrock Mail (Geokinesis) |
| --- | --- | --- |
| Looks like | a knight of glacier ice: pale plates over dark frost-blue mail, horns swept back, crystals on the shoulders and back, eyes and a diamond core that glow | a knight of cut stone over dark deepslate: a crested helm with a heavy brow, a faceplate and cheek guards, boulders on the shoulders, heavy gauntlets and massive boots; jade seams glow in the stone, with a green eye slit and jade gems on the chest and belt |
| Protection (boots, legs, chest, helmet) | 2, 5, 6, 2 | 2, 6, 7, 2, plus 1 toughness each |
| How much each piece takes before it breaks | 7, 11, 13, 7 | 9, 14, 17, 9 |
| Special | whoever strikes you up close is chilled | knockback barely moves you; you walk a little slower |
| Weak to | fire (and a Flame Edge) wears it twice as fast | explosions wear it twice as fast |
| Cost | 16 stamina, then 2 a second | 18 stamina, then 2.5 a second |

- **Only bare slots.** Armour you are already wearing stays as it is, and a piece never forms over it. If you put
  real armour on over a conjured piece, the conjured one goes. With every slot covered it is refused ("You're already
  wearing armour on every slot").
- **Pieces crack** where you are hit (a blow from above lands on the helmet, a low one on the boots), showing more
  cracks the more they have taken, and **shatter** when spent. A shattered piece grows back after five seconds for 5
  stamina, if you are still keeping the armour up.
- **Geokinesis's Mountain Armor** (a Mountain signature) rouses Bedrock Mail, calling it up first if you aren't
  wearing it: eight seconds of the mountain, then the plates blast off and the mail is gone
  ([geokinesis.md](geokinesis.md#signature-mountain-armor)).
- **A coat mends armour.** Each blow a Frost Edge lands mends your Rime Mail a little (and a Stone Edge your Bedrock
  Mail). A Stone Edge's blows wear other people's conjured armour half again as fast.
- **It ends** on a second press, when you run out of stamina, die, or your power is switched off. Blows that ignore
  armour (falling, drowning, magic) pass straight through it.

## For server operators

`/heroesevolved conjure status [players]` shows each player's coat and every armour piece; `conjure coat` and
`conjure armor` start them for free with the player's own element (the upkeep still runs); `conjure clear` ends both.
The admin console's diagnostics list how many coats and suits are up, and the selected player's.
