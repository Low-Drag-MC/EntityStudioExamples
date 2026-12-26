"""python tools/ai_playground/band/music/check.py [song...]: measures the finished files, because nobody listens while they are made.

Reads only what is shipped (the .ogg and .json files). Prints numbers with OK or LOOK in front, and draws the arrangement and
the spectra of every song to tmp/showcase/band/.
"""
import json
import os
import site
import subprocess
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path[:0] = [HERE]
if site.getusersitepackages() not in sys.path:
    sys.path.append(site.getusersitepackages())

import numpy as np
from PIL import Image, ImageDraw

import sound as s
from song import ASSETS, SPACE, STEMS
from sound import SR, count

SONGS = ('swamp_shuffle', 'crypt_disco', 'thunder_parade')
bad = 0


def say(good, text):
    global bad
    bad += not good
    print(('  OK    ' if good else '  LOOK  ') + text)


# ---- what is heard, found again without knowing the notes

def onsets(x, hop=128, size=1024, sharp=0.06):
    """Where something begins: jumps of the spectrum, in seconds and how strong."""
    x = np.concatenate([np.zeros(size), x if x.ndim == 1 else x.mean(1), np.zeros(size)])
    n = (len(x) - size) // hop
    edges = np.unique(np.round(np.exp(np.linspace(np.log(2), np.log(size // 2), 28))).astype(int))
    power = np.empty((n, len(edges) - 1))
    window = np.hanning(size)
    for a in range(0, n, 4096):
        rows = np.arange(a, min(n, a + 4096))
        spectrum = np.abs(np.fft.rfft(x[rows[:, None] * hop + np.arange(size)] * window, axis=1))
        power[rows] = np.add.reduceat(spectrum, edges[:-1], 1)[:, :len(edges) - 1]
    top = np.percentile(power, 99.5, 0)
    level = np.log10(power / top + 1e-3)
    ahead = 4
    flux = np.zeros(n)
    flux[ahead:] = np.maximum(level[ahead:] - level[:-ahead], 0).mean(1)
    near = np.convolve(flux, np.ones(120) / 120, 'same')
    peak = (flux[1:-1] >= flux[:-2]) & (flux[1:-1] > flux[2:]) & (flux[1:-1] > sharp * np.percentile(flux, 99.7)) & (flux[1:-1] > 1.15 * near[1:-1])
    k = np.nonzero(peak)[0] + 1
    # the middle of the window that just caught the attack
    return (k * hop + size / 2 - size - ahead * hop / 2) / SR + 0.0055, flux[k]


def matched(times, found, within=0.020):
    times = np.asarray(times)
    if not len(times):
        return 1.0, 0.0
    near = np.abs(times[:, None] - found[None, :])
    best = near.min(1)
    lean = np.median(found[near.argmin(1)][best < within] - times[best < within]) if np.any(best < within) else 0
    return float(np.mean(best < within)), float(lean)


def heard_notes(x, rows, most=1.0):
    """Looks for each written note in the spectrum of its middle: the strongest place within a semitone and a half of its lowest
    two harmonics, against the places a semitone beside. Gives (semitones off, dB above the neighbours, midi, seconds)."""
    m = x.mean(1)
    out = []
    for t, long, midi in rows:
        a = t + min(0.3 * long, 0.12)
        part = m[count(a):count(min(t + 0.92 * long, a + most))]
        if len(part) < count(0.07):
            continue
        size = 1 << 17
        level = np.abs(np.fft.rfft(part * np.hanning(len(part)), size))
        f = 69 + 12 * np.log2(np.maximum(np.fft.rfftfreq(size, 1 / SR), 1) / 440)
        best = None
        for up in (0, 12):
            here = np.nonzero(np.abs(f - midi - up) < 1.5)[0]
            k = here[np.argmax(level[here])]
            inside = level[np.abs(f - midi - up) < 0.35].max()
            beside = max(level[np.abs(f - midi - up - side) < 0.35].max() for side in (-1, 1))
            row = (f[k] - midi - up, 20 * np.log10(inside / beside), midi, t)
            if best is None or level[k] > best[0]:
                best = level[k], row
        out.append(best[1])
    return out


# ---- pictures

INK = {'drums': (235, 95, 80), 'bass': (110, 190, 90), 'guitar': (245, 170, 60), 'voice': (190, 120, 240), 'extra': (120, 170, 210)}


def spectrum_picture(x, title, wide=1800, high=260, low=35, top=15000, size=4096):
    m = x.mean(1)
    hop = (len(m) - size) // wide
    frames = np.stack([m[k * hop:k * hop + size] for k in range(wide)]) * np.hanning(size)
    level = 20 * np.log10(np.abs(np.fft.rfft(frames, axis=1)) + 1e-6)
    f = np.exp(np.linspace(np.log(top), np.log(low), high)) * size / SR
    k = f.astype(int)
    v = level[:, k] * (1 - f + k) + level[:, k + 1] * (f - k)
    v = np.clip((v - v.max() + 72) / 72, 0, 1).T[..., None]
    a, b, c = np.array([12, 14, 24]), np.array([150, 60, 130]), np.array([255, 235, 170])
    image = Image.fromarray(np.where(v < 0.5, a + (b - a) * v * 2, b + (c - b) * (v * 2 - 1)).astype('u1'))
    draw = ImageDraw.Draw(image)
    for hz in (50, 100, 200, 500, 1000, 2000, 5000, 10000):
        y = int(np.interp(np.log(hz), [np.log(low), np.log(top)], [high, 0]))
        draw.line([(0, y), (6, y)], fill='white')
        draw.text((8, y - 6), str(hz), fill=(220, 220, 220))
    draw.text((60, 3), title, fill='white')
    return image


def roll_picture(data, wide=1800, high=560):
    """The notes of all stems, the sections with their energy, and the three charts below."""
    image = Image.new('RGB', (wide, high + 150), (14, 16, 26))
    draw = ImageDraw.Draw(image)
    x = lambda t: int(t / data['length'] * wide)
    ends = [k['t'] for k in data['sections'][1:]] + [data['length']]
    for part, end in zip(data['sections'], ends):
        shade = int(22 + 34 * part['energy'])
        draw.rectangle([x(part['t']), 0, x(end) - 2, high], fill=(shade // 2, shade // 2, shade))
        draw.text((x(part['t']) + 4, 4), f"{part['name']} / {part['focus']}", fill='white')
    for t in data['events']['bars']:
        draw.line([(x(t), 18), (x(t), high)], fill=(45, 48, 66))
    y = lambda midi: int(high - 90 - (midi - 24) / 66 * (high - 120))
    for stem in ('bass', 'guitar', 'voice'):
        for t, long, midi, *_ in data['events'][stem]:
            draw.rectangle([x(t), y(midi) - 2, max(x(t + long) - 1, x(t) + 1), y(midi) + 1], fill=INK[stem])
    for k, name in enumerate(('kick', 'tom', 'snare', 'hat', 'crash', 'stick')):
        for t in data['events'][name]:
            draw.line([(x(t), high - 12 * k - 10), (x(t), high - 12 * k - 2)], fill=INK['drums'])
    for k, (level, chart) in enumerate(data['charts'].items()):
        base = high + 8 + 48 * k
        draw.text((2, base), level, fill=(160, 160, 160))
        for t, lane, long, stem in chart:
            draw.rectangle([x(t), base + 10 * lane, max(x(t + long), x(t) + 1), base + 10 * lane + 7], fill=INK[stem])
    return image


def stack(images, path):
    out = Image.new('RGB', (max(i.width for i in images), sum(i.height + 3 for i in images)))
    y = 0
    for image in images:
        out.paste(image, (0, y))
        y += image.height + 3
    os.makedirs(os.path.dirname(path), exist_ok=True)
    out.save(path)


# ---- the checks

def meter(path):
    """Loudness and true peak as ffmpeg measures them."""
    text = subprocess.run(['ffmpeg', '-hide_banner', '-nostats', '-i', path, '-af', 'ebur128=peak=true', '-f', 'null', '-'],
                          capture_output=True, text=True).stderr
    text = text[text.rindex('Summary'):]
    find = lambda word: float(text[text.index(word) + len(word):].split()[0])
    return find('I:'), find('Peak:'), find('LRA:')


def rules(name, data):
    for level, (low, high) in {'easy': (1.0, 1.6), 'normal': (2.0, 3.0), 'hard': (3.5, 5.5)}.items():
        chart = data['charts'][level]
        t = np.array([n[0] for n in chart])
        faults = []
        rate = len(t) / (t[-1] - t[0])
        peak = max(int(np.sum((t >= a) & (t < a + 1))) for a in t)
        if list(t) != sorted(t):
            faults.append('not sorted')
        if t[0] < 2.0 or t[-1] > data['length'] - 1.5:
            faults.append('too near an end')
        if peak > 9:
            faults.append(f'{peak} in one second')
        together = int(np.sum(np.diff(t) < 1e-6))
        if level == 'easy' and together:
            faults.append('two at once')
        heard = {'drums': {v for k in ('kick', 'snare', 'crash', 'tom', 'hat', 'stick') for v in data['events'][k]},
                 **{stem: {n[0] for n in data['events'][stem]} for stem in ('bass', 'guitar', 'voice')}}
        strays = [n for n in chart if n[0] not in heard[n[3]]]
        if strays:
            faults.append(f'{len(strays)} not on an event, first {strays[0]}')
        for lane in range(4):
            mine = [n for n in chart if n[1] == lane]
            for a, b in zip(mine, mine[1:]):
                if b[0] - a[0] < 0.11 or b[0] < a[0] + a[2] + 0.05:
                    faults.append(f'lane {lane} crowded at {b[0]}')
        row = 1
        for a, b in zip(chart, chart[1:]):
            row = row + 1 if a[1] == b[1] and b[0] - a[0] < 0.3 else 1
            if row > 3:
                faults.append(f'lane {b[1]} {row} times in a row at {b[0]}')
        grid = [abs(n[0] - near(data, n[0])) for n in chart]
        if max(grid) > 0.0051:
            faults.append(f'{1000 * max(grid):.1f} ms off the grid')
        parts = ', '.join(f"{stem} {sum(n[3] == stem for n in chart)}" for stem in ('voice', 'guitar', 'bass', 'drums'))
        say(low <= rate <= high and not faults, f'{level:6s} {len(chart):3d} notes, {rate:.2f} a second (most in one second {peak}), '
            f'{sum(n[2] > 0 for n in chart)} held, {together} double; {parts}' + (' -- ' + '; '.join(faults[:4]) if faults else ''))


def near(data, t):
    """The nearest place of the grid of sixteenths and triplets."""
    spb = 60 / data['bpm']
    beat = (t - data['offset']) / spb
    places = [0, 0.25, 0.5, 0.75, 1, 1 / 3, 2 / 3] if not data['swing'] else [0, 1, 0.5 + data['swing'] / 2, 1 / 3, 2 / 3]
    whole = np.floor(beat + 1e-9)
    return data['offset'] + (whole + min(places, key=lambda p: abs(beat - whole - p))) * spb


def song(name):
    print(name)
    sounds = os.path.join(ASSETS, 'sounds')
    with open(os.path.join(ASSETS, 'songs', name + '.json'), encoding='utf-8') as file:
        data = json.load(file)
    stems = {k: s.decode(os.path.join(sounds, f'{name}_{k}.ogg'), 2) for k in STEMS if os.path.exists(os.path.join(sounds, f'{name}_{k}.ogg'))}
    lengths = {len(x) for x in stems.values()}
    say(len(lengths) == 1, f'{len(stems)} stems of {sorted(lengths)} samples, {min(lengths) / SR:.2f} s, json says {data["length"]}')
    whole = sum(stems.values())
    mix = os.path.join(s.WORK, 'mix', f'{name}_check.wav')
    os.makedirs(os.path.dirname(mix), exist_ok=True)
    subprocess.run(['ffmpeg', '-y', '-v', 'error', '-f', 'f32le', '-ar', str(SR), '-ac', '2', '-i', '-', '-c:a', 'pcm_f32le', mix],
                   input=whole.astype('<f4').tobytes(), check=True)
    loud, peak, spread = meter(mix)
    say(-14.7 <= loud <= -13.3 and peak <= -1.0, f'sum of the stems: {loud:.1f} LUFS, true peak {peak:.1f} dBTP, loudness range {spread:.1f} LU')
    dc = max(abs(x.mean(0)).max() for x in stems.values())
    ends = max(max(np.abs(x[:8]).max(), np.abs(x[-8:]).max()) for x in stems.values())
    begin = np.argmax(np.abs(whole).max(1) > 0.01) / SR
    say(dc < 1e-3 and ends < 2e-3 and begin <= 0.05, f'DC {dc:.5f}, level at the ends {ends:.5f}, first sound at {1000 * begin:.0f} ms')

    heard = data['events']
    for stem in ('drums', 'bass', 'guitar', 'voice'):
        # the long waves of a bass look like jumps themselves: only clear ones count there
        times, strong = onsets(stems[stem], sharp=0.25 if stem == 'bass' else 0.06)
        if stem == 'drums':
            groups = {k: heard[k] for k in ('kick', 'snare', 'tom', 'crash', 'hat', 'stick') if heard[k]}
            everything = sorted({t for v in groups.values() for t in v})
        else:
            groups = {stem: [n[0] for n in heard[stem]]}
            everything = [n[0] for n in heard[stem]]
        for k, v in groups.items():
            share, lean = matched(v, times)
            # how many would match if the notes stood where nothing is played
            luck = np.mean([matched(np.array(v) + off, times)[0] for off in (-0.047, 0.047)])
            say(share >= 0.9, f'{k}: {100 * share:.0f}% of {len(v)} events have an onset within 20 ms (typically {1000 * lean:+.0f} ms; '
                f'{100 * luck:.0f}% if moved by 47 ms)')
        # and the other way round: no loud onset that no event tells of
        strong = times[strong > 0.35 * np.percentile(strong, 97)]
        say(True, f'{stem}: {100 * matched(strong, np.array(everything))[0]:.0f}% of {len(strong)} clear onsets are events')
    late = voice_onsets(stems['voice'], heard['voice'])
    near = np.abs(late) < 0.020
    # singers slide and a room rings on, so this one is only told, not judged
    say(True, f'voice: the pitch of {100 * near.mean():.0f}% of {len(late)} events takes over within 20 ms of where they are written '
        f'(typically {1000 * np.median(late[near]):+.0f} ms), {100 * np.mean(np.abs(late) < 0.035):.0f}% within 35 ms')
    for stem, rows in (('voice', [n[:3] for n in heard['voice'] if n[1] >= 0.2]), ('bass', [n[:3] for n in heard['bass'] if n[1] >= 0.17]),
                       ('guitar', [n[:3] for n in heard['guitar'] if n[3] == 'solo' and n[1] >= 0.17])):
        off = heard_notes(stems[stem], rows)
        if not off:
            continue
        cents = np.array([o[0] for o in off])
        exact = np.abs(cents) < 0.4
        tune = 100 * np.median(cents[exact]) if exact.any() else 99
        wrong = [f'{t:.1f}s {midi}{c:+.1f}' for c, _, midi, t in off if abs(c) >= 0.4]
        say(exact.mean() >= 0.93 and abs(tune) < 12, f'{stem}: {100 * exact.mean():.0f}% of {len(off)} notes stand where they are written, '
            f'{tune:+.0f} cents in the middle, {np.median([o[1] for o in off]):.0f} dB above their neighbours'
            + (f'; not: {", ".join(wrong[:6])}' if wrong else ''))

    rules(name, data)
    balance(data, stems)
    pictures = [roll_picture(data), spectrum_picture(whole, f'{name}: everything', high=300)]
    pictures += [spectrum_picture(x, k, high=150) for k, x in stems.items()]
    stack(pictures, os.path.join(s.WORK, f'{name}.png'))
    size = sum(os.path.getsize(os.path.join(sounds, f)) for f in os.listdir(sounds) if f.startswith(name))
    print(f'        {size / 1e6:.2f} MB')


def voice_onsets(x, rows):
    """A singer glides: a note begins where its pitch outweighs the one before, or, on the same pitch or after a rest, where the
    loudness comes back. Gives how late (seconds) each note is."""
    m = x.mean(1)
    leans = []
    before = None
    for t, long, midi, _ in rows:
        a = max(0, count(t - 0.14))
        part = m[a:count(t + 0.16)]
        k = np.arange(len(part)) / SR
        window = np.hanning(count(0.03))

        def tone(note):
            # how much of the sound is at this pitch and its harmonics
            return sum(np.abs(np.convolve(part * np.exp(-2j * np.pi * up * s.midi_hz(note) * k), window, 'same')) for up in (1, 2, 3, 4))

        new, middle = tone(midi), count(0.14)
        joined = before is not None and before[2] != midi and t - before[0] - before[1] < 0.05
        if joined:
            old = tone(before[2])
            ahead = new / np.percentile(new[middle:], 80) - old / np.percentile(old[:middle], 80)
            turns = np.nonzero((ahead[:-1] <= 0) & (ahead[1:] > 0))[0]
        else:
            low = new[max(0, middle - count(0.08)):middle].argmin() + max(0, middle - count(0.08))
            turns = low + np.nonzero(new[low:] > 0.5 * np.percentile(new[middle:], 80))[0][:1]
        leans.append((turns[np.abs(turns - middle).argmin()] - middle) / SR if len(turns) else 1)
        before = t, long, midi
    return np.array(leans)


def balance(data, stems):
    """How loud each part of the song is, and in the chorus who has the lows and who the middle."""
    whole = sum(stems.values())
    ends = [k['t'] for k in data['sections'][1:]] + [data['length']]
    line = []
    for part, end in zip(data['sections'], ends):
        x = whole[count(part['t']):count(end)]
        line.append(f"{part['name']} {s.loudness(x):.1f}")
    print('        loudness: ' + ', '.join(line))
    for part, end in [(p, e) for p, e in zip(data['sections'], ends) if p['name'] == 'chorus'][-1:]:
        a, b = count(part['t']), count(end)
        table = {}
        for k, x in stems.items():
            power = np.abs(np.fft.rfft(x[a:b].mean(1))) ** 2
            f = np.fft.rfftfreq(b - a, 1 / SR)
            table[k] = {band: power[(f >= lo) & (f < hi)].sum() for band, lo, hi in (('lows', 35, 120), ('middle', 400, 3500), ('highs', 6000, 16000))}
        for band in ('lows', 'middle', 'highs'):
            total = sum(row[band] for row in table.values())
            shares = {k: 100 * row[band] / total for k, row in table.items()}
            text = f'{band} of the last chorus: ' + ', '.join(f'{k} {v:.0f}%' for k, v in sorted(shares.items(), key=lambda p: -p[1]))
            say({'lows': shares['drums'] + shares['bass'] > 90, 'middle': max(shares, key=shares.get) == 'voice', 'highs': True}[band], text)


def small_ones():
    sounds = os.path.join(ASSETS, 'sounds')
    with open(os.path.join(ASSETS, 'sounds.json'), encoding='utf-8') as file:
        listed = json.load(file)
    names = {e['name'].split(':')[1] for row in listed.values() for e in row['sounds']}
    there = {f[:-4] for f in os.listdir(sounds) if f.endswith('.ogg')}
    say(names == there, f'sounds.json lists {len(names)} files, {len(there)} are there' + (f'; differ: {sorted(names ^ there)}' if names != there else ''))
    with open(os.path.join(s.WORK, 'subtitles.json'), encoding='utf-8') as file:
        texts = json.load(file)
    keys = {row['subtitle'] for row in listed.values() if 'subtitle' in row}
    say(all(set(t) == keys for t in texts.values()), f'{len(keys)} subtitles in {len(texts)} languages')
    for name in sorted(there):
        if any(name.startswith(song) for song in SONGS):
            continue
        x = s.decode(os.path.join(sounds, name + '.ogg'), 1)
        peak = float(s.to_db(np.abs(x).max()))
        seam = abs(x[0] - x[-1]) / (np.abs(np.diff(x)).max() + 1e-12)
        loop = name == 'crowd_loop'
        good = -6.6 <= peak <= -2.7 and abs(x.mean()) < 2e-3 and (seam < 1 if loop else abs(x[-1]) < 3e-3 and abs(x[0]) < 0.05)
        say(good, f'{name}: {len(x) / SR:.3f} s, peak {peak:.1f} dBFS, {s.to_db(np.sqrt(np.mean(x ** 2))):.1f} rms' + (f', seam {seam:.2f}' if loop else ''))
    total = sum(os.path.getsize(os.path.join(sounds, f)) for f in os.listdir(sounds))
    say(total < 12e6, f'all sounds together {total / 1e6:.2f} MB')


def main():
    names = sys.argv[1:] or SONGS
    for name in names:
        song(name)
    if not sys.argv[1:]:
        print(SPACE)
        small_ones()
    print(f'{bad} to look at')


if __name__ == '__main__':
    main()
