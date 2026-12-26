"""Builds the blade ZuiJin for the Cinderfall example: the art's blade on the player's bones, with takes of its own.

python tools/cinderfall/build_zuijin.py <ZuiJin_Overlay.glb> <out.glb>

The asset turns the blade with its own bone ZuiJin (about 179 degrees from its rest as it is held). Animation layers run
on es:player's skeleton and a worn prefab only follows the bones es:player has, so a turn there would be lost and the
blade would flip whenever a take of the blade's is not the one playing. Here ZuiJin gets a fixed rest, its angle at the
first frame of the asset's zj_idle, and grip_r (an es:player bone, at its bind pose in every es:player clip) carries
whatever else the blade does. The blade mesh is baked into the new rest so rest and bind stay the same.

The asset's own takes are left out: those of zuijin_moves.py are written instead, posed by blade_rig.py.

Plain glTF edits instead of a round trip through Blender: Blender's importer re-orients bones, and the exported rest
rotations would no longer match es:player's, which the clips are played on by bone name.
"""
import json, math, struct, sys

GRIP, BLADE, ROOT, HOLD_CLIP = 'grip_r', 'ZuiJin', 'root', 'zj_idle'
FLOAT, COMPONENTS = 5126, {'SCALAR': 1, 'VEC2': 2, 'VEC3': 3, 'VEC4': 4, 'MAT4': 16}
COMPONENT_BYTES = {5120: 1, 5121: 1, 5122: 2, 5123: 2, 5125: 4, 5126: 4}
COMPONENT_FORMAT = {5120: 'b', 5121: 'B', 5122: 'h', 5123: 'H', 5125: 'I', 5126: 'f'}


# ---- glb io

def read_glb(path):
    data = open(path, 'rb').read()
    magic, version, _ = struct.unpack_from('<4sII', data, 0)
    assert magic == b'glTF' and version == 2, path
    json_len, json_type = struct.unpack_from('<II', data, 12)
    assert json_type == 0x4E4F534A
    gltf = json.loads(data[20:20 + json_len])
    bin_len, bin_type = struct.unpack_from('<II', data, 20 + json_len)
    assert bin_type == 0x004E4942
    start = 28 + json_len
    return gltf, data[start:start + bin_len]


def write_glb(path, gltf, binary):
    text = json.dumps(gltf, ensure_ascii=False, separators=(',', ':')).encode('utf-8')
    text += b' ' * (-len(text) % 4)
    binary = bytes(binary) + b'\0' * (-len(binary) % 4)
    total = 12 + 8 + len(text) + 8 + len(binary)
    with open(path, 'wb') as out:
        out.write(struct.pack('<4sII', b'glTF', 2, total))
        out.write(struct.pack('<II', len(text), 0x4E4F534A) + text)
        out.write(struct.pack('<II', len(binary), 0x004E4942) + binary)


def element_layout(accessor):
    count = COMPONENTS[accessor['type']]
    return COMPONENT_FORMAT[accessor['componentType']] * count, COMPONENT_BYTES[accessor['componentType']] * count


def read_accessor(gltf, binary, index):
    accessor = gltf['accessors'][index]
    assert 'sparse' not in accessor
    view = gltf['bufferViews'][accessor['bufferView']]
    fmt, size = element_layout(accessor)
    stride = view.get('byteStride', size)
    base = view.get('byteOffset', 0) + accessor.get('byteOffset', 0)
    return [struct.unpack_from('<' + fmt, binary, base + k * stride) for k in range(accessor['count'])]


# ---- rigid transforms: (translation, quaternion xyzw)

def qmul(a, b):
    ax, ay, az, aw = a
    bx, by, bz, bw = b
    return (aw * bx + ax * bw + ay * bz - az * by,
            aw * by - ax * bz + ay * bw + az * bx,
            aw * bz + ax * by - ay * bx + az * bw,
            aw * bw - ax * bx - ay * by - az * bz)


def qconj(q):
    return (-q[0], -q[1], -q[2], q[3])


def qnormalize(q):
    length = math.sqrt(sum(c * c for c in q))
    return tuple(c / length for c in q)


def cross(a, b):
    return (a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])


def qrot(q, v):
    u, w = q[:3], q[3]
    t = tuple(2 * c for c in cross(u, v))
    c = cross(u, t)
    return tuple(v[i] + w * t[i] + c[i] for i in range(3))


def add(a, b):
    return tuple(x + y for x, y in zip(a, b))


def sub(a, b):
    return tuple(x - y for x, y in zip(a, b))


def compose(a, b):
    return add(a[0], qrot(a[1], b[0])), qmul(a[1], b[1])


def inverse(a):
    q = qconj(a[1])
    return tuple(-c for c in qrot(q, a[0])), q


def apply(a, v):
    return add(a[0], qrot(a[1], v))


def angle_deg(q):
    return math.degrees(2 * math.acos(min(1.0, abs(qnormalize(q)[3]))))


def matrix(a):
    """Column-major 4x4 like glTF's inverseBindMatrices."""
    t, q = a
    cols = [qrot(q, axis) for axis in ((1, 0, 0), (0, 1, 0), (0, 0, 1))]
    return [*cols[0], 0, *cols[1], 0, *cols[2], 0, *t, 1]


def mat_apply(m, v):
    return tuple(m[r] * v[0] + m[4 + r] * v[1] + m[8 + r] * v[2] + m[12 + r] for r in range(3))


def mat_mul(a, b):
    return [sum(a[k * 4 + r] * b[c * 4 + k] for k in range(4)) for c in range(4) for r in range(4)]


# ---- scene helpers

def rest(node):
    assert node.get('scale', [1, 1, 1]) == [1, 1, 1] and 'matrix' not in node, node['name']
    return tuple(node.get('translation', (0, 0, 0))), tuple(node.get('rotation', (0, 0, 0, 1)))


def parents(gltf):
    out = {}
    for index, node in enumerate(gltf['nodes']):
        for child in node.get('children', []):
            out[child] = index
    return out


def world(gltf, parent_of, locals_, index):
    out = locals_[index]
    while index in parent_of:
        index = parent_of[index]
        out = compose(locals_[index], out)
    return out


def subtree(gltf, index):
    out = [index]
    for child in gltf['nodes'][index].get('children', []):
        out += subtree(gltf, child)
    return out


def node_index(gltf, name):
    found = [i for i, n in enumerate(gltf['nodes']) if n.get('name') == name]
    assert len(found) == 1, name
    return found[0]


def skinned_primitives(gltf):
    """The source holds only the blade, so every skinned primitive is the blade's (checked by the caller)."""
    meshes = [node['mesh'] for node in gltf['nodes'] if 'mesh' in node]
    # each primitive's data is replaced once, as it is baked
    assert len(meshes) == len(set(meshes)), 'a mesh used by two nodes'
    return [(gltf['skins'][node['skin']], primitive)
            for node in gltf['nodes'] if 'mesh' in node
            for primitive in gltf['meshes'][node['mesh']]['primitives']]


# ---- the rebuild

def build(src, out_path):
    gltf, binary = read_glb(src)
    parent_of = parents(gltf)
    grip, blade, root = (node_index(gltf, n) for n in (GRIP, BLADE, ROOT))
    assert parent_of[blade] == grip
    assert rest(gltf['nodes'][root]) == ((0, 0, 0), (0, 0, 0, 1))
    blade_rest = rest(gltf['nodes'][blade])
    rests = [rest(n) for n in gltf['nodes']]
    hold = (blade_rest[0], qnormalize(read_accessor(gltf, binary, hold_turn(gltf, blade))[0]))

    # the blade mesh baked into the new rest: every vertex on the blade's bones moves with the same rigid transform
    blade_joints = set(subtree(gltf, blade))
    locals_new = list(rests)
    locals_new[blade] = hold
    move = compose(world(gltf, parent_of, locals_new, blade), inverse(world(gltf, parent_of, rests, blade)))
    new_ibm = {}
    for skin in gltf['skins']:
        ibms = read_accessor(gltf, binary, skin['inverseBindMatrices'])
        for slot, joint in enumerate(skin['joints']):
            if joint not in blade_joints:
                continue
            expected = matrix(inverse(world(gltf, parent_of, rests, joint)))
            assert max(abs(a - b) for a, b in zip(ibms[slot], expected)) < 1e-4, gltf['nodes'][joint]['name']
            new_ibm[(id(skin), slot)] = matrix(inverse(world(gltf, parent_of, locals_new, joint)))

    out = Builder(gltf, binary)
    gltf['nodes'][blade]['rotation'] = list(hold[1])
    for skin in gltf['skins']:
        ibms = read_accessor(gltf, binary, skin['inverseBindMatrices'])
        ibms = [new_ibm.get((id(skin), slot), ibm) for slot, ibm in enumerate(ibms)]
        skin['inverseBindMatrices'] = out.floats(ibms, 'MAT4')
    for skin, primitive in skinned_primitives(gltf):
        attributes = primitive['attributes']
        joints = read_accessor(gltf, binary, attributes['JOINTS_0'])
        weights = read_accessor(gltf, binary, attributes['WEIGHTS_0'])
        for js, ws in zip(joints, weights):
            for j, w in zip(js, ws):
                assert w == 0 or skin['joints'][j] in blade_joints, 'a blade vertex follows a body bone'
        assert set(attributes) <= {'POSITION', 'NORMAL', 'TEXCOORD_0', 'JOINTS_0', 'WEIGHTS_0'}, attributes.keys()
        positions = [apply(move, p) for p in read_accessor(gltf, binary, attributes['POSITION'])]
        normals = [qrot(move[1], n) for n in read_accessor(gltf, binary, attributes['NORMAL'])]
        attributes['POSITION'] = out.floats(positions, 'VEC3', bounds=True, target=34962)
        attributes['NORMAL'] = out.floats(normals, 'VEC3', target=34962)

    report = write_takes(gltf, out, parent_of, locals_new, blade_joints)

    for mesh in gltf['meshes']:
        for primitive in mesh['primitives']:
            for key, index in primitive['attributes'].items():
                primitive['attributes'][key] = out.copy(index)
            if 'indices' in primitive:
                primitive['indices'] = out.copy(primitive['indices'])
    for skin in gltf['skins']:
        skin['inverseBindMatrices'] = out.copy(skin['inverseBindMatrices'])
    for image in gltf.get('images', []):
        if 'bufferView' in image:
            image['bufferView'] = out.copy_view(image['bufferView'])
    out.finish()
    gltf['asset']['generator'] = 'EntityStudioExamples tools/cinderfall/build_zuijin.py'
    write_glb(out_path, gltf, out.binary)

    print('hold = %s turn of ZuiJin, %.1f deg from its old rest'
          % (HOLD_CLIP, angle_deg(qmul(hold[1], qconj(blade_rest[1])))))
    for line in report:
        print('  %-15s %.2f s, goes %.2f' % line)


def hold_turn(gltf, blade):
    """The output accessor of the blade bone's turn in {HOLD_CLIP}."""
    anim = next(a for a in gltf['animations'] if a['name'] == HOLD_CLIP)
    channel = next(c for c in anim['channels'] if c['target'] == {'node': blade, 'path': 'rotation'})
    return anim['samplers'][channel['sampler']]['output']


def write_takes(gltf, out, parent_of, rests, blade_joints):
    """The takes of zuijin_moves.py in place of the asset's: every bone's turn, the hips' and the grip's place, and how
    far each goes on the root, played as root motion. Then those of zuijin_view.py, the arms alone."""
    import numpy as np
    from scipy.spatial.transform import Rotation

    import first_person
    import zuijin_moves
    import zuijin_view
    from blade_rig import FPS, Rig

    skin = gltf['skins'][next(n['skin'] for n in gltf['nodes'] if 'mesh' in n)]
    blade = node_index(gltf, BLADE)
    bones = sorted(skin['joints'])
    assert bones == list(range(len(bones))) and all(parent_of[i] < i for i in bones if i in parent_of), 'bones out of order'
    rig = Rig([gltf['nodes'][i]['name'] for i in bones], [parent_of.get(i, -1) for i in bones],
              [rests[i][0] for i in bones], [rests[i][1] for i in bones])
    body = [i for i in bones if i not in blade_joints]
    moved = {node_index(gltf, name) for name in ('hips', GRIP)}
    root = node_index(gltf, ROOT)
    gltf['animations'], report = [], []

    def write(name, times, channels):
        clock = out.floats([(t,) for t in times], 'SCALAR', bounds=True)
        anim = {'name': name, 'samplers': [], 'channels': []}
        for (node, path), values in channels.items():
            anim['channels'].append({'sampler': len(anim['samplers']), 'target': {'node': node, 'path': path}})
            anim['samplers'].append({'input': out.copy(clock), 'output': out.copy(values), 'interpolation': 'LINEAR'})
        gltf['animations'].append(anim)

    for take in zuijin_moves.takes():
        frames = round(take.seconds * FPS)
        times = [take.seconds * k / frames for k in range(frames + 1)]
        places, turns, ways = [], [], []
        for t in times:
            at, turn, ahead = rig.frame(take, t)
            back = [turn[parent_of[i]].T if i in parent_of else np.eye(3) for i in bones]
            places.append([back[i] @ (at[i] - at[parent_of[i]]) if i in parent_of else at[i] for i in bones])
            turns.append(Rotation.from_matrix([back[i] @ turn[i] for i in bones]).as_quat())
            ways.append((0.0, 0.0, ahead))
        places, turns = np.array(places), np.array(turns)
        channels = {}
        for i in body:
            if i == root:
                continue
            q = turns[:, i]
            for k in range(1, len(q)):
                if q[k] @ q[k - 1] < 0:
                    q[k] = -q[k]
            channels[(i, 'rotation')] = out.floats(q.tolist(), 'VEC4')
            if i in moved:
                channels[(i, 'translation')] = out.floats(places[:, i].tolist(), 'VEC3')
            else:
                drift = np.abs(places[:, i] - rests[i][0]).max()
                assert drift < 1e-6, (take.name, gltf['nodes'][i]['name'], drift)
        assert np.abs(places[:, blade] - rests[blade][0]).max() < 1e-6
        assert np.abs(np.abs(turns[:, blade] @ np.array(rests[blade][1])) - 1).max() < 1e-6, 'the blade turned in the grip'
        if ways[-1][2]:
            channels[(root, 'translation')] = out.floats(ways, 'VEC3')
        write(take.name, times, channels)
        report.append((take.name, take.seconds, ways[-1][2]))
    for take in zuijin_view.takes():
        tracks = first_person.tracks(rig, take, FPS)
        frames = len(next(iter(tracks.values()))) - 1
        write(take.name, [take.seconds * k / frames for k in range(frames + 1)],
              {(node_index(gltf, name), path): out.floats(values, 'VEC4' if path == 'rotation' else 'VEC3')
               for (name, path), values in tracks.items()})
        report.append((take.name, take.seconds, 0.0))
    return report


class Builder:
    """Collects the accessors and views the new file keeps into a fresh buffer: originals by index, new data by
    marker. New data gets a negative index until finish() renumbers everything."""

    def __init__(self, gltf, binary):
        self.gltf, self.source = gltf, binary
        self.binary = bytearray()
        self.views, self.accessors = [], []
        self.accessor_map, self.view_map, self.pending = {}, {}, []

    def _view(self, data, target=None):
        self.binary += b'\0' * (-len(self.binary) % 4)
        view = {'buffer': 0, 'byteOffset': len(self.binary), 'byteLength': len(data)}
        if target is not None:
            view['target'] = target
        self.binary += data
        self.views.append(view)
        return len(self.views) - 1

    def floats(self, rows, kind, bounds=False, target=None):
        """New float data; returns a marker for copy()."""
        accessor = {'componentType': FLOAT, 'type': kind, 'count': len(rows)}
        if bounds:
            accessor['min'] = [min(r[i] for r in rows) for i in range(COMPONENTS[kind])]
            accessor['max'] = [max(r[i] for r in rows) for i in range(COMPONENTS[kind])]
        data = b''.join(struct.pack('<' + 'f' * COMPONENTS[kind], *r) for r in rows)
        self.pending.append((accessor, data, target))
        return -len(self.pending)

    def copy(self, index):
        if index in self.accessor_map:
            return self.accessor_map[index]
        if index < 0:
            accessor, data, target = self.pending[-index - 1]
            accessor = dict(accessor)
        else:
            accessor = dict(self.gltf['accessors'][index])
            view = self.gltf['bufferViews'][accessor.pop('bufferView')]
            accessor.pop('byteOffset', None)
            fmt, size = element_layout(accessor)
            stride = view.get('byteStride', size)
            base = view.get('byteOffset', 0) + self.gltf['accessors'][index].get('byteOffset', 0)
            data = b''.join(self.source[base + k * stride:base + k * stride + size] for k in range(accessor['count']))
            target = view.get('target')
        accessor['bufferView'] = self._view(data, target)
        self.accessors.append(accessor)
        self.accessor_map[index] = len(self.accessors) - 1
        return self.accessor_map[index]

    def copy_view(self, index):
        if index not in self.view_map:
            view = self.gltf['bufferViews'][index]
            start = view.get('byteOffset', 0)
            self.view_map[index] = self._view(self.source[start:start + view['byteLength']])
        return self.view_map[index]

    def finish(self):
        self.gltf['accessors'], self.gltf['bufferViews'] = self.accessors, self.views
        self.gltf['buffers'] = [{'byteLength': len(self.binary)}]


# ---- check: the blade at rest is where the asset has it at the hold

def check(src, built):
    poses = []
    for path in (src, built):
        gltf, binary = read_glb(path)
        locals_ = [rest(n) for n in gltf['nodes']]
        blade = node_index(gltf, BLADE)
        if path == src:
            locals_[blade] = (locals_[blade][0], qnormalize(read_accessor(gltf, binary, hold_turn(gltf, blade))[0]))
        poses.append(skinned(gltf, binary, locals_))
    worst = max(math.dist(p, q) for p, q in zip(*poses))
    print('largest blade vertex drift at the hold: %.2e blocks' % worst)
    assert worst < 1e-4


_samples = {}


def skinned(gltf, binary, locals_):
    """Positions of a spread of blade vertices (every 25th) under the given local pose."""
    key = id(gltf)
    if key not in _samples:
        node = next(n for n in gltf['nodes'] if 'mesh' in n and gltf['meshes'][n['mesh']]['name'] == 'ZuiJin_Geo')
        skin = gltf['skins'][node['skin']]
        primitive = gltf['meshes'][node['mesh']]['primitives'][0]
        positions = read_accessor(gltf, binary, primitive['attributes']['POSITION'])
        joints = read_accessor(gltf, binary, primitive['attributes']['JOINTS_0'])
        weights = read_accessor(gltf, binary, primitive['attributes']['WEIGHTS_0'])
        ibms = read_accessor(gltf, binary, skin['inverseBindMatrices'])
        picks = range(0, len(positions), 25)
        _samples[key] = (skin, ibms, [(positions[i], joints[i], weights[i]) for i in picks], parents(gltf))
    skin, ibms, picks, parent_of = _samples[key]
    joint_mats = {}
    out = []
    for position, joints, weights in picks:
        p = [0.0, 0.0, 0.0]
        for j, w in zip(joints, weights):
            if w == 0:
                continue
            if j not in joint_mats:
                joint_mats[j] = mat_mul(matrix(world(gltf, parent_of, locals_, skin['joints'][j])), list(ibms[j]))
            moved = mat_apply(joint_mats[j], position)
            p = [p[i] + w * moved[i] for i in range(3)]
        out.append(tuple(p))
    return out


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf-8')
    source, target = sys.argv[1:3]
    build(source, target)
    check(source, target)
