"""The rook's clips: slow, and the ground knows it. Both fists come down on what stands REACH before it."""
from actor import Actor
from gaits import breathing, gait, steady
from kit import Swing
from rook import BODY

REACH = 1.75

STAND = BODY.stance(
    hips_p=(0, 0.02, -0.05), chest_r=(6, 0, 0), head_r=(-4, 0, 0),
    foot_L_p=(0.30, -0.05, 0.15), foot_L_r=(0, 14, 0), foot_R_p=(-0.30, 0.05, 0.15), foot_R_r=(0, -14, 0),
    hand_L_p=(0.80, -0.16, 0.74), hand_L_r=(-14, 20, 6), hand_R_p=(-0.80, -0.16, 0.74), hand_R_r=(-14, -20, -6),
    elbow_L_p=(1.6, 0.6, 1.0), elbow_R_p=(-1.6, 0.6, 1.0))
A = Actor(BODY, STAND)

UP = dict(hips_p=(0, 0.08, 0.0), hips_r=(-6, 0, 0), waist_r=(-8, 0, 0), chest_r=(-14, 0, 0), head_r=(-6, 0, 0),
          hand_L_p=(0.26, -0.36, 2.40), hand_R_p=(-0.26, -0.36, 2.40), hand_L_r=(-170, 0, 0), hand_R_r=(-170, 0, 0),
          elbow_L_p=(1.4, 0.1, 2.0), elbow_R_p=(-1.4, 0.1, 2.0))
DOWN = dict(hips_p=(0, -0.30, -0.26), hips_r=(24, 0, 0), waist_r=(16, 0, 0), chest_r=(20, 0, 0), head_r=(-30, 0, 0),
            hand_L_p=(0.20, -0.82, 1.34), hand_R_p=(-0.20, -0.82, 1.34), hand_L_r=(-62, 0, 0), hand_R_r=(-62, 0, 0),
            elbow_L_p=(1.4, -0.4, 1.3), elbow_R_p=(-1.4, -0.4, 1.3), foot_L_p=(0.32, -0.42, 0.15), foot_R_p=(-0.32, 0.22, 0.15))
FOLDED = dict(hips_p=(0, 0.10, -0.40), hips_r=(26, 0, 0), waist_r=(18, 0, 0), chest_r=(20, 0, 0), head_r=(10, 0, 0),
              hand_L_p=(0.50, -0.72, 1.02), hand_R_p=(-0.50, -0.72, 1.02), hand_L_r=(-50, 0, 0), hand_R_r=(-50, 0, 0),
              foot_L_p=(0.32, -0.20, 0.15), foot_R_p=(-0.32, 0.30, 0.18), foot_R_r=(24, -14, 0))
GUARD = dict(hips_p=(0, 0.10, -0.16), hips_r=(-2, 0, 0), chest_r=(10, 0, 0), head_r=(6, 0, 0),
             hand_L_p=(-0.10, -0.60, 1.56), hand_R_p=(0.10, -0.66, 1.30), hand_L_r=(-90, -80, 0), hand_R_r=(-90, 80, 0),
             elbow_L_p=(1.3, -0.5, 1.0), elbow_R_p=(-1.3, -0.5, 0.9), foot_R_p=(-0.34, 0.28, 0.15))


def clips():
    out = [steady('idle', 3.6, breathing(3.6, 1.5))]
    walk = steady('walk', 1.3, gait(BODY, 1.3, 1.9, lift=0.20, bob=0.045, sway=0.06, lean=6, twist=9, swing=0.17, tilt=4.5))
    walk.key(0, hips_p=(0, 0, 0))
    out.append(walk)
    run = steady('run', 0.92, gait(BODY, 0.92, 2.7, lift=0.26, bob=0.07, sway=0.05, lean=17, twist=13, swing=0.30, duty=0.5,
                                   tilt=5))
    run.key(0, hips_p=(0, 0, -0.04), hand_L_p=(0.78, -0.22, 0.98), hand_R_p=(-0.78, -0.22, 0.98))
    out.append(run)

    crouch = dict(hips_p=(0, 0.04, -0.20), hips_r=(8, 0, 0), chest_r=(14, 0, 0), hand_L_p=(0.70, 0.10, 0.86),
                  hand_R_p=(-0.70, 0.10, 0.86))
    out.append(A.clip('strike', 2.5, (0, {}), (0.26, crouch), (0.70, UP), (0.86, UP, dict(hips_p=(0, 0.10, 0.02), chest_r=(-17, 0, 0))),
                      (1.0, DOWN), (1.10, DOWN, dict(hips_p=(0, -0.30, -0.31))), (1.45, DOWN),
                      (1.95, dict(hips_p=(0, 0, -0.10), chest_r=(12, 0, 0), foot_L_p=(0.30, -0.14, 0.15))), (2.35, {}), (2.5, {})))
    out.append(A.clip('brace', 0.7, (0, {}), (0.34, GUARD), (0.7, GUARD, dict(hips_p=(0, 0.12, -0.17)))))
    stretch = dict(hips_p=(0, 0, 0.0), chest_r=(-10, 0, 0), head_r=(-10, 0, 0), hand_L_p=(0.98, -0.02, 1.10),
                   hand_R_p=(-0.98, -0.02, 1.10))
    out.append(A.clip('rise', 2.0, (0, FOLDED), (0.40, FOLDED), (1.25, stretch), (1.62, dict(hips_p=(0, 0.02, -0.08))), (2.0, {})))
    out.append(A.clip('kneel', 1.5, (0, {}), (1.0, FOLDED), (1.5, FOLDED)))
    left = dict(hand_L_p=(0.12, -0.50, 1.50), hand_L_r=(-90, -70, 0), chest_r=(-4, -8, 0), hand_R_p=(-0.86, -0.46, 1.36),
                hand_R_r=(-90, 50, 0), head_r=(-14, 0, 0), elbow_L_p=(1.5, -0.2, 1.2), elbow_R_p=(-1.5, -0.2, 1.2))
    right = dict(hand_R_p=(-0.12, -0.50, 1.50), hand_R_r=(-90, 70, 0), chest_r=(-4, 8, 0), hand_L_p=(0.86, -0.46, 1.36),
                 hand_L_r=(-90, -50, 0), head_r=(-14, 0, 0), elbow_L_p=(1.5, -0.2, 1.2), elbow_R_p=(-1.5, -0.2, 1.2))
    out.append(A.clip('cheer', 2.2, (0, {}), (0.36, left), (0.60, right), (0.84, left), (1.08, right), (1.32, left), (1.56, right),
                      (2.0, {}), (2.2, {})))
    knock = dict(hand_L_p=(0.13, -0.62, 1.36), hand_R_p=(-0.13, -0.62, 1.36), hand_L_r=(-90, -80, 0), hand_R_r=(-90, 80, 0),
                 elbow_L_p=(1.6, 0, 1.3), elbow_R_p=(-1.6, 0, 1.3), chest_r=(0, 0, 0), head_r=(-4, 0, 0))
    wide = dict(knock, hand_L_p=(0.42, -0.58, 1.36), hand_R_p=(-0.42, -0.58, 1.36))
    out.append(A.clip('heed', 0.8, (0, {}), (0.26, wide), (0.38, knock), (0.8, knock)))
    return out


SWINGS = ()
