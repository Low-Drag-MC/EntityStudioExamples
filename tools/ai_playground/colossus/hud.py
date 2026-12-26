"""The heads-up display's pictures, all brush and bronze: python tools/ai_playground/colossus/hud.py [font]

The font is Ma Shan Zheng (SIL Open Font License, github.com/googlefonts/mashanzheng); without it the two titles are left
as they are.
"""
import os
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFilter, ImageFont

OUT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', '..', '..', 'src', 'main', 'resources_ai_playground', 'assets',
                   'es_examples_colossus', 'textures', 'gui')


def smooth(low, high, x):
    t = np.clip((x - low) / (high - low), 0, 1)
    return t * t * (3 - 2 * t)


def noise(shape, cells, seed, wraps=False):
    """Soft noise of 0 to 1: random numbers on a grid of ``cells`` (down, across), blown up."""
    random = np.random.default_rng(seed)
    grid = random.random(cells).astype(np.float32)
    if wraps:
        grid = np.concatenate([grid, grid[:, :1]], axis=1)
    else:
        grid = np.concatenate([grid, grid[:, -1:]], axis=1)
    grid = np.concatenate([grid, grid[-1:]], axis=0)
    y = np.linspace(0, cells[0], shape[0], endpoint=False)
    x = np.linspace(0, cells[1], shape[1], endpoint=False)
    iy, ix = y.astype(int), x.astype(int)
    fy, fx = smooth(0, 1, y - iy)[:, None], smooth(0, 1, x - ix)[None]
    a, b = grid[iy][:, ix], grid[iy][:, ix + 1]
    c, d = grid[iy + 1][:, ix], grid[iy + 1][:, ix + 1]
    return (a * (1 - fx) + b * fx) * (1 - fy) + (c * (1 - fx) + d * fx) * fy


def look_up(picture, v, u):
    """``picture`` at ``v`` down and ``u`` along, both 0 to 1."""
    high, wide = picture.shape
    return picture[np.clip((v * high).astype(int), 0, high - 1), np.clip((u * wide).astype(int), 0, wide - 1)]


def stroke(high=128, wide=1024, seed=1, dry=0.75):
    """One stroke of a wide brush, laid straight: how much ink there is, 0 to 1. It runs dry towards its end."""
    v = np.linspace(-1, 1, high)[:, None]
    u = np.linspace(0, 1, wide)[None]
    hairs = noise((high, wide), (high // 3, 5), seed) * 0.65 + noise((high, wide), (high // 2, 26), seed + 1) * 0.35
    edge = 0.80 + 0.14 * noise((2, wide), (1, 22), seed + 2)[:1] - 0.10 * noise((2, wide), (1, 70), seed + 3)[:1]
    body = 1 - smooth(edge - 0.10, edge + 0.04, np.abs(v))
    worn = smooth(0.35, 1.0, u) * dry
    ink = body * smooth(worn - 0.22, worn + 0.10, hairs + 0.12)
    head = smooth(0, 0.014, u - 0.012 * (1 - np.abs(v) ** 1.5) * 0 - 0.02 * np.abs(v) ** 2)
    tail = 1 - smooth(0.0, 0.05, u - 0.95 + 0.10 * hairs - 0.03)
    return ink * head * tail


def save(name, color, alpha):
    """``color`` one colour or a picture of them, 0 to 1."""
    high, wide = alpha.shape
    out = np.zeros((high, wide, 4), np.float32)
    out[..., :3] = color
    out[..., 3] = alpha
    Image.fromarray((np.clip(out, 0, 1) * 255 + 0.5).astype(np.uint8)).save(os.path.join(OUT, name + '.png'))


def shrink(picture, times):
    high, wide = picture.shape[0] // times, picture.shape[1] // times
    return picture.reshape(high, times, wide, times, *picture.shape[2:]).mean(axis=(1, 3))


def ring(size=96, columns=8, rows=4):
    """The strength left as a brushed ring, white, from empty to full: 32 pictures, left to right and down."""
    fine = 3
    big = size * fine
    y, x = np.mgrid[0:big, 0:big] + 0.5
    x, y = x / big * 2 - 1, y / big * 2 - 1
    far, turn = np.hypot(x, y), np.arctan2(x, -y) / (2 * np.pi) % 1
    ink = stroke(96, 1536, 7, 0.6)
    middle = 0.77 + 0.012 * np.sin(turn * 2 * np.pi * 2 + 0.6)
    v = (far - middle) / 0.30 + 0.5
    laid = np.where((v > 0) & (v < 1), look_up(ink, np.clip(v, 0, 0.999), 0.012 + turn * 0.93), 0)
    frames = columns * rows
    sheet = np.zeros((size * rows, size * columns), np.float32)
    for i in range(frames):
        part = i / (frames - 1)
        # its end is drawn out as if the brush had just been lifted there
        ragged = part + 0.02 * (look_up(ink, np.clip(v, 0, 0.999), np.full_like(v, 0.8)) - 0.6)
        shown = 1 - smooth(-0.004, 0.006, turn - ragged) if part < 1 else 1.0
        cell = shrink(laid * shown * (part > 0), fine)
        r, c = i // columns * size, i % columns * size
        sheet[r:r + size, c:c + size] = cell
    save('ring', 1.0, sheet)


def bar():
    """The health as one stroke: the wash under it, and the ink on it."""
    ink = stroke(96, 1536, 21, 0.38)
    soft = np.asarray(Image.fromarray((ink * 255).astype(np.uint8)).filter(ImageFilter.MaxFilter(9))
                      .filter(ImageFilter.GaussianBlur(5)), np.float32) / 255
    save('bar', (0.05, 0.05, 0.05), shrink(soft, 3) * 0.72)
    save('health', 1.0, shrink(ink, 3))


def wash():
    """What the words lie on: ink run into wet paper, feathered to both ends."""
    high, wide = 64, 512
    v = np.linspace(-1, 1, high)[:, None]
    u = np.linspace(-1, 1, wide)[None]
    grain = noise((high, wide), (5, 24), 40) * 0.6 + noise((high, wide), (12, 80), 41) * 0.4
    across = 1 - smooth(0.62, 0.99, np.abs(v) + 0.22 * (grain - 0.5))
    along = 1 - smooth(0.70, 0.99, np.abs(u) + 0.14 * (grain - 0.5))
    save('wash', (0.045, 0.045, 0.05), across * along * (0.62 + 0.16 * grain))


def card(high=300, wide=256):
    """What a name stands on: an ink blot."""
    v = np.linspace(-1, 1, high)[:, None]
    u = np.linspace(-1, 1, wide)[None]
    grain = noise((high, wide), (6, 5), 50) * 0.6 + noise((high, wide), (24, 20), 51) * 0.4
    far = (np.abs(u) ** 2.4 + np.abs(v) ** 2.6) ** (1 / 2.5)
    save('card', (0.045, 0.05, 0.055), (1 - smooth(0.66, 1.0, far + 0.24 * (grain - 0.5))) * (0.66 + 0.10 * grain))


def mirror(size=96):
    """A bronze mirror: whole, with its light, and the light alone; and the blossom that is left where one was."""
    fine = 4
    big = size * fine
    y, x = np.mgrid[0:big, 0:big] + 0.5
    x, y = (x / big * 2 - 1) * 1.12, (y / big * 2 - 1) * 1.12
    far, turn = np.hypot(x, y), np.arctan2(x, -y)
    lobes = 0.86 + 0.07 * np.abs(np.cos(turn * 4)) ** 0.6
    inside = 1 - smooth(lobes - 0.012, lobes + 0.012, far)
    height = 0.10 * smooth(0, 0.10, lobes - far)
    height += 0.05 * np.exp(-((far - 0.66) / 0.025) ** 2) + 0.05 * np.exp(-((far - 0.33) / 0.025) ** 2)
    height += 0.16 * np.sqrt(np.clip(1 - (far / 0.17) ** 2, 0, 1))
    # eight signs between the two rings, and a flame in each lobe
    petal = np.abs(((turn / (2 * np.pi) * 8 + 0.5) % 1) - 0.5)
    height += 0.05 * (1 - smooth(0.16, 0.24, petal)) * (1 - smooth(0.09, 0.12, np.abs(far - 0.495)))
    height += 0.035 * np.sin(turn * 32) * (1 - smooth(0.05, 0.075, np.abs(far - 0.765)))
    gy, gx = np.gradient(height, 2.24 / big)
    normal = np.stack([-gx, gy, np.ones_like(gx)], -1)
    normal /= np.linalg.norm(normal, axis=-1, keepdims=True)
    light = np.array([-0.45, 0.62, 0.64])
    lit = np.clip((normal * light).sum(-1), 0, 1)
    shine = np.clip((normal * (light + [0, 0, 1]) / np.linalg.norm(light + [0, 0, 1])).sum(-1), 0, 1) ** 26
    worn = noise((big, big), (9, 9), 60)
    bronze = np.array([0.56, 0.40, 0.20]) * (0.30 + 0.95 * lit)[..., None] + shine[..., None] * [0.75, 0.62, 0.38]
    green = np.array([0.24, 0.45, 0.38]) * (0.35 + 0.8 * lit)[..., None]
    part = (smooth(0.55, 0.8, worn) * 0.55)[..., None]
    color = bronze * (1 - part) + green * part
    rim = 1 - smooth(1.0, 1.09, far / lobes)
    shade = np.where(inside[..., None] > 0.02, color, [0.03, 0.03, 0.03])
    save('seal', shrink(shade, fine), shrink(np.maximum(inside, rim * 0.55), fine))

    lines = np.exp(-((far - 0.66) / 0.02) ** 2) + np.exp(-((far - 0.33) / 0.02) ** 2)
    lines += (1 - smooth(0.10, 0.17, petal)) * (1 - smooth(0.06, 0.09, np.abs(far - 0.495)))
    lines += 1 - smooth(0.05, 0.12, far)
    lines = np.clip(lines, 0, 1) * inside
    glow = np.asarray(Image.fromarray((lines * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(9 * fine / 4)),
                      np.float32) / 255
    halo = np.exp(-(np.clip(far - lobes, 0, None) / 0.07) ** 2) * 0.30 * (far > lobes - 0.03)
    save('seal_light', shrink((np.array([0.45, 0.95, 1.0]) + lines[..., None] * [0.5, 0.05, 0.0]), fine),
         shrink(np.clip(lines + glow * 0.9 + halo, 0, 1), fine))
    blossom(size)


def blossom(size):
    fine = 4
    big = size * fine
    y, x = np.mgrid[0:big, 0:big] + 0.5
    x, y = (x / big * 2 - 1) * 1.1, (y / big * 2 - 1) * 1.1
    far, turn = np.hypot(x, y), np.arctan2(x, -y)
    of = ((turn / (2 * np.pi) * 5 + 0.5) % 1 - 0.5) * 2
    reach = 0.95 * (1 - np.abs(of) ** 2.6) ** 0.55 - 0.13 * np.exp(-(of / 0.13) ** 2)
    alpha = 1 - smooth(reach - 0.02, reach + 0.01, far)
    veins = np.abs(np.sin(of * 9)) ** 8 * smooth(0.25, 0.7, far) * 0.10
    heart = np.array([0.96, 0.42, 0.55])
    tip = np.array([1.0, 0.90, 0.92])
    t = smooth(0.05, 0.72, far)[..., None]
    color = heart * (1 - t) + tip * t
    color = color * (1 - 0.22 * np.exp(-((np.abs(of) - 1) / 0.12) ** 2) - veins)[..., None]
    stamens = np.zeros_like(far)
    for i in range(15):
        a = i / 15 * 2 * np.pi + 0.2
        long = 0.30 + 0.08 * ((i * 7) % 3 - 1)
        ax, ay = np.sin(a), -np.cos(a)
        along = np.clip(x * ax + y * ay, 0, long)
        line = np.hypot(x - ax * along, y - ay * along)
        stamens = np.maximum(stamens, (1 - smooth(0.006, 0.016, line)) * 0.8)
        stamens = np.maximum(stamens, 1 - smooth(0.030, 0.045, np.hypot(x - ax * long, y - ay * long)))
    color = color * (1 - stamens[..., None]) + stamens[..., None] * [1.0, 0.80, 0.36]
    shadow = 1 - smooth(reach + 0.0, reach + 0.10, far)
    whole = np.maximum(alpha, shadow * 0.45)
    save('seal_broken', shrink(np.where(alpha[..., None] > 0.02, color, 0.06), fine), shrink(whole, fine))


def title(font, name, words, stamp, size=230):
    """Two characters under one another as if brushed there, white, and a small red stamp."""
    face = ImageFont.truetype(font, size)
    wide, high = 288, 512
    mask = Image.new('L', (wide, high), 0)
    draw = ImageDraw.Draw(mask)
    for i, (word, x) in enumerate(zip(words, (132, 140))):
        draw.text((x, 132 + i * 220), word, fill=255, font=face, anchor='mm')
    ink = np.asarray(mask, np.float32) / 255
    hairs = noise((high, wide), (150, 12), 80) * 0.6 + noise((high, wide), (220, 60), 81) * 0.4
    patches = noise((high, wide), (9, 6), 82)
    ink = ink * smooth(-0.05, 0.22, hairs - 0.55 * smooth(0.55, 1.0, patches))
    shadow = np.asarray(Image.fromarray((ink * 255).astype(np.uint8)).filter(ImageFilter.MaxFilter(7))
                        .filter(ImageFilter.GaussianBlur(7)), np.float32) / 255
    alpha = np.maximum(ink, shadow * 0.55)
    color = np.full((high, wide, 3), 0.04, np.float32)
    color += (ink / np.maximum(alpha, 1e-3))[..., None] * (np.array([0.98, 0.96, 0.91]) - 0.04)
    # the stamp
    left, top, side = 234, 408, 50
    seal = Image.new('L', (side * 2, side * 2), 0)
    draw = ImageDraw.Draw(seal)
    draw.rounded_rectangle([0, 0, side, side * 2 - 1], 9, fill=255)
    small = ImageFont.truetype(font, 46)
    for i, word in enumerate(stamp):
        draw.text((side / 2 + 1, 27 + i * 45), word, fill=0, font=small, anchor='mm')
    cut = np.asarray(seal, np.float32)[:, :side] / 255
    cut *= smooth(0.10, 0.30, noise((side * 2, side), (30, 16), 90))
    area = np.s_[top:top + side * 2, left:left + side]
    color[area] = color[area] * (1 - cut[..., None]) + cut[..., None] * [0.78, 0.14, 0.10]
    alpha[area] = np.maximum(alpha[area], cut)
    save(name, color, alpha)


if __name__ == '__main__':
    os.makedirs(OUT, exist_ok=True)
    ring()
    bar()
    wash()
    card()
    mirror()
    if len(sys.argv) > 1:
        title(sys.argv[1], 'title', '走山', '山神')
        title(sys.argv[1], 'rests', '山眠', '山神')
