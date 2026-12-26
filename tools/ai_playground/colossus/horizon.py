"""What lies round the valley as far as one sees: hills with woods, peaks, and somebody older asleep among them; and the sky.

    blender -b --factory-startup --python tools/ai_playground/colossus/horizon.py -- [blend FILE]

Writes es/sources/horizon.glb. Nobody gets there: the game shows it to whoever is in the valley, and to nobody else.
Axes as in valley.py. Corners' colours: red how open to the sky, green a number of its own, blue how thick the woods are.
"""
import math
import os
import sys

import bpy
import numpy as np

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import giant
import glb
import model
from skin import Skin
from stone import Rock, axis_turn, box, either, mesh, noise, rough, shade, slope
from stones import fewer

OUT = os.path.abspath(os.path.join(model.ASSETS, 'es', 'sources', 'horizon.glb'))
NEAR, FAR = 60.5, 236.0
# round from the gate, how far, how wide, how high: pillars of rock with woods on their heads
PEAKS = ((1.05, 165, 17, 72), (1.22, 190, 22, 96), (1.38, 158, 11, 55), (1.95, 200, 26, 88), (2.55, 205, 24, 104), (2.72, 178, 13, 74),
         (3.75, 196, 30, 122), (3.98, 170, 15, 80), (4.15, 188, 13, 66), (4.75, 176, 16, 62), (5.05, 200, 24, 84), (5.42, 182, 14, 58))
# the one asleep: round, how far, how much larger than the giant, how deep it lies in its size
KIN = (3.30, 150, 5.2, 13.0)
WOODS = 5200
rng = np.random.default_rng(404)


def smooth(x):
    x = np.clip(x, 0, 1)
    return x * x * (3 - 2 * x)


def flat(x, z):
    return np.stack([x, np.zeros_like(x), z], -1)


def height(x, z):
    x, z = np.asarray(x, float), np.asarray(z, float)
    p = flat(x, z)
    r = np.hypot(x, z)
    a = np.arctan2(x, z)
    # lower before the gate: there one looks out into the country
    low = 1 - 0.62 * np.exp(-(a / 0.55) ** 2)
    high = smooth((r - NEAR) / 14) * (2.5 + 5.5 * noise(p, 46, 1) + 2.6 * noise(p, 19, 2) + 0.7 * noise(p, 7, 3))
    # and round the one asleep, who would be hidden
    low = low * (1 - 0.90 * np.exp(-((x - KIN[1] * 0.86 * math.sin(KIN[0])) ** 2 + (z - KIN[1] * 0.86 * math.cos(KIN[0])) ** 2) / 58 ** 2))
    ridge = (1 - np.abs(noise(p, 58, 4))) ** 2 * 0.7 + (1 - np.abs(noise(p, 27, 5))) ** 2 * 0.3
    high = high + low * smooth((r - 88) / 95) * (12 + 46 * ridge + 9 * noise(p, 13, 6))
    for i, (at, far, wide, tall) in enumerate(PEAKS):
        px, pz = far * math.sin(at), far * math.cos(at)
        warp = 1 + 0.30 * noise(p, wide * 0.8, 20 + i) + 0.14 * noise(p, wide * 0.32, 40 + i)
        d = np.hypot(x - px, z - pz) / (wide * warp)
        step = smooth((1.0 - d) / 0.42)
        high = np.maximum(high, high * (1 - step) + step * (tall * (0.86 + 0.12 * noise(p, wide * 0.55, 60 + i) + 0.05 * noise(p, 5, 80 + i))))
    # over the level's own ground, which is flat where one tries this
    return np.maximum(high, 0.35 + 0.03 * high) - 1.2 * smooth((62.5 - r) / 2)


def land(skin):
    r = NEAR + (FAR - NEAR) * np.linspace(0, 1, 84) ** 1.12
    around = 420
    a = np.linspace(0, 2 * math.pi, around + 1)
    rr, aa = np.meshgrid(r, a, indexing='ij')
    x, z = (rr * np.sin(aa)).ravel(), (rr * np.cos(aa)).ravel()
    y = height(x, z)
    e = 0.9
    n = np.stack([height(x - e, z) - height(x + e, z), np.full(len(x), 2 * e), height(x, z - e) - height(x, z + e)], 1)
    n /= np.linalg.norm(n, axis=1, keepdims=True)
    p = np.stack([x, y, z], 1)
    k = around + 1
    i = (np.arange(len(r) - 1)[:, None] * k + np.arange(around)[None]).ravel()
    faces = np.concatenate([np.stack([i, i + k, i + 1], 1), np.stack([i + 1, i + k, i + k + 1], 1)])
    t = p[faces[0]]
    if np.cross(t[1] - t[0], t[2] - t[0])[1] < 0:
        faces = faces[:, ::-1]
    # what lies lower than all round it is dark
    wide = 7.0
    round_ = sum(height(x + wide * math.sin(b), z + wide * math.cos(b)) for b in np.arange(0, 6.28, 1.047)) / 6
    open_ = np.clip(0.80 + (y - round_) / 16, 0.25, 1)
    woods = smooth((n[:, 1] - 0.50) / 0.22) * smooth((0.72 + 0.5 * noise(p, 30, 7)) / 0.6)
    skin.add('far', 'root', p, faces, n, np.stack([x, z], 1) / 24, np.stack([open_, 0.5 + 0.5 * noise(p, 21, 8), woods, np.ones(len(p))], 1))


def trees(skin):
    """Pointed ones, of two tiers where they are near and one where they are far."""
    r = NEAR + (FAR - 16 - NEAR) * rng.uniform(0, 1, WOODS * 3) ** 1.25
    a = rng.uniform(0, 2 * math.pi, WOODS * 3)
    x, z = r * np.sin(a), r * np.cos(a)
    y = height(x, z)
    e = 1.2
    n = np.stack([height(x - e, z) - height(x + e, z), np.full(len(x), 2 * e), height(x, z - e) - height(x, z + e)], 1)
    n /= np.linalg.norm(n, axis=1, keepdims=True)
    # none on an edge, where it would stand out into the air
    lowest = np.min([height(x + 3.0 * math.sin(b), z + 3.0 * math.cos(b)) for b in np.arange(0, 6.28, 0.785)], axis=0)
    grows = (n[:, 1] > np.where(y > 42, 0.80, 0.60)) & (y - lowest < np.where(y > 42, 2.6, 6.0)) & (noise(flat(x, z), 26, 9) + rng.uniform(-0.6, 0.9, len(x)) > -0.12) & ((np.abs(a) > 0.10) | (r > 90)) & ((np.abs(a - 2 * math.pi) > 0.10) | (r > 90))
    x, y, z, r = (q[grows][:WOODS] for q in (x, y, z, r))
    points, faces, normals, colours = [], [], [], []
    count = 0
    for i in range(len(x)):
        tall = rng.uniform(5.5, 10.5) * (1 + 0.25 * (r[i] > 120))
        wide = tall * rng.uniform(0.18, 0.25)
        tint = rng.uniform()
        if r[i] < 92:
            # near enough to see its twigs: tiers with a ragged hem
            sides, tiers = 12, [(0.08 + 0.19 * k, 0.40 + 0.20 * k, 1.0 - 0.21 * k) for k in range(4)]
        elif r[i] < 130:
            sides, tiers = 6, [(0.06, 0.70, 1.0), (0.38, 1.0, 0.72)]
        else:
            sides, tiers = 5, [(0.04, 1.0, 1.0)]
        for low, high, w in tiers:
            b = rng.uniform(0, 6.28) + np.arange(sides) * 2 * math.pi / sides
            hem = np.where(np.arange(sides) % 2, 0.62, 1.12) * rng.uniform(0.85, 1.12, sides) if sides > 6 else np.ones(sides)
            drop = np.where(np.arange(sides) % 2, 0.05, -0.02) if sides > 6 else np.zeros(sides)
            ring = np.stack([x[i] + np.cos(b) * wide * w * hem, y[i] + tall * (low + drop), z[i] + np.sin(b) * wide * w * hem], 1)
            points += [ring, [[x[i], y[i] + tall * min(high, 1.0), z[i]]]]
            normals += [np.stack([np.cos(b), np.full(sides, 0.55), np.sin(b)], 1), [[0, 1.0, 0]]]
            colours += [np.stack([(0.42 + 0.35 * low) * np.where(hem > 1, 1.15, 0.7) if sides > 6 else np.full(sides, 0.42 + 0.2 * low), np.full(sides, tint), np.ones(sides), np.ones(sides)], 1), [[0.8 + 0.2 * high, tint, 1.0, 1]]]
            faces += [(count + j, count + sides, count + (j + 1) % sides) for j in range(sides)]
            count += sides + 1
    points = np.concatenate(points)
    skin.add('far', 'root', points, np.array(faces), np.concatenate(normals), points[:, [0, 2]] / 24, np.concatenate(colours))
    print('LOOK', len(x), 'trees')


def kin(skin):
    """The giant's own shape, much larger, with a hill's worth of soil on it."""
    at, far, size, deep = KIN
    middle = np.array([far * math.sin(at), 3.0, far * math.cos(at)])
    turn = axis_turn(0, math.degrees(at), 0)

    def form(p):
        # into the giant's axes: it looks towards the valley, its head sunk on its breast
        q = (p - middle) @ turn / size + [0, deep, 0]
        h = (q - [0, 20.6, -0.4]) @ axis_turn(x=-24) + [0, 20.6, -0.4]
        d = either(giant.chest(q), giant.head(h), 0.5)
        d = either(d, giant.neck(q), 0.5)
        d = either(d, giant.spine(q), 0.5)
        m = q * [-1, 1, 1]
        for s in (q, m):
            d = either(d, giant.pad(s), 0.4)
            d = either(d, giant.upper_arm(s), 0.4)
        return d * size + 1.1 * noise(p, 9, 90) + 0.5 * noise(p, 4, 91)
    low, high = middle + [-9.2 * size, -2, -9.2 * size], middle + [9.2 * size, (25.6 - deep) * size, 9.2 * size]
    laid = Rock(form, low, high, (13, 9.5, 12), 777, gap=0.24, uneven=0.4, tilt=0.03, grain=0.16, core=1.4, flat=0.5, edge=0.5)
    points, faces = fewer(*mesh(laid.far, low, high, 0.62), 0.16)
    n = slope(laid.far, points, 0.2)
    _, cell, _, _ = laid.far(points, whole=True)
    open_ = shade(laid.far, points, n, (0.4, 1.1, 2.4, 4.2))
    woods = np.clip(smooth((n[:, 1] - 0.22) / 0.4) * (0.75 + 0.5 * noise(points, 8, 92)), 0, 1)
    skin.add('far', 'root', points, faces, n, points[:, [0, 2]] / 24, np.stack([open_, laid.tint[cell], woods, np.ones(len(points))], 1))
    # woods on its head and shoulders
    up = np.nonzero((n[:, 1] > 0.8) & (points[:, 1] > 20))[0]
    for i in rng.choice(up, min(90, len(up)), replace=False):
        p, tall = points[i], rng.uniform(4.5, 8)
        b = rng.uniform(0, 6.28) + np.arange(5) * 2 * math.pi / 5
        ring = np.stack([p[0] + np.cos(b) * tall * 0.22, np.full(5, p[1]), p[2] + np.sin(b) * tall * 0.22], 1)
        skin.add('far', 'root', np.concatenate([ring, [p + [0, tall, 0]]]), np.array([(j, 5, (j + 1) % 5) for j in range(5)]),
                 np.concatenate([np.stack([np.cos(b), np.full(5, 0.55), np.sin(b)], 1), [[0, 1.0, 0]]]), np.zeros((6, 2)),
                 np.concatenate([np.tile([0.5, rng.uniform(), 1.0, 1], (5, 1)), [[1, 0.5, 1, 1]]]))
    print('LOOK kin', len(faces), 'triangles')


def dome():
    """The sky, seen from inside. Flat, so that the level's own clouds are behind it."""
    skin = Skin(('root',), ('sky',))
    rings, around = 14, 48
    points = [(0.0, 112.0, 0.0)]
    for i in range(1, rings + 1):
        up = math.pi / 2 * (1 - i / rings) if i < rings else -0.35
        for j in range(around):
            b = 2 * math.pi * j / around
            points.append((246 * math.cos(up) * math.sin(b), 112 * math.sin(up), 246 * math.cos(up) * math.cos(b)))
    faces = [(0, 1 + j, 1 + (j + 1) % around) for j in range(around)]
    for i in range(rings - 1):
        for j in range(around):
            p, q = 1 + i * around + j, 1 + i * around + (j + 1) % around
            faces += [(p, p + around, q), (q, p + around, q + around)]
    points, faces = np.array(points), np.array(faces)
    t = points[faces[0]]
    if np.cross(t[1] - t[0], t[2] - t[0])[1] > 0:
        faces = faces[:, ::-1]
    skin.add('sky', 'root', points, faces, np.tile([0.0, -1, 0], (len(points), 1)), np.zeros((len(points), 2)), np.ones((len(points), 4)))
    return skin.object('horizon_sky')


def main():
    arguments = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else []
    bpy.ops.wm.read_factory_settings(use_empty=True)
    skin = Skin(('root',), ('far',))
    land(skin)
    trees(skin)
    kin(skin)
    print('LOOK', sum(len(f) for f in skin.f), 'triangles')
    objects = [skin.object('horizon_land'), dome()]
    for made in objects:
        made.vertex_groups.clear()
    if arguments and arguments[0] == 'blend':
        bpy.ops.wm.save_as_mainfile(filepath=arguments[1])
    glb.write(objects, OUT)


main()
