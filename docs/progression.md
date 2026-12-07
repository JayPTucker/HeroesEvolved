# Power Levels and keys

The Guide, the book *Activating Evolution*, explains controls, skill assignments and progression in game, including
your current Evolved trial. Optional field notes introduce these rules as you play; see [Player guidance](player-guidance.md).

## Power Level 1 to 20

Your power grows from Level 1 to 20 in five stages, as it does in the show:

| Stage | Levels | Core abilities unlocked |
| --- | --- | --- |
| Manifesting | 1 to 4 | first ability at 1, second at 3 |
| Controlled | 5 to 9 | third at 6 |
| Practiced | 10 to 14 | fourth at 10 |
| Mastered | 15 to 19 | fifth at 15 |
| Evolved | 20 | needs the power's Evolved trial |

Levels unlock the core kit. **Skill points** buy the 18-node trees: 3 at awakening, then 2 every
three levels (4 at Level 3, 12 at 15, 15 at 19) and two for Evolving (17). Up to 2 more come from
**training** (your first new reaction) and up to 3 from **story notes** (below): 22 at most, about two
thirds of a tree, so every build leaves whole branches out. One capstone per build (two once Evolved), and **RESPEC**
still refunds everything.

### What Levels 15 to 20 open

| Level | Opens |
| --- | --- |
| 15 | your fifth core ability; your class's **Super** (Super Level I) |
| 16 | a skill point; Super Level II (with 3 casts of it) |
| 17 | Super Level III (with 8 casts) |
| 18 | the **capstones** (the last skill of each branch); a skill point; Super Level IV (with 15 casts) |
| 19 | a skill point |
| 20 (Evolved) | two more skill points, a **second capstone**, Super Level V (with 25 casts) |

Before version 1.2 the trees stopped at 15 (capstones opened there) and the Super opened at 6. A capstone you had
already learned stays learned; a Super below Level 15 waits for 15, and its meter and class are kept.

Since December 2026 points are scarcer (it was 3, then 4 every three levels for 28, with up to 6 from
training and 8 from notes, enough to buy a whole tree; then 25 at most, still too many). Skills you had already learned stay learned;
if they cost more than you now earn, you earn no new points until your level catches up.

### How much Mastery a level needs

| Power Level | Total Mastery |
| --- | --- |
| 3 (tier 2) | 2,000 |
| 6 (tier 3) | 6,000 |
| 10 (tier 4) | 12,000 |
| 15 (tier 5) | 20,000 |
| 16 to 19 | 2,400 more each (29,600 at 19) |
| 20 | 32,000, and the Evolved trial |

Levels between those climb evenly. Since December 2026 every level needs two and a half times the Mastery it did
(Level 15 was 8,000), because players levelled too fast and the climb should last; what each activity pays is
unchanged. Server owners can set the curve in the common config (`tierTwoMastery`, `tierMasteryIncrease`).

### What "Level N" means in older docs

The power guides were written when there were five levels. Their "Level 1" to "Level 5" are now
**tiers**, which start at Power Level **1, 3, 6, 10 and 15**. Damage formulas that say "level" still
use the tier, so a formula's numbers at old "Level 5" are what you get from Power Level 15 on.

### Existing worlds

Nothing needs to be done. When levels slowed down (December 2026), every player's saved Mastery was moved to the same
level and the same share of the way to the next on the new curve, so nobody lost a level, an ability or a skill point;
the next level simply takes longer. Saves from the five-level days come forward the same way: each tier starts at the
level that needs that tier's Mastery, so an old Level 5 player loads in at **Level 15** with every ability,
every skill they bought, and their key setup. They get the larger point total (21 instead of 11) to
spend on top.

## Mastery

Mastery combines active playtime, exploration and real encounters. Existing Mastery and levels are kept when a world updates.

| Source | Default reward and limit |
| --- | --- |
| Active playtime | 12 Mastery per active minute. Moving, fighting, building and interacting count; standing still and casting into empty air do not keep the clock active. Movement and building only count when you also turn your view, so being carried round a water loop or a minecart track, or an autoclicker at a cobblestone generator, earns nothing. Offline time gives nothing. |
| Exploration | 30 Mastery for a new 128-block region, at most one per active minute. Returning to the same region gives nothing. Each dimension has its own regions. |
| Enemy defeats | 3 Mastery per 10 maximum health, with 50% more after recent power use. For each mob type in a 256-block region, the first six kills pay fully, the next six pay half, then kills and hit practice there give nothing. These limits survive death and relogging. |
| Boss defeats | At least 120 Mastery before the recent-power bonus, or four times the toughness reward if higher. Gifted bosses also include their rarity reward. The local encounter limit still applies. |
| Power practice | Hits and stamina spent share a budget of 6 Mastery per active minute. Hits earn one per two fresh damage; healing a captive cannot create fresh damage. Stamina earns half a point per point actually spent. |
| Rescues and story | Genuine rescues reward Mastery; each first-read story note gives 40. |
| Village troubles | Ending a village's trouble (a meltdown, a renegade, an overload, a great meteor, a raid, the Company's convoy) pays 120 Mastery to whoever ended it and 60 to everyone else there when the village is saved, half when it was hit, nothing when it fell ([How a call ends](emergency-band.md#how-a-call-ends)). A village remembers one raid a day, so raid farms earn it once. |

Spawner and trial-spawner mobs, spawn eggs, command summons, bred mobs, reinforcements and friendly summons give no combat Mastery. Ordinary mob farms cannot level you indefinitely: their encounter allowance runs out and waiting or relogging does not reset it. Explore and take on new encounters to keep progressing.

Held powers use the practice budget for the stamina they actually spend. Surge discounts reduce that reward too, and unlimited energy earns none. Active playtime replenishes practice and exploration allowances; spending stamina alone does not.

## Stamina

The stamina bar grows with Power Level: 100 at Level 1 and 4 more each level (136 at Level 10, 176 at Level 20). Leveling is a permanent way for every power to gain maximum stamina, and every move
costs 4% less for each level since it unlocked, up to 30% off. It recovers 3 a
second at Level 1, a little faster each level, and twice as fast out of combat; a move pauses recovery for 1.5 s.
Costs, cooldowns and unlock levels for every power are in [Stamina and balance](stamina-balance.md).
Overexertion spends the last fraction of stamina too; spending less than one point still starts the recovery pause.

## Ability ranks

Each ability ranks up the more you use it successfully: Rank II after 25 uses (10% shorter
cooldown), Rank III after 75 (20% shorter cooldown and 10% less stamina). Ranks are counted per
power and survive death. The Abilities card shows the rank and the uses toward the next.

## Evolved trials

Level 20 needs the Mastery **and** a feat:

| Power | Trial |
| --- | --- |
| Regeneration | Get back up 5 times after being put down |
| Radiation | Cancel your own Nuclear Detonation 3 times at Critical Core |
| Time Manipulation | Undo your own death with Rewrite the Moment |
| Electrokinesis | Unleash 25 Overcharged powers |
| Sonic Resonance | Catch 40 enemies in the burst of a Resonant Note |
| Superspeed | Run 20 km (20,000 blocks) with Accelerate |
| Every other power | Defeat 60 enemies within three seconds of using your power |

Trial progress counts from awakening, in either order: finish the trial early and you Evolve the
moment you reach the Mastery.

## Story notes

The logs, letters and notes hidden in the world's structures (the bunker, the Bennet house, Isaac's
studio, the ruins) count the first time you pick one up or read it on a lectern: a skill point (up
to 4) and 40 Mastery. A book you signed yourself never counts.

## Keys

Until you reach the Level a core ability unlocks at, the hero menu and the HUD show it only as a padlock with
**???** and "Unlocks at Power Level N": what it is stays a mystery until then, and it can't be put on a key
([skill-trees.md](skill-trees.md), "Locked is a mystery").

There are **eight ability keys**. Keys 1 to 5 start on G, H, Z, X and V with your five core
abilities; keys 6 to 8 start unbound (set them in Options > Controls under Heroes Evolved). Any
ability you can cast, core or learned, can go on any key, or on none.

On the **Loadout** page of the hero menu, everything you can cast is listed with a tag for what it is
for (Offense, Defense, Support or Utility) and the key it is on. Select an ability, then click one of
the eight key slots beside the list to put it there; click its slot again, or right-click a slot, to
empty it. Your class's Super (see [Classes](classes.md)) is the exception: it has its own **Super
key** (Y by default) and never goes on keys 1 to 8. An ability is on one key at most; moving it puts the key it left back to its default, or leaves it empty if that default
is already somewhere else. Flight's double-jump always toggles flight, whatever is on key 1.

A skill you learn goes on the **first empty key** at once (usually key 6), and chat says which; Loadout moves it.
With every key full it goes on none until you put it on one. There is no ability wheel: every move is cast from a
key, so the keys you bind are your whole kit. Shift still works as usual for overexerting. Overexertion fades in as
a soft, pulsing red edge to your view. Other people can see a small nosebleed that follows your face and fades away
as you recover.

The top-left HUD shows the icon and current control for each bound ability. Locked abilities are
dimmed, cooldowns count down over the icon, and an active marker appears on abilities such as
Free Flight, Octopus Form and Still World. The controls use the current power's stamina color,
and power meters sit below the icons. From Level 15, when your Super opens, a small square eclipse follows
the keys: your Super meter, with the Super key over it (see [Classes](classes.md#your-super)).
