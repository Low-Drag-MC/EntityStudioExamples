"""The pictures of the weapons' interface: the skills' icons and the darkened edges of the bow's perfect dodge.

    python tools/cinderfall/build_gui.py

Drawn from distances, so they come out the same every time; written into textures/gui of the example's assets.
"""

import os

import numpy as np
from PIL import Image

OUT = os.path.join(os.path.dirname(__file__), '..', '..', 'src', 'main', 'resources', 'assets',
                   'es_examples_cinderfall', 'textures', 'gui')
SIZE = 64
FINE = 4

COLD = np.array([0.62, 0.78, 1.0])
WHITE = np.array([0.95, 0.98, 1.0])
DEEP = np.array([0.07, 0.10, 0.26])

CRIMSON = np.array([1.0, 0.07, 0.13])
HOT = np.array([1.0, 0.93, 0.86])
DRIED = np.array([0.30, 0.03, 0.06])
INK = np.array([0.015, 0.008, 0.02])


def grid(size):
    at = (np.arange(size * FINE) + .5) / (size * FINE)
    return np.meshgrid(at, at)


def polyline(x, y, points):
    """The distance to a line through points, and how far along it the nearest place is, 0 to 1."""
    best, along = np.full_like(x, 9.0), np.zeros_like(x)
    lengths = [np.hypot(b[0] - a[0], b[1] - a[1]) for a, b in zip(points, points[1:])]
    done, whole = 0.0, sum(lengths)
    for (a, b), length in zip(zip(points, points[1:]), lengths):
        t = np.clip(((x - a[0]) * (b[0] - a[0]) + (y - a[1]) * (b[1] - a[1])) / (length * length), 0, 1)
        d = np.hypot(x - a[0] - t * (b[0] - a[0]), y - a[1] - t * (b[1] - a[1]))
        near = d < best
        best = np.where(near, d, best)
        along = np.where(near, (done + t * length) / whole, along)
        done += length
    return best, along


def curve(a, b, c, d, steps=28):
    points = []
    for i in range(steps + 1):
        u, v = i / steps, 1 - i / steps
        points.append(tuple(v ** 3 * p + 3 * v * v * u * q + 3 * v * u * u * r + u ** 3 * s
                            for p, q, r, s in zip(a, b, c, d)))
    return points


class Picture:
    def __init__(self, ground=DEEP):
        self.x, self.y = grid(SIZE)
        glow = np.exp(-((self.x - .5) ** 2 + (self.y - .5) ** 2) * 6)
        self.rgb = ground[None, None] * (.35 + 1.2 * glow[..., None])

    def light(self, amount, colour):
        amount = np.clip(amount, 0, 1)[..., None]
        self.rgb = self.rgb * (1 - amount) + colour * amount

    def streak(self, points, width, head=None):
        """A trail that widens and brightens towards its end, and an arrow's head on it."""
        d, t = polyline(self.x, self.y, points)
        self.light(np.exp(-(d / (width * 3)) ** 2) * t * .55, COLD)
        self.light(np.clip((width * (.25 + .75 * t) - d) / .006, 0, 1) * (.15 + .85 * t), WHITE)
        if head:
            (ax, ay), (bx, by) = points[-3], points[-1]
            length = np.hypot(bx - ax, by - ay)
            fx, fy = (bx - ax) / length, (by - ay) / length
            ahead = (self.x - bx) * fx + (self.y - by) * fy + head * .55
            aside = np.abs(-(self.x - bx) * fy + (self.y - by) * fx)
            # a kite: its widest a third from the back
            wide = np.where(ahead < 0, head * .34 * (1 + ahead / (head * .45)), head * .34 * (1 - ahead / head))
            self.light(np.clip((wide - aside) / .006, 0, 1), WHITE)

    def star(self, cx, cy, size):
        dx, dy = np.abs(self.x - cx) / size, np.abs(self.y - cy) / size
        self.light(np.clip(1.15 - (np.sqrt(dx) + np.sqrt(dy)), 0, 1) * 1.6, WHITE)

    def save(self, name):
        rgb = self.rgb.reshape(SIZE, FINE, SIZE, FINE, 3).mean(axis=(1, 3))
        image = np.dstack([rgb, np.ones((SIZE, SIZE))])
        write(name, image)


def write(name, image):
    os.makedirs(OUT, exist_ok=True)
    path = os.path.join(OUT, name)
    Image.fromarray((np.clip(image, 0, 1) * 255 + .5).astype(np.uint8), 'RGBA').save(path, optimize=True)
    print(os.path.normpath(path), os.path.getsize(path), 'bytes')


def hunt():
    """Arrows parted round either side that come together on one star."""
    p = Picture()
    fork, end = (.14, .86), (.76, .24)
    for a, b in (((.02, .30), (.40, .02)), ((.16, .48), (.44, .22)), ((.52, .84), (.78, .56)), ((.70, .98), (.98, .60))):
        p.streak(curve(fork, a, b, end)[:-3], .020, .15)
    p.star(end[0], end[1], .24)
    p.save('xingqi_hunt.png')


def rain():
    """Arrows straight down into a circle on the ground."""
    p = Picture()
    ring = np.abs(np.hypot((p.x - .5) / .40, (p.y - .78) / .15) - 1)
    p.light(np.exp(-(ring / .22) ** 2) * .5, COLD)
    p.light(np.clip((.07 - ring) / .05, 0, 1) * .9, WHITE)
    for x, top, tip in ((.24, .10, .56), (.76, .04, .50)):
        p.streak([(x + .05 * (1 - i / 12), top + (tip - top) * i / 12) for i in range(13)], .017, .15)
    p.streak([(.5, .02 + .72 * i / 12) for i in range(13)], .030, .24)
    p.star(.5, .78, .20)
    p.save('xingqi_rain.png')


def eclipse():
    """A black disc with fire round it, two cuts across."""
    p = Picture(DRIED)
    dx, dy = p.x - .5, p.y - .5
    r, a = np.hypot(dx, dy), np.arctan2(dy, dx)
    rays = .5 + .5 * np.sin(a * 9 + 1.3) * np.sin(a * 5 - .6)
    p.light(np.exp(-np.clip(r - .25, 0, 1) / (.035 + .10 * rays)) * 1.05, CRIMSON)
    p.light(np.clip((.25 - r) / .008, 0, 1), INK)
    p.light(np.exp(-(np.abs(r - .25) / .020) ** 2), HOT)
    for sign in (1, -1):
        cut = [(.5 + sign * (t - .5) * .92, .5 + (t - .5) * .74 + .07 * (1 - (2 * t - 1) ** 2) - .035)
               for t in np.linspace(0, 1, 25)]
        d, t = polyline(p.x, p.y, cut)
        wide = .030 * (1 - (2 * t - 1) ** 2 * .96)
        p.light(np.exp(-(d / (wide * 1.9 + .002)) ** 2) * .85, CRIMSON)
        p.light(np.clip((wide - d) / .006, 0, 1), HOT)
    p.save('zuijin_eclipse.png')


def edges():
    """Nothing in the middle, dark blue towards the corners; no more than the shape, so it may be small."""
    size = 128
    at = (np.arange(size) + .5) / size * 2 - 1
    x, y = np.meshgrid(at, at)
    r = np.sqrt((x * x + y * y) / 2)
    alpha = np.clip((r - .42) / .58, 0, 1) ** 1.6
    rim = np.clip((r - .55) / .45, 0, 1)[..., None]
    rgb = np.array([.16, .26, .62]) * (1 - rim) + np.array([.02, .03, .12]) * rim
    write('xingqi_edges.png', np.dstack([rgb, alpha * .9]))


if __name__ == '__main__':
    hunt()
    rain()
    eclipse()
    edges()
