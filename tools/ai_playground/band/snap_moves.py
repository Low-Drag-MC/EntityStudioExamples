"""Old Snap's clips. He stands behind his bass, turned to it; in a song the game moves his hands over its strings."""
import math

from mathutils import Vector

from actor import Actor
from gaits import breathing
from grooves import add, bounce, dip, feet, hand, hop, loop, nod, sway, swing, tap
from kit import Clip, Swing
from snap import BASS, BODY

TURN = BASS.to_3x3()


def on(x, y, z):
    """A place on the bass: across its strings, in front of them, up from the floor."""
    return BASS @ Vector((x, y, z))


# he stands turned to the bass, and what a hand does is told in his chest's space
HIPS, CHEST = 10.0, 16.0


def held(p, f, n):
    """Places and ways of the bass for a chest turned to it by HIPS and CHEST."""
    from kit import euler
    back = euler(6, HIPS + CHEST).inverted()
    pivot = BODY.at['chest']
    return back @ (p - pivot) + pivot, back @ f, back @ n


def fret(z):
    p, f, n = held(on(0.02, 0.035, z), TURN @ Vector((-0.86, -0.45, 0.20)), TURN @ Vector((-0.40, -0.90, 0.0)))
    return hand('L', p, f, n, elbow=(1.3, 0.35, 1.0), curl=34, tip=44)


def pluck(x, out=0.0):
    p, f, n = held(on(x, -0.150 - out, 1.12), TURN @ Vector((0.86, 0.25, -0.40)), TURN @ Vector((0.2, 1, 0.1)))
    m = lambda v: (-v[0], v[1], v[2])
    return hand('R', m(p), m(f), m(n), elbow=(1.5, 0.1, 0.9), curl=18, tip=26)


HOLD = {**fret(1.50), **pluck(-0.02)}
STAND = BODY.stance(hips_p=(-0.02, 0.03, -0.020), hips_r=(0, HIPS, 0), chest_r=(6, CHEST, 0), head_r=(-2, -18, 0), **HOLD, **feet(0.235, 0.02, 0.100, 14))
actor = Actor(BODY, STAND)
pose = actor.pose


def plucking(b, c, wide=0.03):
    add(c, 'hand_R_p', TURN @ Vector((wide * math.cos(2 * math.pi * b), 0, 0)))


def tail(b, c, k=1.0):
    for i, (bone, late) in enumerate((('tail1', 0.0), ('tail2', 0.35), ('tail3', 0.7))):
        add(c, bone + '_r', (2 * k * dip(b, late), 9 * k * (1 + 0.4 * i) * sway(b, 4, late), 0))


def hat(b, c, k=1.0):
    add(c, 'hat_p', (0, 0, 0.012 * k * dip(b, 0.35)))
    add(c, 'hat_r', (3 * k * dip(b, 0.25), 0, 0))


def lean(b, c, k=1.0):
    """The bass rocks on its peg with him."""
    w = sway(b, 4, 0.05)
    add(c, 'bass_r', (0, 3 * k * w, 2.0 * k * w))


def clips():
    out = []
    rest = Clip('idle', 4.0, loop=True)
    rest.key(0, **pose())
    rest.layer(breathing(4.0, 1.4)).layer(lambda t, c: (tail(t, c, 0.7), add(c, 'head_r', (0, 5 * math.sin(2 * math.pi * t / 4), 0))))
    out.append(rest)
    out.append(loop('groove', pose(), bounce(0.028, 2), nod(6, 0.12), swing(0.050, 4, 0, 4), tap('R', 0, 0, 0, 0.05, -18), plucking, tail, hat, lean))
    out.append(loop('drive', pose({'hips_p': (-0.02, 0.03, -0.045)}), bounce(0.050, 4), nod(11, 0.12), swing(0.080, 7, 4, 4), tap('R', 0, 0, 0, 0.07, -26), plucking, lambda b, c: tail(b, c, 1.7), lambda b, c: hat(b, c, 2),
                    lambda b, c: lean(b, c, 1.8)))
    out.append(loop('wild', pose({'hips_p': (-0.02, 0.05, -0.05)}), hop(0.07, 1.0), nod(15, 0.12), swing(0.09, 9, 6, 4), plucking, lambda b, c: tail(b, c, 2.6), lambda b, c: hat(b, c, 3.2), lambda b, c: lean(b, c, 2.0)))
    sad = Clip('sad', 4.0, loop=True)
    wipe = {**hand('L', (0.30, -0.42, 1.36), (-0.4, -0.4, 0.8), (0, 1, 0.2), elbow=(1.2, 0.2, 0.9), curl=16)}
    sad.key(0, **pose({'hips_p': (0, 0.03, -0.06), 'waist_r': (6, 0, 0), 'chest_r': (18, CHEST, 0), 'neck_r': (10, 0, 0), 'head_r': (24, -14, 0), 'hat_r': (12, 0, 0), 'hat_p': (0, -0.05, 0.0),
                       'tail1_r': (14, 0, 0), 'tail2_r': (10, 0, 0)}))
    sad.layer(breathing(4.0, 1.8)).layer(lambda t, c: add(c, 'head_r', (0, 9 * math.sin(2 * math.pi * t / 4), 0)))
    out.append(sad)
    doff = {**hand('R', (0.300, -0.030, 2.020), (-0.3, 0.3, 1), (-1, 0, 0), elbow=(1.5, -0.1, 1.8), curl=22)}
    down = {**hand('R', (0.52, -0.55, 1.20), (0.6, -0.7, -0.2), (-0.3, 0, 1), elbow=(1.4, 0.3, 1.0), curl=14)}
    out.append(actor.clip('bow', 2.6, (0, {}), (0.42, doff), (0.62, doff, {'chest_r': (0, CHEST, 0)}),
                          (1.10, down, {'hips_p': (0, 0.14, -0.05), 'hips_r': (15, HIPS, 0), 'waist_r': (14, 0, 0), 'chest_r': (22, CHEST, 0), 'head_r': (6, -20, 0), 'hat_p': (-0.20, -0.42, -0.42), 'hat_r': (24, 0, 34),
                                         'tail1_r': (-20, 0, 0)}),
                          (1.65, down, {'hips_p': (0, 0.14, -0.05), 'hips_r': (16, HIPS, 0), 'waist_r': (14, 0, 0), 'chest_r': (23, CHEST, 0), 'head_r': (3, -20, 0), 'hat_p': (-0.20, -0.42, -0.42), 'hat_r': (24, 0, 34),
                                         'tail1_r': (-20, 0, 0)}), (2.15, doff), (2.6, {})))
    out.append(actor.clip('fumble', 1.0, (0, {}), (0.10, pluck(0.08, 0.02), {'head_r': (14, -18, 0), 'hips_p': (-0.02, 0.03, -0.07)}),
                          (0.30, pluck(-0.16, 0.10), {'chest_r': (-6, CHEST - 8, 0), 'head_r': (-10, 4, -10), 'jaw_r': (18, 0, 0), 'hat_p': (0, 0, 0.09), 'hat_r': (-14, 0, 10), 'bass_r': (0, -14, 5), 'tail1_r': (-14, 14, 0)}),
                          (0.56, pluck(0.0, 0.02), {'chest_r': (11, CHEST, 0), 'head_r': (14, -22, 4), 'bass_r': (0, 5, -2), 'hat_p': (0, 0, -0.005)}), (1.0, {})))
    up = {**hand('R', (0.52, -0.22, 2.02), (0.2, -0.2, 1), (0, -1, 0), elbow=(1.6, 0.2, 1.4), curl=6)}
    out.append(actor.clip('cheer', 2.0, (0, {}), (0.24, {'hips_p': (-0.02, 0.03, -0.12), 'chest_r': (14, CHEST, 0), 'head_r': (8, -14, 0)}),
                          (0.48, up, {'hips_p': (-0.02, 0.02, 0.03), 'chest_r': (-6, CHEST - 6, 0), 'head_r': (-22, -10, 0), 'jaw_r': (26, 0, 0), 'bass_r': (0, 0, 3), 'tail1_r': (-24, 0, 0), 'tail2_r': (-14, 0, 0)}),
                          (0.95, up, {'chest_r': (-5, CHEST - 6, 0), 'head_r': (-20, -14, 6), 'jaw_r': (20, 0, 0), 'tail1_r': (-20, 14, 0), 'tail2_r': (-14, 14, 0)}),
                          (1.45, up, {'chest_r': (-5, CHEST - 6, 0), 'head_r': (-20, -6, -6), 'jaw_r': (24, 0, 0), 'tail1_r': (-20, -14, 0), 'tail2_r': (-14, -14, 0)}), (2.0, {})))
    return out


SWINGS = ()
