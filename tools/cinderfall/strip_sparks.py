"""Takes the sparks out of the Cinderfall arena's art, which the example draws as a Photon effect instead.

python tools/cinderfall/strip_sparks.py <in.glb> <out.glb>        in: what strip_falls.py wrote. Needs numpy.

The sparks are small boxes hanging in the air, part of the meshes "hot", "fire" and "crust" with much else. A box goes if
it is smaller than SMALL and nothing but other such boxes comes within APART of it; coals, embers in a bowl and the bits
of a flame that touch the rest of it stay. As with the falls, only the glTF's text and the meshes' indices change.
"""
import sys

import numpy

from build_zuijin import read_accessor, read_glb, write_glb
from strip_falls import keep, pieces, triangles

SPARKS = ('hot', 'fire', 'crust')
# blocks: the biggest spark is 0.39; the studs of the great ring, which float too, are from 0.59
SMALL, APART = 0.45, 0.05


def distances(p, a, b, c):
    """From a point to each of many triangles."""
    ab, ac = b - a, c - a
    ap, bp, cp = p - a, p - b, p - c
    d1, d2 = (ab * ap).sum(1), (ac * ap).sum(1)
    d3, d4 = (ab * bp).sum(1), (ac * bp).sum(1)
    d5, d6 = (ab * cp).sum(1), (ac * cp).sum(1)
    inside = (d3 * d6 - d5 * d4 >= 0) & (d5 * d2 - d1 * d6 >= 0) & (d1 * d4 - d3 * d2 >= 0)
    normal = numpy.cross(ab, ac)
    plane = abs((ap * normal).sum(1)) / numpy.sqrt((normal * normal).sum(1) + 1e-12)

    def edge(start, along):
        t = numpy.clip(((p - start) * along).sum(1) / ((along * along).sum(1) + 1e-12), 0, 1)
        return numpy.linalg.norm(p - start - t[:, None] * along, axis=1)

    return numpy.where(inside, plane, numpy.minimum(numpy.minimum(edge(a, ab), edge(a, ac)), edge(b, c - b)))


def strip(gltf, binary):
    binary = bytearray(binary)
    boxes, rest = [], []
    for node in gltf['nodes']:
        material = node['name'].split(' - ')[-1]
        if material not in SPARKS:
            for primitive in gltf['meshes'][node['mesh']]['primitives']:
                positions = numpy.array(read_accessor(gltf, binary, primitive['attributes']['POSITION']))
                rest.append(positions[[i for i, in read_accessor(gltf, binary, primitive['indices'])]].reshape(-1, 3, 3))
            continue
        _, positions, faces = triangles(gltf, binary, material)
        for piece in pieces(positions, faces):
            corners = numpy.array([[positions[i] for i in face] for face in piece])
            flat = corners.reshape(-1, 3)
            if len(piece) == 12 and (flat.max(0) - flat.min(0)).max() < SMALL:
                boxes.append((material, piece, flat))
            else:
                rest.append(corners)
    rest = numpy.concatenate(rest)
    low, high = rest.min(1), rest.max(1)
    gone = {material: set() for material in SPARKS}
    for material, piece, corners in boxes:
        near = rest[((low < corners.max(0) + APART) & (high > corners.min(0) - APART)).all(1)]
        points = numpy.vstack([numpy.unique(corners, axis=0), corners.mean(0)])
        if not len(near) or min(distances(p, near[:, 0], near[:, 1], near[:, 2]).min() for p in points) > APART:
            gone[material].update(map(tuple, piece))
    for material in SPARKS:
        primitive, _, faces = triangles(gltf, binary, material)
        left = keep(gltf, binary, primitive, [face for face in faces if tuple(face) not in gone[material]])
        print(material, len(gone[material]) // 12, 'sparks taken out,', left, 'triangles left')
    return binary


if __name__ == '__main__':
    source, out = sys.argv[1:]
    document, data = read_glb(source)
    data = strip(document, data)
    write_glb(out, document, data)
