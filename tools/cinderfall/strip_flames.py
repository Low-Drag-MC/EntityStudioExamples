"""Takes the flames out of the Cinderfall arena's art, which the example draws as Photon effects instead.

python tools/cinderfall/strip_flames.py <in.glb> <out.glb>        in: what strip_sparks.py wrote. Needs numpy.

A flame is a heap of boxes stood into each other, of the meshes "hot" and "fire", with a few bits of the same flying off
it. The windows, the coals and the seams of the same materials stand apart, or lie flat on a wall, and stay. As with the
falls, only the glTF's text and the meshes' indices change. Prints where each flame stood, for ArenaAssets.
"""
import sys

import numpy

from build_zuijin import read_glb, write_glb
from strip_falls import keep, pieces, triangles

FLAMES = ('hot', 'fire')
# a heap's boxes; and blocks: how far across it is at least, the biggest bit, and how far from the heap one flies, to its
# sides and up
HEAP, ACROSS, BIT, ASIDE, UP = 12, 1.0, 0.35, 0.8, 3.0


def strip(gltf, binary):
    binary = bytearray(binary)
    boxes = []
    for material in FLAMES:
        _, positions, faces = triangles(gltf, binary, material)
        for piece in pieces(positions, faces):
            corners = numpy.array([positions[i] for face in piece for i in face])
            if len(piece) == 12:
                boxes.append((material, piece, corners.min(0), corners.max(0)))
    low = numpy.array([box[2] for box in boxes])
    high = numpy.array([box[3] for box in boxes])
    of = list(range(len(boxes)))

    def root(i):
        while of[i] != i:
            of[i] = i = of[of[i]]
        return i

    for i in range(len(boxes)):
        for j in numpy.nonzero(((low < high[i]) & (high > low[i])).all(1))[0]:
            of[root(j)] = root(i)
    heaps = {}
    for i in range(len(boxes)):
        heaps.setdefault(root(i), []).append(i)
    gone = {material: set() for material in FLAMES}
    flames = []
    for heap in heaps.values():
        a, b = low[heap].min(0), high[heap].max(0)
        if len(heap) < HEAP or len({boxes[i][0] for i in heap}) < 2 or min((b - a)[[0, 2]]) < ACROSS:
            continue
        flames.append(((a[0] + b[0]) / 2, a[1], (a[2] + b[2]) / 2, max(b[0] - a[0], b[2] - a[2]), b[1] - a[1]))
        reach = numpy.array([ASIDE, 0, ASIDE])
        bits = ((high - low).max(1) < BIT) & ((low < b + reach + [0, UP, 0]) & (high > a - reach)).all(1)
        for i in [*heap, *numpy.nonzero(bits)[0]]:
            gone[boxes[i][0]].update(map(tuple, boxes[i][1]))
    for material in FLAMES:
        primitive, _, faces = triangles(gltf, binary, material)
        left = keep(gltf, binary, primitive, [face for face in faces if tuple(face) not in gone[material]])
        print(material, len(gone[material]) // 12, 'boxes taken out,', left, 'triangles left')
    print(len(flames), 'flames: x, foot, z, across, tall')
    for flame in sorted(flames, key=lambda f: (round(f[1]), f[0])):
        print('  %.2f, %.2f, %.2f, %.1f, %.1f' % flame)
    return binary


if __name__ == '__main__':
    source, out = sys.argv[1:]
    document, data = read_glb(source)
    data = strip(document, data)
    write_glb(out, document, data)
