"""Builds the dragon Dreadmaw for the Cinderfall example from the art's phase-one file.

python tools/cinderfall/build_dreadmaw.py <Dreadmaw_Weight.glb> <out.glb>

Three things are changed, everything else is copied as it is:

- The takes that travel (the intro and its parts, asleep on the perch) are authored where they happen in the arena, the
  root starting twenty-odd blocks up on the perch. Played as root motion only what the root does after its first key
  moves the body; its place at the first key would stay in the pose and draw the dragon that far from its body. Each
  take is moved so its root starts at the origin, heading the way the model does at rest: the travel, and the pitch and
  roll of the flight, stay.
- The neck has no look poses. Nine are added (look_<side>_<height>), each the rest pose with the neck and the head
  turned: the samples of an aim offset, blended on top of whatever the body plays. Each bone takes the share of the
  turn the art's own neck tracking gives it.
- The moves the fight needs and the art has no take for are added, made of the poses it has (dreadmaw_moves.py).
- Its hide is drawn from outside only: a camera that ends up inside a leg looks out of it instead of at a black wall.
  Its boxes are closed; the skin of its wings is one sheet, and gets a back.
"""
import math, struct, sys
from collections import Counter

from build_zuijin import (element_layout, node_index, parents, qconj, qmul, qnormalize, qrot, read_accessor, read_glb,
                          write_glb)
from dreadmaw_moves import moves, slip, turn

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


def add(gltf, binary, made):
    """Adds takes put together as in dreadmaw_moves.py, every bone keyed at each frame; places only where they change."""
    for move in made:
        frames = move.frames()
        times = append(gltf, binary, [(t,) for t, _ in frames], 'SCALAR')
        animation = {'name': move.name, 'channels': [], 'samplers': []}

        def channel(index, path, rows, kind):
            animation['channels'].append({
                'sampler': len(animation['samplers']), 'target': {'node': index, 'path': path}})
            animation['samplers'].append(
                {'input': times, 'output': append(gltf, binary, rows, kind), 'interpolation': 'LINEAR'})

        for index in move.rig.order:
            places = [pose[index][0] for _, pose in frames]
            if any(math.dist(place, move.rig.rest[index][0]) > 1e-4 for place in places):
                channel(index, 'translation', places, 'VEC3')
            channel(index, 'rotation', [pose[index][1] for _, pose in frames], 'VEC4')
        gltf['animations'].append(animation)
        print('%-16s %.2f s, a foot slides at most %.2f' % (move.name, move.seconds, slip(move, frames)))


def add_view(gltf, binary, accessor, raw, target):
    """The accessor again, over these bytes."""
    binary += b'\0' * (-len(binary) % 4)
    gltf['bufferViews'].append({'buffer': 0, 'byteOffset': len(binary), 'byteLength': len(raw), 'target': target})
    binary += raw
    view = dict(accessor, bufferView=len(gltf['bufferViews']) - 1, count=len(raw) // element_layout(accessor)[1])
    view.pop('byteOffset', None)
    gltf['accessors'].append(view)
    return len(gltf['accessors']) - 1


def one_sided(gltf, binary):
    """Backs for what is one sheet, and the material drawn from the front only."""
    primitive, = gltf['meshes'][0]['primitives']
    attributes = {name: read_accessor(gltf, binary, index) for name, index in primitive['attributes'].items()}
    flat = [row[0] for row in read_accessor(gltf, binary, primitive['indices'])]
    faces = [flat[k:k + 3] for k in range(0, len(flat), 3)]
    # corners at one place are one corner: the art splits them where the picture or the light has a seam
    places, corner = {}, []
    for place in attributes['POSITION']:
        corner.append(places.setdefault(tuple(round(v, 4) for v in place), len(places)))
    joined = list(range(len(places)))

    def part(c):
        while joined[c] != c:
            joined[c] = joined[joined[c]]
            c = joined[c]
        return c

    def edges(face):
        a, b, c = (corner[v] for v in face)
        return [frozenset(e) for e in ((a, b), (b, c), (c, a)) if len(set(e)) == 2]

    uses = Counter(edge for face in faces for edge in edges(face))
    for face in faces:
        for v in face[1:]:
            joined[part(corner[face[0]])] = part(corner[v])
    sheets = {part(corner[face[0]]) for face in faces if any(uses[edge] == 1 for edge in edges(face))}
    volume = Counter()
    at = attributes['POSITION']
    for face in faces:
        (ax, ay, az), (bx, by, bz), (cx, cy, cz) = (at[v] for v in face)
        volume[part(corner[face[0]])] += (ax * (by * cz - bz * cy) + ay * (bz * cx - bx * cz) + az * (bx * cy - by * cx))
    inside_out = [p for p, v in volume.items() if p not in sheets and v < -1e-6]
    assert not inside_out, '%d parts of the hide face inwards' % len(inside_out)

    backs = [face for face in faces if part(corner[face[0]]) in sheets]
    mine = sorted({v for face in backs for v in face})
    copy = {v: len(at) + k for k, v in enumerate(mine)}
    for name, index in primitive['attributes'].items():
        accessor, rows = gltf['accessors'][index], attributes[name]
        fmt, _ = element_layout(accessor)
        added = [tuple(-n for n in rows[v]) if name == 'NORMAL' else rows[v] for v in mine]
        raw = b''.join(struct.pack('<' + fmt, *row) for row in rows + added)
        primitive['attributes'][name] = add_view(gltf, binary, accessor, raw, 34962)
    accessor = gltf['accessors'][primitive['indices']]
    raw = struct.pack('<%dI' % (len(flat) + 3 * len(backs)), *flat, *(copy[v] for a, b, c in backs for v in (a, c, b)))
    accessor = dict(accessor, componentType=5125)
    primitive['indices'] = add_view(gltf, binary, accessor, raw, 34963)
    gltf['materials'][primitive['material']].pop('doubleSided', None)
    print('%d parts, %d of them sheets: %d of %d faces given a back'
          % (len({part(c) for c in corner}), len(sheets), len(backs), len(faces)))


def tidy(gltf, binary):
    """The file without what nothing in it refers to any more: what was replaced above."""
    used = {}

    def keep(holder, key):
        holder[key] = used.setdefault(holder[key], len(used))

    for mesh in gltf['meshes']:
        for primitive in mesh['primitives']:
            assert 'targets' not in primitive
            keep(primitive, 'indices')
            for name in primitive['attributes']:
                keep(primitive['attributes'], name)
    for skin in gltf.get('skins', ()):
        keep(skin, 'inverseBindMatrices')
    for animation in gltf['animations']:
        for sampler in animation['samplers']:
            keep(sampler, 'input')
            keep(sampler, 'output')
    gltf['accessors'] = [gltf['accessors'][index] for index in used]
    views, out = {}, bytearray()
    for holder in gltf['accessors'] + [image for image in gltf.get('images', ()) if 'bufferView' in image]:
        old = holder['bufferView']
        if old not in views:
            view = gltf['bufferViews'][old]
            start = view.get('byteOffset', 0)
            out += b'\0' * (-len(out) % 4)
            views[old] = (len(views), dict(view, byteOffset=len(out)))
            out += binary[start:start + view['byteLength']]
        holder['bufferView'] = views[old][0]
    gltf['bufferViews'] = [view for _, view in views.values()]
    return out


def starts_at_rest(gltf, binary, animation, root):
    """Whether the take starts with the root where the body is: anything else stays in the pose as it is played."""
    places = [c['sampler'] for c in animation['channels']
              if c['target']['node'] == root and c['target']['path'] == 'translation']
    if not places:
        return True
    first = read_accessor(gltf, binary, animation['samplers'][places[0]]['output'])[0]
    return math.hypot(*first) < 0.1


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
    add(gltf, binary, moves(gltf, binary))
    one_sided(gltf, binary)
    astray = [a['name'] for a in gltf['animations'] if not starts_at_rest(gltf, binary, a, root)]
    assert not astray, astray
    binary = tidy(gltf, binary)
    gltf['buffers'][0]['byteLength'] = len(binary)
    gltf['asset']['generator'] = 'EntityStudioExamples tools/cinderfall/build_dreadmaw.py'
    write_glb(out, gltf, binary)
    print('%d takes written to %s' % (len(gltf['animations']), out))


if __name__ == '__main__':
    build(*sys.argv[1:3])
