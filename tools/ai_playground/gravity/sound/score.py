"""The piece on paper: "This Side Up", 32 bars of 4/4 at 132 beats a minute, in A.

    A   1-8     the tune tiptoes: zither, wood blocks answer, pizzicato and an upright bass creep behind
    A'  9-16    pizzicato strings have the tune, the zither runs around them
    B   17-24   it opens up: a long line in tremolo; then everything holds its breath for a bar while the china falls over
    A'' 25-32   the tune once more with everybody, and a turn that leads into bar 1

A melody is text like 'A4:.5/m r:.5 | E5:1/v': note, colon, beats, slash, style. Bars are parted by | and must add up.
"""
import numpy as np

import sound as s
from sound import SR

BPM, BARS = 132, 32
BEATS = BARS * 4
# 58.18 s; a beat is 20045.45 samples, so the loop is a fifth of a sample shorter than 32 perfect bars
N = int(round(BEATS * 60 / BPM * SR))
SWING = 0.10


def seconds(beat):
    """When a beat is heard: sixteenths swing a little, and the whole band leans on the beat together by a few ms."""
    whole = np.floor(beat + 1e-6)
    part = beat - whole
    eighth = np.floor(part * 2 + 1e-6) / 2
    rest = part - eighth
    rest = rest * (1 + SWING) if rest <= 0.25 else 0.25 * (1 + SWING) + (rest - 0.25) * (1 - SWING)
    return (whole + eighth + rest) * N / BEATS / SR + LEAN[int(round(beat * 12)) % len(LEAN)]


def _lean():
    rng = np.random.default_rng(132)
    n = BEATS * 12
    x = np.fft.irfft(np.fft.rfft(rng.normal(size=n)) * (np.arange(n // 2 + 1) < 70), n)
    x = 0.0028 * np.clip(x / (2 * x.std()), -1, 1)
    # the first beat of the loop is exactly at 0
    return x * np.minimum(1, np.minimum(np.arange(n), n - np.arange(n)) / 24)


LEAN = _lean()


def line(text, bar, up=0, style='n', loud=0.72):
    """Reads a melody that begins in a bar (counted from 1): (beat, beats, midi, velocity, style). ! is loud, ? soft."""
    out, beat = [], (bar - 1) * 4.0
    for measure in text.strip().strip('|').split('|'):
        begin = beat
        for word in measure.split():
            marks = 0.17 * word.count('!') - 0.2 * word.count('?')
            head, _, how = word.replace('!', '').replace('?', '').partition('/')
            names, _, long = head.partition(':')
            if names != 'r':
                out += [(round(beat, 5), float(long), s.note(name) + up, min(1.0, loud + marks), how or style) for name in names.split('+')]
            beat += float(long)
        if abs(beat - begin - 4) > 1e-6:
            raise ValueError(f'a bar of {beat - begin} beats: {measure}')
    return out


def steps(text, bar, each=0.25, loud=(0.40, 0.68, 0.95)):
    """A pattern of hits: x a hit, X an accent, o a ghost, anything else silence; spaces and | are only for the eye."""
    return [(round((bar - 1) * 4 + k * each, 5), loud['oxX'.index(c)])
            for k, c in enumerate(text.replace(' ', '').replace('|', '')) if c in 'oxX']


# ---- the tune

TUNE = '''A4:.5/m r:.5 C5:.5/m r:.5 D5:.25 D#5:.25 E5:.75! r:.75 | G5:.5 E5:.5 D5:.5 C5:.25 D5:.25? A4:1/v r:1
| A4:.5/m r:.5 C5:.5/m r:.5 D5:.25 D#5:.25 F5:.5 G5:.5 A5:.5! | G5:.25 A5:.25? G5:.5 E5:.5 D5:.5 E5:1.5/v r:.5
| A4:.5/m r:.5 C5:.5/m r:.5 D5:.25 D#5:.25 E5:.75! r:.75 | G5:.5 E5:.5 D5:.5 C5:.25 D5:.25? E5:1/v r:1
| F5:.5/u r:.25 F5:.25? G5:.5/u r:.25 G5:.25? G#5:.5/u r:.5 A5:1/v! | C6:.25 A5:.25 G5:.25 E5:.25 D5:.25 D#5:.25 D5:.25? C5:.25? A4:.5! r:1.5'''

TUNE_LAST = '''A4:.5/m r:.5 C5:.5/m r:.5 D5:.25 D#5:.25 E5:.75! r:.75 | G5:.5/g E5:.5 D5:.5 C5:.25 D5:.25 A4:1/v E5:.25? G5:.25? A5:.25 C6:.25
| A4:.5/m r:.5 C5:.5/m r:.5 D5:.25 D#5:.25 F5:.5 G5:.5 A5:.5! | C6:.25 A5:.25 G5:.5 E5:.5 D5:.5 E5:1.5/v r:.5
| A4:.5/m r:.5 C5:.5/m r:.5 D5:.25 D#5:.25 E5:.75! r:.75 | G5:.5/g E5:.5 D5:.5 E5:.25 G5:.25 A5:1.5/v r:.5
| F5:.5/u r:.25 F5:.25 G5:.5/u r:.25 G5:.25 G#5:.5/u G#5:.25? A5:.25 A#5:1/v! | B5:.5! r:.5 G#5:.5/m r:.5 E5:.25 D5:.25 B4:.5? G#4:1/m?'''

BRIDGE = '''A5:1.5/t G5:.5 A5:1/v C6:1/v! | B5:1.5/t A5:.5 G5:2/v | G5:1/v E5:.5 G5:.5 A5:.5/u G5:.5 E5:1/v | E5:.5/g G5:.5 E5:.5 D5:.5 C5:1/v A4:1/v
| F5:1.5/t G5:.5 A5:1/v C6:1/v! | D6:1/v! C6:.5 A5:.5 F#5:1/v A5:1/v | B5:2/t! A5:.5 B5:.5 A5:.5 G#5:.5 | E5:.5! r:3.5'''

# what the zither does while the strings have the tune: runs that leave room where the tune speaks
RUNS = '''r:.5 A5:.25? E5:.25? r:.5 C6:.25? A5:.25? r:1 G5:.25 A5:.25 C6:.25 A5:.25 | r:2 r:.25 E5:.25? G5:.25 A5:.25 C6:.5/v A5:.25? G5:.25?
| r:.5 A5:.25? F5:.25? r:.5 C6:.25? A5:.25? r:2 | r:2 r:.5 G#5:.25? B5:.25 D6:.5/v B5:.25? G#5:.25?
| r:.5 A5:.25? E5:.25? r:.5 C6:.25? A5:.25? r:1 G5:.25 A5:.25 C6:.25 D6:.25 | r:2 E6:.25/g D6:.25 C6:.25 A5:.25 G5:.25 A5:.25? E5:.5/v
| r:.5 D6:.25? A#5:.25? r:.5 D6:.25? A#5:.25? r:.5 F5:.25? A#5:.25 D6:.5/u F6:.5/v | r:2 A4:.25? C5:.25? D5:.25 E5:.25 G5:.25 A5:.25 C6:.25! D6:.25!'''

# little answers in the gaps, high pizzicato
ANSWERS = '''r:4 | r:3 E6:.25? C6:.25? A5:.5 | r:4 | r:3.5 G#5:.25? B5:.25? | r:3.25 E5:.25? A5:.25? C6:.25? | r:3 C6:.25 A5:.25 E5:.5 | r:4
| r:2.5 E5:.25? A5:.25? C6:.25 E6:.75'''

HIGH_LINE = '''r:2.5 E6:.5! E6:.25? D6:.25? C6:.5 | r:2 r:.5 A5:.5? C6:.5 E6:.5 | r:2.5 F6:.5 E6:.5? C6:.5? | r:3 B5:.5? G#5:.5?
| r:2.5 E6:.5! E6:.25? D6:.25? C6:.5 | r:2.5 C6:.5? E6:.5 G6:.5 | D6:.5 r:.5 D6:.5 r:.5 D6:.5 F6:.5 r:1 | E6:.5! r:.5 B5:.5? r:.5 G#5:.5? r:1.5'''

# ---- the basses

UPRIGHT = '''A1:.75 r:.75 A1:.5? E2:.5 r:.5 G2:.5 E2:.5? | A1:.75 r:.75 A1:.5? C2:.5 r:.5 D2:.5 E2:.5
| F2:.75 r:.75 F2:.5? C2:.5 r:.5 D#2:.5 F2:.5? | E2:.75 r:.75 E2:.5? B1:.5 r:.5 G#1:.5 B1:.5?
| A1:.75 r:.75 A1:.5? E2:.5 r:.5 G2:.5 E2:.5? | A1:.75 r:.75 A1:.5? C2:.5 r:.5 B1:.5 A1:.5?
| A#1:.5 r:.5 D2:.5 r:.5 F2:.5 r:.5 G#2:1 | A2:.5 r:.5 E2:.5 r:.5 A1:1! r:1'''
UPRIGHT_ROUND = UPRIGHT[:UPRIGHT.rindex('|')] + '| A2:.5 r:.5 E2:.5 r:.5 A1:.5! r:.5 E2:.5 E1:.5'
UPRIGHT_BRIDGE = '''F1:1.5 F1:.5? C2:1 F2:1 | G1:1.5 G1:.5? D2:1 G2:1 | E2:1.5 E2:.5? B1:1 G1:1 | A1:1.5 A1:.5? E2:1 G2:.5 E2:.5
| F2:1.5 F2:.5? C2:1 A1:1 | D2:1.5 D2:.5? F#2:1 A2:1 | E2:1.5 E2:.5? B1:1 E2:1 | E2:.5! r:3.5'''
UPRIGHT_LAST = UPRIGHT[:UPRIGHT.rindex('|')] + '| E2:.5! r:.5 B1:.5 r:.5 G#1:.5 r:.5 E1:1'

# ---- the harmony: for every bar the root of the bass, and three notes for the middle of the band

CHORDS = {
    'Am6': (33, (57, 60, 66)), 'Am': (33, (57, 60, 64)), 'F7': (29, (57, 60, 63)), 'E7': (28, (56, 59, 62)), 'Bb7': (34, (56, 62, 65)),
    'F6': (29, (57, 60, 62)), 'G6': (31, (59, 62, 64)), 'Em7': (28, (55, 59, 62)), 'Am7': (33, (55, 60, 64)), 'D7': (26, (54, 60, 62)),
    'E4': (28, (57, 59, 62)),
}
A = ['Am6', 'Am', 'F7', 'E7', 'Am6', 'Am', 'Bb7', 'Am']
B = ['F6', 'G6', 'Em7', 'Am7', 'F6', 'D7', 'E4', 'E7']
BARS_CHORDS = A + A + B + A[:7] + ['E7']


def chord(bar):
    return CHORDS[BARS_CHORDS[bar - 1]]


def tones(bar):
    """The notes one may run over in a bar: the chord from its root up, for riffs and drives."""
    name = BARS_CHORDS[bar - 1]
    kinds = {'Am6': (0, 3, 7, 9, 12), 'Am': (0, 3, 7, 10, 12), 'F7': (0, 4, 7, 10, 12), 'E7': (0, 4, 7, 10, 12), 'Bb7': (0, 4, 7, 10, 12),
             'F6': (0, 4, 7, 9, 12), 'G6': (0, 4, 7, 9, 12), 'Em7': (0, 3, 7, 10, 12), 'Am7': (0, 3, 7, 10, 12), 'D7': (0, 4, 7, 10, 12),
             'E4': (0, 5, 7, 10, 12)}
    return CHORDS[name][0], kinds[name]
