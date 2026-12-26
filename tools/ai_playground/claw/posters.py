"""python posters.py <out folder> <fonts folder> <figures folder>: the pictures on the arcade's walls, as if printed with five inks and a screen
of dots, from the figures of portraits.py."""
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont
from scipy.ndimage import binary_dilation, gaussian_filter, shift

W, H, MORE = 384, 512, 3
BIG = (W * MORE, H * MORE)
OUT, FONTS, FIGURES = sys.argv[1:4]
Y, X = np.mgrid[0:BIG[1], 0:BIG[0]].astype(float)
rng = np.random.default_rng(5)

FACES = {'bungee': 'ofl_bungee_Bungee-Regular.ttf', 'round': 'ofl_righteous_Righteous-Regular.ttf'}
CREAM = (0.965, 0.910, 0.765)
INK = (0.075, 0.065, 0.095)


def rgb(text):
    return tuple(int(text[i:i + 2], 16) / 255 for i in (0, 2, 4))


def dots(cell=11.0, angle=0.42):
    """The printer's screen: 0 to 1 over each dot."""
    u, v = X * np.cos(angle) + Y * np.sin(angle), -X * np.sin(angle) + Y * np.cos(angle)
    return 0.5 + 0.25 * (np.cos(2 * np.pi * u / cell) + np.cos(2 * np.pi * v / cell))


SCREEN = dots()


def noise(size, seed):
    own = np.random.default_rng(seed)
    x = gaussian_filter(own.standard_normal((BIG[1], BIG[0])), size, mode='wrap')
    return x / x.std()


class Print:
    def __init__(self, ground):
        self.c = np.ones((BIG[1], BIG[0], 3)) * ground

    def lay(self, cover, ink):
        cover = np.clip(cover, 0, 1)[..., None]
        self.c = self.c * (1 - cover) + np.asarray(ink) * cover

    def tone(self, much, ink):
        """Ink in dots, the bigger the more of it there is."""
        self.lay(np.clip((np.clip(much, 0, 1) * 1.16 - 0.08 - SCREEN) * 5 + 0.5, 0, 1), ink)

    def drawn(self, draw, ink):
        """What {draw} paints white on black."""
        image = Image.new('L', BIG)
        draw(ImageDraw.Draw(image))
        self.lay(np.asarray(image) / 255.0, ink)

    def words(self, text, font, size, at, ink, shade=None, off=7, squeeze=None, track=0):
        """{at}: its middle. A second ink lies a little beside the first."""
        font = ImageFont.truetype(f'{FONTS}/{font}', size * MORE)
        probe = ImageDraw.Draw(Image.new('L', (8, 8)))
        wide = probe.textlength(text, font=font)
        limit = (squeeze or 330) * MORE
        if wide > limit:
            font = font.font_variant(size=int(size * MORE * limit / wide))
        place = (at[0] * MORE, at[1] * MORE)
        if shade is not None:
            self.drawn(lambda d: d.text((place[0] + off, place[1] + off), text, 255, font=font, anchor='mm'), shade)
        self.drawn(lambda d: d.text(place, text, 255, font=font, anchor='mm'), ink)

    def figure(self, name, inks, size, at, outline=4.5, glow=None, turn=0):
        """A toy in nothing but {inks}: each point the nearest of them, the screen's dots between two."""
        picture = Image.open(f'{FIGURES}/{name}.png').convert('RGBA').rotate(turn, expand=True)
        box = picture.getbbox()
        picture = picture.crop(box)
        k = size * MORE / picture.height
        picture = picture.resize((round(picture.width * k), round(picture.height * k)), Image.LANCZOS)
        sheet = Image.new('RGBA', BIG)
        sheet.paste(picture, (round(at[0] * MORE - picture.width / 2), round(at[1] * MORE - picture.height)))
        a = np.asarray(sheet) / 255.0
        alpha, colour = a[..., 3], a[..., :3]
        inside = alpha > 0.5
        reach = int(outline * MORE)
        yy, xx = np.mgrid[-reach:reach + 1, -reach:reach + 1]
        self.lay(gaussian_filter(binary_dilation(inside, np.hypot(xx, yy) <= reach).astype(float), 0.8), glow or CREAM)
        reach = int(1.2 * MORE)
        yy, xx = np.mgrid[-reach:reach + 1, -reach:reach + 1]
        self.lay(gaussian_filter(binary_dilation(inside, np.hypot(xx, yy) <= reach).astype(float), 0.7), INK)
        inks = np.asarray(inks)
        light = colour + (0.5 - SCREEN[..., None]) * 0.36
        weights = np.array([0.8, 1.1, 0.6])
        far = ((light[..., None, :] - inks) ** 2 * weights).sum(-1)
        flat = inks[np.argmin(far, -1)]
        # the inks lie a hair beside the black
        flat = np.stack([shift(flat[..., i], (3, -3), order=0, mode='nearest') for i in range(3)], -1)
        cover = gaussian_filter(inside.astype(float), 0.7)
        self.lay(cover, flat)
        # the dark, and the lines where the picture changes much
        grey = gaussian_filter(colour @ np.array([0.3, 0.6, 0.1]), 1.6)
        gy, gx = np.gradient(grey)
        lines = np.clip((np.hypot(gx, gy) - 0.040) * 34, 0, 1)
        dark = np.clip((0.15 - grey) * 30, 0, 1)
        self.lay(np.maximum(lines, dark) * cover, INK)

    def keep(self, name, seed):
        # paper: a pale edge that is not quite straight, ink that did not take everywhere, two folds
        edge = 11 * MORE
        wave = 2.0 * noise(20, seed) + 0.8 * noise(4, seed + 1)
        rim = np.minimum(np.minimum(X, BIG[0] - X), np.minimum(Y, BIG[1] - Y)) + wave
        self.lay(np.clip((edge - rim) / 1.5, 0, 1), CREAM)
        gone = np.clip((noise(1.2, seed + 2) + 0.5 * noise(30, seed + 3) - 2.75) * 2, 0, 1)
        self.lay(gone * 0.75, CREAM)
        for at, line in ((BIG[1] * 0.5, Y), (BIG[0] * 0.5, X)):
            off = np.abs(line - at + 0.6 * noise(16, seed + 4))
            self.lay(np.exp(-off * off / 3) * 0.34 * np.clip(0.6 + 0.5 * noise(9, seed + 5), 0, 1), CREAM)
            self.c *= (1 - 0.07 * np.exp(-((line - at - 9) / 12) ** 2))[..., None]
        self.c *= (1 + 0.022 * noise(1.0, seed + 6))[..., None]
        self.c *= (1 - 0.10 * np.clip(noise(90, seed + 7), 0, 2) * np.clip(1 - rim / 150, 0, 1))[..., None]
        out = np.clip(self.c, 0, 1).reshape(H, MORE, W, MORE, 3).mean((1, 3))
        path = f'{OUT}/{name}.png'
        os.makedirs(os.path.dirname(path), exist_ok=True)
        Image.fromarray((out[..., :3] * 255 + 0.5).astype(np.uint8)).save(path)
        print(name)


def rays(x, y, count, turn=0.0):
    a = np.arctan2(Y - y * MORE, X - x * MORE) / (2 * np.pi) * count + turn
    return np.clip((np.abs((a % 1) - 0.5) - 0.25) * 60 + 0.5, 0, 1)


def disc(x, y, r):
    return np.clip((r * MORE - np.hypot(X - x * MORE, Y - y * MORE)) / 1.5 + 0.5, 0, 1)


def star(x, y, r, turn=0.0):
    return [((x + (r if i % 2 == 0 else r * 0.48) * np.sin(np.pi * i / 5 + turn)) * MORE, (y - (r if i % 2 == 0 else r * 0.48) * np.cos(np.pi * i / 5 + turn)) * MORE) for i in range(10)]


def cinder():
    p = Print(rgb('2a0d16'))
    p.lay(rays(192, 250, 24), rgb('4a1220'))
    p.tone(np.clip(1.15 - np.hypot(X - 192 * MORE, Y - 250 * MORE) / (205 * MORE), 0, 1), rgb('e2481a'))
    p.tone(np.clip(1.0 - np.hypot(X - 192 * MORE, Y - 250 * MORE) / (130 * MORE), 0, 1), rgb('ffc136'))

    def flames(d, high, seed):
        own = np.random.default_rng(seed)
        points = [(0, BIG[1])]
        for i in range(13):
            x = i * W / 12
            points += [((x - 9) * MORE, (H - 100 - high * 0.35) * MORE), (x * MORE + own.uniform(-8, 8) * MORE, (H - 100 - high * own.uniform(0.7, 1.15)) * MORE), ((x + 9) * MORE, (H - 100 - high * 0.35) * MORE)]
        d.polygon(points + [(BIG[0], BIG[1])], 255)
    p.drawn(lambda d: flames(d, 95, 1), rgb('b3240f'))
    p.figure('dragon', [rgb(c) for c in ('2b2436', '6d6680', 'a9a2ba', 'ff7a2a', 'ffd27a', 'f8ecd2')], 218, (192, 392))
    p.drawn(lambda d: flames(d, 58, 2), rgb('ff7a1e'))
    p.drawn(lambda d: d.rectangle([0, 398 * MORE, BIG[0], BIG[1]], 255), INK)
    p.words('CINDERFALL', FACES['bungee'], 62, (192, 434), rgb('ffc136'), rgb('d9330f'), squeeze=330)
    p.words('ONE DRAGON. NO REFUNDS.', FACES['round'], 20, (192, 474), CREAM, squeeze=300)
    p.keep('poster_cinder', 3)


def check():
    p = Print(rgb('1d6b72'))
    p.lay(rays(192, 235, 28), rgb('268089'))
    # a board that runs to where one looks
    horizon = 300 * MORE
    v = np.maximum(Y - horizon, 1e-3) / MORE
    deep, across = 900 / v, (X / MORE - 192) * 14 / v
    board = (np.floor(deep / 1.6) + np.floor(across / 1.6)) % 2
    p.lay((Y > horizon).astype(float), rgb('f3e3bd'))
    p.lay(np.where(Y > horizon, board, 0), INK)
    p.lay(disc(192, 205, 142), CREAM)
    p.lay(disc(192, 205, 134), rgb('e8542f'))
    p.tone(np.clip((Y / MORE - 140) / 260, 0, 1) * disc(192, 205, 134), rgb('a8321c'))
    p.figure('knight', [rgb(c) for c in ('2c3f7a', '4f74c8', 'dcd6c4', 'fff6e0', 'd23a3a', 'e0a93a')], 330, (192, 396))
    p.drawn(lambda d: d.rectangle([0, 398 * MORE, BIG[0], BIG[1]], 255), INK)
    p.words('CHECKMATE', FACES['bungee'], 58, (192, 434), CREAM, rgb('e8542f'), squeeze=326)
    p.words('THE HORSE KNOWS WHAT IT DID', FACES['round'], 20, (192, 474), rgb('8fd0c8'), squeeze=300)
    p.keep('poster_check', 14)


def side_up():
    p = Print(rgb('f0b21f'))
    stripes = ((X + Y) / (34 * MORE)) % 2 < 1
    p.lay(stripes.astype(float) * ((X / MORE < 34) | (X / MORE > W - 34)), INK)
    p.lay(disc(192, 212, 150), CREAM)
    p.lay(disc(192, 212, 141), rgb('d6402b'))
    p.lay(rays(192, 212, 18) * disc(192, 212, 141), rgb('e9573c'))
    p.figure('vase', [rgb(c) for c in ('17306e', '4a78cf', 'c9d8f0', 'ffffff', 'e0a93a', 'f08a4a')], 285, (192, 352), turn=180)
    for x in (56, 328):
        p.drawn(lambda d, x=x: d.polygon([(a * MORE, b * MORE) for a, b in ((x - 11, 330), (x + 11, 330), (x + 11, 292), (x + 27, 292), (x, 262), (x - 27, 292), (x - 11, 292))], 255), INK)
    p.drawn(lambda d: d.rectangle([0, 398 * MORE, BIG[0], BIG[1]], 255), INK)
    p.words('THIS SIDE UP', FACES['bungee'], 58, (192, 434), rgb('f0b21f'), rgb('d6402b'), squeeze=326)
    p.words('NO, THIS SIDE', FACES['round'], 21, (192, 474), CREAM, squeeze=300)
    p.keep('poster_side', 25)


cinder()
check()
side_up()
