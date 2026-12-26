"""The bishop's clips. It does not step, it glides, and it does not touch what it breaks: it lifts it and lets go."""
import math

from actor import Actor, moved
from bishop import BODY
from gaits import add, breathing, steady
from kit import Swing

REACH = 3.2

STAND = BODY.stance(
    chest_r=(2, 0, 0), head_r=(4, 0, 0),
    hand_R_p=(-0.34, -0.20, 1.18), hand_R_r=(-90, 0, 0), item_R_p=(0, 0.10, 0), elbow_R_p=(-0.8, 0.4, 0.9),
    hand_L_p=(0.10, -0.30, 1.32), hand_L_r=(-60, -60, 20), elbow_L_p=(0.7, 0.2, 0.9))
A = Actor(BODY, STAND)


def floating(seconds, high):
    def layer(t, c):
        a = 2 * math.pi * t / seconds
        add(c, 'hips_p', (0.01 * math.sin(a), 0, high * (0.5 + 0.5 * math.sin(a * 1.0))))
        add(c, 'chest_r', (0, 1.5 * math.sin(a), 0))
        add(c, 'hand_L_p', (0, 0, 0.012 * math.sin(a + 1)))
    return layer


HIGH = dict(hips_p=(0, 0.04, 0.04), chest_r=(-10, -10, 0), head_r=(-8, 6, 0), hand_R_p=(-0.32, -0.10, 1.70), hand_R_r=(-100, 0, 0),
            hand_L_p=(0.34, -0.30, 1.34), hand_L_r=(-80, 0, 40), elbow_R_p=(-0.9, 0.2, 1.4))
POINT = dict(hips_p=(0, -0.10, -0.02), hips_r=(8, 10, 0), chest_r=(6, 16, 0), head_r=(-4, -20, 0), hand_R_p=(-0.14, -0.50, 1.50),
             hand_R_r=(-32, -16, 0), item_R_p=(0, 0.25, 0), hand_L_p=(0.36, -0.36, 1.26), hand_L_r=(-120, 10, 40),
             elbow_R_p=(-0.9, 0, 1.2))
LIFT = dict(POINT, hips_p=(0, -0.08, 0.05), chest_r=(-6, 14, 0), head_r=(-14, -16, 0), hand_R_p=(-0.14, -0.46, 1.66), hand_R_r=(-62, -14, 0),
            hand_L_p=(0.34, -0.44, 1.62), hand_L_r=(-160, 10, 30))
BREAK = dict(hips_p=(0, -0.04, -0.06), hips_r=(6, 0, 0), chest_r=(12, 4, 0), head_r=(2, 0, 0), hand_R_p=(-0.32, -0.36, 1.12),
             hand_R_r=(-92, 0, 0), item_R_p=(0, 0.10, 0), hand_L_p=(0.16, -0.36, 1.16), hand_L_r=(-70, -60, 0))
BOWED = dict(hips_p=(0, 0.02, -0.26), hips_r=(8, 0, 0), waist_r=(12, 0, 0), chest_r=(16, 0, 0), head_r=(24, 0, 0),
             hand_R_p=(-0.30, -0.30, 1.28), hand_R_r=(-112, 0, 0), hand_L_p=(0.08, -0.30, 1.40), hand_L_r=(-100, -60, 0),
             gownF1_r=(-22, 0, 0), gownB1_r=(20, 0, 0), gownL1_r=(0, 0, -14), gownR1_r=(0, 0, 14),
             gownF2_r=(16, 0, 0), gownB2_r=(-14, 0, 0), gownL2_r=(0, 0, 10), gownR2_r=(0, 0, -10))


def clips():
    out = [steady('idle', 3.8, breathing(3.8), floating(3.8, 0.012))]
    walk = steady('walk', 1.6, breathing(1.6), floating(1.6, 0.03), moved(9))
    walk.key(0, hips_p=(0, 0, 0.02), hips_r=(5, 0, 0), chest_r=(4, 0, 0), hand_R_p=(-0.34, -0.24, 1.24), item_R_p=(0, 0, 0))
    out.append(walk)
    run = steady('run', 1.2, breathing(1.2), floating(1.2, 0.04), moved(24))
    run.key(0, hips_p=(0, 0, 0.05), hips_r=(14, 0, 0), waist_r=(4, 0, 0), chest_r=(4, 0, 0), head_r=(-12, 0, 0),
            hand_R_p=(-0.36, -0.06, 1.26), hand_R_r=(-58, -6, 0), item_R_p=(0, 0, 0), hand_L_p=(0.34, 0.10, 1.12), hand_L_r=(0, 0, 10))
    out.append(run)
    out.append(A.clip('strike', 2.7, (0, {}), (0.45, HIGH), (0.80, POINT), (0.95, POINT), (1.55, LIFT), (1.68, LIFT, dict(hand_R_p=(-0.14, -0.42, 1.74))),
                      (1.80, BREAK), (2.10, BREAK), (2.55, {}), (2.7, {})))
    ward = dict(hips_p=(0, 0.12, -0.04), hips_r=(-6, 0, 0), chest_r=(-4, 0, 0), head_r=(10, 0, 0), hand_R_p=(-0.10, -0.42, 1.36),
                hand_R_r=(-74, 40, 0), hand_L_p=(0.16, -0.46, 1.52), hand_L_r=(-150, -20, 0), item_R_p=(0, 0.2, 0))
    out.append(A.clip('brace', 0.6, (0, {}), (0.28, ward), (0.6, ward, dict(hips_p=(0, 0.14, -0.05)))))
    tall = dict(hips_p=(0, 0, 0.05), chest_r=(-10, 0, 0), head_r=(-12, 0, 0), hand_R_p=(-0.38, -0.20, 1.50), hand_L_p=(0.40, -0.20, 1.40),
                hand_L_r=(-120, 0, 40))
    out.append(A.clip('rise', 1.8, (0, BOWED), (0.35, BOWED), (1.15, tall), (1.8, {})))
    out.append(A.clip('kneel', 1.4, (0, {}), (1.0, BOWED), (1.4, BOWED)))
    bless = dict(tall, hand_R_p=(-0.40, -0.16, 1.74), hand_L_p=(0.42, -0.16, 1.76), hand_L_r=(-170, 0, 20), elbow_L_p=(1, 0.2, 1.3))
    out.append(A.clip('cheer', 2.2, (0, {}), (0.60, bless), (0.95, bless, dict(hips_p=(0, 0, 0.08))), (1.30, bless),
                      (1.65, bless, dict(hips_p=(0, 0, 0.08))), (2.2, {})))
    out.append(A.clip('heed', 0.8, (0, {}), (0.20, dict(item_R_p=(0, 0.02, 0), hand_R_p=(-0.34, -0.22, 1.30))),
                      (0.34, dict(hand_R_p=(-0.34, -0.22, 1.16))), (0.8, dict(chest_r=(-5, 0, 0), head_r=(-4, 0, 0),
                                                                               hand_L_p=(0.30, -0.36, 1.36), hand_L_r=(-130, 0, 30)))))
    return out


SWINGS = tuple(Swing(f'gown{w}1', 70, 9, 0.6, 26) for w in 'FBLR') + tuple(Swing(f'gown{w}2', 45, 6.5, 0.6, 34) for w in 'FBLR')
