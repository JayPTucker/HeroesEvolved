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

Levels unlock the core kit. **Skill points** buy the 18-node trees: 3 at awakening, then **one every
level** (5 at Level 3, 17 at 15, 21 at 19) and two for Evolving (23). Up to 2 more come from
**training** (your first new reaction), up to 3 from **story notes** (below) and up to 4 from **bosses** (below):
32 at most, still short of any whole tree (33 to 36), so no build has everything. One capstone per build (two once
Evolved), and **RESPEC** still refunds everything.

### What Levels 15 to 20 open

| Level | Opens |
| --- | --- |
| 15 | your fifth core ability; your class's **Super** (Super Level I) |
| 16 | a skill point; Super Level II (with 3 casts of it) |
| 17 | a skill point; Super Level III (with 8 casts) |
| 18 | the **capstones** (the last skill of each branch); a skill point; Super Level IV (with 15 casts) |
| 19 | a skill point |
| 20 (Evolved) | two more skill points, a **second capstone**, Super Level V (with 25 casts) |

**The new world's powers climb to Level 30.** [Aurora](aurora.md), [Sunborn](sunborn.md),
[Worldwalking](worldwalking.md), [Redshift](redshift.md), [Heavyweight](heavyweight.md), [Shade](shade.md),
[Overgrowth](overgrowth.md), [Entropy](entropy.md), [Duplication](duplication.md) and [Mirage](mirage.md) keep going after Evolving:
a skill point a level (33 in all), a fourth branch from Level 20, the **Ascendant** stage from 25 and a **third capstone**
at 30. The older powers stop at 20.

Before version 1.2 the trees stopped at 15 (capstones opened there) and the Super opened at 6. A capstone you had
already learned stays learned; a Super below Level 15 waits for 15, and its meter and class are kept.

Since December 2026 every level gives a skill point (it was 2 every three levels, so two levels in three gave
none), and bosses give them too. Before that, points had been cut (from 3, then 4 every three levels for 28, with up
to 6 from training and 8 from notes, enough to buy a whole tree). Skills you had already learned stay learned; if they
cost more than you now earn, you earn no new points until your level catches up.

### How much Mastery a level needs

| Power Level | Total Mastery |
| --- | --- |
| 3 (tier 2) | 3,000 |
| 6 (tier 3) | 11,000 |
| 10 (tier 4) | 24,000 |
| 15 (tier 5) | 42,000 |
| 16 to 19 | 5,400 more each (63,600 at 19) |
| 20 | 69,000, and the Evolved trial |
| 21 to 30 (the new world's powers) | 5,400 more each (96,000 at 25, 123,000 at 30) |

Levels between those climb evenly. The early levels come about as fast as before; the later ones take much longer
(each stage past the first costs 5,000 more than the one before it). Players were still levelling far too fast after
the curve was tripled (Level 15 was 8,000, then 20,000, then 24,000), so in December 2026 the top was pulled out further
again, and a day's everyday Mastery now counts in full only up to a limit (below). Nobody loses a level when the curve
changes: saved Mastery moves to the same level and the same share of the way to the next. Server owners can set the
curve in the common config (`masteryNeededForTierTwo`, `masteryMoreEachTier`).

### A day's Mastery

Each day (the server's own calendar day), the first **2,000** Mastery a player earns from **everyday play** counts in
full: active time, exploring, ordinary kills, rescues and power practice. Past that, everyday Mastery counts **half**
until the next day. One grey line in chat says when you reach it, and the Mastery bar in the hero menu turns slate blue
and reads "(tired until tomorrow)".

**Volume Two's story teaches too**, once each and 3,000 in all over its first chapter. Its Mastery is kept for whoever has no
power yet, and paid when the new one wakes.

**Milestones always count in full**: bosses, ending a village's trouble, meteors, story notes and other world events.
So a long session still grows you, but a marathon can't race far ahead of friends who play an evening at a time.

Server owners set both in the common config (section `progression`): `fullMasteryEachDay` (2,000; 0 means no daily
limit) and `percentPastDailyMastery` (50; 0 makes everyday Mastery stop for the day, 100 means it never slows).
Operators can give someone a fresh day from the admin menu (Player → Level → **Fresh day**), which also shows how much of
today still counts in full.

### Too fast

Once in a player's life, after their Power Level first passes **6**, Sylar comes for them at home, alone, dressed
as a Company agent, and takes them back down to 6 ([Sylar](sylar.md#too-fast)). What they learned stays learned and their points stay theirs (points follow the
highest Level ever reached): the abilities and skills above Level 6 wait behind their padlocks until they climb back,
and the climb back never pays the same points twice.

### What "Level N" means in older docs

The power guides were written when there were five levels. Their "Level 1" to "Level 5" are now
**tiers**, which start at Power Level **1, 3, 6, 10 and 15**. Damage formulas that say "level" still
use the tier, so a formula's numbers at old "Level 5" are what you get from Power Level 15 on.

### Existing worlds

Nothing needs to be done. Each time levels slowed down (December 2026), every player's saved Mastery was moved to the
same level and the same share of the way to the next on the new curve, so nobody lost a level, an ability or a skill
point to the change; the next level simply takes longer. (A copied set of an empath's moves the same way, on its own
half curve.) Players already past Level 6 will meet Sylar once, as above. Saves from the five-level days come forward the same way: each tier starts at the
level that needs that tier's Mastery, so an old Level 5 player loads in at **Level 15** with every ability,
every skill they bought, and their key setup. They get the larger point total (21 instead of 11) to
spend on top.

## Mastery

Mastery combines active playtime, exploration and real encounters. Existing Mastery and levels are kept when a world
updates. Everything in this table but boss defeats, story notes and village troubles is **everyday** Mastery: past a day's limit it
counts half ([A day's Mastery](#a-days-mastery)).

| Source | Default reward and limit |
| --- | --- |
| Active playtime | 12 Mastery per active minute. Moving, fighting, building and interacting count; standing still and casting into empty air do not keep the clock active. Movement and building only count when you also turn your view, so being carried round a water loop or a minecart track, or an autoclicker at a cobblestone generator, earns nothing. Offline time gives nothing. |
| Exploration | 30 Mastery for a new 128-block region, at most one every three active minutes (so flying or sailing in a straight line for hours is no faster than playing). Returning to the same region gives nothing. Each dimension has its own regions. |
| Enemy defeats | 3 Mastery per 10 maximum health, with 50% more after recent power use. For each mob type in a 256-block region, the first six kills pay fully, the next six pay half, then kills and hit practice there give nothing. These limits survive death and relogging. |
| Boss defeats | At least 120 Mastery before the recent-power bonus, or four times the toughness reward if higher. Gifted bosses also include their rarity reward. The local encounter limit still applies. |
| Power practice | Hits and stamina spent share a budget of 6 Mastery per active minute. Hits earn one per two fresh damage; healing a captive cannot create fresh damage. Stamina earns half a point per point actually spent. |
| Rescues and story | Genuine rescues reward Mastery; each first-read story note gives 40. |
| Village troubles | Ending a village's trouble (a meltdown, a renegade, an overload, a great meteor, a raid, the Company's convoy) pays 120 Mastery to whoever ended it and 60 to everyone else there when the village is saved, half when it was hit, nothing when it fell ([How a call ends](emergency-band.md#how-a-call-ends)). A village remembers one raid a day, so raid farms earn it once. |

Spawner and trial-spawner mobs, spawn eggs, command summons, bred mobs, reinforcements and friendly summons give no combat Mastery. Ordinary mob farms cannot level you indefinitely: their encounter allowance runs out and waiting or relogging does not reset it. Explore and take on new encounters to keep progressing.

Held powers use the practice budget for the stamina they actually spend. Surge discounts reduce that reward too, and unlimited energy earns none. Active playtime replenishes practice and exploration allowances; spending stamina alone does not.

## Monsters keep pace

As players level up, the monsters they meet get tougher. A hostile mob that appears near players with awakened powers
gets more health and hits harder, by the **average Power Level of the players within 128 blocks** of where it appears.
A player without an awakened power counts as Level 0, so:

| Who is near | The monsters face | Health | Damage |
| --- | --- | --- | --- |
| A Level 10 alone | Level 10 | ×1.5 | ×1.25 |
| A Level 10 and a Level 5 | Level 7.5 | ×1.375 | ×1.19 |
| A Level 10 and a friend with no power | Level 5 | ×1.25 | ×1.125 |
| A Level 20 alone | Level 20 (the most) | ×2 | ×1.5 |
| Nobody with a power | none | ×1 | ×1 |

Each Power Level adds 5% health and 2.5% damage; Level 20 is the top, so a Level 20 zombie has 40 health, not a wall.
If nobody is within 128 blocks (a structure's mobs, made as the land generates), the nearest player within 512 blocks
counts alone. Creative and spectating players don't count.

- **Fixed when it appears.** The level is worked out once, when the mob first appears, and saved on it. Walking away
  and back, or a weaker friend arriving later, changes nothing for a mob already out.
- **What scales.** Hostile mobs that appear naturally, with the land, in a structure, in a patrol, from a spawner or
  trial spawner, as reinforcements or jockeys, and a raid's raiders (gifted ones included). Also the Company's agents
  on their operations (investigators, door knocks, pursuits, convoys, camps, salvage, raids) and the renegades who
  ambush a caravan, by the players near where they are sent.
- **Summons fight at their summoner's level.** An evoker's vexes and a gifted mob's followers are exactly as tough as
  whoever summoned them.
- **Bosses scale their own way.** The Wither, the Living Seal, Sylar (in the duel, his Collection and the End), renegades,
  the people the Company has taken and great meteors are sized to who fights them: each fighter counts by their power and
  Power Level, and a friend with no power counts for half (see [Bosses come back harder](#bosses-come-back-harder) for
  re-fights). Their minions come in greater numbers for bigger parties instead of growing tougher.
- **What never scales.** The Warden and other mods' bosses (they keep their own numbers), story scenes (the Last Day, the
  past), anything inside the mod's own places (the Collection, the Ossuary, the Asylum), the dark's things at an Eclipse
  (powers are silenced then), the Company's drones (they watch, they don't fight), and mobs from spawn eggs, commands,
  breeding or conversion. Animals, villagers and pets never scale.
- **Blasts don't grow.** A creeper's blast is already deadly, so it isn't scaled; a tougher creeper just takes longer
  to bring down. Its blows, arrows, fireballs and fangs are.
- **Mastery doesn't grow.** A tougher mob gives the Mastery its kind always gives, so the climb to Level 20 stays as
  long as it is. A power waking in the middle of a fight still cuts down a toughened ordinary mob.
- **Mob farms.** A farm that drops mobs to one heart before you finish them leaves high-level mobs with more left: lengthen
  the drop, or ask the server to lower the strength.

With Jade, looking at a toughened mob shows **Keeps pace with Level N** and what that gave it. *Activating Evolution* →
Growing stronger explains it in game.

**Server settings** (`heroesevolved-common.toml`, section `mobs`): `levelScaling` (true) switches it on or off, and
`levelScalingStrength` (1.0, from 0 to 2) multiplies the per-level bonus (2: three times the health and twice the damage
at Level 20). Changes reach mobs that appear afterwards. Operators can change both in the admin menu (Server →
**Mob scaling**, which also says what a monster near the selected player would get) or with
`/heroesevolved mobscaling [on|off|strength <0-2>|defaults|near <player>|look]` (`look` tells you what the mob you are
looking at was given). Packs can leave a type alone with the entity tag `#heroesevolved:no_level_scaling`.

## Stamina

The stamina bar grows with Power Level: 100 at Level 1 and 4 more each level (136 at Level 10, 176 at Level 20). Leveling is a permanent way for every power to gain maximum stamina (charged Eclipse armour adds up to a quarter more while you wear it: [protective-suits.md](protective-suits.md); Hiro's sword adds 100 while the owner of Space-Time holds it: [relics.md](relics.md)), and every move
costs 4% less for each level since it unlocked, up to 30% off. It recovers 3 a
second at Level 1, a little faster each level, and twice as fast out of combat; a move pauses recovery for 1.5 s.
Costs, cooldowns and unlock levels for every power are in [Stamina and balance](stamina-balance.md).
Overexertion spends the last fraction of stamina too; spending less than one point still starts the recovery pause.

## Ability ranks

Each ability ranks up the more you use it successfully: Rank II after 25 uses (10% shorter
cooldown), Rank III after 75 (20% shorter cooldown and 10% less stamina). Ranks are counted per
power and survive death. Every move shows its rank as a small numeral badge, bronze **I**, silver **II** or gold
**III**: in the top-left corner of its key at the top left of the screen (with a thin line along the key's foot
filling toward the next rank), beside it in the Loadout list and on its key slot, and at the foot of a learned skill's
hex on Build. Hover the badge in the Loadout list, or read the card, for the uses still to go.

**Rank rewards (December 2026).** Many moves also earn an upgrade at Rank III: a bigger reach, more targets, a longer
hold. These used to be passives bought on the tree; each only made one move bigger, so now that move earns it by use,
and a new active took its place on the tree (every power but Empathic Mimicry has three, so fifteen moves in all: five
core abilities and ten on the tree). The move's card says what its reward is ("At Rank III, Held Volley: ...", then
"Rank III ✔" once it is yours), chat says when it comes, and points can't buy it. A reward for a skill's move counts only
while that skill is learned; a reward for a core ability needs nothing else. A save that had bought one of the old
passives gets its point back. An empath channelling a set earns its rewards with the uses that set's moves have, as
the power's own or as Mimicry's, whichever is more. Each power's page lists its rewards beside its tree.

## Evolved trials

Level 20 needs the Mastery **and** a feat:

| Power | Trial |
| --- | --- |
| Aurora | Turn 40 hostile projectiles aside with your field |
| Duplication | Hit 60 foes with two or more of yourselves at once |
| Electrokinesis | Unleash 25 Overcharged powers |
| Entropy | Break 60 things you have made old: what foes hold, wear or stand on |
| Geokinesis | Move 2,000 blocks of earth ([what counts](geokinesis.md)) |
| Hydrokinesis | Hit 60 enemies with your water on its way home |
| Induced Radioactivity | Cancel your own Nuclear Detonation 3 times at Critical Core |
| Matter Assembly | Strike enemies 40 times with assembled Shards (hits from Round Trip and Felled Span count too) |
| Power Absorption | Draw 15 powers out of people and creatures |
| Power Amplification | Supercharge allies 60 times |
| Quake | Land 40 quake hits while at 80 Strain or more |
| Regeneration | Get back up 5 times after being put down |
| Redshift | Beat 40 foes, shots and falls with your late light |
| Shade | Touch 40 foes who never saw you |
| Shapeshifting | Spend 30 minutes in disguise among your shape's own kind |
| Sonic Resonance | Catch 40 enemies in the burst of a Resonant Note |
| Space-Time Manipulation | Undo your own death with Rewrite the Moment |
| Sunborn | Hit 40 enemies with light bent by a prism, a seam or a glance off something |
| Superspeed | Run 20 km (20,000 blocks) with Accelerate |
| Vibe | Catch 40 hostile projectiles in a Breach Guard |
| Worldwalking | Send 40 things through your seams: shots, foes, friends or yourself |
| Heavyweight | Catch 40 things with Got It: a blow, a shot, a body or a boulder |
| Overgrowth | Pick 40 of your plants once they are in blossom |
| Cryokinesis, Empathic Mimicry, Flight, Invisibility, Pyrokinesis, Telekinesis, Telepathy | Defeat 60 enemies, each within three seconds of using your power |

Trial progress counts from awakening, in either order: finish the trial early and you Evolve the
moment you reach the Mastery. Your progress is in *Activating Evolution*, Field Notes, under Growing stronger.

**Defeats** count by the same rules as combat Mastery above: hostile mobs only, none from spawners or spawn eggs, and only
the first twelve of each mob type in a 256-block region, whether or not you used a power on them. The last blow can be any
weapon.

**An empath** has their own trial, the 60 defeats, whatever set they are channelling. Any copied move counts as using
their power, switching sets keeps the count, and nothing they do counts toward the copied power's own trial.

## Story notes

The logs, letters and notes hidden in the world's structures (the bunker, the Bennet house, Isaac's
studio, the ruins) count the first time you pick one up or read it on a lectern: a skill point (up
to 3) and 40 Mastery. A book you signed yourself never counts.

## Bosses

The **first time you defeat each kind of boss** you get a skill point, up to **4** in all, and chat names the boss.
Everyone who hurt it during the fight shares the victory, not only whoever struck last. What counts:

- **Any mod's bosses**: everything tagged as a boss (`#c:bosses`): the Ender Dragon, the Wither, Sylar and Containment
  Failure here, and the bosses of L_Ender's Cataclysm, Twilight Forest, the Aether, Iron's Spells 'n Spellbooks, Ars
  Nouveau, the Undergarden and any other mod that tags its own. The Warden counts too, and Mowzie's Mobs' and
  Bosses'Rise's big bosses, which aren't tagged.
- **Apotheosis** bosses only at its very top tier: a **Mythic** invader (or Ancient, where a pack adds it) counts once;
  common to Epic ones, and its elites, don't.
- **Gifted mobs** the same way: a **Mythic** gifted mob counts once.
- **Never**: the same kind twice, a boss from a spawn egg, dispenser or command, or the boss-tagged things that are no
  boss of their own (a great meteor, a Seal Knot, a Hunger Heart).

Server owners and packs can add a type with the entity tag `#heroesevolved:skill_point_bosses`, or leave one out with
`#heroesevolved:no_skill_point`. The admin console's skill tree panel shows the points each player has from bosses.

### Bosses come back harder

Each time you beat one of this mod's bosses, the next fight with it is harder, the way a second playthrough is:

| Boss | A win counts when |
| --- | --- |
| The Wither (Containment Failure) | it dies in the Ossuary, for everyone in the fight |
| The End (the Living Seal and Sylar's Inheritance) | the rupture begins, for everyone in the fight |
| Sylar in his Collection | he is beaten, for everyone in the hall |
| Renegades (all of them together) | one is brought back or stopped, for everyone fighting it and whoever ended it |

- **Each win adds a fifth to its health and a tenth to its blows,** up to five wins: twice the health and half again the
  blows. This comes on top of the usual scaling by how many fight and how strong they are.
- **In a group, whoever has beaten it most sets the fight.** A newcomer fighting beside a veteran meets the harder one.
- **Its warnings keep their length and its locks take the same powers,** so a rematch is harder, never unreadable.
- **A fight you lose counts for nothing:** try again and it is as it was.
- After each win, a line in chat says what the next fight will be. The admin console's **Boss rematches** row shows
  each player's wins and can add one or forget them all.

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
key, so the keys you bind are your whole kit. Shift still works as usual for overexerting, and a held power past an empty bar over-exerts on its own
([Over-exertion](stamina-balance.md#over-exertion)). Overexertion fades in as a pulsing red edge to your view that
closes in the lower your health is. Other people can see a small nosebleed that follows your face and fades away as
you recover.

The top-left HUD shows the icon and current control for each bound ability. Locked abilities are
dimmed, cooldowns count down over the icon, and an active marker appears on abilities such as
Free Flight, Octopus Form and Freeze. The controls use the current power's stamina color,
and power meters sit below the icons. From Level 15, when your Super opens, a small square eclipse follows
the keys: your Super meter, with the Super key over it (see [Classes](classes.md#your-super)).
