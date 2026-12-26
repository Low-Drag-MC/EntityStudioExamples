"""Madame Croak's clips. She holds the microphone in her right hand and the whole house in her left. Her mouth is the game's: it
sings the song's words.
"""
import math

from mathutils import Vector

from actor import Actor
from frog import BODY
from gaits import breathing
from grooves import add, bounce, dip, ease, feet, hand, hop, loop, nod, sway, swing
from kit import Clip, Swing

MIC = hand('R', (0.175, -0.375, 0.545), (-0.93, -0.15, -0.29), (-0.21, 0.946, 0.19), elbow=(0.9, 0.0, 0.10), curl=52, tip=60, thumb=0)
HIP = hand('L', (0.365, -0.110, 0.330), (-0.55, -0.60, -0.45), (-0.7, 0.6, 0.1), elbow=(1.3, 0.35, 0.45), curl=16)
OUT = hand('L', (0.620, -0.250, 0.640), (0.86, -0.45, 0.20), (-0.2, -0.2, 1), elbow=(0.9, 0.5, 0.2), curl=6)
HIGH = hand('L', (0.540, -0.100, 0.830), (0.50, -0.15, 0.86), (-0.4, -0.9, 0.1), elbow=(1.2, 0.4, 0.4), curl=4)
HEART = hand('L', (0.150, -0.330, 0.500), (-0.92, -0.2, 0.25), (0, 1, 0), elbow=(0.9, 0.2, 0.1), curl=12)
CALL = hand('L', (0.430, -0.400, 0.620), (0.35, -0.75, 0.55), (0, 0.4, 0.9), elbow=(0.9, 0.4, 0.1), curl=8)

STAND = BODY.stance(hips_p=(0, 0, -0.010), chest_r=(-2, 0, 0), head_r=(0, 0, 0), **MIC, **HIP, **feet(0.120, -0.015, 0.045, 14))
actor = Actor(BODY, STAND)
pose = actor.pose


def along(*keys):
    """The left hand through poses on beats, round and round."""
    keys = list(keys)
    keys.append((keys[0][0] + 8, keys[0][1]))
    names = list(keys[0][1])

    def layer(b, c):
        t = b if b >= keys[0][0] else b + 8
        for (b0, p0), (b1, p1) in zip(keys, keys[1:]):
            if b0 <= t <= b1:
                k = ease(min(1.0, (t - b0) / min(1.2, b1 - b0)))
                for name in names:
                    c[name] = p0[name].slerp(p1[name], k) if name.endswith('_r') else p0[name].lerp(p1[name], k)
                return
    return layer


def hips(k):
    """A gown is worn to be swung."""
    def layer(b, c):
        w = sway(b, 2)
        add(c, 'hips_p', (0.040 * k * w, 0, 0.008 * k * abs(w)))
        add(c, 'hips_r', (0, 7 * k * w, -7 * k * w))
        add(c, 'waist_r', (0, -3 * k * w, 6 * k * w))
        add(c, 'chest_r', (0, -5 * k * w, 5 * k * w))
        add(c, 'head_r', (0, 0, -5 * k * sway(b, 2, 0.1)))
        add(c, 'gown2_r', (0, 0, 6 * k * sway(b, 2, 0.3)))
        add(c, 'lily_r', (4 * k * dip(b, 0.25), 0, 0))
    return layer


def clips():
    out = []
    rest = Clip('idle', 4.0, loop=True)
    low = hand('R', (0.330, -0.220, 0.400), (-0.45, -0.88, -0.10), (-0.55, 0.30, 0.78), elbow=(0.9, 0.3, 0.1), curl=52, tip=60)
    rest.key(0, **pose(low))
    rest.layer(breathing(4.0, 1.6)).layer(lambda t, c: (add(c, 'head_r', (0, 6 * math.sin(2 * math.pi * t / 4), 3 * math.sin(2 * math.pi * t / 4 + 0.8))), hips(0.25)(t, c)))
    out.append(rest)
    out.append(loop('groove', pose(), bounce(0.012, 2), hips(0.9), nod(4), along((0, HIP), (4, CALL), (6.2, OUT))))
    out.append(loop('drive', pose({'chest_r': (-6, 0, 0), 'head_r': (-5, 0, 0)}), bounce(0.020, 4), hips(1.3), nod(6), along((0, OUT), (2, HEART), (4, HIGH), (6, CALL)),
                    lambda b, c: add(c, 'head_r', (0, 12 * math.sin(math.pi * b / 4), 0))))
    out.append(loop('wild', pose({'root_r': (0, 0, 0), 'chest_r': (-8, 0, 0), 'head_r': (-9, 0, 0)}), hop(0.055, 1.0), hips(1.5), nod(8), along((0, HIGH), (1, OUT), (2, HIGH), (3, OUT), (4, HIGH), (5, CALL), (6, HIGH), (7, HEART)),
                    lambda b, c: add(c, 'root_r', (0, 360 * ease(max(0.0, (b - 6.0) / 1.7)), 0))))
    sad = Clip('sad', 4.0, loop=True)
    face = {**hand('L', (0.170, -0.400, 0.780), (-0.35, 0.1, 1), (0.1, 1, 0.1), elbow=(1.0, -0.2, 0.2), curl=8), **low}
    sad.key(0, **pose(face, {'hips_p': (0, 0.0, -0.02), 'waist_r': (6, 0, 0), 'chest_r': (10, 0, 0), 'head_r': (13, 0, 6)}))
    sad.layer(breathing(4.0, 2.0)).layer(lambda t, c: (add(c, 'head_r', (0, 8 * math.sin(2 * math.pi * t / 2), 0)), add(c, 'chest_r', (1.5 * max(0.0, math.sin(2 * math.pi * t * 2)), 0, 0))))
    out.append(sad)
    train = {**hand('L', (0.600, 0.060, 0.480), (0.75, 0.1, -0.62), (-0.5, -0.4, -0.6), elbow=(1.0, 0.6, 0.4), curl=6), **hand('R', (0.480, -0.050, 0.420), (0.45, -0.45, -0.7), (-0.8, 0, -0.4), elbow=(1.0, 0.5, 0.2), curl=52, tip=60)}
    bent = {'hips_p': (0, 0.05, -0.05), 'hips_r': (14, 0, 0), 'waist_r': (12, 0, 0), 'chest_r': (14, 0, 0), 'head_r': (10, 0, 0)}
    out.append(actor.clip('bow', 2.6, (0, {}), (0.40, HIGH, {'chest_r': (-8, 0, 0), 'head_r': (-8, 0, 0)}), (1.05, train, bent), (1.60, train, bent, {'head_r': (13, 0, 0)}),
                          (2.05, HEART, {'chest_r': (-4, 0, 0), 'head_r': (-6, 0, 6)}), (2.6, {})))
    slip = hand('R', (0.430, -0.330, 0.640), (0.1, -0.8, 0.6), (-0.7, 0.2, 0.6), elbow=(0.9, 0.0, 0.1), curl=40, tip=50)
    out.append(actor.clip('fumble', 1.0, (0, {}), (0.12, {'head_r': (-10, 0, 0), 'hips_p': (0, 0.02, 0.0)}), (0.30, slip, HEART, {'chest_r': (8, 0, 0), 'head_r': (12, 10, 10), 'hips_p': (0, 0, -0.03)}),
                          (0.55, slip, HEART, {'chest_r': (4, 0, 0), 'head_r': (6, -14, -8)}), (1.0, {})))
    arms = {**HIGH, **hand('R', (0.500, -0.120, 0.840), (0.40, -0.30, 0.86), (-0.3, -0.8, 0.3), elbow=(1.2, 0.4, 0.4), curl=52, tip=60)}
    kiss = hand('L', (0.120, -0.440, 0.700), (-0.6, 0.3, 0.75), (0, 1, 0.1), elbow=(1.0, 0.0, 0.1), curl=10)
    out.append(actor.clip('cheer', 2.0, (0, {}), (0.22, {'hips_p': (0, 0, -0.05), 'chest_r': (8, 0, 0)}), (0.45, arms, {'hips_p': (0, 0, 0.06), 'chest_r': (-10, 0, 0), 'head_r': (-12, 0, 0), **feet(0.12, 0.0, 0.10, 14, 24)}),
                          (0.70, arms, {'chest_r': (-8, 0, 4), 'head_r': (-10, 0, 6)}), (1.05, kiss, {'head_r': (2, 0, 0)}), (1.35, CALL, {'head_r': (-8, 0, 0), 'chest_r': (4, 0, 0)}),
                          (1.60, OUT, {'head_r': (-6, 0, 0)}), (2.0, {})))
    return out


SWINGS = (Swing('boa.L', 90, 7, 1.0, 40), Swing('boa.R', 90, 7, 1.0, 40), Swing('gown2', 150, 9, 0.0, 14))
