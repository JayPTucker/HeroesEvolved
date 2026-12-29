# Audio: notes for agents

Power sounds, making OGG files, and where to look for long or live audio. Voice chat is in [powers/telepathy.md](powers/telepathy.md); boss music is in the bosses skill ([SKILL.md](../../.claude/skills/minecraft-bosses/SKILL.md)). What the player hears: [power-sounds.md](../power-sounds.md).

Part of the notes for coding agents: start at [AGENTS.md](../../AGENTS.md).

## Music: synthesis is retired (November 28, 2026)

The user scrapped the way the mod's music was made: "stop making the audio like 16-bit". **No instrument is imitated
with oscillators any more**: none of the generators' additive voices (`voice`, `pad`, `sung`, `staccato`, `mallet`,
`hat`, `taiko`, the sine bass) is to be used for a new track. Additive saws for strings, formant choirs, noise hats and
synthesized brass read as an old console, however well they are mixed or measured. Music is now played on **real
recorded instruments** from libraries we may ship (CC0, like VSCO 2 CE and VCSL), in stereo, in a real room, then mixed
and mastered. The user's references set the mood and shape of each track, as before.

### The sound brief (the user's, for all music and sound effects)

The user's brief covers the new music **and the sound effects**: an original soundtrack that belongs in the world of
*Heroes*, *Heroes Reborn* and *Gemini: Heroes Reborn*, ordinary people finding extraordinary abilities while something
bigger unfolds behind the scenes.

- **Atmospheric, emotional and mysterious first,** epic when it earns it. Quiet, introspective passages balanced with
  high-stakes ones; immersive rather than constantly loud. Moods to cover: exploration, suspense, revelation, danger,
  heroism, tragedy, wonder.
- **Orchestral and electronic together:** expressive violins and cellos and low strings; **piano motifs in a spacious
  reverb**; evolving orchestral pads and deep drones; deep cinematic bass, restrained impacts and dramatic percussion;
  wordless choir or ethereal voices where they fit; layered ambient synths and subtle electronic pulses.
- **Synthesis is a texture, never an imitation.** The brief asks for synths, so pads, drones, pulses and risers may be
  synthesized, designed and mixed as electronics (wide, filtered, moving, under the orchestra). They never stand in for
  a real instrument and never carry the melody.
- **A strong melodic identity:** memorable themes for abilities, destiny, evolution and discovery, not generic
  background ambience. Tracks share themes so the score is one body of work.
- **Never** generic superhero trailer music, standard action orchestral music or EDM.
- **Gradual builds, sweeping transitions, evolving layers,** seamless and cohesive. Instrumental, no lyrics. AAA game
  soundtrack quality, with a cinematic dynamic range.
- **Voices are real recordings** (the user's pick, November 28, 2026): a CC0 crowd holding vowels, made into a choir
  by `kit.Choir` (see "The choir" below). Never fake voices with formants.

- **The Last Day's music is now the user's own recorded tracks** (December 3, 2026): `story_after_blast` from getting up
  after the wave, `story_peter` for the film. The user had the synthesized `lastday_evening` and `lastday_run` deleted,
  so the evening before the wave has no music. Their earlier bar for mood (slow, low, dark, sparse, a long reverb, nothing
  synthetic exposed in the mids and highs) still describes what they like.
- **Every other music file is to be replaced,** one track at a time from the user's new references: the
  story cues, Sylar's, the Wither's and the End's themes, and the trailer's all-synth score. Leave each old file
  playing until its replacement lands, so no fight goes silent. The title music (`main_menu`, `main_menu_intro`) has no
  generator here and was not part of the verdict. **Done so far:** the bunker's wake music (`story_wake_music`, "The
  Waking", November 28, 2026), which also states the main theme; rewritten the same day after the user's verdict (see
  "Reusable patterns from the user's second verdict"); it waits on the user's ear.
- **The sections below describe the retired method.** Their bullets about synthesis are history; their bullets about
  playing music in the game still hold: seamless loops, stems started in the same tick, the music channel, fading
  rather than cutting, a dimension change stopping every sound, measuring against the reference.

### The user's references (November 28, 2026)

Measured with `tools/music/measure.py` (files) and `tools/music/browser-measure.js` (videos). What they share: a minor
key over a held pedal with slow chords (i-VI-IV and relatives), sustained strings, piano and pads rather than drums
(only Music_06 drives), most energy in the lows and low mids, wide stereo, long builds out of quiet.

| Reference | Key, tempo | LUFS | Centroid | Bands (low / low-mid / 1-4 kHz) | Width | Shape |
| --- | --- | --- | --- | --- | --- | --- |
| *Gemini* "Exploring-1" (`MYMUSIC\Music\Individual Layers...\!!Exploring-1.flac`) | D minor, a bar every 3.8 s | -23.8 | 104 Hz | 47% / 5% / 1% (48% sub) | 0.21 | a held low chord a bar, hush 33-48 s, one swell at 60 s |
| *Gemini* Music_06 layer 183300580 (`!!Music_06 - 183300580...flac`) | A minor, 75 bpm | -18.1 | 445 Hz | 60% / 25% / 7% | 0.17 | sixteenths, 21% percussion, full stops |
| *Heroes* "Fire and Regeneration" (YouTube R02jI6Ci-98) | modal, no clear key | -14.1 | 440 Hz | 34% / 59% / 6% | 0.40 | one two-minute crescendo, -25 to -11, then a fade |
| *Heroes* "HRG is the Pilot / Hold on to Peter" from 5:17 (k4qVlx_pH54) | C# minor pedal, about 70 or 93 | -13.7 | 299 Hz | 72% / 19% / 5% | 0.41 | quiet opening, huge sustained climax, long quiet tail |
| *Heroes* "Peter Jumps" (the show's opening, WBFYFYVM5Pg) | F# / C# | -14.1 | 385 Hz | 37% / 31% / 5% (26% sub) | 0.30 | crescendo into a big sustained finish (Mohinder's speech over it) |
| *Heroes* "Nathan Says Goodbye to Peter" (l1-E6pZtW-4) | wandering, C / E minor | -24.8 | 434 Hz | 27% / 59% / 7% | 0.94 | intimate, mostly -35, one swell near the end |

The video numbers come from YouTube's lossy audio and the series' TV mixes, so treat their top end and loudness as
rough; the shapes, keys, band balance and width are what to design to.

### How music is made now (`tools/music/`)

- **The libraries,** both CC0 by Versilian Studios, fetched once with the user's permission and never committed:
  `build/vsco2` (VSCO 2 CE: `git clone --depth 1 --filter=blob:none --no-checkout https://github.com/sgossner/VSCO-2-CE.git`,
  then a no-cone sparse checkout of `/*` minus `/Miscellania Raw/`, `/Brass/OldTrombone/` and `/Percussion/temp/`,
  2.7 GB; set `MSYS_NO_PATHCONV=1` in Git Bash) and `build/vcsl` (VCSL, a full `--depth 1` clone, 6.2 GB: the
  Steinway B and Kawai grands, uprights, harps, vibraphone (struck and bowed), wine glasses, hand chimes, tubular bells,
  every drum and cymbal, frame drums and darbuka, Dan Tranh zither, organs, recorders, saxophones). Neither has a choir:
  the choir is real voices from Freesound ("The choir" below).
- **`kit.py`** maps instruments by file name, checks octave numbering against a measured pitch, evens every
  instrument's level, pitches with a polyphase resampler, holds sustains past their recording (`extend`) and plays
  legato lines (`legato`). `kit.hits(name)` gives unpitched one-shots by dynamic. `py -3 -I tools/music/kit.py` lists
  everything.
- **`studio.py`** is the mix: `Song` (bars and beats), buses with EQ, level automation, delay and sends to a
  convolution hall built from an impulse response made here (`hall_ir`), the electronic layer (`pad`, `drone`, `pluck`,
  `sub`, `riser`, `reverse_swell`), and `master` (fold the tail onto the head for a loop, glue compression, look-ahead
  limiter, loudness to a LUFS target, stereo Vorbis written in blocks, a WAV preview in `build/music-preview/`).
- **A track is one script** (`the_waking.py`), run with `py -3 -I`; `--report` prints each bus's share of each section
  and `--bands` each bus's share of each band. Its docstring holds the provenance: which references, their numbers,
  and that nothing was taken from them. Credits go in the sound folder's `credits.txt`.
- **Measure every render** with `py -3 -I tools/music/measure.py ours.ogg reference.flac --sheet out.png` and look at
  the sheet.

### The session players (December 25, 2026): how the next track is played

The user's verdict on the recorded tracks so far: "really poor quality". The user makes the music for **boss fights and
the scene that saves Lily**; everything else is ours, made one song at a time and heard by the user before it goes in.
It must sound "really similar to the Heroes soundtrack" (their two links: Peter's theme, fm7PQha9BPE, and "Nathan Says
Goodbye to Peter"). The first is `what_the_sky_let_go.py` (the new world's first quiet, `newworld/Landfall`). **It has been
in the mod since that day** (`client/sound/EndingMusic`, as they come round in the crater).

What was wrong was how the samples were played, not the libraries. Measured in them: neighbouring notes up to 9 dB apart
(`kit.py` evened an instrument on one note), a wine glass 58 cents sharp, side signal jumping from .1 to 8 times the
middle from one note to the next, soft attacks 0.1 to 1.8 s late, soft layers hissing 35 dB under the note. So
`tools/music/players.py` measures **every recording** and corrects its pitch, loudness, width and start before anyone
plays it. Use it, not `kit.load`, for a new track: `Piano`, `Struck`, `Strings` (three desks a few cents apart, one bow
over a line), `cloud` (a recorded section held still, for pads), `reverb`, `echoes`. A track is a script of note tables with
one function per part; the parts play in parallel processes and `--only piano,air` replays some, so a change takes under a
minute.

- **Compare thirds of an octave with the reference, section by section,** not one centroid. Peter's theme is even from 40
  to 500 Hz (10 to 15 dB under the total each), then falls about 5 dB an octave. Ours was 6 dB too loud at 800 to 1,000 Hz
  and 5 too quiet under 160: the tune sat too high and the basses too low in the mix. Moving the whole piece down a minor
  third, the first statement down an octave, and the basses up 4 dB fixed what equalizing would have hidden.
- **Lonely means the pad leaves.** A pad 8 dB under a solo piano still fills every gap between its notes. It is 12 to 14
  under now.
- **A melody that starts under its accompaniment is lost.** The violins entered 4 dB below the broken chords; print every
  part's loudness per section and put the tune on top in each.
- **Check held chords against the lines over them** for semitones: a suspension resolving F to E in the cellos rubbed
  against violas still holding the F.
- **A limiter that always reports the same reduction is reporting itself:** `np.convolve(..., "same")` pads with zeros, so
  the gain halved at both ends of the file. Pad with the edge value.

**The wail.** The user's verdict on the first version (December 25, 2026): "really good", and "the one thing that was
really missing was the vocals", the high wordless "Heeeea" that is "a signature in most Heroes music". So a track of ours
that wants to sound like the series needs one, on a line of our own. `tools/music/voice.py` sings it: single periods of a
real singer's held notes laid down again at our pitch and pace, never formants or an oscillator. The singers are VocalSet
1.2 (zenodo.org/records/1442513, **CC BY 4.0**: Wilkins, Seetharaman, Wahl and Pardo, "VocalSet: A Singing Voice Dataset",
2018), in `build/vocalset/FULL`, never committed. **A track that ships with this voice needs that credit in its sound
folder's `credits.txt`.** Only the ee, eh and ah notes are there (straight, forte, soft and belted; 250 MB of the nine women, 320 MB
of the eleven men, fetched out of the 2.1 GB archive by byte range).

The verdict on the second version, sung by a soprano with vibrato and running notes: **"It should be a man's voice and closer
to what you hear in the YouTube videos I sent."** What that voice does, measured in both videos:

- **It is a man, in a man's range.** In "Nathan Says Goodbye to Peter" he calls on E4 and B4; in Peter's theme on B4 to D5.
  Never write above D5 as sounded: higher than that, a man is heard as a woman.
- **One gesture: slide up a step or a third in about 0.3 s, stand on the note 2 to 6 s, let go and glide down over 0.7 s
  onto a lower note, and stay there.** Two or three notes to a call, 8 to 20 s apart. No running notes.
- **He hardly shakes at all** (3 cents either way, no vibrato) and sinks 10 to 25 cents through a long note. `Voice(shake, drift, sag,
  steady)` set that; a third number in a note is how long the slide into it takes. Ours shook by 17 cents before.
- **The whole call comes back quieter about 2.5 s later** (the second video), in a very long hall (`P.echoes` on the voice's bus, three beats).
- **Choose the singer by measuring, not by name.** On C5 the voice in Peter's theme has a hole of 20 dB at 1,500 Hz between two
  strong humps (about 900 and 2,000): that is a bright "eh". Tenor `m3` comes within 6 dB of it on D5 and 5 dB of the other
  video on E4 (`belted=.75`); basses and baritones carried that high, and the countertenor, are 7 to 16 dB off. Lower
  and softer calls want some "ah" at the same time (`"ea"`, `"eaa"`).
- **The cry is in how it opens, not in the pitch.** In the reference the first harmonic holds level for four seconds
  while everything over 1.8 kHz rises about 25 dB. `call(opening=...)` does that: dark at first, widest just before he lets
  go. With loudness alone driving it the rise was only 14 dB.
- **Carry a hard note up, not a soft one:** high notes in the set are mostly quiet head voice, dull and flute-like, so
  `Voice.pick` weighs how hard a note was sung over how near its pitch is.
- **Stay off the ends of a recorded note:** the last periods before a singer lets go crackle, and each time the reader reached
  one a burst of roughness stood in the spectrogram.
- **Everyone else steps back while it calls** (`GIVE_WAY` in the song: 1 to 4 dB). Measure how far the voice's harmonics
  stand over the rest from 400 to 6,000 Hz: -1 to +6 dB in Peter's theme, -5 to +8 here, and more only where he is all but alone.

The verdict on the third version, sung by the man: **"I like that"** (December 25, 2026).

**Then, heard in the whole ending: "I still think the vocals need to be a mans vocals and in this they sound more like whining
after eating bad food than what it does in the youtube clips"** (December 25, 2026). So both videos were measured again, all of
them this time (the first study had only 1:53 of the 6:14 of Peter's theme). These findings **replace the ones above where they differ**; the singer
is Shenkar (L. Shankar), trained in Indian classical singing:

- **Nothing slides slowly.** He swings up into the first note from about three semitones under it, a semitone past it and back (a quarter of a
  second in all), stands on it 0.3 s, is up a step within 0.15 to 0.2 s, holds 2 to 2.5 s dead straight, and drops a step
  in about 0.3 s. Ours climbed over 0.35 s and slid down for 0.8 to 1.3 s: that was the whine. `call(cry={})` sings his way (`Voice.cry`).
  His other gesture is one note swelling from nothing over 2 s, held 5 to 7 s (C5, at 0:22 and 1:25 of Peter's theme).
- **He sings through a quarter-second echo:** the same climb comes back at 40.89, 41.14, 41.39 and 41.63 s, and 57.80, 58.05, 58.30 and
  58.56 s, hardly quieter each time. The echo 2.5 s later comes on top. That is what makes one man sound huge.
- **A singer must have really sung the note.** Tenor `m3` never goes above F#4 in VocalSet, so he was carried up as much as eight
  semitones to D5: the pitch of a cry with the effort of a mumble. Only `m9` (a countertenor: a man's trained high voice) sings C5 to F5 out loud. This
  overrules "carry a hard note up" above. Pass `near=1.2` so `pick` cares about the pitch a take was sung at.
- **Tone, harmonics 1 to 10 against the first, in dB:** his C5 is 0, -2, -19, -4, -16, -18, -20, -25, -29, -33; his B4 is 0, -4, -20, -13, -18, -20, -20, -26, -27, -28.
  Ours was 6 to 24 dB short from the seventh up: a cry without ring is a moan. `m9` on "ea" with tenor `m11` on "eaa" 4.5 dB under him (his ring fills the dip at 3 kHz),
  a 10 dB shelf at 3,200 Hz and a dip at 1,500 Hz come within 6 dB of it on every harmonic of C5, in the mix.
- **How to see a voice in a full mix:** whiten the spectrum, then score each pitch by its harmonics from 900 to 6,000 Hz less the
  gaps between them. The line, its slides and each echo of it stand out; an octave below shows as a ghost. A pitch crossed only on the way between two notes gives the
  echo times to a hundredth of a second.
- **Looked at and left:** ten solo aalaps on Freesound by `sankalp` (CC BY 4.0): the Carnatic singer holds nothing above G#4, the Hindustani one nothing above D#4.

Two samples were sent on December 25, 2026, the same 49 s of the ending: high like the clips (`m9` and `m11`), and a fourth lower with three men (`m11`, `m3`,
`m7`). The verdict: **"High was my favorite, lower was good, I feel like it can be mixed into high."** The first try gave the low men notes of their own; it was turned down (below).
What stayed from it: `voice.sing` is how every track sings, a far call is the high man alone, the slow slides behind the calls are one swelling note each (`SWELLS`), and:

- **Clicks and beating look alike** in the level per 10 ms (two lines a fourth apart ripple by 4 to 6 dB). Look at 9 to 16 kHz in 3 ms windows instead: a click stands
  far over the 60 ms round it there, and these stay within 4 dB.

All three tracks (`how_it_ends`, `the_landing`, `what_the_sky_let_go`) were sung again like this the same day, with no beat moved, and sent. The verdict: **"I dont really like the low parts in here, it doesn't mix that well."** Why, measured:

- **The low men had a tune of their own:** parallel fourths and fifths under him, each with his own swing up, his own mouth and his own quarter-second echo, so a second line stood 5 to 7 dB
  out of the mix beside his 9 to 12. On the island's last call their A rubbed against the B flat in the basses.
- **The clip has nobody under him.** An octave below his held notes in Peter's theme there is nothing but the floor (3 to 6 dB, against 12 to 25 for his own harmonics). One man and his echo.
- **What does blend is the same line an octave down:** the same pitch to the cent (the same seed), no swing of its own, faded in under the held note, only its first two harmonics
  (two low-passes at 0.8 of his note) about 8 dB under him, in the middle, and no quarter-second echo. The second line is gone from the mix then (2 to 4 dB, what the music alone gives).

Two samples of the same 49 s were sent on December 25, 2026: that ("one voice"), and the low men answering alone, never with him ("taking turns"). The verdict: **"I like new-voice-3-one-voice.mp3, but I still feel like we're missing the mark just
by a bit. These vocals are just not there 100% compared to the notes"**, with a third example, "a good theme I want to stick around with": "Kirby Plaza" (Ry8XzXbZMxU, from 2:18). So the
sound was right and the **notes** were wrong. All three cues were read again, each sung note against the chord under it:

- **He aches, then comes home.** The note he holds is outside the chord; he falls a step from it into the chord, and stays there. "Kirby Plaza" at 2:25, over D: G (.95 s), A (.55), G (.25), F sharp
  (over a second), which is 4 5 4 3, and the F sharp is the note the strings are holding. "Nathan Says Goodbye to Peter": B over F, down to A (raised 4 to 3). Peter's theme: C over E minor, down to B (6 to 5).
  Often the chord changes just as he falls. Ours had it backwards: it held a chord note and fell off it, and five of version 3's six calls ended outside the chord.
- **So write a call from the chord:** pick a chord note to end on, hold the note a step above it for 2 s and more, fall, and give the last note 1.2 to 2.3 s with a long fade. When the chord changes, the last note belongs to the
  new one. Check each note against the chord **and** the tune over it (`tools/music/degrees.py`).
- **The calls of a scene are one melody:** B, C, D, then down again in Peter's theme, minutes apart. Ours all went to the same D.
- **His bends** (`Voice.cry`): he scoops in from two or three semitones under without passing the note (`swing=(2.6, .15)` where the first note is a long one), creeps up .3 before a jump (`lean`), lands .3 past it (`over`), and
  gives a short top note one slow swing of a quarter tone (`wave`). A long note stays straight.
- **The strings take his last note,** very quietly, and hold it on, never past the chord it belongs to.
- **The harmony of "Kirby Plaza"** is a slow loop in A minor, about four seconds a chord: Am F C G Dm, Am F G, Am F G Em, ending on A major and then D; a string tune in long notes over it does the same thing, a leaning note on the
  chord, then a step down. Its loop is anybody's; its tune is not ours to use.

The sample written this way (the same 49 s, "ache then home", version 3's singers and low octave): **"I mean this is closer, yeah. I like where it is going"** (December 25, 2026). One more
thing was measured then, his mouth through a call, and all 35 calls of the three tracks were written again and sent the same evening ("version 6"). Asked whether its vocals are right: **"Yes"** (December 25, 2026). So this is how he sings from here on; do not start again from the voice.

- **His mouth opens all through the note he aches on** (the 4th harmonic comes up by 10 to 15 dB on the first in three seconds) **and stays open as he comes home,** only softer. Ours shut on the last note.
- **What is left between our three men and him** was one smooth curve over eight held notes (3.8 dB off on average): a little less at 600 to 1,000 Hz, more at 1,800 to 2,100 and over 4,300. `voice.MOUTH` puts back 60% of it.

**How to write a call now** (`voice.sing`): `(when it starts, [(note, seconds), ...], how hard, "near" or "far")`. A short note to step up from if he needs one (`PICKUP`), the note he aches on, what he falls through, home.
Give `harmony` (the chords), so the strings know how long they may hold his last note. The octave under him, his bends, his mouth and his loudness come by themselves. Then `py -3 -I tools/music/degrees.py`: every call has to ache
and come home, and no note may rub against the tune for over half a second. What worked best:

- **Let the chord do it:** he holds a note that belongs, the chord moves under him, and now it aches; then he falls into it (time stopping in How It Ends: D over B flat, then over F, then C).
- **Hand the note on:** where the piano is about to begin the tune, he ends on the tune's first note, as it begins (the strike, and bar 9 of the wake-up song).
- **The same place, the same call,** once: the top of the tune is under the island's last call, CHAPTER ONE and the wake-up song's bar 31, and all three are D C B flat A. Not again: see the next one.
- **Ache and home is how he sings, not a tune, and it had become one.** The user, of the first All the Way Down (December 27, 2026): "a bit much. I love the vocals, but be sure we're not being repetitive with it. It doesn't
  need to seem like it's the same thing over and over." All four of its calls were a step up and the same step down, and so were 53 of the 83 in the 23 pieces there were. The voice stays; the lines have to differ.
  Run `py -3 -I tools/music/calls.py NAME`: it says what shape each line has and which come back. **No two calls in one piece have one shape.** Other shapes that ache and come home: falling from the top without stepping up
  (E D C B flat, with everybody who falls), a leap and a step up that stays there (A D E), a sigh of two notes (C B flat), down a step and then a third (D C A), one low note from nothing and back (`Scene.man`'s `swells`).
  Two or three calls to a minute are enough, and he answers the tune when it has stopped moving, or has a stretch to himself; he doesn't double its top every time.
  The user on the second versions: "That sounds a lot better yeah" (the same evening). So six more pieces got lines of their own, by what happens in the scene: he hangs on a note outside the chord and drops as time stops (E C); he climbs, and
  is on the last note before its chord is (B flat, C sharp, D into the white, `her_side_of_the_door.py`); past the note and back up to it (E C D, `counting_for_years.py`); two notes only, for half of a name (C D); a leap for everybody running
  (C F D, `one_look_back.py`); down with the chords and past home (E D C sharp D, `both_hands.py`); the Endborn's own half step, a fifth above theirs (B flat A, `one_of_them_knows.py`). Only his part is played again (`--only singer`): the
  rest of the balance stays where the user liked it. He isn't in F5 for long: it is the top of what the singer has.
- **"A bit much" is also how many things move at once.** That version had a line that kept starting over at the top, sixteenths in the piano and the cellos, horns, a crowd and a drum on every beat of the fall. What stayed is him, a heart and
  one chord at a time, and one rising line for the end of it. Take a part out before turning it down.
- **Not F over a chord whose violas have E,** if another home will do: a half step between home and the strings is no home.
- **The landing's gains are pinned,** so when he sings something new there, work out the four in `FIXED` that are his (`voice`, `voice_far`, `answer`, `calling`): -19, -29.3 and -32 LUFS over their loudest ten seconds.

**The whole ending** (`how_it_ends.py`, then `the_landing.py`; December 25, 2026; **in the mod**, as `how_it_ends.ogg`; the verdict on the
second version: "I like that", and "pretty solid" once the crash was filled).
The user asked for music "all the way to the landing and titlecard and endborn scene ... You don't have to have music
playing the entire scene". The first version took that as leave to stop: it was cut dead in stopped time, as Sylar cracks, at Peter's
"NO!", and from the struck sun to the end of the loading fall. The verdict: **"I like everything you made in the part-2 after like
1:44 but everything before that is eh... the random stops and cut offs are bad. Especially with time stopping."** What they like is
`the_landing.py` (the fall, the title, the Endborn king; its gains are pinned in `FIXED`, so it stays what they heard); everything before it was written
again. Rules from it:

- **Music under a scene never stops for an effect.** Where the scene goes quiet the music gets small and goes on: the drums and the low
  end have gone by then, the held chord and one voice stay, and it swells back into the next bar. Fewer players, never none.
- **What they liked was a tune over a steady bar with its chords moving; what they didn't was scoring blow by blow** (clusters,
  tremors, a heartbeat, a reversed tape, each new thing starting at a cut). Write one tune through all of it, and let the scene's blows be downbeats of
  its bars: `Bars(start, end, count)` measures the bars so that they are.
- **Measure it as well as you can hear it:** no fall over 9 dB and no jump over 11 dB inside .4 s (levels over .25 s), and nothing under
  -48 dB, anywhere before the end. The first version fell 44 to 58 dB in five places.
- **Keep the held chords as one unbroken list** (`CHORDS`), with one long swell over them (`SWELL`). A note two chords share stays under one bow, and every
  change is a crossfade. That alone makes a cut impossible.
- **Put a new part beside the part they like, in thirds of an octave:** loud with loud and quiet with quiet are within about 2 dB from 40 Hz to 6 kHz now.
- **Look for rubs before playing:** list each melody note that lies a half step from a note of the chord under it for over .8 s. A
  major seventh on top is the sound of this music; the same half step inside one octave is a mistake.
- **A climb must land.** The fall climbed for eight seconds and stopped dead at the strike; the user: "if we can fill in the gap from when the music stops
  after the crash landing, then its pretty solid after that". It comes down on the chord it was climbing to now (`the_landing.strike`), no quieter than
  the climb, and is within 5 dB of what was there before by the time the piano has the title's tune.
- **To add to a recording they like, lay only the new notes over it,** through the same desk with the same pinned gains (`desk.Score` with a
  part of its own): nothing else can change.
- **A note that rings into a real silence** (there is one in the landing, after the king's order, and the user kept it) must not come back after it. `desk.Score.put` ends
  it inside the silence, and `desk.Score.apart` gives each stretch its own echo and room.
- **Read the beats off the film's own sound** (rises of 7 dB in 40 ms), not off pictures two seconds apart.
- **The second reference's calls (l1-E6pZtW-4, 3:00 to 4:50), measured:** up a step, still for 2 s, down again; 12 to 25 s apart;
  answered a fifth lower and farther off; glides several seconds long behind them; a chord that hardly moves under it, and 20 dB
  of growing in a hundred seconds. The island going in is built that way.
- **Kalimba notes under F4 are more thumb than note** (a click half as high as the note): play them an octave up.
- **In the game it is one file that follows the films,** not a cue for each scene. `endgame/EndingScore` says where in the recording the film on the
  screen is, every tick, from the film's own numbers (each part counted back from what it leads to, so that falls on its beat);
  `client/sound/FilmScore` plays it there. Where the scene is somewhere else than what is heard (Peter or Claire isn't there, the island is small, a film was
  skipped or brought in late, the server is slow), a second player begins there under the first and they cross over in 1.6 s, or it comes in hard
  on a great beat. With both of them there and a server on time it plays straight through. A film with a piece of its own is less work: the next bullet.
- **A piece for one scene** (`the_name_on_the_sign.py`, "The Name on the Sign": Claire's coming home to Peter's shop; December 25, 2026). Four steps. (1) Work out every
  beat of the film in seconds from its geometry class, and find a bar that runs through them: at 3.53 s nearly every bar fell on something (`BARS`), so the tune
  keeps its time and still turns as he turns. (2) Write it on the film's own clock, 0 at the film's first tick, with a tail after the last picture. (3) `ship.py --song NAME`, an entry in
  `sounds.json`, a small class of marks beside the geometry (`reborn/ReunionScore`: the beats as recorded, where film and recording end, and a `sounds/FilmMarks` of the
  beats it must be right under), one line in `client/sound/SceneMusic.SCENES`. (4) A test that the film's beats are still where the recording has them
  (`ReunionScoreGameTests`): every line there waits for the one before, so one longer line moves the rest and the music has to be played again.
  `SceneMusic` begins part of the way in if the film does, lets the tail ring over the game, and fades it for a player who skips.
- **What the user said of it:** "Sounds good except for the really high volume on one area, just lower it a bit." The embrace stood 8 to 10 dB (3-second loudness) over
  everything round it; it is 4 dB over it now. **A quiet scene's one great moment gets 4 to 5 dB, not 10:** what makes it great is who joins in, not how loud. Turning down one stretch of
  a mix they like: a gain curve on the finished mix (`SOFTER`, given to `SCORE.main`), and prove that the rest is the same to the sample. Mixing it again to the same
  loudness would have turned everything else up.
- **The second of them is the supper at Guynorman's** (`nine_evenings.py`, `reborn/SupperScore`; December 26, 2026). Its film cuts faster than any bar can, so there are no bars:
  every note is on one of the film's own ticks, the chord changes with each evening and the strings climb a step with each clock. A film with its own ticking and
  breaking keeps the top of the sound for those: no wood in the music. The film's chime was a half step off the tune and sings its first note now (`SupperFilm.heard`):
  **look for the notes among a film's effects** (note blocks, bells, amethyst) and put them in the music's key, or the music in theirs. `desk.held` is the low strings holding a list of chords.
- **Two films of one night have a piece each** (`is_she_in.py`, `six_oclock.py`, `reborn/NightScore`; December 26, 2026). What the film does to its picture, the music does too:
  every lamp that goes out takes a voice of the first chord with it, the picture that sticks three times has three notes that stick, and he walks home at one beat to a step
  (11 ticks). Lamps that come on at times only the street knows ring in the music's key, so nothing has to wait for them. A piece in which nobody sings near needs no `voice` bus.
- **Look for a tempo before bending one** (`nine_and_one.py`, `all_of_it.py`, `reborn/LighthouseScore`; December 26, 2026). The nine's film has eleven pages at uneven times, set by how long
  its lines are. Trying every beat from .2 to .34 s against them found one, .25 s, that all eleven fall on within a tenth of a second: the pulse stays even, and only the length of a bar
  changes (fours, and threes before a page). Lily's tune has eleven notes, one to a page, so the missing man is a missing note. A film that can leave a part of itself out jumps on its
  own clock, and the music crosses over there by itself (`FilmMarks`, more than three seconds away): begin both sides of the gap alike.
  Take the beats from the game, not from a sum of your own: `DialogueTiming.ticks` adds in floats, so a line is a tick longer or shorter than it should be, and over a whole film that was .15 s.
- **A thing in the picture can be one note** (`come_down_love.py`, `over_there.py`, `reborn/KiteScore`; December 26, 2026). The third mast's light is a note held high up: plucked at, it goes flat; wound in,
  it comes down the scale a bar to a pull; bent over the hills, it bends into another key, where the note that was home is still there and is the third of somewhere else. Lily's tune has
  never got to its last note where he is ("Six" stops one short), and gets there as he walks after it. Where a film has feet of its own, the music has no drum.
- **One picture for five pieces** (`up_you_get.py`, `not_that_way.py`, `the_gap.py`, `reborn/LastNightScore`; `what_he_held.py`, `a_lamp_in_the_window.py`, `reborn/MendScore`; December 26, 2026). The last
  night and the supper after it are about two people with their arms held out and a gap between them, so the music is two notes held apart, D and A, and what is between them: F sharp is Lily's
  light (major), F is Claire, whose own tune begins on it (minor), and with neither it is bare. That says what happens without a new tune for it: he pulls the light down and the chord turns
  minor; the shield closes on one note, and their hands miss each other by the note nobody plays; the page burns from its middle. **Find the scene's picture first, and then the interval that is it.**
  When the film changed (two beams that become one, and a flare that is only further off), the picture's idea could be played: two lines that meet on one note, and three steps up to the light's note
  that stop half a step short of it (F for F sharp). A danger that has not gone doesn't get its last chord.
- **A film can speed up like a drummer** (`her_side_of_the_door.py`, "Her Side of the Door", `reborn/DoorScore`; December 27, 2026). The iron door, Lily's goodbye, the chapter's title and the sky. No one beat
  runs through the run to the button, but its cuts are 2.1, 2.0, 1.9, 1.7, 1.5, 1.4 and 1.35 s apart: that is an accelerando, so each gap is a bar of four and the great tune's eight bars end on the slam.
  **If no tempo fits, look at whether the gaps shrink evenly.** Stopped time then goes at the film's own heartbeat (1.2 s). A tune somebody never finishes says it for them: Lily's stops a note short of home every
  time after the glass opens, and that note, an octave up, is the first of the tune under the title.
- **Look for a beat in what they say** (`counting_for_years.py`, "Counting for Years", `reborn/HallScore`; December 27, 2026). "We've been counting for years" and "Noon will tell us" ask for a clock, and Noonday's
  locked hall had one in it already: from the open case to the last lamp is eleven even steps of 2.29 s, with the reveal on the fifth stroke, "Noon" on the tenth, the First folding away on the eleventh and the dark on
  the twelfth. A search over two landmarks and a number of steps finds that in a minute. The bell is a tubular bell (`kit.py`, "bells") slowed under C4; its own partials are up to a quarter tone out, so it stays under everybody else.
- **Something that moves on the screen can play the tune** (`half_of_a_name.py`, "Half of a Name", `reborn/ColdScore`; December 27, 2026). Lily is folded away in the middle of a name and her lamp rolls down the
  deck slower and slower. Its place is a formula (`ShipGeometry.lamp`), so the music box has a note at each ninth part of the way, worked out from the same formula: her first phrase without its last note, stopping
  where the lamp stops. Everything before that is on one beat of .98 s, found the way the hall's clock was.
- **A scene's own sounds have notes: measure them before choosing the key** (`both_hands.py`, `reborn/BeamScore`; December 27, 2026). The beam (`reborn/beam_1`) rings on D5 and A5 for three seconds after it is
  gone, and Lily's tracker beeps a B. So that piece is in D, with only D and A while it shines, and begins on a G chord, whose third is the beep. In any other key the film would have been out of tune with its music.
- **When somebody in a scene stops, the beat stops, not the music** (`one_look_back.py`, `reborn/LeavingScore`). The run has one beat of .475 s through every picture and the dark between them. It ends as one of them
  looks back, a music box goes on alone, and the last second of that swells into the run again, so the way back in is a rise of 7 dB and not a blow.
- **A film that stops dead: cut the music with it, then hold its last chord** (`one_of_five.py`, `reborn/SteelScore`; December 28, 2026). Everything ends in the middle of its bows, hall and all (the `silent` list of
  `desk.Score`, .05 s), half a second is empty, and the chord it was cut off on comes back as one that stands still (`players.cloud`) for as long as the room does. The five pieces of steel are the five notes of a chord, and
  each leaves it as its piece is touched. A tune told to stop (Lily's, at "no") goes on from its next note when the film gives it back. The first mix had its glasses an octave too high: compare each section's bands with a
  piece that was liked (1600 Hz stood 11 dB over the others). No `voice` bus at all is allowed now (`desk.calling`).
  Then take the music out of a recording of the game and look at what the effects alone do: the whoosh of time stopping was 4 dB over anything in the music (now a third of it), and the piece ringing in
  the dish was 11 dB under the chord it rings with (the music gives way there, `LEVEL`).
- **A silence the scene has already is kept** (`one_of_them_knows.py`, `newworld/FeltScore`): nothing plays until every head in the hall comes round. A piece may begin late; what it may not do is stop in the middle.
- **A film's moment of silence must not stop the music.** `SoundManager.stop()` stops that too, and it begins again a second later as if nothing had been written for it: use `SceneMusic.only`, which leaves the
  music on, and write the silence into the piece (over the white there is one voice and one line of violins).
- **A scene in parts that wait for one another** (`all_the_way_down.py`, "All the Way Down", `endportal/PlungeScore`, `client/sound/PlungeMusic`; December 27, 2026). Being dragged into the End is a pull, a fall over the loading End,
  a light until everyone's game is ready, a breach and the titles, and nobody knows how long the two waits are. The recording has a clock of its own with a stretch of whole bars for each wait: what is wanted goes round in it (`under`, `lit`)
  until the next part begins, and that part's first beat is a blow, so it is come in on hard and on time from anywhere in the bars. The functions are pure, and the test plays them for one to twelve players, any wait and a skip.
- **A film that hushes the game hushes the music too.** `PlungeFilm` lets only its own sounds through in the fall, by a list: the music was asked for every tick and never sounded, and only a live run's log said so
  (`MUSIC` lines where what is heard stands still). Look for `PlaySoundEvent` listeners before giving a scene music.
- **A heartbeat in a scene is its beat.** The fall's was every 28 ticks, so its bar is 1.4 s and the heart was moved by two ticks to stand on it.
- **VOLUME ONE's titles are one tune.** Chapter Five's (in `all_the_way_down.py`) and Chapter Four's (`under_the_crown.py`, "Under the Crown", `wither/ChapterFourScore`) both have the great tune from its beginning, four bars from the light on the
  lettering to the beast's feet on the ground, and its leap as they land; the man has something else to sing in each. VOLUME TWO's has the tune's second half. Chapter Four's third bar is Claire's own tune, because the great tune has it there, and
  everyone else leaves as the lens comes up to her cage. **Chapter Three's has the user's own track** (`WayBackMusic.Part.INTRO`, from the moment they land): give it nothing.
- **A piece that hands over to the user's track is written backwards from it** (`what_you_carried.py`, "What You Carried", `endportal/GreetingScore`: what the Dragon says before its fight; December 27, 2026). Measure the track's first
  seconds (its key, its lowest notes), only measure it, and end on its first chord as it comes in under yours: the piece is in D minor and climbs to the fight's E in its last two bars. The user wanted "just instrumentals" there, so nobody
  sings, not even a crowd, and the cellos have the lines: two bars to each thing it says. The words set the times (`Greeting.spoken()`), so a line changed in `en_us.json` fails `EndScenesScoreGameTests`: write the music to it again.
  **What a speaker's own voice does to the music under it is only in a live run.** The Dragon's growl under each line is one short sound at under half its pitch, so it lasts as long as the line, and it stood 17 dB over the music. The growl came
  down 6 dB (`.7F`) and the piece's quiet two thirds came up as much: find the piece in the recording, take it out, and compare the two second by second.
- **What happens at both ends of a fight can be one idea** (`somewhere_else.py`, "Somewhere Else", `endgame/CastOffScore`: everyone down, and thrown off the End). It begins with the four notes the Dragon's speech began with, slower.
  It goes home with them over the change of worlds: `new Scene(...).carried()` in `client/sound/SceneMusic` is all a scene needs for that, and what is after the change keeps to nothing, because nobody knows how long the loading is.
- **Hand over to a fight's own loop by ringing over its first gaps.** The Wither's score begins with a hit and a second and a half of almost nothing; with our last chord dying away there was a hole of 1.3 s at -33 dB. The chord is held four seconds
  longer than the picture, in the loop's own key, and the loop comes in under it as the card goes (`ChapterFourScore.ITS_OWN`).
- **A piece for a fight** (`everything_twice.py`, "Everything Twice": Guynorman; `one_slice_at_a_time.py`, "One Slice at a Time": the lighthouse's keeper; December 28, 2026: "I dont have songs for them, you'll have to make some?";
  the user on both: "Yes it sounds good"; and `two_hundred_and_eleven.py`, "Two Hundred and Eleven": the Director; `and_a_second.py`, "And a Second": the Signalman, whose tune only gets to its last note in the film after him, `nine_fifteen.py`).
  A fight has no clock, so the recording has a stretch for each of its parts: a blow, a few bars that are heard once, the bars that go round, and a pad, the first bars of the round played again, so the game can cross from the end of the
  round into its beginning while both play the same. The numbers are in the script (`fight.Stretch`) and in one record (`sounds/FightScore`; `GuyScore`, `KeeperScore`, `DirectorScore` and `signal/SignalScore` are the four there are); `FightScore.Follower` is pure and says where
  the music should be; `client/sound/BossMusic` asks it once a tick and `FilmScore` plays it. **For the next boss: a script, a record, one line in `BossMusic.FIGHTS`.** What cost time:
  - **The idea of the fight is the form of the music.** He breaks everything twice, so every bar comes twice; the lamp goes round in 240 ticks, so four bars do; the Director never got to noon, so a bar has eleven
    steps (3 + 3 + 3 + 2) and the bell never strikes twelve until he is down; nothing arrives on red, so every few bars all of it is struck once, hangs, and lands. Take the bar from the fight's own swing in ticks, so blows and beats meet by themselves.
  - **It is dry and struck beside a film's.** Measured against the user's own fight tracks (centroid 310 to 450 Hz, .2 to .36 of it struck, 2.5 to 5 low strokes a second), the first take was all hall. `fight.nearer` halves the hall,
    `fight.Skins` are hand drums, `fight.spiccato` short bows. A pad that isn't as loud as the bars it stands for is heard as a dip: compare the two by the second.
  - **A next part comes in on the next bar** (a beat, where a bar is three seconds), **the last blow at once.** A film on the screen has the music; the fight's goes in twelve ticks and begins again on its part's own blow.
  - **Two of anything want to be told apart by where they are.** His tune is answered by itself upside down (G dorian is its own mirror image, so every chord has one that it is seen as): as a second voice over the first it
    was mud; after it, from the other side of the room, it is a mirror. Check every held note against the chord that comes under it later, not only the one it began on: three of its rubs were a note held into the next chord.
  - **An entity is all a screen knows of a fight,** and only in the world the player is in: one left behind in another world is never told that it is gone (`fought(level)`). Guynorman also only walks through town, so he says himself whether he is fought to music (`GuyEntity.sings`), and a film's own copy of him (`played`) is never asked.
  - **Check it in a live run:** `BOSSMUSIC` lines in the log (`uitest/MusicLog`) give the part, the place and how often it has begun. A driver that turns the music slider to 0 makes everything look broken, and one that begins
    while the land is still being made runs the fight at half its speed under music that doesn't wait: begin once `server.getAverageTickTimeNanos()` is under 15 ms (`uitest/turning/DirectorFilm`).
  - **The bars that are heard once are a way up, not a wait.** After the first blow the Director's stood at -31 dB for four seconds with only a clock in them, 10 dB under the rest: in a yard with footsteps that is music that has
    stopped. A blow on every bar, each a little stronger and the last one in three, and it is never under -25.
- **`scene.py` holds what every such script had copied from the last one:** the chords, who plays a list of notes into which bus, the drum, the crowd, the man and a desk to begin from. A new score is its
  own notes. Give it no lambdas: the players are other processes, and a closure can't be sent there. `scene.bend` draws a finished part off its note, as a pulled string is.
- **A music box is a peak with hardly any loudness.** Set by loudness alone, its first notes in a quiet place stood 21 dB over everything round them (nothing else is over 16). Look at the peaks over
  the loudness beside them, not only at the loudness, before anybody hears it.
- **What each part of it is there for:** wood ticks from the moment she is told that she can be hurt, because that is a clock; the tune stops one note short of home as he
  sees her sleeve, and gets that note at the end, under "There's only one man in town who can do it".
- **How loud it is against the effects is settled:** the user heard the game's own sound for all of it and said "Yes volume is correct". The recording alone
  is at -20.8 dB over the last cut and the game's whole mix at -18.5 dB (RMS, both sliders full). Make the next scene's music as loud as this one.
- **A new part inside a finished recording** (the 2,473 tries inside stopped time, 25 s, and 46 s since December 27, 2026; the user: "Love it", and "no wails during the timelapse"): one number
  in `PUT_IN` in `how_it_ends.py` (where it goes in, on the clock the rest is written in, and how long it is), and the same number in `EndingScore`, moves everything after
  it. Four are in: the tries, the later self's goodbye, Claire's last line and Sylar not healing. Put a part in between two bars, never inside one, or that bar's last
  notes go with what comes after it; a line played beat after beat (`own` in `cello_song`) has to be split there by hand. First prove that with 0 no note changes and with 20 every later one moves by 20; only
  then write the part. It is written on the scene's own ticks (`THROWN_BACK`, `GOES`): the tune sets off and is thrown back to its first note, less far each time.
  `wordless` in `desk.Score` is where not even an echo of the man is heard.
  Making a part longer later is the same number again, and every beat of the part itself by hand. New notes go at the end of each player's function, and new spans at
  the end of `AIR` and in clouds of their own, so that the rest is drawn as it was; then compare the new file with the old one outside the part (same place to the sample).
- **When a scene wants silence at its peak** ("THINK!", and all of it gone at once), everything that hits, bows and sings stops together, and one low open fifth stays under
  the room's own echo: 12 dB down, at 5 dB in .4 s. It reads as silence, and it is not the cut-off the user disliked. And one thing the listener knows by heart may stop a
  note short twice (the tune, as he counts, and as the hand is held out to him): the note that is missing says the line that nobody speaks.
- **A long stretch with no great downbeat needs beats of its own** (`FilmMarks`' second list): between the blast and the last cut there is none for 63 s, and a live run that
  stuttered as he went off had the music .9 s late all the way through the tries, so "THINK!" missed its blow. `EndingScore.GOES`, `THINK` and `HAND` each come right after
  something quiet, where the crossing over isn't heard (never put one right after a line played alone, like the hand's: two of it, a little apart, is worse than being late); only
  the greatest hit (`THINKS`) is a blow it may come in hard on. Measured again: .13 s off there. `UndoneGeometry`'s own beats are held to them by `EndingScoreGameTests`.
- **Leave a sound of the film alone:** where the scene has a heartbeat that runs away, no drum beats against it; the short bows get faster in its place.
- **A climb with blows in it that keep no time** (Sylar breaking, eight times in 14 s): the blows, the chords and the top line fall on the film's own ticks (`CRACKS`), each a
  step higher than the last, and the pulse under them is already the next part's, counted back from where it lands (`R`). So it lands without a change of time.
- **What waits for something of unknown length goes round in whole bars:** four bars (271.2 to 287.5 s) while the new world loads, two while a big End is
  eaten. Both ends of a round are at the same place in the bar, on the same low note, at the same level.
- **`FilmScore` can begin anywhere in a file** (LWJGL's `STBVorbis`; the game's own reader only starts at the beginning) **and reads 20 seconds
  ahead,** so the game standing still while it changes worlds isn't heard. The game stops every sound as the player changes worlds:
  `mixin/CrossingMusicMixin` stops everything but the music there while the ending plays.
- **A changed recording needs `EndingScore`'s numbers changed with it,** and `tools/music/ship.py` to encode it (`--heard FILE.wav` ships
  the very recording the user passed). `EndingScoreGameTests` plays it through every way the ending can go. To hear what the game plays without a sound on the
  user's PC: the live runs below write it to a file, and `uitest/MusicLog` says where the music should be and is.
- **To judge it with the picture:** the talk was filmed with `ending-film.init.gradle` (`-Pfrom=1000 -Pto=2560`: 78 seconds of film in nine minutes), the
  rest with `arrival-film.init.gradle` (it gave up before the longer ending was over; it waits two minutes for the last cut now).
  Live runs came out silent but for their last ten seconds (`-Plive=true -Psound=true -Pwave=`): voice chat's client opens a
  speaker as a player joins, singleplayer and its own server switched off included: the same file again, with its silence written over the game's sound from
  the start. `uitest/MusicLog` closes that speaker in a run with `-Pwave`. What was there before they joined is lost, and the file's header
  counts only the voice chat's: read the samples after `data` yourself. One file sent to the project's folder must be under 20 MiB: two passes at a fixed rate, in two parts.

### Reusable patterns from the first recorded track

- **Even levels on a sample's loudest stretch, not its start.** The bowed glass and vibraphone swell in slowly, so
  levelling on their first 1.5 s gave them 18 and 35 times the gain and the opening came out 4 dB louder than the
  theme. `kit.loudest` takes the loudest 1.5 s.
- **Velocity picks a recording, not just a gain.** The solo violin has only a soft and a loud layer, and 0.55 already
  rounds to the loud one: the hush came out 21 dB louder. Choose the layer for the timbre and set the level with bus
  automation.
- **Balance with ungated loudness per section** (`Song.report`). Gated LUFS ignores silence, so a part that plays for a
  second reads as loud as one that plays throughout. What worked: the lead 3 dB over its accompaniment, the pad and
  drone 10 to 12 dB under the lead, the peak about 6 dB over the quiet sections.
- **Find brightness with `report_bands` before reaching for EQ.** The violins carried 69% of the 1-4 kHz band. A
  two-pole shelf only bites an octave above its corner (a 2 kHz shelf of -5.5 dB takes 1.6 dB off at 2.5-4 kHz), so
  move the corner down rather than deepening the cut. A violin melody will measure brighter than the references' TV
  mixes (ours 545 Hz against 300-445); the user's ear decides, not the centroid.
- **A continuous layer is wrapped into exactly one loop** (`circular` in `the_waking.py`). The master folds everything
  past the loop onto its start, so a drone rendered into the tail would play twice over the first seconds. Notes that
  cross the join are the opposite: they ring on into the start, which is how the closing glass and vibraphone bridge
  the seam (check the seconds either side of the join; The Waking's measure -30.2 and -29.4).

### Reusable patterns from the user's second verdict

The first version of The Waking was "a bit better", but the stingers weren't noticeable, it wasn't Heroes enough and
the melody was forgettable. What the rewrite changed:

- **A theme is one cell, not a tune.** The forgettable theme was eight bars of mostly steps. The new one is a single
  cell, D-A-Bb (a fifth up, a half step up, sighing back), that climbs each time it returns (D-A-Bb, D-A-C-Bb, D-A-D)
  and runs through every part: the theme, the zither's echoes, the solo violin, the horns, and in sixteenths as the
  low strings' ostinato (`CELL` in `the_waking.py`: root, fifth, the step above, fifth, on every chord). Reuse the
  cell in later tracks.
- **A stinger is an event 4 to 6 dB over its surroundings, landing out of a stop.** At first the swells were part of
  the texture; then, on their own bus, they came out 10 dB over and would have been crushed by the limiter.
  `Song.stop(start, end)` silences every bus that obeys stops (the stinger bus and the drone don't) while the reverb
  rings into the hole: a beat before the strike and half a beat before the dark stinger, a fifth of a second before
  the rise lands. Check each with the seconds before, during and after (The Waking: -26.2, stop -33.4, then -21.7;
  -17.5, stop -28.4, then -15.9).
- **Each stinger after one of the user's references:** Stinger 02 (dark: a reversed gong into a sub boom, low brass and
  a low "uh" choir blooming about three seconds in), Stinger 01 (rise: the choir's "ahh" and the strings' tremolo
  swelling with timpani and bass drum rolls into an impact), Stinger 03 (strike: a wide chord on everything, ringing
  away). `swell()` in the track shapes a held sound into a bloom.
- **The series' colours, from the recorded kit:** a pedal under i-VI-iv-III, a driving ostinato in sixteenths (Music_06's),
  the darbuka's groove (`darbuka_doum`, `darbuka_tek`, `darbuka_ka`; the strokes measured: 1 is the deep one) with a
  frame drum, and a plucked zither (VCSL's Dan Tranh) echoing the cell through a dotted-eighth delay.
- **Short notes are levelled on their own length** (`kit.loudest`): a spiccato levelled over 1.5 s was mostly silence
  and got 17 times the gain; the ostinato then still came out as loud as the melody and sits 9 dB lower.

### The choir

The user wants choir like *Gemini*'s Score 01 stingers (`MYMUSIC\Music\Stingers and Transitions\Score 01 - Stinger
01` to `03`: 6.4 s choral swells, about -16 LUFS, 67 to 74% of their energy at 250 Hz to 1 kHz, wide) and the series'
cues. Neither instrument library has voices, and no free, clean, multisampled choir with a licence we may ship exists
that we found: Splice INSTRUMENT (what Spitfire LABS became) binds its presets to Splice's service, Pianobook needs an
account and checking pack by pack, and Freesound's "choirs" are mostly synthesized or NonCommercial.

- **What we use:** Shane Vincent's (ShangusBurger) GameSoundCon 2024 crowd recordings, CC0 on Freesound: a crowd
  singing every vowel on one note near F3 (men) and F4 (women), each take about 5.5 s held. We take the MS-decoded
  takes of Ahh (764220, 764221), O (764230, 764231), Ooh (764232, 764233), Uh (764234, 764235) and the hum (764229);
  the same session also has Eh, Ih and i, and other microphone arrays (XY, binaural, FUMA, spaced omni).
  `py -3 -I tools/music/kit.py --fetch-choir` fetches the public HQ previews (128 kbps MP3, no account needed) into
  `build/choir-src/audio/`, which is never committed. Credit them in the sound folder's `credits.txt`.
- **`kit.Choir`** trims each take to where it sings, measures its pitch near F3 (173 to 179 Hz), shifts it at most
  five or six semitones (notes fold into C3..B3; further and the voices turn chipmunk or giant), holds it past its
  length through the steady middle, and plays chords with a different take on each voice, spread and a few tens of
  milliseconds apart. Voicings live in the track (`VOICES` in `the_waking.py`).
- **Rejected:** klankbeeld's choir recordings (CC-BY 4.0) wander chromatically (warm-up vocalises) or lean on notes
  outside the key; synthesized "choirs" (Diboz, MarknKris1996, Jovica's Invisible Choir); anything NonCommercial.
- **Levels:** the first choir came in 4.6 dB over the violin melody at the peak. It sits right about 4 dB under the
  lead and level with the strings at the peak, about -28 against a -26 lead in the hush (`Song.report`).

### Measuring a reference you only have as a video

`tools/music/browser-measure.js`: open the video in the built-in browser, paste part 1 with the javascript tool, let
it play, paste part 2. The page's audio goes through a Web Audio graph into silence and only numbers come back; nothing
is downloaded or kept. Several tabs can measure at once. **YouTube autoplays the next video into the same player**, which
spoiled two captures before part 1 learned to stop on `ended`, `emptied` and `loadstart` and at the video's own
duration; ads are skipped by the player's `.ad-showing` class. For a cue that starts partway, set `window.__m.from`.

## Reference audio (the user's library)

The user keeps the audio to work from in **`C:\Users\jaypa\OneDrive\Desktop\MYMUSIC`** (outside the repo, about
1.9 GB; it was `Gemini Heroes Reborn Audio` on the desktop until November 2026). It holds `Music`, `Ability Sound
Effects` and `Original Audio Sources`: the soundtrack and ability sounds extracted from the game *Gemini: Heroes Reborn*
(score by Wendy Melvoin and Lisa Coleman). The user marks the files they pick with a leading `!!`.

**It is a reference, never an asset.** It belongs to its owners: never copy, trim, resample, layer or encode any of it
into the mod, its tools' output or its tests. Listen to it and measure it, then make our own sound that answers the same
need: the same job, mood, length, tempo and rough spectrum, with our own parts and our own melody (for music, played on
recorded instruments we may ship; see above).

| Folder | Use it as the reference for |
| --- | --- |
| `Music/Gameplay Score` | a theme's states: each score bank has Exploration, Combat and sometimes Stealth versions of one piece, the model for a boss's phase loops and for music that changes with play |
| `Music/Individual Layers and Alternate Encodings` | how those states are built from stems that share a tempo and key, so one layer can come in or drop out at a phase change |
| `Music/Stingers and Transitions` | phase changes and arrivals (4 to 11 seconds) |
| `Music/Short Music Cues` | defeats, victories, story beats (3 to 9 seconds) |
| `Ability Sound Effects/Telekinesis` | Telekinesis: charge, hold loop, push, throw, impact, disperse, and catching bullets |
| `Ability Sound Effects/Time Slow`, `Time Travel` | Space-Time: a slowed-time loop and its release, travel, and the "time view" loop and release |
| `Ability Sound Effects/Tornado` | the shared tornado's loop and release (Superspeed, Flight's Tempest, Maelstrom) |
| `Ability Sound Effects/Additional Ability Events` | vortex pulls and pillars, fire slams, thrown projectiles and their explosions, shoulder impacts, a loud time travel |
| `Ability Sound Effects/Ability Feedback` | the "can't use that" cue (a refused press) |
| `Ability Sound Effects/Individual Source Sounds` | single unmixed layers, for picking apart how a mixed effect is built |

- **Measure, don't guess.** Read a file with soundfile from `build/audio-tools` (it reads FLAC and WAV) in a script run
  with `py -3 -I`, and write down its length, loudness, tempo, the bands that carry it and how it starts and decays, with
  a spectrogram next to one of ours. Design to those numbers.
- **Loops come in pairs.** The library's held sounds are a loop plus a release (Time Slow, Time View, Tornado, the
  Telekinesis hold); make held powers the same way, with the release playing when the drain stops.
- **Record provenance.** Note in the generator which reference a new sound answers and that nothing was taken from it.
  `tools/verify-skill-content.py` already checks the custom sounds' provenance.

## Reusable patterns from the story cues

(The Last Day's own music is in the next section.)

The Last Day's pods and the bunker's waking have four short music cues (`tools/generate-story-cues.py`, `ModSounds.STORY_*`,
played once by `IntroDirector.cue` on the music channel when a `TimeIntroPayload` stage arrives): `story_sealed`
(PROLOGUE_POD), `story_years` (PROLOGUE_YEARS, with the *103 years later* title), `story_ward` (PROLOGUE_WARD, sealed in the Helix Ward), and the waking's `story_wake_music`, a seamless 128-beat loop that `client/sound/BunkerMusic` fades in once the
player is out of the pod and the alarm is over (BUNKER_MUSIC) and fades away when `BunkerService.music` sees them leave
the bunker (BUNKER_EXIT, with the *What happened...?* advancement). The wake music is designed to the shape of the reference track the user picked (`Individual Layers and Alternate Encodings`,
Music_03: D minor, about 92 bpm, roots D-F-D-C, a hush at 35 to 55 s and its peak near 60 s) with our own chords and motif, and two swells inside it follow the user's Score 01 stingers: a rise to the peak at 1.5 to 2.5 s,
sung by a synthesized choir (`sung`: additive voices shaped by vowel formants, ~5.5 Hz vibrato) round C5 to E5, where
the references' voices sit (round vowels, most energy near 300 Hz).
- **A loop has no seam when its tail wraps round.** Render one loop plus a tail, add the tail onto the head (the last
  chord, the pulse and the reverb ring on into the start), make the loudness arc end where it begins, and skip the end
  fade (`finish(..., loop=True)`). Its length is a whole number of chords and beats (16 chords, 128 beats).
- **Music never starts under an alarm.** It waits for the alarm to end and fades in (`BunkerMusic`, 4 s), and fades out
  (5 s) rather than cutting.

- **Design to the library's numbers.** The library's stingers and short cues measure 3 to 10 seconds, -18 to -23 dBFS RMS,
  a peak one to three seconds in, a two to three second decay, mid-heavy (centroid 0.7 to 2 kHz), roots on D, A and E.
  The first renders came out 3 to 5 dB loud: normalising only the band above 150 Hz ignores a cue's low end, so the
  targets there sit about 3 dB under the full-band goal. Measure ours with the same script before shipping.
- **A thump's click can own the envelope.** `story_sealed` first peaked at 0.1 s with a 0.5 s decay and a 2.5 kHz centroid:
  the knock under its thump was louder than the pad. Keep the knock just audible and let the pad carry the peak.
- **Write long OGGs in blocks.** libsndfile's Vorbis encoder overflowed the stack (exit 0xC00000FD, no message) when
  handed the 80-second track in one `sf.write`; `finish` now writes 4096 frames at a time.
- **Music steps aside for a cue.** `IntroDirector.cue` stops the vanilla background track first, so a beat never plays
  under a song.

## Reusable patterns from the Last Day's music

The Last Day's music is the user's own two tracks (below, and "The user's own tracks"); its synthesized stems
(`lastday_evening`, `lastday_run`, `client/sound/LastDayMusic`) were deleted on December 3, 2026. What's left of
`tools/generate-lastday-music.py` makes the crash of every window bursting (`lastday_shatter`) and the ringing in your
ears after it (`lastday_ringing`), played by `client/DazeView`.

- **Stems that join at any moment are started together** (a lesson from the deleted stems): two loops on one chord
  chart start in the same tick, the second silent (`canStartSilent`, or a zero-volume sound never starts), and only its
  volume moves when it should come in. Starting the second stem later lands it anywhere in the bar.
- **Reverb with filters, not Python loops.** `fast_reverb` is the story cues' Schroeder room built from `lfilter` combs and
  allpasses.
- **Muffling the world without touching settings.** See `DazeView` in [story-and-scenes.md](story-and-scenes.md): the
  ringing plays on the master channel, which the duck leaves alone, and so do the wave's rumble (`WaveRumble`) and the
  screams heard while out cold (`PanicSounds.dazed`).
- **Distortion from our own recordings, made live.** `PanicSounds.Dazed` reads the same CC0 crowd and scream clips as the
  panic, slowed to about two thirds with a wandering rate, low-passed at a drifting 600 to 900 Hz, through a big reverb,
  swelling with a 70 bpm double-thump pulse. `WaveRumble` is pure synthesis: a sub-bass sine rising from 32 to 48 Hz,
  low-passed noise for the ground, band-passed noise for the roar, and sparse rattles, all building to the moment of
  impact. Nothing from the reference library is in either.
- **Screams are single performers, never a crowd filtered down.** The first panic voices were cut from one crowd
  recording with a harmonic mask; the user heard them as poor quality, and a runner switched voices between screams.
  Since December 2026 `tools/prepare-screams.py` cuts clean CC0 Freesound recordings, one performer each (fetched once
  with the user's permission into `build/scream-sources/`, never committed): a loudness gate with hysteresis finds the
  utterances, anything under 20 dB over the recording's own floor or clipped is dropped (four of eighteen sources
  were), and the rest are high-passed, levelled to -17 dBFS RMS and written as Ogg Vorbis (`audio/panic/<voice>_<n>.ogg`,
  `audio/cry/` for Lily, who was cut in December 2026; nothing plays those now). `PanicSounds` groups them by voice and gives each runner one; the crowd bed also lets a whole
  scream carry from far off. Credits: `audio/panic/credits.txt`.
- **The user's own tracks (m4a) become Ogg without ffmpeg or Blender** (neither is on this machine):
  `powershell -ExecutionPolicy Bypass -File tools/m4a-to-wav.ps1 IN.m4a OUT.wav` (Windows' MediaTranscoder; copy the
  file out of OneDrive first, or it fails with "Unknown"), then `PYTHONPATH=build/audio-tools py -3 tools/wav-to-ogg.py
  OUT.wav OUT.ogg`. libsndfile's Vorbis encoder overflows its stack (0xC00000FD) on one big write, so the script writes
  in 4096-frame blocks. Their music is never remixed, only peak-limited. The Last Day film's song is
  `story/story_peter.ogg`, played by `client/sound/FinaleMusic` (fades in over 3 s, out over 2 s, on the music channel,
  keeping vanilla's music away). Over Ted's shot the user's `ted-explodes.m4a` (`story/story_ted.ogg`, 11.7 s,
  `--normalize --peak 0.9`, about -12 dBFS) plays as `FinaleMusic.TedTrack`: in over 2 s from `Finale.TED`, out over
  2.25 s from `Finale.DETONATE` (`tedLevel`, from the film's clock `LastDayCinematic.clock()`), at most `TED_PEAK` (0.7),
  with the song dipped only to `DUCK` (0.55) under it, so the two blend (the first cut, at full volume with the song
  down to a quarter over 1 s fades, was "a bit" loud and didn't blend). It arrived with an even level all through (no climax to line up), so it follows the shot. **Never `SoundManager.play` from inside a
  tickable sound's `tick()`:** the engine is walking its list of ticking sounds and the new one joins it mid-walk
  (ConcurrentModificationException in `SoundEngine.tickNonPaused`, a game crash). Queue it with `mc.tell` (`FinaleMusic.cueTed`). It was turned up with `--normalize` (one gain to a 0.95 peak, +6.6 dB) because it
  arrived peaking at 0.45. While the film plays, every other sound stops (`IntroDirector`, PROLOGUE_FINALE) and stays
  out (`LastDayCinematic.hush`, a `PlaySoundEvent` filter that lets through only the song and the film's own `ui`
  sounds): the user wanted no screaming and a silent explosion under the song. The film's start stops every sound
  category except MUSIC (`SoundManager.stop(null, source)`), so music already playing can fade instead of being cut.
- **The user's tracks by place** (December 3, 2026; all made with `wav-to-ogg.py --normalize --peak 0.9`, which
  reads FLAC as well as WAV): `story_leaving` (leaving-apartment.flac) from the street doors opening on "I'm ready"
  until the wave, and `story_after_blast` after it, both `client/sound/StoryTrack` (one class for a looped story track:
  fade in and out, 0.8 underground, once a day); `story_peter` for the film (`FinaleMusic`); `story_exploring`
  (exploring-bunker.flac) for the present-day waking, played by `BunkerMusic` in place of the synthesized
  `story_wake_music` (its file and generator are left, unused).  At the head of the stair (`BunkerService.atStairHead`: the last
  three steps and up, over the ruin's lot, known only where the bunker lies its full `BunkerBuilder.DEPTH` down) the
  server sends `BUNKER_TOP` once (`SURFACED`); `BunkerMusic.surface()` fades the exploring loop out over 5 s while
  `story_exit` (exit-the-bunker.m4a, December 6, 2026; 5 min 24 s, -23 dBFS) fades in over 2 s and plays once, not
  looped. Walking out of the ruin (`BUNKER_EXIT`, with *What happened...?*) runs the same crossfade if the stair head
  didn't, and never restarts it; the exploring music won't restart over it while the player is up there. Both FLACs arrived quiet (-24 and -26 dBFS), so even at
  full peak they sit near -21 and -20 dBFS: if they're too quiet in game, only a limiter can take them further.
- **After the wave, the user's second track** (`after-explosion-1.m4a` → `story/story_after_blast.ogg`, made with
  `wav-to-ogg.py --normalize --peak 0.9`, about -14 dBFS: a first cut at -19, "a smidge" under the film's -17 as asked,
  was "really quiet" in game, so a track's dBFS against another's is no guide to how loud it feels over the game;
  a ceiling of 0.95 overshoots to 1.03 after Vorbis encoding, so 0.9)
  is `client/sound/StoryTrack.AFTER_BLAST`: started once at `WAVE + DAZE` (on your feet) by `IntroDirector`, taking over
  looped, dipped to 0.8 underground, faded out over 3 s for the film, Noah's scene or the pods.
- **Slowed time's three sounds are the user's own** (December 7, 2026: `sfx_ablty_timeslow_strt/loop/stop_01.wav`
  from `OneDrive\Desktop\Music-HeroesEvolved`, their own folder, not the reference library) as
  `ability/time_slow_start`, `time_slow_loop` (9.94 s, joins without a seam as delivered: the step across the join
  was under the 99th-percentile step inside it) and `time_slow_end`, each through `wav-to-ogg.py --peak 0.9` and
  nothing else. `client/sound/TimeSlowLoop` plays them on each client from `ClientTimeFlow.slowed(player)` (a field
  slower than 1 and not stopped reaches the player, or they hold it), so one rule covers Between Seconds, Perception,
  the holder, those caught and server-wide reach: start once as it turns true, the loop eased in over 2 s under it and
  looped (`looping`, not streamed), and as it turns false the loop out over 0.75 s under the end. The server's old
  slowed-time cues (`TIME_SLOW_STOP` at start and end, Perception's beacon and warden sounds) were removed so nothing
  doubles; stopped time keeps `TIME_SLOW_STOP` and its own loop.
- **A dimension change stops every sound** (`Minecraft.setLevel` calls `soundManager.stop()`). A cue that must finish
  plays before a teleport across dimensions, not across it.
- **The Company raid's track** (December 7, 2026: the user's `agents-raid.flac`, 81.6 s, arrived at -20.8 dBFS with a
  0.66 peak) is `sounds/music/company_raid.ogg` (`COMPANY_RAID_MUSIC`), made with `wav-to-ogg.py --normalize --peak 0.9
  --loop` (about -17 dBFS, 80.8 s). It ended with 0.8 s of ring-out after the music stops, which looped as-is drops out
  for that long every turn; `--loop` finds where the music stops (the last 20 ms window within `LOOP_DROP`, 9 dB, of the
  track's median level), ends the file there and adds the tail onto the start, the way a loop rendered here folds its
  tail (nothing else changes). Check a loop by playing it twice end to end: the level across the join stayed at about
  -20 dB and the step across it was smaller than a typical sample step. `client/sound/RaidMusic` plays it looped on the
  music channel (in over 2 s, out over 3 s, vanilla's music held off with `SelectMusicEvent`) while `ClientCompany.op()`
  is RAID, which the server says to the raided and to anyone within `Raid.REACH` of their home (`CompanyOps.kind`,
  `Raid.around`); coming back while it fades brings it up where it is rather than from the top.

- **The way back's three tracks** (December 21, 2026: the user's `sylar-wayback-intro`, `-fight` and `-fight-end` FLACs) are
  `sounds/music/sylar_wayback_{intro,fight,end}.ogg`, made with `wav-to-ogg.py --normalize --peak 0.9 --loop` like the
  raid's. `client/sound/WayBackMusic` asks one question each tick, `wanted()`: INTRO from landing in the frozen city, FIGHT
  from the stab (`IntroScene.fightAt`), END from the blow that beats him until everyone is home (the butterfly effect, the
  theft and Peter's scene). Each fades over the one before it; a lost hold fades whatever plays. His Collection's theme
  (`SylarMusic`) now plays only in his hall.
- **The End's two fights play the user's own tracks** (December 22, 2026). The Dragon has `end-dragon-fight.flac` as
  `sounds/music/end_dragon_fight.ogg`; Sylar has the way back's `sylar_wayback_fight`. `client/sound/EndBattleMusic` loops one for
  the whole of each fight and fades between them; the synthesized arrangements for each phase no longer play. Still
  synthesized, each until the user gives a cue: the chord as the Dragon falls (`end_false_victory`) and the record. `MUSIC HOOK` in
  the code marks where a cue is wanted; the reveal has none. From Sylar's last hit to the crater it is ours ("The whole ending" above);
  `end_last_light` only plays when his death has no film.

## Reusable patterns from Sylar's theme

Sylar's boss theme (`tools/generate-sylar-music.py`: three phase loops, a stinger, a last chord and the record in
`sounds/music/sylar_*.ogg`, played by `client/sound/SylarMusic` and, for the record, a jukebox) is modelled on the
library's gameplay score states (Score 04's Exploration, Combat and Stealth, and the Combat states of Scores 06
and 08). What the player hears is in [sylar.md](../sylar.md#music).

- **Import the synthesis, don't copy it.** The generator loads `generate-story-cues.py` and `generate-lastday-music.py` as
  modules (both guard their `__main__`) for their voices, choir, drums, ostinato, brass, reverb and `finish`, and points
  `finish` at another folder by setting `cues.OUT`.
- **Phase loops are one chart.** All three loops are the same 24 bars (D minor, 68 bpm, 84.7 s) in three 8-bar
  sections, each adding layers to the last, so any can follow any; the music manager swaps them when the phase changes
  and the stinger covers the cut. The record joins eight bars of each, the stinger at the turns and the last chord,
  each part levelled first (`level_to`) so the joins match.
- **Measure more than loudness and brightness.** Beside length, tempo, key, RMS and centroid, compare a five-band
  split (sub, low, low-mid, 1 to 4 kHz, top), the percussive share (median-filter HPSS on the spectrogram), onsets a
  second under 200 Hz and over 3 kHz, crest factor and the 4-second loudness arc. The first theme matched the
  reference's tempo and key but had a third of its 1 to 4 kHz energy and half its high onsets; a kit (taiko-style drums
  with a bright slap, toms, claps, shaker, cymbal swells and crashes at the section turns, clockwork anvils) and
  brighter strings brought the action loops to 621 and 708 Hz centroids and 6.8 high onsets a second, inside the
  reference Combat states' range. The scripts are scratch work, not kept: rebuild them from this list.
- **A drum's long body reads as tone, not percussion.** Pushing a slow-decaying sine kick up lowered the percussive
  share; a shorter body with more skin and slap raised it. Pitched layers (strings, bass, choir) always count against it.
- **Check a spectrogram sheet** of ours stacked over a reference, with a peak lane marking samples over 0.75: it shows
  section crashes, gaps, clicks and clipping at a glance.
- **The game's music channel, not a sound.** `SelectMusicEvent` returns the phase's `Music` (min and max delay 0, replace
  current) while the local player is in the hall, and null (silence) before he wakes and after his last chord.

## Reusable patterns from one-shot sounds

- **A blade through air is swept noise, not metal.** Hiro's sword (`tools/generate-katana-audio.py`): a narrow band whose
  pitch and loudness rise and fall together with the swing (Strouhal: about 0.2 × speed ÷ thickness, 0.5 to 2 kHz), loudest
  on the motion's own beat, which `--check` measures. Only drawing it rings, once the blade is free of the sheath.

- **A loop heard from a place in the world must be mono.** Minecraft places only mono sounds; a stereo file plays at
  full level wherever you stand. The breach hum (`client/sound/BreachHum`, from the user's `sfx_breach_loop_01.wav` by
  `tools/prepare-breach-loop.py`, which downmixes and crossfades the join) starts at volume 0 with
  `canStartSilent`, swells in and fades out per tick, and asks its source (`BreachViewClient.openMouth`) where it is
  each tick rather than holding the object.
- **A sound's looping flag is read when it starts.** `SoundEngine.play` takes `isLooping()` once, so a
  `AbstractTickableSoundInstance` made looping and cleared afterwards keeps looping. The prologue's pods played the
  city's blast three times this way (December 2026). `IntroDirector.Loop.once()` now returns the sound and is called
  before `play`.
- **Don't pitch a one-shot down to make it far away.** The pods played the city's blast at pitch 0.62, which smeared
  the synthesized noise into mud. A distant version gets its own file at pitch 1 (`intro/pod_blast`, from real
  gran cassa and timpani in `tools/generate-pod-blast.py`, encoded by ffmpeg when soundfile is missing).
- **A sound heard far off, late and from its side** (the meteors' booms, December 2026, `client/MeteorBooms`): send the
  event at once and let each client wait its own distance at the speed of sound (17.15 blocks a tick), then play a
  **mono** file with `Attenuation.NONE` placed 8 blocks from the camera toward the source, at a volume from a falloff
  you write (`MeteorGeometry.loud`). Near and far are separate recordings (`meteor/boom_near`, `meteor/boom_far`, made
  by `tools/generate-meteor-booms.py` from VSCO bass drums and timpani; soundfile writes the Vorbis, no ffmpeg needed).
- **A held rumble whose strength follows the game:** one `SynthSound` stream rendering a steady texture
  (`client/sound/MeteorRumble`), its loudness set as the channel's volume every tick, and anything slow (how near the
  landing is) read from a volatile and eased per sample, since the stream renders seconds ahead.

- **A bang in the open is one hard edge and a long way for it to go** (`tools/generate-sun-strike-audio.py`: the bang, the blow and the ground, for the day the sun is struck). The first few milliseconds make it loud, not
  the level: a crack over a dropping thump, then what comes back off the hills, later and duller each time. The ground's shaking is noise under 60 Hz with things rattling over it; without the rattle small speakers played nothing at all.

## Reusable patterns from the power sounds

Every power got a palette of original synthesized cues in November 2026 (`sounds/PowerSounds`, `sounds/PowerCue`, made by
`tools/generate-power-audio.py`). What the player hears is in [docs/power-sounds.md](../../docs/power-sounds.md).

- **One hook gives every action a sound.** `AbilityUseService` calls `PowerSounds.used` after each press, follow-up,
  dismissal and release, so core moves and skill-tree actives all sound without per-move code (a class's Ultimate plays its own cue as it opens). Pick a
  different cue in the tables at the top of `PowerSounds`, not at the call site.
- **Did the action already make a sound?** `mixin/ServerSoundCountMixin` counts every `ServerLevel.playSeededSound`;
  take `PowerSounds.mark()` before something runs and compare after. Space-Time, Sonic Resonance and Vibe (hand-made
  sounds) only get a cue for silence, and a release only plays when it did something.
- **Impacts from one event.** A `LivingDamageEvent.Post` hook plays the attacker's power's impact where the blow lands.
  Plain swings are told apart by `AttackEntityEvent` in the same tick (style strikes go through `StyleHits.hurt`, which
  fires none), vanilla projectiles by the direct entity's namespace, and damage over time by a 1.5 floor.
- **Making OGGs here.** `build/audio-tools` holds numpy, scipy and soundfile (`py -3 -m pip install --target
  build/audio-tools --no-deps scipy`), and soundfile writes Vorbis. Synthesize in Python, normalise loudness on the
  band above 150 Hz (sub-bass alone is silent on laptop speakers, so give thumps a mid-range knock), keep peaks under
  0.8 because Vorbis overshoots, and check the files with numbers and a spectrogram sheet before wiring them in.
- **Private cues.** A stealthy move's cue goes to its user alone as a `ClientboundSoundPacket` (`PowerSounds.play(...,
  alone)`).
- **A power with no palette is silent, and nothing used to say so.** Power Amplification was missing from
  `generate-power-audio.py` and `PowerCue.POWERS` until November 2026, so every Supercharge played no power cue.
  `PowerSoundsGameTests` now fails for any rollable power without a palette. A new power needs a recipe, its subtitles,
  an entry in `PowerCue.POWERS` (and `STYLED` if it fights hand to hand), and its hold-to-charge moves in
  `PowerSounds.CHARGES`. Run the generator for that power alone (`py -3 tools/generate-power-audio.py <power>`); since
  December 2026 it rewrites the power cues in `sounds.json` and the subtitle block in `en_us.json` where they already
  are, so the change is only the new keys (before, both moved and the diff was hundreds of lines).
- **No scipy or soundfile? It runs anyway.** `generate-power-audio.py` falls back to `tools/audio_fallback.py`: the
  same Butterworth designs run exactly (each biquad as a block state-space, a matrix product per 512 samples, so
  nothing loops per sample in Python), a matched STFT pair, and ffmpeg (libvorbis) for the Ogg files. Power Absorption's
  palette was made this way (December 2026) on a machine with only numpy and ffmpeg. `py -3 tools/audio_fallback.py`
  checks the filters (-3 dB at every cutoff), the block filter against a sample-by-sample one, and the STFT round trip.

## Reusable patterns from Electrokinesis's sounds

The first Electrokinesis palette (November 2026) was a band-passed saw wave with soft crackle, and the moves layered
vanilla beacons, respawn anchors and lightning pitched up to 2.0 over it: "really low quality and bad". The first
rebuild (December 2026) made arcs of periodic discharge trains at 38 to 300 Hz, each spark with a low-mid body: "less
like a fart, please". The second rebuild is `tools/generate-electro-audio.py` as it stands; `generate-power-audio.py`'s
`electrokinesis()` imports its `cues()`. Its docstring has the models; `--check` measures every file.

- **A periodic pulse train at 30 to 300 Hz with energy at 80 Hz to 1 kHz is a fart.** That is how flatulence is
  synthesised, and it is what the first rebuild was: 18 to 62% of its energy in that band (the old saw: 60 to 87%), a
  charge sweeping 38 to 330 Hz, a release falling 240 to 22 Hz. Electricity puts almost nothing there: the rebuild
  measures 0.6 to 2.7% (strikes 6 to 9%, thunder 18 to 19%, both from a smooth boom, not a pulse).
- **A buzz is bright noise, modulated; it is never a low pulse.** An AC arc's pitch is plasma hiss (above 1.1 kHz, a
  harsh presence near 3.4 kHz) whose intensity pulses at 120 Hz or faster (`sizzle`). A spark is two to six
  breakdowns in a millisecond, formants at 1.7 to 13 kHz, high-passed at 900 Hz (`snap_kernel`); Farnell's 480 and
  720 Hz formants were the fart and are gone. Crackle is clusters of snaps at random times (`crackle`), never in step.
- **Then not a hiss.** Pushed only bright, the cues measured 9 kHz centroids with half their energy above 8 kHz: a
  spray. Real stun guns and coils are harshest at 2 to 6 kHz; the cues now measure 4.5 to 5.8 kHz centroids with 62
  to 76% at 2 to 8 kHz (`CENTROID` in the check).
- **A close strike is a rip over a boom.** `tear` is thousands of sparks a second thinning and dulling over a quarter
  second (head centroid about 5 kHz), the N-wave roll (`lightning`, Ribner and Roy) and Farnell's boom carry the
  weight (28 to 40% under 250 Hz). Without the boom the strikes were thin (2%); with it at 0.7 and no rip they were
  97% sub-bass.
- **Hums are sines, faint.** A transformer with strong upper harmonics pulsed 120 times a second and failed the
  check (`power_up_2`); `transformer` keeps them faint and offset in phase.
- **Measure what the complaint was.** `fartiness` = the 80 Hz to 1 kHz share plus how strongly that band's envelope
  rises again at a 30 to 400 Hz lag (a smooth envelope never rises again, a buzz does). Plain autocorrelation scored
  every smooth low sound as periodic; the jitter in the first rebuild also hid its periodicity, so the band share is
  the main test and periodicity counts only over 5%.
- **Vorbis overshoots on sparks.** A sub-millisecond jump mastered to 0.8 decoded at 1.05; `write_ogg` re-encodes
  until the decoded peak is under 0.95.
- **The power generator re-sorts `sounds.json` and `en_us.json`** when it runs. When no cue is added or renamed,
  restore both files and run only `generate-electro-audio.py`, so the diff is the new keys alone.

## Reusable patterns from the Wither's theme

`tools/generate-wither-music.py` ("The Hungry Cage": three phase loops, stinger, last chord, record) imports Sylar's kit
and orchestra (`generate-sylar-music.py`, guarded `__main__`) and adds bone rattles, chain clanks, a growling staccato
bass and a rising sub. What the player hears is in [wither.md](../wither.md#music-the-hungry-cage).

- **The first score failed on numbers anyone could have measured.** It measured a 137 Hz centroid, 78% of its energy at
  60 to 250 Hz, under 1% above 1 kHz and 25% percussion, and its three phases measured alike: a drone with thumps, which
  the user heard as "so bad". The library's Combat states measure a 310 to 860 Hz centroid, 5 to 10% at 1 to 4 kHz and
  34 to 44% percussion. The rebuild measures 406, 649 and 767 Hz for its three phases with 2 to 8% at 1 to 4 kHz.
  Measure every loop against a reference before wiring it in, and make each phase measurably different.
- **`finish` squashes anything that peaks over 0.78** with a tanh, so a drum-heavy loop normalised on the band above
  150 Hz came out 3 dB louder and flattened. Pick targets that leave every loop unlimited (peak under 0.75), stepping up
  a little per phase; the Wither's land at -21.0, -20.8 and -20.0 dBFS.
- **Hold the last chord for the moment it belongs to.** `WitherMusic` silences the fight when the death scene starts and
  plays the last chord at the detonation, so it rises out of the `DazeView` ringing instead of under the death throes.
- **Rebuilt to the user's own picks** (November 25, 2026): two `Music_06` layers for the fight (183300580, 432375702),
  a third for after it dies (1048779095) and Score 01's Stinger 03; the measurements are in the generator's docstring.
  The score moved from E at 100 bpm to A minor with a Phrygian B-flat at 75 bpm driven in sixteenths (the references'
  key and pulse, still the Wither's half-step hunger), 24 bars (76.8 s), and every loop takes the first layer's shape: a
  hush, an impact at bar 4, a build, full stops on the last beat of bars 15 and 19 (`stops()` gates the dry mix, so the
  reverb rings into the hole) and a rise back round. The second layer (one impact, then a throbbing drone) became the
  section-turn `impact` plus `drone_pulse`. Threefold Hunger measures 440 Hz centroid against the reference's 444, 62%
  against 60% at 60-250 Hz, 21% against 22% percussion; the stinger 541 Hz against 478, 67% against 74% at 250 Hz-1 kHz.
  `WitherMusic`'s bar is now 64 ticks.
- **A new aftermath loop** (`wither_aftermath`) plays from 130 ticks after the detonation (as the last chord fades) for as
  long as the player is in the Ossuary, fading in over five seconds, and gives way if a new fight starts. A sound's own
  `rise` in `WitherMusic.Stem` sets how fast it fades in.
- **A low pulse fools the band-limited levelling.** `finish` measures above 150 Hz; with a sixteenth-note bass under
  everything, the full-band loudness came out about 6 dB above the target and hit the limiter. Set the target from the
  first measured render (the Wither's are now -25.8, -23.9 and -23.4 for -22.3, -21.6 and -21.4 dBFS).
- **Slow low chords read as percussion and onsets** to the median-filter split and the flux counter: equal-tempered
  thirds and fifths beat a few times a second in the low band. The aftermath measures 22% percussion against the
  reference's 11% though it has no drums to speak of; judge it by the spectrogram's blocks, not that number.

## Reusable patterns from the trailer's score

The trailer is scored with real orchestral samples. How to use them is in the trailer skill
([SKILL.md](../../.claude/skills/minecraft-trailer/SKILL.md), "Scoring"), and the composition rules researched for it
are in its [trailer-music.md](../../.claude/skills/minecraft-trailer/references/trailer-music.md).

- **VSCO 2 CE is public domain (CC0)**, unlike the reference library: a sound rendered from it may ship. The library
  itself (about 1 GB in `build/vsco2`) is never committed. `tools/trailer/orchestra.py` is a sampler over it (strings in
  three styles, brass, harp, glock, piano, timpani, bass and tenor drums) that any generator can import for in-game
  music too. Real recorded players beat additive synthesis for anything orchestral.
- **Velocity picks a dynamic layer as well as a gain.** A pianissimo sample is quiet and soft, so parts written under
  about 0.4 vanished after mastering (the prologue and the awakening's pulse measured -40 dB). Check each section's
  RMS after rendering and raise the quiet ones, rather than turning the whole score up.
- **A solo brass sample is not a section.** Play it two or three times, about 11 ms and 6 cents apart, spread a little.
- **The library numbers octaves one lower** for most instruments, and not for all of them, so measure each one's pitch
  and shift (`orchestra.measured`); tremolos are too noisy to measure.

