"""The blade ZuiJin's takes, all of them: a heavy blade swung by the whole body.

Every blow is made the same way: a short coil the other way, the hips first and the blade last; the stroke in a handful
of frames, a foot going down with it; then the pose it ends in held, still drifting the way it went, for the next blow
to be made from. The way ahead is the root's and carries the body in the game; what height there is, is the hips'.

Poses in {blade_rig}'s terms: angles around the body are to the wielder's left, so the blade's own side is negative.
"""
import math

from blade_rig import Step, Take


def pose(base, **changes):
    made = dict(base)
    for channel in changes:
        assert channel in made, channel
    made.update(changes)
    return made


# ---- where they stand

# the blade trailed behind on the right, its tip on the ground; the left side ahead
REST = dict(hx=-0.01, hy=0.655, hz=-0.02, hyaw=-24, hlean=4, hbank=2, cyaw=-34, clean=11, cbank=4, lyaw=0, lpitch=2,
            ha=-112, hr=0.42, hh=0.62, az=-160, el=-18, edge=-90, two=0, fa=34, fr=0.36, fh=0.80, spin=0)
STANCE = {'l': (0.19, 0.20, 12), 'r': (-0.21, -0.24, -38)}


def stance(ahead):
    return {'l': (0.19, 0.20 + ahead, 12), 'r': (-0.21, -0.24 + ahead, -38)}


def back_to_rest(at, left=(0.0, 0.22), right=(0.16, 0.42), ahead=0.0, high=0.07):
    """The steps back into the stance {ahead} of where the take began, from {at} on."""
    feet = stance(ahead)
    return [Step('l', at + left[0], at + left[1], *feet['l'], high), Step('r', at + right[0], at + right[1], *feet['r'], high)]


# across to the left, the right foot ahead
REND_END = pose(REST, hx=0.04, hy=0.50, hz=0.06, hyaw=36, hlean=14, hbank=-5, cyaw=56, clean=26, cbank=-11, lyaw=6,
                ha=60, hr=0.47, hh=1.12, az=112, el=17, edge=8, fa=112, fr=0.46, fh=0.76)
# and back to the right, the left one ahead
REVERSE_END = pose(REST, hx=-0.04, hy=0.50, hz=0.06, hyaw=-38, hlean=13, hbank=5, cyaw=-60, clean=25, cbank=12, lyaw=-4,
                   ha=-72, hr=0.50, hh=1.02, az=-122, el=12, edge=172, fa=-6, fr=0.44, fh=0.92)
# round and across to the left again, lower
WHIRL_END = pose(REND_END, hy=0.47, hh=0.98, az=96, el=2, ha=56, cyaw=50, clean=30, spin=360)
# the blade in the ground ahead, both hands on it
CRASH_END = pose(REST, hx=0.0, hy=0.40, hz=0.10, hyaw=-10, hlean=26, hbank=0, cyaw=-6, clean=54, cbank=0, lyaw=0, lpitch=16,
                 ha=-4, hr=0.62, hh=0.50, az=0, el=-20, edge=-90, two=1, fa=10, fr=0.5, fh=0.6)
OVERHEAD = pose(REST, hy=0.70, hz=0.02, hyaw=-14, hlean=-8, hbank=0, cyaw=-16, clean=-20, cbank=0, lpitch=8, ha=-14, hr=0.20,
                hh=1.80, az=0, el=128, edge=-90, two=1, fa=10, fr=0.3, fh=1.5)


def rend():
    """横断: from the ground behind on the right, up and across to the left, the right foot stepping through."""
    coil = pose(REST, hy=0.56, hz=-0.08, hyaw=-48, hlean=12, hbank=6, cyaw=-76, clean=26, cbank=10, lyaw=6, ha=-124, hr=0.46,
                hh=0.60, az=-188, el=-8, edge=-40, fa=14, fr=0.44, fh=1.0)
    into = pose(coil, hyaw=-22, cyaw=-44, cbank=6, az=-136, ha=-92, hh=0.66, edge=-8, fa=30)
    through = pose(REND_END, hy=0.50, hyaw=8, cyaw=8, clean=28, cbank=0, ha=-6, hr=0.51, hh=0.86, az=-22, el=2, edge=4, fa=70,
                   fr=0.42)
    home = pose(REST, hy=0.60, cyaw=-4, hyaw=-6, clean=18, ha=-58, hr=0.46, hh=0.76, az=-72, el=-10, edge=-50)
    return Take('zj_rend', 1.30, [
        (0, REST), (0.11, coil), (0.175, into), (0.232, through), (0.30, REND_END),
        (0.40, pose(REND_END, az=134, el=23, ha=68, cyaw=64, hyaw=41)),
        (0.60, pose(REND_END, az=142, el=18, ha=66, cyaw=56, hy=0.53, clean=22)), (0.96, home), (1.30, REST)],
        STANCE,
        [Step('r', 0.08, 0.232, -0.17, 0.98, -4, 0.13), Step('l', 0.22, 0.35, 0.24, 0.10, 42, 0.03),
         *back_to_rest(0.76, ahead=0.86)],
        way=((0, 0), (0.09, 0.0), (0.232, 0.56), (0.35, 0.68), (0.72, 0.70), (1.04, 0.86)))


def reverse():
    """逆斩: the edge turned over, back across to the right, the left foot stepping through."""
    coil = pose(REND_END, hy=0.53, hyaw=46, cyaw=74, clean=20, cbank=-12, az=158, el=20, ha=74, hr=0.44, hh=1.16, edge=120,
                fa=60, fr=0.40)
    into = pose(coil, hyaw=20, cyaw=40, az=104, ha=52, el=14, edge=172, hh=1.08)
    through = pose(REVERSE_END, hy=0.51, hyaw=-4, cyaw=0, clean=26, cbank=0, ha=2, hr=0.53, hh=0.98, az=2, el=2, edge=180,
                   fa=40, fr=0.40)
    home = pose(REST, hy=0.60, cyaw=-46, hyaw=-30, clean=17, ha=-100, hr=0.44, hh=0.70, az=-150, el=-6, edge=230)
    return Take('zj_reverse', 1.10, [
        (0, REND_END), (0.095, coil), (0.165, into), (0.222, through), (0.29, REVERSE_END),
        (0.39, pose(REVERSE_END, az=-142, el=17, ha=-80, cyaw=-68, hyaw=-42)),
        (0.56, pose(REVERSE_END, az=-150, el=9, ha=-84, cyaw=-60, hy=0.54, clean=20, edge=190)), (0.84, home),
        (1.10, pose(REST, edge=270))],
        {'l': (0.24, -0.58, 42), 'r': (-0.17, 0.30, -4)},
        [Step('l', 0.07, 0.222, 0.20, 1.00, 6, 0.13), Step('r', 0.21, 0.34, -0.24, 0.10, -44, 0.03),
         *back_to_rest(0.64, ahead=0.80)],
        way=((0, 0), (0.08, 0.0), (0.222, 0.58), (0.34, 0.68), (0.64, 0.70), (0.90, 0.80)))


def whirl():
    """旋斩: once round to the left, the blade trailing its own turn, ahead twice; the feet one after the other."""
    coil = pose(REVERSE_END, hy=0.49, hyaw=-52, cyaw=-86, clean=20, cbank=8, az=-160, el=4, ha=-96, hr=0.47, hh=0.98, edge=330,
                fa=-20, fr=0.42)
    out = pose(REST, hy=0.55, hyaw=8, hlean=8, hbank=-4, cyaw=-4, clean=18, cbank=-10, lyaw=20, ha=-52, hr=0.56, hh=0.98, az=-62,
               el=0, edge=362, fa=70, fr=0.50, fh=1.06)
    return Take('zj_whirl', 1.25, [
        (0, pose(REVERSE_END, edge=172)), (0.10, coil), (0.18, pose(out, spin=60, az=-84, cyaw=-22)),
        (0.29, pose(out, spin=190)), (0.39, pose(out, spin=310, az=-50, ha=-40)),
        (0.47, pose(WHIRL_END, edge=364, az=40, cyaw=26, ha=20, hyaw=20)), (0.54, pose(WHIRL_END, edge=366)),
        (0.66, pose(WHIRL_END, edge=366, az=118, el=6, cyaw=60, ha=66)),
        (0.80, pose(WHIRL_END, edge=360, az=122, el=2, cyaw=54, ha=64, hy=0.52, clean=24)),
        (1.02, pose(REST, hy=0.60, cyaw=-4, hyaw=-6, clean=18, ha=-58, hr=0.46, hh=0.74, az=-72, el=-10, edge=310, spin=360)),
        (1.25, pose(REST, spin=360, edge=270))],
        {'l': (0.20, 0.32, 6), 'r': (-0.24, -0.58, -44)},
        [Step('r', 0.08, 0.27, -0.24, 0.86, 0, 0.13), Step('l', 0.24, 0.43, 0.24, 0.80, 20, 0.12),
         Step('r', 0.40, 0.52, -0.18, 1.66, 0, 0.09), *back_to_rest(0.84, ahead=1.36)],
        way=((0, 0), (0.09, 0.02), (0.47, 1.16), (0.60, 1.26), (0.84, 1.28), (1.06, 1.36)))


def crash():
    """坠地: the blade carried on up and over, a hop, and down into the ground with all of it."""
    start = pose(WHIRL_END, spin=0, edge=6)
    up = pose(OVERHEAD, hy=0.92, az=34, el=92, ha=14, hr=0.30, hh=1.70, cyaw=18, hyaw=10, clean=-8, edge=-60, two=0.6)
    over = pose(OVERHEAD, hy=1.10)
    down = pose(CRASH_END, hy=0.72, clean=20, hlean=12, ha=-4, hr=0.56, hh=1.20, el=30)
    return Take('zj_crash', 1.65, [
        (0, start), (0.07, pose(start, hy=0.42, clean=36, az=104, el=14, ha=58, edge=0)), (0.19, up), (0.29, over),
        (0.365, pose(over, hy=1.04, el=136, clean=-26, lpitch=12)), (0.425, down), (0.465, CRASH_END),
        (0.52, pose(CRASH_END, hy=0.37, clean=60, hh=0.45, el=-19)), (0.86, pose(CRASH_END, hy=0.41, clean=50)),
        (1.12, pose(REST, hy=0.54, clean=30, cyaw=-20, ha=-36, hr=0.52, hh=0.62, az=-40, el=-16, two=0.3)),
        (1.38, pose(REST, hy=0.61, clean=17, ha=-88, hr=0.45, hh=0.64, az=-126, el=-13)), (1.65, REST)],
        {'l': (0.24, -0.52, 20), 'r': (-0.18, 0.38, 0)},
        [Step('l', 0.08, 0.44, 0.20, 1.72, 6, 0.42, carried=True), Step('r', 0.10, 0.45, -0.24, 0.76, -34, 0.36, carried=True),
         *back_to_rest(1.00, ahead=1.42)],
        way=((0, 0), (0.08, 0.04), (0.44, 1.20), (0.54, 1.26), (1.00, 1.28), (1.28, 1.42)))


# ---- the charge

CHARGED = pose(REST, hx=-0.04, hy=0.44, hz=-0.10, hyaw=-46, hlean=12, hbank=6, cyaw=-70, clean=16, cbank=8, lyaw=2, lpitch=-2,
               ha=-64, hr=0.34, hh=1.38, az=-196, el=40, edge=-60, two=1, fa=0, fr=0.3, fh=1.2)
BRACED = {'l': (0.20, 0.42, 10), 'r': (-0.26, -0.46, -58)}


def tremble(t, pose_):
    """What holding it in costs."""
    pose_['az'] += 0.9 * math.sin(2 * math.pi * 10 * t)
    pose_['el'] += 0.7 * math.sin(2 * math.pi * 10 * t + 1.1)
    pose_['cyaw'] += 0.5 * math.sin(2 * math.pi * 10 * t + 0.6)


def charge():
    """蓄力: down and back, the blade gathered over the shoulder."""
    return Take('zj_charge', 0.50, [
        (0, REST), (0.16, pose(REST, hy=0.52, hyaw=-40, cyaw=-58, clean=22, ha=-104, hr=0.42, hh=0.78, az=-176, el=-2, two=0.4)),
        (0.34, pose(CHARGED, hy=0.46, el=46, hh=1.40, two=1)), (0.50, CHARGED)],
        STANCE, [Step('l', 0.06, 0.24, *BRACED['l'], 0.07), Step('r', 0.14, 0.32, *BRACED['r'], 0.05)])


def charge_hold():
    deep = pose(CHARGED, hy=0.425, cyaw=-73, clean=18, hh=1.36)
    return Take('zj_charge_hold', 1.20, [(0, CHARGED), (0.6, deep), (1.20, CHARGED)], BRACED, loop=True, lead=0, shake=tremble)


def release():
    """坠月: out of the charge in one bound, over the head and into the ground."""
    over = pose(OVERHEAD, hy=1.24, hz=0.04, clean=-24, el=134, hyaw=-20, cyaw=-22)
    return Take('zj_release', 1.45, [
        (0, CHARGED), (0.055, pose(CHARGED, hy=0.40, cyaw=-78, el=48)), (0.15, pose(over, hy=0.98, cyaw=-40, el=100, ha=-30, hh=1.68)),
        (0.235, over), (0.295, pose(CRASH_END, hy=0.86, clean=18, hlean=10, hr=0.54, hh=1.28, el=38)), (0.335, CRASH_END),
        (0.40, pose(CRASH_END, hy=0.355, clean=62, hh=0.44, el=-18.5)), (0.74, pose(CRASH_END, hy=0.40, clean=52)),
        (0.98, pose(REST, hy=0.54, clean=30, cyaw=-20, ha=-36, hr=0.52, hh=0.62, az=-40, el=-16, two=0.3)),
        (1.22, pose(REST, hy=0.61, clean=17, ha=-88, hr=0.45, hh=0.64, az=-126, el=-13)), (1.45, REST)],
        BRACED,
        [Step('r', 0.05, 0.325, -0.24, 1.74, -30, 0.50, carried=True), Step('l', 0.07, 0.315, 0.20, 2.72, 6, 0.58, carried=True),
         *back_to_rest(0.88, ahead=2.40)],
        way=((0, 0), (0.05, 0.02), (0.315, 2.14), (0.42, 2.22), (0.88, 2.24), (1.14, 2.40)))


# ---- the guard

# hilt out on the right at the shoulder, the blade level across the body, the left palm behind it
GUARD = pose(REST, hx=0.0, hy=0.54, hz=-0.04, hyaw=-20, hlean=8, hbank=0, cyaw=-22, clean=12, cbank=2, lyaw=0, lpitch=4,
             ha=-50, hr=0.48, hh=1.22, az=66, el=-6, edge=88, two=0, fa=26, fr=0.52, fh=1.04)
GUARDED = {'l': (0.20, 0.34, 10), 'r': (-0.23, -0.34, -46)}


def guard_in():
    return Take('zj_guard_in', 0.20, [
        (0, REST), (0.07, pose(REST, hy=0.56, cyaw=-40, clean=16, ha=-86, hr=0.48, hh=0.92, az=-64, el=6, edge=0)), (0.13, GUARD),
        (0.20, GUARD)], STANCE, [Step('l', 0.0, 0.12, *GUARDED['l'], 0.05), Step('r', 0.04, 0.16, *GUARDED['r'], 0.04)])


def guard():
    return Take('zj_guard', 2.4, [(0, GUARD), (1.2, pose(GUARD, hy=0.527, clean=13.5, hh=1.205, cyaw=-23.5)), (2.4, GUARD)], GUARDED,
                loop=True, lead=0)


def guard_hit():
    """Jarred back on its heels, and in again."""
    struck = pose(GUARD, hy=0.51, hz=-0.09, hlean=0, clean=-8, cyaw=-30, cbank=6, hr=0.35, hh=1.25, az=74, el=-2, fr=0.38, fh=1.08, lpitch=-4)
    return Take('zj_guard_hit', 0.50, [(0, GUARD), (0.05, struck), (0.13, pose(struck, hy=0.50, clean=-3, hr=0.38)),
                                       (0.34, pose(GUARD, hy=0.52, clean=17, hr=0.51)), (0.50, GUARD)], GUARDED)


def parry():
    """The blow struck aside: the blade snapped up and out, the body behind it."""
    off = pose(GUARD, hy=0.50, hz=0.08, hyaw=2, cyaw=14, clean=16, ha=-20, hr=0.55, hh=1.42, az=36, el=30, edge=110, fa=48, fr=0.52, fh=1.30)
    return Take('zj_parry', 0.42, [(0, GUARD), (0.055, off), (0.15, pose(off, cyaw=20, az=28, el=36, hh=1.46)), (0.42, GUARD)], GUARDED)


def guard_out():
    return Take('zj_guard_out', 0.30, [
        (0, GUARD), (0.12, pose(REST, hy=0.59, cyaw=-32, clean=15, ha=-82, hr=0.47, hh=0.86, az=-70, el=2, edge=-10)), (0.30, REST)],
        GUARDED, [Step('l', 0.06, 0.24, *STANCE['l'], 0.05), Step('r', 0.10, 0.28, *STANCE['r'], 0.04)])


# ---- on the move

GLIDE = pose(REST, hx=-0.02, hy=0.44, hz=-0.10, hyaw=-34, hlean=30, hbank=6, cyaw=-52, clean=50, cbank=10, lyaw=0, lpitch=14, ha=-134,
             hr=0.50, hh=0.62, az=-182, el=3, edge=-60, fa=8, fr=0.46, fh=0.66)


def dash():
    """掠影: off the mark at once, low and long over the ground, and a foot down to stop on."""
    far = 4.90
    stop = pose(GLIDE, hy=0.47, hz=-0.16, hlean=2, clean=14, cyaw=-58, hyaw=-46, lpitch=4, ha=-120, hh=0.60, az=-196, el=-6, fa=30, fr=0.48, fh=1.02)
    return Take('zj_dash', 0.62, [
        (0, REST), (0.05, pose(GLIDE, hy=0.47)), (0.13, GLIDE), (0.27, pose(GLIDE, hy=0.46, clean=44)), (0.36, stop),
        (0.44, pose(stop, hy=0.50, clean=20, cyaw=-50)), (0.62, REST)],
        STANCE,
        [Step('l', 0.01, 0.34, 0.20, far + 0.42, 14, 0.05, carried=True), Step('r', 0.02, 0.38, -0.25, far - 0.44, -54, 0.09, carried=True),
         Step('l', 0.42, 0.56, 0.19, far + 0.20, 12, 0.04), Step('r', 0.46, 0.60, -0.21, far - 0.24, -38, 0.04)],
        way=((0, 0), (0.02, 0.10), (0.09, 1.10), (0.18, 2.66), (0.28, 4.04), (0.36, 4.68), (0.44, far), (0.62, far)))


def lunge():
    """掠斩: out of a run or a dash, sliding in low, the blade dragged from the ground across what is ahead."""
    coil = pose(GLIDE, hy=0.42, cyaw=-74, clean=36, az=-190, el=-2, ha=-128)
    through = pose(REND_END, hy=0.42, hyaw=8, cyaw=8, clean=34, cbank=0, ha=-6, hr=0.52, hh=0.80, az=-22, el=0, edge=4, fa=70, fr=0.42)
    end = pose(REND_END, hy=0.43, clean=30)
    home = pose(REST, hy=0.60, cyaw=-4, hyaw=-6, clean=18, ha=-58, hr=0.46, hh=0.76, az=-72, el=-10, edge=-50)
    return Take('zj_lunge', 1.15, [
        (0, REST), (0.08, coil), (0.15, pose(coil, hyaw=-20, cyaw=-44, az=-136, ha=-92, hh=0.62, edge=-8)), (0.207, through),
        (0.275, end), (0.38, pose(end, az=134, el=23, ha=68, cyaw=64, hyaw=41)), (0.58, pose(REND_END, az=142, el=18, ha=66, hy=0.52, clean=22)),
        (0.86, home), (1.15, REST)],
        STANCE,
        [Step('r', 0.02, 0.22, -0.18, 2.36, -4, 0.10, carried=True), Step('l', 0.05, 0.34, 0.26, 1.44, 46, 0.05, carried=True),
         *back_to_rest(0.66, ahead=2.24)],
        way=((0, 0), (0.03, 0.06), (0.20, 1.72), (0.34, 2.04), (0.62, 2.08), (0.92, 2.24)))


def air():
    """Off the ground: from over the right shoulder down across to the left, the knees drawn up into it."""
    coil = pose(REST, hy=0.72, hyaw=-34, hlean=-6, cyaw=-58, clean=-6, cbank=8, ha=-58, hr=0.36, hh=1.52, az=-170, el=56, edge=-50, two=1,
                lpitch=10)
    through = pose(REST, hy=0.70, hyaw=4, hlean=16, cyaw=6, clean=30, cbank=-6, ha=-4, hr=0.56, hh=1.12, az=-6, el=6, edge=-46, two=1, lpitch=18)
    end = pose(REST, hy=0.69, hyaw=26, hlean=22, cyaw=48, clean=40, cbank=-12, ha=44, hr=0.50, hh=0.74, az=78, el=-28, edge=-40, two=0.6, lpitch=20,
               fa=80)
    aloft = {'l': (0.18, 0.12, 10), 'r': (-0.18, -0.14, -20)}
    return Take('zj_air', 0.70, [
        (0, pose(REST, hy=0.70)), (0.11, coil), (0.165, pose(coil, hyaw=-18, cyaw=-32, az=-150, el=88, ha=-30, hh=1.56)), (0.22, through), (0.275, end),
        (0.40, pose(end, az=92, el=-24, cyaw=54)), (0.70, pose(REST, hy=0.69))], aloft,
        [Step('l', 0.0, 0.14, 0.18, 0.26, 6, 0.0), Step('r', 0.0, 0.14, -0.18, -0.30, -20, 0.0), Step('l', 0.44, 0.68, *aloft['l'], 0.0),
         Step('r', 0.44, 0.68, *aloft['r'], 0.0)])


def riposte():
    """断岳: from the blow struck aside, the blade already high, straight down through whoever struck it."""
    high = pose(GUARD, hy=0.50, hz=0.08, hyaw=2, cyaw=14, clean=16, ha=-20, hr=0.55, hh=1.42, az=36, el=30, edge=110, fa=48, fr=0.52, fh=1.30)
    up = pose(OVERHEAD, hy=0.66, az=10, el=112, ha=-8, hr=0.26, hh=1.74, cyaw=-10, hyaw=-10, clean=-14, edge=-90, two=1)
    over = pose(OVERHEAD, hy=0.70, el=134, clean=-20)
    down = pose(CRASH_END, hy=0.62, clean=18, hlean=12, ha=-4, hr=0.57, hh=1.16, el=30)
    return Take('zj_riposte', 1.35, [
        (0, high), (0.09, up), (0.165, over), (0.225, down), (0.27, CRASH_END), (0.33, pose(CRASH_END, hy=0.37, clean=60, hh=0.45, el=-19)),
        (0.62, pose(CRASH_END, hy=0.41, clean=50)), (0.88, pose(REST, hy=0.54, clean=30, cyaw=-20, ha=-36, hr=0.52, hh=0.62, az=-40, el=-16, two=0.3)),
        (1.12, pose(REST, hy=0.61, clean=17, ha=-88, hr=0.45, hh=0.64, az=-126, el=-13)), (1.35, REST)],
        GUARDED,
        [Step('l', 0.05, 0.245, 0.20, 1.42, 6, 0.16, carried=True), Step('r', 0.10, 0.30, -0.24, 0.46, -34, 0.06), *back_to_rest(0.76, ahead=1.08)],
        way=((0, 0), (0.05, 0.02), (0.245, 0.88), (0.36, 0.96), (0.76, 0.98), (1.00, 1.08)))


def eclipse():
    """蚀月: up out of the ground behind across to the left, once round after it, and down across the same way: the two
    cuts are crossed."""
    drawn = pose(REST, hy=0.51, hyaw=-50, hlean=12, hbank=6, cyaw=-78, clean=28, cbank=10, lyaw=8, ha=-126, hr=0.46, hh=0.58, az=-188,
                 el=-13, edge=-20, fa=10, fr=0.44, fh=0.96)
    coil = pose(drawn, hy=0.46, hyaw=-56, cyaw=-88, clean=32, ha=-132, az=-202, el=-9, edge=22)
    into = pose(coil, hy=0.49, hyaw=-22, cyaw=-42, clean=26, az=-128, el=-17, ha=-88, hh=0.62, edge=40, fa=40)
    through = pose(REST, hy=0.57, hz=0.05, hyaw=8, hlean=6, hbank=-3, cyaw=10, clean=16, cbank=-6, ha=-4, hr=0.55, hh=1.02, az=-14, el=16, edge=50,
                   fa=84, fr=0.44, fh=0.9)
    rising = pose(REST, hy=0.64, hz=0.04, hyaw=34, hlean=0, hbank=-6, cyaw=56, clean=-2, cbank=-14, ha=52, hr=0.46, hh=1.50, az=86, el=54, edge=58,
                  fa=120, fr=0.46, fh=0.82)
    round_ = pose(REST, hy=0.62, hyaw=8, hlean=0, hbank=0, cyaw=18, clean=-6, cbank=-4, ha=16, hr=0.36, hh=1.64, az=40, el=66, edge=24, two=0.5,
                  fa=60, fr=0.4, fh=1.2, spin=126)
    high = pose(REST, hy=0.62, hyaw=-34, hlean=-4, hbank=4, cyaw=-60, clean=-8, cbank=10, ha=-50, hr=0.36, hh=1.62, az=-64, el=64, edge=-46, two=1,
                lpitch=8, spin=348)
    across = pose(REST, hy=0.52, hz=0.08, hyaw=4, hlean=14, cyaw=6, clean=26, cbank=-4, ha=-6, hr=0.56, hh=1.06, az=-8, el=12, edge=-46, two=1,
                  lpitch=10, spin=360)
    end = pose(REST, hx=0.04, hy=0.45, hz=0.08, hyaw=36, hlean=17, hbank=-5, cyaw=56, clean=38, cbank=-12, lyaw=8, ha=54, hr=0.50, hh=0.74, az=86,
               el=-17, edge=-40, two=0.4, fa=112, fr=0.46, fh=0.76, spin=360)
    home = pose(REST, hy=0.60, cyaw=-4, hyaw=-6, clean=18, ha=-58, hr=0.46, hh=0.74, az=-72, el=-10, edge=-60, spin=360)
    return Take('zj_eclipse', 1.60, [
        (0, REST), (0.13, drawn), (0.245, coil), (0.30, into), (0.345, through), (0.405, rising), (0.51, round_),
        (0.61, pose(high, spin=258, az=-26, el=72, cyaw=-36, hyaw=-18, ha=-28, edge=-18)), (0.685, high), (0.74, across), (0.795, end),
        (0.90, pose(end, az=100, el=-11, ha=62, cyaw=63, hyaw=40)), (1.08, pose(end, az=102, el=-13, ha=60, cyaw=55, hy=0.50, clean=31)),
        (1.34, home), (1.60, pose(REST, spin=360))],
        STANCE,
        [Step('r', 0.20, 0.345, -0.17, 0.72, -4, 0.12), Step('l', 0.31, 0.44, 0.24, -0.02, 40, 0.03),
         Step('l', 0.45, 0.60, 0.22, 0.88, 10, 0.11), Step('r', 0.57, 0.745, -0.17, 1.40, -4, 0.13), Step('l', 0.73, 0.86, 0.24, 0.54, 42, 0.03),
         *back_to_rest(1.10, ahead=1.28)],
        way=((0, 0), (0.21, 0.0), (0.345, 0.42), (0.44, 0.50), (0.60, 0.62), (0.68, 0.68), (0.745, 1.02), (0.86, 1.10), (1.10, 1.12), (1.38, 1.28)))


# ---- standing and walking

def idle():
    low = pose(REST, hy=0.643, cyaw=-35.5, clean=12.6, cbank=4.6, hh=0.606, fh=0.785, fa=35)
    return Take('zj_idle', 3.6, [(0, REST), (1.7, low), (3.6, REST)], STANCE, loop=True, lead=0)


def striding(name, seconds, base, stride, high, bob, sway, support):
    """A loop walked on the spot, a foot either side of the middle in turn, left first."""

    class Walk(Take):
        def foot(self, side, t):
            u = (t / seconds + (0 if side == 'l' else 0.5)) % 1.0
            sign = 1 if side == 'l' else -1
            if u < support:
                return sign * 0.15, stride * (0.5 - u / support), sign * 8, 0.0
            v = (u - support) / (1 - support)
            return sign * 0.14, stride * (-0.5 + v * v * (3 - 2 * v)), sign * 8, high * math.sin(math.pi * v)

    def moving(t, made):
        a = 2 * math.pi * t / seconds
        made['hy'] += -bob * math.cos(2 * a + 0.6)
        made['hyaw'] += -sway * math.cos(a)
        made['cyaw'] += sway * 0.8 * math.cos(a)
        made['cbank'] += 2.0 * math.sin(a)
        made['hh'] += -bob * 0.6 * math.cos(2 * a + 0.2)
        made['ha'] += 3.5 * math.cos(a - 0.4)
        made['az'] += 3.0 * math.cos(a - 1.0)
        made['fa'] += -24 * math.cos(a)

    return Walk(name, seconds, [(0, base), (seconds, base)], STANCE, loop=True, lead=0, shake=moving)


def walk():
    return striding('zj_walk', 1.0, pose(REST, hy=0.62, clean=18, hlean=8, hyaw=-12, cyaw=-26, fa=20, fr=0.36, fh=0.74), 0.52, 0.08, 0.010, 7, 0.56)


def run():
    """Only its right arm is played, over the built-in player's own run: the trunk as upright as that one's."""
    return striding('zj_run', 0.6, pose(REST, hy=0.66, clean=13, hlean=6, hyaw=-6, cyaw=-18, ha=-104, hr=0.44, hh=0.66, az=-158, el=-19, fa=20,
                                        fr=0.4, fh=0.9), 0.60, 0.16, 0.016, 10, 0.42)


def draw():
    """拔刀: off the back, over the shoulder, and its tip let down on the ground."""
    slung = pose(REST, hy=0.66, hyaw=-10, cyaw=-22, clean=4, cbank=4, ha=-70, hr=0.26, hh=1.56, az=150, el=-58, edge=90)
    return Take('zj_draw', 0.55, [
        (0, slung), (0.14, pose(slung, hh=1.66, el=-30, cyaw=-30)), (0.27, pose(REST, hy=0.62, cyaw=-20, clean=12, ha=-60, hr=0.5, hh=1.30, az=-90, el=36, edge=-60)),
        (0.36, pose(REST, hy=0.58, clean=22, hh=0.64, el=-13)), (0.55, REST)], STANCE)


def leap():
    """The finisher's: out of the charge, over most of six blocks, and down into the drop's landing."""
    over = pose(OVERHEAD, hy=2.45, hz=0.02, clean=-26, el=138, hyaw=-20, cyaw=-22)
    return Take('zj_leap', 0.94, [
        (0, CHARGED), (0.14, pose(CHARGED, hy=0.37, clean=26, el=30)), (0.24, pose(over, hy=1.25, cyaw=-46, el=78, ha=-40, hh=2.0, clean=-6)),
        (0.46, pose(over, hh=3.45)), (0.62, pose(over, hy=2.0, hh=3.05, el=146, clean=-30)), (0.76, pose(CRASH_END, hy=0.80, clean=20, hh=1.20, el=30)),
        (0.80, CRASH_END), (0.94, pose(CRASH_END, hy=0.36, clean=61, hh=0.445, el=-18.7))],
        BRACED,
        [Step('l', 0.14, 0.80, 0.20, 5.5 + 0.58, 6, 1.9, carried=True), Step('r', 0.17, 0.80, -0.24, 5.5 - 0.40, -30, 1.75, carried=True)],
        way=((0, 0), (0.12, 0.0), (0.18, 0.12), (0.80, 5.5), (0.94, 5.5)))


def takes():
    return [idle(), walk(), run(), draw(), rend(), reverse(), whirl(), crash(), charge(), charge_hold(), release(), guard_in(), guard(), guard_hit(),
            parry(), riposte(), guard_out(), dash(), lunge(), air(), leap(), eclipse()]
