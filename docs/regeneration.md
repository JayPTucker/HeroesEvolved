# Regeneration

One of the old world's powers ([1.0-powers.md](1.0-powers.md)): nobody has it or draws it in the new world, and it climbs to
Level 20. Remade in December 2026 from [this design](regeneration-rework.md). What every move costs is in
[stamina-balance.md](stamina-balance.md), and how far each reaches is in [projectile-ranges.md](projectile-ranges.md).

## The idea: what breaks you grows back ready for it

You're in five parts: two arms, two legs, and the middle of you. **A real wound opens the part it lands on. Two seconds later it's shut,
and something has grown there, made of whatever hurt you.**

- **A real wound** is a heart or more. Small ones add up, over 3 seconds.
- **It guards you from that kind of harm,** all of you, not just that part. One part takes a third off it, two take half, and three or
  more take two thirds.
- **It gives that part a blow of its own.** That's the other half of the reason to have one.
- **A part has room for one.** Something new hurts it, and the old growth falls off.
- **Then it sheds.** 10 seconds after you were last hurt, it drops off in bits, and you're yourself again.

| What hurt you | What grows | What it does to them |
| --- | --- | --- |
| Fire, lava, lightning | **Char.** Black, cracked, red underneath | Sets them alight |
| Blades, claws, teeth | **Plate.** Scar on scar, like the shell of a crab | Cuts, and gets past a shield |
| Falls, fists, blasts | **Bone.** Thick, white, much too much of it | Throws them |
| Arrows, shots, thorns | **Barbs.** Short, dark, and pointing outwards | Stick in whoever hits you, and go on hurting for 3 seconds |
| Poison, wither, magic | **Bitter.** Your veins go dark, and so does your blood | Whoever draws it is poisoned, and so is whoever you hit |

A campfire, a cactus and a staircase are a workshop, then. But a growth you gave yourself with your own weapon doesn't count.

## How it plays: get hurt on purpose

1. **Look at what they've got.** Bows? A sword? Decide what you want to be made of.
2. **Take the first one,** and pick the part that takes it. That's what the Brace is for.
3. **Use it.** Every growth hits in its own way, and it's best at once.
4. **Go down, if you have to.** You'll be back, and you'll be made of whatever did it.

What beats you: the first ten seconds, foes who never hurt you the same way twice, and being left alone.

## Every Scar (the overcharge)

When eight real wounds have shut, press Rapid Mending and Blood Gift together.

- **For 8 seconds every part has every growth,** and you're half a head taller.
- **The price:** then it all sheds. You're pink and new, and everything hurts half as much again, for 4 seconds, and one more for
  each you stayed past 8. Nothing grows in that time.

## A body that grows

You can always see what you're made of, part by part, and so can everybody else. In first person, it's on your own arms.

| Level | How Regeneration looks |
| --- | --- |
| 1 | Two parts can be grown at once. The growths are lumps and patches, and the skin round them is raw |
| 10 | Four. They come up in the shape of the part: a bracer, a greave, knuckles |
| 20 | All five, and they meet |

**Prefer less gore?** Effects Settings, **Severed limbs: Fade only**. A missing limb fades out and back in. The growths stay, because you
need to read them.

## The five core moves

All five keep their names. Close it, share it, hit with it, take theirs, and get up. Each reads how you pressed it. There's no number to
fill: your body is the bar.

| Level | Move | Tap | Hold | In the air | Sprinting | Sneaking | Right after a Brace |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | **Rapid Mending** | 3 hearts back, and whatever's open is grown, now | It goes on while you walk, for up to 4 seconds | You go limp. Your legs take all of the fall, and both come up bone | Tear yourself loose, from a web, a fist or a block of ice. It costs some skin | Everything comes out of you: arrows, shots, poison. The arrows are yours | The wound you've just braced: half of the hurt, and all of the growth |
| 1 | **Blood Gift** | 3 hearts to a friend, 12 blocks away. It costs you one and a half | They get your newest growth as well, for 10 seconds | It rains on everybody under you | Slap hands as you go by. You both run faster for 3 seconds | Fill a bottle, for later, or for somebody else | In their eyes. They can't see for 2 seconds, and if they're undead, it burns |
| 3 | **Indestructible** | Your newest growth strikes, in its own way | All of them, one after another | You land on it. The further you fell, the wider it is | Head down, and straight through: doors, fences, people | Plant yourself. For 4 seconds nothing moves you, and nothing gets by | Break your hand on them. It was going to grow back anyway |
| 6 | **Blood Bond** | A friend's next wound is yours. You grow from it | A third of everyone's within 8 blocks, for 10 seconds | Get under somebody who's falling. They land on you | Shoulder in between. For 4 seconds, what's meant for them is yours | Give it back: what you've taken for them heals them all | Whoever hit you feels it, exactly as you did |
| 10 | **Second Life** | A friend who's down gets up. One who isn't can't be killed, once, for a minute | Everyone within 8 blocks who's nearly gone comes back to half | Fall down dead. They lose interest | Run right out of your skin. It goes on standing there, being hit | Leave your arm behind. It holds on to an ankle for 4 seconds | They think that did it. They turn round, and your next blow counts double |

- **Growing needs a wound.** None of these gives you a growth for nothing.
- **An arm you've left behind** is an arm you haven't got. It's 4 seconds before it's back, whole, with nothing on it.
- **You can't be killed by your own moves.** Blood Gift, a broken hand and the rest stop at your last heart.
- **Sneaking with an empty syringe** fills that instead of a bottle, for [the Formula](formula.md).

## Reckless Brawler: the fighting style

Heavy swings that cost a little health, and hit harder the worse off you are. **It matters what you're swinging.**

| Move | How | What happens |
| --- | --- | --- |
| **Hook** | Attack | From much too far back. A grown arm changes the blow it throws |
| **Haymaker** | Attack again | The other arm, and whatever's on that |
| **Headbutt** | Attack a third time | It leaves them reeling, and costs you a heart |
| **Tackle** | Crouch and attack | Shoulder down, 5 blocks. On bone legs it's a stamp |
| **Brace** | Movement and a direction | You don't dodge. For most of a second every blow lands at half strength, and the direction is the part you give them: left arm, right arm, chest or leg |
| **Payback** | Take a blow in a Brace | 80 in every 100 of what you braced goes into your next swing |

Char sets fire to them, plate cuts, bone throws, barbs stay in, and bitter poisons. An arm that isn't there can't swing.
`fightingStyleStrikes` and `fightingStyleDodges` in the client config switch the style off. The rules every style shares are in
[fighting-styles.md](fighting-styles.md).

## Getting around

Outside the tree, for everyone with Regeneration. **It depends on what you're made of.**

- **Jump off things (Level 1).** Falls hurt you half as much, and your legs come up bone. Land on bone legs, and you keep all of your
  speed, and run a third faster for 3 seconds.
- **Barbed arms climb (Level 6).** Any wall, as fast as a ladder.
- **Charred legs wade (Level 10).** Through fire, over hot stone, and through lava, as if it were a pond.

## Move evolutions

Five times, you pick one of two versions of a core move, for good until a respec.

| Level | Move | Evolution A | Evolution B |
| --- | --- | --- | --- |
| 10 | Rapid Mending | **Belt and Braces:** one wound grows on two parts at once | **Clean Break:** snap a growth off, and throw it. It does what it does, 16 blocks away |
| 10 | Blood Gift | **Strong Stuff:** their growth lasts 30 seconds, and it goes to every friend beside them | **Pass It On:** it runs on to the next friend who's hurt, up to four, and home again |
| 10 | Indestructible | **Wrecking Ball:** the run doesn't stop for 20 blocks, and it takes them with it | **Splinters:** a bit of it stays in them, and does it again a second later, and again |
| 14 | Blood Bond | **All Mine:** you take the whole of it, not a third. You grow twice as fast | **Fair Shares:** each wound is split between everyone in the bond, so nobody takes much |
| 14 | Second Life | **Still Warm:** they get up made of whatever put them down | **Empty Suit:** the skin you left keeps your growths, and it goes off when they break it |

## Skill tree

All three open from Level 1. Capstones open at Level 18, and a build holds one (two once Evolved, at 20). Any earlier skill in the same
branch opens the next. What each costs is in [stamina-balance.md](stamina-balance.md).

### Adaptation (what you're made of)

| Level | Node | Kind | What it does |
| --- | --- | --- | --- |
| 1 | **Reckless Abandon** | Passive | For 4 seconds after it's grown, a part hits half as hard again |
| 3 | **Adrenal Rush** | Active | Shed everything you've grown, at once. Each one is a heart back, and 2 seconds of running very fast |
| 6 | **Callus** | Passive | Your growths last 30 seconds, not 10 |
| 10 | **Belt and Braces / Clean Break** | Evolution | See above |
| 10 | **Wrecking Ball / Splinters** | Evolution | See above |
| 10 | **Last One Standing** | Signature | [Below](#signature-last-one-standing) |
| 14 | **All Mine / Fair Shares** | Evolution | See above |
| 14 | **Mixed Blessing** | Passive | A part has room for two, and a blow with it does both |
| 18 | **Perfect Adaptation** | Capstone | Grow the same thing on four parts, and that harm can't touch you at all until it sheds |

### Martyr (other people's wounds)

| Level | Node | Kind | What it does |
| --- | --- | --- | --- |
| 1 | **Shared Blood** | Passive | For 6 seconds after you've healed a friend, a third of what hurts them comes to you |
| 3 | **Bloodletting** | Active | Cut your palm, and throw it, 6 blocks. Friends it splashes heal, and the undead burn |
| 6 | **Take the Wound** | Active | Put a palm on a friend's wound, and it's yours. They're healed, and you grow from it |
| 10 | **Strong Stuff / Pass It On** | Evolution | See above |
| 10 | **Scar Tissue** | Passive | What you've grown for somebody else never sheds while they're within 16 blocks |
| 14 | **Give It Here** | Active | Every fire, poison and curse on your friends within 8 blocks jumps to you. It counts as one good wound |
| 14 | **Family Likeness** | Passive | Friends within 4 blocks of you have half of what your growths guard you from |
| 18 | **Martyr** | Capstone | A friend within 8 blocks is about to be killed, and you are instead. You go down, and get up in 3 seconds. Every 2 minutes |

### Recovery (going down, and getting up)

| Level | Node | Kind | What it does |
| --- | --- | --- | --- |
| 1 | **Back on Your Feet** | Passive | You get up, and your heart starts with a thump that throws everyone within 5 blocks |
| 3 | **Lend a Hand** | Active | Throw your own arm, 16 blocks. It pulls a lever, opens a door, or brings you something back. Then you've got two again |
| 6 | **Raw Bone** | Passive | A limb that isn't finished growing is all bone. It hits as hard as ever, and they bleed |
| 10 | **Quick Recovery** | Passive | You're down for a third less time, and Rapid Mending's ready when you get up |
| 10 | **Revive** | Active | Both hands on a friend's chest, and push. From under a third of their health to well over half |
| 14 | **Still Warm / Empty Suit** | Evolution | See above |
| 14 | **Not Dead Yet** | Passive | While you're down you can crawl. Whoever steps too close, you take by the ankle, and they come down too |
| 18 | **Second Wind** | Capstone | Once in every fight, going down takes 2 seconds, and you get up with no harm on you at all |

### Signature: Last One Standing

Arms wide, and for 6 seconds every foe within 12 blocks comes for you, and nobody else. Every blow lands at half strength, any blow counts
as a real wound, however small, and the parts take turns, so it's the quickest way there is to grow. **Then you let it all go,** or press
again to do it early. Every growth bursts off you at once, and everyone within 8 blocks gets a piece of what they gave you.

## Going down

**A killing blow doesn't kill you. It puts you down,** and you lie there until you've mended.

| Level | 1 | 3 | 6 | 10 | 15 |
| --- | --- | --- | --- | --- | --- |
| Time on the ground | 90 s | 60 s | 40 s | 25 s | 12 s |

- **You get up with a growth on every part you've room for,** for whatever put you down.
- You can't move, act or use powers, and the screen counts down. A body on the ground can't be hurt any further, and monsters think it's
  dead and walk away. Missing limbs grow back while you lie there.
- **No death loops:** if you went down in lava, under water or inside blocks, you're moved to the nearest safe ground before you stand.
- **Giving up:** after five seconds down, hold **Sneak** for three to wake at your bed, whole, with everything you had.
- Logging out on the ground keeps the rest of the wait for when you come back.
- **What still truly kills you:** the void and `/kill`, a time paradox, **Sylar**, and having your blood drawn by force: while
  **Drained**, you can die.

**A meltdown can't kill you either.** You're the only one who can stand in one without a suit. It burns you, and it never takes you below
half a heart. See [Meltdowns, friction and the suits](protective-suits.md).

## Severed limbs

A **blade hit of 7+ damage** (swords and axes) or an **explosion** of 7+ takes the limb nearest the
hit: the side it came from, an arm if it came from above your hips. Only the Regeneration holder
loses limbs.

- **Without an arm** you can't attack, use items or mine with that hand, and it holds nothing.
- **Without a leg** you move 40% slower and can't sprint or jump well; without both, you crawl at 20%.
- **It grows back from the bone out:** a raw stump for a second, then the bone pushes out to full
  length (with a knob at the elbow or knee), muscle wraps it from the joint down, and the skin closes
  over it. It takes 12 seconds at Level 1 down to 4 at Level 5; Rapid Mending regrows it in a second.
- Sounds follow the stages: a bone creak, a wet squelch, a slide as the skin closes.
- Armour on a missing limb is hidden too, and first person shows the arm gone.
- **Prefer less gore?** Effects Settings → **Severed limbs: Fade only** makes a missing limb just
  fade out and back in. It changes only what you see.

## Classes and Ultimates

| Class | Ultimate | What it does |
| --- | --- | --- |
| Offense | **Can't Stop Me** | You let them hurt you, and now you've got hold of them. Six blows, each one closing a wound, and the last over your knee. The wound they gave you decides what your fists are made of |
| Defense | **Unkillable** | 12 seconds in which nothing can take your last heart. You grow from every single thing that tries, and when it's over it all bursts out of you |
| Support | **Lifeblood** | Threads run to every friend within 16 blocks, half their health comes back, and one killing blow each is caught. They're made of what you're made of, for 15 seconds |

## Hidden techniques

Found by experimenting, not bought. The journal of skills shows a blank row for each until you find it; once found, it is yours for good.

| Technique | How it's found | What it does |
| --- | --- | --- |
| **Gills** | Run out of air under water, and hold on until your last heart | They open in your neck. You can breathe it, for 5 minutes at a time |
| **Thick Coat** | Freeze in powder snow until it hurts | Fur. Cold can't slow you for 10 minutes, and wolves think you're lovely |
| **Pincushion** | Have ten arrows in you at once, then push them out | They all leave together, in every direction |
| **Struck Twice** | Be hit by lightning, and stand up | It stays in the arm. The next blow you land lets it out |
| **Arm Yourself** | Lose an arm, and pick it up with the other one | It's a club. It's a good one, too, until the new arm's in |
| **Iron Stomach** | Eat something rotten, something raw and something poisonous, one after another | From then on anything's food, and nothing you eat can hurt you |
| **Geronimo** | Jump from 60 blocks up, and get up again | You leave a crater, and anybody who was in it is on their back |

## With other powers

Besides its [power combo](#power-combos):

- **With Pyrokinesis: Walking Bonfire.** A friend sneaks up with a hand on your back, and sets light to you, all over. You're char from
  head to foot, you don't go out for 10 seconds, and everything you walk into catches.
- **With Flight: Drop Me.** They take you up, and let go. You land on bone, and it's as wide as you were high, up to 16 blocks. Sneak as
  they let go, and it's an ordinary landing.

## The world feeds it

| Stronger | Weaker |
| --- | --- |
| Long fights, and lots of the same foe | Ten foes with ten different weapons |
| Campfires, cactus, thorns, a good high ledge | A tidy room |
| Somebody to stand in front of | Being ignored: you shed in 10 seconds |
| Big single blows | Slow starving, drowning, the void |

## Fighting another player

- What you do to them with a growth is a third less.
- **A player who's put you down once** puts you down for the whole time the next time, if it's in the same 5 minutes, whatever skills
  you've got.
- Growths never guard you completely, except with the capstone, and that needs four parts of the same.

## Power combos

From Power Level 3, you and a friend whose power fits yours can strike as one: when a foe within 8 blocks of
you both glows gold, one of you presses **C** on it and the other presses **C** within 8 seconds. Each combo
costs you both 20 stamina and a minute's wait. Shift + C switches combos off and on. The rules every combo
shares are in [power-combos.md](volume-one/combos.md).

| Combo | With | What happens |
|---|---|---|
| **Ground Zero** | Induced Radioactivity | You charge in, seize the foe and hold on while the radioactive player throws a core of heat at you both. It goes off: the foe takes the blast and the sickness, and foes in the ring take some. You burn in it, your heart stops, then starts again, and you get up mended; the blast itself never harms you. |

## Awakening

Two and a half seconds of wounds shutting, one after another, and then they're all shut. You're whole, whatever was wrong with you is gone,
and it reaches everyone friendly within eight blocks. See [power-intros.md](power-intros.md).
