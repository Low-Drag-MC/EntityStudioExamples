"""The keeper of the shop as a cushion: round, heavy below, an apron, garters, and spectacles pushed up."""
import math

from mathutils import Matrix, Vector

from kit import between, curved, dye, lathe, loft, paint, place, put, ring_of, rings, shell, soft, spread, tube
from sewing import Skin, disc, facing, flaps, glass_eye, patch, ribbon, stitches

BACK, BREAST = (0.230, 0.088, 0.032), (0.620, 0.370, 0.170)
dye('owl_plush', BACK, rough=0.85, kind='plush', bump=0.65, painted=True, vein=(0.6, 0.55, 0.5), dirt=(0.25, 0.2, 0.18), wear=0.0)
dye('owl_tan', (0.540, 0.330, 0.165), rough=0.85, kind='felt', bump=0.35, wear=0.3)
dye('owl_cream', (0.800, 0.660, 0.460), rough=0.85, kind='felt', bump=0.35, wear=0.3)
dye('owl_dark', (0.085, 0.038, 0.020), rough=0.85, kind='felt', bump=0.35, wear=0.4)
dye('owl_iris', (0.900, 0.330, 0.020), vein=(0.65, 0.16, 0.01), rough=0.10, bump=0.0, clear=True)
dye('owl_beak', (0.120, 0.080, 0.070), rough=0.45, kind='felt', bump=0.2, wear=0.4)
dye('owl_apron', (0.045, 0.150, 0.085), rough=0.8, kind='cloth', bump=0.3, scale=1.6, wear=0.35)
dye('owl_red', (0.620, 0.030, 0.035), rough=0.45, kind='cloth', bump=0.2, scale=2.0)
dye('owl_foot', (0.860, 0.400, 0.060), rough=0.85, kind='felt', bump=0.35, wear=0.3)
dye('owl_gold', (0.900, 0.620, 0.220), rough=0.22, metal=0.9, bump=0.0, clear=True)

BODY = curved([(0.02, 0.0), (0.30, 0.005), (0.44, 0.10), (0.53, 0.34), (0.525, 0.58), (0.44, 0.84), (0.30, 0.98), (0.02, 1.02)], 3)
HEAD_AT = 1.23


def head_form():
    # wide, a little flat, two corners where the tufts sit
    return put(soft([(0, 0, -0.40, 0.10, 0.09), (0, 0, -0.36, 0.26, 0.23), (0, 0, -0.24, 0.405, 0.36), (0, 0, -0.06, 0.475, 0.415), (0, 0, 0.12, 0.460, 0.400), (0, 0, 0.27, 0.375, 0.330), (0, 0, 0.36, 0.240, 0.220),
                     (0, 0, 0.395, 0.08, 0.08)], 30, 2), (0, 0, HEAD_AT))


def dress(p, normal):
    """The belly paler to the front, dark tips over the back."""
    front = between(0.10, 0.62, -normal.y)
    c = [a + (b - a) * front for a, b in zip(BACK, BREAST)]
    return tuple(c)


def model(parts):
    body = lathe(BODY, 32, squash=0.94)
    head = head_form()
    skin, face = Skin(body), Skin(head)
    parts.add(paint(body, dress), 'owl_plush', 'belly', smooth=180)
    parts.add(paint(head, lambda p, n: BACK), 'owl_plush', 'head', smooth=180)

    # the breast: rows of felt, each over the one below it
    for i, (z, wide, count) in enumerate(((0.60, 0.70, 5), (0.71, 0.66, 5), (0.82, 0.56, 4))):
        flaps(parts, skin, z, wide, 0.19, count, 0.016 + 0.008 * i, 'owl_cream' if i % 2 else 'owl_tan', 'belly')

    # the apron, tied behind
    def cloth(u, v):
        a = -74 + 148 * u
        z = 0.08 + 0.52 * v - 0.05 * (1 - (2 * u - 1) ** 2) * (1 - v)
        p, n = skin.round(a, z)
        fold = 0.012 * math.sin(math.radians(a) * 9) * (1 - v)
        return p + n * (0.030 + fold)
    parts.add(shell(cloth, spread(0, 1, 21), spread(0, 1, 7), 0.018), 'owl_apron', 'belly', smooth=60)
    stitches(parts, skin, [skin.round(a, 0.545)[0] + skin.round(a, 0.545)[1] * 0.03 for a in spread(-70, 70, 24)], 'thread', 'belly', lift=0.045, r=0.007)
    belt = [skin.round(a, 0.59)[0] + skin.round(a, 0.59)[1] * 0.024 for a in range(0, 360, 12)]
    parts.add(ring_of(belt, 0.024, 6), 'owl_apron', 'belly', smooth=80)
    knot = skin.round(180, 0.59)
    for s in (1, -1):
        parts.add(tube([knot[0] + Vector((0, 0.03, 0)), knot[0] + Vector((s * 0.15, 0.11, 0.11)), knot[0] + Vector((s * 0.25, 0.09, 0.03)), knot[0] + Vector((s * 0.15, 0.08, -0.05)), knot[0] + Vector((0, 0.04, 0))],
                       [0.020, 0.050, 0.058, 0.044, 0.018], 6, flat=0.45), 'owl_apron', 'belly', smooth=80)
        parts.add(tube([knot[0] + Vector((0, 0.04, 0)), knot[0] + Vector((s * 0.05, 0.06, -0.12)), knot[0] + Vector((s * 0.10, 0.04, -0.25))], [0.018, 0.040, 0.048], 6, flat=0.35), 'owl_apron', 'belly', smooth=60)
    pocket = patch(skin, [(x * 0.15 + 0.0, 0.31 + z * 0.10) for x, z in disc(1, 1, 20, 5)], 0.052, steps=(0.0, 0.6, 0.92, 1.0), sunk=-0.02)
    parts.add(pocket, 'owl_apron', 'belly', smooth=50)
    stitches(parts, skin, [skin.front(x, z)[0] + Vector((0, -0.05, 0)) for x, z in ((-0.125, 0.375), (-0.125, 0.235), (0.125, 0.235), (0.125, 0.375))], 'thread', 'belly', lift=0.062, r=0.006, long=0.035, gap=0.025)

    # its face: two discs of felt that meet, and the eyes
    for s in (1, -1):
        for size, high, stuff in ((0.262, 0.018, 'owl_tan'), (0.215, 0.030, 'owl_cream')):
            petals = [(s * 0.195 + size * (1 + 0.045 * math.cos(9 * t)) * math.cos(t), HEAD_AT + 0.00 + size * (1 + 0.045 * math.cos(9 * t)) * math.sin(t)) for t in [2 * math.pi * i / 54 for i in range(54)]]
            parts.add(patch(face, petals, high, steps=(0.0, 0.6, 0.92, 1.0)), stuff, 'head', smooth=60)
    glass_eye(parts, face, face.front(0.185, HEAD_AT + 0.005)[0] + Vector((0, -0.03, 0)), 0.125, 'head', iris='owl_iris', look=(-0.10, -0.02), ring=0.60, deep=0.50, normal=(0.24, -0.96, 0.08))
    # drowsy lids, which make the look of it
    for s in (1, -1):
        at = face.front(0.185 * s, HEAD_AT + 0.005)[0] + Vector((0, -0.024, 0))
        f = facing(at, (0.24 * s, -0.96, 0.08), 0)
        lid = shell(lambda u, v: Vector((-math.cos(math.pi * u) * math.cos(math.radians(8 + 60 * v)) * 0.137, -math.sin(math.pi * u) * math.cos(math.radians(8 + 60 * v)) * 0.080, math.sin(math.radians(18 + 72 * v)) * 0.137)),
                    spread(0, 1, 13), spread(0, 1, 5), 0.010)
        parts.add(lid, 'owl_tan', 'head', at=f @ place(rot=(0, 0, s * 4)), smooth=60)
    beak = put(loft([(0, 0, -0.115, 0.004, 0.004), (0, 0.010, -0.07, 0.032, 0.036), (0, 0.022, 0.0, 0.052, 0.052), (0, 0.040, 0.055, 0.036, 0.034), (0, 0.055, 0.075, 0.006, 0.006)], 12), face.front(0, HEAD_AT - 0.075)[0] + Vector((0, -0.045, 0)))
    parts.add(beak, 'owl_beak', 'head', smooth=80)

    # tufts: three leaves of felt each
    for lean, long, wide, stuff, back in ((0, 0.34, 0.15, 'owl_dark', 0.0), (16, 0.27, 0.12, 'owl_tan', -0.028), (-15, 0.27, 0.12, 'owl_dark', 0.026)):
        leaf = [(0.0, -0.10), (wide * 0.5, 0.0), (wide * 0.42, long * 0.45), (0.0, long), (-wide * 0.42, long * 0.45), (-wide * 0.5, 0.0)]
        smooth_leaf = []
        n = len(leaf)
        for i in range(n):
            a, b, c, d = (Vector((*leaf[(i + k) % n], 0)) for k in (-1, 0, 1, 2))
            for t in (0, 0.33, 0.67):
                p = 0.5 * ((2 * b) + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t ** 3)
                smooth_leaf.append((p.x, p.y))
        flat = rings([[(x, 0.016, z) for x, z in smooth_leaf], [(x, -0.016, z) for x, z in smooth_leaf]])
        parts.add(flat, stuff, 'head', at=place((0.265, back, HEAD_AT + 0.29), (0, 27 + lean, 10)), smooth=50, mirror=True)

    # spectacles, pushed up
    for s in (1, -1):
        at, n = face.front(0.13 * s, HEAD_AT + 0.265)
        f = facing(at + n * 0.030, n)
        parts.add(ring_of([f @ Vector((math.cos(t) * 0.088, 0, math.sin(t) * 0.075)) for t in [2 * math.pi * i / 18 for i in range(18)]], 0.0115, 6), 'owl_gold', 'head', smooth=80)
        a, m = face.front(0.215 * s, HEAD_AT + 0.26)
        b, m1 = face.round(80 * s, HEAD_AT + 0.14)
        parts.add(tube([a + m * 0.03, face.near((a + b) / 2)[0] + (m + m1) * 0.012, b + m1 * 0.012], 0.0095, 5), 'owl_gold', 'head', smooth=80)
    a, m = face.front(0, HEAD_AT + 0.285)
    parts.add(tube([a + Vector((-0.046, 0, 0)) + m * 0.030, a + m * 0.052 + Vector((0, 0, 0.012)), a + Vector((0.046, 0, 0)) + m * 0.030], 0.0105, 5), 'owl_gold', 'head', smooth=80)

    # wings: a soft paddle with three rows of felt, a red garter round it
    wing = put(loft([(0.02, 0.05, -0.33, 0.02, 0.05), (0.012, 0.04, -0.29, 0.045, 0.11), (0.0, 0.02, -0.18, 0.065, 0.165), (-0.02, 0, -0.02, 0.072, 0.180), (-0.05, 0, 0.12, 0.062, 0.140), (-0.09, 0, 0.21, 0.030, 0.06)], 18), (0.575, 0.0, 0.62), (0, -12, 0))
    side = Skin(wing.copy())
    parts.add(paint(wing, lambda p, n: BACK), 'owl_plush', 'wing_l', smooth=180, mirror=True)
    frame = Matrix.Translation((0.6, 0.02, 0.56)) @ Matrix.Rotation(math.radians(90), 4, 'Z')
    for i, (z, wide, count, stuff) in enumerate(((-0.16, 0.28, 2, 'owl_dark'), (-0.05, 0.33, 3, 'owl_tan'), (0.055, 0.30, 2, 'owl_dark'))):
        flaps(parts, side, z, wide, 0.18, count, 0.013 + 0.008 * i, stuff, 'wing_l', frame, mirror=True)
    band = [side.round(a, 0.725, 0.53, 0.0) for a in range(0, 360, 20)]
    parts.add(ring_of([p + n * 0.008 for p, n in band if p], 0.026, 6), 'owl_red', 'wing_l', smooth=80, mirror=True)

    # feet
    for x in (-0.062, 0.0, 0.062):
        parts.add(put(loft([(0, 0, 0.0, 0.028, 0.10), (0, 0, 0.03, 0.040, 0.115), (0, 0, 0.065, 0.030, 0.09), (0, 0, 0.082, 0.008, 0.03)], 10), (0.20 + x * 1.15, -0.44 - (0.03 if x == 0 else 0), -0.005), (0, 0, x * 260)), 'owl_foot', 'belly', smooth=80, mirror=True)
    # what it was sewn up with
    stitches(parts, skin, [skin.round(180, z)[0] for z in spread(0.10, 0.50, 10)] , 'dark_thread', 'belly', across=0.030, long=0.045, gap=0.02)
    at, n = skin.round(118, 0.30)
    ribbon(parts, at + n * 0.01, n, 'belly')
