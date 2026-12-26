"""The General's clips. It walks at 2.4 blocks a second; its slam lands 1.10 s after it has begun, and what it throws up leaves it at 0.95 s."""
import math

from mathutils import Quaternion, Vector

from actor import Actor
from gaits import add, breathing, ease, gait, steady
from kit import Clip, Swing, euler
from urn import BODY

SPEED = 2.4

STAND = BODY.stance(hips_p=(0, 0.02, -0.08), hips_r=(3, 0, 0), chest_r=(5, 0, 0), head_r=(-2, 0, 0), hand_L_p=(1.62, -0.36, 1.18), hand_R_p=(-1.62, -0.36, 1.18),
                    hand_L_r=(-22, -10, -12), hand_R_r=(-22, 10, 12), elbow_L_p=(2.4, 1.0, 2.0), elbow_R_p=(-2.4, 1.0, 2.0),
                    foot_L_p=(0.56, -0.12, 0.30), foot_R_p=(-0.56, 0.14, 0.30), foot_L_r=(0, 12, 0), foot_R_r=(0, -14, 0))
A = Actor(BODY, STAND)


def heavy(seconds):
    def layer(t, c):
        a = 2 * math.pi * t / seconds
        add(c, 'chest_r', (-2.0 * math.sin(a), 0, 0))
        add(c, 'hips_p', (0.02 * math.sin(a + 1), 0, -0.03 * (1 - math.cos(a)) / 2))
        add(c, 'head_r', (2.0 * math.sin(a - 0.6), 5 * math.sin(a), 0))
        add(c, 'lid_p', (0, 0, 0.010 * (1 + math.sin(a - 1.0))))
        for side, s in (('L', 1), ('R', -1)):
            add(c, f'hand_{side}_p', (0.02 * s * math.sin(a), 0, 0.05 * math.sin(a - 0.5)))
    return layer


def shaking(big, rate=23.0, start=0.0, end=99.0):
    def layer(t, c):
        if start <= t <= end:
            k = big * min(1.0, (t - start) / 0.15, (end - t) / 0.15)
            add(c, 'chest_p' if 'chest_p' in c else 'hips_p', (k * math.sin(rate * t), k * 0.6 * math.cos(rate * 1.3 * t), 0))
            add(c, 'chest_r', (60 * k * math.sin(rate * 0.9 * t + 1), 0, 60 * k * math.sin(rate * t)))
            add(c, 'lid_p', (0, 0, 1.2 * k * abs(math.sin(rate * 0.8 * t))))
            add(c, 'lid_r', (90 * k * math.sin(rate * 0.8 * t), 0, 70 * k * math.cos(rate * 0.8 * t)))
    return layer


def walks():
    seconds = 1.5
    clip = steady('walk', seconds, gait(BODY, seconds, seconds * SPEED, lift=0.42, bob=0.09, sway=0.17, lean=8, twist=11, swing=0.42, duty=0.60, width=1.15, tilt=6))
    clip.key(0, hand_L_p=(1.70, -0.20, 1.22), hand_R_p=(-1.70, -0.20, 1.22))
    clip.layer(lambda t, c: (add(c, 'lid_p', (0, 0, 0.05 * max(0.0, math.sin(4 * math.pi * t / seconds + 0.5)))), add(c, 'lid_r', (3 * math.sin(4 * math.pi * t / seconds), 0, 3 * math.sin(2 * math.pi * t / seconds)))))
    return clip


def tumbles():
    seconds = 1.5
    clip = Clip('tumble', seconds, loop=True)
    for control, value in STAND.items():
        clip.key(0, **{control: value})

    def layer(t, c):
        a = 2 * math.pi * t / seconds
        spin = Quaternion((1, 0, 0), a)
        middle = Vector((0, 0, 2.4))
        c['root_r'], c['root_p'] = spin, middle - spin @ middle
        for side, s in (('L', 1), ('R', -1)):
            b = 2 * a + (0 if s > 0 else 2.4)
            c[f'hand_{side}_p'] = Vector((s * (2.35 + 0.2 * math.sin(b)), -0.4 + 0.7 * math.cos(b), 2.9 + 0.7 * math.sin(b)))
            c[f'hand_{side}_r'] = euler(-40 + 30 * math.sin(b), 0, -s * 70)
            d = 2 * a + (0.8 if s > 0 else 4.0)
            c[f'foot_{side}_p'] = Vector((s * 0.80, -0.3 + 0.6 * math.cos(d), 0.62 + 0.18 * math.sin(d)))
            c[f'foot_{side}_r'] = euler(25 * math.sin(d), s * 14, 0)
        c['head_r'] = euler(-10, 16 * math.sin(2 * a), 0)
        c['lid_p'], c['lid_r'] = Vector((0, 0.02, 0.16 + 0.06 * math.sin(3 * a))), euler(-8 + 6 * math.sin(2 * a), 0, 8 * math.sin(a))
    clip.layer(layer)
    return clip


def both(x, y, z, lean, roll=0.0, turn=0.0, elbows=None):
    """The two fists alike."""
    out = {'hand_L_p': (x, y, z), 'hand_R_p': (-x, y, z), 'hand_L_r': (lean, turn, roll), 'hand_R_r': (lean, -turn, -roll)}
    if elbows:
        out['elbow_L_p'], out['elbow_R_p'] = elbows, (-elbows[0], *elbows[1:])
    return out


def clips():
    out = [steady('idle', 3.0, heavy(3.0)), walks(), tumbles()]

    high = dict(both(0.62, 0.10, 4.62, -186, 8, elbows=(2.6, 0.3, 3.6)), chest_r=(-17, 0, 0), waist_r=(-6, 0, 0), hips_r=(-5, 0, 0), hips_p=(0, 0.20, 0.02), head_r=(16, 0, 0), lid_p=(0, 0, 0.06),
                foot_L_p=(0.60, -0.16, 0.30), foot_R_p=(-0.60, 0.18, 0.30))
    struck = dict(both(0.52, -1.62, 1.55, -48, 0, elbows=(2.2, -0.2, 2.0)), chest_r=(38, 0, 0), waist_r=(16, 0, 0), hips_r=(20, 0, 0), hips_p=(0, 0.10, -0.50), head_r=(-34, 0, 0), lid_p=(0, 0, 0.0),
                  foot_L_p=(0.70, -0.42, 0.30), foot_R_p=(-0.70, 0.34, 0.30))
    slam = A.clip('slam', 2.5, (0, {}), (0.50, high), (0.92, high, dict(chest_r=(-21, 0, 0), lid_p=(0, 0, 0.09))), (1.10, struck), (1.20, struck, dict(hips_p=(0, 0.10, -0.55), lid_p=(0, 0, 0.16))),
                  (1.45, struck, dict(lid_p=(0, 0, 0.0))), (1.75, struck, dict(hips_p=(0, 0.10, -0.46))), (2.5, {}))
    out.append(slam)

    # the right fist, across everything before it
    drawn = dict(hand_R_p=(-2.20, 0.75, 2.10), hand_R_r=(-30, 40, 62), elbow_R_p=(-2.2, 1.8, 3.0), hand_L_p=(1.20, -0.95, 1.90), hand_L_r=(-70, 0, 0), chest_r=(4, -46, 0), waist_r=(4, -18, 0),
                 hips_r=(4, -18, 0), hips_p=(-0.05, 0.10, -0.22), head_r=(0, 58, 0))
    swung = dict(hand_R_p=(0.10, -2.05, 1.70), hand_R_r=(-78, -30, 0), elbow_R_p=(-1.8, -0.8, 2.6), hand_L_p=(1.95, 0.35, 1.45), hand_L_r=(-10, 0, -20), chest_r=(12, 40, 0), waist_r=(6, 16, 0),
                 hips_r=(6, 20, 0), hips_p=(0.05, -0.16, -0.26), head_r=(-8, -48, 0))
    past = dict(swung, hand_R_p=(0.95, -1.55, 1.90), hand_R_r=(-84, -80, 0), chest_r=(12, 62, 0))
    out.append(A.clip('sweep', 1.9, (0, {}), (0.50, drawn), (0.62, drawn), (0.80, swung), (0.96, past), (1.20, past), (1.9, {})))

    # it holds on to the ground with both hands: what was the ground, a moment ago
    grip = dict(both(1.10, -0.95, 1.38, -14, -6, elbows=(3.0, 0.2, 2.4)), chest_r=(30, 0, 0), waist_r=(14, 0, 0), hips_r=(16, 0, 0), hips_p=(0, 0.16, -0.70), head_r=(-40, 0, 0),
                foot_L_p=(0.92, -0.10, 0.30), foot_R_p=(-0.92, 0.10, 0.30), foot_L_r=(0, 30, 0), foot_R_r=(0, -30, 0))
    hold = Clip('hold', 1.0, loop=True)
    for control, value in A.pose(grip).items():
        hold.key(0, **{control: value})

    def strain(t, c):
        a = 2 * math.pi * t
        add(c, 'hips_p', (0.02 * math.sin(7 * a), 0, 0.03 * math.sin(2 * a)))
        add(c, 'chest_r', (2 * math.sin(2 * a), 0, 1.6 * math.sin(6 * a)))
        add(c, 'head_r', (0, 14 * math.sin(a), 2 * math.sin(6 * a)))
        add(c, 'lid_p', (0, 0, 0.05 * abs(math.sin(5 * a))))
        add(c, 'lid_r', (3 * math.sin(5 * a), 0, 3 * math.sin(4 * a)))
    hold.layer(strain)
    out.append(hold)

    # let go of, or come down as it meant to
    out.append(A.clip('land', 1.3, (0, grip, dict(hips_p=(0, 0.10, -0.62))), (0.10, grip, dict(hips_p=(0, 0.14, -0.78), lid_p=(0, 0, 0.0))), (0.22, grip, dict(lid_p=(0, 0, 0.20))), (0.42, grip, dict(lid_p=(0, 0, 0.0), hips_p=(0, 0.14, -0.60))),
                      (1.3, {})))

    # on its back, and up again
    flat = dict(root_r=(-84, 0, 0), root_p=(0, 1.9, 1.02), hips_r=(8, 0, 0), hips_p=(0, 0, 0), waist_r=(4, 0, 0), chest_r=(6, 0, 0), head_r=(14, 0, 0), hand_L_p=(2.45, 0.55, 2.7), hand_R_p=(-2.45, 0.55, 2.7),
                hand_L_r=(0, 0, -88), hand_R_r=(0, 0, 88), elbow_L_p=(1.9, 2.0, 2.6), elbow_R_p=(-1.9, 2.0, 2.6), foot_L_p=(0.86, -0.50, 0.42), foot_R_p=(-0.86, -0.36, 0.40), foot_L_r=(-20, 24, 0), foot_R_r=(-12, -28, 0))
    bounced = dict(flat, root_p=(0, 1.9, 1.32), root_r=(-76, 0, 5), hand_L_p=(2.2, -0.5, 3.0), hand_R_p=(-2.2, -0.4, 3.0), foot_L_p=(0.86, -1.1, 0.60), foot_R_p=(-0.86, -1.0, 0.6), lid_p=(0, 0.0, 0.34), lid_r=(-10, 0, 14))
    kicks = dict(flat, foot_L_p=(0.80, -0.95, 0.60), foot_R_p=(-0.86, -0.20, 0.36), head_r=(26, 16, 0), hand_L_p=(2.2, -0.5, 2.7))
    kicks2 = dict(flat, foot_R_p=(-0.80, -0.95, 0.60), foot_L_p=(0.86, -0.20, 0.36), head_r=(26, -16, 0), hand_R_p=(-2.2, -0.5, 2.7))
    sat = dict(both(1.65, 1.25, 1.75, 34, 0, elbows=(2.4, 2.4, 2.6)), root_r=(-34, 0, 0), root_p=(0, 1.15, 0.02), chest_r=(18, 0, 0), waist_r=(10, 0, 0), hips_r=(6, 0, 0), hips_p=(0, 0.0, -0.50), head_r=(10, 0, 0),
               foot_L_p=(0.80, -1.05, 0.36), foot_R_p=(-0.80, -0.95, 0.36), foot_L_r=(20, 12, 0), foot_R_r=(20, -12, 0))
    upright = dict(grip, root_r=(0, 0, 0), root_p=(0, 0, 0))
    out.append(A.clip('crash', 4.0, (0, flat), (0.05, flat, dict(root_p=(0, 1.9, 0.94))), (0.24, bounced), (0.42, flat, dict(lid_p=(0, 0, 0.02))), (0.50, flat, dict(lid_p=(0, 0, 0.12), root_p=(0, 1.9, 1.07))), (0.60, flat), (1.35, flat, dict(head_r=(20, 0, 0))),
                      (1.60, kicks), (1.85, kicks2), (2.10, kicks), (2.35, flat), (2.80, sat), (3.25, upright), (3.45, upright), (4.0, dict(root_r=(0, 0, 0), root_p=(0, 0, 0)))))

    # the lid flies up and it howls
    crouch = dict(both(1.35, -0.75, 1.45, -40, 0), chest_r=(26, 0, 0), waist_r=(8, 0, 0), hips_p=(0, 0.10, -0.42), head_r=(12, 0, 0))
    howl = dict(both(2.05, 0.30, 2.05, -30, -46, elbows=(2.8, 1.6, 2.6)), chest_r=(-24, 0, 0), waist_r=(-8, 0, 0), hips_r=(-4, 0, 0), hips_p=(0, 0.02, 0.02), head_r=(-12, 0, 0), lid_p=(0, 0.10, 0.42), lid_r=(-26, 0, 0))
    roar = A.clip('roar', 2.4, (0, {}), (0.42, crouch), (0.62, howl), (1.55, howl, dict(lid_p=(0, 0.10, 0.36))), (1.72, dict(lid_p=(0, 0, 0.0))), (1.80, dict(lid_p=(0, 0, 0.08))), (1.90, {}), (2.4, {}))
    roar.layer(shaking(0.030, 40, 0.60, 1.55))
    out.append(roar)

    # it holds its belly, and out they come over its lip
    ache = dict(both(0.92, -1.42, 1.95, -96, 0, 34, elbows=(2.8, -0.4, 2.0)), chest_r=(-10, 0, 0), hips_p=(0, 0.16, -0.30), head_r=(10, 0, 0), lid_p=(0, 0, 0.05))
    heave = dict(both(0.95, -1.36, 1.86, -96, 0, 34, elbows=(2.8, -0.4, 2.0)), chest_r=(48, 0, 0), waist_r=(20, 0, 0), hips_r=(14, 0, 0), hips_p=(0, 0.42, -0.40), head_r=(-10, 0, 0), lid_p=(0, 0.42, 0.40), lid_r=(-62, 0, 0))
    spew = A.clip('spew', 2.2, (0, {}), (0.34, ache), (0.74, ache, dict(chest_r=(-18, 0, 0), hips_p=(0, 0.20, -0.36))), (0.94, heave), (1.30, heave, dict(hips_p=(0, 0.40, -0.44))), (1.62, dict(lid_p=(0, 0, 0.10))), (1.72, dict(lid_p=(0, 0, 0))), (2.2, {}))
    spew.layer(shaking(0.022, 34, 0.30, 0.85))
    out.append(spew)

    # it holds its head, and it does not help
    knees = dict(both(1.12, -0.62, 4.02, -150, 40, elbows=(2.8, -0.6, 3.0)), hips_p=(0, 0.14, -0.62), hips_r=(6, 0, 0), chest_r=(14, 0, 0), head_r=(10, 0, 0))
    burst = A.clip('burst', 2.2, (0, {}), (0.30, dict(chest_r=(-14, 0, 0), head_r=(-10, 0, 0), lid_p=(0, 0, 0.2))), (0.70, knees), (1.60, knees, dict(hips_p=(0, 0.14, -0.70), chest_r=(20, 0, 0))), (2.0, dict(chest_r=(-22, 0, 0), head_r=(-14, 0, 0), lid_p=(0, 0, 0.3)), both(2.2, 0.2, 2.6, -40, -70)),
                   (2.2, dict(chest_r=(-24, 0, 0), head_r=(-14, 0, 0), lid_p=(0, 0, 0.4)), both(2.25, 0.2, 2.7, -40, -76)))
    burst.layer(shaking(0.045, 44, 0.60, 2.2))
    out.append(burst)
    return out


SWINGS = (Swing('plume1', 60, 7, 3.0, 50), Swing('plume2', 45, 6, 3.0, 55), Swing('plume3', 34, 5, 3.0, 60))
