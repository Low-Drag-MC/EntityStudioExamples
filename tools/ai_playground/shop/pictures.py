"""python pictures.py <assets folder>: what the interface is drawn with: paper, coins, stars, drops, the owl's eye and marks of ink."""
import os
import sys

import numpy as np
from PIL import Image

MORE = 4
INK = (0.23, 0.15, 0.09)
rng = np.random.default_rng(5)


class Sheet:
    """A picture painted in layers, each by how far every point is from an edge; its unit is a pixel of the finished one."""

    def __init__(self, w, h):
        self.w, self.h = w, h
        y, x = np.mgrid[0:h * MORE, 0:w * MORE]
        self.x, self.y = (x + 0.5) / MORE, (y + 0.5) / MORE
        self.rgb = np.zeros((h * MORE, w * MORE, 3))
        self.a = np.zeros((h * MORE, w * MORE))

    def lay(self, inside, colour, part=1.0):
        """inside: below 0 is painted."""
        cover = np.clip(0.5 - inside * MORE / 1.5, 0, 1) * part
        colour = np.asarray(colour, float) * np.ones_like(self.rgb)
        out = cover + self.a * (1 - cover)
        with np.errstate(invalid='ignore', divide='ignore'):
            mixed = (colour * cover[..., None] + self.rgb * (self.a * (1 - cover))[..., None]) / out[..., None]
        self.rgb = np.where(out[..., None] > 0, mixed, self.rgb)
        self.a = out

    def keep(self, path):
        a = np.clip(self.a, 0, 1)
        over = np.dstack([self.rgb * a[..., None], a]).reshape(self.h, MORE, self.w, MORE, 4).mean((1, 3))
        rgb = over[..., :3] / np.maximum(over[..., 3:], 1e-6)
        out = np.dstack([np.clip(rgb, 0, 1), over[..., 3]])
        Image.fromarray((out * 255 + 0.5).astype(np.uint8), 'RGBA').save(path)
        print(os.path.basename(path), (self.w, self.h))


def circle(s, x, y, r):
    return np.hypot(s.x - x, s.y - y) - r


def star(s, x, y, r, inner=0.52, points=5):
    a = np.arctan2(s.x - x, -(s.y - y)) / (2 * np.pi) * points
    a = np.abs((a + 0.5) % 1 - 0.5) * 2 * np.pi / points
    d = np.hypot(s.x - x, s.y - y)
    p, q = d * np.cos(a), d * np.sin(a)
    half = np.pi / points
    ix, iy = r * inner * np.cos(half), r * inner * np.sin(half)
    ex, ey = ix - r, iy
    n = np.hypot(ex, ey)
    return -(p - r) * (-ey / n) - q * (ex / n)


def line(s, points, wide):
    """A stroke of a pen: thinner at its ends."""
    out = np.full_like(s.x, 1e9)
    n = len(points) - 1
    for i, ((ax, ay), (bx, by)) in enumerate(zip(points, points[1:])):
        dx, dy = bx - ax, by - ay
        t = np.clip(((s.x - ax) * dx + (s.y - ay) * dy) / (dx * dx + dy * dy), 0, 1)
        along = (i + t) / n
        thick = wide * (0.55 + 0.9 * np.sin(np.pi * np.clip(along * 0.8 + 0.12, 0, 1)))
        out = np.minimum(out, np.hypot(s.x - ax - t * dx, s.y - ay - t * dy) - thick / 2)
    return out


def curve(points, n=24):
    points = np.asarray(points, float)
    out = []
    for i in range(len(points) - 1):
        p0, p1, p2, p3 = (points[np.clip(i + k, 0, len(points) - 1)] for k in (-1, 0, 1, 2))
        for t in np.linspace(0, 1, n, endpoint=False):
            out.append(0.5 * (2 * p1 + (p2 - p0) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t * t + (3 * p1 - p0 - 3 * p2 + p3) * t ** 3))
    return out + [points[-1]]


def noise(w, h, cells):
    grid = rng.random((cells + 2, cells + 2))
    y, x = np.mgrid[0:h, 0:w] / max(w, h) * cells
    i, j = y.astype(int), x.astype(int)
    v, u = y - i, x - j
    u, v = u * u * (3 - 2 * u), v * v * (3 - 2 * v)
    return (grid[i, j] * (1 - u) + grid[i, j + 1] * u) * (1 - v) + (grid[i + 1, j] * (1 - u) + grid[i + 1, j + 1] * u) * v


def edge(n, rough, cells):
    out = np.zeros(n)
    for k in range(4):
        at = np.linspace(0, cells * 2 ** k, n)
        out += np.interp(at, np.arange(cells * 2 ** k + 1), rng.random(cells * 2 ** k + 1) - 0.5) / 2 ** k
    return out * rough


def paper(folder):
    """The shopping list: a head with its pin, a middle that is drawn as long as it must be, and a torn foot."""
    w, head, middle, foot = 432, 84, 64, 56
    whole = Sheet(w, head + middle + foot)
    h = whole.h
    left = 10 + edge(h * MORE, 2.2, 14)[:, None]
    right = w - 10 + edge(h * MORE, 2.2, 14)[:, None]
    # what is stretched must not change along its length
    a, b = head * MORE, (head + middle) * MORE
    left[a:b], right[a:b] = left[a], right[a]
    left[b:b + 40] += (left[a] - left[b]) * np.linspace(1, 0, 40)[:, None]
    right[b:b + 40] += (right[a] - right[b]) * np.linspace(1, 0, 40)[:, None]
    top = 18 + edge(w * MORE, 2.0, 12)[None, :]
    bottom = h - 20 + edge(w * MORE, 13, 13)[None, :]
    inside = np.maximum.reduce([left - whole.x, whole.x - right, top - whole.y, whole.y - bottom])
    # its shadow on the world
    soft = np.clip(1 - (inside + 1) / 9, 0, 1) ** 2 * 0.42
    whole.rgb[:] = 0.05
    whole.a = np.where(inside > -2, soft, 0.42)
    grain = noise(w * MORE, h * MORE, 6) * 0.5 + noise(w * MORE, h * MORE, 40) * 0.3 + noise(w * MORE, h * MORE, 160) * 0.2
    grain[a:b] = grain[a]
    grain[b:b + 60] += (grain[a] - grain[b]) * np.linspace(1, 0, 60)[:, None]
    tone = np.array((0.955, 0.895, 0.765)) * (0.955 + 0.075 * grain[..., None])
    rim = np.clip(1 + inside / 16, 0, 1)[..., None] ** 2
    tone = tone * (1 - rim) + np.array((0.80, 0.66, 0.44)) * rim
    whole.lay(inside, tone)
    # torn fibres
    torn = np.maximum(inside, -(whole.y - bottom + 4.5))
    whole.lay(torn, (0.99, 0.96, 0.88), 0.85)
    # a brass pin
    x, y = w / 2, 22
    whole.lay(circle(whole, x + 2.5, y + 4.5, 12), (0.1, 0.06, 0.03), 0.35)
    whole.lay(circle(whole, x, y, 12), (0.56, 0.36, 0.12))
    shine = np.clip(1.1 - np.hypot(whole.x - x + 3.5, whole.y - y + 4) / 14, 0, 1)[..., None]
    whole.lay(circle(whole, x, y, 10.6), np.array((0.70, 0.46, 0.14)) * (1 - shine) + np.array((1.0, 0.92, 0.62)) * shine)
    whole.keep(f'{folder}/list.png')


def coin(folder):
    s = Sheet(64, 64)
    s.lay(circle(s, 32, 34, 28), (0.42, 0.25, 0.06))
    s.lay(circle(s, 32, 31, 28), (0.62, 0.39, 0.10))
    shine = np.clip(1.15 - np.hypot(s.x - 24, s.y - 21) / 34, 0, 1)[..., None]
    s.lay(circle(s, 32, 31, 26), np.array((0.86, 0.60, 0.17)) * (1 - shine) + np.array((1.0, 0.90, 0.52)) * shine)
    s.lay(np.abs(circle(s, 32, 31, 20.5)) - 0.9, (0.66, 0.42, 0.10))
    # an owl's face in it: two eyes and a beak
    for x in (24.6, 39.4):
        s.lay(circle(s, x, 29, 7.0), (0.64, 0.41, 0.10))
        s.lay(circle(s, x, 29, 4.6), (1.0, 0.90, 0.55))
        s.lay(circle(s, x, 29, 2.3), (0.40, 0.24, 0.06))
    s.lay(np.maximum(np.abs(s.x - 32) * 1.7 + (s.y - 41), 33 - s.y), (0.64, 0.41, 0.10))
    s.keep(f'{folder}/coin.png')


def stars(folder):
    for name, colours in (('star', ((0.50, 0.29, 0.05), (0.93, 0.62, 0.13), (1.0, 0.90, 0.48))),
                          ('star_empty', ((0.62, 0.50, 0.33), (0.83, 0.73, 0.55), (0.87, 0.78, 0.61)))):
        s = Sheet(96, 96)
        d = star(s, 48, 51, 44)
        s.lay(d - 1.5, colours[0])
        up = np.clip((66 - s.y) / 50, 0, 1)[..., None]
        s.lay(d + 4.5, np.array(colours[1]) * (1 - up) + np.array(colours[2]) * up)
        s.keep(f'{folder}/{name}.png')


def drops(folder):
    """A strike is a dip in the trough."""
    for name, colours in (('drop', ((0.10, 0.26, 0.42), (0.18, 0.50, 0.76), (0.62, 0.88, 0.98))),
                          ('drop_empty', ((0.62, 0.50, 0.33), (0.86, 0.77, 0.60), (0.88, 0.80, 0.64)))):
        s = Sheet(64, 64)

        def drop(r, cx=32.0, cy=39.0, tip=6.0):
            t = np.clip((cy - s.y) / (cy - tip), 0, 1)
            wide = r * np.sqrt(np.clip(1 - t, 0, 1)) * (1 - 0.35 * t)
            return np.where(s.y > cy, np.hypot(s.x - cx, s.y - cy) - r, np.maximum((np.abs(s.x - cx) - wide) * 0.8, tip - s.y))

        s.lay(drop(20), colours[0])
        up = np.clip(1.2 - np.hypot(s.x - 26, s.y - 34) / 20, 0, 1)[..., None]
        s.lay(drop(17, tip=11), np.array(colours[1]) * (1 - up) + np.array(colours[2]) * up)
        if name == 'drop':
            s.lay(circle(s, 25.5, 38, 3.6), (1, 1, 1), 0.85)
        s.keep(f'{folder}/{name}.png')


def eyes(folder):
    """The owl's eye over the crosshair: shut, and wider and wider open."""
    n, w, h = 10, 128, 96
    whole = Image.new('RGBA', (n * w, h))
    for i in range(n):
        s = Sheet(w, h)
        x, y = 64, 48
        wide = i / (n - 1)
        up = 4 + 33 * wide ** 0.8
        down = 4 + 25 * wide ** 0.8
        half = 53.0
        bend = np.clip(1 - ((s.x - x) / half) ** 2, 0, 1) ** 0.72
        upper, lower = y - up * bend, y + down * bend
        if i == 0:
            upper = lower = y + 11 * bend
        inside = np.maximum.reduce([upper - s.y, s.y - lower, np.abs(s.x - x) - half])
        s.rgb[:] = 0.02
        s.a = np.clip(1 - (np.maximum.reduce([np.abs((s.x - x) / 62), np.abs((s.y - y) / 46)]) ** 2), 0, 1) * 0.34
        s.lay(inside - 3.6, (0.13, 0.08, 0.05))
        if i:
            glow = np.clip(np.hypot(s.x - x, s.y - y) / 40, 0, 1)[..., None]
            s.lay(inside, np.array((1.0, 0.74, 0.16)) * (1 - glow) + np.array((0.86, 0.36, 0.05)) * glow)
            turn = np.arctan2(s.y - y, s.x - x)
            rays = 0.5 + 0.5 * np.sin(turn * 34 + 3 * np.sin(turn * 5))
            r = np.hypot(s.x - x, s.y - y)
            s.lay(np.maximum(inside, 0.75 - rays + np.abs(r - 26) / 30), (0.74, 0.27, 0.03), 0.4)
            s.lay(np.maximum(inside + 0.5, circle(s, x, y, 19 - 7 * wide)), (0.03, 0.02, 0.02))
            s.lay(np.maximum(inside + 1, circle(s, x - 8, y - 9, 4.4)), (1, 1, 1), 0.95)
        else:
            for k in range(-2, 3):
                a = (x + k * 17, y + 11 * (1 - (k * 17 / half) ** 2) ** 0.72)
                s.lay(line(s, [a, (a[0] + k * 2.4, a[1] + 11)], 3.6), (0.13, 0.08, 0.05))
        path = f'{folder}/eye_{i}.png'
        s.keep(path)
        whole.paste(Image.open(path), (i * w, 0))
        os.remove(path)
    whole.save(f'{folder}/eye.png')


def marks(folder):
    """Marks of a pen on the list: got, and taken."""
    s = Sheet(64, 64)
    s.lay(line(s, curve([(12, 36), (25, 51), (36, 32), (55, 9)]), 7.5), (0.22, 0.45, 0.18))
    s.keep(f'{folder}/tick.png')
    # a mask, for what was not paid
    s = Sheet(64, 64)
    y = s.y + 0.010 * (s.x - 32) ** 2
    band = np.maximum(np.hypot((s.x - 32) / 27, (y - 36) / 13.5) - 1, -1) * 13
    s.lay(band, INK)
    for x in (21, 43):
        s.lay((np.hypot((s.x - x) / 6.6, (y - 36) / 4.6) - 1) * 4.6, (0.96, 0.90, 0.77))
    for k in (-1, 1):
        s.lay(line(s, curve([(32 + k * 26, 27), (32 + k * 30, 23), (32 + k * 29, 15)]), 3.2), INK)
    s.keep(f'{folder}/mask.png')
    # a pouch, for what is left to be spent
    s = Sheet(64, 64)
    bag = np.hypot((s.x - 32) / (15 + 8 * np.clip((s.y - 20) / 26, 0, 1)), (s.y - 39) / 19.5) - 1
    s.lay(bag * 18 - 1.5, (0.24, 0.12, 0.05))
    up = np.clip(1.15 - np.hypot(s.x - 26, s.y - 33) / 28, 0, 1)[..., None]
    s.lay(bag * 18 + 1.8, np.array((0.48, 0.25, 0.10)) * (1 - up) + np.array((0.78, 0.49, 0.24)) * up)
    neck = np.maximum(np.abs(s.x - 32) - 7 - np.abs(s.y - 16) * 0.55, np.abs(s.y - 14.5) - 7.5)
    s.lay(neck - 1.5, (0.24, 0.12, 0.05))
    s.lay(neck + 1.5, (0.66, 0.39, 0.18))
    s.lay(np.maximum(np.abs(s.x - 32) - 11, np.abs(s.y - 21.5) - 2.2), (0.90, 0.66, 0.24))
    s.keep(f'{folder}/purse.png')


def flame(folder):
    s = Sheet(48, 64)
    for r, base, tip, colour in ((15, 44, 3, (0.86, 0.36, 0.06)), (11.5, 46, 13, (1.0, 0.68, 0.18)), (6.5, 49, 27, (1.0, 0.96, 0.76))):
        t = np.clip((base - s.y) / (base - tip), 0, 1)
        wide = r * (1 - t) ** 0.75 * (1 + 0.5 * t)
        sway = 2.5 * np.sin(t * 3)
        d = np.where(s.y > base, np.hypot(s.x - 24, s.y - base) - r, np.maximum((np.abs(s.x - 24 - sway) - wide) * 0.8, tip - s.y))
        s.lay(d, colour)
    s.keep(f'{folder}/flame.png')


def ring(folder):
    """How long a hand has been on something: closed when it is had."""
    n, r = 17, 48
    whole = Image.new('RGBA', (n * r, r))
    for i in range(n):
        s = Sheet(r, r)
        band = np.abs(circle(s, r / 2, r / 2, 17)) - 3.2
        s.lay(band - 1.8, (0.10, 0.06, 0.04), 0.55)
        turn = (np.arctan2(s.x - r / 2, -(s.y - r / 2)) / (2 * np.pi)) % 1
        far = (turn - i / (n - 1)) * 2 * np.pi * 17 if i < n - 1 else np.full_like(turn, -9)
        if i:
            s.lay(np.maximum(band, far), (1.0, 0.80, 0.34))
        path = f'{folder}/ring_{i}.png'
        s.keep(path)
        whole.paste(Image.open(path), (i * r, 0))
        os.remove(path)
    whole.save(f'{folder}/ring.png')


if __name__ == '__main__':
    folder = sys.argv[1] + '/textures/gui'
    os.makedirs(folder, exist_ok=True)
    for make in (paper, coin, stars, drops, eyes, marks, flame, ring):
        make(folder)
