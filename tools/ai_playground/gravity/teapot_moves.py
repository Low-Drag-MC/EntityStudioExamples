"""The teapot's clips. It hangs in the air by itself: where it goes and where it looks is the game's."""
import math

from mathutils import Quaternion, Vector

from actor import Actor
from gaits import add, steady
from kit import Clip, euler
from teapot import BODY

STAND = BODY.stance()
A = Actor(BODY, STAND)


def simmer(seconds, hops=6, high=0.006, bob=0.025):
    """The lid trembles on the steam, and it all bobs."""
    def layer(t, c):
        a = 2 * math.pi * t / seconds
        add(c, 'belly_p', (0.010 * math.sin(a), 0, bob * math.sin(a)))
        add(c, 'belly_r', (2.5 * math.sin(a - 0.8), 0, 2.0 * math.cos(a)))
        add(c, 'lid_p', (0, 0, high * abs(math.sin(a * hops / 2)) * (0.6 + 0.4 * math.sin(a))))
        add(c, 'lid_r', (2.2 * math.sin(a * hops / 2 + 1), 0, 2.4 * math.sin(a * hops / 2)))
        for s, side in ((1, '.L'), (-1, '.R')):
            add(c, f'fin{side}_r', (14 * math.sin(2 * a + 0.4 * s), 0, -s * 16 * math.sin(2 * a)))
        add(c, 'spout_r', (2.0 * math.sin(a - 1.2), 2.0 * math.sin(a), 0))
        add(c, 'eye_r', (0, 7 * math.sin(a), 0))
    return layer


def clips():
    out = [steady('idle', 2.0, simmer(2.0))]

    # it boils, its lid jumps higher and higher, it leans back; and spits at half a second
    def boil(t, c):
        k = min(1.0, t / 0.5) if t < 0.5 else max(0.0, 1 - (t - 0.5) / 0.12)
        a = 2 * math.pi * 11 * t
        add(c, 'lid_p', (0, 0, 0.055 * k * abs(math.sin(a / 2))))
        add(c, 'lid_r', (9 * k * math.sin(a / 2 + 0.7), 0, 10 * k * math.sin(a / 2)))
        add(c, 'belly_p', (0.008 * k * math.sin(a * 1.3), 0, 0.006 * k * math.cos(a * 1.1)))

    back = dict(belly_r=(-24, 0, 0), belly_p=(0, 0.09, 0.03), spout_r=(-16, 0, 0), mouth_r=(-12, 0, 0), eye_r=(8, 0, 0), eye_p=(0, -0.012, 0.0))
    back['fin.L_r'], back['fin.R_r'] = (0, 30, 30), (0, -30, -30)
    spit = dict(belly_r=(20, 0, 0), belly_p=(0, -0.12, -0.02), spout_r=(12, 0, 0), mouth_r=(10, 0, 0), mouth_p=(0, -0.03, 0), lid_p=(0, 0.0, 0.14), lid_r=(-24, 0, 8), eye_p=(0, 0.01, 0))
    spit['fin.L_r'], spit['fin.R_r'] = (0, -40, -30), (0, 40, 30)
    shot = A.clip('spit', 1.0, (0, {}), (0.36, back), (0.47, back, dict(belly_p=(0, 0.11, 0.03))), (0.53, spit), (0.62, spit, dict(lid_p=(0, 0, 0.17), belly_p=(0, 0.06, 0.0), belly_r=(-6, 0, 0))),
                  (0.76, dict(lid_p=(0, 0, 0.0), belly_p=(0, 0.03, 0))), (0.82, dict(lid_p=(0, 0, 0.022))), (1.0, {}))
    shot.layer(boil)
    out.append(shot)

    seconds = 0.8
    reel = Clip('reel', seconds, loop=True)
    for control, value in STAND.items():
        reel.key(0, **{control: value})

    def turning(t, c):
        a = 2 * math.pi * t / seconds
        c['belly_r'] = Quaternion(Vector((0.86, 0.3, 0.42)).normalized(), a)
        c['lid_p'] = Vector((0, 0, 0.075 + 0.035 * math.sin(2 * a)))
        c['lid_r'] = euler(16 * math.sin(a), 90 * math.sin(a), 16 * math.cos(a))
        for s, side in ((1, '.L'), (-1, '.R')):
            c[f'fin{side}_r'] = euler(0, s * 30 * math.sin(3 * a), -s * 40 * math.cos(3 * a))
        c['spout_r'] = euler(10 * math.sin(3 * a), 14 * math.cos(3 * a), 0)
        c['eye_r'] = euler(0, 20 * math.sin(2 * a), 0)
    reel.layer(turning)
    out.append(reel)

    out.append(A.clip('hurt', 0.4, (0, {}), (0.07, dict(belly_r=(-22, 14, 10), belly_p=(0, 0.10, 0), lid_p=(0, 0, 0.06), lid_r=(-14, 0, 12))), (0.22, dict(belly_r=(6, -4, -3), lid_p=(0, 0, 0.0))), (0.4, {})))
    # out of the straw, spinning, spout first
    out.append(A.clip('rise', 1.1, (0, dict(root_p=(0, 0, -0.75), belly_r=(0, 0, 0))), (0.16, dict(root_p=(0, 0, -0.75), lid_p=(0, 0, 0.05))), (0.55, dict(root_p=(0, 0, 0.18), belly_r=(-16, 179, 0), lid_p=(0, 0, 0.12))),
                      (0.80, dict(root_p=(0, 0, 0.03), belly_r=(6, 350, 0), lid_p=(0, 0, 0.0))), (1.1, dict(root_p=(0, 0, 0), belly_r=(0, 360, 0)))))
    return out


SWINGS = ()
