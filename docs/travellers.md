# Travellers on the road

The roads between villages aren't empty. Now and then, near players, someone is travelling from one village to another,
and what they want from you depends on who they are.

**They are off in the new world** until an admin [switches them on](admin-menu.md#switching-events-on-and-off). (Volume One's fugitives,
and the agents after the refugees, went with [the Company](volume-one/company-notices.md).)

Code: `travel/Travellers` (who sets out, where, and when), `travel/Party` (a group on the road). Tests: `TravellerGameTests`.

## When they come

About every ten minutes (`villages.travellerMinutes`), each group of players (players within 256 blocks of one another,
as for village incidents) has a 40% chance (`villages.travellerChance`) of meeting a party on the road: it appears 40 to
70 blocks away, out of sight, heading for a village within 256 blocks. Only where there is a village to head for. The
first time you come within 24 blocks, you hear who they are: "Ines the Pedlar is on the road with a pack of wares,
heading for Ashford."

| Who | How often | |
| --- | --- | --- |
| A pedlar | 27% | trades what villagers don't |
| A travelling healer | 20% | mends anyone hurt they pass |
| A caravan | 19% | may be ambushed; protect it for a reward |
| A wanderer | 23% | alone with all they own; talks, and may settle |
| Refugees | 11% | a family with nowhere to live; walk them in |

They walk the road to their village at a walking pace. Once there, a pedlar and a healer stay about half a day, then go
on their way; a caravan unloads and leaves; refugees settle. A wanderer makes for a town that needs people if one is
within 256 blocks, and moves in there.

Travellers only travel where players are. A party that nobody is within 160 blocks of for two minutes reaches its village
unseen (it is gone). A party isn't saved: one on the road when the server stops is gone when the world loads.
If any member's chunk unloads, the journey ends quietly, without a delivery reward or lost cargo.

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
Their healing stops while their gift is dampened, including inside an Ability Dampener's field.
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

A family (two or three villagers, one with a gift) whose home is gone, on the road with what they could carry. Walk them in. If
they reach their village (within 24 blocks of its bell), they settle there: they belong to it now, and the one with a gift
becomes its guardian. The village remembers "the family off the road" (saved if all of them made it, hit if not) and thanks
whoever brought them by the one rule ([How a call ends](emergency-band.md#how-a-call-ends)).

## A wanderer

Someone alone on the road with everything they own on their back: "Hale, a wanderer, is walking the road toward
Wilbrook with everything they own on their back. They wave you over to talk." With Minecraft Comes Alive they are one of
its people.

**Use them** (sneak and use carries them instead) and they stop and talk, face to face in a dialogue box. Ask as much as
you like; each answer comes back to the question "Anything else?":

| You ask | They say |
| --- | --- |
| Tell me about the old days. | A story of the time before, as people tell it now: the glass cities and the flash over Odessa, sleepers under the hills, a painter who drew what hadn't happened yet, towers still calling on the radio, a lighthouse with no sea. |
| Seen anything strange in the sky? | When the sun next goes dark ("in 4 days, if my count's right"; today; tomorrow; or "you're standing under it"), that the moon thins to nothing first, that at its darkest nobody's gift works, and that some folk wake up different in the dark. |
| Any news from the road? | The freshest things the villages are saying near them, each with the coordinates of where it happened, and the towns that need people: where they are, how many live there and how many beds are spare. |
| Where are you headed? | Their town, which way, its coordinates, how many live there, and whether they mean to stay. |
| Come with me. I know a town with room. | (When there's a town near you.) They follow you. |
| Safe travels. | Goodbye. |

**Bound for a town with room** (a fallen or empty town, or one with free beds and fewer than seven people) they move in
when they get there. Anywhere else they stay half a day and go on.

**Asked along**, they follow you (walking, a few steps behind) into the next remembered town you walk them within 32
blocks of, and move in at once; you are thanked as for anyone you bring ([How many live there](village-growth.md#how-many-live-there)).
Get more than 48 blocks ahead of them and they go on alone to the town you had in mind (the one with room nearest you
when you asked), off the road, and arrive when it is next loaded. One heading for a town with room who walks out of
everyone's sight gets there the same way.

## Admin

- `/heroesevolved travel pedlar|healer|caravan|refugees|wanderer` sends that party onto the road near you.
- `/heroesevolved travel clear` sends every party on its way.
- The admin console's **Travellers on the road** row starts each kind near the selected player, shows every party out
  and cancels them all.
