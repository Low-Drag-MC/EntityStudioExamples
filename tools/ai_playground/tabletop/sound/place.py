"""The room itself, those who walk through it, and the cat."""
import numpy as np

import sound as s
import things as h
from sound import SR, TAU, count, eq
from things import block, cut, tin
from fight import pat

MARCH = 4.0                     # seconds, eight steps


def march_toys_loop():
    """Tin feet in step, two to a second: about sixteen of them, never quite together, on boards."""
    rng = np.random.default_rng(401)
    n = count(MARCH)
    out = np.zeros(n)
    men = [(rng.uniform(820, 1500), rng.normal(0, 0.011), rng.uniform(0.5, 1.0), int(rng.integers(9)), rng.uniform(0.7, 1.05)) for _ in range(16)]
    for step in range(8):
        for hz, late, loud, wood, size in men:
            at = count(0.5 * step + 0.03 + late + rng.normal(0, 0.005))
            gain = loud * rng.uniform(0.75, 1.0) * (1.0 if step % 2 == 0 else 0.86)
            s.ring_lay(out, tin(0.075, hz * (1.0 if step % 2 == 0 else 1.07), rng, 0.45), at, 0.32 * gain)
            s.ring_lay(out, block(wood + step, 0.09, size * (1.0 if step % 2 == 0 else 0.93), ('low', 1900)), at, 0.55 * gain)
        # straps and keys that rattle between the steps
        for _ in range(3):
            s.ring_lay(out, tin(0.05, rng.uniform(1700, 2600), rng, 0.35), count(0.5 * step + rng.uniform(0.16, 0.42)), rng.uniform(0.03, 0.10))
    return s.ring_eq(out, ('high', 120), ('highshelf', 3200, 0.7, -5), ('low', 5500, 0.6))


def march_mice_loop():
    """A patter of tiny paws: seven mice, each in its own quick gait of four, and none in step."""
    rng = np.random.default_rng(411)
    n = count(MARCH)
    out = np.zeros(n)
    paws = [(406661, at) for at in _taps(406661, 8)]
    for mouse in range(7):
        # whole gaits in the loop, so that it closes
        gaits = int(rng.integers(10, 14))
        begin, loud, size = rng.uniform(0, 1), rng.uniform(0.45, 1.0), rng.uniform(1.15, 1.6)
        # it runs, hesitates, runs on
        breath = rng.uniform(0, TAU)
        for g in range(gaits):
            for foot, share in enumerate((0.0, 0.17, 0.5, 0.67)):
                t = ((g + share + begin) / gaits % 1) * MARCH + rng.normal(0, 0.006)
                gain = loud * (0.55 + 0.45 * np.sin(TAU * t / MARCH * (1 + mouse % 2) + breath)) * rng.uniform(0.6, 1.0) * (1.0 if foot % 2 == 0 else 0.75)
                number, at = paws[int(rng.integers(len(paws)))]
                s.ring_lay(out, cut(number, at, 0.035, size, ('high', 350), ('low', 3800)), count(t), 0.55 * gain)
                s.ring_lay(out, pat(mouse + foot, 0.05, 1.5 * size, 1500), count(t), 0.6 * gain)
    return s.ring_eq(out, ('high', 160), ('highshelf', 3000, 0.7, -4), ('low', 5200, 0.6))


def _taps(number, many):
    """The clearest taps in a recording of tapping."""
    x = eq(s.read(f'fsd/{number}.wav', 1), ('high', 500))
    e = s.follow(x, 0.0005, 0.02)
    found = []
    while len(found) < many:
        k = int(np.argmax(e))
        found.append(max(0.004, k / SR - 0.002))
        e[max(0, k - count(0.06)):k + count(0.06)] = 0
    return found


def night_loop():
    """The room at night, 36 s: a clock on a shelf, the wind at the window, the house. Everything in it goes round the ring."""
    rng = np.random.default_rng(421)
    n = count(36.0)
    t = np.arange(n) / SR
    out = np.zeros((n, 2))
    # wind that comes and goes, whole swells in the loop
    swell = lambda *parts: 1 + sum(a * np.sin(TAU * k * t / 36.0 + ph) for k, a, ph in parts)
    for side in range(2):
        low = s.ring_noise(n, {20: -40, 45: -8, 90: 0, 180: -4, 400: -16, 900: -34, 20000: -80}, rng)
        air = s.ring_noise(n, {20: -60, 150: -22, 350: -4, 600: 0, 1000: -8, 2200: -22, 6000: -44, 20000: -80}, rng)
        out[:, side] += 0.0065 * low * swell((1, 0.25, 0.3), (3, 0.2, 1.9)) + 0.0021 * air * np.maximum(0.15, swell((1, 0.45, 1.0 + 0.3 * side), (2, 0.35, 4.0), (5, 0.18, 2.2 + 0.4 * side)))
    # it sings a little in the frame of the window
    note = s.ring_noise(n, {20: -80, 380: -40, 452: 0, 470: 0, 560: -40, 20000: -90}, rng) * np.maximum(0, swell((2, 0.9, 4.0), (5, 0.5, 2.2)) - 0.9)
    out += 0.0010 * note[:, None] * np.array([1.0, 0.45])
    # the clock: tick and tock, sixty of them
    clock = np.zeros(n)
    ticks, tocks = ((0.289, 0.947), (0.036, 0.703))
    for k in range(60):
        at = (ticks if k % 2 == 0 else tocks)[(k // 2) % 2]
        s.ring_lay(clock, cut(198965, at, 0.16, 0.80, ('high', 180), ('low', 2600), dies=0.16), count(0.6 * k + 0.05), (1.0 if k % 2 == 0 else 0.62) * rng.uniform(0.92, 1.0))
    clock = s.pan(clock, 0.35)
    far = s.room(seed=422, t60=0.8, size=1.6, bright=3200, early=0.8, before=0.012)
    out += 0.030 * clock + 0.036 * s.ring_convolve(clock, far)
    # the house settles, twice, far off
    for at, k in ((13.4, 0), (29.1, 5)):
        knock = s.pan(cut(*h.KNOCKS[k], 0.17, 0.45, ('low', 420)), -0.5)
        s.ring_lay(out, 0.02 * s.convolve(np.concatenate([knock, np.zeros((count(1.0), 2))]), far), count(at))
    return s.ring_eq(out, ('high', 38), ('low', 6500, 0.6))


def cat_purr_loop():
    """A cat that sleeps and purrs: a piece of a recording cut where two breaths are alike, so that it breathes on over the join."""
    # what a small loudspeaker can't play anyhow is taken off, and the rattle above it brought up
    x = eq(s.read('fsd/86756.wav', 1), ('high', 48), ('high', 48), ('lowshelf', 130, 0.7, -8), ('peak', 420, 0.6, 5), ('low', 5200, 0.6))
    over = count(0.35)
    # how it sounds every 25 ms: level in a few bands
    hop = count(0.025)
    frames = np.stack([x[k:k + 4096] for k in range(0, len(x) - 4096, hop)]) * np.hanning(4096)
    a = np.abs(np.fft.rfft(frames, axis=1)) ** 2
    edges = (2, 6, 12, 24, 48, 96, 200, 480)
    shape = 10 * np.log10(np.stack([a[:, lo:hi].sum(1) for lo, hi in zip(edges, edges[1:])], 1) + 1e-9)
    best = None
    m = over // hop + 8
    for long in range(count(9.0) // hop, count(14.0) // hop):
        for first in range(4, len(shape) - long - m - 4, 2):
            off = np.mean(np.abs(shape[first:first + m] - shape[first + long:first + long + m]))
            if best is None or off < best[0]:
                best = off, first * hop, long * hop
    _, first, n = best
    # the pulse of the purr has to meet itself too: the last little bit is found by the waves
    piece = x[first:first + over]
    shifts = range(-count(0.03), count(0.03))
    n += max(shifts, key=lambda d: float(np.dot(piece, x[first + n + d:first + n + d + over])))
    y = s.looped(x[first:first + n + over], n, over)
    slow = s.follow(np.concatenate([y, y]), 0.4, 0.9)[n:]
    return y * (np.median(slow) / (0.35 * np.median(slow) + 0.65 * slow))


def cat_stirs(k):
    """It stirs in its sleep: a small mrrp."""
    if k == 0:
        x = cut(415107, 0.10, 0.68, 0.98, ('high', 130), ('low', 4600, 0.6), tail=0.2, attack=0.02)
    else:
        x = cut(200336, 5.17, 0.66, 0.96, ('high', 130), ('low', 4200, 0.6), tail=0.25, attack=0.02)
    return s.fade(x, 0.015, 0.12)


# ---- the toy train

TRAIN = 4.0


def train_loop():
    """A small tin engine on tin rails: the works whirr, and at every joint two pairs of wheels go over it, clickety-clack. Five joints
    in the loop and none like the other, or it would tire the ear."""
    rng = np.random.default_rng(431)
    n = count(TRAIN)
    t = np.arange(n) / SR
    turn = lambda times, phase=0.0: np.cos(TAU * times * t / TRAIN + phase)
    # the works: a train of wheels that mesh 26 times a second, louder and softer as the key goes round
    air = s.ring_noise(n, {20: -80, 300: -34, 700: -6, 1150: 0, 1900: -6, 3200: -20, 6000: -42, 20000: -90}, rng)
    whirr = 0.026 * air * (0.62 + 0.30 * turn(104) + 0.08 * turn(208, 1.0)) * (1 + 0.16 * turn(13, 0.7) + 0.10 * turn(3, 2.1))
    teeth = np.zeros(n)
    for k in range(104):
        s.ring_lay(teeth, h.pawl(k * 7 % 10, 0.030, 0.80, ('high', 500), ('low', 3000)), count(k * TRAIN / 104 + rng.normal(0, 0.0012)),
                   0.050 * rng.uniform(0.6, 1.0) * (1.0 if k % 4 == 0 else 0.7))
    # the wheels: each pair strikes the end of the rail (a tick) and drops on to it (a clack), and the boards below answer
    rails = np.zeros(n)
    for joint in range(5):
        at = 0.06 + 0.8 * joint + rng.uniform(-0.008, 0.008)
        hz = rng.uniform(0.94, 1.07)
        for pair, (late, loud) in enumerate(((0.0, 1.0), (0.268, 0.78))):
            for wheel, (off, pitch, soft) in enumerate(((0.0, 1.0, 1.0), (0.074, 0.84, 0.80))):
                when = count(at + late + off + rng.normal(0, 0.003))
                gain = loud * soft * rng.uniform(0.82, 1.0)
                s.ring_lay(rails, tin(0.060, 1480 * hz * pitch * (1.0 if pair == 0 else 1.05), rng, 0.42), when, 0.20 * gain)
                s.ring_lay(rails, block(joint + 2 * pair + wheel, 0.075, 1.45 * pitch, ('high', 260), ('low', 2400)), when, 0.42 * gain)
    return s.ring_eq(whirr + teeth + rails, ('high', 210), ('peak', 640, 0.9, 2), ('highshelf', 2800, 0.7, -5), ('low', 5200, 0.6))


def train_whistle():
    """The whistle of a toy train, blown twice, short and long: the pipes of a real one made smaller. What they give is G and a B
    that is too flat, with some breath."""
    folder = 'vcsl/Aerophones/Edge-blown Aerophones/Train Whistle, Toy/Main_TrainLow_'
    x = np.zeros(count(1.30))
    rng = np.random.default_rng(433)
    for name, begin, long, at, gain, speed in (('Short', 0.062, 0.21, 0.0, 0.80, 1.235), ('Sus', 0.050, 0.72, 0.30, 1.0, 1.255)):
        pipe = s.read(f'{folder}{name}-001.wav', 1)[count(begin):]
        # the room it was recorded in lies below the pipes
        pipe = eq(np.concatenate([np.zeros(count(0.05)), pipe]), ('high', 480), ('high', 480), ('high', 480), ('low', 5200, 0.6))[count(0.05):]
        # they speak slowly; a small one is there at once
        loud = s.follow(pipe, 0.004, 0.04)
        pipe = pipe / (0.12 * loud.max() + loud)
        m = count(long)
        c = np.arange(m) / SR
        # it is blown up to its note, and sinks as the breath goes
        lips = speed * 2 ** ((-0.9 * np.exp(-c / 0.022) - 0.7 * np.clip((c - long + 0.09) / 0.09, 0, 1) ** 2) / 12)
        blown = s.level(s.respeed(pipe, lips, m))
        breath = s.sweep(rng.normal(size=m), 1750, 0.8) * (0.035 + 0.10 * np.exp(-c / 0.025))
        s.lay(x, s.fade(blown + breath, 0.007, 0.075), count(at), gain)
    small = s.room(435, 0.35, 0.5, 4200)
    return s.fade(x + 0.10 * s.convolve(x, small[:, 0]), 0, 0.12)
