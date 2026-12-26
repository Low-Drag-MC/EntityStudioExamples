"""Jack Twang's clips. His hands lie on the guitar as it hangs; in a song the game moves them over it to what he plays."""
import math

from mathutils import Vector

from actor import Actor
from gaits import breathing
from grooves import add, bounce, dip, ease, feet, hand, hop, loop, nod, sway, swing, tap
from jack import BODY, GUITAR
from kit import Clip, Swing

TURN = GUITAR.to_3x3()


def on(x, y, z):
    """A place on the guitar: across its strings, in front of them, along its neck."""
    return GUITAR @ Vector((x, y, z))


def fret(z):
    f, n = TURN @ Vector((-0.75, -0.55, 0.30)), TURN @ Vector((0.55, -0.80, 0.0))
    return hand('L', on(0.055, 0.050, z), f, n, elbow=(0.95, 0.25, 0.70), curl=30, tip=42)


def strum(x, out=0.0):
    p, f, n = on(x, -0.150 - out, -0.020), TURN @ Vector((0.72, 0.10, 0.62)), TURN @ Vector((0.1, 1, 0.1))
    m = lambda v: (-v[0], v[1], v[2])
    return hand('R', m(p), m(f), m(n), elbow=(1.1, 0.30, 0.90), curl=16, tip=22)


HOLD = {**fret(0.55), **strum(0.0)}
STAND = BODY.stance(hips_p=(0.0, 0.0, -0.030), hips_r=(0, -8, 0), chest_r=(-3, 0, 0), head_r=(4, 6, 0), **HOLD, **feet(0.150, 0.0, 0.110, 14))
actor = Actor(BODY, STAND)
pose = actor.pose
WIDE = {**feet(0.230, 0.0, 0.110, 22), 'hips_p': (0, 0, -0.085)}


def strumming(b, c, wide=0.045, every=0.5):
    """Up and down over the strings, for when nobody moves his hand."""
    k = math.cos(2 * math.pi * b / (2 * every))
    add(c, 'hand_R_p', TURN @ Vector((wide * k, 0, 0)))


def loose(b, c, k=1.0):
    """He is stuffed with straw: everything of him comes a little late."""
    add(c, 'hat_r', (3 * k * dip(b, 0.22), 0, 3 * k * sway(b, 4, 0.4)))
    add(c, 'crow_p', (0, 0, 0.016 * k * dip(b, 0.45)))
    add(c, 'crow_r', (0, 14 * k * sway(b, 8, 0.6), 0))
    add(c, 'crowhead_r', (14 * k * dip(b, 0.10), 10 * k * sway(b, 4, 0.2), 0))


def kick(b, c):
    """On the last two beats a leg goes out."""
    u = max(0.0, 1 - abs(b - 6.9) / 0.9)
    u = u * u * (3 - 2 * u)
    c['foot_L_p'] = c['foot_L_p'].lerp(Vector((0.26, -0.62, 0.52)), u)
    add(c, 'foot_L_r', (-34 * u, 0, 0))
    add(c, 'hips_r', (-9 * u, 0, 5 * u))
    add(c, 'chest_r', (-8 * u, 0, 4 * u))


def clips():
    out = []
    rest = Clip('idle', 4.0, loop=True)
    rest.key(0, **pose({**strum(-0.02, 0.01)}))
    rest.layer(breathing(4.0, 0.9)).layer(lambda t, c: (add(c, 'head_r', (0, 7 * math.sin(2 * math.pi * t / 4), 3 * math.sin(2 * math.pi * t / 4 + 1))), loose(t * 2, c, 0.35)))
    out.append(rest)
    out.append(loop('groove', pose(), bounce(0.040, 3), nod(9), swing(0.045, 4, 5, 4), tap('L', 0, 0, 0), strumming, loose))
    out.append(loop('drive', pose(WIDE), bounce(0.075, 6), nod(16), swing(0.070, 6, 10, 4), tap('L', 0, 0, 0, 0.09, -28), lambda b, c: strumming(b, c, 0.065), lambda b, c: loose(b, c, 1.6),
                    lambda b, c: add(c, 'chest_r', (-7 * (0.5 - 0.5 * math.cos(math.pi * b / 4)), 0, 0))))
    out.append(loop('wild', pose(WIDE, {'hips_p': (0, 0, -0.10)}), hop(0.16, 1.0), nod(20), swing(0.05, 7, 16, 4), lambda b, c: strumming(b, c, 0.085), lambda b, c: loose(b, c, 2.2),
                    lambda b, c: (add(c, 'chest_r', (-14 * max(0.0, math.sin(math.pi * b / 4)), 0, 0)), add(c, 'head_r', (-6 * max(0.0, math.sin(math.pi * b / 4)), 0, 0))), kick))
    sad = Clip('sad', 4.0, loop=True)
    droop = {'hips_p': (0, 0.02, -0.07), 'waist_r': (8, 0, 0), 'chest_r': (18, 0, 0), 'neck_r': (10, 0, 0), 'head_r': (30, 0, 8)}
    hang = {**hand('L', (0.30, -0.10, 0.78), (0.1, -0.1, -1), (-1, 0, 0), curl=4), **hand('R', (0.30, -0.12, 0.78), (0.1, -0.1, -1), (-1, 0, 0), curl=4)}
    sad.key(0, **pose(droop, hang))
    sad.layer(breathing(4.0, 1.5)).layer(lambda t, c: (add(c, 'head_r', (0, 13 * math.sin(2 * math.pi * t / 4), 0)), add(c, 'crow_r', (0, 24 * math.sin(2 * math.pi * t / 4 + 0.6), 0))))
    out.append(sad)
    # ---- once
    hat = {**hand('R', (0.215, -0.215, 2.150), (-0.2, 0.35, 1), (-1, 0.1, 0), elbow=(1.3, -0.1, 1.9), curl=20)}
    low = {**hand('R', (0.62, -0.62, 1.05), (0.7, -0.7, -0.1), (-0.3, 0, 1), elbow=(1.2, 0.3, 1.0), curl=10)}
    out.append(actor.clip('bow', 2.6, (0, {}), (0.40, hat, {'chest_r': (-6, 0, 0), 'head_r': (0, 0, 0)}), (0.62, hat, {'chest_r': (-6, 0, 0)}),
                          (1.10, low, {'hips_p': (0, 0.16, -0.10), 'hips_r': (26, 0, 0), 'waist_r': (18, 0, 0), 'chest_r': (24, 0, 0), 'head_r': (14, 0, 0), 'hat_p': (-0.25, -0.40, -0.35), 'hat_r': (30, 0, 30)}),
                          (1.65, low, {'hips_p': (0, 0.16, -0.10), 'hips_r': (28, 0, 0), 'waist_r': (18, 0, 0), 'chest_r': (24, 0, 0), 'head_r': (10, 0, 0), 'hat_p': (-0.25, -0.40, -0.35), 'hat_r': (30, 0, 30)}),
                          (2.15, hat, {'chest_r': (-3, 0, 0)}), (2.6, {})))
    out.append(actor.clip('fumble', 1.0, (0, {}), (0.10, strum(0.10, 0.02), {'head_r': (16, 6, 0), 'hips_p': (0, 0, -0.10)}),
                          (0.30, strum(0.14, 0.08), fret(0.30), {'chest_r': (-10, 14, 0), 'head_r': (-8, -20, 14), 'hips_p': (0, 0.05, -0.01), 'hat_r': (-16, 0, 14), 'crow_p': (0.05, 0, 0.10), 'foot_L_p': (0.20, -0.18, 0.20)}),
                          (0.55, strum(0.06, 0.03), fret(0.46), {'chest_r': (8, 4, 0), 'head_r': (22, 6, -6), 'hips_p': (0, 0, -0.08), 'hat_r': (6, 0, -4)}), (1.0, {})))
    up = {**hand('R', (0.50, -0.10, 2.50), (0.15, -0.1, 1), (0, -1, 0), elbow=(1.4, 0.1, 1.6), curl=36, tip=46)}
    out.append(actor.clip('cheer', 2.0, (0, {}), (0.22, strum(-0.10, 0.03), {'hips_p': (0, 0, -0.17), 'chest_r': (12, 0, 0), 'head_r': (8, 0, 0)}),
                          (0.45, up, {'hips_p': (0, 0, 0.16), 'chest_r': (-12, 0, 0), 'head_r': (-12, 0, 0), 'foot_L_p': (0.17, -0.10, 0.36), 'foot_R_p': (-0.17, 0.22, 0.36), 'foot_R_r': (40, -14, 0)}),
                          (0.68, up, WIDE, {'hips_p': (0, 0, -0.13), 'chest_r': (-6, 0, 0), 'head_r': (-8, 0, 0)}), (0.90, up, WIDE, {'chest_r': (-10, 0, 0), 'head_r': (-12, 0, 8)}),
                          (1.45, up, WIDE, {'chest_r': (-10, 0, 0), 'head_r': (-12, 0, -8)}), (2.0, {})))
    return out


SWINGS = (Swing('tail1', 110, 9, 1.0, 40), Swing('tail2', 70, 7, 1.2, 50))
