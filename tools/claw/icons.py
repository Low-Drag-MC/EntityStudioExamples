"""python icons.py <portraits folder> <assets folder>: the toys' photographs as the interface shows them: cut to the toy, with a light rim."""
import os
import sys

import numpy as np
from PIL import Image
from scipy.ndimage import gaussian_filter, maximum_filter

FROM, OUT = sys.argv[1], sys.argv[2] + '/textures/gui'
SIZE = 128
os.makedirs(OUT, exist_ok=True)
for file in sorted(os.listdir(FROM)):
    image = Image.open(f'{FROM}/{file}').convert('RGBA')
    image = image.crop(image.getchannel('A').point(lambda a: 255 if a > 12 else 0).getbbox())
    k = (SIZE - 12) / max(image.size)
    small = image.resize((max(1, round(image.width * k)), max(1, round(image.height * k))), Image.LANCZOS)
    page = Image.new('RGBA', (SIZE, SIZE))
    page.paste(small, ((SIZE - small.width) // 2, (SIZE - small.height) // 2))
    a = np.asarray(page, float) / 255
    alpha = a[..., 3]
    # a photograph taken in a dark place: brighter, and with more colour
    rgb = np.clip(a[..., :3], 0, 1) ** 0.80
    grey = rgb @ np.array((0.3, 0.6, 0.1))
    rgb = np.clip(grey[..., None] + (rgb - grey[..., None]) * 1.18, 0, 1)
    rim = np.clip(gaussian_filter(maximum_filter(alpha, 5), 0.8), 0, 1)
    whole = rgb * alpha[..., None] + np.array((1.0, 0.96, 0.88)) * (rim * (1 - alpha))[..., None]
    out = alpha + rim * (1 - alpha)
    whole = whole / np.maximum(out, 1e-4)[..., None]
    Image.fromarray((np.dstack([np.clip(whole, 0, 1), out]) * 255 + 0.5).astype(np.uint8), 'RGBA').save(f'{OUT}/toy_{file}', optimize=True)
    print(file)
