"""A small RGBA canvas for painting boss bars (client/PaintedBossBar) as pixel art, with only the standard library.

A painted bar is two 256 x 48 images: the frame (the boss's own shapes round a channel the game fills with the phase's
colour) and a glow map (white, its alpha the strength) that the game tints with the same colour and draws over the
frame. Every bar keeps its channel at x 24..232, y 30..36, so the bars stack alike.

Used by tools/generate-seal-assets.py and tools/generate-sylar-bar.py. The Wither's bar predates it
(tools/generate-wither-assets.py) and follows the same layout.
"""
import math
import struct
import zlib
from pathlib import Path

W, H = 256, 48
CHANNEL = (24, 30, 209, 7)  # x, y, width, height: filled in code
CLEAR = (0, 0, 0, 0)


def write_png(path, w, h, rows):
    raw = b''.join(b'\x00' + bytes(c for px in row for c in px) for row in rows)

    def chunk(kind, data):
        return struct.pack('>I', len(data)) + kind + data + struct.pack('>I', zlib.crc32(kind + data) & 0xffffffff)
    data = b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', w, h, 8, 6, 0, 0, 0)) \
        + chunk(b'IDAT', zlib.compress(raw, 9)) + chunk(b'IEND', b'')
    path = Path(path)
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(data)


def rgba(c, a=255):
    return c if len(c) == 4 else (c[0], c[1], c[2], a)


def mix(a, b, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(round(a[i] + (b[i] - a[i]) * t)) for i in range(3))


class Canvas:
    def __init__(self, w=W, h=H):
        self.w, self.h = w, h
        self.px = [[CLEAR] * w for _ in range(h)]

    def inside(self, x, y):
        return 0 <= x < self.w and 0 <= y < self.h

    def put(self, x, y, c, a=255):
        x, y = int(round(x)), int(round(y))
        if self.inside(x, y):
            self.px[y][x] = rgba(c, a)

    def glow(self, x, y, a):
        """On a glow map: raise this pixel's strength to at least a."""
        x, y = int(round(x)), int(round(y))
        if self.inside(x, y) and a > self.px[y][x][3]:
            self.px[y][x] = (255, 255, 255, int(a))

    def get(self, x, y):
        return self.px[y][x] if self.inside(x, y) else CLEAR

    def opaque(self, x, y):
        return self.get(x, y)[3] > 0

    def rect(self, x0, y0, x1, y1, c):
        """Fills x0..x1, y0..y1 inclusive."""
        for y in range(y0, y1 + 1):
            for x in range(x0, x1 + 1):
                self.put(x, y, c)

    def line(self, x0, y0, x1, y1, paint):
        """paint(x, y, t) for every pixel of a straight line, t from 0 to 1."""
        steps = max(1, int(math.ceil(max(abs(x1 - x0), abs(y1 - y0)) * 2)))
        seen = set()
        for i in range(steps + 1):
            t = i / steps
            p = (int(round(x0 + (x1 - x0) * t)), int(round(y0 + (y1 - y0) * t)))
            if p not in seen:
                seen.add(p)
                paint(p[0], p[1], t)

    def curve(self, p0, ctrl, p1, n=40):
        """Points along a quadratic curve."""
        out = []
        for i in range(n + 1):
            t = i / n
            out.append(((1 - t) ** 2 * p0[0] + 2 * (1 - t) * t * ctrl[0] + t * t * p1[0],
                        (1 - t) ** 2 * p0[1] + 2 * (1 - t) * t * ctrl[1] + t * t * p1[1]))
        return out

    def polyline(self, points, paint):
        for (a, b) in zip(points, points[1:]):
            self.line(a[0], a[1], b[0], b[1], paint)

    def polygon(self, points, paint):
        """Fills a polygon (even-odd), calling paint(x, y) for each pixel centre inside it."""
        ys = [p[1] for p in points]
        for y in range(max(0, int(math.floor(min(ys)))), min(self.h, int(math.ceil(max(ys))) + 1)):
            yc = y + .0
            xs = []
            for (a, b) in zip(points, points[1:] + points[:1]):
                if (a[1] <= yc < b[1]) or (b[1] <= yc < a[1]):
                    xs.append(a[0] + (yc - a[1]) * (b[0] - a[0]) / (b[1] - a[1]))
            xs.sort()
            for i in range(0, len(xs) - 1, 2):
                for x in range(int(math.ceil(xs[i])), int(math.floor(xs[i + 1])) + 1):
                    if self.inside(x, y):
                        paint(x, y)

    def ellipse(self, cx, cy, rx, ry, tilt, n=360):
        """Points round a tilted ellipse, with each point's angle (its depth is sin(angle): positive is in front)."""
        out = []
        ct, st = math.cos(tilt), math.sin(tilt)
        for i in range(n):
            a = i / n * math.tau
            x, y = math.cos(a) * rx, math.sin(a) * ry
            out.append((cx + x * ct - y * st, cy + x * st + y * ct, a))
        return out

    def outline(self, colour, alpha=255):
        """A 1-pixel outline round everything painted, so the bar reads on any sky."""
        edge = []
        for y in range(self.h):
            for x in range(self.w):
                if not self.opaque(x, y) and any(self.opaque(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
                    edge.append((x, y))
        for (x, y) in edge:
            self.put(x, y, colour, alpha)

    def save(self, path):
        write_png(path, self.w, self.h, self.px)


def preview(frame, glow, colour, progress, path, scale=3, background=(118, 160, 212)):
    """A quick look without the game: the frame on a sky, the channel filled to progress, the glow tinted. Scratch use."""
    cx, cy, cw, ch = CHANNEL
    out = Canvas(frame.w * scale, (frame.h + 12) * scale)
    full = int(round(cw * progress))
    for y in range(frame.h + 12):
        for x in range(frame.w):
            c = background
            fy = y - 12
            if 0 <= fy < frame.h:
                f = frame.get(x, fy)
                c = mix(c, f[:3], f[3] / 255)
                if cx <= x < cx + full and cy <= fy < cy + ch:
                    c = colour
                    if fy < cy + 2: c = mix(colour, (255, 255, 255), .45)
                    if fy >= cy + ch - 2: c = mix(colour, (0, 0, 0), .35)
                g = glow.get(x, fy)
                c = mix(c, colour, g[3] / 255)
            for sy in range(scale):
                for sx in range(scale):
                    out.px[y * scale + sy][x * scale + sx] = rgba(c)
    out.save(path)
