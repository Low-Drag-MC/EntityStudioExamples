"""Mixes to judge the sounds by, made of the finished .ogg files the way the game plays them: `scene`, building up and then a minute of
battle; `fades`, the music from peace to war and back.

The battle is played out in small: everybody strikes as often as his kind does in UnitType.java, whoever is hit is heard, and no more
than two sounds of an event begin in one tick, as in Effects.java.
"""
import os

import numpy as np

import events as e
import sound as s
from sound import SR, count, line

TICK = 0.05
LONG = 88.0
# when the music turns to war and when it ends
WAR, OVER = 21.0, 79.0
# kind: (how many, life, damage, seconds from strike to strike, when they arrive, what is heard of the strike)
TOYS = {'soldier': (18, 122, 13, 1.2, 25, None), 'musketeer': (11, 74, 22, 2.0, 23, 'musket'), 'cannon': (2, 170, 34, 4.0, 22, 'cannon'),
        'nutcracker': (1, 700, 36, 1.5, 44, None)}
MICE = {'swordmouse': (46, 66, 7, 0.9, 25, None), 'slinger': (22, 42, 10, 1.6, 24, 'sling'), 'ram': (2, 230, 30, 1.8, 35, None),
        'mouse_king': (1, 560, 25, 1.1, 40, None)}
# (second, event, side): what is done and said before and during the fight
SAID = [
    (0.6, 'select', 0), (0.68, 'reply_gatherer', -0.2), (1.9, 'order', 0), (2.0, 'go_gatherer', -0.2),
    (3.6, 'laid', 0.3), (4.4, 'select', 0), (4.5, 'reply_robot', 0.1), (5.7, 'order', 0), (5.8, 'go_robot', 0.1), (6.6, 'train_whistle', 0.4),
    (7.2, 'trained', -0.4), (8.6, 'select', 0), (8.7, 'reply_soldier', 0.2), (9.6, 'order', 0), (9.7, 'go_soldier', 0.2),
    (11.0, 'refused', 0), (12.4, 'built', 0.3), (14.0, 'camp', -0.5), (16.0, 'select', 0), (16.1, 'reply_musketeer', 0.3),
    (17.0, 'order', 0), (17.1, 'go_musketeer', 0.3), (18.2, 'trained', -0.4), (19.6, 'alarm', 0),
    (21.4, 'select', 0), (21.5, 'reply_cannon', -0.2), (22.2, 'order', 0), (22.3, 'go_cannon', -0.2),
    (29.0, 'select', 0), (29.1, 'reply_soldier', 0.1), (29.8, 'order', 0), (29.9, 'go_soldier', 0.1),
    (36.0, 'train_whistle', -0.4), (38.0, 'hero_mice', 0), (41.6, 'hero_toys', 0), (45.0, 'select', 0), (45.1, 'reply_nutcracker', 0.1), (45.9, 'order', 0), (46.0, 'go_nutcracker', 0.1),
    (52.5, 'alarm', 0), (56.0, 'crumble', 0.5), (60.0, 'order', 0), (60.1, 'go_musketeer', 0.2), (74.0, 'crumble', -0.3), (OVER, 'won', 0)]


def heard(name, event):
    """A finished sound, stereo."""
    x = s.decode(os.path.join(e.SOUNDS, name + '.ogg'), 2 if event in e.STEREO else 1)
    return x if x.ndim == 2 else np.stack([x, x], 1)


def battle(rng):
    """(second, event, side from -1 to 1) of all that is heard of it."""
    out, units = [], []
    for side, army in enumerate((TOYS, MICE)):
        for kind, (many, life, damage, reload, comes, shot) in army.items():
            for k in range(many):
                # most of them at once, the others one by one as they are trained
                late = rng.uniform(0, 4) if k < 0.55 * many or many < 3 else rng.uniform(8, 48)
                units.append({'side': side, 'kind': kind, 'life': life, 'damage': damage, 'reload': reload, 'shot': shot,
                              'at': rng.uniform(-0.8, 0.8), 'next': comes + late})
    coming = []
    for tick in range(int(OVER / TICK)):
        now, hits = tick * TICK, {0: [], 1: []}
        for unit in units:
            foes = [other for other in units if other['side'] != unit['side'] and other['life'] > 0 and other['next'] < now + 5]
            if unit['life'] <= 0 or now < unit['next'] or not foes:
                continue
            unit['next'] = now + unit['reload'] * (1 if unit['shot'] else rng.choice([1, 1, 2]))
            foe = min(foes, key=lambda other: abs(other['at'] - unit['at']) + rng.uniform(0, 0.3))
            if unit['shot']:
                out.append((now, unit['shot'], unit['at']))
            if unit['kind'] == 'cannon':
                out.append((now + 0.7, 'burst', foe['at']))
                coming += [(now + 0.7, other, 34) for other in foes if abs(other['at'] - foe['at']) < 0.1][:5]
            elif unit['kind'] == 'ram' or unit['side'] == 1 and rng.random() < 0.12:
                out.append((now, 'hit_building', unit['at']))
            else:
                coming.append((now + (0.25 if unit['shot'] else 0), foe, unit['damage']))
        for when, foe, damage in [c for c in coming if c[0] <= now]:
            if foe['life'] > 0:
                foe['life'] -= damage
                hits[foe['side']].append(foe)
                if foe['life'] <= 0:
                    out.append((now, ('fall_toy', 'fall_mouse')[foe['side']], foe['at']))
        coming = [c for c in coming if c[0] > now]
        for side, hurt in hits.items():
            # one that is hit twice in a tick is heard once
            for foe in {id(foe): foe for foe in hurt}.values():
                out.append((now, ('hit_toy', 'hit_mouse')[side], foe['at']))
        if tick % 24 == 0 and 24 < now:
            out.append((now, 'tower', -0.6))
    return out


def work(rng):
    """Those who gather and build all the while."""
    out = []
    for worker in range(7):
        out += [(t, 'gather', -0.7 + 0.12 * worker) for t in np.arange(0.3 + 0.37 * worker, OVER, 1.0) if (t + 2.1 * worker) % 9 < 6]
        out += [(t, 'bring', -0.5) for t in np.arange(7.5 + 1.3 * worker, OVER, 9.0)]
    out += [(t, 'hammer', 0.3) for first in (4.2, 4.55) for t in np.arange(first, 12.3, 0.8)]
    out += [(t, 'burns', 0.5 + rng.uniform(-0.1, 0.1)) for t in np.arange(50, 56, 0.35)]
    return out


def scene(parts=False):
    n = count(LONG)
    rng = np.random.default_rng(8)
    layers = {'music': np.zeros((n, 2)), 'fight': np.zeros((n, 2)), 'work': np.zeros((n, 2)), 'said': np.zeros((n, 2)), 'loops': np.zeros((n, 2))}
    war = np.clip((np.arange(n) / SR - WAR) / 2.0, 0, 1)
    ends = line(n, (OVER - 0.5, 1), (OVER + 0.3, 0))
    # both run from the first tick on
    for name, level in (('music_peace_loop', np.cos(war * np.pi / 2)), ('music_war_loop', np.sin(war * np.pi / 2))):
        layers['music'] += np.resize(heard(name, name), (n, 2)) * (level * ends)[:, None]
    for name, points in (('night_loop', ((0, 1),)), ('march_toys_loop', ((8, 0), (10, 0.6), (23, 1), (27, 0.3), (70, 0.2), (74, 0))),
                         ('march_mice_loop', ((15, 0), (20, 1), (25, 1), (30, 0.4), (66, 0.2), (70, 0))),
                         # the train goes round, once past the one who listens
                         ('train_loop', ((0, 0.2), (8, 1), (16, 0.2), (30, 0.2), (38, 1), (46, 0.2), (60, 0.2), (68, 1), (76, 0.2)))):
        layers['loops'] += np.resize(heard(name, name), (n, 2)) * line(n, *points)[:, None] * (1 if name in e.STEREO else 1 - 2 / 24)
    kept, begun, heard_ = {}, {}, {}
    everything = [(*row, 'fight') for row in battle(rng)] + [(*row, 'work') for row in work(rng)] + [(*row, 'said') for row in SAID]
    for t, event, side, layer in sorted(everything):
        key = event, int(t / TICK)
        begun[key] = begun.get(key, 0) + 1
        if begun[key] > 2 or t > OVER and event != 'won':
            continue
        heard_[event] = heard_.get(event, 0) + 1
        name = rng.choice(e.files_of(event))
        x = kept[name] if name in kept else kept.setdefault(name, heard(name, event))
        far = e.EVENTS[event][3]
        if far:
            # as from two blocks off, a little higher or lower each time
            ratio = 0.92 + 0.16 * rng.random()
            x = s.pan(s.respeed(x[:, 0], ratio, int(len(x) / ratio)), side) * (1 - 2 / far)
        s.lay(layers[layer], x, count(int(t / TICK) * TICK))
    if parts:
        return layers, heard_
    return s.fade(sum(layers.values()), 0.02, 2.0)


def fades():
    """Peace, war, peace: over two seconds each time, at moments that fit no bar."""
    n = count(64)
    t = np.arange(n) / SR
    war = np.clip((t - 19.3) / 2, 0, 1) - np.clip((t - 42.1) / 2, 0, 1)
    out = sum(np.resize(heard(name, name), (n, 2)) * level[:, None]
              for name, level in (('music_peace_loop', np.cos(war * np.pi / 2)), ('music_war_loop', np.sin(war * np.pi / 2))))
    return s.fade(out, 0, 2.0)


def build():
    lines = []
    for name, make in (('fades', fades), ('scene', scene)):
        x = make()
        top = s.true_peak(x)
        # the game's mixer would cut what is above full scale: here it is held under it
        if top > 0.98:
            x = x * s.ceiling(x, 0.97)[:, None]
        s.encode(x, os.path.join(s.WORK, name + '.ogg'), 6)
        lines.append(f'{name}.ogg  {len(x) / SR:.1f} s, {s.loudness(x):.1f} LUFS, true peak before the limiter {s.to_db(top):.1f} dBFS')
    return lines
