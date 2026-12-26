"""How the giant moves: its poses, and the clips made of them.

A pose is a handful of controls in the table's axes (up +Y, front -Z, the giant's left at -X); solve() finds each bone's
turn and place from them, and bake() writes a clip onto an armature.
"""
import json
import math
import os

import bpy
import numpy as np
from mathutils import Matrix, Quaternion, Vector

HERE = os.path.dirname(os.path.abspath(__file__))
FPS = 20
BODY = json.load(open(os.path.join(HERE, '..', '..', '..', 'src', 'main', 'resources_ai_playground', 'assets', 'es_examples_colossus', 'colossus', 'body.json'), encoding='utf-8'))


def at(x, y, z):
    """From the table's axes to Blender's."""
    return Vector((-x, z, y))


def euler(lean, turn=0.0, roll=0.0):
    """Degrees: lean forward, then roll to its left, then turn to its left."""
    return Quaternion((0, 0, 1), math.radians(turn)) @ Quaternion((0, 1, 0), math.radians(roll)) \
        @ Quaternion((1, 0, 0), math.radians(lean))


def bones():
    out = {}
    for bone in BODY['bones']:
        for side, s in ((('.R', 1), ('.L', -1)) if bone.get('both') else (('', 1),)):
            x, y, z = bone['at']
            parent = bone.get('parent')
            out[bone['name'] + side] = (at(s * x, y, z), parent.replace('*', side) if parent else None)
    return out


BONES = bones()


# ---- poses

FRONT, BACK = Vector((0, -1, 0)), Vector((0, 1, 0))


def limb(top, target, upper, lower, pole):
    """Where a limb's middle joint goes, bent towards pole; the target is brought within reach."""
    reach = target - top
    distance = max(0.05, min(reach.length, (upper + lower) * 0.999))
    ahead = reach.normalized()
    along = (upper ** 2 - lower ** 2 + distance ** 2) / (2 * distance)
    out = math.sqrt(max(0.0, upper ** 2 - along ** 2))
    side = pole - top
    side = side - ahead * side.dot(ahead)
    side = side.normalized() if side.length > 1e-5 else ahead.orthogonal().normalized()
    return top + ahead * along + side * out, top + ahead * distance, side


def aim(rest_way, rest_side, way, side):
    def frame(d, u):
        d = d.normalized()
        s = d.cross(u).normalized()
        return Matrix((d, s, s.cross(d))).transposed()
    return (frame(way, side) @ frame(rest_way, rest_side).transposed()).to_quaternion()


# What a pose is made of. Places are the table's (x, y, z), turns are euler()'s degrees.
#   root_p, root_t        where the whole giant is and which way it is turned
#   hips_p, hips_r        moved from rest, turned; everything above hangs from them
#   spine_r .. jaw_r      added to what they hang from
#   foot_X_p, foot_X_r    the ankle, in the root's space (or the world's, in a clip of planted feet)
#   knee_X_p              what the knee points at, from the hip
#   hang_X_p              the wrist in the chest's space, as if the chest were at rest
#   hand_X_p, hand_X_w    the wrist in the root's space, and how much of that is meant
#   hand_X_r, hand_X_g    the fist's own turn, and how much of that: else it goes on from the forearm
#   elbow_X_p             what the elbow points at, from the shoulder
STAND = dict(
    root_p=(0, 0, 0), root_t=(0,),
    hips_p=(0, -0.7, 0.2), hips_r=(6, 0, 0), spine_r=(7, 0, 0), chest_r=(7, 0, 0), neck_r=(-4, 0, 0), head_r=(-8, 0, 0),
    jaw_r=(0, 0, 0),
    foot_R_p=(2.8, 1.5, 0.3), foot_L_p=(-2.8, 1.5, 0.3), foot_R_r=(0, -8, 0), foot_L_r=(0, 8, 0),
    knee_R_p=(1.2, 0, -8), knee_L_p=(-1.2, 0, -8),
    hang_R_p=(6.7, 8.6, -0.7), hang_L_p=(-6.7, 8.6, -0.7),
    hand_R_p=(6.9, 9.2, -1.2), hand_L_p=(-6.9, 9.2, -1.2), hand_R_w=(0,), hand_L_w=(0,),
    hand_R_r=(0, 0, 0), hand_L_r=(0, 0, 0), hand_R_g=(0,), hand_L_g=(0,),
    elbow_R_p=(3, 0, 8), elbow_L_p=(-3, 0, 8),
)


def solve(c):
    """A pose's controls to each bone's turn and place in the armature's space."""
    turn, place = {}, {}
    turn['root'] = Quaternion((0, 0, 1), math.radians(c['root_t'][0]))
    place['root'] = at(*c['root_p'])

    def hang(name, own, moved=Vector()):
        parent = BONES[name][1]
        turn[name] = turn[parent] @ own
        place[name] = place[parent] + turn[parent] @ (BONES[name][0] - BONES[parent][0] + moved)

    hang('hips', euler(*c['hips_r']), at(*c['hips_p']))
    for name in ('spine', 'chest', 'neck', 'head', 'jaw'):
        hang(name, euler(*c[name + '_r']))

    def in_root(p):
        return place['root'] + turn['root'] @ at(*p)

    for side in ('R', 'L'):
        end = '.' + side
        hang('shoulder' + end, Quaternion())
        # an arm
        top = place['shoulder' + end] + turn['shoulder' + end] @ (BONES['upper_arm' + end][0] - BONES['shoulder' + end][0])
        upper = BONES['forearm' + end][0] - BONES['upper_arm' + end][0]
        lower = BONES['hand' + end][0] - BONES['forearm' + end][0]
        hangs = place['chest'] + turn['chest'] @ (at(*c[f'hang_{side}_p']) - BONES['chest'][0])
        wrist = hangs.lerp(in_root(c[f'hand_{side}_p']), c[f'hand_{side}_w'][0])
        w = c[f'hand_{side}_w'][0]
        pole = top + (turn['chest'].slerp(turn['root'], w)) @ at(*c[f'elbow_{side}_p'])
        elbow, wrist, bend = limb(top, wrist, upper.length, lower.length, pole)
        place['upper_arm' + end], place['forearm' + end], place['hand' + end] = top, elbow, wrist
        turn['upper_arm' + end] = aim(upper, BACK, elbow - top, bend)
        turn['forearm' + end] = aim(lower, BACK, wrist - elbow, bend)
        turn['hand' + end] = turn['forearm' + end].slerp(
            turn['root'] @ euler(*c[f'hand_{side}_r']), c[f'hand_{side}_g'][0])
        # a leg
        top = place['hips'] + turn['hips'] @ (BONES['thigh' + end][0] - BONES['hips'][0])
        upper = BONES['shin' + end][0] - BONES['thigh' + end][0]
        lower = BONES['foot' + end][0] - BONES['shin' + end][0]
        ankle = in_root(c[f'foot_{side}_p'])
        knee, ankle, bend = limb(top, ankle, upper.length, lower.length, top + turn['root'] @ at(*c[f'knee_{side}_p']))
        place['thigh' + end], place['shin' + end], place['foot' + end] = top, knee, ankle
        turn['thigh' + end] = aim(upper, FRONT, knee - top, bend)
        turn['shin' + end] = aim(lower, FRONT, ankle - knee, bend)
        turn['foot' + end] = turn['root'] @ euler(*c[f'foot_{side}_r'])
    return turn, place


def smooth(t):
    t = max(0.0, min(1.0, t))
    return t * t * (3 - 2 * t)


def hermite(times, values, t, hard=()):
    """A curve through keys that never overshoots them: it rests where the keys turn back, but runs into a hard one."""
    if len(times) == 1 or t <= times[0]:
        return values[0]
    if t >= times[-1]:
        return values[-1]
    i = int(np.searchsorted(times, t, side='right') - 1)
    h = np.diff(times)
    d = np.diff(values, axis=0) / h[:, None]

    def slope(k):
        if k == 0 or k == len(times) - 1:
            return np.zeros(values.shape[1])
        a, b = d[k - 1], d[k]
        w1, w2 = 2 * h[k] + h[k - 1], h[k] + 2 * h[k - 1]
        with np.errstate(divide='ignore', invalid='ignore'):
            m = (w1 + w2) / (w1 / a + w2 / b)
        return np.where(a * b > 0, m, 0.0)

    s = (t - times[i]) / h[i]
    m0 = slope(i) * h[i]
    m1 = 1.6 * d[i] * h[i] if i + 1 in hard else slope(i + 1) * h[i]
    return ((2 * s ** 3 - 3 * s ** 2 + 1) * values[i] + (s ** 3 - 2 * s ** 2 + s) * m0
            + (-2 * s ** 3 + 3 * s ** 2) * values[i + 1] + (s ** 3 - s ** 2) * m1)


# seconds that each comes after what it hangs from
LAGS = dict(neck_r=0.06, head_r=0.11, hang_R_p=0.10, hang_L_p=0.10)


class Clip:
    """Whole poses by time: what a key leaves out is as the pose under it has it."""

    def __init__(self, name, under=STAND):
        self.name = name
        self.info = BODY['clips'][name]
        self.seconds = self.info['length']
        self.under = dict(STAND, **under)
        self.times, self.poses, self.layers, self.blows = [], [], [], {}

    def key(self, t, *poses, hard=(), **over):
        """hard names the controls that come to their end here with all their speed."""
        pose = dict(self.under)
        for layer in poses:
            pose.update(layer)
        pose.update(over)
        for name in hard:
            self.blows.setdefault(name, []).append(len(self.times))
        self.times.append(t)
        self.poses.append(pose)
        return self

    def layer(self, function):
        """function(t, pose) changes a pose in place."""
        self.layers.append(function)
        return self

    def at(self, t):
        """As it is keyed, but the head and the arms that hang come after the rest."""
        pose = self.keyed(t)
        for name, behind in LAGS.items():
            if self.info.get('loop'):
                late = (t - behind) % self.seconds
            else:
                late = t - behind * smooth(t / 0.3) * smooth((self.seconds - t) / 0.5)
            pose[name] = self.keyed(late)[name]
        return pose

    def keyed(self, t):
        times = np.array(self.times, float)
        pose = {}
        for name in STAND:
            values = np.array([p[name] for p in self.poses], float)
            pose[name] = np.array(hermite(times, values, t, self.blows.get(name, ())) if len(times) > 1 else values[0], float)
        if len(times) > 1:
            self.step(times, t, pose)
        for function in self.layers:
            function(t, pose)
        return pose

    def step(self, times, t, pose):
        """A foot on the ground that has to be elsewhere is lifted there: it does not slide."""
        for name in ('foot_R_p', 'foot_L_p'):
            values = np.array([p[name] for p in self.poses], float)
            before, after = hermite(times, values, t - 0.05), hermite(times, values, t + 0.05)
            speed = math.hypot(after[0] - before[0], after[2] - before[2]) / 0.1
            pose[name][1] += 0.8 * smooth(speed / 2.0)


# ---- the clips

def moved(pose, **by):
    out = dict(pose)
    for name, value in by.items():
        out[name] = tuple(np.array(pose.get(name, STAND[name]), float) + np.array(value, float))
    return out


HILL = dict(
    hips_p=(0, -8.2, 2.6), hips_r=(62, 0, 0), spine_r=(16, 0, 0), chest_r=(14, 0, 0), neck_r=(14, 0, 0), head_r=(-6, 0, 0),
    foot_R_p=(2.8, 0.9, 5.6), foot_L_p=(-2.8, 0.9, 5.6), foot_R_r=(80, 0, 0), foot_L_r=(80, 0, 0),
    knee_R_p=(1, -3, -8), knee_L_p=(-1, -3, -8),
    hand_R_p=(6.2, 1.4, -9.5), hand_L_p=(-6.2, 1.4, -9.5), hand_R_w=(1,), hand_L_w=(1,),
    hand_R_r=(-80, 0, 0), hand_L_r=(-80, 0, 0), hand_R_g=(1,), hand_L_g=(1,),
    elbow_R_p=(6, -1, 4), elbow_L_p=(-6, -1, 4),
)
KNEEL = dict(
    hips_p=(0, -5.6, 0.6), hips_r=(16, 0, 0), spine_r=(12, 0, 0), chest_r=(12, 0, 0), neck_r=(-6, 0, 0), head_r=(-4, 0, 0),
    foot_L_p=(-2.8, 0.9, 5.2), foot_L_r=(80, 0, 0), knee_L_p=(-0.5, -6, -5),
    foot_R_p=(2.9, 1.5, -3.0), foot_R_r=(0, -6, 0), knee_R_p=(1, 1, -8),
    hand_R_p=(5.6, 3.0, -9.4), hand_R_w=(1,), hand_R_r=(-14, 0, 0), hand_R_g=(1,), elbow_R_p=(3, -6, -2),
    hand_L_p=(-5.2, 7.4, -3.4), hand_L_w=(0.8,), elbow_L_p=(-6, -2, 4),
)
SLAMMED = dict(
    hips_p=(0, -4.6, 0.4), hips_r=(38, 6, 0), spine_r=(16, 4, 0), chest_r=(16, 4, 0), neck_r=(-24, 0, 0), head_r=(-24, 0, 0),
    foot_R_p=(3.3, 1.5, 1.6), foot_L_p=(-3.1, 1.5, -2.2),
    hand_R_p=(3.0, 3.0, -13.8), hand_R_w=(1,), hand_R_r=(-22, 0, 0), hand_R_g=(1,), elbow_R_p=(3, -9, -3),
    hand_L_p=(-7.5, 7.5, 1.5), hand_L_w=(0.7,),
)


def clips():
    out = {}

    def clip(name, under=STAND):
        out[name] = Clip(name, under)
        return out[name]

    def wave(t, length, times=1, ahead=0.0):
        return math.sin(2 * math.pi * (times * t / length + ahead))

    def breath(depth):
        def layer(t, p):
            p['hips_p'][1] += 0.12 * depth * wave(t, 4)
            p['spine_r'][0] += 1.2 * depth * wave(t, 4, ahead=-0.1)
            p['chest_r'][0] += 1.2 * depth * wave(t, 4, ahead=-0.15)
            p['head_r'][0] -= 1.5 * depth * wave(t, 4, ahead=-0.2)
        return layer

    def after(*blows):
        """What a blow, a step or a fall sends back through the body: (when, how hard) each."""
        def layer(t, p):
            for begin, hard in blows:
                u = t - begin
                if u > 0:
                    a = hard * math.exp(-4.6 * u) * math.sin(2 * math.pi * 2.3 * u)
                    late = hard * math.exp(-4.0 * u) * math.sin(2 * math.pi * 2.3 * max(0.0, u - 0.07))
                    p['hips_p'][1] -= 0.42 * a
                    p['spine_r'][0] += 1.6 * a
                    p['chest_r'][0] += 2.4 * late
                    p['head_r'][0] += 5.0 * late
                    for side in ('R', 'L'):
                        p[f'hang_{side}_p'][1] -= 0.5 * late
        return layer

    clip('sleep', HILL).key(0).layer(breath(0.6))
    clip('dead', HILL).key(0)

    def restless(t, p):
        p['hips_p'][0] += 0.16 * wave(t, 4, ahead=0.1)
        p['hips_r'][2] += 0.9 * wave(t, 4, ahead=0.1)
        p['head_r'][1] += 4.0 * wave(t, 4, ahead=0.35)
        for side, s in (('R', 1), ('L', -1)):
            p[f'hang_{side}_p'][2] += 0.18 * wave(t, 4, ahead=0.2 + 0.1 * s)
            p[f'hang_{side}_p'][0] += 0.10 * wave(t, 4, ahead=0.05)
    clip('idle').key(0).layer(breath(1.0)).layer(restless)
    clip('kneeling', KNEEL).key(0).layer(breath(1.0))

    def strain(t, p):
        p['chest_r'][1] += 2.0 * wave(t, 2)
        p['hips_p'][2] += 0.12 * wave(t, 2, 2)
        p['head_r'][1] += 5.0 * wave(t, 2, ahead=0.2)
    clip('slam_stuck', SLAMMED).key(0).layer(strain)

    # getting up: the hands push, one knee, the other
    wake = clip('wake')
    wake.key(0, HILL)
    wake.key(0.9, moved(HILL, hips_p=(0, 0.3, 0), head_r=(-18, 10, 0), neck_r=(-10, 0, 0)))
    wake.key(1.8, moved(HILL, hips_p=(0, 0.6, 0.4), chest_r=(-6, 0, 4), head_r=(-34, -12, 0), neck_r=(-16, 0, 0)))
    wake.key(3.1, KNEEL, head_r=(-14, 8, 0), hard=('foot_R_p', 'hips_p'))
    # it says so
    wake.key(3.75, moved(KNEEL, hips_p=(0, 0.3, 0.2), chest_r=(-12, 0, 0)), head_r=(-40, 0, 0), neck_r=(-16, 0, 0), jaw_r=(24, 0, 0))
    wake.key(4.35, moved(KNEEL, hips_p=(0, 0.5, -0.4), chest_r=(-8, 0, 0)), head_r=(-34, 0, 0), neck_r=(-12, 0, 0), jaw_r=(20, 0, 0))
    wake.key(5.3, hips_p=(0, -1.6, -0.2), hips_r=(16, 0, 0), foot_L_p=(-2.8, 1.5, -0.6), hard=('foot_L_p',))
    wake.key(6.0)

    def trembling(t, p):
        # soil runs off its back
        hard = smooth(t / 0.5) * smooth((2.9 - t) / 0.8)
        p['hips_p'][0] += 0.07 * hard * math.sin(t * 41)
        p['hips_r'][2] += 0.7 * hard * math.sin(t * 37 + 1)
        p['chest_r'][1] += 0.9 * hard * math.sin(t * 33)
        roar = smooth((t - 3.6) / 0.3) * smooth((4.7 - t) / 0.4)
        p['head_r'][1] += 1.6 * roar * math.sin(t * 46)
        p['jaw_r'][0] += 2.5 * roar * math.sin(t * 58)
    wake.layer(trembling).layer(after((3.1, 0.7), (5.3, 0.5)))

    travel, length = BODY['clips']['walk']['travel'], BODY['clips']['walk']['length']

    def walking(t, p):
        speed, swing = travel / length, 0.40
        p['root_p'][2] = -speed * t
        for side, half in (('R', 0.0), ('L', 0.5)):
            phase = (t / length - half + 0.5) % 1.0 - 0.5  # 0 as the hips pass over that foot
            s = 1 if side == 'R' else -1
            foot = p[f'foot_{side}_p']
            planted = 0.5 - swing / 2
            if abs(phase) <= planted:
                foot[2] = 0.3 + phase * length * speed
                foot[1] = 1.5
            else:
                u = ((phase + 1.0) % 1.0 - planted) / swing
                far = planted * length * speed
                foot[2] = 0.3 + far - 2 * far * smooth(u)
                # up slowly, down all at once
                foot[1] = 1.5 + 2.2 * math.sin(math.pi * u ** 1.25)
                p[f'foot_{side}_r'][0] = 26 * math.sin(math.pi * min(1, u * 1.6)) * (1 - u) - 10 * u * math.sin(math.pi * u)
            # its arm goes with the other leg
            p[f'hang_{side}_p'][2] += 2.6 * math.sin(2 * math.pi * phase) * -1.0
            p[f'hang_{side}_p'][1] += 0.7 * abs(math.sin(2 * math.pi * phase))
            p['hips_p'][0] += s * 0.55 * max(0.0, math.cos(2 * math.pi * phase))
        lift = math.cos(4 * math.pi * t / length)
        p['hips_p'][1] += -0.35 + 0.3 * lift
        side = math.cos(2 * math.pi * t / length)
        p['hips_r'][1] += 5 * math.sin(2 * math.pi * t / length)
        p['hips_r'][2] += -2.5 * side
        p['chest_r'][1] += -8 * math.sin(2 * math.pi * t / length)
        p['chest_r'][2] += 3 * side
        p['head_r'][1] += 3 * math.sin(2 * math.pi * t / length)
        p['chest_r'][0] += 1.5 * lift
        p['spine_r'][0] += 3
        for begin in (BODY['clips']['walk']['step_left'], BODY['clips']['walk']['step_right']):
            u = (t - begin) % length
            a = math.exp(-5.0 * u) * math.sin(2 * math.pi * 2.0 * u)
            p['hips_p'][1] -= 0.40 * a
            p['chest_r'][0] += 1.8 * a
            p['head_r'][0] += 3.0 * a
    clip('walk').key(0).layer(walking)

    def turning(sign, first):
        angle = 45 * sign

        def layer(t, p):
            now = angle * smooth((t - 0.2) / 2.0)
            p['root_t'][0] = now
            back = math.radians(now)
            for side in ('R', 'L'):
                begin = 0.2 if side == first else 1.2
                u = (t - begin) / 0.9
                gone = math.radians(angle * smooth(u))
                x, z = STAND[f'foot_{side}_p'][0], STAND[f'foot_{side}_p'][2]
                # planted in the world, so turned back in the root's space; left is from -Z towards -X
                a = gone - back
                foot = p[f'foot_{side}_p']
                foot[0] = x * math.cos(a) + z * math.sin(a)
                foot[2] = -x * math.sin(a) + z * math.cos(a)
                foot[1] = 1.5 + (1.6 * math.sin(math.pi * u) if 0 < u < 1 else 0)
                p[f'foot_{side}_r'][1] += math.degrees(a)
                other = -1 if side == 'R' else 1
                if 0 < u < 1:
                    p['hips_p'][0] += other * 0.8 * math.sin(math.pi * u)
            p['chest_r'][1] += 0.35 * (angle * smooth((t - 0.1) / 1.4) - now)
            p['head_r'][1] += 0.5 * (angle * smooth(t / 1.0) - now)
        return layer
    steps = after((1.1, 0.45), (2.1, 0.45))
    clip('turn_left').key(0).layer(turning(1, 'L')).layer(steps)
    clip('turn_right').key(0).layer(turning(-1, 'R')).layer(steps)

    stomp = clip('stomp')
    stomp.key(0)
    stomp.key(0.6, hips_p=(-1.6, -0.9, 0.2), hips_r=(2, 0, 4), foot_R_p=(2.8, 2.4, 0.2))
    stomp.key(1.15, hips_p=(-1.9, -0.5, 0.6), hips_r=(-6, 0, 8), spine_r=(2, 0, -3), foot_R_p=(3.0, 6.6, -3.4),
              foot_R_r=(-12, -8, 0), hang_R_p=(8.4, 11, 1.0), hang_L_p=(-8.8, 11, 0))
    stomp.key(1.35, hips_p=(-1.9, -0.4, 0.6), hips_r=(-7, 0, 8), spine_r=(2, 0, -3), foot_R_p=(3.0, 7.0, -3.6),
              foot_R_r=(-14, -8, 0), hang_R_p=(8.4, 11, 1.2), hang_L_p=(-8.8, 11, 0))
    stomp.key(1.6, hips_p=(0.2, -2.2, -1.2), hips_r=(16, 0, 0), spine_r=(12, 0, 0), foot_R_p=(3.0, 1.5, -3.8),
              hard=('foot_R_p', 'hips_p', 'hips_r', 'spine_r'))
    stomp.key(2.1, hips_p=(0.1, -1.7, -1.0), hips_r=(13, 0, 0), foot_R_p=(3.0, 1.5, -3.8))
    stomp.key(2.55, hips_p=(-1.0, -0.9, -0.2), foot_R_p=(2.9, 2.7, -1.6))
    stomp.key(3.0)
    stomp.layer(after((1.6, 1.2)))

    slam = clip('slam')
    slam.key(0)
    slam.key(0.8, hips_p=(-0.4, -1.2, 1.2), hips_r=(-6, -10, 0), spine_r=(-4, -8, 0), chest_r=(-4, -10, 0),
             foot_R_p=(3.3, 1.5, 1.6), hand_R_p=(8.6, 21.5, 3.4), hand_R_w=(1,), elbow_R_p=(6, 0, 7))
    slam.key(1.2, hips_p=(-0.4, -1.0, 1.4), hips_r=(-9, -12, 0), spine_r=(-6, -8, 0), chest_r=(-5, -12, 0),
             foot_R_p=(3.3, 1.5, 1.6), foot_L_p=(-3.1, 1.5, -2.2), hand_R_p=(7.4, 24.5, 1.8), hand_R_w=(1,), elbow_R_p=(9, 2, 4))
    # the arm at full stretch on its way over, or the elbow would swing round
    slam.key(1.68, hips_p=(-0.2, -2.6, 0.9), hips_r=(12, -3, 0), spine_r=(4, -2, 0), chest_r=(5, -4, 0), head_r=(-14, 0, 0),
             foot_R_p=(3.3, 1.5, 1.6), foot_L_p=(-3.1, 1.5, -2.2), hand_R_p=(6.5, 21, -18), hand_R_w=(1,), elbow_R_p=(6, -4, 4))
    slam.key(2.05, SLAMMED, hard=('hand_R_p', 'hips_p', 'hips_r', 'spine_r', 'chest_r'))
    slam.key(2.2, moved(SLAMMED, hips_p=(0, -0.3, -0.3)))
    slam.key(2.5, SLAMMED)
    slam.key(2.9, SLAMMED)
    slam.layer(after((2.05, 0.9)))

    up = clip('slam_up')
    up.key(0, SLAMMED)
    up.key(0.35, moved(SLAMMED, hips_p=(0, 0.5, 0.6), hand_R_p=(0, 0.6, 0)))
    up.key(1.0, hips_p=(0, -1.8, 0.6), hips_r=(12, 0, 0), foot_R_p=(3.2, 1.5, 1.2), foot_L_p=(-3.0, 1.5, -1.4),
           hand_R_p=(7.0, 9.0, -6.0), hand_R_w=(0.8,))
    up.key(1.6)

    low = dict(hips_p=(0, -4.0, 0.4), hips_r=(28, 0, 0), spine_r=(12, 0, 0), chest_r=(12, 0, 0), neck_r=(-18, 0, 0),
               head_r=(-16, 0, 0), foot_R_p=(4.0, 1.5, 1.0), foot_L_p=(-4.0, 1.5, 0.2), elbow_R_p=(4, -4, 6))
    sweep = clip('sweep')
    sweep.key(0)
    sweep.key(0.8, low, hips_r=(24, -18, 0), chest_r=(10, -26, 0), spine_r=(10, -10, 0), hand_R_p=(13.0, 4.6, 0.0),
              hand_R_w=(1,))
    sweep.key(1.15, low, hips_r=(26, -20, 0), chest_r=(12, -28, 0), spine_r=(11, -12, 0), hand_R_p=(13.4, 4.0, 0.4),
              hand_R_w=(1,))
    sweep.key(1.4, low, hips_r=(30, -4, 0), hand_R_p=(7.4, 3.2, -5.4), hand_R_w=(1,))
    sweep.key(1.6, low, hips_r=(32, 8, 0), chest_r=(12, 10, 0), hand_R_p=(2.0, 3.0, -7.9), hand_R_w=(1,))
    sweep.key(1.9, low, hips_r=(30, 22, 0), chest_r=(12, 26, 0), spine_r=(12, 10, 0), hand_R_p=(-6.0, 3.6, -6.0),
              hand_R_w=(1,))
    sweep.key(2.2, low, hips_r=(26, 22, 0), chest_r=(12, 24, 0), spine_r=(12, 10, 0), hand_R_p=(-6.8, 5.4, -5.4),
              hand_R_w=(1,))
    sweep.key(3.0)

    bent = dict(hand_R_p=(1.6, 13.6, -6.6), hand_R_w=(1,), elbow_R_p=(8, -6, 1), chest_r=(8, 14, 0), head_r=(4, 6, 0))
    swat = clip('swat')
    swat.key(0)
    swat.key(0.55, bent, hand_L_p=(-9.0, 18.0, -5.0), hand_L_w=(0.9,), elbow_L_p=(-9, -3, 1), hips_r=(4, 8, 0))
    swat.key(0.95, bent, hand_L_p=(-9.6, 19.6, -4.4), hand_L_w=(1,), elbow_L_p=(-9, -3, 1), hips_r=(2, 10, 0))
    swat.key(1.35, bent, hand_L_p=(2.6, 16.6, -7.2), hand_L_w=(1,), elbow_L_p=(-9, -2, -2), hips_r=(8, -6, 0),
             hard=('hand_L_p', 'hips_r'))
    swat.key(1.6, bent, hand_L_p=(2.8, 16.4, -7.0), hand_L_w=(1,), elbow_L_p=(-9, -2, -2), hips_r=(8, -6, 0))
    swat.key(2.4)
    swat.layer(after((1.35, 0.5)))

    throw = clip('throw')
    throw.key(0)
    throw.key(0.75, SLAMMED, hand_R_p=(4.6, 3.0, -11.5), chest_r=(14, 0, 0))
    throw.key(0.95, SLAMMED, hand_R_p=(4.6, 3.0, -11.5), chest_r=(14, 0, 0))
    throw.key(1.6, hips_p=(-0.6, -1.0, 1.6), hips_r=(-8, -16, 0), spine_r=(-6, -8, 0), chest_r=(-6, -16, 0),
              foot_R_p=(3.3, 1.5, 1.8), foot_L_p=(-3.1, 1.5, -2.2), hand_R_p=(8.4, 22.0, 5.4), hand_R_w=(1,), elbow_R_p=(7, -2, 2))
    throw.key(1.75, hips_p=(-0.6, -1.0, 1.7), hips_r=(-9, -17, 0), spine_r=(-6, -8, 0), chest_r=(-6, -17, 0),
              foot_R_p=(3.3, 1.5, 1.8), foot_L_p=(-3.1, 1.5, -2.2), hand_R_p=(8.4, 21.6, 5.8), hand_R_w=(1,), elbow_R_p=(7, -2, 2))
    throw.key(2.15, hips_p=(0.2, -1.8, -0.8), hips_r=(12, 8, 0), spine_r=(10, 6, 0), chest_r=(10, 10, 0),
              foot_R_p=(3.3, 1.5, 1.8), foot_L_p=(-3.1, 1.5, -2.2), hand_R_p=(5.6, 23.0, -8.6), hand_R_w=(1,), elbow_R_p=(7, -3, 0))
    throw.key(2.55, hips_p=(0.2, -2.2, -1.0), hips_r=(20, 12, 0), spine_r=(12, 8, 0), chest_r=(12, 12, 0),
              foot_R_p=(3.3, 1.5, 1.8), foot_L_p=(-3.1, 1.5, -2.2), hand_R_p=(3.0, 10.0, -13.5), hand_R_w=(0.8,), elbow_R_p=(8, -3, 0))
    throw.key(3.4)

    def shaken(part, turns, times, begin, end):
        def layer(t, p):
            strength = smooth((t - begin + 0.15) / 0.3) * smooth((end + 0.25 - t) / 0.35)
            beat = math.sin(2 * math.pi * times * (t - begin)) * strength
            late = math.sin(2 * math.pi * times * (t - begin) - 0.9) * strength
            for name, by in turns.items():
                p[name] += np.array(by, float) * (late if name in part else beat)
        return layer
    clip('shake').key(0).layer(shaken(
        ('chest_r', 'head_r', 'hang_R_p', 'hang_L_p'),
        dict(hips_r=(0, 5, 3), spine_r=(0, 5, 2), chest_r=(2, 8, 3), head_r=(0, 10, 0), hips_p=(0.25, 0, 0),
             hang_R_p=(1.4, 0.6, 1.8), hang_L_p=(1.4, -0.6, -1.8)), 1.7, 0.3, 2.2))
    clip('shake_head').key(0).layer(shaken(
        ('head_r',),
        dict(chest_r=(0, 4, 0), neck_r=(0, 16, 6), head_r=(5, 22, 8)), 1.6, 0.2, 1.8))

    kneel = clip('kneel')
    kneel.key(0)
    kneel.key(0.35, hips_p=(0.8, -1.6, 0.8), hips_r=(-4, 0, 6), chest_r=(-2, 0, 4), head_r=(-26, 0, 8))
    kneel.key(1.1, moved(KNEEL, hips_p=(0, -0.25, 0)), hard=('hips_p', 'hips_r', 'hand_R_p', 'chest_r'))
    kneel.key(1.6, KNEEL)
    kneel.layer(after((1.1, 0.8)))
    rise = clip('rise')
    rise.key(0, KNEEL)
    rise.key(0.7, moved(KNEEL, hips_p=(0.6, 0.8, -0.8)))
    rise.key(1.6, hips_p=(0.6, -1.8, -0.4), hips_r=(14, 0, 0), foot_L_p=(-2.8, 2.4, 0.8), foot_R_p=(2.9, 1.5, -1.6),
             hand_R_p=(6.6, 8.4, -4.2), hand_R_w=(0.5,))
    rise.key(2.4)

    hurt = clip('hurt')
    hurt.key(0)
    hurt.key(0.25, hips_p=(0.4, -1.3, 0.8), hips_r=(-4, 6, 3), spine_r=(-6, 4, 0), chest_r=(-8, 6, 0), head_r=(-30, 12, 0),
             jaw_r=(18, 0, 0), hang_R_p=(8.4, 11, 0), hang_L_p=(-8.4, 11, 0))
    hurt.key(0.6, hips_p=(0.2, -1.2, 0.5), hips_r=(2, 2, 0), head_r=(-20, -8, 0), jaw_r=(10, 0, 0))
    hurt.key(1.2)

    kneels = dict(HILL, hips_p=(0, -5.9, 1.4), hips_r=(10, 0, 0), spine_r=(10, 0, 0), chest_r=(12, 0, 0), neck_r=(8, 0, 0),
                  head_r=(14, 0, 0), hand_R_w=(0,), hand_L_w=(0,), hand_R_g=(0,), hand_L_g=(0,))
    fall = clip('fall')
    fall.key(0)
    fall.key(0.7, hips_p=(0.3, -1.4, 0.8), hips_r=(-4, 0, 3), chest_r=(-6, 0, 0), head_r=(-34, 0, 0), jaw_r=(20, 0, 0))
    fall.key(1.8, kneels, hard=('hips_p',))
    fall.key(2.4, moved(kneels, head_r=(8, 0, 0)))
    fall.key(3.6, moved(HILL, hips_p=(0, -0.1, 0)), hard=('hips_p', 'hips_r', 'spine_r', 'chest_r'))
    fall.key(5.0, HILL)
    fall.layer(after((1.8, 0.8), (3.6, 0.9)))
    return out


# ---- writing them down

def bake(armature, clip):
    frames = int(round(clip.seconds * FPS))
    order = list(BONES)
    rest = {b: armature.data.bones[b].matrix_local.to_quaternion() for b in order}
    turns = {b: np.empty((frames + 1, 4)) for b in order}
    places = {b: np.empty((frames + 1, 3)) for b in order}
    for frame in range(frames + 1):
        turn, place = solve(clip.at(frame / FPS))
        for bone in order:
            head, parent = BONES[bone]
            up = turn[parent] if parent else Quaternion()
            here = place[parent] + up @ (head - BONES[parent][0]) if parent else head
            own = rest[bone].inverted() @ (up.inverted() @ turn[bone]) @ rest[bone]
            shift = rest[bone].inverted() @ (up.inverted() @ (place[bone] - here))
            if frame and turns[bone][frame - 1].dot(np.array(own)) < 0:
                own = -own
            turns[bone][frame] = own
            places[bone][frame] = shift
    action = bpy.data.actions.new(clip.name)
    armature.animation_data_create()
    armature.animation_data.action = action
    # one key through Blender makes the action's slot and bag; the curves are then filled directly
    armature.pose.bones[0].keyframe_insert('rotation_quaternion', frame=0)
    bag = action.layers[0].strips[0].channelbags[0]
    for curve in list(bag.fcurves):
        bag.fcurves.remove(curve)
    times = np.arange(frames + 1, dtype=float)
    for bone in order:
        channels = [('rotation_quaternion', turns[bone])]
        if bone == 'root' or np.abs(places[bone]).max() > 1e-4:
            channels.append(('location', places[bone]))
        for path, rows in channels:
            for i in range(rows.shape[1]):
                curve = bag.fcurves.new(f'pose.bones["{bone}"].{path}', index=i, group_name=bone)
                curve.keyframe_points.add(frames + 1)
                points = np.empty((frames + 1) * 2)
                points[0::2], points[1::2] = times, rows[:, i]
                curve.keyframe_points.foreach_set('co', points)
                curve.keyframe_points.foreach_set('interpolation', [1] * (frames + 1))
                curve.update()
    track = armature.animation_data.nla_tracks.new()
    track.name = clip.name
    track.strips.new(clip.name, 0, action)
    track.mute = True
    armature.animation_data.action = None
    return action
