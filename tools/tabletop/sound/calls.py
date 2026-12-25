"""What is played at the ear: the small sounds of the hand that commands, and the calls that everybody hears.

The calls are stereo and in G, like the music of a match, so that they fit wherever it is. They are to be played at pitch 1.
"""
from functools import partial

import numpy as np

import music as m
import players as p
import score as w
import sound as s
import things as h
from sound import SR, count, db, eq
from things import block, cut, mixed

HERE = dict(seed=91, t60=0.75, size=0.7, bright=5000, early=0.7, before=0.007)
_band = []


def band():
    if not _band:
        _band.append(m.Band())
    return _band[0]


def _finish(x, wet=0.18, seconds=None, tail=0.25):
    """A little of the nursery around it, and an end."""
    y = x + wet * s.convolve(eq(x, ('high', 220)), s.room(**HERE))
    if seconds:
        y = y[:count(seconds)]
    return s.fade(y, 0.0004, tail)


def _at(x, loud):
    """A part at a loudness (its loudest moment, in LUFS)."""
    return x * db(loud - s.moment(x))


# ---- the hand

def select(k):
    """A small wooden token is touched."""
    return mixed(0.08, (block((4, 8)[k], 0.075, (1.75, 1.95)[k], ('high', 250), ('low', 4200), dies=0.07), 0, 0), (h.body(0.07, (1240, 1390)[k], ((1, 0, 0.035), (2.6, -9, 0.02)), 0.0006), 0, -9))


def order(k):
    """The token is put down: lower, firmer, and one knows it stands."""
    return mixed(0.12, (block((4, 7)[k], 0.115, (1.02, 1.12)[k], ('low', 3300), dies=0.13), 0, 0), (h.cut(103999, (0.259, 0.473)[k], 0.11, 1.15, ('low', 1800)), 0, -4),
                 (h.body(0.10, (590, 640)[k], ((1, 0, 0.055), (2.3, -10, 0.03)), 0.0007), 0, -8))


def refused():
    """Two dull knocks: no."""
    knock = lambda speed: mixed(0.15, (h.cut(104001, 0.744, 0.15, speed, ('low', 900)), 0, 0), (block(8, 0.12, 0.62 * speed, ('low', 1100)), 0, -3), (h.body(0.13, 196 * speed, ((1, 0, 0.09), (1.5, -5, 0.06)), 0.001), 0, -5))
    return mixed(0.3, (knock(0.95), 0, -1.5), (knock(0.82), 0.125, 0))


# ---- the calls

def alarm():
    """Two notes of a toy bugle, E and B above it, with a little bell shaken under them."""
    n = count(0.95)
    horn = m.tin_horns(band(), [(0.0, 0.24, 76, 0.80, 'n'), (0.0, 0.24, 64, 0.55, 'n'), (0.30, 0.36, 83, 0.88, 'n'), (0.30, 0.36, 71, 0.60, 'n')], n, 301, dies=1.6)
    bell = np.zeros((n, 2))
    for j in range(9):
        t = 0.015 + 0.078 * j
        s.lay(bell, s.pan(h.small_bell(0.16, 1318.5 if t < 0.3 else 1975.5, 0.22), 0.3 if j % 2 else -0.3), count(t), 0.75 + 0.25 * (j % 2))
    return _finish(_at(horn, -20) + _at(eq(bell, ('low', 6000)), -31), 0.16, 0.85, 0.20)


def begin():
    """A roll on the toy drum that swells for 0.87 s, then the bugle: three quick D, G, and a B that is held. To battle."""
    n = count(3.2)
    beat = w.BEAT / SR
    rng = np.random.default_rng(311)
    roll = []
    t = 0.0
    while t < 2 * beat - 0.02:
        u = t / (2 * beat)
        roll.append((t, 0.22 + 0.62 * u ** 1.4))
        t += rng.uniform(0.92, 1.08) * 0.050
    roll += [(2 * beat, 0.95), (2 * beat + beat / 3, 0.5), (2 * beat + 2 * beat / 3, 0.6), (3 * beat, 0.95), (3.5 * beat, 0.5), (3.75 * beat, 0.6), (4 * beat, 1.0)]
    drum = m.snare(roll, n, 312)
    call = [(2, 1 / 3, 74), (2 + 1 / 3, 1 / 3, 74), (2 + 2 / 3, 1 / 3, 74), (3, 1, 79), (4, 1.45, 83)]
    under = [(3, 1, 71), (3, 1, 74), (4, 1.45, 74), (4, 1.45, 79)]
    notes = [(b * beat, l * beat, mi, 0.84, 'n') for b, l, mi in call] + [(b * beat, l * beat, mi, 0.62, 'n') for b, l, mi in under]
    horn = m.tin_horns(band(), notes, n, 313, dies=1.5)
    low = m.both(band().horn, [(3 * beat, 0.25, 55, 0.7, 'n'), (4 * beat, 0.5, 55, 0.75, 'n'), (4 * beat, 0.5, 62, 0.7, 'n')], n, 315, early=0.02, release=0.2)
    big = p.Drum([(1.0, m.BASS + 'bdrum_f*.wav')], 1.45, 0.8, dies=0.6)
    boom = p.drum(big, [(3 * beat, 0.7), (4 * beat, 0.95)], n, 317)
    clash = m.once(n, s.files(m.METAL + 'Cymbals/clash/*.wav')[0], 4, 0.7, 1.7, 0.9)
    return _finish(_at(drum, -23) + _at(horn, -19.5) + _at(low, -27) + _at(eq(boom, ('low', 1500)), -25) + _at(eq(clash, ('high', 500), ('low', 7500)), -33), 0.2, 2.5, 0.35)


def hero_toys():
    """The head of the march, as a fanfare: it goes up to G and stands there, with a clack of the great jaw."""
    n = count(3.0)
    beat = 0.415
    top = [(0, 1 / 3, 74), (1 / 3, 1 / 3, 74), (2 / 3, 1 / 3, 74), (1, 1, 76), (2, 1, 78), (3, 1.9, 79)]
    under = [(b, l, mi) for b, l, chord in ((0, 1 / 3, (67, 71)), (1 / 3, 1 / 3, (67, 71)), (2 / 3, 1 / 3, (67, 71)), (1, 1, (67, 72)), (2, 1, (69, 74)), (3, 1.9, (71, 74))) for mi in chord]
    notes = [(b * beat, l * beat, mi, 0.86, 'n') for b, l, mi in top] + [(b * beat, l * beat, mi, 0.62, 'n') for b, l, mi in under]
    horn = m.tin_horns(band(), notes, n, 321, dies=1.7)
    low = m.both(band().bone, [(b * beat, 0.3, mi, 0.7, 'n') for b, mi in ((0, 55), (1, 48), (2, 50), (3, 55), (3, 43))], n, 323, early=0.02, release=0.25)
    drum = m.snare([(0, 0.9), (beat / 3, 0.5), (2 * beat / 3, 0.6), (beat, 0.9), (1.5 * beat, 0.45), (1.75 * beat, 0.5), (2 * beat, 0.9), (2.25 * beat, 0.45), (2.5 * beat, 0.55), (2.75 * beat, 0.7), (3 * beat, 1.0)], n, 325)
    bells = p.play(band().bells, [(b * beat, 0.8, mi + 12, 0.7, 'n') for b, l, mi in top[3:]], n, 327, release=0.5, dies=1.4)
    jaw = np.zeros((n, 2))
    for t in (3.02, 3.5):
        s.lay(jaw, s.pan(mixed(0.2, (h.cut(*h.KNOCKS[3], 0.16, 0.62, ('low', 3000)), 0, 0), (block(3, 0.06, 1.2, ('low', 4500)), 0.005, -6)), 0), count(t * beat))
    clash = m.once(n, s.files(m.METAL + 'Cymbals/clash/*.wav')[1], 0, 0.7, 1.7, 0.9)
    clash = np.roll(clash, count(3 * beat), 0)
    x = _at(horn, -19) + _at(low, -26) + _at(drum, -26) + _at(eq(bells, ('low', 7000)), -30) + _at(jaw, -25) + _at(eq(clash, ('high', 500), ('low', 7500)), -34)
    return _finish(x, 0.2, 2.4, 0.45)


def hero_mice():
    """A bassoon on tiptoe, down by half steps, plucked basses beside it; then the squeak of the king."""
    import replies
    n = count(3.0)
    step = 0.185
    tune = [(0, 1, 52, 0.75), (2, 1, 59, 0.70), (3, 1, 58, 0.66), (4, 1, 57, 0.70), (5, 1, 55, 0.66), (6, 1, 54, 0.72), (7, 2.2, 52, 0.85)]
    notes = [(b * step, min(0.16, l * step) if l < 2 else 0.30, mi, v, 'n') for b, l, mi, v in tune]
    wood = m.both(band().bassoon, notes, n, 331, early=0.015, release=0.09) + 0.5 * m.both(band().bassoon, [(t, l, mi - 12, v, st) for t, l, mi, v, st in notes if mi <= 54], n, 333, early=0.015, release=0.1)
    pluck = m.both(band().cello_pizz, [(b * step, 0.5, mi, 0.6, 'n') for b, mi in ((0, 40), (4, 45), (6, 47), (7, 40))], n, 335, release=0.2, dies=0.8)
    pluck += m.both(band().viola_pizz, [(b * step, 0.3, mi, 0.5, 'n') for b in (1, 5) for mi in (64, 67)], n, 337, release=0.15, dies=0.5)
    box = p.chime(partial(h.comb_tone, ring=0.4), [(7 * step, 1, 76, 0.6, 'n'), (7 * step, 1, 79, 0.5, 'n')], n, 339)
    king = np.zeros((n, 2))
    s.lay(king, s.pan(replies.mouse_king(0, True), 0.1), count(9.0 * step))
    return _finish(_at(eq(wood, ('high', 70), ('peak', 550, 0.9, 2)), -20) + _at(pluck, -26) + _at(box, -31) + _at(king, -20.5), 0.2, 2.4, 0.30)


def won():
    """The end of the march's strain by the whole little band, a last fanfare on G, and all the bells."""
    n = count(8.0)
    beat = w.BEAT / SR
    b = band()
    clock = lambda x: x * beat
    run = w.line(w.RUN[39], loud=0.74)
    quick = [(t, min(l, 0.17), mi, v, st) for t, l, mi, v, st in m.timed(run, clock)]
    fan = [(8, 1, (67, 71, 79)), (9, 1 / 3, (67, 71, 74)), (9 + 1 / 3, 1 / 3, (67, 71, 74)), (9 + 2 / 3, 1 / 3, (69, 72, 78)), (10, 2.4, (71, 74, 79))]
    lead = [(6, 0.7, (67, 71, 74))] + fan
    brass = [(t * beat, l * beat, mi, 0.80, 'n') for t, l, chord in lead for mi in chord]
    low = [(t, l, mi, v, st) for t, l, mi, v, st in m.timed(w.line(w.LOW[39], loud=0.70), clock)] + [(t * beat, l * beat, mi, 0.8, 'n') for t, l, mi in ((8, 1, 43), (9, 1, 50), (10, 1.5, 43))]
    x = _at(m.tin_horns(b, brass, n, 341, dies=1.4), -19.5)
    x += _at(m.both(b.violin, quick, n, 343, early=0.02, release=0.1), -21) + _at(m.both(b.clarinet, quick, n, 345, early=0.012, release=0.06), -23)
    x += _at(m.piccolo(b, m.moved(quick, 12, 0.92), n, 347), -25) + _at(m.both(b.bassoon, [(t, min(l, 0.3), mi, v, st) for t, l, mi, v, st in low], n, 349, early=0.015, release=0.1), -24)
    x += _at(m.both(b.bass_pizz, m.moved(low, -12), n, 351, release=0.2, dies=0.9), -26)
    strokes = [(t * beat, v) for t, v in w.steps(w.SNARE_RUN[0], 1) + w.steps(w.SNARE_RUN[1], 2)] + [(t * beat, v) for t, v in ((8, 0.9), (8.5, 0.4), (8.75, 0.5), (9, 0.8), (9 + 1 / 3, 0.6), (9 + 2 / 3, 0.7), (10, 1.0))]
    strokes += [(10 * beat + 0.055 * j, 0.60 - 0.03 * j) for j in range(1, 15)]
    x += _at(m.snare(strokes, n, 353), -25)
    big = p.Drum([(1.0, m.BASS + 'bdrum_f*.wav')], 1.45, 0.8, dies=0.6)
    x += _at(eq(p.drum(big, [(t * beat, v) for t, v in ((0, 0.8), (2, 0.6), (4, 0.8), (6, 0.8), (8, 0.8), (10, 1.0))], n, 355), ('low', 1500)), -25)
    # bells: with the tune, then a peal over the last chord
    peal = [(10 * beat + 0.115 * j, 1.5, mi, 0.75 - 0.02 * j, 'n') for j, mi in enumerate((91, 86, 83, 79, 91, 86, 83, 79, 91, 86, 83, 79))]
    top = [(t, 0.4, mi, 0.62, st) for t, l, mi, v, st in m.moved(quick, 12) if l > 0.16 and mi < 100] + [(t * beat, 1.0, 91, 0.75, 'n') for t in (8, 10)]
    x += _at(eq(p.play(b.bells, top + peal, n, 357, release=0.6, dies=2.2), ('low', 7500)), -25)
    x += _at(p.chime(partial(h.comb_tone, ring=0.9), [(10 * beat + 0.02, 2, mi, 0.8, 'n') for mi in (79, 83, 86, 91)], n, 359), -29)
    clash = m.once(n, s.files(m.METAL + 'Cymbals/clash/*.wav')[0], 0, 0.7, 1.6, 1.4)
    x += _at(eq(clash + np.roll(clash, count(10 * beat), 0), ('high', 500), ('low', 7500)), -32)
    return _finish(x, 0.22, 6.0, 1.1)


def lost():
    """A music box that plays the head of the march in G minor and runs down: slower and slower, never lower, and the last note does not
    come."""
    n = count(7.0)
    tune = [('D5', 'G4 Bb4', 1), ('D5', '', 1 / 3), ('D5', '', 1 / 3), ('D5', '', 1 / 3), ('Eb5', 'G4 C5', 1), ('Eb5', '', 1), ('F5', 'A4 C5', 1), ('D5', 'F#4 A4', 1)]
    comb = partial(h.comb_tone, ring=0.85)
    notes, beat = [], 0.0
    # each beat takes longer than the one before, more and more
    pace = lambda b: 0.42 + 0.020 * b ** 2.25
    clock = [0.02]
    for j in range(1, 6 * 48 + 1):
        clock.append(clock[-1] + pace(j / 48) / 48)
    where = lambda b: clock[min(int(round(b * 48)), len(clock) - 1)]
    for name, under, long in tune:
        soft = 0.80 - 0.045 * beat
        notes.append((where(beat), 1, s.note(name) + 12, soft, 'n'))
        notes += [(where(beat) + 0.008 * (j + 1), 1, s.note(q) + 12, soft - 0.22, 'n') for j, q in enumerate(under.split())]
        beat += long
    x = _at(p.chime(comb, notes, n, 361, 0.002), -19.5)
    # the works, heard more as the music thins
    works = np.zeros((n, 2))
    b = 0.0
    j = 0
    while b < 5.95:
        s.lay(works, s.pan(h.pawl(j, 0.05, 0.62), -0.15), count(where(b)), 0.35 + 0.65 * b / 6)
        b += 0.25
        j += 1
    s.lay(works, s.pan(mixed(0.12, (h.pawl(3, 0.06, 0.42), 0, 0), (block(8, 0.10, 0.9, ('low', 1500)), 0, -4)), 0), count(where(5.99) + 0.10), 1.6)
    x += _at(works, -31)
    return _finish(x, 0.25, 5.8, 1.0)
