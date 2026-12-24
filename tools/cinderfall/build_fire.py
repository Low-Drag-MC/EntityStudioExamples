"""Makes the pictures every fire of the example but the dragon's own breath is drawn with (shaders/core/blaze.fsh):

    python tools/cinderfall/build_fire.py [picture ...]

Each is a book of frames, row by row, one of a burning gas simulated in a box (fire_sim.py): red how hot, green how much
of it is smoke, alpha how much it hides. FlameFx.java names how the pages of each are laid out.

    stand  a fire that stands on the ground for good, 2 of them; goes round
    wall   a row of them; goes round, and on from its right edge at its left
    lick   a piece of fire on its way up, tearing apart, 4 of them
    burst  a ball of fire breaking open and turning to smoke, 3 of them

Needs numpy, scipy, numba and pillow (made with 2.4.6, 1.18.1, 0.68.1 and 12.2.0); about two minutes on 24 threads. The
sums are worked out in whichever order is fastest, so with another numba or processor the flames come out as other ones,
of the same kind."""
import os
import pathlib
import subprocess
import sys

import numpy
from PIL import Image

OUT = pathlib.Path(__file__).parents[2] / 'src/main/resources/assets/es_examples_cinderfall/textures/fx/fire'
WORK = pathlib.Path(__file__).parents[2] / 'build/fire'
# read as numba is loaded: what it compiles is kept there and not beside this
os.environ.setdefault('NUMBA_CACHE_DIR', str(WORK / 'numba'))

from fire_sim import Gas, waves  # noqa: E402

STEP = 1 / 40
# of a fire that goes round: its frames, one a tick, and those its end is faded into its beginning over
ROUND, FADES = 48, 10


def bed(size, seed, wide, deep, long, burns, lift, curl, sway, push, crop):
    """Fire off a bed that burns in patches which come and go, thinner to its rim."""
    gas = Gas(size, seed)
    patches, gusts = waves(gas.random, 12, long), [waves(gas.random, 8, 26) for _ in range(2)]
    dx, dz = gas.x - size[0] / 2, gas.z - size[2] / 2
    out = numpy.sqrt((dx / wide) ** 2 + (dz / deep) ** 2)
    high = numpy.clip(gas.y / 45, 0, 1)
    draws = numpy.where(gas.y < 9, -numpy.clip(out - 0.3, 0, 1) * 200 * STEP, 0) / numpy.maximum(numpy.hypot(dx, dz), 1)
    frames = []
    for i in range(50 + 2 * (ROUND + FADES)):
        t = gas.time
        patch = patches(gas.x, gas.y - 30 * t, gas.z, t)
        amount = numpy.clip(1 + 0.55 * patch - 1.1 * out ** 2, 0, 1) * numpy.clip((8 - gas.y) / 3, 0, 1)
        gas.fuel = numpy.maximum(gas.fuel, amount.astype(numpy.float32))
        gas.v += (amount * push * 6 * STEP).astype(numpy.float32)
        gas.u += (dx * draws + 3 * sway * STEP * high * gusts[0](gas.x, gas.y - 45 * t, gas.z)).astype(numpy.float32)
        gas.w += (dz * draws + 3 * sway * STEP * high * gusts[1](gas.x, gas.y - 45 * t, gas.z)).astype(numpy.float32)
        gas.step(STEP, burns=burns, lift=lift, curl=curl, drag=0.7)
        if i >= 50 and i % 2 == 0:
            frames.append(gas.seen(thick=0.13, above=0.22))
    foot = int(0.22 * (size[2] / 2 - deep)) + 1
    return [f[len(f) - foot - crop[1]:len(f) - foot, (size[0] - crop[0]) // 2:(size[0] + crop[0]) // 2]
            for f in goes_round(frames)]


def goes_round(frames):
    return [frames[i] if i >= FADES else frames[i] * (i / FADES) + frames[i + ROUND] * (1 - i / FADES)
            for i in range(ROUND)]


def stand(seed):
    which = {1: dict(seed=3, wide=16, deep=16, long=7, burns=0.9, lift=160, curl=3.4, sway=55, push=10),
             2: dict(seed=8, wide=14, deep=14, long=11, burns=1.05, lift=210, curl=2.2, sway=38, push=16)}[seed]
    return bed((72, 112, 64), crop=(64, 80), **which)


def wall(seed):
    """Like a bed that never ends to either side, of fires that are taller here and lower there."""
    size = (160, 96, 48)
    gas = Gas(size, 4, round=True)
    patches, tall = waves(gas.random, 16, 12, round=160), waves(gas.random, 5, 55, (0.6, 1.8), round=160)
    gusts = [waves(gas.random, 10, 26, round=160) for _ in range(2)]
    dz = gas.z - 24
    high = numpy.clip(gas.y / 45, 0, 1)
    frames = []
    for i in range(50 + 2 * (ROUND + FADES)):
        t = gas.time
        amount = 0.85 + 0.5 * patches(gas.x, gas.y - 30 * t, gas.z, t) + 0.35 * tall(gas.x, 0, 0, t) - 1.1 * (dz / 12) ** 2
        amount = numpy.clip(amount, 0, 1) * numpy.clip((7 - gas.y) / 3, 0, 1)
        gas.fuel = numpy.maximum(gas.fuel, amount.astype(numpy.float32))
        gas.v += (amount * 90 * STEP).astype(numpy.float32)
        for q, gust in zip((gas.u, gas.w), gusts):
            q += (150 * STEP * high * gust(gas.x, gas.y - 45 * t, gas.z)).astype(numpy.float32)
        gas.step(STEP, burns=1.05, lift=210, curl=2.6, drag=0.7)
        if i >= 50 and i % 2 == 0:
            frames.append(gas.seen(thick=0.13, above=0.22)[-79:-3])
    return goes_round(frames)


def lick(seed):
    gas = Gas((56, 120, 56), 20 + seed)
    bumps, fine = waves(gas.random, 16, 13), waves(gas.random, 16, 6)
    stirs = [waves(gas.random, 16, 14) for _ in range(3)]
    dx, dy, dz = gas.x - 28, gas.y - 30, gas.z - 28
    out = numpy.sqrt(dx ** 2 + dz ** 2) / (4 + 5.5 * numpy.clip(1 - dy / 26, 0, 1.4)) + (numpy.abs(dy) / 25) ** 3
    bump = 0.4 * bumps(gas.x, 0.45 * gas.y, gas.z) + 0.2 * fine(gas.x, 0.45 * gas.y, gas.z)
    gas.fuel = numpy.clip((1 + bump - out) * 1.6, 0, 1).astype(numpy.float32)
    near = numpy.exp(-(out / 1.6) ** 4)
    # its head runs on ahead of its foot
    for q, stir, up in zip((gas.u, gas.v, gas.w), stirs, (0, 26 + 1.3 * dy, 0)):
        q += (near * (up + 24 * stir(gas.x, gas.y, gas.z))).astype(numpy.float32)
    gas.u, gas.v, gas.w = gas.even(gas.u, gas.v, gas.w, None)
    frames = []
    for i in range(48):
        gas.step(STEP * 0.6, burns=1.12, lift=150, curl=3.0, drag=0.8, smokes=0.4)
        if i % 2 == 0:
            frames.append(gas.seen(thick=0.17, soot=0.02)[-100:-4])
    return frames


def burst(seed):
    gas = Gas((80, 96, 80), 40 + seed)
    bumps, fine = waves(gas.random, 18, 15), waves(gas.random, 18, 7)
    stirs = [waves(gas.random, 18, 12) for _ in range(3)]
    ways = gas.x - 40, gas.y - 34, gas.z - 40
    out = numpy.sqrt(sum(q * q for q in ways))
    bump = 0.24 * bumps(gas.x, gas.y, gas.z) + 0.1 * fine(gas.x, gas.y, gas.z)
    gas.fuel = numpy.clip((15 * (1 + bump) - out) / 3, 0, 1).astype(numpy.float32)
    near = numpy.exp(-(out / 20) ** 4)
    for q, way, stir, up in zip((gas.u, gas.v, gas.w), ways, stirs, (0, 14, 0)):
        q += (near * (up + 6 * way + 34 * stir(gas.x, gas.y, gas.z))).astype(numpy.float32)
    gas.u, gas.v, gas.w = gas.even(gas.u, gas.v, gas.w, None)
    frames = []
    for i in range(48):
        gas.step(STEP, burns=0.95, lift=95, curl=2.2, swells=5 * max(0, 1 - i / 10), drag=1.4, smokes=3, thins=0.3)
        if i % 2 == 0:
            frames.append(gas.seen(thick=0.16, soot=0.07)[-84:-4])
    return frames


# how many of each, and how many pages stand side by side
BOOKS = {'stand': (stand, 2, 12), 'wall': (wall, 1, 8), 'lick': (lick, 4, 12), 'burst': (burst, 3, 9)}


def bind(name):
    _, count, across = BOOKS[name]
    pages = [page for i in range(count) for page in numpy.load(WORK / f'{name}{i + 1}.npy')]
    tall, wide = pages[0].shape[:2]
    book = numpy.zeros((-(-len(pages) // across) * tall, across * wide, 4), numpy.float32)
    # nothing is cut off at the edge of a page, but what goes on at its other side
    x, y = numpy.arange(wide), numpy.arange(tall)
    rim = numpy.repeat(numpy.clip((y + 0.5) / 6, 0, 1)[:, None], wide, axis=1)
    if name != 'wall':
        rim = numpy.minimum(rim, numpy.clip((numpy.minimum(x, wide - 1 - x) + 0.5) / 4, 0, 1)[None])
    for i, page in enumerate(pages):
        hides = numpy.maximum(page[..., 1], 1e-4)
        at = numpy.s_[i // across * tall:(i // across + 1) * tall, i % across * wide:(i % across + 1) * wide]
        # a pixel is there or it is not, but for its smoke
        firm = numpy.clip((hides * rim - 0.06) / 0.94, 0, 1)
        book[at] = numpy.stack([page[..., 0] / numpy.maximum(hides - page[..., 2], 1e-4), page[..., 2] / hides,
                                numpy.zeros_like(hides), firm], axis=-1)
    OUT.mkdir(parents=True, exist_ok=True)
    Image.fromarray((numpy.clip(book, 0, 1) * 255 + 0.5).astype(numpy.uint8)).save(OUT / f'{name}.png', optimize=True)
    print(name, len(pages), 'pages of', wide, 'x', tall, '=', book.shape[1], 'x', book.shape[0])


def main(names):
    WORK.mkdir(parents=True, exist_ok=True)
    if len(names) == 1 and names[0][-1].isdigit():
        name, seed = names[0][:-1], int(names[0][-1])
        numpy.save(WORK / f'{names[0]}.npy', numpy.array(BOOKS[name][0](seed), numpy.float32))
        return
    names = names or list(BOOKS)
    jobs = [subprocess.Popen([sys.executable, __file__, f'{name}{i + 1}'])
            for name in names for i in range(BOOKS[name][1])]
    if any([job.wait() for job in jobs]):
        sys.exit('one of them failed')
    for name in names:
        bind(name)


main(sys.argv[1:])
