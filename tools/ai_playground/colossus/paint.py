"""Pictures that repeat, for the giant and its valley: stone, wood, rope, lacquer, paper, grass, earth, moss, and leaves.

    python tools/ai_playground/colossus/paint.py [name ...]

The strip of paper wants Ma Shan Zheng (SIL Open Font License) in the folder that COLOSSUS_FONTS names.

Of each stuff there are two: its colours, and its relief (which way it leans in red and green, how high it is in blue,
how rough in alpha).
"""
import math
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', '..', 'src', 'main', 'resources_ai_playground', 'assets', 'es_examples_colossus', 'textures', 'world')
N = 1024


# ---- noise that repeats

def fog(size, seed, slope=1.8, least=1, most=1e9, stretch=(1, 1)):
    """From 0 to 1; slope says how much finer things weigh less, least and most how many waves fit the picture."""
    rng = np.random.default_rng(seed)
    fy, fx = np.meshgrid(np.fft.fftfreq(size) * size * stretch[1], np.fft.fftfreq(size) * size * stretch[0], indexing='ij')
    f = np.hypot(fx, fy)
    power = np.where((f >= least) & (f <= most), np.maximum(f, 1e-6) ** -slope, 0)
    wave = np.fft.ifft2(np.fft.fft2(rng.normal(size=(size, size))) * power).real
    order = (wave - wave.mean()) / wave.std()
    return np.clip(0.5 + order * 0.22, 0, 1)


def cells(size, count, seed, warp=None, stretch=1.0):
    """(how far to the nearest seed, to the second, which one), in the size of a cell."""
    rng = np.random.default_rng(seed)
    at = rng.uniform(0, 1, (count, count, 2))
    y, x = np.meshgrid(np.arange(size), np.arange(size), indexing='ij')
    px, py = x / size * count, y / size * count
    if warp is not None:
        px, py = px + warp[0], py + warp[1]
    ix, iy = np.floor(px).astype(int), np.floor(py).astype(int)
    first, second, which = np.full((size, size), 9.0), np.full((size, size), 9.0), np.zeros((size, size), int)
    for dy in (-1, 0, 1):
        for dx in (-1, 0, 1):
            cx, cy = (ix + dx) % count, (iy + dy) % count
            qx = ix + dx + at[cy, cx, 0] - px
            qy = (iy + dy + at[cy, cx, 1] - py) * stretch
            d = np.hypot(qx, qy)
            near = d < first
            second = np.where(near, first, np.minimum(second, d))
            which = np.where(near, cy * count + cx, which)
            first = np.where(near, d, first)
    return first, second, which


def step(low, high, x):
    t = np.clip((x - low) / (high - low), 0, 1)
    return t * t * (3 - 2 * t)


def mix(a, b, t):
    return np.asarray(a, float) + (np.asarray(b, float) - np.asarray(a, float)) * t[..., None]


def hue(*rgb):
    return np.array(rgb, float) / 255


def blur(x, r):
    size = x.shape[0]
    f = np.fft.fftfreq(size)
    g = np.exp(-2 * (math.pi * r) ** 2 * (f[:, None] ** 2 + f[None] ** 2))
    return np.fft.ifft2(np.fft.fft2(x) * g).real


def save(name, colour, high, rough, steep, size=N, relief_size=512):
    """Both pictures, made smaller where there is little to see in them."""
    os.makedirs(OUT, exist_ok=True)
    dx = (np.roll(high, -1, 1) - np.roll(high, 1, 1)) * steep
    dy = (np.roll(high, -1, 0) - np.roll(high, 1, 0)) * steep
    long_ = np.sqrt(1 + dx * dx + dy * dy)
    # the picture's v runs down: green is how much it leans to where v grows less
    relief = np.stack([0.5 - 0.5 * dx / long_, 0.5 + 0.5 * dy / long_, np.clip(high, 0, 1), np.clip(rough, 0, 1)], -1)
    write(name, np.clip(colour, 0, 1), size)
    write(name + '_relief', relief, relief_size)
    print('painted', name)


def write(name, picture, size):
    share = picture.shape[0] // size
    if share > 1:
        picture = picture.reshape(size, share, size, share, -1).mean((1, 3))
    Image.fromarray((picture * 255 + 0.5).astype(np.uint8)).save(os.path.join(OUT, name + '.png'), optimize=True)


# ---- stuffs

def stone():
    """Four blocks across: old granite, weathered, with lichen."""
    big, mid, fine = fog(N, 1, 2.0, 1, 40), fog(N, 2, 1.5, 4, 200), fog(N, 3, 0.7, 30, 400)
    w = (fog(N, 4, 1.8, 2, 60) - 0.5) * 1.6, (fog(N, 5, 1.8, 2, 60) - 0.5) * 1.6
    a, b, which = cells(N, 5, 6, w)
    crack = 1 - step(0.0, 0.035, b - a)
    crack *= step(0.42, 0.62, fog(N, 7, 1.6, 1, 12))
    pits, _, _ = cells(N, 60, 8)
    pit = step(0.30, 0.05, pits) * step(0.55, 0.75, fog(N, 9, 1.5, 3, 60))
    chips = np.random.default_rng(10).uniform(0, 1, 25)[which]
    layer = fog(N, 11, 1.7, 2, 90, stretch=(0.25, 1.0))
    high = 0.50 + 0.42 * (big - 0.5) + 0.36 * (mid - 0.5) + 0.12 * (fine - 0.5) + 0.12 * (chips - 0.5) * 0.6 + 0.12 * (layer - 0.5) - 0.34 * blur(crack, 0.7) - 0.18 * pit
    colour = mix(hue(118, 112, 104), hue(172, 164, 148), step(0.25, 0.8, mid * 0.6 + big * 0.4))
    colour = mix(colour, hue(142, 122, 98), 0.5 * step(0.5, 0.85, fog(N, 12, 1.8, 2, 30)))
    colour *= (0.86 + 0.28 * fine)[..., None]
    colour = mix(colour, hue(66, 62, 56), 0.75 * np.clip(blur(crack, 1.0) * 1.5, 0, 1))
    colour = mix(colour, hue(84, 78, 70), 0.6 * pit)
    # lichen in round spots, pale and yellow
    for count, seed, dye, much in ((9, 20, hue(196, 200, 176), 0.42), (13, 21, hue(172, 156, 84), 0.15), (22, 22, hue(204, 202, 190), 0.22)):
        d, _, k = cells(N, count, seed, ((fog(N, seed + 30, 1.4, 6, 120) - 0.5) * 1.0, (fog(N, seed + 40, 1.4, 6, 120) - 0.5) * 1.0))
        there = np.random.default_rng(seed).uniform(0, 1, count * count)[k]
        spot = step(0.42, 0.30, d) * (there < much) * step(0.30, 0.55, fog(N, seed + 50, 1.0, 20, 300))
        colour = mix(colour, dye, 0.62 * spot)
        high = high + 0.03 * spot
    streak = fog(N, 13, 1.5, 2, 120, stretch=(1.0, 0.12))
    colour *= (1 - 0.26 * step(0.55, 0.9, streak))[..., None]
    save('stone', colour, high, 0.80 + 0.16 * (fine - 0.5) - 0.06 * big, 7, relief_size=N)


def wood():
    """Four blocks across: grey planks' grain, and bark for roots."""
    grain = fog(N, 31, 1.35, 1, 400, stretch=(1.0, 0.07))
    knots, _, _ = cells(N, 6, 32)
    warp = fog(N, 33, 2.0, 1, 12)
    lines = 0.5 + 0.5 * np.sin((grain * 7 + warp * 5 + 2.2 * step(0.6, 0.0, knots)) * 2 * math.pi)
    fine = fog(N, 34, 0.9, 20, 500, stretch=(1.0, 0.05))
    split = step(0.70, 0.86, fog(N, 35, 1.2, 8, 300, stretch=(1.0, 0.04)))
    colour = mix(hue(92, 72, 54), hue(150, 124, 96), 0.55 * lines + 0.45 * grain)
    colour *= (0.82 + 0.36 * fine)[..., None]
    colour = mix(colour, hue(42, 32, 24), 0.8 * split)
    save('wood', colour, 0.5 + 0.22 * (lines - 0.5) + 0.3 * (fine - 0.5) - 0.42 * split, 0.84 + 0 * fine, 6, 512)


def rope():
    """Straw laid side by side, one block across."""
    y, x = np.meshgrid(np.arange(N) / N, np.arange(N) / N, indexing='ij')
    lean = fog(N, 41, 1.8, 1, 10) - 0.5
    u = x * 64 + lean * 5 + y * 8
    k = np.floor(u).astype(int) % 64
    f = u - np.floor(u)
    own = np.random.default_rng(42).uniform(0, 1, (64, 8))
    seg = own[k, (np.floor(y * 8 + own[k, 0] * 8).astype(int)) % 8]
    round_ = np.sqrt(np.clip(1 - (2 * f - 1) ** 2, 0, 1))
    fine = fog(N, 43, 1.0, 10, 400, stretch=(1.0, 0.06))
    colour = mix(hue(150, 116, 58), hue(232, 204, 138), 0.25 + 0.55 * seg + 0.2 * (fine - 0.5))
    colour *= (0.42 + 0.58 * round_)[..., None]
    save('rope', colour, 0.25 + 0.55 * round_ + 0.2 * (seg - 0.5), 0.86 + 0 * f, 3.5, 512)


def red():
    """Lacquer that has come off here and there."""
    wear = fog(N, 51, 1.6, 2, 200) * 0.75 + 0.25 * fog(N, 52, 1.2, 3, 300, stretch=(1.0, 0.08))
    off = step(0.585, 0.63, wear)
    fine = fog(N, 53, 0.9, 20, 500, stretch=(1.0, 0.06))
    tone = fog(N, 54, 1.8, 1, 30)
    colour = mix(hue(158, 34, 20), hue(206, 58, 32), tone)
    colour *= (0.9 + 0.2 * fine)[..., None]
    colour = mix(colour, mix(hue(98, 78, 60), hue(146, 122, 98), fine), off)
    edge = step(0.55, 0.585, wear) * (1 - off)
    colour = mix(colour, hue(98, 20, 14), 0.6 * edge)
    save('red', colour, 0.55 - 0.16 * off + 0.10 * (fine - 0.5) * (0.3 + off), 0.42 + 0.42 * off, 6, 512)


def paper():
    fibre = fog(512, 61, 1.0, 4, 200, stretch=(1.0, 0.3))
    write('paper', mix(hue(226, 222, 206), hue(250, 248, 240), fibre), 512)
    print('painted paper')


def bronze():
    """Two blocks across: old mirror bronze, brown where hands were, green in what lies deep."""
    big, mid, fine = fog(N, 101, 1.9, 1, 30), fog(N, 102, 1.4, 5, 200), fog(N, 103, 0.8, 30, 500)
    colour = mix(hue(122, 88, 52), hue(196, 154, 92), 0.6 * mid + 0.4 * big)
    colour *= (0.86 + 0.28 * fine)[..., None]
    green = step(0.60, 0.72, 0.6 * mid + 0.4 * fog(N, 104, 1.6, 2, 60))
    colour = mix(colour, mix(hue(62, 104, 84), hue(122, 158, 128), fine), 0.8 * green)
    scratch = step(0.78, 0.90, fog(N, 105, 1.1, 10, 400, stretch=(0.06, 1.0)))
    colour = mix(colour, hue(224, 190, 128), 0.35 * scratch * (1 - green))
    save('bronze', colour, 0.5 + 0.10 * (mid - 0.5) + 0.12 * green + 0.05 * (fine - 0.5) - 0.06 * scratch, 0.40 + 0.42 * green + 0.10 * (mid - 0.5), 5, 512)


def steel():
    """Two blocks across: laid and folded, with the cloud of its edge."""
    grain, fine = fog(N, 111, 1.5, 3, 300, stretch=(0.10, 1.0)), fog(N, 112, 0.8, 30, 500, stretch=(0.2, 1.0))
    lines = 0.5 + 0.5 * np.sin(grain * 40)
    colour = mix(hue(168, 172, 178), hue(226, 230, 234), 0.45 * lines + 0.35 * fine)
    save('steel', colour, 0.5 + 0.03 * (lines - 0.5), 0.26 + 0.10 * lines, 2, 512, 256)


def charm(fonts):
    """A strip of paper that is to hold something shut."""
    wide, high = 256, 1024
    fibre = fog(1024, 121, 1.0, 4, 300, stretch=(1.0, 0.3))[:, :wide]
    old = fog(1024, 122, 1.7, 2, 40)[:, 300:300 + wide]
    paper_ = Image.fromarray((mix(hue(206, 178, 112), hue(236, 214, 152), fibre * 0.6 + old * 0.4) * 255).astype(np.uint8)).convert('RGBA')
    ink = Image.new('RGBA', (wide, high), (0, 0, 0, 0))
    d = ImageDraw.Draw(ink)
    font = lambda size: ImageFont.truetype(os.path.join(fonts, 'MaShanZheng-Regular.ttf'), size)
    black, red_ = (28, 18, 16, 236), (170, 26, 18, 235)
    d.text((wide / 2, 118), '敕', font=font(150), fill=red_, anchor='mm')
    for i, sign in enumerate('镇山不寐'):
        d.text((wide / 2, 300 + 168 * i), sign, font=font(182), fill=black, anchor='mm')
    d.line([(22, 22), (wide - 22, 22), (wide - 22, high - 22), (22, high - 22), (22, 22)], fill=red_, width=7)
    d.rectangle([wide / 2 - 52, high - 118, wide / 2 + 52, high - 40], outline=red_, width=8)
    dry = Image.fromarray((step(0.30, 0.44, fog(1024, 123, 0.9, 20, 400)[:, :wide]) * 255).astype(np.uint8))
    ink.putalpha(Image.fromarray((np.asarray(ink.getchannel('A')).astype(float) * np.asarray(dry) / 255).astype(np.uint8)))
    paper_.alpha_composite(ink)
    paper_.convert('RGB').save(os.path.join(OUT, 'charm.png'), optimize=True)
    print('painted charm')


def board():
    """What the shaders read in the editor, where nobody writes it."""
    Image.new('RGBA', (80, 1), (0, 0, 0, 0)).save(os.path.join(OUT, 'board.png'))


def meadow():
    """Six blocks across: short grass, seen from above, blade over blade."""
    big, turn = 2 * N, fog(N, 72, 2.0, 1, 10)
    tone, dry = fog(N, 73, 1.9, 1, 14), fog(N, 74, 1.8, 2, 20)
    rng = np.random.default_rng(71)
    colour, height = Image.new('RGB', (big, big), (44, 60, 24)), Image.new('L', (big, big), 20)
    paint_, raise_ = ImageDraw.Draw(colour), ImageDraw.Draw(height)
    count = 62000
    for i in range(count):
        late = i / count
        x, y = rng.uniform(0, big, 2)
        cx, cy = int(x) // 2, int(y) // 2
        a = turn[cy, cx] * 9.0 + rng.normal(0, 1.1)
        long_, wide = rng.uniform(26, 64), rng.uniform(2.4, 4.6)
        bow = rng.normal(0, 0.5)
        t = np.linspace(0, 1, 4)
        px = x + np.cumsum(np.concatenate([[0], np.cos(a + bow * t[1:])])) * long_ / 3
        py = y + np.cumsum(np.concatenate([[0], np.sin(a + bow * t[1:])])) * long_ / 3
        nx, ny = -math.sin(a), math.cos(a)
        w = wide * np.array([0.7, 1.0, 0.75, 0.1])
        dye = hue(74, 100, 34) + (hue(134, 160, 58) - hue(74, 100, 34)) * np.clip(tone[cy, cx] * 0.9 + rng.uniform(-0.35, 0.45), 0, 1)
        if rng.uniform() < 0.05 + 0.35 * max(0.0, dry[cy, cx] - 0.55):
            dye = hue(166, 154, 88) * rng.uniform(0.8, 1.05)
        for k in range(3):
            shade = (0.42 + 0.36 * late) * (0.72 + 0.26 * k)
            quad = [(px[k] + nx * w[k], py[k] + ny * w[k]), (px[k + 1] + nx * w[k + 1], py[k + 1] + ny * w[k + 1]),
                    (px[k + 1] - nx * w[k + 1], py[k + 1] - ny * w[k + 1]), (px[k] - nx * w[k], py[k] - ny * w[k])]
            fill, up = tuple(int(c * 255 * min(shade * 1.35, 1.1)) if c * shade * 1.35 < 1 else 255 for c in dye), int(40 + 190 * late * (0.62 + 0.19 * k))
            for dx in (-big, 0, big):
                for dy in (-big, 0, big):
                    if -70 < x + dx < big + 70 and -70 < y + dy < big + 70:
                        q = [(u + dx, v + dy) for u, v in quad]
                        paint_.polygon(q, fill=fill)
                        raise_.polygon(q, fill=up)
    half = lambda im: np.asarray(im.resize((N, N), Image.LANCZOS)).astype(float) / 255
    colour, height = half(colour), half(height)
    d, _, k3 = cells(N, 14, 76)
    there = np.random.default_rng(77).uniform(0, 1, 196)[k3]
    petals = step(0.080, 0.055, d) * (there < 0.10)
    colour = mix(colour, hue(236, 234, 222), petals)
    colour = mix(colour, hue(226, 176, 48), step(0.033, 0.018, d) * (there < 0.10))
    save('meadow', colour, height, 0.92 + 0 * height, 2.4)


def earth():
    """Six blocks across: trodden ground with pebbles."""
    big, mid, fine = fog(N, 81, 1.9, 1, 40), fog(N, 82, 1.4, 6, 200), fog(N, 83, 0.8, 30, 500)
    w = (fog(N, 84, 1.6, 4, 80) - 0.5) * 0.8, (fog(N, 85, 1.6, 4, 80) - 0.5) * 0.8
    a, b, k = cells(N, 26, 86, w)
    own = np.random.default_rng(87).uniform(0, 1, 26 * 26)[k]
    pebble = step(0.36, 0.22, a) * (own < 0.42)
    colour = mix(hue(96, 74, 50), hue(146, 118, 82), mid * 0.7 + big * 0.3)
    colour *= (0.82 + 0.36 * fine)[..., None]
    colour = mix(colour, mix(hue(124, 118, 106), hue(170, 164, 150), own * 2.2 % 1), pebble)
    high = 0.4 + 0.35 * (mid - 0.5) + 0.16 * (fine - 0.5) + 0.34 * pebble * np.sqrt(np.clip(1 - (a / 0.36) ** 2, 0, 1))
    save('earth', colour, high, 0.9 - 0.14 * pebble, 6)


def clouds():
    """For the sky. Red: heaps of cloud; green: finer ones; blue: what the wind has drawn out."""
    size = 1024
    heaps = 0
    for count, seed, much in ((5, 131, 0.55), (10, 132, 0.28), (21, 133, 0.17)):
        warp = (fog(size, seed + 10, 1.7, 2, 40) - 0.5) * 0.9, (fog(size, seed + 20, 1.7, 2, 40) - 0.5) * 0.9
        a, _, _ = cells(size, count, seed, warp)
        heaps = heaps + much * np.clip(1 - a, 0, 1) ** 0.8
    broad = fog(size, 140, 2.2, 1, 14)
    red = np.clip((heaps - 0.30) * 1.15 * 0.55 + broad * 0.62 - 0.08, 0, 1)
    fine = 0
    for count, seed, much in ((16, 151, 0.5), (34, 152, 0.3), (70, 153, 0.2)):
        warp = (fog(size, seed + 10, 1.5, 4, 90) - 0.5) * 1.1, (fog(size, seed + 20, 1.5, 4, 90) - 0.5) * 1.1
        a, _, _ = cells(size, count, seed, warp)
        fine = fine + much * np.clip(1 - a, 0, 1)
    drawn = np.clip(0.62 * fog(size, 160, 1.5, 6, 260, stretch=(0.30, 1.0)) + 0.38 * fog(size, 161, 1.6, 2, 40), 0, 1)
    write('clouds', np.clip(np.stack([red, fine, drawn], -1), 0, 1), size)
    print('painted clouds')


def fur():
    """One block across. Red: how high a blade stands there; green: which blade it is; blue: a flower; alpha: tufts."""
    size, count = 512, 30
    warp = (fog(size, 91, 1.6, 2, 20) - 0.5) * 1.5, (fog(size, 92, 1.6, 2, 20) - 0.5) * 1.5
    a, _, k = cells(size, count, 93, warp)
    rng = np.random.default_rng(94)
    tall, own = rng.uniform(0.45, 1.0, count * count)[k], rng.uniform(0, 1, count * count)[k]
    clump = fog(size, 95, 1.6, 2, 14)
    high = np.clip((1 - a / 0.62) * 1.25, 0, 1) ** 0.75 * tall * (0.62 + 0.76 * (clump - 0.1))
    d, _, k2 = cells(size, 7, 96)
    there = np.random.default_rng(97).uniform(0, 1, 49)[k2] < 0.35
    flower = step(0.20, 0.15, d) * there
    out = np.stack([np.clip(np.maximum(high, flower * 0.96), 0, 1), own, flower * (0.5 + 0.5 * step(0.07, 0.10, d)), clump], -1)
    Image.fromarray((out * 255 + 0.5).astype(np.uint8), 'RGBA').save(os.path.join(OUT, 'fur.png'), optimize=True)
    print('painted fur')


# ---- leaves

class Leaves:
    """Drawn four times as large as they are wanted, over a ground of their own colour so that no edge turns dark."""

    def __init__(self, cell, seed, many=4):
        self.c, self.many, self.rng = cell, many, np.random.default_rng(seed)
        self.s = 4
        w = cell * self.s
        self.w = w
        self.image = Image.new('RGBA', (w, w), (0, 0, 0, 0))
        self.draw = ImageDraw.Draw(self.image)

    def at(self, x, y):
        """From -1 to 1 across, from 0 at the foot to 1 at the top."""
        return (0.5 + x / 2) * self.w, (1 - y) * self.w

    def blade(self, foot, tip, wide, dye, bow=0.0, dark=0.72):
        (x0, y0), (x1, y1) = foot, tip
        k = 14
        t = np.linspace(0, 1, k)
        x = x0 + (x1 - x0) * t ** (1 + bow)
        y = y0 + (y1 - y0) * t
        w = wide * (1 - t) ** 0.7 * (0.55 + 0.45 * np.minimum(1, t * 4))
        nx, ny = np.gradient(y), -np.gradient(x)
        long_ = np.hypot(nx, ny) + 1e-9
        nx, ny = nx / long_, ny / long_
        left = [self.at(a + n * h, b + m * h / 2) for a, b, n, m, h in zip(x, y, nx, ny, w)]
        right = [self.at(a - n * h, b - m * h / 2) for a, b, n, m, h in zip(x, y, nx, ny, w)]
        middle = [self.at(a, b) for a, b in zip(x, y)]
        for i in range(k - 1):
            shade = dark + (1 - dark) * t[i]
            one = tuple(int(c * shade) for c in dye) + (255,)
            two = tuple(int(min(255, c * shade * 1.18)) for c in dye) + (255,)
            self.draw.polygon([left[i], left[i + 1], middle[i + 1], middle[i]], fill=one)
            self.draw.polygon([middle[i], middle[i + 1], right[i + 1], right[i]], fill=two)

    def leaf(self, x, y, angle, long_, wide, dye, notch=False):
        """A leaf that grows from (x, y) towards angle, in degrees from straight up."""
        a = math.radians(angle)
        ux, uy, vx, vy = math.sin(a), math.cos(a), math.cos(a), -math.sin(a)
        outline = [(0, 0), (0.18, 0.75), (0.42, 1.0), (0.7, 0.72), (1.0, 0)]
        if notch:
            outline = [(0, 0), (-0.10, 0.62), (0.12, 1.0), (0.34, 0.72), (0.5, 0.86), (0.72, 0.42), (1.0, 0)]
        pts = lambda s: [self.at(x + (ux * t * long_ + vx * s * w * wide), y + (uy * t * long_ + vy * s * w * wide) / 2) for t, w in outline]
        shade = self.rng.uniform(0.78, 1.12)
        for s, more in ((-1, 0.86), (1, 1.08)):
            self.draw.polygon(pts(s), fill=tuple(int(np.clip(c * shade * more, 0, 255)) for c in dye) + (255,))
        self.draw.line([self.at(x, y), self.at(x + ux * long_ * 0.9, y + uy * long_ * 0.45)], fill=tuple(int(c * 0.62) for c in dye) + (255,), width=max(1, self.w // 220))

    def stem(self, path, wide, dye):
        self.draw.line([self.at(*p) for p in path], fill=dye + (255,), width=max(1, int(wide * self.w)), joint='curve')

    def flower(self, x, y, r, dye, heart, petals=5):
        turn = self.rng.uniform(0, 360)
        for i in range(petals):
            a = math.radians(turn + i * 360 / petals)
            cx, cy = self.at(x + math.cos(a) * r * 0.55, y + math.sin(a) * r * 0.275)
            rr = r * 0.46 * self.w / 2
            shade = self.rng.uniform(0.9, 1.04)
            self.draw.ellipse([cx - rr, cy - rr, cx + rr, cy + rr], fill=tuple(int(np.clip(c * shade, 0, 255)) for c in dye) + (255,))
        cx, cy = self.at(x, y)
        rr = r * 0.24 * self.w / 2
        self.draw.ellipse([cx - rr, cy - rr, cx + rr, cy + rr], fill=heart + (255,))

    def done(self, ground):
        small = self.image.resize((self.c, self.c), Image.LANCZOS)
        rgba = np.asarray(small).astype(float) / 255
        # colour bled outwards under the edge
        a = rgba[..., 3]
        rgb = rgba[..., :3]
        bled, weight = rgb * a[..., None], a.copy()
        for r in (1, 2, 4, 8, 16):
            f = lambda q: np.asarray(Image.fromarray((np.clip(q, 0, 1) * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(r))).astype(float) / 255
            wide_w = f(weight)
            wide_c = np.stack([f(bled[..., i]) for i in range(3)], -1)
            hole = np.clip(1 - weight * 4, 0, 1)
            fill = wide_c / np.maximum(wide_w, 1e-3)[..., None]
            rgb = np.where((hole > 0.5)[..., None] & (wide_w > 0.01)[..., None], fill, rgb)
            bled, weight = rgb * np.maximum(a, (wide_w > 0.01) * 1.0)[..., None], np.maximum(a, (wide_w > 0.01) * 1.0)
        rgb = np.where((weight < 0.5)[..., None], np.array(ground) / 255, rgb)
        return np.concatenate([rgb, a[..., None]], -1)


GREENS = ((92, 128, 40), (116, 150, 52), (74, 108, 38), (138, 162, 66), (100, 140, 58))


def pick(rng, dyes):
    return dyes[rng.integers(len(dyes))]


def grass_cell(c, seed, blades=26, tall=0.95, flowers=0):
    d = Leaves(c, seed)
    r = d.rng
    for i in range(blades):
        x = r.normal(0, 0.26)
        tip = np.clip(x * 1.5 + r.normal(0, 0.30), -0.93, 0.93)
        d.blade((np.clip(x * 0.8, -0.6, 0.6), 0), (tip, tall * r.uniform(0.45, 1.0)), r.uniform(0.028, 0.055), pick(r, GREENS), r.uniform(0.3, 1.4))
    for i in range(flowers):
        x, y = r.uniform(-0.7, 0.7), r.uniform(0.45, 0.88)
        d.stem([(x * 0.4, 0), (x * 0.8, y * 0.6), (x, y)], 0.010, (96, 130, 50))
        d.flower(x, y, r.uniform(0.13, 0.19), pick(r, ((246, 244, 236), (246, 244, 236), (250, 214, 92), (214, 170, 226))), (224, 160, 40), r.integers(5, 8))
    return d.done((96, 130, 48))


def fern_cell(c, seed):
    d = Leaves(c, seed)
    r = d.rng
    for i in range(5):
        end = (np.linspace(-0.85, 0.85, 5)[i] + r.normal(0, 0.05), 0.92 - 0.35 * abs(i - 2) / 2)
        t = np.linspace(0, 1, 22)
        x, y = end[0] * t ** 1.6, end[1] * (1 - (1 - t) ** 1.7)
        dye = pick(r, ((78, 122, 44), (96, 140, 54), (66, 104, 40)))
        d.stem(list(zip(x, y)), 0.008, (84, 92, 40))
        for j in range(3, 21):
            size = 0.30 * math.sin(math.pi * (j / 22) ** 0.7) * (0.75 + 0.25 * (i == 2))
            way = math.degrees(math.atan2(np.gradient(x)[j] * 2, np.gradient(y)[j] * 2))
            for s in (-1, 1):
                d.leaf(x[j], y[j], way + s * 66, size, 0.045, dye)
    return d.done((80, 120, 46))


def ivy_cell(c, seed):
    d = Leaves(c, seed)
    r = d.rng
    for i in range(4):
        x = np.linspace(-0.55, 0.55, 4)[i]
        t = np.linspace(0, 1, 16)
        path = [(x + 0.16 * math.sin(q * 6 + i * 2) * q, q * r.uniform(0.8, 0.97)) for q in t]
        d.stem(path, 0.012, (92, 72, 44))
        for q in range(0, 16):
            if r.uniform() < 0.92:
                px, py = path[q]
                big = 0.27 * (1 - 0.5 * q / 16) * r.uniform(0.75, 1.15)
                d.leaf(px, py, r.uniform(-120, 120), big, big * 0.46, pick(r, ((58, 96, 40), (74, 116, 46), (48, 82, 38), (96, 132, 58))), notch=True)
    return d.done((62, 98, 42))


def beard_cell(c, seed):
    d = Leaves(c, seed)
    r = d.rng
    for i in range(46):
        x = r.uniform(-0.8, 0.8)
        end = np.clip(x * 0.72 + r.normal(0, 0.14), -0.94, 0.94)
        d.blade((x, 0), (end, r.uniform(0.45, 0.99) * (1 - 0.25 * abs(x))), r.uniform(0.016, 0.034), pick(r, ((142, 150, 112), (120, 134, 90), (166, 170, 132), (104, 120, 74))), r.uniform(-0.3, 0.6), 0.62)
    return d.done((130, 140, 100))


def leaves():
    c = 256
    whole = np.zeros((c * 4, c * 4, 4))
    made = [grass_cell(c, 1), fern_cell(c, 2), ivy_cell(c, 3), beard_cell(c, 4), grass_cell(c, 5, 16, 0.6, 7), grass_cell(c, 6, 34, 1.0), grass_cell(c, 7, 12, 0.5), ivy_cell(c, 8)]
    for i, cell in enumerate(made):
        x, y = i % 4, 3 - i // 4
        whole[y * c:(y + 1) * c, x * c:(x + 1) * c] = cell
    whole[:2 * c, :, :3] = np.array((96, 130, 48)) / 255
    Image.fromarray((whole * 255 + 0.5).astype(np.uint8), 'RGBA').save(os.path.join(OUT, 'leaves.png'), optimize=True)
    print('painted leaves')


def crown(name, flowers):
    c = 256
    whole = np.zeros((c * 2, c * 2, 4))
    for i in range(4):
        d = Leaves(c, 100 + i + 10 * flowers)
        r = d.rng
        twigs = []
        for j in range(6):
            a = j * math.pi / 3 + r.uniform(-0.3, 0.3)
            end = (math.cos(a) * 0.72, 0.5 + math.sin(a) * 0.36)
            d.stem([(0, 0.5), (end[0] * 0.5 + r.normal(0, 0.05), 0.5 + (end[1] - 0.5) * 0.5 + r.normal(0, 0.03)), end], 0.012, (86, 60, 48))
            twigs.append(end)
        for j in range(74 if flowers else 60):
            a, q = r.uniform(0, 2 * math.pi), math.sqrt(r.uniform(0, 1)) * 0.80
            x, y = math.cos(a) * q, 0.5 + math.sin(a) * q / 2
            if flowers:
                d.flower(x, y, r.uniform(0.12, 0.17), pick(r, ((252, 214, 226), (250, 190, 210), (255, 234, 240), (244, 168, 196))), (206, 84, 120))
            else:
                d.leaf(x, y, r.uniform(0, 360), r.uniform(0.18, 0.28), 0.07, pick(r, ((86, 126, 44), (108, 148, 54), (70, 106, 40), (132, 160, 66))))
        x, y = i % 2, 1 - i // 2
        whole[y * c:(y + 1) * c, x * c:(x + 1) * c] = d.done((248, 200, 214) if flowers else (92, 130, 48))
    Image.fromarray((whole * 255 + 0.5).astype(np.uint8), 'RGBA').save(os.path.join(OUT, name + '.png'), optimize=True)
    print('painted', name)


ALL = dict(bronze=bronze, steel=steel, board=board, charm=lambda: charm(os.environ['COLOSSUS_FONTS']), stone=stone, wood=wood, rope=rope, red=red, paper=paper, meadow=meadow, earth=earth, fur=fur, clouds=clouds, leaves=leaves,
           twigs=lambda: crown('twigs', False), blossom=lambda: crown('blossom', True))

if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    for name in sys.argv[1:] or ALL:
        ALL[name]()
