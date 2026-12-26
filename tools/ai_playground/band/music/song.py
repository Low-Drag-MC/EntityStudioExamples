"""A song on paper: bars and beats, melodies as text, who plays what, and from that the stems, the events and the files.

Beats count from 0 at the first stick click. A melody is text like 'E5:1.5/da D5:.5/-a r:1 | C5:4/wo': note, colon, beats,
slash, syllable (voice) or style (strings). Bars are parted by | and must add up, which catches slips of the pen.
"""
import json
import os
from concurrent.futures import ProcessPoolExecutor

import numpy as np

import players as p
import sound as s
from sound import SR, count, db, eq, lay

SPACE = 'es_examples_band'
ASSETS = os.path.join(s.ROOT, 'src', 'main', 'resources_ai_playground', 'assets', SPACE)
START = 0.03
STEMS = ('drums', 'bass', 'guitar', 'voice', 'extra')
SNARES, CRASHES = {'snare', 'rim', 'flam', 'buzz'}, {'crash', 'crash2', 'china'}


def beats_of(text):
    """'1.5' or '.25', and t for a third of a beat, '2t' for two thirds."""
    if text.endswith('t'):
        return float(text[:-1] or 1) / 3
    return float(text)


def line(text, beat, bar=4, up=0, style='', loud=0.8):
    """Reads a melody: a list of (beat, beats, midi, velocity, style). A ! is an accent, a ? a soft note."""
    out = []
    for measure in text.strip().strip('|').split('|'):
        begin = beat
        for word in measure.split():
            marks = 0.17 * word.count('!') - 0.22 * word.count('?')
            head, _, how = word.replace('!', '').replace('?', '').partition('/')
            name, _, long = head.partition(':')
            long = beats_of(long)
            if name != 'r':
                out.append((round(beat, 5), long, s.note(name) + up, min(1.0, loud + marks), how or style))
            beat += long
        if abs(beat - begin - bar) > 1e-6:
            raise ValueError(f'a bar of {beat - begin} beats: {measure}')
        beat = begin + bar
    return out


def steps(text, beat, each=0.25, loud=(0.45, 0.72, 1.0)):
    """A drum pattern: x a hit, X an accent, o a ghost, anything else silence; spaces and | are only for the eye."""
    out = []
    for k, c in enumerate(text.replace(' ', '').replace('|', '')):
        if c in 'oxX':
            out.append((round(beat + k * each, 5), loud['oxX'.index(c)]))
    return out


class Score:
    """One song. `play` collects what is played, times are worked out only when it is asked for."""

    def __init__(self, name, title, bpm, bars, swing=0.0, ring=3.0, seed=1):
        self.name, self.title, self.bpm, self.bars, self.swing, self.seed = name, title, bpm, bars, swing, seed
        self.spb = 60 / bpm
        self.length = START + (bars * 4) * self.spb + ring
        self.n = count(self.length)
        self.parts = {}
        self.sections = []
        self.chart = []
        # all of the band leans on the beat together, by less than 4 ms
        rng = np.random.default_rng(seed)
        push = np.convolve(rng.normal(size=bars * 48 + 400), np.ones(9) / 9, 'same')
        self.push = 0.0035 * np.clip(push / (2 * np.std(push)), -1, 1)
        self.push[:24] = 0

    # ---- time

    def seconds(self, beat, exact=False):
        whole = np.floor(beat + 1e-6)
        part = beat - whole
        third = abs(part * 3 - round(part * 3)) < 1e-3 and part > 0.01
        if self.swing and not third:
            part = part * (1 + self.swing) if part < 0.5 else 0.5 + self.swing / 2 + (part - 0.5) * (1 - self.swing)
        lean = 0 if exact else self.push[int(round(beat * 12)) % len(self.push)]
        return START + (whole + part) * self.spb + lean

    # ---- writing

    def section(self, name, bar, focus, energy, lead):
        """`lead` are the stems the player follows here, the most important first."""
        self.sections.append(dict(bar=bar, name=name, focus=focus, energy=energy, lead=lead))

    def add(self, part, notes):
        self.parts.setdefault(part, []).extend(notes)

    def drums(self, piece, bar, text, each=0.25, loud=(0.45, 0.72, 1.0), part='drums'):
        self.add(part, [(beat, piece, hard) for beat, hard in steps(text, bar * 4, each, loud)])

    def hit(self, piece, beat, hard=0.9, part='drums'):
        self.add(part, [(beat, piece, hard)])

    # ---- reading

    def hits(self, part='drums'):
        """The drums in seconds; of two equal hits at one time only the harder one."""
        best = {}
        for beat, piece, hard in self.parts.get(part, []):
            key = round(beat, 4), piece
            best[key] = max(best.get(key, 0), hard)
        return sorted((self.seconds(beat), piece, hard) for (beat, piece), hard in best.items())

    def notes(self, part, hold=1.0):
        """A part in seconds: (t, length, midi, velocity, style). `hold` is how much of its length a note sounds."""
        out = []
        for beat, long, midi, hard, style in self.parts.get(part, []):
            t = self.seconds(beat)
            out.append((t, (self.seconds(beat + long) - t) * hold, midi, hard, style))
        return sorted(out)

    def times(self, part, *pieces):
        return [t for t, piece, _ in self.hits(part) if piece in pieces]


# ---- events

def merged(rows):
    """One entry per moment: of rows (t, length, midi, rank, word) the first by rank, then the longest."""
    best = {}
    for row in rows:
        key = round(row[0], 3)
        if key not in best or (row[3], -row[1]) < (best[key][3], -best[key][1]):
            best[key] = row
    return [best[key] for key in sorted(best)]


def events(score, voices=('voice',), guitars=(('lead', 'solo'), ('riff', 'riff'), ('chords', 'chord')), basses=('bass',)):
    """Everything that is heard, for the monsters to move to."""
    r = lambda t: round(float(t), 3)
    hits = score.hits()
    pick = lambda kinds: sorted({r(t) for t, piece, _ in hits if piece in kinds})
    out = {'kick': pick({'kick'}), 'snare': pick(SNARES), 'crash': pick(CRASHES),
           'tom': pick({'tom1', 'tom2', 'tom3', 'tom4'}), 'hat': pick({'hat', 'half', 'loose', 'open', 'chik', 'ride', 'bell'}),
           'stick': pick({'stick', 'count'})}
    rows = [(t, long, midi, k, '') for k, part in enumerate(basses) for t, long, midi, _, style in score.notes(part) if style != 'x']
    out['bass'] = [[r(t), r(long), int(midi)] for t, long, midi, _, _ in merged(rows)]
    rows = []
    for k, (part, word) in enumerate(guitars):
        chords = {}
        for t, long, midi, _, style in score.notes(part):
            if style != 'x':
                chords.setdefault(r(t), []).append((midi, long))
        rows += [(t, max(long for _, long in c), min(m for m, _ in c), k, 'chord' if word == 'chord' or len(c) > 2 else word)
                 for t, c in chords.items()]
    out['guitar'] = [[r(t), r(long), int(midi), word] for t, long, midi, _, word in merged(rows)]
    rows = [(t, long, midi, k, style.lstrip('-')[-1]) for k, part in enumerate(voices) for t, long, midi, _, style in score.notes(part)]
    word = {'i': 'e', 'm': 'u'}
    out['voice'] = [[r(t), r(long), int(midi), word.get(v, v)] for t, long, midi, _, v in merged(rows)]
    out['beats'] = [r(score.seconds(b, True)) for b in range(score.bars * 4 + 1)]
    out['bars'] = out['beats'][::4]
    return out


# ---- mixing

def glue(groups, levels, crush=0.35, bright=2.0):
    """The drum groups on one bus: each at its level, treated, and under it a copy that is squeezed flat."""
    out = None
    for name, x in groups.items():
        if name == 'kick':
            x = eq(x, ('high', 32), ('peak', 58, 1.1, 4), ('peak', 330, 0.8, -7), ('peak', 3600, 0.9, 7), ('low', 11000))
            x = s.press(x, -14, 3, 0.012, 0.09)
        elif name == 'snare':
            x = eq(x, ('high', 95), ('peak', 195, 1.0, 3), ('peak', 480, 1.0, -4), ('peak', 4200, 0.8, 4), ('highshelf', 8000, 0.7, 2))
            x = s.press(x, -18, 3, 0.008, 0.1)
        elif name == 'toms':
            x = eq(x, ('high', 48), ('peak', 95, 0.9, 3), ('peak', 420, 0.8, -6), ('peak', 4500, 0.8, 5))
        elif name == 'hats':
            x = eq(x, ('high', 420), ('highshelf', 7000, 0.7, bright))
        elif name == 'metal':
            x = eq(x, ('high', 320), ('highshelf', 8000, 0.7, bright))
        x = x * db(levels.get(name, 0))
        out = x if out is None else out + x
    flat = s.press(eq(out, ('high', 60)), -30, 8, 0.004, 0.09)
    flat = s.bend(flat / (np.percentile(np.abs(flat), 99.9) + 1e-9), 1.2, 0, 2)
    return out + crush * flat * np.percentile(np.abs(out), 99.9)


def with_room(x, answer, wet):
    return x + wet * s.convolve(x, answer)


# fifteen stems have to fit into about eleven megabytes: Vorbis quality, how wide, and above which Hz nothing is worth the bytes
FILES = {'drums': (2.7, 0.8, 14000), 'bass': (1, 0.0, 6000), 'guitar': (3, 0.9, 10000), 'voice': (3, 0.7, 12000), 'extra': (0.5, 0.7, 9000)}


def finish(score, stems, balance, loud=-14.0, top=-2.0, breath=3.5):
    """Sets each stem's loudness against the others, then brings the whole song to its tone and loudness with one filter and one
    gain over time that all the stems share: whatever is done to the sum is done to each, so they still add up."""
    ready = {}
    for name, x in stems.items():
        _, wide, top_hz = FILES[name]
        x = s.width(eq(x, ('high', 28 if name in ('drums', 'bass') else 70), ('low', top_hz)), wide)
        ready[name] = x * db(balance[name] - s.loudness(x))
    tone = s.leaning(sum(ready.values()), s.SONG_CURVE, 0.6, 3.5)
    ready = {name: s.convolve(x, tone) for name, x in ready.items()}
    # quiet parts are quieter: the fader follows the energy of the sections
    t = np.arange(score.n) / SR
    at, level = [0.0], [breath * (score.sections[0]['energy'] - 1)]
    for part in score.sections[1:]:
        begin = score.seconds(part['bar'] * 4, True)
        at += [begin - 0.06, begin - 0.005]
        level += [level[-1], breath * (part['energy'] - 1)]
    gain = db(np.interp(t, at, level))
    whole = sum(ready.values())
    # a slow hand on the loudest moments, then a ceiling
    e = s.to_db(s.follow(eq(whole * gain[:, None], ('high', 90)), 0.02, 0.25))
    gain = gain * db(-0.25 * np.clip(e - np.percentile(e, 95) + 3, 0, 12))
    gain = gain * db(loud - s.loudness(whole * gain[:, None]))
    for _ in range(3):
        kept = gain * s.ceiling(whole * gain[:, None], db(top))
        gain = gain * db(loud - s.loudness(whole * kept[:, None]))
    kept = gain * s.ceiling(whole * gain[:, None], db(top))
    end = np.ones(len(whole))
    m = count(1.2)
    end[-m:] = s.ease(np.linspace(1, 0, m)) ** 1.5
    ears = count(0.004)
    end[:ears] *= s.ease(np.linspace(0, 1, ears))
    return {name: x * (kept * end)[:, None] for name, x in ready.items()}


def _stem(job):
    module, name = job
    return name, __import__(module).render(name)


def build(module):
    """Renders and writes one song; gives lines to print."""
    it = __import__(module)
    score = it.SCORE
    with ProcessPoolExecutor(5) as pool:
        stems = dict(pool.map(_stem, [(module, name) for name in STEMS if name in it.BALANCE]))
    stems = finish(score, {name: x[:score.n] for name, x in stems.items()}, it.BALANCE)
    folder = os.path.join(ASSETS, 'sounds')
    for name, x in stems.items():
        s.encode(x, os.path.join(folder, f'{score.name}_{name}.ogg'), FILES[name][0])
    whole = sum(stems.values())
    a = score.seconds(it.PREVIEW * 4, True) - 0.15
    b = a + 13.5
    s.encode(s.fade(whole[count(a):count(b)], 0.12, 1.6), os.path.join(folder, f'{score.name}_preview.ogg'), 3)
    write_song(score, it)
    os.makedirs(os.path.join(s.WORK, 'mix'), exist_ok=True)
    s.encode(whole, os.path.join(s.WORK, 'mix', f'{score.name}.ogg'), 6)
    np.savez(os.path.join(s.WORK, 'mix', f'{score.name}.npz'), **{k: v.astype('f4') for k, v in stems.items()})
    return [f'{score.name}: {score.length:.1f} s, {s.loudness(whole):.1f} LUFS, true peak {s.to_db(s.true_peak(whole)):.2f} dBTP; '
            + ', '.join(f'{k} {s.loudness(v):.1f}' for k, v in stems.items())]


def write_song(score, it):
    import charts
    r = lambda t: round(float(t), 3)
    heard = events(score, **getattr(it, 'EVENTS', {}))
    data = {
        'id': score.name, 'title': score.title, 'bpm': score.bpm, 'beatsPerBar': 4, 'swing': score.swing,
        'offset': START, 'length': r(score.n / SR),
        'sections': [{'t': r(score.seconds(x['bar'] * 4, True)), 'name': x['name'], 'focus': x['focus'], 'energy': x['energy']}
                     for x in score.sections],
        'events': heard,
        'charts': charts.make(score, heard),
    }
    path = os.path.join(ASSETS, 'songs', f'{score.name}.json')
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8', newline='\n') as file:
        file.write(pretty(data) + '\n')


def pretty(data, depth=0):
    """JSON with lists of numbers kept on few lines."""
    pad = '  ' * (depth + 1)
    if isinstance(data, dict):
        inside = ',\n'.join(f'{pad}{json.dumps(k)}: {pretty(v, depth + 1)}' for k, v in data.items())
        flat = json.dumps(data, ensure_ascii=False)
        return flat if len(flat) < 100 else '{\n' + inside + '\n' + '  ' * depth + '}'
    if isinstance(data, list) and data:
        words = [pretty(v, depth + 1) if isinstance(v, dict) else json.dumps(v, ensure_ascii=False, separators=(',', ':')) for v in data]
        lines, now = [], ''
        for word in words:
            if now and len(now) + len(word) > 116 - len(pad):
                lines.append(now)
                now = ''
            now += (', ' if now else '') + word
        lines.append(now)
        return '[\n' + ',\n'.join(pad + x for x in lines) + '\n' + '  ' * depth + ']'
    return json.dumps(data, ensure_ascii=False)
