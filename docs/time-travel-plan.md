# Time travel as a story event: the plan so far

**Status: being built (December 2026). Build steps 1 to 5 are built (see "Build order"); the rest is not. The next
thing to build is Peter ("Next to build: Peter", just below).** **Decided** means the user chose it. **Decided in
detail** was proposed and then approved by the user as a whole (December 11, 2026). Lines marked as drafts can still
be reworded. **Open** is not decided yet. When something is built, move it into the player doc and the agent notes,
and take its line off [todo.md](todo.md).

## Peter (built, December 13, 2026)

**Built** (`time/wayback/WayBackPeter`, `story/companion/`; the player's page is [peter.md](peter.md)). Sylar kneels
and folds away, the hold goes calm, the thread leads to Peter, the holder's touch starts his talk with the loophole,
everyone votes in the box, and a taken Peter comes home, talks like a townsperson, follows, waits, goes home, takes a
bed and fights beside his leader. Still to come from steps 9 and 10 below: guarding his bed, sleeping, crossing
portals, his bed as a spawn point, and Claire's lead (step 11). The scope as it was decided, kept for reference:

- **All it needs:** Peter's talk in the dialogue box, the vote to leave him (as he asks) or take him anyway, and, if he
  is taken, Peter at home as an NPC you can talk to and who follows one of you.
- **Where it hooks in:** where Sylar is beaten today. Instead of going home, everyone goes to Peter at the breach
  ("Peter" below: the thread of light, bringing him in by touch). Sylar's pin, his talk and vote, the kill loop and the
  half-bar cost (build steps 6 to 8) stay later; until they are built, Sylar kneels and fades as he does now, and the
  Peter scene follows.
- **The talk:** Peter asks who they are and tells them not to save him: everything after would change, a butterfly
  effect (as in "Peter" below). **The players answer with the loophole:** taking him changes nothing, because between
  this night and the present he doesn't exist anywhere. He died here; nobody in all those years ever saw him alive.
  Lift him out of this second and no one downstream ever misses him. The Space-Time owner picks that reply; Peter
  weighs it (a draft):
  1. *"You don't understand. If I leave this street, everything after it..."*
  2. (You) **"Nothing after it has you in it. You died here. Nobody saw you again, ever. Take you out of this second and
     nothing downstream ever notices."**
  3. *"...A loophole. You came all this way for a loophole."*
  4. *"I still think you should leave me. But it's your call. It was always going to be."*
- **The vote:** everyone in the party gets **Let Peter die** (do as he asked) and **Take Peter with you** (the
  loophole). Twenty seconds; most votes win; a tie goes to the Space-Time owner. Left, he gives his last words about
  Claire ("Peter's lines" below), the holder lets go and everyone goes home ahead of the dust. Taken, everyone goes
  home together with him.
- **Why he lives:** Peter has Claire's ability (he picked it up from her, as an empath), so the sword wound heals. What
  he could never come back from is the blast itself: had the dust reached him there would be nothing left to heal,
  which is why he has to be pulled out of that second, not just patched up there. He lands pale and bandaged, on his
  feet after a short fade.
- **Peter at home, like a townsperson in a big RPG:** right-click him at any time and the dialogue box opens (never
  chat). Anyone can say hello; **the allies who helped him** (the party that took him, and players allied to any of
  them, `Allies.allied`) get the full talk: how he is, that night, Claire (and where she is: the drawing, the bone room,
  the second page), and **Follow me / Wait here / Go home**. He follows one of them at a time, whoever asked last;
  first, the Space-Time owner who held him through the jump.
- **He can't be lost:** a saved entity, one per world, never despawns; beaten, he heals (Claire's ability) and gets up
  again rather than dying. His home and bed, guarding it, fighting beside you and crossing portals (steps 10, 15 and
  16 below) can come in this build or after it; the talk and following can't wait.
- **Settled for this build (the user, December 13, 2026):**
  - **The vote is in the dialogue box:** when the talk ends, every player's box shows **Let Peter die** and **Take
    Peter with you**, with the twenty-second countdown and the tally. Nothing goes to chat.
  - **A simple home:** **Follow me / Wait here / Go home**. Until someone shows him a bed, home is where he landed.
    Once they do, the bed is home. Beaten or left alone, he goes back there. Guarding it, sleeping at night and
    crossing portals wait for step 10.
  - **Basic fighting:** a guardian's AI that goes for hostile mobs near his leader with a few gifted-mob casts. Step
    16 (Mimicry picking by `BossLocks.key` and `Danger.answers`) reworks it later.
- **Done when:** the scene plays after Sylar kneels, both votes work in multiplayer, a taken Peter follows and talks in
  the Overworld through the dialogue box, with the Guide, the admin console (where he is, who leads him, send home,
  reset), JEI and Jade, game tests and photographs.

## Why

Time travel is central to Heroes, and the mod has lost most of it:

- **Walk the Past**, Space-Time's old V (record an area, then visit it with echoes), was deleted in December 2026 to
  make room for The Other You (`4a84ad71`). It stays gone.
- **The Avenue at 6:14** and **Night Three** lost their way in (Hiro's key from the Hourglass Annex) when The Last
  Signal replaced the Annex, and all three were retired in December 2026 (`story/RetiredEpisodes` brings home anyone a
  save leaves inside). Their saves, `AvenueData` and `NightThreeData`, still change Sylar's Collection.

Time travel comes back as a story event: a trip to a fixed moment that you play, and that changes the present.

## Decided

- **Not an ability.** Walk the Past stays gone. Going back is a story event.
- **The key: a Space-Time owner holding Hiro's sword.** There is one sword per world, won in the first duel with Sylar
  ([relics.md](relics.md)); whoever won it can hand it to the Space-Time owner.
- **The trigger.** The next time that player tries to stop time (Freeze, Shift + H), time doesn't stop: the sword pulls
  them into the past instead.
- **Going back again.** From then on, whenever the Space-Time owner holds the sword, they can choose to go back, at any
  time.
- **The party: no minimum.** The traveller folds to each of their allies online (their hero team, `Allies.allied`) and
  brings them along. If the traveller isn't on a team, up to two other players online are taken at random. Nobody else
  has to be online: a Space-Time owner can go alone.
- **Where: the Last Day's ending, the instant before Sylar runs Peter through.** It is the frame the Space-Time
  awakening vision holds still in its first act ([time-manipulation-intro.md](time-manipulation-intro.md)), and the
  stab at 41 s in the Last Day's ending film ([the-last-day.md](the-last-day.md), "What it cost").
- **You watch your earlier visit.** The awakening vision's first act took place in this same frozen moment. So the trip
  shows the past version of the Space-Time owner and the allies on their team walking up to Sylar while time is frozen
  and reaching for the sword. Then they teleport out, the way the vision threw everyone back to Ted's side.
- **Peter's death is fixed.** Sylar stabs him anyway.
- **Time stays stopped.** In the film, time comes back at 49 s and the dust takes them both. Here it doesn't: the
  Space-Time player holds it, down on one knee the way Peter knelt to hold the blast back. Their stamina drains the
  whole time, and they can use their powers only as far as that stamina goes.
- **Everyone else fights Sylar.** This is the second Sylar fight: the duel on open ground is the first, the End
  ([the-living-seal.md](the-living-seal.md)) the last.
- **He knows you,** as he did on the Last Day, when his power closed on your throat in the street and he said
  *"You..."*. He isn't meeting strangers.
- **The fight is explosive, large and hard.** It spreads through a large part of the city, and Sylar switches between
  several abilities.
- **Nobody dies.** A player who would die falls to one knee instead, and isn't sent to respawn.
- **All down, and the Space-Time player takes everyone back,** with a line in chat: *Not this time... have to go back
  and try again...*
- **Sylar has a great AI, and you can beat him.** At one hit left his health stops falling, and only the Space-Time
  owner can finish him, with the sword.
- **The finish is a cutscene with dialogue:** the Space-Time owner has him pinned, the sword at his throat. He warns
  them that killing him will change their future: he knows they are from the future, and he knows he would have
  teleported out before the blast reached him.
- **Everyone there votes: kill Sylar, or let him live.**
- **Let him live, and he reads the Space-Time owner's abilities** and teleports away, with a few lines of his own.
- **Kill him, and time pushes back** (the butterfly effect). The Space-Time owner takes his head. Before they can go
  back, one or two of the others start to disintegrate: time wiping them out to restore the balance. The Space-Time
  owner is unharmed, and chat reads *Your friends disappear before your eyes... Sylar was right.. quickly go back and
  stop yourself.*
- **The friends who disappear spectate the Space-Time owner,** and they are brought into the cinematic when the
  Space-Time owner goes back, so they see what happens.
- **They are forced back to the pin.** It plays as a recording: everyone round Sylar, the Space-Time owner's sword at his
  throat. Before the swing comes all the way back, the Space-Time owner tells themselves to stop. The future one
  flickers and fades away. Sylar smiles, says *"See? The butterflies are the ones you have to worry about,"* and
  teleports away.
- **The view switches to their past self** as the future one fades: they collapse to one knee with the effects of a
  spent bar, and force themselves on.
- **The cost:** half of the Space-Time owner's stamina bar is gone, and shows as gone on the bar, while they recover for
  two Minecraft days.
- **Either way, everyone then goes to check on Peter,** still frozen where time stopped. The Space-Time owner, as weak
  as they are, right-clicks him to bring him into the stopped time.
- **Peter asks who they are,** and once he knows, tells them not to save him: it would erase everything, a butterfly
  effect.
- **Everyone votes on Peter too:** listen to him and leave him (**Let Peter die**), or **Take Peter with you**.
- **Take him, and everyone goes back to the present together,** where he is patched up, bandages wrapped round his
  chest. He asks for a player's bed: it becomes his home and his spawn point, and he guards it, keeping a home much as
  villagers do.
- **The next story event is finding Claire, and Peter points the way either way.** A week before the Last Day he drew,
  in a dream, where Claire might go, with an ability he had picked up. Left behind, he tells everyone in the dialogue
  box before the end. Brought home, you can talk to him whenever you like (natural conversation) and ask him about
  Claire.
- **Peter's drawing shows Claire trapped in the Wither's dimension,** the Ossuary, and he describes it.
- **The Wither has her.** Sylar trapped her there with it, and it life-steals from her: she heals without end, so she
  is a source of unlimited regeneration for it.
- **The Wither's fight and its lines change** to have Claire in them.
- **Peter drew it with Isaac Mendez's power,** the painter of the future whose paintings are found in the world.
  Peter, an empath, had picked it up.
- **Why Sylar knows you on the Last Day:** he met you in the awakening's frozen moment, when the Space-Time owner took
  you and your team back and you reached for his sword, and he threw you all back.
- **The avenue (Theresa) stays,** as a later trip.
- **The Vibe user sees it coming.** The next time the Vibe user logs in on the new version, after a few minutes, they
  get a vision: themselves, the Space-Time player and one more (a teammate, or a random player if there is no team)
  standing in front of Sylar, frozen time behind them, the sword in Sylar's hand.

## Decided in detail

### The Vibe vision

- **It is one of Vibe's own visions of the future** ([vibe.md](vibe.md), "Visions"): the viber leaves their body for ten
  seconds in the cold blue world, tinted violet as Vibe's visions of the future are, unseen, free to walk round within
  24 blocks, and **Shift + any power key** brings them back. What's new is where: the frozen city, not somewhere in their
  own world.
- **It shows the instant of arrival,** before the stab, which is why all three are on their feet: Peter on one knee
  holding the blast, the breach open behind him, Sylar at his back with the sword drawn, and the three of them facing
  him.
- **The pull keeps the vision's promise.** When the Space-Time owner goes back, the Vibe user is in the party if
  they are online and free, and so is the third person the vision showed, when they can be taken.
- It comes once per Vibe owner, waits for a quiet moment (the rules below), and only comes in a world that has a
  Space-Time owner.
- **A Vibe owner who awakens later** gets it a few minutes after their awakening, but only if the trip hasn't happened
  yet in their world.

### Getting there

- **The pull waits for a quiet moment,** with the future-self warning's rules (`story/future/FutureWarning`): no recent
  combat, boss arena, story scene, pod or passenger seat, and Overworld only. Until then Freeze works as usual. A Freeze
  the sword takes is not charged.
- **Going back again: hold Freeze for two seconds with the sword in hand.** A tap is still Freeze, so a sword drawn in a
  fight never turns Freeze into a trip. A ring fills round the sword while you hold. (Rewind's tap and hold on one key,
  `time/TimeRewindDial`, is the pattern.) Who is taken is worked out the same way every time.
- **Sylar is beaten there once a world** (December 2026). After a trip comes home with him beaten, the sword never pulls
  again; a hold says the moment is finished. The admin console can still start a trip, and its Reset opens it again.
- **Each person taken gets a three-second warning** (a violet seam behind them and a chime) and can crouch to stay
  behind. Nobody dead, spectating, in an arena, in a boss fight or in a story scene is taken.
- **Everyone returns where they were taken from,** with the vision's return tickets, and loses nothing.

### The moment, beat by beat

1. **They arrive in the held frame,** which the Space-Time owner has seen in their awakening and the Vibe user in their
   vision. They land at a corner a block east of the avenue, south of the City Market (36.5, 74 in Odessa: the user
   chose it in play, December 2026), with the breach, Sylar and the held blast in view up the cross street, and walk up
   to watch.
2. **Their earlier visit plays out.** Up the avenue, south of the market, where the awakening vision arrived, the past
   Space-Time owner and their teammates appear and walk up to Sylar, as everyone did in the vision's first act.
3. **They reach for the sword.** At his elbow they close round his sword hand: a flash, and they are gone, thrown back
   to Ted's side minutes earlier, where the vision's second act begins.
4. **The sword goes in anyway.** The frame lurches and Sylar runs Peter through. You already tried to stop it, and it
   happened. One line in chat for the beat.
5. **Peter's hold breaks,** and the holder drops to one knee and catches it. Sylar turns, and he knows you: he has
   just thrown your earlier selves back, and he met you in the street before that.

- **Who appears in the earlier visit:** the Space-Time owner and the allies on their team. The game also marks everyone
  who went on the awakening vision (`PLAYER_SEEN_FUTURE_CITY`, set on each visitor), so it could show exactly those
  people instead.
- **They are a fixed replay.** They walk their path whatever happens, nothing stops them, and the rule about touching
  your past self applies to them as well.
- **The swimming world in the awakening now has a reason.** The world blurred the nearer you came to Sylar, worst at
  arm's length: two of you were in the same moment. While their earlier selves are near, the party feels a faint
  version of the same blur.
- **Sylar can move in stopped time** because he holds Hiro's sword, and the holder holds the same sword, 103 years
  older.
- **His life runs out of order.** In the day's own order the street comes first and the frozen moment last, yet the
  Sylar in the street already knows you from the frozen moment. A man who moves through stopped time with that sword,
  and who leaves this night through time, has lived it in a different order. Nobody explains it in game; *"You..."* is
  enough.

### Your past selves: yes

Every player was there: on the Last Day they ran for the bunker, and at the moment of the stab they stand in the stasis
hall, watching through the breach. So **each player's past self is in the hall, frozen** with the others: Claire
screaming in Noah's arms, Odessa's people along the walls.

- **Where:** in rows down the aisle, turned to the breach, where the film stands the watchers.
  The breach is open and the hall shows through it, but **nobody goes through** (the user, December 2026: "The breach
  and inside the bunker needs to be seen as well, but you cannot go through it"): it turns travellers back onto the
  street. Your past self is seen, not visited.
- **Who:** every player in the party. The story says every player was there, even one whose world began before the Last
  Day existed, so nobody is left out.
- **Sylar sees both.** He knows you from the street, and you are in front of him and behind the breach at once: a line
  for that.
- **One rule: don't touch your past self.** In stopped time a touch brings someone in. Right-clicking your own past
  self makes the whole frozen city lurch and costs the holder a large piece of their grip, with a warning in chat.
- **How it is built:** `StoryActorEntity.doubleOf(uuid, name)` already draws a given player's own skin and name on an
  actor (Vibe's visions and the future-self warning use it). The film places its watchers in rows down the aisle
  (`story/prologue/LastDayFinale`, `PrologueService.watchersCentre`); the hall itself is `BunkerLayout.Scene.HALL`.
  The double holds a frozen, watching pose; actors have no goals, so they stay put.

### The holder

- **They kneel at the breach.** Their stamina drains the whole time, every power they use comes out of the same bar,
  and standing up to fight costs more.
- **A full bar holds about a minute and a half on its own;** the fighters buy the rest (each stagger gives some back).
  It needs its own drain, slower than Still World's (which holds 8 to 19 seconds on a full bar), set in
  `tools/balance.py`.
- **Their grip shows in the frozen blast.** Each time it slips, the wall of dust and the fireball over ground zero
  shudder and lurch forward a little, and everything hanging in the air trembles. Late in a long fight the dust has
  swallowed the streets nearest the breach.
- **The hold ends** when the holder's body gives out (past an empty bar it over-exerts, as any held power does) or when
  Sylar gets a killing blow on the holder. Then time runs: everyone goes back, as on a loss.

### The fight

**The arena is the frozen city:** debris hanging in the air, people caught mid-step, glass bursting from windows, the
fireball over ground zero. While time holds you can walk anywhere in the city but into the frozen blast: its dust still
burns (the user, December 2026: "we need to be able to move around the city. just not into the explosion, it will start
to burn if we attempt to go into that"). So the fight runs away from it, south from the breach to Primatech:

| Phase | Where | Sylar | The fighters |
| --- | --- | --- | --- |
| 1 (100–67%) | The breach and the market | Tests you with his gifts one after another, tears frozen debris out of the air and throws it, steps out of black smoke behind you | Learn him and hurt him |
| 2 (67–33%) | Down the avenue and over its rooftops | Goes for the kneeling holder, marked by a brass line from his hand to them. Flies between roofs and throws you through buildings | Drag him away: the further he is from the breach, the safer the hold |
| 3 (33–0%) | Primatech Paper's forecourt, where the evening began | Fights for his life: his gifts come faster and chain into each other, the Light if he saw it, and the frozen blast lurches closer each time the grip slips | Bring him to one hit |

- **His gifts that evening** are his Collection's ([sylar.md](sylar.md), "Moves"), except Claire's (he takes it three
  nights later, on Night Three) and Space-Time (he only gets it at the end, from the Space-Time owner): telekinesis (Hurl, Reel In), Arc Lattice,
  Icefall, Fault Line, Resonance, The Second Hand and Blur, and **The Light at 6:14** if he saw Ted's light on the
  avenue. He switches between them visibly: the brass schematic shows which gift he is drawing. They were built for his
  round hall (cases, dais, pillars), so each needs reworking for open streets (`SylarMoves`, `SylarGeometry`).
- **Explosive:** his blows break the frozen city (walls burst, frozen debris scatters), and `FractureCity.rebuild` puts
  it back after every attempt.
- **Hard:** Souls-like numbers, the per-hit and per-second caps, party scaling. Built to the bosses skill and its
  [fight-design.md](../.claude/skills/minecraft-bosses/references/fight-design.md): locks every power can answer,
  and every area hit telegraphed.
- **Down on one knee:** a fighter who would die drops to one knee and can't fight or use powers. A friend lifts them by
  standing beside them and holding use for three seconds, or the holder pulls them clear with Trade Places.
- **Everyone back:** when every fighter is down, or the hold ends, the holder takes everyone back. Each player lands
  where they were taken from, with everything they carried, and the chat line plays.

### Sylar's AI

- **Distance decides the move:** something for close, mid, far and up high, so there is no safe distance.
- **He reads the party:** he goes for whoever is weakest, for the holder in phase 2, for anyone standing still, and for
  whoever kneels to lift a friend.
- **He uses the frozen city:** frozen debris torn out of the air for cover and for shots, buildings between him and
  your aim, the rooftops when he is pressed.
- **He answers powers** ([sylar.md](sylar.md), "What each power does to him"): he catches shots (he already catches TaCZ
  rounds), steps out of a telegraphed hit in black smoke, and punishes the same trick used twice.
- **Feints and chains:** one move can break into another, but every hit still shows its telegraph first.
- **He tires:** after his biggest moves he is spent for a few seconds, as in his hall. That's the window.

### The fight as built in step 5 (December 12, 2026)

Built to the bosses skill and its fight-design; the code is `story/sylar/FrozenCity*` (the fight, its moves, its
geometry), Sylar's own entity in a new mode, and his brass schematics (`SylarArt`). What the player sees is in
[sylar.md](sylar.md), "The second fight: the frozen city"; the build notes are in
[agents/powers/time.md](agents/powers/time.md), "Sylar's second fight".

**The idea** is the Collection's: *he sees how it works*. Every telegraph is his brass schematic assembling and the move
lands as the last part seats. In stopped time he takes the moment itself apart: what hangs still in the air is his to
throw. Palette: his brass `#C8A050` and gilt `#FFD27A`, the hold's violet `#9B7BFF`, the dust's brown `#A08A74`.

**How it starts.** At the stab the film's Sylar hands over to the real one where he stands, sword in hand, and Peter
slides off the blade to the road. Sylar turns: *"You again. Twice in one evening."* The bar shows to every traveller.
Everyone may walk the city, but not into the frozen blast north of the breach: its dust burns and shoves you back out
(`WayBackDust`, at the edge the drawing holds it, `WayBackMoment.dustEdge`).

**The three places** (`FrozenCityGeometry`): the breach and the crossroads south of it; the avenue south of that,
between the walk-ups and the pre-war blocks, and their roofs; and the T in front of Primatech Paper, where the avenue
ends. Each phase keeps him within its own ground (he
steps back through black smoke if dragged too far). At each phase change he takes the fight with him: a ring of black
smoke closes round every fighter on their feet, and they step out of it round him at the next place.

| Phase | Health | Bar | Where | Locks (fight-design) | New moves |
| --- | --- | --- | --- | --- | --- |
| 1 | 100–67% | purple, *Sylar* | the breach and the crossroads | **the debris shell** (`SHIELD`), **Resonance** (`UNBLOCKABLE`), **the hanging wreckage** (`ROOM_WEAPON`) | Hiro's Blade, Torn from the Air, Hurl, Reel In, Arc Lattice, Icefall, Fault Line, Resonance, Black Smoke |
| 2 | 67–33% | red, *Sylar, for the holder* | the avenue and its roofs | **the line to the holder** (`SHIELD`), **the rooftops** (`OUT_OF_REACH`), **the Second Hand** (`UNBLOCKABLE`) | Reach for the Holder, Up on the Roofs, the Second Hand, Blur, Through the Wall |
| 3 | 33% to one hit | white, *Sylar, cornered* | Primatech's forecourt | **the Light at 6:14** (or **the Fireball's Breath** if he never saw Ted's light) (`UNBLOCKABLE`), **the shell again** (`SHIELD`), **the hanging wreckage** (`ROOM_WEAPON`) | the Light; everything faster, chaining |

**Every power has a strong answer in every phase** (from `combat/BossLocks`, the one table): every power holds a
`SHIELD` key, strong for all but Cryokinesis, Superspeed, Flight, Invisibility, Matter Assembly and Space-Time, who hold a
strong `UNBLOCKABLE` key; the rooftops add strong reach and bring-down answers for the movers in phase 2.

| Lock | What it is | How a power answers it | The slow answer | What answering pays |
| --- | --- | --- | --- | --- |
| The debris shell | after Torn from the Air, slabs torn from the air orbit him: he takes a quarter damage | hits count by `BossLocks.hitFactor` (strong keys 2.5×, plain weapons ½), aimed keys take 40% or 25% at once | hit it with anything | broken: a stagger, and the holder's bar refunded; unbroken after 10 s: he throws the slabs at everyone |
| Resonance / the Second Hand | a ring rolling out from him / a sheet of fire sweeping round him | a power used in the second before it reaches you (a dodge, a brace, a shield, stopped time, outlasting) takes none of it on a strong key, half on a good one | jump the ring; get outside the hand's reach | no damage |
| The hanging wreckage | slabs of the city hanging still over each place, trembling violet | lure him under one: a hit on him from a power with a `ROOM_WEAPON` key brings it down (hit keys count by `hitFactor`), or an aimed key use at the slab | hit him under it until it falls | it drops on him: a crash (2.75 s stagger, a tenth of his health through the caps, the holder refunded) |
| The line to the holder | Reach for the Holder: a brass line from his hand to the holder, filling over 3 s | hits on him count against it by `hitFactor`; aimed keys at him take 40% or 25% | a charged hit (breaks his concentration), dragging him more than 40 blocks off, or putting a building between them | cut: a stagger; landed: the holder's grip slips (a fifth of the bar) |
| The rooftops | he flies up onto a roof and fights from there for up to 8 s | reach him (flight, jets, speed, Skywalk); bring him down (aimed `BRING_DOWN` keys take 40% or 25%); hit him there (hit keys) | wait for him to come down | brought down: he falls and crashes |
| The Light at 6:14 | 3 s of rising light; everyone who can see him at the end is burned | as Resonance (dodge, brace, shields, stopped time, outlasting) | put a wall or a building between you and him | no damage |

**Moves** (ticks; every windup is exactly its mark's length, the same in every phase and for every party: phase 3 is
faster by its shorter rests and its chains instead). Damage is before armour, scaled by `BossScaling.blowScale` and
+15% a phase; 30% of each blow pierces armour.

| Move | Gift | Range | Windup and mark | What it does |
| --- | --- | --- | --- | --- |
| Hiro's Blade | the sword | close (≤ 4.5) | 14: a brass wedge on the road | a slash in a 100° wedge 4.5 blocks out: 10 |
| Black Smoke | his own | anyone kneeling to lift, anyone standing still, or a strong attack coming | 16: smoke gathers at the spot | he steps out of black smoke behind someone, and the Blade follows at once with its own 10-tick wedge |
| Torn from the Air | telekinesis | signature, phases 1 and 3 | 30: slabs fly in from the air | the debris shell (above) |
| Hurl | telekinesis | far (≥ 8) | 24: a ring at each fighter's feet | a slab from the air lands: 9 in 3 blocks |
| Reel In | telekinesis | high (3.5 up) or far (≥ 22) | 12: rings closing round them | pulled down in front of him: 4, slowed |
| Arc Lattice | Electrokinesis | mid to far | 24: a line through each fighter | forked lightning down it: 7 in 1.2 blocks |
| Icefall | Cryokinesis | anywhere | 28: a ring at each fighter | ice bursts up: 7 in 2.5 blocks, slowed |
| Fault Line | Quake | mid | 20: a crack toward a fighter | the road heaves: 8, thrown up |
| Resonance | Sonic | close to mid | 20: rings at his feet | a ring rolling out to 12 blocks: 6 (jump it) |
| Reach for the Holder | telekinesis on the moment | phase 2, the holder within 40 | 60: the brass line | the line (above) |
| Up on the Roofs | telekinesis | phase 2, pressed or every 25 s | 20: he crouches | he leaps to a roof near the avenue (the rooftops, above) |
| The Second Hand | Pyrokinesis | close to mid | 30: the hand's schematic and the way it turns | a sheet of fire a half turn round him, 4 to 12 blocks out: 7, burning |
| Blur | Superspeed | mid to far | 24: three dashes | three dashes through fighters: 6 each |
| Through the Wall | telekinesis | mid | 20: a line from him through someone | they are thrown 14 blocks along it: 6, and 8 more if a wall stops them; the wall bursts |
| The Light at 6:14 | Radiation (Ted's) | phase 3 | 60: light rising round him | 16 and a twentieth of their maximum health to all who can see him |
| The Fireball's Breath | the frozen blast | phase 3, if he never saw Ted's light | 60: the fireball brightens | the same, to all on the forecourt who can see the fireball over ground zero up the avenue |

**His AI** (`FrozenCityFight.choose`): distance picks the kind of move (close, mid, far, high), never the same move twice,
and a move's own cooldown. He picks whom: the weakest fighter, the holder in phase 2, anyone kneeling to lift a friend,
anyone standing still for 3 s. He answers: a strong blow coming (a fighter's windup within 6 blocks) sends him out
through black smoke one time in three; the same power landing on him three times in ten seconds is punished (his next
move goes to that fighter, faster). Phase 3 chains: two in five moves are followed by another after a quarter of a
second, each still with its whole mark.

**Weak windows:**
- **Skill:** a charged hit during a windup breaks his concentration: the move is gone and he reels for 2.25 s
  (+25% damage).
- **Rhythm:** after Torn from the Air, Through the Wall, the Light and Reach for the Holder he is spent for 2 s (+50%).
- **Room:** the hanging wreckage, and knocking him hard into a wall (a crash: 2.75 s).
- **Power:** an Ability Dampener round switches his gifts off for 5 s (telekinesis and the sword only); Telepathy's Read
  Mind shows his next move.
- **Every stagger and crash gives the holder back 8% of their bar** (`tools/balance.py`, `WAY_BACK_HOLD`).

**Numbers** (`FrozenCityGeometry`): 600 health for one fighter at Power Level 20, times `BossScaling.healthScale`
(70% to three times); no hit above 6% of it (at least 10), no more than 4% in a second; full damage within 24 blocks of
the attacker, none past 36; plain weapons do 60%; healing 5% a second after 10 quiet seconds with nobody within 48
blocks; in `c:bosses` as he already is. At one hit left (6%) his health stops falling: the pin (step 6). Until step 6 is
built, he goes down on one knee there and the holder takes everyone home.

**Down on one knee.** A fighter who would die drops to one knee instead (health 1), can't fight or use powers (the one
question, `Downed.downed`, now asks the fight too), and nothing hurts them. A friend lifts them by standing beside them
and holding use on them for 3 s (a violet ring fills round them), or the holder's Trade Places pulls them clear at once.
They stand with a quarter of their health. The holder never drops: a killing blow on them loses the hold (step 4).
When every fighter but a kneeling holder has been down for 3 s, the holder takes everyone back; a holder lifting
someone counts as on their feet, so a party of two isn't sent home the instant the friend drops.

**His blows break the city:** Through the Wall bursts the wall it stops at and a crash dents the wall he hits (the
wreckage shatters on him and leaves the road whole); every patch is put back with `FractureCity.rebuild` when everyone
goes home.

**Music:** his theme's three phase loops, its stinger at each change and its last chord at the end
(`client/sound/SylarMusic`, now in the frozen city too). His recorded theme replaces them when it is made.

**Lines that know you** (keys `story.heroesevolved.sylar.city.*`, through `SylarVoice`'s paced queue; warnings go to
the action bar): meeting you, a line for each of the 21 powers (new lines for the street) or for none, each phase, the
same trick three times, knocking someone down, a lift, the holder, the wreckage, the shell, the line, the roofs, a
crash, the Light and the Fireball's Breath, and his last words at the pin.

### The pin and the vote

- **At one hit left he drops to his knees** on Primatech's forecourt, and his health won't go lower. Blows from anyone else land
  but don't finish him.
- **Only the Space-Time owner gets the prompt** over him (**[C] Pin him**, the vision's Combo-key prompt). They are
  kneeling at the breach, across the city: for this one window, a fold to his side is free, and getting up still
  drains the hold, so it is the fight's last race.
- **The cutscene:** black bars close in. The Space-Time owner forces him down, the edge of Hiro's sword at his throat,
  and the others gather round. The dialogue box opens on Sylar. He knows them from the street. He has worked out that
  they come from the future (he has seen two of them in one moment). And he tells them what is true where they come
  from: he lived, gone before the blast ever touched him, so killing him here unmakes the world they came from. Draft
  lines are below.
- **The vote:** every player in the party gets two buttons, **Kill him** and **Let him live** (clickable in chat, like
  the Last Day's **[I'm ready]**). Twenty seconds; most votes win; a tie goes to the Space-Time owner, who holds the
  sword. One line in chat gives the result.
- **Let him live:** the Space-Time owner lifts the sword, and before they can step back he reads them. It is
  Appraisal, his signature in his hall: a ring under the Space-Time owner, a lens turning over them, their power's
  clock drawn in brass. Then he is gone in a violet fold, their own power and already his. Then the Peter scene.

### Sylar's lines (a draft)

In the dialogue box with his portrait, each line moving on by itself or clicked past.

**At the pin:**

1. *"You. The one from the street."*
2. *"You've reached for this sword before. I sent you back. And you came anyway."*
3. *"And there you are again, through that tear, watching. Two of you in one evening. You don't belong to tonight, do
   you?"*
4. *"You haven't aged a day, but you've come a long way. From after all this."*
5. *"Then you already know how tonight ends for me. I walk away. I was gone before the light ever touched me."*
6. *"So cut, if you like. Just remember that everything you have came after a night I lived through."*

**Spared, as he reads the Space-Time owner:**

1. *"Mercy. From someone who came all this way with a sword."*
2. *"Stay where you are. I only want to look."* (the ring and the lens)
3. *"Oh, that's beautiful. You don't hold time with your hands. You hold it in the space between one second and the
   next."*
4. *"Thank you. I'll take very good care of it."* (gone in a violet fold)

**After you stop yourself:** *"See? The butterflies are the ones you have to worry about."* (the user's line)

### Kill him: the loop

1. **The stroke.** The Space-Time owner swings. The camera cuts at the stroke and Sylar's body falls. Nothing is shown
   that a game like this shouldn't show.
2. **Time answers.** One or two of the others (one in a party of two or three, two in a party of four or more, chosen
   at random, never the Space-Time owner) start to come apart. Pieces of them flicker, fade and drift away in violet, the
   way the Last Day's film takes people in the dust, but pulled back through time instead of burned to ash. They watch
   it happen to themselves: their hands flicker and their view washes out.
   **Then they spectate the Space-Time owner.** Once they are gone, their view rides with the Space-Time owner, a little
   behind and above, until step 7. Their own body is hidden and held where it stood, and they can't act. The camera is
   moved at the end of `Camera.setup` (`TempestCamera`), never set onto the other player
   (`Minecraft.setCameraEntity` stops the local player moving and reporting).
3. **Chat, to the Space-Time owner:** *Your friends disappear before your eyes... Sylar was right.. quickly go back and
   stop yourself.*
4. **Forced back.** The world runs back, as the awakening's ending does (violet trails along everyone's paths), to the
   pin a few seconds before the stroke. The Space-Time owner stands a step off, as their own future self. The pin plays
   as a recording: their past self (their double) with the sword at Sylar's throat, and everyone round him as they
   really stood, taken from the client's pose tape. **Everyone in the party is in this cinematic:** the friends who
   faded go back with the Space-Time owner's view and see the recording, the stop, the fade and Sylar's smile; anyone
   who didn't fade watches it from where they stood.
5. **[C] Stop yourself.** The future self calls out (*"Stop!"* over their head), and the past self's swing halts
   before it comes all the way back. If nobody presses it within fifteen seconds, they call out anyway.
6. **The future self flickers and fades.** Sylar smiles: *"See? The butterflies are the ones you have to worry
   about."* As he says it, the lens passes once over the past Space-Time owner, so he leaves with their power this way
   too. He travels away.
7. **The view switches.** Under the flicker, the player is moved into their past self's place and the double is
   removed (the camera follows the player's own body, never another entity). They drop to one knee, the bar empty,
   with over-exertion's effects: the nosebleed, the swimming view. The friends who were fading stand whole where they
   stood, and their view comes back to their own eyes.
8. **On to Peter.** With Sylar gone the hold no longer drains, but the Space-Time owner is spent: slow, their view
   swimming. The thread of light leads everyone to Peter, as in the other branch ("Peter" below), and they go home
   after his vote. The half-bar cost starts when they land.

### The cost: half a bar for two days

- **Half of the Space-Time owner's stamina bar is gone** for two Minecraft days. The missing half stays on the bar,
  greyed and cracked, the way the Shanti strain's shrunken bar shows (`formula/ShantiService`).
- It is one more factor in `PlayerEnergyService.getMaximumEnergy`, where the Shanti strain and Eclipse armour already
  change the bar.
- The days are counted on the calendar, as the future-self warning's day is (sleeping moves it on). It survives death
  and logout. The Guide explains it, and the admin console shows it and can clear it.

### Peter

- **A thread of light** (the Last Day's guide) leads everyone back to the breach, where Peter is frozen on his knees,
  the wound through him.
- **The holder, barely standing,** right-clicks Peter, and the stopped time's touch brings him in, as Still World
  brings a companion in. Once Sylar is gone the hold stops draining, but the holder walks slowly and their view swims.
- **The dialogue box,** with Peter's worn portrait. The Space-Time owner leads and picks the replies; everyone else
  hears it. Peter met them minutes earlier in his own life (the awakening's second act, *"Did you save the guy down the
  street yet?"*), so he half knows the face. He asks who they are; they tell him; he tells them not to save him:
  everything after this would change, a butterfly effect. The lines are our own.
- **This scene is the same after either Sylar choice.** After the kill loop the Space-Time owner arrives spent and on
  one knee; after sparing him they arrive barely standing.
- **The vote,** as with Sylar: everyone gets **Let Peter die** (listen to him, and leave him) and **Take Peter with
  you**. Twenty seconds; most votes win; a tie goes to the Space-Time owner.
- **Let him die:** first his last words, in the dialogue box: Claire, and the drawing (lines below). Then the holder
  lets go, time runs, the dust takes the street, and everyone is pulled home just ahead of it.
- **Take him:** the holder keeps hold of him, and everyone goes home together, landing side by side round the
  Space-Time owner, with Peter. He goes down as they land; after a short fade he is on his feet again, pale and patched
  up, bandages wrapped round his chest under his shirt, torn where the sword went through.

### Peter in the present

- **His look:** his own skin, patched up: bandages wrapped round his chest, the shirt torn where the sword went
  through. Skins come from `tools/GenerateStoryActorTextures.java`.
- **He asks for a player's bed.** He follows whoever took him, as the Last Signal's sleepers do, until they show him
  one. "Whoever took him" is the Space-Time owner, who held him through the jump (decided, December 13, 2026: he must
  follow the right player); if they are offline, the next of the party who voted to take him, and he waits by the
  landing spot if none is on. He claims it, as a villager claims a bed: it is his home, and his spawn point.
- **He guards it:** he stays within about 24 blocks of it and fights hostile mobs and raiders that come near, the way
  he fights anywhere ("In a fight" below).
- **He lives there:** he sleeps in his bed at night. Right-click him and the dialogue box opens with things to ask him
  (lines below), Claire among them. Anyone can talk to him, not only the party. **Everything he says in the Overworld is
  in the dialogue box** (`story/dialogue/Dialogue`, his portrait, replies to pick), as a face-to-face talk is; never
  lines in chat (decided, December 13, 2026). Only a line he calls out to someone not facing him (a warning in a
  fight) may go to chat.
- **He can't be lost:** beaten, he wakes again in his bed, as a player respawns. He never despawns. There is one Peter
  per world.
- **If his bed is broken,** he asks to be led to another. He leaves players' blocks alone.
- **He follows you if you ask** ("Following: Peter and Claire" below).
- **He is where Claire's story starts:** ask him about her and he tells you about the drawing: the bone room, and the
  second page that shows how to open the way.
- He is a new saved entity (story actors are unsaved), shared with Claire ("Following: Peter and Claire" below).

### Peter's lines (a draft)

In the dialogue box with his portrait (worn on the street, bandaged at home). What he drew is the Ossuary, the Wither's
room, with Claire caged in it ("Claire in the Wither's cage" below). He has never seen it and doesn't know its name.

**His last words, if he is left:**

1. *"Okay. Okay. That's the right call."*
2. *"Listen. Claire is going to need someone. Not tonight. Later."*
3. *"A week ago I drew something in my sleep. I woke up with charcoal on my hands and a picture I didn't make."*
4. *"It was her. In a room made of bones, under ribs bigger than buildings, and above it a hole in the sky that kept
   falling away."*
5. *"She was in a cage, hung up over something with three heads. Every time it got hurt, it drank from her. And she
   healed. And it drank again."*
6. *"There was a second page. Three skulls on a cross of dark sand, and the air tearing open behind it."*
7. *"I never knew when it was. But if you're from after this... get her out of there."*

**If Claire is already free** (the world's first Wither fight came before the trip), lines 3 to 7 become: *"You found
her? In the bones? ... Then it wasn't the future I drew. It was what he was going to do."* At home, **Where would she
go?** becomes **We found her**, and he asks to see her.

**At home, things to ask him** (replies under his question, as Guynorman's box does):

| You ask | He says |
| --- | --- |
| **How are you holding up?** | *"Sore. Stitched. Alive, which I wasn't supposed to be."* Then: *"Every time I close my eyes I'm back on that street."* |
| **What happened to you that night?** | *"I tried to hold all of it back. The light, the dust. For a few seconds I thought I could."* Then: *"Then I felt the blade. Next thing I knew, you were standing over me."* |
| **Do you still think we shouldn't have brought you?** | *"Ask me in a year. If the world's still here, maybe you were right."* |
| **Tell me about Claire.** | *"She matters to me. More than I ever got to tell her."* Then the reply **Where would she go?** |
| **Where would she go?** | *"The week before the light, I drew something in my sleep. I'd picked up a gift from a painter. It shows you things that haven't happened."* Then: *"It was Claire. A room made of bones, a hole in the sky above it, and her in a cage over something with three heads, drinking from her."* Then: *"I thought it was a dream. It was here. It was now."* Then the reply **How do we get there?** |
| **How do we get there?** | *"There was a second page. Three skulls on a cross of dark sand, and the air tearing open behind it."* Then: *"Whatever that thing is, someone has to build it to open the door. Then go through after it."* |
| **Follow me / Wait here / Go home** | (the orders; see "Following: Peter and Claire" below) |
| **Goodbye.** | *"I'll keep this place safe."* |

### What it changes

- **Two choices are the stake:** whether to kill Sylar, and what to do with Peter.
- **Sylar always lives.** Kill him and time itself makes you undo it; spare him and he leaves. Either way he reads the
  Space-Time owner before he goes and leaves through time on their power, which is why his Collection holds Space-Time
  (*Every Hour*) in every world. (This replaces the earlier idea of a dark case.)
- **Peter, if he is taken,** lives in the world guarding a player's home, and you can talk to him. Left behind, he
  is gone, but his last words said the same thing.
- **Either way, everyone who heard him knows where Claire is.** A saved flag on each of them, and a line in the Journal:
  the bone room, and the second page (the Wither's summoning). Claire is in the world's first Wither fight either way
  ("Claire in the Wither's cage" below); the lead tells you where to look.
- **He remembers which it was.** The prisoner in Level 5 (or his voice) gains a line about the street: that you spared
  him, or that you tried and stopped yourself.
- A milestone in the Journal's **The Way Back**, and an advancement for each choice.
- **Once it is won,** the sword no longer goes back anywhere. Claire tells you why, and that the Dragon is the only way
  back.

### Later trips

- **They open once the End is won** (the Dragon, then Sylar carrying its energy), as Claire says ("After the End"
  below).
- **Other moments open at violet seams** in present-day Odessa, where each moment happened.
- **The avenue at 6:10:** reach Theresa before the stone falls, bring people to Noah's door and keep Gray from Ted,
  without your past self seeing you. It needs refitting to the reworked Last Day.
- **Night Three** (keep Gray from Pod 14), retired in December 2026; it would be built again.
- **The future-self warning from the other side,** after the End: you deliver the warning you once received.
- **End-game abilities** the End's boost may unlock, designed another time.

## Next: Claire in the Wither's cage

The Wither's fight is [wither.md](wither.md) (Containment Failure: the breach, the Ossuary, its three phases, its death
and the hard mode it leaves). Its agent notes are in the bosses skill's
[built-bosses.md](../.claude/skills/minecraft-bosses/references/built-bosses.md). This chapter changes it.

### Decided

- Peter's drawing shows Claire trapped in the Ossuary. Sylar put her there with the Wither, and it drinks from her: she
  heals without end, so it never runs out.
- The fight and the Wither's lines change to have her in them.
- **She is in only the world's very first Wither fight,** whether or not the trip has happened yet. Once she is freed,
  later fights are as they are now.
- **Freed, she goes home as Peter does:** she asks for a player's bed, it becomes her home and spawn point, and she stays
  and guards it.
- **She knows about the Dragon.** The only way anyone gets the power to go back now is to defeat the Ender Dragon, the
  creature Sylar has been feeding with Eclipse energy for years. She tells everyone how to open the End portal.
- **Peter and Claire follow you if you ask,** much as a tamed pet does. Any player allied to the team that saved them
  can ask.
- **In a fight they use AI like a guardian's or a renegade's,** with their own powers. Peter has Empathic Mimicry, so he
  can use nearly any ability that helps. Claire heals and supports, which can make the Dragon fight harder to balance
  it.
- **Claire heals, but never gives blood for the Formula:** that is what got everyone into this mess.

### Decided in detail

- **How Sylar did it.** With the Space-Time owner's power, read off them at the pin, he went forward to Claire's last
  day (her log stops at Day 3892, where she asks to be found), took her, shut her in with the Wither, and went back to
  the Last Day, gone before the blast, as he said. Your mercy, or your stopping yourself, gave him the power to do it:
  the butterfly effect, paid in full. Night Three (three nights later) and Level 5 still happen as they do.
- **The first fight is the first one won.** She stays caged through failed attempts and is gone once a fight is won. A
  world whose Wither was beaten before this was built gets her in its next fight, once.
- **Before the trip or after it.** Every world meets her, with or without a Space-Time owner, so her chapter never
  depends on the trip. Sylar's taking her is a loop he has already closed: he did it with a power he will only read off
  you later. What changes is what people know:
  - **Freed before the trip:** she doesn't know about the sword yet. Asked about going back, she remembers what Sylar
    said instead (lines below). When the trip comes, Peter's drawing is old news: he is told she is already free.
  - **Freed after the trip:** as written, with Peter's lead pointing the way.
- **Her cage is Sylar's work:** fossil bone bound with his brass, hung from the spine under the vault's crown, right
  over the dais. A thread of warm gold light (her colour against the Wither's mint) runs from her chest down to its
  star.
- **It drinks when it is hurt.** The thread pulses, she cries out, her wounds close, and it mends some of what it just
  lost. The rule that nothing heals it back into a phase you have beaten stands, so the fight always ends.
- **Her thread is a lock,** one more row in the shared table (`combat/BossLocks`), with answers from every power: cut
  it, short it, freeze its flow (Space-Time), reach her mind so she fights it from inside (Telepathy), poison the drink
  with living blood (Regeneration, as it already does to a heart). Cut, it stops mending for a while. The slow answer
  anyone has: hit the brass locks on her cage.
- **Freeing her.** In Critical Mass, once the hide is torn off and the vault stands bare, her cage can be broken open:
  she drops to the dais, it can't mend at all, and it rages. If nobody breaks it, she is freed when it dies.
- **After its death,** before the breach home opens: Claire on her knees on the dais, the chains falling off her, the
  last of her wounds closing. The dialogue box, with her portrait. What she says depends on Peter: if he was taken,
  *Peter's alive?*; if he was left, *He drew this? He's been gone a hundred years.* Then she goes home with you
  ("Claire at home" below).
- **Its lines.** Of its six lines in chat, the first, fourth, fifth and sixth stay. While Claire is there, the second and
  third become (drafts):
  - *"Look up. The watchmaker brought me a gift. She mends, and mends, and mends. I have never been so full."*
  - *"Every wound you give me, she pays for. Every wound she pays for, she heals. I could do this forever. So could
    she."*
- **Her lines while it drinks** are short cries over her head, never in chat: *"Not again..."*, *"Get me down!"*,
  *"Hurry!"*
- **Guidance:** the Guide's chapter on the Wither (*The Hungry Cage*) gains her thread and how each power answers it,
  and the Journal's lead points to the bone room and the second page.

### Claire at home

- **She asks for a player's bed,** as Peter does: she follows whoever freed her until they show her one, claims it as a
  villager claims a bed, and it is her home and her spawn point. Peter and Claire each need a bed of their own.
- **She guards it:** within about 24 blocks, against hostile mobs and raiders, the way she fights anywhere ("In a
  fight" below). Beaten, she gets straight back up, as a guardian with Regeneration does; at worst she wakes in her
  bed.
- **She won't give blood.** An Empty Syringe used on her is refused with a line, and she never counts as a gifted
  healer for the Formula.
- **She knows how Sylar works,** because he came to look at her cage, and he liked to talk. He told her about the
  creature in the End he has been feeding with Eclipse light for years, the light that wakes powers.
- **She is the way to the End.** After the trip, she tells you the way back is shut now: the sword no longer goes back
  anywhere, and the only way anyone gets that power again is to defeat the Ender Dragon. Before it, she tells you only
  what the Dragon is. Then she tells you how to open the portal (lines below), and the Journal gains the steps. The
  Wither's containment notes still point the same way.
- **The way back after the End.** Winning the End (the Dragon, and Sylar carrying its energy) lets the light loose,
  and that is what opens the later trips ("After the End" below), not this trip.

### Claire's lines (a draft)

In the dialogue box with her portrait. No line types out a number a server can change (the Power Level the portal
asks for is configurable), so she says "strong", not a level.

| You ask | She says |
| --- | --- |
| **How are you?** | *"I heal. That was the problem. It never had to stop."* |
| **How did you end up there?** | *"I was writing the day's number on my wall. Then there was a man in a good coat standing in my room, smiling, and then there were bones."* |
| **Peter** (before the trip) | *"Peter died a hundred years ago, holding the sky up. Or that's what I told myself on the bad days."* |
| **Peter** (if he was taken) | *"He drew me. Of course he did. He always found a way to be where I needed him."* |
| **Peter** (if he was left) | *"He knew. A hundred years ago he knew where I'd be, and he spent his last minute telling you."* |
| **What did Sylar tell you?** | *"He came to look at me, the way you check on a pot. He liked to talk."* Then: *"There's something out past the edge of the world. A dragon. Every time the sun goes dark, he pours the light into it. Years of it. He calls it his savings."* |
| **Can we go back again?** (before the trip) | *"Sylar said someone would hand him the way back one day. He said it like he was thanking them already."* |
| **Can we go back again?** (after the trip) | *"Not with that sword. Not anymore. You used up whatever it had left holding that night still."* Then: *"The only way anyone gets that back is the dragon. Kill it, and everything he poured in comes loose."* |
| **How do we get to the End?** | *"There's an old fortress under the ground. Throw an eye of ender and follow it."* Then: *"Fill the frame. Twelve eyes. It still won't open: it wants a gift. Two of you, strong ones, side by side on the same edge, giving everything at once."* Then: *"Or one of you, twice, if you're quick before it forgets."* |
| **Follow me / Wait here / Go home** | (the orders; see "Following" below) |
| **Goodbye.** | *"Go on. I'll still be here. That's sort of my thing."* |

If someone tries a syringe on her: *"No. Nobody takes my blood again. That's how all of this started."*

### Following: Peter and Claire

- **Ask, and they come.** Their dialogue box offers **Follow me**, **Wait here** and **Go home**. Following, they keep
  close and catch up when you get far ahead, as a tamed wolf does, and fight what attacks you and what you attack. They
  never hurt players or allies.
- **Who they answer:** anyone who saved them, and any player allied to any of those (`Allies.allied`, one question in
  one place). The entity keeps the savers' UUIDs. Anyone can talk to them; only those players can give orders.
- **Wait here** keeps them where they stand. **Go home** sends them back to their bed to guard it.
- **They cross with you:** following, they step through a portal after their leader, the End's included, which a tamed
  pet never does. They go home on their own when their leader logs out or dies, or leaves them behind in another
  dimension, so they are never left in unloaded ground.
- **One entity for both,** with a role each (Peter, Claire): a style, not a second system. It goes through
  [compat.md](agents/compat.md) (JEI and Jade), the Guide and the admin console (where each is, who leads them, send
  home, reset).

### In a fight: Peter and Claire

Their AI is a guardian's (they go for monsters, raiders and evil gifts, never people, villagers, golems or animals),
with a renegade's way of closing in until their moves can reach. They fight with powers only, cast as the gifted mobs'
kits are ([gifted-mobs.md](gifted-mobs.md), "How they fight"), with the same telegraphs.

- **Peter: Empathic Mimicry,** so nearly any ability that helps. He picks the power that answers what is in front of
  him: against a boss, the power that opens its current lock (`BossLocks.key`, so he helps break the Wither's hearts or
  the Dragon's knots); otherwise, what answers the danger (`Danger.answers`). One question in one place: he asks the
  same tables the players' glints and the Guide read. His Last Day powers (flight, lightning, a telekinetic throw) are
  among them, and he flies.
- **Claire: Regeneration, as a healer.** She stays near whoever leads her and heals the most hurt ally near her with
  the Regeneration kit's blood mend, in gold. Once a fight she brings a fallen friend back up where the fight allows it:
  in the Wither and the End, where a third death sends you to the Asylum, she catches a death that would have cost a
  life, once per fight. She can't be killed by an ordinary blow; struck down, she lies still and mends, and gets up.
- **They make the fight harder to match.** Each counts as one more fighter in the boss's party scaling (the exact weight
  in `tools/balance.py`), so the Dragon has more health and attention to give. They aren't fighters for lives, prizes
  or the Asylum.
- **They can't be lost in a fight.** Beaten, they wake in their beds; the fight goes on without them.

## After the End: the light let loose

Today Sylar's final death sends a wave of the twenty gifts across the island ([the-living-seal.md](the-living-seal.md),
"The light breaks"). That stays, and this follows it.

### Decided

- The Eclipse energy Sylar fed into the Dragon is spread to every player, boosting their strength and power.
- It also flows out through the universe. A cutscene shows the energy flowing from the End portal out into the
  universe.
- From then on, mobs can have powers just as players do.
- **The boost raises every ability's damage and the stamina players have for them,** and monsters keep pace with it.
- **It may also unlock new end-game abilities,** to be designed another time.

### Decided in detail

- **The cutscene,** after the wave fades: the light gathers over the exit portal, pours down into it, and the camera
  follows it out of the stronghold's portal in the Overworld, up through the ground and the clouds, and out across the
  sky and the stars in mint, violet and gold ribbons, the twenty gifts' colours woven in. Everyone online sees it
  wherever they are; anyone offline sees it the next time they log in. Ten to fifteen seconds; the reduced-flashing
  option softens it.
- **The boost,** for every player in the world, online or not: more maximum stamina and more power damage, permanently,
  with a mark on the stamina bar (it gains a thin gold rim). Monsters' pace with Power Levels (`MobScaling`) counts it. The numbers live in `tools/balance.py`;
  `PlayerEnergyService.getMaximumEnergy` already multiplies by the Shanti strain and the Eclipse armour, so this is one
  more factor there.
- **Mobs with powers, everywhere:** the Wither's hard mode, but wider. Monsters in every dimension can rise with a
  power (in the Nether and the End too, and more kinds: spiders, endermen, piglins), Mythic is possible, and they use
  the full gifted kit. Every chance is a config value; 0 turns it off.
- **The way back opens again.** A Space-Time owner's power holds the loosed light: going back works again, and the
  later trips open.
- **A world that won the End before this was built** gets the boost and the loosed light at once, and everyone sees the
  cutscene the next time they log in.

## The last answers

Proposed to settle the last open questions, and approved (December 11, 2026).

1. **The butterfly effect of taking Peter:** the world remembers it differently, without punishing anyone.
   - **The Last Day changes** for anyone who plays it afterwards: its ending film shows Peter vanishing in a violet flash
     with strangers round him, instead of the dust taking him.
   - **Claire's days change:** her journals in the ruins (`tools/generate-ruin-loot.py`) stop mourning Peter and start
     looking for him (*"He was gone before the dust reached him. Strangers took him. I've been looking ever since."*).
     Books already found stay as they were; new ones are the new story.
   - **Sylar remembers it** at the End: a line that the one he left on his knees is alive because of you.
2. **Staying behind.** When the Space-Time owner's Freeze turns into the trip, everyone about to be taken gets three
   seconds' warning (a violet seam and a chime) and can crouch to stay, if they are in the middle of something. **The
   Vibe user can stay too.** The vision showed a likely future, not a fixed one.
3. **Small parties.** With no minimum, a Space-Time owner can go alone or with one friend:
   - **The holder can stand and fight,** as already decided (standing drains faster), and Sylar scales to the party.
   - **Noah can be brought in.** In the frozen hall, Noah Bennet can be touched into the stopped time, as Peter is. He
     fights beside you with his Nullifier, whose round switches Sylar's current gift off for a few seconds. In any
     party, but most of all a small one.
   - **Alone, the kill branch turns on you:** with nobody else to come apart, the Space-Time owner's own hands start to
     flicker, and the chat line reads *You're starting to disappear... Sylar was right.. quickly go back and stop
     yourself.*
4. **Theresa, if she is saved on the avenue:** she is found 103 years later asleep in a stasis pod that held, woken as
   the Last Signal's sleepers are.

## Open

Nothing is open.

## What to reuse

| Need | Already there |
| --- | --- |
| Taking everyone along | `time/intro/TimeGather` (folds to every player online for the awakening vision) and the vision's return tickets (`TimeIntroVisit`, `TimeIntroService.together`) |
| The frozen frame | The vision's first act: the Last Day film held at a fixed tick (`IntroScene.still`, `LastDayCinematic.drawn`) in `time_fracture` |
| Rebuilding the city after a fight | `FractureCity.rebuild` |
| Who is an ally | `team/Allies.allied` |
| Stopping time and paying for it | `time/TimeStopService` (Still World), `energy/OverexertionService.drain` |
| A tap and a hold on one key | `time/TimeRewindDial` |
| A quiet moment | `story/future/FutureWarning` |
| The Vibe vision | `vibe/VibeVisions` (the out-of-body walk, the future's violet tint, a player's double) |
| Past selves | `StoryActorEntity.doubleOf`; the watchers' rows in `LastDayFinale` and `PrologueService.watchersCentre` |
| The earlier visit | The vision's first act (`TimeIntroService` phases `SWORD` and `GRAB`, the reach in `VisionGeometry`), actors walked with `StoryActorEntity.walkTo`, who went in `PLAYER_SEEN_FUTURE_CITY` |
| Sylar in a scene and as a boss | `story/sylar/SylarEntity` (scene poses, `actor(true)`, `foldAway()`), `SylarMoves`, `SylarGeometry`, the duel (`SylarDuel`) |
| Past outcomes in the present | `AvenueData`, `NightThreeData` (the retired episodes' outcomes, still read by Sylar), `time/TemporalStoryService` |
| Prompts in a scene | `client/effects/intro/VisionReach` (the Combo key) |
| Guiding everyone to Peter | The Last Day's thread of light (`network/LastDayGuidePayload`) |
| Peter's talk and the choice | The dialogue box (`story/dialogue/Dialogue`), Peter's looks (`StoryActorEntity.Role.PETER`, `PETER_WORN`), one leader picking replies (the awakening's second act) |
| Landing together | `TimeIntroService.together` |
| Peter following you home | The Last Signal's sleepers, who follow you (`story/LastSignalService`) |
| Peter's powers | `gifted/GiftedMobs.bestow` |
| The vote | The Last Day's clickable **[I'm ready]** chat button, which runs a command (`/lastday ready`, `story/prologue/PrologueCommands`) |
| Friends coming apart | The Last Day film's people taken by the front, whole until it reaches them (`LastDayCinematic`) |
| Running back to the pin | The awakening's run-back with violet trails (`client/effects/intro/CrowdRewind`) |
| The recording of the pin | `client/effects/PoseTape` (half a minute of everyone's poses, replayed at any depth) |
| Peter and Claire fighting | Gifted guardians' AI and the gifted mobs' kits (`gifted/GiftedMobs`), `combat/BossLocks.key`, `Danger.answers` |
| Mobs with powers everywhere | The Wither's hard mode (`villages.witherTouchedChance`, the `heroesevolved:wither_touchable` tag) |
| Half a bar for two days | `PlayerEnergyService.getMaximumEnergy` (the Shanti strain's shrunken, cracked bar and Eclipse armour already change it); the calendar day of `story/future/FutureWarning` |

## Build order

1. **The trigger and the gather** (built, December 11, 2026, `time/wayback/WayBack`): Freeze with the sword starts the pull, the hold to go back again, the party (no
   minimum), the warning and staying behind, return tickets, admin start, cancel and status, tests.
2. **The frozen moment** (built, December 11, 2026, `time/wayback/WayBackMoment` and `WayBackPast`): the film held at
   the stab, the breach and the hall frozen, everyone's past self in the hall, the arrival, the earlier visit walking up
   and reaching for the sword, the stab. Touching your past self lurches the city and warns; its cost to the holder's
   grip comes with step 4.
3. **The Vibe vision** (built, December 11, 2026, `time/wayback/WayBackVision`): a Vibe vision of the future set in the frozen city, once per Vibe owner, including those who
   awaken later while the trip is still to come.
4. **The hold** (built, December 12, 2026, `time/wayback/WayBackHold`): at the stab the Space-Time owner drops to one
   knee and catches it (`TIME_KNEEL`, `TIME_KNELT`, `TIME_SLIP` in `time/TimeMotion`); a held drain of their own bar (a
   full one lasts 90 s kneeling still near the breach, 2.5 times as fast standing, set in `tools/balance.py`); the grip
   slips at each fifth of the bar and on each touch of a past self (a fifth of the bar), and each slip brings the frozen
   dust a block nearer, shuddering, with everything hanging in the air trembling; when the body gives out or a killing
   blow lands, time runs, the dust comes down the avenue and everyone goes home (*Not this time...*). Stagger refunds
   wait for step 5.
5. **Sylar's second fight** (built, December 12, 2026, `story/sylar/FrozenCityFight`, `FrozenCityMoves`,
   `FrozenCityGeometry`): at the stab the real Sylar turns on everyone, sword in hand, and Peter lies in the road; fifteen
   moves read from his brass schematics (eight new set pieces in `SylarArt`), three phases from the breach down the
   avenue to Primatech's forecourt (moved there from up the avenue to Kirby Plaza, inside the blast, the same day, once
   the blast's dust burned), the locks (the shell, the line to the holder, the roofs, the wreckage, the rings and the Light), down
   on one knee and lifting a friend (or Trade Places), lines that know you, his theme in the city, every stagger
   and crash refunding the holder, the hold pressed while he is near on the avenue, the console's controls and the
   Guide's page. At one hit left he kneels and everyone goes home until step 6.
**Peter (steps 9 and 10, cut down to "Peter" at the top) is built (December 13, 2026): the scene after Sylar kneels,
the vote, and Peter at home following, waiting, going home and taking a bed. Guarding, sleeping and portals wait.
Next: steps 6 to 8.**

6. **The pin and the vote:** health that stops at one hit, the Space-Time owner's prompt and free fold, the cutscene
   and Sylar's talk, the vote, and letting him live (his reading of the Space-Time owner and his escape).
7. **Kill him: the loop:** the stroke, friends coming apart and spectating the Space-Time owner, the forced run back
   with everyone in the cinematic, the recording, stopping yourself, the future self fading, Sylar's smile, the switch
   into the past self, on to Peter.
8. **The cost:** half a bar for two days, shown on the bar, with its Guide line and admin control.
9. **Peter's scene:** the thread of light to the breach after either Sylar choice, bringing him in by touch, the talk,
   the vote, his last words about Claire if he is left, and both endings.
10. **Peter in the present:** a new saved entity in his bandaged skin that follows you, claims a player's bed as home
    and spawn, guards it, sleeps, and talks (his questions, Claire's among them), with JEI, Jade, the Guide and admin
    controls.
11. **Claire's lead:** the saved flag and the Journal line for everyone who heard where she is (the bone room and
    the second page).
12. **Outcomes:** the butterfly effect, the Level 5 lines, the Journal, the advancements.
13. **Claire in the Wither's cage:** the brass and bone cage and her thread, the lock and its table row, mending and
    breaking her cage, her scene after its death, its new lines and her cries, the Guide and the Journal, in the
    world's first won fight only, before or after the trip.
14. **Claire at home:** the same saved entity as Peter with her role and skin, her bed, guarding, her talk and the End
    portal's steps in the Journal.
15. **Following:** Follow me, Wait here and Go home for both, the savers and their allies as leaders, going home when
    the leader leaves, admin controls.
16. **In a fight:** Peter's and Claire's AI, Peter choosing by `BossLocks.key` and `Danger.answers`, Claire's healing and
    caught death, both counted in boss scaling, crossing portals with their leader.
17. **After the End:** the cutscene from the End portal out across the sky, the boost on every player, mobs with powers
    in every dimension, the way back opening again, worlds that already won.
18. **Finishing:** the Guide, the admin console, the player doc, agent notes, previews, the whole suite (`--all`).
19. **Later trips** (after the End is won): the seams, the avenue, Night Three.

**Stale docs to fix along the way:** [sylar.md](sylar.md), "Elsewhere in the story", still says the avenue and Night
Three are part of the story; [the-last-day.md](the-last-day.md), "Hiro Nakamura's sword", says where the sword lies isn't
built yet, but it is the duel's reward.
