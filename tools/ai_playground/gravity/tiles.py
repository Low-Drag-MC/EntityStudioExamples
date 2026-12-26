"""python tiles.py <assets folder>: the tiles of the six sides, four blocks by four of each that go on for ever.

Red is what is painted on the glaze, green what is gilded, and blue how high it stands, with the joints between the tiles.
"""
import math
import os
import sys

import numpy as np
from PIL import Image
from scipy.ndimage import gaussian_filter
from scipy.spatial import Voronoi

import motifs as m
from brush import TAU, Sheet, arc, curve, spiral, turned

SIZE = 1024
BLOCK = SIZE // 4


def waves(s):
    r = BLOCK * 0.5
    for row in range(-6, 22):
        for i in range(5):
            at = ((i + 0.5 * (row % 2)) * BLOCK, row * r * 0.5)
            if (row % 16, i % 4) in ((4, 1), (12, 3)):
                breaker(s, at)
            else:
                m.scallop(s, at, r, 5, 0.16 + 0.12 * ((row * 3 + i * 5) % 4 == 0), 4.5, gold=0.9 if (row % 16 + 2 * (i % 4)) % 8 == 0 else 0)


def breaker(s, at):
    """A wave that breaks, its foam in beads."""
    for dx, dy, size, way in ((0.62, 0.02, 0.40, 1), (-0.62, 0.02, 0.40, -1), (0, -0.16, 0.60, 1)):
        c, r = (at[0] + dx * BLOCK, at[1] + dy * BLOCK), size * BLOCK
        for j in range(9):
            a = -math.pi * (0.06 + 0.88 * j / 8)
            s.shape(arc((c[0] + r * 1.04 * math.cos(a), c[1] + r * 1.04 * math.sin(a)), r * 0.17, 0, TAU, 20)[:-1], 0.0, 0.95, 4)
        s.shape(arc(c, r, 0, TAU, 50)[:-1], 0.34, 0.95, 6)
        for j in range(3):
            s.stroke(spiral(c, r * (0.86 - 0.24 * j), math.pi * 0.5, 1.1 - 0.2 * j, way), 6 - j, 3, 0.95)


def clouds(s):
    rng = np.random.default_rng(3)
    for x, y, size, turn, flip in ((0.95, 0.85, 0.50, 0.0, False), (3.0, 2.85, 0.50, 0.0, False), (2.95, 0.80, 0.36, 0.0, True), (0.95, 2.9, 0.36, 0.0, True),
                                   (2.0, 1.85, 0.30, 0.0, False), (0.02, 1.90, 0.28, 0.0, True), (2.02, 3.85, 0.28, 0.0, True), (4.0, 3.80, 0.30, 0.0, False)):
        angle = math.pi if flip else 0
        m.cloud(s, (x * BLOCK, y * BLOCK), size * BLOCK, angle, 0.30, 5.5, flip)
    for x, y in ((1.95, 0.30), (3.92, 0.35), (0.30, 1.35), (2.45, 1.30), (1.45, 1.55), (3.65, 1.60), (1.95, 2.45), (0.15, 2.45), (2.3, 3.3), (0.35, 3.35), (1.5, 3.55), (3.6, 3.45)):
        m.tendril(s, (x * BLOCK, y * BLOCK), BLOCK * 0.13, rng.uniform(0, TAU), 1 if rng.random() < 0.5 else -1, 5, 1.2, 0.8)
        s.dot(((x + 0.18) * BLOCK, (y - 0.10) * BLOCK), 5, 0.9, 'gold')


def peonies(s):
    vine = curve([(-0.2, 1.2), (0.6, 1.9), (1.4, 1.4), (2.2, 0.9), (2.9, 1.6), (3.8, 1.2), (4.6, 1.9)], 24) * BLOCK
    other = curve([(-0.2, 3.2), (0.7, 2.7), (1.5, 3.3), (2.4, 3.8), (3.2, 3.2), (3.8, 3.2), (4.7, 2.7)], 24) * BLOCK
    s.stroke(vine, 8, 8, 0.9)
    s.stroke(other, 8, 8, 0.9)
    rng = np.random.default_rng(8)
    for x, y, r in ((1.0, 0.95, 0.66), (3.0, 2.95, 0.66)):
        for k in range(9):
            a = TAU * k / 9 + 0.2
            m.leaf(s, ((x + 0.50 * math.cos(a)) * BLOCK, (y + 0.50 * math.sin(a)) * BLOCK), a + rng.uniform(-0.3, 0.3), BLOCK * rng.uniform(0.62, 0.80), 0.5, 0.62, 4.5, 1 if k % 2 else -1)
        m.peony(s, (x * BLOCK, y * BLOCK), r * BLOCK, 0.3 * x, 0.30, 4.8, 0.95)
    for x, y, r in ((3.0, 0.9, 0.40), (1.0, 2.9, 0.40)):
        for k in range(6):
            a = TAU * k / 6 + 0.5
            m.leaf(s, ((x + 0.30 * math.cos(a)) * BLOCK, (y + 0.30 * math.sin(a)) * BLOCK), a, BLOCK * 0.52, 0.5, 0.62, 4, 1 if k % 2 else -1)
        m.peony(s, (x * BLOCK, y * BLOCK), r * BLOCK, x, 0.36, 4.2, 0.95)
    for x, y in ((2.02, 1.9), (0.03, 2.02), (2.0, 0.02), (4.0, 3.96)):
        m.plum(s, (x * BLOCK, y * BLOCK), BLOCK * 0.20, x + y, 0.08, 4)
    for x, y, way in ((1.98, 2.62, 1), (0.02, 0.62, -1), (2.0, 1.12, -1), (3.98, 3.15, 1)):
        m.tendril(s, (x * BLOCK, y * BLOCK), BLOCK * 0.20, 0.5 * way, way, 5)


def scales(s):
    r = BLOCK * 0.5
    for row in range(22, -6, -1):
        for i in range(5):
            at = ((i + 0.5 * (row % 2)) * BLOCK, row * r * 0.5)
            s.shape(arc(at, r, 0, TAU, 48)[:-1], 0.26, 0.95, 5)
            s.stroke(arc(at, r * 0.82, 0, math.pi, 30), 3, None, 0.75)
            for k in range(7):
                a = math.pi * (0.14 + 0.72 * k / 6)
                s.stroke([(at[0] + r * p * math.cos(a), at[1] + r * p * math.sin(a)) for p in (0.42, 0.76)], 5, 1.5, 0.85)
            s.shape(arc(at, r * 0.30, 0, math.pi, 20), 0.6, 0.9, 3, 0.95 if (row % 16 * 3 + i % 4 * 2) % 8 == 0 else 0)


def lattice(s):
    """Cracked ice, and plum blossom fallen on it."""
    rng = np.random.default_rng(21)
    points = np.array([((i + 0.5 + rng.uniform(-0.34, 0.34)) / 7, (j + 0.5 + rng.uniform(-0.34, 0.34)) / 7) for i in range(7) for j in range(7)]) * SIZE
    wide = np.concatenate([points + (i * SIZE, j * SIZE) for i in (-1, 0, 1) for j in (-1, 0, 1)])
    cells = Voronoi(wide)
    for k in range(4 * len(points), 5 * len(points)):
        own = cells.vertices[cells.regions[cells.point_region[k]]]
        middle = own.mean(0)
        inner = middle + (own - middle) * (1 - 13 / np.linalg.norm(own - middle, axis=1).mean())
        s.shape(own, 0.0, 0.95, 11)
        s.shape(inner, 0.10 + 0.22 * rng.random(), 0.75, 3)
    for x, y, r in ((0.9, 1.0, 0.40), (2.9, 2.75, 0.42), (2.75, 0.7, 0.27), (1.05, 3.05, 0.28), (3.65, 1.65, 0.20), (1.9, 1.85, 0.18), (0.15, 2.2, 0.18), (2.0, 3.75, 0.20)):
        m.plum(s, (x * BLOCK, y * BLOCK), r * BLOCK, x * 2 + y, 0.06, 5, 0.95)


def suns(s):
    for x, y, r in ((0, 0, 1.30), (2, 2, 1.30), (4, 0, 1.3), (0, 4, 1.3), (2, 0, 0.62), (0, 2, 0.62), (2, 4, 0.62), (4, 2, 0.62), (4, 4, 1.3)):
        if x > 3.9 or y > 3.9:
            continue
        at, r = (x * BLOCK, y * BLOCK), r * BLOCK
        rays = 16 if r > BLOCK else 12
        for k in range(rays):
            a = TAU * k / rays
            if k % 2:
                shape = [(r * 0.40, -r * 0.055), (r * 0.40, r * 0.055), (r * 0.98, 0)]
                s.shape(turned(shape, a, at), 0.55, 0.95, 4)
            else:
                t = np.linspace(0, 1, 18)
                bend = 0.055 * np.sin(t * TAU * 1.05)
                half = 0.085 * (1 - t) ** 0.8
                side = np.stack([0.42 + 0.58 * t, bend + half], 1), np.stack([0.42 + 0.58 * t, bend - half], 1)
                s.shape(turned(np.concatenate([side[0], side[1][::-1]]) * r, a, at), 0.22, 0.95, 4)
        s.shape(arc(at, r * 0.42, 0, TAU, 60)[:-1], 0.10, 0.95, 6)
        s.shape(arc(at, r * 0.34, 0, TAU, 60)[:-1], 0.30, 0.9, 4, 0.9)
        for k in range(8 if r > BLOCK else 6):
            n = 8 if r > BLOCK else 6
            m.petal(s, at, TAU * k / n, r * 0.31, r * 0.20, 1, 0.2, 0.95, 4, 1, point=0.15)
        s.shape(arc(at, r * 0.09, 0, TAU, 24)[:-1], 0.1, 0.95, 4, 0.95)
    # small stars between them
    for x, y in ((1, 1), (3, 1), (1, 3), (3, 3)):
        at = (x * BLOCK, y * BLOCK)
        for k in range(8):
            r = BLOCK * (0.40 if k % 2 == 0 else 0.24)
            s.shape(turned([(0, -0.20), (0, 0.20), (1, 0)], TAU * k / 8, at, r), 0.4, 0.95, 4)
        s.shape(arc(at, BLOCK * 0.11, 0, TAU, 24)[:-1], 0.05, 0.95, 4, 0.95)


SIDES = {'floor': waves, 'ceiling': clouds, 'north': peonies, 'south': scales, 'west': lattice, 'east': suns}


def joints(seed):
    """Tiles of one block, their edges rounded, none quite as high as the next."""
    y, x = np.mgrid[0:SIZE, 0:SIZE] + 0.5
    edge = np.minimum(np.minimum(x % BLOCK, BLOCK - x % BLOCK), np.minimum(y % BLOCK, BLOCK - y % BLOCK))
    joint = 1 - np.clip((edge - 2.0) / 2.0, 0, 1)
    high = 1 - np.clip(1 - (edge - 2.0) / 9.0, 0, 1) ** 2
    rng = np.random.default_rng(seed)
    lean = np.zeros_like(high)
    for i in range(4):
        for j in range(4):
            a, b, c = rng.uniform(-1, 1, 3)
            part = np.s_[j * BLOCK:(j + 1) * BLOCK, i * BLOCK:(i + 1) * BLOCK]
            lean[part] = 0.03 * a * (x[part] % BLOCK / BLOCK - 0.5) + 0.03 * b * (y[part] % BLOCK / BLOCK - 0.5) + 0.02 * c
    return joint, high + lean


def tile(name, paint, folder, seed):
    # rows that lie over each other are painted past the edge, each once: gone on with, the first would lie over the last
    s = Sheet(SIZE, SIZE, 3, (True, name not in ('floor', 'south')))
    paint(s)
    ink, gold = s.ink(1.0, seed), np.clip(s.layer('gold'), 0, 1)
    ink = ink * (1 - gold * (ink < 0.7))
    joint, high = joints(seed)
    # what is painted stands a little over the glaze, and the glaze runs in waves of its own
    height = 0.18 + 0.55 * high + 0.10 * gaussian_filter(ink, 1.5, mode='wrap') + 0.10 * gaussian_filter(gold, 1.2, mode='wrap') + 0.012 * s.noise(26, seed + 9)
    out = np.stack([ink * (1 - joint), gold * (1 - joint), np.clip(height, 0, 1)], 2)
    os.makedirs(folder, exist_ok=True)
    Image.fromarray((np.clip(out, 0, 1) * 255 + 0.5).astype(np.uint8)).save(f'{folder}/tile_{name}.png', optimize=True)
    print('tile', name, os.path.getsize(f'{folder}/tile_{name}.png') // 1024, 'KB')


if __name__ == '__main__':
    from concurrent.futures import ProcessPoolExecutor
    folder = sys.argv[1] + '/textures/room'
    with ProcessPoolExecutor(6) as pool:
        list(pool.map(tile, SIDES, SIDES.values(), [folder] * 6, range(10, 70, 10)))
