"""The valley: a meadow in a ring of hills, with its gate, standing stones, springs, moss and trees.

    blender -b --factory-startup --python tools/ai_playground/colossus/valley.py -- [blend FILE]

Writes es/sources/valley.glb. What one walks into is where the game's own list has it (Ground.java, ValleyLook.LAMPS);
the numbers below are the same ones. Axes as everywhere here: up +Y, the giant sleeps with its head at -Z, the gate is at +Z.
"""
import math
import os
import sys

import bpy
import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import glb
import model
from growth import FERN, FLOWERS, GRASS, IVY, LAYERS, REED, Growth
from skin import Skin
from stone import Rock, axis_turn, box, both, egg, either, mesh, noise, rough, shade, slope
from stones import fewer, mossy

OUT = os.path.abspath(os.path.join(model.ASSETS, 'es', 'sources', 'valley.glb'))
FLAT = 40.0
OUTER = 63.0
# x, z, half as wide, half as deep, high
STONES = ((0, 31, 1.4, 0.8, 5.5), (21, 22, 0.9, 1.5, 6.0), (31, -2, 0.8, 1.6, 5.0), (20, -24, 1.5, 0.9, 6.5),
          (-3, -32, 1.6, 0.8, 5.0), (-24, -20, 0.9, 1.5, 6.0), (-31, 4, 0.8, 1.4, 5.5), (-20, 25, 1.5, 0.9, 5.0))
# x, z, how wide
SPRINGS = ((14, 12, 4.5), (-15, -10, 4.5))
CUSHIONS = ((-13, 14, 4.0), (13, -15, 4.0))
LAMPS = ((3.4, 40.5), (-3.4, 40.5), (27.5, 28), (-27.5, 28), (38.5, -8), (-38.5, -8), (17, -35), (-17, -35))
PATH = np.array(((0, 64), (0, 44), (0, 38.5), (3.6, 34.5), (3.9, 30), (2.0, 24), (0, 17), (0, 8)), float)
WATER = 0.27
# over the level's own ground, which would come through it
OVER = 0.06
# what stands on the ground and darkens it: x, z, how far, how much
DARK = []
MATERIALS = ('ground', 'stone', 'wood', 'moss', 'leaf', 'sprouts', 'cedar', 'bloom', 'red', 'rope', 'paper', 'glow')
rng = np.random.default_rng(77)


def smooth(x):
    x = np.clip(x, 0, 1)
    return x * x * (3 - 2 * x)


def flat(x, z):
    return np.stack([x, np.zeros_like(x), z], -1)


def to_path(x, z):
    """How far it is to the middle of the path."""
    best = np.full(np.shape(x), 1e9)
    for a, b in zip(PATH[:-1], PATH[1:]):
        ab = b - a
        t = np.clip(((x - a[0]) * ab[0] + (z - a[1]) * ab[1]) / (ab @ ab), 0, 1)
        best = np.minimum(best, np.hypot(x - a[0] - t * ab[0], z - a[1] - t * ab[1]))
    return best


def height(x, z):
    x, z = np.asarray(x, float), np.asarray(z, float)
    p = flat(x, z)
    r = np.hypot(x, z)
    ring = smooth((r - FLAT - 0.6) / 9.0) * smooth((OUTER - 1.5 - r) / 11.5)
    way = np.where(z > 0, np.abs(x), 99.0)
    ring = ring * smooth((way - 3.6) / 6.5)
    high = ring * (6.4 + 3.2 * noise(p, 17, 3) + 1.3 * noise(p, 7, 4) + 0.35 * noise(p, 2.2, 5))
    high = OVER + high - 0.35 * smooth((r - OUTER + 3) / 3)
    for sx, sz, wide in SPRINGS:
        d = np.hypot(x - sx, z - sz) - wide + 0.25 * noise(p, 1.6, 6)
        high = high + 0.36 * np.exp(-((d - 0.35) / 0.55) ** 2)
    return high


def worn(x, z):
    """Where feet, or a hill asleep, have left no grass."""
    p = flat(np.asarray(x, float), np.asarray(z, float))
    edge = 0.8 * noise(p, 1.7, 8) + 0.35 * noise(p, 0.6, 9)
    path = smooth((1.9 + edge - to_path(p[..., 0], p[..., 2])) / 1.3)
    lair = smooth((9.0 + 2.4 * edge - np.hypot(p[..., 0] / 0.85, (p[..., 2] - 0.5) / 1.12)) / 2.6)
    bed = 0
    for sx, sz, wide in SPRINGS:
        bed = np.maximum(bed, smooth((wide + 0.1 + 0.4 * edge - np.hypot(x - sx, z - sz)) / 0.6))
    steep = 0.55 * smooth((noise(p, 5, 10) - 0.15) / 0.5) * smooth((np.hypot(p[..., 0], p[..., 2]) - 45) / 4)
    return np.clip(np.maximum(np.maximum(path, lair * 0.92), np.maximum(bed, steep)), 0, 1)


def ground(skin):
    r = np.concatenate([[0.01], np.arange(0.9, 19, 0.9), np.arange(19, FLAT, 1.05), np.arange(FLAT, OUTER + 0.1, 0.9)])
    around = 220
    a = np.linspace(0, 2 * math.pi, around + 1)
    rr, aa = np.meshgrid(r, a, indexing='ij')
    x, z = (rr * np.sin(aa)).ravel(), (rr * np.cos(aa)).ravel()
    y = height(x, z)
    e = 0.2
    n = np.stack([height(x - e, z) - height(x + e, z), np.full(len(x), 2 * e), height(x, z - e) - height(x, z + e)], 1)
    n /= np.linalg.norm(n, axis=1, keepdims=True)
    k = around + 1
    i = (np.arange(len(r) - 1)[:, None] * k + np.arange(around)[None]).ravel()
    faces = np.concatenate([np.stack([i, i + k, i + 1], 1), np.stack([i + 1, i + k, i + k + 1], 1)])
    p = np.stack([x, y, z], 1)
    f = p[faces]
    keep = np.linalg.norm(np.cross(f[:, 1] - f[:, 0], f[:, 2] - f[:, 0]), axis=1) > 1e-6
    faces = faces[keep]
    t = p[faces[len(faces) // 2]]
    if np.cross(t[1] - t[0], t[2] - t[0])[1] < 0:
        faces = faces[:, ::-1]
    open_ = np.ones(len(p))
    for sx, sz, hx, hz, _ in STONES:
        d = np.hypot(np.maximum(np.abs(x - sx) - hx, 0), np.maximum(np.abs(z - sz) - hz, 0))
        open_ *= 1 - 0.55 * np.exp(-d / 0.6)
    for sx, sz, wide in SPRINGS:
        open_ *= 1 - 0.5 * smooth((wide - np.hypot(x - sx, z - sz)) / 1.2)
    for dx, dz, wide, much in DARK:
        open_ *= 1 - much * np.exp(-((x - dx) ** 2 + (z - dz) ** 2) / wide ** 2)
    colours = np.stack([open_, 0.5 + 0.5 * noise(p, 3, 12), worn(x, z), np.ones(len(p))], 1)
    skin.add('ground', 'root', p, faces, n, p[:, [0, 2]] / 6, colours)


def rock(skin, form, low, high, size, seed, step=0.09, share=0.08, green=1.0, **how):
    laid = Rock(form, low, high, size, seed, **how)
    points, faces = fewer(*mesh(laid.far, low, high, step), share)
    n = slope(laid.far, points)
    _, cell, _, inner = laid.far(points, whole=True)
    open_ = shade(laid.far, points, n)
    tint = np.where(inner, 0.0, 0.2 + 0.7 * laid.tint[cell])
    moss = np.clip(np.where(inner, 0.55, mossy(points, n, open_, seed)) * green, 0, 1)
    # what stands in the grass is green at its foot
    over = points[:, 1] - height(points[:, 0], points[:, 2])
    moss = np.maximum(moss, smooth((0.7 + 0.5 * noise(points, 0.6, seed) - over) / 0.7))
    open_ = open_ * (0.55 + 0.45 * smooth(over / 0.5))
    shift = np.stack([laid.tint[cell] * 3.7, laid.tint[(cell * 5 + 1) % len(laid.tint)] * 3.1, laid.tint[(cell * 3 + 2) % len(laid.tint)] * 2.9], 1)
    which, faces, uv = skin.boxed(points, faces, shift=shift)
    skin.add('stone', 'root', points[which], faces, n[which], uv, np.stack([open_, tint, moss, np.ones(len(points))], 1)[which])


def standing(skin, g):
    for i, (x, z, hx, hz, high) in enumerate(STONES):
        def form(p, x=x, z=z, hx=hx, hz=hz, high=high, i=i):
            q = p.copy()
            t = np.clip(p[:, 1] / high, 0, 1)
            # narrower and leaning towards its top
            q[:, 0] = x + (p[:, 0] - x - 0.10 * high * 0.12 * math.sin(i * 2.1) * t) / (1 - 0.24 * t)
            q[:, 2] = z + (p[:, 2] - z - 0.10 * high * 0.12 * math.cos(i * 1.7) * t) / (1 - 0.18 * t)
            d = box(q, (x, high / 2 - 0.4, z), (hx, high / 2 + 0.4, hz), 0.35)
            top = p[:, 1] - high + 0.5 * abs(math.sin(i)) * (p[:, 0] - x) / hx + 0.12
            return both(d, top, 0.3) + 0.10 * noise(p, 1.3, 200 + i) + 0.05 * noise(p, 0.5, 210 + i)
        rock(skin, form, (x - hx - 0.3, -0.5, z - hz - 0.3), (x + hx + 0.3, high + 0.4, z + hz + 0.3), (9, 3.2 if i % 3 else 9, 9), 300 + i, flat=None, uneven=0.02, tilt=0.01, gap=0.02, edge=0.05, grain=0.05)
        # a holy rope, with paper
        y = high * 0.62
        a = np.linspace(0, 2 * math.pi, 41)
        c, s = np.cos(a), np.sin(a)
        wide = 1 - 0.24 * 0.62
        line = np.stack([x + (hx * wide + 0.07) * np.sign(c) * np.abs(c) ** 0.5, y + 0.05 * np.sin(a * 2 + i), z + (hz * wide + 0.10) * np.sign(s) * np.abs(s) ** 0.5], 1)
        g.rope('root', line, 0.15)
        for k in (5, 10, 15, 25, 30, 35):
            out = np.array([c[k], 0, s[k]])
            g.streamer('root', line[k] + out * 0.09 - [0, 0.06, 0], out / np.linalg.norm(out), 0.5)


def boulders(skin):
    """Rocks along the foot of the hills, and faces of stone in them."""
    for i in range(30):
        a = i * 2 * math.pi / 30 + rng.uniform(-0.07, 0.07)
        r = rng.uniform(41.5, 46)
        x, z = r * math.sin(a), r * math.cos(a)
        if z > 0 and abs(x) < 6:
            continue
        big = rng.uniform(0.7, 1.9)
        half = np.array([big * rng.uniform(0.9, 1.4), big * rng.uniform(0.7, 1.0), big * rng.uniform(0.8, 1.2)])
        y = float(height(x, z)) + half[1] * 0.35
        turn = axis_turn(rng.uniform(-14, 14), rng.uniform(0, 180), rng.uniform(-14, 14))
        reach = half.max() * 1.25
        DARK.append((x, z, big * 1.7, 0.6))
        rock(skin, lambda p: box(p, (x, y, z), half, 0.45 * big, turn) + 0.16 * big * noise(p, 1.3 * big, 400 + i), (x - reach, y - half[1] * 1.4, z - reach), (x + reach, y + half[1] * 1.5, z + reach),
             big * 1.9, 420 + i, step=0.07 * big + 0.03, share=0.10, uneven=0.10, tilt=0.06, gap=0.03, edge=0.10)
    for i, a in enumerate((0.62, 1.35, 2.2, 3.05, 3.9, 4.6, 5.5)):
        r = 49.0
        x, z = r * math.sin(a), r * math.cos(a)
        y = float(height(x, z)) - 1.2
        half = np.array([4.6 + 1.5 * math.sin(i * 3), 3.6, 2.6])
        turn = axis_turn(0, math.degrees(a), 0)
        form = lambda p: box(p, (x, y, z), half, 0.7, turn) + 0.9 * noise(p, 3.4, 500 + i) + 0.3 * noise(p, 1.2, 501 + i)
        reach = 7.4
        DARK.append((x * 0.97, z * 0.97, 5.0, 0.55))
        rock(skin, form, (x - reach, y - 4, z - reach), (x + reach, y + 5, z + reach), (2.9, 1.9, 2.6), 520 + i, step=0.17, share=0.11, uneven=0.22, tilt=0.05, gap=0.05, edge=0.14)


def springs(skin, g):
    for i, (x, z, wide) in enumerate(SPRINGS):
        for k in range(17):
            a = k * 2 * math.pi / 17 + rng.uniform(-0.1, 0.1)
            r = wide + rng.uniform(-0.1, 0.35)
            px, pz = x + r * math.sin(a), z + r * math.cos(a)
            big = rng.uniform(0.18, 0.42)
            half = np.array([big * 1.3, big * 0.75, big])
            turn = axis_turn(0, rng.uniform(0, 180), 0)
            rock(skin, lambda p: box(p, (px, 0.16, pz), half, big * 0.5, turn) + 0.25 * big * noise(p, big * 1.4, 600 + k), (px - big * 1.7, -0.2, pz - big * 1.7), (px + big * 1.7, 0.75, pz + big * 1.7),
                 big * 6, 620 + k + 40 * i, step=0.055, share=0.2, flat=None, gap=0.0, uneven=0.0, edge=0.03, green=0.6)
        for k in range(46):
            a = rng.choice((0.8, 2.6, 4.7)) + rng.normal(0, 0.32)
            r = wide + rng.normal(-0.25, 0.3)
            px, pz = x + r * math.sin(a), z + r * math.cos(a)
            t = rng.uniform(0, math.pi)
            high = rng.uniform(0.8, 1.5)
            for j in (0, 1):
                right = np.array([math.cos(t + j * 1.57), 0, math.sin(t + j * 1.57)])
                g.card('root', (px, float(height(px, pz)) - 0.05, pz), (0, 1, 0), right, high, high * 0.55, REED, np.cross(right, [0, 1, 0]), bend=rng.uniform(-0.15, 0.15))
        # leaves that swim on it
        for k in range(9):
            a, r = rng.uniform(0, 6.28), rng.uniform(0.45, 0.85) * wide
            pad_at = np.array([x + r * math.sin(a), WATER + 0.02, z + r * math.cos(a)])
            big, turn, sides = rng.uniform(0.22, 0.42), rng.uniform(0, 6.28), 11
            t = turn + np.linspace(0.25, 2 * math.pi - 0.25, sides)
            points = np.concatenate([[pad_at], pad_at + np.stack([np.cos(t) * big, 0.015 + 0 * t, np.sin(t) * big], 1)])
            faces = np.array([(0, j + 2, j + 1) for j in range(sides - 1)])
            skin.add('moss', 'root', points, faces, np.tile([0.0, 1, 0], (sides + 1, 1)), points[:, [0, 2]], np.tile([0.9, rng.uniform(), 0.0, 1], (sides + 1, 1)))


def cushions(skin):
    """Moss deep enough to fall into."""
    for i, (x, z, wide) in enumerate(CUSHIONS):
        rings, around = 17, 54
        q = np.linspace(0.0, 1, rings) ** 0.9
        a = np.linspace(0, 2 * math.pi, around + 1)
        qq, aa = np.meshgrid(q, a, indexing='ij')
        dx, dz = (qq * np.sin(aa)).ravel(), (qq * np.cos(aa)).ravel()
        at = np.stack([dx, 0 * dx, dz], 1)
        edge = 1 + 0.10 * noise(at * wide, 2.0, 700 + i)
        px, pz = x + dx * wide * edge, z + dz * wide * edge
        d = np.hypot(dx, dz)
        lumps = 0.5 + 0.5 * noise(flat(px, pz), 1.5, 710 + i)
        y = 0.42 * (1 - d ** 3) * (0.55 + 0.75 * lumps) - 0.03
        k = around + 1
        j = (np.arange(rings - 1)[:, None] * k + np.arange(around)[None]).ravel()
        faces = np.concatenate([np.stack([j, j + k, j + 1], 1), np.stack([j + 1, j + k, j + k + 1], 1)])
        points = np.stack([px, y, pz], 1)
        t = points[faces[len(faces) // 3]]
        if np.cross(t[1] - t[0], t[2] - t[0])[1] < 0:
            faces = faces[:, ::-1]
        n = np.stack([dx * d * 1.1, np.ones(len(dx)), dz * d * 1.1], 1)
        n /= np.linalg.norm(n, axis=1, keepdims=True)
        tint = 0.5 + 0.5 * noise(points, 0.9, 720 + i)
        for layer in range(LAYERS):
            t = layer / (LAYERS - 1)
            high = np.clip(t + smooth((d - 0.86) / 0.14) * 0.7 * (t > 0), 0, 1)
            skin.add('moss', 'root', points + n * (0.30 * t * (1 - 0.5 * d ** 4))[:, None], faces, n, np.stack([px, pz], 1) * 0.8,
                     np.stack([0.45 + 0.55 * t * np.ones(len(px)), tint, high, np.ones(len(px))], 1))


def cedar(g, at, high):
    """Straight and dark, its twigs hanging in tiers."""
    x, y, z = at
    g.tube('wood', 'root', [(x, y - 0.4, z), (x, y + high * 0.5, z), (x + 0.1, y + high, z)], [0.026 * high + 0.08, 0.018 * high, 0.03], sides=8, tint=0.25, along=0.25, caps=False)
    count = int(16 * high)
    for i in range(count):
        t = (i + 0.5) / count
        a = i * 2.399 + g.rng.normal(0, 0.2)
        reach = (0.19 * high + 0.5) * (1 - t) ** 0.8 * g.rng.uniform(0.8, 1.15) + 0.35
        out = np.array([math.cos(a), 0, math.sin(a)])
        right = np.array([-math.sin(a), 0, math.cos(a)])
        foot = np.array([x, y + high * (0.16 + 0.82 * t), z]) + out * 0.05
        up = out + np.array([0, 0.18 - 0.5 * (1 - t), 0])
        g.card('root', foot, up / np.linalg.norm(up), right, reach, reach * 0.85, FERN, np.array([0, 1.0, 0]) + out * 0.4, bend=-0.22 * reach, sway=0.35, material='cedar', open_=0.55 + 0.45 * t)


def trees(g):
    spots = ((0.30, 47.0, 2.2), (-0.34, 47.5, 2.0), (0.78, 46.0, 1.7), (1.62, 47.5, 2.1), (2.45, 45.5, 1.7), (2.85, 48.5, 2.3), (3.55, 46.0, 1.8), (4.2, 48.0, 2.2), (4.95, 46.0, 1.7), (5.25, 49.0, 2.2))
    for i, (a, r, size) in enumerate(spots):
        x, z = r * math.sin(a), r * math.cos(a)
        DARK.append((x, z, 2.4 * size, 0.55))
        g.tree('root', (x, float(height(x, z)) - 0.15, z), size, seed=i + 1, full=1.15, floor=height)
    for a, r, high in ((0.20, 51.5, 13), (-0.20, 52, 14), (0.50, 53, 11), (0.98, 52, 12), (1.12, 50, 10), (1.98, 52, 13), (2.12, 50.5, 11), (2.65, 53, 12), (3.25, 51, 13), (3.38, 53, 11),
                       (3.85, 52, 12), (4.45, 51, 11), (4.75, 53, 14), (5.72, 51.5, 12), (5.55, 53, 10)):
        x, z = r * math.sin(a), r * math.cos(a)
        DARK.append((x, z, 0.24 * high, 0.55))
        cedar(g, (x, float(height(x, z)), z), high)


def bushes(g):
    """Along the foot of the hills; at the end they blossom with everything else."""
    for i in range(52):
        a = i * 2 * math.pi / 52 + rng.uniform(-0.05, 0.05)
        r = rng.uniform(41.2, 45.5) if i % 3 else rng.uniform(47, 53)
        x, z = r * math.sin(a), r * math.cos(a)
        if z > 0 and abs(x) < 4.5 or any(math.hypot(x - lx, z - lz) < 1.5 for lx, lz in LAMPS):
            continue
        size = rng.uniform(0.7, 1.35)
        DARK.append((x, z, size * 1.4, 0.55))
        g.bush('root', (x, float(height(x, z)) - 0.1, z), size, int(26 + 14 * size))


def free(x, z, margin=0.0):
    """Whether grass may stand there."""
    for sx, sz, hx, hz, _ in STONES:
        if abs(x - sx) < hx * 0.9 + margin and abs(z - sz) < hz * 0.9 + margin:
            return False
    return all(math.hypot(x - sx, z - sz) > wide + 0.15 for sx, sz, wide in SPRINGS) and all(math.hypot(x - sx, z - sz) > wide * 0.95 for sx, sz, wide in CUSHIONS)


def meadow(g):
    def spots(count, reach):
        r = np.sqrt(rng.uniform(0, 1, count)) * reach
        a = rng.uniform(0, 2 * math.pi, count)
        return r * np.sin(a), r * np.cos(a)

    def tuft(x, z, cell, high, wide, cards=2, rows=2, material='leaf', sway=1.0):
        y = float(height(x, z)) - 0.04
        t = rng.uniform(0, math.pi)
        for j in range(cards):
            right = np.array([math.cos(t + j * math.pi / cards), 0, math.sin(t + j * math.pi / cards)])
            g.card('root', (x, y, z), (0, 1, 0), right, high, wide, cell, np.cross(right, [0, 1, 0]), bend=rng.uniform(-0.12, 0.12) * high * 2, rows=rows, material=material, sway=sway)

    x, z = spots(19000, FLAT + 1)
    thick = 0.5 + 0.5 * noise(flat(x, z), 5.5, 21) + 0.25 * noise(flat(x, z), 1.8, 22)
    bare = worn(x, z)
    made = 0
    for a, b, t, w in zip(x, z, thick, bare):
        if rng.uniform() < 0.18 + 1.1 * (t - 0.35) and rng.uniform() > w * 1.25 and free(a, b):
            high = 0.24 + 0.46 * np.clip(t - 0.2, 0, 1) * rng.uniform(0.7, 1.2)
            tuft(a, b, REED if rng.uniform() < 0.12 else GRASS, high * 1.15, high * 1.5)
            made += 1
    x, z = spots(9500, OUTER - 4)
    for a, b in zip(x, z):
        if math.hypot(a, b) > FLAT + 1 and to_path(a, b) > 2.4:
            high = rng.uniform(0.35, 0.80)
            tuft(a, b, GRASS, high, high * 1.6, rows=1)
            made += 1
    for sx, sz, hx, hz, _ in STONES:
        for _ in range(26):
            t = rng.uniform(0, 6.28)
            tuft(sx + (hx + 0.12) * np.sign(math.cos(t)) * abs(math.cos(t)) ** 0.6, sz + (hz + 0.12) * np.sign(math.sin(t)) * abs(math.sin(t)) ** 0.6, FERN if rng.uniform() < 0.25 else GRASS, rng.uniform(0.35, 0.75), 0.7)
    x, z = spots(700, FLAT + 6)
    for a, b in zip(x, z):
        if worn(np.array([a]), np.array([b]))[0] < 0.2 and free(a, b):
            if rng.uniform() < 0.45:
                tuft(a, b, FLOWERS, rng.uniform(0.3, 0.5), 0.45)
            elif math.hypot(a, b) > 30:
                tuft(a, b, FERN, rng.uniform(0.4, 0.8), 0.9, cards=3)
    # what comes out of the ground at the end
    x, z = spots(3400, FLAT + 4)
    for a, b in zip(x, z):
        if free(a, b) and to_path(a, b) > 1.0:
            tuft(a, b, FLOWERS, rng.uniform(0.35, 0.65), 0.55, rows=1, material='sprouts')
    print('LOOK', made, 'tufts')


def stepping(g):
    gone = np.concatenate([[0], np.cumsum(np.hypot(*np.diff(PATH, axis=0).T))])
    for i, s in enumerate(np.arange(3, gone[-1] - 6, 1.55)):
        x, z = np.interp(s, gone, PATH[:, 0]), np.interp(s, gone, PATH[:, 1])
        x += 0.22 * math.sin(i * 2.4)
        g.slab('stone', 'root', (x, float(height(x, z)) - 0.02, z), (rng.uniform(0.5, 0.75), 0.07, rng.uniform(0.4, 0.58)), (rng.uniform(-2, 2), rng.uniform(-25, 25), rng.uniform(-2, 2)), bevel=0.05, open_=0.9)


def shrine(g):
    g.gate('root', (0, 0, 44), wide=3.1, high=6.3, thick=2.1)
    for x, z in LAMPS:
        g.lantern('root', (x, float(height(x, z)), z), 1.306)


def water():
    skin = Skin(('root',), ('water',))
    for x, z, wide in SPRINGS:
        rings, around = 9, 48
        a = np.linspace(0, 2 * math.pi, around, endpoint=False)
        points, deep = [(x, WATER, z)], [1.0]
        for i in range(1, rings + 1):
            q = i / rings
            points += [(x + (wide + 0.35) * q * math.sin(b), WATER, z + (wide + 0.35) * q * math.cos(b)) for b in a]
            deep += [smooth(np.array((1 - q) * 1.5)).item()] * around
        faces = [(0, 1 + j, 1 + (j + 1) % around) for j in range(around)]
        for i in range(rings - 1):
            for j in range(around):
                p, q = 1 + i * around + j, 1 + i * around + (j + 1) % around
                faces += [(p, p + around, q), (q, p + around, q + around)]
        points = np.array(points)
        k = len(points)
        skin.add('water', 'root', points, np.array(faces), np.tile([0.0, 1, 0], (k, 1)), points[:, [0, 2]], np.stack([np.ones(k), np.ones(k), np.array(deep), np.ones(k)], 1))
    return skin.object('valley_water')


def main():
    arguments = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else []
    bpy.ops.wm.read_factory_settings(use_empty=True)
    skin = Skin(('root',), MATERIALS)
    g = Growth(skin, 9)
    standing(skin, g)
    boulders(skin)
    cushions(skin)
    shrine(g)
    stepping(g)

    def steep(v, n, c):
        return (np.abs(n[:, 1]) < 0.45) & (c[:, 0] > 0.6) & (v[:, 1] > 1.2)

    def looks_up(v, n, c):
        return (n[:, 1] > 0.8) & (c[:, 0] > 0.5) & (v[:, 1] > 1.0)
    g.scatter(['root'], 90, steep, g.ivy('root', (0.9, 1.8)))
    g.scatter(['root'], 160, looks_up, g.tuft('root', GRASS, (0.3, 0.6)))
    g.scatter(['root'], 50, looks_up, g.tuft('root', FERN, (0.5, 0.9)))
    springs(skin, g)
    trees(g)
    bushes(g)
    meadow(g)
    ground(skin)
    for m, f in zip(skin.m, skin.f):
        counts[m[0]] = counts.get(m[0], 0) + len(f)
    print('LOOK', {MATERIALS[m]: n for m, n in counts.items()}, sum(counts.values()), 'triangles')
    objects = [skin.object('valley_land'), water()]
    for made in objects:
        made.vertex_groups.clear()
    if arguments and arguments[0] == 'blend':
        bpy.ops.wm.save_as_mainfile(filepath=arguments[1])
    glb.write(objects, OUT)


counts = {}
main()
