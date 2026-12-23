"""Paints what glows on the dragon in its second phase: its own glow, brighter in its wings, and cracks all over its hide.

    python ablaze_glow.py <dreadmaw.glb> <out folder>

Writes dreadmaw_glow.png, the glow as it is in the model, and dreadmaw_ablaze.png. The model is one atlas of eight by
eight cells; what a part of the body is painted with is a stretch of one, so the cracks of each repeat across its edges.
"""

import io
import json
import struct
import sys
from pathlib import Path

import numpy as np
from PIL import Image

CELLS = 8
# (row, column) of the cells its hide is painted with; the ones that glow already, its eyes, its teeth and its claws are not
HIDE = [(0, 0), (0, 1), (0, 2), (0, 3), (0, 4), (0, 5), (0, 6), (0, 7), (1, 1), (1, 2), (1, 4), (1, 5), (1, 6), (1, 7),
        (2, 0), (2, 6), (2, 7), (3, 0), (3, 1), (3, 3), (3, 6)]
WINGS_FROM_ROW = 4
# points a cell is cracked between
PLATES = 10
# the wings' skin between its veins, lit through: what is painted here is drawn some three times as bright, so the
# blue and the green in it stay low, or all of it turns pink and white
SKIN = np.array([54, 8, 0], float)


def image(glb, name):
    data = Path(glb).read_bytes()
    length = struct.unpack_from('<I', data, 12)[0]
    gltf = json.loads(data[20:20 + length])
    start = 20 + length + 8
    for entry in gltf['images']:
        if entry.get('name') == name:
            view = gltf['bufferViews'][entry['bufferView']]
            at = start + view.get('byteOffset', 0)
            return Image.open(io.BytesIO(data[at:at + view['byteLength']])).convert('RGB')
    raise SystemExit(f'{glb} has no image {name}, only {[e.get("name") for e in gltf["images"]]}')


def cracks(size, seed):
    """How hot each texel of one cell is, 0 to 1: the seams between plates, a texel or two wide, half of them closed."""
    random = np.random.default_rng(seed)
    points = random.random((PLATES, 2)) * size
    heat = random.random(PLATES)
    y, x = np.mgrid[0:size, 0:size] + 0.5
    # what makes them jagged goes round with the cell as well
    turn = 2 * np.pi / size
    phase = random.random(4) * 2 * np.pi
    x = x + 1.3 * np.sin(turn * 5 * y + phase[0]) + 0.8 * np.sin(turn * 11 * y + phase[1])
    y = y + 1.3 * np.sin(turn * 5 * x + phase[2]) + 0.8 * np.sin(turn * 11 * x + phase[3])

    def wrapped(d):
        return (d + size / 2) % size - size / 2

    off = np.array([(wrapped(x - px), wrapped(y - py)) for px, py in points])
    away = np.hypot(off[:, 0], off[:, 1])
    order = np.argsort(away, axis=0)[:2]
    near, next_ = (np.take_along_axis(off, order[i][None, None], 0)[0] for i in (0, 1))
    first, second = np.take_along_axis(away, order, 0)
    # to the line half way between the two
    apart = np.hypot(*(near - next_))
    seam = (second ** 2 - first ** 2) / (2 * np.maximum(apart, 1e-3))
    # both plates have a say in how open the seam between them is
    opened = (heat[order[0]] + heat[order[1]]) / 2
    wide = 0.75 + 1.1 * np.clip(opened - 0.45, 0, 1)
    return np.where(opened < 0.45, 0, np.clip(1.2 - seam / wide, 0, 1)) * (0.5 + 0.6 * opened)


def ramp(heat):
    """Dark red, red, orange, yellow, in five steps as the art has them, for being drawn three times as bright."""
    steps = np.array([[0, 0, 0], [46, 4, 0], [120, 13, 0], [190, 30, 2], [235, 50, 6], [255, 72, 16]], float)
    return steps[np.clip(np.round(heat * 5), 0, 5).astype(int)]


def main(glb, out):
    glow = image(glb, 'Glow')
    base = np.asarray(image(glb, 'Scales'), float)
    lit = np.asarray(glow, float).copy()
    size = lit.shape[0] // CELLS
    for row, column in HIDE:
        cell = np.s_[row * size:(row + 1) * size, column * size:(column + 1) * size]
        lit[cell] = np.maximum(lit[cell], ramp(cracks(size, row * CELLS + column)))
    wings = np.s_[WINGS_FROM_ROW * size:]
    veins = lit[wings] * 1.2
    veins[..., 2] = np.minimum(veins[..., 2], veins[..., 1] * 0.25)
    thin = np.clip((base[wings][..., :1] - 80) / 60, 0, 1)
    lit[wings] = np.clip(np.maximum(veins, SKIN * np.round(thin * 4) / 4), 0, 255)
    folder = Path(out)
    folder.mkdir(parents=True, exist_ok=True)
    glow.save(folder / 'dreadmaw_glow.png')
    Image.fromarray(lit.round().astype(np.uint8)).save(folder / 'dreadmaw_ablaze.png')


if __name__ == '__main__':
    main(*sys.argv[1:])
