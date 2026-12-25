"""python drawn.py <folder> [name...]: what is drawn and not modelled, for Blender to bake into the models."""
import os
import sys

import numpy as np
from PIL import Image

import motifs as m
from brush import Sheet

WHITE = np.array([0.930, 0.945, 0.955])
PALE = np.array([0.235, 0.395, 0.790])
DEEP = np.array([0.018, 0.045, 0.270])


def glazed(draw, w, h, seed):
    """Blue under a glaze, gilded."""
    s = Sheet(w, h, 3, (True, False))
    draw(s)
    ink, gold = s.ink(1.0, seed), np.clip(s.layer('gold'), 0, 1)[..., None]
    pale, deep = np.clip(ink * 2, 0, 1)[..., None], np.clip(ink * 2 - 1, 0, 1)[..., None]
    c = WHITE * (1 + 0.012 * s.noise(60, seed + 5)[..., None])
    c = c * (1 - pale) + PALE * pale
    c = c * (1 - deep) + DEEP * deep
    gold = gold * (1 - 0.8 * np.clip(ink * 3 - 2, 0, 1)[..., None])
    c = c * (1 - gold) + np.array([0.90, 0.64, 0.24]) * gold
    return Image.fromarray((np.clip(c, 0, 1) * 255 + 0.5).astype(np.uint8))


def jar():
    """Once round a jar, from its shoulders to its foot. Few and large, for it is a small jar."""
    def draw(s):
        h = s.h
        m.bands(s, 0.03 * h, (0, 7, 0.9), (13, 3, 0.7))
        m.leaves(s, 0.06 * h, 0.20 * h, 16, 5, False)
        m.scroll(s, 0.22 * h, 0.76 * h, 4, 7, 'peony', 0.30)
        m.bands(s, 0.79 * h, (0, 7, 0.9), (13, 3, 0.7))
        m.leaves(s, 0.82 * h, 0.985 * h, 14, 5)
    return glazed(draw, 1536, 768, 3)


def hat():
    """A hat's crown, from its knob to its brim."""
    def draw(s):
        h = s.h
        m.leaves(s, 0.02 * h, 0.40 * h, 12, 5, False)
        m.bands(s, 0.42 * h, (0, 6, 0.9), (11, 3, 0.7))
        m.scroll(s, 0.46 * h, 0.80 * h, 7, 5, 'lotus', 0.32)
        m.bands(s, 0.84 * h, (0, 6, 0.9))
        m.fret(s, 0.87 * h, 0.985 * h, 32, 5)
    return glazed(draw, 1536, 512, 8)


DRAWINGS = {'jar': jar, 'hat': hat}

if __name__ == '__main__':
    os.makedirs(sys.argv[1], exist_ok=True)
    for name in sys.argv[2:] or DRAWINGS:
        DRAWINGS[name]().save(f'{sys.argv[1]}/{name}.png')
        print('drawn', name)
