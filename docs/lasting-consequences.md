# Lasting consequences: a world that remembers

What happens in the world stays happened. Villages remember who stood by them and who didn't come; their mayors thank
them face to face, they raise golden statues of their heroes, greet them by name and trade with them cheaply; a village
that falls stays a ruin. The ground
remembers too: a meteor's crater, a wildfire's burn and a tornado's track heal over the following days, into landmarks
rather than back to nothing. A village hit by a great meteor rebuilds what it lost.

Code: `village/VillageMemory` (what each village remembers, its name, gratitude, ruins), `village/Mayors` (the mayor and
their thanks), `village/Statues` and `village/HeroStatue` (golden statues), `village/Scars` (ground that heals),
`village/Rebuild` (putting back what a great meteor broke). Tests: `ConsequenceGameTests`, `MayorGameTests`.

## Every village has a name

The first time anything happens to a village (a call for help, an event, a hero), it is given a name, its own and
always the same: Ashford, Wilbrook, Thornstead. Its calls on 101.10 FM carry the name, and so do its statues' plaques.

## What a village remembers

Each village keeps a history: what happened, on which day, how it ended, how many of its people lived, and who was there.
These count:

| Event | Saved when | Fallen when |
| --- | --- | --- |
| A villager's meltdown | he is stopped, or everyone gets out | nobody of the village is left |
| A renegade's siege | the renegade dies with anyone left | the renegade takes everyone |
| An overload | they are calmed, or the storm breaks and everyone lives | nobody of the village is left |
| A great meteor | it is pushed clear or broken up, or lands with everyone out | nobody of the village is left |
| A raid | the raid is won (one raid a day is remembered) | the raid is lost with nobody left |
| The Company taking someone | the prisoner is freed | (never: the convoy getting away leaves it hit) |

Anything else is **hit**: it came through, but not whole.

**Who it thanks:** the one who ended it (stopped the meltdown, killed the renegade, calmed the overload, pushed or broke
the meteor, killed the most raiders, freed the prisoner) most, and everyone else who was there (within 160 blocks) too.
Besides what follows, every trouble pays the same Mastery and Hero of the Village by how it ended, and its distress flare
ends all clear, amber or in ash ([How a call ends](emergency-band.md#how-a-call-ends)).

## Gratitude

- **Better trades.** The village's people think well of you, as they do of someone who cured a zombie villager: the one who
  ended it gets a lasting discount, and everyone who was there a smaller one that spreads as villagers gossip.
- **They know you.** Walking through a village that you saved, its people greet you by name now and then: "It's Alex!",
  "Ashford won't forget the wildfire, Alex.", "Thank you, Alex."
- **The mayor's thanks.** See [The mayor](#the-mayor) below.
- **A golden statue.** End two troubles for the same village and it casts you in gold: your own body, skin and all, half
  again as tall as life, holding your power's signature gesture (a Pyrokinetic raising fire, a Telepath pulling strings),
  on a deepslate plinth with a gold heart, facing the bell. The plaque on its front names you, the village and how often
  you saved it; its two side panels list your latest saves and their days, newest first, and every later save is added.
  One statue for each hero in each village. The mayor unveils it when you come to be thanked (a white cloth lifts off it
  to the bell's ring); if you don't come within the three days, the town puts it up anyway.
- **A fifth off.** While your statue stands, every trader in that village takes a fifth off your first price (at least
  one emerald), on top of everything above. The first time, chat tells you why.

A statue goes up on flat, open ground 6 to 12 blocks from the bell (closer in a cramped village), never on a path, a field or anything a player built;
if there's no room yet it waits and goes up when there is. If the village falls, its statues fall with it.

**Worlds from before 1.4** had a memorial stone for each save and a carved head for a two-time hero. When such a village
is next loaded the stones and heads come down, and each hero who had a head gets a statue in their place. A stone for
the lost stays.

## The mayor

Every village has a mayor: one of its own people, chosen for their experience (never a jobless one if there's another),
given a name if they have none, wearing a crimson sash with a gold medal. If the mayor dies, the next takes up the sash
and anyone nearby hears that the village mourns them. One missing a whole day while the village is loaded (time it isn't
loaded doesn't count) has left, and the next takes the sash; only one villager ever wears it. The mayor never moves to
another town.

When a trouble ends with the village saved:

1. One of its people tells everyone who was there to see the mayor (a speech bubble, and their words in the dialogue
   box). The mayor
   glows, by the bell, for **three days**.
2. Walk right up to the mayor (within two blocks) and the dialogue box opens. They thank you by name for what you did.
3. If it was your second save, the mayor shows you your statue as it is unveiled (or later saves: the plaque's new line).
4. You pick a gift:

| Who | Choices |
| --- | --- |
| Whoever ended it | **A purse** (24 emeralds) · **the smith's finest** (an enchanted diamond sword, pickaxe or axe named for the town) · **the surveyor's map** to the nearest ruin of the old towns, and 8 emeralds (20 if no ruin is near) · **nothing** |
| Everyone else who was there | **8 emeralds** · **a hot supper** (6 cooked beef, 2 golden carrots) · **the cleric's tonics** (healing and regeneration) · **nothing** |

Turning the gift down is remembered: the village thinks better of you for it (standing, and its people's good word).
Walk away without picking and the mayor waits for you to step away and come back. Each trouble's thanks are given once.

## A village that falls

- **It stays fallen.** Its doors are torn off, its windows broken, its beds and torches gone and its fires out, holes in
  its walls and roofs, moss on its stone and cobwebs in its corners (only where `mobGriefing` allows). Its bell still
  hangs.
- **A stone for the lost** stands by its bell: its name, the day it fell, and what took it.
- **It is remembered.** The first time you come near it again, you are told what it was: "This was Ashford. It fell to a
  renegade on day 12."

## Ground that heals

| Scar | Left by | How it heals |
| --- | --- | --- |
| A crater | a meteor | The magma cools to blackstone on the first day; over the next few the scorched floor turns to coarse dirt and then soil, grass creeps back in and, by the fifth day, wildflowers grow in the bowl. The rubble round its rim grows moss. The meteorite stays: it's a landmark (and yours to mine). |
| A burn | a wildfire | Grass grows back over the scorched dirt on its own; from the second day, the burn blooms, thicker with flowers than the land round it. |
| A track | a supercell | Where the funnel went, the grass and flowers are torn up. They come back over three days. |

Healing goes on only while the place is loaded, and catches up when it is: a crater left alone for a week is healed when
you return. Days are calendar days, so nights slept through count, and a rebuild that starts "the next morning" starts
when you wake.

## Rebuilding

A great meteor that lands on a village that survives it breaks what stood there. From the next morning, the village
**rebuilds**: its people walk to the site during the day, and over two days what stood there goes back up from the
ground, as it was, and the rubble round the crater's rim is cleared away. The crater's own scorched floor and rubble are
built over; anything else (anything players built there in the meantime) is kept. Mine the meteorite before the ground
closes over it.

A meltdown's crater is too big to rebuild: it is there for good.

A village also grows or declines with how it is treated: saved, guarded and helped, it needs less from players for the projects
on its notice board, builds and takes in newcomers; hit and left alone, it wears and loses people ([Villages that grow](village-growth.md)).

## Admin

- `/heroesevolved village memory` describes the nearest village: its name, its history, who it thanks.
- `/heroesevolved village forget` makes the nearest village forget everything (its statues come down with it).
- `/heroesevolved village mayor` shows the nearest village's mayor, open thanks and statues; `mayor appoint` chooses a
  new mayor, `mayor thanks` (or `mayor thanks statue`) opens thanks for you as if you had just saved it, `mayor statue`
  raises your statue now, `mayor convert` turns old memorials into statues, `mayor close` closes open thanks (statues
  stay) and `mayor clear` closes them and takes the statues down.
- The admin console's **Mayors and statues** row does the same for the selected player's village.
