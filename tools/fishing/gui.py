"""python gui.py <assets folder> [name...]: the pictures of the interface, four dots to a unit: painted boards over the picture, paper before one's eyes.

The fish are plates.py's and the tackle icons.py's; what lures and the pearl look like is taken from there.
"""
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw
from scipy.ndimage import gaussian_filter, map_coordinates

ASSETS = sys.argv[1]
OUT = ASSETS + '/textures/gui'
FINE, MORE = 4, 3
TAU = 2 * math.pi
PAINT, PAINT_DEEP = (0.090, 0.205, 0.255), (0.045, 0.110, 0.150)
GOLD, GOLD_DEEP, CREAM = (0.90, 0.70, 0.36), (0.52, 0.34, 0.13), (0.96, 0.91, 0.78)
PAPER, STAIN, INK = (0.945, 0.890, 0.765), (0.70, 0.54, 0.33), (0.205, 0.130, 0.090)
RED, RED_DEEP = (0.72, 0.185, 0.125), (0.42, 0.080, 0.060)


def step(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def noise(seed, w, h, x_cells, y_cells=None, layers=4, rough=0.5):
    """Clouds from 0 to 1, w x h dots; so many cells across."""
    rng = np.random.default_rng(seed)
    y_cells = y_cells or max(1, round(x_cells * h / w))
    out, much = np.zeros((h, w)), 0
    for k in range(layers):
        nx, ny = min(w, x_cells * 2 ** k), min(h, y_cells * 2 ** k)
        out += np.asarray(Image.fromarray((rng.random((ny + 1, nx + 1)) * 255).astype(np.uint8)).resize((w, h), Image.BICUBIC), float) / 255 * rough ** k
        much += rough ** k
    return np.clip(0.5 + (out / much - 0.5) * 1.7, 0, 1)


class Page:
    """A picture in units: what lies on it, premultiplied."""

    def __init__(self, w, h):
        self.w, self.h = w, h
        self.W, self.H = w * FINE, h * FINE
        self.rgb = np.zeros((self.H, self.W, 3))
        self.a = np.zeros((self.H, self.W))

    def mask(self, draw):
        image = Image.new('L', (self.W * MORE, self.H * MORE), 0)
        k = FINE * MORE
        draw(ImageDraw.Draw(image), k)
        a = np.asarray(image, float) / 255
        return a.reshape(self.H, MORE, self.W, MORE).mean((1, 3))

    def box(self, x0, y0, x1, y1, r=0.0):
        return self.mask(lambda d, k: d.rounded_rectangle((x0 * k, y0 * k, x1 * k - 1, y1 * k - 1), r * k, fill=255))

    def disc(self, x, y, r):
        return self.mask(lambda d, k: d.ellipse(((x - r) * k, (y - r) * k, (x + r) * k, (y + r) * k), fill=255))

    def shape(self, points):
        return self.mask(lambda d, k: d.polygon([(x * k, y * k) for x, y in points], fill=255))

    def line(self, points, wide):
        return self.mask(lambda d, k: d.line([(x * k, y * k) for x, y in points], fill=255, width=max(1, int(wide * k)), joint='curve'))

    def frame(self, x0, y0, x1, y1, r, wide):
        return np.clip(self.box(x0, y0, x1, y1, r) - self.box(x0 + wide, y0 + wide, x1 - wide, y1 - wide, max(r - wide, 0.05)), 0, 1)

    def lay(self, mask, colour, alpha=1.0):
        colour = np.asarray(colour, float)
        a = np.clip(mask * alpha, 0, 1)
        self.rgb = self.rgb * (1 - a[..., None]) + (colour if colour.ndim == 3 else colour[None, None]) * a[..., None]
        self.a = self.a * (1 - a) + a

    def times(self, mask, colour):
        """Darkens or stains what is there already."""
        self.rgb *= 1 + (np.array(colour) - 1) * np.clip(mask, 0, 1)[..., None]

    def noise(self, seed, x_cells, y_cells=None, layers=4, rough=0.5):
        return noise(seed, self.W, self.H, x_cells, y_cells, layers, rough)

    def fade(self, top, bottom):
        t = np.linspace(0, 1, self.H)[:, None, None]
        return (np.array(top) * (1 - t) + np.array(bottom) * t) * np.ones((1, self.W, 1))

    def shade(self, mask, wide, alpha, dx=0.0, dy=0.0):
        a = np.roll(gaussian_filter(mask, wide * FINE), (int(dy * FINE), int(dx * FINE)), (0, 1))
        self.lay(a, (0.012, 0.010, 0.020), alpha)

    def relief(self, mask, wide, light=0.5, dark=0.5):
        """Its upper edges catch the light, its lower ones do not."""
        soft = gaussian_filter(mask, wide * FINE)
        dy, dx = np.gradient(soft)
        slope = np.clip((dy + 0.6 * dx) * wide * FINE * 2.2, -1, 1) * mask
        self.lay(np.clip(slope, 0, 1), (1, 0.97, 0.88), light)
        self.lay(np.clip(-slope, 0, 1), (0.01, 0.01, 0.02), dark)

    def picture(self, path, x, y, w, h, turn=0.0, alpha=1.0, shadow=0.0):
        im = Image.open(path).convert('RGBA')
        im = im.resize((round(w * FINE), round(h * FINE)), Image.LANCZOS)
        if turn:
            im = im.rotate(turn, Image.BICUBIC, expand=True)
        whole = Image.new('RGBA', (self.W, self.H))
        whole.paste(im, (round((x + w / 2) * FINE - im.width / 2), round((y + h / 2) * FINE - im.height / 2)))
        c = np.asarray(whole, float) / 255
        if shadow:
            self.shade(c[..., 3], 0.7, shadow, 0.3, 0.6)
        self.lay(c[..., 3], c[..., :3], alpha)

    def keep(self, name):
        a = np.maximum(self.a, 1e-5)[..., None]
        rgb = np.clip(np.where(self.a[..., None] > 1e-4, self.rgb / a, self.rgb), 0, 1)
        # what is not there has the colour of what is next to it, or its edge gets a dark rim
        soft = gaussian_filter(self.a, 3)
        near = np.stack([gaussian_filter(rgb[..., i] * self.a, 3) for i in range(3)], 2) / np.maximum(soft, 1e-5)[..., None]
        rgb = np.where(self.a[..., None] > 0.004, rgb, np.clip(near, 0, 1))
        os.makedirs(os.path.dirname(f'{OUT}/{name}.png'), exist_ok=True)
        Image.fromarray((np.dstack([rgb, np.clip(self.a, 0, 1)]) * 255 + 0.5).astype(np.uint8), 'RGBA').save(f'{OUT}/{name}.png', optimize=True)


# ---- what boards and paper are

def wooden(p, mask, top, bottom, seed, worn=1.0):
    """A painted board: grain under the paint, and bare wood where hands and weather have been."""
    grain = p.noise(seed, 5, max(6, p.h // 2), 4, 0.6)
    fine = p.noise(seed + 1, 14, p.h * 2, 2, 0.6)
    paint = p.fade(top, bottom) * (0.86 + 0.20 * grain + 0.10 * fine)[..., None]
    p.lay(mask, paint)
    inside = gaussian_filter(mask, 1.6 * FINE)
    near_edge = 1 - step(0.55, 0.97, inside)
    bare = step(0.50, 0.66, near_edge * 0.62 + 0.55 * p.noise(seed + 2, max(6, p.w // 9), None, 4, 0.6) + 0.12 * grain - 0.12) * worn
    wood = np.array((0.52, 0.36, 0.21)) * (0.62 + 0.55 * grain)[..., None]
    p.lay(mask * bare, wood, 0.85)


def gilt(p, mask, alpha=1.0, seed=5):
    """Gold leaf, thin here and there."""
    thin = 0.70 + 0.30 * step(0.25, 0.55, p.noise(seed, max(8, p.w // 4), None, 3))
    p.lay(np.roll(mask, 2, 0), (0.02, 0.03, 0.04), 0.55 * alpha)
    p.lay(mask, p.fade((0.98, 0.83, 0.52), (0.76, 0.52, 0.24)) * (0.88 + 0.18 * p.noise(seed + 1, max(8, p.w // 3), None, 2))[..., None], alpha * thin)


def nail(p, x, y, r=1.1):
    p.shade(p.disc(x, y, r), 0.35, 0.7, 0.1, 0.35)
    p.lay(p.disc(x, y, r), p.fade((0.86, 0.66, 0.34), (0.60, 0.40, 0.17)))
    p.lay(p.disc(x - r * 0.3, y - r * 0.35, r * 0.38), (1, 0.96, 0.80), 0.9)


def board(p, x0, y0, x1, y1, seed, r=3.0, nails=True, top=PAINT, bottom=PAINT_DEEP, line=True):
    body = p.box(x0, y0, x1, y1, r)
    p.shade(body, 1.5, 0.75, 0.2, 0.9)
    wooden(p, body, top, bottom, seed)
    p.relief(body, 0.5, 0.45, 0.6)
    if line:
        # a line of gold that turns in at the corners
        q, c = 2.6, 2.8
        ring = [(cx + c * math.cos(math.pi * (a + (b - a) * k / 8)), cy + c * math.sin(math.pi * (a + (b - a) * k / 8)))
                for cx, cy, a, b in ((x1 - q, y0 + q, 1, 0.5), (x1 - q, y1 - q, -0.5, -1), (x0 + q, y1 - q, 0, -0.5), (x0 + q, y0 + q, 0.5, 0)) for k in range(9)]
        gilt(p, p.line(ring + ring[:2], 0.5), 0.85, seed + 3)
    if nails:
        for x in (x0 + 2.5, x1 - 2.5):
            for y in ((y0 + 2.5, y1 - 2.5) if y1 - y0 > 24 else ((y0 + y1) / 2,)):
                nail(p, x, y)
    return body


def sunk(p, mask, depth=0.8, colour=(0.018, 0.045, 0.065)):
    """A hollow cut into a board."""
    p.lay(mask, colour, 0.92)
    edge = np.clip(gaussian_filter(1 - mask, depth * FINE), 0, 1) * mask
    p.lay(np.roll(edge, int(0.6 * FINE), 0) * mask, (0, 0, 0), 0.8)
    rim = np.clip(np.roll(mask, 2, 0) - mask, 0, 1)
    p.lay(rim, (1, 0.96, 0.85), 0.22)


def rough_edge(p, x0, y0, x1, y1, seed, much=0.7, r=0.0, cells=None):
    """The outline of torn or worn paper."""
    y, x = np.mgrid[0:p.H, 0:p.W] / FINE
    far = np.minimum.reduce([x - x0, x1 - x, y - y0, y1 - y])
    if r:
        for cx, cy, sx, sy in ((x0 + r, y0 + r, -1, -1), (x1 - r, y0 + r, 1, -1), (x0 + r, y1 - r, -1, 1), (x1 - r, y1 - r, 1, 1)):
            corner = ((x - cx) * sx > 0) & ((y - cy) * sy > 0)
            far = np.where(corner, r - np.hypot(x - cx, y - cy), far)
    n = p.noise(seed, cells or max(10, p.w // 6), None, 4, 0.6) - 0.5
    return step(-0.12, 0.12, far + n * 2 * much), far


def paper(p, mask, far, seed, tone=PAPER, stained=1.0):
    fibres = p.noise(seed, max(20, p.w), None, 2, 0.7)
    cloud = p.noise(seed + 1, max(3, p.w // 60), None, 5, 0.55)
    base = np.array(tone) * (0.955 + 0.06 * fibres + 0.05 * (cloud - 0.5))[..., None]
    p.lay(mask, base)
    edge = np.exp(-np.clip(far, 0, None) / 5.0) * (0.35 + 0.65 * p.noise(seed + 2, max(5, p.w // 25), None, 4)) * stained
    p.times(mask * np.clip(edge, 0, 1) * 0.75, (0.80, 0.66, 0.45))
    p.times(mask * step(0.62, 0.92, cloud) * 0.30 * stained, (0.88, 0.76, 0.56))
    spots = p.noise(seed + 3, max(20, p.w), None, 2) - 0.10 * p.noise(seed + 4, 6)
    p.times(mask * step(0.88, 0.97, spots) * 0.16 * stained, (0.72, 0.55, 0.36))


def ring_stain(p, x, y, r, seed, much=0.35):
    """Where a cup stood."""
    yy, xx = np.mgrid[0:p.H, 0:p.W] / FINE
    a, d = np.arctan2(yy - y, xx - x), np.hypot(xx - x, yy - y)
    n = p.noise(seed, 24)
    band = np.exp(-((d - r) / 0.55) ** 2) * step(0.25, 0.55, n + 0.25 * np.sin(a + seed)) + 0.18 * step(r, r - 0.8, d)
    p.times(np.clip(band * much, 0, 1), (0.55, 0.36, 0.20))


def pen(p, points, wide, colour=INK, alpha=0.85, seed=1):
    """A line of ink that swells and pales."""
    m = p.line(points, wide)
    n = p.noise(seed, max(10, p.w // 3), None, 2)
    p.lay(m, colour, alpha * (0.70 + 0.4 * n))


def ruled(p, x0, y0, x1, y1, seed, wide=0.32, alpha=0.75, colour=INK, over=1.2):
    """A box drawn along a ruler, its lines crossing at the corners."""
    rng = np.random.default_rng(seed)
    j = lambda: rng.uniform(-0.15, 0.15)
    for a, b in (((x0 - over, y0 + j()), (x1 + over, y0 + j())), ((x0 - over, y1 + j()), (x1 + over, y1 + j())), ((x0 + j(), y0 - over), (x0 + j(), y1 + over)), ((x1 + j(), y0 - over), (x1 + j(), y1 + over))):
        pen(p, [a, b], wide, colour, alpha, seed)


def spiral(cx, cy, r, turns=1.6, flip=1, at=0.0, n=50):
    return [(cx + flip * r * (1 - t) * math.cos(at + turns * TAU * t), cy + r * (1 - t) * math.sin(at + turns * TAU * t)) for t in np.linspace(0, 0.9, n)]


def flourish(p, cx, cy, long_, colour=INK, alpha=0.8, wide=0.4, seed=3):
    """A line that curls at both ends about a small rhomb."""
    for s in (-1, 1):
        line = [(cx + s * (3 + (long_ - 3) * t), cy + 1.1 * math.sin(math.pi * 2 * t) * (1 - t * 0.3)) for t in np.linspace(0, 1, 40)]
        pen(p, line, wide, colour, alpha, seed)
        pen(p, [(x, y) for x, y in spiral(cx + s * (long_ - 0.4), cy - 1.7, 1.9, 1.2, s, math.pi / 2)], wide * 0.8, colour, alpha, seed)
    p.lay(p.shape([(cx, cy - 1.3), (cx + 2.1, cy), (cx, cy + 1.3), (cx - 2.1, cy)]), colour, alpha)


# ---- over the picture

PIPS, STORM = 12, 8


def purse():
    """Top left: a pearl and its number, the sky in a porthole, twelve places for the kinds with the storm after the eighth."""
    p = Page(144, 50)
    board(p, 3, 3, 141, 47, 11)
    p.picture(ASSETS + '/textures/fx/pearl.png', 9, 8, 15, 15, shadow=0.8)
    x = 122.0
    p.shade(p.disc(x, 17.5, 11.6), 0.8, 0.8, 0.2, 0.7)
    ring = p.disc(x, 17.5, 11.5)
    p.lay(ring, p.fade((0.92, 0.72, 0.38), (0.50, 0.31, 0.12)))
    p.relief(ring, 0.6, 0.6, 0.6)
    for k in range(6):
        a = TAU * (k + 0.5) / 6
        p.lay(p.disc(x + 10.1 * math.cos(a), 17.5 + 10.1 * math.sin(a), 0.7), (0.36, 0.21, 0.08))
    sunk(p, p.disc(x, 17.5, 8.8))
    slot = np.zeros((p.H, p.W))
    for i in range(PIPS):
        slot = np.maximum(slot, p.disc(*pip(i), 3.1))
    sunk(p, slot, 0.5)
    # lightning between the eighth and the ninth
    bx = (pip(STORM - 1)[0] + pip(STORM)[0]) / 2
    gilt(p, p.shape([(bx + 1.2, 31.6), (bx - 2.0, 37.6), (bx - 0.1, 37.6), (bx - 1.4, 43.4), (bx + 2.1, 36.2), (bx + 0.2, 36.2)]), 1.0)
    p.keep('purse')


def pip(i):
    return 14.0 + 9.2 * i + (7.0 if i >= STORM else 0.0), 37.5


def pip_on():
    """A small gold fish."""
    p = Page(8, 8)
    fish = np.maximum(p.shape([(4 - 2.9 + 4.3 * (1 - math.cos(math.pi * t)) / 2, 4 + s * 1.75 * math.sin(math.pi * t) ** 0.8) for s, ts in ((1, np.linspace(0, 1, 16)), (-1, np.linspace(1, 0, 16))) for t in ts]),
                      p.shape([(4.7, 4), (7.2, 2.1), (6.6, 4), (7.2, 5.9)]))
    p.shade(fish, 0.3, 0.9, 0, 0.3)
    p.lay(fish, p.fade((1.0, 0.88, 0.56), (0.86, 0.58, 0.24)))
    p.lay(p.disc(2.5, 3.6, 0.42), (0.15, 0.10, 0.06))
    p.keep('pip')


def sky(name):
    p = Page(20, 20)
    glass = p.disc(10, 10, 9.0)
    y, x = np.mgrid[0:p.H, 0:p.W] / FINE
    if name == 'dawn':
        p.lay(glass, p.fade((0.36, 0.42, 0.66), (1.0, 0.66, 0.42)))
        p.lay(gaussian_filter(p.disc(10, 13, 4.6), 5) * glass, (1.0, 0.86, 0.52), 0.9)
        p.lay(p.disc(10, 13, 3.6) * glass, (1.0, 0.95, 0.76))
        for k in range(7):
            a = math.pi * (k + 0.5) / 7
            p.lay(p.shape([(10 - 5.0 * math.cos(a) - 0.3 * math.sin(a), 13 - 5.0 * math.sin(a)), (10 - 5.0 * math.cos(a) + 0.3 * math.sin(a), 13 - 5.0 * math.sin(a)), (10 - 7.6 * math.cos(a), 13 - 7.6 * math.sin(a))]) * glass, (1.0, 0.93, 0.70), 0.9)
    else:
        dark = {'calm': 0.0, 'rain': 0.5, 'storm': 1.0}[name]
        p.lay(glass, p.fade(np.array((0.10, 0.16, 0.36)) * (1 - 0.45 * dark), np.array((0.20, 0.36, 0.52)) * (1 - 0.5 * dark)))
        if name == 'calm':
            rng = np.random.default_rng(3)
            for _ in range(13):
                a, r = rng.random() * TAU, 8.2 * rng.random() ** 0.5
                p.lay(p.disc(10 + r * math.cos(a), 9 + r * math.sin(a) * 0.8, rng.uniform(0.15, 0.36)), (1, 1, 0.92), 0.9)
            p.lay(gaussian_filter(p.disc(10.5, 7.6, 4.0), 6) * glass, (0.75, 0.86, 1.0), 0.5)
            p.lay(np.clip(p.disc(10.5, 7.6, 3.7) - p.disc(12.4, 6.6, 3.3), 0, 1), (1.0, 0.97, 0.84))
        else:
            cloud = np.zeros_like(p.a)
            for cx, cy, r in ((6.2, 7.6, 2.6), (9.4, 6.0, 3.3), (13.2, 7.2, 2.8), (10, 8.4, 2.6)):
                cloud = np.maximum(cloud, p.disc(cx, cy, r))
            p.lay(cloud * glass, p.fade((0.80, 0.86, 0.92), (0.38, 0.46, 0.56)) if dark < 1 else p.fade((0.52, 0.56, 0.64), (0.16, 0.19, 0.26)))
            for k in range(5):
                rx = 5.0 + 2.5 * k
                p.lay(p.line([(rx, 11.4 + (k % 2) * 0.8), (rx - 0.7, 14.0 + (k % 2) * 0.8)], 0.5) * glass, (0.70, 0.86, 1.0), 0.9)
            if dark == 1:
                p.lay(gaussian_filter(p.line([(10.4, 9), (8.6, 12.4), (10.4, 12.4), (8.8, 16.6)], 1.4), 4) * glass, (1.0, 0.86, 0.45), 0.8)
                p.lay(p.shape([(11.2, 8.6), (7.8, 12.9), (9.8, 12.9), (8.2, 17.2), (12.4, 11.8), (10.3, 11.8)]) * glass, (1.0, 0.92, 0.55))
        p.lay(glass * step(13.6, 14.4, y + 0.35 * np.sin(x * 1.5)), (0.055, 0.17, 0.26), 0.92 if dark < 1 else 0.6)
    # the pane
    p.lay(np.clip(p.disc(10, 10, 9.0) - p.disc(11.2, 11.6, 9.0), 0, 1), (1, 1, 1), 0.30)
    p.lay(np.clip(gaussian_filter(1 - glass, 3), 0, 1) * glass, (0, 0, 0), 0.55)
    p.keep('sky_' + name)


def plank(name, whole):
    p = Page(30, 10)
    if whole:
        body = p.box(1.5, 2, 28.5, 8, 0.8)
    else:
        body = np.maximum(p.shape([(1.5, 2), (10.5, 2), (12, 3.4), (10.2, 4.4), (12.4, 6.0), (10.6, 8), (1.5, 8)]), p.shape([(28.5, 2), (20.0, 2), (18.2, 4.2), (20.0, 5.4), (18.6, 8), (28.5, 8)]))
    p.shade(body, 0.6, 0.8, 0.1, 0.5)
    if whole:
        wooden(p, body, (0.74, 0.22, 0.14), (0.52, 0.12, 0.09), 31, 0.8)
        p.lay(body * p.box(0, 2.0, 30, 3.1), (0.94, 0.88, 0.72), 0.85)
    else:
        wooden(p, body, (0.34, 0.17, 0.14), (0.22, 0.10, 0.09), 31, 1.0)
    p.relief(body, 0.3, 0.5, 0.6)
    for x in (4, 26):
        nail(p, x, 5.6, 0.7)
    p.keep(name)


RAIL = (15.0, 183.0)
SNAPS = 0.72


def gauge(name, throws):
    """How the line bears, a cork's way along it: it goes slack to the left, and snaps in the red. Or how far one throws."""
    p = Page(198, 30)
    board(p, 3, 3, 195, 27, 21)
    x0, x1 = RAIL
    rail = p.box(x0, 9.5, x1, 16.5, 3.4)
    sunk(p, rail, 0.5)
    t = np.clip((np.arange(p.W) / FINE - x0) / (x1 - x0), 0, 1)
    if throws:
        cold, warm = np.array((0.24, 0.56, 0.66)), np.array((1.0, 0.76, 0.34))
        colour = cold + (warm - cold) * (t ** 1.4)[:, None]
        zones = np.clip(0.34 + 0.55 * t, 0, 1)
    else:
        green, amber, red = np.array((0.30, 0.66, 0.52)), np.array((0.98, 0.70, 0.26)), np.array((0.88, 0.22, 0.14))
        colour = green + (amber - green) * step(0.46, 0.62, t)[:, None]
        colour = colour + (red - colour) * step(SNAPS - 0.02, SNAPS + 0.004, t)[:, None]
        zones = 0.42 + 0.48 * step(0.40, 0.74, t)
    lit = rail * gaussian_filter(rail, 0.5 * FINE)
    p.lay(lit, np.broadcast_to(colour[None], (p.H, p.W, 3)), 1.0 * zones[None])
    y, x = np.mgrid[0:p.H, 0:p.W] / FINE
    if throws:
        chevrons = np.clip(1.4 - np.abs(((x - x0) + np.abs(y - 13) * 0.9) % 9.0 - 4.5) / 0.45, 0, 1) * rail
        p.lay(chevrons, (1, 1, 0.92), 0.30)
    else:
        danger = (((x + y) % 4.0) < 1.9) * rail * (t > SNAPS)[None]
        p.lay(danger, (0.30, 0.03, 0.03), 0.55)
        for k in range(1, 24):
            tx = x0 + (x1 - x0) * k / 24
            p.lay(p.box(tx - 0.16, 15.0 if k % 4 else 13.8, tx + 0.16, 16.3), (0.98, 0.93, 0.80), 0.40)
        tx = x0 + (x1 - x0) * SNAPS
        gilt(p, np.maximum(p.box(tx - 0.45, 7.2, tx + 0.45, 18.4, 0.3), p.shape([(tx - 2.2, 5.4), (tx + 2.2, 5.4), (tx, 8.6)])))
    p.lay(p.box(x0 + 2, 10.1, x1 - 2, 11.5, 0.7), (1, 1, 1), 0.16)
    if not throws:
        # the line itself, under it: what is rubbed through or let go shows on it
        yy = 21.8
        p.shade(p.box(x0, yy - 0.7, x1, yy + 0.7, 0.6), 0.4, 0.8, 0, 0.3)
        p.lay(p.box(x0, yy - 0.75, x1, yy + 0.75, 0.6), (0.84, 0.75, 0.56))
        p.lay(p.box(x0, yy - 0.75, x1, yy + 0.75, 0.6) * (((x - (y - yy) * 1.2) % 2.2) < 0.6), (0.42, 0.31, 0.18), 0.8)
    p.keep(name)


def frays():
    """What is left of a line that wears out: glowing, thinner, with ends that stand off. Laid over the line from its left."""
    p = Page(168, 6)
    y, x = np.mgrid[0:p.H, 0:p.W] / FINE
    n = p.noise(4, 60)
    band = p.box(0, 1.9, 168, 4.1, 0.8)
    p.lay(gaussian_filter(band, 3), (1.0, 0.25, 0.10), 0.75)
    p.lay(band, np.array((0.95, 0.30, 0.12)) * (0.7 + 0.6 * n)[..., None])
    rng = np.random.default_rng(6)
    for _ in range(70):
        fx, s = rng.uniform(1, 166), rng.choice((-1, 1))
        p.lay(p.line([(fx, 3), (fx + 1.2, 3 + s * rng.uniform(1.4, 2.6))], 0.28), (1.0, 0.62, 0.34), 0.9)
    p.lay(p.box(0, 2.5, 168, 2.95), (1.0, 0.85, 0.60), 0.8)
    p.keep('frays')


TRAY = tuple(9.0 + 40.0 * i for i in range(3))


def tray():
    p = Page(132, 44)
    board(p, 3, 3, 129, 41, 41, nails=False)
    for i, x in enumerate(TRAY):
        hollow = p.box(x, 8, x + 34, 36, 2.2)
        sunk(p, hollow, 0.9, (0.13, 0.085, 0.055))
        cork = p.noise(50 + i, 24, None, 3)
        p.lay(hollow * gaussian_filter(hollow, 3), np.array((0.42, 0.285, 0.17)) * (0.62 + 0.5 * cork)[..., None], 0.75)
        p.picture(f'{OUT}/tackle/{("bead", "spoon", "crumb")[i]}.png', x + 4.5, 9.5, 25, 25, shadow=0.8)
        # its key, on brass
        key = p.disc(x + 4.6, 32.2, 3.7)
        p.shade(key, 0.4, 0.7, 0, 0.3)
        p.lay(key, p.fade((0.90, 0.70, 0.36), (0.58, 0.38, 0.15)))
        p.relief(key, 0.3, 0.5, 0.5)
    p.keep('tray')


def chosen():
    p = Page(44, 38)
    ring = p.frame(4.2, 4.2, 39.8, 33.8, 3.0, 1.3)
    p.lay(np.clip(gaussian_filter(ring, 1.7 * FINE) * 1.6, 0, 1), (1.0, 0.72, 0.30), 0.75)
    p.lay(ring, p.fade((1.0, 0.90, 0.58), (0.92, 0.62, 0.26)))
    p.keep('chosen')


DEEP = (13.0, 103.0)


def depth():
    """A post in the water, light above and dark below, marked in blocks; what the reel does not reach is covered by the interface."""
    p = Page(36, 116)
    board(p, 3, 3, 33, 113, 61, nails=False)
    y0, y1 = DEEP
    well = p.box(8, y0 - 2, 18, y1 + 2, 2.0)
    sunk(p, well, 0.8)
    t = np.clip((np.arange(p.H) / FINE - y0) / (y1 - y0), 0, 1)[:, None]
    colour = np.array((0.34, 0.74, 0.76)) * (1 - t) + np.array((0.030, 0.105, 0.20)) * t
    y, x = np.mgrid[0:p.H, 0:p.W] / FINE
    p.lay(well * gaussian_filter(well, 2), np.broadcast_to(colour[:, None], (p.H, p.W, 3)), 0.95)
    p.lay(well * np.exp(-((y - y0 - 0.35 * np.sin(x * 1.3)) / 0.40) ** 2), (0.92, 1, 1), 0.9)
    bed = well * step(-0.4, 0.4, y - (y1 - 2.0 + 0.8 * np.sin(x * 0.7)))
    p.lay(bed, np.array((0.74, 0.62, 0.42)) * (0.75 + 0.4 * p.noise(5, 30))[..., None])
    for k in range(3):
        gx = 10.0 + 2.8 * k
        p.lay(p.line([(gx, y1), (gx + 0.8 * (-1) ** k, y1 - 4), (gx - 0.4, y1 - 8 + 2 * k)], 0.7) * well, (0.22, 0.44, 0.30), 0.9)
    for k in range(13):
        ty = y0 + (y1 - y0) * k / 12
        p.lay(p.box(19.6, ty - 0.2, 22.4 if k % 3 == 0 else 21.2, ty + 0.2), CREAM, 0.7)
    p.keep('depth')


def old():
    """The Old One's own board, with its light at one end."""
    p = Page(236, 40)
    board(p, 13, 12, 223, 36, 71, top=(0.15, 0.13, 0.19), bottom=(0.070, 0.055, 0.100), nails=False)
    sunk(p, p.box(34, 23.5, 208, 30.5, 3.3), 0.6)
    # a name board over it, let in with iron
    plate = p.shape([(72, 3.5), (164, 3.5), (169, 10.5), (164, 17.5), (72, 17.5), (67, 10.5)])
    p.shade(plate, 0.9, 0.8, 0.1, 0.8)
    wooden(p, plate, (0.36, 0.075, 0.065), (0.22, 0.040, 0.040), 72, 0.9)
    p.relief(plate, 0.4, 0.45, 0.6)
    gilt(p, np.clip(p.shape([(73, 5), (163, 5), (167, 10.5), (163, 16), (73, 16), (69, 10.5)]) - p.shape([(73.4, 5.6), (162.6, 5.6), (166.2, 10.5), (162.6, 15.4), (73.4, 15.4), (69.8, 10.5)]), 0, 1))
    # a lighthouse
    x = 23.5
    p.lay(gaussian_filter(p.disc(x, 12.5, 6), 9), (1.0, 0.78, 0.40), 0.9)
    for s in (-1, 1):
        p.lay(p.shape([(x, 12.5), (x + s * 17, 7.5), (x + s * 17, 17.5)]) * np.exp(-np.abs(np.arange(p.W) / FINE - x) / 6.5)[None], (1.0, 0.86, 0.52), 0.55)
    tower = p.shape([(x - 2.9, 15.5), (x + 2.9, 15.5), (x + 4.6, 34), (x - 4.6, 34)])
    p.shade(tower, 0.8, 0.8, 0.1, 0.5)
    p.lay(tower, (0.93, 0.88, 0.76))
    for k in range(3):
        p.lay(tower * p.box(0, 17.5 + 6 * k, 60, 20.5 + 6 * k), (0.72, 0.18, 0.13))
    p.relief(tower, 0.8, 0.3, 0.7)
    p.lay(p.box(x - 3.9, 14.4, x + 3.9, 15.9, 0.4), (0.12, 0.11, 0.13))
    p.lay(p.box(x - 2.1, 9.8, x + 2.1, 14.4, 0.3), (1.0, 0.95, 0.74))
    p.lay(p.shape([(x - 3.1, 10.0), (x + 3.1, 10.0), (x, 5.6)]), (0.60, 0.15, 0.11))
    # and where the message is
    p.picture(f'{OUT}/tackle/message.png', 203, 13, 21, 21, shadow=0.9)
    p.keep('old')


def fill(name, top, bottom, w, h):
    p = Page(w, h)
    y, x = np.mgrid[0:p.H, 0:p.W] / FINE
    n = p.noise(8, max(4, w // 8), None, 3)
    p.lay(np.ones_like(p.a), p.fade(top, bottom) * (0.86 + 0.28 * n)[..., None])
    p.lay(np.exp(-((y - h * 0.24) / (h * 0.10)) ** 2), (1, 1, 0.95), 0.35)
    p.keep(name)


def brushed(name, w, h, alpha, colour=(0.020, 0.050, 0.075), seed=4):
    """One stroke with a broad brush: words lie on it."""
    p = Page(w, h)
    y, x = np.mgrid[0:p.H, 0:p.W].astype(float)
    y, x = y / p.H * 2 - 1, x / p.W * 2 - 1
    hairs = p.noise(seed, 3, h * 2, 3, 0.7)
    bend = 0.10 * np.sin(x * 2.4 + 1)
    end = 0.80 + 0.22 * (hairs - 0.5) - 0.10 * (y - bend) ** 2
    body = step(1.0, 0.90, np.abs(y - bend) / 0.74 + 0.10 * (p.noise(seed + 1, 20, 4, 3) - 0.5)) * step(0.0, 0.14, end - np.abs(x))
    dry = step(0.72, 1.0, np.abs(x) / 0.92 + 0.35 * (hairs - 0.5))
    p.lay(body, colour, alpha * (1 - 0.75 * dry * step(0.35, 0.7, hairs)) * (0.88 + 0.12 * hairs))
    p.keep(name)


def mouse(name, right):
    p = Page(12, 15)
    body = p.box(2, 1.5, 10, 13.5, 4)
    p.shade(body, 0.6, 0.8, 0, 0.4)
    p.lay(body, (0.93, 0.89, 0.78))
    half = body * (p.box(6, 0, 12, 6.8) if right else p.box(0, 0, 6, 6.8))
    p.lay(half, (0.86, 0.27, 0.17))
    p.lay(p.frame(2, 1.5, 10, 13.5, 4, 0.55), (0.16, 0.12, 0.10))
    p.lay(p.box(5.75, 1.5, 6.25, 6.8), (0.16, 0.12, 0.10))
    p.lay(p.box(2.2, 6.6, 9.8, 7.1), (0.16, 0.12, 0.10))
    p.keep(name)


def strikes():
    """About the middle when a fish bites: rays, as in old pictures of something loud."""
    p = Page(64, 64)
    rays = np.zeros_like(p.a)
    rng = np.random.default_rng(5)
    for k in range(18):
        a = TAU * k / 18 + rng.uniform(-0.05, 0.05)
        r0, r1, w = 13 + (k % 2) * 2.5, 22 + 6 * rng.random() + (0 if k % 2 else 3), 0.055
        rays = np.maximum(rays, p.shape([(32 + r0 * math.cos(a), 32 + r0 * math.sin(a)), (32 + r1 * math.cos(a - w), 32 + r1 * math.sin(a - w)), (32 + r1 * math.cos(a + w), 32 + r1 * math.sin(a + w))]))
    p.lay(np.clip(gaussian_filter(rays, 5) * 1.4, 0, 1), (0.9, 0.25, 0.10), 0.65)
    p.lay(rays, (1.0, 0.86, 0.46))
    p.keep('strikes')


def blot(name, seed):
    """The squid's ink on the eye."""
    rng = np.random.default_rng(seed)
    n = 440
    y, x = np.mgrid[0:n, 0:n] / n * 2 - 1
    field = np.zeros((n, n))
    for k in range(11):
        a, r = rng.random() * TAU, 0.26 * rng.random()
        field += 0.9 * np.exp(-(np.hypot(x - r * math.cos(a), y - r * math.sin(a)) / rng.uniform(0.16, 0.26)) ** 2)
    for k in range(26):
        a, r = rng.random() * TAU, rng.uniform(0.42, 0.88)
        s = rng.uniform(0.015, 0.075) * (1.15 - r)
        for t in np.linspace(0.30, 1, 34):
            field += 0.42 * np.exp(-(np.hypot(x - r * t * math.cos(a), y - r * t * math.sin(a)) / (s * (0.30 + 0.7 * t ** 3) + 0.004)) ** 2)
    # it runs down
    for k in range(5):
        cx, long_ = rng.uniform(-0.3, 0.3), rng.uniform(0.35, 0.75)
        field += 0.8 * np.exp(-((x - cx - 0.02 * np.sin(y * 9)) / 0.022) ** 2) * step(0, 0.1, y) * step(long_, long_ - 0.12, y) + 0.9 * np.exp(-(np.hypot(x - cx, y - long_ + 0.05) / 0.035) ** 2)
    a = step(0.42, 0.56, field)
    thick = step(0.45, 1.7, field)
    tone = np.array((0.055, 0.045, 0.10)) * (1 - thick)[..., None] + np.array((0.012, 0.010, 0.025)) * thick[..., None]
    dy, dx = np.gradient(gaussian_filter(np.minimum(field, 1.3), 3))
    shine = np.clip((-dy - 0.7 * dx) * 26 - 0.30, 0, 1)[..., None] * 0.35
    Image.fromarray((np.dstack([np.clip(tone + shine, 0, 1), a * (0.90 + 0.08 * thick)]) * 255).astype(np.uint8), 'RGBA').save(f'{OUT}/{name}.png', optimize=True)


# ---- paper

def tag():
    """A luggage label for what has just been landed."""
    p = Page(164, 136)
    x0, y0, x1, y1, c = 8, 10, 156, 130, 15
    outline = [(x0 + c, y0), (x1 - c, y0), (x1, y0 + c), (x1, y1 - 2), (x1 - 2, y1), (x0 + 2, y1), (x0, y1 - 2), (x0, y0 + c)]
    body = p.shape(outline)
    p.shade(body, 2.0, 0.65, 0.4, 1.4)
    _, far = rough_edge(p, x0, y0, x1, y1, 3)
    paper(p, body, np.maximum(far, 0), 81, (0.93, 0.85, 0.69))
    p.relief(body, 0.4, 0.35, 0.35)
    line = [(x0 + c + 1.6, y0 + 3.4), (x1 - c - 1.6, y0 + 3.4), (x1 - 3.4, y0 + c + 1.4), (x1 - 3.4, y1 - 3.4), (x0 + 3.4, y1 - 3.4), (x0 + 3.4, y0 + c + 1.4), (x0 + c + 1.6, y0 + 3.4)]
    pen(p, line, 0.55, (0.60, 0.17, 0.12), 0.8, 4)
    # its eye, and the string through it
    p.lay(p.disc(82, 18.5, 5.0), (0.70, 0.20, 0.14))
    p.relief(p.disc(82, 18.5, 5.0), 0.4, 0.5, 0.5)
    hole = p.disc(82, 18.5, 2.3)
    p.rgb *= (1 - hole)[..., None]
    p.a *= 1 - hole
    for s in (-1, 1):
        string = [(82 + s * 0.8, 17.6), (82 + s * 2.6, 9), (82 + s * 5.5 + 1.5, 0)]
        p.shade(p.line(string, 0.8), 0.5, 0.6, 0.2, 0.6)
        p.lay(p.line(string, 0.85), (0.80, 0.68, 0.46))
    for y in (94.0, 109.0):
        for x in np.arange(18, 146, 2.4):
            p.lay(p.disc(x, y, 0.28), INK, 0.55)
    p.keep('tag')


def ribbon():
    p = Page(112, 24)
    for s in (0, 1):
        f = lambda x: 112 - x if s else x
        tail = p.shape([(f(3), 8.5), (f(20), 8.5), (f(20), 21), (f(3), 21), (f(7.5), 14.7)])
        p.shade(tail, 0.8, 0.7, 0, 0.6)
        p.lay(tail, p.fade((0.56, 0.12, 0.085), (0.38, 0.065, 0.050)))
        p.lay(p.shape([(f(14), 18), (f(20), 18), (f(20), 21)]), (0.20, 0.03, 0.03))
    band = p.box(14, 4, 98, 18, 0.4)
    p.shade(band, 0.9, 0.7, 0, 0.8)
    weave = p.noise(9, 90, 40, 2)
    p.lay(band, p.fade((0.82, 0.24, 0.16), (0.62, 0.14, 0.10)) * (0.92 + 0.14 * weave)[..., None])
    for y in (5.4, 16.0):
        p.lay(p.box(14, y, 98, y + 0.6), (0.98, 0.84, 0.56), 0.75)
    p.relief(band, 0.8, 0.25, 0.4)
    p.keep('ribbon')


BOOK = (424, 236)
PAGES = (13, 214)
PLATES = ((8, 24), (8, 121))


def album():
    """The keeper's album, open: covers of cloth, two leaves, four places for plates."""
    w, h = BOOK
    p = Page(w, h)
    cover = p.box(4, 4, w - 4, h - 6, 5)
    p.shade(cover, 3.0, 0.8, 0.5, 2.2)
    cloth = p.noise(91, w, h, 2)
    p.lay(cover, p.fade((0.30, 0.105, 0.085), (0.20, 0.060, 0.055)) * (0.80 + 0.35 * cloth)[..., None])
    p.relief(cover, 0.7, 0.4, 0.6)
    for x0, x1, y0, y1 in ((4, 20, 4, 20), (w - 20, w - 4, 4, 20), (4, 20, h - 22, h - 6), (w - 20, w - 4, h - 22, h - 6)):
        cx, cy = x0 if x0 < 100 else x1, y0 if y0 < 100 else y1
        corner = p.shape([(cx, cy), (cx + (16 if x0 < 100 else -16), cy), (cx, cy + (16 if y0 < 100 else -16))]) * cover
        p.lay(corner, p.fade((0.86, 0.66, 0.34), (0.56, 0.37, 0.16)) * (0.85 + 0.2 * cloth)[..., None])
        p.relief(corner, 0.5, 0.5, 0.5)
    # the leaves under the one that is open
    for k in range(6, 0, -1):
        edge = p.box(9 - 0.55 * k + 2, 9 - 0.2 * k, w - 9 + 0.55 * k - 2, h - 12 + 0.62 * k, 1.2)
        p.lay(edge, np.array((0.90, 0.83, 0.68)) * (0.72 if k % 2 else 0.92))
    y, x = np.mgrid[0:p.H, 0:p.W] / FINE
    mid = w / 2
    for side in (0, 1):
        x0, x1 = (10, mid) if side == 0 else (mid, w - 10)
        mask, far = rough_edge(p, x0, 9.0, x1, h - 12.5, 95 + side, 0.22, cells=90)
        far = np.where((x < mid) if side == 0 else (x > mid), np.minimum(np.minimum(y - 9, h - 12.5 - y), (x - x0) if side == 0 else (x1 - x)), 0)
        paper(p, mask, np.maximum(far, 0), 101 + 7 * side, PAPER, 0.85)
        # it bends into the middle
        d = np.abs(x - mid)
        p.times(mask * np.exp(-d / 5.5) * 0.80, (0.42, 0.33, 0.25))
        p.times(mask * np.exp(-((d - 26) / 15) ** 2) * 0.10, (0.6, 0.5, 0.4))
        p.lay(mask * np.exp(-((d - 46) / 14) ** 2), (1, 1, 0.96), 0.16)
    ring_stain(p, 392, 196, 14, 7, 0.40)
    ring_stain(p, 38, 226, 11, 8, 0.25)
    for side, px in enumerate(PAGES):
        for k, (dx, dy) in enumerate(PLATES):
            plate_place(p, px + dx, dy, 121 + 10 * side + k)
        # between the two of a page
        flourish(p, px + 98, 117.5, 40, INK, 0.55, 0.35, 3 + side)
    # who has kept it draws in its margins
    doodles(p)
    p.keep('album')


def plate_place(p, x, y, seed):
    """Where a plate is kept: a finer sheet, held by four corners."""
    w, h = 112, 58
    sheet, far = rough_edge(p, x, y, x + w, y + h, seed, 0.12, cells=60)
    p.shade(sheet, 0.8, 0.35, 0.2, 0.6)
    paper(p, sheet, np.maximum(far, 0) + 3, seed, (0.975, 0.945, 0.860), 0.6)
    ruled(p, x + 2.6, y + 2.6, x + w - 2.6, y + h - 2.6, seed, 0.28, 0.55, over=0.0)
    for cx, cy, sx, sy in ((x, y, 1, 1), (x + w, y, -1, 1), (x, y + h, 1, -1), (x + w, y + h, -1, -1)):
        corner = p.shape([(cx - sx * 1.1, cy - sy * 1.1), (cx + sx * 9, cy - sy * 1.1), (cx - sx * 1.1, cy + sy * 9)])
        p.shade(corner, 0.4, 0.5, 0.1, 0.3)
        p.lay(corner, (0.23, 0.27, 0.29))
        p.relief(corner, 0.4, 0.3, 0.5)
        p.lay(p.line([(cx + sx * 7.6, cy - sy * 0.9), (cx - sx * 0.9, cy + sy * 7.6)], 0.35), GOLD, 0.7)


def doodles(p):
    # an anchor, an arrow of the winds, a small wave
    c, a = (0.36, 0.24, 0.17), 0.42
    x, y = 206, 224
    for px, py, r in ((402.5, 20, 6.5),):
        for k in range(4):
            t = TAU * k / 4
            q = lambda ang, rad: (px + rad * math.sin(ang), py - rad * math.cos(ang))
            p.lay(p.shape([q(t, r), q(t + TAU / 8, r * 0.26), (px, py)]), c, a)
            p.lay(np.clip(p.shape([q(t, r), q(t - TAU / 8, r * 0.26), (px, py)]) - p.shape([q(t, r * 0.86), q(t - TAU / 8 * 0.8, r * 0.18), (px, py)]), 0, 1), c, a)
            pen(p, [q(t + TAU / 8, r * 0.3), q(t + TAU / 8, r * 0.62)], 0.3, c, a)
        pen(p, [(px + r * 0.62 * math.cos(t), py + r * 0.62 * math.sin(t)) for t in np.linspace(0, TAU, 40)], 0.28, c, a)
    for k in range(3):
        wave = [(26 + 7 * k + 7 * t, 222.4 - 1.5 * math.sin(math.pi * t) ** 2) for t in np.linspace(0, 1, 14)]
        pen(p, wave, 0.4, c, a)


def shut(name, over):
    """A drop of wax with a cross in it."""
    p = Page(20, 20)
    rng = np.random.default_rng(2)
    wax = p.shape([(10 + (7.2 + rng.uniform(-0.7, 0.7)) * math.cos(TAU * k / 18), 10 + (7.2 + rng.uniform(-0.7, 0.7)) * math.sin(TAU * k / 18)) for k in range(18)])
    wax = step(0.35, 0.65, gaussian_filter(wax, 2.5))
    p.shade(wax, 0.8, 0.7, 0.2, 0.8)
    tone = (0.90, 0.24, 0.17) if over else (0.74, 0.14, 0.11)
    p.lay(wax, p.fade(tone, tone) * (0.85 + 0.25 * p.noise(3, 14))[..., None])
    p.relief(wax, 0.7, 0.7, 0.7)
    cross = np.maximum(p.line([(7.4, 7.4), (12.6, 12.6)], 1.3), p.line([(12.6, 7.4), (7.4, 12.6)], 1.3))
    p.lay(np.roll(cross, 2, 0), (1.0, 0.60, 0.50), 0.6)
    p.lay(cross, (0.34, 0.03, 0.03), 0.9)
    p.keep(name)


def corner(name, right, over):
    """A leaf's lower corner that one turns it by."""
    p = Page(26, 22)
    f = (lambda x: x) if right else (lambda x: 26 - x)
    lift = 17 if over else 13
    fold = p.shape([(f(24), 20 - lift), (f(24 - lift * 1.1), 20), (f(24 - lift * 0.72), 20 - lift * 0.78)])
    under = p.shape([(f(24), 20 - lift), (f(24 - lift * 1.1), 20), (f(24), 20)])
    p.lay(under, np.array((0.90, 0.83, 0.68)) * 0.62)
    p.shade(fold, 0.9, 0.6, -0.5 if right else 0.5, -0.4)
    p.lay(fold, p.fade((0.97, 0.93, 0.82), (0.86, 0.78, 0.62)))
    p.relief(fold, 0.5, 0.3, 0.4)
    mid = (f(24 - lift * 0.60), 20 - lift * 0.52)
    s = 1 if right else -1
    pen(p, [(mid[0] - s * 1.6, mid[1] - 1.9), (mid[0] + s * 1.2, mid[1]), (mid[0] - s * 1.6, mid[1] + 1.9)], 0.75, (0.55, 0.16, 0.11), 0.95)
    p.keep(name)


COUNTER = (372, 232)
SHELVES = (50, 101, 152)


def counter():
    """The keeper's own: the hut's awning, its boards, and a shelf for each of the three."""
    w, h = COUNTER
    p = Page(w, h)
    back = p.box(14, 20, w - 14, h - 10, 2)
    p.shade(back, 3.0, 0.8, 0.5, 2.0)
    y, x = np.mgrid[0:p.H, 0:p.W] / FINE
    # upright boards
    boards = 12
    each = (w - 28) / boards
    for k in range(boards):
        one = p.box(14 + each * k + 0.25, 20, 14 + each * (k + 1) - 0.25, h - 10, 0.4)
        grain = noise(130 + k, p.W, p.H, p.w // 2, 5, 4, 0.6)
        tone = np.array((0.205, 0.435, 0.430)) * (0.90 + 0.14 * math.sin(k * 2.4))
        p.lay(one, tone * (0.78 + 0.36 * grain)[..., None])
        bare = step(0.72, 0.84, noise(150 + k, p.W, p.H, 40, 12, 4) + 0.25 * step(h - 40, h - 10, y))
        p.lay(one * bare, np.array((0.56, 0.41, 0.26)) * (0.7 + 0.4 * grain)[..., None], 0.8)
        p.relief(one, 0.4, 0.25, 0.6)
    p.times(back * np.exp(-(y - 34) / 9.0) * (y > 30), (0.30, 0.32, 0.38))
    for k, sy in enumerate(SHELVES):
        # paper behind what is sold, and a shelf under it
        card, far = rough_edge(p, 66, sy + 1, w - 28, sy + 41, 160 + k, 0.25)
        p.shade(card, 0.9, 0.55, 0.2, 0.7)
        paper(p, card, np.maximum(far, 0), 170 + 5 * k)
        for px in (69.5, w - 31.5):
            nail(p, px, sy + 4.5, 0.95)
        niche = p.box(25, sy + 1, 62, sy + 41, 2)
        sunk(p, niche, 1.6, (0.10, 0.12, 0.13))
        p.lay(niche * np.exp(-np.hypot((x - 43.5) / 14, (y - sy - 24) / 15) ** 2), (1.0, 0.70, 0.34), 0.50)
        p.picture(f'{OUT}/tackle/{("line", "reel", "lamp")[k]}.png', 26.5, sy + 4.5, 34, 34, shadow=0.9)
        shelf = p.box(18, sy + 41.5, w - 18, sy + 46.5, 0.8)
        p.shade(shelf, 1.2, 0.75, 0, 1.4)
        wooden(p, shelf, (0.70, 0.50, 0.30), (0.50, 0.33, 0.18), 180 + k, 0.4)
        p.relief(shelf, 0.4, 0.5, 0.6)
        for i in range(3):
            sunk(p, p.disc(*notch(i, sy), 3.3), 0.5, (0.42, 0.30, 0.20))
    frame = p.frame(11, 17, w - 11, h - 7, 3, 5)
    p.shade(frame, 1.0, 0.7, 0.2, 0.8)
    wooden(p, frame, (0.93, 0.87, 0.74), (0.78, 0.70, 0.56), 190, 0.8)
    p.relief(frame, 0.5, 0.4, 0.6)
    # the awning
    stripes = 14
    s = (w - 8) / stripes
    for k in range(stripes):
        x0, x1 = 4 + s * k, 4 + s * (k + 1)
        cx = (x0 + x1) / 2
        lap = [(x0 + 6 * (1 - k / stripes * 2) * 0.5, 6), (x1 + 6 * (1 - (k + 1) / stripes * 2) * 0.5, 6), (x1, 31)] + [(cx + s / 2 * math.cos(a), 31 + 6.2 * math.sin(a)) for a in np.linspace(0, math.pi, 14)] + [(x0, 31)]
        one = p.shape(lap)
        p.shade(one, 0.9, 0.45, 0.1, 1.1)
        weave = p.noise(200, w, h, 2)
        tone = p.fade((0.88, 0.27, 0.18), (0.88, 0.27, 0.18)) if k % 2 == 0 else p.fade((0.98, 0.93, 0.80), (0.98, 0.93, 0.80))
        light = (0.72 + 0.34 * step(6, 30, y)) * (0.93 + 0.10 * weave)
        p.lay(one, tone * light[..., None])
        p.lay(one * step(29.8, 30.4, y) * step(31.4, 30.8, y), (0.1, 0.05, 0.05), 0.25)
    rod = p.box(3, 3.2, w - 3, 7.2, 2)
    p.shade(rod, 0.8, 0.7, 0, 0.9)
    p.lay(rod, p.fade((0.92, 0.74, 0.44), (0.92, 0.74, 0.44)) * (0.8 + 0.3 * p.noise(210, 60, 4))[..., None])
    p.relief(rod, 0.7, 0.6, 0.7)
    # a board for the name of it, a saucer for the pearls
    sign = p.box(104, 12, 268, 40, 3)
    p.shade(sign, 1.4, 0.8, 0.2, 1.4)
    wooden(p, sign, PAINT, PAINT_DEEP, 212)
    p.relief(sign, 0.5, 0.45, 0.6)
    gilt(p, p.frame(106.6, 14.6, 265.4, 37.4, 2.2, 0.55))
    for nx in (109.4, 262.6):
        nail(p, nx, 26, 1.2)
    p.keep('counter')


def notch(i, sy):
    return 76.0 + 9.4 * i, sy + 33.0


def star_pin():
    """One step bought: a brass pin with a star."""
    p = Page(10, 10)
    body = p.disc(5, 5, 3.6)
    p.shade(body, 0.5, 0.8, 0.1, 0.5)
    p.lay(body, p.fade((0.98, 0.80, 0.44), (0.70, 0.46, 0.18)))
    p.relief(body, 0.4, 0.6, 0.6)
    p.lay(p.shape([(5 + (2.6 if k % 2 == 0 else 1.1) * math.sin(math.pi * k / 5), 5.1 - (2.6 if k % 2 == 0 else 1.1) * math.cos(math.pi * k / 5)) for k in range(10)]), (0.45, 0.25, 0.08))
    p.keep('pin')


def price(name, tone, up):
    """What a thing costs, on a tag with a string; one takes it by that."""
    p = Page(82, 32)
    y0 = 6 - up
    points = [(16, y0), (76, y0), (77.5, y0 + 1.5), (77.5, y0 + 18.5), (76, y0 + 20), (16, y0 + 20), (6, y0 + 13.5), (6, y0 + 6.5)]
    body = p.shape(points)
    p.shade(body, 1.0 + 0.4 * up, 0.6, 0.2, 0.9 + up)
    paper(p, body, np.full((p.H, p.W), 9.0), 220, tone, 0.5)
    p.relief(body, 0.4, 0.4, 0.45)
    pen(p, [(x + (1.8 if x < 40 else -1.8), y + (1.8 if y < y0 + 10 else -1.8)) for x, y in ((16.4, y0), (77.5, y0), (77.5, y0 + 20), (16.4, y0 + 20), (6.4, y0 + 13), (6.4, y0 + 7), (16.4, y0))], 0.45, (0.55, 0.16, 0.11), 0.7)
    hole = p.disc(12.5, y0 + 10, 1.7)
    p.lay(p.disc(12.5, y0 + 10, 2.7), (0.72, 0.52, 0.26))
    p.lay(hole, (0.10, 0.08, 0.07))
    p.picture(ASSETS + '/textures/fx/pearl.png', 54, y0 + 4.5, 11, 11, shadow=0.6)
    p.keep(name)


LETTER = (268, 238)


def letter():
    """The message, unrolled: it still wants to roll up again."""
    w, h = LETTER
    p = Page(w, h)
    y, x = np.mgrid[0:p.H, 0:p.W] / FINE
    body, far = rough_edge(p, 16, 14, w - 16, h - 16, 230, 1.0, cells=40)
    p.shade(body, 3.0, 0.7, 0.6, 2.2)
    paper(p, body, np.maximum(far, 0), 231, (0.93, 0.86, 0.70), 1.5)
    # creases
    for cy in (78, 142):
        p.lay(body * np.exp(-((y - cy) / 0.5) ** 2), (1, 0.98, 0.9), 0.35)
        p.times(body * np.exp(-((y - cy - 1.4) / 1.5) ** 2) * 0.35, (0.62, 0.48, 0.32))
    stain = p.noise(233, 5, None, 5)
    p.times(body * step(0.55, 0.60, stain) * step(0.72, 0.60, stain) * 0.30, (0.62, 0.46, 0.28))
    for y0, up in ((4, True), (h - 24, False)):
        roll = p.box(9, y0, w - 9, y0 + 19, 7)
        p.shade(roll, 2.0, 0.65, 0.2, 1.6 if up else 0.4)
        t = np.clip((y - y0) / 19, 0, 1)
        light = 0.62 + 0.46 * np.sin(math.pi * np.clip(t * 0.9 + 0.05, 0, 1)) ** 0.9 - 0.22 * t
        fibres = p.noise(235 + up, 60, 6, 3)
        p.lay(roll, np.array((0.90, 0.81, 0.62)) * (light * (0.92 + 0.14 * fibres))[..., None])
        for ex, s in ((9, 1), (w - 9, -1)):
            end = p.mask(lambda d, k: d.ellipse(((ex - 3.2) * k, (y0 + 1) * k, (ex + 3.2) * k, (y0 + 18) * k), fill=255))
            p.lay(end, (0.70, 0.58, 0.40))
            for r in (0.72, 0.46, 0.22):
                q = [(ex + 3.0 * r * math.cos(a), y0 + 9.5 + 8.0 * r * math.sin(a)) for a in np.linspace(0, TAU, 40)]
                p.lay(p.line(q, 0.45), (0.34, 0.23, 0.13), 0.8)
    flourish(p, w / 2, 47, 62, INK, 0.75, 0.42)
    flourish(p, w / 2, 122, 44, INK, 0.55, 0.36)
    # sealed once with a shell
    sx, sy = 226, 178
    rng = np.random.default_rng(9)
    wax = p.shape([(sx + (12.6 + rng.uniform(-1.3, 1.3)) * math.cos(TAU * k / 22), sy + (12.6 + rng.uniform(-1.3, 1.3)) * math.sin(TAU * k / 22)) for k in range(22)])
    wax = step(0.35, 0.65, gaussian_filter(wax, 3))
    p.shade(wax, 1.0, 0.6, 0.3, 0.9)
    p.lay(wax, p.fade((0.74, 0.14, 0.11), (0.74, 0.14, 0.11)) * (0.85 + 0.25 * p.noise(240, 30))[..., None])
    p.relief(wax, 0.9, 0.7, 0.7)
    ring = np.clip(p.disc(sx, sy, 9.2) - p.disc(sx, sy, 8.4), 0, 1)
    p.lay(ring, (0.36, 0.04, 0.04), 0.8)
    for k in range(7):
        a = math.pi * (1.12 + 0.76 * k / 6)
        tip = (sx + 6.6 * math.cos(a), sy + 2.6 + 8.2 * math.sin(a))
        p.lay(p.line([(sx, sy + 4.6), tip], 1.0), (0.42, 0.05, 0.05), 0.85)
        p.lay(p.line([(sx - 0.4, sy + 4.2), (tip[0] - 0.4, tip[1] - 0.4)], 0.4), (1.0, 0.55, 0.45), 0.7)
    p.keep('letter')


def button(name, top, bottom, down=0.0, lit=0.0):
    p = Page(112, 30)
    y0 = 5 + down
    body = p.shape([(9, y0), (103, y0), (107, y0 + 9.5), (103, y0 + 19), (9, y0 + 19), (5, y0 + 9.5)])
    p.shade(body, 1.2, 0.7, 0.2, 1.1 - 0.7 * down)
    wooden(p, body, top, bottom, 251, 0.8)
    p.relief(body, 0.5, 0.45, 0.6)
    rim = np.clip(p.shape([(10.2, y0 + 2), (101.8, y0 + 2), (104.8, y0 + 9.5), (101.8, y0 + 17), (10.2, y0 + 17), (7.2, y0 + 9.5)]) - p.shape([(10.6, y0 + 2.6), (101.4, y0 + 2.6), (104.1, y0 + 9.5), (101.4, y0 + 16.4), (10.6, y0 + 16.4), (7.9, y0 + 9.5)]), 0, 1)
    gilt(p, rim)
    if lit:
        p.lay(body, (1.0, 0.86, 0.60), lit)
    p.keep(name)


ALL = {
    'purse': purse, 'pip': pip_on, 'sky_calm': lambda: sky('calm'), 'sky_rain': lambda: sky('rain'), 'sky_storm': lambda: sky('storm'), 'sky_dawn': lambda: sky('dawn'),
    'plank': lambda: plank('plank', True), 'plank_gone': lambda: plank('plank_gone', False), 'gauge': lambda: gauge('gauge', False), 'throw': lambda: gauge('throw', True), 'frays': frays,
    'tray': tray, 'chosen': chosen, 'depth': depth, 'old': old, 'old_left': lambda: fill('old_left', (1.0, 0.66, 0.36), (0.80, 0.22, 0.14), 174, 7),
    'stroke': lambda: brushed('stroke', 250, 34, 0.80), 'under': lambda: brushed('under', 230, 24, 0.66, seed=14), 'mouse_left': lambda: mouse('mouse_left', False), 'mouse_right': lambda: mouse('mouse_right', True), 'strikes': strikes,
    'blot_a': lambda: blot('blot_a', 3), 'blot_b': lambda: blot('blot_b', 8), 'tag': tag, 'ribbon': ribbon,
    'album': album, 'back': lambda: corner('back', False, False), 'back_on': lambda: corner('back_on', False, True), 'on': lambda: corner('on', True, False), 'on_on': lambda: corner('on_on', True, True),
    'shut': lambda: shut('shut', False), 'shut_on': lambda: shut('shut_on', True), 'counter': counter, 'pin': star_pin, 'price': lambda: price('price', (0.96, 0.90, 0.76), 0), 'price_on': lambda: price('price_on', (1.0, 0.96, 0.84), 1), 'price_down': lambda: price('price_down', (0.88, 0.80, 0.64), -1),
    'letter': letter, 'button': lambda: button('button', PAINT, PAINT_DEEP), 'button_on': lambda: button('button_on', PAINT, PAINT_DEEP, 0, 0.16), 'button_down': lambda: button('button_down', PAINT_DEEP, PAINT_DEEP, 1),
    'main': lambda: button('main', RED, RED_DEEP), 'main_on': lambda: button('main_on', RED, RED_DEEP, 0, 0.16), 'main_down': lambda: button('main_down', RED_DEEP, RED_DEEP, 1),
}
if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    for name in sys.argv[2:] or ALL:
        ALL[name]()
