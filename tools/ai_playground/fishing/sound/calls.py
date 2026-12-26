"""What the band says to it: a fish aboard, a new one, a record, a boat lost, a voyage done. All in D, like the music; the head of the tune
(F sharp, E, A) is in every one of them.
"""
import numpy as np

import players as p
import sound as s
from old import stereo
from sound import SR, count, db, eq, fall
from things import bottle, bubbles, cut, drop, knock, mixed, spaced
import boat

ROOM = dict(seed=175, t60=1.5, size=1.3, bright=4200, early=0.5, before=0.014)
_BAND = []


def band():
    if not _BAND:
        _BAND.append(p.Band())
    return _BAND[0]


# when the notes of the phrase come, in catch as in new_kind: so both may be played at once
FIRST, STEP = 0.40, 0.125
PHRASES = (('F#4', 'E4', 'A4', 'D5'), ('F#4', 'E4', 'A4', 'F#5'))


def phrase(v, loud=0.85, last=0.62, chord=('F#4', 'A4')):
    """(second, note, length, velocity): short, short, longer, and there it is."""
    a, b, c, d = PHRASES[v]
    return [(FIRST, a, 0.105, 0.72 * loud), (FIRST + STEP, b, 0.105, 0.66 * loud), (FIRST + 2 * STEP, c, 0.19, 0.85 * loud), (FIRST + 3.75 * STEP, d, last, loud)] + \
        [(FIRST + 3.75 * STEP, q, last - 0.03, 0.42 * loud) for q in chord]


def even(x):
    """At -20 LUFS, so that the numbers of a mix mean something."""
    return x * db(-20 - s.moment(x))


def squeezed(seconds, notes, seed, **more):
    # nothing before the beginning: the notes begin on their second, not before it
    more = {'early': 0.0, **more}
    return p.shot(seconds, p.squeeze, band().concertina, notes, seed, **{**dict(attack=0.016, release=0.06, soft=0.30, keys=0.9, air=0.8, swell=0.10, sharp=0.25), **more})


def in_room(x, wet=-15, seconds=None):
    """In the same hall as the music."""
    x = spaced(x, seconds) if seconds else x
    h = s.room(**ROOM)
    if x.ndim == 1:
        return x + db(wet) * s.convolve(eq(x, ('high', 200)), h[:, 0])
    return x + db(wet) * s.convolve(eq(x, ('high', 200)), h)


def catch(v):
    """Swung aboard: it leaves the water, it lands on the planks, and the concertina is glad."""
    rng = np.random.default_rng(800 + v)
    out = cut(*((406665, 0.562), (406668, 0.640))[v], 0.45, 0.9, ('high', 180), dies=0.7, still=True, seek=0.02)
    drips = bubbles(0.6, rng, 14, 700, 2600, ((0, 0.6), (0.5, 1), (1, 0.4)))
    planks = cut(103998, (0.45, 1.15)[v], 0.18, 0.66, ('low', 2200), dies=0.18)
    fish = boat.flops(v)
    again = boat.flops(v + 2)
    wet = bottle(mixed(1.2, (out, 0, 0), (drips, 0.10, -14)), -13)
    notes = squeezed(1.7, phrase(v), 805 + v).mean(1)
    x = mixed(1.7, (even(wet), 0, -3.5), (even(fish), 0.20, -4), (planks, 0.20, -12), (even(again), 0.335, -11), (even(notes), 0, 1.5))
    return s.fade(in_room(x, -19), 0, 0.18)


def new_kind():
    """One that wasn't in the album: a run of the harp into the same phrase, with everybody."""
    lead = p.shot(2.7, p.play, band().harp, [(0.045 * k, q, 1.6, 0.42 + 0.045 * k) for k, q in enumerate('A3 D4 E4 F#4 A4 B4 D5 E5'.split())] +
                  [(FIRST + 3.75 * STEP + 0.04 * k, q, 1.7, 0.75 - 0.03 * k) for k, q in enumerate('D3 A3 D4 F#4 A4 D5 F#5 A5'.split())], 811, release=0.6, spread=0.2)
    tune = squeezed(2.7, phrase(0, 0.90, 1.10, ('F#4', 'A4', 'D4')) + [(FIRST + 3.75 * STEP, 'F#5', 1.05, 0.5)], 812)
    strum = p.shot(2.7, p.play, band().guitar, [(FIRST + 0.012 * k, q, 0.35, 0.6) for k, q in enumerate(('A2', 'E3', 'G3', 'C#4'))] + [(FIRST + 3.75 * STEP + 0.014 * k, q, 1.5, 0.8) for k, q in enumerate(('D3', 'A3', 'D4', 'F#4'))], 813, release=0.5)
    low = p.shot(2.7, p.play, band().pizz, [(FIRST, 'A1', 0.4, 0.7), (FIRST + 3.75 * STEP, 'D2', 1.2, 0.85)], 814, release=0.3)
    # the glockenspiel: the phrase two octaves up, and three drops behind it
    bells = p.shot(2.7, p.play, band().bells, [(t, s_up(q), 1.6, 0.75 * loud) for t, q, _, loud in phrase(0)[:4]] +
                   [(FIRST + 3.75 * STEP + 0.36 + 0.13 * k, q, 1.5, 0.52 - 0.05 * k) for k, q in enumerate(('A5', 'B5', 'F#6'))], 815, release=0.8, dark=3)
    glass = p.shot(2.7, p.stroke, band().glasses, [(FIRST + 3.4 * STEP, 'D6', 1.2, 0.5), (FIRST + 3.4 * STEP, 'A5', 1.2, 0.5)], 816, attack=0.25, release=0.7)
    x = mixed(2.7, (even(lead.mean(1)), 0, -3), (even(tune.mean(1)), 0, 0), (even(strum.mean(1)), 0, -5), (even(low.mean(1)), 0, -5), (even(bells.mean(1)), 0, -6), (even(glass.mean(1)), 0, -13))
    return s.fade(in_room(x, -16), 0, 0.5)


def s_up(name):
    """Two octaves up; what the glockenspiel hasn't, one."""
    return name[:-1] + str(int(name[-1]) + (2 if int(name[-1]) < 5 else 1))


def record():
    """Heavier than any before of its kind: three notes on top."""
    rows = [(0.0, 'A5', 0.9, 0.62), (0.115, 'D6', 0.9, 0.70), (0.230, 'F#6', 1.0, 0.85)]
    bells = p.shot(1.25, p.play, band().bells, rows, 821, release=0.4, dark=2, loose=0, attack=0.0004)
    bells = eq(bells, ('highshelf', 4500, 0.7, -8))
    harp = p.shot(1.25, p.play, band().harp, [(t, q[:-1] + str(int(q[-1]) - 1), 0.9, v) for t, q, _, v in rows], 822, release=0.4, loose=0)
    tune = squeezed(1.25, [(0.0, 'A4', 0.095, 0.55), (0.115, 'D5', 0.095, 0.6), (0.230, 'F#5', 0.38, 0.7), (0.230, 'A4', 0.36, 0.4)], 823, loose=0, attack=0.008, keys=0.4)
    x = mixed(1.25, (even(bells.mean(1)), 0, 0), (even(harp.mean(1)), 0, -5), (even(tune.mean(1)), 0, -5))
    return s.fade(in_room(x, -17), 0, 0.35)


def broke():
    """The boat is lost. Nobody laughs: a chord that was sad is not sad any more."""
    long = 3.6
    guitar = p.shot(long, p.play, band().guitar, [(0.10 * k, q, 1.15 - 0.1 * k, 0.62 - 0.05 * k) for k, q in enumerate(('G2', 'D3', 'Bb3', 'E4'))] +
                    [(1.30 + 0.13 * k, q, 2.0, 0.60 - 0.05 * k) for k, q in enumerate(('D3', 'A3', 'D4', 'F#4', 'A4'))], 831, release=0.8, dark=6)
    tune = p.shot(long, p.squeeze, band().concertina, [(0.0, 'E4', 0.62, 0.60), (0.66, 'D4', 0.55, 0.52), (1.30, 'F#4', 1.55, 0.56), (0.0, 'Bb3', 1.18, 0.36), (1.30, 'A3', 1.5, 0.36)], 832, early=0, attack=0.05, release=0.25, soft=0.8, keys=0.2)
    glass = p.shot(long, p.stroke, band().glasses, [(0.35, 'D5', 0.9, 0.4), (1.45, 'A5', 1.4, 0.5), (1.45, 'F#5', 1.4, 0.45)], 833, attack=0.35, release=1.0)
    low = p.shot(long, p.sing, band().bow, [(0.0, 'G1', 1.2, 0.45), (1.25, 'D2', 1.7, 0.45)], 834, attack=0.12, release=0.6)
    x = stereo(long, (even(guitar), 0, -3), (even(s.width(tune, 0.45)), 0, -1), (even(glass), 0, -11), (even(low), 0, -9))
    return s.fade(in_room(x, -13), 0.0005, 0.7)


def won():
    """The voyage is done: the last bars of the tune, home at last."""
    long, a, b = 5.6, 0.86, 1.78
    tune = p.shot(long, p.squeeze, band().concertina, [(0, 'B4', 0.55, 0.74), (0.58, 'A4', 0.26, 0.62), (a, 'C#5', 0.27, 0.70), (a + 0.30, 'D5', 0.27, 0.72), (a + 0.60, 'E5', 0.29, 0.78), (b, 'D5', 2.3, 0.82),
                                                    (0, 'G4', 0.80, 0.45), (0, 'D4', 0.80, 0.42), (a, 'G4', 0.88, 0.45), (a, 'E4', 0.88, 0.42), (b, 'A4', 2.25, 0.48), (b, 'F#4', 2.25, 0.46)], 841, early=0, attack=0.025, release=0.22, soft=0.55, keys=0.5)
    guitar = p.shot(long, p.play, band().guitar, [(0.014 * k, q, 0.8, 0.72) for k, q in enumerate(('G2', 'D3', 'B3', 'D4'))] + [(a + 0.014 * k, q, 0.85, 0.72) for k, q in enumerate(('A2', 'E3', 'G3', 'C#4'))] +
                    [(b + 0.022 * k, q, 3.0, 0.82) for k, q in enumerate(('D3', 'A3', 'D4', 'F#4'))], 842, release=0.9)
    harp = p.shot(long, p.play, band().harp, [(b - 0.36 + 0.045 * k, q, 3.0, 0.45 + 0.03 * k) for k, q in enumerate('D3 E3 F#3 A3 B3 D4 E4 F#4 A4 B4 D5 F#5 A5'.split())], 843, release=1.0, spread=0.5)
    bells = p.shot(long, p.play, band().bells, [(0, 'B5', 1.5, 0.5), (a, 'C#6', 0.8, 0.45), (a + 0.60, 'E6', 0.8, 0.5), (b, 'D6', 2.5, 0.75), (b + 0.45, 'F#5', 2.0, 0.42), (b + 0.68, 'A5', 2.0, 0.42), (b + 0.91, 'D6', 2.0, 0.45), (b + 1.36, 'F#6', 2.0, 0.42)], 844,
                    release=1.0, dark=3)
    parts = {
        'violins': [(0, 'D5', 0.86, 0.45), (a, 'E5', 0.92, 0.5), (b, 'F#5', 2.6, 0.62), (b, 'D5', 2.6, 0.55)], 'cellos': [(0, 'G2', 0.86, 0.5), (0, 'B3', 0.86, 0.42), (a, 'A2', 0.92, 0.55), (a, 'G3', 0.92, 0.45), (b, 'D3', 2.6, 0.65), (b, 'A3', 2.6, 0.55)],
        'horn': [(0, 'D4', 0.86, 0.45), (a, 'C#4', 0.92, 0.5), (b, 'A3', 2.5, 0.60)]}
    held = [p.shot(long, p.sing, getattr(band(), name), notes, 845 + k, attack=0.10, release=0.8, early=0.03, swell=0.3) for k, (name, notes) in enumerate(parts.items())]
    low = p.shot(long, p.play, band().pizz, [(0, 'G1', 0.8, 0.75), (a, 'A1', 0.85, 0.75), (b, 'D2', 2.2, 0.85)], 848, release=0.5)
    glass = p.shot(long, p.stroke, band().glasses, [(b, 'A5', 2.6, 0.5), (b + 0.1, 'D6', 2.4, 0.45)], 849, attack=0.5, release=1.0)
    x = stereo(long, (even(s.width(tune, 0.45)), 0, 0), (even(guitar), 0, -5), (even(harp), 0, -6), (even(bells), 0, -10), (even(held[0]), 0, -9), (even(held[1]), 0, -8), (even(held[2]), 0, -10), (even(low), 0, -7), (even(glass), 0, -14))
    return s.fade(in_room(x, -13), 0.0005, 1.2)
