"""What the units do. Each figure's clips are made a man's height, as it is modelled, and shrunk with it (units.py).

The game counts on their names, on how long they are and on when a blow lands or a shot goes off: rules/UnitType.java. A walk
covers the ground its unit covers in the game, or its feet would slide."""
import importlib
import math

from mathutils import Quaternion, Vector

from actor import Actor
from body import Crew
from gaits import add, breathing, ease, gait
from kit import Clip, Swing, euler, hermite

FRONT = Vector((0, -1, 0))


class Figure:
    """k: blocks for each of its own; walks: seconds of a round of its walk; speed: blocks a second, as the rules have it."""

    def __init__(self, name, k, walks, speed, faces, res, clips, swings=()):
        self.name, self.k, self.walks, self.speed = name, k, walks, speed
        self.faces, self.res, self.make, self.swings = faces, res, clips, swings
        self.module = importlib.import_module(name)
        self.body = self.module.BODY
        self.stride = speed * walks / k

    def clips(self):
        return self.make(self)


# ---- layers

def curve(*points):
    """(time, value) pairs, smoothly."""
    times, values = [p[0] for p in points], [(p[1],) for p in points]
    return lambda t: float(hermite(times, values, t)[0])


def moves(control, function):
    """function(t) is added to a control."""
    return lambda t, c: add(c, control, function(t))


def of(prefix, layer):
    """A layer for one of a crew."""
    def run(t, c):
        own = {k[len(prefix):]: v for k, v in c.items() if k.startswith(prefix)}
        layer(t, own)
        c.update({prefix + k: v for k, v in own.items()})
    return run


def chest_of(body, c):
    """How the chest is turned and where it is, in the body's own space."""
    at = body.at
    turn = c['root_r'] if 'root_r' in c else Quaternion()
    spot = Vector(c.get('root_p', Vector()))
    before = 'root'
    for bone in ('hips', 'waist', 'chest'):
        spot = spot + turn @ (at[bone] - at[before] + (c['hips_p'] if bone == 'hips' else Vector()))
        turn = turn @ c[bone + '_r']
        before = bone
    return turn, spot


def grips(body, side, place, turn=None):
    """A fist stays at a place of the body's own space, however the body bends: function(t) or a place."""
    def layer(t, c):
        p = Vector(place(t) if callable(place) else place)
        q, spot = chest_of(body, c)
        c[f'hand_{side}_p'] = q.inverted() @ (p - spot) + body.at['chest']
        if turn is not None:
            c[f'hand_{side}_r'] = q.inverted() @ euler(*(turn(t) if callable(turn) else turn))
    return layer


def on(fist, turn, ahead, up=0.0):
    """A place on what the right fist holds: so far ahead along it."""
    return Vector(fist) + euler(*turn) @ Vector((0, -ahead, up))


def loop(name, seconds, pose, *layers):
    clip = Clip(name, seconds, loop=True)
    clip.key(0, **pose)
    for layer in layers:
        clip.layer(layer)
    return clip


def feet(body, wide=1.0, ahead=0.0, out=8, down=0.0):
    """Both feet, the right one ahead and the left one behind by as much."""
    m = body.m
    return {'foot_L_p': (m['hip_x'] * wide, ahead, m['ankle']), 'foot_R_p': (-m['hip_x'] * wide, -ahead, m['ankle']), 'foot_L_r': (0, out, 0), 'foot_R_r': (0, -out, 0),
            'hips_p': (0, 0, -down)}


def falls(name, body, stand, limp, way=1, thick=0.15, side=0.0, bounce=9.0):
    """Down on its back like a skittle, once up again a little, and still. limp: the pose it lies in."""
    clip = Clip(name, 1.0)
    clip.key(0, **stand)
    clip.key(0.14, **{**stand, 'chest_r': (-10 * way, 0, 0), 'head_r': (-14 * way, 0, 0)})
    clip.key(0.55, **{**stand, **limp})
    down = curve((0, 0), (0.10, 0.04), (0.50, 1.0), (0.64, 1.0 - bounce / 88), (0.78, 1.0), (1.0, 1.0))
    high = curve((0, 0), (0.50, thick), (0.64, thick + 0.05), (0.78, thick), (1.0, thick))

    def layer(t, c):
        a = down(t)
        c['root_r'] = euler(-88 * a * way, side * a, 0)
        c['root_p'] = Vector((0, 0.10 * a * way, high(t)))
        # its feet go with it, not staying where they stood
    clip.layer(layer)
    return clip


def cheers(body, stand, up, high=0.16, wave=0.10):
    """Jumps for joy, twice, what it has in its hands over its head."""
    def layer(t, c):
        a = 2 * math.pi * t / 0.6
        jump = max(0.0, math.sin(a - 0.6))
        squat = max(0.0, -math.sin(a - 0.6))
        c['root_p'] = Vector((0, 0, high * jump))
        add(c, 'hips_p', (0, 0, -0.08 * squat))
        for side, s in (('L', 1), ('R', -1)):
            c[f'foot_{side}_r'] = euler(38 * jump, s * 12)
            add(c, f'hand_{side}_p', (s * 0.03 * math.sin(a), 0, wave * math.sin(a - 0.9)))
        add(c, 'chest_r', (-4 - 5 * jump, 7 * math.sin(math.pi * t / 0.6), 0))
        add(c, 'head_r', (-8, 0, 6 * math.sin(math.pi * t / 0.6)))
    return loop('cheer', 1.2, {**stand, **up}, layer)


TAIL = tuple(Swing(f'tail{i}', stiff, damp, limit=40) for i, stiff, damp in ((1, 160, 14), (2, 120, 11), (3, 90, 9)))
EARS = (Swing('ear.L', 420, 18, limit=24), Swing('ear.R', 420, 18, limit=24))


def wags(seconds, k=1.0, times=1):
    def layer(t, c):
        a = 2 * math.pi * times * t / seconds
        for i, bone in enumerate(('tail1', 'tail2', 'tail3')):
            add(c, bone + '_r', (0, k * (9 + 5 * i) * math.sin(a - 0.9 * i), 0))
    return layer


def twitches(t, c):
    """An ear, now and then, in two seconds."""
    for bone, at in (('ear.L', 0.55), ('ear.R', 1.35), ('ear.R', 1.50)):
        k = max(0.0, 1 - abs(t - at) / 0.07)
        add(c, bone + '_r', (0, 0, (14 if bone.endswith('L') else -14) * k))


def sniffs(t, c):
    add(c, 'head_r', (2.0 * math.sin(2 * math.pi * 3 * t / 2.0) * max(0.0, math.sin(math.pi * t / 2.0)), 5 * math.sin(math.pi * t), 0))


# ---- the toys

def soldier(f):
    b = f.body
    stand = b.stance(hand_R_p=(-0.310, -0.150, 0.830), hand_R_r=(-98, 0, 4), hand_L_p=(0.290, -0.010, 0.625), elbow_R_p=(-0.60, 0.5, 0.75), **feet(b, 1.0, 0.0, 14))
    do = Actor(b, stand)
    up = {'hand_R_p': (-0.400, 0.060, 1.330), 'hand_R_r': (-128, -24, 0), 'elbow_R_p': (-0.9, 0.5, 1.0)}
    step = dict(foot_R_p=(-0.13, -0.26, 0.09), foot_L_p=(0.13, 0.20, 0.10), foot_L_r=(14, 22, 0))
    strike = do.clip('strike', 0.9, (0, {}), (0.26, up, dict(chest_r=(-6, -34, 0), hips_r=(0, -12, 0), head_r=(4, 26, 0), hand_L_p=(0.26, -0.30, 0.90), hips_p=(0, 0.05, -0.02), foot_R_p=(-0.13, -0.10, 0.17))),
                     (0.40, dict(hand_R_p=(0.02, -0.470, 0.980), hand_R_r=(8, 24, 40), elbow_R_p=(-0.8, 0.1, 0.7), chest_r=(16, 26, 0), hips_r=(6, 10, 0), head_r=(-10, -20, 0), hand_L_p=(0.36, 0.14, 0.74), hips_p=(0, -0.12, -0.07)), step),
                     (0.52, dict(hand_R_p=(0.14, -0.400, 0.760), hand_R_r=(34, 44, 50), elbow_R_p=(-0.8, 0.1, 0.7), chest_r=(20, 34, 0), hips_r=(6, 12, 0), head_r=(-12, -26, 0), hand_L_p=(0.36, 0.16, 0.74), hips_p=(0, -0.12, -0.08)), step), (0.9, {}))
    march = gait(b, f.walks, f.stride, lift=0.15, bob=0.030, sway=0.012, lean=5, twist=7, duty=0.48, tilt=2)
    arm = moves('hand_L_p', lambda t: (0, 0.20 * math.cos(2 * math.pi * t / f.walks), 0.06 * abs(math.cos(2 * math.pi * t / f.walks))))
    return [loop('idle', 2.0, do.pose(), breathing(2.0, 1.2), moves('head_r', lambda t: (0, 7 * math.sin(math.pi * t), 0))), loop('walk', f.walks, do.pose(), march, arm), strike,
            falls('die', b, do.pose(), dict(hand_R_p=(-0.52, -0.10, 1.10), hand_R_r=(-60, -60, 0), hand_L_p=(0.44, -0.20, 1.02), foot_L_r=(30, 20, 0), foot_R_r=(30, -20, 0)), thick=0.17),
            cheers(b, do.pose(), dict(hand_R_p=(-0.42, -0.10, 1.460), hand_R_r=(-86, 0, 16), elbow_R_p=(-0.9, 0.2, 1.0), hand_L_p=(0.40, -0.12, 1.40), hand_L_r=(-90, 0, 0), elbow_L_p=(0.9, 0.2, 1.0)))]


def musketeer(f):
    b = f.body
    carried = (-58, 40, 0)
    fist = Vector((-0.190, -0.190, 0.760))
    stand = b.stance(hand_R_p=fist, hand_R_r=carried, hand_L_p=on(fist, carried, 0.36) + Vector((0.03, -0.03, -0.02)), hand_L_r=(-40, -50, 0), elbow_R_p=(-0.8, 0.5, 0.7), elbow_L_p=(0.8, 0.2, 0.6), **feet(b, 1.0, 0.0, 14))
    do = Actor(b, stand)
    aimed = (0, 0, 0)
    held = Vector((-0.140, -0.150, 1.110))
    aims = dict(hand_R_p=held, hand_R_r=(0, 30, 0), hand_L_p=on(held, (0, 30, 0), 0.38, -0.02), hand_L_r=(-20, -10, 0), elbow_R_p=(-1.0, 0.1, 1.0), elbow_L_p=(0.6, -0.2, 0.3),
                chest_r=(2, -28, 0), head_r=(6, 25, -14), hips_r=(0, -2, 0), foot_L_p=(0.13, -0.17, 0.09), foot_R_p=(-0.15, 0.17, 0.09), foot_R_r=(0, -40, 0), hips_p=(0, 0, -0.03))
    kick = Vector((0.03, 0.10, 0.05))
    kicked = {**aims, 'hand_R_p': held + kick, 'hand_R_r': (-22, 30, 0), 'hand_L_p': on(held + kick, (-22, 30, 0), 0.38, -0.02), 'chest_r': (-13, -34, 0), 'hips_p': (0, 0.05, -0.03), 'head_r': (0, 28, -10)}
    strike = do.clip('strike', 1.2, (0, {}), (0.24, aims), (0.345, aims), (0.40, kicked), (0.70, aims), (0.82, aims), (1.2, {}))
    march = gait(b, f.walks, f.stride, lift=0.14, bob=0.028, sway=0.012, lean=6, twist=5, duty=0.48, tilt=2)
    high = Vector((-0.10, -0.12, 1.50))
    return [loop('idle', 2.0, do.pose(), breathing(2.0, 1.2), moves('head_r', lambda t: (0, -8 * math.sin(math.pi * t), 0))), loop('walk', f.walks, do.pose(), march), strike,
            falls('die', b, do.pose(), dict(hand_R_p=(-0.50, -0.05, 0.90), hand_R_r=(-20, -70, 0), hand_L_p=(0.46, -0.10, 1.10), foot_L_r=(30, 20, 0), foot_R_r=(30, -20, 0)), thick=0.16, side=8),
            cheers(b, do.pose(), dict(hand_R_p=high + Vector((-0.10, 0, 0)), hand_R_r=(0, 78, 0), hand_L_p=on(high + Vector((-0.10, 0, 0)), (0, 78, 0), 0.34), hand_L_r=(-90, 0, 0), elbow_R_p=(-0.9, 0.2, 1.0), elbow_L_p=(0.9, 0.2, 1.0)))]


def winds(seconds, times):
    """The key in his back goes round; half a round looks like none."""
    return moves('key_r', lambda t: (0, 0, 180.0 * times * t / seconds))


def rattles(seconds, times, k=1.0):
    return moves('antenna_r', lambda t: (7 * k * math.sin(2 * math.pi * times * t / seconds), 9 * k * math.sin(2 * math.pi * times * t / seconds + 1.0), 0))


def robot(f):
    b = f.body
    stand = b.stance(hand_R_p=(-0.420, -0.200, 0.640), hand_R_r=(-20, 6, 0), hand_L_p=(0.420, -0.140, 0.600), hand_L_r=(-20, 0, 0), elbow_R_p=(-0.8, 0.5, 0.6), elbow_L_p=(0.8, 0.5, 0.6), **feet(b, 1.0, 0.0, 6))
    do = Actor(b, stand)

    def chops(name, seconds, hit, loops=False):
        up = dict(hand_R_p=(-0.420, -0.060, 1.250), hand_R_r=(-112, 0, 0), elbow_R_p=(-0.9, 0.4, 0.9), chest_r=(-12, -14, 0), head_r=(6, 10, 0), hips_p=(0, 0.02, 0.0))
        down = dict(hand_R_p=(-0.260, -0.400, 0.700), hand_R_r=(20, 8, 0), elbow_R_p=(-0.8, 0.3, 0.7), chest_r=(20, 12, 0), head_r=(-6, -8, 0), hips_p=(0, -0.04, -0.05))
        after = {**down, 'hand_R_p': (-0.260, -0.390, 0.730), 'hand_R_r': (8, 8, 0), 'chest_r': (16, 10, 0)}
        keys = [(0, up), (0.10 * seconds, up), (hit, down), (hit + 0.07, after), (seconds, up)] if loops else [(0, {}), (0.6 * hit, up), (hit, down), (hit + 0.07, after), (seconds, {})]
        clip = do.clip(name, seconds, *keys)
        clip.loop = loops
        return clip.layer(winds(seconds, 2)).layer(rattles(seconds, 2, 1.3))

    arms = dict(hand_L_p=(0.215, -0.420, 0.730), hand_R_p=(-0.215, -0.420, 0.730), hand_L_r=(-6, -8, -80), hand_R_r=(60, 8, 80), elbow_L_p=(0.9, 0.3, 0.5), elbow_R_p=(-0.9, 0.3, 0.5), chest_r=(-7, 0, 0), item_R_r=(0, -70, 0))

    def waddle(k=1.0):
        a = lambda t: 2 * math.pi * t / f.walks
        return (gait(b, f.walks, f.stride, lift=0.11, bob=0.030, sway=0.030 * k, lean=5, twist=6, duty=0.48, tilt=7 * k), moves('root_r', lambda t: (0, 0, -4 * k * math.sin(a(t)))), winds(f.walks, 1), rattles(f.walks, 2, 1.6))
    swing = moves('hand_L_p', lambda t: (0, 0.16 * math.cos(2 * math.pi * t / f.walks), 0.03))
    swing2 = moves('hand_R_p', lambda t: (0, -0.10 * math.cos(2 * math.pi * t / f.walks), 0.02))
    tick = moves('head_r', lambda t: (0, 16 * curve((0, 0), (0.35, 0), (0.47, 1), (0.95, 1), (1.07, -1), (1.55, -1), (1.67, 0), (2.0, 0))(t), 0))
    low = dict(hips_p=(0, 0.06, -0.10), hips_r=(20, 0, 0), waist_r=(10, 0, 0), chest_r=(14, 0, 0), head_r=(-16, 0, 0), item_R_r=(0, 80, 0))

    def scoops(t, c):
        a = 2 * math.pi * t
        for side, s, late in (('L', 1, 0.0), ('R', -1, math.pi)):
            k = math.sin(a - late)
            c[f'hand_{side}_p'] = Vector((s * (0.25 + 0.06 * math.cos(a - late)), -0.36 - 0.05 * k, 0.60 + 0.13 * k))
            c[f'hand_{side}_r'] = euler(40, -s * 14, 0)
        add(c, 'chest_r', (4 * math.cos(2 * a), 9 * math.sin(a), 0))
    return [loop('idle', 2.0, do.pose(), breathing(2.0, 0.6), tick, winds(2.0, 1), rattles(2.0, 2, 0.5)), loop('walk', f.walks, do.pose(), *waddle(), swing, swing2), chops('strike', 0.8, 0.35),
            falls('die', b, do.pose(), dict(hand_R_p=(-0.56, -0.16, 0.90), hand_L_p=(0.56, -0.16, 0.90), head_r=(-10, 24, 0)), thick=0.30, bounce=12).layer(rattles(1.0, 6, 2)),
            cheers(b, do.pose(), dict(hand_R_p=(-0.46, -0.14, 1.330), hand_R_r=(-90, 0, 0), hand_L_p=(0.46, -0.14, 1.330), hand_L_r=(-90, 0, 0), elbow_R_p=(-1, 0.1, 1.0), elbow_L_p=(1, 0.1, 1.0)), high=0.12).layer(winds(1.2, 4)).layer(rattles(1.2, 4, 2)),
            loop('hold', 2.0, do.pose(arms), breathing(2.0, 0.6), winds(2.0, 1), rattles(2.0, 2, 0.5)), loop('haul', f.walks, do.pose(arms), *waddle(1.3)),
            loop('gather', 1.0, do.pose(low), scoops, winds(1.0, 1), rattles(1.0, 2)), chops('build', 0.8, 0.40, True)]


def jaws(*keys):
    """The jaw goes down and the lever in his back goes out with it: (time, how wide)."""
    wide = curve(*keys)

    def layer(t, c):
        add(c, 'jaw_r', (24 * wide(t), 0, 0))
        add(c, 'lever_r', (30 * wide(t), 0, 0))
    return layer


def nutcracker(f):
    b = f.body
    stand = b.stance(hand_R_p=(-0.400, -0.180, 0.830), hand_R_r=(-104, 0, 10), elbow_R_p=(-0.9, 0.4, 0.7), hand_L_p=(0.300, -0.060, 0.790), hand_L_r=(0, -70, 0), elbow_L_p=(1.0, 0.3, 0.9), **feet(b, 1.15, 0.0, 16))
    do = Actor(b, stand)
    turn = (-150, 6, 0)
    top = Vector((-0.080, -0.040, 1.430))
    up = dict(hand_R_p=top, hand_R_r=turn, hand_L_p=on(top, turn, -0.10), hand_L_r=turn, elbow_R_p=(-1.0, 0.2, 1.1), elbow_L_p=(1.0, 0.2, 1.1), chest_r=(-16, -8, 0), waist_r=(-6, 0, 0), head_r=(10, 6, 0), hips_p=(0, 0.08, -0.02), foot_R_p=(-0.15, -0.12, 0.22), foot_R_r=(-14, -8, 0))
    low, down = Vector((-0.04, -0.500, 0.900)), (16, 4, 0)
    hit = dict(hand_R_p=low, hand_R_r=down, hand_L_p=on(low, down, -0.10), hand_L_r=down, elbow_R_p=(-1.0, 0.1, 0.8), elbow_L_p=(1.0, 0.1, 0.8), chest_r=(24, 4, 0), waist_r=(10, 0, 0), head_r=(-20, 0, 0), hips_p=(0, -0.18, -0.12), foot_R_p=(-0.15, -0.34, 0.10), foot_L_p=(0.15, 0.24, 0.12), foot_L_r=(16, 20, 0))
    stays = {**hit, 'hand_R_p': low + Vector((0, 0.03, -0.08)), 'hand_R_r': (24, 4, 0), 'hand_L_p': on(low + Vector((0, 0.03, -0.08)), (24, 4, 0), -0.10)}
    strike = do.clip('strike', 1.1, (0, {}), (0.30, up), (0.38, up), (0.50, hit), (0.60, stays), (0.72, stays), (1.1, {})).layer(jaws((0, 0), (0.32, 1.0), (0.46, 1.0), (0.52, 0.0), (1.1, 0)))
    march = gait(b, f.walks, f.stride, lift=0.15, bob=0.040, sway=0.020, lean=5, twist=8, duty=0.50, tilt=3)
    clack = jaws((0, 0), (1.05, 0), (1.17, 0.8), (1.25, 0), (1.38, 0.8), (1.46, 0), (2.0, 0))
    laugh = jaws(*[(0.15 * i, i % 2) for i in range(9)])
    high = Vector((-0.44, -0.10, 1.520))
    return [loop('idle', 2.0, do.pose(), breathing(2.0, 1.4), moves('head_r', lambda t: (0, 9 * math.sin(math.pi * t), 0)), clack), loop('walk', f.walks, do.pose(), march), strike,
            falls('die', b, do.pose(), dict(hand_R_p=(-0.58, -0.12, 1.02), hand_R_r=(-60, -60, 0), hand_L_p=(0.52, -0.20, 1.00), foot_L_r=(30, 20, 0), foot_R_r=(30, -20, 0)), thick=0.24, bounce=7).layer(jaws((0, 0), (0.45, 0), (0.55, 1), (0.66, 0.4), (0.78, 1), (1, 1))),
            cheers(b, do.pose(), dict(hand_R_p=high, hand_R_r=(-88, 0, 14), hand_L_p=(0.50, -0.14, 1.36), hand_L_r=(-90, 0, 0), elbow_R_p=(-1, 0.1, 1.1), elbow_L_p=(1, 0.1, 1.0)), high=0.13).layer(laugh)]


def cannon(f):
    b = f.body
    g = b.bodies['g_'][0]
    m = f.module
    spoke = 45.0
    held = dict(hand_R_p=(-0.330, -0.160, 0.790), hand_R_r=(-86, 0, 10), elbow_R_p=(-0.8, 0.5, 0.7), hand_L_p=(0.300, -0.080, 0.780), hand_L_r=(0, -70, 0), elbow_L_p=(0.9, 0.3, 0.8), **feet(g, 1.1, 0.0, 14))
    stand = b.stance(**{'g_' + k: v for k, v in held.items()})
    do = Actor(b, stand)
    # ---- on its way: he has the ring at the trail's end and lifts it
    lift = 13.0
    axle, ring = m.AXLE, Vector((0, 0.94, 0.33))
    tail = axle + euler(lift) @ (ring - axle)
    shoves = {**held, 'hips_r': (18, 0, 0), 'waist_r': (12, 0, 0), 'chest_r': (14, 0, 0), 'head_r': (-30, 0, 0)}
    step = gait(g, f.walks, f.stride, lift=0.12, bob=0.025, sway=0.02, lean=6, twist=5, duty=0.50, tilt=2)

    def rolls(t, c):
        a = 3 * spoke * t / f.walks
        c['carriage_r'] = euler(lift + 1.2 * math.sin(4 * math.pi * t / f.walks))
        c['barrel_r'] = euler(-lift)
        c['wheel.L_r'] = c['wheel.R_r'] = euler(a - lift)
    walk = loop('walk', f.walks, {**do.pose(), **{'g_' + k: v for k, v in shoves.items()}}, rolls, of('g_', step), moves('g_hips_p', lambda t: (0, -0.02, -0.06)),
                of('g_', grips(g, 'L', tail - m.STANDS + Vector((0.09, 0.02, 0.03)), (-20, -60, 0))), of('g_', grips(g, 'R', (-0.30, -0.10, 0.92), (-70, 0, 14))))
    # ---- fire at .15: the gun jumps back, he has his hands on his ears
    touch = {**held, 'hand_R_p': (-0.200, -0.470, 1.060), 'hand_R_r': (2, 6, 0), 'chest_r': (12, 14, 0), 'head_r': (0, -10, 0), 'hand_L_p': (0.235, -0.060, 1.440), 'hand_L_r': (-120, -30, 0), 'elbow_L_p': (1.0, 0.0, 1.2), 'foot_R_p': (-0.12, -0.10, 0.09), 'hips_p': (0, -0.05, -0.01)}
    ears = {**held, 'hand_R_p': (-0.250, -0.080, 1.440), 'hand_R_r': (-120, 60, 0), 'elbow_R_p': (-1.0, 0.0, 1.2), 'hand_L_p': (0.235, -0.060, 1.440), 'hand_L_r': (-120, -30, 0), 'elbow_L_p': (1.0, 0.0, 1.2), 'chest_r': (-10, 0, 0), 'head_r': (14, 0, 0), 'hips_p': (0, 0.05, -0.08)}
    p = lambda pose: {'g_' + k: v for k, v in pose.items()}
    strike = do.clip('strike', 1.0, (0, {}), (0.12, p(touch)), (0.16, p(touch)), (0.26, p(ears)), (0.55, p(ears)), (1.0, {}))
    back = curve((0, 0), (0.15, 0), (0.24, 0.20), (0.34, 0.20), (0.92, 0), (1.0, 0))
    jump = curve((0, 0), (0.15, 0), (0.21, 1), (0.34, -0.25), (0.46, 0), (1.0, 0))

    def recoils(t, c):
        y = back(t)
        add(c, 'carriage_p', (0, y, 0.050 * max(0.0, jump(t))))
        add(c, 'carriage_r', (-6 * jump(t), 0, 0))
        add(c, 'barrel_r', (-9 * jump(t), 0, 0))
        for w in ('wheel.L_r', 'wheel.R_r'):
            add(c, w, (-math.degrees(y / m.WHEEL), 0, 0))
        add(c, 'g_root_p', (0, 0.10 * max(0.0, jump(t)), 0.07 * max(0.0, jump(t))))
    strike.layer(recoils)
    # ---- broken: a wheel off, the barrel on the floor, the man on his back
    die = Clip('die', 1.0)
    die.key(0, **do.pose())
    limp = p(dict(hand_R_p=(-0.50, -0.10, 1.05), hand_R_r=(-60, -60, 0), hand_L_p=(0.44, -0.20, 1.02), foot_L_r=(30, 20, 0), foot_R_r=(30, -20, 0)))
    die.key(0.5, **do.pose(limp))
    k = curve((0, 0), (0.36, 1), (0.48, 0.90), (0.60, 1), (1.0, 1))

    def breaks(t, c):
        a = k(t)
        c['carriage_r'] = euler(-4 * a, 6 * a, -24 * a)
        c['carriage_p'] = Vector((-0.10 * a, 0, -0.20 * a))
        c['barrel_r'] = euler(24 * a)
        # the wheel comes off, stands a moment, and lies down beside it
        lies = curve((0, 0), (0.12, 0.05), (0.55, 1), (0.66, 0.90), (0.78, 1), (1.0, 1))(t)
        turn = euler(0, 0, 84 * lies) @ euler(70 * ease(t / 0.7))
        place = Vector((-m.REACH - 0.42 * ease(t / 0.55), -0.10 - 0.20 * ease(t / 0.7), 0.06 + (m.WHEEL - 0.06) * math.cos(math.radians(84 * lies))))
        c['wheel.R_r'] = c['carriage_r'].inverted() @ turn
        c['wheel.R_p'] = c['carriage_r'].inverted() @ (place - axle - c['carriage_p']) - Vector((-m.REACH, 0, 0))
        fall = curve((0, 0), (0.08, 0), (0.54, 1.0), (0.66, 0.90), (0.80, 1.0), (1.0, 1.0))(t)
        c['g_root_r'] = euler(-88 * fall, 10 * fall)
        c['g_root_p'] = Vector((0.05 * fall, 0.15 * fall, 0.17 * fall))
    die.layer(breaks)
    look = of('g_', moves('head_r', lambda t: (0, 10 * math.sin(math.pi * t), 0)))
    hop = cheers(g, {**g.stance(), **{k: v for k, v in held.items()}}, dict(hand_R_p=(-0.42, -0.10, 1.440), hand_R_r=(-86, 0, 10), elbow_R_p=(-0.9, 0.2, 1.0), hand_L_p=(0.40, -0.12, 1.40), hand_L_r=(-90, 0, 0), elbow_L_p=(0.9, 0.2, 1.0)))
    joy = loop('cheer', 1.2, do.pose(), lambda t, c: c.update({'g_' + a: v for a, v in hop.at(t, g.stance()).items()}))
    return [loop('idle', 2.0, do.pose(), of('g_', breathing(2.0, 1.2)), look), walk, strike, die, joy]


# ---- the mice

def scurry(f, k=1.0, **more):
    b = f.body
    given = dict(lift=0.11, bob=0.045 * k, sway=0.016, lean=14, twist=9, duty=0.42, tilt=4)
    given.update(more)
    a = lambda t: 2 * math.pi * t / f.walks
    return (gait(b, f.walks, f.stride, **given), wags(f.walks, 0.9), moves('hips_p', lambda t: (0, 0, 0.030 * k)), moves('head_r', lambda t: (3 * math.sin(2 * a(t)), 0, 0)))


def mouse_falls(b, stand, thick=0.24, **limp):
    pose = dict(hand_R_p=(-0.36, -0.24, 0.90), hand_R_r=(-40, -60, 0), hand_L_p=(0.36, -0.24, 0.90), foot_L_p=(0.17, -0.26, 0.20), foot_R_p=(-0.17, -0.20, 0.24), foot_L_r=(40, 20, 0), foot_R_r=(50, -20, 0), head_r=(-22, 0, 0),
                tail1_r=(50, 20, 0), tail2_r=(20, 30, 0), hips_r=(-10, 0, 0))
    pose.update(limp)
    kick = lambda t: math.sin(2 * math.pi * 6 * t) * max(0.0, 1 - abs(t - 0.78) / 0.2)
    clip = falls('die', b, stand, pose, thick=thick, bounce=10)
    return clip.layer(moves('foot_L_p', lambda t: (0, 0, 0.05 * kick(t)))).layer(moves('foot_R_p', lambda t: (0, 0, -0.05 * kick(t))))


def gatherer(f):
    b = f.body
    stand = b.stance(hand_R_p=(-0.260, -0.160, 0.590), hand_R_r=(-30, 8, 0), hand_L_p=(0.250, -0.120, 0.590), elbow_R_p=(-0.6, 0.5, 0.5), elbow_L_p=(0.6, 0.5, 0.5), chest_r=(4, 0, 0), head_r=(-4, 0, 0), **feet(b, 1.0, 0.0, 10, 0.015))
    do = Actor(b, stand)

    def chops(name, seconds, hit, loops=False):
        up = dict(hand_R_p=(-0.270, -0.060, 1.130), hand_R_r=(-116, 0, 0), elbow_R_p=(-0.7, 0.3, 0.8), chest_r=(-12, -16, 0), head_r=(8, 12, 0), hips_p=(0, 0.02, 0.0))
        down = dict(hand_R_p=(-0.110, -0.360, 0.700), hand_R_r=(24, 8, 0), elbow_R_p=(-0.6, 0.2, 0.6), chest_r=(26, 14, 0), head_r=(-14, -10, 0), hips_p=(0, -0.05, -0.07), foot_R_p=(-0.13, -0.14, 0.08), foot_L_p=(0.13, 0.08, 0.08))
        after = {**down, 'hand_R_p': (-0.110, -0.350, 0.740), 'hand_R_r': (10, 8, 0), 'chest_r': (20, 12, 0)}
        keys = [(0, up), (0.10 * seconds, up), (hit, down), (hit + 0.07, after), (seconds, up)] if loops else [(0, {}), (0.6 * hit, up), (hit, down), (hit + 0.07, after), (seconds, {})]
        clip = do.clip(name, seconds, *keys)
        clip.loop = loops
        return clip.layer(wags(seconds, 1.0))

    bowed = dict(hips_r=(10, 0, 0), chest_r=(16, 0, 0), head_r=(-20, 0, 0), hand_L_p=(0.150, -0.190, 0.880), hand_L_r=(-60, -20, 0), elbow_L_p=(0.6, 0.2, 0.5), hips_p=(0, 0.02, -0.03))
    swing = moves('hand_L_p', lambda t: (0, 0.15 * math.cos(2 * math.pi * t / f.walks), 0.03))
    swing2 = moves('hand_R_p', lambda t: (0, -0.12 * math.cos(2 * math.pi * t / f.walks), 0.03))
    # down for one with the left hand, and over the shoulder into the basket
    low = dict(hips_p=(0, 0.08, -0.12), hips_r=(28, 0, 0), waist_r=(10, 0, 0), chest_r=(20, 8, 0), head_r=(-18, 0, 0), foot_R_p=(-0.14, -0.12, 0.08), foot_L_p=(0.14, 0.05, 0.08), hand_R_p=(-0.26, -0.20, 0.62))
    picks = {**low, 'hand_L_p': (0.100, -0.330, 0.560), 'hand_L_r': (50, 0, 0), 'elbow_L_p': (0.7, 0.1, 0.8)}
    drops = {**low, 'hips_p': (0, 0.03, -0.05), 'hips_r': (8, 0, 0), 'waist_r': (2, 0, 0), 'chest_r': (2, 18, 0), 'head_r': (0, 20, 0), 'hand_L_p': (0.170, 0.120, 1.120), 'hand_L_r': (-170, 0, 0), 'elbow_L_p': (0.8, -0.1, 1.1)}
    gather = do.clip('gather', 1.0, (0, drops), (0.10, drops), (0.42, picks), (0.52, picks), (0.90, drops), (1.0, drops))
    gather.loop = True
    gather.layer(wags(1.0, 1.0))
    return [loop('idle', 2.0, do.pose(), breathing(2.0, 1.3), wags(2.0, 0.8), twitches, sniffs), loop('walk', f.walks, do.pose(), *scurry(f), swing, swing2), chops('strike', 0.7, 0.30), mouse_falls(b, do.pose()),
            cheers(b, do.pose(), dict(hand_R_p=(-0.30, -0.12, 1.220), hand_R_r=(-90, 0, 10), hand_L_p=(0.30, -0.12, 1.220), hand_L_r=(-90, 0, 0), elbow_R_p=(-0.8, 0.1, 0.9), elbow_L_p=(0.8, 0.1, 0.9)), high=0.18),
            loop('hold', 2.0, do.pose(bowed), breathing(2.0, 1.3), wags(2.0, 0.8), twitches), loop('haul', f.walks, do.pose(bowed), *scurry(f, 0.8, lean=8)), gather, chops('build', 0.8, 0.40, True)]


def swordmouse(f):
    b = f.body
    stand = b.stance(hand_R_p=(-0.270, -0.150, 0.640), hand_R_r=(-24, 10, 0), elbow_R_p=(-0.7, 0.5, 0.6), hand_L_p=(0.180, -0.230, 0.720), hand_L_r=(-10, -40, 0), elbow_L_p=(0.7, 0.0, 0.5), chest_r=(4, -8, 0), head_r=(-4, 8, 0), **feet(b, 1.1, 0.04, 16, 0.025))
    do = Actor(b, stand)
    wind = dict(hand_R_p=(-0.300, 0.110, 0.820), hand_R_r=(-6, 14, 0), elbow_R_p=(-0.8, 0.6, 0.9), chest_r=(-4, -34, 0), head_r=(4, 32, 0), hips_p=(0, 0.06, -0.05), hand_L_p=(0.150, -0.300, 0.800))
    lunge = dict(hand_R_p=(-0.090, -0.440, 0.900), hand_R_r=(-22, -14, 0), elbow_R_p=(-0.7, 0.1, 0.6), chest_r=(14, 26, 0), head_r=(-14, -20, 0), hips_p=(0, -0.20, -0.09), hips_r=(10, 0, 0), foot_R_p=(-0.13, -0.36, 0.08), foot_L_p=(0.14, 0.20, 0.09), foot_L_r=(20, 34, 0), hand_L_p=(0.330, 0.050, 0.760))
    strike = do.clip('strike', 0.6, (0, {}), (0.14, wind), (0.25, lunge), (0.33, lunge), (0.6, {})).layer(wags(0.6, 1.4))
    return [loop('idle', 2.0, do.pose(), breathing(2.0, 1.5), wags(2.0, 0.9), twitches, sniffs), loop('walk', f.walks, do.pose(), *scurry(f)), strike, mouse_falls(b, do.pose()),
            cheers(b, do.pose(), dict(hand_R_p=(-0.31, -0.10, 1.240), hand_R_r=(-90, 0, 12), hand_L_p=(0.30, -0.12, 1.180), hand_L_r=(-90, 0, 0), elbow_R_p=(-0.8, 0.1, 0.9), elbow_L_p=(0.8, 0.1, 0.9)), high=0.18)]


def slinger(f):
    b = f.body
    stand = b.stance(hand_L_p=(0.230, -0.190, 0.640), hand_L_r=(-70, -14, 0), elbow_L_p=(0.7, 0.4, 0.5), hand_R_p=(-0.250, -0.110, 0.600), elbow_R_p=(-0.6, 0.5, 0.5), chest_r=(4, 8, 0), head_r=(-4, -8, 0), **feet(b, 1.1, 0.0, 14, 0.020))
    do = Actor(b, stand)
    # sideways to where he shoots: the fork ahead in his left hand, the right one drawn back to his cheek
    side = dict(chest_r=(0, -46, 0), waist_r=(0, -14, 0), hips_r=(0, -12, 0), head_r=(4, 66, -8), foot_L_p=(0.120, -0.180, 0.08), foot_R_p=(-0.150, 0.170, 0.08), foot_R_r=(0, -50, 0), foot_L_r=(0, 4, 0), hips_p=(0, 0.02, -0.05))
    fork, tips = Vector((0.060, -0.400, 0.800)), Vector((0.050, -0.420, 1.210))
    at = {'L': grips(b, 'L', fork, (-90, 0, 0))}
    strike = do.clip('strike', 0.9, (0, {}), (0.17, side), (0.62, side), (0.9, {}))
    drawn = curve((0, 0), (0.17, 0), (0.20, 1), (0.44, 1), (0.455, 0), (0.9, 0))
    flung = curve((0, 0), (0.45, 0), (0.475, 1), (0.52, -0.5), (0.57, 0.3), (0.62, 0), (0.9, 0))
    pulled = curve((0, 0), (0.20, 0), (0.38, 1), (0.45, 1), (0.52, 1.08), (0.62, 0.9), (0.9, 0.5))
    held = curve((0, 0), (0.12, 1), (0.55, 1), (0.80, 0), (0.9, 0))

    def shoots(t, c):
        k = held(t)
        before = {key: c[key] for key in ('hand_L_p', 'hand_L_r', 'hand_R_p', 'hand_R_r')}
        near, far = tips + Vector((0, 0.10, 0)), Vector((-0.110, 0.100, 1.215))
        grips(b, 'L', fork, (-90, 0, 0))(t, c)
        grips(b, 'R', near.lerp(far, pulled(t)), (-10, 60, 0))(t, c)
        for key, value in before.items():
            c[key] = value.slerp(c[key], k) if isinstance(value, Quaternion) else value.lerp(c[key], k)
        c['drawn_p'] = Vector((drawn(t), 0, 0))
        c['pouch_p'] = Vector((0, 0, -0.22 * flung(t)))
    strike.layer(shoots).layer(wags(0.9, 1.0))
    return [loop('idle', 2.0, do.pose(), breathing(2.0, 1.4), wags(2.0, 0.9), twitches, sniffs), loop('walk', f.walks, do.pose(), *scurry(f)), strike, mouse_falls(b, do.pose(), hand_L_r=(-60, 50, 0)),
            cheers(b, do.pose(), dict(hand_L_p=(0.30, -0.12, 1.220), hand_L_r=(-90, 0, -12), hand_R_p=(-0.30, -0.12, 1.220), hand_R_r=(-90, 0, 0), elbow_R_p=(-0.8, 0.1, 0.9), elbow_L_p=(0.8, 0.1, 0.9)), high=0.18)]


def ram(f):
    b, m = f.body, f.module
    who = {p: b.bodies[p][0] for p in ('a_', 'b_')}
    at = {'a_': m.AT[0], 'b_': m.AT[1]}
    leans = dict(hips_r=(10, 0, 0), waist_r=(6, 0, 0), chest_r=(8, 0, 0), head_r=(-20, 0, 0), elbow_L_p=(0.6, 0.4, 0.5), elbow_R_p=(-0.6, 0.4, 0.5), hips_p=(0, 0.03, -0.03))
    stand = b.stance(**{p + k: v for p in who for k, v in {**leans, **feet(who[p], 1.0, 0.0, 10, 0.03)}.items()})
    do = Actor(b, stand)
    bar = Vector((0, 0.690, 0.800))

    def held(c, t):
        """All four hands on the bar, wherever it has gone."""
        q, moved = c['frame_r'], c['frame_p']
        pivot = Vector(b.bones['frame'][0])
        for p, body in who.items():
            c0 = {k[2:]: v for k, v in c.items() if k.startswith(p)}
            for side, s in (('L', 1), ('R', -1)):
                place = pivot + moved + q @ (bar + Vector((at[p].x + s * 0.150, 0.0, 0.030)) - pivot) - at[p]
                grips(body, side, place, (-10, -s * 70, 0))(t, c0)
            c.update({p + k: v for k, v in c0.items()})
    hold = lambda t, c: held(c, t)
    turns = lambda ground: -0.0 + math.degrees(ground / m.R)
    both = lambda make: [of(p, make(p)) for p in who]
    step = lambda p: gait(who[p], f.walks / 4, f.stride / 4, lift=0.10, bob=0.030, sway=0.015, lean=8, twist=5, duty=0.46, tilt=3)

    def late(p, layer):
        return (lambda t, c: layer((t + f.walks / 8) % f.walks, c)) if p == 'b_' else layer
    walk = loop('walk', f.walks, do.pose(), *both(lambda p: late(p, step(p))), moves('wheel_r', lambda t: (360 * t / f.walks, 0, 0)), moves('frame_p', lambda t: (0, 0, 0.010 * math.sin(8 * math.pi * t / f.walks))),
                *both(lambda p: moves('tail1_r', lambda t: (0, 12 * math.sin(8 * math.pi * t / f.walks), 0))), hold)
    run = curve((0, 0), (0.22, 0.42), (0.27, 0.42), (0.40, -0.46), (0.50, -0.26), (0.62, -0.32), (1.0, 0))

    def rams(t, c):
        y = run(t)
        c['root_p'] = Vector((0, y, 0))
        c['wheel_r'] = euler(turns(-y))
        push = curve((0, 0), (0.22, -0.4), (0.36, 1), (0.50, 0.4), (1.0, 0))(t)
        for i, (p, body) in enumerate(who.items()):
            add(c, p + 'chest_r', (14 * push, 0, 0))
            add(c, p + 'hips_p', (0, -0.05 * push, -0.03 * abs(push)))
            for side, s, k in (('L', 1, 1 if i else -1), ('R', -1, -1 if i else 1)):
                up = max(0.0, math.sin(2 * math.pi * 4 * t + (0 if k > 0 else math.pi))) * between0(t)
                add(c, p + f'foot_{side}_p', (0, 0.14 * k * push, 0.07 * up))
    between0 = curve((0, 0), (0.05, 1), (0.45, 1), (0.60, 0.4), (0.95, 0.4), (1.0, 0))
    strike = loop('strike', 1.0, do.pose(), rams, hold)
    strike.loop = False
    die = Clip('die', 1.0)
    die.key(0, **do.pose())
    limp = dict(hand_R_p=(-0.36, -0.24, 0.90), hand_L_p=(0.36, -0.24, 0.90), foot_L_p=(0.17, -0.26, 0.20), foot_R_p=(-0.17, -0.20, 0.24), foot_L_r=(40, 20, 0), foot_R_r=(50, -20, 0), head_r=(-22, 0, 0), hips_r=(-10, 0, 0), waist_r=(0, 0, 0), chest_r=(0, 0, 0))
    die.key(0.5, **do.pose({p + k: v for p in who for k, v in limp.items()}))
    topple = curve((0, 0), (0.12, 0.06), (0.56, 1), (0.68, 0.93), (0.80, 1), (1.0, 1))

    def breaks(t, c):
        a = topple(t)
        # the cheese goes over on its side, and what it hung in with it
        c['frame_r'] = euler(0, 0, 76 * a)
        c['frame_p'] = Vector((0.30 * a, -0.10 * a, -0.42 * a))
        c['wheel_r'] = euler(60 * ease(t))
        fall = curve((0, 0), (0.06, 0), (0.50, 1.0), (0.62, 0.90), (0.76, 1.0), (1.0, 1.0))(t)
        c['a_root_r'], c['b_root_r'] = euler(-88 * fall, -16 * fall), euler(-88 * fall, 24 * fall)
        c['a_root_p'], c['b_root_p'] = Vector((0.12 * fall, 0.22 * fall, 0.22 * fall)), Vector((-0.10 * fall, 0.14 * fall, 0.22 * fall))
    die.layer(breaks)
    hops = {}
    for p, body in who.items():
        hops[p] = cheers(body, {**body.stance(), **feet(body, 1.0, 0.0, 10)}, dict(hand_R_p=(-0.29, -0.12, 1.220), hand_R_r=(-90, 0, 0), hand_L_p=(0.29, -0.12, 1.220), hand_L_r=(-90, 0, 0), elbow_R_p=(-0.8, 0.1, 0.9), elbow_L_p=(0.8, 0.1, 0.9)), high=0.18)

    def joy(t, c):
        for p, body in who.items():
            c.update({p + k: v for k, v in hops[p].at((t + (0.3 if p == 'b_' else 0.0)) % 1.2, body.stance()).items()})
    return [loop('idle', 2.0, do.pose(), *both(lambda p: breathing(2.0, 1.3)), of('a_', moves('head_r', lambda t: (0, 14 * math.sin(math.pi * t), 0))), of('b_', moves('head_r', lambda t: (3 * math.sin(3 * math.pi * t), 8 * math.sin(math.pi * t + 1.5) - 8, 0))),
                 *both(lambda p: moves('tail1_r', lambda t: (0, 10 * math.sin(math.pi * t + (1 if p == 'a_' else 0)), 0))), hold), walk, strike, die, loop('cheer', 1.2, do.pose(), joy)]


def mouse_king(f):
    b = f.body
    fist = Vector((-0.470, -0.220, 0.730))
    stand = b.stance(hand_R_p=fist, hand_R_r=(-90, 0, 4), elbow_R_p=(-0.9, 0.4, 0.5), hand_L_p=(0.350, -0.260, 0.720), hand_L_r=(-10, -60, 0), elbow_L_p=(1.0, 0.2, 0.7), chest_r=(-4, 0, 0), head_r=(2, 0, 0), **feet(b, 1.1, 0.0, 18, 0.01))
    do = Actor(b, stand)
    # a wide mowing stroke from his right to his left, both hands on the shaft
    wind, turned = Vector((-0.340, -0.200, 0.880)), (-8, -46, 0)
    back = dict(hand_R_p=wind, hand_R_r=turned, hand_L_p=on(wind, turned, 0.26) + Vector((0.02, -0.06, 0)), hand_L_r=turned, elbow_L_p=(0.6, -0.2, 0.4), chest_r=(0, -38, 0), waist_r=(0, -16, 0), hips_r=(0, -10, 0), head_r=(4, 44, 0), hips_p=(0, 0.05, -0.05), foot_R_p=(-0.18, 0.12, 0.08), foot_L_p=(0.18, -0.10, 0.08))
    blow, ahead = Vector((-0.160, -0.400, 0.860)), (-14, 0, 0)
    hit = dict(hand_R_p=blow, hand_R_r=ahead, hand_L_p=on(blow, ahead, 0.02) + Vector((0.09, 0.02, 0)), hand_L_r=ahead, elbow_L_p=(0.8, 0.2, 0.5), chest_r=(12, 6, 0), waist_r=(2, 4, 0), head_r=(-10, -4, 0), hips_p=(0, -0.10, -0.08), foot_R_p=(-0.18, -0.20, 0.08), foot_L_p=(0.18, 0.14, 0.09), foot_L_r=(12, 26, 0))
    end, past = Vector((0.080, -0.360, 0.820)), (-2, 58, 0)
    done = {**hit, 'hand_R_p': end, 'hand_R_r': past, 'hand_L_p': (0.340, -0.200, 0.780), 'chest_r': (8, 36, 0), 'waist_r': (2, 12, 0), 'head_r': (-8, -34, 0)}
    strike = do.clip('strike', 0.9, (0, {}), (0.24, back), (0.30, back), (0.40, hit), (0.49, done), (0.58, done), (0.9, {})).layer(wags(0.9, 1.4))
    march = gait(b, f.walks, f.stride, lift=0.10, bob=0.035, sway=0.035, lean=5, twist=8, duty=0.48, tilt=6)
    huff = moves('head_r', lambda t: (3 * math.sin(math.pi * t), 9 * math.sin(math.pi * t), 0))
    return [loop('idle', 2.0, do.pose(), breathing(2.0, 2.0), wags(2.0, 1.0), twitches, huff), loop('walk', f.walks, do.pose(), march, wags(f.walks, 0.8)), strike,
            mouse_falls(b, do.pose(), 0.34, hand_R_p=(-0.52, -0.14, 0.92), hand_L_p=(0.50, -0.20, 0.90)),
            cheers(b, do.pose(), dict(hand_R_p=(-0.46, -0.14, 1.180), hand_R_r=(-90, 0, 8), elbow_R_p=(-1, 0.1, 0.9), hand_L_p=(0.46, -0.14, 1.160), hand_L_r=(-90, 0, 0), elbow_L_p=(1, 0.1, 0.9)), high=0.10)]


def cat(f):
    """It sleeps; now and then the noise gets through to it."""
    b = f.body

    def asleep(t, c):
        breath = 0.5 - 0.5 * math.cos(2 * math.pi * t / 4.0)
        c['flank_p'] = Vector((0.008 * breath, 0.012 * breath, 0.045 * breath))
        c['head_p'] = Vector((0, 0, 0.010 * math.sin(2 * math.pi * t / 4.0 - 0.9)))
        tip = 4 * math.sin(2 * math.pi * t / 8.0)
        c['tail3_r'], c['tail2_r'] = euler(0, tip * 1.6, 0), euler(0, tip * 0.5, 0)
    sleep = Clip('sleep', 8.0, True).layer(asleep)
    for t, a in ((0, 0), (2.86, 0), (2.93, 16), (3.00, -6), (3.07, 12), (3.18, 0), (8.0, 0)):
        sleep.key(t, **{'ear.L_r': (a * 0.6, a, 0)})
    for t, a in ((0, 0), (6.10, 0), (6.18, -14), (6.30, 0), (8.0, 0)):
        sleep.key(t, **{'ear.R_r': (0, a, 0)})
    stir = Clip('stir', 4.0).layer(lambda t, c: asleep_still(t, c))

    def asleep_still(t, c):
        breath = 0.5 - 0.5 * math.cos(2 * math.pi * t / 4.0)
        c['flank_p'] = Vector((0.008 * breath, 0.012 * breath, 0.045 * breath))
    for t, head, lift, ears, whip in ((0, (0, 0, 0), 0, 0, 0), (0.30, (-9, 5, 0), 0.05, 20, 0), (0.75, (-15, 10, -3), 0.10, 26, 14), (1.25, (-13, -10, 4), 0.09, 18, -20), (1.80, (-14, -8, 4), 0.09, -8, 22), (2.40, (-6, 2, 0), 0.04, 6, -12), (3.10, (2, 0, 0), -0.01, 0, 6), (4.0, (0, 0, 0), 0, 0, 0)):
        stir.key(t, head_r=head, head_p=(0, 0, lift), tail3_r=(0, whip * 1.4, 0), tail2_r=(0, whip * 0.5, 0), **{'ear.L_r': (ears * 0.3, ears, 0), 'ear.R_r': (ears * 0.3, -ears, 0)})
    return [sleep, stir]


CLOAK = (Swing('cloak1', 120, 13, limit=26), Swing('cloak2', 80, 9, limit=34))
LISTED = (
    ('soldier', 0.208, 12, 0.88, 3400, 512, soldier, ()),
    ('musketeer', 0.208, 12, 0.84, 3400, 512, musketeer, ()),
    ('robot', 0.200, 9, 0.92, 3400, 512, robot, ()),
    ('cannon', 0.208, 15, 0.55, 5200, 512, cannon, ()),
    ('nutcracker', 0.270, 14, 0.90, 6400, 1024, nutcracker, ()),
    ('gatherer', 0.168, 8, 1.00, 3400, 512, gatherer, TAIL + EARS),
    ('swordmouse', 0.190, 8, 1.12, 3400, 512, swordmouse, TAIL + EARS),
    ('slinger', 0.190, 8, 1.05, 3400, 512, slinger, TAIL + EARS),
    ('ram', 0.196, 46, 0.70, 7600, 512, ram, ()),
    ('mouse_king', 0.310, 12, 1.05, 6800, 1024, mouse_king, TAIL + EARS + CLOAK),
    ('cat', 1.0, 30, 0.0, 9000, 1024, cat, ()))
NAMES = [row[0] for row in LISTED]


def figure(name):
    name, k, frames, speed, faces, res, clips, swings = next(row for row in LISTED if row[0] == name)
    return Figure(name, k, frames / 30, speed, faces, res, clips, swings)
