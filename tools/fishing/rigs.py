"""The fish's skeletons and their clips. A spine is left at rest by the clips but for a dart and a flop: the game bends it by where the fish
is going.

Places are the game's: up +Y, front -Z, a fish's right side at +X; Blender's are up +Z, front -Y, right -X, and at() turns them. A fish
has its origin in its middle, its nose half a length ahead. The Old One has it at its neck, where spine_0 is: the game lays the rest of its
spine along the way the neck has come, one joint every LONG / 13 blocks.
"""
import math

import bpy
import numpy as np
from mathutils import Quaternion, Vector

FPS = 20
LONG = 14.0


def at(x, y, z):
    return Vector((-x, z, y))


def turn(yaw=0.0, pitch=0.0, roll=0.0):
    """Degrees: yaw to its left, pitch its nose up, roll its right side down, as the fish sees it."""
    return Quaternion((0, 0, 1), math.radians(yaw)) @ Quaternion((-1, 0, 0), math.radians(pitch)) \
        @ Quaternion((0, 1, 0), math.radians(roll))


# ---- long: blocks from nose to tail; spine: how many bones, from neck to last as shares of the length from the nose;
#      fins: how far from the nose, how far aside and how high the pair fin_L and fin_R turns; bones: any others by place

def fish(long, spine, fins=None, jaw=None, neck=0.30, last=0.86, origin=0.5, bones=None):
    return dict(long=long, spine=spine, fins=fins, jaw=jaw, neck=neck, last=last, origin=origin, bones=bones or {})


FISH = {
    'boatfish': fish(0.35, 4, (0.42, 0.041, 0)),
    'bream': fish(0.30, 4, (0.42, 0.028, -0.01)),
    'crab': fish(0.40, 2, None, neck=0.45, last=0.55,
                 bones={f'leg_{"R" if s > 0 else "L"}{i}': (s * 0.12, 0.07, -0.05 + 0.05 * i) for s in (1, -1) for i in range(3)}
                 | {'fin_R': (0.10, 0.07, -0.08), 'fin_L': (-0.10, 0.07, -0.08)}),
    'eel': fish(1.10, 6, (0.24, 0.041, 0), neck=0.18),
    'puffer': fish(0.45, 4, (0.45, 0.138, -0.02), neck=0.45),
    'trout': fish(0.70, 5, (0.36, 0.051, -0.03)),
    'pike': fish(0.90, 6, (0.40, 0.051, -0.04), bones={'key': (0, 0.10, 0.02)}),
    'jelly': fish(0.80, 4, None, neck=0.34, last=0.72,
                  bones={f'rib_{i}': (0.12 * math.cos(i * math.pi / 3), 0.12 * math.sin(i * math.pi / 3), -0.33) for i in range(6)}),
    'ray': fish(0.90, 5, None, neck=0.45, bones={'fin_R': (0.14, 0, -0.22), 'fin_L': (-0.14, 0, -0.22)}),
    'squid': fish(0.80, 5, None, neck=0.42, last=0.82, bones={'fin_R': (0.12, 0, -0.08), 'fin_L': (-0.12, 0, -0.08)}),
    'swordfish': fish(1.30, 6, (0.46, 0.074, -0.04), neck=0.36),
    'sunfish': fish(1.20, 4, (0.42, 0.101, 0), neck=0.42),
    'old_one': fish(LONG, 12, (0.26, 1.24, -0.55), jaw=(0, -0.30, 0.15), neck=1.3 / LONG, last=(1.3 + 11 * LONG / 13) / LONG, origin=1.3 / LONG),
}


def skeleton(spec):
    """Each bone: (place, parent)."""
    out = {}
    n = spec['spine']
    for i in range(n):
        t = spec['neck'] + (spec['last'] - spec['neck']) * i / (n - 1)
        out[f'spine_{i}'] = ((0, 0, (t - spec['origin']) * spec['long']), f'spine_{i - 1}' if i else None)
    if spec['fins']:
        t, wide, y = spec['fins']
        z = (t - spec['origin']) * spec['long']
        for side, s in (('R', 1), ('L', -1)):
            out['fin_' + side] = ((s * wide, y, z), near(out, z))
    if spec['jaw']:
        out['jaw'] = (spec['jaw'], 'spine_0')
    for extra, place in spec['bones'].items():
        out[extra] = (place, near(out, place[2]))
    return out


def near(bones, z):
    """The spine's bone that carries what is at z."""
    best = 'spine_0'
    for name, (place, _) in bones.items():
        if name.startswith('spine_') and place[2] <= z + 1e-4:
            best = name
    return best


def carried(spec, bones, z):
    """Who carries what of the body is at z: half and half at a joint, one alone midway between two."""
    n = spec['spine']
    first, last = bones['spine_0'][0][2], bones[f'spine_{n - 1}'][0][2]
    u = (z - first) / ((last - first) / (n - 1))
    i = int(math.floor(u))
    part = u - i
    if u <= -0.5:
        return {'spine_0': 1.0}
    if part < 0.5:
        i, w = i - 1, 0.5 + part
    else:
        w = part - 0.5
    pair = {}
    for bone, weight in ((i, 1 - w), (i + 1, w)):
        bone = max(0, min(n - 1, bone))
        pair[f'spine_{bone}'] = pair.get(f'spine_{bone}', 0) + weight
    return pair


def armature(name, spec):
    bones = skeleton(spec)
    data = bpy.data.armatures.new(name)
    obj = bpy.data.objects.new(name, data)
    bpy.context.scene.collection.objects.link(obj)
    bpy.ops.object.select_all(action='DESELECT')
    bpy.context.view_layer.objects.active = obj
    obj.select_set(True)
    bpy.ops.object.mode_set(mode='EDIT')
    size = spec['long'] * 0.1
    for bone, (place, parent) in bones.items():
        edit = data.edit_bones.new(bone)
        # all upright: a bone's own axes are the body's
        edit.head, edit.tail = at(*place), at(*place) + Vector((0, 0, size))
        edit.align_roll(Vector((0, -1, 0)))
        if parent:
            edit.parent = data.edit_bones[parent]
    bpy.ops.object.mode_set(mode='OBJECT')
    for bone in obj.pose.bones:
        bone.rotation_mode = 'QUATERNION'
    return obj, bones


# ---- the clips: what a bone is turned by at a time, (yaw, pitch, roll) in degrees, as turn() has it

def sine(t, seconds, times=1, ahead=0.0):
    return math.sin(2 * math.pi * (times * t / seconds + ahead))


def pulse(t, *keys):
    """Through (time, value), at rest in each."""
    if t <= keys[0][0]:
        return keys[0][1]
    for (a, x), (b, y) in zip(keys, keys[1:]):
        if t <= b:
            u = (t - a) / (b - a)
            return x + (y - x) * u * u * (3 - 2 * u)
    return keys[-1][1]


def paddles(spec, name, t, seconds, strong=1.0):
    """What moves by itself while it swims; its spine is left to the game."""
    out = {}
    if name == 'ray':
        for side, s in (('R', 1), ('L', -1)):
            out['fin_' + side] = (0, 0, -s * strong * (30 * sine(t, seconds) - 4))
    elif name == 'jelly':
        shut = 0.5 - 0.5 * sine(t, seconds, 1, 0.25)
        for i in range(6):
            a = i * math.pi / 3
            out[f'rib_{i}'] = (-26 * shut * math.cos(a) * strong, 26 * shut * math.sin(a) * strong, 0)
    elif name == 'crab':
        for s, side in ((1, 'R'), (-1, 'L')):
            for i in range(3):
                step = sine(t, seconds, 2, i / 3 + (0.5 if s < 0 else 0))
                lift = max(0.0, sine(t, seconds, 2, i / 3 + 0.25 + (0.5 if s < 0 else 0)))
                out[f'leg_{side}{i}'] = (22 * step * strong, 0, -s * 24 * lift * strong)
            out['fin_' + side] = (s * 8 * sine(t, seconds, 1, 0.2 if s > 0 else 0.7), 6 * sine(t, seconds, 1), 0)
    elif spec['fins'] or name == 'squid':
        for side, s in (('R', 1), ('L', -1)):
            out['fin_' + side] = (s * 10 * strong * sine(t, seconds, 1, 0.2), 0, s * 22 * strong * sine(t, seconds))
    if name == 'pike':
        # its key goes round by the tick
        ticks = 8 * t / seconds
        out['key'] = (-45 * (math.floor(ticks + 1e-6) + min(1.0, (ticks % 1) * 2.5)), 0, 0)
    return out


def bends(spec, yaw=0.0, pitch=0.0, head=-0.3):
    n = spec['spine']
    return {f'spine_{i}': ((head if i == 0 else 1) * yaw, (head if i == 0 else 1) * pitch, 0) for i in range(n)}


def add(*all_):
    out = {}
    for one in all_:
        for bone, by in one.items():
            out[bone] = tuple(a + b for a, b in zip(out.get(bone, (0, 0, 0)), by))
    return out


def clips(name, spec):
    """name: (seconds, pose by time)."""
    n = spec['spine']
    flat = name in ('ray', 'jelly', 'squid')
    if name != 'old_one':
        swim = 0.8 if name not in ('ray', 'jelly', 'crab', 'sunfish') else 1.6
        total = 85.0 / max(3, n - 1) if name != 'crab' else 12

        def dart(t):
            by = pulse(t, (0, 0), (0.10, 1), (0.25, -0.75), (0.42, 0.35), (0.60, 0)) * total
            return add(bends(spec, *((0, by) if flat else (by, 0))), paddles(spec, name, t, 0.6, 0.4))

        def flop(t):
            loud = pulse(t, (0, 0), (0.15, 1), (0.7, 1), (0.9, 0.25), (1.15, 0.9), (1.5, 0.5), (2.0, 0))
            by = sine(t, 1.0, 3.2) * loud * total * 1.15
            return add(bends(spec, *((0, by) if flat else (by, 0))), paddles(spec, name, t, 0.4, 0.8 * loud))
        return {'swim': (swim, lambda t: paddles(spec, name, t, swim)), 'dart': (0.6, dart), 'flop': (2.0, flop)}

    def flaps(t, seconds, strong=1.0):
        return {'fin_' + side: (s * 8 * strong * sine(t, seconds, 1, 0.2), 0, s * (16 * strong * sine(t, seconds) + 6)) for side, s in (('R', 1), ('L', -1))}

    def cruise(t):
        return add(flaps(t, 4), {'jaw': (0, -4 - 3 * sine(t, 4), 0), 'spine_0': (0, 1.5 * sine(t, 4, 1, 0.3), 0)})

    def lunge(t):
        # 1.7 s of aiming, its neck drawn back, then it goes
        back = pulse(t, (0, 0), (1.3, 1), (1.6, 1), (1.85, -0.35), (3.0, -0.1), (3.6, 0))
        jaw = pulse(t, (0, 4), (1.4, 12), (1.7, 34), (2.9, 34), (3.2, 4), (3.6, 4))
        shake = sine(t, 0.25) * pulse(t, (0, 0), (1.0, 1), (1.6, 1), (1.8, 0))
        fold = pulse(t, (0, 0), (1.5, -26), (1.8, 34), (3.0, 30), (3.6, 0))
        return {'jaw': (0, -jaw, 0), 'spine_0': (2 * shake, 9 * back, 0), 'spine_1': (0, -5 * back, 0), 'spine_2': (0, -5 * back, 0),
                'fin_R': (-0.5 * fold, 0, 0.8 * fold), 'fin_L': (0.5 * fold, 0, -0.8 * fold)}

    def breach(t):
        # out at 0.4 s, highest at 1.35 s, in again at 2.3 s
        spread = pulse(t, (0, -30), (0.5, -36), (1.3, 40), (2.0, 24), (2.7, -10))
        arch = pulse(t, (0, 0), (0.7, -3), (1.6, 3.5), (2.7, 0))
        jaw = pulse(t, (0, 4), (0.45, 38), (1.5, 42), (2.1, 8), (2.7, 4))
        roll = pulse(t, (0, 0), (0.5, 0), (1.6, 24), (2.7, 0))
        body = bends(spec, 0, arch, 0.5)
        body['spine_0'] = (0, body['spine_0'][1], roll * 0.3)
        return add(body, {'jaw': (0, -jaw, 0), 'fin_R': (0, 0, spread), 'fin_L': (0, 0, -spread)})

    def tired(t):
        # on the water, a little on its side, mouth open for who will reach in
        breath = sine(t, 4)
        return add({'spine_0': (0, 7 + 2 * breath, 9), 'jaw': (0, -30 - 5 * breath, 0)},
                   {'fin_R': (0, 0, 14 + 5 * breath), 'fin_L': (0, 0, -26 - 8 * breath)})

    def give(t):
        nod = pulse(t, (0, 7), (0.5, 12), (1.1, -10), (1.7, 6), (2.4, 0))
        jaw = pulse(t, (0, 30), (0.6, 36), (1.0, 6), (1.5, 14), (2.4, 4))
        return add({'spine_0': (0, nod, pulse(t, (0, 9), (1.0, 0))), 'jaw': (0, -jaw, 0)}, flaps(t, 2.4, pulse(t, (0, 0.2), (2.4, 1))))

    return {'cruise': (4.0, cruise), 'lunge': (3.6, lunge), 'breach': (2.7, breach), 'tired': (4.0, tired), 'give': (2.4, give)}


def bake(armature, name, seconds, pose):
    frames = int(round(seconds * FPS))
    order = [bone.name for bone in armature.data.bones]
    rest = {b: armature.data.bones[b].matrix_local.to_quaternion() for b in order}
    turns = {b: np.empty((frames + 1, 4)) for b in order}
    for frame in range(frames + 1):
        now = pose(frame / FPS)
        for bone in order:
            own = rest[bone].inverted() @ turn(*now.get(bone, (0, 0, 0))) @ rest[bone]
            if frame and turns[bone][frame - 1].dot(np.array(own)) < 0:
                own = -own
            turns[bone][frame] = own
    action = bpy.data.actions.new(name)
    armature.animation_data_create()
    armature.animation_data.action = action
    # one key through Blender makes the action's slot and bag; the curves are then filled directly
    armature.pose.bones[0].keyframe_insert('rotation_quaternion', frame=0)
    bag = action.layers[0].strips[0].channelbags[0]
    for curve in list(bag.fcurves):
        bag.fcurves.remove(curve)
    times = np.arange(frames + 1, dtype=float)
    for bone in order:
        for i in range(4):
            curve = bag.fcurves.new(f'pose.bones["{bone}"].rotation_quaternion', index=i, group_name=bone)
            curve.keyframe_points.add(frames + 1)
            points = np.empty((frames + 1) * 2)
            points[0::2], points[1::2] = times, turns[bone][:, i]
            curve.keyframe_points.foreach_set('co', points)
            curve.keyframe_points.foreach_set('interpolation', [1] * (frames + 1))
            curve.update()
    track = armature.animation_data.nla_tracks.new()
    track.name = name
    track.strips.new(name, 0, action)
    track.mute = True
    armature.animation_data.action = None
    return action


