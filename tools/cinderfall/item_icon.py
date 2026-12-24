"""Draws a weapon's picture for the inventory from its own model.

    python item_icon.py <weapon.glb> <out.png> [--size 32] [--turn degrees] [--flip] [--string]

The model is seen square on to its flat side, laid from the lower left corner to the upper right as the game's own tools
are, in its colours and what glows on it. --flip shows its other side and --turn turns it further; --string draws a
bow's string, which its model has no faces for, between its tips. Both weapons are drawn with --flip --turn 180.
"""

import argparse
import io

import numpy as np
from PIL import Image

from build_zuijin import read_accessor, read_glb

FINER = 12
GLOW = 0.75
EDGE = np.array([14, 10, 24], float)


def picture(gltf, binary, index):
    view = gltf['bufferViews'][gltf['images'][gltf['textures'][index]['source']]['bufferView']]
    start = view.get('byteOffset', 0)
    return np.asarray(Image.open(io.BytesIO(binary[start:start + view['byteLength']])).convert('RGBA'), float)


def draw(gltf, binary, across, flip, turn):
    """The first mesh, its longest way up along the diagonal of a square picture `across` wide."""
    primitive = gltf['meshes'][0]['primitives'][0]
    material = gltf['materials'][primitive['material']]
    at = np.array(read_accessor(gltf, binary, primitive['attributes']['POSITION']), float)
    uv = np.array(read_accessor(gltf, binary, primitive['attributes']['TEXCOORD_0']), float)
    faces = np.array(read_accessor(gltf, binary, primitive['indices'])).reshape(-1, 3)
    base = picture(gltf, binary, material['pbrMetallicRoughness']['baseColorTexture']['index'])
    light = picture(gltf, binary, material['emissiveTexture']['index'])

    at -= (at.min(0) + at.max(0)) / 2
    _, _, axes = np.linalg.svd(at - at.mean(0), full_matrices=False)
    long, wide, thin = axes
    if np.dot(np.cross(wide, long), thin) < 0:
        thin = -thin
    if long[np.argmax(np.abs(long))] < 0:
        long, wide = -long, -wide
    if flip:
        wide, thin = -wide, -thin
    angle = np.radians(45 + turn)
    x = at @ wide * np.cos(angle) + at @ long * np.sin(angle)
    y = -at @ wide * np.sin(angle) + at @ long * np.cos(angle)
    z = at @ thin
    x -= (x.min() + x.max()) / 2
    y -= (y.min() + y.max()) / 2
    scale = across * 0.97 / max(np.ptp(x), np.ptp(y))
    px, py = across / 2 + x * scale, across / 2 - y * scale

    colour = np.zeros((across, across, 4))
    depth = np.full((across, across), -np.inf)
    for a, b, c in faces:
        xs, ys = px[[a, b, c]], py[[a, b, c]]
        area = (xs[1] - xs[0]) * (ys[2] - ys[0]) - (xs[2] - xs[0]) * (ys[1] - ys[0])
        if abs(area) < 1e-9:
            continue
        left, right = max(int(xs.min()), 0), min(int(xs.max()) + 1, across - 1)
        top, bottom = max(int(ys.min()), 0), min(int(ys.max()) + 1, across - 1)
        gx, gy = np.meshgrid(np.arange(left, right + 1) + 0.5, np.arange(top, bottom + 1) + 0.5)
        v = ((gx - xs[0]) * (ys[2] - ys[0]) - (xs[2] - xs[0]) * (gy - ys[0])) / area
        w = ((xs[1] - xs[0]) * (gy - ys[0]) - (gx - xs[0]) * (ys[1] - ys[0])) / area
        u = 1 - v - w
        here = u * z[a] + v * z[b] + w * z[c]
        tu, tv = (u * uv[a][k] + v * uv[b][k] + w * uv[c][k] for k in (0, 1))
        row = np.clip((tv * base.shape[0]).astype(int), 0, base.shape[0] - 1)
        column = np.clip((tu * base.shape[1]).astype(int), 0, base.shape[1] - 1)
        texel = base[row, column]
        glow = light[np.clip((tv * light.shape[0]).astype(int), 0, light.shape[0] - 1),
                     np.clip((tu * light.shape[1]).astype(int), 0, light.shape[1] - 1)]
        inside = (u >= -1e-6) & (v >= -1e-6) & (w >= -1e-6) & (texel[..., 3] > 127)
        window = (slice(top, bottom + 1), slice(left, right + 1))
        nearer = inside & (here > depth[window])
        depth[window][nearer] = here[nearer]
        rgb = np.minimum(texel[..., :3] * 1.15 + glow[..., :3] * GLOW, 255)
        colour[window][nearer] = np.concatenate([rgb, np.full(rgb.shape[:2] + (1,), 255.0)], 2)[nearer]
    return colour, px, py


def string(colour, px, py):
    """From tip to tip: the two points farthest apart."""
    far = np.argmax((px - px.mean()) ** 2 + (py - py.mean()) ** 2)
    other = np.argmax((px - px[far]) ** 2 + (py - py[far]) ** 2)
    for t in np.linspace(0, 1, 4 * len(colour)):
        x, y = px[far] + (px[other] - px[far]) * t, py[far] + (py[other] - py[far]) * t
        reach = FINER // 3
        patch = colour[int(y) - reach:int(y) + reach + 1, int(x) - reach:int(x) + reach + 1]
        patch[patch[..., 3] == 0] = (190, 225, 255, 255)


def small(colour, size):
    """Down to `size`, whole pixels only, with a dark line round them where the picture has room."""
    blocks = colour.reshape(size, FINER, size, FINER, 4).swapaxes(1, 2).reshape(size, size, -1, 4)
    there = blocks[..., 3] > 0
    share = there.mean(2)
    # the brighter of what is in a pixel says most about it
    weight = there * (20 + blocks[..., :3].max(3))
    rgb = (blocks[..., :3] * weight[..., None]).sum(2) / np.maximum(weight.sum(2), 1e-9)[..., None]
    solid = share > 0.3
    out = np.zeros((size, size, 4))
    out[solid] = np.concatenate([rgb, np.full((size, size, 1), 255.0)], 2)[solid]
    ring = np.zeros_like(solid)
    ring[1:] |= solid[:-1]
    ring[:-1] |= solid[1:]
    ring[:, 1:] |= solid[:, :-1]
    ring[:, :-1] |= solid[:, 1:]
    ring &= ~solid
    out[ring] = np.append(EDGE, 255)
    return Image.fromarray(np.round(out).astype(np.uint8), 'RGBA')


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument('model')
    parser.add_argument('out')
    parser.add_argument('--size', type=int, default=32)
    parser.add_argument('--turn', type=float, default=0)
    parser.add_argument('--flip', action='store_true')
    parser.add_argument('--string', action='store_true')
    args = parser.parse_args()
    drawn, across_, down_ = draw(*read_glb(args.model), args.size * FINER, args.flip, args.turn)
    if args.string:
        string(drawn, across_, down_)
    small(drawn, args.size).save(args.out)
