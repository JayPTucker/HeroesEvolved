# Electrokinesis

One of the old world's powers ([1.0-powers.md](1.0-powers.md)): nobody has it or draws it in the new world, and it climbs to
Level 20. Remade in December 2026 from [this design](electrokinesis-rework.md). See
[ranged attack distances](projectile-ranges.md) for how far things reach, and [stamina-balance.md](stamina-balance.md) for what
every move costs. Numbers are configurable starting values.

## The idea: close the circuit

Electricity does nothing until it has a way round. Then it does everything at once.

Whatever you strike goes on your **line**: a dim, sagging blue thread from your hand to the last foe you struck, and on to the
next. It hums, and hurts nobody. Then you put your palm to the floor and **close the circuit**, and everyone on it is struck
in the same instant.

1. **Link.** Bolts, a rolling ball, your own fists: whatever you strike joins on.
2. **Wind.** Strike the same foe again and the line winds round it, up to four turns. A wound foe takes much more of the closing.
3. **Close.** Palm to the floor. The more there is on the line, the harder it hits all of them.

- **Two neighbours more than 16 blocks apart** and that piece snaps. Its rung comes back after 3 seconds.
- **Everyone can see a line,** and nothing hurts until it closes. A player shakes it off by crouching still for a second.
- **Friends are safe on it.** A friend on your line is lit up instead, and their next blow carries a spark.
- **Until Dead Short opens at Level 3** the circuit closes by itself when your last rung goes out.
- **A closed circuit works things too:** doors, lamps and rails on the line switch as it closes.

**Three blues** always mean the same thing. **Indigo** is waiting: a line that's open. **Electric blue** is live: current moving.
**White** is now: the circuit has closed.

## Rungs, and the Arc Flash

Current climbs your back like the arcs between two rods in an old laboratory: short bright **rungs**, one above another. Each
line you lay takes one, and when the circuit closes they all fly home along it. You have three at Level 1, five at 10 and
seven at 20. In first person they run between your hands. They are also the first ring under your ability keys, at the top left.

- **Lightning feeds you.** A real strike never hurts you: it fills every rung and mends you.
- **Another power's move drinks them.** A move that isn't one of Electrokinesis's own takes every rung you have at home and lands
  harder for it, by 25% to 50%.

Every foe a closing strikes also lights the gap between your hands a little: the second ring, the **Arc Flash**. When it's full,
press Chain Lightning and Ball Lightning together. For 8 seconds you need no rungs: every foe within 12 blocks goes on the line by
itself, and the whole of it closes once a second. The price is a **blown fuse**: it all goes dark for 2 seconds, and one more for
each second you stayed past 8. Touch anything with power in it, or have a friend hit you or Jump Start you, and you're back.

## The five core moves

Each changes with how you press it: a tap, a hold, in the air, sprinting, sneaking, or right after a dodge.

| Level | Move | Tap | Hold | In the air | Sprinting | Sneaking | After a dodge |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | **Chain Lightning** | A bolt at the foe you look at, which joins your line | **Live Current:** the stream stays on it and keeps winding. On a friend's suit or a machine, it charges it | It forks, two foes at once | Off the shoulder, and it jumps on to one more | Aim at a thing: a machine, a battery, a door, a metal floor. It joins the line | Through the attacker and back: wound twice |
| 1 | **Ball Lightning** | A knot of current that drifts along. Every foe it passes joins | Feed it rungs in your palm, and it bursts into that many lines at once | Dropped: it rolls out in a ring | It runs ahead of you | It hangs there for 10 seconds as a post, so the line can go round a corner | You leave it where you were |
| 3 | **Dead Short** | Palm to the floor, and the circuit closes | Kept closed for up to 3 seconds: they are locked where they stand | Come down as the stroke yourself | It closes behind you as you run, at half its strength | **Drink it:** the current runs into you. Stamina and rungs come back, and foes' powered suits go flat | The attacker takes the weight of all of it |
| 6 | **Ride the Lightning** | Become the bolt: down your own line, foe to foe, and out behind the last. With no line, 12 blocks ahead | **Living Lightning** (below) | Straight up as a jet of blue, and hang there. Press again to come down as the stroke | Through a crowd, and everyone you pass joins | Into a rail, a chain or a cable and out of its far end, up to 64 blocks off | Once round the attacker, which leaves it wound twice |
| 10 | **Thunderstrike** | Point at a spot. A leader steps down for 0.8 seconds, then the sky closes your circuit for you, harder than you could | Drawn in for up to 3 seconds: one strike for each, all along your line | The bolt picks you up and throws you down with it | Strikes walk along behind you | On yourself: every rung comes home, and whoever is near is thrown | Where the attacker stood |

Under a roof Thunderstrike comes off the ceiling, and smaller. A boss goes on the line like anyone, but is never locked in place.

### Living Lightning

**Hold Ride the Lightning** and your body goes. What is left is a jolt of lightning as thick as you are, and it flies wherever you
look, about seven times as fast as a sprint: along a street, over a ravine, up the face of a cliff and onto the top.

- It lasts as long as you hold the key, up to a second and a half at Level 6 and 3 seconds at Level 20. It costs 10 stamina a second.
- Nothing can touch it. Everyone it goes through is struck and joins your line.
- Let go and you come back together, a limb at a time, still sliding a step or two. The fall after it doesn't hurt.
- Water puts it out (not once you have Insulated), and so does pressing on against a wall.

## Fighting style: lightning

With no weapon or tool in hand you box: a loose guard, weight on one hip, a spark walking across the knuckles. The hits belong to
the rule. **The first links, the second winds, the third closes.**

| Move | How | What happens |
| --- | --- | --- |
| **Spark Jab** | Attack | A jab that leaves your line on the foe |
| **Spark Cross** | Attack again | A cross that pulls the line tight round it |
| **Thunderclap** | Attack a third time | Both palms close on the foe from either side, and the circuit closes |
| **Grounding Strike** | Crouch and attack | A palm to the floor: a ring of current runs out along the ground |
| **Arc Step** | Movement and left or right | You flash about 5 blocks and leave a live thread, chest high, from where you were. Whoever runs through it joins |
| **Flashback** | Movement and back | You snap backward and leave a charge standing, which bursts |
| **Ground Out** | Attack after a blow you dodged | A free hit that finds the attacker wherever it is |

A target that is wet, or **Soaked** by a hydrokinetic, takes half again as much, and wet hands turn the current back on you. Out of
stamina, the click is a plain punch. `fightingStyleStrikes` and `fightingStyleDodges` in the client config switch the style off.
The rules every style shares are in [fighting-styles.md](fighting-styles.md).

## Getting around

- **High Wire (Level 1).** Double-tap Jump and a wire snaps from your hand to the block you look at, 24 blocks off at Level 1 and 48
  at 20. You land on it with both feet and slide. Jump off when you like, or throw the next before this one ends.
- **Real metal is better.** Rails, bars, chains and cables pull you along faster, for nothing.
- **Rod to Rod (Level 20).** Any lightning rod you have touched is a station. Stand at one, hold Ride the Lightning, and come out of
  another up to 500 blocks away. Friends can hold on.

## Metal, water and power

- **Current runs through metal.** Every Electrokinesis hit carries on through metal the way real electricity
  does. Shock a foe who is standing on or touching metal (an iron floor, rails, a cage of bars, a chain, a
  copper roof, a cauldron), or end a bolt, a held stream, a Ball Lightning burst or a Thunderstrike on metal, and
  the current crawls along every connected block, drawn as a bright thread running block to block, and shocks each
  other foe touching that metal **as the thread reaches them** (a mob riding a minecart counts as touching the
  rails). You and your friends are never shocked by it.

  | | |
  | --- | --- |
  | What conducts | iron, gold, copper (every kind, waxed or weathered) and netherite blocks; other mods' metal blocks (tin, steel, bronze, aluminium...); iron bars, doors and trapdoors; chains, rails, anvils, cauldrons, hoppers, lanterns, bells, lightning rods and weighted pressure plates |
  | How far | up to 64 connected blocks, within 24 blocks of where it went in |
  | How fast | three blocks a tick, so a long run takes a moment to reach the far end |
  | How hard | 60% of the hit, losing 2% a block (never below half of that) |
  | How often | each foe at most once every half second; a held Live Current surges every half second; a shock the metal gives never starts another |

  A lightning rod in the metal gives off its pulse and a copper bulb in it toggles, as a real strike would.
  Builders can add blocks to the `heroesevolved:conductive` block tag.
- **Current runs through water too.** Shock a foe standing or swimming in water, or end a bolt, a stream, a
  Ball Lightning burst or a Thunderstrike in water (or right beside it), and the current spreads through all the
  water connected to that spot: you see branching current race across the surface to each foe in it, and it shocks
  them **as it arrives**. A foe in another pond, or on the bank, is safe. Water hits foes only, but it does not know
  you: **if you are standing in the same water, it comes back into you** as a jolt (half of what reaches you), so
  fight from the bank.

  | | |
  | --- | --- |
  | What conducts | water: ponds, rivers, the sea, waterlogged blocks and bubble columns, as long as it is connected |
  | How far | everywhere the connected water reaches within 24 blocks of where the current went in |
  | How fast | three blocks a tick, like metal |
  | How hard | 60% of the hit, losing 2% a block (never below half of that); your own jolt is half of that again |
  | How often | each foe at most once every half second, at most ten foes; you take at most one jolt a second, however many ways your current comes back |
- **Water turns on you** until you learn Insulated: using your power while you stand in it hurts you.

### Off the mains

Anything that stores RF (Forge Energy) can go on the line: a cell, a cube, a machine, a powered suit. See
[Powers and machines](machines.md).

- **A battery on the line** pours into the closing: every 10,000 RF hits like one more foe, up to 40,000 RF a time.
- **Drink it** (sneak and Dead Short) and the current runs into you. Powered armour on a foe is emptied, not harmed. On players this
  works only where PvP is on.
- **Give it back.** Hold Live Current on a friend's suit, a tool or a machine and it charges.

## Skill tree

Three branches, all open from Level 1. Any earlier skill in a branch opens the next. Where two share a line you pick one: they
are versions of the same core move, for good until a respec.

### Conductor: who is on the line

| Level | Skill | What it does |
| --- | --- | --- |
| 1 | **Static Cling** | A foe on your line that brushes against another brings it on too |
| 3 | **Twitch** | The first blow each foe on your line tries goes wrong. A swing goes wide, an arrow drops |
| 6 | **Opposites Attract** (active) | A plus on one foe; press again within 4 seconds for a minus on another, or on a wall. The two are dragged together, and both are on your line |
| 10 | **Fork** or **Heavy Gauge** | Every bolt of Chain Lightning finds two foes; or one at a time, and each line counts as two |
| 14 | **Slow Blow** or **Hair Trigger** | Dead Short closes by itself 2 seconds later, twice as hard; or every fourth foe closes it without a press |
| 18 | **Nobody Gets Off** (capstone) | Your line no longer snaps. Stretched too far, it pulls whoever is running back to the others |

### Groundkeeper: taking it, and sending it back

| Level | Skill | What it does |
| --- | --- | --- |
| 1 | **Insulated** | Water no longer turns your own current back on you |
| 3 | **Dead Trigger** | A gun in the hands of anyone on your line jams |
| 3 | **Return to Sender** | An arrow or bullet that crosses your line is caught, and goes back to whoever sent it |
| 6 | **Circuit Breaker** (active) | For a second and a half the first blow to land on you, or a friend within 4 blocks, does nothing and runs back into whoever dealt it |
| 6 | **Lightning Rod** (active) | Throw a rod and plant it. For 8 seconds every shot and bolt within 16 blocks goes to the rod |
| 10 | **Marbles** or **Beach Ball** | Ball Lightning is three small ones that each go looking for a foe; or one as tall as you, which nothing stops and which eats arrows |
| 10 | **Blackout** (signature) | See below |
| 14 | **Strikes Twice** or **Bring the Weather** | Thunderstrike lands again a second later, for nothing; or a real storm follows for a minute and your rungs come home three times as fast |
| 18 | **Spare Fuse** (capstone) | A blow that would kill you blows the fuse instead. Two seconds later your heart starts again. Once in 5 minutes |

### Grid: metal, machines and getting about

| Level | Skill | What it does |
| --- | --- | --- |
| 1 | **Remote Hand** | Throw Chain Lightning at a lever, a button, a door or a lamp, and it works from across the street. At a metal block, everything the metal touches works |
| 3 | **Trickle Charge** | While your line is open, the powered suits, tools and jetpacks of friends within 8 blocks fill up |
| 6 | **Kill Switch** (active) | A machine up to 24 blocks away shuts off for 5 seconds. An Ability Dampener's projector too |
| 10 | **Jump Start** (active) | Both hands on a friend who is down, a friend with a blown fuse, or a dead machine. It gets up |
| 10 | **Extension Lead** | A machine, a rod or a block of metal on your line costs no rung |
| 14 | **Take One Along** or **Leave It On** | Ride the Lightning carries the first foe you pass into the last; or the way you went stays live for 4 seconds |
| 18 | **Substation** (capstone) | The last battery you touched stays on your line from up to 200 blocks away |

**If you had the power before the rework** you keep it, your Level and your keys, and every skill point comes back to spend again.
Arc Lance, Static Screen and Overcharge are gone. Storm Surge is Thunderstrike held, Blue Jet is Ride the Lightning in the air,
Counterweight and Winchline are High Wire, Arc Lattice and Circuit Thread are the line itself, and Ground Sink is Lightning Rod.

### Signature: Blackout

You drink every machine, lamp and wire near you into your chest, and the lights go out for 20 blocks. Redstone gives no signal,
machines are drained and stop, and foes can't see you for 12 seconds. You can see them: your line is the only light there is.

### Supers

One for each class, on the Super key ([Classes](classes.md)).

| Class | Super | What it does |
| --- | --- | --- |
| Offense | **Thunderhead** | A line reels the foe in, an uppercut carries you both up into a storm cloud, and one colossal bolt drives you back down. The current leaps on to foes near, and puts them on your line |
| Defense | **Storm Shell** | Twelve seconds inside a shell of lightning. Shots that cross it are struck down, and whoever lands a blow is shocked and thrown out |
| Support | **Restart** | Current beats through every friend within 16 blocks like a heart. They mend, their suits fill, and whoever is down gets up |

## Hidden techniques

Found by experimenting, not bought. Found once, they're yours for good.

| Technique | How it's found | What it does |
| --- | --- | --- |
| **Kite Day** | Hold a lightning rod up in a thunderstorm | Every rung fills, and so does the Arc Flash |
| **Carpet Shock** | Shuffle about on wool or carpet for five seconds, then touch somebody | Three rungs' worth in one finger. Friends aren't hurt. They still jump |
| **Bad Idea** | Close the circuit with a creeper on it | It's charged now, and it's on your side |
| **Fulgurite** | Bring a Thunderstrike down on sand | A crooked spear of glass is left standing. Pull it out and throw it: where it lands is on your line |
| **Party Line** | Touch the same rail, fence or cable as a friend with this power | You can hear each other along it, however long it is |
| **Tightrope** | Go 100 blocks by High Wire without touching the ground | From then on a new wire keeps the speed of the last |
| **Merry-Go-Round** | Make the last foe on the line the first one too | It's a true loop. When it closes, it goes round twice |

## Others who fight with it

Peter, renegades, gifted mobs and Sylar use this version too: see [gifted-mobs.md](gifted-mobs.md). If a foe's line is on **you**,
get 13 blocks from whoever holds it, put a wall between you, or stagger them before their hand reaches the floor.

## Look and sound

Every bolt is one sequence, as lightning behaves: a dim **leader** feels its way from the hand to its mark; the **stroke** lights the
whole channel at once, white at the core; two or three **re-strikes** run it again; then an indigo afterglow hangs on the path.
The hit lands with the stroke. There are no clean circles anywhere: where current meets the ground it crawls out in branches and
leaves them burnt dark. A white front runs from your hand round the line as it closes, and everything on it goes on the same tick.

Your body has four ways of moving: **the throw** (an easy lean back, then a snap from the shoulder), **the close** (straight down onto
one knee, palm flat, head up and watching them), **the hold** (arms wide, leaning back like somebody with two big dogs) and **the
ride** (thin and straight along the line, arriving feet first). At rest a spark walks across your knuckles.

Every sound is real electricity's own: a snap, a leader's sizzle and tearing crack, thunder that rolls away, a contactor's clunk and
rising hum, and the same hum sagging as it dies. See [power-sounds.md](power-sounds.md).

## Previewing

```bash
./gradlew runClient --init-script tools/new-powers-preview.init.gradle -Ppower=electrokinesis
```

photographs every move, the line, the skills and the gifted who use it into `build/new-powers-preview-electrokinesis/screenshots/`.

## Charged Edge

From Power Level 3 you can charge the tool or weapon in your hand (**Charged Edge**: +1 damage, half of each blow
jumps to the nearest other foe, to two if the one you hit is wet, and you dig a quarter faster). Put it on a key from
Loadout. The details: [conjuring.md](conjuring.md).

## Power combos

From Power Level 3, you and a friend whose power fits yours can strike as one: when a foe within 8 blocks of
you both glows gold, one of you presses **C** on it and the other presses **C** within 8 seconds. Each combo
costs you both 20 stamina and a minute's wait. Shift + C switches combos off and on. The rules every combo
shares are in [power-combos.md](volume-one/combos.md).

| Combo | With | What happens |
|---|---|---|
| **Thousand Thunders** | Space-Time Manipulation | The time-bender folds space open round the foe and a copy of you steps out of each fold; on one tick every one of you fires a bolt into it. |
| **Live Water** | Hydrokinesis | The waterbender closes a sphere of water round the foe; you drive a lance of lightning into it, it bursts, and the current runs on through every soaked foe near. |
| **Ice Storm** | Cryokinesis | The cryokinetic gathers a hail cloud over the foe; you send a leader up into it, light it from inside and bring three bolts down out of it. |
| **Stormgate** | Vibe | Vibe tears a breach open over the foe into a storm somewhere else; you call it through, three small bolts and then the great one. |
| **Railgun** | Matter Assembly | The engineer builds rails toward the foe; your current leaps over it to them, ladders up their length and fires the slug through the foe and on down the line. |
| **Synapse** | Telepathy | The telepath maps the foe's nerves; your bolt runs down every one of them and locks it up for 3 seconds. |
