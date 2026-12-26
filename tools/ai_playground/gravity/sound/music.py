"""The music: three stems of exactly the same length that the game starts together and fades. See score.py for the notes.

Every stem is a ring: tails that run past the end are laid over its beginning, and rooms, filters and compressors go round it, so
the loop has no join.
"""
import numpy as np

import china as c
import players as p
import score as w
import sound as s
from score import N
from sound import SR, count, db

STEMS = ('music_calm', 'music_fight', 'music_danger')
ROOM = dict(seed=132, t60=1.05, size=1.5, bright=5200, early=0.7, before=0.012)


def timed(notes):
    """From beats to seconds."""
    out = []
    for beat, long, midi, loud, style in notes:
        t = w.seconds(beat)
        out.append((t, w.seconds(beat + long) - t, midi, loud, style))
    return sorted(out)


def put(out, x, gain, where=0.0, wet=0.0):
    """Adds a part to the dry sum and to what is sent into the room."""
    if x.ndim == 1:
        x = s.pan(x, where)
    elif where:
        x = x * np.array([1 - max(where, 0), 1 + min(where, 0)])
    x = x * db(gain)
    out['dry'] += x
    out['room'] += x * wet


def start():
    return {'dry': np.zeros((N, 2)), 'room': np.zeros((N, 2))}


def even(x, loud=-20.0):
    """A part at a known loudness, so that the numbers of the mix mean something."""
    return x * db(loud - s.loudness(x))


def finish(out, loud, tone=(), press=(-20, 2.2), top=-3.0):
    """The room, a hand on the loud moments, the loudness."""
    x = out['dry'] + s.ring_convolve(s.ring_eq(out['room'], ('high', 220)), s.room(**ROOM))
    x = s.ring_eq(x, ('high', 30), *tone)
    x = x * db(-20 - s.loudness(x))
    x = p.ring(lambda y: s.press(y, press[0], press[1], 0.012, 0.16), x)
    # what is left of single peaks is rounded off
    for _ in range(3):
        x = x * db(loud - s.loudness(x))
        x = p.ring(lambda y: y * s.ceiling(y, db(top))[:, None], x)
    return x


def wider(x, hz, more):
    """More of what differs between the sides, but only above hz."""
    side = s.ring_eq((x[:, 0] - x[:, 1]) / 2, ('high', hz)) * more
    return x + np.stack([side, -side], 1)


def clinks(seed):
    """The china in the band: cups and plates that are small percussion. By name: short sounds, stereo later."""
    rng = np.random.default_rng(seed)
    cup, saucer, lid = c.bank('teacup'), c.bank('saucer'), c.bank('small_lid', 'lid')
    out = {}
    for name, hz, where in (('ting', 1760, 0.45), ('tang', 1318.5, 0.35), ('tong', 1046.5, 0.25)):
        ring = c.struck('cup', hz, 0.5, 0.7, rng, 0.5)
        real = cup[len(out) % len(cup)]
        out[name] = s.pan(s.lay(0.55 * s.level(ring), real[:len(ring)], 0, 0.45), where)
    out['plate'] = s.pan(saucer[3][:count(0.25)], -0.45)
    out['lid'] = s.pan(lid[1][:count(0.3)], -0.3)
    return out


def tap(kit, hits, seed):
    """Plays (beat, name, velocity) with a table of ready sounds."""
    rng = np.random.default_rng(seed)
    out = np.zeros((N, 2))
    for beat, name, loud in hits:
        x = kit[name]
        ratio = rng.uniform(0.985, 1.015)
        s.ring_lay(out, s.respeed(x, ratio, int(len(x) / ratio)), count(w.seconds(beat) + rng.normal(0, 0.0015)),
                   loud ** 1.4 * rng.uniform(0.9, 1.1))
    return out


def blocks():
    """Two wood blocks and a slit drum: the feet of the burglars."""
    k = 'jazz/Samples/perc/oh/woodblock/woodblock_'
    slit = 'vcsl/Idiophones/Struck Idiophones/Slit Drum/LogDrum'
    return {
        'hi': p.Drum([(k + 'hi_vl*.wav', 1.0, -0.35)], 'small', longest=0.35),
        'lo': p.Drum([(k + 'lo_vl*.wav', 1.0, -0.15)], 'small', longest=0.35),
        'low': p.Drum([(k + 'lo_vl*.wav', 1.0, 0.3)], 'small', longest=0.4, ratio=0.70),
        'log': p.Drum([(slit + 'Lo_MedM_v*_rr*_Sum.wav', 1.0, 0.35)], 'small', longest=0.5),
        'logs': p.Drum([(slit + 'Hi_MedM_v*_rr*_Sum.wav', 1.0, 0.15)], 'small', longest=0.5),
    }


def shaken():
    k, b = 'jazz/Samples/perc/', 'body/Samples/body/'
    return {
        'snap': p.Drum([(b + 'snap_l_rr*.wav', 1.0, -0.35), (b + 'snap_r_rr*.wav', 1.0, 0.35)], 'snap'),
        'shaker': p.Drum([(k + 'close/shaker/LShaker_Shake1D_rr*_Close.wav', 1.0, 0.5)], 'shaker', longest=0.11),
        'shake': p.Drum([(k + 'close/shaker/LShaker_Shake1D_rr*_Close.wav', 0.55, 0.5)], 'shaker', longest=0.08),
    }


def hits(piece, text, *bars, loud=(0.40, 0.68, 0.95)):
    return [(beat, piece, v) for bar in bars for beat, v in w.steps(text, bar, loud=loud)]


def sounded(kit, rows, seed):
    return p.drum(kit, [(w.seconds(beat), piece, v) for beat, piece, v in rows], N, seed)


# ---- between the waves

def calm():
    out = start()
    strings = p.zither()
    # the tune
    tune = (w.line(w.TUNE, 1) + w.line(w.RUNS, 9, style='n', loud=0.62) + w.line(w.BRIDGE, 17, loud=0.76)
            + w.line(w.TUNE_LAST, 25, loud=0.8))
    lead = p.pluck(strings, timed(tune), N, 1, damp=0.5, bright=1.5)
    # a second hand an octave below, only where the tune comes back
    low = [(b, l, m - 12, v * 0.72, 'm' if y == 'm' else 'n') for b, l, m, v, y in w.line(w.TUNE_LAST, 25, loud=0.66)]
    lead = lead + 0.7 * p.pluck(strings, timed(low), N, 2, damp=0.4)
    lead += 0.55 * p.sweep_up(strings, N, w.seconds(96), 57, 81, 0.62, (0, 2, 4, 7, 9), 3)
    lead += 0.35 * p.sweep_up(strings, N, w.seconds(64), 60, 79, 0.45, (0, 2, 4, 7, 9), 4)
    lead = s.ring_eq(lead, ('high', 180), ('peak', 420, 0.8, -2), ('peak', 3100, 0.9, 2))
    put(out, even(lead), -1.0, -0.12, 0.34)

    # pizzicato: the tune in bars 9 to 16, else short chords between the steps
    where = 'vsco/Strings/'
    violins = p.Sampler(where + 'Violin Section/Pizz/*.wav', 1)
    violas = p.Sampler(where + 'Viola Section/pizz/*.wav', 1)
    cellos = p.Sampler(where + 'Cello Section/pizzT/*.wav', 1)
    flat = lambda notes: [(b, max(l, 0.5), m, v, 'n') for b, l, m, v, _ in notes]
    tune = flat(w.line(w.TUNE, 9, loud=0.85))
    high = p.play(violins, timed(tune), N, 11, dies=0.9, loose=0.012)
    high += 0.8 * p.play(violas, timed([(b, l, m - 12, v, y) for b, l, m, v, y in tune]), N, 12, dies=0.9, loose=0.012)
    small = flat(w.line(w.ANSWERS, 1, loud=0.7)) + flat(w.line(w.HIGH_LINE, 25, loud=0.66))
    high += 0.62 * p.play(violins, timed(small), N, 13, dies=0.8, loose=0.01)
    put(out, even(high), -5.5, 0.30, 0.42)

    middle = []
    for bar in (*range(1, 17), *range(25, 33)):
        _, notes = w.chord(bar)
        stop = bar in (8, 16, 32)
        for beat, loud in w.steps('..X. ..x. ..x. ..xo' if bar % 2 else '..X. ..x. ..xo ..x.', bar):
            if stop and beat % 4 > 2:
                continue
            middle += [(beat, 0.25, m, loud * 0.75, 'n') for m in (notes if loud > 0.5 else notes[1:2])]
    for bar in range(17, 24):
        # in the bridge the chords roll up and down instead
        root, notes = w.chord(bar)
        climb = [notes[0] - 12, notes[1] - 12, notes[0], notes[1], notes[2], notes[1], notes[0], notes[2] - 12]
        middle += [((bar - 1) * 4 + 0.5 * k, 0.5, m, 0.5 + 0.12 * (k in (0, 4)), 'n') for k, m in enumerate(climb)]
    middle += [(23 * 4, 0.5, m, 0.8, 'n') for m in w.chord(24)[1]]
    mid = p.play(violas, timed([x for x in middle if x[2] >= 55]), N, 14, dies=0.55, loose=0.012)
    mid += p.play(cellos, timed([x for x in middle if x[2] < 55]), N, 15, dies=0.7, loose=0.012)
    put(out, even(mid), -8.5, 0.42, 0.40)

    # soft bows under the bridge
    trem = p.Sampler(where + 'Violin Section/Trem/*.wav', 1)
    pad = []
    for bar in range(17, 24):
        _, notes = w.chord(bar)
        pad += [((bar - 1) * 4, 3.9, m + 12, 0.45 + 0.05 * (bar - 17), 'n') for m in notes[1:]]
    pads = p.play(trem, timed(pad), N, 16, attack=0.18, release=0.35, dark=6)
    put(out, even(s.ring_eq(pads, ('high', 300), ('low', 6500)), -20), -16.0, -0.35, 0.6)

    # the upright
    upright = p.Sampler(where + 'Solo Contrabass/Pizz/*.wav', 1)
    text = w.line(w.UPRIGHT, 1) + w.line(w.UPRIGHT_ROUND, 9) + w.line(w.UPRIGHT_BRIDGE, 17) + w.line(w.UPRIGHT_LAST, 25)
    deep = p.play(upright, timed(text), N, 17, release=0.09, loose=0.005).mean(1)
    deep = s.ring_eq(deep, ('high', 42), ('peak', 95, 0.9, 1.5), ('peak', 280, 0.9, -3), ('peak', 1100, 0.8, 3.5), ('low', 6500))
    deep = p.ring(lambda y: s.press(y, -24, 3, 0.012, 0.15), even(deep, -18))
    put(out, even(deep), -6.5, 0.0, 0.08)

    # wood: the steps, and answers to the tune
    rows = []
    for bar in range(1, 33):
        if bar == 24:
            continue
        if bar <= 16 or bar > 24:
            rows += hits('lo', 'x... .... x... ....', bar) + hits('hi', '.... x... .... x..o', bar)
            if bar % 4 == 2:
                rows += hits('hi', '.... .... ..x. x.X.', bar) + hits('low', '.... .... x... .x..', bar)
            if bar % 4 == 0 and bar not in (24, 32):
                rows += hits('hi', '.... .... .... x.xx', bar) + hits('low', '.... .... ..x. ....', bar)
        else:
            rows += hits('logs', 'x..o ..x. x..o ..x.', bar) + hits('log', '.... x... .... x...', bar)
    rows += hits('hi', '.... .... ..xx xxXx', 32) + hits('low', '.... x... x... ....', 32)
    # the held breath: something falls over, piece by piece, and somebody walks on
    rows += hits('hi', '.... ..x. .... ....', 24) + hits('lo', '.... ...x .... ....', 24) + hits('low', '.... .... x... ....', 24)
    rows += hits('logs', '.... .... .... x.x.', 24) + hits('log', '.... .... .... .x.x', 24)
    wood = sounded(blocks(), rows, 18)['small']
    put(out, even(s.ring_eq(wood, ('high', 200))), -10.0, 0.0, 0.42)

    rows = []
    for bar in (*range(1, 24), *range(25, 33)):
        rows += hits('shaker', '..x. ..x. ..x. ..x.', bar) + hits('shake', 'x..o x..o x..o x.oo', bar)
        rows += hits('snap', '.... x... .... x...', bar)
    small = sounded(shaken(), rows, 19)
    put(out, even(s.ring_eq(small['shaker'], ('high', 2500))), -24.0, 0.0, 0.1)
    put(out, even(s.ring_eq(small['snap'], ('high', 500))), -17.0, 0.0, 0.7)

    rows = []
    for bar in range(1, 33):
        if bar % 4 == 1:
            rows += [((bar - 1) * 4 + 2.5, 'ting', 0.75)]
        if bar % 8 == 4:
            rows += [((bar - 1) * 4 + 3.5, 'tang', 0.6), ((bar - 1) * 4 + 3.75, 'ting', 0.5)]
        if bar % 8 == 6:
            rows += [((bar - 1) * 4 + 3, 'tong', 0.6), ((bar - 1) * 4 + 3.25, 'tang', 0.55), ((bar - 1) * 4 + 3.5, 'ting', 0.7)]
    rows += [(23 * 4 + b, name, v) for b, name, v in ((0.0, 'plate', 0.9), (0.75, 'ting', 0.8), (1.0, 'tang', 0.65),
                                                      (1.25, 'plate', 0.6), (1.75, 'tong', 0.8),
                                                     (2.0, 'lid', 0.7), (2.25, 'ting', 0.6), (2.75, 'tang', 0.75))]
    put(out, even(tap(clinks(20), rows, 21)), -14.5, 0.0, 0.6)
    return finish(out, -27.5, (('peak', 300, 0.7, -1.5), ('highshelf', 6000, 0.7, 4.0)))


# ---- while a wave is on

def fight():
    out = start()
    rows = []
    for bar in range(1, 33):
        if bar == 24:
            rows += hits('kick', 'X... .... .... ....', bar) + hits('crash', 'x... .... .... ....', bar)
            rows += hits('snare', '.... .... .... xxXX', bar) + hits('tom1', '.... .... xx.. ....',
                                                                     bar) + hits('tom3', '.... .... ..xx ....', bar)
            continue
        bridge = 17 <= bar < 24
        if bridge:
            rows += hits('kick', 'X... ...x X.x. ....' if bar % 2 else 'X... ...x X... ..x.', bar)
            rows += hits('snare', '.... X... .... X...' if bar < 23 else '.... X... ..x. X.xx', bar)
            rows += hits('tom3', '..x. ..xo ..x. ..xo', bar) + hits('hat', 'x.x. x.x. x.x. x.x.', bar)
        else:
            rows += hits('kick', ('X..x ..x. .xX. ..x.', 'X..x ..x. ..X. .x..')[bar % 2 == 0], bar)
            rows += hits('snare', ('.... X..o .o.. X..o', '.... X..o .o.. X.ox')[bar % 2 == 0], bar)
            rows += hits('hat', 'X.xo x.xo X.xo x.x.', bar) + hits('half', '.... .... .... ..x.' if bar % 2 == 0 else '', bar)
        if bar in (8, 16, 32):
            # fills: the last two beats
            rows = [r for r in rows if not ((bar - 1) * 4 + 2 <= r[0] < bar * 4)]
            rows += {8: hits('snare', '.... .... x.xx X.X.', 8) + hits('kick', '.... .... x... ..x.', 8),
                     16: hits('snare', '.... .... xx.. xx.X', 16) + hits('tom1', '.... .... ..xx ....', 16)
                     + hits('tom3', '.... .... .... ..xX', 16),
                     32: hits('snare', '.... .... x.x. xxXX', 32) + hits('tom2', '.... .... .x.x ....', 32)
                     + hits('kick', '.... .... X... X...', 32)}[bar]
        if bar in (1, 9, 17, 25):
            rows += hits('crash', 'X... .... .... ....', bar)
        if bar in (5, 13, 21, 29):
            rows += hits('china', 'x... .... .... ....', bar)
    groups = sounded(p.beat_kit(), rows, 31)
    kicks = [w.seconds(b) for b, piece, v in rows if piece == 'kick' and v > 0.5]
    kit = p.glue(groups, {'kick': 1.0, 'snare': -1.0, 'hats': -6.0, 'toms': -2.0, 'metal': -8.0}, 0.55)
    put(out, even(wider(kit, 500, 0.7)), -1.5, 0.0, 0.10)

    # a plate breaks with every second snare: the china belongs to the beat
    plates = [(b, ('plate', 'lid', 'tong')[k % 3], 0.8) for k, (b, piece,
                                                                v) in enumerate(sorted(rows)) if piece == 'snare' and v > 0.9]
    put(out, even(tap(clinks(32), plates, 33)), -17.5, 0.0, 0.5)

    # the bass, fingers and a machine together
    low = []
    for bar in range(1, 33):
        root, kind = w.tones(bar)
        at = (bar - 1) * 4
        up = root + 12
        if bar == 24:
            low += [(at, 0.5, root, 1.0, 'f'), (at + 3, 0.25, 40, 0.7, 'f'), (at + 3.5, 0.5, 40 - 12, 0.9, 'g')]
        elif 17 <= bar < 24:
            low += [(at + 0.5 * k, 0.42, root if k not in (3, 7) else root + (7 if k == 3 else 12), 0.95 if k in (0, 4) else 0.7,
                     'f') for k in range(8)]
        elif bar in (8, 16):
            low += [(at, 0.5, root, 1.0, 'f'), (at + 0.75, 0.2, up, 0.7, 'f'), (at + 1.5, 0.25, root + 7, 0.8, 'f'),
                    (at + 2, 0.7, root, 0.95, 'f'),
                    (at + 3, 0.25, 28, 0.8, 'f'), (at + 3.5, 0.4, 31 if bar == 8 else 28, 0.9, 'g')]
        elif bar in (7, 15, 31):
            low += [(at + b, 0.4, m, 0.9, 'f') for b, m in ((0, root), (0.75, root), (1, root + 4), (1.75, root + 4), (2, root + 7),
                                                            (2.75, root + 7), (3, root + 10), (3.5, root + 10))]
        elif bar == 32:
            low += [(at, 0.5, 28, 1.0, 'f'), (at + 1, 0.4, 35, 0.85, 'f'), (at + 2, 0.4, 32, 0.9, 'f'), (at + 3, 0.2, 28, 0.9, 'f'),
                    (at + 3.5, 0.45, 31, 0.9, 'g')]
        else:
            last = kind[3] + root
            low += [(at, 0.6, root, 1.0, 'f'), (at + 0.75, 0.2, root, 0.75, 'f'), (at + 1.5, 0.3, up, 0.85, 'f'),
                    (at + 2.25, 0.2, root, 0.7, 'x' if bar % 2 else 'f'),
                    (at + 2.5, 0.45, root, 0.95, 'f'), (at + 3.25, 0.2, last, 0.75, 'f'), (at + 3.5, 0.4, root + kind[2], 0.85, 'f')]
    low = timed(low)
    # the lowest string of the recorded bass is its E
    fingers = p.bass(p.bass_strings(), [(t, l, m if m >= 28 else m + 12, v, y) for t, l, m, v, y in low], N, 34)
    machine = p.low_synth([(t, l, m if m > 27 else m + 12, v, y) for t, l, m, v, y in low if y != 'x'], N, 35)
    fingers = s.ring_eq(s.bend(4 * even(fingers, -16), 1.8, 0.15, 2), ('high', 130), ('peak', 750, 0.8, 3), ('low', 4200))
    deep = even(machine, -20) + 0.55 * even(fingers, -20)
    dip = pump(kicks, 0.45, 0.13)
    deep = p.ring(lambda y: s.press(y, -22, 3, 0.008, 0.12), deep) * dip
    put(out, even(s.ring_eq(deep, ('high', 34), ('peak', 250, 0.9, -2.5))), -6.0, 0.0, 0.03)

    # the zither again, low and muted: one figure that turns through the chords
    strings = p.zither()
    turn = []
    for bar in range(1, 33):
        root, kind = w.tones(bar)
        base = root + 24
        at = (bar - 1) * 4
        if bar == 24:
            continue
        walk = {0: 0, 3: 2, 6: 0, 7: 3, 9: 4, 12: 2, 14: 3} if bar % 2 else {0: 0, 3: 2, 6: 3, 8: 4, 9: 3, 11: 2, 14: 1}
        if 17 <= bar < 24:
            walk = {k: (0, 2, 4, 2, 3, 2, 4, 2, 0, 2, 4, 2, 3, 4, 3, 2)[k] for k in range(16)}
        turn += [(at + k / 4, 0.25, base + kind[i], (0.85 if k % 8 in (0, 6) else 0.62) - 0.12 * (17 <= bar < 24), 'n') for k,
                 i in walk.items()]
    left = p.pluck(strings, timed(turn), N, 36, loose=0.005, damp=0.12)
    put(out, even(s.ring_eq(left, ('high', 160), ('peak', 1800, 0.8, 2.5), ('peak', 350, 0.9, -2))), -8.0, 0.50, 0.16)
    # and its shadow on the other side
    put(out, even(np.roll(s.ring_eq(left, ('high', 400), ('low', 5000)), count(0.017), 0)), -15.0, -0.7, 0.3)

    # bows bite on the off beats
    where = 'vsco/Strings/'
    violas = p.Sampler(where + 'Viola Section/spic/*.wav', 1)
    violins = p.Sampler(where + 'Violin Section/Spic/*.wav', 1)
    cellos = p.Sampler(where + 'Cello Section/spic/*.wav', 1)
    bites = {'v': [], 'a': [], 'c': []}
    for bar in range(1, 33):
        root, notes = w.chord(bar)
        if bar == 24:
            rhythm = 'X... .... .... ....'
        elif 17 <= bar < 24:
            rhythm = '..x. ..X. ..x. ..Xo'
        elif bar in (7, 15, 31):
            rhythm = 'X..o X..o X..o X...'
        elif bar in (8, 16, 32):
            rhythm = 'X... x... X... ....'
        else:
            rhythm = '.... .... ..X. .X..' if bar % 2 else 'X..x ..X. .... ....'
        for beat, loud in w.steps(rhythm, bar):
            bites['v'] += [(beat, 0.25, notes[1] + 12, loud, 'n'), (beat, 0.25, notes[2] + 12, loud, 'n')]
            bites['a'] += [(beat, 0.25, notes[0] + 12 * (notes[0] < 56), loud, 'n'), (beat, 0.25, notes[1], loud, 'n')]
            bites['c'] += [(beat, 0.25, root + 12, loud, 'n')]
    bow = p.play(violins, timed(bites['v']), N, 37, dies=0.7, loose=0.01) * np.array([1.0, 0.45])
    bow += p.play(violas, timed(bites['a']), N, 38, dies=0.7, loose=0.01) * np.array([0.5, 1.0])
    bow += p.play(cellos, timed(bites['c']), N, 39, dies=0.7, loose=0.01) * np.array([0.6, 1.0])
    put(out, even(s.ring_eq(bow, ('high', 120), ('peak', 2600, 0.8, 2))), -8.0, 0.0, 0.42)

    # wood runs through the beat
    rows = []
    for bar in (*range(1, 24), *range(25, 33)):
        rows += hits('hi', '..x. .x.. ..x. .xx.' if bar % 2 else '..x. .x.. x..x ..x.', bar) + hits('log', '...x .... ...x ....', bar)
    wood = sounded(blocks(), rows, 40)['small']
    put(out, even(s.ring_eq(wood, ('high', 220))), -15.5, 0.0, 0.25)
    return finish(out, -26.0, (('peak', 320, 0.7, -2), ('peak', 1600, 0.6, -2), ('highshelf', 5500, 0.7, 4.0)), press=(-19, 2.5))


def pump(times, depth, back):
    """Makes room for the kick: a gain over the ring."""
    gain = np.ones(N)
    m = count(back)
    shape = 1 - depth * np.minimum(1, np.arange(m) / 60) * (1 - s.ease(np.linspace(0, 1, m)))
    for t in times:
        i = (count(t) - 60 + np.arange(m)) % N
        gain[i] = np.minimum(gain[i], shape)
    return gain


# ---- when it gets serious

HOOK = '''A2:1! r:.5 A2:.5 C3:1 D3:.5 D#3:.5 | E3:2! r:1 D3:.5 D#3:.5 | F3:1.5! r:.5 D#3:.5 C3:.5 A2:1 | G#2:1.5! B2:.5 D3:.5 B2:.5 E2:1
| A2:1! r:.5 A2:.5 C3:1 D3:.5 D#3:.5 | E3:1.5! G3:.5 F#3:1 E3:1 | A#2:.5! r:.5 D3:.5 r:.5 F3:.5! r:.5 G#3:1! | A3:.5! r:.5 E3:.5 r:.5 A2:.5! r:1.5'''
HOOK_LAST = HOOK[:HOOK.rindex('|')] + '| G#3:.5! r:.5 E3:.5 r:.5 D3:.5! B2:.5 G#2:1!'


def danger():
    out = start()
    where = 'vsco/'
    brass = lambda name, kind, want=None: p.Sampler(f'{where}Brass/{name}/{kind}/*.wav', 1, want=want)
    hard = lambda name: '_v1_' not in name
    trombones, tubas, horns = brass('Tenor Trombone', 'sus', hard), brass('Tuba', 'sus', hard), brass('F Horn', 'sus')
    bone, tub, horn = brass('Tenor Trombone', 'stac', hard), brass('Tuba', 'stac', hard), brass('F Horn', 'stac', hard)

    # the tune in heavy shoes: twice as slow, low brass
    slow = w.line(HOOK, 1, loud=0.78) + w.line(HOOK, 9, loud=0.8) + w.line(HOOK_LAST, 25, loud=0.83)
    long, stab = [x for x in slow if x[1] >= 1], [x for x in slow if x[1] < 1]
    low = p.play(trombones, timed(long), N, 51, early=0.02, release=0.10, loose=0.01)
    low += p.play(bone, timed([(b, l * 0.9, m, v, y) for b, l, m, v, y in slow if l < 1 or v > 0.9]), N, 52, early=0.012,
                  release=0.08, loose=0.01) * 0.9
    under = [(b, l, m - 12 if m - 12 >= 28 else m, v * 0.9, y) for b, l, m, v, y in slow if v > 0.9 or l < 1]
    low += 0.8 * p.play(tub, timed(under), N, 53, early=0.012, release=0.08, loose=0.01)
    # second pass, bars 9 to 16 and 25 to 32: horns a third and a fifth above
    over = [(b, l, near(m + 7, int(b // 4) + 1), v * 0.8, y) for b, l, m, v, y in slow if b >= 32]
    low += 0.55 * p.play(horn, timed([x for x in over if x[1] < 1]), N, 54, early=0.02, release=0.1, loose=0.012)
    low += 0.55 * p.play(horns, timed([x for x in over if x[1] >= 1]), N, 55, early=0.03, release=0.12, loose=0.012)
    # the bridge: chords that swell, one into the other, up to the stop
    swell = []
    for bar in range(17, 24):
        root, notes = w.chord(bar)
        swell += [((bar - 1) * 4, 3.8, m, 0.62 + 0.05 * (bar - 17), 'n') for m in (notes[0] - 12, notes[1] - 12, notes[2] - 12)]
        swell += [((bar - 1) * 4, 3.8, root + (12 if root < 29 else 0), 0.62 + 0.05 * (bar - 17), 'n')]
    grow = np.ones(N)
    beat = N / w.BEATS
    for bar in range(17, 24):
        a, b = int((bar - 1) * 4 * beat), int(bar * 4 * beat)
        u = np.linspace(0, 1, b - a)
        grow[a:b] = 0.35 + 0.65 * s.ease(u / 0.8)
    pads = (p.play(trombones, timed(swell), N, 56, early=0.03, attack=0.05, release=0.16, loose=0.015)
            + p.play(horns, timed([x for x in swell if x[2] > 44]), N, 57, early=0.03, attack=0.05, release=0.16,
                     loose=0.02)) * grow[:, None]
    end = [(23 * 4, 0.4, m, 1.0, 'n') for m in (28, 40, 47, 52, 56)]
    ends = p.play(bone, timed([x for x in end if x[2] > 39]), N, 58, early=0.012) + p.play(tub, timed(end[:2]), N, 59, early=0.012)
    # the bell of a horn opens when it is blown hard; none of it may crowd the tune
    horns_all = even(low, -20) + 0.8 * even(pads, -20) + 0.9 * ends
    horns_all = s.ring_eq(horns_all, ('high', 48), ('peak', 260, 0.8, -3), ('low', 9000))
    horns_all = s.width(horns_all, 1.3)
    put(out, even(horns_all), -2.5, 0.0, 0.42)

    # drums as big as a door
    kit = {
        'taiko': p.Drum([('vsco/VSCO 1 Percussion/drums/other/ethnic/giant/mallet/EthnicLargeMallet_hit_f*.wav', 1.0, None)], 'low',
                        longest=1.2, ratio=0.70),
        'stick': p.Drum([('vsco/VSCO 1 Percussion/drums/other/ethnic/giant/sticks/EthnicLargeSticks_hit_[fm]*.wav', 1.0, None)],
                        'high', longest=0.8),
        'click': p.Drum([('vsco/VSCO 1 Percussion/drums/other/ethnic/giant/EthnicLargeStick_rimshot_*.wav', 1.0, 0.4)], 'high',
                        longest=0.4),
        'bass': p.Drum([('vcsl/Membranophones/Struck Membranophones/Bass Drum 1/*hit*.wav', 1.0, None)], 'low', longest=1.6),
    }
    for it in kit.values():
        many(it)
    rows = []
    for bar in range(1, 33):
        if 17 <= bar < 24:
            rows += hits('taiko', 'X... ..x. ..X. ....', bar) + hits('stick',
                                                                     '.... x.xx .... x.xx' if bar < 22 else 'o.xo x.xx o.xx xxXX', bar)
        elif bar == 24:
            rows += hits('taiko', 'X... .... .... X.XX', bar) + hits('bass', 'X... .... .... ....',
                                                                     bar) + hits('click', '.... .... .... .x..', bar)
        elif bar in (8, 16, 32):
            rows += hits('taiko', 'X..x X..x X.xx XXXX', bar) + hits('stick', '.x.. .x.. .x.. xxxx', bar)
        else:
            rows += hits('taiko', 'X..x ..X. ..x. X...' if bar % 2 else 'X..x ..X. x.x. X.x.', bar)
            rows += hits('stick', '.oxo ox.o xo.o .oxo', bar) + hits('click',
                                                                     '.... .... .... ..x.' if bar % 2 else '.... x... .... ..xx', bar)
        if bar % 8 == 1 or bar == 5:
            rows += hits('bass', 'X... .... .... ....', bar)
    drums = sounded(kit, rows, 60)
    big = even(s.ring_eq(drums['low'], ('high', 36), ('peak', 75, 0.9, 2), ('peak', 300, 0.8, -4), ('peak', 2500, 0.8, 5)))
    big = big + db(-8) * even(s.ring_eq(drums['high'], ('high', 110), ('peak', 400, 0.8, -3), ('peak', 3200, 0.8, 3)))
    put(out, even(p.ring(lambda y: s.press(y, -22, 3, 0.01, 0.12), big)), -4.0, 0.0, 0.30)

    # sixteenths that never let go: short bows, and a machine that runs along
    cellos = p.Sampler(where + 'Strings/Cello Section/spic/*.wav', 1)
    violas = p.Sampler(where + 'Strings/Viola Section/spic/*.wav', 1)
    drive = []
    for bar in range(1, 33):
        root, kind = w.tones(bar)
        base = root + 12
        at = (bar - 1) * 4
        if bar == 24:
            drive += [(at, 0.25, 40, 1.0, 'n')] + [(at + 2 + k / 4, 0.25, 40 + (0, 0, 1, 0, 3, 0, 4, 7)[k], 0.4 + 0.07 * k,
                                                    'n') for k in range(8)]
            continue
        accents = {0: 0, 3: 1, 6: 2, 9: 3, 12: 2, 14: 1} if bar % 4 else {0: 4, 3: 3, 6: 2, 9: 1, 12: 2, 14: 3}
        for k in range(16):
            i = accents.get(k)
            drive.append((at + k / 4, 0.25, base + (kind[i] if i is not None else 0), 0.92 if i is not None else 0.52, 'n'))
    bows = p.play(cellos, timed(drive), N, 61, dies=0.45, release=0.05, loose=0.007) * np.array([1.0, 0.55])
    bows += 0.7 * p.play(violas, timed([(b, l, m + 12, v, y) for b, l, m, v, y in drive]), N, 62, dies=0.40, release=0.05,
                         loose=0.009) * np.array([0.5, 1.0])
    put(out, even(s.ring_eq(bows, ('high', 100), ('peak', 300, 0.9, -2), ('peak', 2200, 0.8, 3))), -6.5, 0.0, 0.22)
    put(out, even(machine_run(drive, 63)), -15.5, 0.0, 0.25)

    # a gong opens the parts, a cymbal swells into them
    gong = s.read('vcsl/Idiophones/Struck Idiophones/Gong 1/gong_f.wav', 2)
    gong = gong[s.onset(gong, 0.05):][:count(6.0)]
    ring = np.zeros((N, 2))
    for bar, loud in ((1, 1.0), (17, 0.7), (25, 0.9)):
        s.ring_lay(ring, s.fade(gong / np.abs(gong).max(), 0, 2.0), count(w.seconds((bar - 1) * 4)), loud)
    rise = s.read('vcsl/Idiophones/Struck Idiophones/Suspended Cymbal 1/susCymb1_cresc_2s.wav', 2)
    top = int(np.argmax(s.follow(rise, 0.02, 0.05)))
    for bar in (9, 17, 24, 25, 33):
        s.ring_lay(ring, s.fade(rise[:top + count(0.25)], 0.01, 0.2) / np.abs(rise).max(),
                   count(w.seconds((bar - 1) * 4 % w.BEATS)) - top, 0.6)
    put(out, even(s.ring_eq(ring, ('high', 90), ('peak', 350, 0.8, -3))), -15.0, 0.0, 0.2)
    return finish(out, -26.5, (('peak', 280, 0.7, -2), ('peak', 750, 0.8, -2), ('peak', 1700, 0.6, -2.5),
                               ('highshelf', 5500, 0.7, 4.0)), press=(-19, 2.5))


def near(midi, bar):
    """The note of the bar's chord next to a note."""
    root, kind = w.tones(bar)
    return min((root + 12 * o + k for o in range(1, 4) for k in kind[:4]), key=lambda m: (abs(m - midi), m))


def many(it):
    """For drums whose recordings carry no numbers: ordered by how loud they are."""
    for k, (layers, gain, where) in enumerate(it.mics):
        paths = sorted((path for layer in layers.values() for path in layer.values()), key=lambda q: np.abs(s.read(q)).max())
        it.mics[k] = ({i + 1: {0: path} for i, path in enumerate(paths)}, gain, where)
    it.hards = sorted(it.mics[0][0])


def machine_run(notes, seed):
    """The sixteenths of the bows on a small synthesizer, its filter opening and closing over eight bars."""
    rng = np.random.default_rng(seed)
    out = np.zeros((N, 2))
    for k, (t, length, midi, loud, _) in enumerate(timed(notes)):
        size = count(0.13)
        x = 0.5 * p.saw(s.midi_hz(midi + 12) * 1.003, size,
                        rng.uniform()) + 0.5 * p.saw(s.midi_hz(midi + 12) * 0.997, size, rng.uniform())
        wide = 0.5 - 0.5 * np.cos(2 * np.pi * t * SR / N * 4)
        x = s.sweep(x, 350 + (700 + 2600 * wide) * loud * s.fall(np.arange(size) / SR, 0.16), 2.2, 'low')
        s.ring_lay(out, s.pan(s.fade(x, 0.001, 0.03), 0.55 if k % 2 else -0.55), count(t), loud)
    return s.ring_eq(out, ('high', 180))
