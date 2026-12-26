"""Boom's clips. He sits on his stump; in a song the game moves all four of his fists over the drums."""
import math

from mathutils import Vector

from actor import Actor
from boom import BODY, BRASS, DRUMS, LOW
from gaits import breathing
from grooves import add, bounce, dip, loop, nod, sway, swing
from kit import Clip, aim, euler

FORWARD, DOWN = Vector((0, -1, 0)), Vector((0, 0, -1))


def fist(side, p, stick, down=(0, 0, -1), elbow=None):
    """One of the upper fists: where it is, where its stick points, where its knuckles look."""
    s = 1 if side == 'L' else -1

    def m(v):
        return Vector((s * v[0], v[1], v[2]))
    return {f'hand_{side}_p': m(p), f'hand_{side}_r': aim(FORWARD, DOWN, m(stick), m(down)), f'elbow_{side}_p': m(elbow or (1.7, 0.5, 0.9))}


def lower(side, lift, out, bend, wrist=0.0):
    """A lower arm by its turns: raised to the front and to the side, the elbow bent, the stick tipped."""
    s = 1 if side == 'L' else -1
    return {f'uarm2.{side}_r': euler(-lift, 0, -s * out), f'farm2.{side}_r': euler(-bend, 0, 0), f'hand2.{side}_r': euler(wrist, 0, 0)}


READY = {**fist('L', (0.56, -0.44, 1.22), (-0.25, -0.95, 0.12), (0.1, -0.1, -1)), **fist('R', (0.56, -0.44, 1.22), (-0.25, -0.95, 0.12), (0.1, -0.1, -1)), **lower('L', 30, 8, 62, 88), **lower('R', 30, 12, 62, 88)}
SEAT = {'hips_p': (0, 0.05, -0.140), 'foot_L_p': (0.430, -0.270, 0.115), 'foot_L_r': (0, 26, 0), 'foot_R_p': (-0.300, -0.330, 0.115), 'foot_R_r': (0, -6, 0), 'knee_L_p': (1.0, -1.1, 0.9), 'knee_R_p': (-0.6, -1.4, 0.9)}
STAND = BODY.stance(**READY, **SEAT, chest_r=(4, 0, 0), head_r=(-2, 0, 0))
actor = Actor(BODY, STAND)
pose = actor.pose


def hair(b, c, k=1.0):
    add(c, 'fringe_r', (-9 * k * dip(b, 0.30), 0, 0))
    add(c, 'beard_r', (-12 * k * dip(b, 0.35), 0, 4 * k * sway(b, 4, 0.3)))


def flail(b, c, k=1.0):
    """All four fists up and down in turn, for when nobody moves them."""
    for i, name in enumerate(('hand_L_p', 'hand_R_p')):
        add(c, name, (0, 0, 0.10 * k * math.cos(math.pi * (b + i))))
    for i, side in enumerate('LR'):
        add(c, f'uarm2.{side}_r', (12 * k * math.cos(math.pi * (b + i + 0.5)), 0, 0))


def clips():
    out = []
    rest = Clip('idle', 4.0, loop=True)
    rest.key(0, **pose(lower('L', 10, 8, 30, 40), lower('R', 10, 8, 30, 40)))
    rest.layer(breathing(4.0, 2.2)).layer(lambda t, c: (add(c, 'head_r', (0, 9 * math.sin(2 * math.pi * t / 4), 0)), hair(t, c, 0.25)))
    out.append(rest)
    out.append(loop('groove', pose(), bounce(0.028, 3), nod(9), swing(0.030, 4, 4, 4), flail, hair))
    out.append(loop('drive', pose({'chest_r': (0, 0, 0)}), bounce(0.050, 6), nod(16), swing(0.050, 7, 8, 4), lambda b, c: flail(b, c, 1.5), lambda b, c: hair(b, c, 1.8)))

    def mane(b, c):
        """His whole head goes round."""
        a = math.pi * b
        add(c, 'head_r', (17 * math.cos(a), 0, 15 * math.sin(a)))
        add(c, 'neck_r', (8 * math.cos(a), 0, 7 * math.sin(a)))
    out.append(loop('wild', pose({'chest_r': (-2, 0, 0)}), bounce(0.070, 7), mane, swing(0.060, 8, 11, 4), lambda b, c: flail(b, c, 2.0), lambda b, c: hair(b, c, 2.6)))
    sad = Clip('sad', 4.0, loop=True)
    sad.key(0, **pose(fist('L', (0.50, -0.42, 0.98), (-0.1, -0.7, -0.7)), fist('R', (0.50, -0.42, 0.98), (-0.1, -0.7, -0.7)), lower('L', 8, 4, 14), lower('R', 8, 4, 14),
                      {'waist_r': (8, 0, 0), 'chest_r': (18, 0, 0), 'neck_r': (8, 0, 0), 'head_r': (20, 0, 0), 'beard_r': (-14, 0, 0)}))
    sad.layer(breathing(4.0, 3.0)).layer(lambda t, c: add(c, 'head_r', (0, 11 * math.sin(2 * math.pi * t / 4), 0)))
    out.append(sad)
    high = {**fist('L', (0.72, -0.10, 2.36), (0.25, -0.15, 1), (0.2, 0.9, 0.3), (1.8, 0.2, 1.7)), **fist('R', (0.72, -0.10, 2.36), (0.25, -0.15, 1), (0.2, 0.9, 0.3), (1.8, 0.2, 1.7)), **lower('L', 30, 78, 50, -30), **lower('R', 30, 78, 50, -30)}
    bent = {'waist_r': (14, 0, 0), 'chest_r': (24, 0, 0), 'neck_r': (6, 0, 0), 'head_r': (12, 0, 0)}
    lap = {**fist('L', (0.50, -0.46, 1.02), (-0.5, -0.8, 0.1)), **fist('R', (0.50, -0.46, 1.02), (-0.5, -0.8, 0.1)), **lower('L', 20, 14, 50, 60), **lower('R', 20, 14, 50, 60)}
    out.append(actor.clip('bow', 2.6, (0, {}), (0.45, high, {'chest_r': (-6, 0, 0), 'head_r': (-8, 0, 0)}), (1.10, lap, bent), (1.65, lap, bent, {'head_r': (15, 0, 0)}), (2.10, high, {'head_r': (-8, 0, 0)}), (2.6, {})))
    drop = fist('R', (0.60, -0.40, 1.60), (0.3, -0.5, 0.9))
    out.append(actor.clip('fumble', 1.0, (0, {}), (0.10, {'head_r': (14, 0, 0), 'hips_p': (0, 0.05, -0.17)}), (0.30, drop, lower('L', 60, 30, 70), {'chest_r': (-8, -10, 0), 'head_r': (-14, 24, 8), 'jaw_r': (16, 0, 0), 'fringe_r': (-24, 0, 0)}),
                          (0.56, drop, {'chest_r': (6, 0, 0), 'head_r': (6, -26, -6), 'jaw_r': (10, 0, 0)}), (1.0, {})))
    out.append(actor.clip('cheer', 2.0, (0, {}), (0.24, {'hips_p': (0, 0.05, -0.18), 'chest_r': (16, 0, 0), 'head_r': (12, 0, 0)}),
                          (0.46, high, {'hips_p': (0, 0.05, -0.05), 'chest_r': (-9, 0, 0), 'head_r': (-18, 0, 0), 'jaw_r': (24, 0, 0), 'fringe_r': (-22, 0, 0)}),
                          (0.95, high, {'chest_r': (-7, 0, 5), 'head_r': (-15, 0, 9), 'jaw_r': (20, 0, 0)}), (1.45, high, {'chest_r': (-7, 0, -5), 'head_r': (-15, 0, -9), 'jaw_r': (24, 0, 0)}), (2.0, {})))
    return out


SWINGS = ()
