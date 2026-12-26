"""python drawn.py <folder for the models' pictures> <assets folder>: what is drawn and not modelled in the nursery.

Into the first: rug, wallpaper, night (what is seen through the window), ship and ancestor (two pictures on the wall): Blender
bakes them into the models (room.py). Into the assets: textures/thing/grain.png (the floor boards' wood, repeating; its height
in alpha) and chalk.png (what a child has drawn on the floor, 64 texels a block)."""
import math
import os
import random
import sys

import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFilter, ImageFont


def noise(h, w, fine, coarse, seed, stretch=1.0, power=1.0):
    """Repeating noise between 0 and 1; its waves are `coarse` to `fine` to a picture, `stretch` times longer along x."""
    rng = np.random.default_rng(seed)
    y, x = np.meshgrid(np.fft.fftfreq(h) * h, np.fft.fftfreq(w) * w, indexing='ij')
    f = np.hypot(x * stretch, y)
    keep = np.where((f >= coarse) & (f <= fine), 1 / np.maximum(f, 1) ** power, 0)
    out = np.fft.ifft2(np.fft.fft2(rng.standard_normal((h, w))) * keep).real
    low, high = np.percentile(out, (1, 99))
    return np.clip((out - low) / (high - low), 0, 1)


def star(cx, cy, r, points=5, inner=0.42, turn=-90):
    return [(cx + (r if i % 2 == 0 else r * inner) * math.cos(math.radians(turn + 180 / points * i)), cy + (r if i % 2 == 0 else r * inner) * math.sin(math.radians(turn + 180 / points * i))) for i in range(points * 2)]


def worn(image, seed, amount=0.16, scale=60):
    """Not as even as it came from the brush."""
    a = np.asarray(image.convert('RGB')).astype(float)
    h, w = a.shape[:2]
    k = 1 - amount * noise(h, w, scale, 1, seed) - amount * 0.6 * (noise(h, w, 400, 60, seed + 1, power=0.3) - 0.3)
    return Image.fromarray(np.clip(a * k[:, :, None], 0, 255).astype(np.uint8))


def rug():
    """11 by 8 blocks; quiet, for whole armies stand on it."""
    W, H, s = 2048, 1490, 2
    im = Image.new('RGB', (W * s, H * s), (96, 26, 28))
    d = ImageDraw.Draw(im)
    cx, cy = W * s / 2, H * s / 2

    def ring(t, colour):
        """An oval so far in from the edge, in shares of the short half."""
        a, b = cx - t * cy, cy - t * cy
        d.ellipse((cx - a, cy - b, cx + a, cy + b), fill=colour)

    def along(t, count):
        a, b = cx - t * cy, cy - t * cy
        far, spots, last = [0.0], [], (a, 0)
        fine = 4000
        for i in range(1, fine + 1):
            p = (a * math.cos(2 * math.pi * i / fine), b * math.sin(2 * math.pi * i / fine))
            far.append(far[-1] + math.dist(p, last))
            last = p
        for k in range(count):
            i = int(np.searchsorted(far, far[-1] * k / count))
            q = 2 * math.pi * i / fine
            spots.append((cx + a * math.cos(q), cy + b * math.sin(q), math.degrees(math.atan2(b * math.cos(q), -a * math.sin(q)))))
        return spots
    ring(0.0, (74, 22, 26)), ring(0.030, (168, 134, 84)), ring(0.045, (98, 28, 30))
    for x, y, turn in along(0.115, 74):
        q = math.radians(turn)
        r = 0.045 * cy
        d.polygon([(x + r * 1.25 * math.cos(q + a) * k, y + r * 1.25 * math.sin(q + a) * k) for a, k in ((0, 1), (math.pi / 2, .8), (math.pi, 1), (-math.pi / 2, .8))], fill=(172, 140, 92))
        d.polygon([(x + r * 0.62 * math.cos(q + a), y + r * 0.62 * math.sin(q + a)) for a in (0, math.pi / 2, math.pi, -math.pi / 2)], fill=(42, 58, 84))
    ring(0.185, (168, 134, 84)), ring(0.198, (30, 44, 70)), ring(0.290, (128, 104, 72)), ring(0.299, (40, 56, 86))
    for i, (x, y, turn) in enumerate(along(0.244, 46)):
        if i % 2:
            d.polygon(star(x, y, 0.034 * cy, 5, turn=turn), fill=(156, 128, 86))
        else:
            r = 0.016 * cy
            d.ellipse((x - r, y - r, x + r, y + r), fill=(134, 48, 44))
    rng = random.Random(4)
    taken = []
    while len(taken) < 66:
        a, q = rng.random() * 2 * math.pi, 0.46 + 0.52 * math.sqrt(rng.random())
        x, y = cx + q * (cx - 0.34 * cy) * math.cos(a), cy + q * 0.66 * cy * math.sin(a)
        if all(math.dist((x, y), t) > 0.115 * cy for t in taken) and math.dist((x, y), (cx, cy)) > 0.44 * cy:
            taken.append((x, y))
    for i, (x, y) in enumerate(taken):
        r = (0.030 + 0.016 * rng.random()) * cy
        if i % 6 == 0:
            moon = Image.new('L', (int(4 * r), int(4 * r)), 0)
            m = ImageDraw.Draw(moon)
            m.ellipse((r * 0.8, r * 0.8, r * 3.2, r * 3.2), fill=255)
            m.ellipse((r * 1.45, r * 0.6, r * 3.55, r * 2.7), fill=0)
            im.paste((132, 116, 86), (int(x - 2 * r), int(y - 2 * r)), moon)
        else:
            d.polygon(star(x, y, r, 4 if i % 3 else 8, 0.32 if i % 3 else 0.5, rng.random() * 90), fill=(104, 104, 98) if i % 2 else (122, 106, 78))
    # a wind rose in the middle
    r = 0.36 * cy
    for radius, colour in ((r * 1.02, (128, 104, 72)), (r * 0.985, (30, 44, 70)), (r * 0.62, (128, 104, 72)), (r * 0.60, (92, 32, 34))):
        d.ellipse((cx - radius, cy - radius, cx + radius, cy + radius), fill=colour)
    for turn, long, a, b in ((45, 0.66, (112, 92, 66), (62, 52, 54)), (0, 0.94, (170, 142, 98), (106, 40, 40))):
        for i in range(4):
            q = math.radians(turn + 90 * i)
            tip = (cx + long * r * math.cos(q), cy + long * r * math.sin(q))
            for side, colour in ((1, a), (-1, b)):
                hip = (cx + 0.19 * r * math.cos(q + side * math.pi / 4), cy + 0.19 * r * math.sin(q + side * math.pi / 4))
                d.polygon([(cx, cy), hip, tip], fill=colour)
    im = im.resize((W, H), Image.LANCZOS)
    # its knots: rows of tufts, and here and there a paler thread
    a = np.asarray(im).astype(float)
    rows = noise(H, W, 700, 120, 3, power=0.1)
    fade = noise(H, W, 9, 1, 8)
    a *= (0.80 + 0.30 * rows + 0.10 * fade - 0.05)[:, :, None]
    grey = a.mean(axis=2, keepdims=True)
    a = a + (grey - a) * (0.10 + 0.16 * fade[:, :, None])
    return Image.fromarray(np.clip(a, 0, 255).astype(np.uint8))


def wallpaper():
    """2.6 by 2.6 blocks, repeating."""
    n, s = 1024, 2
    im = Image.new('RGB', (n * s, n * s), (58, 84, 84))
    d = ImageDraw.Draw(im)
    N = n * s
    for i in range(8):
        x = N * i / 8
        d.rectangle((x, 0, x + N / 16, N), fill=(64, 91, 90))
        d.rectangle((x - 2, 0, x + 2, N), fill=(98, 112, 94))

    def wreath(x, y, r):
        for i in range(26):
            a = 2 * math.pi * i / 26
            px, py = x + r * math.cos(a), y + r * math.sin(a)
            for lean in (-0.55, 0.0, 0.55):
                q = a + math.pi / 2 + lean
                d.line((px, py, px + 0.40 * r * math.cos(q), py + 0.40 * r * math.sin(q)), fill=(84, 116, 98), width=7)
        for i in range(6):
            a = 2 * math.pi * (i + 0.5) / 6
            px, py = x + r * math.cos(a), y + r * math.sin(a)
            d.ellipse((px - 11, py - 11, px + 11, py + 11), fill=(140, 72, 62))
        d.polygon(star(x, y, r * 0.52, 5), fill=(146, 132, 92))
        d.polygon([(x, y + r * 0.95), (x - 46, y + r * 0.72), (x - 40, y + r * 1.20)], fill=(140, 72, 62))
        d.polygon([(x, y + r * 0.95), (x + 46, y + r * 0.72), (x + 40, y + r * 1.20)], fill=(140, 72, 62))
    for x, y in ((0.28125, 0.25), (0.78125, 0.75)):
        wreath(N * x, N * y, N * 0.085)
    for x, y in ((0.78125, 0.25), (0.28125, 0.75)):
        x, y = N * x, N * y
        for k in range(6):
            q = math.radians(60 * k)
            d.line((x, y, x + 62 * math.cos(q), y + 62 * math.sin(q)), fill=(104, 124, 112), width=8)
            for t in (0.45, 0.72):
                px, py = x + 62 * t * math.cos(q), y + 62 * t * math.sin(q)
                for side in (-0.9, 0.9):
                    d.line((px, py, px + 20 * math.cos(q + side), py + 20 * math.sin(q + side)), fill=(104, 124, 112), width=6)
    return worn(im.resize((n, n), Image.LANCZOS), 6, 0.14)


def night():
    """The town under the snow, on a winter's night."""
    n = 1024
    rows = np.linspace(0, 1, n)[:, None]
    sky = np.array((10, 18, 48))[None, None] * (1 - rows[:, :, None]) + np.array((52, 82, 134))[None, None] * rows[:, :, None]
    sky = np.repeat(sky, n, axis=1)
    y, x = np.mgrid[0:n, 0:n]
    mx, my, mr = 700, 250, 92
    far = np.hypot(x - mx, y - my)
    sky += (np.exp(-np.maximum(far - mr, 0) / 120) * 70)[:, :, None] * np.array((0.8, 0.9, 1.0))
    im = Image.fromarray(np.clip(sky, 0, 255).astype(np.uint8))
    d = ImageDraw.Draw(im)
    rng = random.Random(12)
    for _ in range(170):
        a, b, r = rng.random() * n, rng.random() ** 1.4 * 620, rng.choice((1, 1, 1.4, 2.2))
        if math.dist((a, b), (mx, my)) > mr * 1.6:
            d.ellipse((a - r, b - r, a + r, b + r), fill=(208, 222, 255))
    d.ellipse((mx - mr, my - mr, mx + mr, my + mr), fill=(244, 246, 236))
    for a, b, r in ((-30, -20, 22), (24, 14, 30), (-8, 44, 14), (42, -36, 12)):
        d.ellipse((mx + a - r, my + b - r, mx + a + r, my + b + r), fill=(222, 228, 224))
    # hills, then roofs before roofs
    d.polygon([(0, 720)] + [(i * 32, 690 - 46 * math.sin(i * 0.21 + 1) - 20 * math.sin(i * 0.53)) for i in range(33)] + [(n, 1024), (0, 1024)], fill=(78, 106, 152))
    for row, (base, wall, roof) in enumerate((((800), (44, 56, 92), (150, 176, 214)), ((880), (34, 42, 72), (182, 204, 234)), ((985), (24, 28, 50), (214, 230, 250)))):
        if row == 1:
            # a church, for the clock
            d.rectangle((190, 560, 260, 900), fill=(36, 46, 80))
            d.polygon([(178, 566), (225, 400), (272, 566)], fill=(168, 192, 226))
            d.ellipse((204, 596, 246, 638), fill=(255, 222, 150))
            d.line((225, 617, 225, 602), fill=(60, 40, 30), width=4)
            d.line((225, 617, 216, 610), fill=(60, 40, 30), width=4)
        left = -40
        while left < n:
            wide, high = rng.randint(90, 160) + row * 26, rng.randint(60, 130) + row * 18
            top = base - high
            d.rectangle((left, top, left + wide, n), fill=wall)
            peak = top - wide * rng.uniform(0.42, 0.66)
            d.polygon([(left - 12, top + 6), (left + wide / 2, peak), (left + wide + 12, top + 6)], fill=roof)
            d.polygon([(left + 8, top + 6), (left + wide / 2, peak + 26), (left + wide - 8, top + 6)], fill=tuple(int(c * 0.86) for c in roof))
            sx = left + wide * rng.uniform(0.62, 0.78)
            d.rectangle((sx, peak + 16, sx + 17, top), fill=wall)
            d.rectangle((sx - 3, peak + 10, sx + 20, peak + 20), fill=roof)
            for i in range(int(wide // 44)):
                for j in range(2):
                    if rng.random() < 0.62:
                        px, py = left + 16 + i * 42, top + 18 + j * 46
                        d.rectangle((px, py, px + 18, py + 26), fill=(255, 204, 112))
                        d.line((px + 9, py, px + 9, py + 26), fill=wall, width=3)
                        d.line((px, py + 13, px + 18, py + 13), fill=wall, width=3)
            left += wide + rng.randint(-14, 20)
    glow = im.filter(ImageFilter.GaussianBlur(9))
    return Image.blend(im, ImageChops.screen(im, glow), 0.30)


def ship():
    """A toy boat in a bath, as the painter saw it: a storm."""
    n = 512
    im = Image.new('RGB', (n, n), (188, 164, 118))
    d = ImageDraw.Draw(im)
    for i in range(9):
        d.arc((-90 - i * 14, -140 - i * 10, 420 + i * 30, 330 + i * 16), 10, 130, fill=(204, 180, 132), width=8)
    for k, (base, colour) in enumerate(((320, (72, 108, 112)), (370, (52, 86, 96)), (420, (36, 64, 78)))):
        if k == 1:
            d.polygon([(150, 350), (372, 340), (338, 410), (190, 414)], fill=(118, 48, 34))
            d.line((150, 350, 372, 340), fill=(214, 184, 126), width=8)
            d.line((258, 346, 252, 90), fill=(84, 54, 34), width=9)
            d.polygon([(262, 110), (262, 318), (366, 300)], fill=(228, 214, 180))
            d.polygon([(246, 132), (246, 316), (170, 306)], fill=(210, 192, 152))
            d.polygon([(252, 90), (252, 116), (210, 100)], fill=(150, 40, 34))
        wave = [(x, base + 18 * math.sin(x / 34 + k * 2) + 8 * math.sin(x / 13 + k)) for x in range(-10, n + 20, 8)]
        d.polygon(wave + [(n + 10, n + 10), (-10, n + 10)], fill=colour)
        d.line(wave, fill=(206, 214, 200), width=5)
    return worn(im, 21, 0.24, 90)


def ancestor():
    """The Mouse King's father, painted by a mouse: how else would he hang so low."""
    n = 512
    im = Image.new('RGB', (n, n), (52, 40, 32))
    d = ImageDraw.Draw(im)
    d.ellipse((70, 40, 442, 460), fill=(74, 58, 42))
    d.polygon([(96, 512), (140, 372), (256, 330), (372, 372), (416, 512)], fill=(118, 26, 34))
    d.polygon([(150, 380), (256, 344), (362, 380), (330, 430), (256, 402), (182, 430)], fill=(226, 218, 200))
    for x, y in ((176, 402), (216, 388), (256, 384), (296, 388), (336, 402)):
        d.ellipse((x - 5, y - 8, x + 5, y + 8), fill=(30, 24, 24))
    for s in (-1, 1):
        d.ellipse((256 + s * 92 - 50, 130 - 50, 256 + s * 92 + 50, 130 + 50), fill=(112, 100, 92))
        d.ellipse((256 + s * 92 - 32, 134 - 32, 256 + s * 92 + 32, 134 + 32), fill=(176, 122, 110))
    d.ellipse((168, 140, 344, 330), fill=(126, 112, 102))
    d.polygon([(196, 250), (316, 250), (274, 356), (238, 356)], fill=(142, 128, 116))
    d.ellipse((238, 338, 274, 364), fill=(170, 82, 78))
    for s in (-1, 1):
        d.ellipse((256 + s * 40 - 13, 212, 256 + s * 40 + 13, 240), fill=(16, 12, 12))
        d.ellipse((256 + s * 40 - 6, 216, 256 + s * 40 + 1, 223), fill=(240, 236, 224))
        d.line((256 + s * 58, 196, 256 + s * 24, 206), fill=(60, 48, 44), width=9)
        for i in (-1, 0, 1):
            d.line((256 + s * 22, 340 + 5 * i, 256 + s * 116, 330 + 20 * i), fill=(214, 204, 186), width=3)
    d.polygon([(186, 150), (176, 74), (216, 112), (256, 58), (296, 112), (336, 74), (326, 150)], fill=(206, 158, 62))
    for x, y in ((176, 74), (256, 58), (336, 74)):
        d.ellipse((x - 9, y - 9, x + 9, y + 9), fill=(236, 204, 116))
    return worn(im, 33, 0.30, 90)


def grain():
    """The boards' wood: 4 blocks along by 2 across, twice repeated by the shader in ways of its own."""
    H, W = 512, 1024
    lines = noise(H, W, 220, 8, 41, stretch=26, power=0.35)
    broad = noise(H, W, 16, 1, 42, stretch=7, power=1.0)
    y = np.arange(H)[:, None] / H
    rings = 0.5 + 0.5 * np.sin(2 * math.pi * (y * 9 + 1.6 * broad))
    pores = noise(H, W, 256, 90, 43, stretch=20, power=0.0) ** 5
    tone = np.clip(0.50 * lines + 0.34 * rings + 0.16 * broad, 0, 1)
    dark, light = np.array((104, 60, 30.0)), np.array((176, 116, 66.0))
    rgb = dark + (light - dark) * tone[:, :, None]
    rgb *= (1 - 0.40 * pores)[:, :, None]
    high = np.clip(0.75 * tone + 0.25 - 0.6 * pores, 0, 1)
    return Image.fromarray(np.dstack([np.clip(rgb, 0, 255), high * 255]).astype(np.uint8), 'RGBA')


def chalk():
    """26 by 15.4 blocks of floor, x to the right and the wall at the top."""
    s = 2
    W, H = 1664, 986
    im = Image.new('L', (W * s, H * s), 0)
    d = ImageDraw.Draw(im)
    rng = random.Random(9)
    K = 64 * s
    at = lambda x, z: ((x + 13) * K, (z + 7.7) * K)

    def line(points, wide=0.042, closed=False):
        """A wobbly one."""
        q = [at(*p) for p in points] + ([at(*points[0])] if closed else [])
        for a, b in zip(q, q[1:]):
            steps = max(2, int(math.dist(a, b) / 14))
            last = a
            for i in range(1, steps + 1):
                t = i / steps
                p = (a[0] + (b[0] - a[0]) * t + rng.uniform(-3, 3), a[1] + (b[1] - a[1]) * t + rng.uniform(-3, 3))
                d.line((*last, *p), fill=230, width=int(wide * K))
                last = p

    def loop(x, z, r, r2=None, a0=0, a1=360, wide=0.042):
        r2 = r2 or r
        line([(x + r * math.cos(math.radians(a0 + (a1 - a0) * i / 30)), z + r2 * math.sin(math.radians(a0 + (a1 - a0) * i / 30))) for i in range(31)], wide)
    # hopscotch in front, to the left
    for i, (x, z) in enumerate(((-6.6, 5.2), (-5.7, 5.2), (-4.8, 4.75), (-4.8, 5.65), (-3.9, 5.2), (-3.0, 4.75), (-3.0, 5.65))):
        line([(x - .43, z - .43), (x + .43, z - .43), (x + .43, z + .43), (x - .43, z + .43)], closed=True)
        # numbers of straight strokes
        strokes = {1: [[(0, -.2), (0, .2)]], 2: [[(-.12, -.2), (.12, -.2), (.12, 0), (-.12, 0), (-.12, .2), (.12, .2)]], 3: [[(-.12, -.2), (.12, -.2), (.12, .2), (-.12, .2)], [(-.08, 0), (.12, 0)]],
                   4: [[(-.12, -.2), (-.12, 0), (.12, 0)], [(.12, -.2), (.12, .2)]], 5: [[(.12, -.2), (-.12, -.2), (-.12, 0), (.12, 0), (.12, .2), (-.12, .2)]], 6: [[(.12, -.2), (-.12, -.2), (-.12, .2), (.12, .2), (.12, 0), (-.12, 0)]],
                   7: [[(-.12, -.2), (.12, -.2), (-.02, .2)]]}[i + 1]
        for stroke in strokes:
            line([(x + a, z + b) for a, b in stroke], 0.036)
    # a sun, a cat's face, a house, a heart
    loop(5.4, 4.9, 0.42)
    for i in range(10):
        a = 2 * math.pi * i / 10
        line([(5.4 + .56 * math.cos(a), 4.9 + .56 * math.sin(a)), (5.4 + .86 * math.cos(a), 4.9 + .86 * math.sin(a))])
    loop(5.26, 4.82, .03), loop(5.54, 4.82, .03), loop(5.4, 4.92, .2, .16, 20, 160)
    loop(-5.6, -4.7, 0.62, 0.50)
    line([(-6.08, -5.02), (-6.12, -5.62), (-5.76, -5.20)]), line([(-5.12, -5.02), (-5.08, -5.62), (-5.44, -5.20)])
    for s_ in (-1, 1):
        loop(-5.6 + s_ * .2, -4.78, .045)
        for k in (-.08, .02, .12):
            line([(-5.6 + s_ * .28, -4.56 + k * .5), (-5.6 + s_ * .86, -4.58 + k)], 0.026)
    line([(-5.66, -4.62), (-5.54, -4.62), (-5.6, -4.55)], closed=True)
    line([(3.1, -4.6), (4.5, -4.6), (4.5, -5.5), (3.1, -5.5)], closed=True), line([(2.95, -5.5), (3.8, -6.1), (4.65, -5.5)])
    line([(3.62, -4.6), (3.62, -5.05), (3.95, -5.05), (3.95, -4.6)])
    heart = [(16 * math.sin(t) ** 3 * .026, -(13 * math.cos(t) - 5 * math.cos(2 * t) - 2 * math.cos(3 * t) - math.cos(4 * t)) * .026) for t in [2 * math.pi * i / 40 for i in range(41)]]
    line([(-0.2 + a, 5.35 + b) for a, b in heart])
    # noughts and crosses
    for k in (-.3, .3):
        line([(1.9 + k, 4.5), (1.9 + k, 6.0)], 0.036), line([(1.15, 5.25 + k), (2.65, 5.25 + k)], 0.036)
    for a, b in ((-1, -1), (0, 0), (1, 1), (1, -1)):
        x, z = 1.9 + a * .6, 5.25 + b * .6
        line([(x - .16, z - .16), (x + .16, z + .16)], .036), line([(x - .16, z + .16), (x + .16, z - .16)], .036)
    for a, b in ((-1, 0), (0, 1), (0, -1)):
        loop(1.9 + a * .6, 5.25 + b * .6, .17, wide=.036)
    im = im.resize((W, H), Image.LANCZOS)
    a = np.asarray(im).astype(float)
    dust = noise(H, W, 480, 90, 5, power=0.0)
    a *= np.clip(1.7 * dust - 0.10, 0, 1)
    haze = np.asarray(im.filter(ImageFilter.GaussianBlur(5))).astype(float)
    return Image.fromarray(np.clip(a + 0.16 * haze, 0, 255).astype(np.uint8))


if __name__ == '__main__':
    models, assets = sys.argv[1:3]
    os.makedirs(models, exist_ok=True)
    os.makedirs(f'{assets}/textures/thing', exist_ok=True)
    for make in (rug, wallpaper, night, ship, ancestor):
        make().save(f'{models}/{make.__name__}.png')
    for make in (grain, chalk):
        make().save(f'{assets}/textures/thing/{make.__name__}.png')
