"""A mix to judge the sounds by, made of the finished .ogg files the way the game plays them: `scene`. One rows out, casts, something nibbles and
bites, the fight is won and it is a new kind; then the storm, the Old One rams the boat and leaps over it, the message, and dawn.
"""
import os

import numpy as np

import events as e
import sound as s
from sound import SR, count, line

LONG = 98.0
TICK = 0.05
# (second, event, side from -1 to 1, volume, blocks away)
SAID = [
    *((0.8 + 1.15 * k, 'stroke', 0.0, 0.8, 1) for k in range(6)), (3.4, 'clicks', 0, 0.8, 0), (8.6, 'bump', 0.2, 0.22, 1), (9.4, 'lure', 0.1, 0.8, 1),
    (10.6, 'cast', 0.1, 0.8, 1), (11.55, 'plop', 0.25, 0.8, 7), (13.7, 'nibble', 0.2, 0.8, 2), (14.6, 'nibble', 0.2, 0.8, 2), (15.9, 'nibble', 0.2, 0.8, 2), (17.0, 'bite', 0.2, 0.8, 2), (17.7, 'hooked', 0.2, 0.8, 2),
    (21.5, 'leaps', 0.3, 0.8, 7), (22.3, 'falls', 0.35, 0.8, 7), (27.2, 'leaps', -0.1, 0.8, 5), (27.9, 'falls', -0.15, 0.8, 5),
    (32.5, 'catch', 0.0, 0.8, 1), (32.5, 'new_kind', 0.0, 0.8, 1), (34.9, 'flops', 0.1, 0.8, 1), (35.15, 'flops', 0.1, 0.8, 1), (35.6, 'flops', 0.1, 0.7, 1), (36.4, 'flops', 0.1, 0.6, 1), (36.0, 'record', 0.0, 0.8, 1),
    (38.0, 'page', 0.0, 0.8, 1),
    (40.0, 'storm_comes', 0, 0.8, 0), (48.6, 'thunder', -0.4, 0.8, 20), (50.2, 'roars', 0.5, 0.8, 18), (52.5, 'splash', -0.4, 0.8, 3),
    (54.0, 'aims', 0.5, 0.8, 12), (55.95, 'rams', 0.2, 0.8, 2), (56.05, 'splash', -0.2, 0.8, 2), (59.0, 'thunder', 0.3, 0.8, 24), (59.6, 'roars', -0.3, 0.8, 14), (62.0, 'aims', -0.5, 0.8, 12),
    (63.9, 'misses', -0.1, 0.8, 4), (65.9, 'dives', 0.4, 0.8, 8),
    (69.0, 'breach', 0, 0.8, 0), (71.3, 'crash', 0, 0.8, 0), (72.0, 'splash', 0.3, 0.8, 3), (78.0, 'plucked', 0, 0.8, 0), (80.2, 'gives', 0.2, 0.8, 14),
    (84.0, 'dawn', 0, 0.8, 0)]
# loops in the hand: (event, points of (second, volume), points of (second, pitch))
HELD = [
    ('reel_loop', ((18.3, 0), (18.4, 0.8), (20.3, 0.8), (20.4, 0), (23.6, 0), (23.7, 0.8), (26.4, 0.8), (26.5, 0), (28.8, 0), (28.9, 0.8), (32.2, 0.8), (32.3, 0)), ((18.4, 0.8), (20.3, 1.0), (23.7, 0.75), (26.4, 1.0), (28.9, 0.9), (32.2, 1.35))),
    ('run_loop', ((20.4, 0), (20.5, 0.8), (23.0, 0.7), (23.3, 0), (26.6, 0), (26.7, 0.8), (28.2, 0.6), (28.5, 0)), ((20.4, 1.2), (21.4, 1.3), (23.2, 0.7), (26.6, 1.1), (28.4, 0.7))),
    ('strain_loop', ((18.0, 0), (20.0, 0.15), (22.5, 0.5), (23.5, 0.1), (26.0, 0.45), (27.6, 0.8), (28.6, 0.3), (31.0, 0.2), (32.0, 0)), ((18, 0.95), (27.6, 1.08), (32, 0.95))),
    ('strain_loop', ((56.5, 0), (58.0, 0.4), (61.0, 0.7), (62.0, 0.2), (65.0, 0.5), (67.5, 0.8), (68.5, 0)), ((56, 0.95), (67.5, 1.1)))]


def heard(name, event):
    """A finished sound, stereo."""
    x = s.decode(os.path.join(e.SOUNDS, name + '.ogg'), 2 if event in e.STEREO else 1)
    return x if x.ndim == 2 else np.stack([x, x], 1)


def scene(parts=False):
    n = count(LONG)
    rng = np.random.default_rng(12)
    layers = {name: np.zeros((n, 2)) for name in ('sea', 'music', 'hand', 'said')}
    # lap and waves begin together and are faded over each other
    storm = line(n, (0, 0), (41, 0), (47, 1), (80, 1), (87, 0))[:, None]
    for event, volume in (('lap_loop', np.cos(storm * np.pi / 2)), ('waves_loop', np.sin(storm * np.pi / 2)), ('rain_loop', np.sin(line(n, (0, 0), (43, 0), (49, 1), (80, 1), (86, 0))[:, None] * np.pi / 2)),
                          ('wind_loop', np.sin(line(n, (0, 0.15), (41, 0.15), (47, 1), (80, 1), (87, 0.1))[:, None] * np.pi / 2))):
        layers['sea'] += np.resize(heard(event, event), (n, 2)) * volume
    lamp = np.resize(heard('lamp_loop', 'lamp_loop'), (n, 2))
    layers['sea'] += lamp * line(n, (0, 0.7), (6, 0.1), (8, 0))[:, None]
    light = np.resize(heard('light_loop', 'light_loop'), (n, 2))
    layers['sea'] += light * line(n, (0, 0), (47, 0), (52, 0.4), (69, 0.6), (69.5, 0), (73, 0), (76, 0.7), (80, 0.6), (85, 0))[:, None]
    layers['music'] += np.resize(np.roll(heard('music', 'music'), -count(9.0), 0), (n, 2)) * line(n, (0, 0.5), (39.5, 0.5), (41.5, 0))[:, None]
    for name, at, points in (('music_storm', 47.0, ((0, 0.65), (24.0, 0.65), (30.5, 0))), ('music_dawn', 84.0 + 6.75, ((0, 0.65), (9, 0.65)))):
        k = count(at)
        s.lay(layers['music'], np.resize(heard(name, name), (n - k, 2)) * line(n - k, *points)[:, None], k)
    for event, volume, pitch in HELD:
        loop = heard(event, event)[:, 0]
        at = np.cumsum(line(n, *pitch)) % len(loop) + 64
        layers['hand'] += s.pan(s.warp(np.concatenate([loop] * 3), at) * line(n, *volume), 0.15) * (1 - 1 / 24)
    kept, last = {}, {}
    for t, event, side, loud, blocks in SAID:
        # not the same twice in a row
        names = [name for name in e.files_of(event) if name != last.get(event)] or e.files_of(event)
        name = last[event] = str(rng.choice(names))
        x = kept[name] if name in kept else kept.setdefault(name, heard(name, event))
        far = e.EVENTS[event][3]
        if far:
            # a little higher or lower each time, but for what has a tune or a moment
            ratio = 0.8 if event == 'bump' else 1.0 if event in ('catch', 'new_kind', 'record', 'aims', 'gives', 'bite') else 0.95 + 0.10 * rng.random()
            x = s.pan(s.respeed(x[:, 0], ratio, int(len(x) / ratio)), side) * (1 - blocks / far)
        s.lay(layers['said'], x, count(int(round(t / TICK)) * TICK), loud)
    if parts:
        return layers
    return s.fade(sum(layers.values()), 0.3, 3.0)


def build():
    x = scene()
    top = s.true_peak(x)
    # the game's mixer would cut what is above full scale: here it is held under it
    if top > 0.98:
        x = x * s.ceiling(x, 0.97)[:, None]
    s.encode(x, os.path.join(s.WORK, 'scene.ogg'), 6)
    return [f'scene.ogg  {len(x) / SR:.1f} s, {s.loudness(x):.1f} LUFS, true peak before the limiter {s.to_db(top):.1f} dBFS']
