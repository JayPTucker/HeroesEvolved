# Heroes Evolved changelog

## 1.6.2 (December 17, 2026)

A 1.6.1 client can't join a 1.6.2 server (or the other way round): update both.

### The way back and the End

- **Powers, blows and blocks work in the Sylar fight.** In 1.6.1 Odessa's own rules still turned off every power, every
  hit and every block break there, so Sylar couldn't be fought. Now, from the moment he turns on you, powers and blows
  land, food, bows and potions work, and blocks can be broken or built from the street up. Everything changed is put
  back when the fight ends.
- **The sword always says why it won't pull,** the very first press included, and a hold while the past is still busy
  says so instead of doing nothing.
- **Sylar is beaten in the past only once a world.** After a trip comes home with him beaten, the moment is finished:
  holding Freeze with the sword says so and nothing happens. The admin console's Reset opens it again.
- **Peter's vote always stands.** Closing the dialogue box after the vote (Escape, walking off, logging out) used to
  leave the moment stuck, with Peter neither taken nor left. Now the decision is carried out anyway.
- Peter is never lost if the world refuses to place him (another mod, say): he turns up at home a few seconds later.
- **The End waits for the story.** Until Sylar has been beaten on the night Peter fell, the Eyes refuse every offering
  (*something is still missing*), an open portal leads nowhere, and anyone already in the End is sent back to their bed
  or the world's spawn. Creative and spectator players aren't stopped, and a world that already won its End stays open.
  Admins can finish or reset the way back from the console (`/heroesevolved wayback finish` / `reset`).
- **The Living Seal starts without a stall:** it no longer loads all 256 main-island chunks in one tick, only those
  under the altars and the refuge.

### Bosses and mobs

- **Bosses come back harder each win.** Every win against the Wither, the End (the Living Seal and Inheritance Sylar),
  Sylar in his Collection and renegades is remembered per player, death included. The next fight has +20% health and
  +10% harder blows per win, up to five; the most experienced fighter present sets the tier, and losses don't count. New
  Guide page and admin row **Boss rematches**.
- **Every fighter keeps pace with who is near.** Company operation agents, caravan ambushers, summons (a gifted mob's
  followers, an evoker's vexes) and mobs from modded dungeon spawners now scale with nearby Power Levels like
  everything else. Collection Sylar, the stalker's duel and Inheritance Sylar size themselves by the players' powers
  and Power Levels, not just the headcount.
- **Beheading.** A renegade or Company asset with Regeneration at 30% health or less shows a pulsing crimson line round
  its neck; a full swing of any sword or axe takes its head, past its caps and its second life.
- **The Nullifier lasts as long on NPCs as on players** (8 seconds for players, gifted mobs, renegades and Sylar).
  Before, a renegade's phase change or a Regeneration second life washed the round out at once.
- **Only Space-Time and Vibe renegades teleport.** Walling in any other renegade no longer makes it blink home after
  ten seconds: it stays put and heals. Invisibility's vanish moves behind you only along a clear way, and Flight's dive
  is stopped by walls.
- Gifted mobs that rise on their own (wild illagers, Wither-touched monsters) no longer post a chat line, which flooded
  chat on hard. Patrol leaders, raid champions and village gifts still announce themselves.
- Mobs from spawners with extra entry data no longer pay Mastery (a farm hole).

### Powers

- **Area hits reach the whole body,** not the feet: ravagers, ghasts, the Rift Wither and modded bosses no longer
  escape a blast that didn't land at their feet, and aiming at a multipart boss's part hits the boss.
- **Pyrokinesis hurts everything not made of fire.** It asked vanilla's fire-immunity flag, which also covers the
  Warden, wither skeletons, ghasts, zombified piglins, shulkers, vexes and many modded bosses. Now only blazes, magma
  cubes and striders (`#heroesevolved:fireborn`) shrug it off.
- **Power hits are credited to you.** Hits that aren't fire, cold, lightning or a blow now use their own damage type:
  witches no longer resist 85% of them, and kills give XP, player loot and make mobs retaliate.
- **Harmful powers agree on who is a foe.** Armour stands no longer soak chain lightning and homing shots (and area
  hits no longer knock the armour off displays), every power spares a body someone is carrying, and Shapeshifting's
  instinct respects PvP.
- **Rewrite the Moment no longer deletes Backpacked backpacks.** Undoing a death took back the dropped backpack (or
  rolled back the shelf its Recall augment sent it to) but left your backpack slots empty. Backpacks equipped with
  Backpacked now go back on you as they were, contents and all, and the copy your death sent away (dropped, on its way
  to a shelf, or on the shelf) is taken back, so nothing is lost or doubled.
- **A rewind over a villager meltdown's crater no longer crashes a server.** It held the tick for over six minutes;
  it now takes under a second. Rewinding past the blast brings the villager back glowing with the fuse he had then.
- **Eclipse totality silences powers only in the Overworld,** not in the Nether, the End or the past.
- **Morph keeps a creature's coat:** a brown wolf stays brown (cats, frogs, horses, llamas, parrots, axolotls, fish,
  rabbits, foxes, mooshrooms, sheep, pandas, villagers and more). Wolf, cat and parrot shapes sit when you sneak.
- **Morph can copy admins.** Anyone can wear an operator's face; chat in it still goes out under your real name.
- **Vibe breaches work in the Wither's Ossuary,** but only within it: no frequency reaches in or out, and the return
  breach is still the way home.
- **Ice Age and Elsewhen no longer leave stopped time's music playing** for a minute after the combo.
- Powers that only work a block (Beckon on a lever or chest, a rewind refilling a container, Kill Switch, grid stalls)
  ask claim mods for a right-click instead of a block break, so Read the Vibe no longer records them as breaks. A
  rewind from another dimension no longer resets chests inside claimed bases.
- Fast Forward and Cryo's ice ride no longer fire block-break events for every block they pass (an ice ride sent about
  20 a second).
- When a power can't change blocks (game mode, spawn protection, a claim), it tells you why, at most every 5 seconds
  and only just after you press a power key.

### Fixes

- **Meteors and Electrokinesis bolts no longer vanish behind Create: Sky clouds** on Fabulous graphics or with a shader
  pack.
- **A Vibe breach opened out of the End no longer crashes a hosted server** when someone looks back through it during
  the Dragon fight.
- **Villages build in woods.** Trees, bushes and flowers on a site no longer block a building: the builders cut them
  down. A village that still finds no room after a day builds one of its small houses instead, so its board never
  sticks on "Finding room".
- **The Journal no longer names a dormant gift** in its header and colours before awakening.
- A tranquilizer's grace period can no longer carry into a newer world in the same game.
- The Company cell's escape line had no text; the retired stun gun is hidden from recipe viewers.

### Admin

- **Complete objectives from the Players page:** pick one and **Complete**, or **Complete all** with one toast. Its FTB
  quest ticks with it, and the reward waits to be claimed. Works for offline players at their next login.
- **Cancel all events** no longer sends every online player to their bed, refills them, forgets the selected player's
  objectives, drains their Eclipse armour or marks the End as never won.
- Admin unlimited stamina survives death.

### Removed

- The Hourglass Annex, the Avenue at 6:14 and Night Three are retired, with their admin rows. Saves keep what Sylar
  reads from them, and anyone a save leaves inside is brought home.

## 1.6.1 (December 14, 2026)

A 1.6 client can't join a 1.6.1 server (or the other way round): update both.

### The way back

- **Peter.** Beat Sylar and he folds away; the hold stops draining, and a thread of light leads everyone to Peter in
  the road. The one holding time right-clicks him to bring him in, everyone is drawn in to hear him, and he talks in
  the dialogue box. Then everyone votes in the box, with a 20-second clock: **Let Peter die** (his last words say where
  to look for Claire) or **Take Peter with you**. A tie goes to the holder.
- **Peter at home.** Taken, he comes home with you: one per world, saved, and never lost. Right-click him to talk at
  any time. Those who took him (and their teams) can tell him to follow, wait, go home or take a bed as his home, and
  he fights hostile mobs beside whoever he follows. The console can find him, bring him, send him home or reset him.

### Powers

- **Rewind puts back what you wear.** Baubles in Curios or Accessories slots, and a Traveler's Backpack, go back to
  the slots they were in at that moment, like the rest of your inventory. Anything worn since is gone again.

### Interface

- **Long replies wrap** in the dialogue box instead of running under the portrait.

## 1.6 (December 13, 2026)

Everything that changed since 1.5. A 1.5 client can't join a 1.6 server (or the other way round): update both.

### More moves for every power

- **Seventeen powers get three new moves each**, 51 in all. In each branch of a power's skill tree, the passive that
  only made one move bigger has left the tree and becomes that move's **Rank III reward** (earned by using the move 75
  times), and a new active takes its place. No existing active was removed. Skill points spent on a passive that moved
  are refunded. A move's card shows its Rank III reward, and chat tells you when you earn it.
- Hydrokinesis, Power Amplification and Power Absorption get theirs in a later update. Empathic Mimicry keeps its own
  way of borrowing moves.

| Power | New moves | Passives that became Rank III rewards (on the move they enlarged) |
| --- | --- | --- |
| Cryokinesis | Frost Wheel, Floe Step, Permafrost | Double Weave (Rime Loom), Sterile Ice (Stillheart Cocoon), Long Winter (Brittle Constellation) |
| Electrokinesis | Opposites Attract, Circuit Breaker, Blue Jet | Live Wire (Circuit Thread), Insulated Roots (Ground Sink), Closed Circuit (Arc Lattice) |
| Flight | Windbreak, Cutback, Wind Shear | Safe Harbor (Wind Sanctuary), Vector Control, Rising Pressure |
| Invisibility | Blindfold, Skipping Lens, Pressure Mine | Long Vanish (Vanishing Squad), Steady Disc (Force Disc), Tight Seal |
| Matter Assembly | Felled Span, Round Trip, Breakaway | Buttressed Corners (Barricade), Recall Angle (Shard Lance), Clean Exit (Folded Shelter) |
| Geokinesis | Rockfall, Landslip, Burrowing Fang | Shatterpoint, Set in Stone, Uproot |
| Pyrokinesis | Flashover, Searing Glare, Wingbeat | Long Fuse (Ember Mine), Furnace (Flame Palm), Thaw (Fire Shepherd) |
| Quake | Liquefaction, Shake Loose, Skipping Stone | Short Fuse (Fault Script), Counter Balance (Counterforce), Wider Incision (Surgical Fracture) |
| Induced Radioactivity | Blowback, Fuel Rod, Quarantine | Focused Beam (Meltdown Beam), Power Transfer (Reactor Core), Second Leap (Pulse) |
| Regeneration | In Harm's Way, No Holding Back, Pass It On | Martyr's Grace (Take the Wound), Thick Skin (Adaptation), Field Medic (Revive) |
| Shapeshifting | Empty Skin, Feral Hand, Pecking Order | Hollow Crowd (Decoy), Apex and Long Con (Morph) |
| Sonic Resonance | Supersonic, Slapback, Counterpoint | Wider Shatter (Shatter Note), Siren Song (Note), Long Silence (Quiet Zone) |
| Superspeed | Special Delivery, Delayed Reaction, Close Call | Lingering Mirage (Speed Mirage), Charged Throw (Lightning Throw), Long Perception (Perception) |
| Telekinesis | Flick, Knock Heads, Hand over Hand | Pinned Together, Five at Once (Juggle), Raise the Party (Levitate) |
| Telepathy | Own Worst Enemy, Saw It Coming, Daydream | Silver Tongue (Persuasion), Deep Read (Memory Walk), Shared Senses (Hive Link) |
| Space-Time Manipulation | Stopped Clock, Shortcut, Take It Back | Held Volley (Stasis Seal), Long Edge (Moment's Edge), Wider Era (Fast Forward) |
| Vibe | Kickback, Wrong Door, Same Wavelength | Backscatter (Breach Guard), Wayfarer (Breach), Deep Read (Read the Vibe) |

### The way back

- **Hiro's sword takes a Space-Time owner into the past.** Hold the sword and press Freeze (Shift + H) in a quiet
  moment: the first time, the sword pulls you back; after that, hold Freeze for two seconds. You land in Odessa in the
  instant before Sylar runs Peter through, held still. Your team comes with you (or up to two other players at random
  if you are on no team); everyone is warned three seconds ahead and can crouch to stay behind.
- **Watch the moment play,** including your own earlier visit walking up the avenue. Through the breach you can see
  your past self in the stasis hall. Don't touch it. Ted's blast still burns if you walk into its dust.
- **Hold the moment.** After the stab, the Space-Time owner kneels and holds time still, draining stamina. The grip
  slips each time the bar falls past a fifth, and the blast creeps a block closer. When the hold gives out, the dust
  comes and everyone goes home.
- **The second Sylar fight.** While the moment is held, the real Sylar fights everyone else across the frozen city in
  three phases, from the breach down the avenue to Primatech Paper. Every move is marked in brass on the ground before
  it lands. He goes for the holder with a brass line you can cut, fights from the rooftops, and can be crashed into
  walls or under hanging wreckage. Each time he reels, the holder gets 8% of their bar back. Fallen players drop to
  one knee and can be lifted by a friend. Whatever he breaks in the city is put back afterwards.
- Logging out, the server stopping or the Space-Time owner leaving brings everyone home safely.
- **Powers work in the Sylar fight.** Everyone's powers, the holder's included, work from the moment Sylar turns on you;
  only slowing or stopping time is off, since time is already stopped. Before that, while the moment plays, powers rest.
- **The holder fights too.** On their feet the hold drains their stamina (a full bar in about 36 seconds); kneeling
  anywhere refills it (empty to full in about 30 seconds) instead of draining it. They're told to kneel when the bar runs
  low, and a standing holder goes with the fight when it moves. The holder no longer ends up over-exerted (weak and
  unable to heal or eat) just from holding.
- **Trying again is clearer.** Coming home with Sylar still standing tells the Space-Time owner how to go back (hold
  Freeze two seconds with Hiro's sword), and a hold that can't pull now says why instead of doing nothing.
- **A team of three or more goes back three strong or not at all:** at least three of the team must be online and
  going for the trip to start.

### Bosses

- **The Wither revamp.** The Ossuary now comes apart as the fight goes on: each phase drops sections of the wall into
  the breach, brings ribs down as new cover and cracks the floor. Two new moves use the broken room:
  - **Undertow** (from Broken Vessel): the Wither digs in with its back to a gap in the wall and the breach drags the
    whole room toward it. White outlines show the still air behind every pillar and fallen rib.
  - **Vaultfall** (Critical Mass): it hooks one of the vault's four bare ribs and pulls it down across the floor, along
    a marked band. The fallen rib flattens the pillars it lands on, costing the room cover.
  - Falling off the floor costs a fifth of your health and puts you back at the way in.

### Powers

- **Vibe reworked to look like vibrations, not blue lightning.** Every effect is drawn as standing waves, rings and
  the figures sand makes on a struck plate, and every cast goes through four beats: the note is found, the pitch climbs,
  it breaks, it rings down. A breach's rim is a standing wave. A struck foe shivers as two ghostly doubles. All 21
  gestures move the whole body. A held blast's pulses now hit when their ring arrives, not instantly.
- **Empathic Mimicry: copied moves open by the copied set's own level.** An empath with a copied power no longer waits
  a whole tier late for moves that open at a later level (like Between Seconds' speeds, Freeze and Group Teleport),
  and copies now run a tier below their set instead of at the empath's own level. A copied Hydrokinesis refills its
  Water in rain and water; a copied Shapeshifting remembers forms across set switches.
- **Space-Time: Shift + scroll changes slowed time's speed.** A plain scroll turns your hotbar again while Between
  Seconds is held.
- **Spatial Anchor reaches further as you level up:** 512 blocks to start, 768 from Power Level 6, 1,024 from 10,
  1,536 from 15 and 2,048 at 20.
- **Spatial Anchor crosses dimensions from Power Level 10.** Recall takes you, and your companions, to the anchor you
  planted most recently, in any world: Overworld, Nether or End. Below Level 10 each world's anchor still works only in
  its own world.
- Spatial Anchor's refusal now says which problem it is: too far away, or blocked or unsafe. It no longer mentions
  unloaded places, which stopped being a problem when the anchor began loading its own destination.

### Interface and servers

- **The HUD makes room for other mods.** The stamina bar sits in the row above the hunger bar, and other bars (air,
  horse hearts, Iron's Spells' mana) stack above it instead of covering it. FTB Ultimine's panel and Simple Voice
  Chat's group heads move below the ability keys. **Effects Settings → Ability keys** moves the keys if another mod
  draws in that corner.
- **Discord link.** A server can show its player count in Discord through a bot its owner creates: the bot's status
  ("3/20 players online") and, optionally, a voice channel's name. It works on dedicated servers and on worlds opened
  to LAN or Essential. Set up in `config/heroesevolved-discord.toml`; operators get a Discord row in the admin console
  and `/heroesevolved discord`. See [docs/discord.md](docs/discord.md).

### Fixes

- **Hostage camps are built on the ground, not on top of trees.** A camp in woodland was sometimes pitched on the
  leaves of the canopy. It now finds the soil under the trees, and a tree or canopy over the yard rules a spot out.
- **Meteors break through frozen lakes and oceans.** A meteor landing on ice over water used to dig a crater and spread
  dirt and rock over the ice, which was left floating when the ice melted. Now the ice breaks, the meteorite sinks to
  the bottom, and rubble from a landing nearby never comes down on frozen water.
- A copied quick-punch breach opens at the copied power's speed, not the empath's own.

## 1.5 (December 10, 2026)

Everything that changed since 1.4. A 1.4 client can't join a 1.5 server (or the other way round): update both.

### Power combos

- **Finishers are gone; two-player combos replace them.** When two players' powers fit, either one presses C on a
  glowing foe and the other answers within 8 seconds. Each costs 20 stamina, needs Power Level 3 and shares a
  60-second cooldown ring. Shift+C turns combos on and off.
- **Twenty-six combos**, each drawn by both powers' own art:
  - Thousand Thunders (Space-Time + Electro), Live Water (Hydro + Electro), Thermal Shock (Cryo + Pyro), Comet
    (Telekinesis + Pyro).
  - Ice Age (Space-Time + Cryo), Ice Storm (Cryo + Electro), Snowslide (Vibe + Cryo), Elsewhen (Vibe + Space-Time),
    Stormgate (Vibe + Electro).
  - Glass Choir (Cryo + Sonic), Railgun (Matter Assembly + Electro), Synapse (Telepathy + Electro), Endless Fall
    (Vibe + Flight), Many Doors (Vibe + Superspeed).
  - Firewhirl (Superspeed + Pyro), Eruption (Geokinesis + Pyro), Jawbreaker (Geokinesis + Quake), Drop Hammer
    (Matter Assembly + Quake), Earthfall (Flight + Quake).
  - Echo Chamber (Invisibility + Sonic), Containment (Invisibility + Radioactivity), War Horn (Amplification + Sonic).
  - Ground Zero (Regeneration + Radioactivity), Bottled Sun (Superspeed + Radioactivity).
  - Worst Fear (Telepathy + Shapeshifting), Overclock (Amplification + Superspeed).
- **Combos work on big bosses.** The Ender Dragon, the Wither and the Warden can be combo'd; reach is measured to the
  nearest part of the body, so a dragon's head counts.
- The Guide's combat chapter lists your own power's combos and partners.

### Powers

- **Electrokinesis reworked.** Every effect is drawn as real lightning (a stepped leader, the bright return stroke,
  re-strikes, an afterglow) and every hit lands as the drawing reaches it. Ball Lightning is slung sidearm and flies
  home with 10 Charge if it hits nobody. Thunderstrike's warning is the leader coming down. All 22 gestures move the
  whole body, with matching first-person hands. Costs and cooldowns are unchanged.
- **Electro current runs through water.** A shock that ends in water spreads through up to 24 blocks of connected
  water to every foe in it. Friends are spared; a caster standing in the same water takes half as a jolt.
- **Electro Charge:** past 50 Charge, the next other ability you cast drinks it for up to +50% power.
- **Pyrokinesis burns in animated pixel flames,** ember and blue, from fists to the Phoenix. Blue fire gives off no
  smoke.
- **Pyrokinesis always lands.** It has its own damage type, so Fire Resistance, a server with fire damage turned off,
  fire-proof gear from other mods and another pyrokinetic no longer stop it. Armour still applies.
- **Space-Time:** H now holds three speeds of slowed time (Slow from Level 1, Slower from 3, Slowest from 5); the
  mouse wheel moves between them. Shift+H from Level 6 is Freeze, and Shift+H while slowed stops time outright.
  **Z is the new Trade Places:** swap with a creature or player you look at within 32 blocks. Bosses can't be moved.
- **Every effect follows bent time.** In slowed or stopped time, set pieces, particles, lightning and ice hang or crawl
  with the field. Players held in stopped time can't strike, shoot or use anything.
- **Forward lunges in every fighting style.** Movement (Left Alt) + Forward throws your style's dodge forward to close
  on a foe. Its cooldown is 5 seconds at Power Level 1, falling to 1.5 seconds by Level 15.
- **Rank badges on every move.** A bronze, silver or gold numeral on each key, in the Loadout, the key slots and the
  Build page, with a line filling toward the next Rank.
- Renamed so no power has two things with one name: the Space-Time Defense Super is Lifeline, the Invisibility
  Defense Super is Mirror Skin, the Stormbreaker passive is Dead Calm and the Ice Skater counter is Hard Freeze.

### Bosses, Sylar and the Wither

- **Three lives and the last light.** Each player has three lives against the Wither and three in the finale, ever,
  shown as your face under the ability tiles. The third death is the last light: a blast that takes 15% of the boss
  and supercharges allies within 48 blocks.
- **The Asylum.** After the last light, Hiro guides you through eight trials in a dimension of its own, and you come
  home with your items but no power, levels or skills.
- **The Wither speaks** six lines behind a wall of light before it fights, and can't be hurt until it finishes. Its
  first defeat scatters its light: from then on some zombies, skeletons and kin spawn with a power.
- **Sylar in a friend's face** walks, mines and types like them, asks for things (a gift counts as him studying you)
  and speaks in a consenting friend's recorded voice.
- **The Ultimatum,** a new event: Sylar names a village and claims he left a device there or collared a villager. Get
  there in time and undo it, carry it clear, drown it, dampen it or shock it. Sometimes he lied.

### Villages and the world

- **Village mayors.** Each village has one, in a crimson sash. After a save, the mayor thanks the hero in person and
  offers a reward; the one who ended the trouble picks from a better tier. Works with Minecraft Comes Alive.
- **Golden hero statues.** A village's second save casts the hero in gold, in their power's signature pose, with a
  plaque. While it stands every trader there gives that hero a fifth off.
- **Eclipse Calendar:** craft it from paper, a clock and an ink sac and hang it on a wall. It shows the day, the moon
  and how long until the Eclipse; a comparator reads it.
- Distress calls reach farther: incidents start up to 1,280 blocks out and calls reach 1,536.
- Renegades fight smarter: they move into range, circle, give up on foes they can't reach, and tear holes in houses
  that are mended after the siege. A waking gift turns renegade one time in four (was half).
- Regeneration guardians go down and get back up.
- Every villager the Company catches is held in a camp cell; freed without a gift, they ask to be walked to the
  nearest town. A villager carried into a town moves in at once.
- Empty towns stay off the radio. `/radio silence`, and a quieter, shorter SOS.

### Gear and machines

- **Eclipse armour:** Helix Plates laid over netherite at the Suit Fabricator. Under the open sky in totality it fills
  with corona light, which soaks damage before your health. Charged with the cuirass (which now needs a Nether Star),
  it adds up to +25% max stamina and +15% to power hits.
- **Ability Dampener priced for a power plant:** 2,000 to 20,000 FE/t at 4 to 16 blocks.
- **Dampener Range Upgrades:** up to three, for 24, 32 and 48-block fields (60,000, 150,000 and 500,000 FE/t).
- The Synthesis Station is now crafted round a Nether Star.
- **Haitian's necklace** quiets everyone within 16 blocks and shows on the chest.
- **Hiro's sword** is redrawn as a katana: black wrapped grip, eight-sided guard, curved blade with a temper line.

### Guidance

- **The Gifts,** a second part of *Activating Evolution*: a chapter for each power and a catalogue of its abilities,
  paths, Signatures, Supers and combos. The Field Notes are brought up to date.
- **The Journal's Objectives:** twenty things worth doing, with a HUD tracker and rewards you claim once.
- **FTB Quests:** with it installed, the server adds a Heroes Evolved chapter that pays the same rewards.

### Admin

- Giving a player a new power frees the one they had before, so it can be handed out again.
- New console rows and commands for mayors and statues, lives and the Asylum, the Wither's hard mode, Sylar's friend
  and Ultimatum events, Eclipse armour and Objectives.

### Fixes

- Read the Vibe's ghosts keep the look they had when the memory was made.
- Skipping time past an Eclipse no longer loses it: it comes at the next noon.
- Cuffs work after a relog, and dying while downed or cuffed always ends it on every screen.
- A frozen player no longer rubber-bands on their own screen.
- The frequency wheel asks a second click before re-tuning or forgetting a slot.
- Anyone can cross an open breach. A vision is walked as a hidden ghost, not a spectator under the ground.
- Agents and Sylar arrive from open ground and talk only face to face.
- Live Current no longer vanishes when it locks onto a mob.
- Wither-touched monsters despawn like their own kind.
- A long player name no longer disconnects players watching a Vibe echo.
- Raid pylons can no longer be fed, emptied or switched off without breaking them.
- Combos can't start during a Super, and their cooldown survives a relog.
- The Meteor Radar keeps its sweep and alarms on reload.
- Docs and skill descriptions now match what the game does.
