"""python tools/ai_playground/colossus/fx.py: what flies about in the valley. What is pale gets its colour in the game."""
import math
import os

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

from hud import noise, smooth

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', '..', 'src', 'main', 'resources_ai_playground', 'assets',
                   'es_examples_colossus', 'textures', 'fx')
TAU = 2 * math.pi


def keep(name, cells):
    """Pictures of (colour, alpha) beside one another; under what is clear its nearest colour runs on, so no rim shows."""
    out = []
    for color, alpha in cells:
        solid = Image.fromarray((np.clip(np.dstack([color * alpha[..., None], alpha]), 0, 1) * 255 + 0.5).astype(np.uint8))
        spread = np.asarray(solid.filter(ImageFilter.GaussianBlur(3)), np.float32) / 255
        under = spread[..., :3] / np.maximum(spread[..., 3:], 1e-3)
        mix = smooth(0.0, 0.5, alpha)[..., None]
        out.append(np.dstack([color * mix + np.clip(under, 0, 1) * (1 - mix), alpha]))
    sheet = np.concatenate(out, axis=1)
    Image.fromarray((np.clip(sheet, 0, 1) * 255 + 0.5).astype(np.uint8)).save(os.path.join(OUT, name + '.png'))
    print(name, sheet.shape[1], sheet.shape[0])


def shrink(a, times):
    h, w = a.shape[0] // times, a.shape[1] // times
    return a.reshape(h, times, w, times, *a.shape[2:]).mean(axis=(1, 3))


def grid(size):
    y, x = np.mgrid[0:size, 0:size] + 0.5
    return x / size * 2 - 1, y / size * 2 - 1


def puffs(size=128):
    """Dust that billows, lit from above."""
    cells = []
    for seed in range(4):
        random = np.random.default_rng(100 + seed)
        x, y = grid(size)
        height = np.zeros((size, size))
        for _ in range(26):
            turn, out = random.random() * TAU, math.sqrt(random.random()) * 0.52
            r = 0.16 + 0.24 * random.random() * (1 - out)
            cx, cy = math.cos(turn) * out, math.sin(turn) * out * 0.9
            dome = np.clip(1 - ((x - cx) ** 2 + (y - cy) ** 2) / r ** 2, 0, 1)
            height = np.maximum(height, np.sqrt(dome) * r + 0.25 * (0.6 - out))
        grain = noise((size, size), (12, 12), seed) * 0.6 + noise((size, size), (30, 30), seed + 9) * 0.4
        height += 0.07 * grain * (height > 0)
        soft = np.asarray(Image.fromarray((height * 255).clip(0, 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(2.2)), np.float32) / 255
        gy, gx = np.gradient(soft * size / 2 * 0.9)
        lit = np.clip(0.66 + 0.30 * gy - 0.16 * gx + 0.10 * (soft - 0.3), 0, 1)
        far = np.hypot(x, y)
        alpha = smooth(0.03, 0.42, soft + 0.16 * (grain - 0.5)) * (1 - smooth(0.62, 0.97, far))
        color = np.array([0.60, 0.56, 0.52]) * (1 - lit[..., None]) + np.array([1.0, 0.98, 0.95]) * lit[..., None]
        cells.append((color, alpha))
    keep('puff', cells)


def lumps(name, dark, light, seed, count=4, size=64, grass=False):
    """Clods of soil or bits of stone: broken faces, each in its own light."""
    cells = []
    for k in range(count):
        random = np.random.default_rng(seed + k)
        big = size * 4
        x, y = grid(big)
        turn = np.arctan2(y, x)
        reach = 0.62 + sum(a * np.cos(n * turn + p) for n, a, p in
                           [(2, 0.10, random.random() * TAU), (3, 0.08, random.random() * TAU), (5, 0.05, random.random() * TAU), (9, 0.03, random.random() * TAU)])
        far = np.hypot(x, y)
        inside = 1 - smooth(reach - 0.015, reach + 0.015, far)
        points = [(random.random() * 1.5 - 0.75, random.random() * 1.5 - 0.75) for _ in range(9)]
        d = np.stack([(x - a) ** 2 + (y - b) ** 2 for a, b in points])
        face = d.argmin(0)
        two = np.sort(d, 0)
        ridge = smooth(0.0, 0.10, two[1] - two[0])
        shade = np.array([0.35 + 0.65 * random.random() for _ in points])[face]
        lit = np.clip(0.55 * shade + 0.42 * (-y * 0.5 + 0.5) + 0.10 * (1 - ridge), 0, 1)
        lit *= 0.8 + 0.4 * noise((big, big), (40, 40), seed + k)
        color = np.array(dark) * (1 - lit[..., None]) + np.array(light) * lit[..., None]
        color *= (0.55 + 0.45 * smooth(0.0, 0.16, reach - far))[..., None]
        color, alpha = shrink(color, 4), shrink(inside, 4)
        if grass and k < 2:
            layer = Image.new('RGBA', (big, big), (0, 0, 0, 0))
            draw = ImageDraw.Draw(layer)
            for _ in range(26):
                a = big / 2 + (random.random() - 0.5) * big * 0.55
                b = big * (0.30 + 0.12 * random.random())
                tip = (a + (random.random() - 0.5) * 60, b - big * (0.10 + 0.17 * random.random()))
                green = (int(70 + 60 * random.random()), int(120 + 60 * random.random()), 30, 255)
                draw.polygon([(a - 6, b + 14), (a + 6, b + 14), tip], fill=green)
            blades = shrink(np.asarray(layer, np.float32) / 255, 4)
            over = blades[..., 3]
            color = color * (1 - over[..., None]) + blades[..., :3]
            alpha = np.maximum(alpha, over)
        cells.append((color, alpha))
    keep(name, cells)


def leaves(size=64):
    cells = []
    dyes = [((0.16, 0.30, 0.05), (0.50, 0.66, 0.16)), ((0.24, 0.36, 0.06), (0.62, 0.72, 0.20)),
            ((0.12, 0.26, 0.05), (0.38, 0.58, 0.14)), ((0.36, 0.34, 0.08), (0.74, 0.68, 0.24))]
    for k, (dark, light) in enumerate(dyes):
        x, y = grid(size * 4)
        turn = 0.5 + 0.9 * k
        u, v = x * math.cos(turn) + y * math.sin(turn), -x * math.sin(turn) + y * math.cos(turn)
        v = v - 0.12 * np.sin(u * 2.4 + k)
        along = np.clip(u / 0.86, -1, 1)
        wide = (0.30 if k < 3 else 0.12) * (1 - along ** 2) ** 0.8 * (1 - 0.3 * along)
        inside = 1 - smooth(-0.012, 0.012, np.abs(v) - wide)
        rib = np.exp(-(v / 0.022) ** 2) + 0.35 * np.exp(-((np.abs(v) * 1.4 - (u * 5 % 1) * 0.25) / 0.03) ** 2)
        lit = np.clip(0.55 + 0.9 * v * (1 if k % 2 else -1) / 0.3 * 0.5 + 0.3 * rib, 0, 1)[..., None]
        cells.append((shrink(np.array(dark) * (1 - lit) + np.array(light) * lit, 4), shrink(inside, 4)))
    keep('leaf', cells)


def petals(size=64):
    cells = []
    for k in range(4):
        x, y = grid(size * 4)
        turn, squeeze = 0.4 + 1.3 * k, (0.95, 0.55, 0.8, 0.35)[k]
        u, v = x * math.cos(turn) + y * math.sin(turn), (-x * math.sin(turn) + y * math.cos(turn)) / squeeze
        t = np.clip((u + 0.78) / 1.5, 0, 1)
        wide = 0.52 * np.sin(np.pi * t ** 0.85) ** 0.75
        notch = 0.72 - 0.16 * np.exp(-(v / 0.10) ** 2)
        inside = (1 - smooth(-0.012, 0.012, np.abs(v) - wide)) * (1 - smooth(-0.012, 0.012, u - notch))
        lit = np.clip(0.35 + 0.75 * t - 0.25 * np.abs(v), 0, 1)[..., None]
        color = np.array([0.95, 0.50, 0.62]) * (1 - lit) + np.array([1.0, 0.90, 0.93]) * lit
        color *= (1 - 0.10 * np.abs(np.sin(v * 16)) ** 6 - (0.12 if k % 2 else 0) * (v > 0))[..., None]
        cells.append((shrink(color, 4), shrink(inside, 4)))
    keep('petal', cells)


def shards(size=64):
    """Two of the mirror, with the light still in them, and two of its bronze."""
    cells = []
    for k in range(4):
        random = np.random.default_rng(300 + k)
        big = size * 4
        corners = sorted(random.random(4 if k % 2 else 3) * TAU)
        image = Image.new('L', (big, big), 0)
        points = [(big / 2 + math.cos(a) * big * (0.30 + 0.16 * random.random()), big / 2 + math.sin(a) * big * (0.30 + 0.16 * random.random())) for a in corners]
        if len(points) == 3:
            points = [(big * 0.5, big * 0.05), (big * 0.80, big * 0.80), (big * (0.18 + 0.1 * k), big * 0.70)]
        ImageDraw.Draw(image).polygon(points, fill=255)
        inside = np.asarray(image, np.float32) / 255
        inner = np.asarray(image.filter(ImageFilter.GaussianBlur(7)), np.float32) / 255
        rim = np.clip(1 - (inner - 0.5) * 2.6, 0, 1)
        x, y = grid(big)
        sweep = 0.5 + 0.5 * np.sin((x * 0.8 + y) * 5 + k)
        if k < 2:
            color = np.array([0.20, 0.62, 0.74]) * (1 - sweep[..., None]) + np.array([0.88, 1.0, 1.0]) * sweep[..., None]
            color = color * (1 - rim[..., None]) + rim[..., None] * [1.0, 1.0, 1.0]
        else:
            color = np.array([0.36, 0.23, 0.09]) * (1 - sweep[..., None]) + np.array([0.86, 0.64, 0.30]) * sweep[..., None]
            color = color * (1 - 0.6 * rim[..., None]) + 0.6 * rim[..., None] * [1.0, 0.86, 0.52]
        cells.append((shrink(color, 4), shrink(inside, 4)))
    keep('shard', cells)


def cranes(size=128):
    """A crane from behind, its wings in four places of one beat."""
    cells = []
    for lift in (0.62, 0.18, -0.42, 0.10):
        big = size * 4
        layer = Image.new('RGBA', (big, big), (0, 0, 0, 0))
        draw = ImageDraw.Draw(layer)
        m = big / 2

        def at(x, y):
            return m + x * m, m - y * m

        for side in (-1, 1):
            elbow, tip = (0.40 * side, 0.52 * lift + 0.06), (0.92 * side, lift * 0.95 - 0.04)
            wing = [at(0.05 * side, 0.05), at(*elbow), at(*tip), at(0.80 * side, lift * 0.62 - 0.14), at(0.42 * side, 0.34 * lift - 0.16), at(0.05 * side, -0.10)]
            draw.polygon(wing, fill=(244, 242, 236, 255))
            quills = [at(*tip), at(0.80 * side, lift * 0.62 - 0.14), at(0.55 * side, 0.45 * lift - 0.16), at(0.60 * side, 0.60 * lift - 0.05)]
            draw.polygon(quills, fill=(48, 46, 52, 255))
            draw.line([at(0.05 * side, 0.03), at(*elbow), at(*tip)], fill=(255, 255, 255, 255), width=9, joint='curve')
        draw.ellipse([*at(-0.10, 0.13), *at(0.10, -0.17)], fill=(232, 230, 226, 255))
        draw.polygon([at(-0.05, -0.12), at(0.05, -0.12), at(0.02, -0.36), at(-0.02, -0.36)], fill=(60, 56, 60, 255))
        draw.ellipse([*at(-0.045, 0.24), *at(0.045, 0.14)], fill=(214, 74, 58, 255))
        a = np.asarray(layer, np.float32) / 255
        rgb = shrink(a[..., :3] * a[..., 3:], 4)
        alpha = shrink(a[..., 3], 4)
        cells.append((rgb / np.maximum(alpha, 1e-3)[..., None], alpha))
    keep('crane', cells)


def cracks(size=512):
    """Where something came down: the turf torn up, cracks running out of it."""
    big = size * 2
    random = np.random.default_rng(77)
    image = Image.new('L', (big, big), 0)
    draw = ImageDraw.Draw(image)
    m = big / 2

    def run(x, y, turn, wide, long):
        while long > 0 and wide > 0.8:
            step = 14 + 20 * random.random()
            turn += (random.random() - 0.5) * 1.1
            nx, ny = x + math.cos(turn) * step, y + math.sin(turn) * step
            draw.line([(x, y), (nx, ny)], fill=255, width=max(1, int(wide)))
            draw.ellipse([nx - wide / 2, ny - wide / 2, nx + wide / 2, ny + wide / 2], fill=255)
            if random.random() < 0.20:
                run(nx, ny, turn + random.choice([-0.8, 0.8]), wide * 0.6, long * 0.5)
            x, y, wide, long = nx, ny, wide * 0.965, long - step

    for i in range(17):
        turn = i / 17 * TAU + random.random() * 0.3
        run(m + math.cos(turn) * 60, m + math.sin(turn) * 60, turn, 11, m * (0.55 + 0.38 * random.random()))
    lines = np.asarray(image, np.float32) / 255
    wide = np.asarray(image.filter(ImageFilter.GaussianBlur(9)), np.float32) / 255
    x, y = grid(big)
    far = np.hypot(x, y)
    grain = noise((big, big), (60, 60), 5) * 0.6 + noise((big, big), (170, 170), 6) * 0.4
    pit = (1 - smooth(0.24, 0.62, far + 0.45 * (grain - 0.5)))
    soil = np.maximum(pit * 0.96, smooth(0.10, 0.5, wide + 0.35 * (grain - 0.5) * (wide > 0.03)) * 0.85) * (1 - smooth(0.80, 0.98, far))
    dirt = np.array([0.15, 0.10, 0.06]) * (1 - grain[..., None]) + np.array([0.42, 0.31, 0.20]) * grain[..., None]
    color = dirt * (1 - 0.66 * lines[..., None]) * (0.6 + 0.4 * smooth(0.0, 0.3, far))[..., None]
    alpha = np.maximum(soil, lines * (1 - smooth(0.86, 0.99, far)) * 0.80)
    keep('crack', [(shrink(color, 2), shrink(alpha, 2))])


if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    puffs()
    lumps('clod', (0.12, 0.08, 0.045), (0.50, 0.36, 0.22), 200, grass=True)
    lumps('stone', (0.20, 0.20, 0.19), (0.78, 0.76, 0.70), 240)
    leaves()
    petals()
    shards()
    cranes()
    cracks()
