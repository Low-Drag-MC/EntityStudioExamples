"""python fx.py <assets folder>: what flies about in the room's effects. What is white gets its colour in the game."""
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

MORE = 4
TAU = 2 * math.pi
INK = (22, 44, 122)


class Picture:
    """Painted {MORE} times as large as it is kept. Its unit is a pixel of the finished one."""

    def __init__(self, w, h=None):
        self.w, self.h = w, h or w
        self.image = Image.new('RGBA', (self.w * MORE, self.h * MORE), (0, 0, 0, 0))

    def fill(self, points, colour, alpha=255):
        layer = Image.new('RGBA', self.image.size, (0, 0, 0, 0))
        ImageDraw.Draw(layer).polygon([(x * MORE, y * MORE) for x, y in points], fill=(*colour, alpha))
        self.image = Image.alpha_composite(self.image, layer)

    def dot(self, x, y, r, colour, alpha=255):
        self.fill([(x + r * math.cos(TAU * i / 48), y + r * math.sin(TAU * i / 48)) for i in range(48)], colour, alpha)

    def stroke(self, points, wide, colour, alpha=255, ends=0.25):
        """A brush's: thinner where it begins and ends."""
        layer = Image.new('RGBA', self.image.size, (0, 0, 0, 0))
        pen = ImageDraw.Draw(layer)
        many = len(points) - 1
        for i, ((ax, ay), (bx, by)) in enumerate(zip(points, points[1:])):
            steps = max(6, int(2 * math.hypot(bx - ax, by - ay)))
            for k in range(steps + 1):
                t = (i + k / steps) / many
                r = wide / 2 * (ends + (1 - ends) * math.sin(math.pi * min(max(t, 0), 1)) ** 0.6) * MORE
                x, y = (ax + (bx - ax) * k / steps) * MORE, (ay + (by - ay) * k / steps) * MORE
                pen.ellipse((x - r, y - r, x + r, y + r), fill=(*colour, alpha))
        self.image = Image.alpha_composite(self.image, layer)

    def keep(self):
        """Smaller, with the colour of its edges running on under what is clear, so that no dark rim is drawn."""
        a = np.asarray(self.image, float) / 255
        over = np.dstack([a[..., :3] * a[..., 3:], a[..., 3]]).reshape(self.h, MORE, self.w, MORE, 4).mean((1, 3))
        rgb = over[..., :3] / np.maximum(over[..., 3:], 1e-6)
        held = over[..., 3] > 0.02
        spread, weight = rgb * held[..., None], held.astype(float)
        for _ in range(6):
            near = sum(np.roll(spread, s, (0, 1)) for s in ((0, 1), (0, -1), (1, 0), (-1, 0)))
            many = sum(np.roll(weight, s, (0, 1)) for s in ((0, 1), (0, -1), (1, 0), (-1, 0)))
            fresh = (weight == 0) & (many > 0)
            spread[fresh], weight[fresh] = near[fresh] / many[fresh][:, None], 1
        rgb = np.where(held[..., None], rgb, spread)
        return Image.fromarray((np.dstack([np.clip(rgb, 0, 1), over[..., 3]]) * 255 + 0.5).astype(np.uint8), 'RGBA')


def side_by_side(folder, name, pictures):
    kept = [p.keep() for p in pictures]
    whole = Image.new('RGBA', (sum(k.width for k in kept), kept[0].height))
    x = 0
    for k in kept:
        whole.paste(k, (x, 0))
        x += k.width
    whole.save(f'{folder}/{name}.png')
    print(name, whole.size)


def arc(x, y, r, begins, ends, n=40, shrink=0.0):
    return [(x + r * (1 - shrink * i / n) * math.cos(begins + (ends - begins) * i / n),
             y + r * (1 - shrink * i / n) * math.sin(begins + (ends - begins) * i / n)) for i in range(n + 1)]


def straw(folder):
    """Four blades of what the china is packed in, each bent another way."""
    def blade(bend, twist, wide):
        p = Picture(48, 128)
        t = np.linspace(0, 1, 40)
        x = 24 + bend * np.sin(t * math.pi * twist)
        y = 5 + 118 * t
        half = wide / 2 * (0.45 + 0.55 * np.sin(np.pi * np.clip(t * 0.94 + 0.03, 0, 1)) ** 0.5)
        left, right = list(zip(x - half, y)), list(zip(x + half, y))
        p.fill(left + right[::-1], (150, 104, 40))
        p.fill([(a + 1.1, b) for a, b in left] + [(a - 1.1, b) for a, b in right[::-1]], (238, 204, 124))
        p.fill([(a + 1.4, b) for a, b in left] + [(a + half[i] * 0.9, b) for i, (a, b) in reversed(list(enumerate(left)))], (255, 236, 176))
        return p
    side_by_side(folder, 'straw', [blade(9, 1.0, 7), blade(-7, 1.7, 6), blade(12, 0.8, 5), blade(4, 2.4, 8)])


def chip(folder):
    """Four bits of blue and white: their broken edge, their glaze and what was painted on them."""
    rng = np.random.default_rng(11)

    def bit(points, painted):
        p = Picture(64)
        middle = np.mean(points, 0)
        inner = [tuple(middle + (np.array(q) - middle) * 0.90 + (-0.6, -1.2)) for q in points]
        p.fill([(x + 1, y + 2.5) for x, y in points], (150, 140, 128))
        p.fill(points, (214, 204, 188))
        p.fill(inner, (246, 249, 255))
        before = p.image.copy()
        painted(p)
        # only on its face
        mask = Image.new('L', p.image.size, 0)
        ImageDraw.Draw(mask).polygon([(x * MORE, y * MORE) for x, y in inner], fill=255)
        p.image = Image.composite(p.image, before, mask)
        p.stroke([tuple(middle + (np.array(q) - middle) * 0.66 + (-2, -4)) for q in points[:3]], 2.2, (255, 255, 255), 210)
        return p

    def rings(p):
        for r, wide in ((52, 4.5), (44, 1.8), (30, 3)):
            p.stroke(arc(66, 70, r, math.pi, 1.55 * math.pi), wide, INK, 240, 1)

    def scroll(p):
        p.stroke(arc(30, 36, 17, 0.4, 7.6, 60, 0.85), 4, INK, 235)
        p.dot(46, 18, 3.4, INK)

    def leaves(p):
        p.stroke([(8, 54), (28, 38), (56, 14)], 3, INK, 235)
        for x, y, way in ((20, 44, -1), (32, 34, 1), (43, 24, -1)):
            p.fill([(x, y), (x + 4 * way, y - 12), (x + 13 * way, y - 13 * way), (x + 8, y)], INK, 200)

    def gilt(p):
        p.stroke([(0, 18), (64, 10)], 7, (214, 160, 56), 255, 1)
        p.stroke([(0, 28), (64, 20)], 2.4, INK, 235, 1)
        p.stroke(arc(34, 56, 18, math.pi, TAU), 3, INK, 235, 1)

    shapes = [[(10, 14), (44, 6), (58, 32), (38, 58), (14, 46)], [(6, 26), (30, 6), (60, 20), (46, 56)],
              [(12, 10), (54, 18), (50, 52), (22, 58), (6, 38)], [(8, 12), (58, 8), (52, 38), (30, 58)]]
    shapes = [[(x + rng.uniform(-1, 1), y + rng.uniform(-1, 1)) for x, y in s] for s in shapes]
    side_by_side(folder, 'chip', [bit(s, f) for s, f in zip(shapes, (rings, scroll, leaves, gilt))])


def cloud(folder):
    """Two clouds as they are painted on china: lobes, each with a scroll in it."""
    def one(lobes, tail):
        p = Picture(128)
        for x, y, r in lobes:
            p.dot(x, y, r + 2.4, (176, 188, 214))
        for x, y, r in lobes:
            p.dot(x, y, r, (240, 243, 250))
        for x, y, r in lobes:
            p.dot(x - r * 0.18, y - r * 0.22, r * 0.72, (255, 255, 255), 200)
        for x, y, r in lobes[:3]:
            p.stroke(arc(x, y, r * 0.74, tail, tail + 4.9, 50, 0.72), 2.6, (150, 166, 204), 210)
        return p
    side_by_side(folder, 'cloud', [
        one([(48, 60, 27), (82, 70, 23), (64, 86, 20), (30, 82, 17), (100, 88, 14)], 2.4),
        one([(76, 58, 28), (44, 74, 22), (92, 86, 19), (64, 90, 18), (24, 88, 13)], 0.6)])


def spark(folder):
    y, x = np.mgrid[0:96, 0:96]
    x, y = np.abs(x + 0.5 - 48) / 46, np.abs(y + 0.5 - 48) / 46
    a = np.clip(np.clip(1 - np.sqrt(x) - np.sqrt(y), 0, 1) * 3.2 + np.clip(1 - np.hypot(x, y) * 2.4, 0, 1) ** 2 * 0.5, 0, 1)
    Image.fromarray((np.dstack([np.ones_like(a)] * 3 + [a]) * 255).astype(np.uint8), 'RGBA').save(f'{folder}/spark.png')


def drop(folder):
    """Two drops of something thick: a light and a shade of its own in each."""
    def one(points):
        p = Picture(64)
        for x, y, r in points:
            p.dot(x, y, r, (178, 178, 178))
        for x, y, r in points:
            p.dot(x - r * 0.10, y - r * 0.12, r * 0.84, (236, 236, 236))
        x, y, r = points[0]
        p.dot(x - r * 0.36, y - r * 0.40, r * 0.26, (255, 255, 255))
        return p
    side_by_side(folder, 'drop', [one([(32, 34, 21), (32, 20, 13), (32, 11, 6)]), one([(28, 36, 19), (42, 26, 12), (50, 16, 6)])])


def splash(folder):
    """Two that spread where they fell."""
    def one(seed):
        rng = np.random.default_rng(seed)
        p = Picture(128)
        n = 220
        a = np.linspace(0, TAU, n, endpoint=False)
        r = 34 + sum(rng.uniform(2, 7) * np.sin(a * k + rng.uniform(0, TAU)) for k in (3, 5, 8, 13))
        tips = rng.uniform(0, TAU, 9)
        for tip in tips:
            r += rng.uniform(8, 20) * np.exp(-((np.angle(np.exp(1j * (a - tip)))) / 0.10) ** 2)
        edge = [(64 + q * math.cos(b), 64 + q * math.sin(b)) for q, b in zip(r, a)]
        p.fill(edge, (170, 170, 170))
        p.fill([(64 + (x - 64) * 0.91, 64 + (y - 64) * 0.91) for x, y in edge], (232, 232, 232))
        for tip in tips:
            far = rng.uniform(52, 60)
            p.dot(64 + far * math.cos(tip), 64 + far * math.sin(tip), rng.uniform(1.8, 4), (220, 220, 220))
        p.stroke(arc(58, 58, 22, 3.3, 4.9), 4, (255, 255, 255))
        return p
    side_by_side(folder, 'splash', [one(3), one(14)])


def flake(folder):
    """Four flakes of gold leaf."""
    rng = np.random.default_rng(21)

    def one():
        p = Picture(48)
        n = 9
        points = [(24 + rng.uniform(9, 21) * math.cos(TAU * i / n), 24 + rng.uniform(9, 21) * math.sin(TAU * i / n)) for i in range(n)]
        p.fill(points, (196, 128, 34))
        p.fill([(24 + (x - 24) * 0.86 - 1, 24 + (y - 24) * 0.86 - 1.4) for x, y in points], (250, 200, 92))
        p.fill([(x, y) for x, y in points[:4]] + [(24, 24)], (255, 240, 178), 200)
        return p
    side_by_side(folder, 'flake', [one() for _ in range(4)])


def paper(folder):
    """What is thrown when it is won: red and gold paper, a plum blossom, and a sticker off a crate."""
    def cut(colour, shade):
        p = Picture(64)
        p.fill([(14, 8), (50, 8), (50, 56), (14, 56)], shade)
        p.fill([(16, 10), (48, 10), (48, 54), (16, 54)], colour)
        p.stroke([(32, 16), (44, 32), (32, 48), (20, 32), (32, 16)], 3, shade, 255, 1)
        p.dot(32, 32, 4, shade)
        return p

    def blossom():
        p = Picture(64)
        for i in range(5):
            a = TAU * i / 5 - TAU / 4
            p.dot(32 + 15 * math.cos(a), 32 + 15 * math.sin(a), 13, (214, 92, 128))
        for i in range(5):
            a = TAU * i / 5 - TAU / 4
            p.dot(32 + 15 * math.cos(a), 32 + 15 * math.sin(a), 11, (255, 208, 220))
        for i in range(10):
            a = TAU * i / 10
            p.stroke([(32, 32), (32 + 11 * math.cos(a), 32 + 11 * math.sin(a))], 1.4, (214, 92, 128), 255, 1)
        p.dot(32, 32, 4, (250, 196, 84))
        return p

    def sticker():
        p = Picture(64)
        p.fill([(8, 8), (56, 8), (56, 56), (8, 56)], (198, 46, 36))
        p.fill([(11, 11), (53, 11), (53, 53), (11, 53)], (250, 244, 230))
        for x in (23, 41):
            p.fill([(x, 15), (x + 9, 28), (x + 3.4, 28), (x + 3.4, 43), (x - 3.4, 43), (x - 3.4, 28), (x - 9, 28)], (198, 46, 36))
        p.fill([(14, 46), (50, 46), (50, 50), (14, 50)], (198, 46, 36))
        return p
    side_by_side(folder, 'paper', [cut((224, 54, 44), (150, 22, 22)), cut((250, 202, 96), (186, 118, 26)), blossom(), sticker()])


def wave(folder):
    """A ring of the waves that run round the foot of a vase."""
    p = Picture(256)
    many = 20
    for i in range(many):
        a = TAU * i / many
        x, y = 128 + 102 * math.cos(a), 128 + 102 * math.sin(a)
        p.dot(x, y, 19, (255, 255, 255), 255)
        p.dot(x, y, 15.5, (120, 120, 120), 255)
        p.dot(x, y, 12.5, (235, 235, 235), 255)
        p.dot(x, y, 8, (120, 120, 120), 255)
        p.dot(x, y, 4.5, (255, 255, 255), 255)
    a = np.asarray(p.image, float).copy()
    h, w = a.shape[:2]
    gy, gx = np.mgrid[0:h, 0:w]
    r = np.hypot(gx / MORE - 128, gy / MORE - 128)
    # only what stands out over the ring's foot, and dark is clear
    a[..., 3] *= np.clip((r - 92) / 1.5, 0, 1) * np.clip(a[..., 0] / 255, 0, 1) ** 1.5
    line = np.clip(2.2 - np.abs(r - 90), 0, 1) * 255
    a[..., 3] = np.maximum(a[..., 3], line)
    # the ring's glow, out of its foot
    a[..., 3] = np.maximum(a[..., 3], 90 * np.clip((r - 58) / 32, 0, 1) ** 2 * (r < 90))
    a[..., :3] = 255
    p.image = Image.fromarray(a.astype(np.uint8), 'RGBA')
    side_by_side(folder, 'wave', [p])


def seal(folder):
    """The panels' own mark: two arrows, and the ground they point to."""
    p = Picture(256)
    white = (255, 255, 255)
    for x in (88, 168):
        p.fill([(x, 190), (x - 36, 138), (x - 15, 138), (x - 15, 56), (x + 15, 56), (x + 15, 138), (x + 36, 138)], white)
    p.fill([(44, 206), (212, 206), (212, 222), (44, 222)], white)
    glow = p.image.filter(ImageFilter.GaussianBlur(9 * MORE))
    a = np.asarray(glow).copy()
    a[..., :3] = 255
    a[..., 3] = np.minimum(a[..., 3].astype(int) * 2 // 3, 255)
    p.image = Image.alpha_composite(Image.fromarray(a), p.image)
    side_by_side(folder, 'seal', [p])


if __name__ == '__main__':
    folder = sys.argv[1] + '/textures/fx'
    os.makedirs(folder, exist_ok=True)
    for make in (straw, chip, cloud, spark, drop, splash, flake, paper, wave, seal):
        make(folder)
