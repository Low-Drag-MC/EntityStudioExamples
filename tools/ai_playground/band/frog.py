"""The singer: Madame Croak, a small round frog with a very big voice. A gown of sequins, long gloves, a feather boa, and a throat
that blows up like a balloon.
"""
import math
import random

from mathutils import Matrix, Vector

from body import Human
from kit import (ball, between, chain, dye, flesh, hollow, lathe, lerp, loft, moved, oval, paint, petal, place, put, rings, shell, spread, toward, tube)

EYE = Vector((0.235, -0.150, 1.045))
EYE_R = 0.128
SHOULDER, ELBOW, WRIST = 0.545, 0.375, 0.215
ARM_X = 0.300
MOUTH = 0.800
JAW = Vector((0, 0.10, 0.83))
# the throat when it is still: its radii, and its middle
SAC, SAC_AT = (0.200, 0.075, 0.085), Vector((0, -0.240, 0.668))


def smile(x, y):
    """How high the line of its mouth is."""
    return MOUTH + 0.085 * (abs(x) / 0.42) ** 2.2 + 0.012 * math.cos(x * 9)


def _bones():
    extra = [
        ('jaw', JAW, (0, -0.36, 0.76), 'head'),
        ('tongue', (0, -0.02, 0.765), (0, -0.28, 0.775), 'jaw'),
        ('throat', (0, -0.20, 0.62), (0, -0.40, 0.60), 'chest'),
        ('gown1', (0, 0, 0.30), (0, 0, 0.16), 'hips'),
        ('gown2', (0, 0, 0.16), (0, 0, 0.0), 'gown1'),
        ('lily', (0.36, -0.05, 1.04), (0.46, -0.10, 1.14), 'head'),
        ('boa.L', (0.13, -0.27, 0.53), (0.15, -0.30, 0.22), 'chest'),
        ('boa.R', (-0.13, -0.27, 0.53), (-0.15, -0.30, 0.30), 'chest'),
    ]
    for side, s in (('.L', 1), ('.R', -1)):
        x, a = s * EYE.x, s * ARM_X
        extra += [
            ('lidU' + side, (x, EYE.y, EYE.z), (x, EYE.y, EYE.z + 0.12), 'head'),
            ('lidD' + side, (x, EYE.y, EYE.z), (x, EYE.y, EYE.z - 0.12), 'head'),
            ('pupil' + side, (x, EYE.y, EYE.z), (x, EYE.y, EYE.z + 0.06), 'head'),
            ('fing' + side, (a, -0.004, WRIST - 0.055), (a, -0.004, WRIST - 0.115), 'hand' + side),
            ('tips' + side, (a, -0.004, WRIST - 0.115), (a, -0.004, WRIST - 0.180), 'fing' + side),
            ('thumb' + side, (a, -0.035, WRIST - 0.030), (a, -0.080, WRIST - 0.085), 'hand' + side),
        ]
    return extra


BODY = Human(hip=0.260, hip_x=0.11, knee=0.150, ankle=0.045, waist=0.360, chest=0.450, neck=0.600, head=0.680, top=1.15,
             shoulder_x=ARM_X, shoulder=SHOULDER, elbow=ELBOW, wrist=WRIST, fist=0.075, clav=0.12, extra=_bones())

GREEN, LIME, BELLY, DARK = (0.085, 0.300, 0.060), (0.300, 0.520, 0.070), (0.780, 0.740, 0.300), (0.030, 0.130, 0.040)
dye('skin', (1, 1, 1), vein=(0.42, 0.55, 0.42), dirt=(0.20, 0.26, 0.22), rough=0.34, kind='skin', spots=7.0, spotted=0.85, warts=26.0, bump=0.10, scale=2.0,
    wear=0.25)
dye('mouth', (0.42, 0.035, 0.060), vein=(0.25, 0.01, 0.03), rough=0.35, bump=0.05, clear=True)
dye('tongue', (0.80, 0.16, 0.20), vein=(0.60, 0.08, 0.12), rough=0.35, bump=0.15, clear=True)
dye('lips', (0.62, 0.012, 0.030), vein=(0.45, 0.006, 0.02), edge=(0.95, 0.25, 0.25), rough=0.22, bump=0.03, clear=True)
dye('sac', (0.80, 0.70, 0.26), vein=(0.84, 0.46, 0.22), edge=(1.0, 0.86, 0.60), rough=0.24, bump=0.05, scale=2.5, clear=True)
dye('gown', (0.26, 0.030, 0.42), vein=(0.10, 0.008, 0.20), edge=(0.62, 0.22, 0.78), dirt=(0.05, 0.004, 0.10), rough=0.30, metal=0.55, kind='sequins', period=190.0,
    bump=0.30)
dye('glove', (0.20, 0.022, 0.33), vein=(0.12, 0.01, 0.22), edge=(0.50, 0.16, 0.66), rough=0.38, bump=0.05)
dye('boa', (0.95, 0.20, 0.42), vein=(0.70, 0.06, 0.22), edge=(1.0, 0.62, 0.72), dirt=(0.35, 0.02, 0.10), rough=0.9, kind='feather', rim=0.7)
dye('pearl', (0.90, 0.86, 0.78), edge=(1.0, 0.98, 0.94), rough=0.16, bump=0.0)
dye('gold', (0.90, 0.58, 0.16), edge=(1.0, 0.86, 0.50), rough=0.24, metal=1.0, bump=0.04)
dye('iris', (0.95, 0.55, 0.05), vein=(0.70, 0.20, 0.02), edge=(1.0, 0.85, 0.20), dirt=(0.02, 0.012, 0.004), rough=0.08, kind='eye', glow=0.08, clear=True)
dye('black', (0.004, 0.004, 0.005), edge=(0.01, 0.01, 0.012), rough=0.06, bump=0.0, clear=True)
dye('spark', (1.0, 1.0, 1.0), rough=0.2, kind='glow', glow=0.8, clear=True)
dye('lid', (0.045, 0.300, 0.330), vein=(0.03, 0.17, 0.24), edge=(0.30, 0.72, 0.70), rough=0.30, bump=0.08, clear=True)
dye('petal', (0.96, 0.62, 0.72), vein=(0.85, 0.20, 0.42), edge=(1.0, 0.95, 0.95), rough=0.6, bump=0.05)
dye('pollen', (1.0, 0.62, 0.06), rough=0.7)


def coloured(p, n):
    """Green over, pale under."""
    under = between(0.15, -0.55, n.z) * between(0.25, -0.10, p.y) * (0.35 + 0.65 * between(0.92, 0.74, p.z))
    front = between(-0.10, -0.24, p.y) * between(0.795, 0.72, p.z)
    pale = max(under, front)
    over = lerp(LIME, GREEN, between(0.78, 1.02, p.z))
    over = lerp(over, DARK, 0.55 * between(0.05, 0.30, p.y))
    blush = 0.45 * math.exp(-((abs(p.x) - 0.33) ** 2 + (p.z - 0.90) ** 2) / 0.006) * between(-0.05, -0.18, p.y)
    return lerp(lerp(over, BELLY, pale), (0.85, 0.16, 0.12), blush)


def lip(edge, up):
    """The part of a cut's edge that is seen as a lip: from one corner of the mouth round the front to the other."""
    front = [p for p in edge if p.y < 0.115]
    front.sort(key=lambda p: math.atan2(p.x, -p.y))
    points = front[::2] + ([front[-1]] if len(front) % 2 == 0 else [])
    n = len(points)
    radii = [0.005 + 0.0175 * min(1.0, 2.2 * math.sin(math.pi * i / (n - 1))) ** 0.8 for i in range(n)]
    return tube([p + Vector((0, 0, up)) for p in points], radii, 8)


def model(parts):
    rng = random.Random(4)
    # ---- the head over the mouth
    top, edge = _head()
    parts.add(paint(top, coloured), 'skin', 'head', smooth=180)
    parts.add(hollow(edge, 0.110, middle=Vector((0, -0.05, MOUTH + 0.02))), 'mouth', 'head', smooth=80, open_=True)
    parts.add(lip(edge, 0.004), 'lips', 'head', smooth=80)
    # ---- jaw, neck and body in one
    low, edge = _low()

    def hung(p):
        lower = between(0.560, 0.690, p.z)
        front = between(0.16, 0.02, p.y)
        jaw = lower * front
        rest = chain(('neck', 'chest', 'waist', 'hips'), (0.640, 0.520, 0.400, 0.290))(p)
        out = {b: w * (1 - jaw) for b, w in rest.items()}
        out['jaw'] = jaw
        return out
    parts.add(paint(low, coloured), 'skin', hung, smooth=180)
    parts.add(hollow(edge, -0.075, middle=Vector((0, -0.05, MOUTH + 0.01))), 'mouth', 'jaw', smooth=80, open_=True)
    parts.add(lip(edge, -0.006), 'lips', 'jaw', smooth=80)
    parts.add(loft([(0, 0, 0.0, 0.090, 0.012), (0, 0, 0.06, 0.120, 0.024), (0, 0, 0.18, 0.125, 0.026), (0, 0, 0.27, 0.085, 0.020), (0, 0, 0.30, 0.03, 0.008)], 14),
              'tongue', 'tongue', at=place((0, 0.02, 0.752), (92, 0, 0)), smooth=80)
    # nostrils
    for s in (1, -1):
        parts.add(ball(0.014, 0.008, 0.009, 8, 6), 'black', 'head', at=place((s * 0.055, -0.352, 0.925), (-25, 0, s * 12)))
    # ---- the throat: folded small till it sings
    parts.add(ball(*SAC, 24, 14), 'sac', 'throat', at=place(SAC_AT), smooth=180)
    # ---- eyes
    for side, s in (('.L', 1), ('.R', -1)):
        at = place((s * EYE.x, EYE.y, EYE.z), (4, 0, s * 17))
        eye = ball(EYE_R, n=24, m=16)
        own = eye.verts.layers.float_vector.new('Own')
        for v in eye.verts:
            v[own] = Vector((v.co.x / 0.112, v.co.y / EYE_R + 0.45, v.co.z / 0.112))
        parts.add(eye, 'iris', 'head', at=at, smooth=180)
        # a pupil lying down, a cap on the ball
        cap = lambda u, v, r=EYE_R * 1.012: Vector((r * math.sin(0.50 * u * math.sqrt(max(0, 1 - v * v * 0.98))), 0, 0)) + Vector((0, 0, 0))
        def pupil(u, v):
            a, b = 0.52 * u, 0.30 * v * math.sqrt(max(0.0, 1 - u * u * 0.96))
            r = EYE_R * 1.014
            return Vector((r * math.sin(a) * math.cos(b), -r * math.cos(a) * math.cos(b), r * math.sin(b)))
        parts.add(shell(pupil, spread(-1, 1, 13), spread(-1, 1, 7), 0.004), 'black', 'pupil' + side, at=at, smooth=180)
        for a, b, r in ((-0.26 * 1, 0.30, 0.020), (0.16, -0.20, 0.010)):
            q = Vector((math.sin(a) * math.cos(b), -math.cos(a) * math.cos(b), math.sin(b))) * EYE_R * 1.03
            parts.add(ball(r, 0.004, r, 10, 6), 'spark', 'head', at=at @ place(q, (math.degrees(-b), 0, math.degrees(a))))
        for lid, up_, start_ in (('lidU', 1, 58), ('lidD', -1, 48)):
            def shut(u, v, up_=up_):
                a, b = math.radians(u), math.radians(v)
                r = EYE_R * 1.075
                return Vector((r * math.sin(a), -r * math.cos(a) * math.cos(b), up_ * r * math.cos(a) * math.sin(b)))
            parts.add(shell(shut, spread(-86, 86, 15), spread(start_, start_ + 100, 8), up_ * 0.009), 'lid' if up_ > 0 else 'lid', lid + side, at=at, smooth=80)
            parts.add(tube([shut(u, start_) for u in spread(-84, 84, 15)], 0.0075, 6), 'black', lid + side, at=at, smooth=80)
            if up_ > 0:
                # her lashes: long, turned up at the ends, longest outside
                for i, u in enumerate(spread(-62, 62, 6)):
                    long = 0.075 + 0.045 * (0.5 + 0.5 * s * u / 62)
                    root = shut(u, start_)
                    way = Vector((math.sin(math.radians(u)) * 1.1, -0.85, 0.10)).normalized()
                    path = [root, root + way * long * 0.5 + Vector((0, 0, long * 0.10)), root + way * long * 0.92 + Vector((0, 0, long * 0.52))]
                    parts.add(tube(path, [0.0065, 0.005, 0.0015], 5), 'black', lid + side, at=at, smooth=80)
    # ---- a water lily over her left eye
    middle = Vector((0.365, -0.075, 1.075))
    way = Vector((0.75, -0.45, 0.60)).normalized()
    turn = toward(middle, middle + way)
    for ring, (count, long, wide, open_) in enumerate(((9, 0.125, 0.058, 0.35), (7, 0.100, 0.052, 0.95), (5, 0.070, 0.042, 1.9))):
        for i in range(count):
            a = 2 * math.pi * (i + 0.5 * (ring % 2)) / count
            r = turn.to_3x3() @ Vector((math.cos(a), math.sin(a), 0))
            petal(parts, middle + r * 0.012 + way * 0.006 * ring, r + way * open_, way, long, wide, 'petal', 'lily', rng.random(), lift=0.05, curl=-0.15, cup=0.5, rows=4)
    parts.add(ball(0.024, 0.024, 0.018, 10, 7), 'pollen', 'lily', at=turn @ place((0, 0, 0.028)))
    _dress(parts, rng)
    for side, s in (('.L', 1), ('.R', -1)):
        _arm(parts, side, s)
    _microphone(parts)
    # flippers looking out from under the gown
    for side, s in (('.L', 1), ('.R', -1)):
        at = place((s * 0.115, -0.225, 0.020), (0, 0, s * 16))
        for i, a in enumerate((-30, 0, 30)):
            toe = Matrix.Rotation(math.radians(a), 4, 'Z')
            tip = toe @ Vector((0, -0.165, 0))
            parts.add(paint(moved(tube([(0, 0.03, 0.012), tip * 0.55 + Vector((0, 0, 0.012)), tip], [0.030, 0.021, 0.018], 8, flat=0.7), at), lambda p, n: LIME), 'skin', 'foot' + side,
                      smooth=80)
            parts.add(paint(moved(ball(0.027, 0.027, 0.020, 10, 7), at @ place(tip)), lambda p, n: BELLY), 'skin', 'foot' + side, smooth=80)
        web = rings([[Vector((0.115 * math.sin(math.radians(a)) * k, -0.115 * math.cos(math.radians(a)) * k, z)) for a in spread(-32, 32, 7)] + [Vector((0, 0.02, z))]
                     for k, z in ((1, 0.0), (1, 0.012))])
        parts.add(paint(moved(web, at), lambda p, n: GREEN), 'skin', 'foot' + side, smooth=60)


def _head():
    forms = [put(ball(0.425, 0.355, 0.205, 28, 16), (0, -0.02, 0.855)),
             put(ball(0.205, 0.130, 0.105, 20, 12), (0, -0.250, 0.875)),
             put(ball(0.200, 0.240, 0.180, 20, 12), (0, 0.080, 0.900))]
    forms += [put(ball(0.156, 0.150, 0.156, 20, 12), (s * EYE.x, EYE.y + 0.034, EYE.z - 0.010)) for s in (1, -1)]
    return flesh(forms, 0.016, 7, 2400, lambda x, y: smile(x, y) + 0.002, over=True)


def _low():
    forms = [put(ball(0.420, 0.350, 0.200, 28, 16), (0, -0.02, 0.770)),
             put(ball(0.300, 0.255, 0.200, 24, 14), (0, 0.000, 0.600)),
             put(ball(0.285, 0.250, 0.250, 24, 14), (0, 0.000, 0.420))]
    return flesh(forms, 0.018, 8, 2200, lambda x, y: smile(x, y) - 0.004 + 0.050 * between(0.02, 0.13, y))


def _dress(parts, rng):
    # the gown: tight over the belly, a frill at the knees, then wide
    profile = [(0.385, 0.012), (0.375, 0.030), (0.335, 0.085), (0.288, 0.150), (0.272, 0.200), (0.288, 0.270), (0.300, 0.340), (0.300, 0.420), (0.288, 0.480), (0.275, 0.515)]

    def fold(z):
        return lambda a: 1 + 0.075 * between(0.20, 0.02, z) * math.sin(9 * a) + 0.02 * between(0.20, 0.02, z) * math.sin(4 * a + 1)
    loops = [oval(r, r * 0.90, z, 54, wave=fold(z), cy=0.0) for r, z in profile]
    inner = [oval(r - 0.012, (r - 0.012) * 0.90, z, 54, wave=fold(z)) for r, z in reversed(profile)]
    hung = chain(('chest', 'waist', 'hips', 'gown1', 'gown2'), (0.480, 0.400, 0.310, 0.200, 0.070))
    parts.add(rings(loops + inner, close=True), 'gown', hung, smooth=70)
    hem = oval(0.388, 0.349, 0.014, 54, wave=fold(0.014))
    parts.add(tube(hem + [hem[0]], 0.010, 6), 'gold', 'gown2', smooth=80)
    waist = oval(0.300, 0.272, 0.352, 40)
    parts.add(tube(waist + [waist[0]], 0.012, 6), 'gold', 'waist', smooth=80)
    # ---- the boa: over the shoulders, its ends hanging before her
    loop = []
    for a in spread(-62, 242, 40):
        r = math.radians(a)
        loop.append(Vector((0.300 * math.cos(r), 0.262 * math.sin(r) + 0.005, 0.548 + 0.030 * math.sin(r))))
    for path, bone, count in ((loop, 'chest', 300),
                              ([Vector((0.135, -0.235, 0.535)), Vector((0.165, -0.292, 0.44)), Vector((0.170, -0.300, 0.33)), Vector((0.180, -0.320, 0.21))], 'boa.L', 90),
                              ([Vector((-0.135, -0.235, 0.535)), Vector((-0.160, -0.295, 0.45)), Vector((-0.165, -0.300, 0.36)), Vector((-0.170, -0.310, 0.29))], 'boa.R', 70)):
        for i in range(count):
            t = (i + rng.random()) / count * (len(path) - 1)
            k = min(int(t), len(path) - 2)
            p = path[k].lerp(path[k + 1], t - k)
            ahead = (path[k + 1] - path[k]).normalized()
            side = ahead.orthogonal().normalized()
            out = Matrix.Rotation(rng.random() * 2 * math.pi, 3, ahead) @ side
            hugs = bone
            if bone != 'chest':
                share = between(0.0, 0.5, t / (len(path) - 1))
                hugs = {'chest': 1 - share, bone: share}
            petal(parts, p, out + ahead * rng.uniform(-0.7, 0.7) + Vector((0, 0, -0.25)), ahead, rng.uniform(0.060, 0.105), 0.028, 'boa', hugs, rng.random(), lift=0.1, curl=0.35,
                  cup=0.3, rows=3)
    # pearls over the boa's front
    for i in range(17):
        a = math.radians(-150 + 120 * i / 16)
        drop = 0.050 * (1 - ((i - 8) / 8) ** 2)
        parts.add(ball(0.0165, n=9, m=6), 'pearl', 'chest', at=place((0.262 * math.cos(a), 0.300 * math.sin(a) - 0.022, 0.505 - drop)))


def _arm(parts, side, s):
    x = s * ARM_X
    bones = chain(('uarm' + side, 'farm' + side, 'hand' + side), (ELBOW + 0.035, ELBOW - 0.035, WRIST - 0.010))
    parts.add(paint(loft([(x, 0, ELBOW + 0.02, 0.036, 0.038), (x, 0, SHOULDER - 0.06, 0.041, 0.044), (x - s * 0.010, 0, SHOULDER, 0.045, 0.050), (x - s * 0.04, 0, SHOULDER + 0.035, 0.030, 0.034)],
                        12), lambda p, n: lerp(LIME, GREEN, 0.5)), 'skin', 'uarm' + side, smooth=80)
    # a glove up over the elbow, its rim turned
    parts.add(loft([(x, 0, WRIST - 0.045, 0.030, 0.040), (x, 0, WRIST, 0.027, 0.032), (x, 0, WRIST + 0.05, 0.034, 0.036), (x, 0, ELBOW, 0.040, 0.042), (x, 0, ELBOW + 0.055, 0.045, 0.047),
                    (x, 0, ELBOW + 0.075, 0.051, 0.053), (x, 0, ELBOW + 0.086, 0.046, 0.048)], 14), 'glove', bones, smooth=70)
    ring = [Vector((x + 0.036 * math.cos(a), 0.041 * math.sin(a), WRIST + 0.022)) for a in spread(0, 2 * math.pi, 15)]
    for p in ring[:-1]:
        parts.add(ball(0.0095, n=7, m=5), 'pearl', 'farm' + side, at=place(p))
    # hand: a small palm, three long fingers with round pads, a thumb
    parts.add(ball(0.030, 0.048, 0.045, 12, 8), 'glove', 'hand' + side, at=place((x, -0.004, WRIST - 0.040)), smooth=80)
    for i, y in enumerate((-0.036, -0.003, 0.030)):
        fan = (i - 1) * 0.012
        path = [(x, y * 0.8, WRIST - 0.055), (x, y + fan, WRIST - 0.115), (x - s * 0.004, y + fan * 2, WRIST - 0.175)]
        parts.add(tube(path, [0.0145, 0.0125, 0.0120], 7), 'glove', chain(('hand' + side, 'fing' + side, 'tips' + side), (WRIST - 0.050, WRIST - 0.075, WRIST - 0.130)), smooth=80)
        parts.add(ball(0.0195, 0.0195, 0.0185, 9, 7), 'glove', 'tips' + side, at=place(path[-1]))
    parts.add(tube([(x, -0.028, WRIST - 0.025), (x - s * 0.006, -0.062, WRIST - 0.055), (x - s * 0.010, -0.082, WRIST - 0.090)], [0.0150, 0.0125, 0.0120], 7), 'glove', 'thumb' + side, smooth=80)
    parts.add(ball(0.0185, n=9, m=7), 'glove', 'thumb' + side, at=place((x - s * 0.010, -0.082, WRIST - 0.090)))


def blown(p):
    """The throat as full as it gets."""
    d = p - SAC_AT
    return Vector((0, -0.330, 0.610)) + Vector((d.x / SAC[0] * 0.335, d.y / SAC[1] * 0.300, d.z / SAC[2] * 0.300))


def _microphone(parts):
    """Brass, as big as her fist, in her right hand."""
    bone = 'item.R'
    at = place((-ARM_X, 0, WRIST - 0.075), (90, 0, 0))
    parts.add(lathe([(0.004, -0.075), (0.013, -0.070), (0.016, -0.050), (0.0135, 0.0), (0.0165, 0.070), (0.026, 0.092), (0.030, 0.104), (0.026, 0.110), (0.010, 0.112)], 14), 'gold', bone, at=at, smooth=60)
    top = at @ place((0, 0, 0.150))
    parts.add(ball(0.046, n=16, m=10), 'black', bone, at=top, smooth=180)
    for i in range(6):
        a = math.pi * i / 6
        parts.add(tube([Vector((0.0485 * math.cos(b) * math.cos(a), 0.0485 * math.cos(b) * math.sin(a), 0.0485 * math.sin(b))) for b in spread(0, 2 * math.pi, 21)], 0.0032, 5), 'gold', bone, at=top, smooth=80)
    for z in (-0.026, 0.0, 0.026):
        r = math.sqrt(0.0495 ** 2 - z * z)
        parts.add(tube([(r * math.cos(b), r * math.sin(b), z) for b in spread(0, 2 * math.pi, 23)], 0.0055 if z == 0 else 0.0032, 6), 'gold', bone, at=top, smooth=80)


SHAPES = {'throat': ('sac', blown)}
