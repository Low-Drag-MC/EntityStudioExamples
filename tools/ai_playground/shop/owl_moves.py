"""The shopkeeper's clips. Forward is -y. Its wings are said by where the wrist's fist is, where the fingers point and where
the palm looks; the other wing is the mirror of the one named."""
import math

from mathutils import Quaternion, Vector

from actor import Actor
from gaits import add, breathing, ease, gait
from kit import Clip, Swing, aim, euler
from owl import BODY

DOWN = Vector((0, 0, -1))


def one(side, p, f, n, elbow=None, fan=6.0, curl=0.0, tip=None, thumb=0.0, spread=0.0, long=0.0):
    """One wing. p, f and n are the left's, mirrored for the right. fan spreads the fingers, curl bends them to the palm,
    spread turns the long feathers of the arm out from it, long draws the fingers out of the hand: a wing in flight is
    longer than an arm."""
    s = 1 if side == 'L' else -1

    def m(v):
        return Vector((s * v[0], v[1], v[2]))
    out = {f'hand_{side}_p': m(p), f'hand_{side}_r': aim(DOWN, Vector((-s, 0, 0)), m(f), m(n))}
    out[f'elbow_{side}_p'] = m(elbow or (0.95, 0.75, 0.62))
    tip = curl if tip is None else tip
    for i in range(3):
        out[f'fin{i + 1}a.{side}_r'] = euler((i - 0.9) * fan, 0, s * curl)
        out[f'fin{i + 1}b.{side}_r'] = euler((i - 0.9) * fan * 0.2, 0, s * tip)
        out[f'fin{i + 1}a.{side}_p'] = Vector((0, 0, -long * (1.25 - 0.25 * i)))
    out[f'thumb.{side}_r'] = euler(-thumb, 0, s * curl * 0.6)
    out[f'sec.{side}_r'] = euler(spread, 0, 0)
    out[f'ter.{side}_r'] = euler(spread * 0.8, 0, 0)
    return out


def both(*args, **more):
    return {**one('L', *args, **more), **one('R', *args, **more)}


def feet(y=0.0, z=0.10, x=0.18, turn=8.0, pitch=0.0, toes=0.0, heel=0.0):
    out = {}
    for side, s in (('L', 1), ('R', -1)):
        out[f'foot_{side}_p'] = (s * x, y, z)
        out[f'foot_{side}_r'] = (pitch, s * turn, 0)
        out[f'toes.{side}_r'] = (toes, 0, 0)
        out[f'heel.{side}_r'] = (heel, 0, 0)
    return out


# ---- what its wings do again and again
BELLY = both((0.405, -0.455, 0.800), (-0.84, -0.32, -0.20), (0.25, 0.95, 0.0), fan=10, curl=6, tip=14)
SIDES = both((0.555, -0.02, 0.600), (0.10, 0.10, -1), (-1, 0, 0), fan=4)
CARRY = both((0.335, -0.560, 0.860), (-0.18, -0.95, -0.12), (-0.9, 0.2, 0.35), fan=9, curl=10, tip=26, elbow=(1.0, 0.45, 0.55))
OPEN = both((0.700, -0.330, 0.960), (0.80, -0.60, 0.10), (-0.2, -0.3, 1), fan=16, curl=-4, elbow=(0.9, 0.7, 0.4))
CROSSED = {**one('L', (0.300, -0.520, 0.930), (-0.95, -0.15, 0.18), (0.1, 1, 0.1), fan=5, curl=10, tip=16),
           **one('R', (0.310, -0.555, 0.860), (-0.95, -0.12, 0.10), (0.1, 1, 0.1), fan=5, curl=10, tip=16)}
AKIMBO = both((0.545, -0.200, 0.700), (-0.55, -0.35, -0.72), (-0.6, 0.6, 0.4), fan=8, curl=12, elbow=(1.5, 0.25, 0.85))
THREAT = both((0.930, -0.140, 1.260), (0.72, -0.30, 0.62), (0.0, -1, 0.25), fan=17, curl=-6, spread=52, long=0.17, elbow=(0.9, 0.5, 0.2))

STAND = BODY.stance(hips_p=(0, 0.01, -0.02), chest_r=(1, 0, 0), **BELLY, **feet())
actor = Actor(BODY, STAND)
pose = actor.pose


def clip(name, seconds, *keys):
    return actor.clip(name, seconds, *keys)


def layered(name, seconds, base, *layers):
    out = Clip(name, seconds, loop=True)
    out.key(0, **pose(base))
    for layer in layers:
        out.layer(layer)
    return out


def waddle(seconds, stride, roll, bob, lean=2.0, lift=0.10):
    """Its whole body goes from foot to foot."""
    steps = gait(BODY, seconds, stride, lift=lift, bob=bob, sway=0.045, lean=lean, twist=11, swing=0.0, duty=0.60, width=1.0, tilt=0.0)

    def layer(t, c):
        steps(t, c)
        a = 2 * math.pi * t / seconds
        add(c, 'hips_r', (0, 0, -roll * math.sin(a)))
        add(c, 'chest_r', (0, 0, roll * 0.35 * math.sin(a - 0.4)))
        add(c, 'head_r', (0, 0, roll * 0.55 * math.sin(a - 0.2)))
        add(c, 'tail_r', (0, 12 * math.sin(a - 0.5), 0))
        for side, s in (('L', 1), ('R', -1)):
            up = max(0.0, math.sin(a + (0 if s > 0 else math.pi) + 2.6))
            add(c, f'toes.{side}_r', (22 * up, 0, 0))
    return layer


def beat(seconds, high, low, reach, sweep=0.10, wrist=0.35, spread=50.0, at=1.18, up=(0, 0, 1)):
    """Wings beating: down in the shorter part, folded a little and led by the wrist on the way up."""
    def layer(t, c):
        p = (t / seconds) % 1.0
        down = p < 0.46
        u = p / 0.46 if down else (p - 0.46) / 0.54
        k = 0.5 + 0.5 * math.cos(math.pi * u) if down else 0.5 - 0.5 * math.cos(math.pi * u)
        speed = math.sin(math.pi * u) * (-1 if down else 1)
        fold = 0.0 if down else math.sin(math.pi * u)
        z = at + low + (high - low) * k
        x = reach * (1 - 0.22 * fold) - 0.10 * abs(z - at)
        y = -0.02 - sweep * speed * -0.6
        tilt = (z - at) * 0.9 + (0.55 * wrist if down else -1.25 * wrist) * math.sin(math.pi * u)
        f = (math.cos(tilt), 0.10 + 0.25 * fold, math.sin(tilt))
        n = (math.sin(tilt) * 0.9, 0.12 * speed, -math.cos(tilt))
        bend = (10 if down else -14) * math.sin(math.pi * u)
        for side in 'LR':
            for key, value in one(side, (x, y, z), f, n, fan=15 - 8 * fold, curl=-bend, tip=-bend * 1.4, spread=spread - 14 * fold, long=0.17,
                                  elbow=(0.8, 0.9, 0.5 + 0.6 * fold)).items():
                c[key] = value
    return layer


def heave(seconds, by, lean=0.0, late=0.10):
    """The body rises on the wings' downstroke."""
    def layer(t, c):
        a = 2 * math.pi * (t / seconds - late)
        add(c, 'hips_p', (0, 0, -by * math.cos(a)))
        add(c, 'hips_r', (lean * math.sin(a), 0, 0))
        add(c, 'head_r', (-lean * math.sin(a), 0, 0))
        for side in 'LR':
            add(c, f'foot_{side}_p', (0, 0, -by * math.cos(a - 0.5)))
    return layer


FLYING = {**SIDES, **feet(0.42, 0.72, 0.15, 4, 70, 40, 30), 'hips_p': (0, 0.10, 0.52), 'hips_r': (62, 0, 0), 'chest_r': (6, 0, 0), 'head_r': (-58, 0, 0), 'tail_r': (-24, 0, 0)}
HOVER = {**SIDES, **feet(-0.02, 0.30, 0.17, 6, 28, 30, 20), 'hips_p': (0, 0.05, 0.30), 'hips_r': (12, 0, 0), 'chest_r': (4, 0, 0), 'head_r': (-14, 0, 0), 'tail_r': (24, 0, 0)}
HAUL = {**SIDES, **feet(-0.10, 0.28, 0.17, 4, 10, 52, -46), 'hips_p': (0, 0.05, 0.52), 'hips_r': (28, 0, 0), 'chest_r': (4, 0, 0), 'head_r': (-26, 0, 0), 'tail_r': (10, 0, 0)}


def clips():
    out = []
    out.append(layered('idle', 3.6, {}, breathing(3.6, 0.8), lambda t, c: add(c, 'tail_r', (3 * math.sin(2 * math.pi * t / 3.6), 0, 0))))
    out.append(layered('walk', 0.86, {**SIDES}, waddle(0.86, 0.62, 9, 0.020)))
    out.append(layered('stomp', 0.62, {**both((0.62, 0.02, 0.66), (0.35, 0.15, -0.9), (-0.9, 0, -0.3), fan=12, curl=-4, spread=14)}, waddle(0.62, 0.78, 12, 0.040, 9, 0.15)))
    out.append(layered('carry', 0.86, {**CARRY, 'chest_r': (-5, 0, 0)}))
    out.append(layered('fly', 0.62, FLYING, beat(0.62, 0.52, -0.48, 1.03), heave(0.62, 0.045, 2)))
    out.append(layered('glide', 1.8, {**FLYING, **both((1.045, -0.03, 1.27), (0.98, 0.10, 0.10), (0.1, 0, -1), fan=15, spread=54, long=0.17, elbow=(0.8, 0.9, 0.4))},
                       lambda t, c: (add(c, 'hips_r', (0, 0, 2.5 * math.sin(2 * math.pi * t / 1.8))),
                                     add(c, 'hand_L_p', (0, 0, 0.02 * math.sin(4 * math.pi * t / 1.8))), add(c, 'hand_R_p', (0, 0, 0.02 * math.sin(4 * math.pi * t / 1.8 + 1))))))
    out.append(layered('hover', 0.50, HOVER, beat(0.50, 0.50, -0.42, 0.99, sweep=0.22), heave(0.50, 0.055, 3)))
    out.append(layered('haul', 0.52, HAUL, beat(0.52, 0.56, -0.50, 1.02, sweep=0.16), heave(0.52, 0.075, 4)))
    drowsy = {**BELLY, 'hips_p': (0, 0.02, -0.075), 'waist_r': (5, 0, 0), 'chest_r': (9, 0, 0), 'head_r': (17, 0, 5)}
    out.append(layered('doze', 4.4, drowsy, breathing(4.4, 2.2), lambda t, c: add(c, 'head_r', (5 * math.sin(2 * math.pi * t / 4.4), 0, 2 * math.sin(2 * math.pi * t / 4.4 + 1)))))

    # ---- to customers
    wave = lambda a: one('R', (0.72, -0.20, 1.32), (0.30 + 0.45 * a, -0.25, 0.85), (0.1, -1, 0), fan=15, curl=-4, elbow=(0.9, 0.3, 0.3))
    out.append(clip('greet', 2.4, (0, {}), (0.16, {'hips_p': (0, 0.02, -0.06), 'head_r': (6, 0, 0)}),
                    (0.42, wave(-0.7), {'hips_p': (0, 0, 0.015), 'chest_r': (-6, 0, 4), 'head_r': (-4, 0, 10)}),
                    (0.62, wave(0.6), {'chest_r': (-5, 0, 3), 'head_r': (-4, 0, 12)}), (0.82, wave(-0.7), {'chest_r': (-5, 0, 4), 'head_r': (-4, 0, 9)}),
                    (1.02, wave(0.6), {'chest_r': (-5, 0, 3), 'head_r': (-4, 0, 10)}),
                    (1.40, BELLY, {'hips_p': (0, 0.06, -0.05), 'hips_r': (10, 0, 0), 'waist_r': (12, 0, 0), 'chest_r': (14, 0, 0), 'head_r': (12, 0, 0), 'tail_r': (-24, 0, 0)}),
                    (1.70, BELLY, {'hips_p': (0, 0.06, -0.05), 'hips_r': (10, 0, 0), 'waist_r': (12, 0, 0), 'chest_r': (14, 0, 0), 'head_r': (10, 0, 0), 'tail_r': (-24, 0, 0)}),
                    (2.4, {})))
    out.append(clip('farewell', 1.9, (0, {}), (0.45, BELLY, {'hips_p': (0, 0.07, -0.06), 'hips_r': (13, 0, 0), 'waist_r': (14, 0, 0), 'chest_r': (16, 0, 0), 'head_r': (14, 0, 0), 'tail_r': (-26, 0, 0)}),
                    (0.95, BELLY, {'hips_p': (0, 0.07, -0.06), 'hips_r': (13, 0, 0), 'waist_r': (14, 0, 0), 'chest_r': (16, 0, 0), 'head_r': (12, 0, 0), 'tail_r': (-26, 0, 0)}),
                    (1.40, {'chest_r': (-3, 0, 0), 'head_r': (-3, 0, 0)}), (1.9, {})))
    show = {**one('R', (0.42, -0.60, 0.88), (-0.35, -0.90, 0.05), (-0.2, -0.1, 1), fan=13, curl=-6, elbow=(1.0, 0.4, 0.5)),
            **one('L', (0.44, -0.40, 0.80), (-0.80, -0.35, -0.2), (0.25, 0.95, 0), fan=8, curl=8)}
    out.append(clip('present', 1.7, (0, {}), (0.22, {'hips_p': (0, 0.04, -0.04), 'chest_r': (-3, -6, 0)}),
                    (0.50, show, {'hips_p': (0, -0.04, -0.03), 'chest_r': (9, 8, 0), 'head_r': (4, 0, -8)}),
                    (1.10, show, {'hips_p': (0, -0.04, -0.03), 'chest_r': (9, 8, 0), 'head_r': (3, 0, -9)}), (1.7, {})))
    chin = {**one('R', (0.225, -0.560, 1.120), (-0.22, 0.05, 0.98), (-0.35, 0.93, 0), fan=5, curl=16, tip=22, elbow=(0.9, -0.1, 0.5)),
            **one('L', (0.315, -0.520, 0.860), (-0.93, -0.2, 0.05), (0.15, 0.95, 0.2), fan=6, curl=8, tip=12)}
    out.append(clip('think', 2.8, (0, {}), (0.40, chin, {'chest_r': (-2, 5, 0), 'head_r': (-9, 8, -13)}), (1.0, chin, {'chest_r': (-3, 6, 0), 'head_r': (-11, 10, -17)}),
                    (1.45, chin, {'chest_r': (-2, -3, 0), 'head_r': (-7, -10, 15)}), (2.15, chin, {'chest_r': (-2, -4, 0), 'head_r': (-8, -12, 18)}), (2.8, {})))
    out.append(clip('nod', 1.0, (0, {}), (0.18, {'head_r': (-7, 0, 0)}), (0.38, {'head_r': (17, 0, 0), 'chest_r': (5, 0, 0)}), (0.56, {'head_r': (-3, 0, 0)}),
                    (0.74, {'head_r': (12, 0, 0), 'chest_r': (4, 0, 0)}), (1.0, {})))
    out.append(clip('shake', 1.2, (0, {}), (0.18, {'head_r': (2, 30, 0)}), (0.42, {'head_r': (3, -34, 0), 'chest_r': (0, 5, 0)}), (0.66, {'head_r': (3, 30, 0), 'chest_r': (0, -4, 0)}),
                    (0.88, {'head_r': (2, -18, 0)}), (1.2, {})))
    laugh = Clip('laugh', 2.3)
    for t, *layers in ((0, {}), (0.22, BELLY, {'chest_r': (-13, 0, 0), 'head_r': (-15, 0, 4), 'hips_p': (0, 0.03, -0.01)}),
                       (1.75, BELLY, {'chest_r': (-10, 0, 0), 'head_r': (-9, 0, -4), 'hips_p': (0, 0.03, -0.02)}), (2.3, {})):
        laugh.key(t, **pose(*layers))
    laugh.layer(lambda t, c: [add(c, k, v) for k, v in (('hips_p', (0, 0, 0.026 * shaking(t))), ('chest_r', (5 * shaking(t), 0, 0)), ('head_r', (6 * shaking(t - 0.05), 0, 0)),
                                                        ('hand_L_p', (0, 0, 0.035 * shaking(t - 0.03))), ('hand_R_p', (0, 0, 0.035 * shaking(t - 0.03))),
                                                        ('tail_r', (10 * shaking(t), 0, 0)))])
    out.append(laugh)
    turned = {**CROSSED, 'hips_r': (0, 32, 0), 'waist_r': (0, 14, 0), 'chest_r': (-7, 16, 0), 'head_r': (-15, 26, 0), **{'foot_L_p': (0.15, 0.08, 0.10), 'foot_L_r': (0, 40, 0), 'foot_R_p': (-0.17, -0.07, 0.10), 'foot_R_r': (0, 24, 0)}}
    out.append(clip('offended', 2.6, (0, {}), (0.16, OPEN, {'chest_r': (-9, 0, 0), 'head_r': (-9, 0, 0), 'hips_p': (0, 0.02, 0.0)}), (0.60, turned), (1.75, turned, {'head_r': (-18, 30, 0)}),
                    (2.05, turned, {'head_r': (-8, -20, 0)}), (2.6, {})))
    out.append(clip('shrug', 1.4, (0, {}), (0.32, OPEN, {'clav_L_r': (0, 0, -22), 'clav_R_r': (0, 0, 22), 'head_r': (4, 0, 14), 'hips_p': (0, 0.01, -0.03)}),
                    (0.85, OPEN, {'clav_L_r': (0, 0, -18), 'clav_R_r': (0, 0, 18), 'head_r': (3, 0, 15), 'hips_p': (0, 0.01, -0.03)}), (1.4, {})))
    call = lambda k: {**one('L', (0.62, -0.46, 1.10), (0.10, -0.80 + 0.75 * k, 0.55 + 0.35 * k), (0, 0.6 * k - 0.1, 1 - k), fan=10, curl=10 + 45 * k, tip=10 + 40 * k, elbow=(0.9, 0.5, 0.4)),
                      'chest_r': (6 - 6 * k, 4, 0), 'head_r': (0, 0, -6)}
    out.append(clip('beckon', 1.7, (0, {}), (0.26, call(0)), (0.50, call(1)), (0.74, call(0)), (0.98, call(1)), (1.20, call(0.1)), (1.7, {})))
    door = {**one('R', (0.62, -0.62, 1.12), (0.18, -1, 0.02), (-1, 0, 0), fan=2, curl=0, elbow=(0.9, 0.3, 0.6)), **{k: v for k, v in AKIMBO.items() if 'L_' in k or '.L' in k}}
    out.append(clip('door', 1.9, (0, {}), (0.24, one('R', (0.52, -0.16, 1.30), (0.1, -0.4, 0.9), (-1, 0, 0), fan=4), {'chest_r': (-6, -12, 0), 'head_r': (-4, 8, 0)}),
                    (0.44, door, {'chest_r': (9, 14, 0), 'head_r': (2, -10, 0), 'hips_p': (0, -0.05, -0.04)}), (1.30, door, {'chest_r': (8, 13, 0), 'head_r': (3, -10, 0), 'hips_p': (0, -0.05, -0.04)}),
                    (1.9, {})))
    wag = lambda a: {**one('R', (0.50, -0.50, 1.18), (0.05 + 0.42 * a, -0.55, 0.85), (-0.9, 0.3, 0.1), fan=1, curl=4, elbow=(0.9, 0.3, 0.4)), **{k: v for k, v in AKIMBO.items() if 'L_' in k or '.L' in k}}
    out.append(clip('scold', 2.0, (0, {}), *[(0.26 + 0.17 * i, wag(1 if i % 2 else -1), {'chest_r': (8 + (i % 2) * 3, 4, 0), 'head_r': (4 - 4 * (i % 2), -4, 0), 'hips_p': (0, -0.03, -0.03)}) for i in range(8)],
                    (2.0, {})))
    out.append(clip('coins', 1.9, (0, {}), (0.36, one('R', (0.50, -0.58, 0.84), (-0.45, -0.85, -0.15), (-0.75, 0.3, -0.5), fan=6, curl=6), {'chest_r': (13, 8, 0), 'head_r': (9, -4, 0)}),
                    (0.78, one('R', (0.16, -0.60, 0.84), (-0.75, -0.55, -0.15), (-0.6, 0.6, -0.4), fan=6, curl=14), {'chest_r': (13, -10, 0), 'head_r': (8, 8, 0)}),
                    (1.16, one('R', (0.33, -0.55, 0.72), (-0.55, 0.15, -0.8), (0.1, 1, 0), fan=5, curl=10), {'chest_r': (3, 0, 0), 'head_r': (14, 0, 0)}),
                    (1.40, one('R', (0.33, -0.56, 0.76), (-0.55, 0.15, -0.8), (0.1, 1, 0), fan=5, curl=10), {'chest_r': (0, 0, 0), 'head_r': (4, 0, 8)}), (1.9, {})))
    # it hears something wrong: stretched as high as it goes, thin and still
    tall = {**SIDES, 'hips_p': (0, 0, 0.055), 'waist_r': (-3, 0, 0), 'chest_r': (-4, 0, 0), 'neck_r': (0, 0, 0), 'head_p': (0, 0, 0), 'head_r': (-3, 0, 0), 'tail_r': (-30, 0, 0)}
    out.append(clip('shock', 1.2, (0, {}), (0.09, SIDES, {'hips_p': (0, 0, -0.07)}), (0.22, tall, feet(0, 0.16), {'hips_p': (0, 0.05, 0.13)}), (0.36, tall), (1.0, tall), (1.2, tall)))
    out.append(clip('threat', 1.9, (0, {}), (0.20, SIDES, {'hips_p': (0, 0.03, -0.12), 'chest_r': (12, 0, 0), 'head_r': (10, 0, 0)}),
                    (0.46, THREAT, {'hips_p': (0, -0.02, -0.04), 'chest_r': (7, 0, 0), 'head_r': (-6, 0, 8), 'tail_r': (-34, 0, 0)}),
                    (0.80, THREAT, {'hips_p': (0, -0.05, -0.06), 'chest_r': (10, 0, 0), 'head_r': (-8, 0, -10), 'tail_r': (-34, 0, 0)}),
                    (1.14, THREAT, {'hips_p': (0, -0.02, -0.04), 'chest_r': (7, 0, 0), 'head_r': (-6, 0, 10), 'tail_r': (-34, 0, 0)}),
                    (1.45, THREAT, {'hips_p': (0, -0.05, -0.06), 'chest_r': (10, 0, 0), 'head_r': (-8, 0, -4), 'tail_r': (-34, 0, 0)}), (1.9, {})))
    # ---- goods. What it carries hangs from the bone `held`, which these move from where a thing stands to its breast
    holds = {**CARRY, 'chest_r': (-5, 0, 0)}
    grasp = lambda y, z: both((0.33, y, z), (-0.10, -0.99, -0.06), (-1, 0.05, 0), fan=9, curl=6, tip=18, elbow=(1.0, 0.5, 0.5))
    out.append(clip('take', 1.6, (0, SIDES), (0.42, both((0.42, -0.52, 1.00), (0.0, -1, 0.1), (-1, 0, 0), fan=12, curl=-6), {'chest_r': (4, 0, 0), 'hips_p': (0, -0.02, -0.02), 'head_r': (4, 0, 8)}),
                    (0.68, grasp(-0.62, 0.97), {'chest_r': (13, 0, 0), 'hips_p': (0, -0.07, -0.03), 'head_r': (-4, 0, 6), 'held_p': (0, -0.21, 0.16)}),
                    (0.86, grasp(-0.61, 0.99), {'chest_r': (12, 0, 0), 'hips_p': (0, -0.06, -0.02), 'head_r': (-2, 0, 4), 'held_p': (0, -0.20, 0.19)}),
                    (1.30, holds, {'chest_r': (-7, 0, 0), 'hips_p': (0, 0.03, -0.03), 'head_r': (8, 0, 0)}), (1.6, holds)))
    low = lambda k: {'hips_p': (0, 0.06, -0.15), 'hips_r': (16, 0, 0), 'waist_r': (14, 0, 0), 'chest_r': (20 + k, 0, 0), 'head_r': (-10, 0, 6), 'tail_r': (-30, 0, 0)}
    out.append(clip('take_low', 1.9, (0, SIDES), (0.55, both((0.42, -0.53, 0.98), (0.0, -1, -0.1), (-1, 0, 0), fan=12, curl=-6), low(0)),
                    (0.80, grasp(-0.60, 0.94), low(4), {'held_p': (0, -0.18, 0.05)}), (0.98, grasp(-0.60, 0.95), low(2), {'held_p': (0, -0.18, 0.07)}),
                    (1.55, holds, {'chest_r': (-7, 0, 0), 'hips_p': (0, 0.03, -0.03), 'head_r': (8, 0, 0)}), (1.9, holds)))
    reach = Clip('take_high', 1.8, loop=False)
    # in the air: the feet do the taking up there, the wings have to fly
    for t, *layers in ((0, HOVER), (0.55, HOVER, feet(-0.30, 0.36, 0.13, 2, -8, -34, 30)), (0.80, HOVER, feet(-0.42, 0.38, 0.10, 0, -14, 30, -40)),
                       (1.05, HOVER, feet(-0.40, 0.40, 0.10, 0, -12, 34, -44)), (1.8, HOVER, feet(-0.12, 0.30, 0.10, 0, 0, 34, -44))):
        reach.key(t, **pose(*layers))
    reach.layer(beat(0.45, 0.50, -0.42, 0.99, sweep=0.22)).layer(heave(0.45, 0.04, 3))
    out.append(reach)
    out.append(clip('put', 1.5, (0, holds), (0.40, grasp(-0.60, 1.00), {'chest_r': (4, 0, 0), 'hips_p': (0, -0.03, -0.01), 'head_r': (4, 0, 0), 'held_p': (0, -0.16, 0.24)}),
                    (0.66, grasp(-0.61, 0.95), {'chest_r': (13, 0, 0), 'hips_p': (0, -0.07, -0.03), 'head_r': (4, 0, 0), 'held_p': (0, -0.24, 0.16)}),
                    (0.80, grasp(-0.61, 0.95), {'chest_r': (13, 0, 0), 'hips_p': (0, -0.07, -0.03), 'head_r': (4, 0, 0), 'held_p': (0, -0.24, 0.16)}),
                    (1.04, both((0.44, -0.50, 0.98), (0.1, -0.95, 0.2), (-1, 0, 0.2), fan=14, curl=-8), {'chest_r': (4, 0, 0), 'head_r': (6, 0, 0), 'held_p': (0, -0.24, 0.16)}),
                    (1.5, {'held_p': (0, -0.24, 0.16)})))
    # ---- into the air and out of it
    crouch = {**both((0.62, 0.10, 0.95), (0.55, 0.45, 0.50), (-0.5, -0.2, 0.6), fan=12, spread=30), 'hips_p': (0, 0.03, -0.15), 'hips_r': (18, 0, 0), 'chest_r': (8, 0, 0), 'head_r': (-18, 0, 0)}
    out.append(clip('take_off', 0.95, (0, {}), (0.24, crouch), (0.36, HOVER, both((0.95, -0.05, 1.60), (0.70, 0, 0.72), (0.6, 0, -0.7), fan=16, spread=52, long=0.17)),
                    (0.58, HOVER, both((0.93, -0.15, 0.75), (0.85, -0.1, -0.5), (-0.4, 0, -0.9), fan=16, spread=50, long=0.17), {'hips_p': (0, 0.04, 0.42)}),
                    (0.78, HOVER, both((0.95, -0.05, 1.55), (0.75, 0, 0.66), (0.6, 0, -0.7), fan=14, spread=48, long=0.17), {'hips_p': (0, 0.05, 0.36)}), (0.95, HOVER, both((0.99, -0.02, 1.62), (0.75, 0.1, 0.66), (0.6, 0, -0.7), fan=14, spread=48, long=0.17))))
    out.append(clip('land', 1.0, (0, HOVER, both((0.99, -0.02, 1.62), (0.75, 0.1, 0.66), (0.6, 0, -0.7), fan=14, spread=48, long=0.17)),
                    (0.22, HOVER, both((0.95, -0.12, 0.85), (0.88, -0.1, -0.4), (-0.3, 0, -0.9), fan=16, spread=50, long=0.17), feet(-0.10, 0.20, 0.18, 8, -10, -20, 20), {'hips_p': (0, 0.05, 0.16)}),
                    (0.40, both((0.88, -0.02, 1.35), (0.78, 0.1, 0.55), (0.5, 0, -0.8), fan=14, spread=44, long=0.17), {'hips_p': (0, 0.04, -0.15), 'hips_r': (12, 0, 0), 'chest_r': (9, 0, 0), 'head_r': (-10, 0, 0)}),
                    (0.66, SIDES, {'hips_p': (0, 0.0, 0.01), 'chest_r': (-3, 0, 0)}), (1.0, {})))
    out.append(clip('grab', 0.7, (0, FLYING, both((1.0, -0.02, 1.45), (0.9, 0.1, 0.4), (0.4, 0, -0.9), fan=15, spread=52, long=0.17)),
                    (0.22, HAUL, feet(-0.52, 0.42, 0.20, 0, -34, -44, 40), both((0.92, 0.06, 1.62), (0.7, 0.3, 0.7), (0.5, -0.4, -0.6), fan=18, spread=54, long=0.17), {'hips_r': (-6, 0, 0), 'hips_p': (0, 0.10, 0.56)}),
                    (0.40, HAUL, feet(-0.30, 0.30, 0.17, 2, 0, 52, -46), both((0.95, -0.20, 0.80), (0.85, -0.2, -0.45), (-0.3, 0.1, -0.9), fan=16, spread=50, long=0.17)), (0.7, HAUL, both((0.98, -0.02, 1.66), (0.72, 0.1, 0.68), (0.6, 0, -0.7), fan=14, spread=48, long=0.17))))
    out.append(clip('drop', 0.8, (0, HAUL, both((0.98, -0.02, 1.66), (0.72, 0.1, 0.68), (0.6, 0, -0.7), fan=14, spread=48, long=0.17)),
                    (0.18, HAUL, feet(-0.16, 0.26, 0.24, 14, -6, -46, 40), both((0.94, -0.18, 0.80), (0.86, -0.2, -0.45), (-0.3, 0.1, -0.9), fan=16, spread=50, long=0.17), {'hips_p': (0, 0.05, 0.60)}),
                    (0.8, HOVER, both((0.99, -0.02, 1.62), (0.75, 0.1, 0.66), (0.6, 0, -0.7), fan=14, spread=48, long=0.17))))
    # ---- alone
    dig = lambda k: {**one('L', (0.66, -0.40, 1.16), (0.45, -0.60, 0.70), (-0.5, -0.4, 0.6), fan=16, curl=-6, spread=26, elbow=(1.2, 0.4, 0.6)), 'chest_r': (4, 22, 0), 'head_r': (24 + 7 * k, 42, 14 + 6 * k)}
    out.append(clip('preen', 3.0, (0, {}), (0.45, dig(0)), *[(0.62 + 0.14 * i, dig(i % 2)) for i in range(9)], (2.05, dig(0)),
                    (2.35, SIDES, {'head_r': (-4, 0, 0), 'hips_p': (0, 0, 0.0)}), (3.0, {})))
    note = lambda a: {**one('L', (0.300, -0.585, 0.965), (-0.55, -0.55, 0.30), (-0.2, 0.55, 0.8), fan=9, curl=2, elbow=(1.0, 0.3, 0.5)),
                      **one('R', (0.215 + 0.05 * a, -0.590, 1.080), (-0.45, -0.60, -0.62), (-0.7, 0.3, 0.2), fan=3, curl=18, tip=20, elbow=(1.0, 0.2, 0.7)),
                      'chest_r': (4, 0, 0), 'head_r': (17, -4 * a, -6)}
    out.append(clip('note', 2.8, (0, {}), *[(0.42 + 0.17 * i, note((-1, 0.4, -0.4, 1)[i % 4])) for i in range(11)], (2.8, {})))
    out.append(clip('wake', 1.0, (0, drowsy), (0.12, drowsy, {'hips_p': (0, 0, -0.09)}), (0.30, SIDES, {'hips_p': (0, 0.02, 0.05), 'chest_r': (-9, 0, 0), 'head_r': (-9, 0, 0)}), (0.55, SIDES, {'head_r': (0, 28, 0)}),
                    (0.78, SIDES, {'head_r': (0, -24, 0)}), (1.0, {})))
    out.append(clip('ruffle', 1.3, (0, {}), *[(0.14 + 0.085 * i, both((0.60, -0.10, 0.74), (0.25, -0.1, -1), (-1, 0, 0), fan=12, spread=16),
                                               {'hips_r': (0, 0, 5 * (-1) ** i), 'chest_r': (0, 9 * (-1) ** i, 0), 'head_r': (3, -13 * (-1) ** i, 0), 'tail_r': (0, 22 * (-1) ** i, 0)}) for i in range(10)], (1.3, {})))
    return out


def shaking(t):
    """Eight chuckles, each a little slower and weaker than the one before."""
    if t < 0.15 or t > 1.95:
        return 0.0
    u = (t - 0.15) / 1.8
    return math.sin(2 * math.pi * (6.2 * u - 1.0 * u * u)) * (1 - 0.65 * u) * ease(u / 0.06)


SWINGS = (Swing('apron1', 130, 11, 0.6, 16), Swing('apron2', 80, 8, 0.8, 26), Swing('tuft.L', 190, 9, 0, 22), Swing('tuft.R', 190, 9, 0, 22),
          Swing('bow', 150, 9, 0, 25))
