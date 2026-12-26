"""Does every call ache and come home? For each note the man holds: is it in the chord under it, and does it rub against the tune?

    py -3 -I tools/music/degrees.py                # every song he sings in

He aches on a note outside the chord and comes home a step down, into it (docs/agents/audio.md, "The wail"). A call fails if nothing in it is outside the
chord, if its last note is, or if a note rubs against the tune (a half step, in any octave) for over half a second. A note may begin inside the chord and be
left outside it when the chord moves: that is the best ache there is, as long as the next note takes it home.
"""
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
import players as P  # noqa: E402
import numpy as np  # noqa: E402

NAMES = ["C", "Db", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B"]


def number(note):
    return round(P.midi(note) if isinstance(note, str) else note)


def look(title, calls, harmony, melody):
    """Prints each call and gives how many fail."""
    failed = 0

    def inside(note, t):
        return number(note) % 12 in {number(q) % 12 for q in [c for when, c in harmony if when <= t + .05][-1]}

    for start, line, _, place in calls:
        t, said, ached, home, rubbed = start, [], False, False, 0
        for note, seconds in line:
            times = np.arange(t + .1, t + seconds - .02, .05)
            share = np.mean([inside(note, q) for q in times]) if len(times) else 1
            rub = .05 * sum(any(a <= q < a + s and (number(n) - number(note)) % 12 in (1, 11) for a, n, s in melody) for q in times)
            home = len(times) and inside(note, times[-1]) and share > .6
            if seconds > .4:
                ached |= share < 1
                said.append("%s%d %s%s" % (NAMES[number(note) % 12], number(note) // 12 - 1, "home" if share == 1 else "aches" if share == 0 else "aches %.1f s of %.1f" % (seconds * (1 - share), seconds),
                                           ", rubs %.1f s" % rub if rub > .1 else ""))
            rubbed = max(rubbed, rub)
            t += seconds
        bad = [w for w, q in (("never aches", not ached), ("does not come home", not home), ("rubs against the tune", rubbed > .5)) if q]
        failed += bool(bad)
        print("%s %6.1f %-4s %s%s" % (title, start, place, " | ".join(said), "   <-- " + ", ".join(bad) if bad else ""))
    return failed


def main():
    import how_it_ends as ending
    import the_landing as landing
    import the_name_on_the_sign as sign
    import what_the_sky_let_go as sky
    failed = look("ending ", ending.CALLS, ending.harmony(), ending.melody()) + look("landing", [landing.STRIKE] + landing.CALLS, landing.harmony(), landing.melody())
    failed += look("wake-up", sky.calls(), sky.harmony(), sky.melody())
    failed += look("reunion", sign.CALLS, sign.harmony(), sign.melody())
    print("every call aches and comes home" if not failed else "%d calls to write again" % failed)
    return failed


if __name__ == "__main__":
    sys.exit(1 if main() else 0)
