# Telepathy: notes for agents

Thoughts and whose head they're in (`telepathy/`, `ThoughtArt`, `ClientMinds`), Puppet, and the Simple Voice Chat integration (`MindVoice`). Read the voice part before touching any audio that other players hear. What the player sees: [telepathy.md](../../telepathy.md).

Part of the notes for coding agents: start at [AGENTS.md](../../../AGENTS.md).

## The rework of December 29, 2026 (read this first)

The power was made again on 2.0's kit: one rule (**every mind has one thought in it; take it out, and put it in somebody else, and it's
about whoever had it last**), five keys pressed six ways, a fighting style (it never had one), hidden techniques and a compass tree. The design
and its reasons are [telepathy-rework.md](../../telepathy-rework.md). Action and node ids were kept, so **Take is `telepathy_suggestion` and Give
is `telepathy_nightmare`** in every table and config. It is still an **old world power** ([1.0-powers.md](../1.0-powers.md)): `newpower/Remade`
lists it, and it climbs to Level 20 with three branches (Puppet Master, Mind Reader, Hive Mind). The voices, walking a body, Mind's Eye and
Far Hearing stayed. Focus and its threads, Mental Strain, and all the false pictures are gone.

| What | Where |
| --- | --- |
| **The rule:** what's in a head, that it's empty, what it was given and by whom | `telepathy/Minds` (`of`, `take`, `give`, `refusal`), `Thought`, `ThoughtKind` |
| Who has read whom, and who's told what's in which head | `telepathy/Reads` |
| What they're carrying, and Everyone at Once | `telepathy/Thoughts` (a `Reserve`) |
| The five moves by press | `TelepathyMoves.press` to `Looks` (Read Mind), `Takes`, `Gives`, `Links` (Mind Link), `Puppets` |
| Being in a body, and the struggle to get out of it | `PossessionService`, `PuppetBodies`, `MentalContest`, `client/PuppetClient` (below) |
| The tree and its actives | `TelepathySkills`, `Daydream`, `OwnWorstEnemy`, `SawItComing`, `Puppeteer` |
| Hidden techniques, getting about, two friends | `TelepathyHidden`, `TelepathyTravel`, `TelepathyPartners` (Catchy with Sonic Resonance, Special Delivery with Superspeed) |
| The style, the Ultimates | `TelepathyStyle`, `TelepathyUltimates` |
| What a client knows | `MindsPayload` (which head has what) and `MindPicturePayload` (what's been done to yours) to `client/ClientMinds` |
| Drawing | `setpiece/ThoughtArt` (the pictures, taking, giving, blank), `setpiece/TelepathyArt` (voices, strings, the older skills, the awakening) |
| The body | `TeleMotion` (waist, hips, and the head going over), `client/TelepathyPoses` (arms) |
| Tree page, admin | `gui/TelepathyCompass`, `TelepathyAdmin` (row "Minds") |
| Pictures | `tools/new-powers-preview.init.gradle -Ppower=telepathy`, scenes in `uitest/TelepathyScenes` |
| Tests | `TelepathyMindGameTests` (the rule and every press), `TelepathyReworkGameTests` and `TelepathyActivesGameTests` (the tree, the voices), `PuppetGameTests`, `PossessionLockGameTests` |

- **A mind's own thought is never stored.** `Minds.of` works it out from what the creature is doing when somebody looks (its target, its
  panic, its fuse, whether it's sitting), so a mob from another mod has one too. Only what a telepath did to it is kept: empty until, or
  thinking this until.
- **Don't switch a creature off; get in the way.** One goal at the top of its list takes its legs and eyes while it's blank or thinking
  something, and goes when that does. One with a brain has its attack memory taken away every tick (`hasMemoryValue` first). `NoAi`
  would've stopped its fall and its fire too.
- **"Get them" only sets a target.** How it fights is its own business. A cow can't, so the goal walks it over and has it bump them.
- **Whose doing is it?** `Minds.by(mob)` is who put the thought there, and damage it does to its own side is theirs: the kill, the
  loot, and nothing at all to anybody on `Allies.allied`. Full strength for 10 seconds and half after, or a crowd kills itself.
- **Mindless is a tag** (`heroesevolved:mindless`), and a boss is `Minds.strong`. Neither can be emptied. Ask those two, never a class.
- **Its own idea wins the moment ours goes.** A mob given "wait here" had a new target within a tick of being told; `LivingChangeTargetEvent`
  is refused while the thought's in (`Minds`), and is let through again when it's out.
- **Pictures over heads are sent, not worked out.** `Reads` tells each player what's in the heads they may see, when it changes: the
  telepath, linked friends with Common Knowledge, and everybody near on their side for one that's been emptied, so nobody wakes it.
- **A thought isn't in two places.** The one flying to you isn't round your head till it gets there, and one you gave isn't over the other
  head till it lands (`ThoughtArt.coming`, `ClientMinds.Shown.before`). Both changed at once in the data, and it looked like three of them.
- **Your own thoughts in your own eyes** are drawn close (`ThoughtArt.MINE`, .3 of a block) and square to the view. At their real distance, a
  mob you were face to face with stood in front of them.
- **A piece that's sent again must not open again.** The strings came in, and faded, every six ticks. `SetPieceClient.goesOn(a)` says an earlier
  one of the same piece on the same body is still playing, and the piece skips its way in. Send again with slack: every 6 ticks for a
  piece of 12.
- **The seventh key: Take on a jukebox, Give at your own feet.** Both are looked for before "nobody there" is refused.

### How their body moves

Somebody listening to you, and to the person behind you, at the same time. The **head** leads: it goes over to one side
(`BodyPose.cock(degrees)`, about the neck, and new with this power), and then two fingers. They never hurry, they never push, and there
isn't a fist in it. Four families: the tilt (looking, and not being where the blow lands: the head goes, and nothing below the neck does),
the pluck (finger and thumb, a small quick pull), the give (the hand opens, the wrist flicks, and they're already looking at somebody else)
and the strings (both hands out low, fingers down, and the shoulders do what the puppet's do).

## Voices, memories and talk-downs: patterns that stayed (November and December 2026)

- **Carrying voice chat audio.** `telepathy/MindVoice` is the only class that imports the voice chat API; Simple Voice
  Chat finds it by its `@ForgeVoicechatPlugin` annotation (a public no-argument constructor is enough). For each
  `MicrophonePacketEvent` it looks up routes and re-sends the packet with `packet.staticSoundPacketBuilder()` (inside the
  head) or `locationalSoundPacketBuilder().position(...).distance(...)` (from a point). Like `RadioLink`, every call is
  in try/catch and sets a `broken` flag.
  - **Give relayed audio its own channel** (`channelId`, a UUID made from the speaker's), or it shares a decoder with the
    speaker's ordinary voice and garbles. Give it a volume category (`registerVolumeCategory` on server start) so
    players can turn it down.
  - **Never relay to someone who already hears the speaker**: same group, or within `getVoiceChatDistance()` in the same
    level. Respect closed groups (`Group.Type` not `OPEN`) unless the server opts in.
  - **Direction without position:** a locational packet placed a few blocks from the listener toward the speaker, nearer
    for louder, sounds like a distant voice from the right direction.
  - **Changing the sound.** Decode with `voice.createDecoder()`, change the 960 samples, encode with
    `createEncoder(OpusEncoderMode.VOIP)` and pass the bytes to the builder's `opusEncodedData`. Keep one decoder,
    effect and encoder per speaker (the codecs and the effect's echo carry state from frame to frame), process once per
    packet for every listener, and close them on `PlayerDisconnectedEvent`. The effect itself is a plain class
    (`telepathy/PsychicVoice`) so a game test can feed it a tone.
  - **Speaking so only one mind hears.** `event.cancel()` on a `MicrophonePacketEvent` stops the voice chat's own
    proximity and group broadcast; relay the packet yourself first. That is the inner voice (Shift + Mind Link), and
    holding Shift while talking: `TelepathySkills.inward` adds anyone in a link group, Hive, or Mind Network reach
    (either side) who is crouching to the toggled `INNER` set each tick, and that one set feeds both
    `MindVoiceRoutes.compute` (in-head routes however near) and `publish` (the cancel). Speaking telepathically was
    heard out loud by everyone nearby, and a linked friend had no way to stop it (Trello, December 2026). Crouching is
    also how a friend says yes to a link, so a test that checks "side by side, nothing is relayed" must stand its
    volunteers up after linking.
- **Work routes out on the server thread, read them on the voice thread.** `MindVoiceRoutes.compute(...)` builds an
  immutable map each tick and `publish` swaps it into a `volatile` field; the voice thread only reads it and records who
  was heard in concurrent maps (`drain`, `speaking`). The rules have no voice chat imports, so game tests check them
  directly (`TelepathyReworkGameTests.farHearing...`).
- **Time also gates voice deliveries.** `time/TemporalVoiceState` publishes an immutable coverage/perception snapshot
  after the server's time services (game sounds ask the same snapshot, `TemporalVoiceState.unheard`, through
  `TimeVeil.unheard`; see [time.md](time.md)). `MindVoice` cancels frozen microphones before Simple Radio (priority 1000; the same
  handler cuts anyone in the Last Day's cutscene, `PrologueService.silenced`, so add any other "can't speak" to it) and gates
  all three concrete outgoing packet events, including groups, telepathy, breaches and radio output. Its voice worker
  stretches only the last already-delivered fragment through `time/TemporalVoice` into three seconds of reverb; no new
  speech feeds the tail. **Slowed time drags instead of silencing** (December 2026, "voices need to be dragged out,
  not just stopped"): a speaker caught only in slowed time (`Listener.slowed`: not stopped, suspended or outrun by
  Perception, synced rate under 1) isn't `frozen`, two slowed players aren't `blocked`, and `dragged(speaker,
  listener)` names who outside hears them through `TemporalAudio`'s `DragStream`: the blocked packet is cancelled, its
  speech (decoded once per stream frame by `HeardStream.hear`, which now returns it) is fed to a `TemporalVoice.Drag`
  (tape-style at `dragSpeed`, the rate floored at `Drag.FLOOR` .45 because slower turns words to rumble; a short ring,
  then silence), and the worker sends one encoded frame each 20 ms to
  every listener, shaped like their last ordinary packet (`TemporalAudio.send`). Only the in-room routes are dragged;
  telepathy, Puppet and breaches stay silent across slowed time, and a slowed speaker's radio isn't cut (their mic
  isn't cancelled). Test: `TemporalSharingGameTests.aVoiceInSlowedTimePlaysOnSlowerAndLower`, rules in
  `TimeFlowGameTests.aSpeedsterAtSpeedIsDraggedNotSlowed`. **A drag keeps every word and lets go cleanly** (Discord,
  December 2026, "voice chat slows down for longer than before, but still not the whole slowmo period"): its backlog
  was two seconds, so at half speed anyone talking on lost most of what they said after a few seconds. `Drag.BACKLOG`
  is thirty seconds (the buffer grows by doubling); when the speaker is no longer slowed, `release` fades what is
  still queued over `Drag.FADE` (60 ms) and takes nothing more, so nothing plays on after time returns. A speedster's
  Perception drags (it is a slowed field, `TemporalVoiceState.slowed`), only Freeze and suspension hold voices.
  Codecs, rolling buffers and tails are bounded and closed on disconnect/server stop. Category
  names, like Minecraft profile names, must fit 16 characters or a joining client disconnects on packet encoding.
- **Changing a voice for everyone: rewrite the microphone frame.** A player frozen solid speaks from inside the ice
  (`cryo/IcedVoice`, applied by `MindVoice.IceAudio`). `MicrophonePacket.setOpusEncodedData` replaces the bytes of the
  very `MicPacket` Simple Voice Chat then sends to proximity and groups, and Simple Radio reads `getOpusEncodedData` at
  priority 0, so one handler at priority 900 (after the time cancel at 1000) reaches the room, groups, radios, Far
  Hearing and breaches at once; never re-send the voice yourself to change it. Keep the clear bytes for the rest of the
  packet (`ICE.clear(speaker, data)`, matched by array identity) when a later handler should not hear the change
  (in-head telepathy: ice can't muffle a thought). Ramp the effect in and out rather than switching it, keep one
  decoder, effect and encoder per speaker, reset the codecs after a 300 ms pause, and hand the stream back to the
  speaker's own encoding only at a pause (`process` returns false), or listeners hear a click. The server publishes
  who is frozen once a tick (`IcedVoice.publish`, from `CryoService.tick`); the voice thread reads only that set.
  Tests: `CryoReworkGameTests.iceMufflesAVoice...` feeds tones to the plain effect; to hear it, render a WAV through
  `IcedVoice` from a scratch `main` on `build/classes/java/main` (it has no Minecraft imports).
- **Sharing fast time is one invitation.** Activate the field, then right-click a nearby player (`time/TemporalSharing`);
  Superspeed needs tier 4 (Power Level 10). It grants movement in that owner's field, a veil, temporal sight and voice
  access together; ending the field releases them, while another owner's invitation remains independent. The guest's
  gold lightning waist-ring is `SPEED_SHARED_TIME`, re-sent every eight ticks only to temporal perceivers. Photographs:
  `tools/temporal-preview.init.gradle`; focused rules/audio/event tests: `py -3 tools/test.py TemporalSharingGameTests TimeFlowGameTests`.
- **Ask before you carry someone's voice.** Hive Link and One Mind take teammates or players who crouch to volunteer,
  never every nearby player (with PvP off, `StyleOps.isFriend` is true for everyone). A listened-to speaker gets a hint.
- **A talk-down everyone can see.** Persuasion's windup (`TelepathyGeometry.PERSUADE_TICKS`) is a public `TELE_PERSUADE`
  piece whose scale is its length, so the art closes exactly as it lands; breaking line of sight ends it. The ending
  piece (`TELE_WON` or `TELE_FRIGHT`) is bound to the same mind, so `superseded` stops the windup drawing at once.
- **A memory you can walk.** `telepathy/MindMemory` remembers every player, and other creatures near anyone who has
  learned Memory Walk, every half second for a minute (at most 256). A walked path goes to the walker as at most twenty
  private `TELE_MEMORY` segments, each delayed two ticks after the last so the trail unspools backward in time; the age
  and a "hurt here" flag ride in the scale. Memory Walk on the ground finds who passed through a place.
- **Private pieces for one viewer.** `TelepathyGeometry.showTo(viewer, ...)` sends a piece to one player: a heard voice's
  mark, a linked friend's halo, a voice inside your head. Use it for anything only one mind perceives.
- **Links outlast deaths and dimension changes.** `TelepathyService.stopAll` runs on death and dimension change, so a
  link that reaches anywhere is only left on logout (`TelepathySkills.leave`).
- **Voice tests stay close.** `TelepathyReworkGameTests` shrinks the voice chat range to five blocks (`nearVoices`) so
  "far apart" is twenty blocks; never send test players hundreds of blocks off.
- **A look-don't-touch inventory.** Mind's Eye (`telepathy/MindsEyeMenu`) is a `ChestMenu` over a `SimpleContainer` of
  *copies*, re-mirrored in `broadcastChanges`, with `clicked`, `quickMoveStack` and `canDragTo` all refusing. Use it for
  any read-only view of another inventory. A `FakePlayer` ignores `openMenu`, so tests build the menu directly.
- **Remembered chat is public chat only.** `TelepathySkills.said` records `ServerChatEvent` lines (twenty, thirty minutes,
  forgotten on logout); private messages and commands never reach it.

## Puppet, walked on the controller's client (December 5, 2026)

Trello: "Telepathy Puppet needs to be smoother and Telepathy needs to be more fun overall." Puppet sent keys to the
server, which moved the body with `travel` and sent it back three ticks late; the view was the body
(`setCameraEntity`), so every server update jumped it. Mobs crept at their wander speed and could only bite.

- **Drive a body the way vanilla drives a boat: client prediction, server checks.** `client/PuppetClient` sets the
  body's inputs before the client tick and the body runs its own physics there, because `PuppetDriveMixin` makes
  `Entity.isControlledByLocalInstance` true for it (that one answer turns on `travel` in `LivingEntity.aiStep` and turns
  off the position lerp and `handleMoveEntity`/`handleTeleportEntity` updates). `PuppetMotionMixin` drops
  `handleSetEntityMotion` for it (that one lerps regardless). A `RemotePlayer` never travels, so `PuppetWalkMixin` walks
  it after `aiStep`. After the tick the client sends `PuppetMovePayload` (snap number, position, velocity, look).
- **The server takes the step with `move(MoverType.SELF, ...)`** (`PossessionService.move`): limited to 1.8 blocks a
  tick sideways and 4 down, so it collides and never walks through a wall. If the body ended more than 0.3 from the
  client's spot, `snap` sends a numbered `PuppetCorrectionPayload.SNAP`; steps carrying an older number are ignored
  until the client takes it, so a step already in flight can't undo the correction. `PuppetCamera.jolt` eases the view
  across it (4 ticks, 8 for an enderman's blink).
- **Pushes reach the controller as impulses, not positions.** Each tick the server compares the body's velocity with
  what it set after the last step (`expected`, the step's velocity × 0.98 for a mob, whose `aiStep` scales it; zero for
  a player, plus vanilla's standing gravity, -0.0784). The difference over 0.12 is a knockback or explosion: it goes as
  `IMPULSE` and the client adds it. A NoAI mob's server-side `travel` does nothing, so nothing else moves it there.
- **No step for 4 ticks falls back to server travel** (`PuppetBodies.steering` with the last keys), so a lagging or
  fake client (game tests send op 0 only) still walks the body.
- **Ask the body what it is good for, in one class both sides read.** `telepathy/PuppetBodies`: `attack`/`use` give a
  `Trick` (label for the HUD, cooldown), `walkSpeed` (a mob's speed attribute × .45, held between .07 and .14, a
  player's pace), `steersInThreeD` (flying mobs and animals, swimmers in water: up = -forward·sin(pitch) + jump − sneak),
  `perform` spawns the projectile from the body's eyes along its look. `Mob.setSpeed` also sets `zza`, so set the speed
  before the inputs. A held creeper's swell follows the attack key held (`setSwellDir` each tick, cue bit 2): its own
  `tick` swells and bursts with NoAI on.
- **Move the camera with `TempestCamera.shot`, never `setCameraEntity`.** `client/effects/PuppetCamera` returns the shot
  from the body's eyes (or behind it, `CameraClearance.eye`), glides in and out along an arc with smootherstep, and sets
  `Camera.detached` through `TornadoCameraMixin` while the view is away so your own body draws. `PuppetPickMixin` makes
  `GameRenderer.pick` pick from the steered body. The body is hidden only while the view is inside its head
  (`inside`), and the hands are hidden while the view is away. The telepath's own rotation is the steering: on entry it
  is set to the body's, on exit it is pointed at the body, so the glide never spins.
- **A possessed player's own client must be told.** The server moves their `ServerPlayer`, but their client predicts
  its own player, so `POSE` goes to them every tick and `PuppetClient.afterOwnTick` puts them there, `frame` eases the
  look between ticks, and `turn` zeroes their mouse (`CalculatePlayerTurnEvent` sensitivity -1/3 makes the factor
  zero). The old two-tick `connection.teleport` is gone (it snapped the view); `end` teleports once to hand the body
  back.
- **A voice thrown into a body: priority 0, after the links.** `telepathy/PuppetVoice` publishes each puppeteer's
  mouth and listeners once a tick; `MindVoice.puppet` sends locational packets from the mouth and cancels. **Simple
  Voice Chat stops calling listeners after a cancel** (`PluginManager.dispatchEvent` breaks), so it runs after
  `microphone` (links carry it first; a voice spoken in thought is cancelled there and never thrown) and the ice
  (900) still reaches it. `TelepathyReworkGameTests.aFrozenMouth...` checks the ice is the last listener above 0.
- **Sylar's borrowed voice records last (priority -1000), never first.** `MindVoice`'s `BORROWED.record` keeps a
  consenting player's last minute of frames for `story/sylar/SylarMimicry`. At 2000 it sat ahead of the time cancel,
  so it kept words spoken in stopped time or under ice, and it broke two tests that run the listeners in order
  (`TemporalSharingGameTests.voicePluginGates...` calls the first one and expects a cancel). After every gate, a
  cancelled frame never reaches it, so it keeps only what was really said aloud.
- **Puppet is paid in stamina, nothing else** (the user, December 5, 2026: "telepathy puppeting should just consume
  stamina. Takes more at lower levels"). Taking hold costs the table's 16; from the moment control begins,
  `StaminaDrain.start(owner, PossessionService.DRAIN, drainPerSecond(level), true, ...)` drains the table's `drain`
  (6/s) at Puppet's unlock level (10), falling evenly to half at Level 20, with recovery held, and `end` stops it.
  There is no time limit for mobs or players (shared sight keeps its five seconds). `PossessionService.left`
  (stamina ÷ `StaminaDrain.rate`, -1 with unlimited stamina) feeds the held player's countdown and the controller's
  "running out" warning; the controller's own clock is the stamina bar's (it already shows "-6/s 20s"), so the Puppet
  box has none. A held player still
  fights free with the arrow prompts.
- **Jade aims from your own eyes,** so it named the body you were inside. `compat/jade/JadeClient.through` answers
  from `mc.hitResult` (picked from the steered body) while `PuppetCamera.active()`, and shows nothing through shared
  sight. The Puppet screen is one box above the stamina bar (`h - 106`, clear of the action bar's line at `h - 68`), so
  the top centre stays Jade's; the first layout put the title under Jade and the ability bar and the box over the
  stamina bar. Its last line fades after four seconds (`roleSince`), because in third person the box covered the body.
- **A body's state the controller can't see from inside it is drawn on the screen:** a held creeper's swell flashes
  the view white (`TelepathyClient.puppet`, from `Creeper.getSwelling`, which the creeper ticks on this client).
- **Tests:** `PuppetGameTests` (batches `telepathy.puppet_rules` and `telepathy.puppet`) use their own `FakePlayer`
  actor that records packets, so they check corrections, impulses and poses as they are sent. The multiplayer check takes a zombie and
  sends it a shove, which must come back as the zombie's steps.

## Three actives in place of three passives (December 2026)

Silver Tongue, Deep Read and Shared Senses are the Rank III rewards of Persuasion, Memory Walk and Hive Link (the recipe
is [1.0-powers.md](../1.0-powers.md), "More actives"; the spec is `tools/rank-rewards/telepathy.json`). `TelepathySkills.has`
still answers them (through `SkillTreeService.has`), so their code is unchanged. Their slots hold three actives, each its
own class reading `TelepathyGeometry`'s `SEIZE_*`, `FORESIGHT_*`/`OFF_BALANCE` and `DREAM_*`, routed through
`TelepathySkills.technique` and `followUp(c, branch, mechanic)` (SkillCatalog now passes the mechanic for telepathy), and
forgotten from `TelepathySkills.forget`. All three use `TelepathySkills.foe` (the tree's foe rule: `ExpansionSkills.hostile`
plus `mind`, so the Haitian's necklace blocks them) and `TelepathySkills.boss`.

- **`telepathy/OwnWorstEnemy`** (Puppet Master, pose `TELE_COMMAND`, piece `TELE_SEIZE`): three self-blows by free
  follow-up presses within `SEIZE_WINDOW`. **The blow lands when the drawing's fist does:** the press sends the piece and
  queues a `Landing` that the server tick lands `SEIZE_LAND` ticks later (`t.swing` broadcast, then
  `Signatures.hit(indirectMagic(p, p))`, so PvP, teams and Open Book see the telepath). `TelepathyArt.seize` reads the same
  constant: plan beads from wrist to face, thread, cuff with a seam, the haul, and `answer` (flash, ring on the face's plane,
  chips) at `SEIZE_LAND`. Scale is the blow's number, `+SEIZE_LAST` on the third (the reel).
- **`telepathy/SawItComing`** (Mind Reader, poses `TELE_LISTEN` then `TELE_READ`, pieces `TELE_FORESIGHT`/`TELE_FORESEEN`):
  an open window read in a `LivingIncomingDamageEvent` at HIGH; only a blow whose `getEntity()` is a `foe` is read (falls
  and fire pass and keep it open), and only what doesn't bypass invulnerability. The striker has been read, the thought behind the blow goes round
  their head, and,
  unless a boss, it gets `TelepathySkills.unsettle` (Drop It's `DISARMED` for a mob, a hands `Compulsion` for a player). **An
  off-balance foe's own next blow is cancelled too** (`TelepathySkills.damage` cancels disarmed attackers), so a test of
  "only the first blow is read" needs a second striker.
- **`telepathy/Daydream`** (Hive Mind, pose `TELE_WEAVE`, pieces `TELE_DREAM`/`TELE_DREAMING`/`TELE_WAKE`): one dream
  per telepath; mobs are held in place (x/z re-anchored each tick, slowness VII, target and navigation cleared);
  players get slowness V, a vignette and no attacks or item use; bosses are only kept from targeting, for `DREAM_BOSS`.
  Spread every 5 ticks to `enemy` minds (a monster, a player or a mob with a target; a passing cow stays awake) within
  `DREAM_SPREAD`. The dreamer's own piece is sent with `delay = DREAM_ARRIVE` so it starts as the drifting dream lands, and
  carries `+DREAM_ALONE` when the dream can't spread (no ground ring). Waking is at LOW priority (after anything that
  cancels a blow), +`WAKE_DAMAGE` only when the hurt has a living cause.
- **Zombies burn in the game-test world's daylight.** The burn added 1 to Own Worst Enemy's measured blow and woke the
  dreamer before it could spread; `TelepathyActivesGameTests` uses pillagers, as the Space-Time actives' tests do.
- **Aimed at nothing, refuse in activation, not `canUse`.** `AbilityUseService` overwrites any reason `canUse` gives
  with "can't be used right now"; an activation that returns false after its own `displayClientMessage` keeps its
  message and costs nothing (`own_worst_enemy.none`, `daydream.none`), as Drop It does. `canUse` is kept for
  "already running" (Saw It Coming).
