"""Draws what effects are made of and Blender is not needed for.  python fx.py <textures/fx folder>"""
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

SIZE = 128
OVER = 4


def noise(rng, size, cells):
    small = Image.fromarray((rng.random((cells, cells)) * 255).astype(np.uint8))
    return np.asarray(small.resize((size, size), Image.BICUBIC), dtype=np.float32) / 255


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
        round_ = np.clip(1.15 - np.hypot(x, y) * 1.2, 0, 1)
        alpha = np.clip(dense ** 0.7 * (0.55 + 0.7 * rough) * round_ * 1.2, 0, 1)
        shade = 0.72 + 0.28 * np.clip(light, 0, 1)
        tile = np.dstack([shade * 255, shade * 252, shade * 246, alpha * 255]).astype(np.uint8)
        out.paste(Image.fromarray(tile, 'RGBA').filter(ImageFilter.GaussianBlur(0.8)), (i * SIZE, 0))
    return out


def flame():
    """Four tongues of a small fire, white in the middle."""
    out = Image.new('RGBA', (4 * SIZE, SIZE))
    v, u = np.mgrid[0:SIZE, 0:SIZE] / (SIZE - 1)
    for i in range(4):
        rng = np.random.default_rng(i + 40)
        high = 1 - v
        sway = 0.10 * np.sin(high * 5 + i * 1.7) * high + 0.05 * (noise(rng, SIZE, 6) - 0.5)
        wide = 0.30 * np.sqrt(np.clip(high * 3.2, 0, 1)) * np.clip(1 - high, 0, 1) ** 0.75 + 1e-3
        off = np.abs(u - 0.5 - sway) / wide
        body = np.clip(1.15 - off, 0, 1) * np.clip(high * 9, 0, 1) * np.clip((1 - high) * 4, 0, 1)
        body = np.clip(body * (0.75 + 0.5 * noise(rng, SIZE, 8)), 0, 1)
        core = np.clip(body * 1.5 - 0.35, 0, 1) * np.clip(1.2 - high * 1.3, 0, 1)
        red, green, blue = np.ones_like(body), 0.30 + 0.62 * core, 0.06 + 0.55 * core ** 2
        tile = np.dstack([red * 255, green * 255, blue * 255, np.clip(body * 1.3, 0, 1) * 255]).astype(np.uint8)
        out.paste(Image.fromarray(tile, 'RGBA'), (i * SIZE, 0))
    return out


def star_points(cx, cy, outer, inner, points, turn=0.0):
    return [(cx + r * math.sin(turn + math.pi * k / points), cy - r * math.cos(turn + math.pi * k / points))
            for k in range(2 * points) for r in [outer if k % 2 == 0 else inner]]


def confetti():
    """Paper: a red strip, a gold star, a green disc, a blue ribbon that curls."""
    big = SIZE * OVER
    out = Image.new('RGBA', (4 * big, big))
    draw = ImageDraw.Draw(out)
    mid = big / 2
    draw.polygon([(mid - 0.12 * big, 0.2 * big), (mid + 0.16 * big, 0.26 * big), (mid + 0.12 * big, 0.8 * big), (mid - 0.16 * big, 0.74 * big)], (222, 62, 48, 255))
    draw.polygon([(mid - 0.12 * big, 0.2 * big), (mid + 0.16 * big, 0.26 * big), (mid + 0.14 * big, 0.5 * big), (mid - 0.14 * big, 0.46 * big)], (240, 92, 72, 255))
    draw.polygon(star_points(1.5 * big, mid, 0.40 * big, 0.17 * big, 5), (244, 190, 66, 255))
    draw.polygon(star_points(1.5 * big, mid, 0.30 * big, 0.12 * big, 5), (255, 222, 122, 255))
    draw.ellipse([2.22 * big, 0.22 * big, 2.78 * big, 0.78 * big], (74, 168, 98, 255))
    draw.chord([2.22 * big, 0.22 * big, 2.78 * big, 0.78 * big], 150, 330, (116, 200, 132, 255))
    for k in range(60):
        t = k / 59
        x, y = 3.5 * big + 0.22 * big * math.sin(t * 9.5), big * (0.12 + 0.76 * t)
        r = 0.055 * big * (1 + 0.6 * math.cos(t * 9.5))
        lit = 0.5 + 0.5 * math.cos(t * 9.5)
        draw.ellipse([x - r, y - 0.05 * big, x + r, y + 0.05 * big], (int(50 + 60 * lit), int(104 + 70 * lit), int(190 + 40 * lit), 255))
    return out.resize((4 * SIZE, SIZE), Image.LANCZOS)


def star():
    """A glint: four long rays and four short ones."""
    y, x = np.mgrid[0:SIZE, 0:SIZE] / (SIZE - 1) * 2 - 1
    r = np.hypot(x, y)
    turned_x, turned_y = (x + y) / math.sqrt(2), (x - y) / math.sqrt(2)
    rays = np.exp(-np.abs(x) * 26) * np.clip(1 - np.abs(y), 0, 1) ** 2 + np.exp(-np.abs(y) * 26) * np.clip(1 - np.abs(x), 0, 1) ** 2
    small = 0.6 * (np.exp(-np.abs(turned_x) * 34) + np.exp(-np.abs(turned_y) * 34)) * np.clip(1 - 1.9 * r, 0, 1) ** 2
    glow = np.exp(-r * r * 16) * 0.8
    light = np.clip(rays + small + glow, 0, 1) * np.clip((1 - r) * 6, 0, 1)
    return Image.fromarray(np.dstack([np.full_like(light, 255), np.full_like(light, 255), np.full_like(light, 255), light * 255]).astype(np.uint8), 'RGBA')


def zed():
    """What comes out of a cat that sleeps: written with a soft pencil."""
    big = SIZE * OVER
    out = Image.new('L', (big, big))
    draw = ImageDraw.Draw(out)
    line = [(0.24, 0.22), (0.76, 0.20), (0.27, 0.79), (0.78, 0.77)]
    for (x0, y0), (x1, y1) in zip(line, line[1:]):
        for k in range(200):
            t = k / 199
            x = (x0 + (x1 - x0) * t + 0.006 * math.sin(t * 9)) * big
            y = (y0 + (y1 - y0) * t + 0.008 * math.sin(t * 7 + 1)) * big
            r = (0.045 + 0.008 * math.sin(t * 5)) * big
            draw.ellipse([x - r, y - r, x + r, y + r], 255)
    alpha = np.asarray(out.resize((SIZE, SIZE), Image.LANCZOS), dtype=np.float32) / 255
    grain = np.random.default_rng(5).random((SIZE, SIZE))
    alpha *= 0.75 + 0.25 * grain
    return Image.fromarray(np.dstack([np.full_like(alpha, 255), np.full_like(alpha, 250), np.full_like(alpha, 238), alpha * 255]).astype(np.uint8), 'RGBA')


def crumble():
    """Chalk dust, for what is drawn on the floor."""
    out = Image.new('RGBA', (4 * SIZE, SIZE))
    y, x = np.mgrid[0:SIZE, 0:SIZE] / (SIZE - 1) * 2 - 1
    for i in range(4):
        rng = np.random.default_rng(i + 60)
        grains = np.zeros((SIZE, SIZE))
        for _ in range(26):
            a, r = rng.random() * math.tau, 0.8 * rng.random() ** 0.7
            wide = 0.03 + 0.06 * rng.random()
            grains = np.maximum(grains, np.clip(1.6 - np.hypot(x - r * math.cos(a), y - r * math.sin(a)) / wide * 1.4, 0, 1))
        veil = np.clip(1 - np.hypot(x, y), 0, 1) ** 1.5 * 0.35
        alpha = np.clip(np.maximum(grains, veil), 0, 1)
        out.paste(Image.fromarray(np.dstack([np.full_like(alpha, 245), np.full_like(alpha, 246), np.full_like(alpha, 250), alpha * 255]).astype(np.uint8), 'RGBA'), (i * SIZE, 0))
    return out


folder = sys.argv[1]
os.makedirs(folder, exist_ok=True)
for name, made in (('puff', puff), ('flame', flame), ('confetti', confetti), ('star', star), ('zed', zed), ('dust', crumble)):
    made().save(os.path.join(folder, name + '.png'), optimize=True)
