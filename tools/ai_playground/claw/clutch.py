"""Clutch, and all that moves about it: each piece about the place it turns or hangs at, in the game's axes. The claw's measures are those of sim.Crane."""
import math

import bmesh
from mathutils import Matrix, Vector

import machine  # noqa: F401, for its dyes
from joinery import G, TAU, ball, block, disc, hoop, lathe, rod, sheet, turned_square
from kit import curved, dye, rings, tube

dye('sunny', (0.900, 0.480, 0.030), vein=(0.83, 0.41, 0.02), edge=(1.0, 0.76, 0.24), dirt=(0.30, 0.12, 0.004), rough=0.17, wear=0.25, bump=0.006, scale=0.5, clear=True)
dye('blush', (1.0, 0.130, 0.090), kind='glow', glow=0.75, rough=0.3)
dye('mood', (1.0, 0.900, 0.720), kind='glow', glow=0.9, rough=0.3)
dye('lampwhite', (0.960, 0.930, 0.860), kind='glow', glow=0.45, rough=0.08)
dye('iris', (0.060, 0.330, 0.420), kind='glow', glow=0.25, rough=0.08)
dye('pupil', (0.006, 0.006, 0.012), edge=(0.02, 0.02, 0.03), rough=0.08, bump=0.0, clear=True)
dye('glint', (1.0, 1.0, 1.0), kind='glow', glow=0.9, rough=0.1)
dye('shine', (0.780, 0.790, 0.810), vein=(0.74, 0.75, 0.77), edge=(0.95, 0.96, 0.98), dirt=(0.36, 0.35, 0.34), rough=0.10, metal=1.0, wear=0.2, bump=0.006, clear=True)
dye('paw', (0.900, 0.110, 0.080), vein=(0.80, 0.09, 0.065), edge=(1.0, 0.34, 0.26), dirt=(0.30, 0.02, 0.015), rough=0.55, bump=0.05, clear=True)
dye('joint', (0.110, 0.110, 0.130), edge=(0.36, 0.36, 0.40), dirt=(0.02, 0.02, 0.025), rough=0.42, metal=0.8, bump=0.03, clear=True)
dye('cord', (0.030, 0.028, 0.040), edge=(0.12, 0.11, 0.15), rough=0.45, bump=0.0, clear=True)
dye('trolley', (0.860, 0.100, 0.055), vein=(0.74, 0.075, 0.042), edge=(1.0, 0.36, 0.25), dirt=(0.22, 0.016, 0.010), rough=0.22, wear=0.3, bump=0.01, scale=0.5, clear=True)
dye('go', (1.0, 0.560, 0.060), kind='glow', glow=0.8, rough=0.2)
dye('flap', (0.5, 0.5, 0.5), kind='paper', sheet='flap', rough=0.25, bump=0.0, clear=True)
dye('swirl', (0.5, 0.5, 0.5), kind='paper', sheet='swirl', rough=0.16, bump=0.0, clear=True)

EYES = ((-0.052, 0.02, 0.094), (0.052, 0.02, 0.094))
HINGE = (0.085, -0.075)


def head(p):
    # a helmet of enamel, a belt of chrome, a jaw the fingers hang from
    shell = [(0.112, -0.052), (0.119, -0.036), (0.1245, -0.008), (0.1235, 0.022), (0.114, 0.056), (0.096, 0.086), (0.070, 0.106), (0.040, 0.117), (0.012, 0.120)]
    p.add(lathe((0, 0, 0), (0, 1, 0), curved(shell, 4), 48), 'sunny', smooth=70)
    p.add(lathe((0, 0, 0), (0, 1, 0), [(0.108, -0.074), (0.1165, -0.072), (0.1215, -0.063), (0.1215, -0.055), (0.1165, -0.047), (0.108, -0.045)], 48), 'shine', smooth=60)
    p.add(lathe((0, 0, 0), (0, 1, 0), [(0.030, -0.112), (0.060, -0.108), (0.088, -0.094), (0.106, -0.072)], 40), 'joint', smooth=60)
    p.add(lathe((0, 0, 0), (0, 1, 0), [(0.004, -0.128), (0.020, -0.126), (0.028, -0.118), (0.030, -0.110)], 20), 'shine', smooth=60)
    for i in range(3):
        a = -math.pi / 2 + TAU * i / 3
        c, s = math.cos(a), math.sin(a)
        for side in (-1, 1):
            at = Vector((c * HINGE[0], HINGE[1] - 0.004, s * HINGE[0])) + Vector((-s, 0, c)) * side * 0.046
            p.add(disc(at, (-s, 0, c), 0.021, 0.005, 20, 0.002), 'shine', smooth=50)
        p.add(rod(Vector((c * HINGE[0], HINGE[1], s * HINGE[0])) + Vector((-s, 0, c)) * 0.054, Vector((c * HINGE[0], HINGE[1], s * HINGE[0])) - Vector((-s, 0, c)) * 0.054, 0.007, 10), 'joint')
    # rims for the eyes, where they come out of the shell
    for x, y, z in EYES:
        out = Vector((x * 0.55, y * 0.6, z)).normalized()
        at = Vector((x, y, z)) + out * 0.008
        p.add(hoop(at, out, 0.0455, 0.0058, 32, 10), 'shine', smooth=80)
    # ears: caps like those one listens with
    for s in (-1, 1):
        p.add(lathe((s * 0.108, 0.002, -0.004), (s, 0, 0), [(0.040, 0), (0.042, 0.010), (0.039, 0.019), (0.033, 0.022)], 28), 'shine', smooth=50)
        p.add(lathe((s * 0.124, 0.002, -0.004), (s, 0, 0), [(0.017, 0.0), (0.017, 0.011), (0.013, 0.015), (0.002, 0.016)], 20), 'sunny', smooth=50)
    # what the cable holds it by
    p.add(lathe((0, 0, 0), (0, 1, 0), [(0.046, 0.108), (0.048, 0.114), (0.042, 0.121), (0.030, 0.124), (0.026, 0.134), (0.018, 0.140), (0.014, 0.156), (0.010, 0.158)], 24), 'shine', smooth=50)
    # a plate behind, with four screws
    for x in (-0.030, 0.030):
        for y in (-0.018, 0.034):
            z = -math.sqrt(0.1235 ** 2 - x * x - (y * 0.98) ** 2)
            p.add(disc((x, y, z), (x, y, z), 0.006, 0.0022, 12, 0.001), 'shine')


def cheeks(p):
    for s in (-1, 1):
        at = Vector((s * 0.092, -0.020, 0.080))
        out = at.normalized()
        k = 0.1225 / at.length
        p.add(disc(at * k, out, 0.0175, 0.0030, 24, 0.0016), 'blush', smooth=60)


def ears(p):
    """What it feels, as a ring of light in each cap."""
    for s in (-1, 1):
        p.add(hoop((s * 0.129, 0.002, -0.004), (1, 0, 0), 0.0255, 0.0048, 28, 8), 'mood', smooth=80)


def mouth(p):
    """A smile; upside down it is none. About its own middle."""
    line = []
    for i in range(13):
        t = -1 + 2 * i / 12
        x = 0.0225 * t
        line.append(G(x, 0.0085 * (t * t - 0.5), 0.1255 * math.sqrt(max(0, 1 - (x / 0.1255) ** 2)) - 0.1255))
    p.add(tube(line, [0.0028] + [0.0040] * 11 + [0.0028], 8), 'pupil', smooth=80)


def eye(p):
    """Looks along +z."""
    p.add(ball((0, 0, 0), 0.0415, 28, 18), 'lampwhite', smooth=90)

    def cap(r, wide, stuff, x=0.0, y=0.0):
        """A round piece of a ball about the eye."""
        turn = Vector((x, y, 1)).normalized()
        a = math.asin(wide / r)
        rows = [(r * math.sin(a * k / 4), r * math.cos(a * k / 4)) for k in range(4, -1, -1)]
        p.add(lathe((0, 0, 0), turn, [(wide, r * math.cos(a) - 0.004)] + [(max(q, 1e-4), z) for q, z in rows], 24), stuff, smooth=50)
    cap(0.0422, 0.0262, 'iris')
    cap(0.0428, 0.0200, 'pupil')
    cap(0.0434, 0.0068, 'glint', -0.24, 0.26)
    cap(0.0434, 0.0032, 'glint', 0.20, -0.20)


def lid(p):
    """The upper half of a cap about the eye: at 0 it is open, a quarter forward it is shut."""
    outer, inner = 0.0480, 0.0436
    loops = []
    for i in range(8):
        a = math.radians(-4 + 94 * i / 7)
        loops.append((outer * math.cos(a), outer * math.sin(a)))
    profile = [(inner * math.cos(math.radians(-4)), inner * math.sin(math.radians(-4)))] + [(max(r, 1e-4), y) for r, y in loops]
    p.add(lathe((0, 0, 0), (0, 1, 0), profile, 32), 'sunny', smooth=70)
    p.add(hoop((0, -0.0030, 0), (0, 1, 0), 0.0468, 0.0019, 32, 6), 'pupil', smooth=80)


def finger(p):
    """x away from the claw's middle, y up, the hinge at 0."""
    # out to the knuckle and in to the tip
    line = curved([(5 + x, y) for x, y in ((0.000, 0.000), (0.036, -0.040), (0.080, -0.098), (0.101, -0.146), (0.092, -0.196), (0.052, -0.250), (0.004, -0.291), (-0.046, -0.312))], 5)
    line = [(x - 5, y) for x, y in line]
    n = len(line)

    def plate(a, b, wide, thick, stuff, lift=0.0, holes=False):
        loops = []
        span = line[a:b]
        for i, (x, y) in enumerate(span):
            k = a + i
            q, r = Vector(line[max(k - 1, 0)]), Vector(line[min(k + 1, n - 1)])
            along = (r - q).normalized()
            out = Vector((-along.y, along.x))
            if out.x < 0 and k < n * 0.5:
                out = -out
            t = i / (len(span) - 1)
            w, h = wide(t) / 2, thick(t) / 2
            c = Vector((x, y)) + out * lift
            loop = []
            for cu, cv in ((-1, -0.45), (-0.86, -1), (0.86, -1), (1, -0.45), (1, 0.45), (0.86, 1), (-0.86, 1), (-1, 0.45)):
                e = c + out * (cv * h)
                loop.append(G(e.x, e.y, cu * w))
            loops.append(loop)
        p.add(rings(loops), stuff, smooth=45)

    plate(0, n - 9, lambda t: 0.050 + 0.018 * math.sin(math.pi * min(1, t * 1.1)) ** 2, lambda t: 0.021, 'shine')
    # a rib of enamel down its back
    plate(3, n - 13, lambda t: 0.022 * math.sin(math.pi * (0.12 + 0.76 * t)) ** 0.5, lambda t: 0.030, 'sunny')
    # the paw: rubber, with ridges to hold by
    plate(n - 11, n, lambda t: 0.066 + 0.008 * math.sin(math.pi * t) - 0.020 * max(0, t - 0.7), lambda t: 0.034 - 0.014 * max(0, t - 0.6) + 0.003 * math.cos(t * TAU * 5), 'paw')
    p.add(rod((0, 0, -0.030), (0, 0, 0.030), 0.017, 18), 'shine', bevel=0.003, segments=2)
    k = Vector(line[int(n * 0.44)])
    p.add(rod((k.x, k.y, -0.037), (k.x, k.y, 0.037), 0.011, 16), 'joint', bevel=0.002)


def carriage(p):
    p.add(turned_square([(-0.012, -0.030), (0, -0.020), (0, 0.056), (-0.010, 0.066)], (0.112, 0.075), 0.022, n=5), 'trolley', smooth=45)
    p.add(turned_square([(-0.004, 0.010), (0.004, 0.013), (0.005, 0.019), (0.004, 0.025), (-0.004, 0.028)], (0.112, 0.075), 0.022, n=5), 'shine', smooth=60)
    # its four wheels run on the bridge's two rods
    for x in (-0.078, 0.078):
        for z in (-0.09, 0.09):
            p.add(lathe((x, 0.140, z - 0.014), (0, 0, 1), [(0.026, 0), (0.026, 0.005), (0.018, 0.011), (0.018, 0.017), (0.026, 0.023), (0.026, 0.028)], 20), 'joint', smooth=30)
            p.add(rod((x, 0.140, z - 0.020), (x, 0.140, z + 0.020), 0.007, 10), 'shine')
            p.add(block((x - 0.012, 0.040, z * 0.72 - 0.005), (x + 0.012, 0.150, z * 0.72 + 0.005)), 'joint', bevel=0.003)
    # the drum, a motor, and the funnel the cable comes out of
    p.add(rod((-0.045, 0.098, 0), (0.045, 0.098, 0), 0.032, 24), 'shine', bevel=0.004, segments=2)
    p.add(rod((0.045, 0.098, 0), (0.100, 0.098, 0), 0.025, 20), 'joint', bevel=0.004)
    p.add(lathe((0, -0.030, 0), (0, -1, 0), [(0.034, 0), (0.034, 0.010), (0.024, 0.018), (0.019, 0.034), (0.022, 0.038), (0.012, 0.039)], 24), 'shine', smooth=45)
    p.add(ball((-0.070, 0.074, 0.040), 0.011, 12, 8), 'mood')


def bridge(p):
    for z in (-0.09, 0.09):
        p.add(rod((-0.805, 0.110, z), (0.805, 0.110, z), 0.0125, 14), 'shine', smooth=60)
    for s in (-1, 1):
        p.add(turned_square([(-0.003, 0.082), (0, 0.086), (0, 0.140), (-0.003, 0.144)], (0.026, 0.125), 0.010, (s * 0.800, 0), 3), 'trolley', smooth=40)
        for z in (-0.095, 0.095):
            p.add(rod((s * 0.800, 0.142, z), (s * 0.845, 0.142, z), 0.017, 16), 'joint', bevel=0.003)


def cable(p):
    """One block long, hanging down: the game stretches it, and the cord about it opens."""
    p.add(rod((0, -1, 0), (0, 0, 0), 0.0055, 8), 'shine', smooth=70)
    turns, steps = 30, 9
    line = [G(0.0165 * math.cos(TAU * i / steps), -0.04 - 0.92 * i / (turns * steps), 0.0165 * math.sin(TAU * i / steps)) for i in range(turns * steps + 1)]
    p.add(tube([G(0.004, -0.004, 0)] + line + [G(0.004, -0.996, 0)], 0.0036, 5), 'cord', smooth=80)


def lever(p):
    p.add(lathe((0, 0, 0), (0, 1, 0), curved([(0.044, 0.0), (0.040, 0.010), (0.030, 0.016), (0.031, 0.022), (0.021, 0.029), (0.022, 0.035), (0.012, 0.043)], 3), 24), 'joint', smooth=50)
    p.add(lathe((0, 0, 0), (0, 1, 0), [(0.0085, 0.030), (0.0085, 0.145), (0.013, 0.150), (0.013, 0.156)], 16), 'shine', smooth=50)
    p.add(ball((0, 0.183, 0), 0.0345, 28, 18), 'paw', smooth=90)


def button(p):
    p.add(lathe((0, 0, 0), (0, 1, 0), curved([(0.051, 0.0), (0.051, 0.0), (0.051, 0.020), (0.046, 0.029), (0.030, 0.034), (0.002, 0.036)], 3), 32), 'go', smooth=60)


def flap(p):
    """Hangs from its upper edge."""
    p.add(block((-0.236, -0.396, -0.008), (0.236, -0.006, 0.008)), 'shine', bevel=0.004, segments=2)
    p.add(sheet(((-0.222, -0.382, 0.0088), (0.222, -0.382, 0.0088), (0.222, -0.020, 0.0088), (-0.222, -0.020, 0.0088))), 'flap', open_=True)
    p.add(rod((-0.238, 0, 0), (0.238, 0, 0), 0.010, 12), 'joint')


def turntable(p):
    r = 0.578
    bm = bmesh.new()
    own = bm.verts.layers.float_vector.new('Own')
    n = 64
    rows = []
    for q, y in ((0.0, 0.0), (0.2, 0.0), (0.4, 0.0), (0.558, 0.0)):
        row = []
        for i in range(n if q else 1):
            t = TAU * i / n
            v = bm.verts.new(G(q * math.cos(t), y, q * math.sin(t)))
            v[own] = (0.5 + 0.5 * q / 0.560 * math.cos(t), 0.5 - 0.5 * q / 0.560 * math.sin(t), 0)
            row.append(v)
        rows.append(row)
    for i in range(n):
        j = (i + 1) % n
        bm.faces.new((rows[0][0], rows[1][j], rows[1][i]))
        for a, b in zip(rows[1:], rows[2:]):
            bm.faces.new((a[i], a[j], b[j], b[i]))
    p.add(bm, 'swirl', open_=True, smooth=40)
    p.add(rings([[G(q * math.cos(TAU * i / n), y, q * math.sin(TAU * i / n)) for i in range(n)] for q, y in ((0.556, -0.002), (0.560, 0.0022), (0.570, 0.0030), (r, 0.0), (r, -0.012))], caps=False), 'shine', smooth=50, open_=True)


PIECES = {'clutch': head, 'cheeks': cheeks, 'ears': ears, 'mouth': mouth, 'eye': eye, 'lid': lid, 'finger': finger, 'carriage': carriage, 'bridge': bridge, 'cable': cable,
          'lever': lever, 'button': button, 'flap': flap}


class Mount:
    """Hands what is made for one piece on to the whole, and marks its corners with the piece's number."""

    def __init__(self, parts, number):
        self.parts, self.number = parts, number

    def add(self, bm, material, **more):
        have = len(self.parts.objects)
        self.parts.add(bm, material, 'root', **more)
        for obj in self.parts.objects[have:]:
            layer = obj.data.attributes.new('Piece', 'INT', 'FACE')
            layer.data.foreach_set('value', [self.number] * len(obj.data.polygons))


def whole(p):
    """Clutch as one sees it, for a look: open, hanging, with its trolley."""
    class At:
        def __init__(self, matrix):
            self.m = matrix

        def add(self, bm, material, **more):
            bmesh.ops.transform(bm, matrix=self.m, verts=bm.verts)
            p.add(bm, material, 'root', **more)
    T = Matrix.Translation
    for piece in (head, cheeks, ears):
        piece(At(T((0, 0, 0))))
    mouth(At(T(G(0, -0.028, 0.1255))))
    for x, y, z in EYES:
        eye(At(T(G(x, y, z))))
        lid(At(T(G(x, y, z)) @ Matrix.Rotation(math.radians(-30), 4, 'X')))
    for i in range(3):
        a = -math.pi / 2 + TAU * i / 3
        finger(At(T(G(math.cos(a) * HINGE[0], HINGE[1], math.sin(a) * HINGE[0])) @ Matrix.Rotation(-a, 4, 'Z') @ Matrix.Rotation(math.radians(-22), 4, 'Y')))
    carriage(At(T(G(0, 0.55, 0))))
    bridge(At(T(G(0, 0.55, 0))))
    cable(At(T(G(0, 0.55, 0)) @ Matrix.Diagonal((1, 1, 0.41, 1))))
