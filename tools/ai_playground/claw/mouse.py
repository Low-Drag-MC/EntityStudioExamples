"""The king of the mice, small enough to be hugged: a crown with a ring to hang it by, a velvet cloak, and a very long tail."""
import math

from mathutils import Matrix, Vector

from kit import ball, between, curved, dye, lathe, paint, put, ring_of, rings, shell, soft, spread, tube
from sewing import Skin, disc, facing, glass_eye, patch, ribbon, stitches

GREY, PALE = (0.215, 0.200, 0.225), (0.560, 0.520, 0.520)
dye('mouse_plush', GREY, rough=0.85, kind='plush', bump=0.6, painted=True, vein=(0.6, 0.6, 0.62), dirt=(0.25, 0.25, 0.27), wear=0.0)
dye('mouse_pink', (0.850, 0.350, 0.360), rough=0.8, kind='felt', bump=0.25, wear=0.3)
dye('mouse_tooth', (0.900, 0.860, 0.760), rough=0.5, kind='felt', bump=0.1)
dye('mouse_cloak', (0.230, 0.035, 0.330), rough=0.62, kind='plush', scale=2.0, bump=0.18, wear=0.0, fuzz=0.7)
dye('mouse_lining', (0.700, 0.330, 0.060), rough=0.4, kind='cloth', bump=0.12, scale=2.0)
dye('mouse_ermine', (0.880, 0.850, 0.800), rough=0.85, kind='plush', bump=0.8, painted=True, vein=(0.86, 0.85, 0.84), dirt=(0.6, 0.57, 0.55), wear=0.0)
dye('mouse_trim', (0.880, 0.850, 0.800), rough=0.85, kind='plush', bump=0.8, wear=0.0)
dye('mouse_gold', (0.920, 0.600, 0.160), rough=0.24, metal=0.88, bump=0.02)
dye('mouse_velvet', (0.560, 0.016, 0.040), rough=0.65, kind='plush', scale=2.0, bump=0.18, wear=0.0, fuzz=0.7)
dye('mouse_whisker', (0.800, 0.770, 0.720), rough=0.5, bump=0.0, clear=True)

HEAD = Vector((0, -0.02, 0.87))


def grey(p, n):
    front = between(0.30, 0.85, -n.y) * between(HEAD.z + 0.10, HEAD.z - 0.10, p.z)
    return tuple(a + (b - a) * front for a, b in zip(GREY, PALE))


def tail_at(t):
    """From its root to its tip, 0 to 1."""
    return Vector((0.045 * math.sin(t * 5.5), 0.28 + 0.98 * t, 0.180 - 0.115 * between(0, 0.3, t)))


def tail(p):
    y = p.y
    a, b = between(0.60, 0.66, y), between(0.92, 0.98, y)
    root = between(0.36, 0.28, y)
    return {'belly': root, 'tail_1': (1 - a) * (1 - root), 'tail_2': a * (1 - b), 'tail_3': a * b}


def model(parts):
    body = put(lathe(curved([(0.02, 0.0), (0.20, 0.005), (0.31, 0.08), (0.350, 0.24), (0.340, 0.40), (0.27, 0.56), (0.16, 0.66), (0.02, 0.69)], 3), 26), (0, 0, 0))
    skin = Skin(body)
    parts.add(paint(body, lambda p, n: GREY), 'mouse_plush', 'belly', smooth=180)
    parts.add(patch(skin, [(x * 0.215, 0.34 + z * 0.24) for x, z in disc(1, 1, 26)], 0.016, steps=(0.0, 0.5, 0.85, 0.96, 1.0)), 'mouse_pink', 'belly', smooth=60)
    stitches(parts, skin, [skin.front(x * 0.200, 0.34 + z * 0.225)[0] + Vector((0, -0.02, 0)) for x, z in disc(1, 1, 22)], 'thread', 'belly', close=True, lift=0.026, r=0.008)

    # the head runs into a snout
    head = moved_head()
    face = Skin(head)
    parts.add(paint(head, grey), 'mouse_plush', 'head', smooth=180)
    nose = face.front(0, HEAD.z - 0.065)[0]
    parts.add(put(ball(0.052, 0.045, 0.043, 14, 10), nose + Vector((0, -0.012, 0.012))), 'mouse_pink', 'head', smooth=180)
    parts.add(tube([nose + Vector((0, 0.005, -0.035)), nose + Vector((0, 0.022, -0.075)), nose + Vector((0, 0.055, -0.115))], 0.0075, 5), 'dark_thread', 'head', smooth=80)
    for s in (1, -1):
        line = [face.front(s * x, HEAD.z - 0.065 - dz) for x, dz in ((0.004, 0.112), (0.045, 0.128), (0.085, 0.118), (0.110, 0.090))]
        parts.add(tube([p + n * 0.003 for p, n in line], 0.0075, 5), 'dark_thread', 'head', smooth=80)
    parts.add(put(rings([[(-0.034, 0.010, 0), (0.034, 0.010, 0), (0.034, -0.010, 0), (-0.034, -0.010, 0)], [(-0.030, 0.008, -0.060), (0.030, 0.008, -0.060), (0.030, -0.008, -0.060), (-0.030, -0.008, -0.060)]]), nose + Vector((0, 0.050, -0.105))), 'mouse_tooth', 'head', smooth=30)
    glass_eye(parts, face, face.front(0.115, HEAD.z + 0.065)[0], 0.050, 'head', deep=0.72)
    for s in (1, -1):
        a, n = face.front(s * 0.075, HEAD.z + 0.150)
        b, m = face.front(s * 0.165, HEAD.z + 0.135)
        parts.add(tube([a + n * 0.006, (a + b) / 2 + n * 0.016 + Vector((0, 0, 0.018)), b + m * 0.004], [0.012, 0.019, 0.007], 6), 'mouse_tooth', 'head', smooth=80)
        for i, (dz, lift) in enumerate(((0.015, 0.05), (-0.010, 0.0), (-0.035, -0.045))):
            p, n = face.front(s * 0.055, HEAD.z - 0.080 + dz)
            parts.add(tube([p, p + Vector((s * 0.13, -0.012, lift * 0.6)), p + Vector((s * 0.25, 0.035, lift))], [0.0055, 0.0045, 0.0015], 4), 'mouse_whisker', 'head', smooth=80)

    # ears like saucers
    ear = lathe(curved([(0.0005, 0.018), (0.09, 0.012), (0.150, 0.026), (0.176, 0.058), (0.182, 0.040), (0.170, 0.008), (0.11, -0.020), (0.0005, -0.026)], 2), 24)
    cup = lathe([(0.0005, 0.026), (0.09, 0.021), (0.140, 0.032), (0.152, 0.030), (0.12, 0.010), (0.0005, 0.010)], 24)
    turn = facing((0.335, 0.01, 1.115), (0.20, -0.95, 0.16)) @ Matrix.Rotation(math.radians(90), 4, 'X')
    parts.add(paint(ear, lambda p, n: GREY), 'mouse_plush', 'head', at=turn, smooth=180, mirror=True)
    parts.add(cup, 'mouse_pink', 'head', at=turn, smooth=100, mirror=True)

    # the crown, and its ring
    crown = Matrix.Translation((0, 0.0, 1.135))
    band = [(0.170, 0.0), (0.176, 0.01), (0.176, 0.045), (0.172, 0.055), (0.155, 0.055), (0.155, 0.0)]
    parts.add(lathe(band, 28), 'mouse_gold', 'head', at=crown, smooth=40)
    parts.add(lathe(curved([(0.150, 0.03), (0.160, 0.09), (0.135, 0.15), (0.07, 0.175), (0.0005, 0.175)], 3), 24), 'mouse_velvet', 'head', at=crown, smooth=180)
    for i in range(7):
        a = 360 / 7 * i
        spike = rings([[(-0.052, y, 0.045), (0.052, y, 0.045), (0.012, y - 0.020, 0.150), (-0.012, y - 0.020, 0.150)] for y in (-0.160, -0.176)])
        parts.add(spike, 'mouse_gold', 'head', at=crown @ Matrix.Rotation(math.radians(a), 4, 'Z'), smooth=30)
        parts.add(put(ball(0.022, n=10, m=7), (0, -0.190, 0.160)), 'mouse_gold', 'head', at=crown @ Matrix.Rotation(math.radians(a), 4, 'Z'), smooth=180)
        parts.add(put(ball(0.014, 0.010, 0.014, 8, 6), (0, -0.178, 0.028)), 'mouse_velvet' if i % 2 else 'mouse_cloak', 'head', at=crown @ Matrix.Rotation(math.radians(a + 25.7), 4, 'Z'), smooth=180)
    parts.add(ring_of([(math.cos(t) * 0.138, 0, 1.345 + math.sin(t) * 0.138) for t in [2 * math.pi * i / 26 for i in range(26)]], 0.030, 9), 'mouse_gold', 'head', smooth=180)

    # the cloak with its collar of ermine
    def cloth(u, v, off=0.0):
        a = 52 + 256 * u
        z = 0.635 - 0.605 * v
        r = 0.255 + 0.125 * between(0.0, 0.40, v) + 0.020 * v
        fold = (0.010 + 0.030 * v) * math.sin(math.radians(a) * 8)
        return Vector((math.sin(math.radians(a)) * (r + fold + off), -math.cos(math.radians(a)) * (r + fold + off) + 0.02, z))
    us = [0.5 - 0.5 * t for t in spread(1, -1, 41)]
    parts.add(shell(lambda u, v: cloth(1 - u, v), us, spread(0, 1, 9), 0.016), 'mouse_cloak', 'belly', smooth=100)
    parts.add(shell(lambda u, v: cloth(u, v, -0.018), us, spread(0.02, 0.985, 7), 0.004), 'mouse_lining', 'belly', smooth=100)
    parts.add(tube([cloth(u, 1.0, -0.006) + Vector((0, 0, 0.006)) for u in us], 0.026, 7), 'mouse_trim', 'belly', smooth=180)
    spots = [(math.radians(a), z) for a in range(18, 360, 36) for z in ((0.575 if (a // 36) % 2 else 0.65),)]

    def ermine(p, n):
        a = math.atan2(p.x, -p.y) % (2 * math.pi)
        k = max(between(0.080, 0.045, math.hypot(min(abs(a - b), 2 * math.pi - abs(a - b)) * 0.24, (p.z - z) * 0.8)) for b, z in spots)
        return tuple(0.90 + (0.02 - 0.90) * k for _ in range(3))
    collar = lathe(curved([(0.165, 0.555), (0.245, 0.535), (0.285, 0.585), (0.255, 0.660), (0.185, 0.715), (0.130, 0.700)], 3), 56)
    parts.add(paint(collar, ermine), 'mouse_ermine', 'belly', smooth=180)
    parts.add(put(ball(0.036, 0.022, 0.036, 12, 8), (0, -0.285, 0.585)), 'mouse_gold', 'belly', smooth=180)

    # paws and feet
    parts.add(paint(tube([(0.255, -0.05, 0.50), (0.300, -0.17, 0.42), (0.235, -0.275, 0.385)], [0.062, 0.060, 0.050], 10), lambda p, n: GREY), 'mouse_plush', 'belly', smooth=180, mirror=True)
    parts.add(put(ball(0.052, 0.056, 0.048, 12, 8), (0.205, -0.305, 0.385)), 'mouse_pink', 'belly', smooth=180, mirror=True)
    parts.add(put(ball(0.082, 0.140, 0.052, 14, 8), (0.150, -0.275, 0.050), (0, 0, 14)), 'mouse_pink', 'belly', smooth=180, mirror=True)
    line = [tail_at(t) for t in spread(0, 1, 26)]
    parts.add(tube(line, [0.056 - 0.026 * i / 25 for i in range(25)] + [0.012], 9), 'mouse_pink', tail, smooth=180)
    p, n = skin.round(62, 0.20)
    ribbon(parts, p + n * 0.05, n, 'belly')


def moved_head():
    return put(soft([(0, 0.02, -0.315, 0.10, 0.09), (0, 0.0, -0.27, 0.215, 0.215), (0, -0.045, -0.14, 0.295, 0.330), (0, -0.035, 0.00, 0.315, 0.325), (0, 0.0, 0.14, 0.290, 0.275), (0, 0.02, 0.25, 0.205, 0.195), (0, 0.02, 0.305, 0.07, 0.07)], 30, 2), HEAD)
