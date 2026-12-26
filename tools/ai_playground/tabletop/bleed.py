"""python bleed.py <assets folder>: gives the clear part of the photographs the colour of what is beside it, so that their
smaller copies get no dark rim."""
import glob
import os
import sys

import numpy as np
from PIL import Image, ImageFilter

for path in glob.glob(sys.argv[1] + '/textures/gui/*.png'):
    if os.path.basename(path).startswith(('panel_', 'card', 'ribbon', 'floor', 'poster')):
        continue
    image = Image.open(path).convert('RGBA')
    a = np.asarray(image).astype(np.float32) / 255
    alpha = a[..., 3:]
    colour, weight = a[..., :3] * alpha, alpha.copy()
    out = a.copy()
    for r in (2, 5, 12):
        near = np.dstack([np.asarray(Image.fromarray((c * 255).astype(np.uint8)).filter(ImageFilter.GaussianBlur(r))).astype(np.float32)
                          for c in (colour[..., 0], colour[..., 1], colour[..., 2], weight[..., 0])]) / 255
        found = (near[..., 3:] > 0.03) & (out[..., 3:] < 0.02) & (out[..., :3].sum(axis=2, keepdims=True) < 0.01)
        out[..., :3] = np.where(found, np.clip(near[..., :3] / np.maximum(near[..., 3:], 0.03), 0, 1), out[..., :3])
    Image.fromarray((out * 255 + 0.5).clip(0, 255).astype(np.uint8), 'RGBA').save(path, optimize=True)
