"""The music: `music`, `music_storm`, `music_dawn`, and the chord of the dawn that leads into the last. See score.py for the notes, players.py
for who plays them.

Every loop is a ring: tails that run past the end are laid over its beginning, and rooms, filters and compressors go round it, so it has
no join.
"""
import numpy as np

import players as p
import score as w
import sound as s
from sound import SR, count, db

# a hall of glass, but one with water in it: its highs are gone before its lows
ROOM = dict(seed=171, t60=2.1, size=1.6, bright=3600, early=0.4, before=0.020)
STORM_ROOM = dict(seed=172, t60=1.3, size=1.3, bright=4200, early=0.5, before=0.014)


def timed(notes, clock):
    """From beats to seconds."""
    return sorted(((clock(q[0]), clock(q[0] + q[1]) - clock(q[0]), *q[2:]) for q in notes), key=lambda q: q[:3])


def music(desk=False):
    """The lullaby: a concertina, a guitar, a harp, now and then a double bass, and glasses from far off."""
    n, band, at = w.N, p.Band(), w.seconds
    d = p.Desk(n, ROOM)
    d.put('concertina', p.squeeze(band.concertina, timed(w.sings(), at), n, 1, attack=0.060, release=0.11, soft=0.75, keys=0.35), -23.0, 0.10, 0.30, wide=0.45)
    d.put('under', p.squeeze(band.concertina, timed(w.under(), at), n, 2, attack=0.10, release=0.14, soft=0.95, keys=0.2), -30.0, 0.10, 0.30, wide=0.45)
    d.put('guitar', p.play(band.guitar, timed(w.guitar(), at), n, 3, release=0.35, dark=5, loose=0.012), -26.5, -0.28, 0.24, ('high', 70), ('highshelf', 4000, 0.7, -2))
    d.put('harp', p.play(band.harp, timed(w.harp(), at), n, 4, release=0.9, dark=4, loose=0.010, spread=0.35), -25.5, 0.28, 0.36, ('high', 90))
    d.put('glass', p.stroke(band.glasses, timed(w.glass(), at), n, 5), -31.5, -0.12, 0.9)
    d.put('bass', p.play(band.pizz, timed(w.bass(), at), n, 6, release=0.25, dark=4, loose=0.010), -27.5, 0.0, 0.10, ('low', 2500), ('peak', 90, 0.9, 1.5), wide=0.3)
    d.put('bow', p.sing(band.bow, timed(w.bowed(), at), n, 7, attack=0.35, release=0.6, early=0.10, dark=4), -31.0, 0.05, 0.25, ('low', 1500), wide=0.3)
    if desk:
        return d
    return d.finish(-20.0, ('peak', 250, 0.7, -2.0), ('highshelf', 2000, 0.6, 3.5), press=(-20, 1.6), top=-4.0)


def music_storm(desk=False):
    """The same tune with the wind in its teeth."""
    n, band, at = w.STORM_N, p.Band(), w.quick
    d = p.Desk(n, STORM_ROOM)
    cellos, violas = w.gallop()
    d.put('cellos', p.play(band.cellos_short, timed(cellos, at), n, 21, release=0.10, dark=5, loose=0.008), -24.0, 0.22, 0.20, ('high', 55))
    d.put('violas', p.play(band.violas_short, timed(violas, at), n, 22, release=0.10, dark=5, loose=0.008), -28.0, -0.25, 0.24, ('high', 110))
    d.put('bass', p.play(band.bass_short, timed(w.storm_bass(), at), n, 23, release=0.12, dark=3, loose=0.006), -25.0, 0.10, 0.12, ('low', 3500), wide=0.4)
    d.put('low', p.sing(band.cellos, timed(w.storm_low(), at), n, 24, attack=0.05, release=0.10, early=0.05, swell=0.1), -21.5, 0.15, 0.24)
    d.put('concertina', p.squeeze(band.concertina, timed(w.storm_sings(), at), n, 25, attack=0.018, release=0.05, soft=0.35, air=1.6, keys=0.8, swell=0.12, sharp=0.30), -21.5, -0.05, 0.20, wide=0.45)
    d.put('horn', p.sing(band.horn, timed(w.storm_horn(), at), n, 26, attack=0.07, release=0.25, swell=0.2), -24.0, -0.18, 0.45, ('peak', 500, 0.8, 1.5))
    held, shaking = w.storm_high()
    d.put('violins', p.sing(band.violins, timed(held, at), n, 27, attack=0.05, release=0.12, early=0.06, swell=0.1), -25.0, -0.30, 0.30, ('highshelf', 5000, 0.7, -2))
    d.put('shaking', p.trembled(band.violins_tremble, timed(shaking, at), n, 28), -29.0, -0.30, 0.35, ('highshelf', 5000, 0.7, -2))
    d.put('creeps', p.trembled(band.cellos_tremble, timed(w.storm_creeps(), at), n, 29), -26.0, 0.20, 0.35)
    beats = w.storm_beats()
    d.put('drum', p.drum(band.drum_low, [(at(b), v) for b, who, v in beats if who == 'low'], n, 30), -23.5, 0.0, 0.18, ('high', 40), ('peak', 75, 0.9, 2))
    d.put('edge', p.drum(band.drum_edge, [(at(b), v) for b, who, v in beats if who == 'edge'], n, 31), -31.0, 0.12, 0.22, ('high', 120))
    if desk:
        return d
    return d.finish(-17.0, ('peak', 260, 0.7, -2.0), ('highshelf', 2000, 0.6, 2.5), press=(-20, 2.0), top=-3.0)


def music_dawn(desk=False):
    """Everybody, softly, and home."""
    n, band, at = w.DAWN_N, p.Band(), w.seconds
    d = p.Desk(n, ROOM)
    d.put('concertina', p.squeeze(band.concertina, timed(w.dawn_sings(), at), n, 41, attack=0.055, release=0.10, soft=0.70, keys=0.3), -23.0, 0.06, 0.28, wide=0.45)
    d.put('under', p.squeeze(band.concertina, timed(w.dawn_under(), at), n, 42, attack=0.10, release=0.14, soft=0.95, keys=0.2), -30.0, 0.06, 0.28, wide=0.45)
    d.put('guitar', p.play(band.guitar, timed(w.dawn_guitar(), at), n, 43, release=0.35, dark=5, loose=0.012), -26.5, -0.30, 0.22, ('high', 70), ('highshelf', 4000, 0.7, -2))
    d.put('harp', p.play(band.harp, timed(w.dawn_harp(), at), n, 44, release=0.9, dark=4, loose=0.010, spread=0.35), -26.0, 0.30, 0.34, ('high', 90))
    d.put('glass', p.stroke(band.glasses, timed(w.dawn_glass(), at), n, 45), -32.0, -0.10, 0.8)
    d.put('bells', p.play(band.bells, timed(w.dawn_bells(), at), n, 46, release=0.8, dark=6, loose=0.008), -35.0, 0.22, 0.6, ('low', 7000))
    d.put('bass', p.play(band.pizz, timed(w.dawn_bass(), at), n, 47, release=0.25, dark=4, loose=0.010), -26.5, 0.0, 0.10, ('low', 2500), ('peak', 90, 0.9, 1.5), wide=0.3)
    for name, notes, loud, side in zip(('violins', 'violas', 'cellos'), w.dawn_strings(), (-27.0, -29.0, -27.5), (-0.32, 0.12, 0.30)):
        d.put(name, p.sing(getattr(band, name), timed(notes, at), n, 48 + ord(name[1]) + ord(name[0]), attack=0.20, release=0.40, early=0.10, dark=4), loud, side, 0.40, ('highshelf', 4000, 0.7, -2))
    d.put('horn', p.sing(band.horn, timed(w.dawn_horn(), at), n, 54, attack=0.14, release=0.40, early=0.08, dark=3), -29.5, -0.20, 0.55)
    if desk:
        return d
    return d.finish(-19.0, ('peak', 250, 0.7, -2.0), ('highshelf', 2000, 0.6, 2.5), press=(-20, 1.6), top=-3.5)


def dawn(v=0):
    """The chord that opens like a window: three bars of the lullaby, whose third holds until after the first bar of `music_dawn`."""
    band, notes = p.Band(), w.opens()
    long = count(9.0)
    # everything lies in a ring so long that nothing comes round
    n = long + count(8)
    d = p.Desk(n, ROOM)
    d.put('glasses', p.stroke(band.glasses, notes['glasses'], n, 61, attack=0.45, release=1.6), -29.0, -0.05, 0.8)
    d.put('harp', p.play(band.harp, notes['harp'], n, 62, release=1.0, dark=4, spread=0.5), -28.0, 0.10, 0.5, ('high', 90))
    for name, loud, side in (('cellos', -27.0, 0.28), ('violas', -29.0, 0.10), ('violins', -28.0, -0.30), ('bow', -30.0, 0.05), ('horn', -29.5, -0.18)):
        d.put(name, p.sing(getattr(band, name), notes[name], n, 63 + len(name) + ord(name[0]), attack=0.7, release=1.4, early=0.12, swell=0.35, dark=5), loud, side, 0.5, ('highshelf', 4000, 0.7, -2))
    d.put('concertina', p.squeeze(band.concertina, notes['concertina'], n, 68, attack=0.35, release=0.9, soft=0.95, keys=0), -33.0, 0.06, 0.4, wide=0.45)
    x = (d.dry + s.convolve(s.eq(d.wet, ('high', 180)), s.room(**ROOM)))[:long]
    # the light comes in from the left and goes over all of it
    t = np.arange(long) / SR
    open_ = np.interp(t, (0, 3.6, 5.2), (0.25, 0.6, 1.0))[:, None]
    low = s.eq(x, ('low', 1500, 0.6))
    x = s.eq(low * (1 - open_) + x * open_, ('high', 35))
    # it gives way to the music, whose first note stands at 6.75 s
    gone = 1 - s.ease((t - 6.6) / 2.4)
    return s.fade(s.width(x, 0.9) * gone[:, None], 0.05, 0.3)
