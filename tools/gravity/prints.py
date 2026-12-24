"""python prints.py <fonts> <folder>: what is printed on paper and stencilled on wood.

label.png in colour, its paper worn away at the edges; the stencils as how much ink there is.
"""
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont
from scipy.ndimage import gaussian_filter

FONTS, OUT = sys.argv[1:3]
MORE = 2
STENCIL, HAN = 'SairaStencilOne-Regular.ttf', 'ZCOOLQingKeHuangYou-Regular.ttf'


class Print:
    def __init__(self, w, h):
        self.w, self.h = w, h
        self.image = Image.new('L', (w * MORE, h * MORE), 0)
        self.pen = ImageDraw.Draw(self.image)

    def shape(self, points, ink=255):
        self.pen.polygon([(x * MORE, y * MORE) for x, y in points], fill=ink)

    def box(self, x0, y0, x1, y1, ink=255):
        self.shape([(x0, y0), (x1, y0), (x1, y1), (x0, y1)], ink)

    def frame(self, x0, y0, x1, y1, wide):
        self.box(x0, y0, x1, y1)
        self.box(x0 + wide, y0 + wide, x1 - wide, y1 - wide, 0)

    def words(self, text, x, y, high, font=STENCIL, wide=None, ink=255):
        """Its middle at x, y; `high` is the height of its letters, `wide` the most it may take."""
        size = 100 * MORE
        own = ImageFont.truetype(f'{FONTS}/{font}', size)
        l, t, r, b = own.getbbox(text)
        k = high * MORE / (b - t)
        if wide:
            k = min(k, wide * MORE / (r - l))
        own = ImageFont.truetype(f'{FONTS}/{font}', max(8, int(size * k)))
        l, t, r, b = own.getbbox(text)
        self.pen.text((x * MORE - (l + r) / 2, y * MORE - (t + b) / 2), text, font=own, fill=ink)

    def bridges(self, places, wide):
        """Where a stencil's plate holds together: (x0, y0, x1, y1) lines without ink."""
        for x0, y0, x1, y1 in places:
            self.pen.line([(x0 * MORE, y0 * MORE), (x1 * MORE, y1 * MORE)], fill=0, width=int(wide * MORE))

    def arrow(self, x, y, wide, high):
        """Up from y, a bridge across its neck."""
        head = high * 0.46
        self.shape([(x, y - high), (x + wide / 2, y - high + head), (x + wide * 0.20, y - high + head), (x + wide * 0.20, y), (x - wide * 0.20, y), (x - wide * 0.20, y - high + head),
                    (x - wide / 2, y - high + head)])

    def glass(self, x, y, high):
        """A stemmed glass, cracked."""
        r, c = 0.26 * high, []
        for i in range(21):
            a = math.pi * i / 20
            c.append((x + r * math.cos(a) * (1.0 - 0.12 * math.sin(a)), y - 0.62 * high + 0.40 * high * math.sin(a)))
        self.shape([(x + r * 0.92, y - high), *c, (x - r * 0.92, y - high)])
        self.box(x - 0.028 * high, y - 0.24 * high, x + 0.028 * high, y - 0.05 * high)
        self.shape([(x - 0.22 * high, y), (x - 0.20 * high, y - 0.035 * high), (x - 0.03 * high, y - 0.07 * high), (x + 0.03 * high, y - 0.07 * high), (x + 0.20 * high, y - 0.035 * high), (x + 0.22 * high, y)])
        crack = [(x + 0.05 * high, y - 1.02 * high), (x - 0.03 * high, y - 0.84 * high), (x + 0.07 * high, y - 0.74 * high), (x - 0.02 * high, y - 0.58 * high), (x + 0.05 * high, y - 0.46 * high)]
        self.pen.line([(a * MORE, b * MORE) for a, b in crack], fill=0, width=int(0.030 * high * MORE), joint='curve')

    def umbrella(self, x, y, high):
        r = 0.46 * high
        top = [(x + r * math.cos(a), y - 0.50 * high - r * 0.95 * math.sin(a)) for a in (math.pi * i / 24 for i in range(25))]
        for k in range(4):
            c = x - r + r * (2 * k + 1) / 4
            top += [(c + r / 4 * math.cos(math.pi - math.pi * i / 8), y - 0.50 * high - 0.07 * high * math.sin(math.pi * i / 8)) for i in range(9)]
        self.shape(top)
        self.box(x - 0.022 * high, y - 0.52 * high, x + 0.022 * high, y - 0.08 * high)
        self.pen.arc([(x - 0.022 * high) * MORE, (y - 0.17 * high) * MORE, (x + 0.15 * high) * MORE, y * MORE], 0, 180, fill=255, width=int(0.044 * high * MORE))
        for i in range(3):
            self.pen.line([((x - 0.30 * high + 0.30 * high * i) * MORE, (y - 1.18 * high) * MORE), ((x - 0.34 * high + 0.30 * high * i) * MORE, (y - 1.03 * high) * MORE)], fill=255, width=int(0.03 * high * MORE))

    def ink(self, seed, worn=0.35, spray=1.2):
        """As it came out: thin in places, soft at its edges."""
        a = np.asarray(self.image, np.float32).reshape(self.h, MORE, self.w, MORE).mean((1, 3)) / 255
        rng = np.random.default_rng(seed)
        rough = lambda s: (lambda x: x / x.std())(gaussian_filter(rng.standard_normal(a.shape), s))
        a = gaussian_filter(a, spray * 0.6)
        thin = np.clip(0.95 - worn * np.clip(rough(9) * 0.6 + rough(2.0) * 0.55 - 0.35, 0, 2), 0, 1)
        return np.clip(a * thin, 0, 1)

    def keep(self, name, seed, **more):
        a = self.ink(seed, **more)
        Image.fromarray((a * 255 + 0.5).astype(np.uint8)).save(f'{OUT}/{name}.png')
        print('printed', name, a.shape)


def this_side_up():
    p = Print(512, 512)
    p.arrow(150, 330, 150, 290)
    p.arrow(362, 330, 150, 290)
    p.box(50, 352, 462, 374)
    p.bridges([(150, 356, 150, 372)], 0)
    p.words('THIS SIDE UP', 256, 412, 48, wide=412)
    p.words('此面向上', 256, 472, 50, HAN, wide=300)
    p.keep('stencil_up', 1)


def fragile():
    p = Print(512, 512)
    p.glass(140, 318, 270)
    p.umbrella(366, 318, 230)
    p.box(50, 346, 462, 354)
    p.words('FRAGILE', 256, 402, 62, wide=412)
    p.words('小心易碎', 256, 470, 50, HAN, wide=300)
    p.keep('stencil_fragile', 2)


def number():
    p = Print(512, 256)
    p.frame(20, 20, 492, 236, 10)
    p.words('No. 1368', 256, 82, 60, wide=420)
    p.words('KILN 7   /   30 KG', 256, 146, 30, wide=420)
    p.words('景德镇 窑货', 256, 198, 34, HAN, wide=300)
    p.keep('stencil_number', 3)


def firework():
    """A barrel's belt: dragons are for others, this one warns."""
    p = Print(1024, 256)
    for i in range(4):
        x = 128 + 256 * i
        for k in range(16):
            a = 2 * math.pi * k / 16
            r0, r1 = 44, 100 if k % 2 else 78
            p.shape([(x + r0 * math.cos(a - 0.07), 128 + r0 * math.sin(a - 0.07)), (x + r1 * math.cos(a), 128 + r1 * math.sin(a)), (x + r0 * math.cos(a + 0.07), 128 + r0 * math.sin(a + 0.07))])
        p.pen.ellipse([(x - 38) * MORE, 90 * MORE, (x + 38) * MORE, 166 * MORE], fill=255)
        p.words('爆' if i % 2 else '福', x, 128, 50, HAN, ink=0)
    p.keep('stencil_firework', 4, worn=0.25)


def label():
    """The sticker, 768 by 512."""
    p = Print(768, 512)
    p.frame(26, 26, 742, 486, 9)
    p.arrow(150, 330, 160, 270)
    p.arrow(618, 330, 160, 270)
    p.words('此面', 384, 120, 128, HAN, wide=260)
    p.words('向上', 384, 262, 128, HAN, wide=260)
    p.box(48, 354, 720, 364)
    p.words('THIS SIDE UP', 384, 424, 82, wide=660)
    ink = p.ink(5, worn=0.22)[..., None]
    rng = np.random.default_rng(9)
    smooth = lambda s: (lambda x: x / x.std())(gaussian_filter(rng.standard_normal((512, 768)), s))
    paper = np.array([0.93, 0.87, 0.74]) * (1 + 0.025 * smooth(2)[..., None] + 0.05 * smooth(40)[..., None])
    stain = np.clip(smooth(60) - 0.9, 0, 1)[..., None]
    paper = paper * (1 - stain * np.array([0.10, 0.22, 0.40]))
    c = paper * (1 - ink) + np.array([0.70, 0.075, 0.045]) * ink * paper / 0.9
    y, x = np.mgrid[0:512, 0:768]
    edge = np.minimum(np.minimum(x, 767 - x), np.minimum(y, 511 - y))
    c = c * (1 - 0.25 * np.clip(1 - edge / 26, 0, 1)[..., None])
    Image.fromarray((np.clip(c, 0, 1) * 255 + 0.5).astype(np.uint8)).save(f'{OUT}/label.png')
    print('printed label')


os.makedirs(OUT, exist_ok=True)
for one in (this_side_up, fragile, number, firework, label):
    one()
