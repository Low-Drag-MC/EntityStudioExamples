"""python tools/ai_playground/fishing/sound/check.py [events...] : measures the finished sounds, because nobody listens while they are made.

Reads what is shipped (the .ogg files and sounds.json) and prints a table and tests with OK or LOOK in front. Draws every sound to
tmp/showcase/fishing/sound/look/sounds*.png.
"""
import json
import os
import struct
import sys

sys.dont_write_bytecode = True
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path[:0] = [HERE]
import build

bad = 0


def say(good, text):
    global bad
    bad += not good
    print(('  OK    ' if good else '  LOOK  ') + text)


def header(path):
    """What the file itself says: (channels, rate, samples). The game stops at exactly this sample."""
    with open(path, 'rb') as file:
        data = file.read()
    k = data.index(b'\x01vorbis')
    channels, rate = struct.unpack_from('<BI', data, k + 11)
    return channels, rate, struct.unpack_from('<q', data, data.rindex(b'OggS') + 6)[0]


def main():
    build.alone()
    import numpy as np
    import events as e
    import sound as s
    from sound import SR, count, to_db

    def centroid(x):
        a = np.abs(np.fft.rfft(x * np.hanning(len(x)))) ** 2
        return float(np.sum(a * np.fft.rfftfreq(len(x), 1 / SR)) / (a.sum() + 1e-20))

    def bands(x):
        """Level in seven bands from 60 Hz, in dB."""
        a = np.abs(np.fft.rfft(x * np.hanning(len(x)))) ** 2
        f = np.fft.rfftfreq(len(x), 1 / SR)
        return np.array([10 * np.log10(a[(f >= lo) & (f < 2 * lo)].sum() / len(x) + 1e-9)
                         for lo in (62, 125, 250, 500, 1000, 2000, 4000, 8000)])

    def mono(x):
        return x if x.ndim == 1 else x.mean(1)

    names = sys.argv[1:] or list(e.EVENTS)
    kept = {}
    print('file                 sec  ch    peak  moment    LUFS  crest  centre  >5 kHz  starts   end      KB')
    for event in names:
        for name in e.files_of(event):
            path = os.path.join(e.SOUNDS, name + '.ogg')
            channels, rate, samples = header(path)
            x = kept[name] = s.decode(path, channels)
            m = mono(x)
            peak = to_db(s.true_peak(x))
            crest = to_db(np.abs(m).max() / np.sqrt(np.mean(m[np.abs(m) > 0.02 * np.abs(m).max()] ** 2)))
            # a tenth of its height is reached so late
            start = 1000 * np.argmax(np.abs(m) > 0.1 * np.abs(m).max()) / SR
            share = np.abs(np.fft.rfft(m)) ** 2
            sharp = 100 * share[int(5000 * len(m) / SR):].sum() / share.sum()
            end = to_db(np.abs(m[-count(0.0005):]).max() + 1e-6) - to_db(np.abs(m).max())
            print(f'{name:18s} {samples / SR:6.2f}  {channels}  {peak:6.1f}  {s.moment(x):6.1f}  {s.loudness(x):6.1f}  '
                  f'{crest:5.1f}  {centroid(m):6.0f}  {sharp:4.1f} %  {start:4.1f} ms  {end:4.0f}  {os.path.getsize(path) / 1024:6.1f}')
            wrong = []
            if rate != SR or len(x) != samples:
                wrong.append(f'rate {rate}, {samples} samples said, {len(x)} decoded')
            if channels != (2 if event in e.STEREO else 1):
                wrong.append('channels')
            if peak > -1.0:
                wrong.append('too loud a peak')
            if event not in e.LOOPS and end > -30:
                wrong.append('does not end')
            if event not in e.LOOPS and start > (500 if event == 'dawn' else 200 if event in e.SOFT else 5):
                wrong.append('begins late')
            if event not in e.LOOPS and max(np.abs(np.diff(m[:4], prepend=0.0)).max(), np.abs(m[-1])) > 0.05 * np.abs(m).max() and event in e.SOFT:
                wrong.append('begins or ends with a step')
            if abs(m.mean()) > 0.002:
                wrong.append('not centred')
            if sharp > 18:
                wrong.append('sharp')
            if event not in e.LOOPS and channels == 2 and np.abs(np.sum(x[:, 0] * x[:, 1])) < 0.2 * np.sum(m ** 2):
                wrong.append('empty in the middle')
            if wrong:
                say(False, f'{name}: {", ".join(wrong)}')

    print('\nvariants (1 would be the same sound)')

    def shape(x, length):
        """The picture of a sound: level over time and pitch, without its loudness."""
        size, hop = 1024, 128
        x = np.pad(x, (0, length + size))
        frames = np.stack([x[k:k + size] for k in range(0, length, hop)]) * np.hanning(size)
        a = np.abs(np.fft.rfft(frames, axis=1)) ** 2
        edges = np.unique(np.geomspace(3, size // 2, 40).astype(int))
        d = 10 * np.log10(np.add.reduceat(a, edges, 1) + 1e-9)
        return np.maximum(d - d.max(), -45)

    for event in names:
        files = e.files_of(event)
        if len(files) > 1:
            voices = [mono(kept[name]) for name in files]
            loud = [np.nonzero(np.abs(x) > 0.03 * np.abs(x).max())[0][-1] for x in voices]
            pictures = [shape(x, min(max(loud), SR)) for x in voices]
            same, apart = [], []
            for a in range(len(files)):
                for b in range(a):
                    one, two = pictures[a], pictures[b]
                    there = np.maximum(one, two) > -40
                    same.append(np.corrcoef(one[there], two[there])[0, 1])
                    apart.append(np.mean(np.abs(one[there] - two[there])))
            say(max(same) < 0.95 and min(apart) > 3,
                f'{event:14s} likeness up to {max(same):.2f}, at least {min(apart):.1f} dB apart')

    print('\nloops: the join against the inside of the loop')
    for event in names:
        if event not in e.LOOPS:
            continue
        x = mono(kept[event])
        step = np.abs(np.diff(x))
        jump = abs(x[0] - x[-1])
        slope = abs((x[1] - x[0]) - (x[-1] - x[-2]))
        bend = np.abs(np.diff(x, 2))
        # how much the spectrum changes from one twentieth of a second to the next: at the join, and anywhere
        m = count(0.05)
        whole = np.concatenate([x[-20 * m:], x[:20 * m]])
        there = np.mean(np.abs(bands(whole[20 * m:21 * m]) - bands(whole[19 * m:20 * m])))
        spots = np.linspace(m, len(x) - 2 * m, 200).astype(int)
        if event in e.MUSIC:
            # the loop begins with a bar: held against the other beats, where notes begin as well
            import score
            _, beats, clock, _ = score.written(event)
            spots = np.array([count(clock(b)) for b in range(1, beats)])
        spots = spots[(spots > m) & (spots < len(x) - m)]
        usual = np.array([np.mean(np.abs(bands(x[k:k + m]) - bands(x[k - m:k]))) for k in spots])
        level = to_db(np.sqrt(np.mean(x[:m] ** 2))) - to_db(np.sqrt(np.mean(x[-m:] ** 2)))
        # a note that begins with the loop bends the wave as every note does, and more must not come of the join
        sharpest = np.percentile(bend, 99.9)
        if event in e.MUSIC:
            sharpest = max(sharpest, np.percentile([bend[k - 2000:k + 2000].max() for k in spots], 75))
        if np.sqrt(np.mean(x[-m:] ** 2)) < 3e-4:
            say(jump < 1e-3, f'{event:13s} {len(x) / SR:7.3f} s  ends in silence and begins out of it, jump {jump:.4f}')
            continue
        good = jump <= np.percentile(step, 99.9) and slope <= sharpest and there <= 1.1 * np.max(usual)
        most = lambda y: np.percentile(y, 99)
        say(good, f'{event:13s} {len(x) / SR:7.3f} s  jump {jump:.4f} (usual step up to {most(step):.4f})  bend {slope:.4f} (up to '
                  f'{most(bend):.4f})  level {level:+.1f} dB  spectrum {there:.1f} dB (usual {np.median(usual):.1f}, up to {most(usual):.1f})')

    pieces = [name for name in e.MUSIC if name in kept]
    if pieces:
        import score
        print('\nmusic')
        for name in pieces:
            n, beats, clock, notes_ = score.written(name)
            long = header(os.path.join(e.SOUNDS, name + '.ogg'))[2]
            say(long == n, f'{name}: {long} samples, {long / SR:.3f} s, {60 * beats / (n / SR):.2f} beats a minute')
            # how much between 230 and 1400 Hz lies on notes that aren't written there (nor are overtones of low ones that are)
            x, out = kept[name], []
            for beat in range(0, beats, 2):
                a, b = count(clock(beat)), count(clock(beat + 2))
                y = x[a:b].mean(1)
                if np.sqrt(np.mean(y ** 2)) < 0.004:
                    continue
                size = 1 << 17
                a = np.abs(np.fft.rfft(y * np.hanning(len(y)), size)) ** 2
                f = np.fft.rfftfreq(size, 1 / SR)
                a, f = a[(f > 230) & (f < 1400)], f[(f > 230) & (f < 1400)]
                notes = 69 + 12 * np.log2(f / 440)
                top = (a > np.roll(a, 1)) & (a > np.roll(a, -1)) & (np.abs(notes - np.round(notes)) < 0.35)
                share = np.bincount(np.round(notes[top]).astype(int) % 12, a[top], 12)
                now = [m for b, long_, m, *_ in notes_ if b < beat + 2 and b + long_ > beat - 0.5]
                right = {m % 12 for m in now} | {(m + up) % 12 for m in now if m < 55 for up in (4, 7, 10)}
                out.append(1 - share[list(right)].sum() / share.sum())
            say(np.median(out) < 0.10, f'{name}: notes that are not written: {100 * np.median(out):.0f} % in the middle, {100 * np.percentile(out, 95):.0f} % in the worst twentieth')
            # do its notes begin on its beats? The level in a band, 400 times a second, against a comb of beats
            y = s.follow(s.eq(x.mean(1), ('high', 40), ('low', 5000)), 0.002, 0.05)[::SR // 400]
            rise = np.maximum(0, np.diff(np.log(y + 1e-4)))
            lags = np.arange(-24, 25)
            at = np.array([clock(b) for b in range(beats)]) * (SR / (SR // 400))
            score_ = [rise[(np.round(at + lag).astype(int)) % len(rise)].sum() for lag in lags]
            off = 1000 * lags[int(np.argmax(score_))] * (SR // 400) / SR
            say(abs(off) <= 12, f'{name}: its beats come {off:+.0f} ms from where they are counted')

    names_ = 'C C# D Eb E F F# G G# A Bb B'.split()
    tuned = [name for name in ('bite1', 'bite2', 'bite3', 'catch1', 'catch2', 'new_kind', 'record', 'dawn', 'broke', 'won', 'gives', 'light_loop') if name in kept]
    if tuned:
        print('\nwhat has a tune: its strongest tones, all to be notes of D major (and B flat in broke)')
    for name in tuned:
        x = mono(kept[name])
        a = np.abs(np.fft.rfft(x * np.hanning(len(x)), 1 << 19)) ** 2
        f = np.fft.rfftfreq(1 << 19, 1 / SR)
        low = 1500 if name.startswith('bite') else 250 if name.startswith('catch') else 65
        a, f = a[(f > low) & (f < 3000)], f[(f > low) & (f < 3000)]
        tops = [k for k in np.argsort(a)[::-1][:4000] if 0 < k < len(a) - 1 and a[k] >= a[k - 1] and a[k] >= a[k + 1]]
        found = []
        for k in tops:
            if all(abs(np.log2(f[k] / g)) > 0.04 for g, _ in found):
                found.append((f[k], a[k]))
            if len(found) == (1 if name.startswith('bite') else 6):
                break
        found = [(69 + 12 * np.log2(g / 440), v) for g, v in found if v > 0.02 * found[0][1]]
        right = {2, 4, 6, 7, 9, 11, 1} | ({10} if name == 'broke' else set())
        say(all(round(m) % 12 in right for m, _ in found) and abs(found[0][0] - round(found[0][0])) < 0.15,
            f'{name:10s} ' + '  '.join(f'{names_[round(m) % 12]}{round(m) // 12 - 1} {m - round(m):+.2f}' for m, _ in found))

    print('\nmoments the game counts on')
    def loud_at(x, a, b):
        return float(to_db(np.sqrt(np.mean(mono(x)[count(a):count(b)] ** 2)) + 1e-9))
    for name in ('aims1', 'aims2'):
        if name in kept:
            y = s.follow(mono(kept[name]), 0.02, 0.05)
            top = np.argmax(y) / SR
            say(1.55 <= top <= 1.80, f'{name}: loudest at {top:.2f} s, the thrust is at 1.70')
    if 'breach' in kept:
        x = kept['breach']
        a, b, c = loud_at(x, 0.02, 0.45), loud_at(x, 0.95, 1.65), loud_at(x, 2.15, 2.3)
        say(a - b > 9, f'breach: the sea opens at {a:.0f} dB, overhead {b:.0f} dB, just before the crash {c:.0f} dB; {len(x) / SR:.2f} s')
    if 'lap_loop' in kept and 'waves_loop' in kept:
        say(len(kept['lap_loop']) == len(kept['waves_loop']), f"lap_loop and waves_loop: {len(kept['lap_loop'])} and {len(kept['waves_loop'])} samples")
    if 'bite1' in kept and 'nibble1' in kept:
        for a in e.files_of('bite'):
            gap = min(s.moment(kept[a]) - s.moment(kept[b]) for b in e.files_of('nibble'))
            say(gap > 5, f'{a} is {gap:.1f} dB louder than the loudest nibble and {len(kept[a]) / len(kept["nibble1"]):.1f} times as long')

    print('\ntables')
    with open(e.TABLE, encoding='utf-8') as file:
        table = json.load(file)
    said = {sound['name'].split(':')[1] for row in table.values() for sound in row['sounds']}
    there = {f[:-4] for f in os.listdir(e.SOUNDS) if f.endswith('.ogg')}
    say(said == there,
        f'{len(table)} events, {len(there)} files; without a file: {sorted(said - there)}, without an event: {sorted(there - said)}')
    say(set(table) == {*e.EVENTS, *e.ALSO}, 'every event of the list is in sounds.json')
    with open(e.WORDS, encoding='utf-8') as file:
        words = json.load(file)
    keys = {row['subtitle'] for row in table.values() if 'subtitle' in row}
    say(keys == set(words['en_us']) == set(words['zh_cn']), f'{len(keys)} subtitles in both languages')
    size = sum(os.path.getsize(os.path.join(e.SOUNDS, f)) for f in os.listdir(e.SOUNDS)) / 1e6
    say(size < 10, f'{size:.2f} MB')
    distant = {row['name'].split(':')[1]: row.get('attenuation_distance') for r in table.values() for row in r['sounds']}
    wrong = [name for name, far in distant.items() if (far is None) != (header(os.path.join(e.SOUNDS, name + '.ogg'))[0] == 2) and not name.startswith('clicks')]
    say(not wrong, f'what has a place is mono and has a distance, what is at the ear is stereo {wrong or ""}')
    draw(kept, s, np)
    print(f'\n{bad} to look at' if bad else '\nall good')


def draw(kept, s, np):
    """Every sound as a picture of pitch (up, 80 Hz to 16 kHz) over time, with its waveform below."""
    from PIL import Image, ImageDraw
    wide, high, wave, across = 440, 150, 36, 4
    cells = []
    for name, x in kept.items():
        m = x if x.ndim == 1 else x.mean(1)
        size = 512 if len(m) < s.SR else 1024 if len(m) < 10 * s.SR else 4096
        padded = np.concatenate([np.zeros(size), m, np.zeros(2 * size)])
        at = np.linspace(size // 2, size // 2 + len(m), wide).astype(int)
        level = np.abs(np.fft.rfft(np.stack([padded[k:k + size] for k in at]) * np.hanning(size), 4 * size, axis=1))
        f = np.geomspace(16000, 80, high) * 4 * size / s.SR
        v = 20 * np.log10(level[:, f.astype(int)].T + 1e-7)
        v = np.clip((v - v.max() + 70) / 70, 0, 1)[..., None]
        a, b, c = np.array([12, 14, 24]), np.array([160, 60, 120]), np.array([255, 240, 180])
        image = Image.new('RGB', (wide, high + wave + 14), (30, 30, 34))
        image.paste(Image.fromarray(np.where(v < 0.5, a + (b - a) * v * 2, b + (c - b) * (v * 2 - 1)).astype('u1')), (0, 14))
        pen = ImageDraw.Draw(image)
        pen.text((3, 1), f'{name}  {len(m) / s.SR:.2f} s', fill=(255, 230, 120))
        for hz in (300, 1000, 3000, 10000):
            y = 14 + int(np.interp(np.log(hz), [np.log(80), np.log(16000)], [high, 0]))
            pen.line([(0, y), (5, y)], fill=(200, 200, 200))
        top = np.abs(m).max() + 1e-9
        for k, part in enumerate(np.array_split(m, wide)):
            h = int(np.abs(part).max() / top * wave) if len(part) else 0
            pen.line([(k, 14 + high + wave), (k, 14 + high + wave - h)], fill=(120, 200, 230))
        cells.append(image)
    for page in range(0, len(cells), 32):
        some = cells[page:page + 32]
        sheet = Image.new('RGB', (across * (wide + 4), -(-len(some) // across) * (high + wave + 18)), (60, 60, 64))
        for k, image in enumerate(some):
            sheet.paste(image, (k % across * (wide + 4), k // across * (high + wave + 18)))
        folder = os.path.join(s.WORK, 'look')
        os.makedirs(folder, exist_ok=True)
        sheet.save(os.path.join(folder, f'sounds{page // 32 + 1}.png'))


if __name__ == '__main__':
    main()
