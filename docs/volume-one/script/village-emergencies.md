# Village emergencies: every word of it

Meltdowns and the storms that grow round one person.

Taken from the code of commit `73bb94f4`, class by class, in the order the code holds it. Under each class is what it
was for; an *italic* line is the method or list the lines under it came from. `%s` and `…` stand for a name or a number
the game filled in. How the player met all this is in the player pages beside this folder.

## Blizzard

A cryokinetic's overload: a whiteout out to reach. Anyone out in the open in it freezes (the vanilla frozen state, as in powder snow: the cold gains on the thaw by chill a tick), unless they are under a roof, warm (within WARM_REACH of a fire, a lit campfire, lava or a pyrokinetic), or wearing leather (vanilla's canFreeze). Snow settles and still water freezes over, both temporary (TemporaryBlocks), only where mobGriefing allows. Its village goes indoors, as for a raid's bell. The eye is hidden in the snow from all but telepaths and Sonic Resonance users. The break is the Deep Freeze.

## Overload

One overload under way: a villager at the centre of their own storm. Run by Overloads.

## OverloadGeometry

Every number an overload's storm and its drawing share, so the fire the player sees is where it burns, the funnel's wall is where it lifts, and a warning ring fills exactly as the thing it warns of lands. progress is how much of the countdown has run (0 to 1); power is how hard the storm is blowing right now (power).

## Overloads

Overloads: a villager whose gift woke stronger than they can hold, at the centre of their own storm (a Storm: a wildfire, a supercell, a blizzard). It grows for overloadTicks ticks and then breaks over their village, unless someone reaches them through it and stays with them until they are calm. What each storm does is its Weather; the numbers it shares with the drawing are in OverloadGeometry.
- Anyone within CALM_REACH calms them; someone with the same power, an Empathic Mimic, the element against it, or a telepath (from MIND_REACH, in sight) twice as fast (twice). Calmed, they guard their village with the gift, under control now.
- Freezing them solid or stopping their time holds the countdown, slowed time slows it, and a soaked wildfire builds at half the pace (pace); an Ability Dampener ends it, and the gift.
- Each player near is told once what their own power can do (village/PowerAnswers).
- Left alone, it breaks (breaks), burns itself out, and their gift with it.

Like a meltdown (village/VillagerMeltdown), it calls for help on the emergency band, holds its village loaded, and is saved in the villager's own data (TAG), so it carries on through a restart or an unloaded chunk.

*shouts*

- The fields are burning!
- It's coming this way!
- Run for the river!
- It's coming out of them!
- Don't breathe the smoke!
- It's got them in it!
- Hold on to something!
- It's turning this way!
- The roof's coming off!
- It's coming through!
- I can't feel my hands!
- Where's the path?
- Find the fire!
- It's coming from them!
- Don't stay out in it!
- I can't see!

*tick*

- Soaked through, their fire builds at half the pace.

*calm*

- Calming them  …%

*bar*

- …     Calm …%     Village …/

*calmed*

- calmed them down. The … is dying away.

*dampen*

- The dampener switched their gift off. The storm is dying, and the gift with it.

*tally*

- The … has burnt itself out, and their gift with it.
- All … of the village made it.
- of … of the village made it.

*hurt*

- Hurting them only makes it worse.

*died*

- They're gone, and the storm with them.

## Storm

The weather a gift becomes when it wakes stronger than its villager can hold. One per power that has a storm; the order is sent over the network (append new storms at the end).

**

- Fire! One of us has caught alight and it's spreading. Help us!
- A villager's gift has woken too strong to hold: a wildfire is spreading out from them. Reach them and calm them down.
- Twister! It's got one of us in it and it's coming through the village!
- A villager's gift has woken too strong to hold: a tornado has them in its eye. Reach them and calm them down.
- We're snowed in and freezing. It's coming from one of us. Please come.
- A villager's gift has woken too strong to hold: a blizzard is pouring out of them. Reach them and calm them down.

## Supercell

A flyer's overload: the shared tornado (speed/TornadoShape) come down round them, scale times a Tempest's size, lifting them into its calm eye and wandering the village with them at a walk. Its wall (storm) drags things in, whirls them up and throws them out to fall; the eye is still. A runner faster than OUTRUN goes through the wall untouched, and an earthbender planted at a full Root (or braced in stone) can't be lifted. A Tempest or a Cyclone nearby holds it back. The break is Touchdown: it swells to TOUCHDOWN_SCALE and runs through the village's bell and out the far side.

*held*

- Your wind is holding it back.

## Weather

What one kind of storm does to the world: Wildfire, Supercell, Blizzard.

## Wildfire

A pyrokinetic's overload: a ring of fire spreading out from them (front). Inside it the air is burning and anyone there catches fire; the flames of the front itself hurt every half second. Embers arc out past it, each landing marked by a ring for EMBER_WARNING ticks before it bursts into a spot fire. Behind the front the ground is scorched (grass to dirt, plants burnt away), only where mobGriefing allows. Rain halves its growth and keeps embers from catching. The break is the Firestorm: a wall of fire out to FIRESTORM.

## VillagerMeltdown

A villager the Eclipse woke a power in: Induced Radioactivity, and no way to hold it. As the sun comes back he starts to glow, and four minutes later (villagerMeltdownFuseTicks) he goes off like a radioactive player's Critical Mass: the same blast, radius RADIUS (not the larger awakening blast), its crater carved the moment the wave arrives. He can't help it. It may happen in any village within a few hundred blocks of a player (VillageIncidents); his village stays loaded (VillageTickets) and calls for help on the emergency band, so there is time to get there.

His village calls for help on the emergency band, and everyone near sees a countdown. Players either get the village out, carrying villagers (sneak + use) to the safe point marked by a column of light, or stop him:
- a speedster runs a containment run round him (the Cyclone key), and holds the blast in;
- a radioactive player crouches beside him and draws the heat into themselves;
- a cryokinetic holds Ice Blast on him: it holds the countdown, and twelve seconds of it cool him (com.jayptucker.heroesevolved.cryo.CryoBlastService);
- freezing him solid (Cryokinesis) or stopping his time (Space-Time) pauses the countdown while it lasts, and slowed time (slowed) slows it;
- water or a hydrokinetic's soaking, and a telepath easing his mind, each halve the pace;
- a shield-maker from Power Level 10 holds his blast off the villagers near them (NuclearShields.cover);
- carrying him well clear of the village means the blast hits no one there;
- a dampener (a Nullifier round, an Ability Dampener's field, a Suppressor's quiet) switches his gift off, and the heat goes out of him at once, as a dampener ends an overload.

Hurting him makes it worse (cold is not a blow): every hit takes HIT_PENALTY ticks off the countdown, and if he dies he goes off at once. Rare: villagerMeltdownChance each Eclipse.

His state is kept in his own data (TAG), so a meltdown carries on through a restart or an unloaded chunk.

*defuse*

- stopped the meltdown. Everyone lived.

*begin*

- A villager has started to glow. Get his village out, or stop him.

*tick*

- The water is cooling him. His heat builds at half the pace.
- Easing his mind. His heat builds at half the pace.
- He's too close to the safe point! Nobody there is safe while he is.
- He's clear of the village.

*draw*

- Drawing his heat into you  …%

*shouts*

- It's happening again!
- The prophecy was true!!
- He's glowing like the sun!
- Run! Get away from him!
- Not again! Not again!
- The eclipse did this to him!
- Where are my children?!
- Don't look at the light!
- Make for the green light!
- Somebody help us!
- The sky warned us!

*bar*

- Meltdown  …:
- Safe …/

*words*

- Mayday! One of us is glowing like the sun. Get us out! …:

*result*

- He's gone, but his village got out. All … of them.
- of … got out.

*hurt*

- Hurting him only makes him hotter.
