"""Makes court_stone.glb, the stone that comes up out of the arena's floor, of the arena's own materials.

    python tools/cinderfall/build_stone.py

An obelisk standing on its corner as the lozenges of the floor's gilded ring do, its foot at the origin: coal bricks
with embers behind them, two gilded bands, a spike of a cap and four shards broken up out of the ground with it.
Sixteen pixels to a block, all of it on one picture and what glows on another.
"""
import io
import math
import os
import random
import struct
import sys

import numpy as np
from PIL import Image

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from build_zuijin import read_glb, write_glb

SOURCES = os.path.join('src', 'main', 'resources', 'assets', 'es_examples_cinderfall', 'es', 'sources')
PX = 16
WIDE, TALL = 96, 64

# where each kind of face is on the picture: x, y, and how large, pixels
SHAFT = (0, 0, 30, 46)
SKIRT = (32, 0, 38, 18)
BAND = (32, 20, 34, 4)
CAP = (32, 26, 28, 24)
RIM = (32, 52, 28, 4)
SHARD = (72, 0, 10, 24)


def tile(gltf, binary, name):
    """The art's picture of a material."""
    material = next(m for m in gltf['materials'] if m['name'] == name)
    image = gltf['images'][gltf['textures'][material['pbrMetallicRoughness']['baseColorTexture']['index']]['source']]
    view = gltf['bufferViews'][image['bufferView']]
    at = view.get('byteOffset', 0)
    return np.asarray(Image.open(io.BytesIO(bytes(binary[at:at + view['byteLength']]))).convert('RGB')).astype(float)


def laid(picture, wide, tall, x=0, y=0, light=1.0):
    ys = (np.arange(tall) + y) % picture.shape[0]
    xs = (np.arange(wide) + x) % picture.shape[1]
    return picture[np.ix_(ys, xs)] * light


def paint(gltf, binary):
    coal, gold, slate = (tile(gltf, binary, name) for name in ('coal', 'gold', 'slate'))
    colour = np.zeros((TALL, WIDE, 3))
    glow = np.zeros((TALL, WIDE, 3))
    ember = np.array([255, 116, 24.])
    white = np.array([255, 196, 92.])
    dice = random.Random(7)

    def put(where, picture):
        x, y, w, h = where
        colour[y:y + h, x:x + w] = picture

    x, y, w, h = SHAFT
    put(SHAFT, laid(coal, w, h, light=1.25))
    # gilded at its edges, a slit of embers down its middle, a lozenge half way up
    colour[y:y + h, x:x + 1] = laid(gold, 1, h, light=0.8)
    colour[y:y + h, x + w - 1:x + w] = laid(gold, 1, h, light=0.8)
    middle = w // 2
    for row in range(3, h - 3):
        if row % 9 == 0:
            continue
        colour[y + row, middle - 3:middle + 3] = (24, 20, 30)
        glow[y + row, middle - 2:middle + 2] = ember
        glow[y + row, middle - 1:middle + 1] = white * (0.8 + 0.2 * dice.random())
    at = 19
    for row in range(-7, 8):
        half = 7 - abs(row)
        for col in range(-half - 1, half + 1):
            edge = half - (col if col >= 0 else -col - 1)
            px = (y + at + row, x + middle + col)
            glow[px] = 0
            if edge <= 1:
                colour[px] = gold[(row + 40) % 32, (col + 40) % 32] * 1.1
            elif edge == 2:
                colour[px] = (24, 20, 30)
            else:
                colour[px] = (90, 30, 14)
                glow[px] = white if edge > 3 else ember
    cracks(glow, colour, SHAFT, dice, [(3, 45), (26, 44), (8, 30), (24, 12)], 16, ember)

    x, y, w, h = SKIRT
    put(SKIRT, laid(slate, w, h, light=0.95))
    cracks(glow, colour, SKIRT, dice, [(5, 17), (14, 17), (22, 17), (31, 17)], 13, ember)
    put(BAND, laid(gold, BAND[2], BAND[3], light=1.0))
    put(RIM, laid(gold, RIM[2], RIM[3], y=5, light=1.05))
    x, y, w, h = CAP
    put(CAP, laid(coal, w, h, y=8, light=1.35))
    # its point glowing, and a seam up to it from the middle of its foot
    for row in range(h):
        half = max(1, round(0.5 * w * row / h))
        colour[y + row, x + middle - 1 - half:x + middle - half] = laid(gold, 1, 1, light=0.9)
        colour[y + row, x + middle - 2 + half:x + middle - 1 + half] = laid(gold, 1, 1, light=0.9)
        if row < 7:
            glow[y + row, x + w // 2 - 2:x + w // 2 + 2] = white if row < 4 else ember
        elif row % 6:
            glow[y + row, x + w // 2 - 1:x + w // 2 + 1] = ember * (1.1 - 0.6 * row / h)
    put(SHARD, laid(coal, SHARD[2], SHARD[3], x=9, y=3, light=1.15))
    cracks(glow, colour, SHARD, dice, [(3, 23), (7, 23)], 12, ember)
    return [Image.fromarray(np.clip(a, 0, 255).astype(np.uint8)) for a in (colour, glow)]


def cracks(glow, colour, where, dice, starts, most, ember):
    """Embers in the joints, climbing from {@code starts} (from the picture's corner) and going dark as they do."""
    x, y, w, h = where
    for col, row in starts:
        for step in range(most):
            if not (0 < col < w - 1 and 0 <= row < h):
                break
            if not glow[y + row, x + col].any():
                glow[y + row, x + col] = ember * (0.95 - 0.7 * step / most)
                colour[y + row, x + col] *= 0.5
            row -= 1
            if dice.random() < 0.5:
                col += dice.choice((-1, 1))
                if 0 < col < w - 1 and not glow[y + row, x + col].any():
                    glow[y + row, x + col] = ember * (0.85 - 0.7 * step / most)


class Shape:
    def __init__(self):
        self.points, self.normals, self.uvs, self.indices = [], [], [], []

    def face(self, corners, uvs):
        """Its corners anticlockwise as seen from outside."""
        a, b, c = (np.array(corners[i], float) for i in (0, 1, 2))
        normal = np.cross(b - a, c - a)
        normal /= np.linalg.norm(normal)
        at = len(self.points)
        for corner, (u, v) in zip(corners, uvs):
            self.points.append(tuple(corner))
            self.normals.append(tuple(normal))
            self.uvs.append((u / WIDE, v / TALL))
        for i in range(2, len(corners)):
            self.indices += [at, at + i - 1, at + i]

    def prism(self, low, high, y0, y1, where, top=False, to=lambda p: p):
        """Four walls, {@code low} from the middle to a wall at {@code y0} and {@code high} at {@code y1}; cut to scale."""
        x, y, w, h = where
        middle = x + w / 2
        for side in range(4):
            turn = math.pi / 4 + side * math.pi / 2
            out = np.array([math.sin(turn), 0, math.cos(turn)])
            aside = np.array([math.cos(turn), 0, -math.sin(turn)])
            ends = []
            for half, height in ((low, y0), (high, y1)):
                ends += [out * half - aside * half + (0, height, 0), out * half + aside * half + (0, height, 0)]
            a, b = min(low * PX, w / 2), min(high * PX, w / 2)
            tall = min(h, math.hypot(y1 - y0, high - low) * PX)
            # the picture's top is the wall's top
            if high < 1e-6:
                self.face([to(ends[0]), to(ends[1]), to(ends[2])],
                          [(middle - a, y + tall), (middle + a, y + tall), (middle, y)])
            else:
                self.face([to(ends[0]), to(ends[1]), to(ends[3]), to(ends[2])],
                          [(middle - a, y + tall), (middle + a, y + tall), (middle + b, y), (middle - b, y)])
        if top:
            corners = []
            for side in range(4):
                turn = side * math.pi / 2
                corners.append(to(np.array([math.sin(turn), 0, math.cos(turn)]) * high * math.sqrt(2) + (0, y1, 0)))
            b = min(high * PX, w / 2, h / 2)
            self.face(corners, [(middle, y + 2 * b), (middle + b, y + b), (middle, y), (middle - b, y + b)])


def build():
    shape = Shape()
    shape.prism(1.18, 1.1, -0.4, 0.7, SKIRT, top=True)
    shape.prism(1.02, 1.02, 0.7, 0.92, BAND, top=True)
    shape.prism(0.92, 0.74, 0.92, 3.72, SHAFT)
    shape.prism(0.86, 0.86, 3.7, 3.92, RIM, top=True)
    shape.prism(0.84, 0.0, 3.92, 5.2, CAP)
    # under the band's edge the light never gets
    for i, (tall, lean, turned, out) in enumerate(((1.75, 17, 8, 1.35), (1.2, 24, 97, 1.4), (1.5, 20, 176, 1.38),
                                                  (1.05, 27, 275, 1.42))):
        yaw = math.radians(turned)
        tip = math.radians(lean)

        def to(p, yaw=yaw, tip=tip, out=out):
            x, y, z = p
            y, z = y * math.cos(tip) - z * math.sin(tip), y * math.sin(tip) + z * math.cos(tip) + out
            return np.array([x * math.cos(yaw) + z * math.sin(yaw), y, z * math.cos(yaw) - x * math.sin(yaw)])

        shape.prism(0.3, 0.24, -0.6, tall * 0.62, SHARD, to=to)
        shape.prism(0.24, 0.0, tall * 0.62, tall, SHARD, to=to)
    return shape


def png(image):
    out = io.BytesIO()
    image.save(out, 'PNG')
    return out.getvalue()


def main():
    gltf, binary = read_glb(os.path.join(SOURCES, 'cinderfall_grand.glb'))
    colour, glow = paint(gltf, binary)
    shape = build()
    blob = bytearray()
    views = []

    def view(data, target=None):
        blob.extend(b'\0' * (-len(blob) % 4))
        views.append({'buffer': 0, 'byteOffset': len(blob), 'byteLength': len(data)})
        if target:
            views[-1]['target'] = target
        blob.extend(data)
        return len(views) - 1

    count = len(shape.points)
    flat = lambda rows: struct.pack('<%df' % (len(rows) * len(rows[0])), *(v for row in rows for v in row))
    points = view(flat(shape.points), 34962)
    normals = view(flat(shape.normals), 34962)
    uvs = view(flat(shape.uvs), 34962)
    indices = view(struct.pack('<%dH' % len(shape.indices), *shape.indices), 34963)
    pictures = [view(png(image)) for image in (colour, glow)]
    lows = [min(p[i] for p in shape.points) for i in range(3)]
    highs = [max(p[i] for p in shape.points) for i in range(3)]
    write_glb(os.path.join(SOURCES, 'court_stone.glb'), {
        'asset': {'version': '2.0', 'generator': 'tools/cinderfall/build_stone.py'},
        'scene': 0,
        'scenes': [{'nodes': [0]}],
        'nodes': [{'name': 'Court Stone', 'mesh': 0}],
        'meshes': [{'name': 'Court Stone', 'primitives': [{
            'attributes': {'POSITION': 0, 'NORMAL': 1, 'TEXCOORD_0': 2}, 'indices': 3, 'material': 0}]}],
        'accessors': [
            {'bufferView': points, 'componentType': 5126, 'count': count, 'type': 'VEC3', 'min': lows, 'max': highs},
            {'bufferView': normals, 'componentType': 5126, 'count': count, 'type': 'VEC3'},
            {'bufferView': uvs, 'componentType': 5126, 'count': count, 'type': 'VEC2'},
            {'bufferView': indices, 'componentType': 5123, 'count': len(shape.indices), 'type': 'SCALAR'}],
        'materials': [{
            'name': 'Court Stone',
            'pbrMetallicRoughness': {'baseColorTexture': {'index': 0}, 'metallicFactor': 0},
            'emissiveTexture': {'index': 1},
            'emissiveFactor': [1, 1, 1],
            'extensions': {'KHR_materials_emissive_strength': {'emissiveStrength': 2.0},
                           'KHR_materials_specular': {'specularFactor': 0}}}],
        'extensionsUsed': ['KHR_materials_emissive_strength', 'KHR_materials_specular'],
        'samplers': [{'magFilter': 9728, 'minFilter': 9728}],
        'images': [{'bufferView': v, 'mimeType': 'image/png'} for v in pictures],
        'textures': [{'source': i, 'sampler': 0} for i in (0, 1)],
        'bufferViews': views,
        'buffers': [{'byteLength': len(blob) + (-len(blob) % 4)}]}, blob)
    print(count, 'points,', len(shape.indices) // 3, 'triangles, from', [round(v, 2) for v in lows], 'to',
          [round(v, 2) for v in highs])


if __name__ == '__main__':
    main()
