"""Draws what effects are made of.  python fx.py <textures/fx folder>; the interface's pictures are to be there already."""
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from scipy.ndimage import uniform_filter

SIZE = 128
OVER = 4
BIG = SIZE * OVER

# the tubes' colours, and what the toys are sewn of
PINK, CYAN, GOLD, MINT, LILAC = (255, 86, 158), (92, 222, 246), (255, 198, 74), (122, 240, 178), (178, 132, 255)


def noise(rng, size, cells):
    small = Image.fromarray((rng.random((cells, cells)) * 255).astype(np.uint8))
    return np.asarray(small.resize((size, size), Image.BICUBIC), dtype=np.float32) / 255


def sheet(count, paint):
    """`count` pictures side by side, each drawn large by paint(draw, i, x of its left side)."""
    out = Image.new('RGBA', (count * BIG, BIG))
    draw = ImageDraw.Draw(out)
    for i in range(count):
        paint(draw, i, i * BIG)
    return bleed(out.resize((count * SIZE, SIZE), Image.LANCZOS))


def bleed(image):
    """What is not seen has the colour of what is next to it: no dark rims when it is drawn small."""
    colours = np.asarray(image, dtype=np.float32)
    alpha = colours[..., 3:] / 255
    rgb, weight = colours[..., :3] * alpha, alpha
    filled, known = rgb.copy(), weight.copy()
    for wide in (5, 11, 23):
        filled += 0.02 * uniform_filter(filled, (wide, wide, 1))
        known += 0.02 * uniform_filter(known, (wide, wide, 1))
    out = np.where(alpha > 0.99, colours[..., :3], filled / np.maximum(known, 1e-4))
    return Image.fromarray(np.dstack([np.clip(out, 0, 255), colours[..., 3]]).astype(np.uint8), 'RGBA')


def lighter(colour, by):
    return tuple(int(c + (255 - c) * by) for c in colour) + (255,)


def darker(colour, by):
    return tuple(int(c * (1 - by)) for c in colour) + (255,)


def star_points(cx, cy, outer, inner, points, turn=0.0):
    return [(cx + r * math.sin(turn + math.pi * k / points), cy - r * math.cos(turn + math.pi * k / points))
            for k in range(2 * points) for r in [outer if k % 2 == 0 else inner]]


def heart_points(cx, cy, wide):
    out = []
    for k in range(120):
        t = k / 120 * math.tau
        out.append((cx + wide * math.sin(t) ** 3, cy - wide * (13 * math.cos(t) - 5 * math.cos(2 * t) - 2 * math.cos(3 * t) - math.cos(4 * t)) / 16.5))
    return out


def confetti(draw, i, x):
    """A pink strip, a gold star, a cyan disc, a mint curl."""
    mid = BIG / 2
    if i == 0:
        draw.polygon([(x + mid - 0.14 * BIG, 0.18 * BIG), (x + mid + 0.18 * BIG, 0.25 * BIG), (x + mid + 0.14 * BIG, 0.82 * BIG), (x + mid - 0.18 * BIG, 0.75 * BIG)], darker(PINK, 0.12))
        draw.polygon([(x + mid - 0.14 * BIG, 0.18 * BIG), (x + mid + 0.18 * BIG, 0.25 * BIG), (x + mid + 0.16 * BIG, 0.5 * BIG), (x + mid - 0.16 * BIG, 0.46 * BIG)], lighter(PINK, 0.2))
    elif i == 1:
        draw.polygon(star_points(x + mid, mid, 0.42 * BIG, 0.19 * BIG, 5), darker(GOLD, 0.06))
        draw.polygon(star_points(x + mid, mid, 0.31 * BIG, 0.13 * BIG, 5), lighter(GOLD, 0.4))
    elif i == 2:
        box = [x + 0.21 * BIG, 0.21 * BIG, x + 0.79 * BIG, 0.79 * BIG]
        draw.ellipse(box, darker(CYAN, 0.1))
        draw.chord(box, 150, 330, lighter(CYAN, 0.35))
    else:
        for k in range(70):
            t = k / 69
            r = 0.055 * BIG * (1 + 0.6 * math.cos(t * 9.5))
            cx, cy, lit = x + mid + 0.22 * BIG * math.sin(t * 9.5), BIG * (0.12 + 0.76 * t), 0.5 + 0.5 * math.cos(t * 9.5)
            draw.ellipse([cx - r, cy - 0.05 * BIG, cx + r, cy + 0.05 * BIG], lighter(MINT, 0.45 * lit) if lit > 0.5 else darker(MINT, 0.3 * (1 - lit)))


def heart(draw, i, x):
    """Felt hearts with a seam, in two reds."""
    colour = ((250, 82, 120), (255, 120, 160))[i]
    mid = BIG / 2
    draw.polygon(heart_points(x + mid, 0.47 * BIG, 0.42 * BIG), darker(colour, 0.22))
    draw.polygon(heart_points(x + mid, 0.45 * BIG, 0.385 * BIG), colour + (255,))
    seam = heart_points(x + mid, 0.45 * BIG, 0.31 * BIG)
    for k in range(0, len(seam), 6):
        draw.line([seam[k], seam[(k + 3) % len(seam)]], lighter(colour, 0.6), int(0.018 * BIG))
    draw.ellipse([x + 0.24 * BIG, 0.22 * BIG, x + 0.36 * BIG, 0.32 * BIG], lighter(colour, 0.55))


def note(draw, i, x):
    """Two notes, each in a colour of the tubes with a light rim."""
    colour = (CYAN, PINK)[i]
    for grow, tone in ((0.035 * BIG, (255, 255, 255, 255)), (0, colour + (255,))):
        def head(cx, cy):
            points = []
            for k in range(60):
                a = k / 60 * math.tau
                px, py = (0.125 * BIG + grow) * math.cos(a), (0.09 * BIG + grow) * math.sin(a)
                points.append((cx + px * 0.93 + py * 0.36, cy - px * 0.36 + py * 0.93))
            draw.polygon(points, tone)

        def bar(x0, y0, x1, y1):
            draw.rounded_rectangle([x0 - grow, y0 - grow, x1 + grow, y1 + grow], 0.02 * BIG + grow, tone)

        if i == 0:
            head(x + 0.40 * BIG, 0.74 * BIG)
            bar(x + 0.485 * BIG, 0.16 * BIG, x + 0.53 * BIG, 0.72 * BIG)
            for k in range(50):
                t = k / 49
                cx, cy, r = x + BIG * (0.52 + 0.20 * math.sin(t * 2.2)), BIG * (0.19 + 0.34 * t), BIG * (0.05 - 0.028 * t) + grow
                draw.ellipse([cx - r, cy - r, cx + r, cy + r], tone)
        else:
            head(x + 0.27 * BIG, 0.77 * BIG)
            head(x + 0.67 * BIG, 0.69 * BIG)
            bar(x + 0.355 * BIG, 0.24 * BIG, x + 0.395 * BIG, 0.75 * BIG)
            bar(x + 0.755 * BIG, 0.16 * BIG, x + 0.795 * BIG, 0.67 * BIG)
            draw.polygon([(x + 0.355 * BIG - grow, 0.24 * BIG - grow), (x + 0.795 * BIG + grow, 0.16 * BIG - grow),
                          (x + 0.795 * BIG + grow, 0.29 * BIG + grow), (x + 0.355 * BIG - grow, 0.37 * BIG + grow)], tone)


def coin(face):
    """The interface's coin on its way round: from the front, a little turned, further, and from the side."""
    face = Image.open(face).convert('RGBA').resize((SIZE, SIZE), Image.LANCZOS)
    out = Image.new('RGBA', (4 * SIZE, SIZE))
    for i, wide in enumerate((1, 0.78, 0.46, 0.14)):
        turned = face.resize((max(1, round(SIZE * wide)), SIZE), Image.LANCZOS)
        out.paste(turned, (i * SIZE + (SIZE - turned.width) // 2, 0))
    return out


def fluff(draw, i, x):
    """What toys are stuffed with, and threads of their skin."""
    rng = np.random.default_rng(i + 11)
    tone = ((250, 244, 236), (255, 206, 222), (206, 236, 250), (252, 236, 190))[i]
    for _ in range(26):
        a, r = rng.random() * math.tau, 0.20 * rng.random() ** 0.5 * BIG
        cx, cy, wide = x + BIG / 2 + r * math.cos(a), BIG / 2 + r * math.sin(a), (0.06 + 0.08 * rng.random()) * BIG
        draw.ellipse([cx - wide, cy - wide, cx + wide, cy + wide], darker(tone, 0.16 * rng.random()))
    for _ in range(16):
        a, bend = rng.random() * math.tau, rng.random() - 0.5
        line = [(x + BIG * (0.5 + (0.18 + 0.24 * t) * math.cos(a + bend * t)), BIG * (0.5 + (0.18 + 0.24 * t) * math.sin(a + bend * t))) for t in np.linspace(0, 1, 9)]
        draw.line(line, lighter(tone, 0.4), int(0.014 * BIG), joint='curve')


def bolt(draw, i, x):
    """Four small strokes of lightning; white, for they are given a colour."""
    rng = np.random.default_rng(i + 90)
    points = [(x + BIG * (0.5 + (0.20 * (rng.random() - 0.5) * 2 if 0 < k < 6 else 0)), BIG * (0.08 + 0.84 * k / 6)) for k in range(7)]
    for wide, light in ((0.09, 60), (0.045, 150), (0.018, 255)):
        draw.line(points, (255, 255, 255, light), int(wide * BIG), joint='curve')
    k = 2 + i % 3
    fork = [points[k], (points[k][0] + BIG * 0.13 * (1 if i % 2 else -1), points[k][1] + 0.12 * BIG)]
    draw.line(fork, (255, 255, 255, 200), int(0.02 * BIG))


def puff():
    """Smoke and dust: lit from above on the left."""
    out = Image.new('RGBA', (4 * SIZE, SIZE))
    y, x = np.mgrid[0:SIZE, 0:SIZE] / (SIZE - 1) * 2 - 1
    for i in range(4):
        rng = np.random.default_rng(i + 3)
        dense = np.zeros((SIZE, SIZE))
        light = np.zeros((SIZE, SIZE))
        for _ in range(20):
            a, r = rng.random() * math.tau, 0.48 * rng.random() ** 0.5
            cx, cy, wide = r * math.cos(a), r * math.sin(a), 0.18 + 0.22 * rng.random()
            near = np.clip(1 - ((x - cx) ** 2 + (y - cy) ** 2) / wide ** 2, 0, 1)
            light = np.where(near > dense, 0.5 - 0.5 * ((x - cx) * 0.6 + (y - cy) * 0.8) / wide, light)
            dense = np.maximum(dense, near)
        rough = 0.55 * noise(rng, SIZE, 9) + 0.45 * noise(rng, SIZE, 20)
        alpha = np.clip(dense ** 0.7 * (0.55 + 0.7 * rough) * np.clip(1.15 - np.hypot(x, y) * 1.2, 0, 1) * 1.2, 0, 1)
        shade = 0.72 + 0.28 * np.clip(light, 0, 1)
        tile = np.dstack([shade * 255, shade * 250, shade * 252, alpha * 255]).astype(np.uint8)
        out.paste(Image.fromarray(tile, 'RGBA').filter(ImageFilter.GaussianBlur(0.8)), (i * SIZE, 0))
    return out


def star():
    """A glint: four long rays and four short ones."""
    y, x = np.mgrid[0:SIZE, 0:SIZE] / (SIZE - 1) * 2 - 1
    r = np.hypot(x, y)
    turned_x, turned_y = (x + y) / math.sqrt(2), (x - y) / math.sqrt(2)
    rays = np.exp(-np.abs(x) * 26) * np.clip(1 - np.abs(y), 0, 1) ** 2 + np.exp(-np.abs(y) * 26) * np.clip(1 - np.abs(x), 0, 1) ** 2
    small = 0.6 * (np.exp(-np.abs(turned_x) * 34) + np.exp(-np.abs(turned_y) * 34)) * np.clip(1 - 1.9 * r, 0, 1) ** 2
    light = np.clip(rays + small + np.exp(-r * r * 16) * 0.8, 0, 1) * np.clip((1 - r) * 6, 0, 1)
    return Image.fromarray(np.dstack([np.full_like(light, 255)] * 3 + [light * 255]).astype(np.uint8), 'RGBA')


def bubble():
    """Soap: a rim in the colours of the rainbow, and two lights on it."""
    y, x = np.mgrid[0:SIZE, 0:SIZE] / (SIZE - 1) * 2 - 1
    r, a = np.hypot(x, y), np.arctan2(y, x)
    inside = np.clip((0.92 - r) * 40, 0, 1)
    rim = inside * np.clip((r - 0.55) / 0.37, 0, 1) ** 2.5
    colour = [0.72 + 0.28 * np.cos(a * 2 + r * 7 + k * 2.1) for k in range(3)]
    light = np.exp(-(((x + 0.42) / 0.16) ** 2 + ((y + 0.46) / 0.11) ** 2)) + 0.5 * np.exp(-(((x - 0.45) / 0.09) ** 2 + ((y - 0.5) / 0.07) ** 2))
    alpha = np.clip(0.75 * rim + 0.07 * inside + light, 0, 1)
    rgb = [np.clip(c * (1 - light) + light, 0, 1) * 255 for c in colour]
    return Image.fromarray(np.dstack(rgb + [alpha * 255]).astype(np.uint8), 'RGBA')


folder = sys.argv[1]
os.makedirs(folder, exist_ok=True)
for name, count, paint in (('confetti', 4, confetti), ('heart', 2, heart), ('note', 2, note), ('fluff', 4, fluff), ('bolt', 4, bolt)):
    sheet(count, paint).save(os.path.join(folder, name + '.png'), optimize=True)
for name, made in (('puff', puff), ('star', star), ('bubble', bubble),
                   ('coin', lambda: coin(os.path.join(folder, '..', 'gui', 'coin.png')))):
    made().save(os.path.join(folder, name + '.png'), optimize=True)
