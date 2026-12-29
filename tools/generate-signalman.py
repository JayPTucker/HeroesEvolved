"""The Signalman (docs/the-nine-fourteen.md): his sheet and the shape it is painted on.

Writes textures/entity/signalman.png and models/signalman.json with the lighthouse keeper's own boxes and paints (tools/generate-keeper.py).
His bones are common code, signal/SignalRig: the server and the drawing have the same arm in the same place. A bone hangs down its own -y,
he looks along +z, and his left is +x; only the hammer goes up from the hand that holds it.

What he is, in the order it is seen: the enamelled arm of a railway signal where his right one was, with its two glasses in their brass, a
lamp chained to his chest behind them, a railwayman's greatcoat gone at the hem, a peaked cap, and an Endborn's hide wherever that ends.
Run: python3 tools/generate-signalman.py [--sheet out.png]
"""
import importlib.util
import math
from pathlib import Path

loaded = importlib.util.spec_from_file_location('keeper', Path(__file__).with_name('generate-keeper.py'))
G = importlib.util.module_from_spec(loaded)
loaded.loader.exec_module(G)
box, hexed, mix, tone = G.box, G.hexed, G.mix, G.tone

G.COAT[:] = [hexed(h) for h in (0x14161b, 0x1c1f26, 0x262a32, 0x343943, 0x4b515c)]
G.OIL[:] = [hexed(h) for h in (0x2a2d33, 0x3a3e46, 0x4e535c, 0x676d77, 0x8a919b)]
G.SALT[:] = hexed(0x6a5f55)                                          # (soot and brick dust, not the sea)
ENAMEL = [hexed(h) for h in (0x5c1610, 0x8c2417, 0xb93a24, 0xd4512f, 0xf08a5e)]
CREAM = [hexed(h) for h in (0x8d7f64, 0xb4a585, 0xd6c8a6, 0xe9dcc0, 0xfbf3dd)]
IRON = [hexed(h) for h in (0x15181c, 0x20242a, 0x2f353c, 0x434a53, 0x667079)]
STEEL = [hexed(h) for h in (0x3a4048, 0x5c646d, 0x7f8892, 0xa5aeb7, 0xd7dde2)]
WOOD = [hexed(h) for h in (0x2c1d12, 0x44301f, 0x5f452d, 0x7c5c3d, 0xa07b54)]
RUST = hexed(0x8a4a26)


def enamel(x, y, w, h, side, k, n, o):
    """Fired paint on iron: it is smooth until something has struck it, and there it has gone to rust with a black rim."""
    ramp = CREAM if (o['cream'][0] <= y < o['cream'][1] if 'cream' in o else o.get('back') == side) else ENAMEL
    if o.get('back') == side and 'cream' in o:
        ramp = IRON if ramp is CREAM else CREAM                       # (seen from behind, it is cream with a black stripe)
    k += .1 if x < 1 or y < 1 else 0
    for cx, cy, r in o.get('chips', ()):
        d = math.hypot(x - cx, (y - cy) * .8) + (n - .5)
        if d < r:
            return mix(RUST, IRON[1], .35 * n)
        if d < r + .9:
            return ramp[0]
    if x in (0, w - 1) and n > .8:
        return mix(RUST, ramp[1], .4)
    # What the rain has done under every bolt.
    return mix(tone(ramp, k + .06), RUST, .3) if (x * 5 + 3) % 11 == 0 and n > .55 else tone(ramp, k + .06)


def metal(ramp, rust):
    def paint(x, y, w, h, side, k, n, o):
        k += .2 if (y if o.get('ring') else x) == 0 else 0
        return mix(RUST, ramp[1], .3 + .4 * n) if n > 1 - rust else tone(ramp, k)
    return paint


def wood(x, y, w, h, side, k, n, o):
    return tone(WOOD, k + (.12 if (x + y // 7) % 2 else -.05) + (.16 if o.get('worn') and h * .1 < y < h * .4 else 0))


def glass(ramp):
    def paint(x, y, w, h, side, k, n, o):
        return tone(ramp, .3 + .5 * (1 - y / max(1, h - 1)) + (.3 if x + y in (w - 2, w - 3) else 0))
    return paint


G.MORE.update(enamel=enamel, iron=metal(IRON, .06), steel=metal(STEEL, .03), wood=wood,
              red=glass([hexed(h) for h in (0x3a0c08, 0x6a140c, 0x9c2415, 0xc83a22, 0xff7a55)]), teal=glass([hexed(h) for h in (0x06302c, 0x0b524a, 0x12776c, 0x1ea394, 0x74ecdc)]),
              lens=glass([hexed(h) for h in (0x7a5a30, 0xa8803f, 0xd8ac5c, 0xffd68a, 0xfff3cc)]))


def ring(bone, x, y, z, r, kind):
    """A round of brass with glass in it, looking ahead."""
    for i in range(8):
        a = i * math.pi / 4
        box(bone, 1.1, r * .84, 2, x + math.cos(a) * r, y + math.sin(a) * r, z, 'brass', r=(0, 0, a))
    for w, h in ((1.8, .9), (.9, 1.8), (1.45, 1.45)):
        box(bone, r * w, r * h, .5, x, y, z, kind)


def build():
    # His greatcoat, from his hips (0) to his collar: a railwayman's, two rows of buttons, a belt with a whistle and a watch on it.
    box('coat', 11.6, 7, 8.2, 0, .6, 0, 'cloth', fold=9, seam=1)
    box('coat', 12, 6.4, 8.4, 0, 6.4, 0, 'cloth', fold=11, seam=1)
    box('coat', 13.4, 6, 9, 0, 11.8, 0, 'cloth', fold=11, seam=1)
    box('coat', 15.6, 5.4, 9.4, 0, 16.6, -.1, 'cloth', fold=8, salt=.2)
    box('coat', 12.6, 1.8, 9.2, 0, 3, 0, 'leather')
    box('coat', 2.6, 2.6, 1, 0, 3, 4.8, 'brass')
    box('coat', 11, 4.6, 2, 0, 20.4, 3, 'cloth', r=(-.34, 0, 0))
    box('coat', 11.6, 6.2, 2, 0, 21, -3.6, 'cloth', r=(.18, 0, 0))
    for side in (-1, 1):
        box('coat', 2, 5.4, 6.4, side * 5.2, 20.6, -.4, 'cloth', r=(0, 0, side * -.16))
        box('coat', 5, 1.2, 6.6, side * 7.4, 19.6, -.2, 'cloth', r=(0, 0, side * -.16))
        box('coat', 4.4, .5, 1, side * 7.4, 20.3, 2.2, 'brass', r=(0, 0, side * -.16))
        for i in range(4):
            box('coat', 1.4, 1.4, .8, side * 2.7, 1 + i * 4.3 + (1.4 if i else 0), 4.6 if i < 2 else 4.8, 'brass')
    # What is left of his right sleeve, and the iron he has bolted where the arm was; the same on his left, for later.
    for side in (-1, 1):
        box('coat', 3.6, 5.6, 6.2, side * 8.4, 15.8, 0, 'cloth', torn=3, r=(0, 0, side * .1))
    box('coat', 3.4, 5, 5.4, -8.8, 17.8, 1.2, 'iron')
    for y in (16.2, 19.4):
        box('coat', 1, 1.1, 1.1, -10.4, y, 2.6, 'steel')
    box('coat', .7, 5, .7, 4.6, .4, 4.6, 'brass', r=(0, 0, .5))
    box('coat', 2.8, 2.8, .8, 3.2, -1.8, 4.7, 'brass')
    box('coat', 1.9, 1.9, .3, 3.2, -1.8, 5.2, 0xf3ead2)
    box('coat', 1.4, 3, 1.4, -4.6, .6, 4.8, 'brass', r=(0, 0, -.12))
    box('tail', 5.4, 16, 1.4, 0, -7.4, 0, 'cloth', torn=6, salt=.5, fold=6)
    box('thigh', 4.2, 14.4, 4.2, 0, -6.6, 0, 'hide')
    box('shin', 3.6, 9, 3.6, 0, -4.4, 0, 'hide')
    box('shin', 4.8, 6.4, 4.8, 0, -11, 0, 'leather')
    box('boot', 4.8, 3, 8, 0, 1.5, .7, 'leather')
    box('boot', 5.2, .9, 8.5, 0, .4, .7, 'iron')
    # His left arm is his own: the coat's sleeve to the elbow, and past the cuff it is hide.
    box('upper', 5.4, 8, 5.4, 0, -3, 0, 'cloth', fold=7)
    box('upper', 4.8, 9.4, 4.8, 0, -11, 0, 'cloth', fold=7, seam=1)
    box('fore', 5.2, 8.6, 5.2, 0, -3.6, 0, 'cloth', fold=7, seam=1)
    box('fore', 6, 2.8, 6, 0, -8, 0, 'cloth', torn=3, salt=.6)
    box('fore', 6.3, .9, 6.3, 0, -6.8, 0, 'brass', ring=1)
    box('fore', 2.8, 8.4, 2.8, 0, -12.8, 0, 'hide')
    box('hand', 4, 4.8, 2.4, 0, -2.1, 0, 'hide')
    box('hand', 1.3, 4.4, 1.3, -2.5, -3, .8, 'hide', r=(-.3, 0, -.5))
    for i, long in enumerate((6, 7.2, 7, 5.6)):
        x = -1.6 + i * 1.07
        box('fingers', .95, long * .6, .95, x, -long * .28, 0, 'hide')
        box('fingers', .8, long * .5, .8, x, -long * .74, .55, 'hide', r=(-.28, 0, 0))
    # His head: one eye that was somebody's, one that never was, and a railwayman's cap.
    box('neck', 3.8, 9, 3.8, 0, 3.6, 0, 'hide')
    box('head', 7.6, 9.4, 8.2, 0, 3.2, .9, 'hide')
    box('head', 6, 4.4, 5.6, 0, -.6, 3, 'hide')
    box('head', 1.4, 2.6, 1.8, 0, 1.4, 5.4, 'hide')
    box('head', 2.6, 1.7, .4, -1.9, 3.2, 5.05, 'eye')
    box('head', 3, .8, .7, -1.9, 4.4, 5.1, 'hide')
    box('head', 3.4, .9, .4, 1.9, 3.2, 5.05, 0xc868ff)
    box('head', 3.8, .5, .4, 0, -.8, 5.8, 0x0b0810)
    box('head', 8.6, 2.2, 9, 0, 7.4, .5, 'cloth')
    box('head', 8.9, .8, 9.3, 0, 6.6, .5, 'red')
    box('head', 10.6, 2.2, 10.6, 0, 9.3, .2, 'cloth', fold=9)
    box('head', 8.4, .9, 8.4, 0, 10.7, 0, 'cloth')
    box('head', 7.4, .8, 4.6, 0, 6.2, 6.3, 'leather', r=(.3, 0, 0))
    box('head', 2.6, 2.4, .7, 0, 8.6, 5.6, 'brass')
    box('head', 1, 1.6, .3, 0, 8.6, 6.1, 'red')
    # Hugh's lamp, chained to his chest: a black box, a brass chimney, and its bull's eye looking ahead.
    box('lamp', 6.4, 7.6, 4.2, 0, 0, -1.4, 'iron')
    box('lamp', 7, 1, 4.8, 0, -3.6, -1.4, 'brass')
    box('lamp', 7, 1, 4.8, 0, 3.6, -1.4, 'brass')
    box('lamp', 4, 2, 3, 0, 5, -1.5, 'brass')
    box('lamp', 2.6, 1.6, 2, 0, 6.6, -1.5, 'iron')
    box('lamp', 3.4, .7, 2.8, 0, 7.7, -1.5, 'brass')
    ring('lamp', 0, 0, .9, 2.5, 'lens')
    for side in (-1, 1):
        box('lamp', .7, 7.4, .7, side * 4.2, 5, -1.6, 'brass', r=(-.25, 0, side * -.72))
        box('lamp', 2.2, .8, .8, side * 3.8, 1.6, -1.6, 'brass')
    # The arm: enamelled iron, red with a cream stripe and a fishtail, bolted through to its root. It hangs down -y like everything else.
    chips = ((1.2, 9, 1.3), (5, 17, 1.6), (2.4, 24, 1))
    box('board', 6.4, 38.4, 1.2, 0, -23.2, 0, 'enamel', cream=(26, 31), back=5, chips=chips)
    for side in (-1, 1):
        box('board', 2.9, 4.6, 1.2, side * 1.75, -44, 0, 'enamel', r=(0, 0, side * -.2))
        box('board', .8, 38.4, 1.7, side * 3.3, -23.2, 0, 'iron')
    box('board', 4.2, 11, 2.4, 0, -4.2, 0, 'iron')
    box('board', 5.4, 5.4, 4, 0, 0, 0, 'brass')
    box('board', 2.4, 2.4, 5.4, 0, 0, 0, 'steel')
    for y in (-8, -12, -20, -36):
        box('board', 1.3, 1.3, 2.2, 0, y, 0, 'steel')
    # The two glasses, on the same pivot as the arm: whichever is before the lamp is what his light says. One for each side of him.
    for bone, side in (('spec_r', 1), ('spec_l', -1)):
        box(bone, 3.4, 3.4, 1.4, 0, 0, 0, 'iron')
        for turn, kind in ((0, 'red'), (-.95, 'teal')):
            x, y = side * 8.3 * math.cos(turn), 8.3 * math.sin(turn)
            box(bone, 5.4, 1.5, 1.1, x * .38, y * .38, 0, 'iron', r=(0, 0, side * turn))
            ring(bone, x, y, 0, 3, kind)
    # The hammer he sounds the wheels with: an arm's length of ash, a small head, one end of it round.
    box('hammer', 1.6, 36, 1.6, 0, 18, 0, 'wood', worn=1)
    box('hammer', 2.1, 1.2, 2.1, 0, 33.6, 0, 'leather')
    box('hammer', 4, 4, 9.4, 0, 36.8, .6, 'steel')
    box('hammer', 3, 3, 3, 0, 36.8, 6, 'steel')
    box('hammer', 2.6, 4.4, 1.8, 0, 36.8, -4.6, 'steel')


if __name__ == '__main__':
    build()
    G.save('signalman')
