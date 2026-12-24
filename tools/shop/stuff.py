"""python stuff.py <assets folder>: what the shop is built of, as pictures that repeat every two blocks.

Wood runs up the picture. paint and gloss are pale: the model's own colours dye them.
"""
import os
import sys

import numpy as np
from PIL import Image
from scipy.ndimage import map_coordinates

RES = 512
rng = np.random.default_rng(21)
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


out = sys.argv[1] + '/textures/shop'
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


wood('timber', (0.225, 0.115, 0.052), (0.085, 0.038, 0.016), (0.36, 0.205, 0.100), 0.62, 6)
wood('boards', (0.330, 0.180, 0.082), (0.130, 0.060, 0.026), (0.48, 0.290, 0.145), 0.55, 9, boards=5)
wood('shingle', (0.300, 0.118, 0.070), (0.110, 0.040, 0.026), (0.46, 0.225, 0.140), 0.75, 8)

# bark: ridges that run up, part and meet again, moss in some of the furrows
x = noise(5, 26, 1.1, 3.2)
x = warped(x, noise(2, 9, 1.8) * 9, noise(2, 9, 1.8) * 9)
ridge = 1 - np.abs(np.clip(x, -2, 2)) / 2
crack = grade(np.abs(x), 0.42, 0.02)
flakes = noise(20, 120, 1.0, 1.6)
high = 1.6 * ridge - 3.4 * crack + 0.45 * flakes + noise(3, 12, 1.4, 2) * 0.8
colour = mix((0.175, 0.110, 0.066), (0.275, 0.190, 0.125), grade(flakes + 0.5 * noise(2, 8), -0.8, 1.8))
colour = mix(colour, (0.030, 0.017, 0.010), crack * 0.92)
moss = grade(noise(1, 7, 1.5), 0.35, 1.5) * grade(noise(10, 90, 1.0), -0.8, 0.8)
colour = mix(colour, (0.105, 0.165, 0.038), moss * 0.75)
stuff('bark', colour, high, 1.0, 0.88, shade=1 - 0.55 * crack)

# the inside of the trunk: smoothed heartwood, rings showing as long flames
lines, fibre = grain(9, 22)
colour = mix((0.400, 0.235, 0.115), (0.290, 0.155, 0.070), grade(-lines, 0.0, 1.0) * 0.6)
colour = mix(colour, (0.120, 0.055, 0.024), 0.35 * grade(fibre, 0.4, 2.2)) * (1 + 0.10 * noise(1, 5)[..., None])
stuff('heart', colour, 0.5 * lines + 0.4 * fibre, 0.6, 0.66)

# ground: moss and short grass over earth
tuft, fine = noise(8, 60, 1.0), noise(40, 200, 0.6)
colour = mix((0.075, 0.130, 0.028), (0.170, 0.255, 0.060), grade(tuft + 0.6 * fine, -1.2, 1.8))
colour = mix(colour, (0.130, 0.080, 0.042), grade(noise(1, 9, 1.4), 1.0, 2.2) * 0.8)
stuff('moss', colour, tuft * 0.9 + fine * 0.8, 1.0, 0.95)

# river stone
cloud, fine = noise(1, 12, 1.5), noise(20, 180, 0.9)
colour = mix((0.200, 0.205, 0.205), (0.360, 0.355, 0.335), grade(cloud, -1.5, 1.6)) * (1 + 0.10 * fine[..., None])
stuff('stone', colour, fine * 0.35 + cloud * 0.6, 0.9, 0.80)

# what the model dyes
fine, cloud = noise(20, 200, 0.8), noise(1, 10, 1.6)
stuff('paint', np.ones((RES, RES, 3)) * (0.90 + 0.045 * cloud + 0.03 * fine)[..., None], fine * 0.25 + cloud * 0.3, 0.6, 0.70)
stuff('gloss', np.ones((RES, RES, 3)) * (0.93 + 0.03 * cloud)[..., None], cloud * 0.25, 0.4, 0.16)
weave = np.sin(ROW * np.pi / 2) * np.sin(COL * np.pi / 2)
stuff('cloth', np.ones((RES, RES, 3)) * (0.86 + 0.05 * cloud + 0.09 * weave)[..., None], weave * 0.35 + noise(3, 12) * 0.5, 0.9, 0.92)
worn = grade(noise(8, 60, 1.2), 0.7, 2.2)
stuff('brass', mix((0.86, 0.56, 0.19), (0.46, 0.25, 0.07), worn * 0.16) * (1 + 0.07 * cloud[..., None]), noise(3, 16) * 0.25 + fine * 0.06, 0.5, 0.27 + 0.10 * worn, 1.0)
stuff('iron', mix((0.115, 0.112, 0.118), (0.22, 0.13, 0.08), worn * 0.6), noise(3, 30, 1.0) * 0.6, 0.8, 0.50 + 0.2 * worn, 0.85)
save('lamp', np.ones((8, 8, 1)) * np.array([1.0, 0.72, 0.32]), True)
save('flat_normal', np.ones((8, 8, 1)) * np.array([0.5, 0.5, 1.0]))
save('plain_orm', np.ones((8, 8, 1)) * np.array([1.0, 0.5, 0.0]))
save('dark', np.zeros((8, 8, 3)))


# flaws, each a small picture laid over a good's skin
RES = 256
F = np.fft.fftfreq(RES) * RES
FX, FY = np.meshgrid(F, F)
ROW, COL = np.mgrid[0:RES, 0:RES].astype(float)
X, Y = COL / RES * 2 - 1, 1 - ROW / RES * 2
R = np.hypot(X, Y)


def flaw(name, colour, alpha):
    x = np.dstack([srgb(np.broadcast_to(colour, (RES, RES, 3))), np.clip(alpha, 0, 1) * grade(R, 0.99, 0.86)])
    Image.fromarray((np.clip(x, 0, 1) * 255 + 0.5).astype(np.uint8), 'RGBA').save(f'{out}/flaw_{name}.png', optimize=True)


def near(points):
    """How far each pixel is from a broken line."""
    best = np.full((RES, RES), 9.0)
    for (ax, ay), (bx, by) in zip(points, points[1:]):
        dx, dy = bx - ax, by - ay
        t = np.clip(((X - ax) * dx + (Y - ay) * dy) / max(dx * dx + dy * dy, 1e-9), 0, 1)
        best = np.minimum(best, np.hypot(X - ax - t * dx, Y - ay - t * dy) + 0.012 * t * 0)
    return best


def walk(at, way, long, step=0.09, turn=0.55):
    line = [at]
    while long > 0:
        way += rng.normal(0, turn)
        at = (at[0] + step * np.cos(way), at[1] + step * np.sin(way))
        line.append(at)
        long -= step
    return line


# a crack that forks
dark, pale = np.zeros((RES, RES)), np.zeros((RES, RES))
stem = walk((-0.62, 0.52), -0.7, 1.55, turn=0.42)
lines = [(stem, 0.030)] + [(walk(stem[k], -0.7 + s * 0.95, long, turn=0.35), 0.017) for k, s, long in ((4, 1, 0.55), (7, -1, 0.62), (11, 1, 0.40), (13, -1, 0.35))]
for line, wide in lines:
    d = near(line)
    dark = np.maximum(dark, grade(d, wide, wide * 0.45))
    pale = np.maximum(pale, grade(d, wide * 3.4, wide * 0.8))
flaw('crack', mix((0.62, 0.58, 0.54), (0.012, 0.010, 0.012), dark), np.maximum(dark, 0.42 * pale))

# mould: furry islands, white at the rim and green within
bed = noise(2, 9, 1.4) * 0.30 + 0.62 - R * 1.15
fur = noise(20, 120, 0.7)
isle = grade(bed + 0.05 * fur, 0.0, 0.16)
inner = grade(bed + 0.09 * fur, 0.12, 0.42)
colour = mix((0.62, 0.66, 0.58), (0.060, 0.150, 0.095), inner) * (1 + 0.16 * fur[..., None])
flaw('mould', colour, isle * (0.86 + 0.10 * fur))

# a moth's hole, its edge gnawed and paler
edge = 0.40 + 0.10 * np.sin(3 * np.arctan2(Y, X) + 1) + 0.045 * np.sin(11 * np.arctan2(Y, X)) + 0.03 * noise(8, 60, 0.8)
small = np.hypot(X - 0.62, Y + 0.50) - 0.13 - 0.02 * noise(8, 60, 0.8)
gap = np.minimum(R - edge, small)
threads = (np.abs(np.sin(X * 42)) > 0.86) | (np.abs(np.sin(Y * 42)) > 0.86)
rim_ = grade(gap, 0.13, 0.0)
flaw('hole', mix((0.52, 0.44, 0.34), (0.010, 0.008, 0.008), grade(gap, 0.012, -0.012) * np.where(threads & (gap > -0.09), 0.35, 1.0)), np.maximum(grade(gap, 0.014, -0.014), rim_ * 0.65))

# paint knocked off, the bare wood under it
edge = 0.46 + 0.16 * np.sin(2 * np.arctan2(Y, X) + 0.5) + 0.07 * np.sin(7 * np.arctan2(Y, X)) + 0.035 * noise(6, 50, 0.9)
bare = grade(R - edge, 0.012, -0.012)
scratch = np.maximum(grade(near([(-0.85, -0.55), (0.55, 0.70)]), 0.022, 0.008), grade(near([(-0.70, -0.75), (0.80, 0.42)]), 0.016, 0.006))
grain_ = noise(4, 90, 0.9, 9)
flaw('chip', mix((0.60, 0.42, 0.23), (0.34, 0.20, 0.09), grade(grain_, 0, 1.6)) * (1 - 0.55 * grade(R - edge, -0.07, 0.0) * grade(-Y, -0.2, 0.6))[..., None], np.maximum(bare, scratch * 0.8))

# rust in blisters
bed = noise(3, 16, 1.2) * 0.26 + 0.55 - R
fur = noise(20, 110, 0.6)
flaw('rust', mix((0.40, 0.125, 0.030), (0.105, 0.030, 0.012), grade(noise(6, 40, 0.8) + bed, 0.2, 1.3)) * (1 + 0.22 * fur[..., None]), grade(bed + 0.05 * fur, 0.0, 0.14))
