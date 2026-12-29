# Fighting styles

Twenty-three powers fight hand to hand on the same controls.

- **The new world's (2.0):** Redshift, Aurora, Sunborn, Worldwalking, Heavyweight, Shade, Overgrowth, Entropy,
  Duplication and Mirage, first on this page.
- **The old world's (1.0):** Superspeed, Cryokinesis, Geokinesis, Regeneration, Invisibility and Telekinesis, after
  them. Pyrokinesis (firebending), Electrokinesis (the lightning style), Hydrokinesis (waterbending) and Vibe have theirs on
  their own pages: [pyrokinesis.md](pyrokinesis.md#firebending-fists-feet-and-dodges),
  [electrokinesis.md](electrokinesis.md), [hydrokinesis.md](hydrokinesis.md#waterbending-the-fighting-style) and
  [vibe.md](vibe.md).

Every strike and counter is reviewed in [Stamina and balance](stamina-balance.md#every-damage-review), including repeated
hits and burning.

## The controls

- **Strike:** left-click with nothing in hand, or anything that isn't a weapon or tool: a block, food, a torch, a
  photo (clicking a block still digs it). A sword, axe, pickaxe, trident, mace, bow or gun keeps its own click and fights
  the ordinary way; data packs add any other item to `#heroesevolved:blocks_style_strikes`.
- **Fists up:** from your first strike or dodge until about a second and a half after your last, whatever you hold
  (in either hand, except a shield) is tucked away, for you and everyone watching, so the punches are thrown with bare
  hands. It is still in its slot, and rises back into view when you stop.
  Clicks within about a second make a combo: the **lead** hand, the **rear** hand, and from Level 2 a **finisher** on the
  third click.
- **Low move:** crouch and click (Level 2).
- **Dodge:** hold **Movement** (Left Alt unless you rebind it) and press A or D to dodge that way, so strafing never
  dodges by accident. From Level 2, Movement + S is the style's **back dodge**. Either key can go down first. While
  you fly on Flight the same keys Barrel Roll instead.
- **Lunge:** Movement + W throws the style's dodge forward, to close on a foe: a fire jet step, a lightning flash, a
  water skate, an ice surf, a speedster's skid, a mind-shove, a breach blink, an earth slide, and for the Reckless
  Brawler a braced shoulder charge. It costs what a dodge costs and evades the same way, but it has its own cooldown:
  **5 seconds at Level 1**, 5% shorter each level after, down to **1.5 seconds from Level 15**.
- **Evasion:** for the first 8 ticks of a dodge, blows from creatures, players and projectiles miss you, and your
  landing is cushioned for two seconds.
- **Counter:** the first blow a dodge evades loads the next strike. Click within two seconds and the rear hand throws
  the style's counter strike for free.
- **Cost:** 2 stamina a strike, 5 for a finisher or low move, 8 a dodge or lunge (11 for the back dodge), 18 ticks
  between dodges, and the lunge's own cooldown above. The numbers are under `fightingStyles` in the common config; the client config's `fightingStyleStrikes` and
  `fightingStyleDodges` turn the controls off.
- **Mimicry:** when you're being somebody, you fight in their style. When you're yourself, you've one of your own: [Same as You](#same-as-you-empathic-mimicry).
- **Slowed time:** caught in someone else's Between Seconds or Perception, you fight at the field's rate: your arm
  swings, the wait before your next strike, the combo window, a dodge's dash and its cooldown and evasion all take n
  times as long (seven at Level 1). The field's holder, their guests and anyone who joined it fight at full pace
  ([Space-Time Manipulation](space-time-manipulation.md#how-slowed-time-holds-what-it-catches)).

## Passing style (Redshift)

Every strike goes past: you never stand in front of a foe trading blows.

| Move | What happens |
| --- | --- |
| **Palm** (lead) | An open hand to the ribs as you go by, and you're behind them. |
| **Elbow** (rear) | The heel turned, and an elbow on the way back. |
| **Shoulder** (finisher) | Straight through, and dead still. The first two late images arrive right behind it. |
| **Sweep** (low) | One hand down and round: everyone within 3 blocks loses their feet. |
| **Late** (any direction) | You were already up to 5 blocks away. The blow lands on your light. |
| **Counter** | The image they hit turns teal and runs through them to you. |

## A Second Early (Space-Time)

The old world's quietest style: no wind-up, no follow-through, one exact movement stopped dead. You hit people who aren't there to see it.

| Move | What happens |
| --- | --- |
| **Two Fingers** (lead) | On the breastbone, and its next second is yours: it stands still for it. |
| **Round It** (rear) | Unhurried, round to the side of somebody standing still, and a palm put exactly where you want it. |
| **Snap** (finisher) | You snap your fingers. Every second you're holding within 12 blocks ends, and everything that was waiting in it lands. |
| **Behind the Knee** (low) | Two fingers, and it goes down where it stands. |
| **Not There** (any direction) | You aren't, for a moment, and then you're 4 blocks off. With Hiro's sword it leaves a cut where you were. |
| **Counter** | The blow you slipped is still hanging in the air. Your next hit turns it round, 8 damage at most. |

## Lodestone (Aurora)

Fists and kicks with the field behind them: the hands draw foes in and the feet send them away.

| Move | What happens |
| --- | --- |
| **Attract Jab** (lead, rear) | A blow whose pull draws the foe onto your next strike, 5 blocks. |
| **Repel Kick** (finisher) | A turning kick that throws them, further if they wear iron, and hurts them again if they hit something. |
| **Field Sweep** (low) | A low spin that takes the feet from everyone within 4 blocks. |
| **Mag-slide** (side, forward) | A low slide along the ground's field. |
| **Field Flip** (back) | Up and backward off the ground, landing soft. |
| **Counter** | The field lets go at arm's length: the attacker is thrown back and Lodes come home through them. |

## Sunshot (Sunborn)

A gunslinger's style, at range: the strikes are quick draws from the hip.

| Move | What happens |
| --- | --- |
| **Hip shot** (lead, rear) | A quick shot of light from alternating hands, 18 blocks. |
| **Both hands** (finisher) | A heavier shot that goes through the first foe it strikes. |
| **Crescent Kick** (low) | A rising kick that leaves an arc of light; if it lands, you flash step back out of reach. |
| **Flash Step** (any direction) | You are light for an instant and 5 blocks away. Your afterimage hangs where you were for a moment. |
| **Counter** | A blow aimed at your afterimage: it turns and fires back at whoever struck it. |

## Shard style (Worldwalking)

A swordsman's footwork with the pieces of Hiro's blade as the sword: slides, turns and a low draw, and no backflips.

| Move | What happens |
| --- | --- |
| **Rising Cut** (lead) | Up from the hip to the far shoulder. |
| **Falling Cut** (rear) | Down from the near shoulder. |
| **Across** (finisher) | A full turn behind the edge; it leaves a small seam where the blade passed. |
| **Low Cut** (low) | A turning cut near the ground that takes the feet from everyone round you. |
| **Step Aside** (any direction) | You break apart and come back together: the blow goes between the pieces. |
| **Counter** | The pieces you left behind cut whoever struck, on their way back to you. |

Every shard out in the world is missing from the blade, so the more seams you hold open, the shorter your reach and the
lighter your cuts. With the pieces drawn on [Hiro's hilt](worldwalking.md#the-broken-blade-from-level-20) you can't come apart, so
there is no dodge.

## Grappler style (Heavyweight)

Holds where Pyrokinesis has jets: every strike ends with your hands on somebody. With something on your shoulder you fight
with that instead: across, back across, and a boot. A log is a club. A zombie is a club too.

| Move | What happens |
| --- | --- |
| **Forearm** (lead) | Across the chest, from the back foot. |
| **Ribs** (rear) | A shoulder in under the ribs, and up. |
| **Up and Over** (finisher) | Both arms round, up, over and down in front of you. It leaves them on their back at your feet, ready to be picked up. |
| **Boot** (low) | A flat boot in the middle that sends them, and whoever stands beside them, back out of reach. |
| **Slip Under** (any direction) | Down beneath the blow and up behind whoever threw it, as far as 4 blocks; with nobody near, a roll over one shoulder. |
| **Counter: Over We Go** | You come up behind them with your arms round their waist, and you both go over backwards. You land on your shoulders. They land on their head. |

The more you hold the shorter the dodge, and past four weights you don't dodge at all: you lean in and take half the blow.

## Shadowboxing (Shade)

You box with their shadow. Your fist stops a hand's width short, or goes into the ground, and the foe's head snaps round
all the same.

| Move | What happens |
| --- | --- |
| **Jab** (lead) | A jab at the air; your shadow's fist lands on theirs. |
| **Cross** (rear) | Thrown low, at the shadow lying at their feet. |
| **Behind You** (finisher) | Your open hand lifts, and their own shadow gets up behind them and hits them with it. |
| **Low** (low) | Your shadow sweeps the feet from under everyone it crosses. |
| **Duck** (any direction) | You drop flat into your own shadow, the blow goes over, and you come up to one side of it. |
| **Counter** | Whoever struck is leaning over your shadow, looking for you. A hand comes up out of it, under the chin. |

While you and your shadow have changed places (Turnabout), every blow reaches twice as far.

## Willow style (Overgrowth)

It bends, and comes back. Your feet stay where they were put, and everything above them whips.

| Move | What happens |
| --- | --- |
| **Whip** (lead) | A green cane out of your sleeve, backhand. It is longer than an arm, and cuts everyone it goes through. |
| **Whip Back** (rear) | Back again the other way, lower. |
| **Heave** (finisher) | Both hands sweep down and up, and a root heaves out of the ground: the foe leaves its feet with a burr on it. |
| **Brush** (low) | A crouching turn with the cane along the grass. Everyone round you loses their footing. |
| **Sway** (any direction) | You go over like a branch, flat to the ground, and spring upright further along. Your hand brushed the ground on the way, and a burr is growing there now. |
| **Counter: Snap Back** | The bend is still in your back: the next blow comes out of it twice as hard, and throws. |

Right after a Sway, every [core move](overgrowth.md#the-five-core-moves) is aimed at whoever you dodged.

## Open Hand (Entropy)

Every strike is a touch, and never a fist. It steps toward a blade, not away from it.

| Move | What happens |
| --- | --- |
| **Heel** (lead) | The heel of the palm to the chest. |
| **Back of the Hand** (rear) | Across the jaw, as you turn. |
| **Both Palms** (finisher) | Low, with your whole weight behind them. It throws the foe back and leaves a print for nothing. |
| **The Knee** (low) | A low push at the knee, which hurries whatever is already going there. |
| **Inside** (any direction but back) | Up to 4 blocks toward whoever is in front of you, under the arm and out behind them. |
| **Counter** | Your hand runs all the way down the arm that swung: what it holds is ready to break. Within a quarter of a second of the blow, it counts as a full print. |

With a blade of [scrap](entropy.md#rust-iron-the-duel) in your hand you reach further, hit harder, and every cut is a print.

## Tag (Duplication)

Every blow is handed on. You never throw two in a row: another of you is already throwing the next.

| Move | What happens |
| --- | --- |
| **Jab** (lead) | Yours, straight and quick, with everyone who's out landing their own from their side. |
| **Hook** (rear) | One of you steps out through your shoulder with it, and stays bent over. |
| **Heel** (finisher) | You go over that bent back and come down heel first, and the foe goes down. Then there's only one of you again, standing where the last blow landed. |
| **Sweep** (low) | Everyone goes low together, and it's off its feet. |
| **Either Side** (any direction) | The blow comes down the middle and you go round both sides of it. You're one again up to 4 blocks away, the way you chose. |
| **Caught Between** (counter) | The two of you come back together a little early, with the attacker still in the middle. |

## Misdirection (Mirage)

Every blow comes with something that isn't there.

| Move | What happens |
| --- | --- |
| **The left** (lead) | It's false. The right is real, and comes from the side they aren't guarding: round a shield, and past some of their armour. |
| **Look there** (rear) | You point over their shoulder. They look, and the blow comes from behind them. A player's head is never turned. |
| **The hammer** (finisher) | Both hands come down together round nothing at all. A shadow lands on the ground, and for that one blow there's a great hammer: it hits everybody under it. |
| **The foot** (low) | A hand waved up here, and a foot where there was only a pool of sky. |
| **Just Out of Reach** (any direction) | The ground between you slides open: there were three more blocks of it than they thought, and the blow falls short. |
| **Just in Reach** (counter) | The ground shuts again, and your fist arrives with it. |

## Blur Boxing (Superspeed)

Every blow's thrown on the way past, and you don't stand in front of anybody ([superspeed.md](superspeed.md)).

| Move | What happens |
| --- | --- |
| **Jabs** (lead) | Three of them, too quick to see, 4.5 blocks. |
| **The Pass** (rear) | Right by its shoulder. It turns round to look, and it falls in behind you. |
| **The Skid** (finisher) | From up to 9 blocks off (0.8 + 0.2 per level). You've stopped and it hasn't: it goes on past you, into whatever's there. |
| **The Slide** (low) | Under its legs (0.6 + 0.2 per level), and it comes down in your wake. |
| **Skid Turn** (left, right) | About five blocks to the side, crouched low and leaning away from the slide, with your trailing hand flat on the ground. |
| **Skid Stop** (back) | Side on and down on one knee, a hand dragging, to a halt about six blocks back (eight and a half from Level 2). |
| **Too Slow** (counter) | Six blows from six sides, and you're not there at the end of it. |

Every dodge moves your real body; nothing teleports. Most of the ground goes in the first few ticks and the rest is a
short slide. The evasion window and counter are the same as every style's.

## Ice Skater (Cryokinesis)

Long slow lines, and then perfectly still. The blade cuts, and the third cut takes hold of what they were doing
(see [cryokinesis.md](cryokinesis.md)). Any strike breaks a frozen moment in its reach, so the next thing hit is hit by that too.

| Move | What happens |
| --- | --- |
| **Outside Edge** (lead) | A long low cut as you glide past, 4 blocks. |
| **Inside Edge** (rear) | Back the other way, with the other foot. |
| **Toe-Pick** (finisher) | You stop dead on one toe, palm out, and shove them (4.5 blocks). Their own swing freezes in front of it. |
| **Ring** (low) | One turn on the spot: everyone within 3.5 blocks is cut and sent sliding. |
| **Glide** (side, back) | One long glide that leaves a strip of ice for three seconds, and foes slide on it. |
| **Hard Freeze** (counter) | The blow that missed hangs there. Your next strike sends it home. |

## Talon (Flight)

Every blow lands from above, and leaves you higher than it found you ([flight.md](flight.md)). While you fly, the dodge keys Barrel Roll
instead.

| Move | What happens |
| --- | --- |
| **Heel** (lead) | Down on a shoulder, 4 blocks, and you push off it. |
| **Rake** (rear) | The other foot, across, as you turn over. |
| **Stoop** (finisher) | You're over their head by now. You fold, and come down with both feet on everyone within 2.3 blocks. |
| **Skim** (low) | Flat along the grass, and their ankles go from under them. |
| **Tuck** (side, back) | A roll along the ground, or a flip backwards. |
| **Six O'Clock** (counter) | You come out behind them, and above. Your next blow counts as a fall from 12 blocks. |

## Hot Hands (Induced Radioactivity)

Every blow gets rid of a little of it, and now it's theirs ([induced-radioactivity.md](induced-radioactivity.md)). Each strike lets out 3
Core and leaves its print.

| Move | What happens |
| --- | --- |
| **Push** (lead) | One flat hand to the chest. A dose of 1. |
| **Slap** (rear) | The other one, back across. A dose of 1. |
| **Both** (finisher) | Both hands, with your whole weight behind them. A dose of 2, and they're thrown. |
| **Shin** (low) | A hand on their shin. They limp for a second. |
| **Side Vent** (dodge) | It goes out of one side of you, and you go the other way. 5 Core. |
| **Hold This** (counter) | You take the fist in your open hand. They've had all 5. |

## Tiger and Crane (Geokinesis)

Geokinesis's earthbending, after Hung Gar. Every blow pulls rock up out of the ground into the hand, and an earthbender
doesn't hop out of the way: the side "dodge" is the ground carrying you, braced. Every blow is a quarter harder at full
Root (see [geokinesis.md](geokinesis.md#root-and-footing)).

| Move | What happens |
| --- | --- |
| **Tiger Claw** (lead) | A raking claw with stone closing over the fist, 4 blocks. |
| **Gauntlet Claw** (rear) | The rear fist lands in a full stone gauntlet: 40% harder and a bigger shove. |
| **Twin Slab** (finisher) | Both palms drive a slab of ground out ahead into everything in front of you (5 blocks), knocking it back. |
| **Horse Stomp** (low) | A ring of stone spikes stabs up round you (3.5 blocks): hurt, slowed and bounced. |
| **Earth Slide** (side) | The ground carries you sideways, upright and braced: a blow taken in it lands at half strength. |
| **Sink and Surface** (back) | You sink into the floor and come up a few blocks away; blows miss you under it. |
| **Neutral Jing** (counter) | The first blow taken in an Earth Slide: a pillar answers the attacker at once, and the next claw goes to them, half again as hard. |

## Reckless Brawler (Regeneration)

They can't stay hurt, so they don't fight like somebody who can. Every swing costs a little health, and hits up to half as hard again the
worse off they are. **It matters what they're swinging** ([regeneration.md](regeneration.md)): a grown arm changes the blow it throws. An arm
that isn't there can't swing.

| Move | What happens |
| --- | --- |
| **Hook / Haymaker** (lead, rear) | From much too far back, 4 blocks. Whatever's grown on that arm goes with it. |
| **Headbutt** (finisher) | The foe reels: weak, slowed and dizzy for a few seconds. It costs a heart. |
| **Tackle** (low) | Shoulder down, 5 blocks. On bone legs it's a stamp. |
| **Brace** (any direction) | They don't dodge. For most of a second every blow lands at half strength, and the direction is the part they give. |
| **Payback** (counter) | The next swing gives back 80% of everything that was braced. |

## Changeling (Shapeshifting)

Every strike in it is a different animal ([shapeshifting.md](shapeshifting.md)). With a part kept on their arm, the strikes are that arm's.

| Move | What happens |
| --- | --- |
| **Paw** (lead) | A fast slap that turns their head. |
| **Claw** (rear) | Down across them, and it gets past a shield. |
| **Hoof** (finisher) | They're on their back. |
| **Tail** (low) | You spin, and it takes their feet away. |
| **Go Small** (any direction) | You're a cat, for half a second, and you go straight between their legs. |
| **Come Up Big** (counter) | You were small, right behind them. Now you're a bear. |

## Call and Answer (Sonic Resonance)

The first two each send out a small ring, and the shout is where they cross ([sonic-resonance.md](sonic-resonance.md)).

| Move | What happens |
| --- | --- |
| **Clap** (lead) | Both hands, by their ear. |
| **Stamp** (rear) | A step in, and the ground hums. |
| **Shout** (finisher) | From the chest, and it's the one that hurts. Whoever's in one of your rings when it gets to them is in a crossing. |
| **Slap** (low) | A flat hand on the ground, and a ring takes their feet away. |
| **Off the Beat** (any direction) | Half a step, late, and there's a hum where you were. Whoever was after you goes for that. |
| **Answer Back** (counter) | They made a noise when they swung. You sing it straight back at them. |

## Two Fingers (Telepathy)

There isn't a punch in it. Every blow's a small one, in exactly the right place ([telepathy.md](telepathy.md)).

| Move | What happens |
| --- | --- |
| **The Tap** (lead) | Two fingers on the forehead (0.8 + 0.13 per level), and you've read it. |
| **The Palm** (rear) | Flat on the chest, and it's lost its place. |
| **The Wrist** (finisher) | You turn its own hand round, and it hits itself: 0.85 + 0.2 per level, and a third of what it hits for. |
| **A Word** (low) | A word in its ear (0.85 + 0.2 per level), and it looks behind it. There's nobody there. Up to three at once. |
| **Already Moved** (dodge) | A few inches, before it's swung, looking at where its fist is going to be. |
| **What Was I Doing** (counter) | It stops, halfway through. You're holding what it was thinking. |

## Toolbox (Matter Assembly)

Whatever tool the job wants. It's made as you swing, and it's gone after ([matter-assembly.md](matter-assembly.md)).

| Move | What happens |
| --- | --- |
| **The Hammer** (lead) | Short, from the elbow (0.8 + 0.13 per level). |
| **The Saw** (rear) | Across, and back the other way: 0.4 + 0.065 per level each time, to up to three. |
| **The Spanner** (finisher) | Round an ankle, and a turn: 1.3 + 0.2 per level, and it's on its back. |
| **Under the Car** (low) | Flat on your back on a board with wheels, and out the other side, 6 blocks on: 0.9 + 0.15 per level to whoever you go under. |
| **Sliding Door** (dodge) | A plate opens beside you and shoves you a step. It's there for a second, and they usually hit it. |
| **Jack-in-the-Box** (counter) | There's a spring under them. They go up, and the big hammer's waiting when they come down: 1.6 + 0.26 per level. |

## Force Palm (Invisibility)

They're being hit with something they can't see ([invisibility.md](invisibility.md)). From a clear start, the first one lands half as hard
again.

| Move | What happens |
| --- | --- |
| **Palm** (lead) | It stops short of them, and it gets there anyway: a small pane in front of the knuckles. |
| **Fan** (rear) | The back of the other hand, and three panes go with it. |
| **Door** (finisher) | Both palms, and it's as wide as a door. |
| **Shin** (low) | A pane along the ground, at the height of a shin. |
| **Shield Slide** (dodge) | You slide off behind a pane, and it stays where you were. |
| **Sore Hand** (counter) | Their fist meets something. Their next blow is half as hard, and your next one is harder. |

## Hands in Pockets (Telekinesis)

You keep your own hands in your pockets the whole time ([telekinesis.md](telekinesis.md)). If both of the others are full, whatever's in one of
them does the slapping.

| Move | What happens |
| --- | --- |
| **A Slap** (lead) | From the left (0.7 + 0.12 per level), and it turns round to see who that was. |
| **Another** (rear) | From the right, before it's finished turning round. |
| **The Flick** (finisher) | One finger, cocked against a thumb, on the forehead: 1.3 + 0.2 per level, and it's on its back. |
| **Mind the Step** (low) | A hand goes along the ground (1.1 + 0.2 per level) and has its feet away. You step over it. |
| **Scruff of the Neck** (dodge) | One of your own picks you up by the collar and puts you down a step to the side. |
| **Arm's Length** (counter) | A palm on its forehead. It swings, and it swings, and it can't reach. Then the flick. |

## Same as You (Empathic Mimicry)

Yours, when you're being yourself ([empathic-mimicry.md](empathic-mimicry.md)). It's whoever's in front of you.

| Move | What happens |
| --- | --- |
| **Theirs** (lead) | The last punch they threw, with the same hand (0.8 + 0.13 per level). If they haven't thrown one, it's a plain one. |
| **Theirs, the Other Way Round** (rear) | The same one, in a mirror. |
| **Yours** (finisher) | An open palm, flat on their chest: 1.5 + 0.22 per level, and it's gold. |
| **When They Step** (low) | You step when they step, and put your foot where theirs was going (1.1 + 0.18 per level). It stops them for a moment. |
| **Mirror Step** (dodge) | They go left, so you go left, and you've gone straight past each other. |
| **After You** (counter) | They swing. You swing the same swing, half a beat behind, and inside it. The harder theirs was, the harder yours is. |

## For developers

How the engine works, what makes a good style and how to test and photograph one:
[agents/fighting-styles.md](agents/fighting-styles.md).
