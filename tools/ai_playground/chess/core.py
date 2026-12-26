"""python core.py <assets folder>: what the stone is like inside, for both courts: small pictures that repeat."""
import os
import sys

import numpy as np
from PIL import Image

RES = 256
rng = np.random.default_rng(7)


def noise(low, high, fall=1.6):
    """Waves of `low` to `high` rounds a picture, the finer the weaker: it repeats."""
    f = np.fft.fftfreq(RES) * RES
    r = np.hypot(*np.meshgrid(f, f))
    keep = (r >= low) & (r <= high)
    size = np.where(keep, 1 / np.maximum(r, 1) ** fall, 0)
    x = np.fft.ifft2(np.fft.fft2(rng.standard_normal((RES, RES))) * size).real
    return (x - x.mean()) / x.std()


def grade(x, a, b):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def mix(a, b, t):
    return np.asarray(a) + (np.asarray(b) - np.asarray(a)) * t[..., None]


def save(name, x):
    Image.fromarray((np.clip(x, 0, 1) * 255 + 0.5).astype(np.uint8)).save(f'{out}/core_{name}.png', optimize=True)


out = sys.argv[1] + '/textures/piece'
os.makedirs(out, exist_ok=True)
rough = noise(3, 60, 1.35)
chips = np.round(noise(4, 20, 1.6) * 2.2) / 2.2
high = rough * 0.5 + chips * 0.7
dy, dx = np.gradient(np.pad(high, 1, mode='wrap'))
nx, ny = -dx[1:-1, 1:-1] * 1.5, dy[1:-1, 1:-1] * 1.5
length = np.sqrt(nx * nx + ny * ny + 1)
save('normal', np.stack([nx / length, ny / length, 1 / length], axis=-1) * 0.5 + 0.5)
save('orm', np.stack([0.75 + 0.25 * grade(high, -2, 0.5), 0.86 + 0.08 * rough / 3, np.zeros_like(high)], axis=-1))
seams = 1 - grade(np.abs(noise(3, 12, 1.7)), 0.0, 0.16)
seams *= grade(noise(2, 6), -0.6, 0.6)
for court, dark, light, glow in (('ivory', (0.62, 0.60, 0.57), (0.93, 0.92, 0.90), (0.30, 0.82, 1.0)),
                                 ('ember', (0.09, 0.08, 0.085), (0.27, 0.24, 0.23), (1.0, 0.36, 0.06))):
    save(court, mix(dark, light, grade(high, -2.2, 2.2)))
    save(court + '_glow', mix((0, 0, 0), glow, seams))
