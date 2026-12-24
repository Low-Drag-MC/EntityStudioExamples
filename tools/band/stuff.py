"""python stuff.py <assets folder>: what the stage and its swamp are built of, as pictures that repeat every two blocks.

Wood runs up the picture. paint and gloss are pale: the model's own colours dye them.
"""
import os
import sys

import numpy as np
from PIL import Image
from scipy.ndimage import map_coordinates

RES = 512
rng = np.random.default_rng(77)
F = np.fft.fftfreq(RES) * RES
FX, FY = np.meshgrid(F, F)
ROW, COL = np.mgrid[0:RES, 0:RES].astype(float)


def noise(low, high, fall=1.7, stretch=1.0):
    """stretch over 1 draws it out along the rows' direction: up the picture."""
    r = np.hypot(FX, FY * stretch)
    size = np.where((r >= low) & (r <= high), 1 / np.maximum(r, 1) ** fall, 0)
    x = np.fft.ifft2(np.fft.fft2(rng.standard_normal((RES, RES))) * size).real
    return (x - x.mean()) / x.std()


def warped(x, dx, dy):
    return map_coordinates(x, [ROW + dy, COL + dx], order=1, mode='grid-wrap')


def grade(x, a, b):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def mix(a, b, t):
    a, b = np.asarray(a, float), np.asarray(b, float)
    return a + (b - a) * np.asarray(t)[..., None]


def srgb(x):
    x = np.clip(x, 0, 1)
    return np.where(x <= 0.0031308, x * 12.92, 1.055 * np.power(x, 1 / 2.4) - 0.055)


def bumps(high, strength):
    dy, dx = np.gradient(np.pad(high, 1, mode='wrap'))
    nx, ny = -dx[1:-1, 1:-1] * strength, dy[1:-1, 1:-1] * strength
    length = np.sqrt(nx * nx + ny * ny + 1)
    return np.stack([nx / length, ny / length, 1 / length], axis=-1) * 0.5 + 0.5


out = sys.argv[1] + '/textures/stage'
os.makedirs(out, exist_ok=True)


def save(name, x, colour=False):
    x = srgb(x) if colour else np.clip(x, 0, 1)
    Image.fromarray((x * 255 + 0.5).astype(np.uint8)).save(f'{out}/{name}.png', optimize=True)


def stuff(name, colour, high, strength, rough, metal=0.0, shade=None):
    save(name, colour, True)
    save(name + '_normal', bumps(high, strength))
    occlusion = np.ones((RES, RES)) if shade is None else shade
    save(name + '_orm', np.stack([occlusion, np.broadcast_to(rough, (RES, RES)), np.full((RES, RES), metal)], axis=-1))


def grain(rings=7, wander=26):
    """Lines of growth, drawn out along the wood, bent now and then round a knot."""
    bend = noise(1, 7, 1.8, 3.5) * wander
    x = np.sin(2 * np.pi * (COL / RES * rings) + bend * 0.085 + noise(2, 24, 1.6, 7) * 0.9)
    fibre = noise(12, 220, 0.9, 14)
    return x, fibre


def wood(name, base, dark, light, rough, rings=7, boards=0):
    lines, fibre = grain(rings)
    pale, deep = grade(lines, 0.1, 1.0), grade(-lines, 0.35, 1.0)
    colour = mix(base, light, 0.45 * pale)
    colour = mix(colour, dark, np.clip(0.55 * deep + 0.32 * grade(fibre, 0.2, 2.0), 0, 1))
    cloud = noise(1, 6, 1.6)
    colour = colour * (1 + 0.10 * cloud[..., None])
    high = 0.35 * lines + 0.9 * fibre * 0.35
    shade = 1 - 0.12 * grade(fibre, 0.6, 2.4)
    if boards:
        # joints between boards: dark, worn round, each board a tone of its own
        wide = RES / boards
        which = (COL // wide).astype(int)
        tone = 1 + 0.16 * (rng.random(boards) - 0.5)
        colour = colour * tone[which][..., None]
        edge = np.minimum(COL % wide, wide - COL % wide)
        gap = 1 - grade(edge, 0.8, 3.4)
        colour = mix(colour, np.asarray(dark) * 0.25, gap)
        high = high * (1 - gap) - 5.0 * gap - 1.0 * (1 - grade(edge, 2, 12))
        shade = shade * (1 - 0.6 * gap)
    stuff(name, colour, high, 0.55, rough + 0.06 * fibre * 0.4, shade=shade)


wood('timber', (0.210, 0.120, 0.064), (0.075, 0.038, 0.020), (0.36, 0.225, 0.125), 0.62, 6)
wood('boards', (0.300, 0.150, 0.072), (0.105, 0.045, 0.020), (0.47, 0.265, 0.135), 0.34, 9, boards=6)

# the shell's outside: growth lines across the picture, chalky, algae in the hollows
lines = np.sin(2 * np.pi * (ROW / RES * 9) + noise(1, 6, 1.8) * 1.3)
fine = np.sin(2 * np.pi * (ROW / RES * 41) + noise(1, 9, 1.8) * 2.2)
chalk, speck = noise(2, 18, 1.3), noise(24, 180, 0.8)
colour = mix((0.660, 0.300, 0.185), (0.800, 0.520, 0.360), grade(lines + 0.5 * chalk, -1.2, 1.5))
colour = mix(colour, (0.460, 0.130, 0.110), grade(fine + chalk, 0.7, 2.4) * 0.55)
colour = mix(colour, (0.150, 0.200, 0.085), grade(noise(2, 14, 1.4) - 0.3 * lines, 0.9, 2.3) * 0.75)
colour = mix(colour, (0.86, 0.78, 0.66), grade(speck, 1.7, 2.6) * 0.8)
stuff('shell', colour, 0.9 * lines + 0.4 * fine + 0.5 * speck + chalk * 0.6, 0.9, 0.66 + 0.10 * grade(chalk, -1, 1))

# mother of pearl: nearly white, clouds of rose and green, its sheen made by the shader
cloud, vein = noise(1, 7, 1.7), noise(3, 26, 1.4, 2.4)
colour = mix((0.86, 0.80, 0.80), (0.72, 0.84, 0.82), grade(cloud, -1.0, 1.0))
colour = mix(colour, (0.93, 0.74, 0.79), grade(noise(1, 8, 1.6), 0.2, 1.8) * 0.8) * (1 + 0.035 * vein[..., None])
stuff('pearl', colour, cloud * 0.5 + vein * 0.45, 0.7, 0.20 + 0.05 * grade(vein, -1, 1.5))

# mud with roots in it, wet
lump, grit = noise(3, 22, 1.3), noise(20, 180, 0.9)
colour = mix((0.082, 0.056, 0.032), (0.165, 0.118, 0.068), grade(lump + 0.5 * grit, -1.0, 1.8))
stuff('mud', colour, lump * 1.4 + grit * 0.6, 1.0, 0.42 + 0.18 * grade(lump, -0.6, 1.0))

tuft, fine = noise(8, 60, 1.0), noise(40, 200, 0.6)
colour = mix((0.060, 0.105, 0.030), (0.150, 0.235, 0.055), grade(tuft + 0.6 * fine, -1.2, 1.8))
colour = mix(colour, (0.210, 0.240, 0.060), grade(noise(2, 12, 1.4), 0.9, 2.2) * 0.7)
stuff('moss', colour, tuft * 0.9 + fine * 0.8, 1.0, 0.95)

# a leaf: veins that part from the middle; pale, as the model dyes it
d = np.abs(COL / RES * 2 - 1)
side = np.sin((ROW / RES * 8 + d * 1.6) * 2 * np.pi)
cloud, fine = noise(1, 10, 1.6), noise(20, 200, 0.8)
line = grade(side, 0.86, 1.0)
stuff('leaf', np.ones((RES, RES, 3)) * (0.86 + 0.07 * cloud + 0.03 * fine + 0.10 * line)[..., None], 1.1 * line + cloud * 0.35, 0.8, 0.74)

# what the model dyes
stuff('paint', np.ones((RES, RES, 3)) * (0.90 + 0.045 * cloud + 0.03 * fine)[..., None], fine * 0.25 + cloud * 0.3, 0.6, 0.62)
stuff('gloss', np.ones((RES, RES, 3)) * (0.93 + 0.03 * cloud)[..., None], cloud * 0.25, 0.4, 0.20)
weave = np.sin(ROW * np.pi / 2) * np.sin(COL * np.pi / 2)
stuff('cloth', np.ones((RES, RES, 3)) * (0.86 + 0.05 * cloud + 0.09 * weave)[..., None], weave * 0.35 + noise(3, 12) * 0.5, 0.9, 0.92)
worn = grade(noise(8, 60, 1.2), 0.7, 2.2)
stuff('brass', mix((0.86, 0.56, 0.19), (0.46, 0.25, 0.07), worn * 0.16) * (1 + 0.07 * cloud[..., None]), noise(3, 16) * 0.25 + fine * 0.06, 0.5, 0.25 + 0.10 * worn, 1.0)
save('white', np.ones((8, 8, 3)))
save('flat_normal', np.ones((8, 8, 1)) * np.array([0.5, 0.5, 1.0]))
save('plain_orm', np.ones((8, 8, 1)) * np.array([1.0, 0.5, 0.0]))
save('dark', np.zeros((8, 8, 3)))
