"""The pawn's clips. Forward is -y; a strike lands on what stands REACH before it."""
from mathutils import Vector

from gaits import breathing, gait, steady
from kit import Clip, Swing
from pawn import BODY

REACH = 1.55

STAND = BODY.stance(
    hips_p=(0.0, 0.01, -0.035), hips_r=(0, -8, 0), chest_r=(-2, 6, 0), head_r=(3, 4, 0),
    foot_L_p=(0.15, -0.10, 0.10), foot_L_r=(0, 6, 0), foot_R_p=(-0.17, 0.09, 0.10), foot_R_r=(0, -28, 0),
    hand_R_p=(-0.40, -0.17, 1.06), hand_R_r=(-90, 0, 0), item_R_p=(0, 0.30, 0), elbow_R_p=(-0.75, 0.35, 0.75),
    hand_L_p=(0.25, -0.27, 1.08), hand_L_r=(-90, -58, 0), elbow_L_p=(0.8, 0.25, 0.8))

# the spear low and level at the side, the shield up: how it marches on an enemy and what it strikes from
READY = dict(hips_p=(0.0, 0.02, -0.10), hips_r=(4, -26, 0), waist_r=(3, 4, 0), chest_r=(4, 4, 0), head_r=(-2, 20, 0),
             foot_L_p=(0.14, -0.26, 0.10), foot_L_r=(0, 4, 0), foot_R_p=(-0.18, 0.24, 0.10), foot_R_r=(0, -46, 0),
             hand_R_p=(-0.33, 0.06, 1.10), hand_R_r=(-4, 8, 0), item_R_p=(0, 0.0, 0), elbow_R_p=(-0.6, 0.9, 1.0),
             hand_L_p=(0.20, -0.36, 1.20), hand_L_r=(-90, -62, 0), elbow_L_p=(0.8, 0.2, 0.7))


def stand(clip, t, **over):
    keys = {k: STAND[k] for k in READY}
    keys.update(over)
    return clip.key(t, **keys)


def clips():
    out = [steady('idle', 3.2, breathing(3.2))]

    march = steady('walk', 0.96, gait(BODY, 0.96, 1.72, lift=0.15, bob=0.022, lean=3, twist=9))
    march.key(0, hand_R_p=(-0.36, -0.10, 1.10), hand_R_r=(-78, 0, 0), item_R_p=(0, 0.1, 0), hips_r=(0, 0, 0),
              hips_p=(0, 0, 0), chest_r=(0, 0, 0), head_r=(0, 0, 0))
    out.append(march)
    charge = steady('run', 0.66, gait(BODY, 0.66, 2.5, lift=0.24, bob=0.045, lean=16, twist=12, duty=0.44, tilt=3.5))
    charge.key(0, **{k: READY[k] for k in ('hand_R_p', 'hand_R_r', 'item_R_p', 'elbow_R_p', 'hand_L_p', 'hand_L_r',
                                           'elbow_L_p')}, hips_r=(0, 0, 0), hips_p=(0, 0, -0.05), chest_r=(0, -8, 0),
               head_r=(0, 8, 0))
    out.append(charge)

    strike = Clip('strike', 2.1)
    stand(strike, 0)
    strike.key(0.28, **READY)
    # the shield first: a step in and a shove
    strike.key(0.46, **{**READY, 'hips_p': (0.0, 0.06, -0.15), 'chest_r': (8, -16, 0), 'hand_L_p': (0.16, -0.26, 1.16)})
    strike.key(0.62, **{**READY, 'hips_p': (0.02, -0.26, -0.12), 'chest_r': (6, -20, 0), 'waist_r': (4, -12, 0),
                        'hand_L_p': (0.12, -0.62, 1.24), 'foot_L_p': (0.13, -0.50, 0.10), 'head_r': (-4, 34, 0),
                        'hand_R_p': (-0.36, 0.20, 1.12)})
    strike.key(0.84, **{**READY, 'hips_p': (0.0, -0.12, -0.16), 'chest_r': (0, -30, 0), 'waist_r': (0, -14, 0),
                        'hand_L_p': (0.24, -0.38, 1.16), 'foot_L_p': (0.13, -0.50, 0.10), 'head_r': (-2, 44, 0),
                        'hand_R_p': (-0.38, 0.34, 1.22), 'hand_R_r': (2, 30, 0)})
    # then the spear, the whole body behind it
    through = {**READY, 'hips_p': (0.0, -0.42, -0.22), 'hips_r': (12, 16, 0), 'waist_r': (8, 12, 0),
               'chest_r': (10, 22, 0), 'head_r': (-20, -34, 0), 'hand_R_p': (-0.12, -0.56, 1.26),
               'hand_R_r': (-36, -48, 0), 'hand_L_p': (0.42, 0.06, 1.05), 'hand_L_r': (-70, 10, 0),
               'foot_L_p': (0.13, -0.78, 0.10), 'foot_R_p': (-0.18, 0.26, 0.14), 'foot_R_r': (26, -30, 0)}
    strike.key(0.97, **through)
    strike.key(1.18, **{**through, 'hips_p': (0.0, -0.45, -0.24), 'hand_R_p': (-0.12, -0.59, 1.25)})
    strike.key(1.42, **{**READY, 'hips_p': (0.0, -0.14, -0.12), 'foot_L_p': (0.13, -0.40, 0.10),
                        'hand_R_p': (-0.36, 0.14, 1.12), 'chest_r': (2, -10, 0)})
    stand(strike, 1.95)
    stand(strike, 2.1)
    out.append(strike)

    brace = Clip('brace', 0.6)
    stand(brace, 0)
    behind = dict(READY, hips_p=(0.0, 0.10, -0.20), hips_r=(-4, -30, 0), waist_r=(-4, 0, 0), chest_r=(4, 6, 0),
                  head_r=(8, 18, 0), hand_L_p=(0.12, -0.34, 1.36), hand_L_r=(-96, -66, 0),
                  hand_R_p=(-0.40, 0.10, 1.12), hand_R_r=(-30, 14, 0), foot_R_p=(-0.20, 0.36, 0.10))
    brace.key(0.26, **behind)
    brace.key(0.6, **{**behind, 'hips_p': (0.0, 0.12, -0.21)})
    out.append(brace)

    rise = Clip('rise', 1.7)
    knelt = dict(hips_p=(0.0, 0.05, -0.44), hips_r=(6, 0, 0), waist_r=(12, 0, 0), chest_r=(16, 0, 0), head_r=(26, 0, 0),
                 foot_L_p=(0.14, -0.30, 0.10), foot_L_r=(0, 0, 0), foot_R_p=(-0.15, 0.36, 0.17), foot_R_r=(62, 0, 0),
                 hand_R_p=(-0.34, -0.34, 0.98), hand_R_r=(-100, 0, 0), item_R_p=(0, 0.10, 0),
                 elbow_R_p=STAND['elbow_R_p'], hand_L_p=(0.18, -0.38, 0.98), hand_L_r=(-96, -70, 0),
                 elbow_L_p=STAND['elbow_L_p'])
    rise.key(0, **knelt).key(0.35, **knelt)
    stand(rise, 1.05, hips_p=(0, 0, 0.0), chest_r=(-8, 0, 0), head_r=(-6, 0, 0), hand_R_p=(-0.42, -0.20, 1.24))
    stand(rise, 1.35, hips_p=(0, 0.01, -0.06))
    stand(rise, 1.7)
    out.append(rise)

    kneel = Clip('kneel', 1.3)
    stand(kneel, 0)
    kneel.key(0.9, **knelt).key(1.3, **knelt)
    out.append(kneel)

    cheer = Clip('cheer', 1.8)
    stand(cheer, 0)
    up = dict(hand_R_p=(-0.42, -0.10, 1.70), hand_R_r=(-92, 0, 0), item_R_p=(0, 0.0, 0), chest_r=(-10, 10, 0),
              head_r=(-16, 0, 0), hips_p=(0, 0, 0.0), hand_L_p=(0.44, -0.18, 1.12), elbow_R_p=(-0.9, 0.2, 1.1))
    down = dict(up, hand_R_p=(-0.42, -0.16, 1.42), chest_r=(0, 4, 0), hips_p=(0, 0, -0.06), head_r=(-6, 0, 0))
    stand(cheer, 0.22, hips_p=(0, 0.02, -0.10), hand_R_p=(-0.40, -0.14, 0.98))
    for t, pose in ((0.48, up), (0.72, down), (0.94, up), (1.16, down), (1.36, up)):
        stand(cheer, t, **pose)
    stand(cheer, 1.8)
    out.append(cheer)

    heed = Clip('heed', 0.7)
    stand(heed, 0)
    stand(heed, 0.14, hips_p=(0, 0.01, -0.07), hand_R_p=(-0.40, -0.17, 1.20), item_R_p=(0, 0.30, 0))
    stand(heed, 0.30, hips_p=(0, 0, 0.01), chest_r=(-7, 0, 0), head_r=(-4, 0, 0), hand_L_p=(0.10, -0.30, 1.20))
    stand(heed, 0.7, hips_p=(0, 0, 0.0), chest_r=(-5, 0, 0), head_r=(-2, 0, 0), hand_L_p=(0.12, -0.29, 1.18))
    out.append(heed)
    return out


SWINGS = (Swing('tab1', 120, 11, 1.0, 40), Swing('tab2', 80, 8, 1.0, 55), Swing('back1', 120, 11, 1.0, 40),
          Swing('back2', 80, 8, 1.0, 55))
