"""Puts the recorded music into the mod, in assets/heroesevolved/sounds/music: the ending's (how_it_ends.ogg and what_the_sky_let_go.ogg), or one scene's.

    py -3 -I tools/music/ship.py                     # joins the last mixes of how_it_ends.py and the_landing.py, and what_the_sky_let_go.py's
    py -3 -I tools/music/ship.py --song the_name_on_the_sign    # one piece by itself, from its last mix (and nothing else)
    py -3 -I tools/music/ship.py --heard FILE.wav    # ships this recording of the ending as it is (one the user has listened to and passed)

The ending is one file on the films' clock, up to the silence after the Endborn king's order. The game finds its own place in it
(endgame/EndingScore, client/sound/EndingMusic), so nothing in it may move without EndingScore's marks moving with it.
"""
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import players as P  # noqa: E402,F401  (first: it puts build/audio-tools on the path)
import numpy as np  # noqa: E402
import soundfile as sf  # noqa: E402

import how_it_ends as before  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(HERE))
MADE, OUT = os.path.join(ROOT, "build", "music-preview"), os.path.join(ROOT, "src", "main", "resources", "assets", "heroesevolved", "sounds", "music")
FALLING, LEAD, SILENT = before.FALLING, 1.0, before.late(286.4)                # where the landing goes on, how early it begins, and the king's order is over
QUALITY = .45                                                                  # libsndfile's: 0 is best


def read(name):
    return sf.read(name if os.path.isabs(name) else os.path.join(MADE, name), always_2d=True, dtype="float32")


def write(name, x, rate):
    path = os.path.join(OUT, name)
    with sf.SoundFile(path, "w", rate, 2, format="OGG", subtype="VORBIS", compression_level=QUALITY) as f:
        for i in range(0, len(x), 4096):                                       # in blocks: the encoder overflows its stack given it all at once
            f.write(x[i:i + 4096])
    back, _ = sf.read(path, always_2d=True, dtype="float32")
    assert abs(len(back) - len(x)) < 2048, "the file is not as long as the music"
    n = min(len(back), len(x))
    print(f"{name}: {len(x) / rate:.2f} s, peak {abs(x).max():.2f}, {os.path.getsize(path) / 2 ** 20:.2f} MB, what coding it lost is "
          f"{20 * np.log10(np.sqrt(((back[:n] - x[:n]) ** 2).mean()) / np.sqrt((x ** 2).mean())):.0f} dB under it")


if "--song" in sys.argv:
    song = sys.argv[sys.argv.index("--song") + 1]
    write(song + ".ogg", *read(song + ".wav"))
    sys.exit()
if "--heard" in sys.argv:
    ending, rate = read(os.path.abspath(sys.argv[sys.argv.index("--heard") + 1]))
else:
    first, rate = read("how_it_ends.wav")
    then, _ = read("the_landing.wav")
    at = int(round((FALLING - LEAD) * rate))
    ending = np.zeros((max(len(first), at + len(then)), 2), np.float32)
    ending[:len(first)] += first
    ending[at:at + len(then)] += then
write("how_it_ends.ogg", ending[:int(SILENT * rate)], rate)
write("what_the_sky_let_go.ogg", *read("what_the_sky_let_go.wav"))
