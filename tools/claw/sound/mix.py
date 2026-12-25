"""A mix to judge the sounds by, made of the finished .ogg files the way the game plays them: `scene`, two tries, one lost and one won, then the
Big One, whom everybody cheers up into the chute, and the shelf is full.
"""
import os

import numpy as np

import events as e
import sound as s
from sound import SR, count, line

LONG = 72.0
TICK = 0.05
# (second, event, side from -1 to 1, volume)
SAID = [
    (0.8, 'ui', 0, 0.5), (1.4, 'look', 0.1, 0.8),
    # the first try: it has one and loses it
    (2.2, 'coin', -0.2, 0.8), (4.3, 'look', -0.1, 0.8), (5.6, 'look', 0.2, 0.8), (7.0, 'drop', 0.15, 0.8), (8.3, 'close', 0.15, 0.8), (10.4, 'gripped', 0.15, 0.8),
    (11.7, 'slipped', -0.1, 0.8), (12.1, 'land', -0.1, 0.5),
    # the second: something happens with it, somebody helps with a hip, and it wins
    (14.5, 'coin', -0.2, 0.8), (14.5, 'happening', 0.0, 0.8), (17.0, 'look', 0.1, 0.8), (18.0, 'nudge', 0.4, 0.8), (18.8, 'look', 0.2, 0.8), (19.8, 'drop', 0.2, 0.8), (21.1, 'close', 0.2, 0.8),
    (23.1, 'gripped', 0.2, 0.8), (25.2, 'release', -0.35, 0.8), (25.85, 'won', -0.35, 0.8), (26.3, 'pays', 0.3, 0.8), (28.0, 'proud', 0.0, 0.8), (28.4, 'squeak', -0.2, 0.8),
    (29.3, 'throw', -0.3, 0.8), (29.85, 'catch', 0.4, 0.8), (30.3, 'squeak', 0.4, 0.8), (31.4, 'placed', 0.5, 0.8),
    # the Big One comes in
    (33.0, 'big', 0.0, 0.8), *((33.6 + 0.25 * k, 'refill', 0.1 * (-1) ** k, 0.8) for k in range(6)), (36.5, 'coin', -0.2, 0.8), (38.2, 'look', 0.1, 0.8), (40.0, 'drop', 0.1, 0.8), (41.3, 'close', 0.1, 0.8),
    (56.0, 'gripped', 0.1, 0.8), (57.8, 'release', -0.35, 0.8), (58.4, 'won', -0.35, 0.8), (60.6, 'squeak', -0.2, 0.8), (62.0, 'placed', 0.5, 0.8), (62.0, 'full', 0.0, 0.8)]
# the carriage: (from, to, how fast)
DRIVES = ((3.2, 4.4, 0.8), (4.8, 6.4, 0.9), (10.6, 11.6, 0.7), (15.6, 17.0, 0.9), (17.4, 19.2, 0.6), (23.3, 25.0, 0.8), (37.4, 39.4, 0.9), (56.2, 57.6, 0.7))
CHEER = 42.0, 56.0


def heard(name, event):
    """A finished sound, stereo."""
    x = s.decode(os.path.join(e.SOUNDS, name + '.ogg'), 2 if event in e.STEREO else 1)
    return x if x.ndim == 2 else np.stack([x, x], 1)


def cheering(rng):
    """A beat every ten ticks, ever higher; on two and four they clap, and once somebody claps where nobody does."""
    out = []
    for k in range(int((CHEER[1] - CHEER[0]) / 0.5)):
        at = CHEER[0] + 0.5 * k
        out.append((at, 'beat', 0.0, 0.8, 1 + 0.5 * min(1, k / 26)))
        if k % 2 == 1 and k > 1:
            out.append((at + rng.choice([0, 0.05]), 'clap', rng.uniform(-0.4, 0.4), 0.8, None))
    return out + [(CHEER[0] + 4.25, 'misclap', 0.4, 0.8, None), (CHEER[0] + 8.75, 'misclap', -0.3, 0.8, None)]


def scene(parts=False):
    n = count(LONG)
    rng = np.random.default_rng(12)
    layers = {name: np.zeros((n, 2)) for name in ('room', 'music', 'cheering', 'motor', 'said')}
    layers['room'] += np.resize(heard('pot_loop', 'pot_loop'), (n, 2)) * 0.8
    # the song goes back for the Big One's, which begins with the cheering
    layers['music'] += np.resize(heard('music', 'music'), (n, 2)) * line(n, (0, 0.28), (32.9, 0.28), (33.4, 0.10), (36, 0.20), (41.5, 0.20), (42.0, 0))[:, None]
    fight = np.resize(heard('music_big_loop', 'music_big_loop'), (n - count(CHEER[0]), 2)) * line(n - count(CHEER[0]), (0, 0.45), (18.5, 0.45), (19.8, 0))[:, None]
    s.lay(layers['music'], fight, count(CHEER[0]))
    # the motor by its speed, as in Hum.java
    speed = np.zeros(n)
    for a, b, fast in DRIVES:
        t = np.arange(n) / SR
        speed = np.maximum(speed, fast * np.clip((t - a) / 0.15, 0, 1) * np.clip((b - t) / 0.2, 0, 1))
    loop = heard('motor', 'motor')[:, 0]
    whole = np.concatenate([loop] * 3)
    at = np.cumsum(0.7 + 0.5 * speed) % len(loop) + 64
    layers['motor'] += s.pan(s.warp(whole, at) * 0.35 * speed, 0.1) * (1 - 2 / 16)
    kept = {}
    for t, event, side, loud, *high in sorted([*((*row, None) for row in SAID), *cheering(rng)], key=lambda row: row[0]):
        name = rng.choice(e.files_of(event))
        x = kept[name] if name in kept else kept.setdefault(name, heard(name, event))
        far = e.EVENTS[event][3]
        if far:
            # two blocks away, a little higher or lower each time, but for what is a tune
            ratio = high[0] or (1.0 if event in ('won', 'full', 'happening', 'placed') else 0.95 + 0.10 * rng.random())
            x = s.pan(s.respeed(x[:, 0], ratio, int(len(x) / ratio)), side) * (1 - 2 / far)
        s.lay(layers['cheering' if event in ('beat', 'clap', 'misclap') else 'said'], x, count(int(round(t / TICK)) * TICK), loud)
    if parts:
        return layers
    return s.fade(sum(layers.values()), 0.02, 1.5)


def build():
    x = scene()
    top = s.true_peak(x)
    # the game's mixer would cut what is above full scale: here it is held under it
    if top > 0.98:
        x = x * s.ceiling(x, 0.97)[:, None]
    s.encode(x, os.path.join(s.WORK, 'scene.ogg'), 6)
    return [f'scene.ogg  {len(x) / SR:.1f} s, {s.loudness(x):.1f} LUFS, true peak before the limiter {s.to_db(top):.1f} dBFS']
