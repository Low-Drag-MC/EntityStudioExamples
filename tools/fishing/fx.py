"""Draws what effects are made of.  python fx.py <textures/fx folder>"""
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from scipy.ndimage import gaussian_filter, uniform_filter

SIZE = 128
OVER = 4
BIG = SIZE * OVER

DEEP, WATER, WHITE = np.array([0.20, 0.38, 0.54]), np.array([0.58, 0.78, 0.92]), np.array([0.96, 1.0, 1.0])


def step(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def noise(rng, size, cells):
    small = Image.fromarray((rng.random((cells, cells)) * 255).astype(np.uint8))
    return np.asarray(small.resize((size, size), Image.BICUBIC), dtype=np.float32) / 255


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


def picture(rgb, alpha):
    return Image.fromarray(np.dstack([np.clip(rgb, 0, 1) * 255, np.clip(alpha, 0, 1) * 255]).astype(np.uint8), 'RGBA')


def side_by_side(tiles):
    wide, high = tiles[0].size
    out = Image.new('RGBA', (wide * len(tiles), high))
    for i, tile in enumerate(tiles):
        out.paste(tile, (i * wide, 0))
    return out


# ---- the splash: thrown up, held a moment, fallen back, in sixteen pictures

FRAMES, TILE, HIGH = 16, 256, 3.5
FALLS = 2.1


def thrown(seed):
    """All the drops of a splash, each (angle, out, up, radius, when it starts, how far out it starts, how much of water it is)."""
    rng = np.random.default_rng(seed)
    drops = []
    jets = 17
    for k in range(jets):
        a = (k + 0.8 * rng.random()) / jets * math.tau
        # seen from the side: high in the middle, low and far out at its edges
        edge = abs(math.cos(a)) ** 1.5
        up, out = (1.0 - 0.42 * edge) * (0.52 + 0.46 * rng.random()), 0.26 + 0.26 * edge + 0.14 * rng.random()
        for s in np.linspace(0.12, 1.0, 40):
            wide = 0.030 * (1.15 - 0.80 * s) * (0.75 + 0.5 * rng.random())
            drops.append((a + 0.05 * rng.normal(), out * (0.25 + 0.75 * s), up * s, wide, 0.015 * rng.random(), 0.055, 1))
        for _ in range(4):
            drops.append((a + 0.06 * rng.normal(), out * (0.95 + 0.25 * rng.random()), up * (0.92 + 0.16 * rng.random()), 0.010 + 0.014 * rng.random(), 0, 0.055, 1))
    for _ in range(300):
        s = rng.random() ** 0.7
        drops.append((rng.random() * math.tau, 0.08 + 0.28 * s, 0.36 * s, 0.017 * (1.25 - 0.6 * s), 0.02 * rng.random(), 0.055, 0.75))
    lean = rng.random() * math.tau
    for _ in range(46):
        s = rng.random() ** 0.8
        drops.append((lean + 1.6 * rng.normal(), 0.09 * s * rng.random(), 0.76 * s, 0.034 * (1.25 - 0.80 * s) * (0.7 + 0.6 * rng.random()), 0.20 + 0.06 * rng.random(), 0.012, 1))
    for _ in range(330):
        s = 0.35 + 0.72 * rng.random()
        drops.append((rng.random() * math.tau, (0.10 + 0.62 * rng.random()) * s, 0.98 * s, 0.0040 + 0.0085 * rng.random() ** 2, 0.12 * rng.random(), 0.06, 0.8))
    return drops


def splash(seed):
    """A crown of jets with a skin of water between them, a column that follows, and spray; its far side is drawn before its near one."""
    drops = thrown(seed)
    y_, x_ = np.mgrid[0:TILE, 0:TILE] / TILE
    streaks = np.asarray(Image.fromarray((np.random.default_rng(seed + 9).random((10, 90)) * 255).astype(np.uint8)).resize((TILE, 3 * TILE), Image.BICUBIC), dtype=np.float32) / 255
    ragged = noise(np.random.default_rng(seed + 50), TILE, 20)
    sheet = Image.new('RGBA', (4 * TILE, 4 * TILE))
    for f in range(FRAMES):
        now = 0.035 + 0.93 * (f / (FRAMES - 1)) ** 0.92
        sides = [np.zeros((TILE, TILE)), np.zeros((TILE, TILE))]
        for a, out, up, r, starts, off, water in drops:
            t = now - starts
            if t <= 0:
                continue
            high = up * t - 0.5 * FALLS * t * t
            if high < -0.02:
                continue
            r *= (1 - 0.45 * now) * (0.6 + 0.4 * min(1, t * 9))
            cx = 0.5 + (off + out * t) * math.cos(a)
            cy = 0.93 - high * HIGH + 0.20 * (off + out * t) * math.sin(a)
            # drawn out along the way it goes
            vx, vy = out * math.cos(a), (up - FALLS * t) * HIGH
            speed = math.hypot(vx, vy) + 1e-6
            long_ = 1 + min(1.4, 0.5 * speed)
            reach = r * long_ * 2.1
            x0, x1 = max(0, int((cx - reach) * TILE)), min(TILE, int((cx + reach) * TILE) + 2)
            y0, y1 = max(0, int((cy - reach) * TILE)), min(TILE, int((cy + reach) * TILE) + 2)
            if x0 >= x1 or y0 >= y1:
                continue
            dx, dy = x_[y0:y1, x0:x1] - cx, y_[y0:y1, x0:x1] - cy
            along, across = (dx * vx - dy * vy) / speed, (dx * vy + dy * vx) / speed
            blob = np.exp(-((along / (r * long_)) ** 2 + (across / r) ** 2) * 1.5) * water
            side = sides[1 if math.sin(a) > 0 else 0][y0:y1, x0:x1]
            np.maximum(side + 0.35 * blob, np.maximum(side, blob), out=side)
        rgb, alpha = np.zeros((TILE, TILE, 3)), np.zeros((TILE, TILE))
        # the streaks run up with the water
        run = int((0.55 * now - 0.5 * FALLS * now * now * 0.5) * HIGH * TILE) % (2 * TILE)
        streak = streaks[run:run + TILE]
        for k, field in enumerate(sides):
            solid = step(0.36, 0.60, field)
            edge = np.clip(solid * (1 - solid) * 4, 0, 1)
            dy, dx = np.gradient(gaussian_filter(np.minimum(field, 1.6), 1.0))
            lit = np.clip(0.42 - 1.6 * dx - 1.9 * dy, 0, 1)
            tone = np.clip((0.24 if k else 0.06) + 0.45 * lit + 0.75 * (streak - 0.45) + 0.36 * edge, 0, 1)[..., None]
            shade = np.where(tone < 0.5, DEEP + (WATER - DEEP) * tone * 2, WATER + (WHITE - WATER) * (tone * 2 - 1))
            cover = solid * np.clip(0.36 + 0.16 * step(0.9, 1.9, field) + 0.40 * edge + 1.1 * (streak - 0.5), 0.10, 0.97) * (1 if k else 0.7)
            rgb = shade * cover[..., None] + rgb * (1 - cover)[..., None]
            alpha = cover + alpha * (1 - cover)
        rgb /= np.maximum(alpha, 1e-4)[..., None]
        # spray hangs about it, thickest where the water comes from
        mist = gaussian_filter(np.minimum(sides[0] + sides[1], 1.4), 8) * 0.62 * (0.45 + 0.9 * ragged)
        whole = mist + alpha * (1 - np.clip(mist, 0, 1) * 0.5)
        rgb = (WHITE * 0.92 * mist[..., None] + rgb * alpha[..., None]) / np.maximum(mist + alpha, 1e-4)[..., None]
        # it goes over into the water without an end
        ground = step(0.0, 0.11, 0.985 - y_ - 0.05 * ragged - 0.10 * (2 * (x_ - 0.5)) ** 2)
        ground *= step(0.0, 0.05, x_) * step(1.0, 0.95, x_)
        frame = picture(rgb, np.clip(whole, 0, 1) * ground * (1 - 0.9 * step(0.70, 1.0, now)))
        sheet.paste(frame, (f % 4 * TILE, f // 4 * TILE))
    return bleed(sheet)


# ---- the rest of the water

def drop():
    """One drop, a long one, two that part, a few small ones."""
    tiles = []
    y, x = np.mgrid[0:SIZE, 0:SIZE] / (SIZE - 1) * 2 - 1
    for blobs in ([(0, 0, 0.52, 1)], [(0, 0.12, 0.34, 1.5), (0, -0.42, 0.20, 1.5)], [(-0.06, 0.34, 0.34, 1.1), (0.10, -0.42, 0.22, 1.1), (0.02, 0, 0.13, 2.0)],
                  [(-0.4, 0.3, 0.20, 1), (0.36, -0.02, 0.24, 1), (-0.1, -0.5, 0.15, 1), (0.1, 0.62, 0.11, 1)]):
        field, light = np.zeros_like(x), np.zeros_like(x)
        for cx, cy, r, long_ in blobs:
            field += np.exp(-(((x - cx) / r) ** 2 + ((y - cy) / (r * long_)) ** 2) * 1.1)
            light += np.exp(-(((x - cx + 0.32 * r) / (0.20 * r)) ** 2 + ((y - cy + 0.42 * r * long_) / (0.26 * r * long_)) ** 2))
        solid = step(0.34, 0.46, field)
        rim = np.clip(solid * step(0.95, 0.40, field), 0, 1)
        tone = np.clip(0.55 + 0.45 * rim + 0.22 * y, 0, 1)[..., None]
        rgb = DEEP + (WATER * 1.05 + 0.06 - DEEP) * tone
        rgb = rgb + (WHITE - rgb) * np.clip(light, 0, 1)[..., None]
        tiles.append(picture(rgb, solid * np.clip(0.50 + 0.45 * rim + light, 0, 1)))
    return bleed(side_by_side(tiles))


def foam():
    """Lace as it floats, seen from above."""
    tiles = []
    y, x = np.mgrid[0:SIZE, 0:SIZE] / (SIZE - 1) * 2 - 1
    for i in range(4):
        rng = np.random.default_rng(i + 40)
        near, second = np.full_like(x, 9.0), np.full_like(x, 9.0)
        for _ in range(64):
            cx, cy = rng.random(2) * 2.2 - 1.1
            away = np.hypot(x - cx, y - cy) * (0.8 + 0.5 * rng.random())
            second = np.where(away < near, near, np.minimum(second, away))
            near = np.minimum(near, away)
        lace = step(0.10, 0.015, second - near)
        ragged = noise(rng, SIZE, 6)
        whole = np.clip(1.25 - np.hypot(x, y) * 1.25 - 0.55 * (1 - ragged), 0, 1)
        alpha = np.clip(lace * step(0.0, 0.35, whole) + step(0.55, 1.0, whole) * 0.45 * noise(rng, SIZE, 24), 0, 1)
        rgb = WATER + (WHITE - WATER) * (0.35 + 0.65 * lace[..., None])
        tiles.append(picture(rgb, alpha * step(1.0, 0.86, np.hypot(x, y))))
    return bleed(side_by_side(tiles))


def ripple():
    """A ring that runs out over the water: light before, dark behind, and a second, fainter."""
    y, x = np.mgrid[0:2 * SIZE, 0:2 * SIZE] / (2 * SIZE - 1) * 2 - 1
    r, a = np.hypot(x, y), np.arctan2(y, x)
    wave = 0.012 * np.sin(a * 5 + 1) + 0.008 * np.sin(a * 9 + 2)
    first = np.exp(-((r - 0.86 - wave) / 0.030) ** 2)
    dark = np.exp(-((r - 0.78 - wave) / 0.045) ** 2)
    second = np.exp(-((r - 0.62 - wave) / 0.028) ** 2)
    third = np.exp(-((r - 0.40 - wave) / 0.030) ** 2)
    side = 0.62 + 0.38 * np.sin(a * 1.0 + 0.9)
    alpha = first * side + 0.30 * dark + 0.55 * second * side + 0.28 * third * side
    light = first + 0.6 * second + 0.3 * third
    tone = np.clip(light / (light + dark + 1e-3), 0, 1)[..., None]
    return picture(DEEP * 0.5 + (WHITE - DEEP * 0.5) * tone, alpha)


def bubble():
    """Air under water: a bright rim, a light above, the sea through it."""
    y, x = np.mgrid[0:SIZE, 0:SIZE] / (SIZE - 1) * 2 - 1
    r = np.hypot(x, y)
    inside = np.clip((0.90 - r) * 40, 0, 1)
    rim = inside * np.clip((r - 0.45) / 0.45, 0, 1) ** 2.2
    light = np.exp(-(((x + 0.34) / 0.17) ** 2 + ((y + 0.42) / 0.12) ** 2)) + 0.55 * inside * np.exp(-((r - 0.74) / 0.07) ** 2) * step(0.2, 0.9, y)
    alpha = np.clip(0.80 * rim * (0.65 - 0.35 * y) + 0.06 * inside + light, 0, 1)
    rgb = WATER + (WHITE - WATER) * np.clip(light + 0.4 * rim, 0, 1)[..., None]
    return bleed(picture(rgb, alpha))


# ---- what is not water

def cloud(seed, light, dark, thick, soft=0.8):
    """Four billows, lit from above on the left."""
    tiles = []
    y, x = np.mgrid[0:SIZE, 0:SIZE] / (SIZE - 1) * 2 - 1
    for i in range(4):
        rng = np.random.default_rng(seed + i)
        dense, lit = np.zeros_like(x), np.zeros_like(x)
        for _ in range(24):
            a, r = rng.random() * math.tau, 0.50 * rng.random() ** 0.5
            cx, cy, wide = r * math.cos(a), r * math.sin(a), 0.16 + 0.22 * rng.random()
            near = np.clip(1 - ((x - cx) ** 2 + (y - cy) ** 2) / wide ** 2, 0, 1)
            lit = np.where(near > dense, 0.5 - 0.5 * ((x - cx) * 0.6 + (y - cy) * 0.8) / wide, lit)
            dense = np.maximum(dense, near)
        rough = 0.55 * noise(rng, SIZE, 9) + 0.45 * noise(rng, SIZE, 20)
        alpha = np.clip(dense ** 0.7 * (0.5 + 0.75 * rough) * np.clip(1.15 - np.hypot(x, y) * 1.2, 0, 1) * thick, 0, 1)
        rgb = np.array(dark) + (np.array(light) - np.array(dark)) * np.clip(lit, 0, 1)[..., None]
        tiles.append(picture(rgb, alpha).filter(ImageFilter.GaussianBlur(soft)))
    return bleed(side_by_side(tiles))


def splinter():
    """What planks break into, painted red and green on one side as the boats are."""
    out = Image.new('RGBA', (4 * BIG, BIG))
    draw = ImageDraw.Draw(out)
    rng = np.random.default_rng(8)
    for i, (long_, wide, paint) in enumerate(((0.42, 0.10, (150, 62, 44)), (0.38, 0.055, (168, 120, 74)), (0.30, 0.13, (52, 92, 82)), (0.44, 0.035, (196, 150, 98)))):
        x, mid = i * BIG, BIG / 2
        top = [(x + mid + (k / 5 * 2 - 1) * wide * BIG, mid - (long_ - 0.16 * rng.random()) * BIG) for k in range(6)]
        low = [(x + mid + (1 - k / 5 * 2) * wide * BIG, mid + (long_ - 0.20 * rng.random()) * BIG) for k in range(6)]
        draw.polygon(top + low, tuple(int(c * 0.62) for c in (190, 142, 92)) + (255,))
        inner = [(px + 0.012 * BIG, py + 0.03 * BIG) for px, py in top] + [(px + 0.012 * BIG, py - 0.03 * BIG) for px, py in low]
        draw.polygon(inner, paint + (255,))
        for _ in range(9):
            gx = x + mid + (rng.random() * 1.7 - 0.85) * wide * BIG
            tone = tuple(int(c * (0.7 + 0.6 * rng.random())) for c in paint)
            draw.line([(gx, mid - 0.7 * long_ * BIG * rng.random()), (gx, mid + 0.7 * long_ * BIG * rng.random())], tone + (255,), int(0.010 * BIG))
    return bleed(out.resize((4 * SIZE, SIZE), Image.LANCZOS))


def star():
    """A glint: four long rays and four short ones."""
    y, x = np.mgrid[0:SIZE, 0:SIZE] / (SIZE - 1) * 2 - 1
    r = np.hypot(x, y)
    turned_x, turned_y = (x + y) / math.sqrt(2), (x - y) / math.sqrt(2)
    rays = np.exp(-np.abs(x) * 26) * np.clip(1 - np.abs(y), 0, 1) ** 2 + np.exp(-np.abs(y) * 26) * np.clip(1 - np.abs(x), 0, 1) ** 2
    small = 0.6 * (np.exp(-np.abs(turned_x) * 34) + np.exp(-np.abs(turned_y) * 34)) * np.clip(1 - 1.9 * r, 0, 1) ** 2
    light = np.clip(rays + small + np.exp(-r * r * 16) * 0.8, 0, 1) * np.clip((1 - r) * 6, 0, 1)
    return picture(np.ones((SIZE, SIZE, 3)), light)


def pearl():
    y, x = np.mgrid[0:SIZE, 0:SIZE] / (SIZE - 1) * 2 - 1
    r = np.hypot(x, y) / 0.86
    z = np.sqrt(np.clip(1 - r * r, 0, 1))
    lit = np.clip((-0.45 * x - 0.65 * y) / 0.86 + 0.62 * z, 0, 1)
    shine = np.exp(-(((x + 0.30) / 0.15) ** 2 + ((y + 0.36) / 0.12) ** 2))
    tint = np.dstack([0.05 * np.cos(4 * z + k * 2.1) for k in range(3)])
    rgb = np.array([0.52, 0.48, 0.56]) + (np.array([1.0, 0.96, 0.93]) - np.array([0.52, 0.48, 0.56])) * (lit ** 0.8)[..., None] + tint
    return bleed(picture(rgb + (1 - rgb) * shine[..., None], np.clip((1 - r) * 40, 0, 1)))


def glow():
    """Soft light, thinner towards its rim than a lamp's own halo."""
    y, x = np.mgrid[0:SIZE, 0:SIZE] / (SIZE - 1) * 2 - 1
    r = np.hypot(x, y)
    return picture(np.ones((SIZE, SIZE, 3)), np.clip(np.exp(-r * r * 5.5) - 0.004, 0, 1))


folder = sys.argv[1]
os.makedirs(folder, exist_ok=True)
for name, made in (('splash', lambda: splash(3)), ('drop', drop), ('foam', foam), ('ripple', ripple), ('bubble', bubble),
                   ('ink', lambda: cloud(20, (0.075, 0.07, 0.15), (0.012, 0.012, 0.03), 1.15, 3)),
                   ('mist', lambda: cloud(3, (0.92, 0.98, 1.0), (0.52, 0.64, 0.72), 1.0)),
                   ('splinter', splinter), ('star', star), ('pearl', pearl), ('glow', glow)):
    made().save(os.path.join(folder, name + '.png'), optimize=True)
