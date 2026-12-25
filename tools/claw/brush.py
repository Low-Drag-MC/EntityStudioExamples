"""Painting on china: closed shapes laid one over another, each hiding what is under it, in washes and in lines.

A sheet's unit is a pixel of the finished picture. It may go on at its left and right, and at its top and bottom.
"""
import math

import numpy as np
from PIL import Image, ImageDraw
from scipy.ndimage import gaussian_filter

TAU = 2 * math.pi


class Sheet:
    def __init__(self, w, h, more=4, wrap=(True, True)):
        self.w, self.h, self.more, self.wrap = w, h, more, wrap
        self.layers = {k: Image.new('L', (w * more, h * more), 0) for k in ('wash', 'line', 'gold')}
        self.pens = {k: ImageDraw.Draw(v) for k, v in self.layers.items()}

    def fill(self, points, ink, layer='wash'):
        points = np.asarray(points, float)
        low, high = points.min(0), points.max(0)
        across = [k for k in (-1, 0, 1) if self.wrap[0] or k == 0]
        down = [k for k in (-1, 0, 1) if self.wrap[1] or k == 0]
        for i in across:
            for j in down:
                dx, dy = i * self.w, j * self.h
                if low[0] + dx > self.w or high[0] + dx < 0 or low[1] + dy > self.h or high[1] + dy < 0:
                    continue
                self.pens[layer].polygon([((x + dx) * self.more, (y + dy) * self.more) for x, y in points], fill=int(round(255 * ink)))

    def shape(self, points, wash=0.3, line=0.9, wide=2.0, gold=0.0):
        """A closed shape before all that was painted: its wash, and its edge."""
        for layer in ('line', 'gold'):
            self.fill(points, 0, layer)
        self.fill(points, wash)
        if gold:
            self.fill(points, gold, 'gold')
        if line:
            self.stroke(list(points) + [points[0]], wide, wide, line)

    def stroke(self, points, begins, ends=None, ink=0.9, layer='line', belly=0.0):
        """A line drawn with the brush: from one breadth to another, and `belly` more in its middle."""
        points = np.asarray(points, float)
        ends = begins if ends is None else ends
        n = len(points)
        along = np.linspace(0, 1, n)
        wide = begins + (ends - begins) * along + belly * np.sin(np.pi * along)
        way = np.gradient(points, axis=0)
        long = np.maximum(np.hypot(way[:, 0], way[:, 1]), 1e-9)
        side = np.stack([-way[:, 1], way[:, 0]], 1) / long[:, None] * wide[:, None] / 2
        for i in range(n - 1):
            self.fill([points[i] + side[i], points[i + 1] + side[i + 1], points[i + 1] - side[i + 1], points[i] - side[i]], ink, layer)
            if wide[i] > 1.2 / self.more:
                self.dot(points[i], wide[i] / 2, ink, layer)
        self.dot(points[-1], wide[-1] / 2, ink, layer)

    def dot(self, at, r, ink=0.9, layer='line'):
        n = 8 if r < 3 else 16 if r < 10 else 40
        self.fill([(at[0] + r * math.cos(TAU * i / n), at[1] + r * math.sin(TAU * i / n)) for i in range(n)], ink, layer)

    def layer(self, name):
        a = np.asarray(self.layers[name], np.float32) / 255
        return a.reshape(self.h, self.more, self.w, self.more).mean((1, 3))

    def noise(self, size, seed):
        x = np.random.default_rng(seed).standard_normal((self.h, self.w))
        x = gaussian_filter(x, size, mode=['wrap' if self.wrap[1] else 'reflect', 'wrap' if self.wrap[0] else 'reflect'])
        return x / x.std()

    def ink(self, unit=1.0, seed=1):
        """How much blue there is: washes run darker at their edges and in spots, as cobalt does under a glaze."""
        mode = ['wrap' if self.wrap[1] else 'nearest', 'wrap' if self.wrap[0] else 'nearest']
        wash, line = self.layer('wash'), self.layer('line')
        inside = np.clip(gaussian_filter(wash, 5 * unit, mode=mode) / np.maximum(wash, 1e-3), 0, 1)
        pooled = wash * (0.72 + 0.75 * (1 - inside) + 0.13 * self.noise(14 * unit, seed) + 0.05 * self.noise(3 * unit, seed + 1))
        line = line * (0.92 + 0.10 * self.noise(9 * unit, seed + 2))
        return np.clip(gaussian_filter(np.maximum(pooled * (wash > 0.004), line), 0.45 * unit, mode=mode), 0, 1)


# ---- lines

def turned(points, angle, at=(0, 0), size=1.0, flip=False):
    points = np.asarray(points, float) * size
    if flip:
        points = points * (1, -1)
    c, s = math.cos(angle), math.sin(angle)
    return np.stack([points[:, 0] * c - points[:, 1] * s + at[0], points[:, 0] * s + points[:, 1] * c + at[1]], 1)


def curve(points, n=14, closed=False):
    """Through all the points, smoothly."""
    p = np.asarray(points, float)
    count = len(p)
    out = []
    for i in range(count if closed else count - 1):
        a, b, c, d = (p[(i + k) % count] if closed else p[min(max(i + k, 0), count - 1)] for k in (-1, 0, 1, 2))
        t = np.linspace(0, 1, n, endpoint=False)[:, None]
        out.append(0.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t ** 3))
    if not closed:
        out.append(p[-1:])
    return np.concatenate(out)


def spiral(at, r, start, turns, way=1, n=60, tight=0.10):
    """From its outside in."""
    t = np.linspace(0, 1, n)
    reach = r * ((1 - t) ** 0.85 * (1 - tight) + tight)
    a = start + way * TAU * turns * t
    return np.stack([at[0] + reach * np.cos(a), at[1] + reach * np.sin(a)], 1)


def arc(at, r, a0, a1, n=40):
    a = np.linspace(a0, a1, n)
    return np.stack([at[0] + r * np.cos(a), at[1] + r * np.sin(a)], 1)
