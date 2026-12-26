"""What breaks: vases, teapots and the Great Urn. The most heard sounds of the game."""
import numpy as np

import china as c
import sound as s
from sound import SR, TAU, count, eq, lay


def broken(number, ratio, seconds, low=130, begin=0.0):
    """A real thing breaking, from its first moment on, `ratio` below 1 makes it a larger thing."""
    x = eq(c.quiet(c.clip(number)[count(begin):], 1.4, 0.05), ('high', low))
    x = x[s.onset(x, 0.2, 3.5):]
    n = min(count(seconds), int(len(x) / ratio))
    return s.level(s.fade(s.respeed(x, ratio, n), 0.0002, 0.12))


# the real break under each, how large, the note of the wall, when the pieces come down, and the one piece that is heard last
VASES = (
    dict(real=(194684, 0.90), snap=(194685, 1.0), wall=430, sizes=(0.10, 0.9), heights=(0.10, 0.75), many=30, late=9, last=0.62, hop=1.2),
    dict(real=(194685, 0.82), snap=(233607, 0.9), wall=560, sizes=(0.10, 0.8), heights=(0.15, 1.00), many=38, late=12, last=0.80, hop=1.7),
    dict(real=(172000, 0.86), snap=(194684, 1.1), wall=350, sizes=(0.14, 1.3), heights=(0.08, 0.55), many=24, late=8, last=0.48, hop=1.1),
    dict(real=(194683, 0.95), snap=(194682, 0.8), wall=490, sizes=(0.07, 0.8), heights=(0.20, 0.90), many=34, late=13, last=0.70, hop=1.4),
)


def smash(k):
    """A vase as tall as a man on glazed tiles: the wall snaps, everything collapses in a fifth of a second, pieces skitter on."""
    v, rng = VASES[k], np.random.default_rng(410 + k)
    n = count(1.75)
    real = c.bank('saucer', 'rubble', 'shard', 'shard_b', 'small_lid', 'wineglass', 'mugs')
    out = np.zeros(n)
    lay(out, broken(*v['real'], 1.5), 0, 0.85)
    lay(out, broken(*v['snap'], 0.16), 0, 0.55)
    lay(out, c.crack(rng, 0.05), 0, 0.40)
    # the hollow of the vase is heard for a moment before it is no more
    lay(out, c.struck('jar', v['wall'], 0.3, 0.75, rng, 0.35), 0, 0.50)
    lay(out, c.thud(88, 0.16, rng), 0, 0.42)
    # the collapse: many pieces at once, fewer and fewer
    size = lambda: np.exp(rng.uniform(*np.log(v['sizes'])))
    falls = [(0.012 + rng.exponential(0.065), size(), rng.uniform(0.02, 0.22), rng.uniform(0.25, 0.6)) for _ in range(v['many'])]
    lay(out, c.scatter(n, falls, rng, real, 0.65), 0, 0.75)
    # those that flew up come down later and hop
    late = [(rng.uniform(0.14, 0.56), max(size(), 0.2), rng.uniform(*v['heights']), rng.uniform(0.35, 0.9)) for _ in range(v['late'])]
    lay(out, c.scatter(n, late, rng, real, 0.75, 0.4), 0, v['hop'])
    lay(out, settle(rng, 0.42, 0.55 if k % 2 else 0.8, real), count(v['last']), 0.12)
    return s.master(s.fade(c.tiled(out, 0.22, 0.5, 5 + k), 0.0002, 0.35), -14.0)


def settle(rng, seconds, size, real, step=0.12):
    """The last large shard rocks on its curved back, from one edge to the other, quicker and quicker, until it lies."""
    n = count(seconds + 0.15)
    out = np.zeros(n)
    edges = []
    for k in range(2):
        # both edges belong to one piece: the same resonances, struck in two places
        own = np.random.default_rng(int(size * 1000) + 17)
        f, g, t60 = c.body('shard', 1700 * size ** -0.6, own, 20)
        x = s.level(c.ring(c.tap(count(0.10), 0.8, rng, 0.5), f, g * rng.uniform(0.1, 1, len(f)), np.minimum(t60, 0.09)))
        y = real[rng.integers(len(real))][:count(0.06)]
        lay(x, s.fade(y, 0, 0.02), 0, 0.6)
        edges.append(eq(x, ('high', 700)))
    t, force, k = 0.0, 1.0, 0
    while t < seconds and step > 0.009:
        x = edges[k % 2]
        ratio = rng.uniform(0.985, 1.015)
        lay(out, s.respeed(x, ratio, int(len(x) / ratio)), count(t), force * rng.uniform(0.55, 1) * (1 if k % 2 else 0.7))
        t += step * rng.uniform(0.86, 1.14)
        step *= 0.88
        force *= 0.89
        k += 1
    return out


TEAPOTS = (
    dict(real=(194682, 1.18), snap=(194684, 1.35), wall=1180, lid='small_lid', splash=(195955, 0.0), hiss=(405754, 0.0), last=0.36),
    dict(real=(194683, 1.25), snap=(233607, 1.2), wall=940, lid='lid', splash=(174637, 1.52), hiss=(405753, 0.0), last=0.46),
)


def teapot_smash(k):
    """Thin china, a lid that rolls away, and hot tea that goes everywhere and hisses."""
    v, rng = TEAPOTS[k], np.random.default_rng(520 + k)
    n = count(1.35)
    real = c.bank('small_lid', 'wineglass', 'rubble', 'shard', 'cup_c')
    out = np.zeros(n)
    lay(out, broken(*v['real'], 1.0, 200), 0, 0.8)
    lay(out, broken(*v['snap'], 0.10, 300), 0, 0.5)
    lay(out, c.crack(rng, 0.04, 1.25), 0, 0.35)
    lay(out, c.struck('cup', v['wall'], 0.25, 0.85, rng, 0.4), 0, 0.45)
    lay(out, c.thud(150, 0.07, rng), 0, 0.3)
    falls = [(0.008 + rng.exponential(0.05), np.exp(rng.uniform(np.log(0.05), np.log(0.4))), rng.uniform(0.02, 0.2), rng.uniform(0.3, 0.6))
             for _ in range(24)]
    late = [(rng.uniform(0.12, 0.42), rng.uniform(0.12, 0.4), rng.uniform(0.15, 0.7), rng.uniform(0.4, 0.9)) for _ in range(7)]
    lay(out, c.scatter(n, falls + late, rng, real, 0.7, 0.2), 0, 1.0)
    # the lid, whole as ever, rolls and falls over
    lids = c.bank(v['lid'])
    t, step = v['last'] - 0.2, 0.13
    while step > 0.016:
        x = eq(lids[rng.integers(len(lids))][:count(0.1)], ('high', 900), ('high', 900))
        lay(out, s.fade(x, 0, 0.03), count(t), 0.40 * (step / 0.13) ** 0.5 * rng.uniform(0.6, 1))
        t += step
        step *= rng.uniform(0.70, 0.84)
    number, begin = v['splash']
    wet = s.level(eq(c.clip(number)[count(begin):][:count(0.7)], ('high', 220)))
    lay(out, s.fade(wet[s.onset(wet, 0.25, 0.5):], 0.004, 0.2), count(0.015), 0.75)
    number, begin = v['hiss']
    steam = eq(c.clip(number), ('high', 900), ('highshelf', 5000, 0.7, 4))
    steam = s.level(steam[s.onset(steam, 0.3, 2.0) + count(begin):][:n])
    lay(out, steam * s.ease(np.arange(len(steam)) / SR / 0.08) * s.fall(np.arange(len(steam)) / SR, 1.5), count(0.05), 0.62)
    return s.master(s.fade(c.tiled(out, 0.18, 0.45, 15 + k), 0.0002, 0.35), -15.5)


# ---- the Great Urn

def ping(seconds, far, rng, low=170, high=9000):
    """What a crack sounds like from the other end of a frozen lake: the high waves run ahead of the low ones."""
    n = count(seconds)
    f = np.fft.rfftfreq(2 * n, 1 / SR)
    late = far / np.sqrt(np.maximum(f, 40))
    phase = -TAU * np.cumsum(late) * (f[1] - f[0])
    size = np.where((f > low) & (f < high), (np.maximum(f, 1) / 1000) ** -0.35, 0)
    size *= s.ease((f - low) / (0.6 * low)) * s.ease((high - f) / (0.4 * high))
    size *= 1 + 0.35 * np.interp(f, np.linspace(0, SR / 2, 220), rng.normal(size=220))
    return s.level(np.fft.irfft(size * np.exp(1j * phase), 2 * n)[:n])


def urn_crack(k):
    """A wall as thick as a hand splits from top to bottom, but holds."""
    rng = np.random.default_rng(610 + k)
    n = count(1.45)
    out = np.zeros(n)
    lay(out, broken((194682, 194684)[k], 0.55, 0.22, 90), 0, 0.75)
    lay(out, c.crack(rng, 0.05, 0.6), 0, 0.5)
    # the crack runs: it stops, starts again, and every time the whole wall sings of it
    runs = ((0.0, 1.0, 1.1), (0.055, 0.55, 1.5), (0.19, 0.75, 1.9), (0.43, 0.4, 2.7)) if k == 0 else \
        ((0.0, 0.8, 1.4), (0.10, 0.9, 1.0), (0.16, 0.5, 1.7), (0.34, 0.6, 2.2), (0.60, 0.3, 3.0))
    for at, gain, far in runs:
        # several ways through the wall, none as long as the other
        for more in (1, 1.13, 1.31):
            lay(out, ping(0.95, far * more, rng), count(at), 0.24 * gain / more)
        lay(out, c.struck('jar', 205 if k else 182, 0.7, 0.6, np.random.default_rng(77 + k), 0.42), count(at), 0.42 * gain)
        lay(out, c.crack(rng, 0.03, 0.8), count(at), 0.45 * gain)
        lay(out, broken((172000, 194685)[k], 0.7, 0.10, 200), count(at), 0.35 * gain)
    lay(out, c.thud(52, 0.4, rng, 0.8), 0, 0.5)
    # small snaps while it settles, and crumbs
    for at in np.sort(rng.exponential(0.28, 26)):
        lay(out, eq(c.crack(rng, 0.012), ('high', 1500)), count(0.03 + at), 0.13 * rng.uniform(0.3, 1) * np.exp(-at / 0.4))
    crumbs = [(rng.uniform(0.25, 0.75), rng.uniform(0.08, 0.35), rng.uniform(0.3, 1.0), rng.uniform(0.15, 0.4)) for _ in range(6)]
    lay(out, c.scatter(n, crumbs, rng, c.bank('rubble', 'saucer'), 0.6, 0), 0, 0.35)
    return s.master(s.fade(c.tiled(out, 0.35, 1.1, 30 + k, 2.0, 180), 0.0002, 0.4), -14.5)


def urn_smash():
    """The largest vase in the world. The foot goes first, then the shoulders come down, then shards for a long time."""
    rng = np.random.default_rng(700)
    n = count(3.9)
    out = np.zeros(n)
    big = [s.respeed(x, 0.6, int(len(x) / 0.6)) for x in c.bank('rubble', 'saucer', 'plates', 'stack', 'lid')]
    small = c.bank('rubble', 'saucer', 'shard', 'shard_b', 'wineglass', 'small_lid')
    for at, gain in ((0.0, 1.0), (0.24, 0.8), (0.47, 0.55)):
        fall = {0.0: ((194685, 0.55, 0.9), (194684, 0.62, 0.8), (172000, 0.60, 0.8)),
                0.24: ((172000, 0.72, 0.8), (194683, 0.6, 0.7)), 0.47: ((233606, 0.6, 0.5), (194682, 0.5, 0.8))}[at]
        for number, ratio, share in fall:
            lay(out, broken(number, ratio, 2.4, 60), count(at + rng.uniform(0, 0.012)), 0.62 * gain * share)
        lay(out, c.crack(rng, 0.06, 0.7), count(at), 0.75 * gain)
        lay(out, c.struck('jar', 176 * (1 + 0.21 * (at > 0)), 0.9, 0.6, rng, 0.55), count(at), 0.6 * gain)
        lay(out, c.thud(56 if at == 0 else 70, 0.5 if at == 0 else 0.25, rng, 0.9), count(at), 0.62 * gain)
    lay(out, ping(0.9, 3.0, rng, 140, 6000), 0, 0.4)
    size = lambda low, high: np.exp(rng.uniform(np.log(low), np.log(high)))
    heavy = [(0.02 + rng.exponential(0.22), size(0.5, 3.0), rng.uniform(0.05, 0.7), rng.uniform(0.3, 0.7)) for _ in range(42)]
    lay(out, c.scatter(n, heavy, rng, big, 0.8, 0.2), 0, 0.42)
    light = [(0.02 + rng.exponential(0.38), size(0.07, 0.6), rng.uniform(0.1, 1.2), rng.uniform(0.2, 0.7)) for _ in range(90)]
    lay(out, c.scatter(n, light, rng, small, 0.75, 0.3), 0, 0.75)
    # what was thrown up to the ceiling
    late = [(rng.uniform(0.7, 2.3), size(0.12, 0.9), rng.uniform(0.4, 1.6), rng.uniform(0.3, 0.9)) for _ in range(20)]
    lay(out, c.scatter(n, late, rng, small, 0.8, 0.4), 0, 0.62)
    for at, seconds, much, gain in ((1.15, 0.7, 2.4, 0.30), (1.75, 0.6, 1.1, 0.22), (2.35, 0.55, 0.6, 0.16)):
        lay(out, settle(rng, seconds, much, small, 0.15), count(at), gain)
    # the gold that held it together
    gold = [s.level(eq(s.read(path, 1), ('high', 900))) for path in s.files('vcsl/Idiophones/Struck Idiophones/Hand Bells, Nepalese/HB_*.wav')]
    for at in (0.62, 0.98, 1.31, 1.52, 1.94, 2.2):
        x = gold[rng.integers(len(gold))]
        x = x[s.onset(x):]
        ratio = rng.uniform(1.6, 2.6)
        lay(out, s.respeed(x, ratio, count(0.7)) * s.fall(s.clock(0.7), 0.5), count(at), 0.07)
    wet = c.tiled(out, 0.42, 1.5, 40, 2.4, 180)
    return s.master(s.fade(wet, 0.0002, 0.7), -12.5, shave=4.5)
