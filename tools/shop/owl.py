"""The shopkeeper: an eagle owl two blocks tall. A ball of feathers on short legs, wings that end in three long feathers it
uses as fingers, a canvas apron, sleeve garters, a bow tie and half-moon spectacles it looks over.

Every feather is a petal of its own, rooted in the skin and hung from one bone. The same model is built three times, as it
stands, puffed up and drawn thin, for the two shapes its feathers can take.
"""
import math

import bmesh
from mathutils import Matrix, Vector

from body import Human
from kit import (between, dye, ball, chain, lathe, loft, place, rings, shell, slab, spread, toward, tube)

# the shapes its feathers can take, beside how it stands
SHAPES = ('puff', 'slim', 'pupil1', 'pupil2')
FINGERS = ('1', '2', '3')
EYE = Vector((0.168, -0.335, 1.560))
EYE_R = 0.122
SHOULDER, ELBOW, WRIST = 1.17, 0.84, 0.50
WING_X = 0.47


def _bones():
    extra = [
        ('tail', (0, 0.36, 0.42), (0, 0.72, 0.20), 'hips'),
        ('apron1', (0, -0.44, 0.62), (0, -0.47, 0.42), 'hips'),
        ('apron2', (0, -0.47, 0.42), (0, -0.46, 0.20), 'apron1'),
        ('bow', (0, -0.36, 1.18), (0, -0.44, 1.18), 'chest'),
        ('beak', (0, -0.38, 1.455), (0, -0.50, 1.40), 'head'),
        ('specs', (0, -0.43, 1.47), (0, -0.52, 1.47), 'head'),
        # what it carries, between its wings
        ('held', (0, -0.62, 0.86), (0, -0.80, 0.86), 'chest'),
    ]
    for side, s in (('.L', 1), ('.R', -1)):
        x, wing = s * EYE.x, s * WING_X
        extra += [
            ('tuft' + side, (s * 0.22, -0.20, 1.80), (s * 0.40, -0.10, 2.20), 'head'),
            ('brow' + side, (s * 0.04, -0.42, 1.55), (s * 0.20, -0.33, 1.74), 'head'),
            ('lidU' + side, (x, EYE.y, EYE.z), (x, EYE.y, EYE.z + 0.12), 'head'),
            ('lidD' + side, (x, EYE.y, EYE.z), (x, EYE.y, EYE.z - 0.12), 'head'),
            ('pupil' + side, (x, EYE.y, EYE.z), (x, EYE.y, EYE.z + 0.06), 'head'),
            ('ter' + side, (wing, 0.06, SHOULDER - 0.10), (wing, 0.16, ELBOW - 0.10), 'uarm' + side),
            ('sec' + side, (wing, 0.05, ELBOW - 0.02), (wing, 0.16, WRIST - 0.05), 'farm' + side),
            ('thumb' + side, (wing - s * 0.01, -0.06, WRIST - 0.01), (wing - s * 0.03, -0.13, WRIST - 0.15), 'hand' + side),
            ('toes' + side, (s * 0.17, -0.08, 0.05), (s * 0.18, -0.24, 0.03), 'foot' + side),
            ('heel' + side, (s * 0.17, 0.03, 0.05), (s * 0.17, 0.15, 0.03), 'foot' + side),
        ]
        for i, f in enumerate(FINGERS):
            y = -0.045 + 0.05 * i
            extra += [
                (f'fin{f}a' + side, (wing, y, WRIST - 0.07), (wing, y + 0.015 * i, WRIST - 0.27), 'hand' + side),
                (f'fin{f}b' + side, (wing, y + 0.015 * i, WRIST - 0.27), (wing, y + 0.03 * i, WRIST - 0.50), f'fin{f}a' + side),
            ]
    return extra


BODY = Human(hip=0.44, hip_x=0.18, knee=0.28, ankle=0.10, waist=0.60, chest=0.84, neck=1.28, head=1.32, top=1.92,
             shoulder_x=WING_X, shoulder=SHOULDER, elbow=ELBOW, wrist=WRIST, fist=0.08, clav=0.22, extra=_bones())

# ---- colours, linear

TAWNY, UMBER, CREAM, SOOT = (0.36, 0.190, 0.078), (0.050, 0.024, 0.012), (0.80, 0.62, 0.40), (0.020, 0.012, 0.009)
dye('skin', (0.17, 0.090, 0.042), rough=0.95, bump=0.1)
dye('back', TAWNY, vein=UMBER, edge=(0.60, 0.38, 0.19), dirt=(0.09, 0.045, 0.02), rough=0.82, kind='feather', bars=1.6, barred=0.75, rim=0.65)
dye('front', CREAM, vein=(0.17, 0.075, 0.028), edge=(0.93, 0.80, 0.60), dirt=(0.34, 0.20, 0.10), rough=0.85, kind='feather', streak=0.20,
    bars=2.0, barred=0.16, rim=0.35)
dye('throat', (0.92, 0.86, 0.76), vein=(0.60, 0.45, 0.30), edge=(1.0, 0.97, 0.92), dirt=(0.45, 0.33, 0.22), rough=0.9, kind='feather', rim=0.3)
dye('face', (0.60, 0.40, 0.22), vein=(0.22, 0.11, 0.05), edge=(0.80, 0.62, 0.42), dirt=(0.15, 0.075, 0.035), rough=0.9, kind='feather',
    streak=0.10, rim=0.35)
dye('ring', SOOT, vein=(0.10, 0.05, 0.025), edge=(0.085, 0.045, 0.025), rough=0.85, kind='feather', rim=0.4)
dye('brow', (0.86, 0.78, 0.66), vein=(0.30, 0.18, 0.09), edge=(0.98, 0.94, 0.86), dirt=(0.40, 0.28, 0.18), rough=0.9, kind='feather', streak=0.12)
dye('quill', (0.33, 0.170, 0.070), vein=(0.045, 0.022, 0.012), edge=(0.62, 0.42, 0.23), dirt=(0.10, 0.05, 0.022), rough=0.72, kind='feather',
    bars=3.0, barred=0.92, rim=0.5)
dye('tuft', (0.055, 0.028, 0.015), vein=(0.01, 0.006, 0.004), edge=(0.42, 0.24, 0.11), rough=0.85, kind='feather', rim=0.75)
dye('down', (0.70, 0.51, 0.31), vein=(0.34, 0.19, 0.09), edge=(0.86, 0.72, 0.52), dirt=(0.28, 0.16, 0.08), rough=0.95, kind='feather',
    bars=1.2, barred=0.4, rim=0.4)
dye('horn', (0.030, 0.026, 0.026), edge=(0.22, 0.19, 0.17), rough=0.32, bump=0.10)
dye('mouth', (0.45, 0.10, 0.09), rough=0.6, bump=0.05, clear=True)
dye('iris', (0.95, 0.30, 0.015), vein=(0.62, 0.11, 0.004), edge=(1.0, 0.62, 0.05), dirt=(0.012, 0.006, 0.004), rough=0.10, kind='eye', glow=0.10, clear=True)
dye('black', (0.004, 0.004, 0.005), edge=(0.01, 0.01, 0.012), rough=0.08, bump=0.0, clear=True)
dye('spark', (1.0, 1.0, 1.0), rough=0.2, kind='glow', glow=0.8, clear=True)
dye('lid', (0.42, 0.24, 0.115), vein=(0.20, 0.10, 0.045), edge=(0.055, 0.03, 0.018), rough=0.85, bump=0.3, scale=5.0, clear=True)
dye('canvas', (0.075, 0.150, 0.105), vein=(0.035, 0.080, 0.055), edge=(0.22, 0.33, 0.25), dirt=(0.018, 0.038, 0.028), rough=0.86, kind='cloth',
    scale=1.0, bump=0.22)
dye('leather', (0.23, 0.095, 0.038), edge=(0.48, 0.25, 0.12), dirt=(0.05, 0.02, 0.008), rough=0.55, bump=0.2, scale=3.0)
dye('brass', (0.88, 0.58, 0.20), vein=(0.62, 0.36, 0.10), edge=(1.0, 0.84, 0.50), dirt=(0.22, 0.12, 0.04), rough=0.28, metal=1.0, bump=0.06)
dye('silk', (0.45, 0.030, 0.045), vein=(0.26, 0.012, 0.02), edge=(0.72, 0.14, 0.13), dirt=(0.12, 0.006, 0.012), rough=0.5, kind='spots',
    period=26.0, bump=0.1)
dye('garter', (0.50, 0.035, 0.045), edge=(0.75, 0.16, 0.14), rough=0.6, kind='cloth', scale=1.6)
dye('pencil', (0.92, 0.52, 0.06), edge=(1.0, 0.72, 0.25), rough=0.45, bump=0.05)
dye('lead', (0.03, 0.03, 0.035), rough=0.4, bump=0.0)
dye('chalk', (0.80, 0.72, 0.58), rough=0.8)

# ---- feathers


def petal(parts, root, along, out, long, wide, material, bone, mine, lift=0.10, curl=0.0, point=0.55, cup=0.18, rows=4, cols=3):
    """One feather: from root it runs along, its outer side towards out. lift turns its tip away from the body, curl bends
    it back in; point is where along it is widest."""
    root, along = Vector(root), Vector(along).normalized()
    out = Vector(out)
    out = (out - along * out.dot(along)).normalized()
    side = out.cross(along)
    bm = bmesh.new()
    own = bm.verts.layers.float_vector.new('Own')
    grid = []
    for r in range(rows + 1):
        t = r / rows
        # an egg with its broad end at the tip's side
        half = wide / 2 * (math.sin(math.pi * min(1.0, t / point) / 2) ** 0.7 if t < point
                           else math.sqrt(max(0.0, 1 - ((t - point) / (1 - point)) ** 2.4)))
        half = max(half, wide * (0.16 if r == 0 else 0.05))
        height = lift * long * t - curl * long * t * t
        row = []
        for c in range(cols):
            u = 2 * c / (cols - 1) - 1
            p = root + along * (long * t) + out * (height + cup * half * (1 - u * u)) + side * (u * half)
            v = bm.verts.new(p)
            v[own] = Vector((u, t, mine))
            row.append(v)
        grid.append(row)
    for r in range(rows):
        for c in range(cols - 1):
            bm.faces.new((grid[r][c], grid[r + 1][c], grid[r + 1][c + 1], grid[r][c + 1]))
    parts.add(bm, material, bone, smooth=180, open_=True)


class Plumage:
    """Rows of feathers over a surface of revolution-like skin."""

    def __init__(self, parts, rng):
        self.parts, self.rng = parts, rng

    def row(self, skin, z, count, long, wide, material_of, bone_of, lift, turn=0.0, keep=None, droop=None, start=0.0, rest=None):
        """skin(angle, z) -> place; angle 0 its left, -90 its front. material_of and bone_of are asked at each root;
        which feathers there are is asked of the skin at rest, so that every shape has the same ones."""
        for i in range(count):
            a = 2 * math.pi * (i + start) / count + self.rng.uniform(-0.05, 0.05)
            h = z + self.rng.uniform(-0.012, 0.012)
            p = skin(a, h)
            if keep and not keep(a, rest(a, h) if rest else p):
                continue
            e = 1e-2
            du, dz = skin(a + e, h) - skin(a - e, h), skin(a, h + e) - skin(a, h - e)
            out = du.cross(dz).normalized()
            down = (-dz).normalized()
            if droop:
                down = droop(a, p, down, out)
            material = material_of(a, p)
            if material is None:
                continue
            k = self.rng.uniform(0.92, 1.10)
            petal(self.parts, p - out * 0.012, down, out, long * k, wide * k, material, bone_of(p), self.rng.random(),
                  lift=lift * self.rng.uniform(0.7, 1.35))


def model(parts, puff=0.0, slim=0.0, pupil1=0.0, pupil2=0.0):
    import random
    rng = random.Random(5)
    plumes = Plumage(parts, rng)
    wide = 1 + 0.17 * puff - 0.20 * slim
    rough = 0.10 + 0.42 * puff - 0.07 * slim

    # ---- the body: an egg, broad below
    profile = [(0.20, 0.30), (0.30, 0.42), (0.45, 0.505), (0.62, 0.530), (0.80, 0.515), (0.98, 0.470), (1.14, 0.405), (1.27, 0.340), (1.38, 0.300)]

    def radius(z):
        if z <= profile[0][0]:
            return profile[0][1]
        for (z0, r0), (z1, r1) in zip(profile, profile[1:]):
            if z <= z1:
                t = (z - z0) / (z1 - z0)
                t = t * t * (3 - 2 * t) * 0.35 + t * 0.65
                return r0 + (r1 - r0) * t
        return profile[-1][1]

    def body(a, z):
        r = radius(z) * wide
        belly = 0.045 * math.exp(-((z - 0.60) / 0.24) ** 2) * max(0.0, -math.sin(a)) * (1 - slim)
        return Vector((r * math.cos(a), (0.90 * r + belly) * math.sin(a), z))

    spine = lambda p: chain(('chest', 'waist', 'hips'), (1.00, 0.76, 0.52))(p)
    stiff = lambda p: spine(p)
    n = 28
    parts.add(rings([[body(2 * math.pi * i / n, z) * 1.0 for i in range(n)] for z in spread(0.21, 1.38, 14)]), 'skin', spine, smooth=80)

    front = lambda a: -math.sin(a)

    def cover(a, p):
        f = front(a)
        if f > 0.42:
            return 'throat' if p.z > 1.16 and f > 0.55 else 'front'
        return 'back'

    under_apron = lambda a, p: not (front(a) > 0.30 and 0.28 < p.z < 0.86 or front(a) > 0.80 and p.z < 1.02)
    rows = [(0.32, 20, 0.17, 0.140), (0.40, 22, 0.21, 0.155), (0.50, 24, 0.21, 0.155), (0.60, 24, 0.21, 0.155), (0.70, 24, 0.21, 0.150),
            (0.80, 24, 0.21, 0.148), (0.90, 23, 0.21, 0.145), (1.00, 22, 0.20, 0.142), (1.09, 21, 0.20, 0.138), (1.18, 20, 0.19, 0.132),
            (1.27, 19, 0.18, 0.125), (1.35, 18, 0.17, 0.118)]
    for i, (z, count, long, width) in enumerate(rows):
        plumes.row(body, z, count, long, width * wide, cover, stiff, rough, keep=under_apron, start=0.5 * (i % 2))

    # ---- legs: feather trousers and strong feet
    for side, s in (('.L', 1), ('.R', -1)):
        x = s * 0.17
        parts.add(loft([(x, 0, 0.10, 0.060, 0.060), (x, 0, 0.20, 0.088, 0.092), (x, 0, 0.34, 0.120, 0.130), (x, 0, 0.44, 0.11, 0.12)], 12), 'skin',
                  chain(('thigh' + side, 'shin' + side), (0.32, 0.22)), smooth=80)
        leg = lambda a, z, x=x: Vector((x + (0.062 + 0.26 * (z - 0.09)) * math.cos(a), (0.064 + 0.28 * (z - 0.09)) * math.sin(a), z))
        for i, (z, count) in enumerate(((0.19, 9), (0.25, 10), (0.31, 10))):
            plumes.row(leg, z, count, 0.13, 0.085, lambda a, p: 'down', lambda p, side=side: 'shin' + side if p.z < 0.28 else 'thigh' + side,
                       0.16 + 0.3 * puff, start=0.5 * (i % 2))
        toe = lambda path, radii, bone: parts.add(tube(path, radii, 7), 'chalk', bone, smooth=60)
        parts.add(ball(0.066, 0.075, 0.050, 10, 7), 'chalk', 'foot' + side, at=place((x, -0.02, 0.062)))
        for spreads, reach in ((-26, 0.215), (0, 0.250), (26, 0.215)):
            a = math.radians(spreads * 1.0 - 90 + s * 6)
            d = Vector((math.cos(a), math.sin(a), 0))
            base = Vector((x, -0.05, 0.052))
            path = [base, base + d * reach * 0.45 + Vector((0, 0, 0.012)), base + d * reach * 0.8 + Vector((0, 0, -0.006)), base + d * reach + Vector((0, 0, -0.012))]
            toe(path, [0.036, 0.034, 0.030, 0.026], 'toes' + side)
            tip = path[-1]
            parts.add(tube([tip - d * 0.01, tip + d * 0.045 + Vector((0, 0, 0.012)), tip + d * 0.085 + Vector((0, 0, -0.026))], [0.021, 0.015, 0.002], 6), 'horn',
                      'toes' + side)
        base = Vector((x, 0.02, 0.050))
        toe([base, base + Vector((0, 0.07, 0.004)), base + Vector((0, 0.115, -0.010))], [0.034, 0.030, 0.024], 'heel' + side)
        tip = base + Vector((0, 0.115, -0.010))
        parts.add(tube([tip, tip + Vector((0, 0.035, 0.010)), tip + Vector((0, 0.070, -0.022))], [0.020, 0.014, 0.002], 6), 'horn', 'heel' + side)

    # ---- the tail
    for layer, (count, long, width, y0, z0, fan) in enumerate(((5, 0.40, 0.17, 0.36, 0.44, 15), (4, 0.30, 0.16, 0.37, 0.50, 14))):
        for i in range(count):
            a = math.radians((i - (count - 1) / 2) * fan)
            along = Vector((math.sin(a), 0.74 * math.cos(a), -0.67))
            petal(parts, (0.05 * (i - (count - 1) / 2), y0, z0), along, (0, 0.67, 0.74), long, width, 'quill', 'tail', rng.random(), lift=0.02 + 0.1 * puff,
                  curl=0.05, rows=5)

    head(parts, plumes, rng, puff, slim, 12 + 18 * pupil1 + 40 * pupil2)
    for side, s in (('.L', 1), ('.R', -1)):
        wing(parts, plumes, rng, side, s, puff)
    clothes(parts, body)


def head(parts, plumes, rng, puff, slim, pupil):
    centre = Vector((0, -0.005, 1.570))
    size = Vector((0.455, 0.385, 0.365)) * (1 + 0.07 * puff - 0.05 * slim)

    calm = Vector((0.455, 0.385, 0.365))

    def skull(a, z, size=size):
        t = max(-0.9995, min(0.9995, (z - centre.z) / size.z))
        k = math.sqrt(1 - abs(t) ** 2.25)
        return centre + Vector((size.x * k * math.cos(a), size.y * k * math.sin(a), size.z * t))

    n = 26
    parts.add(rings([[skull(2 * math.pi * i / n, z) * 1.0 for i in range(n)] for z in
                     [centre.z + size.z * math.sin(math.radians(d)) for d in spread(-80, 88, 13)]]), 'skin', 'head', smooth=80)
    front = lambda a: -math.sin(a)
    # feathers stream back from the face
    def back(a, p, down, out):
        away = Vector((p.x * 0.5, 0.9, -0.45))
        k = max(0.0, front(a)) * 0.8 + 0.15
        d = down * (1 - k) + (away - out * away.dot(out)).normalized() * k
        return d.normalized()

    crown = lambda a, p: 'back'
    def faceless(a, p):
        """Not where the dishes lie, nor what would hang into them from above."""
        near = math.hypot(abs(p.x) - EYE.x, p.z - EYE.z)
        return p.y > -0.10 or near > 0.165 and not (abs(p.x) < 0.11 and p.z < 1.66)
    for i, (deg, count, long, width) in enumerate(((-52, 17, 0.19, 0.125), (-34, 20, 0.19, 0.125), (-16, 22, 0.19, 0.125), (2, 22, 0.18, 0.120),
                                                   (20, 21, 0.18, 0.118), (38, 18, 0.17, 0.115), (55, 13, 0.16, 0.11), (71, 8, 0.15, 0.105), (84, 4, 0.14, 0.10))):
        z = centre.z + calm.z * math.sin(math.radians(deg))
        plumes.row(skull, z, count, long, width, crown, lambda p: 'head', 0.10 + 0.40 * puff, keep=faceless, droop=back, start=0.5 * (i % 2),
                   rest=lambda a, h: skull(a, h, calm))
    # between the dishes and the crown, and beside them, smaller ones close together
    for i, deg in enumerate((-36, -24, -12, 0, 12, 24, 34, 44)):
        z = centre.z + calm.z * math.sin(math.radians(deg))
        brow = lambda a, p: p.y < -0.02 and faceless(a, p)
        plumes.row(skull, z, 40, 0.125, 0.085, lambda a, p: 'tuft' if deg > 10 and abs(p.x) < 0.09 else 'back', lambda p: 'head', 0.07 + 0.35 * puff, keep=brow,
                   droop=back, start=0.5 * (i % 2), rest=lambda a, h: skull(a, h, calm))
    # a ruff under the chin hides where the head turns on the body
    ruff = lambda a, z: Vector((0.345 * math.cos(a), 0.300 * math.sin(a), z))
    for i, (z, count) in enumerate(((1.300, 20), (1.355, 20))):
        plumes.row(ruff, z, count, 0.17, 0.125, lambda a, p: 'throat' if front(a) > 0.5 else 'back', lambda p: 'head', 0.42 + 0.4 * puff, start=0.5 * (i % 2))

    # ---- the face: two dishes of fine feathers round the eyes
    for side, s in (('.L', 1), ('.R', -1)):
        eye = Vector((s * EYE.x, EYE.y, EYE.z))
        turned = Matrix.Rotation(math.radians(s * 15), 3, 'Z') @ Matrix.Rotation(math.radians(-5), 3, 'X')
        ahead, right, up = turned @ Vector((0, -1, 0)), turned @ Vector((1, 0, 0)), turned @ Vector((0, 0, 1))

        def dish(r, a):
            """A shallow bowl round the eye."""
            depth = -0.055 + 0.085 * min(1.0, r / 0.21) ** 1.6
            return eye + right * (r * math.cos(a)) + up * (r * 1.03 * math.sin(a)) + ahead * (0.055 + depth - 0.55 * max(0.0, r - 0.14))
        rows_, cols_ = 5, 22
        parts.add(rings([[dish(r, 2 * math.pi * i / cols_) - ahead * 0.012 for i in range(cols_)] for r in spread(0.235, 0.095, rows_)], caps=False), 'ring',
                  'head', smooth=80)
        for r, count, long, width, material, lift in ((0.150, 20, 0.118, 0.070, 'ring', 0.10), (0.118, 20, 0.110, 0.062, 'face', 0.16),
                                                      (0.092, 16, 0.092, 0.050, 'face', 0.22)):
            for i in range(count):
                a = 2 * math.pi * (i + 0.5 * (count % 3)) / count + rng.uniform(-0.05, 0.05)
                # inward and upward the brows take the place
                if material == 'ring' and s * math.cos(a) < -0.45:
                    continue
                p = dish(r, a)
                out = (dish(r + 0.02, a) - p).normalized()
                petal(parts, p, out, ahead, long * rng.uniform(0.9, 1.1), width, material, 'head', rng.random(), lift=lift + 0.15 * puff, cup=0.25, rows=3)
        # the eye: a ball, its pupil a cap that lies on it, two sparks that stay where the light is
        look = Matrix.Translation(eye) @ turned.to_4x4()
        globe = ball(1.0, n=20, m=14)
        bmesh.ops.transform(globe, matrix=Matrix.Rotation(math.radians(90), 4, 'X'), verts=globe.verts)
        own = globe.verts.layers.float_vector.new('Own')
        for v in globe.verts:
            v[own] = v.co.copy()
        parts.add(globe, 'iris', 'head', at=look @ Matrix.Scale(EYE_R, 4), smooth=180)

        def cap(wide, r, n=18, m=3):
            loops = []
            for j in range(m + 1):
                b = wide * (1 - j / m) + 1e-3
                loops.append([Vector((r * math.sin(b) * math.cos(2 * math.pi * i / n), -r * math.cos(b), r * math.sin(b) * math.sin(2 * math.pi * i / n)))
                              for i in range(n)])
            return rings(loops, caps=True)
        # its eyes stand a little apart, their looks do not: from both sides of the beak to whom it looks at
        parts.add(cap(math.radians(pupil), EYE_R * 1.030), 'black', 'pupil' + side, at=look @ Matrix.Rotation(math.radians(-s * 12), 4, 'Z'), smooth=180)
        for ox, oz, r in ((-0.036, 0.046, 0.017), (0.036, -0.040, 0.008)):
            way = Vector((ox, -math.sqrt(EYE_R ** 2 - ox ** 2 - oz ** 2), oz)).normalized()
            spark = lathe([(r, 0), (r * 0.85, 0.0010), (0.0005, 0.0016)], 10)
            parts.add(spark, 'spark', 'head', at=look @ toward(way * EYE_R * 1.034, way * EYE_R * 1.2), smooth=180)
        # the lids: shells on the ball, drawn back into the head until the face moves them
        for lid, up_, wide_ in (('lidU', 1, 100), ('lidD', -1, 70)):
            def shut(u, v, up_=up_):
                # v runs from the edge that meets the other lid over the crown of the ball to its back
                a, b = math.radians(u), math.radians(v)
                r = EYE_R * 1.070
                return Vector((r * math.sin(a), -r * math.cos(a) * math.cos(b), up_ * r * math.cos(a) * math.sin(b)))
            start_ = 62 if up_ > 0 else 50
            skin = shell(shut, spread(-82, 82, 13), spread(start_, start_ + wide_, 7), up_ * 0.008)
            parts.add(skin, 'lid', lid + side, at=look, smooth=80)
            edge = [shut(u, start_) for u in spread(-80, 80, 13)]
            parts.add(tube(edge, 0.0075, 6), 'ring', lid + side, at=look, smooth=80)

        # ---- brows: white, from the beak over the eye and on into the tufts
        for i, (t, long) in enumerate(((0.0, 0.15), (0.2, 0.18), (0.4, 0.20), (0.6, 0.20), (0.8, 0.19))):
            p = Vector((s * (0.035 + 0.165 * t), -0.425 + 0.10 * t * t, 1.545 + 0.19 * t))
            along = Vector((s * (0.45 + 0.45 * t), 0.20, 0.95 - 0.35 * t))
            petal(parts, p, along, (s * 0.1, -1, 0.1), long, 0.075, 'brow', 'brow' + side, rng.random(), lift=0.20, curl=0.12, cup=0.3)
            petal(parts, p + Vector((s * 0.012, 0.018, 0.018)), along, (s * 0.1, -1, 0.1), long * 1.1, 0.080, 'brow', 'brow' + side, rng.random(), lift=0.10, curl=0.06,
                  cup=0.3)
        # ---- tufts
        foot = Vector((s * 0.215, -0.215, 1.775))
        for i, (ax, ay, long, width, back_) in enumerate(((0.52, 0.10, 0.40, 0.105, 0.0), (0.42, 0.02, 0.47, 0.110, 0.02), (0.60, 0.20, 0.42, 0.105, 0.045),
                                                          (0.70, 0.12, 0.33, 0.095, 0.02), (0.36, 0.12, 0.38, 0.100, 0.05), (0.52, 0.30, 0.34, 0.100, 0.075))):
            along = Vector((s * ax, ay, 0.88))
            petal(parts, foot + Vector((s * 0.018 * (i % 3), back_, 0)), along, (-s * 0.35, -1, 0.15), long, width, 'tuft' if i < 4 else 'back', 'tuft' + side,
                  rng.random(), lift=-0.05, curl=-0.14, cup=0.35, rows=5, point=0.42)

    # the dark peak between the brows
    for r in range(5):
        for i in range(-(r // 2) - 1, r // 2 + 2):
            z = 1.640 + 0.036 * r
            x = 0.040 * (i + 0.5 * (r % 2))
            a = math.atan2(-1.0, x / 0.36)
            p = skull(a, z)
            petal(parts, p, (x * 1.4, 0.32 + 0.05 * r, 1), (x, -1, 0.35), 0.125, 0.070, 'tuft' if abs(x) < 0.07 else 'back', 'head', rng.random(), lift=0.06 + 0.3 * puff,
                  cup=0.25, rows=3)
    # bristles beside the beak
    for s in (1, -1):
        for i in range(4):
            a = math.radians(-10 - 32 * i)
            petal(parts, (s * 0.028, -0.425, 1.485 - 0.018 * i), (s * math.cos(a), -0.10, math.sin(a)), (0, -1, 0), 0.105, 0.045, 'brow', 'head', rng.random(),
                  lift=0.25, curl=0.2, cup=0.3, rows=3)
    # ---- the beak
    def upper(t):
        a = math.radians(12 + 112 * t)
        return Vector((0, -0.395 - 0.115 * math.sin(a), 1.415 + 0.085 * math.cos(a)))
    parts.add(tube([upper(t) for t in spread(0.0, 1.0, 8)], [0.036, 0.048, 0.050, 0.047, 0.040, 0.030, 0.018, 0.003], 10, flat=1.0), 'horn', 'head', smooth=70)
    parts.add(tube([(0, -0.385, 1.402), (0, -0.440, 1.392), (0, -0.482, 1.382)], [0.034, 0.030, 0.008], 8, flat=0.55), 'horn', 'beak', smooth=70)
    parts.add(ball(0.030, 0.050, 0.010, 8, 5), 'mouth', 'beak', at=place((0, -0.420, 1.410)))

    # ---- half-moon spectacles, low on the beak, on a chain
    for s in (1, -1):
        middle = Vector((s * 0.112, -0.487, 1.452))
        moon = [middle + Vector((0.062 * math.cos(a) * s, 0.016 * abs(math.cos(a)), 0.062 * math.sin(a) * 0.86)) for a in
                [math.radians(d) for d in spread(180, 360, 13)]]
        parts.add(tube(moon + [moon[0]], 0.0055, 6), 'brass', 'specs', smooth=80)
        path = [middle + Vector((s * 0.062, 0.016, 0)), Vector((s * 0.300, -0.375, 1.468)), Vector((s * 0.420, -0.120, 1.480))]
        parts.add(tube(path, 0.005, 5), 'brass', 'specs', smooth=80)
    parts.add(tube([(0.052, -0.490, 1.452), (0.022, -0.512, 1.466), (-0.022, -0.512, 1.466), (-0.052, -0.490, 1.452)], 0.0055, 6), 'brass', 'specs', smooth=80)
    # ---- a pencil behind a tuft
    turn = toward((-0.330, -0.225, 1.735), (-0.375, 0.120, 1.860))
    parts.add(lathe([(0.0125, 0.0), (0.0125, 0.285)], 6), 'pencil', 'head', at=turn, smooth=20)
    parts.add(lathe([(0.0125, 0.285), (0.0135, 0.288), (0.0135, 0.312), (0.0125, 0.315)], 8), 'brass', 'head', at=turn)
    parts.add(lathe([(0.0125, 0.315), (0.0125, 0.335), (0.008, 0.343)], 8), 'silk', 'head', at=turn)
    parts.add(lathe([(0.004, -0.032), (0.0125, 0.0)], 6), 'chalk', 'head', at=turn)
    parts.add(lathe([(0.0004, -0.043), (0.004, -0.032)], 6), 'lead', 'head', at=turn)


def wing(parts, plumes, rng, side, s, puff):
    """An arm of feathers, hanging. Its long feathers lie along it and are fanned by their bones in flight."""
    x = s * WING_X
    arm = [(x - s * 0.075, 0.02, SHOULDER + 0.105, 0.030, 0.045), (x - s * 0.05, 0.02, SHOULDER + 0.075, 0.075, 0.110), (x, 0.02, SHOULDER - 0.02, 0.088, 0.140), (x, 0.03, ELBOW + 0.10, 0.074, 0.120),
           (x, 0.03, ELBOW, 0.066, 0.108), (x, 0.02, WRIST + 0.08, 0.054, 0.090), (x, 0.0, WRIST - 0.05, 0.036, 0.072), (x, 0.0, WRIST - 0.10, 0.018, 0.05)]
    bones = chain(('uarm' + side, 'farm' + side, 'hand' + side), (ELBOW + 0.07, ELBOW - 0.07, WRIST - 0.02))
    parts.add(loft(list(reversed(arm)), 14), 'skin', bones, smooth=80)

    def sleeve(a, z):
        for (x1, y1, z1, rx1, ry1), (x0, y0, z0, rx0, ry0) in zip(arm, arm[1:]):
            if z >= z0:
                t = min(1.0, (z - z0) / (z1 - z0))
                return Vector((x0 + (x1 - x0) * t + (rx0 + (rx1 - rx0) * t) * math.cos(a), y0 + (y1 - y0) * t + (ry0 + (ry1 - ry0) * t) * math.sin(a), z))
        return Vector((x, 0, z))
    # the garter keeps a clear band above the elbow
    for i, (z, count, long, width) in enumerate(((WRIST - 0.03, 8, 0.14, 0.085), (WRIST + 0.05, 9, 0.16, 0.095), (WRIST + 0.13, 10, 0.17, 0.105), (WRIST + 0.21, 11, 0.17, 0.110),
                                                 (ELBOW + 0.00, 11, 0.17, 0.112), (ELBOW + 0.085, 12, 0.17, 0.115), (ELBOW + 0.17, 12, 0.17, 0.118),
                                                 (ELBOW + 0.255, 12, 0.18, 0.120), (SHOULDER + 0.03, 12, 0.18, 0.120), (SHOULDER + 0.070, 10, 0.17, 0.125),
                                                 (SHOULDER + 0.098, 7, 0.15, 0.125))):
        plumes.row(sleeve, z, count, long, width, lambda a, p: 'back', lambda p: max(bones(p).items(), key=lambda b: b[1])[0], 0.08 + 0.35 * puff, start=0.5 * (i % 2))
    hoop = [sleeve(2 * math.pi * i / 16, ELBOW + 0.135) for i in range(17)]
    mid = Vector((x, 0.03, ELBOW + 0.135))
    band = lambda u, v: mid + (sleeve(math.radians(u), ELBOW + 0.135) - mid) * 1.26 + Vector((0, 0, v))
    parts.add(shell(band, spread(0, 360, 19), (-0.022, 0.022), 0.012), 'garter', 'uarm' + side, smooth=60)

    back = Vector((0, 1, 0))
    # tertials and secondaries: behind the arm, their outer side out
    for bone, z0, z1, count, long, width in (('ter' + side, SHOULDER - 0.08, ELBOW + 0.08, 4, 0.34, 0.135), ('sec' + side, ELBOW - 0.02, WRIST + 0.03, 5, 0.40, 0.140)):
        for i in range(count):
            t = i / (count - 1)
            root = Vector((x + s * 0.012, 0.085 - 0.02 * t, z0 + (z1 - z0) * t))
            petal(parts, root, Vector((0, 0.36, -1)), (s, 0, 0), long * (1 - 0.06 * t), width, 'quill', bone, rng.random(), lift=0.0, curl=0.02, cup=0.12, rows=5)
    # the three long ones it uses as fingers, and the thumb
    for i, f in enumerate(FINGERS):
        y = -0.045 + 0.05 * i
        weights = chain((f'fin{f}a' + side, f'fin{f}b' + side), (WRIST - 0.23, WRIST - 0.31))
        long = (0.47, 0.50, 0.46)[i]
        root = Vector((x + s * (0.014 - 0.010 * i), y, WRIST - 0.045))
        petal(parts, root, Vector((0, 0.05 * (i - 0.4), -1)), (s, 0, 0), long, 0.135, 'quill', weights, rng.random(), lift=-0.02, curl=0.0, cup=0.16, rows=8, point=0.62)
        petal(parts, root + Vector((-s * 0.012, 0, 0)), Vector((0, 0.05 * (i - 0.4), -1)), (-s, 0, 0), long * 0.96, 0.125, 'front', weights, rng.random(), lift=-0.02,
              curl=0.0, cup=0.10, rows=8, point=0.62)
    petal(parts, (x - s * 0.005, -0.06, WRIST + 0.005), (-s * 0.12, -0.42, -1), (s, -0.4, 0), 0.20, 0.080, 'quill', 'thumb' + side, rng.random(), lift=0.0, cup=0.2, rows=4)


def clothes(parts, body):
    """The apron: a bib on two straps, a pocket, and a flap that swings."""
    def hung(p):
        if p.z > 0.58:
            return chain(('waist', 'hips'), (0.76, 0.58))(p)
        # only its middle swings: the sides lie on the thighs
        loose = between(0.58, 0.40, p.z) * between(-0.12, -0.42, p.y)
        low = between(0.44, 0.34, p.z)
        return {'hips': 1 - loose, 'apron1': loose * (1 - low), 'apron2': loose * low}


    def cloth(grow):
        def of(u, v):
            a = math.radians(u)
            z = v
            p = body(a, max(z, 0.42))
            k = grow + 0.012
            d = Vector((math.cos(a), math.sin(a), 0))
            fall = max(0.0, 0.42 - z)
            fold = 0.014 * math.sin(math.radians(u) * 13) * between(0.75, 0.25, z)
            return Vector((p.x, p.y, z)) + d * (k + fold) - Vector((0, 1, 0)) * fall * 0.02
        return of
    us = spread(-160, -20, 21)
    parts.add(shell(cloth(0.028), us, spread(0.27, 0.76, 10), 0.014), 'canvas', hung, smooth=70)
    parts.add(tube([cloth(0.030)(u, 0.27) for u in us], 0.010, 5), 'leather', hung)
    # the bib narrows upward
    def bib(u, v):
        t = (v - 0.74) / 0.36
        wide = 36 - 11 * t
        return cloth(0.030)(-90 + u * wide, v)
    parts.add(shell(bib, spread(-1, 1, 11), spread(0.74, 1.10, 6), 0.013), 'canvas', lambda p: chain(('chest', 'waist'), (0.98, 0.78))(p), smooth=70)
    parts.add(tube([bib(u, 1.10) for u in spread(-1, 1, 11)], 0.010, 5), 'leather', 'chest')
    # belt
    belt = lambda u, v: cloth(0.040)(u, v)
    parts.add(shell(belt, spread(-270, 90, 41), (0.725, 0.785), 0.012), 'leather', chain(('chest', 'waist', 'hips'), (1.0, 0.76, 0.52)), smooth=60, bevel=0.003)
    p = belt(-90, 0.755) + Vector((0, -0.012, 0))
    parts.add(rings([[(p.x + 0.042 * a, p.y - d, p.z + 0.040 * b) for a, b in ((-1, -1), (1, -1), (1, 1), (-1, 1))] for d in (0.0, 0.012)]), 'brass', 'waist', bevel=0.004)
    # straps over the shoulders to the belt behind, crossed
    for s in (1, -1):
        path = [bib(s * 0.86, 1.085), body(math.radians(-90 + s * 31), 1.20) * 1.0 + Vector((s * 0.01, -0.045, 0)), Vector((s * 0.235, -0.150, 1.335)),
                Vector((s * 0.235, 0.080, 1.350)), body(math.radians(90 - s * 28), 1.20) + Vector((0, 0.050, 0)), body(math.radians(90 + s * 2), 1.00) + Vector((0, 0.052, 0)),
                body(math.radians(90 + s * 18), 0.79) + Vector((0, 0.050, 0))]
        fine = []
        for a, b in zip(path, path[1:]):
            fine += [a.lerp(b, k / 3) for k in range(3)]
        fine.append(path[-1])
        loops = []
        for i, q in enumerate(fine):
            ahead = (fine[min(i + 1, len(fine) - 1)] - fine[max(i - 1, 0)]).normalized()
            out = Vector((q.x * 0.3, q.y, (q.z - 1.0) * 1.2)).normalized()
            across = ahead.cross(out).normalized()
            out = across.cross(ahead).normalized()
            loops.append([q + across * 0.026 + out * 0.004, q + across * 0.026 - out * 0.004, q - across * 0.026 - out * 0.004, q - across * 0.026 + out * 0.004])
        parts.add(rings(loops), 'leather', lambda p: chain(('chest', 'waist'), (0.96, 0.78))(p), smooth=60)
        button = bib(s * 0.86, 1.06)
        parts.add(lathe([(0.021, 0), (0.021, 0.008), (0.012, 0.013), (0.001, 0.013)], 12), 'brass', 'chest', at=toward(button, button + Vector((s * 0.2, -1, 0.1))))
    # the pocket, a pad of paper in it
    pocket = lambda u, v: cloth(0.046)(-90 + u, v)
    parts.add(shell(pocket, spread(-24, 24, 9), spread(0.42, 0.60, 4), 0.018), 'canvas', hung, smooth=60)
    parts.add(tube([pocket(u, 0.60) for u in spread(-24, 24, 9)], 0.008, 5), 'leather', hung)
    parts.add(shell(lambda u, v: cloth(0.036)(-90 + u, v), spread(4, 19, 4), (0.52, 0.665), 0.010), 'chalk', hung, smooth=30)
    # ---- the bow tie
    for s in (1, -1):
        fan = [(0.012, 0.018), (0.050, 0.044), (0.105, 0.062), (0.128, 0.050)]
        loops = [[Vector((s * w, -0.395 - 0.014 * math.sin(math.pi * w / 0.128) + d, 1.195 + h * k)) for k, d in ((-1, 0), (0, -0.016), (1, 0), (1, 0.014), (0, 0.022), (-1, 0.014))]
                 for w, h in fan]
        parts.add(rings(loops), 'silk', 'bow', smooth=50)
    parts.add(ball(0.026, 0.024, 0.026, 10, 7), 'silk', 'bow', at=place((0, -0.410, 1.195)))
