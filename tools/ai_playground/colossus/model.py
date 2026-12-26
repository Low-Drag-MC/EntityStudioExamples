"""The giant whole: stones, what grows and hangs on them, one mesh on the table's bones."""
import json
import os

import numpy as np

import giant
import stones
from growth import BEARD, FERN, FLOWERS, GRASS, REED, Growth
from skin import Skin

HERE = os.path.dirname(os.path.abspath(__file__))
ASSETS = os.path.join(HERE, '..', '..', '..', 'src', 'main', 'resources_ai_playground', 'assets', 'es_examples_colossus')
BODY = json.load(open(os.path.join(ASSETS, 'colossus', 'body.json'), encoding='utf-8'))
MATERIALS = ('stone', 'wood', 'moss', 'leaf', 'bloom', 'red', 'rope', 'paper', 'glow')


def sides(entry):
    """An entry of the table for one side or both: (suffix, sign of x)."""
    return ((('.R', 1), ('.L', -1)) if entry.get('both') else (('', 1),))


def bones():
    return [bone['name'] + end for bone in BODY['bones'] for end, _ in sides(bone)]


def waist_rope(at, wide, deep, begin=0.0, points=72):
    """Round the hips, which are more of a box than a circle."""
    a = begin + np.linspace(0, 2 * np.pi, points)
    c, s = np.cos(a), np.sin(a)
    return np.stack([at[0] + wide * np.sign(c) * np.abs(c) ** 0.55, at[1] + 0.12 * np.cos(2 * a), at[2] + deep * np.sign(s) * np.abs(s) ** 0.55], 1)


def grown(skin):
    g = Growth(skin)
    for piece in BODY['pieces']:
        if piece['kind'] == 'moss':
            for end, s in sides(piece):
                g.pad(piece, end, s)

    # the holy rope: a ledge at the back
    g.rope('hips', waist_rope((0, 12.72, 0.12), 3.62, 2.28), 0.42)
    for x, z, out in ((-2.2, -2.75, (0, 0, -1)), (0.0, -2.8, (0, 0, -1)), (2.2, -2.75, (0, 0, -1)), (4.15, 0.1, (1, 0, 0)), (-4.15, 0.1, (-1, 0, 0)), (-2.6, 2.9, (0, 0, 1)), (2.6, 2.9, (0, 0, 1))):
        g.streamer('hips', (x, 12.5, z), out, 1.35)
    for x in (-1.1, 1.1):
        g.tube('rope', 'hips', [(x, 12.4, -2.7), (x, 11.6, -2.85), (x, 10.7, -2.9)], [0.13, 0.22, 0.34], sides=10, tint=0.7, along=0.5, around=3)

    # what is left of a shrine under the mirror on its back
    for i in range(6):
        g.slab('wood', 'chest', (0.72 + i * 0.555, 16.6, 3.0), (0.26, 0.09, 0.93 - 0.12 * (i % 2)), (0, 0, (-1) ** i * 0.8), tint=0.5 + 0.09 * i)
    for x in (0.75, 3.45):
        g.slab('wood', 'chest', (x, 16.38, 2.9), (0.13, 0.13, 1.0), tint=0.3)
        g.slab('wood', 'chest', (x, 15.85, 2.75), (0.1, 0.1, 0.78), (52, 0, 0), tint=0.3)
    for x, high in ((0.5, 0.95), (3.7, 0.62)):
        g.tube('red', 'chest', [(x, 16.5, 3.82), (x, 16.6 + high, 3.82)], [0.11, 0.10], sides=10, tint=0.5)
    g.slab('red', 'chest', (0.5, 17.35, 3.35), (0.06, 0.07, 0.55), (4, 0, 0), tint=0.6)

    g.gate('chest', (0, 20.05, 1.35))
    g.lantern('shoulder.R', (6.3, 20.98, 0.35))
    g.tree('shoulder.L', (-5.9, 20.85, 0.35))

    def looks_up(v, n, c):
        return (n[:, 1] > 0.75) & (c[:, 0] > 0.55)

    def steep(v, n, c):
        return (np.abs(n[:, 1]) < 0.45) & (c[:, 0] > 0.75)

    for bone, tufts, ferns, flowers, ivies in (('shoulder.L', 46, 9, 12, 12), ('shoulder.R', 46, 9, 12, 14), ('chest', 90, 12, 26, 34), ('hips', 20, 6, 0, 22),
                                               ('spine', 0, 0, 0, 18), ('head', 26, 0, 12, 6), ('foot.L', 26, 4, 4, 5), ('foot.R', 26, 4, 4, 5),
                                               ('forearm.L', 10, 3, 0, 14), ('forearm.R', 10, 3, 0, 14), ('upper_arm.L', 0, 0, 0, 9), ('upper_arm.R', 0, 0, 0, 9),
                                               ('thigh.L', 0, 0, 0, 10), ('thigh.R', 0, 0, 0, 10), ('shin.L', 6, 2, 0, 9), ('shin.R', 6, 2, 0, 9)):
        g.scatter([bone], tufts, looks_up, g.tuft(bone))
        g.scatter([bone], ferns, looks_up, g.tuft(bone, FERN, (0.45, 0.8)))
        g.scatter([bone], flowers, looks_up, g.tuft(bone, FLOWERS, (0.3, 0.45)))
        g.scatter([bone], ivies, steep, g.ivy(bone))

    for s in (1, -1):
        eye(skin, s)

    # brows and beard
    rng = np.random.default_rng(3)
    for s in (1, -1):
        for x in np.linspace(0.18, 1.55, 11):
            top = (s * x, 23.95 - 0.27 * x, -3.42)
            g.card('head', top, (s * 0.25, -1.0, -0.35), (1, 0, 0), rng.uniform(0.24, 0.42), 0.42, GRASS, (0, 0.4, -1), bend=0.05)
    for row, (y, z, count, long_) in enumerate(((20.75, -3.55, 13, 2.3), (20.95, -3.3, 14, 1.8), (21.25, -2.9, 12, 1.4))):
        for x in np.linspace(-1.15, 1.15, count):
            back = 0.75 * abs(x) ** 1.6
            length = long_ * (1.05 - 0.42 * abs(x)) * rng.uniform(0.85, 1.12)
            g.card('jaw', (x, y, z + back), (x * 0.16, -1.0, -0.10), (1, 0, 0.35 * x), length, 0.62, BEARD, (x * 0.5, 0.2, -1), bend=0.18, rows=4)
    for s in (1, -1):
        for i in range(7):
            # whiskers at the side of the nose
            g.card('head', (s * (0.35 + 0.13 * i), 21.72, -3.5 + 0.10 * i), (s * 0.45, -1.0, -0.1), (1, 0, s * 0.3), 1.35 - 0.06 * i, 0.5, BEARD, (s * 0.3, 0.2, -1), bend=0.12, rows=3)


def eye(skin, s):
    """What shines out of the dark under a brow. Its blue is nothing: the material takes it for an eye by that."""
    at, turn = np.array([s * 0.80, 22.98, -2.92]), np.radians(-13 * s)
    right, up = np.array([np.cos(turn), np.sin(turn), 0]), np.array([-np.sin(turn), np.cos(turn), 0])
    a = np.linspace(0, 2 * np.pi, 20, endpoint=False)
    # an almond, its outer corner lower
    x, y = np.cos(a) * 0.46, np.sin(a) * 0.19 * (1 - 0.45 * np.abs(np.cos(a)) ** 3)
    points = np.concatenate([[at + [0, 0, -0.07]], at + x[:, None] * right + y[:, None] * up])
    uv = np.concatenate([[[0.5, 0.5]], np.stack([0.5 + 0.5 * np.cos(a), 0.5 + 0.5 * np.sin(a)], 1)])
    faces = np.array([(0, 1 + i, 1 + (i + 1) % 20) for i in range(20)])
    p = points[faces[0]]
    if np.cross(p[1] - p[0], p[2] - p[0])[2] > 0:
        faces = faces[:, ::-1]
    skin.add('glow', 'head', points, faces, np.tile([0.0, 0, -1], (21, 1)), uv, np.tile([giant.FACE / 8, 1.0, 0.0, 1.0], (21, 1)))


def make(share=0.10, names=MATERIALS):
    skin = Skin(bones(), names)
    stones.lay(skin, share)
    grown(skin)
    return skin
