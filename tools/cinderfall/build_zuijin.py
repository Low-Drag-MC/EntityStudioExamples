"""Builds the blade ZuiJin for the Cinderfall example from the asset's in-place file and its motion sheet.

python tools/cinderfall/build_zuijin.py <ZuiJin_Overlay.glb> <motion.json> <out.glb>

The asset turns the blade with its own bone ZuiJin (about 179 degrees from its rest in the idle, run and walk clips).
Animation layers run on es:player's skeleton and a worn prefab only follows the bones es:player has, so those turns
would be lost and the blade would flip whenever a clip from the blade is not the one playing. Here the turn moves to
grip_r (an es:player bone, at its bind pose in every es:player clip): ZuiJin gets a fixed rest = its angle at the
first frame of zj_idle (the hold), and grip_r carries the rest of the turn plus the translation that keeps ZuiJin's
pivot where it was. The blade mesh is baked into the new rest so rest and bind stay the same.

The asset's clips are in place and its sheet lists how far each one moves along +Z. One-shots get that as root
translation (played as root motion); loops stay in place because the movement layers move the player themselves.

Last the one take the art has none for is added (zuijin_moves.py).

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

def build(src, sheet_path, out_path):
    gltf, binary = read_glb(src)
    sheet = json.load(open(sheet_path, encoding='utf-8'))['actions']
    parent_of = parents(gltf)
    grip, blade, root = (node_index(gltf, n) for n in (GRIP, BLADE, ROOT))
    assert parent_of[blade] == grip
    assert rest(gltf['nodes'][root]) == ((0, 0, 0), (0, 0, 0, 1))
    grip_rest, blade_rest = rest(gltf['nodes'][grip]), rest(gltf['nodes'][blade])
    rests = [rest(n) for n in gltf['nodes']]

    channels = {}
    for anim in gltf['animations']:
        found = {}
        for channel in anim['channels']:
            sampler = anim['samplers'][channel['sampler']]
            assert sampler.get('interpolation', 'LINEAR') == 'LINEAR'
            assert channel['target']['path'] in ('translation', 'rotation'), channel['target']['path']
            found[(channel['target']['node'], channel['target']['path'])] = (sampler['input'], sampler['output'])
        channels[anim['name']] = found
        assert (blade, 'translation') not in found and (grip, 'rotation') not in found
        assert (grip, 'translation') not in found and (root, 'translation') not in found

    _, hold_output = channels[HOLD_CLIP][(blade, 'rotation')]
    hold = (blade_rest[0], qnormalize(read_accessor(gltf, binary, hold_output)[0]))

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

    report = []
    for anim in gltf['animations']:
        name, found = anim['name'], channels[anim['name']]
        times_index, turns_index = found.pop((blade, 'rotation'))
        turns = [qnormalize(q) for q in read_accessor(gltf, binary, turns_index)]
        grip_t, grip_q, previous, widest = [], [], None, 0.0
        for turn in turns:
            q_rel = qmul(turn, qconj(hold[1]))
            t, q = compose(grip_rest, (sub(blade_rest[0], qrot(q_rel, blade_rest[0])), q_rel))
            q = qnormalize(q)
            if previous is not None and sum(a * b for a, b in zip(q, previous)) < 0:
                q = tuple(-c for c in q)
            previous = q
            grip_t.append(t)
            grip_q.append(q)
            widest = max(widest, angle_deg(q_rel))
        found[(grip, 'translation')] = (times_index, out.floats(grip_t, 'VEC3'))
        found[(grip, 'rotation')] = (times_index, out.floats(grip_q, 'VEC4'))

        entry = sheet[name]
        travel = 0.0
        if not entry['loop'] and entry['travel'] > 0:
            samples = entry['samplesZ']
            assert len(samples) == len(turns), name
            found[(root, 'translation')] = (times_index, out.floats([(0.0, 0.0, z) for z in samples], 'VEC3'))
            travel = samples[-1]

        anim['samplers'], anim['channels'] = [], []
        for (node, path), (times, values) in found.items():
            anim['channels'].append({'sampler': len(anim['samplers']), 'target': {'node': node, 'path': path}})
            anim['samplers'].append({'input': out.copy(times), 'output': out.copy(values), 'interpolation': 'LINEAR'})
        report.append((name, len(turns), widest, travel))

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
    for name, keys, widest, travel in report:
        print('  %-15s keys %4d  grip_r turns up to %6.1f deg  root travel %.3f' % (name, keys, widest, travel))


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


# ---- check: every blade vertex lands where it did, every frame, every clip (root left out: the source is in place)

def check(src, built):
    a, a_bin = read_glb(src)
    b, b_bin = read_glb(built)
    worst = 0.0
    for anim_a in a['animations']:
        anim_b = next(x for x in b['animations'] if x['name'] == anim_a['name'])
        poses = []
        for gltf, binary, anim in ((a, a_bin, anim_a), (b, b_bin, anim_b)):
            rests = [rest(n) for n in gltf['nodes']]
            tracks, keys = {}, None
            for channel in anim['channels']:
                sampler = anim['samplers'][channel['sampler']]
                values = read_accessor(gltf, binary, sampler['output'])
                keys = len(values) if keys is None else keys
                assert keys == len(values)
                tracks[(channel['target']['node'], channel['target']['path'])] = values
            poses.append((gltf, binary, rests, tracks, keys))
        assert poses[0][4] == poses[1][4]
        for k in range(poses[0][4]):
            points = []
            for gltf, binary, rests, tracks, _ in poses:
                locals_ = list(rests)
                for (node, path), values in tracks.items():
                    if gltf['nodes'][node]['name'] == ROOT:
                        continue
                    t, q = locals_[node]
                    assert path in ('translation', 'rotation'), path
                    locals_[node] = (tuple(values[k]), q) if path == 'translation' else (t, tuple(values[k]))
                points.append(skinned(gltf, binary, locals_))
            for p, q in zip(*points):
                worst = max(worst, math.dist(p, q))
    print('largest blade vertex drift over every frame: %.2e blocks' % worst)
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
    source, motion, target = sys.argv[1:4]
    build(source, motion, target)
    check(source, target)
    from zuijin_moves import add_moves
    add_moves(target)
