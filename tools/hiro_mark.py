"""The mark on Hiro's sword and in the Haitian's necklace: one shape, drawn from the picture the user gave (December 28, 2026: "same color,
but should look like this, same goes with the Haitian's necklace"). A tall S of one even width whose ends are cut straight up and down,
the upper one to the right; a bar to the right from its upper bend, and two to the left from its lower, the lower of them the shorter.

Lengths are parts of its height: x from its middle, right as it is read; y from its foot, up. Used by generate-hiro-sword.py and
generate-haitian-necklace.py.
"""
# The S, left edge and right, every so far down the picture (in its own pixels, 495 of them tall).
TOP, FOOT, MIDDLE = 26, 521, 184.5
EDGES = ((26, 239, 247), (32, 217, 247), (38, 206, 247), (50, 189, 247), (54, 185.5, 233), (62, 178, 215), (74, 170, 202), (86, 163, 193), (98, 158, 186), (110, 155, 181), (122, 152, 178),
         (134, 149, 175), (146, 148, 174), (158, 147, 173), (182, 147, 173), (194, 148, 174), (206, 149, 175), (218, 151, 177), (230, 153, 179), (242, 156, 183),
         (254, 160, 187), (266, 164, 191), (278, 168, 196), (290, 173, 201), (302, 179, 206), (314, 183.5, 211), (326, 188, 215), (338, 191, 218), (350, 194, 220),
         (362, 196, 222), (374, 198, 224), (386, 199, 224), (398, 199, 225), (410, 198, 224), (422, 197, 223), (434, 195, 221), (446, 192, 218), (458, 187, 215),
         (470, 180, 209), (482, 169, 202), (490, 158, 196.5), (494, 149, 193), (495.5, 144, 191.5), (506, 144, 180), (512, 144, 172), (518, 144, 159), (521, 144, 148))
# Its bars: left, right, top, foot.
BARS = ((160, 232, 183, 209), (122, 200, 309, 335), (147, 210, 349, 376))
TALL = FOOT - TOP
LEFT, RIGHT = (122 - MIDDLE) / TALL, (247 - MIDDLE) / TALL
WIDE = RIGHT - LEFT                          # a quarter of its height


def on(x, y, more=0.0):
    """Whether (x, y) is on it, its strokes {@code more} thicker all round (as a small drawing of it has to be)."""
    px, py, m = MIDDLE + x * TALL, FOOT - y * TALL, more * TALL
    for x0, x1, y0, y1 in BARS:
        if x0 - m <= px <= x1 + m and y0 - m <= py <= y1 + m:
            return True
    if not TOP - m <= py <= FOOT + m:
        return False
    q = max(TOP, min(FOOT, py))
    for (ya, la, ra), (yb, lb, rb) in zip(EDGES, EDGES[1:]):
        if ya <= q <= yb:
            k = (q - ya) / (yb - ya)
            return la + (lb - la) * k - m <= px <= ra + (rb - ra) * k + m
    return False
