"""The king's clips: he leans on his sword until he has to lift it, and then once is enough."""
from actor import Actor
from gaits import breathing, gait, steady
from king import BODY
from kit import Swing

REACH = 1.85

STAND = BODY.stance(
    chest_r=(2, 0, 0), head_r=(2, 0, 0),
    foot_L_p=(0.22, -0.02, 0.13), foot_L_r=(0, 16, 0), foot_R_p=(-0.22, 0.02, 0.13), foot_R_r=(0, -16, 0),
    hand_R_p=(-0.03, -0.46, 1.66), hand_R_r=(90, 0, 0), elbow_R_p=(-1.2, -0.1, 1.3),
    hand_L_p=(0.05, -0.47, 1.80), hand_L_r=(80, 30, 0), elbow_L_p=(1.2, -0.1, 1.3))
A = Actor(BODY, STAND)

SHOULDER = dict(hand_R_p=(-0.42, -0.28, 1.62), hand_R_r=(-128, 6, 0), elbow_R_p=(-1.0, 0.5, 1.2),
                hand_L_p=(0.46, -0.10, 1.10), hand_L_r=(-10, 10, 0), elbow_L_p=(1.2, 0.6, 1.3))
HIGH = dict(hips_p=(0, 0.10, 0.02), hips_r=(-6, -16, 0), waist_r=(-6, -6, 0), chest_r=(-12, -8, 0), head_r=(4, 26, 0),
            hand_R_p=(-0.10, -0.10, 2.44), hand_R_r=(-152, 0, 0), elbow_R_p=(-1.2, -0.2, 2.2),
            hand_L_p=(-0.02, -0.02, 2.36), hand_L_r=(-152, 0, 0), elbow_L_p=(1.2, -0.2, 2.2),
            foot_L_p=(0.20, -0.20, 0.13), foot_R_p=(-0.24, 0.26, 0.13), foot_R_r=(0, -34, 0))
CLEFT = dict(hips_p=(0, -0.34, -0.26), hips_r=(16, 12, 0), waist_r=(12, 6, 0), chest_r=(16, 6, 0), head_r=(-26, -18, 0),
             hand_R_p=(-0.04, -0.66, 1.42), hand_R_r=(2, 0, 0), elbow_R_p=(-1.1, -0.2, 1.2),
             hand_L_p=(0.04, -0.52, 1.40), hand_L_r=(2, 0, 0), elbow_L_p=(1.1, -0.2, 1.2),
             foot_L_p=(0.20, -0.62, 0.13), foot_R_p=(-0.24, 0.30, 0.17), foot_R_r=(18, -30, 0))
KNELT = dict(hips_p=(0, 0.04, -0.58), hips_r=(4, 0, 0), waist_r=(8, 0, 0), chest_r=(16, 0, 0), head_r=(30, 0, 0),
             foot_L_p=(0.22, -0.40, 0.13), foot_L_r=(0, 6, 0), foot_R_p=(-0.20, 0.46, 0.20), foot_R_r=(64, 0, 0),
             hand_R_p=(-0.03, -0.62, 1.92), hand_R_r=(62, 0, 0), hand_L_p=(0.05, -0.62, 2.04), hand_L_r=(56, 30, 0))


def clips():
    out = [steady('idle', 4.0, breathing(4.0, 1.2))]
    walk = steady('walk', 1.14, gait(BODY, 1.14, 1.9, lift=0.15, bob=0.03, sway=0.03, lean=4, twist=8, tilt=3))
    walk.key(0, hips_p=(0, 0, 0), chest_r=(0, 0, 0), **SHOULDER)
    out.append(walk)
    run = steady('run', 0.80, gait(BODY, 0.80, 2.6, lift=0.22, bob=0.05, sway=0.03, lean=14, twist=11, duty=0.5))
    run.key(0, hips_p=(0, 0, -0.03), chest_r=(0, 0, 0), **SHOULDER)
    out.append(run)
    drawn = dict(hand_R_p=(-0.30, -0.50, 1.66), hand_R_r=(-20, 30, 0), hand_L_p=(-0.10, -0.52, 1.60), hand_L_r=(-20, 30, 0), chest_r=(2, -8, 0))
    out.append(A.clip('strike', 2.8, (0, {}), (0.34, drawn), (0.86, HIGH), (1.06, HIGH, dict(hips_p=(0, 0.13, 0.03), hand_R_r=(-160, 0, 0), hand_L_r=(-160, 0, 0))),
                      (1.20, CLEFT), (1.32, CLEFT, dict(hips_p=(0, -0.35, -0.30))), (1.75, CLEFT), (2.25, drawn), (2.7, {}), (2.8, {})))
    guard = dict(hips_p=(0, 0.10, -0.14), hips_r=(-2, -10, 0), chest_r=(4, -4, 0), head_r=(8, 12, 0), hand_R_p=(-0.30, -0.44, 1.60), hand_R_r=(-66, 56, 0),
                 hand_L_p=(0.34, -0.50, 1.76), hand_L_r=(-66, -40, 0), elbow_R_p=(-1.2, 0, 1.2), elbow_L_p=(1.2, 0, 1.4), foot_R_p=(-0.26, 0.28, 0.13))
    out.append(A.clip('brace', 0.65, (0, {}), (0.30, guard), (0.65, guard, dict(hips_p=(0, 0.12, -0.15)))))
    out.append(A.clip('rise', 2.0, (0, KNELT), (0.45, KNELT), (1.30, dict(chest_r=(-6, 0, 0), head_r=(-8, 0, 0))), (2.0, {})))
    out.append(A.clip('kneel', 2.0, (0, {}), (0.45, dict(chest_r=(-4, 0, 0), head_r=(-10, 0, 0), hips_p=(0, 0.04, -0.04))), (1.35, KNELT),
                      (1.48, KNELT, dict(hips_p=(0, 0.04, -0.62))), (2.0, KNELT)))
    aloft = dict(hips_p=(0, 0, 0.0), chest_r=(-10, 4, 0), head_r=(-16, 0, 0), hand_R_p=(-0.42, -0.14, 2.42), hand_R_r=(-96, 0, 0),
                 elbow_R_p=(-1.2, 0.2, 2.0), hand_L_p=(0.52, -0.10, 1.18), hand_L_r=(-10, 10, 0), elbow_L_p=(1.3, 0.6, 1.4))
    out.append(A.clip('cheer', 2.4, (0, {}), (0.40, drawn), (0.80, aloft), (1.05, aloft, dict(hand_R_p=(-0.42, -0.14, 2.26))),
                      (1.30, aloft), (1.70, aloft), (2.2, {}), (2.4, {})))
    out.append(A.clip('heed', 0.9, (0, {}), (0.30, dict(hand_R_p=(-0.03, -0.46, 1.78), hand_L_p=(0.05, -0.47, 1.92))),
                      (0.42, dict(chest_r=(-3, 0, 0))), (0.9, dict(chest_r=(-6, 0, 0), head_r=(-6, 0, 0)))))
    return out


SWINGS = (Swing('tab1', 120, 11, 1.0, 40), Swing('tab2', 80, 8, 1.0, 55), Swing('cape1', 130, 12, 40, 45), Swing('cape2', 100, 10, 32, 36),
          Swing('cape3', 80, 9, 26, 38))
