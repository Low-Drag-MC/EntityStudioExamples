"""What tells the player where he stands: four jingles in stereo by the players of the music, and four ticks."""
import numpy as np

import china as c
import players as p
import sound as s
from sound import count, eq
from things import METAL, bell, struck

WHERE = 'vsco/Strings/'


def band(n, zither=(), violins=(), low=(), brass=(), bass=(), seed=70):
    """Plays a few notes (seconds, length, midi, velocity, style) with the instruments of the music, not in a ring: `n` is long
    enough for every tail."""
    out = np.zeros((n, 2))
    if zither:
        out += 1.0 * p.pluck(p.zither(), list(zither), n, seed, damp=0.6, bright=2)
    if violins:
        x = p.play(p.Sampler(WHERE + 'Violin Section/Pizz/*.wav', 1), list(violins), n, seed + 1, dies=0.9, loose=0.01)
        out += 1.1 * x * np.array([0.6, 1.0])
    if low:
        out += 1.2 * p.play(p.Sampler(WHERE + 'Cello Section/pizzT/*.wav', 1), list(low), n, seed + 2, dies=1.0,
                            loose=0.01) * np.array([1.0, 0.7])
    if bass:
        out += 1.4 * p.play(p.Sampler(WHERE + 'Solo Contrabass/Pizz/*.wav', 1), list(bass), n, seed + 3, loose=0.004, release=0.45)
    if brass:
        hard = lambda name: '_v1_' not in name
        x = p.play(p.Sampler('vsco/Brass/F Horn/sus/*.wav', 1), [q for q in brass if q[2] > 52], n, seed + 4, early=0.03,
                   release=0.25)
        x += p.play(p.Sampler('vsco/Brass/Tenor Trombone/sus/*.wav', 1, want=hard), [q for q in brass if q[2] <= 52], n, seed + 5,
                    early=0.02, release=0.25)
        out += 0.8 * x
    return out


def hall(x, wet=0.3, t60=1.6, seed=71):
    n = len(x)
    y = s.convolve(eq(x, ('high', 220)), s.room(seed, t60, 1.8, 5500, 0.7, 0.012))[:n]
    return x + wet * y


def gong(n, at, gain, ratio=1.0, name='gong_f'):
    x = s.read(METAL + f'Gong 1/{name}.wav', 2)
    x = x[s.onset(x, 0.05):]
    x = s.respeed(x / np.abs(x).max(), ratio, n)
    return s.lay(np.zeros((n, 2)), x, count(at), gain)


def knock(n, rows, seed):
    """Wood blocks and drums, as (seconds, piece, velocity)."""
    from music import blocks
    kit = blocks()
    big = 'vsco/VSCO 1 Percussion/drums/other/ethnic/giant/mallet/EthnicLargeMallet_hit_f*.wav'
    kit['taiko'] = p.Drum([(big, 1.0, None)], 'low', longest=1.4, ratio=0.70)
    parts = p.drum(kit, rows, n, seed)
    return {name: x / np.abs(x).max() for name, x in parts.items()}


def chime(n, notes, gain=1.0, t60=1.4):
    """Bells of china: (seconds, midi, loud, where)."""
    out = np.zeros((n, 2))
    for at, midi, loud, where in notes:
        s.lay(out, s.pan(bell(s.midi_hz(midi), min(1.8, 1.2 * t60), t60, 0.8), where), count(at), gain * loud)
    return out


def close(x, seconds, loud, tail=0.6, top=-3.0):
    x = x[:count(seconds)]
    return s.master(s.fade(x, 0.0008, tail), loud, top=top)


def wave():
    """A roll on temple blocks that runs down and up, and the gong: here they come."""
    n = count(3.2)
    # a roll that gathers speed
    rows, t, k = [], 0.02, 0
    while t < 0.62:
        rows.append((t, ('hi', 'lo', 'low', 'lo')[k % 4], 0.35 + 0.6 * (t / 0.62) ** 1.3))
        t += 0.115 * (1 - 0.55 * t / 0.62)
        k += 1
    hit = 0.68
    parts = knock(n, rows + [(hit, 'taiko', 1.0), (hit, 'low', 1.0)], 72)
    out = 1.3 * parts['small'] + 1.0 * parts['low']
    out += gong(n, hit, 0.85, 1.12)
    out += band(n, zither=[(hit, 1.2, 57, 0.9, 'n'), (hit + 0.01, 1.2, 64, 0.9, 'n'), (hit + 0.02, 1.2, 69, 1.0, 'd')],
                brass=[(hit, 0.35, 45, 0.9, 'n'), (hit, 0.35, 51, 0.8, 'n')])
    return close(hall(out, 0.28), 2.1, -15.5, 1.0)


def clear():
    """Bright: the zither runs up to the tune's last note, bells of china say the same."""
    n = count(3.6)
    b = 60 / 132 / 2
    run = [57, 60, 62, 64, 67, 69, 72, 74]
    zither = [(0.02 + 0.043 * k, 0.6, m, 0.55 + 0.04 * k, 'n') for k, m in enumerate(run)]
    t = 0.02 + 0.043 * len(run)
    zither += [(t, 0.3, 76, 0.95, 'n'), (t + b, 0.3, 79, 0.9, 'n'), (t + 2 * b, 1.3, 81, 1.0, 'v'),
               (t + 2 * b + 0.012, 1.2, 73, 0.6, 'n'), (t + 2 * b + 0.02, 1.2, 69, 0.8, 'n')]
    violins = [(t, 0.3, 73, 0.8, 'n'), (t + b, 0.3, 76, 0.8, 'n'), (t + 2 * b, 0.9, 81, 0.9, 'n'), (t + 2 * b, 0.9, 76, 0.8, 'n')]
    low = [(t, 0.4, 45, 0.9, 'n'), (t + b, 0.4, 52, 0.8, 'n'), (t + 2 * b, 0.9, 45, 1.0, 'n'), (t + 2 * b, 0.9, 57, 0.8, 'n')]
    out = band(n, zither, violins, low, bass=[(t, 0.3, 45, 0.8, 'n'), (t + 2 * b, 1.3, 33, 0.9, 'n')])
    out += chime(n, [(t, 88, 0.6, -0.4), (t + b, 91, 0.6, 0.4), (t + 2 * b, 93, 0.9, 0.0), (t + 2 * b + 0.03, 97, 0.4, 0.5)], 0.10)
    out += 0.40 * knock(n, [(t, 'hi', 0.8), (t + b, 'lo', 0.7), (t + 2 * b, 'hi', 0.9), (t + 3.5 * b, 'hi', 0.6),
                            (t + 4 * b, 'low', 0.8)], 73)['small']
    return close(hall(out, 0.30), 2.35, -16.0, 0.9)


def won():
    """The tune, once, with everybody, in the major at last: and the last pot is set down."""
    n = count(8.0)
    b = 60 / 132
    beat = lambda k: 0.03 + k * b
    tune = [(0, .4, 69), (.5, .4, 73), (1, .22, 74), (1.25, .22, 75), (1.5, .8, 76), (2.5, .45, 79), (3, .45, 76), (3.5, .45, 78),
            (4, .45, 80), (4.5, .45, 78), (5, .22, 76), (5.25, .22, 78), (5.5, .45, 80), (6, 2.6, 81)]
    zither = [(beat(t), l * b, m, 0.92, 'v' if l > 0.7 else 'n') for t, l, m in tune]
    zither += [(beat(t), l * b, m - 12, 0.7, 'n') for t, l, m in tune]
    violins = [(beat(t), max(0.3, l * b), m - 5 if m not in (75, 79) else m - 4, 0.75, 'n') for t, l, m in tune]
    chords = ((0, (45, 57, 61, 64)), (2.5, (43, 55, 59, 62)), (4, (40, 56, 59, 64)), (6, (45, 57, 61, 64)))
    low = [(beat(t) + 0.004 * k, 0.5, m, 0.85, 'n') for t, notes in chords for k, m in enumerate(notes)]
    low += [(beat(t), 0.4, m, 0.7, 'n') for t, m in ((1.5, 52), (3.5, 50), (5, 52), (5.5, 56))]
    brass = [(beat(t), l * b, m, v, 'n') for t, l, notes, v in ((2.5, 1.4, (43, 55, 59, 62), 0.55),
                                                                (4, 1.9, (40, 52, 56, 64), 0.65),
                                                                (6, 3.4, (45, 52, 61, 64, 69), 0.85)) for m in notes]
    bass = [(beat(t), 0.5, m, 0.95, 'n') for t, m in ((0, 33), (1.5, 40), (2.5, 31), (3.5, 38), (4, 40), (5, 35), (6, 33))]
    rows = [(beat(t), piece, v) for t, piece, v in ((0, 'lo', .8), (.5, 'hi', .8), (1.5, 'hi', .9), (2, 'low', .7), (2.5, 'lo', .8),
                                                    (3, 'hi', .7), (3.5, 'lo', .7), (4, 'hi', .8),
                                                   (4.5, 'lo', .6), (5, 'hi', .7), (5.25, 'hi', .7), (5.5, 'hi', .9),
                                                   (6, 'taiko', 1.0), (4, 'taiko', .6), (2.5, 'taiko', .6), (0, 'taiko', .7))]
    parts = knock(n, rows, 74)
    out = band(n, zither, violins, low, brass, bass) + 0.45 * parts['small'] + 0.5 * parts['low']
    out += 0.5 * p.sweep_up(p.zither(), n, beat(6), 57, 81, 0.5, (1, 4, 6, 9, 11), 75)
    out += gong(n, beat(6), 0.40, 1.12)
    out += chime(n, [(beat(6) + 0.11 * k, m, 0.9 - 0.06 * k, 0.6 * (-1) ** k) for k,
                     m in enumerate((93, 97, 100, 105, 100, 105, 109))], 0.09)
    # a lid is put on, and rattles till it lies
    lid = np.zeros(n)
    rng = np.random.default_rng(76)
    pieces = c.bank('small_lid', 'lid')
    at, gap = beat(9.5), 0.13
    for k in range(9):
        s.lay(lid, pieces[k % len(pieces)], count(at), 0.55 * 0.78 ** k)
        at, gap = at + gap, gap * 0.78
    s.lay(lid, c.struck('jar', 520, 0.7, 0.5, rng, 0.8), count(beat(9.5)), 0.4)
    out += 0.33 * s.pan(lid, 0.25)
    return close(hall(out, 0.32, 1.9), 6.3, -15.5, 1.4)


def lost():
    """The tune slides off its stool: slower and lower, a last string sags, one cup rolls away."""
    n = count(6.0)
    zither = [(0.03, 0.42, 76, 0.9, 'n'), (0.45, 0.42, 75, 0.85, 'n'), (0.92, 0.42, 74, 0.8, 'n'), (1.45, 0.5, 72, 0.75, 'n'),
              (2.05, 1.5, 69, 0.8, 'd'), (2.05, 1.5, 57, 0.7, 'd')]
    violins = [(0.03, 0.4, 72, 0.6, 'n'), (0.45, 0.4, 71, 0.6, 'n'), (0.92, 0.4, 70, 0.55, 'n'), (1.45, 0.5, 69, 0.5, 'n')]
    low = [(0.03, 0.5, 57, 0.8, 'n'), (0.45, 0.5, 56, 0.8, 'n'), (0.92, 0.5, 55, 0.75, 'n'), (1.45, 0.5, 54, 0.75, 'n'),
           (2.05, 0.9, 45, 0.9, 'n')]
    brass = [(0.03, 1.9, 57, 0.4, 'n'), (2.03, 1.3, 45, 0.7, 'n'), (2.03, 1.3, 51, 0.6, 'n'), (2.03, 1.3, 60, 0.45, 'n')]
    parts = knock(n, [(2.04, 'taiko', 0.8), (2.72, 'low', 0.6), (3.02, 'low', 0.45)], 77)
    out = band(n, zither, violins, low, brass, [(2.05, 1.2, 33, 0.9, 'n')], seed=80)
    out += 0.4 * parts['small'] + 0.5 * parts['low'] + gong(n, 2.05, 0.45, 0.80)
    # the cup: it turns on its rim, faster and flatter
    cup = np.zeros(n)
    rng = np.random.default_rng(78)
    at, gap, loud, k = 2.5, 0.20, 0.5, 0
    pieces = c.bank('saucer')
    while gap > 0.018:
        x = pieces[k % len(pieces)][:count(0.18)]
        s.lay(cup, s.respeed(x, 0.9 + 0.12 * (k % 2), count(0.16)), count(at), loud * rng.uniform(0.8, 1.1))
        at, gap, loud, k = at + gap, gap * 0.875, loud * 0.94, k + 1
    out += 0.45 * s.pan(cup, -0.3)
    return close(hall(out, 0.34, 2.0), 4.4, -17.0, 0.9)


# ---- ticks: near the ear, short, never tiring

def hit():
    """A shot has met something."""
    n, rng = count(0.075), np.random.default_rng(81)
    out = np.zeros(n)
    tick = struck('jazz/Samples/perc/oh/woodblock/woodblock_hi_vl4_rr2.wav')[:n]
    s.lay(out, eq(s.respeed(tick, 1.45, count(0.045)), ('high', 900)), 0, 0.5)
    s.lay(out, c.struck('cup', 2950, 0.07, 0.8, rng, 0.12), 0, 0.7)
    return s.master(s.fade(out, 0.0005, 0.03), -29, top=-9)


def kill():
    """And broken it: two ticks, the second lower, and a chip."""
    n, rng = count(0.26), np.random.default_rng(82)
    out = np.zeros(n)
    for at, hz, gain in ((0.0, 2637, 0.7), (0.055, 1760, 1.0)):
        s.lay(out, c.struck('cup', hz, 0.2, 0.8, rng, 0.25), count(at), gain)
        s.lay(out, eq(struck('jazz/Samples/perc/oh/woodblock/woodblock_lo_vl5_rr1.wav')[:count(0.07)], ('high', 500)), count(at),
              0.4 * gain)
    s.lay(out, c.crack(rng, 0.02, 0.9), count(0.055), 0.28)
    return s.master(s.fade(out, 0.0005, 0.1), -25, top=-7)


def gravity_kill():
    """The same in gold: a small chord of bells on top."""
    n = count(0.95)
    out = np.zeros(n)
    s.lay(out, s.level(kill()), 0, 0.7)
    for k, (midi, gain) in enumerate(((81, 0.7), (85, 0.6), (88, 0.75), (93, 0.8))):
        s.lay(out, bell(s.midi_hz(midi), 0.8, 0.95, 0.9), count(0.055 + 0.022 * k), 0.34 * gain)
        s.lay(out, bell(s.midi_hz(midi + 12), 0.5, 0.4, 0.4), count(0.055 + 0.022 * k), 0.09 * gain)
    finger = struck(METAL + 'Finger Cymbals/Fing_Cymb.wav', share=0.1)
    s.lay(out, eq(finger[:count(0.8)], ('high', 2500)), count(0.055), 0.14)
    return s.master(s.fade(out, 0.0005, 0.4), -22, top=-6)


def tally():
    """One more point goes on the account: a bead of an abacus."""
    n, rng = count(0.07), np.random.default_rng(83)
    out = np.zeros(n)
    bead = struck('jazz/Samples/perc/oh/woodblock/woodblock_hi_vl3_rr3.wav')
    s.lay(out, eq(s.respeed(bead, 1.75, count(0.05)), ('high', 700)), 0, 0.8)
    s.lay(out, c.struck('cup', 3520, 0.05, 0.5, rng, 0.08), count(0.004), 0.35)
    return s.master(s.fade(out, 0.0005, 0.03), -30, top=-10)
