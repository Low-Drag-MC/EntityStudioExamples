"""python stone.py <assets folder>: the court's stone, metal and cloth as pictures that repeat every two blocks.

The colours are kit.COURTS', so that the court and the statues baked in Blender are of one stone.
"""
import ast
import os
import sys

import numpy as np
from PIL import Image
from scipy.ndimage import map_coordinates

RES = 512
rng = np.random.default_rng(11)
F = np.fft.fftfreq(RES) * RES
R = np.hypot(*np.meshgrid(F, F))


def noise(low, high, fall=1.7):
    keep = (R >= low) & (R <= high)
    size = np.where(keep, 1 / np.maximum(R, 1) ** fall, 0)
    x = np.fft.ifft2(np.fft.fft2(rng.standard_normal((RES, RES))) * size).real
    return (x - x.mean()) / x.std()


def warped(x, dx, dy):
    row, col = np.mgrid[0:RES, 0:RES].astype(float)
    return map_coordinates(x, [row + dy, col + dx], order=1, mode='grid-wrap')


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


def veins(scale, thin, broken, bend=34):
    """Where a slow field crosses its middle, as wide as its slope is gentle, and fading in and out along the way."""
    x = noise(scale, scale * 3, 2.4)
    x = warped(x, noise(2, 6, 2.0) * bend, noise(2, 6, 2.0) * bend)
    x = warped(x, noise(8, 40, 1.8) * 2.2, noise(8, 40, 1.8) * 2.2)
    dy, dx = np.gradient(np.pad(x, 1, mode='wrap'))
    slope = np.hypot(dy, dx)[1:-1, 1:-1]
    wide = thin * RES * (0.5 + 0.9 * grade(noise(2, 6), -1, 1.5))
    line = 1 - grade(np.abs(x) / (slope + 0.006), 0.0, wide)
    return line * grade(noise(2, 5), broken, broken + 1.1)


def courts():
    """COURTS out of kit.py, which itself only Blender can load."""
    path = os.path.join(os.path.dirname(os.path.abspath(__file__)), 'kit.py')
    tree = ast.parse(open(path, encoding='utf-8').read())
    for node in tree.body:
        if isinstance(node, ast.Assign) and node.targets[0].id == 'COURTS':
            return eval(compile(ast.Expression(node.value), path, 'eval'), {'dict': dict})
    raise SystemExit('no COURTS in kit.py')


out = sys.argv[1] + '/textures/court'
os.makedirs(out, exist_ok=True)


def save(name, x, colour=False):
    x = srgb(x) if colour else np.clip(x, 0, 1)
    Image.fromarray((x * 255 + 0.5).astype(np.uint8)).save(f'{out}/{name}.png', optimize=True)


looks = courts()
for material in ('stone', 'stone2', 'metal', 'cloth'):
    cloud, fine, grime = noise(1, 10, 1.6), noise(20, 160, 1.0), noise(4, 60, 1.4)
    if material.startswith('stone'):
        line = np.maximum(veins(1 if material == 'stone' else 2, 0.0085, -0.9), 0.5 * veins(3, 0.005, -0.6))
        high = fine * 0.10 + grime * 0.16 - line * 0.35
        strength, wear = 1.0, 0.5
    elif material == 'metal':
        line = grade(noise(8, 50, 1.2), 0.9, 2.2) * 0.6
        high = fine * 0.05 + grime * 0.12 + noise(3, 14) * 0.45
        strength, wear = 0.8, 0.45
    else:
        row, col = np.mgrid[0:RES, 0:RES]
        weave = np.sin(row * np.pi / 2) * np.sin(col * np.pi / 2)
        line = np.zeros((RES, RES))
        high = weave * 0.25 + grime * 0.12 + noise(2, 8) * 0.4
        strength, wear = 0.9, 0.3
    save(material + '_normal', bumps(high, strength))
    rough = looks['ivory'][material]['rough'] + 0.10 * grime * 0.5 + 0.06 * line
    save(material + '_orm', np.stack([1 - 0.25 * line, rough, np.full_like(rough, looks['ivory'][material]['metal'])], axis=-1))
    for court, look in looks.items():
        c = look[material]
        base = np.asarray(c['base'])
        x = mix(base * 0.74, base * 1.08, grade(cloud, -1.8, 1.6))
        x = mix(x, np.asarray(c['dirt']), wear * 0.45 * grade(grime, 0.7, 2.6)[...])
        x = mix(x, c['vein'], line * (0.85 if material.startswith('stone') else 0.4))
        x = x * (1 + 0.03 * fine[..., None])
        save(f'{court}_{material}', x, True)
        if court == 'ember' and material == 'stone':
            save('ember_stone_glow', mix((0, 0, 0), look['glow'], grade(line, 0.55, 1.0) * grade(noise(1, 5), 0.2, 1.4) * 0.8), True)
for court, look in looks.items():
    flat = np.ones((8, 8, 1)) * np.asarray(look['glow'])
    save(court + '_glow', flat, True)
save('glow_orm', np.ones((8, 8, 1)) * np.array([1.0, 0.5, 0.0]))
save('flat_normal', np.ones((8, 8, 1)) * np.array([0.5, 0.5, 1.0]))
save('dark', np.zeros((8, 8, 3)))
