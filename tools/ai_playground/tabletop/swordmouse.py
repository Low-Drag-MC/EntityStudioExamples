"""The sword mouse: a thimble for a helmet, a button for a shield, a pin with a red head for a sword."""
import math

from mathutils import Vector

import mice
from kit import ball, dye, lathe, petal, place, put, shell, spread, tube
from mice import GREY, arm, girdle, head, leg, round_it, smock, tail, trunk

BODY = mice.mouse()
GRIP = Vector((-BODY.m['shoulder_x'], 0, BODY.m['wrist'] - BODY.m['fist']))

dye('plum', (0.250, 0.030, 0.120), vein=(0.16, 0.016, 0.075), edge=(0.50, 0.16, 0.32), dirt=(0.05, 0.006, 0.024), rough=0.88, kind='cloth', scale=1.3, bump=0.2)
dye('silver', (0.560, 0.570, 0.600), vein=(0.42, 0.43, 0.46), edge=(0.92, 0.93, 0.96), dirt=(0.12, 0.12, 0.14), rough=0.28, metal=0.9, bump=0.6, kind='sequins', period=26.0)
dye('horn', (0.240, 0.440, 0.500), vein=(0.15, 0.31, 0.37), edge=(0.55, 0.74, 0.78), dirt=(0.05, 0.10, 0.12), rough=0.25, bump=0.03)
dye('pearl', (0.620, 0.020, 0.020), edge=(1.0, 0.45, 0.40), rough=0.08)


def button(parts, at, turn, r, stuff, bone, thick=0.030, n=26):
    """A coat button with a rim and four holes."""
    m = place(at, turn)
    parts.add(put(lathe([(0.0005, -thick * 0.5), (r * 0.94, -thick * 0.5), (r, -thick * 0.2), (r, thick * 0.35), (r * 0.93, thick * 0.6), (r * 0.80, thick * 0.45), (r * 0.72, thick * 0.12), (0.0005, thick * 0.12)], n), (0, 0, 0)), stuff, bone, at=m, smooth=45)
    for i in range(4):
        a = math.pi / 4 + math.pi / 2 * i
        parts.add(put(lathe([(r * 0.105, 0), (r * 0.105, 0.004), (0.0005, 0.004)], 10), (r * 0.30 * math.cos(a), r * 0.30 * math.sin(a), thick * 0.12)), 'bead', bone, at=m, smooth=40)


def model(parts):
    trunk(parts, GREY)
    head(parts, GREY, ears=1.0)
    tail(parts)
    leg(parts, BODY, None, GREY)
    arm(parts, BODY, 'plum', GREY, low=0.12)
    smock(parts, 'plum', low=0.430, trim='gold')
    girdle(parts, 0.655, 'leather', r=0.024)
    parts.add(put(ball(0.036, 0.018, 0.036, 12, 6), round_it(0, 0.655, 1.0, 0.056)), 'gold', mice.SPINE, smooth=80)
    # ---- the thimble
    profile = [(0.186, 0.000), (0.196, 0.004), (0.196, 0.030), (0.184, 0.036), (0.176, 0.120), (0.160, 0.200), (0.130, 0.242), (0.070, 0.262), (0.0005, 0.266)]
    parts.add(put(lathe(profile, 24), (0, -0.030, 1.375), (4, 0, 0)), 'silver', 'head', smooth=50)
    petal(parts, (0, 0.02, 1.635), (0, 0.55, 1.0), (0, 1, -0.2), 0.30, 0.10, 'plum', 'head', 0.5, lift=0.10, curl=0.50, cup=0.3, rows=6)
    # ---- the shield, on the left arm's outer side
    x = BODY.m['shoulder_x']
    button(parts, (x + 0.075, -0.02, BODY.m['wrist'] + 0.03), (0, 90, 0), 0.225, 'horn', 'farm.L', 0.040)
    # ---- the pin
    gx, _, gz = GRIP
    parts.add(put(ball(0.062, n=16, m=12), (gx, 0.120, gz)), 'pearl', 'item.R', smooth=80)
    parts.add(tube([(gx, 0.10, gz), (gx, -0.50, gz), (gx, -0.86, gz), (gx, -1.00, gz)], [0.020, 0.020, 0.016, 0.002], 8), 'steel', 'item.R', smooth=80)
    parts.add(put(lathe([(0.030, 0), (0.078, 0.010), (0.080, 0.022), (0.030, 0.034)], 16), (gx, -0.055, gz), (90, 0, 0)), 'gold', 'item.R', smooth=50)


SHAPES = {}
