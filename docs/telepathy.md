# Telepathy — inside another mind

> **An old-world power (1.0).** This is how it plays and looks today. It is not a model for 2.0's powers, whose bar is
> [animation-guide.md](animation-guide.md).

Telepathy now builds **Mind Threads** by holding Read Mind. Each target's Focus grows to 100;
60 permits a Puppet attempt. Up to four threads last thirty seconds after reading stops.
Illusions and shared sight build Mental Strain (Puppet is paid in stamina instead); quiet time lets it fall. At 100, the telepath overloads
and their possession ends. Existing authored witness memories remain available through Read Mind.

The skill tree was reworked in November 2026 around those threads, Strain, possession and illusions,
Mind Link and three skills carry real voices over Simple Voice Chat: a telepath can link one friend or
a party so they hear each other from anywhere, speak into those minds with an inner voice nobody else
hears, hear players talking up to 160 blocks away, and speak inside the head of anyone they have read
deeply. Voices heard inside the head are distorted to sound like thoughts. See
[The skill tree](#the-skill-tree) and [Voices](#voices).

## Look and feel

A telepath barely moves. Reaching for a mind drops your chin and closes your eyes; then your head lifts and fixes on
it, and after that only your breath moves. Pressing on a mind is a lean of an inch, never a step: a palm held out and
lowered, a sharp point of two fingers, a hand drawn down over your face and flung at them. Linking minds opens your
chest to them, and Puppet hunches you over hands that hold the strings, your shoulders twitching with them. Your
awakening puts your fingers to both temples as every mind near floods in, folding you over and shaking you harder,
until it breaks through and throws your head back and your arms open.

## Core controls

- **Read Mind:** hold to establish Focus, hear surface thoughts, and see a target's current prey. Holding it costs 2 stamina a second (up to six seconds a read), and it lets go when the bar is empty.
  Release to stop reading. Fine violet filaments and an iris around the target show the connection.
  Two fingers go to the temple while the other hand reaches toward the mind.
  - **A player's power.** Read a player to 60 Focus and their mind gives up the power that has woken in
    it ("their power is Pyrokinesis"), once per thread. A dormant power, or none, reads as no power awake.
  - **Mind's Eye (Shift + Read Mind, tier 4).** Aimed at a player you've read all the way (100 Focus),
    or else the deepest-read player within 48 blocks, you look through their eyes: their inventory opens
    for you to see (pack, hotbar, armour and off hand, refreshed live) but never to touch, and the last
    twenty lines they said in public chat (within thirty minutes) come back to you with how long ago. It
    costs 10 Strain rather than stamina. They feel someone sifting through their memories. Private
    messages and commands are never remembered, and a player's lines are forgotten when they log out.
- **Suggestion:** choose Look There, Come Here, Leave, Forget Me, or Defend Me for an aimed mob.
  Look There directs it toward the point along your aim; Defend Me requires 60 Focus and makes it
  attack nearby mobs hunting you. Commands expire after ten seconds.
- **Mind Link:** aim at a willing player (a teammate, or anyone crouching to say yes) to link just
  the two of you, or cast at no one to link every willing mind within 32 blocks, a party. The link
  lasts two minutes (three at tier 4, four at tier 5), and linked minds **hear each other's voices
  inside their heads from anywhere in the world** (see [Voices](#voices)). **Hold Shift while you talk**
  and only the linked minds hear you, however close or far they are, and nobody in the room does; this
  works for everyone in the link, not just the telepath. **Shift + Mind Link** turns your **inner voice**
  on or off, so you can keep it without holding Shift. Cast again while aiming at a linked player to see through
  their eyes for five seconds. Cast at another target or location to share a visible mark with linked
  minds. Esc returns from shared sight. A Mind Link ends if the telepath dies or changes dimension.
- **Puppet:** aim at a deeply read mob or player (60 Focus). A short windup precedes control while
  your view narrows toward the mind. Then your view flies along the thread into the body's eyes and you
  walk it as smoothly as your own (see [Puppet](#puppet)). Your own body stays where it stood,
  defenceless. Esc lets go, and your view flies home, still looking at the body you held.
- **Nightmare:** connected players see an approaching double of the telepath; affected mobs flee.
  Private whispers and violet edges accompany the illusion. The old unavoidable damage over time
  and blindness have been removed so the false scene remains visible.
- **A mind you can't find.** Someone wearing the Haitian's necklace ([relics.md](relics.md)) has no mind to find:
  every reach into a mind looks straight past them.

## Puppet

**Walking a body.** Your keys move the body on your own screen straight away, with its own weight
and step, the way your own player moves: no waiting for the server and no stutter. The server checks
each step and only steps in when it disagrees (a wall, a fall too far, a push), so the body never walks
through anything. A blow or a blast that knocks the body back reaches you as a shove, not a jump. A
mob walks at a player's pace (sprint for a third more); a bat, bee, parrot, ghast or phantom flies
where you look (Jump rises, Shift sinks), and a fish, squid or guardian in water swims where you look.

**Looking out.** In first person you look out of the body's eyes and turn its head with your mouse;
the body itself isn't drawn round you. Press the third-person key and the view stands behind the
body instead (or in front of it, mirrored), kept clear of walls. You aim from the body: what you
look at is what it hits, and what Jade names at the top of the screen. Violet strings run from the
body's limbs up to a marionette's crossbar hanging over it, and your own body, hunched over the
strings in your hands, is drawn where you left it.

**What each body is good for.** The attack key and use key do what the body does best:

| Body | Attack key | Use key |
| --- | --- | --- |
| Creeper | **Hold** to swell (your view flashes white, faster as it fills); let go to calm it. Held long enough, it bursts (and you wake in your own body) | — |
| Skeleton, stray, pillager, piglin with a bow or crossbow | Loose an arrow where you look (once a second) | — |
| Witch | Throw a potion of harming (every 1.5 s) | — |
| Snow golem | Throw a snowball | — |
| Blaze | Spit fire | — |
| Ghast | Fireball (every 2 s) | — |
| Enderman | Strike | Blink up to 24 blocks to the spot you look at |
| Any other mob | Its own melee strike (every half second) | — |
| A player | Their own hands, hotbar, items and powers, paid from their stamina | |

**The screen.** One box above the stamina bar names the body and the keys and what they do for it
(after four seconds its last line fades, so it covers less of the body); the stamina bar beside it
shows the drain and how many seconds it can still pay for. A mob's health ring sits at the top left.
When three seconds of stamina are left the screen warns you.

**A held player** sees their body walk without them: their view follows it smoothly and their mouse
can't turn it. They answer the arrow prompts to break free (below).

## Fighting possession

The victim receives a **fresh arrow-key prompt** and a resistance bar, starting during windup.
Press the indicated arrow once; holding it or replaying a previous prompt adds no progress.
Correct presses fill the bar. A wrong arrow removes five points. Each answer changes the prompt;
the server accepts at most one every five ticks.

Resistance per correct answer is `22 + 2 × (victim Power Level − telepath Power Level)`, bounded
between 9 and 40. This compares the actual 1–20 Power Levels. A lower-level telepath is much easier
to resist. The victim can still move during windup. Reaching 100 breaks the connection, including
before the takeover finishes. After release, twenty seconds of resistance prevents immediate
re-possession.

Windup takes 2 seconds at tier 4 and 1.5 seconds at tier 5. **Puppet is paid in stamina:** 16 to take
hold, then a drain for every second you hold the body, mob or player: 6 a second at Level 10, where
Puppet unlocks, falling evenly to 3 a second at Level 20, and your stamina doesn't recover meanwhile.
A full bar holds a body about 20 seconds at Level 10 and nearly a minute at Level 20. There is no other
time limit and no Mental Strain; when the bar can't pay, you wake in your own body. A held player can
still fight free (below). A body that dies while you hold it ends control:
"Its mind goes dark." A hit of at least one heart to the telepath interrupts the connection. Death,
logout, a dimension change, power suppression, freezing, excessive distance, or power removal also
ends it. Creative/spectator players and the vanilla dragon/wither cannot be possessed.
Player possession and hostile illusions respect server PvP and team rules.

## The real body and inventory

Possession forwards ordinary item, inventory, combat, and block interactions through the victim's
server handler. Their real inventory and equipped loadout are shown to the controller. Their
abilities spend their own stamina, resources, and cooldowns; items consumed, moved, or dropped
remain changed. Inventory contents are never copied between players on the server. Cursor items
are returned through the normal menu-close behavior when possession ends.

Held ability inputs are released on exit, and forward-flight input is cleared. Persistent toggles
retain their normal native behavior. Creative permissions and account settings do not transfer.
Mounted targets are excluded at entry. Mobs walk, fly or swim and do the tricks their bodies
are good for (see [Puppet](#puppet)); they do not gain a player inventory or player power loadout.

## Speaking through a possessed player

While a telepath controls another player's body, the controller's chat is said by the body: everyone
sees it under the possessed player's name. The line goes out unsigned (the controller's
secure-chat signature only vouches for the controller), and the server log records the real author.

Commands run as the possessed player, from their position, at no more than the lower of the two
players' permission levels, so possessing an op never grants op, and an op controller is held to
the victim's level. Command feedback reaches both players. Signed commands such as `/me` and
`/msg` keep the controller's signature but show the possessed player's name.

The possessed player watches their own chat box fill: a small lilac line where their chat input
would be shows exactly what the controller is typing, live, and clears when the line is sent, the
chat box is closed, or control ends. Mobs can't type, so chat and commands from a telepath
possessing a mob stay the telepath's own; on voice chat, though, the mob speaks with your voice
(see [Voices](#voices)).

## Private illusions

Learn **Dream Double** in the Dreamweaver branch (existing `telepathy_2_1` purchases are preserved).
Aim at a player and choose:

1. A moving copy of the telepath, using their skin and equipment.
2. An approaching zombie.
3. An approaching creeper.
4. A false chest.
5. A small false shelter made of cobblestone and oak.

The scene appears ahead of the affected player. Moving apparitions approach the place where the
victim stood when the illusion was created. Only that player receives it. Others see the unchanged
world. Touching or attempting to interact with it dissolves it into violet fragments and a chime.
An illusion lasts eight seconds, and each victim can have one at a time. Nightmare uses a shorter
six-second double. These are render-only scenes: no server entity, collision, container, or block
is created. A false shelter is a fixed small layout, not a copy of an arbitrary building.

## The skill tree

Eighteen nodes in three branches: three moves of their own in each branch, and three that change a move or
tie two together. There are no generic stat nodes any more. Node IDs are unchanged, so earlier purchases carry over; the old Implanted Command
and Shared Sight copied the core's Suggestion and Mind Link, so their slots now hold Drop It and Far
Hearing.

**When they open.** A skill never opens before the move it changes, and what sits under it waits with it. Whispered Orders opens at Level 3 with Suggestion, and Strings Attached at 10 with Puppet. Shared Burden opens at Level 3, when Strain starts with Suggestion: a friend within 8 blocks is enough, and a Mind Link or Hive Link works from anywhere.

**Rank rewards.** Silver Tongue, Deep Read and Shared Senses are no longer on the tree (December 2026): each only
changed one move, so that move earns it by use, at **Rank III** (75 uses), and points can't buy it. Their places hold
three new actives: Own Worst Enemy, Saw It Coming and Daydream. A save that had bought one gets its point back. The
move's card says what its Rank III brings, and chat tells you when it comes.

| Rank reward (Rank III) | Earned by | What it does |
| --- | --- | --- |
| **Silver Tongue** | Persuasion | Persuasion reaches 24 blocks and takes one second. Enemies within eight blocks of a persuaded mob turn on it instead of you. |
| **Deep Read** | Memory Walk | Memory Walk reaches back a whole minute, and walking a mind leaves you a 40-Focus thread to it. |
| **Shared Senses** | Hive Link | Whatever hunts a mind in your Hive Link glows for the whole link, and a whisper tells each of you what it is and where. |

| Branch | Node | What it does |
| --- | --- | --- |
| **Puppet Master** | Whispered Orders | A Suggestion to a mind you hold a 30+ thread to lasts 20 seconds, and deepens the thread by 20. |
| | **Drop It** (active) | Two fingers, one word, up to 20 blocks. A mob forgets its target and can't attack or shoot for 4 s (with a 60+ thread it drops its weapon); a player can't attack or use items for 2 s. Bosses are disarmed for 1 s and keep their weapons. |
| | Strings Attached | A possessed mob you let go fights for you for 15 s; a possessed player you let go is slowed and can't strike you for 3 s. |
| | **Persuasion** (level 4) | A two-second talk-down, up to 16 blocks: rose petals of thought close round the mind's head and everyone can see them. Keep it in sight to win it: a mob follows you and fights your enemies for 30 s, a villager gives Hero of the Village, a hostile player can't strike you for 6 s. A 60+ thread turns at once. |
| | **Own Worst Enemy** (active, 24 stamina, 10 s) | Two fingers flick a thread onto the arm of an enemy you aim at, up to 16 blocks away; the way the arm will go is drawn first, then it is hauled round into the enemy's own face: it strikes itself for 2 + half a point per level. **Press again** twice within three seconds (free) and it strikes itself again, one arm and then the other; each blow threads its mind 10 Focus deeper, and the third leaves it reeling, slowed hard for two seconds. A boss takes the blows but never reels. The blows are yours, so friends and PvP rules hold. |
| | Eden's Voice | Persuasion reaches every mind you hold a 30+ thread to (up to four more); a persuaded player can't strike you for 10 s. |
| **Mind Reader** | Open Book | Hits on a mind you've read land 20% harder at 30 Focus, 40% at 60. |
| | **Far Hearing** (active) | Fingers at both temples. For 30 s you hear every voice within 160 blocks (see [Voices](#voices)); with no one talking, things hunting within 48 blocks whisper where they are. Press again to stop. |
| | Eavesdropper | Far Hearing reaches 320 blocks, and facing a voice threads its speaker (up to 30 Focus). |
| | **Memory Walk** | A palm passed before the eyes. The mind's last 30 s show for you alone as footsteps that unspool backward in time, red where it was hurt, with a pale echo where the memory began, and you're told who hurt it. Aim at the ground instead to see the trails of up to four creatures that passed within 6 blocks. |
| | **Saw It Coming** (active, 20 stamina, 14 s) | Fingers to both temples: for two seconds your mind lies open to the enemies round you, and a thin ring lies on the ground round you while it does. The first blow or shot one of them throws at you is read before it lands and goes wide (no harm, no knockback). Whoever threw it is read to the bone, a 60-Focus thread, and left off balance for a second: a mob loses its target and can't strike, a player's hands won't obey. A boss is read but never off balance. A fall, fire or anything else nobody threw isn't read and doesn't use it up. |
| | Lost in Thought | An enemy you walk relives it: a mob wanders back along its own trail for 6 s and can't take a target; a player is slowed and their sight clouded for 4 s. |
| **Dreamweaver** | Shared Burden | While you share a Mind Link or Hive Link, or a friend stands within 8 blocks, Strain falls twice as fast and looking through a friend's eyes builds it half as fast. |
| | Dream Double (active) | Unchanged: a private clone, zombie, creeper, chest or shelter. The hands now weave while you choose, and you see the threads spin into the victim's head. |
| | Waking Fright | A mind that walks into or touches your illusion (Nightmare's double too) is thrown back, slowed and Shaken: your next hit on it deals 6 more. |
| | **Hive Link** | A Mind Link that lasts: up to six willing friends within 24 blocks (teammates, or anyone crouching to volunteer) for ten minutes, through deaths and other dimensions. Linked minds hear each other's voices from anywhere, see each other through walls, and see a small halo over each other's heads that swells while they speak and flares red below a third of their health. Anyone in it who holds Shift while they talk is heard only inside the linked minds. |
| | **Daydream** (active, 24 stamina, 15 s) | The hands weave, and a dream drifts from them to an enemy you aim at, up to 16 blocks away. A crescent moon settles over its head: for four seconds it stands where it was, can't take a target and lands no blow. A dashed ring on the ground round each dreamer shows how far the dream reaches: an enemy (a monster, a player, or anything hunting) that comes within 3 blocks of a dreamer drifts into the same dream, four minds at most. Any hurt wakes a dreamer (fire and poison too), and a blow that wakes one lands 4 harder. A player dreams for two seconds, slowed almost to a stop, their sight clouded, unable to attack or use items. A boss dreams for one second, isn't held in place, and its dream doesn't spread. A new Daydream ends your last. |
| | Mind Network | Your voice reaches inside the head of every player you hold a 30+ thread to, anywhere in the world, and theirs comes back to you; no link or consent needed. With your inner voice on, or while you hold Shift as you talk (them too), only they hear you. |

The classes' Ultimates ([Classes](classes.md)): **Mindbreak** (two fingers to the temple; the world goes dark round
the foe while its own fears walk through it, then a spike of light breaks its mind for 22 damage and a stun, and the minds near it turn on one another), **Not
Here** (for 10 seconds hunters within 24 blocks lose you and follow three copies instead) and **One Mind** (up to eight
friends share wounds and sight of every foe for 15 seconds, and think faster, hit harder and mend; teammates and crouching volunteers among them hear each
other's voices from anywhere).

### Signature: Puppeteer

Under Puppet Master, after Strings Attached. Strings of thought drop from your fingers onto **up to
four foes within 14 blocks** you can see. A marionette's cross of light hangs over each one with strings to its head, hands
and knees. For **six seconds each puppet turns on the nearest other foe** instead of on you or your friends; one with
nobody to fight hangs still. When the time is up, or when you **press again** (free), the strings are cut: each puppet
takes **3 + tier** and is left **slow and weak** for two seconds. Bosses can't be strung.

## Voices

Mind Link, Far Hearing, Hive Link, Mind Network and One Mind relay real Simple Voice Chat audio. The
server works out every route each tick and the voice chat thread sends each microphone packet on:

- **Far Hearing** plays a distant voice from a point a few blocks away in the speaker's direction:
  faint when you face away (6 to 13 blocks off, fainter the farther the speaker is) and clear when you
  turn toward it (3 blocks). A small murmur mark floats in the voice's direction, the speaker glows for
  you, and the action bar names up to three speakers with their distance and bearing. Whispers carry
  only 48 blocks.
- **Mind Link, Hive Link, One Mind and Mind Network** play the voice inside the listener's head, with
  no position, **distorted like a thought**: thinned to a narrower band, doubled by two slowly drifting
  copies a few milliseconds behind (a shimmer), given a short echo off the inside of the skull and a
  faint tremble, then softly limited. Each speaker has their own decoder, effect and encoder, so the
  stream stays smooth. The listener sees a thread curl round their own head and is told whose voice it is.
- A voice is only relayed when the two players can't already hear each other (beyond voice chat range
  or in another dimension), so nobody hears anyone twice.
- **Speaking in thought** is the exception. While anyone with a mind to reach holds Shift as they
  talk (either side of a Mind Link or Hive Link, a Mind Network telepath or a mind they thread), or a
  telepath has their inner voice on (Shift + Mind Link), their voice goes into every mind they reach,
  however near, and the voice chat's ordinary broadcast of it is cancelled, so nobody in the room, in
  their voice chat group or listening with Far Hearing hears a word. A thread curls round the speaker's
  own head while they think aloud. Crouching with nobody linked changes nothing; a friend who crouched
  to agree to a link is speaking in thought until they stand. The inner voice needs someone to reach,
  and switches itself off when the last link ends.
- **A puppet speaks with your voice.** While you hold a body with Puppet, everyone near it hears your
  voice **from its mouth**, and nobody hears it from your own entranced body: a zombie can taunt in
  your voice, a creeper can count down, a possessed friend says what you say (and their own voice still
  comes out too, protesting). Whispers carry half as far. Linked minds still hear you inside their
  heads, and speaking in thought (Shift) stays in the link and never comes out of the body. A voice in
  a closed voice chat group stays in its group.
- Relayed voices use their own channel per speaker and their own volume slider, **Telepathy**, in the
  voice chat settings. Muting a player in voice chat mutes their relayed voice too.
- **Ice can't muffle a thought.** A player frozen solid by Cryokinesis is heard muffled by everyone,
  in the room, in groups, over radios and through Far Hearing (it hears the real voice), but a voice
  heard inside the head carries their words clearly.
- **Closed groups stay private.** A speaker in a normal or isolated voice chat group isn't relayed unless
  the server sets `telepathy.hearsGroups = true`. Two players in the same group are never relayed (they
  already hear each other). `telepathy.hearsVoices = false` turns all of it off.
- **Being listened to can be felt.** After about ten seconds of being heard by someone who isn't a friend,
  the speaker is told the back of their neck prickles (once per listening session).
- Nobody is linked without their say: Hive Link and One Mind's voices only take teammates and players
  who crouch to volunteer.

Only `telepathy/MindVoice` imports the voice chat API (it is found by Simple Voice Chat's
`@ForgeVoicechatPlugin` scan). If the API changes and a call fails, it logs once and relays stop;
everything else keeps working.

## Power combos

From Power Level 3, you and a friend whose power fits yours can strike as one: when a foe within 8 blocks of
you both glows gold, one of you presses **C** on it and the other presses **C** within 8 seconds. Each combo
costs you both 20 stamina and a minute's wait. Shift + C switches combos off and on. The rules every combo
shares are in [power-combos.md](power-combos.md).

| Combo | With | What happens |
|---|---|---|
| **Synapse** | Electrokinesis | You read the foe and map its nerves in light; the electrokinetic's bolt runs down every one and locks it up for 3 seconds. |
| **Worst Fear** | Shapeshifting | You pull what the foe fears most out of its mind and send it to the shapeshifter, who becomes it and pounces. The foe runs and can't fight for six seconds (a boss never runs). |

## Verification

`tools/telepathy-gametest.init.gradle` runs isolated tests for Focus requirements, level-based
resistance, challenge replay rejection, breaking free, interruption, real inventory routing,
borrowed power costs, private delivery, and cleanup, and (`TelepathyReworkGameTests`) every reworked
node: Drop It, the talk-down and breaking it with cover, Eden's Voice, Strings Attached, Whispered
Orders, Far Hearing's routes and marks, Memory Walk on a mind and a place, Lost in Thought, Open Book,
Hive Link's and Mind Network's routes, Shared Burden and Waking Fright, a one-to-one Mind Link's voices,
the inner voice (it reaches a linked friend standing beside you and nobody listening from afar), the actives of
December 2026 (`TelepathyActivesGameTests`: Own Worst Enemy's three self-blows landing as the drawing arrives,
Saw It Coming reading only the first enemy blow, Daydream holding, spreading to a neighbour and waking harder), holding
Shift to speak in thought (`holdingShiftWhileTalking...`: a linked friend and the telepath each, nobody
overhearing, and a crouching stranger unaffected) and the
distortion itself (changed, about as loud, silent after a pause), and (`PuppetGameTests`, December 2026)
Puppet: a mob held longer than a player and each body's trick, the client's steps taken but never through
a wall, a push on a held body reaching its controller, a creeper swelling only while the key is held, a
skeleton's arrow, an enderman's blink, the puppeteer's voice coming from the body's mouth to the players
near it, and a held player told where their body is each tick. The voice routes are tested
without the voice chat itself (`MindVoiceRoutes` has no voice chat imports); relaying real audio between
two live clients has not been playtested. `tools/telepathy-kit-preview.init.gradle` photographs every
pose and TelepathyArt piece into `build/telepathy-kit-preview/screenshots/`. `tools/telepathy-preview.init.gradle`
photographs the clone, chest, shelter, selection menu, and resistance HUD in a separate preview
world. Neither test source set is packaged in the released mod.

The complete gameplay regression run passes 312 required tests, including nine Telepathy tests.
Visual previews were inspected in-game. A live client check also verified walking and landing
a melee attack through a possessed mob using the normal movement and attack keys. Forget Me
is tested against a mob that is already aggressive, including target reacquisition attempts.
Two simultaneous live player clients have not been
playtested together; possession timing and resistance balance should receive that practical check.
