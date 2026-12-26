"""python fx.py <assets folder>: what flies about in the show's effects. Most of it is white and gets its colour in the game."""
import os
import sys

import numpy as np
from PIL import Image

import pictures
from pictures import Sheet, circle, curve, line


def side_by_side(folder, name, makes, w, h):
    whole = Image.new('RGBA', (len(makes) * w, h))
    for i, make in enumerate(makes):
        s = Sheet(w, h)
        make(s)
        path = f'{folder}/{name}_{i}.png'
        s.keep(path)
        whole.paste(Image.open(path), (i * w, 0))
        os.remove(path)
    whole.save(f'{folder}/{name}.png')


def petal(folder):
    """Four, each curled another way."""
    def one(bend, wide, notch):
        def draw(s):
            t = np.clip((s.y - 6) / 116, 0, 1)
            across = s.x - 32 - bend * np.sin(t * 3.0)
            half = wide * np.sin(np.pi * np.clip(t, 0.001, 0.999) ** 1.35) ** 0.70
            edge = np.maximum(np.abs(across) - half, np.maximum(6 + notch * np.exp(-(across / 5) ** 2) - s.y, s.y - 122))
            veins = 0.93 + 0.07 * np.cos(across * (0.9 - 0.4 * t))
            shade = (0.70 + 0.30 * t ** 0.7) * veins * (1 - 0.16 * np.clip(across / 24, -1, 1))
            s.lay(edge, np.repeat(shade[..., None], 3, 2))
        return draw
    side_by_side(folder, 'petal', [one(3, 21, 0), one(-6, 17, 6), one(8, 14, 0), one(0, 24, 9)], 64, 128)


def note(folder):
    """An eighth, two of them under one bar, and a quarter."""
    def head(s, x, y):
        a = -0.42
        u, v = (s.x - x) * np.cos(a) + (s.y - y) * np.sin(a), -(s.x - x) * np.sin(a) + (s.y - y) * np.cos(a)
        return (np.hypot(u / 15.5, v / 11) - 1) * 11

    def eighth(s):
        flag = line(s, curve([(58, 22), (62, 38), (80, 46), (76, 68)], 16), 9)
        return np.minimum.reduce([head(s, 43, 96), line(s, [(56, 92), (56, 22)], 6.5), flag])

    def two(s):
        bar = np.maximum(np.abs(s.y - 27 + (s.x - 60) * 0.14) - 7, np.maximum(33 - s.x, s.x - 98))
        return np.minimum.reduce([head(s, 24, 98), head(s, 85, 90), line(s, [(36.5, 94), (36.5, 30)], 6.5), line(s, [(97, 86), (97, 24)], 6.5), bar])

    def quarter(s):
        return np.minimum(head(s, 50, 96), line(s, [(63, 92), (63, 20)], 6.5))

    def drawn(shape):
        def draw(s):
            d = shape(s)
            s.lay(d - 5, (0.40, 0.40, 0.44), 0.85)
            s.lay(d, (1, 1, 1))
        return draw
    side_by_side(folder, 'note', [drawn(eighth), drawn(two), drawn(quarter)], 128, 128)


def spark(folder):
    s = Sheet(96, 96)
    x, y = np.abs(s.x - 48) / 46, np.abs(s.y - 48) / 46
    s.rgb[:] = 1
    s.a = np.clip(np.clip(1 - np.sqrt(x) - np.sqrt(y), 0, 1) * 3.2 + np.clip(1 - np.hypot(x, y) * 2.4, 0, 1) ** 2 * 0.5, 0, 1)
    s.keep(f'{folder}/spark.png')


def star(folder):
    s = Sheet(128, 128)
    edge = pictures.star(s, 64, 68, 54)
    s.lay(edge - 5, (0.55, 0.30, 0.05))
    up = np.clip((104 - s.y) / 90, 0, 1)[..., None]
    s.lay(edge, np.array((1.0, 0.66, 0.12)) * (1 - up) + np.array((1.0, 0.95, 0.55)) * up)
    s.keep(f'{folder}/star.png')


def puff(folder):
    s = Sheet(128, 128)
    rng = np.random.default_rng(8)
    lumps = [(64 + 26 * np.cos(a), 66 + 24 * np.sin(a), rng.uniform(20, 27)) for a in np.linspace(0, 2 * np.pi, 8)[:-1]] + [(64, 66, 34)]
    s.lay(np.minimum.reduce([circle(s, x, y, r) for x, y, r in lumps]), (0.66, 0.68, 0.74))
    s.lay(np.minimum.reduce([circle(s, x - 3, y - 5, r - 6) for x, y, r in lumps]), (0.95, 0.96, 1.0))
    s.keep(f'{folder}/puff.png')


def splat(folder):
    """What is left of a tomato."""
    s = Sheet(128, 128)
    rng = np.random.default_rng(5)
    r, turn = np.hypot(s.x - 64, s.y - 64), np.arctan2(s.y - 64, s.x - 64)
    edge = r - 30 - 9 * np.sin(turn * 5 + 0.6) - 6 * np.sin(turn * 9 + 2) - 4 * np.sin(turn * 14)
    drops = [circle(s, 64 + d * np.cos(a), 64 + d * np.sin(a), w)
             for a, d, w in zip(rng.uniform(0, 6.28, 13), rng.uniform(46, 58, 13), rng.uniform(2, 5.5, 13))]
    whole = np.minimum.reduce([edge] + drops)
    s.lay(whole, (0.62, 0.05, 0.03))
    s.lay(whole + 5, (0.90, 0.16, 0.08))
    for a, d in zip(rng.uniform(0, 6.28, 12), rng.uniform(4, 26, 12)):
        s.lay(circle(s, 64 + d * np.cos(a), 64 + d * np.sin(a), 2.6), (1.0, 0.80, 0.42))
    s.lay(circle(s, 52, 48, 6), (1, 0.72, 0.62), 0.7)
    s.keep(f'{folder}/splat.png')


def scribble(folder):
    """What is over the head of who has lost the thread."""
    s = Sheet(128, 128)
    t = np.linspace(0, 1, 90)
    a = t * 2 * np.pi * 4.3
    r = 12 + 34 * t + 6 * np.sin(a * 2.3)
    points = np.stack([64 + r * np.cos(a), 60 + r * 0.74 * np.sin(a + 0.4 * np.sin(a * 0.7))], 1)
    tail = [tuple(points[-1])] + [(70, 108), (52, 116)]
    points = [tuple(p) for p in points] + tail[1:]
    s.lay(line(s, points, 11), (0.05, 0.06, 0.12), 0.9)
    s.lay(line(s, points, 5), (0.80, 0.84, 1.0))
    s.keep(f'{folder}/scribble.png')


if __name__ == '__main__':
    folder = sys.argv[1] + '/textures/fx'
    os.makedirs(folder, exist_ok=True)
    for make in (petal, note, spark, star, puff, splat, scribble):
        make(folder)
