"""Copies the art's effects, the blade ZuiJin's, the bow XingQi's or the dragon's, into the Cinderfall example's namespace.

python tools/cinderfall/import_fxpack.py <pack.fxpack> <assets/es_examples_cinderfall>

    Zuijin.fxpack                         the blade's, namespace zuijin
    Dreadmaw.fxpack                       the dragon's, namespace dreadmaw
    XingQi_VFX01/XingQi.fxpack            the bow's charged shot, namespace xingqi
    XingQi_Quick01/XingQi-Quick.fxpack    its quick shots, xqquick
    XingQi_Hunt02/Hunt.fxpack             its homing arrows, xqseek
    XingQi_Ultimate08/Skyfall.fxpack      its rain of arrows, xqpulse

A pack is a resource pack zip of one namespace, <pack> below. Each kind of file goes under a folder of that name, or of
the one FOLDERS has for it, in the example's namespace:

    assets/<pack>/fx/X.fx                    -> fx/<pack>/X.fx                     (es_examples_cinderfall:<pack>/X)
    assets/<pack>/shader_graph/X             -> shader_graph/<pack>/X
    assets/<pack>/textures/fx/X, textures/X  -> textures/fx/<pack>/X
    assets/<pack>/models/X                   -> models/<pack>/X

The effects name the other files by location ("<pack>:textures/fx/X.png", "<pack>:models/X.obj") or by path
("file(assets/<pack>/shader_graph/X)"); those strings are rewritten to the new places, the path as
"file(./ldlib2/assets/es_examples_cinderfall/shader_graph/<pack>/X)". An effect is gzipped NBT and a
string's length is written before it, so the file is read and written again as NBT rather than patched in place. The
only other changes are GPU instancing, turned on for the graphs in OBJECT_SPACE_GRAPHS, the depth test, off for the
parts in DRAWN_OVER, the colours of OUT_OF_A_GATE, and the pictures of the packs in TURNING_ALONE that turn on their quad.
Anything that still names the pack afterwards stops the script.

An effect the art has for one side only is made for the other too, mirrored left to right with its meshes (MIRRORED).
"""
import gzip, io, struct, sys, zipfile
from pathlib import Path

NS = 'es_examples_cinderfall'


# The packs whose pictures that turn on their quad are drawn once: the bow's.
TURNING_ALONE = {'xingqi', 'xqquick', 'xqseek', 'xqpulse'}
# The folder of a pack whose own name says little.
FOLDERS = {'xingqi': 'xingqi/bow', 'xqquick': 'xingqi/quick', 'xqseek': 'xingqi/hunt', 'xqpulse': 'xingqi/rain'}


def folders(pack):
    folder = FOLDERS.get(pack, pack)
    return [
        ('assets/%s/fx/' % pack, 'fx/%s/' % folder),
        ('assets/%s/shader_graph/' % pack, 'shader_graph/%s/' % folder),
        ('assets/%s/textures/fx/' % pack, 'textures/fx/%s/' % folder),
        ('assets/%s/textures/' % pack, 'textures/fx/%s/' % folder),
        ('assets/%s/models/' % pack, 'models/%s/' % folder),
    ]


def references(pack):
    folder = FOLDERS.get(pack, pack)
    return [
        ('%s:textures/fx/' % pack, '%s:textures/fx/%s/' % (NS, folder)),
        ('%s:textures/' % pack, '%s:textures/fx/%s/' % (NS, folder)),
        ('%s:models/' % pack, '%s:models/%s/' % (NS, folder)),
        # spelled ./ldlib2/assets/<namespace>/, as a reference into a namespace is: in a dev run the namespace is mounted
        # on its source folder and file(assets/...) does not reach it, so the graph is missing and the effect draws
        # whatever texture is bound, the block atlas
        ('file(assets/%s/shader_graph/' % pack, 'file(./ldlib2/assets/%s/shader_graph/%s/' % (NS, folder)),
        # a portal's group: a name two emitters share, of all effects there are
        ('%s_' % pack, '%s_%s_' % (NS, folder.replace('/', '_'))),
    ]


# Graphs that read a mesh's own coordinates. Photon only has those when the mesh is drawn instanced; otherwise the graph
# is given the position relative to the camera, and the dash's shade is dissolved or not depending on where one looks from.
OBJECT_SPACE_GRAPHS = [b'dash_ghost.shader_graph']

# By pack: the effect to make, and the one it is the mirror image of.
MIRRORED = {'dreadmaw': {'claw_r': 'claw_l'}}

# By pack and effect: the parts drawn over whatever stands before them. A hit's flash faces the camera with its middle
# on the skin it struck, so half of it is inside the body and the body hid that half. Not its debris, which falls on
# behind legs and below the ground.
DRAWN_OVER = {'zuijin': {
    'hit': ('Incision / black lacquer', 'Contact light', 'Hot point', 'Anamorphic', 'Leading needles', 'Backscatter',
            'Crown'),
    'heavy_hit': ('01 / Inrush and pressure', '02 / Ember fault', '03 / Ink fan', 'Ivory flash', 'Hot sliver',
                  'Pressure spray', 'Kickback', 'Shear', 'Afterburn 0', 'Afterburn 1'),
}}


# ---- NBT, kept as read: names and strings as their bytes, numbers as their bytes

# By pack and effect: the emitters told through their colour's green how much of them is out of a gate they come down
# through, and how much that is, by the emitter's own ticks. The art's own player writes it every frame from where the
# spear is; its way down is always the same, so here it is part of their colour over their lifetime.
def spear_out(tick):
    height = (12.4 - 5.61 * (1 - (1 - min(tick / 24, 1)) ** 2)) * (1 - max(0, min((tick - 24) / 7, 1)) ** 3)
    return max(0, min((12.4 - height) / 10.4, 1))


OUT_OF_A_GATE = {'xqpulse': {'judgement': ({'spear', 'spear_inner'}, 31, spear_out)}}


def read_exact(f, n):
    data = f.read(n)
    if len(data) != n:
        raise EOFError('the NBT ends early')
    return data


def read_name(f):
    return read_exact(f, struct.unpack('>H', read_exact(f, 2))[0])


def read_payload(f, kind):
    fixed = {1: 1, 2: 2, 3: 4, 4: 8, 5: 4, 6: 8}
    if kind in fixed:
        return read_exact(f, fixed[kind])
    if kind == 7:
        n = struct.unpack('>i', read_exact(f, 4))[0]
        return read_exact(f, n)
    if kind == 8:
        return read_name(f)
    if kind == 9:
        element = read_exact(f, 1)[0]
        n = struct.unpack('>i', read_exact(f, 4))[0]
        return element, [read_payload(f, element) for _ in range(n)]
    if kind == 10:
        entries = []
        while True:
            child = read_exact(f, 1)[0]
            if child == 0:
                return entries
            entries.append((child, read_name(f), read_payload(f, child)))
    if kind == 11:
        n = struct.unpack('>i', read_exact(f, 4))[0]
        return n, read_exact(f, 4 * n)
    if kind == 12:
        n = struct.unpack('>i', read_exact(f, 4))[0]
        return n, read_exact(f, 8 * n)
    raise ValueError('unknown NBT tag %d' % kind)


def write_payload(out, kind, value):
    if kind in (1, 2, 3, 4, 5, 6):
        out.write(value)
    elif kind == 7:
        out.write(struct.pack('>i', len(value)) + value)
    elif kind == 8:
        out.write(struct.pack('>H', len(value)) + value)
    elif kind == 9:
        element, items = value
        out.write(bytes([element]) + struct.pack('>i', len(items)))
        for item in items:
            write_payload(out, element, item)
    elif kind == 10:
        for child, name, payload in value:
            out.write(bytes([child]) + struct.pack('>H', len(name)) + name)
            write_payload(out, child, payload)
        out.write(b'\0')
    elif kind in (11, 12):
        n, data = value
        out.write(struct.pack('>i', n) + data)


def rewrite(kind, value, refs, changed):
    """The payload with every string that names the pack's files pointed at the new places, as refs says."""
    if kind == 8:
        text = value.decode('utf-8')
        for old, new in refs:
            if text.startswith(old):
                changed.append(text)
                return (new + text[len(old):]).encode('utf-8')
        return value
    if kind == 9:
        element, items = value
        return element, [rewrite(element, item, refs, changed) for item in items]
    if kind == 10:
        return [(child, name, rewrite(child, payload, refs, changed)) for child, name, payload in value]
    return value


def draw_instanced(kind, value, graph):
    """The payload with GPU instancing on wherever a renderer draws with the graph, and how many it was turned on for."""
    if kind == 9:
        element, items = value
        done = [draw_instanced(element, item, graph) for item in items]
        return (element, [item for item, _ in done]), sum(n for _, n in done)
    if kind != 10:
        return value, 0
    names = [name for _, name, _ in value]
    if b'useGPUInstance' in names and any(graph in s for s in strings(kind, value)):
        return [(child, name, b'\1' if name == b'useGPUInstance' else payload) for child, name, payload in value], 1
    entries, total = [], 0
    for child, name, payload in value:
        payload, n = draw_instanced(child, payload, graph)
        entries.append((child, name, payload))
        total += n
    return entries, total


def without_depth_test(kind, value):
    """A renderer's settings with the depth test of each material off."""
    if kind == 9:
        return value[0], [without_depth_test(value[0], item) for item in value[1]]
    if kind != 10:
        return value
    settings = children(value)
    if b'depthTest' in settings:
        if settings[b'renderStateSource'][1] != b'CUSTOM':
            raise ValueError('the depth test is the material\'s own')
        return [(child, name, b'\0' if name == b'depthTest' else payload) for child, name, payload in value]
    return [(child, name, without_depth_test(child, payload)) for child, name, payload in value]


def turning_alone(kind, value):
    """The payload with every picture that turns on its quad drawn once, and how many were not: a picture that repeats
    comes round into the quad's corners a second time as it turns."""
    if kind == 9:
        done = [turning_alone(value[0], item) for item in value[1]]
        return (value[0], [item for item, _ in done]), sum(n for _, n in done)
    if kind != 10:
        return value, 0
    parts = children(value)
    if (b'rotationSpeed' in parts and struct.unpack('>f', parts[b'rotationSpeed'][1])[0] != 0
            and parts[b'uvSource'][1] == b'MESH' and parts[b'polar'][1] == b'\0'
            and parts[b'tiling'][1] == (5, [struct.pack('>f', 1)] * 2)
            and parts[b'scroll'][1] == (5, [struct.pack('>f', 0)] * 2)
            and parts[b'wrapU'][1] == parts[b'wrapV'][1] == b'REPEAT'):
        return [(child, name, b'CLIP' if name in (b'wrapU', b'wrapV') else payload)
                for child, name, payload in value], 1
    entries, total = [], 0
    for child, name, payload in value:
        payload, n = turning_alone(child, payload)
        entries.append((child, name, payload))
        total += n
    return entries, total


def draw_over(root, emitters):
    """The effect with the emitters of these names drawn over everything."""
    left = {name.encode() for name in emitters}

    def walk(kind, value):
        if kind == 9:
            return value[0], [walk(value[0], item) for item in value[1]]
        if kind != 10:
            return value
        parts = children(value)
        if b'config' in parts and parts.get(b'name', (8, b''))[1] in left:
            left.discard(parts[b'name'][1])
            return [(child, name, payload if name != b'config' else
                     [(c, n, without_depth_test(c, v) if n == b'renderer' else v) for c, n, v in payload])
                    for child, name, payload in value]
        return [(child, name, walk(child, payload)) for child, name, payload in value]

    root = walk(10, root)
    if left:
        raise ValueError('no emitters named %s' % sorted(left))
    return root


def out_of_a_gate(root, emitters, lasts, out):
    """The emitters' colour over their lifetime, white until lasts ticks in, with its green what out says."""
    done = set()

    def floats(items):
        return 5, [struct.pack('>f', item) for item in items]

    def keyed(config):
        fields = children(config)
        life = number(fields[b'startLifetime'][1])
        ticks = sorted(set(range(0, lasts, 3)) | set(range(24, lasts + 1)))

        def gradient(kind, value):
            if kind == 10:
                return [(c, n, floats(keys([struct.unpack('>f', i)[0] for i in v[1]])) if n == b'rgb' else
                         gradient(c, v)) for c, n, v in value]
            return value

        def keys(rgb):
            old = [rgb[i:i + 4] for i in range(0, len(rgb), 4)]
            after = [key for key in old if key[0] * life > lasts + .01]
            if any(key[1:] != [1, 1, 1] for key in old if key not in after):
                raise ValueError('the emitter is coloured otherwise than it was: %s' % old)
            made = [[tick / life, 1, out(tick), 1] for tick in ticks] + after
            return [channel for key in made for channel in key]

        return [(c, n, gradient(c, v) if n == b'colorOverLifetime' else v) for c, n, v in config]

    def walk(kind, value):
        if kind == 9:
            return value[0], [walk(value[0], item) for item in value[1]]
        if kind != 10:
            return value
        name = children(value).get(b'name', (0, b''))
        if name[0] == 8 and name[1].decode('utf-8') in emitters and b'config' in children(value):
            done.add(name[1].decode('utf-8'))
            return [(c, n, keyed(v) if n == b'config' else v) for c, n, v in value]
        return [(c, n, walk(c, v)) for c, n, v in value]

    root = walk(10, root)
    if done != emitters:
        raise ValueError('no emitter named %s' % (emitters - done))
    return root


def strings(kind, value):
    if kind == 8:
        yield value
    elif kind == 9:
        for item in value[1]:
            yield from strings(value[0], item)
    elif kind == 10:
        for child, name, payload in value:
            yield name
            yield from strings(child, payload)


# ---- the mirror image of an effect

def children(compound):
    return {name: (child, payload) for child, name, payload in compound}


def constant(payload):
    return children(payload)[b'type'][1] == b'constant'


def number(payload):
    """The value of a constant setting, {type: constant, data: {number: n}}."""
    if not constant(payload):
        raise ValueError('a setting to mirror is not a constant')
    child, value = children(children(payload)[b'data'][1])[b'number']
    return struct.unpack({3: '>i', 5: '>f', 6: '>d'}[child], value)[0]


def negated(payload, axes):
    """A list of three constants with the ones at axes negated."""
    element, items = payload
    done = []
    for axis, item in enumerate(items):
        if axis in axes and number(item) != 0:
            item = [(child, name, value if name != b'data' else
                     [(5, b'number', struct.pack('>f', -number(item)))]) for child, name, value in item]
        done.append(item)
    return element, done


def flipped(payload, axes):
    """A list of floats with the ones at axes negated."""
    element, items = payload
    if element != 5:
        raise ValueError('a vector to mirror is not floats')
    return element, [struct.pack('>f', -struct.unpack('>f', item)[0]) if axis in axes else item
                     for axis, item in enumerate(items)]


def mirror_config(config):
    """The emitter's settings mirrored: its shape's place and turn. Any other setting with a side to it stops the script."""
    done = []
    for child, name, value in config:
        if name in (b'velocityOverLifetime', b'forceOverLifetime', b'noise', b'inheritVelocity') \
                and children(value).get(b'_enable', (1, b'\0'))[1] != b'\0':
            raise ValueError('no mirroring of ' + name.decode())
        # debris starts turned at random, which a mirror leaves as it is
        if name == b'startRotation' and any(constant(item) and number(item) != 0 for item in value[1]):
            raise ValueError('no mirroring of startRotation')
        if name == b'shape':
            value = [(c, n, negated(v, (0,)) if n == b'position' else negated(v, (1, 2)) if n == b'rotation' else v)
                     for c, n, v in value]
        done.append((child, name, value))
    return done


def mirror_fx(root, models):
    """The effect seen in a mirror, left and right changed over. The meshes it draws are added to models: the name of the
    mirrored one by the name of the one it was."""
    def emitter(value):
        done = []
        for child, name, payload in value:
            if name == b'transform':
                payload = [(c, n, flipped(v, (0,)) if n == b'localPosition' else
                            flipped(v, (1, 2)) if n == b'localRotation' else v) for c, n, v in payload]
            elif name == b'config':
                payload = mirror_meshes(10, mirror_config(payload))
            done.append((child, name, payload))
        return done

    def mirror_meshes(kind, value):
        if kind == 8 and value.endswith(b'.obj'):
            mirrored = value[:-len(b'.obj')] + b'_mirrored.obj'
            models[value.decode()] = mirrored.decode()
            return mirrored
        if kind == 9:
            return value[0], [mirror_meshes(value[0], item) for item in value[1]]
        if kind == 10:
            return [(child, name, mirror_meshes(child, payload)) for child, name, payload in value]
        return value

    def walk(kind, value):
        if kind == 9:
            return value[0], [walk(value[0], item) for item in value[1]]
        if kind != 10:
            return value
        if b'transform' in children(value):
            return emitter(value)
        return [(child, name, walk(child, payload)) for child, name, payload in value]

    return walk(10, root)


def mirror_obj(data):
    """A mesh mirrored across x = 0, its faces wound the other way round so that they keep their outer side."""
    lines = []
    for line in data.decode('utf-8').splitlines():
        parts = line.split()
        if parts and parts[0] in ('v', 'vn'):
            parts[1] = parts[1][1:] if parts[1].startswith('-') else '-' + parts[1]
        elif parts and parts[0] == 'f':
            parts[1:] = parts[:0:-1]
        lines.append(' '.join(parts))
    return ('\n'.join(lines) + '\n').encode('utf-8')


# ---- the pack

def read_fx(data):
    f = io.BytesIO(gzip.decompress(data))
    kind = read_exact(f, 1)[0]
    root_name = read_name(f)
    root = read_payload(f, kind)
    if kind != 10 or f.read(1):
        raise ValueError('not one NBT compound')
    return root_name, root


def write_fx(root_name, root):
    out = io.BytesIO()
    out.write(bytes([10]) + struct.pack('>H', len(root_name)) + root_name)
    write_payload(out, 10, root)
    # mtime 0: the same pack makes the same bytes
    return gzip.compress(out.getvalue(), mtime=0)


def rewrite_fx(root, pack, changed):
    root = rewrite(10, root, references(pack), changed)
    left = [s for s in strings(10, root) if pack.encode() in s and NS.encode() not in s]
    if left:
        raise ValueError('still names %s: %s' % (pack, left[:5]))
    for graph in OBJECT_SPACE_GRAPHS:
        root, _ = draw_instanced(10, root, graph)
    return root


def place(name, pack):
    for old, new in folders(pack):
        if name.startswith(old):
            return new + name[len(old):]
    return None


def namespace(names):
    found = {name.split('/')[1] for name in names if name.startswith('assets/') and name.count('/') > 1}
    if len(found) != 1:
        raise ValueError('not a pack of one namespace: %s' % sorted(found))
    return found.pop()


def main(file, target):
    target = Path(target)
    copied, changed = 0, []

    def write(dest, data):
        nonlocal copied
        out = target / dest
        out.parent.mkdir(parents=True, exist_ok=True)
        out.write_bytes(data)
        copied += 1

    with zipfile.ZipFile(file) as zf:
        pack = namespace(zf.namelist())
        for info in zf.infolist():
            if info.is_dir() or info.filename == 'pack.mcmeta':
                continue
            dest = place(info.filename, pack)
            if dest is None:
                raise ValueError('the pack has a file this script does not place: ' + info.filename)
            data = zf.read(info)
            if dest.endswith('.fx'):
                name, root = read_fx(data)
                root = draw_over(root, DRAWN_OVER.get(pack, {}).get(Path(dest).stem, ()))
                if Path(dest).stem in OUT_OF_A_GATE.get(pack, {}):
                    root = out_of_a_gate(root, *OUT_OF_A_GATE[pack][Path(dest).stem])
                if pack in TURNING_ALONE:
                    root, turned = turning_alone(10, root)
                    if turned:
                        print('%s: %d pictures turn alone' % (dest, turned))
                data = write_fx(name, rewrite_fx(root, pack, changed))
            elif pack.encode() in data:
                raise ValueError('%s names %s and is not an effect' % (info.filename, pack))
            write(dest, data)
        for made, original in MIRRORED.get(pack, {}).items():
            models = {}
            name, root = read_fx(zf.read('assets/%s/fx/%s.fx' % (pack, original)))
            write('fx/%s/%s.fx' % (pack, made), write_fx(name, rewrite_fx(mirror_fx(root, models), pack, changed)))
            for model, mirrored in models.items():
                path = 'assets/%s/%s' % (pack, model.split(':', 1)[1])
                write(place('assets/%s/%s' % (pack, mirrored.split(':', 1)[1]), pack), mirror_obj(zf.read(path)))
    print('%s: wrote %d files, pointed %d references at %s' % (pack, copied, len(changed), NS))


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf-8')
    main(sys.argv[1], sys.argv[2])
