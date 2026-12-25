"""The ginger cat, asleep by the field: the only one here who could end the war, and who will not."""
import math

from mathutils import Vector

import mice  # noqa: F401, for its dyes
from kit import Quaternion, ball, between, dye, euler, flesh, lerp, near, paint, put, rings, spread, tube
from pieces import turned  # noqa: F401, its dyes

dye('coat', (0.600, 0.270, 0.075), rough=0.92, kind='skin', bump=0.7, scale=2.6, spotted=0.0, bands=(0.330, 0.092, 0.018))
dye('inner', (0.720, 0.360, 0.300), edge=(0.88, 0.58, 0.50), rough=0.8, bump=0.1)
dye('nosePink', (0.640, 0.220, 0.200), edge=(0.86, 0.46, 0.42), rough=0.35, bump=0.05)
dye('lid', (0.110, 0.035, 0.014), rough=0.7, bump=0.0)
dye('whisker', (0.900, 0.880, 0.830), rough=0.4, bump=0.0)
dye('collar', (0.045, 0.150, 0.330), vein=(0.03, 0.10, 0.24), edge=(0.24, 0.40, 0.62), rough=0.5, bump=0.1)

GINGER, DEEP, WHITE = (0.640, 0.300, 0.085), (0.370, 0.120, 0.026), (0.820, 0.740, 0.630)
LIE = 0.16  # how high it lies: in the cushion's hollow
HEAD = Vector((-0.62, -0.40, 0.62))
FACE = (6, -12, 34)  # chin on its paws, a little on its side, looking over the field


class Sleeper:
    """Bones: a root, the flank that breathes, the head with its ears, the tail."""
    height = 1.6

    def __init__(self):
        turn = euler(*FACE)
        ear = lambda s: (HEAD + turn @ Vector((s * 0.26, 0.02, 0.26)), HEAD + turn @ Vector((s * 0.36, 0.00, 0.60)), 'head')
        self.bones = {'root': ((0, 0, 0), (0, 0, 0.3), None), 'flank': ((0.35, 0.30, 0.50), (0.35, 0.30, 0.95), 'root'), 'head': ((-0.78, 0.02, 0.60), tuple(HEAD + Vector((-0.1, -0.4, 0.1))), 'root'),
                      'ear.L': ear(1), 'ear.R': ear(-1),
                      'tail1': (TAIL[0], TAIL[3], 'root'), 'tail2': (TAIL[3], TAIL[6], 'tail1'), 'tail3': (TAIL[6], TAIL[9], 'tail2')}

    def stance(self):
        return {'flank_p': (0, 0, 0), 'flank_r': (0, 0, 0), 'head_p': (0, 0, 0), 'head_r': (0, 0, 0), 'ear.L_r': (0, 0, 0), 'ear.R_r': (0, 0, 0), 'tail1_r': (0, 0, 0), 'tail2_r': (0, 0, 0), 'tail3_r': (0, 0, 0)}

    def pose(self, c):
        turned_ = lambda v: v if isinstance(v, Quaternion) else euler(*v)
        out = {b: (turned_(c[b + '_r']), None) for b in ('ear.L', 'ear.R', 'tail1', 'tail2', 'tail3')}
        for b in ('flank', 'head'):
            out[b] = (turned_(c[b + '_r']), Vector(c[b + '_p']))
        return out


TAIL = [(1.10, 0.36, 0.30), (1.28, 0.06, 0.24), (1.28, -0.34, 0.21), (1.08, -0.70, 0.20), (0.76, -0.94, 0.20), (0.38, -1.06, 0.20), (0.00, -1.10, 0.21), (-0.34, -1.12, 0.22), (-0.64, -1.16, 0.23), (-0.90, -1.22, 0.25)]
TAIL = [(x, y, z + LIE - 0.05) for x, y, z in TAIL]
BODY = Sleeper()


def banded(bm, colour, bands):
    """Painted, and with tiger bands: bands(place, normal) -> where in a band it is, how strong."""
    paint(bm, colour)
    own = bm.verts.layers.float_vector.get('Own') or bm.verts.layers.float_vector.new('Own')
    for v in bm.verts:
        v[own] = (*bands(v.co, v.normal), 0)
    return bm


def round_it(p):
    """Its back is a ring: how far round it a place is, and how far out."""
    return math.atan2(p.y - 0.05, p.x - 0.12), math.hypot(p.x - 0.12, p.y - 0.05)


def bands(p, n):
    a, out = round_it(p)
    return 12 * a, 0.92 * between(-0.35, 0.35, n.z) * between(0.32, 0.55, out) * between(0.22, 0.42, p.z)


def model(parts):
    up = LIE
    forms = [((0.58, 0.28, 0.46), (0.62, 0.62, 0.50)), ((0.16, 0.58, 0.46), (0.62, 0.54, 0.49)), ((-0.34, 0.50, 0.44), (0.56, 0.52, 0.46)), ((-0.70, 0.16, 0.40), (0.44, 0.46, 0.40)),
             ((0.78, -0.14, 0.34), (0.48, 0.48, 0.38)), ((0.52, -0.50, 0.18), (0.44, 0.22, 0.18)), ((-0.60, -0.10, 0.34), (0.34, 0.40, 0.32)), ((0.38, 0.46, 0.46), (0.62, 0.58, 0.50)), ((-0.08, 0.57, 0.45), (0.58, 0.52, 0.475)), ((-0.54, 0.36, 0.42), (0.50, 0.50, 0.43)), ((0.72, 0.08, 0.42), (0.54, 0.56, 0.44))]
    skin = [put(ball(*r, 30, 20), (x, y, z + up)) for (x, y, z), r in forms]
    # paws: one behind foot, two before under its chin
    skin.append(put(ball(0.24, 0.13, 0.12, 16, 12), (0.14, -0.66, 0.13 + up), (0, 0, 14)))
    for x, y, turn in ((-0.52, -0.74, 26), (-0.86, -0.62, 52)):
        skin.append(put(ball(0.17, 0.36, 0.13, 16, 12), (x, y, 0.14 + up), (0, 0, turn)))
    body, _ = flesh(skin, 0.036, 16, 6000)

    def breathing(p):
        far = math.dist((p.x * 0.8, p.y), (0.35 * 0.8, 0.36))
        w = between(0.95, 0.15, far) * between(0.35, 0.75, p.z)
        return {'flank': w, 'root': 1 - w}
    paws = lambda p: between(-0.52, -0.66, p.y) * (between(0.12, 0.0, p.x) if p.x > -0.2 else 1.0)
    parts.add(banded(body, lambda p, n: lerp(lerp(GINGER, WHITE, between(0.42, 0.18, p.z) * 0.8), WHITE, paws(p)), bands), 'coat', breathing, smooth=180)
    # ---- the head
    turn = euler(*FACE)
    whole = lambda bm: put(bm, HEAD, FACE)
    skull = [put(ball(0.43, 0.38, 0.36, 28, 20), (0, 0, 0.02)), put(ball(0.20, 0.17, 0.14, 18, 12), (0.11, -0.32, -0.08)), put(ball(0.20, 0.17, 0.14, 18, 12), (-0.11, -0.32, -0.08)), put(ball(0.15, 0.20, 0.13, 16, 12), (0, -0.28, 0.05)),
             put(ball(0.17, 0.14, 0.10, 16, 10), (0, -0.28, -0.20)), put(ball(0.24, 0.20, 0.20, 16, 12), (0.24, -0.10, -0.08)), put(ball(0.24, 0.20, 0.20, 16, 12), (-0.24, -0.10, -0.08))]
    face, _ = flesh(skull, 0.026, 5, 3600)

    def mask(p, n):
        snout = max(between(0.33, 0.24, math.dist((p.x, p.z * 1.2), (0, -0.16))) * between(-0.18, -0.30, p.y), between(-0.12, -0.24, p.z))
        blaze = between(0.055, 0.015, abs(p.x)) * between(-0.10, -0.30, p.y) * between(0.24, 0.10, p.z)
        return lerp(GINGER, WHITE, max(snout, 0.8 * blaze))

    def marks(p, n):
        """Three bars up the brow, some on its cheeks, and rings behind."""
        brow = between(0.13, 0.22, p.z) * between(0.12, 0.0, p.y) * between(0.19, 0.13, abs(p.x))
        cheek = between(0.25, 0.34, abs(p.x)) * between(0.2, 0.1, p.y) * between(0.16, 0.08, p.z)
        back = between(0.10, 0.18, p.y) * between(-0.2, 0.1, p.z)
        best = max((brow, p.x * 2 * math.pi / 0.105 + math.pi / 2), (cheek, (p.z + 0.35 * p.y) * 40), (back, p.y * 34))
        return best[1], best[0] * 0.9
    parts.add(whole(banded(face, mask, marks)), 'coat', 'head', smooth=180)
    parts.add(whole(put(ball(0.052, 0.034, 0.038, 12, 8), (0, -0.478, 0.012))), 'nosePink', 'head', smooth=80)
    for s in (1, -1):
        # eyes shut, content
        lid = [(s * x, y, z) for x, y, z in ((0.075, -0.372, 0.120), (0.115, -0.368, 0.092), (0.165, -0.345, 0.082), (0.215, -0.312, 0.092), (0.262, -0.262, 0.128))]
        parts.add(whole(tube([Vector(q) for q in lid], [0.008, 0.013, 0.015, 0.014, 0.007], 6)), 'lid', 'head', smooth=80)
        parts.add(whole(tube([(0, -0.478, -0.020), (0, -0.482, -0.070), (s * 0.060, -0.482, -0.112), (s * 0.130, -0.455, -0.100), (s * 0.170, -0.420, -0.070)], [0.008, 0.009, 0.009, 0.008, 0.004], 5)), 'lid', 'head', smooth=80)
        for i, (dz, dy) in enumerate(((0.10, -0.02), (0.02, 0.0), (-0.06, 0.02))):
            a = Vector((s * 0.200, -0.425, -0.060 + 0.030 * (1 - i)))
            parts.add(whole(tube([a, a + Vector((s * 0.22, -0.05 + dy, dz * 0.6 + 0.02)), a + Vector((s * 0.50, 0.02 + dy, dz * 1.4 - 0.05))], [0.008, 0.007, 0.002], 4)), 'whisker', 'head', smooth=80)
        # ears: hollow wedges
        ear = 'ear.L' if s > 0 else 'ear.R'
        base = [(s * 0.360, 0.080, 0.190), (s * 0.300, -0.130, 0.250), (s * 0.080, -0.060, 0.330), (s * 0.190, 0.120, 0.300)]
        tip = Vector((s * 0.375, 0.030, 0.620))
        c = sum((Vector(q) for q in base), Vector()) / 4
        ring = []
        for k in range(4):
            a, b = Vector(base[k]), Vector(base[(k + 1) % 4])
            for t in (0.0, 0.25, 0.5, 0.75):
                q = a.lerp(b, t)
                ring.append(q + (q - c).normalized() * 0.045 * math.sin(math.pi * t))
        loops = [[tip + (q - tip) * k + (q - c) * 0.16 * math.sin(math.pi * k) for q in ring] for k in (1.06, 0.80, 0.55, 0.30, 0.10, 0.02)]
        parts.add(whole(banded(rings(loops), lambda p, n: lerp(GINGER, DEEP, between(0.40, 0.60, p.z) * 0.6), lambda p, n: (0, 0))), 'coat', ear, smooth=120)
        a, b = Vector(base[1]), Vector(base[2])
        front = (a - b).cross(tip - (a + b) / 2) * -s
        front = front.normalized() if front.y < 0 else -front.normalized()
        rows = []
        for v in spread(0.10, 0.84, 6):
            l, r = a.lerp(tip, v), b.lerp(tip, v)
            m = (l + r) / 2
            rows.append([m + (q - m) * 0.70 + front * (0.034 * (1 - v) + 0.022) + (q - c) * 0.10 for q in (l, m, r)])
        import bmesh
        bm = bmesh.new()
        grid = [[bm.verts.new(q) for q in row] for row in rows]
        for low, high in zip(grid, grid[1:]):
            for i in range(2):
                bm.faces.new((low[i], low[i + 1], high[i + 1], high[i]))
        bm.normal_update()
        if sum((f.normal for f in bm.faces), Vector()).dot(front) < 0:
            bmesh.ops.reverse_faces(bm, faces=bm.faces)
        parts.add(whole(bm), 'inner', ear, smooth=80, open_=True)
    # ---- the tail, and the collar
    of = near({'tail1': (TAIL[0], TAIL[3], 0.05), 'tail2': (TAIL[3], TAIL[6], 0.05), 'tail3': (TAIL[6], TAIL[9], 0.05)}, 0.09)
    fine = []
    for i in range(len(TAIL) - 1):
        a, b, c, d = (Vector(TAIL[max(0, min(len(TAIL) - 1, i + k))]) for k in (-1, 0, 1, 2))
        for j in range(4):
            t = j / 4
            fine.append(0.5 * ((2 * b) + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t ** 3))
    fine.append(Vector(TAIL[-1]))
    n = len(fine)
    radii = [0.165 * (1 - 0.30 * (i / (n - 1)) ** 2) if i < n - 5 else 0.118 * math.sqrt(max(0.02, 1 - ((i - (n - 6)) / 5.2) ** 2)) for i in range(n)]
    long = [0.0]
    for a, b in zip(fine, fine[1:]):
        long.append(long[-1] + (b - a).length)

    def nearest(p):
        return min(range(n), key=lambda k: (fine[k] - p).length)
    parts.add(banded(tube(fine, radii, 14), lambda p, normal: lerp(GINGER, WHITE, between(long[-1] - 0.30, long[-1] - 0.24, long[nearest(p)])),
                     lambda p, normal: (long[nearest(p)] * 16, 0.92 * between(long[-1] - 0.24, long[-1] - 0.34, long[nearest(p)]))), 'coat', of, smooth=80)
    c = Vector((-0.735, 0.000, 0.560))
    way = (HEAD - Vector((-0.78, 0.25, 0.52))).normalized()
    side = way.cross(Vector((0, 0, 1))).normalized()
    over = side.cross(way)
    loop = [c + side * 0.415 * math.cos(a) + over * 0.385 * math.sin(a) for a in spread(0, 2 * math.pi, 33)]
    parts.add(tube(loop, 0.050, 7, flat=0.8), 'collar', 'head', smooth=80)
    bell = c - over * 0.10 + side * 0.44
    parts.add(put(ball(0.085, n=16, m=12), bell), 'gold', 'head', smooth=80)
