"""python posters.py <figures folder> <fonts folder> <assets folder>: a poster for each song, as if printed with five inks and a
screen of dots, from the figures that figures.py has made."""
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont
from scipy.ndimage import binary_dilation, gaussian_filter, shift

W, H, MORE = 384, 512, 3
BIG = (W * MORE, H * MORE)
FIGURES, FONTS, ASSETS = sys.argv[1:4]
Y, X = np.mgrid[0:BIG[1], 0:BIG[0]].astype(float)
rng = np.random.default_rng(5)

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

    def figure(self, name, inks, size, at, outline=4.5, glow=None):
        """One of the band in nothing but {inks}: each point the nearest of them, the screen's dots between two."""
        picture = Image.open(f'{FIGURES}/{name}.png').convert('RGBA')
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
        # its corners are pinned up elsewhere: here it is only cut out
        cut = np.clip(rim - 4, 0, 1)
        out = np.dstack([np.clip(self.c, 0, 1), cut])
        out = out.reshape(H, MORE, W, MORE, 4).mean((1, 3))
        path = f'{ASSETS}/textures/gui/{name}.png'
        os.makedirs(os.path.dirname(path), exist_ok=True)
        Image.fromarray((out * 255 + 0.5).astype(np.uint8), 'RGBA').save(path, optimize=True)
        print(name)


def rays(x, y, count, turn=0.0):
    a = np.arctan2(Y - y * MORE, X - x * MORE) / (2 * np.pi) * count + turn
    return np.clip((np.abs((a % 1) - 0.5) - 0.25) * 60 + 0.5, 0, 1)


def disc(x, y, r):
    return np.clip((r * MORE - np.hypot(X - x * MORE, Y - y * MORE)) / 1.5 + 0.5, 0, 1)


def reed(d, x, foot, high, lean, wide, head):
    points = [((x + lean * (t / 12) ** 2) * MORE, (foot - high * t / 12) * MORE) for t in range(13)]
    for i in range(12):
        d.line([points[i], points[i + 1]], 255, max(2, int(wide * MORE * (1 - i / 14))))
    if head:
        (x0, y0), (x1, y1) = points[-4], points[-1]
        for t in np.linspace(0, 1, 20):
            cx, cy, r = x0 + (x1 - x0) * t, y0 + (y1 - y0) * t, 3.4 * MORE
            d.ellipse([cx - r, cy - r, cx + r, cy + r], 255)


def swamp_shuffle():
    green, deep, orange, red = rgb('1F6F5C'), rgb('0F3D3A'), rgb('F29A3F'), rgb('D8432F')
    p = Print(green)
    p.lay(rays(192, 250, 22), rgb('2A8468'))
    p.tone(np.clip((Y / BIG[1] - 0.45) * 1.7, 0, 0.9), deep)
    p.lay(disc(192, 236, 150), CREAM)
    p.lay(disc(192, 236, 142), orange)
    p.tone(np.clip(((Y / MORE - 200) / 190), 0, 1) * disc(192, 236, 142), red)
    # the water, and the moon in it
    for i in range(9):
        y = 372 + 12 * i
        band = np.clip((2.6 - np.abs(Y / MORE - y - 2.2 * np.sin(X / MORE / 17 + i * 1.7))) * MORE, 0, 1)
        p.lay(band * (np.abs(X / MORE - 192) < 170 - 9 * i + 20 * np.sin(i * 5.0)), orange if i % 2 else rgb('2A8468'))
    draw = np.random.default_rng(3)

    def reeds(d):
        for x in (18, 30, 44, 56, 70, 318, 330, 342, 356, 368):
            reed(d, x, 520, draw.uniform(170, 300), draw.uniform(-14, 14), 3.2, draw.random() < 0.6)
    p.drawn(reeds, INK)
    p.figure('snap', [CREAM, orange, red, rgb('4FA35B'), rgb('1F6F5C'), rgb('A8CF6A'), INK, rgb('F7D489')], 372, (192, 440))
    p.lay(np.clip((Y / MORE - 408 - 3 * np.sin(X / MORE / 23)) * 2, 0, 1), INK)
    p.words('SWAMP', 'rye_Rye-Regular.ttf', 60, (192, 436), CREAM, red, 9)
    p.words('SHUFFLE', 'rye_Rye-Regular.ttf', 31, (192, 480), orange)
    p.keep('swamp_shuffle', 40)


def crypt_disco():
    night, violet, pink, blue = rgb('2B1450'), rgb('5A2A9C'), rgb('F2479A'), rgb('39D0E6')
    p = Print(night)
    p.lay(rays(192, 84, 26, 0.5) * np.clip(1.35 - np.hypot(X / MORE - 192, Y / MORE - 84) / 420, 0, 1), violet)
    p.tone(np.clip(0.95 - np.hypot(X / MORE - 192, Y / MORE - 84) / 210, 0, 0.85), pink)
    # the ball
    r = np.hypot(X / MORE - 192, Y / MORE - 78) / 52
    with np.errstate(invalid='ignore'):
        up = np.arcsin(np.clip((Y / MORE - 78) / 52, -1, 1))
        round_ = np.arcsin(np.clip((X / MORE - 192) / 52 / np.maximum(np.cos(up), 0.05), -1, 1))
    row, col = np.floor(up * 5.6), np.floor(round_ * 5.6 + 0.5)
    glint = (np.sin(row * 12.9 + col * 78.2) * 43758.5) % 1
    tile = (np.abs((up * 5.6) % 1 - 0.5) < 0.42) & (np.abs((round_ * 5.6 + 0.5) % 1 - 0.5) < 0.42)
    ball = np.clip((1 - r) * 60, 0, 1)
    p.lay(np.clip((1.10 - r) * 60, 0, 1), INK)
    p.lay(ball * tile * (glint > 0.72), CREAM)
    p.lay(ball * tile * ((glint > 0.40) & (glint <= 0.72)), blue)
    p.lay(ball * tile * ((glint > 0.16) & (glint <= 0.40)), pink)
    p.lay(ball * tile * (glint <= 0.16), violet)
    p.lay(np.clip((1.6 - np.abs(X / MORE - 192)) * 3, 0, 1) * (Y / MORE < 27), INK)
    draw = np.random.default_rng(8)

    def spots(d):
        for _ in range(46):
            a, far = draw.uniform(0, 2 * np.pi), draw.uniform(80, 330)
            x, y, s = (192 + far * np.cos(a)) * MORE, (84 + far * np.sin(a)) * MORE, (2.5 + far / 60) * MORE
            d.polygon([(x - s * np.sin(a), y + s * np.cos(a)), (x + 1.6 * s * np.cos(a), y + 1.6 * s * np.sin(a)), (x + s * np.sin(a), y - s * np.cos(a)), (x - 1.6 * s * np.cos(a), y - 1.6 * s * np.sin(a))], 255)
    p.drawn(spots, blue)

    def stones(d):
        for x, y, w, h, cross in ((42, 408, 54, 88, 0), (338, 404, 60, 96, 0), (96, 414, 40, 58, 1), (290, 414, 38, 62, 1)):
            if cross:
                d.rectangle([(x - 6) * MORE, (y - h) * MORE, (x + 6) * MORE, y * MORE], 255)
                d.rectangle([(x - 20) * MORE, (y - h * 0.76) * MORE, (x + 20) * MORE, (y - h * 0.76 + 12) * MORE], 255)
            else:
                d.rectangle([(x - w / 2) * MORE, (y - h + w / 2) * MORE, (x + w / 2) * MORE, y * MORE], 255)
                d.ellipse([(x - w / 2) * MORE, (y - h) * MORE, (x + w / 2) * MORE, (y - h + w) * MORE], 255)
    p.drawn(stones, INK)
    p.figure('jack', [CREAM, rgb('FF9A2E'), pink, blue, violet, rgb('2C8FA8'), INK, rgb('E4611E')], 338, (196, 432))
    p.lay(np.clip((Y / MORE - 402 - 5 * np.sin(X / MORE / 37 + 1)) * 2, 0, 1), INK)
    p.words('CRYPT', 'creepster_Creepster-Regular.ttf', 72, (192, 431), CREAM, pink, 9)
    p.words('DISCO', 'monoton_Monoton-Regular.ttf', 33, (192, 482), blue)
    p.keep('crypt_disco', 60)


def thunder_parade():
    red, dark, gold, blue = rgb('C62F22'), rgb('5E1418'), rgb('F7BE3B'), rgb('3E62B8')
    p = Print(red)
    p.lay(rays(192, 300, 18, 0.2), rgb('DE4A2C'))
    p.tone(np.clip(1.05 - Y / MORE / 230, 0, 0.95), dark)
    # clouds
    draw = np.random.default_rng(11)

    def clouds(d, grow):
        own = np.random.default_rng(11)
        for x in range(-10, 400, 26):
            r = (own.uniform(30, 52) + grow) * MORE
            y = own.uniform(18, 46) * MORE
            d.ellipse([x * MORE - r, y - r, x * MORE + r, y + r], 255)
    p.drawn(lambda d: clouds(d, 5), CREAM)
    p.drawn(lambda d: clouds(d, 0), INK)
    p.tone(np.clip(0.62 - Y / MORE / 150, 0, 1), rgb('4A3350'))

    def bolt(d, x, y, s, flip, grow):
        shape = [(0, 0), (34, 0), (16, 70), (44, 70), (-26, 214), (-4, 108), (-30, 108)]
        points = [((x + flip * px * s) * MORE, (y + py * s) * MORE) for px, py in shape]
        d.polygon(points, 255)
        if grow:
            d.line(points + points[:2], 255, grow * MORE, joint='curve')
    for x, y, s, f in ((66, 64, 1.12, 1), (322, 58, 1.22, -1), (196, 48, 0.52, 1)):
        p.drawn(lambda d: bolt(d, x, y, s, f, 9), INK)
        p.drawn(lambda d: bolt(d, x, y, s, f, 4), CREAM)
        p.drawn(lambda d: bolt(d, x, y, s, f, 0), gold)
    p.figure('boom', [CREAM, red, gold, blue, rgb('8FB6E8'), rgb('6A4B8E'), INK, rgb('C9A06A')], 318, (192, 432))
    p.lay(np.clip((Y / MORE - 404 + 6 * np.abs(((X / MORE / 24) % 1) - 0.5)) * 2, 0, 1), INK)
    p.words('THUNDER', 'metalmania_MetalMania-Regular.ttf', 72, (192, 434), gold, red, 9)
    p.words('PARADE', 'metalmania_MetalMania-Regular.ttf', 34, (192, 482), CREAM)
    p.keep('thunder_parade', 80)


if __name__ == '__main__':
    for make in (swamp_shuffle, crypt_disco, thunder_parade):
        if len(sys.argv) < 5 or make.__name__ in sys.argv[4:]:
            make()
