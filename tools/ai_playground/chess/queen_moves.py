"""The queen's clips. She goes through what she takes, and it finds out after she has passed."""
from actor import Actor, moved
from gaits import breathing, gait, steady
from kit import Swing
from queen import BODY

REACH = 1.9

STAND = BODY.stance(
    hips_p=(0.02, 0, -0.03), hips_r=(0, -10, 2), chest_r=(-2, 8, -3), head_r=(4, 6, 0),
    hand_R_p=(-0.40, -0.10, 1.12), hand_R_r=(38, 14, 0), elbow_R_p=(-0.9, 0.5, 1.2),
    hand_L_p=(0.38, -0.02, 1.13), hand_L_r=(46, -12, 0), elbow_L_p=(0.9, 0.5, 1.2),
    foot_L_p=(0.10, -0.12, 0.12), foot_R_p=(-0.10, 0.08, 0.12))
A = Actor(BODY, STAND)

COIL = dict(hips_p=(0, 0.10, -0.20), hips_r=(18, -30, 0), waist_r=(10, -14, 0), chest_r=(12, -20, 0), head_r=(-26, 56, 0),
            hand_R_p=(-0.02, -0.34, 1.34), hand_R_r=(30, 108, 0), elbow_R_p=(-0.9, -0.2, 1.3),
            hand_L_p=(0.10, -0.24, 1.18), hand_L_r=(20, 150, 0), elbow_L_p=(0.9, 0.3, 1.3))
THROUGH = dict(hips_p=(0, -0.12, -0.32), hips_r=(34, 14, 0), waist_r=(12, 10, 0), chest_r=(10, 14, 0), head_r=(-46, -20, 0),
               hand_R_p=(-0.62, 0.16, 1.60), hand_R_r=(10, -112, 0), elbow_R_p=(-0.9, 0.8, 1.6),
               hand_L_p=(0.60, 0.22, 1.52), hand_L_r=(10, 128, 0), elbow_L_p=(0.9, 0.8, 1.6),
               foot_L_p=(0.12, -0.42, 0.12), foot_R_p=(-0.12, 0.40, 0.14))
FLICK = dict(hips_p=(0, 0.02, -0.02), hips_r=(0, -6, 0), chest_r=(-6, 6, 0), head_r=(10, 0, 0), hand_R_p=(-0.52, -0.16, 1.26),
             hand_R_r=(62, -20, 0), hand_L_p=(0.50, -0.06, 1.26), hand_L_r=(66, 24, 0))
CURTSY = dict(hips_p=(0, 0.04, -0.34), hips_r=(10, 0, 0), waist_r=(10, 0, 0), chest_r=(14, 0, 0), head_r=(26, 0, 0),
              hand_R_p=(-0.52, 0.10, 1.26), hand_R_r=(20, -60, 0), hand_L_p=(0.52, 0.10, 1.26), hand_L_r=(20, 60, 0),
              gownF1_r=(-26, 0, 0), gownB1_r=(24, 0, 0), gownL1_r=(0, 0, -18), gownR1_r=(0, 0, 18),
              gownF2_r=(20, 0, 0), gownB2_r=(-18, 0, 0), gownL2_r=(0, 0, 12), gownR2_r=(0, 0, -12))


def clips():
    out = [steady('idle', 3.4, breathing(3.4, 1.2))]
    walk = steady('walk', 1.04, gait(BODY, 1.04, 1.9, lift=0.10, bob=0.012, sway=0.035, lean=3, twist=11, swing=0.10, tilt=4.5), moved(7))
    walk.key(0, hips_r=(0, 0, 0), chest_r=(0, 0, 0), hips_p=(0, 0, 0))
    out.append(walk)
    run = steady('run', 0.60, gait(BODY, 0.60, 3.0, lift=0.20, bob=0.03, sway=0.02, lean=24, twist=9, duty=0.42), moved(30))
    run.key(0, hips_p=(0, 0, -0.10), hips_r=(6, 0, 0), chest_r=(6, 0, 0), head_r=(-16, 0, 0), hand_R_p=(-0.46, 0.30, 1.30), hand_R_r=(14, 172, 0),
            hand_L_p=(0.46, 0.30, 1.30), hand_L_r=(14, -172, 0), elbow_R_p=(-0.9, 0.9, 1.6), elbow_L_p=(0.9, 0.9, 1.6))
    out.append(run)
    out.append(A.clip('strike', 2.3, (0, {}), (0.36, COIL), (0.52, COIL, dict(hips_p=(0, 0.14, -0.24))), (0.64, THROUGH),
                      (0.80, THROUGH, dict(hips_p=(0, -0.14, -0.36))), (1.30, THROUGH, dict(hips_p=(0, -0.13, -0.34))),
                      (1.44, FLICK), (1.80, FLICK), (2.3, {})))
    cross = dict(hips_p=(0, 0.12, -0.12), hips_r=(-4, 0, 0), chest_r=(6, 0, 0), head_r=(8, 0, 0), hand_R_p=(0.02, -0.42, 1.52), hand_R_r=(-60, 46, 0),
                 hand_L_p=(-0.02, -0.36, 1.50), hand_L_r=(-60, -46, 0), elbow_R_p=(-0.9, 0, 1.3), elbow_L_p=(0.9, 0, 1.3))
    out.append(A.clip('brace', 0.55, (0, {}), (0.22, cross), (0.55, cross, dict(hips_p=(0, 0.14, -0.13)))))
    tall = dict(hips_p=(0, 0, 0.02), chest_r=(-12, 0, 0), head_r=(-10, 0, 0), hand_R_p=(-0.62, -0.10, 1.50), hand_R_r=(10, -70, 0),
                hand_L_p=(0.62, -0.10, 1.50), hand_L_r=(10, 70, 0))
    out.append(A.clip('rise', 1.7, (0, CURTSY), (0.35, CURTSY), (1.05, tall), (1.7, {})))
    out.append(A.clip('kneel', 1.3, (0, {}), (0.9, CURTSY), (1.3, CURTSY)))
    over = dict(hips_p=(0, 0, 0.02), chest_r=(-10, 0, 0), head_r=(-14, 0, 0), hand_R_p=(-0.14, -0.14, 2.10), hand_R_r=(-60, 38, 0),
                hand_L_p=(0.14, -0.14, 2.10), hand_L_r=(-60, -38, 0), elbow_R_p=(-1, 0.2, 1.8), elbow_L_p=(1, 0.2, 1.8))
    out.append(A.clip('cheer', 2.0, (0, {}), (0.40, over), (0.55, over, dict(hand_R_p=(-0.05, -0.14, 2.06), hand_L_p=(0.05, -0.14, 2.06))),
                      (1.20, over), (1.45, FLICK), (2.0, {})))
    out.append(A.clip('heed', 0.7, (0, {}), (0.24, dict(hand_R_r=(-20, 40, 0), hand_R_p=(-0.30, -0.36, 1.46), hips_r=(0, -4, 0), chest_r=(-4, 4, 0))),
                      (0.7, dict(hand_R_r=(-64, 10, 0), hand_R_p=(-0.20, -0.36, 1.48), hips_r=(0, -4, 0), chest_r=(-4, 4, 0), head_r=(0, 0, 0)))))
    return out


SWINGS = tuple(Swing(f'gown{w}1', 80, 9, 0.6, 30) for w in 'FBLR') + tuple(Swing(f'gown{w}2', 50, 6.5, 0.6, 38) for w in 'FBLR') + (
    Swing('veil1', 170, 15, 55, 48), Swing('veil2', 130, 12, 42, 34), Swing('veil3', 100, 10, 34, 34))
