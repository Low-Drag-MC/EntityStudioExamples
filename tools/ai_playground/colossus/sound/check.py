"""python tools/ai_playground/colossus/sound/check.py [events...] : measures the finished sounds, because nobody listens while they are made.

Reads what is shipped (the .ogg files and sounds.json) and prints a table and tests with OK or LOOK in front. Draws every sound to
tmp/showcase/colossus/sound/look/sounds*.png. Where the recordings are at hand the great blows are held against real ones.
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
    print('file                 sec  ch    peak  moment    LUFS  crest  centre  starts   end      KB')
    for event in names:
        for name in e.files_of(event):
            path = os.path.join(e.SOUNDS, name + '.ogg')
            channels, rate, samples = header(path)
            x = kept[name] = s.decode(path, channels)
            m = mono(x)
            peak = to_db(s.true_peak(x))
            crest = to_db(np.abs(m).max() / np.sqrt(np.mean(m[np.abs(m) > 0.02 * np.abs(m).max()] ** 2)))
            start = 1000 * np.argmax(np.abs(m) > 0.1 * np.abs(m).max()) / SR
            end = to_db(np.abs(m[-count(0.0005):]).max() + 1e-6) - to_db(np.abs(m).max())
            print(f'{name:18s} {samples / SR:6.2f}  {channels}  {peak:6.1f}  {s.moment(x):6.1f}  {s.loudness(x):6.1f}  '
                  f'{crest:5.1f}  {centroid(m):6.0f}  {start:4.0f} ms  {end:4.0f}  {os.path.getsize(path) / 1024:6.1f}')
            wrong = []
            if rate != SR or len(x) != samples:
                wrong.append(f'rate {rate}, {samples} samples said, {len(x)} decoded')
            if channels != (2 if event in e.STEREO else 1):
                wrong.append('channels')
            if peak > -1.0:
                wrong.append('too loud a peak')
            if event not in e.LOOPS and end > -30:
                wrong.append('does not end')
            if abs(m.mean()) > 0.002:
                wrong.append('not centred')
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
            loud = [np.nonzero(np.abs(kept[name]) > 0.03 * np.abs(kept[name]).max())[0][-1] for name in files]
            pictures = [shape(kept[name], min(max(loud), SR)) for name in files]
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
            spots = np.arange(1, score.BARS * 4) * score.BEAT
        usual = np.array([np.mean(np.abs(bands(x[k:k + m]) - bands(x[k - m:k]))) for k in spots])
        level = to_db(np.sqrt(np.mean(x[:m] ** 2))) - to_db(np.sqrt(np.mean(x[-m:] ** 2)))
        good = jump <= np.percentile(step, 99.9) and slope <= np.percentile(bend, 99.9) and there <= 1.1 * np.max(usual)
        most = lambda y: np.percentile(y, 99)
        say(good, f'{event:13s} {len(x) / SR:7.3f} s  jump {jump:.4f} (usual step up to {most(step):.4f})  bend {slope:.4f} (up to '
                  f'{most(bend):.4f})  level {level:+.1f} dB  spectrum {there:.1f} dB (usual {np.median(usual):.1f}, up to {most(usual):.1f})')

    if all(name in kept for name in e.MUSIC):
        import itertools
        import score
        print('\nmusic')
        lengths = {name: header(os.path.join(e.SOUNDS, name + '.ogg'))[2] for name in e.STEMS}
        say(set(lengths.values()) == {score.N}, f'every loop has {score.N} samples, {score.N / SR:.4f} s: {lengths}')

        def strange(x):
            """How much of the sound between 230 and 1400 Hz lies on notes that are neither in the chord of the moment nor in the
            tune: for each chord of the loop, from 0 to 1."""
            out = []
            for beat, beats, _, tones in score.chords(score.LOOP):
                y = x[int(beat * score.BEAT):int((beat + beats) * score.BEAT)].mean(1)
                a = np.abs(np.fft.rfft(y * np.hanning(len(y)), 1 << 17)) ** 2
                f = np.fft.rfftfreq(1 << 17, 1 / SR)
                a, f = a[(f > 230) & (f < 1400)], f[(f > 230) & (f < 1400)]
                notes = 69 + 12 * np.log2(f / 440)
                top = (a > np.roll(a, 1)) & (a > np.roll(a, -1)) & (np.abs(notes - np.round(notes)) < 0.35)
                share = np.bincount(np.round(notes[top]).astype(int) % 12, a[top], 12)
                right = set(tones) | {m % 12 for text in (score.THEME, score.AGAINST) for b, _, m, *_ in score.line(text) if beat <= b < beat + beats}
                out.append(1 - share[list(right)].sum() / share.sum())
            return np.array(out)

        alone_ = {name: strange(kept[name]) for name in e.STEMS}
        for name, x in alone_.items():
            print(f'        {name:12s} notes outside the chord: {100 * np.median(x):.0f} % in the middle, {100 * x.max():.0f} % at most')
        for one, two in itertools.combinations(e.STEMS, 2):
            # halfway through a fade both are heard at 0.7
            both = 0.707 * (kept[one] + kept[two])
            x = strange(both)
            worst = np.max(x - np.maximum(alone_[one], alone_[two]))
            peak = to_db(s.true_peak(both))
            say(worst < 0.08 and peak < 0, f'{one[6:]} into {two[6:]}: {100 * np.median(x):.0f} % / {100 * x.max():.0f} % outside, never more than '
                f'{100 * max(worst, 0):.0f} % above the stranger of the two; {s.loudness(both):.1f} LUFS, peak {peak:.1f} dBFS')
        drum = np.abs(s.eq(kept['music_awake'].mean(1), ('low', 150)))
        hits = [np.argmax(drum[int(k * score.BEAT * 2):][:count(0.3)]) / SR for k in range(1, 48)]
        say(np.ptp(hits) < 0.2, f'the pulse of music_awake falls every {2 * score.BEAT / SR:.3f} s, a bar is {4 * score.BEAT} samples ({4 * score.BEAT / SR:.3f} s)')

    real = {'cannon': ('nps/nri-cannon.mp3', 0.4), 'thunder': (397952, 0.4), 'rocks': ('nps/nri-RockslideYOSE.mp3', 0.3), 'explosion': (132929, 0.4)}
    if any(name.startswith('stomp') for name in kept) and all(os.path.exists(os.path.join(s.DOWNLOADS[0], *(f'fsd/{k}.wav' if isinstance(k, int) else k).split('/')))
                                                              for k, _ in real.values()):
        print('\ngreat blows: level in dB and centre of the spectrum in Hz over time, ours and real ones')
        parts = (0, 0.05, 0.2, 0.5, 1.0, 1.8)
        print(' ' * 16 + ''.join(f'{a:5.2f}-{b:4.2f} s    ' for a, b in zip(parts, parts[1:])))
        sounds = {name: kept[name] for name in ('step1', 'stomp1', 'slam1', 'rock_land1', 'swat', 'knee1', 'lies_down') if name in kept}
        for name, (k, share) in real.items():
            x = s.read(f'fsd/{k}.wav' if isinstance(k, int) else k, 1)
            sounds['real ' + name] = x[s.onset(x, share, 5):]
        for name, x in sounds.items():
            x = np.pad(x / np.abs(x).max(), (0, count(2)))
            rows = [x[count(a):count(b)] for a, b in zip(parts, parts[1:])]
            print(f'  {name:14s}' + ''.join(f'{to_db(np.sqrt(np.mean(r ** 2)) + 1e-6):5.0f} {centroid(r):6.0f}    ' for r in rows))

    print('\ntables')
    with open(e.TABLE, encoding='utf-8') as file:
        table = json.load(file)
    said = {sound['name'].split(':')[1] for row in table.values() for sound in row['sounds']}
    there = {f[:-4] for f in os.listdir(e.SOUNDS) if f.endswith('.ogg')}
    say(said == there,
        f'{len(table)} events, {len(there)} files; without a file: {sorted(said - there)}, without an event: {sorted(there - said)}')
    say(set(table) == set(e.EVENTS), 'every event of the list is in sounds.json')
    with open(e.WORDS, encoding='utf-8') as file:
        words = json.load(file)
    keys = {row['subtitle'] for row in table.values() if 'subtitle' in row}
    say(keys == set(words['en_us']) == set(words['zh_cn']), f'{len(keys)} subtitles in both languages')
    size = sum(os.path.getsize(os.path.join(e.SOUNDS, f)) for f in os.listdir(e.SOUNDS)) / 1e6
    say(size < 12, f'{size:.2f} MB')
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
