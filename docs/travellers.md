# Travellers on the road

The roads between villages aren't empty. Now and then, near players, someone is travelling from one village to another,
and what they want from you depends on who they are.

Code: `travel/Travellers` (who sets out, where, and when), `travel/Party` (a group on the road), `company/Pursuit` (the
Company's hunt for refugees and fugitives), `travel/Fugitive`. Tests: `TravellerGameTests`, `FugitiveGameTests`.

## When they come

About every ten minutes (`villages.travellerMinutes`), each group of players (players within 256 blocks of one another,
as for village incidents) has a 40% chance (`villages.travellerChance`) of meeting a party on the road: it appears 40 to
70 blocks away, out of sight, heading for a village within 256 blocks. Only where there is a village to head for. The
first time you come within 24 blocks, you hear who they are: "Ines the Pedlar is on the road with a pack of wares,
heading for Ashford."

| Who | How often | |
| --- | --- | --- |
| A pedlar | 32% | trades what villagers don't |
| A travelling healer | 23% | mends anyone hurt they pass |
| A caravan | 22% | may be ambushed; protect it for a reward |
| Refugees | 13% | the Company is after them |
| A fugitive | 10% | alone, running from the Company; asks you what to do |

They walk the road to their village at a walking pace. Once there, a pedlar and a healer stay about half a day, then go
on their way; a caravan unloads and leaves; refugees settle.

Travellers only travel where players are. A party that nobody is within 160 blocks of for two minutes reaches its village
unseen (it is gone). A party isn't saved: one on the road when the server stops is gone when the world loads.
If any member's chunk unloads, the journey ends quietly, without a delivery reward or lost cargo. A refugee family's
pursuit ends with it, and its agents leave.

## The pedlar

A wandering merchant (a wandering trader, named for themselves) who trades things villagers don't:

| You give | You get |
| --- | --- |
| 8 emeralds | a Helixite shard |
| 6 emeralds | a walkie-talkie tuned to 101.10 FM |
| 10 emeralds | 6 taser cartridges (with TaCZ) |
| 12 emeralds | 4 Dampener rounds (with TaCZ) |
| a Helixite meteorite | 10 emeralds |
| 4 Helixite shards | 9 emeralds |

## The travelling healer

A villager whose gift is Regeneration, travelling to whoever needs them. Every few seconds they mend anyone hurt within
8 blocks (players, villagers, golems, animals: 3 health each, with the healer's light), on the road and wherever they
stop. They won't fight.
Their healing stops while their gift is dampened, including inside an Ability Dampener or a Suppressor's field.
They sell a vial of their blood for the [Formula](formula.md) for 8 emeralds (use an Empty Syringe on them), as a
village Healer does ([Gifted villagers](gifted-villagers.md#blood-for-the-formula)).

## The caravan

Two drovers and two pack llamas on leads, carrying goods between villages. If a player walks with it a while (within 32
blocks for 30 seconds), renegades may hit it (60%): a gifted renegade and two pillagers come at it from the road ahead,
going for the drovers and their llamas. An ambush only ever comes when someone is there to answer it.

- **Delivered**, with at least one drover alive: everyone within 32 blocks is paid (6 to 10 emeralds, and a share of the
  goods: bread, iron, leather), and the village it reaches thinks well of them.
- **An ambush beaten** is remembered by the village it was bound for like any trouble it was saved from: "the ambush on
  the road", saved if both drovers lived, hit if one fell. Whoever did the most to stop it (a gifted renegade counts
  double) is thanked by the one rule every village uses (Mastery, Hero of the Village, a memorial;
  [How a call ends](emergency-band.md#how-a-call-ends)), and the village's people think well of everyone who walked with it.
- **Lost**, every drover dead: its goods lie where it fell, and the radio talks about it.

## Refugees

A family (two or three villagers, one with a gift) running from the Company. When a player comes near they ask for help
("Please, they're right behind us!"), and soon after, two Company agents come up the road behind them.

- **Walk them in.** If they reach their village (within 24 blocks of its bell), they settle there: they belong to it now,
  and the one with a gift becomes its guardian. The village remembers "the family off the road" (saved if all of them
  made it, hit if some were taken) and thanks whoever brought them by the one rule
  ([How a call ends](emergency-band.md#how-a-call-ends)).
- **Stand between them and the agents.** The agents go for anyone within 10 blocks of the family, or anyone who hurts
  them. Put both down and the family goes on safely: fighting the Company gets you noticed (+8 attention).
- **If the agents reach them,** they take them, one at a time (each agent needs a few seconds between them). Anyone
  within 16 blocks when one is taken was caught with them: +10 Company attention, once a pursuit.
  Once the last refugee is taken, the agents leave with them. A taken refugee with a gift joins
  [the taken](company-notices.md#the-taken-come-back), and may come back with a raid.

## A fugitive

Someone alone on the road, running hard, their gift a week old. They head for a haven if there is one (a village that
has taken refugees in), or the nearest village. One of [Isaac's paintings](isaacs-paintings.md) may show one coming.

The first time you come within 24 blocks they call out ("You! Please, wait!"), run up to you and talk face to face: what
happened to them (each power has its own story: "the river froze under my feet", "every lamp in the house blew when I
lost my temper") and then **"They'll be here any second. What do I do?"** Two Company agents come up the road behind
them about thirteen seconds after you meet (four if you stand and fight). Get 40 blocks away before they reach you and they run on.

| You say | They | The agents |
| --- | --- | --- |
| **Hide here. I'll handle them.** | Lie down in the long grass 5 blocks off the road, out of sight | The lead agent stops at you and asks. **Nobody came this way:** they search ten seconds, find nothing, and go (+3 attention: you lied to them). **Tell them where to look:** they take them |
| **Stand and fight. I'm with you.** | Their gift wakes (Rare or better) and they fight beside you | Bring them down first; worn out at 40% health, they are taken. Put both agents down and they go on |
| **Keep running. Not my problem.** | Run on, faster than a walk | The lead agent asks which way they went: **the wrong way** (+3 attention) or **the right one** |

Walking away from the conversation counts as "keep running".

- **Brought safe to their village** they settle there as its guardian, the village remembers you saved them, and the
  band talks about it.
- **Handed over** (you told the agents where to look, or which way they went), the Company thinks better of you (-10
  attention), the lead agent hands you an envelope of 4 emeralds, and they are taken: held in a camp for a day
  ([Where the taken are held](company-notices.md#where-the-taken-are-held)), where anyone can still get them out.
- **Taken** by a fight lost, they join the taken the same way.
- Agents never go for a player who helped them; only whoever fights them.

## Admin

- `/heroesevolved travel pedlar|healer|caravan|refugees|fugitive` sends that party onto the road near you.
- `/heroesevolved travel clear` sends every party on its way and calls off their refugee pursuits.
- The admin console's **Travellers on the road** row starts each kind near the selected player, shows every party out
  (a fugitive's choice and whether they are pursued) and cancels them all.
