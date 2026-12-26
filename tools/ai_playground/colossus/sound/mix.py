"""Mixes to judge the sounds by, made of the finished .ogg files at the levels the game gives them: `scene`, a minute and a half of the
game; `fades`, the four loops of the music faded into each other at moments that fit nothing."""
import os

import numpy as np

import events as e
import sound as s
from sound import SR, count, line

FOLDER = os.path.join(s.WORK, 'mix')
# how loud Cue.java plays them; what is not in the list is played at 1
LOUD = {'step': 2.5, 'stomp': 4, 'heave': 3, 'slam': 4, 'pull_free': 3, 'sweep': 3, 'swat': 3, 'rock_pick': 2.5, 'rock_throw': 2.5,
        'rock_land': 3.5, 'shake': 4, 'roar': 5, 'groan': 4, 'knee': 4, 'wake': 4, 'fall': 5, 'lies_down': 5, 'grab': 0.7, 'hop': 0.7,
        'slip': 0.8, 'roll': 0.6, 'land': 0.8, 'hurt': 0.8, 'raise': 0.6, 'plunge': 1.2, 'clang': 0.8, 'seal_breaks': 3, 'tired': 0.6, 'won': 1.5}


def event_of(name):
    return next(k for k in e.EVENTS if name in e.files_of(k))


def heard(name):
    """A finished sound, stereo."""
    x = s.decode(os.path.join(e.SOUNDS, name + '.ogg'), 2 if event_of(name) in e.STEREO else 1)
    return x if x.ndim == 2 else np.stack([x, x], 1)


def placed(name, x, blocks, side):
    """How Minecraft sets it in the world: a volume above 1 only carries further, and it goes straight down to nothing at the end."""
    event = event_of(name)
    far, loud = e.EVENTS[event][2], LOUD.get(event, 1.0)
    gain = min(1.0, loud) * (max(0.0, 1 - blocks / (far * max(1.0, loud))) if far else 1.0)
    left, right = np.cos((side + 1) * np.pi / 4), np.sin((side + 1) * np.pi / 4)
    return x * gain * (np.array([left, right]) * np.sqrt(2) if side else 1.0)


# (second, file, blocks away, side from -1 to 1)
SCENE = [
    # the valley, somebody walks; the hill wakes in second 8
    (8.0, 'wake', 26, 0), (11.6, 'roar1', 26, 0),
    *((15.0 + 1.8 * k, f'step{1 + k % 4}', 24 - 1.5 * k, 0.1 * (-1) ** k) for k in range(5)),
    (24.0, 'heave1', 14, 0.1), (25.4, 'stomp1', 12, 0.1), (26.0, 'hop1', 0, 0), (26.55, 'land1', 0, 0), (27.4, 'step2', 13, -0.1),
    (28.4, 'heave2', 13, 0.2), (30.25, 'slam1', 7, 0.2), (30.2, 'roll', 0, 0), (31.2, 'grab1', 0, 0),
    *((31.6 + 0.33 * k, f'climb{1 + k % 4}', 0, 0.1 * (-1) ** k) for k in range(5)),
    (33.2, 'pull_free', 6, 0), (33.6, 'grab2', 0, 0), (34.3, 'groan1', 9, 0.2), (35.0, 'creak_loop', 1, 0),
    *((34.9 + 0.33 * k, f'climb{1 + (3 * k) % 4}', 0, 0.1 * (-1) ** k) for k in range(8)),
    (38.0, 'shake1', 5, 0), (38.7, 'slip1', 0, 0), (39.2, 'tired', 0, 0), (39.9, 'tired', 0, 0), (40.4, 'grab3', 0, 0), (40.6, 'tired', 0, 0),
    *((41.2 + 0.33 * k, f'climb{1 + (3 * k) % 4}', 0, 0.1 * (-1) ** k) for k in range(5)),
    (43.0, 'raise', 0, 0), (44.2, 'clang1', 1, 0), (45.4, 'raise', 0, 0), (46.6, 'plunge1', 1, 0), (46.75, 'groan2', 6, 0),
    (49.0, 'raise', 0, 0), (50.2, 'plunge2', 1, 0), (50.3, 'roar2', 6, 0), (53.2, 'raise', 0, 0), (54.4, 'plunge3', 1, 0), (54.5, 'seal_breaks', 1, 0),
    (55.0, 'groan3', 6, 0), (56.1, 'knee1', 9, 0),
    # on the ground again, for the last time
    (60.4, 'heave3', 18, -0.3), (61.3, 'sweep1', 10, -0.2), (62.6, 'swat', 12, 0.3), (63.6, 'rock_pick', 16, -0.2), (64.95, 'rock_throw1', 16, -0.2),
    (66.35, 'rock_land1', 4, 0.4), (66.5, 'hurt1', 0, 0), (67.6, 'stomp2', 9, 0), (68.2, 'land2', 0, 0),
    (70.4, 'plunge1', 1, 0), (70.5, 'seal_breaks', 1, 0), (70.5, 'won', 1, 0), (71.0, 'roar1', 8, 0), (72.7, 'knee2', 9, 0), (74.5, 'lies_down', 9, 0),
    (80.0, 'bloom', 8, 0), (83.0, 'breath1', 6, 0), (88.5, 'breath2', 6, 0),
]
# loops: (from, to, file, blocks away, side)
RUNNING = [(0, 95, 'valley_loop', 0, 0), (31.0, 57.5, 'wind_high_loop', 0, 0), (41.0, 54.5, 'seal_hum_loop', 2, 0.2), (35.0, 42.0, 'creak_loop', 1, 0)]
FADES = {'music_still': ((0, 1), (9, 1), (12, 0), (95, 0)), 'music_awake': ((0, 0), (11, 0), (14, 1), (31, 1), (33, 0), (95, 0)),
         'music_climb': ((0, 0), (31, 0), (33, 1), (56, 1), (59, 0), (95, 0)), 'music_last': ((0, 0), (57, 0), (60, 1), (70.4, 1), (71.2, 0), (95, 0))}
SILENT = {'creak_loop'}


def scene():
    n = count(95)
    out = np.zeros((n, 2))
    for name, points in FADES.items():
        out += np.resize(heard(name), (n, 2)) * line(n, *points)[:, None]
    s.lay(out, heard('music_rest'), count(77.5))
    for at, name, blocks, side in SCENE:
        if name not in SILENT:
            s.lay(out, placed(name, heard(name), blocks, side), count(at))
    for a, b, name, blocks, side in RUNNING:
        x = heard(name)
        x = np.concatenate([x] * (int((b - a) * SR / len(x)) + 1))[:count(b - a)]
        s.lay(out, placed(name, s.fade(x, 0.5, 0.8), blocks, side), count(a))
    return s.fade(out, 0.3, 3.0)


def fades():
    """From one loop to the next every 13.7 seconds, over 1.5 seconds, first up and then down again."""
    turns = ['music_still', 'music_awake', 'music_climb', 'music_last', 'music_climb', 'music_still', 'music_last', 'music_awake']
    n = count(13.7 * len(turns))
    out = np.zeros((n, 2))
    t = np.arange(n) / SR
    for name in e.STEMS:
        level = np.zeros(n)
        for k, other in enumerate(turns):
            if other == name:
                level += np.sin(np.pi / 2 * np.clip((t - 13.7 * k) / 1.5 + (k == 0), 0, 1)) * np.cos(np.pi / 2 * np.clip((t - 13.7 * (k + 1)) / 1.5, 0, 1))
        out += np.resize(heard(name), (n, 2)) * level[:, None]
    return s.fade(out, 0, 2.0)


def build():
    os.makedirs(FOLDER, exist_ok=True)
    lines = []
    for name, make in (('fades', fades), ('scene', scene)):
        x = make()
        top = s.true_peak(x)
        # the game's mixer would cut what is above full scale: here it is held under it
        if top > 0.98:
            x = x * s.ceiling(x, 0.97)[:, None]
        s.encode(x, os.path.join(FOLDER, name + '.ogg'), 6)
        lines.append(f'mix/{name}.ogg  {len(x) / SR:.1f} s, {s.loudness(x):.1f} LUFS, true peak before the limiter {s.to_db(top):.1f} dBFS')
    return lines
