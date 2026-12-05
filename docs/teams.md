# Teams and allies

Make another player your **ally** and every power treats them as one of your own: your attacks pass them by, and
your heals, shields and carries reach them. This works for every power, every skill-tree move, every class Ultimate
and every fighting style.

## Making a team

Open the hero menu (**P**) and choose **Team**.

| On the Team page | What it does |
| --- | --- |
| **Invite** (beside a player under *Players*) | Sends them an invitation. It lasts two minutes. The page shows *Asked* until they answer |
| **Accept** / **Decline** (under *Invitations*) | Joins their team, or turns it down. The chat message has the same two buttons |
| **Rename** / **Colour** | The leader names the team (up to 24 letters) and picks its colour |
| **Lead** / **Remove** (beside a member) | The leader passes the lead or takes someone off the team |
| **Team PvP: Off / On** | The leader lets teammates fight each other (see "Sparring" below). Everyone else sees whether it is on |
| **Leave team** | Leaves. A team left with one player closes |

Anyone on a team can invite more players, up to **eight**. If you invite someone who has already invited you, you
both join at once. Joining a team takes you off the one you were on. The leader wears a ★. If the leader leaves, the
lead passes to the next member.

The same things can be done in chat:

| Command | What it does |
| --- | --- |
| `/heroteam` | Shows your team, its members and who is online |
| `/heroteam invite <player>` | Invites a player |
| `/heroteam accept [player]` / `/heroteam decline [player]` | Answers an invitation (the newest one if no name is given) |
| `/heroteam leave` | Leaves your team |
| `/heroteam remove <player>` / `/heroteam leader <player>` | Leader only: removes a member or passes the lead |
| `/heroteam name <name>` / `/heroteam color <colour>` | Leader only: renames or recolours the team |
| `/heroteam pvp on` / `/heroteam pvp off` | Leader only: switches Team PvP |

## What allies get

- **Your powers never harm or hinder an ally,** or an ally's tamed pets. This covers area attacks, shoves, pulls,
  launches, freezes, slows, holds, curses and stopped time, as well as your blows, arrows and gun shots.
- **Aimed moves look past an ally** to the foe behind them.
- **Help reaches allies,** even with PvP on. This includes heals, regeneration auras, shields and force fields,
  carries, shared folds and rewinds, boosts and shared fades.
- **Allies' names wear the team colour.** An invisible ally shows faintly to you.

With PvP off, no player can hurt another anyway. Your help then also reaches players who are not on a team, but not
players on a different team.

**Hazards are not blows.** A meltdown's heat or a nuclear blast still hurts allies, just as it hurts you. Get them
clear.

## Sparring (Team PvP)

Team PvP is **off** for a new team. When the leader turns it on, every member is told in chat, and:

- Teammates **can hurt each other**: blows, arrows, guns, and every power's attacks, area attacks, shoves, freezes and
  holds now reach a teammate as they would any other player.
- **Help still reaches them.** Heals, shields, carries, shared jumps and boosts still count teammates as friends, and
  moves that do something different for a friend (a telekinetic lift, a carry) still do the friendly thing.
- **Pets stay spared.** A teammate's pets are never hit.
- **The server's PvP must be on too.** If the server has PvP off, nobody can hurt another player whatever the team
  says. The Team page shows "Server PvP is off" beside the switch.

Turning it off makes your powers spare each other again at once.

## The server's own teams

If an operator has put you on one of the server's own scoreboard teams (`/team`), that team decides who your allies
are. You can't join a hero team until an operator takes you off it.

## For operators

- The admin console's **Players** page shows each player's team, with "PvP on" when its Team PvP is on. **Debug → Hero team → Remove from team** takes the
  selected player off it.
- `/heroesevolved teams list` lists every team with its id, `teams disband <id>` closes one, and
  `teams kick <player>` removes a player.
