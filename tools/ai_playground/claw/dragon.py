"""The Big One: the dragon of Cinderfall as a child would have it sewn, fat, fierce, and with embers in its seams."""
import math

from mathutils import Matrix, Vector

from kit import ball, between, curved, dye, lathe, paint, place, put, rings, shell, soft, spread, swept, tube
from sewing import Skin, facing, ribbon, stitches

SLATE, SOOT, ASH = (0.105, 0.092, 0.140), (0.045, 0.038, 0.062), (0.200, 0.175, 0.235)
dye('drake_plush', SLATE, rough=0.85, kind='plush', bump=0.65, painted=True, vein=(0.6, 0.58, 0.62), dirt=(0.25, 0.22, 0.28), wear=0.0)
dye('drake_belly', (0.760, 0.130, 0.045), edge=(0.95, 0.42, 0.22), rough=0.8, kind='cloth', bump=0.45, scale=1.2)
dye('drake_wing', (0.520, 0.026, 0.030), edge=(0.85, 0.20, 0.12), rough=0.34, kind='cloth', bump=0.12, scale=2.0, fuzz=0.15)
dye('drake_horn', (0.800, 0.700, 0.540), rough=0.8, kind='felt', bump=0.3, wear=0.3)
dye('drake_spike', (0.040, 0.034, 0.052), edge=(0.13, 0.11, 0.16), rough=0.85, kind='felt', bump=0.4)
dye('drake_ember', (1.000, 0.270, 0.030), rough=0.5, kind='glow', glow=0.85, bump=0.0)
dye('drake_iris', (1.000, 0.560, 0.050), rough=0.08, kind='glow', glow=0.45, bump=0.0)
dye('drake_tooth', (0.900, 0.860, 0.760), rough=0.6, kind='felt', bump=0.1)

BODY = [((0, 0.86, 0.450), 0.200, 0.200), ((0, 0.74, 0.480), 0.320, 0.310), ((0, 0.52, 0.550), 0.450, 0.450), ((0, 0.24, 0.590), 0.525, 0.530), ((0, -0.06, 0.610), 0.530, 0.540), ((0, -0.30, 0.660), 0.450, 0.480), ((0, -0.44, 0.780), 0.330, 0.350),
        ((0, -0.56, 0.960), 0.240, 0.250), ((0, -0.67, 1.130), 0.215, 0.215), ((0, -0.77, 1.300), 0.205, 0.200), ((0, -0.84, 1.440), 0.180, 0.170)]
HEAD = [((0, -0.620, 1.540), 0.06, 0.07), ((0, -0.660, 1.545), 0.200, 0.190), ((0, -0.780, 1.550), 0.320, 0.280), ((0, -0.930, 1.530), 0.350, 0.290), ((0, -1.080, 1.470), 0.290, 0.225), ((0, -1.230, 1.420), 0.235, 0.170), ((0, -1.370, 1.400), 0.205, 0.150),
        ((0, -1.450, 1.392), 0.140, 0.105), ((0, -1.478, 1.390), 0.05, 0.04)]
TAIL = [((0, 0.68, 0.480), 0.300, 0.290), ((0, 0.90, 0.430), 0.235, 0.225), ((0, 1.10, 0.370), 0.205, 0.195), ((0, 1.30, 0.310), 0.180, 0.170), ((0, 1.48, 0.255), 0.150, 0.142), ((0, 1.68, 0.215), 0.122, 0.115), ((0, 1.86, 0.190), 0.092, 0.086), ((0, 1.95, 0.180), 0.04, 0.04)]


def slate(p, n):
    """Ash above, soot in patches."""
    k = 0.5 + 0.5 * math.sin(p.x * 9 + 2.0 * math.sin(p.y * 7)) * math.sin(p.y * 8 + p.z * 5)
    c = [a + (b - a) * 0.55 * between(0.55, 0.85, k) for a, b in zip(SLATE, SOOT)]
    up = between(0.2, 0.9, n.z) * 0.45
    return tuple(a + (b - a) * up for a, b in zip(c, ASH))


def grown(p):
    """Along the back: from its chest into its neck, its head."""
    t = p.z - 0.55 * p.y
    neck = between(1.06, 1.32, t)
    head = between(1.78, 1.94, t)
    return {'chest': 1 - neck, 'neck': neck * (1 - head), 'head': head}


def tailed(p):
    one, two = between(0.70, 0.90, p.y), between(1.36, 1.54, p.y)
    return {'chest': 1 - one, 'tail_1': one * (1 - two), 'tail_2': two}


def winged(p):
    k = between(0.30, 0.46, abs(p.x))
    return {'chest': 1 - k, 'wing_l': k}


def wing(u, v):
    """Its skin: u from the body to the tip, v from the arm to the hanging edge."""
    arm = [Vector((0.300, 0.020, 0.985)), Vector((0.480, -0.100, 1.100)), Vector((0.700, -0.165, 1.180)), Vector((0.960, -0.130, 1.180)), Vector((1.245, -0.010, 1.140))]
    edge = [Vector((0.330, 0.440, 0.930)), Vector((0.560, 0.505, 1.010)), Vector((0.800, 0.500, 1.070)), Vector((1.040, 0.390, 1.105)), Vector((1.260, 0.080, 1.130))]

    def line(points):
        t = u * (len(points) - 1)
        i = min(int(t), len(points) - 2)
        t -= i
        a, b, c, d = points[max(i - 1, 0)], points[i], points[i + 1], points[min(i + 2, len(points) - 1)]
        return 0.5 * ((2 * b) + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t ** 3)
    a, b = line(arm), line(edge)
    bow = math.sin(math.pi * ((u * 4) % 1.0))
    v *= 1 - 0.17 * bow
    p = a.lerp(b, v)
    p.z += 0.055 * math.sin(math.pi * v) + 0.020 * bow * math.sin(math.pi * v)
    return p


def model(parts):
    body, head, tail = swept(BODY, 34), swept(HEAD, 30), swept(TAIL, 22)
    skin, face, end = Skin(body), Skin(head), Skin(tail)
    parts.add(paint(body, slate), 'drake_plush', grown, smooth=180)
    parts.add(paint(head, slate), 'drake_plush', 'head', smooth=180)
    parts.add(paint(tail, slate), 'drake_plush', tailed, smooth=180)

    # pads down its front
    for i, (y, z, wide, r) in enumerate(((-0.93, 1.255, 0.110, 0.050), (-0.89, 1.140, 0.125, 0.056), (-0.86, 1.015, 0.145, 0.062), (-0.86, 0.880, 0.175, 0.068), (-0.88, 0.735, 0.215, 0.074), (-0.84, 0.580, 0.255, 0.076), (-0.70, 0.420, 0.280, 0.076), (-0.52, 0.270, 0.280, 0.074), (-0.32, 0.150, 0.260, 0.070))):
        aim = Vector((0, 0.80, 0.18 if z > 0.5 else 0.62)).normalized()
        line = []
        for x in spread(-wide, wide, 11):
            p, n = skin.ray(Vector((x * 0.96, y, z)) - aim * 2, aim)
            if p is None:
                p, n = skin.near((x, y, z))
            line.append(p + n * 0.004)
        parts.add(tube(line, [r * (0.45 + 0.55 * math.sin(math.pi * k / 10) ** 0.6) for k in range(11)], 9), 'drake_belly', grown, smooth=180)

    # its face: a brow, two fires, a snout, a crooked line of a mouth, two fangs
    look = Vector((0.62, -0.74, 0.26)).normalized()
    for s in (1, -1):
        p, n = face.near((s * 0.265, -1.020, 1.610))
        f = facing(p, (look.x * s, look.y, look.z))
        parts.add(ball(0.128, 0.050, 0.132, 20, 12), 'drake_spike', 'head', at=f, smooth=180)
        parts.add(ball(0.110, 0.066, 0.114, 20, 12), 'drake_iris', 'head', at=f, smooth=180)
        parts.add(ball(0.040, 0.030, 0.088, 14, 10), 'pupil', 'head', at=f @ place((-s * 0.016, -0.045, 0.0)), smooth=180)
        for dx, dz, r in ((-0.036, 0.046, 0.022), (0.030, -0.036, 0.011)):
            parts.add(ball(r, r * 0.5, r, 8, 6), 'glint', 'head', at=f @ place((dx, -0.069, dz)), smooth=180)
        # brows that mean it, a little
        brow = [f @ Vector((s * a, -0.052, h)) for a, h in ((-0.140, 0.066), (-0.050, 0.112), (0.060, 0.142), (0.140, 0.120))]
        parts.add(paint(tube(brow, [0.030, 0.048, 0.046, 0.022], 9), slate), 'drake_plush', 'head', smooth=180)
        p, n = face.near((s * 0.095, -1.440, 1.470))
        parts.add(paint(ball(0.052, 0.040, 0.046, 12, 8), slate), 'drake_plush', 'head', at=facing(p, n), smooth=180)
        parts.add(ball(0.020, 0.014, 0.026, 10, 7), 'drake_ember', 'head', at=facing(p + n * 0.032, n, s * 20), smooth=180)
        # horns, sewn in rings
        horn = [(0.190, -0.740, 1.760), (0.235, -0.690, 1.890), (0.265, -0.590, 1.985), (0.270, -0.470, 2.030), (0.255, -0.350, 2.010)]
        parts.add(tube([(s * x, y, z) for x, y, z in horn], [0.078, 0.068, 0.054, 0.036, 0.008], 12), 'drake_horn', 'head', smooth=180)
        for k, r in ((0.45, 0.077), (1.25, 0.066), (2.1, 0.052)):
            i = int(k)
            a, b = Vector(horn[i]), Vector(horn[i + 1])
            c = a.lerp(b, k - i)
            way = (b - a).normalized()
            side = way.orthogonal().normalized()
            up = way.cross(side)
            hoop = [c + side * math.cos(t) * r + up * math.sin(t) * r for t in [2 * math.pi * j / 14 for j in range(14)]]
            parts.add(tube([Vector((s * q.x, q.y, q.z)) for q in hoop + hoop[:1]], 0.009, 5), 'drake_spike', 'head', smooth=80)
        small = [(0.315, -0.800, 1.560), (0.400, -0.735, 1.580), (0.455, -0.650, 1.620)]
        parts.add(tube([(s * x, y, z) for x, y, z in small], [0.052, 0.036, 0.006], 9), 'drake_horn', 'head', smooth=180)
        mouth = []
        for y, z in ((-1.478, 1.352), (-1.420, 1.330), (-1.320, 1.345), (-1.210, 1.325), (-1.110, 1.350), (-1.030, 1.410)):
            q, n = face.ray((s * 2, y, z), (-s, 0, 0))
            if q is None:
                q, n = face.near((s * 0.03, y, z))
            mouth.append(q + n * 0.004)
        parts.add(tube(mouth, 0.0115, 6), 'drake_ember', 'head', smooth=80)
        q, n = face.ray((s * 2, -1.330, 1.350), (-s, 0, 0))
        parts.add(put(lathe([(0.030, 0.012), (0.026, -0.030), (0.0005, -0.088)], 9), q + n * 0.006, (0, s * 6, 0)), 'drake_tooth', 'head', smooth=80)

    # spikes down its back, big and small
    def spike(where, n, along, size, bone):
        n = (n * 0.9 + along * 0.35).normalized()
        f = Matrix((along.cross(n).normalized(), -along, n)).transposed().to_4x4()
        flat = [(-0.62, -0.10), (0.62, -0.10), (0.44, 0.35), (0.10, 0.80), (-0.18, 1.0), (-0.16, 0.70), (-0.38, 0.32)]
        loops = [[Vector((o, y * size, z * size)) for y, z in flat] for o in (0.026, -0.026)]
        parts.add(rings(loops), 'drake_spike', bone, at=Matrix.Translation(where) @ f, bevel=0.008, smooth=50)
    for y, size in ((-0.300, 0.20), (-0.080, 0.25), (0.170, 0.27), (0.420, 0.24), (0.640, 0.20)):
        p, n = skin.ray((0, y, 3), (0, 0, -1))
        spike(p, n, Vector((0, 1, -0.05)).normalized(), size, 'chest')
    for y, z, size in ((-0.520, 1.300, 0.15), (-0.420, 1.110, 0.17)):
        p, n = skin.ray((0, y + 1.2, z + 0.6), (0, -1.2, -0.6))
        spike(p, n, Vector((0, 0.5, -0.86)).normalized(), size, 'neck')
    for y, size, bone in ((0.980, 0.17, 'tail_1'), (1.210, 0.145, 'tail_1'), (1.580, 0.115, 'tail_2')):
        p, n = end.ray((0, y, 3), (0, 0, -1))
        spike(p, n, Vector((0, 1, -0.25)).normalized(), size, bone)
    spade = [(0, -0.10), (0.075, 0.00), (0.175, 0.075), (0.125, 0.150), (0.060, 0.235), (0, 0.330), (-0.060, 0.235), (-0.125, 0.150), (-0.175, 0.075), (-0.075, 0.00)]
    parts.add(rings([[(x, y + 1.940, 0.185 + 0.030) for x, y in spade], [(x, y + 1.940, 0.185 - 0.022) for x, y in spade]]), 'drake_belly', 'tail_2', bevel=0.010, smooth=50)

    # legs like cushions
    front = soft([(0.405, -0.330, 0.0, 0.130, 0.170), (0.405, -0.330, 0.030, 0.155, 0.195), (0.405, -0.310, 0.110, 0.150, 0.180), (0.385, -0.270, 0.230, 0.145, 0.155), (0.345, -0.230, 0.380, 0.130, 0.140), (0.30, -0.20, 0.46, 0.05, 0.05)], 20, 2)
    parts.add(paint(front, slate), 'drake_plush', 'chest', smooth=180, mirror=True)
    haunch = put(ball(0.210, 0.300, 0.290, 20, 14), (0.390, 0.430, 0.330), (0, 0, 8))
    parts.add(paint(haunch, slate), 'drake_plush', 'chest', smooth=180, mirror=True)
    foot = soft([(0.480, 0.250, 0.0, 0.125, 0.230), (0.480, 0.250, 0.030, 0.145, 0.255), (0.480, 0.270, 0.105, 0.130, 0.215), (0.470, 0.300, 0.165, 0.06, 0.12)], 20, 2)
    parts.add(paint(foot, slate), 'drake_plush', 'chest', smooth=180, mirror=True)
    for x, y in ((0.405, -0.525), (0.480, 0.000)):
        for d in (-0.085, 0.0, 0.085):
            parts.add(put(lathe(curved([(0.040, -0.030), (0.040, 0.020), (0.024, 0.070), (0.0005, 0.100)], 2), 9), (x + d, y + 0.030 + abs(d) * 0.35, 0.050), (100, 0, d * 200)), 'drake_horn', 'chest', smooth=180, mirror=True)

    # wings of satin, quilted between their fingers
    us, vs = spread(0, 1, 33), spread(0, 1, 9)
    parts.add(shell(wing, us, vs, 0.026), 'drake_wing', winged, smooth=100, mirror=True)
    arm = [wing(u, 0.0) for u in spread(0, 1, 11)]
    parts.add(paint(tube(arm, [0.078, 0.076, 0.070, 0.064, 0.062, 0.060, 0.056, 0.050, 0.046, 0.040, 0.020], 12), slate), 'drake_plush', winged, smooth=180, mirror=True)
    for u in (0.25, 0.5, 0.75):
        finger = [wing(u, v) + Vector((0, 0, 0.002)) for v in spread(0, 0.985, 8)]
        parts.add(paint(tube(finger, [0.040, 0.034, 0.030, 0.027, 0.024, 0.022, 0.020, 0.010], 8), slate), 'drake_plush', winged, smooth=180, mirror=True)
    hem = [wing(u, 1.0) + Vector((0, 0, -0.010)) for u in spread(0.02, 0.98, 41)]
    parts.add(tube(hem, 0.017, 6), 'drake_spike', winged, smooth=80, mirror=True)
    claw = wing(0.44, 0.0)
    parts.add(tube([claw, claw + Vector((0.01, -0.060, 0.060)), claw + Vector((0.03, -0.080, 0.130))], [0.038, 0.028, 0.004], 9), 'drake_horn', 'wing_l', smooth=180, mirror=True)

    # embers: a thread that glows, in cracks over wings and flanks
    rng = parts.rng
    for u0 in (0.12, 0.37, 0.62, 0.87):
        u, v, line = u0, 0.10, []
        while v < 0.80:
            line.append((u, v))
            u += rng.uniform(-0.055, 0.055)
            u = min(max(u, u0 - 0.075), u0 + 0.075)
            v += rng.uniform(0.09, 0.15)
        for side, off in ((1, 0.007), (-1, -0.033)):
            parts.add(tube([wing(a, b) + Vector((0, 0, off)) for a, b in line], [0.0115] * (len(line) - 1) + [0.004], 5), 'drake_ember', winged, smooth=80, mirror=True)
            for i in range(1, len(line) - 1, 2):
                a, b = line[i]
                way = 1 if i % 4 == 1 else -1
                parts.add(tube([wing(a, b) + Vector((0, 0, off)), wing(a + way * 0.030, b + 0.05) + Vector((0, 0, off)), wing(a + way * 0.055, b + 0.07) + Vector((0, 0, off))], [0.009, 0.007, 0.003], 5), 'drake_ember', winged, smooth=80, mirror=True)
    for s in (1, -1):
        for path in (((0.10, 0.92), (0.20, 0.80), (0.13, 0.70), (0.24, 0.60)), ((-0.26, 0.98), (-0.18, 0.86), (-0.27, 0.76), (-0.20, 0.64)), ((0.58, 0.84), (0.66, 0.74), (0.60, 0.64))):
            line = [skin.ray((s * 3, y, z), (-s, 0, 0)) for y, z in path]
            parts.add(tube([p + n * 0.004 for p, n in line if p], [0.012] * (len(line) - 1) + [0.004], 5), 'drake_ember', 'chest', smooth=80)
    stitches(parts, skin, [skin.ray((0.0, y, -3), (0, 0, 1))[0] for y in spread(-0.05, 0.55, 12)], 'thread', 'chest', across=0.035)
    p, n = skin.ray((3, 0.62, 0.50), (-1, 0, 0))
    ribbon(parts, p + n * 0.02, n, 'chest', 0.13, 0.15)
