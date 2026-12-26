"""The singer of the band as a rag doll: a head as wide as a sofa, a sequined dress, and legs that hang."""
import math

from mathutils import Matrix, Vector

from kit import ball, between, dye, lathe, paint, place, put, ring_of, rings, soft, spread, toward, tube
from sewing import Skin, facing, glass_eye, ribbon

GREEN, PALE, SPOT = (0.110, 0.360, 0.045), (0.560, 0.700, 0.260), (0.060, 0.230, 0.035)
dye('frog_plush', GREEN, rough=0.85, kind='plush', bump=0.55, painted=True, vein=(0.6, 0.6, 0.5), dirt=(0.25, 0.25, 0.2), wear=0.0)
dye('frog_toe', (0.560, 0.720, 0.270), rough=0.85, kind='felt', bump=0.3, wear=0.3)
dye('frog_lid', (0.030, 0.330, 0.310), rough=0.6, kind='cloth', bump=0.15, scale=2.0)
dye('frog_iris', (0.950, 0.680, 0.050), rough=0.10, bump=0.0, clear=True)
dye('frog_lips', (0.700, 0.012, 0.030), edge=(0.95, 0.25, 0.25), rough=0.22, bump=0.04)
dye('frog_dress', (0.330, 0.060, 0.560), vein=(0.17, 0.02, 0.33), edge=(0.80, 0.42, 0.98), rough=0.26, metal=0.35, kind='sequins', period=46.0, bump=0.35)
dye('frog_glove', (0.240, 0.035, 0.420), rough=0.4, kind='cloth', bump=0.15, scale=2.0)
dye('frog_gold', (0.900, 0.600, 0.200), rough=0.24, metal=0.9, bump=0.0)
dye('frog_pearl', (0.900, 0.860, 0.820), rough=0.16, bump=0.0)
dye('frog_feather', (0.880, 0.230, 0.420), edge=(1.0, 0.62, 0.74), rough=0.85, kind='felt', bump=0.4)
dye('frog_lotus', (0.930, 0.480, 0.600), edge=(1.0, 0.85, 0.88), rough=0.7, kind='felt', bump=0.25)

HEAD = 1.62


def green(p, n):
    """Paler under the chin, and spots over the brow."""
    under = between(HEAD + 0.02, HEAD - 0.20, p.z) * between(0.35, -0.25, p.y)
    c = [a + (b - a) * under for a, b in zip(GREEN, PALE)]
    for x, y, z, r in ((0.20, 0.05, 1.93, 0.10), (-0.10, 0.12, 1.95, 0.13), (-0.42, 0.22, 1.80, 0.10), (0.45, 0.25, 1.78, 0.13), (0.05, 0.36, 1.80, 0.12), (-0.22, 0.40, 1.62, 0.11), (0.28, 0.40, 1.58, 0.09)):
        k = between(r, r * 0.7, (p - Vector((x, y, z))).length)
        c = [a + (b - a) * k for a, b in zip(c, SPOT)]
    return tuple(c)


def model(parts):
    head = put(soft([(0, 0, -0.355, 0.12, 0.10), (0, 0, -0.32, 0.34, 0.24), (0, 0, -0.20, 0.535, 0.345), (0, 0, -0.04, 0.625, 0.395), (0, -0.01, 0.08, 0.620, 0.390), (0, 0, 0.20, 0.520, 0.335), (0, 0.01, 0.30, 0.34, 0.235), (0, 0.01, 0.335, 0.10, 0.08)], 36, 2), (0, 0, HEAD))
    face = Skin(head)
    parts.add(paint(head, green), 'frog_plush', 'head', smooth=180)

    # a mouth from ear to ear
    def lip(a):
        return HEAD - 0.015 + 0.075 * (abs(a) / 82) ** 2.2
    for off, r in ((0.030, 0.034), (-0.030, 0.038)):
        line = []
        for a in spread(-84, 84, 29):
            p, n = face.round(a, lip(a) + off * (1 - (abs(a) / 84) ** 4) + (0.016 * math.exp(-(a / 9) ** 2) * (-1 if off > 0 else 0)))
            line.append(p + n * 0.010)
        parts.add(tube(line, [r * (0.35 + 0.65 * math.sin(math.pi * i / 28) ** 0.5) for i in range(29)], 8), 'frog_lips', 'head', smooth=180)
    for s in (1, -1):
        p, n = face.front(s * 0.055, HEAD + 0.12)
        parts.add(ball(0.013, 0.008, 0.018, 8, 6), 'dark_thread', 'head', at=facing(p, n), smooth=180)

    # eyes on top, with lids and lashes
    bulge = put(ball(0.195, 0.180, 0.195, 20, 12), (0.335, -0.075, HEAD + 0.335))
    lump = Skin(bulge)
    parts.add(paint(bulge, lambda p, n: GREEN), 'frog_plush', 'head', smooth=180, mirror=True)
    look = Vector((0.16, -0.98, 0.06)).normalized()
    at = Vector((0.335, -0.075, HEAD + 0.335))
    glass_eye(parts, lump, at + look * 0.18, 0.140, 'head', iris='frog_iris', look=(-0.08, 0.02), ring=0.58, deep=0.45, normal=look)
    for s in (1, -1):
        f = facing(Vector((at.x * s, at.y, at.z)), (look.x * s, look.y, look.z))
        lid = lathe([(0.209, 0.0), (0.203, 0.05), (0.176, 0.112), (0.124, 0.168), (0.060, 0.200), (0.0005, 0.209)], 22)
        parts.add(lid, 'frog_lid', 'head', at=f @ Matrix.Rotation(math.radians(24), 4, 'X') @ Matrix.Translation((0, 0, 0.010)), smooth=80)
        for i, a in enumerate(spread(-58, 58, 6)):
            r = math.radians(a)
            root = Vector((math.sin(r) * 0.200, -0.088 - 0.115 * math.cos(r), 0.092 + 0.075 * math.cos(r)))
            out = Vector((math.sin(r) * 0.8, -0.55, 0.75)).normalized()
            tip = root + out * (0.115 - 0.02 * abs(i - 2.5) / 2.5)
            parts.add(tube([root, root + out * 0.06 + Vector((0, 0, -0.008)), tip + Vector((0, 0, 0.012))], [0.013, 0.011, 0.002], 5), 'dark_thread', 'head', at=f, smooth=80)

    # a water lily behind the left eye
    p, n = face.near((0.52, 0.02, HEAD + 0.24))
    f = toward(p, p + n) @ Matrix.Scale(1.35, 4)
    for ring, count, long, lean in ((0, 8, 0.165, 62), (1, 7, 0.135, 38), (2, 5, 0.095, 18)):
        for i in range(count):
            a = 360 / count * (i + 0.5 * ring)
            leaf = [(0, 0), (0.030, 0.03), (0.042, long * 0.5), (0.022, long * 0.85), (0, long), (-0.022, long * 0.85), (-0.042, long * 0.5), (-0.030, 0.03)]
            flat = rings([[(x, -0.006 - 2.2 * abs(x) ** 1.6, z) for x, z in leaf], [(x, 0.006 - 2.2 * abs(x) ** 1.6, z) for x, z in leaf]])
            parts.add(flat, 'frog_lotus', 'head', at=f @ Matrix.Rotation(math.radians(a), 4, 'Z') @ Matrix.Rotation(math.radians(lean), 4, 'X') @ Matrix.Translation((0, 0, 0.01)), smooth=70)
    parts.add(ball(0.030, 0.030, 0.022, 10, 6), 'frog_iris', 'head', at=f @ place((0, 0, 0.04)), smooth=180)

    # the body in its dress, which flares over the legs
    wave = lambda deep: (lambda a: 1 + deep * math.sin(7 * a))
    body = [(0.02, 0.86), (0.26, 0.84), (0.345, 0.96), (0.355, 1.06), (0.33, 1.18), (0.25, 1.30), (0.16, 1.40)]
    trunk = lathe(body, 24, squash=0.92)
    skin = Skin(trunk)
    parts.add(trunk, 'frog_dress', 'belly', smooth=180)
    rows = [(0.352, 1.02, 0.0), (0.372, 0.93, 0.01), (0.41, 0.84, 0.035), (0.47, 0.76, 0.06), (0.515, 0.695, 0.075)]
    skirt = [[Vector((math.cos(t) * r * (1 + w * math.sin(7 * t)), math.sin(t) * r * 0.9 * (1 + w * math.sin(7 * t)), z)) for t in [2 * math.pi * i / 56 for i in range(56)]] for r, z, w in rows]
    inner = [[Vector((p.x * 0.955, p.y * 0.955, p.z + 0.002)) for p in loop] for loop in reversed(skirt)]
    parts.add(rings(skirt + inner, caps=False), 'frog_dress', 'belly', smooth=100)
    parts.add(ring_of(skirt[-1], 0.016, 5), 'frog_gold', 'belly', smooth=80)
    parts.add(ring_of([Vector((math.cos(t) * 0.362, math.sin(t) * 0.334, 1.015)) for t in [2 * math.pi * i / 24 for i in range(24)]], 0.017, 6), 'frog_gold', 'belly', smooth=80)

    # feathers and pearls
    for row, (z, r, long) in enumerate(((1.30, 0.26, 0.17), (1.35, 0.23, 0.15))):
        for i in range(15):
            a = 2 * math.pi * (i + 0.5 * row) / 15
            jig = parts.rng.uniform(-0.25, 0.25)
            root = Vector((math.cos(a) * r, math.sin(a) * r * 0.9, z))
            way = Vector((math.cos(a + jig), math.sin(a + jig), -0.75 + jig)).normalized()
            leaf = [(0, 0), (0.030, 0.04), (0.036, long * 0.5), (0.018, long * 0.82), (0, long), (-0.018, long * 0.82), (-0.036, long * 0.5), (-0.030, 0.04)]
            flat = rings([[(x, -0.006, z_) for x, z_ in leaf], [(x, 0.006, z_) for x, z_ in leaf]])
            parts.add(flat, 'frog_feather', 'belly', at=toward(root, root + way, parts.rng.uniform(-40, 40)), smooth=60)
    for i in range(17):
        a = math.radians(-90 + (i - 8) * 13)
        p = Vector((math.cos(a) * 0.335, math.sin(a) * 0.335, 1.235 - 0.055 * math.cos((i - 8) / 8 * math.pi / 2)))
        parts.add(put(ball(0.024, n=8, m=6), p), 'frog_pearl', 'belly', smooth=180)

    # gloves up to the elbow, one hand on the hip
    arm = [(0.27, 0.0, 1.27), (0.40, -0.02, 1.16), (0.455, -0.05, 1.03), (0.40, -0.14, 0.95), (0.33, -0.21, 0.95)]
    parts.add(paint(tube(arm[:3], [0.062, 0.058, 0.052], 12), lambda p, n: GREEN), 'frog_plush', 'belly', smooth=180, mirror=True)
    parts.add(tube([Vector(arm[1]).lerp(Vector(arm[2]), 0.35), *arm[2:]], [0.066, 0.060, 0.052, 0.045], 12), 'frog_glove', 'belly', smooth=80, mirror=True)
    parts.add(put(ball(0.062, 0.062, 0.058, 12, 8), arm[-1]), 'frog_glove', 'belly', smooth=180, mirror=True)

    # legs, knotted at the knee, and three toes
    leg = tube([(0.205, 0, 0.80), (0.222, 0, 0.66), (0.245, 0, 0.52), (0.262, 0, 0.415), (0.270, 0, 0.30), (0.280, 0, 0.17), (0.284, -0.005, 0.075)], [0.108, 0.118, 0.110, 0.088, 0.100, 0.096, 0.084], 14)
    parts.add(paint(leg, lambda p, n: GREEN), 'frog_plush', limb, smooth=180, mirror=True)
    parts.add(ring_of([Vector((0.263 + math.cos(t) * 0.094, math.sin(t) * 0.094, 0.408)) for t in [2 * math.pi * i / 14 for i in range(14)]], 0.013, 5), 'frog_glove', {'thigh_l': 0.5, 'shin_l': 0.5}, smooth=80, mirror=True)
    for a, long in ((-26, 0.26), (0, 0.30), (26, 0.26)):
        r = math.radians(a)
        way = Vector((math.sin(r), -math.cos(r), 0))
        root = Vector((0.284, 0.02, 0.060))
        parts.add(paint(tube([root, root + way * long * 0.55, root + way * long * 0.86], [0.060, 0.044, 0.040], 10), lambda p, n: GREEN), 'frog_plush', 'shin_l', smooth=180, mirror=True)
        parts.add(put(ball(0.060, 0.062, 0.050, 12, 8), root + way * long * 0.96 + Vector((0, 0, -0.006))), 'frog_toe', 'shin_l', smooth=180, mirror=True)
    p, n = skin.round(105, 1.12)
    ribbon(parts, p + n * 0.02, n, 'belly')


def limb(p):
    """From the dress to the knee, from the knee to the foot."""
    if p.z > 0.62:
        t = between(0.62, 0.80, p.z)
        return {'belly': t, 'thigh_l': 1 - t}
    t = between(0.34, 0.47, p.z)
    return {'thigh_l': t, 'shin_l': 1 - t}
