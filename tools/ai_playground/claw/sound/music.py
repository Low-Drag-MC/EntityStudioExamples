"""The music: `music` and `music_big_loop`. See score.py for the notes, players.py for who plays them.

Every loop is a ring: tails that run past the end are laid over its beginning, and rooms, filters and compressors go round it, so it has
no join.
"""
import numpy as np

import players as p
import score as w
import sound as s
from sound import SR, count, db

ROOM = dict(seed=171, t60=1.15, size=1.0, bright=4800, early=0.5, before=0.012)
BIG_ROOM = dict(seed=172, t60=0.85, size=0.9, bright=5200, early=0.6, before=0.009)


def timed(notes, clock, most=None):
    """From beats to seconds; `most` makes every note short."""
    out = []
    for beat, long, midi, loud in notes:
        length = clock(beat + long) - clock(beat)
        out.append((clock(beat), min(length, most or length), midi, loud))
    return sorted(out)


def drums(d, band, hits, n, seed, levels):
    """Puts the pieces of the kit in their places; `levels` are (loudness, side, room) of each."""
    for piece, x in p.drum(band.kit, hits, n, seed).items():
        loud, side, wet, *steps = levels[piece]
        d.put(piece, x, loud, side, wet, *steps)


def music(desk=False):
    """Late in the evening: electric piano, round bass, a kit played softly, a vibraphone."""
    n, band, at = w.N, p.Band(), w.seconds
    d = p.Desk(n, ROOM)
    long = n / SR
    # the piano sways from left to right about five times a second, and a second one stands a little behind it
    keys = p.play(band.keys, timed(w.comps(), at), n, 1, release=0.16, dark=3, loose=0.010)
    keys = p.tremolo(p.chorus(keys, round(long * 0.55), 0.0016, 0.012, 0.45), round(long * 4.8), 0.24, 1.0)
    d.put('keys', keys, -23.0, 0.0, 0.22, ('high', 130), ('peak', 420, 0.8, -2), ('highshelf', 2800, 0.7, 2))
    tune = p.play(band.keys, timed(w.led(), at), n, 2, release=0.25, dark=2, loose=0.008)
    d.put('tune', p.tremolo(p.chorus(tune, round(long * 0.55), 0.0014, 0.012, 0.35), round(long * 4.8), 0.18, 1.0), -21.5, 0.0, 0.28, ('high', 200), ('highshelf', 2800, 0.7, 2))
    # the vibraphone, its motor on
    vibes = p.play(band.vibes, [(t, l + 0.55, m, v) for t, l, m, v in timed(w.theme(), at)], n, 3, release=0.7, dark=4, loose=0.008)
    d.put('vibes', p.tremolo(vibes, round(long * 3.9), 0.22, 0.25), -21.5, 0.10, 0.34, ('high', 220), ('highshelf', 3500, 0.7, 1.5))
    sung = p.lead(timed(w.sung(), at), n, 5)
    d.put('lead', p.chorus(sung, round(long * 0.7), 0.0018, 0.013, 0.5), -21.8, -0.08, 0.36, ('high', 250), ('low', 5200, 0.7))
    # the string machine far behind: from B on
    pad = p.strings(timed(w.held(w.SONG, 17, 24, 0.50, 12) + w.held(w.SONG, 25, 32, 0.62) + w.held(w.SONG, 33, 40, 0.40, 12), at), n, 7)
    d.put('strings', pad, -31.0, 0.0, 0.40, ('high', 260), ('highshelf', 2500, 0.7, -3))
    chops = p.guitar(band.guitar, timed(w.chops(9, 24) + w.chops(33, 40), at), n, 9)
    d.put('guitar', p.chorus(np.stack([chops, chops], 1), round(long * 0.8), 0.0014, 0.010, 0.4), -32.5, 0.45, 0.25, ('high', 300))
    d.put('bass', p.bass(band.bass, timed(w.low(), at), n, 11, 950), -21.5, 0.0, 0.02, ('high', 36), ('peak', 95, 0.9, 1.5))
    drums(d, band, [(at(b), piece, v) for b, piece, v in w.beats()], n, 13, {
        'kick': (-25.5, 0, 0.05, ('high', 38), ('low', 3500)), 'snare': (-31.0, 0.03, 0.30, ('high', 120), ('highshelf', 5000, 0.7, -4)), 'stick': (-28.8, 0.03, 0.35, ('low', 6500)),
        'hat': (-33.5, 0.28, 0.12, ('high', 500), ('low', 12000)), 'open': (-38.0, 0.28, 0.15, ('high', 500), ('low', 10000)), 'pedal': (-44.0, 0.28, 0.2, ('low', 9000)),
        'ride': (-41.5, -0.35, 0.25, ('high', 300), ('low', 9000)), 'high': (-41.0, 0.25, 0.3, ('low', 4000)), 'low': (-39.5, -0.25, 0.3, ('low', 3500)),
        'crash': (-41.0, -0.3, 0.3, ('high', 300), ('low', 8500)), 'shaker': (-36.5, -0.40, 0.15, ('low', 11000)), 'shaken': (-41.0, -0.40, 0.15, ('low', 11000))})
    if desk:
        return d
    return d.finish(-18.0, ('peak', 260, 0.7, -2.0), ('highshelf', 3000, 0.6, 2.0), press=(-22, 1.8), top=-3.0)


def music_big_loop(desk=False):
    """The same band, wide awake: its theme at 120, octaves in the bass, the piano on the off-beats."""
    n, band, at = w.BIG_N, p.Band(), w.quick
    d = p.Desk(n, BIG_ROOM)
    long = n / SR
    keys = p.play(band.keys, timed(w.big_comps(), at), n, 21, release=0.07, dark=4, loose=0.005)
    d.put('keys', p.tremolo(p.chorus(keys, round(long * 0.6), 0.0016, 0.012, 0.45), round(long * 6), 0.12, 1.0), -23.0, -0.10, 0.20, ('high', 170), ('highshelf', 2800, 0.7, 2))
    tune = timed(w.big_theme(), at)
    vibes = p.play(band.vibes, [(t, l + 0.35, m, v) for t, l, m, v in tune], n, 23, release=0.5, dark=3, loose=0.005)
    d.put('vibes', p.tremolo(vibes, round(long * 5.5), 0.15, 0.25), -22.0, 0.12, 0.28, ('high', 230), ('highshelf', 5500, 0.7, -1))
    sung = p.lead(timed(w.big_sung(), at), n, 25, 0.12, 1900, 0.014, 0.10)
    d.put('lead', p.chorus(sung, round(long * 0.8), 0.0018, 0.013, 0.5), -27.0, -0.10, 0.30, ('high', 260), ('low', 5000, 0.7))
    pad = p.strings(timed([(b, l, m, v) for b, l, m, v in w.held(w.BIG, 1, 32, 0.5, 12)], at), n, 27, 2600, 0.08, 0.20, 0.5)
    d.put('strings', pad, -29.0, 0.0, 0.32, ('high', 300), ('highshelf', 3000, 0.7, -2), arc=((0, -3), (0.24, -3), (0.26, 0), (0.5, 0), (0.74, 3), (0.76, 0), (1, 0)))
    chops = p.guitar(band.guitar, timed(w.big_chops(), at), n, 29)
    d.put('guitar', p.chorus(np.stack([chops, chops], 1), round(long * 0.9), 0.0012, 0.009, 0.35), -30.0, 0.42, 0.16, ('high', 320))
    d.put('bass', p.bass(band.bass, timed(w.big_low(), at), n, 31, 1300, 0.7), -20.5, 0.0, 0.02, ('high', 38), ('peak', 100, 0.9, 1.5))
    drums(d, band, [(at(b), piece, v) for b, piece, v in w.big_beats()], n, 33, {
        'kick': (-25.5, 0, 0.04, ('high', 40), ('low', 4500)), 'snare': (-30.0, 0.03, 0.22, ('high', 130), ('highshelf', 5000, 0.7, -3)),
        'hat': (-32.5, 0.28, 0.08, ('high', 500), ('low', 11000)), 'open': (-31.5, 0.28, 0.08, ('high', 500), ('low', 10500)), 'tambourine': (-39.0, -0.4, 0.15, ('low', 10000)),
        'high': (-38.0, 0.25, 0.25, ('low', 4500)), 'low': (-37.0, -0.25, 0.25, ('low', 4000)), 'crash': (-37.0, -0.3, 0.25, ('high', 300), ('low', 9500)),
        'shaker': (-35.5, -0.40, 0.10, ('low', 10000)), 'shaken': (-40.0, -0.40, 0.10, ('low', 10000))})
    if desk:
        return d
    return d.finish(-17.0, ('peak', 260, 0.7, -2.0), ('highshelf', 3000, 0.6, 1.5), press=(-20, 2.2), top=-3.0)
