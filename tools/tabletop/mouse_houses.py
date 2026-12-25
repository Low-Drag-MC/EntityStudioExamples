"""What the mice build: everything out of the larder and from under the cupboards."""
import math
import random

from mathutils import Vector

import mice
from kit import ball, between, box, curved, lathe, lerp, loft, paint, petal, place, put, rings, shell, slab, spread, toward, tube
from pieces import block, cup, disc, dye, flag, letters, match, rod, turned

dye('labelRed', (0.560, 0.036, 0.022), vein=(0.47, 0.026, 0.016), edge=(0.82, 0.60, 0.46), dirt=(0.12, 0.01, 0.006), rough=0.55, wear=0.9, bump=0.04)
dye('labelCream', (0.830, 0.720, 0.500), vein=(0.74, 0.60, 0.38), edge=(0.94, 0.88, 0.74), dirt=(0.30, 0.20, 0.10), rough=0.60, bump=0.04)
dye('sardine', (0.030, 0.180, 0.360), vein=(0.02, 0.14, 0.29), edge=(0.72, 0.74, 0.76), dirt=(0.006, 0.04, 0.08), rough=0.35, metal=0.3, wear=1.0, bump=0.04)
dye('gilt', (0.800, 0.560, 0.200), vein=(0.66, 0.42, 0.12), edge=(0.95, 0.80, 0.48), rough=0.32, metal=0.6, bump=0.04)
dye('blueThread', (0.050, 0.190, 0.420), vein=(0.02, 0.09, 0.22), edge=(0.24, 0.42, 0.66), dirt=(0.010, 0.040, 0.10), rough=0.8, kind='stripes', period=0.018, bump=0.5)
dye('redThread', (0.480, 0.060, 0.090), vein=(0.24, 0.024, 0.040), edge=(0.72, 0.28, 0.30), dirt=(0.10, 0.012, 0.018), rough=0.8, kind='stripes', period=0.018, bump=0.5)
dye('inside', (0.150, 0.060, 0.026), edge=(0.30, 0.14, 0.07), rough=0.7, metal=0.3)
dye('strike', (0.150, 0.070, 0.050), vein=(0.09, 0.04, 0.03), edge=(0.34, 0.20, 0.15), rough=1.0, bump=0.7, scale=4.0)
dye('blueCard', (0.040, 0.130, 0.290), vein=(0.03, 0.10, 0.23), edge=(0.50, 0.56, 0.62), dirt=(0.01, 0.03, 0.07), rough=0.75, wear=0.9, bump=0.06)


def wheel(p, at, r, high, holes, seed, cut=None, rind='rind', n=40, lean=(0, 0, 0)):
    """A round cheese standing on its flat side; cut: from which angle to which a piece is gone."""
    rng = random.Random(seed)
    a0, a1 = cut or (0.0, 0.0)
    whole = cut is None
    steps = n if whole else int(n * (1 - (a1 - a0) / 360)) + 1
    way = [math.radians(a1 + (360 - (a1 - a0)) * i / (steps if whole else steps - 1)) for i in range(steps)]
    way = way[:-1] if whole and way[-1] >= way[0] + 2 * math.pi - 1e-6 else way
    b = min(0.030, high * 0.2)

    def ring(profile):
        return [[Vector((q * math.sin(a), -q * math.cos(a), z)) for q, z in profile] for a in way]

    def skin(profile, stuff, **more):
        p.add(rings(ring(profile), close=whole, caps=not whole), stuff, **more)
    with p.one(), p.at(at, lean):
        skin([(r * 0.02, 0), (r - b, 0), (r - 0.005, b), (r - 0.005, high - b), (r - b, high), (r * 0.02, high)], 'cheese', smooth=40)
        skin([(r - 0.020, b * 0.4), (r - b, -0.004), (r, b), (r, high - b), (r - b, high + 0.004), (r - 0.020, high - b * 0.4)], rind, smooth=60)

        def hole(q, out, size):
            p.add(put(lathe([(0.0005, -0.004), (0.70, -0.001), (0.96, 0.005), (1.04, 0.003)], 12), (0, 0, 0), (0, 0, 0), (size, size, 1)), 'hole', at=toward(q, Vector(q) + Vector(out)), smooth=40)
        for _ in range(holes):
            a, q = rng.choice(way) + 0.03, (r - 0.10) * math.sqrt(rng.random())
            hole((q * math.sin(a), -q * math.cos(a), high), (0, 0, 1), 0.022 + 0.040 * rng.random() ** 2)
        if not whole:
            for a, s in ((math.radians(a0), 1), (math.radians(a1), -1)):
                out = Vector((math.cos(a), math.sin(a), 0)) * s * -1
                d = Vector((math.sin(a), -math.cos(a), 0))
                for _ in range(4):
                    q = d * (0.12 + (r - 0.2) * rng.random()) + Vector((0, 0, 0.06 + (high - 0.12) * rng.random()))
                    hole(q, -out, 0.022 + 0.030 * rng.random())


def window(p, at, r, turn=(0, 0, 0)):
    """A hole somebody lives behind: a light in it, a cross of straws."""
    with p.one(), p.at(at, turn):
        p.add(put(lathe([(r * 1.16, -0.012), (r * 1.16, 0.010), (r * 1.0, 0.022), (r * 0.94, 0.008)], 18), (0, 0, 0), (90, 0, 0)), 'straw', smooth=60)
        p.add(put(lathe([(r, 0.0), (0.0005, 0.004)], 18), (0, 0, 0), (90, 0, 0)), 'glowing', smooth=60)
        rod(p, (-r, -0.012, 0), (r, -0.012, 0), 0.007, 'oak', 5)
        rod(p, (0, -0.012, -r), (0, -0.012, r), 0.007, 'oak', 5)


def tooth(p, a, b, r=0.013, stuff='match'):
    """A cocktail stick, sharp at both ends."""
    a, b = Vector(a), Vector(b)
    d = (b - a).normalized()
    p.add(tube([a, a + d * 0.06, b - d * 0.07, b], [0.003, r, r, 0.002], 7), stuff, smooth=60)


def cloth_flag(p, at, high, stuff='plum', wide=0.24, tall=0.15):
    flag(p, at, high, stuff, wide, tall, pole='match', bend=0.028)
    x, y, z = at
    # a mouse's head on it: three rounds
    with p.one():
        for dx, dz, r in ((0.110, -0.092, 0.030), (0.080, -0.056, 0.018), (0.140, -0.056, 0.018)):
            p.add(put(lathe([(r, 0), (0.0005, 0.004)], 12), (x + dx * wide / 0.24, y - 0.004 + 0.028 * math.sin(5.2 * dx / wide) * (dx / wide) ** 0.5, z + high - 0.02 + dz * tall / 0.15), (90, 0, 0)), 'cream', smooth=60)


def keep(p):
    # ---- a whole cheese with a slice gone for a gate, a smaller one on it, a wedge on end for a tower
    wheel(p, (0, 0, 0), 0.820, 0.520, 16, 4, cut=(-17, 17), rind='wax')
    with p.one():
        # the way in: boards, and a lintel of a match box's side
        for i in range(6):
            p.add(put(box(0.235 + 0.030 * (5 - i), 0.080, 0.016), (0, -0.330 - 0.092 * i, 0.002 + 0.0 * i), (0, 0, (-1) ** i * 2)), 'match', bevel=0.003, smooth=30)
    with p.one():
        p.add(put(box(0.250, 0.030, 0.360), (0, -0.235, 0)), 'oak', bevel=0.004, smooth=30)
        p.add(put(lathe([(0.075, 0), (0.0005, 0.004)], 16), (0, -0.252, 0.215), (90, 0, 0)), 'glowing', smooth=60)
        for z in (0.080, 0.330):
            p.add(put(box(0.250, 0.010, 0.026), (0, -0.254, z)), 'iron', bevel=0.002, smooth=30)
    for s in (1, -1):
        match(p, (s * 0.275, -0.800, 0), (s * 0.262, -0.770, 0.700), 0.050)
    match(p, (-0.360, -0.780, 0.585), (0.370, -0.780, 0.600), 0.046)
    with p.one():
        for s in (1, -1):
            for d in (-0.020, 0.0, 0.020):
                p.add(tube([(s * 0.267 + 0.044 * math.cos(a), -0.778 + 0.046 * math.sin(a), 0.592 + d + 0.012 * math.cos(a)) for a in spread(0, 2 * math.pi, 11)], 0.011, 5), 'thread', smooth=80)
    for i, a in enumerate((52, 96, 140, 220, 264, 308)):
        r = math.radians(a)
        window(p, (0.822 * math.sin(r), -0.822 * math.cos(r), 0.300 if i % 2 else 0.230), 0.066, (0, 0, a))
    # ---- the second
    c = (-0.130, 0.140)
    wheel(p, (*c, 0.524), 0.520, 0.330, 9, 9, cut=(150, 205))
    for a in (-40, 12, 66, 108):
        r = math.radians(a)
        window(p, (c[0] + 0.522 * math.sin(r), c[1] - 0.522 * math.cos(r), 0.690), 0.056, (0, 0, a))
    # ---- a stair of crackers up to it
    for i in range(4):
        with p.one():
            x, y = 0.430 + 0.015 * i, -0.330 + 0.135 * i
            p.add(put(box(0.250, 0.170, 0.044 + 0.076 * i), (x, y, 0.524), (0, 0, 38 - 6 * i)), 'straw', bevel=0.010, smooth=40)
            for u in (-0.07, 0.0, 0.07):
                p.add(put(lathe([(0.008, 0), (0.0005, 0.002)], 7), (x + u * 0.8, y + u * 0.6, 0.569 + 0.076 * i)), 'burnt', smooth=60)
    # ---- on top a wedge of another kind on its end, full of holes, for a tower
    with p.one(), p.at((c[0] - 0.050, c[1] + 0.020, 0.856), (0, 0, -20)):
        foot, high = [(-0.230, -0.190), (0.230, -0.190), (0.180, 0.200), (-0.180, 0.200)], 0.600
        p.add(rings([[Vector((x * w, y * w - 0.10 * h, h * high)) for x, y in foot] for w, h in ((1.0, 0.0), (0.88, 0.35), (0.66, 0.75), (0.44, 1.0))]), 'cheese', bevel=0.022, segments=2, smooth=50)
        for x, y, z, r in ((-0.080, -0.196, 0.110, 0.050), (0.090, -0.212, 0.200, 0.036), (-0.030, -0.200, 0.300, 0.030), (0.070, -0.182, 0.440, 0.024)):
            p.add(put(lathe([(0.0005, -0.004), (0.70, -0.001), (0.96, 0.006), (1.04, 0.004)], 12), (x, y + 0.004, z), (84, 0, 0), (r, r, 1)), 'hole', smooth=40)
    window(p, (c[0] - 0.075, c[1] - 0.205, 1.190), 0.054, (-8, 0, -20))
    disc(p, (c[0] - 0.075, c[1] - 0.035, 1.445), 0.170, 0.030, 'tin', n=26)
    for i in range(9):
        a = 2 * math.pi * i / 9
        with p.one():
            tooth(p, (c[0] - 0.075 + 0.150 * math.cos(a), c[1] - 0.035 + 0.150 * math.sin(a), 1.440), (c[0] - 0.075 + 0.182 * math.cos(a), c[1] - 0.035 + 0.182 * math.sin(a), 1.600), 0.012)
    cloth_flag(p, (c[0] - 0.060, c[1] - 0.035, 1.460), 0.440, 'plum', 0.30, 0.19)
    # ---- a fence of cocktail sticks behind, tied with thread
    for i in range(15):
        a = math.radians(100 + 160 * i / 14)
        q = 0.880
        with p.one():
            x, y = q * math.sin(a), -q * math.cos(a)
            tooth(p, (x, y, -0.02), (x * 1.035, y * 1.035, 0.330 + 0.030 * math.sin(7 * i)), 0.016)
    with p.one():
        p.add(tube([(0.892 * math.sin(a), -0.892 * math.cos(a), 0.190 + 0.012 * math.sin(20 * a)) for a in [math.radians(97 + 166 * t) for t in spread(0, 1, 41)]], 0.010, 5), 'thread', smooth=80)


def barracks(p):
    """A soup can on its side, its lid bent up for a roof over the door."""
    r, long, z = 0.400, 0.880, 0.418
    y0 = -0.300
    # it lies along y, open to the front
    with p.at((0, y0, z), (-90, 0, 0)):
        with p.one():
            wall = [(r, 0)] + [(r - 0.004, 0.020)]
            for i in range(3):
                wall += [(r - 0.006, 0.050 + 0.026 * i), (r - 0.016, 0.063 + 0.026 * i)]
            wall += [(r - 0.006, 0.130), (r - 0.006, long - 0.050), (r + 0.004, long - 0.024), (r + 0.004, long), (r - 0.014, long), (r - 0.016, long - 0.030), (0.0005, long - 0.034)]
            p.add(cup([(r - 0.018, 0.200), (r - 0.018, 0.0)] + wall, 34), 'tin', smooth=40)
            p.add(cup([(0.0005, 0.420), (r - 0.022, 0.400), (r - 0.0178, 0.030)], 34), 'inside', open_=True, smooth=40)
        with p.one():
            p.add(cup([(r - 0.004, 0.150), (r + 0.003, 0.152), (r + 0.003, long - 0.070), (r - 0.004, long - 0.068)], 34), 'labelRed', smooth=40)
            for h in (0.170, long - 0.110):
                p.add(cup([(r, h), (r + 0.005, h + 0.002), (r + 0.005, h + 0.018), (r, h + 0.020)], 34), 'gilt', smooth=40)
    with p.one():
        # what is printed on it, over the crown and on both sides
        for turn in (0, 128, -128):
            with p.at((0, y0 + 0.500, z), (0, turn, 0)):
                oval = [Vector((0.225 * math.cos(a), 0.170 * math.sin(a), 0)) for a in spread(0, 2 * math.pi, 29)[:-1]]
                q = r + 0.006
                loops = [[Vector((q * math.sin(v.x * w / q), v.y * w, q * math.cos(v.x * w / q))) for v in oval] for w in (1.0, 0.7, 0.4, 0.05)]
                p.add(rings(loops, caps=False), 'labelCream', smooth=80, open_=True)
                for text, size, off in (('CHEDDAR', 0.100, 0.040), ('SOUP', 0.088, -0.058)):
                    word = letters(text, size, 0.004)
                    import bmesh
                    bmesh.ops.triangulate(word, faces=word.faces)
                    for v in word.verts:
                        x, d, h = v.co.x, -v.co.y, v.co.z + off
                        k = q + 0.004 + d
                        v.co = Vector((k * math.sin(x / q), h, k * math.cos(x / q)))
                    p.add(word, 'inkRed', smooth=30)
    # ---- the lid
    with p.one(), p.at((0, y0 - 0.004, z + r - 0.010), (-64, 0, 0)):
        rows = []
        for q in (1.0, 0.94, 0.90, 0.60, 0.56, 0.02):
            z_ = {1.0: 0.0, 0.94: 0.006, 0.90: -0.004, 0.60: -0.004, 0.56: 0.006, 0.02: 0.006}[q]
            rows.append([Vector((q * (r - 0.02) * math.sin(a) * (1 + 0.012 * math.sin(17 * a) * (q == 1.0)), -(r - 0.02) - q * (r - 0.02) * math.cos(a), z_ + 0.10 * (math.cos(a) * q + 1) ** 2 * 0.25)) for a in spread(0, 2 * math.pi, 41)[:-1]])
        top = rings(rows, caps=False)
        p.add(top, 'tin', open_=True, smooth=40)
        p.add(rings([[v + Vector((0, 0, -0.010)) for v in reversed(row)] for row in rows], caps=False), 'tin', open_=True, smooth=40)
    for s in (1, -1):
        match(p, (s * 0.300, -0.560, 0), (s * 0.270, -0.520, 0.700), 0.042)
    # ---- in the door: straw, a light, a rack of pins
    with p.one():
        rng = random.Random(3)
        for i in range(46):
            x = (rng.random() - 0.5) * 0.52
            a = (x + (rng.random() - 0.5) * 0.10, y0 - 0.10 + 0.32 * rng.random(), 0.040 + 0.05 * rng.random() + 0.55 * x * x)
            b = (a[0] + (rng.random() - 0.5) * 0.20, a[1] + (rng.random() - 0.5) * 0.16, a[2] + 0.02 * rng.random())
            p.add(tube([a, b], [0.006, 0.004], 4), 'straw', smooth=60)
    with p.one():
        rod(p, (0, y0 + 0.090, z + 0.360), (0, y0 + 0.090, z + 0.200), 0.005, 'thread', 5)
        p.add(put(ball(0.046, 0.046, 0.054, 12, 9), (0, y0 + 0.090, z + 0.160)), 'glowing', smooth=80)
        turned(p, (0, y0 + 0.090, z + 0.196), [(0.050, 0), (0.030, 0.020), (0.0005, 0.030)], 'iron', n=12)
    rack(p, (0.460, -0.360, 0))
    # the can is kept from rolling: a pebble and a stub of pencil
    p.add(put(ball(0.085, 0.070, 0.060, 12, 8), (-0.330, 0.100, 0.040)), 'iron', smooth=80)
    with p.one():
        p.add(tube([(0.330, -0.020, 0.052), (0.350, 0.330, 0.052)], [0.052, 0.052], 6), 'yellow', smooth=20)
        p.add(tube([(0.330, -0.018, 0.052), (0.326, -0.090, 0.052)], [0.051, 0.014], 6), 'match', smooth=20)
        p.add(tube([(0.3262, -0.086, 0.052), (0.3245, -0.110, 0.052)], [0.015, 0.002], 6), 'ink', smooth=20)
    cloth_flag(p, (-0.120, 0.420, z + r - 0.03), 0.300)


def rack(p, at):
    """Pins and needles, leant on a match."""
    x, y, z = at
    match(p, (x, y - 0.170, 0.0), (x, y - 0.170, 0.250), 0.030)
    match(p, (x, y + 0.170, 0.0), (x, y + 0.170, 0.250), 0.030)
    with p.one():
        p.add(put(box(0.024, 0.390, 0.024), (x, y, 0.190)), 'match', bevel=0.003, smooth=30)
    for i, d in enumerate((-0.110, -0.040, 0.030, 0.100)):
        with p.one():
            a, b = Vector((x + 0.090, y + d, 0)), Vector((x - 0.010, y + d + 0.010, 0.340))
            p.add(tube([a, a + (b - a) * 0.1, b], [0.002, 0.008, 0.008], 6), 'tin', smooth=60)
            p.add(put(ball(0.024, n=10, m=7), b), ('red', 'white', 'sky', 'yellow')[i], smooth=80)


def workshop(p):
    """A matchbox pushed open for a shed, and a mousetrap turned into a machine."""
    # ---- the sleeve, on its side, and the drawer half out of it
    wide, deep, high = 0.760, 0.560, 0.300
    at = (-0.170, 0.150, 0.0)
    with p.at(at, (0, 0, 6)):
        with p.one():
            t = 0.018
            for z in (0.0, high - t):
                p.add(put(box(wide, deep, t), (0, 0, z)), 'blueCard', bevel=0.003, smooth=30)
            for s in (1, -1):
                p.add(put(box(wide, t, high - 2 * t), (0, s * (deep / 2 - t / 2), t)), 'strike', bevel=0.003, smooth=30)
        with p.one():
            p.add(put(box(wide - 0.080, deep - 0.090, 0.004), (0, 0, high)), 'labelCream', smooth=30)
            p.add(put(letters('SAFETY', 0.120, 0.004), (0, 0.120, high + 0.005), (-90, 0, 0)), 'inkRed', smooth=30)
            p.add(put(letters('MATCHES', 0.120, 0.004), (0, -0.020, high + 0.005), (-90, 0, 0)), 'ink', smooth=30)
            from toy_houses import star
            star(p, (0, -0.145, high + 0.006), 0.060, 'inkRed', (-90, 0, 0), 0.004)
        with p.one(), p.at((0.290, 0, 0.022)):
            w, d, h, t = wide - 0.04, deep - 0.050, high - 0.050, 0.014
            p.add(put(box(w, d, t), (0, 0, 0)), 'card', bevel=0.002, smooth=30)
            for s in (1, -1):
                p.add(put(box(w, t, h), (0, s * (d / 2 - t / 2), 0)), 'card', bevel=0.002, smooth=30)
                p.add(put(box(t, d, h), (s * (w / 2 - t / 2), 0, 0)), 'card', bevel=0.002, smooth=30)
        # planks of matches in it, a lamp on the wall
        rng = random.Random(8)
        for i in range(7):
            y = -0.190 + 0.062 * i
            match(p, (0.420 + 0.02 * rng.random(), y, 0.070 + 0.030 * (i % 2)), (0.420 + 0.02 * rng.random() + 0.17, y + 0.05 * (rng.random() - 0.5), 0.090 + 0.030 * (i % 2)), 0.032)
        with p.one():
            p.add(put(ball(0.044, 0.044, 0.050, 12, 8), (0.240, -0.330, 0.225)), 'glowing', smooth=80)
            rod(p, (0.240, -0.280, 0.290), (0.240, -0.335, 0.285), 0.007, 'iron', 5)
            turned(p, (0.240, -0.330, 0.262), [(0.048, 0), (0.026, 0.020), (0.0005, 0.028)], 'iron', n=10)
    # ---- the trap: a board, a spring, the bow drawn up like a crane, a hook on it
    with p.at((0.060, -0.300, 0.0), (0, 0, -5)):
        with p.one():
            block(p, (0, 0, 0), (1.000, 0.400, 0.050), 'match', bevel=0.008)
            p.add(put(letters('SNAP!', 0.120, 0.004), (0.290, -0.090, 0.052), (-90, 0, 0)), 'inkRed', smooth=30)
        with p.one():
            coil = [Vector((-0.040 + 0.034 * math.cos(a), -0.150 + 0.300 * a / (2 * math.pi * 11), 0.092 + 0.034 * math.sin(a))) for a in spread(0, 2 * math.pi * 11, 133)]
            p.add(tube(coil, 0.0085, 5), 'tin', smooth=80)
            rod(p, (-0.040, -0.190, 0.092), (-0.040, 0.190, 0.092), 0.012, 'tin', 7)
        with p.one():
            up = Vector((-0.440, 0, 0.660))
            for s in (1, -1):
                p.add(tube([(-0.040, s * 0.170, 0.092), Vector((-0.040, s * 0.170, 0.092)) + up * 0.96, Vector((-0.040, s * 0.150, 0.092)) + up], 0.013, 7), 'tin', smooth=80)
            p.add(tube([Vector((-0.040, 0.155, 0.092)) + up, Vector((-0.040, -0.155, 0.092)) + up], 0.013, 7), 'tin', smooth=80)
        with p.one():
            top = Vector((-0.040, 0, 0.092)) + up
            p.add(tube([top, top + Vector((-0.004, 0, -0.250))], 0.006, 5), 'thread', smooth=80)
            h = top + Vector((-0.004, 0, -0.250))
            p.add(tube([h, h + Vector((0, 0, -0.030)), h + Vector((0.026, 0, -0.060)), h + Vector((0, 0, -0.088)), h + Vector((-0.028, 0, -0.066))], 0.009, 6), 'iron', smooth=80)
        with p.one():
            c = top + Vector((-0.004, 0, -0.420))
            p.add(rings([[c + Vector((x, y, z)) for x, y in ((-0.075, -0.055), (0.085, 0.0), (-0.075, 0.055))] for z in (0.0, 0.095)]), 'cheese', bevel=0.008, smooth=30)
        with p.one():
            rod(p, (-0.460, 0.060, 0.050), (-0.460, 0.060, 0.080), 0.030, 'iron', 12)
        for s in (1, -1):
            match(p, (0.200, s * 0.150, 0.050), (-0.180, s * 0.166, 0.330), 0.030)
    # ---- a wheel of cheese on its way to being a ram, cogs, a thimble of nails
    wheel(p, (0.470, 0.330, 0.160), 0.160, 0.110, 4, 5, rind='wax', n=24, lean=(80, 0, 24))
    with p.one():
        turned(p, (-0.480, -0.010, 0), [(0.070, 0), (0.074, 0.006), (0.074, 0.022), (0.068, 0.026), (0.058, 0.120), (0.046, 0.130), (0.050, 0.110), (0.040, 0.100), (0.0005, 0.098)], 'tin', n=16)
        for i in range(5):
            a = i * 1.3
            rod(p, (-0.480 + 0.018 * math.cos(a), -0.010 + 0.018 * math.sin(a), 0.090), (-0.480 + 0.048 * math.cos(a), -0.010 + 0.048 * math.sin(a), 0.210), 0.006, 'iron', 5)
    from toy_houses import gear
    with p.at((-0.560, 0.200, 0.110), (0, 0, -80)):
        gear(p, (0, 0, 0), 0.110, 9, 'brass')
    cloth_flag(p, (-0.360, 0.260, high), 0.560)


def tower(p):
    """Two spools of thread and what a needlewoman has lost."""
    def spool(z, r, high, stuff, wood='beech'):
        with p.one():
            turned(p, (0, 0, z), [(r, 0), (r + 0.006, 0.010), (r, 0.036), (r * 0.66, 0.062), (r * 0.62, 0.070), (r * 0.62, high - 0.070), (r * 0.66, high - 0.062), (r, high - 0.036), (r + 0.006, high - 0.010), (r, high)], wood, n=30, smooth=36)
            turned(p, (0, 0, z), [(r * 0.62, 0.066), (r * 0.90, 0.080), (r * 0.93, high * 0.5), (r * 0.90, high - 0.080), (r * 0.62, high - 0.066)], stuff, n=30, smooth=70)
    spool(0.0, 0.300, 0.560, 'blueThread')
    spool(0.560, 0.255, 0.500, 'redThread')
    with p.one():
        p.add(put(box(0.120, 0.016, 0.200), (0, -0.300, 0.0)), 'oak', bevel=0.004, smooth=30)
        p.add(put(ball(0.012, n=8, m=6), (0.040, -0.314, 0.100)), 'gold', smooth=80)
    window(p, (0.0, -0.262, 0.330), 0.050, (-6, 0, 0))
    window(p, (0.200, -0.118, 0.830), 0.044, (0, 0, 58))
    window(p, (-0.120, -0.200, 0.830), 0.044, (0, 0, -32))
    # a loose end that has come off, and the ladder made with it
    with p.one():
        for s in (1, -1):
            p.add(tube([(0.262 + s * 0.0, 0.055 * s, 1.080), (0.330, 0.055 * s, 0.560), (0.345, 0.055 * s, 0.010)], 0.009, 5), 'thread', smooth=80)
        for i in range(10):
            z = 0.060 + 0.100 * i
            x = 0.345 - 0.015 * min(z / 0.56, 1) - 0.068 * max(z - 0.56, 0) / 0.52
            p.add(tube([(x, -0.075, z), (x, 0.075, z)], 0.010, 5), 'match', smooth=60)
    # ---- a bottle top for a fighting deck
    with p.one():
        n = 21
        wave = lambda a: 1 + 0.030 * math.cos(n * a)
        p.add(put(lathe([(0.0005, 0.0), (0.290, 0.0), (0.300, 0.020), (0.316, 0.110), (0.306, 0.112), (0.286, 0.028), (0.0005, 0.026)], n * 4, wave=lambda a: 1.0), (0, 0, 1.060)), 'labelRed', smooth=40)
        p.add(put(lathe([(0.298, 0.014), (0.330, 0.112), (0.322, 0.114), (0.292, 0.020)], n * 4, wave=wave), (0, 0, 1.060)), 'tin', smooth=30)
    for i in range(6):
        a = 2 * math.pi * (i + 0.25) / 6
        with p.one():
            x, y = 0.296 * math.cos(a), 0.296 * math.sin(a)
            p.add(tube([(x, y, 1.080), (x * 1.10, y * 1.10, 1.250), (x * 1.16, y * 1.16, 1.340)], [0.010, 0.010, 0.001], 6), 'tin', smooth=60)
    with p.one():
        # a sling as large as the mouse who serves it
        p.add(tube([(0, 0.060, 1.080), (0, 0.060, 1.210)], [0.024, 0.026], 8), 'oak', smooth=70)
        for s in (1, -1):
            p.add(tube([(0, 0.060, 1.190), (s * 0.060, 0.060, 1.250), (s * 0.080, 0.060, 1.350)], [0.024, 0.021, 0.017], 8), 'oak', smooth=80)
            p.add(tube([(s * 0.080, 0.060, 1.335), (s * 0.030, 0.180, 1.230)], [0.008, 0.008], 5), 'orange', smooth=80)
        p.add(put(ball(0.040, 0.024, 0.030, 10, 7), (0, 0.185, 1.226)), 'oak', smooth=80)
    cloth_flag(p, (-0.170, 0.130, 1.080), 0.420, 'plum', 0.20, 0.13)


def supply(p):
    """A sardine tin with its lid rolled up, and a warm bed in it."""
    wide, deep, high = 0.660, 0.460, 0.150
    outline = lambda k, z, q=4.6: [Vector((x, y, z)) for x, y, _ in oval_(wide / 2 * k, deep / 2 * k, q)]
    from kit import oval

    def oval_(rx, ry, q):
        return [tuple(v) for v in oval(rx, ry, 0, 44, q)]
    with p.one():
        loops = [outline(k, z) for k, z in ((0.92, 0.0), (0.975, 0.008), (0.985, 0.030), (0.985, high - 0.020), (1.010, high - 0.014), (1.010, high), (0.980, high), (0.965, high - 0.010), (0.965, 0.030), (0.05, 0.026))]
        p.add(rings(loops), 'sardine', smooth=36)
        for k, z in ((1.012, high - 0.014),):
            p.add(rings([outline(1.012, high - 0.016), outline(1.020, high - 0.008), outline(1.012, high + 0.002), outline(0.985, high + 0.002)], caps=False), 'tin', smooth=60)
    with p.one():
        f = -deep / 2 * 0.985 - 0.001
        p.add(put(letters('SARDINES', 0.082, 0.004), (0, f - 0.002, 0.074)), 'gilt', smooth=30)
        for s in (1, -1):
            p.add(put(letters('*', 0.09, 0.004), (s * 0.262, f - 0.002, 0.060)), 'gilt', smooth=30)
    # ---- the lid, rolled up on its key at the back
    with p.one():
        def roll(u, v):
            # up from the rim, then round
            a = 4.6 * math.pi * u
            q = 0.070 - 0.036 * u
            c = Vector((0, deep / 2 - 0.035, high + 0.070))
            return c + Vector(((v - 0.5) * (wide - 0.060), q * math.sin(a + 1.2), -q * math.cos(a + 1.2)))
        p.add(shell(roll, spread(0, 1, 45), (0, 1), 0.005), 'sardine', smooth=60)
        c = Vector((0, deep / 2 - 0.035, high + 0.070))
        rod(p, c + Vector((-wide / 2 - 0.02, 0, 0)), c + Vector((wide / 2 + 0.050, 0, 0)), 0.012, 'tin', 7)
        p.add(tube([c + Vector((wide / 2 + 0.105 + 0.055 * math.cos(a), 0, 0.045 * math.sin(a))) for a in spread(0, 2 * math.pi, 17)], 0.011, 6), 'tin', smooth=80)
    # ---- cotton wool, a handkerchief over it, and who is there
    with p.one():
        rng = random.Random(4)
        for i in range(15):
            x, y = (rng.random() - 0.5) * 0.50, (rng.random() - 0.5) * 0.32
            p.add(put(ball(0.095 + 0.03 * rng.random(), 0.080, 0.060, 10, 7), (x, y, 0.105)), 'wool', smooth=80)

    def rag(u, v):
        x, y = -0.265 + 0.530 * u, -0.215 + 0.205 * v
        bump = 0.050 * math.exp(-((x + 0.115) / 0.075) ** 2) + 0.054 * math.exp(-((x - 0.085) / 0.080) ** 2)
        over = 0.090 * between(0.16, 0.0, v) + 0.03 * between(0.10, 0.0, u) + 0.03 * between(0.90, 1.0, u)
        return Vector((x, y - 0.030 * between(0.16, 0.0, v), 0.182 + bump * between(1.15, 0.6, v) - over + 0.008 * math.sin(14 * u + 5 * v)))
    with p.one():
        n, m = 8, 4
        for i in range(n):
            for j in range(m):
                p.add(shell(lambda u, v: rag((i + u) / n, (j + v) / m), spread(0, 1, 5), spread(0, 1, 5), 0.010), 'inkRed' if (i + j) % 2 else 'cream', smooth=80)
    for x, y, coat, turn in ((-0.115, 0.045, mice.BROWN, 14), (0.085, 0.040, mice.GREY, -10)):
        with p.one(), p.at((x, y, 0.250), (-48, 0, turn), scale=0.200), p.at((0, 0.0, -1.265)):
            mice.head(p, coat, stiff=True, whiskers=False)


ALL = {'mice_keep': keep, 'mice_barracks': barracks, 'mice_workshop': workshop, 'mice_tower': tower, 'mice_supply': supply}
