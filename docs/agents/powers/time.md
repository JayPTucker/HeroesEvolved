# Space-Time and bent time: notes for agents

Space-Time Manipulation (`time/`), the time veil, the mob clock and slowed time as thick air (`time/TimeFlow`, `client/ClientTimeFlow`,
`SlowTimeEffects`). Any power that stops, slows or rewinds anything goes through the rules here. What the player sees:
[space-time-manipulation.md](../../space-time-manipulation.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

The power and Hiro's sword were made again in December 2026, to 2.0's standard and on its kit. The next section is how it is put
together; the design is [space-time-rework.md](../../space-time-rework.md). The sections after it are the systems it stands on, which
kept their rules.

## How it is put together (the rework, December 2026)

It is an old-world power on the new powers' kit ([new-powers.md](../new-powers.md)): `newpower/Remade` lists it, `NewPowers.is` says no.
**One rule: touch a foe and take the next second of its life.** Every class asks the same few places:

| Class (`time/`) | What it owns |
| --- | --- |
| `Seconds` | **The rule.** `take(p, foe)` asks who can be robbed (`could`), for how long and when again, holds them and lights a mark. `give`, `carries`, `spared` are the second on a friend. `quietly(() -> ...)` is for blows that aren't touches (a Super's, a hanging cut's, whatever took its second already). Nothing else keeps a list of who was robbed |
| `Dial` | The marks (a `Reserve` of whole things that each go out on their own). `one(p)` spends one, `makeUp` pays for a press the stamina can't. The glow is a thirteenth second, the surge is the Thirteenth Hour |
| `TimeMoves` | The one door for the five keys: `how(context)` reads the press, `down` catches the two keys together, `flag` syncs what is being done for as long as it lasts (`FAINT`, `GRIP`, `RAIN`...), and `later`/`after` do something in a few ticks |
| `Folds`, `Holds`, `Rewrites`, `Trades`, `SecondSelf` | The five moves, one class each, six presses in each |
| `HangingCuts` | Hiro's sword. A cut is geometry: the blade's own path worked out from `KatanaMotion` on the bent body, sent once (`HangingCutsPayload`), asked and drawn from the same points |
| `HiroSword` | **Who may do what only the sword does:** `aims(p)` (in hand, unbroken), `carries(p)`, `missing(p, key)` (says so to the player). Never test for the item anywhere else |
| `ThirteenthHour`, `HangingShots`, `TimeTricks`, `TimeCombat` | The overcharge, the ways of getting around, the hidden techniques, the fighting style |
| `TimeNodes` | Every node's id, the ones on a key, and `holders("node")`: who has it, worked out once a second |
| `MobSeconds` | The same rule for Sylar, Peter and gifted creatures: `take(by, target, ticks)`, `show`, `spend` |

Drawing: `setpiece/TimeShapes` (the clockwork: `face`, `arc`, `marks`, `bar`, `second`, `cage`, `seam`, `slash`), `SecondArt` (seconds, the
dial, the cuts, what is being held), `TimeArt` (folds, skills, Supers), `TimeFieldArt` (the ground a field covers), `TimeWellArt`
(Singularity). **Gold is running, violet is stopped, steel is the sword:** a new piece picks by that and by nothing else.

- **A second is one hold, not a new kind of freeze.** `Seconds.take` calls `SpaceTimeSkills.holdFor`, so blows on somebody robbed are stored and
  land through the code that was there. Anything new that stops somebody for a moment does the same.
- **`could` answers "is there a second to take".** Sylar's copies, shape decoys and the entity tag `no_second` (golems, made things) have
  none; whoever holds time themselves and a speedster at a run keep theirs; somebody already stopped has none left. Sylar himself is
  `OwnClock.hold`'s to answer, asked once: asking it twice in one tick always refuses.
- **What a press costs is worked out from the same plan it then does** (`Folds.Plan`, `Rewrites.way`), kept for that tick. The cost is asked for
  before the press and its cooldown after it, by which time the world has changed: a second search gave another answer.
- **A press that acts at once and may turn out to be a hold.** Fold Space and Between Seconds act on the tap and start a `Moment` that looks at the
  key again at `Press.HOLD`. Trade Places can't take back a trade, so it waits for the key to come up. Tests press through `Press.down` and `up`.
- **A `Reserve` whose income is time running out** (`Dial.income`): each mark has its own age, and `amount` is only how many there are. Set it
  through `fill`, `spend` and `add`, never `pool.amount`.
- **The field's owner standing still** is what pauses the Thirteenth Hour (`TimeStopService.keep`). The field stays, `paused`, and everything
  that asks `TimeFlow.fields` sees it gone; so releasing and catching again go through the ordinary paths. Its first 12 ticks are always
  running, or the strike's own pose would pause it.
- **Putting the sword away is a change of the selected slot**, or a crouch without moving (`STILL` ticks). The stack leaving any other way
  (dropped, moved by another mod) drops the cuts quietly. They land at `KatanaMotion.HOME`, and the art flashes on the same tick.
- **Movement that the client owns is the client's to do.** `HangingShots` decides on the server whether the rain holds them, takes their weight off with
  an attribute and sets a flag; `client/ClientRainWalk` reads the flag and climbs. Setting a player's motion from the server each tick
  rubber-banded.
- **An attribute that takes weight away is transient,** with an id of its own per use (`Holds.WEIGHTLESS`, `HangingShots.WEIGHTLESS`), and is
  taken off in `end()` and in `forget`. A saved one leaves somebody floating.
- **Mobs' stopped moments spend what they carry.** `GiftedMob`'s and Sylar's own code still says when they stop time; `MobSeconds.spend` says for how much
  longer. The same body can't be robbed again for eight seconds, whoever does it, so a crowd of gifted mobs can't hold one player still.
- **Somebody else's sword leaves its cuts through `HangingCuts.left` and `lands`,** which only draw: Sylar's Stolen Second (`story/sylar/FrozenCityBlade`)
  hangs three over the lanes his fight already lands. Whose fight it is keeps the damage and the clock.
- **`TimeStopService.landing()`** is true while stored blows land: they aren't touches, or letting go of a foe would rob it again.
- **No film shows anybody's dial or hanging cuts** (`SecondArt.drawLive` and `theirs` ask `TempestCamera.filming`): it is drawn for whoever has
  the power, so it hung behind the Space-Time owner all through Sylar's end.
- **Ids stayed, names changed.** Action ids (`time_blink`, `time_slow`, `time_stop`, `time_rewind`, `time_trade_places`, `time_second_self`) and the ids of the skills that
  stayed are the old ones. Older commits call Freeze by its first name, "Still World"; nothing says it now.
- **The tree page** is `gui/TimeCompass`: a clock whose three hands are the branches. Its `lines()` tell `CompassLabels` where not to put a
  name.
- **Tests:** `SecondsGameTests` drives every press with `NewHero`; a `FakePlayer` can't be teleported or ride. `HangingCutsGameTests`
  checks what is drawn against what is struck. Photographs: `new-powers-preview` with `-Ppower=time_manipulation` (`-Pnight`, and
  `-Pscenes=`: `a` the dial, `b` touches, `c` folds, `d` slowing, `e` rewinding, `f` trades, `g` the other you, `h` the sword, `i` skills, `j` Supers, `k` fighting,
  `l` the Thirteenth Hour, `n` mobs).
- **Admin:** `/heroesevolved dial` (`DialCommands`), found by the console's Commands page on its own.

### How the body moves

- **`time/TimeMotion`** bends every gesture and **`client/TimePoses`** moves the arms and the first-person hands on the same beats. No wind-up and no
  follow-through: one exact movement is there within two ticks (`ARRIVED`), stops dead, and nothing moves while the world does.
  Four families: the take, the turn, the hold and the blade (its class comment lists which gesture is which).
- **At rest** they stand very straight, one thumb on the back of the other wrist, as if wearing a watch.
- **Dead still needs a wrong pose to be still in.** A held gesture that is only "arms a little up" reads as a player idling; each of these
  stops half way through something: a half step, an arm at full length, a head bowed over the hands.
- **The way back's hold** kneels with `TIME_KNEEL` (dropped onto the knee at `DROPPED`, settled by `KNELT`), holds with `TIME_KNELT` (dead still) and
  slips with `TIME_SLIP` (pitched forward onto the free hand by `SLIPPED`, back on the knee by `SLIP_DONE`). Players have no knees, so the kneel is a
  long stance (`stand(2, -9.5, 2, 8)`) with the hips dropped to it; the motion strips crop at the hips, so judge the
  legs from the way-back preview's side shot (`13b-the-holder-kneels`).
- **The last blow, stopped** (`TIME_EXECUTE`) is the player's own body in the butterfly film: a step in (`BLOW_STEP`), up overhead (`BLOW_RAISED`) and
  held there, shaking, so everyone sees what is about to happen; it falls at `BLOW_FALLS`, stops dead three ticks later, and the body shrinks back from it. A film's
  gesture is timed backwards from the beat it serves: it starts at `ButterflyGeometry.STRIKES`, not when the film does.
- **Space-Time has no awakening gesture of its own:** its awakening is the Odessa vision (`TimeIntroService`), a
  scene, not a `Spec` pose.

## Reusable patterns from the tree and the core moves

- **A saved place is kept per world.** Spatial Anchor once held one place, so planting one in the Nether threw away
  the Overworld's and a recall refused in any other world (Discord, December 2026). `SpaceTimeService.Anchors` maps a
  dimension to its `Anchor` (the attachment `SPACE_TIME_ANCHOR`, id unchanged); read with `SpaceTimeService.anchor(p)`
  (this world's) and write with `keep(p, anchor)`, never `setData` with a single `Anchor`. Its codec takes the old
  single-anchor save as an alternative (`Codec.withAlternative`), so existing worlds load. Recall elsewhere names the
  world the anchor is in (`anchor_elsewhere`). Test: `SpaceTimeGameTests.eachWorldKeepsItsOwnAnchor`.
- **Safe ground may be underwater.** `SpaceTimeService.safe` refused any fluid, so Fold Space did nothing underwater
  (Discord, December 2026). It refuses fire and any fluid but water; every arrival (Blink, the anchor, companions, the
  second chance, SecondSelf) asks it. Test: `SpaceTimeGameTests.foldSpaceWorksUnderwater`.
- **A far destination loads its own chunks first.** `SpaceTimeService.safe` reads an unloaded block as blocked (right
  for Blink, which must never generate along its path), so Spatial Anchor's 512 blocks only worked within view
  distance until December 2026. `SpaceTimeService.warm` loads the anchor's chunks from disk (someone stood there, so
  they exist) under vanilla's short `POST_TELEPORT` ticket before asking `safe`. Test it by waiting for the chunk to
  unload (`SpaceTimeGameTests.aFarAnchorWorksWhenItsChunkIsNotLoaded`), and keep the test spot within the range in 3D:
  an anchor 258 blocks up was out of range, not unloaded.
  Its refusals say which: `anchor_far` past its reach (`TimeGeometry.anchorRange`: 512 blocks, rising with
  Power Level to 2,048 at 20; the messages take the number), `anchor_blocked` when `safe` says no. The one message once
  still listed "unloaded" after loading stopped being a reason (December 2026).
- **Peter's scene and Peter at home** (built December 13, 2026; [peter.md](../../peter.md)). `FrozenCityFight` no
  longer sends everyone home when Sylar is beaten: after `BEATEN_TICKS` he folds away and `WayBackPeter.begin` lays a
  `StoryActorEntity` (`PETER_WORN`, pose DEAD) at `WayBackPeter.spot`, where the film had him (the film stops drawing
  its own once `TimeIntroPayload.PAST_PETER` arrives). `WayBackHold.calm()` stops the drain (`StaminaDrain` at rate 0
  with a no-op `onEmpty`, so an empty bar can't give out) and keeps the holder slow. The holder's right-click
  (`WayBackPeter.touch`, also the console's Touch Peter) gathers everyone farther than `GATHER` into a half ring round
  **Peter** (not round the holder: a group talk breaks off past `Dialogue.REACH`), then opens a group talk the holder
  leads, ending with him taking the holder's hand: `WayBack.home(PETER_TAKEN)`, and `PeterHome.arrive` lands a saved
  `CompanionEntity` (`story/companion`) beside the owner. There is no choice in it (the user, December 23, 2026: "I want
  to make it to where we save peter regardless"; it ended in a vote page that could leave him until then). `PeterData` keeps his fate, savers, home, bed, order and leader; `PeterHome`
  keeps one per world (a duplicate is cancelled on join), gifts him Mimicry as a good guardian, and respawns him at
  home if he is killed. `GuardianDown` puts him down instead (`heals` counts him) and `gotUp` sends him home.
  - **A story beat is won where it is won, not at the end of the scene that tells it.** The win used to be recorded only
    when everyone went home from Peter's last page, so a holder who swung the sword, logged out, ran past the trip's
    cap or stopped the server on the way there threw it away: Sylar to beat again, no Peter, and no call from Claire.
    `FrozenCityFight.beaten` now calls `WayBack.beaten()`, which keeps who was there (`Trip.won`), and `WayBack.home`
    turns any ending after it into `PETER_TAKEN`. The hold can't be lost once `calm`, and the sword says
    `not_without_peter` (`peterFirst`). Test: `onceSylarIsBeatenPeterIsSavedHoweverTheTripEnds`.
  - **An ending in a dialogue must not wait for the last page either.** `take` ran only as the last `then`, so the
    leader's Escape, a walk past `Dialogue.REACH` or a logout shut the box with the scene stuck: nothing drained and the
    touch was refused. The answer sets `Stage.TAKEN` at its first `then`, and the talk's `onEnd` finishes it (`done`
    keeps it to once). Test: `leavingTheBoxAfterTakingHisHandStillTakesPeterHome`. Any scripted talk whose ending
    changes the story needs the same `onEnd` fallback.
  - **He may have nobody to land beside** (the holder alone logged out, the server is stopping). `PeterData.arriving`
    then says `HOME`, and `PeterHome.land` puts him down beside the first of his savers who has been in the world
    `SETTLED` ticks and is in the Overworld or the Nether (`ClaireStory.standing`). It used to be the world's spawn.
  - **Old worlds are owed him.** A save's `LEFT` loads as `NONE`, and once per world (`checkedOld`) a way back won with
    nobody taken calls `PeterHome.owed`: `arriving` `LATE`, beside the Space-Time owner or anyone who has the objective
    `WAY_BACK` done; already `crossed` if the owner is in `NewWorldData`. The console's `wayback finish` (`WayBack.finish`)
    goes the same way, and schedules Claire's call, which it never did. Test:
    `PeterGameTests.heLandsBesideTheFirstOfThemBackAndAnOldWorldIsOwedHim`.
  - **`PeterHome.place` records him taken before adding him** (so `joined` lets him in); if `addFreshEntity` refuses,
    `gone` marks him dead so `tick` brings him back at home, rather than a taken Peter with no body. Across worlds,
    `CompanionEntity.sendHome` records the entity that arrived (`teleportTo` makes a new one with his id), not the copy.
  - **The city cancels every touch.** `TimeIntroEvents.interact` (priority HIGH) cancels all entity interactions in
    the city, so a scene that wants a right-click there needs `EventPriority.HIGHEST`, as `WayBackPeter.interact` has.
    A HIGH or normal handler is never called and the click silently does nothing.
  - **A failed check in a game-test step stops that step and retries it each tick,** and the run reports only the
    last failure, often a later "Waiting..." that says nothing. `WayBackPeterGameTests.check` logs every failed check
    to the run log; grep it there.
  - **`PlayerEnergyService.restore` with a negative amount does nothing.** To set a bar lower in a test, `spend` the
    difference.
  - **`GiftedMobs.powerOf` is the power a gifted mob uses,** and a Mimicry gift uses what it copies (Telekinesis by
    default). To ask what gift it carries, read `Gift.read(mob).power()`.
- **The holder fights; kneeling refills** (December 2026, the user: the holder was "fatigued" and couldn't fight or
  eat). The hold drained kneeling too, so the bar only fell and the holder ended over-exerted (Weakness, no healing).
  Now `WayBackHold.rate` is zero kneeling and `tick` restores `recovery(max)` a second while the drain (rate 0) keeps
  ordinary recovery stopped; kneeling works anywhere on the ground. `FrozenCityFight.stays` keeps only a kneeling holder
  out of the smoke's moves. Powers: `WayBack.pressInPast` returns null (go on as anywhere) once
  `FrozenCityFight.running()`, except the slow and stop keys; before the stab they rest. A team of `TEAM_NEEDED` or
  more needs that many going (`WayBack.needed`, at `begin` and again after the crouch-to-stay warning).
  Going again: after the first trip `WayBack.freeze` always starts the two-second hold and `holds` explains a refusal
  (`pullRefused`); `home` tells the owner how unless Sylar was beaten. Game tests that hurt a player twice must reset
  `invulnerableTime`, or the second hurt is swallowed (it looked like the dust stopped burning mid-fight).
- **Across worlds the anchor goes to the newest one** (`Anchors.newest`, an optional field so older saves read; from
  `TimeGeometry.ANCHOR_WORLDS_LEVEL`, 10). `recallAcross` warms the far world's chunks, asks `safe(entity, level, pos)`
  in that world, moves the player with `teleportTo(level, ...)` and each companion with `Entity.teleportTo(level, ...)`,
  which makes a creature a new copy: find it again by UUID in the new world before `bringAll` sets it down. The mod's
  own worlds stay sealed (`openWorld`, the same rule as `VibeBreaches.travelWorld`).
- **A cheap move never has a zero cooldown (December 2026).** Fold Space costs 4 stamina for a short hop, and its
  per-tier config cooldowns were 0 from tier 3. The balance table scales a cooldown by `configured / base_cooldown`,
  and zero stays zero, so from Power Level 6 folds chained as fast as the key. The defaults now run 3 s, 2 s, 1 s,
  0.5 s and 0.25 s by tier (`blinkTier<N>CooldownTicks`, renamed so old config files take them), and
  `BlinkCooldownGameTests` checks the charged numbers. Any move that scales with distance or tier needs a floor.

- **A ledge overhead is aimed at by its lip (December 21, 2026).** From below, a tower's top can't be seen, so a
  crosshair a hair over it hit nothing and Fold Space went to its full range (up to 300 blocks) into the sky; a hair
  under, it stopped in the air beside the wall. `time/FoldAim.ledge` answers when the plain aim has nothing to stand on
  and the look is 12 degrees or more up: the standable top whose near edge is closest to the crosshair by angle, in plain
  sight, with headroom. Any "where would I land" aim that looks up needs this; a ray alone can't pick a top edge. It
  skips chunk sections of only air, or a 300-block look would read half a million blocks. Copy `FoldAimGameTests` (its
  tower stands 60 blocks up, clear of the test's own barrier walls).

- **A boss driven from outside its own entity tick isn't stopped by stopping its tick.** The End's fight runs on the
  server tick, so Freeze froze the Dragon's picture while its fight went on moving and hitting. Ask
  `TemporalMobTime.advances(boss)` once at the top of such a fight's tick and run everything of the boss's on its own
  clock (`EndBattle.Encounter.bossTime`; the bosses skill's built-bosses has the pattern).

- **Sylar keeps his own time** (December 24, 2026: "stopping time and slowing it won't work well" on him). A new way to hold
  a creature in time asks `time/OwnClock`: a field asks `loose(e, field, owner)` last in its "is this held" question; a
  timed hold asks `hold(body, ticks)` once as it begins and lasts what it answers (0: refuse it, and call `slips`); a
  Super asks `superHold(body, ticks)`, the only one that has him for all of it. They change nothing for anybody else. How
  and why: the bosses skill's built-bosses, "Nothing but a power holds Sylar".

- **Mobs have one temporal clock.** `time/TemporalMobTime.interval` is the strongest field's interval (0 stopped,
  1 normal); vanilla mob ticks and the whole gifted tick, including delayed steps, pulses and flurries, use it.
  `MobTimeSync` sends rate changes and initial tracking state. `client/ClientMobTime` drives body interpolation,
  casting poses, sigils, bound set pieces, short lightning strokes and delayed lightning steps. A gifted tick carries
  its actor through `AbilityEffectPayload`, so short effects retain their source clock. Keep player animations free.
- **A frozen memory is not a tracked player.** `TimeVeil.perceivedTarget` returns an unspawned, unregistered shadow at
  the caster's starting position. Mob goal targets and brain `ATTACK_TARGET` reads resolve through it, and sight and
  acquisition cannot track the actual caster. Weak shadow references resolve back to the owner when time resumes.
  Gifted Superspeed/Space-Time users keep their own clock and perception. Tests are in `TemporalSharingGameTests`;
  `tools/temporal-preview.init.gradle -Pmobtime` stages two ordinary zombies and a gifted pillager beside the shared-time guest.

- **One rule for every kind of stop.** Freeze, a second taken, one foe gripped and a Stasis Seal all answer one
  question, `SpaceTimeService.holder(entity)` (who holds this creature in stopped time), and `TimeStopService.storeImpact`
  stores the holder's blows for any of them. `TimeStopService.release(server, owner, target)` lands one creature's blows;
  Freeze's end lands only those its owner no longer holds. Vibe asks it too (`Beats.stopped`, Missed Beat): a held foe's ring
  rests closed and every blow is in time, and no client class knows about it, because the server just sends a wait to the next ring
  that is years long. A new freeze (a cryo cocoon that stores blows, a boss's
  time trap) is one more branch in `holder`, not a fourth copy of the storing code.
- **Making a core move free for a while.** Still Point overrides Fold Space's `energyCost(context)`, `cooldownTicks(context)`
  *and* `cooldownId(context)`: during a Freeze the fold uses a cooldown id of its own that never starts, so a fold
  made just before the Freeze doesn't block the free ones. Count the uses where the move succeeds
  (`SpaceTimeSkills.folded`), not in the cost check, which runs on failed presses too.
- **Who comes along is one question.** Fold Space's Group Teleport (Shift, Level 3), Spatial Anchor's recall and Still
  World's Shift companion all ask `SpaceTimeService.takes(player, creature)`: friends by `StyleOps.isFriend` (so any
  player while PvP is off), a player crouching to be taken, their pets by owner UUID (fake players aren't in the list
  `getOwner` reads), and a creature that is no monster only while touching. `company(player)` lists up to three, friends
  first, and `bringAll(player, company, from, to)` lands each where it stood beside you, standing on ground where there is
  some, clear of the traveller and one another. Each move once kept its own copy: the HUD called Shift + Fold Space
  "Group Teleport" while the fold took one creature touching you and a player only on your team or crouching, so a friend
  beside you in an ordinary world was left behind (Trello). Test with players joined to the level
  (`GroupTeleportGameTests.joined`), or the search never finds them.
- **Hooks at the end of a core move.** Fold Space calls `SpaceTimeSkills.folded(player, from, to, free, company)` once it
  has moved you, and asks `SpaceTimeSkills.behindAimed(player, reach)` for a destination before its own search. Passives that
  change a core move (Behind You, Snap Shut, Still Point) live in the tree's class; the move only asks.
- **Bonuses before storage.** Damage bonuses (Behind You, Foreknowledge's marks) run at `EventPriority.HIGH` on
  `LivingIncomingDamageEvent`, ahead of the normal-priority handler that stores blows, so what is stored already includes
  them. Damage a skill deals for itself (Fast Forward's poison and burning, Era's End's replay) sets a `replaying` flag so
  it isn't recorded as one of your blows and replayed again.
- **Read a holder's skills when the blow is stored, not when it lands.** The holder may be offline (or a test's
  `FakePlayer` outside the player list) by the time blows land, so `StoredImpact` keeps Compound Interest as a flag.
- **Landing blows can kill, and a death lets go of more.** Death runs `SpaceTimeService.forget`, which releases whatever
  the dead player held. Every loop that lands blows (`TimeStopService.release`, the hold expiries, a run of
  folds) first takes its entries out of the map, then lands them, and the "are we landing" guard is a depth counter, so a
  release inside a release never throws `ConcurrentModificationException` or re-stores a blow.
- **Hurt, then pull.** A blow from a player knocks its target away from them. Snap Shut hurts first and then sets the
  pull, or the knockback cancels it.
- **A chain of folds is a ticked sequence.** `Folds.Run` holds every target it has reached until the last, and moves you behind
  one every `RUN_STEP` ticks (`p.teleportTo(level, x, y, z, yaw, pitch)` with the yaw and pitch from
  `TimeGeometry.facing`, so you face each one). The cuts go through the normal hurt path and are stored because the target
  is held; letting them go at the end makes "they feel every cut at once" true with no extra damage code.
- **Everyone has a short history.** `SpaceTimeService.record` now keeps every player's last five seconds (25 samples), not
  only the traveller's, so Shared Hour can take friends back through their own. It is the same bounded deque.
- **Remembering attackers.** Foreknowledge keeps who hurt each traveller in a bounded deque (32 entries, 15 seconds), and
  turns it into marks when time is undone: `SpaceTimeSkills.remember(player, ticks)` is called by `secondChance` and by
  `TimeRewindService.rewind` *before* it clears the traveller's state. Marks are UUIDs, so a mob a rewind puts back is still
  marked.
- **Private pieces for a marker.** Foreknowledge's clock is sent with `TimeGeometry.showTo(viewer, ...)`, re-sent every ten
  ticks as a twelve-tick piece. It faces the camera on the yaw only, so it stays upright.
- **A held piece that stops when something unbound replaces it.** `superseded` matches unbound pieces only on equal origin
  *and* target. The seal's sphere and its throw share an origin but not a target, so `TimeArt.seal` checks
  `SetPieceClient.where(Piece.TIME_SEAL_BREAK)` for a throw at its origin instead.
- **One clock primitive.** `TimeShapes.face(c, at, axis, r, hour, minute, hot, alpha)` draws every clock: a rim,
  twelve marks (every third longer), and two hands. Stopped clocks read ten past ten, hurried ones race
  forward, undone ones spin back; `hot` does the rest (gold running, violet stopped). The anchor's hands
  show the real hour, carried in the piece's scale.
- **Someone else using this power shows its mark:** `TimeArt.mark(c, at, r, drawn, hour, minute, lit, alpha)`, the gold clock flat
  on the ground inside a violet ring that turns the other way (Sylar splitting himself in the End). Its colours are laid
  down in the `soft` pass first, on a dark disc: on pale ground such as end stone, light alone comes out white.
- **Moving faster than time (`time/TimeVeil`).** While someone stops time, everyone else is sent a
  `TimeVeilPayload` and `client/effects/TimeVeilClient` hides the caster (model, name, and shadow via
  `mixin/VeiledShadowMixin`) and draws a still stand-in with their skin where they stood; the reveal is a blur
  (speedster) or a blink (traveller), or nothing if they are back on the spot. Slowed time keeps a veil (hints, mob
  targeting, tint) but hides nobody: `Veil.hiding()` is true only for `STOP` or a guest of a stopped field, and the
  stand-in is anchored when hiding starts (`Veil.anchor`), so a stop inside a slow stands where time stopped. Movers
  in slowed time are drawn as a blur instead (see "slowed time" below). Who sees through it is one rule,
  `TimeVeil.movesInTime`. `AbilityEffects.send` and `SetPiecePayload.send` skip any viewer for whom
  `TimeVeil.masks(viewer, origin)` is true, so a trail drawn beside a hidden body can't give it away; a field's own
  visual goes only to those who see the caster (`TimeVeil.showField`, see "area fields" below). Begin and end it with a reason
  (`SLOW`, `STOP`, `PERCEPTION`), so overlapping fields keep one veil. The chat hints (`hint`, `over`) go out
  with the first reason and the last, and whoever was puzzled (`Veil.puzzled`) is told it is over even if the caster
  logs off.
- **Sounds ask the veil too (`TimeVeil.unheard`).** A frozen player once heard a traveller walk round them and place
  blocks while time was stopped (Trello, December 2026). `mixin/TemporalSoundMixin` wraps `PlayerList.broadcast`'s
  send (`@WrapWithCondition`) for sound, entity-sound and level-event packets (2001 is a block breaking): a listener
  caught in time (`TemporalVoiceState`'s snapshot, the same one voice chat reads) doesn't get a sound whose source
  moves in time, nor any sound `TimeVeil.masks` near a hidden body. That covers footsteps, placing, breaking and every
  `level.playSound(player, ...)`. A field's own cue must still reach everyone: play it inside `TimeVeil.aloud(...)`,
  as `TimeStopService.playTemporalCue` and `TimeSlowService`'s start and end cues do, or the victims hear time stop in
  silence.
- **Stopped time has a sound of its own, for everyone in it (`client/sound/TimeStopSound`).** The user's
  `sfx_time_stop.flac` (December 7, 2026; `sounds/ability/time_stop.ogg`, 83.6 s, made with `wav-to-ogg.py --normalize
  --peak 0.9`, about -20 dBFS) plays once on each client from the tick `ClientTimeFlow.stopped(player)` turns true: the
  field reaches where they stand (or time's reach is server-wide), or they hold it. Holder, guests, joiners and the
  frozen all hear it; the server's `time_slow_stop` cue still plays at both ends. It outlasts any freeze a full bar
  pays for (about 19 s at Level 20); if time runs again first it fades out over 1 s under the cue, and a new stop
  starts it from the top. No server code: the time-flow picture already says where time stands still. Nothing else
  plays `TIME_STOP`: Ice Age and Elsewhen broadcast it as a sting (December 2026), so it played on for a minute after
  them, and a real stop in that minute doubled it. A sting is `time_slow_stop` (2.1 s). (The user's
  first idea, a looped `time-freeze-loop.m4a` with its breaths taken out, was dropped for this the same day.)
- **Told when time holds you (`time/TimeHeld`).** `PlayerTimeSlow.update` asks `TimeHeld.update` every tick: stopped
  (`TimeStopService.isStopped`), slowed (interval above 1 and full drag, so a wading speedster is free) or free, sent
  as a `TimeHeldPayload` only on change. `client/TimeHeldClient` draws the note top-centre below the boss bars
  (`mixin/BossOverlayAccess` counts them), wrapped to 300 px, easing down below any toasts it would reach under
  (`mixin/ToastsAccess`; toasts draw over the HUD, and the "What happened...?" advancement pops up the moment someone
  is first frozen). The first try sat above the hotbar and ran into chat, and at a big GUI scale one line ran off both
  sides. `PlayerGuidance.shown()` steps field notes aside meanwhile.
- **Tests that check what a player is sent** need them in the player list, since `broadcast` and `TemporalVoiceState`
  walk it: `TimeSoundGameTests` adds a capturing connection (`send` overridden, `hasChannel` true) and puts the player
  in `PlayerList.players` and `playersByUUID` by reflection, removing them in `finally`.
- **Photographs:** the power itself is in `new-powers-preview` (above); the older `TimePreview` (flag `heroes.preview.time`) keeps the
  systems under it. Two drivers on one flag fight over the camera and the world. A back camera always hides
  the creature you aim at behind your body; use first person or put the target close for a front shot. If the run fails
  with "Failed to locate a primary monitor", the Mac's display is asleep: `caffeinate -u -d -t 600` wakes it.
- **Rewind puts blocks back from journals of before-images, not snapshots.** `TimeRewindBlocks` keeps one journal per
  time user (or fast enough speedster): every real block change within `RECORDING_RADIUS` (64 blocks) of where they
  are, or of anywhere they have been within the journal's retention (`(REWIND_SECONDS + 1) * 20` ticks, never more
  than 64 s), capped at `MAX_CHANGES` (524,288). Items a change drops (container contents included) are tracked as
  loose drops so the restore can take them back. `mixin/LevelBlockRewindMixin` wraps `Level.setBlock` to feed it, so a
  new system that changes blocks needs nothing extra unless it bypasses `setBlock`.
- **The journal hook is on every block change in the world while anyone records, so it must turn most away cheaply.**
  Each journal keeps a per-world box round its anchors (`Journal.rebound`, called whenever anchors are added or pruned),
  and `covers` rejects a change outside it before walking up to 256 anchors; `viewers` allocates nothing when no one is
  watching (December 2026 performance audit).
- **A rewind must cost in proportion to what it puts back** (Barry, December 2026: "rewind after villager meltdown,
  server crashes"). A meltdown's crater is 160,000 journaled blocks or more, and one rewind over it held the server tick
  for 391 s, so a dedicated server's watchdog (60 s) shut it down; single player just froze. Two quadratic steps:
  `restore` pushed every inverse onto `MUTATIONS` and finished them oldest first with `removeFirstOccurrence`, walking
  the whole stack each time (inverses now come from `change`, never on the stack: it is only there so drops made inside
  a nested `setBlock` find their change); and `plan` built its map with `Map.copyOf`, whose linear probing turns
  quadratic on `BlockPos`'s clustered hashes (`Vec3i.hashCode` puts a box of blocks in a narrow run of consecutive
  values). Keep a `HashMap` (wrap it unmodifiable) for thousands of positions, never `Map.copyOf`/`Set.copyOf`/`Map.of`.
  Now 0.6 s. Test: `RewindMeltdownGameTests` (a real meltdown over a 97 by 24 by 97 slab; it fails at 5 s). Rewinding
  past the blast brings him back glowing: his meltdown is in his own data, so `VillagerMeltdown.joined` resumes it with
  the fuse he had then; the village's memory of the blast stays (nothing that isn't physical is rolled back).
- **Rewind puts worn gear back from its own copy** (December 2026, the user: baubles must go back to their place).
  A player's save keeps Curios and Accessories slots (and a Traveler's Backpack) in those mods' attachments, which
  `TimeRewindEntities.restorePlayer` never read, so baubles stayed as they were now. `TimeRewindEntities.tag` now
  adds `WornGear.snapshot` (a copy, under `HeroesWorn`) to a player's tag, and `restorePlayer` calls `WornGear.restore`:
  every such slot emptied, then each piece put back where it was; anything with no slot left goes to the inventory.
  Without any of those mods the key is never written and the slots are never touched. Every path records through
  `tag` and lands through `restorePlayer` (the dial, Overrun's trip, deaths, offline players), so one change covers all.
  Test: `RewindWornGameTests`, with real Curios via `py -3 tools/test.py RewindWornGameTests -- -Pcurios` (the
  build pins Curios 9.5.1: 9.6 needs a newer NeoForge than ours) and a test-only ring slot in
  `src/gametest/resources/data/heroesevolved/curios`.
- **Check the play pack's `mods` folder for which mod a fix is about** (December 2026: "rewrite the moment still deletes
  backpacks"). The fix above covered Traveler's Backpack, but the play pack runs **Backpacked** (MrCrayfish), which
  keeps its equipped backpacks (five slots in the play pack) in Framework synced data (`BackpackHelper.getBackpacks`), not in the inventory or
  Curios. Undoing a death un-made the dropped backpack and rolled its Recall shelf back, while the empty slots stayed
  empty, so the backpack was gone. `WornGear` now copies and restores those slots too (`Kind` `backpacked`), writing
  each open backpack's contents into its stack first (`saveItemsToStack`), and closes an open backpack screen before
  swapping the stacks. A Recall augment sends a dying player's backpacks to a shelf that may be far outside what the
  rewind records, so `TimeRewindPlayers.died` keeps what they wore as they died and `undoDeaths` calls
  `WornGear.unrecall`: the same backpack (owner, slot, `ItemStack.matches`) is emptied in the level's Recall queue or
  taken off the shelf, as death drops are un-made. Not covered: a shelf whose chunk unloaded after the backpack reached
  it (the code's `shortcut:`). Test with the real mod: `py -3 tools/test.py RewindWornGameTests -- -Pbackpacked`
  (Curse Maven, never bundled). Epitaphs, the play pack's grave mod, never takes Backpacked's slots: a grave holds the
  inventory and baubles only.
- **Container captures re-save only what changed.** `TimeRewindContainers.capture` (every 5 ticks per time user, every
  20 per Overrun speedster) once saved every block entity within 64 blocks each time. It now keeps each one's last
  save per player and saves again only when `Level.blockEntityChanged` fired for it (`mixin/BlockEntityChangedMixin`,
  heard only while `watching`), when the block entity is a new object, or after `REFRESH_TICKS` plus a stagger by place
  (which bounds staleness for timers that change without `setChanged`, like a furnace's cook progress). Unchanged
  data is shared between frames; a restore copies it. Call `TimeRewindContainers.forget` wherever
  `TimeRewindEntities.forget` is called. `RewindContainerGameTests` holds it. Entity captures still save every entity
  in reach each sample: the largest remaining cost of an online time user.
- **`TemporalMobTime.anyoneHeld()` comes before anything per mob.** `interval` is asked by every mob's tick
  (`TimeSlowEvents`), `MobTimeSync` and every gifted mob; with no Freeze, Between Seconds, Perception, Stasis or
  hold anywhere it answers 1 at once. A new way to hold a creature in time must add its own `isEmpty` check there, or
  creatures it holds will run at full speed. Likewise `TimeVeil.veiling()` before `TemporalMobTime.target` and `brain`.

## Reusable patterns from slowed time (bent time as thick air)

- **Physics another mod steps itself needs its own pace.** Ragdolls (Sable Ragdolls) are Sable rigid bodies stepped
  a few substeps a tick by Sable, not ticked entities, so no field reached them (Discord, December 2026).
  `compat/ragdoll/RagdollTime` listens to `ForgeSablePrePhysicsTickEvent` by name and keeps each ragdoll part at
  `TimeFlow.interval`'s pace: velocity scaled to rate, gravity taken back to rate squared each substep, stopped bodies
  teleported back to the pose they had with their motion remembered. The arithmetic is `RagdollTime.Pace` (tested
  without Sable: `TimeFlowGameTests.aRagdollKeepsTheFieldsPace`); the real mods are checked by the modpack check
  ([servers.md](../servers.md), "Ragdoll Reactions"). `TimeFlow.anyField` is the cheap "is any field live" question.
- **Slowed time's sound is client-side and state-based** (`client/sound/TimeSlowLoop`, asking
  `ClientTimeFlow.slowed`): start, a looped hum and an end, heard by the holder and everyone a slowed field reaches,
  for Between Seconds and Perception alike. A new slowing field gets it for free through `TimeFlow`; never add a server
  start or end cue for one, or it plays twice ([audio.md](../audio.md), "Slowed time's three sounds").
- **Every sound in slowed time is bent on the client** (December 2026, "make sure all sounds slow down: mobs,
  jukeboxes"): `mixin/SoundEngineTimeMixin` multiplies `calculatePitch` by `client/sound/SlowedSounds.factor` and, at
  the tail of `tickNonPaused`, sets every non-ticking channel's pitch again, so a streamed record or a loop already
  playing bends too (a ticking sound is repitched by vanilla's own loop through the same `calculatePitch`). The factor
  is `ClientTimeFlow.fieldRate` at the sound (the camera for relative or unattenuated ones; scenes left out so a film
  keeps its score), floored at `TemporalVoice.Drag.FLOOR` .45, eased 20% a tick, and 1 for MASTER, `heroesevolved:time_*`
  and anything within 2.5 blocks of a mover (`ClientTimeFlow.moverNear`). The channel's pitch is set directly, past
  vanilla's 0.5 clamp. Stopped time isn't touched here: the server keeps those sounds from those caught (`TimeVeil.unheard`).

Slowed and stopped time were reworked in November 2026 so the whole world shows it, not only the creatures in it
(`time/TimeFlow`, `client/ClientTimeFlow`, `client/effects/SlowTimeEffects`, rings in `setpiece/SlowTimeArt`). One idea:
**bent time makes the air as thick as water, and everything fast leaves a mark in it.** What the player sees is in
[docs/space-time-manipulation.md](../../../docs/space-time-manipulation.md#bent-time) and the Perception bullets of
[docs/superspeed.md](../../../docs/superspeed.md).

- **One picture of time for the clients.** `TimeFlow.fields` gathers every field (Between Seconds, Freeze,
  Perception, each service's `describe`) and `TimeFlow.style` names who moves faster than the world (field owners,
  sharing guests, speedsters at speed). `TimeFlowPayload` carries both, sent on change and once a second; fields are
  fixed where they began (see "area fields" below), so `sameAs` compares them whole and a walking caster resends
  nothing. The client asks `ClientTimeFlow.rate(x, y, z)` (1, 1/n, or 0 stopped) and `style(entity)`. A new kind of
  field is one more `describe`; anything that should slow on the client asks `rate`.
- **Every particle has a clock.** `mixin/TemporalParticleMixin` gives `Particle` a `TimedParticle` clock and
  `TemporalParticleEngineMixin` skips its tick until the clock is due and draws it with a slowed partial tick (the mob
  clock's trick, `ClientMobTime`). Smoke, splashes and explosions drift; stopped, they hang. `PowerParticle` follows
  server fields too (not a scene's film), except the time power's own (see "Frozen effects" below).
- **Rain on its own clock.** `mixin/TemporalWeatherMixin` swaps `LevelRenderer.ticks` and the partial tick inside
  `renderSnowAndRain` for `ClientTimeFlow`'s weather clock, which runs at the camera's rate, and skips `tickRain`
  (splashes and patter) as often. The clock always runs (at 1 when nothing is slowed), so rain never jumps.
- **A speedster is dragged, not frozen or freed.** `PlayerTimeSlow.update` uses `TimeFlow.drag` instead of the field's
  1/n while a speedster's `STRIDE` is on: `DRAG_SLOW` 0.55 in someone else's slowed time (never their own Perception: `AdvancedTechniques.othersPerceptionReaches`; Trello, November 2026, it read as Accelerate switching off), `DRAG_STOP` 0.4
  stopped. Their hands keep full attack speed. It rides the same attribute modifier, so flight scaling
  (`SlowedFlightMovementMixin`) and the client follow for free.
- **A floor under fuses.** `TimeFlow.fuse(interval)` is at least `FUSE_INTERVAL` (6) once time is slowed: a swelling
  creeper's mob interval (`TemporalMobTime.interval`, so `MobTimeSync` tells the client) and lit TNT on both sides
  (`TimeSlowEvents`, `ClientTimeFlow.fuse`). A new "about to go off" thing gets the same floor.
- **Blur from distance, not time.** `SlowTimeEffects.blur` leaves an afterimage every `BLUR_SPACING + speed ×
  BLUR_STRETCH` blocks travelled, so the blur thickens with speed (easing toward two a tick) and a mover standing still
  leaves none. A fixed small spacing at a speedster's pace stacked thirty identical ghosts into a solid tube; fewer,
  fainter (`BLUR_STRENGTH`), shorter-lived ones read as a blur. `SpeedAfterimages.blur(player, at, yaw, tint, life,
  strength)` takes those per ghost; the speedster's ordinary running ghosts step aside while `SlowTimeEffects.blurring`.
- **Ground chips are real particles.** `TimeMote` is a `TerrainParticle` (the block's own texture) that grows in and
  shrinks out; spawned into slowed time it inherits the slowdown, so dust hangs and kicked spray arcs slowly. Stopped,
  spawn them at their height already (they will never rise). `settle()` drops them when time runs again.
- **Rings anchored in the world.** Shot wakes, footfall ripples and body rings are `SlowTimeEffects.Ring` records drawn
  live by `SlowTimeArt`. Ripples age by their spot's rate (a little faster, so a trail stays a trail); a shot's rings
  age in real time, or its wake would stretch twenty blocks behind a slowed shot. None age when stopped, and then they
  turn violet. A shot's rings sit `WAKE_SPACING` apart, each turned `WAKE_TWIST` round the line from the last, so the
  wake winds like the loose spring of rings behind a slowed bullet on screen (the first try, rings every 0.2 blocks,
  made solid tubes). Each ring is a faint slate edge in SOFT plus halo, body and core in GLOW, so it reads against a
  bright sky, and fades near the camera. A particle's clock starts due, or a blast in slowed time shows nothing for
  its first slowed tick.
- **Photographs:** `tools/slowtime-preview.init.gradle` (`uitest/SlowTimePreview`, flag `heroes.preview.slowtime`)
  shoots dust and rain, a traveller's blur, a creeper's slowed fuse and blast, shot wakes, Freeze, the resume and a
  speedster wading through Perception into `build/slowtime-preview/screenshots/`. It drives the real player with
  `keyUp`/`keySprint.setDown` and runs a side camera alongside with `TempestCamera.fix` each tick. Tests:
  `py -3 tools/test.py TimeFlowGameTests`.

## Reusable patterns from area fields (December 2026)

Server-wide time fields froze everyone on a server for one player's power (Trello 195). Since December 2026 Between
Seconds, Freeze and Perception fill a fixed column round the spot where they began (`fieldReach` AREA, 128
blocks; `SERVER` brings the old behaviour back). What the player sees: [docs/space-time-manipulation.md](../../../docs/space-time-manipulation.md#where-a-field-reaches).

- **One reach question.** `TimeFlow.reaches(dim, center, radius, level, at)` (horizontal distance, any height; always
  true when `serverWide()`), `TimeFlow.crosses(...)` for a shot's path this tick (closest point of the segment, so a
  fast bullet can't skip the edge) and `TimeFlow.within` for the client. Every service's `reaches`, `controlsShot`,
  `playerSlowInterval` and the client's `rate` go through them; never measure a field again anywhere else. Radii come
  from `TimeFlow.radius()` and `perceptionRadius()`, never a constant.
- **A field is fixed where it began.** `center` is final in each field record; nothing follows the caster, so walking
  in and out is just crossing the edge and the payload never resends for movement.
- **A slowed place that moves is a chain of fixed ones.** Redshift's Slow Light (`redshift/SlowLight`) lays circles along the
  runner's road, all one owner's, of the kind `TimeFlow.LIGHT`: never server-wide, blocks left alone, ember instead of
  amber. The chain is sent again only when it has grown by another circle. A new power that slows a place adds its fields
  in `TimeFlow`'s gathering, as `SlowLight.describe` does, and gets everything below for nothing.
- **Put the field in before the veil begins.** `TimeVeil.begin` asks who the field holds (`TimeStopService.isStopped`)
  to know who is fooled: a viewer outside, in normal time, sees the caster as they are (`seesThrough`). Starting the
  veil first marked everyone as frozen.
- **Each viewer remembers their own sighting.** A Veil keeps `watching` (who could still see the caster) and
  `sightings` (where each frozen viewer last saw them); someone who walks in freezes on the caster's pose at that
  moment (`TimeHeld.update` calls `TimeVeil.refresh` on entering or leaving stopped time). The reveal is per viewer:
  a clear for those who watched, a blink for those who were fooled. `perceivedTarget` returns the shadow only to a mob
  the field holds (`TemporalMobTime.interval != 1`); one outside chases the real player.
- **Draw the edge at its real size, from the field picture.** A set piece's scale is clamped to 64, so the field's
  own pulse (`TimeVeil.showField`, every 10 ticks) only draws the clock where it began. The edge is drawn every client
  tick from `ClientTimeFlow.fields()` (`TimeEffects.edges`, called from `SlowTimeEffects.tick`), which every player is
  sent: a line along the ground, broken at unloaded chunks, beyond 192 blocks of the camera and over cliffs, with a wall
  only within 48 blocks. Stopped fields are violet, slowed ones (Between Seconds, Perception) amber. The tint goes only
  to players the field reaches (`TimeVeil.tint`).
- **Three things kept the edge from showing, each fixed once.** (1) Clients are sent only the `WORLD_SURFACE` and
  `MOTION_BLOCKING` heightmaps; `MOTION_BLOCKING_NO_LEAVES` read -64 on the client, so the whole edge sat under the
  world. Find the ground on the client with `TimeEffects.surface` (down from `MOTION_BLOCKING` through leaves). (2) Drawn
  with the pulse, the edge faded to a tenth between pulses (strokes fade over their life), so it blinked twice a
  second, and it reached only those the pulse went to (radius + 64) and the piece's own cull (192 + scale). It is now a
  held set (`LightningRenderer.hold(key, draw)`: full strength, no fade or flicker, replaced each tick, gone a tick
  after it stops being drawn); use `hold` for any shape redrawn every tick. (3) A fixed-width line is thinner than a pixel 150 blocks off; the ground line is laid
  in pieces of 12 points, each tapering to the width of its ends (`LINE_PER_BLOCK`, about a pixel either side).
  `AreaFieldPreview` checks each by counting held strokes on the ring (`edgeStrokes`), not by eye alone.
- **Who it catches is the server's choice.** `TimeFlow.spares(owner, player)` reads `fieldsCatchPlayers` (ALWAYS, PVP
  through `Allies.spares`, NEVER); `TemporalSharing.spare` makes a spared player a guest each tick (no ring, its own
  `time.heroesevolved.spared` line), so voices, sight and mob rules all follow the guest rules already there.
- **Hints only for whom it reaches.** `TimeVeil.hint` checks `reached(caster, other, reason)` with the field's reach,
  and guests' veils send no hints at all.
- **Operators see and end fields.** `TimeFlow.status` (settings plus each field), `holds`, `end` and `endAll` back
  the console's "Time fields" row (`AdminEvents`, id `timefields`) and `/heroesevolved timefields`
  (`time/TimeFieldCommands`, which calls the same `AdminEvents` lines). Owners are found by UUID in the field's world
  as well as the player list, or game-test players' fields could never be ended (`AdminGameTests`, `admin.timefields`).
- **The place's clock is one question.** `TimeFlow.interval(level, x, z)` (1 running, n slowed, 0 stopped) answers
  for everything that isn't a creature, from the fields gathered once a server tick; every field start and stop calls
  `TimeFlow.regather()`, or a blast set off the same tick the field began was missed. Machines and random ticks
  (growth, fire, leaves) skip by `TimeFlow.skips` (staggered by position so a field's machines don't all run on one
  tick): `BlockEntityStallMixin`, `TimeBlockTicksMixin`. Scheduled ticks (water, lava, redstone, observers) can't be
  skipped, since vanilla forgets one once it runs: `TimeLevelTicksMixin` stretches one set inside a slowed field to n
  times its delay at `LevelTicks.schedule` (each world's tick lists learn their level in `TimeBlocks.load`, through the
  duck `TimeBlocks.TimeTicksOwner`, kept out of the mixin package), and `tickBlock`/`tickFluid` set one that comes due in
  stopped time again for the next tick. Everything held goes on the tick time runs.
- **Blasts are taken at `ExplosionEvent.Start` (lowest priority) and cancelled** (`TimeBlasts`). `ServerLevel.explode`
  sends its bang packet even after a cancelled start, so `TimeBlockTicksMixin` withholds it for a taken blast
  (`TimeBlasts.taken`). A paced blast runs vanilla's rays at once, so every Detonate listener still has its say (force
  fields, story-protected blocks, village repairs); its own lowest Detonate listener empties the creature list and
  records whom another listener took out as spared. Blocks break shell by shell through vanilla's `finalizeExplosion` on
  a `toBlow` it fills and clears (drops, fire and TNT chains as vanilla; a block changed since the rays ran is left
  alone); creatures get a copy of vanilla's blow (`ExplosionAccess` for its calculator and source, `hurtMarked` so a
  player's push is sent). A held blast calls `explode`/`finalizeExplosion` and sends `ClientboundExplodePacket` itself
  when time runs. The front moves `TimeGeometry.blastStep(rate)` on the server and in `TimeEffects.blasts`: the
  `TIME_BLAST` cue's height over the heart says held (0.5), front (1 + front) or done (-1), re-sent every 10 ticks, and
  the client carries its copy on between at the place's own rate (held strokes, like the edge).
- **Rain is clocked per column.** `ClientTimeFlow.rainClock(x, z)` is a plain clock less the ticks the slowest field (or
  scene) over that column has missed (`LAGS`, one per field picture and scene key). `TemporalWeatherMixin` swaps only
  the reads that drive each column's fall (`ticks` GETFIELD ordinals 2 and 3, partial-tick LOADs 3 and 4, with
  `@Local MutableBlockPos` for the column), keeps the camera's clock for the rest, and gates splashes and the patter by
  `ClientTimeFlow.splashes`. If a Minecraft update moves those reads, rain inside a field stops hanging: look at
  `AreaFieldPreview`'s rain shot.
- **A click's reach is the crosshair's, not feet to feet** (December 2026, "make sure a right-click brings a player
  into the freeze"). `TemporalSharing.include` measured `distanceToSqr` against `entityInteractionRange()`, so a click
  that landed on a player's hitbox about three blocks off did nothing; it now asks `canInteractWithEntity(target, 1)`,
  the same test (and slack) the interact packet passes. And the shot catch (`client/SpeedHands.use`) took any stopped
  shot along the aim within 7 blocks, even one hanging behind the player under the crosshair (arrows fired at someone
  in stopped time hang beside them): a creature under the crosshair nearer than the shot now gets the click.
  `TemporalSharingGameTests.aRightClickThatReachesAPlayerBringsThemIn` walks a player in from out of reach and checks
  that every click the packet would let through brings them in.
- Tests: `AreaFieldGameTests` (fixed spot, any height, walking in, mobs outside, who is spared), `TimeBlocksGameTests`
  (water and a hopper held, a stretched tick and a machine running one tick in n, a held blast and a paced one).

## One rate for everything a slowed field catches (December 2026, 1.2)

The user, running a server: "Bullets move a bit too fast, players can move a bit too fast as well. If Space-Time gives
them the ability to join, they should have a clock under their feet." What the player sees:
[docs/space-time-manipulation.md](../../space-time-manipulation.md#how-slowed-time-holds-what-it-catches).

- **What each thing did before.** Creatures: their ticks skipped (`TimeSlowService.shouldSkipEntityTick`, the mob clock),
  exactly 1/n. Shots: `min(1/n, CATCH_SPEED / speed)` of their velocity, so anything faster than `0.4 n` blocks a tick
  (every bullet) flew at 0.4 blocks a tick at every level: the cap *replaced* the field's rate instead of stacking with
  it, and a Level 5 field (1/20) slowed bullets no more than Level 1 (1/7). Players: only `MOVEMENT_SPEED` and
  `SWIM_SPEED` were cut, which is ground (and water) acceleration; air control (`getFlyingSpeed`), the sprint-jump
  impulse, jump strength, gravity and knockback ran at full speed, so a caught player bunny-hopped at nearly normal
  pace, fell at full speed, and drew bows, ate and fired guns at full rate. TaCZ's explosive fuse counted real ticks.
- **Shots: `ProjectileTimeService.scale(speed, interval)`** is the one rule: speed counted at most `SHOT_CEILING` (2
  blocks a tick), times 1/n, never above `CATCH_SPEED`. Slow shots are unchanged (`min(speed, 2) / n` is `speed / n`).
  The client gets the result in `TemporalProjectilePayload` as before, so both sides agree.
- **Players: one synced attribute, `PlayerTimeSlow.RATE` (`heroesevolved:time_rate`).** `PlayerTimeSlow.update` is
  still the only place that decides how slowed a player is; it now writes the rate there (and to `ATTACK_SPEED` and
  `BLOCK_BREAK_SPEED`), and no longer cuts the stride, which only a dragged speedster keeps. The attribute syncs to the
  player's own client, which moves them, so client and server read the same `PlayerTimeSlow.rate(player)`; game-test
  players read it on the server. Don't read `ClientTimeFlow.rate` for the local player's own slowing: that picture
  doesn't know who the server spares.
- **Slow motion is "vanilla's own path, one tick spread over n".** `mixin/SlowedPlayerTimeMixin` wraps the `travel`
  call in `LivingEntity.aiStep` (so `Player.travel`'s flight branch is inside it) with `PlayerTimeSlow.travel`: vanilla
  runs as ever, each `MoverType.SELF` step inside is cut to the rate (`SlowedFlightMovementMixin` asks
  `PlayerTimeSlow.step`), and the velocity change travel made is kept only once a whole tick has gathered (each move adds
  the rate, counted per player, not read from game time: a test that runs `aiStep` 84 times in one tick still counts
  84); on the other moves the velocity is put back. Impulses set before travel (a jump, the
  sprint boost, knockback) stay whole. So a jump rises exactly as high and carries exactly as far, taking n times as
  long. **Blending the velocity change by the rate every tick failed:** it integrates vanilla's arc finer than vanilla's
  one-step tick does, and a slowed jump rose 1.08 blocks instead of 1.25 (`SlowedTimeBalanceGameTests` caught it). On an
  axis a collision stopped, vanilla's answer is kept (the ground's -0.0784 under your feet, a wall's 0), or a player
  would keep pushing into a wall and shoot off its end. Cutting the stride as well would slow ground speed by the rate
  twice: one factor, one place.
- **Looking round on the slowed clock** (December 2026, "I shouldn't be able to look around super fast"). Walking,
  swings and melee were slowed but the mouse turned the head at full speed. `mixin/SlowedLookMixin` (client) wraps
  `MouseHandler.turnPlayer`'s `LocalPlayer.turn` and scales both angles by `PlayerTimeSlow.lookScale` (the synced rate,
  floored at `LOOK_FLOOR` .25, so a strong field doesn't leave the camera stuck; 1 for anyone free). It reads the same
  synced rate as everything else, so an area field and a server-wide one slow it alike; the slowbalance preview checks
  the hook is in and the scale is the floor. Voices in slowed time drag out instead of falling silent: see
  [telepathy.md](telepathy.md), "Slowed time drags instead of silencing".
- **Never key a map of players by `Player` for both sides at once.** An entity's `equals` and `hashCode` are its id,
  and in single player the client's player and the integrated server's share one, so `PlayerTimeSlow`'s gathered
  share (one map, two threads) counted both sides' moves on one entry: on the client a slowed jump kept its rising
  speed for 3 moves of 7 and rose 1.07 blocks instead of 1.25 (the game tests, server only, never saw it; the
  slowbalance preview did). It is one map per side now (`gathered(player)`); do the same, or key by identity.
- **Item use on the slowed clock.** The same mixin cancels `updateUsingItem` unless `PlayerTimeSlow.due(player)`: one
  tick in n, staggered by entity id from game time, like the mob clock. Bows, food, crossbows and tridents all follow.
- **Guns go through `TaczLink`** (`slowedTrigger`, `holdFuse`; see [weapons-and-dampener.md](../weapons-and-dampener.md)).
- **The guest's clock rides the field picture.** `TimeFlowPayload.Mover` carries `host` (the traveller's entity id, -1
  for none), set by `TimeFlow.mover` only while the guest stands in that traveller's own field
  (`TemporalSharing.host`: a touched or spared guest of Between Seconds or Freeze, not a speedster's Perception
  guest). `client/effects/GuestClocks` keeps one clock per guest (built in over `BUILD` ticks, shrunk away over `GONE`
  where they last stood) and `TimeArt.guests` draws it as a set piece (the shared `face` primitive flat on the ground,
  plus a thin ring like the field's edge): shapes through `EffectShaders`, so it holds under a shader pack, and skipped
  for anyone `TimeVeilClient.hidden` hides the guest from. Network version 184.
- **Power melee waited on the world's ticks** (December 2026, "you can still jump normal speed and punch normal speed
  with power melee"). Every fighting engine (`ComboStyle`, `PyroCombat`, `ElectroCombat`, `HydroCombat`) set its gap,
  combo window, dodge cooldown and loaded counter as `now + ticks`, and `StyleMotion` ran dashes by real age and opened
  evasion, brace and cushion windows in real ticks, so a caught fighter struck as fast as a free one. Each now asks
  `PlayerTimeSlow.stretch(player, ticks)` (ticks over the synced rate, unchanged for anyone free, a holder, guest or
  joiner), and a dash's age advances by the rate each tick, so it covers its whole path n times as slowly. The arm's
  swing (`getCurrentSwingDuration`, `SlowedPlayerTimeMixin`) stretches the same way on every client. A new timer a
  fighter waits on goes through `stretch`, not world ticks. **Plain jumps were already slowed:** the slowbalance
  preview now jumps on the real client (12 ticks free, 84 caught at 1/7, as high); its first try failed only because
  `TimeSlowService.start` fields last ten seconds and the field ran out mid-jump. A speedster at speed is still the
  exception by design (dragged stride, full rate), so they jump and strike at full pace in others' slowed time.
- Tests: `SlowedMeleeGameTests` (a caught jump and swing in an area and server-wide; a firebender's and a cryokinetic's
  strikes and dodge waiting n times as long; a joiner striking at full pace), and `SlowedTimeBalanceGameTests` (bullets and arrows at both levels, the fuse, a caught sprint and sprint-jump
  driven through `aiStep`, a bow drawn over real ticks, the gun gap and a held second shot, a guest's clock gained, lost
  on walking out and back, at the field's end and in Freeze).

## Joining someone else's time with your own key (December 2026, 1.2)

The user: "if Empathic Mimicry uses Time Manipulation, or two time users at once are slowing down time, other abilities
like Speedsters/Space-time should be able to toggle their slow/stop abilities to join into that slowdown or stop". No
such toggle existed on main (the guest's clock did: only an invitation brought anyone in). What the player sees:
[docs/space-time-manipulation.md](../../space-time-manipulation.md#joining-someone-elses-time).

- **A join is a guest record, not a new exemption.** `TemporalSharing.press` makes the joiner a `Guest` (`joined`
  true) of every field they stand in, so every existing "moves with" check frees them at once: `playerSlowInterval`,
  the stop field's `getContainingField`, Perception's interval, the veil, voices, the clock (`host`). A second list of
  "players free in time" would have needed every one of those copied.
- **Two fields are two guest records.** A joiner standing in two fields is a guest of both owners, or the other one
  still holds them (slowed time takes the slowest field, stopped time any field). `TemporalSharing.joiners` runs each
  tick: crossing into another field joins it, one field ending removes only its records (`end(owner)`), and the join
  itself (`JOINERS`) lasts until the same key is pressed again or no other field is left in their world.
- **One question: which field holds this player.** `TimeFlow.holding(player)` (someone else's field reaching them whose
  owner they don't move with; stopped first, then the slowest) answers "may they join" and a runner's drag
  (`TimeFlow.drag` asked `stoppedAround`/`TimeSlowService.reaches`, which counted fields a guest moves freely in, so an
  invited speedster was dragged at 0.4 in a Freeze they were free in).
- **A frozen player's press must get through.** `PowerRules.canAct` refuses anyone `TimeStopService.isStopped`, so the
  join is asked in `AbilityUseService.activate` before that refusal, with `PowerRules.canActHeldInTime` (everything
  else `canAct` asks: dampened, Eclipse, cryo, downed). A new "you may press this while stopped" goes there too.
- **Keys by id, Echoes by what they copy.** `TemporalSharing.timeKey` takes `time_slow`, `time_stop` and
  `superspeed_perception`; an Echo is read through `MimicryService.shown` (the copied definition) and `echoLock`, a
  set's copied Perception by its own id. Shift skips the join (Shift + Freeze still starts your own with a
  companion), and once joined only the key that joined lets go, so the other key can still cast its own field.
- **Joined guests outlive their owner's bad moment.** Invited guests go when the owner can't act (`canAct(owner)`); a
  joiner stays while the field exists, because a field whose owner is frozen in a third field still slows whoever it
  reaches, and letting the joiner go would only catch them in it again.
- **A borrowed field survived a stop it shouldn't have lost.** `MimicryService.isBorrowingConstructPower` asked
  `canAct`, so an empath's borrowed Between Seconds ended the tick another traveller's Freeze froze them (an
  owner's, gated on `awakened`, didn't). It asks `canActHeldInTime` now. `TemporalSharing.include` asked `awakened`
  and so an empath couldn't invite anyone into a borrowed field; it asks `SpaceTimeService.wields`.
- **Owners of game-test fields.** `TimeFlow.owner` falls back to each service's kept owner
  (`TimeSlowService.owner`, `TimeStopService.owner`, `AdvancedTechniques.perceiver`): a `FakePlayer` is in neither the
  player list nor its level.
- **The note says how.** `TimeHeld.JOIN` (4) rides on the held state for a time user who `mayJoin`; `TimeHeldClient`
  adds `time.heroesevolved.held.join` to the note. Network version 189.
- Tests: `TimeJoinGameTests` (an empath's borrowed field joined and let go, a frozen empath and speedster joining a
  Freeze, a borrowed field outlasting another's stop, two overlapping fields, two apart and walked between).

## The Rewind dial and The Other You (Trello #200, December 2026)

Walk the Past (recording an area, visiting it with echoes, revenge on an echoed killer, paradox damage) is gone, with
no migration (there were no worlds to keep): `TemporalSnapshot*`, `TemporalEcho*`, `TemporalRevenge`,
`TemporalParadoxService`, the `temporal_snapshot` dimension and the `temporal_paradox` damage type were deleted. Its key
(V, `AbilitySlot.QUINARY`, tier 5) is now The Other You, `time_second_self`. What the player sees is in
[docs/space-time-manipulation.md](../../../docs/space-time-manipulation.md), "The Rewind dial" and "The Other You".

- **A tap and a hold on one key: pay the tap at the press, settle at the commit** (`time/TimeRewindDial`). `activate`
  runs before `AbilityUseService` takes payment, so it reads what the press is about to charge with
  `AbilityUseService.chargedEnergy`/`chargedCooldown` (the table, ranks and discounts, the same numbers the press
  takes) and hands them to the dial. The release (`AbilityAction.release`) commits: under `TAP_TICKS` it is a tap
  (fifteen seconds), else what the dial reads. The commit consumes or restores `paid * (factor - 1)` and restarts the
  cooldown at `cooldown * factor`; a cancel (Shift, death, riding, logout) or a fold that fails refunds everything and
  clears the cooldown. **Releases are never trusted:** a dial that has stopped at its cap commits after
  `SETTLE_TICKS`. The cap is the least of 30 s, what is recorded (`TimeRewindService.reach`) and what the stamina
  left can pay for; an overexerted press is held to the tap. Every history store keeps `LONGEST_SECONDS` now
  (`TimeRewindService.KEEP_TICKS`, `TimeRewindBlocks.RETENTION_TICKS`), and every rewind path takes its seconds
  (`rewind(player, seconds)`, `findTarget(..., ticks)`, `mark(player, seconds)`), with the travel time growing a tick
  a second past fifteen.
- **The second body is `ShapeDecoy` in self mode, not a new entity.** `setupSelf(player, hit)` gives it the player's
  max and current health and routes every `hurt` to a predicate (`SecondSelf.hurt`: armour through `CombatRules`,
  anger kept on it), which calls `takeHit` for the real damage; its own tick does nothing. `ShapeDecoyRenderer`
  dresses it from its owner (`client/effects/Likeness`: skin, armour, held items) when `speedster() || secondSelf()`.
  **Don't name a method `self()` on an entity:** NeoForge's `IEntityExtension.self()` already has that name, and a
  `boolean self()` doesn't compile against it (hence `secondSelf()`).
- **Dying in one body wakes you in the other** with a `LivingDeathEvent` handler at `EventPriority.HIGH` that cancels
  the death (`SecondSelf.dying`). It skips `BYPASSES_INVULNERABILITY` (the void, `/kill`), so those deaths stand.
  `TimeRewindService.died` listens at `LOWEST`, so a cancelled death never offers the death rewind: keep any new
  "this death didn't happen" handler above it. `BossLives.died` is the one at `LOWEST` too (it must run after every
  life-saver), so the rewind's listener asks `BossLives.spares` instead of trusting the order (see "Rewind and
  bosses").
- **A follow-up press is free, and swallowed while it can't act.** `SecondSelfAction.followUp` is V's swap or (Shift)
  the job while the body stands; while it is still tearing out (`active` but not standing) it returns true so the press
  isn't read as a second cast.
- **The server and the drawing share the tear.** `SecondSelf.TORN` is `TimeMotion.TORN`: the ghosts
  (`TimeGhostPayload.echo`) slide from you to the side between `TORN` and `SOLID`, the body stands at `SOLID`, and
  `TimeArt.split` (`Piece.TIME_SPLIT`) peaks at the same tick. `Piece.TIME_OTHER`, re-sent every second, is the clock
  over its head; its scale is the share of the minute left (clamped at 0.05, the client's floor).
- **Work a creature does for you posts its `BreakEvent` only at the real break.** The other self digs at vanilla's pace
  for the held tool (`SecondSelf.pace`, with the player's mining efficiency), shows crack stages with
  `destroyBlockProgress(body id)`, and asks `WorldMutationPolicy.canEdit(player, ...)` only once the block is due, then
  takes `Block.getDrops(state, level, pos, be, player, tool)` into its pocket and wears the tool. The vein is a
  breadth-first walk of the same block, capped (`VEIN_MOST`, and `seen` at four times that).
- **A body that works away from you holds its chunk** with `VillageTickets.hold(level, pos, "second_self:" + uuid,
  SPOT)` every tick and `release` at the end, and reads no block where `hasChunkAt` is false.
- **The split map is walked as a copy and each entry checked** (`SPLITS.get(uuid) == split`): a blow the other self
  strikes can kill a player and end another split mid-walk. Logout folds back; `ServerStoppingEvent` ends every one.
- **Admin:** the console's "The Other You" row and `/heroesevolved otherself list|split|stop|stopall`
  (`SecondSelfCommands`) both run `AdminEvents`; `SecondSelf.status()` is the live line.
- Tests: `SecondSelfGameTests` (the tear, swap, death switch, the other dying, mining and handing over, a fight order,
  stopping) and `RewindDialGameTests` (tap, depth, cost and cooldown scaling, refunds).

## Rewind's ghosts play back a pose tape (Trello #231, December 2026)

The user found the ghost of where Rewind lands "too jittery" and that it "doesn't record movements properly". Three
causes: the server re-sent the marker every 5 ticks at its last whole `Sample` (so it hopped four times a second, up to
a block at a sprint), the client drew it standing stiff with arms down, and it turned by the look yaw, not the body.

- **The client keeps a tape** (`client/effects/PoseTape`): every client tick, for the local player and up to 24 others
  within 96 blocks, the position, body and head yaw, pitch, stride (`walkAnimation`), swing, swim, glide, crouch and
  riding, keyed by the world's game time (which the server keeps in step, so "N ticks ago" means the same moment on
  both), half a minute long. `PoseTape.ago(entity, back, partial)` interpolates between ticks; a gap of more than three
  ticks is a cut and returns null. `PoseTape.pose` and `orient` pose a `PlayerModel` and turn the body (crouch drop,
  swim and glide tip) as the player renderer does.
- **The marker stands in films too, unless the film says no.** It trails its owner by fifteen seconds and only they see
  it, so in Sylar's death it stood beside him, see-through, where they had run him through. `showMarker` asks
  `LastCut.watching`; a new film of a Space-Time owner longer than fifteen seconds needs the same line.
- **`TimeGhostPayload` carries `back`** (ticks ago; network 192). The marker replays the tape at `back` every frame,
  easing toward a new depth (`TimeGhosts.EASE`) so the dial's ghost slides along the path, and refuses a frame more than
  3 blocks from the server's spot; without a tape (just logged in) it glides between the server's spots. Rewind's echoes
  along the trip (`RewindTravel.Stop.time`) are posed from the tape at their own moment. Echoes with `back` 0 (Fold
  Space, The Other You) keep the current pose.
- **The landing is the exact tick** (`TimeRewindService.spot`): `TimeRewindPlayers.pointAt` interpolates the 2-tick path
  at `now - ticks`, used when it falls inside the target sample's 5 ticks, in its world and within 4 blocks of it;
  otherwise (across a death, a portal, a teleport) the sample's own spot. The world still goes back to the sample.
  The marker, the dial's marks, the obstruction check and the teleport all use the same `spot`, so the ghost stands
  where you land. Test: `RewindTravelGameTests.aRewindLandsOnTheExactTickItsGhostShows`.

## Frozen effects and frozen hands (Trello #292, December 2026)

- **Set pieces carry a hold, and a held piece's age is pinned, not counted.** `SetPieceClient.Active` has a `Hold`:
  `rate(...)` gives each piece's pace each tick (0 stopped, 1/n slowed, 1 free). Stopped, its age is pinned
  (`frozenAt`); slowed, the lost part of each tick joins an `offset` and the frame between ticks moves at the rate too;
  when it runs again the drawing goes on exactly where it was. A first
  try counted a tick per client tick instead, and the piece crept a tick every second or so, because its age follows
  the server-synced world clock and client ticks don't (`FrozenEffectsPreview` caught it). A piece bound to a mob already follows the mob's clock
  (`ClientMobTime`), so `rate` skips those, and the time power's own pieces (`TIME_*`) keep their pace. A piece that
  stays put runs at its spot's rate unless it is a mover's; one that flies (origin and target more than 1.5 blocks
  apart) runs at the slower of its two ends, and a mover's shot flies its first `leave` ticks (a third of the piece,
  at most 3) at full pace so it visibly leaves the hand. Ask `ClientTimeFlow.fieldRate`, never `rate` or `stopped`:
  `stopped` is true for the field's owner too, and `rate` includes a scene's film, which times its own pieces.
  **For a piece on somebody, ask `fieldRate(entity)`:** held light (Slow Light, the Red Signal Lamp) spares its holder and
  their friends on the server, but they aren't movers, so by place alone the lamp's own beams ran at a sixth and hung five
  seconds after its light was out. A photograph taken by the piece's age showed the ground no longer red at tick 24 of 106.
- **A stopped creature still finishes the client's smoothing.** The client draws every creature about three ticks behind
  the server, so cancelling its tick the moment time stopped left it short of where the server held it: 5.4 blocks for
  the End Dragon on a breath run, and powers aimed at the one on screen met nothing. `ClientMobTime.settle` carries the
  body and its hitboxes the last of the way over three ticks, then nothing moves. Measured by `SealTimePreview`.
- **The art's own flicker holds too.** Art classes took flicker, crackle and spin from `c.level.getGameTime() +
  c.partial`, so a pinned jolt kept re-rolling its sparks. `Canvas.lag` is how far bent time has held the piece being
  drawn; `Canvas.tick()` / `tickPartial()` (and `time()`) are the world clock held back by it. New art uses those for
  anything that moves; keep `level.getGameTime()` only for comparing against start ticks (`superseded`).
- **Power particles follow the field.** `TemporalParticleMixin` gives a `PowerParticle` the field's rate (stopped and
  slowed) unless a mover is within 2.5 blocks, or it is the time power's own: `PowerParticle.timeless(...)` wraps
  `TimeEffects.play`, and every particle (and lightning stroke) spawned inside it is marked `isTimeless`.
- **Effects with their own clocks use `client/effects/EffectClock`:** the same pinned hold, for `LightningRenderer`'s
  strokes, `CryoMeshVisuals` (shards, ribbons) and `CryoSkillVisuals` (lances, snaps, looms). Each keeps one per
  piece, ticks it with its raw age and `EffectClock.rateAt` / `rateAlong`, and draws at `age(raw, partial)`. A new
  renderer that keeps its own list of timed shapes does the same. Effects on a body (frozen ice, radiation glow, a mark's
  cracks) and server timers need nothing: the body and the server tick are held already.
- **A held player is refused at every door, not one.** `StoppedTimeInputMixin` cancels the packets, but three ways in
  went round it: `FightingStyles.strikeInput` (its fallback is `player.attack`), `AttackEntityEvent`
  (`TimeStopEvents.onAttack`, HIGHEST), and TaCZ's own shoot packet (`TaczLink.held` in `fire`/`shot`). Each asks
  `PowerRules.immobilized`. On the client `TimeHeldClient` zeroes movement input, motion and attack/use keys while
  `TimeHeldClient.stopped()`, so the player's own screen agrees. Test: `AreaFieldGameTests.someoneHeldInStoppedTimeCantHitAnything`.
- **Checked in a real client** by `tools/frozen-effects-preview.init.gradle`: a jolt and a frost blast from someone
  else, each piece's age read at the stop and 1.5 s later; then a jolt in slowed time (it must move 8 x the rate in 8
  ticks); then an area stop with a jolt inside (held) and one 180 blocks out, started on the client because a server
  piece reaches only about 130 blocks (runs on). A preview's stopper must wield Space-Time
  (`SpaceTimeService.wields`), or `TimeStopService.tick` ends the field the tick it starts. A stop reaches the client
  two or three ticks after it starts on the server: read anything about it at least five ticks later.

## One key for slowed and stopped time (Trello #271)

H (`time_slow`) holds three speeds and Freeze; Z (TERTIARY) became Trade Places (`time_trade_places`). The ids
`time_slow` and `time_stop` were kept, so loadouts, ranks, balance rows and poses still match.

- **Speeds live in `TimeGeometry`:** `SPEED_INTERVALS` {5, 10, 20}, `SPEED_LEVELS` {1, 3, 5}, `SPEED_DRAINS` {3, 4, 5}
  and `speeds(powerLevel)`. They replaced the five `slowLevel*TickIntervalTicks` configs. `TimeSlowService.start(p,
  tier)` and `hold(p, tier)` still take a tier (tier 1 is Slow, tier 2 Slower, tier 3 and up Slowest), so tests,
  previews and the awakening reflex didn't change. A test that relied on the old tier-1 rate of 7 now starts the speed
  it needs.
- **The wheel rides on the stamina flags.** `StaminaPayload.timeSpeed(speed, speeds)` packs the held speed and how
  many are open. `ClientTimeSpeed` cancels `MouseScrollingEvent` only while a field is held with two or more speeds, no
  screen is open and the sneak key (`options.keyShift`) is down, and sends `TimeSpeedInputPayload(±1)`. A plain scroll
  was the speed until December 2026; players scrolling the hotbar in slowed time kept changing it, so it moved to
  Shift. Drivers that turn the wheel hold `keyShift` round the scroll (`SlowTimePreview.wheel`). `TimeSlowService.shift` then clamps the speed, sets the
  field's interval, restarts the drain, and calls `TimeFlow.regather()` so every caught body and the clients change
  rate at once. Copy this for any held move with modes picked by the wheel. Never read a key's state on the client to
  decide it.
- **A Shift mode priced as its own move: `Ability.modes()` plus `AbilityAction.priced(context)`.** Freeze is no key's
  action now, but it keeps its balance row, its practice discount (counted from its own Level 6 unlock), rank, recovery
  and rank-up. `priced` returns `TIME_STOP` when the press is a Freeze, and `AbilityUseService.chargedEnergy`,
  `chargedCooldown`, the cooldown id, `AbilityRanks.used` and the Mimicry Echo all ask it. `modes()` lists it so
  `BalanceDumpGameTests` dumps it under the key's band and `PowerBalanceGameTests` counts it as a core action. Pricing
  it through the key's own action gave the wrong practice discount (counted from Level 1: 16 stamina, not 20).
  **`AbilityUseService.activate` asks `priced` once, before `activate`,** and uses that action for the cost, the
  recovery and the rank-up: asked again afterwards, the Freeze already has its field, so `freezing()` is false and the
  press recovered and ranked as Between Seconds (two seconds, not ten). `TimeSpeedGameTests.shiftHFreezesFromLevelSix…`
  checks both.
- **Turning a slow into a stop is a `followUp`:** Shift + H while slowed runs before `deactivate` would end the slow,
  pays Freeze through the same `chargedEnergy` and `chargedCooldown`, and refuses with its own recovery message.
- **Trade Places** (`TradePlacesAction`): it looks with `Targeting.livingEntityInSight(TRADE_RANGE 32)`. The boss
  question is `Signatures.boss`. A foe (a monster, anything hunting you, a player you could fight who isn't crouching)
  only has to fit (`noCollision`, chunks, border), so it can be put in the fire you stood in. Anyone else must be
  `SpaceTimeService.safe`. **A FakePlayer's connection ignores `teleportTo`**, so move it with `moveTo` when the
  teleport didn't take. **Vanilla's teleport packet slides a mob over three ticks**, which across 12 blocks read as the
  husk skating past (photographed), so `SnapBodyPayload.send` follows it and `ClientSnap` places the body at once. Group
  Teleport's companions still use the plain packet; copy the snap there if their slide ever reads wrong. Game-test players are not in the level's entity lists, so a look can't find one; tests trade
  with a villager.

## Stopped Clock, Shortcut, and them only (December 2026)

Each is its own class reading `TimeGeometry`'s `CLOCK_*`, `SHORT_*` and `BACK_*`:

- **`time/StoppedClock`** (Stillness): out of time for `CLOCK_TICKS`. `outside(player)` is one more question in
  `PowerRules.canActHeldInTime`, and `AbilityUseService` lets any power key end it before that refusal. Damage is
  cancelled at HIGHEST priority (only `BYPASSES_INVULNERABILITY` lands), the body is re-anchored each tick, and
  `TimeHeld.OUTSIDE` (3) freezes the client's input as stopped time does, with no note. Shots inside the shell are kept
  with the motion they came in with and thrown back reversed (Return to Sender: faster, homing with `SpaceTimeSkills.home`).
  The shell is re-sent each second; `CLOCK_FIRST` added to the first sending's scale makes only that one play the build.
- **`time/Shortcut`** (Wayfinder): three strikes through folded space, `TimeGeometry.foldSide` picks right, left, above;
  the third pulls the foe to `SHORT_PULL` in front of you unless it is a boss or held in stopped time.
- **`time/TakeItBack`** (Rewrite the Moment right after a dodge, `Rewrites.Way.THEM`): foes within 32 blocks of anyone who could use it are sampled every `BACK_SAMPLE`
  ticks (place, yaw, health, helpful effects); the cast restores the sample `BACK_TICKS` old, or the oldest kept.
  Game-test players aren't in the player list, so a test registers one with `watchFor`. A lost foe's blows are cancelled
  in `blows` and its target cleared each tick until `BACK_LOST`.

## Rewind and bosses: fixed in time (December 2026)

The user: "if a Space-time user dies during a boss fight, when they go back the boss disappears and such. Make sure
rewind works perfect on bosses." A rewind put back only what an entity saves (`load(tag)`), and a boss's phase, bar,
party, arena and moves live in its fight's own classes. What it broke, and the rule now (`time/FixedInTime`, one
question for "does a rewind touch this?"):

- **Bosses and their fights are never recorded, reloaded, re-created or un-made.** `FixedInTime.entity` is asked by
  `TimeRewindEntities.capture`, `born`, `unmake` and `restore`. Before: a live boss loaded its old health but kept its
  new phase; a dead or carried-off one came back as an inert copy nobody ran (a Dragon the frozen `Encounter.dragon`
  never saw, a Riftwing that threw on its first tick and crashed the server, a Sylar no fight directed); one born since
  was discarded (Inheritance Sylar un-made counted as `!isAlive()`, so the finale was won for free). Fixed: any
  `PartEntity` (the Dragon's eight parts have the Dragon's type, so each rewind near it made eight new Dragons:
  NeoForge's `Level.getEntities` includes parts), bosses (`TelepathySkills.boss`), shots whose owner is fixed,
  story actors and civilians anywhere, Riftwings, Sylar's echoes, the Wither's brood, End crystals in the End, and
  everything in a scene's own world (the city, Sylar's hall, Level Five, the Ossuary, the Asylum) except items,
  experience, falling blocks and lit TNT. A new fight entity whose state lives outside its NBT goes here. A Riftwing
  that isn't its brood's (`SealBrood.wings`) discards itself before reading its path.
- **A fight's ground stays as the fight left it.** `FixedInTime.ground` (the End's arena while `EndBattle.current()`
  is set) is skipped by `TimeRewindBlocks.restore` and `canOccupy`. The Ossuary, the hall and Level Five already
  refuse every `BreakEvent`, which the restore's `WorldMutationPolicy.canEdit` posts, so their scars were safe.
- **A finished fight is settled.** Every end of a fight calls `FixedInTime.settle` (Wither victory, `EndBattle.settle`
  at victory, completion and cleanup, `SylarDuel` win and `clear`, `CollectionArena.close`, `FrozenCityFight.end`)
  with its place, reach and fighters. `TimeRewindService.rewind` asks `FixedInTime.refusal` first: no rewind back
  across it from or into that place, nor by its fighters anywhere (their prizes are in their packs, and a rewind
  reloads inventories; the city's put-back would be undone). It also refuses crossing into or out of a scene's world,
  except a death undone back into the Ossuary while the Wither still fights (`FixedInTime.undoable`, which `died`
  asks before offering).
- **A respawn is a new `ServerPlayer`:** fights that held the old object lost the player. The Wither kept the dead body
  in `MEMBERS` and its party, counted nobody fighting, and `resetAttempt` discarded the Wither twenty seconds later
  (the user's "the boss disappears"); the respawn handler had also cleared their way home. Now every landing ends in
  `restorePlayer`, which calls `FixedInTime.landed` (`WitherArena.landed`: back in `MEMBERS` and `boss.join` as the
  new body); the End and the duel re-join anyone standing in them on their own tick. Outcomes credit the live player
  (`WitherArena.members`, `Encounter.live`), so a fighter who died and came back keeps their rematch tier.
- **Nothing fires while a death can be undone.** `FixedInTime.returning(id)` (an offered death rewind, or a trip back
  under way) holds the Wither's `emptyTicks` and idle heal, the End's `empty` and idle heal, and the duel's "everyone
  down"; `WitherEvents.respawn` keeps the way home.
- **A death undone gives its life back** (the user: "Give it back"). The rewind's copy of a player
  (`TimeRewindEntities.tag`) keeps the lives they had spent then, and `restorePlayer`, where every landing ends, calls
  `BossLives.rewound`: it lowers each fight's count to what it was then, never raises it (a life restored since stays
  restored), and never touches a spent last light or anyone in the Asylum.
- **The last light is no death.** `BossLives.died` and the rewind's death listener both run at `LOWEST`, in an order
  nobody chose. When the rewind's ran first it offered to undo a last life, and the rewind carried the player out of
  the Asylum back into the fight. `BossLives.spares` answers in either order (`COUNTED` marks a death it has counted
  as one that goes on; `Asylum.held` is `fell` without its side effects).
- Tests: `FixedInTimeGameTests` (the rule, the reach), `WitherGameTests` "Rewind" (the Wither keeps its wound; a death
  rewind back into the same fight; no rewind past its fall; the last light isn't offered), `EndBattleGameTests`
  "Rewind" (one Dragon after a rewind beside it; Inheritance Sylar can't be un-made; a pending death holds the finale).

## Cracked time: after Sylar's dying strike (2.0 part one, December 20, 2026)

Player page: [space-time-manipulation.md](../../space-time-manipulation.md), "Cracked time". One world flag,
`time/TimeCrack` (saved data `heroesevolved_time_crack`), set by the blade's burst in Sylar's last cut (`endgame/LastCut.burst`;
his dying strike only with no sword there) and asked where each piece
of the power decides:

- `WayBack.pullRefused` (first, `wayback.heroesevolved.cracked`) and `WayBack.begin` (the console too) refuse.
- `TimeStopService.start` caps a held Freeze at `TimeGeometry.CRACKED_HOLD` and halves a fixed one
  (`CRACKED_SHORT`); the field remembers it started cracked and, by its own `age`, lapses for
  `CRACKED_STUTTER_TICKS` of every `CRACKED_STUTTER_EVERY` (`TimeGeometry.lapsing`): `getContainingField` skips a
  lapsing field, and the lapse's first tick plays the glass sound and calls `TimeFlow.regather()` so the client's
  picture follows. Cracking time ends every running Freeze (`TimeStopService.crack`).
- `TimeSlowService`'s drain (and the action-bar number) multiply by `TimeCrack.slowCost`.
- Owners of the power are told once each (`TimeCrack.tell`, at the crack and at login). Mending (`TimeCrack.mend`,
  console only) leaves the hilt a hilt (item id `hiro_sword_shards`). Tests: `time/TimeCrackGameTests`, and `WayBackGameTests`' hold test.

## The way back: time travel as a story event (December 2026)

The plan, and every decision behind it, is [docs/volume-one/way-back-plan.md](../../volume-one/way-back-plan.md); build step 1 (the
trigger, the gather, the warning, return tickets, admin), step 2 (the frozen moment), step 3 (the Vibe vision) and step 4
(the hold) live in `time/wayback`.

- **The sword takes Freeze through `followUp`, not a new key.** `TimeStopAction.followUp` and `TimeSlowAction.followUp`
  ask `WayBack.freeze(player)` first; true means the sword took the press, and `AbilityUseService` treats a true
  `followUp` as SUCCESS with nothing charged. The first trip in a world pulls on the press itself. After that a press
  starts a hold (`WayBack.HOLDS`, server clock) and returns false, so Freeze runs as usual; `release` (sent on key up)
  drops the hold, and at `HOLD_TICKS` the hold stops Freeze, refunds `TimeStopService.energyCostForLevel` and begins the
  trip. Copy this for any "tap is the power, hold is something else" key: never make the tap wait.
- **Odessa's city is shared by three scenes** (four until the avenue at 6:14 was retired), and each asks the others
  before starting: `TimeIntroService.sceneRunning`, `PrologueService.running` and `WayBack.usingCity` (true from the gather on, and while
  `WayBackVision` is staging). A new scene adds its own question to all of them; `WayBack.cityFree` is the one place
  that lists them for the trip. Releasing the city's force-load checks the same list.
- **`TimeGather` takes a `Landing`.** The awakening's gather (fold to each target in 30 ticks, capture `TimeIntroVisit`
  origins, land) now ends in whatever lambda the caller passes; `TimeIntroService::enqueue` is the old one,
  `WayBack::arrive` the trip's. If the city is taken while gathering, `arrive` sends everyone back to their origins.
- **Return tickets are saved before the crossing** (`ModDataAttachments.WAY_BACK_VISIT`, copied on death, then
  `TimeIntroService.persist`). `WayBack.recover` runs on login before the city's own fallback; `home` lands companions
  in a ring round the Space-Time owner's ticket only when an open, floored spot exists in the same dimension, else on
  their own ticket. Server stop runs `home`, so nobody wakes in the city.
- **Travellers are exempt from the city's guards** that would cancel them: `blocksPowers`, `cancelVision`, and
  `TimeGather.fetchable` (nobody is fetched out of a trip). A traveller about to die in the city is spared in
  `TimeIntroEvents` (`WayBack.spare`), like the avenue's knock-out.
- **Watch-only held film: `TimeIntroPayload.PAST_HELD` (59).** It is VISION_SWORD's frame (finale + still) with
  `IntroScene.watchOnly` set, which `VisionReach.held` reads so no grab prompt, glow or caption appears. `CANCEL` (4)
  clears it. Reuse it for any scene that should show the Last Day's ending held still.
- **A vision set somewhere chosen: `VibeVisions.staged(player, level, center, feet, what, entered, ended)`.** It is one
  of Vibe's own visions (FUTURE tint, leash, unseen, Shift + key to leave) with the watcher's feet given, a callback as
  they arrive (the trip's vision sends `PAST_HELD` then) and one as it ends, which replaces the breach a vision usually
  leaves. `WayBackVision` spawns doubles (`StoryActorEntity.doubleOf`) of the viber, the Space-Time owner (remembered in
  `WayBackData` from login, so known offline) and one ally, tagged so a crash's leftovers are cleared.
- **A press the sword can't act on must stay Freeze.** `WayBack.freeze` first returned true whenever the sword was in
  hand, so a pull `begin` refused (the owner still waking in the bunker, the city busy) swallowed the press: nothing
  happened at all. It now returns `begin(...) == null`, and checks `TimeGather.fetchable` first, so a refused pull
  leaves Freeze as Freeze (`aPullThatCantHappenLeavesFreezeAsFreeze`). That test refuses by putting the owner in
  mid-air: "the city isn't built" holds alone but not in a full run, where a pull that really began fetched other
  tests' players into the city and failed them.
- **Odessa's city turns away every creature that isn't in a scene** (`TimeIntroEvents.spawn` cancels any `Mob` joining
  it). A new scene's actors need a branch there (`WayBackVision.isFigure`, by tag, since the tag is set before
  `addFreshEntity`); without one, `StoryActorEntity.spawn` returns null and the vision showed Sylar facing no one.
- **A staged vision in another world must survive its own crossing.** `VibeEvents.dimension` forgets a player who
  changes worlds (`VibeService.forget`, which ends any vision), so the trip's vision ended the tick it began, before
  anything was drawn. `VibeVisions.enter` and `end` now move the viber inside `cross(...)`, and the event skips
  `VibeVisions.crossing()`. Same-world visions never hit this; any future cross-world move a power makes on purpose
  needs the same exemption.
- **A game-test player that changes worlds needs a channel** (`changeDimension` sends real packets: a null
  `Connection.channel` throws in `PlayerList.sendLevelInfo`) **and a place in the player list** (so code that finds
  players by id finds it): `WayBackGameTests.crosser`.
- **The frozen moment has one clock, two readers.** `WayBackMoment` holds its beats in ticks since arrival (`APPEAR`,
  `REACH`, `TOUCH`, `LURCH`, `STABBED`) and its places (the party's landing, the earlier visit's path round the breach
  to `VisionGeometry.GRAB_RING`, the film tick `filmTick(m)`); `WayBackPast` runs it on the server and the client reads
  the same numbers. The server moves the earlier visit's doubles every tick (`StoryActorEntity.glide`, turned by hand:
  a step under 0.2 blocks is too small for `glide` to turn them) and sends `PAST_STAB` (60) at the lurch; the client
  runs the held film on from `IntroScene.stabAt` to `STAB_HELD` and holds (`IntroScene.stillAt`, `stabbing`), which
  `LastDayCinematic.held` reads so bodies animate only while it runs. `PAST_HELD` carries a ninth int, 1 for the trip
  (`IntroScene.moment`), 0 for Vibe's vision of it.
- **The Last Day's breach works again for a scripted scene.** `WayBackPast.views` sends both mouths' views as
  `LastDayBreach.views` does (that class and its `watching`, `facing` and `actors` are public now), and
  `LastDayCinematic.opening` and `throughStreet`/`throughHall` read the drawn tick (`drawn`), not the film's own clock,
  so a held frame shows the hall through the street's mouth. **The street's mouth is drawn a block above the road**
  (the film's places are at `STREET_Y + 1`, the road's top at `STREET_Y`), so a crossing at the waist alone passes
  under it: `WayBackPast.through` tests the waist and the chest. **It shows the hall but lets nobody through** (the
  user, December 2026): `WayBackPast.cross` puts whoever walks into the street's mouth back where they stood, with a
  line in chat, and `FrozenCityFight.tick` does the same to Sylar. Both ask `WayBackPast.throughBreach`, which ignores a
  step longer than 3.9 blocks: a phase change's smoke or a console's teleport across the mouth is a placing, and turning
  it back once left Sylar out from under the wreckage a test had put him beneath. The hall's mouth still lets anyone the
  console put in the hall out.
- **Anything a moment needs south of the city must be held loaded.** The stasis hall (`PastBunker.bounds`, z about 145
  to 181) lies outside `TimeIntroService.forceCity` (z up to 127): `WayBackPast.force` holds those chunks and the
  breach snapshot's reach, and lets go only the ones it took. The hall is put back as it was that evening
  (`PrologueService.restoreBunker`), since the Last Day's film quake leaves rubble down the aisle.
- **A beat skipped by the console must run its own tick.** `WayBackPast.next` first ticked while `m < to`, which stops
  the tick before the beat fires (`tick` acts on `m` then increments it), so Next beat skipped to the earlier visit
  and nobody appeared. It ticks while `m <= to`.
- **The hold is a held drain on the holder's own bar** (`WayBackHold`, started by `WayBackPast.tick` at `STABBED`,
  ticked after it, ended by `WayBackPast.end`). It runs through `StaminaDrain.start(holder, "way_back_hold", rate, true,
  true, onEmpty)`: recovery held, over-exertion past an empty bar, and `onEmpty` (the body gave out) loses the hold. The
  rate is a share of the bar (`max / kneeling_seconds`, times `standing_multiplier` on their feet), restarted only when
  it changes; every number is in `tools/balance.py` (`WAY_BACK_HOLD`, which writes `way_back_hold.json` and a section of
  stamina-balance.md, and `--check` covers it). Kneeling is still for `kneel_after_ticks`, on the ground, not swinging,
  within `kneel_reach` of the street mouth and not in the hall. A killing blow on the holder (`WayBack.spare`) loses it
  too; `WayBack.home(server, Ending.LOST)` sends everyone home with the plan's loss line `lost_ticks` later, and a
  Freeze hold can't override a loss.
- **Count a bar's shares from the top.** The grip slips each time the bar falls into a lower share (`band`). It first
  used `floor(fraction / share)`, so only an exactly full bar was in the top share and the first tick of drain slipped
  the grip; `ceil(fraction / share)` slips at 80%, 60%, 40%, 20% and empty. A touch of a past self takes its share with
  `PlayerEnergyService.spend` and slips once itself, then resets `band`, so the share it crossed doesn't count twice.
- **The grip is drawn by moving the blast's own clock.** `PAST_GRIP` (61) carries the slips and the creep in hundredths
  of a block; `IntroScene.creep` eases to it over 4 ticks with a dying shudder, and `IntroScene.t` asks
  `Finale.blastTime(c, ahead)`, the tick at which the front stands that much further on, so the 3D wall, fireball,
  cloud and dusty fog all come nearer together, as does the wall seen through the hall's mouth
  (`LastDayCinematic.blastThrough` takes the edge). `PAST_LOST` (62) adds the film's own after-`RESUMES` speed, eased in,
  so the dust comes down the avenue over everyone before they go home. **Behind the wall the film's fog is thin:**
  `BlastRenderer.atmosphere` thins the dust for the film because its cameras are always ahead of the wall, so a camera
  the lost hold's dust had passed saw a nearly clear avenue. While `IntroScene.lostAt` is set and the wall has passed
  the camera, the fog closes to a brown-out; nothing else in the Last Day changes. **What hangs in stopped air trembles on the
  world's clock:** `TimeMote.render` offsets itself by `IntroScene.tremble`, timed by `level.getGameTime()`, since a
  particle's own age stands still in stopped time.
- **A held pose that a one-shot interrupts needs its own held twin.** A held gesture keeps its age only while it is
  the one playing; after the slip (`TIME_SLIP`) plays, sending the kneel again would start it at age 0 and replay the
  drop. So the drop (`TIME_KNEEL`) and the slip are one-shots that end on the kneel, and `TIME_KNELT` (in
  `Gestures.HELD`) is the kneel itself, sent by `WayBackHold.keepKneeling` once either has played to where they match
  (`KNELT`, `SLIP_DONE`) and every ten ticks after.
- **What waits for a film stops the moment's own clock, never the people in it.** The chapter's title as they land
  (`ChapterTitles.tick(THREE)` in `WayBackPast.tick`) keeps `current.m` where it is, so Peter's walk, the stab and the
  owner's chance to catch it all come later by exactly what was shown; `WayBack.arrivedAt` moves with it, so the
  arrival's grace isn't spent watching. The lines said on landing are said after it (`WayBack.landed`).
- **A film right after a change of world stands by until each client has loaded.** The game keeps "Loading terrain..." up
  until the section under the player is compiled, and only what the lens sees is compiled: a lens gone off down the street
  left that screen over the whole title. `MomentFilm.standBy` holds the film on its first black frame with the player's own
  view, `ChapterFilm` says when the screen is gone, and the clock starts then (`ChapterTitles.ready`). The console's showing
  hid this, because it lets the place load first: check a film by a real trip (`chapter-title-preview`). Loaded is not
  settled: in a pack of 300 mods the first two or three seconds after a trip stutter, so `ChapterFilm` says it is ready only
  after 15 frames in a row within 60 ms each, or three seconds of trying.
- **Sylar's second fight (step 5) is a fight class beside the moment, not a mode of his hall** (`story/sylar/
  FrozenCityFight`, `FrozenCityMoves`, `FrozenCityGeometry`). `WayBackPast` begins it at `STABBED` (after the hold
  starts; since December 21, 2026 through `WayBackWake`, his film: [story-and-scenes.md](../story-and-scenes.md), "Sylar wakes"), ticks it after `WayBackHold.tick`, and ends it before the hold ends. Sylar is the same entity in a
  `FROZEN_CITY` mode: `customServerAiStep` returns early, and `hurt` hands every blow to `FrozenCityFight.hurt` (locks,
  windows, caps, falloff, the pin); `frozenCityDamage` is the plain `super.hurt` the fight calls. He carries
  `WayBackPast.TAG` so the city lets him in and the moment's clean-up clears him. The trip's own rules ask the fight:
  `WayBack.spare` knocks a non-holder down, `Downed.downed`
  asks `FrozenCityFight.kneeling`, `BossLocks.used` asks `FrozenCityFight.lockables` (the wreckage), and Trade Places
  calls `tradedPlaces`. The holder pays more while he is near on the avenue (`FrozenCityFight.pressure`, read by
  `WayBackHold.pay`), and every stagger or crash calls `WayBackHold.refund` (`stagger_refund`, `wrench_share`,
  `pressed_multiplier` and `pressed_reach` are in `tools/balance.py`'s `WAY_BACK_HOLD`).
- **The city's "nothing is touched" rules must ask the fight** (December 2026, the user: on main nobody could use a
  power, hit Sylar or break a block there). Odessa refuses powers (`TimeIntroService.blocksPowers`, asked inside
  `PowerRules.canAct`), melee (`TimeIntroEvents.attack`), breaking, placing and using items and blocks for the Last Day
  and the visions. 1.6.1 made `WayBack.pressInPast` return null in the fight, but `canAct` refused straight after, and
  its test asked `pressInPast` alone; the fight tests called `SylarEntity.hurt` directly, past the attack event. Now
  every one of those rules asks **`WayBack.fighting(player)`** (in the past while `FrozenCityFight.running()`). On a
  client it reads `IntroScene.fightOn` through a supplier `IntroDirector` registers, so the item and block events
  predict as the server decides without naming client classes. Test through the real gates:
  `inTheFightPowersBlowsAndBlocksWorkAndTheCityIsPutBack` (`PowerRules.canAct`, a posted `AttackEntityEvent`,
  `gameMode.destroyBlock`, `WorldMutationPolicy.place`).
- **Breaking and building are the whole trip's, not the fight's** (December 2026, the user: "Players cannot break
  blocks for some reason when they go back in time"; then "Blocks should be able to be broken. Obviously time is
  frozen, so the particles may freeze in mid air as it breaks"). Breaks were allowed only while `WayBack.fighting`,
  so before the stab and after Sylar fell they were cancelled with no word. Now `TimeIntroEvents.breaking` and
  `placing` ask **`WayBack.changing(player)`** (in the past, any time; the client reads `IntroScene.inMoment` through
  `WayBack.clientPast`), and `rightBlock` lets a `BlockItem` be used on a block outside the fight
  (`setUseBlock(TriState.FALSE)`: placing goes through RightClickBlock first, and it cancelled everything). A change from
  `STREET_Y` up is recorded by `WayBackPast.changed` (the trip's `Moment`, not the fight, so it lasts the whole trip)
  and `WayBackPast.end` redraws each column with `FractureCity.buildColumn` after the fight's own patches. Below the
  street is refused with `wayback.heroesevolved.road_holds` on the bar (at most every `ROAD_REST` ticks: a power's area
  break or a rewind's put-back asks for many blocks at once); a client only predicts the street rule and never
  writes the server's record (in single player they share the static). The debris hangs: `mixin/FrozenDebrisMixin`
  marks what `ParticleEngine.destroy` and `crack` add, and `TemporalParticleMixin` ticks a marked particle at
  `client/effects/intro/FrozenDebris.rate(age, lifetime)` (full pace to nothing over `BURST_TICKS`, or a tick before
  the chip's own lifetime ends: a breaking chip can live 4 ticks, and the short-lived ones vanished mid-burst, so a
  third of what burst out never hung) while `FrozenDebris.hangs()`;
  a new world clears it, and a lost hold lets it fall. Only breaking's particles: running dust and hits keep their
  clocks, or the city would fill with them. Test: `beforeTheStabATravellerBreaksAndBuildsAndItIsPutBack` (a real
  `useItemOn` for the build); photographs and the chip count with a real client: `tools/way-back-dig-preview.init.gradle`
  (it digs before the stab and in the fight, shoots the debris from the side at 3, 20 and 80 ticks, and checks every
  chip that burst out still hangs, unmoved).
- **Sylar is beaten in the past once a world** (the user, December 2026). `WayBackData.won` is set in `WayBack.home` for
  any `Ending.won()`; `pullRefused` answers `done` first, so a hold says so, and `freeze` skips the first-press pull. The
  console's begin ignores it and its Reset clears it. **A win outlasts the test that made it:** Peter's tests win, so a
  test that pulls with the sword resets `WayBackData` first. Without that, its first step failed, and because a failed
  step is retried until the timeout, its trip held the shared city and every later trip test failed waiting for it.
- **Every pull refusal is said.** The first press used to fall back to Freeze silently when `pullRefused` would refuse,
  and a hold while a trip was under way (`current != null`) did nothing at all. Now the first press says why, and
  `holds` asks `pullRefused` (which counts a running trip as busy) for every hold that isn't the owner's in the past. The
  again-test presses through `AbilityUseService.activateKey` on the loadout's Freeze key (`freezeKey`) at Level 15, not
  `WayBack.freeze` directly.
- **A move's name can shadow a damage constant.** Inside `FrozenCityMoves`, `HURL` is the Move, so `HURL * 0.7F` failed
  to compile; the blows are `FrozenCityGeometry.HURL` and so on. Qualify every damage constant there.
- **Share a hall drawing with the street by its piece's numbers, not a second art.** The Second Hand, the rings and the
  Light reuse the hall's set pieces: the hand's outer radius is the distance from origin to target and its sweep is
  `scale` (a quarter turn in the hall, a half in the street, `SylarGeometry.handAngle(start, age, sweep)`); the ring
  stops at `scale` when it is over 1.5; the Light lights round its own origin and target, and the phase ring centres on
  the target when the bound Sylar is in the city. A mark whose windup is shorter than its piece (the blade out of the
  smoke) sends its windup as the seed, and every bound mark stops drawing when its Sylar stops casting (`brokenOff`).
- **The held blast is a wall, not a place: it burns, and the fight runs away from it.** The fight first went up the
  avenue into the blast to Kirby Plaza, where the film's cloud (a stem 17 blocks round on the plaza, a surge of 17 to
  21 block lumps round it) stood on the street; clearing the cloud there made a haze to fight in, but the user wanted
  the blast off limits (December 2026: "move around the city. just not into the explosion, it will start to burn").
  Now the trip keeps nobody in a box: `WayBack.keepInside` holds them only to the drawn city and its outskirts, and
  `WayBackDust` burns anyone past the dust's edge (a hazard damage type, `frozen_blast`, not fire, so a fire-proof body
  is no way in), shoves them out and sets them back at 2.5 blocks in. The edge is the film's visible one
  (`WayBackMoment.dustEdge`: `Finale.edge` at the moment's film tick, plus the grip's creep), which is where the drawing
  holds the blast's billows, so what burns is what is drawn. The phases moved south of it (`FrozenCityGeometry.ground`:
  the crossroads, the avenue between the walk-ups and the pre-war blocks, the T before Primatech), his leash also steps
  him out of the dust, and the fireball's breath now falls on Primatech's forecourt from over ground zero (only line of
  sight counts, not distance). The party lands at the corner the user chose (`WayBackMoment.LANDING`), a walk from the
  breach, side by side across the way they face (spread along x, facing west, they stood in single file), so the holder catches the hold on their feet unless they have come up to kneel (`caught_standing`). The
  hall's Second Hand dashes vanished on asphalt, so the street's half turn draws them wider with the lane's inner and
  outer edges (`SylarArt.handMark`, by its `scale`).
- **Photograph the city's fight from the party's side.** Cameras set on Sylar's far side stood in walls or the held
  dust: `WayBackPreview.clearView` takes the first of several spots with a clear line to its subject. Fake friends there are
  never ticked: set them on the ground or no kneel is planted (`BodyRig.standing`), and move them with `moveTo`, since
  their `teleportTo` goes to a network handler that drops it. Shoot a kneel low and from in front: the rig has no
  knees, so `TIME_KNELT` (a wide lunge, `TimeMotion.ON_KNEE`) reads as a stride from behind.
- **Everyone down needs a grace, and a lifting holder is up.** A holder kneeling at the breach doesn't count as a
  fighter, so in a party of two the friend dropping ended the trip on the next tick, before the holder could get up and
  lift them. Everyone down must last `ALL_DOWN_TICKS` (3 s), and a holder lifting someone (`lifting`) counts as up.
- **Tests for a boss in a shared dimension clean up before the timeout.** `FrozenCityGameTests` run whole trips in the
  one city: a step that throws is retried until the timeout, so each test schedules `cleanUp` at `timeout - 2`
  (`h.runAtTickTime`), or one failure strands every later test waiting for the city. They quiet him (`rest` huge) and
  drive moves with `FrozenCityMoves.start`; the breach's frame hides the holder from some spots two blocks away, so a
  test that needs his line of sight looks for a spot that has it (`inSight`).
- **Tests:** `WayBackGameTests` (party rule, sword rule, a refused pull, saved data, ticket recovery, the admin row, the
  vision's figures and its watcher in the city, and the moment beat by beat: landing at the corner, the past self in the
  hall, the walk, the reach, the touch, the stab, the breach turning you back, touching your past self, nothing left
  behind; the open city and the dust's burn, shove, set-back and creep; the hold: walking up to the breach and
  kneeling at the stab, the drain kneeling and standing, kneeling again, slips at a share and on a touch, the body giving
  out and everyone going home, a killing blow) and `FrozenCityGameTests` (the stab, caps, phases and the pin, kneeling
  and lifting, everyone down, the refunds, the wreckage, the shell, the line and the wrench). Admin: the "wayback" row in
  `AdminEvents` and `time/wayback/WayBackCommands` (`/heroesevolved wayback ...`, `next` moves the moment on a beat,
  `slip` and `lose` work the hold, `sylar phase|stagger|guard|pin|knockdown|lift|pause|resume|cast <move>` work the fight; the row's
  buttons do all but `cast`).
- **After the trip.** Beaten, Sylar learns to travel from the holder's later self (`WayBackButterfly`, a film on
  `ButterflyGeometry`'s clock; the story in [story-and-scenes.md](../story-and-scenes.md), "The butterfly effect"), and
  `WayBack.home` (a won trip) schedules Claire's call beside the Space-Time owner and marks the objective **The Way
  Back** for everyone who landed. The chapter that follows (her call, her cage, the flare) is in
  [story-and-scenes.md](../story-and-scenes.md), "After the way back".
- **Photographs:** `tools/way-back-preview.init.gradle` (`uitest/.../time/wayback/WayBackPreview`, flag
  `heroes.preview.timetrip`). Space-Time's Freeze is key 2 (H, `time_slow` with Shift), not key 1: find it with
  `Loadout.onKey` rather than assuming. A press made by calling `AbilityUseService.activateKey` skips the key
  handler's `PowerFeedback.report`, so a refusal shows in chat only if the driver reports it. The console's story
  rows run past the fold at preview size: scroll the detail panel (`mouseScrolled`) before clicking a start button.
