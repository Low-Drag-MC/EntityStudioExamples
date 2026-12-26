"""The music: `music_war_loop` and `music_peace_loop`, two arrangements of the same 56 bars, exactly as long as each other, which the game
starts together and fades; and `music_menu_loop`, a music box alone. See score.py for the notes, players.py for who plays them.

Every loop is a ring: tails that run past the end are laid over its beginning, and rooms, filters and compressors go round it, so it
has no join.
"""
from functools import partial

import numpy as np

import players as p
import score as w
import sound as s
import things as h
from score import BEAT, N
from sound import SR, count, db

STRINGS, WINDS, BRASS = 'vsco/Strings/', 'vsco/Woodwinds/', 'vsco/Brass/'
METAL = 'vsco/VSCO 1 Percussion/varMetal/'
BASS = 'vsco/VSCO 1 Percussion/drums/bass/'
ROOM = dict(seed=71, t60=0.95, size=0.9, bright=5200, early=0.7, before=0.009)
QUIET_ROOM = dict(seed=72, t60=1.5, size=1.2, bright=4600, early=0.5, before=0.014)


class Desk:
    """The mixing desk: a dry sum and what is sent into the room."""

    def __init__(self, n, room):
        self.n, self.room = n, room
        self.dry, self.wet = np.zeros((n, 2)), np.zeros((n, 2))

    def put(self, x, loud, where=0.0, wet=0.25, *steps, arc=None):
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
        self.wet += x * wet

    def finish(self, loud, *tone, press=(-20, 2.0), top=-3.0, width=0.8):
        """The room, a hand on the loud moments, the loudness."""
        x = self.dry + s.ring_convolve(s.ring_eq(self.wet, ('high', 180)), s.room(**self.room))
        x = s.ring_eq(x, ('high', 34), *tone)
        x = s.width(x, width)
        x = x * db(-20 - s.loudness(x))
        x = p.ring(lambda y: s.press(y, press[0], press[1], 0.012, 0.18), x)
        for _ in range(3):
            x = x * db(loud - s.loudness(x))
            x = p.ring(lambda y: y * s.ceiling(y, db(top))[:, None], x)
        return x


def timed(notes, clock=w.seconds, most=None):
    """From beats to seconds; `most` makes every note short."""
    out = []
    for beat, long, midi, loud, style in notes:
        seconds = clock(beat + long) - clock(beat)
        out.append((clock(beat), min(seconds, most or seconds), midi, loud, style))
    return sorted(out)


def top(notes):
    """The highest note of every chord."""
    best = {}
    for q in notes:
        if q[0] not in best or q[2] > best[q[0]][2]:
            best[q[0]] = q
    return sorted(best.values())


def moved(notes, semitones, loud=1.0):
    return [(b, l, m + semitones, v * loud, st) for b, l, m, v, st in notes]


# ---- the toy band

class Band:
    """Everybody who plays in the war, once read. Soft and hard recordings are used by how loud the note is."""

    def __init__(self):
        pair = lambda path, soft='_v1', hard='_v[234]': (p.Sampler(path, lambda name: p.re.search(soft, name)), p.Sampler(path, lambda name: p.re.search(hard, name)))
        self.trumpet = pair(BRASS + 'Trumpet/stac/*.wav')
        self.mute = p.Section(BRASS + 'Trumpet/straightM-sus/*.wav')
        self.horn, self.bone = pair(BRASS + 'F Horn/stac/*.wav'), pair(BRASS + 'Tenor Trombone/stac/*.wav')
        self.long_horn = p.Section(BRASS + 'F Horn/sus/*.wav')
        self.violin, self.viola = pair(STRINGS + 'Violin Section/Spic/*.wav'), pair(STRINGS + 'Viola Section/spic/*.wav')
        self.flute, self.clarinet, self.oboe = pair(WINDS + 'Flute/stac/*.wav'), pair(WINDS + 'Clarinet/stac/*.wav'), pair(WINDS + 'Oboe/Stacc/*.wav')
        self.piccolo = p.Sampler(WINDS + 'Piccolo/Stac/*.wav')
        self.bassoon = pair(WINDS + 'Bassoon/stac/*.wav')
        self.long_bassoon = p.Section(WINDS + 'Bassoon/vib/*.wav')
        self.xylophone = p.Sampler('vcsl/Idiophones/Struck Idiophones/Xylophone/Hard Mallets/*.wav', bars=True)
        self.bells = p.Sampler('vcsl/Idiophones/Struck Idiophones/Glockenspiel/*.wav', bars=True)
        self.cello_pizz, self.bass_pizz = pair(STRINGS + 'Cello Section/pizzT/*.wav'), pair(STRINGS + 'Solo Contrabass/Pizz/*.wav')
        self.viola_pizz = pair(STRINGS + 'Viola Section/pizz/*.wav')


def both(pair, notes, n, seed, **more):
    """Soft notes from the soft recordings, hard ones from the hard ones."""
    out = np.zeros((n, 2))
    for k, (sampler, some) in enumerate(((pair[0], [q for q in notes if q[3] < 0.62]), (pair[1], [q for q in notes if q[3] >= 0.62]))):
        if some:
            out += p.play(sampler, some, n, seed + k, **more) * (1.1 if k == 0 else 1.0)
    return out


def tin_horns(band, notes, n, seed, dies=0.55):
    """Toy trumpets: real ones made smaller by a fourth, half of them muted, in a little horn of tin that lets neither lows nor highs
    through; what is left of the highs is held down, for a real trumpet's are sharp."""
    # the highest of each chord leads
    lead = {t: max(m for u, _, m, *_ in notes if u == t) for t, *_ in notes}
    notes = [(t, l, m, min(1, v * 1.12) if m == lead[t] else v * 0.80, st) for t, l, m, v, st in notes]
    x = both(band.trumpet, [(t, min(l, 0.34), m, v, st) for t, l, m, v, st in notes], n, seed, early=0.012, release=0.10, small=5, dies=dies)
    y = p.sing(band.mute, [(t, max(0.07, l * 0.82), m, v, st) for t, l, m, v, st in notes], n, seed + 2, 0.012, 0.06, 0.015, 0.1, 0.008, small=4)
    x = x * db(-22 - s.loudness(x)) + y * db(-25 - s.loudness(y))
    return s.ring_eq(x, ('high', 300), ('peak', 720, 0.7, 5), ('peak', 1350, 1.4, 2), ('highshelf', 2200, 0.7, -9), ('low', 5200, 0.6))


def piccolo(band, notes, n, seed):
    """The highest notes on a piccolo, what is too low for it on a flute."""
    high = [q for q in notes if q[2] >= 82]
    low = [q for q in notes if q[2] < 82]
    out = p.play(band.piccolo, high, n, seed, early=0.010, release=0.05) if high else np.zeros((n, 2))
    if low:
        out += both(band.flute, low, n, seed + 1, early=0.012, release=0.06)
    return s.ring_eq(out, ('highshelf', 5500, 0.7, -5))


def snare(strokes, n, seed, speed=1.32):
    """The toy drum of things.py, with a hand that is never twice the same."""
    rng = np.random.default_rng(seed)
    out = np.zeros((n, 2))
    for k, (t, v) in enumerate(sorted(strokes)):
        x = h.toy_snare(min(1, v * rng.uniform(0.9, 1.08)), 0.17, speed * rng.uniform(0.98, 1.02), k) * (0.35 + 0.65 * v)
        s.ring_lay(out, s.pan(x, 0.12), count(t + rng.normal(0, 0.003)))
    return out


def strokes(patterns, bars):
    return [(w.seconds(beat), loud) for k, bar in enumerate(bars) for beat, loud in w.steps(patterns[k % len(patterns)], bar)]


def clicks(n, beats, seed, gain=1.0):
    """The clockwork that keeps the time."""
    rng = np.random.default_rng(seed)
    out = np.zeros((n, 2))
    for k, beat in enumerate(beats):
        s.ring_lay(out, s.pan(h.pawl(k % 4, 0.05, 0.62 if k % 2 else 0.74), -0.3), count(w.seconds(beat)), gain * rng.uniform(0.85, 1.0) * (1 if k % 2 == 0 else 0.7))
    return out


def once(n, path, at, gain=1.0, ratio=1.0, longest=None, where=0.0):
    """One sound laid into the ring at a beat."""
    x = s.read(path, 2)
    x = x[s.onset(x, 0.05):] / (np.abs(x).max() + 1e-9)
    if ratio != 1:
        x = s.respeed(x, ratio, int(len(x) / ratio) - 8)
    if longest:
        x = s.fade(x[:count(longest)], 0.0004, 0.6 * longest)
    return s.ring_lay(np.zeros((n, 2)), x * np.array([1 - max(where, 0), 1 + min(where, 0)]), int(at * BEAT), gain)


def graces():
    """The short notes half a step below, just before their note: (seconds, length, midi, velocity, style)."""
    out = []
    for (bar, beat), name in w.GRACED.items():
        for first in (0, 32):
            out.append((w.seconds((bar + first - 1) * 4 + beat) - 0.062, 0.055, s.note(name), 0.62, 'n'))
    return sorted(out)


def music_war_loop():
    """The march as it is written, by a toy drum, tin trumpets, piccolo, bassoon and a few strings."""
    d, band = Desk(N, ROOM), Band()
    brass = timed(w.arranged(w.BRASS, 0.74))
    d.put(tin_horns(band, brass, N, 1), -19.0, -0.12, 0.30)
    d.put(both(band.horn, timed(moved(w.arranged(w.BRASS, 0.70), -12), most=0.22), N, 5, early=0.02, release=0.12), -27.5, -0.3, 0.35, ('high', 120), ('highshelf', 3000, 0.7, -3))
    # the answer: violins and a clarinet at pitch, piccolo and xylophone an octave above
    run = w.arranged(w.RUN, 0.70)
    quick = timed(run, most=0.17)
    d.put(both(band.violin, quick, N, 7, early=0.02, release=0.10), -21.5, 0.25, 0.25, ('high', 200))
    d.put(both(band.clarinet, quick, N, 9, early=0.012, release=0.06), -23.5, 0.1, 0.25)
    d.put(piccolo(band, moved(quick, 12, 0.92), N, 11), -24.5, -0.2, 0.30)
    d.put(p.play(band.xylophone, moved(quick, 12), N, 13, release=0.2, dies=0.5), -28.5, 0.35, 0.3, ('low', 6500))
    d.put(p.sing(band.long_horn, timed(w.arranged(w.INNER, 0.42)), N, 15, 0.06, 0.12, 0.03, 0.3), -33.0, -0.25, 0.4, ('low', 2600))
    # the walking bass
    low = w.arranged(w.LOW, 0.68)
    # under the trumpets it steps back: its overtones lie where they play
    under = [(1, 0.6), (4.9, 0.6), (5, 1), (8.9, 1), (9, 0.6), (12.9, 0.6), (13, 1), (16.9, 1), (17, 0.7), (24.9, 0.7), (25, 0.6), (28.9, 0.6), (29, 1), (32.9, 1), (33, 0.6),
             (36.9, 0.6), (37, 1), (48.9, 1), (49, 0.7), (57, 0.7)]
    d.put(both(band.bassoon, timed(low, most=0.20), N, 17, early=0.015, release=0.08), -24.5, 0.12, 0.2, ('high', 70), arc=under)
    d.put(both(band.cello_pizz, timed(low), N, 19, release=0.15, dies=0.9), -28.0, 0.25, 0.2, ('high', 60))
    d.put(both(band.bass_pizz, timed(moved(low, -12)), N, 21, release=0.15, dies=0.8), -27.0, 0.0, 0.12, ('high', 42), ('low', 2200))
    # B: grace notes over the brass
    calls = timed(w.arranged(w.CALLS, 0.74), most=0.16)
    small = graces()
    d.put(both(band.flute, calls + small, N, 23, early=0.012, release=0.06), -25.0, -0.25, 0.3, ('highshelf', 5500, 0.7, -3))
    d.put(both(band.oboe, top(calls) + small, N, 25, early=0.012, release=0.06), -28.0, 0.2, 0.3)
    d.put(both(band.clarinet, moved(top(calls), -12), N, 27, early=0.012, release=0.06), -28.0, 0.1, 0.3)
    d.put(p.play(band.bells, top(calls), N, 29, release=0.3, dies=1.0), -33.0, 0.3, 0.4, ('low', 7000))
    # C: the chase
    chase = timed(w.arranged(w.CHASE, 0.62), most=0.10)
    d.put(both(band.flute, chase, N, 31, early=0.012, release=0.045), -21.5, -0.25, 0.25, ('highshelf', 5000, 0.7, -4))
    d.put(both(band.violin, chase, N, 33, early=0.02, release=0.07), -23.0, 0.3, 0.25, ('high', 250), ('highshelf', 5000, 0.7, -3))
    d.put(p.play(band.xylophone, chase, N, 35, release=0.12, dies=0.35), -28.5, 0.35, 0.25, ('low', 6000))
    d.put(both(band.viola, timed(w.arranged(w.DRONE, 0.60), most=0.18), N, 37, early=0.02, release=0.09), -28.0, 0.15, 0.25, ('high', 110))
    sink = timed(w.arranged(w.SINK, 0.62))
    d.put(p.sing(band.long_bassoon, sink + moved(sink, -12), N, 39, 0.04, 0.10, 0.03, 0.2), -28.0, -0.1, 0.3)
    # drums
    fan, runs, chasing = [1, 2, 3, 4, 9, 10, 11, 12, 17, 21, 25, 26, 27, 28, 33, 34, 35, 36, 49, 53], None, list(range(41, 49))
    runs = [bar for bar in range(1, w.BARS + 1) if bar not in fan and bar not in chasing]
    hits = strokes(w.SNARE_FANFARE, fan) + strokes(w.SNARE_RUN, runs) + strokes(w.SNARE_CHASE, chasing)
    # it swells into the phrases
    hits = [(t, min(1.0, v * (0.86 + 0.14 * ((t / w.seconds(16)) % 1)))) for t, v in hits]
    # without the note its little skin has of itself, which fits no chord
    d.put(snare(hits, N, 41), -25.0, 0.0, 0.22, ('peak', 490, 0.6, -11), ('peak', 241, 1.6, -9))
    big = p.Drum([(0.5, BASS + 'bdrum_mp_*.wav'), (1.0, BASS + 'bdrum_f*.wav')], 1.45, 0.8, dies=0.55)
    d.put(p.drum(big, strokes(w.BASS_DRUM, range(1, w.BARS + 1)), N, 43), -25.0, 0.0, 0.15, ('low', 1400), ('high', 45))
    metal = np.zeros((N, 2))
    clash = [f for f in s.files(METAL + 'Cymbals/clash/*.wav')]
    for k, bar in enumerate((1, 9, 17, 25, 33, 40.75, 41, 49)):
        metal += once(N, clash[k % len(clash)], (bar - 1) * 4, 0.9 if bar in (1, 25) else 0.6, 1.7, 0.8, 0.25)
    d.put(metal, -35.0, 0.2, 0.3, ('high', 500), ('low', 7500, 0.6))
    ping = sorted(s.files(METAL + 'triangle/2/*.wav'))
    bell = np.zeros((N, 2))
    for k, beat in enumerate(range(160, 192, 2)):
        bell += once(N, ping[k % min(3, len(ping))], beat, 0.7 if k % 2 else 1.0, 1.0, 0.7, -0.3)
    d.put(bell, -36.0, -0.3, 0.3, ('low', 8000))
    d.put(clicks(N, range(224), 45), -37.0, 0.0, 0.2)
    return d.finish(-17.0, ('peak', 320, 0.7, -1.5), ('peak', 3200, 0.8, -1.0), ('highshelf', 7000, 0.7, -1.5), press=(-20, 2.4), top=-2.5)


def music_peace_loop():
    """The same bars while they build: a music box and a celesta take turns with the tune, the strings are only plucked."""
    d, band = Desk(N, QUIET_ROOM), Band()
    rows = w.chords()
    comb = partial(h.comb_tone, ring=0.62)
    plate = partial(h.celesta_tone, ring=0.55)
    box = timed(w.arranged(w.PEACE_BOX, 0.74))
    d.put(p.chime(comb, box, N, 101), -20.0, -0.08, 0.35)
    # an octave above, on the notes that count, as the finer teeth of a comb do
    d.put(p.chime(comb, [(t, l, m + 12, 0.45, st) for t, l, m, v, st in box if v > 0.65], N, 103), -29.0, 0.1, 0.4)
    song = timed(w.arranged(w.PEACE_CELESTA, 0.74))
    d.put(p.chime(plate, song, N, 105, wide=0.3), -20.0, 0.10, 0.35)
    walk = timed(w.arranged(w.PEACE_WALK, 0.66))
    d.put(p.chime(plate, moved(walk, 12), N, 107, wide=0.3), -23.0, 0.12, 0.45)
    # broken chords: celesta under the box, the box above the celesta
    under, above = [], []
    for bar in range(1, w.BARS + 1):
        for k in range(8):
            beat = (bar - 1) * 4 + k * 0.5
            tones = w.chord_at(rows, beat)[3]
            pool = [m for m in range(67, 91) if m % 12 in tones]
            pick = pool[(0, 2, 1, 3, 2, 4, 3, 1)[k]]
            soft = 0.40 + 0.10 * (k % 4 == 0)
            if 17 <= bar <= 40:
                if k in (1, 3, 5, 7):
                    above.append((beat, 0.5, pick + 12 if pick < 79 else pick, soft, 'n'))
            elif k % 2 or bar in (4, 8, 12, 16):
                under.append((beat, 0.5, pick, soft, 'n'))
    d.put(p.chime(plate, timed(under), N, 109, wide=0.5), -29.0, 0.25, 0.5)
    d.put(p.chime(comb, timed(above), N, 111, wide=0.5), -30.0, -0.25, 0.5)
    # plucked strings: the bass on one and three, the chord on two and four
    low, chord = [], []
    for bar in range(1, w.BARS + 1):
        for beat in range(4):
            at = (bar - 1) * 4 + beat
            _, _, pc, tones = w.chord_at(rows, at)
            if beat % 2 == 0:
                low.append((at, 1, w.bass_at(pc, 40), 0.55 if beat else 0.66, 'n'))
            else:
                chord += [(at, 0.8, m, 0.42, 'n') for m in range(55, 68) if m % 12 in tones][:3]
    d.put(both(band.cello_pizz, timed(low), N, 113, release=0.3, dies=1.5), -25.0, 0.1, 0.3, ('high', 60))
    d.put(both(band.bass_pizz, timed(moved(low, -12)), N, 115, release=0.3, dies=1.3), -28.0, 0.05, 0.2, ('high', 40), ('low', 1500))
    d.put(both(band.viola_pizz, timed(chord), N, 117, release=0.2, dies=0.7), -30.0, 0.3, 0.35, ('high', 150))
    flute = p.Section(WINDS + 'Flute/susNV/*.wav')
    d.put(p.sing(flute, timed(w.arranged(w.PEACE_FLUTE, 0.45)), N, 119, 0.10, 0.22, 0.05, 0.35, sway=0.12), -25.0, -0.25, 0.6, ('low', 3500))
    sink = timed(w.arranged(w.SINK, 0.42))
    d.put(p.sing(band.long_bassoon, sink, N, 121, 0.10, 0.2, 0.05, 0.3), -28.5, 0.2, 0.5, ('low', 2400))
    d.put(p.sing(p.Section(STRINGS + 'Viola Section/susvib/*.wav'), timed(moved(w.arranged(w.SINK, 0.35), 12)), N, 123, 0.25, 0.4), -33.0, -0.2, 0.6, ('low', 2600))
    d.put(clicks(N, range(224), 125), -44.0, 0.0, 0.2, ('low', 3500))
    return d.finish(-18.0, ('peak', 300, 0.7, -1.0), ('highshelf', 6500, 0.7, -2), press=(-19, 1.6), top=-3.0)


# ---- the menu

def rubato(beat):
    """The music box of the menu leans into the middle of each four bars and lingers at their ends, but its loop is exactly as long as
    ever: what is lost is won back."""
    beat = np.asarray(beat, float)
    lean = 0.10 * np.sin(2 * np.pi * beat / 8) + 0.07 * np.sin(2 * np.pi * beat / 16 + 0.4) - 0.07 * np.sin(0.4)
    return (beat - lean * 0.9) * w.MENU_BEAT / SR


def music_menu_loop():
    """A music box alone in the dark: the comb, its little case, and the faint going of the works."""
    n = w.MENU_N
    d = Desk(n, dict(seed=73, t60=1.7, size=1.1, bright=4300, early=0.55, before=0.012))
    song = [(rubato(b), rubato(b + l) - rubato(b), m + 12, v, st) for b, l, m, v, st in w.line(w.MENU, loud=0.74, beats=2.0)]
    under = [(rubato(b) + 0.012 * k % 0.03, rubato(b + l) - rubato(b), m + 12, v, st) for k, (b, l, m, v, st) in enumerate(w.line(w.MENU_LOW, loud=0.66, beats=2.0))]
    comb = partial(h.comb_tone, ring=0.80)
    d.put(p.chime(comb, [tuple(map(lambda v: v if isinstance(v, str) else float(v), q)) for q in song], n, 201, 0.012), -20.0, 0.05, 0.40)
    d.put(p.chime(comb, [tuple(map(lambda v: v if isinstance(v, str) else float(v), q)) for q in under], n, 203, 0.016), -25.0, -0.05, 0.40)
    # the works: a soft whirr of the little fan, once round in half a beat, and a tick of the pins now and then
    rng = np.random.default_rng(205)
    t = np.arange(n) / SR
    turns = round(n / SR / 0.457)
    fan = s.ring_noise(n, {60: -60, 300: -20, 900: -6, 1800: 0, 3500: -8, 8000: -30, 20000: -60}, rng)
    fan = fan * (0.55 + 0.45 * np.cos(2 * np.pi * turns * t * SR / n) ** 2)
    d.put(np.stack([fan, np.roll(fan, 311)], 1), -52.0, 0.0, 0.1)
    return d.finish(-19.0, ('peak', 420, 0.8, -1.5), ('highshelf', 6500, 0.7, -2), press=(-16, 1.4), top=-3.0, width=0.75)
