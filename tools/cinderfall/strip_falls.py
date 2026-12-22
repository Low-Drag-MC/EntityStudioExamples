"""Takes the lava falls out of the Cinderfall arena's art, which the example draws as Photon effects instead.

python tools/cinderfall/strip_falls.py <Cinderfall_Grand.glb> <out.glb>

The falls are the mesh "flow", ribbons, and thin glowing boxes laid along the ribbons' edges, which are part of the
meshes "hot" and "fire" with much else. The mesh goes whole; of the other two, the boxes that lie along the ribbons'
edges. Everything else is kept.

Only the glTF's text and the two meshes' indices change: the vertices left without a triangle stay in the file, so that
a repository holding the file before and after stores little more than one of them.
"""
import collections, struct, sys

from build_zuijin import COMPONENT_BYTES, COMPONENT_FORMAT, read_accessor, read_glb, write_glb

FALLS, OUTLINED = 'flow', ('hot', 'fire')
# blocks from an edge: an outline is all within 0.1 of one, every other piece reaches over 0.35 from them
NEAR = 0.2


def node_of(gltf, material):
    found = [i for i, node in enumerate(gltf['nodes']) if node['name'].endswith(' - ' + material)]
    assert len(found) == 1, (material, found)
    return found[0]


def triangles(gltf, binary, material):
    primitive, = gltf['meshes'][gltf['nodes'][node_of(gltf, material)]['mesh']]['primitives']
    positions = read_accessor(gltf, binary, primitive['attributes']['POSITION'])
    indices = [i for i, in read_accessor(gltf, binary, primitive['indices'])]
    return primitive, positions, [indices[k:k + 3] for k in range(0, len(indices), 3)]


def pieces(positions, faces):
    """The faces in groups that share corners, by place."""
    parent = {}

    def find(x):
        parent.setdefault(x, x)
        while parent[x] != x:
            parent[x] = parent[parent[x]]
            x = parent[x]
        return x

    def place(i):
        return tuple(round(c * 200) for c in positions[i])

    for a, b, c in faces:
        parent[find(place(a))] = find(place(b))
        parent[find(place(b))] = find(place(c))
    groups = collections.defaultdict(list)
    for face in faces:
        groups[find(place(face[0]))].append(face)
    return groups.values()


def distance(p, a, b):
    along = [b[i] - a[i] for i in range(3)]
    length = sum(x * x for x in along) or 1e-9
    t = max(0, min(1, sum((p[i] - a[i]) * along[i] for i in range(3)) / length))
    return sum((p[i] - a[i] - t * along[i]) ** 2 for i in range(3)) ** 0.5


def keep(gltf, binary, primitive, faces):
    """Leaves a mesh only these of its faces; how many they are."""
    kept = [i for face in faces for i in face]
    accessor = gltf['accessors'][primitive['indices']]
    view = gltf['bufferViews'][accessor['bufferView']]
    assert 'byteStride' not in view
    kind = accessor['componentType']
    start = view.get('byteOffset', 0) + accessor.get('byteOffset', 0)
    end = start + len(kept) * COMPONENT_BYTES[kind]
    binary[start:end] = struct.pack('<%d%s' % (len(kept), COMPONENT_FORMAT[kind]), *kept)
    accessor['count'] = len(kept)
    if 'min' in accessor:
        accessor['min'], accessor['max'] = [min(kept)], [max(kept)]
    return len(faces)


def strip(gltf, binary):
    binary = bytearray(binary)
    _, ribbon, faces = triangles(gltf, binary, FALLS)
    edges = [(ribbon[f[i]], ribbon[f[(i + 1) % 3]]) for f in faces for i in range(3)]
    for material in OUTLINED:
        primitive, positions, faces = triangles(gltf, binary, material)
        gone = set()
        boxes = 0
        for piece in pieces(positions, faces):
            corners = {positions[i] for face in piece for i in face}
            if all(min(distance(p, a, b) for a, b in edges) < NEAR for p in corners):
                # two boxes may touch
                assert len(piece) % 12 == 0, 'not boxes'
                boxes += len(piece) // 12
                gone.update(map(tuple, piece))
        left = keep(gltf, binary, primitive, [face for face in faces if tuple(face) not in gone])
        print(material, boxes, 'outlines taken out,', left, 'triangles left')

    index = node_of(gltf, FALLS)
    scene, = gltf['scenes']
    assert not any('children' in node for node in gltf['nodes']) and index in scene['nodes']
    # the mesh stays unused at its place, so no other index moves
    del gltf['nodes'][index]
    scene['nodes'] = [n - (n > index) for n in scene['nodes'] if n != index]
    return binary


if __name__ == '__main__':
    source, out = sys.argv[1:]
    document, data = read_glb(source)
    data = strip(document, data)
    write_glb(out, document, data)
