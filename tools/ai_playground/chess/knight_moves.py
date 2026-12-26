"""The knight's clips: a warhorse's. It goes over what is in its way, and lands on what it takes."""
import math

from mathutils import Vector

from actor import Actor
from gaits import add, ease, steady
from horse import FRONT, HIND
from kit import Swing, euler
from knight import BODY

REACH = 2.6

STAND = BODY.stance(neck1_r=(-4, 0, 0), neck2_r=(4, 0, 0), head_r=(4, 0, 0), FL_p=(0.19, -0.46, 0.15), BR_p=(-0.20, 0.52, 0.15))
A = Actor(BODY, STAND)
F0, H0 = FRONT['fetlock'], HIND['fetlock']


def breath(seconds):
    def layer(t, c):
        a = 2 * math.pi * t / seconds
        add(c, 'body_p', (0, 0, -0.008 * (1 - math.cos(a)) / 2))
        add(c, 'neck1_r', (1.8 * math.sin(a), 0, 0))
        add(c, 'head_r', (2.4 * math.sin(a - 0.7), 0, 0))
        add(c, 'tail1_r', (0, 0, 7 * math.sin(a)))
        add(c, 'tail2_r', (0, 0, 9 * math.sin(a - 0.8)))
    return layer


def pace(seconds, stride, phases, lift, duty, bob, rock, lean=0.0, beat=1):
    """phases: when each leg's step starts, in rounds. beat: how often the body rises in a round."""
    ground = stride * duty

    def layer(t, c):
        for leg, offset in phases.items():
            front, s = leg[0] == 'F', 1 if leg[1] == 'L' else -1
            p = (t / seconds + offset) % 1.0
            if p < duty:
                u = p / duty
                y, z = ground * (u - 0.5), 0.05 * ease((u - 0.75) / 0.25)
                hoof, shank = 40 * ease((u - 0.70) / 0.30), 26 * (u - 0.4)
            else:
                u = (p - duty) / (1 - duty)
                y, z = ground * (0.5 - ease(u)), lift * math.sin(math.pi * u) + 0.05 * (1 - ease(u / 0.4))
                hoof = 40 * (1 - ease(u / 0.3)) + 62 * math.sin(math.pi * min(1, u * 1.15)) * (1 - u)
                shank = 15.6 * (1 - u) + 34 * math.sin(math.pi * u) - 10.4 * u
            home = F0 if front else H0
            x = s * (FRONT if front else HIND)['x']
            c[leg + '_p'] = Vector((x, home[0] + y, home[1] + z))
            c[leg + '_r'] = euler(hoof, 0)
            if not front:
                c[leg + '_shank_r'] = euler(shank, 0)
        a = 2 * math.pi * t / seconds
        add(c, 'body_p', (0, 0, -bob * (1 + math.cos(beat * a - 0.6))))
        add(c, 'body_r', (lean + rock * math.sin(a), 0, 0))
        add(c, 'neck1_r', (-rock * 0.9 * math.sin(a - 0.4) + 2 * math.sin(beat * a), 0, 0))
        add(c, 'neck2_r', (-rock * 0.4 * math.sin(a - 0.6), 0, 0))
        add(c, 'head_r', (rock * 0.6 * math.sin(a - 0.8), 0, 0))
    return layer


def legs(front, hind, turn=None, shank=None):
    """Both forelegs and both hind legs at places, each (y, z) moved from rest, left a little ahead of right."""
    out = {}
    for s, side in ((1, 'L'), (-1, 'R')):
        lead = -0.05 * s
        out[f'F{side}_p'] = (s * FRONT['x'], F0[0] + front[0] + lead, F0[1] + front[1] + 0.02 * s)
        out[f'B{side}_p'] = (s * HIND['x'], H0[0] + hind[0] + lead, H0[1] + hind[1])
        out[f'F{side}_r'] = ((turn or (0, 0))[0], 0, 0)
        out[f'B{side}_r'] = ((turn or (0, 0))[1], 0, 0)
        out[f'B{side}_shank_r'] = (shank or 0, 0, 0)
    return out


SAT = dict(legs((0.10, 0), (-0.10, 0), None, 26), body_p=(0, 0.16, -0.20), body_r=(-14, 0, 0), neck1_r=(10, 0, 0), neck2_r=(14, 0, 0), head_r=(10, 0, 0))
REAR = dict(legs((-0.10, 0.92), (-0.16, 0), (110, 0), 6), body_p=(0, 0.18, 0.22), body_r=(-50, 0, 0), neck1_r=(18, 0, 0), neck2_r=(16, 0, 0), head_r=(16, 0, 0),
            tail1_r=(-20, 0, 0))
STAMP = dict(legs((-0.34, 0), (0.02, 0), None, 10), body_p=(0, -0.16, -0.24), body_r=(16, 0, 0), neck1_r=(22, 0, 0), neck2_r=(18, 0, 0), head_r=(-14, 0, 0))
BOW = dict(body_p=(0, 0.14, -0.26), body_r=(17, 0, 0), neck1_r=(24, 0, 0), neck2_r=(22, 0, 0), head_r=(26, 0, 0), FL_p=(0.19, -0.92, 0.15), FL_r=(-10, 0, 0),
           FR_p=(-0.19, 0.02, 0.17), FR_r=(80, 0, 0), BL_shank_r=(8, 0, 0), BR_shank_r=(8, 0, 0))


def clips():
    out = [steady('idle', 3.4, breath(3.4))]
    trot = {'FL': 0.0, 'BR': 0.02, 'FR': 0.5, 'BL': 0.52}
    walk = steady('walk', 0.80, pace(0.80, 1.7, trot, 0.24, 0.52, 0.022, 1.2, beat=2))
    walk.key(0, neck1_r=(-6, 0, 0), neck2_r=(6, 0, 0), head_r=(8, 0, 0), tail1_r=(-16, 0, 0))
    out.append(walk)
    gallop = {'BL': 0.0, 'BR': 0.90, 'FL': 0.56, 'FR': 0.44}
    run = steady('run', 0.56, pace(0.56, 3.4, gallop, 0.32, 0.34, 0.05, 6.0, 2))
    run.key(0, neck1_r=(18, 0, 0), neck2_r=(4, 0, 0), head_r=(-12, 0, 0), tail1_r=(-40, 0, 0), tail2_r=(-20, 0, 0))
    out.append(run)

    # the ground it covers and how high it goes is the game's: here only what it does with itself on the way
    flying = dict(legs((-0.30, 0.52), (0.26, 0.26), (96, 40), 52), body_r=(-10, 0, 0), neck1_r=(8, 0, 0), neck2_r=(2, 0, 0), head_r=(-4, 0, 0), tail1_r=(-34, 0, 0))
    push = dict(legs((-0.16, 0.62), (0.20, 0.0), (104, 24), 40), body_p=(0, -0.10, 0.12), body_r=(-34, 0, 0), neck1_r=(14, 0, 0), neck2_r=(10, 0, 0), head_r=(8, 0, 0))
    reach = dict(legs((-0.36, 0.06), (0.06, 0.50), (-6, 60), 40), body_p=(0, 0, 0.06), body_r=(22, 0, 0), neck1_r=(-10, 0, 0), neck2_r=(0, 0, 0), head_r=(-8, 0, 0), tail1_r=(-44, 0, 0))
    out.append(A.clip('leap', 1.9, (0, {}), (0.34, SAT), (0.52, push), (0.80, flying), (1.02, reach), (1.16, STAMP), (1.26, STAMP, dict(body_p=(0, -0.14, -0.32))),
                      (1.52, dict(body_p=(0, 0, -0.06), neck1_r=(6, 0, 0))), (1.9, {})))
    out.append(A.clip('strike', 2.0, (0, {}), (0.30, SAT), (0.72, REAR), (0.90, REAR, dict(body_r=(-53, 0, 0))), (1.06, STAMP),
                      (1.16, STAMP, dict(body_p=(0, -0.14, -0.30))), (1.55, dict(body_p=(0, 0, -0.04))), (2.0, {})))
    shy = dict(legs((-0.06, 0), (-0.14, 0), None, 20), body_p=(0, 0.22, -0.12), body_r=(-9, 0, 0), neck1_r=(-22, 0, 0), neck2_r=(14, 0, 0), head_r=(30, 16, 0))
    out.append(A.clip('brace', 0.6, (0, {}), (0.28, shy), (0.6, shy, dict(body_p=(0, 0.24, -0.13)))))
    out.append(A.clip('rise', 1.9, (0, BOW), (0.40, BOW), (1.05, dict(body_r=(-6, 0, 0), neck1_r=(-14, 0, 0), head_r=(-6, 0, 0))),
                      (1.3, dict(head_r=(16, 0, 10))), (1.5, dict(head_r=(2, 0, -8))), (1.9, {})))
    out.append(A.clip('kneel', 1.4, (0, {}), (1.0, BOW), (1.4, BOW)))
    out.append(A.clip('cheer', 2.2, (0, {}), (0.32, SAT), (0.80, REAR), (1.00, REAR, dict(FL_p=(0.19, -0.70, 1.16), FR_p=(-0.19, -0.36, 0.94))),
                      (1.20, REAR, dict(FL_p=(0.19, -0.36, 0.94), FR_p=(-0.19, -0.70, 1.16))), (1.55, STAMP, dict(body_p=(0, -0.05, -0.10))), (2.2, {})))
    paw = dict(FR_p=(-0.19, -0.66, 0.44), FR_r=(40, 0, 0), body_p=(0, 0.04, -0.01), neck1_r=(6, 0, 0), head_r=(14, 0, 0))
    out.append(A.clip('heed', 0.9, (0, {}), (0.26, paw), (0.42, dict(FR_p=(-0.19, -0.44, 0.16), neck1_r=(6, 0, 0), head_r=(12, 0, 0))),
                      (0.62, dict(neck1_r=(-14, 0, 0), head_r=(-6, 0, 8))), (0.9, dict(neck1_r=(-12, 0, 0), neck2_r=(0, 0, 0), head_r=(6, 0, 0)))))
    return out


SWINGS = (Swing('tail1', 70, 7, 1.5, 50), Swing('tail2', 50, 6, 1.5, 55), Swing('tail3', 36, 5, 1.5, 60),
          Swing('flank.L', 120, 10, 1.0, 22), Swing('flank.R', 120, 10, 1.0, 22), Swing('hem.L', 80, 8, 1.0, 34), Swing('hem.R', 80, 8, 1.0, 34))
