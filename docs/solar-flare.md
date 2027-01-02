# The solar flare

How it began is the end of [Volume One](volume-one/README.md), which is asleep: nobody plays it now. A new world begins just before
the sun is struck.

Sylar spent years taking: twenty powers from the people he killed, and the light of every Eclipse, which he kept in the
Dragon's shape he wore, a mouthful at a time (Claire heard him call it his savings). When he dies for the last time at
the end of the Inheritance ([the-living-seal.md](the-living-seal.md)), he is pulled into his own black hole, and inside
it all of it lets go at once. It crosses space in one beam and strikes a sun. **The sun is torn open, and a solar flare
starts toward an Earth.**

**In the new world you see it happen a second time, from the ground.** The hole puts you down a little before the beam gets there, so the sun is whole
as you fall and wake; it is struck [on Lily's tour](the-new-world.md#the-day-the-sun-is-struck). From then on it hangs struck, its wave spread out on both sides, day after
day; the countdown has not started, and there is no storm and no heat. Its face boils.
Its upper corner is blown out down to the white heat inside, the crust round the hole is broken into dark plates with fire
showing between them, and pieces of it drift off. As the countdown runs, cracks spread from the hole until the whole face is
broken. Turn the flare back and the wound closes.

**In the old world the flare never comes** (2.0 part one, December 2026). The players the black hole takes see the sun
struck, adrift in space, just before they fall into the new world, and nothing follows it here: no countdown, no storm, no heat. Which
Earth it is heading for is the story of 2.0 ([2.0-plan.md](2.0-plan.md)). Everything below "The sun is struck" is built and
waits for 2.0's new world; the admin console can still start it here to test it.

- **A world with a countdown already running** has it cleared when it updates, and everyone is told once, as they log
  in, that the light went somewhere else.

## The sun is struck

Each player the black hole takes sees it **in their own eyes, adrift in space** (11 seconds; the whole passage is in
[the-new-world.md](the-new-world.md), "Through the hole"):

| When | What you see |
| --- | --- |
| 2.5 s | You look over toward the sun, calm and square like the game's own (round under a shader pack that draws it round), a small Earth beyond it, a block like the sun (or round with it) |
| 5.5 s | The power Sylar held tears past your shoulder in one beam, twenty colours wound round a white heart |
| 7 s | It strikes the sun. A white flash, then the damage, which stays: a hole torn in its face with a black rim and a white-hot heart, cracks branching out in the powers' colours and cooling to gold, blocks of the sun thrown off. The sun swells and turns the deep gold of the flare's first phase, with its rays and loops, and the same **energy wave** you will see in the sky starts out on both sides of it |
| 8.6 s | A rift breaks open behind you and drags you in |

- **No HUD, the game's own sounds only.** Your character stays where they are and **nothing can hurt you** while it
  plays (except the void and `/kill`).
- **Hold Sneak for a second to skip it.** You stay protected until it would have ended.
- In the hole it ends with the fall into the new world. Started from the console, it plays for everyone online, and
  you are put back where you stand.
- **Logging in while it plays:** you see the rest of it, if at least seven and a half seconds are left.

## It begins

(Built for 2.0's new world; in this world only the console starts it.) When it ends, chat says it, one line per
beat: what he let go, the sun erupting, and a flare on its way. **The countdown appears at the top of the screen**, for
everyone, from then on.

- **One flare per world.**
- Anyone who logs in during the countdown is told it is on its way.

## The countdown

A large title and timer sit at the top of the screen (under any boss bars), with a bar that fills toward a small sun.
It counts down in the world's own days and hours: **four Minecraft days** by default (a server can set 1 to 30,
`flare.countdownDays`).

- **It only counts while someone is online.** A server with nobody on holds it where it is.
- It runs on the world's clock, so **sleeping through the night brings it nearer**; setting the time back with a
  command does not push it away.
- There is no way to stop it yet.

## Before it hits: the storm

Like a real flare, its light arrives first and the storm builds from then on. **There is no heat until its last day.**

| What | What you notice |
| --- | --- |
| The sun | A little larger than usual from the start, swelling as the flare comes, with a boiling face, rays, and loops of fire on its rim. **It stays square**, like the game's own sun; under a shader pack that draws a round sun (Complementary Unbound, for one) it is round. Over the new world it carries its wound (above) |
| The flare itself | **You can watch it come, an energy wave:** a wide, low front of light spreading out on both sides of the sun, made of sheets of deep gold, each with a bright line of light flowing outward along its crest. A ripple by the sun at first, wider than the sky you can see by its last day, towering over everything in its last hours. It looks the same with a square or a round sun. It is gone the moment it hits: it has reached us |
| Radios | Static breaks in on a radio near you every minute or two, a few seconds at a time (Simple Radio), from the first minutes. Not in the new world: a radio there makes no sound until somebody calls |
| Auroras | Green and violet curtains across the night sky, faint at first, brighter every night |
| Its last nights | On its last day it is wider than the world: what goes past the edge of it stands round the whole horizon from dusk till dawn, sheets of gold that put out the stars. You can read by it at midnight. Monsters still come out |
| Brownouts | Machines near you stop for four seconds: powered machines, Create's rotation, redstone. Rare at first (every six to twelve minutes), four times as often by the end. **Nothing is drained;** everything starts again as it was |
| Chat | At three tenths of the way the satellites go dark and the first auroras show; at six tenths the storm is building; at three quarters its heat reaches the ground; at nine tenths it is nearly here and burning |

## Its last day: the heat arrives

From three quarters of the way (with the default four days, its last day) **its heat reaches the ground**, faint, and
builds until it hits: a tenth of its strength at first, nearly all of it in its last hours. The sun whitens and the sky
bleaches as it builds.

- **The sun burns, by day, under open sky.** A heat gauge (a ring by your HUD, *SUN*, then *TAKE COVER* when it's full)
  fills while you stand in the open: slowly at first (about seven minutes from empty), in under a minute at the peak.
  Full, the sun burns you every two seconds, through armour, and from halfway through its last day you **catch fire**
  as well.
- **Shelter:** any roof (glass lets it through), being in water, night, or a sealed **protective suit** (the radiation
  suit keeps it off and wears for it).
- **Every creature in the open** catches fire now and then, more often as it builds. A helmet keeps it off a mob.
- **Fire burns hotter:** being on fire or standing in it hurts more, up to twice as much at the peak (in the Overworld).
- **Villagers head home** to a roofed bed by day, as they do for a storm.
- **The land begins to suffer** (see below): grass dies, snow melts, and now and then something in the open catches
  fire.

## It hits

At zero the sky flashes white, chat says **the flare has hit**, and the countdown's title reads *The flare has hit*.
From then on it **holds at its peak**, and the land **gets worse every day for three days**:

- Everything from its last day, at full strength: the gauge fills in under a minute, and you burn and catch fire.
- **The undead burn** in the open by day, even in rain.
- **The ground parches:** bare dirt turns to coarse dirt, more each day.
- **Open water boils**, about a day after the hit, by day: bubbles break on every open surface, steam comes off it,
  and it rolls and hisses. **Water is no shelter then:** in open water you heat up as in the open, and it **scalds**
  anything in it now and then, through armour (a sealed suit keeps it off). Water under a roof, or more than twelve
  blocks deep, stays cool.
- **Mobs lie down, worn out by the heat.** By day, some of them a day after the hit, every one of them by its worst.
  They lie where they are (in the open the sun burns them) and get up at night. Bosses, the story's people and the
  companions are spared, and so is anything flying, swimming, ridden or carrying a rider.
- The sun is at its largest, the auroras at their brightest, and brownouts and static come as often as they ever do.
- Chat says it will get worse, that there is no way around it yet, and that the story continues in a later update.
  The Journal's **The Flare** objective is done for everyone.

The flare's own music has a marked hook in the code; its theme is still to be written.

## What it does to the land

Every second, a few spots of ground round each player in the Overworld are touched by the heat, by day, under open
sky only (never under a roof or a tree), and never in rain:

| When | What happens to the land |
| --- | --- |
| From its last day | Grass, podzol, mycelium and moss die back to dirt; grass, ferns and flowers burn away, some left as dead bushes; snow melts and ice thaws |
| From its last day | Now and then something flammable on top catches fire (leaves, a wooden roof, dry grass), more often as it builds, and fire spreads as it always does: **builds can burn** |
| After it hits | Crops in the open die; bare dirt parches to coarse dirt |
| About a day after it hits | Open water boils |

Where `mobGriefing` is off, the land is left alone; where `doFireTick` is off, nothing catches fire. Clearing the
flare does not undo what it did to the land: grass grows back over dirt in time, as it always does.

## Journal and Guide

| Where | What it says |
| --- | --- |
| Journal's next step, during the storm | What started it (the stolen powers and the Eclipse light), what the storm does, that the countdown only counts while someone is on, and to be ready to take cover when it hits |
| Journal's next step, on its last day | Its heat has reached the ground and is building: where the gauge rises and where it doesn't, grass dying, fires in the open |
| Journal's next step, in its last hours | Its heat is building fast: anything in the open burns; keep under a roof or in a suit; fire burns hotter |
| Journal's next step, after it hits | It holds at its peak and the land gets worse each day: parched ground, boiling water (no shelter then), mobs lying down; no way around it yet |
| Guide, *Following leads* | Chandra, written before the explosion: the storm of 1859, then two canvases Isaac began beside his black sun (a night of lights in the sky and sparking radios; a swollen white sun, brown grass, fires, burning dead, lying cattle, a steaming river, people only under roofs, in shade or waiting for night). Isaac couldn't say when or why |

## For admins

The console's **Solar flare** row, and `/heroesevolved flare ...`: in this world the flare never starts by itself, so
these test its code for 2.0. Cancel All keeps the flare (it is part of the story).

| Control | Command | What it does |
| --- | --- | --- |
| Start the countdown | `flare start` | The flare begins now, with its film for everyone online (refused if the world already has one) |
| Jump to its last day | `flare close` | Three quarters of the way in: its heat just reaching the ground |
| Jump to the last hours | `flare last` | Nine tenths of the way in: the storm at its height, its heat building fast |
| Hit now | `flare hit` | It hits and holds at its peak |
| A day after it hit | `flare day` | It hit a day ago: grass dead, the ground starting to parch, open water boiling, a third of the mobs lying down |
| Its worst (3 days on) | `flare worst` | The land as far gone as it goes: every mob lies down by day |
| Replay the eruption | `flare eruption [player]` | The film again, for the selected player only (protected while it plays) |
| Clear the flare (cancel) | `flare clear` | No flare in this world; every gauge and sky goes back and every mob lying down gets up. The land stays as it is |
| Status | `flare status` | Its stage, how far along, how long is left, whether it is counting (someone online), its heat, the days since it hit, how far the land has gone, whether open water boils, how many mobs lie down, and the film if it plays |
