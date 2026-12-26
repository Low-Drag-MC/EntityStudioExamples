"""python sky.py <textures folder> [name...]: the night painted on the inside of the glass, its moon, the dawn, clouds, and what water does.

sky_*.png go once round (u from +x by +z, as atan2(z, x)) and from 6 degrees under the horizon (v = 1) up to the zenith (v = 0).
"""
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter
from scipy.ndimage import gaussian_filter, map_coordinates

LOW, HIGH = -6.0, 90.0
# where the moon stands and where the sun comes up, in the bottle's axes: SeaLook has them too
MOON = np.array((-0.30, 0.42, 0.86)) / np.linalg.norm((-0.30, 0.42, 0.86))
SUN = np.array((0.16, 0.13, 0.98)) / np.linalg.norm((0.16, 0.13, 0.98))


def ways(w, h):
    """The way each pixel looks."""
    v, u = np.mgrid[0:h, 0:w]
    a = 2 * np.pi * (u + 0.5) / w
    e = np.radians(HIGH - (HIGH - LOW) * (v + 0.5) / h)
    return np.stack([np.cos(e) * np.cos(a), np.sin(e), np.cos(e) * np.sin(a)], axis=2), a, e


class Noise:
    """Smooth noise in space, so that the sky has no seam and no pole."""

    def __init__(self, seed, n=64):
        self.n = n
        self.values = np.random.default_rng(seed).standard_normal((n, n, n)).astype(np.float32)

    def at(self, q, scale):
        c = [(q[..., i] * scale + 17.3 * i) % self.n for i in range(3)]
        return map_coordinates(self.values, c, order=3, mode='grid-wrap', prefilter=False)

    def fbm(self, q, scale, octaves=5, fall=0.5):
        out, high, total = 0, 1.0, 0
        for k in range(octaves):
            out = out + high * self.at(q + 3.7 * k, scale * 2 ** k)
            total += high * high
            high *= fall
        return out / math.sqrt(total) * 1.6


def smooth(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def mix(a, b, t):
    t = np.asarray(t)[..., None] if np.ndim(t) else t
    return np.asarray(a) * (1 - t) + np.asarray(b) * t


def turned(way):
    """Two ways across `way`: to its right as seen from within, and up."""
    side = np.cross(way, (0, 1, 0))
    side /= np.linalg.norm(side)
    return side, np.cross(side, way)


def towards(azimuth, elevation):
    a, e = math.radians(azimuth), math.radians(elevation)
    return np.array((math.cos(e) * math.cos(a), math.sin(e), math.cos(e) * math.sin(a)))


# pictures among the stars: points in degrees about their middle, and which are joined
FIGURES = {
    # the old one, with its light
    'old': ((118, 47, 1.9), [(-9, 0), (-6, 2.5), (-1, 3.5), (4, 2.4), (8, 0.6), (11, 3.2), (11, -2.6), (4, -1.6), (-2, -2.6), (-6.5, -1.6), (-1.5, 6.5), (-1.5, 8.2)],
            [(0, 1), (1, 2), (2, 3), (3, 4), (4, 5), (5, 6), (6, 4), (4, 7), (7, 8), (8, 9), (9, 0), (2, 10), (10, 11)]),
    'boat': ((58, 32, 1.4), [(-6, 0), (-4, -3), (4, -3), (6, 0), (0, 0), (0, 8), (5, 1.4)], [(0, 1), (1, 2), (2, 3), (3, 4), (4, 0), (4, 5), (5, 6), (6, 4)]),
    'key': ((25, 58, 1.3), [(-6, 0), (-8, 1.8), (-10, 0), (-8, -1.8), (6, 0), (6, -3), (3.6, 0), (3.6, -2.2)], [(0, 1), (1, 2), (2, 3), (3, 0), (0, 6), (6, 4), (4, 5), (6, 7)]),
    'umbrella': ((165, 30, 1.3), [(-6, 0), (-4, 4), (0, 5.8), (4, 4), (6, 0), (0, 0), (0, -5), (1.4, -6.4), (2.8, -5)], [(0, 1), (1, 2), (2, 3), (3, 4), (4, 5), (5, 0), (2, 5), (5, 6), (6, 7), (7, 8)]),
    'hook': ((205, 52, 1.2), [(0, 7), (0, 0), (-1.2, -3), (-3.8, -4), (-6, -2.4), (-6, 0), (-4.6, -0.6)], [(0, 1), (1, 2), (2, 3), (3, 4), (4, 5), (5, 6)]),
    'cup': ((285, 38, 1.4), [(-4, 3), (-3, -3), (3, -3), (4, 3), (6.4, 2), (6.2, -0.8), (3.5, -1.2)], [(0, 1), (1, 2), (2, 3), (3, 0), (3, 4), (4, 5), (5, 6)]),
    'bow': ((330, 60, 1.2), [(-6, 2), (-6, -3), (0, 0), (6, 3), (6, -2.4)], [(0, 1), (1, 2), (2, 0), (2, 3), (3, 4), (4, 2)]),
}


def night(w=3072, h=1024):
    q, a, e = ways(w, h)
    n = Noise(1)
    up = np.clip(q[..., 1], 0, 1)
    brush = n.fbm(q * np.array([1, 3.0, 1]), 6, 4)
    lift = np.clip(up + 0.025 * brush * (1 - up), 0, 1)
    rgb = mix((0.105, 0.275, 0.345), (0.050, 0.115, 0.235), smooth(0.0, 0.20, lift))
    rgb = mix(rgb, (0.026, 0.050, 0.140), smooth(0.14, 0.50, lift))
    rgb = mix(rgb, (0.018, 0.030, 0.095), smooth(0.45, 0.95, lift))
    # a river of light from the neck to the far end, a little aside
    axis = np.array((0.78, 0.46, 0.18))
    axis /= np.linalg.norm(axis)
    off = q @ axis + 0.10 * n.fbm(q, 2.2, 4)
    band = np.exp(-(off / 0.20) ** 2)
    dust = n.fbm(q, 5, 6, 0.62)
    river = band * np.clip(0.60 + 0.42 * dust, 0, 2) * smooth(0.02, 0.3, up)
    dark = np.exp(-((off - 0.03) / 0.055) ** 2) * smooth(-0.2, 1.0, n.fbm(q, 4, 5, 0.6))
    rgb += river[..., None] * np.array((0.085, 0.105, 0.165))
    rgb += (band ** 3 * np.clip(dust, 0, 2) * smooth(0.02, 0.3, up))[..., None] * np.array((0.075, 0.050, 0.080))
    rgb *= (1 - 0.62 * dark * band)[..., None]
    # about the moon
    near = np.arccos(np.clip(q @ MOON, -1, 1))
    rgb += np.exp(-near / 0.10)[..., None] * np.array((0.16, 0.20, 0.27)) + np.exp(-near / 0.36)[..., None] * np.array((0.050, 0.075, 0.115))
    # banks of cloud over the horizon, one behind the other, their edges lit from the moon's side
    lit = 0.45 + 0.55 * np.exp(-near / 0.75)
    for k, (foot, high, tone) in enumerate(((9.0, 6.5, (0.075, 0.125, 0.235)), (5.4, 5.0, (0.090, 0.155, 0.270)), (1.6, 3.4, (0.105, 0.195, 0.300)))):
        far = np.stack([np.cos(a), np.zeros_like(a) + k, np.sin(a)], axis=2)
        # heaps: the upper edge of many discs
        top = np.full_like(a, -20.0)
        rng = np.random.default_rng(20 + k)
        heaps = 30 + 8 * k
        base = foot + high * (0.35 * n.fbm(far, 1.6, 3) - 0.1)
        for i in range(heaps):
            at = 2 * np.pi * (i + rng.uniform(-0.3, 0.3)) / heaps
            r = math.radians(rng.choice([rng.uniform(3, 6), rng.uniform(7, 15)], p=[0.6, 0.4]))
            d = (a - at + np.pi) % (2 * np.pi) - np.pi
            bump = np.degrees(np.sqrt(np.clip(r * r - d * d, 0, None))) * 0.40
            top = np.maximum(top, np.where(np.abs(d) < r, bump - rng.uniform(0.6, 3.0), -20.0))
        edge = np.degrees(e) - (base + top)
        solid = smooth(0.12, -0.12, edge)
        shade = np.exp(np.clip(edge, -40, 0) / 2.0) * (0.8 + 0.25 * brush)
        tint = mix(np.array(tone) * 0.62, np.array(tone) * 1.55 + np.array((0.10, 0.11, 0.12)), np.clip(shade * lit, 0, 1))
        tint = tint * (1 + 0.05 * brush)[..., None]
        rgb = mix(rgb, tint, solid * 0.92)
        rim = np.exp(-(edge / 0.16) ** 2) * lit ** 2
        rgb += rim[..., None] * np.array((0.26, 0.24, 0.16)) * 0.9
    rgb = figures(rgb, w, h)
    # the grain of a painted thing
    rgb *= (1 + 0.035 * n.at(q * np.array([1, 2.0, 1]), 60) + 0.03 * brush)[..., None]
    return rgb


def figures(rgb, w, h):
    page = Image.new('L', (w * 2, h * 2), 0)
    d = ImageDraw.Draw(page)
    dots = np.zeros((h, w), np.float32)
    q, a, e = ways(w, h)
    for name, ((azimuth, elevation, size), points, joined) in FIGURES.items():
        middle = towards(azimuth, elevation)
        side, up = turned(middle)
        places = []
        for x, y in points:
            way = middle + side * math.tan(math.radians(x * size)) + up * math.tan(math.radians(y * size))
            places.append(way / np.linalg.norm(way))
        spot = lambda way: ((math.atan2(way[2], way[0]) % (2 * math.pi)) / (2 * math.pi) * w * 2, (HIGH - math.degrees(math.asin(way[1]))) / (HIGH - LOW) * h * 2)
        for i, k in joined:
            line = []
            for t in np.linspace(0.06, 0.94, 14):
                way = places[i] * (1 - t) + places[k] * t
                line.append(spot(way / np.linalg.norm(way)))
            if max(abs(p[0] - r[0]) for p, r in zip(line, line[1:])) < w:
                d.line(line, fill=150, width=3)
        for way in places:
            near = np.degrees(np.arccos(np.clip(q @ way, -1, 1)))
            dots += np.exp(-(near / 0.20) ** 2) + 0.16 * np.exp(-(near / 0.75) ** 2)
    lines = np.asarray(page.resize((w, h), Image.LANCZOS), np.float32) / 255
    rgb = rgb + lines[..., None] * np.array((0.62, 0.50, 0.26)) * 0.62
    return rgb + np.clip(dots, 0, 1.3)[..., None] * np.array((1.0, 0.92, 0.70))


def dawn(w=2048, h=640):
    q, a, e = ways(w, h)
    n = Noise(2)
    up = np.clip(q[..., 1], 0, 1)
    towards_sun = np.clip(0.5 + 0.5 * (q[..., 2] * SUN[2] + q[..., 0] * SUN[0]), 0, 1)
    rgb = mix((1.00, 0.66, 0.42), (0.93, 0.58, 0.52), smooth(0.0, 0.16, up))
    rgb = mix(rgb, (0.62, 0.56, 0.72), smooth(0.10, 0.38, up))
    rgb = mix(rgb, (0.28, 0.42, 0.66), smooth(0.30, 0.85, up))
    rgb = mix(mix((0.62, 0.50, 0.62), rgb * np.array((0.66, 0.74, 0.95)), smooth(0.0, 0.30, up)), rgb, smooth(0.0, 0.75, towards_sun))
    near = np.arccos(np.clip(q @ SUN, -1, 1))
    rgb += np.exp(-near / 0.20)[..., None] * np.array((0.55, 0.42, 0.20)) + np.exp(-near / 0.62)[..., None] * np.array((0.20, 0.10, 0.02))
    # long clouds with their bellies lit
    for k, (size, high, wide) in enumerate(((3.0, 0.42, 0.20), (4.2, 0.24, 0.12), (6.0, 0.12, 0.07))):
        f = n.fbm(np.stack([q[..., 0] / (up + 0.25), up * 9 + 5 * k, q[..., 2] / (up + 0.25)], axis=2), size * 0.6, 5, 0.55)
        body = smooth(0.15, 1.2, f) * np.exp(-((up - high) / wide) ** 2)
        under = smooth(-0.1, 0.9, f - n.fbm(np.stack([q[..., 0] / (up + 0.25), up * 9 + 5 * k + 0.18, q[..., 2] / (up + 0.25)], axis=2), size * 0.6, 5, 0.55) + 0.3)
        tint = mix((0.62, 0.42, 0.52), (1.0, 0.74, 0.50), under * (0.35 + 0.65 * towards_sun))
        rgb = mix(rgb, tint, 0.85 * body)
    return rgb * (1 + 0.02 * n.at(q * np.array([1, 2.0, 1]), 60))[..., None]


def moon(n=384):
    """Its disc; alpha is where it is. A face is in it for who looks for one."""
    v, u = np.mgrid[0:n, 0:n]
    x, y = (u + 0.5) / n * 2.1 - 1.05, 1.05 - (v + 0.5) / n * 2.1
    r = np.hypot(x, y)
    z = np.sqrt(np.clip(1 - r * r, 0, 1))
    q = np.stack([x, y, z], axis=2)
    f = Noise(5)
    seas = smooth(0.1, 1.2, f.fbm(q, 2.4, 5, 0.55) + 0.25)
    rough = f.fbm(q, 12, 4, 0.6)
    tone = 0.93 - 0.20 * seas + 0.035 * rough
    holes = np.random.default_rng(4)
    for _ in range(26):
        t, d = holes.uniform(0, 2 * np.pi), holes.uniform(0, 0.88)
        cx, cy, size = d * math.cos(t), d * math.sin(t), holes.uniform(0.025, 0.085)
        far = np.hypot(x - cx, y - cy) / size
        tone += 0.10 * np.exp(-((far - 1) / 0.22) ** 2) * np.where((x - cx) * -0.7 + (y - cy) * 0.7 > 0, -0.6, 1) - 0.06 * smooth(1.0, 0.6, far)
    # two shut eyes, a nose, a mouth, as faint as its seas
    for cx in (-0.32, 0.30):
        tone -= 0.12 * np.exp(-((y - 0.12 - 0.9 * (x - cx) ** 2) / 0.030) ** 2) * smooth(0.22, 0.15, np.abs(x - cx))
    tone -= 0.09 * np.exp(-((y + 0.40 - 0.7 * x * x) / 0.032) ** 2) * smooth(0.30, 0.2, np.abs(x))
    tone -= 0.05 * np.exp(-((x + 0.03 + 0.06 * y) / 0.030) ** 2) * smooth(0.18, 0.1, np.abs(y + 0.10))
    tone *= 0.55 + 0.45 * np.clip(z, 0, 1) ** 0.5
    rgb = tone[..., None] * np.array((1.0, 0.965, 0.86))
    return np.dstack([rgb, smooth(1.0, 0.975, r)])


def tile_noise(n, seed, low, high, slope):
    """Noise that goes on at all sides, with waves from `low` to `high` to the picture's side."""
    rng = np.random.default_rng(seed)
    f = np.fft.fftfreq(n) * n
    k = np.hypot(*np.meshgrid(f, f, indexing='ij'))
    with np.errstate(divide='ignore', invalid='ignore'):
        power = np.where((k >= low) & (k <= high), k ** -slope, 0)
    out = np.fft.ifft2(power * np.exp(2j * np.pi * rng.random((n, n)))).real
    return out / out.std()


def clouds(n=1024):
    """Storm clouds that go on and on: heaps in red, shreds in green."""
    q = tile_noise(n, 7, 1, 60, 1.75)
    shreds = tile_noise(n, 8, 3, 200, 1.35)
    v, u = np.mgrid[0:n, 0:n].astype(float)
    bend = tile_noise(n, 9, 1, 8, 1.6)
    q = map_coordinates(q, [(v + 34 * bend) % n, (u + 34 * np.roll(bend, 300, 0)) % n], order=1, mode='grid-wrap')
    return np.dstack([0.5 + 0.21 * q, 0.5 + 0.2 * shreds, np.zeros((n, n))])


def ripples(n=1024):
    """What small waves lean by, in red and green, and how high they are, in blue."""
    h = tile_noise(n, 11, 6, 20, 1.6) + 0.42 * tile_noise(n, 12, 20, 80, 1.8)
    # sharp crests, flat troughs
    h = -np.sqrt(0.35 + (h / h.std() - 0.9) ** 2) * 0.55 + 0.22 * h
    dx = (np.roll(h, -1, 1) - np.roll(h, 1, 1)) * n / 130
    dy = (np.roll(h, -1, 0) - np.roll(h, 1, 0)) * n / 130
    return np.dstack([0.5 - 0.5 * dx / np.sqrt(1 + dx * dx + dy * dy), 0.5 - 0.5 * dy / np.sqrt(1 + dx * dx + dy * dy), np.clip((h - h.min()) / (h.max() - h.min()), 0, 1)])


def light(n=512):
    """What the sun, and the moon, draw on the ground under water, twice; and the lace of old foam."""
    out = []
    for seed in (21, 22):
        m = 1536
        h = tile_noise(m, seed, 3, 22, 2.1)
        dy, dx = (np.roll(h, -1, i) - np.roll(h, 1, i) for i in (0, 1))
        v, u = np.mgrid[0:m, 0:m].astype(float)
        strong = 0.021 * m / np.std(dx)
        hits = np.zeros((n, n))
        for ox in (0.0, 0.5):
            for oy in (0.0, 0.5):
                y = ((v + oy + strong * dy) / m * n) % n
                x = ((u + ox + strong * dx) / m * n) % n
                hits += np.histogram2d(y.ravel(), x.ravel(), bins=n, range=((0, n), (0, n)))[0]
        hits = gaussian_filter(hits / hits.mean(), 0.7, mode='wrap')
        out.append(np.clip((hits - 0.35) / 5.5, 0, 1) ** 0.75)
    # foam: the walls between bubbles of all sizes
    rng = np.random.default_rng(23)
    v, u = np.mgrid[0:n, 0:n] / n
    lace = np.zeros((n, n))
    by, bx = (0.016 * tile_noise(n, 25 + k, 2, 40, 1.6) for k in range(2))
    v, u = v + by, u + bx
    for count, weigh in ((60, 1.0), (260, 0.7), (1000, 0.42)):
        spots = rng.random((count, 2))
        first, second = np.full((n, n), 9.0), np.full((n, n), 9.0)
        for y, x in spots:
            far = np.hypot((v - y + 0.5) % 1 - 0.5, (u - x + 0.5) % 1 - 0.5)
            second = np.where(far < first, first, np.minimum(second, far))
            first = np.minimum(first, far)
        lace = np.maximum(lace, weigh * np.exp(-((second - first) * math.sqrt(count) / 0.13) ** 2) + 0.0)
    lace = gaussian_filter(np.clip(lace * (0.72 + 0.26 * tile_noise(n, 24, 1, 12, 1.2)), 0, 1), 0.8, mode='wrap')
    return np.dstack([out[0], out[1], lace])


def ground(kind, n=1024):
    """Sand or rock that goes on at all sides: its colour, and what it leans by."""
    if kind == 'sand':
        v, u = np.mgrid[0:n, 0:n] / n
        bend = tile_noise(n, 31, 1, 6, 1.6)
        wave = np.sin(2 * np.pi * (11 * v + 0.42 * bend) + 0.9 * np.sin(2 * np.pi * (2 * u + 0.1 * bend)))
        ridges = (0.5 + 0.5 * wave) ** 1.6 * np.clip(0.75 + 0.35 * tile_noise(n, 32, 1, 5, 1.2), 0, 1.4)
        grains = tile_noise(n, 33, 120, 500, 0.0)
        h = 0.55 * ridges + 0.030 * grains + 0.10 * tile_noise(n, 34, 3, 30, 1.6)
        tone = 0.78 + 0.13 * (ridges - 0.4) + 0.045 * grains + 0.05 * tile_noise(n, 35, 1, 12, 1.4)
        rgb = tone[..., None] * np.array((0.98, 0.86, 0.66))
        # small shells and pebbles
        rng = np.random.default_rng(36)
        for _ in range(520):
            y, x, r = rng.random(), rng.random(), rng.uniform(1.5, 5.5)
            tint = np.array([(1.0, 0.95, 0.86), (0.55, 0.50, 0.46), (0.86, 0.60, 0.48), (0.40, 0.42, 0.45)][rng.integers(4)])
            reach = int(r + 3)
            ys, xs = np.mgrid[-reach:reach + 1, -reach:reach + 1]
            d = np.hypot(xs * rng.uniform(0.7, 1), ys)
            k = np.clip(r - d, 0, 1)
            yy, xx = (int(y * n) + ys) % n, (int(x * n) + xs) % n
            rgb[yy, xx] = rgb[yy, xx] * (1 - k[..., None]) + tint * (0.75 + 0.25 * (ys < 0)[..., None]) * k[..., None]
            h[yy, xx] += 0.5 * np.sqrt(np.clip(1 - (d / r) ** 2, 0, 1))
        lean = 0.9
    else:
        # blocks between cracks that wander
        rng = np.random.default_rng(41)
        v, u = np.mgrid[0:n, 0:n] / n
        by, bx = (0.022 * tile_noise(n, 48 + k, 2, 40, 1.5) for k in range(2))
        first, second, which = np.full((n, n), 9.0), np.full((n, n), 9.0), np.zeros((n, n), int)
        for k in range(34):
            y, x = rng.random(2)
            far = np.hypot(((v + by - y + 0.5) % 1 - 0.5) * 1.5, (u + bx - x + 0.5) % 1 - 0.5)
            second = np.where(far < first, first, np.minimum(second, far))
            which = np.where(far < first, k, which)
            first = np.minimum(first, far)
        crack = np.exp(-((second - first) / 0.012) ** 2)
        steps = rng.uniform(-1, 1, 34)[which] * np.clip((second - first) / 0.05, 0, 1)
        rough = tile_noise(n, 43, 3, 160, 1.35)
        h = 0.55 * steps + 0.24 * rough - 0.7 * crack
        tone = 0.66 + 0.10 * steps + 0.075 * rough + 0.02 * tile_noise(n, 45, 60, 400, 0.4)
        rgb = tone[..., None] * np.array((0.94, 0.98, 1.02))
        rust = np.clip(tile_noise(n, 46, 1, 30, 1.5) - 0.8, 0, 1)[..., None]
        rgb = rgb * (1 - 0.5 * rust * np.array((0.0, 0.35, 0.65)))
        algae = np.clip(tile_noise(n, 47, 1, 60, 1.3) - 0.5, 0, 1)[..., None]
        rgb = rgb * (1 - 0.55 * algae * np.array((0.75, 0.25, 0.60)))
        rgb = rgb * (1 - 0.6 * crack)[..., None]
        lean = 0.45
    dx = (np.roll(h, -1, 1) - np.roll(h, 1, 1)) * lean * 8
    dy = (np.roll(h, -1, 0) - np.roll(h, 1, 0)) * lean * 8
    one = np.sqrt(1 + dx * dx + dy * dy)
    return rgb, np.dstack([0.5 - 0.5 * dx / one, 0.5 - 0.5 * dy / one, np.clip(0.5 + 0.2 * h, 0, 1)])


def save(path, rows):
    # a little noise against steps in the dark
    rows = np.clip(rows, 0, 1) * 255
    noise = np.random.default_rng(0).random(rows.shape[:2])[..., None] - 0.5
    rows[..., :3] += noise * 0.9
    Image.fromarray(np.clip(rows + 0.5, 0, 255).astype(np.uint8)).save(path, optimize=True)
    print(os.path.basename(path), os.path.getsize(path) // 1024, 'KB')


MADE = {'sky_night': night, 'sky_dawn': dawn, 'moon': moon, 'clouds': clouds, 'ripples': ripples, 'light': light}

if __name__ == '__main__':
    folder = sys.argv[1]
    os.makedirs(folder, exist_ok=True)
    for name in sys.argv[2:] or [*MADE, 'sand', 'rock']:
        if name in MADE:
            save(f'{folder}/{name}.png', MADE[name]())
        else:
            colour, lean = ground(name)
            save(f'{folder}/{name}.png', colour)
            save(f'{folder}/{name}_normal.png', lean)
