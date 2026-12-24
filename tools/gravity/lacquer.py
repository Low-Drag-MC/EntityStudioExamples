"""python lacquer.py <assets folder> <fonts folder>: black lacquer with gold and mother of pearl, and the enamel of the panels.

lacquer.png, 256 pixels a block: a lid of three by three blocks, under it a side of three by one, and at its right a strip a block wide
that goes on for ever. Red is mother of pearl, green gold and blue how high it stands, as on the tiles.
panel.png: the plate that says which side is to be down. Red is what is printed, green the gold wires, blue height.
"""
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont
from scipy.ndimage import gaussian_filter

import motifs as m
from brush import TAU, Sheet, arc, curve

B = 256


def frame(s, x0, y0, x1, y1, wide, ink=0.95, layer='gold'):
    for a, b in (((x0, y0), (x1, y0)), ((x1, y0), (x1, y1)), ((x1, y1), (x0, y1)), ((x0, y1), (x0, y0))):
        s.stroke([a, b], wide, wide, ink, layer)


def key(s, x0, y0, x1, y1, size, wide):
    """A meander along a line, in gold."""
    n = max(1, int(round(math.hypot(x1 - x0, y1 - y0) / size)))
    ax, ay = (x1 - x0) / n, (y1 - y0) / n
    bx, by = -ay, ax
    for i in range(n):
        path = [(0.08, 0.92), (0.08, 0.10), (0.86, 0.10), (0.86, 0.72), (0.34, 0.72), (0.34, 0.40), (0.60, 0.40)]
        s.stroke([(x0 + (i + u) * ax + (v - 0.5) * bx, y0 + (i + u) * ay + (v - 0.5) * by) for u, v in path], wide, wide, 0.9, 'gold')


def gilded(s, draw):
    """What draw paints on a sheet of its own comes out as pearl, and its lines as gold."""
    own = Sheet(s.w, s.h, s.more, s.wrap)
    draw(own)
    wash, line, gold = (np.asarray(own.layers[k], np.float32) / 255 for k in ('wash', 'line', 'gold'))
    whole = np.clip(np.maximum(wash * 2.6, 0), 0, 1)
    pearl = np.asarray(s.layers['wash'], np.float32) / 255
    gilt = np.asarray(s.layers['gold'], np.float32) / 255
    covered = np.maximum(whole > 0.02, line > 0.02)
    pearl = np.where(covered, whole * (1 - line), pearl)
    gilt = np.where(covered, np.maximum(line, gold), gilt)
    for k, a in (('wash', pearl), ('gold', gilt)):
        s.layers[k].paste(Image.fromarray((np.clip(a, 0, 1) * 255).astype(np.uint8)))


def lid(s):
    c = 1.5 * B
    for off, wide in ((14, 6), (28, 2.5), (74, 2.5), (84, 5)):
        frame(s, off, off, 3 * B - off, 3 * B - off, wide)
    for a, b in (((40, 51), (3 * B - 40, 51)), ((3 * B - 51, 40), (3 * B - 51, 3 * B - 40)), ((3 * B - 40, 3 * B - 51), (40, 3 * B - 51)), ((51, 3 * B - 40), (51, 40))):
        key(s, *a, *b, 30, 3.2)

    def flowers(o):
        for k in range(12):
            a = TAU * k / 12
            m.leaf(o, (c + 150 * math.cos(a), c + 150 * math.sin(a)), a, 105 if k % 2 else 78, 0.5, 0.55, 3, 1 if k % 2 else -1)
        m.peony(o, (c, c), 165, 0.2, 0.36, 3.2, 0.95)
        for i, (x, y) in enumerate(((0.62, 0.62), (2.38, 0.62), (2.38, 2.38), (0.62, 2.38))):
            m.cloud(o, (x * B, y * B), 60, 0 if y < 1.5 else math.pi, 0.36, 3, i % 2 == 1, False)
        for i, (x, y) in enumerate(((1.5, 0.56), (2.44, 1.5), (1.5, 2.44), (0.56, 1.5))):
            m.plum(o, (x * B, y * B), 44, i * 1.1, 0.34, 3, 0.95)
        for i in range(8):
            a = TAU * (i + 0.5) / 8
            m.tendril(o, (c + 275 * math.cos(a), c + 275 * math.sin(a)), 26, a, 1 if i % 2 else -1, 3)
    gilded(s, flowers)


def side(s):
    y0, y1 = 3 * B, 4 * B
    for off, wide in ((14, 6), (28, 2.5)):
        frame(s, off, y0 + off, 3 * B - off, y1 - off, wide)

    def flowers(o):
        vine = [(60 + i * (3 * B - 120) / 40, y0 + 128 + 34 * math.sin(i / 40 * TAU * 1.5)) for i in range(41)]
        o.stroke(vine, 5, 5, 0.9)
        for k, x in enumerate((0.75, 1.5, 2.25)):
            for j in range(6):
                a = TAU * j / 6 + 0.4
                m.leaf(o, (x * B + 44 * math.cos(a), y0 + 128 + 40 * math.sin(a)), a, 62, 0.5, 0.55, 2.6, 1 if j % 2 else -1)
            m.peony(o, (x * B, y0 + 128), 62, k, 0.36, 2.6, 0.95)
        for k, x in enumerate((0.36, 1.12, 1.88, 2.64)):
            m.tendril(o, (x * B, y0 + (90 if k % 2 else 170)), 24, 0, 1 if k % 2 else -1, 3)
    gilded(s, flowers)


def strip(s):
    x0 = 3 * B
    for x, wide in ((12, 5), (24, 2), (B - 24, 2), (B - 12, 5)):
        s.stroke([(x0 + x, -4), (x0 + x, 4 * B + 4)], wide, wide, 0.95, 'gold')
    key(s, x0 + 46, 0, x0 + 46, 4 * B, 32, 3)
    key(s, x0 + B - 46, 4 * B, x0 + B - 46, 0, 32, 3)

    def flowers(o):
        for i in range(8):
            y = (i + 0.5) * B / 2
            if i % 2:
                m.cloud(o, (x0 + B / 2, y), 34, 0, 0.36, 2.6, i % 4 == 1, False)
            else:
                m.plum(o, (x0 + B / 2, y), 42, i, 0.34, 2.8, 0.95)
    gilded(s, flowers)


def lacquer(folder):
    s = Sheet(1024, 1024, 3, (False, False))
    lid(s)
    side(s)
    strip(s)
    pearl, gold = np.clip(s.layer('wash'), 0, 1), np.clip(s.layer('gold'), 0, 1)
    height = 0.45 + 0.16 * gaussian_filter(pearl, 1.0) + 0.24 * gaussian_filter(gold, 1.1) + 0.006 * s.noise(18, 3)
    save(np.stack([pearl, gold, height], 2), f'{folder}/lacquer.png')


def panel(folder, fonts):
    """Three blocks and a little: 2.6 by 2.6."""
    more, size = 3, 768
    s = Sheet(size, size, more, (False, False))
    for off, wide in ((10, 5), (24, 2.4), (72, 2.4), (82, 5)):
        frame(s, off, off, size - off, size - off, wide)
    for a, b in (((36, 48), (size - 36, 48)), ((size - 48, 36), (size - 48, size - 36)), ((size - 36, size - 48), (36, size - 48)), ((48, size - 36), (48, 36))):
        key(s, *a, *b, 29, 3)
    for sx in (0, 1):
        at = (150 if sx == 0 else size - 150, 150)
        for k in range(8):
            a = TAU * k / 8
            s.stroke(arc((at[0] + 26 * math.cos(a), at[1] + 26 * math.sin(a)), 17, 0, TAU, 20), 3, 3, 0.9, 'gold')
        s.dot(at, 11, 0.95, 'gold')
    # an arrow down onto a line, and what it says
    c = size / 2
    image = Image.new('L', (size * more, size * more), 0)
    pen = ImageDraw.Draw(image)
    points = [(c - 48, 128), (c + 48, 128), (c + 48, 300), (c + 128, 300), (c, 440), (c - 128, 300), (c - 48, 300)]
    pen.polygon([(x * more, y * more) for x, y in points], fill=255)
    pen.rectangle([(c - 170) * more, 458 * more, (c + 170) * more, 482 * more], fill=255)
    for text, font, y, high in (('此面向下', 'ZCOOLQingKeHuangYou-Regular.ttf', 548, 84), ('THIS SIDE DOWN', 'SairaStencilOne-Regular.ttf', 636, 42)):
        own = ImageFont.truetype(f'{fonts}/{font}', 100 * more)
        l, t, r, b = own.getbbox(text)
        own = ImageFont.truetype(f'{fonts}/{font}', int(100 * more * high * more / (b - t)))
        l, t, r, b = own.getbbox(text)
        pen.text((c * more - (l + r) / 2, y * more - (t + b) / 2), text, font=own, fill=255)
    ink = np.asarray(image, np.float32).reshape(size, more, size, more).mean((1, 3)) / 255
    gold = np.clip(s.layer('gold'), 0, 1)
    rim = np.clip(gaussian_filter(ink, 2.2) * 4, 0, 1) * (1 - np.clip(gaussian_filter(ink, 1.0) * 1.6, 0, 1))
    gold = np.maximum(gold, rim * 0.9)
    height = 0.4 + 0.3 * gaussian_filter(gold, 1.0) + 0.02 * s.noise(24, 8)
    save(np.stack([ink, gold, height], 2), f'{folder}/panel.png')


def save(a, path):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    Image.fromarray((np.clip(a, 0, 1) * 255 + 0.5).astype(np.uint8)).save(path, optimize=True)
    print('painted', path.split('/')[-1], os.path.getsize(path) // 1024, 'KB')


if __name__ == '__main__':
    lacquer(sys.argv[1] + '/textures/room')
    panel(sys.argv[1] + '/textures/room', sys.argv[2])
