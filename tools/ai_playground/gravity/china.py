"""python china.py <folder>: what is painted round each piece of china, from its mouth down to its foot, as sheets to be wrapped round it.

<name>.png is the glaze with its blue, <name>_gold.png where it is gilded.
"""
import math
import os
import sys

import numpy as np
from PIL import Image

import motifs as m
from brush import TAU, Sheet, arc

WHITE = np.array([0.930, 0.945, 0.955])
PALE = np.array([0.235, 0.395, 0.790])
DEEP = np.array([0.018, 0.045, 0.270])


def vase(s):
    """A plum vase, shoulders to foot."""
    w, h = s.w, s.h
    m.gilt(s, 0.012 * h, 0.030 * h)
    m.fret(s, 0.040 * h, 0.100 * h, 34, 4)
    m.bands(s, 0.032 * h, (0, 5, 0.9))
    m.bands(s, 0.112 * h, (0, 5, 0.9), (9, 2, 0.7))
    collar(s, 0.118 * h, 0.300 * h, 8, 4)
    m.scroll(s, 0.300 * h, 0.735 * h, 6, 5, 'peony', 0.30)
    m.bands(s, 0.742 * h, (0, 6, 0.9), (10, 2, 0.7))
    m.panels(s, 0.756 * h, 0.850 * h, 18, 3.5)
    m.bands(s, 0.855 * h, (0, 4, 0.9))
    m.leaves(s, 0.860 * h, 0.985 * h, 20, 3.5)
    m.gilt(s, 0.992 * h, 0.02 * h)


def collar(s, y0, y1, count, pen):
    """Cloud collars that hang down over the shoulders, a flower in each."""
    wide, high = s.w / count, y1 - y0
    for i in range(count):
        x = (i + 0.5) * wide
        edge = [(-0.5, 0), (-0.42, 0.10), (-0.47, 0.34), (-0.34, 0.50), (-0.20, 0.44), (-0.24, 0.62), (-0.16, 0.82), (0, 1.0)]
        edge = edge + [(-a, b) for a, b in reversed(edge[:-1])]
        from brush import curve
        shape = curve(edge, 6)
        for grow, wash, line in ((1.0, 0.62, 0.95), (0.80, 0.0, 0.9)):
            s.shape([(x + a * wide * (grow if grow < 1 else 0.98), y0 + b * high * (grow if grow < 1 else 0.98)) for a, b in shape], wash, line, pen * grow)
        m.lotus(s, (x, y0 + 0.56 * high), 0.32 * high, -math.pi / 2, 0.34, pen * 0.8)
        for side in (1, -1):
            m.tendril(s, (x + side * 0.24 * wide, y0 + 0.24 * high), 0.13 * high, 0.4, side, pen)


def dome(s):
    """The bowl that is a head: from its knob down to its rim."""
    w, h = s.w, s.h
    m.gilt(s, 0.05 * h, 0.12 * h)
    m.leaves(s, 0.10 * h, 0.30 * h, 14, 3.2, False)
    m.bands(s, 0.31 * h, (0, 4, 0.9), (8, 2, 0.7))
    m.scroll(s, 0.33 * h, 0.80 * h, 8, 3.6, 'lotus', 0.32)
    m.bands(s, 0.81 * h, (0, 4, 0.9))
    m.fret(s, 0.83 * h, 0.94 * h, 40, 3)
    m.gilt(s, 0.98 * h, 0.05 * h)


def limb(s):
    """A slender vase, for a shin or a forearm."""
    w, h = s.w, s.h
    m.gilt(s, 0.02 * h, 0.05 * h)
    m.panels(s, 0.06 * h, 0.20 * h, 7, 3.2, False)
    m.bands(s, 0.21 * h, (0, 4, 0.9))
    for i in range(2):
        x = (i + 0.5) * w / 2
        for side in (1, -1):
            m.leaf(s, (x + side * 0.05 * w, 0.50 * h), (0.35 if side > 0 else math.pi - 0.35), 0.17 * w, 0.6, 0.6, 2.6, side)
            m.leaf(s, (x + side * 0.05 * w, 0.44 * h), (-0.5 if side > 0 else math.pi + 0.5), 0.17 * w, 0.6, 0.6, 2.6, -side)
        m.peony(s, (x, 0.47 * h), 0.13 * w, 0.4 * i, 0.32, 3)
        m.tendril(s, (x + 0.25 * w, 0.33 * h), 0.05 * w, 0.0, 1, 3)
        m.tendril(s, (x + 0.25 * w, 0.62 * h), 0.05 * w, math.pi, -1, 3)
    m.bands(s, 0.72 * h, (0, 4, 0.9), (7, 2, 0.7))
    m.leaves(s, 0.74 * h, 0.96 * h, 9, 3)
    m.gilt(s, 0.98 * h, 0.05 * h)


def cup(s):
    w, h = s.w, s.h
    m.gilt(s, 0.03 * h, 0.08 * h)
    m.bands(s, 0.12 * h, (0, 5, 0.9))
    for i in range(6):
        m.leaf(s, (i * w / 6, 0.70 * h), -1.2, 0.22 * h, 0.5, 0.6, 2.6)
        m.leaf(s, (i * w / 6, 0.22 * h), 2.0, 0.22 * h, 0.5, 0.6, 2.6)
        m.plum(s, ((i + 0.5) * w / 6, 0.45 * h), 0.19 * h, 0.7 * i, 0.12, 3.5)
    m.bands(s, 0.78 * h, (0, 5, 0.9), (9, 2, 0.7))
    m.panels(s, 0.82 * h, 0.98 * h, 14, 3)


def pot(s):
    """The belly of a teapot."""
    w, h = s.w, s.h
    m.gilt(s, 0.012 * h, 0.03 * h)
    m.fret(s, 0.045 * h, 0.115 * h, 30, 4)
    m.bands(s, 0.127 * h, (0, 5, 0.9), (9, 2, 0.7))
    m.panels(s, 0.140 * h, 0.250 * h, 22, 3.4, False)
    m.scroll(s, 0.270 * h, 0.800 * h, 6, 5, 'peony', 0.32)
    m.bands(s, 0.810 * h, (0, 5, 0.9), (9, 2, 0.7))
    m.leaves(s, 0.825 * h, 0.980 * h, 18, 3.4)
    m.gilt(s, 0.990 * h, 0.02 * h)


def pipe(s):
    """A spout or a handle: clouds along it."""
    w, h = s.w, s.h
    m.gilt(s, 0.02 * h, 0.05 * h)
    m.fret(s, 0.07 * h, 0.15 * h, 10, 4)
    m.bands(s, 0.17 * h, (0, 5, 0.9))
    for i, (x, y) in enumerate(((0.25, 0.30), (0.75, 0.42), (0.25, 0.54), (0.75, 0.66))):
        m.cloud(s, (x * w, y * h), 0.10 * w, 0, 0.32, 4, i % 2 == 1)
    m.bands(s, 0.76 * h, (0, 5, 0.9))
    m.leaves(s, 0.78 * h, 0.98 * h, 8, 3.5)


def plate(s):
    """A plate, from its middle out to its rim."""
    w, h = s.w, s.h
    m.leaves(s, 0.02 * h, 0.20 * h, 8, 4)
    m.bands(s, 0.215 * h, (0, 4, 0.9), (8, 2, 0.7))
    m.scroll(s, 0.235 * h, 0.640 * h, 6, 4, 'peony', 0.32)
    m.bands(s, 0.650 * h, (0, 5, 0.9), (9, 2, 0.7))
    m.fret(s, 0.680 * h, 0.760 * h, 40, 3.4)
    m.panels(s, 0.780 * h, 0.930 * h, 30, 3.4)
    m.gilt(s, 0.975 * h, 0.06 * h)


def urn(s):
    """The great one: waves at its foot, clouds over them, peonies as large as doors."""
    w, h = s.w, s.h
    m.gilt(s, 0.008 * h, 0.02 * h)
    m.fret(s, 0.022 * h, 0.062 * h, 44, 5)
    m.bands(s, 0.068 * h, (0, 6, 0.9), (11, 2.5, 0.7))
    collar(s, 0.075 * h, 0.235 * h, 10, 5)
    for i in range(10):
        m.cloud(s, ((i + 0.0) * w / 10, (0.250 + 0.012 * (i % 3)) * h), 0.026 * h, 0, 0.30, 3.6, i % 2 == 1)
    m.scroll(s, 0.275 * h, 0.700 * h, 6, 6, 'peony', 0.30)
    r = w / 28
    for row in range(9):
        for i in range(15):
            m.scallop(s, ((i + 0.5 * (row % 2)) * 2 * r, 0.745 * h + row * 0.42 * r), r, 5, 0.18 + 0.14 * ((row + 2 * i) % 5 == 0), 3.6, gold=0.9 if (row * 2 + i) % 7 == 0 else 0)
    m.bands(s, 0.850 * h, (0, 6, 0.9))
    s.fill([(-2, 0.850 * h), (w + 2, 0.850 * h), (w + 2, h), (-2, h)], 0, 'wash')
    s.fill([(-2, 0.853 * h), (w + 2, 0.853 * h), (w + 2, h), (-2, h)], 0, 'line')
    s.fill([(-2, 0.853 * h), (w + 2, 0.853 * h), (w + 2, h), (-2, h)], 0, 'gold')
    m.panels(s, 0.862 * h, 0.920 * h, 26, 4)
    m.leaves(s, 0.925 * h, 0.990 * h, 28, 4)
    m.gilt(s, 0.995 * h, 0.01 * h)


SHEETS = {'vase': (vase, 2048, 1024), 'dome': (dome, 1536, 512), 'limb': (limb, 512, 640), 'cup': (cup, 768, 320), 'pot': (pot, 2048, 900),
          'pipe': (pipe, 420, 900), 'plate': (plate, 1536, 420), 'urn': (urn, 3072, 2200)}


def paint(name, folder):
    draw, w, h = SHEETS[name]
    s = Sheet(w, h, 3, (True, False))
    draw(s)
    seed = sum(map(ord, name))
    ink, gold = s.ink(1.0, seed), np.clip(s.layer('gold'), 0, 1)[..., None]
    pale, deep = np.clip(ink * 2, 0, 1)[..., None], np.clip(ink * 2 - 1, 0, 1)[..., None]
    c = WHITE * (1 + 0.012 * s.noise(60, seed + 5)[..., None])
    c = c * (1 - pale) + PALE * pale
    c = c * (1 - deep) + DEEP * deep
    line = np.clip(ink * 3 - 2, 0, 1)[..., None]
    gold = gold * (1 - 0.8 * line)
    c = c * (1 - gold) + np.array([0.90, 0.64, 0.24]) * gold
    Image.fromarray((np.clip(c, 0, 1) * 255 + 0.5).astype(np.uint8)).save(f'{folder}/{name}.png')
    Image.fromarray((gold[..., 0] * 255 + 0.5).astype(np.uint8)).save(f'{folder}/{name}_gold.png')
    print('painted', name)


def paint_all(folder, names=SHEETS):
    from concurrent.futures import ProcessPoolExecutor
    os.makedirs(folder, exist_ok=True)
    with ProcessPoolExecutor(7) as pool:
        list(pool.map(paint, names, [folder] * len(names)))


if __name__ == '__main__':
    paint_all(sys.argv[1], sys.argv[2:] or list(SHEETS))
