"""What is loose in the valley: the bronze mirrors, the sword, a boulder, shards, and the shapes of the ground's warnings.

    blender -b --factory-startup --python tools/ai_playground/colossus/things.py -- [blend FILE]

Writes es/sources/things.glb, every object about its own origin. A mirror lies with its face up (+Y); the sword is held at the
origin and points to -Z, its edge up and down.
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
from growth import Growth
from skin import Skin
from stone import Rock, axis_turn, box, egg, either, mesh, noise, shade, slope
from stones import fewer

OUT = os.path.abspath(os.path.join(model.ASSETS, 'es', 'sources', 'things.glb'))
MATERIALS = ('bronze', 'mirror', 'crack', 'iron', 'steel', 'edge', 'stone', 'wood', 'rope', 'paper', 'charm', 'tassel', 'shadow', 'wave')
RIM, FACE = 0.88, 0.655


def lobed(a):
    """How far the rim goes there: eight petals."""
    return 1 + 0.055 * (np.abs(np.cos(4 * a)) ** 0.6 - 0.6)


def lathe(skin, material, profile, around=96, lobes=0.0, tint=0.5, low=0.0, high=2 * math.pi, moss=0.0):
    """Turned about +Y: profile is a list of (how far out, how high); lobes says how much of the rim's petals it has."""
    profile = np.asarray(profile, float)
    k = len(profile)
    a = np.linspace(low, high, around + 1)
    way = np.gradient(profile, axis=0)
    out = np.stack([-way[:, 1], way[:, 0]], 1)
    out /= np.maximum(np.linalg.norm(out, axis=1, keepdims=True), 1e-9)
    if out[:, 1].mean() < 0:
        out = -out
    points, normals, uv, colours = [], [], [], []
    for i in range(k):
        r = profile[i, 0] * (1 + (lobed(a) - 1) * lobes * min(1, profile[i, 0] / RIM))
        points.append(np.stack([r * np.sin(a), np.full(len(a), profile[i, 1]), r * np.cos(a)], 1))
        normals.append(np.stack([out[i, 0] * np.sin(a), np.full(len(a), out[i, 1]), out[i, 0] * np.cos(a)], 1))
        uv.append(points[-1][:, [0, 2]] * 0.45 + profile[i, 1])
        # dirt and green lie in what is low
        deep = np.clip((profile[:, 1].max() - profile[i, 1]) / 0.08, 0, 1)
        colours.append(np.tile([1 - 0.45 * deep, tint, moss * deep, 1], (len(a), 1)))
    points, normals, uv, colours = (np.concatenate(x) for x in (points, normals, uv, colours))
    n = around + 1
    i = (np.arange(k - 1)[:, None] * n + np.arange(around)[None]).ravel()
    faces = np.concatenate([np.stack([i, i + n, i + 1], 1), np.stack([i + 1, i + n, i + n + 1], 1)])
    faces = turned_out(points, normals, faces)
    skin.add(material, 'root', points, faces, normals, uv, colours)


def turned_out(points, normals, faces):
    p = points[faces]
    way = np.einsum('ij,ij->i', np.cross(p[:, 1] - p[:, 0], p[:, 2] - p[:, 0]), normals[faces].mean(1))
    big = np.linalg.norm(np.cross(p[:, 1] - p[:, 0], p[:, 2] - p[:, 0]), axis=1) > 1e-9
    faces = np.where((way < 0)[:, None], faces[:, ::-1], faces)
    return faces[big]


def bump(skin, material, at, r, high, tint=0.5):
    t = np.linspace(0, math.pi / 2, 6)
    before = len(skin.v)
    lathe(skin, material, np.stack([r * np.cos(t), high * np.sin(t)], 1), around=12, tint=tint)
    skin.v[before] = skin.v[before] + np.asarray(at, float)


def rim(skin, g):
    lathe(skin, 'bronze', [(0.93, -0.05), (0.92, 0.09), (0.89, 0.125), (0.84, 0.13), (0.81, 0.105), (0.79, 0.085), (0.765, 0.105), (0.74, 0.085), (0.715, 0.082), (0.69, 0.10), (0.665, 0.08), (0.655, 0.045), (0.645, 0.02)],
          around=128, lobes=1.0, tint=0.55, moss=0.42)
    for i in range(32):
        a = (i + 0.5) * math.pi / 16
        bump(skin, 'bronze', (0.70 * math.sin(a), 0.082, 0.70 * math.cos(a)), 0.017, 0.022, 0.8)
    # nailed through four of its petals
    for i in range(4):
        a = math.pi / 4 + i * math.pi / 2
        x, z = 0.835 * math.sin(a), 0.835 * math.cos(a)
        g.tube('iron', 'root', [(x * 0.99, 0.02, z * 0.99), (x * 1.05, 0.30, z * 1.05)], [0.032, 0.040], sides=8, tint=0.3, caps=False)
        g.slab('iron', 'root', (x * 1.06, 0.32, z * 1.06), (0.085, 0.028, 0.085), (12 * math.cos(a), 20 * i, -12 * math.sin(a)), bevel=0.02, tint=0.4)


def spokes(skin, at, tint=0.45):
    """What is cast into the closed face: spirals round a boss, and eight knobs."""
    lathe(skin, 'bronze', [(0.66, at), (0.60, at + 0.004), (0.585, at + 0.024), (0.555, at + 0.024), (0.54, at + 0.004), (0.33, at + 0.004), (0.315, at + 0.022), (0.285, at + 0.022), (0.27, at + 0.004), (0.13, at + 0.004), (0.115, at + 0.03), (0.07, at + 0.062), (0.0, at + 0.07)],
          around=72, tint=tint, moss=0.5)
    for i in range(8):
        a = i * math.pi / 4
        bump(skin, 'bronze', (0.435 * math.sin(a), at + 0.004, 0.435 * math.cos(a)), 0.042, 0.036, 0.6)
        t = np.linspace(0.3, 5.6, 26)
        r = 0.018 + 0.0125 * t
        b = a + math.pi / 8
        line = np.stack([0.435 * math.sin(b) + r * np.cos(t), np.full(26, at + 0.008), 0.435 * math.cos(b) + r * np.sin(t)], 1)
        Growth(skin).tube('bronze', 'root', line, 0.0095, sides=5, tint=0.7, caps=False)


def charm(skin, at, turn, long_=1.02, wide=0.25, lift=0.012):
    """A strip of paper with writing, laid over the mirror; the picture runs along it."""
    k = 8
    t = np.linspace(-0.5, 0.5, k + 1)
    c, s = math.cos(turn), math.sin(turn)
    points, uv, normals = [], [], []
    for i, q in enumerate(t):
        bow = lift + 0.02 * math.sin(q * 7 + turn) + 0.05 * max(0, abs(q) - 0.42) * 4
        for side in (-0.5, 0.5):
            x, z = side * wide, q * long_
            points.append((at[0] + c * x + s * z, at[1] + bow + 0.008 * side, at[2] - s * x + c * z))
            uv.append((side + 0.5, 0.5 - q))
            normals.append((0, 1, 0))
    faces = []
    for i in range(k):
        a = 2 * i
        faces += [(a, a + 1, a + 2), (a + 1, a + 3, a + 2)]
    points, normals = np.array(points), np.array(normals, float)
    skin.add('charm', 'root', points, turned_out(points, normals, np.array(faces)), normals, uv, np.tile([0.95, 0.6, 0.0, 1], (len(points), 1)))


def jagged(rng, a, out=0.66):
    """A crack from the middle of the face towards a."""
    r = np.linspace(0.03, out, 9)
    way = a + np.cumsum(rng.normal(0, 0.10, 9))
    return np.stack([r * np.sin(way), r * np.cos(way)], 1)


def crack(skin, number):
    rng = np.random.default_rng(90 + number)
    a = number * 2.399 + 0.5
    lines = [(jagged(rng, a), 0.026), (jagged(rng, a + 0.5, 0.5)[3:], 0.016), (jagged(rng, a + math.pi + rng.normal(0, 0.5), 0.45), 0.02)]
    for line, wide in lines:
        way = np.gradient(line, axis=0)
        way /= np.linalg.norm(way, axis=1, keepdims=True)
        across = np.stack([-way[:, 1], way[:, 0]], 1)
        thick = wide * np.linspace(1, 0.15, len(line))[:, None] * rng.uniform(0.6, 1.3, (len(line), 1))
        edges = [line + s * across * thick for s in (-1, 0, 1)]
        k = len(line)
        points = np.concatenate([np.stack([e[:, 0], np.full(k, 0.068 + 0.004 * number), e[:, 1]], 1) for e in edges])
        i = np.concatenate([np.arange(k - 1), np.arange(k - 1) + k])
        faces = np.concatenate([np.stack([i, i + k, i + 1], 1), np.stack([i + 1, i + k, i + k + 1], 1)])
        normals = np.tile([0.0, 1, 0], (3 * k, 1))
        uv = np.stack([np.tile(np.linspace(0, 1, k), 3), np.repeat([0.0, 0.5, 1.0], k)], 1)
        skin.add('crack', 'root', points, turned_out(points, normals, faces), normals, uv, np.tile([6 / 8, 1.0, 1.0, 1.0], (3 * k, 1)))


def pieces():
    """The face in splinters: each a list of corners, counted round."""
    rng = np.random.default_rng(12)
    inner = [(0.0, 0.0)]
    cuts = np.sort(np.linspace(0, 2 * math.pi, 9, endpoint=False) + rng.uniform(-0.22, 0.22, 9))
    middle = [(0.30 * rng.uniform(0.75, 1.3) * math.sin(a), 0.30 * rng.uniform(0.75, 1.3) * math.cos(a)) for a in cuts]
    out = []
    for i in range(9):
        a, b = cuts[i], cuts[(i + 1) % 9] + (2 * math.pi if i == 8 else 0)
        arc = [(FACE * math.sin(t), FACE * math.cos(t)) for t in np.linspace(a, b, 5)]
        out.append([middle[i]] + arc + [middle[(i + 1) % 9]])
        if i % 3 == 0:
            out.append([inner[0], middle[i], middle[(i + 1) % 9], middle[(i + 2) % 9]] if i < 6 else [inner[0], middle[6], middle[7], middle[8], middle[0]])
    return out


def splinter(skin, corners, middle, turn=None, at=(0, 0, 0), thick=0.03, face='bronze'):
    """A flat piece with an edge, about middle."""
    rows = np.eye(3) if turn is None else axis_turn(*turn)
    flat = np.array([(x - middle[0], 0.0, z - middle[1]) for x, z in corners])
    k = len(flat)
    for y, up, material in ((thick / 2, 1.0, face), (-thick / 2, -1.0, 'bronze')):
        points = np.concatenate([[flat.mean(0)], flat]) + [0, y, 0]
        faces = np.array([(0, 1 + i, 1 + (i + 1) % k) for i in range(k)])
        normals = np.tile([0.0, up, 0.0], (k + 1, 1))
        faces = turned_out(points, normals, faces)
        skin.add(material, 'root', points @ rows.T + at, faces, normals @ rows.T, points[:, [0, 2]] * 0.45, np.tile([1.0, 0.75, 0.0, 1], (k + 1, 1)))
    for i in range(k):
        a, b = flat[i], flat[(i + 1) % k]
        n = np.cross(b - a, [0, 1.0, 0])
        n = n / np.linalg.norm(n) * (1 if np.dot(n, a + b - 2 * flat.mean(0)) > 0 else -1)
        points = np.array([a + [0, thick / 2, 0], b + [0, thick / 2, 0], b - [0, thick / 2, 0], a - [0, thick / 2, 0]])
        normals = np.tile(n, (4, 1))
        faces = turned_out(points, normals, np.array([(0, 1, 2), (0, 2, 3)]))
        skin.add('bronze', 'root', points @ rows.T + at, faces, normals @ rows.T, points[:, :2] * 0.45, np.tile([1.0, 0.95, 0.0, 1], (4, 1)))


def broken(skin):
    """What is left in the rim, a few splinters that still hang in it, over the stone it was nailed to."""
    lathe(skin, 'stone', [(0.66, 0.0), (0.5, 0.012), (0.3, 0.004), (0.0, 0.014)], around=24, tint=0.12)
    for i, corners in enumerate(pieces()):
        middle = np.mean(corners, 0)
        if np.linalg.norm(middle) > 0.33 and i % 4 != 2:
            a = math.atan2(middle[0], middle[1])
            lean = 9 + 13 * ((i * 7) % 3)
            splinter(skin, [(x * 0.97, z * 0.97) for x, z in corners], middle, (-lean * math.cos(a), 0, lean * math.sin(a)), (middle[0] * 1.03, 0.055, middle[1] * 1.03))


def sword(skin, g):
    """Old and straight, for prayers more than for war."""
    long_, at = 1.06, 0.13
    k = 22
    z = -at - np.linspace(0, 1, k) * long_
    wide = 0.043 * (1 - 0.18 * np.linspace(0, 1, k)) * np.where(np.linspace(0, 1, k) > 0.90, np.sqrt(np.clip((1 - np.linspace(0, 1, k)) / 0.10, 0, 1)), 1)
    thick = 0.0115 * (1 - 0.3 * np.linspace(0, 1, k))
    for s in (1, -1):
        rows = []
        for y, x in ((1.0, 0.0), (0.62, 1.0), (0.22, 1.0), (0.13, 0.45), (-0.13, 0.45), (-0.22, 1.0), (-0.62, 1.0), (-1.0, 0.0)):
            rows.append(np.stack([s * x * thick, y * wide, z], 1))
        points = np.concatenate(rows)
        i = (np.arange(7)[:, None] * k + np.arange(k - 1)[None]).ravel()
        faces = np.concatenate([np.stack([i, i + k, i + 1], 1), np.stack([i + 1, i + k, i + k + 1], 1)])
        # each facet with its own normals, or steel looks like soap
        p = points[faces]
        n = np.cross(p[:, 1] - p[:, 0], p[:, 2] - p[:, 0])
        n = n * np.sign(n[:, :1] * s + 1e-12)
        keep = np.linalg.norm(n, axis=1) > 1e-10
        p, n = p[keep], n[keep]
        n = np.repeat(n / np.linalg.norm(n, axis=1, keepdims=True), 3, 0)
        p = p.reshape(-1, 3)
        faces = turned_out(p, n, np.arange(len(p)).reshape(-1, 3))
        skin.add('steel', 'root', p, faces, n, p[:, [2, 1]] * 0.9, np.tile([1.0, 0.75, 0.0, 1], (len(p), 1)))
        # the light in its groove
        line = np.stack([np.full(k - 4, s * 0.0062), np.zeros(k - 4), z[1:-3]], 1)
        w = 0.0055
        points = np.concatenate([line + [0, w, 0], line, line - [0, w, 0]])
        m = k - 4
        i = np.concatenate([np.arange(m - 1), np.arange(m - 1) + m])
        faces = np.concatenate([np.stack([i, i + m, i + 1], 1), np.stack([i + 1, i + m, i + m + 1], 1)])
        normals = np.tile([float(s), 0, 0], (3 * m, 1))
        uv = np.stack([np.tile(np.linspace(0, 1, m), 3), np.repeat([0.0, 0.5, 1.0], m)], 1)
        skin.add('edge', 'root', points, turned_out(points, normals, faces), normals, uv, np.tile([1.0, 1.0, 1.0, 1.0], (3 * m, 1)))
    # the guard: a small mirror's petals, set across
    a = np.linspace(0, 2 * math.pi, 33)
    ringed = np.stack([np.sin(a) * 0.052 * lobed(a), np.cos(a) * 0.098 * lobed(a)], 1)
    for za, zb, s in ((-0.128, -0.112, -1), (-0.112, -0.128, 1)):
        points = np.concatenate([[[0, 0, za]], np.column_stack([ringed, np.full(33, za)])])
        normals = np.tile([0.0, 0, float(s)], (34, 1))
        faces = turned_out(points, normals, np.array([(0, 1 + i, 2 + i) for i in range(32)]))
        skin.add('bronze', 'root', points, faces, normals, points[:, :2] * 1.2, np.tile([1.0, 0.7, 0.0, 1], (34, 1)))
    side = np.concatenate([np.column_stack([ringed, np.full(33, -0.128)]), np.column_stack([ringed, np.full(33, -0.112)])])
    normals = np.column_stack([np.tile(ringed / np.linalg.norm(ringed, axis=1, keepdims=True), (2, 1)), np.zeros(66)])
    i = np.arange(32)
    faces = turned_out(side, normals, np.concatenate([np.stack([i, i + 33, i + 1], 1), np.stack([i + 1, i + 33, i + 34], 1)]))
    skin.add('bronze', 'root', side, faces, normals, side[:, :2] * 1.2, np.tile([1.0, 0.9, 0.0, 1], (66, 1)))
    # the grip, bound with cord, and a ring with a tassel
    g.tube('wood', 'root', [(0, 0, -0.112), (0, 0, 0.03), (0, 0, 0.135)], [0.0165, 0.0185, 0.0165], sides=10, tint=0.1, along=2)
    t = np.linspace(0, 1, 90)
    g.tube('rope', 'root', np.stack([0.0205 * np.cos(t * 75), 0.0205 * np.sin(t * 75), -0.10 + 0.225 * t], 1), 0.0052, sides=5, tint=0.25, around=1, along=3, caps=False)
    b = np.linspace(0, 2 * math.pi, 21)
    g.tube('bronze', 'root', np.stack([0 * b, 0.030 * np.sin(b), 0.172 + 0.030 * np.cos(b)], 1), 0.0075, sides=7, tint=0.8, caps=False)
    for i in range(3):
        d = np.linspace(0, 1, 6)
        a = i * 2.1
        points, uv, colours = [], [], []
        for q in d:
            w = 0.010 + 0.014 * q
            c = np.array([0.012 * math.sin(a) * q, -0.03 - 0.20 * q, 0.19 + 0.02 * q * math.cos(a)])
            for s in (-1, 1):
                points.append(c + s * w * np.array([math.cos(a), 0, math.sin(a)]))
                uv.append((0.5 + s * 0.4, q))
                colours.append((1 - 0.4 * q, 0.5, q * 0.25, 1))
        faces = [f for j in range(5) for f in ((2 * j, 2 * j + 1, 2 * j + 3), (2 * j, 2 * j + 3, 2 * j + 2))]
        n = np.tile([-math.sin(a), 0.1, math.cos(a)], (12, 1))
        skin.add('tassel', 'root', points, faces, n, uv, colours)


def boulder(skin):
    form = lambda p: either(egg(p, (0, 0, 0), (0.47, 0.43, 0.45)), box(p, (0.06, 0.02, -0.03), (0.36, 0.34, 0.36), 0.12), 0.1) + 0.035 * noise(p, 0.3, 801)
    rock = Rock(form, (-0.55,) * 3, (0.55,) * 3, 0.52, 802, gap=0.012, uneven=0.02, tilt=0.05, grain=0.014, core=0.08, flat=0.03, edge=0.03)
    points, faces = fewer(*mesh(rock.far, (-0.55,) * 3, (0.55,) * 3, 0.026), 0.16)
    n = slope(rock.far, points, 0.01)
    _, cell, _, inner = rock.far(points, whole=True)
    open_ = shade(rock.far, points, n, (0.02, 0.05, 0.1))
    which, faces, uv = skin.boxed(points, faces, scale=0.75)
    moss = np.clip(0.75 * smooth_(noise(points, 0.35, 803)) * (n[:, 1] > -0.2) + 0.5 * inner, 0, 1)
    skin.add('stone', 'root', points[which], faces, n[which], uv, np.stack([open_, np.where(inner, 0, 0.2 + 0.6 * rock.tint[cell]), moss, np.ones(len(points))], 1)[which])


def smooth_(x):
    x = np.clip(x, 0, 1)
    return x * x * (3 - 2 * x)


def disc(skin):
    a = np.linspace(0, 2 * math.pi, 65)
    points = np.concatenate([[[0, 0, 0]], np.stack([0.5 * np.sin(a), 0 * a, 0.5 * np.cos(a)], 1)])
    normals = np.tile([0.0, 1, 0], (66, 1))
    faces = turned_out(points, normals, np.array([(0, 1 + i, 2 + i) for i in range(64)]))
    skin.add('shadow', 'root', points, faces, normals, points[:, [0, 2]], np.ones((66, 4)))


def face(skin):
    """The mirror's own side, a little domed."""
    q = np.linspace(0, 1, 9)
    lathe(skin, 'mirror', [(FACE * (1 - t), 0.045 + 0.02 * (1 - (1 - t) ** 2)) for t in q], around=64)


def wall(skin):
    """Two rings of soil thrown up, one block high and wide as they are made."""
    a = np.linspace(0, 2 * math.pi, 97)
    for r, top in ((0.5, 0.52), (0.485, 0.47)):
        points, normals, uv = [], [], []
        for y in (-0.05, 0.3, 0.65, 1.0):
            t = r + (top - r) * max(y, 0)
            points.append(np.stack([t * np.sin(a), np.full(97, y), t * np.cos(a)], 1))
            normals.append(np.stack([np.sin(a), np.full(97, 0.4), np.cos(a)], 1))
            uv.append(np.stack([a, np.full(97, y)], 1))
        points, normals, uv = (np.concatenate(x) for x in (points, normals, uv))
        i = (np.arange(3)[:, None] * 97 + np.arange(96)[None]).ravel()
        faces = np.concatenate([np.stack([i, i + 97, i + 1], 1), np.stack([i + 1, i + 97, i + 98], 1)])
        skin.add('wave', 'root', points, faces, normals, uv, np.ones((len(points), 4)))


def main():
    arguments = sys.argv[sys.argv.index('--') + 1:] if '--' in sys.argv else []
    bpy.ops.wm.read_factory_settings(use_empty=True)
    made = []

    def thing(name, *makers):
        skin = Skin(('root',), MATERIALS)
        g = Growth(skin, 4)
        for make in makers:
            make(skin, g) if make in (rim, sword) else make(skin)
        thing_ = skin.object(name)
        thing_.vertex_groups.clear()
        # only the materials it has
        used = sorted({p.material_index for p in thing_.data.polygons})
        kept = [thing_.data.materials[i] for i in used]
        index = np.empty(len(thing_.data.polygons), int)
        thing_.data.polygons.foreach_get('material_index', index)
        thing_.data.materials.clear()
        for material in kept:
            thing_.data.materials.append(material)
        thing_.data.polygons.foreach_set('material_index', np.searchsorted(used, index))
        made.append(thing_)
        print('LOOK', name, len(thing_.data.polygons), 'triangles')

    thing('mirror_rim', rim)
    thing('mirror_face', face)
    thing('mirror_shut', lambda skin: spokes(skin, 0.045), lambda skin: charm(skin, (0.0, 0.095, 0.0), 0.35), lambda skin: charm(skin, (0.05, 0.105, 0.02), -0.75, 0.98))
    thing('mirror_broken', broken)
    for i in range(5):
        thing(f'mirror_crack_{i}', lambda skin, i=i: crack(skin, i))
    for i, corners in enumerate(pieces()):
        thing(f'shard_{i}', lambda skin, corners=corners: splinter(skin, corners, np.mean(corners, 0)))
    thing('sword', sword)
    thing('boulder', boulder)
    thing('warning', disc)
    thing('ring', wall)
    if arguments and arguments[0] == 'blend':
        bpy.ops.wm.save_as_mainfile(filepath=arguments[1])
    glb.write(made, OUT)


main()
