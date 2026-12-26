"""The General: a covered jar three times as tall as a man, its lid a helmet. It has been mended twice and will not be a third time."""
import math

import bmesh
from mathutils import Matrix, Vector

import kit
from body import Human
from kit import ball, box, curved, dye, glazed, lathe, place, put, rings, spun, tube
from vase import at_x, ring, rivets  # and the looks of china

SIZE = 4.6
BODY = Human(hip=1.42, hip_x=0.46, knee=0.86, ankle=0.30, waist=1.55, chest=1.95, neck=3.40, head=3.52, top=4.6, shoulder_x=1.36, shoulder=2.92, elbow=2.12, wrist=1.30, fist=0.32, clav=0.85,
             extra=(('lid', (0, 0, 3.90), (0, 0, 4.48), 'head'), ('plume1', (0, 0.05, 4.70), (0, 0.28, 4.62), 'lid'), ('plume2', (0, 0.28, 4.62), (0, 0.46, 4.36), 'plume1'),
                    ('plume3', (0, 0.46, 4.36), (0, 0.54, 4.04), 'plume2')))
SHAPES = {}
BROKEN = {'body': (('chest', 'waist'), 18), 'lid': (('lid',), 6), 'head': (('head', 'neck'), 1), 'hips': (('hips',), 4), 'plume': (('plume1', 'plume2', 'plume3'), 1),
          **{part + side: (tuple(b + '.' + side for b in bones), count) for side in 'LR'
             for part, bones, count in (('arm', ('uarm', 'clav'), 2), ('fore', ('farm',), 2), ('hand', ('hand',), 3), ('thigh', ('thigh',), 1), ('shin', ('shin',), 2), ('foot', ('foot',), 2))}}

HITS = (((0.75, -0.62, 2.75), 1.35), ((-0.70, -0.70, 2.05), 1.45), ((0.0, 0.95, 2.6), 3.2))
for name in ('urn', 'dome', 'limb', 'pot', 'cup'):
    kit.LOOKS['great_' + name] = dict(kit.LOOKS[name], hits=HITS, shade=0.9)
dye('silk', (0.62, 0.028, 0.022), vein=(0.34, 0.012, 0.012), edge=(0.90, 0.16, 0.08), dirt=(0.12, 0.004, 0.006), rough=0.62, kind='cloth', scale=0.35, bump=0.25)
dye('label', (0.9, 0.85, 0.7), kind='paper', sheet='label', rough=0.8, bump=0.12, wear=0.0, dirt=(0.4, 0.3, 0.2))
dye('smoke', (0.012, 0.010, 0.010), rough=0.95, wear=0.0)

WALL = curved([(0.700, 3.500), (0.735, 3.505), (0.745, 3.470), (0.690, 3.420), (0.640, 3.360), (0.660, 3.290), (0.900, 3.190), (1.110, 2.980), (1.200, 2.700), (1.170, 2.400), (1.040, 2.080), (0.880, 1.800),
               (0.780, 1.600), (0.765, 1.480)], 4)


def outside(z):
    for (r0, z0), (r1, z1) in zip(WALL[8:], WALL[9:]):
        if z1 <= z <= z0:
            return r1 + (r0 - r1) * (z - z1) / (z0 - z1)
    return WALL[-1][0]


def sticker(centre, wide, high, turned, lift=0.006, cols=14, rows=10):
    """Paper on the belly's front, a corner of it come off."""
    bm = bmesh.new()
    own = bm.verts.layers.float_vector.new('Own')
    grid = []
    for r in range(rows + 1):
        row = []
        for c in range(cols + 1):
            u, v = c / cols, r / rows
            x, z = (u - 0.5) * wide, (v - 0.5) * high
            x, z = x * math.cos(turned) - z * math.sin(turned), x * math.sin(turned) + z * math.cos(turned)
            z += centre
            deep = outside(z) + lift
            a = x / deep
            peel = max(0.0, (u + v) - 1.62) ** 1.6 * 0.9
            row.append(bm.verts.new((math.sin(a) * (deep + peel), -math.cos(a) * (deep + peel), z - 0.25 * peel)))
            row[-1][own] = (u, v, 0)
        grid.append(row)
    for r in range(rows):
        for c in range(cols):
            bm.faces.new((grid[r][c], grid[r][c + 1], grid[r + 1][c + 1], grid[r + 1][c]))
    # torn at its edges, and where the corner is gone
    import random
    rng = random.Random(3)
    for r, row in enumerate(grid):
        for c, v in enumerate(row):
            if r in (0, rows) or c in (0, cols):
                v.co.x += rng.uniform(-0.012, 0.012)
                v.co.z += rng.uniform(-0.012, 0.012)
    bmesh.ops.delete(bm, geom=[f for f in bm.faces if sum(v[own].x + v[own].y for v in f.verts) / len(f.verts) > 1.92], context='FACES')
    return bm


def model(parts):
    parts.add(spun(WALL, 72, sheet=(0.0, 0.995)), 'great_urn', 'chest')
    parts.add(lathe([(0.0, 1.44), (0.60, 1.44), (0.765, 1.480)], 48), 'biscuit', 'chest')
    parts.add(ring(1.49, 0.775, 0.045, 0.050, 56), 'brass', 'chest')
    parts.add(ring(3.325, 0.655, 0.040, 0.040, 48), 'brass', 'chest')
    parts.add(lathe(curved([(0.0, 3.05), (0.50, 3.08), (0.60, 3.30), (0.70, 3.500)], 3), 40), 'smoke', 'chest')
    parts.add(sticker(2.62, 1.14, 0.76, math.radians(-7)), 'label', 'chest', smooth=180, open_=True)
    # two lions' rings on the shoulders, behind the arms
    for s in (1, -1):
        for a in (math.radians(-52), math.radians(52)):
            z, r = 3.06, 1.05
            at = Matrix.Translation((s * r * math.cos(a), r * math.sin(a), z)) @ Matrix.Rotation(math.atan2(math.sin(a), s * math.cos(a)), 4, 'Z') @ Matrix.Rotation(math.radians(52), 4, 'Y')
            parts.add(kit.moved(lathe(curved([(0.13, -0.02), (0.14, 0.02), (0.09, 0.07), (0.045, 0.10), (0.0, 0.11)], 2), 20), at), 'brass', 'chest')
            loop = [at @ Vector((0.05 + 0.13 * (1 - math.cos(b)), 0.125 * math.sin(b), 0.085 - 0.02 * (1 - math.cos(b)))) for b in (2 * math.pi * i / 20 for i in range(21))]
            parts.add(tube(loop, 0.022, 8), 'gold', 'chest')
    # hips
    parts.add(lathe([(0.34, 1.20), (0.36, 1.25), (0.36, 1.44), (0.32, 1.46)], 28), 'iron', 'waist')
    hips = curved([(0.0, 1.46), (0.30, 1.45), (0.60, 1.40), (0.76, 1.26), (0.80, 1.10), (0.81, 1.06), (0.76, 1.05), (0.70, 1.12), (0.55, 1.24), (0.0, 1.28)], 3)
    parts.add(spun(hips, 48, sheet=(1.0, 0.0), repeat=2), 'great_cup', 'hips')
    # its head is a lantern, and two eyes burn in it
    parts.add(lathe(curved([(0.30, 3.30), (0.44, 3.40), (0.52, 3.54), (0.54, 3.74), (0.49, 3.98), (0.30, 4.10)], 3), 40), 'iron', 'head')
    parts.add(ring(3.505, 0.505, 0.030, 0.030, 40), 'brass', 'head')
    for s in (1, -1):
        turn = place((0, 0, 3.705), (0, 0, s * 25))
        parts.add(kit.moved(put(lathe(curved([(0.170, 0.0), (0.178, 0.050), (0.150, 0.086), (0.122, 0.080), (0.118, 0.045), (0.0, 0.045)], 1), 28), (0, -0.485, 0), (90, 0, 0)), turn), 'brass', 'head')
        parts.add(kit.moved(put(ball(0.122, 0.122, 0.055, 22, 9), (0, -0.535, 0), (90, 0, 0)), turn), 'eye', 'head')
        parts.add(kit.moved(put(ball(0.046, 0.046, 0.030, 14, 6), (0, -0.578, 0.0), (90, 0, 0)), turn), 'pupil', 'head')
        # a scowl
        brow = kit.box(0.40, 0.10, 0.055)
        parts.add(kit.moved(put(brow, (s * 0.01, -0.555, 0.108), (0, s * 17, 0)), turn), 'brass', 'head', bevel=0.012)
    parts.add(put(box(0.075, 0.10, 0.26), (0, -0.52, 3.56)), 'brass', 'head', bevel=0.014)
    # the lid is a helmet
    lid = curved([(0.0, 4.420), (0.16, 4.410), (0.40, 4.340), (0.66, 4.180), (0.84, 3.960), (0.885, 3.820), (0.900, 3.780), (0.960, 3.745), (0.985, 3.720)], 3)
    under = curved([(0.985, 3.720), (0.960, 3.700), (0.85, 3.745), (0.80, 3.92), (0.62, 4.12), (0.36, 4.26), (0.0, 4.32)], 3)
    tip = Matrix.Translation((0, 0.02, 3.90)) @ Matrix.Rotation(math.radians(5), 4, 'X') @ Matrix.Translation((0, 0, -3.72))
    parts.add(kit.moved(spun(lid, 60, sheet=(0.10, 1.0)), tip), 'great_dome', 'lid')
    parts.add(kit.moved(lathe(under, 48), tip), 'white', 'lid')
    parts.add(kit.moved(lathe([(0.10, 3.80), (0.12, 4.20), (0.16, 4.32)], 16), tip), 'iron', 'lid')
    parts.add(kit.moved(lathe(curved([(0.0, 4.640), (0.055, 4.630), (0.090, 4.570), (0.070, 4.500), (0.045, 4.475), (0.090, 4.450), (0.170, 4.420), (0.18, 4.395)], 2), 24), tip), 'gold', 'lid')
    # its brow plate, and two plates over the ears
    plate = kit.shell(lambda u, v: ((0.965 + 0.05 * (3.90 - v)) * math.sin(math.radians(u)), -(0.965 + 0.05 * (3.90 - v)) * math.cos(math.radians(u)),
                                    v + 0.10 * math.cos(math.radians(u * 4.5)) * (1 if v > 3.85 else 0.2)), kit.spread(-26, 26, 13), kit.spread(3.735, 3.93, 4), 0.035)
    parts.add(kit.moved(plate, tip), 'brass', 'lid', bevel=0.006)
    parts.add(kit.moved(put(ball(0.075, 0.075, 0.05, 16, 7), (0, -0.985, 3.90), (90, 0, 0)), tip), 'ruby', 'lid')
    # a plume of red silk
    line = [Vector(p) for p in ((0, 0.03, 4.79), (0, 0.14, 4.84), (0, 0.30, 4.74), (0, 0.45, 4.56), (0, 0.55, 4.36), (0, 0.62, 4.16), (0, 0.66, 3.96), (0, 0.67, 3.78))]
    hold = kit.chain(('lid', 'plume1', 'plume2', 'plume3'), (0, 1, 2, 3))
    def hair(p):
        t = min(range(len(line)), key=lambda i: (line[i] - p).length)
        return [{'plume1': 1.0}, {'plume1': 1.0}, {'plume1': 1.0}, {'plume1': 0.45, 'plume2': 0.55}, {'plume2': 1.0}, {'plume2': 0.45, 'plume3': 0.55}, {'plume3': 1.0}, {'plume3': 1.0}][t]
    parts.add(tube(line, [0.035, 0.050, 0.085, 0.115, 0.130, 0.125, 0.095, 0.02], 10), 'silk', hair, smooth=80)
    for k in range(9):
        a = 2 * math.pi * k / 9
        wild = [p + Vector((math.cos(a), 0.6 * math.sin(a), 0.4 * math.sin(a))) * (0.02 + 0.115 * math.sin(math.pi * min(1, (i + 0.6) / 7.5))) + Vector((0, 0, -0.05 * (k % 3) * (i / 7))) for i, p in enumerate(line)]
        parts.add(tube(wild, [0.016, 0.026, 0.036, 0.040, 0.040, 0.034, 0.024, 0.006], 6), 'silk', hair, smooth=80)
    # arms
    for s, side in ((1, '.L'), (-1, '.R')):
        x = s * BODY.m['shoulder_x']
        parts.add(tube([(s * 0.98, 0, 2.92), (s * 1.15, 0, 2.95), (x, 0, 2.92)], 0.10, 14), 'iron', 'clav' + side)
        parts.add(put(lathe(curved([(0.21, 0.0), (0.26, 0.03), (0.23, 0.09), (0.15, 0.13), (0.11, 0.20)], 2), 28), (s * 1.06, 0, 2.92), (0, s * 90, 0)), 'brass', 'chest')
        parts.add(put(ball(0.25, 0.25, 0.25, 24, 14), (x, 0, 2.92)), 'brass', 'uarm' + side)
        pad = curved([(0.0, 0.40), (0.13, 0.39), (0.28, 0.31), (0.39, 0.16), (0.43, -0.04), (0.445, -0.06), (0.41, -0.07), (0.34, 0.14), (0.20, 0.28), (0.0, 0.32)], 3)
        parts.add(put(spun(pad, 40, sheet=(1.0, 0.1), repeat=2), (x + s * 0.05, 0, 2.95), (0, s * 26, 0)), 'great_cup', 'uarm' + side)
        parts.add(at_x(lathe([(0.075, 2.12), (0.075, 2.9)], 14), x), 'iron', 'uarm' + side)
        from vase import segment
        parts.add(at_x(spun(segment(2.700, 2.270, 0.235, 0.72, 0.72), 32, repeat=2), x), 'great_limb', 'uarm' + side)
        parts.add(put(ball(0.185, 0.185, 0.185, 22, 12), (x, 0, 2.12)), 'brass', 'farm' + side)
        parts.add(at_x(lathe([(0.08, 1.28), (0.08, 2.1)], 14), x), 'iron', 'farm' + side)
        parts.add(at_x(spun(segment(1.985, 1.400, 0.315, 0.60, 0.60), 36, repeat=2), x), 'great_limb', 'farm' + side)
        # a fist: a round pot, bound with brass, its foot ring to strike with
        parts.add(put(ball(0.155, 0.155, 0.155, 18, 10), (x, 0, 1.30)), 'brass', 'hand' + side)
        fist = curved([(0.16, 1.225), (0.20, 1.215), (0.31, 1.150), (0.395, 1.000), (0.400, 0.900), (0.350, 0.760), (0.270, 0.690)], 3)
        parts.add(at_x(spun(fist, 44), x), 'great_pot', 'hand' + side)
        parts.add(at_x(ring(1.205, 0.185, 0.040, 0.045, 32), x), 'brass', 'hand' + side)
        parts.add(at_x(lathe(curved([(0.265, 0.700), (0.315, 0.690), (0.320, 0.640), (0.290, 0.600), (0.235, 0.600), (0.215, 0.660), (0.0, 0.665)], 2), 32), x), 'brass', 'hand' + side)
        for k in range(8):
            a = 2 * math.pi * k / 8
            parts.add(put(ball(0.034, 0.034, 0.034, 9, 5), (x + 0.318 * math.cos(a), 0.318 * math.sin(a), 0.665)), 'iron', 'hand' + side)
    # legs, stout as an elephant's
    for s, side in ((1, '.L'), (-1, '.R')):
        x = s * BODY.m['hip_x']
        parts.add(at_x(lathe([(0.11, 0.86), (0.11, 1.40)], 16), x), 'iron', 'thigh' + side)
        parts.add(put(ball(0.20, 0.20, 0.20, 20, 11), (x, 0, 1.17)), 'brass', 'thigh' + side)
        parts.add(at_x(spun(segment(1.130, 0.930, 0.290, 0.80, 0.78, 0.45), 36, repeat=2), x), 'great_limb', 'thigh' + side)
        parts.add(put(ball(0.205, 0.205, 0.205, 20, 11), (x, 0, 0.86)), 'brass', 'shin' + side)
        shin = curved([(0.15, 0.80), (0.20, 0.785), (0.30, 0.70), (0.335, 0.58), (0.31, 0.45), (0.26, 0.36), (0.24, 0.32)], 3)
        parts.add(at_x(spun(shin, 40, repeat=2), x), 'great_limb', 'shin' + side)
        parts.add(at_x(ring(0.335, 0.245, 0.035, 0.040, 32), x), 'brass', 'shin' + side)
        parts.add(put(ball(0.19, 0.19, 0.17, 18, 10), (x, 0, 0.29)), 'iron', 'foot' + side)
        foot = curved([(0.18, 0.255), (0.24, 0.250), (0.34, 0.190), (0.385, 0.100), (0.390, 0.040), (0.36, 0.0), (0.0, 0.0)], 3)
        parts.add(kit.moved(spun(foot, 40, sheet=(1.0, 0.2), repeat=2), Matrix.Translation((x, -0.05, 0)) @ Matrix.Diagonal((1, 1.14, 1, 1))), 'great_cup', 'foot' + side)
        for k in (-1, 0, 1):
            a = math.radians(-90 + 34 * k)
            toe = curved([(0.0, 0.17), (0.05, 0.165), (0.085, 0.11), (0.09, 0.03), (0.08, 0.0), (0.0, 0.0)], 2)
            parts.add(put(lathe(toe, 16), (x + 0.385 * math.cos(a), -0.05 + 0.44 * math.sin(a), 0)), 'brass', 'foot' + side)
