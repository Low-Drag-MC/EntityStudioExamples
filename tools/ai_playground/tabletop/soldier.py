"""The tin soldier: red coat, crossed white belts, a tall bearskin and a sabre."""
import math

from mathutils import Vector

from kit import ball, lathe, loft, place, put, slab, spread, tube
from toys import Trunk, arm, belt, dye, epaulette, features, head, hoop, knob, leg, strap, tails, tin_man

BODY = tin_man()
BODY.height = 2.16
TRUNK = Trunk((0.66, 0.160, 0.128, 0.0), (0.76, 0.158, 0.122, 0.0), (0.86, 0.168, 0.126, 0.0), (1.02, 0.212, 0.150, -0.006), (1.12, 0.212, 0.142, 0.0), (1.19, 0.130, 0.105, 0.0), (1.24, 0.092, 0.090, 0.0))
GRIP = Vector((-BODY.m['shoulder_x'], 0, BODY.m['wrist'] - BODY.m['fist']))


def trunk(parts, coat, cuffs, waist='white'):
    """What every soldier wears round his middle: a coat with two rows of buttons."""
    parts.add(TRUNK.mesh(0.64, 0.80, 20, 5), 'white', 'hips', smooth=70)
    parts.add(TRUNK.mesh(0.775, 1.215, 22, 12, 0.006), coat, lambda p: {'waist': 1.0} if p.z < 0.93 else ({'chest': 1.0} if p.z > 1.0 else {'waist': (1.0 - p.z) / 0.07, 'chest': (p.z - 0.93) / 0.07}), smooth=70)
    parts.add(loft([(0, 0, 1.180, 0.112, 0.108), (0, 0, 1.262, 0.118, 0.114), (0, 0, 1.264, 0.100, 0.096)], 18), cuffs, 'neck', smooth=50)
    parts.add(loft([(0, 0, 1.250, 0.121, 0.117), (0, 0, 1.268, 0.122, 0.118), (0, 0, 1.270, 0.100, 0.096)], 18), 'gold', 'neck', smooth=50)
    hoop(parts, TRUNK, 0.800, 0.050, 0.014, waist, 'waist')
    parts.add(put(slab([(-0.036, -0.030), (0.036, -0.030), (0.036, 0.030), (-0.036, 0.030)], 0.020), TRUNK.at(0, 0.800, 0.022)), 'gold', 'waist', bevel=0.006)


def buttons(parts, count=4, spread_=16, bone='chest'):
    for i in range(count):
        z = 0.90 + 0.24 * i / (count - 1)
        for s in (1, -1):
            a = s * (spread_ + 5 * i / count)
            knob(parts, TRUNK.at(a, z, 0.010), TRUNK.out(a, z), 0.017, 'gold', 'waist' if z < 0.94 else 'chest')


def bearskin(parts, z):
    parts.add(put(lathe([(0.190, 0.00), (0.212, 0.03), (0.226, 0.11), (0.228, 0.24), (0.212, 0.36), (0.172, 0.45), (0.108, 0.500), (0.0005, 0.515)], 24, wave=lambda a: 1 + 0.018 * math.sin(9 * a) + 0.012 * math.sin(17 * a + 1)), (0, 0.012, z), (4, 0, 0)),
              'bearskin', 'head', smooth=80)
    chin = []
    for t in spread(-1, 1, 15):
        a = t * 1.9
        chin.append(Vector((0.216 * math.sin(a), -0.205 * math.cos(a) * 0.96, z - 0.190 * math.cos(a * 0.80) + 0.03)))
    parts.add(strap(chin, [Vector((p.x, p.y, 0)) for p in chin], 0.026, 0.010), 'gold', 'head', smooth=60)
    # a red plume at its side
    parts.add(tube([(0.205, 0.0, z + 0.10), (0.236, 0.0, z + 0.22), (0.238, 0.0, z + 0.36), (0.215, 0.0, z + 0.46)], [0.012, 0.034, 0.036, 0.008], 10), 'red', 'head', smooth=80)


def sabre(parts, grip, bone='item.R', long=0.74):
    """Along the fist's grip, forward."""
    x, _, z = grip
    parts.add(tube([(x, 0.085, z), (x, -0.070, z)], [0.019, 0.017], 8), 'gold', bone, smooth=80)
    parts.add(ball(0.028, 0.028, 0.028, 10, 6), 'gold', bone, at=place((x, 0.095, z)))
    parts.add(tube([(x, 0.085, z - 0.004), (x, 0.050, z - 0.062), (x, -0.030, z - 0.066), (x, -0.072, z - 0.010)], 0.012, 7, flat=1.0), 'gold', bone, smooth=80)
    parts.add(put(slab([(-0.030, -0.040), (0.030, -0.040), (0.030, 0.040), (-0.030, 0.040)], 0.016), (x, -0.074, z)), 'gold', bone, bevel=0.005)
    # the blade, its edge down, bent up a little
    loops = []
    for t in spread(0, 1, 9):
        y, up = -0.078 - long * t, 0.085 * t * t
        w = 0.034 * (1 - 0.15 * t) * (1 if t < 0.9 else 0.12)
        loops.append([(x, y, z + up + w), (x + 0.009, y, z + up + w * 0.2), (x, y, z + up - w * 1.15), (x - 0.009, y, z + up + w * 0.2)])
    from kit import rings
    parts.add(rings(loops), 'steel', bone, smooth=30)


def model(parts):
    leg(parts, BODY, 'black', 'white', 0.36, 'red')
    trunk(parts, 'red', 'navy')
    tails(parts, TRUNK, 'red', 'white', 0.800, 0.430)
    buttons(parts)
    for s in (1, -1):
        belt(parts, TRUNK, [(s * 52, 1.150), (s * 8, 1.000), (-s * 40, 0.825)], 0.052, 0.012, 'white', 'chest', 0.010)
        belt(parts, TRUNK, [(s * 128, 1.150), (s * 172, 1.000), (180 + s * 40, 0.825)] if s > 0 else [(-128, 1.150), (-172, 1.000), (-180 + 40, 0.825)], 0.052, 0.012, 'white', 'chest', 0.010)
    p = TRUNK.at(0, 0.985, 0.026)
    parts.add(put(slab([(-0.036, -0.045), (0.036, -0.045), (0.036, 0.045), (-0.036, 0.045)], 0.014), p), 'gold', 'chest', bevel=0.005)
    # a cartridge box behind
    parts.add(put(slab([(-0.085, -0.055), (0.085, -0.055), (0.085, 0.055), (-0.085, 0.055)], 0.055), TRUNK.at(168, 0.79, 0.040), (0, 0, 12)), 'black', 'hips', bevel=0.012)
    arm(parts, BODY, 'red', 'navy', 'white')
    epaulette(parts, BODY)
    head(parts, 1.465, 0.205)
    features(parts, 1.465, 0.205)
    bearskin(parts, 1.560)
    sabre(parts, GRIP)


SHAPES = {}
