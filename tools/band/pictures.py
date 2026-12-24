"""Pictures painted by how far every point is from an edge: for the effects and for the interface."""
import os

import numpy as np
from PIL import Image

MORE = 4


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
