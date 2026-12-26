"""What the machine says and plays: Clutch's calls with what belongs to them, the little jingles, the cheering, the room at night. Mono, but for
what is heard at the ear; variant k of each. All tunes are in E flat and take E flat, G, B flat and C where they can: those fit every
chord of the music, whenever they come.
"""
import numpy as np

import clutch
import machine
import players as p
import score as w
import sound as s
import things as h
import toys
from sound import SR, TAU, count, db, ease, eq, fall


def _rng(name, k=0):
    return np.random.default_rng([ord(c) for c in name] + [k])


_BAND = []


def band():
    if not _BAND:
        _BAND.append(p.Band())
    return _BAND[0]


def afresh():
    """The band takes its recordings in turn: for each sound from the first one on, so that it doesn't matter what was made before."""
    _BAND.clear()


def shot(seconds, notes, voice='vibes', release=0.5, **more):
    """A few notes of one instrument, as (second, note, length, velocity). Mono."""
    rows = [(t, long, s.note(name), v) for t, name, long, v in notes]
    n = count(seconds + 5)
    if voice in ('vibes', 'keys'):
        x = p.play(getattr(band(), voice), rows, n, 5, release=release, loose=0, **more).mean(1)
    elif voice == 'bass':
        x = p.bass(band().bass, rows, n, 5, **more)
    elif voice == 'lead':
        x = p.lead(rows, n, 5, **more)[:, 0]
    else:
        x = p.strings(rows, n, 5, **more).mean(1)
    return s.level(x[:count(seconds)])


def lamps(seconds, notes, dies=0.35):
    """The same as `shot`, played by the lamps of the machine."""
    out = np.zeros(count(seconds))
    for t, name, long, v in notes:
        s.lay(out, h.lamp(min(seconds - t, long + 0.25), s.note(name), dies + long), count(t), v)
    return s.level(out)


def glasses(seconds, notes, dies=1.0):
    out = np.zeros(count(seconds))
    for t, name, long, v in notes:
        s.lay(out, h.glass(min(seconds - t, dies), s.note(name), dies), count(t), v)
    return s.level(out)


SMALL = s.room(91, 0.55, 0.6, 5200, 0.8, 0.006).mean(1)


def roomed(x, much=-14):
    """The corner of the arcade round it."""
    wet = s.convolve(eq(x, ('high', 220)), SMALL)
    return x + wet * db(much) * np.sqrt(np.mean(x ** 2)) / (np.sqrt(np.mean(wet ** 2)) + 1e-12)


# ---- Clutch, with its motors

def gripped(k):
    return clutch.chirp(k)


def slipped(k):
    """It squeaks through the fingers, and: oh."""
    return h.mixed(0.52, (toys.rub(k, (0.22, 0.24, 0.20)[k]), 0, 0), (clutch.oh(k), (0.20, 0.215, 0.185)[k], 0))


def empty(k):
    """The fingers hang open, and it sighs."""
    joint = h.cut(249931, (0.71, 1.07, 0.71)[k], 0.05, (0.58, 0.52, 0.66)[k], ('high', 260), ('low', 3000), dies=0.05)
    return h.mixed(0.72, (joint, 0, -13), (clutch.sigh(k), 0.012, 0))


def look(k):
    """Its head turns, and: mm?"""
    rng = _rng('look', k)
    whirr = h.servo(0.13, ((0, 520), (1, (760, 690, 820, 640)[k])), rng, 5.0, 0.25, ((0, 0), (0.2, 1), (1, 0)))
    return h.mixed(0.26, (whirr, 0, -13), (clutch.mm(k), 0.035, 0))


def proud(k):
    return clutch.trill(k)


def sulk(k):
    return clutch.grumble(k)


# ---- won

def chute(k=0):
    """A toy falls through the chute: against its wall, on the cushion, and the flap swings after it."""
    rng = _rng('chute', k)
    wall = toys.pat(1 + k, 0.16, 1.4, 1500, rng, 150)
    cushion = toys.pat(2 + k, 0.26, 0.95, 1900, rng, 84)
    flap = h.cut(254982, 1.58, 0.56, 1.75 - 0.1 * k, ('high', 130), ('low', 4200), dies=0.75, tail=0.3)
    return h.mixed(0.75, (cushion, 0, 0), (wall, 0.085, -8), (flap, 0.135, -6))


TUNES = (((0.40, 'Eb5', 0.10, 0.66), (0.50, 'G5', 0.10, 0.70), (0.60, 'Bb5', 0.10, 0.74), (0.70, 'C6', 0.18, 0.80), (0.90, 'Bb5', 0.10, 0.70), (1.00, 'Eb6', 0.80, 0.88)),
         ((0.40, 'Bb5', 0.10, 0.72), (0.50, 'C6', 0.10, 0.74), (0.60, 'G5', 0.10, 0.68), (0.70, 'Bb5', 0.18, 0.76), (0.90, 'C6', 0.10, 0.74), (1.00, 'G6', 0.80, 0.84)))
UNDER = (('Eb4', 'G4', 'Bb4', 'C5'), ('Eb4', 'G4', 'C5', 'Eb5'))


def jingle(seconds, tune, under, at=1.0, up=True):
    """Vibraphone and lamps have the tune, the piano a chord under its last note."""
    x = shot(seconds, [(t, n, l + 0.25, v) for t, n, l, v in tune])
    lit = lamps(seconds, tune, 0.10)
    chord = shot(seconds, [(at, n, seconds - at, 0.62) for n in under], 'keys')
    spark = glasses(seconds, [(at + 0.10 * j, n, 0.5, 0.8 - 0.15 * j) for j, n in enumerate(('Bb6', 'Eb7', 'G7'))], 0.7) if up else np.zeros(count(seconds))
    return s.level(h.mixed(seconds, (x, 0, 0), (lit, 0, -11), (chord, 0, -5), (spark, 0, -17)))


def won(k):
    tune = jingle(1.85, TUNES[k], UNDER[k])
    return s.fade(h.mixed(1.85, (chute(k), 0, 0.5), (roomed(tune, -13), 0, 0)), 0, 0.45)


def double():
    """Two at once: a second one falls after the first, and the jingle goes on where it would have ended."""
    first = TUNES[0][:5] + ((1.00, 'Eb6', 0.18, 0.86), (1.20, 'G5', 0.09, 0.66), (1.30, 'Bb5', 0.09, 0.72), (1.40, 'C6', 0.09, 0.78), (1.50, 'Eb6', 0.09, 0.84), (1.60, 'G6', 0.80, 0.95))
    # a voice below, from the second half on
    second = ((1.20, 'Eb5', 0.09, 0.55), (1.30, 'G5', 0.09, 0.58), (1.40, 'G5', 0.09, 0.60), (1.50, 'C6', 0.09, 0.62), (1.60, 'Bb5', 0.80, 0.72), (1.60, 'Eb6', 0.80, 0.72))
    tune = jingle(2.45, first, UNDER[0], 1.60)
    more = shot(2.45, second)
    keys = shot(2.45, [(1.00, n, 0.5, 0.55) for n in UNDER[1]], 'keys')
    low = shot(2.45, [(1.00, 'Bb1', 0.17, 0.7), (1.20, 'Bb1', 0.10, 0.5), (1.40, 'C2', 0.10, 0.55), (1.50, 'D2', 0.09, 0.6), (1.60, 'Eb2', 0.90, 0.85)], 'bass')
    tree = chimes('windchimes_fastAsc1', 0.95)
    out = h.mixed(2.45, (tune, 0, 0), (more, 0, -5), (keys, 0, -9), (low, 0, -7), (tree, 1.18, -17))
    second_toy = toys.pat(3, 0.24, 1.05, 1900, _rng('double'), 92)
    return s.fade(h.mixed(2.45, (chute(0), 0, 0.5), (second_toy, 0.27, -3), (roomed(s.level(out), -12), 0, 0)), 0, 0.6)


def chimes(name, seconds, speed=1.0, low=2500):
    """A bar of small chimes, stroked upwards."""
    x = s.read(f'vcsl/Idiophones/Struck Idiophones/Mark Trees/Legacy/{name}.wav', 1)
    x = x[s.onset(x, 0.06, 0.6):]
    y = eq(s.respeed(x, speed, count(seconds)), ('high', low * 0.5), ('low', 9500, 0.6), ('highshelf', 6500, 0.7, -4))
    return s.level(s.fade(y, 0.004, 0.5 * seconds))


# ---- the machine has something to say

def happening():
    """The neon flickers, catches, and announces it: three notes that go up and leave it open."""
    rng = _rng('happening')
    n = count(1.5)
    t = np.arange(n) / SR
    hum = s.read('fsd/341609.wav', 1)[count(1.0):]
    hum = eq(s.level(hum[:n]), ('high', 150), ('peak', 2000, 0.6, 3), ('low', 5200))
    gate = np.zeros(n)
    # on and off five times, then it stays, and softly goes behind the notes
    for a, b, much in ((0.0, 0.035, 0.7), (0.075, 0.10, 0.5), (0.145, 0.215, 0.9), (0.25, 0.27, 0.5), (0.31, 0.36, 0.8), (0.40, 1.5, 1.0)):
        gate = np.maximum(gate, much * ease((t - a) / 0.0015) * ease((b - t) / 0.006))
    gate *= np.where(t > 0.40, 0.25 + 0.75 * np.exp(-(t - 0.40) / 0.16), 1) * ease((1.45 - t) / 0.5)
    crack = np.zeros(n)
    for a, much in ((0.0, 1.0), (0.075, 0.5), (0.145, 0.8), (0.25, 0.5), (0.31, 0.7), (0.40, 1.0)):
        s.lay(crack, h.cut(406614, (0.05, 0.17, 0.11)[int(rng.integers(3))], 0.03, rng.uniform(0.6, 0.8), ('high', 500), ('low', 6500), dies=0.03), count(a), much)
    notes = [(0.44, 'C5', 0.16, 0.66), (0.62, 'Eb5', 0.16, 0.74), (0.80, 'Bb5', 0.60, 0.88)]
    tune = h.mixed(1.5, (shot(1.5, notes), 0, 0), (lamps(1.5, notes, 0.16), 0, -8),
                   (shot(1.5, [(0.44, 'Ab4', 0.16, 0.5), (0.62, 'C5', 0.16, 0.55), (0.80, 'Eb5', 0.6, 0.6), (0.80, 'G5', 0.6, 0.6)], 'keys'), 0, -6))
    return s.fade(h.mixed(1.5, (hum * gate, 0, -4), (crack, 0, -2.5), (roomed(s.level(tune), -13), 0, 0)), 0, 0.35)


def placed(k):
    """A toy sits down on its shelf, and the glass of the shelf answers."""
    rng = _rng('placed', k)
    first, then = (('Bb5', 'Eb6'), ('G5', 'C6'))[k]
    ring = glasses(0.78, [(0, first, 0.7, 1.0), (0.085, then, 0.6, 0.55)], 1.0)
    soft = shot(0.78, [(0, first, 0.6, 0.5)])
    return s.fade(h.mixed(0.82, (toys.pat(k + 1, 0.18, 1.5, 1900, rng, 118), 0, 0), (ring, 0.050, -5), (soft, 0.050, -8)), 0, 0.3)


def anew():
    """A new round: the switch, the lamps run up, and it is glad to see one."""
    switch = h.mixed(0.2, (h.cut(249931, 1.07, 0.10, 0.60, ('high', 150), ('low', 4500), dies=0.10), 0, 0), (h.cut(382665, 0.14, 0.12, 1.2, ('high', 90), ('low', 1400), dies=0.10), 0, -5))
    run = [(0.10 + 0.075 * j, n, 0.09 if j < 5 else 0.55, 0.55 + 0.06 * j) for j, n in enumerate(('Eb4', 'G4', 'Bb4', 'C5', 'Eb5', 'G5'))]
    tune = h.mixed(1.2, (shot(1.2, run, 'keys'), 0, 0), (lamps(1.2, run, 0.12), 0, -9), (shot(1.2, [(0.475, 'Bb5', 0.6, 0.6), (0.475, 'Eb5', 0.6, 0.5)]), 0, -6))
    return s.fade(h.mixed(1.2, (switch, 0, -3), (roomed(s.level(tune), -14), 0, -1), (clutch.chirp(0), 0.66, -4)), 0, 0.2)


def surprise(k):
    """The golden capsule: it pops open, and it glitters."""
    pop = h.cut(434143, 0.685, 0.12, (1.9, 1.7)[k], ('high', 120), ('low', 6000), dies=0.09)
    shell = h.cut(209683, 0.31, 0.06, 0.7, ('high', 350), ('low', 5000), dies=0.06)
    notes = (((0.10, 'Eb6', 0.1, 0.7), (0.18, 'G6', 0.1, 0.75), (0.26, 'Bb6', 0.1, 0.8), (0.34, 'Eb7', 0.5, 0.85)), ((0.10, 'C6', 0.1, 0.7), (0.18, 'Eb6', 0.1, 0.75), (0.26, 'G6', 0.1, 0.8), (0.34, 'C7', 0.5, 0.85)))[k]
    tune = h.mixed(1.0, (glasses(1.0, notes, 0.8), 0, 0), (shot(1.0, [(t, n[:-1] + str(int(n[-1]) - 1), l, v) for t, n, l, v in notes]), 0, -1), (lamps(1.0, [(t, n[:-1] + str(int(n[-1]) - 1), l, v) for t, n, l, v in notes], 0.10), 0, -12))
    tree = chimes('windchimes_asc1' if k else 'windchimes_fastAsc1', 0.85, 1.0 + 0.12 * k)
    return s.fade(h.mixed(1.0, (pop, 0, 0), (shell, 0.004, -8), (tree, 0.05, -13), (roomed(s.level(tune), -13), 0, -4)), 0, 0.3)


def broke():
    """No coins left. The machine plays the beginning of its song once more, ever slower, its motor runs down, and it breathes out."""
    n = count(3.05)
    rng = _rng('broke')
    notes = [(0, 'G5', 0.32, 0.70), (0.34, 'Eb5', 0.36, 0.62), (0.74, 'C5', 0.46, 0.56), (1.24, 'Bb4', 1.3, 0.50)]
    under = [(0, m, 1.17, 0.50) for m in ('Ab3', 'C4', 'Eb4')] + [(1.24, m, 1.5, 0.44) for m in ('G3', 'D4', 'F4')]
    tune = h.mixed(3.05, (shot(3.05, notes), 0, 0), (shot(3.05, under, 'keys', dark=6), 0, -5), (lamps(3.05, notes, 0.2), 0, -14))
    # its voltage sinks: a quarter of a tone at last
    t = np.arange(n) / SR
    slow = 2 ** (-0.75 * ease((t - 1.35) / 1.3) / 12)
    tune = s.respeed(tune, slow, n) * ease((2.75 - t) / 1.0)
    run = h.servo(2.2, ((0, 300), (0.25, 255), (0.65, 150), (1, 62)), rng, 5.0, 0.4, ((0, 0), (0.04, 1), (0.5, 0.65), (1, 0)))
    last = h.cut(249931, 0.71, 0.08, 0.5, ('high', 160), ('low', 2600), dies=0.08)
    return s.fade(h.mixed(3.05, (roomed(s.level(tune), -11), 0, 0), (run, 0.0, -17), (last, 2.24, -15), (clutch.sigh(1), 2.30, -5)), 0.0003, 0.15)


def full():
    """The shelf is full. Two beats of drums, two bars of everybody at 120, and home; at the end one hears who is proudest."""
    b = 0.5
    seconds = 6.9
    n = count(seconds + 5)
    at = lambda beat: beat * b
    tune = [(2, 'C6', 0.45), (2.5, 'Bb5', 0.45), (3, 'G5', 0.45), (3.5, 'Eb5', 0.45), (4, 'D6', 0.45), (4.5, 'C6', 0.45), (5, 'Bb5', 0.45), (5.5, 'F5', 0.45),
            (6, 'Eb6', 0.45), (6.5, 'D6', 0.45), (7, 'Bb5', 0.45), (7.5, 'G5', 0.45), (8, 'Ab5', 0.45), (8.5, 'C6', 0.45), (9, 'D6', 0.45), (9.5, 'F6', 0.45), (10, 'G6', 2.6)]
    strong = {2, 4, 6, 9, 10}
    rows = [(at(q), l * b, s.note(m), 0.92 if q in strong else 0.76) for q, m, l in tune]
    chords = [(2, 'Abmaj9'), (4, 'Bb13'), (6, 'Cm9+'), (8, 'Fm9'), (9, 'Bb13')]
    comp = [(at(q + push), long * b, m, v) for q, name in chords for push, long, v in (((0, 0.5, 0.72), (0.75, 0.3, 0.60), (1.5, 0.4, 0.68)) if q < 8 else ((0, 0.5, 0.72),)) for m in w.chord(name)]
    comp += [(at(10), 3.8 * b, s.note(m), 0.80) for m in ('G3', 'Bb3', 'D4', 'F4', 'Bb4')]
    low = [(2, 'Ab1', .4), (2.5, 'Ab2', .25), (3, 'Ab1', .4), (3.5, 'A1', .25), (4, 'Bb1', .4), (4.5, 'Bb2', .25), (5, 'Bb1', .4), (5.5, 'B1', .25), (6, 'C2', .4), (6.5, 'G1', .25), (7, 'C2', .4),
           (7.5, 'G1', .25), (8, 'F1', .4), (8.5, 'F2', .25), (9, 'Bb1', .4), (9.5, 'D2', .25), (10, 'Eb2', 3.8)]
    hits = [(0, 'snare', 0.62), (0, 'kick', 0.6), (0.25, 'snare', 0.32), (0.5, 'snare', 0.55), (0.75, 'high', 0.55), (1, 'high', 0.62), (1.25, 'high', 0.5), (1.5, 'low', 0.66), (1.75, 'low', 0.6)]
    for q in range(2, 10):
        hits += [(q, 'kick', 0.7 if q % 2 == 0 else 0.5), (q + 0.5, 'open', 0.5), (q, 'hat', 0.45), (q + 0.25, 'hat', 0.25), (q + 0.75, 'hat', 0.28)]
        hits += [(q, 'snare', 0.6), (q, 'tambourine', 0.5)] if q % 2 == 1 else []
    hits += [(9.5, 'snare', 0.5), (9.75, 'snare', 0.55), (2, 'crash', 0.55), (10, 'crash', 0.75), (10, 'kick', 0.8)]
    it = band()
    v = lambda x, loud: x * db(loud - s.loudness(x))
    out = v(p.play(it.vibes, [(t, l + 0.3, m, q) for t, l, m, q in rows], n, 1, release=0.6, loose=0.004), -18)
    out += v(p.lead([(t, l, m - 12, q) for t, l, m, q in rows], n, 2, 0.14, 2200), -23.5)
    out += v(p.play(it.keys, comp, n, 3, release=0.10, loose=0.005), -21.5)
    out += v(p.strings([(at(q), long * b, m + 12, 0.5) for (q, name), long in zip(chords, (2, 2, 2, 1, 1)) for m in w.chord(name)] + [(at(10), 3.4 * b, s.note(m), 0.6) for m in ('G4', 'Bb4', 'D5', 'F5')], n, 4, 2800, 0.05, 0.3), -27)
    bass = p.bass(it.bass, [(at(q), l * b * 1.6 if l < 1 else l * b, s.note(m), 0.85) for q, m, l in low], n, 5, 1300, 0.7)
    out += np.stack([bass, bass], 1) * db(-20.5 - s.loudness(bass))
    # up to the first bar the vibraphone runs
    run = [(0.0625 * j + 0.5, 0.2, s.note(m), 0.5 + 0.05 * j) for j, m in enumerate(('Eb5', 'F5', 'G5', 'Ab5', 'Bb5', 'C6', 'D6', 'Eb6'))]
    out += v(p.play(it.vibes, run, n, 7, release=0.2, loose=0), -22)
    levels = {'kick': -23, 'snare': -22, 'hat': -32, 'open': -30, 'crash': -29, 'high': -21, 'low': -20.5, 'tambourine': -34}
    for piece, x in p.drum(it.kit, [(at(q), name, loud) for q, name, loud in hits], n, 6).items():
        out += eq(v(x, levels[piece]), ('low', 9500))
    x = out.mean(1)[:count(seconds)]
    x = s.level(eq(x, ('high', 45), ('highshelf', 3000, 0.7, 2)))
    x = h.mixed(seconds, (roomed(x, -12), 0, 0), (chimes('windchimes_asc1', 1.7), at(9.6), -21), (clutch.trill(0), 5.62, -9))
    x = s.press(s.level(x), -16, 2.2, 0.010, 0.15)
    return s.fade(x, 0, 0.9)


# ---- cheering

def beat():
    """What it is cheered to: a warm kick, and E flat with it."""
    n = count(0.32)
    t = np.arange(n) / SR
    drum = np.sin(TAU * np.cumsum(60 + 95 * np.exp(-t / 0.020) + 90 * np.exp(-t / 0.004)) / SR) * fall(t, 0.21)
    hz = float(s.midi_hz(39))
    note = sum(g * np.sin(TAU * hz * j * t + 0.2 * j) * fall(t, 0.40 / (1 + 0.35 * j)) for j, g in ((1, 1.0), (2, 0.65), (3, 0.50), (4, 0.36), (5, 0.24), (6, 0.15), (7, 0.08))) * ease(t / 0.006)
    real = p.kit()['kick'].hit(np.random.default_rng(3), 0.6).mean(1)
    out = h.mixed(0.32, (s.level(drum), 0, 0), (s.level(note), 0, -4), (s.level(eq(real, ('high', 200), ('low', 5000))), 0, -4), (h.body(0.05, 290, ((1, 0, 0.05), (1.9, -3, 0.035), (3.3, -8, 0.02)), 0.0005), 0, -9))
    return s.fade(s.bend(s.level(out), 1.3, 0.12), 0.0003, 0.10)


CLAPS = 'body/Samples/body/handclap_vl*.wav', 'body/Samples/body/fingerclap_vl*.wav', 'vcsl/Idiophones/Struck Idiophones/Claps/SoloClap_vl*.wav'


def one_clap(rng, soft=False):
    """One pair of hands, each time another."""
    rows = [f for pattern in CLAPS[:2 if not soft else 1] for f in s.files(pattern)]
    x = s.read(rows[int(rng.integers(len(rows)))], 1)
    x = x[s.onset(x, 0.15):][:count(0.35)]
    speed = rng.uniform(0.84, 1.12)
    y = s.respeed(x, speed, int(len(x) / speed) - 8)
    return s.level(s.fade(y, 0.0003, 0.05))


def clap(k):
    """Five or six people clap together, as well as people do."""
    rng = _rng('clap', k)
    out = np.zeros(count(0.26))
    for j, late in enumerate((0, 0.003, 0.007, 0.011, 0.016, 0.021)[:5 + k % 2]):
        s.lay(out, one_clap(rng), count(late + (rng.uniform(-0.002, 0.002) if j else 0)), rng.uniform(0.6, 1.0) if j else 0.9)
    out = eq(out, ('high', 260), ('peak', 1100, 0.7, 2), ('highshelf', 4200, 0.7, -7), ('low', 9500)) * fall(np.arange(len(out)) / SR, 0.24)
    return s.fade(roomed(s.level(out), -10), 0, 0.09)


def misclap(k):
    """Somebody claps where nobody else does."""
    rng = _rng('misclap', 3 + k)
    x = eq(one_clap(rng, True)[:count(0.14)], ('high', 300), ('low', 5500)) * fall(np.arange(count(0.14)) / SR, 0.12)
    return s.fade(roomed(h.mixed(0.21, (s.level(x), 0, 0)), -9), 0, 0.08)


# ---- the ear

def ui(k):
    """A small button: down and up. Two channels, almost the same."""
    rng = _rng('ui', k)
    down = h.cut(249931, (0.71, 1.07)[k], 0.030, (0.95, 1.05)[k], ('high', 600), ('low', 3600, 0.7), ('low', 5200), dies=0.030)
    tap = h.body(0.05, (1180, 1320)[k], ((1, 0, 0.030), (2.3, -8, 0.018)), 0.0006)
    up = h.level_noise(count(0.010), rng, 2600, 1.2)
    x = h.mixed(0.062, (down, 0, 0), (s.level(tap), 0, -3), (up, 0.034, -12))
    return np.stack([x, np.concatenate([np.zeros(4), x[:-4]]) * 0.97], 1)


def pot_loop():
    """The room at night: rain on the other side of a window, the neon, and round the corner a vending machine that keeps its drinks cold."""
    n = 36 * SR
    t = np.arange(n) / SR
    rng = _rng('room')
    rain = s.read('fsd/398741.wav', 2)
    rain = rain[count(3.0):len(rain) - count(0.5)]
    # as long as it lasts, laid over itself so that nothing in it comes back at the same place
    def spread(x, seed):
        order = np.random.default_rng(seed)
        out = np.zeros((n, 2))
        piece, over = count(6.0), count(2.0)
        wave = np.sin(np.clip(np.minimum(np.arange(piece + over), np.arange(piece + over)[::-1]) / over, 0, 1) * np.pi / 2)[:, None]
        for j in range(6):
            a = int(order.integers(0, max(1, len(x) - piece - over)))
            part = x[a:a + piece + over]
            part = part[:, ::-1] if j % 2 else part
            s.ring_lay(out, part * wave[:len(part)], j * piece)
        return out
    far = s.ring_eq(spread(rain, 1), ('high', 180), ('peak', 700, 0.6, 3), ('highshelf', 2200, 0.7, -9), ('low', 5200, 0.7))
    # it comes and goes a little, in waves that fit the loop
    far = far * (1 + 0.16 * np.sin(TAU * 2 * t / 36 + 1) + 0.10 * np.sin(TAU * 5 * t / 36))[:, None]
    # single drops on the sill, far to the left
    drops = np.zeros((n, 2))
    sill = [(394934, a) for a in (0.81, 2.32, 3.99, 4.34)] + [(394936, a) for a in (0.85, 1.02, 2.13, 3.46, 3.76)]
    at = 0.4
    while at < 35.6:
        number, where = sill[int(rng.integers(len(sill)))]
        x = h.cut(number, where, 0.18, rng.uniform(0.85, 1.3), ('high', 220), ('low', 3400), dies=0.2, seek=0.05)
        s.ring_lay(drops, s.pan(x, -0.55 + rng.uniform(-0.15, 0.15)), count(at), rng.uniform(0.15, 1.0) ** 2)
        at += rng.exponential(0.9) + 0.12
    # the neon: a hundred tones a second and what belongs to them, a little to the right
    neon = np.zeros(n)
    for j, g in ((1, 0), (2, -5), (3, -12), (4, -9), (5, -19), (6, -14), (8, -18), (10, -22), (12, -24), (14, -29), (18, -33)):
        neon += db(g) * np.sin(TAU * 120 * j * t + 0.9 * j * j) * (1 + 0.10 * np.sin(TAU * (3 + j) * t / 36 + j))
    # it blinks, twice in the loop, hardly to be heard
    for a in (11.3, 11.42, 27.9):
        neon *= 1 - 0.7 * ease((t - a) / 0.004) * ease((a + 0.05 - t) / 0.01)
    neon = s.ring_eq(neon, ('high', 100), ('peak', 480, 0.8, 3), ('low', 2400, 0.7))
    # the vending machine: its compressor through a wall
    cold = s.read('fsd/200979.wav', 1)
    cold = cold[count(1.0):]
    many = min(n, len(cold) - count(3))
    cold = spread(np.stack([cold, cold], 1), 2) if many < n else np.stack([s.looped(cold, n, count(2.5))] * 2, 1)
    cold = s.ring_eq(cold, ('high', 55), ('low', 700, 0.7), ('low', 1500))
    loud = lambda x, lufs: x * db(lufs - s.loudness(x))
    out = loud(far, -41.5) + loud(drops, -51) + loud(s.pan(neon, 0.30), -49) + loud(s.width(cold, 0.4) * np.array([0.7, 1.0]), -47)
    return s.ring_eq(out, ('high', 45))
