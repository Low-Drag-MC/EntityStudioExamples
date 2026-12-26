"""python fx.py <assets folder>: what flies about in the shop's effects."""
import os
import sys

import numpy as np
from PIL import Image

from pictures import Sheet, circle, curve, line


def feather(folder):
    """Four of them side by side: two of its back, two of its breast."""
    n, w, h = 4, 64, 128
    whole = Image.new('RGBA', (n * w, h))
    for i, (light, dark) in enumerate((((0.62, 0.44, 0.27), (0.30, 0.19, 0.11)), ((0.50, 0.36, 0.23), (0.22, 0.14, 0.09)),
                                       ((0.95, 0.87, 0.72), (0.68, 0.52, 0.35)), ((0.86, 0.72, 0.52), (0.52, 0.36, 0.22)))):
        s = Sheet(w, h)
        t = np.clip((s.y - 8) / 104, 0, 1)
        across = s.x - 32 - 5.0 * np.sin(t * 2.4 + i)
        wide = 21 * np.sin(np.pi * t ** 0.72) ** 0.62 * (1 - 0.35 * t)
        tears = 2.6 * np.maximum(0, np.sin(s.y * 0.55 + np.abs(across) * 0.32 + i * 2) - 0.72) * np.abs(across) / 5
        vane = np.maximum(np.abs(across) - wide + tears, np.maximum(8 - s.y, s.y - 112))
        bars = (0.5 + 0.5 * np.sin((s.y - np.abs(across) * 0.7) * 0.30))[..., None] * 0.65
        barbs = (0.90 + 0.10 * np.sin((s.y - np.abs(across) * 0.9) * 2.2))[..., None]
        s.lay(vane - 0.8, np.array(dark) * 0.6)
        s.lay(vane + 1.0, (np.array(light) * (1 - bars) + np.array(dark) * bars) * barbs)
        s.lay(np.maximum(np.abs(across) - 1.5, np.maximum(14 - s.y, s.y - 124)), (0.93, 0.85, 0.70))
        path = f'{folder}/feather_{i}.png'
        s.keep(path)
        whole.paste(Image.open(path), (i * w, 0))
        os.remove(path)
    whole.save(f'{folder}/feather.png')


def zed(folder):
    s = Sheet(96, 96)
    strokes = curve([(22, 24), (72, 22)], 8)[:-1] + curve([(72, 22), (26, 72)], 8)[:-1] + curve([(26, 72), (76, 72)], 8)
    s.lay(line(s, strokes, 21), (0.16, 0.20, 0.42))
    s.lay(line(s, strokes, 12), (0.80, 0.88, 1.0))
    s.keep(f'{folder}/zed.png')


def alert(folder):
    s = Sheet(96, 192)
    t = np.clip((s.y - 22) / 100, 0, 1)
    bar = np.maximum(np.abs(s.x - 48) - (19 - 10 * t), np.maximum(22 - s.y, s.y - 122))
    bar = np.minimum(bar, circle(s, 48, 150, 14))
    s.lay(bar - 10, (0.30, 0.04, 0.02))
    up = np.clip((150 - s.y) / 130, 0, 1)[..., None]
    s.lay(bar, np.array((0.98, 0.30, 0.06)) * (1 - up) + np.array((1.0, 0.86, 0.20)) * up)
    s.keep(f'{folder}/alert.png')


def puff(folder):
    """A cloud as it is drawn in a book."""
    s = Sheet(128, 128)
    rng = np.random.default_rng(3)
    lumps = [(64 + 26 * np.cos(a), 66 + 24 * np.sin(a), rng.uniform(20, 27)) for a in np.linspace(0, 2 * np.pi, 8)[:-1]] + [(64, 66, 34)]
    s.lay(np.minimum.reduce([circle(s, x, y, r) for x, y, r in lumps]), (0.76, 0.68, 0.58))
    s.lay(np.minimum.reduce([circle(s, x - 3, y - 5, r - 6) for x, y, r in lumps]), (0.97, 0.94, 0.88))
    s.keep(f'{folder}/puff.png')


def spark(folder):
    s = Sheet(96, 96)
    x, y = np.abs(s.x - 48) / 46, np.abs(s.y - 48) / 46
    s.rgb[:] = 1
    s.a = np.clip(np.clip(1 - np.sqrt(x) - np.sqrt(y), 0, 1) * 3.2 + np.clip(1 - np.hypot(x, y) * 2.4, 0, 1) ** 2 * 0.5, 0, 1)
    s.keep(f'{folder}/spark.png')


def heart(folder):
    s = Sheet(64, 64)
    beat = (((s.x - 32) / 24) ** 2 + ((38 - s.y) / 24 - 0.62 * np.sqrt(np.abs(s.x - 32) / 24)) ** 2 - 1) * 12
    s.lay(beat - 1.5, (0.50, 0.06, 0.10))
    s.lay(beat + 2, (0.96, 0.32, 0.38))
    s.lay(circle(s, 23, 24, 4.4), (1, 0.82, 0.82), 0.9)
    s.keep(f'{folder}/heart.png')


def claws(folder):
    """Where it will come down: four claws about a place."""
    s = Sheet(256, 256)
    r, turn = np.hypot(s.x - 128, s.y - 128), np.arctan2(s.y - 128, s.x - 128)
    s.lay(np.abs(r - 112) - 5, (1, 1, 1))
    s.lay(np.abs(r - 96) - 1.6, (1, 1, 1), 0.7)
    for k in range(4):
        a = np.angle(np.exp(1j * (turn - k * np.pi / 2 - np.pi / 4)))
        claw = np.abs(a - 0.10 * np.sin((r - 34) / 26)) * r - np.clip((r - 34) * 0.23, 0, 15)
        s.lay(np.maximum.reduce([claw, 34 - r, r - 100]), (1, 1, 1))
    s.keep(f'{folder}/claws.png')


if __name__ == '__main__':
    folder = sys.argv[1] + '/textures/fx'
    os.makedirs(folder, exist_ok=True)
    for make in (feather, zed, alert, puff, spark, heart, claws):
        make(folder)
