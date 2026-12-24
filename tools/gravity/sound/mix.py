"""Two mixes to judge the sounds by: the music as the game fades it, and half a minute of the game. Both are made of the finished
.ogg files, at the levels meant for the game."""
import os

import numpy as np

import events as e
import sound as s
from sound import SR, count, line

FOLDER = os.path.join(s.WORK, 'mix')


def heard(name):
    """A finished sound, stereo."""
    event = next(k for k in e.EVENTS if name in e.files_of(k))
    x = s.decode(os.path.join(e.SOUNDS, name + '.ogg'), 2 if event in e.STEREO else 1)
    return x if x.ndim == 2 else np.stack([x, x], 1)


def music():
    """Between waves, then a wave, then the last one: one loop each, every stem faded in over a second."""
    stems = [heard(name) for name in e.MUSIC]
    n = len(stems[0])
    out = np.zeros((3 * n, 2))
    for k, x in enumerate(stems):
        whole = np.concatenate([x] * 3)
        begin = k * n / SR
        out += whole * (line(3 * n, (0, 0), (begin, 0), (begin + 1.0, 1)) if k else 1)[..., None] if k else whole
    return out


# (second, file, blocks away, side from -1 to 1); 0 blocks is the player himself
SCENE = [
    (0.8, 'wave', 0, 0),
    (3.0, 'rise', 9, -0.6), (3.5, 'rise', 12, 0.5), (3.7, 'draw1', 0, 0.2),
    *((4.0 + 0.27 * k, f'step{1 + k % 4}', 11 - 0.8 * k, -0.6 + 0.04 * k) for k in range(11)),
    *((4.4 + 0.29 * k, f'step{1 + (k * 3 + 1) % 4}', 13 - 0.9 * k, 0.6 - 0.05 * k) for k in range(9)),
    *((4.9 + 0.17 * k, f'pulse{1 + k % 3}', 0, 0.15) for k in range(5)),
    *((4.95 + 0.17 * k, f'pulse_hit{1 + k % 3}', 8, -0.3) for k in (1, 2, 4)), (5.12, 'hit', 0, 0), (5.29, 'hit', 0, 0),
    (5.63, 'hit', 0, 0),
    (6.3, 'windup', 3, -0.3), (6.78, 'strike', 2, -0.2), (6.84, 'hurt1', 0, 0), (7.0, 'jump', 0, 0), (7.55, 'land1', 0, 0),
    (7.4, 'draw2', 0, 0.2), (7.9, 'orb', 0, 0.15),
    (9.0, 'orb_burst', 11, 0.35),
    (9.03, 'crack1', 11, 0.3), (9.4, 'shards1', 11, 0.3),
    # the first turn
    (10.0, 'pulse2', 0, 0.15), (10.06, 'panel', 15, 0.1), (10.15, 'turn', 0, 0), (10.35, 'tumble1', 9, -0.5),
    (10.42, 'tumble2', 12, 0.5),
    (10.95, 'crate1', 10, -0.7), (11.05, 'barrel1', 13, 0.7), (11.08, 'land2', 0, 0), (11.12, 'smash1', 11, -0.4),
    (11.16, 'gravity_kill', 0, 0),
    (11.05, 'landed', 6, 0), (11.42, 'smash3', 14, 0.45), (11.46, 'gravity_kill', 0, 0), (11.7, 'crate3', 14, -0.2),
    (12.3, 'shards2', 12, -0.4),
    (12.9, 'charged', 0, 0),
    # the teapot
    (14.0, 'whistle', 9, 0.4), (14.5, 'spit1', 9, 0.4), (15.1, 'scald1', 4, -0.4), (15.3, 'draw3', 0, 0.2),
    (15.6, 'tether_take', 2, 0.2),
    (16.8, 'tether_throw', 1, 0.2), (17.35, 'teapot_smash1', 13, 0.1), (17.39, 'gravity_kill', 0, 0), (17.9, 'shards3', 13, 0.1),
    (18.1, 'heal', 0, 0),
    # the Great Urn
    (18.7, 'urn_step1', 14, -0.3), (19.6, 'urn_step2', 13, -0.25), (20.5, 'urn_step1', 11, -0.2), (20.9, 'urn_roar', 11, -0.15),
    (22.6, 'pulse1', 0, 0.15), (22.66, 'panel', 12, -0.4), (22.75, 'turn', 0, 0), (23.3, 'barrel2', 10, 0.6),
    (23.62, 'urn_slam', 10, -0.1), (23.66, 'land1', 0, 0),
    (23.72, 'urn_crack1', 10, -0.1), (23.7, 'landed', 6, 0), (24.4, 'firework1', 12, 0.6), (24.55, 'crate2', 12, 0.5),
    (25.6, 'charged', 0, 0),
    (26.1, 'pulse3', 0, 0.15), (26.16, 'panel', 14, 0.3), (26.25, 'turn', 0, 0), (27.15, 'landed', 6, 0), (27.2, 'urn_smash', 11, 0),
    (27.22, 'land2', 0, 0),
    (27.26, 'gravity_kill', 0, 0), (29.3, 'clear', 0, 0),
]
# loops: (from, to, file, blocks away, side)
RUNNING = [(0, 32, 'room_loop', 0, 0), (10.2, 11.1, 'gust_loop', 0, 0), (12.6, 17.35, 'teapot_loop', 7, 0.4),
           (15.75, 16.8, 'tether_loop', 2, 0.2),
           (22.85, 23.66, 'gust_loop', 0, 0), (22.9, 24.4, 'fuse_loop', 11, 0.6), (26.35, 27.2, 'gust_loop', 0, 0)]
FADES = {'music_calm': ((0, 1), (32, 1)), 'music_fight': ((0, 0), (1.6, 0), (2.4, 1), (28.6, 1), (30.2, 0)),
         'music_danger': ((0, 0), (17.9, 0), (18.7, 1), (27.6, 1), (29.0, 0))}


def placed(name, x, blocks, side):
    """How Minecraft sets it in the world: straight down to nothing at its distance."""
    far = next(v[2] for k, v in e.EVENTS.items() if name in e.files_of(k))
    gain = 1 - blocks / far if far else 1.0
    left, right = np.cos((side + 1) * np.pi / 4), np.sin((side + 1) * np.pi / 4)
    return x * gain * (np.array([left, right]) * np.sqrt(2) if side else 1.0)


def scene():
    n = count(32)
    out = np.zeros((n, 2))
    for name, points in FADES.items():
        out += heard(name)[:n] * line(n, *points)[:, None]
    for at, name, blocks, side in SCENE:
        s.lay(out, placed(name, heard(name), blocks, side), count(at))
    for a, b, name, blocks, side in RUNNING:
        x = heard(name)
        x = np.concatenate([x] * (int((b - a) * SR / len(x)) + 1))[:count(b - a)]
        s.lay(out, placed(name, s.fade(x, 0.06, 0.12), blocks, side), count(a))
    return s.fade(out, 0.01, 1.2)


def build():
    os.makedirs(FOLDER, exist_ok=True)
    lines = []
    for name, make in (('music', music), ('scene', scene)):
        x = make()
        top = s.true_peak(x)
        # the game's mixer would cut what is above full scale: here it is held under it
        if top > 0.98:
            x = x * s.ceiling(x, 0.97)[:, None]
        s.encode(x, os.path.join(FOLDER, name + '.ogg'), 6)
        lines.append(f'mix/{name}.ogg  {len(x) / SR:.1f} s, {s.loudness(x):.1f} LUFS, true peak before the limiter {s.to_db(top):.1f} dBFS')
    return lines
