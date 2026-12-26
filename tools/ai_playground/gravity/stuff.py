"""python stuff.py <assets folder> <prints folder>: the wood of the great crate, two blocks before it repeats, its grain up the picture; and what is stencilled on it."""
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


out = sys.argv[1] + '/textures/room'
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


wood('pine', (0.400, 0.245, 0.120), (0.190, 0.095, 0.040), (0.570, 0.390, 0.215), 0.74, 5)
save('white', np.ones((4, 4, 3)))
save('dark', np.zeros((4, 4, 3)))
save('flat_normal', np.broadcast_to(np.array([0.5, 0.5, 1.0]), (4, 4, 3)))
save('plain_orm', np.broadcast_to(np.array([1.0, 0.8, 0.0]), (4, 4, 3)))
# what the numbers of the room are written in while the game runs (client.Board)
Image.new('RGBA', (4, 4), (0, 0, 0, 0)).save(f'{out}/board.png')
# the stencils, four in one picture, as black that is more or less there
sheet = Image.new('L', (1024, 1024), 0)
for name, at in (('stencil_up', (0, 0)), ('stencil_fragile', (512, 0)), ('stencil_number', (0, 512)), ('stencil_firework', (0, 768))):
    sheet.paste(Image.open(f'{sys.argv[2]}/{name}.png').convert('L'), at)
Image.merge('RGBA', (Image.new('L', sheet.size, 22), Image.new('L', sheet.size, 21), Image.new('L', sheet.size, 24), sheet)).save(f'{out}/stencils.png', optimize=True)
