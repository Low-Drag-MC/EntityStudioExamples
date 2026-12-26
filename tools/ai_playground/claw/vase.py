"""The walking vase as a toy: china, or something like it, with a dish for a hat. Nothing on it gives a hold."""
import math

from mathutils import Vector

from kit import ball, curved, dye, lathe, put, ring_of, tube
from sewing import facing

import bmesh

dye('jar', (0.93, 0.94, 0.95), rough=0.09, kind='paper', sheet='jar', bump=0.0, wear=0.0, dirt=(0.30, 0.36, 0.55))
dye('hat', (0.93, 0.94, 0.95), rough=0.09, kind='paper', sheet='hat', bump=0.0, wear=0.0, dirt=(0.30, 0.36, 0.55))
dye('vase_white', (0.840, 0.860, 0.880), rough=0.09, bump=0.0, wear=0.0, dirt=(0.30, 0.36, 0.55))
dye('vase_blue', (0.030, 0.085, 0.420), rough=0.09, bump=0.0, wear=0.2)
dye('vase_gold', (0.900, 0.600, 0.200), rough=0.18, metal=0.92, bump=0.0)
dye('vase_dark', (0.020, 0.018, 0.024), rough=0.3, bump=0.0)
dye('vase_eye', (1.000, 0.270, 0.030), rough=0.10, kind='glow', glow=0.75, bump=0.0)


def shell_of(profile, n):
    """A lathed skin that is open along its back, so that a drawing may end there."""
    bm = bmesh.new()
    own = bm.verts.layers.float_vector.new('Own')
    far = [0.0]
    for a, b in zip(profile, profile[1:]):
        far.append(far[-1] + math.dist(a, b))
    rows = []
    for (r, z), f in zip(profile, far):
        row = []
        for i in range(n + 1):
            a = -math.pi + 2 * math.pi * i / n
            v = bm.verts.new((math.sin(a) * max(r, 1e-4), -math.cos(a) * max(r, 1e-4), z))
            v[own] = Vector((i / n, f / far[-1], 0))
            row.append(v)
        rows.append(row)
    for low_, high_ in zip(rows, rows[1:]):
        for i in range(n):
            bm.faces.new((low_[i], low_[i + 1], high_[i + 1], high_[i]))
    return bm


def model(parts):
    jar = curved([(0.20, 0.250), (0.24, 0.285), (0.34, 0.380), (0.445, 0.560), (0.472, 0.720), (0.430, 0.880), (0.320, 0.985), (0.215, 1.030)], 3)
    parts.add(shell_of(jar, 40), 'jar', 'jar', smooth=180, open_=True)
    parts.add(lathe([(0.0005, 0.240), (0.170, 0.240), (0.212, 0.248), (0.212, 0.262), (0.195, 0.270)], 28), 'vase_gold', 'jar', smooth=50)
    parts.add(lathe(curved([(0.210, 1.015), (0.232, 1.030), (0.232, 1.050), (0.205, 1.065)], 2), 28), 'vase_gold', 'jar', smooth=60)
    # its neck is a dark gap that looks out
    parts.add(lathe(curved([(0.200, 1.050), (0.188, 1.12), (0.186, 1.24), (0.200, 1.355)], 3), 26), 'vase_dark', 'jar', smooth=180)
    for s in (1, -1):
        parts.add(ball(0.066, 0.026, 0.074, 18, 10), 'vase_eye', 'jar', at=facing((s * 0.080, -0.172, 1.195), (s * 0.40, -0.92, 0)), smooth=180)
        parts.add(ball(0.030, 0.014, 0.034, 12, 8), 'pupil', 'jar', at=facing((s * 0.074, -0.198, 1.190), (s * 0.36, -0.93, 0)), smooth=180)
        parts.add(ball(0.011, 0.006, 0.012, 8, 6), 'glint', 'jar', at=facing((s * 0.074 - 0.014, -0.212, 1.206), (s * 0.36, -0.93, 0)), smooth=180)
    # handles, as if it had its hands on its hips
    handle = [(x, 0, z) for x, z in curved([(0.300, 0.985), (0.390, 1.048), (0.485, 1.025), (0.530, 0.925), (0.490, 0.820), (0.440, 0.770)], 3)]
    parts.add(tube(handle, 0.034, 9), 'vase_blue', 'jar', smooth=180, mirror=True)
    parts.add(put(ball(0.045, 0.045, 0.030, 12, 8), (0.450, 0, 0.775)), 'vase_gold', 'jar', smooth=180, mirror=True)

    # the hat
    crown = curved([(0.520, 1.372), (0.505, 1.405), (0.420, 1.450), (0.315, 1.530), (0.200, 1.625), (0.075, 1.670)], 3)
    parts.add(shell_of(crown, 40), 'hat', 'hat', smooth=180, open_=True)
    parts.add(lathe(curved([(0.0005, 1.375), (0.215, 1.378), (0.40, 1.372), (0.512, 1.360), (0.526, 1.366), (0.518, 1.378)], 2), 40), 'vase_white', 'hat', smooth=80)
    parts.add(ring_of([(math.cos(t) * 0.519, math.sin(t) * 0.519, 1.370) for t in [2 * math.pi * i / 40 for i in range(40)]], 0.0135, 6), 'vase_gold', 'hat', smooth=180)
    parts.add(lathe(curved([(0.080, 1.655), (0.092, 1.668), (0.040, 1.690), (0.040, 1.700), (0.062, 1.728), (0.045, 1.765), (0.0005, 1.778)], 3), 18), 'vase_gold', 'hat', smooth=180)

    # legs: a ball, a cup, a round foot
    parts.add(put(ball(0.072, 0.072, 0.060, 14, 10), (0.206, 0, 0.245)), 'vase_gold', 'leg_l', smooth=180, mirror=True)
    parts.add(put(lathe(curved([(0.0005, 0.0), (0.095, 0.004), (0.135, 0.040), (0.120, 0.090), (0.080, 0.130), (0.072, 0.170), (0.098, 0.200), (0.090, 0.226), (0.0005, 0.232)], 3), 20), (0.222, -0.022, 0.0)), 'vase_white', 'leg_l', smooth=180, mirror=True)
    for z, r in ((0.150, 0.076), (0.196, 0.101)):
        parts.add(ring_of([(0.222 + math.cos(t) * r, -0.022 + math.sin(t) * r, z) for t in [2 * math.pi * i / 18 for i in range(18)]], 0.0085, 5), 'vase_blue', 'leg_l', smooth=180, mirror=True)
    for i in (-1, 0, 1):
        parts.add(put(ball(0.036, 0.040, 0.030, 10, 7), (0.222 + i * 0.066, -0.140 + 0.016 * abs(i), 0.030)), 'vase_gold', 'leg_l', smooth=180, mirror=True)
