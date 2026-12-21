"""Sylar's boss bars (client/SylarBossBar), painted the way the Wither's is, from his own idea: he sees how it works.

- sylar_bar.png: the works of a watch laid out as a schematic. A brass movement plate with rack teeth above and below,
  a toothed wheel seated at each end, and over the middle a pocket watch on its plate between two smaller wheels: a
  knurled bezel, a crown, a dark dial, its hands stopped at 6:14 (his Light). Used for the Collection and the frozen
  city.
- sylar_bar_inheritance.png: the same works after he has taken the Living Seal's light in the End. The watch's bezel
  has closed round the Seal's own shape, three orbit rings round a star, and violet cracks run through the brass.

Each has a glow map (_glow.png) the game tints with the phase's colour: the hour marks and the wheels' jewels; in the
Inheritance, the star, the rings and the cracks. The second hand is drawn in code, ticking. The channel is at
x 24..232, y 30..36 like every painted bar (tools/bar_canvas.py).

Uses only the standard library. Run with: python3 tools/generate-sylar-bar.py   (py -3 on Windows)
    --preview <folder>   also writes quick composites of each phase to look at
"""
import math
import random
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from bar_canvas import Canvas, CHANNEL, mix

GUI = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/heroesevolved/textures/gui'

OUT = (34, 22, 8)
DEEP, MID, BRASS, LIGHT, GILT = (110, 82, 32), (168, 128, 52), (201, 162, 74), (232, 200, 120), (255, 231, 168)
RECESS, PLATE_DARK = (12, 9, 6), (46, 32, 12)
DIAL, DIAL_LIT = (24, 19, 22), (48, 40, 44)
RUBY = (196, 38, 60)
SEAL_VOID, SEAL_RING, SEAL_BACK = (12, 6, 24), (232, 224, 255), (104, 84, 168)

# Numbers SylarBossBar shares: the watch's centre (where the second hand turns) and its hands' length.
WATCH = (128, 16)
WATCH_R = 12
DIAL_R = 9.6


def lit(x, y, cx, cy, r):
    """How much a point on a round part faces the light (upper left), 0 to 1."""
    return max(0.0, min(1.0, .5 - .5 * ((x - cx) * .7 + (y - cy) * .7) / max(1, r)))


def wheel(c, glow, cx, cy, rim, teeth, spokes, phase=0.0):
    """A watch wheel: toothed rim, open spokes over the dark plate, a ruby jewel at its hub."""
    tip = rim + 2.4
    for y in range(int(cy - tip) - 1, int(cy + tip) + 2):
        for x in range(int(cx - tip) - 1, int(cx + tip) + 2):
            dx, dy = x - cx, y - cy
            r = math.hypot(dx, dy)
            a = math.atan2(dy, dx) - phase
            tooth = abs(((a / math.tau * teeth) % 1) - .5) < .22
            if r > tip or (r > rim and not tooth):
                continue
            k = lit(x, y, cx, cy, tip)
            if r > rim - 2.2:
                c.put(x, y, mix(DEEP, GILT, k) if r <= rim else mix(MID, LIGHT, k))
            elif r > 2.3:
                spoke = min(abs(((math.atan2(dy, dx) - phase) / math.tau * spokes) % 1 - k2) for k2 in (0, 1)) * math.tau * r / spokes
                c.put(x, y, mix(MID, LIGHT, k) if spoke < .75 else PLATE_DARK)
            else:
                c.put(x, y, mix(DEEP, LIGHT, k))
    c.put(cx, cy, RUBY)
    glow.glow(cx, cy, 255)
    for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
        glow.glow(cx + dx, cy + dy, 90)


def plate(c):
    """The movement plate: a brass bar round the channel, rack teeth above and below."""
    rows = {26: OUT, 27: GILT, 28: LIGHT, 38: MID, 39: DEEP, 40: OUT}
    for x in range(20, 237):
        for y in range(26, 41):
            c.put(x, y, rows.get(y, mix(BRASS, MID, (y - 29) / 8)))
    cx0, cy0, cw, ch = CHANNEL
    c.rect(cx0 - 1, cy0 - 1, cx0 + cw, cy0 + ch, OUT)
    c.rect(cx0, cy0, cx0 + cw - 1, cy0 + ch - 1, RECESS)
    for x0 in range(27, 230, 6):
        if 92 <= x0 <= 162:
            continue
        for (y, xs) in ((25, range(4)), (24, range(4)), (23, range(1, 3))):
            for dx in xs:
                col = LIGHT if dx == 0 else DEEP if dx == 3 else BRASS
                c.put(x0 + dx, y, col)
                c.put(x0 + dx, 66 - y, mix(col, DEEP, .35))


def bezel(c, cx, cy):
    """The watch's case: a knurled bezel and its crown at twelve."""
    for y in range(cy - WATCH_R - 1, cy + WATCH_R + 2):
        for x in range(cx - WATCH_R - 1, cx + WATCH_R + 2):
            r = math.hypot(x - cx, y - cy)
            if DIAL_R < r <= WATCH_R:
                k = lit(x, y, cx, cy, WATCH_R)
                if r > WATCH_R - .9:
                    knurl = int((math.atan2(y - cy, x - cx) + math.pi) / math.tau * 36) % 2
                    c.put(x, y, mix(DEEP, GILT, k) if knurl else mix(OUT, MID, k))
                else:
                    c.put(x, y, mix(MID, GILT, k))
    top = cy - WATCH_R
    for x in range(cx - 1, cx + 2):
        c.put(x, top - 1, MID)
    for x in range(cx - 3, cx + 4):
        for y in (top - 4, top - 3, top - 2):
            c.put(x, y, LIGHT if (x - cx) % 2 == 0 else DEEP)


def watch(c, glow, cx, cy):
    bezel(c, cx, cy)
    for y in range(cy - 10, cy + 11):
        for x in range(cx - 10, cx + 11):
            r = math.hypot(x - cx, y - cy)
            if r <= DIAL_R:
                c.put(x, y, mix(DIAL_LIT, DIAL, lit(x, y, cx, cy, DIAL_R) * -1 + 1))
    # Hour marks, glowing in the phase's colour; the quarters longer.
    for h in range(12):
        a = h / 12 * math.tau
        for r in ((7.6, 6.4) if h % 3 == 0 else (7.6,)):
            x, y = cx + math.sin(a) * r, cy - math.cos(a) * r
            c.put(x, y, GILT)
            glow.glow(x, y, 255)
    # The hands, stopped at 6:14.
    for (angle, length) in (((6 + 14 / 60) / 12 * 360, 4.6), (14 / 60 * 360, 6.8)):
        a = math.radians(angle)
        c.line(cx, cy, cx + math.sin(a) * length, cy - math.cos(a) * length, lambda x, y, t: c.put(x, y, LIGHT if t > .2 else GILT))
    c.put(cx, cy, RUBY)
    glow.glow(cx, cy, 255)


def seal_rings(c, glow, cx, cy):
    """The Seal's three orbit rings turning round his watch: light, so drawn after the outline (no ink edge), their back
    halves hidden behind the case."""
    for front in (False, True):
        for (rx, ry, tilt) in ((19, 5, .42), (19, 5, -.42), (27, 3.5, 0)):
            for (x, y, a) in c.ellipse(cx, cy + 1, rx, ry, tilt):
                if (math.sin(a) > 0) != front or (not front and math.hypot(x - cx, y - cy) <= WATCH_R + .5):
                    continue
                c.put(x, y, SEAL_RING if front else SEAL_BACK)
                glow.glow(x, y, 255 if front else 110)


def seal_in_bezel(c, glow, cx, cy):
    """The Inheritance: the Seal's star shut in his watch case."""
    bezel(c, cx, cy)
    for y in range(cy - 10, cy + 11):
        for x in range(cx - 10, cx + 11):
            r = math.hypot(x - cx, y - cy)
            if r <= DIAL_R:
                c.put(x, y, mix((52, 32, 96), SEAL_VOID, r / DIAL_R))
    for dx in range(-5, 6):
        for dy in range(-7, 8):
            body = abs(dx) / 2 + abs(dy) / 2 <= 1
            ray = (abs(dx) <= (1 if abs(dy) <= 2 else 0) and abs(dy) <= 7) or (abs(dy) <= (1 if abs(dx) <= 1 else 0) and abs(dx) <= 5)
            if (body or ray) and math.hypot(dx, dy) <= DIAL_R - .5:
                d = max(abs(dx) / 5, abs(dy) / 7)
                c.put(cx + dx, cy + dy, (255, 255, 255) if body else mix((246, 240, 255), (184, 166, 240), d))
                glow.glow(cx + dx, cy + dy, 255 if body else 255 - 110 * d)


def cracks(c, glow, seed):
    """Violet light breaking through the brass: short forked cracks across the plate and the wheels."""
    rand = random.Random(seed)
    starts = [(rand.uniform(26, 96), rand.choice((27, 28, 38, 39))) for _ in range(5)] + \
             [(rand.uniform(160, 230), rand.choice((27, 28, 38, 39))) for _ in range(5)] + \
             [(106 + rand.uniform(-4, 4), 18 + rand.uniform(-4, 4)), (150 + rand.uniform(-4, 4), 18 + rand.uniform(-4, 4)),
              (11, 33 + rand.uniform(-5, 5)), (245, 33 + rand.uniform(-5, 5))]

    def walk(x, y, steps, angle):
        for _ in range(steps):
            angle += rand.uniform(-.6, .6)
            x += math.cos(angle)
            y += math.sin(angle) * .6
            ix, iy = int(round(x)), int(round(y))
            px = c.get(ix, iy)
            # Only through brass: never into the channel, the dial or the empty air.
            if not px[3] or (CHANNEL[0] <= ix < CHANNEL[0] + CHANNEL[2] and CHANNEL[1] - 1 <= iy <= CHANNEL[1] + CHANNEL[3]):
                return
            c.put(ix, iy, (120, 96, 210))
            glow.glow(ix, iy, 210)
            if rand.random() < .12:
                walk(x, y, steps // 2, angle + rand.choice((-1, 1)) * .9)
    for (x, y) in starts:
        walk(x, y, rand.randint(5, 11), rand.uniform(0, math.tau))


def bar(inheritance):
    c, glow = Canvas(), Canvas()
    plate(c)
    for (x, phase) in ((11, 0.0), (245, .3)):
        wheel(c, glow, x, 33, 8, 10, 5, phase)
    for (x, phase) in ((106, .2), (150, .5)):
        wheel(c, glow, x, 19, 6.5, 8, 4, phase)
    if inheritance:
        cracks(c, glow, 614)
        seal_in_bezel(c, glow, *WATCH)
    else:
        watch(c, glow, *WATCH)
    c.outline(OUT)
    if inheritance:
        seal_rings(c, glow, *WATCH)
    return c, glow


if __name__ == '__main__':
    made = {}
    for name, inheritance in (('sylar_bar', False), ('sylar_bar_inheritance', True)):
        frame, glow = bar(inheritance)
        frame.save(GUI / f'{name}.png')
        glow.save(GUI / f'{name}_glow.png')
        made[name] = (frame, glow)
    print('wrote textures/gui/sylar_bar.png, sylar_bar_inheritance.png and their glow maps')
    if '--preview' in sys.argv:
        from bar_canvas import preview
        out = Path(sys.argv[sys.argv.index('--preview') + 1])
        for name, colour in (('violet', (185, 166, 255)), ('red', (255, 91, 74)), ('gold', (255, 201, 74)), ('white', (255, 246, 224))):
            preview(*made['sylar_bar'], colour, .62, out / f'sylar-{name}.png')
        for name, colour in (('violet', (167, 138, 242)), ('blue', (127, 176, 255)), ('coral', (255, 143, 135)), ('white', (240, 242, 220))):
            preview(*made['sylar_bar_inheritance'], colour, .62, out / f'inheritance-{name}.png')
