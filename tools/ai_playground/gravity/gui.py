"""python gui.py <assets folder>: the interface's pictures. Lacquer and gold leaf while it goes on, a delivery slip when it is over."""
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter

from fx import MORE, TAU, Picture, arc

LACQUER, GOLD, DARK_GOLD = (13, 20, 48), (236, 190, 96), (150, 104, 36)
CHINA, SHADE, INK = (248, 250, 255), (186, 198, 222), (30, 54, 140)
PAPER, RED = (247, 238, 219), (200, 48, 38)
WHITE, BLACK = (255, 255, 255), (8, 10, 20)

OUT = sys.argv[1] + '/textures/gui'
os.makedirs(OUT, exist_ok=True)


def keep(p, name):
    p.keep().save(f'{OUT}/{name}.png')
    print(name, p.w, p.h)


def notched(x0, y0, x1, y1, r):
    """A box with its corners taken out, as the panels of a screen have them."""
    out = []
    for cx, cy, begins in ((x0, y0, 0.25), (x1, y0, 0.5), (x1, y1, 0.75), (x0, y1, 0.0)):
        # from one side to the next, round the corner's own middle
        out += arc(cx, cy, r, TAU * begins, TAU * (begins - 0.25), 14)
    return out


def ring(p, x, y, r, wide, colour, alpha=255, begins=0.0, ends=1.0):
    points = arc(x, y, r, TAU * (begins - 0.25), TAU * (ends - 0.25), max(8, int(90 * (ends - begins))))
    p.stroke(points, wide, colour, alpha, 1)


def line(p, points, wide, colour, alpha=255):
    p.stroke(points, wide, colour, alpha, 1)


# ---- what words lie on: 9 parts, the corners 14 long

p = Picture(64)
p.fill(notched(1, 1, 63, 63, 9), GOLD, 235)
p.fill(notched(2.2, 2.2, 61.8, 61.8, 9), LACQUER, 255)
p.image.putalpha(p.image.getchannel('A').point(lambda a: a))
a = np.asarray(p.image).copy()
inside = (np.abs(a[..., :3].astype(int) - LACQUER).sum(2) < 30) & (a[..., 3] > 200)
a[inside, 3] = 205
p.image = Image.fromarray(a, 'RGBA')
inner = notched(5, 5, 59, 59, 9)
line(p, inner + inner[:1], 0.8, DARK_GOLD, 170)
keep(p, 'plaque')

# ---- the slip: 9 parts, the corners 24 long

p = Picture(128)
p.fill([(5, 8), (125, 8), (125, 127), (5, 127)], BLACK, 90)
p.fill([(2, 2), (126, 2), (126, 124), (2, 124)], (206, 190, 160))
p.fill([(3, 3), (125, 3), (125, 122), (3, 122)], PAPER)
for inset, wide in ((8, 2.0), (12, 0.8)):
    line(p, [(inset, inset), (128 - inset, inset), (128 - inset, 126 - inset), (inset, 126 - inset), (inset, inset)], wide, RED, 235)
rng = np.random.default_rng(3)
a = np.asarray(p.image, float).copy()
fibre = np.asarray(Image.fromarray((rng.random((128, 128)) * 255).astype(np.uint8)).resize((a.shape[1], a.shape[0]), Image.BICUBIC), float) / 255 - 0.5
a[..., :3] = np.clip(a[..., :3] + fibre[..., None] * 9, 0, 255)
p.image = Image.fromarray(a.astype(np.uint8), 'RGBA')
keep(p, 'slip')

# ---- a key, 9 parts, the corners 8 long

p = Picture(32)
box = lambda x0, y0, x1, y1, r: [q for cx, cy, b in ((x1 - r, y0 + r, 0.75), (x1 - r, y1 - r, 0.0), (x0 + r, y1 - r, 0.25), (x0 + r, y0 + r, 0.5)) for q in arc(cx, cy, r, TAU * b, TAU * (b + 0.25), 10)]
p.fill(box(1, 1, 31, 31, 6), INK)
p.fill(box(2.4, 2.4, 29.6, 29.6, 5), SHADE)
p.fill(box(2.4, 2.4, 29.6, 26.4, 5), CHINA)
keep(p, 'key')

# ---- a tile of the net, and the arrow on it; both dyed in the game

p = Picture(32)
p.fill(box(1, 1, 31, 31, 4), (70, 70, 70))
p.fill(box(3, 3, 29, 29, 3), (225, 225, 225))
p.fill([(5, 5), (27, 5), (5, 27)], WHITE, 120)
keep(p, 'tile')
p = Picture(32)
for grown, colour in ((2.4, BLACK), (0, WHITE)):
    g = grown
    p.fill([(16, 25 + g * 1.4), (6 - g * 1.3, 14 - g * 0.6), (12 - g, 14 - g * 0.6), (12 - g, 4 - g), (20 + g, 4 - g), (20 + g, 14 - g * 0.6), (26 + g * 1.3, 14 - g * 0.6)], colour)
    p.fill([(6 - g, 26.5 - g * 0.4), (26 + g, 26.5 - g * 0.4), (26 + g, 29 + g * 0.6), (6 - g, 29 + g * 0.6)], colour)
keep(p, 'down')

# ---- the crosshair and what comes round it

p = Picture(64)
for i in range(4):
    a = TAU * i / 4
    u, v = math.cos(a), math.sin(a)
    for wide, colour, alpha in ((5.2, BLACK, 120), (2.6, WHITE, 255)):
        line(p, [(32 + 13 * u, 32 + 13 * v), (32 + 20 * u, 32 + 20 * v)], wide, colour, alpha)
p.dot(32, 32, 3.8, BLACK, 120)
p.dot(32, 32, 2.4, WHITE)
keep(p, 'cross')
for name, colour, reach, wide in (('hit', WHITE, 25, 4), ('kill', (255, 208, 92), 29, 5.5)):
    p = Picture(64)
    for i in range(4):
        a = TAU * (i + 0.5) / 4
        u, v = math.cos(a), math.sin(a)
        for more, shade, alpha in ((2.6, BLACK, 140), (0, colour, 255)):
            p.stroke([(32 + 12 * u, 32 + 12 * v), (32 + reach * u, 32 + reach * v)], wide + more, shade, alpha, 0.45)
    keep(p, name)
p = Picture(96)
for i in range(4):
    a = TAU * i / 4
    turn = lambda x, y: (48 + x * math.cos(a) - y * math.sin(a), 48 + x * math.sin(a) + y * math.cos(a))
    for wide, colour, alpha in ((8, BLACK, 110), (4.6, WHITE, 255)):
        line(p, [turn(-38, -20), turn(-38, -32), turn(-32, -38), turn(-20, -38)], wide, colour, alpha)
keep(p, 'aim')
FRAMES, SIDE = 24, 64
strip = Image.new('RGBA', (FRAMES * SIDE, SIDE))
for i in range(FRAMES):
    p = Picture(SIDE)
    ring(p, 32, 32, 28, 5.4, BLACK, 110)
    if i:
        ring(p, 32, 32, 28, 3, WHITE, 255, 0, i / FRAMES)
    strip.paste(p.keep(), (i * SIDE, 0))
strip.save(f'{OUT}/charge.png')

# ---- where a blow came from, above the crosshair; turned in the game

p = Picture(256)
n = 60
outer = [(128 + 112 * math.cos(TAU * (-0.25 + 0.075 * (2 * i / n - 1))), 128 + 112 * math.sin(TAU * (-0.25 + 0.075 * (2 * i / n - 1)))) for i in range(n + 1)]
inner = [(128 + (112 - 17 * math.sin(math.pi * i / n)) * math.cos(TAU * (-0.25 + 0.075 * (2 * i / n - 1))),
          128 + (112 - 17 * math.sin(math.pi * i / n)) * math.sin(TAU * (-0.25 + 0.075 * (2 * i / n - 1)))) for i in range(n + 1)]
p.fill(outer + inner[::-1], (255, 60, 44))
glow = p.image.filter(ImageFilter.GaussianBlur(5 * MORE))
p.image = Image.alpha_composite(glow, p.image)
keep(p, 'from')

# ---- the edges of the picture: red as it hurts, and crazed like old glaze when there is little left

w, h = 480, 270
y, x = np.mgrid[0:h, 0:w]
off = np.minimum(np.minimum(x, w - 1 - x) / w, np.minimum(y, h - 1 - y) / h * 0.8)
soft = np.clip(1 - off / 0.20, 0, 1) ** 1.8
Image.fromarray(np.dstack([np.full((h, w), 214), np.full((h, w), 26), np.full((h, w), 20), soft * 215]).astype(np.uint8), 'RGBA').save(f'{OUT}/hurt.png')

rng = np.random.default_rng(12)
image = Image.new('RGBA', (w * 4, h * 4), (0, 0, 0, 0))
pen = ImageDraw.Draw(image)


def crack(px, py, way, long, wide):
    while long > 0 and wide > 0.5:
        step = rng.uniform(16, 44)
        way += rng.uniform(-0.55, 0.55)
        nx, ny = px + step * math.cos(way), py + step * math.sin(way)
        pen.line([(px + 2, py + 3), (nx + 2, ny + 3)], fill=(255, 255, 255, 90), width=max(1, int(wide)))
        pen.line([(px, py), (nx, ny)], fill=(16, 18, 34, 235), width=max(1, int(round(wide))))
        if rng.random() < 0.42:
            crack(nx, ny, way + rng.choice((-1, 1)) * rng.uniform(0.7, 1.3), long * 0.5, wide * 0.66)
        px, py, long, wide = nx, ny, long - step, wide * 0.93


for i in range(46):
    side = rng.integers(4)
    t = rng.random()
    px, py = ((t * w * 4, 0), (t * w * 4, h * 4), (0, t * h * 4), (w * 4, t * h * 4))[side]
    way = math.atan2(h * 2 - py, w * 2 - px) + rng.uniform(-0.5, 0.5)
    crack(px, py, way, rng.uniform(140, 420), rng.uniform(4, 7.5))
image.resize((w * 2, h * 2), Image.LANCZOS).save(f'{OUT}/crazed.png')

# ---- how whole one still is: a vase, what is in it, and how it goes

def vase(grown=0.0):
    side = [(20, 6), (17, 10), (15, 17), (16, 24), (24, 31), (32, 42), (35, 55), (33, 70), (26, 86), (20, 98), (18, 108), (21, 116)]
    fine = []
    for i in range(len(side) - 1):
        p0, p1, p2, p3 = (np.array(side[min(max(i + k, 0), len(side) - 1)], float) for k in (-1, 0, 1, 2))
        fine += [0.5 * (2 * p1 + (p2 - p0) * t + (2 * p0 - 5 * p1 + 4 * p2 - p3) * t * t + (3 * p1 - p0 - 3 * p2 + p3) * t ** 3) for t in np.linspace(0, 1, 10, endpoint=False)]
    fine.append(np.array(side[-1], float))
    right = [(48 + x + grown, y) for x, y in fine]
    left = [(48 - x - grown, y) for x, y in fine]
    top, bottom = min(y for _, y in right) - grown, max(y for _, y in right) + grown
    return [(left[0][0], top)] + [(right[0][0], top)] + right + [(right[-1][0], bottom), (left[-1][0], bottom)] + left[::-1]


def cut(p, layer, shape):
    """{layer}, only within {shape}."""
    mask = Image.new('L', p.image.size, 0)
    ImageDraw.Draw(mask).polygon([(x * MORE, y * MORE) for x, y in shape], fill=255)
    empty = Image.new('RGBA', p.image.size, (0, 0, 0, 0))
    p.image = Image.alpha_composite(p.image, Image.composite(layer.image, empty, mask))


def painted(p, ink, alpha):
    for y, wide in ((23, 1.6), (30, 1.2), (94, 1.4), (100, 2.6)):
        line(p, [(0, y), (96, y)], wide, ink, alpha)
    for k in range(5):
        a = TAU * k / 5 - TAU / 4
        p.dot(48 + 10 * math.cos(a), 58 + 10 * math.sin(a), 8.4, ink, alpha // 2)
        p.stroke(arc(48 + 10 * math.cos(a), 58 + 10 * math.sin(a), 8.4, a - 1.9, a + 1.9, 20), 2, ink, alpha, 0.6)
    p.dot(48, 58, 4.4, ink, alpha)
    for s in (-1, 1):
        p.stroke([(48 + s * 18, 70), (48 + s * 25, 76), (48 + s * 20, 86)], 2.6, ink, alpha)
        p.stroke([(48 + s * 20, 48), (48 + s * 27, 42), (48 + s * 22, 38)], 2.4, ink, alpha)


p = Picture(96, 124)
p.fill(vase(3), BLACK, 150)
p.fill(vase(1.2), DARK_GOLD)
p.fill(vase(), (58, 66, 96))
under = Picture(96, 124)
painted(under, (96, 108, 150), 200)
cut(p, under, vase())
keep(p, 'vase_empty')
p = Picture(96, 124)
p.fill(vase(), CHINA)
over = Picture(96, 124)
over.fill([(70, 0), (96, 0), (96, 124), (62, 124), (72, 84), (74, 50)], SHADE, 255)
painted(over, INK, 245)
over.stroke([(26, 44), (22, 58), (25, 74)], 5, WHITE, 230)
cut(p, over, vase())
keep(p, 'vase_full')
rng = np.random.default_rng(8)
for number, starts in enumerate((((64, 38, 2.5),), ((64, 38, 2.5), (20, 66, 0.2)), ((64, 38, 2.5), (20, 66, 0.2), (60, 104, -2.0), (44, 10, 1.4)))):
    rng = np.random.default_rng(8)
    p = Picture(96, 124)
    over = Picture(96, 124)
    for px, py, way in starts:
        for branch in range(2):
            points, a = [(px, py)], way + branch * 0.9
            for _ in range(7):
                a += rng.uniform(-0.7, 0.7)
                points.append((points[-1][0] + 7 * math.cos(a), points[-1][1] + 7 * math.sin(a)))
            over.stroke(points, 3.0, BLACK, 240, 0.4)
    cut(p, over, vase())
    keep(p, f'vase_cracks{number + 1}')

# ---- how often the General has fallen

def urn(p, colour, line_colour, grown=0.0):
    g = grown
    p.dot(32, 38, 21 + g, colour)
    p.fill([(20 - g, 52), (44 + g, 52), (41 + g, 60 + g), (23 - g, 60 + g)], colour)
    p.fill([(18 - g, 18 - g), (46 + g, 18 - g), (44 + g, 24), (20 - g, 24)], colour)
    p.fill(arc(32, 18, 13 + g, math.pi, TAU, 20), colour)
    p.dot(32, 5, 3 + g, colour)
    if line_colour:
        line(p, [(18, 24.5), (46, 24.5)], 1.6, line_colour)
        line(p, [(13, 33), (51, 33)], 1.4, line_colour)
        p.stroke(arc(32, 42, 8, 0.6, 7.0, 40, 0.8), 2.6, line_colour)


p = Picture(64)
urn(p, BLACK, None, 2.4)
urn(p, CHINA, INK)
keep(p, 'urn_whole')
p = Picture(64)
urn(p, BLACK, None, 2.4)
urn(p, (92, 96, 116), (62, 68, 92))
for points in ([(40, 14), (34, 24), (42, 32), (33, 41), (39, 50), (31, 60)], [(42, 32), (52, 36)], [(33, 41), (20, 38), (12, 44)]):
    p.stroke(points, 4.2, (255, 206, 96), 255, 0.6)
keep(p, 'urn_broken')

# ---- the stamp that says how it went; its words are written in the game

rng = np.random.default_rng(5)
p = Picture(256, 112)
for inset, wide in ((6, 6), (15, 2)):
    b = box(inset, inset, 256 - inset, 112 - inset, 10)
    line(p, b + b[:1], wide, WHITE)
a = np.asarray(p.image, float).copy()
rough = np.asarray(Image.fromarray((rng.random((56, 128)) * 255).astype(np.uint8)).resize((a.shape[1], a.shape[0]), Image.BICUBIC), float) / 255
a[..., 3] *= np.clip((rough - 0.16) * 7, 0.12, 1)
p.image = Image.fromarray(a.astype(np.uint8), 'RGBA')
keep(p, 'stamp')

# ---- a stroke of the brush behind the great words

w, h = 512, 128
y, x = np.mgrid[0:h, 0:w]
rng = np.random.default_rng(9)
streaks = np.asarray(Image.fromarray((rng.random((64, 6)) * 255).astype(np.uint8)).resize((w, h), Image.BICUBIC), float) / 255
along = x / w
half = h * (0.34 + 0.05 * np.sin(along * 9) + 0.03 * np.sin(along * 23 + 1))
body = np.clip((half - np.abs(y - h / 2 - 5 * np.sin(along * 4))) / 6, 0, 1)
ends = np.clip(along / 0.10, 0, 1) * np.clip((1 - along) / 0.30, 0, 1)
dry = np.clip((ends * 1.5 - (1 - streaks) * (1.15 - ends)) * 3, 0, 1)
Image.fromarray(np.dstack([np.full((h, w), 12), np.full((h, w), 14), np.full((h, w), 34), body * dry * 196]).astype(np.uint8), 'RGBA').save(f'{OUT}/brush.png')
