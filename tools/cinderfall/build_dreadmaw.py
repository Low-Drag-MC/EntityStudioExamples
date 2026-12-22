"""Builds the dragon Dreadmaw for the Cinderfall example from the art's phase-one file.

python tools/cinderfall/build_dreadmaw.py <Dreadmaw_Weight.glb> <out.glb>

Two things are changed, everything else is copied as it is:

- The takes that travel (the intro and its parts, asleep on the perch) are authored where they happen in the arena, the
  root starting twenty-odd blocks up on the perch. Played as root motion only what the root does after its first key
  moves the body; its place at the first key would stay in the pose and draw the dragon that far from its body. Each
  take is moved so its root starts at the origin, heading the way the model does at rest: the travel, and the pitch and
  roll of the flight, stay.
- The neck has no look poses. Nine are added (look_<side>_<height>), each the rest pose with the neck and the head
  turned: the samples of an aim offset, blended on top of whatever the body plays. Each bone takes the share of the
  turn the art's own neck tracking gives it.
"""
import math, struct, sys

from build_zuijin import node_index, parents, qconj, qmul, qnormalize, qrot, read_accessor, read_glb, write_glb

ROOT = 'Root'
TRAVELLING = ('intro', 'intro_launch', 'intro_orbit', 'intro_land')
SETTLED = ('perch_sleep', 'intro_wake')

# the art's shares, neck to head: they add up to the whole turn at the head
LOOK_BONES = (('Neck_01', 0.105), ('Neck_02', 0.155), ('Neck_03', 0.19), ('Neck_04', 0.23), ('Head', 0.32))
LOOK_YAW, LOOK_UP, LOOK_DOWN = 54.0, 40.0, 25.0
SIDES = (('left', LOOK_YAW), ('ahead', 0.0), ('right', -LOOK_YAW))
HEIGHTS = (('up', LOOK_UP), ('level', 0.0), ('down', -LOOK_DOWN))
LOOK_SECONDS = 0.1


def rest_turn(node):
    assert 'matrix' not in node and all(abs(s - 1) < 1e-4 for s in node.get('scale', ())), node['name']
    return qnormalize(node.get('rotation', (0, 0, 0, 1)))


def turn(axis, degrees):
    half = math.radians(degrees) / 2
    return tuple(c * math.sin(half) for c in axis) + (math.cos(half),)


def heading(q):
    """The turn about the vertical alone of a rotation: where it takes +Z, seen from above."""
    x, _, z = qrot(q, (0, 0, 1))
    return math.degrees(math.atan2(x, z))


def append(gltf, binary, rows, kind):
    binary += b'\0' * (-len(binary) % 4)
    gltf['bufferViews'].append({'buffer': 0, 'byteOffset': len(binary), 'byteLength': len(rows) * len(rows[0]) * 4})
    for row in rows:
        binary += struct.pack('<%df' % len(row), *row)
    accessor = {'bufferView': len(gltf['bufferViews']) - 1, 'componentType': 5126, 'type': kind, 'count': len(rows)}
    if kind == 'SCALAR':
        accessor['min'], accessor['max'] = [min(r[0] for r in rows)], [max(r[0] for r in rows)]
    gltf['accessors'].append(accessor)
    return len(gltf['accessors']) - 1


def settle(gltf, binary, animation, root):
    """The take's root moved to start at the origin at the model's rest heading; returns where it started."""
    mine = {c['target']['path']: c['sampler'] for c in animation['channels'] if c['target']['node'] == root}
    assert not set(mine.values()) & {c['sampler'] for c in animation['channels'] if c['target']['node'] != root}
    samplers = {path: animation['samplers'][index] for path, index in mine.items()}
    places = read_accessor(gltf, binary, samplers['translation']['output'])
    turns = [qnormalize(q) for q in read_accessor(gltf, binary, samplers['rotation']['output'])]
    start = places[0]
    off = heading(turns[0]) - heading(rest_turn(gltf['nodes'][root]))
    back = turn((0, 1, 0), -off)
    places = [qrot(back, tuple(a - b for a, b in zip(p, start))) for p in places]
    turns = [qnormalize(qmul(back, q)) for q in turns]
    samplers['translation']['output'] = append(gltf, binary, places, 'VEC3')
    samplers['rotation']['output'] = append(gltf, binary, turns, 'VEC4')
    return start, (off + 180) % 360 - 180, places[-1]


def looks(gltf, binary):
    parent_of = parents(gltf)
    bones = [(node_index(gltf, name), share) for name, share in LOOK_BONES]

    def world(index):
        q = rest_turn(gltf['nodes'][index])
        while index in parent_of:
            index = parent_of[index]
            q = qmul(rest_turn(gltf['nodes'][index]), q)
        return q

    times = append(gltf, binary, [(0.0,), (LOOK_SECONDS,)], 'SCALAR')
    for side, yaw in SIDES:
        for height, pitch in HEIGHTS:
            animation = {'name': 'look_%s_%s' % (side, height), 'channels': [], 'samplers': []}
            carried, above = 0.0, (0.0, 0.0, 0.0, 1.0)
            for index, share in bones:
                carried += share
                # in the model's own frame: down about its left (+X), then round about the vertical
                mine = qmul(turn((0, 1, 0), yaw * carried), turn((1, 0, 0), -pitch * carried))
                parent = world(parent_of[index])
                local = qnormalize(qmul(qmul(qconj(qmul(above, parent)), mine), world(index)))
                output = append(gltf, binary, [local, local], 'VEC4')
                animation['channels'].append({
                    'sampler': len(animation['samplers']), 'target': {'node': index, 'path': 'rotation'}})
                animation['samplers'].append({'input': times, 'output': output, 'interpolation': 'LINEAR'})
                above = mine
            assert abs(carried - 1.0) < 1e-6
            gltf['animations'].append(animation)


def build(source, out):
    gltf, binary = read_glb(source)
    binary = bytearray(binary)
    root = node_index(gltf, ROOT)
    for bone, _ in LOOK_BONES[1:]:
        assert parents(gltf)[node_index(gltf, bone)] in [node_index(gltf, b) for b, _ in LOOK_BONES], bone
    animations = {a['name']: a for a in gltf['animations']}
    for name in TRAVELLING + SETTLED:
        start, off, end = settle(gltf, binary, animations[name], root)
        print('%-12s root was at (%.2f, %.2f, %.2f), %.1f degrees off; ends (%.2f, %.2f, %.2f) from its start'
              % ((name,) + tuple(start) + (off,) + tuple(end)))
    looks(gltf, binary)
    gltf['buffers'][0]['byteLength'] = len(binary)
    gltf['asset']['generator'] = 'EntityStudioExamples tools/cinderfall/build_dreadmaw.py'
    write_glb(out, gltf, binary)
    print('%d takes written to %s' % (len(gltf['animations']), out))


if __name__ == '__main__':
    build(*sys.argv[1:3])
