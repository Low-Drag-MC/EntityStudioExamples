"""Draws the interface: tin with a printed border, as the lid of a box of soldiers has it, and small paper cards on it.

python gui.py <assets folder> <folder with rug.png>

Four dots are one unit of the interface, which is what it is seen at on a usual screen.
"""
import math
import os
import sys

import numpy as np
from PIL import Image, ImageChops, ImageDraw, ImageFilter

ASSETS, DRAWN = sys.argv[1:3]
OUT = ASSETS + '/textures/gui'
os.makedirs(OUT, exist_ok=True)
FINE = 4
OVER = 3
NAVY, DEEP, MAROON, RED = (31, 46, 78), (17, 26, 48), (110, 26, 36), (190, 48, 38)
CREAM, SHADE, GOLD, BRASS, INK = (246, 233, 204), (222, 200, 160), (240, 198, 108), (170, 120, 50), (52, 34, 30)


class Tin:
    """A picture in units, drawn larger than it is kept."""

    def __init__(self, wide, high, fine=FINE):
        self.wide, self.high, self.k = wide, high, fine * OVER
        self.fine = fine
        self.image = Image.new('RGBA', (round(wide * self.k), round(high * self.k)))

    def box(self, x0, y0, x1, y1, r, fill, alpha=255):
        layer = Image.new('L', self.image.size)
        ImageDraw.Draw(layer).rounded_rectangle([x0 * self.k, y0 * self.k, x1 * self.k - 1, y1 * self.k - 1], r * self.k, alpha)
        self.lay(layer, fill)
        return layer

    def lay(self, mask, fill):
        colour = fill if isinstance(fill, Image.Image) else Image.new('RGBA', self.image.size, (*fill, 255))
        colour = colour.copy()
        colour.putalpha(ImageChops.multiply(mask, colour.getchannel('A')))
        self.image = Image.alpha_composite(self.image, colour)

    def shape(self, points, fill, alpha=255):
        layer = Image.new('L', self.image.size)
        ImageDraw.Draw(layer).polygon([(x * self.k, y * self.k) for x, y in points], alpha)
        self.lay(layer, fill)

    def line(self, points, wide, fill, alpha=255):
        layer = Image.new('L', self.image.size)
        draw = ImageDraw.Draw(layer)
        at = [(x * self.k, y * self.k) for x, y in points]
        draw.line(at, alpha, max(1, round(wide * self.k)), 'curve')
        r = wide * self.k / 2
        for x, y in (at[0], at[-1]):
            draw.ellipse([x - r, y - r, x + r, y + r], alpha)
        self.lay(layer, fill)

    def rim(self, x0, y0, x1, y1, r, wide, fill, alpha=255):
        layer = Image.new('L', self.image.size)
        ImageDraw.Draw(layer).rounded_rectangle([x0 * self.k, y0 * self.k, x1 * self.k - 1, y1 * self.k - 1], r * self.k, None, alpha, max(1, round(wide * self.k)))
        self.lay(layer, fill)

    def down(self, top, foot):
        """From one colour above to another below."""
        t = np.linspace(0, 1, self.image.height)[:, None, None]
        rows = np.array(top)[None, None] * (1 - t) + np.array(foot)[None, None] * t
        full = np.broadcast_to(rows, (self.image.height, self.image.width, 3))
        return Image.fromarray(np.dstack([full, np.full(full.shape[:2], 255)]).astype(np.uint8), 'RGBA')

    def keep(self, name, grain=0.0, seed=1):
        out = self.image.resize((round(self.wide * self.fine), round(self.high * self.fine)), Image.LANCZOS)
        if grain:
            a = np.asarray(out).astype(np.float32).copy()
            rng = np.random.default_rng(seed)
            rough = rng.normal(0, 1, a.shape[:2])
            soft = np.asarray(Image.fromarray((rng.random((a.shape[0] // 9 + 2, a.shape[1] // 9 + 2)) * 255).astype(np.uint8)).resize((a.shape[1], a.shape[0]), Image.BICUBIC)) / 127.5 - 1
            a[..., :3] *= (1 + grain * (0.5 * rough + soft))[..., None]
            out = Image.fromarray(np.clip(a, 0, 255).astype(np.uint8), 'RGBA')
        out.save(f'{OUT}/{name}.png', optimize=True)
        print(name, out.size)


def star(x, y, r, inner=0.42, points=5, turn=0.0):
    return [(x + (r if k % 2 == 0 else r * inner) * math.sin(turn + math.pi * k / points), y - (r if k % 2 == 0 else r * inner) * math.cos(turn + math.pi * k / points))
            for k in range(2 * points)]


def band(tin, x0, y0, x1, y1, wide):
    """Diamonds along a printed border, as the rug has them; whole ones on every side."""
    for along, across, flat in (((x0, x1), (y0, y1), True), ((y0, y1), (x0, x1), False)):
        a, b = along[0] + 2.2 * wide, along[1] - 2.2 * wide
        if b - a < wide:
            continue
        count = max(1, round((b - a) / (1.75 * wide)))
        for i in range(count):
            m = a + (b - a) * (i + 0.5) / count
            for edge in (across[0] + wide / 2, across[1] - wide / 2):
                r, s = 0.52 * wide, 0.33 * wide
                points = [(m - r, edge), (m, edge - s), (m + r, edge), (m, edge + s)]
                small = [(m - 0.5 * r, edge), (m, edge - 0.5 * s), (m + 0.5 * r, edge), (m, edge + 0.5 * s)]
                if not flat:
                    points, small = [(y, x) for x, y in points], [(y, x) for x, y in small]
                tin.shape(points, CREAM, 235)
                tin.shape(small, NAVY)


def panel(name, wide, high, border=3.6, see=236, corners=True):
    tin = Tin(wide, high)
    dark = Image.new('L', tin.image.size)
    ImageDraw.Draw(dark).rounded_rectangle([0.7 * tin.k, 1.2 * tin.k, (wide - 0.5) * tin.k, (high - 0.1) * tin.k], 4 * tin.k, 150)
    tin.lay(dark.filter(ImageFilter.GaussianBlur(0.5 * tin.k)), (0, 0, 0))
    x0, y0, x1, y1 = 0.6, 0.4, wide - 0.6, high - 1.0
    tin.box(x0, y0, x1, y1, 3.4, BRASS)
    tin.box(x0 + 0.2, y0 + 0.15, x1 - 0.2, y1 - 0.35, 3.3, GOLD)
    tin.box(x0 + 0.55, y0 + 0.5, x1 - 0.55, y1 - 0.55, 3.0, tin.down((132, 34, 42), (92, 20, 32)))
    if border > 2:
        band(tin, x0 + 0.55, y0 + 0.5, x1 - 0.55, y1 - 0.55, border)
    i = 0.55 + border
    tin.box(x0 + i - 0.35, y0 + i - 0.4, x1 - i + 0.35, y1 - i + 0.35, 1.6, GOLD)
    # inside one sees a little of the floor through it
    hole = Image.new('L', tin.image.size, 255)
    ImageDraw.Draw(hole).rounded_rectangle([(x0 + i) * tin.k, (y0 + i - 0.05) * tin.k, (x1 - i) * tin.k, (y1 - i) * tin.k], 1.3 * tin.k, 0)
    tin.image.putalpha(ImageChops.multiply(tin.image.getchannel('A'), hole))
    tin.box(x0 + i, y0 + i - 0.05, x1 - i, y1 - i, 1.3, tin.down(NAVY, DEEP), see)
    if corners:
        r = border * 0.95
        for x in (x0 + 0.55 + r, x1 - 0.55 - r):
            for y in (y0 + 0.5 + r, y1 - 0.55 - r):
                tin.box(x - r, y - r, x + r, y + r, 1.6, GOLD)
                tin.box(x - r + 0.35, y - r + 0.35, x + r - 0.35, y + r - 0.35, 1.35, (34, 60, 112))
                tin.shape(star(x, y + 0.1, 0.80 * r), GOLD)
    tin.keep(name, 0.035, len(name))


def card(name, wide, high, paper=CREAM, edge=RED, shade=SHADE, lift=0.0, glow=None):
    """A small paper card with a printed line round it."""
    tin = Tin(wide, high)
    dark = Image.new('L', tin.image.size)
    ImageDraw.Draw(dark).rounded_rectangle([0.5 * tin.k, 0.9 * tin.k, (wide - 0.3) * tin.k, (high - 0.05) * tin.k], 1.6 * tin.k, 170)
    tin.lay(dark.filter(ImageFilter.GaussianBlur(0.3 * tin.k)), (0, 0, 0))
    if glow:
        tin.box(0, 0, wide, high, 2.2, glow)
    x0, y0, x1, y1 = 0.6, 0.5 - lift, wide - 0.6, high - 0.8 - lift
    tin.box(x0, y0, x1, y1, 1.7, tin.down(paper, shade))
    tin.rim(x0 + 0.7, y0 + 0.7, x1 - 0.7, y1 - 0.7, 1.2, 0.42, edge, 220)
    tin.keep(name, 0.03, len(name))


def ribbon(name, wide, high, colour, dark):
    """A band of silk that is folded at both ends, for a word that counts."""
    tin = Tin(wide, high)
    fold, y0, y1 = 14, 2, high - 7
    for s in (0, 1):
        at = lambda x: x if s == 0 else wide - x
        tin.shape([(at(1), y0 + 5), (at(fold + 8), y0 + 5), (at(fold + 8), y1 + 5), (at(1), y1 + 5), (at(6), (y0 + y1) / 2 + 5)], dark)
        tin.shape([(at(fold), y1), (at(fold + 8), y1), (at(fold + 8), y1 + 5)], tuple(c // 2 for c in dark))
    tin.lay(Image.new('L', tin.image.size), colour)
    layer = Image.new('L', tin.image.size)
    ImageDraw.Draw(layer).rectangle([fold * tin.k, y0 * tin.k, (wide - fold) * tin.k, y1 * tin.k], 255)
    tin.lay(layer, tin.down(tuple(min(255, int(c * 1.22)) for c in colour), tuple(int(c * 0.86) for c in colour)))
    for y in (y0 + 1.6, y1 - 1.6):
        tin.line([(fold, y), (wide - fold, y)], 0.55, GOLD)
    tin.keep(name, 0.03)


# ---- signs: what one can order, drawn in coloured pencil on the cards, and beside the pointer

def signs():
    red, green, blue, wood, grey, white, dark = (206, 56, 44), (78, 156, 84), (58, 108, 186), (176, 120, 66), (150, 158, 172), (250, 244, 230), INK
    size = 24

    def sign(name, paint):
        parts = []
        paint(parts)
        tin = Tin(size, size, 5.34)
        for wide_more, only in ((1.5, True), (0, False)):
            for kind, points, wide, colour in parts:
                if kind == 'line':
                    tin.line(points, wide + wide_more, dark if only else colour)
                elif kind == 'disc':
                    (x, y), r = points[0], wide + (wide_more / 2)
                    layer = Image.new('L', tin.image.size)
                    ImageDraw.Draw(layer).ellipse([(x - r) * tin.k, (y - r) * tin.k, (x + r) * tin.k, (y + r) * tin.k], 255)
                    tin.lay(layer, dark if only else colour)
                else:
                    if only:
                        tin.line(points + points[:2], wide_more, dark)
                    tin.shape(points, dark if only else colour)
        # a light from the left lies on all of it
        a = np.asarray(tin.image).astype(np.float32).copy()
        y, x = np.mgrid[0:a.shape[0], 0:a.shape[1]] / a.shape[0]
        a[..., :3] = np.clip(a[..., :3] * (1.16 - 0.30 * (0.4 * x + 0.6 * y))[..., None], 0, 255)
        tin.image = Image.fromarray(a.astype(np.uint8), 'RGBA')
        tin.keep('sign_' + name)

    def attack(p):
        for s in (1, -1):
            x = lambda v: 12 + s * v
            p += [('line', [(x(-8.2), 3.4), (x(4.4), 16.4)], 1.7, grey), ('line', [(x(-8.2), 3.4), (x(3.8), 15.4)], 0.5, white),
                  ('line', [(x(1.6), 18.6), (x(6.8), 13.2)], 1.6, (226, 172, 70)), ('line', [(x(5.0), 17.0), (x(8.2), 20.4)], 1.9, red)]

    def move(p):
        # an arrow with a bend, as one draws the way on a plan
        way = [(4.6, 20.2), (5.2, 15.6), (7.8, 12.2), (11.8, 10.4), (15.0, 10.0)]
        p += [('line', way, 3.4, green), ('shape', [(13.2, 3.4), (21.6, 9.8), (13.8, 16.8)], 0, green)]

    def stop(p):
        k = [(12 + 9 * math.cos(math.pi / 8 + i * math.pi / 4), 12 + 9 * math.sin(math.pi / 8 + i * math.pi / 4)) for i in range(8)]
        p += [('shape', k, 0, red), ('line', [(8, 12), (16, 12)], 2.8, white)]

    def hold(p):
        left = [(12, 2.6), (4.2, 5.4), (4.6, 12.4), (7.4, 17.8), (12, 21.4)]
        p += [('shape', left + [(24 - x, y) for x, y in reversed(left[1:-1])], 0, blue),
              ('shape', [(12, 2.6), (12, 21.4), (16.6, 17.8), (19.4, 12.4), (19.8, 5.4)], 0, (236, 190, 84))]

    def gather(p):
        p += [('shape', [(4, 10.5), (20, 10.5), (17.6, 20.4), (6.4, 20.4)], 0, wood), ('line', [(5, 14), (19, 14)], 0.8, (120, 76, 40)), ('line', [(5.8, 17.4), (18.2, 17.4)], 0.8, (120, 76, 40)),
              ('disc', [(8.6, 8.2)], 2.9, blue), ('disc', [(14.8, 7.2)], 3.2, red), ('disc', [(14.8, 7.2)], 0.7, dark), ('disc', [(8.6, 8.2)], 0.7, dark)]

    def build(p):
        p += [('line', [(6, 20.4), (14, 9)], 2.2, wood), ('shape', [(8.8, 3.2), (20.4, 9.4), (18.2, 13.6), (6.6, 7.4)], 0, grey), ('line', [(9.4, 4.6), (19.4, 9.9)], 0.6, white)]

    def raze(p):
        p += [('line', [(5, 5), (19, 19)], 3.2, red), ('line', [(19, 5), (5, 19)], 3.2, red)]

    def rally(p):
        p += [('line', [(6.4, 3), (6.4, 21.4)], 1.3, wood), ('shape', [(7.4, 3.6), (20.6, 7.6), (7.4, 12.6)], 0, green), ('disc', [(6.4, 2.8)], 1.0, (236, 190, 84))]

    def beds(p):
        p += [('line', [(3, 5.4), (3, 19.6)], 1.6, white), ('line', [(21, 11.6), (21, 19.6)], 1.6, white), ('shape', [(3.6, 11.6), (20.4, 11.6), (20.4, 16.8), (3.6, 16.8)], 0, blue),
              ('shape', [(4.4, 8.6), (9.4, 8.6), (9.4, 11.8), (4.4, 11.8)], 0, white), ('shape', [(12, 11.6), (15, 11.6), (15, 16.8), (12, 16.8)], 0, red)]

    def idle(p):
        p += [('disc', [(12, 12.4)], 8.8, (236, 190, 84)), ('disc', [(12, 12.4)], 6.9, white), ('line', [(12, 7.6), (12, 12.4), (15.4, 14.4)], 1.3, dark)]

    def look(p):
        lid = [(1.8 + 20.4 * i / 24, 12 - 6.6 * math.sin(math.pi * i / 24)) for i in range(25)]
        p += [('shape', lid + [(x, 24 - y) for x, y in reversed(lid)], 0, white), ('disc', [(12, 12)], 4.4, blue), ('disc', [(12, 12)], 2.0, dark), ('disc', [(13.4, 10.4)], 0.9, white)]

    for paint in (attack, move, stop, hold, gather, build, raze, rally, beds, idle, look):
        sign(paint.__name__, paint)


def floor():
    """The small picture of the floor, seen from above and dark enough for what is painted on it."""
    wide, high, k = 16, 12, 54
    out = np.zeros((high * k, wide * k, 3), np.float32)
    grain = np.asarray(Image.open(f'{ASSETS}/textures/thing/grain.png').convert('RGB')).astype(np.float32) / 255
    rng = np.random.default_rng(3)
    for c in range(-1, int(wide / 0.86) + 2):
        x0, x1 = int(c * 0.86 * k), int((c + 1) * 0.86 * k)
        for x in range(max(0, x0), min(wide * k, x1)):
            rows = (np.arange(high * k) * grain.shape[1] // (3 * k) + c * 311) % grain.shape[1]
            across = int((x - x0) / (x1 - x0) * grain.shape[0] * 0.5 + c * 97) % grain.shape[0]
            out[:, x] = grain[across, rows]
        out[:, max(0, x0):max(0, x1)] *= 0.72 + 0.25 * rng.random()
        out[:, max(0, x0):max(0, x0) + 1] *= 0.5
    base = Image.fromarray((out * 255).clip(0, 255).astype(np.uint8)).convert('RGBA')
    chalk = np.asarray(Image.open(f'{ASSETS}/textures/thing/chalk.png').convert('RGB'))[..., 0]
    full = Image.fromarray(chalk).resize((26 * k, round(15.4 * k)), Image.LANCZOS).crop((5 * k, round(1.7 * k), 21 * k, round(13.7 * k)))
    base.paste(Image.new('RGBA', base.size, (200, 206, 214, 255)), (0, 0), full.point(lambda v: int(v * 0.6)))
    rug = Image.open(f'{DRAWN}/rug.png').convert('RGBA').resize((11 * k, 8 * k), Image.LANCZOS)
    mask = Image.new('L', rug.size)
    ImageDraw.Draw(mask).ellipse([0, 0, rug.width - 1, rug.height - 1], 255)
    rug.putalpha(ImageChops.multiply(mask, rug.getchannel('A')))
    base.alpha_composite(rug, (round(2.5 * k), 2 * k))
    small = np.asarray(base.convert('RGB').resize((wide * 27, high * 27), Image.LANCZOS)).astype(np.float32)
    grey = small.mean(axis=2, keepdims=True)
    small = (grey + (small - grey) * 0.75) * np.array([0.80, 0.80, 0.90])
    Image.fromarray(small.clip(0, 255).astype(np.uint8)).save(f'{OUT}/floor.png', optimize=True)


panel('panel_own', 138, 21, 1.0, corners=False)
panel('panel_middle', 190, 21, 1.0, corners=False)
panel('panel_map', 121, 94)
panel('panel_selection', 214, 62)
panel('panel_card', 115, 94)
panel('panel_menu', 344, 224, 4.6, 244)
panel('panel_result', 250, 118, 4.6, 244)
card('card', 34, 27)
card('card_hover', 34, 27, (255, 248, 226), (222, 140, 40), (244, 224, 180), 0.3)
card('card_on', 34, 27, (255, 226, 150), RED, (240, 184, 90), 0, GOLD)
card('card_small', 19, 25)
card('card_small_hover', 19, 25, (255, 248, 226), (222, 140, 40), (244, 224, 180), 0.3)
card('card_empty', 19, 25, (44, 62, 98), (86, 108, 150), (32, 46, 76))
card('card_portrait', 47, 49)
card('card_mode', 76, 56)
card('card_mode_hover', 76, 56, (255, 248, 226), (222, 140, 40), (244, 224, 180), 0.3)
card('card_mode_on', 76, 56, (255, 226, 150), RED, (240, 184, 90), 0, GOLD)
ribbon('ribbon', 236, 44, (186, 44, 38), (120, 24, 28))
ribbon('ribbon_lost', 236, 44, (74, 80, 108), (44, 48, 72))
signs()
floor()
