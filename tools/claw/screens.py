"""python screens.py <out.png> <fonts folder> <figures folder>: what plays on the two cabinets while nobody does: eight pictures of 128 by 96 for each."""
import math
import sys

import numpy as np
from PIL import Image, ImageDraw, ImageFont

OUT, FONTS, FIGURES = sys.argv[1:4]
W, H, N = 128, 96, 8
FONT = ImageFont.truetype(f'{FONTS}/ofl_pressstart2p_PressStart2P-Regular.ttf', 8)
rng = np.random.default_rng(2)


def rgb(text):
    return tuple(int(text[i:i + 2], 16) for i in (0, 2, 4))


def sprite(name, high, colours, flip=False, bright=1.12):
    picture = Image.open(f'{FIGURES}/{name}.png').convert('RGBA')
    picture = picture.crop(picture.getbbox())
    small = picture.resize((round(picture.width * high / picture.height), high), Image.BOX)
    a = np.asarray(small).astype(float)
    alpha = a[..., 3] > 110
    flat = Image.fromarray(np.clip((a[..., :3] - 118) * 1.25 + 118 * bright, 0, 255).astype(np.uint8)).quantize(colours, dither=Image.NONE).convert('RGB')
    out = np.dstack([np.asarray(flat), alpha * 255]).astype(np.uint8)
    # one dot of dark about it
    ring = np.zeros((out.shape[0] + 2, out.shape[1] + 2, 4), np.uint8)
    solid = np.pad(alpha, 1)
    edge = (np.roll(solid, 1, 0) | np.roll(solid, -1, 0) | np.roll(solid, 1, 1) | np.roll(solid, -1, 1)) & ~solid
    ring[1:-1, 1:-1] = out
    ring[~solid] = 0
    ring[edge] = (14, 10, 26, 255)
    image = Image.fromarray(ring)
    return image.transpose(Image.FLIP_LEFT_RIGHT) if flip else image


def text(d, at, words, ink, shade=(10, 6, 20)):
    for dx, dy in ((1, 0), (0, 1), (1, 1)):
        d.text((at[0] + dx, at[1] + dy), words, fill=shade, font=FONT)
    d.text(at, words, fill=ink, font=FONT)


def croak(frog, k):
    image = Image.new('RGB', (W, H), rgb('1c0f3f'))
    d = ImageDraw.Draw(image)
    beat = k % 4
    for i, ink in enumerate(('2a1760', '351d78', '2a1760', '351d78', '2a1760')):
        d.polygon([(64, 8), (i * 34 - 24 + 3 * (k % 2), 70), (i * 34 - 4 + 3 * (k % 2), 70)], fill=rgb(ink))
    d.rectangle([0, 62, W, H], fill=rgb('12082b'))
    for x in range(0, W, 8):
        d.rectangle([x, 60, x + 5, 61], fill=rgb(('ff4b9f', '39d5f3', 'ffc136')[(x // 8 + k) % 3]))
    # four lanes that run to the player, and what comes down them
    lanes = ('39d5f3', 'ff4b9f', 'ffc136', 'a6e84a')
    for i in range(5):
        d.line([(54 + 5 * i, 63), (22 + 21 * i, H)], fill=rgb('4a3a9a'))
    for i, (lane, start) in enumerate(((0, 0), (2, 2), (1, 4), (3, 5), (0, 6), (2, 7))):
        t = ((k + start) % N) / N
        y = 63 + 30 * t ** 1.5
        x0, x1 = 54 + 5 * lane, 22 + 21 * lane
        x = x0 + (x1 - x0) * t ** 1.5 + 2.5 + 8 * t
        r = 1 + 4 * t
        d.ellipse([x - r * 1.4, y - r * 0.7, x + r * 1.4, y + r * 0.7], fill=rgb(lanes[lane]))
        d.line([(x - r * 0.6, y - r * 0.3), (x + r * 0.4, y - r * 0.3)], fill=(255, 255, 255))
    lift = (0, 2, 3, 1)[beat]
    image.paste(frog, (64 - frog.width // 2 + (1 if k < 4 else -1), 63 - frog.height - lift), frog)
    for i in range(3):
        x, y = 22 + 40 * i + (3 if (k + i) % 2 else 0), 24 + 6 * ((k + 2 * i) % 3)
        if i != 1:
            d.rectangle([x, y, x + 2, y + 1], fill=rgb('ffc136'))
            d.line([(x + 2, y), (x + 2, y - 6)], fill=rgb('ffc136'))
            d.line([(x + 2, y - 6), (x + 5, y - 4)], fill=rgb('ffc136'))
    text(d, (2, 2), 'HI99990', rgb('ffc136'))
    text(d, (92, 2), 'x%d' % (4 + k // 4), rgb('a6e84a'))
    if k < 5:
        text(d, (21, 84), 'INSERT COIN', (255, 255, 255))
    return image


def cinder(dragon, knight, k):
    image = Image.new('RGB', (W, H), rgb('1a0b1e'))
    d = ImageDraw.Draw(image)
    for y in range(20, 66, 2):
        t = (y - 20) / 46
        d.rectangle([0, y, W, y + 1], fill=tuple(int(a + (b - a) * t) for a, b in zip(rgb('1a0b1e'), rgb('8a2412'))))
    d.polygon([(0, 66), (18, 44), (28, 48), (44, 30), (52, 30), (70, 54), (92, 40), (110, 56), (128, 46), (128, 70), (0, 70)], fill=rgb('2a1018'))
    d.line([(47, 30), (45 + k % 2, 38), (48, 46)], fill=rgb('ff7a1e'))
    d.rectangle([0, 68, W, H], fill=rgb('3a1a1c'))
    for x in range(0, W, 16):
        for row in range(3):
            d.rectangle([x + 8 * (row % 2) - 2 * (k % 8), 70 + 9 * row, x + 8 * (row % 2) + 13 - 2 * (k % 8), 77 + 9 * row], fill=rgb('54282a'))
    for i in range(9):
        x, y = (i * 37 + k * 3) % W, 64 - (i * 13 + k * 5) % 50
        d.point((x, y), fill=rgb('ffc45a'))
    hover = (0, 1, 2, 3, 3, 2, 1, 0)[k]
    image.paste(dragon, (4, 14 + hover), dragon)
    fire = k - 2
    if 0 <= fire < 5:
        reach = (14, 34, 46, 46, 30)[fire]
        x0, y0 = 4 + dragon.width - 6, 30 + hover
        for i in range(reach):
            r = 1 + i * 0.14
            y = y0 + i * 0.62 + math.sin(i * 0.7 + k) * 1.2
            for ink, share in (('c22510', 1.0), ('ff7a1e', 0.68), ('ffe08a', 0.32)):
                d.ellipse([x0 + i - r * share, y - r * share, x0 + i + r * share, y + r * share], fill=rgb(ink))
    step = 0 if fire < 0 else 1
    image.paste(knight, (99 + step, 69 - knight.height + 2), knight)
    if 0 <= fire < 5:
        d.arc([88, 42, 106, 72], 110, 250, fill=rgb('bfe9ff'), width=2)
    for i in range(3):
        x = 3 + 9 * i
        full = i < 2 or k < 4
        for dx, dy in ((1, 0), (2, 0), (4, 0), (5, 0), (0, 1), (1, 1), (2, 1), (3, 1), (4, 1), (5, 1), (6, 1), (1, 2), (2, 2), (3, 2), (4, 2), (5, 2), (2, 3), (3, 3), (4, 3), (3, 4)):
            d.point((x + dx, 3 + dy), fill=rgb('ff3b3b' if full else '54282a'))
    text(d, (70, 2), '041200', rgb('ffc136'))
    if k < 5:
        text(d, (21, 84), 'INSERT COIN', (255, 255, 255))
    return image


frog, dragon, knight = sprite('frog', 46, 14), sprite('dragon', 40, 14, True), sprite('knight', 26, 10)
sheet = Image.new('RGB', (W * N, H * 2))
for k in range(N):
    sheet.paste(croak(frog, k), (W * k, 0))
    sheet.paste(cinder(dragon, knight, k), (W * k, H))
sheet.save(OUT)
