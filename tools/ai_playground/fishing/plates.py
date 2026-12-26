"""python plates.py <photographs folder> <assets folder>: the album's plates out of the fishes' photographs: each in water colour and ink, and its bare shape in pencil."""
import glob
import os
import sys

import numpy as np
from PIL import Image
from scipy.ndimage import distance_transform_edt, gaussian_filter, map_coordinates, uniform_filter

INK = np.array([0.17, 0.11, 0.085])
LEAD = np.array([0.30, 0.27, 0.27])


def noise(rng, shape, cells, layers=4):
    out, much = np.zeros(shape), 0
    for k in range(layers):
        n = cells * 2 ** k
        grid = rng.random((max(2, n * shape[0] // shape[1] + 1), n + 1))
        out += np.asarray(Image.fromarray((grid * 255).astype(np.uint8)).resize((shape[1], shape[0]), Image.BICUBIC), float) / 255 * 0.5 ** k
        much += 0.5 ** k
    return out / much


def step(a, b, x):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def brushed(rgb, r):
    """Of the four squares about each dot the calmest: flat strokes with firm edges."""
    light = rgb.mean(2)
    size = r + 1
    best, out = np.full(light.shape, 9.0), rgb.copy()
    for oy in (-1, 1):
        for ox in (-1, 1):
            origin = (oy * (size // 2), ox * (size // 2))
            mean = uniform_filter(light, size, origin=origin)
            calm = uniform_filter(light * light, size, origin=origin) - mean * mean
            tone = np.dstack([uniform_filter(rgb[..., i], size, origin=origin) for i in range(3)])
            out = np.where((calm < best)[..., None], tone, out)
            best = np.minimum(best, calm)
    return out


def lines(light, alpha, wide):
    """Where the light changes, as a pen would follow it."""
    a, b = gaussian_filter(light, wide), gaussian_filter(light, wide * 1.7)
    return step(0.012, 0.055, b - a) * alpha


def bent(image, rng, much):
    h, w = image.shape[:2]
    y, x = np.mgrid[0:h, 0:w].astype(float)
    y += (noise(rng, (h, w), 9, 2) - 0.5) * 2 * much
    x += (noise(rng, (h, w), 9, 2) - 0.5) * 2 * much
    if image.ndim == 2:
        return map_coordinates(image, (y, x), order=1, mode='nearest')
    return np.dstack([map_coordinates(image[..., i], (y, x), order=1, mode='nearest') for i in range(image.shape[2])])


def keep(rgb, alpha, path):
    soft = gaussian_filter(alpha, 3)
    near = np.dstack([gaussian_filter(rgb[..., i] * alpha, 3) for i in range(3)]) / np.maximum(soft, 1e-4)[..., None]
    rgb = np.where(alpha[..., None] > 0.01, rgb, near)
    Image.fromarray((np.clip(np.dstack([rgb, alpha]), 0, 1) * 255 + 0.5).astype(np.uint8), 'RGBA').save(path, optimize=True)


def plate(path, out, seed):
    name = os.path.splitext(os.path.basename(path))[0]
    photo = np.asarray(Image.open(path).convert('RGBA'), float) / 255
    # room for what runs over the edge
    photo = np.pad(photo, ((10, 10), (20, 20), (0, 0)))
    photo = np.asarray(Image.fromarray((photo * 255).astype(np.uint8), 'RGBA').resize((576, 288), Image.LANCZOS), float) / 255
    rng = np.random.default_rng(seed)
    alpha = photo[..., 3]
    paper = np.array([0.95, 0.90, 0.78])
    rgb = photo[..., :3] * alpha[..., None] + paper * (1 - alpha)[..., None]
    light = rgb.mean(2)
    wash = brushed(brushed(rgb, 4), 6)
    tone = wash.mean(2, keepdims=True)
    wash = np.clip(tone + (wash - tone) * 1.22, 0, 1)
    # light runs out into the paper, the dark is never black
    wash = 0.10 + 0.90 * wash ** 0.86
    wash = wash * (0.86 + 0.14 * paper)
    h, w = alpha.shape
    grain, pools = noise(rng, (h, w), 90, 2), noise(rng, (h, w), 7, 3)
    wash *= (0.90 + 0.20 * grain)[..., None]
    wash = wash + (paper - wash) * (0.26 * step(0.48, 0.75, pools))[..., None]
    inside = distance_transform_edt(alpha > 0.5)
    wash *= (1 - 0.22 * np.exp(-(inside / 3.0) ** 2))[..., None]
    # colour does not end where the pen says it does
    wash, spread = bent(wash, rng, 5), bent(alpha, rng, 5)
    cover = np.clip(gaussian_filter(spread, 1.0), 0, 1) * (0.80 + 0.16 * (1 - pools))
    pen = np.maximum(lines(light, alpha, 1.1), 0.75 * lines(light, alpha, 2.0))
    rim = np.clip(1.5 - np.abs(distance_transform_edt(alpha > 0.5) - distance_transform_edt(alpha <= 0.5)) / (0.85 + 0.9 * noise(rng, (h, w), 12, 2)), 0, 1)
    pen = np.clip(np.maximum(bent(pen, rng, 1.2) * 0.80, bent(rim, rng, 1.2) * 0.92), 0, 1) * (0.72 + 0.28 * noise(rng, (h, w), 40, 2))
    whole = pen + cover * (1 - pen)
    keep((INK * pen[..., None] + wash * (cover * (1 - pen))[..., None]) / np.maximum(whole, 1e-4)[..., None], whole, f'{out}/{name}.png')
    # nobody has seen it yet: an outline, drawn twice, and strokes that say where it is dark
    far = distance_transform_edt(alpha > 0.5) - distance_transform_edt(alpha <= 0.5)
    lead = np.zeros((h, w))
    for k in range(2):
        line = np.clip(1.35 - np.abs(bent(far, rng, 3.2)) / 1.1, 0, 1)
        lead = np.maximum(lead, line * step(0.30, 0.42, noise(rng, (h, w), 16, 2)) * (0.85 - 0.25 * k))
    y, x = np.mgrid[0:h, 0:w].astype(float)
    x += 5 * noise(rng, (h, w), 5, 2)
    hatch = np.clip(1.2 - np.abs(((x + y * 0.75) % 9.0) - 4.5) / 0.9, 0, 1) * step(4, 9, far) * step(0.40, 0.62, noise(rng, (h, w), 11, 2))
    lead = np.maximum(lead, 0.50 * hatch) * (0.60 + 0.55 * noise(rng, (h, w), 150, 1))
    keep(np.broadcast_to(LEAD, (h, w, 3)).copy(), np.clip(np.maximum(lead, 0.10 * step(-2, 3, far)), 0, 1), f'{out}/{name}_shape.png')
    print(name)


if __name__ == '__main__':
    out = sys.argv[2] + '/textures/gui/fish'
    os.makedirs(out, exist_ok=True)
    for i, path in enumerate(sorted(glob.glob(sys.argv[1] + '/*.png'))):
        plate(path, out, i + 1)
