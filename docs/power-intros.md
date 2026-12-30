# First-acquisition power intros

Every power has a distinct animated introduction when first unlocked.
Grants, admin replacements, the Formula and natural dormant awakenings use the
same acquisition hook. Assigning a dormant power alone does not run an intro.
Existing unlocked non-time powers do not suddenly fire destructive intros on login.

A natural awakening only happens when someone is about to die of something the power
can do something about: the owner themself, or an ally near them (see `eclipse.md`).
That person is the intro's **ward**, and every release is built to save them. Each
release first grants the owner, and the ward, a second wind (at least 40% health, six
seconds of Resistance II, fire out, air back, fall forgotten), then ends the danger in
the power's own way. "Threats" below are monsters near the ward, anything targeting
the ward or the owner, and whoever last hurt either of them, another player included.

**One kill line.** Where a release "cuts down the weak" (Superspeed's lap, Hydrokinesis's
wave, Electrokinesis's chain), anything with less than 30 health left
(absorption counted) dies outright; anything tougher, any boss and any player takes the
release's normal blow instead (`Danger.LETHAL`, `Danger.strike`).

**Filmed like an Ultimate.** Every awakening is seen from outside, the way a class Ultimate
is (`intro/AwakeningCamera`). As the power takes hold, the view leaves the owner's eyes for a
spot over their shoulder, swings round to their side and ends low in front of them, looking
up, while letterbox bars close in. The release carries on from that frame: out and up until
the power's whole reach is in view (a ring of fire, a cold dome, a fracture), out to the side
so the owner and the ally it woke for are both in frame, or keeping pace with a body that
leaves (a breach; a flyer leaves too fast to watch, so the view holds on the crater they blow
open and everything thrown out of it, then tilts up after them and keeps pace with the climb). Superspeed keeps its own run (below), Space-Time's stop is
seen from the traveller's own eyes as before, and Radiation's last
seconds are seen from far off, cutting to black at the flash. Cut short (death, logout, the
power taken away), the view comes straight home. **Ultimate camera: Your own eyes** in the
hero menu's Settings turns all of it off.

## What wakes each power

| Danger | What counts | Who answers it |
| --- | --- | --- |
| A lost fight | In a fight (the last ten seconds) and under two hearts, or a blow that would take them there | Every power (Flight only under open sky, Hydrokinesis only near water, Overgrowth only over solid ground, Worldwalking only on its feet) |
| A blast | A creeper with its fuse more than 40% burnt, or primed TNT with two seconds or less left, whose blast (worked out the vanilla way: distance, cover, armor, difficulty) would take them under two hearts | Every power (the same limits) |
| A fall | Falling, with the landing half a second away and hard enough to take them under two hearts | Flight, Telekinesis, Cryokinesis, Matter Assembly, Hydrokinesis, Regeneration, Space-Time |
| Fire | In lava and under six hearts, or burning and under three | Cryokinesis, Hydrokinesis, Pyrokinesis, Regeneration, Space-Time |
| Drowning | Out of air underwater and under four hearts | Hydrokinesis, Regeneration, Space-Time |
| Anything else | A player under two hearts who was hurt by anything in the last ten seconds | Space-Time |

A power that can't help doesn't wake: an electrokinetic watching a friend fall sleeps on,
and so does a speedster whose friend is in lava. **Induced Radioactivity, Shapeshifting,
Worldwalking, Redshift, Shade, Entropy, Duplication and Mirage wake only for their owner,** never for an ally: a thirty-second meltdown,
a disguise, their own heart stopping, a flinch that leaves everyone behind, and four that are about what is done to them. (Worldwalking needs a foe within 24 blocks and ground to stand on, because its shards go through whoever is
killing its owner: it sleeps through a fall, lava, drowning and poison. It also wakes with no danger at
all, at the dawn after its owner's first night in the new world:
[worldwalking.md](worldwalking.md#how-it-wakes).) **Hydrokinesis needs water within 48 blocks** (rain on them counts, and so does
standing in it). Without it the power reaches for water and finds none (an action-bar line)
and stays asleep; a grant or the Formula far from water waits until its owner is near some,
the way Flight's waits for open sky. Any blow from a danger a power answers
that would take someone under the line wakes the power before it lands, and is capped
so it can't kill. Space-Time answers allies up to 20 blocks away; reaches for the rest
are below and in `eclipse.md`.

## The moment it wakes

Nobody decides to awaken. While the power charges it has the owner, not the other way
round: they are rooted where they stand (Radiation's thirty-second burn lets them
stagger), the heartbeat quickens toward the release, and the ground under them shakes
harder as it comes. In a danger awakening the edges of sight pulse red, and the danger
itself is held off so the release still lands on it (`Danger.hold`):

- every threat within twelve blocks of the owner and the ward is dragged to a crawl
  (Slowness VI, Weakness III);
- creeper fuses stop short of going off and burn back down, and primed TNT stops counting;
- shots in flight at either of them slow;
- someone falling is caught in mid-air and hangs there until the power lets go.

After the power's own release, the danger itself is answered (`intro/PerilRelease`):

| Danger | How it ends |
| --- | --- |
| A blast | Telekinesis throws creepers and TNT at the sky. Cryokinesis locks creepers in ice with their fuse run back and snuffs TNT. Sonic Resonance screams them too far away to matter. Geokinesis slams a shell of rock up round them to take the blast. Superspeed and Flight carry the ward out and let it go off behind them. Every other power runs the creepers' fuses back and shoves TNT clear with time added. |
| A fall | Telekinesis holds them and lets them down slowly. Cryokinesis lays powder snow where they were going to land, Hydrokinesis a pool, Matter Assembly a floor of plates under their feet. Flight swoops in and carries them. |
| Fire | Cryokinesis and Hydrokinesis turn the lava within four blocks to obsidian (cobblestone where it flowed), put out the fire, and stand the ward on top. Pyrokinesis gives a minute of fire immunity ("it does not burn you") and lifts them out of lava; Regeneration gives ten seconds of it. |
| Drowning | Hydrokinesis gives water breathing and Dolphin's Grace and carries them up; Regeneration a breath and ten seconds of water breathing. |

## Empathic Mimicry takes another power's shape

A dormant empath already feels the powers round them: once a second, the nearest person with
a power within 24 blocks becomes the one they are near. When the empath wakes, the gold threads
charge as their own, and at the peak the power takes the shape of whoever is nearest with a
power, or, if nobody is, the last one they were near (a line in chat names it). From there it
plays **that power's whole awakening** in full, alone or for an ally: its charge, its release,
its camera and its captions. A copied Radiation burns its whole thirty seconds and leaves its
48-block crater; a copied Space-Time stops time and opens the Odessa vision. The copy follows
the same limits as the real thing: no Radiation or Shapeshifting for an ally, no Flight under a
roof, no Hydrokinesis away from water (it takes the next power that fits). The empath is left
being whoever they copied. A copy has no surge, and with nothing to copy the empath's
own release plays (their attackers' strength drains into them).

## After the burst: the surge

A fight isn't over because the release is. When a power woke for a lost fight (not a rescue,
a blast, a fall, fire or water), it keeps fighting through its owner for about four seconds
once the intro ends (`intro/Surge`). The owner only watches: their body turns to each attacker
in turn, the edges of sight pulse red, and the power's own moves come out.

- **Powers with a fighting style** (Pyrokinesis, Electrokinesis, Hydrokinesis,
  Cryokinesis, Geokinesis, Invisibility, Telekinesis) lunge across to the nearest
  attacker within 24 blocks and throw that style's real combo at them (whatever is in your hand), three strikes, then turn
  to the next: firebending's jabs and kicks, a boxer's sparks, waterbending's whips, the Ice Skater, Tiger and Crane, Force Palm, a slap from a hand that isn't there, a Changeling's paw, claw and hoof, a singer's clap, stamp and shout, a builder's hammer, saw and spanner.
- **The rest fire their own kit**, one move at each attacker in turn: Telepathy takes what one
  of them's thinking and gives it to the next, twice over.
- Stamina is topped up while it lasts, and nothing is paid or put on cooldown. When it lets go,
  an action-bar line says so and control comes back. Superspeed, Flight and Vibe (whose releases
  carry the ward out), Regeneration (whose Reckless Brawler pays in blood, right after the heal), Radiation, Empathic Mimicry and Space-Time have no surge.

## Space-Time: time stops

A dormant traveller does not open with the Odessa vision when someone is dying. When
anyone within 20 blocks (or the traveller) is under two hearts and still being hurt, or a
creeper or TNT is about to kill someone, **time stops** round the one in danger for eight
seconds (`intro/TimeAwakening`, `TimeStopService.awaken`). The field is centred on them,
whatever the traveller's level; everything in it hangs where it is, fuses included, and
only the traveller can move. Blows they land on frozen things are stored and land when it
ends, as in Freeze. A traveller who was falling hangs in the air while it lasts.

When time starts again, the creepers' fuses have run back to nothing, primed TNT has four
seconds again, monsters round the ward have lost their target and fall a heartbeat behind
(Slowness VII and Weakness II for five seconds), and the owner and ward get their second
wind (with fire immunity or water breathing if that was the danger). Then the vision
starts, as it always has. The reflexive time slow that a grant or the Formula opens with
is skipped. Logging out during the stop ends it; the vision then waits for the next login.

The ward is shielded from the moment the power wakes until two seconds after its
release (or rescue) ends, and gets one cushioned fall. While the power charges,
something of the power runs from the owner to the ward so everyone can see who it is for: a cord of blood, a long
string trembling, a row of panes, dots along the ground, or, for a power with nothing of its own, a gold thread. The
release caption changes to a rescue line (`intro.heroesevolved.<power>.rescue`).

## Rescues

**Superspeed** answers allies up to 48 blocks away. Its charge is short (under a
second). Then, in the space of a breath, the runner is everywhere at once, the way its
Support Ultimate (Rescue Run) is. Their body vanishes, a gold arc runs out from where they
stand to each one they reach and back, and they reappear on the spot. Then the air that was following them
arrives, and throws anyone close back (`intro/SpeedRelay`):

- **For an ally going down** (they come first, then up to seven more allies within 32 blocks),
  each is fetched to the runner's side (never into a wall), healed 11, cleansed, and given
  Speed II and Resistance for eight seconds. Every hostile shot in the air nearby is plucked
  out. Whatever was fighting them slows to a crawl for five seconds.
- **For themself** (the danger was the owner's own, or a grant or the Formula woke it),
  the same lap runs through whatever is threatening them within 16 blocks, up to twelve:
  anything under the kill line (30 health) is cut down; anything tougher (and any boss)
  takes one hard blow of 10 and is thrown back. Players are never cut down.
- A creeper or TNT is answered as every other power answers it: the fuses run back and
  the TNT is shoved clear.
- The runner gets ten seconds of Speed III. The runner, and every player it fetched, get
  the advancement **How Did I Get Here?**

The speedster watches it from outside, as their Rescue Run is shown. As the power charges,
the view leaves their eyes for a spot over their shoulder and swings round to their side
while letterbox bars close in. When it releases, the view rises high behind them to watch
the arcs go out and come back. It comes down to the gust they stop in, then hands back to
their own view. If the awakening is cut short (they die, log out or lose the power), the
view comes straight home. **Ultimate camera: Your own eyes** in the hero menu's Settings
turns this off too.

**Flight** answers allies up to 64 blocks away, and only out under open sky: the owner
must have no solid block above them (leaves don't count), and so must the ward. In a
cave, the power strains toward the sky (an action-bar line) and stays asleep; a grant
or the Formula underground waits until its owner steps outside. After a one-second
charge the flyer leaves the ground in a Skyburst that blows a small crater out of it (four
blocks across, two deep; its blocks drop as items, just in case) and throws everything
within seven blocks back for 8 damage. Alone, they climb straight away from the fight at
Skyburst speed (8.5 blocks a tick easing to 1.25, rising 1.6 for each block outward, about
58°). For an ally, they first swoop to the ward at 4.5 blocks a tick and take them in a
Skyhook carry, the downdraft throwing the ward's attackers clear, then make the same climb.
The flyer ends in a normal flight session, still carrying the ward, who has slow falling in
case they're let go (`intro/FlightRescue`). The view keeps pace with them, behind and above,
until the climb ends.

Every other power plays its release where its owner stands, as below, and also reaches
across to an ally ward (`intro/WardRelease`):

| Power | What it does for an ally |
| --- | --- |
| Invisibility | A shield is projected round the ward for ten seconds: nothing gets through it. When it ends it bursts, throwing everything within six blocks of them back (3 damage). |
| Geokinesis | The ground closes over the ward as a shell of rock for five seconds (no harm reaches them). Jade light leaks through its seams just before it bursts, and its pieces throw everything within seven blocks clear. |
| Empathic Mimicry | It plays the ally version of the power it copied (above). With nothing to copy: their attackers are drained (Weakness II) and the strength flows into the ward (Strength, Regeneration II). |
| Telepathy | A psychic shout into every mind attacking them: every mob turns on the nearest of the others for five seconds; a player (or a mob with nobody to turn on) is frightened off, can't land a blow and reels, and a player hears "RUN" and is driven back. |
| Cryokinesis | Everything within ten blocks of them freezes solid, except them and their friends. |
| Radiation | Doesn't wake for an ally. Alone, its thirty-second heat burns anything attacking a nearby ally (3 every half second, and a dose). |
| Sonic Resonance | A circular blast round them throws everything within fourteen blocks back and turns incoming shots around; every mob in it reels (Nausea). |
| Pyrokinesis | The ring of fire rises round the ward instead. |
| Electrokinesis | Lightning leaves the owner's hands, leaps through every one of their attackers in turn (anything under the kill line dies, the rest take 8) and comes back to the hands. Visual lightning: nothing catches fire. |
| Hydrokinesis | A geyser's mark under each of their attackers, and the geysers a moment later throw them into the air (6 damage). |
| Vibe | A breach opens flat in the ground under them, and they drop through it and out of another overhead, beside the owner. Whatever was hunting them loses them. |
| Shapeshifting | Doesn't wake for an ally. |
| Worldwalking | Doesn't wake for an ally. |
| Telekinesis | A palm goes into each of their attackers and doesn't stop. Another goes in underneath the ward, and brings them over to you. |
| Regeneration | The ward is healed in full and cleansed. |
| Matter Assembly | Attackers are shoved back, then plates go up round the ward, a course at a time, for eight seconds. |
| Time Manipulation | Time stops round the ward first (above); they are shielded through the stop and the whole vision, and on a completed return they get the second wind again and the monsters round them fall a heartbeat behind. |

## The new world's powers

**[Redshift](redshift.md#how-it-wakes), [Aurora](aurora.md#how-it-wakes) and [Sunborn](sunborn.md#how-it-wakes) are woken by the story**
in Chapter One (decided, the user, December 22, 2026). For anybody the story doesn't wait for they wake as any power does, with nothing special to see.
[Worldwalking](worldwalking.md#how-it-wakes) wakes its own way.

The other six have a scene of their own each ([the-new-world.md](the-new-world.md#a-new-power)). The blow that would
have ended them is part of it: whoever is about to land it steps up and swings, slowly, and it comes down on the moment the
scene needs. An archer's last arrow arrives then. Only mobs are moved; a player who is attacking is answered, never made to
do anything. With nobody there (the dawn after the first night, or a grant) the same scene plays out on them alone.

| Power | In danger | With nobody there | For a friend or pet |
| --- | --- | --- | --- |
| [Heavyweight](heavyweight.md#how-it-wakes) | Something far too big comes down. They catch it, look up, and throw it (6, or dead under the kill line) | They catch it, and throw it at nothing | Within 10 blocks: they step in under it with them |
| [Shade](shade.md#how-it-wakes) | The blow lands on bare ground. They look up at it from inside their own shadow, and its own shadow takes it by the ankles (5½ seconds). A bomb goes down into its shadow | They fall in, see the sky from under the ground, and come back | No |
| [Overgrowth](overgrowth.md#how-it-wakes) | A shoot curls round one finger, then everything goes green at once and roots hold them all (5 seconds) | The shoot, and the green | Within 16 blocks: the green comes up round the friend too |
| [Entropy](entropy.md#how-it-wakes) | The blade rots on its way down and breaks. Whoever held it backs off, then runs. Arrows get there as dust, bombs cough | The ground goes old under their feet, and comes back | No |
| [Duplication](duplication.md#how-it-wakes) | A way out to the left, a way out to the right, and no time to choose: they take both. The blow lands on the ground between two of them, who look at each other. Whoever swung backs away | The choosing: they can't, and don't | No |
| [Mirage](mirage.md#how-it-wakes) | They throw up their arms and shut their eyes, and nothing comes. There is a wall there, and whatever swung is feeling along it for the end. They put a hand out, it goes through, and the wall falls to pieces | The wall, where there wasn't one | No |

All of them answer a lost fight and a blast only: none can do anything about a fall, lava or drowning.

## Each power's release

| Power | Charge | Release |
| --- | --- | --- |
| Superspeed | Under a second of golden sparks while every threat slows to a crawl. | The relay above: every ally fetched to your side and patched up, or, alone, a lap that cuts down everything weak that was attacking you. |
| Invisibility | Two seconds of six-sided panes showing one at a time all round them, each found and then no more than an edge. They press outward and shake, and by the end some are cracking. | Every pane goes at once, straight out, in pieces. The owner fades for five seconds, every threat targeting them loses them, a burst of force shoves everything within six blocks away (3 damage), and they get Speed II to slip away. |
| Geokinesis | Two seconds of the ground humming, cracks creeping out from the feet. | Twelve rocks tear up out of the ground round them and hover in a ring, held up by a jade seam; then they drop low and drive their palms out, and every rock flies out at once to twelve blocks, throwing everything in that reach back with them, unhurt. |
| Empathic Mimicry | Two and a half seconds of gold threads to every heartbeat nearby. | It takes the shape of the nearest power, or the last one felt, and plays that power's awakening (above). With nothing to copy, threats within eight blocks are weakened and pushed back while their strength drains into the owner (Strength I). |
| Telepathy | Three seconds of everybody else's thoughts: they come in along the ground and through the air from further and further off, more each time, and go round and round their head while nearby minds light up. | The thoughts go back out, lit, into every head there is. Every mind within 24 blocks glows; every mob within twelve attacking them turns on the nearest of the others, and players (or a mob with nobody to turn on) are frightened off. |
| Cryokinesis | Three seconds of frost creeping outward and snow settling. | A crown of ice spikes and the large awakening cold dome freezes everything around the owner. |
| Radiation | Thirty seconds of uncontrolled heat, during which the owner is shielded and the air around them is lethal. | A nuclear shockwave; the ground stays radioactive. |
| Sonic Resonance | Two seconds of humming they can't hear themselves doing: ring after ring over the ground, each closer behind the last, and strings standing up round them that nobody has touched. | Six notes let go at once, and the air breaks everywhere two of their rings cross. It throws everything within fourteen blocks back and turns incoming shots; every threat in it reels (Nausea), and those within eight take 6 damage. |
| Pyrokinesis | Two and a half seconds of smoke and heat. | A ring of fire bursts outward, real fire catching in rings at five and eight blocks, burning threats within eight for 14 and throwing them back. |
| Flight | One second of wind gathering underfoot and spiralling up the body (only under open sky). | The take-off above: a crater blown out of the ground, everything near thrown back, and a straight climb away at Skyburst speed (with the ward, after a swoop and a Skyhook carry), ending in real flight. |
| Electrokinesis | Two and a half seconds of electrical arcs feeding a rotating blue/white corona. | A central lightning strike, then three follow-up strikes a beat apart on the nearest threats (6 damage each), then the discharge: expanding rings that throw back and hurt everything within ten blocks. Visual lightning: nothing catches fire. |
| Telekinesis | Two palms press themselves into the grass beside them, and push. They come up out of nothing, turn over, and have a look at themselves. The hand they hold up, one of those holds up too, a beat behind. | They throw both arms up, and so do the hands, as big as doors. Everything within twenty blocks comes off the ground with one of its own under it: mobs, loose items, lit TNT. Then it's all put outward. Whoever was after them goes hard (5 damage); everybody else is set aside with a brief slow fall, and the two of them come and wait at their shoulders. |
| Regeneration | Two and a half seconds: the blood they've lost runs out over the ground in roots, turns round, lifts off the ground and goes back in, a beat of the heart at a time and faster each beat, and new skin closes from the feet up. | Full health, harmful-status removal, extinguished fire, and a burst of everything a body can grow. Its heartbeat runs out over the ground and heals non-hostile living entities within eight blocks. |
| Time Manipulation | In a danger awakening, eight seconds of stopped time first (above). Then a vision of Odessa on the Last Day, played in two acts. The owner is shielded while the city is prepared. | The Last Day's ending held still: walk up to Sylar (the world blurs from ten blocks) and press the Combo key to grab his sword; time spins back to Ted's side, where you send Peter for the man under the rubble, reach for Ted and are burned back, and his wave throws you off your feet; a few blocks before the blast reaches you time stops, everything (you and your friends as ghosts) runs back to the beginning, Sylar's hand on Ted, and Sylar throws you out. See `time-manipulation-intro.md`. On a completed return home the owner gets the second wind, and nearby monsters lose their target and are left a heartbeat behind (heavily slowed and weakened for five seconds). |
| Matter Assembly | Pieces come out of nothing and into the owner's hands. They nearly fit, twice, and the third time they lock, all of them at once, over their head. | A recoil pulse shoves threats back, then a room of plates goes up round the owner for eight seconds. Matter is filled. Paid construction starts with the actual ability keys. |
| Hydrokinesis | A second and a half of a whirlpool opening at the feet (only with water within 48 blocks). | Three columns of water spiral up round them and break outward as one wave to ten blocks: everything it reaches is thrown back and soaked, and anything under the kill line drowns. |
| Vibe | A little over a second of two breaches tearing open either side of them. | A breach opens flat in the ground under them; they drop through it and out of another overhead, at the first safe spot 16 to 28 blocks away from the threats, which lose them. |
| Shapeshifting | A little over a second of the skin refusing to sit still (alone only): a wolf's jaws, a shell, a spider's legs push up out of them and go back in, with bits of clay coming away. | One of everything runs off in all directions, and they turn into the nearest threat's shape; every threat loses them and turns on the nearest of its own kind for five seconds, or stands confused if it has none. |
| Worldwalking | Their heart stops, and everything within 24 blocks stops with it, without a sound. For three seconds the nine pieces of Hiro's blade come out of their chest and hang where the blade would be. They pull together, and can't join. | Still apart, they go once round them and opens a seam onto the last bed they slept in, in the old world. They go to it with a hand out, and it slams shut before they get there. The shards holding it split, and the splinters go through every monster within 24 blocks (people, pets, golems and quiet animals are let be). Then the heart goes on: all of those die at once (a boss takes 18 instead). |

Each new composition has its own charge and release particle kinds. Primary
cues remain visible on Minimal particles; richer filaments, motes and layered
fronts scale with the particle setting. The shared 768-particle cap remains.
Captions go to chat, one line each with the subtitle in grey, and a caption repeated within ten seconds is skipped; nothing is drawn over the scene. Existing flight/time audio and
the city intro assets are unchanged; other intros use vanilla sound cues and
replay the existing New Beginning cue for their owner.

`PowerIntroHistory` persists one marker per non-time power, including across
death and power reassignment. It is saved before the first charge effect, so
relogging, removing and regranting, or calling the natural awakening callback
twice cannot repeatedly trigger terrain destruction or free healing. Time
retains its existing persistent marker. Interrupted started intros are consumed.

Owners are protected during the sequence (except from `/kill`) and regular ability
actions wait until it finishes. One subsequent fall is cushioned, with a thirty-second expiry.
Eclipse suppression (totality only) remains authoritative. Power removal, logout, death,
dimension travel, and server shutdown cancel active sequences and clear poses.
An intro acquired while visiting the city waits until the visit ends.

## Radioactive recovery

The radioactive awakening uses Critical Mass's charge visuals and radiation hazards.
After its blast carves the crater, the owner teleports to the floor, with no pillar
left beneath them, and lies down for seven seconds. The view stays in first person
as their eyes blink open and shut and their head slowly steadies. Controls, pose and
the previous camera mode return when recovery ends or the intro is interrupted.
See [Induced Radioactivity](induced-radioactivity.md#awakening-and-stress).

## Verification

```text
./gradlew.bat build
./gradlew.bat runGameTestServer --init-script tools/rewind-gametest.init.gradle
powershell -File tools/verify-effect-geometry.ps1
```

The isolated server suite includes the dangers (`PerilGameTests`: a creeper about to blow stops time and holds its fuse, Space-Time answers a player under two hearts that regeneration ignores, a telekinetic catches a deadly fall that electrokinesis ignores, a cryokinetic turns the lava round a burning ally to obsidian), the December 2026 awakenings (`AwakeningSpecGameTests`: Radiation and Shapeshifting never wake for an ally, Hydrokinesis needs water near, an empath awakening as the pyrokinetic beside them and burning the husk with the copied ring, an ally's shield bursting when it ends, Telepathy turning husks on each other, the lightning chain cutting down every husk on an ally, the wave drowning a husk in reach and sparing one beyond it, Geokinesis's rocks throwing a husk unhurt on their beat, Quake's fracture dropping nothing, Flight's take-off crater dropping its dirt), the rescues (`RescueGameTests`: a speedster
running an ally out, a speedster watching their own awakening from outside (the charge's camera path, then the
run's, starting where the first ends and staying on the gust) and the view coming home when it is cut short, a flyer carrying one into the sky, Flight staying asleep under a
roof, and allies out of reach or still standing going unanswered), first-grant and dormant-unlock routing,
duplicate callback handling, Geokinesis charge timing, the ground left whole,
radius limits, bedrock, footing, canceled block breaks, persisted history,
one-time regrants, interrupted charges, regeneration and nearby healing, real
Flight Skyburst, non-burning cinematic lightning, and actual telekinetic item
levitation without item duplication or changed gravity flags. Existing rewind
and city-trip tests run alongside them. Client geometry checks exercise finite
mesh output, bounds, UV/color validity, expiry and all effect payload codecs.
These checks do not replace an in-game viewing/listening pass for the new intros.
