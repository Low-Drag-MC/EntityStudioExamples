"""The plush toys: how they fall, fly, are caught, squeezed and poured in, and the Big One. Mono; variant k of each."""
import numpy as np

import sound as s
import things as h
from sound import SR, TAU, count, db, ease, eq, fall


def _rng(name, k=0):
    return np.random.default_rng([ord(c) for c in name] + [k])


def pat(k, seconds=0.18, speed=1.5, dull=2200, rng=None, bottom=95):
    """A small stuffed body meets something: its weight, and the cloth that gives."""
    rng = rng or _rng('pat', k)
    n = count(seconds)
    t = np.arange(n) / SR
    fell = h.flop(k, seconds, speed, 0.9 * seconds, dull)
    weight = np.sin(TAU * np.cumsum(bottom * (1 + 0.9 * np.exp(-t / 0.018))) / SR) * fall(t, 0.13) * ease(t / 0.003)
    cloth = s.sweep(rng.normal(size=n), s.line(n, (0, 1500), (seconds, 600), bent=True), 0.8) * fall(t, 0.07) * ease(t / 0.004)
    return s.level(h.mixed(seconds, (fell, 0, 0), (weight, 0, -5), (s.level(cloth), 0, -9)))


SQUEAKS = (379232, 379233, 379234, 379235, 379237, 379239)


def squeak(k):
    """The little rubber squeaker in a tummy, heard through its stuffing: in, and half a breath out again."""
    rng = _rng('squeak', k)
    x = _squeaker(k)
    speed = (0.62, 0.70, 0.56, 0.66, 0.59, 0.74)[k]
    first = min(0.17, len(x) / SR / speed)
    a = s.fade(s.respeed(x, speed, count(first)), 0.002, 0.03)
    b = s.fade(s.respeed(x, speed * (0.80, 0.86, 0.78, 0.82, 0.88, 0.76)[k], count(first * 0.85)), 0.006, 0.06)
    soft = ('high', 350), ('peak', 900, 0.8, 3), ('low', 3400, 0.7), ('low', 5200)
    n = count(0.30)
    t = np.arange(n) / SR
    cloth = s.sweep(rng.normal(size=n), s.line(n, (0, 900), (0.3, 420), bent=True), 0.8) * ease(t / 0.01) * fall(t, 0.22)
    return h.mixed(0.30, (s.level(eq(a, *soft)), 0.0, 0), (s.level(eq(b, *soft)), first + 0.012, -8), (s.level(cloth), 0, -13))


_FOUND = {}


def _squeaker(k):
    """One squeak of the dog's toy, from its first moment to its last."""
    number = SQUEAKS[k % 6]
    if number not in _FOUND:
        x = eq(h.quiet(s.read(f'fsd/{number}.wav', 1)), ('high', 500), ('high', 500))
        e = s.follow(x, 0.002, 0.010)
        top = int(np.argmax(e))
        a = top - int(np.argmax(e[:top + 1][::-1] < 0.06 * e[top]))
        b = top + int(np.argmax(e[top:] < 0.05 * e[top]))
        _FOUND[number] = s.level(x[a:b])
    return _FOUND[number]


def rub(k, seconds=0.24):
    """It slips through three rubber tips: a squeak that sinks and stutters."""
    x = _squeaker((1, 3, 4)[k])
    n = count(seconds)
    u = np.linspace(0, 1, n)
    # one squeak is too short: its middle goes to and fro
    mid = x[int(0.2 * len(x)):int(0.75 * len(x))]
    long = s.looped(np.concatenate([mid, mid[::-1]] * 8), 10 * len(mid), count(0.004))
    long = np.concatenate([long, long])
    speed = (0.86, 0.78, 0.92)[k] * 2 ** (-(0.95, 0.80, 1.05)[k] * u ** 1.3)
    y = s.respeed(long, speed, n)
    y = eq(y, ('high', 420), ('high', 420), ('low', 3600, 0.7), ('low', 6000))
    t = np.arange(n) / SR
    stutter = 1 - 0.55 * ease(u / 0.4) * (0.5 + 0.5 * np.sin(TAU * np.cumsum(26 + 14 * u) / SR))
    return s.level(y * stutter * ease(t / 0.003) * ease((seconds - t) / 0.08))


def throw(k):
    """It flies: a soft breath of cloth."""
    rng = _rng('throw', k)
    top = (820, 700, 940)[k]
    x = h.air(0.30, ((0, 0.45 * top), (0.42, top), (1, 0.40 * top)), rng, 0.9, ((0, 0), (0.33 + 0.04 * k, 1), (1, 0)))
    flap = h.cut((330963, 330965, 330967)[k], *_flap((330963, 330965, 330967)[k]), 0.16, 0.8, ('high', 200), ('low', 2200), dies=0.16)
    return h.mixed(0.30, (eq(x, ('low', 2400)), 0, 0), (flap, 0.0, -11))


def _flap(number):
    x = np.abs(eq(s.read(f'fsd/{number}.wav', 1), ('high', 150)))
    return (max(0.0, int(np.argmax(x)) / SR - 0.004),)


def catch(k):
    """Into both arms."""
    rng = _rng('catch', k)
    hug = h.air(0.18, ((0, 700), (1, 380)), rng, 0.8, ((0, 0), (0.25, 1), (1, 0)))
    return h.mixed(0.25, (pat(k, 0.16, (1.45, 1.6, 1.3)[k], 2000, rng, (120, 132, 110)[k]), 0, 0), (pat(k + 1, 0.12, 1.8, 1700, rng, 140), 0.045 + 0.01 * k, -8), (hug, 0.05, -14))


def land(k):
    """On the tiles, and half a hop."""
    rng = _rng('land', k)
    tile = h.body(0.05, (610, 655, 575, 690)[k], ((1, 0, 0.035), (1.73, -4, 0.03), (2.61, -7, 0.02)), 0.0008)
    return h.mixed(0.30, (pat(k, 0.20, (1.2, 1.35, 1.1, 1.28)[k], 2600, rng, (98, 106, 92, 101)[k]), 0, 0), (tile, 0.001, -14),
                   (pat(k + 2, 0.12, 1.9, 1800, rng, 125), (0.125, 0.140, 0.115, 0.150)[k], -13))


def refill(k):
    """A few of them tumble over each other. It comes four times a second for a while, and so has no first blow of its own."""
    rng = _rng('refill', k)
    out = np.zeros(count(0.8))
    at = 0.0
    j = 0
    while at < 0.60:
        x = pat(int(rng.integers(4)), 0.17, rng.uniform(1.3, 2.0), rng.uniform(1300, 2300), rng, rng.uniform(100, 150))
        s.lay(out, x, count(at), db(-3 - 10 * at + rng.uniform(-4, 1)))
        at += rng.uniform(0.045, 0.115)
        j += 1
    cloth = h.air(0.75, ((0, 500), (0.4, 850), (1, 380)), rng, 0.7, ((0, 0), (0.2, 1), (1, 0)))
    out = h.mixed(0.8, (out, 0, 0), (cloth, 0, -15))
    # a squeaker is pressed on the way
    if k == 1:
        s.lay(out, squeak(2)[:count(0.2)], count(0.30), db(-17))
    return out


def roar(seconds=0.70):
    """The Big One's roar is very small: the growl of a dog hardly bigger than a shoe, with a throat of its own that goes up and gives out."""
    import clutch
    rng = _rng('roar')
    t = np.arange(count(seconds)) / SR
    x = eq(s.read('fsd/208032.wav', 1), ('high', 150))[count(5.40):]
    growl = s.respeed(x, np.interp(t, [0, 0.25, 0.45, seconds], [0.92, 1.18, 1.22, 0.85]), len(t))
    throat = clutch.speak(seconds, ((0, 52), (0.35, 60), (0.6, 61), (1, 49)), ((0, 'uh'), (0.35, 'a'), (0.65, 'a'), (1, 'o')), ((0, 0.4), (0.4, 1), (0.7, 0.9), (1, 0.2)), 0.18, rng, rough=0.7,
                          attack=0.03, tail=0.16)
    out = h.mixed(seconds, (s.level(growl), 0, 0), (s.level(eq(throat, ('low', 3000, 0.7))), 0, -2))
    return s.level(eq(out, ('high', 190), ('peak', 900, 0.8, 2), ('low', 4600, 0.7)) * ease(t / 0.03) * ease((seconds - t) / 0.18))


def big():
    """The plush dragon lets itself fall into the cabinet: a heavy soft flop, a kettledrum under it, and then it roars. Tiny."""
    rng = _rng('big')
    drum = s.read(s.files('vcsl/Membranophones/Struck Membranophones/Timpani 1/Hit/Timpani1_Hit_v3*.wav')[0], 1)
    drum = drum[s.onset(drum, 0.12):]
    heavy = h.mixed(0.7, (h.flop(0, 0.55, 0.62, 0.5, 1500), 0, 0), (h.flop(1, 0.40, 0.75, 0.4, 1800), 0.014, -3), (pat(2, 0.3, 0.8, 1600, rng, 58), 0, -1), (pat(3, 0.25, 1.0, 1500, rng, 74), 0.20, -10),
                    (h.air(0.5, ((0, 900), (1, 260)), rng, 0.7, ((0, 0), (0.12, 1), (1, 0))), 0.02, -14))
    import players as p
    base = p.tuned(drum, 40)
    n = count(1.9)
    roll = s.fade(s.respeed(drum, 2 ** ((39 - base) / 12), n), 0.0004, 0.9) * fall(np.arange(n) / SR, 2.2)
    out = h.mixed(2.0, (heavy, 0, 0), (eq(s.level(roll), ('low', 1600)), 0.0, 0), (roar(), 0.90, -6))
    return out
