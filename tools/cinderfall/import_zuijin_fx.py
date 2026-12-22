"""Copies the blade ZuiJin's effects into the Cinderfall example's namespace.

python tools/cinderfall/import_zuijin_fx.py <Zuijin.fxpack> <assets/es_examples_cinderfall>

The pack is a resource pack zip whose namespace is zuijin. Each kind of file goes under a zuijin folder of its own in the
example's namespace, which later holds the dragon's effects too:

    assets/zuijin/fx/X.fx                    -> fx/zuijin/X.fx                     (es_examples_cinderfall:zuijin/X)
    assets/zuijin/shader_graph/X             -> shader_graph/zuijin/X
    assets/zuijin/textures/fx/X              -> textures/fx/zuijin/X
    assets/zuijin/models/X                   -> models/zuijin/X

The effects name the other files by location ("zuijin:textures/fx/X.png", "zuijin:models/X.obj") or by path
("file(assets/zuijin/shader_graph/X)"); those strings are rewritten to the new places, the path as
"file(./ldlib2/assets/es_examples_cinderfall/shader_graph/zuijin/X)". An effect is gzipped NBT and a
string's length is written before it, so the file is read and written again as NBT rather than patched in place. The
only other change is GPU instancing, turned on for the graphs in OBJECT_SPACE_GRAPHS. Anything that still names zuijin
afterwards stops the script.
"""
import gzip, io, struct, sys, zipfile
from pathlib import Path

NS = 'es_examples_cinderfall'
FOLDERS = [
    ('assets/zuijin/fx/', 'fx/zuijin/'),
    ('assets/zuijin/shader_graph/', 'shader_graph/zuijin/'),
    ('assets/zuijin/textures/fx/', 'textures/fx/zuijin/'),
    ('assets/zuijin/models/', 'models/zuijin/'),
]
REFERENCES = [
    ('zuijin:textures/fx/', NS + ':textures/fx/zuijin/'),
    ('zuijin:models/', NS + ':models/zuijin/'),
    # spelled ./ldlib2/assets/<namespace>/, as a reference into a namespace is: in a dev run the namespace is mounted on
    # its source folder and file(assets/...) does not reach it, so the graph is missing and the effect draws whatever
    # texture is bound, the block atlas
    ('file(assets/zuijin/shader_graph/', 'file(./ldlib2/assets/' + NS + '/shader_graph/zuijin/'),
]

# Graphs that read a mesh's own coordinates. Photon only has those when the mesh is drawn instanced; otherwise the graph
# is given the position relative to the camera, and the dash's shade is dissolved or not depending on where one looks from.
OBJECT_SPACE_GRAPHS = [b'dash_ghost.shader_graph']


# ---- NBT, kept as read: names and strings as their bytes, numbers as their bytes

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


def rewrite(kind, value, changed):
    """The payload with every string that names the pack's files pointed at the new places."""
    if kind == 8:
        text = value.decode('utf-8')
        for old, new in REFERENCES:
            if text.startswith(old):
                changed.append(text)
                return (new + text[len(old):]).encode('utf-8')
        return value
    if kind == 9:
        element, items = value
        return element, [rewrite(element, item, changed) for item in items]
    if kind == 10:
        return [(child, name, rewrite(child, payload, changed)) for child, name, payload in value]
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


def rewrite_fx(data):
    f = io.BytesIO(gzip.decompress(data))
    kind = read_exact(f, 1)[0]
    root_name = read_name(f)
    root = read_payload(f, kind)
    if f.read(1):
        raise ValueError('bytes after the NBT')
    changed = []
    root = rewrite(kind, root, changed)
    left = [s for s in strings(kind, root) if b'zuijin' in s and NS.encode() not in s]
    if left:
        raise ValueError('still names zuijin: %s' % left[:5])
    for graph in OBJECT_SPACE_GRAPHS:
        root, _ = draw_instanced(kind, root, graph)
    out = io.BytesIO()
    out.write(bytes([kind]) + struct.pack('>H', len(root_name)) + root_name)
    write_payload(out, kind, root)
    # mtime 0: the same pack makes the same bytes
    return gzip.compress(out.getvalue(), mtime=0), changed


def place(name):
    for old, new in FOLDERS:
        if name.startswith(old):
            return new + name[len(old):]
    return None


def main(pack, target):
    target = Path(target)
    copied, references = 0, 0
    with zipfile.ZipFile(pack) as zf:
        for info in zf.infolist():
            if info.is_dir() or info.filename == 'pack.mcmeta':
                continue
            dest = place(info.filename)
            if dest is None:
                raise ValueError('the pack has a file this script does not place: ' + info.filename)
            data = zf.read(info)
            if dest.endswith('.fx'):
                data, changed = rewrite_fx(data)
                references += len(changed)
            elif b'zuijin' in data:
                raise ValueError(info.filename + ' names zuijin and is not an effect')
            out = target / dest
            out.parent.mkdir(parents=True, exist_ok=True)
            out.write_bytes(data)
            copied += 1
    print('copied %d files, pointed %d references at %s' % (copied, references, NS))


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf-8')
    main(sys.argv[1], sys.argv[2])
