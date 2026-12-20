"""Makes one of the blade's effects from a Photon editor project, as the editor's Export FX does.

python tools/cinderfall/import_fx_project.py <project.fxproj> <assets/es_examples_cinderfall> <name> [<graph> ...]

The project's effect is written as fx/zuijin/<name>.fx (es_examples_cinderfall:zuijin/<name>): the project's "fx" with
the format version it was saved at stamped on as "version", gzipped, as Export FX writes it. Each shader graph given is
copied to shader_graph/zuijin/, and the effect's references to it are pointed there, spelled
"file(./ldlib2/assets/es_examples_cinderfall/shader_graph/zuijin/X)" (see import_zuijin_fx.py). Any other file
reference, or a location in a namespace the example does not ship, stops the script.

Run it after import_zuijin_fx.py, which writes the pack's own effects of the same names:

    python tools/cinderfall/import_fx_project.py run/ldlib2/assets/soul_ink_wrap13_gpu.fxproj \\
        src/main/resources/assets/es_examples_cinderfall soul_ink \\
        run/ldlib2/assets/inktest/shader_graph/ink_wrap13.shader_graph.nbt
"""
import gzip, io, re, struct, sys
from pathlib import Path

from import_zuijin_fx import NS, read_exact, read_name, read_payload, write_payload, strings

FILE_REFERENCE = re.compile(r'^file\(\./ldlib2/assets/[^/]+/shader_graph/(?:.*/)?([^/)]+)\)$')
LOCATION = re.compile(r'^([a-z0-9_.-]+):([a-z0-9_./-]+)$')
SHIPPED = {NS, 'photon', 'minecraft'}


def read_nbt(data):
    if data[:2] == b'\x1f\x8b':
        data = gzip.decompress(data)
    f = io.BytesIO(data)
    kind = read_exact(f, 1)[0]
    name = read_name(f)
    root = read_payload(f, kind)
    if kind != 10 or f.read(1):
        raise ValueError('not one NBT compound')
    return root


def entry(compound, name):
    for child, key, payload in compound:
        if key == name.encode():
            return child, payload
    raise ValueError('no ' + name)


def point(kind, value, graphs, pointed):
    """The payload with each reference to a graph given pointed at the namespace's copy."""
    if kind == 8:
        text = value.decode('utf-8')
        match = FILE_REFERENCE.match(text)
        if match:
            if match.group(1) not in graphs:
                raise ValueError('names a graph not given: ' + text)
            pointed.append(text)
            return ('file(./ldlib2/assets/%s/shader_graph/zuijin/%s)' % (NS, match.group(1))).encode('utf-8')
        if text.startswith('file('):
            raise ValueError('names a file this script does not place: ' + text)
        return value
    if kind == 9:
        element, items = value
        return element, [point(element, item, graphs, pointed) for item in items]
    if kind == 10:
        return [(child, name, point(child, payload, graphs, pointed)) for child, name, payload in value]
    return value


def main(project, target, name, graph_files):
    target = Path(target)
    root = read_nbt(Path(project).read_bytes())
    _, data = entry(root, 'data')
    _, fx = entry(data, 'fx')
    kind, version = entry(entry(root, 'meta')[1], 'version_num')
    if kind != 3:
        raise ValueError('the project has no version number')
    graphs = {Path(g).name: Path(g) for g in graph_files}
    pointed = []
    fx = point(10, fx, graphs, pointed)
    for text in strings(10, fx):
        found = LOCATION.match(text.decode('utf-8', 'replace'))
        if found and found.group(1) not in SHIPPED:
            raise ValueError('names a location the example does not ship: ' + text.decode())
    fx = [e for e in fx if e[1] != b'version'] + [(3, b'version', version)]
    out = io.BytesIO()
    out.write(bytes([10]) + struct.pack('>H', 0))
    write_payload(out, 10, fx)
    fx_file = target / 'fx' / 'zuijin' / (name + '.fx')
    fx_file.parent.mkdir(parents=True, exist_ok=True)
    # mtime 0: the same project makes the same bytes
    fx_file.write_bytes(gzip.compress(out.getvalue(), mtime=0))
    for file_name, source in graphs.items():
        dest = target / 'shader_graph' / 'zuijin' / file_name
        dest.parent.mkdir(parents=True, exist_ok=True)
        dest.write_bytes(source.read_bytes())
    print('wrote %s (version %d), copied %d graphs, pointed %d references at %s' % (
        fx_file, struct.unpack('>i', version)[0], len(graphs), len(pointed), NS))


if __name__ == '__main__':
    sys.stdout.reconfigure(encoding='utf-8')
    main(sys.argv[1], sys.argv[2], sys.argv[3], sys.argv[4:])
