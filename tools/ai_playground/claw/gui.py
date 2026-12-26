"""python gui.py <assets folder> [name...]: the pictures of the interface, four dots to a unit: neon on the dark, with bulbs about it.

The toys' own are photographs, made by portraits.py.
"""
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw
from scipy.ndimage import gaussian_filter

OUT = sys.argv[1] + '/textures/gui'
TAU = 2 * math.pi
FINE, MORE = 4, 3
PINK, CYAN, YELLOW, VIOLET = (1.0, 0.22, 0.58), (0.20, 0.86, 1.0), (1.0, 0.76, 0.22), (0.60, 0.36, 1.0)
NIGHT, DEEP = (0.115, 0.050, 0.200), (0.050, 0.024, 0.098)


class Page:
    """A picture in units: first what lies on it, premultiplied, then what shines."""

    def __init__(self, w, h):
        self.w, self.h = w, h
        self.rgb = np.zeros((h * FINE, w * FINE, 3))
        self.a = np.zeros((h * FINE, w * FINE))

    def mask(self, draw):
        image = Image.new('L', (self.w * FINE * MORE, self.h * FINE * MORE), 0)
        k = FINE * MORE
        draw(ImageDraw.Draw(image), k)
        a = np.asarray(image, float) / 255
        return a.reshape(self.h * FINE, MORE, self.w * FINE, MORE).mean((1, 3))

    def box(self, x0, y0, x1, y1, r):
        return self.mask(lambda d, k: d.rounded_rectangle((x0 * k, y0 * k, x1 * k - 1, y1 * k - 1), r * k, fill=255))

    def disc(self, x, y, r):
        return self.mask(lambda d, k: d.ellipse(((x - r) * k, (y - r) * k, (x + r) * k, (y + r) * k), fill=255))

    def shape(self, points):
        return self.mask(lambda d, k: d.polygon([(x * k, y * k) for x, y in points], fill=255))

    def lay(self, mask, colour, alpha=1.0):
        colour = np.asarray(colour, float)
        a = mask * alpha
        self.rgb = self.rgb * (1 - a[..., None]) + (colour if colour.ndim == 3 else colour[None, None]) * a[..., None]
        self.a = self.a * (1 - a) + a

    def fade(self, top, bottom):
        t = np.linspace(0, 1, self.h * FINE)[:, None, None]
        return (np.array(top) * (1 - t) + np.array(bottom) * t) * np.ones((1, self.w * FINE, 1))

    def shade(self, mask, wide, alpha, dy=0.0):
        """A shadow under a shape."""
        a = np.roll(gaussian_filter(mask, wide * FINE), int(dy * FINE), 0)
        self.lay(a, (0.01, 0.0, 0.03), alpha)

    def shine(self, light, colour, strength=1.0):
        """Light over it: where there is nothing under it, it is a glow of its own."""
        a = np.clip(light * strength, 0, 1)
        colour = np.array(colour)
        self.rgb = np.clip(self.rgb * (1 - a[..., None]) + colour * a[..., None], 0, 1)
        self.a = np.clip(self.a + a * (1 - self.a), 0, 1)

    def tube(self, line, colour, glow=1.0, core=0.75):
        """A line as a tube of gas: its glow, its colour, and white where it is hottest."""
        for wide, much in ((4.2, 1.5), (1.7, 1.1), (0.7, 0.8)):
            self.shine(gaussian_filter(line, wide * FINE), colour, much * glow)
        self.shine(line, colour, 1.0)
        thin = np.clip(gaussian_filter(line, 0.12 * FINE) * 2 - 1.05, 0, 1)
        self.shine(thin, (1, 1, 1), core)

    def edge(self, x0, y0, x1, y1, r, wide):
        return np.clip(self.box(x0, y0, x1, y1, r) - self.box(x0 + wide, y0 + wide, x1 - wide, y1 - wide, max(r - wide, 0.1)), 0, 1)

    def bulb(self, x, y, r=1.5, on=True):
        self.shade(self.disc(x, y, r), 0.6, 0.6, 0.3)
        self.lay(self.disc(x, y, r), (1.0, 0.83, 0.50) if on else (0.40, 0.29, 0.30))
        if on:
            self.shine(gaussian_filter(self.disc(x, y, r), 1.6 * FINE), (1.0, 0.70, 0.30), 1.1)
            self.shine(self.disc(x - r * 0.2, y - r * 0.2, r * 0.55), (1, 1, 0.92), 0.95)

    def keep(self, name):
        a = np.maximum(self.a, 1e-5)[..., None]
        rgb = np.where(self.a[..., None] > 1e-4, self.rgb / a, self.rgb[..., :])
        rgb = np.clip(rgb, 0, 1)
        # what is not there has the colour of what is next to it, or its edge gets a dark rim
        soft_a = gaussian_filter(self.a, 3)
        near = np.stack([gaussian_filter(rgb[..., i] * self.a, 3) for i in range(3)], 2) / np.maximum(soft_a, 1e-5)[..., None]
        rgb = np.where(self.a[..., None] > 0.004, rgb, np.clip(near, 0, 1))
        os.makedirs(OUT, exist_ok=True)
        Image.fromarray((np.dstack([rgb, self.a]) * 255 + 0.5).astype(np.uint8), 'RGBA').save(f'{OUT}/{name}.png', optimize=True)


def star(cx, cy, r, inner=0.48, n=5, turn=0.0):
    return [(cx + (r if i % 2 == 0 else r * inner) * math.sin(math.pi * i / n + turn), cy - (r if i % 2 == 0 else r * inner) * math.cos(math.pi * i / n + turn)) for i in range(2 * n)]


def dusk(p, x0, y0, x1, y1, r, alpha=0.93):
    """The dark all of them lie on, with a breath of violet from above and few stars."""
    body = p.box(x0, y0, x1, y1, r)
    p.shade(body, 2.2, 0.55, 0.9)
    p.lay(body, p.fade(NIGHT, DEEP), alpha)
    rng = np.random.default_rng(p.w)
    dots = np.zeros_like(p.a)
    for _ in range(int((x1 - x0) * (y1 - y0) / 90)):
        x, y = rng.uniform(x0 + 3, x1 - 3), rng.uniform(y0 + 3, y1 - 3)
        dots = np.maximum(dots, p.shape(star(x, y, rng.uniform(0.5, 1.3), 0.30, 4)) * rng.uniform(0.10, 0.34))
    p.shine(dots * body, (0.72, 0.62, 1.0), 1.0)
    return body


def purse():
    p = Page(244, 42)
    dusk(p, 6, 6, 238, 36, 15)
    p.tube(p.edge(6, 6, 238, 36, 15, 0.95), PINK, 0.42)
    p.lay(p.edge(8.4, 8.4, 235.6, 33.6, 12.6, 0.45), CYAN, 0.32)
    # where the coins are told, and eight places
    p.lay(p.mask(lambda d, k: d.line((68 * k, 12 * k, 68 * k, 30 * k), fill=255, width=int(0.6 * k))), CYAN, 0.35)
    for i in range(8):
        x = 84.5 + 19.5 * i
        p.lay(p.disc(x, 21, 8.8), (0.030, 0.012, 0.062), 0.9)
        p.lay(np.clip(p.disc(x, 21, 8.8) - p.disc(x, 21, 8.3), 0, 1), VIOLET, 0.55)
    p.keep('purse')


def had():
    p = Page(20, 20)
    disc = p.disc(10, 10, 8.8)
    y, x = np.mgrid[0:80, 0:80] / 4.0 - 10 + 0.125
    rays = 0.5 + 0.5 * np.sign(np.sin(np.arctan2(y, x) * 8 + 0.3))
    ground = np.array((0.95, 0.16, 0.47)) * (0.72 + 0.28 * rays)[..., None]
    p.lay(disc, ground)
    p.tube(np.clip(p.disc(10, 10, 8.9) - p.disc(10, 10, 8.2), 0, 1), (1.0, 0.70, 0.30), 0.12, 0.5)
    p.keep('had')


def says():
    """A band that begins and ends in nothing, between two lines of light."""
    p = Page(340, 34)
    x = np.linspace(-1, 1, p.w * FINE)[None, :]
    fades = np.clip((1 - np.abs(x)) / 0.34, 0, 1) ** 1.3
    band = p.box(0, 7, 340, 27, 0.1)
    p.lay(gaussian_filter(band, 1.2) * fades, p.fade(NIGHT, DEEP), 0.92)
    for y, colour in ((7, PINK), (26.4, CYAN)):
        p.tube(p.box(0, y, 340, y + 0.8, 0.1) * fades ** 1.5, colour, 0.35)
    p.keep('says')


def under():
    """What tells the keys lies on this."""
    p = Page(400, 26)
    x = np.linspace(-1, 1, p.w * FINE)[None, :]
    fades = np.clip((1 - np.abs(x)) / 0.30, 0, 1) ** 1.2
    p.lay(gaussian_filter(p.box(0, 3, 400, 23, 0.1), 2.0) * fades, p.fade(NIGHT, DEEP), 0.86)
    p.tube(p.box(0, 22.6, 400, 23.2, 0.1) * fades ** 2, VIOLET, 0.25, 0.4)
    p.keep('under')


def card(name, lit):
    p = Page(236, 190)
    dusk(p, 12, 24, 224, 180, 16, 0.96)
    p.tube(p.edge(12, 24, 224, 180, 16, 1.2), PINK if lit else VIOLET, 0.55 if lit else 0.35)
    p.lay(p.edge(17, 29, 219, 175, 12, 0.5), CYAN, 0.35)
    # the head of it, like the brow of the prize shelf
    n = 40
    top = [(28 + 180 * i / n, 20 - 12 * math.sin(math.pi * i / n) ** 0.8) for i in range(n + 1)]
    head = p.shape(top + [(208, 54), (28, 54)])
    p.shade(head, 1.6, 0.7, 1.2)
    p.lay(head, p.fade((0.98, 0.33, 0.22), (0.20, 0.0, 0.05)) if lit else p.fade((0.42, 0.30, 0.56), (0.05, 0.02, 0.12)))
    inner = p.shape([(33.5 + 169 * i / n, 25.5 - 11.4 * math.sin(math.pi * i / n) ** 0.8) for i in range(n + 1)] + [(202.5, 49), (33.5, 49)])
    p.lay(inner, p.fade((0.62, 0.06, 0.20), (0.36, 0.0, 0.14)) if lit else p.fade((0.20, 0.12, 0.30), (0.12, 0.06, 0.20)))
    for i in range(21):
        t = i / 20
        p.bulb(30.8 + 174.4 * t, 22.8 - 11.8 * math.sin(math.pi * t) ** 0.8, 1.45, lit or i % 4 == 0)
        p.bulb(30.8 + 174.4 * t, 51.5, 1.45, lit or i % 5 == 2)
    # what the numbers lie on
    for i in range(3):
        y = 66 + 23 * i
        p.lay(p.box(30, y, 206, y + 19, 5), (0.030, 0.012, 0.062), 0.75)
        p.lay(p.edge(30, y, 206, y + 19, 5, 0.45), VIOLET, 0.40)
    p.keep(name)


def button(name, top, foot, down=0.0, glow=0.0):
    p = Page(116, 40)
    base = p.box(9, 13, 107, 33, 8)
    p.shade(base, 1.6, 0.8, 0.8)
    p.lay(base, p.fade((0.42, 0.20, 0.03), (0.24, 0.09, 0.02)))
    y = 9 + down
    face = p.box(9, y, 107, y + 19.5, 8)
    p.lay(face, p.fade(top, foot))
    p.lay(np.clip(p.box(11.5, y + 1.4, 104.5, y + 9, 6) - p.box(11.5, y + 4.4, 104.5, y + 14, 6), 0, 1), (1, 1, 0.92), 0.55)
    p.lay(p.edge(9, y, 107, y + 19.5, 8, 0.6), (1.0, 0.93, 0.62), 0.6)
    if glow:
        p.shine(np.clip(gaussian_filter(face, 3.2 * FINE) - face, 0, 1), YELLOW, glow)
    p.keep(name)


def beat():
    """A star in a ring: when the other ring has closed on it, one claps."""
    p = Page(96, 96)
    p.lay(gaussian_filter(p.disc(48, 48, 36), 3 * FINE), DEEP, 0.72)
    p.lay(p.disc(48, 48, 16), p.fade((0.80, 0.10, 0.40), (0.42, 0.02, 0.24)), 0.95)
    p.tube(np.clip(p.disc(48, 48, 17.4) - p.disc(48, 48, 15.9), 0, 1), YELLOW, 0.6)
    p.shade(p.shape(star(48, 48.6, 11)), 0.8, 0.5, 0.5)
    p.lay(p.shape(star(48, 48.4, 10.6)), (1.0, 0.90, 0.55))
    p.keep('beat')


def bar(name, colour, w):
    p = Page(w, 16)
    p.shade(p.box(4, 4, w - 4, 12, 4), 1.2, 0.7, 0.5)
    p.lay(p.box(4, 4, w - 4, 12, 4), DEEP, 0.94)
    p.tube(p.edge(4, 4, w - 4, 12, 4, 0.6), colour, 0.24, 0.5)
    p.keep(name)


def coin():
    p = Page(32, 32)
    p.shade(p.disc(16, 16.5, 13), 1.0, 0.7, 0.7)
    p.lay(p.disc(16, 16, 13.4), p.fade((0.98, 0.72, 0.18), (0.62, 0.30, 0.03)))
    p.lay(p.disc(16, 16, 12.2), p.fade((1.0, 0.93, 0.55), (0.98, 0.66, 0.16)))
    p.lay(np.clip(p.disc(16, 16, 10.4) - p.disc(16, 16, 9.7), 0, 1), (0.72, 0.38, 0.05), 0.8)
    # a claw's three fingers about a star
    mark = p.shape(star(16, 18.6, 3.9))
    for turn in (-1, 1):
        points = [(16 + turn * x, y) for x, y in ((1.2, 8.8), (4.6, 10.2), (7.0, 14.0), (6.6, 18.4), (4.2, 21.6), (3.5, 20.7), (5.0, 17.8), (5.2, 14.4), (3.8, 11.8), (1.2, 11.0))]
        mark = np.maximum(mark, p.shape(points))
    mark = np.maximum(mark, p.box(15, 6.4, 17, 11, 0.4))
    p.lay(np.roll(mark, 2, 0), (1.0, 0.96, 0.72), 0.8)
    p.lay(mark, (0.66, 0.31, 0.03))
    p.lay(np.clip(p.disc(16, 16, 12.0) - p.disc(17.6, 17.8, 12.0), 0, 1), (1, 1, 0.94), 0.85)
    p.keep('coin')


def led():
    """Before the words on the machine's brow: what is between its small lamps, four dots to each."""
    w, h = 172, 24
    y, x = np.mgrid[0:h * 4, 0:w * 4]
    far = np.hypot((x % 4) - 1.5, (y % 4) - 1.5)
    a = np.clip((far - 1.15) / 0.8, 0, 1) * 0.86
    rgb = np.zeros((h * 4, w * 4, 3)) + np.array((0.030, 0.020, 0.045))
    Image.fromarray((np.dstack([rgb, a]) * 255 + 0.5).astype(np.uint8), 'RGBA').save(f'{OUT}/led.png', optimize=True)


ALL = {
    'purse': purse, 'had': had, 'says': says, 'under': under, 'beat': beat, 'coin': coin, 'led': led,
    'card': lambda: card('card', True), 'card_broke': lambda: card('card_broke', False),
    'button': lambda: button('button', (1.0, 0.86, 0.36), (0.98, 0.56, 0.10)),
    'button_on': lambda: button('button_on', (1.0, 0.95, 0.62), (1.0, 0.70, 0.20), 0.0, 0.8),
    'button_down': lambda: button('button_down', (0.95, 0.72, 0.24), (0.86, 0.46, 0.06), 3.0),
    'bar_time': lambda: bar('bar_time', CYAN, 170), 'bar_tilt': lambda: bar('bar_tilt', (1.0, 0.45, 0.15), 110), 'bar_spirit': lambda: bar('bar_spirit', PINK, 100),
}
if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    for name in sys.argv[2:] or ALL:
        ALL[name]()
        print(name)
