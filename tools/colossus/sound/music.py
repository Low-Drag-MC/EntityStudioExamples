"""The music: four loops of exactly the same length over the same chords, which the game may start together and fade, and one piece
that ends. See score.py for the notes, players.py for who plays them.

Every loop is a ring: tails that run past the end are laid over its beginning, and rooms, filters and compressors go round it, so it
has no join.
"""
import re

import numpy as np

import players as p
import score as w
import sound as s
from score import BEAT, N, REST
from sound import SR, count, db

STRINGS, BRASS = 'vsco/Strings/', 'vsco/Brass/'
GIANT = 'vsco/VSCO 1 Percussion/drums/other/ethnic/giant/'
BASS = 'vsco/VSCO 1 Percussion/drums/bass/'
METAL = 'vsco/VSCO 1 Percussion/varMetal/'
HALL = dict(seed=66, t60=2.3, size=2.2, bright=4600, early=0.6, before=0.022)
FAR = dict(seed=67, t60=3.4, size=3.0, bright=3600, early=0.45, before=0.035)


class Desk:
    """The mixing desk: a dry sum and what is sent into the room."""

    def __init__(self, n, hall):
        self.n, self.hall = n, hall
        self.dry, self.room = np.zeros((n, 2)), np.zeros((n, 2))

    def put(self, x, loud, where=0.0, wet=0.3, *steps, arc=None):
        """Adds a part at a loudness (LUFS), so that the numbers of the mix mean something. `arc` is its level over the bars, as
        (bar, level) points."""
        if steps:
            x = s.ring_eq(x, *steps)
        x = x * db(loud - s.loudness(x))
        if arc:
            x = x * np.interp(np.arange(self.n) / (4 * BEAT) + 1, [a for a, _ in arc], [b for _, b in arc])[:, None]
        if where:
            # what is moved to one side is folded over, not lost
            m = x.mean(1, keepdims=True)
            a = abs(where)
            x = ((1 - a) * x + a * m) * np.array([1 - max(where, 0), 1 + min(where, 0)]) * (1 + 0.35 * a)
        self.dry += x
        self.room += x * wet

    def finish(self, loud, *tone, press=(-20, 2.0), top=-3.0):
        """The room, a hand on the loud moments, the loudness."""
        x = self.dry + s.ring_convolve(s.ring_eq(self.room, ('high', 160)), s.room(**self.hall))
        x = s.ring_eq(x, ('high', 30), *tone)
        # the strings and the room were recorded very wide: a little nearer together, so that one ear alone hears all of it too
        middle = x.mean(1, keepdims=True)
        x = middle + 0.8 * (x - middle)
        x = x * db(-20 - s.loudness(x))
        x = p.ring(lambda y: s.press(y, press[0], press[1], 0.015, 0.22), x)
        for _ in range(3):
            x = x * db(loud - s.loudness(x))
            x = p.ring(lambda y: y * s.ceiling(y, db(top))[:, None], x)
        return x


def timed(notes, clock=w.seconds):
    """From beats to seconds."""
    return sorted((clock(beat), clock(beat + long) - clock(beat), midi, loud, style) for beat, long, midi, loud, style in notes)


def hits(patterns, bars=range(1, w.BARS + 1), skip=()):
    out = []
    for k, bar in enumerate(bars):
        if bar not in skip:
            out += [(w.seconds(beat), loud) for beat, loud in w.steps(patterns[k % len(patterns)], bar)]
    return out


def chord_notes(rows, low, high, parts, loud=0.6, bars=None):
    """The chords as held notes. A voice that keeps its note is not bowed again."""
    out, held = [], {}
    for beat, beats, tones in w.voices(rows, low, high, parts):
        if bars and int(beat // 4) + 1 not in bars:
            continue
        for v, midi in enumerate(tones):
            last = held.get(v)
            if last and out[last][2] == midi and abs(out[last][0] + out[last][1] - beat) < 1e-6 and out[last][1] < 7:
                b, long, m, a, st = out[last]
                out[last] = (b, long + beats, m, a, st)
            else:
                held[v] = len(out)
                out.append((beat, beats, midi, loud, 'n'))
    return out


def roots(rows, low, loud=0.6, bars=None):
    return [(beat, beats, w.bass_at(pc, low), loud, 'n') for beat, beats, pc, _ in rows if not bars or int(beat // 4) + 1 in bars]


def pattern(rows, bars, texts, low, each, loud=(0.55, 0.85), upper=(55, 70)):
    """Repeated bass figures from letters (see WALK and DRIVE in score.py), over the chord that sounds at that moment."""
    out = []
    for bar in bars:
        text = texts[(bar - 1) % len(texts)]
        for k, c in enumerate(text):
            if c == '.':
                continue
            beat = (bar - 1) * 4 + k * each
            _, _, pc, tones = next(r for r in reversed(rows) if r[0] <= beat + 1e-6)
            root = w.bass_at(pc, low)
            fifth = next((t for t in tones if (t - pc) % 12 in (7, 8, 9, 5)), tones[-1])
            midi = {'R': root, 'o': root + 12, '5': w.bass_at(fifth, root), 'u': root + 1, 'v': root - 1}[c]
            strong = k == 0 or k == len(text) // 2
            accent = c == 'R' and (k == 0 or text[k - 1] != 'R')
            out.append((beat, each, midi, loud[1] if strong else (loud[0] + loud[1]) / 2 if accent else loud[0], 'n'))
    return out


# ---- who plays

def strings(kind):
    """Violins, violas, cellos and basses; kinds are sus, trem, spic."""
    folders = {'sus': ('Violin Section/susVib', 'Viola Section/susvib', 'Cello Section/susvib', 'Solo Contrabass/SusVib'),
               'trem': ('Violin Section/Trem', 'Viola Section/trem', 'Cello Section/trem', None),
               'spic': ('Violin Section/Spic', 'Viola Section/spic', 'Cello Section/spic', 'Solo Contrabass/Spic')}[kind]
    make = p.Section if kind != 'spic' else p.Sampler
    return [make(f'{STRINGS}{f}/*.wav') if f else None for f in folders]


def spic(sampler_path, notes, n, seed, **more):
    """Bounced bows: soft notes from the soft recordings, hard ones from the hard ones."""
    soft = p.Sampler(sampler_path, lambda name: re.search('_v1', name))
    hard = p.Sampler(sampler_path, lambda name: re.search('_v[234]', name))
    return p.play(soft, [q for q in notes if q[3] < 0.62], n, seed, **more) * 1.1 + p.play(hard, [q for q in notes if q[3] >= 0.62], n, seed + 1, **more)


def drums():
    """The big drum of the hill, a middle one, and sticks on the rim and the skin."""
    m, k, h = GIANT + 'mallet/EthnicLargeMallet_hit_', GIANT + 'sticks/EthnicLargeSticks_hit_', GIANT + 'hand/EthnicLargeHand_hit_'
    return {
        'big': p.Drum([(0.45, m + 'pp_*.wav|' + m + 'mf_*.wav'), (0.75, m + 'mf_*.wav|' + m + 'f_*.wav'), (1.0, m + 'f*.wav')], 0.62, 2.6),
        'floor': p.Drum([(0.45, BASS + 'bdrum_pp_*.wav'), (0.75, BASS + 'bdrum_mp_*.wav'), (1.0, BASS + 'bdrum_f*.wav')], 0.86, 3.0),
        'mid': p.Drum([(0.5, h + 'mp_*.wav'), (0.75, h + 'f_*.wav'), (1.0, m + 'f*.wav')], 0.92, 1.4, 0.25),
        'sticks': p.Drum([(0.5, k + 'p*.wav|' + k + 'mp_*.wav'), (0.75, k + 'mf_*.wav'), (1.0, k + 'f*.wav')], 1.0, 0.9, -0.3),
    }


def once(n, path, at, gain, ratio=1.0, longest=None, pan=0.0, ends_at=False):
    """One sound laid into the ring, beginning at a beat, or ending there."""
    x = s.read(path, 2)
    x = x / (np.abs(x).max() + 1e-9)
    x = x if ends_at else x[s.onset(x, 0.04):]
    if ratio != 1:
        x = s.respeed(x, ratio, int(len(x) / ratio) - 8)
    if longest:
        x = s.fade(x[:count(longest)], 0, 0.4 * longest)
    where = at * BEAT - (loudest(x) if ends_at else 0)
    return s.ring_lay(np.zeros((n, 2)), x * np.array([1 - max(pan, 0), 1 + min(pan, 0)]), where % n, gain)


def loudest(x):
    return int(np.argmax(s.follow(x.mean(1), 0.05, 0.1)))


def bowl(n, at, gain, hz=146.83):
    """A bronze bowl, struck softly: the mirrors, before anything has happened to them."""
    x = s.read('fsd/240934.wav', 1)
    x = s.fade(x[s.onset(x, 0.05):], 0.012)
    y = s.level(s.respeed(x, hz / 107.8, int(len(x) / (hz / 107.8)) - 8))
    return s.ring_lay(np.zeros((n, 2)), s.pan(s.fade(y, 0, 1.5), -0.15), int(at * BEAT), gain)


# ---- the loops

def music_still():
    """Before it wakes, and between two dangers: a zither, a flute, and much air."""
    rows, d = w.chords(w.LOOP), Desk(N, FAR)
    z = p.zither()
    d.put(p.pluck(z, timed(w.line(w.STILL_ZITHER, loud=0.62)), N, 1, ring_on=2.2, damp=2.4), -26, -0.12, 0.55, ('high', 120))
    d.put(p.pluck(z, timed(w.line(w.STILL_LOW, loud=0.55)), N, 2, ring_on=1.5, bright=-2), -29, 0.10, 0.45, ('peak', 110, 0.8, 3), ('low', 3500))
    d.put(p.breathe(p.Pipe(), timed(w.line(w.STILL_FLUTE, loud=0.62)), N, 3, air=0.42), -28, 0.22, 0.85, ('high', 200), ('highshelf', 4000, 0.7, -2))
    d.put(bowl(N, 0, 1.0) + bowl(N, 32, 0.7) + bowl(N, 64, 0.85, 174.61), -34, 0.0, 0.5)
    # far strings that come and go like mist
    _, viola, cello, _ = strings('sus')
    mist = p.sing(viola, timed(chord_notes(rows, 57, 74, 2, 0.35)), N, 4, 0.7, 0.9, swell=0.4)
    mist += p.sing(cello, timed(roots(rows, 45, 0.35)), N, 5, 0.7, 0.9, swell=0.4)
    d.put(mist, -36, 0.1, 0.8, ('low', 1500), arc=((1, 0.15), (4, 0.2), (6.5, 1), (9, 0.2), (12, 0.2), (15, 1), (17, 0.3), (20, 0.3), (23, 1), (25, 0.15)))
    return d.finish(-27.0, press=(-18, 1.6))


def music_awake():
    """It walks: its pulse, and strings that do not like it."""
    rows, d = w.chords(w.LOOP), Desk(N, HALL)
    k = drums()
    pulse = [(w.seconds(b + bar * 4), v) for bar in range(24) for b, v in ((0, 0.80), (2, 0.58))]
    d.put(p.drum(k['big'], pulse, N, 11), -26.5, 0.0, 0.30, ('low', 4200))
    d.put(p.drum(k['floor'], pulse, N, 12), -28.0, 0.0, 0.2, ('low', 900))
    after = [(w.seconds(bar * 4 + b), v) for bar in range(24) for b, v in (((1.5, 0.30), (3.5, 0.42)) if bar % 2 else ((3.5, 0.34),))]
    d.put(p.drum(k['mid'], after, N, 13), -37, 0.15, 0.5)
    # basses and cellos creep around the root
    walk = timed(pattern(rows, range(1, 25), w.WALK, 26, 0.5, (0.45, 0.72)))
    d.put(spic(STRINGS + 'Solo Contrabass/Spic/*.wav', walk, N, 14, early=0.02, release=0.3), -28.5, 0.15, 0.25, ('high', 34))
    up = [(t, x, m + 12, v * 0.92, st) for t, x, m, v, st in walk]
    d.put(spic(STRINGS + 'Cello Section/spic/*.wav', up, N, 16, early=0.02, release=0.3), -30, 0.3, 0.3)
    violin, viola, cello, bass = strings('sus')
    d.put(p.sing(bass, timed(roots(rows, 26, 0.45)), N, 18, 0.3, 0.5), -31.5, 0.2, 0.3, ('low', 1200))
    # unease: trembling strings that swell every four bars
    tv, ta, tc, _ = strings('trem')
    waves = tuple((bar + off, level) for bar in range(1, 25, 4) for off, level in ((0, 0.25), (2.6, 1.0), (3.7, 0.35))) + ((25, 0.25),)
    trem = p.sing(tc, timed(chord_notes(rows, 45, 60, 2, 0.5)), N, 19, 0.25, 0.4)
    d.put(trem, -30, 0.3, 0.35, ('low', 3500), arc=waves)
    high = [(b, l, m[-1], 0.4, 'n') for b, l, m in w.voices(rows, 66, 77, 2)]
    d.put(p.sing(tv, timed(high), N, 20, 0.5, 0.6), -36, -0.35, 0.6, ('low', 5000), arc=((1, 0.1), (5, 0.4), (8.5, 1), (9.2, 0.1), (13, 0.5), (16.5, 1), (17.2, 0.1),
                                                                                   (21, 0.6), (24.5, 1), (25, 0.1)))
    # horns far away, and the pipe that slides down
    horn = p.Section(BRASS + 'F Horn/sus/*.wav', '_v1', '_v[23]')
    swell = [((bar - 1) * 4 + 0.0, 3.6, s.note(name), 0.50, 'n') for bar, names in w.SWELL.items() for name in names.split()]
    d.put(p.sing(horn, timed(swell), N, 21, 0.9, 0.9, swell=0.7), -30, -0.25, 0.7, ('low', 2600))
    d.put(p.breathe(p.Pipe(), timed(w.line(w.CALL, up=-12, loud=0.55)), N, 22, deep=True, flute=0.35, wood=1.0, air=0.5), -33, 0.2, 0.9)
    return d.finish(-23.0)


def tune(d, violin_loud, viola_loud, horn_loud, seed, bars_violin=(9, 24), octave_bars=()):
    """The theme on violins, violas an octave below, and horns."""
    theme = w.line(w.THEME, loud=0.78)
    violin, viola, cello, bass = strings('sus')
    pick = lambda rows, a, b: [q for q in rows if a <= q[0] // 4 + 1 <= b]
    d.put(p.sing(violin, timed(pick(theme, *bars_violin)), N, seed, 0.11, 0.26, 0.07, 0.3), violin_loud, -0.25, 0.42, ('highshelf', 5000, 0.7, 1.5))
    low = [(b, l, m - 12, v, st) for b, l, m, v, st in theme]
    d.put(p.sing(viola, timed(low), N, seed + 1, 0.12, 0.28, 0.07, 0.3), viola_loud, 0.15, 0.4)
    horn = p.Section(BRASS + 'F Horn/sus/*.wav', '_v1', '_v[234]')
    d.put(p.sing(horn, timed(low), N, seed + 2, 0.07, 0.22, 0.04, 0.35, sway=0.05), horn_loud, -0.18, 0.5, ('peak', 500, 0.8, -1.5), ('highshelf', 2500, 0.7, 2))
    if octave_bars:
        high = [(b, l, m + 12, v, st) for b, l, m, v, st in pick(theme, *octave_bars) if m + 12 <= 89]
        d.put(p.sing(violin, timed(high), N, seed + 3, 0.12, 0.26, 0.07, 0.3), violin_loud - 5, -0.3, 0.5)
    return violin, viola, cello, bass


def engine(d, rows, loud, seed, big, sticks, k):
    """What drives it on: low strings in sixteenths, three and three and two, and drums."""
    drive = pattern(rows, range(1, 17), (w.DRIVE,), 38, 0.25, (0.46, 0.92)) + pattern(rows, range(17, 25), (w.DRIVE_B,), 38, 0.25, (0.48, 0.92))
    d.put(spic(STRINGS + 'Cello Section/spic/*.wav', timed(drive), N, seed, early=0.022, release=0.16), loud, 0.30, 0.22, ('high', 60), ('peak', 2500, 0.8, 2))
    deep = [(b, l, m - 12, v, st) for b, l, m, v, st in drive if (b * 4) % 2 == 0]
    d.put(spic(STRINGS + 'Solo Contrabass/Spic/*.wav', timed(deep), N, seed + 2, early=0.022, release=0.2), loud - 1.5, 0.12, 0.15, ('high', 34))
    chop = []
    for (beat, beats, tones) in w.voices(rows, 57, 74, 3):
        for q in range(int(beats * 4)):
            if '..x..x..x..x..xx'[(int(beat * 4) + q) % 16] == 'x':
                chop += [(beat + q / 4, 0.25, m, 0.5, 'n') for m in tones]
    d.put(spic(STRINGS + 'Viola Section/spic/*.wav', timed(chop), N, seed + 4, early=0.022, release=0.16), loud - 5, 0.1, 0.3)
    d.put(p.drum(k['big'], hits(big), N, seed + 6), loud + 1.5, 0.0, 0.28, ('peak', 90, 0.9, 2), ('peak', 350, 0.8, -3))
    d.put(p.drum(k['floor'], [q for q in hits(big) if q[1] > 0.6], N, seed + 7), loud - 1.0, 0.0, 0.15, ('low', 700))
    d.put(p.drum(k['sticks'], hits(sticks), N, seed + 8), loud - 6.5, -0.2, 0.35, ('high', 150))


def music_climb():
    """The theme: brave and sad at once. A horn alone with the low strings, then the violins, then the wide view."""
    rows, d = w.chords(w.LOOP), Desk(N, HALL)
    k = drums()
    violin, viola, cello, bass = tune(d, -21.5, -25.5, -23.0, 31)
    engine(d, rows, -25.0, 41, w.BIG_CLIMB, w.STICKS_CLIMB, k)
    against = w.line(w.AGAINST, loud=0.6)
    d.put(p.sing(cello, timed(against), N, 51, 0.13, 0.3), -26.5, 0.3, 0.4, arc=((1, 0.6), (8, 0.7), (9.2, 1), (25, 1)))
    d.put(p.sing(bass, timed(roots(rows, 26, 0.62)), N, 52, 0.12, 0.35), -27, 0.15, 0.25, ('low', 1800))
    pad = p.sing(viola, timed(chord_notes(rows, 55, 72, 3, 0.45)), N, 53, 0.3, 0.5)
    d.put(pad, -30, 0.0, 0.55, arc=((1, 0.5), (8, 0.8), (9, 0.9), (16, 0.7), (17, 1), (25, 0.8)))
    bone = p.Section(BRASS + 'Tenor Trombone/sus/*.wav', '_v1', '_v[23]')
    d.put(p.sing(bone, timed(chord_notes(rows, 46, 60, 2, 0.5, range(9, 25))), N, 54, 0.12, 0.35, swell=0.45), -29.5, 0.25, 0.5)
    cym = METAL + 'Cymbals/susp/susp_hit_softmall_'
    for at, gain in ((32, 0.7), (64, 1.0), (96, 0.55)):
        d.put(once(N, cym + 'roll2_cresc.wav', at, gain, ends_at=True), -33 + 20 * np.log10(gain), 0.3, 0.4, ('high', 300))
    # the zither, as from the valley below
    z = p.zither()
    flash = p.drawn(z, N, w.seconds(32), (50, 53, 57, 62, 65, 69, 74, 77, 81), 0.8, 55)
    flash += p.drawn(z, N, w.seconds(64), (53, 57, 60, 65, 69, 72, 77, 81, 84), 0.8, 56)
    flash += p.drawn(z, N, w.seconds(94), (57, 61, 64, 69, 73, 76, 81), 0.7, 57)
    d.put(flash, -28, -0.3, 0.5)
    return d.finish(-19.0, ('peak', 300, 0.7, -1.5), ('highshelf', 5500, 0.7, 2), press=(-20, 2.4), top=-2.5)


def music_last():
    """The last mirror: the same with everybody."""
    rows, d = w.chords(w.LOOP), Desk(N, HALL)
    k = drums()
    violin, viola, cello, bass = tune(d, -20.0, -23.5, -20.5, 61, (1, 24), (1, 8))
    engine(d, rows, -23.0, 71, w.BIG_LAST, w.STICKS_LAST, k)
    against = w.line(w.AGAINST, loud=0.75)
    d.put(p.sing(cello, timed(against), N, 81, 0.12, 0.3), -23.5, 0.3, 0.4)
    # the brass stands on every chord
    bone = p.Section(BRASS + 'Tenor Trombone/sus/*.wav', '_v1', '_v[23]')
    tuba = p.Section(BRASS + 'Tuba/sus/*.wav', '_v1', '_v[23]')
    d.put(p.sing(bone, timed(chord_notes(rows, 46, 62, 3, 0.72)), N, 82, 0.06, 0.3, 0.03, swell=0.5), -24.5, 0.28, 0.45)
    d.put(p.sing(tuba, timed(roots(rows, 33, 0.7)), N, 83, 0.06, 0.3, 0.03, swell=0.4), -26, 0.1, 0.35)
    d.put(p.sing(bass, timed(roots(rows, 26, 0.75)), N, 84, 0.10, 0.35), -26, 0.15, 0.2, ('low', 1800))
    high = p.Section(BRASS + 'Trumpet/sus/*.wav', '_v1', '_v3')
    wide = [q for q in w.line(w.THEME, loud=0.68) if q[0] >= 64]
    d.put(p.sing(high, timed(wide), N, 85, 0.06, 0.2, 0.03, 0.4, sway=0.06), -27.5, -0.1, 0.55, ('highshelf', 4000, 0.7, -2))
    # trembling above it, and the zither right through
    tv, ta, _, _ = strings('trem')
    shimmer = p.sing(tv, timed(chord_notes(rows, 69, 82, 2, 0.6)), N, 86, 0.2, 0.4) + p.sing(ta, timed(chord_notes(rows, 60, 72, 2, 0.6)), N, 87, 0.2, 0.4)
    d.put(shimmer, -27.5, -0.1, 0.5, arc=((1, 0.7), (8.8, 1), (9, 0.7), (16.8, 1), (17, 0.8), (24.8, 1.1), (25, 0.7)))
    z = p.zither()
    theme = [(b, l, m, v, 't' if l >= 1.5 else 'n') for b, l, m, v, _ in w.line(w.THEME, loud=0.8)]
    flash = p.pluck(z, timed(theme), N, 88, 0.006, damp=0.5, bright=2, ring_on=0.6)
    for bar, tones in ((9, (50, 53, 57, 62, 65, 69, 74, 77, 81)), (17, (53, 57, 60, 65, 69, 72, 77, 81, 84)), (25, (57, 61, 64, 69, 73, 76, 81))):
        flash += 1.4 * p.drawn(z, N, w.seconds((bar - 1) * 4), tones, 0.8, 89 + bar)
    d.put(flash, -26.5, -0.25, 0.4, ('high', 150))
    cym, gong = METAL + 'Cymbals/susp/susp_hit_softmall_', METAL + 'Gong/gong_hit_'
    metal = np.zeros((N, 2))
    for at in (0, 32, 64):
        metal += once(N, gong + 'ff.wav', at, 1.0, 0.8, 9) + once(N, cym + 'ff.wav', at, 0.6, 1.0, 5, 0.3) + once(N, cym + 'roll2_cresc.wav', at, 0.6, ends_at=True)
    metal += once(N, cym + 'f.wav', 48, 0.5, 1.0, 4, 0.3)
    d.put(metal, -26, 0.0, 0.3, ('high', 45))
    return d.finish(-17.0, ('peak', 300, 0.7, -2), ('highshelf', 5500, 0.7, 2.5), press=(-19, 2.6), top=-2.0)


# ---- afterwards

def slowing(beat):
    """The last piece takes its time at the end: the last six beats grow longer."""
    late = np.maximum(0, np.asarray(beat, float) - 57)
    return w.seconds(beat + 0.022 * np.minimum(late, 9) ** 2)


def music_rest():
    """It lies down and is a hill: the zither remembers the theme, the flute goes on with it, and the strings bring it home."""
    rows, d = w.chords(w.HOME), Desk(REST + count(3.0), FAR)
    n = d.n
    T = lambda notes: timed(notes, slowing)
    z = p.zither()
    d.put(p.pluck(z, T(w.line(w.REST_ZITHER, loud=0.70)), n, 101, ring_on=2.0, damp=2.2), -25, -0.15, 0.5, ('high', 120))
    low = [(b, l, m, 0.5, 'n') for b, l, m, _, _ in roots(rows, 38)]
    d.put(p.pluck(z, T(low), n, 102, ring_on=1.5, bright=-2), -29, 0.1, 0.4, ('low', 3000))
    d.put(p.breathe(p.Pipe(), T(w.line(w.REST_FLUTE, loud=0.70)), n, 103, air=0.34), -25, 0.2, 0.75, ('high', 200))
    violin, viola, cello, bass = strings('sus')
    song = w.line(w.REST_STRINGS, loud=0.62)
    d.put(p.sing(violin, T(song), n, 104, 0.18, 0.4, 0.08, 0.35), -23.5, -0.25, 0.55, ('highshelf', 5000, 0.7, -1))
    d.put(p.sing(viola, T([(b, l, m - 12, v, st) for b, l, m, v, st in song]), n, 105, 0.18, 0.4, 0.08, 0.35), -26, 0.15, 0.55)
    pad = p.sing(viola, T(chord_notes(rows, 54, 69, 3, 0.42)), n, 106, 0.6, 0.9) + p.sing(cello, T(roots(rows, 43, 0.45)), n, 107, 0.6, 0.9)
    d.put(pad, -26.5, 0.15, 0.6, ('low', 4200), arc=((1, 0.0), (3, 0.12), (5, 0.45), (8, 0.6), (9, 0.9), (14, 1.0), (16, 0.75), (17, 0.6)))
    d.put(p.sing(bass, T(roots(rows, 26, 0.45, range(9, 17))), n, 108, 0.4, 0.9), -30, 0.1, 0.3, ('low', 1200))
    horn = p.Section(BRASS + 'F Horn/sus/*.wav', '_v1', '_v[23]')
    d.put(p.sing(horn, T(chord_notes(rows, 50, 64, 2, 0.4, range(9, 17))), n, 109, 0.5, 0.8, swell=0.4), -30, -0.2, 0.7, ('low', 2200))
    # bowls at the two gates of the piece, and hand chimes at the very end
    d.put(bowl(n, 0, 0.8) + bowl(n, 32, 0.8), -33, 0, 0.5)
    chimes = p.Sampler('vcsl/Idiophones/Struck Idiophones/Hand Chimes/*.wav')
    last = [(32, 4, 74, 0.5, 'n'), (33, 3, 78, 0.45, 'n'), (34, 3, 81, 0.45, 'n'), (60.5, 4, 81, 0.5, 'n'), (61.5, 4, 78, 0.45, 'n'), (62.5, 4, 86, 0.45, 'n')]
    d.put(p.play(chimes, T(last), n, 110, release=2.0), -32, -0.2, 0.8)
    x = d.finish(-22.0, press=(-20, 1.8))
    # it is no ring: the last chord rings out, and nothing of it is laid over the beginning
    return s.fade(x[:count(60.0)], 0.001, 3.6)
