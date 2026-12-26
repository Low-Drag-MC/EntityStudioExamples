"""python prints.py <out folder> <fonts folder> <figures folder> [name...]: what is printed in the arcade: the machine's panels, the carpet, the
wallpaper, the cabinets, the signs. The fonts are Bungee and Righteous (both OFL); the figures are those of portraits.py."""
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont
from scipy.ndimage import gaussian_filter

TAU = 2 * math.pi
OUT, FONTS, FIGURES = (sys.argv + ['', '', '', ''])[1:4]
FACES = {'bungee': 'ofl_bungee_Bungee-Regular.ttf', 'round': 'ofl_righteous_Righteous-Regular.ttf', 'lines': 'ofl_monoton_Monoton-Regular.ttf'}


def rgb(text):
    return tuple(int(text[i:i + 2], 16) / 255 for i in (0, 2, 4))


MINT, TEAL, CREAM, CORAL, YELLOW = rgb('45cbb8'), rgb('127274'), rgb('fff0d2'), rgb('f9553f'), rgb('ffc136')
NAVY, VIOLET, PINK, CYAN, ORANGE, INK = rgb('16143a'), rgb('3b2a7c'), rgb('ff4b9f'), rgb('39d5f3'), rgb('ff8a2b'), rgb('1a1530')
LIME = rgb('a6e84a')


class Art:
    """A picture of w by h dots, drawn more finely than it is kept, in units of its height."""

    def __init__(self, w, h, ground, more=3, wrap=False):
        self.w, self.h, self.more, self.wrap = w, h, more, wrap
        self.c = np.ones((h * more, w * more, 3), np.float32) * np.asarray(ground, np.float32)
        self.glow = np.zeros((h * more, w * more), np.float32)
        self.k = h * more
        self.y, self.x = np.mgrid[0:h * more, 0:w * more].astype(np.float32) / self.k
        self.wide = w / h

    def lay(self, cover, ink, glow=None):
        cover = np.clip(cover, 0, 1)
        self.c += (np.asarray(ink, np.float32) - self.c) * cover[..., None]
        self.glow += ((glow or 0.0) - self.glow) * cover

    def mask(self, draw):
        """What {draw(pen, at)} paints; at() takes this picture's units to dots. On a picture that goes on, it is painted over its edges too."""
        image = Image.new('L', (self.w * self.more, self.h * self.more))
        pen = ImageDraw.Draw(image)
        for dx in ((-1, 0, 1) if self.wrap else (0,)):
            for dy in ((-1, 0, 1) if self.wrap else (0,)):
                draw(pen, lambda p, dx=dx, dy=dy: ((p[0] + dx * self.wide) * self.k, (p[1] + dy) * self.k))
        return np.asarray(image, np.float32) / 255

    def shape(self, points, ink, glow=None):
        self.lay(self.mask(lambda d, at: d.polygon([at(p) for p in points], fill=255)), ink, glow)

    def line(self, points, wide, ink, glow=None, close=False):
        """Its ends and corners are round."""
        def draw(d, at):
            dots = [at(p) for p in (list(points) + [points[0]] if close else points)]
            d.line(dots, fill=255, width=max(1, round(wide * self.k)))
            r = wide * self.k / 2
            for x, y in dots:
                d.ellipse((x - r, y - r, x + r, y + r), fill=255)
        self.lay(self.mask(draw), ink, glow)

    def disc(self, at, r, ink, glow=None):
        self.lay(np.clip((r - np.hypot(self.x - at[0], self.y - at[1])) * self.k + 0.5, 0, 1), ink, glow)

    def rays(self, at, count, ink, turn=0.0, share=0.5):
        a = np.arctan2(self.y - at[1], self.x - at[0]) / TAU * count + turn
        far = np.hypot(self.x - at[0], self.y - at[1])
        self.lay(np.clip((share / 2 - np.abs(a % 1 - 0.5)) * TAU * far / count * self.k + 0.5, 0, 1), ink)

    def words(self, text, face, size, at, ink, glow=None, anchor='mm', squeeze=None):
        font = ImageFont.truetype(f'{FONTS}/{FACES[face]}', round(size * self.k))
        wide = font.getlength(text) / self.k
        if squeeze and wide > squeeze:
            font = font.font_variant(size=round(size * self.k * squeeze / wide))
        self.lay(self.mask(lambda d, to: d.text(to(at), text, fill=255, font=font, anchor=anchor)), ink, glow)

    def outlined(self, text, face, size, at, ink, edge, wide=0.02, drop=None, squeeze=None):
        font = ImageFont.truetype(f'{FONTS}/{FACES[face]}', round(size * self.k))
        if squeeze and font.getlength(text) / self.k > squeeze:
            font = font.font_variant(size=round(size * self.k * squeeze / (font.getlength(text) / self.k)))
        stroke = round(wide * self.k)
        if drop:
            for i in range(9):
                self.lay(self.mask(lambda d, to: d.text(to((at[0] + drop[0] * i / 8, at[1] + drop[1] * i / 8)), text, fill=255, font=font, anchor='mm', stroke_width=stroke)), edge)
        self.lay(self.mask(lambda d, to: d.text(to(at), text, fill=255, font=font, anchor='mm', stroke_width=stroke)), edge)
        self.lay(self.mask(lambda d, to: d.text(to(at), text, fill=255, font=font, anchor='mm')), ink)

    def paste(self, picture, at, high, turn=0.0, alpha=1.0):
        """A picture with its own alpha, its middle at a place."""
        k = high * self.k / picture.height
        small = picture.resize((max(1, round(picture.width * k)), max(1, round(picture.height * k))), Image.LANCZOS)
        if turn:
            small = small.rotate(turn, Image.BICUBIC, expand=True)
        sheet = Image.new('RGBA', (self.w * self.more, self.h * self.more))
        sheet.paste(small, (round(at[0] * self.k - small.width / 2), round(at[1] * self.k - small.height / 2)))
        a = np.asarray(sheet, np.float32) / 255
        cover = a[..., 3] * alpha
        self.c += (a[..., :3] - self.c) * cover[..., None]
        self.glow *= 1 - cover

    def shaded(self, much):
        self.c *= np.clip(much, 0, 2)[..., None]

    def grain(self, much=0.02, seed=1):
        self.c *= (1 + much * np.random.default_rng(seed).standard_normal(self.c.shape[:2], np.float32))[..., None]

    def image(self, alpha=None):
        fold = lambda a: a.reshape(self.h, self.more, self.w, self.more, -1).mean((1, 3))
        rows = fold(np.clip(self.c, 0, 1))
        if alpha is not None:
            rows = np.dstack([rows, fold(np.clip(alpha, 0, 1))])
        return Image.fromarray((np.squeeze(rows) * 255 + 0.5).astype(np.uint8))


def star(at, r, inner=0.46, turn=0.0, points=5):
    return [(at[0] + (r if i % 2 == 0 else r * inner) * math.sin(TAU * i / (2 * points) + turn),
             at[1] - (r if i % 2 == 0 else r * inner) * math.cos(TAU * i / (2 * points) + turn)) for i in range(2 * points)]


def sparkle(at, r, waist=0.16):
    out = []
    for i in range(4):
        a = TAU * i / 4
        out += [(at[0] + r * math.sin(a), at[1] - r * math.cos(a)), (at[0] + r * waist * math.sin(a + TAU / 8), at[1] - r * waist * math.cos(a + TAU / 8))]
    return out


def smooth(points, steps=12, close=False):
    q = [np.array(p, float) for p in points]
    n = len(q)
    out = []
    for i in range(n if close else n - 1):
        pick = (lambda k: q[k % n]) if close else (lambda k: q[min(max(k, 0), n - 1)])
        a, b, c, d = pick(i - 1), pick(i), pick(i + 1), pick(i + 2)
        for k in range(steps):
            t = k / steps
            out.append(tuple(0.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t ** 3)))
    if not close:
        out.append(tuple(q[-1]))
    return out


def oval(at, rx, ry, n=48, turn=0.0):
    c, s = math.cos(turn), math.sin(turn)
    return [(at[0] + rx * math.cos(TAU * i / n) * c - ry * math.sin(TAU * i / n) * s, at[1] + rx * math.cos(TAU * i / n) * s + ry * math.sin(TAU * i / n) * c) for i in range(n)]


def claw_sign(a, at, r, metal, edge, face=YELLOW):
    """Clutch as a printer draws it: a round head, its two eyes, three fingers."""
    x, y = at
    wide = 0.16 * r
    a.line([(x, y - 2.0 * r), (x, y - r)], 0.10 * r, edge)
    for ink, more in ((edge, 0.10 * r), (metal, 0.0)):
        for s in (-1, 1):
            a.line(smooth([(x + s * 0.55 * r, y + 0.62 * r), (x + s * 1.25 * r, y + 1.30 * r), (x + s * 1.22 * r, y + 1.95 * r), (x + s * 0.42 * r, y + 2.62 * r)], 10), wide + more, ink)
        a.line([(x, y + 0.7 * r), (x, y + 2.15 * r)], wide + more, ink)
        a.disc((x, y - 1.02 * r), 0.24 * r + more / 2, ink)
    a.disc((x, y), r * 1.07, edge)
    a.disc((x, y), r * 0.99, face)
    a.disc((x - 0.33 * r, y - 0.42 * r), 0.20 * r, rgb('ffe28a'))
    for s in (-1, 1):
        a.disc((x + s * 0.40 * r, y + 0.05 * r), 0.30 * r, edge)
        a.disc((x + s * 0.40 * r, y + 0.05 * r), 0.245 * r, CREAM)
        a.disc((x + s * 0.40 * r, y + 0.13 * r), 0.145 * r, edge)
        a.disc((x + s * 0.40 * r - 0.05 * r, y + 0.07 * r), 0.05 * r, CREAM)
        a.shape(oval((x + s * 0.72 * r, y + 0.40 * r), 0.15 * r, 0.09 * r), CORAL)
    a.line(smooth([(x - 0.13 * r, y + 0.50 * r), (x, y + 0.56 * r), (x + 0.13 * r, y + 0.50 * r)]), 0.05 * r, edge)


# ---- the machine

def front():
    """1.9 by 0.88 blocks. The flap is cut out of its left."""
    a = Art(1520, 704, CREAM)
    m = (1.53, 0.50)
    a.rays(m, 28, rgb('ffd98c'))
    a.rays(m, 28, rgb('ffcb63'), 0.0, 0.25)
    for r, ink in ((0.400, CORAL), (0.368, CREAM), (0.350, TEAL), (0.338, MINT)):
        a.disc(m, r, ink)
    for i in range(22):
        t = TAU * i / 22
        a.disc((m[0] + 0.384 * math.cos(t), m[1] + 0.384 * math.sin(t)), 0.009, CREAM)
    a.lay(np.clip((0.338 - np.hypot(a.x - m[0], a.y - m[1])) * a.k, 0, 1) * np.clip((a.y - 0.58) * 3.6, 0, 0.55), TEAL)
    claw_sign(a, (m[0], 0.375), 0.105, rgb('e9eef5'), INK)
    a.shape(star((m[0], 0.695), 0.092, 0.5, 0.0), INK)
    a.shape(star((m[0], 0.695), 0.070, 0.5, 0.0), PINK)
    # its name on a ribbon
    for s in (-1, 1):
        a.shape([(m[0] + s * 0.36, 0.83), (m[0] + s * 0.60, 0.83), (m[0] + s * 0.54, 0.895), (m[0] + s * 0.60, 0.96), (m[0] + s * 0.36, 0.96)], rgb('b52c22'))
    a.shape([(m[0] - 0.44, 0.795), (m[0] + 0.44, 0.795), (m[0] + 0.44, 0.93), (m[0] - 0.44, 0.93)], CORAL)
    a.outlined('CLUTCH', 'bungee', 0.118, (m[0], 0.859), CREAM, rgb('8f1d18'), 0.007)
    for at, r, ink in (((0.92, 0.16), 0.055, CORAL), ((1.00, 0.72), 0.040, TEAL), ((0.94, 0.45), 0.030, ORANGE), ((2.06, 0.13), 0.052, TEAL), ((2.10, 0.70), 0.032, CORAL), ((1.98, 0.40), 0.028, ORANGE)):
        a.shape(star(at, r, 0.46, 0.2), ink)
    # stripes behind the flap
    left = a.x < 0.86
    band = ((a.x + a.y * 0.55) * 9) % 5
    for i, ink in enumerate((TEAL, MINT, CREAM, YELLOW, CORAL)):
        a.lay(np.where(left, np.clip((0.5 - np.abs((band - i - 0.5 + 2.5) % 5 - 2.5)) * a.k / 9 / 1.14 + 0.5, 0, 1), 0), ink)
    a.lay(np.clip((0.010 - np.abs(a.x - 0.86)) * a.k, 0, 1), INK)
    a.grain()
    return a.image()


def side():
    """1.9 by 0.88: a rainbow of a gone decade, and stars."""
    a = Art(1520, 704, MINT)
    inks = (TEAL, CREAM, YELLOW, ORANGE, CORAL)
    # each band comes down, bends and runs off to the front
    for i, ink in enumerate(inks):
        path = smooth([(-0.4, 0.93 - 0.088 * i), (-0.1, 0.92 - 0.088 * i), (0.30, 0.92 - 0.088 * i), (0.62 + 0.02 * i, 0.905 - 0.088 * i), (1.00 - 0.03 * i, 0.78 - 0.086 * i), (1.30 - 0.055 * i, 0.44 - 0.062 * i),
                       (1.64 - 0.03 * i, 0.20 - 0.022 * i), (2.02, 0.34 - 0.070 * i), (2.40, 0.62 - 0.088 * i)], 18)
        a.line(path, 0.092, ink)
    for at, r, ink, turn in (((0.36, 0.22), 0.125, CREAM, 0.2), ((0.72, 0.29), 0.060, YELLOW, 0.5), ((0.17, 0.46), 0.042, CORAL, 0.0), ((1.66, 0.74), 0.140, CREAM, -0.2),
                             ((1.30, 0.82), 0.055, YELLOW, 0.3), ((1.98, 0.86), 0.050, CORAL, 0.1), ((1.98, 0.56), 0.032, CREAM, 0.1)):
        a.shape(star((at[0] + 0.012, at[1] + 0.014), r, 0.5, turn), TEAL)
        a.shape(star(at, r, 0.5, turn), ink)
    a.grain()
    return a.image()


def night():
    """1.72 by 2.05: behind the toys. Dark and calm, so that they stand out from it."""
    a = Art(860, 1024, NAVY, 2)
    t = np.clip(a.y, 0, 1)[..., None]
    stops = [(0.0, rgb('0d0f33')), (0.45, rgb('231d5c')), (0.75, rgb('4a2c7d')), (1.0, rgb('7d3f8f'))]
    c = np.zeros_like(a.c)
    for (p, x), (q, y) in zip(stops, stops[1:]):
        k = np.clip((t - p) / (q - p), 0, 1)
        c = np.where(t >= p, np.asarray(x) * (1 - k) + np.asarray(y) * k, c)
    a.c[:] = c
    rng = np.random.default_rng(4)
    for i in range(130):
        at, r = (rng.uniform(0, a.wide), rng.uniform(0, 0.8) ** 1.3), rng.choice([0.0016, 0.0022, 0.0034], p=[0.5, 0.35, 0.15])
        a.disc(at, r, rgb('fff2cf'))
    for at, r in (((0.14, 0.12), 0.024), ((0.70, 0.30), 0.018), ((0.30, 0.42), 0.014), ((0.76, 0.07), 0.014), ((0.10, 0.52), 0.011)):
        a.shape(sparkle(at, r), rgb('ffe9a8'))
    m = (0.56, 0.17)
    a.lay(np.exp(-((np.hypot(a.x - m[0], a.y - m[1]) / 0.20) ** 2)) * 0.45, rgb('8a7ad0'))
    a.disc(m, 0.088, rgb('ffe7b0'))
    a.disc((m[0] - 0.034, m[1] - 0.020), 0.078, rgb('231f60'))
    # clouds in three rows, each lighter than the one behind it
    for row, (base, ink, seed) in enumerate(((0.70, rgb('3f2f80'), 1), (0.80, rgb('5c3b93'), 2), (0.91, rgb('87509f'), 3))):
        own = np.random.default_rng(seed)
        cover = (a.y > base + 0.045).astype(np.float32)
        x = -0.05
        while x < a.wide + 0.1:
            r = own.uniform(0.045, 0.092)
            cover = np.maximum(cover, np.clip((r - np.hypot(a.x - x, a.y - base - 0.035)) * a.k + 0.5, 0, 1))
            x += r * own.uniform(1.0, 1.35)
        a.lay(cover, ink)
        a.lay(cover * np.clip(1 - (a.y - base + 0.05) / 0.16, 0, 1) * 0.22, rgb('d9a6e0'))
    a.grain(0.012)
    return a.image()


def swirl():
    """The round piece of the machine's floor: a lollipop."""
    a = Art(768, 768, CREAM)
    dx, dy = a.x - 0.5, a.y - 0.5
    far, angle = np.hypot(dx, dy), np.arctan2(dy, dx) / TAU
    turn = (angle * 6 + far * 4.6) % 1
    edge = far * TAU / 6 * a.k
    a.lay(np.clip((0.25 - np.abs(turn - 0.5)) * edge + 0.5, 0, 1), rgb('ff6fae'))
    a.lay(np.clip((0.06 - np.abs(turn - 0.5)) * edge + 0.5, 0, 1), rgb('ffd0e2'))
    a.lay(np.clip((far - 0.462) * a.k, 0, 1), YELLOW)
    for i in range(24):
        t = TAU * i / 24
        a.disc((0.5 + 0.481 * math.cos(t), 0.5 + 0.481 * math.sin(t)), 0.0085, CORAL)
    a.disc((0.5, 0.5), 0.055, CORAL)
    a.shape(star((0.5, 0.5), 0.045, 0.5), CREAM)
    return a.image()


def bed():
    """1.72 square: what the toys lie on, stars on a violet cloth."""
    a = Art(860, 860, rgb('3d2f86'), 2)
    for i in range(-1, 12):
        for k in range(-1, 12):
            at = ((i + 0.5 * (k % 2)) / 9.0, k / 9.0)
            a.shape(star(at, 0.020, 0.5, 0.1), rgb('6d5bc0')) if (i + 2 * k) % 3 else a.shape(sparkle(at, 0.030), rgb('ffce6b'))
    return a.image()


# ---- the room

def carpet():
    """Two blocks square, and goes on: what lay in every arcade. Its colours shine a little under the lamps: 1 less that is the alpha."""
    a = Art(1024, 1024, rgb('130f2e'), 2, True)
    rng = np.random.default_rng(12)
    mist = gaussian_filter(rng.standard_normal((a.h * a.more, a.w * a.more)).astype(np.float32), 90, mode='wrap')
    a.lay(np.clip(mist / mist.std() * 0.35 + 0.3, 0, 0.8), rgb('24175a'))
    hues = [PINK, CYAN, YELLOW, LIME, ORANGE, rgb('9b6bff')]
    for i in range(520):
        a.disc((rng.uniform(0, 1), rng.uniform(0, 1)), rng.uniform(0.0008, 0.0022), hues[rng.integers(6)], 0.25)

    def ribbon(at, turn, size, ink):
        c, s = math.cos(turn), math.sin(turn)
        points = [(x * 0.055 * size, (0.030 if k % 2 else -0.030) * size) for k, x in enumerate((-2.5, -1.5, -0.5, 0.5, 1.5, 2.5))]
        a.line([(at[0] + x * c - y * s, at[1] + x * s + y * c) for x, y in smooth(points, 8)], 0.013 * size, ink, 0.45)

    def planet(at, r, ink, ring):
        a.shape(oval(at, r * 1.9, r * 0.50, turn=-0.4), ring, 0.45)
        a.shape(oval(at, r * 1.55, r * 0.30, turn=-0.4), rgb('171235'))
        a.disc(at, r, ink, 0.4)
        a.lay(np.clip((r - np.hypot(a.x - at[0], a.y - at[1])) * a.k + 0.5, 0, 1) * np.clip(((a.x - at[0]) + (a.y - at[1])) / r * 0.7, 0, 0.55), rgb('2a1766'), 0.2)
        front = [p for p in oval(at, r * 1.72, r * 0.40, 96, -0.4)][4:44]
        a.line(front, r * 0.17, ring, 0.45)

    planet((0.24, 0.26), 0.070, ORANGE, CYAN)
    planet((0.74, 0.70), 0.056, PINK, YELLOW)
    ribbon((0.62, 0.17), 0.5, 1.0, PINK)
    ribbon((0.16, 0.66), -0.9, 0.9, CYAN)
    ribbon((0.46, 0.88), 0.15, 0.85, LIME)
    ribbon((0.90, 0.38), 1.35, 0.8, YELLOW)
    for at, r, ink, turn in (((0.46, 0.50), 0.060, YELLOW, 0.2), ((0.93, 0.07), 0.045, LIME, 0.5), ((0.06, 0.93), 0.038, ORANGE, 0.1), ((0.70, 0.42), 0.030, CYAN, 0.4), ((0.33, 0.06), 0.028, PINK, 0.0)):
        points = star(at, r, 0.52, turn)
        a.line(points, 0.0085, ink, 0.45, True)
        a.shape(star(at, r * 0.45, 0.52, turn), ink, 0.45)
    for at, r, ink, turn in (((0.31, 0.44), 0.034, rgb('9b6bff'), 0.3), ((0.83, 0.90), 0.036, CYAN, 0.8), ((0.55, 0.68), 0.030, ORANGE, 1.2), ((0.05, 0.42), 0.030, PINK, 0.5)):
        a.line([(at[0] + r * math.cos(turn + TAU * i / 3), at[1] + r * math.sin(turn + TAU * i / 3)) for i in range(3)], 0.0085, ink, 0.45, True)
    for at, ink in (((0.41, 0.31), LIME), ((0.60, 0.95), YELLOW), ((0.95, 0.60), ORANGE), ((0.12, 0.08), CYAN), ((0.35, 0.74), PINK)):
        a.line(oval(at, 0.019, 0.019, 40), 0.0075, ink, 0.45, True)
    # the pile
    pile = gaussian_filter(rng.standard_normal(a.c.shape[:2]).astype(np.float32), 1.1, mode='wrap')
    a.shaded(1 + 0.16 * pile / pile.std())
    return a.image(1 - a.glow)


def wallpaper():
    """One block square, and goes on: quiet, for much hangs on it."""
    a = Art(512, 512, rgb('33205f'), 3, True)
    for i in range(2):
        for k in range(4):
            x, y = (i + 0.5 * (k % 2)) / 2 + 0.125, k / 4 + 0.125
            tall = 0.122
            a.shape([(x, y - tall), (x + 0.118, y), (x, y + tall), (x - 0.118, y)], rgb('3e2972') if k % 2 else rgb('3a266c'))
            a.line([(x, y - tall), (x + 0.118, y), (x, y + tall), (x - 0.118, y)], 0.0042, rgb('5c46a0'), None, True)
            a.shape(sparkle((x, y), 0.040), rgb('caa55a') if (i + k) % 2 == 0 else rgb('6b55b4'))
    a.grain(0.02)
    return a.image()


# ---- the two cabinets

def bolt(at, r, turn=0.0):
    p = [(0.15, -1.0), (-0.55, 0.12), (-0.05, 0.12), (-0.25, 1.0), (0.55, -0.22), (0.05, -0.22), (0.45, -1.0)]
    c, s = math.cos(turn), math.sin(turn)
    return [(at[0] + (x * c - y * s) * r, at[1] + (x * s + y * c) * r) for x, y in p]


def figure(name):
    return Image.open(f'{FIGURES}/{name}.png').convert('RGBA')


def croak_side():
    """0.75 by 1.8 blocks, cut to the cabinet's outline."""
    a = Art(480, 1152, rgb('2a1258'))
    m = (0.21, 0.40)
    a.rays(m, 22, rgb('45208a'))
    a.disc(m, 0.205, rgb('0f6b52'))
    a.disc(m, 0.190, rgb('29c77f'))
    a.disc(m, 0.176, rgb('0f6b52'))
    if FIGURES:
        a.paste(figure('frog'), (m[0], m[1] + 0.005), 0.42)
    a.shape(bolt((0.085, 0.17), 0.075, 0.25), YELLOW)
    a.shape(bolt((0.345, 0.66), 0.070, 0.3), PINK)
    a.outlined('CROAK', 'bungee', 0.090, (0.208, 0.735), LIME, INK, 0.007, (0.006, 0.010), 0.29)
    a.outlined('& ROLL', 'bungee', 0.075, (0.208, 0.822), PINK, INK, 0.007, (0.006, 0.010), 0.28)
    for i in range(6):
        a.lay(((a.y > 0.905 + i * 0.016) & (a.y < 0.913 + i * 0.016)).astype(np.float32), (PINK, ORANGE, YELLOW, LIME, CYAN, rgb('9b6bff'))[i])
    a.grain()
    return a.image()


def cinder_side():
    a = Art(480, 1152, rgb('1c0d14'))
    m = (0.21, 0.42)
    a.rays(m, 18, rgb('3a1118'))
    far = np.hypot((a.x - m[0]) * 1.0, a.y - m[1])
    a.lay(np.exp(-(far / 0.20) ** 2), rgb('ff7a1e'))
    a.lay(np.exp(-(far / 0.11) ** 2), rgb('ffd15a'))
    rng = np.random.default_rng(8)
    # flames from the foot
    for low, high, ink in ((0.99, 0.30, rgb('a5180f')), (1.0, 0.22, rgb('ee4a14')), (1.02, 0.15, rgb('ffb02e'))):
        for i in range(7):
            x = 0.417 * (i + 0.5) / 7 + rng.uniform(-0.02, 0.02)
            tall, w, lean = high * rng.uniform(0.6, 1.0), 0.050, rng.uniform(-0.05, 0.05)
            a.shape(smooth([(x - w, low), (x - w * 0.9, low - 0.35 * tall), (x - 0.2 * w + lean * 0.6, low - 0.7 * tall), (x + lean, low - tall), (x + 0.5 * w + lean * 0.4, low - 0.6 * tall), (x + w, low - 0.25 * tall), (x + w, low)], 8), ink)
    if FIGURES:
        a.paste(figure('dragon'), (m[0], m[1]), 0.40)
    a.outlined('CINDER', 'bungee', 0.090, (0.208, 0.105), YELLOW, rgb('6b0d08'), 0.007, (0.006, 0.010), 0.29)
    a.outlined('FALL', 'bungee', 0.110, (0.208, 0.190), rgb('ff7a1e'), rgb('6b0d08'), 0.007, (0.006, 0.010), 0.27)
    for i in range(40):
        a.disc((rng.uniform(0, 0.417), rng.uniform(0.25, 0.8)), rng.uniform(0.0015, 0.004), rgb('ffc45a'))
    a.grain()
    return a.image()


def marquee(text, inks, ground, extra):
    a = Art(768, 224, ground)
    extra(a)
    a.outlined(text, 'bungee', 0.46, (a.wide / 2, 0.50), inks[0], inks[1], 0.030, (0.018, 0.035), a.wide - 0.35)
    return a.image()


def croak_marquee():
    def extra(a):
        a.rays((a.wide / 2, 1.3), 40, rgb('ff6fc0'))
        for x in (0.20, a.wide - 0.20):
            a.shape(bolt((x, 0.5), 0.34, 0.15), YELLOW)
    return marquee('CROAK & ROLL', (rgb('eaffc0'), rgb('2a1258')), rgb('ff4b9f'), extra)


def cinder_marquee():
    def extra(a):
        a.lay(np.clip(1.15 - a.y, 0, 1), rgb('c22510'))
        a.lay(np.clip(0.55 - a.y, 0, 1), rgb('5b0d10'))
        for i in range(24):
            x = a.wide * (i + 0.5) / 24
            tall = 0.30 + 0.22 * math.sin(i * 2.3)
            a.shape([(x - 0.09, 1.0), (x + 0.03 * math.sin(i), 1 - tall), (x + 0.09, 1.0)], rgb('ffc136'))
    return marquee('CINDERFALL', (rgb('fff0c0'), rgb('4a0a08')), rgb('ff7a1e'), extra)


def desk_print():
    """The cabinets' panel under the hands."""
    a = Art(640, 256, INK)
    for i in range(26):
        x = a.wide * i / 25
        a.line([(a.wide / 2 + (x - a.wide / 2) * 0.35, 0.0), (x, 1.0)], 0.006, rgb('4a3a9a'))
    for i in range(6):
        y = (i / 6) ** 1.6
        a.line([(0, y), (a.wide, y)], 0.006, rgb('4a3a9a'))
    a.lay(np.clip((np.abs(a.y - 0.5) - 0.44) * a.k, 0, 1), PINK)
    return a.image()


# ---- the signs

def levers():
    """What the lever and the button do, without a word: 0.86 by 0.28 blocks of the machine's desk."""
    a = Art(860, 280, rgb('fff0d2'))
    a.lay((np.abs(a.y - 0.5) > 0.44).astype(np.float32), CORAL)
    # under the lever: four ways
    m = (1.075, 0.50)
    a.disc(m, 0.37, TEAL)
    a.disc(m, 0.34, MINT)
    for i in range(4):
        t = TAU * i / 4
        c, s = math.cos(t), math.sin(t)
        a.shape([(m[0] + x * c - y * s, m[1] + x * s + y * c) for x, y in ((0.29, 0), (0.19, 0.085), (0.19, -0.085))], CREAM)
    # under the button: down
    m = (2.325, 0.50)
    a.disc(m, 0.37, rgb('b52c22'))
    a.disc(m, 0.34, YELLOW)
    a.shape([(m[0] - 0.55, 0.40), (m[0] - 0.45, 0.40), (m[0] - 0.45, 0.55), (m[0] - 0.39, 0.55), (m[0] - 0.50, 0.72), (m[0] - 0.61, 0.55), (m[0] - 0.55, 0.55)], CORAL)
    claw_sign(a, (0.36, 0.40), 0.115, rgb('9aa6b8'), INK)
    for x in (0.70, 1.55, 1.68, 2.80, 2.93):
        a.shape(star((x, 0.5), 0.045, 0.5), ORANGE)
    return a.image()


def prizes():
    """The shelf's sign: 1.7 by 0.34."""
    a = Art(1360, 272, CORAL)
    a.lay((a.y > 0.5).astype(np.float32) * 0.12, INK)
    a.outlined('PRIZES', 'bungee', 0.62, (a.wide / 2, 0.48), rgb('fff0d2'), rgb('7d1712'), 0.034, (0.014, 0.05))
    for s in (-1, 1):
        a.shape(star((a.wide / 2 + s * 2.10, 0.5), 0.26, 0.5, 0.15 * s), YELLOW)
        a.shape(star((a.wide / 2 + s * 1.70, 0.5), 0.13, 0.5, -0.15 * s), CREAM)
    return a.image()


def shelves():
    """Behind the prizes, 2.4 by 2.1: rays from the middle, over which their shadows stand."""
    a = Art(1200, 1050, rgb('1d6f78'), 2)
    m = (a.wide / 2, 0.62)
    a.rays(m, 36, rgb('27858b'))
    for i in range(60):
        rng = np.random.default_rng(i)
        a.shape(star((rng.uniform(0, a.wide), rng.uniform(0, 1)), rng.uniform(0.006, 0.013), 0.5, rng.uniform(0, 1)), rgb('63b9b2'))
    a.grain()
    return a.image()


def trade():
    """On the pig: a toy goes in, coins come out."""
    a = Art(640, 256, CREAM)
    a.lay((np.abs(a.y - 0.5) > 0.43).astype(np.float32), rgb('c23a6d'))
    x = 0.48
    for s in (-1, 1):
        a.disc((x + s * 0.19, 0.30), 0.105, rgb('8a4a2a'))
        a.disc((x + s * 0.19, 0.30), 0.055, rgb('e8b98a'))
    a.disc((x, 0.50), 0.27, rgb('8a4a2a'))
    a.shape(oval((x, 0.60), 0.13, 0.10), rgb('e8b98a'))
    for s in (-1, 1):
        a.disc((x + s * 0.10, 0.44), 0.030, INK)
    a.shape(oval((x, 0.56), 0.040, 0.028), INK)
    a.shape([(1.02, 0.42), (1.32, 0.42), (1.32, 0.28), (1.56, 0.50), (1.32, 0.72), (1.32, 0.58), (1.02, 0.58)], CORAL)
    for i, (cx, cy) in enumerate(((1.86, 0.62), (2.12, 0.62), (1.99, 0.40))):
        a.disc((cx, cy), 0.165, rgb('9a5a08'))
        a.disc((cx, cy), 0.145, YELLOW)
        a.shape(star((cx, cy), 0.095, 0.5), rgb('e08a12'))
    return a.image()


def flap():
    """0.44 by 0.36: a present behind it."""
    a = Art(440, 360, CORAL)
    a.rays((a.wide / 2, 0.54), 24, rgb('ff7a5f'))
    m = a.wide / 2
    a.shape([(m - 0.27, 0.42), (m + 0.27, 0.42), (m + 0.27, 0.84), (m - 0.27, 0.84)], INK)
    a.shape([(m - 0.245, 0.44), (m + 0.245, 0.44), (m + 0.245, 0.815), (m - 0.245, 0.815)], CREAM)
    a.shape([(m - 0.32, 0.34), (m + 0.32, 0.34), (m + 0.32, 0.49), (m - 0.32, 0.49)], INK)
    a.shape([(m - 0.295, 0.365), (m + 0.295, 0.365), (m + 0.295, 0.465), (m - 0.295, 0.465)], CREAM)
    a.shape([(m - 0.055, 0.365), (m + 0.055, 0.365), (m + 0.055, 0.815), (m - 0.055, 0.815)], TEAL)
    for s in (-1, 1):
        loop = smooth([(m, 0.36), (m + s * 0.10, 0.20), (m + s * 0.22, 0.17), (m + s * 0.22, 0.28), (m + s * 0.10, 0.345)], 10, True)
        a.shape(loop, INK)
        a.shape([(m + (x - m) * 0.86 + s * 0.012, 0.29 + (y - 0.29) * 0.84) for x, y in loop], TEAL)
    a.disc((m, 0.345), 0.055, INK)
    a.disc((m, 0.345), 0.037, MINT)
    for at, r in (((0.17, 0.22), 0.055), ((a.wide - 0.16, 0.80), 0.05), ((a.wide - 0.15, 0.20), 0.035), ((0.15, 0.80), 0.035)):
        a.shape(star(at, r, 0.48, 0.2), YELLOW)
    return a.image()


PRINTS = {f.__name__: f for f in (front, side, night, swirl, bed, carpet, wallpaper, croak_side, cinder_side, croak_marquee, cinder_marquee, desk_print, levers, prizes, shelves, trade, flap)}

if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    for name in sys.argv[4:] or PRINTS:
        PRINTS[name]().save(f'{OUT}/{name}.png')
        print('printed', name)
