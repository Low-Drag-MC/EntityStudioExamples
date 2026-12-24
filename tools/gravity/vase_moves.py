"""The vase man's clips. It runs at 5.6 blocks a second, and its blow lands 0.42 s after it has begun."""
import math

from mathutils import Quaternion, Vector

from actor import Actor
from gaits import add, breathing, ease, gait, steady
from kit import Clip, Swing, euler
from vase import BODY

SPEED = 5.6

STAND = BODY.stance(hips_p=(0, 0.01, -0.035), hips_r=(3, 0, 0), chest_r=(5, 0, 0), head_r=(-4, 0, 0),
                    hand_L_p=(0.40, -0.12, 0.80), hand_R_p=(-0.40, -0.12, 0.80), hand_L_r=(-38, -8, 6), hand_R_r=(-38, 8, -6),
                    foot_L_p=(0.16, -0.05, 0.11), foot_R_p=(-0.16, 0.06, 0.11), foot_L_r=(0, 8, 0), foot_R_r=(0, -10, 0))
A = Actor(BODY, STAND)


def rattle(beats, seconds, high=0.012, lean=3.0):
    """The bowl hops on its head."""
    def layer(t, c):
        a = math.pi * beats * t / seconds
        add(c, 'hat_p', (0, 0, high * abs(math.sin(a))))
        add(c, 'hat_r', (lean * math.sin(a * 2 + 0.6), 0, lean * 0.7 * math.sin(a)))
    return layer


def runs():
    clip = steady('run', 0.50, gait(BODY, 0.50, 0.50 * SPEED, lift=0.26, bob=0.045, sway=0.03, lean=17, twist=15, duty=0.36, width=0.8, tilt=5))
    clip.key(0, hand_L_p=(0.38, -0.10, 0.93), hand_R_p=(-0.38, -0.10, 0.93), hand_L_r=(-62, -10, 14), hand_R_r=(-62, 10, -14), head_r=(-10, 0, 0))

    def arms(t, c):
        a = 2 * math.pi * t / 0.50
        for side, s in (('L', 1), ('R', -1)):
            w = s * math.cos(a)
            add(c, f'hand_{side}_p', (0.03 * s * abs(w), 0.30 * w, 0.10 - 0.12 * w))
            c[f'hand_{side}_r'] = euler(30 * w, 0, 0) @ c[f'hand_{side}_r']
        # off the ground twice in a round
        c['root_p'] = Vector((0, 0, 0.05 * max(0.0, math.sin(2 * a + 0.9))))
    clip.layer(arms)
    clip.layer(rattle(4, 0.50, 0.022, 5))
    return clip


def tumbles():
    """Head over heels, once a clip, about its middle."""
    seconds = 0.9
    clip = Clip('tumble', seconds, loop=True)
    for control, value in STAND.items():
        clip.key(0, **{control: value})

    def layer(t, c):
        a = 2 * math.pi * t / seconds
        spin = Quaternion((1, 0, 0), a)
        middle = Vector((0, 0, 0.95))
        c['root_r'] = spin
        c['root_p'] = middle - spin @ middle
        for side, s in (('L', 1), ('R', -1)):
            b = 2 * a + (0 if s > 0 else 2.2)
            c[f'hand_{side}_p'] = Vector((s * (0.62 + 0.08 * math.sin(b)), -0.10 + 0.22 * math.cos(b), 1.30 + 0.24 * math.sin(b)))
            c[f'hand_{side}_r'] = euler(-60 + 40 * math.sin(b), 0, s * (-70))
            d = 2 * a + (1.0 if s > 0 else 4.1)
            c[f'foot_{side}_p'] = Vector((s * 0.24, -0.10 + 0.30 * math.cos(d), 0.30 + 0.10 * math.sin(d)))
            c[f'foot_{side}_r'] = euler(35 + 25 * math.sin(d), s * 12, 0)
        c['chest_r'] = euler(-6 + 10 * math.sin(2 * a), 12 * math.sin(a), 0)
        c['head_r'] = euler(-14, 18 * math.sin(2 * a), 8 * math.cos(a))
        c['hat_p'] = Vector((0, 0.01, 0.055 + 0.03 * math.sin(3 * a)))
        c['hat_r'] = euler(-10 + 6 * math.sin(2 * a), 0, 10 * math.sin(a))
    clip.layer(layer)
    return clip


def clips():
    idle = steady('idle', 2.4, breathing(2.4, 1.2))
    idle.layer(lambda t, c: add(c, 'hat_r', (2.0 * math.sin(2 * math.pi * t / 2.4 - 1.0), 0, 0)))
    out = [idle, runs(), tumbles()]

    # the right plate from over its head, down and across
    over = dict(hand_R_p=(-0.30, 0.12, 1.62), hand_R_r=(-205, 0, 10), elbow_R_p=(-0.9, 0.3, 1.5), hand_L_p=(0.36, -0.42, 1.06), hand_L_r=(-88, -20, 10), chest_r=(-12, -34, 5),
                waist_r=(-4, -12, 0), hips_r=(-2, -14, 0), hips_p=(-0.02, 0.10, -0.05), head_r=(8, 40, 0), hat_p=(0, 0, 0.03), hat_r=(-10, 0, 0),
                foot_L_p=(0.17, -0.12, 0.22), foot_L_r=(-14, 8, 0))
    hit = dict(hand_R_p=(-0.02, -0.60, 0.98), hand_R_r=(-66, 14, 24), elbow_R_p=(-0.6, -0.1, 0.9), hand_L_p=(0.46, 0.16, 0.92), hand_L_r=(-10, 0, -20), chest_r=(24, 30, 0),
               waist_r=(8, 10, 0), hips_r=(10, 16, 0), hips_p=(0, -0.17, -0.13), head_r=(-18, -30, 0), hat_p=(0, 0, 0), hat_r=(9, 0, 0),
               foot_L_p=(0.17, -0.44, 0.11), foot_L_r=(0, 4, 0), foot_R_r=(26, -14, 0), foot_R_p=(-0.17, 0.14, 0.135))
    through = dict(hit, hand_R_p=(0.16, -0.44, 0.72), hand_R_r=(-22, 20, 34), chest_r=(30, 38, 0), hips_p=(0, -0.17, -0.16), hat_p=(0, -0.01, 0.035))
    out.append(A.clip('strike', 1.0, (0, {}), (0.27, over), (0.33, over, dict(hand_R_p=(-0.30, 0.15, 1.64))), (0.42, hit), (0.52, through), (0.68, through, dict(hat_p=(0, 0, 0))), (1.0, {})))

    # both at once, as shears
    wide = dict(hand_L_p=(0.74, 0.06, 1.24), hand_R_p=(-0.74, 0.06, 1.24), hand_L_r=(-80, 40, 0), hand_R_r=(-80, -40, 0), chest_r=(-14, 0, 0), waist_r=(-6, 0, 0), hips_r=(-4, 0, 0),
                hips_p=(0, 0.10, 0.0), head_r=(12, 0, 0), foot_R_p=(-0.17, -0.06, 0.24), foot_R_r=(-16, -8, 0), hat_p=(0, 0, 0.03), hat_r=(-12, 0, 0), elbow_L_p=(1.0, 0.7, 0.8), elbow_R_p=(-1.0, 0.7, 0.8))
    shut = dict(hand_L_p=(0.10, -0.62, 1.10), hand_R_p=(-0.10, -0.62, 1.04), hand_L_r=(-90, -30, 0), hand_R_r=(-90, 30, 0), chest_r=(22, 0, 0), waist_r=(8, 0, 0), hips_r=(8, 0, 0),
                hips_p=(0, -0.16, -0.14), head_r=(-20, 0, 0), foot_R_p=(-0.17, -0.42, 0.11), foot_R_r=(0, -6, 0), foot_L_p=(0.17, 0.14, 0.135), foot_L_r=(26, 10, 0), hat_r=(9, 0, 0),
                elbow_L_p=(0.9, 0.2, 0.9), elbow_R_p=(-0.9, 0.2, 0.9))
    crossed = dict(shut, hand_L_p=(-0.10, -0.52, 1.06), hand_R_p=(0.10, -0.52, 1.00), hand_L_r=(-86, -56, 0), hand_R_r=(-86, 56, 0), hat_p=(0, 0, 0.03))
    out.append(A.clip('shears', 1.0, (0, {}), (0.27, wide), (0.33, wide), (0.42, shut), (0.50, crossed), (0.66, crossed, dict(hat_p=(0, 0, 0))), (1.0, {})))

    low = dict(hips_p=(0, 0.04, -0.34), hips_r=(16, 0, 0), waist_r=(10, 0, 0), chest_r=(20, 0, 0), head_r=(-6, 0, 0), hand_L_p=(0.56, -0.10, 0.92), hand_R_p=(-0.56, -0.10, 0.92),
               hand_L_r=(-50, 0, -40), hand_R_r=(-50, 0, 40), foot_L_p=(0.24, -0.08, 0.11), foot_R_p=(-0.24, 0.08, 0.11), hat_p=(0, 0, 0.0), hat_r=(6, 0, 0))
    dizzy = lambda s: dict(hips_p=(0.04 * s, 0.0, -0.08), hips_r=(5, 0, 5 * s), chest_r=(8, 8 * s, -8 * s), head_r=(4, -14 * s, 10 * s), hat_r=(4, 0, -9 * s),
                           hand_L_p=(0.50, -0.08, 0.86), hand_R_p=(-0.50, -0.08, 0.86), hand_L_r=(-34, 0, -22), hand_R_r=(-34, 0, 22))
    out.append(A.clip('land', 1.1, (0, low), (0.07, low, dict(hips_p=(0, 0.05, -0.40), hat_p=(0, 0, 0.02))), (0.16, low, dict(hat_p=(0, 0, 0.09), hips_p=(0, 0.05, -0.38))),
                      (0.30, low, dict(hips_p=(0, 0.04, -0.28))), (0.52, dizzy(1)), (0.78, dizzy(-0.8)), (1.1, {})))

    back = dict(chest_r=(-20, 12, 0), waist_r=(-6, 4, 0), head_r=(14, 10, 6), hips_p=(0, 0.07, -0.05), hand_L_p=(0.54, -0.18, 1.02), hand_R_p=(-0.50, 0.04, 0.90), hat_p=(0, 0.01, 0.05), hat_r=(-14, 0, 6))
    out.append(A.clip('hurt', 0.40, (0, {}), (0.07, back), (0.40, {})))

    # it is a jar that stands about, and then it is not
    jar = dict(root_p=(0, 0, -0.76), hips_p=(0, 0, 0.0), hips_r=(0, 0, 0), waist_r=(0, 0, 0), chest_r=(0, 0, 0), head_r=(0, 0, 0), hat_p=(0, 0, -0.115), hat_r=(-9, 0, 0),
               hand_L_p=(0.30, 0.02, 0.68), hand_R_p=(-0.30, 0.02, 0.68), hand_L_r=(0, 0, 0), hand_R_r=(0, 0, 0), foot_L_p=(0.125, 0, 0.11), foot_R_p=(-0.125, 0, 0.11),
               foot_L_r=(0, 0, 0), foot_R_r=(0, 0, 0))
    peep = dict(jar, hat_p=(0, 0, 0.03), hat_r=(-14, 0, 0), head_r=(0, 28, 0))
    up = dict(root_p=(0, 0, 0.22), hips_p=(0, 0, 0.0), chest_r=(-10, 0, 0), hand_L_p=(0.66, -0.05, 1.42), hand_R_p=(-0.66, -0.05, 1.42), hand_L_r=(-120, 0, -30), hand_R_r=(-120, 0, 30),
              foot_L_p=(0.18, 0.0, 0.24), foot_R_p=(-0.18, 0.0, 0.24), foot_L_r=(36, 0, 0), foot_R_r=(36, 0, 0), hat_p=(0, 0, 0.10), hat_r=(-6, 0, 0))
    out.append(A.clip('rise', 1.35, (0, jar), (0.10, jar), (0.24, peep), (0.40, peep, dict(head_r=(0, -28, 0))), (0.50, jar, dict(root_p=(0, 0, -0.80))), (0.72, up),
                      (0.90, low, dict(root_p=(0, 0, 0))), (1.35, dict(root_p=(0, 0, 0)))))

    # it has won: plates clapped over its head
    def clap(s):
        return dict(hand_L_p=(0.08 + 0.30 * s, -0.16, 1.72), hand_R_p=(-0.08 - 0.30 * s, -0.16, 1.72), hand_L_r=(-176, 0, -10 - 24 * s), hand_R_r=(-176, 0, 10 + 24 * s),
                    elbow_L_p=(0.9, 0.0, 1.3), elbow_R_p=(-0.9, 0.0, 1.3), chest_r=(-8 + 5 * s, 0, 0), head_r=(-6 - 6 * s, 0, 0), hips_p=(0, 0, -0.03 - 0.07 * (1 - s)),
                    hat_p=(0, 0, 0.05 * (1 - s)), hat_r=(5 * s, 0, 0))
    cheer = A.clip('cheer', 0.8, (0, clap(1)), (0.20, clap(0)), (0.40, clap(1)), (0.60, clap(0)), (0.80, clap(1)))
    cheer.loop = True
    cheer.layer(lambda t, c: add(c, 'hips_r', (0, 0, 5 * math.sin(2 * math.pi * t / 0.8))))
    out.append(cheer)
    return out


SWINGS = ()
