"""The blade ZuiJin's takes as its wielder sees them, one for each of zuijin_moves.py that is played, as long as it and
striking when it does: the timelines of the moves are the same for both.

Each blow starts in the pose the one before it ends in. What a stroke crosses is the middle of the view, where the
crosshair is, as the blade goes through; before and after it the view is left clear.
"""
import math

import numpy as np

from blade_rig import SECOND_HAND
from first_person import EYE, View, pointed, pose

# the right fist from the eye, left, up and ahead; where the blade points and its edge faces ({pointed}); the left hand on
# the handle, 0 to 1, and where it is when it is not; how far the arms are raised
CHANNELS = ('x', 'y', 'z', 'az', 'el', 'edge', 'two', 'fx', 'fy', 'fz', 'up')


def held(arms, c):
    fist = EYE + np.array([c['x'], c['y'], c['z']])
    turned = pointed(c['az'], c['el'], c['edge'])
    second = fist - turned[:, 1] * SECOND_HAND
    loose = EYE + np.array([c['fx'], c['fy'], c['fz']])
    both = c['up'] * c['two']
    arms.reach('r', fist, (0.75, -0.9 + 0.7 * c['up'], -0.2), c['up'])
    arms.reach('l', loose + (second - loose) * c['two'], (0.75, -0.9 + 0.7 * both, -0.2), both)
    arms.hold('grip_r', 'ZuiJin', fist, turned)


def take(name, seconds, keys, **more):
    return View(name, seconds, keys, CHANNELS, held, **more)


# low on the right, the blade up beside the crosshair with its edge ahead, what smokes off it clear of the middle of the view
HOLD = pose(x=-0.47, y=-0.42, z=0.60, az=2, el=50, edge=-82, two=0, fx=0.42, fy=-0.72, fz=0.32, up=0)

# through from high on the right to low on the left
REND_END = pose(HOLD, x=0.26, y=-0.40, z=0.62, az=62, el=-12, edge=-20)
REND_LATE = pose(REND_END, x=0.30, y=-0.43, az=72, el=-16)
# and level back to the right
REVERSE_END = pose(HOLD, x=-0.50, y=-0.24, z=0.58, az=-66, el=14, edge=172)
REVERSE_LATE = pose(REVERSE_END, x=-0.55, y=-0.27, az=-80, el=18)
WHIRL_END = pose(HOLD, x=0.24, y=-0.30, z=0.60, az=74, el=2, edge=4)
WHIRL_LATE = pose(WHIRL_END, x=0.29, y=-0.33, az=86, el=4)
# down in the ground ahead, both hands on it
CRASH_END = pose(HOLD, x=-0.27, y=-0.37, z=0.58, az=15, el=-10, edge=-66, two=1)
# out of the top of the view; the left hand comes onto it on its way down
OVERHEAD = pose(HOLD, x=-0.24, y=0.62, z=0.46, az=4, el=112, edge=-90, up=1)
RISING = pose(HOLD, x=-0.24, y=-0.47, z=0.56, az=24, el=-14, edge=-60, two=0.4)


def rend():
    return take('zj_fp_rend', 1.30, [
        (0, HOLD), (0.11, pose(HOLD, x=-0.50, y=-0.16, z=0.44, az=-52, el=58, edge=-30)),
        (0.165, pose(HOLD, x=-0.44, y=-0.10, z=0.62, az=-34, el=44, edge=-26)),
        (0.225, pose(HOLD, x=-0.08, y=-0.20, z=0.82, az=14, el=14, edge=-22)), (0.29, REND_END), (0.42, REND_LATE),
        (0.60, pose(REND_END, az=70, el=-10)), (0.90, pose(HOLD, x=-0.30, y=-0.48, az=38, el=14)), (1.15, HOLD), (1.30, HOLD)])


def reverse():
    return take('zj_fp_reverse', 1.10, [
        (0, REND_LATE), (0.095, pose(REND_LATE, x=0.36, y=-0.34, z=0.48, az=104, el=2, edge=120)),
        (0.155, pose(REND_LATE, x=0.26, y=-0.28, z=0.62, az=74, el=6, edge=176)),
        (0.215, pose(REVERSE_END, x=-0.06, y=-0.21, z=0.84, az=4, el=8, edge=180)), (0.285, REVERSE_END), (0.40, REVERSE_LATE),
        (0.56, pose(REVERSE_END, az=-70, el=15)), (0.80, pose(HOLD, y=-0.46, az=-26, el=34, edge=236)), (1.00, pose(HOLD, edge=278)), (1.10, pose(HOLD, edge=278))])


def whirl():
    """Twice round the wielder, out of the view on the left and back into it on the right."""
    level = pose(HOLD, y=-0.21, el=7, edge=364)
    return take('zj_fp_whirl', 1.25, [
        (0, pose(REVERSE_LATE)), (0.095, pose(REVERSE_LATE, x=-0.56, y=-0.25, z=0.40, az=-112, el=10, edge=300)),
        (0.17, pose(level, x=-0.42, z=0.66, az=-58)), (0.225, pose(level, x=-0.02, z=0.86, az=12)),
        (0.29, pose(level, x=0.42, z=0.50, az=96)), (0.355, pose(level, x=0.10, z=-0.30, az=200, y=-0.22)),
        (0.415, pose(level, x=-0.50, z=0.36, az=274, y=-0.20)), (0.485, pose(level, x=-0.06, z=0.88, az=366, y=-0.19, el=5)),
        (0.555, pose(WHIRL_END, az=434, edge=364)), (0.67, pose(WHIRL_LATE, az=446, edge=364)), (0.82, pose(WHIRL_END, az=436, edge=364)),
        (1.04, pose(HOLD, x=-0.30, y=-0.48, az=398, el=16, edge=312)), (1.18, pose(HOLD, az=362, edge=278)), (1.25, pose(HOLD, az=362, edge=278))])


def crash():
    return take('zj_fp_crash', 1.65, [
        (0, pose(WHIRL_LATE)), (0.08, pose(WHIRL_LATE, y=-0.38, az=80, el=-6, edge=-20)),
        (0.18, pose(OVERHEAD, x=-0.10, y=0.18, z=0.58, az=30, el=78, edge=-60, up=0.5)), (0.29, OVERHEAD), (0.37, pose(OVERHEAD, y=0.60, z=0.44, el=120)),
        (0.425, pose(CRASH_END, x=-0.22, y=0.0, z=0.76, el=44, edge=-84, two=0.7, up=0.3)), (0.465, CRASH_END), (0.52, pose(CRASH_END, y=-0.43, el=-14)),
        (0.60, pose(CRASH_END, y=-0.385)), (0.88, pose(CRASH_END, y=-0.38)), (1.14, RISING), (1.40, pose(HOLD, x=-0.38, y=-0.47, az=14, el=26)),
        (1.58, HOLD), (1.65, HOLD)])


# ---- the charge: drawn up and back on the right, what gathers on the blade in the view, the left hand out before it

CHARGED = pose(HOLD, x=-0.43, y=-0.24, z=0.52, az=-96, el=70, edge=24, fx=0.34, fy=-0.36, fz=0.50)


def tremble(t, c):
    c['az'] += 0.9 * math.sin(2 * math.pi * 10 * t)
    c['el'] += 0.7 * math.sin(2 * math.pi * 10 * t + 1.1)
    c['x'] += 0.003 * math.sin(2 * math.pi * 10 * t + 0.5)
    c['y'] += 0.003 * math.sin(2 * math.pi * 10 * t + 2.0)


def charge():
    return take('zj_fp_charge', 0.50, [
        (0, HOLD), (0.15, pose(HOLD, y=-0.34, z=0.54, az=-24, el=58, edge=-46, fx=0.38, fy=-0.5, fz=0.42)),
        (0.33, pose(CHARGED, y=-0.21, az=-88, el=76)), (0.50, CHARGED)])


def charge_hold():
    return take('zj_fp_charge_hold', 1.20, [(0, CHARGED), (0.6, pose(CHARGED, x=-0.44, y=-0.25, z=0.50, az=-99, el=68)), (1.20, CHARGED)], loop=True, shake=tremble)


def release():
    return take('zj_fp_release', 1.45, [
        (0, CHARGED), (0.055, pose(CHARGED, x=-0.45, y=-0.28, z=0.46, az=-104, el=64)), (0.15, pose(OVERHEAD, x=-0.36, y=0.26, z=0.50, az=-60, el=86, edge=-70, up=0.5)),
        (0.23, pose(OVERHEAD, el=124)), (0.295, pose(CRASH_END, x=-0.22, y=0.0, z=0.78, el=44, edge=-84, two=0.7, up=0.3)), (0.335, CRASH_END),
        (0.40, pose(CRASH_END, y=-0.45, el=-15)), (0.50, pose(CRASH_END, y=-0.385)), (0.76, pose(CRASH_END, y=-0.38)), (1.00, RISING),
        (1.24, pose(HOLD, x=-0.38, y=-0.47, az=14, el=26)), (1.40, HOLD), (1.45, HOLD)])


# ---- the guard: the hilt out on the right, the blade up across the view under the crosshair, the left palm behind it

GUARD = pose(HOLD, x=-0.52, y=-0.27, z=0.60, az=64, el=17, edge=88, fx=0.30, fy=-0.15, fz=0.50)


def guard_in():
    return take('zj_fp_guard_in', 0.20, [(0, HOLD), (0.06, pose(HOLD, y=-0.33, z=0.56, az=40, el=38, edge=0, fx=0.38, fy=-0.40)), (0.13, GUARD), (0.20, GUARD)])


def guard():
    return take('zj_fp_guard', 2.4, [(0, GUARD), (1.2, pose(GUARD, y=-0.278, fy=-0.158)), (2.4, GUARD)], loop=True)


def guard_hit():
    struck = pose(GUARD, x=-0.46, y=-0.22, z=0.40, az=74, el=10, fz=0.33, fy=-0.12)
    return take('zj_fp_guard_hit', 0.50, [(0, GUARD), (0.05, struck), (0.14, pose(struck, z=0.43, fz=0.36)), (0.34, pose(GUARD, z=0.63, fz=0.53)), (0.50, GUARD)])


# snapped up and out, over the crosshair
PARRIED = pose(GUARD, x=-0.24, y=-0.10, z=0.80, az=40, el=42, edge=110, fx=0.30, fy=-0.30, fz=0.44)


def parry():
    return take('zj_fp_parry', 0.42, [(0, GUARD), (0.055, PARRIED), (0.15, pose(PARRIED, y=-0.07, az=32, el=48)), (0.42, GUARD)])


def guard_out():
    return take('zj_fp_guard_out', 0.30, [(0, GUARD), (0.14, pose(HOLD, y=-0.37, az=30, el=34, edge=0, fx=0.38, fy=-0.45)), (0.30, HOLD)])


def riposte():
    return take('zj_fp_riposte', 1.35, [
        (0, PARRIED), (0.09, pose(OVERHEAD, y=0.34, z=0.56, az=16, el=96, up=0.7)), (0.165, pose(OVERHEAD, el=122)),
        (0.225, pose(CRASH_END, x=-0.22, y=0.0, z=0.78, el=44, edge=-84, two=0.7, up=0.3)), (0.27, CRASH_END), (0.33, pose(CRASH_END, y=-0.44, el=-15)), (0.42, pose(CRASH_END, y=-0.385)),
        (0.62, pose(CRASH_END, y=-0.38)), (0.88, RISING), (1.12, pose(HOLD, x=-0.38, y=-0.47, az=14, el=26)), (1.30, HOLD), (1.35, HOLD)])


# ---- on the move

def run():
    """Sprinting: down on the right and tipped ahead, out of the middle of the view, swung with the stride."""
    def swung(t, c):
        a = 2 * math.pi * t / 0.6
        c['x'] += 0.022 * math.cos(a)
        c['y'] += -0.018 * math.cos(2 * a + 0.5)
        c['z'] += 0.03 * math.cos(a + 0.6)
        c['az'] += 3.5 * math.cos(a - 0.5)
        c['el'] += 2.0 * math.cos(2 * a)
    low = pose(HOLD, x=-0.48, y=-0.44, z=0.52, az=36, el=6, edge=-84)
    return take('zj_fp_run', 0.6, [(0, low), (0.6, low)], loop=True, shake=swung)


def dash():
    """Drawn in to the side as the ground goes by, and out again as it stops."""
    drawn = pose(HOLD, x=-0.46, y=-0.32, z=0.50, az=64, el=-4, edge=-78)
    return take('zj_fp_dash', 0.62, [(0, HOLD), (0.06, drawn), (0.27, pose(drawn, x=-0.48, z=0.47, az=68)), (0.38, pose(HOLD, y=-0.47, z=0.66, az=18, el=34)),
                                     (0.52, pose(HOLD, y=-0.43)), (0.62, HOLD)])


def lunge():
    """From low on the right up across to the left."""
    end = pose(HOLD, x=0.26, y=-0.20, z=0.62, az=70, el=24, edge=70)
    return take('zj_fp_lunge', 1.15, [
        (0, HOLD), (0.075, pose(HOLD, x=-0.54, y=-0.44, z=0.40, az=-84, el=-20, edge=20)), (0.14, pose(HOLD, x=-0.46, y=-0.42, z=0.62, az=-46, el=-14, edge=18)),
        (0.205, pose(HOLD, x=-0.06, y=-0.30, z=0.86, az=12, el=6, edge=20)), (0.275, end), (0.39, pose(end, x=0.30, y=-0.15, az=82, el=30)),
        (0.58, pose(end, az=78, el=26)), (0.86, pose(HOLD, x=-0.28, y=-0.47, az=36, el=22, edge=-20)), (1.05, HOLD), (1.15, HOLD)])


def air():
    """From over the right shoulder steeply down to the left."""
    high = pose(HOLD, x=-0.45, y=0.0, z=0.50, az=-70, el=70, edge=-50)
    end = pose(HOLD, x=-0.02, y=-0.42, z=0.62, az=40, el=-18, edge=-50)
    return take('zj_fp_air', 0.70, [
        (0, HOLD), (0.105, high), (0.165, pose(high, x=-0.40, y=0.02, z=0.60, az=-36, el=66)), (0.22, pose(HOLD, x=-0.18, y=-0.14, z=0.82, az=8, el=24, edge=-54)),
        (0.275, end), (0.40, pose(end, y=-0.45, az=46, el=-21)), (0.60, pose(HOLD, y=-0.47, az=14, el=26)), (0.70, HOLD)])


def eclipse():
    """Up across from low on the right, and down across from high on it: the two cuts are crossed."""
    low = pose(HOLD, x=-0.56, y=-0.46, z=0.36, az=-104, el=-24, edge=20)
    rose = pose(HOLD, x=0.24, y=0.02, z=0.60, az=62, el=50, edge=62)
    high = pose(HOLD, x=-0.46, y=0.02, z=0.50, az=-64, el=64, edge=-44)
    fell = pose(HOLD, x=0.22, y=-0.40, z=0.62, az=60, el=-16, edge=-36)
    return take('zj_fp_eclipse', 1.60, [
        (0, HOLD), (0.13, low), (0.245, pose(low, x=-0.58, z=0.32, az=-116, el=-20)), (0.295, pose(low, x=-0.48, y=-0.42, z=0.60, az=-52, el=-18, edge=30)),
        (0.345, pose(HOLD, x=-0.06, y=-0.24, z=0.86, az=8, el=14, edge=40)), (0.405, rose), (0.49, pose(rose, x=0.08, y=0.52, z=0.54, az=30, el=92, edge=20, up=1)),
        (0.60, pose(high, x=-0.42, y=0.42, z=0.48, az=-40, el=88, edge=-26, up=0.8)), (0.685, high), (0.74, pose(HOLD, x=-0.12, y=-0.14, z=0.86, az=8, el=18, edge=-40)),
        (0.80, fell), (0.92, pose(fell, x=0.26, y=-0.43, az=68, el=-19)), (1.10, pose(fell, az=64, el=-14)), (1.36, pose(HOLD, x=-0.30, y=-0.48, az=36, el=16)),
        (1.52, HOLD), (1.60, HOLD)])


def draw():
    """Off the back over the right shoulder, and down across the view."""
    slung = pose(HOLD, x=-0.40, y=0.10, z=0.10, az=170, el=-50, edge=90)
    return take('zj_fp_draw', 0.55, [
        (0, slung), (0.12, pose(slung, y=0.20, z=0.24, az=172, el=-10)), (0.25, pose(HOLD, x=-0.46, y=0.02, z=0.52, az=-30, el=66, edge=40)),
        (0.37, pose(HOLD, y=-0.48, z=0.66, az=16, el=28, edge=-40)), (0.47, pose(HOLD, y=-0.405, el=52)), (0.55, HOLD)])


def hold():
    return take('zj_fp_hold', 3.6, [(0, HOLD), (1.7, pose(HOLD, y=-0.428, az=2.8, el=49.4)), (3.6, HOLD)], loop=True)


def takes():
    return [hold(), run(), draw(), rend(), reverse(), whirl(), crash(), charge(), charge_hold(), release(), guard_in(), guard(), guard_hit(), parry(),
            riposte(), guard_out(), dash(), lunge(), air(), eclipse()]
