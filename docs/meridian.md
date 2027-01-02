# The Bureau of Meridian Survey

A dull government office in the new world that draws maps, as far as anyone in a town knows. In truth it has been watching
the sky since the night it tore, and the sun since the day it was struck, and it knows what is coming. Its relay stations stand between the towns, and
everything they hear goes to one place: **Noonday**.

Nobody else in the new world knows about the solar flare. Townspeople, the police and the radio only wonder about the
lights in the sky and the "meteors". That changes when a player finds the Bureau's readings.

## Relay stations

A tall orange and white mast with dishes on it, a light at the top, and a hut at its foot behind a wire fence. They stand
on high ground where there is some, a few hundred blocks from one to the next, so one is often in sight from the last. Nobody is in them. Some were left
tidy, with everything running; others were left in a hurry.

| What is there | Where |
| --- | --- |
| The operator's log of the sun, the Bureau's order to keep it secret, and a **map that leads to Noonday**. (A chest you open before the sun is struck has the map, and a log with nothing in it but starlings: there is nothing yet to keep secret) | The chest by the desk |
| Something an operator hid, with a hint about Noonday | Look down |
| Food and supplies | The barrel by the wall |
| A look at the land, and a barrel | Up the mast's ladder, on the deck |
| A **socket** for Forge Energy, with a gauge. It is for later ([the-director.md](the-director.md#the-masts)) | The foot of the mast |

## Noonday

A white building with a tower and a great tilted mirror on top. The mirror throws the sun down the tower and into a hall
far under the ground, where it lands on a table as big as a room, scar and all. About one of the Bureau's places in four is
a Noonday.

- **Guards** stand at the gate, in the lobby and down in the hall: slate coats, an orange band on the arm, a pistol on the
  hip. Come within 16 blocks where one can see you and you get **one warning**, four seconds long. Still be there after
  it, or hurt one of them, and every guard within 64 blocks comes for you.
- **They give up** once nobody has seen you for 15 seconds, and forget you after two minutes. They see a sneaking or
  invisible player only from close by. Those you beat don't come back.
- **The front door isn't the only way in.** Someone in a relay station knew that.
- **The readings** are in the chest at the head of the sun table, in the hall. Other papers and supplies are in the
  Director's office, the store of things found in the craters, the guards' ready room, the tower and up by the mirror.

### While the story is going on

- **You can't get near it without your team.** An amber wall of force stands 24 blocks from its fence, and only Aurora and Sunborn
  together can tear it down ([force-field.md](force-field.md#the-walls-in-the-story)). Once the chapter is over, anybody may go in.
- **Its Director comes out to stop you** as you come through the gate ([the-director.md](the-director.md)). The way down stays shut until he is beaten.
- **The way down to the hall is shut** by a sheet of iron across the foot of its stair. A pass one of
  the men you free from the ship has slides it away. If the pass is lost, any power used at the lock does it too.
- **The top of its tower is new:** a room round the reactor, wider than the tower, with a balcony before its one door. Nobody's
  power works in that light. There is nothing on the outside to shut its door with.

Who the Director is, nobody has written down. You'll meet him ([the-director.md](the-director.md)).

## The countdown

**In a world with the story of [Volume Two](volume-two-chapter-one.md) you find the date together,** in Noonday's locked room, near the
end of Chapter One. The countdown starts there, for everyone who fell with you, wherever they are. Readings somebody gets hold of before that start nothing: the towns
hear that a flare is coming, and nobody can put a day to it.

**In that world it stops with one day left, and waits there for you.** From there it only moves when the story of [Chapter Two](volume-two-chapter-two.md#the-flare-gets-closer) does: 18 hours are left once
Guynorman has come to town, 12 after the lighthouse, 6 after the third mast. You are told each time, and in between the clock stands still, so you can stay away for as long as you like.

Anywhere else (a world whose new world was made before the story, or one with the story switched off), opening the chest with
**The Noonday Readings** starts the solar flare's countdown, for real:

| | |
| --- | --- |
| **How long** | Two and a half weeks of **real time** (seventeen days and a half). It runs while you're away and while the server is off |
| **Who sees it** | Whoever found the readings and everyone on their [team](teams.md), those who join later too. Anyone else sees it once they find readings of their own, in any Noonday |
| **How many** | One clock for the whole world. Finding the readings again never restarts it: they tell you how long is left. Once the flare has been turned they announce nothing |
| **What it looks like** | A small sun and the time left, at the top of the screen. It is large for the first moments, and again through its last day |
| **The panel on the right** | Opened out, it says what is known |
| **The towns** | From that moment everyone knows. Townspeople answer "Have you seen anything weird happening around here?" with the flare, and the radio talks about it |

## The signs, and the flare

The sky is wrong from [the day the sun is struck](the-new-world.md#the-day-the-sun-is-struck), on Lily's tour, long before anybody finds the readings. (Until then there is nothing the matter with it, and nobody says there is.)

| | |
| --- | --- |
| **By night** | Auroras, where there were never any |
| **By day** | The sun hangs struck, a corner of it blown out and the wave of light spreading from it. Cracks spread from the hole across its whole face as the countdown runs |
| **The radio** | The news says the sets crackle at noon, and calls it harmless. The radio you carry stays quiet: it only crackles when somebody calls you |
| **Anything electric** | Machines that run on power, Create's gears, redstone and lamps falter now and then: a flicker, a dip, or a few seconds of nothing. They wake up as they were, and nothing is drained or broken. The nearer the flare, the more often |

If the countdown runs out, the flare **hits**: the sun swells, the open burns by day, and the land dries, scorches and boils
over the days after it ([solar-flare.md](solar-flare.md) says what the heat does; it is the same flare). Shade, water,
night and a roof keep it off. It is not the end: it can still be turned.

**How to stop it**, whom to ask, and who will try to stop you: [the-director.md](the-director.md).

## For server owners

- `/locate structure heroesevolved:relay_station` and `/locate structure heroesevolved:noonday` find the nearest.
- `/heroesevolved meridian goto relay|noonday` takes you near one. `countdown found [player]` does what finding the
  readings does, `countdown in <hours>` moves the day, `countdown clear` stops it and forgets who knew, and `standdown`
  calls the guards off. All are in the admin menu too, in "Relay stations and Noonday" and "The flare's clock" (lines 9 and 13 of the new world's Story), with **Start the
  countdown** for a world whose story hasn't got that far. Moving the story back to before the locked room takes back the countdown it started.
- `countdown in <hours>` with less than a day, and the menu's **Hits in a day** and **Hits in a minute**, let the flare land even in a world whose countdown would stop at its
  last day.
- Whoever still carries the readings starts a cleared countdown again.
- The new world's config file can leave them out (`excludedStructures`: `"heroesevolved:outposts"`).
