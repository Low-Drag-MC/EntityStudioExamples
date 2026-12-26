"""The giant's body of stone, in the table's axes. PARTS says what each bone carries.

Where somebody climbs or stands, a stone's face lies on its collider's (body.json) to about a tenth of a block.
"""
import math

import numpy as np

from stone import Rock, axis_turn, both, box, egg, either, noise, rod, without


def spiral(turns, radius, points=60, begin=0.12):
    """A flat line that winds outwards."""
    t = np.linspace(begin, 1, points)
    a = t * turns * 2 * math.pi
    return np.stack([np.cos(a) * radius * t, np.sin(a) * radius * t], 1)


class Carving:
    """Lines cut into a side of the body, that light runs in."""

    def __init__(self, at, right, up, lines, wide=0.12, group=0):
        self.at, self.right, self.up = (np.asarray(v, float) for v in (at, right, up))
        self.out = np.cross(self.right, self.up)
        self.lines, self.wide, self.group = lines, wide, group
        whole = np.concatenate(lines)
        self.reach = np.linalg.norm(whole, axis=1).max() + 0.4

    def flat(self, p):
        q = p - self.at
        return np.stack([q @ self.right, q @ self.up], 1), q @ self.out

    def far(self, p):
        """To the groove, as if it went straight in."""
        out = np.full(len(p), 9.0)
        two, deep = self.flat(p)
        near = (np.linalg.norm(two, axis=1) < self.reach) & (deep > 0)
        if near.any():
            q = two[near]
            best = np.full(len(q), 9.0)
            for line in self.lines:
                a, b = line[:-1], line[1:]
                ab = b - a
                for i in range(0, len(q), 20000):
                    part = q[i:i + 20000]
                    t = np.clip(((part[:, None] - a[None]) * ab[None]).sum(-1) / (ab * ab).sum(-1)[None], 0, 1)
                    d = np.linalg.norm(part[:, None] - a[None] - t[..., None] * ab[None], axis=-1).min(1)
                    best[i:i + 20000] = np.minimum(best[i:i + 20000], d)
            out[near] = best
        return out

    def groove(self, form):
        """A shape to take away: as deep as the lines are wide."""
        return lambda p: np.maximum(self.far(p) - self.wide, -form(p) - 0.13)


def carved(form, *carvings):
    grooves = [c.groove(form) for c in carvings]

    def cut(p):
        out = grooves[0](p)
        for g in grooves[1:]:
            out = np.minimum(out, g(p))
        return out
    return cut


# ---- what each part is like (right side; the left is its mirror with other stones)

def foot(p):
    d = box(p, (2.6, 0.75, 0.15), (1.55, 0.74, 1.4), 0.4)
    for x, wide in ((1.6, 0.52), (2.66, 0.56), (3.68, 0.5)):
        d = either(d, box(p, (x, 0.56, -1.85), (wide, 0.55, 1.35), 0.32), 0.06)
    return d


def shin(p):
    d = box(p, (2.5, 3.95, 0.02), (1.4, 2.6, 1.33), 0.5)
    # a greave: wide under the knee, in at the ankle
    d = d + 0.2 * np.clip((2.5 - p[:, 1]) / 1.3, 0, 1)
    return either(d, box(p, (2.46, 6.5, -0.62), (1.12, 0.95, 1.0), 0.55), 0.12)


def thigh(p):
    d = box(p, (2.45, 9.3, 0.0), (1.62, 2.5, 1.58), 0.6)
    return either(d, egg(p, (2.7, 11.2, -0.1), (1.85, 1.4, 1.85)), 0.4)


def hips(p):
    d = box(p, (0, 11.9, 0.1), (3.35, 1.3, 2.05), 0.7)
    return either(d, box(p, (0, 10.6, -0.4), (1.2, 1.2, 1.45), 0.5), 0.5)


def spine(p):
    d = box(p, (0, 14.7, 0.0), (2.95, 1.8, 1.8), 0.7)
    return either(d, egg(p, (0, 14.3, -0.9), (2.7, 1.9, 1.9)), 0.6)


def chest(p):
    d = box(p, (0, 17.9, 0.0), (4.35, 2.2, 2.38), 0.8)
    for s in (1, -1):
        d = either(d, box(p, (s * 2.05, 18.0, -2.1), (1.95, 1.5, 1.15), 0.75), 0.25)
        # what goes up to the neck
        d = either(d, egg(p, (s * 2.6, 19.7, -0.7), (2.2, 1.05, 1.5)), 0.4)
    return d


def pad(p):
    d = box(p, (5.55, 19.95, 0.05), (2.0, 1.12, 1.5), 0.6)
    return either(d, egg(p, (5.9, 19.8, 0.45), (2.1, 1.35, 1.9)), 0.3)


def upper_arm(p):
    return box(p, (5.35, 16.4, 0.0), (1.32, 2.7, 1.32), 0.55)


def forearm(p):
    d = box(p, (5.6, 10.9, 0.0), (1.55, 2.65, 1.5), 0.55)
    # heavier on its outer side
    return either(d, egg(p, (6.15, 10.6, 0.3), (1.75, 2.7, 1.75)), 0.3)


def hand(p):
    d = box(p, (5.7, 7.1, -0.05), (1.62, 1.1, 1.55), 0.5)
    for z in (-1.18, -0.42, 0.36, 1.1):
        # the fingers are drawn in under the palm
        d = either(d, box(p, (6.3, 5.75, z), (0.6, 0.8, 0.37), 0.22), 0.03)
        d = either(d, box(p, (5.2, 5.4, z), (0.72, 0.48, 0.36), 0.22), 0.03)
    return either(d, box(p, (4.3, 6.2, -1.0), (0.5, 1.0, 0.5), 0.3, axis_turn(z=-14)), 0.05)


def neck(p):
    d = box(p, (0, 20.8, -0.6), (1.42, 1.1, 1.3), 0.4)
    return either(d, egg(p, (0, 20.2, -1.4), (1.9, 0.9, 1.3)), 0.3)


def head(p):
    d = box(p, (0, 23.0, -1.25), (1.72, 1.56, 1.75), 0.55)
    # a long face as a mask: brows like a bridge that hangs, long nose, cheeks
    d = either(d, box(p, (0, 22.3, -1.75), (1.45, 1.5, 1.55), 0.5), 0.3)
    for s in (1, -1):
        d = either(d, box(p, (s * 0.84, 23.62, -3.12), (0.82, 0.24, 0.46), 0.17, axis_turn(z=s * -15)), 0.10)
        d = either(d, egg(p, (s * 0.98, 22.15, -3.0), (0.62, 0.62, 0.55)), 0.25)
        d = without(d, egg(p, (s * 0.80, 23.02, -3.35), (0.52, 0.34, 0.75)), 0.08)
        # the lids hang too
        d = either(d, box(p, (s * 0.86, 23.24, -2.95), (0.55, 0.11, 0.3), 0.09, axis_turn(z=s * -20)), 0.05)
        # ears that hang low
        d = either(d, box(p, (s * 1.88, 22.6, -1.0), (0.24, 1.05, 0.5), 0.2), 0.08)
        d = without(d, egg(p, (s * 2.15, 22.75, -1.1), (0.2, 0.6, 0.26)), 0.06)
    d = either(d, box(p, (0, 22.65, -3.3), (0.29, 0.85, 0.5), 0.22, axis_turn(x=-9)), 0.16)
    d = either(d, egg(p, (0, 22.0, -3.62), (0.5, 0.33, 0.38)), 0.12)
    return without(d, box(p, (0, 21.3, -2.9), (1.2, 0.2, 1.5), 0.1), 0.08)


def jaw(p):
    d = box(p, (0, 21.0, -2.2), (1.2, 0.5, 1.15), 0.3)
    return either(d, egg(p, (0, 20.8, -3.1), (0.72, 0.52, 0.5)), 0.2)


def ankle(p):
    return egg(p, (2.52, 1.6, 0.0), (1.12, 0.8, 1.1))


def knee(p):
    return egg(p, (2.45, 6.75, 0.1), (1.3, 1.1, 1.25))


def groin(p):
    return rod(p, (0.6, 11.6, 0.0), (2.5, 11.4, 0.0), 1.45)


def waist(p):
    return egg(p, (0, 13.2, 0.1), (2.85, 1.2, 1.85))


def ribs(p):
    return egg(p, (0, 16.0, 0.0), (3.1, 1.1, 2.0))


def armpit(p):
    return rod(p, (3.6, 19.0, 0.0), (5.3, 18.9, 0.0), 1.25)


def elbow(p):
    return egg(p, (5.45, 13.6, 0.0), (1.25, 1.1, 1.25))


def wrist(p):
    return egg(p, (5.65, 8.2, 0.0), (1.3, 0.8, 1.25))


def throat(p):
    return rod(p, (0, 19.6, -0.4), (0, 22.0, -0.9), 1.15)


RIGHT, UP, FRONT, BACK = (1, 0, 0), (0, 1, 0), (0, 0, -1), (0, 0, 1)


def curls(size, spread):
    """Two spirals that begin in one stem."""
    a = spiral(1.75, size)
    left = a * [-1, 1]
    return [a + [spread, 0], left + [-spread, 0],
            np.array([[spread + a[-1, 0], a[-1, 1]], [0, -size * 0.55], [-spread - a[-1, 0], a[-1, 1]]])]


def ring(radius, points=40):
    a = np.linspace(0, 2 * math.pi, points)
    return np.stack([np.cos(a), np.sin(a)], 1) * radius


# groups of lines that light up together: see Looks in the game
ARM_R, ARM_L, LEG_R, LEG_L, BREAST, FACE = range(6)

BREAST_LINES = Carving((0, 18.05, 0), (-1, 0, 0), UP, curls(1.0, 1.95), group=BREAST)
BROW_LINES = Carving((0, 24.12, 0), (-1, 0, 0), UP, [spiral(1.6, 0.27)], wide=0.06, group=FACE)
FOREARM_LINES = Carving((0, 11.0, 0.2), (0, 0, -1), UP, [spiral(2.0, 1.0), np.array([[0, 0.95], [0, 1.9]]), np.array([[0, -0.95], [0, -1.9]])], group=ARM_R)
THIGH_LINES = Carving((2.5, 9.5, 0), (-1, 0, 0), UP, [spiral(1.75, 0.95), np.array([[0.0, -0.9], [0.0, -1.6]])], group=LEG_R)


class Part:
    def __init__(self, name, bone, form, low, high, size, both=False, carvings=(), root=False, step=0.07, **rock):
        self.name, self.bone, self.form, self.low, self.high = name, bone, form, low, high
        self.size, self.both, self.carvings, self.root, self.step, self.rock = size, both, carvings, root, step, rock


PARTS = [
    Part('foot', 'foot', foot, (0.8, -0.1, -3.4), (4.4, 1.7, 1.8), (1.5, 1.2, 1.5), both=True, step=0.065),
    Part('shin', 'shin', shin, (0.9, 1.2, -1.8), (4.1, 7.7, 1.6), (1.75, 1.35, 1.75), both=True),
    Part('thigh', 'thigh', thigh, (0.6, 6.5, -2.1), (4.7, 12.8, 1.9), (2.1, 1.7, 2.1), both=True, carvings=(THIGH_LINES,)),
    Part('hips', 'hips', hips, (-3.6, 9.2, -2.2), (3.6, 13.4, 2.4), (2.1, 1.35, 1.9)),
    Part('spine', 'spine', spine, (-3.2, 12.3, -3.0), (3.2, 16.7, 2.0), (2.2, 1.4, 1.9)),
    Part('chest', 'chest', chest, (-4.8, 15.5, -3.5), (4.8, 20.9, 2.6), (2.9, 2.1, 2.3), carvings=(BREAST_LINES,), step=0.08),
    Part('pad', 'shoulder', pad, (3.4, 18.2, -1.8), (8.2, 21.4, 2.6), (2.7, 1.9, 2.3), both=True, step=0.075),
    Part('upper_arm', 'upper_arm', upper_arm, (3.9, 13.5, -1.5), (6.8, 19.3, 1.5), (1.9, 1.5, 1.9), both=True),
    Part('forearm', 'forearm', forearm, (3.9, 7.9, -1.6), (8.1, 13.7, 2.2), (2.2, 1.6, 2.0), both=True, carvings=(FOREARM_LINES,)),
    Part('hand', 'hand', hand, (3.6, 4.7, -1.8), (7.5, 8.4, 1.7), (1.7, 1.4, 1.3), both=True, step=0.065, gap=0.035),
    Part('neck', 'neck', neck, (-2.0, 19.2, -2.9), (2.0, 22.1, 0.9), (1.5, 1.0, 1.4)),
    Part('head', 'head', head, (-2.4, 20.6, -4.3), (2.4, 24.8, 0.7), (4.0, 3.0, 2.8), carvings=(BROW_LINES,), step=0.05, gap=0.015,
         flat=None, uneven=0.02, tilt=0.01, edge=0.05),
    Part('jaw', 'jaw', jaw, (-1.5, 20.1, -3.8), (1.5, 21.7, -0.9), (2.2, 1.6, 1.8), step=0.055, gap=0.015, flat=None, uneven=0.02),
]

# what holds the stones together: roots, dark in the joints
ROOTS = [
    Part('ankle', 'shin', ankle, (1.2, 0.7, -1.3), (3.8, 2.5, 1.3), 1, both=True),
    Part('knee', 'shin', knee, (1.0, 5.5, -1.4), (3.9, 8.0, 1.5), 1, both=True),
    Part('groin', 'hips', groin, (-1.0, 9.8, -1.7), (4.2, 13.2, 1.7), 1, both=True),
    Part('waist', 'spine', waist, (-3.0, 11.8, -2.0), (3.0, 14.6, 2.2), 1),
    Part('ribs', 'chest', ribs, (-3.3, 14.7, -2.2), (3.3, 17.3, 2.2), 1),
    Part('armpit', 'shoulder', armpit, (2.2, 17.5, -1.5), (6.8, 20.4, 1.5), 1, both=True),
    Part('elbow', 'forearm', elbow, (4.0, 12.3, -1.5), (6.9, 14.9, 1.5), 1, both=True),
    Part('wrist', 'hand', wrist, (4.2, 7.2, -1.5), (7.1, 9.2, 1.5), 1, both=True),
    Part('throat', 'neck', throat, (-1.3, 18.3, -2.2), (1.3, 23.2, 0.9), 1),
]


def mirrored(form):
    return lambda p: form(p * [-1, 1, 1])


def twisted(form, at, seed):
    """Roots wound round a form whose middle is at."""
    def far(p):
        q = p - np.asarray(at, float)
        a = np.arctan2(q[:, 2], q[:, 0]) * 3 + q[:, 1] * 2.6 + 1.6 * noise(p, 0.9, seed)
        strands = np.abs(np.sin(a * 1.5 + 1.8 * noise(p, 0.6, seed + 1)))
        return form(p) + 0.16 - 0.17 * strands ** 0.6 + 0.03 * noise(p, 0.2, seed + 2)
    return far
