"""The game's own sounds: the clicks of hit notes, the string that slips, the crowd, the stage. One channel each, and short.

The four clicks are tuned to G A D E, notes that fit all three songs. The crowd is made of the voices of `Merry Orks`, wood, claps
and metal are recordings from the same libraries as the band, bells and cloth are computed.
"""
import json
import os
from concurrent.futures import ProcessPoolExecutor

import numpy as np

import players as p
import sound as s
from sound import SR, TAU, count, eq, lay

SMALL = 'jazz/Samples/perc/oh/'
METAL = 'vcsl/Idiophones/Struck Idiophones/'


def recording(path, share=0.12):
    x = s.read(path).mean(1)
    return s.level(x[s.onset(x, share):])


def faster(x, ratio, n=None):
    """A recording played faster and so higher."""
    n = int(len(x) / ratio) if n is None else n
    return s.respeed(x, np.full(n, float(ratio)), n)


def hall(x, seed, t60=1.2, amount=0.25, bright=5000):
    """A room around a sound of one channel."""
    wet = s.convolve(x, s.room(seed, t60, 1.2, bright)[:, 0])
    return x + amount * wet * np.sqrt(np.mean(x ** 2) / (np.mean(wet ** 2) + 1e-12))


def bell(hz, seconds, t60, shine=1.0):
    """A small bell: the partials of a struck bar, the high ones gone first."""
    t = np.arange(count(seconds)) / SR
    out = np.zeros(len(t))
    for ratio, gain in ((1, 1.0), (2.756, 0.45 * shine), (5.404, 0.22 * shine), (8.933, 0.08 * shine)):
        if hz * ratio < 15000:
            out += gain * np.sin(TAU * hz * ratio * t) * s.fall(t, t60 / ratio ** 0.8)
    return s.fade(out, 0.0006)


# ---- playing

def hit(lane):
    """A wood block on the lane's note: a click, a tone, and over before the next one."""
    n, t = count(0.115), np.arange(count(0.115)) / SR
    hz = s.midi_hz((79, 81, 86, 88)[lane])
    rng = np.random.default_rng(100 + lane)
    wood = recording(p.files(SMALL + 'woodblock/woodblock_hi_vl5_rr*.wav')[lane])
    own = np.abs(np.fft.rfft(wood[:count(0.12)] * np.hanning(count(0.12)), 1 << 16))
    own[:int(400 * (1 << 16) / SR)] = 0
    wood = faster(wood, hz * 2 / (own.argmax() * SR / (1 << 16)) if own.argmax() * SR / (1 << 16) > hz * 1.41
                  else hz / (own.argmax() * SR / (1 << 16)), n)
    tone = np.sin(TAU * hz * t) * s.fall(t, 0.09) + 0.45 * np.sin(TAU * 2.51 * hz * t) * s.fall(t, 0.035)
    click = eq(rng.normal(size=n), ('high', 2500), ('low', 9000)) * s.fall(t, 0.009)
    return s.fade(np.tanh(0.9 * s.level(wood) * s.fall(t, 0.1) + 0.75 * tone + 0.3 * click), 0.0003, 0.03)


def miss():
    """Fingers that slip on a dull string."""
    n = count(0.3)
    t = np.arange(n) / SR
    rng = np.random.default_rng(7)
    string = p.guitar(p.guitar_strings(), [(0.0, 0.16, 41, 0.8, 'x'), (0.045, 0.2, 40, 0.6, 'x')], n, 3)
    # the windings under a fingertip: a comb of ticks that slows down
    turns = np.cumsum(620 * np.exp(-t / 0.12) + 90) / SR
    ticks = np.maximum(np.sin(TAU * turns), 0) ** 6 * rng.normal(1, 0.5, n)
    scrape = eq(ticks * rng.normal(size=n), ('high', 500), ('peak', 1500, 1.2, 8), ('low', 3200)) * s.ease(t / 0.01) * s.fall(t, 0.24)
    out = s.level(eq(string, ('low', 1800))) + 0.55 * s.level(scrape)
    return s.fade(hall(s.bend(1.4 * out, 1.3), 5, 0.3, 0.12), 0.0005, 0.08)


def combo():
    """A handful of bells thrown upwards."""
    n = count(0.95)
    out = np.zeros(n)
    rng = np.random.default_rng(25)
    for k, midi in enumerate((79, 81, 86, 88, 91, 93, 98)):
        lay(out, bell(s.midi_hz(midi), 0.7, 0.5 + 0.05 * k), count(0.042 * k), 0.6 + 0.03 * k)
    for at in np.sort(rng.uniform(0.2, 0.6, 16)):
        lay(out, bell(s.midi_hz(rng.choice([98, 100, 103, 105, 110])), 0.3, 0.2, 0.4), count(at), 0.10 * (1 - at))
    return s.fade(hall(out, 8, 0.9, 0.22, 9000), 0.001, 0.25)


def star():
    """A star falls into its place: a rush upwards, then an open chord of bells over a cymbal."""
    n = count(1.7)
    t = np.arange(n) / SR
    out = np.zeros(n)
    rush = eq(np.random.default_rng(4).normal(size=n), ('high', 3000), ('low', 9000)) * s.ease(t / 0.16) * (t < 0.16)
    lay(out, rush, 0, 0.14)
    for k, (at, midi, gain) in enumerate(((0.0, 86, 0.5), (0.08, 91, 0.6), (0.16, 79, 0.7), (0.16, 86, 0.8), (0.165, 91, 0.9), (0.17, 98, 0.8))):
        lay(out, bell(s.midi_hz(midi), 1.5, 2.0 if at > 0.1 else 0.5), count(at), gain)
    ping = recording(p.files(METAL + 'Flexatone/flexatone1.wav')[0])
    lay(out, eq(ping[:count(0.5)], ('high', 2500)) * s.fall(np.arange(min(len(ping), count(0.5))) / SR, 0.35), count(0.16), 0.12)
    return s.fade(hall(out, 9, 1.2, 0.25, 9000), 0.001, 0.4)


# ---- the crowd

def voices(rows):
    return [recording(path) for row in rows for path in p.files(f'orks/samples/{row}_rr*.wav')]


def crowd(n, calls, places, sizes, rng, dark=5200, wrap=False):
    """Many throats: each call is cut from the recordings, made larger or smaller, and stands nearer or farther away."""
    out = np.zeros(n)
    for at, gain in places:
        x = calls[rng.integers(len(calls))]
        far = rng.uniform(0, 1)
        y = eq(faster(x, rng.uniform(*sizes)), ('low', dark * (1 - 0.6 * far)), ('high', 90))
        y = s.fade(y, 0.02, 0.08) * gain * (1 - 0.6 * far) * rng.uniform(0.6, 1)
        first = count(at)
        if wrap:
            # what hangs over the end is heard at the beginning
            np.add.at(out, (first + np.arange(len(y))) % n, y)
        else:
            lay(out, y, first)
    return out


def whistle(seconds, low, high, rng):
    """Two fingers in a mouth."""
    t = np.arange(count(seconds)) / SR
    k = t / seconds
    hz = low + (high - low) * np.sin(np.pi * np.clip(k * 1.15, 0, 1)) ** 1.5 + 25 * np.sin(TAU * 11 * t)
    tone = np.sin(TAU * np.cumsum(hz) / SR) + 0.12 * np.sin(2 * TAU * np.cumsum(hz) / SR)
    breath = eq(rng.normal(size=len(t)), ('peak', (low + high) / 2, 3, 18), ('high', 1200), ('low', 6000)) * 0.03
    return s.fade((tone + breath) * (0.8 + 0.2 * np.sin(TAU * 17 * t)), 0.03, 0.08)


def crowd_cheer():
    n, rng = count(3.3), np.random.default_rng(31)
    calls = voices(['misc/argh', 'misc/hey', 'misc/oi', 'misc/ey', 'vowels/a_from_car', 'vowels/a_from_pat', 'dipthongs/ay_from_day', 'misc/oh'])
    # they all break out at once and grow tired one by one
    times = np.concatenate([rng.exponential(0.12, 16), rng.uniform(0.1, 1.9, 34)])
    out = 0.9 * crowd(n, calls, [(t, 1.0 if t < 0.5 else 0.8) for t in times], (0.62, 1.45), rng)
    claps = [recording(path) for path in p.files('body/Samples/body/handclap_vl*_rr*.wav')]
    for _ in range(16):
        # everyone claps at a speed of their own
        beat, near = rng.uniform(0.16, 0.26), rng.uniform(0.25, 1)
        for at in np.arange(rng.uniform(0.05, 0.5), 2.9, beat):
            clap = faster(claps[rng.integers(len(claps))][:count(0.12)], rng.uniform(0.8, 1.2))
            lay(out, s.fade(clap, 0, 0.03), count(at + rng.normal(0, 0.012)), 0.5 * near * (1 - 0.25 * at))
    for at, seconds, low, high, gain in ((0.35, 0.5, 1700, 2900, 0.13), (1.0, 0.75, 1500, 3200, 0.16), (1.75, 0.45, 1900, 2700, 0.09)):
        lay(out, whistle(seconds, low, high, rng), count(at), gain)
    out = hall(out, 12, 1.5, 0.55, 5500)
    t = np.arange(n) / SR
    return s.press(out, -22, 3, 0.01, 0.2) * (1 - s.ease((t - 1.9) / 1.4)) * s.ease(t / 0.03)


def crowd_loop():
    n, rng = count(7.0), np.random.default_rng(32)
    words = voices(['vowels/o_from_ago', 'vowels/u_from_luck', 'vowels/i_from_pit', 'vowels/e_from_pet', 'dipthongs/o_from_go', 'misc/ay'])
    words += [recording(path) for path in p.files('orks/samples/misc/numbers_*.wav')]
    places = [(t, 1.0) for t in rng.uniform(0, 7, 64)]
    out = crowd(n, words, places, (0.5, 1.0), rng, 1700, True)
    # somebody louder now and then, and a few claps
    out += crowd(n, voices(['misc/hey', 'misc/oi', 'misc/blah']), [(0.9, 0.9), (2.7, 0.7), (4.4, 1.0), (5.9, 0.7)], (0.7, 1.1), rng, 1900, True)
    # the room of a loop has to go round as well: play it twice and keep the second time
    twice = hall(np.tile(out, 2), 13, 1.4, 0.5, 2600)
    slow = np.tile(s.press(np.tile(eq(twice, ('high', 110)), 2), -26, 3, 0.02, 0.3)[2 * n:3 * n], 2)
    # begins where the wave crosses zero
    k = np.nonzero((slow[:n - 1] <= 0) & (slow[1:n] > 0))[0]
    first = k[np.abs(slow[k + 1] - slow[k]).argmin()] + 1
    return slow[first:first + n]


def crowd_boo():
    n, rng = count(1.6), np.random.default_rng(33)
    calls = voices(['vowels/oo_from_too', 'vowels/oo_from_door', 'vowels/oo_from_good', 'misc/ugh', 'dipthongs/ou_from_tour'])
    out = np.zeros(n)
    for _ in range(26):
        x = calls[rng.integers(len(calls))]
        m = count(1.25)
        # it sinks as it goes
        ratio = rng.uniform(0.55, 0.95) * 2 ** (-np.linspace(0, rng.uniform(2, 5), m) / 12)
        y = s.fade(s.respeed(x, ratio, min(m, int(len(x) / ratio.max()))), 0.05, 0.15)
        lay(out, eq(y, ('low', rng.uniform(1200, 2800))), count(abs(rng.normal(0, 0.12))), rng.uniform(0.4, 1))
    t = np.arange(n) / SR
    return s.press(hall(out, 14, 1.0, 0.4, 3000), -22, 3, 0.01, 0.2) * s.ease(t / 0.03) * (1 - s.ease((t - 0.9) / 0.65))


# ---- the stage

def spotlight():
    """A switch as heavy as a door, its iron box, and the lamp that begins to hum."""
    n = count(0.75)
    t = np.arange(n) / SR
    out = np.zeros(n)
    box = recording(p.files(METAL + 'Anvil/Anvil_Hit2_v2_rr1_Mid.wav')[0])
    box = eq(faster(box, 0.42, count(0.5)), ('low', 3800)) * s.fall(np.arange(count(0.5)) / SR, 0.16)
    lay(out, s.level(box), count(0.03), 1.0)
    foot = recording(p.files('body/Samples/body/stomp_l_vl2_rr*.wav')[0])
    lay(out, eq(foot[:count(0.4)], ('high', 70), ('low', 1400)), count(0.03), 0.9)
    tick = recording(p.files('body/Samples/body/heel_r_vl2_rr*.wav')[1])
    lay(out, eq(faster(tick, 1.6)[:count(0.08)], ('high', 900)), 0, 0.6)
    lay(out, 0.5 * np.sin(TAU * 74 * t) * s.fall(t, 0.22), count(0.032))
    hum = np.sin(TAU * 100 * t) + 0.5 * np.sin(TAU * 200 * t) + 0.3 * np.sin(TAU * 400 * t)
    out += 0.05 * hum * s.ease((t - 0.06) / 0.05) * (1 - s.ease((t - 0.3) / 0.4))
    return s.fade(hall(out, 15, 0.8, 0.25, 4000), 0.0005, 0.2)


def curtain():
    """Pulleys rattle, velvet runs, its hem falls on the boards."""
    n, rng = count(1.55), np.random.default_rng(41)
    t = np.arange(n) / SR
    noise = rng.normal(size=n)
    pull = np.exp(-0.5 * ((t - 0.55) / 0.3) ** 2)
    folds = 0.65 + 0.35 * np.sin(TAU * np.cumsum(5 + 9 * pull) / SR)
    cloth = eq(noise, ('high', 250), ('low', 1500)) * pull * folds + 0.35 * eq(noise, ('high', 2000), ('low', 6500)) * pull ** 1.5 * folds
    out = 0.9 * s.level(cloth)
    wheel = recording(p.files(METAL + 'Ratchet/Ratchet1_Slow_rr1_Mid.wav')[0])
    wheel = eq(faster(wheel, 0.8), ('low', 3800), ('high', 300))[:count(1.05)]
    lay(out, s.fade(s.level(wheel), 0.05, 0.35), count(0.06), 0.55)
    foot = recording(p.files('body/Samples/body/halfstomp_l_vl1_rr*.wav')[0])
    lay(out, s.level(eq(foot[:count(0.3)], ('high', 80), ('high', 80), ('low', 700))), count(1.08), 0.6)
    return s.fade(hall(out, 16, 0.9, 0.2, 4500), 0.02, 0.2)


def ui_pick():
    """A plectrum on wood."""
    wood = recording(p.files(SMALL + 'woodblock/woodblock_lo_vl3_rr*.wav')[0])
    n = count(0.09)
    t = np.arange(n) / SR
    return s.fade(s.level(wood[:n]) * s.fall(t, 0.07) + 0.3 * np.sin(TAU * s.midi_hz(74) * t) * s.fall(t, 0.06), 0.0004, 0.025)


def ui_start():
    """Two clicks of the sticks and the whole band on one chord without a third, which fits before any of the songs."""
    n = count(1.75)
    drums = sum(p.drum(p.rusty(), [(0.30, 'kick', 1.0), (0.30, 'snare', 0.8), (0.30, 'crash', 0.8)], n, 51).values())
    sticks = sum(p.drum(p.rusty(), [(0.0, 'stick', 0.8), (0.15, 'stick', 0.95)], n, 54).values())
    chord = [(0.30, 1.1, midi, 0.95, 'o') for midi in (38, 45, 50, 57)]
    wall = p.amp(p.guitar(p.guitar_strings(), chord, n, 52, pick=1.0), 22, 'heavy', 5)
    low = eq(p.bass(p.bass_strings(), [(0.30, 1.1, 38, 0.9, 'f')], n, 53)[0], ('low', 900))
    out = s.level(drums.mean(1)) + 0.5 * s.level(sticks.mean(1)) + 0.45 * s.level(wall) + 0.3 * s.level(low)
    t = np.arange(n) / SR
    return hall(out, 17, 1.0, 0.18) * (1 - s.ease((t - 0.75) / 0.95))


SOUNDS = {  # what makes it, its peak in dBFS, how far it carries, its subtitles
    'hit1': (lambda: hit(0), -4, 32, 'Note hit', '击中音符'),
    'hit2': (lambda: hit(1), -4, 32, 'Note hit', '击中音符'),
    'hit3': (lambda: hit(2), -4, 32, 'Note hit', '击中音符'),
    'hit4': (lambda: hit(3), -4, 32, 'Note hit', '击中音符'),
    'miss': (miss, -5, 32, 'String slips', '琴弦打滑'),
    'combo': (combo, -5, 32, 'Combo rings out', '连击作响'),
    'star': (star, -4, 32, 'Star earned', '获得星星'),
    'crowd_cheer': (crowd_cheer, -3.5, 64, 'Monsters cheer', '怪物们欢呼'),
    'crowd_loop': (crowd_loop, -5.5, 48, 'Crowd murmurs', '观众低语'),
    'crowd_boo': (crowd_boo, -4, 64, 'Monsters boo', '怪物们喝倒彩'),
    'spotlight': (spotlight, -4, 48, 'Spotlight clunks on', '聚光灯咔嗒亮起'),
    'curtain': (curtain, -5, 48, 'Curtain moves', '幕布拉动'),
    'ui_pick': (ui_pick, -5, 32, 'Song picked', '选中曲目'),
    'ui_start': (ui_start, -4, 32, 'Band strikes up', '乐队开演'),
}


def make_one(name, folder):
    make, peak = SOUNDS[name][:2]
    x = make()
    x = x - x.mean() if name == 'crowd_loop' else eq(x, ('high', 45))
    if name != 'crowd_loop':
        x = s.fade(x, 0.0008, 0.012)
    x = s.level(x) * s.db(peak)
    s.encode(x, os.path.join(folder, name + '.ogg'), 4 if name != 'crowd_loop' else 3)
    return f'{name}: {len(x) / SR:.2f} s'


def build(assets, space, songs, stems):
    """Makes the game sounds, the sounds.json that lists them and the songs, and the texts of the subtitles."""
    folder = os.path.join(assets, 'sounds')
    with ProcessPoolExecutor(min(len(SOUNDS), os.cpu_count() or 1)) as pool:
        lines = list(pool.map(make_one, SOUNDS, [folder] * len(SOUNDS)))
    listed = {}
    for song in songs:
        for part in (*stems, 'preview'):
            listed[f'{song}_{part}'] = {'sounds': [{'name': f'{space}:{song}_{part}', 'stream': True}]}
    texts = {'en_us': {}, 'zh_cn': {}}
    for name, (_, _, far, english, chinese) in SOUNDS.items():
        entry = {'name': f'{space}:{name}', 'attenuation_distance': far}
        if name == 'crowd_loop':
            entry['stream'] = True
        key = f'{space}.subtitle.{name}'
        listed[name] = {'subtitle': key, 'sounds': [entry]}
        texts['en_us'][key], texts['zh_cn'][key] = english, chinese
    for path, data in ((os.path.join(assets, 'sounds.json'), listed), (os.path.join(s.WORK, 'subtitles.json'), texts)):
        with open(path, 'w', encoding='utf-8', newline='\n') as file:
            json.dump(data, file, indent=2, ensure_ascii=False)
            file.write('\n')
    return lines
